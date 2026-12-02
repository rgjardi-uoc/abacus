ALTER TABLE users
    ADD COLUMN username VARCHAR(80),
    ADD CONSTRAINT users_username_unique UNIQUE (username),
    ADD CONSTRAINT users_username_normalized CHECK (username = lower(btrim(username)) AND username <> '');
