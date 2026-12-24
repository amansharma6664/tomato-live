package com.tomato.live.tracking;

import static org.junit.jupiter.api.Assertions.*;

import com.tomato.live.order.OrderStatus;
import org.junit.jupiter.api.Test;

class EtaTest {
    @Test
    void shrinksAsRiderGetsCloser() {
        var restaurant = new Eta.Point(23.68, 86.97);
        var drop = new Eta.Point(23.70, 86.97);
        int far = Eta.seconds(OrderStatus.PICKED_UP, restaurant, restaurant, drop);
        int near = Eta.seconds(OrderStatus.PICKED_UP, new Eta.Point(23.69, 86.97), restaurant, drop);
        assertTrue(near < far);
        assertNull(Eta.seconds(OrderStatus.DELIVERED, null, restaurant, drop));
    }
}
