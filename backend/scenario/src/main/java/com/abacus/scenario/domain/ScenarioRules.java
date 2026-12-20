package com.abacus.scenario.domain;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ScenarioRules {
    private ScenarioRules() { }

    public static void validate(BudgetSnapshot budget, List<ScenarioAdjustment> adjustments) {
        Map<Long, SnapshotEmployee> employees = new HashMap<>();
        budget.lines().forEach(employee -> employees.put(employee.sourceEmployeeId(), employee));
        Map<Long, LocalDate> terminations = new HashMap<>();
        Map<Long, Set<LocalDate>> individualDates = new HashMap<>();
        boolean salaryIncrease = false;
        for (ScenarioAdjustment adjustment : adjustments) {
            if (adjustment.effectiveDate().getYear() != budget.budgetYear()) {
                throw ScenarioValidation.invalid("effectiveDate", "Effective date must be within the budget year.");
            }
            if (adjustment.adjustmentType() == AdjustmentType.SALARY_INCREASE) {
                if (salaryIncrease) throw new ScenarioException(ScenarioError.SALARY_INCREASE_EXISTS,
                        "Only one salary increase is allowed per scenario and budget year.");
                salaryIncrease = true;
            }
            if (adjustment.sourceEmployeeId() == null) continue;
            SnapshotEmployee employee = employees.get(adjustment.sourceEmployeeId());
            if (employee == null) throw new ScenarioException(ScenarioError.EMPLOYEE_NOT_IN_BUDGET,
                    "Employee does not belong to the base budget.");
            if (!individualDates.computeIfAbsent(employee.sourceEmployeeId(), key -> new HashSet<>()).add(adjustment.effectiveDate())) {
                throw conflict();
            }
            if (adjustment.effectiveDate().isBefore(employee.hireDate())
                    || employee.terminationDate() != null && adjustment.effectiveDate().isAfter(employee.terminationDate())) {
                throw inactive();
            }
            if (adjustment.adjustmentType() == AdjustmentType.TERMINATION
                    && terminations.putIfAbsent(employee.sourceEmployeeId(), adjustment.effectiveDate()) != null) {
                throw conflict();
            }
        }
        for (ScenarioAdjustment adjustment : adjustments) {
            LocalDate termination = terminations.get(adjustment.sourceEmployeeId());
            if (termination != null && adjustment.effectiveDate().isAfter(termination)) throw inactive();
        }
    }

    private static ScenarioException inactive() {
        return new ScenarioException(ScenarioError.EMPLOYEE_NOT_ACTIVE, "Employee is not active on the effective date.");
    }

    private static ScenarioException conflict() {
        return new ScenarioException(ScenarioError.ADJUSTMENT_CONFLICT, "The adjustment conflicts with another employee adjustment.");
    }
}
