package ru.sugardiary.app;

import android.text.InputType;
import android.text.method.NumberKeyListener;

/**
 * Accepts digits and both decimal separators regardless of system locale,
 * so values like 6,8 and 6.8 can be entered on any keyboard layout.
 */
public final class DecimalKeyListener extends NumberKeyListener {

    private static final char[] ACCEPTED = {
            '0', '1', '2', '3', '4', '5', '6', '7', '8', '9', ',', '.'
    };

    @Override
    protected char[] getAcceptedChars() {
        return ACCEPTED;
    }

    @Override
    public int getInputType() {
        return InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
    }
}
