package com.abacus.budget.application.port.out;

import com.abacus.budget.domain.CostSettings;
import java.util.Optional;

public interface CostSettingsRepository {

    Optional<CostSettings> findCurrent();

    CostSettings save(CostSettings settings);
}
