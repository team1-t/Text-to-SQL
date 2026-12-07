package ru.text2sql.backend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.Scopes;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {
    @Bean
    OpenAPI openApi(@Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer) {
        var oidcEndpoint = issuer + "/protocol/openid-connect";
        var flow = new OAuthFlow()
                .authorizationUrl(oidcEndpoint + "/auth")
                .tokenUrl(oidcEndpoint + "/token")
                .scopes(new Scopes().addString("openid", "Вход через Keycloak"));
        return new OpenAPI()
                .schemaRequirement("keycloak", new SecurityScheme()
                        .type(SecurityScheme.Type.OAUTH2)
                        .flows(new OAuthFlows().authorizationCode(flow)))
                .addSecurityItem(new SecurityRequirement().addList("keycloak", List.of("openid")));
    }
}
