package com.tomato.live.dispatch;

import com.tomato.live.common.ApiException;
import com.tomato.live.location.Geo;
import com.tomato.live.order.OrderStatus;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
public class RouteController {
    record Stop(String type, Long restaurantId, Double lat, Double lng) {}

    private final DispatchRepository repo;
    private final DispatchService service;

    RouteController(DispatchRepository repo, DispatchService service) {
        this.repo = repo;
        this.service = service;
    }

    /** Pickups first, then drops, each next drop being the closest to the previous one. */
    @GetMapping("/api/riders/{id}/route")
    @PreAuthorize("hasRole('RIDER')")
    List<Stop> route(Authentication auth, @PathVariable Long id) {
        if (!id.equals(auth.getPrincipal())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "This is not your route");
        }
        var loads = repo.loads(List.of(OrderStatus.READY, OrderStatus.PICKED_UP)).stream()
                .filter(l -> l.riderId().equals(id)).toList();
        List<Stop> stops = new ArrayList<>(loads.stream().filter(l -> l.status() == OrderStatus.READY)
                .map(Load::restaurantId).distinct().map(r -> new Stop("PICKUP", r, null, null)).toList());
        List<Load> drops = new ArrayList<>(loads.stream().filter(l -> l.dropLat() != null).toList());
        Load last = null;
        while (!drops.isEmpty()) {
            Load from = last;
            Load next = from == null ? drops.get(0) : Collections.min(drops, Comparator.comparingDouble(
                    (Load l) -> Geo.km(from.dropLat(), from.dropLng(), l.dropLat(), l.dropLng())));
            drops.remove(next);
            stops.add(new Stop("DROP", next.restaurantId(), next.dropLat(), next.dropLng()));
            last = next;
        }
        return stops;
    }

    @GetMapping("/api/dispatch/stats")
    @PreAuthorize("hasRole('ADMIN')")
    Map<String, Long> stats() {
        return Map.of("waiting_orders", (long) repo.unassigned(OrderStatus.READY).size(),
                "batched_offers", service.batchedOffers(), "surge_offers", service.surgeOffers());
    }
}
