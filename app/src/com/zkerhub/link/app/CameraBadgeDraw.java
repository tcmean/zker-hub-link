package com.zkerhub.link.app;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/**
 * Draws all 7 approved speed-camera visual looks on the centre-screen rail and on the HUD (A6 P4 + Phase 2, S126i, S126j):
 * Icon & distance (0), Icon only (1), Distance bar (2), Badge on sign (3), Camera ring (4), Banner (5), Edge glow (6).
 * Uses only {@link Theme} tokens and allowlisted Canvas primitives.
 */
final class CameraBadgeDraw {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final RectF barBox = new RectF();
    private final RectF iconBox = new RectF();
    private final boolean animate;
    private final HudFade fade;
    private CameraState heldCam;
    private float alpha = 1f;
    private long lastCamId;
    private int lastDistM = -1;
    private String prevDistText = "";
    private long rollStartMs;
    private boolean rollDown = true;

    CameraBadgeDraw() {
        this(true);
    }

    CameraBadgeDraw(boolean animate) {
        this.animate = animate;
        this.fade = new HudFade(false, Theme.SIGN_FADE_IN_MS);
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setTextAlign(Paint.Align.LEFT);
    }

    /** True while the camera distance number is mid-roll or the alert is fading in/out. */
    boolean rolling() {
        long now = Anim.now();
        return fade.active(now) || (!prevDistText.isEmpty() && now - rollStartMs < Theme.CAM_DIST_ROLL_MS);
    }

    private CameraState stepFade(CameraState cam, boolean visible) {
        long now = Anim.now();
        fade.set(visible, now, animate);
        if (visible) {
            heldCam = cam;
        }
        alpha = fade.value(now);
        if (alpha <= 0f) {
            if (!visible) {
                heldCam = null;
            }
            return null;
        }
        return visible ? cam : heldCam;
    }

    private void tint(Paint p, int color) {
        p.setColor(color);
        if (alpha < 1f) {
            p.setAlpha(Math.round(((color >>> Theme.SIGNAL_ALPHA_SHIFT) & Theme.ALPHA_MAX) * alpha));
        }
    }

    private void syncRoll(CameraState cam) {
        if (cam == null || !cam.active || cam.muted) {
            lastCamId = 0;
            lastDistM = -1;
            prevDistText = "";
            return;
        }
        if (cam.id != lastCamId) {
            lastCamId = cam.id;
            lastDistM = cam.shownM;
            prevDistText = "";
            return;
        }
        if (cam.shownM != lastDistM && lastDistM >= 0) {
            prevDistText = lastDistM + " m";
            rollDown = cam.shownM < lastDistM;
            rollStartMs = Anim.now();
            lastDistM = cam.shownM;
        }
    }

    /** Draws the countdown distance rolling only the digits that changed vertically while keeping unchanged digits and " m" stationary (no grow). */
    private void drawDistance(Canvas c, CameraState cam, String label, float x, float base, float clipTop, float clipBottom) {
        if (cam.muted || prevDistText.isEmpty() || !label.endsWith(" m")) {
            c.drawText(label, x, base, text);
            return;
        }
        long elapsed = Anim.now() - rollStartMs;
        if (elapsed < 0 || elapsed >= Theme.CAM_DIST_ROLL_MS) {
            prevDistText = "";
            c.drawText(label, x, base, text);
            return;
        }
        String nextNum = label.substring(0, label.length() - 2);
        String prevNum = prevDistText.endsWith(" m") ? prevDistText.substring(0, prevDistText.length() - 2) : prevDistText;
        float numW = text.measureText(nextNum);
        float e = (float) Ease.bezier(elapsed / (float) Theme.CAM_DIST_ROLL_MS);
        float travel = clipBottom - clipTop;
        float dir = rollDown ? 1f : -1f;
        int nextLen = nextNum.length();
        int prevLen = prevNum.length();
        c.save();
        c.clipRect(box.left, clipTop, box.right, clipBottom);
        if (prevLen > nextLen) {
            String dropped = prevNum.substring(0, prevLen - nextLen);
            c.drawText(dropped, x - text.measureText(dropped), base + dir * e * travel, text);
        }
        for (int i = 0; i < nextLen; i++) {
            float dx = i == 0 ? x : x + text.measureText(nextNum, 0, i);
            int pi = i + prevLen - nextLen;
            char nc = nextNum.charAt(i);
            if (pi >= 0 && pi < prevLen && prevNum.charAt(pi) == nc) {
                c.drawText(nextNum, i, i + 1, dx, base, text);
            } else {
                if (pi >= 0 && pi < prevLen) {
                    c.drawText(prevNum, pi, pi + 1, dx, base + dir * e * travel, text);
                }
                c.drawText(nextNum, i, i + 1, dx, base + dir * (e - 1f) * travel, text);
            }
        }
        c.restore();
        c.drawText(" m", x + numW, base, text);
    }

