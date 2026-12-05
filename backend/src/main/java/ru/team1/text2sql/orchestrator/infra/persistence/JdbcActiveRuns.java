package ru.team1.text2sql.orchestrator.infra.persistence;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.team1.text2sql.orchestrator.api.ActiveRuns;

@Repository
class JdbcActiveRuns implements ActiveRuns {

    private final NamedParameterJdbcTemplate jdbc;

    JdbcActiveRuns(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<UUID, UUID> activeRunsByChat(Collection<UUID> chatIds) {
        Map<UUID, UUID> result = new HashMap<>();
        if (chatIds.isEmpty()) {
            return result;
        }
        jdbc.query(
                """
                SELECT chat_id, id FROM app.query_run
                WHERE chat_id IN (:chatIds)
                  AND status NOT IN ('SUCCEEDED', 'REFUSED', 'FAILED', 'CANCELLED', 'EXPIRED')
                """,
                new MapSqlParameterSource("chatIds", chatIds),
                rs -> {
                    result.put(rs.getObject("chat_id", UUID.class), rs.getObject("id", UUID.class));
                });
        return result;
    }
}
