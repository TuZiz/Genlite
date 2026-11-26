package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MachinePanelMigrationTest {
    @TempDir Path directory;
    @Test void pairedLayoutMigrationKeepsCommentsCustomHoverTextAndIsIdempotent() throws Exception {
        for(String name:List.of("generator","core")) {
            Path p=directory.resolve(name+".yml");
            String old="# 用户注释\nschema-version: "+(name.equals("core")?1:4)+"\nshape:\n  - '####S###H'\nelements:\n  S:\n    name: '<#AABBCC>自定义状态'\n    action: 'refresh'\n  H:\n    action: 'hologram'\nunknown: 42\n";
            Files.writeString(p,old);var y=new YamlConfiguration();y.options().parseComments(true);y.load(p.toFile());
            apply(p,name,y);assertEquals(42,y.getInt("unknown"));assertEquals("<#AABBCC>自定义状态",y.getString("elements.S.name"));
            assertEquals("genlite:machine_panel_blank",y.getString("elements.F.model"));
            assertEquals("genlite:machine_panel_blank",y.getString("elements.O.model"));
            assertEquals(old,Files.readString(p.resolveSibling(name+".yml.machine-panel-v0.bak")));
            assertTrue(Files.readString(p).contains("# 用户注释"));String once=Files.readString(p);
            apply(p,name,y);assertEquals(once,Files.readString(p));
        }
    }
    @Test void remappingV9KeepsTheWidePanelAndCustomText() throws Exception {
        Path path=directory.resolve("generator.yml");
        var y=new YamlConfiguration();
        y.load(Path.of("src/main/resources/gui/generator.yml").toFile());
        y.set("machine-panel-version",9);
        y.set("pixel.base",0x108000);
        y.set("pixel.stride",null);
        y.set("pixel.lines.batch.text","<output_item> / <seconds>秒");
        y.save(path.toFile());
        byte[] before=Files.readAllBytes(path);
        apply(path,"generator",y);
        assertEquals(10,y.getInt("machine-panel-version"));
        assertEquals(0x106400,y.getInt("pixel.base"));
        assertEquals(256,y.getInt("pixel.stride"));
        assertEquals("<output_item> / <seconds>秒",y.getString("pixel.lines.batch.text"));
        assertArrayEquals(before,Files.readAllBytes(directory.resolve("generator.yml.machine-panel-v9.bak")));
        var once=Files.readAllBytes(path);
        apply(path,"generator",y);
        assertArrayEquals(once,Files.readAllBytes(path));
    }

    private void apply(Path path,String name,YamlConfiguration y) throws Exception {
        MachinePanelMigration.apply(path,"gui/"+name+".yml",y,getClass().getResourceAsStream("/gui/"+name+".yml"));
    }
    @Test void previousPixelRevisionReceivesAlignedLayoutWithoutLosingHoverText() throws Exception {
        Path p=directory.resolve("core.yml");
        String old=Files.readString(Path.of("src/main/resources/gui/core.yml")).replace("machine-panel-version: 10","machine-panel-version: 6");
        Files.writeString(p,old);var y=new YamlConfiguration();y.options().parseComments(true);y.load(p.toFile());
        y.set("elements.f.name","<#ABCDEF>保留燃料名称");y.set("pixel.lines.output-hint.x",1);
        apply(p,"core",y);
        assertEquals(10,y.getInt("machine-panel-version"));assertEquals(9,y.getInt("pixel.lines.bound.x"));
        assertFalse(y.contains("pixel.lines.output-hint.align"));
        assertEquals("<#ABCDEF>保留燃料名称",y.getString("elements.f.name"));
        assertEquals(old,Files.readString(p.resolveSibling("core.yml.machine-panel-v6.bak")));
        String once=Files.readString(p);apply(p,"core",y);assertEquals(once,Files.readString(p));
    }
    @Test void wideRevisionPreservesHoverAndCustomStatusLabelsAndIsIdempotent() throws Exception {
        for(String name:List.of("generator","core")) {
            Path p=directory.resolve(name+"-v7.yml");
            var y=new YamlConfiguration();y.options().parseComments(true);
            y.load(Path.of("src/main/resources/gui/"+name+".yml").toFile());
            y.set("machine-panel-version",7);
            y.set("pixel.lines.fuel-count.x",42);
            y.set("pixel.labels.control.locked","自定锁定");
            y.set("pixel.lines.upgrade.text","自定升级");
            y.set("elements.U.lore",List.of("<#ABCDEF>保留说明"));
            y.set("unknown",42);y.setComments("unknown",List.of("用户注释"));
            y.save(p.toFile());String original=Files.readString(p);
            apply(p,name,y);
            assertEquals(10,y.getInt("machine-panel-version"));
            assertEquals(31,y.getInt("pixel.lines.fuel-count.x"));
            assertEquals("自定锁定",y.getString("pixel.labels.control.locked"));
            assertEquals("升级",y.getString("pixel.lines.upgrade.text"));
            assertEquals(List.of("<#ABCDEF>保留说明"),y.getStringList("elements.U.lore"));
            assertEquals(42,y.getInt("unknown"));
            assertTrue(Files.readString(p).contains("# 用户注释"));
            assertEquals(original,Files.readString(p.resolveSibling(p.getFileName()+".machine-panel-v7.bak")));
            assertEquals("center",y.getString("pixel.lines.control.align"));
            assertEquals(63,y.getInt("pixel.lines.control.x"));
            assertEquals(50,y.getInt("pixel.lines.control.width"));
            String once=Files.readString(p);apply(p,name,y);assertEquals(once,Files.readString(p));
        }
    }
}
