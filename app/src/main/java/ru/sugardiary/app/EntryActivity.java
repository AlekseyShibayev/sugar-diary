package ru.sugardiary.app;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ImageSpan;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import ru.sugardiary.app.databinding.ActivityEntryBinding;

public class EntryActivity extends BaseActivity {

    public static final String EXTRA_INITIAL_BLOCK = "initial_block";
    public static final String EXTRA_ENTRY_ID = "entry_id";

    public static final String BLOCK_SUGAR = "sugar";
    public static final String BLOCK_FOOD = "food";
    public static final String BLOCK_INSULIN = "insulin";
    public static final String BLOCK_COMMENT = "comment";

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

    private long selectedTimestamp;
    private Bundle restoredState;
    private ColorStateList defaultInputTextColor;
    private ColorStateList defaultSuffixTextColor;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        repository = new DiaryRepository(this);
        timeZone = TimeZone.getTimeZone(repository.getTimeZoneId());
        selectedTimestamp = System.currentTimeMillis();

        binding = ActivityEntryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        editId = getIntent().getLongExtra(EXTRA_ENTRY_ID, -1);
        if (editId >= 0) {
            editing = repository.getEntry(editId);
            if (editing == null) {
                finish();
                return;
            }
        }

        restoredState = savedInstanceState;
        if (restoredState != null) {
            selectedTimestamp = restoredState.getLong(STATE_TIMESTAMP, selectedTimestamp);
        }

