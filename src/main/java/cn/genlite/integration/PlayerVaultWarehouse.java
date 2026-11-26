package cn.genlite.integration;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.logging.Level;

/** Player owner only. Optional service lookup: no PlayerVault dependency/API is bundled into Genlite. */
public final class PlayerVaultWarehouse {
    private PlayerVaultWarehouse() {}
    @SuppressWarnings({"unchecked","rawtypes"})
    public static boolean openTeam(JavaPlugin plugin,Player viewer,Runnable unavailable,boolean sourceLinked) {
        var vault=plugin.getServer().getPluginManager().getPlugin("PlayerVault");
        if(vault==null || !vault.isEnabled()) return false;
        try {
            Object enabled=vault.getClass().getMethod("teamWarehouseEnabled").invoke(vault);
            if(Boolean.FALSE.equals(enabled)) return false;
            if(enabled==null) return route(null,null,null,viewer,unavailable);
            if(!sourceLinked) {unavailable.run();return true;}
            var type=Class.forName("cn.playervault.api.PlayerVaultApi",false,vault.getClass().getClassLoader());
            type.getMethod("importTeam",java.util.UUID.class,java.util.UUID.class,java.util.Map.class,int.class);
            var api=plugin.getServer().getServicesManager().load((Class)type);
            return route(true,api,type,viewer,unavailable);
        } catch(ReflectiveOperationException|LinkageError error) {
            plugin.getLogger().log(Level.SEVERE,"PlayerVault central warehouse bridge failed: player="+viewer.getUniqueId(),error);
            unavailable.run();
            return true; // Do not open a second warehouse after an ambiguous external open.
        }
    }
    static boolean route(Boolean enabled,Object api,Class<?> type,Player viewer,Runnable unavailable) throws ReflectiveOperationException {
        if(Boolean.FALSE.equals(enabled)) return false;
        if(enabled==null || api==null || !Boolean.TRUE.equals(type.getMethod("ready").invoke(api))) {unavailable.run();return true;}
        type.getMethod("openTeam",Player.class).invoke(api,viewer);return true;
    }
}
