package com.zkerhub.link.app;

import java.util.Map;

/**
 * Blind-spot monitoring alert state, decoding, settings and edge-glow animation math for the HUD (hud-bsm). Pure Java, zero Android imports.
 *
 * <p>Each side (left / right) is independent with three states:
 * <ul>
 *   <li>{@link #OFF}: mirror blind-spot light is off or unreadable — draws nothing, runs no animation frames.</li>
 *   <li>{@link #LIT}: mirror blind-spot light is steadily lit — calm sinusoidal orange pulse along that HUD edge.</li>
 *   <li>{@link #BLINK}: mirror blind-spot light is blinking — fast orange blink along that HUD edge.</li>
 * </ul>
 * Supports both a 3-state car value (0 off, 1 steady, >= 2 blinking) and a 2-state value (0 off, 1 lit) that escalates to
 * {@link #BLINK} when the driver indicates toward that side (hazards excluded).</p>
 */
final class HudBsm {
    static final int OFF = 0;
    static final int LIT = 1;
    static final int BLINK = 2;
    static final int LEFT = 0;
    static final int RIGHT = 1;
    /** Look choices: 0 glow and solid bar, 1 glow only, 2 solid bar only. */
    static final int STYLE_BOTH = 0;
    static final int STYLE_GLOW = 1;
    static final int STYLE_BAR = 2;

    /** Immutable snapshot of all stored blind-spot HUD settings, clamped to valid ranges. */
    static final class Config {
        static final Config DEFAULT = new Config(true, STYLE_BOTH, Theme.BSM_THICK_DEF, Theme.BSM_STRENGTH_DEF,
                Theme.BSM_REACH_DEF, Theme.BSM_LEN_DEF, Theme.ITEM_OPACITY_DEFAULT,
                (int) Theme.BSM_PULSE_PERIOD_MS, (int) Theme.BSM_BLINK_HALF_MS);

        final boolean on;
        final int style;
        final int thickPx;
        final int strengthPct;
        final int reachPct;
        final int lengthPct;
        final int opacityPct;
        final int pulseMs;
        final int blinkMs;

        Config(boolean on, int style, int thickPx, int strengthPct, int reachPct, int lengthPct,
                int opacityPct, int pulseMs, int blinkMs) {
            this.on = on;
            this.style = clamp(style, STYLE_BOTH, STYLE_BAR);
            this.thickPx = clamp(thickPx, Theme.BSM_THICK_MIN, Theme.BSM_THICK_MAX);
            this.strengthPct = clamp(strengthPct, Theme.BSM_STRENGTH_MIN, Theme.BSM_STRENGTH_MAX);
            this.reachPct = clamp(reachPct, Theme.BSM_REACH_MIN, Theme.BSM_REACH_MAX);
            this.lengthPct = clamp(lengthPct, Theme.BSM_LEN_MIN, Theme.BSM_LEN_MAX);
            this.opacityPct = clamp(opacityPct, Theme.ITEM_OPACITY_MIN, Theme.ITEM_OPACITY_MAX);
            this.pulseMs = clamp(pulseMs, (int) Theme.BSM_PULSE_MIN_MS, (int) Theme.BSM_PULSE_MAX_MS);
            this.blinkMs = clamp(blinkMs, (int) Theme.BSM_BLINK_MIN_MS, (int) Theme.BSM_BLINK_MAX_MS);
        }

        Config withOn(boolean enabled) {
            return enabled == on ? this : new Config(enabled, style, thickPx, strengthPct, reachPct, lengthPct, opacityPct, pulseMs, blinkMs);
        }

        boolean same(Config o) {
            return o != null && on == o.on && style == o.style && thickPx == o.thickPx && strengthPct == o.strengthPct
                    && reachPct == o.reachPct && lengthPct == o.lengthPct && opacityPct == o.opacityPct
                    && pulseMs == o.pulseMs && blinkMs == o.blinkMs;
        }
    }

    private HudBsm() {
    }

    private static int clamp(int v, int low, int high) {
        return Math.max(low, Math.min(high, v));
    }

    static boolean on(Map<String, ?> m) {
        return SettingsCodec.bool(m, SettingsCodec.HUD_BSM, true);
    }

    static int style(Map<String, ?> m) {
        return clamp(SettingsCodec.integer(m, SettingsCodec.HUD_BSM_STYLE, STYLE_BOTH), STYLE_BOTH, STYLE_BAR);
    }

    static boolean hasGlow(int style) {
        return style != STYLE_BAR;
    }

    static boolean hasBar(int style) {
        return style != STYLE_GLOW;
    }

    static int thick(Map<String, ?> m) {
        return clamp(SettingsCodec.integer(m, SettingsCodec.HUD_BSM_THICK, Theme.BSM_THICK_DEF),
                Theme.BSM_THICK_MIN, Theme.BSM_THICK_MAX);
    }

