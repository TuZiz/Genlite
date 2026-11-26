package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.nio.file.Path;
import java.util.*;

/** IO executor only. Normalises machine level text without replacing custom templates or numeric rules. */
public final class MachineLevelWording {
    private MachineLevelWording() {}
    public static void apply(Path file,String name,YamlConfiguration yaml) throws Exception {
        if(!Set.of("gui/generator.yml","gui/core.yml","gui/machine-hud.yml","lang/zh_cn.yml","genlite/普通收集器.yml").contains(name)) return;
        int version=yaml.getInt("level-wording-version",0);
        if(version==1) return;
        if(version!=0) throw new IllegalArgumentException(file+":level-wording-version="+version+" unsupported; original preserved");
        var paths=new ArrayList<String>();
        if(name.equals("lang/zh_cn.yml")) paths.addAll(List.of("supply-locked","logistics.locked"));
        else if(name.startsWith("genlite/")) paths.add("hologram.lines");
        else if(name.equals("gui/machine-hud.yml")) paths.add("collector");
        else for(String key:yaml.getKeys(true)) if(key.equals("title") || key.startsWith("elements.") && (key.endsWith(".name") || key.endsWith(".lore"))) paths.add(key);
        for(String key:paths) {
            if(yaml.isString(key)) yaml.set(key,normalise(yaml.getString(key)));
            else if(yaml.isList(key)) yaml.set(key,yaml.getStringList(key).stream().map(MachineLevelWording::normalise).toList());
        }
        yaml.set("level-wording-version",1);ConfigRevisionWriter.write(file,yaml,".level-wording-v0.bak");
    }
    private static String normalise(String value) {return value.replaceAll("Lv\\.(<level>|[0-9]+)","$1级");}
}
