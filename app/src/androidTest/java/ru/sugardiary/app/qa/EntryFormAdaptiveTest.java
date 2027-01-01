package ru.sugardiary.app.qa;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Rect;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.action.ViewActions;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.textfield.TextInputLayout;

import org.junit.Test;
import org.junit.runner.RunWith;

import ru.sugardiary.app.EntryActivity;
import ru.sugardiary.app.R;

@RunWith(AndroidJUnit4.class)
public class EntryFormAdaptiveTest extends QaTestBase {

    @Test
    public void removeButtonsHaveFull48dpTouchAndAccessibilityBounds() {
        long id = insertEntry(System.currentTimeMillis(), 5.0, 40.0, 12.0, 4.0,
                "note");
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("ru", id)) {
            int[] ids = {
                    R.id.sugarRemoveButton,
                    R.id.foodRemoveButton,
                    R.id.insulinShortRemoveButton,
                    R.id.insulinLongRemoveButton,
                    R.id.commentRemoveButton
            };
            for (int viewId : ids) {
                Espresso.onView(ViewMatchers.withId(viewId))
                        .perform(ViewActions.scrollTo());
                instrumentation().waitForIdleSync();
                edit.onActivity(activity -> {
                    int touch = activity.getResources()
                            .getDimensionPixelSize(R.dimen.touch_target);
                    View button = activity.findViewById(viewId);
                    assertNotNull("remove button", button);
                    assertEquals(View.VISIBLE, button.getVisibility());
                    assertTrue("touch width", button.getWidth() >= touch);
                    assertTrue("touch height", button.getHeight() >= touch);
                    AccessibilityNodeInfo info = button.createAccessibilityNodeInfo();
                    assertNotNull("accessibility node", info);
                    Rect bounds = new Rect();
                    info.getBoundsInScreen(bounds);
                    assertTrue("accessibility width", bounds.width() >= touch);
                    assertTrue("accessibility height", bounds.height() >= touch);
                });
            }
        }
    }

    @Test
    public void removeButtonBottomOverlapEdgeStillRemovesIndicator() {
        long id = insertEntry(System.currentTimeMillis(), 5.0, 40.0, 12.0, 4.0,
                "note");
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("ru", id)) {
            Espresso.onView(ViewMatchers.withId(R.id.foodRemoveButton))
                    .perform(ViewActions.scrollTo());
            instrumentation().waitForIdleSync();
            float[] coords = new float[2];
            edit.onActivity(activity -> {
                View button = activity.findViewById(R.id.foodRemoveButton);
                int[] location = new int[2];
                button.getLocationOnScreen(location);
                coords[0] = location[0] + button.getWidth() / 2f;
                coords[1] = location[1] + button.getHeight() - 1f;
            });
            device().click(Math.round(coords[0]), Math.round(coords[1]));
            waitForView(org.hamcrest.Matchers.allOf(
                    ViewMatchers.withId(R.id.foodRemovedRow),
                    ViewMatchers.isDisplayed()));
        }
    }

    @Test
    public void insulinSuffixStaysInlineAtDefaultFont() {
        long id = insertEntry(System.currentTimeMillis(), null, null, 12.0, 4.0,
                null);
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("ru", id)) {
            edit.onActivity(activity -> {
                TextInputLayout shortLayout =
                        activity.findViewById(R.id.insulinShortLayout);
                View shortFallback =
                        activity.findViewById(R.id.insulinShortSuffixFallback);
                assertEquals(View.GONE, shortFallback.getVisibility());
                assertNotNull(shortLayout.getSuffixText());
                assertEquals(activity.getString(R.string.field_insulin_short_suffix),
                        shortLayout.getSuffixText().toString());
            });
        }
    }

    @Test
    public void insulinSuffixFallbackAvoidsOverlapAtLargeFont() {
        long id = insertEntry(System.currentTimeMillis(), null, null, 12.0, 4.0,
                null);
        shell("settings put system font_scale 2.0");
        try {
            waitUntil("font scale 2.0", 5000L, () ->
                    Math.abs(appContext().getResources().getConfiguration().fontScale
                            - 2.0f) < 0.05f);
            try (ActivityScenario<EntryActivity> edit = launchEditEntry("ru", id)) {
                edit.onActivity(activity -> {
                    TextInputLayout shortLayout =
                            activity.findViewById(R.id.insulinShortLayout);
                    TextView shortFallback =
                            activity.findViewById(R.id.insulinShortSuffixFallback);
                    EditText shortInput =
                            activity.findViewById(R.id.insulinShortInput);
                    assertNull("built-in suffix is replaced", shortLayout.getSuffixText());
                    assertEquals(View.VISIBLE, shortFallback.getVisibility());
                    assertEquals(activity.getString(R.string.field_insulin_short_suffix),
                            shortFallback.getText().toString());
                    Rect inputBounds = new Rect();
                    int[] inputLocation = new int[2];
                    shortInput.getLocationOnScreen(inputLocation);
                    inputBounds.set(inputLocation[0], inputLocation[1],
                            inputLocation[0] + shortInput.getWidth(),
                            inputLocation[1] + shortInput.getHeight());
                    Rect fallbackBounds = new Rect();
                    int[] fallbackLocation = new int[2];
                    shortFallback.getLocationOnScreen(fallbackLocation);
                    fallbackBounds.set(fallbackLocation[0], fallbackLocation[1],
                            fallbackLocation[0] + shortFallback.getWidth(),
                            fallbackLocation[1] + shortFallback.getHeight());
                    assertTrue("suffix is below the input",
                            fallbackBounds.top >= inputBounds.bottom);

                    TextInputLayout longLayout =
                            activity.findViewById(R.id.insulinLongLayout);
                    TextView longFallback =
                            activity.findViewById(R.id.insulinLongSuffixFallback);
                    EditText longInput =
                            activity.findViewById(R.id.insulinLongInput);
                    assertNull(longLayout.getSuffixText());
                    assertEquals(View.VISIBLE, longFallback.getVisibility());
                    int[] longInputLocation = new int[2];
                    longInput.getLocationOnScreen(longInputLocation);
                    int[] longFallbackLocation = new int[2];
                    longFallback.getLocationOnScreen(longFallbackLocation);
                    assertTrue("long suffix is below the input",
                            longFallbackLocation[1]
                                    >= longInputLocation[1] + longInput.getHeight());
                });
            }
        } finally {
            shell("settings put system font_scale 1.0");
        }
    }
}
