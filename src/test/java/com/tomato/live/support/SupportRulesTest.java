package com.tomato.live.support;

import static org.junit.jupiter.api.Assertions.*;

import com.tomato.live.order.OrderStatus;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class SupportRulesTest {
    @Test
    void classifiesDelayAndCatchesInventedStatus() {
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        assertEquals(DelayReason.NO_RIDER_AVAILABLE,
                DelayReason.of(OrderStatus.READY, true, false, t, t.plusSeconds(180)));
        assertTrue(SupportController.mentionsWrongStatus("It is DELIVERED", OrderStatus.READY));
        assertFalse(SupportController.mentionsWrongStatus("It is READY", OrderStatus.READY));
    }
}
