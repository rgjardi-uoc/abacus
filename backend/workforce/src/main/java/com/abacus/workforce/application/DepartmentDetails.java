package com.abacus.workforce.application;

import com.abacus.workforce.domain.Department;

public record DepartmentDetails(Department department, long activeEmployeeCount) {
}
