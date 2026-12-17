INSERT INTO departments (id, code, name, is_active)
OVERRIDING SYSTEM VALUE
VALUES
    (101, 'COM', 'Comercial', TRUE),
    (102, 'RRHH', 'Recursos Humanos', TRUE),
    (103, 'FIN', 'Finanzas', TRUE),
    (104, 'ARC', 'Archivo histórico', FALSE);

INSERT INTO employees (
    id, first_name, last_name, department_id, job_title,
    annual_gross_salary, annual_salary_supplements, workload_percentage,
    hire_date, termination_date
)
OVERRIDING SYSTEM VALUE
VALUES
    (101, 'Luis', 'Moreno', 101, 'Gestor comercial', 36000.00, 4000.00, 100.00, DATE '2025-03-01', NULL),
    (102, 'Lucía', 'Soler', 102, 'Técnica de recursos humanos', 32000.00, 1500.00, 100.00, DATE '2024-09-16', NULL),
    (103, 'Carlos', 'Vidal', 103, 'Responsable financiero', 42000.00, 3000.00, 100.00, DATE '2023-02-01', NULL),
    (104, 'Sara', 'Ramos', 2, 'Desarrolladora', 48000.00, 5000.00, 80.00, DATE '2025-05-01', NULL),
    (105, 'Pablo', 'Martín', 1, 'Operario', 24000.00, 0.00, 75.00, DATE '2026-03-16', NULL),
    (106, 'Nuria', 'Costa', 101, 'Ejecutiva comercial', 28000.00, 2500.00, 60.00, DATE '2026-06-01', NULL),
    (107, 'Diego', 'Navarro', 2, 'Técnico de soporte', 35000.00, 1000.00, 100.00, DATE '2026-01-01', DATE '2026-09-15'),
    (108, 'Elena', 'Ferrer', 102, 'Técnica de selección', 27000.00, 500.00, 50.00, DATE '2027-02-15', NULL),
    (109, 'Marcos', 'Gil', 101, 'Comercial', 29000.00, 1000.00, 100.00, DATE '2027-07-01', NULL),
    (110, 'Cristina', 'López', 104, 'Administrativa de archivo', 26000.00, 0.00, 100.00, DATE '2024-01-01', DATE '2025-12-31');

SELECT setval(pg_get_serial_sequence('departments', 'id'), (SELECT MAX(id) FROM departments));
SELECT setval(pg_get_serial_sequence('employees', 'id'), (SELECT MAX(id) FROM employees));
