package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import ru.sugardiary.app.databinding.ActivityLanguageBinding;

public class LanguageActivity extends BaseActivity {

    private boolean choosingLanguage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ActivityLanguageBinding binding = ActivityLanguageBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        binding.buttonRussian.setOnClickListener(v -> chooseLanguage("ru"));
        binding.buttonEnglish.setOnClickListener(v -> chooseLanguage("en"));
    }

    private void chooseLanguage(String languageTag) {
        if (choosingLanguage || isFinishing() || isDestroyed()) {
            return;
        }
        choosingLanguage = true;
        AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(languageTag));

        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
