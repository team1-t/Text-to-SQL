package ru.team1.text2sql.chat.infra.persistence;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.team1.text2sql.chat.domain.ChatCursor;
import ru.team1.text2sql.chat.domain.MessageStore;

@Repository
class JdbcMessageStore implements MessageStore {

    private final JdbcClient jdbc;

    JdbcMessageStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Message> findOwnedPage(UUID chatId, UUID ownerId, ChatCursor after, int limit) {
        String cursorFilter = after == null ? "" : "AND (m.created_at, m.id) > (:createdAt, :id)\n";
        var query = jdbc.sql("""
                SELECT m.id, m.chat_id, m.role, m.run_id, m.blocks, m.created_at
                FROM app.message m
                JOIN app.chat c ON c.id = m.chat_id
                WHERE m.chat_id = :chatId AND c.user_id = :ownerId
                """ + cursorFilter + "ORDER BY m.created_at, m.id LIMIT :limit")
                .param("chatId", chatId)
                .param("ownerId", ownerId)
                .param("limit", limit);
        if (after != null) {
            query.param("createdAt", after.timestamp().atOffset(ZoneOffset.UTC)).param("id", after.id());
        }
        return query.query((row, index) -> new Message(
                row.getObject("id", UUID.class),
                row.getObject("chat_id", UUID.class),
                row.getString("role"),
                row.getObject("run_id", UUID.class),
                row.getString("blocks"),
                row.getObject("created_at", OffsetDateTime.class).toInstant())).list();
    }
}
