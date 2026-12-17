package com.abacus.scenario.domain;

import java.util.Map;

public class ScenarioException extends RuntimeException {
    private final ScenarioError code;
    private final Map<String, String> fieldErrors;

    public ScenarioException(ScenarioError code, String message) {
        this(code, message, Map.of());
    }

    public ScenarioException(ScenarioError code, String message, Map<String, String> fieldErrors) {
        super(message);
        this.code = code;
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public ScenarioError code() { return code; }
    public Map<String, String> fieldErrors() { return fieldErrors; }
}
