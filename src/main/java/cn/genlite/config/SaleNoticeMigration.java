package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/** Upgrade known default summary text only. Custom text/comments/unknown keys are retained. */
public final class SaleNoticeMigration {
    private static final String V1="<#8BCB88>自动出售 <#64748B>· <#CBD5E1>近一分钟收益 <#E8C878>+<coins> 金币";
    private SaleNoticeMigration() {}
    public static void apply(Path path,YamlConfiguration yaml,InputStream resource) throws Exception {
        try(resource) {
            int version=yaml.getInt("sale-notice-version",0);
            if(version<0 || version>3) throw new IllegalArgumentException(path+":sale-notice-version="+version+" unsupported");
            if(version==3) {
                if(!yaml.isString("sale.income-summary")) throw new IllegalArgumentException(path+":sale.income-summary missing or not a string");
                return;
            }
            if(resource==null) throw new IOException(path+": missing bundled notice language");
            var defaults=new YamlConfiguration();defaults.load(new InputStreamReader(resource,StandardCharsets.UTF_8));
            if(yaml.contains("sale.income-summary") && !yaml.isString("sale.income-summary")) throw new IllegalArgumentException(path+":sale.income-summary must be a string");
            if(version==1 && !yaml.contains("sale.income-summary")) throw new IllegalArgumentException(path+":sale.income-summary missing");
            if(!yaml.contains("sale.income-summary") || version<2 && V1.equals(yaml.getString("sale.income-summary")))
                yaml.set("sale.income-summary",defaults.getString("sale.income-summary"));
            for(String key:java.util.List.of("sale.notices.enabled","sale.notices.disabled"))
                if(!yaml.contains(key)) yaml.set(key,defaults.getString(key));
            yaml.set("sale-notice-version",3);ConfigRevisionWriter.write(path,yaml,".before-sale-notice-v3.bak");
        }
    }
}
