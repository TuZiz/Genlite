package cn.genlite.integration;

import cn.genlite.domain.Sale;
import net.milkbowl.vault.economy.*;
import org.bukkit.*;
import org.bukkit.plugin.*;
import org.junit.jupiter.api.Test;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;

class VaultSalePaymentTest {
    @SuppressWarnings("unchecked") private static <T> T proxy(Class<T> type,InvocationHandler handler) {return (T)Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},handler);}
    @Test void vaultPrecisionResponsesAndDependencyLossAreHandledBeforeAndAfterCall() throws Exception {
        var enabled=new AtomicBoolean(true);var digits=new AtomicInteger(2);var calls=new AtomicInteger();
        var response=new AtomicReference<>(new EconomyResponse(1.0,100.0,EconomyResponse.ResponseType.SUCCESS,""));
        var plugin=proxy(Plugin.class,(p,m,a) -> m.getName().equals("isEnabled")?enabled.get():null);
        var economy=proxy(Economy.class,(p,m,a) -> switch(m.getName()) {case "fractionalDigits" -> digits.get();case "depositPlayer" -> {calls.incrementAndGet();assertEquals(1.0,(double)a[1]);yield response.get();}default -> null;});
        var registration=new RegisteredServiceProvider<>(Economy.class,economy,ServicePriority.Normal,plugin);
        var manager=proxy(PluginManager.class,(p,m,a) -> m.getName().equals("getPlugin")?plugin:null);
        var services=proxy(ServicesManager.class,(p,m,a) -> m.getName().equals("getRegistration")?registration:null);
        var player=proxy(OfflinePlayer.class,(p,m,a) -> null);
        var server=proxy(Server.class,(p,m,a) -> switch(m.getName()) {case "getPluginManager" -> manager;case "getServicesManager" -> services;case "getOfflinePlayer" -> player;default -> null;});
        var gateway=new VaultSalePayment(server);
        assertTrue(gateway.supports(new BigDecimal("0.1")));assertFalse(gateway.supports(new BigDecimal("0.001")));assertFalse(gateway.supports(new BigDecimal("1000000001")));assertFalse(gateway.supports(new BigDecimal("0.100000000000000001")));
        var s=new Sale(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID(),"minecraft:oak_log",2,new BigDecimal("0.5"),"SENDING");
        assertEquals(SalePayment.Result.SUCCESS,gateway.deposit(s));
        response.set(new EconomyResponse(0,100,EconomyResponse.ResponseType.FAILURE,"rejected"));assertEquals(SalePayment.Result.REJECTED,gateway.deposit(s));
        response.set(new EconomyResponse(0.5,100,EconomyResponse.ResponseType.SUCCESS,"partial"));assertEquals(SalePayment.Result.UNKNOWN,gateway.deposit(s));
        response.set(new EconomyResponse(1,100,EconomyResponse.ResponseType.FAILURE,"uncertain"));assertEquals(SalePayment.Result.UNKNOWN,gateway.deposit(s));
        enabled.set(false);assertFalse(gateway.supports(s.total()));assertEquals(SalePayment.Result.REJECTED,gateway.deposit(s));assertEquals(4,calls.get());
    }
}
