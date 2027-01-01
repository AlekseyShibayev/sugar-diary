/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  android.app.Activity
 *  android.app.UiAutomation
 *  android.content.Context
 *  android.content.res.ColorStateList
 *  android.content.res.Configuration
 *  android.graphics.Bitmap
 *  android.graphics.Bitmap$Config
 *  android.graphics.Canvas
 *  android.graphics.Color
 *  android.graphics.Insets
 *  android.graphics.drawable.ColorDrawable
 *  android.graphics.drawable.Drawable
 *  android.os.Build$VERSION
 *  android.text.Spanned
 *  android.text.style.ImageSpan
 *  android.util.StateSet
 *  android.view.View
 *  android.view.ViewGroup
 *  android.view.WindowInsets
 *  android.view.WindowInsets$Type
 *  android.view.accessibility.AccessibilityNodeInfo
 *  android.widget.DatePicker
 *  android.widget.EditText
 *  android.widget.ImageView
 *  android.widget.TextView
 *  androidx.core.content.ContextCompat
 *  androidx.core.graphics.ColorUtils
 *  androidx.core.view.ViewCompat
 *  androidx.core.view.accessibility.AccessibilityNodeInfoCompat
 *  androidx.lifecycle.Lifecycle$State
 *  androidx.recyclerview.widget.RecyclerView
 *  androidx.recyclerview.widget.RecyclerView$ViewHolder
 *  androidx.test.core.app.ActivityScenario
 *  androidx.test.espresso.Espresso
 *  androidx.test.espresso.ViewAction
 *  androidx.test.espresso.action.ViewActions
 *  androidx.test.espresso.assertion.ViewAssertions
 *  androidx.test.espresso.contrib.RecyclerViewActions
 *  androidx.test.espresso.matcher.ViewMatchers
 *  androidx.test.ext.junit.runners.AndroidJUnit4
 *  com.google.android.material.button.MaterialButton
 *  com.google.android.material.card.MaterialCardView
 *  com.google.android.material.textfield.TextInputLayout
 *  org.hamcrest.Matcher
 *  org.hamcrest.Matchers
 *  org.junit.Assert
 *  org.junit.Test
 *  org.junit.runner.RunWith
 *  ru.sugardiary.app.EntryActivity
 *  ru.sugardiary.app.EntryRecord
 *  ru.sugardiary.app.LanguageActivity
 *  ru.sugardiary.app.MainActivity
 *  ru.sugardiary.app.R$color
 *  ru.sugardiary.app.R$dimen
 *  ru.sugardiary.app.R$drawable
 *  ru.sugardiary.app.R$id
 *  ru.sugardiary.app.R$string
 *  ru.sugardiary.app.RecordsActivity
 *  ru.sugardiary.app.SettingsActivity
 */
package ru.sugardiary.app.qa;

import android.app.Activity;
import android.app.UiAutomation;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.util.StateSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.CompoundButton;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.ViewActions;
import androidx.test.espresso.assertion.ViewAssertions;
import androidx.test.espresso.contrib.RecyclerViewActions;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputLayout;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.hamcrest.Matcher;
import org.hamcrest.Matchers;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import ru.sugardiary.app.EntryActivity;
import ru.sugardiary.app.EntryRecord;
import ru.sugardiary.app.LanguageActivity;
import ru.sugardiary.app.MainActivity;
import ru.sugardiary.app.R;
import ru.sugardiary.app.RecordsActivity;
import ru.sugardiary.app.SettingsActivity;
import ru.sugardiary.app.qa.QaCase;
import ru.sugardiary.app.qa.QaTestBase;

