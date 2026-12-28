package ru.sugardiary.app;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Opens the local Sugar Diary database and applies the SQL schema
 * from assets/db/schema_v1.sql, migrating existing version 1 databases.
 */
public class DiaryDatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "sugar_diary.db";
    private static final int DATABASE_VERSION = 2;
    private static final String SCHEMA_ASSET = "db/schema_v1.sql";

    private final Context context;

    public DiaryDatabaseHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
        this.context = context.getApplicationContext();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        applySchema(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            migrateToV2(db);
        }
    }

    private void applySchema(SQLiteDatabase db) {
        for (String statement : loadSchemaStatements()) {
            db.execSQL(statement);
        }
    }

    private void migrateToV2(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE entries RENAME TO entries_old");
        db.execSQL("DROP INDEX IF EXISTS idx_entries_timestamp_id");
        applySchema(db);
        db.execSQL("INSERT INTO entries (id, timestamp, sugar_tenths, food_carbs_g, "
                + "insulin_short, insulin_long) "
                + "SELECT id, timestamp, sugar_tenths, food_carbs_g, insulin_short, insulin_long "
                + "FROM entries_old");
        db.execSQL("DROP TABLE entries_old");
    }

    private List<String> loadSchemaStatements() {
        StringBuilder sql = new StringBuilder();
        try (InputStream in = context.getAssets().open(SCHEMA_ASSET);
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.startsWith("--") || trimmed.isEmpty()) {
                    continue;
                }
                sql.append(line).append('\n');
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read database schema " + SCHEMA_ASSET, e);
        }

        List<String> statements = new ArrayList<>();
        for (String part : sql.toString().split(";")) {
            String statement = part.trim();
            if (!statement.isEmpty()) {
                statements.add(statement);
            }
        }
        return statements;
    }
}
