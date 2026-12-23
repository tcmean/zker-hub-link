package com.zkerhub.link.app;

import java.util.List;

/**
 * What the home screen's cards decide, as pure functions (home-cards HC7 to HC12, HC16): the colour state of each status pill, whether the Charging card is
 * big, the chart's scale, its peak and its labels' places, the card's figures and how they shrink to fit. Holds no view, so each rule runs without a screen.
 */
final class HomeCards {
    /** The pill states; {@link Theme#pillColour} gives each its colour. */
    static final int GREEN = 0;
    static final int AMBER = 1;
    static final int RED = 2;
    static final int GREY = 3;

    private static final String DOT = " · ";
    private static final String ARROW = " → ";
    private static final String ELLIPSIS = "…";

    private HomeCards() {
    }

    /** The drive's pill: running with location allowed is green, running without it amber; stopped, red when "display over other apps" is not allowed (it cannot start), else grey. */
    static int driveState(boolean running, boolean locationAllowed, boolean overlayAllowed) {
        if (running) {
            return locationAllowed ? GREEN : AMBER;
        }
        return overlayAllowed ? GREY : RED;
    }

    /** The charging tracker's pill, in the order of {@link ChargeText#trackerLine}: off in Settings grey; a note that says tracking green, any other live note amber; then a refused start red, a hold amber, else grey. */
    static int trackerState(boolean enabled, long holdWall, String failure, String[] note) {
        if (!enabled) {
            return GREY;
        }
        if (note != null) {
            return ChargeText.tracking(note) ? GREEN : AMBER;
        }
        if (failure != null) {
            return RED;
        }
        return holdWall > 0 ? AMBER : GREY;
    }

    /** The probe's watch pill: running green, else grey. */
    static int watchState(boolean running) {
        return running ? GREEN : GREY;
    }

    /** The HUD card's last line: why the screen check stopped, else the car's two HUD modes. */
    static String hudLine(boolean stoppedByMotion, boolean dynamicOn, boolean navOn) {
        return stoppedByMotion ? Theme.CHECK_STOPPED_NOTE : SettingsPages.hudModeStatus(dynamicOn, navOn);
    }

    /** The Speed limit card's permissions line (R75, R78): without location it stands beside the Allow location button and names the internet only. */
    static String permissionLine(boolean locationAllowed, boolean internetAllowed) {
        String internet = "Internet: " + (internetAllowed ? "allowed" : "not allowed");
        return locationAllowed ? "Location: allowed" + DOT + internet : internet;
    }

    /**
     * The HUD card's Screen check button (HC22): the last tap that found no HUD display is red until the next tap or a resume; off because the car moved is amber;
     * any look on is green; off is grey.
     */
    static int checkState(int mode, boolean stoppedByMotion, boolean noDisplay) {
        if (noDisplay) {
            return RED;
        }
        if (stoppedByMotion) {
            return AMBER;
        }
        return mode != ScreenCheck.OFF ? GREEN : GREY;
    }

    /** The end speed of the Sprint card's two quick choices: 0-60 and 0-100. */
    static int quickEnd(int which) {
        return which == 0 ? Theme.SPRINT_QUICK_FIRST : Theme.SPRINT_QUICK_SECOND;
    }

    /** What a quick choice stores (HC20): the standing preset of that end speed in the unit already stored, so a tap never changes the unit (a custom km/h pair is km/h). */
    static SprintMeasure quickMeasure(SprintMeasure stored, int which) {
        return SprintMeasure.of(0, quickEnd(which), stored.unit);
    }

    /** Whether a quick choice is the stored measure (HC18): a standing sprint to its end speed, in either unit; any other measure marks neither. */
    static boolean quickChosen(SprintMeasure stored, int which) {
        return stored.start == 0 && stored.end == quickEnd(which);
    }

    /** A quick choice's content description: its name and the stored unit. */
    static String quickDescription(SprintMeasure stored, int which) {
        return "0-" + quickEnd(which) + (stored.unit == SprintMeasure.MPH ? " mph" : " km/h");
    }

    /** Whether the Charging card is big (HC8, A4): at least two points with a power reading and a highest power above 0. No trace is small. */
    static boolean big(List<ChargeMath.Pt> points) {
        if (points == null) {
            return false;
        }
        int withPower = 0;
        double peak = 0;
        for (ChargeMath.Pt p : points) {
            if (!Double.isNaN(p.kw)) {
                withPower++;
                peak = Math.max(peak, p.kw);
            }
        }
        return withPower >= Theme.CHARGE_CARD_BIG_POINTS && peak > 0;
    }

    /** Whether the card is big in a grid of {@code columns}: with one column it never is (A6), it has no two columns to take. */
    static boolean bigAt(boolean big, int columns) {
        return big && columns >= 2;
    }

    /** The power axis's top (HC11): the highest power reaches CHARGE_CARD_PEAK_SHARE of the chart's height. */
    static double powerTop(double peak) {
        return peak / Theme.CHARGE_CARD_PEAK_SHARE;
    }

