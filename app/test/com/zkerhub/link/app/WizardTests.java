package com.zkerhub.link.app;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain-JVM tests for the guided setup (DECISIONS S135, S135a, S146 14, S150; refuter 02's J rows). The rules are in
 * {@link WizardModel}, {@link SetupLedger} and {@link OpenStart}, which run here; what needs a screen (the activities, the
 * timers, the audio) is pinned by reading the source and is named "pin" in the case. The row ids are those of refuter-02.
 */
public final class WizardTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("B1 B2 B3 B10 B13 the order of the steps, with and without the HUD's own look, and no step past the ends", WizardTests::order);
        run("A1 A2 A3 A4 A5 A6 A9 A10 A12 when the setup opens by itself", WizardTests::gate);
        run("A1 A2 A3 A11 P10 P11 the open order: after the permission screens, never again on a return", WizardTests::openOrder);
        run("B4 B5 B6 B7 Skip shows only on an unchanged step; tags compare by value", WizardTests::skipAndTags);
        run("E10 E11 two edges that draw the same are equal; two that draw differently are not", WizardTests::drawnEqual);
        run("E8 E9 a look tags the Edge step Changed, and touches only the screen look while Separate", WizardTests::lookTags);
        run("E12 E13 E14 E15 Try a speed: the buttons, the states and the warning points", WizardTests::trySpeed);
        run("D3 D4 D5 D6 Play as a warning follows the engine's schedule and volumes", WizardTests::chimeDemo);
        run("D10 a change of any chime setting changes the signature that stops the test", WizardTests::signature);
        run("E2 E3 E5 A15 an empty store gives the app's defaults; the keys are exactly the setup's; Reset leaves the notes", WizardTests::defaultsAndKeys);
        run("E4 E6 C8 P4 P6 Undo all: removes a key not stored at the start, keeps what others changed, survives a restart", WizardTests::ledger);
        run("P7 S150a the app's own notes are not settings; no auto-open while moving", WizardTests::settingsAndMoving);
        run("N1 N2 N2b the real AppPrefs write paths feed the setup's ledger; a second instance does not", WizardTests::realWritePaths);
        run("N4a N5 P8a Close from Settings keeps Settings; the state keeps all three scrolls; a refresh unskips a changed step", WizardTests::leaveAndState);
        run("C3 the setup's step, Try a speed choice and column scrolls survive a recreate", WizardTests::recreateState);
        run("E20 E21 A12 A13 the notes: step on entry, done on Finish only, request taken once", WizardTests::notesPins);
        run("A17 A18 C1 C3 C4 C7 C9 D8 D11 D12 D20 F5 F6 the setup is hosted in Settings and its timers and chimes are tied off (pins)", WizardTests::wiringPins);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " wizard cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   wizard " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL wizard " + name + ": " + t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void eq(Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    /* ------------------------------------------------------------------ order and gate */

    static void order() {
        // Same: no HUD look
        int[] same = {WizardModel.START, WizardModel.WHEN, WizardModel.SIGN, WizardModel.EDGE, WizardModel.HUD, WizardModel.CHIME_STEP,
            WizardModel.SUMMARY};
        for (int i = 0; i + 1 < same.length; i++) {
            eq(same[i + 1], WizardModel.next(same[i], true, false));
            eq(same[i], WizardModel.back(same[i + 1], true, false));
        }
        // Separate: the HUD look sits between the HUD and the chime, and Back from the chime goes to it (B10)
        eq(WizardModel.HUD_LOOK, WizardModel.next(WizardModel.HUD, true, true));
        eq(WizardModel.CHIME_STEP, WizardModel.next(WizardModel.HUD_LOOK, true, true));
        eq(WizardModel.HUD_LOOK, WizardModel.back(WizardModel.CHIME_STEP, true, true));
        // The HUD sign off: no HUD look even when Separate (E17)
        eq(WizardModel.CHIME_STEP, WizardModel.next(WizardModel.HUD, false, true));
        eq(WizardModel.HUD, WizardModel.back(WizardModel.CHIME_STEP, false, true));
        eq(Arrays.asList(1, 2, 3, 4, 6, 7), WizardModel.flow(true, false));
        eq(Arrays.asList(1, 2, 3, 4, 5, 6, 7), WizardModel.flow(true, true));
        // B13: ten taps never pass the ends
        int at = WizardModel.WHEN;
        for (int i = 0; i < 10; i++) {
            at = WizardModel.next(at, true, true);
        }
        eq(WizardModel.SUMMARY, at);
        for (int i = 0; i < 10; i++) {
            at = WizardModel.back(at, true, true);
        }
        eq(WizardModel.START, at);
        eq(WizardModel.START, WizardModel.validStep(-1));
        eq(WizardModel.START, WizardModel.validStep(99));
        eq(WizardModel.SUMMARY, WizardModel.validStep(7));
    }

    static void gate() {
        // fresh install, nothing stored: opens until seen or done (A1, A3, A2 via P10)
        check(WizardModel.autoOpen(false, false, false, false, false), "fresh opens");
        check(!WizardModel.autoOpen(true, false, false, false, false), "A9 Not now: seen, never again");
        check(!WizardModel.autoOpen(false, true, false, false, false), "done: never");
        // A10 killed on step 3: begun, settings now stored, not seen: opens again (P3)
        check(WizardModel.autoOpen(false, false, true, true, false), "killed mid-way opens again");
        check(!WizardModel.autoOpen(true, false, true, true, false), "killed, then left on purpose: not again");
        // A4 an update (settings stored, never begun): not a first start; the hook for What's new decides (S146 14)
        check(!WizardModel.autoOpen(false, false, false, true, false), "update alone does not open it here");
        check(WizardModel.autoOpen(false, false, false, true, true), "update after What's new opens it");
        check(WizardModel.autoOpen(true, false, false, true, true), "A5 update, seen but never finished: opens after What's new");
        check(!WizardModel.autoOpen(false, true, false, true, true), "A6 update, finished: What's new only");
        // A12 / A13 Continue: a stored step 1 to 7 is offered, none after Finish clears it
        eq(WizardModel.EDGE, WizardModel.validStep(WizardModel.EDGE));
        eq(WizardModel.START, WizardModel.validStep(0));
    }

    static void openOrder() {
        OpenStart o = new OpenStart();
        o.opened();
        // the first resume consumes the attempt, then asks for the overlay screen: an attempt waits, so no setup yet
        check(o.shouldStart(false), "first resume attempts the start");
        check(o.overlayStep(), "the overlay screen is asked for once");
        check(!o.wizardTurn(), "A1 the setup waits for the overlay screen");
        // back from the overlay screen: denied, the retry is spent, the attempt ends: the setup opens once (P10)
        check(o.shouldStart(false), "the retry attempt");
        check(!o.overlayStep(), "the retry is spent");
        check(o.wizardTurn(), "P10 denied overlay: the setup still opens");
        check(!o.wizardTurn(), "once only");
        // location: asked, then the setup (A1, A3)
        OpenStart l = new OpenStart();
        l.opened();
        check(l.shouldStart(false), "attempt");
        l.locationStep();
        check(!l.wizardTurn(), "A1 the setup waits for the location answer");
        check(l.shouldStart(false), "the attempt after the answer");
        check(l.wizardTurn(), "A3 the setup opens after the answer");
        // P11 a return from the setup is not a new open: no new attempt, no setup
        OpenStart r = new OpenStart();
        r.opened();
        r.shouldStart(false);
        r.wizardTurn();
        r.leftForWizard();
        r.opened();
        check(r.shouldStart(false), "S186c: the return resumes the screen, and with no drive running it starts (a running one is never started again)");
        check(!r.wizardTurn(), "A11 no second setup on the return");
        r.opened();
        check(r.shouldStart(false), "a later real open attempts again");
    }

    /* ------------------------------------------------------------------ tags and values */

    private static Map<String, Object> look(String text) {
        return map(SettingsCodec.LOOK_SCREEN, text, SettingsCodec.LOOK_HUD, text);
    }

    static void skipAndTags() {
        check(WizardModel.skipShown(false), "B4 Skip shows on an unchanged step");
        check(!WizardModel.skipShown(true), "B5 Skip hides on a changed step");
        eq(WizardModel.Tag.NOT_OPENED, WizardModel.tag(false, false, false));
        eq(WizardModel.Tag.SKIPPED, WizardModel.tag(true, true, false));
        eq(WizardModel.Tag.KEPT, WizardModel.tag(true, false, false));
        eq(WizardModel.Tag.CHANGED, WizardModel.tag(true, true, true));
        Map<String, Object> base = map();
        // B6 changed, then set back by hand: equal by value, so unchanged (also a key written with the default value)
        Map<String, Object> now = map(SettingsCodec.MARGIN, 5);
        check(WizardModel.changed(WizardModel.WHEN, base, now), "margin 5 is a change");
        check(!WizardModel.changed(WizardModel.WHEN, base, map(SettingsCodec.MARGIN, 0)), "B6 set back to the default by hand");
        // B7 after an Undo the stored map is the base again
        check(!WizardModel.changed(WizardModel.WHEN, base, map()), "B7 Undo: unchanged again");
        check(WizardModel.changed(WizardModel.CHIME_STEP, base, map(SettingsCodec.CHIME_ON, false)), "chime off is a change");
        check(WizardModel.changed(WizardModel.HUD, base, map(SettingsCodec.HUD_ON, false)), "HUD off is a change");
        check(WizardModel.changed(WizardModel.HUD, base, map(SettingsCodec.LOOK_SAME, false)), "Separate is a HUD change");
        check(!WizardModel.changed(WizardModel.START, base, map(SettingsCodec.MARGIN, 5)), "the Start page has no changes");
        // B8 a change on one step does not tag another
        check(!WizardModel.changed(WizardModel.CHIME_STEP, base, now), "a margin change does not tag the chime");
    }

    static void drawnEqual() {
        WarningLook off1 = WarningLook.builder().edge(false).where(WarningLook.Where.SIDES).build();
        WarningLook off2 = WarningLook.builder().edge(false).where(WarningLook.Where.DRIVER).build();
        check(WizardModel.edgeSame(off1, off2), "E10 two looks with the edge off draw the same, whatever the place");
        WarningLook a = WarningLook.builder().edge(true).where(WarningLook.Where.WHOLE).style(WarningLook.Style.GLOW).build();
        WarningLook b = WarningLook.builder().edge(true).where(WarningLook.Where.WHOLE).style(WarningLook.Style.BAND).build();
        check(WizardModel.edgeSame(a, b), "E11 Whole screen ignores the style");
        WarningLook c = WarningLook.builder().edge(true).where(WarningLook.Where.SIDES).style(WarningLook.Style.GLOW).build();
        WarningLook d = WarningLook.builder().edge(true).where(WarningLook.Where.SIDES).style(WarningLook.Style.BAND).build();
        check(!WizardModel.edgeSame(c, d), "a style that is drawn counts");
        check(!WizardModel.edgeSame(off1, c), "an edge on is not an edge off");
        // E10 on the stored maps: Edge off, then Driver side, then Off is Kept, and the look still matches Standard by tag
        Map<String, Object> base = look(Looks.encode(WarningLook.DEFAULT));
        Map<String, Object> back = look(Looks.encode(WarningLook.builder().edge(false).where(WarningLook.Where.DRIVER).build()));
        check(!WizardModel.changed(WizardModel.EDGE, base, back), "E10 Off, Driver side, Off is unchanged");
    }

    static void lookTags() {
        Map<String, Object> base = map();
        Map<String, ?> loud = Looks.setLook(base, false, Looks.all(base).get(2).screen);
        check(WizardModel.changed(WizardModel.EDGE, base, loud), "E8 Loud turns the edge on: the Edge step is Changed");
        check(WizardModel.changed(WizardModel.SIGN, base, loud), "Loud changes the sign (size, border)");
        // E9 while Separate, a look set from the Sign step leaves the HUD's own look alone
        Map<String, Object> sep = map(SettingsCodec.LOOK_SAME, false, SettingsCodec.LOOK_SCREEN, Looks.encode(WarningLook.DEFAULT),
                SettingsCodec.LOOK_HUD, Looks.encode(WarningLook.DEFAULT));
        Map<String, Object> w = Looks.setLook(sep, false, Looks.all(sep).get(2).screen);
        check(w.containsKey(SettingsCodec.LOOK_SCREEN) && !w.containsKey(SettingsCodec.LOOK_HUD), "E9 only the screen look is written: " + w);
        // Same: both
        Map<String, Object> w2 = Looks.setLook(base, false, Looks.all(base).get(1).screen);
        check(w2.containsKey(SettingsCodec.LOOK_SCREEN) && w2.containsKey(SettingsCodec.LOOK_HUD), "Same writes both");
        // E16 Separate starts as a copy of the screen look
        Map<String, Object> sepWrites = Looks.setSame(loud, false);
        eq(Looks.encode(Looks.screen(loud)), sepWrites.get(SettingsCodec.LOOK_HUD));
    }

    static void trySpeed() {
        eq(Arrays.asList(65, 70, 71, 80), toList(WizardModel.speeds(70, false, 0)));
        eq(Arrays.asList(65, 71, 73, 74, 83), toList(WizardModel.speeds(70, false, 3)));
        // E12 20 %: the warning points at the example limits, rounded down
        int[] limits = Theme.WIZ_EXAMPLE_LIMITS;
        eq(Arrays.asList(50, 70, 90), toList(limits));
        eq(60, WarningEngine.threshold(50, true, 20));
        eq(84, WarningEngine.threshold(70, true, 20));
        eq(108, WarningEngine.threshold(90, true, 20));
        // E13 margin 0: 70 is within, 71 warns (the engine warns above the point)
        eq(0, WizardModel.speedState(70, 70, 70));
        eq(2, WizardModel.speedState(71, 70, 70));
        eq(1, WizardModel.speedState(72, 70, 74));
        eq(1, WizardModel.speedState(74, 70, 74));
        eq(2, WizardModel.speedState(75, 70, 74));
        check(WizardModel.speedWords(2, 0).contains("at once"), "minimum time 0 reads at once");
        check(WizardModel.speedWords(2, 2000).contains("2 s"), "a minimum time reads in seconds");
        check(WizardModel.speedWords(0, 0).startsWith("Within"), "within the limit");
        // E14 the unit switch: percent points differ from km/h points at the same margin
        check(!toList(WizardModel.speeds(70, true, 15)).equals(toList(WizardModel.speeds(70, false, 15))), "percent and km/h differ at 15");
    }

    private static List<Integer> toList(int[] a) {
        List<Integer> l = new ArrayList<>();
        for (int v : a) {
            l.add(v);
        }
        return l;
    }

    /* ------------------------------------------------------------------ the chime test */

    static void chimeDemo() throws Exception {
        Settings s = Settings.defaults().toBuilder().chimeRepeat(true).chimeLengthMs(2000).chimeGapMs(200).build();
        long[] at = WizardModel.chimeStarts(s);
        eq(Theme.WIZ_CHIME_REPEATS, at.length);
        // D3 each starts at the previous start plus its length plus the gap: 0, 2200, 4400
        eq(0L, at[0]);
        eq(2200L, at[1]);
        eq(4400L, at[2]);
        // D4 Once: one chime
        eq(1, WizardModel.chimeStarts(s.toBuilder().chimeRepeat(false).build()).length);
        // D6 rising volume: the engine's rule, from the start to the max across the chimes
        Settings r = s.toBuilder().rising(true, 30, 90, 10).build();
        int[] v = WizardModel.chimeVolumes(r);
        eq(30, v[0]);
        eq(WarningEngine.volumeFor(r, 5), v[1]);
        eq(90, v[2]);
        eq(WarningEngine.volumeFor(r, 10), v[2]);
        // flat when rising is off
        int[] flat = WizardModel.chimeVolumes(s);
        eq(s.volume, flat[0]);
        eq(s.volume, flat[2]);
        // the same function the engine's own chime uses
        check(new SourcePins(probeDir).flat("WarningEngine").contains("returnvolumeFor(settings,overspeed);"), "the engine's chime volume is volumeFor");
    }

    static void signature() {
        Settings a = Settings.defaults();
        String sig = WizardModel.chimeSignature(a);
        check(!sig.equals(WizardModel.chimeSignature(a.toBuilder().chimeSound(3).build())), "sound");
        check(!sig.equals(WizardModel.chimeSignature(a.toBuilder().chimeLengthMs(900).build())), "length");
        check(!sig.equals(WizardModel.chimeSignature(a.toBuilder().chimeGapMs(900).build())), "gap");
        check(!sig.equals(WizardModel.chimeSignature(a.toBuilder().volume(90).build())), "volume");
        check(!sig.equals(WizardModel.chimeSignature(a.toBuilder().chimeChannel(Settings.CHANNEL_NAVIGATION).build())), "channel");
        check(!sig.equals(WizardModel.chimeSignature(a.toBuilder().chimeRepeat(false).build())), "repeat");
        check(!sig.equals(WizardModel.chimeSignature(a.toBuilder().rising(true, 30, 100, 10).build())), "rising");
        check(sig.equals(WizardModel.chimeSignature(a.toBuilder().chimeOn(true).build())), "the on switch does not stop a test");
    }

    /* ------------------------------------------------------------------ defaults, keys, the ledger */

    static void defaultsAndKeys() {
        // E2 an empty store: the app's own defaults, read through the codec and the looks
        Map<String, Object> empty = map();
        Settings s = SettingsCodec.settings(empty);
        check(s.chimeOn, "chime on");
        eq(0, s.margin);
        eq(1000L, s.minTimeMs);
        eq(500L, s.chimeLengthMs);
        eq(5000L, s.chimeGapMs);
        eq(60, s.volume);
        check(!Looks.screen(empty).edge, "no edge");
        check(Looks.same(empty), "Same");
        // E3 the words come from those values, not from copies
        check(WizardModel.words(WizardModel.CHIME_STEP, empty).startsWith("Chime on"), WizardModel.words(WizardModel.CHIME_STEP, empty));
        check(WizardModel.words(WizardModel.WHEN, empty).contains("0 km/h"), WizardModel.words(WizardModel.WHEN, empty));
        // E5 exactly the keys the setup writes
        List<String> keys = Arrays.asList(WizardModel.KEYS);
        eq(20, keys.size());
        for (String k : new String[] {SettingsCodec.MASTER, SettingsCodec.MARGIN_PERCENT, SettingsCodec.MARGIN, SettingsCodec.MIN_TIME,
            SettingsCodec.LOOK_SCREEN, SettingsCodec.LOOK_HUD, SettingsCodec.LOOK_SAME, SettingsCodec.GLOW_STRENGTH, SettingsCodec.HUD_ON,
            SettingsCodec.CHIME_ON, SettingsCodec.CHIME_SOUND, SettingsCodec.CHIME_REPEAT, SettingsCodec.CHIME_LENGTH, SettingsCodec.CHIME_GAP,
            SettingsCodec.VOLUME, SettingsCodec.CHIME_CHANNEL, SettingsCodec.RISING, SettingsCodec.RISING_START, SettingsCodec.RISING_MAX,
            SettingsCodec.RISING_AT}) {
            check(keys.contains(k), k + " is a key of the setup");
        }
        for (String k : keys) {
            check(!k.startsWith("q_") && !k.startsWith("o_") && !k.startsWith("hud_px") && !k.equals(SettingsCodec.LOOK_OWN), k + " is not a setup key");
        }
        // A15 Reset all and the section resets leave the setup's notes
        List<String> notes = Arrays.asList(AppPrefs.W_SEEN, AppPrefs.W_DONE, AppPrefs.W_STEP, AppPrefs.W_BASE, AppPrefs.W_OPEN);
        for (String n : notes) {
            check(!Arrays.asList(SettingsCodec.RESET_KEYS).contains(n), n + " is not reset");
            for (int p = 0; p < SettingsPages.NAMES.length; p++) {
                check(!Arrays.asList(SectionKeys.of(p)).contains(n), n + " is in no section");
            }
        }
    }

    static void ledger() {
        // E4 a key that was not stored at the start is removed again, not left at the value the setup wrote
        Map<String, Object> start = map();
        SetupLedger l = SetupLedger.begin(start);
        l.record(SettingsCodec.MARGIN, 5);
        Map<String, Object> now = map(SettingsCodec.MARGIN, 5);
        Map<String, Object> w = l.undoAll(now);
        check(w.containsKey(SettingsCodec.MARGIN) && w.get(SettingsCodec.MARGIN) == null, "E4 margin is removed: " + w);
        // after Undo all nothing is left; the pill's Undo is a store by the setup's own instance, so it is recorded again (E6)
        check(l.undoAll(map()).isEmpty(), "nothing left");
        l.record(SettingsCodec.MARGIN, 5);
        check(!l.undoAll(now).isEmpty(), "E6 changed again after the pill's Undo");
        // refuter 04 probe: the Quick panel changes the sound on the Chime step; it is never recorded, so Undo all leaves it
        SetupLedger q = SetupLedger.begin(start);
        q.record(SettingsCodec.VOLUME, 80);
        Map<String, Object> quick = map(SettingsCodec.VOLUME, 80, SettingsCodec.CHIME_SOUND, 5);
        Map<String, Object> qw = q.undoAll(quick);
        check(!qw.containsKey(SettingsCodec.CHIME_SOUND) && qw.containsKey(SettingsCodec.VOLUME), "S150a Quick panel change stays: " + qw);
        // P4 a key that is not the setup's is never recorded, whatever writes it
        SetupLedger o = SetupLedger.begin(start);
        o.record(SettingsCodec.QUICK_ON, false);
        o.record(SettingsCodec.LOOK_OWN, "x");
        o.record(SettingsCodec.THEME, 1);
        check(!o.hasWritten(), "keys outside the setup are not recorded");
        check(o.undoAll(map(SettingsCodec.QUICK_ON, false)).isEmpty(), "and never put back");
        // P6 a key the setup wrote and somebody changed again stays
        SetupLedger p = SetupLedger.begin(start);
        p.record(SettingsCodec.MARGIN, 5);
        check(p.undoAll(map(SettingsCodec.MARGIN, 7)).isEmpty(), "P6 margin was changed again elsewhere");
        // a key that was stored at the start goes back to that value
        Map<String, Object> st = map(SettingsCodec.VOLUME, 40);
        SetupLedger k = SetupLedger.begin(st);
        k.record(SettingsCodec.VOLUME, 80);
        eq(40, k.undoAll(map(SettingsCodec.VOLUME, 80)).get(SettingsCodec.VOLUME));
        // C8 P4 the ledger survives a restart: marks, base and what the setup wrote
        SetupLedger m = SetupLedger.begin(st);
        m.record(SettingsCodec.VOLUME, 80);
        m.open(WizardModel.WHEN);
        m.skip(WizardModel.SIGN);
        SetupLedger back = SetupLedger.decode(m.encode());
        check(back != null, "decodes");
        check(back.opened(WizardModel.WHEN) && !back.opened(WizardModel.EDGE), "opened marks");
        check(back.skipped(WizardModel.SIGN) && !back.skipped(WizardModel.WHEN), "skipped marks");
        eq(st, back.baseMap());
        eq(40, back.undoAll(map(SettingsCodec.VOLUME, 80)).get(SettingsCodec.VOLUME));
        eq(m.encode(), SetupLedger.decode(m.encode()).encode());
        check(SetupLedger.decode("") == null && SetupLedger.decode("junk") == null && SetupLedger.decode(null) == null, "damaged text gives none");
        check(SetupLedger.decode(m.encode().replace("m\t", "x\t")) == null, "a wrong header gives none");
        Map<String, Object> odd = map(SettingsCodec.LOOK_SCREEN, "a\tb\nc\\d");
        eq(odd, SetupLedger.decode(SetupLedger.begin(odd).encode()).baseMap());
        // P8 a Skipped step that changed is not Skipped any more
        SetupLedger s = SetupLedger.begin(start);
        s.skip(WizardModel.EDGE);
        s.changed(WizardModel.EDGE, false);
        check(s.skipped(WizardModel.EDGE), "unchanged stays Skipped");
        s.changed(WizardModel.EDGE, true);
        check(!s.skipped(WizardModel.EDGE), "P8 a changed step is not Skipped");
        // S150a nothing to undo says so
        eq("Nothing to undo.", WizardModel.undoNote(map()));
        eq("", WizardModel.undoNote(map(SettingsCodec.MARGIN, null)));
    }

    static void settingsAndMoving() {
        // P7 the app's own notes are not settings: a fresh install with only asked_location is still fresh
        check(!WizardModel.hasSettings(new ArrayList<String>()), "empty");
        check(!WizardModel.hasSettings(Arrays.asList(AppPrefs.ASKED_LOCATION)), "P7 asked_location is not a setting");
        check(!WizardModel.hasSettings(Arrays.asList(AppPrefs.ASKED_LOCATION, AppPrefs.EDITS_REV, AppPrefs.W_SEEN, AppPrefs.W_DONE,
                AppPrefs.W_STEP, AppPrefs.W_BASE, AppPrefs.W_OPEN)), "the notes are not settings");
        check(WizardModel.hasSettings(Arrays.asList(AppPrefs.ASKED_LOCATION, SettingsCodec.MARGIN)), "a margin is a setting");
        check(WizardModel.hasSettings(Arrays.asList(SettingsCodec.QUICK_ON)), "any other key is a setting");
        // end to end: a fresh install that has only been asked for location opens the setup
        check(WizardModel.autoOpen(false, false, false, WizardModel.hasSettings(Arrays.asList(AppPrefs.ASKED_LOCATION)), false),
                "P7 a fresh install opens it after the location question");
        // the one-look notes are not settings either: a fresh install has stored them before the setup's turn (refuter 03)
        check(!WizardModel.hasSettings(Arrays.asList(AppPrefs.LAST_SEEN, AppPrefs.DEV_MODE)), "last seen and dev mode are not settings");
        check(WizardModel.autoOpen(false, false, false,
                WizardModel.hasSettings(Arrays.asList(AppPrefs.ASKED_LOCATION, AppPrefs.LAST_SEEN, AppPrefs.DEV_MODE)), false),
                "a fresh install with the one-look notes opens it");
        check(WizardModel.hasSettings(Arrays.asList(AppPrefs.LAST_SEEN, SettingsCodec.MARGIN)), "a margin beside last seen is a setting");
        // S186d: the keep-the-sign switch, stored on or off before the setup ran, is not a setting either
        check(!WizardModel.hasSettings(Arrays.asList(AppPrefs.KEEP_SIGN)), "keep_sign is not a setting");
        check(WizardModel.autoOpen(false, false, false, WizardModel.hasSettings(Arrays.asList(AppPrefs.ASKED_LOCATION, AppPrefs.KEEP_SIGN)), false),
                "a fresh install with only keep_sign stored still opens it");
        // S146 14: an update with settings and no finished setup is offered it after What's new; a finished one is not
        boolean withSettings = WizardModel.hasSettings(Arrays.asList(AppPrefs.LAST_SEEN, SettingsCodec.MARGIN));
        check(WizardModel.autoOpen(false, false, false, withSettings, true), "update with settings: offered after What's new");
        check(!WizardModel.autoOpen(false, true, false, withSettings, true), "update, finished: not offered");
        // a fresh install is offered it either way, once: after it was left on purpose, closing What's new does not bring it back
        boolean fresh = WizardModel.hasSettings(Arrays.asList(AppPrefs.ASKED_LOCATION, AppPrefs.LAST_SEEN));
        check(WizardModel.autoOpen(false, false, false, fresh, true), "fresh install: offered after What's new too");
        check(!WizardModel.autoOpen(true, false, false, fresh, true), "fresh install, left on purpose: not offered again");
        check(!WizardModel.autoOpen(false, false, false, withSettings, false), "settings and no What's new: not offered");
        // S150a no auto-open while the car is moving: speed above 0 or a gear other than P
        check(WizardModel.moving(1, Event.Gear.P), "speed above 0");
        check(WizardModel.moving(0, Event.Gear.D), "gear D");
        check(WizardModel.moving(Double.NaN, Event.Gear.R), "gear R, speed unreadable");
        check(!WizardModel.moving(0, Event.Gear.P), "parked");
        check(WizardModel.moving(Double.NaN, Event.Gear.UNKNOWN), "S150b an unreadable speed counts as moving");
        check(WizardModel.moving(Double.NaN, Event.Gear.P), "S150b unreadable speed, gear P: still moving");
        check(!WizardModel.moving(0, Event.Gear.UNKNOWN), "speed 0, gear unreadable");
    }

    /** A store in memory for the real AppPrefs write paths. */
    static final class Store implements android.content.SharedPreferences {
        final Map<String, Object> data = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(data);
        }

        @Override
        public String getString(String k, String d) {
            return data.get(k) instanceof String ? (String) data.get(k) : d;
        }

        @Override
        public java.util.Set<String> getStringSet(String k, java.util.Set<String> d) {
            return d;
        }

        @Override
        public int getInt(String k, int d) {
            return data.get(k) instanceof Integer ? (Integer) data.get(k) : d;
        }

        @Override
        public long getLong(String k, long d) {
            return data.get(k) instanceof Long ? (Long) data.get(k) : d;
        }

        @Override
        public float getFloat(String k, float d) {
            return d;
        }

        @Override
        public boolean getBoolean(String k, boolean d) {
            return data.get(k) instanceof Boolean ? (Boolean) data.get(k) : d;
        }

        @Override
        public boolean contains(String k) {
            return data.containsKey(k);
        }

        @Override
        public Editor edit() {
            return new Editor() {
                public Editor putString(String k, String v) {
                    data.put(k, v);
                    return this;
                }

                public Editor putStringSet(String k, java.util.Set<String> v) {
                    return this;
                }

                public Editor putInt(String k, int v) {
                    data.put(k, v);
                    return this;
                }

                public Editor putLong(String k, long v) {
                    data.put(k, v);
                    return this;
                }

                public Editor putFloat(String k, float v) {
                    return this;
                }

                public Editor putBoolean(String k, boolean v) {
                    data.put(k, v);
                    return this;
                }

                public Editor remove(String k) {
                    data.remove(k);
                    return this;
                }

                public Editor clear() {
                    data.clear();
                    return this;
                }

                public boolean commit() {
                    return true;
                }

                public void apply() {
                }
            };
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        }
    }

    static void realWritePaths() {
        Store store = new Store();
        AppPrefs setup = new AppPrefs(store);
        final SetupLedger ledger = SetupLedger.begin(setup.snapshot());
        setup.record(new AppPrefs.Sink() {
            @Override
            public void wrote(String key, Object value) {
                ledger.record(key, value);
            }
        });
        // N1 each real write path reaches the ledger with the value the store now holds
        setup.putBool(SettingsCodec.MASTER, false);
        setup.putNumber(SettingsCodec.MARGIN, 4);
        setup.putNumber(SettingsCodec.CHIME_LENGTH, 900);
        Map<String, Object> looks = new HashMap<>();
        looks.put(SettingsCodec.LOOK_SCREEN, Looks.encode(WarningLook.DEFAULT));
        setup.storeLooks(looks);
        Map<String, Object> back = ledger.undoAll(setup.snapshot());
        check(back.containsKey(SettingsCodec.MASTER) && back.containsKey(SettingsCodec.MARGIN) && back.containsKey(SettingsCodec.CHIME_LENGTH)
                && back.containsKey(SettingsCodec.LOOK_SCREEN), "N1 putBool, putNumber (int and long) and storeLooks are recorded: " + back);
        eq(4, setup.snapshot().get(SettingsCodec.MARGIN));
        eq(900L, setup.snapshot().get(SettingsCodec.CHIME_LENGTH));
        // the pill's Undo is a restore on the same instance: recorded again, so Undo all can still take it back
        setup.restore(back);
        check(setup.snapshot().get(SettingsCodec.MARGIN) == null, "the restore put the start back");
        // N2 N2b a second instance on the same store (DriveService's, the Quick panel's) records nothing and is never undone
        AppPrefs quick = new AppPrefs(store);
        setup.putNumber(SettingsCodec.VOLUME, 70);
        quick.putNumber(SettingsCodec.CHIME_SOUND, 5);
        quick.putBool(SettingsCodec.CHIME_ON, true);
        Map<String, Object> undo = ledger.undoAll(setup.snapshot());
        check(undo.containsKey(SettingsCodec.VOLUME), "the setup's own write is undone");
        check(!undo.containsKey(SettingsCodec.CHIME_SOUND) && !undo.containsKey(SettingsCodec.CHIME_ON),
                "N2 a write by another instance is not undone: " + undo);
        // a write outside the setup's keys by the setup's instance is not taken either
        setup.putBool(SettingsCodec.QUICK_ON, false);
        check(!ledger.undoAll(setup.snapshot()).containsKey(SettingsCodec.QUICK_ON), "outside keys are ignored");
        // no sink, no record
        setup.record(null);
        setup.putNumber(SettingsCodec.VOLUME, 20);
        check(ledger.undoAll(setup.snapshot()).isEmpty(), "after release nothing is recorded");
    }

    static void leaveAndState() {
        // N4a Close, Not now and Finish from the Settings-entry setup return to Settings; only the first start ends the screen
        check(!WizardModel.endsScreen(false), "from Settings the screen stays");
        check(WizardModel.endsScreen(true), "first start ends the screen");
        // N5 all three column scrolls and Settings' scroll come back
        double[] st = WizardPage.stateOf(false, WizardModel.CHIME_STEP, 80, 11, 22, 33, 44);
        eq(11, Recreate.wizardScroll(st, 0));
        eq(22, Recreate.wizardScroll(st, 1));
        eq(33, Recreate.wizardScroll(st, 2));
        eq(44, Recreate.wizardSettingsScroll(st));
        eq(80, Recreate.wizardTried(st));
        check(!Recreate.wizardFirst(st) && Recreate.wizardOn(st), "from Settings, open");
        // P8a a refresh of the open step unskips it once it differs from the start, and keeps Skipped while it does not
        SetupLedger l = SetupLedger.begin(new HashMap<String, Object>());
        l.skip(WizardModel.WHEN);
        l.settle(WizardModel.WHEN, new HashMap<String, Object>());
        check(l.skipped(WizardModel.WHEN), "unchanged stays Skipped");
        l.settle(WizardModel.WHEN, map(SettingsCodec.MARGIN, 3));
        check(!l.skipped(WizardModel.WHEN), "P8a changed: not Skipped");
    }

    static void recreateState() {
        // C3 a day or night recreate keeps the step, the Try a speed choice, the column scrolls and Settings' scroll
        double[] s = Recreate.wizard(true, true, WizardModel.EDGE, 74, new int[] {120, 340, 55}, 800);
        check(Recreate.wizardOn(s) && Recreate.wizardFirst(s), "open, first start");
        eq(WizardModel.EDGE, Recreate.wizardStep(s));
        eq(74, Recreate.wizardTried(s));
        eq(120, Recreate.wizardScroll(s, 0));
        eq(340, Recreate.wizardScroll(s, 1));
        eq(55, Recreate.wizardScroll(s, 2));
        eq(800, Recreate.wizardSettingsScroll(s));
        double[] fromSettings = Recreate.wizard(true, false, 1, -1, new int[3], 0);
        check(!Recreate.wizardFirst(fromSettings), "from Settings");
        eq(-1, Recreate.wizardTried(fromSettings));
        check(!Recreate.wizardOn(null) && !Recreate.wizardOn(Recreate.wizardOff()) && !Recreate.wizardOn(new double[] {1, 1, 2}), "none");
        eq(0, Recreate.wizardStep(null));
        eq(-1, Recreate.wizardTried(null));
        eq(0, Recreate.wizardScroll(new double[] {1}, 1));
        double[] bad = Recreate.wizard(true, true, 99, 99999, new int[] {-5, 0, 3}, -1);
        eq(0, Recreate.wizardStep(bad));
        eq(-1, Recreate.wizardTried(bad));
        eq(0, Recreate.wizardScroll(bad, 0));
        eq(0, Recreate.wizardSettingsScroll(bad));
    }

    /* ------------------------------------------------------------------ pins: what needs a screen */

    static void notesPins() throws Exception {
        SourcePins p = new SourcePins(probeDir);
        // E20 the step is stored on entry to steps 1 up, not only on Close
        p.times("WizardPage", "prefs.setWizardStep(step);", 1);
        check(p.flat("WizardPage").contains("if(step>=WizardModel.WHEN){ensureLedger();ledger.open(step);keep();prefs.setWizardStep(step);}"),
                "the step is stored on entry");
        // E21 done is set by Finish alone
        p.times("WizardPage", "prefs.setWizardDone();", 1);
        p.same("WizardPage", "private void finish()", "{prefs.setWizardDone();prefs.setWizardSeen();leave(true);}");
        p.timesAll("setWizardDone()", 2);
        // Finish clears the step, so Continue goes (A13)
        p.same("AppPrefs", "void setWizardDone()", "{prefs.edit().putBoolean(W_DONE,true).putInt(W_STEP,0).apply();}");
        // A12 Continue is offered from the stored step
        check(p.flat("WizardPage").contains("finalintresume=WizardModel.validStep(prefs.wizardStep());if(resume!=WizardModel.START){"), "Continue");
        // Not now and Close mark it seen; so does opening it from Settings (O2)
        p.same("WizardPage", "private void leave(boolean finished)", 2, "{demoStop(\"\");if(!finished){prefs.setWizardSeen();}host.leave(finished);}");
        check(p.flat("WizardPage").contains("if(!first){prefs.setWizardSeen();}"), "opened from Settings is seen");
        // the request is taken once
        p.same("AppPrefs", "boolean takeWizardRequest()",
                "{boolean asked=prefs.getBoolean(W_OPEN,false);if(asked){prefs.edit().remove(W_OPEN).apply();}return asked;}");
        // the Speed Limit screen asks only through the gate, once the permission screens are done
        p.same("SpeedLimitActivity", "private void openWizardFirst(boolean updateReady)",
                "{if(WizardModel.autoOpen(prefs.wizardSeen(),prefs.wizardDone(),prefs.wizardStep()>0,prefs.hasStoredSettings(),updateReady)&&!carMoving()){"
                        + "open.leftForWizard();prefs.requestWizard();startActivity(newIntent(this,SettingsActivity.class));}}");
        p.times("SpeedLimitActivity", "open.wizardTurn()", 1);
        // S146 14: closing What's new on an update offers the setup (the tick passes false: no update there)
        p.same("SpeedLimitActivity", "private void closeWhatsNew()",
                "{whatsNewOpen=false;whatsNewPending=false;setContentView(scroll);refresh();openWizardFirst(true);}");
        p.times("SpeedLimitActivity", "openWizardFirst(false)", 1);
        // a setup request while What's new is open leaves it (the setup replaces its content)
        check(p.flat("SettingsActivity").contains("{wizardOn=true;wizardFirst=true;wizardKept=null;whatsNewShown=false;stopNotifTick();buildWizard();}"),
                "a request while What's new is open clears it");
    }

    static void wiringPins() throws Exception {
        SourcePins p = new SourcePins(probeDir);
        String page = p.flat("WizardPage");
        String act = p.flat("SettingsActivity");
        // A17 no fifth activity: the manifest pin in ProbeTests holds; the setup is a class built into the Settings activity
        check(act.contains("newWizardPage(SettingsActivity.this,prefs,widgets,player,wizardFirst,wizardKept,newWizardPage.Host(){"), "hosted in Settings");
        check(!p.flat("WizardPage").contains("extendsActivity"), "WizardPage is not an Activity");
        // C3 C4 C7 a recreate keeps the setup and its step; the page and scroll of Settings come back after Close
        check(act.contains("out.putDoubleArray(STATE_WIZARD,wizardOn?wizard.state(settingsScroll):Recreate.wizardOff());"), "saved");
        check(act.contains("double[]guided=saved==null?null:saved.getDoubleArray(STATE_WIZARD);if(Recreate.wizardOn(guided)){wizardOn=true;"),
                "restored");
        check(act.contains("settingsScroll=Recreate.wizardSettingsScroll(guided);"), "Settings' scroll restored");
        check(act.contains("newWizardPage(SettingsActivity.this,prefs,widgets,player,wizardFirst,wizardKept,"), "the kept state reaches the setup");
        check(page.contains("this.tried=Recreate.wizardTried(kept);") && page.contains("scrollBack(middle,Recreate.wizardScroll(kept,1));"),
                "the setup takes its Try a speed choice and scrolls back");
        p.same("WizardPage", "double[] state(int settingsScroll)",
                "{returnstateOf(first,step,tried,leftScroll==null?0:leftScroll.getScrollY(),"
                        + "middleScroll==null?0:middleScroll.getScrollY(),rightScroll==null?0:rightScroll.getScrollY(),settingsScroll);}");
        check(page.contains("ledger.settle(step,m);keep();"), "P8a every refresh settles the open step");
        eq(1, SourcePins.count(page, "ledger.record("));
        eq(2, SourcePins.count(page, "prefs.record(" + "sink);"));
        check(act.contains("if(WizardModel.endsScreen(wizardFirst)){finish();}else{endWizard();}"), "N4a the Settings-entry setup returns to Settings");
        // S150a Back is Not now on the first start and Close from Settings: both go through leave(false)
        p.same("SettingsActivity", "public void onBackPressed()", "{if(wizardOn){wizard.close();}elseif(whatsNewShown){closeWhatsNew();}elseif(noticeShown){closeNotice();}else{super.onBackPressed();}}");
        p.same("WizardPage", "void close()", "{leave(false);}");
        // S150a no auto-open while the car is moving
        check(p.flat("SpeedLimitActivity").contains("&&!carMoving()){open.leftForWizard();"), "the gate reads the car");
        p.same("SpeedLimitActivity", "private boolean carMoving()",
                "{carGear=Event.Gear.UNKNOWN;carKmh=Double.NaN;carFeed.pollSpeed();carFeed.pollGear();returnWizardModel.moving(carKmh,carGear);}");
        // refuter 04 must-fix 1: the ledger is fed where a setup control stores, by the setup's own AppPrefs instance, and nowhere else
        check(!page.contains("observe(") && !page.contains("stepKeys") && !page.contains("before=m;"), "no stored-key diffs");
        check(page.contains("prefs.record(sink);") && page.contains("ledger.record(key,value);"), "the setup records at the store");
        p.same("AppPrefs", "public void putBool(String key, boolean v)", "{wrote(key,v);prefs.edit().putBoolean(key,v).apply();}");
        check(act.contains("wizard.stop();wizard.release();wizard=null;"), "the record ends with the setup");
        check(act.contains("if(wizardOn){buildWizard();}else{build();restoreScroll(Recreate.scrollY(kept));}"), "built from the saved state");
        check(act.contains("Recreate.settings(keptPage,sizeRecreating?0:wizardOn?settingsScroll:scroll.getScrollY())") && act.contains("keptPage=pendingPage>=0?pendingPage:page;"), "Settings' page is kept under the setup");
        // C1 the screen leaving ends the test chime and the timers
        p.same("SettingsActivity", "private void stopWizard()", "{if(wizardOn){wizard.stop();}}");
        check(act.contains("visual.hide();turn.stop();bsm.stop();stopWizard();AppStart.stopped(this);super.onStop();"), "onStop stops the setup");
        p.same("WizardPage", "void stop()", "{demoStop(\"\");watch.stop();}");
        // A14 Close from Settings goes back to the same page: endWizard builds the pages with the page and scroll kept
        check(act.contains("wizardOn=false;widgets.clear();build();restoreScroll(settingsScroll);"), "Close returns to the page");
        // A18 the rail's Settings button does not replace the setup: a request is taken only when none is open
        check(act.contains("if(!wizardOn&&prefs.takeWizardRequest()){"), "no second setup");
        // D5 D11 every end of a test cancels the timer and the pending chimes together
        p.same("WizardPage", "private void demoStop(String note)",
                "{boolean was=demoRunning||player.testPlaying();demo.stop();demoRunning=false;if(was){player.stopPreview();}"
                        + "if(was||!note.isEmpty()){chimeNote=note;}}");
        check(page.contains("demoStop(\"\");widgets.clear();live.clear();"), "a step change stops the test");
        // D8 a real chime that holds the sequencer ends the rest of the test
        check(page.contains(SourcePins.squash("if(!player.previewAt(demoVolume[demoNext])){demoStop(\"A real warning chime came first.\");")), "a real chime wins");
        // C9 C10 the drive starting or stopping ends it
        check(page.contains("if(DriveService.running()!=drivingAtShow){demoStop(\"\");"), "driving ends it");
        // D12 the Normal, Over and Warning buttons store nothing
        String states = p.body("WizardPage", "private void stateButtons(LinearLayout c)", 1);
        check(!states.contains("prefs.") && !states.contains("widgets."), "D12 the picture buttons write nothing");
        // D20 F6 no frame loop, no Handler, no wake: only Anim.Every timers
        check(!page.contains("Anim.Frames") && !page.contains("Handler") && !page.contains("keepScreenOn") && !page.contains("postDelayed"),
                "no frame loop, handler or screen-on");
        check(page.contains("newAnim.Every(Theme.Timing.CHIME_POLL,") && page.contains("newAnim.Every(Theme.Timing.PAGE_REFRESH,"), "Anim.Every timers");
        // F5 the setup's colours, sizes and times come from Theme (the app rules in ProbeTests check the numbers)
        check(page.contains("PageGeometry.wizard(windowDp())") && page.contains("PageGeometry.wizard(windowDp)"), "column widths from the geometry (which takes them from Theme)");
        check(p.flat("PageGeometry").contains("Theme.WIZ_EXPLAIN_DP") && p.flat("PageGeometry").contains("Theme.WIZ_PREVIEW_DP"), "the columns use the WIZ tokens");
        // E1 the rows write the Settings keys through the same widgets (one pill per release)
        check(page.contains(SourcePins.squash("widgets.toggle(\"Over-limit warning\"")) && page.contains("SettingsCodec.MARGIN,0,Theme.MARGIN_MAX"), "E1 same rows and keys");
        // P2 P1 and the HUD preview switch: not built here; the hook is named in the report
        check(!page.contains("HudWindow.show") && !page.contains("LookPreview"), "no Show on the HUD yet (S144 and S87 are on other branches)");
    }
}
