package ru.text2sql.backend.identity.api;

import java.util.UUID;

public record CurrentUser(UUID id, String login) {
    public static final String REQUEST_ATTRIBUTE = "currentUser";
}
