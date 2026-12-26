package com.tomato.live.dispatch;

import static org.junit.jupiter.api.Assertions.*;

import com.tomato.live.order.OrderStatus;
import org.junit.jupiter.api.Test;

class BatchingTest {
    @Test
    void batchesOnlyOrdersOnTheSameRoute() {
        var carried = new Load(1L, 7L, OrderStatus.READY, 23.690, 86.970);
        assertTrue(Batching.sameRoute(carried, 7L, 23.695, 86.970, false));
        assertFalse(Batching.sameRoute(carried, 8L, 23.695, 86.970, false));
        assertFalse(Batching.sameRoute(carried, 7L, 23.715, 86.970, false));
        assertTrue(Batching.sameRoute(carried, 7L, 23.715, 86.970, true));
    }
}
