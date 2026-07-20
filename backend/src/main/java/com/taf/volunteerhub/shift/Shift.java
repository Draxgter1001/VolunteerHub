package com.taf.volunteerhub.shift;

import java.time.Instant;
import java.util.UUID;

import com.taf.volunteerhub.common.model.AuditableEntity;
import com.taf.volunteerhub.organization.Organization;
import com.taf.volunteerhub.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "shifts")
public class Shift extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "text")
    private String description;

    private String location;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "spots_taken", nullable = false)
    private int spotsTaken = 0;

    @Column(name = "cancellation_deadline")
    private Instant cancellationDeadline;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ShiftStatus status = ShiftStatus.DRAFT;

    /**
     * Optimistic locking. Hibernate appends "WHERE version = ?" to every
     * UPDATE of this row and bumps the value; if another transaction got
     * there first, ours affects 0 rows and an
     * OptimisticLockingFailureException is thrown instead of silently
     * overwriting their change.
     */
    @Version
    @Column(nullable = false)
    private long version;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    protected Shift() {
        // JPA only
    }

    public Shift(Organization organization, String title, Instant startsAt,
                 Instant endsAt, int capacity, User createdBy) {
        this.organization = organization;
        this.title = title;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.capacity = capacity;
        this.createdBy = createdBy;
    }

    public boolean isFull() {
        return spotsTaken >= capacity;
    }

    public boolean isClaimable() {
        return status == ShiftStatus.PUBLISHED && !isFull() && Instant.now().isBefore(startsAt);
    }

    public void publish() {
        if (status != ShiftStatus.DRAFT) {
            throw new IllegalStateException("Only draft shifts can be published");
        }
        status = ShiftStatus.PUBLISHED;
    }

    public void cancel() {
        if (status == ShiftStatus.COMPLETED) {
            throw new IllegalStateException("Completed shifts cannot be cancelled");
        }
        status = ShiftStatus.CANCELLED;
    }

    public UUID getId() {
        return id;
    }

    public Organization getOrganization() {
        return organization;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public void reschedule(Instant startsAt, Instant endsAt) {
        if (!endsAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("Shift must end after it starts");
        }
        this.startsAt = startsAt;
        this.endsAt = endsAt;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        if (capacity < spotsTaken) {
            throw new IllegalArgumentException(
                    "Capacity cannot drop below current signups (" + spotsTaken + ")");
        }
        this.capacity = capacity;
    }

    public int getSpotsTaken() {
        return spotsTaken;
    }

    public Instant getCancellationDeadline() {
        return cancellationDeadline;
    }

    public void setCancellationDeadline(Instant cancellationDeadline) {
        this.cancellationDeadline = cancellationDeadline;
    }

    public ShiftStatus getStatus() {
        return status;
    }

    public long getVersion() {
        return version;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Shift other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
