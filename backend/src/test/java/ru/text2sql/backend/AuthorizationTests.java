package ru.text2sql.backend;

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
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.text2sql.backend.chat.repository.ChatMessageRepository;
import ru.text2sql.backend.chat.repository.ChatRepository;
import ru.text2sql.backend.identity.entity.AppUser;
import ru.text2sql.backend.identity.repository.AppUserRepository;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "spring.flyway.enabled=false"
})
@AutoConfigureMockMvc
class AuthorizationTests {
    private static final String ISSUER = "http://localhost:8180/realms/text2sql";
    private static final String CHAT_HISTORY = "/api/v1/chats/{chatId}/messages";
    private static final String BLOCK_USER = "/api/v1/admin/users/employee-b/block";
    private static final UUID SUBJECT = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID USER_ID = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");
    private static final UUID CHAT_ID = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");
    private static final RSAKey SIGNING_KEY = newKey();
    private static final HttpServer KEY_SERVER = servePublicKey();

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AppUserRepository users;

    @MockitoBean
    private ChatRepository chats;

    @MockitoBean
    private ChatMessageRepository messages;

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
    void protectedRouteRequiresBearerToken() throws Exception {
        mvc.perform(get(CHAT_HISTORY, CHAT_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        verifyNoInteractions(users, chats, messages);
    }

    @ParameterizedTest
    @EnumSource(TokenError.class)
    void rejectsInvalidTokenBeforeResolvingLocalUser(TokenError error) throws Exception {
        var claims = claims(List.of());
        var key = SIGNING_KEY;
        switch (error) {
            case WRONG_SIGNATURE -> key = newKey();
            case WRONG_ISSUER -> claims.issuer("http://localhost:8180/realms/other");
            case WRONG_AUDIENCE -> claims.audience("other-api");
            case EXPIRED -> claims.expirationTime(Date.from(Instant.now().minusSeconds(1)));
            case MISSING_EXPIRATION -> claims.expirationTime(null);
            case INVALID_SUBJECT -> claims.subject("not-a-uuid");
        }

        mvc.perform(get(CHAT_HISTORY, CHAT_ID).header(HttpHeaders.AUTHORIZATION, bearer(claims, key)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        verifyNoInteractions(users, chats, messages);
    }

    @ParameterizedTest
    @ValueSource(strings = {"data_steward", "unknown_role", "SECURITY_ADMIN", "ROLE_security_admin"})
    void onlyTheExactSecurityAdminRoleCanBlockAUser(String role) throws Exception {
        givenActiveAccount();

        mvc.perform(post(BLOCK_USER).header(HttpHeaders.AUTHORIZATION, token(role)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void securityAdminCanBlockAUser() throws Exception {
        givenActiveAccount();
        when(users.blockByLogin("employee-b")).thenReturn(1);

        mvc.perform(post(BLOCK_USER).header(HttpHeaders.AUTHORIZATION, token("security_admin")))
                .andExpect(status().isNoContent());

        verify(users).blockByLogin("employee-b");
    }

    @Test
    void blockedAccountCannotUseAValidToken() throws Exception {
        var account = givenActiveAccount();
        when(account.getBlockedAt()).thenReturn(Instant.now());

        mvc.perform(get(CHAT_HISTORY, CHAT_ID).header(HttpHeaders.AUTHORIZATION, token()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(chats, messages);
    }

    @Test
    void chatOwnerCanReadHistory() throws Exception {
        givenActiveAccount();
        when(chats.existsByIdAndUserId(CHAT_ID, USER_ID)).thenReturn(true);

        mvc.perform(get(CHAT_HISTORY, CHAT_ID).header(HttpHeaders.AUTHORIZATION, token()))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(messages).findAllByChatIdOrderByCreatedAtAscIdAsc(CHAT_ID);
    }

    @Test
    void chatOutsideTheUsersOwnershipIsNotFound() throws Exception {
        givenActiveAccount();

        mvc.perform(get(CHAT_HISTORY, CHAT_ID).header(HttpHeaders.AUTHORIZATION, token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CHAT_NOT_FOUND"));

        verify(chats).existsByIdAndUserId(CHAT_ID, USER_ID);
        verifyNoInteractions(messages);
    }

    @Test
    void firstAuthenticatedRequestRegistersLocalUserByTokenSubject() throws Exception {
        var account = givenActiveAccount();
        when(users.findByKeycloakSub(SUBJECT)).thenReturn(Optional.empty()).thenReturn(Optional.of(account));

        mvc.perform(get("/api/v1/chats").header(HttpHeaders.AUTHORIZATION, token()))
                .andExpect(status().isOk());

        verify(users).registerIfNew(any(UUID.class), eq(SUBJECT), eq("employee-a"));
        verify(chats).findAllByUserIdOrderByUpdatedAtDescIdAsc(USER_ID);
    }

    private AppUser givenActiveAccount() {
        var account = mock(AppUser.class);
        when(account.getId()).thenReturn(USER_ID);
        when(account.getLogin()).thenReturn("employee-a");
        when(users.findByKeycloakSub(SUBJECT)).thenReturn(Optional.of(account));
        return account;
    }

    private static String token(String... roles) throws JOSEException {
        return bearer(claims(List.of(roles)), SIGNING_KEY);
    }

    private static JWTClaimsSet.Builder claims(List<String> roles) {
        return new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .audience("text2sql-api")
                .subject(SUBJECT.toString())
                .expirationTime(Date.from(Instant.now().plusSeconds(120)))
                .claim("preferred_username", "employee-a")
                .claim("realm_access", Map.of("roles", roles));
    }

    private static String bearer(JWTClaimsSet.Builder claims, RSAKey key) throws JOSEException {
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(SIGNING_KEY.getKeyID()).type(JOSEObjectType.JWT).build(), claims.build());
        jwt.sign(new RSASSASigner(key));
        return "Bearer " + jwt.serialize();
    }

    private static RSAKey newKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("test-key").generate();
        } catch (JOSEException ex) {
            throw new IllegalStateException("Cannot generate test signing key", ex);
        }
    }

    private static HttpServer servePublicKey() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            byte[] body = new JWKSet(SIGNING_KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            server.createContext("/jwks", exchange -> {
                try (exchange) {
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, body.length);
                    exchange.getResponseBody().write(body);
                }
            });
            server.start();
            return server;
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot start test JWKS endpoint", ex);
        }
    }

    private enum TokenError { WRONG_SIGNATURE, WRONG_ISSUER, WRONG_AUDIENCE, EXPIRED, MISSING_EXPIRATION, INVALID_SUBJECT }
}
