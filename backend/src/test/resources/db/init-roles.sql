-- Роли и схема для интеграционных тестов; соответствуют deploy/postgres/initdb/01-app.sh.
CREATE ROLE app_owner LOGIN PASSWORD 'app_owner';
CREATE ROLE app_rw LOGIN PASSWORD 'app_rw';
CREATE SCHEMA app AUTHORIZATION app_owner;
GRANT USAGE ON SCHEMA app TO app_rw;
ALTER DEFAULT PRIVILEGES FOR ROLE app_owner IN SCHEMA app GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO app_rw;
ALTER DEFAULT PRIVILEGES FOR ROLE app_owner IN SCHEMA app GRANT USAGE, SELECT ON SEQUENCES TO app_rw;
