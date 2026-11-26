package cn.genlite.integration;

import cn.genlite.config.*;
import cn.genlite.domain.*;
import cn.genlite.storage.AtomicStateFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.*;
import static org.junit.jupiter.api.Assertions.*;

class SaleSettlementTest {
    @Test void asyncPaymentReturnsImmediatelyAndOnlyDurableSuccessNotifiesOnce() throws Exception {
        try(var f=new Fixture()) {
            f.settlement.close();
            var paid=new CompletableFuture<SalePayment.Result>();var notices=new LinkedBlockingQueue<UUID>();
            var settlement=new SaleSettlement(f.engine,f.owner::add,() -> true,log,s -> () -> notices.add(s.id()));
            var gateway=new SalePayment() {
                public boolean supports(BigDecimal amount) {return true;}
                public Result deposit(Sale sale) {throw new AssertionError("Must use async API");}
                public CompletionStage<Result> depositAsync(Sale sale) {return paid;}
            };
            try {
                settlement.refresh(gateway);Objects.requireNonNull(f.owner.poll(5,TimeUnit.SECONDS)).run();
                assertTrue(notices.isEmpty());assertEquals("SENDING",f.engine.snapshot().sales().pending().get(f.sale.id()).phase());
                assertTrue(settlement.routine(f.sale.id()),"live asynchronous payment is normal settlement");
                settlement.refresh(gateway);assertTrue(f.owner.isEmpty());
                paid.complete(SalePayment.Result.SUCCESS);assertEquals(f.sale.id(),notices.poll(5,TimeUnit.SECONDS));
                assertTrue(f.file.read().sales().pending().isEmpty());
                assertTrue(settlement.routine(f.sale.id()),"a UI holding a pre-ack snapshot must not flash an alert after completion");
                settlement.refresh(gateway);assertTrue(notices.isEmpty());
            } finally {settlement.close();}
        }
    }
    @TempDir Path temporary;
    private final Logger log=Logger.getLogger("sale-test-"+UUID.randomUUID());
    private Rules rules() throws Exception {
        return new Rules(MachineConfigurations.read(Path.of("src/main/resources/genlite")).rules().types(),45,LogisticsConfiguration.load(Path.of("src/main/resources/logistics.yml")));
    }
    private final class Fixture implements AutoCloseable {
        final Path path=temporary.resolve("state.json");final AtomicStateFile file=new AtomicStateFile(path);
        final MachineEngine engine;final Sale sale;final LinkedBlockingQueue<Runnable> owner=new LinkedBlockingQueue<>();
        final SaleSettlement settlement;
        final LinkedBlockingQueue<UUID> notices=new LinkedBlockingQueue<>();
        Fixture() throws Exception {
            log.setLevel(Level.OFF);var r=rules();var d=WorldState.empty().draft();
            var g=Machine.create(new Position(UUID.randomUUID(),"test",0,64,0),UUID.randomUUID(),UUID.randomUUID(),"timber_generator",3).contents(64,0,0,Map.of()).output(OutputMode.AUTO_SELL);
            d.machines.put(g.id(),SalesOutbox.generate(d,g,r,Set.of(g.id()),new SalePrices(Map.of("minecraft:oak_log",new BigDecimal("0.5")))));
            sale=d.sales.values().iterator().next();file.read();file.write(d.freeze());
            engine=new MachineEngine(file,r,log);engine.start().get(5,TimeUnit.SECONDS);
            settlement=new SaleSettlement(engine,owner::add,() -> true,log,s -> () -> notices.add(s.id()));
            assertTrue(settlement.routine(sale.id()),"new queued PENDING is normal settlement");
        }
        void dispatch(SalePayment payment) throws Exception {settlement.refresh(payment);Runnable run=owner.poll(5,TimeUnit.SECONDS);assertNotNull(run);run.run();barrier();}
        void barrier() throws Exception {engine.transact(d -> null).get(5,TimeUnit.SECONDS);}
        @Override public void close() {settlement.close();engine.close();}
    }
    private SalePayment payment(java.util.function.Function<Sale,SalePayment.Result> action) {
        return new SalePayment() {public boolean supports(BigDecimal n) {return true;}public Result deposit(Sale s) {return action.apply(s);}};
    }
    @Test void paymentSeesDurableIntentAndSuccessfulReceiptCannotPayTwice() throws Exception {
        try(var f=new Fixture()) {
            var calls=new AtomicInteger();var gateway=payment(s -> {
                calls.incrementAndGet();try {assertEquals("SENDING",f.file.read().sales().pending().get(s.id()).phase());}catch(Exception e) {throw new RuntimeException(e);}
                assertEquals(f.sale.total(),s.total());return SalePayment.Result.SUCCESS;
            });
            f.settlement.refresh(gateway);f.settlement.refresh(gateway);
            assertNotNull(f.owner.poll(5,TimeUnit.SECONDS));
            // The callback was held by global while subsequent heartbeats observed the in-flight intent.
            assertEquals("SENDING",f.file.read().sales().pending().get(f.sale.id()).phase());assertEquals(0,calls.get());
            // Use a fresh callback execution for the held task.
            f.settlement.close();
            // A restart with an intent must not pay, even if the previous callback never ran.
            var restarted=new SaleSettlement(f.engine,f.owner::add,() -> true,log);restarted.refresh(gateway);assertEquals(0,calls.get());restarted.close();
        }
        // Separate normal successful cycle, including repeated refresh after acknowledgement.
        Path second=temporary.resolve("second");Files.createDirectory(second);
        var d=WorldState.empty().draft();var r=rules();var m=Machine.create(new Position(UUID.randomUUID(),"test",1,64,0),UUID.randomUUID(),UUID.randomUUID(),"timber_generator",3).contents(64,0,0,Map.of()).output(OutputMode.AUTO_SELL);
        d.machines.put(m.id(),SalesOutbox.generate(d,m,r,Set.of(m.id()),new SalePrices(Map.of("minecraft:oak_log",new BigDecimal("0.5")))));
        var file=new AtomicStateFile(second.resolve("state.json"));file.read();file.write(d.freeze());
        var engine=new MachineEngine(file,r,log);engine.start().get(5,TimeUnit.SECONDS);
        var queue=new LinkedBlockingQueue<Runnable>();var calls=new AtomicInteger();var settlement=new SaleSettlement(engine,queue::add,() -> true,log);
        try {
            var gateway=payment(s -> {calls.incrementAndGet();try {assertEquals("SENDING",file.read().sales().pending().get(s.id()).phase());}catch(Exception e) {throw new RuntimeException(e);}return SalePayment.Result.SUCCESS;});
            settlement.refresh(gateway);Objects.requireNonNull(queue.poll(5,TimeUnit.SECONDS)).run();engine.transact(x -> null).get(5,TimeUnit.SECONDS);
            for(int i=0;i<5;i++) settlement.refresh(gateway);
            assertEquals(1,calls.get());assertTrue(engine.snapshot().sales().pending().isEmpty());assertEquals(new BigDecimal("1.0"),engine.snapshot().sales().income().get(m.id()));
        } finally {settlement.close();engine.close();}
    }
    @Test void ambiguousPaymentSurvivesRestartAndRequiresExplicitRecovery() throws Exception {
        try(var f=new Fixture()) {
            var calls=new AtomicInteger();var ambiguous=payment(s -> {calls.incrementAndGet();throw new IllegalStateException("response lost after provider may have credited");});
            f.dispatch(ambiguous);for(int i=0;i<5;i++) f.settlement.refresh(ambiguous);
            assertEquals(1,calls.get());assertEquals("SENDING",f.file.read().sales().pending().get(f.sale.id()).phase());
            assertTrue(f.notices.isEmpty());
            assertFalse(f.settlement.routine(f.sale.id()),"ambiguous payment must remain a warning");
            f.settlement.close();f.engine.close();
            var restart=new MachineEngine(f.file,rules(),log);restart.start().get(5,TimeUnit.SECONDS);
            var queue=new LinkedBlockingQueue<Runnable>();var settlement=new SaleSettlement(restart,queue::add,() -> true,log);
            try {
                settlement.refresh(ambiguous);assertTrue(queue.isEmpty());assertEquals(1,calls.get());
                assertFalse(settlement.routine(f.sale.id()),"restart SENDING is awaiting verification, not a live payment");
                settlement.resolve(f.sale.id(),true).get(5,TimeUnit.SECONDS);settlement.refresh(ambiguous);
                assertEquals(f.sale.total(),restart.snapshot().sales().income().get(f.sale.machine()));assertEquals(1,calls.get());
                assertThrows(ExecutionException.class,() -> settlement.resolve(f.sale.id(),true).get(5,TimeUnit.SECONDS));
            } finally {settlement.close();restart.close();}
        }
    }
    @Test void definiteRejectionCanRetryIdenticalPayloadButBacksOffInThisSession() throws Exception {
        try(var f=new Fixture()) {
            var calls=new AtomicInteger();var reject=payment(s -> {calls.incrementAndGet();assertEquals(f.sale,s.phase("PENDING"));return SalePayment.Result.REJECTED;});
            f.dispatch(reject);assertEquals(f.sale,f.engine.snapshot().sales().pending().get(f.sale.id()));
            assertTrue(f.notices.isEmpty());
            assertFalse(f.settlement.routine(f.sale.id()),"payment rejection/backoff is a warning");
            f.settlement.refresh(reject);assertEquals(1,calls.get());assertTrue(f.owner.isEmpty());
            f.settlement.close();var settlement=new SaleSettlement(f.engine,f.owner::add,() -> true,log);
            try {
                settlement.refresh(payment(s -> {calls.incrementAndGet();assertEquals(f.sale,s.phase("PENDING"));return SalePayment.Result.SUCCESS;}));
                Objects.requireNonNull(f.owner.poll(5,TimeUnit.SECONDS)).run();f.barrier();assertEquals(2,calls.get());assertTrue(f.engine.snapshot().sales().pending().isEmpty());
            } finally {settlement.close();}
        }
    }
    @Test void failedReceiptSaveAfterPaymentQuarantinesThePersistedIntent() throws Exception {
        try(var f=new Fixture()) {
            var calls=new AtomicInteger();f.settlement.refresh(payment(s -> {
                calls.incrementAndGet();try {Files.createDirectory(f.path.resolveSibling("state.json.tmp"));}catch(Exception e) {throw new RuntimeException(e);}return SalePayment.Result.SUCCESS;
            }));Objects.requireNonNull(f.owner.poll(5,TimeUnit.SECONDS)).run();
            // Wait on an already accepted state task, rather than relying on a timing sleep.
            try {f.barrier();}catch(ExecutionException expected) { /* persistence intentionally faulted */ }
            assertEquals(1,calls.get());assertEquals("SENDING",f.file.read().sales().pending().get(f.sale.id()).phase());
            f.settlement.refresh(payment(s -> {fail("Must not pay a faulted engine");return null;}));
            assertFalse(f.engine.ready());assertTrue(f.owner.isEmpty());
            assertTrue(f.notices.isEmpty());
            assertFalse(f.settlement.routine(f.sale.id()),"failed persistence must not appear as healthy settlement");
        }
    }
}
