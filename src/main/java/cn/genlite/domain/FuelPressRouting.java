package cn.genlite.domain;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Routes one freshly pressed batch inside the same transaction as its straw debit. */
public final class FuelPressRouting {
    private FuelPressRouting() {}

    static boolean valid(Machine press, Machine core, Rules rules) {
        return rules.logistics()!=null && core!=null && core.collectorType()
            && !core.removed() && rules.inRange(press,core);
    }

    static Machine reconcile(Machine press, Rules rules, Map<UUID,Machine> machines) {
        if (press.removed() || press.collector()==null && press.mode()==OutputMode.DROP) return press;
        Machine core=press.collector()==null?null:machines.get(press.collector());
        if (valid(press,core,rules)) return press;
        return press.settings(press.level(),press.paused(),press.locked(),false,null).output(OutputMode.DROP);
    }

    public static Machine destination(Machine press, Rules rules, Map<UUID,Machine> machines, Set<UUID> active) {
        if (press.mode()!=OutputMode.COLLECTOR || press.collector()==null) return null;
        Machine core=machines.get(press.collector());
        return valid(press,core,rules) && CoreEnergy.available(core,active)
            && rules.fuelSpace(core)>=FuelPress.OUTPUT ? core : null;
    }

    static CollectorTransfer finish(WorldState.Draft draft, Machine press, Machine core, Rules rules) {
        // Older fuel in the local take-out slot remains available to the player.
        draft.machines.put(press.id(),FuelPress.finish(press,core==null));
        draft.count(press.home(),"genlite.produce:"+FuelPress.FUEL,FuelPress.OUTPUT);
        if (core==null) return null;
        int energy=Math.multiplyExact(FuelPress.OUTPUT,rules.fuelUnits(core));
        draft.machines.put(core.id(),core.contents(Math.addExact(core.fuel(),energy),core.input(),core.buffer(),core.inventory()));
        draft.count(press.home(),"genlite.transfer",FuelPress.OUTPUT);
        return new CollectorTransfer(press.id(),core.id(),press.position(),core.position(),FuelPress.OUTPUT);
    }
}