    static int barPx(int style) {
        return barPx(style, Theme.BSM_THICK_DEF);
    }

    static int barPx(int style, int thickPx) {
        return style == STYLE_GLOW ? 0 : clamp(thickPx, Theme.BSM_THICK_MIN, Theme.BSM_THICK_MAX);
    }

    static int strength(Map<String, ?> m) {
        return clamp(SettingsCodec.integer(m, SettingsCodec.HUD_BSM_STRENGTH, Theme.BSM_STRENGTH_DEF),
                Theme.BSM_STRENGTH_MIN, Theme.BSM_STRENGTH_MAX);
    }

    static int reach(Map<String, ?> m) {
        return clamp(SettingsCodec.integer(m, SettingsCodec.HUD_BSM_REACH, Theme.BSM_REACH_DEF),
                Theme.BSM_REACH_MIN, Theme.BSM_REACH_MAX);
    }

    static int length(Map<String, ?> m) {
        return clamp(SettingsCodec.integer(m, SettingsCodec.HUD_BSM_LENGTH, Theme.BSM_LEN_DEF),
                Theme.BSM_LEN_MIN, Theme.BSM_LEN_MAX);
    }

    static int opacity(Map<String, ?> m) {
        return SettingsCodec.itemOpacity(m, SettingsCodec.HUD_BSM_OPACITY);
    }

    static int pulseMs(Map<String, ?> m) {
        return clamp(SettingsCodec.integer(m, SettingsCodec.HUD_BSM_PULSE_MS, (int) Theme.BSM_PULSE_PERIOD_MS),
                (int) Theme.BSM_PULSE_MIN_MS, (int) Theme.BSM_PULSE_MAX_MS);
    }

    static int blinkMs(Map<String, ?> m) {
        return clamp(SettingsCodec.integer(m, SettingsCodec.HUD_BSM_BLINK_MS, (int) Theme.BSM_BLINK_HALF_MS),
                (int) Theme.BSM_BLINK_MIN_MS, (int) Theme.BSM_BLINK_MAX_MS);
    }

    static Config config(Map<String, ?> m) {
        return new Config(on(m), style(m), thick(m), strength(m), reach(m), length(m), opacity(m), pulseMs(m), blinkMs(m));
    }

    /** Short one-line summary for the Homepage Blind spot card. */
    static String summary(Config cfg) {
        if (!cfg.on) {
            return "Off · side-mirror alert on the HUD";
        }
        String look = Theme.BSM_STYLE_NAMES[cfg.style];
        if (hasBar(cfg.style)) {
            return look + " · " + cfg.thickPx + " px · " + cfg.lengthPct + " % · " + cfg.opacityPct + " % opacity";
        }
        return look + " · " + cfg.lengthPct + " % · " + cfg.opacityPct + " % opacity";
    }

    /**
     * Parses a raw reading from {@code ID_SETTING_FUNC_LCMA_INDCN_DATA}: {@code 1} or {@code "true"} is {@link #LIT},
     * integers {@code 2..254} are {@link #BLINK}, and {@code 0}, {@code 255}, negative, null or errors are {@link #OFF}.
     */
    static int rawLevel(String text) {
        if (text == null || text.isEmpty() || text.startsWith("!")) {
            return OFF;
        }
        String t = text.trim();
        if ("true".equalsIgnoreCase(t)) {
            return LIT;
        }
        if ("false".equalsIgnoreCase(t)) {
            return OFF;
        }
        try {
            int v = Integer.parseInt(t);
            if (v <= 0 || v >= Theme.BSM_RAW_NO_READING) {
                return OFF;
            }
            return v == 1 ? LIT : BLINK;
        } catch (NumberFormatException e) {
            return OFF;
        }
    }

    /**
     * Final alert state for one side: raw level, escalating {@link #LIT} to {@link #BLINK} when the turn signal points to
     * that same side while hazards are not active (both turn indicators on at once).
     */
    static int state(String bsmText, String turnThisSide, String turnOtherSide) {
        int level = rawLevel(bsmText);
        if (level == LIT && HudSignalFeed.on(turnThisSide) && !HudSignalFeed.on(turnOtherSide)) {
            return BLINK;
        }
        return level;
    }

