package cn.genlite.domain;

import cn.genlite.config.LogisticsConfiguration;
import cn.genlite.storage.AtomicStateFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AutoSalesTest {
    @TempDir Path temporary;
    private Rules rules() throws Exception {return new Rules(TestRules.load().types(),45,LogisticsConfiguration.load(Path.of("src/main/resources/logistics.yml")));}
    private SalePrices prices() {return new SalePrices(Map.of("minecraft:oak_log",new BigDecimal("0.5")));}
    private WorldState.Draft draft(Machine... machines) {var d=WorldState.empty().draft();for(var m:machines)d.machines.put(m.id(),m);return d;}
    @Test void unlockAtThreeWithoutCoreAndRetainExitWhenMarketDisappears() throws Exception {
        var r=rules();var g=TestRules.machine("timber_generator",2,64);var d=draft(g);
        var actions=new MachineActions(r,(h,p) -> true,this::prices);
        assertEquals("collector-required",assertThrows(IllegalArgumentException.class,() -> actions.toggle(d,g.id(),TestRules.PLAYER,"mode")).getMessage());
        actions.upgrade(d,g.id(),TestRules.PLAYER,2);actions.toggle(d,g.id(),TestRules.PLAYER,"mode");
        assertEquals(OutputMode.AUTO_SELL,d.machines.get(g.id()).mode());
        LogisticsNetwork.connect(d,r);assertEquals(OutputMode.AUTO_SELL,d.machines.get(g.id()).mode());
        new MachineActions(r,(h,p) -> true).toggle(d,g.id(),TestRules.PLAYER,"mode");assertEquals(OutputMode.DROP,d.machines.get(g.id()).mode());
        assertEquals("sale-unavailable",assertThrows(IllegalArgumentException.class,() -> new MachineActions(r,(h,p) -> true).toggle(d,g.id(),TestRules.PLAYER,"mode")).getMessage());
    }
    @Test void boundModeCyclesAndCoreRemovalDoesNotCancelSelling() throws Exception {
        var r=rules();var g=TestRules.machine("timber_generator",3,64);var c=Machine.create(TestRules.pos(5,64,0),g.home(),g.owner(),"resource_collector",2);
        var d=draft(g,c);var actions=new MachineActions(r,(h,p) -> true,this::prices);
        actions.bind(d,g.id(),c.id(),g.owner());assertEquals(OutputMode.COLLECTOR,d.machines.get(g.id()).mode());
        actions.toggle(d,g.id(),g.owner(),"mode");assertEquals(OutputMode.AUTO_SELL,d.machines.get(g.id()).mode());
        d.machines.put(c.id(),c.retirement(true));LogisticsNetwork.connect(d,r);
        assertEquals(OutputMode.AUTO_SELL,d.machines.get(g.id()).mode());assertNull(d.machines.get(g.id()).collector());
        actions.toggle(d,g.id(),g.owner(),"mode");assertEquals(OutputMode.DROP,d.machines.get(g.id()).mode());
        d.machines.put(c.id(),c);actions.bind(d,g.id(),c.id(),g.owner());
        actions.toggle(d,g.id(),g.owner(),"mode");actions.toggle(d,g.id(),g.owner(),"mode");actions.toggle(d,g.id(),g.owner(),"mode");
        assertEquals(OutputMode.COLLECTOR,d.machines.get(g.id()).mode());
    }
    @Test void onlyNewOutputSoldWithExistingLocalAndSharedEnergyRules() throws Exception {
        var r=rules();
        for(boolean bound:List.of(false,true)) {
            var g=TestRules.machine("timber_generator",3,64).output(OutputMode.AUTO_SELL).contents(64,0,7,Map.of());
            var c=Machine.create(TestRules.pos(5,64,0),g.home(),g.owner(),"resource_collector",2).contents(100,0,0,Map.of());
            if(bound) g=g.settings(3,false,false,false,c.id()).output(OutputMode.AUTO_SELL);
            var d=draft(g,c);d.warehouses.put(g.home(),Map.of("minecraft:oak_log",java.math.BigInteger.TEN));
            var active=Set.of(g.id(),c.id());var next=SalesOutbox.generate(d,g,r,active,prices());d.machines.put(g.id(),next);
            var sale=d.sales.values().iterator().next();int count=r.level(g).count(),spent=count*r.types().get(g.type()).fuelPerItem();
            assertEquals(count,sale.count());assertEquals(g.owner(),sale.payee());assertEquals(7,next.buffer());
            assertEquals(bound?64:64-spent,next.fuel());assertEquals(bound?100-spent:100,d.machines.get(c.id()).fuel());
            assertEquals(next,SalesOutbox.generate(d,next,r,active,prices()),"A pending order stops fuel consumption");
            assertTrue(Production.transfer(d,r,active).isEmpty());assertTrue(d.parcels.isEmpty());assertEquals(java.math.BigInteger.TEN,d.warehouses.get(g.home()).get(sale.item()));
            assertEquals("sale_pending",Production.status(next,r,d.freeze(),active));
            StateValidation.check(d.freeze(),r);
        }
    }
    @Test void priceIsFrozenAndReceiptsAreIdempotentAcrossDiskAndShell() throws Exception {
        var r=rules();var g=TestRules.machine("timber_generator",3,64).output(OutputMode.AUTO_SELL);var d=draft(g);
        d.machines.put(g.id(),SalesOutbox.generate(d,g,r,Set.of(g.id()),prices()));var sale=d.sales.values().iterator().next();
        var file=new AtomicStateFile(temporary.resolve("state.json"));file.read();file.write(d.freeze());
        d=file.read().draft();assertEquals(sale,d.sales.get(sale.id()));
        SalesOutbox.sending(d,sale.id());assertNull(SalesOutbox.sending(d,sale.id()));
        SalesOutbox.rejected(d,sale.id());assertEquals(sale,d.sales.get(sale.id()));
        SalesOutbox.sending(d,sale.id());file.write(d.freeze());d=file.read().draft();
        var actions=new MachineActions(r,(h,p) -> true,this::prices);actions.dismantle(d,g.id(),g.owner());actions.cleared(d,g.id());
        var old=d.machines.get(g.id());var fresh=actions.unpack(d,TestRules.pos(9,64,0),g.home(),UUID.randomUUID(),g.type(),old.id(),old.shellToken());
        assertEquals(OutputMode.AUTO_SELL,fresh.mode());assertEquals(sale.payee(),d.sales.get(sale.id()).payee(),"Pending money belongs to original placer");
        assertEquals(fresh.id(),d.sales.get(sale.id()).machine());
        SalesOutbox.acknowledge(d,sale.id());SalesOutbox.acknowledge(d,sale.id());
        assertEquals(sale.total(),d.saleIncome.get(fresh.id()));assertTrue(d.sales.isEmpty());
        file.write(d.freeze());assertEquals(d.freeze(),file.read());StateValidation.check(file.read(),r);
    }
    @Test void unavailableDisabledAndBufferedModeNeverConsumeFuelOrSellOldStock() throws Exception {
        var r=rules();var g=TestRules.machine("timber_generator",3,64).output(OutputMode.AUTO_SELL);var d=draft(g);
        assertEquals(g,SalesOutbox.generate(d,g,r,Set.of(g.id()),SalePrices.unavailable()));
        var disabled=new Rules(r.types(),r.warehouseSlots(),r.logistics(),new AutoSellRules(false,3));
        assertEquals(g,SalesOutbox.generate(d,g,disabled,Set.of(g.id()),prices()));assertTrue(d.sales.isEmpty());
        var buffered=g.output(OutputMode.DROP).contents(64,0,3,Map.of());d.machines.put(g.id(),buffered);
        var actions=new MachineActions(r,(h,p) -> true,this::prices);
        assertEquals("sale-buffer",assertThrows(IllegalArgumentException.class,() -> actions.toggle(d,g.id(),g.owner(),"mode")).getMessage());
        assertEquals("sale_unavailable",Production.status(g,r,d.freeze(),Set.of(g.id()),SalePrices.unavailable()));
    }
}
