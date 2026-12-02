CREATE TABLE departments (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code VARCHAR(20) NOT NULL UNIQUE CHECK (btrim(code) <> ''),
    name VARCHAR(120) NOT NULL UNIQUE CHECK (btrim(name) <> ''),
    is_active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE employees (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name VARCHAR(80) NOT NULL CHECK (btrim(first_name) <> ''),
    last_name VARCHAR(140) NOT NULL CHECK (btrim(last_name) <> ''),
    department_id BIGINT NOT NULL REFERENCES departments (id),
    job_title VARCHAR(100) NOT NULL CHECK (btrim(job_title) <> ''),
    annual_gross_salary NUMERIC(12,2) NOT NULL CHECK (annual_gross_salary >= 0),
    annual_salary_supplements NUMERIC(12,2) NOT NULL CHECK (annual_salary_supplements >= 0),
    workload_percentage NUMERIC(5,2) NOT NULL CHECK (workload_percentage BETWEEN 0 AND 100),
    hire_date DATE NOT NULL,
    termination_date DATE,
    CONSTRAINT employees_dates_valid CHECK (termination_date IS NULL OR termination_date >= hire_date)
);

CREATE INDEX employees_department_idx ON employees (department_id);
