package com.zkerhub.link.app;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * The outline icons of the quick button and the rail (DECISIONS S65): the Zker Hub brand style, a 24 unit grid drawn with a
 * round-capped stroke of 1.7 units in the accent colour. Every coordinate comes from {@link Theme}; {@code size} is the
 * icon's side in pixels, so the stroke scales with it.
 */
final class Icons {
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    Icons() {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
    }

    private float prepare(int colour, float size) {
        float unit = size / Theme.BRAND_ICON_GRID;
        stroke.setColor(colour);
        stroke.setStrokeWidth(Theme.ICON_STROKE * unit);
        return unit;
    }

    /** The feature icons of the hub cards and the feature list (idea 15, 16). */
    static final int FEATURE_SIGN = 0;
    static final int FEATURE_HUD = 1;
    static final int FEATURE_READINGS = 2;
    static final int FEATURE_WATCH = 3;
    static final int FEATURE_CAMERA = 4;
    static final int FEATURE_APP = 5;
    static final int FEATURE_POWER = 6;
    static final int FEATURE_SIGNALS = 7;
    /** The Gear tones card's own glyph (U27a O5): the shifter gate with its four positions, P R N D. */
    static final int FEATURE_GEAR = 8;
    /** The Charging card and tab: a plug, two prongs over a body with its cable. */
    static final int FEATURE_PLUG = Theme.ICON_PLUG;
    /** The Blind spot card and tab: a side-mirror outline with alert waves. */
    static final int FEATURE_BSM = Theme.ICON_BSM;
    private final Path path = new Path();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** The warning triangle with its mark, filling {@code size} pixels, in the brand stroke. */
    void warning(Canvas c, float size, int colour) {
        float unit = prepare(colour, size);
        for (float[] l : Theme.ICON_WARNING_LINES) {
            c.drawLine(l[0] * unit, l[1] * unit, l[2] * unit, l[3] * unit, stroke);
        }
    }

    /** One feature icon at {@code x}, {@code y}, {@code size} pixels a side, in the brand stroke. */
    void feature(Canvas c, int kind, float x, float y, float size, int colour) {
        float unit = prepare(colour, size);
        for (float[] l : Theme.ICON_FEATURE_LINES[kind]) {
            c.drawLine(x + l[0] * unit, y + l[1] * unit, x + l[2] * unit, y + l[3] * unit, stroke);
        }
        float[] o = Theme.ICON_FEATURE_CIRCLE[kind];
        if (o.length > 0) {
            c.drawCircle(x + o[0] * unit, y + o[1] * unit, o[2] * unit, stroke);
        }
        float[] b = Theme.ICON_FEATURE_BOX[kind];
        if (b.length > 0) {
            box.set(x + b[0] * unit, y + b[1] * unit, x + (b[0] + b[2]) * unit, y + (b[1] + b[3]) * unit);
            c.drawRoundRect(box, b[4] * unit, b[4] * unit, stroke);
        }
    }

    /** One bar of the logo: the corners {@code bar} in mark units, moved to {@code x}, {@code y} and scaled by {@code scale}. */
    private void bar(Canvas c, float[] bar, float x, float y, float scale, int colour) {
        path.reset();
        for (int i = 0; i < bar.length; i += 2) {
            float px = x + bar[i] * scale;
            float py = y + bar[i + 1] * scale;
            if (i == 0) {
                path.moveTo(px, py);
            } else {
                path.lineTo(px, py);
            }
        }
        path.close();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(colour);
        c.drawPath(path, fill);
    }

