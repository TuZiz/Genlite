import cn.genlite.config.*;
import org.bukkit.configuration.file.YamlConfiguration;
import java.nio.file.*;
import java.io.*;
import java.util.*;

/** Offline preparation against a copied configuration directory; never opens world/player state. */
public class PrepareLogistics {
    public static void main(String[] args) throws Exception {
        Path resources=Path.of(args[0]),stage=Path.of(args[1]);
        for(String name:List.of("logistics.yml","gui/core.yml","gui/core-fuel.yml")) {
            Path target=stage.resolve(name);Files.createDirectories(target.getParent());
            if(!Files.exists(target)) Files.copy(resources.resolve(name),target);
        }
        for(String name:List.of("lang/zh_cn.yml","gui/generator.yml","gui/machine-hud.yml")) {
            Path target=stage.resolve(name);var y=new YamlConfiguration();y.options().parseComments(true);y.load(target.toFile());
            if(name.equals("gui/generator.yml")) HologramButtonMigration.apply(target,y,Files.newInputStream(resources.resolve(name)));
            LogisticsPresentationMigration.apply(target,name,y,Files.newInputStream(resources.resolve(name)));
        }
        for(String name:List.of("logistics.yml","gui/core.yml","gui/machine-hud.yml","lang/zh_cn.yml")) {
            Path target=stage.resolve(name);var y=new YamlConfiguration();y.options().parseComments(true);y.load(target.toFile());
            ManualBindingMigration.apply(target,name,y,Files.newInputStream(resources.resolve(name)));
        }
        MachineConfigurations.read(stage.resolve("genlite"));
        for(String name:List.of("logistics.yml","gui/core.yml","gui/core-fuel.yml","gui/generator.yml","gui/fuel.yml","gui/machine-hud.yml","lang/zh_cn.yml")) {
            Path target=stage.resolve(name);var y=new YamlConfiguration();y.options().parseComments(true);y.load(target.toFile());
            SharedEnergyMigration.apply(target,name,y,Files.newInputStream(resources.resolve(name)));
        }
        LogisticsConfiguration.load(stage.resolve("logistics.yml"));
        System.out.println("Prepared logistics configs: "+stage);
    }
}
