package com.tomato.live.auth;

import com.tomato.live.user.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Public test logins from the README. Only when DEMO_LOGINS=true. */
@Component
@ConditionalOnProperty(name = "DEMO_LOGINS", havingValue = "true")
class DemoSeeder implements CommandLineRunner {
    private final UserRepository users;
    private final PasswordEncoder encoder;

    DemoSeeder(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        for (Role role : Role.values()) {
            String email = role.name().toLowerCase() + "@demo.test";
            if (users.findByEmail(email).isPresent()) continue;
            User u = new User(email, encoder.encode(role == Role.ADMIN ? "DemoAdmin123" : "DemoPass123"), role);
            u.setPosition(23.68, 86.97);
            if (role == Role.RIDER) u.setRiderProfile(2);
            users.save(u);
        }
    }
}
