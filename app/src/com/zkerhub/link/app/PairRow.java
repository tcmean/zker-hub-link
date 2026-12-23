package com.zkerhub.link.app;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/**
 * Two rows side by side in equal halves of one height (Gear tones: Play and Gap between repeats, R80). When a half would be under
 * {@link Theme#PAIR_HALF_MIN_DP} the second goes under the first. A hidden second row that is INVISIBLE keeps its place, so nothing after the pair
 * moves. A plain ViewGroup: both rows are measured, hidden or not.
 */
final class PairRow extends ViewGroup {
    private final Context context;
    private final View first;
    private final View second;

    PairRow(Context context, View first, View second) {
        super(context);
        this.context = context;
        this.first = first;
        this.second = second;
        addView(first);
        addView(second);
    }

    /** Whether a pair {@code width} wide with {@code gap} between has halves under {@code least}. */
    static boolean stacks(int width, int gap, int least) {
        return (width - gap) / 2 < least;
    }

    private int gap() {
        return Ui.dp(context, Theme.COLUMN_GUTTER_DP);
    }

    private boolean stacked(int width) {
        return stacks(width, gap(), Ui.dp(context, Theme.PAIR_HALF_MIN_DP));
    }

    private static void measure(View v, int width, int height, int heightMode) {
        v.measure(View.MeasureSpec.makeMeasureSpec(width, Theme.MEASURE_EXACTLY), View.MeasureSpec.makeMeasureSpec(height, heightMode));
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = View.MeasureSpec.getSize(widthSpec);
        boolean stack = stacked(width);
        int each = stack ? width : (width - gap()) / 2;
        measure(first, each, 0, Theme.MEASURE_UNSPECIFIED);
        measure(second, each, 0, Theme.MEASURE_UNSPECIFIED);
        if (stack) {
            setMeasuredDimension(width, first.getMeasuredHeight() + gap() + second.getMeasuredHeight());
            return;
        }
        int height = Math.max(first.getMeasuredHeight(), second.getMeasuredHeight());
        measure(first, each, height, Theme.MEASURE_EXACTLY);
        measure(second, each, height, Theme.MEASURE_EXACTLY);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        boolean stack = stacked(right - left);
        first.layout(0, 0, first.getMeasuredWidth(), first.getMeasuredHeight());
        int x = stack ? 0 : first.getMeasuredWidth() + gap();
        int y = stack ? first.getMeasuredHeight() + gap() : 0;
        second.layout(x, y, x + second.getMeasuredWidth(), y + second.getMeasuredHeight());
    }
}
