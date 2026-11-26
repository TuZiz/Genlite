package cn.genlite.gui;

import cn.genlite.config.*;
import cn.genlite.domain.*;
import cn.genlite.display.MachineText;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MachineUpgradeLoreTest {
    @Test void realCostsEffectsAndAvailabilityStayConsistentForBothMachineTypes() throws Exception {
        var definitions=MachineConfigurations.read(Path.of("src/main/resources/genlite"));
        var rules=new Rules(definitions.rules().types(),45,LogisticsConfiguration.load(Path.of("src/main/resources/logistics.yml")));
        var language=new YamlConfiguration();language.load(Path.of("src/main/resources/lang/zh_cn.yml").toFile());
        var messages=new Messages(language);var text=new MachineText(rules,definitions.displays(),messages,Component::text);
        var position=new Position(UUID.randomUUID(),"test",0,64,0);
        for(String type:List.of("cobblestone_generator","resource_collector")) {
            var menu=new YamlConfiguration();menu.load(Path.of("src/main/resources/gui/"+(type.equals("resource_collector")?"core":"generator")+".yml").toFile());
            for(int level:List.of(1,2,5)) {
                var machine=Machine.create(position,UUID.randomUUID(),UUID.randomUUID(),type,level);
                var variables=text.variables(machine,Map.of(machine.id(),machine),Set.of(machine.id()));
                var missing=MachineUpgradeLore.build(menu,messages,machine,rules,variables,Map.of());
                String plain=plain(missing);assertFalse(plain.contains("Lv."));assertFalse(plain.contains("<"));
                if(level==5) {assertTrue(plain.contains("已达最高等级"));assertFalse(plain.contains("所需材料"));continue;}
                assertTrue(plain.contains(level+"级 → "+(level+1)+"级"));assertTrue(plain.endsWith("材料不足"));
                assertTrue(GsonComponentSerializer.gson().serialize(Component.join(net.kyori.adventure.text.JoinConfiguration.noSeparators(),missing)).contains("#E58A82"));
                var enough=MachineUpgradeLore.build(menu,messages,machine,rules,variables,rules.upgrade(machine));
                assertTrue(plain(enough).endsWith("点击升级"));
                if(machine.collectorType()) {
                    assertEquals(level==1,plain.contains("解锁共享燃料与统一供能"));
                    assertFalse(plain.contains("燃料容量"),"Core capacity is global and must not be invented as an upgrade benefit");
                    assertTrue(plain.indexOf("铁片")<plain.indexOf("铁环"));assertTrue(plain.indexOf("铁环")<plain.indexOf("铜丝"));
                } else if(level==2) {
                    assertTrue(plain.contains("单次产出 1个 → 2个"));assertTrue(plain.contains("×6"));
                    assertFalse(plain.contains("生产间隔"),"Unchanged values should not be presented as upgrade effects");
                }
            }
        }
    }
    private String plain(List<Component> lines) {return String.join("\n",lines.stream().map(PlainTextComponentSerializer.plainText()::serialize).toList());}
}
