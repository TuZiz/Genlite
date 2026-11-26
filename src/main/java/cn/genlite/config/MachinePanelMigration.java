package cn.genlite.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import java.nio.file.Path;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

/** Installs the layout paired with the active CE assets, retaining existing hover text. */
public final class MachinePanelMigration {
    private MachinePanelMigration() {}

    public static void apply(Path path,String name,YamlConfiguration yaml,InputStream resource) throws Exception {
        try(resource) {
            if(!Set.of("gui/generator.yml","gui/core.yml").contains(name)) return;
            int previous=yaml.getInt("machine-panel-version",0);
            if(previous==10) return;
            if(previous<0 || previous>10) throw new IllegalArgumentException(path+":machine-panel-version: unsupported; original preserved");
            if(resource==null) throw new IOException(path+": missing paired pixel menu resource");
            var defaults=new YamlConfiguration();
            defaults.load(new InputStreamReader(resource,StandardCharsets.UTF_8));
            if(previous==9) {
                // The old layout is valid; only the conflicting font address changes.
                yaml.set("pixel.base",defaults.get("pixel.base"));
                yaml.set("pixel.stride",defaults.get("pixel.stride"));
            } else installLayout(yaml,defaults);
            yaml.set("machine-panel-version",10);
            MachinePanelConfiguration.validate(name.contains("generator")?"generator":"core",yaml);
            ConfigRevisionWriter.write(path,yaml,".machine-panel-v"+previous+".bak");
        }
    }

    private static void installLayout(YamlConfiguration yaml,YamlConfiguration defaults) {
        yaml.set("shape",defaults.get("shape"));
        for(String field:List.of("background","alert-background","base","stride","characters","widths","lines","eye","progress","fuel-summary"))
            yaml.set("pixel."+field,defaults.get("pixel."+field));
        addMissing(yaml,defaults,"pixel");
        addMissing(yaml,defaults,"elements");
        replaceDefault(yaml,defaults,"pixel.labels.control.enabled","停供");
        replaceDefault(yaml,defaults,"pixel.labels.control.disabled","供能");
        for(char symbol : "FOSUPH".toCharArray()) {
            String key="elements."+symbol+".";
            for(String field:List.of("material","model","item"))
                yaml.set(key+field,defaults.get(key+field));
        }
    }

    private static void addMissing(YamlConfiguration yaml,YamlConfiguration defaults,String root) {
        defaults.getConfigurationSection(root).getValues(true).forEach((key,value) -> {
            String path=root+"."+key;
            if(!(value instanceof ConfigurationSection) && !yaml.contains(path)) yaml.set(path,value);
        });
    }

    private static void replaceDefault(YamlConfiguration yaml,YamlConfiguration defaults,String key,String old) {
        if(old.equals(yaml.getString(key))) yaml.set(key,defaults.get(key));
    }
}
