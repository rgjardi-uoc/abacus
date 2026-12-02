package com.abacus.users.adapter.in.security;

import com.abacus.users.application.port.in.AuthenticationUseCase;
import com.abacus.users.domain.SessionIdentity;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.transaction.TransactionException;
import org.springframework.web.filter.OncePerRequestFilter;

public class SessionAuthenticationFilter extends OncePerRequestFilter {

    private final AuthenticationUseCase authentication;
    private final AuthSettings settings;
    private final ApiSecurityErrors errors;
    private final DefaultBearerTokenResolver bearerTokens = new DefaultBearerTokenResolver();

    public SessionAuthenticationFilter(AuthenticationUseCase authentication, AuthSettings settings,
                                       ApiSecurityErrors errors) {
        this.authentication = authentication;
        this.settings = settings;
        this.errors = errors;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if ("/internal/auth/introspect".equals(path)) {
            if (!settings.trustsInternalToken(request.getHeader("X-Service-Token"))) {
                errors.unauthorized(response);
                return;
            }
            chain.doFilter(request, response);
            return;
        }
        if (path.startsWith("/actuator/health") || (request.getMethod().equals("POST")
                && (path.equals("/api/users/register") || path.equals("/api/users/login")))) {
            chain.doFilter(request, response);
            return;
        }
        try {
            String token = bearerTokens.resolve(request);
            if (token != null) {
                Optional<SessionIdentity> identity = authentication.authenticate(token);
                if (identity.isEmpty()) {
                    errors.unauthorized(response);
                    return;
                }
                SessionIdentity principal = identity.get();
                var authenticated = UsernamePasswordAuthenticationToken.authenticated(principal, null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + principal.role().name())));
                SecurityContextHolder.getContext().setAuthentication(authenticated);
            }
        } catch (AuthenticationException | DataAccessException | TransactionException exception) {
            errors.unauthorized(response);
            return;
        }
        chain.doFilter(request, response);
    }
}
