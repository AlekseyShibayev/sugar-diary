-- Sugar Diary: database schema v1 (SQLite)
-- timestamp is Unix epoch time in milliseconds (UTC).

CREATE TABLE IF NOT EXISTS entries (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    timestamp INTEGER NOT NULL CHECK (typeof(timestamp) = 'integer'),

    sugar_tenths INTEGER,
    food_carbs_g INTEGER,
    insulin_short INTEGER,
    insulin_long INTEGER,

    CHECK (sugar_tenths IS NULL OR (typeof(sugar_tenths) = 'integer' AND sugar_tenths BETWEEN 5 AND 350)),
    CHECK (food_carbs_g IS NULL OR (typeof(food_carbs_g) = 'integer' AND food_carbs_g > 0)),
    CHECK (insulin_short IS NULL OR (typeof(insulin_short) = 'integer' AND insulin_short BETWEEN 1 AND 100)),
    CHECK (insulin_long IS NULL OR (typeof(insulin_long) = 'integer' AND insulin_long BETWEEN 1 AND 100)),
    CHECK (
        sugar_tenths IS NOT NULL OR
        food_carbs_g IS NOT NULL OR
        insulin_short IS NOT NULL OR
        insulin_long IS NOT NULL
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
