package com.tomato.live.order;

import com.tomato.live.user.Role;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService service;

    OrderController(OrderService service) { this.service = service; }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    @ResponseStatus(HttpStatus.CREATED)
    OrderDtos.View create(Authentication auth, @RequestHeader("Idempotency-Key") String key,
                          @Valid @RequestBody OrderDtos.Create body) {
        return OrderDtos.View.of(service.create(userId(auth), key, body));
    }

    @GetMapping("/{id}")
    OrderDtos.View get(Authentication auth, @PathVariable Long id) {
        return OrderDtos.View.of(service.get(id, userId(auth), role(auth)));
    }

    @PostMapping("/{id}/status")
    OrderDtos.View status(Authentication auth, @PathVariable Long id,
                          @Valid @RequestBody OrderDtos.StatusChange body) {
        return OrderDtos.View.of(service.changeStatus(id, body.status(), userId(auth), role(auth)));
    }

    private static Long userId(Authentication auth) { return (Long) auth.getPrincipal(); }

    private static Role role(Authentication auth) {
        return Role.valueOf(auth.getAuthorities().iterator().next().getAuthority().substring(5));
    }
}
