package cn.genlite.integration;

import cn.genlite.domain.Sale;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Server;
import java.math.BigDecimal;

/** Global owner only. Vault is optional; this class is instantiated only while Vault is enabled. */
public final class VaultSalePayment implements SalePayment {
    private final Server server;
    public VaultSalePayment(Server server) {this.server=server;}
    private Economy provider() {
        var vault=server.getPluginManager().getPlugin("Vault");
        if(vault==null || !vault.isEnabled()) return null;
        var service=server.getServicesManager().getRegistration(Economy.class);
        return service!=null && service.getPlugin().isEnabled()?service.getProvider():null;
    }
    @Override public boolean supports(BigDecimal amount) {
        var economy=provider();if(economy==null || amount.signum()<=0 || amount.compareTo(new BigDecimal("1000000000"))>0) return false;
        int digits=economy.fractionalDigits();
        return (digits<0 || amount.stripTrailingZeros().scale()<=digits)
                && BigDecimal.valueOf(amount.doubleValue()).compareTo(amount)==0;
    }
    @Override public Result deposit(Sale sale) {
        var economy=provider();if(economy==null || !supports(sale.total())) return Result.REJECTED;
        long started=System.nanoTime();
        var response=economy.depositPlayer(server.getOfflinePlayer(sale.payee()),sale.total().doubleValue());
        if(response==null || System.nanoTime()-started>java.util.concurrent.TimeUnit.SECONDS.toNanos(5)) return Result.UNKNOWN;
        if(!response.transactionSuccess()) return response.amount==0?Result.REJECTED:Result.UNKNOWN;
        return Double.isFinite(response.amount) && BigDecimal.valueOf(response.amount).compareTo(sale.total())==0?Result.SUCCESS:Result.UNKNOWN;
    }
}
