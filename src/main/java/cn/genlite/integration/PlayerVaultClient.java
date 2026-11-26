package cn.genlite.integration;

import cn.genlite.domain.WarehouseDelivery;
import org.bukkit.plugin.java.JavaPlugin;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;

/** Global scheduler gateway; only immutable payloads/futures cross into the state writer. No API is bundled. */
public final class PlayerVaultClient {
    private final Object api;
    private final Class<?> type,targetType,itemType,amountType;
    @SuppressWarnings({"unchecked","rawtypes"})
    public static PlayerVaultClient find(JavaPlugin plugin) throws ReflectiveOperationException {
        var dependency=plugin.getServer().getPluginManager().getPlugin("PlayerVault");
        if(dependency==null || !dependency.isEnabled()) return null;
        var type=Class.forName("cn.playervault.api.PlayerVaultApi",false,dependency.getClass().getClassLoader());
        var api=plugin.getServer().getServicesManager().load((Class)type);
        if(!ready(api,type)) return null;
        return new PlayerVaultClient(api,type);
    }
    static boolean ready(Object api,Class<?> type) throws ReflectiveOperationException {
        return api!=null && Boolean.TRUE.equals(type.getMethod("ready").invoke(api))
                && Boolean.TRUE.equals(type.getMethod("teamEnabled").invoke(api))
                && Boolean.TRUE.equals(type.getMethod("teamReady").invoke(api));
    }
    private PlayerVaultClient(Object api,Class<?> type) throws ReflectiveOperationException {
        this.api=api;this.type=type;var loader=type.getClassLoader();
        targetType=Class.forName("cn.playervault.api.WarehouseTarget",false,loader);
        itemType=Class.forName("cn.playervault.api.ResourceItem",false,loader);
        amountType=Class.forName("cn.playervault.api.ResourceAmount",false,loader);
        type.getMethod("importTeam",UUID.class,UUID.class,Map.class,int.class); // Refuse an older partial bridge.
    }
    private Object target(UUID home) throws ReflectiveOperationException {return targetType.getMethod("team",UUID.class).invoke(null,home);}
    private void available(UUID home) throws ReflectiveOperationException {
        if(!Boolean.TRUE.equals(type.getMethod("teamAvailable",UUID.class).invoke(api,home))) throw new IllegalStateException("PlayerVault team unavailable: "+home);
    }
    public Map<String,WarehouseDelivery.Item> existing(UUID home) throws ReflectiveOperationException {
        available(home);Object view=type.getMethod("snapshot",targetType).invoke(api,target(home));
        var stock=(Map<?,?>)view.getClass().getMethod("stock").invoke(view);
        Map<String,WarehouseDelivery.Item> result=new HashMap<>();
        for(var entry:stock.entrySet()) {
            Object item=amountType.getMethod("item").invoke(entry.getValue());
            result.put(entry.getKey().toString(),new WarehouseDelivery.Item((String)itemType.getMethod("payload").invoke(item),(int)itemType.getMethod("maxStack").invoke(item)));
        }
        return Map.copyOf(result);
    }
    public CompletionStage<?> deliver(WarehouseDelivery delivery) {
        try {
            available(delivery.home());Map<String,Object> additions=new HashMap<>();
            for(var entry:delivery.amounts().entrySet()) {
                var definition=Objects.requireNonNull(delivery.items().get(entry.getKey()),"Delivery not encoded");
                Object item=itemType.getConstructor(String.class,String.class,int.class).newInstance(entry.getKey(),definition.payload(),definition.maxStack());
                additions.put(entry.getKey(),amountType.getConstructor(itemType,java.math.BigInteger.class).newInstance(item,entry.getValue()));
            }
            if(delivery.migration()) return (CompletionStage<?>)type.getMethod("importTeam",UUID.class,UUID.class,Map.class,int.class).invoke(api,delivery.home(),delivery.id(),additions,delivery.legacySlots());
            return (CompletionStage<?>)type.getMethod("transact",targetType,UUID.class,Map.class,Map.class).invoke(api,target(delivery.home()),delivery.id(),additions,Map.of());
        } catch(ReflectiveOperationException|RuntimeException error) {
            return CompletableFuture.failedFuture(error instanceof InvocationTargetException wrapped?wrapped.getCause():error);
        }
    }
}
