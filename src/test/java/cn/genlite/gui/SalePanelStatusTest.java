package cn.genlite.gui;

import cn.genlite.config.*;
import cn.genlite.display.MachineText;
import cn.genlite.domain.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

class SalePanelStatusTest {
    private String plain(Component value) {return PlainTextComponentSerializer.plainText().serialize(value);}
    @Test void routineSettlementKeepsRunningPanelButRealWarningsRemainRed() throws Exception {
        var definitions=MachineConfigurations.read(Path.of("src/main/resources/genlite"));
        var rules=new Rules(definitions.rules().types(),45,LogisticsConfiguration.load(Path.of("src/main/resources/logistics.yml")));
        var language=new YamlConfiguration();language.load(Path.of("src/main/resources/lang/zh_cn.yml").toFile());var messages=new Messages(language);
        var menu=new YamlConfiguration();menu.load(Path.of("src/main/resources/gui/generator.yml").toFile());
        var text=new MachineText(rules,definitions.displays(),messages,Component::text);
        var prices=new SalePrices(Map.of("minecraft:oak_log",new BigDecimal("0.1")));text.salePrices(() -> prices);
        var routine=new AtomicBoolean(true);text.saleSettling(id -> routine.get());
        var machine=Machine.create(new Position(UUID.randomUUID(),"test",0,64,0),UUID.randomUUID(),UUID.randomUUID(),"timber_generator",3).contents(64,0,0,Map.of()).output(OutputMode.AUTO_SELL);
        var draft=WorldState.empty().draft();draft.machines.put(machine.id(),machine);
        UUID request=UUID.randomUUID();var active=Set.of(machine.id());
        var baseline=MachinePanelValues.withStatus(menu,machine,rules,draft.freeze(),text.variables(machine,draft.freeze(),active),messages,text.status(machine,draft.freeze(),active));
        var title=new MachinePanelTitle(menu,messages).title(baseline);
        for(String phase:List.of("PENDING","SENDING")) {
            draft.sales.put(request,new Sale(request,machine.id(),machine.home(),machine.owner(),"minecraft:oak_log",2,new BigDecimal("0.1"),phase));
            var state=draft.freeze();
            assertEquals("sale_pending",Production.status(machine,rules,state,active,prices),"production must still wait for the durable receipt");
            assertEquals("running",text.status(machine,state,active));
            for(int reopen=0;reopen<3;reopen++) {
                var values=MachinePanelValues.withStatus(menu,machine,rules,state,text.variables(machine,state,active),messages,text.status(machine,state,active));
                assertEquals("false",plain(values.get("panel_alert")));assertEquals("自动出售",plain(values.get("panel_status")));
                assertEquals("自动出售",plain(values.get("status")));
                assertEquals(0x8BCB88,values.get("status").color().value());
                assertEquals(title,new MachinePanelTitle(menu,messages).title(values),"opening during normal settlement must keep the same green panel");
                AutoSaleText.add(values,machine,rules,state,prices,messages,text::saleSettling);
                assertEquals(plain(messages.key("sale.state.ready")),plain(values.get("sale_state")));
                assertEquals(0x8BCB88,values.get("sale_state").color().value());
            }
        }
        var state=draft.freeze();routine.set(false);
        var warning=MachinePanelValues.withStatus(menu,machine,rules,state,text.variables(machine,state,active),messages,text.status(machine,state,active));
        assertEquals("true",plain(warning.get("panel_alert")));assertNotEquals(title,new MachinePanelTitle(menu,messages).title(warning));
        AutoSaleText.add(warning,machine,rules,state,prices,messages,text::saleSettling);
        assertEquals(plain(messages.key("sale.state.checking")),plain(warning.get("sale_state")));
        routine.set(true);
        var paused=machine.settings(machine.level(),true,false,false,null);
        assertEquals("paused",text.status(paused,state,active));
        assertEquals("no_fuel",text.status(machine.contents(0,0,0,Map.of()),state,active));
        assertEquals("paused",text.status(machine,state,Set.of()));
        text.salePrices(SalePrices::unavailable);assertEquals("sale_unavailable",text.status(machine,state,active));
    }
}
