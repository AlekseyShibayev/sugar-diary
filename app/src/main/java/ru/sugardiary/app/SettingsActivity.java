package ru.sugardiary.app;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

import ru.sugardiary.app.databinding.ActivitySettingsBinding;

public class SettingsActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ActivitySettingsBinding binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        binding.backButton.setOnClickListener(v -> finish());

        if ("ru".equals(currentLanguage())) {
            binding.radioRussian.setChecked(true);
        } else {
            binding.radioEnglish.setChecked(true);
        }

        binding.languageGroup.setOnCheckedChangeListener((group, checkedId) -> {
            String tag;
            if (checkedId == R.id.radioRussian) {
                tag = "ru";
            } else if (checkedId == R.id.radioEnglish) {
                tag = "en";
            } else {
                return;
            }
            if (!tag.equals(currentLanguage())) {
                AppCompatDelegate.setApplicationLocales(
                        LocaleListCompat.forLanguageTags(tag));
            }
        });
    }

    private String currentLanguage() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        if (!locales.isEmpty()) {
            Locale locale = locales.get(0);
            if (locale != null) {
                return locale.getLanguage();
            }
        }
        return Locale.getDefault().getLanguage();
    }
}
