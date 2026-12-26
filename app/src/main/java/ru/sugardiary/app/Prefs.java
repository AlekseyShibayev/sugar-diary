package ru.sugardiary.app;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private static final String PREFS_NAME = "sugar_diary_settings";
    private static final String KEY_XE_GRAMS = "xe_grams";
    private static final float DEFAULT_XE_GRAMS = 12f;

    private Prefs() {
    }

    public static float getXeGrams(Context context) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getFloat(KEY_XE_GRAMS, DEFAULT_XE_GRAMS);
    }

    public static void setXeGrams(Context context, float value) {
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putFloat(KEY_XE_GRAMS, value).apply();
    }
}
