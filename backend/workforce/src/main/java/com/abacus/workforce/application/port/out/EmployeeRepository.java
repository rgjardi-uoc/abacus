package com.abacus.workforce.application.port.out;

import com.abacus.workforce.domain.Employee;
import com.abacus.workforce.domain.EmployeeStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface EmployeeRepository {

    List<Employee> findAll(String search, Long departmentId, EmployeeStatus status, LocalDate today);

    Optional<Employee> findById(Long id);

    Map<Long, Long> countActiveByDepartment(LocalDate today);

    long countActiveByDepartment(Long departmentId, LocalDate today);

    Employee save(Employee employee);
}
