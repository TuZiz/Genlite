package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;

/** IO-only additive migration; existing custom buttons are never overwritten. */
public final class HologramButtonMigration {
    private HologramButtonMigration() {}
    public static void apply(Path path,YamlConfiguration yaml,InputStream resource) throws Exception {
        try(resource) {
            String version="hologram-button-version";
            int current=yaml.getInt(version,0);
            if((yaml.contains(version) && !yaml.isInt(version)) || current<0 || current>1)
                throw new IllegalArgumentException(path+":"+version+"="+yaml.get(version)+" unsupported; original preserved");
            if(current==1) return;
            var rows=new ArrayList<>(yaml.getStringList("shape"));
            if(rows.isEmpty() || rows.getFirst().length()!=9)
                throw new IllegalArgumentException(path+":shape invalid; original preserved");
            var elements=yaml.getConfigurationSection("elements");
            if(elements==null) throw new IllegalArgumentException(path+":elements missing");
            boolean exists=elements.getKeys(false).stream().anyMatch(s -> "hologram".equals(yaml.getString("elements."+s+".action"))
                    && rows.stream().anyMatch(row -> row.contains(s)));
            if(!exists) {
                char previous=rows.getFirst().charAt(8);
                if(previous!=' ' && !"none".equals(yaml.getString("elements."+previous+".action","none")))
                    throw new IllegalArgumentException(path+":shape[0][8] already has an action; original preserved");
                if(resource==null) throw new IOException("Missing bundled gui/generator.yml");
                var defaults=new YamlConfiguration();defaults.load(new InputStreamReader(resource,StandardCharsets.UTF_8));
                char symbol='H';
                while(elements.contains(String.valueOf(symbol))) {
                    if(symbol=='Z') throw new IllegalArgumentException(path+":elements no free hologram symbol; original preserved");
                    symbol++;
                }
                var button=defaults.getConfigurationSection("elements.H");
                if(button==null) throw new IOException("Missing bundled elements.H");
                for(String key:button.getKeys(false)) yaml.set("elements."+symbol+"."+key,button.get(key));
                rows.set(0,rows.getFirst().substring(0,8)+symbol);
                yaml.set("shape",rows);
            }
            yaml.set(version,1);
            ConfigRevisionWriter.write(path,yaml,".hologram-button-v0.bak");
        }
    }
}
