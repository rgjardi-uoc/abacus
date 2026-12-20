package com.abacus.budget.adapter.in.rest;

import com.abacus.budget.application.BudgetDetails;
import com.abacus.budget.domain.Budget;
import com.abacus.budget.domain.CostBreakdown;
import com.abacus.budget.domain.DepartmentCost;
import com.abacus.budget.domain.EmployeeCost;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record BudgetDetailView(Long id, int budgetYear, BigDecimal annualCostLimit,
                                BigDecimal appliedEmployerContributionPercentage, BigDecimal totalAnnualCost,
                                BigDecimal margin, Long createdByUserId, Instant createdAt, int employeeCount,
                                List<BigDecimal> monthlyCosts, List<DepartmentCost> departments,
                                List<EmployeeCost> employees, String description) {

    static BudgetDetailView from(BudgetDetails details) {
        Budget budget = details.budget();
        CostBreakdown costs = details.costs();
        return new BudgetDetailView(budget.id(), budget.budgetYear(), budget.annualCostLimit(),
                budget.appliedEmployerContributionPercentage(), budget.totalAnnualCost(), budget.margin(),
                budget.createdByUserId(), budget.createdAt(), budget.lines().size(), costs.monthlyCosts(),
                costs.departments(), costs.employees(), budget.description());
    }
}
