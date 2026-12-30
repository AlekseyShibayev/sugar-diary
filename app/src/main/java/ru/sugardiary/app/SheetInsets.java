package ru.sugardiary.app;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

import androidx.core.graphics.Insets;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

final class SheetInsets {

    private SheetInsets() {
    }

    static Insets safeInsets(WindowInsetsCompat insets) {
        return insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
                        | WindowInsetsCompat.Type.displayCutout()
                        | WindowInsetsCompat.Type.ime());
    }

    /**
     * Part of the safe insets that is not already applied by Material's
     * BottomSheetDialog to the sheet container (system bars, cutout, IME).
     */
    static Insets extraSheetInsets(View root, WindowInsetsCompat insets) {
        Insets safe = safeInsets(insets);
        Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
        View parent = sheetParent(root);
        int appliedLeft = parent != null ? parent.getPaddingLeft() : 0;
        int appliedTop = parent != null ? parent.getPaddingTop() : 0;
        int appliedRight = parent != null ? parent.getPaddingRight() : 0;
        int appliedBottom = parent != null ? parent.getPaddingBottom() : 0;
        return Insets.of(
                Math.max(0, safe.left - Math.max(appliedLeft, bars.left)),
                appliedTop > 0
                        ? Math.max(0, safe.top - Math.max(appliedTop, bars.top))
                        : 0,
                Math.max(0, safe.right - Math.max(appliedRight, bars.right)),
                Math.max(0, safe.bottom - Math.max(appliedBottom, bars.bottom)));
    }

    static int contentHeight(View root, int topInset) {
        int maxRootHeight = Math.max(0,
                windowHeight(root) - topInset - parentBottomPadding(root));
        return Math.max(0, maxRootHeight - root.getPaddingTop() - root.getPaddingBottom());
    }

    static void fitHeight(View scrollRoot, View content, int topInset) {
        int maxRootHeight = Math.max(0,
                windowHeight(scrollRoot) - topInset - parentBottomPadding(scrollRoot));
        int width = scrollRoot.getWidth() > 0
                ? scrollRoot.getWidth()
                : scrollRoot.getResources().getDisplayMetrics().widthPixels;
        int contentWidth = Math.max(0,
                width - scrollRoot.getPaddingLeft() - scrollRoot.getPaddingRight());
        content.measure(
                View.MeasureSpec.makeMeasureSpec(contentWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int desired = content.getMeasuredHeight()
                + scrollRoot.getPaddingTop() + scrollRoot.getPaddingBottom();
        int height = Math.max(0, Math.min(desired, maxRootHeight));
        ViewGroup.LayoutParams params = scrollRoot.getLayoutParams();
        if (params != null && params.height != height) {
            params.height = height;
            scrollRoot.setLayoutParams(params);
        }
    }

    static void scrollFocusedIntoView(NestedScrollView scroll) {
        View focused = scroll.findFocus();
        if (focused == null) {
            return;
        }
        int[] focusLocation = new int[2];
        int[] scrollLocation = new int[2];
        focused.getLocationOnScreen(focusLocation);
        scroll.getLocationOnScreen(scrollLocation);
        int focusTop = focusLocation[1] - scrollLocation[1];
        int focusBottom = focusTop + focused.getHeight();
        int visibleTop = scroll.getPaddingTop();
        int visibleBottom = scroll.getHeight() - scroll.getPaddingBottom();
        if (visibleBottom <= visibleTop) {
            return;
        }
        int visibleHeight = visibleBottom - visibleTop;
        int delta = 0;
        if (focused.getHeight() >= visibleHeight) {
            delta = focusTop - visibleTop;
        } else if (focusTop < visibleTop) {
            delta = focusTop - visibleTop;
        } else if (focusBottom > visibleBottom) {
            delta = focusBottom - visibleBottom;
        }
        if (delta != 0) {
            scroll.smoothScrollBy(0, delta);
        }
    }

    private static View sheetParent(View root) {
        ViewParent parent = root.getParent();
        View fallback = parent instanceof View ? (View) parent : null;
        while (parent instanceof View) {
            View view = (View) parent;
            if (view.getId() == com.google.android.material.R.id.design_bottom_sheet) {
                return view;
            }
            parent = view.getParent();
        }
        return fallback;
    }

    private static int parentBottomPadding(View root) {
        View parent = sheetParent(root);
        return parent != null ? Math.max(0, parent.getPaddingBottom()) : 0;
    }

    private static int windowHeight(View root) {
        View rootView = root.getRootView();
        if (rootView != null && rootView.getHeight() > 0) {
            return rootView.getHeight();
        }
        return root.getResources().getDisplayMetrics().heightPixels;
    }
}
