package com.abacus.users.adapter.in.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AuthSettings {

    private final byte[] jwtSecret;
    private final byte[] internalAuthToken;

    public AuthSettings(@Value("${abacus.auth.jwt-secret}") String jwtSecret,
                        @Value("${abacus.auth.internal-auth-token}") String internalAuthToken) {
        if (jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must contain at least 32 UTF-8 bytes.");
        }
        if (internalAuthToken == null || internalAuthToken.isBlank()) {
            throw new IllegalArgumentException("INTERNAL_AUTH_TOKEN is required.");
        }
        this.jwtSecret = jwtSecret.getBytes(StandardCharsets.UTF_8);
        this.internalAuthToken = internalAuthToken.getBytes(StandardCharsets.UTF_8);
    }

    public byte[] jwtSecret() {
        return jwtSecret.clone();
    }

    public boolean trustsInternalToken(String candidate) {
        return candidate != null && MessageDigest.isEqual(
                internalAuthToken, candidate.getBytes(StandardCharsets.UTF_8));
    }
}
