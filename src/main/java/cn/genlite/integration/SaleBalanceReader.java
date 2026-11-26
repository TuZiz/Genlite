package cn.genlite.integration;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;

/** Global owner initiates. Ecolink reads asynchronously; callbacks only inspect immutable strings. */
public final class SaleBalanceReader {
    public record Summary(String amount,String balance) {}
    private final Server server;
    private final Plugin providerPlugin;
    private final Economy economy;
    public SaleBalanceReader(Server server) {
        this.server=server;
        var vault=server.getPluginManager().getPlugin("Vault");
        var registration=server.getServicesManager().getRegistration(Economy.class);
        if(vault==null || !vault.isEnabled() || registration==null || !registration.getPlugin().isEnabled())
            throw new IllegalStateException("Vault balance provider unavailable");
        providerPlugin=registration.getPlugin();economy=registration.getProvider();
    }
    /** Global owner only, including after an asynchronous balance read. */
    public boolean current() {
        var registration=server.getServicesManager().getRegistration(Economy.class);
        return providerPlugin.isEnabled() && registration!=null && registration.getPlugin()==providerPlugin && registration.getProvider()==economy;
    }
    public CompletionStage<Summary> read(UUID player,BigDecimal income) throws Exception {
        if(!current()) throw new IllegalStateException("Vault balance provider changed");
        if("Ecolink".equals(providerPlugin.getName())) {
            var method=providerPlugin.getClass().getMethod("vaultBalanceSummary",UUID.class,BigDecimal.class);
            Object response=method.invoke(providerPlugin,player,income);
            if(!(response instanceof CompletionStage<?> stage)) throw new IllegalStateException("Invalid Ecolink balance response");
            return stage.thenApply(value -> {
                if(!(value instanceof Map<?,?> data) || !(data.get("amount") instanceof String amount) || !(data.get("balance") instanceof String balance)
                        || amount.isBlank() || balance.isBlank()) throw new IllegalStateException("Invalid Ecolink balance snapshot");
                return new Summary(amount,balance);
            }).toCompletableFuture().orTimeout(5,TimeUnit.SECONDS);
        }
        // Other economies expose only their standard synchronous Vault interface, on global owner.
        double balance=economy.getBalance(server.getOfflinePlayer(player));
        if(!Double.isFinite(balance)) throw new IllegalStateException("Invalid Vault account balance: "+player);
        return CompletableFuture.completedFuture(new Summary(economy.format(income.doubleValue()),economy.format(balance)));
    }
}
