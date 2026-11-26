package cn.genlite.config;

import java.nio.file.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class WarehouseOverviewMigrationTest {
    @TempDir Path temp;
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints={1,2,3,4})
    void upgradesManagedLayoutPreservesCustomTextUnknownKeysCommentsAndIsIdempotent(int revision) throws Exception {
        Path source=Path.of("src/main/resources/gui/warehouse-overview.yml"),path=temp.resolve("warehouse-overview.yml");
        var yaml=new YamlConfiguration();yaml.options().parseComments(true);yaml.load(source.toFile());
        yaml.set("schema-version",revision);yaml.set("shape",java.util.List.of("O    O   ","O    O   ","O    O   ","P  GGG XN"));
        yaml.set("elements.P.name","<#AABBCC>自定义上一页");yaml.set("unknown","保留");yaml.setComments("unknown",java.util.List.of("自定义注释"));
        yaml.set("elements.C",null);yaml.set("glyphs.separators",null);Files.writeString(path,yaml.saveToString());
        String before=Files.readString(path);
        WarehouseOverviewMigration.apply(path,yaml,Files.newInputStream(source));
        assertEquals(5,yaml.getInt("schema-version"));assertEquals("<#AABBCC>自定义上一页",yaml.getString("elements.P.name"));
        assertEquals(2,yaml.getString("glyphs.separators").length());
        assertTrue(yaml.contains("glyphs.labels.minecraft:dirt.chars"));
        assertTrue(yaml.contains("glyphs.labels.minecraft:grass_block.chars"));
        assertEquals("保留",yaml.getString("unknown"));assertTrue(Files.readString(path).contains("自定义注释"));
        assertEquals(before,Files.readString(path.resolveSibling("warehouse-overview.yml.warehouse-overview-v"+revision+".bak")));
        String once=Files.readString(path);WarehouseOverviewMigration.apply(path,yaml,Files.newInputStream(source));assertEquals(once,Files.readString(path));
    }
    @Test void invalidRevisionDoesNotModifyOriginal() throws Exception {
        Path path=temp.resolve("invalid.yml");Files.writeString(path,"schema-version: 99\n");
        var yaml=new YamlConfiguration();yaml.load(path.toFile());
        assertThrows(IllegalArgumentException.class,() -> WarehouseOverviewMigration.apply(path,yaml,null));
        assertEquals("schema-version: 99\n",Files.readString(path));
    }
}
