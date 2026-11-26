package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/** Startup IO executor only; adds the new state text without replacing customized language entries. */
final class WarehouseOverviewMessages {
    private WarehouseOverviewMessages() {}
    static void apply(Path path,YamlConfiguration yaml,InputStream bundled) throws Exception {
        try(bundled) {
            int version=yaml.getInt("warehouse-overview-version",0);
            if(version<0||version>1) throw new IllegalArgumentException("lang/zh_cn.yml:warehouse-overview-version="+version);
            String key="warehouse-overview.empty";
            if(version==1) {
                if(!yaml.isString(key)) throw new IllegalArgumentException("lang/zh_cn.yml:"+key+" must be text");
                return;
            }
            if(bundled==null) throw new IllegalStateException("Missing bundled lang/zh_cn.yml");
            var defaults=new YamlConfiguration();defaults.load(new InputStreamReader(bundled,StandardCharsets.UTF_8));
            if(!yaml.contains(key)) yaml.set(key,defaults.getString(key));
            if(!yaml.isString(key)) throw new IllegalArgumentException("lang/zh_cn.yml:"+key+" must be text");
            yaml.set("warehouse-overview-version",1);
            ConfigRevisionWriter.write(path,yaml,".warehouse-overview-v0.bak");
        }
    }
}
