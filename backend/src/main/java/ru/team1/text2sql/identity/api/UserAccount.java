package ru.team1.text2sql.identity.api;

import java.time.Instant;

/** Копия профиля сотрудника в БД приложения; источником атрибутов для решений о доступе остаётся токен. */
public record UserAccount(
        String login,
        String fullName,
        String department,
        String position,
        Integer grade,
        Instant blockedAt,
        Instant lastLoginAt) {}
