package com.abacus.workforce.adapter.out.persistence;

import com.abacus.workforce.domain.Employee;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "employees")
public class EmployeeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 140)
    private String lastName;

    @Column(name = "department_id", nullable = false)
    private Long departmentId;

    @Column(name = "job_title", nullable = false, length = 100)
    private String jobTitle;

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

    protected EmployeeEntity() {
    }

    static EmployeeEntity from(Employee employee) {
        EmployeeEntity entity = new EmployeeEntity();
        entity.id = employee.id();
        entity.firstName = employee.firstName();
        entity.lastName = employee.lastName();
        entity.departmentId = employee.departmentId();
        entity.jobTitle = employee.jobTitle();
        entity.annualGrossSalary = employee.annualGrossSalary();
        entity.annualSalarySupplements = employee.annualSalarySupplements();
        entity.workloadPercentage = employee.workloadPercentage();
        entity.hireDate = employee.hireDate();
        entity.terminationDate = employee.terminationDate();
        return entity;
    }

    Employee toDomain() {
        return new Employee(id, firstName, lastName, departmentId, jobTitle, annualGrossSalary,
                annualSalarySupplements, workloadPercentage, hireDate, terminationDate);
    }
}
