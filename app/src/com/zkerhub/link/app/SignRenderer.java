package com.zkerhub.link.app;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;

/**
 * Draws the speed-limit sign into a square box of {@code size} pixels (DECISIONS S48, S54). The sign is a circle of outer
 * diameter D with the glow outside it, so the box is D plus a glow on each side. Every measure is a share of D (ring
 * 0.09, number 0.27, glow 0.134), so the ring, number, glow, pulse and marks scale together. It holds no View and reads
 * {@link Theme} only in the constructor and in {@link #restyle()}, never while drawing. The rail and the HUD both use it;
 * the HUD look has its own fixed colours that day and night never change (S54 item 5). The warning groups (colour, motion,
 * size, glow, border, blink) come from the {@link WarningLook} in the {@link SignState}, never from stored settings, and
 * every one of them scales with the single warning opacity. A sign is drawn about a centre with its normal diameter; the
 * box is no longer the sign, because Larger sign and Shake need room round it.
 */
final class SignRenderer {
    /** Which colour set to use. */
    enum Look {
        SCREEN, HUD
    }

    private final Look look;
    private boolean styledWhiteFace;
    private final Paint face = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringIdle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringRed = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringAmber = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint numberInverted = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint number = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** The Ring pill's and the Plate's fill and number: the rail's own colours (H2). */
    private final Paint tabFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tabInk = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint editedMark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeText = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** The hidden tab's outline, one Path and one RectF kept and redrawn each frame, never made again (H1a). */
    private final Path tabPath = new Path();
    private final RectF tabOval = new RectF();
    private final TabPlan tabPlan = new TabPlan();
    /** The rolling number's glyphs of the moment, made once and reused every frame. */
    private final SignRoll.Frame rollFrame = new SignRoll.Frame();
    private final SignRoll.Row rollSlot = new SignRoll.Row();
    private final float ringWidth = Theme.RING_WIDTH;
    private final float ringOuter = Theme.RING_OUTER;
    private final float glowWidth = Theme.GLOW_WIDTH;
    /** The glow strength this renderer draws with, read from the Theme when it is styled, never while drawing (S97). */
    private int glowPct = Theme.glowPct;
    private final float numberSize = Theme.NUMBER_SIZE;
    private final float numberMaxWidth = Theme.NUMBER_MAX_WIDTH;
    private final float markSize = Theme.MARK_SIZE;

    SignRenderer(Look look) {
        this.look = look;
        face.setStyle(Paint.Style.FILL);
        ringIdle.setStyle(Paint.Style.STROKE);
        ringRed.setStyle(Paint.Style.STROKE);
        ringAmber.setStyle(Paint.Style.STROKE);
        border.setStyle(Paint.Style.STROKE);
        glow.setStyle(Paint.Style.STROKE);
        disc.setStyle(Paint.Style.FILL);
        tabFill.setStyle(Paint.Style.FILL);
        badge.setStyle(Paint.Style.FILL);
        for (Paint p : new Paint[] {number, numberInverted, tabInk, mark, editedMark, badgeText}) {
            p.setTextAlign(Paint.Align.CENTER);
        }
        number.setTypeface(numberFace());
        numberInverted.setTypeface(numberFace());
        tabInk.setTypeface(numberFace());
        if (thick()) {
            tabInk.setStyle(Paint.Style.FILL_AND_STROKE);
            number.setStyle(Paint.Style.FILL_AND_STROKE);
            numberInverted.setStyle(Paint.Style.FILL_AND_STROKE);
        }
        badgeText.setTypeface(Typeface.DEFAULT_BOLD);
        restyle();
    }

    private static Typeface heavyFace;
    private static boolean thick;
    /** When true, HUD speed limit signs draw a white disc with black text inside the red ring. */
    private static volatile boolean hudWhiteFace;

    static void setHudWhiteFace(boolean white) {
        hudWhiteFace = white;
    }

    static boolean hudWhiteFace() {
        return hudWhiteFace;
    }

    /** The number's typeface, made once: the heaviest weight the system can give (S141), else plain bold. Every limit number uses it. */
    static Typeface numberFace() {
        if (heavyFace == null) {
            Typeface bold = Typeface.DEFAULT_BOLD;
            Typeface heavy = Build.VERSION.SDK_INT < Theme.TYPEFACE_WEIGHT_API ? bold : Typeface.create(Typeface.DEFAULT, Theme.NUMBER_WEIGHT, false);
            Paint p = new Paint();
            p.setTextSize(Theme.NUMBER_PROBE_SIZE);
            p.setTypeface(heavy);
            float wide = p.measureText(Theme.NUMBER_PROBE_TEXT);
            p.setTypeface(bold);
            // The same width in both faces means the system had no heavier one: the number is thickened with a stroke instead
            thick = Math.abs(wide - p.measureText(Theme.NUMBER_PROBE_TEXT)) < Theme.NUMBER_PROBE_SAME;
            heavyFace = heavy;
        }
        return heavyFace;
    }

