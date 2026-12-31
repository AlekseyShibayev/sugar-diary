package ru.sugardiary.app.qa;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.text.Layout;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.contrib.RecyclerViewActions;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.textfield.TextInputLayout;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import ru.sugardiary.app.EntryActivity;
import ru.sugardiary.app.EntryRecord;
import ru.sugardiary.app.LanguageActivity;
import ru.sugardiary.app.MainActivity;
import ru.sugardiary.app.R;
import ru.sugardiary.app.RecordsActivity;
import ru.sugardiary.app.SettingsActivity;

@RunWith(AndroidJUnit4.class)
public class UiAccessibilityTest extends QaTestBase {

    private Context nightContext(boolean night) {
        Configuration config = new Configuration(
                appContext().getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | (night ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        return appContext().createConfigurationContext(config);
    }

    private static int argb(int color) {
        return Color.argb(255, Color.red(color), Color.green(color), Color.blue(color));
    }

    private static boolean isDark(int color) {
        return ColorUtils.calculateLuminance(color) < 0.2;
    }

    private void waitForFontScale(float expected) {
        waitUntil("font scale " + expected, 5000L, () -> Math.abs(
                appContext().getResources().getConfiguration().fontScale - expected) < 0.05f);
    }

    private void assertNoCyrillicInActiveWindow(String... allowed) {
        waitUntil("active window exists", () -> instrumentation().getUiAutomation()
                .getRootInActiveWindow() != null);
        AccessibilityNodeInfo root = instrumentation().getUiAutomation()
                .getRootInActiveWindow();
        List<String> texts = new ArrayList<>();
        collectTexts(root, texts);
        Set<String> allowedSet = new HashSet<>();
        for (String value : allowed) {
            allowedSet.add(value);
        }
        for (String text : texts) {
            if (text.matches(".*[А-Яа-яЁё].*") && !allowedSet.contains(text)) {
                throw new AssertionError("Cyrillic text in English UI: '" + text + "'");
            }
        }
    }

    private void collectTexts(AccessibilityNodeInfo node, List<String> out) {
        if (node == null) {
            return;
        }
        CharSequence text = node.getText();
        if (text != null) {
            out.add(text.toString());
        }
        CharSequence desc = node.getContentDescription();
        if (desc != null) {
            out.add(desc.toString());
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            collectTexts(node.getChild(i), out);
        }
    }

    private void collectVisibleTextViews(View view, List<TextView> out) {
        if (!view.isShown()) {
            return;
        }
        if (view instanceof TextView) {
            out.add((TextView) view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectVisibleTextViews(group.getChildAt(i), out);
            }
        }
    }

    private void collectAllTextViews(View view, List<TextView> out) {
        if (view instanceof TextView) {
            out.add((TextView) view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectAllTextViews(group.getChildAt(i), out);
            }
        }
    }

    private void assertMinTextSize(Activity activity) {
        List<TextView> views = new ArrayList<>();
        collectVisibleTextViews(activity.getWindow().getDecorView(), views);
        float scaledDensity = activity.getResources().getDisplayMetrics().scaledDensity;
        for (TextView view : views) {
            if (view.getText() == null || view.getText().length() == 0) {
                continue;
            }
            float sp = view.getTextSize() / scaledDensity;
            assertTrue("text smaller than 12sp: '" + view.getText() + "' = " + sp,
                    sp >= 11.95f);
        }
    }

    @Test
    @QaCase("QA-UI-01")
    public void qa_ui_01_darkThemeScreensHaveDarkRoles() {
        useNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        Context dark = nightContext(true);
        assertTrue("dark surface role", isDark(dark.getColor(R.color.color_surface)));
        assertTrue("dark surfaceContainer",
                isDark(dark.getColor(R.color.color_surface_container)));
        assertTrue("dark surfaceContainerHigh",
                isDark(dark.getColor(R.color.color_surface_container_high)));
        assertTrue("dark surfaceContainerLowest",
                isDark(dark.getColor(R.color.color_surface_container_lowest)));

        seedCyrillicFreeData();
        try (ActivityScenario<MainActivity> main = launchMainWithRussian()) {
            assertDisplayedId(R.id.quickSugar);
            main.onActivity(activity -> {
                ColorDrawable rootBg = (ColorDrawable) activity.findViewById(R.id.root)
                        .getBackground();
                assertNotNull(rootBg);
                assertTrue("main root dark", isDark(rootBg.getColor()));
                MaterialCardView card = activity.findViewById(R.id.quickSugar);
                assertTrue("main card dark",
                        isDark(card.getCardBackgroundColor().getDefaultColor()));
            });
            clickId(R.id.navRecords);
            waitForView(withId(R.id.recordsList));
            waitForView(withText("6,8"));
            clickId(R.id.fieldsButton);
            waitForView(withId(R.id.switchSugar));
            pressBack();
            waitForViewGone(withId(R.id.fieldsPopoverLayer), TIMEOUT_MS);
            clickId(R.id.backButton);
            waitForView(withId(R.id.quickSugar));
            clickId(R.id.navSettings);
            waitForView(withId(R.id.languageCard));
            clickId(R.id.languageCard);
            waitForView(withId(R.id.rowRussian));
            pressBack();
            waitForViewGone(withId(R.id.rowRussian), TIMEOUT_MS);
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.searchInput));
            clickId(R.id.cancelButton);
            waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
            clickId(R.id.backButton);
            waitForView(withId(R.id.quickSugar));
            clickId(R.id.quickSugar);
            waitForView(withId(R.id.sugarBlock));
            clickId(R.id.addAllButton);
            onView(withId(R.id.commentInput)).perform(scrollTo());
            assertDisplayedId(R.id.commentInput);
            WaitNoop();
        }
    }

    private void WaitNoop() {
        // Keep the screen exercised until the Espresso idling completes.
        instrumentation().waitForIdleSync();
    }

    private void seedCyrillicFreeData() {
        insertEntry(System.currentTimeMillis() - 60_000L, 6.8, 40.0,
                null, null, "note");
    }

    @Test
    @QaCase("QA-UI-02")
    public void qa_ui_02_semanticIndicatorColorsInDarkAndLight() {
        Context dark = nightContext(true);
        assertEquals(0xFF7FD8CC, dark.getColor(R.color.sugar_fg));
        assertEquals(0xFF153F3A, dark.getColor(R.color.sugar_bg));
        assertEquals(0xFFF0C36E, dark.getColor(R.color.food_fg));
        assertEquals(0xFF45330F, dark.getColor(R.color.food_bg));
        assertEquals(0xFF9FCBEA, dark.getColor(R.color.insulin_fg));
        assertEquals(0xFF1B364B, dark.getColor(R.color.insulin_bg));
        assertEquals(0xFF004F49, dark.getColor(R.color.color_secondary_container));

        Context light = nightContext(false);
        assertEquals(0xFFCDEDE9, light.getColor(R.color.color_secondary_container));
        assertEquals(0xFF00695C, light.getColor(R.color.sugar_fg));
        assertEquals(0xFFD9F2EE, light.getColor(R.color.sugar_bg));
        assertEquals(0xFF8A5A00, light.getColor(R.color.food_fg));
        assertEquals(0xFFFBF0D9, light.getColor(R.color.food_bg));
        assertEquals(0xFF245F85, light.getColor(R.color.insulin_fg));
        assertEquals(0xFFE3F0F8, light.getColor(R.color.insulin_bg));

        try (ActivityScenario<MainActivity> main = launchMainWithRussian()) {
            main.onActivity(activity -> {
                MaterialCardView card = activity.findViewById(R.id.quickSugar);
                int cardColor = card.getCardBackgroundColor().getDefaultColor();
                assertFalse("screen/card is not filled with sugar_bg",
                        cardColor == activity.getColor(R.color.sugar_bg));
                ColorDrawable bg = (ColorDrawable) activity.findViewById(R.id.root)
                        .getBackground();
                assertNotNull(bg);
                assertFalse(bg.getColor() == activity.getColor(R.color.sugar_bg));
            });
        }
    }

