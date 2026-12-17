package com.abacus.budget.domain;

import java.math.BigDecimal;
import java.time.Year;
import java.util.Map;

public final class BudgetValidation {

    public static final BigDecimal MAX_TOTAL = new BigDecimal("999999999999.99");
    private static final BigDecimal MAX_ANNUAL_AMOUNT = new BigDecimal("9999999999.99");
    private static final BigDecimal MAX_PERCENTAGE = new BigDecimal("100");

    private BudgetValidation() {
    }

    public static int year(Integer year) {
        if (year == null || year < 1 || year > Year.MAX_VALUE) {
            throw invalid("budgetYear", "Budget year must be between 1 and " + Year.MAX_VALUE + ".");
        }
        return year;
    }

    public static Long positiveId(String field, Long id) {
        if (id == null || id <= 0) {
            throw invalid(field, "A positive identifier is required.");
        }
        return id;
    }

    public static String text(String field, String value, int maximumLength) {
        String normalized = value == null ? "" : value.strip();
        if (normalized.isBlank() || normalized.length() > maximumLength) {
            throw invalid(field, "Field is required and must contain at most " + maximumLength + " characters.");
        }
        return normalized;
    }

    public static String description(String value) {
        String normalized = value == null ? "" : value.strip();
        if (normalized.isEmpty()) {
            return null;
        }
        if (normalized.length() > 150) {
            throw invalid("description", "Description must contain at most 150 characters.");
        }
        return normalized;
    }

    public static BigDecimal annualAmount(String field, BigDecimal value) {
        return decimal(field, value, MAX_ANNUAL_AMOUNT);
    }

    public static BigDecimal percentage(String field, BigDecimal value) {
        return decimal(field, value, MAX_PERCENTAGE);
    }

    public static BigDecimal annualLimit(BigDecimal value) {
        BigDecimal limit = decimal("annualCostLimit", value, MAX_TOTAL);
        if (limit.signum() == 0) {
            throw invalid("annualCostLimit", "Annual cost limit must be greater than zero.");
        }
        return limit;
    }

    public static BigDecimal total(BigDecimal value) {
        if (value.compareTo(MAX_TOTAL) > 0) {
            throw new BudgetException(BudgetError.COST_TOTAL_TOO_LARGE,
                    "The calculated cost exceeds the supported monetary range.");
        }
        return value;
    }

    private static BigDecimal decimal(String field, BigDecimal value, BigDecimal maximum) {
        if (value == null || value.scale() > 2 || value.signum() < 0 || value.compareTo(maximum) > 0) {
            throw invalid(field, "Value must be between 0 and " + maximum.toPlainString()
                    + " with at most 2 decimal places.");
        }
        return value;
    }

    public static BudgetException invalid(String field, String message) {
        return new BudgetException(BudgetError.VALIDATION_ERROR, "Request validation failed.", Map.of(field, message));
    }
}
