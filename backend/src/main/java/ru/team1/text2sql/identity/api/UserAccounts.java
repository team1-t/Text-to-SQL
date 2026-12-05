package ru.team1.text2sql.identity.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Учётные записи сотрудников в БД приложения.
 */
public interface UserAccounts {

    /** Устанавливает блокировку; возвращает идентификатор сотрудника или пустое значение, если логин не найден. */
    Optional<UUID> block(String login);

    /** Снимает блокировку; возвращает идентификатор сотрудника или пустое значение, если логин не найден. */
    Optional<UUID> unblock(String login);
}
