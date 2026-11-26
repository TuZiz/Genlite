package cn.genlite.domain;

import cn.genlite.config.LogisticsConfiguration;
import cn.genlite.storage.AtomicStateFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class LogisticsNetworkTest {
    @TempDir Path temporary;
    private Rules rules() throws Exception {return new Rules(TestRules.load().types(),45,LogisticsConfiguration.load(Path.of("src/main/resources/logistics.yml")));}
    private Machine at(String type,int level,int x,int y,int z) {return Machine.create(TestRules.pos(x,y,z),TestRules.HOME,TestRules.PLAYER,type,level);}
    private WorldState.Draft draft(Machine... machines) {var d=WorldState.empty().draft();for(var m:machines)d.machines.put(m.id(),m);return d;}
    @Test void requiresManualBindingRetainsChoiceAndFallsBackWithoutRebinding() throws Exception {
        var r=rules();var a=at("resource_collector",1,0,64,0);var b=at("resource_collector",1,7,64,0);var g=at("timber_generator",1,2,64,0);
        var d=draft(a,b,g);LogisticsNetwork.connect(d,r);assertNull(d.machines.get(g.id()).collector());
        var actions=new MachineActions(r,(h,p) -> true);actions.bind(d,g.id(),a.id(),TestRules.PLAYER);
        assertEquals(OutputMode.COLLECTOR,d.machines.get(g.id()).mode());
        var manual=d.machines.get(g.id()).output(OutputMode.DROP);d.machines.put(g.id(),manual);
        LogisticsNetwork.connect(d,r);assertEquals(manual,d.machines.get(g.id()));
        d.machines.put(a.id(),a.retirement(true));LogisticsNetwork.connect(d,r);
        assertNull(d.machines.get(g.id()).collector());assertEquals(OutputMode.DROP,d.machines.get(g.id()).mode());
        d.machines.put(b.id(),b.retirement(true));LogisticsNetwork.connect(d,r);
        assertNull(d.machines.get(g.id()).collector());assertEquals(OutputMode.DROP,d.machines.get(g.id()).mode());
    }
    @Test void manualBindingAllowsDistanceAndHeightButRejectsOtherIslandsAndWorlds() throws Exception {
        var r=rules();var c=at("resource_collector",1,0,64,0);
        assertTrue(r.inRange(at("timber_generator",1,8,68,-8),c));
        assertTrue(r.inRange(at("timber_generator",1,900,64,0),c));assertTrue(r.inRange(at("timber_generator",1,0,269,0),c));
        assertTrue(r.inRange(at("timber_generator",1,12,64,0),c.settings(2,false,false,false,null)));
        var foreign=Machine.create(TestRules.pos(1,64,0),UUID.randomUUID(),TestRules.PLAYER,"timber_generator",1);
        assertFalse(r.inRange(foreign,c));
        var world=Machine.create(new Position(UUID.randomUUID(),"other",0,64,0),TestRules.HOME,TestRules.PLAYER,"timber_generator",1);
        assertFalse(r.inRange(world,c));
    }
    @Test void transfersExactlyOnceToWarehouseAndRequiresLoadedCore() throws Exception {
        var r=rules();var c=at("resource_collector",1,0,64,0);var g=at("timber_generator",1,1,64,0).contents(8,0,12,Map.of());
        var d=draft(c,g);new MachineActions(r,(h,p) -> true).bind(d,g.id(),c.id(),TestRules.PLAYER);
        Production.transfer(d,r,Set.of(g.id()));assertEquals(12,d.machines.get(g.id()).buffer());
        var receipts=Production.transfer(d,r,Set.of(g.id(),c.id()));assertEquals(1,receipts.size());
        assertEquals(g.id(),receipts.getFirst().generator());assertEquals(c.id(),receipts.getFirst().collector());
        assertEquals(12,receipts.getFirst().amount());assertTrue(Production.transfer(d,r,Set.of(g.id(),c.id())).isEmpty());
        assertEquals(12,d.warehouses.get(g.home()).get("minecraft:oak_log").intValueExact());
        assertEquals(12L,d.questCounters.get(g.home()+"|genlite.transfer"));assertTrue(d.machines.get(c.id()).inventory().isEmpty());
        assertEquals(0,d.machines.get(g.id()).buffer());
    }
    @Test void fullWarehouseKeepsBufferAndPausesProductionWithoutDrops() throws Exception {
        var base=rules();var r=new Rules(base.types(),1,base.logistics());var c=at("resource_collector",1,0,64,0);
        var g=at("timber_generator",1,1,64,0).contents(8,0,12,Map.of());var d=draft(c,g);
        new MachineActions(r,(h,p) -> true).bind(d,g.id(),c.id(),TestRules.PLAYER);
        d.warehouses.put(g.home(),Map.of("minecraft:iron_ingot",java.math.BigInteger.ONE));
        Production.transfer(d,r,Set.of(g.id(),c.id()));assertEquals(12,d.machines.get(g.id()).buffer());assertTrue(d.parcels.isEmpty());
        assertEquals("paused",Production.status(d.machines.get(g.id()),r,d.freeze(),Set.of(g.id(),c.id())));
    }
    @Test void levelOneCoreAndNonMemberCannotUseSupply() throws Exception {
        var r=rules();var c=at("resource_collector",1,0,64,0);var d=draft(c);
        var actions=new MachineActions(r,(h,p) -> p.equals(TestRules.PLAYER));
        assertFalse(r.acceptsFuel(c));assertEquals(0,r.fuelSpace(c));
        assertThrows(IllegalArgumentException.class,() -> actions.deposit(d,c.id(),TestRules.PLAYER,"fuel",1,1));
        assertThrows(IllegalArgumentException.class,() -> actions.toggle(d,c.id(),TestRules.PLAYER,"supply"));
        assertThrows(IllegalArgumentException.class,() -> actions.upgrade(d,c.id(),UUID.randomUUID(),1));
    }
    @Test void unboundMachinesReceiveNeitherFuelNorTransferAndBindingSurvivesRepositioning() throws Exception {
        var r=rules();var c=at("resource_collector",2,0,64,0).contents(100,0,0,Map.of());
        var g=at("timber_generator",1,900,180,0).contents(0,0,12,Map.of());var d=draft(c,g);
        assertTrue(Production.transfer(d,r,Set.of(c.id(),g.id())).isEmpty());
        assertEquals(0,d.machines.get(g.id()).fuel());
        assertEquals(OutputMode.DROP,d.machines.get(g.id()).mode());
        var actions=new MachineActions(r,(h,p) -> p.equals(TestRules.PLAYER));
        assertThrows(IllegalArgumentException.class,() -> actions.bind(d,g.id(),c.id(),UUID.randomUUID()));
        actions.bind(d,g.id(),c.id(),TestRules.PLAYER);
        actions.dismantle(d,g.id(),TestRules.PLAYER);actions.cleared(d,g.id());var shell=d.machines.get(g.id());
        var restored=actions.unpack(d,TestRules.pos(1200,200,0),TestRules.HOME,TestRules.PLAYER,g.type(),g.id(),shell.shellToken());
        assertEquals(c.id(),restored.collector());assertEquals(OutputMode.COLLECTOR,restored.mode());
        var active=Set.of(c.id(),restored.id());
        d.machines.put(restored.id(),CoreEnergy.generate(d,restored,r,active));
        var fueled=d.machines.get(restored.id());assertEquals(0,fueled.fuel());assertEquals(99,d.machines.get(c.id()).fuel());
        d.machines.put(fueled.id(),fueled.contents(fueled.fuel(),0,12,Map.of()));
        assertEquals(1,Production.transfer(d,r,active).size());
        d.machines.put(c.id(),c.retirement(true));LogisticsNetwork.connect(d,r);
        assertNull(d.machines.get(restored.id()).collector());assertEquals(OutputMode.DROP,d.machines.get(restored.id()).mode());
        assertThrows(IllegalArgumentException.class,() -> actions.toggle(d,restored.id(),TestRules.PLAYER,"mode"));
    }
}
