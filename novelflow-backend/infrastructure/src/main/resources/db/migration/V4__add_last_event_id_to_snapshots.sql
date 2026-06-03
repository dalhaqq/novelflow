-- V4__add_snapshot_columns.sql
-- Add columns needed by SnapshotsTable.kt (last_event_id, last_event_version, updated_at)

ALTER TABLE snapshots ADD COLUMN IF NOT EXISTS last_event_id UUID;
ALTER TABLE snapshots ADD COLUMN IF NOT EXISTS last_event_version BIGINT;
ALTER TABLE snapshots ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ;

-- Copy existing version data to last_event_version
UPDATE snapshots SET last_event_version = version WHERE last_event_version IS NULL AND version IS NOT NULL;
