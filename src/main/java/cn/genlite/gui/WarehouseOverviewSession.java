package cn.genlite.gui;

import java.util.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import net.kyori.adventure.text.Component;

final class WarehouseOverviewSession implements InventoryHolder {
    final Player viewer;
    final UUID home,world;
    final Map<Integer,String> actions=new HashMap<>();
    final Map<Integer,String> stock=new HashMap<>();
    Inventory inventory;
    int page;
    WarehousePage shown;
    Component title;
    WarehouseOverviewSession(Player viewer,UUID home) {
        this.viewer=viewer;this.home=home;this.world=viewer.getWorld().getUID();
    }
    @Override public Inventory getInventory() {return inventory;}
}
