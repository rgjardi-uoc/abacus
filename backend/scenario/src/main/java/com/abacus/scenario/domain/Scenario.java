package com.abacus.scenario.domain;

import java.time.Instant;
import java.util.List;

public record Scenario(Long id, Long budgetId, String name, String description, Long createdByUserId,
                       Instant createdAt, List<ScenarioAdjustment> adjustments) {
    public Scenario {
        ScenarioValidation.positiveId("budgetId", budgetId);
        name = ScenarioValidation.text("name", name, 150);
        description = description == null || description.isBlank() ? null : description.strip();
        ScenarioValidation.positiveId("createdByUserId", createdByUserId);
        adjustments = List.copyOf(adjustments);
    }
}
