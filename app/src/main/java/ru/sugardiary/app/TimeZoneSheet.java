package ru.sugardiary.app;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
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

    public static void show(Activity activity, String currentZoneId, Listener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        BottomSheetTimeZoneBinding binding =
                BottomSheetTimeZoneBinding.inflate(activity.getLayoutInflater());
        dialog.setContentView(binding.getRoot());

        int screenHeight = activity.getResources().getDisplayMetrics().heightPixels;
        float density = activity.getResources().getDisplayMetrics().density;
        int maxSheet = (int) (screenHeight * 0.86f);
        int chrome = (int) (230 * density);
        int desired = (int) (440 * density);
        int minList = (int) (240 * density);
        int listHeight = Math.max(minList, Math.min(desired, maxSheet - chrome));
        ViewGroup.LayoutParams listParams = binding.timeZoneList.getLayoutParams();
        listParams.height = listHeight;
        binding.timeZoneList.setLayoutParams(listParams);

        List<TimeZoneCatalog.Option> options = TimeZoneCatalog.sortedOptions(activity);
        TimeZoneAdapter adapter = new TimeZoneAdapter(activity, options, currentZoneId, zoneId -> {
            dialog.dismiss();
            listener.onSelected(zoneId);
        });
        binding.timeZoneList.setLayoutManager(new LinearLayoutManager(activity));
        binding.timeZoneList.setAdapter(adapter);
        binding.emptyText.setVisibility(View.GONE);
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
                adapter.filter(s == null ? "" : s.toString());
                boolean empty = adapter.getItemCount() == 0;
                binding.timeZoneList.setVisibility(empty ? View.GONE : View.VISIBLE);
                binding.emptyText.setVisibility(empty ? View.VISIBLE : View.GONE);
            }
        });

        binding.cancelButton.setOnClickListener(v -> dialog.dismiss());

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
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(sheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
            if (dialog.getWindow() != null) {
                dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
        });
        dialog.show();
    }

    private static final class TimeZoneAdapter
            extends RecyclerView.Adapter<TimeZoneAdapter.Holder> {

        private final Activity activity;
        private final List<TimeZoneCatalog.Option> allOptions;
        private final List<TimeZoneCatalog.Option> visibleOptions = new ArrayList<>();
        private final String selectedZoneId;
        private final Listener listener;

        TimeZoneAdapter(Activity activity, List<TimeZoneCatalog.Option> options,
                        String selectedZoneId, Listener listener) {
            this.activity = activity;
            this.allOptions = options;
            this.selectedZoneId = selectedZoneId;
            this.listener = listener;
            visibleOptions.addAll(options);
        }

        void filter(String rawQuery) {
            String query = rawQuery.trim().toLowerCase(Locale.getDefault());
            visibleOptions.clear();
            if (query.isEmpty()) {
                visibleOptions.addAll(allOptions);
            } else {
                String[] tokens = query.split("\\s+");
                for (TimeZoneCatalog.Option option : allOptions) {
                    String name = activity.getString(option.nameRes);
                    String offset = TimeZoneCatalog.utcOffset(option.zoneId);
                    String haystack = (name + " " + option.zoneId + " " + offset)
                            .toLowerCase(Locale.getDefault());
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
                binding.row.setContentDescription(name + ", " + offset);
                binding.row.setOnClickListener(v -> listener.onSelected(option.zoneId));
            }
        }
    }
}
