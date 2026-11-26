package cn.genlite.integration;

import cn.genlite.domain.*;
import cn.genlite.platform.GameTasks;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;
import java.util.logging.Level;

/** Global heartbeat owns integrations; publishes no platform objects to the state executor. */
public final class AutoSalePump implements AutoCloseable {
    private final JavaPlugin plugin;
    private final MachineEngine engine;
    private final SaleSettlement settlement;
    private final SaleIncomeNotices notices;
    private String diagnostic="";
    public AutoSalePump(JavaPlugin plugin,MachineEngine engine,GameTasks tasks,cn.genlite.gui.Messages messages) {
        this.plugin=plugin;this.engine=engine;
        notices=new SaleIncomeNotices(plugin,tasks,messages);
        settlement=new SaleSettlement(engine,tasks::global,tasks::alive,plugin.getLogger(),notices::confirmation);
    }
    public SaleSettlement settlement() {return settlement;}
    public SaleIncomeNotices notices() {return notices;}
    public void refresh() {
        notices.refresh();
        try {
            var vault=plugin.getServer().getPluginManager().getPlugin("Vault");
            if(vault==null || !vault.isEnabled()) {engine.salePrices(SalePrices.unavailable());report("Vault unavailable; auto-sale selection and new production disabled",null);return;}
            SalePayment payment=new VaultSalePayment(plugin.getServer());
            var registration=plugin.getServer().getServicesManager().getRegistration(net.milkbowl.vault.economy.Economy.class);
            if(registration!=null && "Ecolink".equals(registration.getPlugin().getName()))
                payment=new EcolinkSalePayment(plugin.getServer(),registration.getPlugin());
            // Settlement uses frozen order prices and must survive a broken/reloading catalogue.
            settlement.refresh(payment);
            var prices=StarMarketSalePrices.read(plugin.getServer().getPluginManager().getPlugin("StarMarket"));
            var supported=new HashMap<String,java.math.BigDecimal>();
            for(var entry:prices.prices().entrySet()) if(payment.supports(entry.getValue())) supported.put(entry.getKey(),entry.getValue());
            engine.salePrices(new SalePrices(supported));
            // Existing orders keep their captured prices even during a market reload or disable.
            report(supported.isEmpty()?"StarMarket recycle prices/economy unavailable; new auto-sale production paused":"StarMarket recycle catalogue ready; auto-sale pays machine placer via Vault",null);
        } catch(Exception error) {engine.salePrices(SalePrices.unavailable());report("Auto-sale integration unavailable: "+error.getClass().getSimpleName()+": "+error.getMessage(),error);}
    }
    private void report(String next,Throwable error) {
        if(next.equals(diagnostic)) return;diagnostic=next;
        if(error==null) plugin.getLogger().info(next);else plugin.getLogger().log(Level.WARNING,next,error);
    }
    @Override public void close() {settlement.close();notices.close();engine.salePrices(SalePrices.unavailable());}
}
