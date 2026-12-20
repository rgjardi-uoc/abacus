package com.abacus.scenario.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.abacus.scenario.application.port.out.BudgetClient;
import com.abacus.scenario.application.port.out.ScenarioRepository;
import com.abacus.scenario.domain.AdjustmentType;
import com.abacus.scenario.domain.BudgetSnapshot;
import com.abacus.scenario.domain.Scenario;
import com.abacus.scenario.domain.ScenarioAdjustment;
import com.abacus.scenario.domain.ScenarioCalculator;
import com.abacus.scenario.domain.ScenarioError;
import com.abacus.scenario.domain.ScenarioException;
import com.abacus.scenario.domain.SnapshotEmployee;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ScenarioComparisonServiceTest {
    private static final String TOKEN = "caller-token";

    @Mock
    ScenarioRepository scenarios;
    @Mock
    BudgetClient budgets;

    private ScenarioComparisonService service;

    @BeforeEach
    void setUp() {
        service = new ScenarioComparisonService(scenarios, budgets, new ScenarioCalculator());
    }

    @ParameterizedTest
    @NullAndEmptySource
    void anOmittedOrEmptySelectionReturnsOnlyTheFrozenReference(List<Long> identifiers) {
        stubReference();

        ScenarioComparison result = service.compare(1L, identifiers, TOKEN);

        assertThat(result.alternatives()).isEmpty();
        assertThat(result.reference().id()).isEqualTo(1L);
        assertThat(result.reference().description()).isEqualTo("Presupuesto inicial");
        assertThat(result.reference().totalAnnualCost()).isEqualByComparingTo("41600.00");
        assertThat(result.reference().margin()).isEqualByComparingTo("8400.00");
        verifyNoInteractions(scenarios);
        verify(budgets).getSnapshot(1L, TOKEN);
    }

    @Test
    void comparesBudgetsFromTheSameYearWithTheirOwnContributionAndLimit() {
        stubReference();
        when(budgets.getSnapshot(2L, TOKEN)).thenReturn(budget(2L, 2028, "35", "43000", "43200"));
        Scenario first = scenario(10L, 1L, List.of(increase("2028-01-01", "3")));
        Scenario second = scenario(20L, 2L, List.of());
        when(scenarios.findById(10L)).thenReturn(Optional.of(first));
        when(scenarios.findById(20L)).thenReturn(Optional.of(second));

        ScenarioComparison result = service.compare(1L, List.of(10L, 20L), TOKEN);

        assertThat(result.alternatives()).extracting(ComparedScenario::id).containsExactly(10L, 20L);
        ComparedScenario increased = result.alternatives().get(0);
        assertThat(increased.totalAnnualCost()).isEqualByComparingTo("42770.00");
        assertThat(increased.difference()).isEqualByComparingTo("1170.00");
        assertThat(increased.margin()).isEqualByComparingTo("7230.00");
        assertThat(increased.error()).isNull();
        ComparedScenario otherBudget = result.alternatives().get(1);
        assertThat(otherBudget.budgetId()).isEqualTo(2L);
        assertThat(otherBudget.budget().description()).isEqualTo("Otra previsión");
        assertThat(otherBudget.budget().appliedEmployerContributionPercentage()).isEqualByComparingTo("35");
        assertThat(otherBudget.budget().annualCostLimit()).isEqualByComparingTo("43000");
        assertThat(otherBudget.totalAnnualCost()).isEqualByComparingTo("43200.00");
        assertThat(otherBudget.difference()).isEqualByComparingTo("1600.00");
        assertThat(otherBudget.margin()).isEqualByComparingTo("-200.00");
        assertThat(first.adjustments()).hasSize(1);
        assertThat(second.adjustments()).isEmpty();
        verify(budgets).getSnapshot(1L, TOKEN);
        verify(budgets).getSnapshot(2L, TOKEN);
        verify(scenarios, never()).save(any());
    }

    @Test
    void aZeroCostReferenceCanBeComparedWithoutPercentageDivision() {
        BudgetSnapshot reference = new BudgetSnapshot(1L, 2028, new BigDecimal("100"), new BigDecimal("30"),
                BigDecimal.ZERO, List.of(employee("0", "0")), null);
        when(budgets.getSnapshot(1L, TOKEN)).thenReturn(reference);
        when(budgets.getSnapshot(2L, TOKEN)).thenReturn(budget(2L, 2028, "35", "45000", "43200"));
        when(scenarios.findById(20L)).thenReturn(Optional.of(scenario(20L, 2L, List.of())));

        ComparedScenario result = service.compare(1L, List.of(20L), TOKEN).alternatives().get(0);

        assertThat(result.totalAnnualCost()).isEqualByComparingTo("43200.00");
        assertThat(result.difference()).isEqualByComparingTo("43200.00");
        assertThat(result.margin()).isEqualByComparingTo("1800.00");
    }

    @Test
    void duplicateSelectionsKeepTheirFirstPositionAndShareOneSnapshotReadPerBudget() {
        stubReference();
        when(budgets.getSnapshot(2L, TOKEN)).thenReturn(budget(2L, 2028, "35", "45000", "43200"));
        when(scenarios.findById(20L)).thenReturn(Optional.of(scenario(20L, 2L, List.of())));
        when(scenarios.findById(30L)).thenReturn(Optional.of(scenario(30L, 2L, List.of())));

        ScenarioComparison result = service.compare(1L, List.of(30L, 20L, 30L, 20L), TOKEN);

        assertThat(result.alternatives()).extracting(ComparedScenario::id).containsExactly(30L, 20L);
        verify(scenarios).findById(20L);
        verify(scenarios).findById(30L);
        verify(budgets).getSnapshot(2L, TOKEN);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0, -1})
    void rejectsInvalidReferenceIdentifiersBeforeContactingOtherServices(Long id) {
        assertInvalid("budgetId", () -> service.compare(id, List.of(), TOKEN));
        verifyNoInteractions(budgets, scenarios);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0, -1})
    void rejectsInvalidScenarioIdentifiersBeforeContactingOtherServices(Long id) {
        assertInvalid("scenarioIds", () -> service.compare(1L, Arrays.asList(10L, id), TOKEN));
        verifyNoInteractions(budgets, scenarios);
    }

    @Test
    void rejectsASelectionFromAnotherBudgetYear() {
        stubReference();
        when(budgets.getSnapshot(2L, TOKEN)).thenReturn(budget(2L, 2029, "30", "50000", "41600"));
        when(scenarios.findById(20L)).thenReturn(Optional.of(scenario(20L, 2L, List.of())));

        assertInvalid("scenarioIds", () -> service.compare(1L, List.of(20L), TOKEN));

        verify(scenarios, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = ScenarioError.class, names = {"BUDGET_NOT_FOUND", "BUDGET_UNAVAILABLE", "UNAUTHORIZED", "FORBIDDEN"})
    void aReferenceFailureAbortsTheComparison(ScenarioError code) {
        ScenarioException failure = new ScenarioException(code, "The reference budget could not be read.");
        when(budgets.getSnapshot(1L, TOKEN)).thenThrow(failure);

        assertThatThrownBy(() -> service.compare(1L, List.of(10L), TOKEN)).isSameAs(failure);

        verifyNoInteractions(scenarios);
    }

    @Test
    void aMissingScenarioDoesNotHideTheOtherResults() {
        stubReference();
        when(scenarios.findById(99L)).thenReturn(Optional.empty());
        when(scenarios.findById(10L)).thenReturn(Optional.of(scenario(10L, 1L, List.of())));

        ScenarioComparison result = service.compare(1L, List.of(99L, 10L), TOKEN);

        ComparedScenario missing = result.alternatives().get(0);
        assertThat(missing.id()).isEqualTo(99L);
        assertThat(missing.name()).isNull();
        assertThat(missing.budget()).isNull();
        assertThat(missing.totalAnnualCost()).isNull();
        assertThat(missing.error().code()).isEqualTo("SCENARIO_NOT_FOUND");
        assertThat(result.alternatives().get(1).totalAnnualCost()).isEqualByComparingTo("41600.00");
    }

    @ParameterizedTest
    @EnumSource(value = ScenarioError.class, names = {"BUDGET_NOT_FOUND", "BUDGET_UNAVAILABLE"})
    void aScenarioWhoseBudgetCannotBeReadHasAnIndividualError(ScenarioError code) {
        stubReference();
        when(scenarios.findById(20L)).thenReturn(Optional.of(scenario(20L, 2L, List.of())));
        when(budgets.getSnapshot(2L, TOKEN)).thenThrow(new ScenarioException(code, "The budget could not be read."));
        when(scenarios.findById(10L)).thenReturn(Optional.of(scenario(10L, 1L, List.of())));

        ScenarioComparison result = service.compare(1L, List.of(20L, 10L), TOKEN);

        ComparedScenario failed = result.alternatives().get(0);
        assertThat(failed.name()).isEqualTo("Escenario 20");
        assertThat(failed.budgetId()).isEqualTo(2L);
        assertThat(failed.budget()).isNull();
        assertThat(failed.difference()).isNull();
        assertThat(failed.margin()).isNull();
        assertThat(failed.error().code()).isEqualTo(code.name());
        assertThat(result.alternatives().get(1).error()).isNull();
    }

    @Test
    void anInvalidAdjustmentRetainsItsBudgetAndDoesNotHideAValidAlternative() {
        stubReference();
        when(scenarios.findById(20L)).thenReturn(Optional.of(scenario(20L, 1L,
                List.of(increase("2029-01-01", "3")))));
        when(scenarios.findById(10L)).thenReturn(Optional.of(scenario(10L, 1L, List.of())));

        ScenarioComparison result = service.compare(1L, List.of(20L, 10L), TOKEN);

        ComparedScenario invalid = result.alternatives().get(0);
        assertThat(invalid.budget().id()).isEqualTo(1L);
        assertThat(invalid.error().code()).isEqualTo("VALIDATION_ERROR");
        assertThat(invalid.totalAnnualCost()).isNull();
        assertThat(result.alternatives().get(1).difference()).isEqualByComparingTo("0.00");
    }

    @Test
    void aScenarioWithInvalidStoredDataDoesNotHideTheOtherResults() {
        stubReference();
        when(scenarios.findById(20L)).thenThrow(new ScenarioException(ScenarioError.VALIDATION_ERROR,
                "Stored adjustment data is invalid."));
        when(scenarios.findById(10L)).thenReturn(Optional.of(scenario(10L, 1L, List.of())));

        ScenarioComparison result = service.compare(1L, List.of(20L, 10L), TOKEN);

        assertThat(result.alternatives().get(0).id()).isEqualTo(20L);
        assertThat(result.alternatives().get(0).error().code()).isEqualTo("VALIDATION_ERROR");
        assertThat(result.alternatives().get(1).totalAnnualCost()).isEqualByComparingTo("41600.00");
    }

    @ParameterizedTest
    @EnumSource(value = ScenarioError.class, names = {"UNAUTHORIZED", "FORBIDDEN"})
    void lostAuthorizationWhileReadingAnAlternativeIsNotTreatedAsAPartialResult(ScenarioError code) {
        stubReference();
        when(scenarios.findById(20L)).thenReturn(Optional.of(scenario(20L, 2L, List.of())));
        ScenarioException failure = new ScenarioException(code, "Access to this budget is denied.");
        when(budgets.getSnapshot(2L, TOKEN)).thenThrow(failure);

        assertThatThrownBy(() -> service.compare(1L, List.of(20L), TOKEN)).isSameAs(failure);
    }

    @Test
    void unexpectedFailuresAreNotMaskedAsCalculationErrors() {
        stubReference();
        when(scenarios.findById(20L)).thenReturn(Optional.of(scenario(20L, 2L, List.of())));
        IllegalStateException failure = new IllegalStateException("Unexpected client failure");
        when(budgets.getSnapshot(2L, TOKEN)).thenThrow(failure);

        assertThatThrownBy(() -> service.compare(1L, List.of(20L), TOKEN)).isSameAs(failure);
    }

    private void stubReference() {
        when(budgets.getSnapshot(1L, TOKEN)).thenReturn(budget(1L, 2028, "30", "50000", "41600"));
    }

    private static BudgetSnapshot budget(Long id, int year, String contribution, String limit, String cost) {
        return new BudgetSnapshot(id, year, new BigDecimal(limit), new BigDecimal(contribution), new BigDecimal(cost),
                List.of(employee("30000", "2000")), id.equals(1L) ? "Presupuesto inicial" : "Otra previsión");
    }

    private static SnapshotEmployee employee(String salary, String supplements) {
        return new SnapshotEmployee(1L, "Ana Ruiz", 7L, "Tecnología", new BigDecimal(salary), new BigDecimal(supplements),
                new BigDecimal("100"), LocalDate.of(2020, 1, 1), null);
    }

    private static Scenario scenario(Long id, Long budgetId, List<ScenarioAdjustment> adjustments) {
        return new Scenario(id, budgetId, "Escenario " + id, null, 1L,
                Instant.parse("2026-12-17T10:00:00Z"), adjustments);
    }

    private static ScenarioAdjustment increase(String date, String percentage) {
        return new ScenarioAdjustment(1L, AdjustmentType.SALARY_INCREASE, LocalDate.parse(date), null,
                new BigDecimal(percentage), null, null, null, null, null, null, null, null);
    }

    private static void assertInvalid(String field, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(ScenarioException.class, exception -> {
            assertThat(exception.code()).isEqualTo(ScenarioError.VALIDATION_ERROR);
            assertThat(exception.fieldErrors()).containsOnlyKeys(field);
        });
    }
}
