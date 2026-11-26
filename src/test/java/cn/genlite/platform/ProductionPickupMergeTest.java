package cn.genlite.platform;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProductionPickupMergeTest {
    @Test void sameHomeOutputCanMergeInEitherDirection() {
        assertTrue(ProductionPickup.mergeAllowed(true,"island-a",true,"island-a"));
    }
    @Test void playerDropsCannotBecomeCountedOutput() {
        assertFalse(ProductionPickup.mergeAllowed(true,"island-a",false,null));
        assertFalse(ProductionPickup.mergeAllowed(false,null,true,"island-a"));
    }
    @Test void differentHomesRemainSeparate() {
        assertFalse(ProductionPickup.mergeAllowed(true,"island-a",true,"island-b"));
    }
    @Test void missingProvenanceDoesNotMergeWithOutput() {
        assertFalse(ProductionPickup.mergeAllowed(true,null,true,null));
        assertFalse(ProductionPickup.mergeAllowed(true,"island-a",true,null));
    }
    @Test void ordinaryDropsKeepVanillaMerging() {
        assertTrue(ProductionPickup.mergeAllowed(false,null,false,null));
    }
}
