package ru.team1.text2sql.identity.infra.security;

import java.time.Instant;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;
import ru.team1.text2sql.identity.infra.persistence.JdbcUserAccounts;

/**
 * Профиль сотрудника из токена Keycloak. Атрибуты {@code department}, {@code position}, {@code grade} добавляются
 * в токен мапперами атрибутов пользователя.
 */
record TokenProfile(
        UUID subject,
        String login,
        String fullName,
        String department,
        String position,
        Integer grade,
        Instant authTime) implements JdbcUserAccounts.ProfileData {

    static TokenProfile from(Jwt jwt) {
        UUID subject;
        try {
            subject = UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new InvalidTokenProfileException("Токен не содержит идентификатор пользователя");
        }
        String login = jwt.getClaimAsString("preferred_username");
        if (login == null || login.isBlank()) {
            throw new InvalidTokenProfileException("Токен не содержит логин пользователя");
        }
        String fullName = jwt.getClaimAsString("name");
        return new TokenProfile(
                subject,
                login,
                fullName == null || fullName.isBlank() ? login : fullName,
                blankToNull(jwt.getClaimAsString("department")),
                blankToNull(jwt.getClaimAsString("position")),
                grade(jwt.getClaim("grade")),
                jwt.getClaimAsInstant("auth_time"));
    }

    private static Integer grade(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Integer.valueOf(text.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    static final class InvalidTokenProfileException extends RuntimeException {
        InvalidTokenProfileException(String message) {
            super(message);
        }
    }
}
