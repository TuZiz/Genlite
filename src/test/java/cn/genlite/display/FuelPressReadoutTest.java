package cn.genlite.display;

import cn.genlite.config.MachineDisplay;
import cn.genlite.config.MachineHudSettings;
import cn.genlite.domain.*;
import cn.genlite.gui.Messages;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FuelPressReadoutTest {
    @Test void hudAndHologramReportTheSameCountdownAndRetainedStock() throws Exception {
        var lang = new YamlConfiguration();
        try (var reader = new InputStreamReader(Objects.requireNonNull(
            getClass().getResourceAsStream("/lang/zh_cn.yml")),StandardCharsets.UTF_8)) {
            lang.load(reader);
        }
        var messages = new Messages(lang);
        var display=new MachineDisplay(new MachineDisplay.Hologram(true,1.15,messages.lines("fuel-press.hologram")));
        var rules=new Rules(Map.of(FuelPress.TYPE,FuelPress.rules()));
        var machine=Machine.create(new Position(UUID.randomUUID(),"island",1,80,1),UUID.randomUUID(),UUID.randomUUID(),FuelPress.TYPE,1)
            .contents(0,6,2,Map.of());
        var text=new MachineText(rules,Map.of(FuelPress.TYPE,display),messages,id -> Component.text("燃料压制机"));
        var hud=new MachineHudText(new MachineHudSettings(true,4,5,"test",Map.of()),text,messages);
        var active=Set.of(machine.id());
        var plain=PlainTextComponentSerializer.plainText();
        String hologram=plain.serialize(text.hologram(machine,WorldState.empty(),active,0.4));
        String overlay=hud.lines(machine,WorldState.empty(),active,false,0.4).stream().map(plain::serialize).reduce("",(a,b) -> a+" "+b);
        assertTrue(hologram.contains("剩 18 秒"),hologram);
        assertTrue(overlay.contains("剩 18 秒"),overlay);
        assertTrue(overlay.contains("6/64") && overlay.contains("2/64"),overlay);
        var full=FuelPressReadout.of(machine.contents(0,1,64,Map.of()),true,0.4);
        assertEquals(FuelPressReadout.State.FULL,full.state());
        assertEquals(34,full.panelFrame());
        assertEquals(32,FuelPressReadout.of(machine.contents(0,1,0,Map.of()),true,0).panelFrame());
    }
}
