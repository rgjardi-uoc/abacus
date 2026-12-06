package com.abacus.workforce.application;

import com.abacus.workforce.domain.Employee;
import com.abacus.workforce.domain.EmployeeStatus;

public record EmployeeDetails(Employee employee, String departmentName, EmployeeStatus status) {
}
