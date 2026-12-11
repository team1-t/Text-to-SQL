package ru.team1.text2sql.identity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import ru.team1.text2sql.IntegrationTest;

class JwtAuthorizationTest extends IntegrationTest {

    private static final String ISSUER = "http://127.0.0.1:8180/realms/text2sql";
    private static final RSAKey KEY = generateKey();
    private static final HttpServer KEY_SERVER = servePublicKey();

    @DynamicPropertySource
    static void configureJwtKeys(DynamicPropertyRegistry registry) {
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> ISSUER);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> "http://127.0.0.1:" + KEY_SERVER.getAddress().getPort() + "/jwks");
    }

    @AfterAll
    static void stopKeyServer() {
        KEY_SERVER.stop(0);
    }

    @Test
    void acceptsSignedBearerTokenAndResolvesRealmRoles() throws Exception {
        var claims = claims().claim("realm_access", Map.of(
                "roles", List.of("security_admin", "DATA_STEWARD", "ROLE_data_steward")));
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, bearer(claims, KEY)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("signed-user"))
                .andExpect(jsonPath("$.roles.length()").value(2))
                .andExpect(jsonPath("$.roles[1]").value("security_admin"));
    }

    @ParameterizedTest
    @EnumSource(TokenError.class)
    void rejectsInvalidBearerToken(TokenError error) throws Exception {
        var claims = claims();
        var signer = KEY;
        switch (error) {
            case WRONG_SIGNATURE -> signer = generateKey();
            case WRONG_ISSUER -> claims.issuer(ISSUER + "-other");
            case WRONG_AUDIENCE -> claims.audience("other-api");
            case EXPIRED -> claims.expirationTime(Date.from(Instant.now().minusSeconds(1)));
            case MISSING_EXPIRATION -> claims.expirationTime(null);
            case INVALID_SUBJECT -> claims.subject("1-1-1-1-1");
            case INVALID_LOGIN -> claims.claim("preferred_username", "x".repeat(65));
            case INVALID_NAME -> claims.claim("name", "x".repeat(201));
            case INVALID_DEPARTMENT -> claims.claim("department", "x".repeat(33));
            case INVALID_POSITION -> claims.claim("position", "x".repeat(65));
        }

        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, bearer(claims, signer)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\""))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    private static JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .subject(UUID.randomUUID().toString())
                .audience("text2sql-api")
                .expirationTime(Date.from(Instant.now().plusSeconds(120)))
                .claim("preferred_username", "signed-user");
    }

    private static String bearer(JWTClaimsSet.Builder claims, RSAKey signer) throws JOSEException {
        var token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(KEY.getKeyID()).type(JOSEObjectType.JWT).build(), claims.build());
        token.sign(new RSASSASigner(signer));
        return "Bearer " + token.serialize();
    }

    private static RSAKey generateKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("test").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException("Не удалось создать тестовый ключ JWT", e);
        }
    }

    private static HttpServer servePublicKey() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            byte[] body = new JWKSet(KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            server.createContext("/jwks", exchange -> {
                try (exchange) {
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, body.length);
                    exchange.getResponseBody().write(body);
                }
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось запустить тестовый JWKS", e);
        }
    }

    private enum TokenError {
        WRONG_SIGNATURE, WRONG_ISSUER, WRONG_AUDIENCE, EXPIRED, MISSING_EXPIRATION,
        INVALID_SUBJECT, INVALID_LOGIN, INVALID_NAME, INVALID_DEPARTMENT, INVALID_POSITION
    }
}
