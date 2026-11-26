package cn.genlite.domain;

import java.math.BigInteger;
import java.util.*;

/** State-writer only. Inventory leaves its source in the same durable commit that creates its delivery. */
public final class WarehouseOutbox {
    private WarehouseOutbox() {}
    public static void activate(WorldState.Draft d,int legacySlots) {
        if(d.externalWarehouse) return;
        for(var entry:d.warehouses.entrySet()) if(!entry.getValue().isEmpty()) {
            UUID id=UUID.randomUUID();
            d.warehouseDeliveries.put(id,new WarehouseDelivery(id,entry.getKey(),null,entry.getValue(),Math.max(legacySlots,entry.getValue().size()),null,Map.of()));
        }
        d.warehouses.clear();d.externalWarehouse=true;
    }
    public static boolean blocked(Machine machine,Collection<WarehouseDelivery> pending) {
        return (machine.mode()==OutputMode.COLLECTOR || machine.mode()==OutputMode.WAREHOUSE) && pending.stream().anyMatch(p -> machine.id().equals(p.source()) || p.migration() && p.home().equals(machine.home()));
    }
    public static boolean stage(WorldState.Draft d,Machine machine,String item,Machine core) {
        if(blocked(machine,d.warehouseDeliveries.values())) return false;
        UUID id=UUID.randomUUID();int amount=machine.buffer();if(amount<=0) return false;
        CollectorTransfer visual=core==null?null:new CollectorTransfer(machine.id(),core.id(),machine.position(),core.position(),amount);
        d.warehouseDeliveries.put(id,new WarehouseDelivery(id,machine.home(),machine.id(),Map.of(item,BigInteger.valueOf(amount)),0,visual,Map.of()));
        d.machines.put(machine.id(),machine.contents(machine.fuel(),machine.input(),0,machine.inventory()));return true;
    }
    public static void encode(WorldState.Draft d,UUID request,Map<String,WarehouseDelivery.Item> items) {
        var delivery=d.warehouseDeliveries.get(request);if(delivery==null) return;
        if(!items.keySet().equals(delivery.amounts().keySet())) throw new IllegalArgumentException("Warehouse item definitions do not match delivery "+request);
        if(!delivery.items().isEmpty()) {
            if(!delivery.items().equals(items)) throw new IllegalStateException("Warehouse delivery payload cannot change: "+request);
            return;
        }
        d.warehouseDeliveries.put(request,delivery.encoded(items));
    }
    public static CollectorTransfer acknowledge(WorldState.Draft d,UUID request) {
        var delivery=d.warehouseDeliveries.remove(request);if(delivery==null) return null;
        if(delivery.migration()) d.warehouseImports.put(request,delivery);
        if(delivery.visual()!=null) d.count(delivery.home(),"genlite.transfer",delivery.visual().amount());
        return delivery.visual();
    }
}
