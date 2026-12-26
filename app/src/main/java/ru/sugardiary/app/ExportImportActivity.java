package ru.sugardiary.app;

import android.content.DialogInterface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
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
    private ActivityResultLauncher<String[]> openDocumentLauncher;

    private boolean exportWithPassword;
    private String exportPassword;
    private AlertDialog passwordDialog;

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

        openDocumentLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) {
                        readImportFile(uri);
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
        binding.importCard.setOnClickListener(v ->
                openDocumentLauncher.launch(new String[]{"application/json", "application/octet-stream", "text/plain"}));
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

    private void readImportFile(Uri uri) {
        executor.execute(() -> {
            try {
                String raw = readAll(uri);
                BackupCrypto.ParsedEnvelope envelope = BackupCrypto.parseEnvelope(raw);
                runOnUi(() -> {
                    if (envelope.encrypted) {
                        showPasswordDialog(envelope);
                    } else {
                        confirmImport(envelope.payload);
                    }
                });
            } catch (Exception e) {
                runOnUi(() -> showSnackbar(R.string.invalid_file, Snackbar.LENGTH_LONG));
            }
        });
    }

    private String readAll(Uri uri) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) {
                throw new IOException("No input stream");
            }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8 * 1024];
            int read;
            while ((read = in.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            return buffer.toString(StandardCharsets.UTF_8.name());
        }
    }

    private void showPasswordDialog(BackupCrypto.ParsedEnvelope envelope) {
        float dp = getResources().getDisplayMetrics().density;
        int pad = Math.round(24 * dp);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, pad / 2, pad, 0);

        EditText passwordInput = new EditText(this);
        passwordInput.setHint(R.string.password);
        passwordInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passwordInput.setSingleLine(true);
        container.addView(passwordInput, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView errorView = new TextView(this);
        errorView.setText(R.string.wrong_password);
        errorView.setTextColor(getColor(R.color.color_error));
        errorView.setVisibility(View.GONE);
        container.addView(errorView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.password_dialog_title)
                .setView(container)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_import, null)
                .create();

        dialog.setOnShowListener(unused -> {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
                String password = passwordInput.getText().toString();
                if (password.isEmpty()) {
                    errorView.setVisibility(View.VISIBLE);
                    return;
                }
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);
                executor.execute(() -> {
                    try {
                        String payload = BackupCrypto.decryptPayload(envelope.raw, password);
                        runOnUi(() -> {
                            if (dialog.isShowing()) {
                                dialog.dismiss();
                            }
                            confirmImport(payload);
                        });
                    } catch (Exception e) {
                        runOnUi(() -> {
                            if (dialog.isShowing()) {
                                dialog.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(true);
                                errorView.setVisibility(View.VISIBLE);
                            }
                        });
                    }
                });
            });
        });

        passwordDialog = dialog;
        dialog.show();
    }

    private void confirmImport(String payload) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.import_confirm_title)
                .setMessage(R.string.import_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_import, (dialog, which) -> applyImport(payload))
                .show();
    }

    private void applyImport(String payload) {
        executor.execute(() -> {
            DiaryRepository repository = new DiaryRepository(this);
            try {
                repository.importPayload(payload);
                runOnUi(() -> showSnackbar(R.string.import_success, Snackbar.LENGTH_SHORT));
            } catch (Exception e) {
                runOnUi(() -> showSnackbar(R.string.invalid_file, Snackbar.LENGTH_LONG));
            } finally {
                repository.close();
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
        if (passwordDialog != null && passwordDialog.isShowing()) {
            passwordDialog.dismiss();
        }
        executor.shutdownNow();
        super.onDestroy();
    }
}
