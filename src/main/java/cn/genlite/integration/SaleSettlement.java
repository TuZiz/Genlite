package cn.genlite.integration;

import cn.genlite.domain.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import java.util.logging.*;

/** Durable intent -> global payment -> durable receipt. A SENDING record is never replayed automatically. */
public final class SaleSettlement implements AutoCloseable {
    private final MachineEngine engine;
    private final Consumer<Runnable> owner;
    private final BooleanSupplier alive;
    private final Logger log;
    private final Function<Sale,Runnable> confirmation;
    private final Set<UUID> inFlight=ConcurrentHashMap.newKeySet();
    private final Map<UUID,Long> retryAfter=new ConcurrentHashMap<>();
    private volatile boolean closed;
    public SaleSettlement(MachineEngine engine,Consumer<Runnable> owner,BooleanSupplier alive,Logger log) {
        this(engine,owner,alive,log,s -> () -> {});
    }
    public SaleSettlement(MachineEngine engine,Consumer<Runnable> owner,BooleanSupplier alive,Logger log,Function<Sale,Runnable> confirmation) {
        this.engine=engine;this.owner=owner;this.alive=alive;this.log=log;this.confirmation=confirmation;
    }
    /** Read-only presentation query. Missing orders have completed, including stale UI snapshots. */
    public boolean routine(UUID id) {
        if(closed || !engine.ready()) return false;
        Sale current=engine.snapshot().sales().pending().get(id);
        return current==null || !retryAfter.containsKey(id) && (current.phase().equals("PENDING") || inFlight.contains(id)
                || !engine.snapshot().sales().pending().containsKey(id));
    }
    /** Global owner only. Rejected payments back off; ambiguous outcomes remain quarantined. */
    public void refresh(SalePayment payment) {
        if(closed || !alive.getAsBoolean() || !engine.ready()) return;
        var pending=engine.snapshot().sales().pending();retryAfter.keySet().retainAll(pending.keySet());
        for(Sale s:pending.values()) {
            if(!s.phase().equals("PENDING") || System.nanoTime()<retryAfter.getOrDefault(s.id(),0L) || !payment.supports(s.total()) || !inFlight.add(s.id())) continue;
            engine.transact(d -> SalesOutbox.sending(d,s.id())).whenComplete((sending,error) -> {
                if(error!=null || sending==null) {inFlight.remove(s.id());if(error!=null) failure(s,"persist payment intent",error);return;}
                if(closed || !alive.getAsBoolean()) {inFlight.remove(s.id());return;}
                owner.accept(() -> pay(sending,payment));
            });
        }
    }
    private void pay(Sale s,SalePayment payment) {
        if(closed || !alive.getAsBoolean()) {inFlight.remove(s.id());return;}
        try {
            Runnable notify=confirmation.apply(s);
            payment.depositAsync(s).whenComplete((result,error) -> complete(s,result,error,notify));
        }
        catch(Exception error) {failure(s,"uncertain Vault payment; verify economy ledger before admin recovery",error);inFlight.remove(s.id());return;}
    }
    private void complete(Sale s,SalePayment.Result result,Throwable paymentError,Runnable notify) {
        if(closed || !alive.getAsBoolean()) {inFlight.remove(s.id());return;}
        if(paymentError!=null) {failure(s,"uncertain payment; verify economy ledger before admin recovery",paymentError);inFlight.remove(s.id());return;}
        if(result==null || result==SalePayment.Result.UNKNOWN) {
            log.severe("Uncertain auto-sale; request="+s.id()+", machine="+s.machine()+", payee="+s.payee()+", coins="+s.total()+"; no automatic retry; verify economy ledger before /genlite sales resolve");
            inFlight.remove(s.id());return;
        }
        engine.transact(d -> {
            boolean present=d.sales.containsKey(s.id());
            if(result==SalePayment.Result.SUCCESS) SalesOutbox.acknowledge(d,s.id());else SalesOutbox.rejected(d,s.id());return present;
        }).whenComplete((v,error) -> {
            if(result==SalePayment.Result.REJECTED) {
                retryAfter.put(s.id(),System.nanoTime()+TimeUnit.SECONDS.toNanos(30));
                log.warning("Vault rejected auto-sale; request="+s.id()+", payee="+s.payee()+", coins="+s.total()+"; retry after 30s with unchanged payload");
            }
            if(error!=null) failure(s,"persist payment result; unresolved SENDING requires ledger verification",error);
            else if(Boolean.TRUE.equals(v) && result==SalePayment.Result.SUCCESS && !closed && alive.getAsBoolean()) {
                try {notify.run();} catch(Exception noticeError) {failure(s,"notify confirmed income (payment already saved)",noticeError);}
            }
            inFlight.remove(s.id());
        });
    }
    public CompletableFuture<Void> resolve(UUID id,boolean received) {
        if(closed || !inFlight.add(id)) return CompletableFuture.failedFuture(new IllegalArgumentException("busy"));
        return engine.transact(d -> {SalesOutbox.resolve(d,id,received);return (Void)null;}).whenComplete((v,error) -> {
            inFlight.remove(id);if(error==null) {retryAfter.remove(id);log.warning("Admin resolved auto-sale request="+id+", decision="+(received?"received":"retry"));}
        });
    }
    private void failure(Sale s,String step,Throwable error) {log.log(Level.SEVERE,"Auto-sale "+step+"; request="+s.id()+", machine="+s.machine()+", payee="+s.payee()+", coins="+s.total(),error);}
    @Override public void close() {closed=true;retryAfter.clear();inFlight.clear();}
}
