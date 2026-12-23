package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The guided setup's rules (DECISIONS S135, S135a, S150): the steps and the order they come in, when it opens by itself, what
 * Skip and the summary tags mean, the Try a speed buttons, the "Play as a warning" schedule and the words the summary uses. Pure
 * Java over the stored map, so the setup is tested without a screen. Every value is read through the same codec and looks as the
 * Settings pages, so a default is never copied here (S150 E3).
 */
final class WizardModel {
    static final int START = 0;
    static final int WHEN = 1;
    static final int SIGN = 2;
    static final int EDGE = 3;
    static final int HUD = 4;
    /** The HUD's own look: in the flow only while the HUD has its own look (S135a O1). */
    static final int HUD_LOOK = 5;
    static final int CHIME_STEP = 6;
    static final int SUMMARY = 7;
    static final String[] NAMES = {"Start", "When to warn", "Sign", "Edge", "HUD", "HUD look", "Chime", "Summary"};

    /** What the summary says about a step. */
    enum Tag {
        CHANGED("Changed"), KEPT("Kept"), SKIPPED("Skipped"), NOT_OPENED("Not opened");

        final String text;

        Tag(String text) {
            this.text = text;
        }
    }

    /** The words of each look group, in the order of the enums (the setup's rows and the summary share them). */
    static final String[] COLOUR_NAMES = {"None", "Red ring", "Inverted", "Amber then red"};
    static final String[] MOTION_NAMES = {"None", "Pulse", "Shake"};
    static final String[] SIZE_NAMES = {"None", "Larger number", "Larger sign", "Both larger"};
    static final String[] WHERE_NAMES = {"All edges", "Both sides", "Driver side", "Top & bottom", "Top only", "Bottom only", "Corners",
        "Whole screen"};
    static final String[] STYLE_NAMES = {"Glow", "Outline", "Solid band"};
    static final String[] EDGE_COLOUR_NAMES = {"Red", "Orange", "Amber", "Yellow", "Green", "Blue", "Indigo", "Violet", "Magenta", "White", "Police"};

    /** What the setup stores, and so what Undo all may put back (S150 E5): no rail, quick or HUD place keys. */
    static final String[] KEYS = {SettingsCodec.MASTER, SettingsCodec.MARGIN_PERCENT, SettingsCodec.MARGIN, SettingsCodec.MIN_TIME,
        SettingsCodec.LOOK_SCREEN, SettingsCodec.LOOK_HUD, SettingsCodec.LOOK_SAME, SettingsCodec.GLOW_STRENGTH, SettingsCodec.HUD_ON,
        SettingsCodec.CHIME_ON, SettingsCodec.CHIME_SOUND, SettingsCodec.CHIME_REPEAT, SettingsCodec.CHIME_LENGTH,
        SettingsCodec.CHIME_GAP, SettingsCodec.VOLUME, SettingsCodec.CHIME_CHANNEL, SettingsCodec.RISING, SettingsCodec.RISING_START,
        SettingsCodec.RISING_MAX, SettingsCodec.RISING_AT};

    private WizardModel() {
    }

    /* ------------------------------------------------------------------ the order of the steps */

    /** Whether a step is in the flow: the HUD's own look only while the HUD sign is on and has its own look. */
    static boolean inUse(int step, boolean hudOn, boolean separate) {
        return step != HUD_LOOK || (hudOn && separate);
    }

    /** The step after this one that is in use; the summary is the last. */
    static int next(int step, boolean hudOn, boolean separate) {
        int at = step;
        do {
            at = Math.min(SUMMARY, at + 1);
        } while (!inUse(at, hudOn, separate) && at < SUMMARY);
        return at;
    }

    /** The step before this one that is in use; the Start page is the first. */
    static int back(int step, boolean hudOn, boolean separate) {
        int at = step;
        do {
            at = Math.max(START, at - 1);
        } while (!inUse(at, hudOn, separate) && at > START);
        return at;
    }

