package com.abacus.scenario.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScenarioCalculator {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal CENT = new BigDecimal("0.01");

    public ScenarioCalculation calculate(BudgetSnapshot budget, List<ScenarioAdjustment> adjustments) {
        ScenarioRules.validate(budget, adjustments);
        ScenarioAdjustment increase = adjustments.stream()
                .filter(adjustment -> adjustment.adjustmentType() == AdjustmentType.SALARY_INCREASE).findFirst()
                .orElse(null);
        Map<Long, DepartmentCost> departments = new LinkedHashMap<>();
        BigDecimal[] months = zeroMonths();
        BigDecimal total = ZERO;
        for (SnapshotEmployee employee : budget.lines()) {
            List<ScenarioAdjustment> individual = adjustments.stream()
                    .filter(adjustment -> employee.sourceEmployeeId().equals(adjustment.sourceEmployeeId()))
                    .sorted(Comparator.comparing(ScenarioAdjustment::effectiveDate)).toList();
            List<BigDecimal> costs = employeeMonths(budget, employee.annualGrossSalary(),
                    employee.annualSalarySupplements(),
                    employee.workloadPercentage(), employee.hireDate(), employee.terminationDate(), increase,
                    individual);
            total = ScenarioValidation.total(total.add(sum(costs)));
            addMonths(months, costs);
            addDepartment(departments, employee.sourceDepartmentId(), employee.departmentName(), costs);
        }
        for (ScenarioAdjustment hire : adjustments) {
            if (hire.adjustmentType() != AdjustmentType.HIRE)
                continue;
            List<BigDecimal> costs = employeeMonths(budget, hire.hireAnnualGrossSalary(),
                    hire.hireAnnualSalarySupplements(),
                    hire.hireWorkloadPercentage(), hire.effectiveDate(), null, null, List.of());
            total = ScenarioValidation.total(total.add(sum(costs)));
            addMonths(months, costs);
            addDepartment(departments, hire.hireDepartmentId(), hire.hireDepartmentName(), costs);
        }
        return new ScenarioCalculation(budget.budgetYear(), budget.appliedEmployerContributionPercentage(),
                budget.totalAnnualCost(), total, total.subtract(budget.totalAnnualCost()), budget.annualCostLimit(),
                budget.annualCostLimit().subtract(total), List.of(months), List.copyOf(departments.values()));
    }

    private List<BigDecimal> employeeMonths(BudgetSnapshot budget, BigDecimal salary, BigDecimal supplements,
            BigDecimal originalWorkload, LocalDate hireDate, LocalDate terminationDate, ScenarioAdjustment increase,
            List<ScenarioAdjustment> individual) {
        for (ScenarioAdjustment adjustment : individual) {
            if (adjustment.adjustmentType() == AdjustmentType.TERMINATION)
                terminationDate = adjustment.effectiveDate();
        }
        long commonDays = YearMonth.of(budget.budgetYear(), 2).lengthOfMonth() * 30L * 31L;
        BigDecimal denominator = BigDecimal.valueOf(120000L * commonDays);
        BigDecimal contributionFactor = HUNDRED.add(budget.appliedEmployerContributionPercentage());
        BigDecimal[] numerators = zeroMonths();
        BigDecimal[] months = zeroMonths();
        BigDecimal[] remainders = zeroMonths();
        Integer[] order = new Integer[12];
        for (int month = 0; month < 12; month++) {
            YearMonth calendar = YearMonth.of(budget.budgetYear(), month + 1);
            for (int day = 1; day <= calendar.lengthOfMonth(); day++) {
                LocalDate date = calendar.atDay(day);
                if (date.isBefore(hireDate) || terminationDate != null && date.isAfter(terminationDate))
                    continue;
                BigDecimal dailySalary = salary;
                if (increase != null && !date.isBefore(increase.effectiveDate())) {
                    dailySalary = salary.multiply(HUNDRED.add(increase.salaryIncreasePercentage())).movePointLeft(2);
                }
                BigDecimal workload = originalWorkload;
                for (ScenarioAdjustment adjustment : individual) {
                    if (adjustment.adjustmentType() == AdjustmentType.WORKLOAD_CHANGE
                            && !date.isBefore(adjustment.effectiveDate()))
                        workload = adjustment.newWorkloadPercentage();
                }
                BigDecimal dailyNumerator = dailySalary.add(supplements).multiply(workload).multiply(contributionFactor)
                        .multiply(BigDecimal.valueOf(commonDays / calendar.lengthOfMonth()));
                numerators[month] = numerators[month].add(dailyNumerator);
            }
            months[month] = numerators[month].divide(denominator, 2, RoundingMode.DOWN);
            remainders[month] = numerators[month].subtract(months[month].multiply(denominator));
            order[month] = month;
        }
        BigDecimal annual = sum(List.of(numerators)).divide(denominator, 2, RoundingMode.HALF_UP);
        int missingCents = annual.subtract(sum(List.of(months))).movePointRight(2).intValueExact();
        Arrays.sort(order, Comparator.<Integer, BigDecimal>comparing(month -> remainders[month]).reversed()
                .thenComparingInt(Integer::intValue));
        for (int index = 0; index < missingCents; index++)
            months[order[index]] = months[order[index]].add(CENT);
        return List.of(months);
    }

    private static void addDepartment(Map<Long, DepartmentCost> departments, Long id, String name,
            List<BigDecimal> costs) {
        DepartmentCost previous = departments.get(id);
        BigDecimal[] months = previous == null ? zeroMonths() : previous.monthlyCosts().toArray(BigDecimal[]::new);
        addMonths(months, costs);
        departments.put(id, new DepartmentCost(id, previous == null ? name : previous.departmentName(),
                sum(List.of(months)), List.of(months)));
    }

    private static BigDecimal[] zeroMonths() {
        BigDecimal[] months = new BigDecimal[12];
        Arrays.fill(months, ZERO);
        return months;
    }

    private static void addMonths(BigDecimal[] total, List<BigDecimal> costs) {
        for (int month = 0; month < 12; month++)
            total[month] = total[month].add(costs.get(month));
    }

    private static BigDecimal sum(List<BigDecimal> amounts) {
        return amounts.stream().reduce(ZERO, BigDecimal::add);
    }
}
