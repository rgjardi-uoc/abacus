package com.abacus.scenario.application;

import com.abacus.scenario.application.port.in.ScenarioUseCase;
import com.abacus.scenario.application.port.out.BudgetClient;
import com.abacus.scenario.application.port.out.ScenarioRepository;
import com.abacus.scenario.application.port.out.WorkforceClient;
import com.abacus.scenario.domain.AdjustmentType;
import com.abacus.scenario.domain.BudgetSnapshot;
import com.abacus.scenario.domain.Scenario;
import com.abacus.scenario.domain.ScenarioAdjustment;
import com.abacus.scenario.domain.ScenarioCalculation;
import com.abacus.scenario.domain.ScenarioCalculator;
import com.abacus.scenario.domain.ScenarioError;
import com.abacus.scenario.domain.ScenarioException;
import com.abacus.scenario.domain.ScenarioValidation;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScenarioService implements ScenarioUseCase {
    private static final Logger LOGGER = LoggerFactory.getLogger(ScenarioService.class);
    private final ScenarioRepository scenarios;
    private final BudgetClient budgets;
    private final WorkforceClient workforce;
    private final ScenarioCalculator calculator;
    private final Clock clock;

    public ScenarioService(ScenarioRepository scenarios, BudgetClient budgets, WorkforceClient workforce,
            ScenarioCalculator calculator, Clock clock) {
        this.scenarios = scenarios;
        this.budgets = budgets;
        this.workforce = workforce;
        this.calculator = calculator;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ScenarioSummary> listScenarios() {
        return scenarios.findAll().stream().map(ScenarioSummary::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ScenarioDetails getScenario(Long id, String accessToken) {
        Scenario scenario = find(id);
        return ScenarioDetails.from(scenario, budgets.getSnapshot(scenario.budgetId(), accessToken));
    }

    @Override
    @Transactional
    public ScenarioDetails createScenario(Long budgetId, String name, String description, Long creatorId, String accessToken) {
        Scenario candidate = new Scenario(null, budgetId, name, description, creatorId,
                clock.instant().truncatedTo(ChronoUnit.MICROS), List.of());
        BudgetSnapshot budget = budgets.getSnapshot(budgetId, accessToken);
        Scenario saved = scenarios.save(candidate);
        LOGGER.info("Escenario {} creado sobre el presupuesto {}", saved.id(), budgetId);
        return ScenarioDetails.from(saved, budget);
    }

    @Override
    @Transactional
    public ScenarioDetails updateScenario(Long id, String name, String description, String accessToken) {
        Scenario previous = find(id);
        Scenario candidate = new Scenario(previous.id(), previous.budgetId(), name, description,
                previous.createdByUserId(), previous.createdAt(), previous.adjustments());
        BudgetSnapshot budget = budgets.getSnapshot(previous.budgetId(), accessToken);
        Scenario saved = scenarios.save(candidate);
        LOGGER.info("Datos del escenario {} actualizados", id);
        return ScenarioDetails.from(saved, budget);
    }

    @Override
    @Transactional
    public ScenarioDetails addAdjustment(Long id, AdjustmentInput input, String accessToken) {
        Scenario previous = find(id);
        BudgetSnapshot budget = budgets.getSnapshot(previous.budgetId(), accessToken);
        String departmentName = null;
        if (input.adjustmentType() == AdjustmentType.HIRE) {
            ScenarioValidation.positiveId("hireDepartmentId", input.hireDepartmentId());
            departmentName = workforce.getDepartmentName(input.hireDepartmentId(), accessToken);
        }
        List<ScenarioAdjustment> adjustments = new ArrayList<>(previous.adjustments());
        adjustments.add(input.toAdjustment(departmentName));
        calculator.calculate(budget, adjustments);
        Scenario saved = scenarios.save(withAdjustments(previous, adjustments));
        LOGGER.info("Nuevo ajuste añadido al escenario {}", id);
        return ScenarioDetails.from(saved, budget);
    }

    @Override
    @Transactional
    public void removeAdjustment(Long id, Long adjustmentId, String accessToken) {
        ScenarioValidation.positiveId("adjustmentId", adjustmentId);
        Scenario previous = find(id);
        List<ScenarioAdjustment> adjustments = new ArrayList<>(previous.adjustments());
        if (!adjustments.removeIf(adjustment -> adjustmentId.equals(adjustment.id()))) {
            throw new ScenarioException(ScenarioError.ADJUSTMENT_NOT_FOUND, "Adjustment was not found in this scenario.");
        }
        BudgetSnapshot budget = budgets.getSnapshot(previous.budgetId(), accessToken);
        calculator.calculate(budget, adjustments);
        scenarios.save(withAdjustments(previous, adjustments));
        LOGGER.info("Ajuste {} eliminado del escenario {}", adjustmentId, id);
    }

    @Override
    @Transactional(readOnly = true)
    public ScenarioCalculation calculate(Long id, String accessToken) {
        Scenario scenario = find(id);
        return calculator.calculate(budgets.getSnapshot(scenario.budgetId(), accessToken), scenario.adjustments());
    }

    private Scenario find(Long id) {
        ScenarioValidation.positiveId("id", id);
        return scenarios.findById(id).orElseThrow(() -> new ScenarioException(ScenarioError.SCENARIO_NOT_FOUND,
                "Scenario was not found."));
    }

    private Scenario withAdjustments(Scenario scenario, List<ScenarioAdjustment> adjustments) {
        return new Scenario(scenario.id(), scenario.budgetId(), scenario.name(), scenario.description(),
                scenario.createdByUserId(), scenario.createdAt(), adjustments);
    }
}