    @Test
    @QaCase("QA-UI-03")
    public void qa_ui_03_saveButtonColorsContrastAndSinglePrimaryButton() {
        for (boolean night : new boolean[]{false, true}) {
            Context ctx = nightContext(night);
            int primary = ctx.getColor(R.color.color_primary);
            int onPrimary = ctx.getColor(R.color.color_on_primary);
            int surface = ctx.getColor(R.color.color_surface);
            int onSurfaceVariant = ctx.getColor(R.color.color_on_surface_variant);
            int outline = ctx.getColor(R.color.color_outline);
            if (night) {
                assertEquals(0xFF4DB6AC, primary);
                assertEquals(0xFF00332E, onPrimary);
            } else {
                assertEquals(0xFF00695C, primary);
                assertEquals(0xFFFFFFFF, onPrimary);
            }
            assertTrue("primary button contrast >=4.5",
                    ColorUtils.calculateContrast(onPrimary, primary) >= 4.5);
            assertTrue("field stroke/outline contrast >=3",
                    ColorUtils.calculateContrast(outline, surface) >= 3.0);
            assertTrue("focused field primary contrast >=3",
                    ColorUtils.calculateContrast(primary, surface) >= 3.0);
            assertTrue("secondary text contrast >=4.5",
                    ColorUtils.calculateContrast(onSurfaceVariant, surface) >= 4.5);
        }

        for (boolean night : new boolean[]{false, true}) {
            useNightMode(night ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_NO);
            try (ActivityScenario<EntryActivity> scenario =
                         launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
                onView(withId(R.id.sugarInput)).perform(replaceText("6,8"));
                instrumentation().waitForIdleSync();
                scenario.onActivity(activity -> {
                    com.google.android.material.button.MaterialButton save =
                            activity.findViewById(R.id.saveButton);
                    int expectedBg = activity.getColor(R.color.color_primary);
                    int expectedText = activity.getColor(R.color.color_on_primary);
                    assertEquals(expectedBg,
                            save.getBackgroundTintList().getDefaultColor());
                    assertEquals(expectedText, save.getCurrentTextColor());
                    int primaryButtons = countVisiblePrimaryButtons(activity,
                            expectedBg);
                    assertEquals("only one primary button", 1, primaryButtons);
                });
            }
        }
    }

    private int countVisiblePrimaryButtons(Activity activity, int primaryColor) {
        int[] count = {0};
        traverse(activity.getWindow().getDecorView(), view -> {
            if (view.isShown() && view instanceof com.google.android.material.button.MaterialButton) {
                com.google.android.material.button.MaterialButton button =
                        (com.google.android.material.button.MaterialButton) view;
                ColorStateList tint = button.getBackgroundTintList();
                if (tint != null && tint.getDefaultColor() == primaryColor) {
                    count[0]++;
                }
            }
        });
        return count[0];
    }

