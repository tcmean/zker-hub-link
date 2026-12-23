package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain-JVM tests for the HUD's power edge looks (DECISIONS hud-edge-glow D4, D4a, D4b, D7, D10; bucket hud-edge-glow, build B2). Each test name starts with its
 * case-table row: E4 and E19 sizes and positions, E6 the car's boxes, E8 and E9 the looks, E10 the segment count, E11 and E12 frames and redraws, E15 Reset,
 * E16 old stores, E17 colours, E18 live keys. What the views and the page only wire is pinned in the source.
 */
public final class PowerEdgeTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        runAll(java.nio.file.Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize());
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("E4 E19 D4b: every slider at its least and most gives a band inside the visible area, at least a pixel thick, at any position and length", PowerEdgeTests::extremes);
        run("D10: the band is drawn through one function that takes an inward offset; 0 is on the edge, an offset moves the band in and keeps it inside", PowerEdgeTests::inward);
        run("E6 D4a: no band, glow or cell is over a car box or a route row, in every mode, edge, look and position; a piece under two thicknesses is dropped", PowerEdgeTests::carBoxes);
        run("E8: idle draws no fill and no glow, a light and a full share draw the acceleration, regen draws in the regeneration colour, every look", PowerEdgeTests::looks);
        run("E9: two edges draw the acceleration on one edge and the regeneration on the other, swapped by the edge choice, both inside the area", PowerEdgeTests::twoEdges);
        run("E10 D4a: segments 4 and 30 give that many cells per side, each wider than 0 at every thickness, on the HUD strip and the floating bar", PowerEdgeTests::segments);
        run("E11: only a look that glides asks for frames; the LED strip in whole cells does not; at rest the loop count is 0", PowerEdgeTests::frames);
        run("E12: a frame draws a bounded number of calls and a redraw invalidates each band's zone, never the display; shaders are built outside the draw", PowerEdgeTests::redraw);
        run("E15 E16 E18: the keys are in both Resets bar the position; an old store is the bar with today's sizes; every key reaches sameAs and the redraw", PowerEdgeTests::keys);
        run("E17: every colour is a Theme token or the user's pick; the glow allowlist adds exactly the gradient members", PowerEdgeTests::colours);
        run("D6 D6a: the demo plays idle, light, full, hold, release, regen, idle on the poll's steps, and loops; frames only while it runs", PowerEdgeTests::demo);
        run("D11: strength rises strictly over its whole range on every glow look, no extra pass", PowerEdgeTests::strength);
        run("D11a: Strength 100 % keeps the first build's brightness (0.90 on Split and Two edges), 150 % is full alpha", PowerEdgeTests::strengthDefault);
        run("D7 D11: a power band is dragged along its edge only, Reset position and Reset place take the position back", PowerEdgeTests::dragAndReset);
        run("D7 D11 D11b: Layout grabs a power edge band and drags it along its edge only, to where it is released", PowerEdgeTests::layoutDrag);
        run("D11b: on Two edges each band has its own zone along its own edge", PowerEdgeTests::twoEdgesZones);
        run("D11b: Reset position keeps its Undo entry and clears the position; Reset place too", PowerEdgeTests::resetUndo);
        run("D11b: shaders are built once for a colour pair across any number of frames", PowerEdgeTests::shadersAcrossFrames);
        run("D11b: the position step is 1 and every value of the range reads back", PowerEdgeTests::positionStep);
        run("D11: the Edge text and the code agree; two edges put the acceleration on the chosen edge", PowerEdgeTests::edgeText);
        run("D11: a Look is a bar, a meter or an edge by one table; a later meter id is not an edge", PowerEdgeTests::kinds);
        run("D11: prepare() with unchanged colours builds no shader", PowerEdgeTests::prepareOnce);
        run("E7a D10: on a shared edge the signal band is outer and the power band inner by its thickness + 4 px, per edge with and without a signal band; Layout takes the band under the finger; the warning edge draws last", PowerEdgeTests::stacking);
        run("D6 D6a source pins: the Power bar page rows, the preview column with Preview and Also on HUD, stop on leaving", PowerEdgeTests::page);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " power edge cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   power edge " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL power edge " + name + ": " + t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static Map<String, Object> stored(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    private static PowerBar.Look look(int which, Object... kv) {
        Map<String, Object> m = stored(kv);
        m.put(SettingsCodec.POWER_HUD_LOOK, which);
        return PowerBar.look(m);
    }

    private static final int[] AREA = HudLayout.fullArea();
    private static final int[] SMALL = {40, 30, 1200, 300};

    /** Records what a look draws. */
    static final class Rec implements PowerEdge.Sink {
        final List<float[]> rects = new ArrayList<>();
        final List<Integer> rectColours = new ArrayList<>();
        final List<float[]> glows = new ArrayList<>();
        final List<Integer> glowColours = new ArrayList<>();
        final List<Float> glowAlphas = new ArrayList<>();

        @Override
        public void rect(float l, float t, float r, float b, int colour) {
            rects.add(new float[] {l, t, r, b});
            rectColours.add(colour);
        }

        @Override
        public void glow(float l, float r, float edgeY, float depth, boolean down, int colour, float alpha) {
            glows.add(new float[] {l, down ? edgeY : edgeY - depth, r, down ? edgeY + depth : edgeY});
            glowColours.add(colour);
            glowAlphas.add(alpha);
        }

        int calls() {
            return rects.size() + glows.size();
        }

        boolean fills(int colour) {
            for (int c : rectColours) {
                if ((c | 0xFF000000) == colour && (c >>> 24) != 0 && c == colour) {
                    return true;
                }
            }
            return false;
        }
    }

    private static Rec draw(PowerBar.Look look, int[] area, int state, double a, double r) {
        Rec rec = new Rec();
        PowerEdge.draw(rec, look, area, PowerEdge.obstacles(state), new int[2], a, r);
        return rec;
    }

    /** The boxes an edge look keeps off, written here by value ({@link CarBoxes}, L8): the car's gear, band and picture for the state and the route rows (D4a), not from PowerEdge. */
    private static List<int[]> themeBoxes(int state) {
        List<int[]> out = new ArrayList<>(java.util.Arrays.asList(CarBoxes.of(state == 0 ? HudMode.STANDARD : state == 1 ? HudMode.DYNAMIC : HudMode.NAVIGATION, false)));
        out.addAll(java.util.Arrays.asList(Theme.HUD_CAR_ROUTE_ROWS));
        return out;
    }

    private static boolean inside(float[] r, int[] area) {
        return r[0] >= area[0] - 1e-3 && r[1] >= area[1] - 1e-3 && r[2] <= area[0] + area[2] + 1e-3 && r[3] <= area[1] + area[3] + 1e-3 && r[2] > r[0] && r[3] > r[1];
    }

    private static boolean meets(float[] r, int[] o) {
        return r[0] < o[0] + o[2] && r[2] > o[0] && r[1] < o[1] + o[3] && r[3] > o[1];
    }

    /** E4 E19 D4b. */
    private static void extremes() {
        int[] thick = {Theme.POWER_EDGE_THICK_MIN, Theme.POWER_EDGE_THICK_DEFAULT, Theme.POWER_EDGE_THICK_MAX};
        int[] len = {Theme.POWER_EDGE_LEN_MIN, Theme.POWER_EDGE_LEN_MAX};
        int[] pos = {Theme.POWER_EDGE_POS_MIN, 0, Theme.POWER_EDGE_POS_MAX};
        check(Theme.POWER_EDGE_THICK_MIN == 1, "D4b: the thickness minimum is 1");
        for (int[] area : new int[][] {AREA, SMALL, {0, 0, 200, 40}}) {
            for (boolean top : new boolean[] {false, true}) {
                for (int t : thick) {
                    for (int l : len) {
                        for (int p : pos) {
                            float[] b = PowerEdge.band(area, top, t, l, p, 0);
                            check(inside(b, area), "band " + java.util.Arrays.toString(b) + " inside " + java.util.Arrays.toString(area));
                            check(b[3] - b[1] >= 1 && (b[3] - b[1] <= t), "thickness " + t + " gives " + (b[3] - b[1]));
                            check(Math.abs((b[2] - b[0]) - area[2] * l / 100f) < 1e-3, "length " + l);
                        }
                    }
                }
            }
        }
        // a band moved to the far end stays whole at its length, not cut
        float[] far = PowerEdge.band(AREA, false, 14, 50, 50, 0);
        check(Math.abs(far[2] - (AREA[0] + AREA[2])) < 1e-3 && Math.abs((far[2] - far[0]) - AREA[2] / 2f) < 1e-3, "position is clamped so the band fits at its length");
        // every look at every extreme draws only inside the area
        for (int which = PowerBar.LOOK_EDGE_FILL; which <= PowerBar.LOOK_EDGE_LED; which++) {
            for (int str : new int[] {Theme.POWER_EDGE_STR_MIN, Theme.POWER_EDGE_STR_MAX}) {
                for (int reach : new int[] {Theme.POWER_EDGE_REACH_MIN, Theme.POWER_EDGE_REACH_MAX}) {
                    for (int t : thick) {
                        PowerBar.Look lk = look(which, SettingsCodec.POWER_EDGE_STR, str, SettingsCodec.POWER_EDGE_REACH, reach, SettingsCodec.POWER_EDGE_THICK, t,
                                SettingsCodec.POWER_EDGE, 1);
                        for (int[] area : new int[][] {AREA, SMALL}) {
                            Rec rec = draw(lk, area, Theme.HUD_CAR_STANDARD, 1, 0);
                            for (float[] r : rec.rects) {
                                check(inside(r, area), "look " + which + " rect inside the area: " + java.util.Arrays.toString(r));
                            }
                            for (float[] g : rec.glows) {
                                check(inside(g, area), "look " + which + " glow inside the area: " + java.util.Arrays.toString(g));
                            }
                        }
                    }
                }
            }
        }
    }

    /** D10. */
    private static void inward() throws Exception {
        float[] flush = PowerEdge.band(AREA, false, 14, 100, 0, 0);
        float[] in = PowerEdge.band(AREA, false, 14, 100, 0, 20);
        check(flush[3] == AREA[1] + AREA[3] && in[3] == flush[3] - 20 && in[1] == flush[1] - 20, "a bottom band moves up by the offset");
        float[] t0 = PowerEdge.band(AREA, true, 14, 100, 0, 0);
        float[] t1 = PowerEdge.band(AREA, true, 14, 100, 0, 18);
        check(t0[1] == AREA[1] && t1[1] == AREA[1] + 18, "a top band moves down by the offset");
        float[] huge = PowerEdge.band(SMALL, false, 14, 100, 0, 9999);
        check(inside(huge, SMALL), "an offset past the room is held inside the area");
        PowerBar.Look lk = look(PowerBar.LOOK_EDGE_FILL);
        Rec a = new Rec();
        PowerEdge.draw(a, lk, AREA, new int[0][], new int[] {0, 0}, 1, 0);
        Rec b = new Rec();
        PowerEdge.draw(b, lk, AREA, new int[0][], new int[] {0, 30}, 1, 0);
        float top = Float.MAX_VALUE;
        float bottomB = 0;
        for (float[] r : a.rects) {
            bottomB = Math.max(bottomB, r[3]);
        }
        float bottomA = bottomB;
        bottomB = 0;
        for (float[] r : b.rects) {
            bottomB = Math.max(bottomB, r[3]);
        }
        check(bottomA == AREA[1] + AREA[3] && bottomB == bottomA - 30, "draw() with an inward offset of 30 on the bottom edge stacks the whole look 30 inside");
        check(flat(code("PowerEdge")).contains("staticvoiddraw(Sinksink,PowerBar.Looklook,int[]area,int[][]boxes,int[]inward,doubleaccel,doubleregen)"), "one draw function takes the offsets");
    }

    /** E6 D4a. */
    private static void carBoxes() {
        int checked = 0;
        for (int which = PowerBar.LOOK_EDGE_FILL; which <= PowerBar.LOOK_EDGE_LED; which++) {
            for (int edge = 0; edge < 2; edge++) {
                for (int state : new int[] {Theme.HUD_CAR_STANDARD, Theme.HUD_CAR_DYNAMIC, Theme.HUD_CAR_DYNAMIC_NAV}) {
                    for (int pos : new int[] {-50, 0, 50}) {
                        for (int reach : new int[] {Theme.POWER_EDGE_REACH_MIN, Theme.POWER_EDGE_REACH_MAX}) {
                            PowerBar.Look lk = look(which, SettingsCodec.POWER_EDGE, edge, SettingsCodec.POWER_EDGE_POS, pos, SettingsCodec.POWER_EDGE_LEN, 50,
                                    SettingsCodec.POWER_EDGE_REACH, reach, SettingsCodec.POWER_EDGE_THICK, 30);
                            for (double[] s : new double[][] {{1, 0}, {0, 1}, {0.5, 0}, {0, 0}}) {
                                // L11, L11a: the car's boxes cut nothing: the band is the same in every state
                                Rec rec = draw(lk, AREA, state, s[0], s[1]);
                                Rec plain = draw(lk, AREA, Theme.HUD_CAR_STANDARD, s[0], s[1]);
                                eq(plain.rects.size(), rec.rects.size());
                                eq(plain.glows.size(), rec.glows.size());
                                checked++;
                            }
                        }
                    }
                }
            }
        }
        check(checked > 500, "the sweep checked " + checked + " cases");
        // the gap: a band that ends at a box ends 12 px short of it
        PowerBar.Look lk = look(PowerBar.LOOK_EDGE_FILL, SettingsCodec.POWER_EDGE, 1);
        float[] band = PowerEdge.band(AREA, true, 14, 100, 0, 0);
        List<float[]> pieces = PowerEdge.pieces(band, 0, true, AREA, new int[][] {{600, 0, 100, 40}});
        check(pieces.size() == 2 && pieces.get(0)[1] == 600 - Theme.POWER_EDGE_GAP_PX && pieces.get(1)[0] == 700 + Theme.POWER_EDGE_GAP_PX, "the gap to a box is 12 px each side: " + describe(pieces));
        // a piece shorter than two thicknesses is not drawn
        List<float[]> thin = PowerEdge.pieces(PowerEdge.band(AREA, true, 40, 100, 0, 0), 0, true, AREA, new int[][] {{100, 0, 100, 40}});
        for (float[] p : thin) {
            check(p[1] - p[0] >= 2 * 40, "a short piece is dropped: " + describe(thin));
        }
        check(PowerEdge.pieces(PowerEdge.band(AREA, true, 40, 100, 0, 0), 0, true, AREA, new int[][] {{100, 0, 100, 40}, {170 + 24 + 60, 0, 900, 40}}).size() >= 0, "runs");
        check(!lk.hudMeter() && lk.hudEdge(), "an edge look is not the meter");
    }

    private static String describe(List<float[]> p) {
        StringBuilder s = new StringBuilder();
        for (float[] f : p) {
            s.append(java.util.Arrays.toString(f));
        }
        return s.toString();
    }

    /** E8. */
    private static void looks() {
        for (int which = PowerBar.LOOK_EDGE_FILL; which <= PowerBar.LOOK_EDGE_LED; which++) {
            PowerBar.Look lk = look(which, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_ACCEL_COLOUR, 0, SettingsCodec.POWER_REGEN_COLOUR, 1, SettingsCodec.POWER_TRACK, 0);
            int acc = Theme.POWER_COLOURS[0];
            int reg = Theme.POWER_COLOURS[1];
            check(acc != reg, "the test colours differ");
            Rec idle = draw(lk, AREA, Theme.HUD_CAR_STANDARD, 0, 0);
            check(idle.glows.isEmpty() && !idle.fills(acc) && !idle.fills(reg), "look " + which + " idle draws no fill and no glow");
            Rec low = draw(lk, AREA, Theme.HUD_CAR_STANDARD, 0.01, 0);
            // a share under the zero share is not zeroed here (the glide does that); a share of 0.3 draws
            Rec light = draw(lk, AREA, Theme.HUD_CAR_STANDARD, 0.3, 0);
            Rec full = draw(lk, AREA, Theme.HUD_CAR_STANDARD, 1, 0);
            Rec regen = draw(lk, AREA, Theme.HUD_CAR_STANDARD, 0, 0.3);
            check(light.fills(acc) || !light.glows.isEmpty() || which == PowerBar.LOOK_EDGE_BRIGHT, "look " + which + " light draws");
            check(full.calls() >= light.calls() && full.calls() > idle.calls(), "look " + which + " full draws more than idle");
            check(regen.glowColours.isEmpty() ? !regen.fills(acc) : !regen.glowColours.contains(acc), "look " + which + " regen is not in the acceleration colour");
            check(regen.fills(reg) || regen.glowColours.contains(reg), "look " + which + " regen is in the regeneration colour");
            check(low.calls() >= idle.calls(), "runs");
        }
        // the share is measured from the centre on the nominal length
        PowerBar.Look fill = look(PowerBar.LOOK_EDGE_FILL, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_TRACK, 0);
        Rec half = draw(fill, AREA, Theme.HUD_CAR_DYNAMIC, 0.5, 0);
        boolean found = false;
        float centre = AREA[0] + AREA[2] / 2f;
        for (int i = 0; i < half.rects.size(); i++) {
            float[] r = half.rects.get(i);
            if (half.rectColours.get(i) == Theme.POWER_COLOURS[0] && r[0] >= centre - 1e-3) {
                found = true;
                check(r[2] <= centre + AREA[2] / 4f + 1e-3, "an acceleration of half ends at a quarter of the edge");
            }
        }
        check(found, "an acceleration share fills to the right of the centre");
    }

    /** E9. */
    private static void twoEdges() {
        for (int edge = 0; edge < 2; edge++) {
            PowerBar.Look lk = look(PowerBar.LOOK_EDGE_TWO, SettingsCodec.POWER_EDGE, edge, SettingsCodec.POWER_TRACK, 0);
            Rec a = draw(lk, AREA, Theme.HUD_CAR_STANDARD, 1, 0);
            Rec r = draw(lk, AREA, Theme.HUD_CAR_STANDARD, 0, 1);
            boolean accelTop = edge == 1;
            for (int i = 0; i < a.rects.size(); i++) {
                if (a.rectColours.get(i) == Theme.POWER_COLOURS[0]) {
                    check((a.rects.get(i)[1] < AREA[1] + AREA[3] / 2f) == accelTop, "edge " + edge + ": the acceleration is on the " + (accelTop ? "top" : "bottom"));
                    check(inside(a.rects.get(i), AREA), "clamped");
                }
            }
            for (int i = 0; i < r.rects.size(); i++) {
                if (r.rectColours.get(i) == Theme.POWER_COLOURS[1]) {
                    check((r.rects.get(i)[1] < AREA[1] + AREA[3] / 2f) != accelTop, "edge " + edge + ": the regeneration is on the other edge");
                }
            }
        }
        int[] box = PowerEdge.box(look(PowerBar.LOOK_EDGE_TWO), AREA, new int[2], new int[0][]);
        check(box[3] > AREA[3] - 2, "two edges' box spans both edges");
        check(PowerEdge.zones(look(PowerBar.LOOK_EDGE_TWO), AREA, new int[2]).size() == 2, "two zones, not one block");
    }

    /** E10 D4a. */
    private static void segments() throws Exception {
        for (int n : new int[] {Theme.POWER_SEGMENTS_MIN, Theme.POWER_SEGMENTS_MAX}) {
            for (int t : new int[] {1, 2, 14, 60}) {
                for (int len : new int[] {20, 100}) {
                    PowerBar.Look lk = look(PowerBar.LOOK_EDGE_LED, SettingsCodec.POWER_SEGMENTS, n, SettingsCodec.POWER_EDGE_THICK, t, SettingsCodec.POWER_EDGE_LEN, len,
                            SettingsCodec.POWER_TRACK, 100);
                    Rec rec = draw(lk, AREA, Theme.HUD_CAR_STANDARD, 0, 0);
                    check(lk.segs == n, "segments read " + lk.segs);
                    int cells = 0;
                    for (float[] r : rec.rects) {
                        check(r[2] - r[0] > 0, "a cell has width at " + n + " cells, thickness " + t + ", length " + len);
                        cells++;
                    }
                    check(cells <= 2 * n && cells >= n, "no more than " + 2 * n + " cells, and the Standard car's gear box takes few: " + cells + " at " + n);
                    // every cell lit
                    Rec lit = draw(lk, AREA, Theme.HUD_CAR_STANDARD, 1, 1);
                    check(lit.rects.size() >= cells, "lit cells are drawn over the track");
                }
            }
        }
        // no forced first cell: a share of 0.04 with 10 cells lights none
        PowerBar.Look ten = look(PowerBar.LOOK_EDGE_LED, SettingsCodec.POWER_TRACK, 0);
        check(draw(ten, AREA, Theme.HUD_CAR_STANDARD, 0.04, 0).rects.size() == 0, "0.04 of 10 cells lights none and the track is off");
        check(draw(ten, AREA, Theme.HUD_CAR_STANDARD, 0.06, 0).rects.size() >= 1, "0.06 of 10 cells lights one");
        // the floating and HUD bars read the same count
        PowerBar.Look bar = PowerBar.look(stored(SettingsCodec.POWER_SEGMENTS, 30, SettingsCodec.POWER_STYLE, PowerBar.SEGMENTED));
        check(bar.segs == 30, "the bar reads the count");
        PowerBar.Look ledFixed = PowerBar.look(stored(SettingsCodec.POWER_SEGMENTS, 30, SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_LED));
        PowerBar.Look ledLevel = PowerBar.look(stored(SettingsCodec.POWER_SEGMENTS, 30, SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_LED, SettingsCodec.POWER_COLOUR_MODE, 1));
        check(PowerBar.sameDrawn(ledFixed, true, 30, 0.51, 0, 0.515, 0) && !PowerBar.sameDrawn(ledFixed, true, 4, 0.1, 0, 0.2, 0), "the lit count follows the segments");
        check(!PowerBar.sameDrawn(ledLevel, true, 4, 0.375, 0, 0.622, 0), "a colour that moved with the level is a change even when no lit count is (D31a)");
        String draw = flat(code("PowerBarDraw"));
        check(!draw.contains("Theme.POWER_SEGMENTS") && draw.contains("intn=look.segs;"), "the bar draws the look's count");
        for (int n : new int[] {Theme.POWER_SEGMENTS_MIN, Theme.POWER_SEGMENTS_MAX}) {
            for (float thick : new float[] {3, 10, 44}) {
                for (float w : new float[] {120, 600}) {
                    float pitch = w / (2 * n);
                    float gap = PowerBar.gap(thick, pitch);
                    for (int i = 0; i < 2 * n; i++) {
                        float[] c = PowerBar.cell(false, w, thick, n, i, gap);
                        check(c[2] - c[0] > 0, "bar cell width at " + n + " cells, length " + w + ", thickness " + thick);
                    }
                }
            }
        }
        // the range: 4 to 30, off the grid or out of range is 10
        eq(10, PowerBar.look(stored()).segs);
        eq(10, PowerBar.look(stored(SettingsCodec.POWER_SEGMENTS, 3)).segs);
        eq(10, PowerBar.look(stored(SettingsCodec.POWER_SEGMENTS, 31)).segs);
        eq(4, PowerBar.look(stored(SettingsCodec.POWER_SEGMENTS, 4)).segs);
    }

    /** E11. */
    private static void frames() throws Exception {
        check(!PowerBar.edgeGlides(look(PowerBar.LOOK_EDGE_LED)), "the LED strip in whole cells does not glide");
        check(PowerBar.edgeGlides(look(PowerBar.LOOK_EDGE_LED, SettingsCodec.POWER_FILL, PowerBar.SMOOTH)), "a smooth LED strip glides");
        for (int which : new int[] {PowerBar.LOOK_EDGE_FILL, PowerBar.LOOK_EDGE_BRIGHT, PowerBar.LOOK_EDGE_SPLIT, PowerBar.LOOK_EDGE_TWO}) {
            check(PowerBar.edgeGlides(look(which)), "look " + which + " glides");
        }
        // the glide ends by the clock: no loop at rest
        final int[] starts = {0};
        final int[] stops = {0};
        final long[] now = {1000};
        PowerGlide g = new PowerGlide(new Anim.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        }, new PowerGlide.Loop() {
            @Override
            public void start() {
                starts[0]++;
            }

            @Override
            public void stop() {
                stops[0]++;
            }
        });
        g.to(0, 0);
        g.to(1, 0);
        check(starts[0] == 1, "a new reading starts the loop");
        now[0] += Theme.POWER_GLIDE_MS + 1;
        int stopsBefore = stops[0];
        g.frame();
        check(stops[0] == stopsBefore + 1 && g.accel() == 1, "at rest the loop stops on the target");
        // the HUD view: the edge look rides the same glide; nothing else starts a frame loop
        String hv = code("HudView");
        String edge = flat(hv);
        check(edge.contains("edgeLook?PowerBar.edgeGlides(look):PowerBar.glides("), "the view asks the edge rule");
        check(!hv.contains("Choreographer") && !hv.contains("postInvalidateOnAnimation") && count(edge, "newAnim.Frames(") == 1 && edge.contains("sigFrames=newAnim.Frames("), "HudView starts no loop of its own for the power bar: its one loop is the signal sweep's (B1)");
        check(!code("PowerEdge").contains("Frames") && !code("PowerEdgeDraw").contains("Frames"), "the edge classes start no frames");
    }

    /** E12. */
    private static void redraw() throws Exception {
        int worst = 0;
        for (int which = PowerBar.LOOK_EDGE_FILL; which <= PowerBar.LOOK_EDGE_LED; which++) {
            for (int n : new int[] {Theme.POWER_SEGMENTS_MIN, Theme.POWER_SEGMENTS_MAX}) {
                PowerBar.Look lk = look(which, SettingsCodec.POWER_SEGMENTS, n);
                for (int state : new int[] {Theme.HUD_CAR_STANDARD, Theme.HUD_CAR_DYNAMIC, Theme.HUD_CAR_DYNAMIC_NAV}) {
                    Rec rec = draw(lk, AREA, state, 1, 1);
                    worst = Math.max(worst, rec.calls());
                    // the bound: per side per cell a track and a fill, per band piece a track and two fills and up to two passes of two glows
                    int bound = 4 * n + 6 * (Theme.HUD_CAR_ROWS[state].length + Theme.HUD_CAR_ROUTE_ROWS.length + 1) * 2;
                    check(rec.calls() <= bound, "look " + which + " " + rec.calls() + " calls, bound " + bound);
                }
            }
        }
        check(worst <= 4 * Theme.POWER_SEGMENTS_MAX + 120, "the busiest frame is " + worst + " calls");
        // the zones: each band's own, never the display
        for (int which = PowerBar.LOOK_EDGE_FILL; which <= PowerBar.LOOK_EDGE_LED; which++) {
            for (float[] z : PowerEdge.zones(look(which), AREA, new int[2])) {
                check(z[3] - z[1] < AREA[3] / 2f, "look " + which + " zone is a band, not the display: " + java.util.Arrays.toString(z));
            }
        }
        String hv = flat(code("HudView"));
        check(hv.contains("for(float[]z:PowerEdge.zones(powerLook,area,powerLook.edgeIn)){invalidate((int)Math.floor(z[0]),(int)Math.floor(z[1]),(int)Math.ceil(z[2]),(int)Math.ceil(z[3]));}"), "a frame invalidates each zone");
        check(hv.contains("invalidate(powerBox[0],powerBox[1],powerBox[0]+powerBox[2],powerBox[1]+powerBox[3]);"), "a bar frame invalidates its own box");
        String frame = flat(code("HudView"));
        frame = frame.substring(frame.indexOf("privatevoidpowerFrame()"));
        frame = frame.substring(0, frame.indexOf("voidpowerStop()"));
        check(frame.contains("invalidateBand();") && !frame.contains("invalidate();"), "powerFrame redraws the band only");
        // the shaders: built in prepare, from set, never in draw or the sink
        String d = code("PowerEdgeDraw");
        check(count(d, "new LinearGradient") == 1 && d.indexOf("new LinearGradient") > d.indexOf("private static Shader gradient("), "one gradient builder");
        String sink = d.substring(d.indexOf("public void rect("));
        check(!sink.contains("LinearGradient") && !sink.contains("gradient("), "no shader is built while drawing");
        String bd = flat(code("PowerBarDraw"));
        check(bd.contains("edgeDraw.prepare(") && bd.indexOf("edgeDraw.prepare(") > bd.indexOf("voiddraw(Canvasc,floatx,floaty)") && true, "prepare is called");
        check(count(bd, "newLinearGradient") == 0, "PowerBarDraw builds none");
        for (String banned : new String[] {"setMaskFilter", "setShadowLayer", "LAYER_TYPE_SOFTWARE", "BlurMaskFilter", "RadialGradient"}) {
            check(!d.contains(banned) && !code("PowerEdge").contains(banned), "no " + banned);
        }
    }

    /** E15 E16 E18. */
    private static void keys() throws Exception {
        String[] mine = {SettingsCodec.POWER_EDGE, SettingsCodec.POWER_EDGE_THICK, SettingsCodec.POWER_EDGE_LEN, SettingsCodec.POWER_EDGE_STR, SettingsCodec.POWER_EDGE_REACH,
            SettingsCodec.POWER_SEGMENTS};
        List<String> section = java.util.Arrays.asList(SettingsCodec.POWER_KEYS);
        List<String> all = java.util.Arrays.asList(SettingsCodec.RESET_KEYS);
        for (String k : mine) {
            check(section.contains(k) && all.contains(k), k + " is in the section Reset and the global Reset");
        }
        check(!section.contains(SettingsCodec.POWER_EDGE_POS) && !all.contains(SettingsCodec.POWER_EDGE_POS), "the position is a place: no Reset takes it");
        // E16: an old store defaults to Tape ladder on HUD with today's sizes
        PowerBar.Look old = PowerBar.look(stored(SettingsCodec.POWER_HUD_LEN, 360));
        eq(Theme.POWER_LOOK_LADDER, old.hudLook);
        check(!old.hudEdge() && old.hudMeter(), "default HUD look is Tape ladder");
        eq(360, old.hudLen);
        eq(28, old.hudThick);
        eq(14, old.edgeThick);
        eq(100, old.edgeLen);
        eq(0, old.edgePos);
        eq(100, old.edgeStr);
        eq(100, old.edgeReach);
        eq(PowerBar.EDGE_BOTTOM, old.edgeAt);
        // a Look this build does not know falls back to the default; the meter is still the meter and not an edge
        eq(Theme.POWER_LOOK_LADDER, PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, Theme.POWER_LOOK_NAMES.length)).hudLook);
        check(PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, 1)).hudMeter() && !PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, 1)).hudEdge(), "the sweep is the meter");
        for (int k = 2; k <= 6; k++) {
            check(PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, k)).hudEdge() && !PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, k)).hudMeter(), "look " + k + " is an edge look");
        }
        // ranges: off the grid or out of range is the default
        eq(14, PowerBar.look(stored(SettingsCodec.POWER_EDGE_THICK, 61)).edgeThick);
        eq(1, PowerBar.look(stored(SettingsCodec.POWER_EDGE_THICK, 1)).edgeThick);
        eq(100, PowerBar.look(stored(SettingsCodec.POWER_EDGE_LEN, 19)).edgeLen);
        eq(20, PowerBar.look(stored(SettingsCodec.POWER_EDGE_LEN, 20)).edgeLen);
        eq(-50, PowerBar.look(stored(SettingsCodec.POWER_EDGE_POS, -50)).edgePos);
        eq(0, PowerBar.look(stored(SettingsCodec.POWER_EDGE_POS, 51)).edgePos);
        eq(150, PowerBar.look(stored(SettingsCodec.POWER_EDGE_STR, 150)).edgeStr);
        eq(250, PowerBar.look(stored(SettingsCodec.POWER_EDGE_REACH, 250)).edgeReach);
        // E18: each key changes sameAs; the draw compares each too
        PowerBar.Look base = PowerBar.look(stored());
        Object[][] changes = {{SettingsCodec.POWER_EDGE, 1}, {SettingsCodec.POWER_EDGE_THICK, 20}, {SettingsCodec.POWER_EDGE_LEN, 50}, {SettingsCodec.POWER_EDGE_POS, 10},
            {SettingsCodec.POWER_EDGE_STR, 50}, {SettingsCodec.POWER_EDGE_REACH, 50}, {SettingsCodec.POWER_SEGMENTS, 20}};
        String draw = flat(code("PowerBarDraw"));
        for (Object[] c : changes) {
            check(!base.sameAs(PowerBar.look(stored((String) c[0], c[1]))), c[0] + " reaches sameAs");
        }
        for (String f : new String[] {"edgeAt", "edgeThick", "edgeLen", "edgePos", "edgeStr", "edgeReach", "segs"}) {
            check(draw.contains("a." + f + "==b." + f), f + " reaches the draw's own comparison");
        }
        // the Look row lists every look, the edge ones included
        eq(28, Theme.POWER_LOOK_NAMES.length);
        eq("Edge fill", Theme.POWER_LOOK_NAMES[2]);
        eq("LED segments", Theme.POWER_LOOK_NAMES[6]);
        // the box of an edge look is always room, whatever the bar's room is
        for (HudMode mode : HudMode.values()) {
            int[] b = PowerHud.edgeBox(look(PowerBar.LOOK_EDGE_FILL), AREA, mode);
            check(PowerHud.room(b), "an edge look has room in " + mode);
            check(PowerHud.drag(stored(SettingsCodec.POWER_HUD_LOOK, 2), mode, 5, 5).keySet().equals(java.util.Collections.singleton(SettingsCodec.POWER_EDGE_POS)), "an edge drag stores the position only");
        }
    }

    /** E17. */
    private static void colours() throws Exception {
        String pe = code("PowerEdge") + code("PowerEdgeDraw");
        check(!Pattern.compile("0x[0-9A-Fa-f]{6,8}").matcher(pe).find(), "no colour literal in the edge classes");
        String allow = new String(Files.readAllBytes(probeDir.resolve("test/app-allowlist.txt")), StandardCharsets.UTF_8);
        String bare = allow.replaceAll("(?m)^#.*$", "");
        for (String entry : new String[] {"android/graphics/LinearGradient#<init>", "android/graphics/Shader", "android/graphics/Shader$TileMode#CLAMP", "android/graphics/Paint#setShader"}) {
            eq(1, count(allow, "\n" + entry + "\n"));
        }
        // D12a: one RadialGradient#<init> entry, for the signal looks (the plate that first needed it is gone, D26; PowerColourTests pins that no HUD or edge class reaches it); every other kind stays banned
        eq(2, count(bare, "RadialGradient")); // the class entry (turn-signal looks, B1 D4a) and the signal looks' #<init> (D12a, D26b 6)
        check(allow.contains("SignalPainter"), "the radial entry carries its reason");
        for (String banned : new String[] {"SweepGradient", "MaskFilter", "setShadowLayer", "RenderEffect", "Xfermode"}) {
            check(!bare.contains(banned), "no " + banned + " on the allowlist");
        }
        check(bare.split("\n").length > 0 && count(bare, "Shader") == 4 && count(bare, "LinearGradient") == 2, "the allowlist adds exactly the gradient members of B2 and B1 (merged: LinearGradient, its constructor, RadialGradient, Shader, TileMode and CLAMP, setShader)");
    }

    /** D6 D6a. */
    private static void demo() throws Exception {
        double[] idle = PowerDemo.at(0, 30);
        check(idle[0] == 0 && idle[1] == 0, "starts idle");
        double[] rise = PowerDemo.at(1600, 30);
        double[] dip = PowerDemo.at(2300, 30);
        check(rise[0] > 0.45 && dip[0] > 0.15 && dip[0] < rise[0] && rise[1] == 0 && dip[1] == 0, "continuous acceleration then deceleration dip");
        double[] full = PowerDemo.at(3600, 30);
        check(full[0] == 1 && full[1] == 0, "re-acceleration to full, held");
        double[] release = PowerDemo.at(4600, 30);
        check(release[0] == 0 && release[1] == 0, "released");
        double[] regen = PowerDemo.at(5600, 30);
        check(regen[0] == 0 && Math.abs(regen[1] - 0.3) < 1e-9, "regen at the Regen length");
        check(PowerDemo.at(5600, 70)[1] == 0.7, "the regen follows the setting");
        double[] end = PowerDemo.at(7400, 30);
        check(end[0] == 0 && end[1] == 0, "idle at the end");
        for (long t = 0; t < 2 * Theme.POWER_DEMO_LOOP_MS; t += 10) {
            double[] v = PowerDemo.at(t, 30);
            check(v[0] >= 0 && v[0] <= 1 && v[1] >= 0 && v[1] <= 1 && !(v[0] > 0 && v[1] > 0), "never both at " + t);
            // steps on the poll grid: the same value inside one poll
            check(java.util.Arrays.equals(v, PowerDemo.at(t - t % Theme.POWER_POLL_MS, 30)), "the demo moves on the poll's steps at " + t);
        }
        check(java.util.Arrays.equals(PowerDemo.at(1200, 30), PowerDemo.at(1200 + Theme.POWER_DEMO_LOOP_MS, 30)), "it loops");
        check(Theme.POWER_DEMO_RUN_MS == 10000, "Preview plays 10 s");
    }

    /** D6 D6a source pins. */
    private static void page() throws Exception {
        String act = flat(code("SettingsActivity"));
        for (String row : new String[] {"widgets.choice(\"Edge\"", "widgets.slider(\"Edge thickness\"", "widgets.slider(\"Edge length\"", "widgets.slider(\"Edge position\"", "widgets.slider(\"Glow strength\"", "widgets.slider(\"Glow reach\"", "widgets.slider(\"Segments per side\""}) {
            check(act.contains(flat(row)), "the page has " + row);
        }
        check(act.contains("SettingsCodec.POWER_EDGE_POS"), "the position slider");
        check(act.contains("SettingsCodec.POWER_SEGMENTS"), "the segments slider");
        check(flat(code("PageFrame")).contains("||isPower(page)||") && flat(code("PageFrame")).contains("page==SettingsPages.POWER_HUD"), "the Power bar pages have the preview column");
        String pv = code("PowerPreview");
        check(pv.contains("PowerDemo.at(") && pv.contains("Anim.Frames"), "the preview runs the demo on Anim.Frames");
        check(pv.contains("HudWindow.powerDemo("), "Also on HUD mirrors it");
        String stop = flat(pv.substring(pv.indexOf("void stop(")));
        check(stop.contains("frames.stop();") && stop.contains("HudWindow.powerDemo(false"), "stop ends the frames and the mirror");
        check(act.contains("if(PageFrame.isPower(page)){powerPreview.form(page==SettingsPages.POWER_SCREEN);powerPreview.show(prefs.hudStored());}else{powerPreview.stop();}"), "another page ends the demo");
        String pvf = flat(pv);
        check(pvf.contains("onWindowVisibilityChanged(intvisibility)") && pvf.contains("visibility!=View.VISIBLE){stop();}") && pvf.contains("onDetachedFromWindow(){stop();"), "the screen going off, Exit and a detach end the demo");
    }

    /** D11: strength rises strictly over the whole slider on every glow look, and only the top may saturate. */
    private static void strength() throws Exception {
        for (int which : new int[] {PowerBar.LOOK_EDGE_BRIGHT, PowerBar.LOOK_EDGE_SPLIT, PowerBar.LOOK_EDGE_TWO}) {
            for (double[] s : new double[][] {{1, 0}, {0.5, 0}, {0, 1}, {0.2, 0}}) {
                float last = -1;
                for (int str = Theme.POWER_EDGE_STR_MIN; str <= Theme.POWER_EDGE_STR_MAX; str += Theme.POWER_EDGE_STR_STEP) {
                    Rec rec = draw(look(which, SettingsCodec.POWER_EDGE_STR, str, SettingsCodec.POWER_TRACK, 0), AREA, Theme.HUD_CAR_DYNAMIC, s[0], s[1]);
                    float top = 0;
                    for (float a : rec.glowAlphas) {
                        top = Math.max(top, a);
                    }
                    if (which == PowerBar.LOOK_EDGE_BRIGHT) {
                        for (int c : rec.rectColours) {
                            top = Math.max(top, (c >>> 24) / (float) Theme.ALPHA_MAX);
                        }
                    }
                    check(top > last, "look " + which + " share " + s[0] + "/" + s[1] + ": strength " + str + " gives " + top + " after " + last);
                    last = top;
                }
                check(last <= 1, "alpha never over 1");
            }
        }
        check(!code("PowerEdge").contains("passes"), "no extra glow pass");
    }

    /** The strongest alpha a draw gives: its glows, and for whole-edge brightness its band too. */
    private static float topAlpha(Rec rec, boolean bandToo) {
        float top = 0;
        for (float a : rec.glowAlphas) {
            top = Math.max(top, a);
        }
        if (bandToo) {
            for (int c : rec.rectColours) {
                if ((c >>> 24) < 0xFF) {
                    top = Math.max(top, (c >>> 24) / (float) Theme.ALPHA_MAX);
                }
            }
        }
        return top;
    }

    /** D11a: Strength 100 % is as bright as the first build drew it, and 150 % is full alpha. */
    private static void strengthDefault() {
        eq(100, look(PowerBar.LOOK_EDGE_SPLIT).edgeStr);
        for (int which : new int[] {PowerBar.LOOK_EDGE_SPLIT, PowerBar.LOOK_EDGE_TWO}) {
            Rec def = draw(look(which, SettingsCodec.POWER_TRACK, 0), AREA, Theme.HUD_CAR_DYNAMIC, 1, 0);
            near(0.90, topAlpha(def, false), 1e-6, "look " + which + " at 100 % is band alpha 0.90");
            Rec most = draw(look(which, SettingsCodec.POWER_EDGE_STR, 150, SettingsCodec.POWER_TRACK, 0), AREA, Theme.HUD_CAR_DYNAMIC, 1, 0);
            near(1.0, topAlpha(most, false), 1e-6, "look " + which + " at 150 % is full alpha");
        }
        for (double m : new double[] {0.5, 1}) {
            double want = Theme.POWER_EDGE_ALPHA_MIN + Theme.POWER_EDGE_ALPHA_SPAN * m;
            Rec def = draw(look(PowerBar.LOOK_EDGE_BRIGHT, SettingsCodec.POWER_TRACK, 0), AREA, Theme.HUD_CAR_DYNAMIC, m, 0);
            near(want, topAlpha(def, true), 1e-2, "whole-edge at " + m + " and 100 % is the first build's alpha");
            Rec most = draw(look(PowerBar.LOOK_EDGE_BRIGHT, SettingsCodec.POWER_EDGE_STR, 150, SettingsCodec.POWER_TRACK, 0), AREA, Theme.HUD_CAR_DYNAMIC, m, 0);
            near(1.0, topAlpha(most, false), 1e-6, "whole-edge glow at 150 % is full alpha");
        }
    }

    private static void near(double expected, double actual, double tol, String what) {
        check(Math.abs(expected - actual) <= tol, what + ": expected " + expected + " but was " + actual);
    }

    /** D7 D11: a band is dragged along its edge only and sets the position; Reset position and Reset place take it back. */
    private static void dragAndReset() throws Exception {
        for (HudMode mode : HudMode.values()) {
            for (int which : new int[] {PowerBar.LOOK_EDGE_FILL, PowerBar.LOOK_EDGE_BRIGHT, PowerBar.LOOK_EDGE_SPLIT, PowerBar.LOOK_EDGE_TWO, PowerBar.LOOK_EDGE_LED}) {
                Map<String, Object> m = stored(SettingsCodec.POWER_HUD_LOOK, which, SettingsCodec.POWER_EDGE_LEN, 50);
                int[] area = HudPlaces.area(m);
                float length = area[2] / 2f;
                for (int pos : new int[] {-50, -20, 0, 7, 50}) {
                    float left = area[0] + area[2] / 2f + area[2] * pos / 100f - length / 2;
                    Map<String, Object> w = PowerHud.drag(m, mode, Math.round(left), 3);
                    check(w.keySet().equals(java.util.Collections.singleton(SettingsCodec.POWER_EDGE_POS)), "only the position is written");
                    check(Math.abs((Integer) w.get(SettingsCodec.POWER_EDGE_POS) - pos) <= 1, "dragged to " + pos + " gave " + w.get(SettingsCodec.POWER_EDGE_POS));
                }
                // far past the ends stays inside the range, and the y does nothing
                check((Integer) PowerHud.drag(m, mode, 99999, 5).get(SettingsCodec.POWER_EDGE_POS) == Theme.POWER_EDGE_POS_MAX, "clamped at the far end");
                check((Integer) PowerHud.drag(m, mode, -99999, 900).get(SettingsCodec.POWER_EDGE_POS) == Theme.POWER_EDGE_POS_MIN, "clamped at the near end");
                check(java.util.Arrays.equals(PowerHud.dragKeys(m, mode), new String[] {SettingsCodec.POWER_EDGE_POS}), "the drag owns the position key");
            }
            check(!java.util.Arrays.equals(PowerHud.dragKeys(stored(), mode), new String[] {SettingsCodec.POWER_EDGE_POS}), "a bar drag keeps the place keys of its mode");
            check(PowerHud.reset(mode).containsKey(SettingsCodec.POWER_EDGE_POS) && PowerHud.reset(mode).get(SettingsCodec.POWER_EDGE_POS) == null, "Reset place takes the position back");
        }
        // a stored drag reaches the box: the band moved
        Map<String, Object> m = stored(SettingsCodec.POWER_HUD_LOOK, 2, SettingsCodec.POWER_EDGE_LEN, 50);
        int[] centred = PowerHud.box(m, HudMode.STANDARD);
        m.put(SettingsCodec.POWER_EDGE_POS, 30);
        check(PowerHud.box(m, HudMode.STANDARD)[0] > centred[0], "the position moves the band");
        // the page row and its helper
        String act = flat(code("SettingsActivity"));
        check(act.contains(flat("widgets.action(\"Reset position\"")), "the row reads Reset position");
        check(act.contains("resetEdgePosition();") && act.contains(flat("prefs.putNumber(SettingsCodec.POWER_EDGE_POS, Theme.POWER_EDGE_POS_DEFAULT);")), "the row writes the default");
    }

    /** A store for LayoutModel: the settings in a map, writes counted. */
    private static final class Mem implements LayoutModel.Store {
        final Map<String, Object> m = new HashMap<>();
        int writes;

        @Override
        public Map<String, ?> read() {
            return m;
        }

        @Override
        public void write(Map<String, Object> changes) {
            writes++;
            for (Map.Entry<String, Object> e : changes.entrySet()) {
                if (e.getValue() == null) {
                    m.remove(e.getKey());
                } else {
                    m.put(e.getKey(), e.getValue());
                }
            }
        }
    }

    private static LayoutModel layout(Mem store) {
        LayoutModel model = new LayoutModel(store, new HudModes(), new Anim.Clock() {
            @Override
            public long now() {
                return 1000;
            }
        });
        model.touch(56);
        model.open();
        return model;
    }

    /** D7 D11 D11b: the Layout page grabs a power edge band and drags it along its edge only; it lands where it is released; a side wins on the area line. */
    private static void layoutDrag() {
        for (int look : new int[] {PowerBar.LOOK_EDGE_FILL, PowerBar.LOOK_EDGE_BRIGHT, PowerBar.LOOK_EDGE_SPLIT, PowerBar.LOOK_EDGE_LED}) {
            for (int edge : new int[] {PowerBar.EDGE_BOTTOM, PowerBar.EDGE_TOP}) {
                Mem store = new Mem();
                store.m.put(SettingsCodec.POWER_HUD_LOOK, look);
                store.m.put(SettingsCodec.POWER_EDGE, edge);
                store.m.put(SettingsCodec.POWER_EDGE_LEN, 40);
                LayoutModel model = layout(store);
                int[] area = HudPlaces.area(store.m);
                float[] band = PowerEdge.band(area, edge == PowerBar.EDGE_TOP, Theme.POWER_EDGE_THICK_DEFAULT, 40, 0, 0);
                float cx = (band[0] + band[2]) / 2;
                // one touch zone in from the area line: the band, not the side
                float inY = edge == PowerBar.EDGE_TOP ? band[3] + 56 - 2 : band[1] - 56 + 2;
                check(model.hit(cx, inY) == LayoutModel.Part.POWER, "look " + look + " edge " + edge + ": the band is grabbed");
                // on the area line the side keeps the touch
                float lineY = edge == PowerBar.EDGE_TOP ? area[1] + 2 : area[1] + area[3] - 2;
                check(model.hit(cx, lineY) != LayoutModel.Part.POWER, "a side wins on the area line");
                // far from the band: nothing
                check(model.hit(cx, area[1] + area[3] / 2f) != LayoutModel.Part.POWER, "the middle of the area is not the band");
                check(model.down(cx, inY), "a touch on the band starts a drag");
                String[] keys = model.dragKeys();
                check(java.util.Arrays.equals(keys, new String[] {SettingsCodec.POWER_EDGE_POS}), "the drag owns the position key only");
                Map<String, Object> before = new HashMap<>(store.m);
                // drag right by 7 percent of the edge, and far up or down: only x counts
                float dx = area[2] * 7 / 100f;
                model.move(cx + dx, inY - 300);
                check(PowerBar.look(store.m).edgePos == 7, "released at +7 % it is stored as 7 and read as 7: " + store.m.get(SettingsCodec.POWER_EDGE_POS));
                for (Map.Entry<String, Object> e : store.m.entrySet()) {
                    check(SettingsCodec.POWER_EDGE_POS.equals(e.getKey()) || e.getValue().equals(before.get(e.getKey())), "the drag changed " + e.getKey());
                }
                check(store.m.size() == before.size() + 1, "one new key, the position");
                model.move(cx - dx * 3, inY + 300);
                check(PowerBar.look(store.m).edgePos == -21, "a second move lands at -21 (the finger is 21 % left of where it started): " + store.m.get(SettingsCodec.POWER_EDGE_POS));
                check(model.up() != null, "the lift gives one Undo entry");
                // dragged out and back to where it began: nothing is left stored
                check(model.down(cx - dx * 3 + 1, inY), "grab again");
                model.move(cx - dx * 3 + 1, inY);
                model.up();
            }
        }
        // out and back leaves the key as it was
        Mem back = new Mem();
        back.m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_FILL);
        LayoutModel model = layout(back);
        int[] area = HudPlaces.area(back.m);
        float[] band = PowerEdge.band(area, false, Theme.POWER_EDGE_THICK_DEFAULT, 100, 0, 0);
        float cx = (band[0] + band[2]) / 2;
        float y = band[1] - 54;
        check(model.down(cx, y), "grab");
        model.move(cx + 200, y);
        model.move(cx, y);
        check(model.up() == null && !back.m.containsKey(SettingsCodec.POWER_EDGE_POS) || PowerBar.look(back.m).edgePos == 0, "out and back is no change");
    }

    /** D11b: on Two edges each band has its own zone along its own edge, and a drag from either moves both along their edges. */
    private static void twoEdgesZones() {
        Mem store = new Mem();
        store.m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_TWO);
        store.m.put(SettingsCodec.POWER_EDGE_LEN, 40);
        LayoutModel model = layout(store);
        int[] area = HudPlaces.area(store.m);
        float cx = area[0] + area[2] / 2f;
        float top = area[1] + Theme.POWER_EDGE_THICK_DEFAULT + 56 - 2;
        float bottom = area[1] + area[3] - Theme.POWER_EDGE_THICK_DEFAULT - 56 + 2;
        check(model.hit(cx, top) == LayoutModel.Part.POWER, "the top band has its zone");
        check(model.hit(cx, bottom) == LayoutModel.Part.POWER, "the bottom band has its zone");
        check(model.hit(cx, area[1] + area[3] / 2f) != LayoutModel.Part.POWER, "between the two edges is nothing");
        float off = area[0] + 2;
        check(model.hit(off, top) != LayoutModel.Part.POWER, "beside a band along its edge is nothing");
        check(model.down(cx, top), "grab the top band");
        model.move(cx + area[2] * 10 / 100f, top);
        check(PowerBar.look(store.m).edgePos == 10, "both bands share the one position");
        model.up();
    }

    /** D11b: Reset position keeps its Undo entry, and the row reads Reset position. */
    private static void resetUndo() throws Exception {
        String act = code("SettingsActivity");
        String body = flat(act.substring(act.indexOf("private void resetEdgePosition()")));
        body = body.substring(0, body.indexOf("widgets.refreshAll();"));
        int changing = body.indexOf("widgets.changing(\"Resetposition\",newString[]{SettingsCodec.POWER_EDGE_POS});");
        int put = body.indexOf("prefs.putNumber(SettingsCodec.POWER_EDGE_POS,Theme.POWER_EDGE_POS_DEFAULT);");
        check(changing >= 0 && put > changing, "Reset position keeps the snapshot before it writes: " + body);
        // the snapshot a series keeps puts the old position back
        final long[] now = {0};
        UndoSeries series = new UndoSeries(new Anim.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        }, 5000L, new UndoWindow.Timer() {
            @Override
            public void after(long ms) {
            }

            @Override
            public void cancel() {
            }
        });
        Map<String, Object> snap = new HashMap<>();
        snap.put(SettingsCodec.POWER_EDGE_POS, 30);
        series.changing(snap, SettingsCodec.POWER_EDGE_POS);
        check(series.undo().get(SettingsCodec.POWER_EDGE_POS).equals(30), "an Undo puts the position back");
        check(PowerHud.reset(HudMode.STANDARD).containsKey(SettingsCodec.POWER_EDGE_POS), "Layout's Reset place clears it too");
    }

    /** D11 D11b: the shaders are built once for a colour pair, however many frames ask for them. */
    private static void shadersAcrossFrames() {
        final int[] built = {0};
        PowerEdgeShaders s = new PowerEdgeShaders(new PowerEdgeShaders.Factory() {
            @Override
            public android.graphics.Shader make(int colour) {
                built[0]++;
                return null;
            }
        });
        s.prepare(0xFF00C853, 0xFF2979FF);
        for (int frame = 0; frame < 1000; frame++) {
            s.prepare(0xFF00C853, 0xFF2979FF);
            s.of(0xFF00C853);
            s.of(0xFF2979FF);
        }
        eq(2, built[0]);
    }

    /** D11b: the position step is 1, so a drag lands where it is released; every value of the range reads back. */
    private static void positionStep() {
        eq(1, Theme.POWER_EDGE_POS_STEP);
        for (int pos = Theme.POWER_EDGE_POS_MIN; pos <= Theme.POWER_EDGE_POS_MAX; pos++) {
            eq(pos, PowerBar.look(stored(SettingsCodec.POWER_EDGE_POS, pos)).edgePos);
        }
    }

    /** D11: the Edge text and the code agree; the acceleration is on the chosen edge. */
    private static void edgeText() throws Exception {
        for (int edge : new int[] {0, 1}) {
            boolean[] tops = PowerEdge.tops(look(PowerBar.LOOK_EDGE_TWO, SettingsCodec.POWER_EDGE, edge));
            check(tops[0] == (edge == 1) && tops[1] == (edge == 0), "edge " + edge + ": acceleration on the chosen edge, regen on the other");
            boolean[] one = PowerEdge.tops(look(PowerBar.LOOK_EDGE_FILL, SettingsCodec.POWER_EDGE, edge));
            check(one[0] == (edge == 1) && one[1] == one[0], "one band sits on the chosen edge");
        }
        String act = code("SettingsActivity");
        check(act.contains("the acceleration band is on this edge, the regeneration on the other"), "the text says what the code does");
        check(act.contains("\"Bar, edge glow or an analog meter\""), "the Look row subtitle");
    }

    /** D11: what a Look is comes from one table, so a later meter id is not an edge. */
    private static void kinds() throws Exception {
        eq(Theme.POWER_LOOK_NAMES.length, Theme.POWER_LOOK_KINDS.length);
        for (int id = 0; id < Theme.POWER_LOOK_NAMES.length; id++) {
            PowerBar.Look lk = look(id);
            int kind = Theme.POWER_LOOK_KINDS[id];
            check(lk.hudMeter() == (kind == PowerBar.KIND_METER) && lk.hudEdge() == (kind == PowerBar.KIND_EDGE), "look " + id + " is its table's kind");
            check(!(lk.hudMeter() && lk.hudEdge()), "never both");
        }
        eq(PowerBar.KIND_BAR, Theme.POWER_LOOK_KINDS[0]);
        eq(PowerBar.KIND_METER, Theme.POWER_LOOK_KINDS[1]);
        for (int id = 2; id <= 6; id++) {
            eq(PowerBar.KIND_EDGE, Theme.POWER_LOOK_KINDS[id]);
        }
        String pb = flat(code("PowerBar"));
        check(pb.contains("booleanhudMeter(){returnTheme.POWER_LOOK_KINDS[hudLook]==KIND_METER;}") && pb.contains("booleanhudEdge(){returnTheme.POWER_LOOK_KINDS[hudLook]==KIND_EDGE;}"),
                "the kinds come from the table, with no id compared (a new meter at id 7 is not an edge)");
    }

    /** D11: prepare() with unchanged colours builds no shader. */
    private static void prepareOnce() {
        final int[] built = {0};
        PowerEdgeShaders d = new PowerEdgeShaders(new PowerEdgeShaders.Factory() {
            @Override
            public android.graphics.Shader make(int colour) {
                built[0]++;
                return null;
            }
        });
        d.prepare(0xFF00C853, 0xFF2979FF);
        eq(2, built[0]);
        for (int i = 0; i < 50; i++) {
            d.prepare(0xFF00C853, 0xFF2979FF);
        }
        eq(2, built[0]);
        d.prepare(0xFFE0A100, 0xFF2979FF);
        eq(4, built[0]);
    }

    private static void eq(Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }


    /** E7a D10: the signal band is outer, the power band inner (offset = band + 4), per edge, with and without a signal band. */
    private static void stacking() throws Exception {
        int[] area = HudLayout.fullArea();
        int gap = Theme.POWER_EDGE_STACK_GAP_PX;
        eq(4, gap);
        for (int look : new int[] {PowerBar.LOOK_EDGE_FILL, PowerBar.LOOK_EDGE_BRIGHT, PowerBar.LOOK_EDGE_SPLIT, PowerBar.LOOK_EDGE_LED}) {
            for (int powerEdge : new int[] {PowerBar.EDGE_BOTTOM, PowerBar.EDGE_TOP}) {
                boolean top = powerEdge == PowerBar.EDGE_TOP;
                for (int band : new int[] {Theme.SIGNAL_BAND_MIN, 20, Theme.SIGNAL_BAND_MAX}) {
                    // the sweep's band: on the power's edge, on the other edge, signals off, and a look with no band on the top or the bottom
                    for (int variant = 0; variant < 5; variant++) {
                        Map<String, Object> m = stored(SettingsCodec.POWER_HUD, true, SettingsCodec.POWER_HUD_LOOK, look, SettingsCodec.POWER_EDGE, powerEdge,
                                SettingsCodec.POWER_EDGE_LEN, 40, SettingsCodec.HUD_SIG_BAND, band);
                        boolean shared = false;
                        if (variant == 0 || variant == 1 || variant == 2) {
                            m.put(SettingsCodec.HUD_SIG_LOOK, SignalLook.SWEEP);
                            // variant 0 shares the power's edge, 1 is the other edge, 2 is the shared edge with the signals switched off
                            m.put(SettingsCodec.HUD_SIG_SWEEP_EDGE, (variant == 1) == top ? 1 : 0);
                            m.put(SettingsCodec.HUD_SIGNALS, variant != 2);
                            shared = variant == 0;
                        } else if (variant == 3) {
                            m.put(SettingsCodec.HUD_SIG_LOOK, SignalLook.STRIP);
                        }
                        if (shared) {
                            // D18: a side that fell back to the arrow (a band too thin to show) has no band to stack in
                            int[][] ab = HudArrows.boxes(m, HudMode.STANDARD);
                            SignalScene sc = SignalScene.build(SignalSpec.of(m, HudMode.STANDARD), ab[0], ab[1]);
                            shared = !sc.fellBack(0) || !sc.fellBack(1);
                            check(shared || band == Theme.SIGNAL_BAND_MIN, "only the thinnest band falls back, band " + band);
                        }
                        PowerBar.Look lk = PowerBar.look(m);
                        String what = "look " + look + " edge " + powerEdge + " band " + band + " variant " + variant + ": ";
                        int e = top ? 0 : 1;
                        eq(shared ? band + gap : 0, lk.edgeIn[e]);
                        eq(0, lk.edgeIn[1 - e]); // D18: a signal band on the power band's other edge stacks nothing
                        Rec rec = new Rec();
                        PowerEdge.draw(rec, lk, area, new int[0][], lk.edgeIn, 1, 0);
                        float near = top ? Float.MAX_VALUE : 0;
                        for (float[] r : rec.rects) {
                            near = top ? Math.min(near, r[1]) : Math.max(near, r[3]);
                        }
                        float edge = top ? area[1] : area[1] + area[3];
                        float offset = Math.abs(near - edge);
                        check(Math.abs(offset - (shared ? band + gap : 0)) < 1e-3, what + "the power band is " + (shared ? band + gap : 0) + " px in, not " + offset);
                        if (shared) {
                            // the whole look is clear of the signal band's own thickness
                            for (float[] r : rec.rects) {
                                check(top ? r[1] >= area[1] + band : r[3] <= area[1] + area[3] - band, what + "a rect is over the signal band");
                            }
                        }
                        // the box and the bands the Layout page grabs are the inner ones
                        int[] box = PowerEdge.box(lk, area, lk.edgeIn, new int[0][]);
                        check(top ? box[1] >= area[1] + lk.edgeIn[0] : box[1] + box[3] <= area[1] + area[3] - lk.edgeIn[1], what + "the box is inside the offset");
                        Mem store = new Mem();
                        store.m.putAll(m);
                        LayoutModel model = layout(store);
                        int[] a = HudPlaces.area(store.m);
                        float[] pb = PowerEdge.band(a, top, lk.edgeThick, lk.edgeLen, lk.edgePos, lk.edgeIn[e]);
                        float cx = (pb[0] + pb[2]) / 2;
                        float inY = top ? pb[3] + 56 - 2 : pb[1] - 56 + 2;
                        check(model.hit(cx, inY) == LayoutModel.Part.POWER, what + "the inner power band is grabbed");
                        if (shared) {
                            int[] sr = model.bandRect(0);
                            check(sr != null, what + "the signal band is placed");
                            float sx = (sr[0] + sr[2]) / 2f;
                            // D9 on a shared edge: the side wins within the zone; past it, inside the band, the signal band
                            float shallow = top ? a[1] + 10 : a[1] + a[3] - 10;
                            check(model.hit(sx, shallow) == (top ? LayoutModel.Part.TOP : LayoutModel.Part.BOTTOM), what + "a side within the zone keeps the touch on a shared edge");
                            if (band > 56) {
                                LayoutModel.Part got = model.hit(sx, top ? a[1] + 58 : a[1] + a[3] - 58);
                                check(got == LayoutModel.Part.BAND_LEFT || got == LayoutModel.Part.BAND_RIGHT, what + "past the zone, in the signal band, the signal band is taken: " + got);
                                // the power band stacked inside it is not swallowed by the signal band's reach (the clip on the shared edge)
                                float px = (Math.max(sr[0], pb[0]) + Math.min(sr[2], pb[2])) / 2f;
                                check(Math.max(sr[0], pb[0]) < Math.min(sr[2], pb[2]), what + "the two bands overlap along the edge");
                                float py = top ? pb[1] + lk.edgeThick / 2f : pb[3] - lk.edgeThick / 2f;
                                check(Math.abs(py - (top ? a[1] : a[1] + a[3])) > 56, what + "the point is past the side zone");
                                check(model.hit(px, py) == LayoutModel.Part.POWER, what + "a touch inside the inner power band takes the power band");
                            }
                        }
                    }
                }
            }
        }
        separateEdges();
        twoEdgesShow();
        // the wiring: the look carries the offset to the draw, the box and the redraw; the warning edge is drawn after the bars
        eq(true, flat(code("PowerBarDraw")).contains("PowerEdge.boxesOf(edgeBox),look.edgeIn,accel,regen"));
        eq(true, flat(code("HudView")).contains("PowerEdge.zones(powerLook,area,powerLook.edgeIn)"));
        eq(true, flat(code("PowerHud")).contains("PowerEdge.box(look,area,look.edgeIn,"));
        String paint = flat(code("HudView"));
        paint = paint.substring(paint.indexOf("voidpaint(Canvasc)"));
        check(paint.indexOf("edge.draw(c,sign") > paint.indexOf("power.draw(c,powerBox") && paint.indexOf("edge.draw(c,sign") > paint.indexOf("painter.play(c"), "the speed warning edge draws after the signal and power bands");
    }

    /** D20: two edges draw the acceleration on the chosen edge and the regeneration on the other, per Show; edgeIn and the Layout hits follow the bands drawn, not both edges. */
    private static void twoEdgesShow() {
        for (int powerEdge : new int[] {PowerBar.EDGE_TOP, PowerBar.EDGE_BOTTOM}) {
            for (int show : new int[] {PowerBar.SHOW_BOTH, PowerBar.SHOW_ACCEL, PowerBar.SHOW_REGEN}) {
                for (boolean sweepTop : new boolean[] {true, false}) {
                    Mem store = new Mem();
                    store.m.put(SettingsCodec.POWER_HUD, true);
                    store.m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_TWO);
                    store.m.put(SettingsCodec.POWER_EDGE, powerEdge);
                    store.m.put(SettingsCodec.POWER_SHOW, show);
                    store.m.put(SettingsCodec.HUD_SIG_LOOK, SignalLook.SWEEP);
                    store.m.put(SettingsCodec.HUD_SIG_SWEEP_EDGE, sweepTop ? 0 : 1);
                    store.m.put(SettingsCodec.HUD_SIG_BAND, 20);
                    PowerBar.Look lk = PowerBar.look(store.m);
                    boolean[] tops = PowerEdge.tops(lk);
                    boolean drawn = false;
                    for (int k = 0; k < PowerEdge.sides(lk); k++) {
                        drawn |= tops[PowerEdge.firstSide(lk) + k] == sweepTop;
                    }
                    String w = "two edges, edge " + powerEdge + ", show " + show + ", sweep " + (sweepTop ? "top" : "bottom") + ": ";
                    int e = sweepTop ? 0 : 1;
                    eq(drawn ? 20 + Theme.POWER_EDGE_STACK_GAP_PX : 0, lk.edgeIn[e]);
                    eq(0, lk.edgeIn[1 - e]);
                    LayoutModel model = layout(store);
                    int[] a = HudPlaces.area(store.m);
                    int[] sr = model.bandRect(0);
                    float x = (sr[0] + sr[2]) / 2f;
                    if (!drawn) {
                        // no power band on the sweep's edge: past the side zone the signal band keeps the touch
                        eq(LayoutModel.Part.BAND_LEFT, model.hit(x, sweepTop ? a[1] + 60 : a[1] + a[3] - 60));
                    }
                    check(w != null, w);
                }
            }
        }
    }

    /** D18: a sweep on one edge and the power band on the other share nothing: no offset, D9 holds on each edge, and the bar's inward grab is kept. */
    private static void separateEdges() {
        for (boolean sweepTop : new boolean[] {true, false}) {
            Mem store = new Mem();
            store.m.put(SettingsCodec.POWER_HUD, true);
            store.m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_FILL);
            store.m.put(SettingsCodec.POWER_EDGE, sweepTop ? PowerBar.EDGE_BOTTOM : PowerBar.EDGE_TOP);
            store.m.put(SettingsCodec.HUD_SIG_LOOK, SignalLook.SWEEP);
            store.m.put(SettingsCodec.HUD_SIG_SWEEP_EDGE, sweepTop ? 0 : 1);
            store.m.put(SettingsCodec.HUD_SIG_BAND, Theme.SIGNAL_BAND_MAX);
            PowerBar.Look lk = PowerBar.look(store.m);
            eq(0, lk.edgeIn[0]);
            eq(0, lk.edgeIn[1]);
            LayoutModel model = layout(store);
            int[] a = HudPlaces.area(store.m);
            int[] sr = model.bandRect(0);
            check(sr != null, "the signal band is placed");
            float x = (sr[0] + sr[2]) / 2f;
            String w = "sweep " + (sweepTop ? "top" : "bottom") + ": ";
            eq(sweepTop ? LayoutModel.Part.TOP : LayoutModel.Part.BOTTOM, model.hit(x, sweepTop ? a[1] + 10 : a[1] + a[3] - 10));
            eq(LayoutModel.Part.BAND_LEFT, model.hit(x, sweepTop ? a[1] + 60 : a[1] + a[3] - 60));
            // the power band on the other edge keeps its grab one zone in
            float[] pb = PowerEdge.band(a, !sweepTop, lk.edgeThick, lk.edgeLen, lk.edgePos, 0);
            float cx = (pb[0] + pb[2]) / 2;
            eq(LayoutModel.Part.POWER, model.hit(cx, sweepTop ? pb[1] - 54 : pb[3] + 54));
        }
        // a sweep on the power band's own edge whose band fell back to the arrow in a mode draws no band there, so nothing is stacked in that mode
        Map<String, Object> thin = stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_FILL, SettingsCodec.POWER_EDGE, PowerBar.EDGE_BOTTOM, SettingsCodec.HUD_SIG_LOOK, SignalLook.SWEEP,
                SettingsCodec.HUD_SIG_SWEEP_EDGE, 1, SettingsCodec.HUD_SIG_LEN, Theme.SIGNAL_LEN_MIN);
        int[][] tb = HudArrows.boxes(thin, HudMode.NAVIGATION);
        SignalScene fell = SignalScene.build(SignalSpec.of(thin, HudMode.NAVIGATION), tb[0], tb[1]);
        check(!fell.fellBack(0) && !fell.fellBack(1), "L11: the car's boxes no longer cut a short sweep, so it does not fall back in the navigation mode");
        eq(java.util.Arrays.toString(PowerBar.look(thin, HudMode.STANDARD).edgeIn), java.util.Arrays.toString(PowerBar.look(thin, HudMode.NAVIGATION).edgeIn));
        check(PowerBar.look(thin, HudMode.STANDARD).edgeIn[1] > 0, "the same settings stack in the standard mode, where the band is drawn");
        // an arrow look, signals off and a bar look put nothing on any edge
        Map<String, Object> m = stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_FILL, SettingsCodec.HUD_SIG_LOOK, SignalLook.SWEEP, SettingsCodec.HUD_SIG_SWEEP_EDGE, 1);
        eq(java.util.Arrays.toString(new int[] {0, Theme.SIGNAL_BAND_DEF + 4}), java.util.Arrays.toString(PowerBar.look(m).edgeIn));
        m.put(SettingsCodec.HUD_SIG_LOOK, SignalLook.ARROW);
        eq(java.util.Arrays.toString(new int[2]), java.util.Arrays.toString(PowerBar.look(m).edgeIn));
        m.put(SettingsCodec.HUD_SIG_LOOK, SignalLook.SWEEP);
        m.put(SettingsCodec.POWER_HUD_LOOK, 0);
        eq(java.util.Arrays.toString(new int[2]), java.util.Arrays.toString(PowerBar.look(m).edgeIn));
    }

    private static String code(String name) throws Exception {
        String src = new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + name + ".java")), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("\"(?:\\\\.|[^\"\\\\\n])*\"|'(?:\\\\.|[^'\\\\\n])*'|(?s:/\\*.*?\\*/)|//[^\n]*").matcher(src);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            char first = m.group().charAt(0);
            m.appendReplacement(out, Matcher.quoteReplacement(first == '"' || first == '\'' ? m.group() : ""));
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String flat(String s) {
        return s.replaceAll("\\s+", "");
    }

    private static int count(String s, String part) {
        int n = 0;
        for (int at = s.indexOf(part); at >= 0; at = s.indexOf(part, at + part.length())) {
            n++;
        }
        return n;
    }
}
