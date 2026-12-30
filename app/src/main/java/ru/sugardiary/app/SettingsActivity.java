package ru.sugardiary.app;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;

import java.util.Locale;

import ru.sugardiary.app.databinding.ActivitySettingsBinding;
import ru.sugardiary.app.databinding.DialogLanguageBinding;

public class SettingsActivity extends BaseActivity {

    private static final String KEY_PENDING_LANGUAGE = "pending_language_name";

    private ActivitySettingsBinding binding;
    private DiaryRepository repository;
    private Dialog languageDialog;
    private String pendingLanguageName;
    private BottomSheetDialog timeZoneDialog;
    private boolean updatingDiscardSwitch;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ActivitySettingsBinding binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        this.binding = binding;
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        repository = new DiaryRepository(this);

        binding.backButton.setOnClickListener(v -> finish());
        binding.languageCard.setOnClickListener(v -> showLanguageDialog());
        binding.timeZoneCard.setOnClickListener(v -> showTimeZoneSheet());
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

        if (savedInstanceState != null) {
            final String pending = savedInstanceState.getString(KEY_PENDING_LANGUAGE);
            if (pending != null) {
                pendingLanguageName = null;
                binding.getRoot().post(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    Snackbar.make(binding.getRoot(),
                            getString(R.string.language_changed, pending),
                            Snackbar.LENGTH_SHORT).show();
                });
            }
        }
    }

    private void updateLanguageValue() {
        boolean russian = "ru".equals(currentLanguage());
        binding.languageValue.setText(russian ? R.string.language_ru : R.string.language_en);
        binding.languageFlag.setImageResource(russian ? R.drawable.flag_ru : R.drawable.flag_us);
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
    }

    private void updateDiscardConfirmValue() {
        boolean shouldConfirm = !repository.isSkipDiscardConfirmation();
        if (binding.discardConfirmSwitch.isChecked() != shouldConfirm) {
            updatingDiscardSwitch = true;
            binding.discardConfirmSwitch.setChecked(shouldConfirm);
            updatingDiscardSwitch = false;
        }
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
        DialogLanguageBinding dialogBinding = DialogLanguageBinding.inflate(getLayoutInflater());
        dialog.setContentView(dialogBinding.getRoot());

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        }
        dialog.setOnDismissListener(d -> {
            if (languageDialog == dialog) {
                languageDialog = null;
            }
        });

        updateLanguageDialogSelection(dialogBinding, currentLanguage());

        dialogBinding.rowRussian.setOnClickListener(v -> {
            dialog.dismiss();
            selectLanguage("ru");
        });
        dialogBinding.rowEnglish.setOnClickListener(v -> {
            dialog.dismiss();
            selectLanguage("en");
        });

        dialog.show();

        if (window != null) {
            int screenWidth = getResources().getDisplayMetrics().widthPixels;
            int maxWidth = getResources().getDimensionPixelSize(R.dimen.dialog_max_width);
            int horizontalMargin = getResources().getDimensionPixelSize(R.dimen.space_screen);
            int gap = getResources().getDimensionPixelSize(R.dimen.space_inner);
            int[] cardLocation = new int[2];
            binding.languageCard.getLocationOnScreen(cardLocation);
            WindowManager.LayoutParams params = window.getAttributes();
            params.width = Math.min(screenWidth - 2 * horizontalMargin, maxWidth);
            params.height = WindowManager.LayoutParams.WRAP_CONTENT;
            params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            params.y = cardLocation[1] + binding.languageCard.getHeight() + gap;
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
        title.setTextColor(getColor(selected
                ? R.color.color_on_primary_container
                : R.color.color_on_surface));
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
    }

    private String currentLanguage() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        Locale appLocale = locales.isEmpty() ? null : locales.get(0);
        return FormatUtils.resolveLanguageTag(appLocale, Locale.getDefault());
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateLanguageValue();
        updateTimeZoneValue();
        updateDiscardConfirmValue();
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
        if (repository != null) {
            repository.close();
        }
        super.onDestroy();
    }
}