    /** Base animated wave opacity (0..1) before strength or overall opacity scaling. */
    static float waveAlpha(int state, long elapsedMs, int pulseMs, int blinkMs) {
        if (state == OFF) {
            return 0f;
        }
        long t = Math.max(0L, elapsedMs);
        if (state == LIT) {
            long period = clamp(pulseMs, (int) Theme.BSM_PULSE_MIN_MS, (int) Theme.BSM_PULSE_MAX_MS);
            double phase = (t % period) / (double) period;
            double wave = 0.5 - 0.5 * Math.cos(Theme.BSM_TWO_PI * phase);
            return Theme.BSM_PULSE_MIN_ALPHA + (Theme.BSM_PULSE_MAX_ALPHA - Theme.BSM_PULSE_MIN_ALPHA) * (float) wave;
        }
        long half = clamp(blinkMs, (int) Theme.BSM_BLINK_MIN_MS, (int) Theme.BSM_BLINK_MAX_MS);
        boolean bright = ((t / half) & 1L) == 0L;
        return bright ? Theme.BSM_BLINK_ON_ALPHA : Theme.BSM_BLINK_OFF_ALPHA;
    }

    /** Fixed still-frame wave opacity (0..1) used when a preview is frozen. */
    static float frozenWaveAlpha(int state) {
        if (state == OFF) {
            return 0f;
        }
        return state == BLINK ? Theme.BSM_BLINK_ON_ALPHA : Theme.BSM_PULSE_MAX_ALPHA;
    }

    /** Glow opacity (0..1) at {@code elapsedMs} using default opacity and timing. */
    static float alpha(int state, long elapsedMs, int strengthPct) {
        return glowAlpha(state, elapsedMs, strengthPct, Theme.ITEM_OPACITY_DEFAULT,
                (int) Theme.BSM_PULSE_PERIOD_MS, (int) Theme.BSM_BLINK_HALF_MS);
    }

    /** Glow opacity (0..1) scaled by both {@code strengthPct} and overall {@code opacityPct}. */
    static float glowAlpha(int state, long elapsedMs, int strengthPct, int opacityPct, int pulseMs, int blinkMs) {
        float base = waveAlpha(state, elapsedMs, pulseMs, blinkMs);
        if (base <= 0f) {
            return 0f;
        }
        float str = clamp(strengthPct, Theme.BSM_STRENGTH_MIN, Theme.BSM_STRENGTH_MAX) / (float) Theme.PERCENT;
        float op = clamp(opacityPct, Theme.ITEM_OPACITY_MIN, Theme.ITEM_OPACITY_MAX) / (float) Theme.PERCENT;
        return base * str * op;
    }

    /** Solid bar opacity (0..1) scaled by overall {@code opacityPct} (independent of glow strength). */
    static float barAlpha(int state, long elapsedMs, int opacityPct, int pulseMs, int blinkMs) {
        float base = waveAlpha(state, elapsedMs, pulseMs, blinkMs);
        if (base <= 0f) {
            return 0f;
        }
        float op = clamp(opacityPct, Theme.ITEM_OPACITY_MIN, Theme.ITEM_OPACITY_MAX) / (float) Theme.PERCENT;
        return base * op;
    }

    /** Fixed still-frame glow alpha used when a preview is frozen (no frame loop running). */
    static float frozenAlpha(int state, int strengthPct) {
        return frozenGlowAlpha(state, strengthPct, Theme.ITEM_OPACITY_DEFAULT);
    }

    static float frozenGlowAlpha(int state, int strengthPct, int opacityPct) {
        float base = frozenWaveAlpha(state);
        if (base <= 0f) {
            return 0f;
        }
        float str = clamp(strengthPct, Theme.BSM_STRENGTH_MIN, Theme.BSM_STRENGTH_MAX) / (float) Theme.PERCENT;
        float op = clamp(opacityPct, Theme.ITEM_OPACITY_MIN, Theme.ITEM_OPACITY_MAX) / (float) Theme.PERCENT;
        return base * str * op;
    }

    static float frozenBarAlpha(int state, int opacityPct) {
        float base = frozenWaveAlpha(state);
        if (base <= 0f) {
            return 0f;
        }
        float op = clamp(opacityPct, Theme.ITEM_OPACITY_MIN, Theme.ITEM_OPACITY_MAX) / (float) Theme.PERCENT;
        return base * op;
    }

    /** Inward glow reach in HUD pixels for {@code state} and {@code reachPct}, clamped to half of {@code areaWidth}. */
    static int depthPx(int state, int reachPct, int areaWidth) {
        if (state == OFF || areaWidth <= 0) {
            return 0;
        }
        int r = clamp(reachPct, Theme.BSM_REACH_MIN, Theme.BSM_REACH_MAX);
        float share = (r - Theme.BSM_REACH_MIN) / (float) (Theme.BSM_REACH_MAX - Theme.BSM_REACH_MIN);
        float base = Theme.BSM_DEPTH_MIN_PX + (Theme.BSM_DEPTH_MAX_PX - Theme.BSM_DEPTH_MIN_PX) * share;
        if (state == BLINK) {
            base *= Theme.BSM_BLINK_DEPTH_SCALE;
        }
        return Math.max(1, Math.min(Math.round(base), Math.max(1, areaWidth / 2)));
    }

