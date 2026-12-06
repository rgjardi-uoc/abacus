package com.abacus.workforce.adapter.out.persistence;

import com.abacus.workforce.application.port.out.DepartmentRepository;
import com.abacus.workforce.domain.Department;
import com.abacus.workforce.domain.WorkforceError;
import com.abacus.workforce.domain.WorkforceException;
import java.util.List;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
public class DepartmentJpaAdapter implements DepartmentRepository {

    private final DepartmentSpringDataRepository repository;

    public DepartmentJpaAdapter(DepartmentSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Department> findAll() {
        return repository.findAllByOrderByCodeAscIdAsc().stream().map(DepartmentEntity::toDomain).toList();
    }

    @Override
    public Optional<Department> findById(Long id) {
        return repository.findById(id).map(DepartmentEntity::toDomain);
    }

    @Override
    public Optional<Department> findByCodeIgnoreCase(String code) {
        return repository.findByCodeIgnoreCase(code).map(DepartmentEntity::toDomain);
    }

    @Override
    public Optional<Department> findByNameIgnoreCase(String name) {
        return repository.findByNameIgnoreCase(name).map(DepartmentEntity::toDomain);
    }

    @Override
    public Department save(Department department) {
        try {
            return repository.saveAndFlush(DepartmentEntity.from(department)).toDomain();
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation) {
                    String constraint = violation.getConstraintName();
                    if ("departments_code_case_insensitive_unique".equals(constraint)) {
                        throw new WorkforceException(WorkforceError.DEPARTMENT_CODE_EXISTS,
                                "A department with this code already exists.");
                    }
                    if ("departments_name_case_insensitive_unique".equals(constraint)) {
                        throw new WorkforceException(WorkforceError.DEPARTMENT_NAME_EXISTS,
                                "A department with this name already exists.");
                    }
                }
            }
            throw exception;
        }
    }
}
