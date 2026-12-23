package com.tomato.live.location;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class RiderLocationStoreTest {
    @Test
    void sortsByDistanceAndDropsSilentRiders() {
        var store = new RiderLocationStore();
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        store.update(1L, 23.700, 86.970, t);
        store.update(2L, 23.681, 86.970, t);
        var near = store.nearest(23.680, 86.970, 5, t.plusSeconds(10));
        assertEquals(2L, near.get(0).riderId());
        assertEquals(2, near.size());
        assertTrue(store.nearest(23.680, 86.970, 5, t.plusSeconds(61)).isEmpty());
    }
}
