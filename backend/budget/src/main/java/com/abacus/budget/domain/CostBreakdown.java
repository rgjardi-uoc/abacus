package com.abacus.budget.domain;

import java.math.BigDecimal;
import java.util.List;

public record CostBreakdown(int budgetYear, BigDecimal employerContributionPercentage, BigDecimal totalAnnualCost,
                            List<BigDecimal> monthlyCosts, List<DepartmentCost> departments,
                            List<EmployeeCost> employees) {

    public CostBreakdown {
        monthlyCosts = List.copyOf(monthlyCosts);
        departments = List.copyOf(departments);
        employees = List.copyOf(employees);
    }
}
