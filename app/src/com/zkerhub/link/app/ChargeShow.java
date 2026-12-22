package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.List;

/**
 * What the This charge page shows for one session at one moment (charging-page T1-T17, T29): which session is on show, and from it the header, the
 * battery card, the tiles, the rows, the efficiency split and the Trip 2 strip. Pure Java with no view and no file read: the traces come in through a
 * source the caller gives, so a plain JVM test runs every case. The activity draws the result and nothing else.
 */
final class ChargeShow {
    private static final String KIND_AC = "AC";
    private static final String HINT_LIVE = "Add the charger’s kWh when the charge ends.";

    private ChargeShow() {
    }

    /** Where a trace comes from: the page gives the cache, a test its own. */
    interface Traces {
        ChargeLog.Trace of(long start);
    }

    /** The session on show. */
    static final class Choice {
        /** The stored (or just ended) summary; null while the session is open. */
        ChargeLog.Summary summary;
        ChargeLog.Trace trace;
        /** The session is open: its readings are still being written, or its writer has gone (then it is stale). */
        boolean live;
    }

    /**
     * Which session the page shows (O9, attack 33). A picked one (a History row) is that one, from its summary. With none picked, a live trace is it. With
     * none live, the session that was live when the page last looked ({@code heldStart}) stays on show with its stale pill until it has a summary: the page
     * never jumps to the previous charge because its writer stopped. Otherwise the newest stored charge. Nothing is chosen when there is no charge at all.
     *
     * @param fresh the open trace written lately, or null ({@link ChargeSessions#live})
     * @param all every stored summary, oldest first
     */
    static Choice choose(ChargeLog.Trace fresh, long heldStart, long selected, List<ChargeLog.Summary> all, Traces traces) {
        Choice c = new Choice();
        if (fresh != null && (selected == 0 || selected == fresh.start)) {
            c.live = true;
            c.trace = fresh;
            c.summary = ChargeLog.summarise(fresh, "");
            return c;
        }
        ChargeLog.Summary pick = null;
        for (ChargeLog.Summary s : all) {
            if (selected != 0 && s.start == selected) {
                pick = s;
            }
        }
        if (selected == 0 && heldStart != 0) {
            ChargeLog.Summary stored = null;
            for (ChargeLog.Summary s : all) {
                if (s.start == heldStart) {
                    stored = s;
                }
            }
            if (stored == null) {
                ChargeLog.Trace held = traces.of(heldStart);
                if (held != null && !held.damaged) {
                    c.trace = held;
                    c.live = held.reason == null;
                    c.summary = ChargeLog.summarise(held, held.reason == null ? "" : held.reason);
                    return c;
                }
            }
        }
        if (pick == null && selected == 0 && !all.isEmpty()) {
            pick = all.get(all.size() - 1);
        }
        if (pick != null) {
            c.summary = pick;
            c.trace = pick.traceKept ? traces.of(pick.start) : null;
        }
        return c;
    }

    /** What is worked out from a trace's points: it costs a pass over them, so the page keeps it for as long as the trace is the same object. */
    static final class Heavy {
        ChargeMath.Energy energy;
        double peakKw;
        double firstSoc = Double.NaN;
        double lastSoc = Double.NaN;
        double targetSoc = Double.NaN;
        long lastMs;
        ChargeMath.Pt lastReal;
        boolean recordedSoc;
        long leftMs = Theme.CHARGE_NO_LEFT;
    }

    static Heavy heavy(List<ChargeMath.Pt> pts) {
        Heavy h = new Heavy();
        h.energy = ChargeMath.energy(pts);
        h.peakKw = ChargePlot.top(pts, ChargePlot.POWER);
        for (ChargeMath.Pt p : pts) {
            if (!Double.isNaN(p.soc)) {
                if (Double.isNaN(h.firstSoc)) {
                    h.firstSoc = p.soc;
                }
                h.lastSoc = p.soc;
            }
            if (!Double.isNaN(p.kw) || !Double.isNaN(p.volts) || !Double.isNaN(p.amps)) {
                h.lastReal = p;
            }
            h.lastMs = Math.max(h.lastMs, p.t);
        }
        h.targetSoc = ChargePlot.latestTargetSoc(pts);
        h.recordedSoc = ChargePlot.hasRecordedSoc(pts);
        h.leftMs = ChargeFace.leftMs(pts, h.targetSoc);
        return h;
    }

