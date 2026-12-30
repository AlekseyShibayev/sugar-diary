package ru.sugardiary.app;

import android.text.InputFilter;
import android.text.Spanned;

/**
 * Limits input by Unicode code points so emoji are counted as one character
 * and surrogate pairs are never split.
 */
public class CodePointLengthFilter implements InputFilter {

    private final int maxCodePoints;

    public CodePointLengthFilter(int maxCodePoints) {
        this.maxCodePoints = maxCodePoints;
    }

    @Override
    public CharSequence filter(CharSequence source, int start, int end,
                               Spanned dest, int dstart, int dend) {
        return limit(source, start, end, dest, dstart, dend, maxCodePoints);
    }

    static CharSequence limit(CharSequence source, int start, int end,
                              CharSequence dest, int dstart, int dend,
                              int maxCodePoints) {
        int remaining = maxCodePoints
                - countCodePoints(dest, 0, dstart)
                - countCodePoints(dest, dend, dest.length());
        if (remaining <= 0) {
            return "";
        }
        int codePoints = countCodePoints(source, start, end);
        if (codePoints <= remaining) {
            return null;
        }
        int index = start;
        int count = 0;
        while (index < end && count < remaining) {
            int codePoint = Character.codePointAt(source, index);
            index += Character.charCount(codePoint);
            count++;
        }
        return source.subSequence(start, index);
    }

    private static int countCodePoints(CharSequence text, int start, int end) {
        int count = 0;
        int index = start;
        while (index < end) {
            int codePoint = Character.codePointAt(text, index);
            index += Character.charCount(codePoint);
            count++;
        }
        return count;
    }
}