    /**
     * Draws the chosen camera look on the centre-screen rail head centred at {@code (cx, cy)} with box side {@code signBox},
     * and stores the clickable mute/unmute bounds into {@code outRect} (left, top, right, bottom).
     */
    void drawScreen(Canvas c, CameraState cam, float cx, float cy, float signBox, float density, float scale, float[] outRect) {
        syncRoll(cam);
        boolean on = cam != null && cam.active;
        if (!on) {
            clear(outRect);
        }
        cam = stepFade(cam, on);
        if (cam == null) {
            return;
        }
        float[] hitRect = on ? outRect : null;
        float unit = density * scale;
        float bottomY = cy + signBox / 2f;
        boolean warn = cam.over && cam.warnVisual && !cam.muted;
        int accent = cam.muted ? Theme.CAM_MUTED_INK : warn ? Theme.CAM_WARN_RED : Theme.CAM_AMBER;

        if (cam.look == Theme.CAM_LOOK_RING || cam.look == Theme.CAM_LOOK_EDGE_GLOW) {
            // Outer camera-coloured ring or soft halo around the speed limit sign
            float r = signBox * Theme.CAM_RING_SIGN_SHARE + Theme.CAM_RING_PAD_DP * unit;
            if (cam.look == Theme.CAM_LOOK_EDGE_GLOW) {
                tint(stroke, warn ? Theme.CAM_EDGE_WARN_BG : Theme.CAM_RING_HALO);
                stroke.setStrokeWidth(Theme.CAM_RING_HALO_STROKE_DP * unit);
                c.drawCircle(cx, cy, r, stroke);
            }
            tint(stroke, accent);
            stroke.setStrokeWidth(Theme.CAM_RING_STROKE_DP * unit);
            c.drawCircle(cx, cy, r, stroke);
        }

        if (cam.look == Theme.CAM_LOOK_BADGE_SIGN) {
            // Circular camera badge on the top-right corner of the sign + compact distance pill at bottom
            float badgeSz = Theme.CAM_SIGN_BADGE_DP * unit;
            float bx = cx + signBox * Theme.CAM_BADGE_SIGN_OFFSET;
            float by = cy - signBox * Theme.CAM_BADGE_SIGN_OFFSET;
            tint(fill, cam.muted ? Theme.CAM_PILL_MUTED_BG : warn ? Theme.CAM_PILL_WARN_BG : Theme.CAM_PILL_BG);
            c.drawCircle(bx, by, badgeSz / 2f, fill);
            tint(stroke, accent);
            stroke.setStrokeWidth(Theme.CAM_BADGE_BORDER_DP * unit);
            c.drawCircle(bx, by, badgeSz / 2f, stroke);
            float iconSz = badgeSz * Theme.CAM_MOBILE_LEG_TOP;
            drawGlyph(c, cam, bx - iconSz / 2f, by - iconSz / 2f, iconSz, cam.muted ? Theme.CAM_MUTED_INK : Theme.CAM_INFO_INK, warn);
            drawScreenPill(c, cam, cx, bottomY, unit, false, true, false, hitRect);
            return;
        }

        if (cam.look == Theme.CAM_LOOK_BANNER) {
            drawScreenBanner(c, cam, cx, bottomY, unit, warn, accent, hitRect);
            return;
        }

        boolean showText = cam.look != Theme.CAM_LOOK_ICON_ONLY;
        boolean showBar = cam.look == Theme.CAM_LOOK_DIST_BAR && !cam.muted;
        drawScreenPill(c, cam, cx, bottomY, unit, true, showText, showBar, hitRect);
    }