    /** The first sample with the highest power, or -1 when no sample has a power above 0. */
    static int peakIndex(List<ChargeMath.Pt> pts) {
        int best = -1;
        double most = 0;
        for (int i = 0; i < pts.size(); i++) {
            double kw = pts.get(i).kw;
            if (!Double.isNaN(kw) && kw > most) {
                most = kw;
                best = i;
            }
        }
        return best;
    }

    /**
     * The battery curve across {@code width} columns (HC11, A3, A5): the recorded soc samples when there are any, else the curve between the typed start and end
     * when both are known, else none (every column NaN); never the kWh estimate. A column inside a gap in the readings is left open on the typed curve, as the power's is.
     */
    static double[] batteryColumns(List<ChargeMath.Pt> pts, long spanMs, int width, double startPct, double endPct) {
        int n = Math.max(0, width);
        double[] out = new double[n];
        for (int c = 0; c < n; c++) {
            out[c] = Double.NaN;
        }
        if (ChargePlot.hasRecordedSoc(pts)) {
            for (ChargeMath.Pt p : pts) {
                if (!Double.isNaN(p.soc)) {
                    out[ChargePlot.x(p.t, spanMs, n)] = p.soc;
                }
            }
            return out;
        }
        double[] typed = ChargePlot.percentCurve(pts, spanMs, n, startPct, endPct);
        long[][] gaps = ChargePlot.gaps(pts);
        for (int c = 0; c < n; c++) {
            long t = ChargePlot.offsetAt(c, n, spanMs);
            boolean inside = false;
            for (long[] g : gaps) {
                inside |= g[0] < t && t < g[1];
            }
            out[c] = inside ? Double.NaN : typed[c];
        }
        return out;
    }

    /** The last value a curve has, or NaN when it has none: what the battery's end label says. */
    static double lastValue(double[] columns) {
        for (int i = columns.length - 1; i >= 0; i--) {
            if (!Double.isNaN(columns[i])) {
                return columns[i];
            }
        }
        return Double.NaN;
    }

    /**
     * The peak label's place, as {left, top, width, height}: centred over the dot, above it, and kept inside {@code box} ({left, top, right, bottom}). The label's
     * own size is {@code w} by {@code h}; {@code gap} is the space between it and the dot's edge.
     */
    static float[] peakLabel(float dotX, float dotY, float dotR, float gap, float w, float h, float[] box) {
        float left = Math.max(box[0], Math.min(dotX - w / 2f, box[2] - w));
        float top = Math.max(box[1], dotY - dotR - gap - h);
        return new float[] {left, top, w, h};
    }

    /**
     * The battery's end label place, as {left, top, width, height}, or null (HC11): at the right end, above the line; below it when above has no room or would touch
     * the peak label ({@code peak}, or null); none when both fail. {@code clear} is the least space left between the two labels.
     */
    static float[] endLabel(float rightX, float lineY, float gap, float w, float h, float[] box, float[] peak, float clear) {
        float left = Math.max(box[0], rightX - w);
        float[] above = new float[] {left, lineY - gap - h, w, h};
        if (above[1] >= box[1] && !touches(above, peak, clear)) {
            return above;
        }
        float[] below = new float[] {left, lineY + gap, w, h};
        if (below[1] + h <= box[3] && !touches(below, peak, clear)) {
            return below;
        }
        return null;
    }

    /** Whether two {left, top, width, height} boxes come within {@code clear} of each other; false when {@code b} is null. */
    static boolean touches(float[] a, float[] b, float clear) {
        return b != null && a[0] < b[0] + b[2] + clear && b[0] < a[0] + a[2] + clear && a[1] < b[1] + b[3] + clear && b[1] < a[1] + a[3] + clear;
    }

    /** The line over the big card's figures (HC16, A7): "Last charge", the start time and the plug when there is one; it starts so whatever state the tracker is in. */
    static String headLine(ChargeLog.Summary last, java.util.TimeZone zone) {
        String plug = ChargeText.plugKind(last.plug).isEmpty() ? "" : DOT + ChargeText.plugKind(last.plug);
        return "Last charge" + DOT + ChargeText.when(last.start, zone) + plug;
    }

    /**
     * The big card's status line: the tracker's words when it runs, is off in Settings or is held for this charge, else nothing (HC9). The words are
     * {@link ChargeText#cardLine}'s.
     */
    static String statusLine(boolean enabled, long holdWall, String[] note) {
        return statusLine(enabled, holdWall, null, note);
    }

    static String statusLine(boolean enabled, long holdWall, String holdReason, String[] note) {
        return !enabled || note != null || holdWall > 0 ? ChargeText.cardLine(enabled, holdWall, holdReason, note, null) : "";
    }