    /** True when the number needs a stroke to look heavy (S141). */
    static boolean thick() {
        numberFace();
        return thick;
    }

    /** The number's text size so that its ink, the text plus the stroke that thickens it, is no wider than {@code widest} (S141). */
    static float numberFit(float size, float measured, float widest, boolean thick) {
        return fit(size, measured + (thick ? size * Theme.NUMBER_STROKE : 0), widest);
    }

    /** The stroke that thickens a number of text size {@code size}; none when the font has a heavy weight of its own. */
    static float stroke(float size) {
        return thick() ? size * Theme.NUMBER_STROKE : 0;
    }

    /** The number's measures in text sizes for the rolling number (sign-roll), read once per typeface from Paint at {@link Theme#NUMBER_PROBE_SIZE}-independent size 100, never while drawing. */
    private static final class Measures implements SignRoll.Face {
        private static final float REF = Theme.SIGN_ROLL_REF;
        private final Paint p = new Paint();
        private final Rect r = new Rect();
        private float adv;
        private float top;
        private float bottom;
        private float middle;
        private float markHeight;

        Measures() {
            p.setTypeface(numberFace());
            p.setTextSize(REF);
            for (int i = 0; i < Theme.SIGN_ROLL_DIGITS.length(); i++) {
                adv = Math.max(adv, p.measureText(Theme.SIGN_ROLL_DIGITS.substring(i, i + 1)) / REF);
            }
            p.getTextBounds(Theme.SIGN_ROLL_DIGITS, 0, Theme.SIGN_ROLL_DIGITS.length(), r);
            top = r.height() / REF - Theme.SIGN_ROLL_OVERSHOOT;
            bottom = Theme.SIGN_ROLL_OVERSHOOT;
            middle = (p.ascent() + p.descent()) / 2 / REF;
            Paint m = new Paint();
            m.setTextSize(REF);
            m.getTextBounds("default", 0, 7, r);
            markHeight = r.height() / REF;
            m.getTextBounds("edited", 0, 6, r);
            markHeight = Math.max(markHeight, r.height() / REF);
        }

        @Override
        public float adv() {
            return adv;
        }

        @Override
        public float width(String text) {
            return p.measureText(text) / REF;
        }

        @Override
        public float inkTop() {
            return top;
        }

        @Override
        public float inkBottom() {
            return bottom;
        }

        @Override
        public float middle() {
            return middle;
        }

        @Override
        public float stroke() {
            return thick() ? Theme.NUMBER_STROKE : 0;
        }
    }

    private static Measures measures;

    /** The rolling number's typeface measures, made once. */
    static SignRoll.Face rollFace() {
        if (measures == null) {
            measures = new Measures();
        }
        return measures;
    }

    /** How far from the sign's centre the top of the mark's ink is, for a sign of drawn diameter {@code dd}. */
    static float markTop(float dd) {
        rollFace();
        return dd * Theme.MARK_SIZE * (Theme.DEFAULT_MARK_DROP - measures.markHeight);
    }

    /**
     * The row a roll from {@code from} to {@code to} plays in for a sign of drawn diameter {@code dd} at rest size, or null when the sign is too small for it to play (the gate).
     * The number's size, its widest ink and the lift are today's, so the roll starts and ends where the number stands now. {@code mark}: the "default" or "edited" mark shows.
     */
    static SignRoll.Row rollRow(float dd, String from, String to, boolean mark) {
        return rollRow(new SignRoll.Row(), dd, from, to, mark);
    }

    /** As above, filling {@code into}, so a frame makes no row. */
    static SignRoll.Row rollRow(SignRoll.Row into, float dd, String from, String to, boolean mark) {
        float base = dd * Theme.NUMBER_SIZE;
        float widest = dd * Theme.NUMBER_MAX_WIDTH;
        return SignRoll.row(into, rollFace(), from, to, dd, ringStroke(dd), base, widest, numberLift(dd, mark), mark ? markTop(dd) : SignRoll.NO_MARK);
    }

    /**
     * The colours of a look: face, idle ring, red ring, glow, number, "d" badge, badge and badge text. The HUD set is fixed; the screen set follows {@link Theme#apply}.
     */
    static int[] palette(boolean hud) {
        if (hud) {
            if (hudWhiteFace) {
                return new int[] {Theme.hudInk, Theme.hudRed, Theme.hudRed, Theme.hudRed, Theme.hudFace, Theme.hudFace, Theme.hudAmber,
                        Theme.hudFace};
            }
            return new int[] {Theme.hudFace, Theme.hudRed, Theme.hudRed, Theme.hudRed, Theme.hudInk, Theme.hudMark, Theme.hudAmber,
                    Theme.hudFace};
        }
        return new int[] {faceColour(false, false), Theme.signRed, Theme.signRed, Theme.signRed, Theme.signInk, Theme.signInk, Theme.amber,
                Theme.signInk};
    }

