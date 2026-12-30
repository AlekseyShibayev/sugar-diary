package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;

import ru.sugardiary.app.databinding.ActivityMainBinding;

public class MainActivity extends BaseActivity {

    private boolean navigationInProgress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (AppCompatDelegate.getApplicationLocales().isEmpty()) {
            startActivity(new Intent(this, LanguageActivity.class));
            finish();
            return;
        }

        ActivityMainBinding binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot(), binding.bottomNav);

        binding.quickSugar.setOnClickListener(v -> openEntry(EntryActivity.BLOCK_SUGAR));
        binding.quickFood.setOnClickListener(v -> openEntry(EntryActivity.BLOCK_FOOD));
        binding.quickInsulin.setOnClickListener(v -> openEntry(EntryActivity.BLOCK_INSULIN));
        binding.quickComment.setOnClickListener(v -> openEntry(EntryActivity.BLOCK_COMMENT));

        binding.navDiary.setSelected(true);
        setupNavItem(binding.navDiary);
        setupNavItem(binding.navRecords);
        setupNavItem(binding.navSettings);
        binding.navDiary.setOnClickListener(v -> binding.navDiary.setSelected(true));
        binding.navRecords.setOnClickListener(v ->
                launch(new Intent(this, RecordsActivity.class)));
        binding.navSettings.setOnClickListener(v ->
                launch(new Intent(this, SettingsActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        navigationInProgress = false;
    }

    private void launch(Intent intent) {
        if (navigationInProgress || isFinishing() || isDestroyed()) {
            return;
        }
        navigationInProgress = true;
        startActivity(intent);
    }

    private void setupNavItem(View item) {
        ViewCompat.setAccessibilityDelegate(item, new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(
                    @NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setRoleDescription(getString(R.string.nav_tab_role));
                info.setSelected(host.isSelected());
            }
        });
    }

    private void openEntry(String block) {
        Intent intent = new Intent(this, EntryActivity.class);
        intent.putExtra(EntryActivity.EXTRA_INITIAL_BLOCK, block);
        launch(intent);
    }
}
