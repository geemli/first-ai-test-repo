package com.dogfriends.auth;

import java.util.UUID;

record User(UUID id, String email, String passwordHash, String displayName, String role, boolean blocked) {
}