    /** The face of a sign: the HUD's never changes (S54), a picked face is used as it is, otherwise the rail's, which is dimmed at night (S124). */
    static int faceColour(boolean hud, boolean picked) {
        if (hud) {
            return hudWhiteFace ? Theme.hudInk : Theme.hudFace;
        }
        return picked ? Theme.signFace : Theme.railSignFace;
    }

    /** The colour of the "edited" mark under the number of a corrected limit (A7). */
    static int editedColour(boolean hud) {
        return hud ? Theme.hudEdited : Theme.signEdited;
    }

    /** Reads the colours again, after the car switched between day and night. The HUD look does not change. */
    void restyle() {
        styledWhiteFace = hudWhiteFace;
        int[] c = palette(look == Look.HUD);
        glowPct = Theme.glowPct;
        face.setColor(c[0]);
        ringIdle.setColor(c[1]);
        ringRed.setColor(c[2]);
        glow.setColor(c[3]);
        number.setColor(c[4]);
        mark.setColor(c[5]);
        badge.setColor(c[6]);
        badgeText.setColor(c[7]);
        ringAmber.setColor(c[6]);
        editedMark.setColor(look == Look.HUD && hudWhiteFace ? Theme.signEdited : editedColour(look == Look.HUD));
        disc.setColor(c[2]);
        border.setColor(c[2]);
        numberInverted.setColor(look == Look.HUD && hudWhiteFace ? Theme.hudFace : Theme.invertedInk);
        tabFill.setColor(Theme.railBg);
        tabInk.setColor(Theme.railInk);
    }

    /** Text size so that text measured {@code measuredWidth} wide at {@code size} is no wider than {@code maxWidth}. */
    static float fit(float size, float measuredWidth, float maxWidth) {
        return measuredWidth <= maxWidth ? size : size * maxWidth / measuredWidth;
    }

    /** The pulse: 0 at phase 0, 1 at phase 0.5, back to 0 at phase 1. */
    static float wave(float phase) {
        return (float) (0.5 - 0.5 * Math.cos(Theme.TAU * phase));
    }

    /** The outer diameter D of a sign drawn in a box of {@code box} pixels. */
    static float diameterOf(float box) {
        return box / (1 + 2 * Theme.GLOW_WIDTH);
    }

    /** How far from the centre the glow reaches, the widest thing drawn. It is half the box. */
    static float reach(float box) {
        float d = diameterOf(box);
        return d * (Theme.RING_OUTER + Theme.GLOW_WIDTH);
    }

    /** The number's text size for a sign of diameter {@code d}, when the number measures {@code measured} wide at 0.27 D. */
    static float numberSize(float d, float measured) {
        return fit(d * Theme.NUMBER_SIZE, measured, d * Theme.NUMBER_MAX_WIDTH);
    }

    /* The effects as plain functions of the look and the one warning opacity, so each can be tested without a canvas */

    static float unit(float v) {
        return Math.max(0, Math.min(1, v));
    }

    /** B and the warning opacity: the pulse fades the effect between its low point and full, Shake and None hold it. */
    static float effect(WarningLook look, float warn, float pulse) {
        float w = unit(warn);
        if (w <= 0) {
            return 0;
        }
        return look.motion == WarningLook.Motion.PULSE ? w * (Theme.PULSE_LOW + (1 - Theme.PULSE_LOW) * wave(pulse)) : w;
    }

    /** D: how many times its normal size the sign is now. It grows and shrinks with the opacity (S19). */
    static float scale(WarningLook look, float warn) {
        return 1 + (look.signScale() - 1) * unit(warn);
    }

    static float numberScale(WarningLook look, float warn) {
        return 1 + (look.numberScale() - 1) * unit(warn);
    }

    /** B: the most the sign moves to either side, for a sign of normal diameter {@code d}. */
    static float shakeAmp(WarningLook look, float d) {
        return look.motion == WarningLook.Motion.SHAKE ? d * Theme.SHAKE_AMP : 0;
    }

    static float shakeOffset(WarningLook look, float d, float warn, float pulse) {
        float w = unit(warn);
        if (w <= 0) {
            return 0;
        }
        return (float) (shakeAmp(look, d) * w * Math.sin(Theme.TAU * pulse * Theme.SHAKE_CYCLES));
    }

