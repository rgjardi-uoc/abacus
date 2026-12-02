package com.abacus.workforce.adapter.in.security;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = SecurityConfigurationTest.SecurityTestController.class,
        properties = "INTERNAL_AUTH_TOKEN=test-internal-secret")
@Import({SecurityConfiguration.class, SecurityConfigurationTest.SecurityTestController.class})
class SecurityConfigurationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OpaqueTokenIntrospector introspector;

    @Test
    void healthChecksRemainPublic() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
        verifyNoInteractions(introspector);
    }

    @Test
    void protectedRequestsRequireBearerAuthentication() throws Exception {
        mockMvc.perform(get("/api/test/protected"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andExpect(content().json("""
                        {"code":"UNAUTHORIZED","message":"Authentication is required."}
                        """));
        verifyNoInteractions(introspector);
    }

    @Test
    void doesNotAcceptTokensInQueryParametersOrSessionCookies() throws Exception {
        mockMvc.perform(get("/api/test/protected").param("access_token", "signed-jwt")
                        .header(HttpHeaders.COOKIE, "JSESSIONID=previous-session"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(introspector);
    }

    @Test
    void rrhhCanAccessProtectedResourcesWithVerifiedIdentity() throws Exception {
        when(introspector.introspect("rrhh-jwt")).thenReturn(principal("RRHH"));

        mockMvc.perform(get("/api/test/protected").header(HttpHeaders.AUTHORIZATION, "Bearer rrhh-jwt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("42"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    @Test
    void rrhhCannotAccessAdminResourcesOrOverrideItsRoleWithAHeader() throws Exception {
        when(introspector.introspect("rrhh-jwt")).thenReturn(principal("RRHH"));

        mockMvc.perform(get("/api/admin/test")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer rrhh-jwt")
                        .header("X-Role", "ADMIN"))
                .andExpect(status().isForbidden())
                .andExpect(content().json("""
                        {"code":"FORBIDDEN","message":"Access is denied."}
                        """));
    }

    @Test
    void adminCanAccessAdminResources() throws Exception {
        when(introspector.introspect("admin-jwt")).thenReturn(principal("ADMIN"));

        mockMvc.perform(get("/api/admin/test").header(HttpHeaders.AUTHORIZATION, "Bearer admin-jwt"))
                .andExpect(status().isOk());
    }

    @Test
    void revokedOrExpiredTokensReceiveGenericUnauthorizedResponse() throws Exception {
        when(introspector.introspect("revoked-jwt"))
                .thenThrow(new BadOpaqueTokenException("The access token is invalid or inactive."));

        mockMvc.perform(get("/api/test/protected").header(HttpHeaders.AUTHORIZATION, "Bearer revoked-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json("""
                        {"code":"UNAUTHORIZED","message":"Authentication is required."}
                        """));
    }

    @Test
    void everyRequestRevalidatesTheSession() throws Exception {
        when(introspector.introspect("same-jwt"))
                .thenReturn(principal("RRHH"))
                .thenThrow(new BadOpaqueTokenException("The access token is invalid or inactive."));

        mockMvc.perform(get("/api/test/protected").header(HttpHeaders.AUTHORIZATION, "Bearer same-jwt"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/test/protected").header(HttpHeaders.AUTHORIZATION, "Bearer same-jwt"))
                .andExpect(status().isUnauthorized());

        verify(introspector, times(2)).introspect("same-jwt");
    }

    private static OAuth2AuthenticatedPrincipal principal(String role) {
        return new DefaultOAuth2AuthenticatedPrincipal(
                "42", Map.of("userId", 42L, "sessionId", 7L, "role", role),
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @RestController
    static class SecurityTestController {

        @GetMapping({"/actuator/health", "/actuator/health/readiness"})
        Map<String, String> health() {
            return Map.of("status", "UP");
        }

        @GetMapping("/api/test/protected")
        Map<String, String> protectedResource(Authentication authentication) {
            return Map.of("userId", authentication.getName());
        }

        @GetMapping("/api/admin/test")
        Map<String, Boolean> adminResource() {
            return Map.of("allowed", true);
        }
    }
}

