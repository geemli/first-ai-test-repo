package com.dogfriends.matches;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class MatchController {
    record LikeRequest(@NotNull UUID fromDogId, @NotNull UUID toDogId) {
    }

    record LikeResponse(boolean matched, UUID matchId) {
    }

    private final MatchService matches;
    private final DogClient dogs;

    MatchController(MatchService matches, DogClient dogs) {
        this.matches = matches;
        this.dogs = dogs;
    }

    @PostMapping("/api/likes")
    LikeResponse like(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody LikeRequest request) {
        var user = userId(jwt);
        var from = dogs.get(request.fromDogId(), jwt.getTokenValue());
        if (!from.ownerId().equals(user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This is not your dog");
        }
        var to = dogs.get(request.toDogId(), jwt.getTokenValue());
        if (to.ownerId().equals(user)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot like your own dog");
        }
        return matches.like(from, to)
                .map(m -> new LikeResponse(true, m.id()))
                .orElseGet(() -> new LikeResponse(false, null));
    }

    @GetMapping("/api/matches")
    List<MatchService.Match> list(@AuthenticationPrincipal Jwt jwt) {
        return matches.findByUser(userId(jwt));
    }

    @GetMapping("/api/matches/{id}")
    MatchService.Match get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return matches.find(id, userId(jwt)).orElseThrow(() -> notFound("Match not found"));
    }

    @DeleteMapping("/api/matches/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        if (!matches.delete(id, userId(jwt))) {
            throw notFound("Match not found");
        }
    }

    @GetMapping("/api/notifications")
    List<MatchService.Notification> notifications(@AuthenticationPrincipal Jwt jwt,
                                                  @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return matches.notifications(userId(jwt), unreadOnly);
    }

    @PostMapping("/api/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        if (!matches.markRead(id, userId(jwt))) {
            throw notFound("Notification not found");
        }
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
