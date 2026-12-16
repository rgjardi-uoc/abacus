package com.abacus.scenario.domain;

import java.math.BigDecimal;
import java.util.List;

public record ScenarioCalculation(int budgetYear, BigDecimal employerContributionPercentage,
        BigDecimal baseAnnualCost, BigDecimal totalAnnualCost, BigDecimal difference, BigDecimal annualCostLimit,
        BigDecimal margin, List<BigDecimal> monthlyCosts, List<DepartmentCost> departments) { }
