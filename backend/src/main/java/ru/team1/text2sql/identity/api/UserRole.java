package ru.team1.text2sql.identity.api;

/**
 * Роли сервиса. Роль {@link #EMPLOYEE} есть у каждого пользователя realm, остальные назначаются в Keycloak.
 */
public enum UserRole {
    EMPLOYEE("employee"),
    DATA_STEWARD("data_steward"),
    SECURITY_ADMIN("security_admin");

    private final String value;

    UserRole(String value) {
        this.value = value;
    }

    /** Имя роли в Keycloak и в контракте. */
    public String value() {
        return value;
    }

    /** Имя полномочия Spring Security. */
    public String authority() {
        return "ROLE_" + name();
    }
}
