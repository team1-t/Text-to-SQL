#!/bin/sh
# Сертификат создаётся один раз и хранится в томе, файл паролей обновляется при каждом запуске из .env.
set -eu
umask 077
cd /run/trino-secrets

if [ ! -s trino.pem ] || [ ! -s ca.crt ]; then
  work="$(mktemp -d)"
  openssl req -x509 -newkey rsa:2048 -nodes -days 3650 -subj "/CN=Text-to-SQL local CA" \
    -addext "basicConstraints=critical,CA:TRUE" -addext "keyUsage=critical,keyCertSign" \
    -keyout "$work/ca.key" -out "$work/ca.crt" 2>/dev/null
  openssl req -x509 -newkey rsa:2048 -nodes -days 3650 -subj "/CN=trino" \
    -CA "$work/ca.crt" -CAkey "$work/ca.key" \
    -addext "basicConstraints=critical,CA:FALSE" -addext "extendedKeyUsage=serverAuth" \
    -addext "subjectAltName=DNS:trino,DNS:localhost,IP:127.0.0.1" \
    -keyout "$work/trino.key" -out "$work/trino.crt" 2>/dev/null
  cat "$work/trino.key" "$work/trino.crt" "$work/ca.crt" > trino.pem
  cp "$work/ca.crt" ca.crt
  rm -rf "$work"
fi

: > password.db.new
printf '%s' "$TRINO_PASSWORD" | htpasswd -i -B -C 10 password.db.new svc-text2sql
printf '%s' "$TRINO_ETL_PASSWORD" | htpasswd -i -B -C 10 password.db.new etl
mv password.db.new password.db

# Trino работает от пользователя 1000; сертификат удостоверяющего центра не секретен.
chown 1000:1000 trino.pem password.db ca.crt
chmod 755 .
chmod 444 ca.crt
