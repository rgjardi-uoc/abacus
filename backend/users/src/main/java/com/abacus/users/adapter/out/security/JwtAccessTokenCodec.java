package com.abacus.users.adapter.out.security;

import com.abacus.users.adapter.in.security.AuthSettings;
import com.abacus.users.application.port.out.AccessTokenCodec;
import com.abacus.users.domain.TokenClaims;
import com.abacus.users.domain.User;
import com.abacus.users.domain.UserSession;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

@Component
public class JwtAccessTokenCodec implements AccessTokenCodec {

    private final NimbusJwtEncoder encoder;
    private final NimbusJwtDecoder decoder;

    public JwtAccessTokenCodec(AuthSettings settings, Clock clock) {
        byte[] secret = settings.jwtSecret();
        encoder = new NimbusJwtEncoder(new ImmutableSecret<>(secret));
        decoder = NimbusJwtDecoder.withSecretKey(new SecretKeySpec(secret, "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256).build();
        JwtTimestampValidator timestamps = new JwtTimestampValidator(Duration.ZERO);
        timestamps.setClock(clock);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(timestamps, new JwtIssuerValidator("abacus")));
    }

    @Override
    public String encode(User user, UserSession session) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("abacus")
                .subject(user.id().toString())
                .issuedAt(session.createdAt())
                .expiresAt(session.expiresAt())
                .claim("sid", session.id())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    @Override
    public Optional<TokenClaims> decode(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Jwt jwt = decoder.decode(token);
            Long userId = Long.valueOf(jwt.getSubject());
            Object rawSessionId = jwt.getClaim("sid");
            if (!(rawSessionId instanceof Long || rawSessionId instanceof Integer)) {
                return Optional.empty();
            }
            Long sessionId = ((Number) rawSessionId).longValue();
            if (userId <= 0 || sessionId <= 0 || jwt.getExpiresAt() == null) {
                return Optional.empty();
            }
            return Optional.of(new TokenClaims(userId, sessionId, jwt.getExpiresAt()));
        } catch (JwtException | IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
