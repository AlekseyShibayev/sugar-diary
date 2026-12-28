package ru.sugardiary.app;

import android.content.Context;
import android.database.Cursor;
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
 * Opens the local Sugar Diary database and applies the SQL schema from assets.
 */
public class DiaryDatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "sugar_diary.db";
    private static final int DATABASE_VERSION = 2;
    private static final String SCHEMA_V2_ASSET = "db/schema_v2.sql";

    private final Context context;

    public DiaryDatabaseHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
        this.context = context.getApplicationContext();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        applySchema(db, SCHEMA_V2_ASSET);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            migrateV1ToV2(db);
        }
    }

    private void applySchema(SQLiteDatabase db, String assetName) {
        for (String statement : loadSchemaStatements(assetName)) {
            db.execSQL(statement);
        }
    }

    private void migrateV1ToV2(SQLiteDatabase db) {
        Long oldSequence = null;
        try (Cursor cursor = db.rawQuery(
                "SELECT seq FROM sqlite_sequence WHERE name = ?",
                new String[]{"entries"})) {
            if (cursor.moveToFirst()) {
                oldSequence = cursor.getLong(0);
            }
        }

        db.execSQL("ALTER TABLE entries RENAME TO entries_old");
        db.execSQL("DROP INDEX IF EXISTS idx_entries_timestamp_id");
        applySchema(db, SCHEMA_V2_ASSET);
        db.execSQL("INSERT INTO entries (id, timestamp, sugar_tenths, food_carbs_g, "
                + "insulin_short, insulin_long) "
                + "SELECT id, timestamp, sugar_tenths, food_carbs_g, insulin_short, insulin_long "
                + "FROM entries_old");
        db.execSQL("DROP TABLE entries_old");

        if (oldSequence != null) {
            db.execSQL("DELETE FROM sqlite_sequence WHERE name = ?",
                    new Object[]{"entries"});
            db.execSQL("INSERT INTO sqlite_sequence (name, seq) VALUES (?, ?)",
                    new Object[]{"entries", oldSequence});
        }
    }

    private List<String> loadSchemaStatements(String assetName) {
        StringBuilder sql = new StringBuilder();
        try (InputStream in = context.getAssets().open(assetName);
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
            throw new IllegalStateException("Cannot read database schema " + assetName, e);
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
