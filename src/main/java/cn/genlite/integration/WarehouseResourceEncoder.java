package cn.genlite.integration;

import cn.genlite.domain.WarehouseDelivery;
import cn.genlite.platform.CraftItems;
import org.bukkit.inventory.ItemStack;
import java.util.*;

/** Global scheduler only: standalone item definitions have no world/player ownership. Never touches a real inventory. */
final class WarehouseResourceEncoder {
    static Map<String,WarehouseDelivery.Item> encode(WarehouseDelivery delivery,CraftItems items,Map<String,WarehouseDelivery.Item> existing) {
        Map<String,WarehouseDelivery.Item> encoded=new HashMap<>();
        for(String id:delivery.amounts().keySet()) {
            ItemStack unit=items.build(null,id,1,0);var old=existing.get(id);
            // Preserve already-stored canonical bytes so equivalent serialization ordering cannot split a resource.
            if(old!=null && ItemStack.deserializeBytes(Base64.getDecoder().decode(old.payload())).isSimilar(unit)) encoded.put(id,old);
            else encoded.put(id,new WarehouseDelivery.Item(Base64.getEncoder().encodeToString(unit.serializeAsBytes()),unit.getMaxStackSize()));
        }
        return Map.copyOf(encoded);
    }
}
