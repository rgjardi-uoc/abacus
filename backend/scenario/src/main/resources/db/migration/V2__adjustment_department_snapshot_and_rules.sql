ALTER TABLE scenario_adjustments ALTER COLUMN hire_full_name TYPE VARCHAR(221);
ALTER TABLE scenario_adjustments ADD COLUMN hire_department_name VARCHAR(120);
ALTER TABLE scenario_adjustments ADD CONSTRAINT adjustments_hire_department_name CHECK (
    (adjustment_type = 'HIRE') = (hire_department_name IS NOT NULL)
);

CREATE UNIQUE INDEX adjustments_one_salary_increase ON scenario_adjustments (scenario_id)
    WHERE adjustment_type = 'SALARY_INCREASE';
CREATE UNIQUE INDEX adjustments_one_individual_per_date ON scenario_adjustments (scenario_id, source_employee_id, effective_date)
    WHERE source_employee_id IS NOT NULL;
CREATE UNIQUE INDEX adjustments_one_termination ON scenario_adjustments (scenario_id, source_employee_id)
    WHERE adjustment_type = 'TERMINATION';
