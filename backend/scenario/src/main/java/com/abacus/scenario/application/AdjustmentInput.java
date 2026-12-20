package com.abacus.scenario.application;

import com.abacus.scenario.domain.AdjustmentType;
import com.abacus.scenario.domain.ScenarioAdjustment;
import java.math.BigDecimal;
import java.time.LocalDate;

public record AdjustmentInput(AdjustmentType adjustmentType, LocalDate effectiveDate, Long sourceEmployeeId,
        BigDecimal salaryIncreasePercentage, BigDecimal newWorkloadPercentage, String hireFullName,
        String hireJobTitle, Long hireDepartmentId, BigDecimal hireAnnualGrossSalary,
        BigDecimal hireAnnualSalarySupplements, BigDecimal hireWorkloadPercentage) {
    public ScenarioAdjustment toAdjustment(String departmentName) {
        return new ScenarioAdjustment(null, adjustmentType, effectiveDate, sourceEmployeeId, salaryIncreasePercentage,
                newWorkloadPercentage, hireFullName, hireJobTitle, hireDepartmentId, departmentName,
                hireAnnualGrossSalary, hireAnnualSalarySupplements, hireWorkloadPercentage);
    }
}
