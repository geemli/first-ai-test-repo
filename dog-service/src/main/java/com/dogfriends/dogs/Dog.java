package com.dogfriends.dogs;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

record Dog(UUID id, UUID ownerId, String name, String breed, LocalDate birthDate, String sex,
           String description, String photoUrl, double latitude, double longitude,
           LocalTime walkFrom, LocalTime walkTo) {
}
