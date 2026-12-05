package ru.team1.text2sql.audit.infra;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Locale;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.team1.text2sql.audit.api.AuditEntry;
import ru.team1.text2sql.audit.api.AuditLog;

@Repository
class JdbcAuditLog implements AuditLog {

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    JdbcAuditLog(NamedParameterJdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditEntry entry) {
        jdbc.update(
                """
                INSERT INTO app.audit_event (actor_id, run_id, event_type, outcome, object_type, object_id, details)
                VALUES (:actorId, :runId, :type, :outcome, :objectType, :objectId, CAST(:details AS jsonb))
                """,
                new MapSqlParameterSource()
                        .addValue("actorId", entry.actorId())
                        .addValue("runId", entry.runId())
                        .addValue("type", entry.type().value())
                        .addValue("outcome", entry.outcome().name().toLowerCase(Locale.ROOT))
                        .addValue("objectType", entry.objectType())
                        .addValue("objectId", entry.objectId())
                        .addValue("details", json(entry)));
    }

    private String json(AuditEntry entry) {
        try {
            return objectMapper.writeValueAsString(entry.details());
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Не удалось сериализовать сведения события аудита", e);
        }
    }
}
