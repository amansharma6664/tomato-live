package com.tomato.live.eval;

import com.fasterxml.jackson.annotation.*;
import com.tomato.live.security.JwtService;
import com.tomato.live.user.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import java.util.stream.IntStream;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

/** Test hook. Exists only when EVAL_ENABLED=true. */
@RestController
@ConditionalOnProperty(name = "app.eval.enabled", havingValue = "true")
public class EvalController {
    record Point(@NotNull Double lat, @NotNull Double lng) {}
    record Request(@Min(0) @Max(1000) int riders, @Min(0) @Max(1000) int restaurants,
                   @Min(0) @Max(1000) int customers, @NotNull @Valid Point near,
                   @JsonProperty("rider_capacity") @Min(1) @Max(10) Integer riderCapacity) {}
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Actor(Long id, String token, Integer capacity) {}
    record Response(List<Actor> riders, List<Actor> restaurants, List<Actor> customers) {}

    private final UserRepository users;
    private final JwtService jwt;
    private final String passwordHash;

    EvalController(UserRepository users, JwtService jwt, PasswordEncoder encoder) {
        this.users = users;
        this.jwt = jwt;
        // hashed once: BCrypt per actor would make bulk creation slow
        this.passwordHash = encoder.encode(UUID.randomUUID().toString());
    }

    @PostMapping("/api/eval/actors")
    Response create(@Valid @RequestBody Request r) {
        int capacity = r.riderCapacity() == null ? 2 : r.riderCapacity();
        return new Response(make(r.riders(), Role.RIDER, r.near(), capacity),
                make(r.restaurants(), Role.RESTAURANT, r.near(), null),
                make(r.customers(), Role.CUSTOMER, r.near(), null));
    }

    private List<Actor> make(int count, Role role, Point near, Integer capacity) {
        return IntStream.range(0, count).mapToObj(i -> {
            User u = new User("eval-" + UUID.randomUUID() + "@test.local", passwordHash, role);
            u.setPosition(near.lat(), near.lng());
            if (capacity != null) u.setRiderProfile(capacity);
            users.save(u);
            return new Actor(u.getId(), jwt.issue(u), capacity);
        }).toList();
    }
}
