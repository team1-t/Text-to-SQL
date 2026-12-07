package ru.text2sql.backend.identity.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "app", name = "app_user")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppUser {
    @Id
    private UUID id;

    @Column(name = "keycloak_sub", nullable = false)
    private UUID keycloakSub;

    @Column(nullable = false)
    private String login;

    @Column(name = "blocked_at")
    private Instant blockedAt;
}
