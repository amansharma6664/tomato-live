package com.tomato.live.order;

import com.tomato.live.user.Role;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
public class BrowseController {
    private final BrowseRepository repo;

    BrowseController(BrowseRepository repo) { this.repo = repo; }

    /** Latest orders that belong to the signed-in user (admin sees all). */
    @GetMapping("/api/orders")
    List<OrderDtos.View> mine(Authentication auth) {
        Long id = (Long) auth.getPrincipal();
        Role role = Role.valueOf(auth.getAuthorities().iterator().next().getAuthority().substring(5));
        var found = switch (role) {
            case CUSTOMER -> repo.findTop50ByCustomerIdOrderByIdDesc(id);
            case RESTAURANT -> repo.findTop50ByRestaurantIdOrderByIdDesc(id);
            case RIDER -> repo.findTop50ByRiderIdOrderByIdDesc(id);
            case ADMIN -> repo.findTop50ByOrderByIdDesc();
        };
        return found.stream().map(OrderDtos.View::of).toList();
    }

    @GetMapping("/api/restaurants")
    List<Long> restaurants() { return repo.latestIds(Role.RESTAURANT); }
}
