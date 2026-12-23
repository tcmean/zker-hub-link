package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.List;

/**
 * What the This charge page shows for a session at a moment (charging-page CP9, CP13, CP14, CP24, O8-O14): the pill, the time left, the battery card, the
 * tiles, the rows, the efficiency split, the Trip 2 strip and the explanations. Pure Java with no view, so the plain JVM runs every case; the activity
 * only draws what this says. Nothing here reads a file or the car.
 */
final class ChargeFace {
    /** The pill's tone, numbered as {@link Theme#pillColour}: green, amber, grey. */
    static final int GREEN = 0;
    static final int AMBER = 1;
    static final int GREY = 3;
    private static final String DASH = "-";
    private static final String SPACE = " ";

    private ChargeFace() {
    }

    /* ------------------------------------------------------------------ small texts */

    /** A number to one decimal always ("64.0"), never "-0.0". */
    static String fix1(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return DASH;
        }
        double r = Math.round(v * Theme.CHARGE_TEN) / Theme.CHARGE_TEN;
        return String.valueOf(r == 0 ? 0.0 : r);
    }

    /** Charger kWh preserving up to 3 non-zero decimals ("56.0", "56.84", "56.845"), never "-0.0". */
    static String fixKwh(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            return DASH;
        }
        long scaled = Math.round(v * Theme.MS_PER_S);
        if (scaled == 0) {
            return "0.0";
        }
        boolean neg = scaled < 0;
        long abs = Math.abs(scaled);
        long whole = abs / Theme.MS_PER_S;
        long frac = abs % Theme.MS_PER_S;
        long ten = (long) Theme.CHARGE_TEN;
        long d1 = frac / Theme.PERCENT;
        long d2 = (frac / ten) % ten;
        long d3 = frac % ten;
        StringBuilder sb = new StringBuilder();
        if (neg) {
            sb.append("-");
        }
        sb.append(whole).append(".").append(d1);
        if (d3 != 0) {
            sb.append(d2).append(d3);
        } else if (d2 != 0) {
            sb.append(d2);
        }
        return sb.toString();
    }

    /** The header's date: "15 Dec, 17:45". */
    static String headDate(long start, java.util.TimeZone zone) {
        String w = ChargeText.when(start, zone);
        int cut = w.indexOf(SPACE, w.indexOf(SPACE) + 1);
        return cut < 0 ? w : w.substring(0, cut) + "," + w.substring(cut);
    }

    /** A length of time with seconds under an hour: "2 min 56 s", "1 h 53 min". */
    static String clock(long ms) {
        long s = Math.max(0, ms) / Theme.CHARGE_SECOND_MS;
        long perMin = Theme.S_PER_MIN;
        long perHour = Theme.CHARGE_HOUR_MS / Theme.CHARGE_SECOND_MS;
        if (s >= perHour) {
            return s / perHour + " h " + s / perMin % perMin + " min";
        }
        return s / perMin + " min " + (s % perMin < Theme.CHARGE_TEN ? "0" : "") + s % perMin + " s";
    }

    /** How long ago a reading is: "20 s", "3 min". */
    static String ago(long ms) {
        long s = Math.max(0, ms) / Theme.CHARGE_SECOND_MS;
        return s < Theme.S_PER_MIN ? s + " s" : s / Theme.S_PER_MIN + " min";
    }

    /** A duration as figure and unit parts for a tile or the strip: {"7", "min"} or {"1", "h", " 53", "min"}; odd places are units. */
    static String[] durationParts(long ms) {
        long minutes = Math.max(0, ms) / Theme.CHARGE_MINUTE_MS;
        long perHour = Theme.CHARGE_HOUR_MS / Theme.CHARGE_MINUTE_MS;
        if (minutes >= perHour) {
            return new String[] {String.valueOf(minutes / perHour), "h", SPACE + minutes % perHour, "min"};
        }
        return new String[] {String.valueOf(minutes), "min"};
    }

    /* ------------------------------------------------------------------ the pill */

    /** The pill at the header's right: its words, its tone and whether its dot breathes. */
    static final class Pill {
        final String text;
        final int tone;
        final boolean breathes;

        Pill(String text, int tone, boolean breathes) {
            this.text = text;
            this.tone = tone;
            this.breathes = breathes;
        }
    }

    /**
     * The pill (O13, O14): live and fresh is Charging, live and stale Waiting for readings. After the end: the car's own finish is "Reached 80 %" when
     * the end is within half a point of the limit, "Stopped at 62 %" when it is lower, "Completed" when the limit or the end is not known; the fallback and
     * a drive-off say what they are; the cable out is Unplugged; a stop by the user, Exit, turning off and the time cap are Tracking stopped; the rest
     * (lost readings, ended unseen, damaged, unknown) are Readings lost.
     */
    static Pill pill(boolean live, boolean stale, String reason, double endPct, double limitPct) {
        if (live) {
            return stale ? new Pill("Waiting for readings", AMBER, false) : new Pill("Charging", GREEN, true);
        }
        if (ChargeRules.Reason.FINISHED.name().equals(reason)) {
            if (Double.isNaN(limitPct) || Double.isNaN(endPct)) {
                return new Pill("Completed", GREEN, false);
            }
            return endPct >= limitPct - Theme.CHARGE_REACHED_POINTS ? new Pill("Reached " + ChargeText.pct(limitPct), GREEN, false)
                    : new Pill("Stopped at " + ChargeText.pct(endPct), GREEN, false);
        }
        if (ChargeRules.Reason.FINISHED_FALLBACK.name().equals(reason)) {
            return new Pill("Completed", GREEN, false);
        }
        if (ChargeRules.Reason.UNPLUGGED.name().equals(reason) || ChargeRules.Reason.DRIVEN_OFF.name().equals(reason)) {
            return new Pill("Unplugged", GREY, false);
        }
        if (ChargeRules.Reason.STOPPED.name().equals(reason) || ChargeRules.Reason.EXIT.name().equals(reason)
                || ChargeRules.Reason.TURNED_OFF.name().equals(reason) || ChargeRules.Reason.TIME_CAP.name().equals(reason)) {
            return new Pill("Tracking stopped", AMBER, false);
        }
        return new Pill("Readings lost", AMBER, false);
    }

    /** True when the end shows as a glow (O10): the car's finish, the fallback and the cable out; a stop, a loss or a damaged file do not. */
    static boolean glows(String reason) {
        return ChargeRules.Reason.FINISHED.name().equals(reason) || ChargeRules.Reason.FINISHED_FALLBACK.name().equals(reason)
                || ChargeRules.Reason.UNPLUGGED.name().equals(reason);
    }

    /* ------------------------------------------------------------------ stale (O8) */

    /**
     * The age in ms of the newest row that holds a real power, voltage or current (O8), by the wall clock against the session's start. A row with
     * nothing but empty readings does not make the page fresh (attack 32); with no such row the age is that of the session's start.
     */
    static long readingAge(long start, List<ChargeMath.Pt> pts, long wallNow) {
        long newest = 0;
        for (ChargeMath.Pt p : pts) {
            if ((!Double.isNaN(p.kw) || !Double.isNaN(p.volts) || !Double.isNaN(p.amps)) && p.t > newest) {
                newest = p.t;
            }
        }
        return Math.max(0, wallNow - (start + newest));
    }

    static boolean stale(long ageMs) {
        return ageMs >= Theme.CHARGE_STALE_MS;
    }

    /* ------------------------------------------------------------------ time left (O11) */

    /**
     * The time to the limit in ms, or {@link Theme#CHARGE_NO_LEFT} when none is shown (T4, T5): no limit, no car percentage, the limit already reached, no rise. The rise is measured over
     * the longer of the last 2 minutes and the last 1 % of rise, at most 30 minutes, and divided by the time those two readings really span, so a gap
     * inside the window changes nothing (attack 37) and a slow AC charge in tenths does not flip (attack 36). Over 99 hours is not shown.
     */
    static long leftMs(List<ChargeMath.Pt> pts, double limitPct) {
        int n = -1;
        for (int i = pts.size() - 1; i >= 0 && n < 0; i--) {
            if (!Double.isNaN(pts.get(i).soc)) {
                n = i;
            }
        }
        if (n < 0 || Double.isNaN(limitPct) || limitPct <= pts.get(n).soc) {
            return Theme.CHARGE_NO_LEFT;
        }
        ChargeMath.Pt now = pts.get(n);
        long floor = now.t - Theme.CHARGE_LEFT_MAX_MS;
        ChargeMath.Pt two = null;
        ChargeMath.Pt rise = null;
        ChargeMath.Pt first = null;
        for (int i = 0; i <= n; i++) {
            ChargeMath.Pt p = pts.get(i);
            if (Double.isNaN(p.soc) || p.t < floor || p.t > now.t) {
                continue;
            }
            if (first == null) {
                first = p;
            }
            if (p.t <= now.t - Theme.CHARGE_LEFT_MIN_MS) {
                two = p;
            }
            if (p.soc <= now.soc - Theme.CHARGE_LEFT_RISE_PCT) {
                rise = p;
            }
        }
        ChargeMath.Pt from = two == null ? first : two;
        if (rise != null && (from == null || rise.t < from.t)) {
            from = rise;
        }
        if (from == null || now.t <= from.t || now.soc <= from.soc) {
            return Theme.CHARGE_NO_LEFT;
        }
        double perMs = (now.soc - from.soc) / (now.t - from.t);
        double left = (limitPct - now.soc) / perMs;
        if (Double.isNaN(left) || Double.isInfinite(left) || left < 0 || left > Theme.CHARGE_LEFT_HIDE_H * Theme.CHARGE_HOUR_MS) {
            return Theme.CHARGE_NO_LEFT;
        }
        return Math.round(left);
    }

    /** The time left in words: at least "1 min", then "5 min", "1 h 20 min". */
    static String leftText(long ms) {
        long minutes = Math.max(1, Math.round(ms / (double) Theme.CHARGE_MINUTE_MS));
        long perHour = Theme.CHARGE_HOUR_MS / Theme.CHARGE_MINUTE_MS;
        return minutes >= perHour ? minutes / perHour + " h " + minutes % perHour + " min" : minutes + " min";
    }

    /* ------------------------------------------------------------------ the battery card */

    /** The battery card: its figures (NaN where none) and the words around the bar; {@code right} is three parts, the middle one in bold. */
    static final class Battery {
        double now = Double.NaN;
        double start = Double.NaN;
        double limit = Double.NaN;
        /** The big figure: "64.0", or "+4.2" for an estimate; "-" when none. */
        String big = DASH;
        boolean estimate;
        String[] right = {"", "", ""};
        String startLabel = "";
        String limitLabel = "";

        boolean bar() {
            return !Double.isNaN(now);
        }
    }

    /**
     * The battery card of a session. {@code startPct} is the first car percentage of the session when live (CP24a), the stored start when finished;
     * {@code nowPct} the newest car percentage, or the end percentage; {@code estPct} the "+x %" worked out from the energy (as today) for a charge the
     * car gave no percentage for. {@code leftMs} is {@link Theme#CHARGE_NO_LEFT} when hidden.
     */
    static Battery battery(boolean live, boolean stale, boolean late, double startPct, double nowPct, double limitPct, double estPct, long leftMs, long ageMs) {
        Battery b = new Battery();
        b.limit = limitPct;
        if (!Double.isNaN(nowPct)) {
            b.now = nowPct;
            b.start = Double.isNaN(startPct) ? nowPct : startPct;
            b.big = fix1(nowPct);
            if (live) {
                if (stale) {
                    b.right = new String[] {"Last reading " + ago(ageMs) + " ago", "", ""};
                } else if (leftMs >= 0 && !Double.isNaN(limitPct)) {
                    b.right = new String[] {"About ", leftText(leftMs), " to " + ChargeText.pct(limitPct)};
                }
            } else if (!Double.isNaN(startPct) && nowPct >= startPct) {
                b.right = new String[] {"", "+" + ChargeText.pct(nowPct - startPct), " added"};
            }
            if (!Double.isNaN(startPct)) {
                b.startLabel = fix1(startPct) + " % " + (late ? "when opened" : "at start");
            }
            if (!Double.isNaN(limitPct)) {
                b.limitLabel = "Limit " + ChargeText.pct(limitPct);
            }
        } else if (!Double.isNaN(estPct)) {
            b.estimate = true;
            b.big = "+" + fix1(estPct);
            b.right = new String[] {"charged (est.)", "", ""};
        }
        return b;
    }

    /* ------------------------------------------------------------------ the tiles and rows */

    static final int INK = 0;
    static final int POWER = 1;
    static final int VOLTS = 2;
    static final int AMPS = 3;
    static final int PCT = 4;

    /** One tile: its label, its figure as parts (even places figures, odd places units) and its colour kind. */
    static final class Tile {
        final String label;
        final String[] parts;
        final int kind;

        Tile(String label, String[] parts, int kind) {
            this.label = label;
            this.parts = parts;
            this.kind = kind;
        }
    }

    private static String[] one(double v, String unit) {
        return new String[] {fix1(v), unit};
    }

    /** The four tiles of a running charge: the newest power, voltage and current, and the energy added so far. */
    static Tile[] liveTiles(double kw, double volts, double amps, double kwh) {
        return new Tile[] {new Tile("Power", one(kw, "kW"), POWER), new Tile("Voltage", one(volts, "V"), VOLTS), new Tile("Current", one(amps, "A"), AMPS),
            new Tile("Energy added", one(kwh, "kWh"), INK)};
    }

    /** The four tiles of a finished charge: energy (the charger's figure when typed and the charge is whole, else the car's), peak power, duration, efficiency. */
    static Tile[] doneTiles(double energyKwh, double peakKw, long durationMs, double efficiencyPct) {
        return doneTiles(energyKwh, false, peakKw, durationMs, efficiencyPct);
    }

    static Tile[] doneTiles(double energyKwh, boolean fromCharger, double peakKw, long durationMs, double efficiencyPct) {
        String energy = fromCharger ? fixKwh(energyKwh) : fix1(energyKwh);
        return new Tile[] {new Tile("Energy added", new String[] {energy, "kWh"}, POWER), new Tile("Peak power", peakKw > 0 ? one(peakKw, "kW") : new String[] {DASH, "kW"}, VOLTS),
            new Tile("Duration", durationParts(durationMs), INK), new Tile("Efficiency", one(efficiencyPct, "%"), AMPS)};
    }

    /** A label on the left and its value on the right. */
    static final class Row {
        final String name;
        final String value;

        Row(String name, String value) {
            this.name = name;
            this.value = value;
        }
    }

    /** The rows of So far (a running charge): the time, the peak and average power and the battery added. A late charge says Tracked time (CP14). */
    static List<Row> soFar(boolean late, long trackedMs, double peakKw, double avgKw, double addedPct) {
        List<Row> rows = new ArrayList<>();
        rows.add(new Row(late ? "Tracked time" : "Charging time", clock(trackedMs)));
        rows.add(new Row("Peak power", peakKw > 0 ? fix1(peakKw) + " kW" : DASH));
        rows.add(new Row("Average power", !Double.isNaN(avgKw) && avgKw > 0 ? fix1(avgKw) + " kW" : DASH));
        if (!Double.isNaN(addedPct)) {
            rows.add(new Row("Battery added", (addedPct >= 0 ? "+" : "") + fix1(addedPct) + " %"));
        }
        return rows;
    }

    /** The rows of the Session summary (a finished charge): the charger's figure when typed, what the car measured, the average power. */
    static List<Row> summary(double chargerKwh, double carKwh, double avgKw) {
        List<Row> rows = new ArrayList<>();
        if (!Double.isNaN(chargerKwh) && chargerKwh > 0) {
            rows.add(new Row("From the charger", fixKwh(chargerKwh) + " kWh"));
        }
        rows.add(new Row("Measured by the car", fix1(carKwh) + " kWh"));
        rows.add(new Row("Average power", !Double.isNaN(avgKw) && avgKw > 0 ? fix1(avgKw) + " kW" : DASH));
        return rows;
    }

    /* ------------------------------------------------------------------ the efficiency card */

    /** The efficiency card: the bar's three parts in kWh (NaN where not drawn), the figure in percent, or the reason there is none. */
    static final class Split {
        double total = Double.NaN;
        double into = Double.NaN;
        double inside = Double.NaN;
        double before = Double.NaN;
        double pct = Double.NaN;
        String blank = "";
        boolean check;
        /** The car's figure does not lie between the battery's and the charger's, so where the energy went is unknown: {@link #inside} is the whole loss. */
        boolean whole;

        String lossTitle() {
            return whole ? "Lost in total" : "Lost inside the car";
        }
    }

    /**
     * The efficiency split of a stored charge. The figure is the charger ratio when it shows, else the car's (the same rule as History's average), so a late
     * charge, whose charger figure covers the whole charge, has the car's (CP14). The bar is the energy from the charger when that ratio is used, else the
     * car's; "lost inside the car" is the car's energy less what reached the battery, "lost before the car" the charger's less the car's.
     */
    static Split split(ChargeLog.Summary s, double todayCapacity) {
        Split out = new Split();
        ChargeMath.Ratios r = ChargeSessions.ratios(s, todayCapacity);
        out.check = r.checkCharger;
        boolean viaCharger = r.intoBatteryOverCharger != null && r.intoBatteryOverCharger.range != null;
        boolean viaCar = r.intoBatteryOverCar != null && r.intoBatteryOverCar.range != null;
        if (!viaCharger && !viaCar) {
            boolean typed = !Double.isNaN(s.chargerKwh);
            ChargeMath.Ratio why = typed && r.intoBatteryOverCharger != null && r.intoBatteryOverCharger.blank != null ? r.intoBatteryOverCharger : r.intoBatteryOverCar;
            out.blank = why == null || why.blank == null ? "" : why.blank;
            return out;
        }
        ChargeMath.Ratio used = viaCharger ? r.intoBatteryOverCharger : r.intoBatteryOverCar;
        if (viaCharger && used.range.value > Theme.CHARGE_PERCENT) {
            // a charger figure under what reached the battery cannot be right (T13): said, never drawn as more than the whole
            out.blank = ChargeMath.CHECK_FIGURES;
            return out;
        }
        if (!viaCharger && used.range.value > Theme.CHARGE_PERCENT) {
            // the car measured less than the battery gained: its ratio is over the whole and is not shown
            out.blank = ChargeMath.CHECK_FIGURES;
            return out;
        }
        double capacity = ChargeSessions.capacity(s, todayCapacity);
        out.pct = used.range.value;
        out.into = ChargeMath.gain(s.startPct, s.endPct, capacity).value;
        out.total = viaCharger ? s.chargerKwh : s.carKwh;
        out.inside = Math.max(0, s.carKwh - out.into);
        if (viaCharger && (s.carKwh < out.into || s.carKwh > s.chargerKwh)) {
            // the car's figure is under what the battery gained, or over the charger's, so the split is unknown: one row, all that was lost between the charger and the battery
            out.whole = true;
            out.inside = s.chargerKwh - out.into;
        } else if (viaCharger && s.chargerKwh > s.carKwh) {
            out.before = s.chargerKwh - s.carKwh;
        }
        return out;
    }

    /** The share of a bar's width a part of the split takes, 0 to 1 (never negative, never past the whole). */
    static double share(double part, double total) {
        return Double.isNaN(part) || Double.isNaN(total) || total <= 0 ? 0 : Math.max(0, Math.min(1, part / total));
    }

    /* ------------------------------------------------------------------ Trip 2 strip */

    /** One figure of the strip: its parts (figures and units) and the caption under it. */
    static final class Cell {
        final String[] parts;
        final String caption;

        Cell(String[] parts, String caption) {
            this.parts = parts;
            this.caption = caption;
        }
    }

    /**
     * The Trip 2 strip under the chart (CP13, CP21): only the figures the car gave, in the drawn order; nothing at all when it gave none. The distance is
     * the car's one decimal, else worked out, marked "≈" and "calculated"; a figure the car did not give is left out, never shown as 0.
     */
    static List<Cell> strip(ChargeLog.Summary s) {
        List<Cell> cells = new ArrayList<>();
        if (!Double.isNaN(s.tripKm)) {
            cells.add(s.tripKmReal ? new Cell(one(s.tripKm, "km"), "distance") : new Cell(new String[] {"≈ " + Math.round(s.tripKm), "km"}, "calculated"));
        }
        if (!Double.isNaN(s.tripAvg)) {
            cells.add(new Cell(one(s.tripAvg, "kWh/100 km"), "average use"));
        }
        if (!Double.isNaN(s.tripKwh)) {
            cells.add(new Cell(one(s.tripKwh, "kWh"), "energy used"));
        }
        if (!Double.isNaN(s.tripSpeed)) {
            cells.add(new Cell(new String[] {String.valueOf(Math.round(s.tripSpeed)), "km/h"}, "average speed"));
        }
        if (!Double.isNaN(s.tripSeconds)) {
            cells.add(new Cell(durationParts(Math.round(s.tripSeconds * Theme.CHARGE_SECOND_MS)), "driving time"));
        }
        return cells;
    }

    /* ------------------------------------------------------------------ the explanations ("i") */

    /** One explanation: a title, the page's own figure for it and what it means. */
    static final class Note {
        final String title;
        final String value;
        final String text;

        Note(String title, String value, String text) {
            this.title = title;
            this.value = value;
            this.text = text;
        }
    }

    /** A number to two decimals ("1.02"), rounded half up on its printed digits. */
    static String fix2(double v) {
        long hundredths = (long) Math.floor(v * Theme.CHARGE_PERCENT + 0.5 + Theme.CHARGE_HALF_UP_SLACK);   // the slack keeps 1.485 from falling to 1.48
        long whole = (long) Theme.CHARGE_PERCENT;
        return (hundredths / whole) + "." + Long.toString(hundredths % whole + whole).substring(1);
    }

    /**
     * The "Battery size" note's text (CP34, CP36): where the size came from, the car's reading and how the size follows from it, what 1 % of battery is
     * worth, and, when the charge has a car kWh and a gain of at least 1 %, what the car measured for each 1 %. {@code source} is "typed", "car" or "own"
     * (the charge's recorded size, none in use now). Every figure is worked out from the stored reading {@code raw}, the {@code size} and this charge; a
     * missing figure drops its sentence.
     */
    static String sizeText(String source, double raw, double size, double carKwh, double gainPct) {
        double fromCar = ChargeTrip.carKwh(raw);
        boolean car = "car".equals(source) && !Double.isNaN(fromCar);
        String reading = "The car reports " + ChargeTrip.rawText(raw) + " Ah";
        StringBuilder out = new StringBuilder();
        if (car) {
            out.append(reading).append(". ").append(ChargeTrip.rawText(raw)).append(" Ah \u00d7 ").append((long) Theme.CHARGE_PACK_VOLTS).append(" V (published) = ")
                    .append(fix1(fromCar)).append(" kWh.");
        } else if ("own".equals(source)) {
            out.append("Recorded with this charge.");
        } else {
            out.append("Set by you in Settings.");
            if (!Double.isNaN(fromCar)) {
                out.append(SPACE).append(reading).append(", which is ").append(fix1(fromCar)).append(" kWh.");
            }
        }
        double perPct = size / Theme.CHARGE_PERCENT;
        if (!Double.isNaN(perPct)) {
            out.append(" So 1 % of battery is about ").append(car ? fix2(raw / Theme.CHARGE_PERCENT) + " Ah, or " : "").append(fix2(perPct)).append(" kWh.");
        }
        if (!Double.isNaN(carKwh) && carKwh > 0 && !Double.isNaN(gainPct) && gainPct >= 1) {
            double measured = carKwh / gainPct;
            out.append(" In this charge the car measured ").append(fix2(measured)).append(" kWh for each 1 % gained");
            out.append(!Double.isNaN(perPct) && measured > perPct ? "; the difference is loss and the battery's higher voltage while charging." : ".");
        }
        return out.append(" A wrong size makes the efficiency wrong, in every charge.").toString();
    }

    /**
     * The sheet behind an "i" (cp-info): the drawn texts with this charge's figures; an entry whose figure the charge does not have is left out. A running
     * charge gets the entries that mean something before the end.
     */
    static List<Note> explain(ChargeLog.Summary s, boolean live, double capacity, double peakKw, double avgKw, double coverage, Split split, String sizeSource, double carRaw, double carKwh, double gainPct) {
        List<Note> out = new ArrayList<>();
        boolean charger = !Double.isNaN(s.chargerKwh) && s.chargerKwh > 0;
        if (!live && charger) {
            out.add(new Note("From the charger", fixKwh(s.chargerKwh) + " kWh.", "The energy on the charger’s screen or receipt. You type it in."));
        }
        if (!Double.isNaN(s.carKwh)) {
            out.add(new Note("Measured by the car", fix1(s.carKwh) + " kWh.", "What reached the car, added up from its own power readings."));
        }
        if (!Double.isNaN(avgKw) && avgKw > 0) {
            out.add(new Note("Average power", fix1(avgKw) + " kW.", "The car’s energy divided by the charging time."));
        }
        if (peakKw > 0) {
            out.add(new Note("Peak power", fix1(peakKw) + " kW.", "The highest power the car reported."));
        }
        if (!Double.isNaN(s.startPct) && !Double.isNaN(s.endPct)) {
            out.add(new Note("Battery", fix1(s.startPct) + " → " + ChargeText.pct(s.endPct) + ".", "Read from the car, to one decimal place."));
        }
        if (!Double.isNaN(capacity)) {
            out.add(new Note("Battery size", ChargeText.kwh(capacity) + ".", sizeText(sizeSource, carRaw, capacity, carKwh, gainPct)));
        }
        if (!live && !Double.isNaN(split.into)) {
            out.add(new Note("Into the battery", fix1(split.into) + " kWh.", "The battery % added × the battery size."));
        }
        if (!live && !Double.isNaN(split.pct)) {
            out.add(new Note("Efficiency", fix1(split.pct) + " %.", "Energy into the battery ÷ energy from the charger. Without a charger figure, the car’s measurement is used."));
        }
        if (!live && !Double.isNaN(split.inside)) {
            out.add(new Note(split.lossTitle(), fix1(split.inside) + " kWh.", split.whole ? "The charger’s figure minus what the battery gained. The car’s own figure doesn’t fit between them, so it can’t be split." : "Measured by the car, but not stored: mostly heat, and whatever the car used while charging."));
        }
        if (!live && !Double.isNaN(split.before)) {
            out.add(new Note("Lost before the car", fix1(split.before) + " kWh.", "The charger counted it, but the car did not measure it."));
        }
        if (!Double.isNaN(s.carLow) && !Double.isNaN(s.carHigh)) {
            out.add(new Note("Accuracy", fix1(s.carLow) + " to " + fix1(s.carHigh) + " kWh.", "The lowest and highest the car’s figure could be."));
        }
        if (!Double.isNaN(coverage)) {
            out.add(new Note("Readings received", Math.round(coverage * Theme.CHARGE_PERCENT) + " %.", "How much of the charge the app has readings for. Under 100 %, there are gaps."));
        }
        if (!Double.isNaN(s.tripAvg) || !Double.isNaN(s.tripKwh)) {
            out.add(new Note("Trip 2", "", "Average use counts driving only. Energy used also includes use while parked."));
        }
        return out;
    }
}
