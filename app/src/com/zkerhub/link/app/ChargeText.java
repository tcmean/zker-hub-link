package com.zkerhub.link.app;

/**
 * The words and bounds of the charging screens (charge-tracker E4). Pure Java, so the texts and the settings' limits run without a screen: how a ratio is
 * shown (its number only when the range is narrow enough, else the range and why), why a session ended (told apart when the A under 0.5 fallback ended it,
 * C7), the settings' steps and labels (C5, C3), and the About and home lines for the tracker, the drive and the probe's watch (C2, C4).
 */
final class ChargeText {
    static final String CHECK_CHARGER = "Check the charger figure";
    static final String TOO_SHORT = "Too short for a sure number";
    private static final String DASH = "-";
    private static final String DOT = " · ";
    private static final String TRACKER = "Charging tracker";
    private static final String TRACKING = "Tracking";
    private static final String OFF = "Off";

    private ChargeText() {
    }

    private static String tenths(double v) {
        return String.valueOf(Math.round(v * Theme.CHARGE_TEN) / Theme.CHARGE_TEN);
    }

    /** kWh to one decimal, or a dash. */
    static String kwh(double v) {
        return Double.isNaN(v) ? DASH : tenths(v) + " kWh";
    }

    /** A percentage as a whole number when it is one, else to one decimal; a dash when none. */
    static String pct(double v) {
        if (Double.isNaN(v)) {
            return DASH;
        }
        return (v == Math.rint(v) ? String.valueOf((long) v) : tenths(v)) + " %";
    }

    /** A number for an axis label: whole when it is, else one decimal. */
    static String number(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : tenths(v);
    }

    /** Formats a typed charger kWh figure preserving up to 3 decimal places (e.g. 2.49 stays "2.49", 2.495 stays "2.495"). */
    static String kwhInput(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(Math.round(v * Theme.CHARGE_W_PER_KW) / Theme.CHARGE_W_PER_KW);
    }

    private static final String[] MONTHS = "Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec".split(" ");

    /** A wall time as "3 Dec 22:10" in the zone given. */
    static String when(long wall, java.util.TimeZone zone) {
        java.util.Calendar c = java.util.Calendar.getInstance(zone);
        c.setTimeInMillis(wall);
        int minute = c.get(Theme.CHARGE_MINUTE_FIELD);
        return c.get(java.util.Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(java.util.Calendar.MONTH)] + " " + c.get(Theme.CHARGE_HOUR_FIELD) + ":"
                + (minute < Theme.CHARGE_TEN ? "0" : "") + minute;
    }

    /** The plot's readout at a touch: the time into the session and that sample's three values, or "no readings" inside a gap (T39). */
    static String sampleLine(long offsetMs, ChargeMath.Pt p) {
        if (p == null) {
            return duration(offsetMs) + DOT + "no readings";
        }
        return duration(offsetMs) + DOT + (Double.isNaN(p.kw) ? DASH : number(p.kw)) + " kW" + DOT + (Double.isNaN(p.volts) ? DASH : number(p.volts)) + " V"
                + DOT + (Double.isNaN(p.amps) ? DASH : number(p.amps)) + " A";
    }

    /** Hours and minutes, or minutes alone. */
    static String duration(long ms) {
        long minutes = ms / Theme.CHARGE_MINUTE_MS;
        long perHour = Theme.CHARGE_HOUR_MS / Theme.CHARGE_MINUTE_MS;
        return minutes >= perHour ? minutes / perHour + " h " + minutes % perHour + " min" : minutes + " min";
    }

    /** A ratio: "89.4 % (87.1 - 93.6)"; when the range is too wide for a number, the range alone and why; when blank, the reason; a dash for none. */
    static String ratio(ChargeMath.Ratio r) {
        if (r == null) {
            return DASH;
        }
        if (r.range == null) {
            return r.blank == null ? DASH : r.blank;
        }
        String range = tenths(r.range.low) + " - " + tenths(r.range.high);
        return r.show ? tenths(r.range.value) + " % (" + range + ")" : range + " %" + DOT + TOO_SHORT;
    }

