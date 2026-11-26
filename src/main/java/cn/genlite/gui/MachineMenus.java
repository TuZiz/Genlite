package cn.genlite.gui;

import cn.genlite.domain.*;
import cn.genlite.integration.IslandAccess;
import cn.genlite.platform.*;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import java.util.*;

/** GUI callbacks only validate, prepare parameters and call transactional services. */
public final class MachineMenus implements Listener {
    private final MachineEngine engine;
    private final MachineActions actions;
    private final IslandAccess dream;
    private final CraftItems items;
    private final Messages messages;
    private final InventoryTransfers transfers;
    private final ContainerMenus warehouse;
    private final FuelMenus fuel;
    private final FuelPressMenu press;
    private final GameTasks tasks;
    private final MachinePresence presence;
    private final MachinePanelRenderer renderer;
    private final Map<UUID,MenuSession> sessions=new java.util.concurrent.ConcurrentHashMap<>();
    public MachineMenus(Map<String,YamlConfiguration> configs,MachineEngine e,MachineActions a,IslandAccess d,CraftItems i,Messages m,InventoryTransfers t,cn.genlite.display.MachineText text,ContainerMenus warehouse,GameTasks tasks,MachinePresence presence) {
        engine=e;actions=a;dream=d;items=i;messages=m;transfers=t;this.warehouse=warehouse;
        this.tasks=tasks;
        this.presence=presence;
        renderer=new MachinePanelRenderer(configs,e,i,m,text);
        press=new FuelPressMenu(configs.get("fuel-press"),e,a,i,m,t);
        fuel=new FuelMenus(configs.get("fuel"),configs.get("core-fuel"),e,i,m,t,tasks,text,this::allowed,(p,id) -> open(p,id,"generator"));
    }
    public FuelMenus fuel() {return fuel;}
    public boolean allowed(Player p,Machine m) {
        return m!=null && !m.removed() && p.hasPermission("genlite.use") && dream.member(m.home(),p.getUniqueId())
                && (!m.locked() || m.owner().equals(p.getUniqueId()))
                && p.getWorld().getUID().equals(m.position().world())
                && p.getLocation().distanceSquared(new org.bukkit.Location(p.getWorld(),m.position().x()+0.5,m.position().y()+0.5,m.position().z()+0.5))<=64;
    }
    public void open(Player p,UUID id,String requested) {
        Machine m=engine.snapshot().machines().get(id);
        if(!engine.ready() || !allowed(p,m)) {messages.send(p,"permission");return;}
        String menu=FuelPress.is(m)?"fuel-press":m.collectorType()?"core":"generator";
        MenuSession session=new MenuSession(p.getUniqueId(),id,menu);
        draw(p,session,m);
        p.openInventory(session.getInventory());sessions.put(p.getUniqueId(),session);
    }
    @EventHandler public void click(InventoryClickEvent event) {
        if(!(event.getView().getTopInventory().getHolder() instanceof MenuSession s)) return;
        event.setCancelled(true);
        if(!(event.getWhoClicked() instanceof Player p) || sessions.get(p.getUniqueId())!=s || !s.player.equals(p.getUniqueId())) return;
        if (s.menu.equals("fuel-press")) {
            press.click(event,p,s,() -> engine.ready() && sessions.get(p.getUniqueId())==s
                && p.getOpenInventory().getTopInventory()==s.getInventory()
                && allowed(p,engine.snapshot().machines().get(s.machine)),
                () -> toggleHologram(p,s.machine,() -> {
                    if(sessions.get(p.getUniqueId())==s && p.getOpenInventory().getTopInventory()==s.getInventory()) {
                        Machine current=engine.snapshot().machines().get(s.machine);
                        if(allowed(p,current)) draw(p,s,current);
                    }
                }));
            return;
        }
        if(event.getRawSlot()<0 || event.getRawSlot()>=s.getInventory().getSize()) return;
        if(event.getClick()!=ClickType.LEFT && event.getClick()!=ClickType.RIGHT && event.getClick()!=ClickType.SHIFT_RIGHT) return;
        Machine m=engine.snapshot().machines().get(s.machine);
        if(!allowed(p,m)) {p.closeInventory();messages.send(p,"permission");return;}
        String action=s.actions.getOrDefault(event.getRawSlot(),"none");
        UUID user=p.getUniqueId();
        Runnable reopen=() -> {if(sessions.get(user)==s && allowed(p,engine.snapshot().machines().get(m.id()))) open(p,m.id(),s.menu);};
        switch(action) {
            case "refresh" -> tasks.player(p,reopen,() -> {});
            case "close" -> p.closeInventory();
            case "warehouse" -> tasks.player(p,() -> {if(sessions.get(user)==s && allowed(p,engine.snapshot().machines().get(m.id()))) warehouse.open(p);},() -> {});
            case "supply" -> {if(!engine.rules().acceptsFuel(m)) {messages.send(p,"supply-locked");return;}
                transfers.mutate(p,d -> {actions.toggle(d,m.id(),user,action);return null;},reopen);}
            case "mode" -> {if(event.isRightClick()) tasks.player(p,() -> {if(sessions.get(user)==s && allowed(p,engine.snapshot().machines().get(m.id()))) warehouse.open(p);},() -> {});else transfers.mutate(p,d -> {actions.toggle(d,m.id(),user,action);return null;},reopen);}
            case "lock","pause" -> transfers.mutate(p,d -> {actions.toggle(d,m.id(),user,action);return null;},reopen);
            case "hologram" -> toggleHologram(p,m.id(),reopen);
            case "dismantle" -> transfers.mutate(p,d -> {actions.dismantle(d,m.id(),user);return null;},p::closeInventory);
            case "upgrade" -> {
                if(m.level()>=5) {messages.send(p,"max-level");return;}
                transfers.paid(p,engine.rules().upgrade(m),d -> {actions.upgrade(d,m.id(),user,m.level());return null;},reopen);
            }
            case "fuel" -> {if(!engine.rules().acceptsFuel(m)) {messages.send(p,"supply-locked");return;} tasks.player(p,() -> {if(sessions.get(user)==s && allowed(p,engine.snapshot().machines().get(m.id()))) fuel.open(p,m.id());},() -> {});}
            case "input" -> {
                String item=action.equals("fuel")?engine.rules().fuelItem(m):engine.rules().types().get(m.type()).input();
                if(item==null) {messages.send(p,"unavailable");return;}
                if(event.isRightClick()) transfers.take(p,new ContainerStock.Source(ContainerStock.Kind.FUEL,m.id(),item),64,() -> allowed(p,engine.snapshot().machines().get(m.id())),reopen);
                else {
                    int capacity=action.equals("fuel")?engine.rules().level(m).fuelItems()-((m.fuel()+engine.rules().fuelUnits(m)-1)/engine.rules().fuelUnits(m)):engine.rules().level(m).bufferItems()-m.input();
                    int available=Arrays.stream(p.getInventory().getStorageContents()).filter(Objects::nonNull).filter(stack -> items.id(stack).equals(item)).mapToInt(ItemStack::getAmount).sum();
                    int amount=Math.min(64,Math.min(capacity,available));
                    if(amount<=0) {messages.send(p,capacity<=0?"full":"materials");return;}
                    transfers.paid(p,Map.of(item,amount),d -> {actions.deposit(d,m.id(),user,action,amount,m.level());return null;},reopen);
                }
            }
            case "output" -> transfers.take(p,new ContainerStock.Source(ContainerStock.Kind.OUTPUT,m.id(),engine.rules().types().get(m.type()).output()),64,() -> allowed(p,engine.snapshot().machines().get(m.id())),reopen);
            default -> { }
        }
    }
    @EventHandler public void drag(InventoryDragEvent e) {if(e.getView().getTopInventory().getHolder() instanceof MenuSession) e.setCancelled(true);}
    @EventHandler public void close(InventoryCloseEvent e) {if(e.getInventory().getHolder() instanceof MenuSession s) sessions.remove(e.getPlayer().getUniqueId(),s);}
    @EventHandler public void quit(PlayerQuitEvent e) {sessions.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void unload(org.bukkit.event.world.WorldUnloadEvent event) {
        sessions.forEach((id,session) -> {
            var machine=engine.snapshot().machines().get(session.machine);
            if(machine!=null && machine.position().world().equals(event.getWorld().getUID())) {
                sessions.remove(id,session);var player=Bukkit.getPlayer(id);
                if(player!=null) tasks.player(player,() -> {if(player.getOpenInventory().getTopInventory().getHolder()==session) player.closeInventory();},() -> {});
            }
        });
    }
    /** Called by the existing global heartbeat; each render returns to its player's owner scheduler. */
    @SuppressWarnings("deprecation")
    public void refresh() {
        for(var entry:sessions.entrySet()) {
            var session=entry.getValue();var player=Bukkit.getPlayer(entry.getKey());
            if(player==null) {sessions.remove(entry.getKey(),session);continue;}
            tasks.player(player,() -> {
                if(sessions.get(player.getUniqueId())!=session) return;
                if(player.getOpenInventory().getTopInventory()!=session.getInventory()) {sessions.remove(player.getUniqueId(),session);return;}
                var machine=engine.snapshot().machines().get(session.machine);
                if(!engine.ready() || !allowed(player,machine)) {sessions.remove(player.getUniqueId(),session);player.closeInventory();return;}
                draw(player,session,machine);
            },() -> sessions.remove(entry.getKey(),session));
        }
    }
    private void toggleHologram(Player player,UUID id,Runnable after) {
        Machine machine=engine.snapshot().machines().get(id);
        if(!allowed(player,machine)) return;
        var at=machine.position();
        var location=new org.bukkit.Location(player.getWorld(),at.x(),at.y(),at.z());
        UUID user=player.getUniqueId();
        transfers.mutate(player,draft -> {actions.toggle(draft,id,user,"hologram");return null;},() -> {
            presence.refresh(id,location);
            after.run();
        });
    }

    private void draw(Player player,MenuSession session,Machine machine) {
        if (FuelPress.is(machine)) press.draw(player,session,machine);
        else renderer.draw(player,session,machine);
    }

    public void clear() {sessions.clear();}
}
