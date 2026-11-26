package cn.genlite.integration;

import cn.genlite.domain.*;
import cn.genlite.platform.*;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

/** Global heartbeat discovers services/encodes items; all cutover, queue and acknowledgement writes own the state executor. */
public final class WarehouseDeliveryPump implements AutoCloseable {
    private final JavaPlugin plugin;
    private final MachineEngine engine;
    private final CraftItems items;
    private final GameTasks tasks;
    private final Set<UUID> busy=ConcurrentHashMap.newKeySet();
    private final Map<UUID,Long> retryAt=new ConcurrentHashMap<>(),loggedAt=new ConcurrentHashMap<>();
    private final AtomicBoolean activating=new AtomicBoolean();
    private volatile boolean closed;
    private long serviceLog;
    private final WarehouseServiceWait serviceWait=new WarehouseServiceWait();
    public WarehouseDeliveryPump(JavaPlugin plugin,MachineEngine engine,CraftItems items,GameTasks tasks) {this.plugin=plugin;this.engine=engine;this.items=items;this.tasks=tasks;}
    public void refresh() {
        if(closed || !engine.ready()) return;
        try {
            PlayerVaultClient client=PlayerVaultClient.find(plugin);
            boolean warn=serviceWait.warning(System.nanoTime(),client!=null);
            if(client==null) {
                if(engine.snapshot().warehouseLink().enabled() && warn) {
                    plugin.getLogger().warning("PlayerVault/DSB team service unavailable for at least 30 seconds after warehouse cutover; deliveries retained, legacy inventory remains disabled");
                }
                return;
            }
            if(!engine.snapshot().warehouseLink().enabled()) {
                if(activating.compareAndSet(false,true)) engine.transact(d -> {WarehouseOutbox.activate(d,engine.rules().warehouseSlots());return null;}).whenComplete((ignored,error) -> {
                    activating.set(false);
                    if(error!=null) plugin.getLogger().log(Level.SEVERE,"PlayerVault warehouse cutover failed; source inventory retained",error);
                    else plugin.getLogger().info("PlayerVault warehouse cutover durable; legacy stocks queued by island UUID, old storage closed");
                });
                return;
            }
            long now=System.nanoTime();int submitted=0;
            for(var delivery:engine.snapshot().warehouseLink().pending().values()) {
                if(submitted>=8) break;
                Long retry=retryAt.get(delivery.id());
                if(retry!=null && now-retry<0 || !busy.add(delivery.id())) continue;
                submitted++;dispatch(client,delivery);
            }
        } catch(ReflectiveOperationException|RuntimeException|LinkageError error) {
            if(serviceLog==0 || System.nanoTime()-serviceLog>TimeUnit.SECONDS.toNanos(60)) {
                serviceLog=System.nanoTime();plugin.getLogger().log(Level.WARNING,"PlayerVault warehouse gateway unavailable; source/outbox retained",error);
            }
        }
    }
    private void dispatch(PlayerVaultClient client,WarehouseDelivery delivery) {
        try {
            if(delivery.items().isEmpty()) {
                var encoded=WarehouseResourceEncoder.encode(delivery,items,client.existing(delivery.home()));
                engine.transact(d -> {WarehouseOutbox.encode(d,delivery.id(),encoded);return null;}).whenComplete((ignored,error) -> complete(delivery,error));
                return;
            }
            client.deliver(delivery).thenApply(ignored -> true).toCompletableFuture().orTimeout(10,TimeUnit.SECONDS).whenComplete((ignored,error) -> {
                if(error!=null) {complete(delivery,error);return;}
                if(closed || !tasks.alive() || !engine.ready()) {busy.remove(delivery.id());return;}
                engine.acknowledgeWarehouse(delivery.id()).whenComplete((acked,ackError) -> complete(delivery,ackError));
            });
        } catch(ReflectiveOperationException|RuntimeException|LinkageError error) {complete(delivery,error);}
    }
    private void complete(WarehouseDelivery delivery,Throwable error) {
        if(closed) return;
        if(error==null) {retryAt.remove(delivery.id());loggedAt.remove(delivery.id());}
        else {
            long now=System.nanoTime();retryAt.put(delivery.id(),now+TimeUnit.SECONDS.toNanos(5));
            Long previous=loggedAt.get(delivery.id());
            if(previous==null || now-previous>TimeUnit.SECONDS.toNanos(60)) {
                loggedAt.put(delivery.id(),now);
                plugin.getLogger().log(Level.WARNING,"Warehouse delivery pending retry: request="+delivery.id()+", home="+delivery.home()+", machine="+delivery.source()+", resources="+delivery.amounts()+"; same request/payload retained",error);
            }
        }
        busy.remove(delivery.id());
    }
    @Override public void close() {closed=true;busy.clear();retryAt.clear();loggedAt.clear();}
}
