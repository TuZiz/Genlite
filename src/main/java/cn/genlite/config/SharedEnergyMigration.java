package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;

/** IO-only revision from fuel transfers to direct shared energy consumption. */
public final class SharedEnergyMigration {
    private SharedEnergyMigration() {}
    private static final Map<String,List<String>> FIELDS=Map.of(
            "logistics.yml",List.of("fuel.energy-per-item"),
            "gui/core.yml",List.of("elements.S.lore","elements.F.lore","elements.U.lore","elements.P.name","elements.P.lore"),
            "gui/core-fuel.yml",List.of("elements.#.lore"),
            "gui/generator.yml",List.of("elements.S.lore"),
            "gui/fuel.yml",List.of("elements.#.lore"),
            "gui/machine-hud.yml",List.of("generator","generator-detail","collector"),
            "lang/zh_cn.yml",List.of("supply-locked","energy.local","energy.core"));
    public static boolean supports(String name) {return FIELDS.containsKey(name) || name.startsWith("genlite/");}
    public static void apply(Path path,String name,YamlConfiguration y,InputStream resource) throws Exception {
        try(resource) {
            int revision=y.getInt("shared-energy-version",0);
            if(y.contains("shared-energy-version") && !y.isInt("shared-energy-version") || revision<0 || revision>1)
                throw new IllegalArgumentException(path+":shared-energy-version="+y.get("shared-energy-version")+" unsupported; original preserved");
            if(revision==1) return;
            if(resource==null) throw new IOException("Missing bundled "+name);
            var defaults=new YamlConfiguration();defaults.load(new InputStreamReader(resource,StandardCharsets.UTF_8));
            for(String field: name.startsWith("genlite/")?List.of("hologram.lines"):FIELDS.get(name)) y.set(field,defaults.get(field));
            if(name.equals("logistics.yml")) {
                for(String key:List.of("fuel.interval-seconds","fuel.low-percent","fuel.target-percent")) y.set(key,null);
                for(String key:List.of("schema-version","fuel.capacity-items")) y.setComments(key,y.getComments(key).stream().map(comment -> comment==null?null:comment
                        .replace("物流核心水平覆盖为方形，生成器方块坐标距离不超过半径；上下高度独立判定。","手动绑定同岛同世界的生成器，不限制距离与高度。")
                        .replace("9组燃料；Lv.2起解锁。只转移燃料，不额外收取运行燃料。","9组燃料；Lv.2起直接消耗核心能量，不向生成器转移燃料。")).toList());
                y.setComments("fuel.energy-per-item",defaults.getComments("fuel.energy-per-item"));
            }
            y.set("shared-energy-version",1);ConfigRevisionWriter.write(path,y,".before-shared-energy.bak");
        }
    }
}