    /** The steps in use, in order: the numbers along the top. */
    static List<Integer> flow(boolean hudOn, boolean separate) {
        List<Integer> steps = new ArrayList<>();
        for (int s = WHEN; s <= SUMMARY; s++) {
            if (inUse(s, hudOn, separate)) {
                steps.add(s);
            }
        }
        return steps;
    }

    /** A step the stored value may name: 1 to the summary; anything else (a damaged value) is none. */
    static int validStep(int stored) {
        return stored >= WHEN && stored <= SUMMARY ? stored : START;
    }

    /* ------------------------------------------------------------------ opening, Skip and tags */

    /**
     * Whether the setup opens by itself. A fresh install (nothing stored but the app's own notes, or a setup that was begun and
     * killed) opens it until it was left on purpose or finished (S150 P3, S135a O2). An update opens it only when What's new was
     * just done and the setup was never finished (S146 14); {@code updateReady} is that, from What's new when it is merged.
     */
    static boolean autoOpen(boolean seen, boolean done, boolean begun, boolean hasSettings, boolean updateReady) {
        if (done) {
            return false;
        }
        if (!hasSettings || begun) {
            return !seen;
        }
        return updateReady;
    }

    /** True when the user has stored a setting: any key but the app's own notes (asked_location, the location notes, the edits counter, the setup's notes, the one-look notes last_seen_version, dev_mode, keep_sign, keep_checks, test_builds and drive_notif_quiet). */
    static boolean hasSettings(java.util.Collection<String> keys) {
        for (String key : keys) {
            if (!AppPrefs.ASKED_LOCATION.equals(key) && !AppPrefs.LOCATION_REFUSED.equals(key) && !AppPrefs.LOCATION_SEEN.equals(key) && !AppPrefs.LOCATION_DENIALS.equals(key) && !AppPrefs.EDITS_REV.equals(key) && !AppPrefs.W_SEEN.equals(key)
                    && !AppPrefs.W_DONE.equals(key) && !AppPrefs.W_STEP.equals(key) && !AppPrefs.W_BASE.equals(key)
                    && !AppPrefs.W_OPEN.equals(key)
                    && !AppPrefs.LAST_SEEN.equals(key) && !AppPrefs.DEV_MODE.equals(key) && !AppPrefs.KEEP_SIGN.equals(key) && !AppPrefs.KEEP_CHECKS.equals(key) && !AppPrefs.TEST_BUILDS.equals(key)
                    && !SettingsCodec.DRIVE_NOTIF_QUIET.equals(key)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The car is not known to be still (S150b): the speed does not read 0 (an unreadable speed counts as moving), or the gear reads
     * something other than P (an unreadable gear with speed 0 counts as still).
     */
    static boolean moving(double kmh, Event.Gear gear) {
        return !(kmh == 0) || (gear != Event.Gear.P && gear != Event.Gear.UNKNOWN);
    }

    /** Whether the setup's end also ends the Settings screen: on the first start it does, from Settings it returns to the page. */
    static boolean endsScreen(boolean first) {
        return first;
    }

    /** What Undo all says when it had nothing to put back (S150a), else nothing. */
    static String undoNote(Map<String, ?> writes) {
        return writes.isEmpty() ? "Nothing to undo." : "";
    }

    /** Skip shows only while nothing on the step has changed (S135a O4). */
    static boolean skipShown(boolean changed) {
        return !changed;
    }

    static Tag tag(boolean opened, boolean skipped, boolean changed) {
        if (changed) {
            return Tag.CHANGED;
        }
        if (!opened) {
            return Tag.NOT_OPENED;
        }
        return skipped ? Tag.SKIPPED : Tag.KEPT;
    }

    /* ------------------------------------------------------------------ "unchanged" means equal by value, as drawn (S150 P8) */

    private static boolean signSame(WarningLook a, WarningLook b) {
        return a.colour == b.colour && a.motion == b.motion && a.size == b.size && a.glow == b.glow && a.border == b.border;
    }

    /** Two edges that draw the same: both off, or the same places, strength and colour (the style only where it is drawn). */
    static boolean edgeSame(WarningLook a, WarningLook b) {
        if (!a.edge && !b.edge) {
            return true;
        }
        boolean styled = a.where != WarningLook.Where.CORNERS && a.where != WarningLook.Where.WHOLE;
        return a.edge == b.edge && a.where == b.where && a.strength == b.strength && a.edgeColour == b.edgeColour
                && (!styled || a.style == b.style);
    }

    private static boolean glowSame(Map<String, ?> base, Map<String, ?> now) {
        WarningLook a = Looks.screen(base);
        WarningLook b = Looks.screen(now);
        return (!a.glow && !b.glow) || SettingsCodec.glowStrength(base) == SettingsCodec.glowStrength(now);
    }

    private static boolean hudOn(Map<String, ?> m) {
        return SettingsCodec.bool(m, SettingsCodec.HUD_ON, true);
    }

    /** True when the step's settings are not what they were when the setup began. */
    static boolean changed(int step, Map<String, ?> base, Map<String, ?> now) {
        Settings a = SettingsCodec.settings(base);
        Settings b = SettingsCodec.settings(now);
        switch (step) {
            case WHEN:
                return a.masterOn != b.masterOn || a.marginPercent != b.marginPercent || a.margin != b.margin || a.minTimeMs != b.minTimeMs;
            case SIGN:
                return !signSame(Looks.screen(base), Looks.screen(now)) || !glowSame(base, now);
            case EDGE:
                return !edgeSame(Looks.screen(base), Looks.screen(now));
            case HUD:
                return hudOn(base) != hudOn(now) || Looks.same(base) != Looks.same(now) || Looks.hud(base).blink != Looks.hud(now).blink;
            case HUD_LOOK:
                return !signSame(Looks.hud(base), Looks.hud(now)) || !edgeSame(Looks.hud(base), Looks.hud(now))
                        || Looks.hud(base).blink != Looks.hud(now).blink;
            case CHIME_STEP:
                return a.chimeOn != b.chimeOn || a.chimeSound != b.chimeSound || a.chimeRepeat != b.chimeRepeat
                        || a.chimeLengthMs != b.chimeLengthMs || a.chimeGapMs != b.chimeGapMs || a.volume != b.volume
                        || a.chimeChannel != b.chimeChannel || a.rising != b.rising || a.risingStart != b.risingStart
                        || a.risingMax != b.risingMax || a.risingAt != b.risingAt;
            default:
                return false;
        }
    }

    /* ------------------------------------------------------------------ Try a speed (step 1) */

    /** The Try a speed buttons for a limit: under it, just over it, the warning point, one above and well over; sorted, no repeats. */
    static int[] speeds(int limit, boolean percent, int margin) {
        int point = WarningEngine.threshold(limit, percent, margin);
        int[] raw = {limit - Theme.WIZ_DEMO_UNDER_KMH, limit + 1, point, point + 1, point + Theme.WIZ_DEMO_OVER_KMH};
        List<Integer> kept = new ArrayList<>();
        for (int v : raw) {
            if (!kept.contains(v)) {
                kept.add(v);
            }
        }
        java.util.Collections.sort(kept);
        int[] out = new int[kept.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = kept.get(i);
        }
        return out;
    }

    /** 0: within the limit; 1: over the limit but not above the warning point; 2: a warning (the engine warns above the point). */
    static int speedState(int speed, int limit, int point) {
        if (speed <= limit) {
            return 0;
        }
        return speed <= point ? 1 : 2;
    }

    static String speedWords(int state, long minTimeMs) {
        if (state == 0) {
            return "Within the limit: nothing happens.";
        }
        if (state == 1) {
            return "Over the limit, but not above your warning point yet: no warning.";
        }
        return minTimeMs == 0 ? "Above your warning point: it warns at once."
                : "Above your warning point: it warns once over for " + Widgets.secondsText(minTimeMs) + ".";
    }

    /* ------------------------------------------------------------------ Play as a warning (step 5) */

    /** How many chimes "Play as a warning" plays: one when Repeat is Once. */
    static int chimeCount(Settings s) {
        return s.chimeRepeat ? Theme.WIZ_CHIME_REPEATS : 1;
    }

    /** When each chime starts, in ms from the press: the engine's rule, the previous start plus its length plus the gap. */
    static long[] chimeStarts(Settings s) {
        long[] at = new long[chimeCount(s)];
        for (int i = 0; i < at.length; i++) {
            at[i] = i * (s.chimeLengthMs + s.chimeGapMs);
        }
        return at;
    }

    /** The volume of each chime: the real warning's rule, with the overspeed growing from the point to the rising volume's full (S150 P5). */
    static int[] chimeVolumes(Settings s) {
        int n = chimeCount(s);
        int[] v = new int[n];
        for (int i = 0; i < n; i++) {
            int over = n == 1 ? 0 : i * s.risingAt / (n - 1);
            v[i] = WarningEngine.volumeFor(s, over);
        }
        return v;
    }

    /** The settings a test chime plays with: a change in any of them stops the test (S135a O5). */
    static String chimeSignature(Settings s) {
        return s.chimeSound + "," + s.chimeChannel + "," + s.chimeLengthMs + "," + s.chimeGapMs + "," + s.volume + "," + s.chimeRepeat + ","
                + s.rising + "," + s.risingStart + "," + s.risingMax + "," + s.risingAt;
    }

    /* ------------------------------------------------------------------ the words of the summary and the Now lines */

    private static String onOff(boolean on) {
        return on ? "on" : "off";
    }

    static String signWords(WarningLook l, int glowPct) {
        return COLOUR_NAMES[l.colour.ordinal()] + ", motion " + MOTION_NAMES[l.motion.ordinal()].toLowerCase() + ", size "
                + SIZE_NAMES[l.size.ordinal()].toLowerCase() + ", " + (l.glow ? "glow " + glowPct + " %" : "no glow") + ", "
                + (l.border ? "border" : "no border");
    }

    static String edgeWords(WarningLook l) {
        if (!l.edge) {
            return "No edge";
        }
        return WHERE_NAMES[l.where.ordinal()] + ", " + STYLE_NAMES[l.style.ordinal()].toLowerCase() + ", " + l.strength + " %, "
                + EDGE_COLOUR_NAMES[l.edgeColour.ordinal()].toLowerCase();
    }

    /** The choices of a step in words, for the summary card and the "Now:" line. */
    static String words(int step, Map<String, ?> m) {
        Settings s = SettingsCodec.settings(m);
        switch (step) {
            case WHEN:
                return s.masterOn ? "Warns above the limit by " + s.margin + (s.marginPercent ? " %" : " km/h") + ", after "
                        + Widgets.secondsText(s.minTimeMs) + " over" : "The over-limit warning is off";
            case SIGN:
                return signWords(Looks.screen(m), SettingsCodec.glowStrength(m));
            case EDGE:
                return edgeWords(Looks.screen(m));
            case HUD:
                return "HUD sign " + onOff(hudOn(m)) + ", " + (Looks.same(m) ? "same as the screen" : "its own look") + ", "
                        + (Looks.hud(m).blink ? "blinks" : "no blink");
            case HUD_LOOK:
                return signWords(Looks.hud(m), SettingsCodec.glowStrength(m)) + "; edge: " + edgeWords(Looks.hud(m)).toLowerCase();
            case CHIME_STEP:
                return (s.chimeOn ? "Chime on" : "Chime off") + ", ♪ " + (s.chimeSound + 1) + " " + ChimeCatalogue.name(s.chimeSound) + ", "
                        + (s.chimeRepeat ? "repeats" : "once") + ", " + Widgets.secondsText(s.chimeLengthMs) + ", gap "
                        + Widgets.secondsText(s.chimeGapMs) + ", " + s.volume + " %, "
                        + (s.chimeChannel == Settings.CHANNEL_NAVIGATION ? "Navigation" : "Warning")
                        + (s.rising ? ", rising" : "");
            default:
                return "";
        }
    }
}
