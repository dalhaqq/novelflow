-- V1__create_event_store.sql
-- Event Store: core write-side table for event sourcing

CREATE TABLE IF NOT EXISTS events (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_id   UUID NOT NULL,
    aggregate_type VARCHAR(50),
    event_type     VARCHAR(100),
    event_data     JSONB NOT NULL,
    version        BIGINT NOT NULL,
    created_at     TIMESTAMPTZ DEFAULT now(),

    UNIQUE (aggregate_id, version)
);

CREATE INDEX idx_events_aggregate_id ON events (aggregate_id);
