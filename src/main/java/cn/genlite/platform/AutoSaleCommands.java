package cn.genlite.platform;

import cn.genlite.domain.*;
import cn.genlite.gui.*;
import cn.genlite.integration.SaleSettlement;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import java.util.*;

/** Admin-only recovery; uncertain Vault results must be checked against the economy ledger first. */
public final class AutoSaleCommands {
    private final MachineEngine engine;private final SaleSettlement settlement;private final Messages messages;private final GameTasks tasks;
    public AutoSaleCommands(MachineEngine engine,SaleSettlement settlement,Messages messages,GameTasks tasks) {
        this.engine=engine;this.settlement=settlement;this.messages=messages;this.tasks=tasks;
    }
    public void execute(CommandSender sender,String[] args) {
        if(!sender.hasPermission("genlite.admin")) {sender.sendMessage(messages.key("permission"));return;}
        if(!engine.ready()) {sender.sendMessage(messages.key("unavailable"));return;}
        if(args.length==2 && args[1].equalsIgnoreCase("pending")) {
            var pending=engine.snapshot().sales().pending().values();
            if(pending.isEmpty()) sender.sendMessage(messages.key("sale.pending-empty"));
            else {
                sender.sendMessage(messages.key("sale.pending-heading"));
                pending.stream().limit(20).forEach(s -> sender.sendMessage(messages.format("sale.pending-line",Map.of(
                        "request",Component.text(s.id().toString()),"payee",Component.text(s.payee().toString()),
                        "coins",Component.text(s.total().stripTrailingZeros().toPlainString()),"state",messages.key(s.phase().equals("SENDING")?"sale.state.checking":"sale.state.settling")))));
                if(pending.size()>20) sender.sendMessage(messages.key("sale.pending-more"));
            }
            return;
        }
        if(args.length==4 && args[1].equalsIgnoreCase("resolve") && Set.of("retry","received").contains(args[3])) {
            UUID id;try {id=UUID.fromString(args[2]);} catch(IllegalArgumentException error) {sender.sendMessage(messages.key("sale-recovery-invalid"));return;}
            settlement.resolve(id,args[3].equals("received")).whenComplete((v,error) -> {
                Runnable feedback=() -> sender.sendMessage(messages.key(error==null?"sale.recovered":InventoryTransfers.errorKey(error)));
                if(sender instanceof Player player) tasks.player(player,feedback,() -> {});else tasks.global(feedback);
            });return;
        }
        for(String key:List.of("sale.help-heading","sale.help-pending","sale.help-retry","sale.help-received","sale.help-warning")) sender.sendMessage(messages.key(key));
    }
}
