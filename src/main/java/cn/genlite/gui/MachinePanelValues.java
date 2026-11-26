package cn.genlite.gui;

import cn.genlite.domain.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;

/** Compact UI labels are configured independently of richer hover text. No world or IO calls. */
final class MachinePanelValues {
    static Map<String,Component> of(YamlConfiguration config,Machine machine,Rules rules,WorldState state,Set<UUID> active,
                                    Map<String,Component> original,Messages messages) {
        return of(config,machine,rules,state,active,original,messages,null);
    }
    static Map<String,Component> of(YamlConfiguration config,Machine machine,Rules rules,WorldState state,Set<UUID> active,
                                    Map<String,Component> original,Messages messages,SalePrices prices) {
        return withStatus(config,machine,rules,state,original,messages,Production.status(machine,rules,state,active,prices));
    }
    static Map<String,Component> withStatus(YamlConfiguration config,Machine machine,Rules rules,WorldState state,
                                          Map<String,Component> original,Messages messages,String status) {
        var out=new HashMap<>(original);
        if(!config.contains("pixel.background")) return out;
        String cleanName=config.getString("pixel.labels.names."+machine.type());
        out.put("panel_name",cleanName==null?original.get("machine"):messages.render(cleanName,original));
        if(machine.collectorType() && machine.supplyDisabled() && "running".equals(status)) status="disabled";
        out.put("panel_alert",Component.text(!"running".equals(status)));
        String statusLabel="running".equals(status) && machine.mode()==OutputMode.AUTO_SELL?"mode.auto_sell":"status."+status;
        out.put("panel_status",messages.render(config.getString("pixel.labels."+statusLabel),original));
        if(machine.collectorType()) {
            String supply=machine.level()<rules.logistics().supplyLevel()?"locked":machine.supplyDisabled()?"disabled":"enabled";
            var supplyLabel=messages.render(config.getString("pixel.labels.supply."+supply),original);
            out.put("panel_source",supplyLabel);
            if(config.contains("pixel.eye") && "running".equals(status)) out.put("panel_status",supplyLabel);
            out.put("panel_fuel",messages.render(config.getString("pixel.fuel-summary.core","<amount>"),
                Map.of("amount",Component.text(compact(number(original,"fuel"))))));
            out.put("panel_control",messages.render(config.getString("pixel.labels.control."+supply),original));
        } else {
            boolean core=CoreEnergy.source(machine,rules,state.machines())!=null;
            out.put("panel_source",messages.render(config.getString("pixel.labels.source."+(core?"core":"local")),original));
            out.put("panel_control",messages.render(config.getString("pixel.labels.control."+(machine.paused()?"paused":"running")),original));
            out.put("panel_mode",messages.render(config.getString("pixel.labels.mode."+machine.mode().key()),original));
            long remaining=number(original,"fuel_output");
            String key=remaining<1000?"exact":"compact";
            out.put("panel_fuel",messages.render(config.getString("pixel.fuel-summary."+key,"<amount>"),
                Map.of("amount",Component.text(compact(remaining)))));
        }
        return out;
    }

    private static long number(Map<String,Component> values,String key) {
        return Long.parseLong(PlainTextComponentSerializer.plainText().serialize(values.getOrDefault(key,Component.text("0"))));
    }

    private static String compact(long value) {
        if(value<1_000) return Long.toString(value);
        if(value<10_000) return decimalUnit(value,1_000,"千");
        if(value<100_000_000) return decimalUnit(value,10_000,"万");
        return decimalUnit(value,100_000_000,"亿");
    }

    private static String decimalUnit(long value,long unit,String suffix) {
        long whole=value/unit;
        long digit=(value%unit)/(unit/10);
        return whole>=1000?"999"+suffix:whole>=10 || digit==0?whole+suffix:whole+"."+digit+suffix;
    }
}
