package com.abacus.budget.adapter.out.persistence;

import com.abacus.budget.application.port.out.BudgetRepository;
import com.abacus.budget.domain.Budget;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class BudgetJpaAdapter implements BudgetRepository {

    private final BudgetSpringDataRepository repository;

    public BudgetJpaAdapter(BudgetSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Budget> findAll() {
        return repository.findAllByOrderByBudgetYearDescCreatedAtDescIdDesc().stream().map(BudgetEntity::toDomain).toList();
    }

    @Override
    public Optional<Budget> findById(Long id) {
        return repository.findById(id).map(BudgetEntity::toDomain);
    }

    @Override
    public Budget save(Budget budget) {
        return repository.saveAndFlush(BudgetEntity.from(budget)).toDomain();
    }
}
