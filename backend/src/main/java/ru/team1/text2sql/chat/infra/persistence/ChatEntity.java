package ru.team1.text2sql.chat.infra.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import ru.team1.text2sql.chat.domain.ChatRecord;

@Entity
@Table(name = "chat", schema = "app")
class ChatEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ChatEntity() {}

    static ChatEntity from(ChatRecord chat) {
        ChatEntity entity = new ChatEntity();
        entity.id = chat.id();
        entity.userId = chat.userId();
        entity.title = chat.title();
        entity.createdAt = chat.createdAt();
        entity.updatedAt = chat.updatedAt();
        return entity;
    }

    void rename(String newTitle) {
        this.title = newTitle;
    }

    ChatRecord toRecord() {
        return new ChatRecord(id, userId, title, createdAt, updatedAt);
    }
}
