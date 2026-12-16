package com.abacus.scenario.domain;

import java.math.BigDecimal;
import java.time.Year;
import java.util.Map;

public final class ScenarioValidation {
    public static final BigDecimal MAX_TOTAL = new BigDecimal("999999999999.99");
    private ScenarioValidation() { }

    public static Long positiveId(String field, Long value) {
        if (value == null || value <= 0) throw invalid(field, "A positive identifier is required.");
        return value;
    }

    public static String text(String field, String value, int maximum) {
        String normalized = value == null ? "" : value.strip();
        if (normalized.isEmpty() || normalized.length() > maximum) {
            throw invalid(field, "Field is required and must contain at most " + maximum + " characters.");
        }
        return normalized;
    }

    public static BigDecimal amount(String field, BigDecimal value) {
        return decimal(field, value, new BigDecimal("9999999999.99"));
    }

    public static BigDecimal percentage(String field, BigDecimal value) {
        return decimal(field, value, new BigDecimal("100"));
    }

    public static BigDecimal increase(BigDecimal value) {
        decimal("salaryIncreasePercentage", value, new BigDecimal("9999.99"));
        if (value.signum() == 0) throw invalid("salaryIncreasePercentage", "Salary increase must be greater than zero.");
        return value;
    }

    public static BigDecimal decimal(String field, BigDecimal value, BigDecimal maximum) {
        if (value == null || value.scale() > 2 || value.signum() < 0 || value.compareTo(maximum) > 0) {
            throw invalid(field, "Value must be between 0 and " + maximum.toPlainString() + " with at most 2 decimal places.");
        }
        return value;
    }

    public static int year(Integer value) {
        if (value == null || value < 1 || value > Year.MAX_VALUE) throw invalid("budgetYear", "Budget year is invalid.");
        return value;
    }

    public static BigDecimal total(BigDecimal value) {
        if (value.compareTo(MAX_TOTAL) > 0) {
            throw new ScenarioException(ScenarioError.COST_TOTAL_TOO_LARGE, "The calculated cost exceeds the supported monetary range.");
        }
        return value;
    }

    public static ScenarioException invalid(String field, String message) {
        return new ScenarioException(ScenarioError.VALIDATION_ERROR, "Request validation failed.", Map.of(field, message));
    }
}
