package ru.sugardiary.app;

import android.Manifest;
import android.app.Dialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.Locale;

import ru.sugardiary.app.databinding.ActivitySettingsBinding;
import ru.sugardiary.app.databinding.DialogLanguageBinding;

public class SettingsActivity extends BaseActivity {

    private static final String KEY_PENDING_LANGUAGE = "pending_language_name";
    private static final String KEY_REPORT_BUG_DIALOG_OPEN = "report_bug_dialog_open";
    private static final String KEY_REPORT_BUG_DRAFT = "report_bug_draft";

    private ActivitySettingsBinding binding;
    private DiaryRepository repository;
    private Dialog languageDialog;
    private AlertDialog reportBugDialog;
    private AlertDialog importDialog;
    private AlertDialog importErrorDialog;
    private String reportBugDraft = "";
    private boolean reportBugDialogPending;
    private String pendingLanguageName;
    private BottomSheetDialog timeZoneDialog;
    private boolean updatingDiscardSwitch;
    private boolean updatingRecordsOrderSwitch;
    private ActivityResultLauncher<String> storagePermissionLauncher;
    private ActivityResultLauncher<String[]> importFileLauncher;
    private ExportViewModel exportViewModel;
    private ImportViewModel importViewModel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ActivitySettingsBinding binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        this.binding = binding;
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        repository = new DiaryRepository(this);
        exportViewModel = new ViewModelProvider(this).get(ExportViewModel.class);
        importViewModel = new ViewModelProvider(this).get(ImportViewModel.class);
        storagePermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        startExport();
                    } else if (!isFinishing() && !isDestroyed()) {
                        exportViewModel.postPermissionDenied();
                    }
                });
        importFileLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                this::onImportFilePicked);

        binding.backButton.setOnClickListener(v -> finish());
        binding.languageCard.setOnClickListener(v -> showLanguageDialog());
        binding.timeZoneCard.setOnClickListener(v -> showTimeZoneSheet());
        binding.downloadCard.setOnClickListener(v -> onExportClicked());
        binding.uploadCard.setOnClickListener(v -> onImportClicked());
        binding.reportBugCard.setOnClickListener(v -> showReportBugDialog());
        ViewCompat.setAccessibilityDelegate(binding.languageCard, buttonDelegate());
        ViewCompat.setAccessibilityDelegate(binding.timeZoneCard, buttonDelegate());
        ViewCompat.setAccessibilityDelegate(binding.downloadCard, buttonDelegate());
        ViewCompat.setAccessibilityDelegate(binding.uploadCard, buttonDelegate());
        ViewCompat.setAccessibilityDelegate(binding.reportBugCard, buttonDelegate());
        updateVersionValue();
        updateLanguageValue();
        updateTimeZoneValue();
        updateDiscardConfirmValue();
        binding.discardConfirmRow.setOnClickListener(
                v -> binding.discardConfirmSwitch.toggle());
        binding.discardConfirmSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingDiscardSwitch) {
                return;
            }
            repository.setSkipDiscardConfirmation(!isChecked);
        });
        updateRecordsOrderValue();
        binding.recordsOrderRow.setOnClickListener(
                v -> binding.recordsOrderSwitch.toggle());
        binding.recordsOrderSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingRecordsOrderSwitch) {
                return;
            }
            updateRecordsOrderSubtitle(isChecked);
            repository.setRecordsOrder(isChecked
                    ? DiaryRepository.RECORDS_ORDER_NEWEST_FIRST
                    : DiaryRepository.RECORDS_ORDER_NEWEST_LAST);
        });

        if (savedInstanceState != null) {
            reportBugDraft = savedInstanceState.getString(KEY_REPORT_BUG_DRAFT, "");
            reportBugDialogPending =
                    savedInstanceState.getBoolean(KEY_REPORT_BUG_DIALOG_OPEN, false);
            final String pending = savedInstanceState.getString(KEY_PENDING_LANGUAGE);
            if (pending != null) {
                pendingLanguageName = null;
                binding.getRoot().post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    Snackbar snackbar = Snackbar.make(binding.getRoot(),
                            getString(R.string.language_changed, pending),
                            Snackbar.LENGTH_SHORT);
                    ViewCompat.setAccessibilityLiveRegion(snackbar.getView(),
                            ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE);
                    applySnackbarBottomInset(snackbar);
                    snackbar.show();
                    ViewCompat.requestApplyInsets(snackbar.getView());
                });
            }
        }
        if (reportBugDialogPending) {
            reportBugDialogPending = false;
            binding.getRoot().post(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showReportBugDialog();
            });
        }
    }

    private void showReportBugDialog() {
        if (isFinishing() || isDestroyed()
                || (reportBugDialog != null && reportBugDialog.isShowing())) {
            return;
        }
        View content = getLayoutInflater().inflate(R.layout.dialog_report_bug, null);
        EditText input = content.findViewById(R.id.reportBugInput);
        input.setText(reportBugDraft);
        input.setSelection(input.getText().length());
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content, 0, 0, 0, 0)
                .setNegativeButton(R.string.report_bug_cancel, null)
                .setPositiveButton(R.string.report_bug_send, null)
                .create();
        reportBugDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (reportBugDialog == d) {
                reportBugDialog = null;
                reportBugDraft = "";
            }
        });
        dialog.setOnShowListener(d -> {
            int touchTarget = getResources().getDimensionPixelSize(R.dimen.touch_target);
            Button cancel = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            Button send = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            for (Button button : new Button[]{cancel, send}) {
                if (button != null) {
                    button.setAllCaps(false);
                    button.setMinimumHeight(touchTarget);
                    button.setMinimumWidth(touchTarget);
                }
            }
            Runnable updateSend = () -> {
                if (send != null) {
                    boolean enabled = ReportBug.isSendable(input.getText());
                    send.setEnabled(enabled);
                    send.setAlpha(enabled ? 1f : 0.38f);
                }
            };
            updateSend.run();
            input.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    updateSend.run();
                }
            });
            if (cancel != null) {
                cancel.setOnClickListener(v -> dialog.dismiss());
            }
            if (send != null) {
                send.setOnClickListener(v -> {
                    String text = input.getText().toString();
                    if (!ReportBug.isSendable(text)) {
                        return;
                    }
                    if (ReportBug.launchChooser(this, text)) {
                        dialog.dismiss();
                    } else {
                        showReportBugNoApp(content);
                    }
                });
            }
        });
        dialog.show();
    }

    private void showReportBugNoApp(View anchor) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        Snackbar snackbar = Snackbar.make(anchor, R.string.report_bug_no_app,
                Snackbar.LENGTH_LONG);
        ViewCompat.setAccessibilityLiveRegion(snackbar.getView(),
                ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE);
        snackbar.show();
    }

    private void updateVersionValue() {
        binding.versionValue.setText(getString(R.string.version_label, appVersionName()));
    }

    private void updateLanguageValue() {
        boolean russian = "ru".equals(currentLanguage());
        binding.languageValue.setText(russian ? R.string.language_ru : R.string.language_en);
        binding.languageFlag.setImageResource(russian ? R.drawable.flag_ru : R.drawable.flag_us);
        binding.languageCard.setContentDescription(getString(
                R.string.language_value_desc, binding.languageValue.getText()));
    }

    private void updateTimeZoneValue() {
        String zoneId = repository.getTimeZoneId();
        binding.timeZoneValue.setText(zoneId);
        String offset = TimeZoneCatalog.utcOffset(zoneId);
        String city = TimeZoneCatalog.displayName(this, zoneId);
        if (city != null) {
            binding.timeZoneSubtitle.setText(
                    getString(R.string.time_zone_value_sub, offset, city));
        } else {
            binding.timeZoneSubtitle.setText(offset);
        }
        binding.timeZoneCard.setContentDescription(getString(
                R.string.time_zone_value_desc,
                binding.timeZoneValue.getText(),
                binding.timeZoneSubtitle.getText()));
    }

    private AccessibilityDelegateCompat buttonDelegate() {
        return new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(
                    View host, AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        };
    }

    private void onExportClicked() {
        if (exportViewModel.isInProgress() || importViewModel.isBusy()
                || isFinishing() || isDestroyed()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startExport();
            return;
        }
        if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED) {
            startExport();
            return;
        }
        storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
    }

    private void startExport() {
        if (exportViewModel.isInProgress() || importViewModel.isBusy()
                || isFinishing() || isDestroyed()) {
            return;
        }
        exportViewModel.startExport(getApplicationContext(), currentLanguage(),
                appVersionName());
        updateDataRowsEnabled();
    }

    private void onImportClicked() {
        if (exportViewModel.isInProgress() || importViewModel.isBusy()
                || isFinishing() || isDestroyed()) {
            return;
        }
        if (importViewModel.hasPendingConfirmation()) {
            showImportConfirmDialog();
            return;
        }
        importFileLauncher.launch(new String[]{
                "application/zip", "application/x-zip-compressed", "application/octet-stream"
        });
    }

    private void onImportFilePicked(@Nullable Uri uri) {
        if (uri == null) {
            updateDataRowsEnabled();
            return;
        }
        if (exportViewModel.isInProgress() || importViewModel.isBusy()
                || isFinishing() || isDestroyed()) {
            return;
        }
        importViewModel.startRead(getApplicationContext(), uri);
        updateDataRowsEnabled();
    }

    private void showImportConfirmDialog() {
        if (isFinishing() || isDestroyed() || !importViewModel.hasPendingConfirmation()
                || (importDialog != null && importDialog.isShowing())) {
            return;
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setMessage(R.string.import_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.import_confirm_replace, (d, which) -> {
                    if (importViewModel.startApply(getApplicationContext())) {
                        updateDataRowsEnabled();
                    }
                })
                .create();
        importDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (importDialog == d) {
                importDialog = null;
            }
            if (!isChangingConfigurations()) {
                importViewModel.cancelPendingImport();
            }
        });
        dialog.setOnShowListener(d -> configureDialogButtons(dialog, true));
        dialog.show();
    }

    private void showImportErrorDialog(int messageRes) {
        if (isFinishing() || isDestroyed()
                || (importErrorDialog != null && importErrorDialog.isShowing())) {
            return;
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.import_error_title)
                .setMessage(messageRes)
                .setPositiveButton(R.string.import_error_ok, null)
                .create();
        importErrorDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (importErrorDialog == d) {
                importErrorDialog = null;
            }
        });
        dialog.setOnShowListener(d -> configureDialogButtons(dialog, false));
        dialog.show();
    }

    private void configureDialogButtons(AlertDialog dialog, boolean destructivePositive) {
        int touchTarget = getResources().getDimensionPixelSize(R.dimen.touch_target);
        for (int buttonId : new int[]{
                AlertDialog.BUTTON_POSITIVE,
                AlertDialog.BUTTON_NEGATIVE,
                AlertDialog.BUTTON_NEUTRAL
        }) {
            Button button = dialog.getButton(buttonId);
            if (button != null) {
                button.setMinimumHeight(touchTarget);
                button.setMinimumWidth(touchTarget);
            }
        }
        Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (positive != null && destructivePositive) {
            positive.setTextColor(MaterialColors.getColor(positive,
                    com.google.android.material.R.attr.colorError));
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        exportViewModel.setListener(this::onExportStateChanged);
        importViewModel.setListener(this::onImportStateChanged);
        updateDataRowsEnabled();
        onExportStateChanged();
        onImportStateChanged();
    }

    @Override
    protected void onStop() {
        exportViewModel.setListener(null);
        importViewModel.setListener(null);
        super.onStop();
    }

    private void onExportStateChanged() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        updateDataRowsEnabled();
        ExportViewModel.ExportResult result = exportViewModel.takePendingResult();
        if (result == null) {
            return;
        }
        if (result.savedName != null) {
            showDataMessage(result.messageRes, result.savedName);
        } else {
            showDataMessage(result.messageRes);
        }
    }

    private void onImportStateChanged() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        updateDataRowsEnabled();
        ImportViewModel.ImportResult result = importViewModel.peekPendingResult();
        if (result != null) {
            if (result.success && result.language != null
                    && !result.language.equals(currentLanguage())) {
                AppCompatDelegate.setApplicationLocales(
                        LocaleListCompat.forLanguageTags(result.language));
                binding.getRoot().postDelayed(this::onImportStateChanged, 500);
                return;
            }
            result = importViewModel.takePendingResult();
            if (result != null) {
                if (result.success) {
                    showDataMessage(result.messageRes);
                    updateLanguageValue();
                    updateTimeZoneValue();
                    updateDiscardConfirmValue();
                    updateRecordsOrderValue();
                } else {
                    showImportErrorDialog(result.messageRes);
                }
            }
        }
        if (importViewModel.hasPendingConfirmation()) {
            binding.getRoot().post(this::showImportConfirmDialog);
        }
    }

    private void updateDataRowsEnabled() {
        if (binding == null) {
            return;
        }
        boolean enabled = !exportViewModel.isInProgress() && !importViewModel.isBusy()
                && !isFinishing() && !isDestroyed();
        binding.downloadCard.setEnabled(enabled);
        binding.uploadCard.setEnabled(enabled);
        binding.downloadCard.setAlpha(enabled ? 1f : 0.38f);
        binding.uploadCard.setAlpha(enabled ? 1f : 0.38f);
    }

    private void showDataMessage(int messageRes, Object... args) {
        String message = args.length == 0
                ? getString(messageRes)
                : getString(messageRes, args);
        Snackbar snackbar = Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG);
        ViewCompat.setAccessibilityLiveRegion(snackbar.getView(),
                ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE);
        applySnackbarBottomInset(snackbar);
        snackbar.show();
        ViewCompat.requestApplyInsets(snackbar.getView());
    }

    private String appVersionName() {
        try {
            String version = getPackageManager()
                    .getPackageInfo(getPackageName(), 0).versionName;
            return version == null ? "" : version;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private void updateDiscardConfirmValue() {
        boolean shouldConfirm = !repository.isSkipDiscardConfirmation();
        if (binding.discardConfirmSwitch.isChecked() != shouldConfirm) {
            updatingDiscardSwitch = true;
            binding.discardConfirmSwitch.setChecked(shouldConfirm);
            updatingDiscardSwitch = false;
        }
    }

    private void updateRecordsOrderValue() {
        boolean newestFirst = repository.isNewestFirst();
        if (binding.recordsOrderSwitch.isChecked() != newestFirst) {
            updatingRecordsOrderSwitch = true;
            binding.recordsOrderSwitch.setChecked(newestFirst);
            updatingRecordsOrderSwitch = false;
        }
        updateRecordsOrderSubtitle(newestFirst);
    }

    private void updateRecordsOrderSubtitle(boolean newestFirst) {
        binding.recordsOrderSubtitle.setText(newestFirst
                ? R.string.records_order_newest_first
                : R.string.records_order_newest_last);
    }

    private void showTimeZoneSheet() {
        if (isFinishing() || isDestroyed()
                || (timeZoneDialog != null && timeZoneDialog.isShowing())) {
            return;
        }
        BottomSheetDialog dialog = TimeZoneSheet.show(this, repository.getTimeZoneId(), zoneId -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            try {
                repository.setTimeZoneId(zoneId);
            } catch (IllegalArgumentException e) {
                return;
            }
            updateTimeZoneValue();
        });
        timeZoneDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (timeZoneDialog == d) {
                timeZoneDialog = null;
            }
        });
    }

    private void showLanguageDialog() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (languageDialog != null) {
            languageDialog.dismiss();
        }
        Dialog dialog = new Dialog(this);
        languageDialog = dialog;
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setTitle(R.string.language_title);
        final DialogLanguageBinding dialogBinding =
                DialogLanguageBinding.inflate(getLayoutInflater());
        final View dialogRoot = dialogBinding.getRoot();
        dialog.setContentView(dialogRoot, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowCompat.setDecorFitsSystemWindows(window, false);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                WindowManager.LayoutParams attrs = window.getAttributes();
                attrs.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                window.setAttributes(attrs);
            }
        }
        final ViewTreeObserver.OnGlobalLayoutListener layoutListener = () -> {
            if (languageDialog == dialog && dialog.isShowing() && window != null) {
                positionLanguageDialog(window, dialogRoot, binding.languageCard);
            }
        };
        dialog.setOnDismissListener(d -> {
            ViewTreeObserver activityObserver = binding.getRoot().getViewTreeObserver();
            if (activityObserver.isAlive()) {
                activityObserver.removeOnGlobalLayoutListener(layoutListener);
            }
            ViewTreeObserver dialogObserver = dialogRoot.getViewTreeObserver();
            if (dialogObserver.isAlive()) {
                dialogObserver.removeOnGlobalLayoutListener(layoutListener);
            }
            if (languageDialog == dialog) {
                languageDialog = null;
            }
        });
        ViewCompat.setOnApplyWindowInsetsListener(dialogRoot, (v, insets) -> {
            if (languageDialog == dialog && dialog.isShowing() && window != null) {
                positionLanguageDialog(window, dialogRoot, binding.languageCard);
            }
            return insets;
        });
        dialog.setOnShowListener(d -> {
            if (window != null) {
                positionLanguageDialog(window, dialogRoot, binding.languageCard);
            }
            ViewTreeObserver activityObserver = binding.getRoot().getViewTreeObserver();
            if (activityObserver.isAlive()) {
                activityObserver.addOnGlobalLayoutListener(layoutListener);
            }
            ViewTreeObserver dialogObserver = dialogRoot.getViewTreeObserver();
            if (dialogObserver.isAlive()) {
                dialogObserver.addOnGlobalLayoutListener(layoutListener);
            }
            ViewCompat.requestApplyInsets(dialogRoot);
        });

        updateLanguageDialogSelection(dialogBinding, currentLanguage());
        View initialFocus = "ru".equals(currentLanguage())
                ? dialogBinding.rowRussian
                : dialogBinding.rowEnglish;

        dialogBinding.rowRussian.setOnClickListener(v -> {
            dialog.dismiss();
            selectLanguage("ru");
        });
        dialogBinding.rowEnglish.setOnClickListener(v -> {
            dialog.dismiss();
            selectLanguage("en");
        });

        if (window != null) {
            positionLanguageDialog(window, dialogRoot, binding.languageCard);
        }
        dialog.show();
        initialFocus.post(() -> {
            if (!initialFocus.isShown()) {
                return;
            }
            initialFocus.requestFocus();
            ViewCompat.performAccessibilityAction(initialFocus,
                    AccessibilityNodeInfoCompat.ACTION_ACCESSIBILITY_FOCUS, null);
            initialFocus.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
        });
    }

    private void positionLanguageDialog(Window window, View dialogRoot, View anchor) {
        View activityRoot = binding.getRoot();
        int windowWidth = activityRoot.getWidth();
        int windowHeight = activityRoot.getHeight();
        if (windowWidth <= 0 || windowHeight <= 0) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowMetrics windowMetrics = getWindowManager().getCurrentWindowMetrics();
                Rect bounds = windowMetrics.getBounds();
                windowWidth = bounds.width();
                windowHeight = bounds.height();
            } else {
                android.util.DisplayMetrics displayMetrics = getResources().getDisplayMetrics();
                windowWidth = displayMetrics.widthPixels;
                windowHeight = displayMetrics.heightPixels;
            }
        }
        int maxWidth = getResources().getDimensionPixelSize(R.dimen.dialog_max_width);
        int horizontalMargin = getResources().getDimensionPixelSize(R.dimen.space_screen);
        int edgeMargin = getResources().getDimensionPixelSize(R.dimen.space_inner);
        int gap = getResources().getDimensionPixelSize(R.dimen.space_inner);

        int safeLeft = 0;
        int safeTop = 0;
        int safeRight = 0;
        int safeBottom = 0;
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(binding.getRoot());
        if (insets != null) {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
                            | WindowInsetsCompat.Type.ime());
            safeLeft = bars.left;
            safeTop = bars.top;
            safeRight = bars.right;
            safeBottom = bars.bottom;
        }

        int availableWidth = Math.max(0, windowWidth - safeLeft - safeRight);
        int dialogWidth = Math.min(
                Math.max(0, availableWidth - 2 * horizontalMargin), maxWidth);
        dialogRoot.measure(
                View.MeasureSpec.makeMeasureSpec(dialogWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int desiredHeight = dialogRoot.getMeasuredHeight();
        int maxHeight = Math.max(0, windowHeight - safeTop - safeBottom - 2 * edgeMargin);
        int dialogHeight = Math.min(desiredHeight, maxHeight);
        ViewGroup.LayoutParams rootParams = dialogRoot.getLayoutParams();
        int targetRootHeight = dialogHeight < desiredHeight
                ? dialogHeight
                : ViewGroup.LayoutParams.WRAP_CONTENT;
        if (rootParams != null && rootParams.height != targetRootHeight) {
            rootParams.height = targetRootHeight;
            dialogRoot.setLayoutParams(rootParams);
        }

        int[] rootLocation = new int[2];
        int[] cardLocation = new int[2];
        activityRoot.getLocationOnScreen(rootLocation);
        anchor.getLocationOnScreen(cardLocation);
        int desiredY = cardLocation[1] - rootLocation[1] + anchor.getHeight() + gap;
        int minY = safeTop + edgeMargin;
        int maxY = windowHeight - safeBottom - dialogHeight - edgeMargin;
        int y = Math.max(minY, Math.min(desiredY, maxY));
        if (maxY < minY) {
            y = minY;
        }

        int targetX = safeLeft + Math.max(0, (availableWidth - dialogWidth) / 2);
        WindowManager.LayoutParams params = window.getAttributes();
        if (params.width != dialogWidth
                || params.height != WindowManager.LayoutParams.WRAP_CONTENT
                || params.gravity != (Gravity.TOP | Gravity.LEFT)
                || params.x != targetX
                || params.y != y) {
            params.width = dialogWidth;
            params.height = WindowManager.LayoutParams.WRAP_CONTENT;
            params.gravity = Gravity.TOP | Gravity.LEFT;
            params.x = targetX;
            params.y = y;
            window.setAttributes(params);
        }
    }

    private void updateLanguageDialogSelection(DialogLanguageBinding dialogBinding, String language) {
        boolean russian = "ru".equals(language);
        bindLanguageOption(dialogBinding.rowRussian, dialogBinding.flagRussian,
                dialogBinding.titleRussian, dialogBinding.radioRussian, russian);
        bindLanguageOption(dialogBinding.rowEnglish, dialogBinding.flagEnglish,
                dialogBinding.titleEnglish, dialogBinding.radioEnglish, !russian);
    }

    private void bindLanguageOption(View row, ImageView flag, TextView title,
                                    RadioButton radio, boolean selected) {
        row.setBackgroundResource(selected
                ? R.drawable.bg_language_option_selected
                : R.drawable.bg_language_option);
        flag.setBackgroundResource(selected
                ? R.drawable.bg_icon_tile_surface
                : R.drawable.bg_icon_tile_surface_container);
        title.setTextColor(MaterialColors.getColor(title, selected
                ? com.google.android.material.R.attr.colorOnPrimaryContainer
                : com.google.android.material.R.attr.colorOnSurface));
        radio.setChecked(selected);
        row.setContentDescription(title.getText());
        ViewCompat.setAccessibilityDelegate(row, new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host,
                                                          AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(RadioButton.class.getName());
                info.setCheckable(true);
                info.setChecked(selected);
                info.setSelected(selected);
            }
        });
    }


    private void selectLanguage(String tag) {
        if (tag == null || isFinishing() || isDestroyed()
                || tag.equals(currentLanguage())) {
            return;
        }
        pendingLanguageName = getString("ru".equals(tag) ? R.string.language_ru : R.string.language_en);
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pendingLanguageName != null) {
            outState.putString(KEY_PENDING_LANGUAGE, pendingLanguageName);
        }
        if (reportBugDialog != null && reportBugDialog.isShowing()) {
            EditText input = reportBugDialog.findViewById(R.id.reportBugInput);
            if (input != null) {
                outState.putString(KEY_REPORT_BUG_DRAFT, input.getText().toString());
            }
            outState.putBoolean(KEY_REPORT_BUG_DIALOG_OPEN, true);
        }
    }

    private String currentLanguage() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        Locale appLocale = locales.isEmpty() ? null : locales.get(0);
        return FormatUtils.resolveLanguageTag(appLocale, Locale.getDefault());
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateVersionValue();
        updateLanguageValue();
        updateTimeZoneValue();
        updateDiscardConfirmValue();
        updateRecordsOrderValue();
    }

    @Override
    protected void onDestroy() {
        if (languageDialog != null) {
            languageDialog.dismiss();
            languageDialog = null;
        }
        if (timeZoneDialog != null) {
            timeZoneDialog.dismiss();
            timeZoneDialog = null;
        }
        if (reportBugDialog != null) {
            reportBugDialog.dismiss();
            reportBugDialog = null;
        }
        if (importDialog != null) {
            importDialog.dismiss();
            importDialog = null;
        }
        if (importErrorDialog != null) {
            importErrorDialog.dismiss();
            importErrorDialog = null;
        }
        if (repository != null) {
            repository.close();
        }
        super.onDestroy();
    }
}
