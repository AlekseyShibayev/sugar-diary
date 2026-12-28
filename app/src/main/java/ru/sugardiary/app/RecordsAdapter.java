package ru.sugardiary.app;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import ru.sugardiary.app.databinding.ItemDayHeaderBinding;
import ru.sugardiary.app.databinding.ItemRecordBinding;

public class RecordsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_DAY = 0;
    private static final int TYPE_RECORD = 1;

    public interface OnRecordClickListener {
        void onRecordClick(EntryRecord record);
    }

    public static class Row {
        final int type;
        final String header;
        final EntryRecord record;

        private Row(int type, String header, EntryRecord record) {
            this.type = type;
            this.header = header;
            this.record = record;
        }

        static Row day(String header) {
            return new Row(TYPE_DAY, header, null);
        }

        static Row entry(EntryRecord record) {
            return new Row(TYPE_RECORD, null, record);
        }
    }

    private final List<Row> rows = new ArrayList<>();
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

    public void submit(List<Row> newRows) {
        rows.clear();
        rows.addAll(newRows);
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_DAY) {
            ItemDayHeaderBinding binding = ItemDayHeaderBinding.inflate(inflater, parent, false);
            return new DayHolder(binding);
        }
        ItemRecordBinding binding = ItemRecordBinding.inflate(inflater, parent, false);
        return new RecordHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = rows.get(position);
        if (holder instanceof DayHolder) {
            ((DayHolder) holder).binding.dayHeaderText.setText(row.header);
        } else if (holder instanceof RecordHolder) {
            ((RecordHolder) holder).bind(row.record);
        }
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class DayHolder extends RecyclerView.ViewHolder {
        final ItemDayHeaderBinding binding;

        DayHolder(ItemDayHeaderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    class RecordHolder extends RecyclerView.ViewHolder {
        final ItemRecordBinding binding;

        RecordHolder(ItemRecordBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(EntryRecord record) {
            android.content.Context context = binding.getRoot().getContext();
            SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
            timeFormat.setTimeZone(timeZone);
            binding.recordTime.setText(timeFormat.format(new Date(record.timestamp)));

            boolean showSugar = listFields[DiaryRepository.LIST_FIELD_SUGAR] && record.hasSugar();
            boolean showFood = listFields[DiaryRepository.LIST_FIELD_FOOD] && record.hasFood();
            boolean showInsulinShort = listFields[DiaryRepository.LIST_FIELD_INSULIN_SHORT]
                    && record.insulinShort != null;
            boolean showInsulinLong = listFields[DiaryRepository.LIST_FIELD_INSULIN_LONG]
                    && record.insulinLong != null;
            boolean showComment = listFields[DiaryRepository.LIST_FIELD_COMMENT] && record.hasComment();

            binding.sugarRow.setVisibility(showSugar ? View.VISIBLE : View.GONE);
            binding.foodRow.setVisibility(showFood ? View.VISIBLE : View.GONE);
            binding.insulinShortRow.setVisibility(showInsulinShort ? View.VISIBLE : View.GONE);
            binding.insulinLongRow.setVisibility(showInsulinLong ? View.VISIBLE : View.GONE);
            binding.commentRow.setVisibility(showComment ? View.VISIBLE : View.GONE);

            if (showSugar) {
                binding.recordSugar.setText(context.getString(R.string.record_sugar_value,
                        FormatUtils.formatNumber(record.sugar)));
            }

            if (showFood) {
                String grams = FormatUtils.formatNumber(record.foodCarbs);
                binding.recordFood.setText(context.getString(R.string.record_food_value, grams));
            }

            if (showInsulinShort) {
                binding.recordInsulinShort.setText(context.getString(R.string.record_insulin_value,
                        FormatUtils.formatNumber(record.insulinShort)));
            }

            if (showInsulinLong) {
                binding.recordInsulinLong.setText(context.getString(R.string.record_insulin_value,
                        FormatUtils.formatNumber(record.insulinLong)));
            }

            if (showComment) {
                binding.recordComment.setText(record.comment);
            }

            binding.recordCard.setOnClickListener(v -> listener.onRecordClick(record));
        }
    }
}
