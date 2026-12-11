package ru.text2sql.backend.chat.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.text2sql.backend.chat.dto.ChatMessageResponse;
import ru.text2sql.backend.chat.dto.ChatResponse;
import ru.text2sql.backend.chat.entity.Chat;
import ru.text2sql.backend.chat.repository.ChatMessageRepository;
import ru.text2sql.backend.chat.repository.ChatRepository;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.UUID;

@Service
public class ChatService {
    private final ChatRepository chats;
    private final ChatMessageRepository messages;
    private final JsonMapper json;

    public ChatService(ChatRepository chats, ChatMessageRepository messages, JsonMapper json) {
        this.chats = chats;
        this.messages = messages;
        this.json = json;
    }

    @Transactional
    public ChatResponse create(UUID ownerId, String title) {
        String displayTitle = title == null || title.isBlank() ? "Новый чат" : title.strip();
        return toResponse(chats.save(new Chat(ownerId, displayTitle)));
    }

    @Transactional(readOnly = true)
    public List<ChatResponse> list(UUID ownerId) {
        return chats.findAllByUserIdOrderByUpdatedAtDescIdAsc(ownerId).stream()
                .map(ChatService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> history(UUID ownerId, UUID chatId) {
        if (!chats.existsByIdAndUserId(chatId, ownerId)) {
            var problem = new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found");
            problem.getBody().setProperty("code", "CHAT_NOT_FOUND");
            throw problem;
        }
        return messages.findAllByChatIdOrderByCreatedAtAscIdAsc(chatId).stream()
                .map(message -> new ChatMessageResponse(
                        message.getId(), message.getRole(), json.readTree(message.getBlocks()), message.getCreatedAt()))
                .toList();
    }

    private static ChatResponse toResponse(Chat chat) {
        return new ChatResponse(chat.getId(), chat.getTitle(), chat.getCreatedAt(), chat.getUpdatedAt());
    }
}
