package cn.genlite.domain;

import java.util.*;

/** A durable one-way cutover latch: dependency disappearance never re-enables the old inventory. */
public record WarehouseLink(boolean enabled,Map<UUID,WarehouseDelivery> pending,Map<UUID,WarehouseDelivery> imported) {
    public WarehouseLink {pending=Map.copyOf(pending);imported=imported==null?Map.of():Map.copyOf(imported);}
    public WarehouseLink(boolean enabled,Map<UUID,WarehouseDelivery> pending) {this(enabled,pending,Map.of());}
    public static WarehouseLink empty() {return new WarehouseLink(false,Map.of());}
}
