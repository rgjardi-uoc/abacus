package com.abacus.users.domain;

import java.time.Instant;

public record UserSession(Long id, Long userId, Instant createdAt, Instant expiresAt, Instant revokedAt) {

    public boolean isActiveAt(Instant instant) {
        return revokedAt == null && expiresAt.isAfter(instant);
    }
}
