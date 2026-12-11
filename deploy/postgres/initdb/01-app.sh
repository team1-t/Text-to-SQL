#!/usr/bin/env bash
# Роли и схемы БД приложения для локального стенда. Выполняется один раз при создании тома PostgreSQL.
# Роли соответствуют docs/architecture/data-model.md: app_owner — миграции, app_rw — backend,
# ai_owner и ai_rw — AI-сервис.
set -euo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v app_owner_password="$DB_MIGRATION_PASSWORD" \
  -v app_rw_password="$DB_APP_PASSWORD" \
  -v ai_owner_password="$AI_DB_MIGRATION_PASSWORD" \
  -v ai_rw_password="$AI_DB_APP_PASSWORD" <<'SQL'
CREATE ROLE app_owner LOGIN PASSWORD :'app_owner_password';
CREATE ROLE app_rw LOGIN PASSWORD :'app_rw_password';
CREATE SCHEMA app AUTHORIZATION app_owner;
GRANT USAGE ON SCHEMA app TO app_rw;
ALTER DEFAULT PRIVILEGES FOR ROLE app_owner IN SCHEMA app GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO app_rw;
ALTER DEFAULT PRIVILEGES FOR ROLE app_owner IN SCHEMA app GRANT USAGE, SELECT ON SEQUENCES TO app_rw;

CREATE ROLE ai_owner LOGIN PASSWORD :'ai_owner_password';
CREATE ROLE ai_rw LOGIN PASSWORD :'ai_rw_password';
CREATE SCHEMA ai AUTHORIZATION ai_owner;
GRANT USAGE ON SCHEMA ai TO ai_rw;
CREATE EXTENSION IF NOT EXISTS vector SCHEMA ai;
ALTER DEFAULT PRIVILEGES FOR ROLE ai_owner IN SCHEMA ai GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO ai_rw;
ALTER DEFAULT PRIVILEGES FOR ROLE ai_owner IN SCHEMA ai GRANT USAGE, SELECT ON SEQUENCES TO ai_rw;

REVOKE ALL ON SCHEMA public FROM PUBLIC;
SQL
