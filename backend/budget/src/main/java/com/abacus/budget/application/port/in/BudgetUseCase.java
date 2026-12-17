package com.abacus.budget.application.port.in;

import com.abacus.budget.application.BudgetDetails;
import com.abacus.budget.application.BudgetPreparation;
import com.abacus.budget.domain.Budget;
import com.abacus.budget.domain.CostBreakdown;
import java.math.BigDecimal;
import java.util.List;

public interface BudgetUseCase {

    List<Budget> listBudgets();

    BudgetDetails getBudget(Long id);

    Budget getSnapshot(Long id);

    BudgetDetails createBudget(Integer budgetYear, BigDecimal annualCostLimit, String description,
                              Long createdByUserId, String accessToken);

    BudgetPreparation preparation();

    CostBreakdown currentCosts(String accessToken);
}
