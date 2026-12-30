package ru.sugardiary.app;

import android.app.Activity;
import android.os.Build;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import ru.sugardiary.app.databinding.BottomSheetAddIndicatorBinding;

public final class AddIndicatorSheet {

    public interface Listener {
        void onAdd(String block);

        boolean isAdded(String block);
    }

    private AddIndicatorSheet() {
    }

    public static BottomSheetDialog show(Activity activity, int titleRes, Listener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        BottomSheetAddIndicatorBinding binding =
                BottomSheetAddIndicatorBinding.inflate(activity.getLayoutInflater());
        binding.sheetTitle.setText(titleRes);
        dialog.setContentView(binding.getRoot());

        bindRow(binding.optSugar, binding.optSugarSub, binding.optSugarCheck,
                binding.optSugarChevron, EntryActivity.BLOCK_SUGAR, listener, dialog);
        bindRow(binding.optFood, binding.optFoodSub, binding.optFoodCheck,
                binding.optFoodChevron, EntryActivity.BLOCK_FOOD, listener, dialog);
        bindRow(binding.optInsulin, binding.optInsulinSub, binding.optInsulinCheck,
                binding.optInsulinChevron, EntryActivity.BLOCK_INSULIN, listener, dialog);
        bindRow(binding.optComment, binding.optCommentSub, binding.optCommentCheck,
                binding.optCommentChevron, EntryActivity.BLOCK_COMMENT, listener, dialog);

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

    private static void bindRow(View row, TextView subtitle, View check, View chevron,
                                String block, Listener listener, BottomSheetDialog dialog) {
        if (listener.isAdded(block)) {
            subtitle.setText(R.string.already_added);
            subtitle.setVisibility(View.VISIBLE);
            check.setVisibility(View.VISIBLE);
            chevron.setVisibility(View.GONE);
            row.setEnabled(false);
            row.setClickable(false);
            row.setFocusable(false);
            row.setAlpha(0.55f);
        } else {
            subtitle.setVisibility(View.GONE);
            check.setVisibility(View.GONE);
            chevron.setVisibility(View.VISIBLE);
            row.setAlpha(1f);
            row.setOnClickListener(v -> {
                dialog.dismiss();
                listener.onAdd(block);
            });
        }
    }
}
