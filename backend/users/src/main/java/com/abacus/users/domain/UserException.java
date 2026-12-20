package com.abacus.users.domain;

import java.util.Map;

public class UserException extends RuntimeException {

    private final UserError code;
    private final Map<String, String> fieldErrors;

    public UserException(UserError code, String message) {
        this(code, message, Map.of());
    }

    public UserException(UserError code, String message, Map<String, String> fieldErrors) {
        super(message);
        this.code = code;
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public UserError code() {
        return code;
    }

    public Map<String, String> fieldErrors() {
        return fieldErrors;
    }
}
