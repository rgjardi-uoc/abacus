package com.abacus.budget.application.port.out;

import com.abacus.budget.domain.Budget;
import java.util.List;
import java.util.Optional;

public interface BudgetRepository {

    List<Budget> findAll();

    Optional<Budget> findById(Long id);

    Budget save(Budget budget);
}
