package com.dogfriends.auth;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/users")
class AdminController {
    private final UserRepository users;

    AdminController(UserRepository users) {
        this.users = users;
    }

    @GetMapping
    List<AuthController.UserResponse> list(@RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "50") int size) {
        int limit = Math.clamp(size, 1, 100);
        return users.findAll(limit, (long) Math.max(page, 0) * limit).stream()
                .map(AuthController.UserResponse::of).toList();
    }

    @PostMapping("/{id}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void block(@PathVariable UUID id) {
        setBlocked(id, true);
    }

    @PostMapping("/{id}/unblock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unblock(@PathVariable UUID id) {
        setBlocked(id, false);
    }

    private void setBlocked(UUID id, boolean blocked) {
        if (!users.setBlocked(id, blocked)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }
    }
}
