\getenv app_owner_password APP_OWNER_PASSWORD
\getenv app_rw_password APP_RW_PASSWORD

CREATE ROLE app_owner LOGIN PASSWORD :'app_owner_password';
CREATE ROLE app_rw LOGIN PASSWORD :'app_rw_password';

CREATE SCHEMA app AUTHORIZATION app_owner;
GRANT USAGE ON SCHEMA app TO app_rw;
