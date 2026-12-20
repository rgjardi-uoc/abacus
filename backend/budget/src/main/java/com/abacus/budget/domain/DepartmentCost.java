package com.abacus.budget.domain;

import java.math.BigDecimal;
import java.util.List;

public record DepartmentCost(Long departmentId, String departmentName, BigDecimal totalAnnualCost,
                             List<BigDecimal> monthlyCosts) {

    public DepartmentCost {
        monthlyCosts = List.copyOf(monthlyCosts);
    }
}
