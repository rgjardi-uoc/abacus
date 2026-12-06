package com.abacus.workforce.adapter.in.rest;

import com.abacus.workforce.application.EmployeeDetails;
import com.abacus.workforce.domain.Employee;
import com.abacus.workforce.domain.EmployeeStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

public record EmployeeView(Long id, String firstName, String lastName, Long departmentId, String departmentName,
                           String jobTitle, BigDecimal annualGrossSalary, BigDecimal annualSalarySupplements,
                           BigDecimal workloadPercentage, LocalDate hireDate, LocalDate terminationDate,
                           EmployeeStatus status) {

    public static EmployeeView from(EmployeeDetails details) {
        Employee employee = details.employee();
        return new EmployeeView(employee.id(), employee.firstName(), employee.lastName(), employee.departmentId(),
                details.departmentName(), employee.jobTitle(), employee.annualGrossSalary(),
                employee.annualSalarySupplements(), employee.workloadPercentage(), employee.hireDate(),
                employee.terminationDate(), details.status());
    }
}
