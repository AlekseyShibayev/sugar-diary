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
 * Opens the local Sugar Diary database and applies the initial SQL schema
 * from assets/db/schema_v1.sql.
 */
public class DiaryDatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "sugar_diary.db";
    private static final int DATABASE_VERSION = 1;
    private static final String SCHEMA_ASSET = "db/schema_v1.sql";

    private final Context context;

    public DiaryDatabaseHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
        this.context = context.getApplicationContext();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        for (String statement : loadSchemaStatements()) {
            db.execSQL(statement);
        }
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 is the initial schema; future versions will add migrations here.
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
