package com.abacus.scenario.application;

import com.abacus.scenario.application.ComparedScenario.ComparisonError;
import com.abacus.scenario.application.port.in.CompareScenariosUseCase;
import com.abacus.scenario.application.port.out.BudgetClient;
import com.abacus.scenario.application.port.out.ScenarioRepository;
import com.abacus.scenario.domain.BudgetSnapshot;
import com.abacus.scenario.domain.Scenario;
import com.abacus.scenario.domain.ScenarioCalculation;
import com.abacus.scenario.domain.ScenarioCalculator;
import com.abacus.scenario.domain.ScenarioError;
import com.abacus.scenario.domain.ScenarioException;
import com.abacus.scenario.domain.ScenarioValidation;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScenarioComparisonService implements CompareScenariosUseCase {
    private final ScenarioRepository scenarios;
    private final BudgetClient budgets;
    private final ScenarioCalculator calculator;

    public ScenarioComparisonService(ScenarioRepository scenarios, BudgetClient budgets, ScenarioCalculator calculator) {
        this.scenarios = scenarios;
        this.budgets = budgets;
        this.calculator = calculator;
    }

    @Override
    @Transactional(readOnly = true)
    public ScenarioComparison compare(Long budgetId, List<Long> scenarioIds, String accessToken) {
        ScenarioValidation.positiveId("budgetId", budgetId);
        List<Long> identifiers = scenarioIds == null ? List.of() : scenarioIds.stream()
                .map(id -> ScenarioValidation.positiveId("scenarioIds", id)).distinct().toList();
        BudgetSnapshot reference = budgets.getSnapshot(budgetId, accessToken);
        Map<Long, BudgetSnapshot> snapshots = new HashMap<>();
        snapshots.put(budgetId, reference);
        List<ComparedScenario> alternatives = identifiers.stream()
                .map(id -> compareScenario(id, reference, snapshots, accessToken)).toList();
        return new ScenarioComparison(ComparisonBudget.from(reference), alternatives);
    }

    private ComparedScenario compareScenario(Long id, BudgetSnapshot reference, Map<Long, BudgetSnapshot> snapshots,
            String accessToken) {
        Scenario scenario = null;
        BudgetSnapshot budget;
        try {
            scenario = scenarios.findById(id).orElseThrow(() ->
                    new ScenarioException(ScenarioError.SCENARIO_NOT_FOUND, "Scenario was not found."));
            budget = snapshots.computeIfAbsent(scenario.budgetId(), key -> budgets.getSnapshot(key, accessToken));
        } catch (ScenarioException exception) {
            return failure(id, scenario, null, exception);
        }
        if (budget.budgetYear() != reference.budgetYear()) {
            throw ScenarioValidation.invalid("scenarioIds", "Scenarios must belong to the reference budget year.");
        }
        try {
            ScenarioCalculation calculation = calculator.calculate(budget, scenario.adjustments());
            return new ComparedScenario(id, scenario.name(), scenario.budgetId(), ComparisonBudget.from(budget),
                    calculation.totalAnnualCost(), calculation.totalAnnualCost().subtract(reference.totalAnnualCost()),
                    calculation.margin(), null);
        } catch (ScenarioException exception) {
            return failure(id, scenario, budget, exception);
        }
    }

    private static ComparedScenario failure(Long id, Scenario scenario, BudgetSnapshot budget, ScenarioException exception) {
        if (exception.code() == ScenarioError.UNAUTHORIZED || exception.code() == ScenarioError.FORBIDDEN) throw exception;
        return new ComparedScenario(id, scenario == null ? null : scenario.name(), scenario == null ? null : scenario.budgetId(),
                budget == null ? null : ComparisonBudget.from(budget), null, null, null,
                new ComparisonError(exception.code().name(), exception.getMessage()));
    }
}
