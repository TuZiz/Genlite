package cn.genlite.domain;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PackedOutputTest {
    private final Rules rules=TestRules.load();
    private final MachineActions actions=new MachineActions(rules,(h,p) -> true);
    PackedOutputTest() throws Exception {}
    private Machine restore(WorldState.Draft draft,Machine generator,Position position,UUID home) {
        actions.dismantle(draft,generator.id(),generator.owner());
        actions.cleared(draft,generator.id());
        // Packed state remains authoritative after serialization, not the shell's visible text.
        var gson=new Gson();
        var packed=gson.fromJson(gson.toJson(draft.machines.get(generator.id())),Machine.class);
        draft.machines.put(packed.id(),packed);
        Machine restored=actions.unpack(draft,position,home,generator.owner(),packed.type(),packed.id(),packed.shellToken());
        assertThrows(IllegalArgumentException.class,() -> actions.unpack(draft,TestRules.pos(3,64,3),home,generator.owner(),packed.type(),packed.id(),packed.shellToken()));
        return restored;
    }
    @Test void everyModeAndBindingSurvivePackingAndRestoring() {
        for(OutputMode mode:OutputMode.values()) {
            Machine collector=TestRules.machine("resource_collector",1,0);
            Machine original=TestRules.machine("cobblestone_generator",2,35).contents(35,0,7,Map.of())
                    .settings(2,false,false,false,collector.id()).output(mode);
            var draft=new WorldState(1,Map.of(original.id(),original,collector.id(),collector),Map.of()).draft();
            Machine restored=restore(draft,original,TestRules.pos(1,64,0),original.home());
            assertEquals(mode,restored.mode());assertEquals(mode==OutputMode.COLLECTOR,restored.connected());
            assertEquals(collector.id(),restored.collector());assertEquals(35,restored.fuel());assertEquals(7,restored.buffer());
            if(mode==OutputMode.COLLECTOR) {
                Production.transfer(draft,rules,Set.of(restored.id(),collector.id()));
                assertEquals(7,draft.machines.get(collector.id()).inventory().get("minecraft:cobblestone"));
                assertEquals(0,draft.machines.get(restored.id()).buffer());
            }
        }
    }
    @Test void invalidBindingFallsBackOnRestoreOrNextTransfer() {
        for(String scenario:List.of("range","world","home","removed","missing")) {
            Machine collector=TestRules.machine("resource_collector",1,0);
            Machine original=TestRules.machine("cobblestone_generator",1,8).contents(8,0,7,Map.of())
                    .settings(1,false,false,true,collector.id());
            var draft=new WorldState(1,Map.of(original.id(),original,collector.id(),collector),Map.of()).draft();
            Position pos=scenario.equals("range")?TestRules.pos(1000,64,0):scenario.equals("world")?
                    new Position(UUID.randomUUID(),"other",1,64,0):TestRules.pos(1,64,0);
            Machine restored=restore(draft,original,pos,scenario.equals("home")?UUID.randomUUID():original.home());
            if(scenario.equals("removed")) draft.machines.put(collector.id(),collector.retirement(true));
            if(scenario.equals("missing")) draft.machines.remove(collector.id());
            if(scenario.equals("range") || scenario.equals("world") || scenario.equals("home")) {
                assertEquals(OutputMode.DROP,restored.mode());assertNull(restored.collector());
            }
            Production.transfer(draft,rules,Set.of(restored.id(),collector.id()));
            Machine current=draft.machines.get(restored.id());
            assertEquals(OutputMode.DROP,current.mode());assertNull(current.collector());assertFalse(current.connected());
            assertEquals(0,current.buffer());assertEquals(8,current.fuel());
            assertTrue(draft.parcels.values().stream().anyMatch(p -> current.position().equals(p.dropPosition()) && p.amount()==7));
        }
    }
    @Test void collectorAlreadyDismantledBeforeRestoreFallsBackImmediately() {
        Machine collector=TestRules.machine("resource_collector",1,0);
        Machine original=TestRules.machine("cobblestone_generator",1,8).settings(1,false,false,true,collector.id());
        var draft=new WorldState(1,Map.of(original.id(),original,collector.id(),collector.retirement(true)),Map.of()).draft();
        Machine restored=restore(draft,original,TestRules.pos(1,64,0),original.home());
        assertEquals(OutputMode.DROP,restored.mode());assertNull(restored.collector());
    }
    @Test void unloadedPausedOrFullCollectorRetainsBinding() {
        for(String scenario:List.of("unloaded","paused","full")) {
            Machine collector=TestRules.machine("resource_collector",1,0);
            if(scenario.equals("paused")) collector=collector.settings(1,true,false,false,null);
            if(scenario.equals("full")) collector=collector.contents(0,0,0,Map.of("minecraft:cobblestone",27*64));
            Machine original=TestRules.machine("cobblestone_generator",1,8).contents(8,0,7,Map.of())
                    .settings(1,false,false,true,collector.id());
            var draft=new WorldState(1,Map.of(original.id(),original,collector.id(),collector),Map.of()).draft();
            Machine restored=restore(draft,original,TestRules.pos(1,64,0),original.home());
            Production.transfer(draft,rules,scenario.equals("unloaded")?Set.of(restored.id()):Set.of(restored.id(),collector.id()));
            assertEquals(restored,draft.machines.get(restored.id()));
            assertEquals(OutputMode.COLLECTOR,restored.mode());assertEquals(collector.id(),restored.collector());
            assertEquals(7,restored.buffer());
        }
    }
    @Test void existingPausedEmptyGeneratorAlsoReconcilesWithoutChangingManualPause() {
        Machine original=TestRules.machine("cobblestone_generator",1,8).settings(1,true,false,true,UUID.randomUUID());
        var draft=new WorldState(1,Map.of(original.id(),original),Map.of()).draft();
        Production.transfer(draft,rules,Set.of());
        Machine current=draft.machines.get(original.id());
        assertEquals(OutputMode.DROP,current.mode());assertNull(current.collector());
        assertTrue(current.paused());assertEquals(8,current.fuel());assertTrue(draft.parcels.isEmpty());
    }
}
