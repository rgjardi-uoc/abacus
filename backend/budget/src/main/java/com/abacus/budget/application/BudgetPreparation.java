package com.abacus.budget.application;

import java.math.BigDecimal;

public record BudgetPreparation(int currentYear, BigDecimal employerContributionPercentage) {
}
