package ru.team1.text2sql.chat.infra.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface ChatJpaRepository extends JpaRepository<ChatEntity, UUID> {

    Optional<ChatEntity> findByIdAndUserId(UUID id, UUID userId);

    List<ChatEntity> findByUserIdOrderByUpdatedAtDescIdDesc(UUID userId, Limit limit);

    @Query("""
            select c from ChatEntity c
            where c.userId = :userId
              and (c.updatedAt < :updatedAt or (c.updatedAt = :updatedAt and c.id < :id))
            order by c.updatedAt desc, c.id desc
            """)
    List<ChatEntity> findPageAfter(UUID userId, Instant updatedAt, UUID id, Limit limit);

    @Modifying
    @Query("delete from ChatEntity c where c.id = :id and c.userId = :userId")
    int deleteOwned(UUID id, UUID userId);
}
