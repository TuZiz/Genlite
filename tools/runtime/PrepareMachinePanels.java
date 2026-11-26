import cn.genlite.config.MachinePanelConfiguration;
import cn.genlite.config.MachinePanelMigration;
import cn.genlite.config.MachineLevelWording;
import org.bukkit.configuration.file.YamlConfiguration;
import java.nio.file.*;
import java.util.*;

/** Config-only staging. No server, ledger, machine or player data is loaded. */
public class PrepareMachinePanels {
    public static void main(String[] args) throws Exception {
        Path resources=Path.of(args[0]),stage=Path.of(args[1]);
        for(String name:List.of("generator","core")) {
            Path path=stage.resolve("gui/"+name+".yml");var y=new YamlConfiguration();y.options().parseComments(true);y.load(path.toFile());
            MachinePanelMigration.apply(path,"gui/"+name+".yml",y,Files.newInputStream(resources.resolve("gui/"+name+".yml")));
            MachineLevelWording.apply(path,"gui/"+name+".yml",y);
            MachinePanelConfiguration.validate(name,y);
            if(!"genlite:fuel".equals(y.getString("elements.f.item")) || !"CHEST".equals(y.getString("elements.o.material"))) throw new AssertionError("Native anchors missing");
            String first=Files.readString(path);
            MachinePanelMigration.apply(path,"gui/"+name+".yml",y,Files.newInputStream(resources.resolve("gui/"+name+".yml")));
            if(!first.equals(Files.readString(path))) throw new AssertionError("Not idempotent");
        }
        for(String name:List.of("lang/zh_cn.yml","gui/machine-hud.yml","genlite/普通收集器.yml")) {
            Path path=stage.resolve(name);var y=new YamlConfiguration();y.options().parseComments(true);y.load(path.toFile());
            MachineLevelWording.apply(path,name,y);String first=Files.readString(path);
            MachineLevelWording.apply(path,name,y);if(!first.equals(Files.readString(path))) throw new AssertionError("Level wording not idempotent: "+name);
        }
        System.out.println("Both production menus migrated and validated twice; native slots preserved; no ledger loaded.");
    }
}
