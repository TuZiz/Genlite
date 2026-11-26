package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

/** Startup IO only. Managed layout follows its paired font assets; user text and unknown keys survive. */
public final class WarehouseOverviewMigration {
    private WarehouseOverviewMigration() {}
    public static void apply(Path path,YamlConfiguration yaml,InputStream bundled) throws Exception {
        try(bundled) {
            int version=yaml.getInt("schema-version",-1);
            if(version==5) {WarehouseOverviewConfiguration.validate(yaml);return;}
            if(version<1 || version>4) throw new IllegalArgumentException(path+":schema-version="+version+" unsupported; original preserved");
            if(bundled==null) throw new IllegalStateException(path+": missing bundled revision 5");
            var defaults=new YamlConfiguration();defaults.load(new InputStreamReader(bundled,StandardCharsets.UTF_8));
            for(String key:defaults.getKeys(true)) {
                if(defaults.isConfigurationSection(key)) continue;
                if(key.equals("shape") || key.startsWith("glyphs.") || !yaml.contains(key)) yaml.set(key,defaults.get(key));
            }
            List<String> oldLore=List.of("<#94A3B8>当前库存：<#F4D48B><count>","","<#A7B8AB>通过下方全局仓库存入或取出");
            if(yaml.getStringList("elements.O.lore").equals(oldLore)) yaml.set("elements.O.lore",defaults.getStringList("elements.O.lore"));
            yaml.set("schema-version",5);
            WarehouseOverviewConfiguration.validate(yaml);
            ConfigRevisionWriter.write(path,yaml,".warehouse-overview-v"+version+".bak");
        }
    }
}
