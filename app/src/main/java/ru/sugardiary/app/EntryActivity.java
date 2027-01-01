package ru.sugardiary.app;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.LocaleList;
import android.text.Editable;
import android.text.InputFilter;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ImageSpan;
import android.text.style.LeadingMarginSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Calendar;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Pattern;

import ru.sugardiary.app.databinding.ActivityEntryBinding;

public class EntryActivity extends BaseActivity {

    public static final String EXTRA_INITIAL_BLOCK = "initial_block";
    public static final String EXTRA_ALL_BLOCKS = "all_blocks";
    public static final String EXTRA_ENTRY_ID = "entry_id";

    public static final String BLOCK_SUGAR = "sugar";
    public static final String BLOCK_FOOD = "food";
    public static final String BLOCK_INSULIN = "insulin";
    public static final String BLOCK_COMMENT = "comment";

    static String resolveInitialBlock(@Nullable String initial) {
        if (BLOCK_FOOD.equals(initial)) {
            return BLOCK_FOOD;
        }
        if (BLOCK_INSULIN.equals(initial)) {
            return BLOCK_INSULIN;
        }
        if (BLOCK_COMMENT.equals(initial)) {
            return BLOCK_COMMENT;
        }
        return BLOCK_SUGAR;
    }

    private ActivityEntryBinding binding;
    private DiaryRepository repository;
    private TimeZone timeZone;

    private long editId = -1;
    private EntryRecord editing;
    private static final String STATE_TIMESTAMP = "selected_timestamp";
    private static final String STATE_SUGAR_VISIBLE = "sugar_visible";
    private static final String STATE_FOOD_VISIBLE = "food_visible";
    private static final String STATE_INSULIN_VISIBLE = "insulin_visible";
    private static final String STATE_COMMENT_VISIBLE = "comment_visible";
    private static final String STATE_SUGAR_ERROR = "sugar_error";
    private static final String STATE_FOOD_ERROR = "food_error";
    private static final String STATE_INSULIN_SHORT_ERROR = "insulin_short_error";
    private static final String STATE_INSULIN_LONG_ERROR = "insulin_long_error";
    private static final String STATE_SUGAR_REMOVED = "sugar_removed";
    private static final String STATE_FOOD_REMOVED = "food_removed";
    private static final String STATE_INSULIN_SHORT_REMOVED = "insulin_short_removed";
    private static final String STATE_INSULIN_LONG_REMOVED = "insulin_long_removed";
    private static final String STATE_COMMENT_REMOVED = "comment_removed";
    private static final String STATE_COMMENT_EXPANDED = "comment_expanded";

    private long selectedTimestamp;
    private Bundle restoredState;
    private ColorStateList defaultInputTextColor;
    private ColorStateList defaultSuffixTextColor;
    private int commentPaddingStart;
    private int commentPaddingTop;
    private int commentPaddingEnd;
    private int commentPaddingBottom;
    private int commentExpandedMinHeight;
    private boolean commentExpanded;
    private int insulinShortSuffixWidthPx;
    private int insulinLongSuffixWidthPx;
    private boolean sugarRemoved;
    private boolean foodRemoved;
    private boolean insulinShortRemoved;
    private boolean insulinLongRemoved;
    private boolean commentRemoved;
    private boolean saving;
    private final IdentityHashMap<TextView, String> fieldErrors = new IdentityHashMap<>();
    private ViewTreeObserver.OnGlobalFocusChangeListener focusChangeListener;
    private AlertDialog discardDialog;
    private AlertDialog deleteDialog;
    private Dialog dateTimeDialog;
    private BottomSheetDialog addIndicatorDialog;
    private View pendingScrollTarget;
    private View expandedTouchTarget;
    private float expandedTouchDownRawX;
    private float expandedTouchDownRawY;
    private final Runnable scrollFocusRunnable = this::scrollFocusedIntoView;

    private enum Indicator {
        SUGAR,
        FOOD,
        INSULIN_SHORT,
        INSULIN_LONG,
        COMMENT
    }

    private interface FieldValidator {
        boolean isValid(String raw);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        repository = new DiaryRepository(this);
        timeZone = TimeZone.getTimeZone(repository.getTimeZoneId());
        selectedTimestamp = System.currentTimeMillis();

        binding = ActivityEntryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());
        setupScrollBehavior();

        editId = getIntent().getLongExtra(EXTRA_ENTRY_ID, -1);
        if (editId >= 0) {
            editing = repository.getEntry(editId);
            if (editing == null) {
                finish();
                return;
            }
            applyEditRemoveButtonLayout();
        }

        restoredState = savedInstanceState;
        if (restoredState != null) {
            selectedTimestamp = restoredState.getLong(STATE_TIMESTAMP, selectedTimestamp);
            sugarRemoved = restoredState.getBoolean(STATE_SUGAR_REMOVED, false);
            foodRemoved = restoredState.getBoolean(STATE_FOOD_REMOVED, false);
            insulinShortRemoved = restoredState.getBoolean(STATE_INSULIN_SHORT_REMOVED, false);
            insulinLongRemoved = restoredState.getBoolean(STATE_INSULIN_LONG_REMOVED, false);
            commentRemoved = restoredState.getBoolean(STATE_COMMENT_REMOVED, false);
            commentExpanded = restoredState.getBoolean(STATE_COMMENT_EXPANDED, false);
        }