@RunWith(value=AndroidJUnit4.class)
public class UiAccessibilityTest
extends QaTestBase {
    private Context nightContext(boolean night) {
        Configuration config = new Configuration(this.appContext().getResources().getConfiguration());
        config.uiMode = config.uiMode & 0xFFFFFFCF | (night ? 32 : 16);
        return this.appContext().createConfigurationContext(config);
    }

    private static int argb(int color2) {
        return Color.argb((int)255, (int)Color.red((int)color2), (int)Color.green((int)color2), (int)Color.blue((int)color2));
    }

    private static boolean isDark(int color2) {
        return ColorUtils.calculateLuminance((int)color2) < 0.2;
    }

    private void waitForFontScale(float expected) {
        this.waitUntil("font scale " + expected, 5000L, () -> Math.abs(this.appContext().getResources().getConfiguration().fontScale - expected) < 0.05f);
    }

    private void assertNoCyrillicInActiveWindow(String ... allowed) {
        this.waitUntil("active window exists", () -> this.instrumentation().getUiAutomation().getRootInActiveWindow() != null);
        AccessibilityNodeInfo root = this.instrumentation().getUiAutomation().getRootInActiveWindow();
        ArrayList<String> texts = new ArrayList<String>();
        this.collectTexts(root, texts);
        HashSet<String> allowedSet = new HashSet<String>();
        for (String value : allowed) {
            allowedSet.add(value);
        }
        for (String text : texts) {
            if (text.matches(".*[\u0410-\u042f\u0430-\u044f\u0401\u0451].*") && !allowedSet.contains(text)) {
                throw new AssertionError((Object)("Cyrillic text in English UI: '" + text + "'"));
            }
        }
    }

    private void collectTexts(AccessibilityNodeInfo node, List<String> out) {
        CharSequence desc;
        if (node == null) {
            return;
        }
        CharSequence text = node.getText();
        if (text != null) {
            out.add(text.toString());
        }
        if ((desc = node.getContentDescription()) != null) {
            out.add(desc.toString());
        }
        for (int i = 0; i < node.getChildCount(); ++i) {
            this.collectTexts(node.getChild(i), out);
        }
    }

    private void collectVisibleTextViews(View view, List<TextView> out) {
        if (!view.isShown()) {
            return;
        }
        if (view instanceof TextView) {
            out.add((TextView)view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); ++i) {
                this.collectVisibleTextViews(group.getChildAt(i), out);
            }
        }
    }

    private void collectAllTextViews(View view, List<TextView> out) {
        if (view instanceof TextView) {
            out.add((TextView)view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); ++i) {
                this.collectAllTextViews(group.getChildAt(i), out);
            }
        }
    }

    private void assertMinTextSize(Activity activity) {
        ArrayList<TextView> views = new ArrayList<TextView>();
        this.collectVisibleTextViews(activity.getWindow().getDecorView(), views);
        float scaledDensity = activity.getResources().getDisplayMetrics().scaledDensity;
        for (TextView view : views) {
            if (view.getText() == null || view.getText().length() == 0) continue;
            float sp = view.getTextSize() / scaledDensity;
            Assert.assertTrue((String)("text smaller than 12sp: '" + view.getText() + "' = " + sp),
                    view.getTextSize() >= 12.0f * scaledDensity - 1.0f);
        }
    }

    private static void assertTextSizeSp(Context context, TextView view, float expectedSp) {
        float scaledDensity = context.getResources().getDisplayMetrics().scaledDensity;
        float expectedPx = expectedSp * scaledDensity;
        float actualPx = view.getTextSize();
        float tolerancePx = 0.5f * scaledDensity + 0.5f;
        Assert.assertTrue(
                "text size " + actualPx + "px (" + (actualPx / scaledDensity)
                        + "sp), expected " + expectedSp + "sp (~" + expectedPx + "px)",
                Math.abs(actualPx - expectedPx) <= tolerancePx);
    }

    @Test
    @QaCase(value="QA-UI-01")
    public void qa_ui_01_darkThemeScreensHaveDarkRoles() {
        this.useNightMode(2);
        Context dark = this.nightContext(true);
        Assert.assertTrue((String)"dark surface role", (boolean)UiAccessibilityTest.isDark(dark.getColor(R.color.color_surface)));
        Assert.assertTrue((String)"dark surfaceContainer", (boolean)UiAccessibilityTest.isDark(dark.getColor(R.color.color_surface_container)));
        Assert.assertTrue((String)"dark surfaceContainerHigh", (boolean)UiAccessibilityTest.isDark(dark.getColor(R.color.color_surface_container_high)));
        Assert.assertTrue((String)"dark surfaceContainerLowest", (boolean)UiAccessibilityTest.isDark(dark.getColor(R.color.color_surface_container_lowest)));
        this.seedCyrillicFreeData();
        try (ActivityScenario<MainActivity> main = this.launchMainWithRussian();){
            this.assertDisplayedId(R.id.quickSugar);
            main.onActivity(activity -> {
                ColorDrawable rootBg = (ColorDrawable)activity.findViewById(R.id.root).getBackground();
                Assert.assertNotNull((Object)rootBg);
                Assert.assertTrue((String)"main root dark", (boolean)UiAccessibilityTest.isDark(rootBg.getColor()));
                MaterialCardView card = (MaterialCardView)activity.findViewById(R.id.quickSugar);
                Assert.assertTrue((String)"main card dark", (boolean)UiAccessibilityTest.isDark(card.getCardBackgroundColor().getDefaultColor()));
            });
            this.clickId(R.id.navRecords);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.recordsList));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"6,8"));
            this.clickId(R.id.fieldsButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.switchSugar));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.fieldsPopoverLayer), 10000L);
            this.clickHeaderId(R.id.backButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
            this.clickId(R.id.navSettings);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.languageCard));
            this.clickId(R.id.languageCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.rowRussian));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.rowRussian), 10000L);
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
            this.clickHeaderId(R.id.backButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
            this.clickId(R.id.quickSugar);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.sugarBlock));
            this.clickIdScrolled(R.id.addAllButton);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.commentInput)).perform(new ViewAction[]{ViewActions.scrollTo()});
            this.assertDisplayedId(R.id.commentInput);
            this.WaitNoop();
        }
    }

    private void WaitNoop() {
        this.instrumentation().waitForIdleSync();
    }

    private void seedCyrillicFreeData() {
        this.insertEntry(System.currentTimeMillis() - 60000L, 6.8, 40.0, null, null, "note");
    }

    @Test
    @QaCase(value="QA-UI-02")
    public void qa_ui_02_semanticIndicatorColorsInDarkAndLight() {
        Context dark = this.nightContext(true);
        Assert.assertEquals((long)-8398644L, (long)dark.getColor(R.color.sugar_fg));
        Assert.assertEquals((long)-15384774L, (long)dark.getColor(R.color.sugar_bg));
        Assert.assertEquals((long)-998546L, (long)dark.getColor(R.color.food_fg));
        Assert.assertEquals((long)-12242161L, (long)dark.getColor(R.color.food_bg));
        Assert.assertEquals((long)-6304790L, (long)dark.getColor(R.color.insulin_fg));
        Assert.assertEquals((long)-14993845L, (long)dark.getColor(R.color.insulin_bg));
        Assert.assertEquals((long)-16756919L, (long)dark.getColor(R.color.color_secondary_container));
        Context light = this.nightContext(false);
        Assert.assertEquals((long)-3281431L, (long)light.getColor(R.color.color_secondary_container));
        Assert.assertEquals((long)-16750244L, (long)light.getColor(R.color.sugar_fg));
        Assert.assertEquals((long)-2493714L, (long)light.getColor(R.color.sugar_bg));
        Assert.assertEquals((long)-7710208L, (long)light.getColor(R.color.food_fg));
        Assert.assertEquals((long)-266023L, (long)light.getColor(R.color.food_bg));
        Assert.assertEquals((long)-14393467L, (long)light.getColor(R.color.insulin_fg));
        Assert.assertEquals((long)-1838856L, (long)light.getColor(R.color.insulin_bg));
        try (ActivityScenario<MainActivity> main = this.launchMainWithRussian();){
            main.onActivity(activity -> {
                MaterialCardView card = (MaterialCardView)activity.findViewById(R.id.quickSugar);
                int cardColor = card.getCardBackgroundColor().getDefaultColor();
                Assert.assertFalse((String)"screen/card is not filled with sugar_bg", (cardColor == activity.getColor(R.color.sugar_bg) ? 1 : 0) != 0);
                ColorDrawable bg = (ColorDrawable)activity.findViewById(R.id.root).getBackground();
                Assert.assertNotNull((Object)bg);
                Assert.assertFalse((bg.getColor() == activity.getColor(R.color.sugar_bg) ? 1 : 0) != 0);
            });
        }
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            settings.onActivity(activity -> {
                int secondaryContainer =
                        activity.getColor(R.color.color_secondary_container);
                int[] tileIds = new int[]{
                        R.id.languageFlag, R.id.downloadIcon,
                        R.id.uploadIcon, R.id.reportBugIcon
                };
                for (int tileId : tileIds) {
                    View tile = activity.findViewById(tileId);
                    Assert.assertNotNull("settings tile", tile);
                    Drawable background = tile.getBackground();
                    Assert.assertTrue("settings tile shape",
                            background instanceof GradientDrawable);
                    ColorStateList fill = ((GradientDrawable) background).getColor();
                    Assert.assertNotNull("settings tile fill", fill);
                    Assert.assertEquals("settings tile secondaryContainer",
                            secondaryContainer, fill.getDefaultColor());
                }
            });
        }
    }

    @Test
    @QaCase(value="QA-UI-03")
    public void qa_ui_03_saveButtonColorsContrastAndSinglePrimaryButton() {
        for (boolean night : new boolean[]{false, true}) {
            Context ctx = this.nightContext(night);
            int primary = ctx.getColor(R.color.color_primary);
            int onPrimary = ctx.getColor(R.color.color_on_primary);
            int surface = ctx.getColor(R.color.color_surface);
            int onSurfaceVariant = ctx.getColor(R.color.color_on_surface_variant);
            int outline = ctx.getColor(R.color.color_outline);
            if (night) {
                Assert.assertEquals((long)-11684180L, (long)primary);
                Assert.assertEquals((long)-16764114L, (long)onPrimary);
            } else {
                Assert.assertEquals((long)-16750244L, (long)primary);
                Assert.assertEquals((long)-1L, (long)onPrimary);
            }
            Assert.assertTrue((String)"primary button contrast >=4.5", (ColorUtils.calculateContrast((int)onPrimary, (int)primary) >= 4.5 ? 1 : 0) != 0);
            Assert.assertTrue((String)"field stroke/outline contrast >=3", (ColorUtils.calculateContrast((int)outline, (int)surface) >= 3.0 ? 1 : 0) != 0);
            Assert.assertTrue((String)"focused field primary contrast >=3", (ColorUtils.calculateContrast((int)primary, (int)surface) >= 3.0 ? 1 : 0) != 0);
            Assert.assertTrue((String)"secondary text contrast >=4.5", (ColorUtils.calculateContrast((int)onSurfaceVariant, (int)surface) >= 4.5 ? 1 : 0) != 0);
        }
        for (boolean night : new boolean[]{false, true}) {
            this.useNightMode(night ? 2 : 1);
            try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
                this.instrumentation().waitForIdleSync();
                scenario.onActivity(activity -> {
                    View save = activity.findViewById(R.id.saveButton);
                    Assert.assertNotNull((Object)save);
                    Assert.assertTrue((boolean)(save instanceof ImageButton));
                    Assert.assertTrue((boolean)save.isEnabled());
                    Assert.assertEquals((Object)"\u0421\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u044c",
                            (Object)save.getContentDescription().toString());
                    ColorStateList tint = ((ImageButton)save).getImageTintList();
                    Assert.assertNotNull((Object)tint);
                    Assert.assertEquals((long)activity.getColor(R.color.color_primary),
                            (long)tint.getDefaultColor());
                    View delete = activity.findViewById(R.id.deleteButton);
                    Assert.assertEquals((long)8L, (long)delete.getVisibility());
                });
            }
        }
    }

    private int countVisiblePrimaryButtons(Activity activity, int primaryColor) {
        int[] count = new int[]{0};
        this.traverse(activity.getWindow().getDecorView(), view -> {
            MaterialButton button;
            ColorStateList tint;
            if (view.isShown() && view instanceof MaterialButton && (tint = (button = (MaterialButton)view).getBackgroundTintList()) != null && tint.getDefaultColor() == primaryColor) {
                count[0] = count[0] + 1;
            }
        });
        return count[0];
    }

    private void traverse(View view, Consumer<View> visitor) {
        visitor.accept(view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); ++i) {
                this.traverse(group.getChildAt(i), visitor);
            }
        }
    }

    @Test
    @QaCase(value="QA-UI-04")
    public void qa_ui_04_allErrorStatesIconsAndSingleFixPrioritizedOverFocus() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
            this.clickIdScrolled(R.id.addAllButton);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"0"), ViewActions.closeSoftKeyboard()});
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.carbsInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"1000"), ViewActions.closeSoftKeyboard()});
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.insulinShortInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"0"), ViewActions.closeSoftKeyboard()});
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.insulinShortInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"101"), ViewActions.closeSoftKeyboard()});
            this.clickId(R.id.saveButton);
            scenario.onActivity(activity -> {
                int[] layouts = new int[]{R.id.sugarInputLayout, R.id.carbsInputLayout, R.id.insulinShortLayout};
                int[] inputs = new int[]{R.id.sugarInput, R.id.carbsInput, R.id.insulinShortInput};
                for (int i = 0; i < layouts.length; ++i) {
                    TextInputLayout layout = (TextInputLayout)activity.findViewById(layouts[i]);
                    Assert.assertNotNull((Object)layout.getError());
                    Assert.assertNull("built-in error icon disabled",
                            layout.getErrorIconDrawable());
                    Assert.assertTrue((String)"error text is spannable", (boolean)(layout.getError() instanceof Spanned));
                    Spanned error = (Spanned)layout.getError();
                    Assert.assertTrue((String)"error icon span present", (((ImageSpan[])error.getSpans(0, error.length(), ImageSpan.class)).length > 0 ? 1 : 0) != 0);
                    TextView errorView = layout.findViewById(
                            com.google.android.material.R.id.textinput_error);
                    Assert.assertNotNull("error view", errorView);
                    Assert.assertEquals("error text is not bold",
                            0, errorView.getTypeface().getStyle()
                                    & android.graphics.Typeface.BOLD);
                    TextView input = (TextView)activity.findViewById(inputs[i]);
                    Assert.assertEquals((Object)layout.getError().toString().trim(), input.getStateDescription() == null ? null : input.getStateDescription().toString());
                }
                TextView sugar = (TextView)activity.findViewById(R.id.sugarInput);
                Assert.assertTrue((String)"first invalid field receives focus", (boolean)sugar.isFocused());
            });
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"6,8"), ViewActions.closeSoftKeyboard()});
            scenario.onActivity(activity -> {
                Assert.assertNull((Object)((TextInputLayout)activity.findViewById(R.id.sugarInputLayout)).getError());
                Assert.assertNotNull((Object)((TextInputLayout)activity.findViewById(R.id.carbsInputLayout)).getError());
                Assert.assertNotNull((Object)((TextInputLayout)activity.findViewById(R.id.insulinShortLayout)).getError());
            });
        }
    }

    @Test
    @QaCase(value="QA-UI-05")
    public void qa_ui_05_emptyFieldPlaceholderSuffixAndFocusedStrokeWidth() {
        float density = this.appContext().getResources().getDisplayMetrics().density;
        int focusedWidth = this.appContext().getResources().getDimensionPixelSize(R.dimen.field_stroke_width_focused);
        int normalWidth = this.appContext().getResources().getDimensionPixelSize(R.dimen.field_stroke_width);
        int errorWidth = this.appContext().getResources().getDimensionPixelSize(R.dimen.field_stroke_width_error);
        Assert.assertEquals((long)Math.round(1.5f * density), (long)focusedWidth);
        Assert.assertEquals((long)Math.round(1.0f * density), (long)normalWidth);
        Assert.assertEquals((long)Math.round(1.5f * density), (long)errorWidth);
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
            this.clickIdScrolled(R.id.addAllButton);
            scenario.onActivity(activity -> {
                int[] inputs;
                for (int id2 : inputs = new int[]{R.id.sugarInput, R.id.carbsInput, R.id.insulinShortInput, R.id.insulinLongInput}) {
                    EditText input = (EditText)activity.findViewById(id2);
                    Assert.assertEquals((long)1L, (long)input.getMaxLines());
                    Assert.assertEquals((Object)"\u2014", input.getHint() == null ? null : input.getHint().toString());
                }
                TextInputLayout sugarLayout = (TextInputLayout)activity.findViewById(R.id.sugarInputLayout);
                Assert.assertEquals((Object)"\u043c\u043c\u043e\u043b\u044c/\u043b", (Object)sugarLayout.getSuffixText().toString());
                TextInputLayout foodLayout = (TextInputLayout)activity.findViewById(R.id.carbsInputLayout);
                Assert.assertEquals((Object)"\u0443\u0433\u043b\u0435\u0432\u043e\u0434\u044b, \u0433", (Object)foodLayout.getSuffixText().toString());
            });
            this.clickId(R.id.sugarInput);
            scenario.onActivity(activity -> Assert.assertTrue((boolean)activity.findViewById(R.id.sugarInput).hasFocus()));
        }
    }

    @Test
    @QaCase(value="QA-UI-06")
    public void qa_ui_06_touchTargetsRowsAndCornerRadii() {
        float density = this.appContext().getResources().getDisplayMetrics().density;
        int touch = this.appContext().getResources().getDimensionPixelSize(R.dimen.touch_target);
        int row = this.appContext().getResources().getDimensionPixelSize(R.dimen.row_list);
        Assert.assertEquals((long)Math.round(48.0f * density), (long)touch);
        Assert.assertEquals((long)Math.round(56.0f * density), (long)row);
        Assert.assertEquals((long)Math.round(12.0f * density), (long)this.appContext().getResources().getDimensionPixelSize(R.dimen.corner_interactive));
        Assert.assertEquals((long)Math.round(16.0f * density), (long)this.appContext().getResources().getDimensionPixelSize(R.dimen.corner_card));
        Assert.assertEquals((long)Math.round(24.0f * density), (long)this.appContext().getResources().getDimensionPixelSize(R.dimen.corner_sheet));
        Assert.assertEquals((long)Math.round(20.0f * density), (long)this.appContext().getResources().getDimensionPixelSize(R.dimen.corner_popover));
        for (int forbiddenDp : new int[]{14, 18, 28}) {
            int[] dims;
            int forbidden = Math.round((float)forbiddenDp * density);
            for (int dim : dims = new int[]{R.dimen.corner_interactive, R.dimen.corner_card, R.dimen.corner_sheet, R.dimen.corner_popover, R.dimen.corner_pill, R.dimen.corner_empty_tile}) {
                Assert.assertFalse((String)("forbidden radius " + forbiddenDp), (this.appContext().getResources().getDimensionPixelSize(dim) == forbidden ? 1 : 0) != 0);
            }
        }
        try (ActivityScenario<MainActivity> main = this.launchMainWithRussian();){
            main.onActivity(activity -> this.assertTouch(activity, R.id.navDiary, touch));
        }
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            settings.onActivity(activity -> {
                this.assertTouch(activity, R.id.backButton, touch);
                this.assertMinHeight(activity, R.id.languageCard, row);
                this.assertMinHeight(activity, R.id.timeZoneCard, row);
                this.assertMinHeight(activity, R.id.discardConfirmRow, row);
                View orderRow = findRowWithSwitchByTitle(activity, "Порядок записей");
                Assert.assertNotNull("records order row", orderRow);
                Assert.assertTrue("records order row >= row",
                        orderRow.getHeight() >= row);
                CompoundButton orderSwitch = findSwitchByTitle(activity,
                        "Порядок записей");
                Assert.assertNotNull("records order switch", orderSwitch);
                Assert.assertTrue("records order switch touch width",
                        orderSwitch.getWidth() >= touch);
                Assert.assertTrue("records order switch touch height",
                        orderSwitch.getHeight() >= touch);
            });
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.timeZoneList));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.timeZoneList)).check((view, e) -> {
                if (e != null) {
                    throw e;
                }
                RecyclerView list = (RecyclerView)view;
                for (int i = 0; i < list.getChildCount(); ++i) {
                    Assert.assertTrue((String)"timezone row >= 48dp", (list.getChildAt(i).getHeight() >= touch ? 1 : 0) != 0);
                }
            });
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
        }
        try (ActivityScenario<RecordsActivity> records = this.launchRecords("ru");){
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.records_empty_title));
            records.onActivity(activity -> {
                this.assertTouch(activity, R.id.backButton, touch);
                this.assertTouch(activity, R.id.emptyAddButton, touch);
            });
        }
        try (ActivityScenario<EntryActivity> entry = this.launchNewEntry("ru", "sugar");){
            entry.onActivity(activity -> {
                this.assertTouch(activity, R.id.closeButton, touch);
                this.assertTouch(activity, R.id.saveButton, touch);
            });
        }
    }

    private void assertTouch(Activity activity, int id2, int minPx) {
        View view = activity.findViewById(id2);
        Assert.assertNotNull((String)("view " + id2), (Object)view);
        Assert.assertTrue((String)("width " + id2), view.getWidth() >= minPx);
        Assert.assertTrue((String)("height " + id2), view.getHeight() >= minPx);
    }

    private void assertMinHeight(Activity activity, int id2, int minPx) {
        View view = activity.findViewById(id2);
        Assert.assertNotNull((Object)view);
        Assert.assertTrue((String)("height >= row " + id2), (view.getHeight() >= minPx ? 1 : 0) != 0);
    }

    @Test
    @QaCase(value="QA-UI-07")
    public void qa_ui_07_typographyAcrossScreensAndSheets() {
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            settings.onActivity(activity -> {
                this.assertMinTextSize(activity);
                TextView title = (TextView)activity.findViewById(R.id.titleText);
                assertTextSizeSp(activity, title, 22.0f);
                Assert.assertEquals((long)1L, (long)(title.getTypeface().getStyle() & 1));
                TextView caption = this.findByText(activity, activity.getString(R.string.language_interface));
                Assert.assertNotNull((Object)caption);
                assertTextSizeSp(activity, caption, 13.0f);
                CharSequence captionRaw = caption.getText();
                CharSequence captionRendered = caption.getTransformationMethod() == null ? captionRaw : caption.getTransformationMethod().getTransformation(captionRaw, (View)caption);
                String captionUpper = captionRaw.toString().toUpperCase(new Locale("ru"));
                Assert.assertTrue((String)("caption uppercase rendered='" + captionRendered + "'"), (boolean)captionRendered.toString().equals(captionUpper));
                Assert.assertEquals((long)activity.getColor(R.color.color_primary), (long)caption.getCurrentTextColor());
            });
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.downloadCard)).perform(new ViewAction[]{ViewActions.scrollTo()});
            this.instrumentation().waitForIdleSync();
            settings.onActivity(this::assertMinTextSize);
        }
        try (ActivityScenario<EntryActivity> entry = this.launchNewEntry("ru", "sugar");){
            entry.onActivity(activity -> {
                this.assertMinTextSize(activity);
                EditText sugar = (EditText)activity.findViewById(R.id.sugarInput);
                assertTextSizeSp(activity, sugar, 18.0f);
                Assert.assertEquals((long)1L, (long)(sugar.getTypeface().getStyle() & 1));
            });
            this.clickIdScrolled(R.id.addIndicatorButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.sheetTitle));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).check(ViewAssertions.doesNotExist());
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sheetTitle)).check((view, e) -> {
                if (e == null) {
                    TextView tv = (TextView)view;
                    assertTextSizeSp(this.appContext(), tv, 16.0f);
                }
            });
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.optFood), 10000L);
        }
        try (ActivityScenario<RecordsActivity> records = this.launchRecords("ru");){
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.records_empty_title));
            records.onActivity(this::assertMinTextSize);
            this.clickId(R.id.emptyAddButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.optFood));
            this.pressBack();
        }
    }

    private TextView findByText(Activity activity, String text) {
        TextView[] found = new TextView[]{null};
        this.traverse(activity.getWindow().getDecorView(), view -> {
            if (found[0] == null && view instanceof TextView && text.equalsIgnoreCase(((TextView)view).getText().toString())) {
                found[0] = (TextView)view;
            }
        });
        return found[0];
    }

    @Test
    @QaCase(value="QA-UI-08")
    public void qa_ui_08_englishUiHasNoRussianStrings() {
        try (ActivityScenario<LanguageActivity> picker = this.launch(LanguageActivity.class);){
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.buttonRussian));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"\u0420\u0443\u0441\u0441\u043a\u0438\u0439"));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"English"));
        }
        this.prepareLanguage("en");
        try (ActivityScenario<MainActivity> main = this.launch(MainActivity.class);){
            this.assertNoCyrillicInActiveWindow(new String[0]);
            this.clickId(R.id.navSettings);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.languageCard));
            this.assertNoCyrillicInActiveWindow(new String[0]);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.downloadCard)).perform(new ViewAction[]{ViewActions.scrollTo()});
            this.instrumentation().waitForIdleSync();
            this.assertNoCyrillicInActiveWindow(new String[0]);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.timeZoneCard)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"Atlantis"), ViewActions.closeSoftKeyboard()});
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"Nothing found"));
            this.assertNoCyrillicInActiveWindow(new String[0]);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"")});
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"Almaty"));
            this.assertNoCyrillicInActiveWindow(new String[0]);
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
            this.assertNoCyrillicInActiveWindow(new String[0]);
        }
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 6.8, 40.0, null, null, "note");
        try (ActivityScenario<EntryActivity> entry = this.launchNewEntry("en", "sugar");){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"40"), ViewActions.closeSoftKeyboard()});
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.addIndicatorButton)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.optFood));
            this.assertNoCyrillicInActiveWindow(new String[0]);
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.optFood), 10000L);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.addAllButton)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.click()});
            this.clickId(R.id.saveButton);
            this.assertNoCyrillicInActiveWindow(new String[0]);
        }
        try (ActivityScenario<EntryActivity> edit = this.launchEditEntry("en", id2);){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"7,1"), ViewActions.closeSoftKeyboard()});
            this.waitUntil("ime hidden before back", () -> !this.isImeVisible(edit));
            this.waitUntil("edit window focused", () -> this.hasWindowFocus(edit));
            this.pressBack();
            Assert.assertTrue("discard dialog shown",
                    this.device().wait(Until.hasObject(By.text("Close without saving?")), 5000L));
            this.assertNoCyrillicInActiveWindow(new String[0]);
            UiObject2 cancel = this.device().findObject(By.text("Cancel"));
            Assert.assertNotNull(cancel);
            cancel.click();
            Assert.assertTrue("discard dialog dismissed",
                    this.device().wait(Until.gone(By.text("Close without saving?")), 5000L));
        }
        try (ActivityScenario<RecordsActivity> records = this.launchRecords("en");){
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"6.8"));
            this.assertNoCyrillicInActiveWindow(new String[0]);
            this.clickId(R.id.fieldsButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.switchSugar));
            this.assertNoCyrillicInActiveWindow(new String[0]);
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.fieldsPopoverLayer), 10000L);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{RecyclerViewActions.actionOnItemAtPosition((int)0, (ViewAction)ViewActions.click())});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.deleteButton));
            this.clickId(R.id.deleteButton);
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"Delete record?"));
            this.assertNoCyrillicInActiveWindow(new String[0]);
            Espresso.onView((Matcher)ViewMatchers.withText((String)"Cancel")).perform(new ViewAction[]{ViewActions.click()});
            this.waitForViewGone((Matcher<View>)ViewMatchers.withText((String)"Delete record?"), 10000L);
        }
        this.repo().deleteEntry(id2);
        try (ActivityScenario<RecordsActivity> empty = this.launchRecords("en");){
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"No records yet"));
            this.assertNoCyrillicInActiveWindow(new String[0]);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Test
    @QaCase(value="QA-UI-09")
    public void qa_ui_09_numberTimeTodayPluralsAndBackupNameFormats() {
        try (ActivityScenario<EntryActivity> entry = this.launchNewEntry("ru", "sugar");){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"6.8"), ViewActions.closeSoftKeyboard()});
            this.waitUntil("save enabled", () -> this.isViewEnabled((ActivityScenario<? extends Activity>)entry, R.id.saveButton));
            this.clickId(R.id.saveButton);
        }
        EntryRecord first = (EntryRecord)this.repo().getAllEntries().get(0);
        Assert.assertEquals((double)6.8, (double)first.sugar, (double)1.0E-4);
        try (ActivityScenario<EntryActivity> edit = this.launchEditEntry("ru", first.id);){
            Assert.assertEquals((Object)"6,8", (Object)this.activityText(edit, R.id.sugarInput));
        }
        try (ActivityScenario<EntryActivity> entry = this.launchNewEntry("en", "sugar");){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"6.8"), ViewActions.closeSoftKeyboard()});
            this.waitUntil("save enabled", () -> this.isViewEnabled((ActivityScenario<? extends Activity>)entry, R.id.saveButton));
            this.clickId(R.id.saveButton);
        }
        List entries = this.repo().getAllEntries();
        EntryRecord enRecord = (EntryRecord)entries.get(0);
        Assert.assertEquals((double)6.8, (double)enRecord.sugar, (double)1.0E-4);
        try (ActivityScenario<EntryActivity> edit = this.launchEditEntry("en", enRecord.id);){
            Assert.assertEquals((Object)"6.8", (Object)this.activityText(edit, R.id.sugarInput));
        }
        ZoneId zone = ZoneId.of(this.repo().getTimeZoneId());
        long today = ZonedDateTime.now(zone).withHour(12).withMinute(0).withSecond(0).withNano(0).toInstant().toEpochMilli();
        long yesterday = today - 86400000L;
        this.insertEntry(today - 120000L, 5.0, null, null, null, null);
        this.insertEntry(yesterday, 5.5, null, null, null, null);
        try (ActivityScenario<RecordsActivity> recordsRu = this.launchRecords("ru")) {
            this.assertAnyTextContains(recordsRu, "\u0421\u0435\u0433\u043e\u0434\u043d\u044f \u00b7 ");
            this.assertAnyTextContains(recordsRu, "\u0412\u0447\u0435\u0440\u0430 \u00b7 ");
        }
        try (ActivityScenario<RecordsActivity> recordsEn = this.launchRecords("en")) {
            this.assertAnyTextContains(recordsEn, "Today \u00b7 ");
            this.assertAnyTextContains(recordsEn, "Yesterday \u00b7 ");
        }
        try (ActivityScenario<EntryActivity> e1 = this.launchNewEntry("en", "insulin");){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.insulinShortInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"1"), ViewActions.closeSoftKeyboard()});
            this.waitUntil("save enabled", () -> this.isViewEnabled((ActivityScenario<? extends Activity>)e1, R.id.saveButton));
            this.clickId(R.id.saveButton);
            this.waitUntil("saved", () -> this.repo().getAllEntries().size() >= 5);
        }
        try (ActivityScenario<EntryActivity> e2 = this.launchNewEntry("en", "insulin");){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.insulinShortInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"2"), ViewActions.closeSoftKeyboard()});
            this.waitUntil("save enabled", () -> this.isViewEnabled((ActivityScenario<? extends Activity>)e2, R.id.saveButton));
            this.clickId(R.id.saveButton);
            this.waitUntil("saved2", () -> this.repo().getAllEntries().size() >= 6);
        }
        this.assertCardDescriptionContains("ru", "1 \u0435\u0434.");
        this.assertCardDescriptionContains("ru", "2 \u0435\u0434.");
        this.assertCardDescriptionContains("en", "1 unit");
        this.assertCardDescriptionContains("en", "2 units");
        this.deleteBackupFiles();
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("en");){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.downloadCard)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.click()});
            this.waitUntil("backup created", () -> !this.downloadBackupNames().isEmpty());
            String name = this.downloadBackupNames().get(0);
            Assert.assertTrue((String)("backup name format: " + name), (boolean)name.matches("\\d{2}\\.\\d{2}\\.\\d{4}_\\d{2}\\.\\d{2}_sugar-diary-backup\\.zip"));
        }
        finally {
            this.deleteBackupFiles();
        }
    }

    private void assertAnyTextContains(ActivityScenario<? extends Activity> scenario, String expected) {
        this.waitUntil("text containing '" + expected + "'", () -> {
            boolean[] found = new boolean[]{false};
            scenario.onActivity(activity -> {
                ArrayList<TextView> views = new ArrayList<TextView>();
                this.collectAllTextViews(activity.getWindow().getDecorView(), views);
                for (TextView view : views) {
                    if (view.getText() == null || !view.getText().toString().contains(expected)) continue;
                    found[0] = true;
                    return;
                }
            });
            return found[0];
        });
    }

    private void assertCardDescriptionContains(String language, String expected) {
        try (ActivityScenario<RecordsActivity> records = this.launchRecords(language);){
            this.waitUntil("records loaded", () -> {
                boolean[] ok = new boolean[]{false};
                records.onActivity(activity -> {
                    RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                    if (list.getAdapter() != null && list.getAdapter().getItemCount() >= 6) {
                        ok[0] = true;
                    }
                });
                return ok[0];
            });
            boolean[] found = new boolean[]{false};
            records.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                for (int i = 0; i < list.getChildCount(); ++i) {
                    View card = list.getChildAt(i).findViewById(R.id.recordCard);
                    CharSequence desc = card.getContentDescription();
                    if (desc == null || !desc.toString().contains(expected)) continue;
                    found[0] = true;
                }
            });
            Assert.assertTrue((String)("card description contains '" + expected + "' in " + language), (boolean)found[0]);
        }
    }

    @Test
    @QaCase(value="QA-UI-10")
    public void qa_ui_10_languageSwitchStaysOnSettingsAndUpdatesImmediately() {
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            this.clickId(R.id.languageCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.rowEnglish));
            this.clickId(R.id.rowEnglish);
            this.waitUntil("English applied", () -> "English".equals(this.activityText((ActivityScenario<? extends Activity>)settings, R.id.languageValue)));
            Assert.assertEquals((Object)"Settings", (Object)this.activityText(settings, R.id.titleText));
            this.assertDisplayedId(R.id.languageCard);
            settings.onActivity(activity -> {
                Assert.assertEquals((Object)"Interface language: English", (Object)activity.findViewById(R.id.languageCard).getContentDescription().toString());
                Drawable actual = ((ImageView)activity.findViewById(R.id.languageFlag)).getDrawable();
                Drawable expected = ContextCompat.getDrawable((Context)activity, (int)R.drawable.flag_us);
                Assert.assertNotNull((Object)actual);
                Assert.assertNotNull((Object)expected);
                Assert.assertTrue((String)"language flag is US flag", (boolean)this.sameRenderedDrawable(actual, expected));
            });
            this.clickId(R.id.languageCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.rowEnglish));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.radioEnglish)).check(ViewAssertions.matches((Matcher)ViewMatchers.isChecked()));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.radioRussian)).check(ViewAssertions.matches((Matcher)Matchers.not((Matcher)ViewMatchers.isChecked())));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.rowEnglish), 10000L);
        }
        try (ActivityScenario<SettingsActivity> restarted = this.launchSettings("en");){
            Assert.assertEquals((Object)"Settings", (Object)this.activityText(restarted, R.id.titleText));
            Assert.assertEquals((Object)"English", (Object)this.activityText(restarted, R.id.languageValue));
        }
    }

    @Test
    @QaCase(value="QA-UI-11")
    public void qa_ui_11_accessibilitySemanticsDescriptionsRolesAndStates() {
        try (ActivityScenario<MainActivity> main = this.launchMainWithRussian();){
            main.onActivity(activity -> {
                View sugar = activity.findViewById(R.id.quickSugar);
                Assert.assertEquals((Object)"\u0421\u0430\u0445\u0430\u0440. \u0417\u0430\u043c\u0435\u0440 \u0433\u043b\u044e\u043a\u043e\u0437\u044b, \u043c\u043c\u043e\u043b\u044c/\u043b", (Object)sugar.getContentDescription().toString());
                View fullEntry = activity.findViewById(R.id.fullEntry);
                Assert.assertEquals((Object)"\u041f\u043e\u043b\u043d\u0430\u044f \u0437\u0430\u043f\u0438\u0441\u044c", (Object)fullEntry.getContentDescription().toString());
                View diary = activity.findViewById(R.id.navDiary);
                Assert.assertTrue((boolean)diary.isSelected());
                Assert.assertNotNull((Object)diary.getContentDescription());
                View icon = ((ViewGroup)diary).getChildAt(0);
                UiAccessibilityTest.assertNotImportant(icon);
            });
            this.waitUntil("accessibility node for sugar card", () -> {
                AccessibilityNodeInfo root = this.instrumentation().getUiAutomation().getRootInActiveWindow();
                return this.findNodeByDescription(root, "\u0421\u0430\u0445\u0430\u0440. \u0417\u0430\u043c\u0435\u0440 \u0433\u043b\u044e\u043a\u043e\u0437\u044b, \u043c\u043c\u043e\u043b\u044c/\u043b") != null;
            });
            AccessibilityNodeInfo sugarNode = this.findNodeByDescription(this.instrumentation().getUiAutomation().getRootInActiveWindow(), "\u0421\u0430\u0445\u0430\u0440. \u0417\u0430\u043c\u0435\u0440 \u0433\u043b\u044e\u043a\u043e\u0437\u044b, \u043c\u043c\u043e\u043b\u044c/\u043b");
            Assert.assertTrue((String)"quick card is clickable", (boolean)sugarNode.isClickable());
            Assert.assertNotNull((String)"quick card exposes a role", (Object)sugarNode.getClassName());
        }
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 5.0, null, null, null, "\u0414\u043b\u0438\u043d\u043d\u044b\u0439 \u043a\u043e\u043c\u043c\u0435\u043d\u0442\u0430\u0440\u0438\u0439 \u0434\u043b\u044f \u043f\u0440\u043e\u0432\u0435\u0440\u043a\u0438 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u043e\u0441\u0442\u0438 \u0441\u0432\u0451\u0440\u043d\u0443\u0442\u043e\u0433\u043e \u0438 \u0440\u0430\u0437\u0432\u0451\u0440\u043d\u0443\u0442\u043e\u0433\u043e \u0441\u043e\u0441\u0442\u043e\u044f\u043d\u0438\u044f \u0432 \u0441\u043f\u0438\u0441\u043a\u0435 \u0437\u0430\u043f\u0438\u0441\u0435\u0439. \u041e\u043d \u0437\u0430\u043d\u0438\u043c\u0430\u0435\u0442 \u0431\u043e\u043b\u044c\u0448\u0435 \u0434\u0432\u0443\u0445 \u0441\u0442\u0440\u043e\u043a.");
        try (ActivityScenario<RecordsActivity> records = this.launchRecords("ru");){
            this.waitForView((Matcher<View>)Matchers.allOf((Matcher)ViewMatchers.withId((int)R.id.recordComment), (Matcher)ViewMatchers.withText((Matcher)Matchers.containsString((String)"\u0414\u043b\u0438\u043d\u043d\u044b\u0439"))));
            this.clickId(R.id.commentRow);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.commentCollapse));
            records.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                Assert.assertNotNull((Object)holder);
                View collapse = holder.itemView.findViewById(R.id.commentCollapse);
                Assert.assertEquals((Object)"\u0421\u0432\u0435\u0440\u043d\u0443\u0442\u044c", (Object)collapse.getContentDescription().toString());
                View collapseIcon = holder.itemView.findViewById(R.id.commentCollapseIcon);
                UiAccessibilityTest.assertNotImportant(collapseIcon);
            });
        }
        try (ActivityScenario<EntryActivity> edit = this.launchEditEntry("ru", id2);){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.foodRemoveButton)).check(ViewAssertions.matches((Matcher)Matchers.not((Matcher)ViewMatchers.isDisplayed())));
            this.clickIdScrolled(R.id.commentRemoveButton);
            this.waitForView((Matcher<View>)Matchers.allOf((Matcher)ViewMatchers.withText((int)R.string.indicator_removed), (Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)Matchers.allOf((Matcher)ViewMatchers.withText((int)R.string.restore_indicator), (Matcher)ViewMatchers.isDisplayed())).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            edit.onActivity(activity -> {
                View restore = activity.findViewById(R.id.commentRestoreButton);
                Assert.assertEquals((Object)"\u0412\u0435\u0440\u043d\u0443\u0442\u044c \u043a\u043e\u043c\u043c\u0435\u043d\u0442\u0430\u0440\u0438\u0439", (Object)restore.getContentDescription().toString());
                View close = activity.findViewById(R.id.closeButton);
                Assert.assertEquals((Object)"\u0417\u0430\u043a\u0440\u044b\u0442\u044c", (Object)close.getContentDescription().toString());
                View errorIcon = activity.findViewById(R.id.commentRemoveButton);
                Assert.assertNotNull((Object)errorIcon);
            });
        }
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            settings.onActivity(activity -> {
                View back = activity.findViewById(R.id.backButton);
                Assert.assertEquals((Object)"\u041d\u0430\u0437\u0430\u0434", (Object)back.getContentDescription().toString());
                View flag = activity.findViewById(R.id.languageFlag);
                UiAccessibilityTest.assertNotImportant(flag);
            });
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsOrderRow))
                    .perform(new ViewAction[]{ViewActions.scrollTo()});
            this.instrumentation().waitForIdleSync();
            Assert.assertEquals((Object)"\u041e\u0442\u043e\u0431\u0440\u0430\u0436\u0435\u043d\u0438\u0435 \u0437\u0430\u043f\u0438\u0441\u0435\u0439",
                    (Object)this.appContext().getString(R.string.records_display_section));
            settings.onActivity(activity -> {
                TextView section = this.findByText(activity,
                        activity.getString(R.string.records_display_section));
                Assert.assertNotNull("records display section caption", section);
                Assert.assertTrue("records display section visible", section.isShown());

                TextView title = (TextView) activity.findViewById(R.id.recordsOrderTitle);
                Assert.assertEquals((Object)"\u041f\u043e\u0440\u044f\u0434\u043e\u043a \u0437\u0430\u043f\u0438\u0441\u0435\u0439",
                        (Object)title.getText().toString());
                Assert.assertEquals("title labelFor records order switch",
                        (long)R.id.recordsOrderSwitch, (long)title.getLabelFor());

                View row = activity.findViewById(R.id.recordsOrderRow);
                Assert.assertNotNull("records order row", row);
                Assert.assertEquals("row delegates accessibility to switch",
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                        row.getImportantForAccessibility());

                CompoundButton orderSwitch =
                        (CompoundButton) activity.findViewById(R.id.recordsOrderSwitch);
                Assert.assertTrue("MaterialSwitch semantics",
                        orderSwitch instanceof MaterialSwitch);
                Assert.assertTrue("records order switch focusable",
                        orderSwitch.isFocusable());
                Assert.assertTrue("records order switch clickable",
                        orderSwitch.isClickable());

                int touchTarget = activity.getResources()
                        .getDimensionPixelSize(R.dimen.touch_target);
                int rowHeight = activity.getResources()
                        .getDimensionPixelSize(R.dimen.row_list);
                Assert.assertTrue("records order row touch height >= 56dp",
                        row.getHeight() >= rowHeight);
                Assert.assertTrue("records order switch touch width >= 48dp",
                        orderSwitch.getWidth() >= touchTarget);
                Assert.assertTrue("records order switch touch height >= 48dp",
                        orderSwitch.getHeight() >= touchTarget);

                AccessibilityNodeInfoCompat info = AccessibilityNodeInfoCompat.wrap(
                        orderSwitch.createAccessibilityNodeInfo());
                Assert.assertTrue("records order switch checkable", info.isCheckable());
                Assert.assertTrue("records order switch enabled", info.isEnabled());
                Assert.assertNotNull("records order switch exposes role",
                        info.getClassName());
                Assert.assertEquals("TalkBack checked state matches switch",
                        orderSwitch.isChecked(), info.isChecked());
                Assert.assertEquals("records order subtitle matches switch",
                        orderSwitch.isChecked()
                                ? activity.getString(R.string.records_order_newest_first)
                                : activity.getString(R.string.records_order_newest_last),
                        ((TextView) activity.findViewById(R.id.recordsOrderSubtitle))
                                .getText().toString());
            });

            boolean[] initialChecked = new boolean[1];
            settings.onActivity(activity -> {
                initialChecked[0] =
                        ((CompoundButton) activity.findViewById(R.id.recordsOrderSwitch))
                                .isChecked();
            });
            Assert.assertEquals("repository state matches switch",
                    initialChecked[0], this.repo().isNewestFirst());

            settings.onActivity(activity ->
                    activity.findViewById(R.id.recordsOrderRow).performClick());
            boolean expectedAfterToggle = !initialChecked[0];
            this.waitUntil("records order toggled by row", () ->
                    this.repo().isNewestFirst() == expectedAfterToggle);
            settings.onActivity(activity -> {
                CompoundButton orderSwitch =
                        (CompoundButton) activity.findViewById(R.id.recordsOrderSwitch);
                Assert.assertEquals("switch checked after row toggle",
                        expectedAfterToggle, orderSwitch.isChecked());
                AccessibilityNodeInfoCompat info = AccessibilityNodeInfoCompat.wrap(
                        orderSwitch.createAccessibilityNodeInfo());
                Assert.assertTrue("records order switch stays checkable",
                        info.isCheckable());
                Assert.assertEquals("TalkBack state after row toggle",
                        expectedAfterToggle, info.isChecked());
                Assert.assertEquals("subtitle follows toggle",
                        activity.getString(expectedAfterToggle
                                ? R.string.records_order_newest_first
                                : R.string.records_order_newest_last),
                        ((TextView) activity.findViewById(R.id.recordsOrderSubtitle))
                                .getText().toString());
            });

            settings.onActivity(activity ->
                    activity.findViewById(R.id.recordsOrderSwitch).performClick());
            this.waitUntil("records order restored", () ->
                    this.repo().isNewestFirst() == initialChecked[0]);
            settings.onActivity(activity -> {
                CompoundButton orderSwitch =
                        (CompoundButton) activity.findViewById(R.id.recordsOrderSwitch);
                Assert.assertEquals("switch state restored",
                        initialChecked[0], orderSwitch.isChecked());
                AccessibilityNodeInfoCompat info = AccessibilityNodeInfoCompat.wrap(
                        orderSwitch.createAccessibilityNodeInfo());
                Assert.assertEquals("TalkBack state restored",
                        initialChecked[0], info.isChecked());
            });
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.timeZoneCard))
                    .perform(new ViewAction[]{ViewActions.scrollTo()});
            this.instrumentation().waitForIdleSync();
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            String moscow = this.appContext().getString(R.string.tz_city_moscow);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)moscow), ViewActions.closeSoftKeyboard()});
            this.waitForView((Matcher<View>)Matchers.allOf((Matcher)ViewMatchers.withId((int)R.id.cityName), (Matcher)ViewMatchers.withText((String)moscow), (Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.timeZoneList)).check((view, e) -> {
                if (e != null) {
                    throw e;
                }
                RecyclerView list = (RecyclerView)view;
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                Assert.assertNotNull((Object)holder);
                AccessibilityNodeInfoCompat info = AccessibilityNodeInfoCompat.wrap((AccessibilityNodeInfo)holder.itemView.createAccessibilityNodeInfo());
                Assert.assertTrue((boolean)info.isCheckable());
                Assert.assertTrue((boolean)info.isChecked());
            });
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
        }
    }

    private AccessibilityNodeInfo findNodeByDescription(AccessibilityNodeInfo node, String description) {
        if (node == null) {
            return null;
        }
        CharSequence desc = node.getContentDescription();
        if (desc != null && description.equals(desc.toString())) {
            return node;
        }
        for (int i = 0; i < node.getChildCount(); ++i) {
            AccessibilityNodeInfo found = this.findNodeByDescription(node.getChild(i), description);
            if (found == null) continue;
            return found;
        }
        return null;
    }

    private static void assertNotImportant(View view) {
        int mode = ViewCompat.getImportantForAccessibility((View)view);
        Assert.assertTrue((String)"decorative view should not be important", (mode == 2 || mode == 4 ? 1 : 0) != 0);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Test
    @QaCase(value="QA-UI-12")
    public void qa_ui_12_largeFont200PercentKeepsKeyControlsReachable() {
        this.shell("settings put secure show_ime_with_hard_keyboard 1");
        this.shell("settings put system font_scale 2.0");
        try {
            this.waitForFontScale(2.0f);
            try (ActivityScenario<MainActivity> main = this.launchMainWithRussian();){
                this.assertDisplayedId(R.id.quickSugar);
                this.assertDisplayedId(R.id.navSettings);
                main.onActivity(activity -> {
                    Assert.assertEquals((float)2.0f, (float)activity.getResources().getConfiguration().fontScale, (float)0.05f);
                    this.assertMinTextSize(activity);
                });
            }
            try (ActivityScenario<EntryActivity> entry = this.launchNewEntry("ru", "sugar");){
                this.clickIdScrolled(R.id.addAllButton);
                Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.saveButton)).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
                entry.onActivity(this::assertMinTextSize);
                Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.commentInput)).perform(new ViewAction[]{ViewActions.scrollTo()});
                this.assertDisplayedId(R.id.commentInput);
            }
            try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
                Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.aboutCard)).perform(new ViewAction[]{ViewActions.scrollTo()});
                this.assertDisplayedId(R.id.aboutCard);
                settings.onActivity(this::assertMinTextSize);
            }
            try (ActivityScenario<RecordsActivity> records = this.launchRecords("ru");){
                this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.records_empty_title));
                this.clickId(R.id.emptyAddButton);
                this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.optSugar));
                this.pressBack();
                this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.optSugar), 10000L);
            }
        }
        finally {
            this.shell("settings put system font_scale 1.0");
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Test
    @QaCase(value="QA-UI-13")
    public void qa_ui_13_rotationLockedStatePreservedAnd600dpWindow() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 6.8, null, null, null, null);
        try (ActivityScenario<EntryActivity> edit = this.launchEditEntry("ru", id2);){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"7,4"), ViewActions.closeSoftKeyboard()});
            int[] identity = new int[]{0};
            edit.onActivity(activity -> {
                identity[0] = System.identityHashCode(activity);
            });
            this.rotateLandscape();
            this.instrumentation().waitForIdleSync();
            edit.onActivity(activity -> {
                Assert.assertEquals((long)identity[0], (long)System.identityHashCode(activity));
                Assert.assertEquals((long)1L, (long)activity.getResources().getConfiguration().orientation);
                Assert.assertEquals((Object)"7,4", (Object)((EditText)activity.findViewById(R.id.sugarInput)).getText().toString());
            });
            this.clickHeaderId(R.id.closeButton);
            String discardTitle = this.appContext().getString(R.string.discard_confirm_title);
            Assert.assertTrue("discard dialog shown",
                    this.device().wait(Until.hasObject(By.text(discardTitle)), 5000L));
            this.rotateLandscape();
            this.instrumentation().waitForIdleSync();
            Assert.assertTrue("discard dialog still shown after rotation",
                    this.device().wait(Until.hasObject(By.text(discardTitle)), 5000L));
            UiObject2 cancel = this.device().findObject(By.text(
                    this.appContext().getString(R.string.action_cancel)));
            Assert.assertNotNull(cancel);
            cancel.click();
            Assert.assertTrue("discard dialog dismissed",
                    this.device().wait(Until.gone(By.text(discardTitle)), 5000L));
        }
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            this.rotateLandscape();
            this.instrumentation().waitForIdleSync();
            this.assertDisplayedId(R.id.searchInput);
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
        }
        String originalSize = this.shell("wm size");
        String originalDensity = this.shell("wm density");
        String originalSizeOverride = UiAccessibilityTest.wmOverrideValue(originalSize, "Override size:");
        String originalDensityOverride = UiAccessibilityTest.wmOverrideValue(originalDensity, "Override density:");
        try {
            this.shell("wm density 320");
            this.shell("wm size 1200x1920");
            try (ActivityScenario<MainActivity> main = this.launchMainWithRussian();){
                this.waitUntil("window width >= 600dp", () -> {
                    int[] widthDp = new int[]{0};
                    main.onActivity(activity -> {
                        widthDp[0] = activity.getResources().getConfiguration().screenWidthDp;
                    });
                    return widthDp[0] >= 600;
                });
                main.onActivity(activity -> {
                    int widthDp = Math.round(activity.getResources().getConfiguration().screenWidthDp);
                    Assert.assertTrue((String)("window width >= 600dp: " + widthDp), (widthDp >= 600 ? 1 : 0) != 0);
                });
                this.assertDisplayedId(R.id.quickSugar);
            }
            try (ActivityScenario<SettingsActivity> settingsWide = this.launchSettings("ru")) {
                this.waitUntil("settings window width >= 600dp", () -> {
                    int[] widthDp = new int[]{0};
                    settingsWide.onActivity(activity -> {
                        widthDp[0] = activity.getResources().getConfiguration().screenWidthDp;
                    });
                    return widthDp[0] >= 600;
                });
                this.assertDisplayedId(R.id.languageCard);
                this.assertDisplayedId(R.id.timeZoneCard);
                settingsWide.onActivity(activity -> Assert.assertTrue((activity.getResources().getConfiguration().screenWidthDp >= 600 ? 1 : 0) != 0));
            }
        }
        finally {
            try {
                if (originalSizeOverride != null) {
                    this.shell("wm size " + originalSizeOverride);
                }
                else {
                    this.shell("wm size reset");
                }
            }
            finally {
                if (originalDensityOverride != null) {
                    this.shell("wm density " + originalDensityOverride);
                }
                else {
                    this.shell("wm density reset");
                }
            }
        }
    }

    private static String wmOverrideValue(String output, String prefix) {
        for (String line : output.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith(prefix)) {
                return trimmed.substring(prefix.length()).trim();
            }
        }
        return null;
    }

    @Test
    @QaCase(value="QA-UI-14")
    public void qa_ui_14_bottomNavigationOnlyOnDiaryAndSelectionNotOnlyColor() {
        try (ActivityScenario<MainActivity> main = this.launchMainWithRussian();){
            main.onActivity(activity -> {
                View diary = activity.findViewById(R.id.navDiary);
                Assert.assertTrue((boolean)diary.isSelected());
                View indicator = ((ViewGroup)diary).getChildAt(0);
                Assert.assertTrue((String)"selected indicator state", (indicator.getBackground().getState() != null ? 1 : 0) != 0);
                Assert.assertTrue((String)"indicator background changes with selection", (boolean)StateSet.stateSetMatches((int[])new int[]{0x10100A1}, (int[])indicator.getBackground().getState()));
                Assert.assertFalse((boolean)activity.findViewById(R.id.navRecords).isSelected());
            });
            this.clickId(R.id.navDiary);
            this.assertDisplayedId(R.id.quickSugar);
            this.clickId(R.id.navRecords);
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.records));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.bottomNav)).check(ViewAssertions.doesNotExist());
            this.pressBack();
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
            this.assertDisplayedId(R.id.bottomNav);
            this.clickId(R.id.navSettings);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.languageCard));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.bottomNav)).check(ViewAssertions.doesNotExist());
            this.pressBack();
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
            main.onActivity(activity -> Assert.assertTrue((boolean)activity.findViewById(R.id.navDiary).isSelected()));
        }
    }

    @Test
    @QaCase(value="QA-UI-15")
    public void qa_ui_15_backClosesOverlaysXClosesFormAndDialogBackClosesDialog() {
        try (ActivityScenario<EntryActivity> newEntry = this.launchNewEntry("ru", "sugar");){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"6,8"), ViewActions.closeSoftKeyboard()});
            this.waitUntil("ime hidden before add indicator", () -> !this.isImeVisible(newEntry));
            this.clickIdScrolled(R.id.addIndicatorButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.optFood));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.optFood), 10000L);
            Assert.assertEquals((Object)"6,8", (Object)this.activityText(newEntry, R.id.sugarInput));
            this.clickHeaderId(R.id.closeButton);
            this.waitUntil("new form closed by X", () -> newEntry.getState() == Lifecycle.State.DESTROYED);
        }
        try (ActivityScenario<RecordsActivity> records = this.launchRecords("ru");){
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.records_empty_title));
            this.clickId(R.id.emptyAddButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.optFood));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.optFood), 10000L);
        }
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"\u0411\u0435\u0440\u043b\u0438\u043d"), ViewActions.closeSoftKeyboard()});
            this.waitForView((Matcher<View>)Matchers.allOf((Matcher)ViewMatchers.withId((int)R.id.cityName), (Matcher)ViewMatchers.withText((int)R.string.tz_city_berlin), (Matcher)ViewMatchers.isDisplayed()));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
            Assert.assertEquals((Object)"Europe/Moscow", (Object)this.repo().getTimeZoneId());
        }
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 5.0, null, null, null, null);
        try (ActivityScenario<EntryActivity> edit = this.launchEditEntry("ru", id2);){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"7,2"), ViewActions.closeSoftKeyboard()});
            this.waitUntil("ime hidden", () -> !this.isImeVisible(edit));
            this.pressBack();
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.discard_confirm_title));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withText((int)R.string.discard_confirm_title), 10000L);
            edit.onActivity(activity -> Assert.assertFalse((boolean)activity.isFinishing()));
            this.assertDisplayedId(R.id.titleText);
        }
    }

    @Test
    @QaCase(value="QA-UI-16")
    public void qa_ui_16_keyboardImeActionsDecimalInputTimeAndComment() {
        this.shell("settings put secure show_ime_with_hard_keyboard 1");
        try (ActivityScenario<EntryActivity> entry = this.launchNewEntry("ru", "sugar");){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"6,8")});
            this.instrumentation().waitForIdleSync();
            Assert.assertEquals((Object)"6,8", (Object)this.activityText(entry, R.id.sugarInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"6.8")});
            this.instrumentation().waitForIdleSync();
            Assert.assertEquals((Object)"6.8", (Object)this.activityText(entry, R.id.sugarInput));
            this.clickIdScrolled(R.id.addAllButton);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.click()});
            this.waitUntil("sugar focused", () -> this.isFocused(entry, R.id.sugarInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.pressImeActionButton()});
            this.waitUntil("food focused after Next", () -> this.isFocused(entry, R.id.carbsInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.carbsInput)).perform(new ViewAction[]{ViewActions.pressImeActionButton()});
            this.waitUntil("short focused after Next", () -> this.isFocused(entry, R.id.insulinShortInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.insulinShortInput)).perform(new ViewAction[]{ViewActions.pressImeActionButton()});
            this.waitUntil("long focused after Next", () -> this.isFocused(entry, R.id.insulinLongInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.insulinLongInput)).perform(new ViewAction[]{ViewActions.pressImeActionButton()});
            this.waitUntil("keyboard hidden after Done", () -> !this.isImeVisible(entry));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.commentInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"a\nb")});
            this.instrumentation().waitForIdleSync();
            Assert.assertEquals((Object)"3/500", (Object)this.activityText(entry, R.id.commentCounter));
            entry.onActivity(activity -> {
                EditText comment = (EditText)activity.findViewById(R.id.commentInput);
                Assert.assertTrue((boolean)comment.getText().toString().contains("\n"));
            });
            this.waitUntil("ime hidden before comment tap", () -> !this.isImeVisible(entry));
            entry.onActivity(activity -> activity.findViewById(R.id.commentInput).clearFocus());
            this.instrumentation().waitForIdleSync();
            Assert.assertFalse("comment unfocused before tap",
                    this.isFocused(entry, R.id.commentInput));
            this.waitUntil("window focused before comment tap", 10000L,
                    () -> this.hasWindowFocus(entry));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.commentInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.click()});
            this.waitUntil("comment focused", 10000L, () -> this.isFocused(entry, R.id.commentInput));
            this.instrumentation().waitForIdleSync();
            if (!this.isImeVisible(entry)) {
                Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.commentInput)).perform(new ViewAction[]{ViewActions.click()});
            }
            this.waitUntil("ime shown for comment", 10000L, () -> this.isImeVisible(entry));
            this.pressBack();
            this.waitUntil("ime hidden on back", () -> !this.isImeVisible(entry));
            entry.onActivity(activity -> Assert.assertFalse((boolean)activity.isFinishing()));
            this.assertDisplayedId(R.id.commentInput);
        }
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 6.8, null, null, null, "\u041a\u043e\u043c\u043c\u0435\u043d\u0442\u0430\u0440\u0438\u0439");
        try (ActivityScenario<EntryActivity> edit = this.launchEditEntry("ru", id2);){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.timeInput)).perform(new ViewAction[]{ViewActions.scrollTo()});
            this.clickId(R.id.timeInput);
            this.waitForView((Matcher<View>)ViewMatchers.isAssignableFrom(DatePicker.class));
            Assert.assertFalse((String)"no IME over time picker", (boolean)this.isImeVisible(edit));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.isAssignableFrom(DatePicker.class), 10000L);
        }
    }

    private boolean hasWindowFocus(ActivityScenario<?> scenario) {
        boolean[] focused = new boolean[]{false};
        scenario.onActivity(activity -> {
            focused[0] = activity.hasWindowFocus();
        });
        return focused[0];
    }

    private boolean isFocused(ActivityScenario<?> scenario, int id2) {
        boolean[] focused = new boolean[]{false};
        scenario.onActivity(activity -> {
            focused[0] = activity.findViewById(id2).isFocused();
        });
        return focused[0];
    }

    private boolean isImeVisible(ActivityScenario<?> scenario) {
        boolean[] visible = new boolean[]{false};
        scenario.onActivity(activity -> {
            View root = activity.getWindow().getDecorView();
            WindowInsets insets = root.getRootWindowInsets();
            if (insets != null) {
                visible[0] = Build.VERSION.SDK_INT >= 30 ? insets.isVisible(WindowInsets.Type.ime()) : insets.getSystemWindowInsetBottom() > root.getPaddingBottom();
            }
        });
        return visible[0];
    }

    @Test
    @QaCase(value="QA-UI-17")
    public void qa_ui_17_edgeToEdgeTransparentBarsAndInsets() {
        for (boolean night : new boolean[]{false, true}) {
            this.useNightMode(night ? 2 : 1);
            try (ActivityScenario<MainActivity> main = this.launchMainWithRussian();){
                main.onActivity(activity -> {
                    Assert.assertEquals((long)0L, (long)activity.getWindow().getStatusBarColor());
                    Assert.assertEquals((long)0L, (long)activity.getWindow().getNavigationBarColor());
                    View root = activity.findViewById(R.id.root);
                    WindowInsets insets = root.getRootWindowInsets();
                    Assert.assertNotNull((Object)insets);
                    Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    Assert.assertTrue((String)"root avoids status bar", (root.getPaddingTop() >= bars.top ? 1 : 0) != 0);
                    View nav = activity.findViewById(R.id.bottomNav);
                    Assert.assertTrue((String)"bottom nav above gesture bar", (nav.getPaddingBottom() >= bars.bottom ? 1 : 0) != 0);
                });
            }
            try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
                settings.onActivity(activity -> {
                    View root = activity.findViewById(R.id.root);
                    WindowInsets insets = root.getRootWindowInsets();
                    Assert.assertNotNull((Object)insets);
                    Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    Assert.assertTrue((root.getPaddingBottom() >= bars.bottom ? 1 : 0) != 0);
                    Assert.assertTrue((root.getPaddingTop() >= bars.top ? 1 : 0) != 0);
                });
            }
            try (ActivityScenario<EntryActivity> entry = this.launchNewEntry("ru", "sugar");){
                entry.onActivity(activity -> {
                    View root = activity.findViewById(R.id.root);
                    WindowInsets insets = root.getRootWindowInsets();
                    Assert.assertNotNull((Object)insets);
                    Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    View save = activity.findViewById(R.id.saveButton);
                    int[] loc = new int[2];
                    save.getLocationOnScreen(loc);
                    int screenHeight = activity.getResources().getDisplayMetrics().heightPixels;
                    Assert.assertTrue((String)"save button above gesture bar", (loc[1] + save.getHeight() <= screenHeight - bars.bottom + 1 ? 1 : 0) != 0);
                });
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Test
    @QaCase(value="QA-UI-18")
    public void qa_ui_18_timeZoneSheetAndFieldsPopoverProperties() {
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.timeZoneList));
            this.waitForView((Matcher<View>)Matchers.allOf((Matcher)ViewMatchers.withId((int)R.id.cityName), (Matcher)ViewMatchers.withText((int)R.string.tz_city_almaty), (Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.timeZoneList)).check((view, e) -> {
                if (e != null) {
                    throw e;
                }
                RecyclerView list = (RecyclerView)view;
                Assert.assertEquals((long)40L, (long)list.getAdapter().getItemCount());
                Assert.assertTrue((list.getChildCount() <= 8 ? 1 : 0) != 0);
                Assert.assertTrue((boolean)list.canScrollVertically(1));
            });
            this.assertDisplayedId(R.id.searchInput);
            Espresso.onView((Matcher<View>)ViewMatchers.withText((int)R.string.action_cancel)).check(ViewAssertions.doesNotExist());
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"NoSuchCity"), ViewActions.closeSoftKeyboard()});
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.time_zone_no_results));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"")});
            this.waitForView((Matcher<View>)Matchers.allOf((Matcher)ViewMatchers.withId((int)R.id.cityName), (Matcher)ViewMatchers.withText((int)R.string.tz_city_almaty), (Matcher)ViewMatchers.isDisplayed()));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
        }
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 5.0, null, null, null, "\u041a\u043e\u043c\u043c\u0435\u043d\u0442\u0430\u0440\u0438\u0439");
        try (ActivityScenario<RecordsActivity> records = this.launchRecords("ru");){
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.recordsList));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"5"));
            this.clickId(R.id.fieldsButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.switchSugar));
            records.onActivity(activity -> Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.fieldsScrim).getVisibility()));
            this.clickId(R.id.switchSugar);
            this.clickId(R.id.switchFood);
            this.clickId(R.id.switchInsulinShort);
            this.clickId(R.id.switchInsulinLong);
            this.waitUntil("comment is last enabled", () -> {
                boolean[] f = this.repo().getRecordsListFields();
                return !f[0] && !f[1] && !f[2] && !f[3] && f[4];
            });
            String hint = this.appContext().getString(R.string.records_fields_min_one);
            List<String> toastEvents = new CopyOnWriteArrayList<>();
            UiAutomation automation = this.instrumentation().getUiAutomation();
            automation.setOnAccessibilityEventListener(event -> {
                if (event.getEventType() == 64) {
                    for (CharSequence text : event.getText()) {
                        toastEvents.add(text.toString());
                    }
                }
            });
            try {
                this.clickId(R.id.switchComment);
                this.waitUntil("hint toast shown: " + toastEvents, 3000L, () -> {
                    for (String text : toastEvents) {
                        if (!text.contains(hint)) continue;
                        return true;
                    }
                    return false;
                });
            }
            finally {
                automation.setOnAccessibilityEventListener(null);
            }
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.switchComment)).check(ViewAssertions.matches((Matcher)ViewMatchers.isChecked()));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.fieldsPopoverLayer), 10000L);
        }
        this.shell("wm size 720x640");
        try {
            try (ActivityScenario<RecordsActivity> recordsSmall = this.launchRecords("ru")) {
                this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.recordsList));
                this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.recordCard));
                this.clickId(R.id.fieldsButton);
                this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.fieldsPopoverScroll));
                Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.fieldsPopoverScroll)).check((view, e) -> {
                    if (e != null) {
                        throw e;
                    }
                    View scroll = view;
                    Assert.assertTrue((String)"popover scrollable when height is insufficient", (boolean)scroll.canScrollVertically(1));
                });
            }
        }
        finally {
            this.shell("wm size reset");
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
        Bitmap ba = Bitmap.createBitmap((int)wa, (int)ha, (Bitmap.Config)Bitmap.Config.ARGB_8888);
        Bitmap bb = Bitmap.createBitmap((int)wa, (int)ha, (Bitmap.Config)Bitmap.Config.ARGB_8888);
        Canvas ca = new Canvas(ba);
        Canvas cb = new Canvas(bb);
        a.setBounds(0, 0, wa, ha);
        b.setBounds(0, 0, wa, ha);
        a.draw(ca);
        b.draw(cb);
        boolean same = ba.sameAs(bb);
        ba.recycle();
        bb.recycle();
        return same;
    }
    @Test
    @QaCase(value="QA-UI-19")
    public void qa_ui_19_reportBugRowAndDialogExposeSemanticsAndTouchTargets() {
        try (ActivityScenario<SettingsActivity> scenario = this.launchSettings("ru")) {
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.reportBugCard)).perform(new ViewAction[]{ViewActions.scrollTo()});
            scenario.onActivity(activity -> {
                int touchTarget = activity.getResources()
                        .getDimensionPixelSize(R.dimen.touch_target);
                View card = activity.findViewById(R.id.reportBugCard);
                Assert.assertEquals((Object)"Сообщить об ошибке",
                        (Object)card.getContentDescription().toString());
                Assert.assertTrue("row clickable", card.isClickable());
                Assert.assertTrue("card touch width", card.getWidth() >= touchTarget);
                View row = activity.findViewById(R.id.reportBugRow);
                Assert.assertTrue("row touch target >= 48dp", row.getHeight() >= touchTarget);
                View title = activity.findViewById(R.id.reportBugTitle);
                Assert.assertEquals((Object)"Сообщить об ошибке",
                        (Object)((TextView) title).getText().toString());
                UiAccessibilityTest.assertNotImportant(activity.findViewById(R.id.reportBugIcon));
            });

            this.clickId(R.id.reportBugCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.reportBugDialogTitle));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.reportBugDialogTitle)).check((view, e) -> {
                if (e != null) {
                    throw e;
                }
                Assert.assertTrue(view instanceof TextView);
                Assert.assertEquals((long)R.id.reportBugInput,
                        (long)((TextView) view).getLabelFor());
                Assert.assertEquals((Object)"Сообщить об ошибке",
                        (Object)((TextView) view).getText().toString());
            });
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.reportBugInput)).check((view, e) -> {
                if (e != null) {
                    throw e;
                }
                EditText input = (EditText) view;
                Assert.assertEquals((Object)"Опишите проблему…", (Object)input.getHint().toString());
                Assert.assertTrue("input touch target",
                        input.getHeight() >= this.appContext().getResources()
                                .getDimensionPixelSize(R.dimen.touch_target));
            });
            for (int buttonRes : new int[]{R.string.report_bug_cancel,
                    R.string.report_bug_send}) {
                Espresso.onView((Matcher)ViewMatchers.withText((int)buttonRes)).check((view, e) -> {
                    if (e != null) {
                        throw e;
                    }
                    int touchTarget = this.appContext().getResources()
                            .getDimensionPixelSize(R.dimen.touch_target);
                    Assert.assertTrue("button width", view.getWidth() >= touchTarget);
                    Assert.assertTrue("button height", view.getHeight() >= touchTarget);
                    Assert.assertFalse("button not AllCaps",
                            ((TextView) view).isAllCaps());
                });
            }
        }
    }

}

