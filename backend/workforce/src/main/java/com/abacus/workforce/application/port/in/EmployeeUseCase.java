package com.abacus.workforce.application.port.in;

import com.abacus.workforce.application.EmployeeDetails;
import com.abacus.workforce.domain.EmployeeData;
import com.abacus.workforce.domain.EmployeeStatus;
import java.util.List;

public interface EmployeeUseCase {

    List<EmployeeDetails> listEmployees(String search, Long departmentId, EmployeeStatus status);

    EmployeeDetails getEmployee(Long id);

    EmployeeDetails createEmployee(EmployeeData data);

    EmployeeDetails updateEmployee(Long id, EmployeeData data);
}