    private void traverse(View view, java.util.function.Consumer<View> visitor) {
        visitor.accept(view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                traverse(group.getChildAt(i), visitor);
            }
        }
    }

    @Test
    @QaCase("QA-UI-04")
    public void qa_ui_04_allErrorStatesIconsAndSingleFixPrioritizedOverFocus() {
        try (ActivityScenario<EntryActivity> scenario =
                     launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            clickId(R.id.addAllButton);
            onView(withId(R.id.sugarInput)).perform(scrollTo(), replaceText("0"),
                    closeSoftKeyboard());
            onView(withId(R.id.carbsInput)).perform(scrollTo(), replaceText("1001"),
                    closeSoftKeyboard());
            onView(withId(R.id.insulinShortInput)).perform(scrollTo(), replaceText("0"),
                    closeSoftKeyboard());
            // long-acting 101 needs an added second insulin value; reuse short=101 too.
            onView(withId(R.id.insulinShortInput)).perform(scrollTo(), replaceText("101"),
                    closeSoftKeyboard());
            clickId(R.id.saveButton);
            scenario.onActivity(activity -> {
                int[] layouts = {R.id.sugarInputLayout, R.id.carbsInputLayout,
                        R.id.insulinShortLayout};
                int[] inputs = {R.id.sugarInput, R.id.carbsInput, R.id.insulinShortInput};
                for (int i = 0; i < layouts.length; i++) {
                    TextInputLayout layout = activity.findViewById(layouts[i]);
                    assertNotNull(layout.getError());
                    assertTrue("error text is spannable",
                            layout.getError() instanceof Spanned);
                    Spanned error = (Spanned) layout.getError();
                    assertTrue("error icon span present",
                            error.getSpans(0, error.length(), ImageSpan.class).length > 0);
                    TextView input = activity.findViewById(inputs[i]);
                    assertEquals(layout.getError().toString().trim(),
                            input.getStateDescription() == null ? null
                                    : input.getStateDescription().toString());
                }
                TextView sugar = activity.findViewById(R.id.sugarInput);
                assertTrue("first invalid field receives focus", sugar.isFocused());
            });
            onView(withId(R.id.sugarInput)).perform(scrollTo(), replaceText("6,8"),
                    closeSoftKeyboard());
            scenario.onActivity(activity -> {
                assertNull(((TextInputLayout) activity.findViewById(
                        R.id.sugarInputLayout)).getError());
                assertNotNull(((TextInputLayout) activity.findViewById(
                        R.id.carbsInputLayout)).getError());
                assertNotNull(((TextInputLayout) activity.findViewById(
                        R.id.insulinShortLayout)).getError());
            });
        }
    }

    @Test
    @QaCase("QA-UI-05")
    public void qa_ui_05_emptyFieldPlaceholderSuffixAndFocusedStrokeWidth() {
        float density = appContext().getResources().getDisplayMetrics().density;
        int focusedWidth = appContext().getResources()
                .getDimensionPixelSize(R.dimen.field_stroke_width_focused);
        int normalWidth = appContext().getResources()
                .getDimensionPixelSize(R.dimen.field_stroke_width);
        assertEquals(Math.round(2 * density), focusedWidth);
        assertEquals(Math.round(1.5f * density), normalWidth);

        try (ActivityScenario<EntryActivity> scenario =
                     launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            clickId(R.id.addAllButton);
            scenario.onActivity(activity -> {
                int[] inputs = {R.id.sugarInput, R.id.carbsInput,
                        R.id.insulinShortInput, R.id.insulinLongInput};
                for (int id : inputs) {
                    EditText input = activity.findViewById(id);
                    assertEquals(1, input.getMaxLines());
                    assertEquals("—",
                            input.getHint() == null ? null : input.getHint().toString());
                }
                TextInputLayout sugarLayout = activity.findViewById(R.id.sugarInputLayout);
                assertEquals("ммоль/л", sugarLayout.getSuffixText().toString());
                TextInputLayout foodLayout = activity.findViewById(R.id.carbsInputLayout);
                assertEquals("углеводы, г", foodLayout.getSuffixText().toString());
            });
            clickId(R.id.sugarInput);
            scenario.onActivity(activity -> assertTrue(
                    activity.findViewById(R.id.sugarInput).hasFocus()));
        }
    }

    @Test
    @QaCase("QA-UI-06")
    public void qa_ui_06_touchTargetsRowsAndCornerRadii() {
        float density = appContext().getResources().getDisplayMetrics().density;
        int touch = appContext().getResources().getDimensionPixelSize(R.dimen.touch_target);
        int row = appContext().getResources().getDimensionPixelSize(R.dimen.row_list);
        assertEquals(Math.round(48 * density), touch);
        assertEquals(Math.round(56 * density), row);
        assertEquals(Math.round(12 * density), appContext().getResources()
                .getDimensionPixelSize(R.dimen.corner_interactive));
        assertEquals(Math.round(16 * density), appContext().getResources()
                .getDimensionPixelSize(R.dimen.corner_card));
        assertEquals(Math.round(24 * density), appContext().getResources()
                .getDimensionPixelSize(R.dimen.corner_sheet));
        assertEquals(Math.round(20 * density), appContext().getResources()
                .getDimensionPixelSize(R.dimen.corner_popover));
        for (int forbiddenDp : new int[]{14, 18, 28}) {
            int forbidden = Math.round(forbiddenDp * density);
            int[] dims = {R.dimen.corner_interactive, R.dimen.corner_card,
                    R.dimen.corner_sheet, R.dimen.corner_popover,
                    R.dimen.corner_pill, R.dimen.corner_empty_tile};
            for (int dim : dims) {
                assertFalse("forbidden radius " + forbiddenDp,
                        appContext().getResources().getDimensionPixelSize(dim) == forbidden);
            }
        }

        try (ActivityScenario<MainActivity> main = launchMainWithRussian()) {
            main.onActivity(activity -> assertTouch(activity, R.id.navDiary, touch));
        }
        try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
            settings.onActivity(activity -> {
                assertTouch(activity, R.id.backButton, touch);
                assertMinHeight(activity, R.id.languageCard, row);
                assertMinHeight(activity, R.id.timeZoneCard, row);
                assertMinHeight(activity, R.id.discardConfirmRow, row);
            });
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.timeZoneList));
            onView(withId(R.id.timeZoneList)).check((view, e) -> {
                if (e != null) {
                    throw e;
                }
                RecyclerView list = (RecyclerView) view;
                for (int i = 0; i < list.getChildCount(); i++) {
                    assertTrue("timezone row >= 48dp",
                            list.getChildAt(i).getHeight() >= touch);
                }
            });
            clickId(R.id.cancelButton);
            waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
        }
        try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
            waitForView(withText(R.string.records_empty_title));
            records.onActivity(activity -> {
                assertTouch(activity, R.id.backButton, touch);
                assertTouch(activity, R.id.emptyAddButton, touch);
            });
        }
        try (ActivityScenario<EntryActivity> entry =
                     launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            entry.onActivity(activity -> assertTouch(activity, R.id.closeButton, touch));
        }
    }

    private void assertTouch(Activity activity, int id, int minPx) {
        View view = activity.findViewById(id);
        assertNotNull("view " + id, view);
        assertEquals("width " + id, true, view.getWidth() >= minPx);
        assertEquals("height " + id, true, view.getHeight() >= minPx);
    }

    private void assertMinHeight(Activity activity, int id, int minPx) {
        View view = activity.findViewById(id);
        assertNotNull(view);
        assertTrue("height >= row " + id, view.getHeight() >= minPx);
    }

    @Test
    @QaCase("QA-UI-07")
    public void qa_ui_07_typographyAcrossScreensAndSheets() {
        try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
            settings.onActivity(activity -> {
                assertMinTextSize(activity);
                TextView title = activity.findViewById(R.id.titleText);
                assertEquals(22f, title.getTextSize()
                        / activity.getResources().getDisplayMetrics().scaledDensity, 0.1f);
                assertEquals(Typeface.BOLD, title.getTypeface().getStyle() & Typeface.BOLD);
                TextView caption = findByText(activity, activity.getString(
                        R.string.language_interface));
                assertNotNull(caption);
                assertEquals(13f, caption.getTextSize()
                        / activity.getResources().getDisplayMetrics().scaledDensity, 0.1f);
                CharSequence captionRaw = caption.getText();
                CharSequence captionRendered = caption.getTransformationMethod() == null
                        ? captionRaw
                        : caption.getTransformationMethod().getTransformation(
                                captionRaw, caption);
                String captionUpper = captionRaw.toString().toUpperCase(
                        new java.util.Locale("ru"));
                assertTrue("caption uppercase rendered='" + captionRendered + "'",
                        captionRendered.toString().equals(captionUpper));
                assertEquals(activity.getColor(R.color.color_primary),
                        caption.getCurrentTextColor());
            });
        }
        try (ActivityScenario<EntryActivity> entry =
                     launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            entry.onActivity(activity -> {
                assertMinTextSize(activity);
                TextView save = activity.findViewById(R.id.saveButton);
                assertEquals(14f, save.getTextSize()
                        / activity.getResources().getDisplayMetrics().scaledDensity, 0.1f);
                assertTrue(save.getTransformationMethod() == null
                        || !save.getTransformationMethod().getClass().getSimpleName()
                        .contains("AllCaps"));
                EditText sugar = activity.findViewById(R.id.sugarInput);
                assertEquals(18f, sugar.getTextSize()
                        / activity.getResources().getDisplayMetrics().scaledDensity, 0.1f);
                assertEquals(Typeface.BOLD, sugar.getTypeface().getStyle() & Typeface.BOLD);
            });
            clickId(R.id.addIndicatorButton);
            waitForView(withId(R.id.sheetTitle));
            onView(withId(R.id.searchInput)).check(doesNotExist());
            onView(withId(R.id.sheetTitle)).check((view, e) -> {
                if (e == null) {
                    TextView tv = (TextView) view;
                    assertEquals(16f, tv.getTextSize()
                            / appContext().getResources().getDisplayMetrics().scaledDensity,
                            0.1f);
                }
            });
            pressBack();
            waitForViewGone(withId(R.id.optFood), TIMEOUT_MS);
        }
        try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
            waitForView(withText(R.string.records_empty_title));
            records.onActivity(this::assertMinTextSize);
            clickId(R.id.emptyAddButton);
            waitForView(withId(R.id.optFood));
            pressBack();
        }
    }

    private TextView findByText(Activity activity, String text) {
        TextView[] found = {null};
        traverse(activity.getWindow().getDecorView(), view -> {
            if (found[0] == null && view instanceof TextView) {
                if (text.equalsIgnoreCase(((TextView) view).getText().toString())) {
                    found[0] = (TextView) view;
                }
            }
        });
        return found[0];
    }

    @Test
    @QaCase("QA-UI-08")
    public void qa_ui_08_englishUiHasNoRussianStrings() {
        try (ActivityScenario<LanguageActivity> picker = launch(LanguageActivity.class)) {
            waitForView(withId(R.id.buttonRussian));
            waitForView(withText("Русский"));
            waitForView(withText("English"));
        }
        prepareLanguage("en");
        try (ActivityScenario<MainActivity> main = launch(MainActivity.class)) {
            assertNoCyrillicInActiveWindow();
            clickId(R.id.navSettings);
            waitForView(withId(R.id.languageCard));
            assertNoCyrillicInActiveWindow();
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.searchInput));
            onView(withId(R.id.searchInput)).perform(replaceText("Atlantis"),
                    closeSoftKeyboard());
            waitForView(withText("Nothing found"));
            assertNoCyrillicInActiveWindow();
            onView(withId(R.id.searchInput)).perform(replaceText(""));
            waitForView(withText("Almaty"));
            assertNoCyrillicInActiveWindow();
            clickId(R.id.cancelButton);
            waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
            assertNoCyrillicInActiveWindow();
        }

        long id = insertEntry(System.currentTimeMillis() - 60_000L, 6.8, 40.0,
                null, null, "note");
        try (ActivityScenario<EntryActivity> entry = launchNewEntry("en", EntryActivity.BLOCK_SUGAR)) {
            onView(withId(R.id.sugarInput)).perform(replaceText("40"), closeSoftKeyboard());
            onView(withId(R.id.addIndicatorButton)).perform(scrollTo(), click());
            waitForView(withId(R.id.optFood));
            assertNoCyrillicInActiveWindow();
            pressBack();
            waitForViewGone(withId(R.id.optFood), TIMEOUT_MS);
            onView(withId(R.id.addAllButton)).perform(scrollTo(), click());
            clickId(R.id.saveButton);
            assertNoCyrillicInActiveWindow();
        }
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("en", id)) {
            onView(withId(R.id.sugarInput)).perform(scrollTo(), replaceText("7,1"),
                    closeSoftKeyboard());
            waitUntil("ime hidden before back", () -> !isImeVisible(edit));
            waitUntil("edit window focused", () -> hasWindowFocus(edit));
            pressBack();
            waitForView(withText("Close without saving?"));
            assertNoCyrillicInActiveWindow();
            onView(withText("Cancel")).perform(click());
            waitForViewGone(withText("Close without saving?"), TIMEOUT_MS);
        }
        try (ActivityScenario<RecordsActivity> records = launchRecords("en")) {
            waitForView(withText("6.8"));
            assertNoCyrillicInActiveWindow();
            clickId(R.id.fieldsButton);
            waitForView(withId(R.id.switchSugar));
            assertNoCyrillicInActiveWindow();
            pressBack();
            waitForViewGone(withId(R.id.fieldsPopoverLayer), TIMEOUT_MS);
            onView(withId(R.id.recordsList))
                    .perform(RecyclerViewActions.actionOnItemAtPosition(0, click()));
            waitForView(withId(R.id.deleteButton));
            clickId(R.id.deleteButton);
            waitForView(withText("Delete record?"));
            assertNoCyrillicInActiveWindow();
            onView(withText("Cancel")).perform(click());
            waitForViewGone(withText("Delete record?"), TIMEOUT_MS);
        }
        repo().deleteEntry(id);
        try (ActivityScenario<RecordsActivity> empty = launchRecords("en")) {
            waitForView(withText("No records yet"));
            assertNoCyrillicInActiveWindow();
        }
    }

    @Test
    @QaCase("QA-UI-09")
    public void qa_ui_09_numberTimeTodayPluralsAndBackupNameFormats() {
        // RU: 6.8 and 6,8 are stored as 6.8 and shown with comma.
        try (ActivityScenario<EntryActivity> entry = launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            onView(withId(R.id.sugarInput)).perform(replaceText("6.8"), closeSoftKeyboard());
            waitUntil("save enabled", () -> isViewEnabled(entry, R.id.saveButton));
            clickId(R.id.saveButton);
        }
        EntryRecord first = repo().getAllEntries().get(0);
        assertEquals(6.8, first.sugar, 0.0001);
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("ru", first.id)) {
            assertEquals("6,8", activityText(edit, R.id.sugarInput));
        }

        // EN: 6,8 and 6.8 are stored and shown with dot.
        try (ActivityScenario<EntryActivity> entry = launchNewEntry("en", EntryActivity.BLOCK_SUGAR)) {
            onView(withId(R.id.sugarInput)).perform(replaceText("6.8"), closeSoftKeyboard());
            waitUntil("save enabled", () -> isViewEnabled(entry, R.id.saveButton));
            clickId(R.id.saveButton);
        }
        List<EntryRecord> entries = repo().getAllEntries();
        EntryRecord enRecord = entries.get(0);
        assertEquals(6.8, enRecord.sugar, 0.0001);
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("en", enRecord.id)) {
            assertEquals("6.8", activityText(edit, R.id.sugarInput));
        }

        // Today/Yesterday labels in RU and EN.
        ZoneId zone = ZoneId.of(repo().getTimeZoneId());
        long today = ZonedDateTime.now(zone).withHour(12).withMinute(0)
                .withSecond(0).withNano(0).toInstant().toEpochMilli();
        long yesterday = today - 86_400_000L;
        insertEntry(today - 120_000L, 5.0, null, null, null, null);
        insertEntry(yesterday, 5.5, null, null, null, null);
        try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
            assertAnyTextContains(records, "Сегодня · ");
            assertAnyTextContains(records, "Вчера · ");
        }
        try (ActivityScenario<RecordsActivity> records = launchRecords("en")) {
            assertAnyTextContains(records, "Today · ");
            assertAnyTextContains(records, "Yesterday · ");
        }

        // Plurals: 1 unit / 2 units and 1 ед. / 2 ед.
        try (ActivityScenario<EntryActivity> e1 = launchNewEntry("en", EntryActivity.BLOCK_INSULIN)) {
            onView(withId(R.id.insulinShortInput)).perform(replaceText("1"), closeSoftKeyboard());
            waitUntil("save enabled", () -> isViewEnabled(e1, R.id.saveButton));
            clickId(R.id.saveButton);
            waitUntil("saved", () -> repo().getAllEntries().size() >= 5);
        }
        try (ActivityScenario<EntryActivity> e2 = launchNewEntry("en", EntryActivity.BLOCK_INSULIN)) {
            onView(withId(R.id.insulinShortInput)).perform(replaceText("2"), closeSoftKeyboard());
            waitUntil("save enabled", () -> isViewEnabled(e2, R.id.saveButton));
            clickId(R.id.saveButton);
            waitUntil("saved2", () -> repo().getAllEntries().size() >= 6);
        }
        assertCardDescriptionContains("ru", "1 ед.");
        assertCardDescriptionContains("ru", "2 ед.");
        assertCardDescriptionContains("en", "1 unit");
        assertCardDescriptionContains("en", "2 units");

        // Backup file name pattern.
        deleteBackupFiles();
        try {
            try (ActivityScenario<SettingsActivity> settings = launchSettings("en")) {
                onView(withId(R.id.downloadCard)).perform(scrollTo(), click());
                waitUntil("backup created", () -> !downloadBackupNames().isEmpty());
                String name = downloadBackupNames().get(0);
                assertTrue("backup name format: " + name, name.matches(
                        "\\d{2}\\.\\d{2}\\.\\d{4}_\\d{2}\\.\\d{2}_sugar-diary-backup\\.zip"));
            }
        } finally {
            deleteBackupFiles();
        }
    }

    private void assertAnyTextContains(ActivityScenario<? extends Activity> scenario,
                                       String expected) {
        waitUntil("text containing '" + expected + "'", () -> {
            final boolean[] found = {false};
            scenario.onActivity(activity -> {
                List<TextView> views = new ArrayList<>();
                collectAllTextViews(activity.getWindow().getDecorView(), views);
                for (TextView view : views) {
                    if (view.getText() != null
                            && view.getText().toString().contains(expected)) {
                        found[0] = true;
                        return;
                    }
                }
            });
            return found[0];
        });
    }

    private void assertCardDescriptionContains(String language, String expected) {
        try (ActivityScenario<RecordsActivity> records = launchRecords(language)) {
            waitUntil("records loaded", () -> {
                final boolean[] ok = {false};
                records.onActivity(activity -> {
                    RecyclerView list = activity.findViewById(R.id.recordsList);
                    if (list.getAdapter() != null && list.getAdapter().getItemCount() >= 6) {
                        ok[0] = true;
                    }
                });
                return ok[0];
            });
            final boolean[] found = {false};
            records.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.recordsList);
                for (int i = 0; i < list.getChildCount(); i++) {
                    View card = list.getChildAt(i).findViewById(R.id.recordCard);
                    CharSequence desc = card.getContentDescription();
                    if (desc != null && desc.toString().contains(expected)) {
                        found[0] = true;
                    }
                }
            });
            assertTrue("card description contains '" + expected + "' in " + language, found[0]);
        }
    }

    @Test
    @QaCase("QA-UI-10")
    public void qa_ui_10_languageSwitchStaysOnSettingsAndUpdatesImmediately() {
        try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
            clickId(R.id.languageCard);
            waitForView(withId(R.id.rowEnglish));
            clickId(R.id.rowEnglish);
            waitUntil("English applied", () -> "English".equals(
                    activityText(settings, R.id.languageValue)));
            assertEquals("Settings", activityText(settings, R.id.titleText));
            assertDisplayedId(R.id.languageCard);
            settings.onActivity(activity -> {
                assertEquals("Interface language: English",
                        activity.findViewById(R.id.languageCard)
                                .getContentDescription().toString());
                Drawable actual = ((android.widget.ImageView) activity.findViewById(
                        R.id.languageFlag)).getDrawable();
                Drawable expected = ContextCompat.getDrawable(activity, R.drawable.flag_us);
                assertNotNull(actual);
                assertNotNull(expected);
                assertTrue("language flag is US flag",
                        sameRenderedDrawable(actual, expected));
            });

            clickId(R.id.languageCard);
            waitForView(withId(R.id.rowEnglish));
            onView(withId(R.id.radioEnglish)).check(matches(isChecked()));
            onView(withId(R.id.radioRussian)).check(matches(not(isChecked())));
            pressBack();
            waitForViewGone(withId(R.id.rowEnglish), TIMEOUT_MS);
        }
        try (ActivityScenario<SettingsActivity> restarted = launchSettings("en")) {
            assertEquals("Settings", activityText(restarted, R.id.titleText));
            assertEquals("English", activityText(restarted, R.id.languageValue));
        }
    }

    @Test
    @QaCase("QA-UI-11")
    public void qa_ui_11_accessibilitySemanticsDescriptionsRolesAndStates() {
        // TalkBack speech itself is a manual/BLOCKED check; this covers exposed semantics.
        try (ActivityScenario<MainActivity> main = launchMainWithRussian()) {
            main.onActivity(activity -> {
                View sugar = activity.findViewById(R.id.quickSugar);
                assertEquals("Сахар. Замер глюкозы, ммоль/л",
                        sugar.getContentDescription().toString());
                View diary = activity.findViewById(R.id.navDiary);
                assertTrue(diary.isSelected());
                assertNotNull(diary.getContentDescription());
                View icon = ((ViewGroup) diary).getChildAt(0);
                assertNotImportant(icon);
            });
            waitUntil("accessibility node for sugar card", () -> {
                AccessibilityNodeInfo root = instrumentation().getUiAutomation()
                        .getRootInActiveWindow();
                return findNodeByDescription(root,
                        "Сахар. Замер глюкозы, ммоль/л") != null;
            });
            AccessibilityNodeInfo sugarNode = findNodeByDescription(
                    instrumentation().getUiAutomation().getRootInActiveWindow(),
                    "Сахар. Замер глюкозы, ммоль/л");
            assertTrue("quick card is clickable", sugarNode.isClickable());
            assertNotNull("quick card exposes a role", sugarNode.getClassName());
        }
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 5.0,
                null, null, null, "Длинный комментарий для проверки доступности "
                + "свёрнутого и развёрнутого состояния в списке записей. "
                + "Он занимает больше двух строк.");
        try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
            waitForView(allOf(withId(R.id.recordComment),
                    withText(org.hamcrest.Matchers.containsString("Длинный"))));
            clickId(R.id.commentRow);
            waitForView(withId(R.id.commentCollapse));
            records.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                assertNotNull(holder);
                View collapse = holder.itemView.findViewById(R.id.commentCollapse);
                assertEquals("Свернуть", collapse.getContentDescription().toString());
                View collapseIcon = holder.itemView.findViewById(R.id.commentCollapseIcon);
                assertNotImportant(collapseIcon);
            });
        }
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("ru", id)) {
            onView(withId(R.id.foodRemoveButton)).check(matches(not(isDisplayed())));
            onView(withId(R.id.commentRemoveButton)).perform(scrollTo(), click());
            waitForView(allOf(withText(R.string.indicator_removed), isDisplayed()));
            onView(allOf(withText(R.string.restore_indicator), isDisplayed()))
                    .check(matches(isDisplayed()));
            edit.onActivity(activity -> {
                View restore = activity.findViewById(R.id.commentRestoreButton);
                assertEquals("Вернуть комментарий",
                        restore.getContentDescription().toString());
                View close = activity.findViewById(R.id.closeButton);
                assertEquals("Закрыть", close.getContentDescription().toString());
                View errorIcon = activity.findViewById(R.id.commentRemoveButton);
                assertNotNull(errorIcon);
            });
        }
        try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
            settings.onActivity(activity -> {
                View back = activity.findViewById(R.id.backButton);
                assertEquals("Назад", back.getContentDescription().toString());
                View flag = activity.findViewById(R.id.languageFlag);
                assertNotImportant(flag);
            });
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.searchInput));
            String moscow = appContext().getString(R.string.tz_city_moscow);
            onView(withId(R.id.searchInput)).perform(replaceText(moscow), closeSoftKeyboard());
            waitForView(allOf(withId(R.id.cityName), withText(moscow), isDisplayed()));
            onView(withId(R.id.timeZoneList)).check((view, e) -> {
                if (e != null) {
                    throw e;
                }
                RecyclerView list = (RecyclerView) view;
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                assertNotNull(holder);
                androidx.core.view.accessibility.AccessibilityNodeInfoCompat info =
                        androidx.core.view.accessibility.AccessibilityNodeInfoCompat
                                .wrap(holder.itemView.createAccessibilityNodeInfo());
                assertTrue(info.isCheckable());
                assertTrue(info.isChecked());
            });
            clickId(R.id.cancelButton);
            waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
        }
    }

    @Test
    @QaCase("QA-UI-19")
    public void qa_ui_19_reportBugRowAndDialogExposeSemanticsAndTouchTargets() {
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            onView(withId(R.id.reportBugCard)).perform(scrollTo());
            scenario.onActivity(activity -> {
                int touchTarget = activity.getResources()
                        .getDimensionPixelSize(R.dimen.touch_target);
                View card = activity.findViewById(R.id.reportBugCard);
                assertEquals("Сообщить об ошибке",
                        card.getContentDescription().toString());
                assertTrue("row clickable", card.isClickable());
                assertTrue("card touch width", card.getWidth() >= touchTarget);
                View row = activity.findViewById(R.id.reportBugRow);
                assertTrue("row touch target >= 48dp", row.getHeight() >= touchTarget);
                View title = activity.findViewById(R.id.reportBugTitle);
                assertEquals("Сообщить об ошибке",
                        ((TextView) title).getText().toString());
                assertNotImportant(activity.findViewById(R.id.reportBugIcon));
            });

            clickId(R.id.reportBugCard);
            waitForView(withId(R.id.reportBugDialogTitle));
            onView(withId(R.id.reportBugDialogTitle)).check((view, e) -> {
                if (e != null) {
                    throw e;
                }
                assertTrue(view instanceof TextView);
                assertEquals(R.id.reportBugInput,
                        ((TextView) view).getLabelFor());
                assertEquals("Сообщить об ошибке",
                        ((TextView) view).getText().toString());
            });
            onView(withId(R.id.reportBugInput)).check((view, e) -> {
                if (e != null) {
                    throw e;
                }
                EditText input = (EditText) view;
                assertEquals("Опишите проблему…", input.getHint().toString());
                assertTrue("input touch target",
                        input.getHeight() >= appContext().getResources()
                                .getDimensionPixelSize(R.dimen.touch_target));
            });
            for (int buttonRes : new int[]{R.string.report_bug_cancel,
                    R.string.report_bug_send}) {
                onView(withText(buttonRes)).check((view, e) -> {
                    if (e != null) {
                        throw e;
                    }
                    int touchTarget = appContext().getResources()
                            .getDimensionPixelSize(R.dimen.touch_target);
                    assertTrue("button width", view.getWidth() >= touchTarget);
                    assertTrue("button height", view.getHeight() >= touchTarget);
                    assertFalse("button not AllCaps",
                            ((TextView) view).isAllCaps());
                });
            }
        }
    }

    private AccessibilityNodeInfo findNodeByDescription(AccessibilityNodeInfo node,
                                                        String description) {
        if (node == null) {
            return null;
        }
        CharSequence desc = node.getContentDescription();
        if (desc != null && description.equals(desc.toString())) {
            return node;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo found = findNodeByDescription(node.getChild(i), description);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static void assertNotImportant(View view) {
        int mode = androidx.core.view.ViewCompat.getImportantForAccessibility(view);
        assertTrue("decorative view should not be important",
                mode == androidx.core.view.ViewCompat.IMPORTANT_FOR_ACCESSIBILITY_NO
                        || mode == androidx.core.view.ViewCompat
                        .IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    @Test
    @QaCase("QA-UI-12")
    public void qa_ui_12_largeFont200PercentKeepsKeyControlsReachable() {
        shell("settings put secure show_ime_with_hard_keyboard 1");
        shell("settings put system font_scale 2.0");
        try {
            waitForFontScale(2.0f);
            try (ActivityScenario<MainActivity> main = launchMainWithRussian()) {
                assertDisplayedId(R.id.quickSugar);
                assertDisplayedId(R.id.navSettings);
                main.onActivity(activity -> {
                    assertEquals(2.0f,
                            activity.getResources().getConfiguration().fontScale, 0.05f);
                    assertMinTextSize(activity);
                });
            }
            try (ActivityScenario<EntryActivity> entry =
                         launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
                clickId(R.id.addAllButton);
                onView(withId(R.id.saveButton)).check(matches(isDisplayed()));
                entry.onActivity(this::assertMinTextSize);
                onView(withId(R.id.commentInput)).perform(scrollTo());
                assertDisplayedId(R.id.commentInput);
            }
            try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
                onView(withId(R.id.aboutCard)).perform(scrollTo());
                assertDisplayedId(R.id.aboutCard);
                settings.onActivity(this::assertMinTextSize);
            }
            try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
                waitForView(withText(R.string.records_empty_title));
                clickId(R.id.emptyAddButton);
                waitForView(withId(R.id.optSugar));
                pressBack();
                waitForViewGone(withId(R.id.optSugar), TIMEOUT_MS);
            }
        } finally {
            shell("settings put system font_scale 1.0");
        }
    }

    @Test
    @QaCase("QA-UI-13")
    public void qa_ui_13_rotationLockedStatePreservedAnd600dpWindow() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 6.8,
                null, null, null, null);
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("ru", id)) {
            onView(withId(R.id.sugarInput)).perform(scrollTo(), replaceText("7,4"),
                    closeSoftKeyboard());
            final int[] identity = {0};
            edit.onActivity(activity -> identity[0] = System.identityHashCode(activity));
            rotateLandscape();
            instrumentation().waitForIdleSync();
            edit.onActivity(activity -> {
                assertEquals(identity[0], System.identityHashCode(activity));
                assertEquals(Configuration.ORIENTATION_PORTRAIT,
                        activity.getResources().getConfiguration().orientation);
                assertEquals("7,4", ((EditText) activity.findViewById(R.id.sugarInput))
                        .getText().toString());
            });
            clickId(R.id.closeButton);
            waitForView(withText(R.string.discard_confirm_title));
            rotateLandscape();
            instrumentation().waitForIdleSync();
            assertDisplayedText(R.string.discard_confirm_title);
            onView(withText(R.string.action_cancel)).perform(click());
            waitForViewGone(withText(R.string.discard_confirm_title), TIMEOUT_MS);
        }
        try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.searchInput));
            rotateLandscape();
            instrumentation().waitForIdleSync();
            assertDisplayedId(R.id.searchInput);
            clickId(R.id.cancelButton);
            waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
        }

        String originalSize = shell("wm size");
        String originalDensity = shell("wm density");
        // 1200x1920 px at 320 dpi is 600x960 dp, independent of the device's physical density.
        shell("wm size 1200x1920");
        shell("wm density 320");
        try {
            waitUntil("window width >= 600dp", 5000L, () -> appContext().getResources()
                    .getConfiguration().screenWidthDp >= 600);
            try (ActivityScenario<MainActivity> main = launchMainWithRussian()) {
                main.onActivity(activity -> {
                    int widthDp = Math.round(activity.getResources().getConfiguration()
                            .screenWidthDp);
                    assertTrue("window width >= 600dp: " + widthDp, widthDp >= 600);
                });
                assertDisplayedId(R.id.quickSugar);
            }
            try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
                assertDisplayedId(R.id.languageCard);
                assertDisplayedId(R.id.timeZoneCard);
                settings.onActivity(activity -> assertTrue(
                        activity.getResources().getConfiguration().screenWidthDp >= 600));
            }
        } finally {
            restoreWmSetting("size", originalSize);
            restoreWmSetting("density", originalDensity);
        }
    }

    private void restoreWmSetting(String kind, String snapshot) {
        String override = null;
        String prefix = "Override " + kind + ": ";
        for (String line : snapshot.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith(prefix)) {
                override = trimmed.substring(prefix.length());
            }
        }
        shell("wm " + kind + " " + (override == null ? "reset" : override));
    }

    @Test
    @QaCase("QA-UI-14")
    public void qa_ui_14_bottomNavigationOnlyOnDiaryAndSelectionNotOnlyColor() {
        try (ActivityScenario<MainActivity> main = launchMainWithRussian()) {
            main.onActivity(activity -> {
                View diary = activity.findViewById(R.id.navDiary);
                assertTrue(diary.isSelected());
                View indicator = ((ViewGroup) diary).getChildAt(0);
                assertTrue("selected indicator state",
                        indicator.getBackground().getState() != null);
                assertTrue("indicator background changes with selection",
                        android.util.StateSet.stateSetMatches(
                                new int[]{android.R.attr.state_selected},
                                indicator.getBackground().getState()));
                assertFalse(activity.findViewById(R.id.navRecords).isSelected());
            });
            clickId(R.id.navDiary);
            assertDisplayedId(R.id.quickSugar);
            clickId(R.id.navRecords);
            waitForView(withText(R.string.records));
            onView(withId(R.id.bottomNav)).check(doesNotExist());
            pressBack();
            waitForView(withId(R.id.quickSugar));
            assertDisplayedId(R.id.bottomNav);
            clickId(R.id.navSettings);
            waitForView(withId(R.id.languageCard));
            onView(withId(R.id.bottomNav)).check(doesNotExist());
            pressBack();
            waitForView(withId(R.id.quickSugar));
            main.onActivity(activity -> assertTrue(
                    activity.findViewById(R.id.navDiary).isSelected()));
        }
    }

    @Test
    @QaCase("QA-UI-15")
    public void qa_ui_15_backClosesOverlaysXClosesFormAndDialogBackClosesDialog() {
        try (ActivityScenario<EntryActivity> newEntry =
                     launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            onView(withId(R.id.sugarInput)).perform(replaceText("6,8"));
            clickId(R.id.addIndicatorButton);
            waitForView(withId(R.id.optFood));
            pressBack();
            waitForViewGone(withId(R.id.optFood), TIMEOUT_MS);
            assertEquals("6,8", activityText(newEntry, R.id.sugarInput));
            clickId(R.id.closeButton);
            waitUntil("new form closed by X", () ->
                    newEntry.getState() == androidx.lifecycle.Lifecycle.State.DESTROYED);
        }
        try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
            waitForView(withText(R.string.records_empty_title));
            clickId(R.id.emptyAddButton);
            waitForView(withId(R.id.optFood));
            pressBack();
            waitForViewGone(withId(R.id.optFood), TIMEOUT_MS);
        }
        try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.searchInput));
            onView(withId(R.id.searchInput)).perform(replaceText("Берлин"),
                    closeSoftKeyboard());
            waitForView(allOf(withId(R.id.cityName),
                    withText(R.string.tz_city_berlin), isDisplayed()));
            pressBack();
            waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
            assertEquals("Europe/Moscow", repo().getTimeZoneId());
        }
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 5.0,
                null, null, null, null);
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("ru", id)) {
            onView(withId(R.id.sugarInput)).perform(scrollTo(), replaceText("7,2"),
                    closeSoftKeyboard());
            waitUntil("ime hidden", () -> !isImeVisible(edit));
            pressBack();
            waitForView(withText(R.string.discard_confirm_title));
            pressBack();
            waitForViewGone(withText(R.string.discard_confirm_title), TIMEOUT_MS);
            edit.onActivity(activity -> assertFalse(activity.isFinishing()));
            assertDisplayedId(R.id.titleText);
        }
    }

    @Test
    @QaCase("QA-UI-16")
    public void qa_ui_16_keyboardImeActionsDecimalInputTimeAndComment() {
        shell("settings put secure show_ime_with_hard_keyboard 1");
        try (ActivityScenario<EntryActivity> entry =
                     launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            onView(withId(R.id.sugarInput)).perform(replaceText("6,8"));
            instrumentation().waitForIdleSync();
            assertEquals("6,8", activityText(entry, R.id.sugarInput));
            onView(withId(R.id.sugarInput)).perform(replaceText("6.8"));
            instrumentation().waitForIdleSync();
            assertEquals("6.8", activityText(entry, R.id.sugarInput));

            clickId(R.id.addAllButton);
            onView(withId(R.id.sugarInput)).perform(click());
            waitUntil("sugar focused", () -> isFocused(entry, R.id.sugarInput));
            onView(withId(R.id.sugarInput)).perform(
                    androidx.test.espresso.action.ViewActions.pressImeActionButton());
            waitUntil("food focused after Next", () -> isFocused(entry, R.id.carbsInput));
            onView(withId(R.id.carbsInput)).perform(
                    androidx.test.espresso.action.ViewActions.pressImeActionButton());
            waitUntil("short focused after Next",
                    () -> isFocused(entry, R.id.insulinShortInput));
            onView(withId(R.id.insulinShortInput)).perform(
                    androidx.test.espresso.action.ViewActions.pressImeActionButton());
            waitUntil("long focused after Next",
                    () -> isFocused(entry, R.id.insulinLongInput));
            onView(withId(R.id.insulinLongInput)).perform(
                    androidx.test.espresso.action.ViewActions.pressImeActionButton());
            waitUntil("keyboard hidden after Done", () -> !isImeVisible(entry));

            onView(withId(R.id.commentInput)).perform(scrollTo(), replaceText("a\nb"));
            instrumentation().waitForIdleSync();
            assertEquals("3/500", activityText(entry, R.id.commentCounter));
            entry.onActivity(activity -> {
                EditText comment = activity.findViewById(R.id.commentInput);
                assertTrue(comment.getText().toString().contains("\n"));
            });

            // Back first hides the keyboard instead of closing the form.
            onView(withId(R.id.commentInput)).perform(scrollTo(), click());
            waitUntil("ime shown for comment", 3000L, () -> isImeVisible(entry));
            pressBack();
            waitUntil("ime hidden on back", () -> !isImeVisible(entry));
            entry.onActivity(activity -> assertFalse(activity.isFinishing()));
            assertDisplayedId(R.id.commentInput);
        }
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 6.8,
                null, null, null, "Комментарий");
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("ru", id)) {
            // Time field must not open a keyboard.
            onView(withId(R.id.timeInput)).perform(scrollTo());
            clickId(R.id.timeInput);
            waitForView(androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(
                    android.widget.DatePicker.class));
            assertFalse("no IME over time picker", isImeVisible(edit));
            pressBack();
            waitForViewGone(androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(
                    android.widget.DatePicker.class), TIMEOUT_MS);
        }
    }

    private boolean hasWindowFocus(ActivityScenario<?> scenario) {
        final boolean[] focused = {false};
        scenario.onActivity(activity -> focused[0] = activity.hasWindowFocus());
        return focused[0];
    }

    private boolean isFocused(ActivityScenario<?> scenario, int id) {
        final boolean[] focused = {false};
        scenario.onActivity(activity -> focused[0] = activity.findViewById(id).isFocused());
        return focused[0];
    }

    private boolean isImeVisible(ActivityScenario<?> scenario) {
        final boolean[] visible = {false};
        scenario.onActivity(activity -> {
            View root = activity.getWindow().getDecorView();
            WindowInsets insets = root.getRootWindowInsets();
            if (insets != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    visible[0] = insets.isVisible(WindowInsets.Type.ime());
                } else {
                    visible[0] = insets.getSystemWindowInsetBottom()
                            > root.getPaddingBottom();
                }
            }
        });
        return visible[0];
    }

    @Test
    @QaCase("QA-UI-17")
    public void qa_ui_17_edgeToEdgeTransparentBarsAndInsets() {
        for (boolean night : new boolean[]{false, true}) {
            useNightMode(night ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_NO);
            try (ActivityScenario<MainActivity> main = launchMainWithRussian()) {
                main.onActivity(activity -> {
                    assertEquals(Color.TRANSPARENT,
                            activity.getWindow().getStatusBarColor());
                    assertEquals(Color.TRANSPARENT,
                            activity.getWindow().getNavigationBarColor());
                    View root = activity.findViewById(R.id.root);
                    WindowInsets insets = root.getRootWindowInsets();
                    assertNotNull(insets);
                    android.graphics.Insets bars = insets.getInsets(
                            WindowInsets.Type.systemBars()
                                    | WindowInsets.Type.displayCutout());
                    assertTrue("root avoids status bar", root.getPaddingTop() >= bars.top);
                    View nav = activity.findViewById(R.id.bottomNav);
                    assertTrue("bottom nav above gesture bar",
                            nav.getPaddingBottom() >= bars.bottom);
                });
            }
            try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
                settings.onActivity(activity -> {
                    View root = activity.findViewById(R.id.root);
                    WindowInsets insets = root.getRootWindowInsets();
                    assertNotNull(insets);
                    android.graphics.Insets bars = insets.getInsets(
                            WindowInsets.Type.systemBars()
                                    | WindowInsets.Type.displayCutout());
                    assertTrue(root.getPaddingBottom() >= bars.bottom);
                    assertTrue(root.getPaddingTop() >= bars.top);
                });
            }
            try (ActivityScenario<EntryActivity> entry =
                     launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
                entry.onActivity(activity -> {
                    View root = activity.findViewById(R.id.root);
                    WindowInsets insets = root.getRootWindowInsets();
                    assertNotNull(insets);
                    android.graphics.Insets bars = insets.getInsets(
                            WindowInsets.Type.systemBars()
                                    | WindowInsets.Type.displayCutout());
                    View save = activity.findViewById(R.id.saveButton);
                    int[] loc = new int[2];
                    save.getLocationOnScreen(loc);
                    int screenHeight = activity.getResources()
                            .getDisplayMetrics().heightPixels;
                    assertTrue("save button above gesture bar",
                            loc[1] + save.getHeight() <= screenHeight - bars.bottom + 1);
                });
            }
        }
    }

    @Test
    @QaCase("QA-UI-18")
    public void qa_ui_18_timeZoneSheetAndFieldsPopoverProperties() {
        try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.timeZoneList));
            waitForView(allOf(withId(R.id.cityName),
                    withText(R.string.tz_city_almaty), isDisplayed()));
            onView(withId(R.id.timeZoneList)).check((view, e) -> {
                if (e != null) {
                    throw e;
                }
                RecyclerView list = (RecyclerView) view;
                assertEquals(40, list.getAdapter().getItemCount());
                assertTrue(list.getChildCount() <= 8);
                assertTrue(list.canScrollVertically(1));
            });
            assertDisplayedId(R.id.searchInput);
            assertDisplayedId(R.id.cancelButton);
            onView(withId(R.id.searchInput)).perform(replaceText("NoSuchCity"),
                    closeSoftKeyboard());
            waitForView(withText(R.string.time_zone_no_results));
            onView(withId(R.id.searchInput)).perform(replaceText(""));
            waitForView(allOf(withId(R.id.cityName),
                    withText(R.string.tz_city_almaty), isDisplayed()));
            clickId(R.id.cancelButton);
            waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
        }

        long id = insertEntry(System.currentTimeMillis() - 60_000L, 5.0,
                null, null, null, "Комментарий");
        try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
            waitForView(withId(R.id.recordsList));
            waitForView(withText("5"));
            clickId(R.id.fieldsButton);
            waitForView(withId(R.id.switchSugar));
            records.onActivity(activity -> assertEquals(View.VISIBLE,
                    activity.findViewById(R.id.fieldsScrim).getVisibility()));
            clickId(R.id.switchSugar);
            clickId(R.id.switchFood);
            clickId(R.id.switchInsulinShort);
            clickId(R.id.switchInsulinLong);
            waitUntil("comment is last enabled", () -> {
                boolean[] f = repo().getRecordsListFields();
                return !f[0] && !f[1] && !f[2] && !f[3] && f[4];
            });
            String hint = appContext().getString(R.string.records_fields_min_one);
            List<String> toastEvents = new java.util.concurrent.CopyOnWriteArrayList<>();
            android.app.UiAutomation automation = instrumentation().getUiAutomation();
            automation.setOnAccessibilityEventListener(event -> {
                if (event.getEventType()
                        == android.view.accessibility.AccessibilityEvent
                        .TYPE_NOTIFICATION_STATE_CHANGED) {
                    for (CharSequence text : event.getText()) {
                        toastEvents.add(text.toString());
                    }
                }
            });
            try {
                clickId(R.id.switchComment);
                waitUntil("hint toast shown: " + toastEvents, 3000L, () -> {
                    for (String text : toastEvents) {
                        if (text.contains(hint)) {
                            return true;
                        }
                    }
                    return false;
                });
            } finally {
                automation.setOnAccessibilityEventListener(null);
            }
            onView(withId(R.id.switchComment)).check(matches(isChecked()));
            pressBack();
            waitForViewGone(withId(R.id.fieldsPopoverLayer), TIMEOUT_MS);
        }

        // Small window forces popover content to scroll.
        shell("wm size 720x640");
        try {
            try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
                waitForView(withId(R.id.recordsList));
                waitForView(withId(R.id.recordCard));
                clickId(R.id.fieldsButton);
                waitForView(withId(R.id.fieldsPopoverScroll));
                onView(withId(R.id.fieldsPopoverScroll)).check((view, e) -> {
                    if (e != null) {
                        throw e;
                    }
                    View scroll = (View) view;
                    assertTrue("popover scrollable when height is insufficient",
                            scroll.canScrollVertically(1));
                });
            }
        } finally {
            shell("wm size reset");
        }
    }

    private boolean sameRenderedDrawable(Drawable a, Drawable b) {
        int wa = Math.max(1, a.getIntrinsicWidth());
        int ha = Math.max(1, a.getIntrinsicHeight());
        int wb = Math.max(1, b.getIntrinsicWidth());
        int hb = Math.max(1, b.getIntrinsicHeight());
        if (wa != wb || ha != hb) {
            return false;
        }
        android.graphics.Bitmap ba = android.graphics.Bitmap.createBitmap(
                wa, ha, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Bitmap bb = android.graphics.Bitmap.createBitmap(
                wa, ha, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas ca = new android.graphics.Canvas(ba);
        android.graphics.Canvas cb = new android.graphics.Canvas(bb);
        a.setBounds(0, 0, wa, ha);
        b.setBounds(0, 0, wa, ha);
        a.draw(ca);
        b.draw(cb);
        boolean same = ba.sameAs(bb);
        ba.recycle();
        bb.recycle();
        return same;
    }
}
