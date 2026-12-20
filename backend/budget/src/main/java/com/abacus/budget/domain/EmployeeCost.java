package com.abacus.budget.domain;

import java.math.BigDecimal;
import java.util.List;

public record EmployeeCost(Long employeeId, String employeeFullName, Long departmentId, String departmentName,
                           BigDecimal totalAnnualCost, List<BigDecimal> monthlyCosts) {

    public EmployeeCost {
        monthlyCosts = List.copyOf(monthlyCosts);
    }
}
