package com.taf.volunteerhub.user;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, UUID> {

    /**
     * Case-insensitive lookup, matching the functional unique index
     * ux_users_email (LOWER(email)) from V1. Login and registration both
     * route through this so "Alice@x.com" and "alice@x.com" are one account.
     */
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);
}