    private void drawScreenPill(Canvas c, CameraState cam, float cx, float bottomY, float unit,
            boolean showIcon, boolean showText, boolean showBar, float[] outRect) {
        float h = Theme.CAM_BADGE_H_DP * unit;
        float barExtra = showBar ? (Theme.CAM_BAR_GAP_DP + Theme.CAM_BAR_H_DP) * unit : 0f;
        float totalH = h + barExtra;
        float padX = Theme.CAM_BADGE_PAD_X_DP * unit;
        float iconSz = Theme.CAM_BADGE_ICON_DP * unit;
        float gap = iconSz * Theme.CAM_BADGE_GAP_SHARE;
        float textPx = Theme.CAM_BADGE_TEXT_DP * unit;
        float radius = Theme.CAM_BADGE_RADIUS_DP * unit;
        String label = cam.muted ? "Muted" : cam.distanceText();
        float textW = 0f;
        if (showText) {
            text.setTextSize(textPx);
            textW = text.measureText(label);
        }
        float innerW = (showIcon ? iconSz : 0f) + (showIcon && showText ? gap : 0f) + textW;
        float w = padX * 2 + innerW;
        float left = cx - w / 2f;
        float top = bottomY - totalH;
        box.set(left, top, left + w, bottomY);
        setRect(outRect, box);
        boolean warn = cam.over && cam.warnVisual && !cam.muted;
        int bg = cam.muted ? Theme.CAM_PILL_MUTED_BG : warn ? Theme.CAM_PILL_WARN_BG : Theme.CAM_PILL_BG;
        int ink = cam.muted ? Theme.CAM_MUTED_INK : Theme.CAM_INFO_INK;
        tint(fill, bg);
        c.drawRoundRect(box, radius, radius, fill);
        tint(stroke, warn ? Theme.CAM_WARN_RED : ink);
        stroke.setStrokeWidth(Theme.CAM_BADGE_BORDER_DP * unit);
        c.drawRoundRect(box, radius, radius, stroke);
        float x = left + padX;
        if (showIcon) {
            float iconY = top + (h - iconSz) / 2f;
            drawGlyph(c, cam, x, iconY, iconSz, ink, warn);
            x += iconSz + gap;
        }
        if (showText) {
            tint(text, ink);
            float base = top + h / 2f - (text.ascent() + text.descent()) / 2f;
            drawDistance(c, cam, label, x, base, top, top + h);
        }
        if (showBar) {
            float barH = Theme.CAM_BAR_H_DP * unit;
            float barTop = bottomY - Theme.CAM_BAR_GAP_DP * unit - barH;
            float barLeft = left + padX;
            float barW = w - padX * 2;
            barBox.set(barLeft, barTop, barLeft + barW, barTop + barH);
            tint(fill, Theme.CAM_BAR_TRACK);
            c.drawRoundRect(barBox, barH / 2f, barH / 2f, fill);
            barBox.set(barLeft, barTop, barLeft + barW * cam.progress(), barTop + barH);
            tint(fill, warn ? Theme.CAM_WARN_RED : Theme.CAM_AMBER);
            c.drawRoundRect(barBox, barH / 2f, barH / 2f, fill);
        }
    }

