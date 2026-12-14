package ru.team1.text2sql.access.domain;

import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.team1.text2sql.audit.api.AuditEntry;
import ru.team1.text2sql.audit.api.AuditEventType;
import ru.team1.text2sql.audit.api.AuditLog;
import ru.team1.text2sql.identity.api.UserAccounts;
import ru.team1.text2sql.shared.error.ApiException;

/**
 * Экстренная блокировка сотрудника. Backend отклоняет запросы заблокированного сотрудника сразу; OPA получает
 * изменение с новой ревизией пакета политик. Отмена активных запусков и завершение сессий в Keycloak будут
 * добавлены вместе с оркестратором и интеграцией с Keycloak.
 */
@Service
public class UserBlockingService {

    private final UserAccounts accounts;
    private final AccessRevisions revisions;
    private final AuditLog audit;

    UserBlockingService(UserAccounts accounts, AccessRevisions revisions, AuditLog audit) {
        this.accounts = accounts;
        this.revisions = revisions;
        this.audit = audit;
    }

    @Transactional
    public void block(String login, String reason, UUID actorId) {
        accounts.block(login).orElseThrow(UserBlockingService::notFound);
        revisions.increment(AccessRevisions.Reason.BLOCK, actorId);
        audit.record(entry(login, actorId, Map.of("action", "block", "reason", reason)));
    }

    @Transactional
    public void unblock(String login, UUID actorId) {
        accounts.unblock(login).orElseThrow(UserBlockingService::notFound);
        revisions.increment(AccessRevisions.Reason.BLOCK, actorId);
        audit.record(entry(login, actorId, Map.of("action", "unblock")));
    }

    private static AuditEntry entry(String login, UUID actorId, Map<String, Object> details) {
        return new AuditEntry(
                actorId, null, AuditEventType.USER_BLOCKED, AuditEntry.Outcome.SUCCESS, "user", login, details);
    }

    private static ApiException notFound() {
        return ApiException.notFound("Сотрудник не найден");
    }
}
