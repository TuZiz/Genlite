package cn.genlite.config;

import org.bukkit.configuration.file.YamlConfiguration;
import java.nio.file.*;

/** Offline configuration-copy preparation only; never opens the machine ledger or a database. */
public final class PrepareWarehouseOverview {
    public static void main(String[] args) throws Exception {
        Path source=Path.of(args[0]),language=Path.of(args[1]);
        var yaml=new YamlConfiguration();yaml.options().parseComments(true);yaml.load(language.toFile());
        WarehouseOverviewMessages.apply(language,yaml,Files.newInputStream(source.resolve("lang/zh_cn.yml")));
        var gui=new YamlConfiguration();gui.load(source.resolve("gui/warehouse-overview.yml").toFile());
        WarehouseOverviewConfiguration.validate(gui);
        if(args.length>2) {
            Path target=Path.of(args[2]);var installed=new YamlConfiguration();installed.options().parseComments(true);installed.load(target.toFile());
            WarehouseOverviewMigration.apply(target,installed,Files.newInputStream(source.resolve("gui/warehouse-overview.yml")));
        }
        if(args.length>3) {
            Path target=Path.of(args[3]);var installed=new YamlConfiguration();installed.options().parseComments(true);installed.load(target.toFile());
            ContainerConfigurationMigration.upgrade(target,"gui/warehouse.yml",installed,Files.newInputStream(source.resolve("gui/warehouse.yml")));
        }
        System.out.println("Warehouse overview configuration copy validated; no runtime data accessed.");
    }
}
