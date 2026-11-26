import cc.trixey.invero.common.message.Message;
import cc.trixey.invero.core.serialize.hocon.PatchedLoader;
import cc.trixey.invero.taboolib.module.configuration.Type;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import com.google.gson.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Installed Invero YAML pipeline and display parser; no mocked server or player calls. */
public class VerifyInveroMaterialLore {
    static void nonItalic(Component component, boolean inherited) {
        var state=component.decoration(TextDecoration.ITALIC);
        boolean italic=state==TextDecoration.State.NOT_SET?inherited:state==TextDecoration.State.TRUE;
        if(italic) throw new AssertionError("Italic text in actual Invero output");
        for(var child:component.children()) nonItalic(child,italic);
    }
    static void sample(JsonArray out,String field,String text) throws Exception {
        Component rendered=Message.parseAdventure(text);
        nonItalic(rendered,true);
        var entry=new JsonObject();entry.addProperty("path","integrations/invero/普通副本.yml");
        entry.addProperty("field",field);
        entry.addProperty("text_hash",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))));
        entry.add("component",JsonParser.parseString(Message.transformToJson(rendered)));
        var runtime=new JsonObject();runtime.addProperty("source","plugin_test");
        runtime.addProperty("entry","Invero 1.4.17 Message.parseAdventure");entry.add("runtime",runtime);
        entry.add("placeholders",new JsonArray());out.add(entry);
    }
    public static void main(String[] args) throws Exception {
        var config=PatchedLoader.INSTANCE.loadFromFile(Path.of(args[0]).toFile(),Type.YAML);
        config.changeType(Type.JSON);
        var tree=JsonParser.parseString(config.saveToString()).getAsJsonObject();
        var output=new JsonArray();sample(output,"title",tree.get("title").getAsString());
        for(var item:tree.getAsJsonObject("items").entrySet()) {
            var value=item.getValue().getAsJsonObject();
            if(value.has("name"))sample(output,"items."+item.getKey()+".name",value.get("name").getAsString());
            if(value.has("lore")) {
                int i=0;for(var line:value.getAsJsonArray("lore"))
                    sample(output,"items."+item.getKey()+".lore."+(i++),line.getAsString());
            }
        }
        Files.writeString(Path.of(args[1]),output.toString());
        int icons=0;for(var line:tree.getAsJsonObject("items").getAsJsonObject("D").getAsJsonArray("lore")) {
            String raw=line.getAsString();if(!raw.contains("font:genlite:materials"))continue;
            Component component=Message.parseAdventure(raw);
            String rendered=Message.transformToJson(component);
            if(!rendered.contains("genlite:materials") || component.color()==null || component.color().value()!=0xFFFFFF)
                throw new AssertionError("Font or white icon color lost");
            icons++;
        }
        if(icons!=7)throw new AssertionError("Expected seven material icons");
        System.out.println("PASS installed YAML->JSON and Message.parseAdventure: "+icons+" icon/name pairs; inherited nonItalic checked; "+output.size()+" Component samples");
    }
}
