-- Sugar Diary: database schema v1 (SQLite)
-- timestamp is Unix epoch time in milliseconds (UTC).

CREATE TABLE IF NOT EXISTS entries (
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
    CHECK (comment IS NULL OR (
        length(trim(comment, char(9, 10, 13, 32, 160, 8203))) > 0
        AND length(comment) <= 500
    )),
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

CREATE TABLE IF NOT EXISTS app_settings (
    key TEXT PRIMARY KEY NOT NULL,
    value TEXT NOT NULL
);

INSERT OR IGNORE INTO app_settings (key, value)
VALUES ('time_zone_id', 'Europe/Moscow');
