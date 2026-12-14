package ru.team1.text2sql.identity.api;

import java.util.Set;
import java.util.UUID;

/**
 * Сотрудник, от имени которого выполняется запрос. Атрибуты берутся из JWT, идентификатор — из БД приложения.
 */
public record AuthenticatedUser(
        UUID id,
        String login,
        String fullName,
        String department,
        String position,
        Integer grade,
        Set<UserRole> roles) {

    public AuthenticatedUser {
        roles = Set.copyOf(roles);
    }

    public boolean hasRole(UserRole role) {
        return roles.contains(role);
    }
}
