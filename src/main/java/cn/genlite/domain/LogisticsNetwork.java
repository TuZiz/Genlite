package cn.genlite.domain;

import java.math.BigInteger;
import java.util.*;

/** State executor only. All resource debits, credits and teaching counters commit together. */
public final class LogisticsNetwork {
    private LogisticsNetwork() {}
    public static boolean valid(Machine generator,Machine core,Rules rules) {
        return !FuelPress.is(generator) && core!=null && !core.removed() && core.collectorType() && rules.inRange(generator,core);
    }
    public static Machine reconcile(Machine m,Rules rules,Map<UUID,Machine> machines) {
        if(FuelPress.is(m)) return FuelPressRouting.reconcile(m,rules,machines);
        if(m.removed() || m.collectorType()) return m;
        Machine current=m.collector()==null?null:machines.get(m.collector());
        // A temporarily unloaded/paused core retains its connection; it cannot transfer until active.
        if(valid(m,current,rules)) return m.mode()==OutputMode.WAREHOUSE?m.output(OutputMode.COLLECTOR):m;
        return m.settings(m.level(),m.paused(),m.locked(),false,null).output(m.mode()==OutputMode.AUTO_SELL?OutputMode.AUTO_SELL:OutputMode.DROP);
    }
    public static void connect(WorldState.Draft d,Rules rules) {
        for(Machine old:List.copyOf(d.machines.values())) {
            Machine next=reconcile(old,rules,d.machines);
            if(!next.equals(old)) {
                d.machines.put(next.id(),next);
            }
        }
    }
    public static List<CollectorTransfer> transfer(WorldState.Draft d,Rules rules,Set<UUID> active) {
        connect(d,rules);List<CollectorTransfer> receipts=new ArrayList<>();
        for(Machine m:List.copyOf(d.machines.values())) {
            if(m.removed() || m.collectorType() || m.paused() || !active.contains(m.id()) || m.buffer()==0 || (m.mode()!=OutputMode.COLLECTOR && m.mode()!=OutputMode.WAREHOUSE)) continue;
            Machine core=d.machines.get(m.collector());
            if(!valid(m,core,rules) || core.paused() || !active.contains(core.id())) continue;
            String item=rules.types().get(m.type()).output();
            if(d.externalWarehouse) {WarehouseOutbox.stage(d,m,item,core);continue;}
            var stock=new HashMap<>(d.warehouses.getOrDefault(m.home(),Map.of()));
            if(!stock.containsKey(item) && stock.size()>=rules.warehouseSlots()) continue;
            stock.merge(item,BigInteger.valueOf(m.buffer()),BigInteger::add);d.warehouses.put(m.home(),Map.copyOf(stock));
            d.machines.put(m.id(),m.contents(m.fuel(),m.input(),0,m.inventory()));
            d.count(m.home(),"genlite.transfer",m.buffer());
            receipts.add(new CollectorTransfer(m.id(),core.id(),m.position(),core.position(),m.buffer()));
        }
        return receipts;
    }
    public static boolean blocked(Machine m,Rules rules,Map<UUID,Machine> machines,
                                  Map<UUID,Map<String,BigInteger>> warehouses,Set<UUID> active) {
        if(m.mode()==OutputMode.DROP || m.mode()==OutputMode.AUTO_SELL) return false;
        Machine core=m.collector()==null?null:machines.get(m.collector());
        if(!valid(m,core,rules) || core.paused() || !active.contains(core.id())) return true;
        var stock=warehouses.getOrDefault(m.home(),Map.of());
        return !stock.containsKey(rules.types().get(m.type()).output()) && stock.size()>=rules.warehouseSlots();
    }
}
