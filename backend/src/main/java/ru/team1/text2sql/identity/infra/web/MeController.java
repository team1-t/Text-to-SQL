package ru.team1.text2sql.identity.infra.web;

import java.util.Comparator;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import ru.team1.contract.backend.api.MeApi;
import ru.team1.contract.backend.model.CurrentUser;
import ru.team1.contract.backend.model.Role;
import ru.team1.text2sql.identity.api.AuthenticatedUser;
import ru.team1.text2sql.identity.api.CurrentUserProvider;

@RestController
class MeController implements MeApi {

    private final CurrentUserProvider currentUser;

    MeController(CurrentUserProvider currentUser) {
        this.currentUser = currentUser;
    }

    @Override
    public ResponseEntity<CurrentUser> getCurrentUser() {
        AuthenticatedUser user = currentUser.require();
        CurrentUser body = new CurrentUser()
                .login(user.login())
                .fullName(user.fullName())
                .department(user.department())
                .position(user.position())
                .grade(user.grade())
                .roles(user.roles().stream()
                        .sorted(Comparator.naturalOrder())
                        .map(role -> Role.fromValue(role.value()))
                        .toList());
        return ResponseEntity.ok(body);
    }
}
