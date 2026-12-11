package ru.team1.text2sql.identity.infra.web;

import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.core.util.Yaml31;
import io.swagger.v3.oas.annotations.Operation;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProperty(name = "springdoc.swagger-ui.enabled", matchIfMissing = true)
class SwaggerContractController {

    private final ObjectNode document;

    SwaggerContractController(@Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer)
            throws IOException {
        var resource = new ClassPathResource("static/openapi/backend-api.yaml");
        try (var source = resource.getInputStream()) {
            document = Yaml31.mapper().readValue(source, ObjectNode.class);
        }
        String oidc = issuer + "/protocol/openid-connect";
        document.withObjectProperty("components").withObjectProperty("securitySchemes")
                .putObject("keycloak").put("type", "oauth2")
                .putObject("flows").putObject("authorizationCode")
                .put("authorizationUrl", oidc + "/auth")
                .put("tokenUrl", oidc + "/token")
                .putObject("scopes").put("openid", "Вход через Keycloak");
        document.withArray("security").addObject().putArray("keycloak").add("openid");
        var info = document.withObjectProperty("info");
        info.put("description", "В Swagger UI можно войти через Keycloak или указать готовый Bearer-токен.\n\n"
                + info.path("description").asText());
    }

    @GetMapping(value = "/openapi/swagger.json", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(hidden = true, summary = "Спецификация для Swagger UI",
            description = "Возвращает контракт API с настройками входа через Keycloak.")
    ObjectNode swaggerContract() {
        return document;
    }
}
