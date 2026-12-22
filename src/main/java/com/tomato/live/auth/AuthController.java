package com.tomato.live.auth;

import com.tomato.live.common.ApiException;
import com.tomato.live.security.JwtService;
import com.tomato.live.user.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    record Register(@NotBlank @Email String email, @NotBlank @Size(min = 8, max = 72) String password,
                    @NotNull Role role) {}
    record Login(@NotBlank String email, @NotBlank String password) {}
    record Session(Long id, Role role, String token) {}

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    Session register(@Valid @RequestBody Register body) {
        if (body.role() == Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Admin cannot self-register");
        }
        String email = body.email().toLowerCase();
        if (users.findByEmail(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "Email already registered");
        }
        User user = new User(email, encoder.encode(body.password()), body.role());
        if (body.role() == Role.RIDER) user.setRiderProfile(2);
        return session(users.save(user));
    }

    @PostMapping("/login")
    Session login(@Valid @RequestBody Login body) {
        User user = users.findByEmail(body.email().toLowerCase())
                .filter(u -> encoder.matches(body.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS",
                        "Wrong email or password"));
        return session(user);
    }

    private Session session(User u) { return new Session(u.getId(), u.getRole(), jwt.issue(u)); }
}
