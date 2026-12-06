package com.abacus.budget.application;

import com.abacus.budget.domain.Budget;
import com.abacus.budget.domain.CostBreakdown;

public record BudgetDetails(Budget budget, CostBreakdown costs) {
}
