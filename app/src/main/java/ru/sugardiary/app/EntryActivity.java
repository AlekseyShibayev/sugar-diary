package ru.sugardiary.app;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONException;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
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
    private ActivityResultLauncher<Intent> productLauncher;

    private float xeGrams;
    private long editId = -1;
    private EntryRecord editing;
    private static final String STATE_TIMESTAMP = "selected_timestamp";
    private static final String STATE_FOOD_MODE = "food_mode";
    private static final String STATE_PRODUCTS = "products";
    private static final String STATE_SUGAR_VISIBLE = "sugar_visible";
    private static final String STATE_FOOD_VISIBLE = "food_visible";
    private static final String STATE_INSULIN_VISIBLE = "insulin_visible";

    private final List<ProductItem> products = new ArrayList<>();
    private long selectedTimestamp;
    private String foodMode = "calc";
    private Bundle restoredState;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        repository = new DiaryRepository(this);
        xeGrams = Prefs.getXeGrams(this);
        selectedTimestamp = System.currentTimeMillis();

        productLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                        return;
                    }
                    Intent data = result.getData();
                    String name = data.getStringExtra(ProductActivity.EXTRA_PRODUCT_NAME);
                    if (name == null) {
                        return;
                    }
                    double weight = data.getDoubleExtra(ProductActivity.EXTRA_WEIGHT, 0);
                    double carbs = data.getDoubleExtra(ProductActivity.EXTRA_CARBS_PER_100, 0);
                    products.add(new ProductItem(name, weight, carbs));
                    renderProducts();
                });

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
            foodMode = restoredState.getString(STATE_FOOD_MODE, foodMode);
            parseProducts(restoredState.getString(STATE_PRODUCTS));
        }

        setupListeners();
        populate();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_TIMESTAMP, selectedTimestamp);
        outState.putString(STATE_FOOD_MODE, foodMode);
        outState.putString(STATE_PRODUCTS, productsJson());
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
            products.clear();
            renderProducts();
            binding.xeInput.setText("");
            binding.carbsInput.setText("");
            binding.xeInputLayout.setError(null);
            binding.carbsInputLayout.setError(null);
            binding.foodBlock.setVisibility(View.GONE);
        });
        binding.removeInsulin.setOnClickListener(v -> {
            binding.insulinShortInput.setText("");
            binding.insulinLongInput.setText("");
            binding.insulinShortLayout.setError(null);
            binding.insulinLongLayout.setError(null);
            binding.insulinBlock.setVisibility(View.GONE);
        });

        binding.addIndicatorButton.setOnClickListener(v -> showAddIndicatorSheet());
        binding.addProductButton.setOnClickListener(v ->
                productLauncher.launch(new Intent(this, ProductActivity.class)));

        binding.foodModeGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }
            if (checkedId == R.id.foodModeCalculator) {
                setFoodMode("calc");
            } else if (checkedId == R.id.foodModeXe) {
                setFoodMode("xe");
            } else if (checkedId == R.id.foodModeCarbs) {
                setFoodMode("carbs");
            }
        });

        TextWatcher conversionWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateFoodConversions();
            }
        };
        binding.xeInput.addTextChangedListener(conversionWatcher);
        binding.carbsInput.addTextChangedListener(conversionWatcher);
        binding.xeHintText.setText(getString(R.string.xe_hint, FormatUtils.formatNumber(xeGrams)));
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
            if (editing.foodCarbs != null) {
                binding.foodBlock.setVisibility(View.VISIBLE);
                String mode = editing.foodMode != null ? editing.foodMode : "carbs";
                checkFoodModeButton(mode);
                if ("calc".equals(mode)) {
                    products.clear();
                    parseProducts(editing.foodItems);
                    renderProducts();
                } else if ("xe".equals(mode)) {
                    binding.xeInput.setText(FormatUtils.formatNumber(editing.foodCarbs / xeGrams));
                } else {
                    binding.carbsInput.setText(FormatUtils.formatNumber(editing.foodCarbs));
                }
                setFoodMode(mode);
                updateFoodConversions();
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
                    checkFoodModeButton("calc");
                    setFoodMode("calc");
                    renderProducts();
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
            checkFoodModeButton(foodMode);
            setFoodMode(foodMode);
            products.clear();
            parseProducts(restoredState.getString(STATE_PRODUCTS));
            renderProducts();
        }
        if (editing != null) {
            updateTimeText();
        }
        restoredState = null;
    }

    private String productsJson() {
        JSONArray array = new JSONArray();
        for (ProductItem item : products) {
            try {
                array.put(item.toJson());
            } catch (JSONException ignored) {
            }
        }
        return array.toString();
    }

    private void parseProducts(String json) {
        if (json == null || json.isEmpty()) {
            return;
        }
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                products.add(ProductItem.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException ignored) {
        }
    }

    private void checkFoodModeButton(String mode) {
        if ("xe".equals(mode)) {
            binding.foodModeGroup.check(R.id.foodModeXe);
        } else if ("carbs".equals(mode)) {
            binding.foodModeGroup.check(R.id.foodModeCarbs);
        } else {
            binding.foodModeGroup.check(R.id.foodModeCalculator);
        }
    }

    private void setFoodMode(String mode) {
        foodMode = mode;
        binding.calculatorSection.setVisibility("calc".equals(mode) ? View.VISIBLE : View.GONE);
        binding.xeSection.setVisibility("xe".equals(mode) ? View.VISIBLE : View.GONE);
        binding.carbsSection.setVisibility("carbs".equals(mode) ? View.VISIBLE : View.GONE);
        updateFoodConversions();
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
            if (binding.foodModeGroup.getCheckedButtonId() == View.NO_ID) {
                checkFoodModeButton("calc");
            }
            setFoodMode(foodMode);
            renderProducts();
        } else {
            binding.insulinBlock.setVisibility(View.VISIBLE);
        }
        binding.scroll.post(() -> binding.scroll.smoothScrollTo(0,
                binding.scroll.getChildAt(0).getHeight()));
    }

    private void renderProducts() {
        binding.productsContainer.removeAllViews();
        double total = 0;
        String grams = getString(R.string.unit_g);
        for (int i = 0; i < products.size(); i++) {
            final int index = i;
            ProductItem item = products.get(i);
            double itemCarbs = item.carbs();
            total += itemCarbs;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(6), 0, dp(6));
            row.setGravity(Gravity.TOP);

            LinearLayout textColumn = new LinearLayout(this);
            textColumn.setOrientation(LinearLayout.VERTICAL);
            row.addView(textColumn, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView name = new TextView(this);
            name.setText(item.name);
            name.setTextSize(14);
            name.setTextColor(MaterialColors.getColor(binding.productsContainer,
                    com.google.android.material.R.attr.colorOnSurface));
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            textColumn.addView(name);

            TextView calc = new TextView(this);
            calc.setText(FormatUtils.formatNumber(item.weight) + " " + grams + " × "
                    + FormatUtils.formatNumber(item.carbsPer100) + " " + grams + " / 100 " + grams);
            calc.setTextSize(12);
            calc.setTextColor(MaterialColors.getColor(binding.productsContainer,
                    com.google.android.material.R.attr.colorOnSurfaceVariant));
            textColumn.addView(calc);

            TextView result = new TextView(this);
            result.setText(FormatUtils.formatNumber(itemCarbs) + " " + grams + "\n"
                    + FormatUtils.formatNumber(itemCarbs / xeGrams) + " " + getString(R.string.food_mode_xe));
            result.setTextSize(12);
            result.setGravity(Gravity.END);
            result.setTextColor(MaterialColors.getColor(binding.productsContainer,
                    com.google.android.material.R.attr.colorPrimary));
            result.setTypeface(result.getTypeface(), android.graphics.Typeface.BOLD);
            row.addView(result, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            TextView remove = new TextView(this);
            remove.setText("×");
            remove.setTextSize(20);
            remove.setTextColor(MaterialColors.getColor(binding.productsContainer,
                    com.google.android.material.R.attr.colorOnSurfaceVariant));
            remove.setPadding(dp(8), 0, dp(2), 0);
            remove.setOnClickListener(v -> {
                products.remove(index);
                renderProducts();
            });
            row.addView(remove);

            binding.productsContainer.addView(row);
        }

        String gramsLabel = getString(R.string.unit_g);
        if (products.isEmpty()) {
            binding.foodTotalText.setText(getString(R.string.food_total) + ": —");
        } else {
            binding.foodTotalText.setText(getString(R.string.food_total) + ": "
                    + FormatUtils.formatNumber(total) + " " + gramsLabel + " · "
                    + FormatUtils.formatNumber(total / xeGrams) + " " + getString(R.string.food_mode_xe));
        }
    }

    private void updateFoodConversions() {
        if (binding.xeSection.getVisibility() == View.VISIBLE) {
            Double xe = FormatUtils.parseNumber(textOf(binding.xeInput));
            if (xe != null && xe > 0) {
                binding.xeConversionText.setText(getString(R.string.food_approx_carbs,
                        FormatUtils.formatNumber(xe * xeGrams)));
            } else {
                binding.xeConversionText.setText("");
            }
        }
        if (binding.carbsSection.getVisibility() == View.VISIBLE) {
            Double carbs = FormatUtils.parseNumber(textOf(binding.carbsInput));
            if (carbs != null && carbs >= 0) {
                binding.carbsConversionText.setText(getString(R.string.food_approx_xe,
                        FormatUtils.formatNumber(carbs / xeGrams)));
            } else {
                binding.carbsConversionText.setText("");
            }
        }
    }

    private void save() {
        binding.sugarInputLayout.setError(null);
        binding.xeInputLayout.setError(null);
        binding.carbsInputLayout.setError(null);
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
        String foodDesc = null;
        String savedFoodMode = null;
        String foodItemsJson = null;
        if (binding.foodBlock.getVisibility() == View.VISIBLE) {
            if ("calc".equals(foodMode)) {
                if (!products.isEmpty()) {
                    double total = 0;
                    StringBuilder desc = new StringBuilder();
                    JSONArray items = new JSONArray();
                    String grams = getString(R.string.unit_g);
                    for (ProductItem item : products) {
                        total += item.carbs();
                        if (desc.length() > 0) desc.append(", ");
                        desc.append(item.name).append(" ")
                                .append(FormatUtils.formatNumber(item.weight)).append(" ").append(grams);
                        try {
                            items.put(item.toJson());
                        } catch (JSONException ignored) {
                        }
                    }
                    foodCarbs = total;
                    foodDesc = desc.toString();
                    savedFoodMode = "calc";
                    foodItemsJson = items.toString();
                }
            } else if ("xe".equals(foodMode)) {
                String raw = textOf(binding.xeInput).trim();
                if (!raw.isEmpty()) {
                    Double parsed = FormatUtils.parseNumber(raw);
                    if (parsed == null || parsed <= 0) {
                        binding.xeInputLayout.setError(getString(R.string.food_error));
                        valid = false;
                    } else {
                        foodCarbs = parsed * xeGrams;
                        savedFoodMode = "xe";
                    }
                }
            } else {
                String raw = textOf(binding.carbsInput).trim();
                if (!raw.isEmpty()) {
                    Double parsed = FormatUtils.parseNumber(raw);
                    if (parsed == null || parsed <= 0) {
                        binding.carbsInputLayout.setError(getString(R.string.food_error));
                        valid = false;
                    } else {
                        foodCarbs = parsed;
                        savedFoodMode = "carbs";
                    }
                }
            }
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
        if (sugar == null && foodCarbs == null && insulinShort == null && insulinLong == null) {
            Toast.makeText(this, R.string.entry_error_empty, Toast.LENGTH_SHORT).show();
            return;
        }

        EntryRecord record = editing != null ? editing : new EntryRecord();
        record.timestamp = editId < 0 ? System.currentTimeMillis() : selectedTimestamp;
        record.sugar = sugar;
        record.foodCarbs = foodCarbs;
        record.foodDesc = foodDesc;
        record.foodMode = savedFoodMode;
        record.foodItems = foodItemsJson;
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

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        repository.close();
        super.onDestroy();
    }
}
