package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatDelegate;

import ru.sugardiary.app.databinding.ActivityMainBinding;

public class MainActivity extends BaseActivity {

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
        applySystemBarInsets(binding.getRoot());

        binding.quickSugar.setOnClickListener(v -> openEntry(EntryActivity.BLOCK_SUGAR));
        binding.quickFood.setOnClickListener(v -> openEntry(EntryActivity.BLOCK_FOOD));
        binding.quickInsulin.setOnClickListener(v -> openEntry(EntryActivity.BLOCK_INSULIN));
        binding.quickComment.setOnClickListener(v -> openEntry(EntryActivity.BLOCK_COMMENT));
        binding.navDiary.setSelected(true);
        binding.navRecords.setOnClickListener(v ->
                startActivity(new Intent(this, RecordsActivity.class)));
        binding.navSettings.setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
    }

    private void openEntry(String block) {
        Intent intent = new Intent(this, EntryActivity.class);
        intent.putExtra(EntryActivity.EXTRA_INITIAL_BLOCK, block);
        startActivity(intent);
    }
}
