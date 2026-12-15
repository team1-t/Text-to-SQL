#!/usr/bin/env bash
# Роли и схема DWH для локального стенда. Выполняется один раз при создании тома.
# Роли соответствуют docs/architecture/data-platform.md: dwh_writer — загрузка витрин (каталог Trino dwh_write),
# dwh_reader — запросы сотрудников, только SELECT (каталог Trino dwh).
set -euo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v dwh_writer_password="$DWH_WRITER_PASSWORD" \
  -v dwh_reader_password="$DWH_READER_PASSWORD" <<'SQL'
CREATE ROLE dwh_writer LOGIN PASSWORD :'dwh_writer_password';
CREATE ROLE dwh_reader LOGIN PASSWORD :'dwh_reader_password';

-- По умолчанию PUBLIC может создавать временные таблицы; читателю оставляем только подключение.
REVOKE ALL ON DATABASE dwh FROM PUBLIC;
GRANT CONNECT ON DATABASE dwh TO dwh_writer, dwh_reader;
REVOKE ALL ON SCHEMA public FROM PUBLIC;

CREATE SCHEMA hr;
COMMENT ON SCHEMA hr IS 'Витрины по персоналу';
GRANT USAGE, CREATE ON SCHEMA hr TO dwh_writer;
GRANT USAGE ON SCHEMA hr TO dwh_reader;
ALTER DEFAULT PRIVILEGES FOR ROLE dwh_writer IN SCHEMA hr GRANT SELECT ON TABLES TO dwh_reader;
SQL
