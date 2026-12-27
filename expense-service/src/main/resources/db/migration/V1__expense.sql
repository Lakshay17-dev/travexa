CREATE TABLE trip_ledgers (
    trip_id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE expenses (
    id UUID PRIMARY KEY,
    trip_id UUID NOT NULL,
    paid_by UUID NOT NULL,
    description VARCHAR(200) NOT NULL,
    amount_minor BIGINT NOT NULL CHECK (amount_minor > 0),
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_expenses_trip
    ON expenses (trip_id, created_at DESC);

CREATE TABLE expense_splits (
    id UUID PRIMARY KEY,
    expense_id UUID NOT NULL REFERENCES expenses (id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    share_minor BIGINT NOT NULL CHECK (share_minor >= 0),
    CONSTRAINT uq_split UNIQUE (expense_id, user_id) DEFERRABLE INITIALLY DEFERRED
);

CREATE INDEX idx_splits_expense
    ON expense_splits (expense_id);

CREATE TABLE settlements (
    id UUID PRIMARY KEY,
    trip_id UUID NOT NULL,
    from_user UUID NOT NULL,
    to_user UUID NOT NULL,
    amount_minor BIGINT NOT NULL CHECK (amount_minor > 0),
    idempotency_key VARCHAR(100) NOT NULL,
    created_by UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_settlement_parties CHECK (from_user <> to_user),
    CONSTRAINT uq_settlement_key UNIQUE (trip_id, idempotency_key)
);

CREATE INDEX idx_settlements_trip
    ON settlements (trip_id, created_at DESC);
