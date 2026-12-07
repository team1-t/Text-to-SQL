package ru.text2sql.backend.chat.dto;

import jakarta.validation.constraints.Size;

public record CreateChatRequest(@Size(max = 200) String title) {}
