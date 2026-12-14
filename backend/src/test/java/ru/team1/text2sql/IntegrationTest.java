package ru.team1.text2sql;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import ru.team1.text2sql.identity.infra.security.KeycloakRolesConverter;

/**
 * Базовый класс интеграционных тестов: PostgreSQL 16 в Testcontainers, миграции под ролью app_owner,
 * приложение под ролью app_rw — так же, как на стенде.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine").withInitScript("db/init-roles.sql");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "app_rw");
        registry.add("spring.datasource.password", () -> "app_rw");
        registry.add("spring.flyway.user", () -> "app_owner");
        registry.add("spring.flyway.password", () -> "app_owner");
    }

    @Autowired
    protected MockMvc mvc;

    /** Токен сотрудника, как его выдаёт Keycloak: атрибуты, роли realm, аудитория. */
    protected static JwtRequestPostProcessor token(String login, String... realmRoles) {
        UUID subject = UUID.nameUUIDFromBytes(login.getBytes());
        return jwt()
                .jwt(builder -> builder
                        .subject(subject.toString())
                        .audience(List.of("text2sql-api"))
                        .issuedAt(Instant.now())
                        .claim("preferred_username", login)
                        .claim("name", "Сотрудник " + login)
                        .claim("department", "IT")
                        .claim("position", "head")
                        .claim("grade", 5)
                        .claim("realm_access", Map.of("roles", List.of(realmRoles))))
                .authorities(new KeycloakRolesConverter());
    }
}
