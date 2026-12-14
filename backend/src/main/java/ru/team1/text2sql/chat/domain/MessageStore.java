package ru.team1.text2sql.chat.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface MessageStore {

    List<Message> findOwnedPage(UUID chatId, UUID ownerId, ChatCursor after, int limit);

    record Message(UUID id, UUID chatId, String role, UUID runId, String blocks, Instant createdAt) {}
}
