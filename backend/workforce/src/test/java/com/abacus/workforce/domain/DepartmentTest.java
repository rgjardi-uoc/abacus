package com.abacus.workforce.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class DepartmentTest {

    @Test
    void normalizesCodeAndPreservesNameCase() {
        Department department = new Department(null, " ops ", "  Operaciones Norte  ", true);

        assertThat(department.code()).isEqualTo("OPS");
        assertThat(department.name()).isEqualTo("Operaciones Norte");
    }

    @Test
    void rejectsBlankOrOversizedDepartmentFields() {
        assertInvalid(() -> new Department(null, " ", "Operations", true), "code");
        assertInvalid(() -> new Department(null, "x".repeat(21), "Operations", true), "code");
        assertInvalid(() -> new Department(null, "OPS", " ", true), "name");
        assertInvalid(() -> new Department(null, "OPS", "x".repeat(121), true), "name");
    }

    private static void assertInvalid(Runnable action, String field) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(WorkforceException.class, exception -> {
            assertThat(exception.code()).isEqualTo(WorkforceError.VALIDATION_ERROR);
            assertThat(exception.fieldErrors()).containsKey(field);
        });
    }
}
