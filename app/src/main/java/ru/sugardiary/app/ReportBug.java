package ru.sugardiary.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;

public final class ReportBug {

    public static final String RECIPIENT = "support.sugar.diary@gmail.com";

    private ReportBug() {
    }

    public static boolean isSendable(CharSequence text) {
        return text != null && text.toString().trim().length() > 0;
    }

    public static Intent buildSendIntent(Context context, String text) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_EMAIL, new String[]{RECIPIENT});
        intent.putExtra(Intent.EXTRA_SUBJECT,
                context.getString(R.string.report_bug_subject));
        intent.putExtra(Intent.EXTRA_TEXT, text == null ? "" : text);
        return intent;
    }

    public static Intent buildChooserIntent(Context context, String text) {
        return Intent.createChooser(buildSendIntent(context, text),
                context.getString(R.string.report_bug_chooser_title));
    }

    public static boolean launchChooser(Activity activity, String text) {
        if (activity == null) {
            return false;
        }
        Intent send = buildSendIntent(activity, text);
        if (send.resolveActivity(activity.getPackageManager()) == null) {
            return false;
        }
        try {
            activity.startActivity(Intent.createChooser(send,
                    activity.getString(R.string.report_bug_chooser_title)));
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        }
    }
}
