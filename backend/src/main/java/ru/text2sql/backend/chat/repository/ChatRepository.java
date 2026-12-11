package ru.text2sql.backend.chat.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.text2sql.backend.chat.entity.Chat;

import java.util.List;
import java.util.UUID;

public interface ChatRepository extends JpaRepository<Chat, UUID> {
    List<Chat> findAllByUserIdOrderByUpdatedAtDescIdAsc(UUID userId);

    boolean existsByIdAndUserId(UUID id, UUID userId);
}
