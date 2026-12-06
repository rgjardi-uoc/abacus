package com.abacus.budget.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class CostCalculatorTest {

    private final CostCalculator calculator = new CostCalculator();

    @Test
    void fullTimeAnnualExampleReconcilesTheTwelveMonths() {
        CostBreakdown result = calculator.calculate(2027, amount("30"),
                List.of(line(1L, 10L, "30000", "2000", "100", date(2020, 1, 1), null)));

        assertThat(result.totalAnnualCost()).isEqualByComparingTo("41600.00");
        assertThat(result.monthlyCosts()).containsExactly(
                amount("3466.67"), amount("3466.67"), amount("3466.67"), amount("3466.67"),
                amount("3466.67"), amount("3466.67"), amount("3466.67"), amount("3466.67"),
                amount("3466.66"), amount("3466.66"), amount("3466.66"), amount("3466.66"));
        assertReconciled(result);
    }

    @Test
    void halfTimeAcceptanceExampleCostsTwentyThousandEightHundred() {
        CostBreakdown result = calculator.calculate(2027, amount("30"),
                List.of(line(1L, 10L, "30000", "2000", "50", date(2020, 1, 1), null)));

        assertThat(result.totalAnnualCost()).isEqualByComparingTo("20800.00");
        assertThat(result.monthlyCosts().subList(0, 4)).containsOnly(amount("1733.34"));
        assertThat(result.monthlyCosts().subList(4, 12)).containsOnly(amount("1733.33"));
        assertReconciled(result);
    }

    @Test
    void halfCentMonthsDistributeSixCentsWithoutNegativeAmounts() {
        CostBreakdown result = calculator.calculate(2027, BigDecimal.ZERO,
                List.of(line(1L, 10L, "0.06", "0", "100", date(2020, 1, 1), null)));

        assertThat(result.totalAnnualCost()).isEqualByComparingTo("0.06");
        assertThat(result.monthlyCosts().subList(0, 6)).containsOnly(amount("0.01"));
        assertThat(result.monthlyCosts().subList(6, 12)).containsOnly(amount("0.00"));
        assertReconciled(result);
    }

    @Test
    void annualHalfCentsRoundPerEmployeeBeforeAggregationAndBreakTiesFromJanuary() {
        CostBreakdown result = calculator.calculate(2027, BigDecimal.ZERO, List.of(
                line(1L, 10L, "0.01", "0", "50", date(2020, 1, 1), null),
                line(2L, 10L, "0.01", "0", "50", date(2020, 1, 1), null)));

        assertThat(result.employees()).allSatisfy(employee ->
                assertThat(employee.totalAnnualCost()).isEqualByComparingTo("0.01"));
        assertThat(result.totalAnnualCost()).isEqualByComparingTo("0.02");
        assertThat(result.monthlyCosts().get(0)).isEqualByComparingTo("0.02");
        assertThat(result.monthlyCosts().subList(1, 12)).containsOnly(amount("0.00"));
        assertReconciled(result);
    }

    @Test
    void leapFebruaryUsesTwentyNineDaysAndIncludesBothEmploymentDates() {
        CostBreakdown result = calculator.calculate(2028, BigDecimal.ZERO,
                List.of(line(1L, 10L, "1200", "0", "100", date(2028, 2, 15), date(2028, 2, 29))));

        assertThat(result.totalAnnualCost()).isEqualByComparingTo("51.72");
        assertThat(result.monthlyCosts().get(1)).isEqualByComparingTo("51.72");
        assertThat(result.monthlyCosts().get(0)).isEqualByComparingTo("0.00");
        assertThat(result.monthlyCosts().subList(2, 12)).containsOnly(amount("0.00"));
        assertReconciled(result);
    }

    @Test
    void oneDayOnLeapFebruaryIsOnePaidDay() {
        CostBreakdown result = calculator.calculate(2028, BigDecimal.ZERO,
                List.of(line(1L, 10L, "1200", "0", "100", date(2028, 2, 29), date(2028, 2, 29))));

        assertThat(result.totalAnnualCost()).isEqualByComparingTo("3.45");
        assertThat(result.monthlyCosts().get(1)).isEqualByComparingTo("3.45");
        assertReconciled(result);
    }

    @Test
    void differentMonthLengthsReceiveTheirOwnDailyProration() {
        CostBreakdown result = calculator.calculate(2027, BigDecimal.ZERO,
                List.of(line(1L, 10L, "1200", "0", "100", date(2027, 1, 31), date(2027, 2, 1))));

        assertThat(result.totalAnnualCost()).isEqualByComparingTo("6.80");
        assertThat(result.monthlyCosts().get(0)).isEqualByComparingTo("3.23");
        assertThat(result.monthlyCosts().get(1)).isEqualByComparingTo("3.57");
        assertThat(result.monthlyCosts().subList(2, 12)).containsOnly(amount("0.00"));
        assertReconciled(result);
    }

    @Test
    void onlyEmployeesOverlappingTheRequestedYearAreIncluded() {
        CostBreakdown result = calculator.calculate(2027, BigDecimal.ZERO, List.of(
                line(1L, 10L, "1200", "0", "100", date(2020, 1, 1), date(2026, 12, 31)),
                line(2L, 10L, "1200", "0", "100", date(2028, 1, 1), null),
                line(3L, 20L, "1200", "0", "100", date(2020, 1, 1), date(2027, 12, 31))));

        assertThat(result.employees()).extracting(EmployeeCost::employeeId).containsExactly(3L);
        assertThat(result.totalAnnualCost()).isEqualByComparingTo("1200.00");
        assertReconciled(result);
    }

    @Test
    void employeeDepartmentAndMonthlyTotalsReconcileAcrossSeveralLines() {
        CostBreakdown result = calculator.calculate(2027, amount("30"), List.of(
                line(1L, 10L, "30000", "2000", "50", date(2020, 1, 1), null),
                line(2L, 10L, "30000", "2000", "100", date(2020, 1, 1), null),
                line(3L, 20L, "1200", "0", "100", date(2020, 1, 1), null)));

        assertThat(result.totalAnnualCost()).isEqualByComparingTo("63960.00");
        assertThat(result.departments()).hasSize(2);
        assertReconciled(result);
    }

    @Test
    void zeroCostEmployeesRemainIncludedAndEmptyPreviewsAreAllowed() {
        CostBreakdown zeroCost = calculator.calculate(2027, amount("30"),
                List.of(line(1L, 10L, "0", "0", "0", date(2020, 1, 1), null)));
        CostBreakdown empty = calculator.calculate(2027, amount("30"), List.of());

        assertThat(zeroCost.employees()).hasSize(1);
        assertThat(zeroCost.totalAnnualCost()).isEqualByComparingTo("0.00");
        assertThat(empty.employees()).isEmpty();
        assertThat(empty.totalAnnualCost()).isEqualByComparingTo("0.00");
        assertReconciled(zeroCost);
        assertReconciled(empty);
    }

    @Test
    void maximumSupportedYearDoesNotRequireTheFollowingJanuary() {
        CostBreakdown result = calculator.calculate(999999999, BigDecimal.ZERO,
                List.of(line(1L, 10L, "1200", "0", "100", date(2020, 1, 1), null)));

        assertThat(result.totalAnnualCost()).isEqualByComparingTo("1200.00");
        assertThat(result.monthlyCosts()).hasSize(12).containsOnly(amount("100.00"));
        assertReconciled(result);
    }

    private static void assertReconciled(CostBreakdown result) {
        assertThat(result.monthlyCosts()).hasSize(12).allSatisfy(value -> assertThat(value).isNotNegative());
        assertThat(sum(result.monthlyCosts())).isEqualByComparingTo(result.totalAnnualCost());
        BigDecimal employeeTotal = result.employees().stream().map(EmployeeCost::totalAnnualCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal departmentTotal = result.departments().stream().map(DepartmentCost::totalAnnualCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(employeeTotal).isEqualByComparingTo(result.totalAnnualCost());
        assertThat(departmentTotal).isEqualByComparingTo(result.totalAnnualCost());
        for (int month = 0; month < 12; month++) {
            int index = month;
            BigDecimal employeeMonth = result.employees().stream().map(employee -> employee.monthlyCosts().get(index))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal departmentMonth = result.departments().stream().map(department -> department.monthlyCosts().get(index))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            assertThat(employeeMonth).isEqualByComparingTo(result.monthlyCosts().get(index));
            assertThat(departmentMonth).isEqualByComparingTo(result.monthlyCosts().get(index));
        }
        result.employees().forEach(employee -> {
            assertThat(sum(employee.monthlyCosts())).isEqualByComparingTo(employee.totalAnnualCost());
            assertThat(employee.monthlyCosts()).allSatisfy(value -> assertThat(value).isNotNegative());
        });
        result.departments().forEach(department ->
                assertThat(sum(department.monthlyCosts())).isEqualByComparingTo(department.totalAnnualCost()));
    }

    private static BigDecimal sum(List<BigDecimal> values) {
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BudgetLine line(Long employeeId, Long departmentId, String salary, String supplements,
                                   String workload, LocalDate hireDate, LocalDate terminationDate) {
        return new BudgetLine(employeeId, "Empleado " + employeeId, departmentId, "Departamento " + departmentId,
                amount(salary), amount(supplements), amount(workload), hireDate, terminationDate);
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }

    private static LocalDate date(int year, int month, int day) {
        return LocalDate.of(year, month, day);
    }
}
