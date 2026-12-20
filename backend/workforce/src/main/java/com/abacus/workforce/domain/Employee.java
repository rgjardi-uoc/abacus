package com.abacus.workforce.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Employee(Long id, String firstName, String lastName, Long departmentId, String jobTitle,
                       BigDecimal annualGrossSalary, BigDecimal annualSalarySupplements,
                       BigDecimal workloadPercentage, LocalDate hireDate, LocalDate terminationDate) {

    private static final BigDecimal MAX_ANNUAL_AMOUNT = new BigDecimal("9999999999.99");
    private static final BigDecimal MAX_WORKLOAD = new BigDecimal("100");

    public Employee {
        firstName = WorkforceValidation.text("firstName", firstName, 80);
        lastName = WorkforceValidation.text("lastName", lastName, 140);
        departmentId = WorkforceValidation.positiveId("departmentId", departmentId);
        jobTitle = WorkforceValidation.text("jobTitle", jobTitle, 100);
        annualGrossSalary = WorkforceValidation.decimal("annualGrossSalary", annualGrossSalary, MAX_ANNUAL_AMOUNT);
        annualSalarySupplements = WorkforceValidation.decimal("annualSalarySupplements", annualSalarySupplements,
                MAX_ANNUAL_AMOUNT);
        workloadPercentage = WorkforceValidation.decimal("workloadPercentage", workloadPercentage, MAX_WORKLOAD);
        if (hireDate == null) {
            throw WorkforceValidation.invalid("hireDate", "Hire date is required.");
        }
        if (terminationDate != null && terminationDate.isBefore(hireDate)) {
            throw WorkforceValidation.invalid("terminationDate", "Termination date must not precede hire date.");
        }
    }

    public EmployeeStatus statusAt(LocalDate date) {
        if (hireDate.isAfter(date)) {
            return EmployeeStatus.UPCOMING;
        }
        if (terminationDate != null && terminationDate.isBefore(date)) {
            return EmployeeStatus.TERMINATED;
        }
        return EmployeeStatus.ACTIVE;
    }
}
