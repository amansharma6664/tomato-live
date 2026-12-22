package com.tomato.live.order;

import static com.tomato.live.order.OrderStatus.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class OrderStatusTest {
    @Test
    void allowsOnlyLegalTransitions() {
        assertTrue(PLACED.canMoveTo(ACCEPTED));
        assertTrue(READY.canMoveTo(PICKED_UP));
        assertFalse(PLACED.canMoveTo(READY));
        assertFalse(PICKED_UP.canMoveTo(CANCELLED));
        assertFalse(DELIVERED.canMoveTo(PLACED));
    }
}
