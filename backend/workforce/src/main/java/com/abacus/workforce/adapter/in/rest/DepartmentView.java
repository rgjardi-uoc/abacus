package com.abacus.workforce.adapter.in.rest;

import com.abacus.workforce.application.DepartmentDetails;
import com.abacus.workforce.domain.Department;

public record DepartmentView(Long id, String code, String name, boolean active, long activeEmployeeCount) {

    public static DepartmentView from(DepartmentDetails details) {
        Department department = details.department();
        return new DepartmentView(department.id(), department.code(), department.name(),
                department.active(), details.activeEmployeeCount());
    }
}
