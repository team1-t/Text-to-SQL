package ru.text2sql.backend.chat.dto;

import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

public record ChatMessageResponse(UUID id, String role, JsonNode blocks, Instant createdAt) {}
