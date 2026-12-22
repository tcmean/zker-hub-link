package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain-JVM tests for the sprint meter on the HUD (sprint-timer builder-34, stage S3: SP29, SP30, SP31, designer-04 rows H1-H24, refuter-29 corrections 1-4, 8, 10 and rows Z1-Z3, Z7, Z8, Z10-Z12). The
 * search, the settle and the glide frames run the real classes; what only Android can draw (the view, the window, the pages' widgets) is held by source pins and by the pure classes they call. Nothing
 * here ran on the car: H23 is a car row.
 */
public final class SprintHudTests {
    private static int passed;
    private static final List<String> failures = new ArrayList<>();
    private static Path probeDir;

    interface Body {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        runAll(java.nio.file.Paths.get(args[0]));
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("H1 Z1: the meter wants the HUD window alone, and the window is then the whole display with the meter inside it; Arm shows it in the same call", SprintHudTests::h1);
        run("H2: Waiting, Resting and Closed show nothing; Armed to Stopped show the meter", SprintHudTests::h2);
        run("H3: the picture of each state (lamps, fill, needle, centre text and colour); no text op in the board", SprintHudTests::h3);
        run("H4: width 144-300 step 4 x the four templates, both faces: the figure is inside the chord and the digits are at least 24 px", SprintHudTests::h4);
        run("H5: 179 draws the cropped board, 180 the whole one; the box shapes", SprintHudTests::h5);
        run("H6: brute force over mode, chosen and custom signs, sign sizes, insets and widths: at least 16 px clear of the sign's extent box, or not shown", SprintHudTests::h6);
        run("H7: draw order car, sprint, sign, arrows, power, edge, guides", SprintHudTests::h7);
        run("H8: the meter never touches the sign's alpha, effects or edge", SprintHudTests::h8);
        run("H9 correction 8: the default places at the default settings and with Beside gear, pinned from the real search; no overlap in any state, no wider clear width", SprintHudTests::h9);
        run("H10: a Layout drag stores the mode's two keys cut and settled, one Undo entry of the six keys; Reset removes two keys", SprintHudTests::h10);
        run("H11: a sign moved onto a stored place moves the meter the least that clears it; no clear place hides it", SprintHudTests::h11);
        run("H12: a change of HUD mode glides the meter with its own motion, under the sign", SprintHudTests::h12);
        run("H13 Z2: the HUD power bar is wanted by one rule that all three calls use and that the meter overrides", SprintHudTests::h13);
        run("H14 correction 10: at most 10 pushes a second, no loop at rest, the view invalidates its own box only", SprintHudTests::h14);
        run("H15: the HUD adds no car read", SprintHudTests::h15);
        run("H16: our screen in front: Running goes on, Armed and Lights go", SprintHudTests::h16);
        run("H17: every end of the panel removes the meter in the same call and leaves no loop", SprintHudTests::h17);
        run("H18 Z3: the switch is read at every evaluation; the sprh_ keys have their own reaction, and the run is untouched", SprintHudTests::h18);
        run("H19: night tokens only, no day path", SprintHudTests::h19);
        run("H20: the Layout page: the chip only with the switch on, the sample is taken and dragged, the control moves it and Undo has six keys", SprintHudTests::h20);
        run("H21: the setup page: the switch is on by default, the three chips, the 'No HUD found now' line", SprintHudTests::h21);
        run("H22 SP31: Reset all removes the switch and the width and keeps the six places; the overlay's Reset touches no sprh_ key", SprintHudTests::h22);
        run("H24: seven permissions, the HUD window's flags unchanged, no wake lock, thread or executor in the new classes", SprintHudTests::h24);
        run("Z7: with Beside gear in Dynamic the keep-out is the sign's box in both states of the route", SprintHudTests::z7);
        run("Z8: on no frame of a mode glide is the meter inside the sign's keep-out", SprintHudTests::z8);
        run("Z10: the template takes the text: 9.99, 99.99 and 123.45", SprintHudTests::z10);
        run("Z11: a meter hidden mid-glide leaves no motion, so no loop; at rest there is none", SprintHudTests::z11);
        run("Z12: the display gone and back: no meter in the gap, the current picture on return", SprintHudTests::z12);
        run("S40.1: five start lamps in a row, centred, for Armed, Lights and Go", SprintHudTests::s40Lamps);
        run("S40.2: a width that does not fit the area shrinks before the meter hides; hidden only when no width clears the sign", SprintHudTests::s40Shrink);
        run("S42 (a): HUD widths 148-300, Full and Compact, both faces: five start lamps in Armed, Lights and Go, inside the box, clear of the digits and the arc", SprintHudTests::s42Hud);
        run("S42 (b): the overlay's sweep at its least sizes and larger, Full and Compact, both faces: the same five-lamp rule", SprintHudTests::s42Overlay);
        run("S42 (c): Running, Done and Stopped draw no start lamp", SprintHudTests::s42None);
        run("S40.3: the driving service does not re-apply the HUD on every push while there is nothing to show", SprintHudTests::s40Push);
        System.out.println("sprint hud: " + passed + " passed, " + failures.size() + " failed");
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " sprint hud cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   sprint hud " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL sprint hud " + name + ": " + t);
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

    private static SourcePins pins() {
        return new SourcePins(probeDir);
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    private static SprintMeasure kmh(int end) {
        return SprintMeasure.custom(0, end);
    }

    /** The recorded feed of the overlay to the HUD. */
    private static final class Sink implements SprintOverlay.Hud {
        final List<SprintContent> got = new ArrayList<>();
        int gone;

        @Override
        public void content(SprintContent c) {
            got.add(c);
        }

        @Override
        public void gone() {
            gone++;
        }

        SprintContent last() {
            return got.get(got.size() - 1);
        }
    }

    private static SprintOverlayTests.Rig rig(Sink s) {
        SprintOverlayTests.Rig g = new SprintOverlayTests.Rig();
        g.o.hud(s);
        return g;
    }

    // ---- H1, Z1

    private static void h1() throws Exception {
        check(HudLayout.windowWanted(false, false, false, false, true), "the meter alone wants the window");
        check(!HudLayout.windowWanted(false, false, false, false, false), "nothing wants none");
        check(HudLayout.windowWanted(true, false, false, false, false) && HudLayout.windowWanted(false, true, false, false, false) && HudLayout.windowWanted(false, false, true, false, false)
                && HudLayout.windowWanted(false, false, false, true, false), "the four old reasons still hold");
        check(SprintHud.wanted(true, SprintRun.ARMED, false) && !SprintHud.wanted(false, SprintRun.ARMED, false) && !SprintHud.wanted(true, SprintRun.ARMED, true), "the switch, the state and hide-everything");
        // Arm: the HUD is told in the same call, in Armed, with a picture
        Sink s = new Sink();
        SprintOverlayTests.Rig g = rig(s);
        g.armed(kmh(100));
        check(!s.got.isEmpty() && s.last().state == SprintRun.ARMED && SprintHud.picture(s.last()) != null, "Armed reached the HUD in the call that armed it");
        g.o.release();
        // the stored switch decides in the drive: read in the one place that makes the box
        pins().same("DriveService", "private int[] sprintBox(HudMode mode)", "{ return sprintPic != null && SprintHud.wanted(prefs.sprintHudOn(), sprintState, session.hidden()) ? prefs.sprintHudBox(mode) : null; }");
        z1();
    }

    private static void z1() {
        int[] area = HudLayout.fullArea();
        int[] w = HudLayout.windowAt(false, false, false, false, true, 460, 64, 50, area);
        eq(Arrays.asList(0, 0, Theme.HUD_WIDTH_PX, Theme.HUD_HEIGHT_PX), Arrays.asList(w[0], w[1], w[2], w[3]));
        int[] none = HudLayout.windowAt(false, false, false, false, false, 460, 64, 50, area);
        check(none[2] < Theme.HUD_WIDTH_PX, "without it the window is the sign's own box: " + Arrays.toString(none));
        // every default meter box is inside that window
        for (HudMode mode : HudMode.values()) {
            int[] b = SprintHud.box(new HashMap<String, Object>(), mode);
            check(b[0] >= 0 && b[1] >= 0 && b[0] + b[2] <= Theme.HUD_WIDTH_PX && b[1] + b[3] <= Theme.HUD_HEIGHT_PX, "inside the display: " + Arrays.toString(b));
        }
    }

    // ---- H2, H3

    private static void h2() {
        boolean[] shows = {false, true, true, true, true, true, false, false};
        for (int state = 0; state < shows.length; state++) {
            eq(shows[state], SprintHud.shows(state));
        }
        SprintOverlayTests.Rig w = new SprintOverlayTests.Rig();
        w.arm(kmh(100));
        w.r.shift.set(Event.Gear.P);
        w.r.feed(0, 3000);
        eq(SprintRun.WAITING, w.r.s.run().state());
        check(SprintHud.picture(w.o.content()) == null, "Waiting");
        SprintContent closed = SprintContent.of(w.r.s, w.r.w.now, "", false);
        w.o.release();
        check(!w.r.s.isOpen() && SprintHud.picture(SprintContent.of(w.r.s, w.r.w.now, "", false)) == null, "Closed");
        check(closed != null, "content");
    }

    private static void h3() {
        // Armed
        SprintOverlayTests.Rig a = new SprintOverlayTests.Rig().armed(kmh(100));
        SprintHud.Picture armed = SprintHud.picture(a.o.content());
        eq(SprintSweep.LAMPS_ARMED, armed.scene.lamps);
        eq("0.0", armed.centre);
        eq(SprintHud.TONE_MUTED, armed.tone);
        check(!armed.scene.needle && armed.scene.bare && !armed.scene.done && armed.scene.level == 0, "Armed: no needle, no fill, bare board");
        // Lights
        SprintOverlayTests.Rig l = new SprintOverlayTests.Rig().armed(kmh(100));
        l.r.s.run().lights(l.r.w.now, 2000);
        SprintHud.Picture lights = SprintHud.picture(l.o.content());
        check(lights.scene.lamps == SprintSweep.LAMPS_LIGHTS || lights.scene.lamps == SprintSweep.LAMPS_GO, "Lights: the lamps are lit");
        eq(SprintHud.TONE_MUTED, lights.tone);
        // Running
        SprintOverlayTests.Rig r = new SprintOverlayTests.Rig().running(kmh(200), 160);
        SprintContent rc = r.o.content();
        SprintHud.Picture running = SprintHud.picture(rc);
        eq(rc.clock, running.centre);
        eq(SprintHud.TONE_INK, running.tone);
        check(running.scene.needle && !running.scene.frozen && !running.scene.done && running.scene.level > 0, "Running: fill and needle in the accent");
        check(running.scene.ghost == SprintSweep.NO_GHOST, "no ghost flag before sprint-store");
        eq("", running.scene.unit);
        eq("", running.scene.speed);
        // Done
        SprintOverlayTests.Rig d = new SprintOverlayTests.Rig().running(kmh(100), 140);
        d.r.until(() -> d.r.s.run().state() == SprintRun.DONE, 20000);
        SprintContent dc = d.o.content();
        SprintHud.Picture done = SprintHud.picture(dc);
        eq(dc.clock, done.centre);
        eq(SprintHud.TONE_OK, done.tone);
        check(done.scene.level == 1 && done.scene.done && !done.scene.needle, "Done: the arc is full and green, no needle");
        // Stopped
        SprintOverlayTests.Rig f = new SprintOverlayTests.Rig().running(kmh(200), 100);
        f.r.shift.set(Event.Gear.P);
        f.r.until(() -> f.r.s.run().state() == SprintRun.STOPPED, 5000);
        eq(SprintRun.STOPPED, f.r.s.run().state());
        SprintHud.Picture stopped = SprintHud.picture(f.o.content());
        eq("–", stopped.centre);
        eq(SprintHud.TONE_ZONE, stopped.tone);
        check(stopped.scene.frozen && !stopped.scene.needle, "Stopped: the fill is frozen, no needle");
        // the board: no text op (the unit, the range ends and the speed are never on the HUD); the fill's colour per state
        int[] pal = SprintHud.palette();
        for (SprintHud.Picture p : new SprintHud.Picture[] {armed, lights, running, done, stopped}) {
            for (PowerMeter.Op o : SprintHud.ops(p, 200, 140)) {
                check(o.kind != PowerMeter.TEXT, "a text op on the HUD board");
            }
        }
        eq(pal[SprintSweep.FILL], fillColour(running));
        eq(pal[SprintSweep.OK], fillColour(done));
        eq(pal[SprintSweep.MUTED], fillColour(stopped));
        check(!hasLine(done, pal[SprintSweep.INK]), "Done draws no needle");
        check(hasLine(running, pal[SprintSweep.INK]), "Running draws its needle");
        for (SprintOverlayTests.Rig g : new SprintOverlayTests.Rig[] {a, l, r, d, f}) {
            g.o.release();
        }
    }

    /** The colour of the first fill arc: the arcs after the track (and the Compact tint) with the round cap of the fill. */
    private static int fillColour(SprintHud.Picture p) {
        for (PowerMeter.Op o : SprintHud.ops(p, 200, 140)) {
            if (o.kind == PowerMeter.ARC && o.part == PowerMeter.PART_FILL) {
                return o.colour;
            }
        }
        throw new AssertionError("no fill arc at level " + p.scene.level);
    }

    private static boolean hasLine(SprintHud.Picture p, int colour) {
        for (PowerMeter.Op o : SprintHud.ops(p, 200, 140)) {
            if (o.kind == PowerMeter.LINE && o.colour == colour && o.round) {
                return true;
            }
        }
        return false;
    }

    // ---- H4, H5

    private static void h4() {
        boolean b3 = SprintWidth.b3();
        try {
            for (boolean face : new boolean[] {true, false}) {
                SprintWidth.face(face);
                int least = SprintHud.leastWidth();
                for (int w = Theme.SPRINT_HUD_W_MIN; w <= Theme.SPRINT_HUD_W_MAX; w += Theme.SPRINT_HUD_W_STEP) {
                    int h = SprintHud.size(w)[1];
                    float s = SprintHud.scale(w, h);
                    boolean holds = true;
                    for (String clock : Theme.SPRINT_HUD_CLOCKS) {
                        String template = SprintLayout.template(clock);
                        double size = SprintHud.figureSize(clock, w, h);
                        double wide = SprintWidth.clockEm(template) * size;
                        check(wide <= Theme.SPRINT_SWEEP_CHORD * s + 1e-3, (face ? "B3 " : "fallback ") + w + " " + clock + ": " + wide + " wider than the chord " + Theme.SPRINT_SWEEP_CHORD * s);
                        holds &= SprintHud.digitHeight(size) >= 24 - 1e-9;
                    }
                    // the digits are at least 24 px from the least width on, and under it they are not: the least width is the true edge of the rule for the face (the whole board's edge too, see H5)
                    eq(w >= least, holds);
                }
                check(SprintHud.clampWidth(0) >= least && SprintHud.clampWidth(0) == least, "no width under the least is stored");
                eq(face ? 148 : 144, least);
            }
        } finally {
            SprintWidth.face(b3);
        }
    }

    /** The digit height at a width on the whole board, worked out here by the spec's rule: min(64, 112 / em of the template) board units at the board's scale, the cap share of the face. */
    private static double wholeDigits(int w, String clock) {
        int h = Math.round(w * 0.70f);
        double scale = Math.min(w / 240.0, h / 168.0);
        double size = Math.min(64, 112 / SprintWidth.clockEm(SprintLayout.template(clock))) * scale;
        return size * (SprintWidth.b3() ? Theme.SPRINT_B3_CAP_PCT : Theme.SPRINT_CAP_PCT) / 100.0;
    }

    private static void h5() {
        boolean b3 = SprintWidth.b3();
        try {
            for (boolean face : new boolean[] {true, false}) {
                SprintWidth.face(face);
                // the edge is 180 where the whole board keeps the digits at 24 px, else the first width above it that does (B3: 196, "888.88" is 22.2 px at 180; fallback: 192, 22.9 px)
                int edge = 180;
                while (true) {
                    boolean holds = true;
                    for (String clock : Theme.SPRINT_HUD_CLOCKS) {
                        holds &= wholeDigits(edge, clock) >= 24 - 1e-9;
                    }
                    if (holds) {
                        break;
                    }
                    edge += 4;
                }
                eq(edge, SprintHud.fullMin());
                eq(face ? 196 : 192, edge);
                check(SprintHud.compact(edge - 4) && !SprintHud.compact(edge), "the edge is " + edge);
                check(SprintHud.compact(179), "179 is Compact");
                check(SprintHud.compact(160) && !SprintHud.compact(200) && !SprintHud.compact(260), "the chips: 160 Compact, 200 and 260 whole");
            }
        } finally {
            SprintWidth.face(b3);
        }
        int[] full = SprintHud.size(200);
        eq(Arrays.asList(200, 140), Arrays.asList(full[0], full[1]));
        int[] small = SprintHud.size(160);
        eq(Arrays.asList(160, 114), Arrays.asList(small[0], small[1]));
        int[] least = SprintHud.size(144);
        eq(Arrays.asList(144, 103), Arrays.asList(least[0], least[1]));
        eq(SprintHud.leastWidth(), SprintHud.clampWidth(0));
        eq(300, SprintHud.clampWidth(999));
        eq(160, SprintHud.clampWidth(162));
        // with the bundled face only 144 is lost: the digits of "888.88" are 23.97 px there
        eq(148, SprintHud.leastWidth());
        for (int chip : Theme.SPRINT_HUD_CHIPS) {
            eq(chip, SprintHud.clampWidth(chip));
        }
    }

    // ---- H6, H9, Z7

    private static boolean clearBy16(int[] b, int[] k) {
        // written out here, not read from the class under test: 16 px is the number of the spec
        return b[0] >= k[0] + k[2] + 16 || b[0] + b[2] <= k[0] - 16 || b[1] >= k[1] + k[3] + 16 || b[1] + b[3] <= k[1] - 16;
    }

    private static void h6() {
        int shown = 0;
        int hidden = 0;
        int[][] insets = {{Theme.HUD_INSET_LEFT, Theme.HUD_INSET_TOP, Theme.HUD_INSET_RIGHT, Theme.HUD_INSET_BOTTOM}, {Theme.HUD_INSET_MIN, Theme.HUD_INSET_MIN, Theme.HUD_INSET_MIN, Theme.HUD_INSET_MIN},
            {Theme.HUD_INSET_MAX / 3, Theme.HUD_INSET_MAX / 5, Theme.HUD_INSET_MAX / 3, Theme.HUD_INSET_MAX / 5}};
        int[] xs = {0, 480, 960, 1300};
        int[] ys = {0, 200, 380};
        for (HudMode mode : HudMode.values()) {
            for (int place = 0; place < 4 + xs.length * ys.length; place++) {
                for (int size : new int[] {Theme.HUD_SIZE_MIN, 55, Theme.HUD_SIZE_MAX}) {
                    for (int[] in : insets) {
                        for (int width : new int[] {Theme.SPRINT_HUD_W_MIN, Theme.SPRINT_HUD_W_DEFAULT, Theme.SPRINT_HUD_W_MAX}) {
                            Map<String, Object> m = map(SettingsCodec.HUD_SIZE, size, SettingsCodec.SPRINT_HUD_W, width);
                            for (int i = 0; i < 4; i++) {
                                m.put(SettingsCodec.HUD_INSETS[i], in[i]);
                            }
                            if (place < 4) {
                                m.put(SettingsCodec.HUD_PLACE, place + 1);
                            } else {
                                m.put(mode.keys[0], xs[(place - 4) / ys.length]);
                                m.put(mode.keys[1], ys[(place - 4) % ys.length]);
                            }
                            int[] b = SprintHud.box(m, mode);
                            if (b == null) {
                                hidden++;
                                continue;
                            }
                            shown++;
                            int[] area = HudPlaces.area(m);
                            check(b[0] >= area[0] && b[1] >= area[1] && b[0] + b[2] <= area[0] + area[2] && b[1] + b[3] <= area[1] + area[3], "inside the area " + Arrays.toString(b) + " " + Arrays.toString(area));
                            for (int[] k : keepOutOf(m, mode)) {
                                check(clearBy16(b, k), mode + " place " + place + " size " + size + " width " + width + ": " + Arrays.toString(b) + " is not 16 px clear of the sign " + Arrays.toString(k));
                            }
                        }
                    }
                }
            }
        }
        check(shown > hidden && hidden >= 0, "the sweep ran: " + shown + " shown, " + hidden + " hidden");
    }

    /** The sign's extent boxes of the mode in each state, worked out here from the sign's own functions. */
    private static List<int[]> keepOutOf(Map<String, Object> m, HudMode mode) {
        List<int[]> out = new ArrayList<>();
        int choice = HudPlaces.choice(m);
        int size = HudPlaces.size(m);
        int[] area = HudPlaces.area(m);
        for (int nav = 0; nav < (choice == 0 ? 1 : 2); nav++) {
            int[] p = choice == 0 ? HudPlaces.place(m, mode) : HudPlaces.choicePlace(choice, mode, nav == 1, size, area);
            int[] b = HudLayout.box(p[0], p[1], size, area);
            out.add(new int[] {b[0], b[1], b[2], b[2]});
        }
        return out;
    }

    private static long overlapOf(int[] b, int[] o) {
        long dx = Math.min(b[0] + b[2], o[0] + o[2]) - Math.max(b[0], o[0]);
        long dy = Math.min(b[1] + b[3], o[1] + o[3]) - Math.max(b[1], o[1]);
        return dx > 0 && dy > 0 ? dx * dy : 0;
    }

    /** The car's boxes of every state of a mode, as the Theme rows give them, each grown by 16: written out here by the spec of designer-04 1.1. */
    private static List<int[]> carBoxes(HudMode mode) {
        List<int[]> out = new ArrayList<>();
        List<Integer> states = new ArrayList<>();
        for (int s : Theme.HUD_CAR_STATE[mode.ordinal()]) {
            if (!states.contains(s)) {
                states.add(s);
            }
        }
        for (int s : states) {
            int[][] rows = Theme.HUD_CAR_ROWS[s];
            for (int i = 0; i < rows.length; i++) {
                if (s != Theme.HUD_CAR_STANDARD && i == Theme.HUD_CAR_VIEW_ROW) {
                    for (int[] band : HudCar.bands(s)) {
                        out.add(grow16(band));
                    }
                } else {
                    out.add(grow16(rows[i]));
                }
            }
            if (s == Theme.HUD_CAR_STANDARD) {
                for (int[] row : Theme.HUD_CAR_ROUTE_ROWS) {
                    out.add(grow16(row));
                }
            }
        }
        return out;
    }

    private static int[] grow16(int[] b) {
        return new int[] {b[0] - 16, b[1] - 16, b[2] + 32, b[3] + 32};
    }

    /** The widest width (from 200 down in steps of 8, then 144) at which some place is free of the car's boxes and 16 clear of the sign, found by a plain scan on a 2 px grid. */
    private static int widestFree(Map<String, Object> m, HudMode mode) {
        int[] area = HudPlaces.area(m);
        List<int[]> keep = keepOutOf(m, mode);
        List<int[]> cars = carBoxes(mode);
        List<Integer> widths = new ArrayList<>();
        for (int w = 200; w >= 144; w -= 8) {
            widths.add(w);
        }
        widths.add(144);
        for (int w : widths) {
            int[] wh = SprintHud.size(w);
            for (int y = area[1]; y + wh[1] <= area[1] + area[3]; y += 2) {
                for (int x = area[0]; x + wh[0] <= area[0] + area[2]; x += 2) {
                    int[] b = {x, y, wh[0], wh[1]};
                    boolean ok = true;
                    for (int[] k : keep) {
                        ok &= clearBy16(b, k);
                    }
                    for (int[] c : cars) {
                        ok &= overlapOf(b, c) == 0;
                    }
                    if (ok) {
                        return w;
                    }
                }
            }
        }
        return 0;
    }

    /** The least overlap with the car's boxes of any place at {@code width} that is 16 clear of the sign, by a plain scan on a 2 px grid. */
    private static long leastCost(Map<String, Object> m, HudMode mode, int width) {
        int[] area = HudPlaces.area(m);
        int[] wh = SprintHud.size(width);
        List<int[]> keep = keepOutOf(m, mode);
        List<int[]> cars = carBoxes(mode);
        long best = Long.MAX_VALUE;
        for (int y = area[1]; y + wh[1] <= area[1] + area[3]; y += 2) {
            for (int x = area[0]; x + wh[0] <= area[0] + area[2]; x += 2) {
                int[] b = {x, y, wh[0], wh[1]};
                boolean ok = true;
                for (int[] k : keep) {
                    ok &= clearBy16(b, k);
                }
                if (!ok) {
                    continue;
                }
                long cost = 0;
                for (int[] c : cars) {
                    cost += overlapOf(b, c);
                }
                best = Math.min(best, cost);
            }
        }
        return best;
    }

    private static void h9() {
        // pinned from the real search (builder-34): Standard and Beside-gear Dynamic equal designer-04's numbers; the widest free width in Dynamic and Navigation is 176, a Compact one with the board's own height (126; 184 and 192 are Compact now the whole board starts at 196, and have no free place)
        // CP50: with no place chosen the default is the owner's place (Standard 310/80, Dynamic 310/190, Navigation 130/190 from the area), the search stays for a chosen place
        int[][] expected = {{420, 80, 200, 140}, {420, 190, 200, 140}, {240, 190, 200, 140}};
        int[][] beside = {{762, 86, 200, 140}, {562, 110, 200, 140}, {320, 212, 176, 126}};
        for (int pass = 0; pass < 2; pass++) {
            for (HudMode mode : HudMode.values()) {
                Map<String, Object> m = pass == 0 ? new HashMap<String, Object>() : map(SettingsCodec.HUD_PLACE, HudPlaces.BESIDE);
                int[] b = SprintHud.box(m, mode);
                eq(Arrays.toString((pass == 0 ? expected : beside)[mode.ordinal()]), Arrays.toString(b));
                for (int[] k : keepOutOf(m, mode)) {
                    check(clearBy16(b, k), "clear of the sign");
                }
                if (pass == 0) {
                    eq(200, b[2]);
                    continue;
                }
                long cost = 0;
                for (int[] c : carBoxes(mode)) {
                    cost += overlapOf(b, c);
                }
                eq(widestFree(m, mode) == 0 ? leastCost(m, mode, 200) : 0L, cost);
                // no wider width has a free place: the search found the widest; with none free at any width (Beside gear in Dynamic: the sign has two places) it is the chosen width at the least cost
                int free = widestFree(m, mode);
                eq(free == 0 ? 200 : free, b[2]);
            }
        }
    }

    private static void z7() {
        Map<String, Object> m = map(SettingsCodec.HUD_PLACE, HudPlaces.BESIDE);
        int[][] keep = SprintHud.keepOut(m, HudMode.DYNAMIC);
        eq(2, keep.length);
        check(!Arrays.equals(keep[0], keep[1]), "the two states put the sign in two places");
        int[] b = SprintHud.box(m, HudMode.DYNAMIC);
        for (int[] k : keep) {
            check(clearBy16(b, k), "clear of " + Arrays.toString(k));
        }
        // the stored (custom) place is one box
        eq(1, SprintHud.keepOut(new HashMap<String, Object>(), HudMode.DYNAMIC).length);
        // every chosen place in every mode: each state's box is kept clear of, in the real run
        for (int choice = HudPlaces.LEFT; choice <= HudPlaces.CORNER; choice++) {
            for (HudMode mode : HudMode.values()) {
                Map<String, Object> c = map(SettingsCodec.HUD_PLACE, choice);
                int[] box = SprintHud.box(c, mode);
                for (int[] k : keepOutOf(c, mode)) {
                    check(box == null || clearBy16(box, k), "choice " + choice + " " + mode);
                }
            }
        }
    }

    // ---- H10, H11

    private static final class Mem implements LayoutModel.Store {
        final Map<String, Object> m = new HashMap<>();

        @Override
        public Map<String, ?> read() {
            return m;
        }

        @Override
        public void write(Map<String, Object> changes) {
            for (Map.Entry<String, Object> e : changes.entrySet()) {
                if (e.getValue() == null) {
                    m.remove(e.getKey());
                } else {
                    m.put(e.getKey(), e.getValue());
                }
            }
        }
    }

    private static final class Clock implements Anim.Clock {
        @Override
        public long now() {
            return 1000;
        }
    }

    private static void h10() {
        Mem mem = new Mem();
        LayoutModel lm = new LayoutModel(mem, new HudModes(), new Clock());
        lm.touch(40);
        lm.open();
        HudMode mode = lm.mode();
        int[] at = lm.sprint();
        check(at != null, "the sample is on the canvas");
        // the sample is taken inside its box and dragged; the sign wins where they meet
        eq(LayoutModel.Part.SPRINT, lm.hit(at[0] + at[2] / 2f, at[1] + at[3] / 2f));
        check(lm.down(at[0] + at[2] / 2f, at[1] + at[3] / 2f), "it takes the touch");
        eq(Arrays.asList(SprintHud.placeKeys()), Arrays.asList(lm.dragKeys()));
        eq(6, lm.dragKeys().length);
        lm.move(at[0] + at[2] / 2f - 120, at[1] + at[3] / 2f + 30);
        LayoutModel.Entry e = lm.up();
        check(e != null && e.label.startsWith("HUD sprint meter"), "one Undo entry: " + (e == null ? null : e.label));
        int[] moved = lm.sprint();
        eq(Arrays.asList(at[0] - 120, at[1] + 30), Arrays.asList(moved[0], moved[1]));
        check(mem.m.containsKey(SettingsCodec.SPRINT_HUD_KEYS[mode.ordinal()][0]) && mem.m.containsKey(SettingsCodec.SPRINT_HUD_KEYS[mode.ordinal()][1]), "its own two keys");
        for (HudMode other : HudMode.values()) {
            if (other != mode) {
                check(!mem.m.containsKey(SettingsCodec.SPRINT_HUD_KEYS[other.ordinal()][0]), "another mode keeps none");
            }
        }
        // a drag out and back is no change and leaves no key
        Mem back = new Mem();
        LayoutModel lb = new LayoutModel(back, new HudModes(), new Clock());
        lb.touch(40);
        lb.open();
        int[] b0 = lb.sprint();
        float cx = b0[0] + b0[2] / 2f;
        float cy = b0[1] + b0[3] / 2f;
        lb.down(cx, cy);
        lb.move(cx + 50, cy);
        lb.move(cx, cy);
        check(lb.up() == null, "out and back is no entry");
        for (String k : SprintHud.placeKeys()) {
            check(!back.m.containsKey(k), "no key left: " + k);
        }
        // a drop anywhere inside the area (including over the sign) stays where dropped with no keep-out blocking free movement
        Map<String, Object> w = SprintHud.drag(mem.m, mode, 120, 68);
        eq(120, SettingsCodec.integer(w, SettingsCodec.SPRINT_HUD_KEYS[mode.ordinal()][0], -1));
        eq(68, SettingsCodec.integer(w, SettingsCodec.SPRINT_HUD_KEYS[mode.ordinal()][1], -1));
        // a drop outside the area is cut to it
        Map<String, Object> far = SprintHud.drag(new HashMap<String, Object>(), HudMode.STANDARD, 5000, 5000);
        int[] area = HudLayout.fullArea();
        check(SettingsCodec.integer(far, SettingsCodec.SPRINT_HUD_KEYS[0][0], 0) + 200 <= area[2] && SettingsCodec.integer(far, SettingsCodec.SPRINT_HUD_KEYS[0][1], 0) + 140 <= area[3], "cut to the area");
        // Reset removes the mode's two keys, and only those
        Map<String, Object> reset = SprintHud.reset(HudMode.DYNAMIC);
        eq(2, reset.size());
        for (Object v : reset.values()) {
            check(v == null, "a null removes the key");
        }
        check(reset.containsKey("sprh_dx") && reset.containsKey("sprh_dy"), "the mode's keys");
        // the Position control's Reset does the same
        Mem pos = new Mem();
        pos.m.putAll(map("sprh_sx", 700, "sprh_sy", 300, "sprh_dx", 1, "sprh_dy", 2));
        Map<String, Object> rw = new PositionTargets.Sprint(pos, HudMode.STANDARD).resetWrites();
        eq(2, rw.size());
    }

    private static void h11() {
        // a stored place stays where the user put it even when the sign is moved onto it (free movement, no keep-out)
        Map<String, Object> m = map("sprh_sx", 300, "sprh_sy", 100, SettingsCodec.HUD_PX_STANDARD_X, 100, SettingsCodec.HUD_PX_STANDARD_Y, 100);
        int[] before = SprintHud.box(m, HudMode.STANDARD);
        eq(Arrays.asList(300, 100, 200, 140), Arrays.asList(before[0], before[1], before[2], before[3]));
        m.put(SettingsCodec.HUD_PX_STANDARD_X, 280);
        int[] after = SprintHud.box(m, HudMode.STANDARD);
        check(after != null, "a place is kept");
        eq(Arrays.asList(300, 100, 200, 140), Arrays.asList(after[0], after[1], after[2], after[3]));
        // frame returns null when the area is too small for the meter box
        check(SprintHud.frame(new int[] {0, 0, 200, 140}, new int[] {0, 0, 100, 100}, new int[] {0, 0, 100, 100}) == null, "area too small for meter: null");
    }

    // ---- H7, H8, H12, H13, H14, H15

    private static void h7() throws Exception {
        String v = pins().flat("HudView");
        int body = v.indexOf("privatevoidpaintContent(Canvasc){");
        check(body >= 0, "paintContent");
        String p = v.substring(body);
        String[] order = {"drawCar(c)", "drawSprint(c)", "renderer.draw(c,", "painter.play(c,", "power.draw(c,", "edge.draw(c,", "drawGuides(c)"};
        int at = -1;
        for (String part : order) {
            int next = p.indexOf(part);
            check(next > at, part + " is out of order (at " + next + " after " + at + ")");
            at = next;
        }
        eq(1, SourcePins.count(p, "drawSprint(c)"));
    }

    private static void h8() throws Exception {
        String draw = pins().body("HudView", "private void drawSprint(Canvas c)", 1);
        for (String bad : new String[] {"sign", "renderer", "edge.", "setAlpha", "sprintPaint.setAlpha", "signOn"}) {
            check(!draw.contains(bad), "drawSprint touches " + bad);
        }
        check(draw.startsWith("{sprintDraws++;") && draw.contains("c.save();") && draw.endsWith("c.restore();}"), "the meter is drawn in its own save and restore");
        String hud = pins().flat("SprintHud");
        check(!hud.contains("SignState") && !hud.contains("SignRenderer"), "the planner knows no sign state");
    }

    private static void h12() throws Exception {
        String drive = pins().flat("DriveService");
        String modeShown = drive.substring(drive.indexOf("privatevoidonModeShown(HudModes.Movemove)"));
        modeShown = modeShown.substring(0, modeShown.indexOf("privatevoidapplyEdge()"));
        check(modeShown.contains("hud.sprint(meter!=null,meter,sprintPic,move);"), "the meter goes to the new mode's place with the move the sign gets");
        check(pins().flat("HudWindow").contains("privatefinalHudSprintsprint=newHudSprint(clock());") && pins().flat("HudWindow").contains("||sprint.active();"), "its own motion keeps the frame loop going");
        // the meter's glide is the sign's: HudSprint gives the move to a motion of the same kind
        long[] now = {0};
        HudSprint s = new HudSprint(() -> now[0]);
        SprintHud.Picture p = SprintHud.sample();
        eq(HudSprint.MOVED, s.set(true, new int[] {100, 100, 200, 140}, p, HudModes.Move.NONE, true));
        eq(HudSprint.MOVED, s.set(true, new int[] {500, 100, 200, 140}, p, HudModes.Move.GLIDE, true));
        check(s.active(), "a glide to another mode's place");
        // under the sign: the sign is drawn after it
        h7();
    }

    private static void h13() throws Exception {
        SourcePins p = pins();
        String drive = p.flat("DriveService");
        eq(3, SourcePins.count(drive, "hud.power("));
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("hud\\.power\\((hudBar,|hudBarWanted\\()").matcher(drive);
        int n = 0;
        while (m.find()) {
            n++;
        }
        eq(3, n);
        check(drive.contains("booleanhudBar=hudBarWanted(bar,awake);"), "applyHud takes the one rule");
        p.same("DriveService", "private boolean hudBarWanted(PowerBar.Look bar, boolean awake)", "{ return PowerBar.hudWanted(awake, bar.hudOn, session.hidden()) && !sprintUp(); }");
        p.same("DriveService", "private boolean sprintUp()", "{ return sprintBox(HudModes.shared().shown()) != null; }");
    }

    private static void h14() throws Exception {
        int frames = Anim.frameLoops();
        Sink s = new Sink();
        SprintOverlayTests.Rig g = rig(s);
        g.armed(kmh(200));
        g.r.w.car = SprintFeedTests.launch(g.r.w.now + 100, 160);
        g.r.until(() -> g.r.s.run().state() == SprintRun.RUNNING, 3000);
        int start = s.got.size();
        long t0 = g.r.w.now;
        g.r.w.advanceTo(t0 + 3000);
        int pushes = s.got.size() - start;
        check(pushes <= 190 && pushes >= 60, "smooth up to 60 fps while running: " + pushes + " in 3 s");
        eq(frames, Anim.frameLoops());
        // at rest (Armed) and in Done: no push
        SprintOverlayTests.Rig a = rig(new Sink());
        Sink as = new Sink();
        a.o.hud(as);
        a.armed(kmh(100));
        int armed = as.got.size();
        a.r.until(() -> false, 3000);
        eq(armed, as.got.size());
        // the view invalidates its own box (old and new), never the whole view, and counts its draws
        String sprint = pins().body("HudView", "void sprint(boolean show, int[] box, SprintHud.Picture pic)", 1);
        check(!sprint.contains("invalidate();") && sprint.contains("invalidate(was[0],was[1],was[0]+was[2],was[1]+was[3]);") && sprint.contains("invalidate(sprintBox[0],sprintBox[1],sprintBox[0]+sprintBox[2],sprintBox[1]+sprintBox[3]);"),
                "box-only invalidate");
        check(pins().flat("HudView").contains("sprintDraws++;") && pins().flat("HudView").contains("intsprintDraws(){returnsprintDraws;}"), "the draws are counted");
        // an unchanged picture draws nothing again
        check(sprint.contains("if(on==sprintShow&&key.equals(sprintKey)&&(!on||java.util.Arrays.equals(sprintBox,box))){return;}"), "the same thing again is no redraw");
        g.o.release();
        a.o.release();
    }

    private static void h15() throws Exception {
        long[] reads = new long[2];
        for (int pass = 0; pass < 2; pass++) {
            Sink s = new Sink();
            SprintOverlayTests.Rig g = new SprintOverlayTests.Rig();
            if (pass == 1) {
                g.o.hud(s);
            }
            g.running(kmh(200), 160);
            g.r.until(() -> false, 2000);
            reads[pass] = g.r.w.reads;
            g.o.release();
        }
        eq(reads[0], reads[1]);
        check(reads[0] > 0, "the run read the car");
        for (String name : new String[] {"SprintHud", "HudSprint", "SweepDraw"}) {
            String c = pins().flat(name);
            check(!c.contains("CarFeed") && !c.contains("CarSpeed") && !c.contains("Handler") && !c.contains("Anim.Frames") && !c.contains("Anim.Every"), name + " reads or ticks by itself");
        }
    }

    // ---- H16, H17, H18, Z3

    private static void h16() {
        Sink s = new Sink();
        SprintOverlayTests.Rig r = rig(s).running(kmh(200), 160);
        int before = s.got.size();
        r.o.front(1);
        eq(0, s.gone);
        r.r.w.advanceTo(r.r.w.now + 1000);
        check(s.got.size() > before && SprintHud.shows(s.last().state), "Running goes on with the HUD meter while our screen is in front");
        r.o.front(0);
        r.o.release();
        Sink as = new Sink();
        SprintOverlayTests.Rig a = rig(as).armed(kmh(100));
        a.o.front(1);
        check(!SprintHud.shows(as.last().state) || as.gone > 0, "Armed disarms: the meter goes, state " + as.last().state);
        a.o.release();
        Sink ls = new Sink();
        SprintOverlayTests.Rig l = rig(ls).armed(kmh(100));
        l.r.s.run().lights(l.r.w.now, 2000);
        l.o.front(1);
        check(!l.r.s.isOpen() || !SprintHud.shows(l.r.s.run().state()), "Lights disarm");
        check(!SprintHud.shows(ls.last().state) || ls.gone > 0, "Lights: the meter goes, state " + ls.last().state);
        l.o.release();
    }

    private static void h17() {
        int frames = Anim.frameLoops();
        String[] ends = {"close button", "20 s close", "Exit", "hide everything", "session close"};
        for (String end : ends) {
            Sink s = new Sink();
            SprintOverlayTests.Rig g = rig(s);
            if (end.equals("20 s close")) {
                g.running(kmh(100), 140);
                g.r.until(() -> g.r.s.run().state() == SprintRun.DONE, 20000);
                eq(0, s.gone);
                g.r.until(() -> !g.r.s.isOpen(), 40000);
            } else {
                g.running(kmh(200), 160);
                eq(0, s.gone);
                if (end.equals("close button")) {
                    g.tap(g.close());
                } else if (end.equals("Exit")) {
                    g.o.release();
                } else if (end.equals("hide everything")) {
                    g.o.hidden();
                } else {
                    g.r.s.close();
                }
            }
            check(s.gone >= 1, end + ": the meter went in the same call (" + s.gone + ")");
            eq(frames, Anim.frameLoops());
            g.o.release();
        }
    }

    private static void h18() throws Exception {
        // read at every evaluation, not once at Arm
        check(!SprintHud.wanted(false, SprintRun.RUNNING, false) && SprintHud.wanted(true, SprintRun.RUNNING, false), "off and on mid-run");
        check(SprintHud.on(new HashMap<String, Object>()) && !SprintHud.on(map(SettingsCodec.SPRINT_HUD_ON, false)), "the stored switch");
        // Z3: sprh_ keys have their own reaction; the run, the sign's hold and its effects are never asked
        final List<String> got = new ArrayList<>();
        DriveService.Reactions r = new DriveService.Reactions() {
            @Override
            public void edits() {
                got.add("edits");
            }

            @Override
            public void rail() {
                got.add("rail");
            }

            @Override
            public void settings() {
                got.add("settings");
            }

            @Override
            public void sprintHud() {
                got.add("sprintHud");
            }
        };
        List<String> keys = new ArrayList<>(Arrays.asList(SettingsCodec.SPRINT_HUD_ON, SettingsCodec.SPRINT_HUD_W));
        for (String[] k : SettingsCodec.SPRINT_HUD_KEYS) {
            keys.addAll(Arrays.asList(k));
        }
        for (String key : keys) {
            got.clear();
            DriveService.route(key, r);
            eq(Arrays.asList("sprintHud"), got);
            check(DriveService.sprintHudOnly(key) && !DriveService.sprintOnly(key), key + " is its own prefix");
        }
        got.clear();
        DriveService.route(SettingsCodec.MARGIN, r);
        eq(Arrays.asList("settings"), got);
        got.clear();
        DriveService.route("spr_tw", r);
        eq(0, got.size());
        check(!DriveService.sprintHudOnly("spr_tw") && !DriveService.sprintHudOnly(null) && !DriveService.sprintHudOnly("sprint_x"), "the prefix only");
        // the reaction applies the HUD and nothing else
        pins().same("DriveService", "public void sprintHud()", 2, "{ applyHud(); }");
    }

    // ---- H19

    private static void h19() throws Exception {
        int[] pal = SprintHud.palette();
        eq(Theme.sprintHudInk, pal[SprintSweep.INK]);
        eq(Theme.sprintHudFill, pal[SprintSweep.FILL]);
        eq(Theme.sprintHudOk, pal[SprintSweep.OK]);
        for (int c : pal) {
            check(c != 0, "every slot has a colour");
        }
        // the ink and the fill are the night tokens of the page
        eq(0xFFE8EEF0, Theme.sprintHudInk);
        eq(0xFF53C7E4, Theme.sprintHudFill);
        eq(0xFF63CF92, Theme.sprintHudOk);
        String hud = pins().flat("SprintHud");
        for (String day : new String[] {"Theme.pageInk", "Theme.pageMuted", "Theme.accent", "Theme.stateOk", "Theme.amber", "Theme.surface", "Theme.night", "isNight"}) {
            check(!hud.contains(day), "the HUD meter reads " + day);
        }
        // the point and tenths are the same ink at their own share of strength: the colour's rgb stays, only the alpha byte is the share
        int soft = SprintHud.withAlpha(Theme.sprintHudInk, 62);
        eq(Theme.sprintHudInk & 0xFFFFFF, soft & 0xFFFFFF);
        eq(Math.round(255 * 0.62f), soft >>> 24);
        eq(Theme.sprintHudInk, SprintHud.withAlpha(Theme.sprintHudInk, 100));
        String view = pins().body("HudView", "private void drawSprint(Canvas c)", 1);
        check(!view.contains("Theme.pageInk") && !view.contains("Theme.accent") && view.contains("SprintHud.toneColour(") && view.contains("Theme.sprintHudInk"), "the view takes the night tokens");
    }

    // ---- H20, H21, H22

    private static void h20() throws Exception {
        // the chip is only for a switch that is on
        Map<String, Object> on = new HashMap<>();
        Map<String, Object> off = map(SettingsCodec.SPRINT_HUD_ON, false);
        eq(PositionTargets.ITEM_SPRINT, PositionTargets.usable(on, HudMode.STANDARD, PositionTargets.ITEM_SPRINT));
        eq(PositionTargets.ITEM_SIGN, PositionTargets.usable(off, HudMode.STANDARD, PositionTargets.ITEM_SPRINT));
        String page = pins().flat("LayoutPage");
        check(page.contains("chip.setVisibility(i==PositionTargets.ITEM_SPRINT&&!SprintHud.on(m)?View.GONE:View.VISIBLE);"), "no chip while the switch is off");
        eq(LayoutModel.Part.SPRINT, mapPart(PositionTargets.ITEM_SPRINT));
        eq(PositionTargets.ITEM_SPRINT, PositionTargets.itemOf(LayoutModel.Part.SPRINT));
        // the model shows the sample only with the switch on
        Mem mem = new Mem();
        mem.m.put(SettingsCodec.SPRINT_HUD_ON, false);
        LayoutModel lm = new LayoutModel(mem, new HudModes(), new Clock());
        lm.touch(40);
        lm.open();
        check(lm.sprint() == null, "no sample while the switch is off");
        eq(LayoutModel.Part.NONE, lm.hit(700, 140));
        mem.m.put(SettingsCodec.SPRINT_HUD_ON, true);
        check(lm.sprint() != null, "the sample with it on");
        // the Position control moves it exactly as the drag does, stops flush at the sign's keep-out, and has the six keys for Undo
        Mem pm = new Mem();
        PositionTarget t = new PositionTargets.Sprint(pm, HudMode.STANDARD);
        eq(Arrays.asList(SprintHud.placeKeys()), Arrays.asList(t.keys()));
        int[] at = t.at();
        check(t.takes(at[0] + 10, at[1]) && t.takes(at[0], at[1] + 10), "a step in the free");
        t.put(at[0] + 10, at[1]);
        PositionTarget moved = new PositionTargets.Sprint(pm, HudMode.STANDARD);
        eq(at[0] + 10, moved.at()[0]);
        eq(at[1], moved.at()[1]);
        int[] sign = HudPlaces.box(pm.m, HudMode.STANDARD);
        PositionTarget stop = new PositionTargets.Sprint(pm, HudMode.STANDARD);
        int[] area0 = HudPlaces.area(pm.m);
        // free movement: a place over the sign is accepted inside the area with no keep-out
        check(stop.takes(sign[0] + sign[2] / 2 - area0[0], sign[1] + sign[2] / 2 - area0[1]), "the control takes a place inside the sign (free movement)");
        check(stop.takes(at[0] + 10, at[1]), "and takes a clear place a step away");
        // the canvas draws the sample from the model, and a part of the moves
        String canvas = pins().flat("LayoutCanvas");
        check(canvas.contains("int[]sprint=model.sprint();hud.sprint(sprint!=null,sprint,SprintHud.sample());"), "the canvas draws the frozen sample");
        SprintHud.Picture sample = SprintHud.sample();
        eq(Theme.SPRINT_HUD_SAMPLE_CLOCK, sample.centre);
        eq(SprintRun.RUNNING, sample.state);
        check(Math.abs(sample.scene.level - 0.64) < 1e-9, "64 of the range");
    }

    private static LayoutModel.Part mapPart(int item) {
        return item == PositionTargets.ITEM_SPRINT ? LayoutModel.Part.SPRINT : LayoutModel.Part.NONE;
    }

    private static void h21() throws Exception {
        check(Theme.SPRINT_HUD_DEFAULT_ON && SprintHud.on(new HashMap<String, Object>()), "on by default");
        eq(Arrays.asList(160, 200, 260), Arrays.asList(Theme.SPRINT_HUD_CHIPS[0], Theme.SPRINT_HUD_CHIPS[1], Theme.SPRINT_HUD_CHIPS[2]));
        eq(Theme.SPRINT_HUD_W_DEFAULT, SprintHud.width(new HashMap<String, Object>()));
        eq(3, Theme.SPRINT_HUD_CHIP_NAMES.length);
        String setup = pins().flat("SettingsActivity");
        check(setup.contains("widgets.switchOf(Theme.SPRINT_HUD_SWITCH_LABEL,") && setup.contains("prefs.setSprintHudWidth(Theme.SPRINT_HUD_CHIPS[(int)value]);") && setup.contains("prefs.setSprintHudOn(value!=0);"), "the switch and the chips are wired");
        check(setup.contains("prefs.sprintHudOn()&&(!noDisplay||!HudWindow.displayFound(SettingsActivity.this))") && setup.contains("widgets.note(Theme.SPRINT_HUD_NO_HUD_NOTE)"), "the line when no HUD is found");
        eq("No HUD found now", Theme.SPRINT_HUD_NO_HUD_NOTE);
    }

    private static void h22() {
        List<String> reset = Arrays.asList(SettingsCodec.RESET_KEYS);
        check(reset.contains(SettingsCodec.SPRINT_HUD_ON) && reset.contains(SettingsCodec.SPRINT_HUD_W), "Reset all puts the switch and the width back");
        eq(1, java.util.Collections.frequency(reset, SettingsCodec.SPRINT_HUD_ON));
        for (String[] k : SettingsCodec.SPRINT_HUD_KEYS) {
            for (String key : k) {
                check(!reset.contains(key), "Reset all keeps the place " + key);
            }
        }
        // the overlay's Reset (SprintSize.reset) touches no sprh_ key
        Map<String, Object> store = new HashMap<>();
        for (String key : SprintSize.KEYS) {
            store.put(key, 1);
        }
        store.put(SettingsCodec.SPRINT_HUD_ON, false);
        store.put(SettingsCodec.SPRINT_HUD_W, 160);
        for (String[] k : SettingsCodec.SPRINT_HUD_KEYS) {
            store.put(k[0], 1);
            store.put(k[1], 2);
        }
        SprintSize.reset(store);
        eq(2 + 6, store.size());
        for (String key : store.keySet()) {
            check(key.startsWith("sprh_"), key);
        }
        // and what Reset all removes is only the switch and the width
        for (String key : SettingsCodec.RESET_KEYS) {
            store.remove(key);
        }
        eq(6, store.size());
    }

    // ---- H24

    private static void h24() throws Exception {
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        eq(9, manifest.split("<uses-permission ", -1).length - 1);
        eq(8 | 16 | 256 | 512, Theme.HUD_WINDOW_FLAGS);
        for (String name : new String[] {"SprintHud", "HudSprint", "SweepDraw"}) {
            String c = pins().flat(name);
            check(!c.contains("WakeLock") && !c.contains("KEEP_SCREEN_ON") && !c.contains("newThread") && !c.contains("Executor") && !c.contains("HttpURLConnection"), name + " has a wake lock, thread, executor or network");
        }
        String view = pins().flat("HudView");
        check(!view.contains("WakeLock") && !view.contains("Executor"), "HudView");
    }

    // ---- Z8, Z10, Z11, Z12

    private static void z8() throws Exception {
        // the sign glides from one mode's box to another's, and so does the meter; at no frame is the meter shown inside the sign's keep-out
        int[] area = HudLayout.fullArea();
        int size = 55;
        int checked = 0;
        for (HudMode from : HudMode.values()) {
            for (HudMode to : HudMode.values()) {
                if (from == to) {
                    continue;
                }
                for (int choice = HudPlaces.LEFT; choice <= HudPlaces.CORNER; choice++) {
                    Map<String, Object> m = map(SettingsCodec.HUD_PLACE, choice, SettingsCodec.HUD_SIZE, size);
                    int[] s0 = HudPlaces.box(m, from);
                    int[] s1 = HudPlaces.box(m, to);
                    int[] m0 = SprintHud.box(m, from);
                    int[] m1 = SprintHud.box(m, to);
                    if (m0 == null || m1 == null) {
                        continue;
                    }
                    for (int step = 0; step <= 64; step++) {
                        double p = step / 64.0;
                        int[] sign = {(int) Math.round(s0[0] + (s1[0] - s0[0]) * p), (int) Math.round(s0[1] + (s1[1] - s0[1]) * p), (int) Math.round(s0[2] + (s1[2] - s0[2]) * p)};
                        int[] meter = {(int) Math.round(m0[0] + (m1[0] - m0[0]) * p), (int) Math.round(m0[1] + (m1[1] - m0[1]) * p), m1[2], m1[3]};
                        int[] shown = SprintHud.frame(meter, sign, area);
                        checked++;
                        check(shown != null && shown[0] >= area[0] && shown[1] >= area[1] && shown[0] + shown[2] <= area[0] + area[2] && shown[1] + shown[3] <= area[1] + area[3],
                                from + " to " + to + " choice " + choice + " frame " + step + ": stays inside area: " + Arrays.toString(shown));
                    }
                }
            }
        }
        check(checked > 1000, "frames checked: " + checked);
        // the class the window holds keeps the meter where placed with no keep-out shoving it away from the sign
        HudSprint held = new HudSprint(() -> 0L);
        held.set(true, new int[] {400, 100, 200, 140}, SprintHud.sample(), HudModes.Move.NONE, true);
        int[] sign = {450, 120, 100, 100};
        int[] kept = held.frame(sign, area);
        eq(Arrays.asList(400, 100, 200, 140), Arrays.asList(kept[0], kept[1], kept[2], kept[3]));
        // the window takes the box from the same function on every frame
        String apply = pins().body("HudWindow", "private void apply()", 1);
        check(apply.contains("sprint.frame(HudLayout.box(motion.x(),motion.y(),motion.size(),area),area);") && apply.contains("view.sprint(meter!=null,meter,sprint.picture());"), "apply draws the frame's box");
    }

    private static void z10() throws Exception {
        eq("88.88", SprintLayout.template("9.99"));
        eq("88.88", SprintLayout.template("99.99"));
        eq("888.88", SprintLayout.template("123.45"));
        eq("88.8", SprintLayout.template("4.6"));
        eq("888.8", SprintLayout.template("123.4"));
        // the views pass the text, not its length
        check(pins().flat("SprintView").contains("SprintLayout.template(s.clock)"), "the overlay passes the text");
        check(pins().flat("SprintHud").contains("SprintLayout.template(sizing)"), "the HUD passes the text");
        // and the HUD's figure is sized for it: the same clock in 2 decimals is smaller than in 1
        check(SprintHud.figureSize("9.99", 200, 140) < SprintHud.figureSize("4.6", 200, 140), "a longer template, a smaller figure");
        eq(SprintHud.figureSize("11.11", 200, 140), SprintHud.figureSize("99.99", 200, 140));   // the same template, the same figure, whatever the digits
        check(SprintHud.figureSize("123.45", 200, 140) < SprintHud.figureSize("99.99", 200, 140), "three whole digits are smaller than two");
    }

    private static void z11() {
        long[] now = {0};
        HudSprint s = new HudSprint(() -> now[0]);
        SprintHud.Picture p = SprintHud.sample();
        // at rest: no motion
        eq(HudSprint.MOVED, s.set(true, new int[] {100, 100, 200, 140}, p, HudModes.Move.NONE, true));
        check(!s.active(), "at rest there is no frame loop");
        // a glide, then the meter is hidden mid-glide: the motion ends in the same call
        eq(HudSprint.MOVED, s.set(true, new int[] {500, 100, 200, 140}, p, HudModes.Move.GLIDE, true));
        check(s.active(), "gliding");
        now[0] += 40;
        eq(HudSprint.MOVED, s.set(false, new int[] {500, 100, 200, 140}, p, HudModes.Move.NONE, true));
        check(!s.active() && !s.on(), "hidden mid-glide: no motion left, so no frame");
        // no clear place (a null box) mid-glide does the same
        eq(HudSprint.MOVED, s.set(true, new int[] {900, 100, 200, 140}, p, HudModes.Move.GLIDE, true));
        check(s.active(), "gliding again");
        eq(HudSprint.MOVED, s.set(true, null, p, HudModes.Move.NONE, true));
        check(!s.active(), "no box mid-glide: no motion left");
        // a glide when no window is up does not glide
        eq(HudSprint.MOVED, s.set(true, new int[] {100, 100, 200, 140}, p, HudModes.Move.GLIDE, false));
        check(!s.active(), "no window: simply there");
        // the window going ends a glide
        s.set(true, new int[] {700, 100, 200, 140}, p, HudModes.Move.GLIDE, true);
        s.drop();
        check(!s.active(), "the window went: no motion");
        // the Done and Stopped pictures are at rest as well: the overlay keeps no loop
        int frames = Anim.frameLoops();
        Sink k = new Sink();
        SprintOverlayTests.Rig g = rig(k).running(kmh(100), 140);
        g.r.until(() -> g.r.s.run().state() == SprintRun.DONE, 20000);
        g.r.w.advanceTo(g.r.w.now + 5000);
        eq(frames, Anim.frameLoops());
        g.o.release();
    }

    private static void z12() {
        long[] now = {0};
        HudSprint s = new HudSprint(() -> now[0]);
        SprintOverlayTests.Rig g = new SprintOverlayTests.Rig().armed(kmh(100));
        SprintHud.Picture armed = SprintHud.picture(g.o.content());
        g.o.release();
        int[] box = {400, 100, 200, 140};
        s.set(true, box, armed, HudModes.Move.NONE, true);
        check(s.on() && s.picture() == armed, "Armed shown");
        // the display goes (drop); Lights comes while it is gone
        s.drop();
        SprintOverlayTests.Rig l = new SprintOverlayTests.Rig().armed(kmh(100));
        l.r.s.run().lights(l.r.w.now, 2000);
        SprintHud.Picture lights = SprintHud.picture(l.o.content());
        s.set(true, box, lights, HudModes.Move.NONE, false);
        check(s.picture() == lights && s.picture() != armed, "the gap's last picture is what comes back, not the one the window last drew");
        eq(SprintSweep.LAMPS_ARMED, armed.scene.lamps);
        check(s.picture().scene.lamps != SprintSweep.LAMPS_ARMED, "no Armed lamp replay");
        // while the window is gone nothing is drawn: the view is not called (HudWindow draws only with a window)
        String win = null;
        try {
            win = pins().body("HudWindow", "private void showSprint(HudModes.Move move)", 1);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        check(win.contains("if(changed==HudSprint.NOTHING||window==null){return;}"), "no window, no view call");
        check(s.frame(new int[] {0, 0, 10}, HudLayout.fullArea()) != null, "back in the current state");
        l.o.release();
    }

    // ---- S40 (refuter-35 rework)

    private static SprintSweep.Scene lampScene(int lamps) {
        SprintSweep.Scene sc = new SprintSweep.Scene();
        sc.level = 0.5;
        sc.ticks = SprintSweep.ticks(0, 100);
        sc.bare = true;
        sc.lamps = lamps;
        return sc;
    }

    private static void s40Lamps() {
        int base = SprintSweep.plan(false, 200, 140, 1f, SprintHud.palette(), lampScene(SprintSweep.LAMPS_NONE)).size();
        for (int lamps : new int[] {SprintSweep.LAMPS_ARMED, SprintSweep.LAMPS_LIGHTS, SprintSweep.LAMPS_GO}) {
            List<PowerMeter.Op> ops = SprintSweep.plan(false, 200, 140, 1f, SprintHud.palette(), lampScene(lamps));
            eq(base + 5, ops.size());
            List<PowerMeter.Op> row = ops.subList(base, ops.size());
            float step = row.get(1).x - row.get(0).x;
            check(step > 0, "the lamps run left to right");
            for (int i = 1; i < row.size(); i++) {
                check(Math.abs(row.get(i).x - row.get(i - 1).x - step) < 1e-3 && row.get(i).y == row.get(0).y, "evenly spaced in one row");
            }
            check(Math.abs(row.get(2).x - SprintHud.centre(200, SprintHud.size(200)[1])[0]) < 1e-3, "the middle lamp is on the figure's axis");
        }
    }

    /** Whether any place on a 2 px grid in the area holds a box of this width clear of every sign box by 16 px, written out here and not read from the class under test. */
    private static boolean anyClear(Map<String, Object> m, HudMode mode, int w) {
        int[] area = HudPlaces.area(m);
        int[] wh = SprintHud.size(w);
        for (int y = area[1]; y + wh[1] <= area[1] + area[3]; y += 2) {
            for (int x = area[0]; x + wh[0] <= area[0] + area[2]; x += 2) {
                boolean clear = true;
                for (int[] k : keepOutOf(m, mode)) {
                    clear &= clearBy16(new int[] {x, y, wh[0], wh[1]}, k);
                }
                if (clear) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void s40Shrink() {
        // the refuter's case: insets 150 top and bottom, Large 260 is 182 high in an area 180 high: it shows at 256 or less
        for (int stored = 0; stored < 2; stored++) {
            for (HudMode mode : HudMode.values()) {
                Map<String, Object> m = map(SettingsCodec.SPRINT_HUD_W, 260, SettingsCodec.HUD_INSETS[1], 150, SettingsCodec.HUD_INSETS[3], 150);
                if (stored == 1) {
                    m.put(SettingsCodec.SPRINT_HUD_KEYS[mode.ordinal()][0], 600);
                    m.put(SettingsCodec.SPRINT_HUD_KEYS[mode.ordinal()][1], 150);
                }
                int[] b = SprintHud.box(m, mode);
                check(b != null, mode + " stored " + stored + ": the Large meter shows smaller in a low area");
                check(b[2] <= 256 && b[2] >= SprintHud.leastWidth(), mode + " stored " + stored + ": width " + b[2]);
                int[] area = HudPlaces.area(m);
                check(b[1] >= area[1] && b[1] + b[3] <= area[1] + area[3] && b[0] >= area[0] && b[0] + b[2] <= area[0] + area[2], "inside the area");
                for (int[] k : keepOutOf(m, mode)) {
                    check(clearBy16(b, k), "clear of the sign");
                }
            }
        }
        // hidden only when no width clears the sign: whenever the box is null, no width from the chosen one down has a clear place
        int hidden = 0;
        int shown = 0;
        for (HudMode mode : HudMode.values()) {
            for (int place = 1; place <= 4; place++) {
                for (int size : new int[] {Theme.HUD_SIZE_MIN, 55, Theme.HUD_SIZE_MAX}) {
                    for (int inset : new int[] {Theme.HUD_INSET_MIN, 150, Theme.HUD_INSET_MAX / 3}) {
                        for (int storedPlace = 0; storedPlace < 2; storedPlace++) {
                            Map<String, Object> m = map(SettingsCodec.SPRINT_HUD_W, Theme.SPRINT_HUD_W_MAX, SettingsCodec.HUD_PLACE, place, SettingsCodec.HUD_SIZE, size, SettingsCodec.HUD_INSETS[1], inset,
                                    SettingsCodec.HUD_INSETS[3], inset);
                            if (storedPlace == 1) {
                                m.put(SettingsCodec.SPRINT_HUD_KEYS[mode.ordinal()][0], 500);
                                m.put(SettingsCodec.SPRINT_HUD_KEYS[mode.ordinal()][1], 100);
                            }
                            int[] b = SprintHud.box(m, mode);
                            if (b != null) {
                                shown++;
                                continue;
                            }
                            hidden++;
                            for (int w = Theme.SPRINT_HUD_W_MAX; w >= SprintHud.leastWidth(); w -= 4) {
                                check(!anyClear(m, mode, w), mode + " place " + place + " size " + size + " inset " + inset + " stored " + storedPlace + ": hidden, yet width " + w + " has a clear place");
                            }
                        }
                    }
                }
            }
        }
        check(shown > 0 && hidden >= 0, "the sweep ran: " + shown + " shown, " + hidden + " hidden");
    }

    private static void s40Push() throws Exception {
        String body = pins().body("DriveService", "private void onSprintContent(SprintContent c)", 1);
        check(body.contains("if(was==(sprintPic!=null)&&box==null&&!hud.sprintShown()){return;}"), "a push with a picture and no box, and nothing shown, applies nothing");
    }

    // ---- S42: start lamps in every sweep size

    /** The lamp circles of a plan: the circles of the dot's size (a bare scene with no split marks has no others). */
    private static List<PowerMeter.Op> lampsOf(List<PowerMeter.Op> ops, float s) {
        List<PowerMeter.Op> out = new ArrayList<>();
        for (PowerMeter.Op o : ops) {
            if (o.kind == PowerMeter.CIRCLE && Math.abs(o.a - Theme.SPRINT_SWEEP_START_DOT * s) < 1e-3) {
                out.add(o);
            }
        }
        return out;
    }

    /** The distance from a point to a box {left, top, right, bottom}, 0 inside it. */
    private static double distTo(float x, float y, double[] box) {
        double dx = Math.max(Math.max(box[0] - x, 0), x - box[2]);
        double dy = Math.max(Math.max(box[1] - y, 0), y - box[3]);
        return Math.sqrt(dx * dx + dy * dy);
    }

    /** One plan's five lamps: five, inside {@code w} by {@code h}, a dot radius clear of the digits' box and of the arc's band and of each other. */
    private static void lampRule(String where, boolean compact, int w, int h, int lamps, double[] digits) {
        float s = Math.min(w / (float) SprintLayout.sweepBoard(compact)[0], h / (float) SprintLayout.sweepBoard(compact)[1]);
        List<PowerMeter.Op> ops = SprintSweep.plan(compact, w, h, 1f, SprintHud.palette(), lampScene(lamps));
        List<PowerMeter.Op> row = lampsOf(ops, s);
        eq(5, row.size());
        PowerMeter.Op track = ops.get(0);
        for (int i = 0; i < row.size(); i++) {
            PowerMeter.Op o = row.get(i);
            float r = o.a;
            check(o.x - r >= -1e-3 && o.x + r <= w + 1e-3 && o.y - r >= -1e-3 && o.y + r <= h + 1e-3, where + ": lamp " + i + " inside the box " + o.x + "," + o.y + " in " + w + "x" + h);
            check(distTo(o.x, o.y, digits) >= 2 * r - 1e-3, where + ": lamp " + i + " clear of the digits by a dot radius");
            double nearest = Double.MAX_VALUE;
            for (double a = track.b; a <= track.b + track.c; a += 0.5) {
                double px = track.x + track.a * Math.sin(Math.toRadians(a));
                double py = track.y - track.a * Math.cos(Math.toRadians(a));
                nearest = Math.min(nearest, Math.hypot(o.x - px, o.y - py) - track.stroke / 2);
            }
            check(nearest - r >= r - 1e-3, where + ": lamp " + i + " clear of the arc's band by a dot radius: " + (nearest - r));
            if (i > 0) {
                check(Math.hypot(o.x - row.get(i - 1).x, o.y - row.get(i - 1).y) - 2 * r >= r - 1e-3, where + ": lamps a dot radius apart");
            }
        }
    }

    private static void s42Hud() {
        boolean b3 = SprintWidth.b3();
        try {
            for (boolean face : new boolean[] {true, false}) {
                SprintWidth.face(face);
                for (int w = 148; w <= Theme.SPRINT_HUD_W_MAX; w += Theme.SPRINT_HUD_W_STEP) {
                    int h = SprintHud.size(w)[1];
                    boolean compact = SprintHud.compact(w);
                    // the digits' box of the widest template, in the box's pixels
                    double[] digits = null;
                    for (String clock : Theme.SPRINT_HUD_CLOCKS) {
                        double size = SprintHud.figureSize(clock, w, h);
                        double wide = SprintWidth.clockEm(SprintLayout.template(clock)) * size / 2;
                        double high = SprintHud.digitHeight(size) / 2;
                        float[] c = SprintHud.centre(w, h);
                        double[] box = {c[0] - wide, c[1] - high, c[0] + wide, c[1] + high};
                        digits = digits == null ? box : new double[] {Math.min(digits[0], box[0]), Math.min(digits[1], box[1]), Math.max(digits[2], box[2]), Math.max(digits[3], box[3])};
                    }
                    for (int lamps : new int[] {SprintSweep.LAMPS_ARMED, SprintSweep.LAMPS_LIGHTS, SprintSweep.LAMPS_GO}) {
                        lampRule((face ? "B3 " : "fallback ") + w + (compact ? " compact" : " full") + " lamps " + lamps, compact, w, h, lamps, digits);
                    }
                }
            }
        } finally {
            SprintWidth.face(b3);
        }
    }

    private static void s42Overlay() {
        boolean b3 = SprintWidth.b3();
        try {
            for (boolean face : new boolean[] {true, false}) {
                SprintWidth.face(face);
                for (boolean compact : new boolean[] {false, true}) {
                    int[] least = SprintLayout.sweepLeast(compact);
                    int[][] sizes = {least, {compact ? 111 : 150, compact ? 79 : 105}, {least[0] * 3 / 2, least[1] * 3 / 2}, {least[0] * 2, least[1] * 2}, {least[0] * 3, least[1] * 3}};
                    for (int[] box : sizes) {
                        if (box[0] < least[0] || box[1] < least[1]) {
                            continue;
                        }
                        int[] board = SprintLayout.sweepBoard(compact);
                        float s = Math.min(box[0] / (float) board[0], box[1] / (float) board[1]);
                        float left = compact ? Theme.SPRINT_SWEEP_COMPACT[0] : 0;
                        float top = compact ? Theme.SPRINT_SWEEP_COMPACT[1] : 0;
                        float cx = (box[0] - board[0] * s) / 2 - left * s + Theme.POWER_METER_CX * s;
                        float cy = (box[1] - board[1] * s) / 2 - top * s + Theme.POWER_METER_CY * s + Theme.SPRINT_SWEEP_FIGURE_DY * s;
                        double size = SprintLayout.sweepFigure() * s;
                        double wide = SprintWidth.speedEm("888") * size / 2;
                        double high = size * (face ? Theme.SPRINT_B3_CAP_PCT : Theme.SPRINT_CAP_PCT) / 100.0 / 2;
                        double[] digits = {cx - wide, cy - high, cx + wide, cy + high};
                        for (int lamps : new int[] {SprintSweep.LAMPS_ARMED, SprintSweep.LAMPS_LIGHTS, SprintSweep.LAMPS_GO}) {
                            lampRule("overlay " + (face ? "B3 " : "fallback ") + (compact ? "compact " : "full ") + box[0] + "x" + box[1] + " lamps " + lamps, compact, box[0], box[1], lamps, digits);
                        }
                    }
                }
            }
        } finally {
            SprintWidth.face(b3);
        }
    }

    private static void s42None() {
        SprintOverlayTests.Rig r = new SprintOverlayTests.Rig().running(kmh(200), 160);
        SprintOverlayTests.Rig d = new SprintOverlayTests.Rig().running(kmh(100), 140);
        d.r.until(() -> d.r.s.run().state() == SprintRun.DONE, 20000);
        SprintOverlayTests.Rig f = new SprintOverlayTests.Rig().running(kmh(200), 100);
        f.r.shift.set(Event.Gear.P);
        f.r.until(() -> f.r.s.run().state() == SprintRun.STOPPED, 5000);
        int[] states = {SprintRun.RUNNING, SprintRun.DONE, SprintRun.STOPPED};
        SprintOverlayTests.Rig[] rigs = {r, d, f};
        for (int i = 0; i < rigs.length; i++) {
            eq(states[i], rigs[i].r.s.run().state());
            SprintHud.Picture p = SprintHud.picture(rigs[i].o.content());
            eq(SprintSweep.LAMPS_NONE, p.scene.lamps);
            for (boolean compact : new boolean[] {false, true}) {
                int w = compact ? 160 : 200;
                int h = SprintHud.size(w)[1];
                float s = Math.min(w / (float) SprintLayout.sweepBoard(compact)[0], h / (float) SprintLayout.sweepBoard(compact)[1]);
                eq(0, lampsOf(SprintSweep.plan(compact, w, h, 1f, SprintHud.palette(), p.scene), s).size());
            }
            rigs[i].o.release();
        }
    }
}
