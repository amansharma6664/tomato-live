package com.tomato.live.order;

public record OrderStatusChanged(Long orderId, OrderStatus status) {}
