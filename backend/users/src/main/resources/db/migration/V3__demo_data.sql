INSERT INTO users (full_name, username, email, password_hash, role)
VALUES (
    'Administrador de demostración',
    'admin',
    'admin@abacus.test',
    '$2a$12$LoP2sNbsvNk4j3IuDQoKdeRPIXGjyUQqFnnYqfsVWOQf6btn.wpzO',
    'ADMIN'
)
ON CONFLICT (email) DO UPDATE
SET username = EXCLUDED.username,
    password_hash = EXCLUDED.password_hash;
