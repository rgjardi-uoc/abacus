package com.abacus.scenario.application.port.in;

import com.abacus.scenario.application.AdjustmentInput;
import com.abacus.scenario.application.ScenarioDetails;
import com.abacus.scenario.application.ScenarioSummary;
import com.abacus.scenario.domain.ScenarioCalculation;
import java.util.List;

public interface ScenarioUseCase {
    List<ScenarioSummary> listScenarios();
    ScenarioDetails getScenario(Long id, String accessToken);
    ScenarioDetails createScenario(Long budgetId, String name, String description, Long creatorId, String accessToken);
    ScenarioDetails updateScenario(Long id, String name, String description, String accessToken);
    ScenarioDetails addAdjustment(Long id, AdjustmentInput input, String accessToken);
    void removeAdjustment(Long id, Long adjustmentId, String accessToken);
    ScenarioCalculation calculate(Long id, String accessToken);
}
