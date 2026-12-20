package com.abacus.scenario.application;

import java.util.List;

public record ScenarioComparison(ComparisonBudget reference, List<ComparedScenario> alternatives) {
    public ScenarioComparison {
        alternatives = List.copyOf(alternatives);
    }
}
