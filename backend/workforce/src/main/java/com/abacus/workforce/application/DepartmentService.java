package com.abacus.workforce.application;

import com.abacus.workforce.application.port.in.DepartmentUseCase;
import com.abacus.workforce.application.port.out.DepartmentRepository;
import com.abacus.workforce.application.port.out.EmployeeRepository;
import com.abacus.workforce.domain.BusinessDates;
import com.abacus.workforce.domain.Department;
import com.abacus.workforce.domain.WorkforceError;
import com.abacus.workforce.domain.WorkforceException;
import com.abacus.workforce.domain.WorkforceValidation;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DepartmentService implements DepartmentUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(DepartmentService.class);

    private final DepartmentRepository departments;
    private final EmployeeRepository employees;
    private final Clock clock;

    public DepartmentService(DepartmentRepository departments, EmployeeRepository employees, Clock clock) {
        this.departments = departments;
        this.employees = employees;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DepartmentDetails> listDepartments() {
        Map<Long, Long> counts = employees.countActiveByDepartment(BusinessDates.today(clock));
        return departments.findAll().stream()
                .map(department -> new DepartmentDetails(department, counts.getOrDefault(department.id(), 0L)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DepartmentDetails getDepartment(Long id) {
        WorkforceValidation.positiveId("id", id);
        Department department = departments.findById(id).orElseThrow(DepartmentService::notFound);
        return details(department, BusinessDates.today(clock));
    }

    @Override
    @Transactional
    public DepartmentDetails createDepartment(String code, String name) {
        Department department = new Department(null, code, name, true);
        ensureUnique(department);
        Department saved = departments.save(department);
        LOGGER.info("Departamento creado con id {}", saved.id());
        return new DepartmentDetails(saved, 0);
    }

    @Override
    @Transactional
    public DepartmentDetails updateDepartment(Long id, String code, String name, boolean active) {
        WorkforceValidation.positiveId("id", id);
        Department updated = new Department(id, code, name, active);
        Department existing = departments.findById(id).orElseThrow(DepartmentService::notFound);
        ensureUnique(updated);
        LocalDate today = BusinessDates.today(clock);
        long activeCount = employees.countActiveByDepartment(id, today);
        if (existing.active() && !active && activeCount > 0) {
            throw new WorkforceException(WorkforceError.DEPARTMENT_HAS_ACTIVE_EMPLOYEES,
                    "A department with employees active today cannot be deactivated.");
        }
        Department saved = departments.save(updated);
        LOGGER.info("Departamento {} actualizado", id);
        return new DepartmentDetails(saved, activeCount);
    }

    private DepartmentDetails details(Department department, LocalDate today) {
        return new DepartmentDetails(department, employees.countActiveByDepartment(department.id(), today));
    }

    private void ensureUnique(Department department) {
        if (departments.findByCodeIgnoreCase(department.code())
                .filter(existing -> !existing.id().equals(department.id())).isPresent()) {
            throw new WorkforceException(WorkforceError.DEPARTMENT_CODE_EXISTS,
                    "A department with this code already exists.");
        }
        if (departments.findByNameIgnoreCase(department.name())
                .filter(existing -> !existing.id().equals(department.id())).isPresent()) {
            throw new WorkforceException(WorkforceError.DEPARTMENT_NAME_EXISTS,
                    "A department with this name already exists.");
        }
    }

    private static WorkforceException notFound() {
        return new WorkforceException(WorkforceError.DEPARTMENT_NOT_FOUND, "Department was not found.");
    }
}