    /** Simplified single-percentage ratio for the Charging page ("89.4 %"), omitting the uncertainty range in parentheses. */
    static String ratioSingle(ChargeMath.Ratio r) {
        if (r == null) {
            return DASH;
        }
        if (r.range == null) {
            return r.blank == null ? DASH : r.blank;
        }
        return r.show ? tenths(r.range.value) + " %" : tenths(r.range.value) + " %" + DOT + TOO_SHORT;
    }

    /** The reasons a record can carry and their words, in step (a lookup, not a switch: a string switch compiles to numbers a screen class may not hold). */
    private static final String[] REASONS = ("UNPLUGGED|FINISHED|FINISHED_FALLBACK|LOST_READINGS|DRIVEN_OFF|STOPPED|EXIT|TURNED_OFF|TIME_CAP|"
            + ChargeLog.ENDED_UNSEEN + "|" + ChargeLog.DAMAGED).split("\\|");
    private static final String[] WORDS = ("Unplugged|Finished|Finished (current under 0.5 A, fallback)|Lost readings|Driven off|"
            + "Stopped by you|Stopped by Exit|Turned off|Time cap|Ended unseen|Damaged").split("\\|");

    /** Why a session ended, in words (C7): the car's own signal and the fallback are told apart; a name nobody knows is Unknown. */
    static String reason(String name) {
        for (int i = 0; i < REASONS.length; i++) {
            if (REASONS[i].equals(name)) {
                return WORDS[i];
            }
        }
        return "Unknown";
    }

    /** True when the A under 0.5 fallback ended the session and not the car's own signal. */
    static boolean fallback(String name) {
        return ChargeRules.Reason.FINISHED_FALLBACK.name().equals(name);
    }

    /* ------------------------------------------------------------------ the settings */

    private static long most(long ms, long unit) {
        return ms / unit;
    }

    /** One step of the plug wait in minutes: 0 is Off, then 1 to the ruled most; a value outside is brought inside. */
    static long stepWait(long minutes, int dir) {
        return Math.max(0, Math.min(most(Theme.CHARGE_WAIT_MAX_MS, Theme.CHARGE_MINUTE_MS), minutes + dir));
    }

    /** One step of the wait while plugged in hours: 0 is Off, then 1 to the ruled most. */
    static long stepPlug(long hours, int dir) {
        return Math.max(0, Math.min(most(Theme.CHARGE_PLUG_WAIT_MAX_MS, Theme.CHARGE_HOUR_MS), hours + dir));
    }

    /** One step of the typed capacity in kWh: halves, between the Theme's bounds; with none set the first tap gives the start value. */
    static double stepCapacity(double kwh, int dir) {
        if (Double.isNaN(kwh)) {
            return Theme.CHARGE_CAP_START_KWH;
        }
        return Math.max(Theme.CHARGE_CAP_MIN_KWH, Math.min(Theme.CHARGE_CAP_MAX_KWH, kwh + dir * Theme.CHARGE_CAP_STEP_KWH));
    }

    static String waitLabel(long minutes) {
        return minutes == 0 ? OFF : minutes + " min";
    }

    static String plugLabel(long hours) {
        return hours == 0 ? OFF : hours + " h";
    }

    static String capacityLabel(double kwh) {
        return Double.isNaN(kwh) ? "Not set" : tenths(kwh) + " kWh";
    }

    /* ------------------------------------------------------------------ the lines of About and the home card */

    /**
     * About's charging tracker row (C2). {@code note} is the title and text in the service's status record, which are the notification's (null when none or stale): it says tracking, waiting
     * or plugged. With none the tracker is off, and the stores say why: the setting, a refused start, a hold for this charge, or nothing.
     */
    static String trackerLine(boolean enabled, long holdWall, String failure, String[] note) {
        return trackerLine(enabled, holdWall, null, failure, note);
    }

