package ru.team1.text2sql.access.infra.persistence;

import java.util.Locale;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.team1.text2sql.access.domain.AccessRevisions;

@Repository
class JdbcAccessRevisions implements AccessRevisions {

    private final NamedParameterJdbcTemplate jdbc;

    JdbcAccessRevisions(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long increment(Reason reason, UUID changedBy) {
        Long id = jdbc.queryForObject(
                "INSERT INTO app.access_revision (reason, changed_by) VALUES (:reason, :changedBy) RETURNING id",
                new MapSqlParameterSource()
                        .addValue("reason", reason.name().toLowerCase(Locale.ROOT))
                        .addValue("changedBy", changedBy),
                Long.class);
        return id == null ? 0 : id;
    }
}
