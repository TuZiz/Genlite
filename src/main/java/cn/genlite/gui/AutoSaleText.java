package cn.genlite.gui;

import cn.genlite.domain.*;
import net.kyori.adventure.text.Component;
import java.math.BigDecimal;
import java.util.*;

/** Read-only menu values; UUID/name resolution stays on the player owner in the renderer. */
final class AutoSaleText {
    static void add(Map<String,Component> values,Machine m,Rules rules,WorldState state,SalePrices prices,Messages messages) {
        add(values,m,rules,state,prices,messages,id -> false);
    }
    static void add(Map<String,Component> values,Machine m,Rules rules,WorldState state,SalePrices prices,Messages messages,java.util.function.Predicate<UUID> settling) {
        BigDecimal price=prices.price(m,rules);
        var pending=state.sales().pending().values().stream().filter(s -> s.machine().equals(m.id())).findFirst().orElse(null);
        String availability=pending!=null?(settling.test(pending.id())?"ready":pending.phase().equals("SENDING")?"checking":"settling"):
                !rules.autoSell().enabled()?"disabled":!rules.autoSell().unlocked(m)?"locked":price==null?"unavailable":"ready";
        values.put("sale_state",messages.key("sale.state."+availability));
        values.put("sale_price",price==null?messages.key("sale.no-price"):Component.text(money(price)));
        values.put("sale_income",Component.text(money(state.sales().income().getOrDefault(m.id(),BigDecimal.ZERO))));
        values.put("sale_pending",Component.text(money(pending==null?BigDecimal.ZERO:pending.total())));
        values.put("sale_unlock_level",Component.text(rules.autoSell().unlockLevel()));
    }
    static String money(BigDecimal value) {return value.stripTrailingZeros().toPlainString();}
}
