CREATE TABLE scenarios (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    budget_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL CHECK (btrim(name) <> ''),
    description TEXT,
    created_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX scenarios_budget_idx ON scenarios (budget_id);

CREATE TABLE scenario_adjustments (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    scenario_id BIGINT NOT NULL REFERENCES scenarios (id),
    adjustment_type VARCHAR(24) NOT NULL CHECK (adjustment_type IN ('SALARY_INCREASE', 'HIRE', 'TERMINATION', 'WORKLOAD_CHANGE')),
    effective_date DATE NOT NULL,
    source_employee_id BIGINT,
    salary_increase_percentage NUMERIC(6,2) CHECK (salary_increase_percentage > 0),
    new_workload_percentage NUMERIC(5,2) CHECK (new_workload_percentage BETWEEN 0 AND 100),
    hire_full_name VARCHAR(220) CHECK (btrim(hire_full_name) <> ''),
    hire_job_title VARCHAR(100) CHECK (btrim(hire_job_title) <> ''),
    hire_department_id BIGINT,
    hire_annual_gross_salary NUMERIC(12,2) CHECK (hire_annual_gross_salary >= 0),
    hire_annual_salary_supplements NUMERIC(12,2) CHECK (hire_annual_salary_supplements >= 0),
    hire_workload_percentage NUMERIC(5,2) CHECK (hire_workload_percentage BETWEEN 0 AND 100),
    CONSTRAINT adjustments_salary_fields CHECK (
        (adjustment_type = 'SALARY_INCREASE') = (salary_increase_percentage IS NOT NULL)
    ),
    CONSTRAINT adjustments_workload_fields CHECK (
        (adjustment_type = 'WORKLOAD_CHANGE') = (new_workload_percentage IS NOT NULL)
    ),
    CONSTRAINT adjustments_employee_fields CHECK (
        (adjustment_type IN ('TERMINATION', 'WORKLOAD_CHANGE')) = (source_employee_id IS NOT NULL)
    ),
    CONSTRAINT adjustments_hire_fields CHECK (
        CASE WHEN adjustment_type = 'HIRE' THEN
            hire_full_name IS NOT NULL AND hire_job_title IS NOT NULL AND hire_department_id IS NOT NULL
            AND hire_annual_gross_salary IS NOT NULL AND hire_annual_salary_supplements IS NOT NULL
            AND hire_workload_percentage IS NOT NULL
        ELSE
            num_nonnulls(hire_full_name, hire_job_title, hire_department_id, hire_annual_gross_salary,
                hire_annual_salary_supplements, hire_workload_percentage) = 0
        END
    )
);

CREATE INDEX scenario_adjustments_scenario_idx ON scenario_adjustments (scenario_id);
