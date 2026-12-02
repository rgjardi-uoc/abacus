package com.abacus.users.application;

import com.abacus.users.application.port.in.AuthenticationUseCase;
import com.abacus.users.application.port.out.AccessTokenCodec;
import com.abacus.users.application.port.out.PasswordHasher;
import com.abacus.users.application.port.out.SessionRepository;
import com.abacus.users.application.port.out.UserRepository;
import com.abacus.users.domain.LoginResult;
import com.abacus.users.domain.PasswordPolicy;
import com.abacus.users.domain.SessionIdentity;
import com.abacus.users.domain.TokenClaims;
import com.abacus.users.domain.User;
import com.abacus.users.domain.UserError;
import com.abacus.users.domain.UserException;
import com.abacus.users.domain.UserSession;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthenticationService implements AuthenticationUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticationService.class);

    private final UserRepository users;
    private final SessionRepository sessions;
    private final PasswordHasher passwords;
    private final AccessTokenCodec tokens;
    private final Clock clock;
    private final Duration tokenTtl;

    public AuthenticationService(UserRepository users, SessionRepository sessions, PasswordHasher passwords,
                                 AccessTokenCodec tokens, Clock clock,
                                 @Value("${abacus.auth.token-ttl}") Duration tokenTtl) {
        if (tokenTtl == null || tokenTtl.compareTo(Duration.ofSeconds(1)) < 0) {
            throw new IllegalArgumentException("AUTH_TOKEN_TTL must be at least one second.");
        }
        this.users = users;
        this.sessions = sessions;
        this.passwords = passwords;
        this.tokens = tokens;
        this.clock = clock;
        this.tokenTtl = tokenTtl;
    }

    @Override
    @Transactional
    public LoginResult login(String identifier, String password) {
        String normalizedIdentifier = identifier == null ? "" : identifier.strip().toLowerCase(Locale.ROOT);
        Optional<User> candidate = users.findByIdentifier(normalizedIdentifier);
        boolean matches = PasswordPolicy.canVerify(password)
                && passwords.matches(password, candidate.map(User::passwordHash).orElse(null));
        if (!matches || candidate.isEmpty()) {
            throw invalidCredentials();
        }
        User user = users.findByIdForUpdate(candidate.get().id()).orElseThrow(AuthenticationService::invalidCredentials);
        if (!user.active()) {
            throw invalidCredentials();
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        UserSession session = sessions.save(new UserSession(null, user.id(), now,
                now.plus(tokenTtl).truncatedTo(ChronoUnit.SECONDS), null));
        String accessToken = tokens.encode(user, session);
        LOGGER.info("Sesión iniciada para el usuario {}", user.id());
        return new LoginResult(accessToken, session.expiresAt(), user);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<SessionIdentity> authenticate(String token) {
        return tokens.decode(token).flatMap(this::findActiveIdentity);
    }

    private Optional<SessionIdentity> findActiveIdentity(TokenClaims claims) {
        Instant now = clock.instant();
        return sessions.findById(claims.sessionId())
                .filter(session -> session.userId().equals(claims.userId()))
                .filter(session -> session.expiresAt().equals(claims.expiresAt()))
                .filter(session -> session.isActiveAt(now))
                .flatMap(session -> users.findById(session.userId())
                        .filter(User::active)
                        .map(user -> new SessionIdentity(user.id(), session.id(), user.role(), session.expiresAt())));
    }

    @Override
    @Transactional
    public void logout(Long sessionId) {
        sessions.revoke(sessionId, clock.instant());
        LOGGER.info("Sesión cerrada correctamente");
    }

    private static UserException invalidCredentials() {
        return new UserException(UserError.INVALID_CREDENTIALS, "Invalid credentials.");
    }
}
