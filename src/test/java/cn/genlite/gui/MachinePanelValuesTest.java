package cn.genlite.gui;

import cn.genlite.config.*;
import cn.genlite.display.MachineText;
import cn.genlite.domain.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MachinePanelValuesTest {
    @Test void sharedFuelEstimateAndLockedSupplyUseActualMachineRules() throws Exception {
        var definitions=MachineConfigurations.read(Path.of("src/main/resources/genlite"));
        var rules=new Rules(definitions.rules().types(),45,LogisticsConfiguration.load(Path.of("src/main/resources/logistics.yml")));
        var language=new YamlConfiguration();language.load(Path.of("src/main/resources/lang/zh_cn.yml").toFile());var messages=new Messages(language);
        var text=new MachineText(rules,definitions.displays(),messages,id -> Component.text("原石生成器"));
        var position=new Position(UUID.randomUUID(),"test",0,64,0);UUID home=UUID.randomUUID(),owner=UUID.randomUUID();
        var core=Machine.create(position,home,owner,"resource_collector",2).contents(17,0,0,Map.of());
        var generator=Machine.create(position,home,owner,"cobblestone_generator",1).contents(200,0,0,Map.of()).settings(1,false,false,true,core.id());
        var state=new WorldState(1,Map.of(core.id(),core,generator.id(),generator),Map.of());var active=Set.of(core.id(),generator.id());
        var config=new YamlConfiguration();config.load(Path.of("src/main/resources/gui/generator.yml").toFile());
        var values=MachinePanelValues.of(config,generator,rules,state,active,text.variables(generator,state,active),messages);
        assertEquals("核心供能",plain(values.get("panel_source")));assertEquals("17",plain(values.get("fuel_output")));
        assertEquals("自动入库",plain(values.get("panel_mode")));
        assertEquals("false",plain(values.get("panel_alert")));
        values=MachinePanelValues.of(config,generator,rules,state,Set.of(),text.variables(generator,state,Set.of()),messages);
        assertEquals("true",plain(values.get("panel_alert")));assertEquals("已暂停",plain(values.get("panel_status")));
        var empty=Machine.create(position,home,owner,"cobblestone_generator",1);
        var emptyState=new WorldState(1,Map.of(empty.id(),empty),Map.of());
        values=MachinePanelValues.of(config,empty,rules,emptyState,Set.of(empty.id()),text.variables(empty,emptyState,Set.of(empty.id())),messages);
        assertEquals("true",plain(values.get("panel_alert")));assertEquals("缺少燃料",plain(values.get("panel_status")));
        var locked=Machine.create(position,home,owner,"resource_collector",1);
        config.load(Path.of("src/main/resources/gui/core.yml").toFile());
        values=MachinePanelValues.of(config,locked,rules,state,Set.of(locked.id()),text.variables(locked,state,Set.of(locked.id())),messages);
        assertEquals("2级解锁",plain(values.get("panel_source")));assertEquals("锁定",plain(values.get("panel_control")));
        assertEquals("物流核心",plain(values.get("panel_name")));
        assertEquals("false",plain(values.get("panel_alert")),"locked supply does not stop collection");
        var disabled=core.supply(true);
        values=MachinePanelValues.of(config,disabled,rules,state,active,text.variables(disabled,state,active),messages);
        assertEquals("true",plain(values.get("panel_alert")));assertEquals("供能已关",plain(values.get("panel_status")));
    }
    private String plain(Component c) {return PlainTextComponentSerializer.plainText().serialize(c);}
}

