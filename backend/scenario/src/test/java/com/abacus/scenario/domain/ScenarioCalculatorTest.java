package com.abacus.scenario.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScenarioCalculatorTest {
    private final ScenarioCalculator calculator = new ScenarioCalculator();

    @Test
    void unchangedScenarioReproducesTheBudgetAndReconcilesEveryMonth() {
        ScenarioCalculation result = calculator.calculate(budget(2027), List.of());
        assertThat(result.totalAnnualCost()).isEqualByComparingTo("41600.00");
        assertThat(result.difference()).isEqualByComparingTo("0.00");
        assertThat(result.monthlyCosts().subList(0, 8)).allSatisfy(cost -> assertThat(cost).isEqualByComparingTo("3466.67"));
        assertThat(result.monthlyCosts().subList(8, 12)).allSatisfy(cost -> assertThat(cost).isEqualByComparingTo("3466.66"));
        assertReconciled(result);
    }

    @Test
    void pecAcceptanceExampleOnlyIncreasesBaseSalary() {
        ScenarioCalculation result = calculator.calculate(budget(2027), List.of(increase("2027-01-01", "3")));
        assertThat(result.totalAnnualCost()).isEqualByComparingTo("42770.00");
        assertThat(result.difference()).isEqualByComparingTo("1170.00");
        assertThat(result.margin()).isEqualByComparingTo("72230.00");
        assertReconciled(result);
    }

    @Test
    void salaryIncreaseStartsOnItsEffectiveDayWithinTheMonth() {
        ScenarioCalculation result = calculator.calculate(budget(2027), List.of(increase("2027-01-16", "10")));
        assertThat(result.totalAnnualCost()).isEqualByComparingTo("45342.74");
        assertThat(result.monthlyCosts().get(0)).isEqualByComparingTo("3634.41");
        assertReconciled(result);
    }

    @Test
    void salaryAndWorkloadChangesCanShareADate() {
        ScenarioCalculation result = calculator.calculate(budget(2027), List.of(
                workload("2027-07-01", "50"), increase("2027-07-01", "3")));
        assertThat(result.totalAnnualCost()).isEqualByComparingTo("31492.50");
        assertReconciled(result);
    }

    @Test
    void leapFebruaryCountsTerminationDayAndEachWorkingCondition() {
        ScenarioCalculation result = calculator.calculate(budget(2028), List.of(
                termination("2028-02-15"), workload("2028-02-10", "50"), increase("2028-02-10", "3")));
        assertThat(result.totalAnnualCost()).isEqualByComparingTo("4911.24");
        assertThat(result.monthlyCosts().subList(2, 12)).allSatisfy(cost -> assertThat(cost).isZero());
        assertReconciled(result);
    }

    @Test
    void generalIncreaseDoesNotApplyToSimulatedHires() {
        ScenarioCalculation result = calculator.calculate(budget(2027), List.of(
                increase("2027-01-01", "10"), hire("2027-01-01", 20L, "Área nueva", "24000")));
        assertThat(result.totalAnnualCost()).isEqualByComparingTo("76700.00");
        assertThat(result.departments()).hasSize(2);
        assertThat(result.departments().get(1).totalAnnualCost()).isEqualByComparingTo("31200.00");
        assertReconciled(result);
    }

    @Test
    void hiringOnLastDayOnlyCostsOneDay() {
        ScenarioCalculation result = calculator.calculate(budget(2027), List.of(hire("2027-12-31", 20L, "Área nueva", "24000")));
        assertThat(result.difference()).isEqualByComparingTo("83.87");
        assertReconciled(result);
    }

    @Test
    void annualRoundingHappensOncePerEmployeeAcrossAllAdjustments() {
        SnapshotEmployee employee = employee("0.05", "0", "100", "2020-01-01", null);
        BudgetSnapshot budget = new BudgetSnapshot(1L, 2027, money("100"), money("0"), money("0.05"), List.of(employee), null);
        ScenarioCalculation result = calculator.calculate(budget, List.of(workload("2027-07-01", "50")));
        assertThat(result.totalAnnualCost()).isEqualByComparingTo("0.04");
        assertThat(result.monthlyCosts().subList(0, 4)).allSatisfy(cost -> assertThat(cost).isEqualByComparingTo("0.01"));
        assertThat(result.monthlyCosts().subList(4, 12)).allSatisfy(cost -> assertThat(cost).isZero());
        assertReconciled(result);
    }

    @Test
    void futureBaseEmployeeReceivesTheGeneralSalaryConditionWhenStarting() {
        SnapshotEmployee employee = employee("30000", "2000", "100", "2027-07-01", null);
        BudgetSnapshot budget = new BudgetSnapshot(1L, 2027, money("100000"), money("30"), money("20800"), List.of(employee), null);
        ScenarioCalculation result = calculator.calculate(budget, List.of(increase("2027-01-01", "3")));
        assertThat(result.totalAnnualCost()).isEqualByComparingTo("21385.00");
        assertReconciled(result);
    }

    @Test
    void changingWorkloadToZeroDoesNotCauseNegativeMonthlyRounding() {
        ScenarioCalculation result = calculator.calculate(budget(2027), List.of(workload("2027-01-02", "0")));
        assertThat(result.totalAnnualCost()).isEqualByComparingTo("111.83");
        assertThat(result.monthlyCosts().subList(1, 12)).allSatisfy(cost -> assertThat(cost).isZero());
        assertReconciled(result);
    }

    @Test
    void supportsTheHighestValidBudgetYearWithoutAdvancingPastItsLastDay() {
        assertThat(calculator.calculate(budget(999999999), List.of()).totalAnnualCost()).isEqualByComparingTo("41600.00");
    }

    @Test
    void rejectsAnotherSalaryIncreaseEvenWithADifferentDate() {
        assertCode(ScenarioError.SALARY_INCREASE_EXISTS, List.of(increase("2027-01-01", "3"), increase("2027-07-01", "5")));
    }

    @Test
    void rejectsDifferentIndividualChangesForTheSameEmployeeAndDate() {
        assertCode(ScenarioError.ADJUSTMENT_CONFLICT, List.of(termination("2027-07-01"), workload("2027-07-01", "50")));
    }

    @Test
    void rejectsMultipleTerminationsEvenWithDifferentDates() {
        assertCode(ScenarioError.ADJUSTMENT_CONFLICT, List.of(termination("2027-07-01"), termination("2027-08-01")));
    }

    @Test
    void rejectsChangesAfterSimulatedTerminationRegardlessOfInsertionOrder() {
        assertCode(ScenarioError.EMPLOYEE_NOT_ACTIVE, List.of(workload("2027-08-01", "50"), termination("2027-07-01")));
        assertCode(ScenarioError.EMPLOYEE_NOT_ACTIVE, List.of(termination("2027-07-01"), workload("2027-08-01", "50")));
    }

    @Test
    void rejectsAnEmployeeOutsideTheBudget() {
        ScenarioAdjustment unknown = new ScenarioAdjustment(null, AdjustmentType.TERMINATION, LocalDate.parse("2027-07-01"),
                999L, null, null, null, null, null, null, null, null, null);
        assertCode(ScenarioError.EMPLOYEE_NOT_IN_BUDGET, List.of(unknown));
    }

    @Test
    void rejectsDatesOutsideTheBudgetYear() {
        assertCode(ScenarioError.VALIDATION_ERROR, List.of(increase("2028-01-01", "3")));
    }

    @Test
    void rejectsChangesBeforeHireOrAfterTheFrozenTermination() {
        SnapshotEmployee employee = employee("30000", "2000", "100", "2027-03-01", "2027-10-31");
        BudgetSnapshot budget = new BudgetSnapshot(1L, 2027, money("100000"), money("30"), money("27733.33"), List.of(employee), null);
        assertThatThrownBy(() -> calculator.calculate(budget, List.of(workload("2027-02-01", "50"))))
                .isInstanceOfSatisfying(ScenarioException.class, error -> assertThat(error.code()).isEqualTo(ScenarioError.EMPLOYEE_NOT_ACTIVE));
        assertThatThrownBy(() -> calculator.calculate(budget, List.of(termination("2027-11-01"))))
                .isInstanceOfSatisfying(ScenarioException.class, error -> assertThat(error.code()).isEqualTo(ScenarioError.EMPLOYEE_NOT_ACTIVE));
    }

    @Test
    void allowsSeveralWorkloadChangesOnDifferentDatesAndUsesChronologicalOrder() {
        ScenarioCalculation result = calculator.calculate(budget(2027), List.of(workload("2027-10-01", "100"), workload("2027-07-01", "50")));
        assertThat(result.totalAnnualCost()).isEqualByComparingTo("36400.00");
        assertReconciled(result);
    }

    private void assertCode(ScenarioError code, List<ScenarioAdjustment> adjustments) {
        assertThatThrownBy(() -> calculator.calculate(budget(2027), adjustments))
                .isInstanceOfSatisfying(ScenarioException.class, error -> assertThat(error.code()).isEqualTo(code));
    }

    private void assertReconciled(ScenarioCalculation calculation) {
        assertThat(calculation.monthlyCosts()).hasSize(12).allSatisfy(cost -> assertThat(cost).isNotNegative());
        assertThat(calculation.monthlyCosts().stream().reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(calculation.totalAnnualCost());
        assertThat(calculation.departments().stream().map(DepartmentCost::totalAnnualCost).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(calculation.totalAnnualCost());
        for (int month = 0; month < 12; month++) {
            int index = month;
            assertThat(calculation.departments().stream().map(department -> department.monthlyCosts().get(index))
                    .reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo(calculation.monthlyCosts().get(month));
        }
    }

    private BudgetSnapshot budget(int year) {
        return new BudgetSnapshot(1L, year, money("115000"), money("30"), money("41600"),
                List.of(employee("30000", "2000", "100", "2020-01-01", null)), null);
    }

    private SnapshotEmployee employee(String salary, String supplements, String workload, String hire, String termination) {
        return new SnapshotEmployee(1L, "Marta García", 10L, "Tecnología", money(salary), money(supplements), money(workload),
                LocalDate.parse(hire), termination == null ? null : LocalDate.parse(termination));
    }

    private ScenarioAdjustment increase(String date, String percentage) {
        return new ScenarioAdjustment(null, AdjustmentType.SALARY_INCREASE, LocalDate.parse(date), null, money(percentage),
                null, null, null, null, null, null, null, null);
    }

    private ScenarioAdjustment workload(String date, String percentage) {
        return new ScenarioAdjustment(null, AdjustmentType.WORKLOAD_CHANGE, LocalDate.parse(date), 1L, null, money(percentage),
                null, null, null, null, null, null, null);
    }

    private ScenarioAdjustment termination(String date) {
        return new ScenarioAdjustment(null, AdjustmentType.TERMINATION, LocalDate.parse(date), 1L, null, null,
                null, null, null, null, null, null, null);
    }

    private ScenarioAdjustment hire(String date, Long departmentId, String name, String salary) {
        return new ScenarioAdjustment(null, AdjustmentType.HIRE, LocalDate.parse(date), null, null, null,
                "Ana Ruiz", "Analista", departmentId, name, money(salary), money("0"), money("100"));
    }

    private BigDecimal money(String amount) { return new BigDecimal(amount); }
}
