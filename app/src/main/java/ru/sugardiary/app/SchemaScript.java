package ru.sugardiary.app;

import android.content.Context;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Reads SQL schema scripts from assets and splits them into statements.
 */
final class SchemaScript {

    private SchemaScript() {
    }

    /**
     * Loads every {@code .sql} file from an asset directory in file-name order.
     */
    static List<String> loadDirectory(Context context, String assetDir) {
        String[] names;
        try {
            names = context.getAssets().list(assetDir);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Cannot read database schema directory " + assetDir, e);
        }
        if (names == null || names.length == 0) {
            throw new IllegalStateException(
                    "Database schema directory is empty: " + assetDir);
        }
        Arrays.sort(names);
        List<String> statements = new ArrayList<>();
        for (String name : names) {
            if (!name.endsWith(".sql")) {
                continue;
            }
            statements.addAll(load(context, assetDir + "/" + name));
        }
        if (statements.isEmpty()) {
            throw new IllegalStateException(
                    "Database schema directory has no SQL scripts: " + assetDir);
        }
        return statements;
    }

    static List<String> load(Context context, String assetName) {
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
        return split(sql.toString());
    }

    static List<String> split(String sql) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        char quote = 0;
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
