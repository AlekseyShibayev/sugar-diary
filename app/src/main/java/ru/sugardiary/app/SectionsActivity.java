package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;

import ru.sugardiary.app.databinding.ActivitySectionsBinding;

public class SectionsActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ActivitySectionsBinding binding = ActivitySectionsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        binding.backButton.setOnClickListener(v -> finish());
        binding.recordsCard.setOnClickListener(v ->
                startActivity(new Intent(this, RecordsActivity.class)));
        binding.settingsCard.setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
    }
}
