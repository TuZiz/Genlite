package cn.genlite.domain;

import java.util.HashSet;
import java.util.Set;

public final class StateValidation {
    private StateValidation() {}
    public static void check(WorldState state, Rules rules) {
        SalesOutbox.validate(state);
        if(state.schemaVersion()!=1 && state.schemaVersion()!=2) throw new IllegalStateException("Unsupported machine state schema "+state.schemaVersion());
        var link=state.warehouseLink();
        if(!link.enabled() && (!link.pending().isEmpty() || !link.imported().isEmpty()) || link.enabled() && state.warehouses().values().stream().anyMatch(s -> !s.isEmpty())) throw new IllegalStateException("Mixed legacy/external warehouse state");
        link.imported().forEach((id,p) -> {if(!id.equals(p.id()) || !p.migration() || p.home()==null || p.amounts().isEmpty() || link.pending().containsKey(id)) throw new IllegalStateException("Invalid warehouse migration receipt "+id);});
        Set<java.util.UUID> sources=new HashSet<>();
        link.pending().forEach((id,p) -> {
            if(!id.equals(p.id()) || p.home()==null || p.amounts().isEmpty() || p.amounts().entrySet().stream().anyMatch(e -> !e.getKey().matches("(minecraft|genlite):[a-z0-9_]+") || e.getValue().signum()<=0)) throw new IllegalStateException("Invalid warehouse delivery "+id);
            if(p.migration() ? p.legacySlots()<1 || p.legacySlots()>10000 || p.visual()!=null : p.legacySlots()!=0 || !sources.add(p.source())) throw new IllegalStateException("Invalid warehouse delivery source "+id);
            if(!p.items().isEmpty() && !p.items().keySet().equals(p.amounts().keySet())) throw new IllegalStateException("Incomplete warehouse payload "+id);
            p.items().forEach((key,item) -> {if(item.maxStack()<1 || item.maxStack()>99 || item.payload().length()>100000 || java.util.Base64.getDecoder().decode(item.payload()).length==0) throw new IllegalStateException("Invalid warehouse item "+id+":"+key);});
        });
        Set<String> positions=new HashSet<>();
        state.machines().forEach((id,m) -> {
            if(RetiredSmelters.retired(m.type()) && m.removed()) {
                if(!id.equals(m.id()) || m.fuel()<0 || m.input()<0 || m.buffer()<0) throw new IllegalStateException("Invalid retired smelter "+id);
                return;
            }
            if (!id.equals(m.id()) || !rules.types().containsKey(m.type()) || !rules.types().get(m.type()).levels().containsKey(m.level())
                    || m.fuel()<0 || m.input()<0 || m.buffer()<0 || m.revision()<1 || m.acknowledged()>m.revision()
                    || m.inventory().values().stream().anyMatch(n -> n<=0)
                    || rules.usedSlots(m.inventory())>(m.collectorType()?54:rules.level(m).collectorSlots())) throw new IllegalStateException("Invalid machine "+id);
            if ((!m.removed() || !m.cleared()) && !positions.add(m.position().key())) throw new IllegalStateException("Duplicate position "+m.position());
            if (m.inventory().keySet().stream().anyMatch(key -> !key.equals("minecraft:raw_iron") && rules.types().values().stream().noneMatch(t -> key.equals(t.output()))))
                throw new IllegalStateException("Unknown collector output "+id);
        });
        state.parcels().forEach((id,p) -> {
            if (!id.equals(p.id()) || p.amount()<=0 || !Set.of("WAITING","SENDING").contains(p.phase())) throw new IllegalStateException("Invalid parcel "+id);
        });
        state.warehouses().forEach((home,stock) -> {
            if(stock.values().stream().anyMatch(n -> n.signum()<=0) || stock.keySet().stream().anyMatch(key ->
                    !key.matches("(minecraft|genlite):[a-z0-9_]+"))) throw new IllegalStateException("Invalid warehouse "+home);
        });
    }
}
