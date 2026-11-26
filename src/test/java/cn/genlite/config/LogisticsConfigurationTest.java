package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class LogisticsConfigurationTest {
    @TempDir Path root;
    @Test void migrationReplacesObsoleteCostsAndPreservesCommentsUnknownFieldsAndBackup() throws Exception {
        String name="genlite/普通收集器.yml";Path path=root.resolve("collector.yml");
        String before="# 用户注释\nschema-version: 1\ncustom: 51\nupgrades:\n  '2':\n    原石: 64\n";
        Files.writeString(path,before);var y=new YamlConfiguration();y.options().parseComments(true);y.load(path.toFile());
        LogisticsPresentationMigration.apply(path,name,y,getClass().getResourceAsStream("/"+name));
        assertFalse(y.contains("upgrades.2.原石"));assertEquals(2,y.getInt("upgrades.2.铁片"));assertEquals(51,y.getInt("custom"));
        assertTrue(Files.readString(path).contains("# 用户注释"));assertEquals(before,Files.readString(root.resolve("collector.yml.logistics-v0.bak")));
        String once=Files.readString(path);LogisticsPresentationMigration.apply(path,name,y,null);assertEquals(once,Files.readString(path));
    }
    @Test void policyRejectsInvalidPercentAndBothNewMenusHaveMappedShapes() throws Exception {
        var p=root.resolve("logistics.yml");Files.copy(Path.of("src/main/resources/logistics.yml"),p);
        assertEquals(2,LogisticsConfiguration.load(p).supplyLevel());
        Files.writeString(p,Files.readString(p).replace("energy-per-item: 8","energy-per-item: 0"));
        assertThrows(IllegalArgumentException.class,() -> LogisticsConfiguration.load(p));
        for(String name:List.of("core","core-fuel")) {
            var y=new YamlConfiguration();y.load(Path.of("src/main/resources/gui/"+name+".yml").toFile());
            assertEquals(4,y.getStringList("shape").size());
            for(String row:y.getStringList("shape")) {
                assertEquals(9,row.length());
                for(char c:row.toCharArray()) assertTrue(c==' ' || y.isConfigurationSection("elements."+c));
            }
        }
    }
}
