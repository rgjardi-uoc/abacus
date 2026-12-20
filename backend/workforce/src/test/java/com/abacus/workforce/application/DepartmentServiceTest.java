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
import com.abacus.workforce.domain.WorkforceError;
import com.abacus.workforce.domain.WorkforceException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DepartmentServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @Mock
    DepartmentRepository departments;
    @Mock
    EmployeeRepository employees;

    private DepartmentService service;

    @BeforeEach
    void setUp() {
        service = new DepartmentService(departments, employees,
                Clock.fixed(Instant.parse("2026-12-01T23:30:00Z"), ZoneOffset.UTC));
    }

    @Test
    void createsActiveDepartmentWithNormalizedCodeAndTrimmedName() {
        when(departments.save(any())).thenAnswer(invocation -> {
            Department value = invocation.getArgument(0);
            return new Department(1L, value.code(), value.name(), value.active());
        });

        DepartmentDetails created = service.createDepartment(" ops ", " Operaciones ");

        assertThat(created.department()).isEqualTo(new Department(1L, "OPS", "Operaciones", true));
        assertThat(created.activeEmployeeCount()).isZero();
        verify(departments).findByCodeIgnoreCase("OPS");
        verify(departments).findByNameIgnoreCase("Operaciones");
    }

    @Test
    void duplicateCodeIsRejectedBeforeSaving() {
        when(departments.findByCodeIgnoreCase("OPS"))
                .thenReturn(Optional.of(new Department(1L, "OPS", "Operaciones", true)));

        assertFailure(() -> service.createDepartment(" ops ", "Another"), WorkforceError.DEPARTMENT_CODE_EXISTS);
        verify(departments, never()).save(any());
    }

    @Test
    void duplicateNameIsRejectedIgnoringCase() {
        when(departments.findByNameIgnoreCase("operaciones"))
                .thenReturn(Optional.of(new Department(1L, "OPS", "Operaciones", true)));

        assertFailure(() -> service.createDepartment("OTHER", " operaciones "), WorkforceError.DEPARTMENT_NAME_EXISTS);
        verify(departments, never()).save(any());
    }

    @Test
    void employeesActiveTodayBlockDeactivationUsingMadridDate() {
        when(departments.findById(1L)).thenReturn(Optional.of(new Department(1L, "OPS", "Operaciones", true)));
        when(employees.countActiveByDepartment(1L, TODAY)).thenReturn(1L);

        assertFailure(() -> service.updateDepartment(1L, "OPS", "Operaciones", false),
                WorkforceError.DEPARTMENT_HAS_ACTIVE_EMPLOYEES);
        verify(departments, never()).save(any());
    }

    @Test
    void departmentWithoutEmployeesActiveTodayCanBeDeactivated() {
        when(departments.findById(1L)).thenReturn(Optional.of(new Department(1L, "OPS", "Operaciones", true)));
        when(departments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        DepartmentDetails updated = service.updateDepartment(1L, "OPS", "Operaciones", false);

        assertThat(updated.department().active()).isFalse();
        assertThat(updated.activeEmployeeCount()).isZero();
        verify(employees).countActiveByDepartment(1L, TODAY);
    }

    @Test
    void editingAnAlreadyInactiveDepartmentDoesNotApplyDeactivationRuleAgain() {
        when(departments.findById(1L)).thenReturn(Optional.of(new Department(1L, "OPS", "Operaciones", false)));
        when(employees.countActiveByDepartment(1L, TODAY)).thenReturn(1L);
        when(departments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.updateDepartment(1L, "OPS", "Nuevo nombre", false).department().name())
                .isEqualTo("Nuevo nombre");
    }

    @Test
    void listsDepartmentsWithActiveCountsIncludingZero() {
        when(departments.findAll()).thenReturn(List.of(
                new Department(1L, "OPS", "Operaciones", true),
                new Department(2L, "TEC", "Tecnología", false)));
        when(employees.countActiveByDepartment(TODAY)).thenReturn(Map.of(1L, 3L));

        assertThat(service.listDepartments()).extracting(DepartmentDetails::activeEmployeeCount)
                .containsExactly(3L, 0L);
    }

    @Test
    void missingDepartmentUsesStableNotFoundCode() {
        assertFailure(() -> service.getDepartment(99L), WorkforceError.DEPARTMENT_NOT_FOUND);
    }

    private static void assertFailure(Runnable action, WorkforceError code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(WorkforceException.class,
                exception -> assertThat(exception.code()).isEqualTo(code));
    }
}
