# Локальная замена Docker secrets: выпускает сертификат Trino и файл паролей. На стенде не используется.
FROM alpine:3.22
RUN apk add --no-cache apache2-utils openssl
COPY generate.sh /usr/local/bin/generate.sh
ENTRYPOINT ["sh", "/usr/local/bin/generate.sh"]
