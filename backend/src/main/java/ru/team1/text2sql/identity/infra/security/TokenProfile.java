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
            String value = jwt.getSubject();
            subject = UUID.fromString(value);
            if (!subject.toString().equalsIgnoreCase(value)) {
                throw new IllegalArgumentException("Invalid UUID representation");
            }
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new InvalidTokenProfileException("Токен не содержит идентификатор пользователя");
        }
        String login = jwt.getClaimAsString("preferred_username");
        if (!validLogin(login)) {
            throw new InvalidTokenProfileException("Токен не содержит допустимый логин пользователя");
        }
        String fullName = profileText(jwt, "name", 200);
        return new TokenProfile(
                subject,
                login,
                fullName == null ? login : fullName,
                profileText(jwt, "department", 32),
                profileText(jwt, "position", 64),
                grade(jwt.getClaim("grade")),
                jwt.getClaimAsInstant("auth_time"));
    }

    static boolean validLogin(Object claim) {
        return claim instanceof String login && !login.isBlank() && fits(login, 64);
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

    private static String profileText(Jwt jwt, String claim, int maxLength) {
        Object value = jwt.getClaims().get(claim);
        if (value == null || value instanceof String text && text.isBlank()) {
            return null;
        }
        if (value instanceof String text && fits(text, maxLength)) {
            return text;
        }
        throw new InvalidTokenProfileException("Токен содержит недопустимые атрибуты профиля");
    }

    private static boolean fits(String value, int maxLength) {
        return value.indexOf('\0') == -1 && value.codePointCount(0, value.length()) <= maxLength;
    }

    static final class InvalidTokenProfileException extends RuntimeException {
        InvalidTokenProfileException(String message) {
            super(message);
        }
    }
}
