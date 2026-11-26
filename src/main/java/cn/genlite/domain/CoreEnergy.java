package cn.genlite.domain;

import java.util.*;

/** State executor only. A bound, upgraded core owns energy; generator reserves remain untouched. */
public final class CoreEnergy {
    private CoreEnergy() {}
    public static Machine source(Machine generator,Rules rules,Map<UUID,Machine> machines) {
        if(rules.logistics()==null || generator.collectorType() || generator.collector()==null) return null;
        Machine core=machines.get(generator.collector());
        return LogisticsNetwork.valid(generator,core,rules) && core.level()>=rules.logistics().supplyLevel()?core:null;
    }
    public static boolean available(Machine core,Set<UUID> active) {
        return !core.paused() && !core.supplyDisabled() && active.contains(core.id());
    }
    public static Machine generate(WorldState.Draft d,Machine generator,Rules rules,Set<UUID> active) {
        Machine core=source(generator,rules,d.machines);
        if(core==null) return Production.generate(generator,rules);
        if(!available(core,active)) return generator;
        Machine borrowed=generator.contents(core.fuel(),generator.input(),generator.buffer(),generator.inventory());
        Machine generated=Production.generate(borrowed,rules);
        int spent=core.fuel()-generated.fuel();
        if(spent<=0) return generator;
        d.machines.put(core.id(),core.contents(core.fuel()-spent,core.input(),core.buffer(),core.inventory()));
        d.count(generator.home(),"genlite.energy",spent);
        return generator.contents(generator.fuel(),generated.input(),generated.buffer(),generator.inventory());
    }
    public static WorldState migrate(WorldState state,Rules rules) {
        if(state.coreEnergyVersion()<0 || state.coreEnergyVersion()>1) throw new IllegalStateException("Unsupported coreEnergyVersion="+state.coreEnergyVersion());
        if(state.coreEnergyVersion()==1 || rules.logistics()==null) return state;
        var d=state.draft();
        d.machines.replaceAll((id,m) -> m.collectorType()?m.contents(Math.multiplyExact(m.fuel(),rules.fuelUnits(m)),m.input(),m.buffer(),m.inventory()):m);
        d.coreEnergyVersion=1;return d.freeze();
    }
}
