package cn.genlite.gui;

import cn.genlite.config.MachinePanelConfiguration;
import net.kyori.adventure.text.*;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MachinePanelTitleTest {
    YamlConfiguration config(String name) throws Exception {var y=new YamlConfiguration();y.load(Path.of("src/main/resources/gui/"+name+".yml").toFile());return y;}
    Map<String,Component> values() {
        var out=new HashMap<String,Component>();
        Map.ofEntries(Map.entry("machine","✦ 原石生成器"),Map.entry("panel_name","原石生成器"),Map.entry("level","1"),Map.entry("panel_status","运行中"),Map.entry("seconds","5"),
                Map.entry("count","1"),Map.entry("panel_source","核心供能"),Map.entry("fuel_output","240"),Map.entry("panel_mode","自动入库"),
                Map.entry("bound_count","3"),Map.entry("fuel","120"),Map.entry("output_item","原石"),Map.entry("panel_fuel","可产64个"),Map.entry("panel_control","暂停")).forEach((k,v)->out.put(k,Component.text(v).decorate(TextDecoration.ITALIC)));
        return out;
    }
    @Test void nativeSlotAnchorsAndEveryActionRemainReachable() throws Exception {
        for(String name:List.of("generator","core")) {
            var y=config(name);MachinePanelConfiguration.validate(name,y);String shape=String.join("",y.getStringList("shape"));
            assertEquals("FFFF OOOOFFFF OOOOSSSSSSSSSUUUPPP  H",shape);
            for(int slot=0;slot<36;slot++) if(shape.charAt(slot)!=' ') {
                String key="elements."+shape.charAt(slot);
                assertNotNull(y.getString(key+".action"));
                assertEquals("genlite:machine_panel_blank",y.getString(key+".model"));
            }
            assertEquals("fuel",y.getString("elements.F.action"));
            assertEquals("hologram",y.getString("elements.H.action"));
            assertEquals("upgrade",y.getString("elements.U.action"));
            assertEquals(name.equals("core")?"supply":"pause",y.getString("elements.P.action"));
            assertEquals(name.equals("core")?"warehouse":"mode",y.getString("elements.O.action"));
        }
    }
    @Test void supplementaryGlyphsSurviveTitleRefreshAndCursorReturnsToOrigin() throws Exception {
        for(String name:List.of("generator","core")) {
            var y=config(name);var renderer=new MachinePanelTitle(y,new Messages(new YamlConfiguration()));
            var title=renderer.title(values());flat(title);
            String plain=PlainTextComponentSerializer.plainText().serialize(title);
            assertTrue(plain.codePoints().anyMatch(c->c==0x106300 || c==0x106301));
            assertFalse(plain.contains("<"));assertEquals(0,advance(plain,y));
            var serializer=LegacyComponentSerializer.builder().hexColors().useUnusualXRepeatedCharacterHexFormat().build();
            assertEquals(plain,PlainTextComponentSerializer.plainText().serialize(serializer.deserialize(serializer.serialize(title))));
            var changed=values();changed.put("panel_alert",Component.text("true"));changed.put("fuel_output",Component.text("2147483647"));changed.put("panel_status",Component.text("缺少燃料"));
            assertEquals(0,advance(PlainTextComponentSerializer.plainText().serialize(renderer.title(changed)),y));
            assertNotEquals(title,renderer.title(changed));
            assertTrue(PlainTextComponentSerializer.plainText().serialize(renderer.title(changed)).contains(y.getString("pixel.alert-background")));
            var toggled = PlainTextComponentSerializer.plainText().serialize(renderer.title(values(),6,true));
            assertTrue(toggled.contains(y.getString("pixel.eye.hidden")));
            assertEquals(0,advance(toggled,y));
            if(name.equals("generator")) {
                var bars=y.getStringList("pixel.progress.frames");
                assertTrue(toggled.contains(bars.get(6)));
                assertTrue(PlainTextComponentSerializer.plainText().serialize(renderer.title(changed,6,false)).contains(bars.getFirst()));
            }
        }
    }
    @Test void exportRealPanelAndTooltipComponents() throws Exception {
        var output=new ArrayList<Map<String,Object>>();var language=new YamlConfiguration();
        language.load(Path.of("src/main/resources/lang/zh_cn.yml").toFile());var messages=new Messages(language);
        for(String name:List.of("generator","core")) {
            var y=config(name);var values=values();
            // Real display entry is Messages.render; resolve every dynamic hover placeholder explicitly.
            for(Object value:y.getValues(true).values()) {
                var strings=value instanceof String s?List.of(s):value instanceof List<?> list?list.stream().map(Object::toString).toList():List.<String>of();
                for(String line:strings) {var match=java.util.regex.Pattern.compile("<([a-z_]+)>").matcher(line);while(match.find()) values.putIfAbsent(match.group(1),Component.text("1"));}
            }
            for(String key:y.getKeys(true)) {
                Object value=y.get(key);
                if(value instanceof String raw && (key.equals("title") || key.endsWith(".name") || key.endsWith(".text") || key.startsWith("pixel.labels.") || key.startsWith("pixel.lines.") && key.endsWith(".color"))) {
                    // Pixel strings are intermediate input: their real visible output is the coloured glyph title.
                    emit(output,name,key,raw,key.equals("title") || key.startsWith("pixel.")?new MachinePanelTitle(y,messages).title(values):messages.render(raw,values));
                } else if(value instanceof List<?> list && key.endsWith(".lore")) {
                    for(int i=0;i<list.size();i++) emit(output,name,key+"."+i,list.get(i).toString(),messages.render(list.get(i).toString(),values));
                }
            }
            for(String id:y.getConfigurationSection("pixel.material-icons").getKeys(false)) {
                String glyph=y.getString("pixel.material-icons."+id);assertEquals(1,glyph.codePointCount(0,glyph.length()));
                var component=MachineUpgradeLore.line(y,messages,id,2,1);
                String plain=PlainTextComponentSerializer.plainText().serialize(component);
                assertTrue(plain.contains(glyph));assertTrue(plain.contains("×2"));assertTrue(plain.contains("已有 1"));
                if(id.equals(y.getConfigurationSection("pixel.material-icons").getKeys(false).iterator().next()))
                    emit(output,name,"pixel.upgrade-cost-line",y.getString("pixel.upgrade-cost-line"),component);
            }
        }
        Files.createDirectories(Path.of("target/verification/machine-ui"));
        Files.writeString(Path.of("target/verification/machine-ui/components.json"),new com.google.gson.Gson().toJson(output));
    }
    private void emit(List<Map<String,Object>> output,String name,String field,String raw,Component result) throws Exception {
        flat(result);
        var placeholders=new ArrayList<String>();var matcher=java.util.regex.Pattern.compile("<([a-z_]+)>").matcher(raw);
        while(matcher.find()) placeholders.add(matcher.group(1));
        output.add(Map.of("path","src/main/resources/gui/"+name+".yml","field",field,"text_hash",java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8))),
                "component",com.google.gson.JsonParser.parseString(net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(result)),
                "placeholders",placeholders,
                "runtime",Map.of("source","plugin_test","entry","MachinePanelTitle.title / Messages.render")));
    }
    private int advance(String value,YamlConfiguration y) {
        int sum=0;int[] shifts={0xf813,0xf812,0xf810,0xf80f,0xf807,0xf803,0xf801,0xf800,0xf843,0xf842,0xf840,0xf83f,0xf837,0xf833,0xf831,0xf830};
        int[] widths={-128,-64,-32,-16,-8,-4,-2,-1,128,64,32,16,8,4,2,1};
        for(int c:value.codePoints().toArray()) {
            if(c>=0x106300 && c<=0x106303) {sum+=177;continue;}
            if(c>=0x106304 && c<=0x106305) {sum+=18;continue;}
            if(c>=0x106306 && c<=0x106310) {sum+=59;continue;}
            if(c>=0x106400 && c<0x106800) {sum+=y.getIntegerList("pixel.widths").get((c-0x106400)%256)+1;continue;}
            boolean found=false;for(int i=0;i<shifts.length;i++) if(c==shifts[i]) {sum+=widths[i];found=true;break;}
            assertTrue(found,"unexpected code point "+Integer.toHexString(c));
        }
        return sum;
    }
    private void flat(Component c) {assertEquals(TextDecoration.State.FALSE,c.decoration(TextDecoration.ITALIC));c.children().forEach(this::flat);}
}

