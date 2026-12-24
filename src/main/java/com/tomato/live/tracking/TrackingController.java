package com.tomato.live.tracking;

import com.tomato.live.common.ApiException;
import com.tomato.live.order.OrderRepository;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
public class TrackingController {
    private final OrderRepository orders;
    private final TrackingService tracking;

    TrackingController(OrderRepository orders, TrackingService tracking) {
        this.orders = orders;
        this.tracking = tracking;
    }

    @GetMapping(value = "/api/orders/{id}/track", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter track(Authentication auth, @PathVariable Long id) {
        Long user = (Long) auth.getPrincipal();
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        orders.findById(id)
                .filter(o -> admin || user.equals(o.getCustomerId())
                        || user.equals(o.getRestaurantId()) || user.equals(o.getRiderId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found"));
        return tracking.subscribe(id);
    }
}
