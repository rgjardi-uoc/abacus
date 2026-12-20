package com.abacus.users.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.abacus.users.application.port.out.PasswordHasher;
import com.abacus.users.application.port.out.SessionRepository;
import com.abacus.users.application.port.out.UserRepository;
import com.abacus.users.domain.User;
import com.abacus.users.domain.UserError;
import com.abacus.users.domain.UserException;
import com.abacus.users.domain.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T10:00:00Z");

    @Mock
    UserRepository users;
    @Mock
    SessionRepository sessions;
    @Mock
    PasswordHasher passwords;

    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(users, sessions, passwords, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void registrationAlwaysCreatesActiveRrhhWithNormalizedEmailAndHashedPassword() {
        when(users.findByEmail("marta@abacus.test")).thenReturn(Optional.empty());
        when(passwords.encode("password123")).thenReturn("encoded");
        when(users.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        User registered = service.register("  Marta García  ", " MARTA@ABACUS.TEST ", "password123");

        assertThat(registered.fullName()).isEqualTo("Marta García");
        assertThat(registered.email()).isEqualTo("marta@abacus.test");
        assertThat(registered.username()).isNull();
        assertThat(registered.role()).isEqualTo(UserRole.RRHH);
        assertThat(registered.active()).isTrue();
        assertThat(registered.passwordHash()).isEqualTo("encoded");
        assertThat(registered.toString()).doesNotContain("encoded");
    }

    @Test
    void duplicateEmailIsReportedWithoutCreatingAnAccount() {
        when(users.findByEmail("marta@abacus.test"))
                .thenReturn(Optional.of(user(2L, UserRole.RRHH, true)));

        assertThatThrownBy(() -> service.register("Marta", "marta@abacus.test", "password123"))
                .isInstanceOfSatisfying(UserException.class,
                        exception -> assertThat(exception.code()).isEqualTo(UserError.EMAIL_ALREADY_EXISTS));
        verify(users, never()).save(any());
    }

    @Test
    void lastActiveAdministratorCannotBeDemotedOrDisabled() {
        User existing = user(1L, UserRole.ADMIN, true);
        when(users.findById(1L)).thenReturn(Optional.of(existing));
        when(users.findAll()).thenReturn(List.of(existing));

        assertThatThrownBy(() -> service.updateUser(1L, "Admin", "admin@abacus.test", UserRole.RRHH, true))
                .isInstanceOfSatisfying(UserException.class,
                        exception -> assertThat(exception.code()).isEqualTo(UserError.LAST_ACTIVE_ADMIN));
        assertThatThrownBy(() -> service.updateUser(1L, "Admin", "admin@abacus.test", UserRole.ADMIN, false))
                .isInstanceOfSatisfying(UserException.class,
                        exception -> assertThat(exception.code()).isEqualTo(UserError.LAST_ACTIVE_ADMIN));
        verify(users, never()).save(any());
    }

    @Test
    void roleChangesRevokeAllSessionsAndPreserveUsername() {
        User existing = user(2L, UserRole.RRHH, true);
        when(users.findById(2L)).thenReturn(Optional.of(existing));
        when(users.findByEmail("updated@abacus.test")).thenReturn(Optional.empty());
        when(users.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        User updated = service.updateUser(2L, "Updated", "updated@abacus.test", UserRole.ADMIN, true);

        assertThat(updated.username()).isEqualTo(existing.username());
        verify(sessions).revokeAllForUser(2L, NOW);
    }

    @Test
    void changingOnlyPersonalDetailsKeepsExistingSessions() {
        User existing = user(2L, UserRole.RRHH, true);
        when(users.findById(2L)).thenReturn(Optional.of(existing));
        when(users.findByEmail("updated@abacus.test")).thenReturn(Optional.empty());
        when(users.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.updateUser(2L, "Updated", "updated@abacus.test", UserRole.RRHH, true);

        verify(sessions, never()).revokeAllForUser(any(), any());
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().passwordHash()).isEqualTo(existing.passwordHash());
    }

    private static User user(Long id, UserRole role, boolean active) {
        return new User(id, "User", id == 1L ? "admin@abacus.test" : "marta@abacus.test",
                null, "encoded", role, active, NOW);
    }
}
