package com.tomato.live.payment;

import com.tomato.live.common.ApiException;
import com.tomato.live.order.*;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {
    private final PaymentEventRepository events;
    private final OrderRepository orders;

    PaymentService(PaymentEventRepository events, OrderRepository orders) {
        this.events = events;
        this.orders = orders;
    }

    @Transactional // event row and paid flag are saved together or not at all
    public String paymentSucceeded(String eventId, Long orderId, BigDecimal amount) {
        if (events.existsById(eventId)) return "duplicate";
        Order order = orders.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found"));
        if (amount.compareTo(order.getTotal()) != 0) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "AMOUNT_MISMATCH",
                    "Amount does not match the order total");
        }
        events.saveAndFlush(new PaymentEvent(eventId, orderId));
        if (order.getStatus() == OrderStatus.CANCELLED) return "ignored_cancelled";
        if (order.isPaid()) return "already_paid";
        order.markPaid();
        return "processed";
    }
}
