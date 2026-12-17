package com.abacus.scenario.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScenarioSpringDataRepository extends JpaRepository<ScenarioEntity, Long> {
    @EntityGraph(attributePaths = "adjustments")
    List<ScenarioEntity> findAllByOrderByCreatedAtDescIdDesc();

    @Override
    @EntityGraph(attributePaths = "adjustments")
    Optional<ScenarioEntity> findById(Long id);
}
