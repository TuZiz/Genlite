package cn.genlite.integration;

import cn.genlite.domain.Sale;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.*;
import org.bukkit.plugin.*;
import org.junit.jupiter.api.Test;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;

class EcolinkSalePaymentTest {
    public interface QuietApi {CompletableFuture<BigDecimal> creditVaultQuiet(UUID request,UUID player,String name,BigDecimal amount);}
    @SuppressWarnings("unchecked") private static <T> T proxy(Class<T> type,InvocationHandler handler) {return (T)Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},handler);}
    @Test void asyncBridgeUsesSameRequestAndNeverFallsBackToNoisyVault() throws Exception {
        var pending=new AtomicReference<>(new CompletableFuture<BigDecimal>());var calls=new AtomicInteger();var enabled=new AtomicBoolean(true);
        var sale=new Sale(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),"minecraft:oak_log",2,new BigDecimal("0.5"),"SENDING");
        var plugin=(Plugin)Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{Plugin.class,QuietApi.class},(p,m,a) -> switch(m.getName()) {
            case "isEnabled" -> enabled.get();
            case "creditVaultQuiet" -> {calls.incrementAndGet();assertEquals(sale.id(),a[0]);assertEquals(sale.payee(),a[1]);assertEquals(sale.total(),a[3]);yield pending.get();}
            default -> null;
        });
        var economy=proxy(Economy.class,(p,m,a) -> {
            if(m.getName().equals("depositPlayer")) fail("Quiet credit must never fall back to Vault");
            return m.getName().equals("fractionalDigits")?2:null;
        });
        var registration=new AtomicReference<>(new RegisteredServiceProvider<>(Economy.class,economy,ServicePriority.Normal,plugin));
        var manager=proxy(PluginManager.class,(p,m,a) -> m.getName().equals("getPlugin")?plugin:null);
        var services=proxy(ServicesManager.class,(p,m,a) -> m.getName().equals("getRegistration")?registration.get():null);
        var player=proxy(OfflinePlayer.class,(p,m,a) -> m.getName().equals("getName")?"Tu_Zi":null);
        var server=proxy(Server.class,(p,m,a) -> switch(m.getName()) {case "getPluginManager" -> manager;case "getServicesManager" -> services;case "getOfflinePlayer" -> player;default -> null;});
        var gateway=new EcolinkSalePayment(server,plugin);
        var result=gateway.depositAsync(sale).toCompletableFuture();assertFalse(result.isDone());assertEquals(1,calls.get());
        pending.get().complete(sale.total());assertEquals(SalePayment.Result.SUCCESS,result.get());
        pending.set(CompletableFuture.completedFuture(new BigDecimal("0.5")));assertEquals(SalePayment.Result.UNKNOWN,gateway.depositAsync(sale).toCompletableFuture().get());
        pending.set(CompletableFuture.failedFuture(new IllegalStateException("uncertain after commit")));
        assertThrows(ExecutionException.class,() -> gateway.depositAsync(sale).toCompletableFuture().get());assertEquals(3,calls.get());
        registration.set(null);assertFalse(gateway.supports(sale.total()));assertEquals(SalePayment.Result.REJECTED,gateway.depositAsync(sale).toCompletableFuture().get());assertEquals(3,calls.get());
    }
}
