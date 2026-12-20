package com.abacus.scenario.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class BudgetSnapshotTest {
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " \t ")
    void treatsAnOmittedOrBlankDescriptionAsAbsent(String description) {
        assertThat(snapshot(description).description()).isNull();
    }

    @Test
    void acceptsTheDescriptionLimitAfterTrimmingSurroundingWhitespace() {
        String description = "A".repeat(150);

        assertThat(snapshot(" " + description + " ").description()).isEqualTo(description);
    }

    @Test
    void rejectsADescriptionBeyondTheSupportedLength() {
        assertInvalid("description", () -> snapshot("A".repeat(151)));
    }

    @Test
    void rejectsAnEmployeeWhoseFrozenTerminationPrecedesTheBudgetYear() {
        SnapshotEmployee employee = employee(LocalDate.of(2026, 12, 31));

        assertInvalid("lines", () -> new BudgetSnapshot(1L, 2027, new BigDecimal("50000"),
                new BigDecimal("30"), BigDecimal.ZERO, List.of(employee), null));
    }

    @Test
    void rejectsAZeroAnnualLimitEvenWhenTheCostIsZero() {
        assertInvalid("annualCostLimit", () -> new BudgetSnapshot(1L, 2027, BigDecimal.ZERO,
                new BigDecimal("30"), BigDecimal.ZERO, List.of(employee(null)), null));
    }

    private static BudgetSnapshot snapshot(String description) {
        return new BudgetSnapshot(1L, 2027, new BigDecimal("50000"), new BigDecimal("30"),
                new BigDecimal("41600"), List.of(employee(null)), description);
    }

    private static SnapshotEmployee employee(LocalDate terminationDate) {
        return new SnapshotEmployee(1L, "Marta García", 10L, "Tecnología", new BigDecimal("30000"),
                new BigDecimal("2000"), new BigDecimal("100"), LocalDate.of(2020, 1, 1), terminationDate);
    }

    private static void assertInvalid(String field, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(ScenarioException.class, error -> {
            assertThat(error.code()).isEqualTo(ScenarioError.VALIDATION_ERROR);
            assertThat(error.fieldErrors()).containsOnlyKeys(field);
        });
    }
}
