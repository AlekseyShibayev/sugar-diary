package ru.sugardiary.app;

import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;

import com.google.android.material.snackbar.Snackbar;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ru.sugardiary.app.databinding.ActivityExportImportBinding;

public class ExportImportActivity extends BaseActivity {

    private ActivityExportImportBinding binding;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ActivityResultLauncher<String> createDocumentLauncher;

    private boolean exportWithPassword;
    private String exportPassword;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        createDocumentLauncher = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/json"),
                uri -> {
                    if (uri != null) {
                        writeExport(uri);
                    }
                });

        binding = ActivityExportImportBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        binding.backButton.setOnClickListener(v -> finish());

        binding.protectCheckbox.setOnCheckedChangeListener((buttonView, checked) ->
                updatePasswordSection(checked));
        updatePasswordSection(binding.protectCheckbox.isChecked());

        binding.exportCard.setOnClickListener(v -> onExportClicked());
        // TODO: implement import later. For now the import entry point is a stub.
        binding.importCard.setOnClickListener(v ->
                showSnackbar(R.string.import_todo, Snackbar.LENGTH_SHORT));
    }

    private void updatePasswordSection(boolean checked) {
        binding.passwordSection.setVisibility(checked ? View.VISIBLE : View.GONE);
        binding.passwordHint.setText(checked ? R.string.password_hint_saved : R.string.password_warning_plain);
    }

    private void onExportClicked() {
        binding.passwordLayout.setError(null);
        binding.passwordRepeatLayout.setError(null);

        boolean protect = binding.protectCheckbox.isChecked();
        if (protect) {
            String password = textOf(binding.passwordInput);
            String repeat = textOf(binding.passwordRepeatInput);
            if (password.isEmpty()) {
                binding.passwordLayout.setError(getString(R.string.password_required));
                return;
            }
            if (!password.equals(repeat)) {
                binding.passwordRepeatLayout.setError(getString(R.string.password_mismatch));
                return;
            }
            exportWithPassword = true;
            exportPassword = password;
        } else {
            exportWithPassword = false;
            exportPassword = null;
        }

        String defaultName = "sugar-diary-backup-"
                + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date())
                + ".json";
        createDocumentLauncher.launch(defaultName);
    }

    private void writeExport(Uri uri) {
        final boolean encrypt = exportWithPassword;
        final String password = exportPassword;
        exportPassword = null;

        executor.execute(() -> {
            try {
                DiaryRepository repository = new DiaryRepository(this);
                String payload;
                try {
                    payload = repository.exportPayload();
                } finally {
                    repository.close();
                }
                String content = encrypt
                        ? BackupCrypto.encryptBackup(payload, password)
                        : BackupCrypto.buildPlainBackup(payload);
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    if (out == null) {
                        throw new IOException("No output stream");
                    }
                    out.write(content.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                }
                runOnUi(() -> showSnackbar(R.string.export_success, Snackbar.LENGTH_SHORT));
            } catch (Exception e) {
                runOnUi(() -> showSnackbar(R.string.export_failed, Snackbar.LENGTH_LONG));
            }
        });
    }

    private void showSnackbar(int messageRes, int duration) {
        Snackbar.make(binding.getRoot(), messageRes, duration).show();
    }

    private void runOnUi(Runnable action) {
        mainHandler.post(() -> {
            if (!isFinishing() && !isDestroyed()) {
                action.run();
            }
        });
    }

    private String textOf(EditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
