package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.Locale;

import ru.sugardiary.app.databinding.ActivitySettingsBinding;

public class SettingsActivity extends BaseActivity {

    private static final String KEY_PENDING_LANGUAGE = "pending_language_name";

    private ActivitySettingsBinding binding;
    private String pendingLanguageName;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ActivitySettingsBinding binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        this.binding = binding;
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        binding.backButton.setOnClickListener(v -> finish());
        binding.exportImportRow.setOnClickListener(v ->
                startActivity(new Intent(this, ExportImportActivity.class)));

        updateXeRow();
        binding.xeRow.setOnClickListener(v -> showXeDialog());

        String language = currentLanguage();
        binding.radioRussian.setChecked("ru".equals(language));
        binding.radioEnglish.setChecked("en".equals(language));

        binding.rowRussian.setOnClickListener(v -> selectLanguage("ru"));
        binding.rowEnglish.setOnClickListener(v -> selectLanguage("en"));

        if (savedInstanceState != null) {
            final String pending = savedInstanceState.getString(KEY_PENDING_LANGUAGE);
            if (pending != null) {
                pendingLanguageName = null;
                binding.getRoot().post(() ->
                        Snackbar.make(binding.getRoot(),
                                getString(R.string.language_changed, pending),
                                Snackbar.LENGTH_SHORT).show());
            }
        }
    }

    private void updateXeRow() {
        binding.xeRowTitle.setText(getString(R.string.xe_setting_title,
                FormatUtils.formatNumber(Prefs.getXeGrams(this))));
    }

    private void showXeDialog() {
        float pad = 24 * getResources().getDisplayMetrics().density;
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(Math.round(pad), Math.round(pad / 2), Math.round(pad), 0);

        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setSingleLine(true);
        input.setText(FormatUtils.formatNumber(Prefs.getXeGrams(this)));
        input.setSelectAllOnFocus(true);
        container.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView errorView = new TextView(this);
        errorView.setText(R.string.xe_error_range);
        errorView.setTextColor(getColor(R.color.color_error));
        errorView.setVisibility(android.view.View.GONE);
        container.addView(errorView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.xe_dialog_title)
                .setView(container)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();

        dialog.setOnShowListener(unused ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    Double value = FormatUtils.parseNumber(input.getText().toString());
                    if (value == null || value < 1 || value > 100) {
                        errorView.setVisibility(android.view.View.VISIBLE);
                        return;
                    }
                    Prefs.setXeGrams(this, value.floatValue());
                    updateXeRow();
                    dialog.dismiss();
                }));
        dialog.show();
    }

    private void selectLanguage(String tag) {
        if (tag.equals(currentLanguage())) {
            return;
        }
        pendingLanguageName = getString("ru".equals(tag) ? R.string.language_ru : R.string.language_en);
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pendingLanguageName != null) {
            outState.putString(KEY_PENDING_LANGUAGE, pendingLanguageName);
        }
    }

    private String currentLanguage() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        if (!locales.isEmpty()) {
            Locale locale = locales.get(0);
            if (locale != null) {
                return "ru".equalsIgnoreCase(locale.getLanguage()) ? "ru" : "en";
            }
        }
        return "ru".equalsIgnoreCase(Locale.getDefault().getLanguage()) ? "ru" : "en";
    }
}
