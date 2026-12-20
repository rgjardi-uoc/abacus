package com.abacus.scenario.application.port.out;

import com.abacus.scenario.domain.BudgetSnapshot;

public interface BudgetClient {
    BudgetSnapshot getSnapshot(Long budgetId, String accessToken);
}
