package com.abacus.scenario.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SnapshotEmployee(Long sourceEmployeeId, String employeeFullName, Long sourceDepartmentId,
        String departmentName, BigDecimal annualGrossSalary, BigDecimal annualSalarySupplements,
        BigDecimal workloadPercentage, LocalDate hireDate, LocalDate terminationDate) {
    public SnapshotEmployee {
        ScenarioValidation.positiveId("sourceEmployeeId", sourceEmployeeId);
        employeeFullName = ScenarioValidation.text("employeeFullName", employeeFullName, 221);
        ScenarioValidation.positiveId("sourceDepartmentId", sourceDepartmentId);
        departmentName = ScenarioValidation.text("departmentName", departmentName, 120);
        ScenarioValidation.amount("annualGrossSalary", annualGrossSalary);
        ScenarioValidation.amount("annualSalarySupplements", annualSalarySupplements);
        ScenarioValidation.percentage("workloadPercentage", workloadPercentage);
        if (hireDate == null) throw ScenarioValidation.invalid("hireDate", "Hire date is required.");
        if (terminationDate != null && terminationDate.isBefore(hireDate)) {
            throw ScenarioValidation.invalid("terminationDate", "Termination date must not precede hire date.");
        }
    }
}
