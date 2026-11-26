package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class HologramButtonMigrationTest {
    @TempDir Path directory;
    @Test void addsTopRightButtonPreservingCustomTextCommentsAndIsIdempotent() throws Exception {
        Path path=directory.resolve("generator.yml");
        String original="# 用户注释\nshape:\n  - '####S####'\nelements:\n  '#':\n    action: none\n  S:\n    action: refresh\n    name: '自定义状态'\n  H:\n    action: none\nunknown: 42\n";
        Files.writeString(path,original);var yaml=load(path);
        apply(path,yaml);
        assertEquals(List.of("####S###I"),yaml.getStringList("shape"));
        assertEquals("hologram",yaml.getString("elements.I.action"));
        assertEquals("自定义状态",yaml.getString("elements.S.name"));
        assertEquals(42,yaml.getInt("unknown"));assertTrue(Files.readString(path).contains("# 用户注释"));
        assertEquals(original,Files.readString(directory.resolve("generator.yml.hologram-button-v0.bak")));
        String once=Files.readString(path);apply(path,load(path));assertEquals(once,Files.readString(path));
    }
    @Test void refusesToOverwriteExistingActionOrFutureVersion() throws Exception {
        Path path=directory.resolve("generator.yml");
        for(String original:List.of("hologram-button-version: 2\n","shape:\n  - '########X'\nelements:\n  X:\n    action: close\n")) {
            Files.writeString(path,original);
            assertThrows(IllegalArgumentException.class,() -> apply(path,load(path)));
            assertEquals(original,Files.readString(path));
        }
    }
    private YamlConfiguration load(Path p) throws Exception {var y=new YamlConfiguration();y.options().parseComments(true);y.load(p.toFile());return y;}
    private void apply(Path p,YamlConfiguration y) throws Exception {HologramButtonMigration.apply(p,y,getClass().getResourceAsStream("/gui/generator.yml"));}
}
