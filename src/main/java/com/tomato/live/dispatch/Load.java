package com.tomato.live.dispatch;

import com.tomato.live.order.OrderStatus;

/** An order a rider is already carrying or going to collect. */
public record Load(Long riderId, Long restaurantId, OrderStatus status, Double dropLat, Double dropLng) {}
