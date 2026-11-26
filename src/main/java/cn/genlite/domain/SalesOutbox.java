package cn.genlite.domain;

import java.math.BigDecimal;
import java.util.*;

/** State executor only. Every transition commits before the corresponding external action. */
public final class SalesOutbox {
    private SalesOutbox() {}
    public static boolean pending(UUID machine,Collection<Sale> pending) {return pending.stream().anyMatch(s -> s.machine().equals(machine));}
    public static Machine generate(WorldState.Draft d,Machine m,Rules rules,Set<UUID> active,SalePrices prices) {
        if(!rules.autoSell().unlocked(m) || pending(m.id(),d.sales.values()) || prices.price(m,rules)==null) return m;
        Machine generated=CoreEnergy.generate(d,m,rules,active);
        int count=generated.buffer()-m.buffer();if(count<=0) return m;
        Sale s=new Sale(UUID.randomUUID(),m.id(),m.home(),m.owner(),rules.types().get(m.type()).output(),count,prices.price(m,rules),"PENDING");
        d.sales.put(s.id(),s);
        // Only this cycle's new output is sold; any older buffer remains a real item.
        return generated.contents(generated.fuel(),generated.input(),m.buffer(),generated.inventory());
    }
    public static Sale sending(WorldState.Draft d,UUID id) {
        Sale s=d.sales.get(id);if(s==null || !s.phase().equals("PENDING")) return null;
        s=s.phase("SENDING");d.sales.put(id,s);return s;
    }
    public static void rejected(WorldState.Draft d,UUID id) {
        Sale s=d.sales.get(id);if(s!=null && s.phase().equals("SENDING")) d.sales.put(id,s.phase("PENDING"));
    }
    public static void acknowledge(WorldState.Draft d,UUID id) {
        Sale s=d.sales.get(id);if(s==null) return;
        if(!s.phase().equals("SENDING")) throw new IllegalArgumentException("sale-recovery-invalid");
        d.saleIncome.merge(s.machine(),s.total(),BigDecimal::add);d.sales.remove(id);
    }
    public static void resolve(WorldState.Draft d,UUID id,boolean received) {
        Sale s=d.sales.get(id);if(s==null || !s.phase().equals("SENDING")) throw new IllegalArgumentException("sale-recovery-invalid");
        if(received) acknowledge(d,id);else rejected(d,id);
    }
    public static void move(WorldState.Draft d,UUID source,UUID destination) {
        BigDecimal total=d.saleIncome.remove(source);if(total!=null) d.saleIncome.merge(destination,total,BigDecimal::add);
        d.sales.replaceAll((id,s) -> s.machine().equals(source)?s.machine(destination):s);
    }
    public static void validate(WorldState s) {
        Set<UUID> sources=new HashSet<>();
        s.sales().pending().forEach((id,p) -> {
            if(!id.equals(p.id()) || p.machine()==null || !s.machines().containsKey(p.machine()) || p.home()==null || p.payee()==null || p.item()==null
                    || !p.item().matches("minecraft:[a-z0-9_]+") || p.count()<1 || p.count()>1000000 || p.unitPrice()==null || p.unitPrice().signum()<=0
                    || p.total().compareTo(new BigDecimal("1000000000"))>0 || !Set.of("PENDING","SENDING").contains(p.phase()) || !sources.add(p.machine()))
                throw new IllegalStateException("Invalid auto-sale "+id);
        });
        s.sales().income().forEach((id,total) -> {if(!s.machines().containsKey(id) || total.signum()<0) throw new IllegalStateException("Invalid auto-sale income "+id);});
    }
}
