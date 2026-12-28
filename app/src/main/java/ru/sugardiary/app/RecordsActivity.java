package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.snackbar.Snackbar;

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
    private static final String STATE_FIELDS_POPOVER_VISIBLE = "fields_popover_visible";

    private ActivityResultLauncher<Intent> entryLauncher;
    private UndoViewModel undoViewModel;
    private Snackbar undoSnackbar;
    private Runnable undoTimeout;
    private boolean[] listFields;
    private boolean syncingSwitches;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        repository = new DiaryRepository(this);
        timeZone = TimeZone.getTimeZone(repository.getTimeZoneId());
        listFields = repository.getRecordsListFields();
        binding = ActivityRecordsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.recordsContent);

        undoViewModel = new ViewModelProvider(this).get(UndoViewModel.class);
        entryLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> handleEntryResult(
                        result.getResultCode() == RESULT_OK ? result.getData() : null));

        binding.backButton.setOnClickListener(v -> finish());
        binding.fieldsButton.setOnClickListener(v -> toggleFieldsPopover());
        binding.addButton.setOnClickListener(v -> showAddChooser());
        binding.emptyAddButton.setOnClickListener(v -> showAddChooser());
        binding.fieldsScrim.setOnClickListener(v -> hideFieldsPopover());
        setupFieldsPopover();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isFieldsPopoverVisible()) {
                    hideFieldsPopover();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        adapter = new RecordsAdapter(timeZone, this::openEditor);
        adapter.setListFields(listFields);
        binding.recordsList.setLayoutManager(new LinearLayoutManager(this));
        binding.recordsList.setAdapter(adapter);

        binding.root.addOnLayoutChangeListener((v, left, top, right, bottom,
                                                oldLeft, oldTop, oldRight, oldBottom) -> {
            if ((right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop)
                    && isFieldsPopoverVisible()) {
                positionFieldsPopover();
            }
        });
        if (savedInstanceState != null
                && savedInstanceState.getBoolean(STATE_FIELDS_POPOVER_VISIBLE, false)) {
            binding.root.post(this::showFieldsPopover);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_FIELDS_POPOVER_VISIBLE, isFieldsPopoverVisible());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadEntries();
        binding.getRoot().post(this::showUndoIfNeeded);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (isChangingConfigurations()) {
            dismissSnackbarSilently();
        } else {
            clearActiveUndo();
        }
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

    private void openEditor(EntryRecord record) {
        undoViewModel.rememberOriginal(record);
        Intent intent = new Intent(this, EntryActivity.class);
        intent.putExtra(EntryActivity.EXTRA_ENTRY_ID, record.id);
        openEntry(intent);
    }

    private void openEntry(Intent intent) {
        clearActiveUndo();
        entryLauncher.launch(intent);
    }

    private void handleEntryResult(Intent data) {
        String action = UndoState.actionFromIntent(data);
        long postFingerprint = UndoState.postFingerprintFromIntent(data);
        clearActiveUndo();
        undoViewModel.completeAction(action, postFingerprint);
        loadEntries();
        binding.getRoot().post(this::showUndoIfNeeded);
    }

    private void showUndoIfNeeded() {
        if (isFinishing() || isDestroyed() || undoSnackbar != null) {
            return;
        }
        UndoState state = undoViewModel.getActiveUndo();
        if (state == null) {
            return;
        }
        long remaining = undoViewModel.getRemainingMillis();
        if (remaining <= 0) {
            undoViewModel.clearActive();
            return;
        }
        int messageRes = UndoState.ACTION_DELETED.equals(state.action)
                ? R.string.record_deleted
                : R.string.record_updated;
        Snackbar snackbar = Snackbar.make(binding.getRoot(), messageRes, Snackbar.LENGTH_LONG)
                .setDuration((int) Math.max(1, remaining))
                .setAction(R.string.action_undo, v -> undoPendingChange());
        snackbar.addCallback(new Snackbar.Callback() {
            @Override
            public void onDismissed(Snackbar transientBottomBar, int event) {
                if (undoSnackbar == transientBottomBar) {
                    undoSnackbar = null;
                    cancelUndoTimer();
                    undoViewModel.clearActive();
                }
            }
        });
        undoSnackbar = snackbar;
        snackbar.show();
        cancelUndoTimer();
        undoTimeout = () -> {
            undoTimeout = null;
            clearActiveUndo();
        };
        binding.getRoot().postDelayed(undoTimeout, remaining);
    }

    private void undoPendingChange() {
        if (undoViewModel.getActiveUndo() == null) {
            return;
        }
        if (undoViewModel.getRemainingMillis() <= 0) {
            clearActiveUndo();
            return;
        }
        UndoState state = undoViewModel.takeActive();
        if (state == null) {
            return;
        }
        dismissSnackbarSilently();
        boolean restored = false;
        if (canApplyUndo(state)) {
            try {
                repository.restoreEntry(state.entry);
                restored = true;
            } catch (RuntimeException ignored) {
                // Report the failure to the user below.
            }
        }
        if (!restored) {
            Toast.makeText(this, R.string.record_undo_failed, Toast.LENGTH_SHORT).show();
        }
        loadEntries();
    }

    private boolean canApplyUndo(UndoState state) {
        EntryRecord current = repository.getEntry(state.entry.id);
        if (UndoState.ACTION_DELETED.equals(state.action)) {
            return current == null;
        }
        if (UndoState.ACTION_EDITED.equals(state.action)) {
            return current != null
                    && state.postFingerprint != UndoState.NO_FINGERPRINT
                    && state.postFingerprint == UndoState.fingerprint(current);
        }
        return false;
    }

    private void clearActiveUndo() {
        undoViewModel.clearActive();
        dismissSnackbarSilently();
    }

    private void dismissSnackbarSilently() {
        cancelUndoTimer();
        if (undoSnackbar != null) {
            Snackbar current = undoSnackbar;
            undoSnackbar = null;
            current.dismiss();
        }
    }

    private void cancelUndoTimer() {
        if (undoTimeout != null) {
            binding.getRoot().removeCallbacks(undoTimeout);
            undoTimeout = null;
        }
    }

    private void showAddChooser() {
        AddIndicatorSheet.show(this, new AddIndicatorSheet.Listener() {
            @Override
            public void onAdd(String block) {
                undoViewModel.rememberOriginal(null);
                Intent intent = new Intent(RecordsActivity.this, EntryActivity.class);
                intent.putExtra(EntryActivity.EXTRA_INITIAL_BLOCK, block);
                openEntry(intent);
            }

            @Override
            public boolean isAdded(String block) {
                return false;
            }
        });
    }

    private void setupFieldsPopover() {
        bindFieldSwitch(binding.fieldRowSugar, binding.switchSugar,
                DiaryRepository.LIST_FIELD_SUGAR);
        bindFieldSwitch(binding.fieldRowFood, binding.switchFood,
                DiaryRepository.LIST_FIELD_FOOD);
        bindFieldSwitch(binding.fieldRowInsulinShort, binding.switchInsulinShort,
                DiaryRepository.LIST_FIELD_INSULIN_SHORT);
        bindFieldSwitch(binding.fieldRowInsulinLong, binding.switchInsulinLong,
                DiaryRepository.LIST_FIELD_INSULIN_LONG);
        bindFieldSwitch(binding.fieldRowComment, binding.switchComment,
                DiaryRepository.LIST_FIELD_COMMENT);
    }

    private void bindFieldSwitch(View row, CompoundButton toggle, int fieldIndex) {
        row.setOnClickListener(v -> toggle.toggle());
        toggle.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (syncingSwitches) {
                return;
            }
            if (!isChecked && countEnabledFields() <= 1) {
                syncingSwitches = true;
                buttonView.setChecked(true);
                syncingSwitches = false;
                Toast.makeText(this, R.string.records_fields_min_one, Toast.LENGTH_SHORT).show();
                return;
            }
            listFields[fieldIndex] = isChecked;
            repository.setRecordsListFields(listFields);
            adapter.setListFields(listFields);
        });
    }

    private int countEnabledFields() {
        int count = 0;
        for (boolean field : listFields) {
            if (field) {
                count++;
            }
        }
        return count;
    }

    private boolean isFieldsPopoverVisible() {
        return binding.fieldsPopoverLayer.getVisibility() == View.VISIBLE;
    }

    private void toggleFieldsPopover() {
        if (isFieldsPopoverVisible()) {
            hideFieldsPopover();
        } else {
            showFieldsPopover();
        }
    }

    private void showFieldsPopover() {
        if (isFieldsPopoverVisible()) {
            return;
        }
        syncSwitchesFromState();
        positionFieldsPopover();
        binding.fieldsScrim.setVisibility(View.VISIBLE);
        binding.fieldsPopoverLayer.setVisibility(View.VISIBLE);
        ViewCompat.setImportantForAccessibility(binding.recordsContent,
                ViewCompat.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        ViewCompat.setAccessibilityPaneTitle(binding.fieldsPopoverCard,
                getString(R.string.records_fields_title));
        binding.switchSugar.post(() -> binding.switchSugar.requestFocus());
    }

    private void hideFieldsPopover() {
        if (!isFieldsPopoverVisible()) {
            return;
        }
        binding.fieldsPopoverLayer.setVisibility(View.GONE);
        binding.fieldsScrim.setVisibility(View.GONE);
        ViewCompat.setImportantForAccessibility(binding.recordsContent,
                ViewCompat.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        binding.fieldsButton.requestFocus();
    }

    private void syncSwitchesFromState() {
        syncingSwitches = true;
        binding.switchSugar.setChecked(listFields[DiaryRepository.LIST_FIELD_SUGAR]);
        binding.switchFood.setChecked(listFields[DiaryRepository.LIST_FIELD_FOOD]);
        binding.switchInsulinShort.setChecked(
                listFields[DiaryRepository.LIST_FIELD_INSULIN_SHORT]);
        binding.switchInsulinLong.setChecked(
                listFields[DiaryRepository.LIST_FIELD_INSULIN_LONG]);
        binding.switchComment.setChecked(listFields[DiaryRepository.LIST_FIELD_COMMENT]);
        syncingSwitches = false;
    }

    private void positionFieldsPopover() {
        int layerWidth = binding.root.getWidth();
        int layerHeight = binding.root.getHeight();
        if (layerWidth <= 0 || layerHeight <= 0) {
            binding.root.post(this::positionFieldsPopover);
            return;
        }
        int[] rootLocation = new int[2];
        int[] gearLocation = new int[2];
        binding.root.getLocationInWindow(rootLocation);
        binding.fieldsButton.getLocationInWindow(gearLocation);

        int leftInset = 0;
        int rightInset = 0;
        int bottomInset = 0;
        WindowInsetsCompat windowInsets = ViewCompat.getRootWindowInsets(binding.root);
        if (windowInsets != null) {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout());
            leftInset = bars.left;
            rightInset = bars.right;
            bottomInset = bars.bottom;
        }

        int arrowHeight = getResources().getDimensionPixelSize(R.dimen.popover_arrow_height);
        int arrowWidth = getResources().getDimensionPixelSize(R.dimen.popover_arrow_width);
        int gapBelowGear = dp(16);
        int cardTop = gearLocation[1] - rootLocation[1]
                + binding.fieldsButton.getHeight() + gapBelowGear;

        FrameLayout.LayoutParams cardParams =
                (FrameLayout.LayoutParams) binding.fieldsPopoverCard.getLayoutParams();
        int horizontalMargin = dp(16);
        cardParams.leftMargin = horizontalMargin + leftInset;
        cardParams.rightMargin = horizontalMargin + rightInset;
        cardParams.topMargin = cardTop;

        int maxHeight = Math.max(dp(120), layerHeight - cardTop - bottomInset - dp(16));
        int cardWidth = Math.max(0, layerWidth - cardParams.leftMargin - cardParams.rightMargin);
        int cardHeight = FrameLayout.LayoutParams.WRAP_CONTENT;
        if (cardWidth > 0) {
            binding.fieldsPopoverCard.measure(
                    View.MeasureSpec.makeMeasureSpec(cardWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int desiredHeight = binding.fieldsPopoverCard.getMeasuredHeight();
            if (desiredHeight > maxHeight) {
                cardHeight = maxHeight;
            }
        }
        cardParams.height = cardHeight;
        binding.fieldsPopoverCard.setLayoutParams(cardParams);

        int gearCenterX = gearLocation[0] - rootLocation[0]
                + binding.fieldsButton.getWidth() / 2;
        FrameLayout.LayoutParams arrowParams =
                (FrameLayout.LayoutParams) binding.fieldsPopoverArrow.getLayoutParams();
        arrowParams.gravity = Gravity.TOP | Gravity.LEFT;
        arrowParams.topMargin = cardTop - arrowHeight + dp(1);
        arrowParams.leftMargin = Math.max(0,
                Math.min(layerWidth - arrowWidth, gearCenterX - arrowWidth / 2));
        arrowParams.rightMargin = 0;
        binding.fieldsPopoverArrow.setLayoutParams(arrowParams);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        dismissSnackbarSilently();
        if (!isChangingConfigurations()) {
            undoViewModel.clearAll();
        }
        repository.close();
        super.onDestroy();
    }
}
