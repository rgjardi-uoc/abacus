package com.abacus.users.adapter.in.rest;

import com.abacus.users.application.port.in.AuthenticationUseCase;
import com.abacus.users.domain.SessionIdentity;
import com.abacus.users.domain.UserRole;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InternalAuthController {

    private final AuthenticationUseCase authentication;

    public InternalAuthController(AuthenticationUseCase authentication) {
        this.authentication = authentication;
    }

    @PostMapping("/internal/auth/introspect")
    public IntrospectionResponse introspect(@RequestBody IntrospectionRequest request) {
        return authentication.authenticate(request.token()).map(IntrospectionResponse::from)
                .orElseGet(() -> new IntrospectionResponse(false, null, null, null, null));
    }

    public record IntrospectionRequest(String token) {

        @Override
        public String toString() {
            return "IntrospectionRequest";
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record IntrospectionResponse(boolean active, Long userId, Long sessionId,
                                        UserRole role, Instant expiresAt) {

        static IntrospectionResponse from(SessionIdentity identity) {
            return new IntrospectionResponse(true, identity.userId(), identity.sessionId(),
                    identity.role(), identity.expiresAt());
        }
    }
}
