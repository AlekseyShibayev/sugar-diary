package ru.sugardiary.app;

import android.app.Activity;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import ru.sugardiary.app.databinding.BottomSheetAddIndicatorBinding;

public final class AddIndicatorSheet {

    public static final String FULL_ENTRY = "full_entry";

    public interface Listener {
        void onAdd(String block);

        boolean isAdded(String block);
    }

    private AddIndicatorSheet() {
    }

    public static BottomSheetDialog show(Activity activity, int titleRes, Listener listener) {
        return show(activity, titleRes, false, listener);
    }

    public static BottomSheetDialog show(Activity activity, int titleRes,
                                         boolean showFullEntry, Listener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        BottomSheetAddIndicatorBinding binding =
                BottomSheetAddIndicatorBinding.inflate(activity.getLayoutInflater());
        binding.sheetTitle.setText(titleRes);
        ViewCompat.setAccessibilityPaneTitle(binding.getRoot(), activity.getString(titleRes));
        dialog.setContentView(binding.getRoot());

        bindRow(binding.optSugar, binding.optSugarIcon, binding.optSugarTitle,
                binding.optSugarSub, binding.optSugarCheck, binding.optSugarChevron,
                EntryActivity.BLOCK_SUGAR, listener, dialog);
        bindRow(binding.optFood, binding.optFoodIcon, binding.optFoodTitle,
                binding.optFoodSub, binding.optFoodCheck, binding.optFoodChevron,
                EntryActivity.BLOCK_FOOD, listener, dialog);
        bindRow(binding.optInsulin, binding.optInsulinIcon, binding.optInsulinTitle,
                binding.optInsulinSub, binding.optInsulinCheck, binding.optInsulinChevron,
                EntryActivity.BLOCK_INSULIN, listener, dialog);
        bindRow(binding.optComment, binding.optCommentIcon, binding.optCommentTitle,
                binding.optCommentSub, binding.optCommentCheck, binding.optCommentChevron,
                EntryActivity.BLOCK_COMMENT, listener, dialog);
        if (showFullEntry) {
            bindAvailableRow(binding.optFullEntry, binding.optFullEntryIcon,
                    binding.optFullEntryTitle, binding.optFullEntrySub,
                    binding.optFullEntryCheck, binding.optFullEntryChevron,
                    FULL_ENTRY, listener, dialog);
            ViewGroup.LayoutParams params = binding.optComment.getLayoutParams();
            if (params instanceof ViewGroup.MarginLayoutParams) {
                ((ViewGroup.MarginLayoutParams) params).bottomMargin =
                        activity.getResources().getDimensionPixelSize(R.dimen.space_inner);
                binding.optComment.setLayoutParams(params);
            }
        } else {
            binding.optFullEntry.setVisibility(View.GONE);
        }

        final int initialLeft = binding.getRoot().getPaddingLeft();
        final int initialTop = binding.getRoot().getPaddingTop();
        final int initialRight = binding.getRoot().getPaddingRight();
        final int initialBottom = binding.getRoot().getPaddingBottom();
        final int[] topInset = {0};
        final NestedScrollView sheetScroll = (NestedScrollView) binding.getRoot();
        final Runnable fitHeight = () ->
                SheetInsets.fitHeight(sheetScroll, binding.sheetContent, topInset[0]);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets safe = SheetInsets.safeInsets(insets);
            Insets extra = SheetInsets.extraSheetInsets(v, insets);
            topInset[0] = safe.top;
            v.setPadding(initialLeft + extra.left, initialTop + extra.top,
                    initialRight + extra.right, initialBottom + extra.bottom);
            fitHeight.run();
            v.post(() -> SheetInsets.scrollFocusedIntoView(sheetScroll));
            return insets;
        });
        ViewCompat.requestApplyInsets(binding.getRoot());
        sheetScroll.post(fitHeight);

        final ViewTreeObserver.OnGlobalLayoutListener layoutListener = () -> {
            fitHeight.run();
            sheetScroll.post(() -> SheetInsets.scrollFocusedIntoView(sheetScroll));
        };
        final ViewTreeObserver.OnGlobalFocusChangeListener focusChangeListener =
                (oldFocus, newFocus) -> {
                    if (newFocus != null) {
                        sheetScroll.post(() -> SheetInsets.scrollFocusedIntoView(sheetScroll));
                    }
                };
        sheetScroll.getViewTreeObserver().addOnGlobalLayoutListener(layoutListener);
        sheetScroll.getViewTreeObserver().addOnGlobalFocusChangeListener(focusChangeListener);
        sheetScroll.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                ViewTreeObserver observer = sheetScroll.getViewTreeObserver();
                if (observer.isAlive()) {
                    observer.removeOnGlobalLayoutListener(layoutListener);
                    observer.removeOnGlobalFocusChangeListener(focusChangeListener);
                }
                sheetScroll.removeOnAttachStateChangeListener(this);
            }
        });

        dialog.setOnShowListener(d -> {
            // Material BottomSheetDialog.onCreate() forces SOFT_INPUT_ADJUST_RESIZE, so the
            // override has to be applied after the dialog window is created. On API < 30
            // ADJUST_NOTHING would hide IME insets from WindowInsetsCompat, so keep resize there.
            if (dialog.getWindow() != null) {
                dialog.getWindow().setSoftInputMode(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                        ? WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
                        : WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
            FrameLayout sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                sheet.setBackgroundResource(android.R.color.transparent);
            }
            sheetScroll.post(fitHeight);
        });
        dialog.show();
        return dialog;
    }

    private static void bindRow(View row, View iconTile, TextView title, TextView subtitle,
                                View check, View chevron, String block, Listener listener,
                                BottomSheetDialog dialog) {
        String titleText = title.getText().toString();
        boolean added = listener.isAdded(block);
        row.setSelected(added);
        iconTile.setSelected(added);
        title.setSelected(added);
        subtitle.setSelected(added);
        check.setSelected(added);
        chevron.setSelected(added);
        if (added) {
            subtitle.setText(R.string.already_added);
            subtitle.setVisibility(View.VISIBLE);
            check.setVisibility(View.VISIBLE);
            chevron.setVisibility(View.GONE);
            row.setEnabled(false);
            row.setClickable(false);
            row.setFocusable(false);
            row.setAlpha(1f);
            iconTile.setAlpha(1f);
            check.setAlpha(1f);
            chevron.setAlpha(1f);
            ViewCompat.setImportantForAccessibility(
                    row, ViewCompat.IMPORTANT_FOR_ACCESSIBILITY_YES);
            String alreadyAdded = row.getContext().getString(R.string.already_added);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                row.setContentDescription(titleText);
                row.setStateDescription(alreadyAdded);
            } else {
                row.setContentDescription(row.getContext().getString(
                        R.string.option_already_added_desc, titleText, alreadyAdded));
            }
            ViewCompat.setAccessibilityDelegate(row, optionDelegate(false));
        } else {
            subtitle.setVisibility(View.GONE);
            check.setVisibility(View.GONE);
            chevron.setVisibility(View.VISIBLE);
            row.setAlpha(1f);
            iconTile.setAlpha(1f);
            check.setAlpha(1f);
            chevron.setAlpha(1f);
            row.setContentDescription(titleText);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                row.setStateDescription(null);
            }
            ViewCompat.setAccessibilityDelegate(row, optionDelegate(true));
            row.setOnClickListener(v -> {
                dialog.dismiss();
                listener.onAdd(block);
            });
        }
    }

    private static void bindAvailableRow(View row, View iconTile, TextView title,
                                         TextView subtitle, View check, View chevron,
                                         String option, Listener listener,
                                         BottomSheetDialog dialog) {
        String titleText = title.getText().toString();
        row.setSelected(false);
        iconTile.setSelected(false);
        title.setSelected(false);
        subtitle.setSelected(false);
        check.setSelected(false);
        chevron.setSelected(false);
        subtitle.setVisibility(View.GONE);
        check.setVisibility(View.GONE);
        chevron.setVisibility(View.VISIBLE);
        row.setAlpha(1f);
        iconTile.setAlpha(1f);
        check.setAlpha(1f);
        chevron.setAlpha(1f);
        row.setContentDescription(titleText);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            row.setStateDescription(null);
        }
        ViewCompat.setAccessibilityDelegate(row, optionDelegate(true));
        row.setOnClickListener(v -> {
            dialog.dismiss();
            listener.onAdd(option);
        });
    }

    private static AccessibilityDelegateCompat optionDelegate(boolean enabled) {
        return new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(
                    @NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
                info.setEnabled(enabled);
                if (!enabled) {
                    info.setClickable(false);
                    info.removeAction(
                            AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK);
                }
            }
        };
    }
}
