import cn.genlite.config.MachineConfigurations;
import cn.genlite.domain.*;
import cn.genlite.storage.AtomicStateFile;
import cn.playervault.api.*;
import cn.playervault.config.CapacityPolicy;
import cn.playervault.storage.VaultLedger;
import java.math.BigInteger;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.*;

/** Offline integration probe: real source/target writers and atomic files; synthetic item bytes, no Bukkit server. */
public final class VerifyPlayerVaultConnection {
    static final Logger LOG=Logger.getAnonymousLogger();
    static final UUID HOME=UUID.randomUUID(),OWNER=UUID.randomUUID(),WORLD=UUID.randomUUID();
    static final UUID TARGET=WarehouseTarget.team(HOME).storageId();
    static MachineEngine source;static VaultLedger target;static Rules rules;static Path root;
    static void check(boolean value,String message) {if(!value) throw new AssertionError(message);}
    static <T> T await(CompletableFuture<T> future) throws Exception {return future.get(5,TimeUnit.SECONDS);}
    static Map<String,ResourceAmount> payload(WarehouseDelivery batch) {
        var result=new HashMap<String,ResourceAmount>();
        batch.amounts().forEach((id,n) -> {var item=batch.items().get(id);result.put(id,new ResourceAmount(new ResourceItem(id,item.payload(),item.maxStack()),n));});return result;
    }
    static WarehouseDelivery encode(WarehouseDelivery batch) throws Exception {
        var encoded=new HashMap<String,WarehouseDelivery.Item>();batch.amounts().keySet().forEach(id -> encoded.put(id,new WarehouseDelivery.Item("AQ==",64)));
        await(source.transact(d -> {WarehouseOutbox.encode(d,batch.id(),encoded);return null;}));return source.snapshot().warehouseLink().pending().get(batch.id());
    }
    static void start() throws Exception {
        source=new MachineEngine(new AtomicStateFile(root.resolve("machines.json")),rules,LOG);await(source.start());
        target=new VaultLedger(new cn.playervault.storage.AtomicStateFile(root.resolve("vaults.json")),new CapacityPolicy(1,100,6),LOG);await(target.start());
    }
    static void stop() throws Exception {
        if(source!=null) {source.close();source=null;}
        if(target!=null) {target.close();target.stopped().toCompletableFuture().get(5,TimeUnit.SECONDS);target=null;}
    }
    public static void main(String[] args) throws Exception {
        LOG.setLevel(Level.OFF);root=Path.of(args[0]);Files.createDirectories(root);
        rules=MachineConfigurations.read(Path.of(args[1])).rules();
        try {
            start();BigInteger legacy=BigInteger.TEN.pow(30);
            await(source.transact(d -> {d.warehouses.put(HOME,Map.of("minecraft:oak_log",legacy));return null;}));
            await(source.transact(d -> {WarehouseOutbox.activate(d,45);return null;}));
            var migration=encode(source.snapshot().warehouseLink().pending().values().iterator().next());
            await(target.importResources(TARGET,migration.id(),payload(migration),migration.legacySlots()));
            stop();start(); // Receiver committed, source acknowledgement was lost.
            var replay=source.snapshot().warehouseLink().pending().get(migration.id());
            await(target.importResources(TARGET,replay.id(),payload(replay),replay.legacySlots()));
            check(target.account(TARGET).stock().get("minecraft:oak_log").amount().equals(legacy),"Migration duplicated after lost acknowledgement");
            await(source.acknowledgeWarehouse(replay.id()));
            check(source.snapshot().warehouseLink().imported().containsKey(replay.id()),"Migration audit manifest missing");
            check(source.snapshot().warehouses().isEmpty() && source.snapshot().warehouseLink().pending().isEmpty(),"Source migration not acknowledged");
            var fill=new HashMap<String,ResourceAmount>();
            for(int i=0;i<44;i++) {String id="minecraft:fixture_"+i;fill.put(id,new ResourceAmount(new ResourceItem(id,"AQ==",64),BigInteger.ONE));}
            await(target.exchange(TARGET,UUID.randomUUID(),fill,Map.of()));
            var core=Machine.create(new Position(WORLD,"probe",0,64,0),HOME,OWNER,"resource_collector",1);
            var generator=Machine.create(new Position(WORLD,"probe",1,64,0),HOME,OWNER,"cobblestone_generator",1).output(OutputMode.WAREHOUSE).contents(20,0,7,Map.of());
            await(source.transact(d -> {d.machines.put(core.id(),core);d.machines.put(generator.id(),generator);WarehouseOutbox.stage(d,generator,"minecraft:cobblestone",core);return null;}));
            var production=encode(source.snapshot().warehouseLink().pending().values().iterator().next());
            boolean full=false;
            try {await(target.exchange(TARGET,production.id(),payload(production),Map.of()));} catch(ExecutionException error) {full="full".equals(error.getCause().getMessage());}
            check(full,"Full target unexpectedly accepted a new resource");
            check(source.snapshot().warehouseLink().pending().containsKey(production.id()),"Full target lost source batch");
            check(source.drainCollectorTransfers().isEmpty(),"Particle emitted before target commit");
            await(target.exchange(TARGET,UUID.randomUUID(),Map.of(),Map.of("minecraft:fixture_0",BigInteger.ONE)));
            await(target.exchange(TARGET,production.id(),payload(production),Map.of()));
            Path tmp=root.resolve("machines.json.tmp");Files.createDirectory(tmp);boolean failed=false;
            try {await(source.acknowledgeWarehouse(production.id()));} catch(ExecutionException expected) {failed=true;}
            check(failed && source.snapshot().warehouseLink().pending().containsKey(production.id()),"Source ack write failure lost pending batch");
            check(source.drainCollectorTransfers().isEmpty(),"Failed source ack emitted visual");
            stop();Files.delete(tmp);start();
            var retry=source.snapshot().warehouseLink().pending().get(production.id());
            await(target.exchange(TARGET,retry.id(),payload(retry),Map.of()));await(source.acknowledgeWarehouse(retry.id()));
            check(target.account(TARGET).stock().get("minecraft:cobblestone").amount().equals(BigInteger.valueOf(7)),"Production duplicated after restart");
            check(source.drainCollectorTransfers().getFirst().amount()==7,"Successful retry visual missing");
            check(source.snapshot().questCounters().get(HOME+"|genlite.transfer")==7,"Transfer teaching counter not committed exactly once");
            check(source.snapshot().warehouseLink().pending().isEmpty(),"Final source outbox not drained");
            System.out.println("PASS: legacy migration/lost ack; full target/backpressure; source ack write failure; both writers restart; replay dedup; durable quest+visual");
        } finally {stop();}
    }
}
