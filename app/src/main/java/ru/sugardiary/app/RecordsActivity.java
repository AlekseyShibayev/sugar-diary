package ru.sugardiary.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ru.sugardiary.app.databinding.ActivityRecordsBinding;

public class RecordsActivity extends BaseActivity {

    private static final int PAGE_SIZE = 50;
    private static final int PREFETCH_DISTANCE = 10;

    private ActivityRecordsBinding binding;
    private DiaryRepository repository;
    private RecordsAdapter adapter;
    private TimeZone timeZone;
    private ExecutorService pageExecutor;
    private Handler mainHandler;
    private boolean loadingMore;
    private boolean hasMore = true;
    private int generation;
    private Long cursorTimestamp;
    private long cursorId;
    private boolean pagesInitialized;
    private ViewTreeObserver.OnGlobalLayoutListener fillCheckListener;
    private static final String STATE_FIELDS_POPOVER_VISIBLE = "fields_popover_visible";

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

        pageExecutor = Executors.newSingleThreadExecutor();
        mainHandler = new Handler(Looper.getMainLooper());
        adapter = new RecordsAdapter(timeZone, this::openEditor);
        adapter.setListFields(listFields);
        binding.recordsList.setLayoutManager(new LinearLayoutManager(this));
        binding.recordsList.setAdapter(adapter);
        binding.recordsList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                maybeLoadMore();
            }
        });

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
        syncTimeZone();
        if (!pagesInitialized) {
            reloadEntries();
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

    private void syncTimeZone() {
        TimeZone currentZone = TimeZone.getTimeZone(repository.getTimeZoneId());
        if (!currentZone.getID().equals(timeZone.getID())) {
            timeZone = currentZone;
            adapter.setTimeZone(timeZone);
        }
    }

    private void reloadEntries() {
        if (pageExecutor == null || pageExecutor.isShutdown()) {
            return;
        }
        pagesInitialized = true;
        generation++;
        hasMore = true;
        loadingMore = false;
        cursorTimestamp = null;
        cursorId = 0L;
        requestPage();
    }

    private void requestPage() {
        if (loadingMore || !hasMore || pageExecutor == null || pageExecutor.isShutdown()) {
            return;
        }
        loadingMore = true;
        final int requestGeneration = generation;
        final Long beforeTimestamp = cursorTimestamp;
        final long beforeId = cursorId;
        final boolean firstPage = beforeTimestamp == null;
        pageExecutor.execute(() -> {
            List<EntryRecord> page;
            try {
                page = repository.getEntriesPage(PAGE_SIZE, beforeTimestamp, beforeId);
            } catch (RuntimeException e) {
                mainHandler.post(() -> handlePageError(requestGeneration));
                return;
            }
            mainHandler.post(() -> handlePageLoaded(requestGeneration, firstPage, page));
        });
    }

    private void handlePageError(int requestGeneration) {
        if (requestGeneration != generation) {
            return;
        }
        loadingMore = false;
        hasMore = false;
    }

    private void handlePageLoaded(int requestGeneration, boolean firstPage,
                                  List<EntryRecord> page) {
        if (requestGeneration != generation || isFinishing() || isDestroyed()) {
            return;
        }
        loadingMore = false;
        if (page == null || page.isEmpty()) {
            hasMore = false;
            if (firstPage) {
                showEmptyState();
                adapter.submit(new ArrayList<>());
            }
            return;
        }
        if (page.size() < PAGE_SIZE) {
            hasMore = false;
        }
        EntryRecord last = page.get(page.size() - 1);
        cursorTimestamp = last.timestamp;
        cursorId = last.id;
        if (firstPage) {
            showListState();
            adapter.submit(page);
        } else {
            adapter.append(page);
        }
        scheduleFillCheck();
    }

    private void showEmptyState() {
        hideFieldsPopover();
        binding.fieldsButton.setVisibility(View.GONE);
        binding.addButton.setVisibility(View.GONE);
        binding.recordsList.setVisibility(View.GONE);
        binding.emptyState.setVisibility(View.VISIBLE);
    }

    private void showListState() {
        binding.fieldsButton.setVisibility(View.VISIBLE);
        binding.addButton.setVisibility(View.VISIBLE);
        binding.recordsList.setVisibility(View.VISIBLE);
        binding.emptyState.setVisibility(View.GONE);
    }

    private void maybeLoadMore() {
        if (loadingMore || !hasMore || binding == null) {
            return;
        }
        if (!(binding.recordsList.getLayoutManager() instanceof LinearLayoutManager)) {
            return;
        }
        LinearLayoutManager layoutManager =
                (LinearLayoutManager) binding.recordsList.getLayoutManager();
        int itemCount = adapter.getItemCount();
        if (itemCount == 0) {
            return;
        }
        int lastVisible = layoutManager.findLastVisibleItemPosition();
        if (lastVisible == RecyclerView.NO_POSITION) {
            return;
        }
        if (lastVisible >= itemCount - PREFETCH_DISTANCE) {
            requestPage();
        }
    }

    private void scheduleFillCheck() {
        if (binding == null) {
            return;
        }
        final RecyclerView list = binding.recordsList;
        final ViewTreeObserver observer = list.getViewTreeObserver();
        if (fillCheckListener != null) {
            if (observer.isAlive()) {
                observer.removeOnGlobalLayoutListener(fillCheckListener);
            }
            fillCheckListener = null;
        }
        if (!observer.isAlive()) {
            list.post(this::checkFillAfterLayout);
            return;
        }
        final ViewTreeObserver.OnGlobalLayoutListener listener =
                new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        ViewTreeObserver current = list.getViewTreeObserver();
                        if (current.isAlive()) {
                            current.removeOnGlobalLayoutListener(this);
                        }
                        if (fillCheckListener == this) {
                            fillCheckListener = null;
                        }
                        checkFillAfterLayout();
                    }
                };
        fillCheckListener = listener;
        observer.addOnGlobalLayoutListener(listener);
        list.requestLayout();
    }

    private void checkFillAfterLayout() {
        if (binding == null || loadingMore || !hasMore) {
            return;
        }
        if (isFinishing() || isDestroyed()) {
            return;
        }
        RecyclerView list = binding.recordsList;
        if (list.getVisibility() != View.VISIBLE || adapter.getItemCount() == 0) {
            return;
        }
        maybeLoadMore();
        if (loadingMore || !hasMore) {
            return;
        }
        if (!list.canScrollVertically(1) && !list.canScrollVertically(-1)) {
            requestPage();
        }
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
        reloadEntries();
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
        applySnackbarBottomInset(snackbar);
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
        reloadEntries();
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
        if (isFinishing() || isDestroyed()
                || (addIndicatorDialog != null && addIndicatorDialog.isShowing())) {
            return;
        }
        BottomSheetDialog dialog = AddIndicatorSheet.show(this, R.string.new_entry_title,
                new AddIndicatorSheet.Listener() {
            @Override
            public void onAdd(String block) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Intent intent = new Intent(RecordsActivity.this, EntryActivity.class);
                intent.putExtra(EntryActivity.EXTRA_INITIAL_BLOCK, block);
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
        int gapBelowGear = dp(16);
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
        cardParams.leftMargin = horizontalMargin + leftInset;
        cardParams.rightMargin = horizontalMargin + rightInset;
        cardParams.topMargin = effectiveCardTop;

        int maxHeight = Math.max(0,
                bottomLimit - effectiveCardTop - dp(16));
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
        arrowParams.topMargin = Math.max(topLimit,
                effectiveCardTop - arrowHeight + dp(1));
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
        generation++;
        if (mainHandler != null) {
            mainHandler.removeCallbacksAndMessages(null);
        }
        if (binding != null) {
            binding.root.removeCallbacks(positionFieldsPopoverRunnable);
            if (fillCheckListener != null) {
                ViewTreeObserver observer = binding.recordsList.getViewTreeObserver();
                if (observer.isAlive()) {
                    observer.removeOnGlobalLayoutListener(fillCheckListener);
                }
                fillCheckListener = null;
            }
        }
        if (addIndicatorDialog != null) {
            addIndicatorDialog.dismiss();
            addIndicatorDialog = null;
        }
        dismissSnackbarSilently();
        if (addIndicatorDialog != null) {
            addIndicatorDialog.dismiss();
            addIndicatorDialog = null;
        }
        if (!isChangingConfigurations()) {
            undoViewModel.clearAll();
        }
        if (pageExecutor != null) {
            if (!pageExecutor.isShutdown()) {
                pageExecutor.execute(() -> {
                    if (repository != null) {
                        repository.close();
                    }
                });
                pageExecutor.shutdown();
            } else if (repository != null) {
                repository.close();
            }
        } else if (repository != null) {
            repository.close();
        }
        super.onDestroy();
    }
}
