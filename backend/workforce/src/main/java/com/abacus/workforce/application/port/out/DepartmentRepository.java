package com.abacus.workforce.application.port.out;

import com.abacus.workforce.domain.Department;
import java.util.List;
import java.util.Optional;

public interface DepartmentRepository {

    List<Department> findAll();

    Optional<Department> findById(Long id);

    Optional<Department> findByCodeIgnoreCase(String code);

    Optional<Department> findByNameIgnoreCase(String name);

    Department save(Department department);
}
