package com.abacus.scenario.adapter.in.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.client.RestClient;

@Configuration
public class SecurityConfiguration {

    @Bean
    OpaqueTokenIntrospector usersTokenIntrospector(
            @Value("${AUTH_INTROSPECTION_URL:http://users:8080/internal/auth/introspect}") URI introspectionUri,
            @Value("${INTERNAL_AUTH_TOKEN}") String serviceToken) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(3));
        RestClient restClient = RestClient.builder().requestFactory(requestFactory).build();
        return new UsersTokenIntrospector(restClient, introspectionUri, serviceToken, Clock.systemUTC());
    }

    @Bean
    @SuppressWarnings("java:S4502")
    SecurityFilterChain securityFilterChain(
            HttpSecurity http, OpaqueTokenIntrospector introspector, ObjectMapper objectMapper) throws Exception {
        AuthenticationEntryPoint authenticationRequired = (request, response, exception) -> {
            response.setStatus(401);
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(),
                    Map.of("code", "UNAUTHORIZED", "message", "Authentication is required."));
        };
        AccessDeniedHandler accessDenied = (request, response, exception) -> {
            response.setStatus(403);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(),
                    Map.of("code", "FORBIDDEN", "message", "Access is denied."));
        };
        http.csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/scenarios", "/api/scenarios/**").hasAnyRole("RRHH", "ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationRequired)
                        .accessDeniedHandler(accessDenied))
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .authenticationEntryPoint(authenticationRequired)
                        .accessDeniedHandler(accessDenied)
                        .opaqueToken(opaque -> opaque.introspector(introspector)));
        return http.build();
    }
}

