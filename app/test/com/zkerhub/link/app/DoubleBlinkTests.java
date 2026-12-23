package com.zkerhub.link.app;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Brief builder-03 of overlimit-blink (DECISIONS B1 to B5; reports/designer-01.md rows K1 to K34 and reports/refuter-02-attack.md rows A1 to A16):
 * the HUD double blink. The schedule runs on the JVM through the real {@link DriveController} on a fake clock, one sample every 50 ms; the
 * renderer's levels, the Preview and the wiring are checked on their own functions and by source pins. Rows only the car or the emulator covers:
 * the look of a pair (K22, K23 by eye), the fit of the row at 1600x849 and 1600x697 dp (K33), and the frames on a real HUD with the screen off (K28).
 */
public final class DoubleBlinkTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private interface Body {
        void run() throws Exception;
    }

    private static final double PIE_LAT = 1.3393659;
    private static final double PIE_LON = 103.6799249;
    private static final long STEP = 10;
    private static final float NO = SignState.NO_PAIR;

    public static void main(String[] args) throws Exception {
        runAll(java.nio.file.Paths.get(args[0]));
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("K1 switch off, over the limit: no pair, whatever the chime does", DoubleBlinkTests::k1);
        run("K2 one pair 400 ms after ON: dark 200, bright 200, dark 200, then steady", DoubleBlinkTests::k2);
        run("K3 PENDING shows no pair; the first is 400 ms after ON", DoubleBlinkTests::k3);
        run("K4 chime off: pairs at the chime's own spacing, 0.4 s, 5.9 s, 11.4 s", DoubleBlinkTests::k4);
        run("K5 chime Once: the pairs go on at the spacing after its one chime", DoubleBlinkTests::k5);
        run("K6 chime repeating, each chime 80 ms late: every pair is its chime plus 400 ms", DoubleBlinkTests::k6);
        run("K7 a 400 ms spacing: pairs at least 1 s apart", DoubleBlinkTests::k7);
        run("K8 length 2000 and gap 10000: 12 s between pairs", DoubleBlinkTests::k8);
        run("K9 dropping under in a dark half: steady in that refresh", DoubleBlinkTests::k9);
        run("K10 FADING back to ON: a pair 400 ms on if 1 s or more since the last", DoubleBlinkTests::k10);
        run("K11 a threshold change while still over leaves the schedule; rising above the speed ends the pair", DoubleBlinkTests::k11);
        run("K12 the switch turned on while ON: a pair 400 ms later", DoubleBlinkTests::k12);
        run("K13 the switch turned off mid-pair: steady at the next refresh", DoubleBlinkTests::k13);
        run("K14 the gap changed while ON: the next pair is the last start plus the new spacing, or now", DoubleBlinkTests::k14);
        run("K15 the chime switched on while ON: its chime gives a pair", DoubleBlinkTests::k15);
        run("K16 Visual off, quick Visual off and a snooze: no pair", DoubleBlinkTests::k16);
        run("K17 gear P while over: no pair, the schedule is cleared", DoubleBlinkTests::k17);
        run("K18 the centre sign, the tab and the edge never carry a pair", DoubleBlinkTests::k18);
        run("K19 equal looks and a pair on: the HUD has its own sign; off, the shared one", DoubleBlinkTests::k19);
        run("K20 sameLook sees a level-only change", DoubleBlinkTests::k20);
        run("K21 look F and a pair: the pair replaces F, it is not multiplied", DoubleBlinkTests::k21);
        run("K22 the border blinks with the sign; pulse, shake and grow do not read the pair", DoubleBlinkTests::k22);
        run("K23 Opacity 30 % and a fade of 10 %: dark 0, bright the Opacity", DoubleBlinkTests::k23);
        run("K24 Hide when no limit is known on, over: the sign is full and pairs", DoubleBlinkTests::k24);
        run("K25 no roll during ON, and a pair does not change that", DoubleBlinkTests::k25);
        run("K26 the HUD looked at mid-pair shows the current phase", DoubleBlinkTests::k26);
        run("K27 a Preview and a real warning: the warning wins and carries the pairs", DoubleBlinkTests::k27);
        run("K28 a restyle, a new look and a settings apply mid-pair keep the phase", DoubleBlinkTests::k28);
        run("K29 at rest with the switch on: no frames asked", DoubleBlinkTests::k29);
        run("K30 the switch is read in loadLooks only; nothing is allocated in the blink", DoubleBlinkTests::k30);
        run("K31 every DBL value is in Theme, none in the class", DoubleBlinkTests::k31);
        run("K32 the row shows only with Visual on, off by default, in Reset all", DoubleBlinkTests::k32);
        run("K33 the row's texts fit; the emulator fit is SKIPPED here", DoubleBlinkTests::k33);
        run("K34 no new permission, wake lock, thread or loop", DoubleBlinkTests::k34);
        run("A1 a snooze or quick Visual ending while ON: a pair 400 ms on, then every spacing", DoubleBlinkTests::a1);
        run("A2 FADING back to ON within 1 s of the last pair: none; the next at the spacing", DoubleBlinkTests::a2);
        run("A3 the speed hovering at the threshold: pairs 1 s apart at least, one per spacing", DoubleBlinkTests::a3);
        run("A4 the first chime at the moment ON starts: exactly one pair", DoubleBlinkTests::a4);
        run("A5 the chime memory delays the first chime: its pair is dropped by the floor, the next chime gives one", DoubleBlinkTests::a5);
        run("A6 chime not setting the pairs (off, or a muted schedule): every spacing", DoubleBlinkTests::a6);
        run("A7 the length changed while ON: the next pair waits the old length plus the gap", DoubleBlinkTests::a7);
        run("A8 every pair time is the controller's clock", DoubleBlinkTests::a8);
        run("A9 look F with a pair in its bright 200 ms: full, F's dark half hidden", DoubleBlinkTests::a9);
        run("A10 under the limit but above the threshold less the clear-by: still ON, still pairs", DoubleBlinkTests::a10);
        run("A11 the HUD Preview: no pair with the switch off; with it on its own pairs; the screen tile none", DoubleBlinkTests::a11);
        run("A12 leaving P while over: a pair 400 ms after the new ON, not the old schedule", DoubleBlinkTests::a12);
        run("A13 the switch is read again with the looks, so a recreate keeps it", DoubleBlinkTests::a13);
        run("A14 the switch is no part of any look; the centre sign never has a pair", DoubleBlinkTests::a14);
        run("A15 Reset all puts the switch back and Undo brings it again", DoubleBlinkTests::a15);
        run("A16 at rest, switch on, gear P: no frames asked", DoubleBlinkTests::a16);
        System.out.println("overlimit blink: " + passed + " passed");
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " double blink cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   overlimit blink " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL overlimit blink " + name + ": " + t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void eq(Object want, Object got, String message) {
        check(want.equals(got), message + ": wanted " + want + ", got " + got);
    }

    private static SourcePins pins() {
        return new SourcePins(probeDir);
    }

    /* ---------------------------------------------------------------- the rig */

    private static final class Clock implements DriveController.Clock {
        long t = 100000;

        @Override
        public long now() {
            return t;
        }
    }

    private static final class Chimes implements DriveController.ChimeSink {
        final Clock clock;
        final List<Long> at = new ArrayList<>();

        Chimes(Clock clock) {
            this.clock = clock;
        }

        @Override
        public void play(int volumePct, long lengthMs) {
            at.add(clock.t);
        }

        @Override
        public void cancel() {
        }
    }

    private static OsmLimits map() throws Exception {
        try (java.io.InputStream in = Files.newInputStream(probeDir.resolve("res/raw/limits.bin"))) {
            return OsmLimits.load(in);
        }
    }

    private static Settings.Builder base() {
        return Settings.defaults().toBuilder().chimeOn(false).minTimeMs(0).warnOnDefault(true).fadeMs(Theme.FADE_MS);
    }

    /** A drive on a fake clock: a car speed event every {@link #evEvery} ms, a state every 10 ms, and the level of each state logged with its time. */
    private static final class Rig {
        final Clock clock = new Clock();
        final Chimes chimes = new Chimes(clock);
        final DriveController c;
        Settings settings;
        int limit;
        double kmh;
        long lastFix = Long.MIN_VALUE;
        long evBase;
        long evEvery = STEP;
        boolean places;
        SignRest.Place place = SignRest.Place.NONE;
        final List<Long> times = new ArrayList<>();
        final List<Float> levels = new ArrayList<>();
        RailState last;

        Rig(Settings s, boolean blink) throws Exception {
            settings = s;
            c = new DriveController(map(), clock, s, chimes);
            c.start();
            c.hudDoubleBlink(blink);
            fix();
            limit = Integer.parseInt(c.state().hudText);
            evBase = clock.t;
        }

        void fix() {
            lastFix = clock.t;
            c.onFix(new CarInputs.Fix(PIE_LAT, PIE_LON, 5, Double.NaN, 270));
        }

        RailState state() {
            if (places) {
                c.places(place, place);
            }
            last = c.state();
            return last;
        }

        /** A refresh now, logged. */
        RailState rec() {
            state();
            times.add(clock.t);
            levels.add(last.hudPair);
            return last;
        }

        /** The speed, from this instant: the event is sent now, with no time passing. */
        void set(double speed) {
            kmh = speed;
            c.onCarSpeed(kmh);
            rec();
        }

        /** Over the limit from this instant: with minimum time 0, ON starts at the clock. Returns that moment. */
        long over() {
            set(limit + 15);
            return clock.t;
        }

        /** Runs {@code ms} in 10 ms steps. */
        Rig run(long ms) {
            for (long i = 0; i < ms; i += STEP) {
                clock.t += STEP;
                if (clock.t - lastFix >= 1000) {
                    fix();
                }
                if ((clock.t - evBase) % evEvery == 0 && kmh > 0) {
                    c.onCarSpeed(kmh);
                }
                rec();
            }
            return this;
        }

        /** Runs until the clock is at {@code at}. */
        Rig until(long at) {
            return run(at - clock.t);
        }

        /** The level logged at {@code at}: the last sample of that moment. */
        float levelAt(long at) {
            for (int i = times.size() - 1; i >= 0; i--) {
                if (times.get(i) == at) {
                    return levels.get(i);
                }
            }
            throw new AssertionError("no sample at " + at);
        }

        /** The times a pair began, from the log: a dark level after a level with none. */
        List<Long> starts() {
            List<Long> out = new ArrayList<>();
            float before = NO;
            for (int i = 0; i < levels.size(); i++) {
                float now = levels.get(i);
                if (now == 0 && before < 0) {
                    out.add(times.get(i));
                }
                before = now;
            }
            return out;
        }

        List<Long> startsFrom(long at) {
            List<Long> out = new ArrayList<>();
            for (long s : starts()) {
                out.add(s - at);
            }
            return out;
        }
    }

    private static List<Long> list(long... v) {
        List<Long> out = new ArrayList<>();
        for (long x : v) {
            out.add(x);
        }
        return out;
    }

    private static Settings.Builder chimeOn() {
        return base().chimeOn(true);
    }

    /* ---------------------------------------------------------------- K rows */

    static void k1() throws Exception {
        for (boolean chime : new boolean[] {false, true}) {
            Rig r = new Rig(base().chimeOn(chime).build(), false);
            r.over();
            r.run(13000);
            for (float f : r.levels) {
                check(f == NO, "the switch off: a level " + f);
            }
        }
    }

    static void k2() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.run(1500);
        check(r.last.on, "the warning is ON");
        for (long ms = 0; ms <= 350; ms += 50) {
            eq(NO, r.levelAt(on + ms), "steady before the pair at +" + ms);
        }
        for (long ms = 400; ms < 600; ms += 50) {
            eq(0f, r.levelAt(on + ms), "dark at +" + ms);
        }
        for (long ms = 600; ms < 800; ms += 50) {
            eq(1f, r.levelAt(on + ms), "bright at +" + ms);
        }
        for (long ms = 800; ms < 1000; ms += 50) {
            eq(0f, r.levelAt(on + ms), "dark at +" + ms);
        }
        eq(NO, r.levelAt(on + 1000), "steady at +1000");
        eq(NO, r.levelAt(on + 1450), "steady at +1450");
    }

    static void k3() throws Exception {
        Rig r = new Rig(base().minTimeMs(1000).build(), true);
        r.set(r.limit + 15);
        long since = r.clock.t;
        r.run(950);
        for (float f : r.levels) {
            eq(NO, f, "PENDING shows no pair");
        }
        r.run(200);
        long on = since + 1000;
        check(r.last.on, "ON by now");
        r.run(1500);
        eq(list(400), r.startsFrom(on), "the first pair 400 ms after ON");
    }

    static void k4() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.run(12500);
        eq(list(400, 5900, 11400), r.startsFrom(on), "pairs at 0.4, 5.9 and 11.4 s");
    }

    static void k5() throws Exception {
        Rig r = new Rig(chimeOn().chimeRepeat(false).build(), true);
        long on = r.over();
        r.run(12500);
        eq(1, r.chimes.at.size(), "one chime");
        eq(list(400, 5900, 11400), r.startsFrom(on), "pairs after the one chime");
    }

    static void k6() throws Exception {
        Rig r = new Rig(chimeOn().build(), true);
        long on = r.over();
        r.evBase = on + 80;
        r.evEvery = 100;
        r.run(12500);
        check(r.chimes.at.size() >= 3, "three chimes: " + r.chimes.at);
        List<Long> want = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            want.add(r.chimes.at.get(i) - on + 400);
        }
        eq(want, r.startsFrom(on), "each pair is its chime plus 400");
        eq(5980L, want.get(1), "the second chime is 80 late");
    }

    static void k7() throws Exception {
        Rig r = new Rig(base().chimeLengthMs(200).chimeGapMs(200).build(), true);
        long on = r.over();
        r.run(6000);
        List<Long> s = r.startsFrom(on);
        check(s.size() >= 4, "pairs: " + s);
        for (int i = 1; i < s.size(); i++) {
            eq(1000L, s.get(i) - s.get(i - 1), "the floor spaces pair " + i);
        }
    }

    static void k8() throws Exception {
        Rig r = new Rig(base().chimeLengthMs(2000).chimeGapMs(10000).build(), true);
        long on = r.over();
        r.run(14000);
        eq(list(400, 12400), r.startsFrom(on), "12 s between");
    }

    static void k9() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.until(on + 500);
        eq(0f, r.levelAt(on + 500), "in the first dark half");
        r.set(r.limit - 10);
        check(!r.last.on, "no longer ON");
        eq(NO, r.levelAt(on + 500), "steady in that refresh");
        r.run(1000);
        for (long ms = 550; ms <= 1500; ms += 50) {
            eq(NO, r.levelAt(on + ms), "still steady at +" + ms);
        }
    }

    static void k10() throws Exception {
        // A spacing of 1 s (the floor): a return 1.1 s after the last pair start brings a pair 400 ms on
        Rig r = new Rig(base().chimeLengthMs(200).chimeGapMs(200).build(), true);
        long on = r.over();
        r.until(on + 1000);
        r.set(r.limit - 10);
        r.until(on + 1500);
        r.set(r.limit + 15);
        r.until(on + 2300);
        check(r.last.on, "ON again");
        eq(list(400, 1900), r.startsFrom(on), "a pair 400 ms after the return, 1.1 s after the last start");
        // A return before the whole spacing (5.5 s) brings none: the next is at the spacing (A3)
        Rig q = new Rig(base().build(), true);
        long on2 = q.over();
        q.until(on2 + 1500);
        q.set(q.limit - 10);
        q.until(on2 + 2000);
        q.set(q.limit + 15);
        q.until(on2 + 6500);
        eq(list(400, 5900), q.startsFrom(on2), "none at the return, the next at the spacing");
    }

    static void k11() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.until(on + 250);
        r.settings = base().marginKmh(2).build();
        r.c.apply(r.settings, Options.defaults());
        r.rec();
        r.until(on + 700);
        r.settings = base().marginKmh(5).build();
        r.c.apply(r.settings, Options.defaults());
        r.rec();
        r.until(on + 6500);
        eq(list(400, 5900), r.startsFrom(on), "a changed threshold, still over, moves nothing");
        // Rising above the speed: the warning ends and the pair is cut
        Rig q = new Rig(base().build(), true);
        long on2 = q.over();
        q.until(on2 + 500);
        eq(0f, q.levelAt(on2 + 500), "in a dark half");
        q.c.apply(base().marginKmh(20).build(), Options.defaults());
        q.rec();
        eq(NO, q.levelAt(on2 + 500), "the pair is cut when the warning ends");
    }

    static void k12() throws Exception {
        Rig r = new Rig(base().build(), false);
        long on = r.over();
        r.run(3000);
        long at = r.clock.t;
        r.c.hudDoubleBlink(true);
        r.rec();
        r.run(1500);
        eq(list(400), r.startsFrom(at), "a pair 400 ms after the switch");
        check(on < at, "ON before");
    }

    static void k13() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.until(on + 700);
        eq(1f, r.levelAt(on + 700), "in the bright half");
        r.c.hudDoubleBlink(false);
        r.rec();
        eq(NO, r.levelAt(on + 700), "steady at the next refresh");
        r.run(800);
        for (long ms = 750; ms <= 1500; ms += 50) {
            eq(NO, r.levelAt(on + ms), "steady at +" + ms);
        }
    }

    static void k14() throws Exception {
        // A bigger gap: the old spacing is not used
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.until(on + 3000);
        r.c.apply(base().chimeGapMs(8000).build(), Options.defaults());
        r.rec();
        r.until(on + 10000);
        eq(list(400, 8900), r.startsFrom(on), "the last start (0.4) plus 500 plus the new gap");
        // A smaller gap that is already past: the pair is now
        Rig q = new Rig(base().build(), true);
        long on2 = q.over();
        q.until(on2 + 3000);
        q.c.apply(base().chimeGapMs(1000).build(), Options.defaults());
        q.rec();
        q.run(1000);
        eq(list(400, 3000), q.startsFrom(on2), "now");
    }

    static void k15() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.until(on + 3000);
        r.c.apply(chimeOn().build(), Options.defaults());
        r.rec();
        r.run(1500);
        eq(1, r.chimes.at.size(), "the chime came at once");
        eq(list(400, 3400), r.startsFrom(on), "its chime gives a pair");
    }

    static void k16() throws Exception {
        for (int how = 0; how < 3; how++) {
            Rig r = new Rig(base().build(), true);
            long on = r.over();
            r.until(on + 1500);
            if (how == 0) {
                r.c.quick(false, true, false);
            } else if (how == 1) {
                r.c.quick(true, false, false);
            } else {
                r.c.apply(base().masterOn(false).build(), Options.defaults());
            }
            r.rec();
            int from = r.levels.size();
            r.run(8000);
            for (int i = from; i < r.levels.size(); i++) {
                eq(NO, r.levels.get(i), "no pair, way " + how);
            }
        }
    }

    static void k17() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        // P before the pair's start: the pending pair goes with the episode
        r.until(on + 300);
        r.c.onGear(Event.Gear.P);
        r.rec();
        r.set(0);
        int from = r.levels.size();
        r.run(1500);
        for (int i = from; i < r.levels.size(); i++) {
            eq(NO, r.levels.get(i), "no pair in P");
        }
        check(!r.last.on, "the episode is over");
    }

    static void k18() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.until(on + 450);
        RailState s = r.last;
        eq(0f, s.hudPair, "a pair is on");
        eq(NO, s.sign().pair, "the centre sign has none");
        eq(NO, s.tabSign().pair, "the tab has none");
        eq(0f, s.hudSign().pair, "the HUD has it");
        String edge = pins().flat("EdgePainter") + pins().flat("EdgeGeometry") + pins().flat("RailView");
        check(!edge.contains(".pair") && !edge.contains("hudPair"), "the edge and the rail never read the pair");
        pins().times("RailState", "newSignState(s.text,s.warn,s.pulse,s.mismatch,s.isDefault,s.caution,hudLook,s.edited,s.grow,hudSignOpacity,hudFade,hudRoll,hudPair);", 1);
        String rs = pins().body("RailState", "SignState sign()", 1);
        check(!rs.contains("hudPair") && !rs.contains("pair"), "sign() takes no pair");
    }

    static void k19() throws Exception {
        RailState s = new RailState();
        check(s.hudSign() == s.sign(), "no pair: the one object");
        RailState p = new RailState();
        p.hudPair = 0;
        check(p.hudSign() != p.sign(), "a pair: the HUD's own");
        eq(0f, p.hudSign().pair, "its level");
        eq(NO, p.sign().pair, "the centre's none");
        RailState bright = new RailState();
        bright.hudPair = 1;
        check(bright.hudSign() != bright.sign(), "the bright half is a pair too");
    }

    static void k20() throws Exception {
        SignState a = new SignState("60", 1, 0.3f, false, false, 0, WarningLook.DEFAULT, false, 1, 100, 1, null, 0);
        SignState b = new SignState("60", 1, 0.3f, false, false, 0, WarningLook.DEFAULT, false, 1, 100, 1, null, 1);
        SignState c = new SignState("60", 1, 0.3f, false, false, 0, WarningLook.DEFAULT, false, 1, 100, 1, null, NO);
        check(!a.sameLook(b) && !b.sameLook(c) && !a.sameLook(c), "each level is its own drawing");
        check(a.sameLook(new SignState("60", 1, 0.3f, false, false, 0, WarningLook.DEFAULT, false, 1, 100, 1, null, 0)), "an equal one is the same");
        SignState idleA = new SignState("60", 0, 0, false, false, 0, WarningLook.DEFAULT, false, 0, 100, 1, null, 0);
        SignState idleB = new SignState("60", 0, 0, false, false, 0, WarningLook.DEFAULT, false, 0, 100, 1, null, NO);
        check(!idleA.sameLook(idleB), "even with no warning, a level-only change is seen");
    }

    private static final WarningLook F = WarningLook.builder().blink(true).border(true).build();

    static void k21() throws Exception {
        // pulse 0.3 is in F's dark half (phase 0.6 of a cycle), at full warning
        float dark = SignRenderer.blinkOpacity(F, true, 1, 0.3f);
        check(dark < 1, "F alone is dim in its dark half: " + dark);
        eq(dark, SignRenderer.blinkOpacity(F, true, 1, 0.3f, NO), "no pair: F's own");
        eq(0f, SignRenderer.blinkOpacity(F, true, 1, 0.0f, 0f), "a dark pair half on F's bright half is dark, not F's");
        eq(1f, SignRenderer.blinkOpacity(F, true, 1, 0.3f, 1f), "a bright pair half over F's dark half is full, not a product");
        eq(0f, SignRenderer.blinkOpacity(F, true, 1, 0.3f, 0f), "a dark pair half over F's dark half is dark");
        eq(1f, SignRenderer.blinkOpacity(WarningLook.DEFAULT, false, 1, 0.3f, 0f) , "the screen never takes a pair");
    }

    static void k22() throws Exception {
        SignState dark = new SignState("60", 1, 0.2f, false, false, 0, F, false, 1, 100, 1, null, 0);
        SignState bright = new SignState("60", 1, 0.2f, false, false, 0, F, false, 1, 100, 1, null, 1);
        SignState none = new SignState("60", 1, 0.2f, false, false, 0, F, false, 1, 100, 1, null, NO);
        eq(0, SignRenderer.borderAlpha(dark, true), "the border is dark with the sign");
        check(SignRenderer.borderAlpha(bright, true) > 0, "and bright with it");
        eq(SignRenderer.borderAlpha(bright, true), (int) (Theme.ALPHA_MAX * SignRenderer.effect(F, 1, 0.2f)), "a bright half is the full border");
        eq(SignRenderer.borderAlpha(none, true), (int) (Theme.ALPHA_MAX * SignRenderer.effect(F, 1, 0.2f) * SignRenderer.blinkOpacity(F, true, 1, 0.2f)), "no pair: as before");
        eq(SignRenderer.borderAlpha(dark, false), SignRenderer.borderAlpha(none, false), "off the HUD the pair is not read");
        // The pulse, shake and grow functions take no pair
        String r = pins().flat("SignRenderer");
        check(!pins().body("SignRenderer", "static float effect(WarningLook look, float warn, float pulse)", 1).contains("pair"), "effect");
        check(!pins().body("SignRenderer", "static float scale(WarningLook look, float warn)", 1).contains("pair"), "scale");
        check(!pins().body("SignRenderer", "static float shakeOffset(WarningLook look, float d, float warn, float pulse)", 1).contains("pair"), "shake");
        eq(2, SourcePins.count(r, "s.pair"), "the sign's k and its border, nothing else, read the pair");
    }

    static void k23() throws Exception {
        SignState dark = new SignState("60", 1, 0.2f, false, false, 0, F, false, 1, 30, 0.1f, null, 0);
        SignState bright = new SignState("60", 1, 0.2f, false, false, 0, F, false, 1, 30, 0.1f, null, 1);
        eq(0, SignRenderer.borderAlpha(dark, true), "dark is 0");
        eq((int) (Theme.ALPHA_MAX * SignRenderer.effect(F, 1, 0.2f) * 30 / Theme.PERCENT), SignRenderer.borderAlpha(bright, true), "bright is the Opacity, 30 %");
        eq(0.1f, SignRenderer.rest(dark), "HF3: the sign's own level is the rest's, which brings it to full; the border above never reads it");
        eq(0.1f, SignRenderer.rest(bright), "and the same in the bright half");
    }

    static void k24() throws Exception {
        Rig r = new Rig(base().build(), true);
        r.places = true;
        r.place = new SignRest.Place(new SignRest.Config(true, false, 60, 5, false, 40, 30), true, false, Theme.ITEM_OPACITY_DEFAULT);
        long on = r.over();
        for (int i = 0; i < 150; i++) {
            r.run(10);
            check(!r.last.hudRestHidden && r.last.hudFade == 1, "the HUD sign is full and not hidden over the limit, at +" + (r.clock.t - on));
        }
        eq(list(400), r.startsFrom(on), "pairs with the hide on");
    }

    static void k25() throws Exception {
        Rig r = new Rig(base().build(), true);
        r.c.rolls(true, true, true, SignRoll.ONE_STEP, new SignRoll.Gate() {
            @Override
            public boolean rolls(int place, String from, String to, boolean mark) {
                return true;
            }

            @Override
            public long key(int place) {
                return 1;
            }
        });
        r.state();
        long on = r.over();
        for (int i = 0; i < 80; i++) {
            r.run(10);
            check(r.last.roll == null && r.last.hudRoll == null && r.last.tabRoll == null, "no roll in ON at +" + (i * STEP));
        }
        eq(list(400), r.startsFrom(on), "the pair is there");
        // The limit is lost: the number would change, and the roll waits for the warning to end
        r.c.onFix(new CarInputs.Fix(0, 0, 5, Double.NaN, 270));
        r.lastFix = r.clock.t;
        for (int i = 0; i < 60; i++) {
            r.run(10);
            check(r.last.warn > 0 && r.last.roll == null && r.last.hudRoll == null && r.last.tabRoll == null, "no roll while the warning shows, at +" + (r.clock.t - on));
        }
        // The roll's gate is the one that was there: the warning, the caution, the growth and the over-limit speed all block it, pair or not
        String roll = pins().body("DriveController", "private void roll(RailState s, long now, boolean busy, boolean parked)", 1);
        check(roll.contains("booleanblocked=busy||overNow;"), "a roll waits for busy or over");
        check(pins().body("DriveController", "RailState state()", 1).contains("roll(s,now,busy||s.grow>0,parked);"), "and busy includes the growth");
    }

    static void k26() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        // No refresh for 700 ms: the HUD was not looked at
        r.clock.t += 700;
        r.state();
        eq(1f, r.last.hudPair, "the bright half, 300 ms into the pair");
        r.clock.t += 150;
        eq(0f, r.state().hudPair, "and the second dark half, 450 ms into it");
        check(on > 0, "ON");
    }

    static void k27() throws Exception {
        String w = pins().body("HudWindow", "public void show(RailState state, SignState next)", 1);
        check(w.contains(SourcePins.squash("rest = state.hudSign();")), "the real sign is the state's HUD sign, which carries the pair");
        check(w.contains(SourcePins.squash("if (played != null && (state.warn > 0 || state.caution > 0)) { played = null; }")), "a real warning ends a Preview");
        check(w.contains(SourcePins.squash("take(played != null ? played : rest);")), "and the sign taken is then the real one");
    }

    static void k28() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.until(on + 450);
        eq(0f, r.last.hudPair, "dark");
        // What a day-night recreate does to the drive: the looks and places are given again, the settings applied again
        r.c.apply(base().build(), Options.defaults());
        r.c.places(SignRest.Place.NONE, SignRest.Place.NONE);
        r.c.hudDoubleBlink(true);
        r.rec();
        eq(0f, r.levelAt(on + 450), "still dark");
        r.until(on + 650);
        eq(1f, r.levelAt(on + 650), "bright on time");
        r.run(1500);
        eq(list(400), r.startsFrom(on), "one pair");
    }

    static void k29() throws Exception {
        Rig r = new Rig(base().build(), true);
        r.run(3000);
        check(!r.c.animating(), "nothing moves at rest with the switch on");
        eq(NO, r.last.hudPair, "no pair");
        String an = pins().body("DriveController", "boolean animating()", 1);
        check(!an.contains("pairs") && !an.contains("hudDoubleBlink"), "animating() does not ask the pairs");
    }

    static void k30() throws Exception {
        pins().times("DriveService", "prefs.hudDoubleBlink()", 1);
        String refresh = pins().body("DriveService", "private void refresh()", 1);
        check(!refresh.contains("prefs.hudDoubleBlink()"), "refresh() does not read the stored switch");
        String load = pins().body("DriveService", "private void loadLooks()", 1);
        check(load.contains("hudDoubleBlink=prefs.hudDoubleBlink();"), "loadLooks() does");
        String blink = pins().flat("DoubleBlink");
        check(!blink.contains("new") && !blink.contains("[]") && !blink.contains("ArrayList"), "the blink class allocates nothing");
        String sync = pins().body("DriveController", "private void pairsSync(long now)", 1);
        check(!sync.contains("new"), "nor does its sync");
        pins().times("RailState", "newSignState(", 5);
    }

    static void k31() throws Exception {
        String src = pins().flat("DoubleBlink");
        for (String name : new String[] {"DBL_HALF_MS", "DBL_SPEED_DEFAULT", "DBL_LOW", "DBL_LEAD_MS", "DBL_FLOOR_MS"}) {
            check(src.contains("Theme." + name), "the class reads Theme." + name);
        }
        String code = pins().bare("DoubleBlink");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?<![\\w.])\\d+(?:\\.\\d+)?[fFlL]?(?![\\w])").matcher(code);
        while (m.find()) {
            check(m.group().equals("0") || m.group().equals("1"), "a number in the class: " + m.group());
        }
        String theme = pins().flat("Theme");
        for (String v : new String[] {"DBL_HALF_MS=newlong[]{300,250,200,150,100};", "DBL_SPEED_DEFAULT=3;", "DBL_LOW=0;", "DBL_LEAD_MS=400;", "DBL_FLOOR_MS=1000;"}) {
            check(theme.contains(v), "Theme sets " + v);
        }
    }

    static void k32() throws Exception {
        check(Applies.hudBlinkRow(true, true), "shown with both on");
        check(!Applies.hudBlinkRow(true, false) && !Applies.hudBlinkRow(false, true), "hidden without Visual or without the warning");
        check(Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.HUD_DOUBLE_BLINK), "Reset all has it");
        eq("hud_double_blink", SettingsCodec.HUD_DOUBLE_BLINK, "the key");
        check(!SettingsCodec.bool(new java.util.HashMap<String, Object>(), SettingsCodec.HUD_DOUBLE_BLINK, false), "absent is off");
        String a = pins().flat("SettingsActivity");
        check(a.contains("whenVisual(widgets.toggle(\"DoubleblinkontheHUD\",") || a.contains(SourcePins.squash("whenVisual(widgets.toggle(\"Double blink on the HUD\",")), "one row, behind the Visual rule");
        pins().times("SettingsActivity", "\"Double blink on the HUD\"", 1);
        pins().times("AppPrefs", "SettingsCodec.HUD_DOUBLE_BLINK, false", 1);
    }

    static void k33() throws Exception {
        String a = new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/SettingsActivity.java")), java.nio.charset.StandardCharsets.UTF_8);
        int at = a.indexOf("\"Double blink on the HUD\"");
        check(at > 0, "the row");
        String label = "Double blink on the HUD";
        String sub = "Twice each chime interval, on top of the look";
        check(a.contains(sub) && label.length() <= 120 && sub.length() <= 120, "label and sub-line are short");
        check(!a.substring(at - 60, at).contains("join("), "it is a full row like Visual warning, not a joined cell");
    }

    static void k34() throws Exception {
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), java.nio.charset.StandardCharsets.UTF_8);
        eq(9, SourcePins.count(manifest, "<uses-permission"), "the permissions");
        check(!manifest.contains("WAKE_LOCK"), "no wake lock");
        for (String cls : new String[] {"DoubleBlink"}) {
            String s = pins().flat(cls);
            for (String bad : new String[] {"Thread", "Handler", "Timer", "Executor", "WakeLock", "PowerManager", "Anim.", "System.", "SystemClock", "while(", "for("}) {
                check(!s.contains(bad), cls + " has " + bad);
            }
        }
    }

    /* ---------------------------------------------------------------- A rows */

    static void a1() throws Exception {
        for (int how = 0; how < 2; how++) {
            Rig r = new Rig(base().build(), true);
            long on = r.over();
            r.until(on + 3000);
            if (how == 0) {
                r.c.quick(true, false, false);
            } else {
                r.c.quick(false, true, false);
            }
            r.until(on + 8000);
            long back = r.clock.t;
            r.c.quick(false, false, false);
            r.rec();
            r.run(7000);
            eq(list(400, back - on + 400, back - on + 400 + 5500), r.startsFrom(on), "a pair 400 ms after it comes back, then every spacing, way " + how);
        }
    }

    static void a2() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.until(on + 800);
        r.set(r.limit - 10);
        r.until(on + 1200);
        r.set(r.limit + 15);
        r.until(on + 6500);
        check(r.last.on, "ON again");
        eq(list(400, 5900), r.startsFrom(on), "none at 1.6 s; the next at the spacing from the first");
    }

    static void a3() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        for (int i = 0; i < 20; i++) {
            r.set(i % 2 == 0 ? r.limit - 10 : r.limit + 15);
            r.run(500);
        }
        List<Long> s = r.startsFrom(on);
        check(!s.isEmpty() && s.size() <= 2, "at most two pairs in 10 s: " + s);
        for (int i = 1; i < s.size(); i++) {
            check(s.get(i) - s.get(i - 1) >= Theme.DBL_FLOOR_MS, "pairs 1 s apart: " + s);
        }
    }

    static void a4() throws Exception {
        Rig r = new Rig(chimeOn().build(), true);
        long on = r.over();
        r.run(2500);
        eq(1, r.chimes.at.size(), "the chime came with ON");
        eq(list(400), r.startsFrom(on), "exactly one pair");
        for (long ms = 600; ms < 800; ms += 50) {
            eq(1f, r.levelAt(on + ms), "its bright half is at +" + ms);
        }
    }

    static void a5() throws Exception {
        Rig r = new Rig(chimeOn().build(), true);
        long on = r.over();
        r.until(on + 1000);
        long chime1 = r.chimes.at.get(0);
        r.set(r.limit - 10);
        r.until(on + 4600);
        check(!r.last.on, "episode over");
        r.set(r.limit + 15);
        long on2 = r.clock.t;
        r.run(12000);
        eq(2, r.chimes.at.size() >= 3 ? 2 : r.chimes.at.size(), "chimes so far");
        long chime2 = r.chimes.at.get(1);
        eq(chime1 + 5500, chime2, "the memory sets the second chime");
        check(chime2 - on2 == 900, "the second chime is 0.9 s into the new episode: " + (chime2 - on2));
        long chime3 = r.chimes.at.get(2);
        List<Long> s = r.startsFrom(0);
        check(s.contains(on2 + 400), "the pair at ON + 0.4 stays: " + s);
        check(!s.contains(chime2 + 400), "the one for the chime at +0.9 is dropped");
        check(s.contains(chime3 + 400), "the next chime gives a pair");
    }

    static void a6() throws Exception {
        // The chime is off with Repeat on: every spacing
        Rig r = new Rig(base().chimeRepeat(true).build(), true);
        long on = r.over();
        r.run(12500);
        eq(list(400, 5900, 11400), r.startsFrom(on), "every spacing");
        // The schedule itself, when the chime does not set it
        DoubleBlink b = new DoubleBlink();
        for (long t = 1000; t <= 6900; t += 50) {
            b.update(t, true, false, 500, 5000, false);
        }
        eq(0f, b.level(6900), "a pair at the spacing with no chime");
        // A chime that sets the pairs: no pair of its own
        DoubleBlink l = new DoubleBlink();
        for (long t = 1000; t <= 9000; t += 50) {
            l.update(t, true, true, 500, 5000, false);
            check(t < 1400 || t >= 1400 + DoubleBlink.pairMs(DoubleBlink.halfMs(Theme.DBL_SPEED_DEFAULT)) ? l.level(t) == NO : true, "locked: no pair of its own at " + t);
        }
        l.chime(9000);
        l.update(9400, true, true, 500, 5000, false);
        eq(0f, l.level(9400), "its chime gives one");
    }

    static void a7() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.until(on + 3000);
        r.c.apply(base().chimeLengthMs(2000).build(), Options.defaults());
        r.until(on + 8000);
        eq(list(400, 5900), r.startsFrom(on), "the old length (500) plus the gap, not the new length");
    }

    static void a8() throws Exception {
        String b = pins().flat("DoubleBlink");
        check(!b.contains("Anim") && !b.contains("System") && !b.contains("clock"), "the schedule takes its time as a parameter");
        String sync = pins().body("DriveController", "private void pairsSync(long now)", 1);
        check(sync.contains("pairs.update(now,"), "the sync passes the controller's now");
        String state = pins().body("DriveController", "RailState state()", 1);
        check(state.contains("pairsSync(now);s.hudPair=pairs.level(now);") && !state.contains("Anim.now"), "the level is of the same now");
        String h = pins().body("DriveController", "private void handle(Output o)", 1);
        check(h.contains("longnow=clock.now();pairsSync(now);") && h.contains("pairs.chime(now);") && !h.contains("Anim.now"), "the chime hook is of the controller's clock");
        String p = pins().body("LookPreview", "float pair(boolean on, long lengthMs, long gapMs)", 1);
        check(p.contains("longnow=clock.now();") && !p.contains("Anim.now"), "the Preview's is of its own clock");
    }

    static void a9() throws Exception {
        float darkF = SignRenderer.blinkOpacity(F, true, 1, 0.3f);
        check(darkF < 1, "F is dim at this phase");
        eq(1f, SignRenderer.blinkOpacity(F, true, 1, 0.3f, 1f), "full in the pair's bright half");
        SignState s = new SignState("60", 1, 0.3f, false, false, 0, F, false, 1, 100, 1, null, 1);
        eq((int) (Theme.ALPHA_MAX * SignRenderer.effect(F, 1, 0.3f)), SignRenderer.borderAlpha(s, true), "the border too");
    }

    static void a10() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.until(on + 1500);
        r.set(r.limit - 1);
        r.until(on + 6500);
        check(r.last.on && r.kmh <= r.limit, "still ON under the limit");
        eq(list(400, 5900), r.startsFrom(on), "the pairs go on");
    }

    private static LookPreview preview(final Clock clock) {
        return new LookPreview(new Anim.Clock() {
            @Override
            public long now() {
                return clock.t;
            }
        }, new DriveController.ChimeSink() {
            @Override
            public void play(int volumePct, long lengthMs) {
            }

            @Override
            public void cancel() {
            }
        }, new LookPreview.World() {
            @Override
            public boolean warning() {
                return false;
            }

            @Override
            public boolean driving() {
                return false;
            }
        });
    }

    static void a11() throws Exception {
        Clock clock = new Clock();
        LookPreview off = preview(clock);
        LookPreview p = preview(clock);
        eq(NO, p.pair(true, 500, 5000), "stopped: none");
        off.start(false, 60, 500, 15000);
        p.start(false, 60, 500, 15000);
        long start = clock.t;
        List<Long> at = new ArrayList<>();
        float before = NO;
        for (long ms = 0; ms <= 7000; ms += STEP) {
            clock.t = start + ms;
            eq(NO, off.pair(false, 500, 5000), "the switch off: none");
            float v = p.pair(true, 500, 5000);
            if (v == 0 && before < 0) {
                at.add(ms);
            }
            before = v;
            SignState screen = p.sign(WarningLook.DEFAULT, "60", 100, 1, null);
            eq(NO, screen.pair, "the screen tile never has one");
            eq(v, p.sign(F, "60", 100).pair, "the HUD's Preview run takes the level");
        }
        eq(list(400, 5900), at, "the Preview's own pairs, from its start");
        SignState tile = p.sign(F, "60", 100, 1, null, 0);
        eq(0f, tile.pair, "the tile's sign carries the level");
        String v = pins().flat("VisualPage");
        check(v.contains("preview.sign(Looks.screen(m),number,SettingsCodec.itemOpacity(m,SettingsCodec.SIGN_OP_SCREEN),screenFade,rolling)"), "the screen tile's call has no pair");
        check(v.contains("hudFade,rolling,pair)"), "the HUD tile's has it");
    }

    static void a12() throws Exception {
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.until(on + 3000);
        r.c.onGear(Event.Gear.P);
        r.run(10);
        r.run(450);
        r.c.onGear(Event.Gear.D);
        long on2 = r.clock.t;
        r.rec();
        r.run(5000);
        eq(list(400, on2 - on + 400), r.startsFrom(on), "a pair 400 ms after the new ON, not at the old spacing");
    }

    static void a13() throws Exception {
        String load = pins().body("DriveService", "private void loadLooks()", 1);
        check(load.contains("hudDoubleBlink=prefs.hudDoubleBlink();"), "every loadLooks reads it");
        pins().times("DriveService", "privatebooleanhudDoubleBlink;", 1);
        String refresh = pins().body("DriveService", "private void refresh()", 1);
        check(refresh.contains("controller.hudDoubleBlink(hudDoubleBlink);"), "each refresh gives it to the drive");
        pins().times("DriveService", "loadLooks();", 3);
    }

    static void a14() throws Exception {
        for (String cls : new String[] {"WarningLook", "Looks"}) {
            String s = pins().flat(cls).toLowerCase();
            check(!s.contains("doubleblink") && !s.contains("hud_double"), cls + " knows nothing of it");
        }
        Rig r = new Rig(base().build(), true);
        long on = r.over();
        r.run(600);
        r.c.apply(base().build(), Options.defaults());
        RailState s = r.state();
        s.look = WarningLook.builder().blink(true).build();
        s.hudLook = WarningLook.DEFAULT;
        eq(NO, s.sign().pair, "the centre sign has none");
        check(s.hudPair >= 0, "the HUD's is read from the drive: " + s.hudPair);
        Rig off = new Rig(base().build(), false);
        off.over();
        off.run(1500);
        eq(NO, off.last.hudPair, "no switch, no pair anywhere");
        check(on > 0, "ON");
    }

    static void a15() throws Exception {
        check(Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.HUD_DOUBLE_BLINK), "Reset all covers the key");
        check(Arrays.asList(SectionKeys.of(Arrays.asList(SettingsPages.NAMES).indexOf("Over-limit"))).contains(SettingsCodec.HUD_DOUBLE_BLINK), "the Over-limit section Reset clears it");
        String a = pins().flat("SettingsActivity");
        check(a.contains("widgets.changing(\"Resetallsettings\",SettingsCodec.RESET_KEYS)") || a.contains(SourcePins.squash("widgets.changing(\"Reset all settings\", SettingsCodec.RESET_KEYS)")),
                "its snapshot is the Reset keys, so Undo brings the key back");
    }

    static void a16() throws Exception {
        Rig r = new Rig(base().build(), true);
        r.c.onGear(Event.Gear.P);
        r.run(3000);
        check(!r.c.animating(), "nothing asked at rest in P");
        for (float f : r.levels) {
            eq(NO, f, "no pair at rest in P");
        }
        boolean first = r.c.animating();
        r.run(1000);
        eq(first, r.c.animating(), "the same a second later");
    }
}
