package ru.team1.text2sql.chat.domain;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.UUID;
import ru.team1.text2sql.shared.error.ApiException;

/**
 * Позиция в списке диалогов: время последнего изменения и идентификатор последнего элемента страницы.
 */
public record ChatCursor(Instant updatedAt, UUID id) {

    public static ChatCursor after(ChatRecord chat) {
        return new ChatCursor(chat.updatedAt(), chat.id());
    }

    public String encode() {
        long micros = ChronoUnit.MICROS.between(Instant.EPOCH, updatedAt);
        String raw = micros + ":" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static ChatCursor decode(String value) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
            int separator = raw.indexOf(':');
            long micros = Long.parseLong(raw.substring(0, separator));
            return new ChatCursor(Instant.EPOCH.plus(micros, ChronoUnit.MICROS), UUID.fromString(raw.substring(separator + 1)));
        } catch (RuntimeException e) {
            throw ApiException.validation("cursor", "недопустимое значение курсора");
        }
    }
}
