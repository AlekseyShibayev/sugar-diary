package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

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

        setupQuickCard(binding.quickSugar, R.string.quick_sugar, R.string.quick_sugar_sub,
                EntryActivity.BLOCK_SUGAR);
        setupQuickCard(binding.quickFood, R.string.quick_food, R.string.quick_food_sub,
                EntryActivity.BLOCK_FOOD);
        setupQuickCard(binding.quickInsulin, R.string.quick_insulin,
                R.string.quick_insulin_sub, EntryActivity.BLOCK_INSULIN);
        setupQuickCard(binding.quickComment, R.string.quick_comment, 0,
                EntryActivity.BLOCK_COMMENT);
        setupFullEntryCard(binding.fullEntry);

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

    private void setupQuickCard(View card, int titleRes, int subtitleRes, String block) {
        String title = getString(titleRes);
        String description = subtitleRes == 0
                ? title
                : getString(R.string.quick_action_desc, title, getString(subtitleRes));
        card.setContentDescription(description);
        card.setOnClickListener(v -> openEntry(block));
        ViewCompat.setAccessibilityDelegate(card, buttonDelegate());
    }

    private void setupFullEntryCard(View card) {
        card.setContentDescription(getString(R.string.full_entry));
        card.setOnClickListener(v -> openFullEntry());
        ViewCompat.setAccessibilityDelegate(card, buttonDelegate());
    }

    private AccessibilityDelegateCompat buttonDelegate() {
        return new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(
                    @NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        };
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

    private void openFullEntry() {
        Intent intent = new Intent(this, EntryActivity.class);
        intent.putExtra(EntryActivity.EXTRA_ALL_BLOCKS, true);
        launch(intent);
    }
}
