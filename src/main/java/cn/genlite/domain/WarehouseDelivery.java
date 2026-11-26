package cn.genlite.domain;

import java.math.BigInteger;
import java.util.*;

/** Immutable outbox payload. Once encoded, retries keep exactly the same resource bytes and request ID. */
public record WarehouseDelivery(UUID id,UUID home,UUID source,Map<String,BigInteger> amounts,int legacySlots,
                                CollectorTransfer visual,Map<String,Item> items) {
    public record Item(String payload,int maxStack) {}
    public WarehouseDelivery {amounts=Map.copyOf(amounts);items=Map.copyOf(items);}
    public boolean migration() {return source==null;}
    public WarehouseDelivery encoded(Map<String,Item> encoded) {return new WarehouseDelivery(id,home,source,amounts,legacySlots,visual,encoded);}
}
