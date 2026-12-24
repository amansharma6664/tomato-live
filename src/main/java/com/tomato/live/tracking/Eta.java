package com.tomato.live.tracking;

import com.tomato.live.location.Geo;
import com.tomato.live.order.OrderStatus;

/** Simple estimate: straight-line distance x 1.3 for roads, at 20 km/h. */
final class Eta {
    record Point(Double lat, Double lng) {
        boolean known() { return lat != null && lng != null; }
    }

    private static final int PREP = 900, FIND_RIDER = 300;

    static Integer seconds(OrderStatus status, Point rider, Point restaurant, Point drop) {
        return switch (status) {
            case PLACED, ACCEPTED -> PREP + FIND_RIDER + travel(restaurant, drop);
            case READY -> rider == null ? FIND_RIDER + travel(restaurant, drop)
                    : travel(rider, restaurant) + travel(restaurant, drop);
            case PICKED_UP -> rider == null ? travel(restaurant, drop) : travel(rider, drop);
            case DELIVERED, CANCELLED -> null;
        };
    }

    private static int travel(Point a, Point b) {
        if (!a.known() || !b.known()) return 0;
        return (int) Math.round(Geo.km(a.lat(), a.lng(), b.lat(), b.lng()) * 1.3 / 20 * 3600);
    }
}
