package ru.text2sql.backend.identity.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.text2sql.backend.identity.api.CurrentUser;
import ru.text2sql.backend.identity.service.UserAccounts;

import java.io.IOException;
import java.util.UUID;

final class CurrentUserFilter extends OncePerRequestFilter {
    private final UserAccounts accounts;

    CurrentUserFilter(UserAccounts accounts) {
        this.accounts = accounts;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken authentication) {
            var jwt = authentication.getToken();
            var user = accounts.resolve(UUID.fromString(jwt.getSubject()), jwt.getClaimAsString("preferred_username"));
            request.setAttribute(CurrentUser.REQUEST_ATTRIBUTE, user);
        }
        chain.doFilter(request, response);
    }
}
