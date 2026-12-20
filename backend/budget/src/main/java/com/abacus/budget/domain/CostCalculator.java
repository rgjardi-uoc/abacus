package com.abacus.budget.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CostCalculator {

    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal CENT = new BigDecimal("0.01");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public CostBreakdown calculate(int budgetYear, BigDecimal employerContributionPercentage, List<BudgetLine> lines) {
        BudgetValidation.year(budgetYear);
        BudgetValidation.percentage("employerContributionPercentage", employerContributionPercentage);
        List<EmployeeCost> employees = new ArrayList<>();
        Map<Long, DepartmentCost> departments = new LinkedHashMap<>();
        BigDecimal[] months = zeroMonths();
        BigDecimal total = ZERO;
        for (BudgetLine line : lines) {
            if (!line.overlaps(budgetYear)) {
                continue;
            }
            EmployeeCost employee = employeeCost(budgetYear, employerContributionPercentage, line);
            employees.add(employee);
            total = BudgetValidation.total(total.add(employee.totalAnnualCost()));
            addMonths(months, employee.monthlyCosts());
            DepartmentCost previous = departments.get(line.sourceDepartmentId());
            BigDecimal[] departmentMonths = previous == null ? zeroMonths()
                    : previous.monthlyCosts().toArray(BigDecimal[]::new);
            addMonths(departmentMonths, employee.monthlyCosts());
            departments.put(line.sourceDepartmentId(), new DepartmentCost(line.sourceDepartmentId(),
                    line.departmentName(), sum(departmentMonths), List.of(departmentMonths)));
        }
        return new CostBreakdown(budgetYear, employerContributionPercentage, total,
                List.of(months), List.copyOf(departments.values()), employees);
    }

    private EmployeeCost employeeCost(int year, BigDecimal contribution, BudgetLine line) {
        long commonDays = YearMonth.of(year, 2).lengthOfMonth() * 30L * 31L;
        BigDecimal denominator = BigDecimal.valueOf(120000L * commonDays);
        BigDecimal baseNumerator = line.annualGrossSalary().add(line.annualSalarySupplements())
                .multiply(line.workloadPercentage()).multiply(HUNDRED.add(contribution));
        BigDecimal[] numerators = new BigDecimal[12];
        BigDecimal[] months = zeroMonths();
        BigDecimal[] remainders = new BigDecimal[12];
        Integer[] order = new Integer[12];
        for (int month = 0; month < 12; month++) {
            YearMonth calendarMonth = YearMonth.of(year, month + 1);
            LocalDate start = calendarMonth.atDay(1);
            LocalDate end = calendarMonth.atEndOfMonth();
            if (line.hireDate().isAfter(start)) {
                start = line.hireDate();
            }
            if (line.terminationDate() != null && line.terminationDate().isBefore(end)) {
                end = line.terminationDate();
            }
            long activeDays = start.isAfter(end) ? 0 : ChronoUnit.DAYS.between(start, end) + 1;
            numerators[month] = baseNumerator.multiply(BigDecimal.valueOf(activeDays))
                    .multiply(BigDecimal.valueOf(commonDays / calendarMonth.lengthOfMonth()));
            months[month] = numerators[month].divide(denominator, 2, RoundingMode.DOWN);
            remainders[month] = numerators[month].subtract(months[month].multiply(denominator));
            order[month] = month;
        }
        BigDecimal annual = sum(numerators).divide(denominator, 2, RoundingMode.HALF_UP);
        int missingCents = annual.subtract(sum(months)).movePointRight(2).intValueExact();
        Arrays.sort(order, Comparator.<Integer, BigDecimal>comparing(month -> remainders[month]).reversed()
                .thenComparingInt(Integer::intValue));
        for (int index = 0; index < missingCents; index++) {
            int month = order[index];
            months[month] = months[month].add(CENT);
        }
        return new EmployeeCost(line.sourceEmployeeId(), line.employeeFullName(), line.sourceDepartmentId(),
                line.departmentName(), annual, List.of(months));
    }

    private static BigDecimal[] zeroMonths() {
        BigDecimal[] months = new BigDecimal[12];
        Arrays.fill(months, ZERO);
        return months;
    }

    private static void addMonths(BigDecimal[] total, List<BigDecimal> addition) {
        for (int month = 0; month < 12; month++) {
            total[month] = total[month].add(addition.get(month));
        }
    }

    private static BigDecimal sum(BigDecimal[] values) {
        BigDecimal result = ZERO;
        for (BigDecimal value : values) {
            result = result.add(value);
        }
        return result;
    }
}
