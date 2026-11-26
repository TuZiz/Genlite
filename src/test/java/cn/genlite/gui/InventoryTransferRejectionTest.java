package cn.genlite.gui;

import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InventoryTransferRejectionTest {
    @Test void lockedSupplyReturnsItsSpecificPlayerMessageInsteadOfUnavailable() {
        assertEquals("supply-locked",InventoryTransfers.errorKey(new CompletionException(new IllegalArgumentException("supply-locked"))));
        assertEquals("collector-required",InventoryTransfers.errorKey(new IllegalArgumentException("collector-required")));
        assertEquals("unavailable",InventoryTransfers.errorKey(new IllegalStateException("disk-error")));
    }
}
