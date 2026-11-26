package cn.genlite.integration;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class PlayerVaultWarehouseTest {
    public static final class Service {
        boolean ready;int opens;
        public boolean ready() {return ready;}
        public void openTeam(Player player) {opens++;}
    }
    @Test void disabledPreservesLegacyEntryAndDoesNotRequireService() throws Exception {
        assertFalse(PlayerVaultWarehouse.route(false,null,null,null,() -> fail("Disabled integration waited")));
    }
    @Test void startupAndMissingServiceNeverOpenLegacyInventory() throws Exception {
        var notices=new AtomicInteger();
        assertTrue(PlayerVaultWarehouse.route(null,null,null,null,notices::incrementAndGet));
        assertTrue(PlayerVaultWarehouse.route(true,null,null,null,notices::incrementAndGet));
        assertEquals(2,notices.get());
    }
    @Test void readyServiceOpensTeamExactlyOnceAndUnreadyServiceWaits() throws Exception {
        var service=new Service();var notices=new AtomicInteger();
        assertTrue(PlayerVaultWarehouse.route(true,service,Service.class,null,notices::incrementAndGet));assertEquals(0,service.opens);
        service.ready=true;
        assertTrue(PlayerVaultWarehouse.route(true,service,Service.class,null,notices::incrementAndGet));assertEquals(1,service.opens);assertEquals(1,notices.get());
    }
}
