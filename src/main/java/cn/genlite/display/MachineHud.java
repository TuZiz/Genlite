package cn.genlite.display;

import cn.genlite.config.MachineHudSettings;
import cn.genlite.domain.*;
import net.kyori.adventure.text.Component;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import org.bukkit.FluidCollisionMode;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.*;
import org.bukkit.event.server.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import java.util.*;
import java.util.logging.Level;

/** Paper ownership thread only. Xerr's installed HUD runtime is not certified for Folia. */
public final class MachineHud implements Listener,AutoCloseable {
    private final JavaPlugin plugin;
    private final MachineEngine engine;
    private final MachineHudSettings settings;
    private final MachineHudText text;
    private final Map<UUID,List<Component>> rendered=new HashMap<>();
    private final Set<UUID> failures=new HashSet<>();
    private XerrMachineRenderer renderer;
    private BukkitTask timer;
    private boolean closed,missingLayout;
    public MachineHud(JavaPlugin plugin,MachineEngine engine,MachineHudSettings settings,MachineHudText text) {
        this.plugin=plugin;this.engine=engine;this.settings=settings;this.text=text;
    }
    public void start() {
        if(!settings.enabled()) return;
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            plugin.getLogger().warning("Machine HUD disabled on Folia: installed Xerr HUD ownership is unverified; machine operation remains available.");
            return;
        } catch(ClassNotFoundException expected) { /* Paper */ }
        plugin.getServer().getPluginManager().registerEvents(this,plugin);
        connect();
        timer=plugin.getServer().getScheduler().runTaskTimer(plugin,this::update,1,settings.interval());
    }
    private void connect() {
        if(closed || !plugin.getServer().getPluginManager().isPluginEnabled("Xerr")) return;
        try {
            renderer=new XerrMachineRenderer();
            plugin.getLogger().info("Machine HUD enabled; Xerr="+plugin.getServer().getPluginManager().getPlugin("Xerr").getPluginMeta().getVersion()+"; layout="+settings.layout());
        } catch(RuntimeException | LinkageError error) {
            plugin.getLogger().log(Level.WARNING,"Machine HUD unavailable: Xerr 2.3.0 API linkage failed",error);
        }
    }
    private void update() {
        if(closed || renderer==null) return;
        try {
            if(!renderer.ready(settings.layout())) {
                clear();
                if(!missingLayout) plugin.getLogger().warning("Machine HUD waiting for Xerr layout="+settings.layout()+"; install integrations/xerr/core and regenerate/distribute the resource pack.");
                missingLayout=true;return;
            }
            missingLayout=false;
            for(Player player:plugin.getServer().getOnlinePlayers()) {
                try {draw(player);failures.remove(player.getUniqueId());}
                catch(RuntimeException error) {
                    hide(player);
                    if(failures.add(player.getUniqueId())) plugin.getLogger().log(Level.WARNING,"Machine HUD render failed; player="+player.getUniqueId()+"; layout="+settings.layout(),error);
                }
            }
        } catch(RuntimeException | LinkageError error) {
            plugin.getLogger().log(Level.WARNING,"Machine HUD stopped after Xerr API failure; layout="+settings.layout(),error);
            disconnect();
        }
    }
    private void draw(Player player) {
        var inventory=player.getOpenInventory().getType();
        if(!engine.ready() || !player.isOnline() || player.isDead() || !player.hasPermission("genlite.use")
                || !player.hasResourcePack() || (inventory!=InventoryType.CRAFTING && inventory!=InventoryType.CREATIVE)) {hide(player);return;}
        var eye=player.getEyeLocation();var world=eye.getWorld();
        // Bukkit ray tracing can load chunks: reject the short ray's bounding area first.
        double reach=settings.distance();
        for(int x=(int)Math.floor(eye.getX()-reach)>>4;x<=((int)Math.floor(eye.getX()+reach)>>4);x++)
            for(int z=(int)Math.floor(eye.getZ()-reach)>>4;z<=((int)Math.floor(eye.getZ()+reach)>>4);z++)
                if(!world.isChunkLoaded(x,z)) {hide(player);return;}
        var hit=world.rayTraceBlocks(eye,eye.getDirection(),reach,FluidCollisionMode.NEVER,false);
        var block=hit==null?null:hit.getHitBlock();
        if(block==null) {hide(player);return;}
        var snapshot=engine.snapshot();
        var position=new Position(world.getUID(),world.getKey().asString(),block.getX(),block.getY(),block.getZ());
        Machine machine=snapshot.machines().values().stream().filter(m -> !m.removed() && m.position().equals(position)).findFirst().orElse(null);
        if(machine==null || machine.removed()) {hide(player);return;}
        var active=engine.active();
        double progress=Production.status(machine,engine.rules(),snapshot,active).equals("running")?engine.progress(machine.id()):0;
        var lines=text.lines(machine,snapshot,active,player.isSneaking(),progress);
        if(!lines.equals(rendered.get(player.getUniqueId())) || !renderer.present(player)) {
            renderer.render(player,settings.layout(),lines);
            rendered.put(player.getUniqueId(),lines);
        }
    }
    private void hide(Player player) {
        if(rendered.remove(player.getUniqueId())!=null && renderer!=null) renderer.remove(player);
    }
    private void clear() {
        for(Player player:plugin.getServer().getOnlinePlayers()) {
            try {hide(player);}
            catch(RuntimeException | LinkageError error) {plugin.getLogger().log(Level.WARNING,"Machine HUD removal failed; player="+player.getUniqueId(),error);}
        }
        rendered.clear();failures.clear();
    }
    private void disconnect() {try {clear();} finally {renderer=null;}}
    @EventHandler public void quit(PlayerQuitEvent e) {hide(e.getPlayer());failures.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void world(PlayerChangedWorldEvent e) {hide(e.getPlayer());}
    @EventHandler public void pack(PlayerResourcePackStatusEvent e) {hide(e.getPlayer());}
    @EventHandler public void reload(CraftEngineReloadEvent e) {
        plugin.getServer().getScheduler().runTask(plugin,() -> {if(!closed) clear();});
    }
    @EventHandler public void enable(PluginEnableEvent e) {if(e.getPlugin().getName().equals("Xerr")) connect();}
    @EventHandler public void disable(PluginDisableEvent e) {if(e.getPlugin().getName().equals("Xerr")) disconnect();}
    @Override public void close() {
        closed=true;
        if(timer!=null) timer.cancel();
        disconnect();HandlerList.unregisterAll(this);
    }
}
