package com.zkerhub.link.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * The battery bar of the This charge page (charging-page CP9, CP24 a): the track, the purple fill up to the percentage shown, the part before the charge's
 * start dimmed so that the bright part is what this charge added, the limit's tick, a light that runs through the fill while power flows, a green glow when
 * the charge ends, and under it the labels of the start and the limit. It draws what it is given; the glide, the light's place and the glow come from
 * {@link ChargeMotion}. The view's own padding is the glow's room, so nothing the glow draws is cut by the card.
 */
final class ChargeBarView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final float density;
    private final float pad;
    private final float barH;
    private final float radius;
    private final float labelH;
    private double now = Double.NaN;
    private double start = Double.NaN;
    private double limit = Double.NaN;
    private float light = -1;
    private float glow;
    private String startLabel = "";
    private String limitLabel = "";
    private LinearGradient sweep;
    private float sweepW = -1;

    ChargeBarView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        pad = Theme.CHARGE_GLOW_DP * density;
        barH = Theme.CHARGE_BAR_H_DP * density;
        radius = Theme.CHARGE_BAR_R_DP * density;
        labelH = Theme.CHARGE_BAR_LABEL_H_DP * density;
        text.setTextSize(Theme.CHARGE_PLOT_TEXT_SP * density);
        text.setTextAlign(Paint.Align.LEFT);
    }

    /**
     * What to draw: the percentages (NaN where none), the light's place 0 to 1 ({@code -1}: none), the glow 0 to 1, and the two labels under the bar.
     * The bar is not drawn at all without a percentage.
     */
    void set(double nowPct, double startPct, double limitPct, float lightAt, float glowNow, String startText, String limitText) {
        now = nowPct;
        start = startPct;
        limit = limitPct;
        light = lightAt;
        glow = glowNow;
        startLabel = startText;
        limitLabel = limitText;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(View.MeasureSpec.getSize(widthSpec), Math.round(2 * pad + barH + (Theme.SPACE_XS_DP * density) + labelH));
    }

    private float xAt(double pct, float left, float right) {
        return left + (right - left) * (float) (Math.max(0, Math.min(Theme.CHARGE_PERCENT, pct)) / Theme.CHARGE_PERCENT);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (Double.isNaN(now)) {
            return;
        }
        float left = pad;
        float right = getWidth() - pad;
        float top = pad;
        float bottom = top + barH;
        if (glow > 0) {
            int steps = Theme.CHARGE_GLOW_STEPS;
            for (int k = steps; k >= 1; k--) {
                float grow = pad * k / steps;
                box.set(left - grow, top - grow, right + grow, bottom + grow);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Theme.stateOk);
                paint.setAlpha(Math.round(glow * Theme.CHARGE_GLOW_ALPHA / steps));
                c.drawRoundRect(box, radius + grow, radius + grow, paint);
            }
        }
        box.set(left, top, right, bottom);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Theme.pageBg);
        c.drawRoundRect(box, radius, radius, paint);
        float nowX = xAt(now, left, right);
        float startX = Double.isNaN(start) ? left : xAt(start, left, right);
        paint.setColor(Theme.mix(Theme.chargePct, Theme.stateOk, Math.round(glow * Theme.PERCENT)));
        box.set(left, top, nowX, bottom);
        c.drawRoundRect(box, radius, radius, paint);
        if (nowX < right - radius) {
            c.drawRect(Math.max(left, nowX - radius), top, nowX, bottom, paint);
        }
        if (light >= 0 && nowX > left) {
            float w = (nowX - left) * Theme.CHARGE_LIGHT_WIDTH_PCT / Theme.PERCENT;
            w = Math.max(w, density);
            if (sweep == null || sweepW != w) {
                int clear = Theme.CHARGE_RGB_MASK;   // white light in both themes
                int bright = clear | (Math.round(Theme.CHARGE_LIGHT_ALPHA_PCT * Theme.ALPHA_MAX / (float) Theme.PERCENT) << Theme.CHARGE_ALPHA_SHIFT);
                sweep = new LinearGradient(0, 0, w, 0, new int[] {clear, bright, clear}, null, Shader.TileMode.CLAMP);
                sweepW = w;
            }
            float travel = (nowX - left) * Theme.CHARGE_LIGHT_TRAVEL_PCT / Theme.PERCENT;
            float at = left - w + travel * light;
            c.save();
            c.clipRect(left, top, nowX, bottom);
            c.translate(at, top);
            paint.setShader(sweep);
            c.drawRect(0, 0, w, barH, paint);
            paint.setShader(null);
            c.restore();
        }
        if (startX > left) {
            paint.setColor(Theme.pageBg);
            paint.setAlpha(Math.round(Theme.CHARGE_WAS_PCT * Theme.ALPHA_MAX / (float) Theme.PERCENT));
            // one see-through shape, cut at the start mark: two would overlap and show as a lighter stripe
            c.save();
            c.clipRect(left, top, startX, bottom);
            box.set(left, top, right, bottom);
            c.drawRoundRect(box, radius, radius, paint);
            c.restore();
        }
        paint.setAlpha(Theme.ALPHA_MAX);
        if (!Double.isNaN(limit)) {
            float limitX = xAt(limit, left, right);
            paint.setColor(Theme.pageInk);
            float dash = Theme.SPACE_XS_DP * density;
            float step = dash + dash;
            for (float y = top; y < bottom; y += step) {
                c.drawRect(limitX - density, y, limitX + density, Math.min(bottom, y + dash), paint);
            }
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Theme.CARD_BORDER_DP * density);
        paint.setColor(Theme.control);
        box.set(left, top, right, bottom);
        c.drawRoundRect(box, radius, radius, paint);
        paint.setStyle(Paint.Style.FILL);
        drawLabels(c, left, right, bottom + Theme.SPACE_XS_DP * density);
    }

    /** The two labels centred under their marks; when they would touch, the start label ends before the limit label begins. */
    private void drawLabels(Canvas c, float left, float right, float topY) {
        float base = topY - text.ascent();
        text.setColor(Theme.pageMuted);
        float gap = Theme.SPACE_S_DP * density;
        float limitW = limitLabel.isEmpty() ? 0 : text.measureText(limitLabel);
        float limitX = Double.isNaN(limit) ? right : xAt(limit, left, right);
        float limitLeft = Math.max(left, Math.min(right - limitW, limitX - limitW / 2));
        if (!limitLabel.isEmpty()) {
            c.drawText(limitLabel, limitLeft, base, text);
        }
        if (!startLabel.isEmpty()) {
            float w = text.measureText(startLabel);
            float x = Double.isNaN(start) ? left : xAt(start, left, right) - w / 2;
            x = Math.max(left, Math.min(right - w, x));
            if (!limitLabel.isEmpty() && x + w + gap > limitLeft && x < limitLeft + limitW) {
                x = Math.max(left, limitLeft - gap - w);
            }
            c.drawText(startLabel, x, base, text);
        }
    }
}
