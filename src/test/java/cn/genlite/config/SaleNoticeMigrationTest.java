package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SaleNoticeMigrationTest {
    @TempDir Path temporary;
    @Test void additiveIdempotentMigrationPreservesCustomTextAndComments() throws Exception {
        var path=temporary.resolve("lang.yml");var yaml=new YamlConfiguration();yaml.options().parseComments(true);
        yaml.set("sale.custom",42);yaml.setComments("sale.custom",List.of("自定义说明保留"));yaml.save(path.toFile());
        SaleNoticeMigration.apply(path,yaml,Files.newInputStream(Path.of("src/main/resources/lang/zh_cn.yml")));
        assertEquals(42,yaml.getInt("sale.custom"));assertTrue(Files.readString(path).contains("自定义说明保留"));
        assertTrue(yaml.getString("sale.income-summary").contains("<amount>"));
        assertTrue(yaml.getString("sale.income-summary").contains("<balance>"));
        String once=Files.readString(path);SaleNoticeMigration.apply(path,yaml,null);assertEquals(once,Files.readString(path));
        yaml.set("sale-notice-version",0);yaml.set("sale.income-summary","<#E8C878>自定义 <coins>");
        SaleNoticeMigration.apply(path,yaml,Files.newInputStream(Path.of("src/main/resources/lang/zh_cn.yml")));
        assertEquals("<#E8C878>自定义 <coins>",yaml.getString("sale.income-summary"));
    }
    @Test void revisionOneDefaultUpgradesButCustomFormatSurvives() throws Exception {
        var path=temporary.resolve("v1.yml");var yaml=new YamlConfiguration();
        yaml.set("sale-notice-version",1);
        yaml.set("sale.income-summary","<#8BCB88>自动出售 <#64748B>· <#CBD5E1>近一分钟收益 <#E8C878>+<coins> 金币");yaml.save(path.toFile());
        SaleNoticeMigration.apply(path,yaml,Files.newInputStream(Path.of("src/main/resources/lang/zh_cn.yml")));
        assertEquals(3,yaml.getInt("sale-notice-version"));assertTrue(yaml.getString("sale.income-summary").contains("当前余额"));
        yaml.set("sale-notice-version",1);yaml.set("sale.income-summary","<#E8C878>我的收益 <coins>");yaml.save(path.toFile());
        SaleNoticeMigration.apply(path,yaml,Files.newInputStream(Path.of("src/main/resources/lang/zh_cn.yml")));
        assertEquals("<#E8C878>我的收益 <coins>",yaml.getString("sale.income-summary"));
    }
    @Test void revisionTwoAddsSwitchFeedbackWithoutOverwritingSummaryOrCustomFeedback() throws Exception {
        var path=temporary.resolve("v2.yml");var yaml=new YamlConfiguration();
        yaml.set("sale-notice-version",2);yaml.set("sale.income-summary","<#AABBCC>自定义收益 <amount> 当前余额 <balance>");
        yaml.set("sale.notices.enabled","<#AABBCC>自定义开启");yaml.save(path.toFile());
        SaleNoticeMigration.apply(path,yaml,Files.newInputStream(Path.of("src/main/resources/lang/zh_cn.yml")));
        assertEquals("<#AABBCC>自定义收益 <amount> 当前余额 <balance>",yaml.getString("sale.income-summary"));
        assertEquals("<#AABBCC>自定义开启",yaml.getString("sale.notices.enabled"));assertTrue(yaml.isString("sale.notices.disabled"));
        assertEquals(3,yaml.getInt("sale-notice-version"));
    }
}
