-- AI-authored local General v1. Apply once through the normal schema migration process.
-- NOT EXECUTED by this task. Nullable preserves legacy accounts; no account data writes.
ALTER TABLE plant_soldier_school ADD COLUMN generalSerialized TEXT NULL;
