INSERT INTO scenarios (id, budget_id, name, description, created_by_user_id)
OVERRIDING SYSTEM VALUE
VALUES
    (101, 101, 'Subida salarial del 3 %', 'Subida general sobre el salario base desde enero de 2028.', 1),
    (102, 101, 'Refuerzo de plantilla', 'Incorporaciones previstas en Comercial y Tecnología durante 2028.', 1),
    (103, 101, 'Reorganización del equipo', 'Ampliación de jornada en Tecnología y una baja prevista en Comercial.', 1),
    (104, 101, 'Plan combinado', 'Subida general, cambio de jornada, contratación y baja sobre el presupuesto de 2028.', 1);

INSERT INTO scenario_adjustments (
    scenario_id, adjustment_type, effective_date, salary_increase_percentage
)
VALUES
    (101, 'SALARY_INCREASE', DATE '2028-01-01', 3.00),
    (104, 'SALARY_INCREASE', DATE '2028-01-01', 3.00);

INSERT INTO scenario_adjustments (
    scenario_id, adjustment_type, effective_date, source_employee_id, new_workload_percentage
)
VALUES
    (103, 'WORKLOAD_CHANGE', DATE '2028-04-01', 104, 100.00),
    (104, 'WORKLOAD_CHANGE', DATE '2028-01-01', 2, 75.00);

INSERT INTO scenario_adjustments (scenario_id, adjustment_type, effective_date, source_employee_id)
VALUES
    (103, 'TERMINATION', DATE '2028-10-15', 101),
    (104, 'TERMINATION', DATE '2028-06-30', 105);

INSERT INTO scenario_adjustments (
    scenario_id, adjustment_type, effective_date, hire_full_name, hire_job_title,
    hire_department_id, hire_department_name, hire_annual_gross_salary,
    hire_annual_salary_supplements, hire_workload_percentage
)
VALUES
    (102, 'HIRE', DATE '2028-03-01', 'Adrián Torres', 'Gestor comercial', 101, 'Comercial', 30000.00, 2000.00, 100.00),
    (102, 'HIRE', DATE '2028-07-01', 'Clara Romero', 'Desarrolladora', 2, 'Tecnología', 38000.00, 1500.00, 100.00),
    (104, 'HIRE', DATE '2028-03-01', 'Raquel Santos', 'Técnica de selección', 102, 'Recursos Humanos', 30000.00, 2000.00, 50.00);

SELECT setval(pg_get_serial_sequence('scenarios', 'id'), (SELECT MAX(id) FROM scenarios));
