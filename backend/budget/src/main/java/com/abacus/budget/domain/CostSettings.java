package com.abacus.budget.domain;

import java.math.BigDecimal;
import java.time.Instant;

public record CostSettings(Long id, BigDecimal employerContributionPercentage, Instant updatedAt) {

    public CostSettings {
        employerContributionPercentage = BudgetValidation.percentage("employerContributionPercentage",
                employerContributionPercentage);
    }
}
