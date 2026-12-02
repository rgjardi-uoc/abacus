package com.abacus.users.application;

import com.abacus.users.application.port.in.UserUseCase;
import com.abacus.users.application.port.out.PasswordHasher;
import com.abacus.users.application.port.out.SessionRepository;
import com.abacus.users.application.port.out.UserRepository;
import com.abacus.users.domain.PasswordPolicy;
import com.abacus.users.domain.User;
import com.abacus.users.domain.UserError;
import com.abacus.users.domain.UserException;
import com.abacus.users.domain.UserRole;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService implements UserUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserService.class);

    private final UserRepository users;
    private final SessionRepository sessions;
    private final PasswordHasher passwords;
    private final Clock clock;

    public UserService(UserRepository users, SessionRepository sessions, PasswordHasher passwords, Clock clock) {
        this.users = users;
        this.sessions = sessions;
        this.passwords = passwords;
        this.clock = clock;
    }

    @Override
    @Transactional
    public User register(String fullName, String email, String password) {
        String normalizedName = normalizeName(fullName);
        String normalizedEmail = normalizeEmail(email);
        PasswordPolicy.validate(password);
        ensureEmailAvailable(normalizedEmail, null);
        User user = users.save(new User(null, normalizedName, normalizedEmail, null,
                passwords.encode(password), UserRole.RRHH, true, clock.instant()));
        LOGGER.info("Usuario registrado con id {}", user.id());
        return user;
    }

    @Override
    @Transactional(readOnly = true)
    public User getUser(Long id) {
        return users.findById(id).orElseThrow(UserService::userNotFound);
    }

    @Override
    @Transactional(readOnly = true)
    public List<User> listUsers() {
        return users.findAll();
    }

    @Override
    @Transactional
    public User updateUser(Long id, String fullName, String email, UserRole role, boolean active) {
        String normalizedName = normalizeName(fullName);
        String normalizedEmail = normalizeEmail(email);
        if (role == null) {
            throw new UserException(UserError.VALIDATION_ERROR, "Invalid user role.",
                    Map.of("role", "Role is required."));
        }
        List<User> lockedUsers = users.findAllForUpdate();
        User existing = lockedUsers.stream().filter(user -> user.id().equals(id))
                .findFirst().orElseThrow(UserService::userNotFound);
        if (existing.active() && existing.role() == UserRole.ADMIN && (!active || role != UserRole.ADMIN)) {
            long administratorCount = lockedUsers.stream()
                    .filter(user -> user.active() && user.role() == UserRole.ADMIN).count();
            if (administratorCount == 1) {
                throw new UserException(UserError.LAST_ACTIVE_ADMIN,
                        "The last active administrator cannot be deactivated or demoted.");
            }
        }
        ensureEmailAvailable(normalizedEmail, id);
        User updated = users.save(new User(existing.id(), normalizedName, normalizedEmail, existing.username(),
                existing.passwordHash(), role, active, existing.createdAt()));
        if (existing.role() != role || existing.active() != active) {
            sessions.revokeAllForUser(id, clock.instant());
        }
        LOGGER.info("Datos del usuario {} actualizados", id);
        return updated;
    }

    private void ensureEmailAvailable(String email, Long currentUserId) {
        if (users.findByEmail(email).filter(user -> !user.id().equals(currentUserId)).isPresent()) {
            throw new UserException(UserError.EMAIL_ALREADY_EXISTS, "An account with this email already exists.");
        }
    }

    private static String normalizeName(String fullName) {
        String value = fullName == null ? "" : fullName.strip();
        if (value.isBlank() || value.length() > 120) {
            throw new UserException(UserError.VALIDATION_ERROR, "Invalid full name.",
                    Map.of("fullName", "Full name is required and must contain at most 120 characters."));
        }
        return value;
    }

    private static String normalizeEmail(String email) {
        String value = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (value.isBlank() || value.length() > 180) {
            throw new UserException(UserError.VALIDATION_ERROR, "Invalid email.",
                    Map.of("email", "A valid email is required and must contain at most 180 characters."));
        }
        return value;
    }

    private static UserException userNotFound() {
        return new UserException(UserError.USER_NOT_FOUND, "User was not found.");
    }
}
