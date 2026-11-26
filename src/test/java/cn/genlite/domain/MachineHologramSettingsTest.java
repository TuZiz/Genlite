package cn.genlite.domain;

import cn.genlite.storage.AtomicStateFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MachineHologramSettingsTest {
    @TempDir Path directory;
    @Test void toggleIsIndependentAndRequiresMachineAccess() throws Exception {
        var actions=new MachineActions(TestRules.load(),(h,p) -> p.equals(TestRules.PLAYER));
        var m=TestRules.machine("timber_generator",1,25);
        var other=TestRules.machine("cobblestone_generator",1,20);
        var draft=new WorldState(1,Map.of(m.id(),m,other.id(),other),Map.of()).draft();
        assertFalse(m.hologramHidden());
        assertThrows(IllegalArgumentException.class,() -> actions.toggle(draft,m.id(),UUID.randomUUID(),"hologram"));
        actions.toggle(draft,m.id(),TestRules.PLAYER,"hologram");
        assertTrue(draft.machines.get(m.id()).hologramHidden());
        assertEquals(other,draft.machines.get(other.id()));
        assertTrue(draft.freeze().hologramsEnabled(m.home()));
        actions.toggle(draft,m.id(),TestRules.PLAYER,"hologram");
        assertEquals(m,draft.machines.get(m.id()));
    }
    @Test void savedAndPackedSettingsSurviveAndOldSavesDefaultToVisible() throws Exception {
        var actions=new MachineActions(TestRules.load(),(h,p) -> true);
        var m=TestRules.machine("timber_generator",2,71).hologram(true);
        var draft=new WorldState(1,Map.of(m.id(),m),Map.of()).draft();
        actions.upgrade(draft,m.id(),TestRules.PLAYER,2);
        actions.dismantle(draft,m.id(),TestRules.PLAYER);actions.cleared(draft,m.id());
        var packed=draft.machines.get(m.id());
        var restored=actions.unpack(draft,TestRules.pos(4,64,4),TestRules.HOME,TestRules.PLAYER,m.type(),m.id(),packed.shellToken());
        assertTrue(restored.hologramHidden());assertEquals(71,restored.fuel());assertEquals(3,restored.level());
        var file=new AtomicStateFile(directory.resolve("state.json"));file.write(draft.freeze());
        assertEquals(restored,file.read().machines().get(restored.id()));
        String json=Files.readString(directory.resolve("state.json"));
        Files.writeString(directory.resolve("state.json"),json.replaceAll(",?\\s*\"hologramHidden\"\\s*:\\s*(true|false)",""));
        assertFalse(file.read().machines().get(restored.id()).hologramHidden());
    }
}