    /** F: 1 normally; on the HUD with Blink, the dark half of each blink is dimmer by the warning opacity. */
    static float blinkOpacity(WarningLook look, boolean hud, float warn, float pulse) {
        float w = unit(warn);
        if (!hud || !look.blink || w <= 0) {
            return 1;
        }
        float phase = pulse * Theme.BLINK_CYCLES;
        phase -= (float) Math.floor(phase);
        return phase < Theme.BLINK_SPLIT ? 1 : 1 - w * (1 - Theme.BLINK_LOW);
    }

    /** As above; inside a double blink pair (overlimit-blink D6) the pair's level is the whole blink: it replaces F's, whose dark half is not drawn. */
    static float blinkOpacity(WarningLook look, boolean hud, float warn, float pulse, float pair) {
        return hud && pair >= 0 ? pair : blinkOpacity(look, hud, warn, pulse);
    }

    /** G3: the amber ring (its own fade in {@code caution}, S22) fades out as the red one comes in, while the speed is above the limit. */
    static float amberOpacity(float caution, float warn) {
        return unit(caution) * (1 - unit(warn));
    }

    /** H: the glow's width at full strength. It shrinks to what room is left so that it is never cut off (K26, K27). */
    static float glowWidth(float d, float shakeAmp, float reach) {
        return glowWidth(d, shakeAmp, reach, Theme.PERCENT);
    }

    /** As above, for a glow strength of {@code pct}: the room is always the full glow's, so the strength never clips (S97). */
    static float glowWidth(float d, float shakeAmp, float reach, int pct) {
        float room = reach - shakeAmp - d * Theme.RING_OUTER;
        return Math.max(0, Math.min(d * Theme.GLOW_WIDTH * glowReach(pct), room));
    }

    /** S77: the alpha of glow ring {@code i} of {@code n}, counted outwards from the sign's ring; it follows the effect. */
    static int glowAlpha(int i, int n, float opacity) {
        return glowAlpha(i, n, opacity, Theme.GLOW_REF_PCT);
    }

    /** As above, for a glow strength of {@code pct} (S97). */
    static int glowAlpha(int i, int n, float opacity, int pct) {
        return (int) (Theme.ALPHA_MAX * glowOpacity(pct) * EdgeGeometry.glowLevel(i, n) * opacity);
    }

    /** S97: the share of the glow's top opacity at a strength of {@code pct}. The old glow is the reference strength; 100 % is full. */
    static float glowOpacity(int pct) {
        return curve(pct, Theme.GLOW_STRENGTH);
    }

    /** S97: the share of the full reach (the margin kept round every sign) at a strength of {@code pct}. */
    static float glowReach(int pct) {
        return curve(pct, Theme.GLOW_REF_REACH);
    }

    /** A line from nothing at 0 % through {@code atRef} at the reference strength to 1 at 100 %. */
    private static float curve(int pct, float atRef) {
        float p = unit(pct / (float) Theme.PERCENT);
        float ref = Theme.GLOW_REF_PCT / (float) Theme.PERCENT;
        return p <= ref ? atRef * p / ref : atRef + (1 - atRef) * (p - ref) / (1 - ref);
    }

    /** The ring's stroke in pixels: a share of the diameter, never under one pixel, so a 10 % HUD sign keeps a visible ring (S95). */
    static float ringStroke(float dd) {
        return Math.max(Theme.RING_MIN_PX, dd * Theme.RING_WIDTH);
    }

    /** How far from the centre the sign and its shake reach at full warning, without the glow. */
    static float reachNeeded(WarningLook look, float d) {
        return d * look.signScale() * Theme.RING_OUTER + shakeAmp(look, d);
    }

    private static void tone(Paint p, float opacity) {
        p.setAlpha((int) (Theme.ALPHA_MAX * opacity));
    }

    /**
     * Draws the sign centred on {@code cx}, {@code cy}, with normal diameter {@code d}. {@code reach} is how far from the
     * centre there is room; the glow is cut to fit it. The look is {@code s.look}: nothing here reads stored settings.
     */
    void draw(Canvas c, float cx, float cy, float d, float reach, SignState s) {
        draw(c, cx, cy, d, reach, s, 1);
    }

    /** The mark under a guessed limit is drawn only when the sign says so (S86). */
    static boolean hasMark(SignState s) {
        return s.isDefault;
    }

    /** How far the number is lifted to make room for the mark; zero when there is no mark, so the number is centred (S86). */
    static float numberLift(float d, boolean isDefault) {
        return isDefault ? d * Theme.MARK_SIZE : 0;
    }

