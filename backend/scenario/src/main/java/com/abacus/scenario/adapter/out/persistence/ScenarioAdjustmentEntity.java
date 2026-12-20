package com.abacus.scenario.adapter.out.persistence;

import com.abacus.scenario.domain.AdjustmentType;
import com.abacus.scenario.domain.ScenarioAdjustment;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "scenario_adjustments")
public class ScenarioAdjustmentEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "scenario_id", nullable = false)
    private ScenarioEntity scenario;
    @Enumerated(EnumType.STRING)
    @Column(name = "adjustment_type", nullable = false, length = 24)
    private AdjustmentType adjustmentType;
    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;
    @Column(name = "source_employee_id")
    private Long sourceEmployeeId;
    @Column(name = "salary_increase_percentage", precision = 6, scale = 2)
    private BigDecimal salaryIncreasePercentage;
    @Column(name = "new_workload_percentage", precision = 5, scale = 2)
    private BigDecimal newWorkloadPercentage;
    @Column(name = "hire_full_name", length = 221)
    private String hireFullName;
    @Column(name = "hire_job_title", length = 100)
    private String hireJobTitle;
    @Column(name = "hire_department_id")
    private Long hireDepartmentId;
    @Column(name = "hire_department_name", length = 120)
    private String hireDepartmentName;
    @Column(name = "hire_annual_gross_salary", precision = 12, scale = 2)
    private BigDecimal hireAnnualGrossSalary;
    @Column(name = "hire_annual_salary_supplements", precision = 12, scale = 2)
    private BigDecimal hireAnnualSalarySupplements;
    @Column(name = "hire_workload_percentage", precision = 5, scale = 2)
    private BigDecimal hireWorkloadPercentage;

    protected ScenarioAdjustmentEntity() { }

    static ScenarioAdjustmentEntity from(ScenarioAdjustment adjustment, ScenarioEntity scenario) {
        ScenarioAdjustmentEntity entity = new ScenarioAdjustmentEntity();
        entity.id = adjustment.id();
        entity.scenario = scenario;
        entity.adjustmentType = adjustment.adjustmentType();
        entity.effectiveDate = adjustment.effectiveDate();
        entity.sourceEmployeeId = adjustment.sourceEmployeeId();
        entity.salaryIncreasePercentage = adjustment.salaryIncreasePercentage();
        entity.newWorkloadPercentage = adjustment.newWorkloadPercentage();
        entity.hireFullName = adjustment.hireFullName();
        entity.hireJobTitle = adjustment.hireJobTitle();
        entity.hireDepartmentId = adjustment.hireDepartmentId();
        entity.hireDepartmentName = adjustment.hireDepartmentName();
        entity.hireAnnualGrossSalary = adjustment.hireAnnualGrossSalary();
        entity.hireAnnualSalarySupplements = adjustment.hireAnnualSalarySupplements();
        entity.hireWorkloadPercentage = adjustment.hireWorkloadPercentage();
        return entity;
    }

    ScenarioAdjustment toDomain() {
        return new ScenarioAdjustment(id, adjustmentType, effectiveDate, sourceEmployeeId, salaryIncreasePercentage,
                newWorkloadPercentage, hireFullName, hireJobTitle, hireDepartmentId, hireDepartmentName,
                hireAnnualGrossSalary, hireAnnualSalarySupplements, hireWorkloadPercentage);
    }
}
