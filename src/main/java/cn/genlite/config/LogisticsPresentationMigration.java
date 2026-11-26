package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

/** IO-only text/cost rollout; independent revision marker and atomic backup preserve unknown fields. */
public final class LogisticsPresentationMigration {
    private LogisticsPresentationMigration() {}
    public static void apply(Path path,String name,YamlConfiguration y,InputStream resource) throws Exception {
        try(resource) {
            int revision=y.getInt("logistics-version",0);
            if(y.contains("logistics-version") && !y.isInt("logistics-version") || revision<0 || revision>1)
                throw new IllegalArgumentException(path+":logistics-version="+y.get("logistics-version")+" unsupported; original preserved");
            if(revision==1) return;
            if(resource==null) throw new IOException("Missing bundled "+name);
            var defaults=new YamlConfiguration();defaults.load(new InputStreamReader(resource,StandardCharsets.UTF_8));
            if(name.equals("lang/zh_cn.yml")) {
                for(String key:List.of("logistics","supply-locked","collector-required","mode.collector","mode.warehouse","none")) copy(y,defaults,key);
            } else if(name.equals("gui/generator.yml")) {
                var elements=y.getConfigurationSection("elements");
                if(elements==null) throw new IllegalArgumentException(path+":elements missing");
                for(String symbol:elements.getKeys(false)) if("mode".equals(y.getString("elements."+symbol+".action")))
                    y.set("elements."+symbol+".lore",defaults.getStringList("elements.O.lore"));
            } else if(name.equals("gui/machine-hud.yml")) copy(y,defaults,"collector");
            else if(name.equals("genlite/普通收集器.yml")) {
                copy(y,defaults,"hologram.lines");y.set("upgrades",null);copy(y,defaults,"upgrades");
            } else throw new IllegalArgumentException("Unexpected logistics migration resource "+name);
            y.set("logistics-version",1);ConfigRevisionWriter.write(path,y,".logistics-v0.bak");
        }
    }
    private static void copy(YamlConfiguration y,YamlConfiguration defaults,String key) {
        var section=defaults.getConfigurationSection(key);
        if(section==null) y.set(key,defaults.get(key));
        else for(String child:section.getKeys(true)) if(!section.isConfigurationSection(child)) y.set(key+"."+child,section.get(child));
    }
}
