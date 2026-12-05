package ru.team1.text2sql.chat.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Порт хранения диалогов. Все операции учитывают владельца: чужой диалог неотличим от несуществующего.
 */
public interface ChatStore {

    ChatRecord insert(ChatRecord chat);

    Optional<ChatRecord> findOwned(UUID chatId, UUID userId);

    /** Диалоги от новых к старым, начиная после позиции {@code after}; {@code after} может быть null. */
    List<ChatRecord> findPage(UUID userId, ChatCursor after, int limit);

    /** Меняет название; пустое значение, если диалог не найден или принадлежит другому пользователю. */
    Optional<ChatRecord> rename(UUID chatId, UUID userId, String title);

    boolean deleteOwned(UUID chatId, UUID userId);
}
