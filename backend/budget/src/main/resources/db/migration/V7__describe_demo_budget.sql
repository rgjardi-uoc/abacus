UPDATE budgets
SET description = 'Presupuesto inicial'
WHERE id = 101 AND budget_year = 2028 AND description IS NULL;
