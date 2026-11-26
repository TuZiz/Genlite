package cn.genlite.display;

import com.google.gson.JsonParser;
import com.hiusers.xerr.api.XerrAPI;
import com.hiusers.xerr.api.builder.ComponentBuilder;
import com.hiusers.xerr.api.container.BossbarHudRenderer;
import com.hiusers.xerr.api.font.PositionedText;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;
import java.util.*;

/** Xerr 2.3.0 API verified from the installed JAR. Player ownership thread only. */
public final class XerrMachineRenderer {
    private static final String SLOT="genlite:machine";
    // Same internal RGB transport as the existing Quest HUD, after MiniMessage rendering.
    private final LegacyComponentSerializer transport=LegacyComponentSerializer.builder().hexColors().useUnusualXRepeatedCharacterHexFormat().build();
    private final java.lang.reflect.Method buildRaw;
    public XerrMachineRenderer() {
        try {
            // The other overload refers to Xerr's runtime-relocated chat dependency,
            // absent from its compile JAR. Resolve only the verified String overload.
            buildRaw=ComponentBuilder.class.getMethod("buildRaw",String.class);
        } catch(ReflectiveOperationException error) {throw new IllegalStateException("Xerr ComponentBuilder String API unavailable",error);}
    }
    public boolean ready(String layout) {return XerrAPI.get().layouts().exists(layout);}
    public boolean present(Player player) {return BossbarHudRenderer.INSTANCE.getBossbarContext(player).getComponents().containsKey(SLOT);}
    public void render(Player player,String layout,List<Component> lines) {
        Map<String,String> values=new HashMap<>();
        for(int i=0;i<5;i++) values.put("line"+i,i<lines.size()?transport.serialize(lines.get(i)):"");
        String source=XerrAPI.get().layouts().renderString(player,layout,values,true,"bossbar:"+SLOT);
        if(source==null) throw new IllegalStateException("Xerr layout="+layout+" returned null; player="+player.getUniqueId());
        String raw;
        try {raw=(String)buildRaw.invoke(ComponentBuilder.INSTANCE,source);}
        catch(ReflectiveOperationException error) {throw new IllegalStateException("Xerr component conversion failed; layout="+layout,error);}
        String positioned=PositionedText.INSTANCE.render(JsonParser.parseString(raw),Map.of(),255,0);
        BossbarHudRenderer.INSTANCE.appendLayoutRaw(player,SLOT,positioned);
    }
    public void remove(Player player) {BossbarHudRenderer.INSTANCE.removeLayout(player,SLOT);}
}
