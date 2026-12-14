package ru.team1.text2sql.access.infra.web;

import java.time.ZoneOffset;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import ru.team1.contract.backend.api.AdminUsersApi;
import ru.team1.contract.backend.model.BlockUserRequest;
import ru.team1.contract.backend.model.UserPage;
import ru.team1.contract.backend.model.UserSummary;
import ru.team1.text2sql.access.domain.UserBlockingService;
import ru.team1.text2sql.identity.api.CurrentUserProvider;
import ru.team1.text2sql.identity.api.UserAccount;
import ru.team1.text2sql.identity.api.UserAccountPage;
import ru.team1.text2sql.identity.api.UserAccounts;

/**
 * Сотрудники и экстренная блокировка. Роль {@code security_admin} проверяется в конфигурации безопасности
 * до вызова контроллера.
 */
@RestController
class UserAdminController implements AdminUsersApi {

    private final UserBlockingService blocking;
    private final UserAccounts accounts;
    private final CurrentUserProvider currentUser;

    UserAdminController(UserBlockingService blocking, UserAccounts accounts, CurrentUserProvider currentUser) {
        this.blocking = blocking;
        this.accounts = accounts;
        this.currentUser = currentUser;
    }

    @Override
    public ResponseEntity<UserPage> listUsers(String q, Boolean blocked, Integer limit, String cursor) {
        UserAccountPage page = accounts.search(q, blocked, cursor, limit == null ? 20 : limit);
        return ResponseEntity.ok(new UserPage()
                .items(page.items().stream().map(UserAdminController::toDto).toList())
                .nextCursor(page.nextCursor()));
    }

    @Override
    public ResponseEntity<Void> blockUser(String login, BlockUserRequest request) {
        blocking.block(login, request.getReason(), currentUser.require().id());
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> unblockUser(String login) {
        blocking.unblock(login, currentUser.require().id());
        return ResponseEntity.noContent().build();
    }

    private static UserSummary toDto(UserAccount account) {
        return new UserSummary()
                .login(account.login())
                .fullName(account.fullName())
                .department(account.department())
                .position(account.position())
                .grade(account.grade())
                .blocked(account.blockedAt() != null)
                .blockedAt(account.blockedAt() == null ? null : account.blockedAt().atOffset(ZoneOffset.UTC))
                .lastLoginAt(account.lastLoginAt() == null ? null : account.lastLoginAt().atOffset(ZoneOffset.UTC));
    }
}
