package com.abacus.workforce.adapter.in.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.SocketTimeoutException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class UsersTokenIntrospectorTest {

    private static final String ENDPOINT = "https://users.internal/internal/auth/introspect";
    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final String FUTURE = "2026-12-02T11:00:00Z";

    private MockRestServiceServer users;
    private UsersTokenIntrospector introspector;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        users = MockRestServiceServer.bindTo(builder).build();
        introspector = new UsersTokenIntrospector(
                builder.build(), URI.create(ENDPOINT), "internal-test-secret", Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void obtainsIdentityAndRoleFromTheAuthoritativeUsersService() {
        users.expect(requestTo(ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Service-Token", "internal-test-secret"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"token\":\"signed-jwt\"}"))
                .andRespond(withSuccess(activeResponse("RRHH", FUTURE), MediaType.APPLICATION_JSON));

        OAuth2AuthenticatedPrincipal principal = introspector.introspect("signed-jwt");

        assertThat(principal.getName()).isEqualTo("42");
        assertThat(principal.<Long>getAttribute("userId")).isEqualTo(42L);
        assertThat(principal.<Long>getAttribute("sessionId")).isEqualTo(7L);
        assertThat(principal.<Instant>getAttribute("exp")).isEqualTo(Instant.parse(FUTURE));
        assertThat(principal.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_RRHH");
        users.verify();
    }

    @ParameterizedTest
    @MethodSource("invalidResponses")
    void rejectsInactiveExpiredOrMalformedIntrospectionResponses(String response) {
        users.expect(requestTo(ENDPOINT)).andRespond(withSuccess(response, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> introspector.introspect("signed-jwt"))
                .isInstanceOf(BadOpaqueTokenException.class);

        users.verify();
    }

    @Test
    void rejectsTheTokenWhenTheInternalCredentialIsRejected() {
        users.expect(requestTo(ENDPOINT)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> introspector.introspect("signed-jwt"))
                .isInstanceOf(BadOpaqueTokenException.class)
                .hasMessage("Token introspection is unavailable.");

        users.verify();
    }

    @Test
    void failsClosedWhenTheUsersServiceFails() {
        users.expect(requestTo(ENDPOINT)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> introspector.introspect("signed-jwt"))
                .isInstanceOf(BadOpaqueTokenException.class)
                .hasMessage("Token introspection is unavailable.");

        users.verify();
    }

    @Test
    void failsClosedOnTimeout() {
        users.expect(requestTo(ENDPOINT))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> introspector.introspect("signed-jwt"))
                .isInstanceOf(BadOpaqueTokenException.class)
                .hasMessage("Token introspection is unavailable.");

        users.verify();
    }

    @Test
    void requiresAnInternalCredentialInsteadOfUsingAnInsecureDefault() {
        assertThatThrownBy(() -> new UsersTokenIntrospector(
                RestClient.create(), URI.create(ENDPOINT), " ", Clock.fixed(NOW, ZoneOffset.UTC)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void consultsUsersAgainAfterASessionIsRevoked() {
        users.expect(requestTo(ENDPOINT))
                .andRespond(withSuccess(activeResponse("ADMIN", FUTURE), MediaType.APPLICATION_JSON));
        users.expect(requestTo(ENDPOINT))
                .andRespond(withSuccess("{\"active\":false}", MediaType.APPLICATION_JSON));

        introspector.introspect("same-jwt");
        assertThatThrownBy(() -> introspector.introspect("same-jwt"))
                .isInstanceOf(BadOpaqueTokenException.class);

        users.verify();
    }

    private static Stream<String> invalidResponses() {
        String valid = activeResponse("ADMIN", FUTURE);
        return Stream.of(
                "{}",
                "[]",
                "null",
                "{not-json",
                "{\"active\":false}",
                "{\"active\":\"true\"}",
                "{\"active\":true}",
                valid.replace("\"userId\":42", "\"userId\":\"42\""),
                valid.replace("\"userId\":42", "\"userId\":42.5"),
                valid.replace("\"userId\":42", "\"userId\":0"),
                valid.replace("\"userId\":42", "\"userId\":9223372036854775808"),
                valid.replace("\"sessionId\":7", "\"sessionId\":\"7\""),
                valid.replace("\"sessionId\":7", "\"sessionId\":-1"),
                activeResponse("SUPERADMIN", FUTURE),
                activeResponse("ADMIN", NOW.toString()),
                activeResponse("ADMIN", NOW.minusSeconds(1).toString()),
                activeResponse("ADMIN", "invalid-date"),
                valid.replace("\"expiresAt\":\"" + FUTURE + "\"", "\"expiresAt\":123"));
    }

    private static String activeResponse(String role, String expiration) {
        return """
                {"active":true,"userId":42,"sessionId":7,"role":"%s","expiresAt":"%s"}
                """.formatted(role, expiration);
    }
}

