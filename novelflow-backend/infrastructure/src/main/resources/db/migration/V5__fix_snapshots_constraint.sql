-- V5__fix_snapshots_constraint.sql
-- Drop composite unique (aggregate_id, version), add single-column unique on aggregate_id

ALTER TABLE snapshots DROP CONSTRAINT IF EXISTS snapshots_aggregate_id_version_key;
ALTER TABLE snapshots ADD CONSTRAINT snapshots_aggregate_id_key UNIQUE (aggregate_id);
