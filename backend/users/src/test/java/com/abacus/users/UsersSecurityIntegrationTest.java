package com.abacus.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class UsersSecurityIntegrationTest {

    private static final String SECRET = "integration-test-signing-secret-with-32-bytes";
    private static final String INTERNAL_TOKEN = "integration-internal-token";

    @Container
    static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("users").withUsername("abacus_users").withPassword("integration_password");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("abacus.auth.jwt-secret", () -> SECRET);
        registry.add("abacus.auth.internal-auth-token", () -> INTERNAL_TOKEN);
        registry.add("abacus.auth.token-ttl", () -> "PT30M");
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void resetUsers() {
        jdbc.update("DELETE FROM user_sessions");
        jdbc.update("DELETE FROM users WHERE username IS DISTINCT FROM 'admin'");
        jdbc.update("UPDATE users SET role = 'ADMIN', is_active = TRUE, email = 'admin@abacus.test' WHERE username = 'admin'");
    }

    @Test
    void registrationCreatesRrhhWithNormalizedEmailAndBcryptWithoutExposingInternalFields() throws Exception {
        postJson("/api/users/register", Map.of("fullName", "  Marta García  ", "email", " MARTA@ABACUS.TEST ",
                        "password", "password123"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fullName").value("Marta García"))
                .andExpect(jsonPath("$.email").value("marta@abacus.test"))
                .andExpect(jsonPath("$.role").value("RRHH"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.createdAt").doesNotExist());

        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE email = 'marta@abacus.test'", String.class);
        assertThat(hash).startsWith("$2a$12$").isNotEqualTo("password123");
        login("marta@abacus.test", "password123");
    }

    @Test
    void registrationRejectsRoleInjectionAndDuplicateNormalizedEmails() throws Exception {
        postJson("/api/users/register", Map.of("fullName", "Marta", "email", "marta@abacus.test",
                        "password", "password123", "role", "ADMIN"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isEqualTo(1);

        register("marta@abacus.test");
        postJson("/api/users/register", Map.of("fullName", "Marta", "email", "MARTA@ABACUS.TEST",
                        "password", "password123"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
    }

    @Test
    void validationUsesEnglishFieldErrorsAndRejectsWhitespaceOrExcessiveUtf8Passwords() throws Exception {
        postJson("/api/users/register", Map.of("fullName", " ", "email", "invalid", "password", "password123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.fullName").value("Full name is required."))
                .andExpect(jsonPath("$.fieldErrors.email").value("Email must be valid."));
        for (String password : new String[]{" ".repeat(8), "é".repeat(37), "short"}) {
            postJson("/api/users/register", Map.of("fullName", "Marta", "email", "marta@abacus.test", "password", password))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.password").isString());
        }
    }

    @Test
    void adminCanLoginByUsernameOrNormalizedEmailAndInvalidCredentialsAreGeneric() throws Exception {
        JsonNode response = login("admin", "adminadminadmin");
        assertThat(response.path("tokenType").asText()).isEqualTo("Bearer");
        assertThat(Instant.parse(response.path("expiresAt").asText())).isAfter(Instant.now());
        assertThat(response.path("user").has("passwordHash")).isFalse();
        login(" ADMIN@ABACUS.TEST ", "adminadminadmin");

        for (String identifier : new String[]{"admin", "unknown@abacus.test"}) {
            postJson("/api/users/login", Map.of("identifier", identifier, "password", "incorrect123"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                    .andExpect(jsonPath("$.message").value("Invalid credentials."));
        }
    }

    @Test
    void unauthenticatedAndRrhhRequestsCannotAccessAdministration() throws Exception {
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        register("marta@abacus.test");
        String token = token(login("marta@abacus.test", "password123"));
        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("RRHH"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void logoutRevokesOnlyCurrentSession() throws Exception {
        String first = token(login("admin", "adminadminadmin"));
        String second = token(login("admin", "adminadminadmin"));
        mvc.perform(post("/api/users/logout").header("Authorization", "Bearer " + first))
                .andExpect(status().isNoContent());
        expectUnauthorized(first);
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + second)).andExpect(status().isOk());
        introspect(first).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.userId").doesNotExist());
        introspect(second).andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void deactivationAndReactivationNeverRevivePreviouslyIssuedSessions() throws Exception {
        JsonNode user = register("marta@abacus.test");
        String admin = token(login("admin", "adminadminadmin"));
        String previous = token(login("marta@abacus.test", "password123"));

        updateUser(admin, user.path("id").asLong(), "marta@abacus.test", "RRHH", false).andExpect(status().isOk());
        expectUnauthorized(previous);
        introspect(previous).andExpect(jsonPath("$.active").value(false));
        postJson("/api/users/login", Map.of("identifier", "marta@abacus.test", "password", "password123"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        updateUser(admin, user.path("id").asLong(), "marta@abacus.test", "RRHH", true).andExpect(status().isOk());
        expectUnauthorized(previous);
        login("marta@abacus.test", "password123");
    }

    @Test
    void roleChangesRequireNewLoginBeforeGrantingNewPermissions() throws Exception {
        JsonNode user = register("marta@abacus.test");
        String admin = token(login("admin", "adminadminadmin"));
        String previous = token(login("marta@abacus.test", "password123"));

        updateUser(admin, user.path("id").asLong(), "marta@abacus.test", "ADMIN", true).andExpect(status().isOk());
        expectUnauthorized(previous);
        introspect(previous).andExpect(jsonPath("$.active").value(false));

        String renewed = token(login("marta@abacus.test", "password123"));
        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + renewed))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
        introspect(renewed).andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void lastActiveAdministratorCannotBeDisabledOrDemoted() throws Exception {
        JsonNode adminLogin = login("admin", "adminadminadmin");
        String admin = token(adminLogin);
        long id = adminLogin.path("user").path("id").asLong();
        updateUser(admin, id, "admin@abacus.test", "RRHH", true)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LAST_ACTIVE_ADMIN"));
        updateUser(admin, id, "admin@abacus.test", "ADMIN", false)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LAST_ACTIVE_ADMIN"));
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void adminUpdatesPreserveUsernameAndEnforceUniqueEmailAndExistingUsers() throws Exception {
        JsonNode adminLogin = login("admin", "adminadminadmin");
        String admin = token(adminLogin);
        JsonNode user = register("marta@abacus.test");
        updateUser(admin, user.path("id").asLong(), "admin@abacus.test", "RRHH", true)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
        updateUser(admin, Long.MAX_VALUE, "missing@abacus.test", "RRHH", true)
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        updateUser(admin, adminLogin.path("user").path("id").asLong(), "admin@abacus.test", "ADMIN", true)
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("admin"));
    }

    @Test
    void introspectionRequiresInternalCredentialAndReturnsOnlyExpectedIdentityFields() throws Exception {
        String token = token(login("admin", "adminadminadmin"));
        postJson("/internal/auth/introspect", Map.of("token", token))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(post("/internal/auth/introspect").header("X-Service-Token", "incorrect")
                        .contentType(MediaType.APPLICATION_JSON).content("not-json"))
                .andExpect(status().isUnauthorized());
        introspect(token).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.userId").isNumber()).andExpect(jsonPath("$.sessionId").isNumber())
                .andExpect(jsonPath("$.role").value("ADMIN")).andExpect(jsonPath("$.expiresAt").isString())
                .andExpect(jsonPath("$.email").doesNotExist()).andExpect(jsonPath("$.passwordHash").doesNotExist());
        introspect("not-a-token").andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void invalidSignaturesExpiredTokensAndInvalidIssuerAreRejected() throws Exception {
        String original = token(login("admin", "adminadminadmin"));
        JWTClaimsSet claims = SignedJWT.parse(original).getJWTClaimsSet();
        expectUnauthorized(sign(claims, "another-signing-secret-with-at-least-32-bytes"));
        expectUnauthorized(sign(new JWTClaimsSet.Builder(claims)
                .expirationTime(Date.from(Instant.now().minusSeconds(10))).build(), SECRET));
        expectUnauthorized(sign(new JWTClaimsSet.Builder(claims).issuer("another-issuer").build(), SECRET));
    }

    @Test
    void signedTokensCannotChangeSessionOwnerOrUseNonNumericSessionIds() throws Exception {
        String original = token(login("admin", "adminadminadmin"));
        JWTClaimsSet claims = SignedJWT.parse(original).getJWTClaimsSet();
        expectUnauthorized(sign(new JWTClaimsSet.Builder(claims).subject("999999").build(), SECRET));
        expectUnauthorized(sign(new JWTClaimsSet.Builder(claims).claim("sid", "1").build(), SECRET));
        expectUnauthorized(sign(new JWTClaimsSet.Builder(claims).claim("sid", 1.5).build(), SECRET));
    }

    @Test
    void healthIsPublicAndDefaultSpringLoginOrLogoutDoesNotCreateAnotherAuthenticationFlow() throws Exception {
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/login")).andExpect(status().isUnauthorized());
        mvc.perform(post("/logout")).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidHttpRequestsKeepTheirClientErrorStatusesAndSupportedMethods() throws Exception {
        String admin = token(login("admin", "adminadminadmin"));
        mvc.perform(get("/api/users/missing-endpoint").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(put("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, containsString("GET")))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
        mvc.perform(post("/api/users/login").contentType(MediaType.TEXT_PLAIN).content("invalid"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(header().string(HttpHeaders.ACCEPT, containsString(MediaType.APPLICATION_JSON_VALUE)))
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin)
                        .accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isNotAcceptable());
    }

    private JsonNode register(String email) throws Exception {
        return json.readTree(postJson("/api/users/register", Map.of("fullName", "Marta García", "email", email,
                        "password", "password123"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode login(String identifier, String password) throws Exception {
        return json.readTree(postJson("/api/users/login", Map.of("identifier", identifier, "password", password))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private ResultActions postJson(String path, Object body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)));
    }

    private ResultActions updateUser(String admin, long id, String email, String role, boolean active) throws Exception {
        return mvc.perform(put("/api/admin/users/{id}", id).header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of(
                        "fullName", "Updated user", "email", email, "role", role, "active", active))));
    }

    private ResultActions introspect(String token) throws Exception {
        return mvc.perform(post("/internal/auth/introspect").header("X-Service-Token", INTERNAL_TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(Map.of("token", token))));
    }

    private void expectUnauthorized(String token) throws Exception {
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private static String token(JsonNode response) {
        return response.path("accessToken").asText();
    }

    private static String sign(JWTClaimsSet claims, String secret) throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
        return jwt.serialize();
    }
}
