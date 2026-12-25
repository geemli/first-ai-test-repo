package com.dogfriends.dogs;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Period;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/dogs")
class DogController {
    record DogRequest(@NotBlank @Size(max = 50) String name,
                      @NotBlank @Size(max = 100) String breed,
                      @NotNull @PastOrPresent LocalDate birthDate,
                      @NotNull @Pattern(regexp = "MALE|FEMALE") String sex,
                      @Size(max = 1000) String description,
                      @Size(max = 2000) @Pattern(regexp = "https?://\\S+") String photoUrl,
                      @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
                      @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
                      LocalTime walkFrom,
                      LocalTime walkTo) {
        Dog toDog(UUID id, UUID owner) {
            return new Dog(id, owner, name, breed, birthDate, sex, description, photoUrl,
                    latitude, longitude, walkFrom, walkTo);
        }
    }

    /** Coordinates are returned to the owner only. Others see an approximate distance. */
    record DogResponse(UUID id, UUID ownerId, String name, String breed, int ageYears, String sex,
                       String description, String photoUrl, LocalTime walkFrom, LocalTime walkTo,
                       Double latitude, Double longitude, Integer distanceKm) {
        static DogResponse of(Dog d, UUID viewer, Integer distanceKm) {
            boolean own = d.ownerId().equals(viewer);
            return new DogResponse(d.id(), d.ownerId(), d.name(), d.breed(),
                    Period.between(d.birthDate(), LocalDate.now()).getYears(), d.sex(), d.description(),
                    d.photoUrl(), d.walkFrom(), d.walkTo(),
                    own ? d.latitude() : null, own ? d.longitude() : null, distanceKm);
        }
    }

    private final DogRepository dogs;

    DogController(DogRepository dogs) {
        this.dogs = dogs;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    DogResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DogRequest request) {
        var dog = request.toDog(UUID.randomUUID(), userId(jwt));
        dogs.insert(dog);
        return DogResponse.of(dog, dog.ownerId(), null);
    }

    @GetMapping("/mine")
    List<DogResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        var user = userId(jwt);
        return dogs.findByOwner(user).stream().map(d -> DogResponse.of(d, user, null)).toList();
    }

    @GetMapping("/{id}")
    DogResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return dogs.findById(id).map(d -> DogResponse.of(d, userId(jwt), null)).orElseThrow(DogController::notFound);
    }

    @PutMapping("/{id}")
    DogResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                       @Valid @RequestBody DogRequest request) {
        var dog = request.toDog(id, userId(jwt));
        if (!dogs.update(dog)) {
            throw notFound();
        }
        return DogResponse.of(dog, dog.ownerId(), null);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        if (!dogs.delete(id, userId(jwt))) {
            throw notFound();
        }
    }

    @GetMapping("/nearby")
    List<DogResponse> nearby(@AuthenticationPrincipal Jwt jwt, @RequestParam UUID dogId,
                             @RequestParam(defaultValue = "3") double radiusKm,
                             @RequestParam(defaultValue = "20") int limit) {
        var user = userId(jwt);
        dogs.findById(dogId).filter(d -> d.ownerId().equals(user)).orElseThrow(DogController::notFound);
        if (!(radiusKm > 0 && radiusKm <= 50)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "radiusKm must be between 0 and 50");
        }
        return dogs.findNearby(dogId, user, radiusKm * 1000, Math.clamp(limit, 1, 100)).stream()
                .map(n -> DogResponse.of(n.dog(), user, (int) Math.max(1, Math.ceil(n.distanceMeters() / 1000))))
                .toList();
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Dog not found");
    }
}
