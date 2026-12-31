/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  android.app.Instrumentation
 *  android.os.SystemClock
 *  androidx.test.platform.app.InstrumentationRegistry
 *  androidx.test.uiautomator.UiDevice
 *  org.junit.rules.TestWatcher
 *  org.junit.runner.Description
 */
package ru.sugardiary.app.qa;

import android.app.Instrumentation;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;
import java.io.File;
import java.util.Locale;
import org.junit.rules.TestWatcher;
import org.junit.runner.Description;
import ru.sugardiary.app.qa.QaCase;

public class QaFailureWatcher
extends TestWatcher {
    private File screenshotDir() {
        File dir = new File("/tmp/opencode/qa-screenshots");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    private String qaId(Description description) {
        QaCase annotation = (QaCase)description.getAnnotation(QaCase.class);
        if (annotation != null) {
            return annotation.value();
        }
        return description.getMethodName();
    }

    protected void failed(Throwable e, Description description) {
        String id2 = this.qaId(description);
        File output = new File(this.screenshotDir(), id2 + "_" + SystemClock.uptimeMillis() + ".png");
        try {
            UiDevice device = UiDevice.getInstance((Instrumentation)InstrumentationRegistry.getInstrumentation());
            device.takeScreenshot(output);
            e.addSuppressed((Throwable)((Object)new AssertionError((Object)String.format(Locale.US, "%s failed; screenshot: %s", id2, output.getAbsolutePath()))));
        }
        catch (Exception screenshotError) {
            e.addSuppressed((Throwable)((Object)new AssertionError((Object)String.format(Locale.US, "%s failed; screenshot unavailable: %s", id2, screenshotError))));
        }
    }
}

