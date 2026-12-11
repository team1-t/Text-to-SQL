FROM quay.io/keycloak/keycloak:26.8.2

COPY themes/text2sql /opt/keycloak/themes/text2sql
COPY --from=frontend_styles theme.css auth-layout.css auth-credentials.css /opt/keycloak/themes/text2sql/login/resources/css/