    private void drawScreenBanner(Canvas c, CameraState cam, float cx, float bottomY, float unit,
            boolean warn, int accent, float[] outRect) {
        float h = Theme.CAM_BANNER_H_DP * unit;
        float padX = Theme.CAM_BADGE_PAD_X_DP * unit;
        float iconSz = Theme.CAM_BADGE_ICON_DP * unit;
        float gap = iconSz * Theme.CAM_BADGE_GAP_SHARE;
        float textPx = Theme.CAM_BADGE_TEXT_DP * unit;
        float subPx = textPx * Theme.CAM_BANNER_SUB_SCALE;
        String topLine = cam.muted ? "Muted" : cam.typeLabel();
        String botLine = cam.muted ? "Tap to unmute" : cam.distanceText();
        text.setTextSize(textPx);
        float w1 = text.measureText(topLine);
        text.setTextSize(subPx);
        float w2 = text.measureText(botLine);
        float w = padX * 2 + iconSz + gap + Math.max(w1, w2);
        float left = cx - w / 2f;
        float top = bottomY - h;
        box.set(left, top, left + w, bottomY);
        setRect(outRect, box);
        int bg = cam.muted ? Theme.CAM_PILL_MUTED_BG : warn ? Theme.CAM_PILL_WARN_BG : Theme.CAM_PILL_BG;
        int ink = cam.muted ? Theme.CAM_MUTED_INK : Theme.CAM_INFO_INK;
        float radius = Theme.CAM_BADGE_RADIUS_DP * unit;
        tint(fill, bg);
        c.drawRoundRect(box, radius, radius, fill);
        tint(stroke, accent);
        stroke.setStrokeWidth(Theme.CAM_BADGE_BORDER_DP * unit);
        c.drawRoundRect(box, radius, radius, stroke);
        float iconX = left + padX;
        float iconY = top + (h - iconSz) / 2f;
        drawGlyph(c, cam, iconX, iconY, iconSz, ink, warn);
        float tx = iconX + iconSz + gap;
        tint(text, ink);
        text.setTextSize(textPx);
        c.drawText(topLine, tx, top + h * Theme.CAM_RING_SIGN_SHARE, text);
        text.setTextSize(subPx);
        c.drawText(botLine, tx, bottomY - Theme.CAM_BAR_GAP_DP * unit - (cam.muted ? 0f : Theme.CAM_BAR_H_DP * unit), text);
        if (!cam.muted) {
            float barH = Theme.CAM_BAR_H_DP * unit;
            float barTop = bottomY - barH;
            barBox.set(left + radius / 2f, barTop, left + w - radius / 2f, bottomY);
            tint(fill, Theme.CAM_BAR_TRACK);
            c.drawRoundRect(barBox, barH / 2f, barH / 2f, fill);
            float barW = barBox.right - barBox.left;
            barBox.right = barBox.left + barW * cam.progress();
            tint(fill, accent);
            c.drawRoundRect(barBox, barH / 2f, barH / 2f, fill);
        }
    }

