package com.zkerhub.link.app;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain-JVM tests for the A4 HUD sign (DECISIONS S53, S54, refuter-47 H-R1 to H-R15): the layout and clamp, the sign
 * proportions, the shared sign state, the redraw gate, the fixed HUD colours and the HUD window params. The Android
 * classes are stubs that throw here, so the parts that need a display are listed as SKIPPED in the builder report.
 */
public final class HudTests {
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
        run("hud sizes: 100 % is 180 px, 60 % is 108 px, 10 % is 18 px and fits the height (S54 item 4, S95, S98)", HudTests::sizes);
        run("hud clamp: extent plus position stays inside 1440x480 at every size and position (H6, H-R6)", HudTests::clampEverywhere);
        run("hud clamp: 0 % touches the left and top, 100 % the right and bottom; stored values are clamped", HudTests::edges);
        run("hud arrows: one step is 1 %, a hold stops at the clamp (H7, H-R12)", HudTests::arrows);
        run("hud presets and defaults sit inside their ranges and set the sliders (H8); the Across presets and the factory outline are gone (S154, S155)", HudTests::presets);
        run("hud places J1-J9: four gear-based places, every mode, size 10/45/60/70/100, insets default/0/300; the car view, the seam, re-apply, release (S154, S154c)", HudTests::places);
        run("hud rework 1 (refuter 217 p3 p4 p10): moving, the Too large check and the route items are pinned whole, with the cases that matter", HudTests::reworkPins);
        run("hud car tables J10 J16 J18: per-state rows on the display, named, one source for the places and the Layout layer (S157, S157a)", HudTests::carTables);
        run("hud range: Across and Down run 0-100 %, the box stays on the display, Reset gives 0/45 (S112, S142)", HudTests::fullRange);
        run("hud area: default insets are left 110, top 0, right 112, bottom 138 (S102, S128, S128a, S128b, S142)", HudTests::areaDefaults);
        run("hud area: each inset runs 0-300 px in 2 px steps, and two big insets never cross (S103)", HudTests::areaRanges);
        run("hud area: the edge is drawn inside the insets, at the default and the extreme insets (S100)", HudTests::edgeInside);
        run("hud area: the sign box stays inside the area at 0/0 and 100/100, sizes 10 and 100, insets 0 and 300 (S103)", HudTests::signInside);
        run("hud area: four stored keys, in the HUD section and in Reset, four sliders with minus and plus, a Reset area (S103)", HudTests::areaStored);
        run("hud area: the sign shrinks with its box in a small area (refuter 144 plant 2)", HudTests::diameterScales);
        run("hud area: window, service, page and painter pass the area on (refuter 144 plants 1, 3, 4, 5; whole-body pins, Android blocks a run)", HudTests::areaWired);
        run("hud border: on while the page is open, lingers after, one timer, nothing carried over (S117a rows 1, 2, 7, 8, 15; refuter 150 items 3, 10)", HudTests::borderStates);
        run("hud border: the window is the whole display while the lines show and the sign does not move (S117a rows 3, refuter 150 item 1)", HudTests::borderWindow);
        run("hud border: a window is kept for the border when the sign is off or hidden (refuter 150 item 2)", HudTests::borderWindowWanted);
        run("hud border: labels show the slider's value, 'B 300 -> 120' when clamped (S117b row 12)", HudTests::borderLabels);
        run("hud border: the eight labels never overlap and stay on the display at 2401 inset combinations (S117b row 12)", HudTests::borderPlacement);
        run("hud border: every label stays whole inside the default visible area at 2401 inset combinations (S128)", HudTests::borderLabelsVisible);
        run("hud border: the guide colour is 3:1 against black; the linger time is in Theme (S117b row 13)", HudTests::borderColour);
        run("hud border: wiring of the drive window, the page, the timer, Settings and the drawing (S117a rows 3-11, 15; refuter 150 items 2-4, 6, 9-11; whole-body pins)", HudTests::borderWired);
        run("car graphics wiring: refresh reads the car, onPause ends the check, every tap reads first, markers stay inside by their drawn stroke (S130)", HudTests::carWiring);
        run("screen check view: every method onDraw reaches is pinned whole, the ruler numbers sit inside the tick (refuter 144, 148)", HudTests::checkView);
        run("hud sign: three digits fit the ring at every preset from 10 % to 100 %, dash and default mark too (H13, H-R5)", HudTests::digitsFit);
        run("sign: the idle ring is red on the screen (day and night) and on the HUD (S75)", HudTests::idleRingRed);
        run("hud sign: proportions follow the mockup CSS and the glow fits the drawn box (S54 item 1)", HudTests::proportions);
        run("hud colours: fixed black, white and red; day or night never changes them (H14, H-R9)", HudTests::fixedColours);
        run("hud state: rail and HUD get the very same SignState (H11, H-R7)", HudTests::oneState);
        run("S132a: each corner shows its own pair, from the placement function", HudTests::cornerPairs);
        run("hud redraw: 10 s of idle ticks and fixes ask for 0 redraws; a real change asks for one (H15, H-R8)", HudTests::idle);
        run("hud display: only an exact 1440x480 display other than the centre screen is the HUD (H1, H-R4)", HudTests::pick);
        run("hud window: overlay type, not focusable, not touchable, never keep-screen-on (S54 item 2, H-R10)", HudTests::windowParams);
        run("hud timing: holding repeats after 400 ms, 10 a second (H7)", HudTests::timing);
        run("hud rules: no virtual display, projection, brightness or Presentation is allowed (H16, H-R14)", HudTests::allowlist);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " hud cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   hud " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL hud " + name + ": " + t);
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

    private static void near(double expected, double actual, double tol, String what) {
        if (Math.abs(expected - actual) > tol) {
            throw new AssertionError(what + ": expected " + expected + " +/- " + tol + " but was " + actual);
        }
    }

    /* ------------------------------------------------------------------ layout */

    static void sizes() {
        near(180, HudLayout.diameter(100), 1e-4, "100 %");
        near(108, HudLayout.diameter(60), 1e-4, "60 %");
        near(18, HudLayout.diameter(10), 1e-4, "10 % (S95)");
        check(HudLayout.extent(100) < 480, "extent at 100 % is " + HudLayout.extent(100));
        // The extent is the largest sign (Larger sign), plus a glow and a shake on each side (B-3, K27)
        eq((int) Math.ceil(180 * (1.3 + 2 * 0.134 + 2 * 0.04)), HudLayout.extent(100));
        // Outside the range a size is clamped: 10 % is the least and 100 % the most (S95, S98)
        eq(HudLayout.extent(10), HudLayout.extent(1));
        eq(HudLayout.extent(100), HudLayout.extent(400));
    }

    static void clampEverywhere() {
        int cases = 0;
        for (int size = 10; size <= 100; size++) {
            int e = HudLayout.extent(size);
            // D26 fault 4: the ring is inside the display, and the box may pass it by its own margin (the larger sign, glow and shake room)
            for (int x = -10; x <= 110; x++) {
                int left = HudLayout.left(x, size);
                check(left >= 0 && left + e <= 1440, "x " + x + " size " + size + " left " + left + " extent " + e);
                int top = HudLayout.top(x, size);
                check(top >= 0 && top + e <= 480, "y " + x + " size " + size + " top " + top + " extent " + e);
                cases++;
            }
            // What is drawn never reaches past the box the window has (the glow is the widest part)
            check(SignRenderer.reach(e) <= e / 2f + 1e-3f, "glow reach " + SignRenderer.reach(e) + " in box " + e);
        }
        check(cases > 10000, "cases " + cases);
        // Shrinking and growing after a position was stored: the same percentages stay inside
        int x = 100;
        for (int size : new int[] {100, 10, 100, 60, 10}) {
            int e = HudLayout.extent(size);
            check(HudLayout.left(x, size) + e <= 1440 && HudLayout.top(x, size) + e <= 480, "re-clamped at " + size);
        }
    }

    static void areaDefaults() {
        eq(0, Theme.HUD_INSET_TOP);
        eq(110, Theme.HUD_INSET_LEFT);
        eq(112, Theme.HUD_INSET_RIGHT);
        eq(138, Theme.HUD_INSET_BOTTOM);
        int[] a = HudLayout.area(Theme.HUD_INSET_LEFT, Theme.HUD_INSET_TOP, Theme.HUD_INSET_RIGHT, Theme.HUD_INSET_BOTTOM);
        eq(110, a[0]);
        eq(0, a[1]);
        eq(1218, a[2]);
        eq(342, a[3]);
    }

    static void areaRanges() {
        eq(0, Theme.HUD_INSET_MIN);
        eq(300, Theme.HUD_INSET_MAX);
        eq(2, Theme.HUD_INSET_STEP);
        eq(0, HudLayout.clampInset(-5));
        eq(300, HudLayout.clampInset(999));
        eq(110, HudLayout.clampInset(111));
        eq(298, HudLayout.clampInset(299));
        for (int l = 0; l <= 300; l += 2) {
            for (int t = 0; t <= 300; t += 2) {
                int[] a = HudLayout.area(l, t, 300 - l, 300 - t);
                check(a[2] >= Theme.HUD_AREA_MIN_PX && a[3] >= Theme.HUD_AREA_MIN_PX, "area never gets smaller than the minimum");
                check(a[0] >= 0 && a[1] >= 0 && a[0] + a[2] <= 1440 && a[1] + a[3] <= 480, "area stays on the display");
            }
        }
        int[] crossed = HudLayout.area(300, 300, 300, 300);
        eq(300, crossed[0]);
        eq(300, crossed[1]);
        eq(Theme.HUD_AREA_MIN_PX, crossed[3]);
    }

    static void edgeInside() {
        int[][] insets = {{110, 20, 108, 156}, {0, 0, 0, 0}, {300, 300, 300, 300}, {300, 0, 0, 300}, {2, 2, 2, 2}};
        for (int[] in : insets) {
            int[] a = HudLayout.area(in[0], in[1], in[2], in[3]);
            for (WarningLook.Where where : WarningLook.Where.values()) {
                for (WarningLook.Style style : WarningLook.Style.values()) {
                    for (int strength : new int[] {0, 50, 100}) {
                        for (EdgeGeometry.Piece p : EdgeGeometry.pieces(where, style, strength, a[2], a[3])) {
                            if (p.type == EdgeGeometry.CORNER) {
                                continue; // a corner's circle is clipped to the area when drawn (EdgePainter.draw)
                            }
                            check(a[0] + p.left >= a[0] && a[1] + p.top >= a[1] && a[0] + p.right <= a[0] + a[2]
                                    && a[1] + p.bottom <= a[1] + a[3], "piece inside the area " + java.util.Arrays.toString(in));
                        }
                    }
                }
            }
        }
    }

    static void signInside() {
        for (int inset : new int[] {0, 300}) {
            int[] a = HudLayout.area(inset, inset, inset, inset);
            for (int size : new int[] {10, 100}) {
                int e = HudLayout.extent(size, a);
                check(e <= a[2] && e <= a[3], "extent " + e + " fits the area " + java.util.Arrays.toString(a));
                for (int[] p : new int[][] {{0, 0}, {100, 100}, {0, 100}, {100, 0}}) {
                    int l = HudLayout.left(p[0], size, a);
                    int t = HudLayout.top(p[1], size, a);
                    String at = " at " + p[0] + "/" + p[1] + " size " + size + " insets " + inset;
                    int mg = HudLayout.margin(size, a);
                    check(l + mg >= a[0] && l + e - mg <= a[0] + a[2], "left" + at + ": " + l + "+" + e);
                    check(t + mg >= a[1] && t + e - mg <= a[1] + a[3], "top" + at + ": " + t + "+" + e);
                    int[] w = HudLayout.window(false, false, p[0], p[1], size, a);
                    eq(l, w[0]);
                    eq(t, w[1]);
                    int[] full = HudLayout.window(true, false, p[0], p[1], size, a);
                    eq(l, full[4]);
                    eq(t, full[5]);
                }
                check(HudLayout.diameter(size, a) <= HudLayout.diameter(size) + 1e-4, "the sign never grows to fit");
            }
        }
        // At 0 / 0 and 100 / 100 with the default insets the box touches the area's corners
        int[] d = HudLayout.area(110, 20, 108, 156);
        int e = HudLayout.extent(100, d);
        int md = HudLayout.margin(100, d);
        eq(Math.max(0, 110 - md), HudLayout.left(0, 100, d));
        eq(Math.max(0, 20 - md), HudLayout.top(0, 100, d));
        eq(Math.min(1440 - e, 110 + 1222 - e + md), HudLayout.left(100, 100, d));
        eq(Math.min(480 - e, 20 + 304 - e + md), HudLayout.top(100, 100, d));
    }

    static void diameterScales() {
        int[] small = HudLayout.area(300, 0, 300, 300);
        for (int size : new int[] {10, 60, 100}) {
            for (int[] a : new int[][] {small, HudLayout.area(110, 20, 108, 156), HudLayout.fullArea()}) {
                float cut = HudLayout.extent(size, a) / (float) HudLayout.extent(size);
                near(HudLayout.diameter(size) * cut, HudLayout.diameter(size, a), 1e-3, "diameter follows the box, size " + size);
                check(HudLayout.diameter(size, a) <= HudLayout.extent(size, a), "the sign fits its box, size " + size);
            }
        }
        check(HudLayout.diameter(100, small) < HudLayout.diameter(100), "a cut box gives a smaller sign");
    }

    /* ------------------------------------------------------------------ the border on the real HUD (S117, S117a, S117b, refuter 150) */

    private static final class Clock implements Anim.Clock {
        long t = 1000;

        @Override
        public long now() {
            return t;
        }
    }

    static void borderStates() {
        HudBorder b = new HudBorder();
        check(!b.wanted(), "a new border is off: nothing is carried over from an earlier run (item 3)");
        check(!b.changed() && !b.wanted(), "HF1: a change with no page open (an Undo elsewhere) lights nothing");
        b.open();
        check(!b.wanted(), "HF1: opening the HUD page shows no border");
        check(b.changed() && b.wanted(), "HF1: the first change of the visible area brings it up");
        check(!b.changed() && b.wanted(), "HF1: the next change has nothing to bring up, and it stays");
        b.open();
        check(b.wanted(), "a page shaped again keeps it");
        b.stop();
        check(!b.wanted(), "HF1: leaving the page ends it in the same call");
        check(!b.changed() && !b.wanted(), "and nothing lights it after that");
        b.open();
        check(!b.wanted(), "back on the page it waits for a change again");
    }

