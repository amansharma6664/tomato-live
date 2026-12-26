package com.tomato.live.dispatch;

import com.tomato.live.location.Geo;
import com.tomato.live.order.OrderStatus;

final class Batching {
    static final double NORMAL_KM = 2.0, SURGE_KM = 3.5;

    /** Same restaurant, food not yet collected, and the two drops are close together. */
    static boolean sameRoute(Load carried, Long restaurantId, Double lat, Double lng, boolean surge) {
        return carried.status() == OrderStatus.READY && carried.restaurantId().equals(restaurantId)
                && carried.dropLat() != null && carried.dropLng() != null && lat != null && lng != null
                && Geo.km(carried.dropLat(), carried.dropLng(), lat, lng) <= (surge ? SURGE_KM : NORMAL_KM);
    }
}
