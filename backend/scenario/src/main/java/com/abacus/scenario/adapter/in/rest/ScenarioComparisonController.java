package com.abacus.scenario.adapter.in.rest;

import com.abacus.scenario.application.ScenarioComparison;
import com.abacus.scenario.application.port.in.CompareScenariosUseCase;
import java.util.List;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scenarios/compare")
public class ScenarioComparisonController {
    private final CompareScenariosUseCase comparisons;

    public ScenarioComparisonController(CompareScenariosUseCase comparisons) { this.comparisons = comparisons; }

    @PostMapping
    public ScenarioComparison compare(@RequestBody CompareScenariosRequest request,
            BearerTokenAuthentication authentication) {
        return comparisons.compare(request.budgetId(), request.scenarioIds(), authentication.getToken().getTokenValue());
    }

    public record CompareScenariosRequest(Long budgetId, List<Long> scenarioIds) { }
}
