#!/usr/bin/env bash
# Выдаёт токен доступа тестового пользователя локального Keycloak для Swagger UI и curl.
# Использование: scripts/dev-token.sh [логин]   (по умолчанию devhead)
# Пользователи: hrbp, devhead, developer, analyst, steward (data_steward), secadmin (security_admin).
set -euo pipefail

cd "$(dirname "$0")/.."
if [[ -f .env ]]; then
  set -a
  # shellcheck disable=SC1091
  source .env
  set +a
fi

login="${1:-devhead}"
keycloak="http://127.0.0.1:${KEYCLOAK_PORT:-8180}"

curl -sS --fail-with-body "$keycloak/realms/text2sql/protocol/openid-connect/token" \
  --data-urlencode grant_type=password \
  --data-urlencode client_id=text2sql-dev-cli \
  --data-urlencode "username=$login" \
  --data-urlencode "password=${DEV_USER_PASSWORD:?задайте DEV_USER_PASSWORD в .env}" \
  --data-urlencode scope=openid \
  | python3 -c 'import json, sys; print(json.load(sys.stdin)["access_token"])'
