package com.abacus.budget.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record Budget(Long id, int budgetYear, BigDecimal annualCostLimit,
                     BigDecimal appliedEmployerContributionPercentage, BigDecimal totalAnnualCost,
                     Long createdByUserId, Instant createdAt, List<BudgetLine> lines, String description) {

    public Budget {
        budgetYear = BudgetValidation.year(budgetYear);
        description = BudgetValidation.description(description);
        annualCostLimit = BudgetValidation.annualLimit(annualCostLimit);
        appliedEmployerContributionPercentage = BudgetValidation.percentage("appliedEmployerContributionPercentage",
                appliedEmployerContributionPercentage);
        totalAnnualCost = BudgetValidation.total(totalAnnualCost);
        createdByUserId = BudgetValidation.positiveId("createdByUserId", createdByUserId);
        lines = List.copyOf(lines);
    }

    public BigDecimal margin() {
        return annualCostLimit.subtract(totalAnnualCost);
    }
}
