package cn.genlite.integration;

import cn.genlite.domain.Sale;
import cn.genlite.gui.Messages;
import cn.genlite.platform.GameTasks;
import net.kyori.adventure.text.Component;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.entity.Player;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import java.util.Map;
import java.util.UUID;

/** Global heartbeat drains every ten minutes; player PDC and messages require player ownership. */
public final class SaleIncomeNotices implements Listener,AutoCloseable {
    private final JavaPlugin plugin;
    private final GameTasks tasks;
    private final Messages messages;
    private final SaleEarnings earnings=new SaleEarnings();
    private final NamespacedKey preference;
    public SaleIncomeNotices(JavaPlugin plugin,GameTasks tasks,Messages messages) {
        this.plugin=plugin;this.tasks=tasks;this.messages=messages;
        preference=new NamespacedKey(plugin,"sale_income_notices");
        plugin.getServer().getOnlinePlayers().forEach(p -> tasks.player(p,() -> register(p),() -> {}));
        plugin.getServer().getPluginManager().registerEvents(this,plugin);
    }
    private void register(Player player) {
        earnings.join(player.getUniqueId(),player.getPersistentDataContainer().getOrDefault(preference,PersistentDataType.BYTE,(byte)1)!=0);
    }
    @EventHandler(priority=EventPriority.MONITOR) public void join(PlayerJoinEvent event) {register(event.getPlayer());}
    @EventHandler(priority=EventPriority.MONITOR) public void quit(PlayerQuitEvent event) {earnings.quit(event.getPlayer().getUniqueId());}
    public Runnable confirmation(Sale sale) {return earnings.confirmation(sale.payee(),sale.total());}
    public boolean ready(UUID player) {return earnings.ready(player);}
    public boolean enabled(UUID player) {return earnings.enabled(player);}
    /** Player owner only. Bukkit persists this preference with the player's normal data save. */
    public void toggle(Player player) {
        if(!ready(player.getUniqueId())) register(player);
        boolean enabled=!earnings.enabled(player.getUniqueId());
        player.getPersistentDataContainer().set(preference,PersistentDataType.BYTE,(byte)(enabled?1:0));
        earnings.enabled(player.getUniqueId(),enabled);
        messages.send(player,enabled?"sale.notices.enabled":"sale.notices.disabled");
    }
    public void refresh() {
        for(var notice:earnings.drainDue(System.nanoTime())) {
            try {
                var reader=new SaleBalanceReader(plugin.getServer());
                reader.read(notice.player(),notice.amount()).whenComplete((summary,error) -> {
                    if(!tasks.alive() || !earnings.current(notice)) return;
                    if(error!=null) {failed(notice,error);return;}
                    tasks.global(() -> {
                        if(!earnings.current(notice)) return;
                        if(!reader.current()) {failed(notice,new IllegalStateException("Economy changed before summary delivery"));return;}
                        var player=plugin.getServer().getPlayer(notice.player());if(player==null) return;
                        tasks.player(player,() -> {
                            if(earnings.current(notice)) player.sendMessage(messages.format("sale.income-summary",Map.of(
                                    "coins",Component.text(notice.amount().stripTrailingZeros().toPlainString()),
                                    "amount",Component.text(summary.amount()),"balance",Component.text(summary.balance()))));
                        },() -> {});
                    });
                });
            } catch(Exception error) {failed(notice,error);}
        }
    }
    private void failed(SaleEarnings.Notice notice,Throwable error) {
        earnings.restore(notice);
        plugin.getLogger().log(java.util.logging.Level.WARNING,"Auto-sale balance summary deferred; player="+notice.player()+", income="+notice.amount(),error);
    }
    @Override public void close() {HandlerList.unregisterAll(this);earnings.clear();}
}