    static String trackerLine(boolean enabled, long holdWall, String holdReason, String failure, String[] note) {
        if (!enabled) {
            return OFF + DOT + "turned off in Settings";
        }
        if (note != null) {
            return tracking(note) ? TRACKING + DOT + note[0].substring((TRACKER + DOT).length()) : note[1];
        }
        if (failure != null) {
            return OFF + DOT + failure;
        }
        if (holdWall > 0) {
            return OFF + DOT + (ChargeRules.isFinishedHold(holdReason) ? "charge finished" : "until you unplug");
        }
        return OFF + DOT + "not charging";
    }

    /**
     * The plug type as shown, counted and shared (home-cards HC27): "AC" or "DC" from the stored text, which is the car's raw code (605225217 or 0x24130101 is AC,
     * 605225218 or 0x24130102 is DC) or the words AC and DC in any case; anything else, a code nobody knows included, is "" and never shows as a number. The stored text
     * is not rewritten.
     */
    static String plugKind(String stored) {
        if (stored == null) {
            return "";
        }
        String t = stored.trim();
        if (t.equalsIgnoreCase("ac") || isCode(t, ChargeReader.PLUG_AC)) {
            return "AC";
        }
        return t.equalsIgnoreCase("dc") || isCode(t, ChargeReader.PLUG_DC) ? "DC" : "";
    }

