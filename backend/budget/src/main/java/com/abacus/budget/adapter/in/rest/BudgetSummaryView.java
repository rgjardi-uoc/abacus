package com.abacus.budget.adapter.in.rest;

import com.abacus.budget.domain.Budget;
import java.math.BigDecimal;
import java.time.Instant;

public record BudgetSummaryView(Long id, int budgetYear, BigDecimal annualCostLimit,
                                 BigDecimal appliedEmployerContributionPercentage, BigDecimal totalAnnualCost,
                                 BigDecimal margin, Long createdByUserId, Instant createdAt, int employeeCount,
                                 String description) {

    static BudgetSummaryView from(Budget budget) {
        return new BudgetSummaryView(budget.id(), budget.budgetYear(), budget.annualCostLimit(),
                budget.appliedEmployerContributionPercentage(), budget.totalAnnualCost(), budget.margin(),
                budget.createdByUserId(), budget.createdAt(), budget.lines().size(), budget.description());
    }
}
