package cn.genlite.domain;

import cn.genlite.config.LogisticsConfiguration;
import cn.genlite.storage.AtomicStateFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.math.BigInteger;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.*;
import static org.junit.jupiter.api.Assertions.*;

class WarehouseOutboxTest {
    @TempDir Path directory;
    Rules rules() throws Exception {return new Rules(TestRules.load().types(),45,LogisticsConfiguration.load(Path.of("src/main/resources/logistics.yml")));}
    Machine core() {return Machine.create(TestRules.pos(0,64,0),TestRules.HOME,TestRules.PLAYER,"resource_collector",1);}
    Machine generator(Machine core,int buffer) {return Machine.create(TestRules.pos(1,64,0),TestRules.HOME,TestRules.PLAYER,"timber_generator",1).settings(1,false,false,false,core.id()).output(OutputMode.COLLECTOR).contents(20,0,buffer,Map.of());}
    WorldState.Draft draft(Machine... machines) {var d=WorldState.empty().draft();for(var m:machines) d.machines.put(m.id(),m);return d;}
    @Test void cutoverMovesExactLegacyStockToDurableBatchAndCannotRepeat() throws Exception {
        var d=draft();BigInteger huge=BigInteger.TEN.pow(50);d.warehouses.put(TestRules.HOME,Map.of("minecraft:oak_log",huge));
        WarehouseOutbox.activate(d,45);assertTrue(d.externalWarehouse);assertTrue(d.warehouses.isEmpty());
        var delivery=d.warehouseDeliveries.values().iterator().next();assertEquals(huge,delivery.amounts().get("minecraft:oak_log"));assertTrue(delivery.migration());assertEquals(45,delivery.legacySlots());
        var file=new AtomicStateFile(directory.resolve("machines.json"));file.write(d.freeze());var loaded=file.read();
        assertEquals(2,loaded.schemaVersion());assertEquals(d.freeze(),loaded);var retry=loaded.draft();WarehouseOutbox.activate(retry,45);
        assertEquals(delivery,retry.warehouseDeliveries.get(delivery.id()));assertEquals(1,retry.warehouseDeliveries.size());StateValidation.check(retry.freeze(),rules());
    }
    @Test void migrationBlocksOutputUntilAcknowledgedThenOnePendingBatchPausesGenerator() throws Exception {
        var c=core();var g=generator(c,12);var d=draft(c,g);var r=rules();var active=Set.of(c.id(),g.id());
        d.warehouses.put(TestRules.HOME,Map.of("minecraft:oak_log",BigInteger.ONE));WarehouseOutbox.activate(d,45);
        assertTrue(Production.transfer(d,r,active).isEmpty());assertEquals(12,d.machines.get(g.id()).buffer());
        UUID migrated=d.warehouseDeliveries.keySet().iterator().next();WarehouseOutbox.acknowledge(d,migrated);
        assertEquals(TestRules.HOME,d.warehouseImports.get(migrated).home());assertEquals(BigInteger.ONE,d.warehouseImports.get(migrated).amounts().get("minecraft:oak_log"));
        assertTrue(Production.transfer(d,r,active).isEmpty());assertEquals(0,d.machines.get(g.id()).buffer());
        assertTrue(d.warehouses.isEmpty());assertEquals(1,d.warehouseDeliveries.size());assertTrue(d.questCounters.isEmpty());
        assertEquals("paused",Production.status(d.machines.get(g.id()),r,d.freeze(),active));
        d.machines.put(g.id(),d.machines.get(g.id()).contents(20,0,7,Map.of()));Production.transfer(d,r,active);
        assertEquals(7,d.machines.get(g.id()).buffer());assertEquals(1,d.warehouseDeliveries.size());
    }
    @Test void payloadAndIdSurviveLostAcknowledgementRestartAndSourceRemoval() throws Exception {
        var c=core();var g=generator(c,12);var d=draft(c,g);WarehouseOutbox.activate(d,45);Production.transfer(d,rules(),Set.of(c.id(),g.id()));
        var request=d.warehouseDeliveries.keySet().iterator().next();
        var items=Map.of("minecraft:oak_log",new WarehouseDelivery.Item("AQ==",64));WarehouseOutbox.encode(d,request,items);
        assertThrows(IllegalStateException.class,() -> WarehouseOutbox.encode(d,request,Map.of("minecraft:oak_log",new WarehouseDelivery.Item("Ag==",64))));
        // Receiver may have committed already. Source still owns the same request until a durable acknowledgement.
        var file=new AtomicStateFile(directory.resolve("machines.json"));file.write(d.freeze());var retry=file.read().draft();
        retry.machines.put(g.id(),retry.machines.get(g.id()).retirement(true));
        var pending=retry.warehouseDeliveries.get(request);assertEquals(items,pending.items());assertEquals(BigInteger.valueOf(12),pending.amounts().get("minecraft:oak_log"));
        var visual=WarehouseOutbox.acknowledge(retry,request);assertEquals(12,visual.amount());assertTrue(retry.warehouseDeliveries.isEmpty());
        assertEquals(12L,retry.questCounters.get(TestRules.HOME+"|genlite.transfer"));assertNull(WarehouseOutbox.acknowledge(retry,request));
        assertEquals(12L,retry.questCounters.get(TestRules.HOME+"|genlite.transfer"));
    }
    @Test void oldWarehouseWithdrawAndDepositAreDisabledAndPendingRefundBecomesParcel() throws Exception {
        var d=draft();d.warehouses.put(TestRules.HOME,Map.of("minecraft:oak_log",BigInteger.TEN));
        var stock=new ContainerStock(rules(),(h,p) -> true);var source=new ContainerStock.Source(ContainerStock.Kind.WAREHOUSE,TestRules.HOME,"minecraft:oak_log");
        var reserved=stock.reserve(d,TestRules.PLAYER,source,2);WarehouseOutbox.activate(d,45);
        assertThrows(IllegalStateException.class,() -> stock.reserve(d,TestRules.PLAYER,source,1));
        assertThrows(IllegalStateException.class,() -> stock.deposit(d,TestRules.PLAYER,source,1));
        stock.restore(d,source,reserved);assertTrue(d.warehouses.isEmpty());assertEquals("WAITING",d.parcels.get(reserved.id()).phase());
        assertEquals(BigInteger.valueOf(8),d.warehouseDeliveries.values().iterator().next().amounts().get("minecraft:oak_log"));
    }
    @Test void failedCutoverKeepsSourceAndSuccessfulCutoverCreatesBackup() throws Exception {
        Path path=directory.resolve("machines.json");var file=new AtomicStateFile(path);var d=draft();d.warehouses.put(TestRules.HOME,Map.of("minecraft:oak_log",BigInteger.TEN));file.write(d.freeze());
        var log=Logger.getAnonymousLogger();log.setLevel(Level.OFF);var engine=new MachineEngine(file,rules(),log);
        try {
            engine.start().get(5,TimeUnit.SECONDS);var before=engine.snapshot();Path tmp=path.resolveSibling("machines.json.tmp");Files.createDirectory(tmp);
            assertThrows(ExecutionException.class,() -> engine.transact(next -> {WarehouseOutbox.activate(next,45);return null;}).get());
            assertEquals(before,engine.snapshot());assertEquals(before,file.read());assertFalse(engine.ready());Files.delete(tmp);
        } finally {engine.close();}
        var restarted=new MachineEngine(file,rules(),log);
        try {
            restarted.start().get(5,TimeUnit.SECONDS);restarted.transact(next -> {WarehouseOutbox.activate(next,45);return null;}).get();
            assertTrue(Files.exists(path.resolveSibling("machines.json.before-playervault.bak")));assertTrue(restarted.snapshot().warehouseLink().enabled());
            assertEquals(BigInteger.TEN,new AtomicStateFile(path.resolveSibling("machines.json.before-playervault.bak")).read().warehouses().get(TestRules.HOME).get("minecraft:oak_log"));
        } finally {restarted.close();}
    }
    @Test void transferVisualAndQuestCounterPublishOnlyAfterDurableAcknowledgement() throws Exception {
        var c=core();var g=generator(c,12);var d=draft(c,g);WarehouseOutbox.activate(d,45);Production.transfer(d,rules(),Set.of(c.id(),g.id()));
        Path path=directory.resolve("machines.json");var file=new AtomicStateFile(path);file.write(d.freeze());var log=Logger.getAnonymousLogger();log.setLevel(Level.OFF);
        var engine=new MachineEngine(file,rules(),log);
        try {
            engine.start().get(5,TimeUnit.SECONDS);UUID request=engine.snapshot().warehouseLink().pending().keySet().iterator().next();assertTrue(engine.drainCollectorTransfers().isEmpty());
            engine.acknowledgeWarehouse(request).get();assertEquals(12,engine.drainCollectorTransfers().getFirst().amount());
            engine.acknowledgeWarehouse(request).get();assertTrue(engine.drainCollectorTransfers().isEmpty());assertEquals(engine.snapshot(),file.read());
        } finally {engine.close();}
    }
}
