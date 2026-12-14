package ru.team1.text2sql.chat.domain;

import java.time.Instant;
import java.util.UUID;

public record ChatRecord(UUID id, UUID userId, String title, Instant createdAt, Instant updatedAt) {}
