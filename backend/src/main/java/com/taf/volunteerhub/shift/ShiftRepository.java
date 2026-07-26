package com.taf.volunteerhub.shift;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface ShiftRepository extends JpaRepository<Shift, UUID> {

    // ---- Tenant-scoped reads --------------------------------------------
    // Every read that could cross tenants takes the organization id as a
    // mandatory filter. A coordinator can only ever ask for shifts WITHIN
    // an org they belong to; the service layer supplies that org id from the
    // authenticated principal, never from the client.

    Page<Shift> findByOrganizationId(UUID organizationId, Pageable pageable);

    /** Load one shift, but only if it belongs to the given org. */
    Optional<Shift> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Query("""
            SELECT s FROM Shift s
             WHERE s.organization.id = :organizationId
               AND s.status = com.taf.volunteerhub.shift.ShiftStatus.PUBLISHED
               AND s.startsAt > :now
             ORDER BY s.startsAt ASC
            """)
    Page<Shift> findUpcoming(@Param("organizationId") UUID organizationId,
                             @Param("now") Instant now,
                             Pageable pageable);

    // ---- THE atomic claim ----------------------------------------------
    /**
     * Claim one spot on a shift, race-free.
     *
     * This is a single atomic UPDATE. PostgreSQL takes a row lock for the
     * duration of the statement, so the "is there room?" check
     * (spots_taken < capacity) and the increment happen indivisibly. Twenty
     * concurrent callers on a one-spot shift produce exactly one row updated
     * and nineteen rows-updated = 0. No read-modify-write window exists to
     * race in, which is why there is deliberately no claim() method on the
     * Shift entity — reading the counter into Java first is the bug.
     *
     * We also bump the @Version column by hand. Bulk JPQL updates do NOT
     * touch @Version automatically, and skipping it would be a silent
     * data-loss trap: a coordinator who loaded this shift a moment earlier
     * could later save an edit and, because Hibernate writes every column of
     * the managed entity, overwrite spots_taken with their stale value. By
     * advancing the version here, any such stale full-entity save fails its
     * optimistic-lock check and is safely rejected instead.
     *
     * The database CHECK (spots_taken <= capacity) from V1 sits underneath
     * all of this as a last-resort backstop.
     *
     * @return 1 if a spot was claimed, 0 if the shift was full, unpublished,
     *         or not found.
     */

    @Transactional
    @Modifying
    @Query("""
            UPDATE Shift s
               SET s.spotsTaken = s.spotsTaken + 1,
                   s.version    = s.version + 1
             WHERE s.id = :shiftId
               AND s.status = com.taf.volunteerhub.shift.ShiftStatus.PUBLISHED
               AND s.spotsTaken < s.capacity
            """)
    int claimSpot(@Param("shiftId") UUID shiftId);

    /**
     * Release a previously claimed spot (on cancellation). Guarded so the
     * counter can never go negative — mirrors the lower half of the CHECK.
     *
     * @return 1 if a spot was released, 0 if the counter was already at zero.
     */
    @Transactional
    @Modifying
    @Query("""
            UPDATE Shift s
               SET s.spotsTaken = s.spotsTaken - 1,
                   s.version    = s.version + 1
             WHERE s.id = :shiftId
               AND s.spotsTaken > 0
            """)
    int releaseSpot(@Param("shiftId") UUID shiftId);
}
