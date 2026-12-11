-- Runs once, on the first start of the postgres container (empty data volume).
-- One database and one login per service; a service can only reach its own database.
-- Passwords come from .env through the container's environment (psql \getenv, PostgreSQL 15+),
-- so no secret is written in this file. To re-run it: docker compose down -v.

\set ON_ERROR_STOP on

\getenv identity_password IDENTITY_DB_PASSWORD
\getenv catalog_password CATALOG_DB_PASSWORD
\getenv booking_password BOOKING_DB_PASSWORD
\getenv notification_password NOTIFICATION_DB_PASSWORD

CREATE USER identity_user WITH PASSWORD :'identity_password';
CREATE USER catalog_user WITH PASSWORD :'catalog_password';
CREATE USER booking_user WITH PASSWORD :'booking_password';
CREATE USER notification_user WITH PASSWORD :'notification_password';

-- The owner of a database owns its public schema (pg_database_owner), so Flyway can create tables.
CREATE DATABASE identity_db OWNER identity_user;
CREATE DATABASE catalog_db OWNER catalog_user;
CREATE DATABASE booking_db OWNER booking_user;
CREATE DATABASE notification_db OWNER notification_user;

-- By default every role may CONNECT to every database; take that away.
REVOKE ALL ON DATABASE identity_db FROM PUBLIC;
REVOKE ALL ON DATABASE catalog_db FROM PUBLIC;
REVOKE ALL ON DATABASE booking_db FROM PUBLIC;
REVOKE ALL ON DATABASE notification_db FROM PUBLIC;
