package com.abacus.users.domain;

import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class PasswordPolicy {

    private PasswordPolicy() {
    }

    public static void validate(String password) {
        if (password == null || password.isBlank() || password.codePointCount(0, password.length()) < 8
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new UserException(UserError.VALIDATION_ERROR, "Invalid password.",
                    Map.of("password", "Password must not be blank and must contain at least 8 characters and at most 72 UTF-8 bytes."));
        }
    }

    public static boolean canVerify(String password) {
        return password != null && !password.isEmpty()
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
