package com.abacus.users.domain;

import java.time.Instant;

public record TokenClaims(Long userId, Long sessionId, Instant expiresAt) {
}
