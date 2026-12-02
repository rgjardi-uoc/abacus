package com.abacus.users.domain;

import java.time.Instant;

public record LoginResult(String accessToken, Instant expiresAt, User user) {

    @Override
    public String toString() {
        return "LoginResult[expiresAt=" + expiresAt + ", userId=" + user.id() + "]";
    }
}
