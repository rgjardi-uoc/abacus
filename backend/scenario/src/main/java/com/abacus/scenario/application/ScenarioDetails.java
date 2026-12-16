package com.abacus.scenario.application;

import com.abacus.scenario.domain.BudgetSnapshot;
import com.abacus.scenario.domain.Scenario;
import com.abacus.scenario.domain.ScenarioAdjustment;
import java.time.Instant;
import java.util.List;

public record ScenarioDetails(Long id, Long budgetId, String name, String description, Long createdByUserId,
                              Instant createdAt, List<ScenarioAdjustment> adjustments, BudgetSnapshot baseBudget) {
    public static ScenarioDetails from(Scenario scenario, BudgetSnapshot budget) {
        return new ScenarioDetails(scenario.id(), scenario.budgetId(), scenario.name(), scenario.description(),
                scenario.createdByUserId(), scenario.createdAt(), scenario.adjustments(), budget);
    }
}
