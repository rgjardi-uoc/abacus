package com.abacus.workforce.adapter.out.persistence;

import com.abacus.workforce.domain.Department;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "departments")
public class DepartmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected DepartmentEntity() {
    }

    static DepartmentEntity from(Department department) {
        DepartmentEntity entity = new DepartmentEntity();
        entity.id = department.id();
        entity.code = department.code();
        entity.name = department.name();
        entity.active = department.active();
        return entity;
    }

    Department toDomain() {
        return new Department(id, code, name, active);
    }
}
