package com.abacus.users.adapter.out.persistence;

import com.abacus.users.application.port.out.SessionRepository;
import com.abacus.users.domain.UserSession;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class SessionJpaAdapter implements SessionRepository {

    private final SessionSpringDataRepository repository;

    public SessionJpaAdapter(SessionSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    public UserSession save(UserSession session) {
        return repository.saveAndFlush(SessionEntity.from(session)).toDomain();
    }

    @Override
    public Optional<UserSession> findById(Long id) {
        return repository.findById(id).map(SessionEntity::toDomain);
    }

    @Override
    public void revoke(Long id, Instant instant) {
        repository.revoke(id, instant);
    }

    @Override
    public void revokeAllForUser(Long userId, Instant instant) {
        repository.revokeAllForUser(userId, instant);
    }
}
