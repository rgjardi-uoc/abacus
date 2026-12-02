INSERT INTO cost_settings (employer_contribution_percentage)
SELECT 30.00
WHERE NOT EXISTS (SELECT 1 FROM cost_settings);
