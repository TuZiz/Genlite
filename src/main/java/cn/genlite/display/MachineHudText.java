package cn.genlite.display;

import cn.genlite.config.MachineHudSettings;
import cn.genlite.domain.*;
import cn.genlite.gui.Messages;
import net.kyori.adventure.text.Component;
import java.util.*;

/** Immutable snapshot projection only; never reads a world or changes production state. */
public final class MachineHudText {
    private final MachineHudSettings settings;
    private final MachineText text;
    private final Messages messages;
    public MachineHudText(MachineHudSettings settings,MachineText text,Messages messages) {
        this.settings=settings;this.text=text;this.messages=messages;
    }
    public List<Component> lines(Machine m,WorldState state,Set<UUID> active,boolean detail,double progress) {
        if(FuelPress.is(m)) {
            var values=text.pressValues(m,state.machines(),active,progress);
            return messages.lines("fuel-press.hud").stream().map(line -> messages.render(line,values)).toList();
        }
        var values=text.variables(m,state,active);
        long bound=m.collectorType()?state.machines().values().stream().filter(g -> !g.removed() && !g.collectorType()
                && !FuelPress.is(g) && m.id().equals(g.collector()) && m.home().equals(g.home())).count():0;
        values.put("bound_count",Component.text(bound));
        int percent=(int)Math.max(0,Math.min(100,progress*100));
        values.put("progress",Component.text(percent));
        int filled=percent/10;
        values.put("progress_bar",messages.text("<#78E6BB>"+"|".repeat(filled)+"<#475569>"+"|".repeat(10-filled)));
        String key=m.collectorType()?"collector":detail?"generator-detail":"generator";
        return settings.lines().get(key).stream().map(line -> messages.render(line,values)).toList();
    }
}
