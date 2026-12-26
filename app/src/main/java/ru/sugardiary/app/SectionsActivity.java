package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import ru.sugardiary.app.databinding.ActivitySectionsBinding;

public class SectionsActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ActivitySectionsBinding binding = ActivitySectionsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        binding.backButton.setOnClickListener(v -> finish());
        binding.settingsButton.setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        binding.recordsButton.setOnClickListener(v ->
                Toast.makeText(this, R.string.coming_soon, Toast.LENGTH_SHORT).show());
        binding.exportImportButton.setOnClickListener(v ->
                Toast.makeText(this, R.string.coming_soon, Toast.LENGTH_SHORT).show());
    }
}
