-- =============================================================================
-- V1__core_schema.sql
-- Core schema: organizations, users, multi-tenant membership, refresh tokens,
-- shifts, and shift signups.
--
-- Conventions used throughout this project:
--   * UUID primary keys (gen_random_uuid(), built into PostgreSQL 13+)
--   * TIMESTAMPTZ everywhere; all instants stored in UTC
--   * Constraints live in the database, not just in Java. The app validates
--     first, but the database is the last line of defense.
-- =============================================================================

CREATE TABLE organizations (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(120) NOT NULL,
    slug        VARCHAR(60)  NOT NULL UNIQUE,
    timezone    VARCHAR(64)  NOT NULL DEFAULT 'UTC',  -- IANA zone id, e.g. 'Europe/London'
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE users (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,   -- BCrypt output is 60 chars; headroom for algorithm upgrades
    first_name    VARCHAR(80)  NOT NULL,
    last_name     VARCHAR(80)  NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Case-insensitive uniqueness: Alice@x.com and alice@x.com are the same account.
CREATE UNIQUE INDEX ux_users_email ON users (LOWER(email));

-- The multi-tenancy pivot. A user's role exists only WITHIN an organization.
CREATE TABLE organization_members (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID        NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    user_id         UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role            VARCHAR(20) NOT NULL
                    CHECK (role IN ('ADMIN', 'COORDINATOR', 'VOLUNTEER')),
    joined_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_org_member UNIQUE (organization_id, user_id)
);

CREATE INDEX ix_members_user ON organization_members (user_id);

-- Server-side refresh token store. We keep only a SHA-256 hash of the token —
-- a DB leak must not hand out valid credentials. replaced_by chains rotations
-- together so that reuse of an already-rotated token can be detected and the
-- whole token family revoked.
CREATE TABLE refresh_tokens (
    id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash   VARCHAR(64)    NOT NULL UNIQUE,        -- SHA-256 hex digest
    expires_at   TIMESTAMPTZ NOT NULL,
    revoked_at   TIMESTAMPTZ,
    replaced_by  UUID        REFERENCES refresh_tokens(id),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_refresh_user ON refresh_tokens (user_id);

CREATE TABLE shifts (
    id                    UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id       UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    title                 VARCHAR(140) NOT NULL,
    description           TEXT,
    location              VARCHAR(255),
    starts_at             TIMESTAMPTZ  NOT NULL,
    ends_at               TIMESTAMPTZ  NOT NULL,
    capacity              INT          NOT NULL,
    spots_taken           INT          NOT NULL DEFAULT 0,
    cancellation_deadline TIMESTAMPTZ,               -- volunteers may cancel until this instant
    status                VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                          CHECK (status IN ('DRAFT', 'PUBLISHED', 'CANCELLED', 'COMPLETED')),
    version               BIGINT       NOT NULL DEFAULT 0,  -- JPA @Version, optimistic locking
    created_by            UUID         REFERENCES users(id) ON DELETE SET NULL,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ck_shift_times    CHECK (ends_at > starts_at),
    CONSTRAINT ck_shift_capacity CHECK (capacity > 0),
    -- The overbooking backstop. Even if application-level locking has a bug,
    -- the database will reject any write that pushes spots_taken past capacity.
    CONSTRAINT ck_shift_spots    CHECK (spots_taken >= 0 AND spots_taken <= capacity)
);

-- The dominant query: "upcoming shifts for my organization".
CREATE INDEX ix_shifts_org_start ON shifts (organization_id, starts_at);

CREATE TABLE shift_signups (
    id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    shift_id     UUID        NOT NULL REFERENCES shifts(id) ON DELETE CASCADE,
    user_id      UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status       VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED'
                 CHECK (status IN ('CONFIRMED', 'CANCELLED', 'ATTENDED', 'NO_SHOW')),
    signed_up_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    cancelled_at TIMESTAMPTZ
);

-- Partial unique index: a user may hold at most ONE active (confirmed) signup
-- per shift, but cancelled rows are kept for history and do not block a
-- re-signup later. A plain UNIQUE(shift_id, user_id) would forbid rejoining.
CREATE UNIQUE INDEX ux_signup_active
    ON shift_signups (shift_id, user_id)
    WHERE status = 'CONFIRMED';

CREATE INDEX ix_signups_user ON shift_signups (user_id);
