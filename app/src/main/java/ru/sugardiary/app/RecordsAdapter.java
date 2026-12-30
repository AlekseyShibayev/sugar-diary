package ru.sugardiary.app;

import android.content.Context;
import android.os.Build;
import android.text.Layout;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Calendar;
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

    public void setRecords(List<EntryRecord> newRecords) {
        records.clear();
        if (newRecords != null) {
            records.addAll(newRecords);
        }
        Set<Long> currentIds = new HashSet<>();
        for (EntryRecord record : records) {
            currentIds.add(record.id);
        }
        expandedCommentIds.retainAll(currentIds);
        notifyDataSetChanged();
    }

    public void appendRecords(List<EntryRecord> newRecords) {
        if (newRecords == null || newRecords.isEmpty()) {
            return;
        }
        Set<Long> existingIds = new HashSet<>();
        for (EntryRecord record : records) {
            existingIds.add(record.id);
        }
        List<EntryRecord> added = new ArrayList<>();
        for (EntryRecord record : newRecords) {
            if (record != null && existingIds.add(record.id)) {
                added.add(record);
            }
        }
        if (added.isEmpty()) {
            return;
        }
        int start = records.size();
        records.addAll(added);
        notifyItemRangeInserted(start, added.size());
    }

    public EntryRecord getLastRecord() {
        return records.isEmpty() ? null : records.get(records.size() - 1);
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
        private String baseCardDescription;
        private ViewTreeObserver commentObserver;
        private ViewTreeObserver.OnPreDrawListener commentPreDrawListener;
        private View.OnAttachStateChangeListener commentAttachListener;

        RecordHolder(ItemRecordBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            ViewCompat.setAccessibilityDelegate(binding.recordCard, buttonDelegate());
        }

        void clearPendingCommentCheck() {
            View commentView = binding.recordComment;
            if (commentAttachListener != null) {
                commentView.removeOnAttachStateChangeListener(commentAttachListener);
                commentAttachListener = null;
            }
            if (commentPreDrawListener != null) {
                removeCommentPreDrawListener(commentView);
                commentPreDrawListener = null;
            } else {
                commentObserver = null;
            }
        }

        private void removeCommentPreDrawListener(View commentView) {
            ViewTreeObserver.OnPreDrawListener listener = commentPreDrawListener;
            if (listener == null) {
                return;
            }
            ViewTreeObserver registeredObserver = commentObserver;
            commentObserver = null;
            if (registeredObserver != null && registeredObserver.isAlive()) {
                registeredObserver.removeOnPreDrawListener(listener);
            }
            if (commentView.isAttachedToWindow()) {
                ViewTreeObserver currentObserver = commentView.getViewTreeObserver();
                if (currentObserver != registeredObserver && currentObserver.isAlive()) {
                    currentObserver.removeOnPreDrawListener(listener);
                }
            }
        }

        private void registerCommentPreDraw(View commentView,
                                            ViewTreeObserver.OnPreDrawListener listener) {
            if (commentPreDrawListener != listener) {
                return;
            }
            if (commentObserver != null) {
                removeCommentPreDrawListener(commentView);
            }
            ViewTreeObserver observer = commentView.getViewTreeObserver();
            if (observer.isAlive()) {
                commentObserver = observer;
                observer.addOnPreDrawListener(listener);
            }
        }

        private void scheduleCommentCheck(final long recordId, final String comment) {
            clearPendingCommentCheck();
            final TextView commentView = binding.recordComment;
            final ViewTreeObserver.OnPreDrawListener listener =
                    new ViewTreeObserver.OnPreDrawListener() {
                        @Override
                        public boolean onPreDraw() {
                            if (commentPreDrawListener != this) {
                                return true;
                            }
                            Layout layout = commentView.getLayout();
                            if (layout == null) {
                                return true;
                            }
                            clearPendingCommentCheck();
                            if (boundRecordId != recordId
                                    || !comment.equals(boundComment)) {
                                return true;
                            }
                            int lineCount = layout.getLineCount();
                            boolean longComment = isLongComment(lineCount,
                                    lineCount > 0
                                            ? layout.getEllipsisCount(lineCount - 1)
                                            : 0);
                            applyCommentState(recordId, comment, longComment);
                            return true;
                        }
                    };
            commentPreDrawListener = listener;
            commentAttachListener = new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View v) {
                    if (commentPreDrawListener == listener) {
                        registerCommentPreDraw(commentView, listener);
                    }
                }

                @Override
                public void onViewDetachedFromWindow(View v) {
                    if (commentAttachListener == this) {
                        removeCommentPreDrawListener(commentView);
                    }
                }
            };
            commentView.addOnAttachStateChangeListener(commentAttachListener);
            if (commentView.isAttachedToWindow()) {
                registerCommentPreDraw(commentView, listener);
            }
        }

        void bind(EntryRecord record) {
            Context context = binding.getRoot().getContext();
            Locale locale = FormatUtils.appLocale(context);
            binding.recordTime.setText(formatDateTime(context, record.timestamp));

            boolean hasSugar = isFieldVisible(
                    listFields, DiaryRepository.LIST_FIELD_SUGAR, record.hasSugar());
            boolean hasFood = isFieldVisible(
                    listFields, DiaryRepository.LIST_FIELD_FOOD, record.hasFood());
            boolean hasShortInsulin = isFieldVisible(
                    listFields, DiaryRepository.LIST_FIELD_INSULIN_SHORT,
                    record.insulinShort != null);
            boolean hasLongInsulin = isFieldVisible(
                    listFields, DiaryRepository.LIST_FIELD_INSULIN_LONG,
                    record.insulinLong != null);
            String comment = DiaryRepository.normalizeComment(record.comment);
            boolean hasComment = isFieldVisible(
                    listFields, DiaryRepository.LIST_FIELD_COMMENT, comment != null);

            boolean hasChips = hasSugar || hasFood || hasShortInsulin || hasLongInsulin;
            binding.chipsRow.setVisibility(hasChips ? View.VISIBLE : View.GONE);

            binding.sugarChip.setVisibility(hasSugar ? View.VISIBLE : View.GONE);
            binding.foodChip.setVisibility(hasFood ? View.VISIBLE : View.GONE);
            binding.insulinShortChip.setVisibility(hasShortInsulin ? View.VISIBLE : View.GONE);
            binding.insulinLongChip.setVisibility(hasLongInsulin ? View.VISIBLE : View.GONE);

            List<String> cardParts = new ArrayList<>();
            cardParts.add(binding.recordTime.getText().toString());

            if (hasSugar) {
                String value = FormatUtils.formatNumber(record.sugar, locale);
                String description = context.getString(R.string.record_sugar_desc, value);
                binding.recordSugar.setText(value);
                binding.recordSugar.setContentDescription(description);
                cardParts.add(description);
            }

            if (hasFood) {
                String value = FormatUtils.formatNumber(record.foodCarbs, locale);
                String description = context.getString(R.string.record_food_desc, value);
                binding.recordFood.setText(value);
                binding.recordFood.setContentDescription(description);
                cardParts.add(description);
            }

            if (hasShortInsulin) {
                String value = FormatUtils.formatNumber(record.insulinShort, locale);
                String description = quantityDescription(context,
                        R.plurals.record_insulin_short_desc, record.insulinShort, value);
                binding.recordInsulinShort.setText(value);
                binding.recordInsulinShort.setContentDescription(description);
                cardParts.add(description);
            }

            if (hasLongInsulin) {
                String value = FormatUtils.formatNumber(record.insulinLong, locale);
                String description = quantityDescription(context,
                        R.plurals.record_insulin_long_desc, record.insulinLong, value);
                binding.recordInsulinLong.setText(value);
                binding.recordInsulinLong.setContentDescription(description);
                cardParts.add(description);
            }
            baseCardDescription = TextUtils.join(", ", cardParts);
            binding.recordCard.setContentDescription(baseCardDescription);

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
                scheduleCommentCheck(record.id, comment);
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
            ViewCompat.setAccessibilityDelegate(binding.commentCollapse, null);
            binding.recordComment.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            binding.commentCollapseText.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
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
                binding.recordComment.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                binding.commentCollapseText.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                binding.recordCard.setContentDescription(
                        baseCardDescription + ", " + context.getString(
                                R.string.record_comment_desc, comment));
            } else {
                binding.recordCard.setContentDescription(baseCardDescription);
                binding.recordComment.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                binding.commentCollapseText.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            }
            boolean expanded = longComment && expandedCommentIds.contains(recordId);
            binding.recordComment.setMaxLines(expanded ? Integer.MAX_VALUE : 2);
            binding.recordComment.setEllipsize(
                    expanded ? null : TextUtils.TruncateAt.END);
            binding.commentCollapse.setVisibility(
                    shouldShowCollapse(longComment, expanded) ? View.VISIBLE : View.GONE);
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
            ViewCompat.setAccessibilityDelegate(binding.commentCollapse, null);
            if (longComment && !expanded) {
                binding.recordComment.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                binding.commentRow.setMinimumHeight(
                        context.getResources().getDimensionPixelSize(R.dimen.touch_target));
                binding.commentRow.setClickable(true);
                binding.commentRow.setFocusable(true);
                setCommentState(
                        context,
                        context.getString(R.string.comment_expand, comment),
                        context.getString(R.string.comment_state_collapsed));
                ViewCompat.setAccessibilityDelegate(binding.commentRow, buttonDelegate());
                binding.commentRow.setOnClickListener(v -> {
                    expandedCommentIds.add(recordId);
                    applyCommentState(recordId, comment, true);
                });
            } else if (expanded) {
                binding.recordComment.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                binding.commentCollapseText.setImportantForAccessibility(
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                binding.commentRow.setMinimumHeight(
                        context.getResources().getDimensionPixelSize(R.dimen.touch_target));
                binding.commentRow.setClickable(true);
                binding.commentRow.setFocusable(false);
                String expandedState = context.getString(R.string.comment_state_expanded);
                setCommentState(context, comment, expandedState);
                ViewCompat.setAccessibilityDelegate(binding.commentRow,
                        commentStateDelegate(comment, expandedState));
                binding.commentRow.setOnClickListener(v -> {
                    // Expanded comment area consumes taps without changing state.
                });
                binding.commentCollapse.setContentDescription(
                        context.getString(R.string.comment_collapse));
                binding.commentCollapse.setClickable(true);
                binding.commentCollapse.setFocusable(true);
                ViewCompat.setAccessibilityDelegate(
                        binding.commentCollapse, buttonDelegate());
                binding.commentCollapse.setOnClickListener(v -> {
                    expandedCommentIds.remove(recordId);
                    applyCommentState(recordId, comment, true);
                    focusCommentRowAfterCollapse();
                });
            }
        }

        private void focusCommentRowAfterCollapse() {
            binding.commentRow.post(() -> {
                binding.commentRow.requestFocus();
                binding.commentRow.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
                ViewCompat.performAccessibilityAction(binding.commentRow,
                        AccessibilityNodeInfoCompat.ACTION_ACCESSIBILITY_FOCUS, null);
            });
        }

        private AccessibilityDelegateCompat commentStateDelegate(String description,
                                                                 String stateDescription) {
            return new AccessibilityDelegateCompat() {
                @Override
                public void onInitializeAccessibilityNodeInfo(
                        @NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        info.setContentDescription(description);
                        info.setStateDescription(stateDescription);
                    } else {
                        info.setContentDescription(host.getContext().getString(
                                R.string.comment_state_desc, description, stateDescription));
                    }
                    info.setClassName(TextView.class.getName());
                    info.setClickable(false);
                    info.setFocusable(false);
                    info.removeAction(AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK);
                }
            };
        }
    }

    private static AccessibilityDelegateCompat buttonDelegate() {
        return new AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(
                    @NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        };
    }

    static boolean isFieldVisible(boolean[] fields, int index, boolean present) {
        return fields != null && index >= 0 && index < fields.length
                && fields[index] && present;
    }

    static boolean isLongComment(int lineCount, int lastLineEllipsisCount) {
        return lineCount > 2 || (lineCount > 0 && lastLineEllipsisCount > 0);
    }

    static boolean shouldShowCollapse(boolean longComment, boolean expanded) {
        return longComment && expanded;
    }

    private static String quantityDescription(Context context, int pluralsRes,
                                               double value, String formattedValue) {
        int quantity = (int) Math.round(value);
        return context.getResources().getQuantityString(pluralsRes, quantity, formattedValue);
    }

    private String formatDateTime(Context context, long timestamp) {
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
                dayLabel = FormatUtils.formatDate(context, timestamp, timeZone);
            }
        }

        return FormatUtils.formatDateTime(context, dayLabel, timestamp, timeZone);
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }
}
