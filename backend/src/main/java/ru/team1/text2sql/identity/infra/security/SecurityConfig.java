package ru.team1.text2sql.identity.infra.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import ru.team1.text2sql.identity.api.UserRole;
import ru.team1.text2sql.identity.infra.persistence.JdbcUserAccounts;

/**
 * Проверка JWT Keycloak (подпись, срок, издатель, аудитория {@code text2sql-api}) и проверка ролей.
 * Порядок: аутентификация → блокировка ({@link CurrentUserFilter}) → роль → владелец ресурса в сервисах модулей.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    private static final String[] PUBLIC_PATHS = {
        "/actuator/health/**", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/openapi/**", "/error"
    };

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, JdbcUserAccounts accounts, ObjectMapper objectMapper)
            throws Exception {
        ProblemResponses problems = new ProblemResponses(objectMapper);
        JwtAuthenticationConverter jwtConverter = new JwtAuthenticationConverter();
        jwtConverter.setJwtGrantedAuthoritiesConverter(new KeycloakRolesConverter());
        jwtConverter.setPrincipalClaimName("preferred_username");

        String securityAdmin = UserRole.SECURITY_ADMIN.name();
        String dataSteward = UserRole.DATA_STEWARD.name();

        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .requestMatchers(
                                "/api/v1/admin/users/**",
                                "/api/v1/admin/audit",
                                "/api/v1/admin/analytics/**",
                                "/api/v1/admin/data-sources/**",
                                "/api/v1/admin/domains/**",
                                "/api/v1/admin/policies/**")
                        .hasRole(securityAdmin)
                        .requestMatchers(
                                "/api/v1/admin/tables/**",
                                "/api/v1/admin/columns/**",
                                "/api/v1/admin/glossary/**",
                                "/api/v1/admin/verified-queries/**")
                        .hasRole(dataSteward)
                        .requestMatchers("/api/v1/admin/**")
                        .denyAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/access-requests/*/approve",
                                "/api/v1/access-requests/*/reject")
                        .hasRole(dataSteward)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/access-grants/*")
                        .hasAnyRole(dataSteward, securityAdmin)
                        .requestMatchers("/api/v1/**").authenticated()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter))
                        .authenticationEntryPoint(problems)
                        .accessDeniedHandler(problems))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(problems).accessDeniedHandler(problems))
                .addFilterAfter(new CurrentUserFilter(accounts, problems), BearerTokenAuthenticationFilter.class);
        return http.build();
    }
}
