package ru.sugardiary.app;

import android.content.Context;
import android.os.Build;
import android.text.Layout;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import androidx.annotation.NonNull;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

import ru.sugardiary.app.databinding.ItemRecordBinding;

public class RecordsAdapter extends RecyclerView.Adapter<RecordsAdapter.RecordHolder> {

    public interface OnRecordClickListener {
        void onRecordClick(EntryRecord record);
    }

    private final List<EntryRecord> records = new ArrayList<>();
    private final Set<Long> expandedCommentIds = new HashSet<>();
    private final OnRecordClickListener listener;
    private TimeZone timeZone;
    private boolean[] listFields = {
            true, true, true, true, true
    };

    public RecordsAdapter(TimeZone timeZone, OnRecordClickListener listener) {
        this.timeZone = timeZone;
        this.listener = listener;
    }

    public void setTimeZone(TimeZone timeZone) {
        this.timeZone = timeZone;
        notifyDataSetChanged();
    }

    public void setListFields(boolean[] fields) {
        if (fields == null || fields.length != DiaryRepository.LIST_FIELD_COUNT) {
            return;
        }
        listFields = fields.clone();
        notifyDataSetChanged();
    }

    public void submit(List<EntryRecord> newRecords) {
        records.clear();
        records.addAll(newRecords);
        Set<Long> currentIds = new HashSet<>();
        for (EntryRecord record : newRecords) {
            currentIds.add(record.id);
        }
        expandedCommentIds.retainAll(currentIds);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RecordHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemRecordBinding binding = ItemRecordBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new RecordHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull RecordHolder holder, int position) {
        holder.bind(records.get(position));
    }

    @Override
    public void onViewRecycled(@NonNull RecordHolder holder) {
        holder.clearPendingCommentCheck();
        super.onViewRecycled(holder);
    }

    @Override
    public int getItemCount() {
        return records.size();
    }

    class RecordHolder extends RecyclerView.ViewHolder {
        final ItemRecordBinding binding;
        private long boundRecordId;
        private String boundComment;
        private ViewTreeObserver commentObserver;
        private ViewTreeObserver.OnPreDrawListener commentPreDrawListener;

