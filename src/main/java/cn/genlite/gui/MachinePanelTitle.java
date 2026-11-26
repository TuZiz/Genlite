package cn.genlite.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import java.util.Map;

/** Pure pixel layout. Each placement returns the cursor to the panel origin. */
public final class MachinePanelTitle {
    private final YamlConfiguration config;
    private final Messages messages;
    public MachinePanelTitle(YamlConfiguration config,Messages messages) {this.config=config;this.messages=messages;}
    public Component title(Map<String,Component> variables) {
        return title(variables,0,false);
    }

    public Component title(Map<String,Component> variables,int progress,boolean hologramHidden) {
        if(!config.contains("pixel.background")) return messages.render(config.getString("title"),variables);
        boolean alert="true".equals(PlainTextComponentSerializer.plainText().serialize(variables.getOrDefault("panel_alert",Component.empty())));
        String background=config.getString(alert?"pixel.alert-background":"pixel.background");
        Component out=Component.text(WarehouseTitle.shift(-8)+background+WarehouseTitle.shift(-177)).color(TextColor.color(0xFFFFFF));
        String alphabet=config.getString("pixel.characters");
        int[] codepoints=alphabet.codePoints().toArray();
        var widths=config.getIntegerList("pixel.widths");
        var lines=config.getConfigurationSection("pixel.lines");
        for(String id:lines.getKeys(false)) {
            String path="pixel.lines."+id+".";
            String value=PlainTextComponentSerializer.plainText().serialize(messages.render(config.getString(path+"text"),variables));
            int row=config.getInt(path+"row"),x=config.getInt(path+"x"),limit=config.getInt(path+"width");
            int advance=0;StringBuilder glyphs=new StringBuilder();
            for(int c:value.codePoints().toArray()) {
                if(c==' ') {if(advance+3>limit) break;glyphs.append(WarehouseTitle.shift(3));advance+=3;continue;}
                int index=indexOf(codepoints,c);
                if(index<0) index=indexOf(codepoints,'?');
                int width=widths.get(index)+1;
                if(advance+width>limit) break;
                glyphs.appendCodePoint(config.getInt("pixel.base")+row*config.getInt("pixel.stride",4096)+index);advance+=width;
            }
            if("center".equals(config.getString(path+"align"))) x+=(limit-Math.max(0,advance-1))/2;
            out=out.append(Component.text(WarehouseTitle.shift(x)+glyphs+WarehouseTitle.shift(-x-advance))
                    .color(TextColor.fromHexString(config.getString(path+(alert && config.contains(path+"alert-color")?"alert-color":"color")))));
        }
        if(config.contains("pixel.eye")) {
            out=out.append(overlay("pixel.eye",config.getString("pixel.eye."+(hologramHidden?"hidden":"shown"))));
        }
        if(config.contains("pixel.progress")) {
            var frames=config.getStringList("pixel.progress.frames");
            out=out.append(overlay("pixel.progress",frames.get(alert?0:Math.clamp(progress,0,frames.size()-1))));
        }
        return Messages.nonItalic(out.append(Component.text(WarehouseTitle.shift(8))));
    }
    private Component overlay(String path,String glyph) {
        int x=config.getInt(path+".x"), width=config.getInt(path+".advance");
        return Component.text(WarehouseTitle.shift(x)+glyph+WarehouseTitle.shift(-x-width),TextColor.color(0xFFFFFF));
    }

    private static int indexOf(int[] values,int value) {
        for(int i=0;i<values.length;i++) if(values[i]==value) return i;
        return -1;
    }
}