    /** Vertical span {@code {top, bottom}} centred along the side edge of {@code area} for {@code lengthPct} percent. */
    static int[] verticalSpan(int[] area, int lengthPct) {
        int len = clamp(lengthPct, Theme.BSM_LEN_MIN, Theme.BSM_LEN_MAX);
        int h = Math.max(1, Math.min(area[3], Math.round(area[3] * len / (float) Theme.PERCENT)));
        int top = area[1] + (area[3] - h) / 2;
        return new int[] {top, top + h};
    }

    /** Rectangle {@code {left, top, right, bottom}} in HUD pixels for one side's glow inside {@code area} at full edge length. */
    static int[] edgeRect(int[] area, int side, int depth) {
        return edgeRect(area, side, depth, Theme.PERCENT);
    }

    /** Rectangle {@code {left, top, right, bottom}} in HUD pixels for one side's glow or bar inside {@code area} at {@code lengthPct} percent length. */
    static int[] edgeRect(int[] area, int side, int depth, int lengthPct) {
        int d = Math.max(0, Math.min(depth, area[2]));
        int[] y = verticalSpan(area, lengthPct);
        if (side == LEFT) {
            return new int[] {area[0], y[0], area[0] + d, y[1]};
        }
        return new int[] {area[0] + area[2] - d, y[0], area[0] + area[2], y[1]};
    }

    /** Effective inward width in pixels for {@code style}, {@code state}, {@code reachPct} and default bar thickness. */
    static int extentPx(int style, int state, int reachPct, int areaWidth) {
        return extentPx(style, state, reachPct, Theme.BSM_THICK_DEF, areaWidth);
    }

    /** Effective inward width in pixels for {@code style}, {@code state}, {@code reachPct} and {@code thickPx}. */
    static int extentPx(int style, int state, int reachPct, int thickPx, int areaWidth) {
        if (state == OFF || areaWidth <= 0) {
            return 0;
        }
        int bar = Math.min(barPx(style, thickPx), areaWidth);
        if (!hasGlow(style)) {
            return bar;
        }
        return Math.max(bar, depthPx(state, reachPct, areaWidth));
    }

    /** Mutable two-side state keeping each side's transition timestamp and smooth fade-in / fade-out alpha. */
    static final class State {
        private final int[] sides = {OFF, OFF};
        private final int[] drawSides = {OFF, OFF};
        private final long[] since = {0L, 0L};
        private final HudFade[] fades = {new HudFade(false), new HudFade(false)};
        private boolean fading;

        boolean set(int left, int right, long now) {
            boolean c0 = setSide(LEFT, valid(left), now);
            boolean c1 = setSide(RIGHT, valid(right), now);
            return c0 || c1;
        }

        private boolean setSide(int side, int next, long now) {
            if (sides[side] == next) {
                return false;
            }
            sides[side] = next;
            since[side] = now;
            if (next != OFF) {
                drawSides[side] = next;
                fades[side].set(true, now, true);
            } else {
                fades[side].set(false, now, true);
            }
            fading = fades[LEFT].active(now) || fades[RIGHT].active(now);
            return true;
        }

        int side(int side) {
            return sides[side];
        }

        /** Effective state to draw for {@code side} at {@code now} (keeps previous LIT/BLINK state while fading out). */
        int drawSide(int side, long now) {
            boolean vis = fades[side].visible(now);
            fading = fades[LEFT].active(now) || fades[RIGHT].active(now);
            if (!vis && sides[side] == OFF) {
                drawSides[side] = OFF;
                return OFF;
            }
            return drawSides[side];
        }

        /** Smooth fade-in / fade-out multiplier (0..1) for {@code side} at {@code now}. */
        float fade(int side, long now) {
            float v = fades[side].value(now);
            fading = fades[LEFT].active(now) || fades[RIGHT].active(now);
            return v;
        }

        long elapsed(int side, long now) {
            return Math.max(0L, now - since[side]);
        }

        boolean active() {
            return sides[LEFT] != OFF || sides[RIGHT] != OFF || fading;
        }

        boolean active(long now) {
            boolean l = sides[LEFT] != OFF || fades[LEFT].visible(now);
            boolean r = sides[RIGHT] != OFF || fades[RIGHT].visible(now);
            fading = fades[LEFT].active(now) || fades[RIGHT].active(now);
            return l || r;
        }

        void clear() {
            sides[LEFT] = OFF;
            sides[RIGHT] = OFF;
            drawSides[LEFT] = OFF;
            drawSides[RIGHT] = OFF;
            since[LEFT] = 0L;
            since[RIGHT] = 0L;
            fades[LEFT].snap(false);
            fades[RIGHT].snap(false);
            fading = false;
        }

        private static int valid(int s) {
            return s == LIT ? LIT : s == BLINK ? BLINK : OFF;
        }
    }
}
