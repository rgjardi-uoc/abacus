package com.abacus.scenario.application;

import com.abacus.scenario.domain.BudgetSnapshot;
import java.math.BigDecimal;

public record ComparisonBudget(Long id, int budgetYear, String description, BigDecimal annualCostLimit,
        BigDecimal appliedEmployerContributionPercentage, BigDecimal totalAnnualCost, BigDecimal margin) {
    public static ComparisonBudget from(BudgetSnapshot budget) {
        return new ComparisonBudget(budget.id(), budget.budgetYear(), budget.description(), budget.annualCostLimit(),
                budget.appliedEmployerContributionPercentage(), budget.totalAnnualCost(),
                budget.annualCostLimit().subtract(budget.totalAnnualCost()));
    }
}