        RecordHolder(ItemRecordBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void clearPendingCommentCheck() {
            if (commentPreDrawListener != null) {
                ViewTreeObserver observer = commentObserver != null
                        ? commentObserver
                        : binding.recordComment.getViewTreeObserver();
                if (observer.isAlive()) {
                    observer.removeOnPreDrawListener(commentPreDrawListener);
                }
                commentPreDrawListener = null;
                commentObserver = null;
            }
        }

        void bind(EntryRecord record) {
            Context context = binding.getRoot().getContext();
            Locale locale = appLocale(context);
            binding.recordTime.setText(formatDateTime(context, record.timestamp));

            boolean hasSugar = listFields[DiaryRepository.LIST_FIELD_SUGAR]
                    && record.hasSugar();
            boolean hasFood = listFields[DiaryRepository.LIST_FIELD_FOOD]
                    && record.hasFood();
            boolean hasShortInsulin = listFields[DiaryRepository.LIST_FIELD_INSULIN_SHORT]
                    && record.insulinShort != null;
            boolean hasLongInsulin = listFields[DiaryRepository.LIST_FIELD_INSULIN_LONG]
                    && record.insulinLong != null;
            String comment = DiaryRepository.normalizeComment(record.comment);
            boolean hasComment = listFields[DiaryRepository.LIST_FIELD_COMMENT] && comment != null;

            boolean hasChips = hasSugar || hasFood || hasShortInsulin || hasLongInsulin;
            binding.chipsRow.setVisibility(hasChips ? View.VISIBLE : View.GONE);

            binding.sugarChip.setVisibility(hasSugar ? View.VISIBLE : View.GONE);
            binding.foodChip.setVisibility(hasFood ? View.VISIBLE : View.GONE);
            binding.insulinShortChip.setVisibility(hasShortInsulin ? View.VISIBLE : View.GONE);
            binding.insulinLongChip.setVisibility(hasLongInsulin ? View.VISIBLE : View.GONE);

            if (hasSugar) {
                String value = FormatUtils.formatNumber(record.sugar, locale);
                binding.recordSugar.setText(value);
                binding.recordSugar.setContentDescription(
                        context.getString(R.string.record_sugar_desc, value));
            }

            if (hasFood) {
                String value = FormatUtils.formatNumber(record.foodCarbs, locale);
                binding.recordFood.setText(value);
                binding.recordFood.setContentDescription(
                        context.getString(R.string.record_food_desc, value));
            }

            if (hasShortInsulin) {
                String value = FormatUtils.formatNumber(record.insulinShort, locale);
                binding.recordInsulinShort.setText(value);
                binding.recordInsulinShort.setContentDescription(
                        context.getString(R.string.record_insulin_short_desc, value));
            }

            if (hasLongInsulin) {
                String value = FormatUtils.formatNumber(record.insulinLong, locale);
                binding.recordInsulinLong.setText(value);
                binding.recordInsulinLong.setContentDescription(
                        context.getString(R.string.record_insulin_long_desc, value));
            }

            binding.commentRow.setVisibility(hasComment ? View.VISIBLE : View.GONE);
            binding.commentDivider.setVisibility(
                    hasComment && hasChips ? View.VISIBLE : View.GONE);
            binding.commentCollapse.setVisibility(View.GONE);
            clearPendingCommentCheck();
            clearCommentListeners();
            boundRecordId = record.id;
            boundComment = comment;
            if (hasComment) {
                binding.recordComment.setText(comment);
                binding.recordComment.setMaxLines(2);
                binding.recordComment.setEllipsize(TextUtils.TruncateAt.END);
                commentPreDrawListener = new ViewTreeObserver.OnPreDrawListener() {
                    @Override
                    public boolean onPreDraw() {
                        Layout layout = binding.recordComment.getLayout();
                        if (layout == null) {
                            return true;
                        }
                        clearPendingCommentCheck();
                        if (boundRecordId != record.id
                                || !comment.equals(boundComment)) {
                            return true;
                        }
                        int lineCount = layout.getLineCount();
                        boolean longComment = lineCount > 2
                                || (lineCount > 0
                                && layout.getEllipsisCount(lineCount - 1) > 0);
                        applyCommentState(record.id, comment, longComment);
                        return true;
                    }
                };
                commentObserver = binding.recordComment.getViewTreeObserver();
                commentObserver.addOnPreDrawListener(commentPreDrawListener);
            } else {
                binding.recordComment.setText(null);
            }

            binding.recordCard.setOnClickListener(v -> listener.onRecordClick(record));
        }

        private void clearCommentListeners() {
            binding.commentRow.setOnClickListener(null);
            binding.commentRow.setClickable(false);
            binding.commentRow.setFocusable(false);
            clearCommentState();
            binding.commentRow.setMinimumHeight(0);
            ViewCompat.setAccessibilityDelegate(binding.commentRow, null);
            binding.commentCollapse.setOnClickListener(null);
            binding.commentCollapse.setClickable(false);
            binding.commentCollapse.setFocusable(false);
            binding.commentCollapse.setContentDescription(null);
        }

        private void clearCommentState() {
            binding.commentRow.setContentDescription(null);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                binding.commentRow.setStateDescription(null);
            }
        }

