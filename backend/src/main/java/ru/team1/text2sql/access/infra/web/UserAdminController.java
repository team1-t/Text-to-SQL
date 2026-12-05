package ru.team1.text2sql.access.infra.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import ru.team1.contract.backend.api.AdminApi;
import ru.team1.contract.backend.model.BlockUserRequest;
import ru.team1.text2sql.access.domain.UserBlockingService;
import ru.team1.text2sql.identity.api.CurrentUserProvider;

/**
 * Администрирование. Реализованы блокировка и снятие блокировки; журнал аудита, политики и метаданные пока
 * возвращают 501. Роли проверяются в конфигурации безопасности до вызова контроллера.
 */
@RestController
class AdminController implements AdminApi {

    private final UserBlockingService blocking;
    private final CurrentUserProvider currentUser;

    AdminController(UserBlockingService blocking, CurrentUserProvider currentUser) {
        this.blocking = blocking;
        this.currentUser = currentUser;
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
}
