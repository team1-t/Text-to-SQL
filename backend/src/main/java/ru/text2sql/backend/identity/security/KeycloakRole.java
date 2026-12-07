package ru.text2sql.backend.identity.security;

enum KeycloakRole {
    DATA_STEWARD("data_steward"),
    SECURITY_ADMIN("security_admin");

    private final String claimName;

    KeycloakRole(String claimName) {
        this.claimName = claimName;
    }

    String claimName() {
        return claimName;
    }
}
