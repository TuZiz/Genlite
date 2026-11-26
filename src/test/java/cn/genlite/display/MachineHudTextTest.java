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
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MachineHudTextTest {
    private YamlConfiguration yaml(String path) throws Exception {
        var y=new YamlConfiguration();y.load(Path.of("src/main/resources/"+path).toFile());return y;
    }
    private String plain(Component c) {
        return (c instanceof TextComponent t?t.content():"")+c.children().stream().map(this::plain).reduce("",String::concat);
    }
    private void nonItalic(Component c) {
        assertEquals(TextDecoration.State.FALSE,c.decoration(TextDecoration.ITALIC));c.children().forEach(this::nonItalic);
    }
    @Test void compactFuelEstimateUsesFullBatchesAndSneakAddsOnlyTwoLines() throws Exception {
        var machines=MachineConfigurations.read(Path.of("src/main/resources/genlite"));
        var settings=MachineHudSettings.read(yaml("gui/machine-hud.yml"));
        var messages=new Messages(yaml("lang/zh_cn.yml"));
        var text=new MachineText(machines.rules(),machines.displays(),messages,id -> Component.text("测试机器").decorate(TextDecoration.ITALIC));
        var hud=new MachineHudText(settings,text,messages);
        List<Map<String,Object>> evidence=new ArrayList<>();
        for(String type:machines.rules().types().keySet()) {
            if(type.equals("resource_collector")) continue;
            for(int level=1;level<=5;level++) {
                var machine=Machine.create(new Position(UUID.randomUUID(),"test:world",0,64,0),UUID.randomUUID(),UUID.randomUUID(),type,level)
                        .contents(35,0,0,Map.of());
                var state=new WorldState(1,Map.of(machine.id(),machine),Map.of());
                var compact=hud.lines(machine,state,Set.of(machine.id()),false,.5);
                var detail=hud.lines(machine,state,Set.of(machine.id()),true,.5);
                assertEquals(3,compact.size());assertEquals(5,detail.size());assertEquals(plain(compact.getFirst()),plain(detail.getFirst()));
                long batchCost=(long)machines.rules().level(machine).count()*machines.rules().types().get(type).fuelPerItem();
                long expected=35/batchCost*machines.rules().level(machine).count();
                assertTrue(plain(compact.get(2)).contains(expected+" 个"));
                assertTrue(plain(detail.get(4)).contains("50%"));
                detail.forEach(this::nonItalic);
                for(Component c:detail) evidence.add(Map.of("source","gui/machine-hud.yml","component",GsonComponentSerializer.gson().serialize(c)));
                var empty=machine.contents(0,0,0,Map.of());
                assertTrue(plain(hud.lines(empty,new WorldState(1,Map.of(empty.id(),empty),Map.of()),Set.of(empty.id()),false,0).get(2)).contains("0 个"));
            }
        }
        Files.createDirectories(Path.of("target/hud-check"));
        Files.writeString(Path.of("target/hud-check/components.json"),new com.google.gson.Gson().toJson(evidence));
    }
    @Test void collectorCountsBindingsWithoutRetiredGenerators() throws Exception {
        var machines=MachineConfigurations.read(Path.of("src/main/resources/genlite"));
        var settings=MachineHudSettings.read(yaml("gui/machine-hud.yml"));
        var messages=new Messages(yaml("lang/zh_cn.yml"));
        var rules=new Rules(machines.rules().types(),45,LogisticsConfiguration.load(Path.of("src/main/resources/logistics.yml")));
        var hud=new MachineHudText(settings,new MachineText(rules,machines.displays(),messages,id -> Component.text("收集器")),messages);
        var pos=new Position(UUID.randomUUID(),"test:world",0,64,0);var home=UUID.randomUUID();var owner=UUID.randomUUID();
        var collector=Machine.create(pos,home,owner,"resource_collector",1).contents(0,0,0,Map.of("minecraft:oak_log",65));
        var generator=Machine.create(pos,home,owner,"timber_generator",1).settings(1,false,false,true,collector.id());
        var retired=Machine.create(pos,home,owner,"timber_generator",1).settings(1,false,false,true,collector.id()).retirement(false);
        var state=new WorldState(1,Map.of(collector.id(),collector,generator.id(),generator,retired.id(),retired),Map.of());
        var lines=hud.lines(collector,state,Set.of(collector.id()),false,0);
        assertEquals(3,lines.size());assertTrue(plain(lines.get(1)).contains("绑定：1 台"));
        assertTrue(plain(lines.get(2)).contains("能量：0"));
        assertEquals(lines,hud.lines(collector,state,Set.of(collector.id()),true,0));
    }
    @Test void invalidDistanceAndUnboundedDetailAreRejected() throws Exception {
        var config=yaml("gui/machine-hud.yml");config.set("distance",6);
        assertThrows(IllegalArgumentException.class,() -> MachineHudSettings.read(config));
        config.set("distance",5);config.set("generator-detail",Collections.nCopies(6,"line"));
        assertThrows(IllegalArgumentException.class,() -> MachineHudSettings.read(config));
    }
}
