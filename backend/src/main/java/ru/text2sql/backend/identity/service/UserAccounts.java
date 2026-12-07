package ru.text2sql.backend.identity.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.text2sql.backend.identity.api.CurrentUser;
import ru.text2sql.backend.identity.entity.AppUser;
import ru.text2sql.backend.identity.repository.AppUserRepository;

import java.util.UUID;

@Service
public class UserAccounts {
    private final AppUserRepository users;

    public UserAccounts(AppUserRepository users) {
        this.users = users;
    }

    @Transactional
    public CurrentUser resolve(UUID subject, String login) {
        AppUser user = users.findByKeycloakSub(subject).orElseGet(() -> {
            users.registerIfNew(UUID.randomUUID(), subject, login);
            return users.findByKeycloakSub(subject)
                    .orElseThrow(() -> new AccessDeniedException("User account is unavailable"));
        });
        if (user.getBlockedAt() != null) {
            throw new AccessDeniedException("User account is blocked");
        }
        return new CurrentUser(user.getId(), user.getLogin());
    }

    @Transactional
    public boolean block(String login) {
        return users.blockByLogin(login) != 0;
    }
}
