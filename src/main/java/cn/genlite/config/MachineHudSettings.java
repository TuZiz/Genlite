package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;

/** Loaded on the configuration IO executor; Xerr owns the screen coordinates. */
public record MachineHudSettings(boolean enabled, int interval, double distance, String layout,
                                 Map<String,List<String>> lines) {
    public MachineHudSettings {lines=Map.copyOf(lines);}
    public static MachineHudSettings read(YamlConfiguration yaml) {
        var doc=new ConfigDocument("gui/machine-hud.yml",yaml);
        doc.integer("schema-version",1,1);
        Map<String,List<String>> lines=new HashMap<>();
        for(String key:List.of("generator","generator-detail","collector")) {
            var value=doc.lines(key);
            if(value.isEmpty() || value.size()>5) throw doc.invalid(key);
            lines.put(key,List.copyOf(value));
        }
        return new MachineHudSettings(doc.bool("enabled"),doc.integer("interval-ticks",2,20),
                doc.decimal("distance",1,5),doc.string("layout"),lines);
    }
}
