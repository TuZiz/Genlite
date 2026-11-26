package cn.genlite.display;

import cn.genlite.config.*;
import cn.genlite.domain.*;
import cn.genlite.gui.Messages;
import net.kyori.adventure.text.*;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

class LogisticsTextTest {
    @Test void rendersAllNewMenuAndHologramTextThroughSharedRendererAndExportsFinalComponents() throws Exception {
        var definitions=MachineConfigurations.read(Path.of("src/main/resources/genlite"));
        var rules=new Rules(definitions.rules().types(),45,LogisticsConfiguration.load(Path.of("src/main/resources/logistics.yml")));
        var language=new YamlConfiguration();language.load(Path.of("src/main/resources/lang/zh_cn.yml").toFile());
        var messages=new Messages(language);var text=new MachineText(rules,definitions.displays(),messages,id -> Component.text(id.endsWith("resource_collector")?"物流核心":"原石生成器"));
        List<Map<String,Object>> evidence=new ArrayList<>();
        for(int level:List.of(1,2,5)) for(boolean disabled:List.of(false,true)) {
            var core=Machine.create(new Position(UUID.randomUUID(),"test",0,64,0),UUID.randomUUID(),UUID.randomUUID(),"resource_collector",level)
                    .contents(123,0,0,Map.of()).supply(disabled);
            var variables=text.variables(core,new WorldState(1,Map.of(core.id(),core),Map.of()),Set.of(core.id()));
            variables.put("fuel_space",Component.text(rules.fuelSpace(core)));
            for(String file:List.of("gui/core.yml","gui/core-fuel.yml","genlite/普通收集器.yml","gui/machine-hud.yml")) {
                var y=new YamlConfiguration();y.load(Path.of("src/main/resources/"+file).toFile());
                for(String key:y.getKeys(true)) {
                    if(key.equals("title") || key.endsWith(".name")) emit(evidence,file,key,y.getString(key),messages,variables);
                    if(key.endsWith(".lore") || key.equals("hologram.lines") || key.equals("collector")) {
                        var lines=y.getStringList(key);
                        for(int i=0;i<lines.size();i++) emit(evidence,file,key+"."+i,lines.get(i),messages,variables);
                    }
                }
            }
        }
        var core=Machine.create(new Position(UUID.randomUUID(),"test",0,64,0),UUID.randomUUID(),UUID.randomUUID(),"resource_collector",2).contents(17,0,0,Map.of());
        var generator=Machine.create(core.position(),core.home(),core.owner(),"iron_generator",1).contents(200,0,0,Map.of()).settings(1,false,false,true,core.id());
        var shared=text.variables(generator,new WorldState(1,Map.of(core.id(),core,generator.id(),generator),Map.of()),Set.of(core.id(),generator.id()));
        assertEquals("物流核心",plain(shared.get("fuel_source")));assertEquals("17",plain(shared.get("available_energy")));
        assertEquals("8",plain(shared.get("fuel_output")));assertEquals("200",plain(shared.get("fuel")));
        for(String file:List.of("gui/generator.yml","gui/fuel.yml","genlite/铁生成器.yml","gui/machine-hud.yml")) {
            var y=new YamlConfiguration();y.load(Path.of("src/main/resources/"+file).toFile());
            for(String key:y.getKeys(true)) if(key.endsWith(".lore") || key.equals("hologram.lines") || key.equals("generator")) {
                var lines=y.getStringList(key);
                for(int i=0;i<lines.size();i++) if(lines.get(i).contains("<fuel_source>") || lines.get(i).contains("<available_energy>") || lines.get(i).contains("<fuel_output>"))
                    emit(evidence,file,key+"."+i,lines.get(i),messages,shared);
            }
        }
        Files.createDirectories(Path.of("target/verification"));
        Files.writeString(Path.of("target/verification/logistics-components.json"),new com.google.gson.Gson().toJson(evidence));
    }
    private void emit(List<Map<String,Object>> evidence,String file,String field,String template,Messages messages,Map<String,Component> values) throws Exception {
        Component c=messages.render(template,values);check(c);assertFalse(plain(c).matches("(?s).*<[a-z_]+>.*"),template);
        var tags=new ArrayList<String>();var match=Pattern.compile("<([a-z_]+)>").matcher(template);
        while(match.find()) if(values.containsKey(match.group(1))) tags.add(match.group(1));
        String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(template.getBytes(StandardCharsets.UTF_8)));
        evidence.add(Map.of("path","src/main/resources/"+file,"field",field,"text_hash",hash,"source","plugin_test",
                "runtime","Messages.render / MachineText.variables","placeholders",tags,
                "component",com.google.gson.JsonParser.parseString(GsonComponentSerializer.gson().serialize(c))));
    }
    private void check(Component c) {assertEquals(TextDecoration.State.FALSE,c.decoration(TextDecoration.ITALIC));c.children().forEach(this::check);}
    private String plain(Component c) {return (c instanceof TextComponent t?t.content():"")+c.children().stream().map(this::plain).reduce("",String::concat);}
}
