package com.abacus.workforce.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.abacus.workforce.application.port.out.DepartmentRepository;
import com.abacus.workforce.application.port.out.EmployeeRepository;
import com.abacus.workforce.domain.Department;
import com.abacus.workforce.domain.Employee;
import com.abacus.workforce.domain.EmployeeData;
import com.abacus.workforce.domain.EmployeeStatus;
import com.abacus.workforce.domain.WorkforceError;
import com.abacus.workforce.domain.WorkforceException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @Mock
    EmployeeRepository employees;
    @Mock
    DepartmentRepository departments;

    private EmployeeService service;

    @BeforeEach
    void setUp() {
        service = new EmployeeService(employees, departments,
                Clock.fixed(Instant.parse("2026-12-01T23:30:00Z"), ZoneOffset.UTC));
    }

    @Test
    void createsUpcomingEmployeeInAnActiveDepartment() {
        when(departments.findById(1L)).thenReturn(Optional.of(department(1L, true)));
        when(employees.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        EmployeeDetails created = service.createEmployee(data(1L, TODAY.plusDays(1), null));

        assertThat(created.status()).isEqualTo(EmployeeStatus.UPCOMING);
        assertThat(created.departmentName()).isEqualTo("Department 1");
    }

    @Test
    void creationRejectsInactiveAndMissingDepartments() {
        when(departments.findById(1L)).thenReturn(Optional.of(department(1L, false)));

        assertFailure(() -> service.createEmployee(data(1L, TODAY, null)), WorkforceError.DEPARTMENT_INACTIVE);
        assertFailure(() -> service.createEmployee(data(99L, TODAY, null)), WorkforceError.DEPARTMENT_NOT_FOUND);
        verify(employees, never()).save(any());
    }

    @Test
    void historicalEmployeeCanBeEditedWithoutChangingItsInactiveDepartment() {
        Employee historical = data(1L, TODAY.minusYears(1), TODAY.minusDays(1)).toEmployee(10L);
        when(employees.findById(10L)).thenReturn(Optional.of(historical));
        when(departments.findById(1L)).thenReturn(Optional.of(department(1L, false)));
        when(employees.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        EmployeeDetails updated = service.updateEmployee(10L, data(1L, historical.hireDate(), historical.terminationDate()));

        assertThat(updated.status()).isEqualTo(EmployeeStatus.TERMINATED);
        assertThat(updated.employee().departmentId()).isEqualTo(1L);
    }

    @Test
    void employeeCanBeTransferredToAnActiveDepartment() {
        when(employees.findById(10L)).thenReturn(Optional.of(data(9L, TODAY, null).toEmployee(10L)));
        when(departments.findById(2L)).thenReturn(Optional.of(department(2L, true)));
        when(employees.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        EmployeeDetails updated = service.updateEmployee(10L, data(2L, TODAY, null));

        assertThat(updated.employee().departmentId()).isEqualTo(2L);
        assertThat(updated.departmentName()).isEqualTo("Department 2");
    }

    @Test
    void transferToInactiveDepartmentIsRejectedEvenForHistoricalEmployee() {
        when(employees.findById(10L))
                .thenReturn(Optional.of(data(1L, TODAY.minusYears(1), TODAY.minusDays(1)).toEmployee(10L)));
        when(departments.findById(2L)).thenReturn(Optional.of(department(2L, false)));

        assertFailure(() -> service.updateEmployee(10L, data(2L, TODAY.minusYears(1), TODAY.minusDays(1))),
                WorkforceError.DEPARTMENT_INACTIVE);
        verify(employees, never()).save(any());
    }

    @Test
    void terminationTodayIsPreservedAsAnActiveHistoricalRecord() {
        when(employees.findById(10L))
                .thenReturn(Optional.of(data(1L, TODAY.minusYears(1), null).toEmployee(10L)));
        when(departments.findById(1L)).thenReturn(Optional.of(department(1L, true)));
        when(employees.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        EmployeeDetails updated = service.updateEmployee(10L, data(1L, TODAY.minusYears(1), TODAY));

        assertThat(updated.employee().id()).isEqualTo(10L);
        assertThat(updated.employee().terminationDate()).isEqualTo(TODAY);
        assertThat(updated.status()).isEqualTo(EmployeeStatus.ACTIVE);
    }

    @Test
    void combinesSearchDepartmentAndStatusUsingBusinessDate() {
        when(employees.findAll("Marta García", 1L, EmployeeStatus.ACTIVE, TODAY))
                .thenReturn(List.of(data(1L, TODAY, null).toEmployee(10L)));
        when(departments.findAll()).thenReturn(List.of(department(1L, true)));

        List<EmployeeDetails> result = service.listEmployees(" Marta García ", 1L, EmployeeStatus.ACTIVE);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).departmentName()).isEqualTo("Department 1");
        assertThat(result.get(0).status()).isEqualTo(EmployeeStatus.ACTIVE);
    }

    @Test
    void missingEmployeeUsesStableNotFoundCode() {
        assertFailure(() -> service.getEmployee(99L), WorkforceError.EMPLOYEE_NOT_FOUND);
    }

    private static Department department(Long id, boolean active) {
        return new Department(id, "D" + id, "Department " + id, active);
    }

    private static EmployeeData data(Long departmentId, LocalDate hireDate, LocalDate terminationDate) {
        return new EmployeeData("Marta", "García", departmentId, "Engineer", new BigDecimal("30000.00"),
                new BigDecimal("2000.00"), new BigDecimal("100.00"), hireDate, terminationDate);
    }

    private static void assertFailure(Runnable action, WorkforceError code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(WorkforceException.class,
                exception -> assertThat(exception.code()).isEqualTo(code));
    }
}
