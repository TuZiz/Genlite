package cn.genlite.gui;

import cn.genlite.config.WarehouseOverviewConfiguration;
import net.kyori.adventure.text.*;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import java.math.BigInteger;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class WarehouseOverviewTextTest {
    private YamlConfiguration config() throws Exception {
        var y=new YamlConfiguration();y.load(Path.of("src/main/resources/gui/warehouse-overview.yml").toFile());return y;
    }
    @Test void realRendererTitleResolvesGlyphsAndLegacyRefreshKeepsThem() throws Exception {
        var y=config();WarehouseOverviewConfiguration.validate(y);
        var messages=new Messages(new YamlConfiguration());
        var renderer=new WarehouseOverviewRenderer(y,null,messages);
        var page=WarehousePage.of(Map.of("genlite:fuel",BigInteger.valueOf(12800)),0);
        Component title=renderer.title(page,45);nonItalic(title);
        String raw=plain(title);
        assertTrue(raw.contains(y.getString("glyphs.background")));
        assertFalse(raw.contains("<surface>"));
        assertTrue(raw.contains(y.getString("glyphs.labels.genlite:fuel.chars").substring(0,1)));
        var serializer=LegacyComponentSerializer.builder().hexColors().useUnusualXRepeatedCharacterHexFormat().build();
        assertEquals(raw,plain(serializer.deserialize(serializer.serialize(title))));
    }
    @Test void emptyAndUnknownResourcesHaveVisibleFallbacks() throws Exception {
        var y=config();var layout=new WarehouseTitle(y);
        assertTrue(layout.surface(WarehousePage.of(Map.of(),0),45).contains(y.getString("glyphs.empty.char")));
        var unknown=WarehousePage.of(Map.of("genlite:unknown_future_item",BigInteger.TEN),0);
        assertTrue(layout.surface(unknown,45).contains(y.getString("glyphs.fallback.chars").substring(0,1)));
    }
    @Test void ordinaryVanillaItemsUseNamedLabelsInAllThreeRows() throws Exception {
        var y=config();var layout=new WarehouseTitle(y);
        var items=List.of("dirt","grass_block","diamond","sand","stone","wheat");
        for(String item:items) {
            String id="minecraft:"+item,glyph=y.getString("glyphs.labels."+id+".chars");
            assertNotNull(glyph,id);assertEquals(3,glyph.length());
            var entries=new ArrayList<WarehousePage.Entry>();
            for(int i=0;i<6;i++) entries.add(new WarehousePage.Entry(id,BigInteger.ONE));
            String surface=layout.surface(new WarehousePage(0,1,6,List.copyOf(entries)),45);
            for(char c:glyph.toCharArray()) assertTrue(surface.indexOf(c)>=0,id);
            assertTrue(surface.chars().noneMatch(c -> y.getString("glyphs.fallback.chars").indexOf(c)>=0));
        }
    }
    @Test void invalidLayoutAndGlyphRowsFailWithResourcePaths() throws Exception {
        var y=config();y.set("shape",List.of("OOOOOOOOO"));
        assertTrue(assertThrows(IllegalArgumentException.class,() -> WarehouseOverviewConfiguration.validate(y)).getMessage().contains("gui/warehouse-overview.yml:shape"));
        var broken=config();broken.set("glyphs.numbers",List.of("broken"));
        assertTrue(assertThrows(IllegalArgumentException.class,() -> WarehouseOverviewConfiguration.validate(broken)).getMessage().contains("glyphs.numbers"));
    }
    @Test void separatorsOnlyAppearBetweenOccupiedEntriesOfTheSameColumn() throws Exception {
        var y=config();var title=new WarehouseTitle(y);String dividers=y.getString("glyphs.separators");
        var stock=new TreeMap<String,BigInteger>();
        for(int size=0;size<=6;size++) {
            String surface=title.surface(WarehousePage.of(stock,0),45);
            long lines=surface.chars().filter(c -> dividers.indexOf(c)>=0).count();
            assertEquals(Math.max(0,size-2),lines,"occupied entries="+size);
            stock.put("minecraft:sample_"+size,BigInteger.TEN);
        }
        var broken=config();broken.set("glyphs.separators","");
        assertTrue(assertThrows(IllegalArgumentException.class,() -> WarehouseOverviewConfiguration.validate(broken)).getMessage().contains("glyphs.separators"));
    }
    @Test void exportActualConfiguredItemAndTitleComponents() throws Exception {
        String output=System.getProperty("genlite.warehouse-components");
        var y=config();var messages=new Messages(new YamlConfiguration());
        var renderer=new WarehouseOverviewRenderer(y,null,messages);
        var samples=new ArrayList<com.google.gson.JsonObject>();
        var variables=new HashMap<String,Component>();
        variables.put("count",Component.text("123456789012345678901234567890"));
        variables.put("page",Component.text(2));variables.put("pages",Component.text(5));
        variables.put("used_slots",Component.text(12));variables.put("slots",Component.text(45));
        variables.put("surface",Component.text(new WarehouseTitle(y).surface(WarehousePage.of(Map.of("genlite:fuel",BigInteger.TEN),0),45)));
        for(String file:List.of("warehouse-overview","warehouse")) {
        var document=new YamlConfiguration();document.load(Path.of("src/main/resources/gui/"+file+".yml").toFile());
        for(String key:document.getKeys(true)) {
            if(!document.isString(key)&&!document.isList(key)) continue;
            if(!key.equals("title")&&!key.endsWith(".name")&&!key.endsWith(".lore")) continue;
            var lines=document.isList(key)?document.getStringList(key):List.of(document.getString(key));
            for(int i=0;i<lines.size();i++) {
                String text=lines.get(i);Component component=messages.render(text,variables);nonItalic(component);
                assertFalse(plain(component).matches(".*<(count|page|pages|surface)>.*"));
                var sample=new com.google.gson.JsonObject();
                sample.addProperty("path","src/main/resources/gui/"+file+".yml");
                sample.addProperty("field",document.isList(key)?key+"."+i:key);
                sample.addProperty("text_hash",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
                sample.addProperty("source","plugin_test");sample.addProperty("runtime","WarehouseOverviewRenderer.title / Messages.render item metadata entrance");
                sample.add("placeholders",new com.google.gson.Gson().toJsonTree(variables.keySet()));
                sample.add("component",com.google.gson.JsonParser.parseString(net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(component)));
                samples.add(sample);
            }
        }
        }
        if(output!=null) Files.writeString(Path.of(output),new com.google.gson.Gson().toJson(samples));
        nonItalic(renderer.title(WarehousePage.of(Map.of(),0),45));
    }
    @Test void exportActualTitleLayoutForOfflinePixelInspection() throws Exception {
        String output=System.getProperty("genlite.warehouse-layout");
        if(output==null) return;
        var stock=new TreeMap<String,BigInteger>();
        for(String item:List.of("fuel","mechanical_parts","copper_coil","gear","machine_frame","storage_module","energy_cell","mana_shard","ancient_core","industrial_chip","refined_alloy","basic_upgrade_unit"))
            stock.put("genlite:"+item,BigInteger.valueOf(item.equals("fuel")?12800:2468));
        var title=new WarehouseTitle(config());var result=new ArrayList<Map<String,Object>>();
        for(int page:List.of(0,WarehousePage.of(stock,0).pages()-1)) {
            var state=WarehousePage.of(stock,page);
            result.add(Map.of("surface",title.surface(state,45),"entries",state.entries(),"page",page));
        }
        var empty=WarehousePage.of(Map.of(),0);
        result.add(Map.of("surface",title.surface(empty,45),"entries",empty.entries(),"page",2));
        var sparse=WarehousePage.of(Map.of("minecraft:cobblestone",BigInteger.valueOf(251)),0);
        result.add(Map.of("surface",title.surface(sparse,45),"entries",sparse.entries(),"page",0,"name","sparse"));
        Files.writeString(Path.of(output),new com.google.gson.Gson().toJson(result));
    }
    private static String plain(Component c) {return(c instanceof TextComponent t?t.content():"")+c.children().stream().map(WarehouseOverviewTextTest::plain).reduce("",String::concat);}
    private static void nonItalic(Component c) {assertEquals(TextDecoration.State.FALSE,c.decoration(TextDecoration.ITALIC));c.children().forEach(WarehouseOverviewTextTest::nonItalic);}
}
