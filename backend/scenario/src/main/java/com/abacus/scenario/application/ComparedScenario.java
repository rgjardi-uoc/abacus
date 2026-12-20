package com.abacus.scenario.application;

import java.math.BigDecimal;

public record ComparedScenario(Long id, String name, Long budgetId, ComparisonBudget budget,
        BigDecimal totalAnnualCost, BigDecimal difference, BigDecimal margin, ComparisonError error) {
    public record ComparisonError(String code, String message) { }
}
