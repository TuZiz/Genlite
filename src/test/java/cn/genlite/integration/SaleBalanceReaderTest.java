package cn.genlite.integration;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Server;
import org.bukkit.plugin.*;
import org.junit.jupiter.api.Test;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;

class SaleBalanceReaderTest {
    public interface BalanceApi {CompletableFuture<Map<String,String>> vaultBalanceSummary(UUID player,BigDecimal income);}
    @SuppressWarnings("unchecked") private static <T> T proxy(Class<T> type,InvocationHandler handler) {return (T)Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},handler);}
    @Test void ecolinkBalanceIsAsyncUsesItsFormatterAndNeverCallsBlockingVaultBalance() throws Exception {
        UUID player=UUID.randomUUID();var income=new BigDecimal("1.40");
        var future=new AtomicReference<>(new CompletableFuture<Map<String,String>>());var calls=new AtomicInteger();
        var plugin=(Plugin)Proxy.newProxyInstance(getClass().getClassLoader(),new Class<?>[]{Plugin.class,BalanceApi.class},(p,m,a) -> switch(m.getName()) {
            case "getName" -> "Ecolink";case "isEnabled" -> true;
            case "vaultBalanceSummary" -> {assertEquals(player,a[0]);assertEquals(income,a[1]);calls.incrementAndGet();yield future.get();}
            default -> null;
        });
        var economy=proxy(Economy.class,(p,m,a) -> {fail("Ecolink summary must use its asynchronous API, not Vault "+m.getName());return null;});
        var registration=new AtomicReference<>(new RegisteredServiceProvider<>(Economy.class,economy,ServicePriority.Normal,plugin));
        var services=proxy(ServicesManager.class,(p,m,a) -> m.getName().equals("getRegistration")?registration.get():null);
        var manager=proxy(PluginManager.class,(p,m,a) -> m.getName().equals("getPlugin")?plugin:null);
        var server=proxy(Server.class,(p,m,a) -> switch(m.getName()) {case "getServicesManager" -> services;case "getPluginManager" -> manager;default -> null;});
        var reader=new SaleBalanceReader(server);var result=reader.read(player,income).toCompletableFuture();
        assertFalse(result.isDone());future.get().complete(Map.of("amount","$1.40","balance","$55786.39"));
        assertEquals(new SaleBalanceReader.Summary("$1.40","$55786.39"),result.get(1,TimeUnit.SECONDS));assertEquals(1,calls.get());
        future.set(CompletableFuture.failedFuture(new IllegalStateException("runtime changed")));
        assertThrows(ExecutionException.class,() -> reader.read(player,income).toCompletableFuture().get(1,TimeUnit.SECONDS));
        future.set(CompletableFuture.completedFuture(Map.of("amount","$1.40")));
        assertThrows(ExecutionException.class,() -> reader.read(player,income).toCompletableFuture().get(1,TimeUnit.SECONDS));
        registration.set(null);assertFalse(reader.current());assertThrows(IllegalStateException.class,() -> reader.read(player,income));assertEquals(3,calls.get());
    }
}
