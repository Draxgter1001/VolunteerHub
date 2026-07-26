package com.taf.volunteerhub.shift;

import java.time.Instant;
import java.util.UUID;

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

@Entity
@Table(name = "shift_signups")
public class ShiftSignup {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shift_id")
    private Shift shift;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SignupStatus status = SignupStatus.CONFIRMED;

    @Column(name = "signed_up_at", nullable = false, updatable = false)
    private Instant signedUpAt = Instant.now();

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    protected ShiftSignup() {
        // JPA only
    }

    public ShiftSignup(Shift shift, User user) {
        this.shift = shift;
        this.user = user;
    }

    public void cancel() {
        if (status != SignupStatus.CONFIRMED) {
            throw new IllegalStateException("Only confirmed signups can be cancelled");
        }
        status = SignupStatus.CANCELLED;
        cancelledAt = Instant.now();
    }

    public void markAttended() {
        status = SignupStatus.ATTENDED;
    }

    public void markNoShow() {
        status = SignupStatus.NO_SHOW;
    }

    public UUID getId() {
        return id;
    }

    public Shift getShift() {
        return shift;
    }

    public User getUser() {
        return user;
    }

    public SignupStatus getStatus() {
        return status;
    }

    public Instant getSignedUpAt() {
        return signedUpAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ShiftSignup other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
