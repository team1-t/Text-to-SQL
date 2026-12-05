package ru.team1.text2sql.identity.infra.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.EnumSet;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.team1.contract.backend.model.ErrorCode;
import ru.team1.text2sql.identity.api.AuthenticatedUser;
import ru.team1.text2sql.identity.api.UserRole;
import ru.team1.text2sql.identity.infra.persistence.JdbcUserAccounts;
import ru.team1.text2sql.identity.infra.persistence.SyncedUser;
import ru.team1.text2sql.shared.error.Problems;

/**
 * Выполняется после проверки JWT и до проверки ролей: обновляет профиль сотрудника в БД, отклоняет запросы
 * заблокированного сотрудника и сохраняет текущего пользователя в атрибутах запроса.
 */
class CurrentUserFilter extends OncePerRequestFilter {

    static final String ATTRIBUTE = AuthenticatedUser.class.getName();

    private final JdbcUserAccounts accounts;
    private final ProblemResponses problems;

    CurrentUserFilter(JdbcUserAccounts accounts, ProblemResponses problems) {
        this.accounts = accounts;
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
            TokenProfile profile;
            try {
                profile = TokenProfile.from(token.getToken());
            } catch (TokenProfile.InvalidTokenProfileException e) {
                SecurityContextHolder.clearContext();
                problems.write(response, Problems.of(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED, e.getMessage()));
                return;
            }
            SyncedUser synced = accounts.sync(profile);
            if (synced.blocked()) {
                problems.write(response, Problems.of(
                        HttpStatus.FORBIDDEN, ErrorCode.USER_BLOCKED, "Доступ сотрудника к сервису заблокирован"));
                return;
            }
            request.setAttribute(ATTRIBUTE, new AuthenticatedUser(
                    synced.id(),
                    profile.login(),
                    profile.fullName(),
                    profile.department(),
                    profile.position(),
                    profile.grade(),
                    roles(token)));
        }
        chain.doFilter(request, response);
    }

    private static Set<UserRole> roles(JwtAuthenticationToken token) {
        Set<UserRole> roles = EnumSet.noneOf(UserRole.class);
        for (GrantedAuthority authority : token.getAuthorities()) {
            for (UserRole role : UserRole.values()) {
                if (role.authority().equals(authority.getAuthority())) {
                    roles.add(role);
                }
            }
        }
        return roles;
    }
}
