package com.abacus.budget.application.port.in;

import com.abacus.budget.domain.CostSettings;
import java.math.BigDecimal;

public interface CostSettingsUseCase {

    CostSettings getCurrent();

    CostSettings update(BigDecimal employerContributionPercentage);
}
