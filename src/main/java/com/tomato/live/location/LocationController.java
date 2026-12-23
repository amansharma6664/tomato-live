package com.tomato.live.location;

import com.tomato.live.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/riders")
public class LocationController {
    record Ping(@NotNull @Min(-90) @Max(90) Double lat, @NotNull @Min(-180) @Max(180) Double lng) {}

    private final RiderLocationStore store;

    LocationController(RiderLocationStore store) { this.store = store; }

    @PostMapping("/{id}/location")
    @PreAuthorize("hasRole('RIDER')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void ping(Authentication auth, @PathVariable Long id, @Valid @RequestBody Ping body) {
        if (!id.equals(auth.getPrincipal())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You can only update your own location");
        }
        store.update(id, body.lat(), body.lng(), Instant.now());
    }

    @GetMapping("/nearby")
    @PreAuthorize("hasAnyRole('ADMIN','RESTAURANT')")
    List<RiderLocationStore.Nearby> nearby(@RequestParam double lat, @RequestParam double lng,
                                           @RequestParam(defaultValue = "3") double radiusKm) {
        if (!(radiusKm > 0 && radiusKm <= 20) || !(Math.abs(lat) <= 90) || !(Math.abs(lng) <= 180)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_QUERY", "Check lat, lng and radiusKm (max 20)");
        }
        return store.nearest(lat, lng, radiusKm, Instant.now());
    }
}
