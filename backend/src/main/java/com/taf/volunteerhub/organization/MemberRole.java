package com.taf.volunteerhub.organization;

/**
 * A user's role WITHIN one organization. Order matters: ordinal position is
 * never persisted (we store the name), but the ordering here lets us write
 * role.compareTo(other) style checks like "at least COORDINATOR".
 */
public enum MemberRole {
    VOLUNTEER,
    COORDINATOR,
    ADMIN;

    public boolean isAtLeast(MemberRole required) {
        return this.ordinal() >= required.ordinal();
    }
}
