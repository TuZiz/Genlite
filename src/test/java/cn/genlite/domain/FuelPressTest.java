package cn.genlite.domain;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FuelPressTest {
    private final UUID owner = UUID.randomUUID();
    private final Rules rules = new Rules(Map.of(FuelPress.TYPE, FuelPress.rules()));
    private final Machine machine = Machine.create(new Position(UUID.randomUUID(), "island", 0, 64, 0),
        UUID.randomUUID(), owner, FuelPress.TYPE, 1);
    private final ContainerStock containers = new ContainerStock(rules, (island,player) -> player.equals(owner));

    @Test void pressKeepsFuelInOutputAndRestoresCancelledWithdrawal() {
        var draft = WorldState.empty().draft();
        draft.machines.put(machine.id(),machine);
        var input = new ContainerStock.Source(ContainerStock.Kind.INPUT,machine.id(),FuelPress.STRAW);
        containers.deposit(draft,owner,input,6);
        var loaded = draft.machines.get(machine.id());
        assertTrue(FuelPress.canRun(loaded));
        var finished = Production.generate(loaded,rules);
        assertEquals(3,finished.input());
        assertEquals(2,finished.buffer());
        assertEquals(0,finished.fuel());
        draft.machines.put(machine.id(),finished);

        Production.transfer(draft,rules,Set.of(machine.id()));
        assertEquals(finished,draft.machines.get(machine.id()));
        assertTrue(draft.parcels.isEmpty());
        var output = new ContainerStock.Source(ContainerStock.Kind.OUTPUT,machine.id(),FuelPress.FUEL);
        var parcel = containers.reserve(draft,owner,output,2);
        assertEquals(0,draft.machines.get(machine.id()).buffer());
        containers.restore(draft,output,parcel);
        assertEquals(2,draft.machines.get(machine.id()).buffer());
        assertTrue(draft.parcels.isEmpty());
    }

    @Test void cannotStartWithTooLittleStrawOrAnAlmostFullOutput() {
        assertFalse(rules.acceptsFuel(machine));
        assertFalse(FuelPress.canRun(machine.contents(0,2,0,Map.of())));
        assertFalse(FuelPress.canRun(machine.contents(0,3,63,Map.of())));
        assertTrue(FuelPress.canRun(machine.contents(0,3,62,Map.of())));
    }

    @Test void routesOnlyTheNewBatchAndRetainsTheBindingInLocalMode() throws Exception {
        var policy=withLogistics();
        var draft=WorldState.empty().draft();
        var core=core(2,10);
        var press=machine.contents(0,6,64,Map.of());
        draft.machines.put(press.id(),press);
        draft.machines.put(core.id(),core);
        var actions=new MachineActions(policy,(island,player) -> player.equals(owner));
        assertEquals("fuel-press.bind-required",assertThrows(IllegalArgumentException.class,
            () -> actions.pressMode(draft,press.id(),owner,OutputMode.COLLECTOR)).getMessage());
        actions.bind(draft,press.id(),core.id(),owner);
        var bound=draft.machines.get(press.id());
        var active=Set.of(press.id(),core.id());
        assertEquals("running",Production.status(bound,policy,draft.freeze(),active));
        assertTrue(Production.transfer(draft,policy,active).isEmpty());
        var receipt=FuelPressRouting.finish(draft,bound,FuelPressRouting.destination(bound,policy,draft.machines,active),policy);
        assertEquals(2,receipt.amount());
        assertEquals(26,draft.machines.get(core.id()).fuel());
        assertEquals(3,draft.machines.get(press.id()).input());
        assertEquals(64,draft.machines.get(press.id()).buffer());
        actions.pressMode(draft,press.id(),owner,OutputMode.DROP);
        assertEquals(core.id(),draft.machines.get(press.id()).collector());
        actions.pressMode(draft,press.id(),owner,OutputMode.COLLECTOR);
        assertEquals(OutputMode.COLLECTOR,draft.machines.get(press.id()).mode());
    }

    @Test void unavailableCoreFallsBackLocallyAndRemovedCoreLosesBinding() throws Exception {
        var policy=withLogistics();
        var draft=WorldState.empty().draft();
        var core=core(2,0);
        var press=machine.contents(0,3,62,Map.of()).settings(1,false,false,true,core.id());
        draft.machines.put(press.id(),press);
        draft.machines.put(core.id(),core);
        assertNull(FuelPressRouting.destination(press,policy,draft.machines,Set.of(press.id())));
        var active=Set.of(press.id(),core.id());
        // Retain the actual destination identity when it is disabled or nearly full.
        draft.machines.put(core.id(),core.supply(true));
        assertNull(FuelPressRouting.destination(press,policy,draft.machines,active));
        int limit=policy.level(core).fuelItems()*policy.fuelUnits(core);
        draft.machines.put(core.id(),core.contents(limit-8,0,0,Map.of()));
        assertNull(FuelPressRouting.destination(press,policy,draft.machines,active));
        assertNull(FuelPressRouting.finish(draft,press,null,policy));
        assertEquals(64,draft.machines.get(press.id()).buffer());
        assertEquals(limit-8,draft.machines.get(core.id()).fuel());
        var full=draft.machines.get(press.id()).contents(0,3,64,Map.of());
        assertEquals("paused",Production.status(full,policy,draft.freeze(),active));
        draft.machines.put(core.id(),core.retirement(true));
        LogisticsNetwork.connect(draft,policy);
        assertNull(draft.machines.get(press.id()).collector());
        assertEquals(OutputMode.DROP,draft.machines.get(press.id()).mode());
    }

    private Rules withLogistics() throws Exception {
        var types=new java.util.HashMap<>(TestRules.load().types());
        types.put(FuelPress.TYPE,FuelPress.rules());
        return new Rules(types,45,new LogisticsRules(576,2,8));
    }

    private Machine core(int level,int energy) {
        var pos=new Position(machine.position().world(),"island",1,64,0);
        return Machine.create(pos,machine.home(),owner,"resource_collector",level).contents(energy,0,0,Map.of());
    }
}
