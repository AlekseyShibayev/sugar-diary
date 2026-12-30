package ru.sugardiary.app;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import ru.sugardiary.app.databinding.BottomSheetAddIndicatorBinding;

public final class AddIndicatorSheet {

    public interface Listener {
        void onAdd(String block);

        boolean isAdded(String block);
    }

    private AddIndicatorSheet() {
    }

    public static void show(Activity activity, int titleRes, Listener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        BottomSheetAddIndicatorBinding binding =
                BottomSheetAddIndicatorBinding.inflate(activity.getLayoutInflater());
        binding.sheetTitle.setText(titleRes);
        dialog.setContentView(binding.getRoot());

        bindRow(binding.optSugar, binding.optSugarIcon, binding.optSugarSub,
                binding.optSugarCheck, binding.optSugarChevron, EntryActivity.BLOCK_SUGAR,
                listener, dialog);
        bindRow(binding.optFood, binding.optFoodIcon, binding.optFoodSub,
                binding.optFoodCheck, binding.optFoodChevron, EntryActivity.BLOCK_FOOD,
                listener, dialog);
        bindRow(binding.optInsulin, binding.optInsulinIcon, binding.optInsulinSub,
                binding.optInsulinCheck, binding.optInsulinChevron, EntryActivity.BLOCK_INSULIN,
                listener, dialog);
        bindRow(binding.optComment, binding.optCommentIcon, binding.optCommentSub,
                binding.optCommentCheck, binding.optCommentChevron, EntryActivity.BLOCK_COMMENT,
                listener, dialog);

        final int initialBottom = binding.getRoot().getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(),
                    initialBottom + bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(binding.getRoot());

        dialog.setOnShowListener(d -> {
            FrameLayout sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                sheet.setBackgroundResource(android.R.color.transparent);
            }
        });
        dialog.show();
    }

    private static void bindRow(View row, View iconTile, TextView subtitle, View check,
                                View chevron, String block, Listener listener,
                                BottomSheetDialog dialog) {
        if (listener.isAdded(block)) {
            subtitle.setText(R.string.already_added);
            subtitle.setVisibility(View.VISIBLE);
            check.setVisibility(View.VISIBLE);
            chevron.setVisibility(View.GONE);
            row.setEnabled(false);
            row.setClickable(false);
            row.setFocusable(false);
            row.setAlpha(1f);
            iconTile.setAlpha(0.55f);
            check.setAlpha(0.55f);
            chevron.setAlpha(0.55f);
        } else {
            subtitle.setVisibility(View.GONE);
            check.setVisibility(View.GONE);
            chevron.setVisibility(View.VISIBLE);
            row.setAlpha(1f);
            iconTile.setAlpha(1f);
            check.setAlpha(1f);
            chevron.setAlpha(1f);
            row.setOnClickListener(v -> {
                dialog.dismiss();
                listener.onAdd(block);
            });
        }
    }
}
