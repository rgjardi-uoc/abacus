package com.abacus.scenario.application;

import com.abacus.scenario.domain.Scenario;
import java.time.Instant;

public record ScenarioSummary(Long id, Long budgetId, String name, String description, int adjustmentCount,
                              Long createdByUserId, Instant createdAt) {
    public static ScenarioSummary from(Scenario scenario) {
        return new ScenarioSummary(scenario.id(), scenario.budgetId(), scenario.name(), scenario.description(),
                scenario.adjustments().size(), scenario.createdByUserId(), scenario.createdAt());
    }
}
