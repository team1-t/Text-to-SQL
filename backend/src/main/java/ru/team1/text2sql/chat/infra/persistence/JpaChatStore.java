package ru.team1.text2sql.chat.infra.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import ru.team1.text2sql.chat.domain.ChatCursor;
import ru.team1.text2sql.chat.domain.ChatRecord;
import ru.team1.text2sql.chat.domain.ChatStore;

@Component
class JpaChatStore implements ChatStore {

    private final ChatJpaRepository repository;

    JpaChatStore(ChatJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public ChatRecord insert(ChatRecord chat) {
        return repository.save(ChatEntity.from(chat)).toRecord();
    }

    @Override
    public Optional<ChatRecord> findOwned(UUID chatId, UUID userId) {
        return repository.findByIdAndUserId(chatId, userId).map(ChatEntity::toRecord);
    }

    @Override
    public List<ChatRecord> findPage(UUID userId, ChatCursor after, int limit) {
        List<ChatEntity> rows = after == null
                ? repository.findByUserIdOrderByUpdatedAtDescIdDesc(userId, Limit.of(limit))
                : repository.findPageAfter(userId, after.updatedAt(), after.id(), Limit.of(limit));
        return rows.stream().map(ChatEntity::toRecord).toList();
    }

    @Override
    public Optional<ChatRecord> rename(UUID chatId, UUID userId, String title) {
        return repository.findByIdAndUserId(chatId, userId).map(entity -> {
            entity.rename(title);
            return entity.toRecord();
        });
    }

    @Override
    public boolean deleteOwned(UUID chatId, UUID userId) {
        return repository.deleteOwned(chatId, userId) > 0;
    }
}
