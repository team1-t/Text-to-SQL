package ru.team1.text2sql.identity.infra.security;

import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import ru.team1.text2sql.identity.api.AuthenticatedUser;
import ru.team1.text2sql.identity.api.CurrentUserProvider;

@Component
class RequestCurrentUserProvider implements CurrentUserProvider {

    @Override
    public AuthenticatedUser require() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        Object user = attributes == null
                ? null
                : attributes.getAttribute(CurrentUserFilter.ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (user instanceof AuthenticatedUser authenticated) {
            return authenticated;
        }
        throw new IllegalStateException("Запрос не аутентифицирован");
    }
}
