package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;

/** Additive sale text/font revision; preserves custom LCD/button layout and all unknown fields. */
public final class AutoSellMigration {
    private AutoSellMigration() {}
    public static void apply(Path path,String name,YamlConfiguration yaml,InputStream resource) throws Exception {
        try(resource) {
            if(!Set.of("lang/zh_cn.yml","gui/generator.yml").contains(name)) return;
            int version=yaml.getInt("auto-sell-version",0);if(version==2) return;
            if(version<0 || version>2) throw new IllegalArgumentException(path+":auto-sell-version="+version+" unsupported; original preserved");
            if(resource==null) throw new IOException(path+": missing auto-sale resource");
            var defaults=new YamlConfiguration();defaults.load(new InputStreamReader(resource,StandardCharsets.UTF_8));
            if(version==0 && name.startsWith("lang/")) {
                for(String key:List.of("mode.auto_sell","status.sale_pending","status.sale_unavailable","sale-unavailable","sale-buffer","sale-recovery-invalid"))
                    if(!yaml.contains(key)) yaml.set(key,defaults.get(key));
                copyMissing(yaml,defaults,"sale");
                if(yaml.getString("collector-required","").equals("<#FFB75E>⚠ <#E2E8F0>请先持 <#78FFD6>绑定工具 <#E2E8F0>将生成器连接至物流核心，再切换输出模式。"))
                    yaml.set("collector-required",defaults.get("collector-required"));
            } else if(version==0) {
                for(String key:List.of("pixel.labels.mode.auto_sell","pixel.labels.status.sale_pending","pixel.labels.status.sale_unavailable","pixel.upgrade.effects.auto-sell","sale"))
                    if(!yaml.contains(key)) yaml.set(key,defaults.get(key));
                for(String symbol:List.of("O","o")) {
                    String key="elements."+symbol+".lore";
                    var lore=new ArrayList<>(yaml.getStringList(key));
                    if(!lore.contains("<sale_details>")) {
                        int insertion=lore.size();
                        for(int i=0;i<lore.size();i++) if(lore.get(i).contains("[左键]")) {insertion=i;break;}
                        lore.add(insertion,"<sale_details>");yaml.set(key,lore);
                    }
                }
                String old=yaml.getString("pixel.characters","");String next=defaults.getString("pixel.characters","");
                if(!next.startsWith(old)) throw new IllegalArgumentException(path+":pixel.characters is not an append-only mapping; original preserved");
                if(!old.equals(next)) {
                    var widths=new ArrayList<>(yaml.getIntegerList("pixel.widths"));int count=old.codePointCount(0,old.length());
                    widths.addAll(defaults.getIntegerList("pixel.widths").subList(count,next.codePointCount(0,next.length())));
                    yaml.set("pixel.characters",next);yaml.set("pixel.widths",widths);
                }
            }
            if(name.startsWith("lang/")) {
                replaceDefault(yaml,defaults,"mode.auto_sell","<#E8C878>自动出售");
                replaceDefault(yaml,defaults,"sale.state.ready","<#8BCB88>可用");
            }
            yaml.set("auto-sell-version",2);ConfigRevisionWriter.write(path,yaml,version==0?".before-auto-sell.bak":".before-auto-sell-v2.bak");
        }
    }
    private static void replaceDefault(YamlConfiguration target,YamlConfiguration source,String key,String old) {
        if(!target.contains(key) || old.equals(target.getString(key))) target.set(key,source.get(key));
    }
    private static void copyMissing(YamlConfiguration target,YamlConfiguration source,String root) {
        var section=source.getConfigurationSection(root);if(section==null) return;
        for(String key:section.getKeys(true)) if(!section.isConfigurationSection(key) && !target.contains(root+"."+key)) target.set(root+"."+key,section.get(key));
    }
}
