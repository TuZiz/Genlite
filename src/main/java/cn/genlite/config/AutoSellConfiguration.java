package cn.genlite.config;

import cn.genlite.domain.AutoSellRules;
import org.bukkit.configuration.file.YamlConfiguration;

final class AutoSellConfiguration {
    static AutoSellRules read(YamlConfiguration yaml) {
        if(!yaml.isBoolean("enabled")) throw new IllegalArgumentException("auto-sell.yml:enabled="+yaml.get("enabled")+"; expected boolean");
        if(!yaml.isInt("unlock-level")) throw new IllegalArgumentException("auto-sell.yml:unlock-level="+yaml.get("unlock-level")+"; expected integer 1..5");
        return new AutoSellRules(yaml.getBoolean("enabled"),yaml.getInt("unlock-level"));
    }
}