    /**
     * Draws the night-mode camera alert on the HUD for all 7 looks, clamped inside the HUD visible {@code area}
     * and the view's own bounds ({@code viewW} x {@code viewH}).
     */
    void drawHud(Canvas c, CameraState cam, float signLeft, float signTop, float signBoxPx, int[] area, int viewW, int viewH) {
        syncRoll(cam);
        boolean on = true;
        if (cam == null || !cam.onHud()) {
            on = false;
        }
        cam = stepFade(cam, on);
        if (cam == null) {
            return;
        }
        boolean warn = cam.over && cam.warnVisual;
        int ink = warn ? Theme.CAM_HUD_WARN_INK : Theme.CAM_HUD_INFO_INK;
        int accent = warn ? Theme.CAM_WARN_RED : Theme.CAM_AMBER;

        if (cam.look == Theme.CAM_LOOK_EDGE_GLOW && area != null && area.length >= 4 && viewW > signBoxPx + Theme.CAM_HUD_EDGE_W_PX) {
            tint(fill, warn ? Theme.CAM_EDGE_WARN_BG : Theme.CAM_EDGE_INFO_BG);
            float ew = Theme.CAM_HUD_EDGE_W_PX;
            c.drawRect(area[0], area[1], area[0] + ew, area[1] + area[3], fill);
            c.drawRect(area[0] + area[2] - ew, area[1], area[0] + area[2], area[1] + area[3], fill);
        }

        if (cam.look == Theme.CAM_LOOK_RING) {
            float cx = signLeft + signBoxPx / 2f;
            float cy = signTop + signBoxPx / 2f;
            tint(stroke, accent);
            stroke.setStrokeWidth(Theme.CAM_HUD_RING_STROKE_PX);
            c.drawCircle(cx, cy, signBoxPx * Theme.CAM_RING_SIGN_SHARE, stroke);
        }

        if (cam.look == Theme.CAM_LOOK_BANNER && area != null && area.length >= 4 && viewW > signBoxPx + Theme.CAM_HUD_BANNER_W_PX / 2f) {
            drawHudBanner(c, cam, area, warn, ink, accent);
            return;
        }

        if (cam.look == Theme.CAM_LOOK_BADGE_SIGN) {
            float cx = signLeft + signBoxPx / 2f;
            float cy = signTop + signBoxPx / 2f;
            float bx = cx + signBoxPx * Theme.CAM_BADGE_SIGN_OFFSET;
            float by = cy - signBoxPx * Theme.CAM_BADGE_SIGN_OFFSET;
            float r = Theme.CAM_HUD_ICON_PX;
            tint(fill, warn ? Theme.CAM_HUD_WARN_BG : Theme.CAM_HUD_INFO_BG);
            c.drawCircle(bx, by, r, fill);
            tint(stroke, ink);
            stroke.setStrokeWidth(Theme.CAM_HUD_STROKE_PX);
            c.drawCircle(bx, by, r, stroke);
            drawGlyph(c, cam, bx - Theme.CAM_HUD_ICON_PX / 2f, by - Theme.CAM_HUD_ICON_PX / 2f, Theme.CAM_HUD_ICON_PX, ink, warn);
            if (!cam.hudDist) {
                return;
            }
        }

        boolean showText = cam.hudDist && cam.look != Theme.CAM_LOOK_ICON_ONLY;
        boolean showBar = cam.look == Theme.CAM_LOOK_DIST_BAR;
        float h = Theme.CAM_HUD_H_PX + (showBar ? Theme.CAM_HUD_BAR_H_PX + Theme.CAM_HUD_GAP_PX / 2f : 0f);
        float padX = Theme.CAM_HUD_PAD_X_PX;
        float iconSz = Theme.CAM_HUD_ICON_PX;
        float gap = iconSz * Theme.CAM_BADGE_GAP_SHARE;
        String label = showText ? cam.distanceText() : "";
        float textW = 0f;
        if (showText) {
            text.setTextSize(Theme.CAM_HUD_TEXT_PX);
            textW = text.measureText(label);
        }
        float w = padX * 2 + iconSz + (showText ? gap + textW : 0f);
        float cx = signLeft + signBoxPx / 2f;
        float left = cx - w / 2f;
        float top = signTop + signBoxPx + Theme.CAM_HUD_GAP_PX;
        if (viewH > 0 && top + h > viewH) {
            top = Math.max(0, Math.min(viewH - h, signTop + signBoxPx - h));
            left = Math.max(0, Math.min(viewW - w, left));
        } else if (area != null && area.length >= 4) {
            float minX = area[0];
            float minY = area[1];
            float maxX = area[0] + area[2];
            float maxY = area[1] + area[3];
            if (top + h > maxY) {
                top = signTop - Theme.CAM_HUD_GAP_PX - h;
            }
            left = Math.max(minX, Math.min(maxX - w, left));
            top = Math.max(minY, Math.min(maxY - h, top));
        }
        box.set(left, top, left + w, top + h);
        tint(fill, warn ? Theme.CAM_HUD_WARN_BG : Theme.CAM_HUD_INFO_BG);
        c.drawRoundRect(box, Theme.CAM_HUD_RADIUS_PX, Theme.CAM_HUD_RADIUS_PX, fill);
        tint(stroke, ink);
        stroke.setStrokeWidth(Theme.CAM_HUD_STROKE_PX);
        c.drawRoundRect(box, Theme.CAM_HUD_RADIUS_PX, Theme.CAM_HUD_RADIUS_PX, stroke);
        float iconX = left + padX;
        float iconY = top + (Theme.CAM_HUD_H_PX - iconSz) / 2f;
        drawGlyph(c, cam, iconX, iconY, iconSz, ink, warn);
        if (showText) {
            tint(text, ink);
            float base = top + Theme.CAM_HUD_H_PX / 2f - (text.ascent() + text.descent()) / 2f;
            drawDistance(c, cam, label, iconX + iconSz + gap, base, top, top + Theme.CAM_HUD_H_PX);
        }
        if (showBar) {
            float barTop = top + Theme.CAM_HUD_H_PX;
            float barLeft = left + padX;
            float barW = w - padX * 2;
            float barH = Theme.CAM_HUD_BAR_H_PX;
            barBox.set(barLeft, barTop, barLeft + barW, barTop + barH);
            tint(fill, Theme.CAM_BAR_TRACK);
            c.drawRoundRect(barBox, barH / 2f, barH / 2f, fill);
            barBox.right = barLeft + barW * cam.progress();
            tint(fill, accent);
            c.drawRoundRect(barBox, barH / 2f, barH / 2f, fill);
        }
    }

