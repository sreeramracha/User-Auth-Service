package com.project.userauthservice.events;

import java.time.Instant;

// The fact "a user signed up", as other services will read it.
// eventId lets a reader spot a duplicate. Only what readers need: never the password hash.
public record UserRegistered(String eventId, Instant occurredAt, Long userId, String email) {
}