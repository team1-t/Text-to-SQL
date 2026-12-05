package ru.team1.text2sql.identity.infra.persistence;

import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.team1.text2sql.identity.api.UserAccount;
import ru.team1.text2sql.identity.api.UserAccountPage;
import ru.team1.text2sql.identity.api.UserAccounts;
import ru.team1.text2sql.shared.error.ApiException;

@Repository
public class JdbcUserAccounts implements UserAccounts {

    private final NamedParameterJdbcTemplate jdbc;

    JdbcUserAccounts(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Создаёт или обновляет копию профиля из токена. Подразделение, которого ещё нет в справочнике, добавляется
     * с кодом в качестве наименования.
     */
    @Transactional
    public SyncedUser sync(ProfileData profile) {
        if (profile.department() != null) {
            jdbc.update(
                    "INSERT INTO app.department (code, name) VALUES (:code, :code) ON CONFLICT (code) DO NOTHING",
                    new MapSqlParameterSource("code", profile.department()));
        }
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID())
                .addValue("sub", profile.subject())
                .addValue("login", profile.login())
                .addValue("fullName", profile.fullName())
                .addValue("department", profile.department())
                .addValue("position", profile.position())
                .addValue("grade", profile.grade())
                .addValue("now", Timestamp.from(Instant.now()))
                .addValue("authTime", profile.authTime() == null ? null : Timestamp.from(profile.authTime()));
        return jdbc.queryForObject(
                """
                INSERT INTO app.app_user (id, keycloak_sub, login, full_name, department_code, position, grade,
                                          attributes_seen_at, last_login_at)
                VALUES (:id, :sub, :login, :fullName, :department, :position, :grade, :now, :authTime)
                ON CONFLICT (keycloak_sub) DO UPDATE SET
                    login = EXCLUDED.login,
                    full_name = EXCLUDED.full_name,
                    department_code = EXCLUDED.department_code,
                    position = EXCLUDED.position,
                    grade = EXCLUDED.grade,
                    attributes_seen_at = EXCLUDED.attributes_seen_at,
                    last_login_at = COALESCE(EXCLUDED.last_login_at, app_user.last_login_at)
                RETURNING id, blocked_at IS NOT NULL AS blocked
                """,
                params,
                (rs, rowNum) -> new SyncedUser(rs.getObject("id", UUID.class), rs.getBoolean("blocked")));
    }

    @Override
    @Transactional
    public Optional<UUID> block(String login) {
        return setBlockedAt(login, Timestamp.from(Instant.now()));
    }

    @Override
    @Transactional
    public Optional<UUID> unblock(String login) {
        return setBlockedAt(login, null);
    }

    @Override
    @Transactional(readOnly = true)
    public UserAccountPage search(String query, Boolean blocked, String cursor, int limit) {
        StringBuilder sql = new StringBuilder(
                """
                SELECT login, full_name, department_code, position, grade, blocked_at, last_login_at
                FROM app.app_user
                WHERE true
                """);
        MapSqlParameterSource params = new MapSqlParameterSource("limit", limit + 1);
        if (query != null && !query.isBlank()) {
            sql.append(" AND (login ILIKE :pattern ESCAPE '\\' OR full_name ILIKE :pattern ESCAPE '\\')");
            params.addValue("pattern", "%" + escapeLike(query.strip()) + "%");
        }
        if (blocked != null) {
            sql.append(blocked ? " AND blocked_at IS NOT NULL" : " AND blocked_at IS NULL");
        }
        if (cursor != null && !cursor.isBlank()) {
            sql.append(" AND login > :after");
            params.addValue("after", decodeCursor(cursor));
        }
        sql.append(" ORDER BY login LIMIT :limit");

        List<UserAccount> rows = jdbc.query(sql.toString(), params, JdbcUserAccounts::toAccount);
        boolean hasMore = rows.size() > limit;
        List<UserAccount> page = hasMore ? rows.subList(0, limit) : rows;
        String nextCursor = hasMore ? encodeCursor(page.get(page.size() - 1).login()) : null;
        return new UserAccountPage(page, nextCursor);
    }

    private static UserAccount toAccount(ResultSet rs, int rowNum) throws SQLException {
        Timestamp blockedAt = rs.getTimestamp("blocked_at");
        Timestamp lastLoginAt = rs.getTimestamp("last_login_at");
        return new UserAccount(
                rs.getString("login"),
                rs.getString("full_name"),
                rs.getString("department_code"),
                rs.getString("position"),
                rs.getObject("grade", Integer.class),
                blockedAt == null ? null : blockedAt.toInstant(),
                lastLoginAt == null ? null : lastLoginAt.toInstant());
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static String encodeCursor(String login) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(login.getBytes(StandardCharsets.UTF_8));
    }

    private static String decodeCursor(String cursor) {
        try {
            return new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw ApiException.validation("cursor", "недопустимое значение курсора");
        }
    }

    private Optional<UUID> setBlockedAt(String login, Timestamp blockedAt) {
        List<UUID> ids = jdbc.queryForList(
                "UPDATE app.app_user SET blocked_at = :blockedAt WHERE login = :login RETURNING id",
                new MapSqlParameterSource().addValue("login", login).addValue("blockedAt", blockedAt),
                UUID.class);
        return ids.stream().findFirst();
    }

    /** Данные профиля, необходимые для синхронизации. */
    public interface ProfileData {
        UUID subject();

        String login();

        String fullName();

        String department();

        String position();

        Integer grade();

        Instant authTime();
    }
}
