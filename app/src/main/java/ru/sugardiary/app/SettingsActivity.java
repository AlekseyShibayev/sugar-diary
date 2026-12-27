package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.Arrays;
import java.util.Locale;
import java.util.TimeZone;

import ru.sugardiary.app.databinding.ActivitySettingsBinding;

public class SettingsActivity extends BaseActivity {

    private static final String KEY_PENDING_LANGUAGE = "pending_language_name";

    private ActivitySettingsBinding binding;
    private DiaryRepository repository;
    private String pendingLanguageName;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ActivitySettingsBinding binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        this.binding = binding;
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        repository = new DiaryRepository(this);

        binding.backButton.setOnClickListener(v -> finish());
        binding.exportImportRow.setOnClickListener(v ->
                startActivity(new Intent(this, ExportImportActivity.class)));
        binding.timeZoneRow.setOnClickListener(v -> showTimeZoneDialog());
        updateTimeZoneValue();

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

    private void updateTimeZoneValue() {
        binding.timeZoneValue.setText(repository.getTimeZoneId());
    }

    private void showTimeZoneDialog() {
        String[] ids = TimeZone.getAvailableIDs();
        Arrays.sort(ids);
        String current = repository.getTimeZoneId();
        int checked = Arrays.asList(ids).indexOf(current);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.time_zone_dialog_title)
                .setSingleChoiceItems(ids, checked, (dialog, which) -> {
                    repository.setTimeZoneId(ids[which]);
                    updateTimeZoneValue();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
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

    @Override
    protected void onDestroy() {
        repository.close();
        super.onDestroy();
    }
}
