package com.tomato.live.dispatch;

import com.tomato.live.common.ApiException;
import com.tomato.live.dispatch.Offer.Status;
import com.tomato.live.location.RiderLocationStore;
import com.tomato.live.order.*;
import com.tomato.live.user.*;
import java.time.*;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DispatchService {
    private static final Duration OFFER_TTL = Duration.ofSeconds(30);
    private static final Duration RETRY_SAME_RIDER = Duration.ofMinutes(2);
    private static final List<OrderStatus> ACTIVE = List.of(OrderStatus.READY, OrderStatus.PICKED_UP);

    private final OfferRepository offers;
    private final DispatchRepository repo;
    private final OrderRepository orders;
    private final UserRepository users;
    private final RiderLocationStore locations;
    private final ApplicationEventPublisher publisher;
    private final double radiusKm;

    DispatchService(OfferRepository offers, DispatchRepository repo, OrderRepository orders, UserRepository users,
                    RiderLocationStore locations, ApplicationEventPublisher publisher,
                    @Value("${app.dispatch.radius-km:5}") double radiusKm) {
        this.offers = offers;
        this.repo = repo;
        this.orders = orders;
        this.users = users;
        this.locations = locations;
        this.publisher = publisher;
        this.radiusKm = radiusKm;
    }

    /** Offers the order to the nearest rider with free capacity. Called only by the worker thread. */
    void offer(Long orderId) {
        Order order = orders.findById(orderId).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.READY || order.getRiderId() != null
                || offers.existsByOrderIdAndStatus(orderId, Status.PENDING)) return;
        User restaurant = users.findById(order.getRestaurantId()).orElseThrow();
        Double lat = restaurant.getLat() != null ? restaurant.getLat() : order.getDropLat();
        Double lng = restaurant.getLng() != null ? restaurant.getLng() : order.getDropLng();
        if (lat == null || lng == null) return;

        Instant now = Instant.now();
        for (var near : locations.nearest(lat, lng, radiusKm, now)) {
            Long rider = near.riderId();
            if (offers.existsByOrderIdAndRiderIdAndExpiresAtAfter(orderId, rider, now.minus(RETRY_SAME_RIDER))) {
                continue;
            }
            int capacity = users.findById(rider).map(User::getCapacity).orElse(0);
            long load = repo.countActive(rider, ACTIVE)
                    + offers.countByRiderIdAndStatusAndExpiresAtAfter(rider, Status.PENDING, now);
            if (load < capacity) {
                offers.save(new Offer(orderId, rider, now.plus(OFFER_TTL)));
                return;
            }
        }
    }

    @Transactional
    public Long accept(Long riderId, Long offerId) {
        User rider = repo.lockRider(riderId).orElseThrow();
        Offer offer = offers.findById(offerId).filter(o -> o.getRiderId().equals(riderId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "OFFER_NOT_FOUND", "Offer not found"));
        Long orderId = offer.getOrderId();
        if (repo.countActive(riderId, ACTIVE) >= rider.getCapacity()) {
            throw conflict("CAPACITY_FULL", "You already carry the maximum number of orders");
        }
        Instant now = Instant.now();
        if (offers.accept(offerId, riderId, now, Status.PENDING, Status.ACCEPTED) == 0) {
            throw conflict("OFFER_EXPIRED", "This offer is no longer available");
        }
        if (repo.claim(orderId, riderId, now, OrderStatus.READY) == 0) {
            throw conflict("ORDER_UNAVAILABLE", "This order is no longer available"); // rolls back the offer
        }
        publisher.publishEvent(new OrderStatusChanged(orderId, OrderStatus.READY));
        return orderId;
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
