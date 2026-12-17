-- Executed by the official PostgreSQL image ONCE on a fresh, empty data volume.
-- DB_APP_PASSWORD is injected from the Kubernetes Secret, not hardcoded here.
\getenv app_password DB_APP_PASSWORD
\if :{?app_password}
\else
  \echo 'DB_APP_PASSWORD environment variable is missing'
  \quit 1
\endif
CREATE ROLE nexora_user WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION PASSWORD :'app_password';
REVOKE CONNECT ON DATABASE userdb FROM PUBLIC;
GRANT CONNECT ON DATABASE userdb TO nexora_user;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO nexora_user;
-- Flyway runs as postgres, which owns newly created application tables.
ALTER DEFAULT PRIVILEGES FOR ROLE postgres IN SCHEMA public
    GRANT SELECT,INSERT,UPDATE,DELETE ON TABLES TO nexora_user;
ALTER DEFAULT PRIVILEGES FOR ROLE postgres IN SCHEMA public
    GRANT USAGE,SELECT ON SEQUENCES TO nexora_user;
