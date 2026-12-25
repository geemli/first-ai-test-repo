package com.dogfriends.auth;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class AuthController {
    record RegisterRequest(@NotBlank @Email String email,
                           @NotBlank @Size(min = 8, max = 72) String password,
                           @NotBlank @Size(max = 100) String displayName) {
    }

    record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    record TokenResponse(String token, long expiresInSeconds) {
    }

    record UserResponse(UUID id, String email, String displayName, String role, boolean blocked) {
        static UserResponse of(User u) {
            return new UserResponse(u.id(), u.email(), u.displayName(), u.role(), u.blocked());
        }
    }

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwt;
    private final RSAKey key;
    private final Duration ttl;

    AuthController(UserRepository users, PasswordEncoder passwords, JwtEncoder jwt, RSAKey key,
                   @Value("${app.token-ttl}") Duration ttl) {
        this.users = users;
        this.passwords = passwords;
        this.jwt = jwt;
        this.key = key;
        this.ttl = ttl;
    }

    @PostMapping("/api/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    UserResponse register(@Valid @RequestBody RegisterRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is too long");
        }
        var user = new User(UUID.randomUUID(), request.email().toLowerCase(Locale.ROOT),
                passwords.encode(request.password()), request.displayName(), "USER", false);
        if (!users.insert(user)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }
        return UserResponse.of(user);
    }

    @PostMapping("/api/auth/login")
    TokenResponse login(@Valid @RequestBody LoginRequest request) {
        var user = users.findByEmail(request.email().toLowerCase(Locale.ROOT))
                .filter(u -> request.password().getBytes(StandardCharsets.UTF_8).length <= 72
                        && passwords.matches(request.password(), u.passwordHash()))
                .filter(u -> !u.blocked())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password"));
        var now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .subject(user.id().toString())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .claim("roles", List.of(user.role()))
                .build();
        var header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(key.getKeyID()).build();
        var token = jwt.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenResponse(token, ttl.toSeconds());
    }

    @GetMapping("/api/users/me")
    UserResponse me(@AuthenticationPrincipal Jwt principal) {
        return users.findById(UUID.fromString(principal.getSubject())).map(UserResponse::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/.well-known/jwks.json")
    Map<String, Object> jwks() {
        return new JWKSet(key.toPublicJWK()).toJSONObject();
    }
}
