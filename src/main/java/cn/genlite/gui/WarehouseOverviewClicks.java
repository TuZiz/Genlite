package cn.genlite.gui;

import cn.genlite.domain.ContainerStock;
import cn.genlite.platform.CraftItems;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import java.util.function.BooleanSupplier;

/** Player owner only; projection icons never become inventory contents. Transfers use existing escrow. */
final class WarehouseOverviewClicks {
    private final CraftItems items;
    private final Messages messages;
    private final InventoryTransfers transfers;
    WarehouseOverviewClicks(CraftItems items,Messages messages,InventoryTransfers transfers) {
        this.items=items;this.messages=messages;this.transfers=transfers;
    }
    void click(InventoryClickEvent e,Player p,WarehouseOverviewSession s,BooleanSupplier current,Runnable refresh) {
        int slot=e.getRawSlot();if(slot<0) return;
        if(slot>=s.inventory.getSize()) {
            if(e.getClick()==ClickType.LEFT || e.getClick()==ClickType.RIGHT) {e.setCancelled(false);return;}
            if(e.getClick()!=ClickType.SHIFT_LEFT && e.getClick()!=ClickType.SHIFT_RIGHT) return;
            var stack=e.getCurrentItem();if(stack==null || stack.isEmpty()) return;
            String id=items.id(stack);if(!supported(id)) {messages.send(p,"unsupported-item");return;}
            transfers.warehouseFromSlot(p,s.home,id,e.getSlot(),current,refresh);return;
        }
        if(WarehouseOverviewLayout.entryAt(slot)<0) return;
        var cursor=p.getItemOnCursor();
        if(!cursor.isEmpty() && (e.getClick()==ClickType.LEFT || e.getClick()==ClickType.RIGHT)) {
            String id=items.id(cursor);if(!supported(id)) {messages.send(p,"unsupported-item");return;}
            transfers.warehouseFromCursor(p,s.home,id,e.getClick()==ClickType.RIGHT?1:cursor.getAmount(),current,refresh);return;
        }
        String id=s.stock.get(slot);if(id==null) return;
        int amount=withdrawal(e.getClick(),items.build(p,id,1,0).getMaxStackSize());
        if(amount>0) transfers.take(p,new ContainerStock.Source(ContainerStock.Kind.WAREHOUSE,s.home,id),amount,current,refresh);
    }
    void drag(InventoryDragEvent e,Player p,WarehouseOverviewSession s,BooleanSupplier current,Runnable refresh) {
        if(e.getRawSlots().stream().allMatch(slot -> slot>=s.inventory.getSize())) {e.setCancelled(false);return;}
        // Mixed drags are cancelled as one operation, never partly applied to the real backpack.
        if(e.getRawSlots().stream().anyMatch(slot -> WarehouseOverviewLayout.entryAt(slot)<0)) return;
        String id=items.id(e.getOldCursor());if(!supported(id)) {messages.send(p,"unsupported-item");return;}
        int count=e.getOldCursor().getAmount()-(e.getCursor()==null?0:e.getCursor().getAmount());
        if(count>0) transfers.warehouseFromCursor(p,s.home,id,count,current,refresh);
    }
    static int withdrawal(ClickType click,int stackSize) {
        return switch(click) {case LEFT -> 1;case RIGHT -> 10;case SHIFT_LEFT -> stackSize;case SHIFT_RIGHT -> Integer.MAX_VALUE;default -> 0;};
    }
    private static boolean supported(String id) {return id!=null&&id.matches("(minecraft|genlite):[a-z0-9_]+");}
}
