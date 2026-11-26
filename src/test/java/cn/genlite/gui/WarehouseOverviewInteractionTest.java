package cn.genlite.gui;

import org.junit.jupiter.api.Test;
import org.bukkit.event.inventory.ClickType;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class WarehouseOverviewInteractionTest {
    @Test void everyCardIncludesIconNameAndCountButNeverNavigationOrBackpack() {
        var counts=new HashMap<Integer,Integer>();
        for(int slot=-1;slot<81;slot++) {
            int entry=WarehouseOverviewLayout.entryAt(slot);
            if(entry>=0) {assertTrue(entry<6);counts.merge(entry,1,Integer::sum);}
            else if(slot>=0&&slot<54) assertNotEquals('O',String.join("",WarehouseOverviewLayout.SHAPE).charAt(slot));
            if(slot>=45) assertEquals(-1,entry);
        }
        assertEquals(Map.of(0,8,1,8,2,8,3,8,4,4,5,4),counts);
        assertEquals(0,WarehouseOverviewLayout.entryAt(1));assertEquals(0,WarehouseOverviewLayout.entryAt(3));
        assertEquals(5,WarehouseOverviewLayout.entryAt(44));
    }
    @Test void withdrawalSupportsExactAmountsAndActualStackLimitsButRejectsUnsafeClickTypes() {
        assertEquals(1,WarehouseOverviewClicks.withdrawal(ClickType.LEFT,64));
        assertEquals(10,WarehouseOverviewClicks.withdrawal(ClickType.RIGHT,64));
        assertEquals(16,WarehouseOverviewClicks.withdrawal(ClickType.SHIFT_LEFT,16));
        assertEquals(Integer.MAX_VALUE,WarehouseOverviewClicks.withdrawal(ClickType.SHIFT_RIGHT,64));
        for(var click:List.of(ClickType.DOUBLE_CLICK,ClickType.NUMBER_KEY,ClickType.SWAP_OFFHAND,ClickType.DROP,ClickType.MIDDLE))
            assertEquals(0,WarehouseOverviewClicks.withdrawal(click,64));
    }
}