    /** As {@link #draw}, with every part faded by {@code opacity} (0 to 1): the rail's sign of a source with no value (S85). */
    void draw(Canvas c, float cx, float cy, float d, float reach, SignState s, float opacity) {
        if (this.look == Look.HUD && styledWhiteFace != hudWhiteFace) {
            restyle();
        }
        WarningLook look = s.look;
        float warn = unit(s.warn);
        float effect = effect(look, warn, s.pulse);
        float k = blinkOpacity(look, this.look == Look.HUD, warn, s.pulse, s.pair) * opacity * s.opacity / Theme.PERCENT * rest(s);
        float rollGrow = s.roll != null && s.warn <= 0 && s.caution <= 0 && s.grow <= 0 ? s.roll.growScale() : 1;
        float dd = d * scale(look, s.grow) * rollGrow;
        float x = cx + shakeOffset(look, d, warn, s.pulse);
        float stroke = ringStroke(dd);
        float ringRadius = dd * ringOuter - stroke / 2;
        float glowNow = look.glow && effect > 0 ? glowWidth(dd, shakeAmp(look, d), reach, glowPct) : 0;
        if (glowNow > 0) {
            int n = Theme.GLOW_STEPS;
            float step = glowNow / n;
            glow.setStyle(Paint.Style.STROKE);
            glow.setStrokeWidth(step);
            for (int i = 0; i < n; i++) {
                glow.setAlpha(glowAlpha(i, n, effect * k, glowPct));
                c.drawCircle(x, cy, dd * ringOuter + (i + 0.5f) * step, glow);
            }
        }
        // The tab's replay shares these paints and sets its own style and width on them, so each is set here before it is used (H4d)
        face.setStyle(Paint.Style.FILL);
        face.setStrokeWidth(0);
        tone(face, k);
        c.drawCircle(x, cy, dd * ringOuter, face);
        tone(ringIdle, k);
        ringIdle.setStyle(Paint.Style.STROKE);
        ringIdle.setStrokeWidth(stroke);
        c.drawCircle(x, cy, ringRadius, ringIdle);
        float amber = look.colour == WarningLook.Colour.AMBER_RED ? amberOpacity(s.caution, warn) : 0;
        if (amber > 0) {
            ringAmber.setStyle(Paint.Style.STROKE);
            ringAmber.setStrokeWidth(stroke);
            tone(ringAmber, amber * k);
            c.drawCircle(x, cy, ringRadius, ringAmber);
        }
        boolean redRing = look.colour == WarningLook.Colour.RED || look.colour == WarningLook.Colour.AMBER_RED;
        if (redRing && effect > 0) {
            ringRed.setStyle(Paint.Style.STROKE);
            ringRed.setStrokeWidth(stroke);
            tone(ringRed, effect * k);
            c.drawCircle(x, cy, ringRadius, ringRed);
        }
        boolean inverted = look.colour == WarningLook.Colour.INVERTED && effect > 0;
        if (inverted) {
            disc.setStyle(Paint.Style.FILL);
            disc.setStrokeWidth(0);
            tone(disc, effect * k);
            c.drawCircle(x, cy, dd * ringOuter, disc);
        }

        float size = dd * numberSize * numberScale(look, s.grow);
        float widest = dd * (numberMaxWidth + (Theme.NUMBER_MAX_WIDTH_LARGE - numberMaxWidth) * unit(look.numberScale() > 1 ? s.grow : 0));
        number.setTextSize(size);
        number.setStrokeWidth(stroke(size));
        float shown = numberFit(size, number.measureText(s.text), widest, thick());
        number.setTextSize(shown);
        number.setStrokeWidth(stroke(shown));
        // The "d" or "e" badge sits on the ring, so the number is never lifted (7 Dec list a)
        float lift = numberLift(dd, false);
        float middle = (number.ascent() + number.descent()) / 2;
        // The number rolls only at rest: no warning, caution or growth, and a sign the digits fit in (sign-roll SR5, SR6)
        SignRoll.Row row = s.roll != null && s.warn <= 0 && s.caution <= 0 && s.grow <= 0 ? rollRow(rollSlot, dd, s.roll.from, s.text, false) : null;
        boolean invertInk = inverted && !(this.look == Look.HUD && hudWhiteFace);
        if (row != null) {
            s.roll.frame(rollFace(), row, x, cy - lift, rollFrame);
            rollGlyphs(c, x, dd, number, invertInk ? (1 - effect) * k : k);
            if (invertInk) {
                rollGlyphs(c, x, dd, numberInverted, effect * k);
            }
        } else {
            tone(number, invertInk ? (1 - effect) * k : k);
            c.drawText(s.text, x, cy - middle - lift, number);
            if (invertInk) {
                numberInverted.setTextSize(shown);
                numberInverted.setStrokeWidth(stroke(shown));
                tone(numberInverted, effect * k);
                c.drawText(s.text, x, cy - middle - lift, numberInverted);
            }
        }
        // The badge hides under a warning, a caution or growth, so it never covers the red or amber ring, and the "≠" badge takes the corner (7 Dec list a)
        if ((hasMark(s) || s.edited) && !s.mismatch && s.warn <= 0 && s.caution <= 0 && s.grow <= 0) {
            float tagR = dd * Theme.SIGN_TAG_R;
            float tagX = x + ringRadius * Theme.SIGN_TAG_COS;
            float tagY = cy - ringRadius * Theme.SIGN_TAG_COS;
            Paint ink = hasMark(s) ? mark : editedMark;
            tone(face, k);
            c.drawCircle(tagX, tagY, tagR, face);
            tone(ringIdle, k);
            ringIdle.setStrokeWidth(stroke * Theme.SIGN_TAG_RING);
            c.drawCircle(tagX, tagY, tagR, ringIdle);
            ink.setTextSize(tagR * Theme.SIGN_TAG_TEXT);
            tone(ink, k);
            c.drawText(hasMark(s) ? "d" : "e", tagX, tagY - (ink.ascent() + ink.descent()) / 2, ink);
        }
        if (s.mismatch) {
            // In the corner of the sign's normal box, whatever it has grown to
            float box = d * (1 + 2 * Theme.GLOW_WIDTH);
            float r = box * Theme.BADGE_RADIUS;
            tone(badge, k);
            c.drawCircle(cx + box / 2 - r, cy - box / 2 + r, r, badge);
            badgeText.setTextSize(r * Theme.BADGE_TEXT);
            tone(badgeText, k);
            c.drawText("≠", cx + box / 2 - r, cy - box / 2 + r - (badgeText.ascent() + badgeText.descent()) / 2, badgeText);
        }
    }

