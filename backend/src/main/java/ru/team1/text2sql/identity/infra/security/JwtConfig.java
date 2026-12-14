package ru.team1.text2sql.identity.infra.security;

import java.time.Instant;
import java.util.List;
import org.springframework.boot.autoconfigure.security.oauth2.resource.OAuth2ResourceServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;
import org.springframework.util.StringUtils;

@Configuration(proxyBeanMethods = false)
class JwtConfig {

    @Bean
    JwtDecoder jwtDecoder(OAuth2ResourceServerProperties properties) {
        var jwt = properties.getJwt();
        return new SupplierJwtDecoder(() -> {
            var builder = StringUtils.hasText(jwt.getJwkSetUri())
                    ? NimbusJwtDecoder.withJwkSetUri(jwt.getJwkSetUri())
                    : NimbusJwtDecoder.withIssuerLocation(jwt.getIssuerUri());
            var decoder = builder.build();
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    JwtValidators.createDefaultWithIssuer(jwt.getIssuerUri()),
                    new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                            audience -> audience != null && jwt.getAudiences().stream().anyMatch(audience::contains)),
                    new JwtClaimValidator<Instant>(JwtClaimNames.EXP,
                            expiry -> expiry != null && expiry.isAfter(Instant.now())),
                    new JwtClaimValidator<Object>("preferred_username", TokenProfile::validLogin)));
            return decoder;
        });
    }
}
