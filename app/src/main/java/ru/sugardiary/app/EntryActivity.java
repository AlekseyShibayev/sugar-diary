package ru.sugardiary.app;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

import ru.sugardiary.app.databinding.ActivityEntryBinding;

public class EntryActivity extends BaseActivity {

    public static final String EXTRA_INITIAL_BLOCK = "initial_block";
    public static final String EXTRA_ENTRY_ID = "entry_id";

    public static final String BLOCK_SUGAR = "sugar";
    public static final String BLOCK_FOOD = "food";
    public static final String BLOCK_INSULIN = "insulin";

    private ActivityEntryBinding binding;
    private DiaryRepository repository;

    private long editId = -1;
    private EntryRecord editing;
    private static final String STATE_TIMESTAMP = "selected_timestamp";
    private static final String STATE_MACROS_EXPANDED = "macros_expanded";
    private static final String STATE_SUGAR_VISIBLE = "sugar_visible";
    private static final String STATE_FOOD_VISIBLE = "food_visible";
    private static final String STATE_INSULIN_VISIBLE = "insulin_visible";

    private long selectedTimestamp;
    private boolean macroExpanded;
    private Bundle restoredState;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        repository = new DiaryRepository(this);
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
            macroExpanded = restoredState.getBoolean(STATE_MACROS_EXPANDED, false);
        }

        setupListeners();
        populate();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_TIMESTAMP, selectedTimestamp);
        outState.putBoolean(STATE_MACROS_EXPANDED, macroExpanded);
        outState.putInt(STATE_SUGAR_VISIBLE, binding.sugarBlock.getVisibility());
        outState.putInt(STATE_FOOD_VISIBLE, binding.foodBlock.getVisibility());
        outState.putInt(STATE_INSULIN_VISIBLE, binding.insulinBlock.getVisibility());
    }

    private void setupListeners() {
        binding.closeButton.setOnClickListener(v -> finish());
        binding.timeChip.setOnClickListener(v -> showDateTimePicker());
        binding.saveButton.setOnClickListener(v -> save());
        binding.deleteButton.setOnClickListener(v -> confirmDelete());

        binding.removeSugar.setOnClickListener(v -> {
            binding.sugarInput.setText("");
            binding.sugarInputLayout.setError(null);
            binding.sugarBlock.setVisibility(View.GONE);
        });
        binding.removeFood.setOnClickListener(v -> {
            binding.carbsInput.setText("");
            binding.fatInput.setText("");
            binding.proteinInput.setText("");
            binding.carbsInputLayout.setError(null);
            binding.fatInputLayout.setError(null);
            binding.proteinInputLayout.setError(null);
            macroExpanded = false;
            setMacrosExpanded(false);
            binding.foodBlock.setVisibility(View.GONE);
        });
        binding.removeInsulin.setOnClickListener(v -> {
            binding.insulinShortInput.setText("");
            binding.insulinLongInput.setText("");
            binding.insulinShortLayout.setError(null);
            binding.insulinLongLayout.setError(null);
            binding.insulinBlock.setVisibility(View.GONE);
        });

        binding.macroToggle.setOnClickListener(v -> setMacrosExpanded(!macroExpanded));
        binding.addIndicatorButton.setOnClickListener(v -> showAddIndicatorSheet());
    }

    private void populate() {
        if (editing != null) {
            binding.titleText.setText(R.string.edit_entry_title);
            binding.deleteButton.setVisibility(View.VISIBLE);
            if (restoredState == null) {
                selectedTimestamp = editing.timestamp;
            }
            binding.timeChip.setVisibility(View.VISIBLE);

            if (editing.sugar != null) {
                binding.sugarBlock.setVisibility(View.VISIBLE);
                binding.sugarInput.setText(FormatUtils.formatNumber(editing.sugar));
            }
            if (editing.hasFood()) {
                binding.foodBlock.setVisibility(View.VISIBLE);
                if (editing.foodCarbs != null) {
                    binding.carbsInput.setText(FormatUtils.formatNumber(editing.foodCarbs));
                }
                if (editing.foodFat != null) {
                    binding.fatInput.setText(FormatUtils.formatNumber(editing.foodFat));
                }
                if (editing.foodProtein != null) {
                    binding.proteinInput.setText(FormatUtils.formatNumber(editing.foodProtein));
                }
                if (restoredState == null) {
                    macroExpanded = editing.foodFat != null || editing.foodProtein != null;
                }
            }
            if (editing.insulinShort != null || editing.insulinLong != null) {
                binding.insulinBlock.setVisibility(View.VISIBLE);
                if (editing.insulinShort != null) {
                    binding.insulinShortInput.setText(FormatUtils.formatNumber(editing.insulinShort));
                }
                if (editing.insulinLong != null) {
                    binding.insulinLongInput.setText(FormatUtils.formatNumber(editing.insulinLong));
                }
            }
        } else {
            binding.titleText.setText(R.string.new_entry_title);
            if (restoredState == null) {
                String initial = getIntent().getStringExtra(EXTRA_INITIAL_BLOCK);
                if (BLOCK_FOOD.equals(initial)) {
                    binding.foodBlock.setVisibility(View.VISIBLE);
                    macroExpanded = false;
                    binding.carbsInput.requestFocus();
                } else if (BLOCK_INSULIN.equals(initial)) {
                    binding.insulinBlock.setVisibility(View.VISIBLE);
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
        }
        setMacrosExpanded(macroExpanded);
        if (editing != null) {
            updateTimeText();
        }
        restoredState = null;
    }

    private void setMacrosExpanded(boolean expanded) {
        macroExpanded = expanded;
        binding.macroFields.setVisibility(expanded ? View.VISIBLE : View.GONE);
        binding.macroBadge.setVisibility(expanded ? View.GONE : View.VISIBLE);
        binding.macroAction.setVisibility(expanded ? View.VISIBLE : View.GONE);
        binding.macroChevron.setRotation(expanded ? 180f : 0f);
    }

    private void showDateTimePicker() {
        Calendar calendar = Calendar.getInstance();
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
                return binding.insulinBlock.getVisibility() == View.VISIBLE;
            }
        });
    }

    private void addBlock(String block) {
        if (BLOCK_SUGAR.equals(block)) {
            binding.sugarBlock.setVisibility(View.VISIBLE);
            binding.sugarInput.requestFocus();
        } else if (BLOCK_FOOD.equals(block)) {
            binding.foodBlock.setVisibility(View.VISIBLE);
            setMacrosExpanded(false);
            binding.carbsInput.requestFocus();
        } else {
            binding.insulinBlock.setVisibility(View.VISIBLE);
        }
        binding.scroll.post(() -> binding.scroll.smoothScrollTo(0,
                binding.scroll.getChildAt(0).getHeight()));
    }

    private void save() {
        binding.sugarInputLayout.setError(null);
        binding.carbsInputLayout.setError(null);
        binding.fatInputLayout.setError(null);
        binding.proteinInputLayout.setError(null);
        binding.insulinShortLayout.setError(null);
        binding.insulinLongLayout.setError(null);

        boolean valid = true;

        Double sugar = null;
        if (binding.sugarBlock.getVisibility() == View.VISIBLE) {
            String raw = textOf(binding.sugarInput).trim();
            if (!raw.isEmpty()) {
                Double parsed = FormatUtils.parseNumber(raw);
                if (parsed == null || parsed < 0.5 || parsed > 35) {
                    binding.sugarInputLayout.setError(getString(R.string.sugar_error_range));
                    valid = false;
                } else {
                    sugar = parsed;
                }
            }
        }

        Double foodCarbs = null;
        Double foodFat = null;
        Double foodProtein = null;
        if (binding.foodBlock.getVisibility() == View.VISIBLE) {
            TextView[] foodInputs = {binding.carbsInput, binding.fatInput, binding.proteinInput};
            TextInputLayout[] foodLayouts = {
                    binding.carbsInputLayout, binding.fatInputLayout, binding.proteinInputLayout
            };
            Double[] foodValues = new Double[3];
            for (int i = 0; i < foodInputs.length; i++) {
                String raw = textOf(foodInputs[i]).trim();
                if (!raw.isEmpty()) {
                    Double parsed = FormatUtils.parseNumber(raw);
                    if (parsed == null || parsed <= 0) {
                        foodLayouts[i].setError(getString(R.string.food_error));
                        valid = false;
                    } else {
                        foodValues[i] = parsed;
                    }
                }
            }
            foodCarbs = foodValues[0];
            foodFat = foodValues[1];
            foodProtein = foodValues[2];
        }

        Double insulinShort = null;
        Double insulinLong = null;
        if (binding.insulinBlock.getVisibility() == View.VISIBLE) {
            String shortRaw = textOf(binding.insulinShortInput).trim();
            if (!shortRaw.isEmpty()) {
                Double parsed = FormatUtils.parseNumber(shortRaw);
                if (parsed == null || parsed < 0 || parsed > 100) {
                    binding.insulinShortLayout.setError(getString(R.string.insulin_error_range));
                    valid = false;
                } else {
                    insulinShort = parsed;
                }
            }
            String longRaw = textOf(binding.insulinLongInput).trim();
            if (!longRaw.isEmpty()) {
                Double parsed = FormatUtils.parseNumber(longRaw);
                if (parsed == null || parsed < 0 || parsed > 100) {
                    binding.insulinLongLayout.setError(getString(R.string.insulin_error_range));
                    valid = false;
                } else {
                    insulinLong = parsed;
                }
            }
        }

        if (!valid) {
            return;
        }
        if (sugar == null && foodCarbs == null && foodFat == null && foodProtein == null
                && insulinShort == null && insulinLong == null) {
            Toast.makeText(this, R.string.entry_error_empty, Toast.LENGTH_SHORT).show();
            return;
        }

        EntryRecord record = editing != null ? editing : new EntryRecord();
        record.timestamp = editId < 0 ? System.currentTimeMillis() : selectedTimestamp;
        record.sugar = sugar;
        record.foodCarbs = foodCarbs;
        record.foodFat = foodFat;
        record.foodProtein = foodProtein;
        record.insulinShort = insulinShort;
        record.insulinLong = insulinLong;

        if (editId >= 0) {
            repository.updateEntry(record);
        } else {
            repository.insertEntry(record);
        }
        Toast.makeText(this, R.string.record_saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_confirm_title)
                .setMessage(R.string.delete_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> {
                    repository.deleteEntry(editId);
                    Toast.makeText(this, R.string.record_deleted, Toast.LENGTH_SHORT).show();
                    finish();
                })
                .show();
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
