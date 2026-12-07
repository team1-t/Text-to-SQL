package ru.text2sql.backend.chat.repository;

import org.springframework.data.repository.Repository;
import ru.text2sql.backend.chat.entity.ChatMessage;

import java.util.List;
import java.util.UUID;

public interface ChatMessageRepository extends Repository<ChatMessage, UUID> {
    List<ChatMessage> findAllByChatIdOrderByCreatedAtAscIdAsc(UUID chatId);
}
