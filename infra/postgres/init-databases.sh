#!/bin/sh
set -eu

psql --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" --set=ON_ERROR_STOP=1 \
  --set=users_password="$USERS_DB_PASSWORD" \
  --set=workforce_password="$WORKFORCE_DB_PASSWORD" \
  --set=budget_password="$BUDGET_DB_PASSWORD" \
  --set=scenario_password="$SCENARIO_DB_PASSWORD" <<'SQL'
CREATE ROLE abacus_users LOGIN PASSWORD :'users_password';
CREATE ROLE abacus_workforce LOGIN PASSWORD :'workforce_password';
CREATE ROLE abacus_budget LOGIN PASSWORD :'budget_password';
CREATE ROLE abacus_scenario LOGIN PASSWORD :'scenario_password';

CREATE DATABASE users OWNER abacus_users;
CREATE DATABASE workforce OWNER abacus_workforce;
CREATE DATABASE budget OWNER abacus_budget;
CREATE DATABASE scenario OWNER abacus_scenario;

REVOKE ALL ON DATABASE users FROM PUBLIC;
REVOKE ALL ON DATABASE workforce FROM PUBLIC;
REVOKE ALL ON DATABASE budget FROM PUBLIC;
REVOKE ALL ON DATABASE scenario FROM PUBLIC;

\connect users
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT ALL ON SCHEMA public TO abacus_users;

\connect workforce
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT ALL ON SCHEMA public TO abacus_workforce;

\connect budget
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT ALL ON SCHEMA public TO abacus_budget;

\connect scenario
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT ALL ON SCHEMA public TO abacus_scenario;
SQL

printf '%s\n' 'Bases de datos y usuarios de servicio preparados.'
