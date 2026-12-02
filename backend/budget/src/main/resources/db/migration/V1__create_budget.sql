CREATE TABLE cost_settings (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY CHECK (id = 1),
    employer_contribution_percentage NUMERIC(5,2) NOT NULL CHECK (employer_contribution_percentage BETWEEN 0 AND 100),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE budgets (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    budget_year INTEGER NOT NULL UNIQUE CHECK (budget_year > 0),
    annual_cost_limit NUMERIC(14,2) NOT NULL CHECK (annual_cost_limit > 0),
    applied_employer_contribution_percentage NUMERIC(5,2) NOT NULL CHECK (applied_employer_contribution_percentage BETWEEN 0 AND 100),
    total_annual_cost NUMERIC(14,2) NOT NULL CHECK (total_annual_cost >= 0),
    created_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE budget_lines (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    budget_id BIGINT NOT NULL REFERENCES budgets (id),
    source_employee_id BIGINT NOT NULL,
    employee_full_name VARCHAR(220) NOT NULL CHECK (btrim(employee_full_name) <> ''),
    source_department_id BIGINT NOT NULL,
    department_name VARCHAR(120) NOT NULL CHECK (btrim(department_name) <> ''),
    annual_gross_salary NUMERIC(12,2) NOT NULL CHECK (annual_gross_salary >= 0),
    annual_salary_supplements NUMERIC(12,2) NOT NULL CHECK (annual_salary_supplements >= 0),
    workload_percentage NUMERIC(5,2) NOT NULL CHECK (workload_percentage BETWEEN 0 AND 100),
    hire_date DATE NOT NULL,
    termination_date DATE,
    CONSTRAINT budget_lines_employee_unique UNIQUE (budget_id, source_employee_id),
    CONSTRAINT budget_lines_dates_valid CHECK (termination_date IS NULL OR termination_date >= hire_date)
);
