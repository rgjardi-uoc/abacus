package com.abacus.users.domain;

import java.time.Instant;

public record User(Long id, String fullName, String email, String username, String passwordHash,
                   UserRole role, boolean active, Instant createdAt) {

    @Override
    public String toString() {
        return "User[id=" + id + ", role=" + role + ", active=" + active + "]";
    }
}
