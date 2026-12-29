package ru.sugardiary.app;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Build;
import android.os.LocaleList;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.RadioButton;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ru.sugardiary.app.databinding.BottomSheetTimeZoneBinding;
import ru.sugardiary.app.databinding.ItemTimeZoneBinding;

public final class TimeZoneSheet {

    public interface Listener {
        void onSelected(String zoneId);
    }

    private TimeZoneSheet() {
    }

    public static BottomSheetDialog show(Activity activity, String currentZoneId, Listener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        BottomSheetTimeZoneBinding binding =
                BottomSheetTimeZoneBinding.inflate(activity.getLayoutInflater());
        dialog.setContentView(binding.getRoot());

        final int minList = activity.getResources().getDimensionPixelSize(R.dimen.time_zone_list_min);
        final int maxList = activity.getResources().getDimensionPixelSize(R.dimen.time_zone_list_max);
        final int chrome = activity.getResources().getDimensionPixelSize(R.dimen.time_zone_sheet_chrome);
        final int rowEstimate = activity.getResources().getDimensionPixelSize(R.dimen.time_zone_row_estimate);
        final int listPaddingBottom = activity.getResources().getDimensionPixelSize(R.dimen.space_inner);
        final int[] baseListHeight = {0};
        final String[] currentQuery = {""};

        List<TimeZoneCatalog.Option> options = TimeZoneCatalog.sortedOptions(activity);
        TimeZoneAdapter adapter = new TimeZoneAdapter(activity, options, currentZoneId, zoneId -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            dialog.dismiss();
            listener.onSelected(zoneId);
        });
        binding.timeZoneList.setLayoutManager(new LinearLayoutManager(activity));
        binding.timeZoneList.setAdapter(adapter);