    /** Whether a stored text, decimal or 0x hex, is this code of the car. */
    private static boolean isCode(String text, int code) {
        try {
            return Integer.decode(text) == code;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** Whether the service's status record says it is tracking (its title starts "Charging tracker · "), and not waiting or plugged in. */
    static boolean tracking(String[] note) {
        return note[0].startsWith(TRACKER + DOT);
    }

    /** About's row for the drive's service: running (and whether the developer switch keeps it through sleep), or stopped. */
    static String driveLine(boolean running, boolean kept) {
        return !running ? "Stopped" : kept ? "Running" + DOT + "kept through sleep (developer switch)" : "Running" + DOT + "stops when the screen sleeps";
    }

    /** About's row for the probe's background watch. */
    static String watchLine(boolean running) {
        return running ? "Running" + DOT + "drive step" : OFF;
    }

    /** The home card's line: the tracker's state while it runs, else why it is off, else the last session. */
    static String cardLine(boolean enabled, long holdWall, String[] note, ChargeLog.Summary last) {
        return cardLine(enabled, holdWall, null, note, last);
    }

    static String cardLine(boolean enabled, long holdWall, String holdReason, String[] note, ChargeLog.Summary last) {
        if (!enabled) {
            return "Off in Settings";
        }
        if (note != null) {
            return trackerLine(true, holdWall, holdReason, null, note);
        }
        if (holdWall > 0) {
            return ChargeRules.isFinishedHold(holdReason) ? "Charge finished" : "Off until you unplug";
        }
        if (last == null) {
            return "No charges yet";
        }
        boolean gain = !Double.isNaN(last.startPct) && !Double.isNaN(last.endPct) && last.endPct > last.startPct;
        return "Not charging" + DOT + "last: " + (gain ? "+" + pct(last.endPct - last.startPct) + DOT : "") + kwh(last.carKwh) + DOT + duration(last.durationMs);
    }

    /** Extra last-session details for the home Charging card: date/time, plug type, peak power, SoC range and charger kWh when present. */
    static String cardDetail(ChargeLog.Summary last, ChargeLog.Trace trace, java.util.TimeZone zone) {
        if (last == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        out.append(when(last.start, zone));
        if (!plugKind(last.plug).isEmpty()) {
            out.append(DOT).append(plugKind(last.plug));
        }
        if (trace != null && !trace.points.isEmpty()) {
            double peak = ChargePlot.top(trace.points, ChargePlot.POWER);
            if (peak > 0) {
                out.append(DOT).append("Peak ").append(number(peak)).append(" kW");
            }
        }
        if (!Double.isNaN(last.startPct) && !Double.isNaN(last.endPct)) {
            out.append(DOT).append(pct(last.startPct)).append(" \u2192 ").append(pct(last.endPct));
        }
        if (!Double.isNaN(last.chargerKwh)) {
            out.append(DOT).append("Charger ").append(kwhInput(last.chargerKwh)).append(" kWh");
        }
        return out.toString();
    }

    /** Whether the card offers Start: the tracker is on, held for this charge, and no service runs. */
    static boolean canStart(boolean enabled, long holdWall, String[] note) {
        return enabled && holdWall > 0 && note == null;
    }

    /**
     * Whether an open Charging page may ask the service to start when charging begins while the page is visible (F3 Option A):
     * enabled, no hold set (finished/Exit holds are never cleared automatically), not exited, and no running service or live trace.
     */
    static boolean canAutoStart(boolean enabled, long holdWall, String[] note, ChargeLog.Trace fresh, boolean exited) {
        return enabled && holdWall == 0 && note == null && fresh == null && !exited;
    }

    /** Formats a byte count cleanly as B, KB or MB. */
    static String bytes(long b) {
        long n = Math.max(0, b);
        double kib = Theme.CHARGE_KIB;
        if (n < kib) {
            return n + " B";
        }
        double kb = n / kib;
        if (kb < kib) {
            return tenths(kb) + " KB";
        }
        return tenths(kb / kib) + " MB";
    }

    /** Average charging power in kW across a session, or NaN when energy or duration is missing. */
    static double avgKw(double kwh, long durationMs) {
        if (Double.isNaN(kwh) || kwh < 0 || durationMs <= 0) {
            return Double.NaN;
        }
        return kwh / (durationMs / Theme.CHARGE_MS_PER_HOUR);
    }

    /** Aggregate statistics shown at the top of the Charging History page. */
    static final class HistoryStats {
        final int count;
        final int traces;
        final long diskBytes;
        final double totalCarKwh;
        final double totalChargerKwh;
        final long totalDurationMs;
        final double avgEfficiencyPct;
        final double avgGainPct;
        final int acCount;
        final int dcCount;

        HistoryStats(int count, int traces, long diskBytes, double totalCarKwh, double totalChargerKwh,
                long totalDurationMs, double avgEfficiencyPct, double avgGainPct, int acCount, int dcCount) {
            this.count = count;
            this.traces = traces;
            this.diskBytes = diskBytes;
            this.totalCarKwh = totalCarKwh;
            this.totalChargerKwh = totalChargerKwh;
            this.totalDurationMs = totalDurationMs;
            this.avgEfficiencyPct = avgEfficiencyPct;
            this.avgGainPct = avgGainPct;
            this.acCount = acCount;
            this.dcCount = dcCount;
        }
    }

    /** Computes aggregate statistics across stored charging sessions. */
    static HistoryStats historyStats(java.util.List<ChargeLog.Summary> all, long diskBytes, double todayCapacity) {
        int traces = 0;
        double carSum = 0;
        double chargerSum = 0;
        long durSum = 0;
        double effSum = 0;
        int effCount = 0;
        double gainSum = 0;
        int gainCount = 0;
        int ac = 0;
        int dc = 0;
        for (ChargeLog.Summary s : all) {
            if (s.traceKept) {
                traces++;
            }
            if (!Double.isNaN(s.carKwh) && s.carKwh > 0) {
                carSum += s.carKwh;
            }
            if (!Double.isNaN(s.chargerKwh) && s.chargerKwh > 0) {
                chargerSum += s.chargerKwh;
            }
            if (s.durationMs > 0) {
                durSum += s.durationMs;
            }
            if ("AC".equals(plugKind(s.plug))) {
                ac++;
            } else if ("DC".equals(plugKind(s.plug))) {
                dc++;
            }
            if (!Double.isNaN(s.startPct) && !Double.isNaN(s.endPct) && s.endPct >= s.startPct) {
                gainSum += s.endPct - s.startPct;
                gainCount++;
            }
            double eff = efficiency(s, todayCapacity);
            if (!Double.isNaN(eff)) {
                effSum += eff;
                effCount++;
            }
        }
        return new HistoryStats(all.size(), traces, diskBytes, carSum, chargerSum, durSum,
                effCount > 0 ? effSum / effCount : Double.NaN,
                gainCount > 0 ? gainSum / gainCount : Double.NaN, ac, dc);
    }

    /** The efficiency of one charge in percent for an average: the charger ratio when it shows, else the car's; NaN when neither does (a late charge has one of them only, CP14). */
    static double efficiency(ChargeLog.Summary s, double todayCapacity) {
        ChargeMath.Ratios r = ChargeSessions.ratios(s, todayCapacity);
        ChargeMath.Ratio best = r.intoBatteryOverCharger != null && r.intoBatteryOverCharger.range != null
                ? r.intoBatteryOverCharger
                : r.intoBatteryOverCar != null && r.intoBatteryOverCar.range != null ? r.intoBatteryOverCar : null;
        // over the whole cannot be right, whichever figure it comes from: the This charge page says "Check the figures", an average leaves it out
        return best != null && best.range != null && best.range.value <= Theme.CHARGE_PERCENT ? best.range.value : Double.NaN;
    }

    /** One calendar month of charges: the figures a closed month shows (CP7). {@code charges} is newest first. */
    static final class Month {
        final int year;
        /** 1 to 12. */
        final int month;
        final java.util.List<ChargeLog.Summary> charges = new java.util.ArrayList<>();
        double carKwh;
        double chargerKwh;
        long durationMs;
        double avgEfficiencyPct = Double.NaN;

        Month(int year, int month) {
            this.year = year;
            this.month = month;
        }

        int count() {
            return charges.size();
        }
    }

    /**
     * The charges grouped by the month of their start in {@code zone}, newest month first and newest charge first (CP7, T28). With each month: how many
     * charges, the car's and the charger's kWh, the time and the average efficiency. A charge belongs to its start's month in the zone given now, so a
     * change of zone regroups it.
     */
    static java.util.List<Month> months(java.util.List<ChargeLog.Summary> list, java.util.TimeZone zone, double todayCapacity) {
        java.util.List<ChargeLog.Summary> sorted = new java.util.ArrayList<>(list);
        java.util.Collections.sort(sorted, new java.util.Comparator<ChargeLog.Summary>() {
            @Override
            public int compare(ChargeLog.Summary a, ChargeLog.Summary b) {
                return Long.compare(b.start, a.start);
            }
        });
        java.util.List<Month> out = new java.util.ArrayList<>();
        java.util.Calendar cal = java.util.Calendar.getInstance(zone);
        for (ChargeLog.Summary s : sorted) {
            cal.setTimeInMillis(s.start);
            int year = cal.get(java.util.Calendar.YEAR);
            int month = cal.get(java.util.Calendar.MONTH) + 1;
            Month m = out.isEmpty() ? null : out.get(out.size() - 1);
            if (m == null || m.year != year || m.month != month) {
                m = new Month(year, month);
                out.add(m);
            }
            m.charges.add(s);
        }
        for (Month m : out) {
            double effSum = 0;
            int effCount = 0;
            for (ChargeLog.Summary s : m.charges) {
                m.carKwh += !Double.isNaN(s.carKwh) && s.carKwh > 0 ? s.carKwh : 0;
                m.chargerKwh += !Double.isNaN(s.chargerKwh) && s.chargerKwh > 0 ? s.chargerKwh : 0;
                m.durationMs += Math.max(0, s.durationMs);
                double eff = efficiency(s, todayCapacity);
                if (!Double.isNaN(eff)) {
                    effSum += eff;
                    effCount++;
                }
            }
            m.avgEfficiencyPct = effCount > 0 ? effSum / effCount : Double.NaN;
        }
        return out;
    }
}
