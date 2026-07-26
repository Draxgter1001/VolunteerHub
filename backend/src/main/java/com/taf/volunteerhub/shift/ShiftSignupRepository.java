package com.taf.volunteerhub.shift;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShiftSignupRepository extends JpaRepository<ShiftSignup, UUID> {

    /**
     * Find a user's ACTIVE signup for a shift. Status is part of the query so
     * this aligns with the partial unique index ux_signup_active (which only
     * covers CONFIRMED rows) — a cancelled signup does not block re-signup.
     */
    Optional<ShiftSignup> findByShiftIdAndUserIdAndStatus(UUID shiftId, UUID userId, SignupStatus status);

    boolean existsByShiftIdAndUserIdAndStatus(UUID shiftId, UUID userId, SignupStatus status);

    /** A volunteer's own signup history, newest first via Pageable sort. */
    Page<ShiftSignup> findByUserId(UUID userId, Pageable pageable);

    /** Roster for a shift — used by coordinators to see who's coming. */
    List<ShiftSignup> findByShiftId(UUID shiftId);
}
