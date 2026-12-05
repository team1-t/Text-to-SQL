package ru.team1.text2sql.identity.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Учётные записи сотрудников в БД приложения.
 */
public interface UserAccounts {

    /** Устанавливает блокировку; возвращает идентификатор сотрудника или пустое значение, если логин не найден. */
    Optional<UUID> block(String login);

    /**
     * Сотрудники по логину в алфавитном порядке.
     *
     * @param query   подстрока логина или ФИО; null — без фильтра
     * @param blocked true — только заблокированные, false — только незаблокированные, null — все
     * @param cursor  значение {@code nextCursor} предыдущей страницы или null
     */
    UserAccountPage search(String query, Boolean blocked, String cursor, int limit);

    /** Снимает блокировку; возвращает идентификатор сотрудника или пустое значение, если логин не найден. */
    Optional<UUID> unblock(String login);
}
