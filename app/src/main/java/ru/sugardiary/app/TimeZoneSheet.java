package ru.sugardiary.app;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Build;
import android.os.LocaleList;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.RadioButton;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.core.widget.NestedScrollView;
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
        BottomSheetTimeZoneBinding binding =
                BottomSheetTimeZoneBinding.inflate(activity.getLayoutInflater());
        // XML nestedScrollingEnabled crashes in NestedScrollView's constructor (helper is null);
        // disable it here so BottomSheetBehavior tracks the RecyclerView instead of the wrapper.
        ViewCompat.setNestedScrollingEnabled(binding.getRoot(), false);
        binding.searchInput.setImeHintLocales(
                new LocaleList(FormatUtils.appLocale(activity)));
        ViewCompat.setAccessibilityPaneTitle(binding.getRoot(),
                activity.getString(R.string.time_zone_dialog_title));
        dialog.setContentView(binding.getRoot());

        final int minList = activity.getResources().getDimensionPixelSize(R.dimen.time_zone_list_min);
        final int maxList = activity.getResources().getDimensionPixelSize(R.dimen.time_zone_list_max);
        final int fallbackRowHeight =
                activity.getResources().getDimensionPixelSize(R.dimen.time_zone_row_estimate);
        final int listPaddingBottom = binding.timeZoneList.getPaddingBottom();
        final int[] baseListHeight = {0};
        final int[] rowHeight = {fallbackRowHeight};
        final String[] currentQuery = {""};
        final int[] topInset = {0};

        List<TimeZoneCatalog.Option> options = TimeZoneCatalog.sortedOptions(activity);
        final String sampleCity = longestCityName(activity, options);
        final String sampleOffset = longestOffset(options);
        final int[] cachedRowWidth = {-1};
        final int[] cachedRowHeight = {0};
        final boolean[] selectionHandled = {false};
        TimeZoneAdapter adapter = new TimeZoneAdapter(activity, options, currentZoneId, zoneId -> {
            if (selectionHandled[0] || activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            selectionHandled[0] = true;
            dialog.dismiss();
            listener.onSelected(zoneId);
        });
        binding.timeZoneList.setLayoutManager(new LinearLayoutManager(activity));
        binding.timeZoneList.setAdapter(adapter);

        final View root = binding.getRoot();
        final NestedScrollView sheetScroll = (NestedScrollView) root;
        final Runnable[] recompute = new Runnable[1];
        recompute[0] = () -> {
            int width = root.getWidth();
            if (width <= 0) {
                width = activity.getResources().getDisplayMetrics().widthPixels;
            }
            int chrome = measureChromeHeight(root, binding.timeZoneList, width);
            int rowWidth = Math.max(0, width - root.getPaddingLeft() - root.getPaddingRight()
                    - binding.timeZoneList.getPaddingLeft()
                    - binding.timeZoneList.getPaddingRight());
            if (rowWidth > 0 && (cachedRowWidth[0] != rowWidth || cachedRowHeight[0] <= 0)) {
                cachedRowHeight[0] = measureRowHeight(
                        activity, sampleCity, sampleOffset, rowWidth);
                cachedRowWidth[0] = rowWidth;
            }
            rowHeight[0] = cachedRowHeight[0] > 0 ? cachedRowHeight[0] : fallbackRowHeight;
            int available = SheetInsets.contentHeight(root, topInset[0]) - chrome;
            // Cap to exactly 8 measured rows (without the bottom padding) so
            // RecyclerView does not lay out a partially visible 9th row.
            int eightRowsHeight = 8 * rowHeight[0];
            int cappedMaxList = Math.min(maxList, Math.max(0, eightRowsHeight));
            baseListHeight[0] = available >= minList
                    ? Math.min(cappedMaxList, available)
                    : Math.max(0, available);
            updateListHeight(binding.timeZoneList, binding.emptyText, adapter.getItemCount(),
                    baseListHeight[0], rowHeight[0], listPaddingBottom,
                    !currentQuery[0].trim().isEmpty());
            SheetInsets.fitHeight(root, binding.sheetContent, topInset[0]);
        };
        recompute[0].run();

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
                        baseListHeight[0], rowHeight[0], listPaddingBottom,
                        !query.trim().isEmpty());
                SheetInsets.fitHeight(root, binding.sheetContent, topInset[0]);
                if (empty && !wasEmpty) {
                    binding.emptyText.announceForAccessibility(
                            activity.getString(R.string.time_zone_no_results));
                }
                binding.timeZoneList.scrollToPosition(0);
            }
        });

        final int initialLeft = root.getPaddingLeft();
        final int initialTop = root.getPaddingTop();
        final int initialRight = root.getPaddingRight();
        final int initialBottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets safe = SheetInsets.safeInsets(insets);
            Insets extra = SheetInsets.extraSheetInsets(v, insets);
            topInset[0] = safe.top;
            v.setPadding(
                    initialLeft + extra.left,
                    initialTop + extra.top,
                    initialRight + extra.right,
                    initialBottom + extra.bottom);
            recompute[0].run();
            root.post(() -> SheetInsets.scrollFocusedIntoView(sheetScroll));
            return insets;
        });
        ViewCompat.requestApplyInsets(root);

        binding.searchInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                sheetScroll.post(() -> SheetInsets.scrollFocusedIntoView(sheetScroll));
            }
        });
        sheetScroll.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    if ((right - left) != (oldRight - oldLeft)
                            || (bottom - top) != (oldBottom - oldTop)) {
                        sheetScroll.post(() -> SheetInsets.scrollFocusedIntoView(sheetScroll));
                    }
                });

        final ViewTreeObserver.OnGlobalLayoutListener layoutListener = () -> {
            recompute[0].run();
            root.post(() -> SheetInsets.scrollFocusedIntoView(sheetScroll));
        };
        final ViewTreeObserver.OnGlobalFocusChangeListener focusChangeListener =
                (oldFocus, newFocus) -> {
                    if (newFocus != null) {
                        root.post(() -> SheetInsets.scrollFocusedIntoView(sheetScroll));
                    }
                };
        root.getViewTreeObserver().addOnGlobalLayoutListener(layoutListener);
        root.getViewTreeObserver().addOnGlobalFocusChangeListener(focusChangeListener);
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                ViewTreeObserver observer = root.getViewTreeObserver();
                if (observer.isAlive()) {
                    observer.removeOnGlobalLayoutListener(layoutListener);
                    observer.removeOnGlobalFocusChangeListener(focusChangeListener);
                }
                root.removeOnAttachStateChangeListener(this);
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
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(sheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
            root.post(() -> {
                recompute[0].run();
                SheetInsets.scrollFocusedIntoView(sheetScroll);
            });
        });
        dialog.show();
        return dialog;
    }

    private static void updateListHeight(RecyclerView list, View emptyText, int count,
                                         int baseHeight, int rowHeight, int paddingBottom,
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
            long desired = (long) count * rowHeight + paddingBottom;
            int wanted = (int) Math.min(Integer.MAX_VALUE, Math.max(rowHeight, desired));
            height = Math.min(baseHeight, wanted);
        }
        ViewGroup.LayoutParams params = list.getLayoutParams();
        if (params.height != height) {
            params.height = height;
            list.setLayoutParams(params);
        }
    }

    private static String longestCityName(Activity activity,
                                          List<TimeZoneCatalog.Option> options) {
        String longest = "";
        for (TimeZoneCatalog.Option option : options) {
            String name = activity.getString(option.nameRes);
            if (name.length() > longest.length()) {
                longest = name;
            }
        }
        return longest;
    }

    private static String longestOffset(List<TimeZoneCatalog.Option> options) {
        String longest = "";
        for (TimeZoneCatalog.Option option : options) {
            String offset = TimeZoneCatalog.utcOffset(option.zoneId);
            if (offset.length() > longest.length()) {
                longest = offset;
            }
        }
        return longest;
    }

    private static int measureRowHeight(Activity activity, String city, String offset, int width) {
        ItemTimeZoneBinding item = ItemTimeZoneBinding.inflate(activity.getLayoutInflater());
        item.cityName.setText(city);
        item.cityName.setTypeface(null, Typeface.BOLD);
        item.utcBadge.setText(offset);
        View row = item.getRoot();
        row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return row.getMeasuredHeight();
    }

    private static int measureChromeHeight(View root, View list, int width) {
        if (!(root instanceof ViewGroup)) {
            return 0;
        }
        ViewGroup group = (ViewGroup) root;
        int contentWidth = Math.max(0,
                width - group.getPaddingLeft() - group.getPaddingRight());
        return measureChromeChildren(group, list, contentWidth, false);
    }

    private static int measureChromeChildren(ViewGroup group, View list, int availableWidth,
                                             boolean includeGroupPadding) {
        int height = includeGroupPadding
                ? group.getPaddingTop() + group.getPaddingBottom()
                : 0;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            int leftMargin = 0;
            int rightMargin = 0;
            int topMargin = 0;
            int bottomMargin = 0;
            if (lp instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) lp;
                leftMargin = margins.leftMargin;
                rightMargin = margins.rightMargin;
                topMargin = margins.topMargin;
                bottomMargin = margins.bottomMargin;
            }
            if (child == list) {
                height += topMargin + bottomMargin;
                continue;
            }
            if (child.getVisibility() == View.GONE || child.getId() == R.id.emptyText) {
                continue;
            }
            int childAvailableWidth = Math.max(0, availableWidth - leftMargin - rightMargin);
            if (child instanceof ViewGroup && containsDescendant((ViewGroup) child, list)) {
                int childWidth = lp.width > 0 ? lp.width : childAvailableWidth;
                height += topMargin + bottomMargin
                        + measureChromeChildren((ViewGroup) child, list, childWidth, true);
                continue;
            }
            int childWidthSpec;
            if (lp.width == ViewGroup.LayoutParams.MATCH_PARENT) {
                childWidthSpec = View.MeasureSpec.makeMeasureSpec(
                        childAvailableWidth, View.MeasureSpec.EXACTLY);
            } else if (lp.width > 0) {
                childWidthSpec = View.MeasureSpec.makeMeasureSpec(
                        lp.width, View.MeasureSpec.EXACTLY);
            } else {
                childWidthSpec = View.MeasureSpec.makeMeasureSpec(
                        childAvailableWidth, View.MeasureSpec.AT_MOST);
            }
            int childHeightSpec = lp.height > 0
                    ? View.MeasureSpec.makeMeasureSpec(lp.height, View.MeasureSpec.EXACTLY)
                    : View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
            child.measure(childWidthSpec, childHeightSpec);
            height += child.getMeasuredHeight() + topMargin + bottomMargin;
        }
        return height;
    }

    private static boolean containsDescendant(ViewGroup group, View target) {
        android.view.ViewParent parent = target.getParent();
        while (parent instanceof View) {
            if (parent == group) {
                return true;
            }
            parent = parent.getParent();
        }
        return false;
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
            this.locale = FormatUtils.appLocale(activity);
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
                binding.cityName.setTypeface(null, Typeface.BOLD);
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
                                info.setSelected(selected);
                            }
                        });
                binding.row.setOnClickListener(v -> listener.onSelected(option.zoneId));
            }
        }
    }
}
