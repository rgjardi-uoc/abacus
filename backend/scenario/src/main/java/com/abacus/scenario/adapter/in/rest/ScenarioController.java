package com.abacus.scenario.adapter.in.rest;

import com.abacus.scenario.application.AdjustmentInput;
import com.abacus.scenario.application.ScenarioDetails;
import com.abacus.scenario.application.ScenarioSummary;
import com.abacus.scenario.application.port.in.ScenarioUseCase;
import com.abacus.scenario.domain.ScenarioCalculation;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scenarios")
public class ScenarioController {
    private final ScenarioUseCase scenarios;

    public ScenarioController(ScenarioUseCase scenarios) { this.scenarios = scenarios; }

    @GetMapping
    public List<ScenarioSummary> listScenarios() { return scenarios.listScenarios(); }

    @PostMapping
    public ResponseEntity<ScenarioDetails> createScenario(@RequestBody CreateScenarioRequest request,
            BearerTokenAuthentication authentication) {
        Long creatorId = ((Number) authentication.getTokenAttributes().get("userId")).longValue();
        ScenarioDetails detail = scenarios.createScenario(request.budgetId(), request.name(), request.description(),
                creatorId, authentication.getToken().getTokenValue());
        return ResponseEntity.created(URI.create("/api/scenarios/" + detail.id())).body(detail);
    }

    @GetMapping("/{id}")
    public ScenarioDetails getScenario(@PathVariable Long id, BearerTokenAuthentication authentication) {
        return scenarios.getScenario(id, authentication.getToken().getTokenValue());
    }

    @PutMapping("/{id}")
    public ScenarioDetails updateScenario(@PathVariable Long id, @RequestBody UpdateScenarioRequest request,
            BearerTokenAuthentication authentication) {
        return scenarios.updateScenario(id, request.name(), request.description(), authentication.getToken().getTokenValue());
    }

    @PostMapping("/{id}/adjustments")
    public ResponseEntity<ScenarioDetails> addAdjustment(@PathVariable Long id, @RequestBody AdjustmentInput request,
            BearerTokenAuthentication authentication) {
        ScenarioDetails detail = scenarios.addAdjustment(id, request, authentication.getToken().getTokenValue());
        Long adjustmentId = detail.adjustments().stream().map(adjustment -> adjustment.id()).max(Long::compareTo).orElseThrow();
        return ResponseEntity.created(URI.create("/api/scenarios/" + id + "/adjustments/" + adjustmentId)).body(detail);
    }

    @DeleteMapping("/{id}/adjustments/{adjustmentId}")
    public ResponseEntity<Void> removeAdjustment(@PathVariable Long id, @PathVariable Long adjustmentId,
            BearerTokenAuthentication authentication) {
        scenarios.removeAdjustment(id, adjustmentId, authentication.getToken().getTokenValue());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/calculate")
    public ScenarioCalculation calculate(@PathVariable Long id, BearerTokenAuthentication authentication) {
        return scenarios.calculate(id, authentication.getToken().getTokenValue());
    }

    public record CreateScenarioRequest(Long budgetId, String name, String description) { }
    public record UpdateScenarioRequest(String name, String description) { }
}
