package cn.genlite.gui;

import cn.genlite.domain.*;
import cn.genlite.display.MachineText;
import cn.genlite.platform.CraftItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;

/** Player owner only. Draws disposable UI items, never a stored machine or player stack. */
final class MachinePanelRenderer {
    private final MachineEngine engine;
    private final CraftItems items;
    private final Messages messages;
    private final MachineText text;
    private final Map<String,YamlConfiguration> menus;
    MachinePanelRenderer(Map<String,YamlConfiguration> menus,MachineEngine engine,CraftItems items,Messages messages,MachineText text) {
        this.menus=menus;this.engine=engine;this.items=items;this.messages=messages;this.text=text;
    }
    @SuppressWarnings("deprecation") // Paper 26.2 exposes legacy String title refresh; bitmap glyphs use the default font.
    void draw(Player player,MenuSession session,Machine machine) {
        var config=menus.get(session.menu);
        var state=engine.snapshot();
        var active=engine.active();
        var values=MachinePanelValues.withStatus(config,machine,engine.rules(),state,
                text.variables(machine,state,active),messages,text.status(machine,state,active));
        if(!machine.collectorType()) {
            AutoSaleText.add(values,machine,engine.rules(),state,engine.salePrices(),messages,text::saleSettling);
            values.put("sale_quote",engine.salePrices().price(machine,engine.rules())==null?messages.key("sale.no-price"):messages.render(config.getString("sale.unit-price"),values));
            String owner=Bukkit.getOfflinePlayer(machine.owner()).getName();
            values.put("sale_payee",owner==null?messages.key("sale.owner-unknown"):Component.text(owner));
        }
        int progress=(int)Math.floor(engine.progress(machine.id())*10);
        var title=new MachinePanelTitle(config,messages).title(values,progress,machine.hologramHidden());
        var owned=new HashMap<String,Integer>();
        var costs=machine.level()<5?engine.rules().upgrade(machine):Map.<String,Integer>of();
        for(ItemStack held:player.getInventory().getStorageContents()) if(held!=null && !held.isEmpty()) {
            String id=items.id(held);if(costs.containsKey(id)) owned.merge(id,held.getAmount(),Integer::sum);
        }
        String shape=String.join("",config.getStringList("shape"));
        if(session.getInventory()==null) session.inventory(Bukkit.createInventory(session,shape.length(),title));
        else {
            if(!title.equals(session.title)) player.getOpenInventory().setTitle(LegacyComponentSerializer.builder().hexColors().useUnusualXRepeatedCharacterHexFormat().build().serialize(title));
            if(machine.equals(session.shown) && owned.equals(session.upgradeOwned) && values.equals(session.panelValues)) {
                session.title=title;
                return;
            }
        }
        var upgradeLore=MachineUpgradeLore.build(config,messages,machine,engine.rules(),values,owned);
        session.getInventory().clear();session.actions.clear();
        for(int slot=0;slot<shape.length();slot++) {
            char symbol=shape.charAt(slot);if(symbol==' ') continue;
            String path="elements."+symbol+".";
            String action=config.getString(path+"action","none");session.actions.put(slot,action);
            ItemStack item=config.contains(path+"item")?items.build(player,config.getString(path+"item"),1,0):new ItemStack(Material.valueOf(config.getString(path+"material")));
            var meta=item.getItemMeta();meta.displayName(null);
            if(config.contains(path+"model")) meta.setItemModel(NamespacedKey.fromString(config.getString(path+"model")));
            meta.itemName(messages.render(config.getString(path+"name",""),values));
            var lore=new ArrayList<Component>();
            if(action.equals("upgrade")) lore.addAll(upgradeLore);
            else if(action.equals("mode")) lore.addAll(MachineOutputLore.build(config,path,machine,engine.rules(),values,messages));
            else config.getStringList(path+"lore").forEach(line -> lore.add(messages.render(line,values)));
            meta.lore(lore);item.setItemMeta(meta);session.getInventory().setItem(slot,item);
        }
        session.title=title;session.shown=machine;session.upgradeOwned=Map.copyOf(owned);session.panelValues=Map.copyOf(values);
    }
}