    private void drawHudBanner(Canvas c, CameraState cam, int[] area, boolean warn, int ink, int accent) {
        float w = Math.min(Theme.CAM_HUD_BANNER_W_PX, area[2]);
        float h = Theme.CAM_HUD_BANNER_H_PX;
        float left = area[0] + (area[2] - w) * (cam.hudBannerX / (float) Theme.PERCENT);
        float top = area[1] + (area[3] - h) * (cam.hudBannerY / (float) Theme.PERCENT);
        left = Math.max(area[0], Math.min(area[0] + area[2] - w, left));
        top = Math.max(area[1], Math.min(area[1] + area[3] - h, top));
        box.set(left, top, left + w, top + h);
        tint(fill, warn ? Theme.CAM_HUD_WARN_BG : Theme.CAM_HUD_INFO_BG);
        c.drawRoundRect(box, Theme.CAM_HUD_RADIUS_PX, Theme.CAM_HUD_RADIUS_PX, fill);
        tint(stroke, accent);
        stroke.setStrokeWidth(Theme.CAM_HUD_STROKE_PX);
        c.drawRoundRect(box, Theme.CAM_HUD_RADIUS_PX, Theme.CAM_HUD_RADIUS_PX, stroke);
        float padX = Theme.CAM_HUD_PAD_X_PX;
        float iconSz = Theme.CAM_HUD_ICON_PX;
        float iconX = left + padX;
        float iconY = top + (h - Theme.CAM_HUD_BAR_H_PX - iconSz) / 2f;
        drawGlyph(c, cam, iconX, iconY, iconSz, ink, warn);
        String line = cam.hudDist ? cam.typeLabel() + " · " + cam.distanceText() : cam.typeLabel();
        tint(text, ink);
        text.setTextSize(Theme.CAM_HUD_TEXT_PX);
        float tx = iconX + iconSz + padX;
        float base = top + (h - Theme.CAM_HUD_BAR_H_PX) / 2f - (text.ascent() + text.descent()) / 2f;
        c.drawText(line, tx, base, text);
        float barTop = top + h - Theme.CAM_HUD_BAR_H_PX - Theme.CAM_HUD_STROKE_PX;
        float barLeft = left + padX;
        float barW = w - padX * 2;
        barBox.set(barLeft, barTop, barLeft + barW, barTop + Theme.CAM_HUD_BAR_H_PX);
        tint(fill, Theme.CAM_BAR_TRACK);
        c.drawRoundRect(barBox, Theme.CAM_HUD_BAR_H_PX / 2f, Theme.CAM_HUD_BAR_H_PX / 2f, fill);
        barBox.right = barLeft + barW * cam.progress();
        tint(fill, accent);
        c.drawRoundRect(barBox, Theme.CAM_HUD_BAR_H_PX / 2f, Theme.CAM_HUD_BAR_H_PX / 2f, fill);
    }

