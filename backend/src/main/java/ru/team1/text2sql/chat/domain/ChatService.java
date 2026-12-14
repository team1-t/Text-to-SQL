package ru.team1.text2sql.chat.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.team1.text2sql.orchestrator.api.ActiveRuns;
import ru.team1.text2sql.shared.error.ApiException;

@Service
public class ChatService {

    static final String DEFAULT_TITLE = "Новый диалог";

    private final ChatStore store;
    private final ActiveRuns activeRuns;
    private final MessageStore messages;

    ChatService(ChatStore store, ActiveRuns activeRuns, MessageStore messages) {
        this.store = store;
        this.activeRuns = activeRuns;
        this.messages = messages;
    }

    @Transactional
    public ChatView create(UUID userId, String title) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        String normalized = title == null || title.isBlank() ? DEFAULT_TITLE : title.strip();
        ChatRecord chat = store.insert(new ChatRecord(UUID.randomUUID(), userId, normalized, now, now));
        return ChatView.of(chat, null);
    }

    @Transactional(readOnly = true)
    public ChatView get(UUID userId, UUID chatId) {
        ChatRecord chat = ownedChat(userId, chatId);
        return ChatView.of(chat, activeRuns.activeRunsByChat(List.of(chatId)).get(chatId));
    }

    @Transactional(readOnly = true)
    public void checkOwner(UUID userId, UUID chatId) {
        ownedChat(userId, chatId);
    }

    @Transactional(readOnly = true)
    public MessageSlice history(UUID userId, UUID chatId, int limit, String cursor) {
        ownedChat(userId, chatId);
        ChatCursor after = cursor == null || cursor.isBlank() ? null : ChatCursor.decode(cursor);
        List<MessageStore.Message> rows = messages.findOwnedPage(chatId, userId, after, limit + 1);
        if (rows.size() <= limit) {
            return new MessageSlice(rows, null);
        }
        MessageStore.Message last = rows.get(limit - 1);
        return new MessageSlice(rows.subList(0, limit), new ChatCursor(last.createdAt(), last.id()).encode());
    }

    @Transactional(readOnly = true)
    public ChatSlice list(UUID userId, int limit, String cursor) {
        ChatCursor after = cursor == null || cursor.isBlank() ? null : ChatCursor.decode(cursor);
        List<ChatRecord> rows = store.findPage(userId, after, limit + 1);
        boolean hasMore = rows.size() > limit;
        List<ChatRecord> page = hasMore ? rows.subList(0, limit) : rows;
        Map<UUID, UUID> active = activeRuns.activeRunsByChat(page.stream().map(ChatRecord::id).toList());
        List<ChatView> items = page.stream().map(chat -> ChatView.of(chat, active.get(chat.id()))).toList();
        String nextCursor = hasMore ? ChatCursor.after(page.get(page.size() - 1)).encode() : null;
        return new ChatSlice(items, nextCursor);
    }

    /**
     * Переименовывает диалог. Время последнего изменения не меняется: оно отражает активность в диалоге
     * и определяет порядок списка.
     */
    @Transactional
    public ChatView rename(UUID userId, UUID chatId, String title) {
        String normalized = title == null ? "" : title.strip();
        if (normalized.isEmpty()) {
            throw ApiException.validation("title", "название не может быть пустым");
        }
        ChatRecord chat = store.rename(chatId, userId, normalized).orElseThrow(ChatService::notFound);
        return ChatView.of(chat, activeRuns.activeRunsByChat(List.of(chatId)).get(chatId));
    }

    /**
     * Удаляет диалог вместе с сообщениями и сведениями о запусках (каскадно в БД). Журнал аудита не изменяется.
     * Отмена активного запуска будет добавлена вместе с оркестратором.
     */
    @Transactional
    public void delete(UUID userId, UUID chatId) {
        if (!store.deleteOwned(chatId, userId)) {
            throw notFound();
        }
    }

    private static ApiException notFound() {
        return ApiException.notFound("Диалог не найден");
    }

    private ChatRecord ownedChat(UUID userId, UUID chatId) {
        return store.findOwned(chatId, userId).orElseThrow(ChatService::notFound);
    }

    public record ChatView(UUID id, String title, Instant createdAt, Instant updatedAt, UUID activeRunId) {
        static ChatView of(ChatRecord chat, UUID activeRunId) {
            return new ChatView(chat.id(), chat.title(), chat.createdAt(), chat.updatedAt(), activeRunId);
        }
    }

    public record ChatSlice(List<ChatView> items, String nextCursor) {}

    public record MessageSlice(List<MessageStore.Message> items, String nextCursor) {}
}
