package com.dogfriends.chat;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
class MatchClient {
    private final RestClient http;

    MatchClient(@Value("${app.match-service-url}") String url) {
        this.http = RestClient.create(url);
    }

    /** Fails unless the match exists and the token owner takes part in it. */
    void requireMember(UUID matchId, String token) {
        try {
            http.get().uri("/api/matches/{id}", matchId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Match not found");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Match service is unavailable", e);
        }
    }
}
