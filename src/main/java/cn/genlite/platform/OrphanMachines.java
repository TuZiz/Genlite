package cn.genlite.platform;

import cn.genlite.domain.*;
import cn.genlite.gui.Messages;
import cn.genlite.integration.IslandAccess;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Placement reservations span registration/rollback. Cleanup runs on the block's ownership thread. */
public final class OrphanMachines {
    private final Set<Position> placements=ConcurrentHashMap.newKeySet();
    private final JavaPlugin plugin;
    private final MachineEngine engine;
    private final IslandAccess islands;
    private final Messages messages;
    public OrphanMachines(JavaPlugin plugin,MachineEngine engine,IslandAccess islands,Messages messages) {
        this.plugin=plugin;this.engine=engine;this.islands=islands;this.messages=messages;
    }
    public void placing(Position position) {placements.add(position);}
    public void completed(Position position) {placements.remove(position);}
    public void remove(Player player,Location location,String type) {
        Position position=MachinePresence.position(location);
        if(!engine.ready()) {messages.send(player,"unavailable");return;}
        if(placements.contains(position) || engine.at(position)!=null) {messages.send(player,"busy");return;}
        var home=islands.homeId(position);
        if(!player.hasPermission("genlite.use") || home==null || !islands.member(home,player.getUniqueId())) {
            messages.send(player,"permission");return;
        }
        if(!type.equals(MachinePresence.type(CraftEngineBlocks.getCustomBlockState(location.getBlock())))) {
            messages.send(player,"missing");return;
        }
        // No durable record means there is no verified inventory/level/shell to refund.
        if(CraftEngineBlocks.remove(location.getBlock(),null,false,false,true)) {
            plugin.getLogger().info("Removed unregistered machine without loot: type="+type+", player="+player.getUniqueId()+", at="+position);
            messages.send(player,"done");
        } else {
            plugin.getLogger().warning("Unregistered machine removal refused by CraftEngine: type="+type+", player="+player.getUniqueId()+", at="+position);
            messages.send(player,"unavailable");
        }
    }
    public void clear() {placements.clear();}
}