        private void setCommentState(Context context, CharSequence description, String state) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                binding.commentRow.setContentDescription(description);
                binding.commentRow.setStateDescription(state);
            } else {
                binding.commentRow.setContentDescription(
                        context.getString(R.string.comment_state_desc, description, state));
            }
        }

        private void applyCommentState(long recordId, String comment, boolean longComment) {
            Context context = binding.getRoot().getContext();
            if (!longComment) {
                expandedCommentIds.remove(recordId);
            }
            boolean expanded = longComment && expandedCommentIds.contains(recordId);
            binding.recordComment.setMaxLines(expanded ? Integer.MAX_VALUE : 2);
            binding.recordComment.setEllipsize(
                    expanded ? null : TextUtils.TruncateAt.END);
            binding.commentCollapse.setVisibility(expanded ? View.VISIBLE : View.GONE);
            binding.commentRow.setOnClickListener(null);
            binding.commentRow.setClickable(false);
            binding.commentRow.setFocusable(false);
            clearCommentState();
            binding.commentRow.setMinimumHeight(0);
            ViewCompat.setAccessibilityDelegate(binding.commentRow, null);
            binding.commentCollapse.setOnClickListener(null);
            binding.commentCollapse.setClickable(false);
            binding.commentCollapse.setFocusable(false);
            binding.commentCollapse.setContentDescription(null);
            if (longComment && !expanded) {
                binding.commentRow.setMinimumHeight(
                        context.getResources().getDimensionPixelSize(R.dimen.touch_target));
                binding.commentRow.setClickable(true);
                binding.commentRow.setFocusable(true);
                setCommentState(
                        context,
                        context.getString(R.string.comment_expand, comment),
                        context.getString(R.string.comment_state_collapsed));
                binding.commentRow.setOnClickListener(v -> {
                    expandedCommentIds.add(recordId);
                    applyCommentState(recordId, comment, true);
                });
            } else if (expanded) {
                binding.commentRow.setMinimumHeight(
                        context.getResources().getDimensionPixelSize(R.dimen.touch_target));
                binding.commentRow.setClickable(true);
                binding.commentRow.setFocusable(true);
                setCommentState(
                        context,
                        comment,
                        context.getString(R.string.comment_state_expanded));
                binding.commentRow.setOnClickListener(v -> {
                    // Expanded comment area consumes taps without changing state.
                });
                binding.commentCollapse.setContentDescription(
                        context.getString(R.string.comment_collapse));
                binding.commentCollapse.setClickable(true);
                binding.commentCollapse.setFocusable(true);
                binding.commentCollapse.setOnClickListener(v -> {
                    expandedCommentIds.remove(recordId);
                    applyCommentState(recordId, comment, true);
                });
            }
        }

        private AccessibilityDelegateCompat commentStateDelegate(String description,
                                                                 String stateDescription) {
            return new AccessibilityDelegateCompat() {
                @Override
                public void onInitializeAccessibilityNodeInfo(
                        @NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setContentDescription(description);
                    info.setStateDescription(stateDescription);
                }
            };
        }
    }

    private String formatDateTime(Context context, long timestamp) {
        Locale locale = appLocale(context);
        Calendar now = Calendar.getInstance(timeZone);
        Calendar target = Calendar.getInstance(timeZone);
        target.setTimeInMillis(timestamp);

        String dayLabel;
        if (sameDay(now, target)) {
            dayLabel = context.getString(R.string.today);
        } else {
            Calendar yesterday = Calendar.getInstance(timeZone);
            yesterday.add(Calendar.DAY_OF_YEAR, -1);
            if (sameDay(yesterday, target)) {
                dayLabel = context.getString(R.string.yesterday);
            } else {
                SimpleDateFormat dateFormat = new SimpleDateFormat("dd.MM", locale);
                dateFormat.setTimeZone(timeZone);
                dayLabel = dateFormat.format(new Date(timestamp));
            }
        }

        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", locale);
        timeFormat.setTimeZone(timeZone);
        return dayLabel + " · " + timeFormat.format(new Date(timestamp));
    }

    private static Locale appLocale(Context context) {
        android.os.LocaleList locales =
                context.getResources().getConfiguration().getLocales();
        if (!locales.isEmpty()) {
            Locale locale = locales.get(0);
            if (locale != null) {
                return locale;
            }
        }
        return Locale.getDefault();
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }
}
