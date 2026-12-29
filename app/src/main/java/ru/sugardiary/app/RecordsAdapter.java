package ru.sugardiary.app;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import ru.sugardiary.app.databinding.ItemRecordBinding;

public class RecordsAdapter extends RecyclerView.Adapter<RecordsAdapter.RecordHolder> {

    public interface OnRecordClickListener {
        void onRecordClick(EntryRecord record);
    }

    private final List<EntryRecord> records = new ArrayList<>();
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
    public int getItemCount() {
        return records.size();
    }

    class RecordHolder extends RecyclerView.ViewHolder {
        final ItemRecordBinding binding;

        RecordHolder(ItemRecordBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(EntryRecord record) {
            Context context = binding.getRoot().getContext();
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
                String value = FormatUtils.formatNumber(record.sugar);
                binding.recordSugar.setText(value);
                binding.recordSugar.setContentDescription(
                        context.getString(R.string.record_sugar_desc, value));
            }

            if (hasFood) {
                String value = FormatUtils.formatNumber(record.foodCarbs);
                binding.recordFood.setText(value);
                binding.recordFood.setContentDescription(
                        context.getString(R.string.record_food_desc, value));
            }

            if (hasShortInsulin) {
                String value = FormatUtils.formatNumber(record.insulinShort);
                binding.recordInsulinShort.setText(value);
                binding.recordInsulinShort.setContentDescription(
                        context.getString(R.string.record_insulin_short_desc, value));
            }

            if (hasLongInsulin) {
                String value = FormatUtils.formatNumber(record.insulinLong);
                binding.recordInsulinLong.setText(value);
                binding.recordInsulinLong.setContentDescription(
                        context.getString(R.string.record_insulin_long_desc, value));
            }

            binding.commentRow.setVisibility(hasComment ? View.VISIBLE : View.GONE);
            if (hasComment) {
                binding.recordComment.setText(comment);
            }

            binding.recordCard.setOnClickListener(v -> listener.onRecordClick(record));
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
                SimpleDateFormat dateFormat = new SimpleDateFormat("d MMMM", locale);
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
