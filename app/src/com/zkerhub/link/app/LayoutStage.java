package com.zkerhub.link.app;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/**
 * The lower part of the Layout page (R86): Auto shift, Position presets and the Position card, its three children in that order. With room, the
 * presets sit under Auto shift in the column beside the Position card. In a page under {@link Theme#LAYOUT_STACK_UNDER_DP} Auto shift takes the
 * whole width and the presets sit beside the Position card under it. It decides from the width it is measured at, so a resized window needs
 * nothing else; no view moves to another parent.
 */
final class LayoutStage extends ViewGroup {
    private static final int BOXES = 3;

    private final Context context;
    private final int posWidth;

    LayoutStage(Context context, int posWidth) {
        super(context);
        this.context = context;
        this.posWidth = posWidth;
    }

    /**
     * Where the three go: x, y and width of Auto shift, of the presets and of the Position card, then the whole height alone. {@code h} are their
     * heights, {@code gapX} is between columns and {@code gapY} between rows.
     */
    static int[][] plan(int width, int under, int posWidth, int gapX, int gapY, int[] h) {
        boolean narrow = width < under;
        int left = width - gapX - posWidth;
        int lower = h[0] + gapY;
        int height = narrow ? lower + Math.max(h[1], h[2]) : Math.max(lower + h[1], h[2]);
        return new int[][] {{0, 0, narrow ? width : left}, {0, lower, left}, {left + gapX, narrow ? lower : 0, posWidth}, {height}};
    }

    private int[][] planned(int width, int[] h) {
        return plan(width, Ui.dp(context, Theme.LAYOUT_STACK_UNDER_DP), posWidth, Ui.dp(context, Theme.POS_COL_GAP_DP),
                Ui.dpk(context, Theme.APP_CARD_GAP_DP), h);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = View.MeasureSpec.getSize(widthSpec);
        int[] h = new int[BOXES];
        // The widths do not depend on the heights, so one plan with none gives them
        int[][] at = planned(width, h);
        for (int i = 0; i < BOXES; i++) {
            View child = getChildAt(i);
            child.measure(View.MeasureSpec.makeMeasureSpec(at[i][2], Theme.MEASURE_EXACTLY), View.MeasureSpec.makeMeasureSpec(0, Theme.MEASURE_UNSPECIFIED));
            h[i] = child.getMeasuredHeight();
        }
        setMeasuredDimension(width, planned(width, h)[BOXES][0]);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int[] h = new int[BOXES];
        for (int i = 0; i < BOXES; i++) {
            h[i] = getChildAt(i).getMeasuredHeight();
        }
        int[][] at = planned(right - left, h);
        for (int i = 0; i < BOXES; i++) {
            View child = getChildAt(i);
            child.layout(at[i][0], at[i][1], at[i][0] + child.getMeasuredWidth(), at[i][1] + child.getMeasuredHeight());
        }
    }
}
