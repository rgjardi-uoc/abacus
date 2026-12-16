INSERT INTO users (id, full_name, username, email, password_hash, role, is_active)
OVERRIDING SYSTEM VALUE
VALUES
    (101, 'Alicia Serrano', 'rrhh', 'rrhh@abacus.test',
        '$2a$12$KV7.E3O8eMJRdc23yUK/WeTK7Rc/YK7GlxPAZvjk2TxxU8OlgxJTW', 'RRHH', TRUE),
    (102, 'Javier Molina', 'rrhh.inactivo', 'rrhh.inactivo@abacus.test',
        '$2a$12$KV7.E3O8eMJRdc23yUK/WeTK7Rc/YK7GlxPAZvjk2TxxU8OlgxJTW', 'RRHH', FALSE);

SELECT setval(pg_get_serial_sequence('users', 'id'), (SELECT MAX(id) FROM users));
