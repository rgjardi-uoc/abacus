package com.abacus.workforce.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class EmployeeTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @Test
    void includesHireAndTerminationDatesInActivePeriod() {
        assertThat(employee(TODAY, null).statusAt(TODAY)).isEqualTo(EmployeeStatus.ACTIVE);
        assertThat(employee(TODAY.minusYears(1), TODAY).statusAt(TODAY)).isEqualTo(EmployeeStatus.ACTIVE);
        assertThat(employee(TODAY.minusYears(1), TODAY.minusDays(1)).statusAt(TODAY))
                .isEqualTo(EmployeeStatus.TERMINATED);
        assertThat(employee(TODAY.plusDays(1), null).statusAt(TODAY)).isEqualTo(EmployeeStatus.UPCOMING);
    }

    @Test
    void businessDateUsesMadridRatherThanUtcInWinterAndSummer() {
        Clock winter = Clock.fixed(Instant.parse("2026-12-01T23:30:00Z"), ZoneOffset.UTC);
        Clock summer = Clock.fixed(Instant.parse("2026-07-01T22:30:00Z"), ZoneOffset.UTC);

        assertThat(BusinessDates.today(winter)).isEqualTo(TODAY);
        assertThat(BusinessDates.today(summer)).isEqualTo(LocalDate.of(2026, 7, 2));
    }

    @Test
    void preservesExactAmountsAndAcceptsZeroAndUpperLimits() {
        Employee employee = data(new BigDecimal("9999999999.99"), BigDecimal.ZERO, new BigDecimal("100.00"),
                TODAY, null).toEmployee(null);

        assertThat(employee.annualGrossSalary()).isEqualTo(new BigDecimal("9999999999.99"));
        assertThat(employee.annualSalarySupplements()).isEqualTo(BigDecimal.ZERO);
        assertThat(employee.workloadPercentage()).isEqualTo(new BigDecimal("100.00"));
        assertThat(data(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, TODAY, null)
                .toEmployee(null).workloadPercentage()).isEqualTo(BigDecimal.ZERO);
    }

    @Test
    void rejectsNegativeAmountsOverflowAndMoreThanTwoDecimalsWithoutRounding() {
        for (String value : new String[]{"-0.01", "10000000000.00", "1.234", "1.230"}) {
            assertInvalid(() -> data(new BigDecimal(value), BigDecimal.ZERO, BigDecimal.TEN, TODAY, null)
                    .toEmployee(null), "annualGrossSalary");
            assertInvalid(() -> data(BigDecimal.TEN, new BigDecimal(value), BigDecimal.TEN, TODAY, null)
                    .toEmployee(null), "annualSalarySupplements");
        }
        assertInvalid(() -> data(null, BigDecimal.ZERO, BigDecimal.TEN, TODAY, null)
                .toEmployee(null), "annualGrossSalary");
        assertInvalid(() -> data(BigDecimal.TEN, null, BigDecimal.TEN, TODAY, null)
                .toEmployee(null), "annualSalarySupplements");
    }

    @Test
    void rejectsWorkloadOutsideRangeAndExcessiveScale() {
        for (String value : new String[]{"-0.01", "100.01", "50.001"}) {
            assertInvalid(() -> data(BigDecimal.TEN, BigDecimal.ZERO, new BigDecimal(value), TODAY, null)
                    .toEmployee(null), "workloadPercentage");
        }
    }

    @Test
    void validatesRequiredHireDateAndChronologicalTerminationDate() {
        assertInvalid(() -> data(BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.TEN, null, null)
                .toEmployee(null), "hireDate");
        assertInvalid(() -> data(BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.TEN, TODAY, TODAY.minusDays(1))
                .toEmployee(null), "terminationDate");
    }

    @Test
    void validatesNamesJobTitleAndDepartmentIdentifiers() {
        assertInvalid(() -> new Employee(null, " ", "García", 1L, "Engineer", BigDecimal.TEN,
                BigDecimal.ZERO, BigDecimal.TEN, TODAY, null), "firstName");
        assertInvalid(() -> new Employee(null, "x".repeat(81), "García", 1L, "Engineer", BigDecimal.TEN,
                BigDecimal.ZERO, BigDecimal.TEN, TODAY, null), "firstName");
        assertInvalid(() -> new Employee(null, "Marta", "x".repeat(141), 1L, "Engineer", BigDecimal.TEN,
                BigDecimal.ZERO, BigDecimal.TEN, TODAY, null), "lastName");
        assertInvalid(() -> new Employee(null, "Marta", "García", 1L, "x".repeat(101), BigDecimal.TEN,
                BigDecimal.ZERO, BigDecimal.TEN, TODAY, null), "jobTitle");
        assertInvalid(() -> new Employee(null, "Marta", "García", 0L, "Engineer", BigDecimal.TEN,
                BigDecimal.ZERO, BigDecimal.TEN, TODAY, null), "departmentId");
    }

    private static Employee employee(LocalDate hireDate, LocalDate terminationDate) {
        return data(BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.TEN, hireDate, terminationDate).toEmployee(1L);
    }

    private static EmployeeData data(BigDecimal salary, BigDecimal supplements, BigDecimal workload,
                                     LocalDate hireDate, LocalDate terminationDate) {
        return new EmployeeData(" Marta ", " García ", 1L, " Engineer ", salary, supplements,
                workload, hireDate, terminationDate);
    }

    private static void assertInvalid(Runnable action, String field) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(WorkforceException.class, exception -> {
            assertThat(exception.code()).isEqualTo(WorkforceError.VALIDATION_ERROR);
            assertThat(exception.fieldErrors()).containsKey(field);
        });
    }
}
