package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SharedEnergyMigrationTest {
    @TempDir Path root;
    @Test void upgradesFuelTransferSettingsAndMenusOnceKeepingCustomCapacityAndUnknowns() throws Exception {
        for(String name:List.of("logistics.yml","gui/core.yml","gui/core-fuel.yml","gui/generator.yml","gui/fuel.yml","gui/machine-hud.yml","lang/zh_cn.yml","genlite/木材生成器.yml")) {
            var path=root.resolve(name);Files.createDirectories(path.getParent());
            String before="# 用户注释\ncustom: 27\n"+Files.readString(Path.of("src/main/resources/"+name)).replace("shared-energy-version: 1\n","");
            Files.writeString(path,before);var y=new YamlConfiguration();y.options().parseComments(true);y.load(path.toFile());
            if(name.equals("logistics.yml")) {y.set("fuel.capacity-items",640);y.set("fuel.low-percent",25);y.set("fuel.interval-seconds",5);}
            SharedEnergyMigration.apply(path,name,y,getClass().getResourceAsStream("/"+name));
            assertEquals(27,y.getInt("custom"));assertTrue(Files.readString(path).contains("# 用户注释"));
            assertEquals(before,Files.readString(path.resolveSibling(path.getFileName()+".before-shared-energy.bak")));
            if(name.equals("logistics.yml")) {assertEquals(640,y.getInt("fuel.capacity-items"));assertEquals(8,y.getInt("fuel.energy-per-item"));assertFalse(y.contains("fuel.low-percent"));assertFalse(y.contains("fuel.interval-seconds"));}
            String once=Files.readString(path);SharedEnergyMigration.apply(path,name,y,null);assertEquals(once,Files.readString(path));
        }
    }
}