    /** The app icon as vector shapes (S118, LG7): the flat tile of {@code side} pixels with the two bars, enlarged, placed on it. */
    void logo(Canvas c, float x, float y, float side) {
        float scale = side / Theme.LOGO_TILE_UNITS;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Theme.logoTile);
        c.drawRect(x, y, x + side, y + side, fill);
        bar(c, Theme.LOGO_TOP_BAR, x + Theme.LOGO_MARK_X * scale, y + Theme.LOGO_MARK_Y * scale, scale, Theme.logoTop);
        bar(c, Theme.LOGO_BOTTOM_BAR, x + Theme.LOGO_MARK_X * scale, y + Theme.LOGO_MARK_Y * scale, scale, Theme.logoBottom);
    }

    /** The bare Z of the Settings top bar (LG5): no tile, the two bars in the top bar pair, {@code height} pixels high, its top left corner at {@code x}, {@code y}. */
    void bare(Canvas c, float x, float y, float height) {
        float scale = height / Theme.LOGO_MARK_H;
        bar(c, Theme.LOGO_TOP_BAR, x, y, scale, Theme.logoBareTop);
        bar(c, Theme.LOGO_BOTTOM_BAR, x, y, scale, Theme.logoBareBottom);
    }

    /** The bare mark, no tile (S118a): both bars in the faint colour, {@code height} pixels high, its right and bottom edges at {@code right}, {@code bottom}. */
    void faint(Canvas c, float right, float bottom, float height) {
        float scale = height / Theme.LOGO_MARK_H;
        float x = right - Theme.LOGO_MARK_W * scale;
        float y = bottom - height;
        bar(c, Theme.LOGO_TOP_BAR, x, y, scale, Theme.logoFaintFill());
        bar(c, Theme.LOGO_BOTTOM_BAR, x, y, scale, Theme.logoFaintFill());
    }

    /** Three sliders: the quick settings icon. */
    void sliders(Canvas c, float x, float y, float size, int colour) {
        float unit = prepare(colour, size);
        for (float[] row : Theme.ICON_SLIDERS) {
            float ry = y + row[0] * unit;
            float kx = x + row[1] * unit;
            float r = row[2] * unit;
            c.drawLine(x + Theme.ICON_LEFT * unit, ry, kx - r, ry, stroke);
            c.drawLine(kx + r, ry, x + Theme.ICON_RIGHT * unit, ry, stroke);
            c.drawCircle(kx, ry, r, stroke);
        }
    }

    /** The power bar strip's minimize (0), close (1) and restore (2) icons: the polylines of {@link Theme#POWER_STRIP_ICONS}. */
    void strip(Canvas c, int kind, float x, float y, float size, int colour) {
        float unit = prepare(colour, size);
        for (float[] l : Theme.POWER_STRIP_ICONS[kind]) {
            c.drawLine(x + l[0] * unit, y + l[1] * unit, x + l[2] * unit, y + l[3] * unit, stroke);
        }
    }

    /** A chevron arrow of the nudge bar: {@code direction} 0 left, 1 right, 2 up, 3 down (the order of {@link Theme#ICON_ARROWS}). */
    void arrow(Canvas c, int direction, float x, float y, float size, int colour) {
        float unit = prepare(colour, size);
        float[] a = Theme.ICON_ARROWS[direction];
        for (int i = 0; i + 3 < a.length; i += 2) {
            c.drawLine(x + a[i] * unit, y + a[i + 1] * unit, x + a[i + 2] * unit, y + a[i + 3] * unit, stroke);
        }
    }

    /** A circular reset arrow on the 24 grid (centre of the position pad). */
    void reset(Canvas c, float x, float y, float size, int colour) {
        float unit = prepare(colour, size);
        float[] r = Theme.ICON_RESET_RING;
        for (int i = 0; i + 3 < r.length; i += 2) {
            c.drawLine(x + r[i] * unit, y + r[i + 1] * unit, x + r[i + 2] * unit, y + r[i + 3] * unit, stroke);
        }
        float[] h = Theme.ICON_RESET_HEAD;
        for (int i = 0; i + 3 < h.length; i += 2) {
            c.drawLine(x + h[i] * unit, y + h[i + 1] * unit, x + h[i + 2] * unit, y + h[i + 3] * unit, stroke);
        }
    }

    /** An eye with a slash through it: everything is hidden. */
    void crossedEye(Canvas c, float x, float y, float size, int colour) {
        float unit = prepare(colour, size);
        float[] e = Theme.ICON_EYE;
        c.drawOval(x + e[0] * unit, y + e[1] * unit, x + e[2] * unit, y + e[3] * unit, stroke);
        c.drawCircle(x + (e[0] + e[2]) / 2 * unit, y + (e[1] + e[3]) / 2 * unit, e[4] * unit, stroke);
        slash(c, x, y, unit);
    }

    /** A circle with a slash through it: the warning is held back (S13). */
    void crossedCircle(Canvas c, float x, float y, float size, int colour) {
        float unit = prepare(colour, size);
        c.drawCircle(x + Theme.BRAND_ICON_GRID / 2 * unit, y + Theme.BRAND_ICON_GRID / 2 * unit, (Theme.ICON_RIGHT - Theme.ICON_LEFT) / 2 * unit, stroke);
        slash(c, x, y, unit);
    }

    private void slash(Canvas c, float x, float y, float unit) {
        slash(c, x, y, unit, 1);
    }

    /** The slash drawn {@code part} of the way, 0 to 1, from its start to its end. */
    private void slash(Canvas c, float x, float y, float unit, float part) {
        float from = (Theme.ICON_LEFT + 2) * unit;
        float to = from + ((Theme.ICON_RIGHT - 2) * unit - from) * part;
        if (part > 0) {
            c.drawLine(x + from, y + from, x + to, y + to, stroke);
        }
    }

    /** The rail's small off icon for the HUD, the chime or the Visual page (S149, S161), all on one side and one stroke: see {@link #off}. */
    static final int HUD = RailOffIcons.HUD;
    static final int CHIME = RailOffIcons.CHIME;
    static final int VISUAL = RailOffIcons.VISUAL;
    private final RectF box = new RectF();

    /**
     * One off icon at {@code x}, {@code y}, {@code size} pixels a side: its glyph at {@code fade} opacity on a halo (the icon has no
     * background, so it brings its own contrast, as the toggle does), the slash drawn {@code slash} of the way and the sleeping Z's
     * risen {@code zzz} of the way, 0 to 1 each. The stroke is the brand stroke at this size, the same for every icon (S161b O2).
     */
    void off(Canvas c, int icon, float x, float y, float size, int ink, int halo, float fade, float slash, float zzz) {
        float unit = prepare(ink, size);
        float line = Theme.ICON_STROKE * unit;
        for (int pass = 0; pass < 2; pass++) {
            stroke.setColor(pass == 0 ? halo : ink);
            stroke.setAlpha((int) (Theme.ALPHA_MAX * fade));
            stroke.setStrokeWidth(pass == 0 ? line * Theme.RAIL_CHEVRON_HALO_DP / Theme.RAIL_CHEVRON_STROKE_DP : line);
            glyph(c, icon, x, y, size, unit, line);
            slash(c, x, y, unit, slash);
            zzz(c, x, y, unit, zzz, fade);
        }
    }

    private void glyph(Canvas c, int icon, float x, float y, float size, float unit, float line) {
        if (icon == HUD) {
            float[] h = Theme.ICON_HUD;
            box.set(x + h[0] * unit, y + h[1] * unit, x + (h[0] + h[2]) * unit, y + (h[1] + h[3]) * unit);
            c.drawRoundRect(box, h[4] * unit, h[4] * unit, stroke);
        } else if (icon == CHIME) {
            for (float[] n : Theme.ICON_NOTE) {
                c.drawLine(x + n[0] * unit, y + n[1] * unit, x + n[2] * unit, y + n[3] * unit, stroke);
            }
            for (float[] n : Theme.ICON_NOTE_HEADS) {
                c.drawCircle(x + n[0] * unit, y + n[1] * unit, n[2] * unit, stroke);
            }
        } else {
            NavGlyph.draw(c, stroke, box, NavGlyph.visual(size, size / Theme.ICON_GRID, size / 2, line), x, y);
        }
    }

    /** The settings glyph (a ring, a hub and eight teeth) at {@code x}, {@code y}, {@code size} pixels a side, in the brand stroke at this size. */
    void gear(Canvas c, float x, float y, float size, int ink) {
        float unit = prepare(ink, size);
        for (float[] o : Theme.ICON_GEAR_CIRCLES) {
            c.drawCircle(x + o[0] * unit, y + o[1] * unit, o[2] * unit, stroke);
        }
        for (float[] t : Theme.ICON_GEAR_TEETH) {
            c.drawLine(x + t[0] * unit, y + t[1] * unit, x + t[2] * unit, y + t[3] * unit, stroke);
        }
    }

    /** Three Z's, each a little larger and higher than the last, rising in one after the other as {@code part} goes from 0 to 1. */
    private void zzz(Canvas c, float x, float y, float unit, float part, float fade) {
        int count = Theme.ICON_Z.length;
        for (int i = 0; i < count; i++) {
            float in = Math.max(0, Math.min(1, part * count - i));
            if (in <= 0) {
                continue;
            }
            float[] z = Theme.ICON_Z[i];
            float left = x + z[0] * unit;
            float top = y + (z[1] + Theme.ICON_Z_RISE * (1 - in)) * unit;
            float side = z[2] * unit;
            stroke.setAlpha((int) (Theme.ALPHA_MAX * fade * in));
            c.drawLine(left, top, left + side, top, stroke);
            c.drawLine(left + side, top, left, top + side, stroke);
            c.drawLine(left, top + side, left + side, top + side, stroke);
        }
    }
}
