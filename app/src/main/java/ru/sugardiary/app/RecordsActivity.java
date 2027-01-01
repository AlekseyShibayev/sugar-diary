package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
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
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import ru.sugardiary.app.databinding.ActivityRecordsBinding;

public class RecordsActivity extends BaseActivity {

    private static final String STATE_FIELDS_POPOVER_VISIBLE = "fields_popover_visible";
    private static final int PAGE_SIZE = 50;

    private ActivityRecordsBinding binding;
    private volatile DiaryRepository repository;
    private ExecutorService executor;
    private RecordsAdapter adapter;
    private TimeZone timeZone;
    private int loadGeneration;
    private boolean loading;
    private boolean hasMore;
    private boolean hasCursor;
    private long cursorTimestamp;
    private long cursorId;
    private boolean fieldsTouchedByUser;
    private boolean skipNextResumeRefresh;
    private boolean newestFirst = true;

    private ActivityResultLauncher<Intent> entryLauncher;
    private UndoViewModel undoViewModel;
    private Snackbar undoSnackbar;
    private Runnable undoTimeout;
    private boolean[] listFields;
    private boolean syncingSwitches;
    private boolean entryLaunchInProgress;
    private BottomSheetDialog addIndicatorDialog;
    private final Runnable positionFieldsPopoverRunnable = () -> {
        if (binding != null && isFieldsPopoverVisible()) {
            positionFieldsPopover();
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        executor = Executors.newSingleThreadExecutor();
        timeZone = TimeZone.getTimeZone(DiaryRepository.DEFAULT_TIME_ZONE_ID);
        listFields = new boolean[DiaryRepository.LIST_FIELD_COUNT];
        Arrays.fill(listFields, true);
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
        adapter.setLocale(FormatUtils.appLocale(this));
        adapter.setListFields(listFields);
        binding.recordsList.setLayoutManager(new LinearLayoutManager(this));
        binding.recordsList.setAdapter(adapter);
        binding.recordsList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (newestFirst) {
                    if (dy > 0 && !recyclerView.canScrollVertically(1)) {
                        requestNextPage();
                    }
                } else if (dy < 0 && !recyclerView.canScrollVertically(-1)) {
                    requestNextPage();
                }
            }
        });
        loadListFieldsInBackground();

        binding.root.addOnLayoutChangeListener((v, left, top, right, bottom,
                                                oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                schedulePositionFieldsPopover();
            }
        });
        binding.fieldsButton.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    if (left != oldLeft || top != oldTop
                            || right != oldRight || bottom != oldBottom) {
                        schedulePositionFieldsPopover();
                    }
                });
        ViewCompat.setOnApplyWindowInsetsListener(binding.root, (v, insets) -> {
            schedulePositionFieldsPopover();
            return insets;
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
        entryLaunchInProgress = false;
        if (skipNextResumeRefresh) {
            skipNextResumeRefresh = false;
        } else {
            refreshFirstPage();
        }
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

    private void loadListFieldsInBackground() {
        if (executor == null || executor.isShutdown()) {
            return;
        }
        try {
            executor.execute(() -> {
                try {
                    boolean[] loadedFields = ensureRepository().getRecordsListFields();
                    publishListFields(loadedFields);
                } catch (RuntimeException ignored) {
                    // Keep default fields when settings cannot be read.
                }
            });
        } catch (RejectedExecutionException ignored) {
            // Activity is shutting down.
        }
    }

    private void publishListFields(boolean[] loadedFields) {
        binding.getRoot().post(() -> {
            if (binding == null || isFinishing() || isDestroyed() || fieldsTouchedByUser) {
                return;
            }
            listFields = loadedFields.clone();
            adapter.setListFields(listFields);
        });
    }

    private void refreshFirstPage() {
        if (executor == null || executor.isShutdown()) {
            return;
        }
        final int generation = ++loadGeneration;
        loading = true;
        if (binding != null) {
            binding.emptyState.setVisibility(View.GONE);
            binding.recordsList.setVisibility(View.VISIBLE);
        }
        try {
            executor.execute(() -> loadFirstPage(generation));
        } catch (RejectedExecutionException ignored) {
            loading = false;
        }
    }

    private void loadFirstPage(int generation) {
        try {
            DiaryRepository repo = ensureRepository();
            String timeZoneId = repo.getTimeZoneId();
            boolean loadNewestFirst = repo.isNewestFirst();
            // Keyset pages always walk from newest to oldest; newest-last
            // reverses the page and prepends older pages on scroll up.
            List<EntryRecord> fetched = repo.getEntriesPage(PAGE_SIZE + 1, true);
            int pageCount = Math.min(PAGE_SIZE, fetched.size());
            List<EntryRecord> page = new ArrayList<>(fetched.subList(0, pageCount));
            boolean more = fetched.size() > PAGE_SIZE;
            boolean cursorPresent = !page.isEmpty();
            long nextTimestamp = 0;
            long nextId = 0;
            if (cursorPresent) {
                EntryRecord oldest = page.get(page.size() - 1);
                nextTimestamp = oldest.timestamp;
                nextId = oldest.id;
            }
            if (!loadNewestFirst) {
                Collections.reverse(page);
            }
            publishFirstPage(generation, timeZoneId, loadNewestFirst, page, more,
                    cursorPresent, nextTimestamp, nextId);
        } catch (RuntimeException e) {
            publishLoadError(generation);
        }
    }

    private void publishFirstPage(int generation, String timeZoneId,
                                  boolean loadNewestFirst,
                                  List<EntryRecord> entries, boolean more,
                                  boolean cursorPresent, long nextTimestamp, long nextId) {
        binding.getRoot().post(() -> {
            if (binding == null || isFinishing() || isDestroyed()
                    || generation != loadGeneration) {
                return;
            }
            newestFirst = loadNewestFirst;
            hasMore = more;
            hasCursor = cursorPresent;
            cursorTimestamp = nextTimestamp;
            cursorId = nextId;
            TimeZone currentZone = TimeZone.getTimeZone(timeZoneId);
            if (!currentZone.getID().equals(timeZone.getID())) {
                timeZone = currentZone;
                adapter.setTimeZone(timeZone);
            }
            if (entries.isEmpty()) {
                loading = false;
                hideFieldsPopover();
                binding.fieldsButton.setVisibility(View.VISIBLE);
                binding.addButton.setVisibility(View.VISIBLE);
                binding.recordsList.setVisibility(View.GONE);
                binding.emptyState.setVisibility(View.VISIBLE);
                adapter.setRecords(new ArrayList<>());
                return;
            }
            binding.fieldsButton.setVisibility(View.VISIBLE);
            binding.addButton.setVisibility(View.VISIBLE);
            binding.recordsList.setVisibility(View.VISIBLE);
            binding.emptyState.setVisibility(View.GONE);
            adapter.setRecords(entries, () -> {
                if (binding == null || isFinishing() || isDestroyed()
                        || generation != loadGeneration) {
                    return;
                }
                loading = false;
                binding.recordsList.scrollToPosition(
                        newestFirst ? 0 : adapter.getItemCount() - 1);
                runAfterNextLayout(this::maybeLoadNextPage);
            });
        });
    }

    private void publishLoadError(int generation) {
        binding.getRoot().post(() -> {
            if (binding == null || isFinishing() || isDestroyed()
                    || generation != loadGeneration) {
                return;
            }
            loading = false;
            Toast.makeText(this, R.string.records_load_failed, Toast.LENGTH_SHORT).show();
        });
    }

    private void requestNextPage() {
        if (loading || !hasMore || !hasCursor
                || isFinishing() || isDestroyed()) {
            return;
        }
        if (executor == null || executor.isShutdown()) {
            return;
        }
        final int generation = loadGeneration;
        loading = true;
        final long beforeTimestamp = cursorTimestamp;
        final long beforeId = cursorId;
        final boolean loadNewestFirst = newestFirst;
        try {
            executor.execute(() -> loadNextPage(
                    generation, beforeTimestamp, beforeId, loadNewestFirst));
        } catch (RejectedExecutionException ignored) {
            loading = false;
        }
    }

    private void loadNextPage(int generation, long beforeTimestamp, long beforeId,
                              boolean loadNewestFirst) {
        try {
            DiaryRepository repo = ensureRepository();
            List<EntryRecord> fetched = repo.getEntriesPage(
                    PAGE_SIZE + 1, beforeTimestamp, beforeId, true);
            int pageCount = Math.min(PAGE_SIZE, fetched.size());
            List<EntryRecord> page = new ArrayList<>(fetched.subList(0, pageCount));
            boolean more = fetched.size() > PAGE_SIZE;
            boolean cursorPresent = !page.isEmpty();
            long nextTimestamp = 0;
            long nextId = 0;
            if (cursorPresent) {
                EntryRecord oldest = page.get(page.size() - 1);
                nextTimestamp = oldest.timestamp;
                nextId = oldest.id;
            }
            if (!loadNewestFirst) {
                Collections.reverse(page);
            }
            publishNextPage(generation, loadNewestFirst, page, more,
                    cursorPresent, nextTimestamp, nextId);
        } catch (RuntimeException e) {
            publishLoadMoreError(generation);
        }
    }

    private void publishNextPage(int generation, boolean loadNewestFirst,
                                 List<EntryRecord> entries, boolean more,
                                 boolean cursorPresent, long nextTimestamp, long nextId) {
        binding.getRoot().post(() -> {
            if (binding == null || isFinishing() || isDestroyed()
                    || generation != loadGeneration
                    || loadNewestFirst != newestFirst) {
                return;
            }
            hasMore = more;
            hasCursor = cursorPresent;
            cursorTimestamp = nextTimestamp;
            cursorId = nextId;
            if (entries.isEmpty()) {
                loading = false;
                return;
            }
            binding.emptyState.setVisibility(View.GONE);
            binding.recordsList.setVisibility(View.VISIBLE);
            if (loadNewestFirst) {
                adapter.appendRecords(entries, () -> {
                    if (binding == null || isFinishing() || isDestroyed()
                            || generation != loadGeneration) {
                        return;
                    }
                    loading = false;
                    runAfterNextLayout(this::maybeLoadNextPage);
                });
                return;
            }
            LinearLayoutManager layoutManager =
                    (LinearLayoutManager) binding.recordsList.getLayoutManager();
            int anchorPosition = RecyclerView.NO_POSITION;
            int anchorOffset = 0;
            if (layoutManager != null) {
                anchorPosition = layoutManager.findFirstVisibleItemPosition();
                if (anchorPosition != RecyclerView.NO_POSITION) {
                    View anchorView = layoutManager.findViewByPosition(anchorPosition);
                    if (anchorView != null) {
                        anchorOffset = anchorView.getTop()
                                - binding.recordsList.getPaddingTop();
                    }
                }
            }
            final int firstPosition = anchorPosition;
            final int firstOffset = anchorOffset;
            final int oldCount = adapter.getItemCount();
            adapter.prependRecords(entries, () -> {
                if (binding == null || isFinishing() || isDestroyed()
                        || generation != loadGeneration) {
                    return;
                }
                int addedCount = adapter.getItemCount() - oldCount;
                LinearLayoutManager currentLayoutManager =
                        (LinearLayoutManager) binding.recordsList.getLayoutManager();
                if (firstPosition != RecyclerView.NO_POSITION
                        && currentLayoutManager != null) {
                    currentLayoutManager.scrollToPositionWithOffset(
                            firstPosition + addedCount, firstOffset);
                } else {
                    binding.recordsList.scrollToPosition(adapter.getItemCount() - 1);
                }
                loading = false;
                runAfterNextLayout(this::maybeLoadNextPage);
            });
        });
    }

    private void publishLoadMoreError(int generation) {
        binding.getRoot().post(() -> {
            if (binding == null || isFinishing() || isDestroyed()
                    || generation != loadGeneration) {
                return;
            }
            loading = false;
            Toast.makeText(this, R.string.records_load_failed, Toast.LENGTH_SHORT).show();
        });
    }

    private void runAfterNextLayout(Runnable action) {
        if (binding == null || isFinishing() || isDestroyed()
                || !binding.recordsList.isAttachedToWindow()) {
            return;
        }
        final ViewTreeObserver observer = binding.recordsList.getViewTreeObserver();
        if (!observer.isAlive()) {
            return;
        }
        observer.addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                if (observer.isAlive()) {
                    observer.removeOnGlobalLayoutListener(this);
                }
                action.run();
            }
        });
    }

    private void maybeLoadNextPage() {
        if (binding == null || isFinishing() || isDestroyed()
                || loading || !hasMore || !hasCursor) {
            return;
        }
        if (adapter.getItemCount() == 0) {
            return;
        }
        boolean atLoadEdge = newestFirst
                ? !binding.recordsList.canScrollVertically(1)
                : !binding.recordsList.canScrollVertically(-1);
        if (atLoadEdge) {
            requestNextPage();
        }
    }

    private DiaryRepository ensureRepository() {
        DiaryRepository current = repository;
        if (current == null) {
            current = new DiaryRepository(getApplicationContext());
            repository = current;
        }
        return current;
    }

    private void openEditor(EntryRecord record) {
        Intent intent = new Intent(this, EntryActivity.class);
        intent.putExtra(EntryActivity.EXTRA_ENTRY_ID, record.id);
        openEntry(intent, record);
    }

    private void openEntry(Intent intent, @Nullable EntryRecord original) {
        if (entryLaunchInProgress || isFinishing() || isDestroyed()) {
            return;
        }
        entryLaunchInProgress = true;
        undoViewModel.rememberOriginal(original);
        clearActiveUndo();
        try {
            entryLauncher.launch(intent);
        } catch (RuntimeException e) {
            entryLaunchInProgress = false;
            throw e;
        }
    }

    private void handleEntryResult(Intent data) {
        entryLaunchInProgress = false;
        String action = UndoState.actionFromIntent(data);
        long postFingerprint = UndoState.postFingerprintFromIntent(data);
        clearActiveUndo();
        if (isAccessibilityEnabled()) {
            undoViewModel.completeActionWithDuration(action, postFingerprint,
                    Long.MAX_VALUE / 4);
        } else {
            undoViewModel.completeAction(action, postFingerprint);
        }
        if (!getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
            skipNextResumeRefresh = true;
        }
        refreshFirstPage();
        binding.getRoot().post(this::showUndoIfNeeded);
    }

    private boolean isAccessibilityEnabled() {
        AccessibilityManager manager =
                (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
        return manager != null && manager.isEnabled();
    }

    private void showUndoIfNeeded() {
        if (isFinishing() || isDestroyed() || undoSnackbar != null) {
            return;
        }
        UndoState state = undoViewModel.getActiveUndo();
        if (state == null) {
            return;
        }
        boolean accessibilityEnabled = isAccessibilityEnabled();
        long remaining = undoViewModel.getRemainingMillis();
        if (!accessibilityEnabled && remaining <= 0) {
            undoViewModel.clearActive();
            return;
        }
        int messageRes = UndoState.ACTION_DELETED.equals(state.action)
                ? R.string.record_deleted
                : R.string.record_updated;
        Snackbar snackbar = Snackbar.make(binding.getRoot(), messageRes,
                        Snackbar.LENGTH_INDEFINITE)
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
        applySnackbarAppearance(snackbar);
        configureSnackbarAccessibility(snackbar);
        snackbar.show();
        ViewCompat.requestApplyInsets(snackbar.getView());
        cancelUndoTimer();
        if (!accessibilityEnabled) {
            undoTimeout = () -> {
                undoTimeout = null;
                clearActiveUndo();
            };
            binding.getRoot().postDelayed(undoTimeout, remaining);
        }
    }

    private void applySnackbarAppearance(Snackbar snackbar) {
        View snackbarView = snackbar.getView();
        snackbarView.setBackgroundResource(R.drawable.bg_snackbar);
        snackbarView.setBackgroundTintList(null);
        snackbarView.setMinimumHeight(dp(48));
        ViewCompat.setOnApplyWindowInsetsListener(snackbarView, (view, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
                            | WindowInsetsCompat.Type.ime());
            applySnackbarMargins(view, bars.bottom);
            return insets;
        });
        applySnackbarMargins(snackbarView, 0);
    }

    private void applySnackbarMargins(View view, int bottomInset) {
        if (!(view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) {
            return;
        }
        ViewGroup.MarginLayoutParams params =
                (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        int horizontal = dp(16);
        int bottom = dp(24) + bottomInset;
        if (params.leftMargin != horizontal || params.rightMargin != horizontal
                || params.bottomMargin != bottom) {
            params.leftMargin = horizontal;
            params.rightMargin = horizontal;
            params.bottomMargin = bottom;
            view.setLayoutParams(params);
        }
    }

    private void configureSnackbarAccessibility(Snackbar snackbar) {
        View snackbarView = snackbar.getView();
        ViewCompat.setAccessibilityLiveRegion(
                snackbarView, ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE);
        View action = snackbarView.findViewById(com.google.android.material.R.id.snackbar_action);
        if (action != null) {
            int touchTarget = getResources().getDimensionPixelSize(R.dimen.touch_target);
            action.setMinimumHeight(touchTarget);
            action.setMinimumWidth(touchTarget);
        }
    }

    private void undoPendingChange() {
        if (undoViewModel.getActiveUndo() == null) {
            return;
        }
        if (!isAccessibilityEnabled() && undoViewModel.getRemainingMillis() <= 0) {
            clearActiveUndo();
            return;
        }
        UndoState state = undoViewModel.takeActive();
        if (state == null) {
            return;
        }
        dismissSnackbarSilently();
        final int generation = ++loadGeneration;
        if (executor == null || executor.isShutdown()) {
            return;
        }
        try {
            executor.execute(() -> {
                boolean restored = false;
                try {
                    DiaryRepository repo = ensureRepository();
                    if (canApplyUndo(repo, state)) {
                        repo.restoreEntry(state.entry);
                        restored = true;
                    }
                } catch (RuntimeException ignored) {
                    // Report the failure to the user below.
                }
                boolean finalRestored = restored;
                binding.getRoot().post(() -> {
                    if (binding == null || isFinishing() || isDestroyed()
                            || generation != loadGeneration) {
                        return;
                    }
                    if (!finalRestored) {
                        Toast.makeText(this, R.string.record_undo_failed,
                                Toast.LENGTH_SHORT).show();
                    }
                    refreshFirstPage();
                });
            });
        } catch (RejectedExecutionException ignored) {
            // Activity is shutting down.
        }
    }

    private boolean canApplyUndo(DiaryRepository repo, UndoState state) {
        EntryRecord current = repo.getEntry(state.entry.id);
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
        if (isFinishing() || isDestroyed()
                || (addIndicatorDialog != null && addIndicatorDialog.isShowing())) {
            return;
        }
        BottomSheetDialog dialog = AddIndicatorSheet.show(this, R.string.new_entry_sheet_title,
                true, new AddIndicatorSheet.Listener() {
            @Override
            public void onAdd(String block) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Intent intent = new Intent(RecordsActivity.this, EntryActivity.class);
                if (AddIndicatorSheet.FULL_ENTRY.equals(block)) {
                    intent.putExtra(EntryActivity.EXTRA_ALL_BLOCKS, true);
                } else {
                    intent.putExtra(EntryActivity.EXTRA_INITIAL_BLOCK, block);
                }
                openEntry(intent, null);
            }

            @Override
            public boolean isAdded(String block) {
                return false;
            }
        });
        addIndicatorDialog = dialog;
        if (dialog != null) {
            dialog.setOnDismissListener(d -> {
                if (addIndicatorDialog == d) {
                    addIndicatorDialog = null;
                }
            });
        }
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
            fieldsTouchedByUser = true;
            adapter.setListFields(listFields);
            saveListFieldsInBackground(listFields.clone());
        });
    }

    private void saveListFieldsInBackground(boolean[] fieldsSnapshot) {
        if (executor == null || executor.isShutdown()) {
            return;
        }
        try {
            executor.execute(() -> {
                try {
                    ensureRepository().setRecordsListFields(fieldsSnapshot);
                } catch (RuntimeException ignored) {
                    // Stored settings will be retried on the next change.
                }
            });
        } catch (RejectedExecutionException ignored) {
            // Activity is shutting down.
        }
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
        if (isFieldsPopoverVisible()
                || binding.fieldsButton.getVisibility() != View.VISIBLE) {
            return;
        }
        syncSwitchesFromState();
        positionFieldsPopover();
        binding.fieldsScrim.setVisibility(View.VISIBLE);
        binding.fieldsPopoverLayer.setVisibility(View.VISIBLE);
        ViewCompat.setImportantForAccessibility(binding.recordsContent,
                ViewCompat.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        ViewCompat.setAccessibilityPaneTitle(binding.fieldsPopoverLayer,
                getString(R.string.records_fields_title));
        binding.switchSugar.post(() -> focusForAccessibility(binding.switchSugar));
        schedulePositionFieldsPopover();
    }

    private void schedulePositionFieldsPopover() {
        if (binding == null) {
            return;
        }
        binding.root.removeCallbacks(positionFieldsPopoverRunnable);
        binding.root.post(positionFieldsPopoverRunnable);
    }

    private void hideFieldsPopover() {
        if (!isFieldsPopoverVisible()) {
            return;
        }
        binding.fieldsPopoverLayer.setVisibility(View.GONE);
        binding.fieldsScrim.setVisibility(View.GONE);
        ViewCompat.setImportantForAccessibility(binding.recordsContent,
                ViewCompat.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if (binding.fieldsButton.getVisibility() == View.VISIBLE) {
            focusForAccessibility(binding.fieldsButton);
        }
    }

    private void focusForAccessibility(@Nullable View target) {
        if (target == null || !target.isShown()) {
            return;
        }
        target.requestFocus();
        ViewCompat.performAccessibilityAction(target,
                AccessibilityNodeInfoCompat.ACTION_ACCESSIBILITY_FOCUS, null);
        target.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED);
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
        if (isFinishing() || isDestroyed()) {
            return;
        }
        int layerWidth = binding.root.getWidth();
        int layerHeight = binding.root.getHeight();
        if (layerWidth <= 0 || layerHeight <= 0) {
            schedulePositionFieldsPopover();
            return;
        }
        int[] rootLocation = new int[2];
        int[] gearLocation = new int[2];
        binding.root.getLocationInWindow(rootLocation);
        binding.fieldsButton.getLocationInWindow(gearLocation);

        int leftInset = 0;
        int topInset = 0;
        int rightInset = 0;
        int bottomInset = 0;
        WindowInsetsCompat windowInsets = ViewCompat.getRootWindowInsets(binding.root);
        if (windowInsets != null) {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout());
            leftInset = bars.left;
            topInset = bars.top;
            rightInset = bars.right;
            bottomInset = bars.bottom;
        }

        int arrowHeight = getResources().getDimensionPixelSize(R.dimen.popover_arrow_height);
        int arrowWidth = getResources().getDimensionPixelSize(R.dimen.popover_arrow_width);
        int gapBelowGear = 0;
        int cardTop = gearLocation[1] - rootLocation[1]
                + binding.fieldsButton.getHeight() + gapBelowGear;

        int topLimit = Math.max(0, topInset);
        int bottomLimit = Math.max(topLimit, layerHeight - bottomInset);
        int minCardHeight = dp(48);
        int maxCardTop = Math.max(topLimit,
                bottomLimit - dp(16) - minCardHeight);
        int effectiveCardTop = Math.max(topLimit, Math.min(cardTop, maxCardTop));

        FrameLayout.LayoutParams cardParams =
                (FrameLayout.LayoutParams) binding.fieldsPopoverCard.getLayoutParams();
        int horizontalMargin = dp(16);
        int screenPadding = getResources().getDimensionPixelSize(R.dimen.space_screen);
        int maxContentWidth = getResources().getDimensionPixelSize(R.dimen.content_max_width);
        int maxPopoverWidth = getResources().getDimensionPixelSize(R.dimen.popover_max_width);
        int safeLeft = leftInset;
        int safeRight = rightInset;
        int availableWidth = Math.max(0, layerWidth - safeLeft - safeRight);
        int innerAvailable = Math.max(0, availableWidth - 2 * screenPadding);
        int contentWidth = Math.min(innerAvailable, maxContentWidth);
        int contentLeft = safeLeft + screenPadding
                + Math.max(0, (innerAvailable - contentWidth) / 2);
        int contentRight = contentLeft + contentWidth;
        int edgeExtra = Math.max(0, screenPadding - horizontalMargin);
        int maxLeft = safeLeft + horizontalMargin;
        int maxRight = Math.max(maxLeft, layerWidth - safeRight - horizontalMargin);
        int desiredRight = Math.min(contentRight + edgeExtra, maxRight);
        int desiredWidth = Math.min(contentWidth + 2 * edgeExtra, maxPopoverWidth);
        int cardWidth = Math.min(desiredWidth, maxRight - maxLeft);
        int cardLeft = Math.max(maxLeft, desiredRight - cardWidth);
        int cardRight = Math.min(maxRight, cardLeft + cardWidth);
        cardLeft = Math.max(maxLeft, cardRight - cardWidth);
        cardParams.leftMargin = cardLeft;
        cardParams.rightMargin = Math.max(0, layerWidth - cardRight);
        cardParams.topMargin = effectiveCardTop;

        int maxHeight = Math.max(0,
                bottomLimit - effectiveCardTop - dp(16));
        cardWidth = Math.max(0, layerWidth - cardParams.leftMargin - cardParams.rightMargin);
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
        arrowParams.topMargin = Math.max(topLimit,
                effectiveCardTop - arrowHeight + dp(1));
        int arrowMax = Math.max(cardLeft, cardRight - arrowWidth);
        arrowParams.leftMargin = Math.max(cardLeft,
                Math.min(arrowMax, gearCenterX - arrowWidth / 2));
        arrowParams.rightMargin = 0;
        binding.fieldsPopoverArrow.setLayoutParams(arrowParams);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (binding != null) {
            binding.root.removeCallbacks(positionFieldsPopoverRunnable);
        }
        if (addIndicatorDialog != null) {
            addIndicatorDialog.dismiss();
            addIndicatorDialog = null;
        }
        dismissSnackbarSilently();
        if (!isChangingConfigurations()) {
            undoViewModel.clearAll();
        }
        loadGeneration++;
        if (executor != null) {
            final ExecutorService executorToClose = executor;
            executorToClose.shutdownNow();
            Thread closer = new Thread(() -> {
                try {
                    while (!executorToClose.awaitTermination(5, TimeUnit.SECONDS)) {
                        // Wait until all queued work finishes before closing.
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                DiaryRepository repo = repository;
                if (repo != null) {
                    repo.close();
                }
            }, "records-repository-close");
            closer.setDaemon(true);
            closer.start();
        }
        super.onDestroy();
    }
}
