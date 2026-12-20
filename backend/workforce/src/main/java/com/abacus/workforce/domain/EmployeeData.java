package com.abacus.workforce.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EmployeeData(String firstName, String lastName, Long departmentId, String jobTitle,
                           BigDecimal annualGrossSalary, BigDecimal annualSalarySupplements,
                           BigDecimal workloadPercentage, LocalDate hireDate, LocalDate terminationDate) {

    public Employee toEmployee(Long id) {
        return new Employee(id, firstName, lastName, departmentId, jobTitle, annualGrossSalary,
                annualSalarySupplements, workloadPercentage, hireDate, terminationDate);
    }
}