        baseListHeight[0] = Math.max(minList,
                Math.min(maxList, windowHeight(activity) - chrome));
        updateListHeight(binding.timeZoneList, binding.emptyText, adapter.getItemCount(),
                baseListHeight[0], rowEstimate, listPaddingBottom, false);
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).zoneId.equals(currentZoneId)) {
                ((LinearLayoutManager) binding.timeZoneList.getLayoutManager())
                        .scrollToPositionWithOffset(i, 0);
                break;
            }
        }

        binding.searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String query = s == null ? "" : s.toString();
                currentQuery[0] = query;
                adapter.filter(query);
                boolean empty = adapter.getItemCount() == 0;
                boolean wasEmpty = binding.emptyText.getVisibility() == View.VISIBLE;
                updateListHeight(binding.timeZoneList, binding.emptyText, adapter.getItemCount(),
                        baseListHeight[0], rowEstimate, listPaddingBottom,
                        !query.trim().isEmpty());
                if (empty && !wasEmpty) {
                    binding.emptyText.announceForAccessibility(
                            activity.getString(R.string.time_zone_no_results));
                }
                binding.timeZoneList.scrollToPosition(0);
            }
        });

        binding.cancelButton.setOnClickListener(v -> dialog.dismiss());

        final int initialLeft = binding.getRoot().getPaddingLeft();
        final int initialTop = binding.getRoot().getPaddingTop();
        final int initialRight = binding.getRoot().getPaddingRight();
        final int initialBottom = binding.getRoot().getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(
                    initialLeft + bars.left,
                    initialTop,
                    initialRight + bars.right,
                    initialBottom + bars.bottom);
            int available = windowHeight(activity) - bars.top - bars.bottom - chrome;
            baseListHeight[0] = Math.max(minList, Math.min(maxList, available));
            updateListHeight(binding.timeZoneList, binding.emptyText, adapter.getItemCount(),
                    baseListHeight[0], rowEstimate, listPaddingBottom,
                    !currentQuery[0].trim().isEmpty());
            return insets;
        });
        ViewCompat.requestApplyInsets(binding.getRoot());

        dialog.setOnShowListener(d -> {
            FrameLayout sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                sheet.setBackgroundResource(android.R.color.transparent);
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(sheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        });
        dialog.show();
        return dialog;
    }

    private static void updateListHeight(RecyclerView list, View emptyText, int count,
                                         int baseHeight, int rowEstimate, int paddingBottom,
                                         boolean hasQuery) {
        if (count == 0) {
            list.setVisibility(View.GONE);
            emptyText.setVisibility(View.VISIBLE);
            return;
        }
        emptyText.setVisibility(View.GONE);
        list.setVisibility(View.VISIBLE);
        int height = baseHeight;
        if (hasQuery) {
            height = Math.min(baseHeight,
                    Math.max(rowEstimate, count * rowEstimate + paddingBottom));
        }
        ViewGroup.LayoutParams params = list.getLayoutParams();
        if (params.height != height) {
            params.height = height;
            list.setLayoutParams(params);
        }
    }

    @SuppressWarnings("deprecation")
    private static int windowHeight(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return activity.getWindowManager().getCurrentWindowMetrics().getBounds().height();
        }
        DisplayMetrics metrics = new DisplayMetrics();
        activity.getWindowManager().getDefaultDisplay().getRealMetrics(metrics);
        return metrics.heightPixels;
    }

    private static final class TimeZoneAdapter
            extends RecyclerView.Adapter<TimeZoneAdapter.Holder> {

        private final Activity activity;
        private final List<TimeZoneCatalog.Option> allOptions;
        private final List<TimeZoneCatalog.Option> visibleOptions = new ArrayList<>();
        private final String selectedZoneId;
        private final Listener listener;
        private final Locale locale;

        TimeZoneAdapter(Activity activity, List<TimeZoneCatalog.Option> options,
                        String selectedZoneId, Listener listener) {
            this.activity = activity;
            this.allOptions = options;
            this.selectedZoneId = selectedZoneId;
            this.listener = listener;
            Configuration configuration = activity.getResources().getConfiguration();
            LocaleList locales = configuration.getLocales();
            this.locale = locales.isEmpty() ? Locale.getDefault() : locales.get(0);
            visibleOptions.addAll(options);
        }

        void filter(String rawQuery) {
            String query = rawQuery.trim().toLowerCase(locale);
            visibleOptions.clear();
            if (query.isEmpty()) {
                visibleOptions.addAll(allOptions);
            } else {
                String[] tokens = query.split("\\s+");
                for (TimeZoneCatalog.Option option : allOptions) {
                    String name = activity.getString(option.nameRes);
                    String offset = TimeZoneCatalog.utcOffset(option.zoneId);
                    String haystack = (name + " " + option.zoneId + " " + offset)
                            .toLowerCase(locale);
                    boolean matches = true;
                    for (String token : tokens) {
                        if (!token.isEmpty() && !haystack.contains(token)) {
                            matches = false;
                            break;
                        }
                    }
                    if (matches) {
                        visibleOptions.add(option);
                    }
                }
            }
            notifyDataSetChanged();
        }

        @Override
        public int getItemCount() {
            return visibleOptions.size();
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ItemTimeZoneBinding binding = ItemTimeZoneBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false);
            return new Holder(binding);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            holder.bind(visibleOptions.get(position));
        }

        final class Holder extends RecyclerView.ViewHolder {
            private final ItemTimeZoneBinding binding;

            Holder(ItemTimeZoneBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }

            void bind(TimeZoneCatalog.Option option) {
                boolean selected = option.zoneId.equals(selectedZoneId);
                String name = activity.getString(option.nameRes);
                String offset = TimeZoneCatalog.utcOffset(option.zoneId);

                binding.cityName.setText(name);
                binding.cityName.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
                binding.cityName.setSelected(selected);
                binding.utcBadge.setText(offset);
                binding.utcBadge.setSelected(selected);
                binding.radio.setChecked(selected);
                binding.row.setSelected(selected);
                binding.row.setContentDescription(
                        activity.getString(R.string.time_zone_row_desc, name, offset));
                ViewCompat.setAccessibilityDelegate(binding.row,
                        new AccessibilityDelegateCompat() {
                            @Override
                            public void onInitializeAccessibilityNodeInfo(
                                    @NonNull View host,
                                    @NonNull AccessibilityNodeInfoCompat info) {
                                super.onInitializeAccessibilityNodeInfo(host, info);
                                info.setClassName(RadioButton.class.getName());
                                info.setCheckable(true);
                                info.setChecked(selected);
                            }
                        });
                binding.row.setOnClickListener(v -> listener.onSelected(option.zoneId));
            }
        }
    }
}
