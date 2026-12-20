package com.abacus.scenario.application.port.in;

import com.abacus.scenario.application.ScenarioComparison;
import java.util.List;

public interface CompareScenariosUseCase {
    ScenarioComparison compare(Long budgetId, List<Long> scenarioIds, String accessToken);
}
