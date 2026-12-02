package com.abacus.users.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.abacus.users.application.port.out.AccessTokenCodec;
import com.abacus.users.application.port.out.PasswordHasher;
import com.abacus.users.application.port.out.SessionRepository;
import com.abacus.users.application.port.out.UserRepository;
import com.abacus.users.domain.TokenClaims;
import com.abacus.users.domain.User;
import com.abacus.users.domain.UserError;
import com.abacus.users.domain.UserException;
import com.abacus.users.domain.UserRole;
import com.abacus.users.domain.UserSession;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");
    private static final Instant EXPIRES = NOW.plusSeconds(1800);

    @Mock
    UserRepository users;
    @Mock
    SessionRepository sessions;
    @Mock
    PasswordHasher passwords;
    @Mock
    AccessTokenCodec tokens;

    private AuthenticationService service;

    @BeforeEach
    void setUp() {
        service = new AuthenticationService(users, sessions, passwords, tokens,
                Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofMinutes(30));
    }

    @Test
    void revokedSessionsCannotAuthenticate() {
        when(tokens.decode("token")).thenReturn(Optional.of(new TokenClaims(2L, 3L, EXPIRES)));
        when(sessions.findById(3L)).thenReturn(Optional.of(new UserSession(3L, 2L, NOW, EXPIRES, NOW)));

        assertThat(service.authenticate("token")).isEmpty();
        verify(users, never()).findById(any());
    }

    @Test
    void sessionAndTokenMustBelongToSameUser() {
        when(tokens.decode("token")).thenReturn(Optional.of(new TokenClaims(2L, 3L, EXPIRES)));
        when(sessions.findById(3L)).thenReturn(Optional.of(new UserSession(3L, 7L, NOW, EXPIRES, null)));

        assertThat(service.authenticate("token")).isEmpty();
    }

    @Test
    void sessionIsExpiredAtItsExactExpiryInstant() {
        when(tokens.decode("token")).thenReturn(Optional.of(new TokenClaims(2L, 3L, NOW)));
        when(sessions.findById(3L)).thenReturn(Optional.of(new UserSession(3L, 2L, NOW.minusSeconds(1800), NOW, null)));

        assertThat(service.authenticate("token")).isEmpty();
    }

    @Test
    void deactivatedAccountsCannotAuthenticateEvenWithAnUnrevokedSession() {
        when(tokens.decode("token")).thenReturn(Optional.of(new TokenClaims(2L, 3L, EXPIRES)));
        when(sessions.findById(3L)).thenReturn(Optional.of(new UserSession(3L, 2L, NOW, EXPIRES, null)));
        when(users.findById(2L)).thenReturn(Optional.of(user(false)));

        assertThat(service.authenticate("token")).isEmpty();
    }

    @Test
    void loginRechecksActiveStatusAfterPasswordVerification() {
        when(users.findByIdentifier("marta@abacus.test")).thenReturn(Optional.of(user(true)));
        when(passwords.matches("password123", "encoded")).thenReturn(true);
        when(users.findByIdForUpdate(2L)).thenReturn(Optional.of(user(false)));

        assertThatThrownBy(() -> service.login("MARTA@ABACUS.TEST", "password123"))
                .isInstanceOfSatisfying(UserException.class,
                        exception -> assertThat(exception.code()).isEqualTo(UserError.INVALID_CREDENTIALS));
        verify(sessions, never()).save(any());
    }

    private static User user(boolean active) {
        return new User(2L, "Marta", "marta@abacus.test", null, "encoded", UserRole.RRHH, active, NOW);
    }
}
