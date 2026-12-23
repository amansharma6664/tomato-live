package com.tomato.live.dispatch;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tomato.live.common.ApiException;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/riders/{id}/offers")
@PreAuthorize("hasRole('RIDER')")
public class OfferController {
    record View(@JsonProperty("offer_id") Long offerId, @JsonProperty("order_id") Long orderId,
                @JsonProperty("expires_at") Instant expiresAt) {}

    private final OfferRepository offers;
    private final DispatchService service;

    OfferController(OfferRepository offers, DispatchService service) {
        this.offers = offers;
        this.service = service;
    }

    @GetMapping
    Map<String, List<View>> list(Authentication auth, @PathVariable Long id) {
        own(auth, id);
        return Map.of("offers", offers
                .findByRiderIdAndStatusAndExpiresAtAfter(id, Offer.Status.PENDING, Instant.now()).stream()
                .map(o -> new View(o.getId(), o.getOrderId(), o.getExpiresAt())).toList());
    }

    @PostMapping("/{offerId}/accept")
    Map<String, Object> accept(Authentication auth, @PathVariable Long id, @PathVariable Long offerId) {
        own(auth, id);
        return Map.of("order_id", service.accept(id, offerId), "rider_id", id);
    }

    private static void own(Authentication auth, Long id) {
        if (!id.equals(auth.getPrincipal())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "These are not your offers");
        }
    }
}
