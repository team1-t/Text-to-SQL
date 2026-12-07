package ru.text2sql.backend.identity.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.text2sql.backend.identity.entity.AppUser;

import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {
    Optional<AppUser> findByKeycloakSub(UUID keycloakSub);

    @Modifying
    @Query(value = """
            INSERT INTO app.app_user (id, keycloak_sub, login)
            VALUES (:id, :subject, :login)
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    void registerIfNew(@Param("id") UUID id, @Param("subject") UUID subject, @Param("login") String login);

    @Modifying
    @Query(value = """
            UPDATE app.app_user SET blocked_at = COALESCE(blocked_at, CURRENT_TIMESTAMP)
            WHERE login = :login
            """, nativeQuery = true)
    int blockByLogin(@Param("login") String login);
}
