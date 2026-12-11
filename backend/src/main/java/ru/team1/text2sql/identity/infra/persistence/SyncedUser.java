package ru.team1.text2sql.identity.infra.persistence;

import java.util.UUID;

public record SyncedUser(UUID id, boolean blocked) {}