        setupListeners();
        populate();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_TIMESTAMP, selectedTimestamp);
        outState.putInt(STATE_SUGAR_VISIBLE, binding.sugarBlock.getVisibility());
        outState.putInt(STATE_FOOD_VISIBLE, binding.foodBlock.getVisibility());
        outState.putInt(STATE_INSULIN_VISIBLE, binding.insulinBlock.getVisibility());
        outState.putInt(STATE_COMMENT_VISIBLE, binding.commentBlock.getVisibility());
    }

    private void setupListeners() {
        binding.closeButton.setOnClickListener(v -> finish());
        binding.timeChip.setOnClickListener(v -> showDateTimePicker());
        binding.saveButton.setOnClickListener(v -> save());
        binding.deleteButton.setOnClickListener(v -> confirmDelete());
        binding.addIndicatorButton.setOnClickListener(v -> showAddIndicatorSheet());
        binding.addAllButton.setOnClickListener(v -> addAllBlocks());

        defaultInputTextColor = binding.sugarInput.getTextColors();
        defaultSuffixTextColor = binding.sugarInputLayout.getSuffixTextColor();
        if (defaultSuffixTextColor == null) {
            defaultSuffixTextColor = ColorStateList.valueOf(MaterialColors.getColor(
                    binding.sugarInputLayout,
                    com.google.android.material.R.attr.colorOnSurfaceVariant));
        }

        binding.commentInput.setFilters(new InputFilter[]{
                new CodePointLengthFilter(DiaryRepository.MAX_COMMENT_LENGTH)
        });
        addFieldWatcher(binding.sugarInput, binding.sugarInputLayout);
        addFieldWatcher(binding.carbsInput, binding.carbsInputLayout);
        addFieldWatcher(binding.insulinShortInput, binding.insulinShortLayout);
        addFieldWatcher(binding.insulinLongInput, binding.insulinLongLayout);
        binding.commentInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateCommentCounter();
                updateSaveState();
            }
        });
    }

    private void addFieldWatcher(TextView input, TextInputLayout layout) {
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (layout.getError() != null) {
                    clearFieldError(layout, input);
                }
                updateSaveState();
            }
        });
    }

    private void populate() {
        if (editing != null) {
            binding.titleText.setText(R.string.edit_entry_title);
            binding.deleteButton.setVisibility(View.VISIBLE);
            if (restoredState == null) {
                selectedTimestamp = editing.timestamp;
            }
            binding.timeChip.setVisibility(View.VISIBLE);

            if (restoredState == null) {
                if (editing.sugar != null) {
                    binding.sugarBlock.setVisibility(View.VISIBLE);
                    binding.sugarInput.setText(FormatUtils.formatNumber(editing.sugar));
                }
                if (editing.foodCarbs != null) {
                    binding.foodBlock.setVisibility(View.VISIBLE);
                    binding.carbsInput.setText(FormatUtils.formatNumber(editing.foodCarbs));
                }
                if (editing.insulinShort != null || editing.insulinLong != null) {
                    binding.insulinBlock.setVisibility(View.VISIBLE);
                    if (editing.insulinShort != null) {
                        binding.insulinShortInput.setText(
                                FormatUtils.formatNumber(editing.insulinShort));
                    }
                    if (editing.insulinLong != null) {
                        binding.insulinLongInput.setText(
                                FormatUtils.formatNumber(editing.insulinLong));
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
                String initial = getIntent().getStringExtra(EXTRA_INITIAL_BLOCK);
                if (BLOCK_FOOD.equals(initial)) {
                    binding.foodBlock.setVisibility(View.VISIBLE);
                } else if (BLOCK_INSULIN.equals(initial)) {
                    binding.insulinBlock.setVisibility(View.VISIBLE);
                } else if (BLOCK_COMMENT.equals(initial)) {
                    binding.commentBlock.setVisibility(View.VISIBLE);
                    binding.commentInput.requestFocus();
                } else {
                    binding.sugarBlock.setVisibility(View.VISIBLE);
                    binding.sugarInput.requestFocus();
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
        updateCommentCounter();
        updateBlockControls();
        updateSaveState();
        restoredState = null;
    }

    private void updateCommentCounter() {
        String text = textOf(binding.commentInput);
        if (text.isEmpty()) {
            binding.commentCounter.setVisibility(View.GONE);
            return;
        }
        binding.commentCounter.setVisibility(View.VISIBLE);
        binding.commentCounter.setText(getString(R.string.comment_counter,
                DiaryRepository.commentLength(text), DiaryRepository.MAX_COMMENT_LENGTH));
    }

    private void updateBlockControls() {
        boolean allVisible = binding.sugarBlock.getVisibility() == View.VISIBLE
                && binding.foodBlock.getVisibility() == View.VISIBLE
                && binding.insulinBlock.getVisibility() == View.VISIBLE
                && binding.commentBlock.getVisibility() == View.VISIBLE;
        binding.actionsRow.setVisibility(allVisible ? View.GONE : View.VISIBLE);
    }

    private void updateSaveState() {
        binding.saveButton.setEnabled(hasAnyValue());
    }

    private boolean hasAnyValue() {
        if (binding.sugarBlock.getVisibility() == View.VISIBLE
                && !textOf(binding.sugarInput).trim().isEmpty()) {
            return true;
        }
        if (binding.foodBlock.getVisibility() == View.VISIBLE
                && !textOf(binding.carbsInput).trim().isEmpty()) {
            return true;
        }
        if (binding.insulinBlock.getVisibility() == View.VISIBLE
                && (!textOf(binding.insulinShortInput).trim().isEmpty()
                || !textOf(binding.insulinLongInput).trim().isEmpty())) {
            return true;
        }
        return binding.commentBlock.getVisibility() == View.VISIBLE
                && DiaryRepository.normalizeComment(textOf(binding.commentInput)) != null;
    }

    private void showDateTimePicker() {
        Calendar calendar = Calendar.getInstance(timeZone);
        calendar.setTimeInMillis(selectedTimestamp);
        DatePickerDialog dateDialog = new DatePickerDialog(this,
                (view, year, month, dayOfMonth) -> {
                    calendar.set(Calendar.YEAR, year);
                    calendar.set(Calendar.MONTH, month);
                    calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                    TimePickerDialog timeDialog = new TimePickerDialog(this,
                            (timeView, hourOfDay, minute) -> {
                                calendar.set(Calendar.HOUR_OF_DAY, hourOfDay);
                                calendar.set(Calendar.MINUTE, minute);
                                calendar.set(Calendar.SECOND, 0);
                                calendar.set(Calendar.MILLISECOND, 0);
                                selectedTimestamp = calendar.getTimeInMillis();
                                updateTimeText();
                            },
                            calendar.get(Calendar.HOUR_OF_DAY),
                            calendar.get(Calendar.MINUTE),
                            true);
                    timeDialog.show();
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH));
        dateDialog.show();
    }

    private void updateTimeText() {
        SimpleDateFormat format = new SimpleDateFormat("dd.MM · HH:mm", Locale.getDefault());
        format.setTimeZone(timeZone);
        binding.timeText.setText(format.format(new Date(selectedTimestamp)));
    }

    private void showAddIndicatorSheet() {
        AddIndicatorSheet.show(this, new AddIndicatorSheet.Listener() {
            @Override
            public void onAdd(String block) {
                addBlock(block);
            }

            @Override
            public boolean isAdded(String block) {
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
    }

    private void addBlock(String block) {
        if (BLOCK_SUGAR.equals(block)) {
            binding.sugarBlock.setVisibility(View.VISIBLE);
            binding.sugarInput.requestFocus();
        } else if (BLOCK_FOOD.equals(block)) {
            binding.foodBlock.setVisibility(View.VISIBLE);
        } else if (BLOCK_COMMENT.equals(block)) {
            binding.commentBlock.setVisibility(View.VISIBLE);
            binding.commentInput.requestFocus();
        } else {
            binding.insulinBlock.setVisibility(View.VISIBLE);
        }
        updateBlockControls();
        updateSaveState();
        binding.scroll.post(() -> binding.scroll.smoothScrollTo(0,
                binding.scroll.getChildAt(0).getHeight()));
    }

    private void addAllBlocks() {
        binding.sugarBlock.setVisibility(View.VISIBLE);
        binding.foodBlock.setVisibility(View.VISIBLE);
        binding.insulinBlock.setVisibility(View.VISIBLE);
        binding.commentBlock.setVisibility(View.VISIBLE);
        updateBlockControls();
        updateSaveState();
        View focused = getCurrentFocus();
        if (focused != null) {
            focused.clearFocus();
        }
        InputMethodManager inputMethodManager =
                (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (inputMethodManager != null) {
            inputMethodManager.hideSoftInputFromWindow(binding.getRoot().getWindowToken(), 0);
        }
    }

    private void save() {
        clearFieldError(binding.sugarInputLayout, binding.sugarInput);
        clearFieldError(binding.carbsInputLayout, binding.carbsInput);
        clearFieldError(binding.insulinShortLayout, binding.insulinShortInput);
        clearFieldError(binding.insulinLongLayout, binding.insulinLongInput);

        boolean valid = true;

        Double sugar = null;
        if (binding.sugarBlock.getVisibility() == View.VISIBLE) {
            String raw = textOf(binding.sugarInput).trim();
            if (!raw.isEmpty()) {
                Double parsed = FormatUtils.parseNumber(raw);
                if (parsed == null || parsed < 0.5 || parsed > 35
                        || Math.abs(parsed * 10.0 - Math.rint(parsed * 10.0)) > 1e-6) {
                    setFieldError(binding.sugarInputLayout, binding.sugarInput,
                            R.string.sugar_error_range);
                    valid = false;
                } else {
                    sugar = parsed;
                }
            }
        }

        Double foodCarbs = null;
        if (binding.foodBlock.getVisibility() == View.VISIBLE) {
            String raw = textOf(binding.carbsInput).trim();
            if (!raw.isEmpty()) {
                Double parsed = FormatUtils.parseNumber(raw);
                if (parsed == null || parsed < 1 || parsed > 1000
                        || Math.abs(parsed - Math.rint(parsed)) > 1e-6) {
                    setFieldError(binding.carbsInputLayout, binding.carbsInput,
                            R.string.food_error);
                    valid = false;
                } else {
                    foodCarbs = parsed;
                }
            }
        }

        Double insulinShort = null;
        Double insulinLong = null;
        if (binding.insulinBlock.getVisibility() == View.VISIBLE) {
            String shortRaw = textOf(binding.insulinShortInput).trim();
            if (!shortRaw.isEmpty()) {
                Double parsed = FormatUtils.parseNumber(shortRaw);
                if (parsed == null || parsed < 1 || parsed > 100
                        || Math.abs(parsed - Math.rint(parsed)) > 1e-6) {
                    setFieldError(binding.insulinShortLayout, binding.insulinShortInput,
                            R.string.insulin_error_range);
                    valid = false;
                } else {
                    insulinShort = parsed;
                }
            }
            String longRaw = textOf(binding.insulinLongInput).trim();
            if (!longRaw.isEmpty()) {
                Double parsed = FormatUtils.parseNumber(longRaw);
                if (parsed == null || parsed < 1 || parsed > 100
                        || Math.abs(parsed - Math.rint(parsed)) > 1e-6) {
                    setFieldError(binding.insulinLongLayout, binding.insulinLongInput,
                            R.string.insulin_error_range);
                    valid = false;
                } else {
                    insulinLong = parsed;
                }
            }
        }

        String comment = null;
        if (binding.commentBlock.getVisibility() == View.VISIBLE) {
            comment = DiaryRepository.normalizeComment(textOf(binding.commentInput));
            if (comment != null
                    && DiaryRepository.commentLength(comment) > DiaryRepository.MAX_COMMENT_LENGTH) {
                return;
            }
        }

        if (!valid) {
            return;
        }
        if (sugar == null && foodCarbs == null && insulinShort == null && insulinLong == null
                && comment == null) {
            return;
        }

        EntryRecord record = editing != null ? editing : new EntryRecord();
        record.timestamp = editId < 0 ? System.currentTimeMillis() : selectedTimestamp;
        record.sugar = sugar;
        record.foodCarbs = foodCarbs;
        record.insulinShort = insulinShort;
        record.insulinLong = insulinLong;
        record.comment = comment;

        if (editId >= 0) {
            EntryRecord saved = repository.updateEntry(record) > 0
                    ? repository.getEntry(editId) : null;
            if (saved != null) {
                setResult(RESULT_OK, UndoState.resultIntent(UndoState.ACTION_EDITED,
                        UndoState.fingerprint(saved)));
                finish();
            } else {
                Toast.makeText(this, R.string.record_save_failed, Toast.LENGTH_SHORT).show();
            }
        } else {
            repository.insertEntry(record);
            Toast.makeText(this, R.string.record_saved, Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void confirmDelete() {
        if (editId < 0 || editing == null) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_confirm_title)
                .setMessage(R.string.delete_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> {
                    if (repository.deleteEntry(editId) > 0) {
                        setResult(RESULT_OK, UndoState.resultIntent(UndoState.ACTION_DELETED));
                        finish();
                    } else {
                        Toast.makeText(this, R.string.record_delete_failed, Toast.LENGTH_SHORT)
                                .show();
                    }
                })
                .show();
    }

    private void setFieldError(TextInputLayout layout, TextView input, int messageRes) {
        int errorColor = MaterialColors.getColor(
                layout, com.google.android.material.R.attr.colorError);
        Drawable icon = ContextCompat.getDrawable(this, R.drawable.ic_error);
        SpannableString errorText = new SpannableString(" " + getString(messageRes));
        if (icon != null) {
            icon = DrawableCompat.wrap(icon).mutate();
            DrawableCompat.setTint(icon, errorColor);
            int size = Math.round(14 * getResources().getDisplayMetrics().density);
            icon.setBounds(0, 0, size, size);
            errorText.setSpan(new ErrorIconSpan(icon, dpToPx(4)), 0, 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        layout.setError(errorText);
        input.setTextColor(errorColor);
        layout.setSuffixTextColor(ColorStateList.valueOf(errorColor));
    }

    private void clearFieldError(TextInputLayout layout, TextView input) {
        layout.setError(null);
        if (defaultInputTextColor != null) {
            input.setTextColor(defaultInputTextColor);
        }
        if (defaultSuffixTextColor != null) {
            layout.setSuffixTextColor(defaultSuffixTextColor);
        }
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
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
        repository.close();
        super.onDestroy();
    }
}
