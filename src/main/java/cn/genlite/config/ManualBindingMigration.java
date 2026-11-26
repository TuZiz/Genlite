package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;

/** IO-only presentation revision. Leaves custom fields, fuel settings and machine state intact. */
public final class ManualBindingMigration {
    private ManualBindingMigration() {}
    private static final Map<String,List<String>> FIELDS=Map.of(
            "logistics.yml",List.of(),
            "gui/core.yml",List.of("shape","elements.S.lore","elements.F.lore","elements.U.lore"),
            "gui/machine-hud.yml",List.of("collector"),
            "genlite/普通收集器.yml",List.of("hologram.lines"),
            "lang/zh_cn.yml",List.of("selected","bound","range","collector-required"));
    public static boolean supports(String name) {return FIELDS.containsKey(name);}
    public static void apply(Path path,String name,YamlConfiguration y,InputStream resource) throws Exception {
        try(resource) {
            int revision=y.getInt("manual-binding-version",0);
            if(y.contains("manual-binding-version") && !y.isInt("manual-binding-version") || revision<0 || revision>1)
                throw new IllegalArgumentException(path+":manual-binding-version="+y.get("manual-binding-version")+" unsupported; original preserved");
            if(revision==1) return;
            if(resource==null) throw new IOException("Missing bundled "+name);
            var defaults=new YamlConfiguration();defaults.load(new InputStreamReader(resource,StandardCharsets.UTF_8));
            for(String field:FIELDS.get(name)) y.set(field,defaults.get(field));
            if(name.equals("gui/core.yml")) y.set("elements.R",null);
            if(name.equals("lang/zh_cn.yml")) y.set("logistics.range",null);
            if(name.equals("logistics.yml")) {y.set("radius-by-level",null);y.set("height",null);}
            y.set("manual-binding-version",1);ConfigRevisionWriter.write(path,y,".before-manual-binding.bak");
        }
    }
}
