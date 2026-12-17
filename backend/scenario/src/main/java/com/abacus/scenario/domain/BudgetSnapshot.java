package com.abacus.scenario.domain;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record BudgetSnapshot(Long id, int budgetYear, BigDecimal annualCostLimit,
        BigDecimal appliedEmployerContributionPercentage, BigDecimal totalAnnualCost, List<SnapshotEmployee> lines,
        String description) {
    public BudgetSnapshot {
        ScenarioValidation.positiveId("budgetId", id);
        ScenarioValidation.year(budgetYear);
        description = description == null || description.isBlank() ? null : ScenarioValidation.text("description", description, 150);
        ScenarioValidation.decimal("annualCostLimit", annualCostLimit, ScenarioValidation.MAX_TOTAL);
        if (annualCostLimit.signum() == 0) throw ScenarioValidation.invalid("annualCostLimit", "Annual limit must be positive.");
        ScenarioValidation.percentage("appliedEmployerContributionPercentage", appliedEmployerContributionPercentage);
        ScenarioValidation.decimal("totalAnnualCost", totalAnnualCost, ScenarioValidation.MAX_TOTAL);
        if (lines == null || lines.isEmpty()) throw ScenarioValidation.invalid("lines", "Snapshot employees are required.");
        lines = List.copyOf(lines);
        Set<Long> identifiers = new HashSet<>();
        for (SnapshotEmployee line : lines) {
            if (!identifiers.add(line.sourceEmployeeId()) || line.hireDate().getYear() > budgetYear
                    || line.terminationDate() != null && line.terminationDate().getYear() < budgetYear) {
                throw ScenarioValidation.invalid("lines", "Snapshot employee is duplicated or outside the budget year.");
            }
        }
    }
}
