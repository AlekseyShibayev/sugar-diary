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
 * Opens the local Sugar Diary database and applies SQL schemas and migrations
 * from assets/db/schema_v1.sql and assets/db/schema_v2.sql.
 */
public class DiaryDatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "sugar_diary.db";
    private static final int DATABASE_VERSION = 2;
    private static final String SCHEMA_V1_ASSET = "db/schema_v1.sql";
    private static final String SCHEMA_V2_ASSET = "db/schema_v2.sql";

    private final Context context;

    public DiaryDatabaseHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
        this.context = context.getApplicationContext();
    }

    // SQLiteOpenHelper wraps onCreate/onUpgrade in a transaction, so DROP/CREATE are atomic.
    @Override
    public void onCreate(SQLiteDatabase db) {
        execSchema(db, SCHEMA_V1_ASSET);
        execSchema(db, SCHEMA_V2_ASSET);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            execSchema(db, SCHEMA_V2_ASSET);
        }
    }

    private void execSchema(SQLiteDatabase db, String assetName) {
        for (String statement : loadSchemaStatements(assetName)) {
            db.execSQL(statement);
        }
    }

    private List<String> loadSchemaStatements(String assetName) {
        StringBuilder sql = new StringBuilder();
        try (InputStream in = context.getAssets().open(assetName);
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sql.append(line).append('\n');
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read database schema " + assetName, e);
        }

        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        char quote = 0; // '\'', '"', '`' or '[' while inside a quoted token
        boolean inLineComment = false;
        boolean inBlockComment = false;
        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (inLineComment) {
                if (c == '\n') {
                    inLineComment = false;
                    current.append('\n');
                }
                continue;
            }
            if (inBlockComment) {
                if (c == '*' && i + 1 < sql.length() && sql.charAt(i + 1) == '/') {
                    inBlockComment = false;
                    i++;
                    current.append(' ');
                } else if (c == '\n') {
                    current.append('\n');
                }
                continue;
            }
            if (quote != 0) {
                current.append(c);
                if (quote == '[') {
                    if (c == ']') {
                        quote = 0;
                    }
                } else if (c == quote) {
                    if (i + 1 < sql.length() && sql.charAt(i + 1) == quote) {
                        current.append(sql.charAt(++i));
                    } else {
                        quote = 0;
                    }
                }
                continue;
            }
            if (c == '\'' || c == '"' || c == '`' || c == '[') {
                quote = c;
                current.append(c);
            } else if (c == '-' && i + 1 < sql.length() && sql.charAt(i + 1) == '-') {
                inLineComment = true;
                i++;
            } else if (c == '/' && i + 1 < sql.length() && sql.charAt(i + 1) == '*') {
                inBlockComment = true;
                i++;
            } else if (c == ';') {
                addStatement(statements, current);
            } else {
                current.append(c);
            }
        }
        addStatement(statements, current);
        return statements;
    }

    private static void addStatement(List<String> statements, StringBuilder current) {
        String statement = current.toString().trim();
        if (!statement.isEmpty()) {
            statements.add(statement);
        }
        current.setLength(0);
    }
}
