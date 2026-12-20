package com.abacus.workforce.application;

import com.abacus.workforce.application.port.in.EmployeeUseCase;
import com.abacus.workforce.application.port.out.DepartmentRepository;
import com.abacus.workforce.application.port.out.EmployeeRepository;
import com.abacus.workforce.domain.BusinessDates;
import com.abacus.workforce.domain.Department;
import com.abacus.workforce.domain.Employee;
import com.abacus.workforce.domain.EmployeeData;
import com.abacus.workforce.domain.EmployeeStatus;
import com.abacus.workforce.domain.WorkforceError;
import com.abacus.workforce.domain.WorkforceException;
import com.abacus.workforce.domain.WorkforceValidation;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeService implements EmployeeUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmployeeService.class);

    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final Clock clock;

    public EmployeeService(EmployeeRepository employees, DepartmentRepository departments, Clock clock) {
        this.employees = employees;
        this.departments = departments;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EmployeeDetails> listEmployees(String search, Long departmentId, EmployeeStatus status) {
        if (departmentId != null) {
            WorkforceValidation.positiveId("departmentId", departmentId);
        }
        String normalizedSearch = search == null || search.isBlank() ? null : search.strip();
        LocalDate today = BusinessDates.today(clock);
        List<Employee> result = employees.findAll(normalizedSearch, departmentId, status, today);
        Map<Long, Department> departmentMap = departments.findAll().stream()
                .collect(Collectors.toMap(Department::id, Function.identity()));
        return result.stream().map(employee -> details(employee, departmentMap.get(employee.departmentId()), today))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public EmployeeDetails getEmployee(Long id) {
        WorkforceValidation.positiveId("id", id);
        Employee employee = employees.findById(id).orElseThrow(EmployeeService::employeeNotFound);
        Department department = departments.findById(employee.departmentId())
                .orElseThrow(EmployeeService::departmentNotFound);
        return details(employee, department, BusinessDates.today(clock));
    }

    @Override
    @Transactional
    public EmployeeDetails createEmployee(EmployeeData data) {
        Employee employee = data.toEmployee(null);
        Department department = departments.findById(employee.departmentId())
                .orElseThrow(EmployeeService::departmentNotFound);
        requireActiveDepartment(department);
        Employee saved = employees.save(employee);
        LOGGER.info("Empleado creado con id {}", saved.id());
        return details(saved, department, BusinessDates.today(clock));
    }

    @Override
    @Transactional
    public EmployeeDetails updateEmployee(Long id, EmployeeData data) {
        WorkforceValidation.positiveId("id", id);
        Employee updated = data.toEmployee(id);
        Employee existing = employees.findById(id).orElseThrow(EmployeeService::employeeNotFound);
        Department target = departments.findById(updated.departmentId())
                .orElseThrow(EmployeeService::departmentNotFound);
        if (!existing.departmentId().equals(updated.departmentId())) {
            requireActiveDepartment(target);
        }
        Employee saved = employees.save(updated);
        LOGGER.info("Empleado {} actualizado", id);
        return details(saved, target, BusinessDates.today(clock));
    }

    private static EmployeeDetails details(Employee employee, Department department, LocalDate today) {
        return new EmployeeDetails(employee, department.name(), employee.statusAt(today));
    }

    private static void requireActiveDepartment(Department department) {
        if (!department.active()) {
            throw new WorkforceException(WorkforceError.DEPARTMENT_INACTIVE,
                    "Employees cannot be assigned to an inactive department.");
        }
    }

    private static WorkforceException employeeNotFound() {
        return new WorkforceException(WorkforceError.EMPLOYEE_NOT_FOUND, "Employee was not found.");
    }

    private static WorkforceException departmentNotFound() {
        return new WorkforceException(WorkforceError.DEPARTMENT_NOT_FOUND, "Department was not found.");
    }
}