    /** Everything the page draws. */
    static final class Page {
        boolean live;
        boolean stale;
        boolean late;
        /** No charge at all: today's empty state (T14). */
        boolean none;
        long start;
        String reason = "";
        String date = "";
        /** "AC", "DC" or "" when the plug is not known. */
        String kind = "";
        String provider = "";
        ChargeFace.Pill pill;
        ChargeFace.Battery battery;
        ChargeFace.Tile[] tiles;
        /** The first three tiles are the car's readings and show dimmed while they are stale. */
        boolean dimReadings;
        String rowsTitle = "";
        List<ChargeFace.Row> rows = new ArrayList<>();
        /** The amber line of a late charge; "" when the charge is whole. */
        String lateLine = "";
        ChargeFace.Split split;
        List<ChargeFace.Cell> strip = new ArrayList<>();
        List<ChargeFace.Note> notes = new ArrayList<>();
        /** The newest reading's numbers, which the motion glides to; null when a finished charge has none. */
        ChargeMotion.Frame frame;
        /** The kWh box: a finished charge has it, a running one has the hint instead (CP24d). */
        boolean charger;
        String hint = "";
        /** The charger kWh as stored, for the box. */
        String chargerText = "";
        /** Share is offered for a stored charge only (CP9). */
        boolean shareable;
        /** The glow and the finished figures fade belong to this reason (O10). */
        boolean glows;
        /** The efficiency, energy and so on of a finished charge, 0 when there is none, for the count-up. */
        double efficiencyPct = Double.NaN;
        double energyKwh = Double.NaN;
        /** The peak power the page shows (the Peak power tile or row), NaN with none; the chart marks the same figure (CP42). */
        double peakKw = Double.NaN;
    }

    /**
     * The page for a choice at a moment. {@code s} is the choice's summary with its pending figures merged ({@link ChargeSessions#withPending}); {@code heavy}
     * is {@link #heavy} of its trace (null with no trace).
     */
    static Page of(Choice choice, ChargeLog.Summary s, Heavy heavy, long wallNow, double todayCapacity, java.util.TimeZone zone) {
        return of(choice, s, heavy, wallNow, todayCapacity, "typed", Double.NaN, zone);
    }

