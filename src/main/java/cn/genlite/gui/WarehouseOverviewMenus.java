package cn.genlite.gui;

import cn.genlite.domain.MachineEngine;
import cn.genlite.integration.IslandAccess;
import cn.genlite.platform.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Paged warehouse; commands and machines share the same island access policy. */
public final class WarehouseOverviewMenus implements Listener {
    private final MachineEngine engine;
    private final IslandAccess islands;
    private final Messages messages;
    private final GameTasks tasks;
    private final Consumer<Player> global;
    private final WarehouseOverviewRenderer renderer;
    private final WarehouseOverviewClicks clicks;
    private final InventoryTransfers transfers;
    private final Map<UUID,WarehouseOverviewSession> sessions=new ConcurrentHashMap<>();
    public WarehouseOverviewMenus(YamlConfiguration config,MachineEngine engine,IslandAccess islands,CraftItems items,
                                  Messages messages,GameTasks tasks,InventoryTransfers transfers,Consumer<Player> global) {
        this.engine=engine;this.islands=islands;this.messages=messages;this.tasks=tasks;this.global=global;
        renderer=new WarehouseOverviewRenderer(config,items,messages);
        this.transfers=transfers;clicks=new WarehouseOverviewClicks(items,messages,transfers);
    }
    private boolean allowed(WarehouseOverviewSession s) {
        var p=s.viewer;
        return engine.ready()&&!engine.snapshot().warehouseLink().enabled()&&p.isOnline()&&p.hasPermission("genlite.use")&&s.world.equals(p.getWorld().getUID())
                &&s.home.equals(islands.memberHome(p.getUniqueId()))&&islands.member(s.home,p.getUniqueId());
    }
    public void open(Player p) {
        UUID home=islands.memberHome(p.getUniqueId());
        if(home==null) {messages.send(p,"holograms.no-home");return;}
        var s=new WarehouseOverviewSession(p,home);
        if(!allowed(s)) {messages.send(p,"permission");return;}
        draw(s);p.openInventory(s.inventory);sessions.put(p.getUniqueId(),s);
        transfers.recover(p);
    }
    private void draw(WarehouseOverviewSession s) {
        var stock=engine.snapshot().warehouses().getOrDefault(s.home,Map.of());
        renderer.draw(s,WarehousePage.of(stock,s.page),engine.rules().warehouseSlots());
    }
    @EventHandler public void click(InventoryClickEvent e) {
        if(!(e.getView().getTopInventory().getHolder() instanceof WarehouseOverviewSession s)) return;
        e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player p)||sessions.get(p.getUniqueId())!=s) return;
        if(!allowed(s)) {p.closeInventory();messages.send(p,"permission");return;}
        String action=s.actions.getOrDefault(e.getRawSlot(),"none");
        if(action.equals("stock") || e.getRawSlot()>=s.inventory.getSize()) {
            clicks.click(e,p,s,() -> current(s),() -> {if(current(s)) draw(s);});return;
        }
        if(e.getClick()!=ClickType.LEFT&&e.getClick()!=ClickType.RIGHT) return;
        // Defer changes out of InventoryClickEvent; validate the same session after the handoff.
        tasks.player(p,() -> {
            if(!current(s)) return;
            switch(action) {
                case "previous" -> {s.page--;draw(s);}
                case "next" -> {s.page++;draw(s);}
                case "global" -> global.accept(p);
                case "close" -> p.closeInventory();
                default -> { }
            }
        },() -> sessions.remove(p.getUniqueId(),s));
    }
    private boolean current(WarehouseOverviewSession s) {
        return sessions.get(s.viewer.getUniqueId())==s && s.viewer.getOpenInventory().getTopInventory().getHolder()==s && allowed(s);
    }
    @EventHandler public void drag(InventoryDragEvent e) {
        if(!(e.getView().getTopInventory().getHolder() instanceof WarehouseOverviewSession s)) return;
        e.setCancelled(true);
        if(e.getWhoClicked() instanceof Player p && current(s)) clicks.drag(e,p,s,() -> current(s),() -> {if(current(s)) draw(s);});
    }
    @EventHandler public void close(InventoryCloseEvent e) {if(e.getInventory().getHolder() instanceof WarehouseOverviewSession s) sessions.remove(e.getPlayer().getUniqueId(),s);}
    @EventHandler public void quit(PlayerQuitEvent e) {sessions.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void unload(WorldUnloadEvent e) {sessions.entrySet().removeIf(entry -> entry.getValue().world.equals(e.getWorld().getUID()));}
    public void refresh() {
        for(var s:sessions.values()) tasks.player(s.viewer,() -> {
            if(sessions.get(s.viewer.getUniqueId())!=s) return;
            if(s.viewer.getOpenInventory().getTopInventory()!=s.inventory) {sessions.remove(s.viewer.getUniqueId(),s);return;}
            if(!allowed(s)) {sessions.remove(s.viewer.getUniqueId(),s);s.viewer.closeInventory();return;}
            draw(s);
        },() -> sessions.remove(s.viewer.getUniqueId(),s));
    }
    public void clear() {sessions.clear();}
}