    /** The big card's figures, each {value, caption}, in order, a missing one left out (HC16): the gain, the energy, the duration. */
    static String[][] figures(ChargeLog.Summary last) {
        String[][] all = new String[3][];
        int n = 0;
        if (!Double.isNaN(last.startPct) && !Double.isNaN(last.endPct) && last.endPct > last.startPct) {
            all[n++] = new String[] {"+" + ChargeText.pct(last.endPct - last.startPct), ChargeText.number(last.startPct) + ARROW + ChargeText.pct(last.endPct)};
        }
        if (!Double.isNaN(last.chargerKwh) && last.chargerKwh > 0) {
            all[n++] = new String[] {ChargeText.kwh(last.chargerKwh), "from the charger"};
        } else if (!Double.isNaN(last.carKwh)) {
            all[n++] = new String[] {ChargeText.kwh(last.carKwh), "measured by the car"};
        }
        all[n++] = new String[] {ChargeText.duration(last.durationMs), "duration"};
        return java.util.Arrays.copyOf(all, n);
    }

    /** A text's width in dp at a size in sp, bold or not: the view measures it, a test models it. */
    interface Measure {
        float width(String text, float sp, boolean bold);
    }

    /** Whether a word of a figure's value is a unit ("%", "kWh", "h", "min") and not a number ("+25.9", "28.5", "7"). */
    static boolean isUnit(String word) {
        return "0123456789+-".indexOf(word.charAt(0)) < 0;
    }

    /** The size of a value's units when its numbers are {@code sp} (HC26): CHARGE_CARD_UNIT_SP at the full size, the same proportion when the values shrink. */
    static float unitSp(float sp) {
        return sp * Theme.CHARGE_CARD_UNIT_SP / Theme.CHARGE_CARD_FIGURE_SP;
    }

    /** A value's width in dp: its numbers bold at {@code sp}, its units regular at {@link #unitSp}, CHARGE_CARD_UNIT_GAP_DP between every two words. */
    static float valueWidth(String value, Measure m, float sp) {
        String[] words = value.split(" ");
        float sum = Theme.CHARGE_CARD_UNIT_GAP_DP * (words.length - 1);
        for (String w : words) {
            sum += isUnit(w) ? m.width(w, unitSp(sp), false) : m.width(w, sp, true);
        }
        return sum;
    }

    /** A column's natural width: the wider of its value (at {@code sp}) and its caption. */
    private static float natural(String[] figure, Measure m, float sp) {
        return Math.max(valueWidth(figure[0], m, sp), m.width(figure[1], Theme.CHARGE_CARD_CAPTION_SP, false));
    }

    /** The figures' total width at a value size: their columns and the gaps between. */
    static float figuresWidth(String[][] figures, Measure m, float sp) {
        float sum = Theme.CHARGE_CARD_FIGURE_GAP_DP * Math.max(0, figures.length - 1);
        for (String[] f : figures) {
            sum += natural(f, m, sp);
        }
        return sum;
    }

    /** The value size in sp (HC16): CHARGE_CARD_FIGURE_SP, or the largest whole size under it, at least CHARGE_CARD_FIGURE_MIN_SP, at which the figures fit {@code room} dp; all values share it. */
    static float figureSize(String[][] figures, Measure m, float room) {
        for (float sp = Theme.CHARGE_CARD_FIGURE_SP; sp > Theme.CHARGE_CARD_FIGURE_MIN_SP; sp -= 1) {
            if (figuresWidth(figures, m, sp) <= room) {
                return sp;
            }
        }
        return Theme.CHARGE_CARD_FIGURE_MIN_SP;
    }

    /** The columns' widths in dp at a value size: their natural widths, or when they do not fit {@code room} the narrow ones keep theirs and the wide ones share the rest equally. */
    static float[] columnWidths(String[][] figures, Measure m, float sp, float room) {
        int n = figures.length;
        float[] out = new float[n];
        float[] want = new float[n];
        for (int i = 0; i < n; i++) {
            want[i] = natural(figures[i], m, sp);
        }
        float left = room - Theme.CHARGE_CARD_FIGURE_GAP_DP * Math.max(0, n - 1);
        boolean[] kept = new boolean[n];
        int open = n;
        boolean moved = true;
        while (moved && open > 0) {
            moved = false;
            float share = left / open;
            for (int i = 0; i < n; i++) {
                if (!kept[i] && want[i] <= share) {
                    kept[i] = true;
                    out[i] = want[i];
                    left -= want[i];
                    open--;
                    moved = true;
                }
            }
        }
        for (int i = 0; i < n; i++) {
            if (!kept[i]) {
                out[i] = left / open;
            }
        }
        return out;
    }

    /** What a text's width is, in the size and weight it is drawn at. */
    interface Fit {
        float width(String text);
    }

    /** {@code s} as it is, or cut with an ellipsis so it fits {@code room}; just the ellipsis when not even one letter does. */
    static String ellipsize(String s, Fit fit, float room) {
        if (fit.width(s) <= room) {
            return s;
        }
        for (int n = s.length() - 1; n > 0; n--) {
            String cut = s.substring(0, n).trim() + ELLIPSIS;
            if (fit.width(cut) <= room) {
                return cut;
            }
        }
        return ELLIPSIS;
    }
}
