package cn.genlite.config;

import cn.genlite.domain.LogisticsRules;
import java.nio.file.Path;

public final class LogisticsConfiguration {
    private LogisticsConfiguration() {}
    public static LogisticsRules load(Path path) throws Exception {
        var d=ConfigDocument.load(path,"logistics.yml");
        return new LogisticsRules(d.integer("fuel.capacity-items",1,1728),
                d.integer("fuel.unlock-level",1,5),d.integer("fuel.energy-per-item",1,1024));
    }
}