    /** The glyphs of the roll's moment in {@code p}, cut to the window while they move; both inks use the one frame, so they sit at the same places. */
    private void rollGlyphs(Canvas c, float x, float dd, Paint p, float opacity) {
        SignRoll.Frame f = rollFrame;
        boolean clip = f.clipped();
        if (clip) {
            c.save();
            c.clipRect(x - dd * Theme.SIGN_ROLL_CLIP_SIDE, f.clipTop, x + dd * Theme.SIGN_ROLL_CLIP_SIDE, f.clipBottom);
        }
        tone(p, opacity);
        for (int i = 0; i < f.count; i++) {
            p.setTextSize(f.size[i]);
            p.setStrokeWidth(stroke(f.size[i]));
            c.drawText(f.text[i], f.x[i], f.base[i], p);
        }
        if (clip) {
            c.restore();
        }
    }

    /** What the rest leaves of the sign. {@link SignRest} brings it to full as a warning or caution starts, with the fade in of HF3; the border and the edge never read it. */
    static float rest(SignState s) {
        return unit(s.fade);
    }

    /** The border's alpha: as strong as the effect and the blink, so it fades with the warning (S22). */
    static int borderAlpha(SignState s, boolean hud) {
        return (int) (Theme.ALPHA_MAX * effect(s.look, s.warn, s.pulse) * blinkOpacity(s.look, hud, s.warn, s.pulse, s.pair) * s.opacity / Theme.PERCENT);
    }

    /** E: a red border just inside the given rectangle, as strong as the effect. Nothing is drawn without it. */
    void drawBorder(Canvas c, float left, float top, float right, float bottom, float stroke, float radius, SignState s) {
        float effect = effect(s.look, s.warn, s.pulse);
        if (!s.look.border || effect <= 0) {
            return;
        }
        border.setStrokeWidth(stroke);
        border.setAlpha(borderAlpha(s, look == Look.HUD));
        c.drawRoundRect(left + stroke / 2, top + stroke / 2, right - stroke / 2, bottom - stroke / 2, radius, radius, border);
    }

    /*
     * The hidden tab (H1, H1a): the sign pulled into a D. The flat side is on the screen edge, the round side faces in, and the face,
     * ring and number are the sign's own. The D and the widest glow fit inside the tab's window, so nothing is drawn outside it.
     */

    /**
     * The D's outline in a window of {@code w} x {@code h} pixels, pushed out by {@code off} (a negative {@code off} goes inside):
     * the flat side's x on the edge, the top, the bottom, the x where the round side starts, the round side's centre x and y, and its radius.
     * The D is as high as a sign whose glow fits the window, and as long as leaves the glow room on the round side.
     */
    static float[] tabOutline(float w, float h, float off, boolean right) {
        float height = diameterOf(h);
        float radius = height / 2;
        float flat = Math.max(0, w - radius - height * Theme.GLOW_WIDTH);
        float top = (h - height) / 2;
        float start = right ? w - flat : flat;
        return new float[] {right ? w : 0, top - off, top + height + off, start, start, h / 2, radius + off};
    }

