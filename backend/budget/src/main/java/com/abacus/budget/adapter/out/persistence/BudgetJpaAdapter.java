package com.abacus.budget.adapter.out.persistence;

import com.abacus.budget.application.port.out.BudgetRepository;
import com.abacus.budget.domain.Budget;
import com.abacus.budget.domain.BudgetError;
import com.abacus.budget.domain.BudgetException;
import java.util.List;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
public class BudgetJpaAdapter implements BudgetRepository {

    private final BudgetSpringDataRepository repository;

    public BudgetJpaAdapter(BudgetSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Budget> findAll() {
        return repository.findAllByOrderByBudgetYearDesc().stream().map(BudgetEntity::toDomain).toList();
    }

    @Override
    public Optional<Budget> findById(Long id) {
        return repository.findById(id).map(BudgetEntity::toDomain);
    }

    @Override
    public boolean existsByBudgetYear(int budgetYear) {
        return repository.existsByBudgetYear(budgetYear);
    }

    @Override
    public Budget save(Budget budget) {
        try {
            return repository.saveAndFlush(BudgetEntity.from(budget)).toDomain();
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && "budgets_budget_year_key".equals(violation.getConstraintName())) {
                    throw new BudgetException(BudgetError.BUDGET_YEAR_EXISTS, "A budget for this year already exists.");
                }
            }
            throw exception;
        }
    }
}
