package com.abacus.scenario.adapter.out.persistence;

import com.abacus.scenario.application.port.out.ScenarioRepository;
import com.abacus.scenario.domain.Scenario;
import com.abacus.scenario.domain.ScenarioError;
import com.abacus.scenario.domain.ScenarioException;
import java.util.List;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
public class ScenarioJpaAdapter implements ScenarioRepository {
    private final ScenarioSpringDataRepository repository;

    public ScenarioJpaAdapter(ScenarioSpringDataRepository repository) { this.repository = repository; }

    @Override
    public List<Scenario> findAll() {
        return repository.findAllByOrderByCreatedAtDescIdDesc().stream().map(ScenarioEntity::toDomain).toList();
    }

    @Override
    public Optional<Scenario> findById(Long id) { return repository.findById(id).map(ScenarioEntity::toDomain); }

    @Override
    public Scenario save(Scenario scenario) {
        try {
            return repository.saveAndFlush(ScenarioEntity.from(scenario)).toDomain();
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (!(cause instanceof ConstraintViolationException violation)) continue;
                String constraint = violation.getConstraintName();
                if ("adjustments_one_salary_increase".equals(constraint)) {
                    throw new ScenarioException(ScenarioError.SALARY_INCREASE_EXISTS,
                            "Only one salary increase is allowed per scenario and budget year.");
                }
                if ("adjustments_one_individual_per_date".equals(constraint) || "adjustments_one_termination".equals(constraint)) {
                    throw new ScenarioException(ScenarioError.ADJUSTMENT_CONFLICT,
                            "The adjustment conflicts with another employee adjustment.");
                }
            }
            throw exception;
        }
    }
}