    /** {@link #of} that also knows where today's size comes from ("typed", "car" or "none") and the car's raw figure, so the "i" pane can say how the size was reached. */
    static Page of(Choice choice, ChargeLog.Summary s, Heavy heavy, long wallNow, double todayCapacity, String todaySource, double carRaw, java.util.TimeZone zone) {
        Page v = new Page();
        if (s == null) {
            v.none = true;
            return v;
        }
        List<ChargeMath.Pt> pts = choice.trace == null ? new ArrayList<ChargeMath.Pt>() : choice.trace.points;
        Heavy h = heavy != null ? heavy : heavy(pts);
        v.live = choice.live;
        v.late = s.late;
        v.start = s.start;
        v.reason = s.reason;
        v.date = ChargeFace.headDate(s.start, zone);
        v.kind = ChargeText.plugKind(s.plug);
        v.provider = s.provider;
        double capacity = ChargeSessions.capacity(s, todayCapacity);
        String sizeSource = Double.isNaN(todayCapacity) ? "own" : todaySource;
        double estPct = ChargePlot.chargedPct(h.energy.kwh, capacity);
        double limit = Double.isNaN(h.targetSoc) ? s.limitPct : h.targetSoc;
        if (choice.live) {
            long age = ChargeFace.readingAge(s.start, pts, wallNow);
            v.stale = ChargeFace.stale(age);
            v.dimReadings = v.stale;
            ChargeMath.Pt last = h.lastReal;
            double kw = last == null ? Double.NaN : last.kw;
            double volts = last == null ? Double.NaN : last.volts;
            double amps = last == null ? Double.NaN : last.amps;
            v.frame = new ChargeMotion.Frame(kw, volts, amps, h.energy.kwh, h.lastSoc, h.lastMs);
            v.tiles = ChargeFace.liveTiles(kw, volts, amps, h.energy.kwh);
            v.pill = ChargeFace.pill(true, v.stale, null, h.lastSoc, limit);
            v.battery = ChargeFace.battery(true, v.stale, s.late, h.firstSoc, h.lastSoc, limit, estPct, v.stale ? Theme.CHARGE_NO_LEFT : h.leftMs, age);
            double added = Double.isNaN(h.firstSoc) || Double.isNaN(h.lastSoc) ? Double.NaN : h.lastSoc - h.firstSoc;
            v.rowsTitle = "So far";
            v.peakKw = h.peakKw;
            v.rows = ChargeFace.soFar(s.late, h.lastMs, h.peakKw, ChargeText.avgKw(h.energy.kwh, h.lastMs), added);
            v.lateLine = s.late ? "Already charging when the app opened. Counted from " + clockTime(s.start, zone) + "." : "";
            v.charger = false;
            v.hint = HINT_LIVE;
            v.shareable = false;
            v.strip = ChargeFace.strip(s);
            v.split = new ChargeFace.Split();
            v.notes = ChargeFace.explain(s, true, capacity, h.peakKw, ChargeText.avgKw(h.energy.kwh, h.lastMs), h.energy.coverage, v.split, sizeSource, carRaw, h.energy.kwh, added);
            return v;
        }
        double peak = Double.isNaN(s.peakKw) ? h.peakKw : s.peakKw;
        double avg = ChargeText.avgKw(s.carKwh, s.durationMs);
        boolean charger = !Double.isNaN(s.chargerKwh) && s.chargerKwh > 0;
        v.split = ChargeFace.split(s, todayCapacity);
        v.efficiencyPct = v.split.pct;
        v.pill = ChargeFace.pill(false, false, s.reason, Double.isNaN(s.endPct) ? h.lastSoc : s.endPct, limit);
        v.battery = ChargeFace.battery(false, false, s.late, s.startPct, s.endPct, limit, estPct, Theme.CHARGE_NO_LEFT, 0);
        v.energyKwh = charger && !s.late ? s.chargerKwh : s.carKwh;
        v.peakKw = peak;
        v.tiles = ChargeFace.doneTiles(v.energyKwh, charger && !s.late, peak, s.durationMs, v.split.pct);
        v.rowsTitle = "Session summary";
        v.rows = ChargeFace.summary(s.chargerKwh, s.carKwh, avg);
        v.lateLine = s.late ? "Already charging when the app opened. Counted from " + clockTime(s.start, zone) + "." : "";
        v.charger = true;
        v.chargerText = Double.isNaN(s.chargerKwh) ? "" : ChargeText.kwhInput(s.chargerKwh);
        v.shareable = true;
        v.glows = ChargeFace.glows(s.reason);
        v.strip = ChargeFace.strip(s);
        v.notes = ChargeFace.explain(s, false, capacity, peak, avg, choice.trace == null ? Double.NaN : h.energy.coverage, v.split, sizeSource, carRaw, s.carKwh,
                Double.isNaN(s.startPct) || Double.isNaN(s.endPct) ? Double.NaN : s.endPct - s.startPct);
        v.frame = new ChargeMotion.Frame(Double.NaN, Double.NaN, Double.NaN, v.energyKwh, Double.isNaN(s.endPct) ? h.lastSoc : s.endPct, s.durationMs);
        return v;
    }

    /** True when an open "i" pane was built with another size than the one in use now (CP35): it is built again. */
    static boolean paneStale(boolean infoOpen, double built, double now) {
        return infoOpen && Double.compare(built, now) != 0;
    }

    /** The time of day of a wall time as "17:45", the way the drawing writes the late line. */
    static String clockTime(long wall, java.util.TimeZone zone) {
        java.util.Calendar c = java.util.Calendar.getInstance(zone);
        c.setTimeInMillis(wall);
        int minute = c.get(Theme.CHARGE_MINUTE_FIELD);
        return c.get(Theme.CHARGE_HOUR_FIELD) + ":" + (minute < Theme.CHARGE_TEN ? "0" : "") + minute;
    }

    /** True for the AC badge's green; DC is amber (O20). */
    static boolean ac(String kind) {
        return KIND_AC.equals(kind);
    }
}
