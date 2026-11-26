package cn.genlite.gui;

import cn.genlite.display.FuelPressText;
import cn.genlite.domain.ContainerStock;
import cn.genlite.domain.FuelPressReadout;
import cn.genlite.domain.FuelPress;
import cn.genlite.domain.FuelPressRouting;
import cn.genlite.domain.Machine;
import cn.genlite.domain.MachineActions;
import cn.genlite.domain.MachineEngine;
import cn.genlite.domain.OutputMode;
import cn.genlite.platform.CraftItems;
import java.util.function.BooleanSupplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** Projects the machine snapshot onto a chest. Only the transaction layer moves items. */
final class FuelPressMenu {
    private static final LegacyComponentSerializer LEGACY =
        LegacyComponentSerializer.builder().hexColors().useUnusualXRepeatedCharacterHexFormat().build();
    private final YamlConfiguration config;
    private final MachineEngine engine;
    private final MachineActions actions;
    private final CraftItems items;
    private final Messages text;
    private final InventoryTransfers transfers;
    private final int inputSlot, outputSlot, detailSlot, hologramSlot;
    private final String shape;

    FuelPressMenu(YamlConfiguration config,MachineEngine engine,MachineActions actions,CraftItems items,Messages text,InventoryTransfers transfers) {
        this.config=config;this.engine=engine;this.actions=actions;this.items=items;this.text=text;this.transfers=transfers;
        shape=String.join("",config.getStringList("shape"));
        inputSlot = shape.indexOf('I');
        outputSlot = shape.indexOf('O');
        detailSlot = shape.indexOf('D');
        hologramSlot = shape.indexOf('H');
    }

    private Component title(FuelPressReadout readout, Machine machine) {
        int base=config.getInt("pixel.base");
        int footer=38+(machine.mode()==OutputMode.COLLECTOR?2:0)+(machine.hologramHidden()?1:0);
        return text.text("<#FFFFFF>"+WarehouseTitle.shift(-8)+Character.toString(base+readout.panelFrame())
            + WarehouseTitle.shift(-177)+Character.toString(base+footer)+WarehouseTitle.shift(-169));
    }

    void draw(Player player,MenuSession session,Machine machine) {
        var active=engine.active();
        boolean canDeliver=FuelPressRouting.destination(machine,engine.rules(),engine.snapshot().machines(),active)!=null;
        var readout=FuelPressReadout.of(machine,active.contains(machine.id()),engine.progress(machine.id()),canDeliver);
        Component title=title(readout,machine);
        boolean redrawDetails=!title.equals(session.title);
        if (session.getInventory()==null) session.inventory(Bukkit.createInventory(session,shape.length(),title));
        else if (redrawDetails) player.getOpenInventory().setTitle(LEGACY.serialize(title));
        session.title=title;
        Machine previous=session.shown;
        if (previous==null) {
            var local=button("L","name",java.util.Map.of());
            var core=button("C","name",java.util.Map.of());
            for (int slot=shape.indexOf('L');slot<hologramSlot;slot++)
                session.getInventory().setItem(slot,shape.charAt(slot)=='L'?local:core);
        }
        if (previous==null || previous.input()!=machine.input() || previous.buffer()!=machine.buffer()) {
            session.getInventory().setItem(inputSlot,item(player,FuelPress.STRAW,machine.input(),"I"));
            session.getInventory().setItem(outputSlot,item(player,FuelPress.FUEL,machine.buffer(),"O"));
            redrawDetails=true;
        }
        if (redrawDetails) {
            var values=FuelPressText.values(text,text.text(config.getString("title")),readout);
            session.getInventory().setItem(detailSlot,button("D","name",values));
            session.getInventory().setItem(hologramSlot,button("H",machine.hologramHidden()?"disabled-name":"enabled-name",values));
        }
        session.shown=machine;
    }

    private ItemStack button(String symbol,String name,java.util.Map<String,Component> values) {
        var stack=new ItemStack(Material.PAPER);
        String path="elements."+symbol+".";
        stack.editMeta(meta -> {
            meta.setItemModel(new NamespacedKey("genlite","machine_panel_blank"));
            meta.itemName(text.render(config.getString(path+name),values));
            meta.lore(config.getStringList(path+"lore").stream().map(line -> text.render(line,values)).toList());
        });
        return stack;
    }

    private ItemStack item(Player player,String id,int count,String cell) {
        if (count==0) return null;
        var stack=items.build(player,id,count,0);
        String path="elements."+cell+".";
        stack.editMeta(meta -> {
            meta.displayName(text.text(config.getString(path+"name")));
            meta.lore(config.getStringList(path+"lore").stream().map(text::text).toList());
        });
        return stack;
    }

    void click(InventoryClickEvent event,Player player,MenuSession session,BooleanSupplier current,Runnable toggleHologram) {
        if (!current.getAsBoolean() || event.getClickedInventory()==null) return;
        ClickType click=event.getClick();
        boolean plain=click==ClickType.LEFT || click==ClickType.RIGHT;
        boolean shift=click==ClickType.SHIFT_LEFT || click==ClickType.SHIFT_RIGHT;
        if (!plain && !shift) return;
        var cursor=event.getCursor();
        Runnable refresh=() -> {
            if (current.getAsBoolean()) draw(player,session,engine.snapshot().machines().get(session.machine));
        };
        int slot=event.getRawSlot();
        if (slot>=shape.length()) {
            if (plain) event.setCancelled(false);
            else if (items.id(event.getCurrentItem()).equals(FuelPress.STRAW)) {
                transfers.pressDeposit(player,session.machine,FuelPress.CAPACITY,event.getSlot(),current,refresh);
            }
            return;
        }
        if (plain && slot==hologramSlot) {
            toggleHologram.run();
            return;
        }
        if (plain && (shape.charAt(slot)=='L' || shape.charAt(slot)=='C')) {
            var mode=shape.charAt(slot)=='C'?OutputMode.COLLECTOR:OutputMode.DROP;
            var user=player.getUniqueId();
            transfers.mutate(player,draft -> {
                actions.pressMode(draft,session.machine,user,mode);
                return null;
            },refresh);
            return;
        }
        int amount=click==ClickType.RIGHT?1:FuelPress.CAPACITY;
        if (event.getRawSlot()==inputSlot) {
            if (!cursor.isEmpty() && plain) transfers.pressDeposit(player,session.machine,amount,-1,current,refresh);
            else if (cursor.isEmpty()) transfers.take(player,new ContainerStock.Source(ContainerStock.Kind.INPUT,session.machine,FuelPress.STRAW),amount,current,refresh,!shift);
        } else if (event.getRawSlot()==outputSlot) {
            transfers.take(player,new ContainerStock.Source(ContainerStock.Kind.OUTPUT,session.machine,FuelPress.FUEL),amount,current,refresh,!shift);
        }
    }
}
