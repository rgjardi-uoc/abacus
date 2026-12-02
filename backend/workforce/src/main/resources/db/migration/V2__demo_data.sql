INSERT INTO departments (code, name)
VALUES ('OPS', 'Operaciones'), ('TEC', 'Tecnología')
ON CONFLICT DO NOTHING;

INSERT INTO employees (
    first_name, last_name, department_id, job_title,
    annual_gross_salary, annual_salary_supplements, workload_percentage, hire_date
)
SELECT demo.first_name, demo.last_name, department.id, demo.job_title,
       demo.salary, demo.supplements, demo.workload, demo.hire_date
FROM (
    VALUES
        ('Marta', 'García', 'OPS', 'Técnica de operaciones', 30000.00, 2000.00, 100.00, DATE '2026-01-01'),
        ('Ana', 'Ruiz', 'TEC', 'Analista', 30000.00, 2000.00, 50.00, DATE '2026-01-01')
) AS demo(first_name, last_name, department_code, job_title, salary, supplements, workload, hire_date)
JOIN departments AS department ON department.code = demo.department_code
WHERE NOT EXISTS (SELECT 1 FROM employees);
