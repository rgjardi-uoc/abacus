package com.abacus.budget.domain;

import java.util.Map;

public class BudgetException extends RuntimeException {

    private final BudgetError code;
    private final Map<String, String> fieldErrors;

    public BudgetException(BudgetError code, String message) {
        this(code, message, Map.of());
    }

    public BudgetException(BudgetError code, String message, Map<String, String> fieldErrors) {
        super(message);
        this.code = code;
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public BudgetError code() {
        return code;
    }

    public Map<String, String> fieldErrors() {
        return fieldErrors;
    }
}
