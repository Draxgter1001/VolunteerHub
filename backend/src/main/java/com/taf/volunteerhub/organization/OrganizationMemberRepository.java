package com.taf.volunteerhub.organization;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationMemberRepository extends JpaRepository<OrganizationMember, UUID> {

    Optional<OrganizationMember> findByOrganizationIdAndUserId(UUID organizationId, UUID userId);

    boolean existsByOrganizationIdAndUserId(UUID organizationId, UUID userId);

    List<OrganizationMember> findByUserId(UUID userId);

    /**
     * Returns just the role, not the whole membership graph. This is what the
     * @PreAuthorize tenant evaluator calls on every guarded request, so it
     * stays deliberately cheap: one column, no associations loaded.
     * An empty Optional means "this user is not a member of this org" —
     * which the authorization layer treats as a hard denial.
     */
    @Query("""
            SELECT m.role
              FROM OrganizationMember m
             WHERE m.organization.id = :organizationId
               AND m.user.id = :userId
            """)
    Optional<MemberRole> findRole(@Param("organizationId") UUID organizationId,
                                  @Param("userId") UUID userId);
}
