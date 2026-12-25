package com.dogfriends.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthApiTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Value("${local.server.port}")
    int port;

    @Test
    void registerLoginAndAccessRules() {
        var http = RestClient.create("http://localhost:" + port);
        var user = Map.of("email", "rex@example.com", "password", "test-password-1", "displayName", "Rex owner");

        assertThat(status(http, "/api/auth/register", user)).isEqualTo(201);
        assertThat(status(http, "/api/auth/register", user)).isEqualTo(409);
        assertThat(status(http, "/api/auth/login",
                Map.of("email", "rex@example.com", "password", "wrong-password"))).isEqualTo(401);

        var token = http.post().uri("/api/auth/login")
                .body(Map.of("email", "rex@example.com", "password", "test-password-1"))
                .retrieve().body(Map.class).get("token");

        assertThat(get(http, "/api/users/me", "Bearer " + token)).isEqualTo(200);
        assertThat(get(http, "/api/admin/users", "Bearer " + token)).isEqualTo(403);
        assertThat(get(http, "/api/users/me", "")).isEqualTo(401);
    }

    private static int status(RestClient http, String uri, Object body) {
        return http.post().uri(uri).body(body)
                .exchange((request, response) -> response.getStatusCode().value());
    }

    private static int get(RestClient http, String uri, String authorization) {
        return http.get().uri(uri)
                .headers(h -> { if (!authorization.isEmpty()) h.set("Authorization", authorization); })
                .exchange((request, response) -> response.getStatusCode().value());
    }
}
