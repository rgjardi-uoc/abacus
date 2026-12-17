INSERT INTO budgets (
    id, budget_year, annual_cost_limit, applied_employer_contribution_percentage,
    total_annual_cost, created_by_user_id
)
OVERRIDING SYSTEM VALUE
VALUES (101, 2028, 420000.00, 30.00, 375635.00, 1);

INSERT INTO budget_lines (
    budget_id, source_employee_id, employee_full_name, source_department_id, department_name,
    annual_gross_salary, annual_salary_supplements, workload_percentage, hire_date, termination_date
)
VALUES
    (101, 1, 'Marta García', 1, 'Operaciones', 30000.00, 2000.00, 100.00, DATE '2026-01-01', NULL),
    (101, 2, 'Ana Ruiz', 2, 'Tecnología', 30000.00, 2000.00, 50.00, DATE '2026-01-01', NULL),
    (101, 101, 'Luis Moreno', 101, 'Comercial', 36000.00, 4000.00, 100.00, DATE '2025-03-01', NULL),
    (101, 102, 'Lucía Soler', 102, 'Recursos Humanos', 32000.00, 1500.00, 100.00, DATE '2024-09-16', NULL),
    (101, 103, 'Carlos Vidal', 103, 'Finanzas', 42000.00, 3000.00, 100.00, DATE '2023-02-01', NULL),
    (101, 104, 'Sara Ramos', 2, 'Tecnología', 48000.00, 5000.00, 80.00, DATE '2025-05-01', NULL),
    (101, 105, 'Pablo Martín', 1, 'Operaciones', 24000.00, 0.00, 75.00, DATE '2026-03-16', NULL),
    (101, 106, 'Nuria Costa', 101, 'Comercial', 28000.00, 2500.00, 60.00, DATE '2026-06-01', NULL),
    (101, 108, 'Elena Ferrer', 102, 'Recursos Humanos', 27000.00, 500.00, 50.00, DATE '2027-02-15', NULL),
    (101, 109, 'Marcos Gil', 101, 'Comercial', 29000.00, 1000.00, 100.00, DATE '2027-07-01', NULL);

SELECT setval(pg_get_serial_sequence('budgets', 'id'), (SELECT MAX(id) FROM budgets));