    static void borderWindow() {
        int[] area = HudLayout.area(110, 20, 108, 156);
        for (int size = Theme.HUD_SIZE_MIN; size <= Theme.HUD_SIZE_MAX; size += 10) {
            for (int x = 0; x <= 100; x += 25) {
                for (int y = 0; y <= 100; y += 25) {
                    int[] plain = HudLayout.window(false, false, false, x, y, size, area);
                    int[] lines = HudLayout.window(false, false, true, x, y, size, area);
                    check(lines[0] == 0 && lines[1] == 0 && lines[2] == 1440 && lines[3] == 480,
                            "item 1: with the lines on, the window is the whole display");
                    check(plain[0] + plain[4] == lines[0] + lines[4] && plain[1] + plain[5] == lines[1] + lines[5],
                            "item 1, row 3: the sign is in the same place on the display with and without the lines");
                    check(plain[2] < 1440, "item 1: without the lines it shrinks back to the sign");
                }
            }
        }
        check(java.util.Arrays.equals(HudLayout.window(false, false, 7, 50, 60, area), HudLayout.window(false, false, false, 7, 50, 60, area)),
                "the older call is the same with no lines");
    }

    static void borderWindowWanted() {
        check(HudLayout.windowWanted(true, false), "a shown sign needs the window");
        check(!HudLayout.windowWanted(false, false), "no sign and no border: no window");
        check(HudLayout.windowWanted(false, true), "item 2: Hide everything, snooze or HUD sign off keep the window for the border");
        check(HudLayout.windowWanted(true, true), "both");
    }

    static void borderLabels() {
        eq("L 110", HudLayout.guideLabel("L", 110, 110));
        eq("B 300 → 120", HudLayout.guideLabel("B", 300, 120));
        eq("R 0", HudLayout.guideLabel("R", 0, 0));
    }

    /** S132a: the output of the placement function itself: TL = T over L left-aligned, TR = T over R right-aligned, BL = B over L, BR = B over R. */
    static void cornerPairs() {
        String[] labels = {"L 11", "R 22", "T 33", "B 44"};
        int[] area = HudLayout.area(110, 20, 108, 156);
        float edge = Theme.HUD_GUIDE_PX + Theme.HUD_GUIDE_LABEL_GAP_PX;
        float left = HudLayout.guideLeft(area, edge);
        float right = HudLayout.guideRight(area, edge);
        float[] y = HudLayout.guideBaselines(area, Theme.HUD_GUIDE_PX, Theme.HUD_GUIDE_LABEL_GAP_PX, -20, 5);
        String[] text = new String[8];
        float[] x = new float[8];
        float[] base = new float[8];
        HudLayout.guideTexts(labels, left, right, y, text, x, base);
        String[][] want = {{"T 33", "L 11"}, {"T 33", "R 22"}, {"B 44", "L 11"}, {"B 44", "R 22"}};
        for (int corner = 0; corner < 4; corner++) {
            boolean rightSide = corner % 2 == 1;
            int upper = (rightSide ? 4 : 0) + (corner < 2 ? 0 : 2);
            eq(want[corner][0], text[upper]);
            eq(want[corner][1], text[upper + 1]);
            check(x[upper] == (rightSide ? right : left) && x[upper + 1] == x[upper], "corner " + corner + ": both labels at the " + (rightSide ? "right" : "left") + " guide");
            check(base[upper] == y[corner < 2 ? 0 : 2] && base[upper + 1] == y[corner < 2 ? 1 : 3], "corner " + corner + ": rows are the corner's own baselines");
            check(base[upper] < base[upper + 1], "corner " + corner + ": the top or bottom label is the upper row");
            check(base[upper] >= area[1] && base[upper + 1] <= area[1] + area[3] + 5, "corner " + corner + ": inside the area");
        }
        check(left < right, "the left column starts left of the right column's end");
    }

    /** S128: whatever the insets, every label lies whole inside the default visible area (the L, T, R, B 110, 20, 108, 156 the owner measured). */
    static void borderLabelsVisible() {
        float asc = -Theme.HUD_GUIDE_TEXT_PX * 0.93f;
        float desc = Theme.HUD_GUIDE_TEXT_PX * 0.24f;
        float w = 11 * Theme.HUD_GUIDE_TEXT_PX * 0.65f;
        float edge = Theme.HUD_GUIDE_PX + Theme.HUD_GUIDE_LABEL_GAP_PX;
        float minX = Theme.HUD_INSET_LEFT;
        float maxX = Theme.HUD_WIDTH_PX - Theme.HUD_INSET_RIGHT;
        float minY = Theme.HUD_INSET_TOP;
        float maxY = Theme.HUD_HEIGHT_PX - Theme.HUD_INSET_BOTTOM;
        int cases = 0;
        for (int l = 0; l <= 300; l += 50) {
            for (int t = 0; t <= 300; t += 50) {
                for (int r = 0; r <= 300; r += 50) {
                    for (int b = 0; b <= 300; b += 50) {
                        int[] a = HudLayout.area(l, t, r, b);
                        float[] y = HudLayout.guideBaselines(a, Theme.HUD_GUIDE_PX, Theme.HUD_GUIDE_LABEL_GAP_PX, asc, desc);
                        float left = HudLayout.guideLeft(a, edge);
                        float right = HudLayout.guideRight(a, edge);
                        float[][] box = {{left, y[0] + asc, left + w, y[0] + desc}, {left, y[1] + asc, left + w, y[1] + desc},
                            {right - w, y[0] + asc, right, y[0] + desc}, {right - w, y[1] + asc, right, y[1] + desc},
                            {left, y[2] + asc, left + w, y[2] + desc}, {left, y[3] + asc, left + w, y[3] + desc},
                            {right - w, y[2] + asc, right, y[2] + desc}, {right - w, y[3] + asc, right, y[3] + desc}};
                        for (int i = 0; i < 8; i++) {
                            check(box[i][0] >= minX && box[i][1] >= minY && box[i][2] <= maxX && box[i][3] <= maxY,
                                    "S128: label " + i + " is whole inside the visible area for " + java.util.Arrays.toString(a)
                                            + " box " + java.util.Arrays.toString(box[i]));
                            for (int j = i + 1; j < 8; j++) {
                                boolean apart = box[i][2] <= box[j][0] || box[j][2] <= box[i][0] || box[i][3] <= box[j][1] || box[j][3] <= box[i][1];
                                check(apart, "S128: labels " + i + " and " + j + " overlap for " + java.util.Arrays.toString(a));
                            }
                        }
                        cases++;
                    }
                }
            }
        }
        check(cases == 7 * 7 * 7 * 7, "all insets tried, " + cases);
    }

    static void borderPlacement() {
        float asc = -Theme.HUD_GUIDE_TEXT_PX * 0.93f;
        float desc = Theme.HUD_GUIDE_TEXT_PX * 0.24f;
        float w = 11 * Theme.HUD_GUIDE_TEXT_PX * 0.65f;
        float edge = Theme.HUD_GUIDE_PX + Theme.HUD_GUIDE_LABEL_GAP_PX;
        int cases = 0;
        for (int l = 0; l <= 300; l += 50) {
            for (int t = 0; t <= 300; t += 50) {
                for (int r = 0; r <= 300; r += 50) {
                    for (int b = 0; b <= 300; b += 50) {
                        int[] a = HudLayout.area(l, t, r, b);
                        float[] y = HudLayout.guideBaselines(a, Theme.HUD_GUIDE_PX, Theme.HUD_GUIDE_LABEL_GAP_PX, asc, desc);
                        float left = a[0] + edge;
                        float right = a[0] + a[2] - edge;
                        float[][] box = {{left, y[0] + asc, left + w, y[0] + desc}, {left, y[1] + asc, left + w, y[1] + desc},
                            {right - w, y[0] + asc, right, y[0] + desc}, {right - w, y[1] + asc, right, y[1] + desc},
                            {left, y[2] + asc, left + w, y[2] + desc}, {left, y[3] + asc, left + w, y[3] + desc},
                            {right - w, y[2] + asc, right, y[2] + desc}, {right - w, y[3] + asc, right, y[3] + desc}};
                        for (int i = 0; i < 8; i++) {
                            check(box[i][0] >= 0 && box[i][1] >= 0 && box[i][2] <= 1440 && box[i][3] <= 480,
                                    "row 12: label " + i + " is inside the display for " + java.util.Arrays.toString(a));
                            for (int j = i + 1; j < 8; j++) {
                                boolean apart = box[i][2] <= box[j][0] || box[j][2] <= box[i][0] || box[i][3] <= box[j][1] || box[j][3] <= box[i][1];
                                check(apart, "row 12: labels " + i + " and " + j + " overlap for " + java.util.Arrays.toString(a));
                            }
                        }
                        cases++;
                    }
                }
            }
        }
        check(cases == 7 * 7 * 7 * 7, "all insets tried, " + cases);
    }

