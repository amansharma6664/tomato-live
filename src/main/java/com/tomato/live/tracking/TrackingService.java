package com.tomato.live.tracking;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tomato.live.location.RiderLocationStore;
import com.tomato.live.order.*;
import com.tomato.live.user.UserRepository;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.slf4j.*;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class TrackingService {
    record Snapshot(@JsonProperty("order_id") Long orderId, OrderStatus status,
                    @JsonProperty("rider_id") Long riderId, Eta.Point rider,
                    @JsonProperty("eta_seconds") Integer etaSeconds) {}

    private static final class Subscriber {
        final Long orderId;
        final SseEmitter emitter = new SseEmitter(30 * 60_000L);
        Snapshot last;
        Subscriber(Long orderId) { this.orderId = orderId; }
    }

    private static final Logger log = LoggerFactory.getLogger(TrackingService.class);
    private final Set<Subscriber> subscribers = ConcurrentHashMap.newKeySet();
    // every send runs on this one thread, so an emitter is never written in parallel
    private final ScheduledExecutorService pusher = Executors.newSingleThreadScheduledExecutor();
    private final OrderRepository orders;
    private final UserRepository users;
    private final RiderLocationStore locations;

    TrackingService(OrderRepository orders, UserRepository users, RiderLocationStore locations) {
        this.orders = orders;
        this.users = users;
        this.locations = locations;
        pusher.scheduleWithFixedDelay(() -> subscribers.forEach(s -> push(s, false)), 2, 2, TimeUnit.SECONDS);
        pusher.scheduleWithFixedDelay(() -> subscribers.forEach(this::heartbeat), 15, 15, TimeUnit.SECONDS);
    }

    SseEmitter subscribe(Long orderId) {
        Subscriber s = new Subscriber(orderId);
        s.emitter.onCompletion(() -> subscribers.remove(s));
        s.emitter.onTimeout(() -> subscribers.remove(s));
        s.emitter.onError(e -> subscribers.remove(s));
        subscribers.add(s);
        pusher.execute(() -> push(s, false));
        return s.emitter;
    }

    /** Status changes are pushed at once, after the database commit. */
    @TransactionalEventListener(fallbackExecution = true)
    void on(OrderStatusChanged event) {
        pusher.execute(() -> subscribers.stream()
                .filter(s -> s.orderId.equals(event.orderId()))
                .forEach(s -> push(s, false)));
    }

    @PreDestroy
    void stop() { pusher.shutdownNow(); }

    private void push(Subscriber s, boolean force) {
        try {
            Snapshot now = snapshot(s.orderId);
            if (!force && now.equals(s.last)) return;
            String type = s.last == null || s.last.status() != now.status() ? "status" : "location";
            s.emitter.send(SseEmitter.event().name(type).data(now, MediaType.APPLICATION_JSON));
            s.last = now;
            if (now.etaSeconds() == null) {
                subscribers.remove(s);
                s.emitter.complete();
            }
        } catch (IOException | IllegalStateException e) {
            subscribers.remove(s); // client went away
        } catch (Exception e) {
            log.error("Tracking push failed", e); // must not kill the scheduled task
        }
    }

    private void heartbeat(Subscriber s) {
        try {
            s.emitter.send(SseEmitter.event().comment("ping"));
        } catch (IOException | IllegalStateException e) {
            subscribers.remove(s);
        }
    }

    private Snapshot snapshot(Long orderId) {
        Order o = orders.findById(orderId).orElseThrow();
        Eta.Point rider = o.getRiderId() == null ? null : locations.find(o.getRiderId(), Instant.now())
                .map(p -> new Eta.Point(p.lat(), p.lng())).orElse(null);
        Eta.Point restaurant = users.findById(o.getRestaurantId())
                .map(u -> new Eta.Point(u.getLat(), u.getLng())).orElseThrow();
        Eta.Point drop = new Eta.Point(o.getDropLat(), o.getDropLng());
        return new Snapshot(o.getId(), o.getStatus(), o.getRiderId(), rider,
                Eta.seconds(o.getStatus(), rider, restaurant, drop));
    }
}
