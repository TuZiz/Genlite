package cn.genlite.config;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.configuration.file.YamlConfiguration;

/** Upgrades the in-memory press layout while keeping existing text and the original file. */
final class FuelPressConfiguration {
    private FuelPressConfiguration() {}

    static void prepare(String name,YamlConfiguration yaml,InputStream resource) throws Exception {
        var defaults=new YamlConfiguration();
        try (var in=new InputStreamReader(resource,StandardCharsets.UTF_8)) { defaults.load(in); }
        if(name.equals("gui/fuel-press.yml")) {
            var doc=new ConfigDocument(name,yaml);
            int version=doc.integer("schema-version",1,2);
            var shape=yaml.getStringList("shape");
            var supported=defaults.getStringList("shape");
            if(version==1 && (shape.equals(java.util.List.of("         "," I     O ","         "))
                || shape.equals(java.util.List.of("         "," I  D  O ","        H")))) {
                yaml.set("shape",supported);
                yaml.set("schema-version",2);
            } else if(version!=2 || !shape.equals(supported)) throw doc.invalid("shape");
            doc.integer("pixel.base",0x106200,0x106200);
        } else {
            replaceLegacy(yaml,defaults,"range","<#FF6B6B>✖ <#E2E8F0>仅限绑定 <#FFF6B7>同一空岛、同一世界 <#E2E8F0>内的生成器和物流核心。");
            replaceLegacy(yaml,defaults,"selected","<#A8FF78>✔ <#E2E8F0>已选定当前机器，请持绑定工具 <#FFF6B7>[右键] <#E2E8F0>另一台生成器或物流核心。");
        }
        String section=name.startsWith("lang/")?"fuel-press":"elements";
        for(var entry:defaults.getConfigurationSection(section).getValues(true).entrySet()) {
            if(entry.getValue() instanceof org.bukkit.configuration.ConfigurationSection) continue;
            String key=section+"."+entry.getKey();
            if(!yaml.contains(key)) yaml.set(key,entry.getValue());
        }
    }

    private static void replaceLegacy(YamlConfiguration yaml,YamlConfiguration defaults,String key,String old) {
        if (old.equals(yaml.getString(key))) yaml.set(key,defaults.getString(key));
    }
}
