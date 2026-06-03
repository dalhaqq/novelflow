-- V3__create_projector_offsets.sql
-- Projector offset tracking and snapshot storage (future use)

CREATE TABLE IF NOT EXISTS projector_offsets (
    projector_name VARCHAR(100) PRIMARY KEY,
    last_event_id  UUID,
    updated_at     TIMESTAMPTZ
);

-- snapshots table is created for future use; NO code uses it in current scope
CREATE TABLE IF NOT EXISTS snapshots (
    id             UUID PRIMARY KEY,
    aggregate_id   UUID,
    aggregate_type VARCHAR(50),
    state_data     JSONB,
    version        BIGINT,
    created_at     TIMESTAMPTZ,

    UNIQUE (aggregate_id, version)
);
