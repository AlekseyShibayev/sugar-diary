package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import ru.sugardiary.app.databinding.ActivityRecordsBinding;

public class RecordsActivity extends BaseActivity {

    private ActivityRecordsBinding binding;
    private DiaryRepository repository;
    private RecordsAdapter adapter;
    private TimeZone timeZone;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        repository = new DiaryRepository(this);
        timeZone = TimeZone.getTimeZone(repository.getTimeZoneId());
        binding = ActivityRecordsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.getRoot());

        binding.backButton.setOnClickListener(v -> finish());
        binding.addButton.setOnClickListener(v -> showAddChooser());
        binding.emptyAddButton.setOnClickListener(v -> showAddChooser());

        adapter = new RecordsAdapter(timeZone, record -> {
            Intent intent = new Intent(this, EntryActivity.class);
            intent.putExtra(EntryActivity.EXTRA_ENTRY_ID, record.id);
            startActivity(intent);
        });
        binding.recordsList.setLayoutManager(new LinearLayoutManager(this));
        binding.recordsList.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadEntries();
    }

    private void loadEntries() {
        TimeZone currentZone = TimeZone.getTimeZone(repository.getTimeZoneId());
        if (!currentZone.getID().equals(timeZone.getID())) {
            timeZone = currentZone;
            adapter.setTimeZone(timeZone);
        }
        List<EntryRecord> entries = repository.getAllEntries();
        if (entries.isEmpty()) {
            binding.recordsList.setVisibility(View.GONE);
            binding.emptyState.setVisibility(View.VISIBLE);
            adapter.submit(new ArrayList<>());
            return;
        }
        binding.recordsList.setVisibility(View.VISIBLE);
        binding.emptyState.setVisibility(View.GONE);

        Map<String, Integer> dayCounts = new HashMap<>();
        for (EntryRecord entry : entries) {
            String key = dayKey(entry.timestamp);
            Integer count = dayCounts.get(key);
            dayCounts.put(key, count == null ? 1 : count + 1);
        }

        List<RecordsAdapter.Row> rows = new ArrayList<>();
        String lastKey = null;
        for (EntryRecord entry : entries) {
            String key = dayKey(entry.timestamp);
            if (!key.equals(lastKey)) {
                lastKey = key;
                int count = dayCounts.get(key);
                String countLabel = getResources().getQuantityString(
                        R.plurals.records_count, count, count);
                rows.add(RecordsAdapter.Row.day(dayLabel(entry.timestamp) + " · " + countLabel));
            }
            rows.add(RecordsAdapter.Row.entry(entry));
        }
        adapter.submit(rows);
    }

    private String dayKey(long timestamp) {
        Calendar calendar = Calendar.getInstance(timeZone);
        calendar.setTimeInMillis(timestamp);
        return calendar.get(Calendar.YEAR) + "-" + calendar.get(Calendar.DAY_OF_YEAR);
    }

    private String dayLabel(long timestamp) {
        Calendar now = Calendar.getInstance(timeZone);
        Calendar target = Calendar.getInstance(timeZone);
        target.setTimeInMillis(timestamp);

        if (sameDay(now, target)) {
            return getString(R.string.today);
        }
        Calendar yesterday = Calendar.getInstance(timeZone);
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        if (sameDay(yesterday, target)) {
            return getString(R.string.yesterday);
        }
        SimpleDateFormat format = new SimpleDateFormat("d MMMM, EEEE", Locale.getDefault());
        format.setTimeZone(timeZone);
        return format.format(new Date(timestamp));
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private void showAddChooser() {
        AddIndicatorSheet.show(this, new AddIndicatorSheet.Listener() {
            @Override
            public void onAdd(String block) {
                Intent intent = new Intent(RecordsActivity.this, EntryActivity.class);
                intent.putExtra(EntryActivity.EXTRA_INITIAL_BLOCK, block);
                startActivity(intent);
            }

            @Override
            public boolean isAdded(String block) {
                return false;
            }
        });
    }

    @Override
    protected void onDestroy() {
        repository.close();
        super.onDestroy();
    }
}
