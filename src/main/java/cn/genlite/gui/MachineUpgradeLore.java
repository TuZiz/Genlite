package cn.genlite.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;
import cn.genlite.domain.*;

/** Pure tooltip formatting. Icons are white to preserve the material texture's own colours. */
final class MachineUpgradeLore {
    static Component line(YamlConfiguration menu,Messages messages,String id,int amount,int owned) {
        var ownedText=messages.render(menu.getString("pixel.upgrade."+(owned>=amount?"owned-enough":"owned-missing")),Map.of("owned",Component.text(owned)));
        var values=Map.of("icon",Component.text(menu.getString("pixel.material-icons."+id,"")).color(TextColor.color(0xFFFFFF)),
                "item",messages.label(id),"amount",Component.text(amount),"owned",ownedText);
        String template=menu.getString("pixel.upgrade-cost-line");
        return template==null?messages.format("upgrade-cost-line",values):messages.render(template,values);
    }
    static List<Component> build(YamlConfiguration menu,Messages messages,Machine machine,Rules rules,
                                 Map<String,Component> original,Map<String,Integer> owned) {
        var result=new ArrayList<Component>();var values=new HashMap<>(original);
        if(machine.level()>=5) {
            menu.getStringList("pixel.upgrade.max-lore").forEach(s -> result.add(messages.render(s,values)));
            return List.copyOf(result);
        }
        var next=machine.settings(machine.level()+1,machine.paused(),machine.locked(),machine.connected(),machine.collector());
        var before=rules.level(machine);var after=rules.level(next);
        values.put("next_level",Component.text(next.level()));
        Map.of("before_seconds",before.seconds(),"after_seconds",after.seconds(),"before_count",before.count(),"after_count",after.count(),
                "before_capacity",before.fuelItems(),"after_capacity",after.fuelItems(),"before_value",rules.value(machine),"after_value",rules.value(next))
                .forEach((key,value) -> values.put(key,Component.text(value.toString())));
        menu.getStringList("elements.U.lore").forEach(s -> result.add(messages.render(s,values)));
        result.add(messages.render(menu.getString("pixel.upgrade.effects-title"),values));
        if(machine.collectorType() && rules.logistics()!=null && machine.level()<rules.logistics().supplyLevel() && next.level()>=rules.logistics().supplyLevel())
            effect(result,menu,messages,"unlock",values);
        if(!machine.collectorType()) {
            if(rules.autoSell().enabled() && machine.level()<rules.autoSell().unlockLevel() && next.level()>=rules.autoSell().unlockLevel()) effect(result,menu,messages,"auto-sell",values);
            if(before.seconds()!=after.seconds()) effect(result,menu,messages,"interval",values);
            if(before.count()!=after.count()) effect(result,menu,messages,"output",values);
        }
        if(before.fuelItems()!=after.fuelItems()) effect(result,menu,messages,"fuel",values);
        if(rules.value(machine)!=rules.value(next)) effect(result,menu,messages,"value",values);
        result.add(Component.empty());result.add(messages.render(menu.getString("pixel.upgrade.materials-title"),values));
        var cost=rules.upgrade(machine);var order=menu.getStringList("pixel.upgrade.material-order");
        cost.keySet().stream().sorted(Comparator.<String>comparingInt(id -> order.contains(id)?order.indexOf(id):Integer.MAX_VALUE).thenComparing(Comparator.naturalOrder()))
                .forEach(id -> result.add(line(menu,messages,id,cost.get(id),owned.getOrDefault(id,0))));
        boolean enough=cost.entrySet().stream().allMatch(e -> owned.getOrDefault(e.getKey(),0)>=e.getValue());
        result.add(Component.empty());result.add(messages.render(menu.getString("pixel.upgrade."+(enough?"ready":"insufficient")),values));
        return result.stream().map(Messages::nonItalic).toList();
    }
    private static void effect(List<Component> lines,YamlConfiguration menu,Messages messages,String key,Map<String,Component> values) {
        lines.add(messages.render(menu.getString("pixel.upgrade.effects."+key),values));
    }
}
