-- Sugar Diary: database schema v1, app_settings table.

CREATE TABLE IF NOT EXISTS app_settings (
    key TEXT PRIMARY KEY NOT NULL,
    value TEXT NOT NULL
);

INSERT OR IGNORE INTO app_settings (key, value)
VALUES ('time_zone_id', 'Europe/Moscow');