    /** The tab's ring in pixels: the sign's ring narrowed by {@link Theme#TAB_RING_SHARE} (H2c), thicker by {@link Theme#TAB_WARN_RING_FACTOR} as the warning's effect goes to 1. */
    static float tabRing(float h, float effect) {
        return ringStroke(diameterOf(h)) * Theme.TAB_RING_SHARE * (1 + (Theme.TAB_WARN_RING_FACTOR - 1) * unit(effect));
    }

    /** The tab's glow width: as the sign's, with room for nothing more than the window's top and bottom leave; none without the effect or the glow. */
    static float tabGlow(WarningLook look, float h, float effect, int pct) {
        return look.glow && effect > 0 ? glowWidth(diameterOf(h), 0, h / 2, pct) : 0;
    }

    /**
     * The number box from {@link Theme#TAB_NUMBER_EDGE_DP} off the flat edge to {@code far} pixels from it: how far from the edge its centre is,
     * and the widest the number may be (H2c).
     */
    static float[] tabNumberSpan(float h, float far) {
        float near = Theme.TAB_NUMBER_EDGE_DP * h / Theme.TAB_HEIGHT_DP;
        return new float[] {(near + far) / 2, far - near};
    }

    /** {@link Theme#TAB_NUMBER_GAP_DP} in pixels for a window {@code h} high: what the number keeps clear of the ring at its thickest or the stripe (H2c). */
    static float tabNumberGap(float h) {
        return Theme.TAB_NUMBER_GAP_DP * h / Theme.TAB_HEIGHT_DP;
    }

    /**
     * The tab's number box inside the ring at its thickest, {@link #tabNumberGap} clear of it on the inner side and at the round side's far
     * corners: how far from the edge its centre is, and the widest the number may be.
     */
    static float[] tabNumberBox(float w, float h) {
        float[] o = tabOutline(w, h, 0, false);
        float inner = o[3] + o[6] - tabRing(h, 1) - tabNumberGap(h);
        float tall = tabNumberSize(h) * (Theme.TAB_DIGIT_HEIGHT + Theme.NUMBER_STROKE) / 2;
        float reach = o[6] - tabRing(h, 1) - tabNumberGap(h);
        float corner = o[3] + (float) Math.sqrt(Math.max(0, reach * reach - tall * tall));
        return tabNumberSpan(h, Math.min(inner, corner));
    }

    /** The x of the tab number's centre in a window {@code w} wide: {@code box[0]} from the docked edge, so mirrored on the right. */
    static float tabNumberX(float w, float[] box, boolean right) {
        return right ? w - box[0] : box[0];
    }

    /** The sweep, in degrees, of each of the box's corner arcs: turning the other way on the right edge so the outline mirrors. */
    static float tabSweep(boolean right) {
        return right ? -Theme.TAB_CORNER_SWEEP_DEG : Theme.TAB_CORNER_SWEEP_DEG;
    }

    /** The opacity of the box tab's ink: it fades out as the red face fades in, so the number crossfades with it. */
    static float tabInkOpacity(boolean red, float effect, float k) {
        return red ? (1 - effect) * k : k;
    }

    /** The text size of the tab's number before it is fitted: the sign's share of the D, and never less than the old tab's text (H2a). */
    static float tabNumberSize(float h) {
        return Math.max(diameterOf(h) * Theme.NUMBER_SIZE, Theme.TILE_TEXT_DP * h / Theme.TAB_HEIGHT_DP);
    }

    /**
     * Draws the hidden tab in a window of {@code w} x {@code h} pixels from the sign {@code s}, with every part faded by {@code opacity}: it makes
     * the {@link TabPlan} and replays it, and has no geometry of its own. It follows the sign's colours, blink, glow and warning; it does not shake
     * or grow, and has no marks or badge, so it stays flush.
     */
    void drawTab(Canvas c, float w, float h, boolean right, SignState s, float opacity, int tabLook) {
        TabPlan.build(tabPlan, tabLook, right, w, h, s, opacity * s.opacity / Theme.PERCENT, look == Look.HUD, glowPct, thick(), tabInkOf, s.roll == null ? null : rollFace());
        for (int i = 0; i < tabPlan.count; i++) {
            replay(c, tabPlan.ops[i]);
        }
    }

    private Paint tabPaint(int id, boolean rail) {
        switch (id) {
            case TabPlan.GLOW:
                return glow;
            case TabPlan.FACE:
                return rail ? tabFill : face;
            case TabPlan.RING_IDLE:
                return ringIdle;
            case TabPlan.RING_AMBER:
                return ringAmber;
            case TabPlan.RING_RED:
                return ringRed;
            case TabPlan.DISC:
                return disc;
            case TabPlan.NUMBER:
                return rail ? tabInk : number;
            default:
                return numberInverted;
        }
    }

