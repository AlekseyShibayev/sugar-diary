package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;

import ru.sugardiary.app.databinding.ActivityLanguageBinding;

public class LanguageActivity extends BaseActivity {

    private boolean choosingLanguage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ActivityLanguageBinding binding = ActivityLanguageBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        ViewCompat.setAccessibilityPaneTitle(binding.getRoot(),
                getString(R.string.language_title));
        setupLanguageButton(binding.buttonRussian, "ru");
        setupLanguageButton(binding.buttonEnglish, "en");
    }

    private void setupLanguageButton(View button, String languageTag) {
        button.setOnClickListener(v -> chooseLanguage(languageTag));
        ViewCompat.setAccessibilityDelegate(button, new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(
                    @NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        });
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
