package com.abacus.budget.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BudgetLine(Long sourceEmployeeId, String employeeFullName, Long sourceDepartmentId,
                         String departmentName, BigDecimal annualGrossSalary, BigDecimal annualSalarySupplements,
                         BigDecimal workloadPercentage, LocalDate hireDate, LocalDate terminationDate) {

    public BudgetLine {
        sourceEmployeeId = BudgetValidation.positiveId("sourceEmployeeId", sourceEmployeeId);
        sourceDepartmentId = BudgetValidation.positiveId("sourceDepartmentId", sourceDepartmentId);
        employeeFullName = BudgetValidation.text("employeeFullName", employeeFullName, 221);
        departmentName = BudgetValidation.text("departmentName", departmentName, 120);
        annualGrossSalary = BudgetValidation.annualAmount("annualGrossSalary", annualGrossSalary);
        annualSalarySupplements = BudgetValidation.annualAmount("annualSalarySupplements", annualSalarySupplements);
        workloadPercentage = BudgetValidation.percentage("workloadPercentage", workloadPercentage);
        if (hireDate == null) {
            throw BudgetValidation.invalid("hireDate", "Hire date is required.");
        }
        if (terminationDate != null && terminationDate.isBefore(hireDate)) {
            throw BudgetValidation.invalid("terminationDate", "Termination date must not precede hire date.");
        }
    }

    public boolean overlaps(int year) {
        return hireDate.getYear() <= year && (terminationDate == null || terminationDate.getYear() >= year);
    }
}
