package com.zkerhub.link.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * The outline icon in front of a Settings page name (DECISIONS S83, S65): one plain shape per page, drawn with a thin stroke in
 * the text colour of the button it sits in. The shapes are circles, rounded boxes and lines only, laid out on a grid of
 * {@code Theme.ICON_GRID} units.
 */
final class NavIcon extends View {
    private final Paint paint = new Paint();
    private final RectF rect = new RectF();
    private final int page;
    private final int size;
    private final int stroke;
    private int colour = Theme.pageInk;

    NavIcon(Context context, int page) {
        super(context);
        this.page = page;
        this.size = Ui.dpk(context, Theme.ICON_MID_DP);
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        this.stroke = Ui.dp(context, Theme.NAV_ICON_STROKE_DP);
        paint.setStrokeWidth(stroke);
    }

    /** The colour of the lines: the ink of the button, or the on-accent colour when the page is open. */
    void colour(int c) {
        colour = c;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas c) {
        paint.setColor(colour);
        int u = size / Theme.ICON_GRID;
        int m = size / 2;
        int edge = stroke;
        int lo = edge;
        int hi = size - edge;
        int round = u * 3;
        int half = u / 2;
        if (page == SettingsPages.SOURCES) {
            c.drawCircle(m, m, m - edge, paint);
            c.drawCircle(m, m, u * 2, paint);
        } else if (page == SettingsPages.OVER) {
            rect.set(lo, lo, hi, hi);
            c.drawRoundRect(rect, round, round, paint);
            c.drawLine(m, lo + u * 3, m, m + u, paint);
            c.drawCircle(m, hi - u * 3, half, paint);
        } else if (page == SettingsPages.SIGN) {
            rect.set(lo, u * 3, hi, size - u * 3);
            c.drawRoundRect(rect, round, round, paint);
            c.drawCircle(m, m, u * 2, paint);
        } else if (page == SettingsPages.EDGE) {
            rect.set(lo, lo + u * 2, hi, hi - u * 2);
            c.drawRoundRect(rect, round, round, paint);
            c.drawLine(hi - u, lo + u * 4, hi - u, hi - u * 4, paint);
        } else if (page == SettingsPages.CHIME) {
            c.drawCircle(m, m - u, u * 3, paint);
            c.drawLine(lo + u * 2, hi - u * 3, hi - u * 2, hi - u * 3, paint);
            c.drawCircle(m, hi - u, half, paint);
        } else if (page == SettingsPages.GEAR) {
            // A shift lever: the gate and the knob
            c.drawLine(m, lo + u * 4, m, hi - u * 2, paint);
            c.drawCircle(m, lo + u * 3, u * 2, paint);
            c.drawLine(lo + u * 2, hi - u * 2, hi - u * 2, hi - u * 2, paint);
        } else if (page == SettingsPages.RAIL) {
            rect.set(lo, lo + u * 2, hi - u * 3, hi);
            c.drawRoundRect(rect, round, round, paint);
            rect.set(lo + u * 3, lo, hi, hi - u * 2);
            c.drawRoundRect(rect, round, round, paint);
        } else if (page == SettingsPages.LAYOUT) {
            rect.set(lo, u * 3, hi, size - u * 3);
            c.drawRoundRect(rect, u * 2, u * 2, paint);
            c.drawCircle(lo + u * 4, m, u * 2, paint);
            c.drawLine(m + u, m - u, hi - u * 3, m - u, paint);
            c.drawLine(m + u, m + u, hi - u * 3, m + u, paint);
        } else if (page == SettingsPages.SPEED_HUD || page == SettingsPages.DISPLAY_HUD) {
            rect.set(lo, u * 3, hi, size - u * 3);
            c.drawRoundRect(rect, u * 2, u * 2, paint);
            c.drawLine(lo + u * 3, m, hi - u * 3, m, paint);
        } else if (PageFrame.isPower(page)) {
            rect.set(lo, m - u * 2, hi, m + u * 2);
            c.drawRoundRect(rect, u * 2, u * 2, paint);
            c.drawLine(m, m - u * 4, m, m + u * 4, paint);
        } else if (page == SettingsPages.TURN) {
            c.drawLine(lo + u * 2, m, hi - u * 2, m, paint);
            c.drawLine(lo + u * 2, m, m, lo + u * 3, paint);
            c.drawLine(lo + u * 2, m, m, hi - u * 3, paint);
        } else if (page == SettingsPages.BLIND_SPOT) {
            rect.set(lo, lo + u * 2, m, hi - u * 2);
            c.drawRoundRect(rect, u * 2, u * 2, paint);
            c.drawLine(m + u * 2, lo + u * 3, m + u * 2, hi - u * 3, paint);
            c.drawLine(hi - u, lo + u, hi - u, hi - u, paint);
        } else if (page == SettingsPages.CAMERAS) {
            rect.set(lo, lo + u * 3, hi, hi - u * 2);
            c.drawRoundRect(rect, u * 2, u * 2, paint);
            c.drawCircle(m, m + half, u * 2, paint);
            c.drawLine(m - u * 2, lo + u * 3, m - u, lo + u, paint);
            c.drawLine(m - u, lo + u, m + u, lo + u, paint);
            c.drawLine(m + u, lo + u, m + u * 2, lo + u * 3, paint);
        } else if (page == SettingsPages.MAPS) {
            c.drawLine(lo + u, lo + u * 2, m - u, lo + u, paint);
            c.drawLine(m - u, lo + u, m + u, lo + u * 2, paint);
            c.drawLine(m + u, lo + u * 2, hi - u, lo + u, paint);
            c.drawLine(lo + u, hi - u, m - u, hi - u * 2, paint);
            c.drawLine(m - u, hi - u * 2, m + u, hi - u, paint);
            c.drawLine(m + u, hi - u, hi - u, hi - u * 2, paint);
            c.drawLine(lo + u, lo + u * 2, lo + u, hi - u, paint);
            c.drawLine(hi - u, lo + u, hi - u, hi - u * 2, paint);
        } else if (page == SettingsPages.SPRINT) {
            c.drawCircle(m, m, m - edge, paint);
            c.drawLine(m, m, hi - u * 3, lo + u * 3, paint);
        } else if (page == SettingsPages.CHARGING) {
            c.drawLine(m - u * 2, lo + u, m - u * 2, lo + u * 4, paint);
            c.drawLine(m + u * 2, lo + u, m + u * 2, lo + u * 4, paint);
            rect.set(lo + u * 2, lo + u * 4, hi - u * 2, hi - u * 3);
            c.drawRoundRect(rect, u * 2, u * 2, paint);
            c.drawLine(m, hi - u * 3, m, hi - u, paint);
        } else {
            c.drawCircle(m, m, m - edge, paint);
            c.drawLine(m, m, m, hi - u * 3, paint);
            c.drawCircle(m, lo + u * 3, half, paint);
        }
    }
}