    /** The plan measures its number with the paint it will be drawn in. */
    private final TabPlan.Ink tabInkOf = new TabPlan.Ink() {
        @Override
        public float width(boolean rail, float size, String text) {
            Paint p = rail ? tabInk : number;
            p.setTextSize(size);
            return p.measureText(text);
        }

        @Override
        public float middle(boolean rail, float size) {
            Paint p = rail ? tabInk : number;
            p.setTextSize(size);
            return (p.ascent() + p.descent()) / 2;
        }
    };

    /** How far a rolling digit's window reaches to either side of its centre: past the digit, so the sides are never clipped. */
    private static float side(float size) {
        return size * Theme.SIGN_ROLL_SIDE;
    }

    /** One operation of the plan onto the canvas: the paint it names, set as the plan says. */
    private void replay(Canvas c, TabPlan.Op op) {
        Paint p = tabPaint(op.paint, op.rail);
        if (op.kind == TabPlan.TEXT) {
            p.setTextSize(op.size);
            p.setStrokeWidth(op.strokeWidth);
            tone(p, op.opacity);
            if (op.clipped()) {
                c.save();
                c.clipRect(op.x - side(op.size), op.clipTop, op.x + side(op.size), op.clipBottom);
                c.drawText(op.text, op.x, op.y, p);
                c.restore();
            } else {
                c.drawText(op.text, op.x, op.y, p);
            }
            return;
        }
        // Every shape sets its own style and width, so none is left over from the shape before it (H4c)
        p.setStyle(op.kind == TabPlan.STROKE ? Paint.Style.STROKE : Paint.Style.FILL);
        p.setStrokeWidth(op.width);
        if (op.alpha >= 0) {
            p.setAlpha(op.alpha);
        } else {
            tone(p, op.opacity);
        }
        tabPath.rewind();
        for (int i = 0; i < op.segs; i++) {
            int at = i * TabPlan.SEG_VALUES;
            if (op.type[i] == TabPlan.MOVE) {
                tabPath.moveTo(op.v[at], op.v[at + 1]);
            } else if (op.type[i] == TabPlan.LINE) {
                tabPath.lineTo(op.v[at], op.v[at + 1]);
            } else {
                tabOval.set(op.v[at], op.v[at + 1], op.v[at + 2], op.v[at + 3]);
                tabPath.arcTo(tabOval, op.v[at + 4], op.v[at + 5]);
            }
        }
        if (op.close) {
            tabPath.close();
        }
        c.drawPath(tabPath, p);
    }

    /*
     * The Ring pill and the Plate (H2): the same window, glow and rules as the Flag, but a rounded box in the rail's own colour instead of the
     * sign's face. The pill has the sign's ring along its inner outline; the Plate has a stripe on its inner side and goes red while warning.
     */

    /** The corner radius, as a share of the tab's height, of a tab look: the pill's or the Plate's. */
    static float tabCorner(int tabLook) {
        return tabLook == Theme.TAB_PLATE ? Theme.TAB_PLATE_CORNER : Theme.TAB_PILL_CORNER;
    }

    /**
     * The box's outline in a window of {@code w} x {@code h} pixels, pushed out by {@code off}: the flat side's x on the edge, the top, the bottom,
     * the x where the corners start, the inner side's x, the y of the top and the bottom corner's centres, and the corner radius.
     * The box is as high as the Flag, and as long as leaves the glow room on the inner side.
     */
    static float[] boxOutline(float w, float h, float off, boolean right, float corner) {
        float height = diameterOf(h);
        float radius = height * corner;
        float top = (h - height) / 2;
        float far = right ? height * Theme.GLOW_WIDTH : w - height * Theme.GLOW_WIDTH;
        float start = right ? far + radius : far - radius;
        float out = right ? far - off : far + off;
        return new float[] {right ? w : 0, top - off, top + height + off, start, out, top + radius, top + height - radius, radius + off};
    }

    /** Whether the box tab's whole face goes red now: the Plate with any colour effect, the pill only as the Inverted sign does, and only while the warning shows. */
    static boolean tabRed(int tabLook, WarningLook look, float effect) {
        boolean colour = tabLook == Theme.TAB_PLATE ? look.colour != WarningLook.Colour.NONE : look.colour == WarningLook.Colour.INVERTED;
        return colour && effect > 0;
    }

    /** The stripe's width in pixels, the Plate's ring. */
    static float tabStripe(float h) {
        return diameterOf(h) * Theme.TAB_STRIPE;
    }

    /** The box tab's number box inside its ring (the pill) or its stripe (the Plate): how far from the edge its centre is, and the widest the number may be. */
    static float[] tabNumberBox(float w, float h, int tabLook) {
        float[] o = boxOutline(w, h, 0, false, tabCorner(tabLook));
        float inner = o[4] - (tabLook == Theme.TAB_PLATE ? tabStripe(h) : tabRing(h, 1)) - tabNumberGap(h);
        return tabNumberSpan(h, inner);
    }
}
