package com.abacus.workforce.domain;

import java.util.Map;

public class WorkforceException extends RuntimeException {

    private final WorkforceError code;
    private final Map<String, String> fieldErrors;

    public WorkforceException(WorkforceError code, String message) {
        this(code, message, Map.of());
    }

    public WorkforceException(WorkforceError code, String message, Map<String, String> fieldErrors) {
        super(message);
        this.code = code;
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public WorkforceError code() {
        return code;
    }

    public Map<String, String> fieldErrors() {
        return fieldErrors;
    }
}
