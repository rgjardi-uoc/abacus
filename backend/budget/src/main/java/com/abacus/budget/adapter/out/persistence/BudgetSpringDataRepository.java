package com.abacus.budget.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BudgetSpringDataRepository extends JpaRepository<BudgetEntity, Long> {

    @EntityGraph(attributePaths = "lines")
    List<BudgetEntity> findAllByOrderByBudgetYearDesc();

    @Override
    @EntityGraph(attributePaths = "lines")
    Optional<BudgetEntity> findById(Long id);

    boolean existsByBudgetYear(int budgetYear);
}
