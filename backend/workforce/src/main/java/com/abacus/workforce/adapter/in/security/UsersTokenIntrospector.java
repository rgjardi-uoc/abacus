package com.abacus.workforce.adapter.in.security;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

public final class UsersTokenIntrospector implements OpaqueTokenIntrospector {

    private static final Logger LOGGER = LoggerFactory.getLogger(UsersTokenIntrospector.class);
    private static final Set<String> ROLES = Set.of("ADMIN", "RRHH");

    private final RestClient restClient;
    private final URI introspectionUri;
    private final String serviceToken;
    private final Clock clock;

    public UsersTokenIntrospector(RestClient restClient, URI introspectionUri, String serviceToken, Clock clock) {
        if (serviceToken == null || serviceToken.isBlank()) {
            throw new IllegalArgumentException("The internal authentication token must not be blank.");
        }
        this.restClient = restClient;
        this.introspectionUri = introspectionUri;
        this.serviceToken = serviceToken;
        this.clock = clock;
    }

    @Override
    public OAuth2AuthenticatedPrincipal introspect(String token) {
        if (token == null || token.isBlank()) {
            throw new BadOpaqueTokenException("The access token must not be blank.");
        }
        JsonNode response;
        try {
            response = restClient.post()
                    .uri(introspectionUri)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Service-Token", serviceToken)
                    .body(Map.of("token", token))
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException exception) {
            LOGGER.warn("No se pudo validar la sesión con el servicio de usuarios");
            throw new BadOpaqueTokenException("Token introspection is unavailable.");
        }
        if (response == null || !response.path("active").isBoolean()) {
            throw new BadOpaqueTokenException("The introspection response is invalid.");
        }
        if (!response.path("active").booleanValue()) {
            throw new BadOpaqueTokenException("The access token is invalid or inactive.");
        }
        Long userId = positiveLong(response, "userId");
        Long sessionId = positiveLong(response, "sessionId");
        JsonNode role = response.path("role");
        JsonNode expiration = response.path("expiresAt");
        if (!role.isTextual() || !ROLES.contains(role.textValue()) || !expiration.isTextual()) {
            throw new BadOpaqueTokenException("The introspection response is invalid.");
        }
        Instant expiresAt;
        try {
            expiresAt = Instant.parse(expiration.textValue());
        } catch (DateTimeParseException exception) {
            throw new BadOpaqueTokenException("The introspection expiration is invalid.");
        }
        if (!expiresAt.isAfter(clock.instant())) {
            throw new BadOpaqueTokenException("The access token has expired.");
        }
        Map<String, Object> attributes = Map.of(
                "active", true,
                "userId", userId,
                "sessionId", sessionId,
                "role", role.textValue(),
                "expiresAt", expiresAt,
                "exp", expiresAt);
        return new DefaultOAuth2AuthenticatedPrincipal(
                userId.toString(), attributes, List.of(new SimpleGrantedAuthority("ROLE_" + role.textValue())));
    }

    private static Long positiveLong(JsonNode response, String name) {
        JsonNode value = response.path(name);
        if (!value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() <= 0) {
            throw new BadOpaqueTokenException("The introspection identifier is invalid.");
        }
        return value.longValue();
    }
}

