package com.abacus.workforce.domain;

import java.math.BigDecimal;
import java.util.Map;

public final class WorkforceValidation {

    private WorkforceValidation() {
    }

    public static String text(String field, String value, int maximumLength) {
        String normalized = value == null ? "" : value.strip();
        if (normalized.isBlank() || normalized.length() > maximumLength) {
            throw invalid(field, "Field is required and must contain at most " + maximumLength + " characters.");
        }
        return normalized;
    }

    public static Long positiveId(String field, Long value) {
        if (value == null || value <= 0) {
            throw invalid(field, "A positive identifier is required.");
        }
        return value;
    }

    public static BigDecimal decimal(String field, BigDecimal value, BigDecimal maximum) {
        if (value == null || value.scale() > 2 || value.signum() < 0 || value.compareTo(maximum) > 0) {
            throw invalid(field, "Value must be between 0 and " + maximum.toPlainString()
                    + " with at most 2 decimal places.");
        }
        return value;
    }

    public static WorkforceException invalid(String field, String message) {
        return new WorkforceException(WorkforceError.VALIDATION_ERROR, "Request validation failed.",
                Map.of(field, message));
    }
}
