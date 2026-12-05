package ru.team1.text2sql.identity.infra.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ru.team1.text2sql.identity.api.UserAccounts;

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
