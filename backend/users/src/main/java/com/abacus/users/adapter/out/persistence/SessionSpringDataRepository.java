package com.abacus.users.adapter.out.persistence;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessionSpringDataRepository extends JpaRepository<SessionEntity, Long> {

    @Modifying
    @Query("update SessionEntity s set s.revokedAt = :instant where s.id = :id and s.revokedAt is null")
    void revoke(@Param("id") Long id, @Param("instant") Instant instant);

    @Modifying
    @Query("update SessionEntity s set s.revokedAt = :instant where s.userId = :userId and s.revokedAt is null")
    void revokeAllForUser(@Param("userId") Long userId, @Param("instant") Instant instant);
}