        setupListeners();
        setupAdaptiveInsulinSuffix();
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                attemptClose();
            }
        });
        populate();
    }

    // Remove buttons overlap the neighboring field rows by a few dp while
    // staying inside their 48dp label rows. Route touches inside the full
    // button bounds to the button so the effective target remains 48x48dp.
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            expandedTouchTarget = findExpandedRemoveButton(ev.getRawX(), ev.getRawY());
            expandedTouchDownRawX = ev.getRawX();
            expandedTouchDownRawY = ev.getRawY();
        }
        View target = expandedTouchTarget;
        if (target != null) {
            if (action == MotionEvent.ACTION_MOVE) {
                float dx = ev.getRawX() - expandedTouchDownRawX;
                float dy = ev.getRawY() - expandedTouchDownRawY;
                int slop = ViewConfiguration.get(this).getScaledTouchSlop();
                if (dx * dx + dy * dy > (float) slop * slop) {
                    sendTouchCancel(target, ev);
                    expandedTouchTarget = null;
                    return true;
                }
            }
            if (target.getVisibility() != View.VISIBLE || !target.isShown()) {
                expandedTouchTarget = null;
                return super.dispatchTouchEvent(ev);
            }
            MotionEvent local = MotionEvent.obtain(ev);
            int[] location = new int[2];
            target.getLocationOnScreen(location);
            float localX = clamp(ev.getRawX() - location[0], 0f,
                    Math.max(0, target.getWidth() - 1));
            float localY = clamp(ev.getRawY() - location[1], 0f,
                    Math.max(0, target.getHeight() - 1));
            local.setLocation(localX, localY);
            target.dispatchTouchEvent(local);
            local.recycle();
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                expandedTouchTarget = null;
            }
            return true;
        }
        return super.dispatchTouchEvent(ev);
    }

    private void sendTouchCancel(View target, MotionEvent ev) {
        MotionEvent cancel = MotionEvent.obtain(ev);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        int[] location = new int[2];
        target.getLocationOnScreen(location);
        cancel.setLocation(clamp(ev.getRawX() - location[0], 0f,
                Math.max(0, target.getWidth() - 1)),
                clamp(ev.getRawY() - location[1], 0f,
                        Math.max(0, target.getHeight() - 1)));
        target.dispatchTouchEvent(cancel);
        cancel.recycle();
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private View findExpandedRemoveButton(float rawX, float rawY) {
        if (binding == null) {
            return null;
        }
        int x = Math.round(rawX);
        int y = Math.round(rawY);
        if (!isPointInEffectiveTouchArea(binding.scroll, x, y)) {
            return null;
        }
        View[] buttons = new View[]{
                binding.sugarRemoveButton,
                binding.foodRemoveButton,
                binding.insulinShortRemoveButton,
                binding.insulinLongRemoveButton,
                binding.commentRemoveButton
        };
        for (View button : buttons) {
            if (button.getVisibility() != View.VISIBLE || !button.isShown()) {
                continue;
            }
            int width = button.getWidth();
            int height = button.getHeight();
            if (width <= 0 || height <= 0) {
                continue;
            }
            int[] location = new int[2];
            button.getLocationOnScreen(location);
            Rect bounds = new Rect(location[0], location[1],
                    location[0] + width, location[1] + height);
            if (bounds.contains(x, y)) {
                return button;
            }
        }
        return null;
    }

    private static boolean isPointInEffectiveTouchArea(View view, int x, int y) {
        int width = view.getWidth();
        int height = view.getHeight();
        if (width <= 0 || height <= 0) {
            return false;
        }
        int[] location = new int[2];
        view.getLocationOnScreen(location);
        Rect visible = new Rect(location[0], location[1],
                location[0] + width, location[1] + height);
        ViewParent parent = view.getParent();
        while (parent instanceof View) {
            View parentView = (View) parent;
            int[] parentLocation = new int[2];
            parentView.getLocationOnScreen(parentLocation);
            if (!visible.intersect(parentLocation[0], parentLocation[1],
                    parentLocation[0] + parentView.getWidth(),
                    parentLocation[1] + parentView.getHeight())) {
                return false;
            }
            parent = parentView.getParent();
        }
        return visible.contains(x, y);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_TIMESTAMP, selectedTimestamp);
        outState.putInt(STATE_SUGAR_VISIBLE, binding.sugarBlock.getVisibility());
        outState.putInt(STATE_FOOD_VISIBLE, binding.foodBlock.getVisibility());
        outState.putInt(STATE_INSULIN_VISIBLE, binding.insulinBlock.getVisibility());
        outState.putInt(STATE_COMMENT_VISIBLE, binding.commentBlock.getVisibility());
        outState.putBoolean(STATE_SUGAR_ERROR, binding.sugarInputLayout.getError() != null);
        outState.putBoolean(STATE_FOOD_ERROR, binding.carbsInputLayout.getError() != null);
        outState.putBoolean(STATE_INSULIN_SHORT_ERROR,
                binding.insulinShortLayout.getError() != null);
        outState.putBoolean(STATE_INSULIN_LONG_ERROR,
                binding.insulinLongLayout.getError() != null);
        outState.putBoolean(STATE_SUGAR_REMOVED, sugarRemoved);
        outState.putBoolean(STATE_FOOD_REMOVED, foodRemoved);
        outState.putBoolean(STATE_INSULIN_SHORT_REMOVED, insulinShortRemoved);
        outState.putBoolean(STATE_INSULIN_LONG_REMOVED, insulinLongRemoved);
        outState.putBoolean(STATE_COMMENT_REMOVED, commentRemoved);
        outState.putBoolean(STATE_COMMENT_EXPANDED, commentExpanded);
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        if (savedInstanceState.getBoolean(STATE_SUGAR_ERROR, false)) {
            setFieldError(binding.sugarInputLayout, binding.sugarInput,
                    R.string.sugar_error_range);
        }
        if (savedInstanceState.getBoolean(STATE_FOOD_ERROR, false)) {
            setFieldError(binding.carbsInputLayout, binding.carbsInput, R.string.food_error);
        }
        if (savedInstanceState.getBoolean(STATE_INSULIN_SHORT_ERROR, false)) {
            setFieldError(binding.insulinShortLayout, binding.insulinShortInput,
                    R.string.insulin_error_range);
        }
        if (savedInstanceState.getBoolean(STATE_INSULIN_LONG_ERROR, false)) {
            setFieldError(binding.insulinLongLayout, binding.insulinLongInput,
                    R.string.insulin_error_range);
        }
        updateCommentCounter();
        updateBlockControls();
        updateSaveState();
    }

    private void setupListeners() {
        binding.closeButton.setOnClickListener(v -> attemptClose());
        binding.timeInput.setOnClickListener(v -> showDateTimePicker());
        binding.timeInputLayout.setOnClickListener(v -> showDateTimePicker());
        ViewCompat.setAccessibilityDelegate(binding.timeInput, new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(
                    @NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        });
        installFieldAccessibility(binding.sugarInput, null);
        installFieldAccessibility(binding.carbsInput, null);
        installFieldAccessibility(binding.insulinShortInput,
                getString(R.string.indicator_insulin_short));
        installFieldAccessibility(binding.insulinLongInput,
                getString(R.string.indicator_insulin_long));
        binding.saveButton.setOnClickListener(v -> save());
        binding.deleteButton.setOnClickListener(v -> confirmDelete());
        binding.addIndicatorButton.setOnClickListener(v -> showAddIndicatorSheet());
        binding.addAllButton.setOnClickListener(v -> addAllBlocks());
        binding.sugarRemoveButton.setOnClickListener(
                v -> setIndicatorRemoved(Indicator.SUGAR, true));
        binding.sugarRestoreButton.setOnClickListener(
                v -> setIndicatorRemoved(Indicator.SUGAR, false));
        binding.foodRemoveButton.setOnClickListener(
                v -> setIndicatorRemoved(Indicator.FOOD, true));
        binding.foodRestoreButton.setOnClickListener(
                v -> setIndicatorRemoved(Indicator.FOOD, false));
        binding.insulinShortRemoveButton.setOnClickListener(
                v -> setIndicatorRemoved(Indicator.INSULIN_SHORT, true));
        binding.insulinShortRestoreButton.setOnClickListener(
                v -> setIndicatorRemoved(Indicator.INSULIN_SHORT, false));
        binding.insulinLongRemoveButton.setOnClickListener(
                v -> setIndicatorRemoved(Indicator.INSULIN_LONG, true));
        binding.insulinLongRestoreButton.setOnClickListener(
                v -> setIndicatorRemoved(Indicator.INSULIN_LONG, false));
        binding.commentRemoveButton.setOnClickListener(
                v -> setIndicatorRemoved(Indicator.COMMENT, true));
        binding.commentRestoreButton.setOnClickListener(
                v -> setIndicatorRemoved(Indicator.COMMENT, false));

        configureErrorLayout(binding.timeInputLayout);
        configureErrorLayout(binding.sugarInputLayout);
        configureErrorLayout(binding.carbsInputLayout);
        configureErrorLayout(binding.insulinShortLayout);
        configureErrorLayout(binding.insulinLongLayout);
        configureErrorLayout(binding.commentInputLayout);
        installFieldFocusBackground(binding.sugarInput, binding.sugarInputLayout);
        installFieldFocusBackground(binding.carbsInput, binding.carbsInputLayout);
        installFieldFocusBackground(binding.insulinShortInput, binding.insulinShortLayout);
        installFieldFocusBackground(binding.insulinLongInput, binding.insulinLongLayout);
        defaultInputTextColor = binding.sugarInput.getTextColors();
        defaultSuffixTextColor = binding.sugarInputLayout.getSuffixTextColor();
        if (defaultSuffixTextColor == null) {
            defaultSuffixTextColor = ColorStateList.valueOf(MaterialColors.getColor(
                    binding.sugarInputLayout,
                    com.google.android.material.R.attr.colorOnSurfaceVariant));
        }
        commentPaddingStart = binding.commentInput.getPaddingStart();
        commentPaddingTop = binding.commentInput.getPaddingTop();
        commentPaddingEnd = binding.commentInput.getPaddingEnd();
        commentPaddingBottom = binding.commentInput.getPaddingBottom();
        commentExpandedMinHeight = binding.commentInput.getMinHeight();
        updateFieldBackground(binding.commentInputLayout, binding.commentInput.hasFocus());
        binding.commentInput.setOnFocusChangeListener((v, hasFocus) -> {
            updateFieldBackground(binding.commentInputLayout, hasFocus);
            setCommentExpanded(hasFocus);
            if (hasFocus) {
                scheduleScrollFocusedIntoView();
            }
        });

        binding.commentInput.setFilters(new InputFilter[]{
                new CodePointLengthFilter(DiaryRepository.MAX_COMMENT_LENGTH)
        });
        binding.sugarInput.setKeyListener(new DecimalKeyListener());
        binding.carbsInput.setKeyListener(new DecimalKeyListener());
        binding.insulinShortInput.setKeyListener(new DecimalKeyListener());
        binding.insulinLongInput.setKeyListener(new DecimalKeyListener());
        addFieldWatcher(binding.sugarInput, binding.sugarInputLayout,
                EntryActivity::isSugarInputValid);
        addFieldWatcher(binding.carbsInput, binding.carbsInputLayout,
                raw -> isWholeNumberValid(raw, 1, 999));
        addFieldWatcher(binding.insulinShortInput, binding.insulinShortLayout,
                raw -> isWholeNumberValid(raw, 1, 99));
        addFieldWatcher(binding.insulinLongInput, binding.insulinLongLayout,
                raw -> isWholeNumberValid(raw, 1, 99));
        binding.commentInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!commentExpanded && binding.commentInput.hasFocus()) {
                    setCommentExpanded(true);
                }
                updateCommentCounter();
                updateSaveState();
            }
        });
    }

    private void configureErrorLayout(TextInputLayout layout) {
        layout.setErrorEnabled(false);
        layout.setErrorIconDrawable((Drawable) null);
        layout.setErrorTextAppearance(
                com.google.android.material.R.style.TextAppearance_Material3_BodySmall);
        layout.setErrorTextColor(ColorStateList.valueOf(MaterialColors.getColor(
                layout, com.google.android.material.R.attr.colorError)));
    }

    private void installFieldFocusBackground(TextView input, TextInputLayout layout) {
        input.setOnFocusChangeListener((v, hasFocus) -> updateFieldBackground(layout, hasFocus));
        updateFieldBackground(layout, input.hasFocus());
    }

    private void updateFieldBackground(TextInputLayout layout, boolean focused) {
        layout.setBoxBackgroundColor(MaterialColors.getColor(layout, focused
                ? com.google.android.material.R.attr.colorSurfaceContainerLowest
                : com.google.android.material.R.attr.colorSurfaceContainer));
    }

    private void installFieldAccessibility(TextView input, @Nullable String hint) {
        ViewCompat.setAccessibilityDelegate(input, new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(
                    @NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                if (hint != null) {
                    info.setHintText(hint);
                }
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                    String error = fieldErrors.get(input);
                    if (error != null) {
                        CharSequence description = info.getContentDescription();
                        info.setContentDescription(description == null
                                || description.length() == 0
                                ? error
                                : description + ", " + error);
                    }
                }
            }
        });
    }

    private void setupScrollBehavior() {
        binding.scroll.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    if ((right - left) != (oldRight - oldLeft)
                            || (bottom - top) != (oldBottom - oldTop)) {
                        scheduleScrollFocusedIntoView();
                    }
                });
        binding.scrollContent.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    if ((right - left) != (oldRight - oldLeft)
                            || (bottom - top) != (oldBottom - oldTop)) {
                        scheduleScrollFocusedIntoView();
                    }
                });
        addAutoScrollLayoutListener(binding.sugarInputLayout);
        addAutoScrollLayoutListener(binding.carbsInputLayout);
        addAutoScrollLayoutListener(binding.insulinShortLayout);
        addAutoScrollLayoutListener(binding.insulinLongLayout);
        addAutoScrollLayoutListener(binding.commentInputLayout);

        focusChangeListener = (oldFocus, newFocus) -> {
            if (newFocus != null && isDescendantOf(binding.scrollContent, newFocus)) {
                scheduleScrollFocusedIntoView();
            }
        };
        binding.scroll.getViewTreeObserver().addOnGlobalFocusChangeListener(focusChangeListener);
    }

    private void setupAdaptiveInsulinSuffix() {
        binding.insulinRow.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    if ((right - left) != (oldRight - oldLeft)) {
                        updateAdaptiveInsulinSuffix();
                    }
                });
        binding.insulinRow.post(this::updateAdaptiveInsulinSuffix);
    }

    private void updateAdaptiveInsulinSuffix() {
        if (binding == null) {
            return;
        }
        int rowWidth = binding.insulinRow.getWidth();
        if (rowWidth <= 0) {
            return;
        }
        boolean shortVisible = binding.insulinShortColumn.getVisibility() == View.VISIBLE;
        boolean longVisible = binding.insulinLongColumn.getVisibility() == View.VISIBLE;
        int visibleCount = (shortVisible ? 1 : 0) + (longVisible ? 1 : 0);
        if (visibleCount == 0) {
            return;
        }
        int gap = getResources().getDimensionPixelSize(R.dimen.space_inner);
        int fieldWidth = visibleCount == 2 ? (rowWidth - gap) / 2 : rowWidth;
        if (shortVisible) {
            applyInsulinSuffixMode(binding.insulinShortLayout, binding.insulinShortInput,
                    binding.insulinShortSuffixFallback,
                    R.string.field_insulin_short_suffix, fieldWidth);
        }
        if (longVisible) {
            applyInsulinSuffixMode(binding.insulinLongLayout, binding.insulinLongInput,
                    binding.insulinLongSuffixFallback,
                    R.string.field_insulin_long_suffix, fieldWidth);
        }
    }

    private void applyInsulinSuffixMode(TextInputLayout layout, TextView input,
                                        TextView fallback, int suffixRes, int fieldWidth) {
        String suffix = getString(suffixRes);
        float suffixWidth = measureSuffixWidth(layout, fallback, suffix);
        float valueWidth = input.getPaint().measureText("99");
        float placeholderWidth = input.getPaint().measureText(
                getString(R.string.field_placeholder));
        valueWidth = Math.max(valueWidth, placeholderWidth);
        int reserve = getResources().getDimensionPixelSize(
                R.dimen.field_suffix_value_reserve);
        boolean external = shouldUseExternalSuffix(
                fieldWidth, suffixWidth, valueWidth, reserve);
        if (external) {
            if (layout.getSuffixText() != null) {
                layout.setSuffixText(null);
            }
            fallback.setVisibility(View.VISIBLE);
        } else {
            if (layout.getSuffixText() == null) {
                layout.setSuffixText(suffix);
            }
            fallback.setVisibility(View.GONE);
        }
        ColorStateList color = fieldErrors.containsKey(input)
                ? ColorStateList.valueOf(MaterialColors.getColor(
                        layout, com.google.android.material.R.attr.colorError))
                : defaultSuffixTextColor;
        if (color != null) {
            fallback.setTextColor(color);
        }
    }

    private float measureSuffixWidth(TextInputLayout layout, TextView fallback,
                                     String suffix) {
        boolean shortField = layout == binding.insulinShortLayout;
        int stored = shortField ? insulinShortSuffixWidthPx : insulinLongSuffixWidthPx;
        if (layout.getSuffixText() != null) {
            View suffixView = layout.findViewById(
                    com.google.android.material.R.id.textinput_suffix_text);
            if (suffixView != null && suffixView.getWidth() > 0) {
                stored = suffixView.getWidth();
                if (shortField) {
                    insulinShortSuffixWidthPx = stored;
                } else {
                    insulinLongSuffixWidthPx = stored;
                }
                return stored;
            }
        }
        if (stored > 0) {
            return stored;
        }
        fallback.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return Math.max(fallback.getMeasuredWidth(),
                fallback.getPaint().measureText(suffix));
    }

    static boolean shouldUseExternalSuffix(float fieldWidth, float suffixWidth,
                                           float valueWidth, float reserve) {
        return fieldWidth <= 0f
                || suffixWidth + valueWidth + reserve > fieldWidth;
    }

    private void scheduleScrollFocusedIntoView() {
        if (binding == null || isFinishing() || isDestroyed()) {
            return;
        }
        binding.scroll.removeCallbacks(scrollFocusRunnable);
        binding.scroll.post(scrollFocusRunnable);
    }

    private void addAutoScrollLayoutListener(View view) {
        view.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    if ((right - left) != (oldRight - oldLeft)
                            || (bottom - top) != (oldBottom - oldTop)
                            || top != oldTop || bottom != oldBottom) {
                        scheduleScrollFocusedIntoView();
                    }
                });
    }

    private void scrollFocusedIntoView() {
        if (binding == null || isFinishing() || isDestroyed()) {
            return;
        }
        View pending = pendingScrollTarget;
        if (pending != null) {
            if (pending.getVisibility() == View.VISIBLE) {
                if (!pending.isLaidOut() || pending.getHeight() <= 0) {
                    scheduleScrollFocusedIntoView();
                    return;
                }
                pendingScrollTarget = null;
                scrollViewIntoView(scrollTargetFor(pending));
                return;
            }
            pendingScrollTarget = null;
        }
        View focused = getCurrentFocus();
        if (focused == null || !isDescendantOf(binding.scrollContent, focused)) {
            return;
        }
        scrollViewIntoView(scrollTargetFor(focused));
    }

    private View scrollTargetFor(View view) {
        View target = view;
        View current = view;
        while (current != null && current != binding.scrollContent) {
            if (current instanceof TextInputLayout) {
                target = current;
            }
            ViewParent parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return target;
    }

    private void scrollViewIntoView(View target) {
        int[] targetLocation = new int[2];
        int[] scrollLocation = new int[2];
        target.getLocationOnScreen(targetLocation);
        binding.scroll.getLocationOnScreen(scrollLocation);
        int targetTop = targetLocation[1] - scrollLocation[1];
        int targetBottom = targetTop + target.getHeight();
        int visibleTop = getResources().getDimensionPixelSize(R.dimen.space_inner);
        int visibleBottom = binding.scroll.getHeight();
        if (visibleBottom <= visibleTop) {
            return;
        }
        int delta = 0;
        int visibleHeight = visibleBottom - visibleTop;
        if (target.getHeight() >= visibleHeight) {
            delta = targetBottom - visibleBottom;
        } else if (targetTop < visibleTop) {
            delta = targetTop - visibleTop;
        } else if (targetBottom > visibleBottom) {
            delta = targetBottom - visibleBottom;
        }
        if (delta != 0) {
            binding.scroll.smoothScrollBy(0, delta);
        }
    }

    private void scrollBlockIntoView(View target) {
        pendingScrollTarget = target;
        scheduleScrollFocusedIntoView();
    }

    private static boolean isDescendantOf(View ancestor, View view) {
        View current = view;
        while (current != null) {
            if (current == ancestor) {
                return true;
            }
            ViewParent parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return false;
    }

    private void addFieldWatcher(TextView input, TextInputLayout layout,
                                 FieldValidator validator) {
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (layout.getError() != null && validator.isValid(textOf(input).trim())) {
                    clearFieldError(layout, input);
                }
                updateSaveState();
            }
        });
    }

    private void populate() {
        Locale locale = appLocale();
        if (editing != null) {
            binding.titleText.setText(R.string.edit_entry_title);
            if (restoredState == null) {
                selectedTimestamp = editing.timestamp;
            }
            binding.timeBlock.setVisibility(View.VISIBLE);

            if (restoredState == null) {
                if (editing.sugar != null) {
                    binding.sugarBlock.setVisibility(View.VISIBLE);
                    binding.sugarInput.setText(FormatUtils.formatNumber(editing.sugar, locale));
                }
                if (editing.foodCarbs != null) {
                    binding.foodBlock.setVisibility(View.VISIBLE);
                    binding.carbsInput.setText(
                            FormatUtils.formatNumber(editing.foodCarbs, locale));
                }
                if (editing.insulinShort != null || editing.insulinLong != null) {
                    binding.insulinBlock.setVisibility(View.VISIBLE);
                    if (editing.insulinShort != null) {
                        binding.insulinShortInput.setText(
                                FormatUtils.formatNumber(editing.insulinShort, locale));
                    }
                    if (editing.insulinLong != null) {
                        binding.insulinLongInput.setText(
                                FormatUtils.formatNumber(editing.insulinLong, locale));
                    }
                }
                if (editing.hasComment()) {
                    binding.commentBlock.setVisibility(View.VISIBLE);
                    binding.commentInput.setText(editing.comment);
                }
            }
        } else {
            binding.titleText.setText(R.string.new_entry_title);
            if (restoredState == null) {
                if (getIntent().getBooleanExtra(EXTRA_ALL_BLOCKS, false)) {
                    binding.sugarBlock.setVisibility(View.VISIBLE);
                    binding.foodBlock.setVisibility(View.VISIBLE);
                    binding.insulinBlock.setVisibility(View.VISIBLE);
                    binding.commentBlock.setVisibility(View.VISIBLE);
                } else {
                    String initial = resolveInitialBlock(
                            getIntent().getStringExtra(EXTRA_INITIAL_BLOCK));
                    if (BLOCK_FOOD.equals(initial)) {
                        binding.foodBlock.setVisibility(View.VISIBLE);
                    } else if (BLOCK_INSULIN.equals(initial)) {
                        binding.insulinBlock.setVisibility(View.VISIBLE);
                    } else if (BLOCK_COMMENT.equals(initial)) {
                        binding.commentBlock.setVisibility(View.VISIBLE);
                        commentExpanded = true;
                        binding.commentInput.requestFocus();
                    } else {
                        binding.sugarBlock.setVisibility(View.VISIBLE);
                        binding.sugarInput.requestFocus();
                    }
                }
            }
        }
        if (restoredState != null) {
            binding.sugarBlock.setVisibility(restoredState.getInt(STATE_SUGAR_VISIBLE, View.GONE));
            binding.foodBlock.setVisibility(restoredState.getInt(STATE_FOOD_VISIBLE, View.GONE));
            binding.insulinBlock.setVisibility(restoredState.getInt(STATE_INSULIN_VISIBLE, View.GONE));
            binding.commentBlock.setVisibility(restoredState.getInt(STATE_COMMENT_VISIBLE, View.GONE));
        }
        if (editing != null) {
            updateTimeText();
        }
        updateRemoveButtonsVisibility();
        applyRemovalState();
        updateCommentCounter();
        updateBlockControls();
        updateSaveState();
        restoredState = null;
        applyCommentExpanded(commentExpanded);
        scheduleScrollFocusedIntoView();
    }

    private void setCommentExpanded(boolean expanded) {
        commentExpanded = expanded;
        applyCommentExpanded(expanded);
    }

    private void applyCommentExpanded(boolean expanded) {
        if (binding == null) {
            return;
        }
        int collapsedHeight = getResources().getDimensionPixelSize(R.dimen.touch_target);
        int expandedMinHeight = commentExpandedMinHeight > 0
                ? commentExpandedMinHeight
                : getResources().getDimensionPixelSize(R.dimen.comment_expanded_min_height);
        ViewGroup.LayoutParams params = binding.commentInput.getLayoutParams();
        if (expanded) {
            binding.commentChevron.setVisibility(View.GONE);
            binding.commentInput.setMaxLines(5);
            binding.commentInput.setHorizontallyScrolling(false);
            binding.commentInput.setEllipsize(null);
            binding.commentInput.setGravity(Gravity.TOP | Gravity.START);
            binding.commentInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            binding.commentInput.setMinHeight(expandedMinHeight);
            binding.commentInput.setPaddingRelative(commentPaddingStart, commentPaddingTop,
                    commentPaddingEnd, commentPaddingBottom);
            if (params != null) {
                params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                binding.commentInput.setLayoutParams(params);
            }
        } else {
            binding.commentChevron.setVisibility(View.VISIBLE);
            binding.commentInput.setMaxLines(1);
            binding.commentInput.setHorizontallyScrolling(false);
            binding.commentInput.setEllipsize(TextUtils.TruncateAt.END);
            binding.commentInput.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            binding.commentInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            binding.commentInput.setMinHeight(collapsedHeight);
            int collapsedEnd = Math.max(commentPaddingEnd,
                    getResources().getDimensionPixelSize(
                            R.dimen.comment_collapsed_padding_end));
            binding.commentInput.setPaddingRelative(commentPaddingStart, 0,
                    collapsedEnd, 0);
            if (params != null) {
                params.height = collapsedHeight;
                binding.commentInput.setLayoutParams(params);
            }
        }
        binding.commentInput.requestLayout();
        binding.commentInputLayout.requestLayout();
    }

    private void updateCommentCounter() {
        String text = textOf(binding.commentInput);
        if (text.isEmpty()) {
            binding.commentCounter.setVisibility(View.GONE);
            return;
        }
        binding.commentCounter.setText(getString(R.string.comment_counter,
                DiaryRepository.commentLength(text), DiaryRepository.MAX_COMMENT_LENGTH));
        binding.commentCounter.setVisibility(editing != null ? View.VISIBLE : View.GONE);
    }

    private void updateBlockControls() {
        boolean sugarVisible = binding.sugarBlock.getVisibility() == View.VISIBLE;
        boolean foodVisible = binding.foodBlock.getVisibility() == View.VISIBLE;
        boolean insulinVisible = binding.insulinBlock.getVisibility() == View.VISIBLE;
        boolean commentVisible = binding.commentBlock.getVisibility() == View.VISIBLE;
        boolean showActions = shouldShowActionsRow(
                sugarVisible, foodVisible, insulinVisible, commentVisible);
        binding.actionsRow.setVisibility(showActions ? View.VISIBLE : View.GONE);
    }

    static boolean shouldShowActionsRow(boolean sugarVisible, boolean foodVisible,
                                        boolean insulinVisible, boolean commentVisible) {
        return !(sugarVisible && foodVisible && insulinVisible && commentVisible);
    }

    private void updateRemoveButtonsVisibility() {
        boolean editingMode = editing != null;
        binding.deleteButton.setVisibility(editingMode ? View.VISIBLE : View.GONE);
        binding.sugarRemoveButton.setVisibility(
                editingMode && !sugarRemoved ? View.VISIBLE : View.GONE);
        binding.foodRemoveButton.setVisibility(
                editingMode && !foodRemoved ? View.VISIBLE : View.GONE);
        binding.insulinShortRemoveButton.setVisibility(
                editingMode && !insulinShortRemoved ? View.VISIBLE : View.GONE);
        binding.insulinLongRemoveButton.setVisibility(
                editingMode && !insulinLongRemoved ? View.VISIBLE : View.GONE);
        binding.commentRemoveButton.setVisibility(
                editingMode && !commentRemoved ? View.VISIBLE : View.GONE);
    }

    private void applyRemovalState() {
        binding.sugarRow.setVisibility(sugarRemoved ? View.GONE : View.VISIBLE);
        binding.sugarRemovedRow.setVisibility(sugarRemoved ? View.VISIBLE : View.GONE);
        binding.foodRow.setVisibility(foodRemoved ? View.GONE : View.VISIBLE);
        binding.foodRemovedRow.setVisibility(foodRemoved ? View.VISIBLE : View.GONE);
        binding.insulinShortLayout.setVisibility(
                insulinShortRemoved ? View.GONE : View.VISIBLE);
        binding.insulinLongLayout.setVisibility(
                insulinLongRemoved ? View.GONE : View.VISIBLE);
        binding.insulinShortColumn.setVisibility(
                insulinShortRemoved ? View.GONE : View.VISIBLE);
        binding.insulinLongColumn.setVisibility(
                insulinLongRemoved ? View.GONE : View.VISIBLE);
        binding.insulinRow.setVisibility(
                insulinShortRemoved && insulinLongRemoved ? View.GONE : View.VISIBLE);
        binding.insulinShortRemovedRow.setVisibility(
                insulinShortRemoved ? View.VISIBLE : View.GONE);
        binding.insulinLongRemovedRow.setVisibility(
                insulinLongRemoved ? View.VISIBLE : View.GONE);
        binding.commentRow.setVisibility(commentRemoved ? View.GONE : View.VISIBLE);
        binding.commentRemovedRow.setVisibility(commentRemoved ? View.VISIBLE : View.GONE);
        binding.insulinShortRemoveContainer.setVisibility(
                insulinShortRemoved ? View.GONE : View.VISIBLE);
        binding.insulinLongRemoveContainer.setVisibility(
                insulinLongRemoved ? View.GONE : View.VISIBLE);
        binding.insulinRemoveSpacer.setVisibility(
                insulinShortRemoved || insulinLongRemoved ? View.GONE : View.VISIBLE);
        binding.insulinFieldSpacer.setVisibility(
                insulinShortRemoved || insulinLongRemoved ? View.GONE : View.VISIBLE);
        boolean insulinRowVisible = !(insulinShortRemoved && insulinLongRemoved);
        int gap = getResources().getDimensionPixelSize(R.dimen.space_inner);
        setTopMargin(binding.insulinShortRemovedRow, insulinRowVisible ? gap : 0);
        setTopMargin(binding.insulinLongRemovedRow,
                insulinRowVisible || insulinShortRemoved ? gap : 0);
        updateRemoveButtonsVisibility();
        updateAdaptiveInsulinSuffix();
    }

    private void applyEditRemoveButtonLayout() {
        int touchTarget = getResources().getDimensionPixelSize(R.dimen.touch_target);
        int shift = getResources().getDimensionPixelSize(R.dimen.entry_label_row_shift);
        int stack = getResources().getDimensionPixelSize(R.dimen.space_stack);
        int inner = getResources().getDimensionPixelSize(R.dimen.space_inner);
        setTopMargin(binding.sugarBlock, stack - shift);
        setTopMargin(binding.foodBlock, stack - shift);
        setTopMargin(binding.insulinBlock, stack - shift);
        setTopMargin(binding.commentBlock, stack - shift);
        configureEditLabelRow(binding.sugarLabelRow, touchTarget, inner - shift);
        configureEditLabelRow(binding.foodLabelRow, touchTarget, inner - shift);
        configureEditLabelRow(binding.insulinLabelRow, touchTarget, inner - shift);
        configureEditLabelRow(binding.commentLabelRow, touchTarget, inner - shift);
        binding.insulinCaptionRow.setMinimumHeight(touchTarget);
    }

    private static void configureEditLabelRow(View row, int minHeight, int bottomMargin) {
        row.setMinimumHeight(minHeight);
        ViewGroup.LayoutParams params = row.getLayoutParams();
        if (params instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) params;
            if (margins.bottomMargin != bottomMargin) {
                margins.bottomMargin = bottomMargin;
                row.setLayoutParams(params);
            }
        }
    }

    private static void setTopMargin(View view, int topMargin) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params instanceof ViewGroup.MarginLayoutParams
                && ((ViewGroup.MarginLayoutParams) params).topMargin != topMargin) {
            ((ViewGroup.MarginLayoutParams) params).topMargin = topMargin;
            view.setLayoutParams(params);
        }
    }

    private void setIndicatorRemoved(Indicator indicator, boolean removed) {
        switch (indicator) {
            case SUGAR:
                sugarRemoved = removed;
                if (removed) {
                    clearFieldError(binding.sugarInputLayout, binding.sugarInput);
                }
                break;
            case FOOD:
                foodRemoved = removed;
                if (removed) {
                    clearFieldError(binding.carbsInputLayout, binding.carbsInput);
                }
                break;
            case INSULIN_SHORT:
                insulinShortRemoved = removed;
                if (removed) {
                    clearFieldError(binding.insulinShortLayout, binding.insulinShortInput);
                }
                break;
            case INSULIN_LONG:
                insulinLongRemoved = removed;
                if (removed) {
                    clearFieldError(binding.insulinLongLayout, binding.insulinLongInput);
                }
                break;
            case COMMENT:
                commentRemoved = removed;
                break;
            default:
                break;
        }
        applyRemovalState();
        updateSaveState();
        if (editing != null) {
            View focusTarget = removed
                    ? restoreButtonFor(indicator)
                    : inputFor(indicator);
            if (focusTarget != null) {
                focusForAccessibility(focusTarget,
                        getString(removed
                                ? restoreLabelFor(indicator)
                                : indicatorLabelFor(indicator)));
            }
        }
    }

    private void focusForAccessibility(View target, @Nullable CharSequence announcement) {
        target.post(() -> {
            target.requestFocus();
            target.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
            ViewCompat.performAccessibilityAction(target,
                    AccessibilityNodeInfoCompat.ACTION_ACCESSIBILITY_FOCUS, null);
            if (announcement != null && announcement.length() > 0) {
                target.announceForAccessibility(announcement);
            }
        });
    }

    private int restoreLabelFor(Indicator indicator) {
        switch (indicator) {
            case SUGAR:
                return R.string.restore_sugar_indicator;
            case FOOD:
                return R.string.restore_food_indicator;
            case INSULIN_SHORT:
                return R.string.restore_insulin_short_indicator;
            case INSULIN_LONG:
                return R.string.restore_insulin_long_indicator;
            case COMMENT:
                return R.string.restore_comment_indicator;
            default:
                return R.string.restore_indicator;
        }
    }

    private int indicatorLabelFor(Indicator indicator) {
        switch (indicator) {
            case SUGAR:
                return R.string.indicator_sugar;
            case FOOD:
                return R.string.indicator_food;
            case INSULIN_SHORT:
                return R.string.indicator_insulin_short;
            case INSULIN_LONG:
                return R.string.indicator_insulin_long;
            case COMMENT:
                return R.string.indicator_comment;
            default:
                return R.string.indicator_insulin;
        }
    }

    private View restoreButtonFor(Indicator indicator) {
        switch (indicator) {
            case SUGAR:
                return binding.sugarRestoreButton;
            case FOOD:
                return binding.foodRestoreButton;
            case INSULIN_SHORT:
                return binding.insulinShortRestoreButton;
            case INSULIN_LONG:
                return binding.insulinLongRestoreButton;
            case COMMENT:
                return binding.commentRestoreButton;
            default:
                return null;
        }
    }

    private View inputFor(Indicator indicator) {
        switch (indicator) {
            case SUGAR:
                return binding.sugarInput;
            case FOOD:
                return binding.carbsInput;
            case INSULIN_SHORT:
                return binding.insulinShortInput;
            case INSULIN_LONG:
                return binding.insulinLongInput;
            case COMMENT:
                return binding.commentInput;
            default:
                return null;
        }
    }

    private void updateSaveState() {
        binding.saveButton.setEnabled(!saving);
    }

    static boolean hasAnyValue(boolean sugarVisible, boolean sugarRemoved, String sugar,
                               boolean foodVisible, boolean foodRemoved, String food,
                               boolean insulinVisible, boolean insulinShortRemoved,
                               String insulinShort, boolean insulinLongRemoved,
                               String insulinLong, boolean commentVisible,
                               boolean commentRemoved, String comment) {
        if (sugarVisible && !sugarRemoved && !isBlankNumericInput(sugar)) {
            return true;
        }
        if (foodVisible && !foodRemoved && !isBlankNumericInput(food)) {
            return true;
        }
        if (insulinVisible
                && ((!insulinShortRemoved && !isBlankNumericInput(insulinShort))
                    || (!insulinLongRemoved && !isBlankNumericInput(insulinLong)))) {
            return true;
        }
        return commentVisible && !commentRemoved
                && DiaryRepository.normalizeComment(comment) != null;
    }

    private static boolean isBlankNumericInput(@Nullable String value) {
        return value == null || value.trim().isEmpty();
    }

    private void showDateTimePicker() {
        if (isFinishing() || isDestroyed()
                || (dateTimeDialog != null && dateTimeDialog.isShowing())) {
            return;
        }
        final ZoneId zoneId = timeZone.toZoneId();
        final ZonedDateTime initialSelection =
                Instant.ofEpochMilli(selectedTimestamp).atZone(zoneId);
        final int[] pickedDate = {
                initialSelection.getYear(),
                initialSelection.getMonthValue() - 1,
                initialSelection.getDayOfMonth()
        };
        DatePickerDialog dateDialog = createDatePickerDialog(
                (view, year, month, dayOfMonth) -> {
                    pickedDate[0] = year;
                    pickedDate[1] = month;
                    pickedDate[2] = dayOfMonth;
                    TimePickerDialog timeDialog = new TimePickerDialog(this,
                            (timeView, hourOfDay, minute) -> {
                                if (isFinishing() || isDestroyed()) {
                                    return;
                                }
                                long timestamp = LocalTimeUtils.resolveLocalTimestamp(timeZone,
                                        year, month, dayOfMonth, hourOfDay, minute);
                                if (timestamp < 0L) {
                                    Toast.makeText(this, R.string.time_error_past,
                                            Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                selectedTimestamp = timestamp;
                                updateTimeText();
                            },
                            initialSelection.getHour(),
                            initialSelection.getMinute(),
                            true);
                    dateTimeDialog = timeDialog;
                    timeDialog.setOnDismissListener(d -> {
                        if (dateTimeDialog == d) {
                            dateTimeDialog = null;
                        }
                    });
                    timeDialog.show();
                },
                pickedDate[0],
                pickedDate[1],
                pickedDate[2]);
        dateTimeDialog = dateDialog;
        dateDialog.setOnDismissListener(d -> {
            if (dateTimeDialog == d) {
                dateTimeDialog = null;
            }
        });
        dateDialog.getDatePicker().setMinDate(
                LocalTimeUtils.minSelectableDateMillis(timeZone, TimeZone.getDefault()));
        dateDialog.show();
    }

    private DatePickerDialog createDatePickerDialog(
            DatePickerDialog.OnDateSetListener listener, int year, int month, int day) {
        Locale locale = appLocale();
        Locale previous = Locale.getDefault();
        boolean changed = !locale.equals(previous);
        if (changed) {
            // The platform picker creates its calendar from the default locale.
            // Use the app locale so Thai Buddhist and Japanese Imperial device
            // calendars cannot shift the selected year.
            Locale.setDefault(locale);
        }
        try {
            return new DatePickerDialog(this, listener, year, month, day);
        } finally {
            if (changed) {
                Locale.setDefault(previous);
            }
        }
    }

    private void updateTimeText() {
        String value = FormatUtils.formatDateTime(this, selectedTimestamp, timeZone);
        binding.timeInput.setText(value);
        binding.timeInput.setContentDescription(
                getString(R.string.time_field_desc, value));
    }

    private Locale appLocale() {
        android.os.LocaleList locales = getResources().getConfiguration().getLocales();
        if (!locales.isEmpty() && locales.get(0) != null) {
            return locales.get(0);
        }
        return Locale.getDefault();
    }

    private void showAddIndicatorSheet() {
        if (isFinishing() || isDestroyed()
                || (addIndicatorDialog != null && addIndicatorDialog.isShowing())) {
            return;
        }
        BottomSheetDialog dialog = AddIndicatorSheet.show(this, R.string.add_to_entry,
                false, new AddIndicatorSheet.Listener() {
                    @Override
                    public void onAdd(String block) {
                        if (isFinishing() || isDestroyed()
                                || AddIndicatorSheet.FULL_ENTRY.equals(block)) {
                            return;
                        }
                        addBlock(block);
                    }

                    @Override
                    public boolean isAdded(String block) {
                        if (binding == null) {
                            return false;
                        }
                        if (BLOCK_SUGAR.equals(block)) {
                            return binding.sugarBlock.getVisibility() == View.VISIBLE;
                        }
                        if (BLOCK_FOOD.equals(block)) {
                            return binding.foodBlock.getVisibility() == View.VISIBLE;
                        }
                        if (BLOCK_INSULIN.equals(block)) {
                            return binding.insulinBlock.getVisibility() == View.VISIBLE;
                        }
                        return binding.commentBlock.getVisibility() == View.VISIBLE;
                    }
                });
        addIndicatorDialog = dialog;
        if (dialog != null) {
            dialog.setOnDismissListener(d -> {
                if (addIndicatorDialog == d) {
                    addIndicatorDialog = null;
                }
            });
        }
    }

    private void addBlock(String block) {
        View target;
        TextView input;
        int labelRes;
        View scrollTarget;
        if (BLOCK_SUGAR.equals(block)) {
            target = binding.sugarBlock;
            input = binding.sugarInput;
            labelRes = R.string.indicator_sugar;
            scrollTarget = input;
        } else if (BLOCK_FOOD.equals(block)) {
            target = binding.foodBlock;
            input = binding.carbsInput;
            labelRes = R.string.indicator_food;
            scrollTarget = target;
        } else if (BLOCK_COMMENT.equals(block)) {
            target = binding.commentBlock;
            input = binding.commentInput;
            labelRes = R.string.indicator_comment;
            scrollTarget = input;
        } else {
            target = binding.insulinBlock;
            input = binding.insulinShortInput;
            labelRes = R.string.insulin_label;
            scrollTarget = target;
        }
        target.setVisibility(View.VISIBLE);
        if (BLOCK_COMMENT.equals(block)) {
            setCommentExpanded(true);
        }
        updateBlockControls();
        updateSaveState();
        focusBlockInput(input, labelRes, false);
        scrollBlockIntoView(scrollTarget);
    }

    private void addAllBlocks() {
        binding.sugarBlock.setVisibility(View.VISIBLE);
        binding.foodBlock.setVisibility(View.VISIBLE);
        binding.insulinBlock.setVisibility(View.VISIBLE);
        binding.commentBlock.setVisibility(View.VISIBLE);
        updateBlockControls();
        updateSaveState();
    }

    private void focusBlockInput(TextView input, int labelRes, boolean hideKeyboard) {
        final String label = getString(labelRes);
        input.post(() -> {
            input.requestFocus();
            input.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
            ViewCompat.performAccessibilityAction(input,
                    AccessibilityNodeInfoCompat.ACTION_ACCESSIBILITY_FOCUS, null);
            input.announceForAccessibility(label);
            if (hideKeyboard) {
                InputMethodManager inputMethodManager =
                        (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (inputMethodManager != null) {
                    inputMethodManager.hideSoftInputFromWindow(
                            binding.getRoot().getWindowToken(), 0);
                }
            }
        });
    }

    private void save() {
        if (saving) {
            return;
        }
        clearFieldError(binding.sugarInputLayout, binding.sugarInput);
        clearFieldError(binding.carbsInputLayout, binding.carbsInput);
        clearFieldError(binding.insulinShortLayout, binding.insulinShortInput);
        clearFieldError(binding.insulinLongLayout, binding.insulinLongInput);

        if (editId >= 0 && selectedTimestamp < 0L) {
            Toast.makeText(this, R.string.time_error_past, Toast.LENGTH_SHORT).show();
            return;
        }

        boolean valid = true;
        TextView firstInvalidInput = null;
        int firstInvalidMessageRes = 0;

        Double sugar = null;
        if (binding.sugarBlock.getVisibility() == View.VISIBLE && !sugarRemoved) {
            String raw = textOf(binding.sugarInput).trim();
            if (!raw.isEmpty()) {
                if (!isSugarInputValid(raw)) {
                    setFieldError(binding.sugarInputLayout, binding.sugarInput,
                            R.string.sugar_error_range);
                    if (firstInvalidInput == null) {
                        firstInvalidInput = binding.sugarInput;
                        firstInvalidMessageRes = R.string.sugar_error_range;
                    }
                    valid = false;
                    if (firstInvalidInput == null) {
                        firstInvalidInput = binding.sugarInput;
                    }
                } else {
                    sugar = FormatUtils.parseNumber(raw);
                }
            }
        }

        Double foodCarbs = null;
        if (binding.foodBlock.getVisibility() == View.VISIBLE && !foodRemoved) {
            String raw = textOf(binding.carbsInput).trim();
            if (!raw.isEmpty()) {
                if (!isWholeNumberValid(raw, 1, 999)) {
                    setFieldError(binding.carbsInputLayout, binding.carbsInput,
                            R.string.food_error);
                    if (firstInvalidInput == null) {
                        firstInvalidInput = binding.carbsInput;
                        firstInvalidMessageRes = R.string.food_error;
                    }
                    valid = false;
                    if (firstInvalidInput == null) {
                        firstInvalidInput = binding.carbsInput;
                    }
                } else {
                    foodCarbs = FormatUtils.parseNumber(raw);
                }
            }
        }

        Double insulinShort = null;
        Double insulinLong = null;
        if (binding.insulinBlock.getVisibility() == View.VISIBLE) {
            if (!insulinShortRemoved) {
                String shortRaw = textOf(binding.insulinShortInput).trim();
                if (!shortRaw.isEmpty()) {
                    if (!isWholeNumberValid(shortRaw, 1, 99)) {
                        setFieldError(binding.insulinShortLayout, binding.insulinShortInput,
                                R.string.insulin_error_range);
                        if (firstInvalidInput == null) {
                            firstInvalidInput = binding.insulinShortInput;
                            firstInvalidMessageRes = R.string.insulin_error_range;
                        }
                        valid = false;
                        if (firstInvalidInput == null) {
                            firstInvalidInput = binding.insulinShortInput;
                        }
                    } else {
                        insulinShort = FormatUtils.parseNumber(shortRaw);
                    }
                }
            }
            if (!insulinLongRemoved) {
                String longRaw = textOf(binding.insulinLongInput).trim();
                if (!longRaw.isEmpty()) {
                    if (!isWholeNumberValid(longRaw, 1, 99)) {
                        setFieldError(binding.insulinLongLayout, binding.insulinLongInput,
                                R.string.insulin_error_range);
                        if (firstInvalidInput == null) {
                            firstInvalidInput = binding.insulinLongInput;
                            firstInvalidMessageRes = R.string.insulin_error_range;
                        }
                        valid = false;
                        if (firstInvalidInput == null) {
                            firstInvalidInput = binding.insulinLongInput;
                        }
                    } else {
                        insulinLong = FormatUtils.parseNumber(longRaw);
                    }
                }
            }
        }

        String comment = null;
        if (binding.commentBlock.getVisibility() == View.VISIBLE && !commentRemoved) {
            comment = DiaryRepository.normalizeComment(textOf(binding.commentInput));
            if (comment != null
                    && DiaryRepository.commentLength(comment) > DiaryRepository.MAX_COMMENT_LENGTH) {
                return;
            }
        }

        if (!valid) {
            focusInvalidField(firstInvalidInput, firstInvalidMessageRes);
            scheduleScrollFocusedIntoView();
            return;
        }
        if (sugar == null && foodCarbs == null && insulinShort == null && insulinLong == null
                && comment == null) {
            return;
        }

        saving = true;
        binding.saveButton.setEnabled(false);

        EntryRecord record = editing != null ? editing.copy() : new EntryRecord();
        record.timestamp = editId < 0 ? System.currentTimeMillis() : selectedTimestamp;
        record.sugar = sugar;
        record.foodCarbs = foodCarbs;
        record.insulinShort = insulinShort;
        record.insulinLong = insulinLong;
        record.comment = comment;

        if (editId >= 0) {
            EntryRecord saved = null;
            try {
                if (repository.updateEntry(record) > 0) {
                    saved = repository.getEntry(editId);
                }
            } catch (RuntimeException ignored) {
                // Report the failure to the user below.
            }
            if (saved != null) {
                setResult(RESULT_OK, UndoState.resultIntent(UndoState.ACTION_EDITED,
                        UndoState.fingerprint(saved)));
                finish();
                return;
            }
            savedFailed();
        } else {
            try {
                repository.insertEntry(record);
            } catch (RuntimeException e) {
                savedFailed();
                return;
            }
            setResult(RESULT_OK);
            Toast.makeText(this, R.string.record_saved, Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void savedFailed() {
        saving = false;
        updateSaveState();
        Toast.makeText(this, R.string.record_save_failed, Toast.LENGTH_SHORT).show();
    }

    private void attemptClose() {
        if (editing == null || !hasUnsavedChanges() || repository.isSkipDiscardConfirmation()) {
            finish();
            return;
        }
        showDiscardConfirmationDialog();
    }

    private boolean hasUnsavedChanges() {
        if (editing == null) {
            return false;
        }
        if (selectedTimestamp != editing.timestamp) {
            return true;
        }
        if ((sugarRemoved && editing.sugar != null)
                || (foodRemoved && editing.foodCarbs != null)
                || (insulinShortRemoved && editing.insulinShort != null)
                || (insulinLongRemoved && editing.insulinLong != null)
                || (commentRemoved && editing.hasComment())) {
            return true;
        }
        if (isBlockChanged(binding.sugarBlock, editing.sugar != null)
                || isBlockChanged(binding.foodBlock, editing.foodCarbs != null)
                || isBlockChanged(binding.insulinBlock,
                editing.insulinShort != null || editing.insulinLong != null)
                || isBlockChanged(binding.commentBlock, editing.hasComment())) {
            return true;
        }
        if (isVisible(binding.sugarBlock)
                && numericFieldChanged(binding.sugarInput, editing.sugar,
                EntryActivity::isSugarInputValid)) {
            return true;
        }
        if (isVisible(binding.foodBlock)
                && numericFieldChanged(binding.carbsInput, editing.foodCarbs,
                raw -> isWholeNumberValid(raw, 1, 999))) {
            return true;
        }
        if (isVisible(binding.insulinBlock)) {
            if (numericFieldChanged(binding.insulinShortInput, editing.insulinShort,
                    raw -> isWholeNumberValid(raw, 1, 99))
                    || numericFieldChanged(binding.insulinLongInput, editing.insulinLong,
                    raw -> isWholeNumberValid(raw, 1, 99))) {
                return true;
            }
        }
        return isVisible(binding.commentBlock)
                && commentChanged(binding.commentInput, editing.comment);
    }

    private static boolean isVisible(View view) {
        return view.getVisibility() == View.VISIBLE;
    }

    private static boolean isBlockChanged(View block, boolean originallyVisible) {
        return isVisible(block) != originallyVisible;
    }

    private static boolean numericFieldChanged(TextView input, Double original,
                                               FieldValidator validator) {
        String raw = textOf(input).trim();
        if (raw.isEmpty()) {
            return original != null;
        }
        if (!validator.isValid(raw)) {
            return true;
        }
        Double parsed = FormatUtils.parseNumber(raw);
        if (parsed == null || original == null) {
            return true;
        }
        return Math.abs(parsed - original) > 1e-9;
    }

    private static boolean commentChanged(TextView input, String original) {
        String current = DiaryRepository.normalizeComment(textOf(input));
        String baseline = DiaryRepository.normalizeComment(original);
        if (current == null) {
            return baseline != null;
        }
        return !current.equals(baseline);
    }

    private void showDiscardConfirmationDialog() {
        if (isFinishing() || isDestroyed()
                || (discardDialog != null && discardDialog.isShowing())) {
            return;
        }
        View content = getLayoutInflater().inflate(R.layout.dialog_discard_confirm, null);
        CheckBox dontAskAgain = content.findViewById(R.id.dontAskAgainCheckBox);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.discard_confirm_title)
                .setMessage(R.string.discard_confirm_message)
                .setView(content)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_discard, (d, which) -> {
                    if (dontAskAgain.isChecked()) {
                        repository.setSkipDiscardConfirmation(true);
                    }
                    finish();
                })
                .create();
        discardDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (discardDialog == d) {
                discardDialog = null;
            }
        });
        configureDialogButtonsOnShow(dialog, true);
        dialog.show();
    }

    private void confirmDelete() {
        if (editId < 0 || editing == null || isFinishing() || isDestroyed()
                || (deleteDialog != null && deleteDialog.isShowing())) {
            return;
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_confirm_title)
                .setMessage(R.string.delete_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (d, which) -> {
                    boolean deleted = false;
                    try {
                        deleted = repository.deleteEntry(editId) > 0;
                    } catch (RuntimeException ignored) {
                        // Report the failure to the user below.
                    }
                    if (deleted) {
                        setResult(RESULT_OK, UndoState.resultIntent(UndoState.ACTION_DELETED));
                        finish();
                    } else {
                        Toast.makeText(this, R.string.record_delete_failed, Toast.LENGTH_SHORT)
                                .show();
                    }
                })
                .create();
        deleteDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (deleteDialog == d) {
                deleteDialog = null;
            }
        });
        configureDialogButtonsOnShow(dialog, false);
        dialog.show();
    }

    private void configureDialogButtonsOnShow(AlertDialog dialog, boolean customContent) {
        dialog.setOnShowListener(d -> {
            Window window = dialog.getWindow();
            if (window != null) {
                int maxWidth = getResources().getDimensionPixelSize(
                        R.dimen.entry_dialog_max_width);
                int margin = getResources().getDimensionPixelSize(R.dimen.space_screen);
                int screenWidth = getResources().getDisplayMetrics().widthPixels;
                int width = Math.min(maxWidth, Math.max(0, screenWidth - 2 * margin));
                window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            int touchTarget = getResources().getDimensionPixelSize(R.dimen.touch_target);
            int[] buttonIds = {
                    AlertDialog.BUTTON_POSITIVE,
                    AlertDialog.BUTTON_NEGATIVE,
                    AlertDialog.BUTTON_NEUTRAL
            };
            for (int buttonId : buttonIds) {
                Button button = dialog.getButton(buttonId);
                if (button == null) {
                    continue;
                }
                button.setAllCaps(false);
                button.setMinimumHeight(touchTarget);
                button.setMinimumWidth(touchTarget);
            }
            Button negative = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            if (negative != null) {
                negative.setTextColor(MaterialColors.getColor(negative,
                        com.google.android.material.R.attr.colorPrimary));
            }
            Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (positive != null) {
                positive.setTextColor(MaterialColors.getColor(positive,
                        com.google.android.material.R.attr.colorError));
            }
            if (customContent) {
                View message = dialog.findViewById(android.R.id.message);
                if (message instanceof TextView) {
                    TextView messageView = (TextView) message;
                    messageView.setPadding(messageView.getPaddingLeft(),
                            messageView.getPaddingTop(), messageView.getPaddingRight(), 0);
                }
            }
        });
    }

    private static final Pattern SUGAR_INPUT_PATTERN =
            Pattern.compile("[0-9]+([.,][0-9])?");
    private static final Pattern WHOLE_INPUT_PATTERN =
            Pattern.compile("[0-9]+");

    private static boolean isSugarInputValid(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty()) {
            return true;
        }
        if (!SUGAR_INPUT_PATTERN.matcher(trimmed).matches()) {
            return false;
        }
        Double parsed = FormatUtils.parseNumber(trimmed);
        return parsed != null && parsed >= 0.5 && parsed <= 35;
    }

    private static boolean isWholeNumberValid(String raw, int min, int max) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty()) {
            return true;
        }
        if (!WHOLE_INPUT_PATTERN.matcher(trimmed).matches()) {
            return false;
        }
        Double parsed = FormatUtils.parseNumber(trimmed);
        return parsed != null && parsed >= min && parsed <= max;
    }

    private void focusInvalidField(@Nullable TextView input, int messageRes) {
        if (input == null) {
            return;
        }
        final String message = getString(messageRes);
        input.post(() -> {
            input.requestFocus();
            input.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
            ViewCompat.performAccessibilityAction(input,
                    AccessibilityNodeInfoCompat.ACTION_ACCESSIBILITY_FOCUS, null);
            input.announceForAccessibility(message);
        });
    }

    private void setFieldError(TextInputLayout layout, TextView input, int messageRes) {
        int errorColor = MaterialColors.getColor(
                layout, com.google.android.material.R.attr.colorError);
        Drawable icon = ContextCompat.getDrawable(this, R.drawable.ic_error);
        String message = getString(messageRes);
        SpannableString errorText = new SpannableString(" " + message);
        int iconWidth = 0;
        if (icon != null) {
            icon = DrawableCompat.wrap(icon).mutate();
            DrawableCompat.setTint(icon, errorColor);
            int size = getResources().getDimensionPixelSize(R.dimen.error_icon_size);
            int padding = getResources().getDimensionPixelSize(R.dimen.error_icon_padding);
            icon.setBounds(0, 0, size, size);
            iconWidth = size + padding;
            errorText.setSpan(new ErrorIconSpan(icon, padding), 0, 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (iconWidth > 0) {
            errorText.setSpan(new LeadingMarginSpan.Standard(0, iconWidth), 0,
                    errorText.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        layout.setErrorEnabled(true);
        layout.setBoxStrokeWidthResource(R.dimen.field_stroke_width_error);
        layout.setError(errorText);
        input.setTextColor(errorColor);
        layout.setSuffixTextColor(ColorStateList.valueOf(errorColor));
        TextView suffixFallback = suffixFallbackFor(layout);
        if (suffixFallback != null) {
            suffixFallback.setTextColor(errorColor);
        }
        fieldErrors.put(input, message);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            input.setStateDescription(message);
        } else {
            input.sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
        }
    }

    private void clearFieldError(TextInputLayout layout, TextView input) {
        layout.setError(null);
        layout.setErrorEnabled(false);
        layout.setBoxStrokeWidthResource(R.dimen.field_stroke_width);
        if (defaultInputTextColor != null) {
            input.setTextColor(defaultInputTextColor);
        }
        if (defaultSuffixTextColor != null) {
            layout.setSuffixTextColor(defaultSuffixTextColor);
            TextView suffixFallback = suffixFallbackFor(layout);
            if (suffixFallback != null) {
                suffixFallback.setTextColor(defaultSuffixTextColor);
            }
        }
        fieldErrors.remove(input);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            input.setStateDescription(null);
        } else {
            input.sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
        }
    }

    @Nullable
    private TextView suffixFallbackFor(TextInputLayout layout) {
        if (binding == null) {
            return null;
        }
        if (layout == binding.insulinShortLayout) {
            return binding.insulinShortSuffixFallback;
        }
        if (layout == binding.insulinLongLayout) {
            return binding.insulinLongSuffixFallback;
        }
        return null;
    }

    private static final class ErrorIconSpan extends ImageSpan {
        private final int endPadding;

        ErrorIconSpan(Drawable drawable, int endPadding) {
            super(drawable);
            this.endPadding = endPadding;
        }

        @Override
        public int getSize(@NonNull Paint paint, CharSequence text, int start, int end,
                           Paint.FontMetricsInt fm) {
            Rect bounds = getDrawable().getBounds();
            if (fm != null) {
                Paint.FontMetricsInt paintMetrics = paint.getFontMetricsInt();
                int fontHeight = paintMetrics.descent - paintMetrics.ascent;
                int drawableHeight = bounds.height();
                if (drawableHeight > fontHeight) {
                    int extra = (drawableHeight - fontHeight + 1) / 2;
                    fm.ascent = paintMetrics.ascent - extra;
                    fm.top = paintMetrics.top - extra;
                    fm.descent = paintMetrics.descent + extra;
                    fm.bottom = paintMetrics.bottom + extra;
                } else {
                    fm.ascent = paintMetrics.ascent;
                    fm.top = paintMetrics.top;
                    fm.descent = paintMetrics.descent;
                    fm.bottom = paintMetrics.bottom;
                }
            }
            return bounds.width() + endPadding;
        }

        @Override
        public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end,
                         float x, int top, int y, int bottom, @NonNull Paint paint) {
            Drawable drawable = getDrawable();
            Paint.FontMetricsInt fm = paint.getFontMetricsInt();
            int textCenterY = y + (fm.ascent + fm.descent) / 2;
            int translateY = textCenterY - drawable.getBounds().height() / 2;
            canvas.save();
            canvas.translate(x, translateY);
            drawable.draw(canvas);
            canvas.restore();
        }
    }

    private static String textOf(TextView view) {
        return view.getText() == null ? "" : view.getText().toString();
    }

    @Override
    protected void onDestroy() {
        if (binding != null) {
            binding.scroll.removeCallbacks(scrollFocusRunnable);
            binding.getRoot().removeCallbacks(scrollFocusRunnable);
            if (focusChangeListener != null) {
                ViewTreeObserver observer = binding.scroll.getViewTreeObserver();
                if (observer.isAlive()) {
                    observer.removeOnGlobalFocusChangeListener(focusChangeListener);
                }
                focusChangeListener = null;
            }
            pendingScrollTarget = null;
        }
        if (addIndicatorDialog != null) {
            addIndicatorDialog.dismiss();
            addIndicatorDialog = null;
        }
        if (dateTimeDialog != null) {
            dateTimeDialog.dismiss();
            dateTimeDialog = null;
        }
        if (discardDialog != null) {
            discardDialog.dismiss();
            discardDialog = null;
        }
        if (deleteDialog != null) {
            deleteDialog.dismiss();
            deleteDialog = null;
        }
        if (repository != null) {
            repository.close();
        }
        super.onDestroy();
    }
}
