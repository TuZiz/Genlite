package cn.genlite.domain;

import cn.genlite.config.LogisticsConfiguration;
import cn.genlite.storage.AtomicStateFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.*;
import static org.junit.jupiter.api.Assertions.*;

class CoreEnergyTest {
    @TempDir Path root;
    private Rules rules() throws Exception {return new Rules(TestRules.load().types(),45,LogisticsConfiguration.load(Path.of("src/main/resources/logistics.yml")));}
    private Machine core(int energy) {return Machine.create(TestRules.pos(0,64,0),TestRules.HOME,TestRules.PLAYER,"resource_collector",2).contents(energy,0,0,Map.of());}
    private Machine generator(String type,int ownFuel,Machine c) {
        return Machine.create(TestRules.pos(type.equals("iron_generator")?2:1,64,0),TestRules.HOME,TestRules.PLAYER,type,1)
                .contents(ownFuel,0,0,Map.of()).settings(1,false,false,true,c.id());
    }
    private WorldState.Draft draft(Machine... machines) {var d=WorldState.empty().draft();for(var m:machines)d.machines.put(m.id(),m);return d;}
    @Test void sharedEnergyIsDebitedPerActualOutputAndNeverAddedToGenerator() throws Exception {
        var r=rules();var c=core(3);var wood=generator("timber_generator",70,c);var iron=generator("iron_generator",80,c);
        var d=draft(c,wood,iron);var active=Set.of(c.id(),wood.id(),iron.id());
        var a=CoreEnergy.generate(d,wood,r,active);d.machines.put(a.id(),a);
        assertEquals(70,a.fuel());assertEquals(1,a.buffer());assertEquals(2,d.machines.get(c.id()).fuel());
        var b=CoreEnergy.generate(d,iron,r,active);d.machines.put(b.id(),b);
        assertEquals(80,b.fuel());assertEquals(1,b.buffer());assertEquals(0,d.machines.get(c.id()).fuel());
        assertEquals("no_fuel",Production.status(a,r,d.freeze(),active));
        assertEquals(a,CoreEnergy.generate(d,a,r,active));assertEquals(3L,d.questCounters.get(c.home()+"|genlite.energy"));
        assertEquals(2,Production.transfer(d,r,active).size());assertTrue(Production.transfer(d,r,active).isEmpty());
    }
    @Test void disabledPausedUnloadedAndFullStorageNeverBurnEnergy() throws Exception {
        var r=rules();var c=core(8);var g=generator("timber_generator",50,c);
        for(Machine unavailable:List.of(c.supply(true),c.settings(2,true,false,false,null))) {
            var d=draft(unavailable,g);var active=Set.of(c.id(),g.id());
            assertEquals("paused",Production.status(g,r,d.freeze(),active));assertEquals(g,CoreEnergy.generate(d,g,r,active));
            assertEquals(8,d.machines.get(c.id()).fuel());
        }
        var d=draft(c,g);assertEquals("paused",Production.status(g,r,d.freeze(),Set.of(g.id())));
        assertEquals(g,CoreEnergy.generate(d,g,r,Set.of(g.id())));
        var full=new Rules(r.types(),1,r.logistics());d.warehouses.put(c.home(),Map.of("minecraft:iron_ingot",java.math.BigInteger.ONE));
        assertEquals("paused",Production.status(g,full,d.freeze(),Set.of(c.id(),g.id())));assertEquals(8,d.machines.get(c.id()).fuel());
    }
    @Test void levelOneAndInvalidBindingKeepLocalFuelWhileDropModeStillUsesBoundEnergy() throws Exception {
        var r=rules();var c=core(8).settings(1,false,false,false,null);var g=generator("timber_generator",10,c);var d=draft(c,g);
        assertEquals(9,CoreEnergy.generate(d,g,r,Set.of(g.id(),c.id())).fuel());assertEquals(8,d.machines.get(c.id()).fuel());
        d.machines.put(c.id(),c.settings(2,false,false,false,null));
        assertEquals(10,CoreEnergy.generate(d,g.output(OutputMode.DROP),r,Set.of(g.id(),c.id())).fuel());assertEquals(7,d.machines.get(c.id()).fuel());
        d.machines.put(c.id(),c.retirement(true));assertEquals(9,CoreEnergy.generate(d,g,r,Set.of(g.id())).fuel());
    }
    @Test void migrationConvertsOldWholeFuelExactlyOnceAndKeepsRemovedShells() throws Exception {
        var r=rules();var c=core(3);var shell=core(5).retirement(true);var g=generator("timber_generator",13,c);
        var legacy=new WorldState(1,Map.of(c.id(),c,shell.id(),shell,g.id(),g),Map.of(),Map.of(),Map.of(),Map.of(),0);
        var migrated=CoreEnergy.migrate(legacy,r);assertEquals(24,migrated.machines().get(c.id()).fuel());
        assertEquals(40,migrated.machines().get(shell.id()).fuel());assertEquals(13,migrated.machines().get(g.id()).fuel());
        assertEquals(migrated,CoreEnergy.migrate(migrated,r));
        var storage=new AtomicStateFile(root.resolve("state.json"));storage.write(migrated);assertEquals(migrated,storage.read());
        var oldJson=Files.readString(root.resolve("state.json")).replaceAll(",?\\s*\"coreEnergyVersion\"\\s*:\\s*1","");
        Files.writeString(root.resolve("old.json"),oldJson);assertEquals(0,new AtomicStateFile(root.resolve("old.json")).read().coreEnergyVersion());
    }
    @Test void fractionalEnergyIsPreservedWhenWithdrawingPackingAndRestoringFuel() throws Exception {
        var r=rules();var c=core(23);var d=draft(c);var stock=new ContainerStock(r,(h,p)->true);
        var source=new ContainerStock.Source(ContainerStock.Kind.FUEL,c.id(),"genlite:fuel");
        var parcel=stock.reserve(d,TestRules.PLAYER,source,64);assertEquals(2,parcel.amount());assertEquals(7,d.machines.get(c.id()).fuel());
        stock.restore(d,source,parcel);assertEquals(23,d.machines.get(c.id()).fuel());
        var actions=new MachineActions(r,(h,p)->true);actions.dismantle(d,c.id(),TestRules.PLAYER);actions.cleared(d,c.id());var shell=d.machines.get(c.id());
        var restored=actions.unpack(d,TestRules.pos(0,64,1),TestRules.HOME,TestRules.PLAYER,c.type(),c.id(),shell.shellToken());
        assertEquals(23,restored.fuel());stock.deposit(d,TestRules.PLAYER,new ContainerStock.Source(ContainerStock.Kind.FUEL,restored.id(),"genlite:fuel"),1);
        assertEquals(31,d.machines.get(restored.id()).fuel());assertEquals(8,r.fuelUnits(restored));
    }
    @Test void failedDurableCommitPublishesNeitherOutputNorEnergyDebit() throws Exception {
        var r=rules();var c=core(8);var g=generator("timber_generator",20,c);Path path=root.resolve("atomic.json");
        var storage=new AtomicStateFile(path);storage.write(draft(c,g).freeze());var log=Logger.getAnonymousLogger();log.setLevel(Level.OFF);
        var engine=new MachineEngine(storage,r,log);
        try {
            engine.start().get(5,TimeUnit.SECONDS);var before=engine.snapshot();Files.createDirectory(path.resolveSibling("atomic.json.tmp"));
            assertThrows(ExecutionException.class,()->engine.transact(d->{d.machines.put(g.id(),CoreEnergy.generate(d,g,r,Set.of(c.id(),g.id())));return null;}).get(5,TimeUnit.SECONDS));
            assertEquals(before,engine.snapshot());assertEquals(before,storage.read());assertTrue(engine.drainCollectorTransfers().isEmpty());
        } finally {engine.close();}
    }
    @Test void engineStartupBacksUpLegacyWholeFuelAndDoesNotMultiplyAgainAfterRestart() throws Exception {
        var r=rules();var c=core(3);Path path=root.resolve("legacy.json");var storage=new AtomicStateFile(path);
        storage.write(new WorldState(1,Map.of(c.id(),c),Map.of(),Map.of(),Map.of(),Map.of(),0));
        var log=Logger.getAnonymousLogger();log.setLevel(Level.OFF);
        for(int i=0;i<2;i++) {
            var engine=new MachineEngine(storage,r,log);
            try {engine.start().get(5,TimeUnit.SECONDS);assertEquals(24,engine.snapshot().machines().get(c.id()).fuel());}
            finally {engine.close();}
        }
        var backup=new AtomicStateFile(path.resolveSibling("legacy.json.before-core-energy.bak")).read();
        assertEquals(0,backup.coreEnergyVersion());assertEquals(3,backup.machines().get(c.id()).fuel());
    }
}
