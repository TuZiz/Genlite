package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class MachineLevelWordingTest {
    @TempDir Path directory;
    @Test void customTemplateUnknownFieldsCommentsAndBackupSurviveIdempotentMigration() throws Exception {
        Path file=directory.resolve("core.yml");String old="# 注释\nschema-version: 1\ncustom: 42\nelements:\n  F:\n    lore:\n      - '<#ABCDEF>自定义 Lv.<level> / Lv.2 解锁'\n";
        Files.writeString(file,old);var yaml=new YamlConfiguration();yaml.options().parseComments(true);yaml.load(file.toFile());
        MachineLevelWording.apply(file,"gui/core.yml",yaml);
        assertEquals("<#ABCDEF>自定义 <level>级 / 2级 解锁",yaml.getStringList("elements.F.lore").getFirst());
        assertEquals(42,yaml.getInt("custom"));assertTrue(Files.readString(file).contains("# 注释"));
        assertEquals(old,Files.readString(file.resolveSibling("core.yml.level-wording-v0.bak")));
        String once=Files.readString(file);MachineLevelWording.apply(file,"gui/core.yml",yaml);assertEquals(once,Files.readString(file));
    }
}
