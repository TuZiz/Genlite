package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AutoSellMigrationTest {
    @TempDir Path temporary;
    @Test void menuAddsStableCharactersAndSaleLoreWithoutOverwritingCustomLayout() throws Exception {
        Path defaults=Path.of("src/main/resources/gui/generator.yml"),file=temporary.resolve("generator.yml");
        var yaml=new YamlConfiguration();yaml.load(defaults.toFile());yaml.set("auto-sell-version",null);
        yaml.set("sale",null);yaml.set("pixel.labels.mode.auto_sell",null);yaml.set("pixel.labels.status.sale_pending",null);yaml.set("pixel.labels.status.sale_unavailable",null);yaml.set("pixel.upgrade.effects.auto-sell",null);
        String chars=yaml.getString("pixel.characters");yaml.set("pixel.characters",chars.substring(0,133));yaml.set("pixel.widths",yaml.getIntegerList("pixel.widths").subList(0,133));
        yaml.set("elements.O.lore",List.of("<#CBD5E1>自定义输出说明","<#E8C878>[左键] 切换","<#94A3B8>[右键] 仓库"));
        yaml.set("pixel.lines.output-mode.x",119);yaml.set("custom-key","preserved");yaml.setComments("custom-key",List.of("中文说明保留"));yaml.save(file.toFile());
        AutoSellMigration.apply(file,"gui/generator.yml",yaml,Files.newInputStream(defaults));
        assertEquals(chars,yaml.getString("pixel.characters"));assertEquals(119,yaml.getInt("pixel.lines.output-mode.x"));assertEquals("preserved",yaml.getString("custom-key"));
        assertTrue(yaml.getStringList("elements.O.lore").getFirst().contains("自定义"));assertEquals("<sale_details>",yaml.getStringList("elements.O.lore").get(1));
        assertTrue(Files.readString(file).contains("中文说明保留"));assertTrue(Files.exists(file.resolveSibling("generator.yml.before-auto-sell.bak")));
        String once=Files.readString(file);AutoSellMigration.apply(file,"gui/generator.yml",yaml,Files.newInputStream(defaults));assertEquals(once,Files.readString(file));
        MachinePanelConfiguration.validate("generator",yaml);
    }
    @Test void languageAddsOnlyMissingSaleKeysAndRetainsCustomMessages() throws Exception {
        Path file=temporary.resolve("lang.yml"),defaults=Path.of("src/main/resources/lang/zh_cn.yml");
        var yaml=new YamlConfiguration();yaml.set("schema-version",4);yaml.set("sale-unavailable","<#E58A82>自定义不可用");yaml.set("unrelated",42);yaml.save(file.toFile());
        AutoSellMigration.apply(file,"lang/zh_cn.yml",yaml,Files.newInputStream(defaults));
        assertEquals("<#E58A82>自定义不可用",yaml.getString("sale-unavailable"));assertEquals(42,yaml.getInt("unrelated"));assertTrue(yaml.isString("sale.help-retry"));
        String once=Files.readString(file);AutoSellMigration.apply(file,"lang/zh_cn.yml",yaml,Files.newInputStream(defaults));assertEquals(once,Files.readString(file));
    }
    @Test void validatesFeatureTypesAndLevelBounds() {
        var yaml=new YamlConfiguration();yaml.set("enabled",true);yaml.set("unlock-level",3);
        assertEquals(3,AutoSellConfiguration.read(yaml).unlockLevel());yaml.set("unlock-level",6);assertThrows(IllegalArgumentException.class,() -> AutoSellConfiguration.read(yaml));
        yaml.set("unlock-level",3);yaml.set("enabled","true");assertThrows(IllegalArgumentException.class,() -> AutoSellConfiguration.read(yaml));
    }
    @Test void v1UpdatesOnlyKnownDefaultStatusTextAndIsIdempotent() throws Exception {
        Path defaults=Path.of("src/main/resources/lang/zh_cn.yml");
        for(boolean custom:List.of(false,true)) {
            Path file=temporary.resolve(custom?"custom.yml":"defaults.yml");
            var yaml=new YamlConfiguration();yaml.options().parseComments(true);yaml.load(defaults.toFile());yaml.set("auto-sell-version",1);
            yaml.set("mode.auto_sell",custom?"<#AABBCC>自定义出售":"<#E8C878>自动出售");
            yaml.set("sale.state.ready",custom?"<#AABBCC>自定义就绪":"<#8BCB88>可用");
            yaml.set("unknown",42);yaml.setComments("unknown",List.of("保留中文注释"));yaml.save(file.toFile());
            AutoSellMigration.apply(file,"lang/zh_cn.yml",yaml,Files.newInputStream(defaults));
            assertEquals(custom?"<#AABBCC>自定义出售":"<#8BCB88>自动出售",yaml.getString("mode.auto_sell"));
            assertEquals(custom?"<#AABBCC>自定义就绪":"<#8BCB88>运行中",yaml.getString("sale.state.ready"));
            assertEquals(42,yaml.getInt("unknown"));assertTrue(Files.readString(file).contains("保留中文注释"));
            assertTrue(Files.exists(file.resolveSibling(file.getFileName()+".before-auto-sell-v2.bak")));
            String once=Files.readString(file);AutoSellMigration.apply(file,"lang/zh_cn.yml",yaml,Files.newInputStream(defaults));assertEquals(once,Files.readString(file));
        }
    }
}
