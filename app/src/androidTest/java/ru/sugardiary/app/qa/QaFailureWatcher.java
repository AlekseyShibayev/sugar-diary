package ru.sugardiary.app.qa;

import android.os.SystemClock;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.junit.rules.TestWatcher;
import org.junit.runner.Description;

import java.io.File;
import java.util.Locale;

/**
 * Saves a screenshot under /tmp/opencode/qa-screenshots on failure and adds the QA id
 * and screenshot path to the failure message. Screenshots never go into the repository.
 */
public class QaFailureWatcher extends TestWatcher {

    private File screenshotDir() {
        File dir = new File("/tmp/opencode/qa-screenshots");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    private String qaId(Description description) {
        QaCase annotation = description.getAnnotation(QaCase.class);
        if (annotation != null) {
            return annotation.value();
        }
        return description.getMethodName();
    }

    @Override
    protected void failed(Throwable e, Description description) {
        String id = qaId(description);
        File output = new File(screenshotDir(), id + "_" + SystemClock.uptimeMillis()
                + ".png");
        try {
            UiDevice device = UiDevice.getInstance(
                    InstrumentationRegistry.getInstrumentation());
            device.takeScreenshot(output);
            e.addSuppressed(new AssertionError(String.format(Locale.US,
                    "%s failed; screenshot: %s", id, output.getAbsolutePath())));
        } catch (Exception screenshotError) {
            e.addSuppressed(new AssertionError(String.format(Locale.US,
                    "%s failed; screenshot unavailable: %s", id, screenshotError)));
        }
    }
}
