package cn.genlite.integration;

import cn.genlite.domain.Sale;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.*;

/** Optional verified Ecolink API, using JDK-only values across plugin classloaders. Global owner initiates only. */
public final class EcolinkSalePayment implements SalePayment {
    private final Server server;
    private final Plugin plugin;
    private final VaultSalePayment vault;
    private final Method credit;
    public EcolinkSalePayment(Server server,Plugin plugin) throws ReflectiveOperationException {
        this.server=server;this.plugin=plugin;this.vault=new VaultSalePayment(server);
        credit=plugin.getClass().getMethod("creditVaultQuiet",UUID.class,UUID.class,String.class,BigDecimal.class);
    }
    @Override public boolean supports(BigDecimal amount) {
        var registration=server.getServicesManager().getRegistration(net.milkbowl.vault.economy.Economy.class);
        return registration!=null && registration.getPlugin()==plugin && plugin.isEnabled() && vault.supports(amount);
    }
    @Override public Result deposit(Sale sale) {throw new UnsupportedOperationException("Use async Ecolink credit");}
    @Override public CompletionStage<Result> depositAsync(Sale sale) throws Exception {
        if(!supports(sale.total())) return CompletableFuture.completedFuture(Result.REJECTED);
        String name=server.getOfflinePlayer(sale.payee()).getName();
        Object response=credit.invoke(plugin,sale.id(),sale.payee(),name,sale.total());
        if(!(response instanceof CompletionStage<?> stage)) return CompletableFuture.completedFuture(Result.UNKNOWN);
        // Timeout is ambiguous: never fall back to Vault or repay automatically.
        return stage.thenApply(amount -> amount instanceof BigDecimal actual && actual.compareTo(sale.total())==0?Result.SUCCESS:Result.UNKNOWN)
                .toCompletableFuture().orTimeout(10,TimeUnit.SECONDS);
    }
}
