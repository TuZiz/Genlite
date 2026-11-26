package cn.genlite.integration;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class SaleEarningsTest {
    @Test void summaryWaitsTenMinutesAndDoesNotBackfillMissedIntervals() {
        var e=new SaleEarnings(0);var player=UUID.randomUUID();e.join(player);
        e.confirmation(player,BigDecimal.TEN).run();
        assertTrue(e.drainDue(java.util.concurrent.TimeUnit.MINUTES.toNanos(1)).isEmpty());
        assertTrue(e.drainDue(SaleEarnings.INTERVAL-1).isEmpty());
        assertEquals(BigDecimal.TEN,e.drainDue(SaleEarnings.INTERVAL).getFirst().amount());
        e.confirmation(player,BigDecimal.ONE).run();
        assertTrue(e.drainDue(SaleEarnings.INTERVAL+1).isEmpty());
        assertEquals(1,e.drainDue(SaleEarnings.INTERVAL*4).size());assertTrue(e.drainDue(SaleEarnings.INTERVAL*4).isEmpty());
    }
    @Test void mutedPreferenceDiscardsQueuedAndLateNoticesAcrossToggleAndRejoin() {
        var e=new SaleEarnings();var player=UUID.randomUUID();e.join(player,false);
        assertFalse(e.enabled(player));assertTrue(e.ready(player));
        var muted=e.confirmation(player,BigDecimal.TEN);e.enabled(player,true);muted.run();assertTrue(e.drain().isEmpty());
        var late=e.confirmation(player,BigDecimal.TEN);e.confirmation(player,BigDecimal.ONE).run();var queried=e.drain().getFirst();
        e.enabled(player,false);e.enabled(player,true);late.run();e.restore(queried);
        assertFalse(e.current(queried));assertTrue(e.drain().isEmpty());
        e.confirmation(player,BigDecimal.ONE).run();assertEquals(1,e.drain().size());
        e.quit(player);e.join(player,false);assertFalse(e.enabled(player));
    }
    @Test void mergesMachinesAndDrainsOnlyNewConfirmedIncome() {
        var e=new SaleEarnings();var player=UUID.randomUUID();e.join(player);
        e.confirmation(player,new BigDecimal("1.25")).run();
        e.confirmation(player,new BigDecimal("2.50")).run();
        var notices=e.drain();assertEquals(1,notices.size());assertEquals(new BigDecimal("3.75"),notices.getFirst().amount());
        assertTrue(e.current(notices.getFirst()));assertTrue(e.drain().isEmpty());
    }
    @Test void logoutDiscardsPendingAndLateReceiptsCannotLeakIntoNewSession() {
        var e=new SaleEarnings();var player=UUID.randomUUID();e.join(player);
        var late=e.confirmation(player,BigDecimal.TEN);
        e.confirmation(player,BigDecimal.ONE).run();var queued=e.drain().getFirst();
        e.quit(player);e.join(player);late.run();
        assertFalse(e.current(queued));assertTrue(e.drain().isEmpty());
        e.quit(player);var offline=e.confirmation(player,BigDecimal.TEN);e.join(player);offline.run();assertTrue(e.drain().isEmpty());
        e.confirmation(player,BigDecimal.ONE).run();e.clear();assertTrue(e.drain().isEmpty());
    }
    @Test void failedBalanceReadRestoresOnlyTheSameOnlineSession() {
        var e=new SaleEarnings();var player=UUID.randomUUID();e.join(player);
        e.confirmation(player,new BigDecimal("1.40")).run();var notice=e.drain().getFirst();
        e.confirmation(player,new BigDecimal("0.20")).run();e.restore(notice);
        var restored=e.drain().getFirst();assertEquals(new BigDecimal("1.60"),restored.amount());
        e.quit(player);e.join(player);e.restore(restored);assertTrue(e.drain().isEmpty());
        e.clear();e.restore(restored);assertTrue(e.drain().isEmpty());
    }
}
