package com.dogfriends.matches;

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
class DogClient {
    record DogRef(UUID id, UUID ownerId) {
    }

    private final RestClient http;

    DogClient(@Value("${app.dog-service-url}") String url) {
        this.http = RestClient.create(url);
    }

    DogRef get(UUID id, String token) {
        try {
            return http.get().uri("/api/dogs/{id}", id)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve().body(DogRef.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Dog not found");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Dog service is unavailable", e);
        }
    }
}
