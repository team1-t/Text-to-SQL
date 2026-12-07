package ru.text2sql.backend.identity.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import ru.text2sql.backend.identity.service.UserAccounts;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {
    private static final Set<String> API_ROLES = Arrays.stream(KeycloakRole.values())
            .map(KeycloakRole::claimName)
            .collect(Collectors.toUnmodifiableSet());

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, UserAccounts accounts, JsonMapper json)
            throws Exception {
        AuthenticationEntryPoint unauthorized = (request, response, cause) -> {
            new BearerTokenAuthenticationEntryPoint().commence(request, response, cause);
            var status = HttpStatus.valueOf(response.getStatus());
            if (status == HttpStatus.BAD_REQUEST) {
                writeProblem(response, json, status, "INVALID_AUTHORIZATION", "/errors/invalid-authorization");
            } else {
                writeProblem(response, json, status, "UNAUTHENTICATED", "/errors/unauthenticated");
            }
        };
        AccessDeniedHandler forbidden = (request, response, cause) -> {
            new BearerTokenAccessDeniedHandler().handle(request, response, cause);
            writeProblem(response, json, HttpStatus.FORBIDDEN, "ACCESS_DENIED", "/errors/access-denied");
        };
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/admin/users/{login}/block")
                        .hasRole(KeycloakRole.SECURITY_ADMIN.claimName())
                        .anyRequest().authenticated())
                .exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden))
                .oauth2ResourceServer(resource -> resource
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakRoles())))
                .addFilterBefore(new CurrentUserFilter(accounts), AuthorizationFilter.class)
                .build();
    }

    private static JwtAuthenticationConverter keycloakRoles() {
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            if (jwt.getClaims().get("realm_access") instanceof Map<?, ?> realm
                    && realm.get("roles") instanceof List<?> roles) {
                return roles.stream()
                        .filter(String.class::isInstance)
                        .map(String.class::cast)
                        .filter(API_ROLES::contains)
                        .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                        .toList();
            }
            return List.of();
        });
        return converter;
    }

    private static void writeProblem(HttpServletResponse response, JsonMapper json, HttpStatus status,
                                     String code, String type) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatus(status);
        problem.setType(URI.create(type));
        problem.setProperty("code", code);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(response.getOutputStream(), problem);
    }
}
