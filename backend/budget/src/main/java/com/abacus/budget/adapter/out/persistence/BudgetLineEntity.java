package com.abacus.budget.adapter.out.persistence;

import com.abacus.budget.domain.BudgetLine;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "budget_lines")
public class BudgetLineEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "budget_id", nullable = false)
    private BudgetEntity budget;

    @Column(name = "source_employee_id", nullable = false)
    private Long sourceEmployeeId;

    @Column(name = "employee_full_name", nullable = false, length = 221)
    private String employeeFullName;

    @Column(name = "source_department_id", nullable = false)
    private Long sourceDepartmentId;

    @Column(name = "department_name", nullable = false, length = 120)
    private String departmentName;

    @Column(name = "annual_gross_salary", nullable = false, precision = 12, scale = 2)
    private BigDecimal annualGrossSalary;

    @Column(name = "annual_salary_supplements", nullable = false, precision = 12, scale = 2)
    private BigDecimal annualSalarySupplements;

    @Column(name = "workload_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal workloadPercentage;

    @Column(name = "hire_date", nullable = false)
    private LocalDate hireDate;

    @Column(name = "termination_date")
    private LocalDate terminationDate;

    protected BudgetLineEntity() {
    }

    static BudgetLineEntity from(BudgetLine line, BudgetEntity budget) {
        BudgetLineEntity entity = new BudgetLineEntity();
        entity.budget = budget;
        entity.sourceEmployeeId = line.sourceEmployeeId();
        entity.employeeFullName = line.employeeFullName();
        entity.sourceDepartmentId = line.sourceDepartmentId();
        entity.departmentName = line.departmentName();
        entity.annualGrossSalary = line.annualGrossSalary();
        entity.annualSalarySupplements = line.annualSalarySupplements();
        entity.workloadPercentage = line.workloadPercentage();
        entity.hireDate = line.hireDate();
        entity.terminationDate = line.terminationDate();
        return entity;
    }

    BudgetLine toDomain() {
        return new BudgetLine(sourceEmployeeId, employeeFullName, sourceDepartmentId, departmentName,
                annualGrossSalary, annualSalarySupplements, workloadPercentage, hireDate, terminationDate);
    }
}
