package ru.text2sql.backend.identity.controller;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.text2sql.backend.identity.service.UserAccounts;

@RestController
class UserAdminController {
    private final UserAccounts accounts;

    UserAdminController(UserAccounts accounts) {
        this.accounts = accounts;
    }

    @PostMapping("/api/v1/admin/users/{login}/block")
    @Operation(summary = "Заблокировать пользователя",
            description = "Блокирует локальный профиль пользователя по логину. Операция доступна только администратору информационной безопасности.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void block(@PathVariable String login) {
        if (!accounts.block(login)) {
            var problem = new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
            problem.getBody().setProperty("code", "USER_NOT_FOUND");
            throw problem;
        }
    }
}
