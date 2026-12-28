-- Migration v1 -> v2: add comment column and allow comment-only entries.

ALTER TABLE entries RENAME TO entries_old;
DROP INDEX IF EXISTS idx_entries_timestamp_id;

CREATE TABLE entries (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    timestamp INTEGER NOT NULL,

    sugar_tenths INTEGER,
    food_carbs_g INTEGER,
    insulin_short INTEGER,
    insulin_long INTEGER,
    comment TEXT,

    CHECK (sugar_tenths IS NULL OR sugar_tenths BETWEEN 5 AND 350),
    CHECK (food_carbs_g IS NULL OR food_carbs_g > 0),
    CHECK (insulin_short IS NULL OR insulin_short BETWEEN 1 AND 100),
    CHECK (insulin_long IS NULL OR insulin_long BETWEEN 1 AND 100),
    CHECK (comment IS NULL OR (length(comment) > 0 AND length(comment) <= 500)),
    CHECK (
        sugar_tenths IS NOT NULL OR
        food_carbs_g IS NOT NULL OR
        insulin_short IS NOT NULL OR
        insulin_long IS NOT NULL OR
        comment IS NOT NULL
    )
);

CREATE INDEX IF NOT EXISTS idx_entries_timestamp_id
    ON entries(timestamp, id);

INSERT INTO entries (id, timestamp, sugar_tenths, food_carbs_g, insulin_short, insulin_long)
SELECT id, timestamp, sugar_tenths, food_carbs_g, insulin_short, insulin_long
FROM entries_old;

DROP TABLE entries_old;
