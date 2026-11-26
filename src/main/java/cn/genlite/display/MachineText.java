package cn.genlite.display;

import cn.genlite.config.MachineDisplay;
import cn.genlite.domain.*;
import cn.genlite.gui.Messages;
import net.kyori.adventure.text.Component;
import java.util.*;

/** Shared rendering for machine items, menu placeholders and multiline holograms; no Bukkit/world reads. */
public final class MachineText {
    private final Rules rules;
    private java.util.function.Supplier<SalePrices> prices=() -> null;
    public void salePrices(java.util.function.Supplier<SalePrices> supplier) {prices=supplier;}
    private java.util.function.Predicate<UUID> saleSettling=id -> false;
    public void saleSettling(java.util.function.Predicate<UUID> predicate) {saleSettling=predicate;}
    public boolean saleSettling(UUID request) {return saleSettling.test(request);}
    /** Routine payment waits are normal operation; unresolved/rejected orders remain warnings. */
    public String status(Machine m,WorldState state,Set<UUID> active) {
        var quotes=prices.get();
        String status=Production.status(m,rules,state,active,quotes);
        if(!"sale_pending".equals(status)) return status;
        var pending=state.sales().pending().values().stream().filter(s -> s.machine().equals(m.id())).findFirst().orElse(null);
        if(pending==null || !saleSettling(pending.id())) return status;
        if(m.mode()==OutputMode.AUTO_SELL && (!rules.autoSell().unlocked(m) || quotes!=null && quotes.price(m,rules)==null)) return "sale_unavailable";
        return Production.status(m,rules,state.machines(),state.parcels(),state.warehouses(),active);
    }
    private final Map<String,MachineDisplay> displays;
    private final Messages messages;
    private final java.util.function.Function<String,Component> itemNames;
    public MachineText(Rules rules,Map<String,MachineDisplay> displays,Messages messages,java.util.function.Function<String,Component> itemNames) {
        this.rules=rules;this.displays=Map.copyOf(displays);this.messages=messages;this.itemNames=itemNames;
    }
    Map<String,Component> pressValues(Machine machine,Map<UUID,Machine> machines,Set<UUID> active,double progress) {
        return FuelPressText.values(messages,name(machine.type(),machine.level()),
            FuelPressReadout.of(machine,active.contains(machine.id()),progress,
                FuelPressRouting.destination(machine,rules,machines,active)!=null));
    }
    public MachineDisplay display(String type) {return displays.get(type);}
    /** A CE-provided name used in menus/holograms; never applied to a physical item. */
    public Component name(String type,int level) {return itemNames.apply("genlite:"+type);}
    public Map<String,Component> variables(Machine m,Map<UUID,Machine> machines,Set<UUID> active) {
        if(FuelPress.is(m)) return pressValues(m,machines,active,0);
        Rules.Level l=rules.level(m);Map<String,Component> v=new HashMap<>();
        v.put("machine",name(m.type(),m.level()));
        v.put("hologram_visible",messages.key(m.hologramHidden()?"no":"yes"));
        Map.ofEntries(Map.entry("level",m.level()),Map.entry("next_level",Math.min(5,m.level()+1)),Map.entry("fuel",m.fuel()),Map.entry("fuel_capacity",l.fuelItems()*rules.fuelUnits(m)),
                Map.entry("buffer",m.buffer()),Map.entry("buffer_capacity",l.bufferItems()),Map.entry("input",m.input()),
                Map.entry("seconds",l.seconds()),Map.entry("count",l.count()),Map.entry("used_slots",rules.usedSlots(m.inventory())),
                Map.entry("slots",l.collectorSlots()),Map.entry("value",rules.value(m))).forEach((k,n) -> v.put(k,Component.text(n.toString())));
        if(m.collectorType() && rules.logistics()!=null) {
            var policy=rules.logistics();
            v.put("fuel_item",messages.label(rules.fuelItem(m)));v.put("fuel_items",Component.text(m.fuel()/rules.fuelUnits(m)));
            v.put("fuel_capacity_items",Component.text(l.fuelItems()));v.put("fuel_energy_per_item",Component.text(rules.fuelUnits(m)));
            v.put("bound_count",Component.text(machines.values().stream().filter(g -> !g.removed() && !g.collectorType() && !FuelPress.is(g) && m.id().equals(g.collector())).count()));
            v.put("supply_status",messages.key(m.level()<policy.supplyLevel()?"logistics.locked":m.supplyDisabled()?"logistics.disabled":"logistics.enabled"));
        }
        if (!m.collectorType()) {
            v.put("fuel_item",messages.label(rules.fuelItem(m)));
            v.put("output_item",messages.label(rules.types().get(m.type()).output()));
            v.put("fuel_units",Component.text(rules.fuelUnits(m)));
            v.put("fuel_per_item",Component.text(rules.types().get(m.type()).fuelPerItem()));
            long batchEnergy=(long)rules.types().get(m.type()).fuelPerItem()*l.count();
            Machine core=CoreEnergy.source(m,rules,machines);
            int available=core==null?m.fuel():core.fuel();
            v.put("fuel_source",messages.key(core==null?"energy.local":"energy.core"));
            v.put("available_energy",Component.text(available));
            v.put("fuel_output",Component.text(available/batchEnergy*l.count()));
        }
        String status=Production.status(m,rules,machines,active);
        v.put("status",messages.key("running".equals(status) && m.mode()==OutputMode.AUTO_SELL?"mode.auto_sell":"status."+status));
        v.put("mode",messages.key("mode."+m.mode().key()));
        v.put("locked",messages.key(m.locked()?"yes":"no"));v.put("paused",messages.key(m.paused()?"yes":"no"));
        v.put("binding",m.collector()==null?messages.key("none"):Component.text(m.collector().toString().substring(0,8)));
        return v;
    }
    public Map<String,Component> variables(Machine m,WorldState state,Set<UUID> active) {
        if(FuelPress.is(m)) return pressValues(m,state.machines(),active,0);
        var variables=variables(m,state.machines(),active);
        String status=status(m,state,active);
        variables.put("status",messages.key("running".equals(status) && m.mode()==OutputMode.AUTO_SELL?"mode.auto_sell":"status."+status));
        return variables;
    }
    public Component hologram(Machine m,Map<UUID,Machine> machines,Set<UUID> active) {
        Map<String,Component> variables=variables(m,machines,active);
        return Component.join(net.kyori.adventure.text.JoinConfiguration.separator(Component.newline()),
                display(m.type()).hologram().lines().stream().map(line -> messages.render(line,variables)).toList())
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC,false);
    }
    public Component hologram(Machine m,WorldState state,Set<UUID> active) {
        return hologram(m,state,active,0);
    }
    public Component hologram(Machine m,WorldState state,Set<UUID> active,double progress) {
        var values=FuelPress.is(m)?pressValues(m,state.machines(),active,progress):variables(m,state,active);
        return Component.join(net.kyori.adventure.text.JoinConfiguration.separator(Component.newline()),
                display(m.type()).hologram().lines().stream().map(line -> messages.render(line,values)).toList())
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC,false);
    }
}
