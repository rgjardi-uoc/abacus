CREATE UNIQUE INDEX departments_code_case_insensitive_unique ON departments (upper(code));
CREATE UNIQUE INDEX departments_name_case_insensitive_unique ON departments (upper(name));
