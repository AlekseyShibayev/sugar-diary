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

    public RecordsAdapter(OnRecordClickListener listener) {
        this.listener = listener;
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
            binding.recordTime.setText(timeFormat.format(new Date(record.timestamp)));

            boolean hasSugar = record.hasSugar();
            boolean hasFood = record.hasFood();
            boolean hasInsulin = record.hasInsulin();

            binding.chipSugar.setVisibility(hasSugar ? View.VISIBLE : View.GONE);
            binding.chipFood.setVisibility(hasFood ? View.VISIBLE : View.GONE);
            binding.chipInsulin.setVisibility(hasInsulin ? View.VISIBLE : View.GONE);

            if (hasSugar) {
                binding.recordSugar.setVisibility(View.VISIBLE);
                binding.recordSugar.setText(context.getString(R.string.record_sugar_value,
                        FormatUtils.formatNumber(record.sugar)));
            } else {
                binding.recordSugar.setVisibility(View.GONE);
            }

            if (hasFood) {
                binding.recordFood.setVisibility(View.VISIBLE);
                float xeGrams = Prefs.getXeGrams(context);
                String grams = FormatUtils.formatNumber(record.foodCarbs);
                String xe = FormatUtils.formatNumber(record.foodCarbs / xeGrams);
                String text;
                if (record.foodDesc != null && !record.foodDesc.isEmpty()) {
                    text = record.foodDesc + " → "
                            + context.getString(R.string.record_food_carbs_xe, grams, xe);
                } else {
                    text = context.getString(R.string.record_food_carbs_only, grams, xe);
                }
                binding.recordFood.setText(text);
            } else {
                binding.recordFood.setVisibility(View.GONE);
            }

            if (hasInsulin) {
                binding.recordInsulinRow.setVisibility(View.VISIBLE);
                if (record.insulinShort != null) {
                    binding.recordInsulinShort.setVisibility(View.VISIBLE);
                    binding.recordInsulinShort.setText(context.getString(R.string.record_insulin_short,
                            FormatUtils.formatNumber(record.insulinShort)));
                } else {
                    binding.recordInsulinShort.setVisibility(View.GONE);
                }
                if (record.insulinLong != null) {
                    binding.recordInsulinLong.setVisibility(View.VISIBLE);
                    binding.recordInsulinLong.setText(context.getString(R.string.record_insulin_long,
                            FormatUtils.formatNumber(record.insulinLong)));
                } else {
                    binding.recordInsulinLong.setVisibility(View.GONE);
                }
            } else {
                binding.recordInsulinRow.setVisibility(View.GONE);
            }

            binding.recordCard.setOnClickListener(v -> listener.onRecordClick(record));
        }
    }
}
