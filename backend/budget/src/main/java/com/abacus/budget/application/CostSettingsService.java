package com.abacus.budget.application;

import com.abacus.budget.application.port.in.CostSettingsUseCase;
import com.abacus.budget.application.port.out.CostSettingsRepository;
import com.abacus.budget.domain.BudgetError;
import com.abacus.budget.domain.BudgetException;
import com.abacus.budget.domain.BudgetValidation;
import com.abacus.budget.domain.CostSettings;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CostSettingsService implements CostSettingsUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(CostSettingsService.class);

    private final CostSettingsRepository settings;
    private final Clock clock;

    public CostSettingsService(CostSettingsRepository settings, Clock clock) {
        this.settings = settings;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public CostSettings getCurrent() {
        return settings.findCurrent().orElseThrow(() -> new BudgetException(BudgetError.COST_SETTINGS_NOT_CONFIGURED,
                "Employer contribution settings have not been configured."));
    }

    @Override
    @Transactional
    public CostSettings update(BigDecimal employerContributionPercentage) {
        BigDecimal percentage = BudgetValidation.percentage("employerContributionPercentage",
                employerContributionPercentage);
        CostSettings existing = getCurrent();
        CostSettings updated = settings.save(new CostSettings(existing.id(), percentage,
                clock.instant().truncatedTo(ChronoUnit.MICROS)));
        LOGGER.info("Porcentaje de cotización empresarial actualizado al {} %", percentage);
        return updated;
    }
}
