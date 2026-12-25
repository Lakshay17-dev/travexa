CREATE TABLE trips (
    id          UUID PRIMARY KEY,
    name        VARCHAR(150) NOT NULL,
    destination VARCHAR(150) NOT NULL,
    start_date  DATE NOT NULL,
    end_date    DATE NOT NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'PLANNED',
    owner_id    UUID NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    version     BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_trip_dates CHECK (end_date >= start_date)
);

CREATE TABLE trip_members (
    id        UUID PRIMARY KEY,
    trip_id   UUID NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    user_id   UUID NOT NULL,
    email     VARCHAR(255) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    role      VARCHAR(10) NOT NULL,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_member UNIQUE (trip_id, user_id)
);

CREATE INDEX idx_members_user ON trip_members (user_id);

CREATE TABLE invitations (
    id         UUID PRIMARY KEY,
    trip_id    UUID NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    email      VARCHAR(255) NOT NULL,
    role       VARCHAR(10) NOT NULL,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    status     VARCHAR(10) NOT NULL,
    invited_by UUID NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- At most one pending invitation per trip and email.
CREATE UNIQUE INDEX uq_pending_invitation
    ON invitations (trip_id, lower(email))
    WHERE status = 'PENDING';

CREATE TABLE activities (
    id            UUID PRIMARY KEY,
    trip_id       UUID NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    title         VARCHAR(150) NOT NULL,
    description   TEXT,
    location      VARCHAR(200),
    activity_date DATE NOT NULL,
    start_time    TIME,
    end_time      TIME,
    created_by    UUID NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_activity_times
        CHECK (
            start_time IS NULL
            OR end_time IS NULL
            OR end_time > start_time
        )
);

CREATE INDEX idx_activities_trip_date
    ON activities (trip_id, activity_date, start_time);

CREATE TABLE trip_documents (
    id            UUID PRIMARY KEY,
    trip_id       UUID NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    original_name VARCHAR(255) NOT NULL,
    stored_name   VARCHAR(100) NOT NULL UNIQUE,
    content_type  VARCHAR(100) NOT NULL,
    size_bytes    BIGINT NOT NULL,
    uploaded_by   UUID NOT NULL,
    uploaded_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_documents_trip ON trip_documents (trip_id);