    /** Draws the camera glyph for Fixed, Red-light, Mobile or My camera, plus a diagonal mute slash when muted. */
    private void drawGlyph(Canvas c, CameraState cam, float x, float y, float sz, int ink, boolean warn) {
        float sw = Math.max(1f, sz * Theme.CAM_ICON_STROKE_SHARE);
        tint(stroke, ink);
        stroke.setStrokeWidth(sw);
        tint(fill, ink);
        if (cam.redLight) {
            float halfW = sz * Theme.CAM_USER_PIN_SCALE;
            float cx = x + sz / 2f;
            iconBox.set(cx - halfW, y + sw, cx + halfW, y + sz - sw);
            c.drawRoundRect(iconBox, sz * Theme.CAM_ICON_CORNER_SHARE, sz * Theme.CAM_ICON_CORNER_SHARE, stroke);
            float r = sz * Theme.CAM_RED_LIGHT_RADIUS;
            tint(fill, cam.muted ? Theme.CAM_MUTED_INK : Theme.CAM_WARN_RED);
            c.drawCircle(cx, y + sz * Theme.CAM_USER_PIN_SCALE, r, fill);
            tint(fill, cam.muted ? Theme.CAM_MUTED_INK : Theme.CAM_AMBER);
            c.drawCircle(cx, y + sz / 2f, r, fill);
            tint(fill, ink);
            c.drawCircle(cx, y + sz - sz * Theme.CAM_USER_PIN_SCALE, r, fill);
        } else if (!cam.user && cam.type == CameraFile.TYPE_MOBILE) {
            float top = y + sw;
            float bodyBot = y + sz * Theme.CAM_MOBILE_LEG_TOP;
            iconBox.set(x + sw, top, x + sz - sw, bodyBot);
            float cr = sz * Theme.CAM_ICON_CORNER_SHARE;
            c.drawRoundRect(iconBox, cr, cr, stroke);
            float cx = x + sz / 2f;
            c.drawCircle(cx, (top + bodyBot) / 2f, sz * Theme.CAM_RED_LIGHT_RADIUS, stroke);
            float legY = y + sz - sw;
            float spread = sz * Theme.CAM_MOBILE_LEG_SPREAD;
            c.drawLine(cx, bodyBot, cx - spread, legY, stroke);
            c.drawLine(cx, bodyBot, cx + spread, legY, stroke);
            c.drawLine(cx, bodyBot, cx, legY, stroke);
        } else {
            float bodyTop = y + sz * Theme.CAM_ICON_LENS_SHARE;
            float bodyBot = y + sz - sw;
            iconBox.set(x + sw, bodyTop, x + sz - sw, bodyBot);
            float cr = sz * Theme.CAM_ICON_CORNER_SHARE;
            c.drawRoundRect(iconBox, cr, cr, stroke);
            float cx = x + sz / 2f;
            float cy = (bodyTop + bodyBot) / 2f;
            c.drawCircle(cx, cy, sz * Theme.CAM_ICON_LENS_SHARE, stroke);
            if (cam.user) {
                tint(fill, warn ? Theme.CAM_WARN_RED : Theme.CAM_AMBER);
                c.drawCircle(cx, y + sz * Theme.CAM_ICON_DOT_SHARE + sw, sz * Theme.CAM_RED_LIGHT_RADIUS, fill);
            } else {
                float capW = sz * Theme.CAM_ICON_LENS_SHARE;
                c.drawLine(cx - capW, bodyTop, cx + capW, bodyTop - sw, stroke);
                tint(fill, warn ? Theme.CAM_WARN_RED : ink);
                c.drawCircle(x + sz - sz * Theme.CAM_ICON_LENS_SHARE, bodyTop + sz * Theme.CAM_ICON_CORNER_SHARE,
                        sz * Theme.CAM_ICON_DOT_SHARE, fill);
            }
        }
        if (cam.muted) {
            float pad = sz * Theme.CAM_MUTE_SLASH_PAD;
            tint(stroke, Theme.CAM_MUTED_INK);
            stroke.setStrokeWidth(sw);
            c.drawLine(x + pad, y + sz - pad, x + sz - pad, y + pad, stroke);
        }
    }

    private static void setRect(float[] outRect, RectF r) {
        if (outRect != null && outRect.length >= 4) {
            outRect[0] = r.left;
            outRect[1] = r.top;
            outRect[2] = r.right;
            outRect[3] = r.bottom;
        }
    }

    static boolean hit(float[] rect, float x, float y) {
        return rect != null && rect.length >= 4 && rect[2] > rect[0] && rect[3] > rect[1]
                && x >= rect[0] && x <= rect[2] && y >= rect[1] && y <= rect[3];
    }

    static void clear(float[] rect) {
        if (rect != null && rect.length >= 4) {
            rect[0] = 0;
            rect[1] = 0;
            rect[2] = 0;
            rect[3] = 0;
        }
    }
}
