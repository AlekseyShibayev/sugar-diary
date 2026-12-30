-- Sugar Diary: database schema v2 (SQLite)
-- Index for keyset pagination ordered by timestamp DESC, id ASC.

DROP INDEX IF EXISTS idx_entries_timestamp_id;

CREATE INDEX IF NOT EXISTS idx_entries_timestamp_desc_id ON entries(timestamp DESC, id ASC);
