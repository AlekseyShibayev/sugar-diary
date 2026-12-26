package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;

import androidx.annotation.Nullable;

import com.google.android.material.chip.Chip;

import java.util.List;

import ru.sugardiary.app.databinding.ActivityProductBinding;

public class ProductActivity extends BaseActivity {

    public static final String EXTRA_PRODUCT_NAME = "product_name";
    public static final String EXTRA_WEIGHT = "weight";
    public static final String EXTRA_CARBS_PER_100 = "carbs_per_100";

    private ActivityProductBinding binding;
    private DiaryRepository repository;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        repository = new DiaryRepository(this);
        binding = ActivityProductBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        binding.backButton.setOnClickListener(v -> finish());

        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateResult();
            }
        };
        binding.productNameInput.addTextChangedListener(watcher);
        binding.weightInput.addTextChangedListener(watcher);
        binding.carbsInput.addTextChangedListener(watcher);

        binding.addButton.setOnClickListener(v -> addProduct());

        loadTemplates();
        updateResult();
    }

    private void loadTemplates() {
        List<ProductTemplate> templates = repository.getTemplates();
        if (templates.isEmpty()) {
            binding.templatesLabel.setVisibility(android.view.View.GONE);
            binding.templateChips.setVisibility(android.view.View.GONE);
            return;
        }
        binding.templatesLabel.setVisibility(android.view.View.VISIBLE);
        binding.templateChips.setVisibility(android.view.View.VISIBLE);
        binding.templateChips.removeAllViews();
        for (ProductTemplate template : templates) {
            Chip chip = new Chip(this);
            chip.setText(template.name);
            chip.setCheckable(false);
            chip.setOnClickListener(v -> {
                binding.productNameInput.setText(template.name);
                binding.carbsInput.setText(FormatUtils.formatNumber(template.carbsPer100));
                binding.weightInput.requestFocus();
            });
            binding.templateChips.addView(chip);
        }
    }

    private void updateResult() {
        String name = textOf(binding.productNameInput);
        binding.saveTemplateCheck.setText(getString(R.string.product_save_template,
                name.isEmpty() ? getString(R.string.product_title) : name));

        Double weight = FormatUtils.parseNumber(textOf(binding.weightInput));
        Double carbsPer100 = FormatUtils.parseNumber(textOf(binding.carbsInput));
        if (weight == null || carbsPer100 == null || weight <= 0 || carbsPer100 < 0) {
            binding.resultFormula.setText("");
            binding.resultCarbs.setText("—");
            binding.resultXe.setText("");
            return;
        }
        double totalCarbs = weight * carbsPer100 / 100.0;
        float xeGrams = Prefs.getXeGrams(this);
        binding.resultFormula.setText(getString(R.string.product_result_formula,
                FormatUtils.formatNumber(weight), FormatUtils.formatNumber(carbsPer100)));
        binding.resultCarbs.setText(getString(R.string.product_result_carbs,
                FormatUtils.formatNumber(totalCarbs)));
        binding.resultXe.setText(getString(R.string.product_result_xe,
                FormatUtils.formatNumber(totalCarbs / xeGrams),
                FormatUtils.formatNumber(xeGrams)));
    }

    private void addProduct() {
        binding.productNameLayout.setError(null);
        binding.weightLayout.setError(null);
        binding.carbsLayout.setError(null);

        String name = textOf(binding.productNameInput).trim();
        Double weight = FormatUtils.parseNumber(textOf(binding.weightInput));
        Double carbsPer100 = FormatUtils.parseNumber(textOf(binding.carbsInput));

        boolean valid = true;
        if (name.isEmpty()) {
            binding.productNameLayout.setError(getString(R.string.product_name_required));
            valid = false;
        }
        if (weight == null || weight <= 0) {
            binding.weightLayout.setError(getString(R.string.product_weight_error));
            valid = false;
        }
        if (carbsPer100 == null || carbsPer100 < 0 || carbsPer100 > 100) {
            binding.carbsLayout.setError(getString(R.string.product_carbs_error));
            valid = false;
        }
        if (!valid) {
            return;
        }

        if (binding.saveTemplateCheck.isChecked()) {
            repository.saveTemplate(name, carbsPer100);
        }

        Intent data = new Intent();
        data.putExtra(EXTRA_PRODUCT_NAME, name);
        data.putExtra(EXTRA_WEIGHT, weight);
        data.putExtra(EXTRA_CARBS_PER_100, carbsPer100);
        setResult(RESULT_OK, data);
        finish();
    }

    private static String textOf(android.widget.EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    @Override
    protected void onDestroy() {
        repository.close();
        super.onDestroy();
    }
}
