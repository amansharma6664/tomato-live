package com.tomato.live.support;

import com.tomato.live.order.OrderStatus;
import java.time.*;

/** Rule-based, so ops always gets the same label for the same facts. */
enum DelayReason {
    NONE("There is no delay at the moment."),
    PAYMENT_PENDING("Payment has not been confirmed yet."),
    RESTAURANT_NOT_ACCEPTED("The restaurant has not accepted the order yet."),
    SLOW_PREPARATION("The food is taking longer than usual to prepare."),
    NO_RIDER_AVAILABLE("We are still looking for a free rider nearby."),
    SLOW_PICKUP("The assigned rider has not picked up the food yet."),
    SLOW_DELIVERY("The delivery is taking longer than usual.");

    final String explanation;

    DelayReason(String explanation) { this.explanation = explanation; }

    static DelayReason of(OrderStatus status, boolean paid, boolean hasRider, Instant since, Instant now) {
        long min = Duration.between(since, now).toMinutes();
        return switch (status) {
            case PLACED -> min < 5 ? NONE : paid ? RESTAURANT_NOT_ACCEPTED : PAYMENT_PENDING;
            case ACCEPTED -> min < 20 ? NONE : SLOW_PREPARATION;
            case READY -> hasRider ? (min < 10 ? NONE : SLOW_PICKUP) : (min < 2 ? NONE : NO_RIDER_AVAILABLE);
            case PICKED_UP -> min < 30 ? NONE : SLOW_DELIVERY;
            case DELIVERED, CANCELLED -> NONE;
        };
    }
}
