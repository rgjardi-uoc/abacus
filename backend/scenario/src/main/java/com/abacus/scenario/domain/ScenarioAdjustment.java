package com.abacus.scenario.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ScenarioAdjustment(Long id, AdjustmentType adjustmentType, LocalDate effectiveDate,
        Long sourceEmployeeId, BigDecimal salaryIncreasePercentage, BigDecimal newWorkloadPercentage,
        String hireFullName, String hireJobTitle, Long hireDepartmentId, String hireDepartmentName,
        BigDecimal hireAnnualGrossSalary, BigDecimal hireAnnualSalarySupplements, BigDecimal hireWorkloadPercentage) {

    public ScenarioAdjustment {
        if (adjustmentType == null) throw ScenarioValidation.invalid("adjustmentType", "Adjustment type is required.");
        if (effectiveDate == null) throw ScenarioValidation.invalid("effectiveDate", "Effective date is required.");
        switch (adjustmentType) {
            case SALARY_INCREASE -> ScenarioValidation.increase(salaryIncreasePercentage);
            case WORKLOAD_CHANGE -> ScenarioValidation.percentage("newWorkloadPercentage", newWorkloadPercentage);
            case TERMINATION -> { }
            case HIRE -> {
                hireFullName = ScenarioValidation.text("hireFullName", hireFullName, 221);
                hireJobTitle = ScenarioValidation.text("hireJobTitle", hireJobTitle, 100);
                ScenarioValidation.positiveId("hireDepartmentId", hireDepartmentId);
                hireDepartmentName = ScenarioValidation.text("hireDepartmentName", hireDepartmentName, 120);
                ScenarioValidation.amount("hireAnnualGrossSalary", hireAnnualGrossSalary);
                ScenarioValidation.amount("hireAnnualSalarySupplements", hireAnnualSalarySupplements);
                ScenarioValidation.percentage("hireWorkloadPercentage", hireWorkloadPercentage);
            }
        }
        boolean individual = adjustmentType == AdjustmentType.TERMINATION || adjustmentType == AdjustmentType.WORKLOAD_CHANGE;
        if (individual) ScenarioValidation.positiveId("sourceEmployeeId", sourceEmployeeId);
        if (!individual && sourceEmployeeId != null) reject("sourceEmployeeId");
        if (adjustmentType != AdjustmentType.SALARY_INCREASE && salaryIncreasePercentage != null) reject("salaryIncreasePercentage");
        if (adjustmentType != AdjustmentType.WORKLOAD_CHANGE && newWorkloadPercentage != null) reject("newWorkloadPercentage");
        if (adjustmentType != AdjustmentType.HIRE && (hireFullName != null || hireJobTitle != null || hireDepartmentId != null
                || hireDepartmentName != null || hireAnnualGrossSalary != null || hireAnnualSalarySupplements != null
                || hireWorkloadPercentage != null)) reject("adjustmentType");
    }

    private static void reject(String field) {
        throw ScenarioValidation.invalid(field, "This field does not belong to the selected adjustment type.");
    }
}