    private static double lum(int c) {
        double sum = 0;
        double[] weight = {0.2126, 0.7152, 0.0722};
        for (int i = 0; i < 3; i++) {
            double s = ((c >> (16 - 8 * i)) & 0xFF) / 255.0;
            sum += weight[i] * (s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4));
        }
        return sum;
    }

    static void borderColour() {
        double ratio = (lum(Theme.hudGuide) + 0.05) / (lum(0xFF000000) + 0.05);
        check(ratio >= 3, "row 13 as amended: the guide colour is " + ratio + ":1 against black");
    }

    /* ------------------------------------------------------------------ whole-body source pins (brief 155; Android blocks a run) */

    /** Each pin compares a whole method, comments stripped and white space aside, so a guard, a shadow or a second call shows. */
    private static SourcePins pins() {
        return new SourcePins(probeDir);
    }

    static void borderWired() throws Exception {
        SourcePins p = pins();
        // The border is one static flag in the window class, set in one place, never stored
        p.times("HudWindow", "private static boolean border;", 1);
        p.times("HudWindow", "border =", 1);
        p.same("HudWindow", "static void border(boolean on)", """
                {
                    border = on;
                    if (current != null) {
                        current.guides(on || held);
                    }
                }""");
        p.same("HudWindow", "static boolean borderOn()", "{ return border || held; }");
        p.same("HudWindow", "void guides(boolean on)", """
                {
                    if (guides == on) {
                        return;
                    }
                    guides = on;
                    if (window != null) {
                        apply();
                    }
                }""");
        p.same("HudWindow", "void signShown(boolean on)", """
                {
                    if (signOn == on) {
                        return;
                    }
                    signOn = on;
                    if (view != null) {
                        view.signShown(drawn());
                    }
                }""");
        p.same("HudWindow", "void open(int x, int y, int size)", """
                {
                    int s = HudLayout.clampSize(size);
                    openAt(HudLayout.left(x, s, area), HudLayout.top(y, s, area), s);
                }""");
        p.same("HudWindow", "void openAt(int x, int y, int size)", """
                {
                    if (open) {
                        placeAt(x, y, size, HudModes.Move.NONE);
                        return;
                    }
                    if (current != null && current != this) {
                        current.close();
                    }
                    current = this;
                    open = true;
                    px = x;
                    py = y;
                    sizePct = HudLayout.clampSize(size);
                    motion.place(px, py, sizePct, HudModes.Move.SNAP, false);
                    guides = border || held;
                    displays.registerDisplayListener(this, null);
                    recheck();
                }""");
        p.same("HudWindow", "void close()", """
                {
                    if (!open) {
                        return;
                    }
                    open = false;
                    if (current == this) {
                        current = null;
                        played = null;
                    }
                    displays.unregisterDisplayListener(this);
                    drop();
                    found = false;
                    if (!preview && !run && freed != null) {
                        freed.run();
                    }
                    if (!preview && !run && freedLayout != null) {
                        freedLayout.run();
                    }
                }""");
        p.same("HudWindow", "static void onFreed(Runnable r)", "{ freed = r; }");
        p.same("HudWindow", "private void drop()", """
                {
                    frames.stop();
                    motion.place(px, py, sizePct, HudModes.Move.SNAP, false);
                    arrowMotionL.place(arrowL[0], arrowL[1], HudModes.Move.SNAP, false);
                    arrowMotionR.place(arrowR[0], arrowR[1], HudModes.Move.SNAP, false);
                    powerMotion.place(powerBox[0], powerBox[1], HudModes.Move.SNAP, false);
                    sprint.drop();
                    if (view != null) {
                        view.signalStop();
                        view.powerStop();
                    }
                    if (window != null) {
                        window.hide();
                    }
                    window = null;
                    view = null;
                    shownId = NONE;
                }""");
        p.same("HudWindow", "private void recheck()", """
                {
                    if (!open) {
                        return;
                    }
                    Display[] all = displays.getDisplays();
                    int at = pickAt(all);
                    found = at >= 0;
                    if (at < 0 || all[at].getState() == Display.STATE_OFF) {
                        drop();
                        return;
                    }
                    int id = all[at].getDisplayId();
                    if (window != null && id == shownId) {
                        return;
                    }
                    drop();
                    try {
                        window = RailWindow.onDisplay(context, all[at]);
                    } catch (RuntimeException e) {
                        window = null;
                        return;
                    }
                    view = new HudView(window.context());
                    if (sign != null) {
                        view.show(sign);
                    }
                    apply();
                    if (window.show(view)) {
                        shownId = id;
                        if (!preview) {
                            view.signIn();
                        }
                    } else {
                        drop();
                    }
                }""");
        p.times("HudWindow", "WindowManager.LayoutParams", 0);
        p.times("HudWindow", "apply()", 12);   // hud-bsm: plus bsmConfig; builder-34: plus the sprint meter's moved box and glide; hud-edge-glow B1: plus the look settings (looks), the arrows' look; the arrows' switch and boxes re-lay the window too (hud-signals D5 C2), and so does the power bar's (power-bar D3)
        p.times("HudWindow", "recheck()", 5);
        p.times("HudWindow", "drop()", 6);   // builder-34: plus sprint.drop() inside drop()
        p.times("HudWindow", "current.guides(", 2);
        p.times("HudWindow", "current.close()", 1);
        p.times("HudWindow", "current.area(", 2);
        p.times("HudWindow", "freed.run()", 2);
        p.times("HudWindow", "guides =", 3);
        p.times("HudWindow", "borderOn()", 1);
        // The drive keeps its window for the border, draws no sign in it, and hands it the area
        p.same("DriveService", "private void applyHud()", """
                {
                    boolean sign = session.hudShown(prefs.hudOn());
                    hud.signShown(sign);
                    boolean arrows = session.hudShown(prefs.hudSignals());
                    HudBsm.Config bsmCfg = prefs.hudBsmConfig();
                    boolean bsm = session.hudShown(bsmCfg.on);
                    PowerBar.Look bar = prefs.powerLook();
                    boolean awake = getSystemService(PowerManager.class).isInteractive();
                    boolean hudBar = hudBarWanted(bar, awake);
                    int[] meter = sprintBox(HudModes.shared().shown());
                    if (!HudLayout.windowWanted(sign, HudWindow.borderOn(), arrows, hudBar, meter != null, bsm)) {
                        hud.sprint(false, null, null);
                        hud.close();
                    } else if (hud.isOpen()) {
                        int[] box = prefs.hudBox(HudModes.shared().shown());
                        int[][] ab = prefs.hudArrows(HudModes.shared().shown());
                        hud.arrows(arrows, ab[0], ab[1]);
                        hud.looks(prefs.signalSpec(HudModes.shared().shown()));
                        hud.bsmConfig(bsmCfg.withOn(bsm));
                        hud.power(hudBar, bar, prefs.hudPowerBox(HudModes.shared().shown()));
                        hud.sprint(meter != null, meter, sprintPic);
                        HudWindow.guideFull(prefs.hudAreaFull());
                        hud.area(prefs.hudArea(), prefs.hudInsets());
                        hud.placeAt(box[0], box[1], prefs.hudSize(), HudModes.Move.NONE);
                    } else {
                        int[] box = prefs.hudBox(HudModes.shared().shown());
                        int[][] ab = prefs.hudArrows(HudModes.shared().shown());
                        hud.arrows(arrows, ab[0], ab[1]);
                        hud.looks(prefs.signalSpec(HudModes.shared().shown()));
                        hud.bsmConfig(bsmCfg.withOn(bsm));
                        hud.power(hudBar, bar, prefs.hudPowerBox(HudModes.shared().shown()));
                        hud.sprint(meter != null, meter, sprintPic);
                        HudWindow.guideFull(prefs.hudAreaFull());
                        hud.area(prefs.hudArea(), prefs.hudInsets());
                        hud.openAt(box[0], box[1], prefs.hudSize());
                    }
                    if (HudLayout.pollWanted(arrows, hud.showing())) {
                        signals.start();
                    } else {
                        signals.stop();
                    }
                    if (HudLayout.pollWanted(bsm, hud.showing())) {
                        bsmFeed.start();
                    } else {
                        bsmFeed.stop();
                    }
                    applyPower(bar, awake, hudBar);
                }""");
        p.times("DriveService", "hud.area(", 3);   // the two of applyHud and the one of a mode change (S131)
        p.times("DriveService", "hud.placeAt(", 2);
        p.times("DriveService", "hud.openAt(", 1);
        p.times("DriveService", "hud.signShown(", 1);
        // The drive's teardown closes the window and takes the stored flags back, in this order
        p.same("DriveService", "private void teardown()", """
                {
                    if (controller == null) {
                        return;
                    }
                    OwnScreen.listen(null);
                    ticks.stop();
                    frames.stop();
                    if (carFeed != null) {
                        carFeed.stop();
                        carFeed = null;
                    }
                    if (inputs != null) {
                        inputs.stop();
                        inputs = null;
                    }
                    ApproxLocation.flush(this);
                    if (modeListener != null) {
                        HudModes.shared().unlisten(modeListener);
                        modeListener = null;
                    }
                    if (packListener != null) {
                        MapCache.removeListener(packListener);
                        packListener = null;
                    }
                    if (modeHeld) {
                        HudModeFeed.real().release();
                        modeHeld = false;
                    }
                    if (changed != null) {
                        prefs.unlisten(changed);
                        changed = null;
                    }
                    if (gearTones != null) {
                        gearTones.stop();
                        gearTones = null;
                    }
                    chime.cancel();
                    if (quick != null) {
                        quick.stop();
                        quick = null;
                    }
                    if (signals != null) {
                        signals.stop();
                        signals = null;
                    }
                    if (bsmFeed != null) {
                        bsmFeed.stop();
                        bsmFeed = null;
                    }
                    if (powerFeed != null) {
                        powerFeed.stop();
                        powerFeed = null;
                    }
                    if (powerWindow != null) {
                        powerWindow.hide();
                        powerWindow = null;
                    }
                    if (sprintOverlay != null) {
                        SprintOverlay.install(null);
                        sprintOverlay.hud(null);
                        sprintOverlay.release();
                        sprintOverlay = null;
                    }
                    if (sprintWindow != null) {
                        sprintWindow.hide();
                        sprintWindow = null;
                    }
                    hud.close();
                    edgeWindow.hide();
                    view.release();
                    window.hide();
                    if (screenOff != null) {
                        unregisterReceiver(screenOff);
                        screenOff = null;
                    }
                    session.setCamera(null);
                    if (activeDrive == this) {
                        activeDrive = null;
                    }
                    if (camSpeaker != null) {
                        camSpeaker.release();
                        camSpeaker = null;
                    }
                    cameras = null;
                    controller = null;
                    running = false;
                    warning = false;
                    caution = false;
                    moving = false;
                }""");
        // The stored insets come out left, top, right, bottom (AppPrefs holds Android, so the text is pinned)
        p.same("AppPrefs", "int[] hudInsets()", "{ return new int[] {hudInset(0), hudInset(1), hudInset(2), hudInset(3)}; }");
        p.same("AppPrefs", "int hudInset(int side)", """
                {
                    int[] defaults = {Theme.HUD_INSET_LEFT, Theme.HUD_INSET_TOP, Theme.HUD_INSET_RIGHT, Theme.HUD_INSET_BOTTOM};
                    return HudLayout.clampInset(SettingsCodec.integer(all(), SettingsCodec.HUD_INSETS[side], defaults[side]));
                }""");
        // The page: the border while it is shown, one timer on Anim, the area to both windows
        p.same("HudPage", "void show()", """
                {
                    shown = true;
                    border.open();
                    HudWindow.onFreed(freed);
                    syncBorder();
                }""");
        p.same("HudPage", "void hide()", """
                {
                    stop();
                }""");
        p.same("HudPage", "void stop()", """
                {
                    shown = false;
                    if (pad != null) {
                        pad.release();
                    }
                    border.stop();
                    HudWindow.onFreed(null);
                    syncBorder();
                }""");
        p.same("HudPage", "private void takeOver()", """
                {
                    if (shown && !preview.isOpen()) {
                        preview.area(prefs.hudArea(), prefs.hudInsets());
                        openPreview();
                    }
                }""");
        p.same("HudPage", "private void syncBorder()", """
                {
                    HudWindow.guideFull(prefs.hudAreaFull());
                    HudWindow.border(border.wanted());
                    syncPreview();
                }""");
        p.same("HudPage", "private void syncPreview()", """
                {
                    boolean wanted = shown && !DriveService.running();
                    if (wanted && !preview.isOpen()) {
                        preview.area(prefs.hudArea(), prefs.hudInsets());
                        openPreview();
                    } else if (!wanted) {
                        preview.close();
                    }
                    if (!shown || note == null) {
                        return;
                    }
                    if (DriveService.running()) {
                        Ui.say(note, "The change shows on the HUD now.");
                    } else if (!android.provider.Settings.canDrawOverlays(context)) {
                        Ui.say(note, "The preview needs \\"Display over other apps\\": open the Speed Limit screen once to turn it on.");
                    } else {
                        Ui.say(note, preview.found() ? "" : "No HUD display found.");
                    }
                }""");
        p.same("HudPage", "private void areaChanged()", """
                {
                    widgets.refreshAll();
                    placeInfo();
                    preview.area(prefs.hudArea(), prefs.hudInsets());
                    HudWindow.adjust(prefs.hudArea(), prefs.hudInsets());
                    if (border.changed()) {
                        syncBorder();
                    }
                }""");
        p.same("HudPage", "void refresh()", """
                {
                    hx = prefs.hudX();
                    hy = prefs.hudY();
                    hs = prefs.hudSize();
                    preview.area(prefs.hudArea(), prefs.hudInsets());
                    HudWindow.adjust(prefs.hudArea(), prefs.hudInsets());
                    if (tooLarge != null) {
                        placeInfo();
                    }
                    if (preview.isOpen()) {
                        placePreview();
                    }
                    syncPreview();
                }""");
        p.same("HudPage", "private LinearLayout areaCard()", """
                {
                    final LinearLayout card = Ui.column(context);
                    ChoiceRow reset = new ChoiceRow(context);
                    reset.addView(Ui.button(context, "Reset area", false, new Runnable() {
                        @Override
                        public void run() {
                            widgets.changing("HUD visible area", SettingsCodec.HUD_INSETS);
                            prefs.putNumber(SettingsCodec.HUD_INSET_LEFT, Theme.HUD_INSET_LEFT);
                            prefs.putNumber(SettingsCodec.HUD_INSET_TOP, Theme.HUD_INSET_TOP);
                            prefs.putNumber(SettingsCodec.HUD_INSET_RIGHT, Theme.HUD_INSET_RIGHT);
                            prefs.putNumber(SettingsCodec.HUD_INSET_BOTTOM, Theme.HUD_INSET_BOTTOM);
                            areaChanged();
                        }
                    }));
                    card.addView(widgets.custom("HUD visible area", "Move each side until its line just shows on the HUD", reset),
                            Ui.cardBelow(context, -1));
                    String[] names = {"Left inset", "Right inset", "Top inset", "Bottom inset"};
                    int[] sides = {0, 2, 1, 3};
                    Widgets.Spec[] specs = new Widgets.Spec[names.length];
                    for (int i = 0; i < names.length; i++) {
                        final int side = sides[i];
                        specs[i] = new Widgets.Spec(names[i], Theme.HUD_INSET_MIN, Theme.HUD_INSET_MAX, Theme.HUD_INSET_STEP, new Widgets.Value() {
                            @Override
                            public long get() {
                                return prefs.hudInset(side);
                            }
                        }, SettingsCodec.HUD_INSETS, new Widgets.Apply() {
                            @Override
                            public void to(long value) {
                                prefs.setHudInset(side, (int) value);
                                areaChanged();
                            }
                        }, Widgets.fixed(new int[] {Theme.HUD_INSET_LEFT, Theme.HUD_INSET_TOP, Theme.HUD_INSET_RIGHT, Theme.HUD_INSET_BOTTOM}[side]), Widgets.withUnit(" px"));
                    }
                    card.addView(widgets.sliderCard("Visible area", "", specs), Ui.cardBelow(context, -1));
                    card.addView(widgets.toggle("Full yellow box", "Show all four border lines instead of corners only", SettingsCodec.HUD_AREA_FULL, new Widgets.Value() {
                        @Override
                        public long get() {
                            return prefs.hudAreaFull() ? 1 : 0;
                        }
                    }), Ui.cardBelow(context, -1));
                    return card;
                }""");
        // HF1: no timer at all, the preview opened from two places only, the border called from one
        p.times("HudPage", "Anim.after(", 0);
        p.times("HudPage", "Handler", 0);
        p.times("HudPage", "postDelayed", 0);
        p.times("HudPage", "openPreview()", 3);
        p.timesAll("HudWindow.border(", 1);
        p.times("HudPage", "WindowManager.LayoutParams", 0);
        // Every use of each key call and field in the class, so an extra or a missing one anywhere shows
        p.times("HudPage", "syncBorder()", 4);
        p.times("HudPage", "syncPreview()", 3);
        p.times("HudPage", "areaChanged()", 3);
        p.timesAll("HudWindow.onFreed(", 2);
        p.times("HudPage", "border.wanted()", 1);
        p.times("HudPage", "border.open()", 1);
        p.times("HudPage", "border.stop()", 1);
        p.times("HudPage", "border.changed()", 1);
        p.times("HudPage", "preview.close()", 1);
        p.times("HudPage", "placePreview()", 5);   // the declaration, apply, place, refresh and the position control's shown()
        p.times("HudPage", "takeOver()", 2);
        // The page builds with its border showing: show() is the last call before the page is returned
        // The page builds with its border showing: show() is the last call before the page is returned. settings-structure SS2: the two HUD pages (Speed limit's and Display's) are built apart; the dependent rows of Speed limit's go through widgets.dependent (SS4)
        p.same("HudPage", "LinearLayout build(int which)", """
                    {
                    hx = prefs.hudX();
                    hy = prefs.hudY();
                    hs = prefs.hudSize();
                    pad = null;
                    placeButtons.clear();
                    tooLarge = null;
                    final LinearLayout page = Ui.column(context);
                    if (which == SettingsPages.DISPLAY_HUD) {
                        displayRows(page);
                    } else {
                        signRows(page);
                        SignRestRows.add(widgets, prefs, true, null, new SignRestRows.Sink() {
                            @Override
                            public void row(View row, boolean joined) {
                                page.addView(row, Ui.cardBelow(context, -1));
                            }
                        });
                    }
                    show();
                    return page;
                    }""");
        p.same("HudPage", "private void displayRows(LinearLayout page)", """
                    {
                    final TextView now = Ui.text(context, "", false, true);
                    page.addView(now, Ui.below(context, Theme.WINDOW_WRAP));
                    widgets.watch(new Runnable() {
                        @Override
                        public void run() {
                            now.setText(NowLines.hud(prefs.hudOn(), prefs.hudSignals(), prefs.powerLook().hudOn, HudModes.shared().shown().label));
                            HudWindow.guideFull(prefs.hudAreaFull());
                        }
                    });
                    note = Ui.quiet(context);
                    page.addView(note, Ui.below(context, Theme.WINDOW_WRAP));
                    page.addView(areaCard(), Ui.cardBelow(context, -1));
                    }""");
        p.same("HudPage", "private void signRows(LinearLayout page)", """
                    {
                    page.addView(widgets.toggle("HUD sign", "Show the speed limit on the HUD", SettingsCodec.HUD_ON, new Widgets.Value() {
                        @Override
                        public long get() {
                            return prefs.hudOn() ? 1 : 0;
                        }
                    }), Ui.cardBelow(context, -1));
                    note = Ui.quiet(context);
                    page.addView(note, Ui.below(context, Theme.WINDOW_WRAP));
                    ChoiceRow places = new ChoiceRow(context);
                    for (int i = 0; i < HudPlaces.CHOICE_NAMES.length; i++) {
                        final int choice = i + 1;
                        TextView button = Ui.button(context, HudPlaces.CHOICE_NAMES[i], false, new Runnable() {
                            @Override
                            public void run() {
                                place(choice);
                            }
                        });
                        placeButtons.add(button);
                        places.addView(button);
                    }
                    tooLarge = Ui.quiet(context);
                    LinearLayout presetsBody = Ui.column(context);
                    presetsBody.addView(places, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
                    presetsBody.addView(tooLarge, Ui.below(context, Theme.WINDOW_WRAP));
                    LinearLayout positionRow = new LinearLayout(context);
                    positionRow.addView(positionCard(), new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f));
                    LinearLayout.LayoutParams presetsAt = new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f);
                    presetsAt.leftMargin = Ui.dp(context, Theme.POS_COL_GAP_DP);
                    positionRow.addView(widgets.custom("Position presets", "", presetsBody), presetsAt);
                    page.addView(positionRow, Ui.cardBelow(context, -1));
                    placeInfo();
                    
                    page.addView(widgets.sliderOf("Size", "Its warning effects grow with it.", Theme.HUD_SIZE_MIN, Theme.HUD_SIZE_MAX, Theme.HUD_STEP_PCT,
                            new Widgets.Value() {
                                @Override
                                public long get() {
                                    return prefs.hudSize();
                                }
                            }, KEYS, new Widgets.Apply() {
                                @Override
                                public void to(long value) {
                                    hs = (int) value;
                                    changed();
                                }
                            }, Widgets.fixed(Theme.HUD_DEFAULT_SIZE), Widgets.withUnit(" %"), Widgets.longs(Theme.HUD_SIZE_PRESETS)), Ui.cardBelow(context, -1));
                    page.addView(widgets.slider("Opacity", "How see-through the whole sign is on the HUD: ring, number, glow, border and edge", SettingsCodec.SIGN_OP_HUD, Theme.ITEM_OPACITY_MIN, Theme.ITEM_OPACITY_MAX, Theme.ITEM_OPACITY_STEP,
                            new Widgets.Value() {
                                @Override
                                public long get() {
                                    return SettingsCodec.itemOpacity(prefs.hudStored(), SettingsCodec.SIGN_OP_HUD);
                                }
                            }, Widgets.fixed(Theme.ITEM_OPACITY_DEFAULT), Widgets.withUnit(" %")), Ui.cardBelow(context, -1));
                    page.addView(widgets.choice("Sign face", "White background with black text inside the ring on the HUD",
                            SettingsCodec.HUD_SIGN_WHITE, new long[] {0, 1},
                            new String[] {"Black", "White"}, new Widgets.Value() {
                                @Override
                                public long get() {
                                    return prefs.hudSignWhite() ? 1 : 0;
                                }
                            }, true), Ui.cardBelow(context, -1));
                    widgets.watch(new Runnable() {
                        @Override
                        public void run() {
                            SignRenderer.setHudWhiteFace(prefs.hudSignWhite());
                            if (preview.isOpen()) {
                                previewArrows();
                            }
                        }
                    });
                    }""");
        // Settings: another page lets it linger, leaving or closing drops it at once
        p.same("SettingsActivity", "protected void onPause()", """
                {
                    stopNotifTick();
                    prefs.unlisten(changed);
                    DriveService.watchFloat(null);
                    RegenReadout.shared().unlisten(regenListener);
                    widgets.stop();
                    player.stopPreview();
                    visual.hide();
                    turn.stop();
                    bsm.stop();
                    hud.stop();
                    layout.stop();
                    cam.stop();
                    maps.stop();
                    if (driver != null) {
                        driver.leave();
                    }
                    super.onPause();
                }""");
        p.same("SettingsActivity", "protected void onDestroy()", """
                {
                    stopNotifLine();
                    visual.hide();
                    turn.stop();
                    bsm.stop();
                    hud.stop();
                    layout.stop();
                    cam.stop();
                    maps.stop();
                    if (driver != null) {
                        driver.leave();
                        driver.detach();
                    }
                    super.onDestroy();
                }""");
        p.same("SettingsActivity", "protected void onResume()", """
                {
                    super.onResume();
                    AppStart.resumed(this, null);
                    prefs.listen(changed);
                    onStoredChange();
                    DriveService.watchFloat(new Runnable() {
                        @Override
                        public void run() {
                            widgets.refreshAll();
                        }
                    });
                    startNotifTick();
                    if (hudShown) {
                        hud.show();
                    }
                    if (layoutShown) {
                        layout.show();
                    }
                    if (driver != null && page == SettingsPages.ABOUT) {
                        driver.resume();
                    }
                }""");
        // settings-structure SS3: a page or feature change stops the chime test first, and the pages are the five features' (SS2)
        // settings-structure SS3: a page or feature change stops the chime test first; the pages are the five features' (SS2)
        p.same("SettingsActivity", "private void open(int index)", """
                    {
                    page = index;
                    if (driver != null) {
                        driver.leave();
                        driver.detach();
                    }
                    player.stopPreview();
                    visual.hide();
                    visualShown = false;
                    powerPreview.stop();
                    if (hudShown) {
                        hud.hide();
                        hudShown = false;
                    }
                    if (turnShown) {
                        turn.hide();
                        turnShown = false;
                    }
                    if (bsmShown) {
                        bsm.hide();
                        bsmShown = false;
                    }
                    if (camShown) {
                        cam.hide();
                        camShown = false;
                    }
                    if (mapsShown) {
                        maps.stop();
                        mapsShown = false;
                    }
                    if (layoutShown) {
                        layout.hide();
                        layoutShown = false;
                    }
                    ViewGroup column = previewBox;
                    if (column.getChildAt(0) != signBox) {
                        column.removeAllViews();
                        column.addView(signBox);
                    }
                    widgets.clear();
                    content.removeAllViews();
                    second.removeAllViews();
                    lead.removeAllViews();
                    joins.clear();
                    rightFrom = -1;
                    markAllNav();
                    if (navScroll != null) {
                        Ui.keepInView(navScroll, navItems.get(page), Ui.dp(this, Theme.PAGE_FADE_DP));
                    }
                    if (prefs.settingsPage() != page) {
                        prefs.setSettingsPage(page);
                    }
                    shape(false);
                    resetSection.setVisibility(SectionKeys.resets(page) ? View.VISIBLE : View.GONE);
                    SignHold.set(SignHold.screenPage(page), SignHold.hudPage(page));
                    if (page == SettingsPages.SOURCES) {
                        sources();
                    } else if (page == SettingsPages.OVER) {
                        overLimit();
                    } else if (SettingsPages.isLook(page)) {
                        visualShown = true;
                        add(visual.build(page));
                        if (page == SettingsPages.SIGN) {
                            add(signScreenCard());
                            add(numberChange());
                        }
                    } else if (page == SettingsPages.CHIME) {
                        chime();
                    } else if (page == SettingsPages.GEAR) {
                        gearTones();
                    } else if (page == SettingsPages.SPRINT) {
                        sprint();
                    } else if (page == SettingsPages.CHARGING) {
                        charging();
                    } else if (page == SettingsPages.RAIL) {
                        rail();
                    } else if (page == SettingsPages.LAYOUT) {
                        layoutShown = true;
                        add(layout.build());
                    } else if (page == SettingsPages.SPEED_HUD) {
                        hudShown = true;
                        add(hud.build(page));
                    } else if (page == SettingsPages.DISPLAY_HUD) {
                        hudShown = true;
                        LinearLayout rows = hud.build(page);
                        while (rows.getChildCount() > 1) {
                            View v = rows.getChildAt(0);
                            rows.removeView(v);
                            lead(v);
                        }
                        LinearLayout area = (LinearLayout) rows.getChildAt(0);
                        while (area.getChildCount() > 0) {
                            View v = area.getChildAt(0);
                            area.removeView(v);
                            add(v);
                        }
                        rightFrom = joins.size();
                        add(hud.screenCheckCard());
                    } else if (page == SettingsPages.MAPS) {
                        mapsShown = true;
                        maps.build(new MapsPage.Host() {
                            @Override
                            public void lead(View v) {
                                SettingsActivity.this.lead(v);
                            }

                            @Override
                            public void add(View v) {
                                SettingsActivity.this.add(v);
                            }
                        });
                    } else if (page == SettingsPages.POWER_LOOK) {
                        powerLook();
                    } else if (page == SettingsPages.POWER_SCREEN) {
                        powerScreen();
                    } else if (page == SettingsPages.POWER_HUD) {
                        powerHud();
                    } else if (page == SettingsPages.TURN) {
                        turnShown = true;
                        column.removeAllViews();
                        column.addView(turn.previewColumn());
                        add(turn.build());
                    } else if (page == SettingsPages.BLIND_SPOT) {
                        bsmShown = true;
                        column.removeAllViews();
                        column.addView(bsm.previewColumn());
                        add(bsm.build());
                    } else if (page == SettingsPages.CAMERAS) {
                        camShown = true;
                        cam.build(new CameraPage.Host() {
                            @Override
                            public void lead(View v) {
                                SettingsActivity.this.lead(v);
                            }

                            @Override
                            public void add(View v) {
                                SettingsActivity.this.add(v);
                            }

                            @Override
                            public void join(View v) {
                                SettingsActivity.this.join(v);
                            }
                        });
                    } else if (page == SettingsPages.QUICK) {
                        quick();
                    } else if (page == SettingsPages.ABOUT) {
                        about();
                    }
                    visual.showTiles();
                    if (PageFrame.fixedSides(page)) {
                        split();
                    } else {
                        settle();
                    }
                    }""");
        p.times("SettingsActivity", "hud.stop();", 2);
        p.times("SettingsActivity", "hud.hide();", 1);
        p.times("SettingsActivity", "hud.show();", 1);
        // The border logic is pure Java and behaviour-tested; its text is pinned as well, so it keeps no time of its own
        p.same("HudBorder", "void open()", "{ open = true; }");
        p.same("HudBorder", "void stop()", "{ open = false; lines = false; }");
        p.same("HudBorder", "boolean changed()", "{ if (!open || lines) { return false; } lines = true; return true; }");
        p.same("HudBorder", "boolean wanted()", "{ return lines; }");
        // Drawing: no allocation, no text built, the lines drawn from the labels made when the area was set
        p.same("HudView", "private void drawGuides(Canvas c)", """
                {
                    float g = Theme.HUD_GUIDE_PX;
                    float l = area[0];
                    float t = area[1];
                    float r = area[0] + area[2];
                    float b = area[1] + area[3];
                    guide.setStyle(Paint.Style.FILL);
                    if (guideFull) {
                        c.drawRect(l, t, l + g, b, guide);
                        c.drawRect(r - g, t, r, b, guide);
                        c.drawRect(l, t, r, t + g, guide);
                        c.drawRect(l, b - g, r, b, guide);
                    } else {
                        float arm = Math.min(Theme.HUD_GUIDE_CORNER_PX, Math.min(area[2], area[3]) / 2f);
                        c.drawRect(l, t, l + arm, t + g, guide);
                        c.drawRect(l, t, l + g, t + arm, guide);
                        c.drawRect(r - arm, t, r, t + g, guide);
                        c.drawRect(r - g, t, r, t + arm, guide);
                        c.drawRect(l, b - g, l + arm, b, guide);
                        c.drawRect(l, b - arm, l + g, b, guide);
                        c.drawRect(r - arm, b - g, r, b, guide);
                        c.drawRect(r - g, b - arm, r, b, guide);
                    }
                    guide.setTextAlign(Paint.Align.LEFT);
                    for (int i = 0; i < 4; i++) {
                        c.drawText(guideText[i], guideTextX[i], guideTextY[i], guide);
                    }
                    guide.setTextAlign(Paint.Align.RIGHT);
                    for (int i = 4; i < 8; i++) {
                        c.drawText(guideText[i], guideTextX[i], guideTextY[i], guide);
                    }
                }""");
        // L15a: the real HUD window is never filled opaque (the car's minimap shows through); only paint(), the previews' and Layout canvas's entry, fills black
        p.same("HudView", "protected void onDraw(Canvas c)", "{ paintContent(c); }");
        p.same("HudView", "void paint(Canvas c)", "{ c.drawColor(Theme.hudBg); paintContent(c); }");
        p.times("HudView", "c.drawColor(", 1);
        p.times("HudView", "PorterDuff", 0);
        p.same("HudView", "private void paintContent(Canvas c)", """
                {
                    if (carMode != null) {
                        drawCar(c);
                    }
                    if (sprintShow) {
                        drawSprint(c);
                    }
                    boolean drawSign = signOn || signFade.visible(Anim.now());
                    if (drawSign) {
                        c.save();
                        c.translate(boxLeft, boxTop);
                        renderer.draw(c, boxPx / 2, boxPx / 2, signPx, boxPx / 2, sign);
                        renderer.drawBorder(c, 0, 0, boxPx, boxPx, Theme.HUD_BORDER_PX, Theme.HUD_BORDER_RADIUS_PX, sign);
                        c.restore();
                        camBadge.drawHud(c, camera, boxLeft, boxTop, boxPx, area, getWidth(), getHeight());
                        if (camBadge.rolling()) {
                            invalidate();
                        }
                    }
                    painter.play(c, draw, sigFrozen, Anim.now());
                    if (powerShow) {
                        power.draw(c, powerBox[0], powerBox[1]);
                    }
                    if (bsmCfg.on && bsmState.active(Anim.now())) {
                        bsmPainter.draw(c, area, bsmState, bsmCfg, bsmFrozen, Anim.now());
                    }
                    if (drawSign) {
                        edge.draw(c, sign, Theme.EDGE_NIGHT, area);
                    }
                    if (guides) {
                        drawGuides(c);
                    }
                }""");
        p.same("HudView", "void setArea(int[] next, int[] insets, boolean lines)", """
                {
                    if (java.util.Arrays.equals(area, next) && java.util.Arrays.equals(stored, insets) && guides == lines && guideLabels[0] != null) {
                        return;
                    }
                    area = next.clone();
                    stored = insets.clone();
                    guides = lines;
                    guideLabels[0] = HudLayout.guideLabel("L", stored[0], area[0]);
                    guideLabels[1] = HudLayout.guideLabel("R", stored[2], Theme.HUD_WIDTH_PX - area[0] - area[2]);
                    guideLabels[2] = HudLayout.guideLabel("T", stored[1], area[1]);
                    guideLabels[3] = HudLayout.guideLabel("B", stored[3], Theme.HUD_HEIGHT_PX - area[1] - area[3]);
                    guideY = HudLayout.guideBaselines(area, Theme.HUD_GUIDE_PX, Theme.HUD_GUIDE_LABEL_GAP_PX, guide.ascent(), guide.descent());
                    float edge = Theme.HUD_GUIDE_PX + Theme.HUD_GUIDE_LABEL_GAP_PX;
                    HudLayout.guideTexts(guideLabels, HudLayout.guideLeft(area, edge), HudLayout.guideRight(area, edge), guideY, guideText, guideTextX, guideTextY);
                    if (!guideReadouts) {
                        java.util.Arrays.fill(guideText, "");
                    }
                    invalidate();
                }""");
        p.same("HudView", "void signShown(boolean on)", "{ if (signOn != on) { signOn = on; long now = Anim.now(); signFade.set(on, now, !sigFrozen && carMode == null); applyFades(now); frames(); invalidate(); } }");
        p.times("HudView", "WindowManager.LayoutParams", 0);
        // Every write to the two flags, so a third one (a guide forced on, a sign forced off) shows
        p.times("HudView", "guides=lines;", 1);
        p.times("HudView", "guides=", 2);
        p.times("HudView", "signOn=", 2);
    }

    static void areaWired() throws Exception {
        SourcePins p = pins();
        // The edge is moved to the area's corner, then clipped to it, then drawn at the area's size, then put back
        p.same("EdgePainter", "void draw(Canvas c, SignState sign, int[] colours, int[] area)", 2, """
                {
                    c.save();
                    c.translate(area[0], area[1]);
                    c.clipRect(0, 0, area[2], area[3]);
                    draw(c, sign, colours, area[2], area[3]);
                    c.restore();
                }""");
        p.times("EdgePainter", "c.translate(", 1);
        p.times("EdgePainter", "c.save()", 1);
        p.times("EdgePainter", "c.restore()", 1);
        // The window keeps the area in one field, takes it in one place, and cuts the box and the sign to it
        p.times("HudWindow", "HudLayout.fullArea()", 1);
        p.times("HudWindow", "area =", 2);
        p.same("HudWindow", "void area(int[] next, int[] insets)", """
                {
                    if (java.util.Arrays.equals(area, next) && java.util.Arrays.equals(stored, insets)) {
                        return;
                    }
                    area = next.clone();
                    stored = insets.clone();
                    if (window != null) {
                        apply();
                    }
                }""");
        p.same("HudWindow", "void place(int x, int y, int size)", """
                {
                    int s = HudLayout.clampSize(size);
                    placeAt(HudLayout.left(x, s, area), HudLayout.top(y, s, area), s, HudModes.Move.NONE);
                }""");
        p.same("HudWindow", "static void adjust(int[] area, int[] stored)", """
                {
                    if (current != null && !current.preview) {
                        current.area(area, stored);
                    }
                }""");
        p.same("HudWindow", "private void apply()", """
                {
                    int[] w = HudLayout.windowAt(sign.look.edge, preview, guides, arrowsOn || powerOn || bsmCfg.on || bsmDemoOn, sprint.on(), motion.x(), motion.y(), motion.size(), area);
                    window.place(w[0], w[1], w[2], w[3]);
                    view.setArea(area, stored, guides);
                    view.guideFull(guideFull);
                    view.signShown(drawn());
                    view.signalFrozen(preview && !sigDemoOn);
                    view.looks(sigSpec);
                    view.arrows(arrowsOn, boxAt(arrowMotionL, arrowL), boxAt(arrowMotionR, arrowR));
                    view.signals(shownLeft(), shownRight());
                    view.bsmConfig(bsmCfg.withOn(bsmCfg.on || bsmDemoOn));
                    view.bsmFrozen(false);
                    view.bsm(shownBsmLeft(), shownBsmRight());
                    if (powerLook != null) {
                        view.power(powerOn, powerLook, boxAt(powerMotion, powerBox), shownAccel(), shownRegen(), glides());
                    }
                    int[] meter = sprint.frame(HudLayout.box(motion.x(), motion.y(), motion.size(), area), area);
                    view.sprint(meter != null, meter, sprint.picture());
                    view.layoutBox(w[4], w[5], HudLayout.extent(motion.size(), area), HudLayout.diameter(motion.size(), area));
                }""");
        p.same("HudWindow", "public void show(RailState state, SignState next)", """
                {
                    rest = state.hudSign();
                    parked = state.signHidden;
                    if (played != null && (state.warn > 0 || state.caution > 0)) {
                        played = null;
                    }
                    if (view != null) {
                        view.signShown(drawn());
                    }
                    take(played != null ? played : rest);
                }""");
        p.same("HudWindow", "private void take(SignState mine)", """
                {
                    boolean edgeChanged = mine.look.edge != sign.look.edge;
                    sign = mine;
                    if (view != null) {
                        if (edgeChanged && window != null) {
                            apply();
                        }
                        view.show(mine);
                    }
                }""");
        p.times("HudPage", "preview.area(prefs.hudArea(), prefs.hudInsets());", 4);
        p.times("HudPage", "HudWindow.adjust(prefs.hudArea(), prefs.hudInsets());", 2);
    }

    /** The activity cannot run on the JVM, so its calls into the check are pinned in the source (refuter 179 plants A and B). */
    static void carWiring() throws Exception {
        SourcePins p = pins();
        p.times("SpeedLimitActivity", "private void refresh() { followTheme(); syncCheck();", 1);
        p.same("SpeedLimitActivity", "protected void onPause()", """
                {
                    startRetry.cancel();
                    refresher.stop();
                    ScreenCheck.get(this).leftPage();
                    super.onPause();
                }""");
        p.same("SpeedLimitActivity", "private void syncCheck()", """
                {
                    watchCar();
                    markCheck(checkButton, ScreenCheck.get(this).mode());
                }""");
        p.same("SpeedLimitActivity", "private void watchCar()", """
                {
                    ScreenCheck check = ScreenCheck.get(this);
                    if (!check.isOn()) {
                        return;
                    }
                    carGear = Event.Gear.UNKNOWN;
                    carKmh = Double.NaN;
                    carFeed.pollSpeed();
                    carFeed.pollGear();
                    check.carState(carGear, carKmh, prefs.keepChecks());
                }""");
        // The switch and Hide/Show each read the car right after they act (L16: no Back or Next any more); nothing else draws the check
        p.times("SpeedLimitActivity", "syncCheck();", 3);
        // L16a: the real check reads the car on its own timer, wherever the user is: started in set(), stopped in off()
        p.times("ScreenCheck", "new CarWatch(context.getApplicationContext())", 1);
        p.times("ScreenCheck", "watch.start(this);", 1);
        p.times("ScreenCheck", "watch.stop();", 1);
        p.times("ScreenCheck", "check.carState(gear, kmh, new AppPrefs(context).keepChecks());", 1);
        // L16 S1: no step guide anywhere in the check
        for (String cls : new String[] {"ScreenCheck", "CheckGeometry", "CheckView", "SpeedLimitActivity"}) {
            String src = p.flat(cls);
            check(!src.contains("stepAllows") && !src.contains("CAR_GFX_STEPS") && !src.contains("CAR_GFX_GEARS") && !src.contains("stepName")
                    && !src.contains("stepLabel") && !src.contains("intstep") && !src.contains("booleannext()") && !src.contains("booleanback()"),
                    cls + " has no step guide");
        }
        check(!p.flat("Theme").contains("CAR_GFX_STEPS") && !p.flat("Theme").contains("CAR_GFX_GEARS") && !p.flat("Theme").contains("CAR_GFX_STOPPED_KMH"), "no step tables in Theme");
        check(!p.flat("SpeedLimitActivity").contains("\"Back\"") && !p.flat("SpeedLimitActivity").contains("\"Next\""), "no Back or Next button");
        // L16 S4: the switch sits once in the developer block of About
        String about = p.body("SettingsActivity", "private void about()", 1);
        String flatAbout = SourcePins.squash(about);
        int dev = flatAbout.indexOf("if(prefs.devMode()){");
        int sw = flatAbout.indexOf("widgets.toggle(DevMode.KEEP_CHECKS_LABEL,DevMode.KEEP_CHECKS_NOTE,AppPrefs.KEEP_CHECKS,");
        check(dev >= 0 && sw > dev && sw == flatAbout.lastIndexOf("widgets.toggle(DevMode.KEEP_CHECKS_LABEL"), "one switch inside the developer block");
        p.times("SpeedLimitActivity", "markCheck(self[0], check.mode());", 0);
        // The Hide row shows in both car graphics looks; the stop note shows after the car moved
        p.times("SpeedLimitActivity", "stopNote", 0);
        p.times("SpeedLimitActivity", "show(hudStatus, HomeCards.hudLine(ScreenCheck.get(this).stoppedByMotion(), modes.dynamicActive(), modes.navActive()));", 1);
        p.times("SpeedLimitActivity", "boolean on = ScreenCheck.isCar(check.mode());", 1);
        // What a marker really draws, stroke included, stays inside its box, which is inside the visible area
        int[][] sets = {{110, 20, 108, 156}, {0, 0, 0, 0}};
        for (int[] in : sets) {
            for (int k = 0; k < 4; k++) {
                int[] b = CheckGeometry.markerBox(k, 1440, 480, in);
                float[] ink = CheckGeometry.markerInk(k, b);
                check(ink[0] >= in[0] && ink[1] >= in[1] && ink[2] <= 1440 - in[2] && ink[3] <= 480 - in[3],
                        "marker " + k + " drawn extent " + java.util.Arrays.toString(ink) + " is inside the area");
            }
        }
    }

    /** The screen check draws once and allocates nothing: every method onDraw reaches is pinned whole, so a new object or label shows. */
    static void checkView() throws Exception {
        SourcePins p = pins();
        p.same("CheckView", "protected void onDraw(Canvas c)", """
                {
                    if (car) {
                        drawCar(c, getWidth(), getHeight());
                    } else if (matrix) {
                        drawMatrix(c, getWidth(), getHeight());
                    } else {
                        drawRulers(c, getWidth(), getHeight());
                    }
                }""");
        p.same("CheckView", "private void drawMatrix(Canvas c, int w, int h)", """
                {
                    int cell = Theme.MATRIX_CELL_PX;
                    int cols = CheckGeometry.cols(w);
                    for (int col = 0; col < cols; col++) {
                        for (int row = 0; row < rows; row++) {
                            fill.setColor(CheckGeometry.tone(col, row));
                            c.drawRect(col * cell, row * cell, (col + 1) * cell, (row + 1) * cell, fill);
                        }
                    }
                    for (int col = 0; col <= cols; col++) {
                        line(c, col * cell, 0, col * cell, h, CheckGeometry.isMajor(col));
                    }
                    for (int row = 0; row <= rows; row++) {
                        line(c, 0, row * cell, w, row * cell, CheckGeometry.isMajor(row));
                    }
                    text.setTextAlign(Paint.Align.LEFT);
                    text.setColor(Theme.SCREEN_CHECK_INK);
                    for (int col = 0; col < cols; col++) {
                        for (int row = 0; row < rows; row++) {
                            float x = col * cell + Theme.RULER_NUMBER_GAP_PX;
                            text.setTextSize(Theme.MATRIX_NAME_PX);
                            c.drawText(names[col * rows + row], x, row * cell + Theme.MATRIX_NAME_PX, text);
                            text.setTextSize(Theme.MATRIX_COORD_PX);
                            c.drawText(pixels[col * rows + row], x, (row + 1) * cell - Theme.RULER_NUMBER_GAP_PX, text);
                        }
                    }
                }""");
        p.same("CheckView", "private void line(Canvas c, float x1, float y1, float x2, float y2, boolean major)", """
                {
                    fill.setColor(major ? Theme.MATRIX_MAJOR_COLOUR : Theme.MATRIX_LINE_COLOUR);
                    fill.setStrokeWidth(major ? Theme.MATRIX_MAJOR_PX : Theme.MATRIX_LINE_PX);
                    c.drawLine(x1, y1, x2, y2, fill);
                }""");
        p.same("CheckView", "private void drawRulers(Canvas c, int w, int h)", """
                {
                    fill.setColor(Theme.GRID_COLOUR);
                    fill.setStrokeWidth(Theme.GRID_STROKE_PX);
                    for (int i = 0; i < CheckGeometry.gridLines(); i++) {
                        float x = CheckGeometry.gridAt(i, w);
                        float y = CheckGeometry.gridAt(i, h);
                        c.drawLine(x, 0, x, h, fill);
                        c.drawLine(0, y, w, y, fill);
                    }
                    text.setTextSize(textPx * Theme.GRID_TEXT_SCALE);
                    text.setTextAlign(Paint.Align.CENTER);
                    for (int i = 0; i < CheckGeometry.gridLines(); i++) {
                        word(c, gridAcross[i], CheckGeometry.gridAt(i, w), h * Theme.GRID_LABEL_X_AT, Theme.SCREEN_CHECK_INK);
                        word(c, gridDown[i], w * Theme.GRID_LABEL_Y_AT, CheckGeometry.gridAt(i, h), Theme.SCREEN_CHECK_INK);
                    }
                    text.setTextSize(textPx);
                    for (int side = 0; side < Theme.RULER_LETTERS.length(); side++) {
                        ruler(c, side, w, h);
                    }
                    centre(c, w, h);
                }""");
        // The numbers of the top and bottom rulers sit on the inner side of the tick, each side by its own baseline
        p.same("CheckView", "private void ruler(Canvas c, int side, int w, int h)", """
                {
                    int colour = Theme.RULER_COLOURS[side];
                    float at = Theme.RULER_AT[side];
                    boolean sideways = side == CheckGeometry.LEFT || side == CheckGeometry.RIGHT;
                    float line = textPx * (1 + Theme.GRID_TEXT_SCALE);
                    float base = sideways ? h * at : w * at;
                    fill.setColor(colour);
                    fill.setStrokeWidth(Theme.RULER_STROKE_PX);
                    for (int i = 0; i < CheckGeometry.ticks(); i++) {
                        float d = CheckGeometry.tickAt(i);
                        boolean isLong = CheckGeometry.isLong(i);
                        float half = (isLong ? Theme.RULER_LONG_LEN_PX : Theme.RULER_TICK_LEN_PX) / 2f;
                        float number = base + CheckGeometry.numberRow(i) * line;
                        if (side == CheckGeometry.LEFT || side == CheckGeometry.RIGHT) {
                            float x = side == CheckGeometry.LEFT ? d : w - d;
                            c.drawLine(x, base - half, x, isLong ? number : base + half, fill);
                            if (isLong) {
                                text.setTextAlign(side == CheckGeometry.LEFT ? Paint.Align.LEFT : Paint.Align.RIGHT);
                                float gap = side == CheckGeometry.LEFT ? Theme.RULER_NUMBER_GAP_PX : -Theme.RULER_NUMBER_GAP_PX;
                                word(c, rulerLabels[side][i], x + gap, number + textPx / 2f, colour);
                            }
                        } else {
                            float y = side == CheckGeometry.TOP ? d : h - d;
                            c.drawLine(base - half, y, base + half, y, fill);
                            if (isLong) {
                                text.setTextAlign(Paint.Align.LEFT);
                                word(c, rulerLabels[side][i], base + half + Theme.RULER_NUMBER_GAP_PX, CheckGeometry.numberBaseline(side, y, textPx), colour);
                            }
                        }
                    }
                }""");
        p.times("CheckView", "CheckGeometry.numberBaseline(", 1);
        p.same("CheckView", "private void prepareCar(int w, int h)", """
                {
                    carLabels = new String[Math.max(lines(w), lines(h))];
                    for (int i = 0; i < carLabels.length; i++) {
                        carLabels[i] = String.valueOf(lineAt(i));
                    }
                    for (int k = 0; k < markerTexts.length; k++) {
                        boxes[k] = CheckGeometry.markerBox(k, w, h, insets);
                        strokes[k] = CheckGeometry.markerLines(k, boxes[k]);
                        markerTexts[k] = CheckGeometry.markerLabel(k, w, h, insets);
                    }
                    buildText = CheckGeometry.buildLabel(build);
                }""");
        p.same("CheckView", "private void drawCar(Canvas c, int w, int h)", """
                {
                    for (int i = 0; i < lines(w); i++) {
                        carLine(c, lineAt(i), 0, lineAt(i), h, strong(i));
                    }
                    for (int i = 0; i < lines(h); i++) {
                        carLine(c, 0, lineAt(i), w, lineAt(i), strong(i));
                    }
                    text.setTextSize(Theme.CAR_GFX_TEXT_PX);
                    text.setTextAlign(Paint.Align.CENTER);
                    for (int i = 0; i < lines(w); i++) {
                        if (labelled(i)) {
                            word(c, carLabels[i], lineAt(i), h * Theme.GRID_LABEL_X_AT, Theme.CAR_GFX_COLOUR);
                        }
                    }
                    for (int i = 0; i < lines(h); i++) {
                        if (labelled(i)) {
                            word(c, carLabels[i], w * Theme.GRID_LABEL_Y_AT, lineAt(i), Theme.CAR_GFX_COLOUR);
                        }
                    }
                    fill.setColor(Theme.CAR_GFX_COLOUR);
                    fill.setStrokeWidth(Theme.CAR_GFX_MARKER_STROKE_PX);
                    for (int k = 0; k < markerTexts.length; k++) {
                        int[] b = boxes[k];
                        marker(c, k, b);
                        boolean right = k == CheckGeometry.TOP_RIGHT || k == CheckGeometry.BOTTOM_RIGHT;
                        boolean bottom = k == CheckGeometry.BOTTOM_LEFT || k == CheckGeometry.BOTTOM_RIGHT;
                        text.setTextAlign(right ? Paint.Align.RIGHT : Paint.Align.LEFT);
                        word(c, markerTexts[k], right ? b[0] - Theme.CAR_GFX_GAP_PX : b[2] + Theme.CAR_GFX_GAP_PX,
                                bottom ? b[3] : b[1] + Theme.CAR_GFX_TEXT_PX, Theme.CAR_GFX_COLOUR);
                    }
                    int[] first = boxes[CheckGeometry.TOP_LEFT];
                    text.setTextAlign(Paint.Align.LEFT);
                    word(c, buildText, first[2] + Theme.CAR_GFX_GAP_PX, first[1] + 2 * Theme.CAR_GFX_TEXT_PX + Theme.CAR_GFX_GAP_PX,
                            Theme.CAR_GFX_COLOUR);
                }""");
        p.same("CheckView", "private void marker(Canvas c, int corner, int[] b)", """
                {
                    fill.setStyle(Paint.Style.FILL);
                    if (corner == CheckGeometry.TOP_LEFT) {
                        c.drawRect(b[0], b[1], b[2], b[3], fill);
                    } else if (corner == CheckGeometry.BOTTOM_LEFT || corner == CheckGeometry.BOTTOM_RIGHT) {
                        for (float[] l : strokes[corner]) {
                            c.drawLine(l[0], l[1], l[2], l[3], fill);
                        }
                    } else if (corner == CheckGeometry.TOP_RIGHT) {
                        fill.setStyle(Paint.Style.STROKE);
                        c.drawCircle((b[0] + b[2]) / 2f, (b[1] + b[3]) / 2f, (b[2] - b[0]) / 2f - Theme.CAR_GFX_MARKER_STROKE_PX / 2f, fill);
                        fill.setStyle(Paint.Style.FILL);
                    }
                }""");
        p.same("CheckView", "private void carLine(Canvas c, float x1, float y1, float x2, float y2, boolean labelled)", """
                {
                    fill.setColor(labelled ? Theme.CAR_GFX_MAJOR_COLOUR : Theme.CAR_GFX_GRID_COLOUR);
                    fill.setStrokeWidth(labelled ? Theme.CAR_GFX_MAJOR_PX : Theme.CAR_GFX_LINE_PX);
                    c.drawLine(x1, y1, x2, y2, fill);
                }""");
        p.same("CheckView", "private void centre(Canvas c, int w, int h)", """
                {
                    text.setTextAlign(Paint.Align.CENTER);
                    float line = textPx * (1 + Theme.GRID_TEXT_SCALE);
                    float boxW = text.measureText(sizeText) / 2f + textPx / 2f;
                    fill.setColor(Theme.MATRIX_TONES[0]);
                    c.drawRect(w / 2f - boxW, h / 2f - line, w / 2f + boxW, h / 2f + line / 2f, fill);
                    word(c, sizeText, w / 2f, h / 2f, Theme.SCREEN_CHECK_INK);
                }""");
        p.same("CheckView", "private void word(Canvas c, String s, float x, float y, int colour)", """
                {
                    text.setStyle(Paint.Style.STROKE);
                    text.setStrokeWidth(Theme.SCREEN_CHECK_OUTLINE_PX);
                    text.setColor(Theme.SCREEN_CHECK_OUTLINE);
                    c.drawText(s, x, y, text);
                    text.setStyle(Paint.Style.FILL);
                    text.setColor(colour);
                    c.drawText(s, x, y, text);
                }""");
        // The labels are made once, when the size is known, and only there
        p.same("CheckView", "protected void onSizeChanged(int w, int h, int oldw, int oldh)", """
                {
                    for (int side = 0; side < rulerLabels.length; side++) {
                        for (int i = 0; i < CheckGeometry.ticks(); i++) {
                            rulerLabels[side][i] = CheckGeometry.rulerLabel(side, CheckGeometry.tickAt(i));
                        }
                    }
                    for (int i = 0; i < CheckGeometry.gridLines(); i++) {
                        gridAcross[i] = CheckGeometry.gridLabel(true, i);
                        gridDown[i] = CheckGeometry.gridLabel(false, i);
                    }
                    sizeText = CheckGeometry.sizeLabel(w, h);
                    int cols = CheckGeometry.cols(w);
                    rows = CheckGeometry.rows(h);
                    names = new String[cols * rows];
                    pixels = new String[cols * rows];
                    for (int c = 0; c < cols; c++) {
                        for (int r = 0; r < rows; r++) {
                            names[c * rows + r] = CheckGeometry.cellName(c, r);
                            pixels[c * rows + r] = CheckGeometry.cellPixel(c, r);
                        }
                    }
                    if (car) {
                        prepareCar(w, h);
                    }
                }""");
        // What onDraw reaches in CheckGeometry is arithmetic only
        p.same("CheckGeometry", "static int ticks()", "{ return Theme.RULER_REACH_PX / Theme.RULER_TICK_PX + 1; }");
        p.same("CheckGeometry", "static int tickAt(int i)", "{ return i * Theme.RULER_TICK_PX; }");
        p.same("CheckGeometry", "static boolean isLong(int i)", "{ return i % Theme.RULER_LONG_EVERY == 0; }");
        p.same("CheckGeometry", "static float numberRow(int i)", """
                {
                    int last = (ticks() - 1) / Theme.RULER_LONG_EVERY;
                    return i / Theme.RULER_LONG_EVERY - last / 2f;
                }""");
        p.same("CheckGeometry", "static float numberBaseline(int side, float y, float textPx)",
                "{ return side == TOP ? y + textPx : y - Theme.RULER_NUMBER_GAP_PX; }");
        p.same("CheckGeometry", "static int gridLines()", "{ return Theme.PERCENT / Theme.GRID_PCT - 1; }");
        p.same("CheckGeometry", "static float gridAt(int i, float length)", "{ return length * (i + 1) * Theme.GRID_PCT / Theme.PERCENT; }");
        p.same("CheckGeometry", "static int cols(int width)", "{ return (width + Theme.MATRIX_CELL_PX - 1) / Theme.MATRIX_CELL_PX; }");
        p.same("CheckGeometry", "static int rows(int height)", "{ return (height + Theme.MATRIX_CELL_PX - 1) / Theme.MATRIX_CELL_PX; }");
        p.same("CheckGeometry", "static int tone(int col, int row)", "{ return Theme.MATRIX_TONES[(col + row) % 2]; }");
        p.same("CheckGeometry", "static boolean isMajor(int i)", "{ return i % Theme.MATRIX_MAJOR_EVERY == 0; }");
        p.same("CheckGeometry", "static int fineLines(int length)", "{ return length / Theme.CAR_GFX_FINE_GRID_PX + 1; }");
        p.same("CheckGeometry", "static int fineLineAt(int i)", "{ return i * Theme.CAR_GFX_FINE_GRID_PX; }");
        p.same("CheckGeometry", "static boolean fineStrong(int i)", "{ return fineLineAt(i) % Theme.CAR_GFX_FINE_STRONG_EVERY_PX == 0; }");
        p.same("CheckGeometry", "static boolean fineLabelled(int i)", "{ return fineLineAt(i) % Theme.CAR_GFX_FINE_LABEL_EVERY_PX == 0; }");
        // CheckView picks the fine grid from the mode alone, and each helper keeps the 10 px look for the other mode
        p.times("CheckView", "this.fine = mode == ScreenCheck.CAR_GRAPHICS_FINE;", 1);
        p.same("CheckView", "private int lines(int length)", "{ return fine ? CheckGeometry.fineLines(length) : CheckGeometry.carLines(length); }");
        p.same("CheckView", "private int lineAt(int i)", "{ return fine ? CheckGeometry.fineLineAt(i) : CheckGeometry.carLineAt(i); }");
        p.same("CheckView", "private boolean strong(int i)", "{ return fine ? CheckGeometry.fineStrong(i) : CheckGeometry.carLabelled(i); }");
        p.same("CheckView", "private boolean labelled(int i)", "{ return fine ? CheckGeometry.fineLabelled(i) : CheckGeometry.carLabelled(i); }");
        // the numbers of the top and bottom rulers sit on the inner side of the tick
        float px = 36f;
        check(CheckGeometry.numberBaseline(CheckGeometry.TOP, 0, px) >= px, "a top number at the edge fits below the edge");
        check(CheckGeometry.numberBaseline(CheckGeometry.BOTTOM, 480, px) < 480, "a bottom number at the edge sits above it");
        check(CheckGeometry.numberBaseline(CheckGeometry.TOP, 100, px) > 100, "a top number is below its tick");
        check(CheckGeometry.numberBaseline(CheckGeometry.BOTTOM, 100, px) < 100, "a bottom number is above its tick");
    }

    static void areaStored() throws Exception {
        String[] keys = {SettingsCodec.HUD_INSET_LEFT, SettingsCodec.HUD_INSET_TOP, SettingsCodec.HUD_INSET_RIGHT,
            SettingsCodec.HUD_INSET_BOTTOM};
        eq(4, SettingsCodec.HUD_INSETS.length);
        java.util.List<String> reset = java.util.Arrays.asList(SettingsCodec.RESET_KEYS);
        java.util.List<String> section = java.util.Arrays.asList(SectionKeys.of(SettingsPages.DISPLAY_HUD));
        for (String k : keys) {
            check(reset.contains(k), "Reset covers " + k);
            check(section.contains(k), "the HUD section reset covers " + k);
            check(java.util.Arrays.asList(SettingsCodec.HUD_INSETS).contains(k), "listed in HUD_INSETS " + k);
        }
        // The four sliders, Reset area, the edge drawn in the area and its clip are pinned whole in borderWired and areaWired
    }

    static void edges() {
        for (int size : new int[] {10, 60, 100}) {
            int e = HudLayout.extent(size);
            // S112, L11b 2: both run the full 0-100 %, the whole box stays on the display, so at the display edge the ring is a margin short of it
            eq(0, HudLayout.left(0, size));
            eq(0, HudLayout.top(0, size));
            eq(1440 - e, HudLayout.left(100, size));
            eq(480 - e, HudLayout.top(100, size));
            check(HudLayout.left(7, size) > 0, "7 % is off the edge");
            check(HudLayout.top(80, size) > HudLayout.top(60, size) || size == 100, "80 % is below 60 %");
        }
        eq(0, HudLayout.clampX(-50));
        eq(3, HudLayout.clampX(3));
        eq(100, HudLayout.clampX(250));
        eq(37, HudLayout.clampX(37));
        eq(0, HudLayout.clampY(-50));
        eq(80, HudLayout.clampY(80));
        eq(100, HudLayout.clampY(250));
        eq(37, HudLayout.clampY(37));
        eq(10, HudLayout.clampSize(0));
        eq(100, HudLayout.clampSize(999));
        eq(100, HudLayout.clampSize(160));
        eq(100, HudLayout.clampSize(100));
    }

    static void arrows() {
        eq(51, HudLayout.stepX(50, 1));
        eq(49, HudLayout.stepX(50, -1));
        eq(100, HudLayout.stepX(100, 1));
        eq(0, HudLayout.stepX(0, -1));
        eq(6, HudLayout.stepX(7, -1));
        eq(51, HudLayout.stepY(50, 1));
        eq(0, HudLayout.stepY(0, -1));
        eq(100, HudLayout.stepY(100, 1));
        eq(100, HudLayout.stepY(99, 1));
        // Holding right from 7 moves 93 times, then no step changes anything: the repeat can stop there
        int pct = 7;
        int moves = 0;
        while (true) {
            int next = HudLayout.stepX(pct, 1);
            if (next == pct) {
                break;
            }
            pct = next;
            moves++;
            check(moves <= 100, "the hold does not end");
        }
        eq(100, pct);
        eq(93, moves);
    }

    /* ------------------------------------------------------------------ S154 places */

    private static final int[] SIZES = {10, 45, 60, 70, 100};
    private static final int[][] INSETS = {{110, 0, 112, 138}, {0, 0, 0, 0}, {300, 300, 300, 300}};

    private static boolean meets(int[] box, int[] v) {
        return box[0] < v[0] + v[2] && box[0] + box[2] > v[0] && box[1] < v[1] + v[3] && box[1] + box[2] > v[1];
    }

    private static int[] placeBox(int choice, HudMode mode, boolean nav, int size, int[] area) {
        int[] p = HudPlaces.choicePlace(choice, mode, nav, size, area);
        return HudLayout.box(p[0], p[1], size, area);
    }

    private static List<Integer> toList(int[] a) {
        List<Integer> out = new ArrayList<>();
        for (int v : a) {
            out.add(v);
        }
        return out;
    }

    /** J1 to J9: the four places, every mode, size and inset set; the gear and the car view come from one table. */
    static void places() {
        eq(Arrays.asList("Left", "Beside gear", "Right of gear", "Bottom right"), Arrays.asList(HudPlaces.CHOICE_NAMES));
        eq(Arrays.asList(30, 134, 178, 208, 297), Arrays.asList(HudLayout.extent(10), HudLayout.extent(45), HudLayout.extent(60), HudLayout.extent(70), HudLayout.extent(100)));
        eq(20, Theme.HUD_GEAR_GAP_PX);
        // J5: one table; the seam shifts the gear and the box 190 px left, and Navigation is that state
        eq(Arrays.asList(503, 130, 42, 55), toList(HudCar.gearBox(HudMode.DYNAMIC, false)));
        eq(Arrays.asList(321, 130, 43, 66), toList(HudCar.gearBox(HudMode.DYNAMIC, true)));
        eq(toList(HudCar.gearBox(HudMode.DYNAMIC, true)), toList(HudCar.gearBox(HudMode.NAVIGATION, false)));
        eq(Arrays.asList(695, 130, 50, 55), toList(HudCar.gearBox(HudMode.STANDARD, false)));
        eq(toList(HudCar.gearBox(HudMode.STANDARD, false)), toList(HudCar.gearBox(HudMode.STANDARD, true)));
        // the car view rows measured again by L8 (designer-24)
        eq(Arrays.asList(695, 30, 414, 270), toList(HudCar.carView(HudMode.DYNAMIC, false)));
        eq(Arrays.asList(512, 30, 416, 274), toList(HudCar.carView(HudMode.DYNAMIC, true)));
        eq(toList(HudCar.carView(HudMode.DYNAMIC, true)), toList(HudCar.carView(HudMode.NAVIGATION, false)));
        check(HudCar.carView(HudMode.STANDARD, false) == null && HudCar.carView(HudMode.STANDARD, true) == null, "Standard has no car view");
        check(!HudCar.navigating(), "no navigation signal yet: the seam stays false");
        int[] area = HudLayout.area(110, 0, 112, 138);
        // J1 by numbers at 45 % (extent 134), default insets: left, beside the gear, right of it, bottom right
        // L11a, D26 fault 4: Left is the ring on the area's left edge, 94 px down: the box a margin (26) past the left and above the 94
        eq(Arrays.asList(110 - 26, 94 - 26), toList(HudPlaces.choicePlace(HudPlaces.LEFT, HudMode.STANDARD, false, 45, area)));
        eq(Arrays.asList(695 - 20 - 134, 157 - 67), toList(HudPlaces.choicePlace(HudPlaces.BESIDE, HudMode.STANDARD, false, 45, area)));
        eq(Arrays.asList(745 + 20, 157 - 67), toList(HudPlaces.choicePlace(HudPlaces.RIGHT_OF, HudMode.STANDARD, false, 45, area)));
        eq(Arrays.asList(1328 - 134 + 26, 342 - 134 + 26), toList(HudPlaces.choicePlace(HudPlaces.CORNER, HudMode.STANDARD, false, 45, area)));
        eq(Arrays.asList(503 - 20 - 134, 157 - 67), toList(HudPlaces.choicePlace(HudPlaces.BESIDE, HudMode.DYNAMIC, false, 45, area)));
        eq(Arrays.asList(321 - 20 - 134, 163 - 67), toList(HudPlaces.choicePlace(HudPlaces.BESIDE, HudMode.NAVIGATION, false, 45, area)));
        eq(toList(HudPlaces.choicePlace(HudPlaces.BESIDE, HudMode.NAVIGATION, false, 45, area)), toList(HudPlaces.choicePlace(HudPlaces.BESIDE, HudMode.DYNAMIC, true, 45, area)));
        for (int[] in : INSETS) {
            int[] a = HudLayout.area(in[0], in[1], in[2], in[3]);
            for (int size : SIZES) {
                int e = HudLayout.extent(size, a);
                for (HudMode mode : HudMode.values()) {
                    int[] v = HudCar.carView(mode, false);
                    for (int choice = 1; choice <= 4; choice++) {
                        String what = "choice " + choice + " " + mode + " size " + size + " insets " + Arrays.toString(in);
                        int[] b = placeBox(choice, mode, false, size, a);
                        int mg = HudLayout.margin(size, a);
                        check(b[0] + mg >= a[0] && b[1] + mg >= a[1] && b[0] + e - mg <= a[0] + a[2] && b[1] + e - mg <= a[1] + a[3], what + " ring inside the area");
                        // J3 (L8): with the switch off nothing is blocked, so nothing is too large and no place is pushed off the car view; J4: Standard has no box and is never too large
                        if (choice == HudPlaces.LEFT) {
                            eq(Math.max(a[0], mg), b[0] + mg);   // L11b 2: at the display edge the ring stops short by the margin
                        }
                        if (choice == HudPlaces.CORNER) {
                            eq(Math.min(a[0] + a[2], Theme.HUD_WIDTH_PX - mg), b[0] + e - mg);
                            eq(Math.min(a[1] + a[3], Theme.HUD_HEIGHT_PX - mg), b[1] + e - mg);
                        }
                    }
                }
            }
        }
        // J2 (L8): right of the gear in Dynamic sits one gap right of the gear at every size, off; with the switch on it never overlaps the gear, the band or the picture, or says it cannot
        for (int size : new int[] {45, 60, 70, 100}) {
            int[] b = placeBox(HudPlaces.RIGHT_OF, HudMode.DYNAMIC, false, size, area);
            eq(503 + 42 + Theme.HUD_GEAR_GAP_PX, b[0]);
        }
        // J7: under a choice every mode has its own place; Standard's is not copied
        Map<String, Object> m = new HashMap<>();
        m.putAll(HudPlaces.choose(HudPlaces.BESIDE));
        check(!Arrays.equals(HudPlaces.box(m, HudMode.STANDARD), HudPlaces.box(m, HudMode.DYNAMIC)), "Dynamic has its own place");
        check(!Arrays.equals(HudPlaces.box(m, HudMode.DYNAMIC), HudPlaces.box(m, HudMode.NAVIGATION)), "Navigation has its own place");
        check(HudPlaces.placed(m, HudMode.DYNAMIC), "a choice places every mode");
        // J6: a size or an inset change re-applies it; the choice stays and nothing else is stored for it
        Map<String, Object> sized = HudPlaces.setPercent(m, 0, 0, 70);
        eq(Arrays.asList(SettingsCodec.HUD_SIZE), Arrays.asList(sized.keySet().toArray()));
        m.putAll(sized);
        eq(70, HudPlaces.size(m));
        eq(HudPlaces.BESIDE, HudPlaces.choice(m));
        eq(toList(placeBox(HudPlaces.BESIDE, HudMode.DYNAMIC, false, 70, HudPlaces.area(m))), toList(HudPlaces.box(m, HudMode.DYNAMIC)));
        m.putAll(HudPlaces.sideWrites(m, 0, 0));
        eq(0, HudPlaces.area(m)[0]);
        eq(toList(placeBox(HudPlaces.BESIDE, HudMode.DYNAMIC, false, 70, HudPlaces.area(m))), toList(HudPlaces.box(m, HudMode.DYNAMIC)));
        eq(HudPlaces.BESIDE, HudPlaces.choice(m));
        // with a choice the sign follows the area, so no side is held back by it
        eq(0, HudPlaces.boxes(m).length);
        // releasing keeps what every mode shows as its own stored place, and clears the choice
        int[][] shown = new int[3][];
        for (HudMode mode : HudMode.values()) {
            shown[mode.ordinal()] = HudPlaces.box(m, mode);
        }
        for (Map.Entry<String, Object> w : HudPlaces.release(m, 70).entrySet()) {
            if (w.getValue() == null) {
                m.remove(w.getKey());
            } else {
                m.put(w.getKey(), w.getValue());
            }
        }
        eq(0, HudPlaces.choice(m));
        for (HudMode mode : HudMode.values()) {
            eq(toList(shown[mode.ordinal()]), toList(HudPlaces.box(m, mode)));
        }
        check(HudPlaces.release(m, 70).isEmpty(), "nothing to release without a choice");
        // J9: an old percentage place, or any value that is not a choice, reads as custom
        Map<String, Object> old = new HashMap<>();
        old.put(SettingsCodec.HUD_X, 35);
        old.put(SettingsCodec.HUD_Y, 45);
        eq(0, HudPlaces.choice(old));
        old.put(SettingsCodec.HUD_PLACE, 9);
        eq(0, HudPlaces.choice(old));
        old.put(SettingsCodec.HUD_PLACE, "left");
        eq(0, HudPlaces.choice(old));
        check(!HudPlaces.placed(old, HudMode.DYNAMIC), "no choice: Dynamic still follows Standard");
    }

    /** J10, J16, J18: the per-state tables are on the display and named; one table serves the places and the Layout layer. */
    /** Rework 1 (refuter 217 p3, p4, p10): the Android-only bodies are pinned whole, since a view cannot run here. */
    static void reworkPins() throws Exception {
        SourcePins p = pins();
        // The sign's release-before-move rule is the Sign target's now: PositionTests J8 runs it, with the plant of a move that leaves the chosen place
        p.same("HudPage", "private void placeInfo()", """
                {
                    if (tooLarge == null) {
                        return;
                    }
                    Map<String, ?> m = prefs.hudStored();
                    int choice = HudPlaces.choice(m);
                    for (int i = 0; i < placeButtons.size(); i++) {
                        Ui.mark(context, placeButtons.get(i), choice == i + 1);
                    }
                    Ui.say(tooLarge, "");
                }""");
        p.same("HudView", "private void drawCar(Canvas c)", """
                {
                    car.setStrokeWidth(Theme.HUD_OUTLINE_PX);
                    car.setStrokeCap(Paint.Cap.ROUND);
                    car.setColor(Theme.hudMark);
                    car.setTextSize(labelPx);
                    car.setTextAlign(Paint.Align.CENTER);
                    int state = HudCar.state(carMode, HudCar.navigating());
                    drawBlock(c, HudCar.bands(state));
                    drawCruise(c);
                    drawRows(c, Theme.HUD_CAR_ROWS[state], Theme.HUD_CAR_NAMES[state], Theme.HUD_CAR_SHORT[state], 1, state);
                    if (state == Theme.HUD_CAR_STANDARD) {
                        drawRows(c, Theme.HUD_CAR_ROUTE_ROWS, Theme.HUD_CAR_ROUTE_NAMES, Theme.HUD_CAR_ROUTE_SHORT, Theme.LAYOUT_ROUTE_FADE, -1);
                    }
                }""");
        p.same("HudView", "private void drawRows(Canvas c, int[][] rows, String[] names, String[] shorts, float fade, int state)", """
                {
                    int lineAlpha = Math.round(Theme.LAYOUT_CAR_ALPHA * fade * Theme.ALPHA_MAX);
                    int fillAlpha = Math.round(Theme.LAYOUT_BOX_FILL_ALPHA * fade * Theme.ALPHA_MAX);
                    float textH = car.descent() - car.ascent();
                    for (int i = 0; i < rows.length; i++) {
                        int[] b = rows[i];
                        if (state > Theme.HUD_CAR_STANDARD && i == Theme.HUD_CAR_ICON_ROW) {
                            drawCarIcon(c, b);
                            continue;
                        }
                        car.setColor(Theme.hudMark);
                        car.setAlpha(fillAlpha);
                        car.setStyle(Paint.Style.FILL);
                        c.drawRect(b[0], b[1], b[0] + b[2], b[1] + b[3], car);
                        car.setAlpha(lineAlpha);
                        bracketRect(c, b);
                        if (state >= 0 && i == Theme.HUD_CAR_GEAR_ROW) {
                            drawGear(c, b, names[i], textH, rows, state == Theme.HUD_CAR_STANDARD ? Theme.HUD_CAR_ROUTE_ROWS : null);
                        } else if (state > Theme.HUD_CAR_STANDARD && i == Theme.HUD_CAR_VIEW_ROW) {
                            drawLanes(c, b, fade);
                            car.setAlpha(lineAlpha);
                            String name = HudBoxes.pick(names[i], shorts[i], measure, textH, b);
                            if (name != null) {
                                car.setStyle(Paint.Style.FILL);
                                car.setTextAlign(Paint.Align.CENTER);
                                c.drawText(name, b[0] + b[2] / 2f, b[1] + b[3] - Theme.LAYOUT_LABEL_GAP_PX - car.descent(), car);
                            }
                        } else {
                            String name = HudBoxes.pick(names[i], shorts[i], measure, textH, b);
                            if (name != null) {
                                car.setStyle(Paint.Style.FILL);
                                car.setTextAlign(Paint.Align.LEFT);
                                c.drawText(name, b[0] + Theme.LAYOUT_LABEL_GAP_PX + Theme.LAYOUT_LABEL_GAP_PX, b[1] + Theme.LAYOUT_LABEL_GAP_PX - car.ascent(), car);
                                car.setTextAlign(Paint.Align.CENTER);
                            }
                        }
                    }
                }""");
        p.same("HudView", "private void bracketRect(Canvas c, int[] b)", """
                {
                    car.setStyle(Paint.Style.STROKE);
                    float l = b[0];
                    float t = b[1];
                    float r = b[0] + b[2];
                    float bt = b[1] + b[3];
                    float arm = Math.min(Theme.LAYOUT_BRACKET_PX, Math.min(b[2], b[3]) * Theme.LAYOUT_BRACKET_MAX_SHARE);
                    c.drawLine(l, t + arm, l, t, car);
                    c.drawLine(l, t, l + arm, t, car);
                    c.drawLine(r - arm, t, r, t, car);
                    c.drawLine(r, t, r, t + arm, car);
                    c.drawLine(l, bt - arm, l, bt, car);
                    c.drawLine(l, bt, l + arm, bt, car);
                    c.drawLine(r - arm, bt, r, bt, car);
                    c.drawLine(r, bt, r, bt - arm, car);
                }""");
        p.same("HudView", "private void drawGear(Canvas c, int[] b, String name, float textH, int[][] rows, int[][] more)", """
                {
                    float[] g = HudBoxes.gear(b, labelPx);
                    car.setStyle(Paint.Style.FILL);
                    float[] at = HudBoxes.above(b, car.measureText(name), textH, rows, more, signOn ? boxLeft : 0, boxTop, signOn ? boxPx : 0);
                    if (at != null) {
                        c.drawText(name, at[0], at[1] - car.descent(), car);
                    }
                    if (g[0] > 0) {
                        car.setAlpha(Math.round(Theme.LAYOUT_LETTER_ALPHA * Theme.ALPHA_MAX));
                        float px = g[0];
                        car.setTextSize(px);
                        if (HudCar.fits(car.measureText(gearLetter), car.descent() - car.ascent(), b)) {
                            c.drawText(gearLetter, b[0] + b[2] / 2f, g[1] - (car.ascent() + car.descent()) / 2f, car);
                        }
                        car.setTextSize(labelPx);
                        car.setAlpha(Math.round(Theme.LAYOUT_CAR_ALPHA * Theme.ALPHA_MAX));
                    }
                }""");

        // p4's case, re-found for L8: Left at 72 % in the default area is too large in Navigation only (the route items leave no room), so the page must ask both modes
        // p3's case: with a choice set, what a hand move releases is not empty; without one it is
        Map<String, Object> m = new HashMap<>(HudPlaces.choose(HudPlaces.RIGHT_OF));
        check(!HudPlaces.release(m, 45).isEmpty(), "a choice has something to release");
        check(HudPlaces.release(new HashMap<String, Object>(), 45).isEmpty(), "no choice, nothing to release");
        // p10's case: Standard draws its route items, Dynamic does not
        check(Theme.HUD_CAR_ROUTE_ROWS.length == 2 && HudCar.state(HudMode.STANDARD, false) == Theme.HUD_CAR_STANDARD, "Standard has route items");
    }

    static void carTables() {
        eq(3, Theme.HUD_CAR_ROWS.length);
        eq(3, Theme.HUD_CAR_NAMES.length);
        for (int s = 0; s < 3; s++) {
            eq(Theme.HUD_CAR_ROWS[s].length, Theme.HUD_CAR_NAMES[s].length);
            eq("Gear / Speed", Theme.HUD_CAR_NAMES[s][Theme.HUD_CAR_GEAR_ROW]);
            for (int[] b : Theme.HUD_CAR_ROWS[s]) {
                check(b[0] >= 0 && b[1] >= 0 && b[0] + b[2] <= Theme.HUD_WIDTH_PX && b[1] + b[3] <= Theme.HUD_HEIGHT_PX, "a car box is on the display");
            }
        }
        eq("Car environment", Theme.HUD_CAR_NAMES[Theme.HUD_CAR_DYNAMIC][Theme.HUD_CAR_VIEW_ROW]);
        eq("Car environment", Theme.HUD_CAR_NAMES[Theme.HUD_CAR_DYNAMIC_NAV][Theme.HUD_CAR_VIEW_ROW]);
        eq(Theme.HUD_CAR_ROUTE_ROWS.length, Theme.HUD_CAR_ROUTE_NAMES.length);
        eq(2, Theme.HUD_CAR_ROUTE_ROWS.length);
        // L17e: the navigation block and Standard-with-route rows are measured
        eq("[[321, 130, 43, 66], [512, 30, 416, 274], [682, 195, 75, 58], [941, 33, 301, 47], [941, 80, 301, 170], [941, 250, 301, 55]]", Arrays.deepToString(Theme.HUD_CAR_ROWS[Theme.HUD_CAR_DYNAMIC_NAV]));
        eq("[[257, 105, 187, 178], [910, 249, 369, 56]]", Arrays.deepToString(Theme.HUD_CAR_ROUTE_ROWS));
        for (int i = 0; i < Theme.HUD_CAR_ROUTE_ROWS.length; i++) {
            check(!Theme.HUD_CAR_ROUTE_NAMES[i].contains("estimated") && !Theme.HUD_CAR_ROUTE_SHORT[i].contains("est."), "a measured route item does not say estimated");
        }
        for (int i = 0; i < Theme.HUD_CAR_ROUTE_ROWS.length; i++) {
            check(Theme.HUD_CAR_ROUTE_NAMES[i].contains("with route"), "a route item says so: " + Theme.HUD_CAR_ROUTE_NAMES[i]);
        }
        eq(toList(Theme.HUD_CAR_ROWS[Theme.HUD_CAR_DYNAMIC][Theme.HUD_CAR_GEAR_ROW]), toList(HudCar.gearBox(HudMode.DYNAMIC, false)));
        eq(toList(Theme.HUD_CAR_ROWS[Theme.HUD_CAR_DYNAMIC_NAV][Theme.HUD_CAR_VIEW_ROW]), toList(HudCar.carView(HudMode.NAVIGATION, false)));
        eq(toList(Theme.HUD_CAR_ROWS[Theme.HUD_CAR_STANDARD][Theme.HUD_CAR_GEAR_ROW]), toList(HudCar.gearBox(HudMode.STANDARD, false)));
        // J18 (L8): the sign is hidden where its extent meets the car's blocked band or picture while the switch is on, never in the clear inside, and nowhere in Standard
        // J16: a name is drawn only when it fits the box, in both directions
        check(HudCar.fits(40, 20, new int[] {0, 0, 42, 55}), "fits");
        check(!HudCar.fits(60, 20, new int[] {0, 0, 42, 55}), "too wide");
        check(!HudCar.fits(30, 60, new int[] {0, 0, 42, 55}), "too tall");
    }

    static void presets() {
        // S154: the four Across presets are gone, the four places replace them (C1)
        for (java.lang.reflect.Field f : Theme.class.getDeclaredFields()) {
            check(!f.getName().equals("HUD_X_PRESETS") && !f.getName().startsWith("HUD_FACTORY_") && !f.getName().equals("hudOutline"), "Theme still has " + f.getName());
        }
        check(Theme.HUD_Y_PRESET >= 0 && Theme.HUD_Y_PRESET <= 100, "y preset");
        eq(36, Theme.HUD_Y_PRESET);
        boolean has60 = false;
        for (int s : Theme.HUD_SIZE_PRESETS) {
            check(s >= Theme.HUD_SIZE_MIN && s <= Theme.HUD_SIZE_MAX, "size preset " + s);
            has60 |= s == 60;
        }
        check(has60, "60 % is a size preset");
        // S142 defaults, L11a: 0 / 36 (the ring 94 px down at the default area and size); the size is 45 since S133
        eq(0, Theme.HUD_X_DEFAULT);
        eq(0, HudLayout.DEFAULT_X);
        eq(36, HudLayout.DEFAULT_Y);
        eq(45, HudLayout.DEFAULT_SIZE);
    }

    static void fullRange() throws Exception {
        // S112: 0 and 100 are reachable on both sliders, and the drawn box stays on 1440x480 at the corners and size extremes
        int x = 50;
        int y = 50;
        for (int i = 0; i < 120; i++) {
            x = HudLayout.stepX(x, -1);
            y = HudLayout.stepY(y, 1);
        }
        eq(0, x);
        eq(100, y);
        for (int i = 0; i < 120; i++) {
            x = HudLayout.stepX(x, 1);
            y = HudLayout.stepY(y, -1);
        }
        eq(100, x);
        eq(0, y);
        for (int size : new int[] {10, 100}) {
            int e = HudLayout.extent(size);
            for (int[] p : new int[][] {{0, 0}, {100, 100}, {0, 100}, {100, 0}}) {
                int l = HudLayout.left(p[0], size);
                int t = HudLayout.top(p[1], size);
                check(l >= 0 && l + e <= 1440 && t >= 0 && t + e <= 480, "box at " + p[0] + "/" + p[1] + " size " + size);
            }
        }
        // The bar's Reset gives the default place and leaves the size (S173 J5; Step4Tests plants the size); the section reset gives all three
        // The sign's Reset position is the Sign target's (PositionTests J9: the place goes back to the seed, the size stays)
        pins().times("HudPage", "HudLayout.DEFAULT_SIZE", 0);
        eq(0, HudLayout.DEFAULT_X);
        eq(36, HudLayout.DEFAULT_Y);
    }

    /* ------------------------------------------------------------------ sign */

    static void digitsFit() {
        // No font in a plain JVM: take the widest a bold digit can be (0.75 em), and the dash at 1 em
        for (int pct : Theme.HUD_SIZE_PRESETS) {
            float d = HudLayout.diameter(pct);
            float inner = d * (1 - 2 * Theme.RING_WIDTH);
            for (String text : new String[] {"5", "40", "120", "150", "—", "888"}) {
                float em = d * Theme.NUMBER_SIZE;
                float measured = text.equals("—") ? em : text.length() * 0.75f * em;
                float shown = SignRenderer.numberSize(d, measured);
                float width = measured / em * shown;
                check(width <= d * Theme.NUMBER_MAX_WIDTH + 1e-3f, text + " at " + pct + " % is " + width + " wide");
                check(width <= inner, text + " at " + pct + " % is wider than the ring's inside: " + width + " vs " + inner);
                check(shown <= em + 1e-3f && shown > 0, "size " + shown);
            }
        }
        // 60 %: a three-digit number is still at least 12 px tall text on the 108 px sign
        check(SignRenderer.numberSize(108, 3 * 0.75f * 108 * Theme.NUMBER_SIZE) >= 12, "readable at 60 %");
    }

    static void idleRingRed() {
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            check(SignRenderer.palette(false)[1] == Theme.signRed, "screen idle ring is signRed, night=" + night);
        }
        Theme.apply(false);
        check(SignRenderer.palette(true)[1] == Theme.hudRed, "HUD idle ring is hudRed");
    }

    static void proportions() {
        near(0.09, Theme.RING_WIDTH, 1e-6, "ring (S75)");
        near(0.36, Theme.NUMBER_SIZE, 1e-6, "number");
        near(0.134, Theme.GLOW_WIDTH, 1e-6, "glow");
        // The box is the diameter plus a glow each side
        float box = 200;
        near(box / (1 + 2 * 0.134), SignRenderer.diameterOf(box), 1e-3, "D from the box");
        near(box / 2, SignRenderer.reach(box), 1e-3, "the glow ends at the box edge");
        // Three digits at 0.36 D, capped at 0.62 D wide, sit inside the ring's inner disk (inner is 0.82 D, S81)
        check(Theme.NUMBER_MAX_WIDTH < 1 - 2 * Theme.RING_WIDTH, "number box inside the ring");
    }

    static void fixedColours() {
        Theme.apply(false);
        int[] dayHud = SignRenderer.palette(true);
        int[] dayScreen = SignRenderer.palette(false);
        Theme.apply(true);
        int[] nightHud = SignRenderer.palette(true);
        int[] nightScreen = SignRenderer.palette(false);
        Theme.apply(false);
        check(java.util.Arrays.equals(dayHud, nightHud), "HUD colours changed with night");
        check(!java.util.Arrays.equals(dayScreen, nightScreen), "screen colours should change with night");
        int[] hud = SignRenderer.palette(true);
        eq(Theme.hudFace, hud[0]);
        eq(0xFF000000, Theme.hudBg);
        eq(0xFF000000, Theme.hudFace);
        eq(0xFFFFFFFF, Theme.hudInk);
        check(hud[0] != dayScreen[0], "the HUD face is not the screen's white face");
    }

    static void oneState() {
        RailState rs = new RailState();
        rs.hudText = "60";
        rs.warn = 0.5f;
        rs.pulse = 0.25f;
        SignState first = rs.sign();
        check(first == rs.sign(), "RailState hands out one SignState");
        eq("60", first.text);
        final List<SignState> railSaw = new ArrayList<>();
        final List<SignState> hudSaw = new ArrayList<>();
        SignFeed feed = new SignFeed();
        feed.add(new SignFeed.Sink() {
            @Override
            public void show(RailState state, SignState sign) {
                railSaw.add(sign);
            }
        });
        feed.add(new SignFeed.Sink() {
            @Override
            public void show(RailState state, SignState sign) {
                hudSaw.add(sign);
            }
        });
        for (int i = 0; i < 20; i++) {
            RailState next = new RailState();
            next.hudText = String.valueOf(40 + i);
            next.warn = i % 2 == 0 ? 1f : 0.3f;
            next.pulse = i / 20f;
            feed.push(next);
        }
        eq(20, railSaw.size());
        eq(20, hudSaw.size());
        for (int i = 0; i < 20; i++) {
            check(railSaw.get(i) == hudSaw.get(i), "refresh " + i + " gave two different SignStates");
            eq(String.valueOf(40 + i), hudSaw.get(i).text);
        }
    }

    static void idle() {
        // 10 s at the 500 ms tick and a 1 Hz fix: each refresh builds a new SignState with the same look
        SignState shown = new RailState().sign();
        int redraws = 0;
        for (int ms = 0; ms <= 10000; ms += 500) {
            RailState rs = new RailState();
            rs.hudText = "—";
            rs.warn = 0;
            // The pulse phase of an OFF warning is not drawn, so it never asks for a redraw
            rs.pulse = (ms % 1000) / 1000f;
            SignState next = rs.sign();
            if (!shown.sameLook(next)) {
                redraws++;
            }
            shown = next;
        }
        eq(0, redraws);
        // A real change asks for one: the number, the warning, the pulse while warning, and the marks
        SignState a = new SignState("60", 0, 0, false, false);
        check(!a.sameLook(new SignState("70", 0, 0, false, false)), "number");
        check(!a.sameLook(new SignState("60", 0.4f, 0, false, false)), "warning");
        check(!a.sameLook(new SignState("60", 0, 0, true, false)), "mismatch mark");
        check(!a.sameLook(new SignState("60", 0, 0, false, true)), "default mark");
        SignState warn = new SignState("60", 1, 0.2f, false, false);
        check(!warn.sameLook(new SignState("60", 1, 0.3f, false, false)), "pulse while warning");
        check(warn.sameLook(new SignState("60", 1, 0.2f, false, false)), "equal while warning");
    }

    /* ------------------------------------------------------------------ display and window */

    static void pick() {
        // The centre screen is id 0 and not 1440x480; a HUD is exactly 1440x480
        eq(1, HudLayout.pick(new int[] {0, 5}, new int[] {2560, 1440}, new int[] {1600, 480}));
        eq(-1, HudLayout.pick(new int[] {0}, new int[] {2560}, new int[] {1600}));
        eq(-1, HudLayout.pick(new int[] {}, new int[] {}, new int[] {}));
        // Rotated, or only close: not a HUD
        eq(-1, HudLayout.pick(new int[] {0, 5}, new int[] {2560, 480}, new int[] {1600, 1440}));
        eq(-1, HudLayout.pick(new int[] {0, 5}, new int[] {2560, 1440}, new int[] {1600, 481}));
        // Two matches: the lowest id wins, whatever the order
        eq(2, HudLayout.pick(new int[] {0, 9, 4}, new int[] {2560, 1440, 1440}, new int[] {1600, 480, 480}));
        eq(1, HudLayout.pick(new int[] {9, 4, 0}, new int[] {1440, 1440, 2560}, new int[] {480, 480, 1600}));
        // The centre screen is never picked, even if it were 1440x480
        eq(-1, HudLayout.pick(new int[] {0}, new int[] {1440}, new int[] {480}));
    }

    static void windowParams() {
        int[] s = RailWindow.hudSpec(10, 20, 300, 300);
        eq(8, s.length);
        eq(300, s[0]);
        eq(300, s[1]);
        eq(2038, s[2]);
        int f = s[3];
        eq(f, RailWindow.hudFlags());
        eq(0, f & 128);
        check((f & 8) != 0, "not focusable");
        check((f & 16) != 0, "not touchable");
        eq(10, s[6]);
        eq(20, s[7]);
        // The rail keeps its own flags and gets no HUD position
        eq(8, RailWindow.spec().length);
        eq(0, RailWindow.flags() & 128);
    }

    static void timing() {
        eq(400L, Theme.Timing.HOLD_DELAY.ms);
        eq(100L, Theme.Timing.HOLD_REPEAT.ms);
        eq(10L, 1000L / Theme.Timing.HOLD_REPEAT.ms);
    }

    static void allowlist() throws Exception {
        String list = new String(Files.readAllBytes(probeDir.resolve("test/app-allowlist.txt")), java.nio.charset.StandardCharsets.UTF_8);
        for (String line : list.split("\n")) {
            String t = line.trim();
            if (t.startsWith("#")) {
                continue;
            }
            for (String banned : new String[] {"createVirtualDisplay", "Presentation", "MediaProjection", "setScreenBrightness",
                    "VirtualDisplay", "setBrightness"}) {
                check(!t.contains(banned), "the allowlist names " + banned + ": " + t);
            }
            // Named members only for the display classes (S54 item 2)
            check(!t.equals("android/hardware/display/DisplayManager") && !t.equals("android/view/Display")
                    && !t.equals("android/view/WindowManager"), "whole-class entry: " + t);
        }
        check(list.contains("android/hardware/display/DisplayManager#getDisplays"), "getDisplays listed");
        check(list.contains("android/content/Context#createDisplayContext"), "createDisplayContext listed");
        for (String file : new String[] {"HudWindow", "HudView", "HudLayout", "SignFeed"}) {
            check(Files.exists(probeDir.resolve("src/com/zkerhub/link/app/" + file + ".java")), file + " exists");
        }
    }
}
