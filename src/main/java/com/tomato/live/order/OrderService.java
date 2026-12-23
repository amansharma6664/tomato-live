package com.tomato.live.order;

import com.tomato.live.common.ApiException;
import com.tomato.live.user.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;
import org.springframework.dao.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class OrderService {
    private final OrderRepository orders;
    private final UserRepository users;

    private final org.springframework.context.ApplicationEventPublisher publisher;

    OrderService(OrderRepository orders, UserRepository users,
                 org.springframework.context.ApplicationEventPublisher publisher) {
        this.publisher = publisher;
        this.orders = orders;
        this.users = users;
    }

    Order create(Long customerId, String key, OrderDtos.Create body) {
        if (key.isBlank() || key.length() > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_IDEMPOTENCY_KEY", "Key must be 1-100 characters");
        }
        String hash = sha256(body.toString());
        var existing = orders.findByCustomerIdAndIdempotencyKey(customerId, key);
        if (existing.isPresent()) return replay(existing.get(), hash);

        User restaurant = users.findById(body.restaurantId())
                .filter(u -> u.getRole() == Role.RESTAURANT)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "UNKNOWN_RESTAURANT",
                        "Restaurant not found"));
        var drop = body.delivery();
        Order order = new Order(customerId, restaurant.getId(), body.items(),
                drop == null ? restaurant.getLat() : drop.lat(),
                drop == null ? restaurant.getLng() : drop.lng(), key, hash);
        try {
            return orders.saveAndFlush(order);
        } catch (DataIntegrityViolationException e) {
            // a parallel request with the same key saved first
            return orders.findByCustomerIdAndIdempotencyKey(customerId, key)
                    .map(o -> replay(o, hash)).orElseThrow(() -> e);
        }
    }

    Order get(Long id, Long userId, Role role) {
        return orders.findById(id)
                .filter(o -> role == Role.ADMIN || userId.equals(o.getCustomerId())
                        || userId.equals(o.getRestaurantId()) || userId.equals(o.getRiderId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found"));
    }

    Order changeStatus(Long id, OrderStatus next, Long userId, Role role) {
        Order order = get(id, userId, role);
        OrderStatus current = order.getStatus();
        if (!current.canMoveTo(next)) {
            throw new ApiException(HttpStatus.CONFLICT, "ILLEGAL_TRANSITION",
                    "Cannot move from " + current + " to " + next);
        }
        boolean allowed = role == Role.ADMIN || switch (next) {
            case ACCEPTED, READY -> role == Role.RESTAURANT;
            case PICKED_UP, DELIVERED -> role == Role.RIDER;
            case CANCELLED -> (role == Role.CUSTOMER && current == OrderStatus.PLACED)
                    || (role == Role.RESTAURANT && current != OrderStatus.READY);
            case PLACED -> false;
        };
        if (!allowed) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Your role cannot make this change");
        }
        if (next == OrderStatus.ACCEPTED && !order.isPaid()) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_REQUIRED", "Order is not paid yet");
        }
        order.moveTo(next);
        try {
            Order saved = orders.saveAndFlush(order);
            publisher.publishEvent(new OrderStatusChanged(saved.getId(), next));
            return saved;
        } catch (OptimisticLockingFailureException e) {
            throw new ApiException(HttpStatus.CONFLICT, "CONCURRENT_UPDATE", "Order changed, please retry");
        }
    }

    private Order replay(Order order, String hash) {
        if (!order.getRequestHash().equals(hash)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "IDEMPOTENCY_KEY_REUSED",
                    "This key was used with a different request");
        }
        return order;
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
