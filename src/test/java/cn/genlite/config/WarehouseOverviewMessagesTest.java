package cn.genlite.config;

import java.nio.file.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class WarehouseOverviewMessagesTest {
    @TempDir Path temp;
    @Test void migrationPreservesCustomTextCommentsAndIsIdempotent() throws Exception {
        var path=temp.resolve("zh_cn.yml");
        Files.writeString(path,"# 自定义注释\nschema-version: 4\nunknown: '保留'\nwarehouse-overview:\n  empty: '<#AABBCC>自定义空仓库'\n");
        var yaml=new YamlConfiguration();yaml.options().parseComments(true);yaml.load(path.toFile());
        WarehouseOverviewMessages.apply(path,yaml,Files.newInputStream(Path.of("src/main/resources/lang/zh_cn.yml")));
        String once=Files.readString(path);
        assertEquals("<#AABBCC>自定义空仓库",yaml.getString("warehouse-overview.empty"));
        assertTrue(once.contains("自定义注释"));assertTrue(once.contains("保留"));
        assertTrue(Files.exists(path.resolveSibling("zh_cn.yml.warehouse-overview-v0.bak")));
        WarehouseOverviewMessages.apply(path,yaml,Files.newInputStream(Path.of("src/main/resources/lang/zh_cn.yml")));
        assertEquals(once,Files.readString(path));
    }
    @Test void addsOnlyTheMissingStateAndRejectsInvalidVersions() throws Exception {
        var path=temp.resolve("zh_cn.yml");Files.writeString(path,"schema-version: 4\n");
        var yaml=new YamlConfiguration();yaml.load(path.toFile());
        WarehouseOverviewMessages.apply(path,yaml,Files.newInputStream(Path.of("src/main/resources/lang/zh_cn.yml")));
        assertEquals("<#C5D0C3>仓库暂无物品",yaml.getString("warehouse-overview.empty"));
        yaml.set("warehouse-overview-version",2);
        assertTrue(assertThrows(IllegalArgumentException.class,() -> WarehouseOverviewMessages.apply(path,yaml,null)).getMessage().contains("warehouse-overview-version"));
    }
}
