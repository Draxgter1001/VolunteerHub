package com.taf.volunteerhub.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    /** Lookup by the SHA-256 hash we store (never the raw token). */
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Reuse-detection hammer. When a already-rotated refresh token is presented
     * again — the signal of a stolen token — we revoke every active token the
     * user holds, forcing a fresh login everywhere. Bulk update: one statement,
     * no entity loading.
     */
    @Modifying
    @Query("""
            UPDATE RefreshToken t
               SET t.revokedAt = :now
             WHERE t.user.id = :userId
               AND t.revokedAt IS NULL
            """)
    int revokeAllActiveForUser(@Param("userId") UUID userId, @Param("now") Instant now);

    /** Housekeeping for a scheduled job: purge tokens that expired long ago. */
    @Modifying
    @Query("DELETE FROM RefreshToken t WHERE t.expiresAt < :cutoff")
    int deleteAllExpiredBefore(@Param("cutoff") Instant cutoff);
}
