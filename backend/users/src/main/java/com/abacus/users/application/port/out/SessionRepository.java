package com.abacus.users.application.port.out;

import com.abacus.users.domain.UserSession;
import java.time.Instant;
import java.util.Optional;

public interface SessionRepository {

    UserSession save(UserSession session);

    Optional<UserSession> findById(Long id);

    void revoke(Long id, Instant instant);

    void revokeAllForUser(Long userId, Instant instant);
}
