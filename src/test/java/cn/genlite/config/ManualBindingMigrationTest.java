package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ManualBindingMigrationTest {
    @TempDir Path root;
    @Test void upgradesPreviousRolloutPreservesFuelUnknownFieldsCommentsAndIsIdempotent() throws Exception {
        for(String name:List.of("logistics.yml","gui/core.yml","gui/machine-hud.yml","lang/zh_cn.yml","genlite/普通收集器.yml")) {
            Path path=root.resolve(name);Files.createDirectories(path.getParent());
            String old=Files.readString(Path.of("src/main/resources/"+name)).replace("manual-binding-version: 1\n","");
            old="# 用户保留注释\ncustom: 31\n"+old;
            if(name.equals("logistics.yml")) old+="radius-by-level:\n  '1': 8\nheight: 4\n";
            Files.writeString(path,old);var y=new YamlConfiguration();y.options().parseComments(true);y.load(path.toFile());
            if(name.equals("logistics.yml")) y.set("fuel.capacity-items",640);
            ManualBindingMigration.apply(path,name,y,getClass().getResourceAsStream("/"+name));
            assertEquals(31,y.getInt("custom"));assertTrue(Files.readString(path).contains("# 用户保留注释"));
            assertEquals(old,Files.readString(path.resolveSibling(path.getFileName()+".before-manual-binding.bak")));
            if(name.equals("logistics.yml")) {assertEquals(640,y.getInt("fuel.capacity-items"));assertFalse(y.contains("radius-by-level"));}
            if(name.equals("gui/core.yml")) assertFalse(y.contains("elements.R"));
            String once=Files.readString(path);ManualBindingMigration.apply(path,name,y,null);assertEquals(once,Files.readString(path));
        }
    }
}
