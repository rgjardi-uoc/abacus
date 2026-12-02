package com.abacus.users.domain;

import java.time.Instant;

public record SessionIdentity(Long userId, Long sessionId, UserRole role, Instant expiresAt) {
}
