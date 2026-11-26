package cn.genlite.gui;

import cn.genlite.platform.CraftItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import java.util.*;

/** Player owner only. No storage writes; all navigation and item text belong to the menu resource. */
final class WarehouseOverviewRenderer {
    private final YamlConfiguration config;
    private final CraftItems items;
    private final Messages messages;
    private final WarehouseTitle layout;
    private final LegacyComponentSerializer legacy=LegacyComponentSerializer.builder().hexColors().useUnusualXRepeatedCharacterHexFormat().build();
    WarehouseOverviewRenderer(YamlConfiguration config,CraftItems items,Messages messages) {
        this.config=config;this.items=items;this.messages=messages;layout=new WarehouseTitle(config);
    }
    Component title(WarehousePage page,int capacity) {
        return messages.render(config.getString("title"),Map.of("surface",Component.text(layout.surface(page,capacity))));
    }
    @SuppressWarnings("deprecation") // Paper 26.2 only exposes String setTitle; default-font glyphs survive its legacy boundary.
    void draw(WarehouseOverviewSession s,WarehousePage page,int capacity) {
        if(page.equals(s.shown)) return;
        String shape=String.join("",config.getStringList("shape"));
        Component title=title(page,capacity);
        if(s.inventory==null) s.inventory=Bukkit.createInventory(s,shape.length(),title);
        else if(!title.equals(s.title)) s.viewer.getOpenInventory().setTitle(legacy.serialize(title));
        s.inventory.clear();s.actions.clear();s.stock.clear();
        Map<String,Component> vars=new HashMap<>(Map.of("page",Component.text(page.index()+1),"pages",Component.text(page.pages()),
                "types",Component.text(page.types()),"slots",Component.text(capacity)));
        for(int slot=0;slot<shape.length();slot++) {
            char symbol=shape.charAt(slot);if(symbol==' ') continue;
            String path="elements."+symbol+".",action=config.getString(path+"action","none");
            boolean disabled=action.equals("previous")&&page.index()==0 || action.equals("next")&&page.index()+1==page.pages();
            s.actions.put(slot,disabled?"none":action);
            ItemStack stack;
            var values=new HashMap<>(vars);
            boolean empty=false;
            if(action.equals("stock")) {
                int index=WarehouseOverviewLayout.entryAt(slot);
                empty=index>=page.entries().size();
                if(empty) stack=items.build(s.viewer,config.getString("elements.C.item"),1,0);
                else {
                    var entry=page.entries().get(index);s.stock.put(slot,entry.item());
                    var unit=items.build(s.viewer,entry.item(),1,0);
                    stack=symbol=='O'?unit:items.build(s.viewer,config.getString("elements.C.item"),1,0);
                    if(symbol!='O') {
                        var meta=unit.getItemMeta();
                        Component name=meta.hasItemName()?meta.itemName():meta.hasDisplayName()?meta.displayName():Component.translatable(unit.getType().translationKey());
                        stack.editMeta(m -> m.itemName(Messages.nonItalic(name)));
                    }
                    values.put("count",Component.text(entry.count().toString()));
                }
            } else stack=items.build(s.viewer,config.getString(path+"item"),1,0);
            String base=empty?"elements.O.empty.":disabled?path+"disabled.":path;
            boolean emptyCard=empty;
            stack.editMeta(meta -> {
                if(emptyCard || !action.equals("stock")) meta.itemName(messages.render(config.getString(base+"name"),values));
                else {
                    if(meta.hasItemName()) meta.itemName(Messages.nonItalic(meta.itemName()));
                    if(meta.hasDisplayName()) meta.displayName(Messages.nonItalic(meta.displayName()));
                }
                meta.lore(config.getStringList(base+"lore").stream().map(line -> messages.render(line,values)).toList());
            });
            s.inventory.setItem(slot,stack);
        }
        s.shown=page;s.page=page.index();s.title=title;
    }
}
