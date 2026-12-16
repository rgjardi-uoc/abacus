package com.abacus.budget.adapter.in.rest;

import com.abacus.budget.domain.Budget;
import com.abacus.budget.domain.BudgetLine;
import java.math.BigDecimal;
import java.util.List;

public record BudgetSnapshotView(Long id, int budgetYear, BigDecimal annualCostLimit,
                                 BigDecimal appliedEmployerContributionPercentage, BigDecimal totalAnnualCost,
                                 List<BudgetLine> lines, String description) {

    static BudgetSnapshotView from(Budget budget) {
        return new BudgetSnapshotView(budget.id(), budget.budgetYear(), budget.annualCostLimit(),
                budget.appliedEmployerContributionPercentage(), budget.totalAnnualCost(), budget.lines(),
                budget.description());
    }
}
