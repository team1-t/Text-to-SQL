package ru.team1.text2sql.audit.api;

import java.util.Map;
import java.util.UUID;

/**
 * Запись журнала аудита. Поле {@code details} не должно содержать строк результатов, токенов и текстов вопросов.
 */
public record AuditEntry(
        UUID actorId,
        UUID runId,
        AuditEventType type,
        Outcome outcome,
        String objectType,
        String objectId,
        Map<String, Object> details) {

    public AuditEntry {
        details = details == null ? Map.of() : Map.copyOf(details);
    }

    public enum Outcome {
        SUCCESS, DENIED, FAILED
    }
}
