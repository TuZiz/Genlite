package cn.genlite.display;

import cn.genlite.domain.FuelPress;
import cn.genlite.domain.FuelPressReadout;
import cn.genlite.gui.Messages;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;

/** Shared readout values for the press HUD, hologram and tooltips. */
public final class FuelPressText {
    private FuelPressText() {}

    public static Map<String,Component> values(Messages messages,Component name,FuelPressReadout status) {
        return Map.of("machine",name,"status",messages.format(
                "fuel-press.status."+status.state().name().toLowerCase(Locale.ROOT),Map.of(
                    "remaining",number(status.seconds()),"missing",number(status.missing()))),
            "input",number(status.straw()),"buffer",number(status.fuel()),"capacity",number(FuelPress.CAPACITY),
            "batch_input",number(FuelPress.INPUT),"batch_output",number(FuelPress.OUTPUT),
            "batch_seconds",number(FuelPress.SECONDS));
    }

    public static List<Component> lines(Messages messages,List<String> templates,Component name,FuelPressReadout status) {
        var values=values(messages,name,status);
        return templates.stream().map(line -> messages.render(line,values)).toList();
    }

    private static Component number(int value) { return Component.text(value); }
}
