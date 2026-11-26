package cn.genlite.integration;

import org.junit.jupiter.api.Test;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class WarehouseReadinessTest {
    public static final class Api {
        boolean ledger=true,enabled=true,dsb;
        public boolean ready() {return ledger;}
        public boolean teamEnabled() {return enabled;}
        public boolean teamReady() {return dsb;}
    }
    @Test void localLedgerReadyMustNotDispatchBeforeDsbHomesAreLoaded() throws Exception {
        var api=new Api();assertFalse(PlayerVaultClient.ready(api,Api.class));
        api.dsb=true;assertTrue(PlayerVaultClient.ready(api,Api.class));
        api.ledger=false;assertFalse(PlayerVaultClient.ready(api,Api.class));
        api.ledger=true;api.enabled=false;assertFalse(PlayerVaultClient.ready(api,Api.class));
        assertFalse(PlayerVaultClient.ready(null,Api.class));
    }
    @Test void shortStartupDoesNotWarnAndProlongedOutageWarnsWithoutSpam() {
        var wait=new WarehouseServiceWait();long origin=-TimeUnit.SECONDS.toNanos(1000);
        assertFalse(wait.warning(origin,false));assertFalse(wait.warning(origin+seconds(5),false));
        assertFalse(wait.warning(origin+seconds(29),false));assertTrue(wait.warning(origin+seconds(30),false));
        assertFalse(wait.warning(origin+seconds(31),false));assertTrue(wait.warning(origin+seconds(90),false));
        assertFalse(wait.warning(origin+seconds(91),true));
        assertFalse(wait.warning(origin+seconds(92),false));assertFalse(wait.warning(origin+seconds(121),false));
        assertTrue(wait.warning(origin+seconds(122),false));
    }
    private long seconds(long seconds) {return TimeUnit.SECONDS.toNanos(seconds);}
}
