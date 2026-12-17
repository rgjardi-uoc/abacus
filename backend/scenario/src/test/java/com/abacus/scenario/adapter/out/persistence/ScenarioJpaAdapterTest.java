package com.abacus.scenario.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.abacus.scenario.domain.Scenario;
import com.abacus.scenario.domain.ScenarioError;
import com.abacus.scenario.domain.ScenarioException;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class ScenarioJpaAdapterTest {
    @Mock
    ScenarioSpringDataRepository repository;

    private ScenarioJpaAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new ScenarioJpaAdapter(repository);
    }

    @ParameterizedTest
    @MethodSource("adjustmentConstraints")
    void translatesNestedAdjustmentConstraintFailuresToTheirFunctionalError(String constraint, ScenarioError expected) {
        DataIntegrityViolationException failure = new DataIntegrityViolationException("Flush failed",
                new IllegalStateException("Persistence failed", violation(constraint)));
        when(repository.saveAndFlush(any())).thenThrow(failure);

        assertThatThrownBy(() -> adapter.save(scenario()))
                .isInstanceOfSatisfying(ScenarioException.class, error -> {
                    assertThat(error.code()).isEqualTo(expected);
                    assertThat(error.getMessage()).doesNotContain("Persistence failed", "duplicate key");
                });
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "scenarios_budget_id_check")
    void preservesIntegrityFailuresForUnrecognisedConstraints(String constraint) {
        DataIntegrityViolationException failure = new DataIntegrityViolationException("Flush failed", violation(constraint));
        when(repository.saveAndFlush(any())).thenThrow(failure);

        assertThatThrownBy(() -> adapter.save(scenario())).isSameAs(failure);
    }

    @Test
    void preservesIntegrityFailuresWithoutAHibernateConstraint() {
        DataIntegrityViolationException failure = new DataIntegrityViolationException("Invalid persisted value");
        when(repository.saveAndFlush(any())).thenThrow(failure);

        assertThatThrownBy(() -> adapter.save(scenario())).isSameAs(failure);
    }

    private static ConstraintViolationException violation(String constraint) {
        return new ConstraintViolationException("Constraint failed", new SQLException("duplicate key", "23505"), constraint);
    }

    private static Scenario scenario() {
        return new Scenario(1L, 10L, "Previsión", null, 2L, Instant.parse("2026-12-01T10:00:00Z"), List.of());
    }

    private static Stream<Arguments> adjustmentConstraints() {
        return Stream.of(
                Arguments.of("adjustments_one_salary_increase", ScenarioError.SALARY_INCREASE_EXISTS),
                Arguments.of("adjustments_one_individual_per_date", ScenarioError.ADJUSTMENT_CONFLICT),
                Arguments.of("adjustments_one_termination", ScenarioError.ADJUSTMENT_CONFLICT));
    }
}
