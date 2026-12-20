package com.abacus.users.adapter.out.persistence;

import com.abacus.users.domain.UserSession;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "user_sessions")
public class SessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected SessionEntity() {
    }

    static SessionEntity from(UserSession session) {
        SessionEntity entity = new SessionEntity();
        entity.id = session.id();
        entity.userId = session.userId();
        entity.createdAt = session.createdAt();
        entity.expiresAt = session.expiresAt();
        entity.revokedAt = session.revokedAt();
        return entity;
    }

    UserSession toDomain() {
        return new UserSession(id, userId, createdAt, expiresAt, revokedAt);
    }
}
