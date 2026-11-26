package cn.genlite.gui;

import cn.genlite.domain.*;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;

/** Expands a configured details row without hiding the normal left/right click instructions. */
final class MachineOutputLore {
    static List<Component> build(YamlConfiguration config,String path,Machine machine,Rules rules,Map<String,Component> values,Messages messages) {
        var result=new ArrayList<Component>();
        for(String line:config.getStringList(path+"lore")) {
            if(line.equals("<sale_details>")) {
                if(machine.mode()!=OutputMode.AUTO_SELL) continue;
                String key=!rules.autoSell().enabled()?"disabled-lore":rules.autoSell().unlocked(machine)?"available-lore":"locked-lore";
                config.getStringList("sale."+key).forEach(s -> result.add(messages.render(s,values)));
            } else result.add(messages.render(line,values));
        }
        return List.copyOf(result);
    }
}
