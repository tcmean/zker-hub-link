package com.zkerhub.link.app;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Plain-JVM tests for the free rail (DECISIONS S88, S88a, S136, S136a), one case per J row of refuter 172's table
 * ({@code reports/refuter-172.md}). The drag is driven through {@link RailDragSession} with a simulated finger, the place through
 * {@link RailPlace}, the layouts through {@link RailLayout}; what only a window or a canvas can show is checked in the source, and the
 * C rows (the car) are in the builder report. Row numbers are those of the table.
 */
public final class RailFreeTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    private static final class Clock implements Anim.Clock {
        long t = 1000;

        @Override
        public long now() {
            return t;
        }
    }

    /** The car's free area at 1.5 px/dp (S119a: 3200 x 2000 less the status bar and the dock), and a small phone-sized one. */
    private static final int[] CAR = {3200, 1600, 0, 160};
    /** The gap at the car's density and what a rail shows with no icon and no list: the drag's extra argument (S176b). */
    private static final float GAP = RailPlace.gap(1.5f);
    private static final int[] PLAIN = {0, 0, RailLayout.DOWN, RailLayout.RIGHT};
    /** The toggle above the sign (the list opens up): nothing below the ring, so the ring itself can reach the bottom gap. */
    private static final int[] ABOVE = {0, 0, RailLayout.UP, RailLayout.LEFT};
    private static final int[] SMALL = {1080, 700, 0, 60};
    private static final float[] DENSITIES = {1f, 1.5f, 2.25f};
    private static final float[] SIZES = Theme.RAIL_SCALES;

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("rows 1-5 Off: a drop stays where it is dropped, round-trips within 1 px, never snaps, clamped whole at the corners", RailFreeTests::dropsOff);
        run("rows 6-8 Left and right: 47 and 48 snap flush, 49 stays, top and bottom never snap, a corner snaps left keeping its height", RailFreeTests::dropsSides);
        run("rows 9-14 All: the top and bottom snap flat at 47 and 48 and not at 49, the corner rule, a tie goes to a side, clamped whole", RailFreeTests::dropsAll);
        run("rows 15-17 every drop: collapsed geometry, no progress in the decision, no font scale, one look for both styles", RailFreeTests::everyDrop);
        run("rows 18-20 live style: at most one change per crossing, none when the finger rests, nothing caused by the style's own size", RailFreeTests::liveStyleStable);
        run("rows 21, 78 leaving the zone mid-motion turns round from the progress it has; only Anim; no frames when idle", RailFreeTests::styleMotion);
        run("rows 22-24 the main sign stays under the finger, one window update per frame, Off and Left and right never change style, a cancel stores nothing", RailFreeTests::signUnderFinger);
        run("rows 25-26 the flat row: width, sign on the axis, buttons on one line, one source and no empty slot", RailFreeTests::rowLayout);
        run("R183 the row opens on both sides of the head, the view draws the row that matches", RailFreeTests::rowSides);
        run("rows 27-29 the row's hit tests follow the visible part, the list has the background, the glow is not clipped", RailFreeTests::rowHits);
        run("row 33 window flags stay 8|32 and LayoutParams stay in RailWindow", RailFreeTests::windowFlags);
        run("rows 34-36 old stored side and y: the same pixel place, upright, no snap, clamped, hidden stays hidden", RailFreeTests::oldStorage);
        run("rows 37-41 stored style, Reset, the position action, bad imports", RailFreeTests::storage);
        run("rows 42, 44 another display size keeps the stored shares and the rail whole; no room is no crash", RailFreeTests::otherSizes);
        run("rows 45-50 hide is judged first, only left and right hide, a hidden rail returns to its place and style, the tab stays on an edge", RailFreeTests::hiding);
        run("rows 51-55 the snapping choice: no move until the next drop, upright at once from a flat row, one Undo", RailFreeTests::snapChoice);
        run("rows 56-59 the toggle never moves and the list grows away from it, whole, in every style and place", RailFreeTests::toggleFixed);
        run("S145 rows 1-5, 55, 58 the direction is a function of the sign's place, the chosen head whole, one change over a sweep", RailFreeTests::turnDirection);
        run("S145b rows 6, 21, 22, 24 the arc passes on the screen-inner side, the middle goes right or below, no room means no motion", RailFreeTests::turnSide);
        run("S145 rows 20, 25, 28, 29 the half circle, the arrow's continuous half turn and the resting arrows", RailFreeTests::turnPath);
        run("S145 rows 23, 38-41, 43 one window for the whole arc, holding the 56 dp box everywhere, then the settled one", RailFreeTests::turnWindow);
        run("S145 rows 17, 25-27, 32-34 the turn's own motion: no restart, back along the same side, over the time left, no overshoot", RailFreeTests::turnMotion);
        run("S145a rows 9-14, 17, 30, 31, 36, 37, 42 the list closes, the toggle turns, the list opens; snaps for reveal and restore; frames only while moving", RailFreeTests::turnSequence);
        run("S145 rows 45-47, 49 the new place hits and the old one does not, nothing during the arc", RailFreeTests::turnTouch);
        run("S145a rows 14, 51, 53, 54 the stored place is the sign's, neither list nor turn moves it, the order along the rail", RailFreeTests::turnStored);
        run("S145 rows 26, 59, 60 tokens and rules for the new classes", RailFreeTests::turnRules);
        run("rows 60-63 rapid taps, a hold drags, a tap during the style motion is ignored, the toggle is at least 56 dp", RailFreeTests::toggleTaps);
        run("rows 65-68 the quick button keeps 24 dp from the rail and from the tab and moves off, the panel does not cover the rail", RailFreeTests::quickClear);
        run("S147 the rail, its tab and the Quick button draw from the Settings pages' tokens, day and night", RailFreeTests::themeTokens);
        run("S148 the Quick button keeps the rail's distance from the screen edge, status bar and dock, from one token", RailFreeTests::quickKeepOut);
        run("S148b the Quick button's gap follows the rail's size step; docked on its own side; S147 fill is the rail's", RailFreeTests::quickKeepSizes);
        run("S145 rows 21, 28 the drawn pose: the arrow's mid-arc angle, the arc's side, the screen-inner side from the decision", RailFreeTests::turnPose);
        run("rows 71-75 touch: 11 dp holds, 13 dp cancels, a flick does nothing, a long-press never jumps, no Undo for a move", RailFreeTests::touch);
        run("row 77 and hazards H3, H4, H7: the free area, one window update with the width, no other rail feature", RailFreeTests::hazards);
        run("S176b the ring is the gap from the top and bottom, column and row, every size step, density and area", RailFreeTests::gapRails);
        run("S176b what shows beyond the ring is whole on the screen: the rail moves by what it needs, the stored place stays", RailFreeTests::gapPush);
        run("S176b a drag never moves the sign under the finger, a pinned drop stores the edge, a release that did not move stores nothing", RailFreeTests::gapDrops);
        run("S176b the window is cut to the free area, the border is whole round what is shown, a short area keeps the top", RailFreeTests::gapWindow);
        run("S176d refuter 249: a held sign is never moved by a part that appears, a drift is no move, a drop is the place drawn, the toggle is never cut", RailFreeTests::gapRework);
        run("S179 rows 1-3, S179a O6 the arrow's ink is 6 dp x step beyond the enlarged ring, either style and side, every step and density", RailFreeTests::arrowGap);
        run("S179a O3 the toggle's touch is a square of at least 56 dp about the arrow that wins over the ring, and nothing else of the old row", RailFreeTests::arrowTouch);
        run("S179a O1, O2, O7 the side during a drag follows grow() and changes only when the new side's room beats the old by 24 dp; no flicker", RailFreeTests::arrowLiveSide);
        run("S179a O1, O7 the flat row: its side follows the pure rule within the 24 dp band, both ways; away from the band it is the pure side", RailFreeTests::arrowFlatBand);
        run("S179a O8 (refuter 262) the side the live rule gives is applied to the turns while the finger is down, and the pure one after", RailFreeTests::arrowSettle);
        run("S179 rows 5, 7-9, S179a O8 the arrow circles live during a drag, once, the list shuts for the drag, the drop makes no second arc", RailFreeTests::arrowDrag);
        run("S178 Slide.active() is time on the scaled span and snap() ends it", RailFreeTests::slideTime);
        run("S178 a style and a direction decided in the same millisecond: no arc during the crossfade, one after", RailFreeTests::styleCrossfadeTime);
        run("S183 the nudge: 260 ms out and back to 1.28, once per hold, drawn only, never on a tap", RailFreeTests::nudgeHold);
        run("X1, X1a X-C1, C2, C6, C8, C10, C11, C16 one window size for the whole drag, the sign under the finger, the head whole at the largest nudge", RailFreeTests::dragWindowCrossing);
        run("X1b X-C3 along the edges and into the corners: one size, inside the visible area, the sign moves inside the window", RailFreeTests::dragWindowEdges);
        run("X1a X-C15 the union is whole pixels, holds every style, only grows, rounding never changes its size", RailFreeTests::dragWindowGrowOnly);
        run("X1a X-C4, C5, C9, C12 the list snaps shut at the start of a drag; the drop's window is the smaller settled one", RailFreeTests::dragWindowListShut);
        run("X1a X-C5, C7, C12-C14, C17 wiring: frame calls the pure function, one drag-over decision, dragStart updates the frame, the drop clears it", RailFreeTests::dragWindowWiring);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " free rail cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   free rail " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL free rail " + name + ": " + t);
        }
    }

    /* ---------------------------------------------------------------- helpers */

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void eq(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static void near(double expected, double actual, double eps, String what) {
        if (Math.abs(expected - actual) > eps) {
            throw new AssertionError(what + ": expected " + expected + " +/- " + eps + " but was " + actual);
        }
    }

    private static String src(String name) throws IOException {
        return new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + name + ".java")), StandardCharsets.UTF_8);
    }

    private static String between(String s, String from, String to) {
        int a = s.indexOf(from);
        check(a >= 0, "found: " + from);
        int b = s.indexOf(to, a + from.length());
        check(b >= 0, "found after it: " + to);
        return s.substring(a, b);
    }

    private static int count(String s, String what) {
        int n = 0;
        for (int i = s.indexOf(what); i >= 0; i = s.indexOf(what, i + what.length())) {
            n++;
        }
        return n;
    }

    private static RailLayout up(float density, float scale) {
        return RailLayout.of(density, scale, true, true, Options.OSM);
    }

    private static RailLayout row(float density, float scale) {
        return RailLayout.rowOf(density, scale, true, true, Options.OSM);
    }

    private static RailLayout rowMirror(float density, float scale) {
        return RailLayout.rowMirrorOf(density, scale, true, true, Options.OSM);
    }

    /** The finger and the rail on one display: the rail grabbed at its main sign, moved to a point of the free area. */
    private static final class Rig {
        final RailLayout up;
        final RailLayout row;
        final int[] area;
        final float density;
        RailDragSession s;
        float downX;
        float downY;

        Rig(float density, float scale, int[] area) {
            this.density = density;
            this.area = area;
            up = RailFreeTests.up(density, scale);
            row = RailFreeTests.row(density, scale);
        }

        float zone() {
            return Theme.SNAP_ZONE_DP * density;
        }

        /** Starts a drag of the upright rail whose head left and top are {@code left}, {@code top}. */
        void start(int snap, float left, float top, boolean rowNow) {
            RailLayout l = rowNow ? row : up;
            float sx = left + l.signCx[0];
            float sy = top + l.signCy[0];
            s = new RailDragSession(up, row, snap, density, sx, sy, rowNow);
            downX = sx + area[2];
            downY = sy + area[3];
        }

        /** The finger at a point of the free area (it went down on the main sign). */
        void finger(double x, double y) {
            finger(x, y, PLAIN);
        }

        /** As above, with what the rail shows. */
        void finger(double x, double y, int[] showing) {
            s.move((float) x + area[2], (float) y + area[3], downX, downY, area, showing);
        }

        /** The rail's left edge at {@code left} and the finger at height {@code y}: the upright rail was grabbed at the sign. */
        void rail(double left, double y) {
            finger(left + up.signCx[0], y);
        }

        int[] drop() {
            return s.drop(area);
        }

        float headLeft(int[] d, boolean row) {
            RailLayout l = row ? this.row : up;
            int over = Math.round(RailPlace.roomSide(l));
            return RailDrag.finePx(d[0], RailPlace.spanX(l, area[0]), Math.round(l.widthAt(0))) - over;
        }

        float gap() {
            return RailPlace.gap(density);
        }

        /** The head's top in the free area: the share maps onto the area and what the rail leaves empty above and below its ring (S176b R7, R10). */
        float headTop(int[] d, boolean row) {
            RailLayout l = row ? this.row : up;
            int over = Math.round(RailPlace.roomTop(l, gap()));
            return RailDrag.finePx(d[1], area[1] + over + Math.round(RailPlace.roomBottom(l, gap())), Math.round(l.windowHeightAt(0))) - over;
        }
    }

    private interface Each {
        void at(Rig r) throws Exception;
    }

    private static void eachRig(Each each) throws Exception {
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (int[] area : new int[][] {CAR, SMALL}) {
                    Rig r = new Rig(density, scale, area);
                    // a display too small to hold the rail with room to move is not a car: skip it
                    if (r.up.collapsedHeight() + 250 > area[1] || r.row.widthAt(0) + 250 > area[0]) {
                        continue;
                    }
                    each.at(r);
                }
            }
        }
    }

    /* ---------------------------------------------------------------- drops */

    static void dropsOff() throws Exception {
        eachRig(r -> {
            // Row 1: dropped in the middle, it stays; the stored share comes back to within a pixel
            int midLeft = r.area[0] / 3;
            // a fifth down: with the toggle below the sign while the drag lasts, the lowest place is a toggle higher than the ring's (S176b R4, R5)
            int midTop = r.area[1] / 5;
            r.start(Options.SNAP_OFF, midLeft, midTop, false);
            r.finger(r.up.signCx[0] + midLeft + 137, r.up.signCy[0] + midTop + 71);
            int[] d = r.drop();
            eq(Options.UPRIGHT, d[2]);
            near(midLeft + 137, r.headLeft(d, false), 1.01, "x");
            near(midTop + 71, r.headTop(d, false), 1.01, "y");
            // Row 2: 47, 48 and 49 dp from the left edge: no snap at any
            for (float dp : new float[] {47, 48, 49}) {
                r.start(Options.SNAP_OFF, 400, midTop, false);
                r.rail(dp * r.density, r.up.signCy[0] + midTop);
                eq(RailPlace.FREE, r.s.decision());
                near(dp * r.density, r.headLeft(r.drop(), false), 1.01, "left at " + dp + " dp");
                // and the same from the right
                r.rail(r.area[0] - r.up.width - dp * r.density, r.up.signCy[0] + midTop);
                eq(RailPlace.FREE, r.s.decision());
                near(r.area[0] - r.up.width - dp * r.density, r.headLeft(r.drop(), false), 1.01, "right at " + dp + " dp");
            }
            // Row 3: the top and bottom, within a zone of the free area's edge: no snap, no flat style
            for (double y : new double[] {0, 10, r.zone(), r.area[1] - 5, r.area[1] - r.zone()}) {
                r.start(Options.SNAP_OFF, midLeft, midTop, false);
                r.finger(r.up.signCx[0] + midLeft, y);
                eq(RailPlace.FREE, r.s.decision());
                check(!r.s.row(), "no flat style");
                eq(Options.UPRIGHT, r.drop()[2]);
            }
            // Row 4: each corner, dragged far past it: whole inside the free area
            for (int cx = 0; cx < 2; cx++) {
                for (int cy = 0; cy < 2; cy++) {
                    r.start(Options.SNAP_OFF, midLeft, midTop, false);
                    // the bottom with the toggle above the sign: the ring itself reaches the edge (with it below, the toggle holds the sign, S176d)
                    r.finger(cx == 0 ? -5000 : r.area[0] + 5000, cy == 0 ? -5000 : r.area[1] + 5000, cy == 0 ? PLAIN : ABOVE);
                    int[] c = r.drop();
                    eq(cx == 0 ? 0 : Options.FINE_MAX, c[0]);
                    eq(cy == 0 ? 0 : Options.FINE_MAX, c[1]);
                    eq(Options.UPRIGHT, c[2]);
                    int overX = Math.round(RailPlace.roomSide(r.up));
                    check(r.headLeft(c, false) + overX >= 0 && r.headLeft(c, false) + r.up.width - overX <= r.area[0] + 1, "inside across");
                    // the ring, not the head, is a gap from the free area's top and bottom (S176b R2, R3); the share is 0 or FINE_MAX there
                    float ringTop = r.headTop(c, false) + r.up.signCy[0] - RailPlace.ringR(r.up);
                    near(r.gap(), cy == 0 ? ringTop : r.area[1] - (r.headTop(c, false) + r.up.signCy[0] + RailPlace.ringR(r.up)), 1.01, "the ring is a gap from the edge");
                }
            }
            // Row 5: past the screen edge without the hide gesture (a short travel): clamped flush, not hidden
            float w = r.area[0];
            float travel = Theme.HIDE_TRAVEL_DP * r.density;
            check(!RailDrag.hides(RailDrag.release(2, 2 + travel - 1, w, r.density)), "a short travel does not hide");
            check(!RailDrag.hides(RailDrag.release(w + 40, w + 40 - travel + 1, w, r.density)), "nor at the right edge");
            r.start(Options.SNAP_OFF, midLeft, midTop, false);
            r.finger(-300, r.up.signCy[0] + midTop);
            eq(0, r.drop()[0]);
        });
    }

    static void dropsSides() throws Exception {
        eachRig(r -> {
            int top = r.area[1] / 3;
            float zone = r.zone();
            // Row 6: the boundary rule: a rail edge at most one zone from the edge is inside it (written in RailPlace)
            for (float off : new float[] {-1, 0, zone - 1, zone, zone + 1, zone + 30}) {
                boolean in = off <= zone;
                r.start(Options.SNAP_SIDES, 600, top, false);
                r.rail(off, r.up.signCy[0] + top);
                eq(in ? RailPlace.LEFT : RailPlace.FREE, r.s.decision());
                int[] d = r.drop();
                if (in) {
                    eq(0, d[0]);
                } else {
                    near(off, r.headLeft(d, false), 1.01, "stays at " + off);
                }
                r.start(Options.SNAP_SIDES, 600, top, false);
                r.rail(r.area[0] - Math.round(r.up.widthAt(0)) - off, r.up.signCy[0] + top);
                eq(in ? RailPlace.RIGHT : RailPlace.FREE, r.s.decision());
                if (in) {
                    eq(Options.FINE_MAX, r.drop()[0]);
                }
            }
            // The 47, 48 and 49 dp of the table
            for (float dp : new float[] {47, 48, 49}) {
                r.start(Options.SNAP_SIDES, 600, top, false);
                r.rail(dp * r.density, r.up.signCy[0] + top);
                eq(dp <= Theme.SNAP_ZONE_DP ? RailPlace.LEFT : RailPlace.FREE, r.s.decision());
            }
            // Row 7: top or bottom in the zone: no snap, upright
            for (double y : new double[] {0, zone, r.area[1] - zone, r.area[1]}) {
                r.start(Options.SNAP_SIDES, 600, top, false);
                r.finger(r.up.signCx[0] + 600, y);
                eq(RailPlace.FREE, r.s.decision());
                eq(Options.UPRIGHT, r.drop()[2]);
            }
            // Row 8: a corner in the left and the top zones snaps left and keeps its height
            r.start(Options.SNAP_SIDES, 600, top, false);
            r.rail(10, 20);
            eq(RailPlace.LEFT, r.s.decision());
            int[] d = r.drop();
            eq(0, d[0]);
            eq(Options.UPRIGHT, d[2]);
            near(Math.max(-Math.round(RailPlace.roomTop(r.up, r.gap())), 20 - r.up.signCy[0]), r.headTop(d, false), 1.01, "keeps the dropped height, clamped");
        });
    }

    static void dropsAll() throws Exception {
        eachRig(r -> {
            int midLeft = r.area[0] / 3;
            int top = r.area[1] / 3;
            float zone = r.zone();
            // Row 9: the top zone at 47, 48 and 49 dp, mid screen: the first two snap flat, the sign centred under the finger
            for (float dp : new float[] {47, 48, 49}) {
                r.start(Options.SNAP_ALL, midLeft, top, false);
                float fx = r.area[0] / 2f;
                r.finger(fx, dp * r.density);
                boolean in = dp <= Theme.SNAP_ZONE_DP;
                eq(in ? RailPlace.TOP : RailPlace.FREE, r.s.decision());
                int[] d = r.drop();
                if (in) {
                    eq(Options.ROW, d[2]);
                    eq(0, d[1]);
                    near(fx, r.headLeft(d, true) + r.row.signCx[0], 1.01, "the sign is centred under the finger");
                } else {
                    eq(Options.UPRIGHT, d[2]);
                }
            }
            // Row 10: the bottom, the same distances: flush just above the dock (the free area ends there)
            for (float dp : new float[] {47, 48, 49}) {
                r.start(Options.SNAP_ALL, midLeft, top, false);
                r.finger(r.area[0] / 2f, r.area[1] - dp * r.density);
                boolean in = dp <= Theme.SNAP_ZONE_DP;
                eq(in ? RailPlace.BOTTOM : RailPlace.FREE, r.s.decision());
                if (in) {
                    int[] d = r.drop();
                    eq(Options.ROW, d[2]);
                    eq(Options.FINE_MAX, d[1]);
                    near(r.area[1] - r.gap(), r.headTop(d, true) + r.row.signCy[0] + RailPlace.ringR(r.row), 1.01, "its ring is a gap above the free area's lower edge");
                }
            }
            // Row 11: a corner, the left distance smaller than the top one: a left snap, upright
            r.start(Options.SNAP_ALL, midLeft, top, false);
            r.rail(zone / 4, zone / 2 + r.up.signCy[0] * 0 + 0.5f * zone);
            eq(RailPlace.LEFT, r.s.decision());
            eq(Options.UPRIGHT, r.drop()[2]);
            // Row 12: the top distance smaller: a flat snap, clamped inside across
            r.start(Options.SNAP_ALL, midLeft, top, false);
            r.rail(zone * 0.75, zone / 4);
            eq(RailPlace.TOP, r.s.decision());
            int[] d12 = r.drop();
            eq(Options.ROW, d12[2]);
            check(r.headLeft(d12, true) >= 0 && r.headLeft(d12, true) + r.row.widthAt(0) <= r.area[0], "whole across");
            // Row 13: equal distances, and both zero: left or right wins
            r.start(Options.SNAP_ALL, midLeft, top, false);
            r.rail(zone / 2, zone / 2);
            eq(RailPlace.LEFT, r.s.decision());
            r.start(Options.SNAP_ALL, midLeft, top, false);
            r.rail(0, 0);
            eq(RailPlace.LEFT, r.s.decision());
            r.start(Options.SNAP_ALL, midLeft, top, false);
            r.rail(r.area[0] - r.up.width, 0);
            eq(RailPlace.RIGHT, r.s.decision());
            // The rule itself, with exact numbers
            eq(RailPlace.LEFT, RailPlace.decide(Options.SNAP_ALL, false, 30, 30, 500, 1000, 800, 48, 8));
            eq(RailPlace.TOP, RailPlace.decide(Options.SNAP_ALL, false, 29, 30, 500, 1000, 800, 48, 8));
            eq(RailPlace.LEFT, RailPlace.decide(Options.SNAP_ALL, false, 31, 30, 500, 1000, 800, 48, 8));
            eq(RailPlace.BOTTOM, RailPlace.decide(Options.SNAP_ALL, false, 790, 100, 500, 1000, 800, 48, 8));
            // Row 14: a corner where the flat width would cross the side edge: whole, flush top, the sign as near the finger as the clamp lets it
            r.start(Options.SNAP_ALL, midLeft, top, false);
            r.rail(zone * 0.9, 0);
            eq(RailPlace.TOP, r.s.decision());
            int[] d14 = r.drop();
            eq(Options.ROW, d14[2]);
            eq(0, d14[1]);
            check(r.headLeft(d14, true) >= 0, "not past the left edge");
            r.start(Options.SNAP_ALL, midLeft, top, false);
            r.rail(r.area[0] - r.up.width - zone * 0.9, 0);
            int[] d14r = r.drop();
            check(r.headLeft(d14r, true) + r.row.widthAt(0) <= r.area[0] + 1, "not past the right edge");
        });
    }

    static void everyDrop() throws Exception {
        // Row 15: the decision and the drop never see the list's progress: the same collapsed geometry, expanded or not
        String session = src("RailDragSession");
        check(!session.contains("progress") && !session.contains("listLen") && !session.contains("heightAt("), "the session knows no progress");
        String place = src("RailPlace");
        String decide = between(place, "static int decide(", "/** True for a decision");
        check(!decide.contains("progress") && !decide.contains("heightAt"), "decide knows no progress");
        String drop = between(place, "static int[] drop(", "/** What a touch lands on");
        check(!drop.contains("progress") && !drop.contains("heightAt(") && drop.contains("headSize("), "drop uses the collapsed head");
        // Row 16: the same decision at the same drop place at every size step and density, and no font scale in the rail
        for (float density : DENSITIES) {
            int last = -1;
            for (float scale : SIZES) {
                Rig r = new Rig(density, scale, CAR);
                r.start(Options.SNAP_ALL, 800, 500, false);
                r.finger(r.up.signCx[0] + 800, 3 * density);
                int now = r.s.decision();
                check(last < 0 || now == last, "the decision at one place is the same at every size");
                last = now;
                // Texts are shrunk to fit their column, never clipped
                check(r.row.textW > 0 && r.up.textW > 0, "a text has room");
            }
        }
        for (String f : new String[] {"RailView", "RailLayout", "RailPlace", "RailPlacer"}) {
            check(!src(f).contains("scaledDensity") && !src(f).contains("fontScale"), f + " ignores the font scale: it is drawn in dp");
        }
        check(src("RailView").contains("SignRenderer.fit(size, text.measureText(s) + stroke, maxWidth)"), "every text is fitted to its box");
        // Row 17: one look in both styles: one drawing method, one chevron, the list's background only inside the list's block, no
        // background behind the sign; day and night colours are the existing pairs
        String view = src("RailView");
        eq(1, count(view, "private void drawStyle("));
        eq(1, count(view, "private void chevron("));
        // quick-hub Q4: the list's box is drawn by the shared RailButtons.list, once, and the view itself names no background
        eq(1, count(between(view, "private void drawStyle(", "/** What the list holds"), "buttons.list("));
        eq(0, count(view, "Theme.railBg"));
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            check(contrast(Theme.chevronInk, Theme.chevronHalo) >= 3, "chevron 3:1, night=" + night);
        }
        Theme.apply(false);
    }

    private static double luminance(int c) {
        double[] v = new double[3];
        for (int i = 0; i < 3; i++) {
            double x = ((c >> (16 - 8 * i)) & 0xFF) / 255.0;
            v[i] = x <= 0.03928 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    private static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /* ---------------------------------------------------------------- live style */

    /** A finger moving along a height 1 px a frame between two heights, back and forth, for 2 s at 60 frames a second. */
    private static int[] oscillate(Rig r, double lo, double hi) {
        r.start(Options.SNAP_ALL, r.area[0] / 3, r.area[1] / 3, false);
        int changes = 0;
        int crossings = 0;
        boolean last = false;
        boolean inside = false;
        double y = lo;
        double step = 1;
        for (int frame = 0; frame < 120; frame++) {
            r.finger(r.area[0] / 2.0, y);
            if (r.s.row() != last) {
                changes++;
                last = r.s.row();
            }
            // the zone's edge is inclusive: a finger exactly one zone down is inside
            if ((y <= r.zone()) != inside) {
                crossings++;
                inside = y <= r.zone();
            }
            if (y + step > hi || y + step < lo) {
                step = -step;
            }
            y += step;
        }
        return new int[] {changes, crossings};
    }

    static void liveStyleStable() throws Exception {
        eachRig(r -> {
            float zone = r.zone();
            // Row 18: across the top zone's edge, a pixel a frame, back and forth for 2 s: no more than one style change per crossing
            int[] a = oscillate(r, zone - 3 * r.density, zone + 3 * r.density);
            check(a[0] <= Math.max(1, a[1]), "style changes " + a[0] + " against " + a[1] + " crossings");
            // and across the whole zone, the finger travelling 1 px a frame: still never more changes than crossings
            int[] b = oscillate(r, zone - 40, zone + 40);
            check(b[0] <= Math.max(1, b[1]), "style changes " + b[0] + " against " + b[1] + " crossings");
            // A finger that rests in the zone, and one that rests outside it, never flip the style on their own
            for (double y : new double[] {zone * 0.5, zone, zone + 1, zone * 3}) {
                r.start(Options.SNAP_ALL, r.area[0] / 3, r.area[1] / 3, false);
                int changes = 0;
                boolean last = false;
                for (int frame = 0; frame < 120; frame++) {
                    r.finger(r.area[0] / 2.0, y);
                    if (r.s.row() != last) {
                        changes++;
                        last = r.s.row();
                    }
                }
                check(changes <= 1, "a resting finger at " + y + " changed the style " + changes + " times");
                eq(y <= zone, r.s.row());
            }
            // Row 19: the flat row's height is not the upright rail's, yet entering the zone does not send it back out
            r.start(Options.SNAP_ALL, r.area[0] / 3, r.area[1] / 3, false);
            r.finger(r.area[0] / 2.0, zone - 1);
            check(r.s.row(), "in the zone");
            for (int frame = 0; frame < 60; frame++) {
                r.finger(r.area[0] / 2.0, zone - 1);
                check(r.s.row(), "still in, whatever its own height");
            }
            // Row 20: the flat width reaches the left zone at a corner: no switch back caused by its own width
            r.start(Options.SNAP_ALL, r.area[0] / 3, r.area[1] / 3, false);
            r.rail(zone * 0.9, zone * 0.25);
            check(r.s.row(), "flat in the corner");
            for (int frame = 0; frame < 60; frame++) {
                r.rail(zone * 0.9, zone * 0.25);
                check(r.s.row() && r.s.decision() == RailPlace.TOP, "the width does not decide");
            }
            // The side distance is the upright rail's, whatever the style: the source says so
            String move = between(src("RailDragSession"), "void move(", "/** The main sign's centre now");
            check(move.contains("RailPlace.clampedLeft(up, wantX, area[0])") && move.contains("up.widthAt(0)"), "the sides are the upright rail's");
        });
    }

    static void styleMotion() throws Exception {
        // Row 21: leave the zone half way through the motion: it turns round from where it is, no jump, and ends
        for (float at : new float[] {0.1f, 0.5f, 0.9f}) {
            Clock clock = new Clock();
            Anim.Slide slide = new Anim.Slide(clock);
            slide.snap(false);
            slide.set(true);
            while (slide.progress() < at) {
                clock.t++;
            }
            float before = slide.progress();
            slide.set(false);
            eq(before, slide.progress());
            float prev = before;
            for (int i = 0; i < 2000; i++) {
                clock.t++;
                float now = slide.progress();
                check(now <= prev + 1e-6f, "falls after turning round at " + at);
                prev = now;
            }
            eq(0f, slide.progress());
            // Row 78: it needs no frame at its target, and the same order again starts nothing
            check(!slide.active() && !DriveService.needsFrames(false, slide.active(), true), "no frame when idle");
            slide.set(false);
            check(!slide.active(), "the same style again changes nothing");
        }
        check(Theme.RAIL_SLIDE_MS <= 1000, "an upright turn happens within 1 s");
        String view = src("RailView");
        check(view.contains("private final Anim.Slide style = new Anim.Slide("), "the style moves through Anim");
        check(!view.contains("ValueAnimator") && !view.contains(".animate()") && !view.contains("setRotation"), "no other animation");
        check(view.contains("return turns.moving() || styleMoving() || icons.active() || !hidden && motion.nudging();"), "the list, the style, the toggle's turn, the off icons and the nudge keep frames running, and only they");
    }

    static void signUnderFinger() throws Exception {
        eachRig(r -> {
            float zone = r.zone();
            // Row 22: the sign is under the finger on the frame the style changes, as far as the clamp allows
            int sx = r.area[0] / 2 - 100;
            r.start(Options.SNAP_ALL, sx, r.area[1] / 2, false);
            float startX = r.s.x();
            boolean switched = false;
            for (double y = r.area[1] / 2; y >= 0; y -= 5) {
                boolean before = r.s.row();
                // the rail went down on its sign, so the sign is where the finger is, as far as the clamp lets it
                r.finger(startX, y);
                near(Math.max(y, RailPlace.topLimit(r.s.row() ? r.row : r.up, r.gap())), r.s.y(), 1.01, "the sign under the finger at " + y);
                near(startX, r.s.x(), 1.01, "across");
                if (before != r.s.row()) {
                    switched = true;
                }
            }
            check(switched, "the path crossed the zone");
            // The flat and the upright layout put the main sign's centre at the same place from their corner
            near(r.up.signCx[0] + r.row.band, r.row.signCx[0], 1e-3, "same x, less the icon band that lies before the sign in the row");
            near(r.up.signCy[0] - r.up.band, r.row.signCy[0], 1e-3, "same y, less the icon band that lies above the sign upright");
            // The window is one rectangle per frame: the union of the styles showing, with the sign at the same point in each
            for (float p : new float[] {0f, 0.5f, 1f}) {
                float[] a = RailPlace.rect(r.up, p, RailLayout.DOWN, 700, 500);
                float[] b = RailPlace.rect(r.row, p, RailLayout.RIGHT, 700, 500);
                near(700, a[0] + r.up.signCx[0], 1e-3, "sign x in the upright window");
                near(700, b[0] + r.row.headOffset(p, RailLayout.RIGHT) + r.row.signCx[0], 1e-3, "sign x in the flat window");
                near(500, a[1] + r.up.signCy[0], 1e-3, "sign y in the upright window");
                near(500, b[1] + r.row.signCy[0], 1e-3, "sign y in the flat window");
                float[] u = RailPlace.union(a, b);
                check(u[0] <= a[0] && u[0] <= b[0] && u[0] + u[2] >= a[0] + a[2] && u[0] + u[2] >= b[0] + b[2], "the union holds both across");
                check(u[1] <= a[1] && u[1] + u[3] >= b[1] + b[3], "and down");
            }
        });
        // x, y, width and height travel in one call, and nothing else moves the window in a frame
        String placer = src("RailPlacer");
        String follow = between(placer, "void follow()", "private void place(");
        eq(2, count(follow, "place(")); // the tab's and the rail's, each once
        String body = between(placer, "private void place(", "/** A tap on the toggle");
        eq(1, count(body, "window.placeRail("));
        String move = between(placer, "public void dragMove(", "public void dragEnd(");
        check(!move.contains("window."), "a move goes through follow(), one update");
        // Row 23: Off and Left and right never change the style, wherever the finger goes
        for (int snap : new int[] {Options.SNAP_OFF, Options.SNAP_SIDES}) {
            Rig r = new Rig(1.5f, 1f, CAR);
            r.start(snap, 1000, 600, false);
            for (double y = 0; y < r.area[1]; y += 9) {
                for (double x : new double[] {0, 5, 1000, 3195, 3200}) {
                    r.finger(x, y);
                    check(!r.s.row(), "snap " + snap + " never turns flat");
                }
            }
        }
        // Row 24: a cancel during a flat preview goes back to the stored place and style and stores nothing
        String end = between(placer, "public void dragEnd(", "DisplayMetrics m = screen();");
        check(end.contains("if (cancelled) {") && end.contains("apply(placed);") && !end.contains("prefs.set"), "a cancel stores nothing");
        // S96 C2 (R183): the cancel branch leaves before anything is judged or written, and the one drop is stored after it
        String all = between(placer, "public void dragEnd(", "apply(prefs.options());\n    }");
        String cancel = between(all, "if (cancelled) {", "return;");
        check(!cancel.contains("prefs.") && !cancel.contains("session.drop(") && !cancel.contains("RailDrag.release("), "a cancel stores nothing: no write, no drop");
        int ret = all.indexOf("if (cancelled) {") + cancel.length();
        eq(1, count(all, "session.drop("));
        eq(1, count(all, "prefs.setSpot("));
        check(all.indexOf("session.drop(") > ret && all.indexOf("prefs.setSpot(") > ret && all.indexOf("prefs.setTab(") > ret, "every store is after the cancel's return");
        // S96 C2: the state is pushed before the window is placed, so a layout it changes is in the same frame
        String refresh = between(src("DriveService"), "private void refresh()", "/** F4/F5/F6");
        eq(1, count(refresh, "feed.push(state);"));
        eq(1, count(refresh, "placer.follow();"));
        check(refresh.indexOf("feed.push(state);") >= 0 && refresh.indexOf("feed.push(state);") < refresh.indexOf("placer.follow();"), "feed.push, then follow");
        // S96 C2: a change of the width or of the height alone is an update, not skipped as "nothing moved"
        String window = src("RailWindow");
        String place = between(window, "void placeRail(", "int[] freeArea()");
        check(place.contains("if (!railRight && railX == x && railY == y && railW == width && railH == height) {\n            return;\n        }"),
                "placeRail skips only when the left, top, width and height are all the same");
        check(place.contains("railW = width;") && place.contains("railH = height;"), "it keeps both sizes");
        eq(1, count(place, "refit()"));
        eq(width(true, 0, 0, 333, 0), 333);
        eq(height(true, 0, 0, 0, 444), 444);
    }

    private static int width(boolean right, int x, int y, int w, int h) {
        return RailWindow.spec(right, x, y, w, h)[0];
    }

    private static int height(boolean right, int x, int y, int w, int h) {
        return RailWindow.spec(right, x, y, w, h)[1];
    }

    /* ---------------------------------------------------------------- the flat row */

    static void rowLayout() throws Exception {
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                RailLayout l = row(density, scale);
                // Row 25: three signs, the speed and three buttons, at the car's size and the largest step
                float freeW = 3200 / 1.5f * density; // the car's free width in dp, at this density's pixels
                float all = l.widthAt(1);
                float margin = 2 * Theme.RAIL_PAD_DP * density;
                if (density == 1.5f) {
                    check(all <= 3200 - margin, "width " + all + " fits the free width " + freeW + " at step " + scale);
                }
                near(l.width / 2, l.signCy[0], 1e-3, "the sign is on the centre axis");
                near(l.axis, l.signCy[0], 1e-3, "and so is the row's middle line");
                float h0 = l.button[0][3] - l.button[0][1];
                for (int i = 0; i < l.button.length; i++) {
                    near(h0, l.button[i][3] - l.button[i][1], 1e-3, "buttons the same height");
                    near(l.axis, (l.button[i][1] + l.button[i][3]) / 2, 1e-3, "on one centre line");
                    near(l.button[0][2] - l.button[0][0], l.button[i][2] - l.button[i][0], 1e-3, "the same width");
                }
                near(RailLayout.buttonHeight(density, scale), h0, 1e-3, "the buttons' height is the Theme's");
                // the shared baselines: every caption sits on one line, the speed block is centred on the middle line
                float base = Float.NaN;
                for (int i = 1; i < l.signs; i++) {
                    if (Float.isNaN(base)) {
                        base = l.captionBase[i];
                    }
                    near(base, l.captionBase[i], 1e-3, "captions share a baseline");
                }
                float blockTop = l.speedBase - Theme.SPEED_LINE_DP * density * scale * Theme.SPEED_LINE_BASELINE;
                float blockBottom = blockTop + (Theme.SPEED_LINE_DP + Theme.SPEED_NOTE_LINE_DP) * density * scale;
                near(l.axis, (blockTop + blockBottom) / 2, 1e-3, "the speed block is centred on the line");
                // S88: the HUD source's sign is in the middle, the other signs and the speed block are before it, the buttons after it
                for (int i = 2; i < l.signs; i++) {
                    check(l.captionCx[i] > l.captionCx[i - 1], "the other signs in order, left to right");
                }
                check(l.signs < 2 || l.speedCx > l.captionCx[l.signs - 1], "the speed after the other signs");
                check(l.captionCx[0] > l.speedCx && l.captionCx[0] < 0, "the main caption beside the head, before it");
                check(l.speedCx < 0 && l.signCx[l.signs - 1] < 0, "the signs and the speed block are before the head");
                check(l.signCx[0] > 0 && l.signCx[0] < l.listTop, "the main sign is in the head");
                check(l.button[0][0] >= l.headLen() && l.button[1][0] > l.button[0][2] && l.button[2][0] > l.button[1][2], "the buttons are after the toggle, in order");
                check(l.button[2][2] + Theme.RAIL_PAD_DP * density * scale <= l.headLen() + l.after + 1e-3, "the list ends after the last button");
                check(l.before > 0 && l.after > 0, "both sides have something");
                near(l.listLen(), l.before + l.after, 1e-3, "the two sides are the list");
                // The mirrored row has the buttons before the head and the rest after it
                RailLayout k = rowMirror(density, scale);
                check(k.button[2][2] <= 0 && k.button[0][0] >= -k.before, "mirrored: the buttons are before the head");
                check(k.speedCx > k.headLen() && k.captionCx[0] > k.headLen() && k.captionCx[0] < k.speedCx, "mirrored: the caption and the speed are after it");
                near(l.listLen(), k.listLen(), 1e-3, "the same list");
                near(l.signCx[0], k.signCx[0], 1e-3, "the same head");
                near(l.headLen(), k.headLen(), 1e-3, "the same head length");
                // Row 26: one source, and the HUD's source off: the warning sign stands in, centred, with no empty column
                for (boolean osm : new boolean[] {true, false}) {
                    for (boolean car : new boolean[] {true, false}) {
                        for (int hud : new int[] {Options.OSM, Options.CAR, Options.NONE}) {
                            RailLayout m = RailLayout.rowOf(density, scale, osm, car, hud);
                            near(m.axis, m.signCy[0], 1e-3, "sign centred");
                            near(m.band + m.width / 2, m.signCx[0], 1e-3, "and on the axis of the sign zone, after the icon band");
                            int captions = 0;
                            for (int i = 0; i < m.signs; i++) {
                                captions += m.kind[i] == RailLayout.STANDALONE ? 0 : 1;
                            }
                            float col = Theme.ROW_COLUMN_DP * density * scale;
                            float bw = Theme.ROW_BUTTON_DP * density * scale;
                            float pad = Theme.RAIL_PAD_DP * density * scale;
                            float expect = m.listTop + pad + (captions + 1) * col
                                    + pad + (m.button.length + 1) * bw + m.button.length * Theme.TARGET_GAP_DP * density * scale + pad;
                            near(expect, m.height, 1e-2, "no empty slot: osm " + osm + " car " + car + " hud " + hud);
                        }
                    }
                }
            }
        }
    }

    static void rowSides() throws Exception {
        // R183: the view draws, places and hits with the row that matches the way it opens, and opens both sides at once
        String view = src("RailView");
        // Four draws and places, and the roll gate's diameter (sign-roll SR6 2)
        eq(5, count(view, "shownRow()") - 1);
        check(view.contains("turns.row.dir() == RailLayout.LEFT ? rowMirror : rowLayout"), "the mirrored row is the one drawn when the buttons go before the head");
        check(between(view, "private void drawStyle(", "/** What the list holds").contains("{l.headLen(), 0, l.headLen() + l.after * open, h}"),
                "the row's second side opens after the head");
    }

    static void rowHits() throws Exception {
        int[] buttons = {RailLayout.HUD, RailLayout.CHIME, RailLayout.VISUAL, RailLayout.SETTINGS};
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (boolean isRow : new boolean[] {false, true}) {
                    for (int grow : isRow ? new int[] {RailLayout.RIGHT, RailLayout.LEFT} : new int[] {RailLayout.DOWN, RailLayout.UP}) {
                        RailLayout l = isRow ? grow == RailLayout.LEFT ? rowMirror(density, scale) : row(density, scale) : up(density, scale);
                        // Row 27: at 0, 0.37 and 1 open (not 0.5: a button centre can lie exactly on the edge), a touch hits what is visible and nothing that is not
                        for (float p : new float[] {0f, 0.37f, 1f}) {
                            float shown = l.listLen() * p;
                            boolean before = grow == RailLayout.UP;
                            for (int i = 0; i < l.button.length; i++) {
                                float[] b = l.button[i];
                                float cx = (b[0] + b[2]) / 2;
                                float cy = (b[1] + b[3]) / 2;
                                float off = l.contentOffset(p, grow);
                                float wx = isRow ? cx + off : cx;
                                float wy = isRow ? cy : cy + off;
                                float along = isRow ? wx : wy;
                                boolean visible = isRow ? cx >= -l.before * p && cx <= 0 || cx >= l.headLen() && cx <= l.headLen() + l.after * p
                                        : before ? along >= 0 && along <= shown : along >= l.headLen() && along <= l.headLen() + shown;
                                int got = l.hit(wx, wy, p, grow);
                                eq(visible ? buttons[i] : RailLayout.NONE, got);
                            }
                            // The toggle is always there, where the head is
                            float t = l.toggleAlong(p, grow);
                            int got = isRow ? l.hit(t, l.toggleAcross(), p, grow) : l.hit(l.toggleAcross(), t, p, grow);
                            eq(RailLayout.CHEVRON, got);
                            // The main sign's zone answers nothing
                            float head = l.headOffset(p, grow);
                            int sign = isRow ? l.hit(head + l.signOffset(grow), l.signAcross(), p, grow) : l.hit(l.signAcross(), head + l.signOffset(grow), p, grow);
                            eq(RailLayout.NONE, sign);
                        }
                    }
                }
                for (boolean isRow : new boolean[] {false, true}) {
                    RailLayout l = isRow ? row(density, scale) : up(density, scale);
                    // Row 29: the ring, the glow and the shake of the main sign are inside the head, at the very top or bottom too
                    check(l.signReach[0] <= l.signCy[0] + 1e-3, "above the sign there is room for its reach");
                    check(l.signReach[0] <= l.width / 2 + 1e-3, "and beside it");
                    check(l.signCy[0] + l.signReach[0] <= l.windowHeightAt(0) + 1e-3, "and below it");
                }
            }
        }
        // Row 28: the list's background follows the stored opacity at 0 and 100 %, day and night, and is drawn behind the list only
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night, 0);
            eq(0, Theme.railBg >>> 24);
            Theme.apply(night, 100);
            eq(255, Theme.railBg >>> 24);
        }
        Theme.apply(false);
        String draw = between(src("RailView"), "private void drawStyle(", "/** What the list holds");
        int sign = draw.indexOf("sign(c, l, 0);");
        int bg = draw.indexOf("buttons.list(");
        check(sign >= 0 && bg > sign && draw.indexOf("if (open > 0) {") < bg, "no background behind the sign, in either style");
    }

    static void windowFlags() throws Exception {
        // Row 33: still 8|32, and none of the flags that would keep the screen on or lay a window out over the bars
        eq(8 | 32, Theme.WINDOW_FLAGS);
        eq(0, Theme.WINDOW_FLAGS & (128 | 256 | 512));
        eq(Theme.WINDOW_FLAGS, RailWindow.flags());
        eq(Theme.WINDOW_FLAGS, RailWindow.spec(true, 0, 0)[3]);
        eq(Theme.WINDOW_FLAGS, RailWindow.spec(false, 10, 20, 300, 400)[3]);
        int[] s = RailWindow.spec(false, 10, 20, 300, 400);
        eq(300, s[0]);
        eq(400, s[1]);
        eq(10, s[6]);
        eq(20, s[7]);
        eq(Theme.WINDOW_WRAP, RailWindow.spec(false, 10, 20, 0, 0)[0]);
        // LayoutParams stay only in RailWindow (S48 G3)
        try (Stream<Path> files = Files.walk(probeDir.resolve("src/com/zkerhub/link/app"))) {
            for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java"))::iterator) {
                String name = p.getFileName().toString();
                String text = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                if (!name.equals("RailWindow.java") && text.contains("new WindowManager.LayoutParams(")) {
                    throw new AssertionError(name + " builds WindowManager.LayoutParams");
                }
            }
        }
        check(!src("RailWindow").contains("FLAG_KEEP_SCREEN_ON") && !src("RailWindow").contains("FLAG_LAYOUT_NO_LIMITS"), "no flags added");
    }

    /* ---------------------------------------------------------------- storage */

    private static Options stored(Map<String, Object> m) {
        return SettingsCodec.options(m);
    }

    static void oldStorage() throws Exception {
        // Row 34: an old (RIGHT, 50, not hidden) is the same pixel place, upright, and not snapped by the Off default
        Map<String, Object> m = new HashMap<>();
        m.put(SettingsCodec.SIDE, Options.RIGHT);
        m.put(SettingsCodec.Y, 50);
        m.put(SettingsCodec.HIDDEN, false);
        Options o = stored(m);
        eq(Options.UPRIGHT, o.style);
        eq(Options.SNAP_OFF, o.snap);
        eq(Options.FINE_MAX, o.xFine);
        eq(5000, o.yFine);
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (int[] area : new int[][] {CAR, SMALL}) {
                    RailLayout up = up(density, scale);
                    float[] s = RailPlace.anchor(up, o.xFine, o.yFine, area[0], area[1], RailPlace.gap(density));
                    // The old x: flush to the right edge. The old 50 % is the middle of the new, wider range (S176b R10: no migration, a place between the edges may shift)
                    int oldLeft = area[0] - Math.round(up.width) + Math.round(RailPlace.roomSide(up));
                    near(oldLeft, s[0] - up.signCx[0], 1.01, "the old x");
                    near((RailPlace.topLimit(up, RailPlace.gap(density)) + RailPlace.bottomLimit(up, area[1], RailPlace.gap(density))) / 2, s[1], 1.01, "the old 50 % is the middle of the new range");
                }
            }
        }
        // The left edge too, and the top and bottom of the old range
        for (int[] old : new int[][] {{Options.LEFT, 0}, {Options.RIGHT, 100}, {Options.LEFT, 100}, {Options.RIGHT, 0}}) {
            Map<String, Object> n = new HashMap<>();
            n.put(SettingsCodec.SIDE, old[0]);
            n.put(SettingsCodec.Y, old[1]);
            Options p = stored(n);
            eq(old[0] == Options.LEFT ? 0 : Options.FINE_MAX, p.xFine);
            eq(old[1] * 100, p.yFine);
            eq(Options.UPRIGHT, p.style);
        }
        // Row 35: values outside the range are clamped as Options does; the rail is on the screen
        for (int[] bad : new int[][] {{7, 50}, {Options.RIGHT, -5}, {Options.RIGHT, 150}, {-3, 10}}) {
            Map<String, Object> n = new HashMap<>();
            n.put(SettingsCodec.SIDE, bad[0]);
            n.put(SettingsCodec.Y, bad[1]);
            Options p = stored(n);
            check(p.side == Options.LEFT || p.side == Options.RIGHT, "a side");
            check(p.yFine >= 0 && p.yFine <= Options.FINE_MAX && p.xFine >= 0 && p.xFine <= Options.FINE_MAX, "a place");
            RailLayout up = up(1.5f, 1f);
            float[] s = RailPlace.anchor(up, p.xFine, p.yFine, CAR[0], CAR[1], GAP);
            int overX = Math.round(RailPlace.roomSide(up));
            check(s[0] - up.signCx[0] >= -overX && s[0] - up.signCx[0] + up.width <= CAR[0] + overX && s[1] - up.signCy[0] >= -Math.round(RailPlace.roomTop(up, GAP))
                    && s[1] - up.signCy[0] + up.collapsedHeight() <= CAR[1] + Math.round(RailPlace.roomBottom(up, GAP)), "on the screen");
        }
        // Row 36: hidden stays hidden, and the tab is at the old side and height
        Map<String, Object> h = new HashMap<>();
        h.put(SettingsCodec.SIDE, Options.LEFT);
        h.put(SettingsCodec.Y, 30);
        h.put(SettingsCodec.HIDDEN, true);
        Options t = stored(h);
        check(t.hidden, "still hidden");
        eq(Options.LEFT, t.side);
        int tabH = 180;
        eq(RailDrag.yPx(30, CAR[1], tabH), RailDrag.finePx(t.yFine, CAR[1], tabH));
        // The place is a pure function of what is stored, so nothing is moved by being read
        eq(describe(t), describe(stored(SettingsCodec.encode(t))));
    }

    private static String describe(Options o) {
        return o.side + "/" + o.xPct + "/" + o.yPct + "/" + o.xFine + "/" + o.yFine + "/" + o.style + "/" + o.snap + "/" + o.hidden;
    }

    static void storage() throws Exception {
        // Row 37: a free drop at 2 %, then a taller rail: the style stays what was stored, never derived from the place
        Options o = new Options(0, 0, 0, 0, Options.RIGHT, 2, 40, 4000, 200, Options.UPRIGHT, Options.SNAP_ALL, false, true, 80);
        eq(Options.UPRIGHT, o.style);
        for (float scale : SIZES) {
            RailLayout up = up(1.5f, scale);
            float[] s = RailPlace.anchor(up, o.xFine, o.yFine, CAR[0], CAR[1], GAP);
            check(s[1] - up.signCy[0] >= -Math.round(RailPlace.roomTop(up, GAP)), "the ring is inside at the top");
            eq(Options.UPRIGHT, stored(SettingsCodec.encode(o)).style);
        }
        String placer = src("RailPlacer");
        check(between(placer, "void apply(Options o)", "view.setRow(").contains("o.style"), "the stored style is what is shown");
        check(!between(placer, "void apply(Options o)", "void follow()").contains("RailPlace.decide"), "restoring never judges a zone");
        // Row 38: a stored flat rail at the top comes back flat, flush, with its x kept
        Options f = new Options(0, 0, 0, 0, Options.LEFT, 0, 30, 3000, 0, Options.ROW, Options.SNAP_ALL, false, true, 80);
        eq(Options.ROW, f.style);
        RailLayout row = row(1.5f, 1f);
        float[] s = RailPlace.anchor(row, f.xFine, f.yFine, CAR[0], CAR[1], GAP);
        near(RailPlace.ringR(row) + GAP, s[1], 1.01, "the ring a gap below the top");
        near(RailDrag.finePx(3000, CAR[0], Math.round(row.widthAt(0))), s[0] - row.signCx[0], 1.01, "the x kept");
        // Row 39: Reset leaves the place and style and puts the snapping choice back; its section's Reset does the same
        java.util.Set<String> reset = new java.util.HashSet<>(java.util.Arrays.asList(SettingsCodec.RESET_KEYS));
        for (String keep : new String[] {SettingsCodec.SIDE, SettingsCodec.X, SettingsCodec.Y, SettingsCodec.XF, SettingsCodec.YF,
            SettingsCodec.STYLE, SettingsCodec.HIDDEN}) {
            check(!reset.contains(keep), "Reset leaves " + keep);
        }
        check(reset.contains(SettingsCodec.SNAP), "Reset puts the snapping choice back");
        check(java.util.Arrays.asList(SectionKeys.of(PageFrame.pageNamed("Overlay"))).contains(SettingsCodec.SNAP), "and its section does");
        eq(Options.SNAP_OFF, Options.defaults().snap);
        // Row 40: "Back to the right edge" writes the place and style together, upright, and one Undo puts all of it back
        String page = src("SettingsActivity");
        String action = between(page, "widgets.action(\"Rail position\"", "}));");
        check(action.contains("widgets.changing(\"Rail position\", RAIL_PLACE_KEYS);"), "one Undo entry");
        check(action.contains("prefs.setSpot(Options.RIGHT, Options.FINE_MAX, Options.defaults().yFine, Options.UPRIGHT, false);"), "x, y and style together");
        String keys = between(page, "RAIL_PLACE_KEYS = {", "};");
        for (String k : new String[] {"SIDE", "X", "Y", "XF", "YF", "STYLE", "HIDDEN"}) {
            check(java.util.regex.Pattern.compile("SettingsCodec\\." + k + "\\b").matcher(keys).find(), "the Undo covers " + k);
        }
        Map<String, Object> now = new HashMap<>();
        now.put(SettingsCodec.SIDE, Options.LEFT);
        now.put(SettingsCodec.X, 40);
        now.put(SettingsCodec.XF, 4000);
        now.put(SettingsCodec.Y, 30);
        now.put(SettingsCodec.YF, 3000);
        now.put(SettingsCodec.STYLE, Options.ROW);
        now.put(SettingsCodec.HIDDEN, true);
        UndoSeries series = new UndoSeries(new Clock(), 5000, new UndoWindow.Timer() {
            @Override
            public void after(long ms) {
            }

            @Override
            public void cancel() {
            }
        });
        String[] placeKeys = {SettingsCodec.SIDE, SettingsCodec.X, SettingsCodec.Y, SettingsCodec.XF, SettingsCodec.YF, SettingsCodec.STYLE,
            SettingsCodec.HIDDEN};
        series.changing(now, placeKeys);
        Map<String, Object> after = new HashMap<>(now);
        after.put(SettingsCodec.SIDE, Options.RIGHT);
        after.put(SettingsCodec.X, 100);
        after.put(SettingsCodec.XF, Options.FINE_MAX);
        after.put(SettingsCodec.Y, 50);
        after.put(SettingsCodec.YF, 5000);
        after.put(SettingsCodec.STYLE, Options.UPRIGHT);
        after.put(SettingsCodec.HIDDEN, false);
        after.putAll(series.undo());
        eq(describe(stored(now)), describe(stored(after)));
        // Row 41: new keys missing or of the wrong type read as the defaults, with no crash
        for (Object bad : new Object[] {"x", true, 3.5, 9999L, -1, null}) {
            Map<String, Object> w = new HashMap<>();
            for (String k : new String[] {SettingsCodec.X, SettingsCodec.XF, SettingsCodec.YF, SettingsCodec.STYLE, SettingsCodec.SNAP}) {
                w.put(k, bad);
            }
            Options p = stored(w);
            check(p.style == Options.UPRIGHT && p.snap == Options.SNAP_OFF, "defaults for " + bad);
            check(p.xFine >= 0 && p.xFine <= Options.FINE_MAX && p.yFine >= 0 && p.yFine <= Options.FINE_MAX, "a place for " + bad);
        }
        eq(describe(Options.defaults()), describe(stored(new HashMap<>())));
    }

    static void otherSizes() throws Exception {
        // Row 42: 3200 x 2000 to 2000 x 3200 and back: the stored shares are not touched, the rail is whole and clear of the bars
        Options o = new Options(0, 0, 0, 0, Options.RIGHT, 30, 62, 6234, 3017, Options.UPRIGHT, Options.SNAP_OFF, false, true, 80);
        int[][] areas = {{3200, 1600, 0, 160}, {2000, 2900, 0, 160}, {3200, 1600, 0, 160}, {1280, 720, 0, 48}};
        float[] first = null;
        for (int[] a : areas) {
            RailLayout up = up(1.5f, 1.2f);
            float[] s = RailPlace.anchor(up, o.xFine, o.yFine, a[0], a[1], GAP);
            float left = s[0] - up.signCx[0];
            float top = s[1] - up.signCy[0];
            check(left >= 0 && left + up.width <= a[0] && top >= 0 && top + up.collapsedHeight() <= a[1], "whole inside " + a[0] + "x" + a[1]);
            if (first == null) {
                first = s;
            } else if (a[0] == 3200) {
                near(first[0], s[0], 0.01, "back to the same place");
                near(first[1], s[1], 0.01, "x and y");
            }
            eq(6234, o.xFine);
            eq(3017, o.yFine);
        }
        // The window follows the display on every refresh: the area is read again and the place worked out from the stored shares
        String placer = src("RailPlacer");
        check(between(placer, "void follow()", "private void place(").contains("int[] a = area();"), "the area is read on every follow");
        check(src("DriveService").contains("placer.follow();"), "every refresh places the window");
        check(Theme.AREA_CACHE_MS <= 1000, "a change of size shows within a second");
        // Row 44: no room at all: no division by zero, shares 0
        eq(0, RailDrag.fine(50, 100, 100));
        eq(0, RailDrag.fine(50, 100, 300));
        eq(0, RailDrag.finePx(5000, 100, 300));
        RailLayout up = up(1.5f, 1.4f);
        RailLayout row = row(1.5f, 1.4f);
        float[] c = RailPlace.clamp(up, 50, 50, 100, 100, GAP);
        check(!Float.isNaN(c[0]) && !Float.isNaN(c[1]), "a clamp in a tiny area");
        int[] d = RailPlace.drop(RailPlace.TOP, up, row, 50, 50, 100, 100, GAP);
        eq(0, d[0]);
        float[] g = RailPlace.anchor(up, 5000, 5000, 100, 100, GAP);
        check(!Float.isNaN(g[0]), "an anchor in no room");
        RailDragSession s = new RailDragSession(up, row, Options.SNAP_ALL, 1.5f, 50, 50, false);
        s.move(10, 10, 50, 50, new int[] {100, 100, 0, 0}, PLAIN);
        int[] e = s.drop(new int[] {100, 100, 0, 0});
        check(e[0] >= 0 && e[1] >= 0, "a drop with no room");
    }

    /* ---------------------------------------------------------------- hiding */

    static void hiding() throws Exception {
        float w = CAR[0];
        for (float density : DENSITIES) {
            float zone = Theme.HIDE_EDGE_DP * density;
            float travel = Theme.HIDE_TRAVEL_DP * density;
            // Row 45: a fling past the left or right edge hides, in every mode and both styles, and never snaps
            for (int snap : new int[] {Options.SNAP_OFF, Options.SNAP_SIDES, Options.SNAP_ALL}) {
                eq(RailDrag.HIDE_LEFT, RailDrag.release(5, 5 + 100 * density, w, density));
                eq(RailDrag.HIDE_RIGHT, RailDrag.release(w - 5, w - 5 - 100 * density, w, density));
                check(snap >= 0, "the release looks at no mode");
            }
            // Row 46: the hide zone (40 dp) lies inside the snap zone (48 dp): hide is judged first and needs a travel of 24 dp
            eq(RailDrag.HIDE_LEFT, RailDrag.release(zone / 2, zone / 2 + travel, w, density));
            check(!RailDrag.hides(RailDrag.release(zone / 2, zone / 2 + travel - 1, w, density)), "a short travel snaps");
            check(!RailDrag.hides(RailDrag.release(zone + 1, 5, w, density)), "outside the zone, no hide");
        }
        String placer = src("RailPlacer");
        String end = between(placer, "public void dragEnd(", "session = null;\n        apply(prefs.options());");
        int hide = end.indexOf("RailDrag.hides(outcome)");
        int drop = end.indexOf("session.drop(a)");
        check(hide >= 0 && drop > hide, "hide is judged before any snap");
        // Row 47: a fling past the top or bottom never hides: the release has no height to look at; All snaps, Off and Left and right stay
        check(RailDrag.class.getDeclaredMethods().length > 0, "reflection works");
        boolean heightless = false;
        for (java.lang.reflect.Method m : RailDrag.class.getDeclaredMethods()) {
            if (m.getName().equals("release")) {
                eq(4, m.getParameterCount());
                heightless = true;
            }
        }
        check(heightless, "release takes x only");
        Rig r = new Rig(1.5f, 1f, CAR);
        for (int snap : new int[] {Options.SNAP_OFF, Options.SNAP_SIDES, Options.SNAP_ALL}) {
            r.start(snap, 1000, 600, false);
            r.finger(r.up.signCx[0] + 1000, -400);
            int[] d = r.drop();
            eq(snap == Options.SNAP_ALL ? Options.ROW : Options.UPRIGHT, d[2]);
            eq(0, d[1]);
            r.start(snap, 1000, 600, false);
            r.finger(r.up.signCx[0] + 1000, CAR[1] + 400, ABOVE);
            d = r.drop();
            eq(snap == Options.SNAP_ALL ? Options.ROW : Options.UPRIGHT, d[2]);
            eq(Options.FINE_MAX, d[1]);
        }
        // Row 48: a hidden rail comes back to the place and style it had before: hiding writes the side and the tab's height only
        String prefs = src("AppPrefs");
        String tab = between(prefs, "void setTab(", "/** The style alone");
        check(tab.contains("SettingsCodec.SIDE") && tab.contains("TAB_Y") && tab.contains("SettingsCodec.HIDDEN")
                && !tab.contains("SettingsCodec.X") && !tab.contains("SettingsCodec.Y") && !tab.contains("SettingsCodec.STYLE"),
                "hiding writes the side and the tab's own height, and leaves x, y and the style alone (R183)");
        Map<String, Object> m = new HashMap<>();
        m.put(SettingsCodec.SIDE, Options.RIGHT);
        m.put(SettingsCodec.X, 40);
        m.put(SettingsCodec.XF, 4000);
        m.put(SettingsCodec.Y, 0);
        m.put(SettingsCodec.YF, 0);
        m.put(SettingsCodec.STYLE, Options.ROW);
        m.put(SettingsCodec.SNAP, Options.SNAP_ALL);
        Options before = stored(m);
        m.put(SettingsCodec.SIDE, Options.LEFT);
        m.put(SettingsCodec.Y, 33);
        m.put(SettingsCodec.YF, 3333);
        m.put(SettingsCodec.HIDDEN, true);
        Options hidden = stored(m);
        m.put(SettingsCodec.HIDDEN, false);
        Options back = stored(m);
        eq(before.xFine, back.xFine);
        eq(before.style, back.style);
        check(hidden.hidden && !back.hidden, "hidden, then back");
        check(between(placer, "public void reveal()", "@Override").contains("prefs.setHidden(false);"), "a tap on the tab puts the place back");
        // Row 49: a long-press and drag of the tab keeps it on an edge
        String follow = between(placer, "void follow()", "private void place(");
        check(follow.contains("placed.side == Options.RIGHT ? a[0] - w : 0"), "the tab is on the left or right edge");
        check(end.contains("if (tabDrag) {") && end.contains("RailDrag.right(outcome) ? Options.RIGHT : Options.LEFT"), "a dragged tab stores its side");
        hiddenPlace(placer, prefs);
        // Row 50 (H1a): the tab shows the sign's own warning, from state.sign(), and no longer a dot from the ON flag
        String drawTab = between(src("RailView"), "private void drawTab(", "private void endTouch()");
        check(drawTab.contains("state.tabSign()") && !drawTab.contains("state.on") && !drawTab.contains("drawCircle"), "the sign's warning, no dot");
        check(!placer.contains("controller") && !placer.contains("chime.") && !placer.contains("ChimePlayer"), "hiding touches no engine or chime");
    }

    /** R183, S136a O3: the tab has its own height; a flat row at the top, dragged down and flung to the tab, comes back flat at the top. */
    static void hiddenPlace(String placer, String prefs) throws Exception {
        check(prefs.contains("private static final String TAB_Y"), "the tab has its own key");
        check(between(prefs, "int tabFine(", "}").contains("TAB_Y"), "read from it");
        check(between(prefs, "void setSpot(", "/** A rail that goes").contains("remove(TAB_Y)"), "a drop forgets the tab height");
        check(between(prefs, "void setHidden(", "/** The rail's size step").contains("remove(TAB_Y)"), "a reveal forgets it too");
        String follow = between(placer, "void follow()", "private void place(");
        check(follow.contains("RailDrag.finePx(prefs.tabFine(placed.yFine), a[1], h)"), "the tab sits at its own height, else at the place's");
        // O4: the style is the stored one and not a function of the height
        check(between(placer, "void apply(Options o)", "void follow()").contains("boolean row = o.style == Options.ROW;"), "style from the stored style");
        // O5: the tab is never of height 0
        check(follow.contains("int h = view.tabHeightPx();") && Theme.TAB_HEIGHT_DP > 0, "the tab has a height");
        check(src("RailView").contains("(int) (Theme.TAB_HEIGHT_DP * density)"), "its height is the theme's");
        // A flat row at the top, dragged to mid-screen and flung: the tab takes that height, the stored place and style are unchanged
        for (int[] area : new int[][] {CAR, SMALL}) {
            Rig r = new Rig(1.5f, 1f, area);
            r.start(Options.SNAP_ALL, 400, 0, true);
            r.finger(r.up.signCx[0] + 400, r.area[1] / 2.0);
            check(!r.s.row(), "dragged down, it is upright live");
            int tab = r.s.tabFine(area);
            check(tab > Options.FINE_MAX / 4 && tab < Options.FINE_MAX, "the tab takes the height it was flung from: " + tab);
            Map<String, Object> m = new HashMap<>();
            m.put(SettingsCodec.SIDE, Options.LEFT);
            m.put(SettingsCodec.X, 4);
            m.put(SettingsCodec.XF, 400);
            m.put(SettingsCodec.Y, 0);
            m.put(SettingsCodec.YF, 0);
            m.put(SettingsCodec.STYLE, Options.ROW);
            m.put(SettingsCodec.SNAP, Options.SNAP_ALL);
            m.put(SettingsCodec.HIDDEN, true);
            Options o = stored(m);
            eq(0, o.yFine);
            eq(Options.ROW, o.style);
        }
    }

    /* ---------------------------------------------------------------- the snapping choice */

    static void snapChoice() throws Exception {
        // Row 51: Off to All with the rail in the top zone: nothing moves until the next drop
        check(!RailPlace.turnsUpright(Options.UPRIGHT, Options.SNAP_ALL), "an upright rail is never moved by a choice");
        check(!RailPlace.turnsUpright(Options.UPRIGHT, Options.SNAP_OFF), "nor to Off");
        check(!RailPlace.turnsUpright(Options.UPRIGHT, Options.SNAP_SIDES), "nor to Left and right (row 53: snapped left stays at x 0)");
        // Row 52: All to Off or Left and right while flat at the top: upright at the same anchor, on screen, through Anim, stored
        check(RailPlace.turnsUpright(Options.ROW, Options.SNAP_OFF) && RailPlace.turnsUpright(Options.ROW, Options.SNAP_SIDES), "a flat row turns");
        check(!RailPlace.turnsUpright(Options.ROW, Options.SNAP_ALL), "but not while All stays");
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (int[] area : new int[][] {CAR, SMALL}) {
                    RailLayout up = up(density, scale);
                    RailLayout row = row(density, scale);
                    for (int xf : new int[] {0, 1234, 5000, Options.FINE_MAX}) {
                        for (int yf : new int[] {0, Options.FINE_MAX}) {
                            float[] was = RailPlace.anchor(row, xf, yf, area[0], area[1], RailPlace.gap(density));
                            int[] d = RailPlace.upright(up, row, xf, yf, area[0], area[1], RailPlace.gap(density));
                            eq(Options.UPRIGHT, d[2]);
                            float[] now = RailPlace.anchor(up, d[0], d[1], area[0], area[1], RailPlace.gap(density));
                            float[] c = RailPlace.clamp(up, was[0], was[1], area[0], area[1], RailPlace.gap(density));
                            near(c[0], now[0], 1.01, "the same anchor, x");
                            near(c[1], now[1], 1.01, "the same anchor, y");
                            check(now[0] - up.signCx[0] >= 0 && now[0] - up.signCx[0] + up.width <= area[0], "on the screen across");
                        }
                    }
                }
            }
        }
        String placer = src("RailPlacer");
        String apply = between(placer, "void apply(Options o)", "void follow()");
        check(apply.contains("prefs.setSpot(") && apply.contains("view.setRow(row, !putUp || back);"), "stored, and moved by the style motion");
        // Row 54: a choice changed during a drag is not the drag's: the drag keeps the one it began with, and apply waits for the drop
        check(between(placer, "void apply(Options o)", "boolean back").contains("if (dragging) {\n            return;"), "no apply during a drag");
        eq(0, count(placer, "placed.snap"));
        eq(1, count(placer, "RailDragSession.begin("));
        check(between(placer, "public void dragStart(", "public void dragMove(").contains("RailDragSession.begin(placed,"), "taken at the start, from the stored options");
        eq(1, count(src("RailDragSession"), "placed.snap"));
        Rig r = new Rig(1.5f, 1f, CAR);
        r.start(Options.SNAP_OFF, 800, 500, false);
        r.finger(r.up.signCx[0] + 800, 5);
        check(!r.s.row(), "a drag begun with Off never turns flat");
        // Row 55: a change of the choice, then Undo: the choice and the style come back together
        String page = src("SettingsActivity");
        String snapKeys = between(page, "RAIL_SNAP_KEYS = {", "};");
        for (String k : new String[] {"SNAP", "STYLE", "X", "Y", "XF", "YF", "SIDE"}) {
            check(java.util.regex.Pattern.compile("SettingsCodec\\." + k + "\\b").matcher(snapKeys).find(), "the Undo of the choice covers " + k);
        }
        check(page.contains("widgets.pick(\"Rail snapping\""), "the setting is on the Overlay page");
        check(page.contains("new String[] {\"Off\", \"Left and right edges\", \"All edges\"}"), "Off, Left and right edges, All edges");
        Map<String, Object> now = new HashMap<>();
        now.put(SettingsCodec.SNAP, Options.SNAP_ALL);
        now.put(SettingsCodec.STYLE, Options.ROW);
        now.put(SettingsCodec.X, 40);
        now.put(SettingsCodec.XF, 4000);
        now.put(SettingsCodec.Y, 0);
        now.put(SettingsCodec.YF, 0);
        now.put(SettingsCodec.SIDE, Options.LEFT);
        UndoSeries series = new UndoSeries(new Clock(), 5000, new UndoWindow.Timer() {
            @Override
            public void after(long ms) {
            }

            @Override
            public void cancel() {
            }
        });
        series.changing(now, SettingsCodec.SNAP, SettingsCodec.SIDE, SettingsCodec.X, SettingsCodec.Y, SettingsCodec.XF, SettingsCodec.YF,
                SettingsCodec.STYLE);
        Map<String, Object> after = new HashMap<>(now);
        after.put(SettingsCodec.SNAP, Options.SNAP_OFF);
        after.put(SettingsCodec.STYLE, Options.UPRIGHT);
        after.put(SettingsCodec.YF, 700);
        after.put(SettingsCodec.Y, 7);
        after.putAll(series.undo());
        eq(describe(stored(now)), describe(stored(after)));
        eq(Options.SNAP_ALL, stored(after).snap);
        eq(Options.ROW, stored(after).style);
    }

    /* ---------------------------------------------------------------- the toggle */

    static void toggleFixed() throws Exception {
        // Rows 56 to 59: wherever the head is, the toggle is at one place on the screen whatever the progress, and the list is whole
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (int[] area : new int[][] {CAR, SMALL}) {
                    for (boolean isRow : new boolean[] {false, true}) {
                        RailLayout l = isRow ? row(density, scale) : up(density, scale);
                        float[] head = RailPlace.headSize(l);
                        boolean fits = isRow ? l.headLen() + l.listLen() <= area[0] : l.headLen() + l.listLen() <= area[1];
                        for (float fx : new float[] {0f, 0.02f, 0.25f, 0.5f, 0.75f, 0.98f, 1f}) {
                            for (float fy : new float[] {0f, 0.02f, 0.25f, 0.5f, 0.75f, 0.98f, 1f}) {
                                int left = Math.round(fx * Math.max(0, area[0] - head[0]));
                                int top = Math.round(fy * Math.max(0, area[1] - head[1]));
                                float sx = left + l.signCx[0];
                                float sy = top + l.signCy[0];
                                int grow = RailPlace.grow(l, sx, sy, area[0], area[1]);
                                RailLayout g = isRow && grow == RailLayout.LEFT ? rowMirror(density, scale) : l;
                                float tx = Float.NaN;
                                float ty = Float.NaN;
                                float signX = Float.NaN;
                                float signY = Float.NaN;
                                for (int step = 0; step <= 20; step++) {
                                    float p = step / 20f;
                                    float[] r = RailPlace.rect(g, p, grow, sx, sy);
                                    float ox = isRow ? g.toggleAlong(p, grow) : g.toggleAcross();
                                    float oy = isRow ? g.toggleAcross() : g.toggleAlong(p, grow);
                                    float x = r[0] + ox;
                                    float y = r[1] + oy;
                                    float hx = r[0] + (isRow ? g.headOffset(p, grow) + g.signOffset(grow) : g.signCx[0]);
                                    float hy = r[1] + (isRow ? g.signCy[0] : g.headOffset(p, grow) + g.signOffset(grow));
                                    if (step == 0) {
                                        tx = x;
                                        ty = y;
                                        signX = hx;
                                        signY = hy;
                                    }
                                    near(tx, x, 1.0, "the toggle's x at " + p);
                                    near(ty, y, 1.0, "the toggle's y at " + p);
                                    near(signX, hx, 1.0, "the sign's x at " + p);
                                    near(signY, hy, 1.0, "the sign's y at " + p);
                                    near(sx, hx, 1.01, "the sign is at the anchor");
                                    near(sy, hy, 1.01, "and the anchor");
                                    // The list is whole inside the free area whenever it fits on either side
                                    // each side with the toggle on it (S145): the head starts at the toggle when that is before the sign
                                    float startR = sx - l.signOffset(RailLayout.RIGHT);
                                    float startL = sx - l.signOffset(RailLayout.LEFT);
                                    boolean after = isRow ? startR >= l.before && area[0] - (startR + l.headLen()) >= l.after
                                            : l.headLen() + l.listLen() <= area[1] - (sy - l.signOffset(RailLayout.DOWN));
                                    boolean before = isRow ? startL >= l.after && area[0] - (startL + l.headLen()) >= l.before
                                            : sy - l.signOffset(RailLayout.UP) >= l.listLen();
                                    if (fits && (after || before)) {
                                        check(r[0] >= -1 && r[1] >= -1 && r[0] + r[2] <= area[0] + 1 && r[1] + r[3] <= area[1] + 1,
                                                "whole: row " + isRow + " at " + fx + "," + fy + " p " + p + " rect " + java.util.Arrays.toString(r)
                                                + " area " + area[0] + "x" + area[1]);
                                    }
                                }
                                // The direction: after when the list fits there, else before; inward at the ends
                                boolean isAfter = grow == RailLayout.DOWN || grow == RailLayout.RIGHT;
                                float startAfter = sx - l.signOffset(RailLayout.RIGHT);
                                float startBefore = sx - l.signOffset(RailLayout.LEFT);
                                float roomAfter = isRow ? area[0] - (startAfter + l.headLen()) : area[1] - (sy - l.signOffset(RailLayout.DOWN) + l.headLen());
                                float startUp = sy - l.signOffset(RailLayout.UP);
                                if (isRow) {
                                    // A row is on both sides: the buttons go after the head when both sides fit so, else before it when they fit so
                                    if (startAfter >= l.before && roomAfter >= l.after) {
                                        check(isAfter, "both sides fit as they are, so the buttons are after");
                                    } else if (startBefore >= l.after && area[0] - (startBefore + l.headLen()) >= l.before) {
                                        check(!isAfter, "they fit only the other way, so the buttons are before");
                                    }
                                    check(isAfter || startBefore >= 0, "the head with the toggle before the sign is on the screen");
                                } else if (roomAfter >= l.listLen()) {
                                    check(isAfter, "it fits after, so it opens after");
                                } else if (startUp >= l.listLen()) {
                                    check(!isAfter, "it does not fit after but fits before, so it opens before");
                                } else {
                                    check(isAfter == (startUp <= roomAfter), "it fits neither way: the larger room");
                                }
                            }
                        }
                    }
                }
            }
        }
        // The arrow turns to show the next action: it points where the list opens when closed, and back at the head when open
        for (int grow : new int[] {RailLayout.DOWN, RailLayout.UP, RailLayout.RIGHT, RailLayout.LEFT}) {
            float closed = RailLayout.chevronAngle(0, grow);
            float open = RailLayout.chevronAngle(1, grow);
            near(180, Math.abs(open - closed), 1e-3, "half a turn between the two states");
        }
        near(0, RailLayout.chevronAngle(0, RailLayout.DOWN), 1e-3, "closed, down: points down");
        near(180, RailLayout.chevronAngle(0, RailLayout.UP), 1e-3, "closed, up: points up");
        near(-90, RailLayout.chevronAngle(0, RailLayout.RIGHT), 1e-3, "closed, right: points right");
        near(90, RailLayout.chevronAngle(0, RailLayout.LEFT), 1e-3, "closed, left: points left");
        // The head never moves in the window's own coordinates either: only the list's offset does
        String view = src("RailView");
        check(view.contains("float head = l.headOffset(open, grow);"), "the head is drawn at its own offset");
        check(view.contains("l.togglePose(open, grow, turn.active(), turn.u(), turn.side())"), "the toggle is drawn from the layout's pose");
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (boolean isRow : new boolean[] {false, true}) {
                    RailLayout l = isRow ? row(density, scale) : up(density, scale);
                    for (int dir : new int[] {isRow ? RailLayout.RIGHT : RailLayout.DOWN, isRow ? RailLayout.LEFT : RailLayout.UP}) {
                        for (float open : new float[] {0f, 0.5f, 1f}) {
                            float[] pose = l.togglePose(open, dir, false, 0.5f, 1);
                            near(l.toggleAlong(open, dir), pose[0], 1e-4, "at rest the toggle is at the head's offset");
                            near(l.toggleAcross(), pose[1], 1e-4, "and across the middle");
                            near(RailLayout.chevronAngle(open, dir), pose[2], 1e-4, "at the resting angle");
                        }
                    }
                }
            }
        }
    }

    static void toggleTaps() throws Exception {
        // Row 60: a double toggle in 100 ms, and five taps in 300 ms: the last one wins, reversing from where it is
        Clock clock = new Clock();
        RailMotion m = new RailMotion(clock);
        m.toggle();
        clock.t += 50;
        float mid = m.progress();
        m.toggle();
        clock.t += 50;
        check(m.progress() <= mid + 1e-6f, "turned round from the progress it had");
        eq(false, m.target());
        boolean last = false;
        for (int i = 0; i < 5; i++) {
            last = m.toggle();
            clock.t += 60;
        }
        eq(true, last);
        eq(true, m.target());
        String placer = src("RailPlacer");
        eq(1, count(between(placer, "public void chevron()", "@Override"), "prefs.setRailExpanded("));
        // Row 61: held 500 ms then dragged: a drag, no toggle
        String view = src("RailView");
        String up = between(view, "case MotionEvent.ACTION_UP:", "case MotionEvent.ACTION_CANCEL:");
        check(up.indexOf("host.dragEnd(") < up.indexOf("host.chevron()"), "the drag branch comes first");
        check(view.contains("Anim.after(Theme.Timing.DRAG_HOLD, hold);"), "the hold starts a drag wherever the finger went down");
        // Row 62: a tap during a style motion is ignored: nothing jumps
        for (float density : DENSITIES) {
            RailLayout l = up(density, 1f);
            float t = l.toggleAlong(0, RailLayout.DOWN);
            eq(RailLayout.CHEVRON, RailPlace.touch(false, l, l.toggleAcross(), t, 0, RailLayout.DOWN));
            eq(RailLayout.NONE, RailPlace.touch(true, l, l.toggleAcross(), t, 0, RailLayout.DOWN));
            RailLayout r = row(density, 1f);
            eq(RailLayout.NONE, RailPlace.touch(true, r, r.toggleAlong(0, RailLayout.RIGHT), r.toggleAcross(), 0, RailLayout.RIGHT));
        }
        check(src("RailView").contains("RailPlace.touch(style.active() || turning(),"), "the view asks while the style or the toggle is moving");
        // Row 63: the toggle's touch area is at least 56 dp both ways, in every size step, both styles, both directions
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (boolean isRow : new boolean[] {false, true}) {
                    RailLayout l = isRow ? row(density, scale) : up(density, scale);
                    float min = Theme.TOUCH_MIN_DP * density;
                    check(l.chevronH >= min - 1e-3, "along: " + l.chevronH + " vs " + min);
                    check(l.chevronH >= min - 1e-3, "across: the area is a square (S179a O3)");
                    // and a touch at any point of that square hits it
                    for (int grow : isRow ? new int[] {RailLayout.RIGHT, RailLayout.LEFT} : new int[] {RailLayout.DOWN, RailLayout.UP}) {
                        float a0 = l.headOffset(0, grow) + l.toggleOffset(grow) - l.chevronH / 2;
                        for (float f : new float[] {0.01f, 0.5f, 0.99f}) {
                            float along = a0 + f * l.chevronH;
                            float across = l.toggleAcross() + (f - 0.5f) * l.chevronH;
                            eq(RailLayout.CHEVRON, isRow ? l.hit(along, across, 0, grow) : l.hit(across, along, 0, grow));
                        }
                    }
                }
            }
        }
    }

    /* ---------------------------------------------------------------- S145, S145a, S145b: the toggle circles the sign (refuter 187) */

    private static final int[] SWAPPED = {1600, 3200, 0, 160};

    static void turnDirection() throws Exception {
        // Rows 1-5, 55, 58: the direction is a function of the sign's place alone, the whole list fits or the larger room, one change over a sweep
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (int[] area : new int[][] {CAR, SMALL, SWAPPED}) {
                    RailLayout l = up(density, scale);
                    float[] head = RailPlace.headSize(l);
                    if (head[1] + 20 > area[1]) {
                        continue;
                    }
                    for (float sx : new float[] {l.signCx[0], area[0] / 2f, area[0] - l.signCx[0]}) {
                        int prev = -1;
                        int flips = 0;
                        for (float top = 0; top <= area[1] - head[1]; top += 1) {
                            float sy = top + l.signCy[0];
                            int dir = RailPlace.grow(l, sx, sy, area[0], area[1]);
                            float roomDown = area[1] - (sy - l.signOffset(RailLayout.DOWN) + l.headLen());
                            float roomUp = sy - l.signOffset(RailLayout.UP);
                            if (roomDown >= l.listLen()) {
                                eq(RailLayout.DOWN, dir);
                            } else {
                                eq(roomUp > roomDown ? RailLayout.UP : RailLayout.DOWN, dir);
                            }
                            // the chosen head, with its toggle, is whole on the screen (rows 4, 55)
                            float[] h = RailPlace.rect(l, 0, dir, sx, sy);
                            check(h[1] >= -1e-2 && h[1] + h[3] <= area[1] + 1e-2, "the chosen head is whole: top " + top + " dir " + dir + " " + java.util.Arrays.toString(h));
                            // worked out again with the chosen head's own place: the same answer (row 2)
                            eq(dir, RailPlace.grow(l, sx, h[1] + l.signOffset(dir), area[0], area[1]));
                            if (prev >= 0 && dir != prev) {
                                flips++;
                            }
                            prev = dir;
                        }
                        check(flips <= 1, "one change over the whole sweep, no band that flips back and forth: " + flips);
                        // Row 3: the list exactly fits below, and one pixel either way
                        float edge = area[1] - l.headLen() + l.signOffset(RailLayout.DOWN) - l.listLen();
                        if (edge - 1 >= l.signCy[0] && edge + 1 <= area[1] - head[1] + l.signCy[0]) {
                            eq(RailLayout.DOWN, RailPlace.grow(l, sx, edge - 1, area[0], area[1]));
                            float roomDown = area[1] - (edge + 1 - l.signOffset(RailLayout.DOWN) + l.headLen());
                            eq(edge + 1 - l.signOffset(RailLayout.UP) > roomDown ? RailLayout.UP : RailLayout.DOWN, RailPlace.grow(l, sx, edge + 1, area[0], area[1]));
                        }
                    }
                    // Row 5: the flat row, swept along x: the head with its toggle is whole, and it is worked out again with the chosen head
                    RailLayout r = row(density, scale);
                    RailLayout m = rowMirror(density, scale);
                    float[] rh = RailPlace.headSize(r);
                    if (rh[0] + 20 > area[0]) {
                        continue;
                    }
                    for (float sy : new float[] {r.signCy[0], area[1] - r.signCy[0]}) {
                        for (float left = 0; left <= area[0] - rh[0]; left += 3) {
                            float sx = left + r.signCx[0];
                            int dir = RailPlace.grow(r, sx, sy, area[0], area[1]);
                            RailLayout g = dir == RailLayout.LEFT ? m : r;
                            float[] h = RailPlace.rect(g, 0, dir, sx, sy);
                            check(h[0] >= -1e-2 && h[0] + h[2] <= area[0] + 1e-2, "the row's head is whole: " + java.util.Arrays.toString(h));
                            eq(dir, RailPlace.grow(r, h[0] + g.signOffset(dir), sy, area[0], area[1]));
                            near(sx, h[0] + g.signOffset(dir), 1e-3, "the sign is on the anchor in the row");
                        }
                    }
                }
            }
        }
        // Row 3: room after exactly the list's length fits (the answer for the float place where the two are equal, and one pixel either way)
        int exact = 0;
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                RailLayout l = up(density, scale);
                for (float areaH = 1500; areaH <= 3500; areaH += 125) {
                    float sy = areaH - l.headLen() + l.signOffset(RailLayout.DOWN) - l.listLen();
                    for (int i = 0; i < 400; i++) {
                        float room = areaH - (sy - l.signOffset(RailLayout.DOWN) + l.headLen());
                        if (room == l.listLen()) {
                            exact++;
                            eq(RailLayout.DOWN, RailPlace.grow(l, 800, sy, 3200, areaH));
                            break;
                        }
                        sy = room > l.listLen() ? Math.nextUp(sy) : Math.nextAfter(sy, -1e9);
                    }
                }
            }
        }
        check(exact > 0, "some place has exactly the room: " + exact);
        // Rows 7, 15, 16: one decision function, asked only when settled and on every frame; a swapped area is just another area
        String placer = src("RailPlacer");
        eq(0, count(placer, "RailPlace.grow("));
        eq(0, count(src("DriveService"), "RailPlace.grow("));
        // Row 9 as S179 changes it: the answer is the decision function's, settled; while a finger drags the live rule is asked (arrowLiveSide)
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                RailLayout u = up(density, scale);
                RailLayout r = row(density, scale);
                for (int[] area : new int[][] {CAR, SMALL}) {
                    for (float fx : new float[] {0.05f, 0.5f, 0.95f}) {
                        for (float fy : new float[] {0.05f, 0.5f, 0.95f}) {
                            float sx = area[0] * fx;
                            float sy = area[1] * fy;
                            int[] d = RailPlace.decision(u, r, sx, sy, area[0], area[1], RailPlace.gap(density));
                            eq(RailPlace.grow(u, sx, sy, area[0], area[1]), d[0]);
                            eq(RailPlace.grow(r, sx, sy, area[0], area[1]), d[1]);
                            eq(RailPlace.arcSide(u, sx, sy, area[0], area[1], RailPlace.gap(density)), d[2]);
                            eq(RailPlace.arcSide(r, sx, sy, area[0], area[1], RailPlace.gap(density)), d[3]);
                        }
                    }
                }
            }
        }
        // the placer asks on every frame, settled or dragging, and applies the answer before the frame (a JVM cannot run the placer: source pin)
        String follow = between(placer, "void follow()", "private void place(");
        eq(0, count(placer, "RailPlace.decision("));
        eq(0, count(placer, "RailPlace.decisionLive("));
        eq(1, count(placer, "view.settleGrows("));
        check(follow.contains("\n        view.settleGrows(dragging, snapGrows, ") && follow.indexOf("view.settleGrows(") < follow.indexOf("view.frame("), "applied, live or settled, at the top level of the frame, before it");
    }

    static void turnSide() throws Exception {
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (int[] area : new int[][] {CAR, SWAPPED}) {
                    RailLayout l = up(density, scale);
                    RailLayout r = row(density, scale);
                    float mid = area[1] / 2f;
                    // Rows 6, 21, 22: upright, the arc passes on the screen-inner side; the middle goes right (O4)
                    eq(1, RailPlace.arcSide(l, l.signCx[0], mid, area[0], area[1], RailPlace.gap(density)));
                    eq(-1, RailPlace.arcSide(l, area[0] - l.signCx[0], mid, area[0], area[1], RailPlace.gap(density)));
                    eq(1, RailPlace.arcSide(l, l.signCx[0] + 0.1f * (area[0] - l.width), mid, area[0], area[1], RailPlace.gap(density)));
                    eq(-1, RailPlace.arcSide(l, l.signCx[0] + 0.9f * (area[0] - l.width), mid, area[0], area[1], RailPlace.gap(density)));
                    eq(1, RailPlace.arcSide(l, area[0] / 2f, mid, area[0], area[1], RailPlace.gap(density)));
                    eq(1, RailPlace.arcSide(l, area[0] / 2f - 1, mid, area[0], area[1], RailPlace.gap(density)));
                    eq(-1, RailPlace.arcSide(l, area[0] / 2f + 1, mid, area[0], area[1], RailPlace.gap(density)));
                    // a row at the top passes below the sign, at the bottom above it, in the middle below
                    float rx = area[0] / 2f;
                    eq(1, RailPlace.arcSide(r, rx, r.signCy[0], area[0], area[1], RailPlace.gap(density)));
                    eq(-1, RailPlace.arcSide(r, rx, area[1] - r.signCy[0], area[0], area[1], RailPlace.gap(density)));
                    eq(1, RailPlace.arcSide(r, rx, mid, area[0], area[1], RailPlace.gap(density)));
                    eq(-1, RailPlace.arcSide(r, rx, mid + 1, area[0], area[1], RailPlace.gap(density)));
                }
                // Row 24: an area only as wide as the rail: no room for the half circle, so no motion and never off the screen
                RailLayout l = up(density, scale);
                int narrow = Math.round(l.width);
                eq(0, RailPlace.arcSide(l, narrow / 2f, 600, narrow, 1600, RailPlace.gap(density)));
                // flush left, the half circle needs the sign's centre plus the radius and half the toggle: one pixel short, none; enough, right
                float want = l.signCx[0] + l.toggleRadius() + l.chevronH / 2;
                int need = (int) Math.ceil(want);
                eq(0, RailPlace.arcSide(l, l.signCx[0], 600, (int) Math.floor(want) - 1, 1600, RailPlace.gap(density)));
                eq(1, RailPlace.arcSide(l, l.signCx[0], 600, need, 1600, RailPlace.gap(density)));
            }
        }
        // The toggle is never cut (S176d): the motion works from where the toggle's whole half circle is on the screen, and not above or
        // below that, however much empty room the rail leaves there (refuter 249 must-fix 3)
        RailLayout l = up(1.5f, 1f);
        float whole = l.toggleRadius() + l.chevronH / 2;
        eq(1, RailPlace.arcSide(l, 800, whole, CAR[0], CAR[1], GAP));
        eq(0, RailPlace.arcSide(l, 800, whole - 2, CAR[0], CAR[1], GAP));
        eq(1, RailPlace.arcSide(l, 800, CAR[1] - whole, CAR[0], CAR[1], GAP));
        eq(0, RailPlace.arcSide(l, 800, CAR[1] - whole + 2, CAR[0], CAR[1], GAP));
        // with the head flush at the top the toggle's whole circle is on the screen now that the arrow sits close to the sign (S179: it was 0 with the arrow a row away)
        eq(1, RailPlace.arcSide(l, 800, l.signCy[0], CAR[0], CAR[1], GAP));
        check(l.signCy[0] >= whole, "so the sign's own head top is past the line");
        eq(0, RailPlace.arcSide(l, 800, RailPlace.topLimit(l, GAP), CAR[0], CAR[1], GAP));
    }

    static void turnPath() throws Exception {
        // Rows 20, 25, 28, 29: the toggle goes round the sign on a half circle of one radius, the arrow points away from the sign and
        // turns continuously through 180 degrees the way the toggle goes, and the ends are the resting states
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (boolean isRow : new boolean[] {false, true}) {
                    RailLayout l = isRow ? row(density, scale) : up(density, scale);
                    int after = isRow ? RailLayout.RIGHT : RailLayout.DOWN;
                    int before = isRow ? RailLayout.LEFT : RailLayout.UP;
                    float r = l.toggleRadius();
                    near(SignRenderer.diameterOf(l.signBox[0]) * Theme.RING_OUTER + (Theme.RAIL_ARROW_GAP_DP + (Theme.RAIL_CHEVRON_H_DP + Theme.RAIL_CHEVRON_STROKE_DP) / 2f) * density * scale, r, 1e-3,
                            "the radius is the resting ring, the gap and half the arrow's ink");
                    // the resting toggles are at the two ends of the half circle
                    near(r, l.toggleOffset(after) - l.signOffset(after), 1e-3, "after the sign, at rest");
                    near(-r, l.toggleOffset(before) - l.signOffset(before), 1e-3, "before the sign, at rest");
                    for (int side : new int[] {1, -1}) {
                        float[] start = l.arcAt(0, side);
                        float[] end = l.arcAt(1, side);
                        near(r, start[0], 1e-3, "starts after the sign");
                        near(0, start[1], 1e-3, "on the axis");
                        near(-r, end[0], 1e-3, "ends before it");
                        near(0, end[1], 1e-3, "on the axis");
                        float prevAngle = RailLayout.arcAngle(isRow, 0, side);
                        float total = 0;
                        for (int step = 1; step <= 60; step++) {
                            float u = step / 60f;
                            float[] v = l.arcAt(u, side);
                            near(r, Math.hypot(v[0], v[1]), 1, "on the circle at " + u);
                            check(v[1] * side >= -1e-3, "on the one side at " + u);
                            float angle = RailLayout.arcAngle(isRow, u, side);
                            float d = angle - prevAngle;
                            // continuous, one way only: the sense is the way round the sign
                            float sense = isRow ? side : -side;
                            check(d * sense > 0 && Math.abs(d) <= 3.0001f, "the arrow turns smoothly the toggle's way: " + d);
                            total += d;
                            prevAngle = angle;
                            // the tip of the V points away from the sign: along the offset from the sign's centre
                            double rad = Math.toRadians(angle);
                            double tipX = -Math.sin(rad);
                            double tipY = Math.cos(rad);
                            double offX = isRow ? v[0] : v[1];
                            double offY = isRow ? v[1] : v[0];
                            near(1, (tipX * offX + tipY * offY) / r, 1e-3, "the arrow points away from the sign at " + u);
                        }
                        near(180 * (isRow ? side : -side), total, 1e-3, "half a turn in all");
                        // the ends are the resting arrows, half a turn apart
                        eq(0f, (((RailLayout.arcAngle(isRow, 0, side) - RailLayout.chevronAngle(0, after)) % 360) + 360) % 360);
                        eq(0f, (((RailLayout.arcAngle(isRow, 1, side) - RailLayout.chevronAngle(0, before)) % 360) + 360) % 360);
                    }
                }
            }
        }
        near(0, RailLayout.chevronAngle(0, RailLayout.DOWN), 1e-3, "collapsed down 0");
        near(180, RailLayout.chevronAngle(0, RailLayout.UP), 1e-3, "collapsed up 180");
        near(-90, RailLayout.chevronAngle(0, RailLayout.RIGHT), 1e-3, "collapsed right -90");
        near(90, RailLayout.chevronAngle(0, RailLayout.LEFT), 1e-3, "collapsed left 90");
        for (int grow : new int[] {RailLayout.DOWN, RailLayout.UP, RailLayout.RIGHT, RailLayout.LEFT}) {
            near(RailLayout.chevronAngle(0, grow) + 180, RailLayout.chevronAngle(1, grow), 1e-3, "expanded is half a turn on");
        }
    }

    static void turnWindow() throws Exception {
        // Rows 23, 38, 39, 40, 41: one rectangle for the whole motion that holds both heads, the sign's reach and the toggle's 56 dp box
        // at every point of the circle, on the screen; and the settled rectangle after it
        int[][] areas = {CAR, SMALL, SWAPPED};
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (int[] area : areas) {
                    for (boolean isRow : new boolean[] {false, true}) {
                        RailLayout l = isRow ? row(density, scale) : up(density, scale);
                        float[] head = RailPlace.headSize(l);
                        if (head[1] + 20 > area[1] || head[0] + 20 > area[0]) {
                            continue;
                        }
                        for (float fx : new float[] {0f, 0.1f, 0.5f, 0.9f, 1f}) {
                            for (float fy : new float[] {0f, 0.1f, 0.5f, 0.9f, 1f}) {
                                float sx = Math.round(fx * (area[0] - head[0])) + l.signCx[0];
                                float sy = Math.round(fy * (area[1] - head[1])) + l.signCy[0];
                                int side = RailPlace.arcSide(l, sx, sy, area[0], area[1], RailPlace.gap(density));
                                if (side == 0) {
                                    continue;
                                }
                                float[] w = RailPlace.arcRect(l, sx, sy, side);
                                check(Math.round(w[0]) >= 0 && Math.round(w[1]) >= -Math.round(RailPlace.roomTop(l, RailPlace.gap(density))) && Math.round(w[0] + w[2]) <= area[0]
                                        && Math.round(w[1] + w[3]) <= area[1] + Math.round(RailPlace.roomBottom(l, RailPlace.gap(density))), "the window is on the screen but for the room the rail leaves empty");
                                int after = isRow ? RailLayout.RIGHT : RailLayout.DOWN;
                                int before = isRow ? RailLayout.LEFT : RailLayout.UP;
                                for (int dir : new int[] {after, before}) {
                                    float[] s = RailPlace.rect(l, 0, dir, sx, sy);
                                    check(w[0] <= s[0] + 1e-3 && w[1] <= s[1] + 1e-3 && w[0] + w[2] >= s[0] + s[2] - 1e-3 && w[1] + w[3] >= s[1] + s[3] - 1e-3,
                                            "holds the settled head " + dir);
                                }
                                // the sign's whole reach
                                float reach = l.signReach[0];
                                check(w[0] <= sx - reach + 1e-3 && w[1] <= sy - reach + 1e-3 && w[0] + w[2] >= sx + reach - 1e-3 && w[1] + w[3] >= sy + reach - 1e-3, "holds the sign's reach");
                                // the toggle's box at every point, and its halo
                                float half = l.chevronH / 2;
                                for (int step = 0; step <= 60; step++) {
                                    float[] v = l.arcAt(step / 60f, side);
                                    float cx = sx + (isRow ? v[0] : v[1]);
                                    float cy = sy + (isRow ? v[1] : v[0]);
                                    check(w[0] <= cx - half + 1e-3 && w[1] <= cy - half + 1e-3 && w[0] + w[2] >= cx + half - 1e-3 && w[1] + w[3] >= cy + half - 1e-3,
                                            "holds the toggle's 56 dp box at " + step);
                                }
                                // one rectangle: it does not depend on how far round the toggle is, so no frame moves the window (row 40)
                                float[] again = RailPlace.arcRect(l, sx, sy, side);
                                eq(java.util.Arrays.toString(w), java.util.Arrays.toString(again));
                            }
                        }
                    }
                }
            }
        }
        // after the arc the window is the settled rectangle again; the sign is on its pixel in both (row 39)
        RailLayout l = up(1.5f, 1f);
        for (int dir : new int[] {RailLayout.DOWN, RailLayout.UP}) {
            float[] s = RailPlace.rect(l, 0, dir, 700, 800);
            near(700, s[0] + l.signCx[0], 1e-3, "x");
            near(800, s[1] + l.signOffset(dir), 1e-3, "y");
            near(l.width, s[2], 1e-3, "no strip left after the arc");
            near(l.collapsedHeight(), s[3], 1e-3, "as high as the head");
        }
        // Row 43 through behaviour: with a toggle on its way, the settled window is the settled rectangle and the live one is the arc's
        Clock cl = new Clock();
        for (float scale : SIZES) {
            RailLayout ul = up(1.5f, scale);
            RailLayout rl = row(1.5f, scale);
            RailTurn upTurn = new RailTurn(cl, RailLayout.DOWN, RailLayout.UP);
            RailTurn rowTurn = new RailTurn(cl, RailLayout.RIGHT, RailLayout.LEFT);
            float[] quiet = RailPlace.bounds(0, 0, ul, upTurn, rl, rowTurn, 700, 800, true);
            eq(java.util.Arrays.toString(RailPlace.rect(ul, 0, RailLayout.DOWN, 700, 800)), java.util.Arrays.toString(quiet));
            check(upTurn.set(RailLayout.UP, 1) && upTurn.active(), "the toggle is on its way");
            float[] live = RailPlace.bounds(0, 0, ul, upTurn, rl, rowTurn, 700, 800, true);
            float[] settled = RailPlace.bounds(0, 0, ul, upTurn, rl, rowTurn, 700, 800, false);
            eq(java.util.Arrays.toString(RailPlace.arcRect(ul, 700, 800, 1)), java.util.Arrays.toString(live));
            eq(java.util.Arrays.toString(RailPlace.rect(ul, 0, upTurn.dir(), 700, 800)), java.util.Arrays.toString(settled));
            check(live[2] > settled[2] + 1, "the live window is wider than the settled one: the quick button must not follow it");
        }
        String view = src("RailView");
        check(view.contains("RailPlace.bounds(style.progress(), motion.progress(), layout, turns.up, shownRow(), turns.row, sx, sy, moving)"), "the view's window is the pure bounds");
        check(between(view, "int[] settledFrame()", "/** Asks for a new layout").contains("bounds(anchorX, anchorY, false)"), "the settled frame is the settled bounds");
        String settledPlace = between(src("RailPlacer"), "void follow()", "private void place(");
        check(settledPlace.contains("int[] settled = view.settledFrame();") && settledPlace.contains("rect[i] = settled[i];"), "the quick button keeps clear of the settled place (row 43)");
    }

    static void turnMotion() throws Exception {
        Clock clock = new Clock();
        RailTurn t = new RailTurn(clock, RailLayout.DOWN, RailLayout.UP);
        eq(RailLayout.DOWN, t.dir());
        check(!t.active(), "idle");
        // Row 17: the same direction again is nothing
        check(!t.set(RailLayout.DOWN, 1) && !t.active(), "the same again");
        // Rows 25, 26, 27: it runs over its own Theme timing through Anim, eases, never overshoots, and each frame moves no more than the slide's
        eq((long) Theme.RAIL_TURN_MS, Theme.Timing.RAIL_TURN.ms);
        check(Theme.RAIL_TURN_MS > 0 && Theme.RAIL_TURN_MS <= 1000, "an arc takes under a second");
        check(t.set(RailLayout.UP, 1) && t.active(), "a change starts it");
        eq(RailLayout.UP, t.dir());
        eq(RailLayout.DOWN, t.layoutDir());
        float prev = 0;
        float biggest = 0;
        for (long ms = 0; ms <= Theme.RAIL_TURN_MS + 32; ms += 16) {
            clock.t = 1000 + ms;
            float u = t.u();
            check(u >= prev && u >= 0 && u <= 1, "one way, inside 0 to 1: " + u);
            biggest = Math.max(biggest, u - prev);
            prev = u;
        }
        eq(1f, t.u());
        check(!t.active(), "at its end it needs no frame");
        eq(RailLayout.UP, t.layoutDir());
        Clock ref = new Clock();
        Anim.Slide slide = new Anim.Slide(ref);
        slide.set(true);
        float last = 0;
        float refBiggest = 0;
        for (long ms = 0; ms <= Theme.RAIL_SLIDE_MS + 32; ms += 16) {
            ref.t = 1000 + ms;
            refBiggest = Math.max(refBiggest, slide.progress() - last);
            last = slide.progress();
        }
        check(biggest > 0 && biggest <= refBiggest + 1e-6f, "no frame moves more than the reference curve's largest step: " + biggest + " vs " + refBiggest);
        // Row 32: the other way mid-arc turns back from where it is, on the side it began on, over the time left
        clock.t = 10000;
        check(t.set(RailLayout.DOWN, -1) && t.side() == -1, "this arc is on the left");
        clock.t += 100;
        float mid = t.u();
        check(mid < 1 && mid > 0, "part way");
        check(t.set(RailLayout.UP, 1), "turned back");
        eq(-1, t.side());
        near(mid, t.u(), 1e-6, "no jump");
        clock.t += 1;
        check(t.u() >= mid - 1e-6f, "goes back the way it came");
        clock.t += (long) Math.ceil(Theme.RAIL_TURN_MS * (1 - mid)) + 2;
        eq(1f, t.u());
        // Row 33: the same decision mid-arc restarts nothing
        clock.t = 20000;
        t.set(RailLayout.DOWN, 1);
        clock.t += 100;
        float p1 = t.u();
        check(!t.set(RailLayout.DOWN, -1), "no restart");
        near(p1, t.u(), 1e-6, "the same progress");
        eq(1, t.side());
        // Row 34: a second decision with the other side does not move the arc across the sign
        t.set(RailLayout.UP, -1);
        eq(1, t.side());
        // no room: it goes at once
        clock.t = 30000;
        t.finish();
        check(!t.set(RailLayout.DOWN, 0) && !t.active() && t.dir() == RailLayout.DOWN, "no room: snapped, no motion");
        t.snap(RailLayout.UP);
        check(!t.active() && t.u() == 1f, "snap");
        t.set(RailLayout.DOWN, 1);
        t.finish();
        check(!t.active() && t.u() == 0f && t.dir() == RailLayout.DOWN, "finish puts it at its end");
        String anim = src("Anim");
        check(anim.contains("Slide(Clock clock, Theme.Timing span)"), "the turn runs through Anim");
        check(src("RailTurn").contains("new Anim.Slide(clock, Theme.Timing.RAIL_TURN)"), "over its own timing");
    }

    /** A rail's turns on one clock: the list, the style and the turns, driven as DriveService drives them. */
    private static final class Rail {
        final Clock clock = new Clock();
        final RailMotion motion = new RailMotion(clock);
        final Anim.Slide style = new Anim.Slide(clock);
        final RailTurns turns = new RailTurns(clock, motion, style);

        /** One frame: the owner decides again, as follow() does every frame. */
        void frame(int up, int row) {
            turns.decide(up, row, 1, 1);
        }

        void run(long ms, int up, int row) {
            for (long t = 0; t < ms; t += 16) {
                clock.t += 16;
                frame(up, row);
            }
        }
    }

    static void turnSequence() throws Exception {
        // Rows 9-13, 17, 30, 31, 36, 42: O5 closes the list, turns, and opens it again; the stored state never changes
        Rail r = new Rail();
        r.turns.start(true);
        eq(1f, r.motion.progress());
        r.frame(RailLayout.DOWN, RailLayout.RIGHT);
        check(!r.turns.moving(), "nothing changed: no frames");
        for (int i = 0; i < 100; i++) {
            r.frame(RailLayout.DOWN, RailLayout.RIGHT);
        }
        eq(1f, r.motion.progress());
        check(!r.turns.up.active() && !r.motion.moving(), "an unchanged tick starts no motion (row 17)");
        // the place changes the direction with the list open: it closes first
        r.frame(RailLayout.UP, RailLayout.RIGHT);
        check(r.turns.turning() && r.turns.moving(), "frames are running");
        eq(RailLayout.DOWN, r.turns.up.dir());
        check(!r.turns.up.active() && !r.motion.target(), "the list is closing, the toggle has not moved");
        boolean sawTurnWithListOpen = false;
        boolean closedFirst = false;
        boolean reopened = false;
        for (int i = 0; i < 200; i++) {
            r.clock.t += 16;
            r.frame(RailLayout.UP, RailLayout.RIGHT);
            if (r.turns.up.active() && r.motion.progress() > 0) {
                sawTurnWithListOpen = true;
            }
            if (r.turns.up.active() && r.motion.progress() == 0) {
                closedFirst = true;
            }
            if (!r.turns.up.active() && r.turns.up.dir() == RailLayout.UP && r.motion.target()) {
                reopened = true;
            }
        }
        check(closedFirst && !sawTurnWithListOpen, "the toggle turns only with the list closed (O5, row 30)");
        check(reopened, "and the list opens again on the new side");
        eq(1f, r.motion.progress());
        check(!r.turns.moving(), "then no frame is needed (row 42)");
        for (int i = 0; i < 70; i++) {
            r.clock.t += 16;
            r.frame(RailLayout.UP, RailLayout.RIGHT);
            check(!r.turns.moving(), "no callback in the second after the arc: " + i);
        }
        // collapsed: the arc runs at once, and the list stays closed
        Rail c = new Rail();
        c.turns.start(false);
        c.frame(RailLayout.UP, RailLayout.RIGHT);
        check(c.turns.up.active() && c.turns.moving(), "collapsed: it starts at once");
        // row 31: a tap to expand during the arc only sets the stored state; the toggle's place still comes from the arc and the list waits
        check(c.turns.toggle(), "the stored state is now open");
        eq(0f, c.motion.progress());
        check(!c.motion.target(), "the list waits for the arc");
        c.run(Theme.RAIL_TURN_MS + 100, RailLayout.UP, RailLayout.RIGHT);
        check(c.motion.target() && !c.turns.turning(), "then it opens");
        // row 32 at the owner's level: the opposite decision mid-arc turns back along the same side
        Rail b = new Rail();
        b.turns.start(false);
        b.turns.decide(RailLayout.UP, RailLayout.RIGHT, 1, 1);
        b.clock.t += 120;
        float mid = b.turns.up.u();
        b.turns.decide(RailLayout.DOWN, RailLayout.RIGHT, -1, 1);
        eq(1, b.turns.up.side());
        near(mid, b.turns.up.u(), 1e-6, "no jump");
        b.run(Theme.RAIL_TURN_MS, RailLayout.DOWN, RailLayout.RIGHT);
        eq(RailLayout.DOWN, b.turns.up.dir());
        check(!b.turns.moving(), "back where it was");
        // O1: a reveal or a restore snaps; no arc, no frames (rows 13, 14)
        Rail s = new Rail();
        s.turns.start(true);
        s.turns.snap(RailLayout.UP, RailLayout.LEFT);
        check(!s.turns.moving() && s.turns.up.dir() == RailLayout.UP && s.turns.row.dir() == RailLayout.LEFT, "snapped");
        eq(1f, s.motion.progress());
        // row 36: hidden mid-arc, it ends at once with no frames
        Rail h = new Rail();
        h.turns.start(false);
        h.frame(RailLayout.UP, RailLayout.RIGHT);
        check(h.turns.up.active(), "on its way");
        h.motion.hide(true);
        h.turns.hide(true);
        check(!h.turns.up.active() && !h.turns.moving() && h.turns.up.dir() == RailLayout.UP, "hidden: at its end, no frame");
        // while hidden a new decision is taken at once (O4)
        h.frame(RailLayout.DOWN, RailLayout.RIGHT);
        check(h.turns.up.dir() == RailLayout.DOWN && !h.turns.moving(), "no motion for a tab");
        // O9: a long-press mid-arc ends it where it was going
        Rail p = new Rail();
        p.turns.start(false);
        p.frame(RailLayout.UP, RailLayout.RIGHT);
        p.clock.t += 50;
        p.turns.finish();
        check(!p.turns.up.active() && p.turns.up.dir() == RailLayout.UP && !p.turns.moving(), "snapped to the end");
        // O7, row 8: a style that is not showing takes its direction at once; the one showing turns
        Rail st = new Rail();
        st.turns.start(false);
        st.style.snap(true);
        st.frame(RailLayout.UP, RailLayout.LEFT);
        check(st.turns.up.dir() == RailLayout.UP && !st.turns.up.active(), "the hidden upright style snaps");
        check(st.turns.row.active() && st.turns.row.dir() == RailLayout.LEFT, "the showing row turns");
        // O7, must-fix 1: one drop changes the style and the direction; the arc waits for the style's crossfade, so the two never run together
        for (boolean toRow : new boolean[] {true, false}) {
            Rail x = new Rail();
            x.turns.start(false);
            x.style.snap(!toRow);
            int firstUp = toRow ? RailLayout.DOWN : RailLayout.UP;
            int firstRow = toRow ? RailLayout.RIGHT : RailLayout.LEFT;
            x.turns.snap(firstUp, firstRow);
            x.style.set(toRow);
            x.clock.t += 1;
            // one millisecond after the style was set, the owner has decided the other direction in both styles
            x.frame(toRow ? RailLayout.UP : RailLayout.DOWN, toRow ? RailLayout.LEFT : RailLayout.RIGHT);
            check(x.style.progress() > 0 && x.style.progress() < 1, "the style is mid-crossfade");
            check(!x.turns.up.active() && !x.turns.row.active(), "no arc while the style crossfades");
            check(x.turns.turning() && x.turns.moving(), "the turn is waiting and frames run");
            boolean arced = false;
            for (int i = 0; i < 200; i++) {
                x.clock.t += 16;
                x.frame(toRow ? RailLayout.UP : RailLayout.DOWN, toRow ? RailLayout.LEFT : RailLayout.RIGHT);
                boolean midFade = x.style.progress() > 0 && x.style.progress() < 1;
                check(!(midFade && (x.turns.up.active() || x.turns.row.active())), "never an arc and a crossfade together: " + i);
                RailTurn shown = toRow ? x.turns.row : x.turns.up;
                arced |= shown.active();
            }
            check(arced, "the arc runs after the crossfade");
            check(!x.turns.moving() && x.turns.row.dir() == (toRow ? RailLayout.LEFT : RailLayout.RIGHT) && x.turns.up.dir() == (toRow ? RailLayout.UP : RailLayout.DOWN), "both end where the owner decided");
        }
        // row 46: while the arc runs (or waits for the list) the toggle is not a target; after it, the new place is
        RailLayout tl = RailLayout.of(1f, 1f, true, true, Options.OSM);
        Rail t = new Rail();
        t.turns.start(false);
        t.frame(RailLayout.UP, RailLayout.RIGHT);
        eq(RailLayout.NONE, RailPlace.touch(t.turns.turning(), tl, tl.toggleAcross(), tl.toggleAlong(0, RailLayout.DOWN), 0, RailLayout.DOWN));
        t.run(Theme.RAIL_TURN_MS + 100, RailLayout.UP, RailLayout.RIGHT);
        eq(RailLayout.CHEVRON, RailPlace.touch(t.turns.turning(), tl, tl.toggleAcross(), tl.toggleAlong(0, RailLayout.UP), 0, RailLayout.UP));
        String viewSrc = src("RailView");
        check(between(viewSrc, "boolean turning() {", "}").contains("return turns.turning();"), "the view's flag is the turns' (a JVM cannot run the view: source pin)");
        // while the style turns (both drawn), neither takes a frame-less jump: each draws its own toggle, the view draws each with its own turn
        String view = src("RailView");
        check(view.contains("drawStyle(c, layout, turns.up, 1 - s);") && view.contains("drawStyle(c, shownRow(), turns.row, s);"), "each style draws its own toggle");
        // Row 57: colours change with no restart of a turn
        check(!between(view, "void restyle()", "/** Hidden: the view").contains("turns"), "a day or night change leaves the turn alone");
        // Row 37: a drive that stops leaves no callback: the view's release drops the touch and the frames stop with the service
        check(src("DriveService").contains("frames.stop();"), "the frame loop stops with the drive");
    }

    static void turnTouch() throws Exception {
        // Rows 45, 46, 47, 49: after the arc the toggle's new place hits and the old one does not; nothing is hit during the arc
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (boolean isRow : new boolean[] {false, true}) {
                    RailLayout l = isRow ? row(density, scale) : up(density, scale);
                    int after = isRow ? RailLayout.RIGHT : RailLayout.DOWN;
                    int before = isRow ? RailLayout.LEFT : RailLayout.UP;
                    float min = Theme.TOUCH_MIN_DP * density;
                    for (int dir : new int[] {after, before}) {
                        int other = dir == after ? before : after;
                        // the toggle's centre in the window, and its whole 56 x 56 dp box
                        float tAlong = l.toggleAlong(0, dir);
                        for (float dx : new float[] {-0.49f, 0f, 0.49f}) {
                            for (float dy : new float[] {-0.49f, 0f, 0.49f}) {
                                float along = tAlong + dx * l.chevronH;
                                float across = l.toggleAcross() + dy * Math.min(l.width, min);
                                eq(RailLayout.CHEVRON, isRow ? l.hit(along, across, 0, dir) : l.hit(across, along, 0, dir));
                            }
                        }
                        check(l.chevronH >= min - 1e-3, "at least 56 dp along");
                        // the other direction's toggle place, seen from this head, is on the sign or past the head: not a hit
                        float old = l.signOffset(dir) + (other == after ? 1 : -1) * l.toggleRadius();
                        eq(RailLayout.NONE, isRow ? l.hit(old, l.toggleAcross(), 0, dir) : l.hit(l.toggleAcross(), old, 0, dir));
                        // and nothing at all while it moves
                        eq(RailLayout.NONE, RailPlace.touch(true, l, isRow ? tAlong : l.toggleAcross(), isRow ? l.toggleAcross() : tAlong, 0, dir));
                    }
                }
            }
        }
        String view = src("RailView");
        check(view.contains("RailPlace.touch(style.active() || turning(),"), "ignored while the style or the toggle moves (O8)");
        check(between(src("RailPlacer"), "public void dragStart(", "public void dragMove(").contains("view.finishTurn();"), "a long-press ends the turn first (O9)");
    }

    static void turnStored() throws Exception {
        // Rows 14, 51, 53, 54: the stored place is the sign's centre whichever side the toggle is on; expand and collapse move neither;
        // along the rail the order is sign, toggle, list down and right, list, toggle, sign up and left
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (boolean isRow : new boolean[] {false, true}) {
                    RailLayout l = isRow ? row(density, scale) : up(density, scale);
                    int after = isRow ? RailLayout.RIGHT : RailLayout.DOWN;
                    int before = isRow ? RailLayout.LEFT : RailLayout.UP;
                    RailLayout m = isRow ? rowMirror(density, scale) : l;
                    float[] s = RailPlace.anchor(l, 3210, 6789, 3200, 1600, RailPlace.gap(density));
                    for (int dir : new int[] {after, before}) {
                        RailLayout g = dir == RailLayout.LEFT ? m : l;
                        float signAt = Float.NaN;
                        float toggleAt = Float.NaN;
                        for (int step = 0; step <= 20; step++) {
                            float p = step / 20f;
                            float[] w = RailPlace.rect(g, p, dir, s[0], s[1]);
                            float origin = isRow ? w[0] : w[1];
                            float sign = origin + g.headOffset(p, dir) + g.signOffset(dir);
                            float toggle = origin + g.toggleAlong(p, dir);
                            if (step == 0) {
                                signAt = sign;
                                toggleAt = toggle;
                            }
                            near(signAt, sign, 1.0, "the sign does not move");
                            near(toggleAt, toggle, 1.0, "the toggle does not move");
                            near(isRow ? s[0] : s[1], sign, 1e-3, "the sign is on the stored anchor");
                            // the order along the rail
                            if (dir == after) {
                                check(sign < toggle, "sign, then toggle");
                                if (!isRow) {
                                    check(toggle + g.chevronH / 2 <= origin + g.headLen() + 1e-3, "and the list after");
                                }
                            } else {
                                check(toggle < sign, "toggle, then sign");
                                check(toggle - g.chevronH / 2 >= origin + g.headOffset(p, dir) - 1e-3, "and the list before");
                            }
                        }
                    }
                    // the stored shares give the same anchor for either direction: nothing is written by a turn (O11)
                    float[] again = RailPlace.anchor(l, 3210, 6789, 3200, 1600, RailPlace.gap(density));
                    near(s[0], again[0], 0, "anchor x");
                    near(s[1], again[1], 0, "anchor y");
                }
                RailLayout l = up(density, scale);
                check(l.chevronH + l.signReach[0] >= l.signCy[0] - l.band, "the head with the toggle before the sign is no taller than the one after it");
            }
        }
        String placer = src("RailPlacer");
        eq(2, count(placer, "prefs.setSpot("));
        check(!between(placer, "void follow()", "private void place(").contains("prefs.set"), "following writes nothing: a turn never stores");
        check(placer.contains("snapGrows |= !putUp || back;"), "a first put-up and a reveal take the direction at once (O1, rows 13, 14)");
        check(between(placer, "void apply(Options o)", "void follow()").contains("snapGrows = true;"), "so does a rail turned upright (O3)");
    }

    static void turnRules() throws Exception {
        // Rows 26, 59, 60: tokens, and no animation outside Anim in the new classes
        for (String f : new String[] {"RailTurn", "RailTurns"}) {
            String text = src(f);
            check(!text.contains("ObjectAnimator") && !text.contains("ValueAnimator") && !text.contains("postDelayed") && !text.contains("Handler(") && !text.contains("setRotation"),
                    f + " animates through Anim");
            check(!text.contains("android."), f + " is plain Java");
            check(!text.contains("heightPixels") && !text.contains("scaledDensity") && !text.contains("fontScale"), f + " ignores the font scale and the display's pixels");
        }
        check(!src("RailView").contains("setRotation") && !src("RailView").contains("postDelayed"), "no other animation in the view");
        near(Theme.RAIL_SLIDE_MS, Theme.RAIL_TURN_MS, 0, "no value was decided, so the arc takes the slide's time");
    }

    /* ---------------------------------------------------------------- S147, S148 */

    static void themeTokens() throws Exception {
        for (boolean night : new boolean[] {false, true}) {
            for (int pct : new int[] {0, 55, 100}) {
                Theme.apply(night, pct);
                String at = " night=" + night + " opacity=" + pct;
                eq(Theme.surface & 0xFFFFFF, Theme.railBg & 0xFFFFFF);
                eq(255 * pct / 100, Theme.railBg >>> 24);
                eq(Theme.pageInk, Theme.railInk);
                eq(Theme.pageMuted, Theme.railMuted);
                eq(Theme.pageInk, Theme.chevronInk);
                eq(Theme.surface, Theme.chevronHalo);
                check(contrast(Theme.chevronInk, Theme.chevronHalo) >= 3, "chevron 3:1" + at);
            }
        }
        Theme.apply(false);
        String button = src("QuickButton");
        String view = src("RailView");
        for (String s : new String[] {button, view}) {
            check(!s.contains("0xFF") && !s.contains("Color."), "no colour literal outside Theme");
        }
        // quick-hub Q13 (replaces the Q4 pin): the button is the rail's own Quick tile, drawn by the rail's routine, not the control edge
        check(!button.contains("buttons.list(") && button.contains("buttons.quickCircle("), "the button is the circular quick button");
        check(!button.contains("Theme.control") && !button.contains("Theme.raised") && !button.contains("Theme.surface"), "the button uses no page colour of its own");
        check(between(src("RailButtons"), "void list(", "void tile(").contains("Theme.line"), "its edge is the list's border");
        String theme = src("Theme");
        for (String name : new String[] {"railBg = ", "chevronInk = ", "chevronHalo = ", "railInk = ", "railMuted = "}) {
            String line = between(theme, "        " + name, ";\n");
            check(!line.contains("0x") || line.contains("0x00FFFFFF"), "no literal colour in " + name);
        }
    }

    static void turnPose() throws Exception {
        // Rows 21 and 28, through the pose the view draws: the arrow's angle mid-arc is the arc's, and the toggle is drawn on the arc's side
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (boolean isRow : new boolean[] {false, true}) {
                    RailLayout l = isRow ? row(density, scale) : up(density, scale);
                    int after = isRow ? RailLayout.RIGHT : RailLayout.DOWN;
                    for (int side : new int[] {1, -1}) {
                        float[] begin = l.togglePose(0, after, true, 0, side);
                        near(l.toggleAlong(0, after), begin[0], 1e-3, "the arc starts at the toggle's resting place after the sign");
                        near(RailLayout.chevronAngle(0, after), begin[2], 1e-3, "with its resting arrow");
                        for (float u : new float[] {0.25f, 0.5f, 0.75f}) {
                            float[] pose = l.togglePose(0, after, true, u, side);
                            float[] rest = l.togglePose(0, after, false, u, side);
                            near(RailLayout.arcAngle(isRow, u, side) + RailLayout.chevronAngle(0), pose[2], 1e-3, "the arrow is the arc's mid-arc");
                            check(Math.abs(pose[2] - rest[2]) > 1, "not the resting angle at " + u);
                            // the toggle is on the arc's side of the sign, and the arrow points away from the sign
                            float offAlong = pose[0] - (l.headOffset(0, after) + l.signOffset(after));
                            float offAcross = pose[1] - l.signAcross();
                            check(offAcross * side > 1, "drawn on the arc's side " + side + " at " + u);
                            double rad = Math.toRadians(pose[2]);
                            double tipX = -Math.sin(rad);
                            double tipY = Math.cos(rad);
                            double offX = isRow ? offAlong : offAcross;
                            double offY = isRow ? offAcross : offAlong;
                            near(1, (tipX * offX + tipY * offY) / l.toggleRadius(), 1e-3, "pointing away from the sign at " + u);
                        }
                    }
                }
            }
        }
        // S145b end to end: what the owner decides for a place is the side the pose is drawn on (screen-inner)
        for (float scale : SIZES) {
            RailLayout u = up(1.5f, scale);
            RailLayout r = row(1.5f, scale);
            for (boolean isRow : new boolean[] {false, true}) {
                RailLayout l = isRow ? r : u;
                for (float[] at : new float[][] {{0.2f, 0.2f}, {0.8f, 0.2f}, {0.2f, 0.8f}, {0.8f, 0.8f}}) {
                    int[] d = RailPlace.decision(u, r, CAR[0] * at[0], CAR[1] * at[1], CAR[0], CAR[1], GAP);
                    int side = isRow ? d[3] : d[2];
                    // upright: right of the sign in the left half, left in the right half; a row: below in the top half, above in the bottom
                    int want = isRow ? (at[1] < 0.5f ? 1 : -1) : (at[0] < 0.5f ? 1 : -1);
                    eq(want, side);
                    float[] pose = l.togglePose(0, isRow ? RailLayout.RIGHT : RailLayout.DOWN, true, 0.5f, side);
                    check((pose[1] - l.signAcross()) * want > 1, "drawn on the screen-inner side");
                }
            }
        }
    }

    static void quickKeepSizes() throws Exception {
        // S148b: the Quick button's gap from the edge is the rail's own, at every size step, and the window is docked to the button's own side
        for (float density : DENSITIES) {
            for (int step = 0; step < SIZES.length; step++) {
                RailLayout rail = up(density, SIZES[step]);
                int keep = QuickPlace.keepOut(density, step);
                near(keep, rail.signCx[0] - rail.signBox[0] / 2, 1, "the rail's gap at size " + SIZES[step] + ", density " + density);
                int size = Math.round(Theme.QUICK_BUTTON_DP * density);
                for (int[] area : new int[][] {{3200, 1600}, {1920, 720}}) {
                    for (boolean right : new boolean[] {true, false}) {
                        for (int pct : new int[] {0, 37, 100}) {
                            int[] spot = QuickPlace.spot(right, pct, area[0], area[1], size, keep, null, Math.round(Theme.QUICK_RAIL_GAP_DP * density));
                            eq(1, spot[2]);
                            eq(keep, right ? area[0] - (spot[0] + size) : spot[0]);
                            int[] w = RailWindow.spec(right, keep, spot[1], 0, 0);
                            eq(right ? Theme.WINDOW_GRAVITY_RIGHT : Theme.WINDOW_GRAVITY_LEFT, w[5]);
                            eq(keep, w[6]);
                        }
                    }
                }
            }
        }
        check(QuickPlace.keepOut(2f, -3) == QuickPlace.keepOut(2f, 0) && QuickPlace.keepOut(2f, 99) == QuickPlace.keepOut(2f, SIZES.length - 1), "a step outside the list is held to the ends");
        String control = src("QuickControl");
        eq(0, count(control, "Ui.dp(context, Theme.RAIL_KEEP_OUT_DP)"));
        check(control.contains("return QuickPlace.keepOut(screen().density, prefs.railSize());"), "the gap follows the rail's size step");
        eq(3, count(control, "int keep = keep();"));
        check(control.contains("buttonWindow.dock(right, keep, spot[1] + button.offsetPx(), 0);"), "docked to its own side, the gap in from it (a JVM cannot run the control: source pin)");
        check(control.contains("QuickPlace.spot(right, prefs.quickY(),"), "placed by the pure spot");
        // S147: the Quick button's fill is the rail's background, and nothing else is filled first
        // quick-hub Q13 (replaces the Q4 list-box pin): it is the rail's own tile, drawn by RailButtons.tile; the list box's fill stays the rail's background
        String draw = between(src("QuickButton"), "protected void onDraw(", "/** A move past the slop");
        check(!draw.contains("buttons.list(") && draw.contains("buttons.quickCircle(c, getWidth(), density, scale(), hidden);"), "the button is the circular quick button");
        check(between(src("RailButtons"), "void list(", "void tile(").contains("fill.setColor(Theme.railBg);"), "whose fill is the rail's background");
        eq(0, count(draw, "fill.setColor("));
    }

    static void quickKeepOut() throws Exception {
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            for (float density : DENSITIES) {
                int keep = Math.round(Theme.RAIL_KEEP_OUT_DP * density);
                // the token is the rail's own distance between its main sign and its window edge
                RailLayout rail = up(density, 1f);
                near(keep, rail.signCx[0] - rail.signBox[0] / 2, 1, "the rail's keep-out equals the token, density " + density);
                int size = Math.round(Theme.QUICK_BUTTON_DP * density);
                for (int[] area : new int[][] {{3200, 1600}, {1920, 720}, {900, 500}}) {
                    for (boolean right : new boolean[] {true, false}) {
                        int x = QuickPlace.sideX(right, area[0], size, keep);
                        eq(keep, right ? area[0] - (x + size) : x);
                        for (int pct : new int[] {0, 1, 50, 99, 100}) {
                            int y = QuickPlace.topY(pct, area[1], size, keep);
                            check(y >= keep && area[1] - (y + size) >= keep, "top and bottom keep-out, pct " + pct);
                            eq(pct == 0 ? keep : pct == 100 ? area[1] - size - keep : y, y);
                        }
                        // a drag is held inside the same margin, and the stored share comes back
                        eq(keep, QuickPlace.dragClamp(-500, area[0], size, keep));
                        eq(area[0] - size - keep, QuickPlace.dragClamp(99999, area[0], size, keep));
                        eq(keep, QuickPlace.dragClamp(-500, area[1], size, keep));
                        int y = QuickPlace.topY(37, area[1], size, keep);
                        eq(37, QuickPlace.yPct(y, area[1], size, keep));
                    }
                }
                // S136a O7 stays: kept off the rail by the gap even from the inset place
                int gap = Math.round(Theme.QUICK_RAIL_GAP_DP * density);
                int[] railRect = {0, 600, Math.round(rail.widthAt(0)), Math.round(rail.collapsedHeight())};
                int[] spot = QuickPlace.clear(keep, 600, size, railRect, 3200, 1600, gap);
                check(!QuickPlace.near(spot[0], spot[1], size, size, railRect, gap - 1), "still the gap from the rail");
            }
        }
        Theme.apply(false);
        String control = src("QuickControl");
        eq(0, count(control, "Ui.dp(context, Theme.RAIL_KEEP_OUT_DP)"));
        check(control.contains("QuickPlace.spot(") && control.contains("QuickPlace.topY(")
                && control.contains("QuickPlace.dragClamp(") && control.contains("QuickPlace.yPct("), "the control places and drags by the one token");
        check(Theme.QUICK_RAIL_GAP_DP >= 24, "24 dp or more");
    }

    /* ---------------------------------------------------------------- the quick button and its panel */

    private static boolean overlaps(int x, int y, int w, int h, int[] r, int gap) {
        return QuickPlace.near(x, y, w, h, r, gap);
    }

    static void quickClear() throws Exception {
        for (float density : DENSITIES) {
            int gap = Math.round(Theme.QUICK_RAIL_GAP_DP * density);
            int size = Math.round(Theme.QUICK_BUTTON_DP * density);
            for (int snap : new int[] {Options.SNAP_OFF, Options.SNAP_SIDES, Options.SNAP_ALL}) {
                Rig r = new Rig(density, 1f, CAR);
                // Row 65: the rail dropped onto the button, each mode: they never overlap, and the button moves
                for (boolean right : new boolean[] {true, false}) {
                    int bx = right ? CAR[0] - size : 0;
                    for (int by : new int[] {0, 200, 600, CAR[1] - size}) {
                        for (double fy : new double[] {0, by, by + size, CAR[1] / 2.0, CAR[1]}) {
                            r.start(snap, right ? CAR[0] - r.up.width : 0, by, false);
                            r.finger(right ? CAR[0] - 10 : 10, fy);
                            int[] d = r.drop();
                            boolean isRow = d[2] == Options.ROW;
                            RailLayout l = isRow ? r.row : r.up;
                            int rx = Math.round(r.headLeft(d, isRow));
                            int ry = Math.round(r.headTop(d, isRow));
                            int[] rail = {rx, ry, Math.round(l.widthAt(0)), Math.round(l.windowHeightAt(0))};
                            int[] spot = QuickPlace.clear(bx, by, size, rail, CAR[0], CAR[1], gap);
                            if (overlaps(spot[0], spot[1], size, size, rail, gap - 1)) {
                                // only when there is no room anywhere may the two stay near, and then the button stays where it was
                                eq(bx, spot[0]);
                                eq(by, spot[1]);
                            } else if (spot[0] != bx || spot[1] != by) {
                                check(!overlaps(spot[0], spot[1], size, size, rail, gap - 1), "at least the gap");
                            }
                            check(spot[0] >= 0 && spot[1] >= 0 && spot[0] + size <= CAR[0] && spot[1] + size <= CAR[1], "the button is on screen");
                        }
                    }
                }
            }
            // Row 66: a flat rail at the bottom under the button's bottom-right place: the button goes above it, a gap clear
            Rig r = new Rig(density, 1f, CAR);
            r.start(Options.SNAP_ALL, 1000, 500, false);
            r.finger(CAR[0] - 200, CAR[1] - 5);
            int[] d = r.drop();
            eq(Options.ROW, d[2]);
            int[] rail = {Math.round(r.headLeft(d, true)), Math.round(r.headTop(d, true)), Math.round(r.row.widthAt(0)), Math.round(r.row.windowHeightAt(0))};
            int bx = CAR[0] - size;
            int by = CAR[1] - size - 10;
            int[] spot = QuickPlace.clear(bx, by, size, rail, CAR[0], CAR[1], gap);
            eq(bx, spot[0]);
            check(spot[1] + size + gap <= rail[1], "above the rail with the gap: " + spot[1] + " rail top " + rail[1]);
            // Row 68: the tab, above or below: 24 dp, not 12
            int[] tab = {CAR[0] - Math.round(Theme.TAB_WIDTH_DP * density), 600, Math.round(Theme.TAB_WIDTH_DP * density),
                Math.round(Theme.TAB_HEIGHT_DP * density)};
            int[] above = QuickPlace.clear(bx, 650, size, tab, CAR[0], CAR[1], gap);
            check(tab[1] - (above[1] + size) >= gap, "the gap above the tab");
            int[] below = QuickPlace.clear(bx, 20, size, new int[] {tab[0], 0, tab[2], tab[3]}, CAR[0], CAR[1], gap);
            check(below[1] - tab[3] >= gap || below[1] == 20, "the gap below the tab");
            int[] near = QuickPlace.clear(bx, tab[1] + tab[3] + gap / 2, size, tab, CAR[0], CAR[1], gap);
            check(near[1] != tab[1] + tab[3] + gap / 2, "a button 12 dp from the tab still moves");
        }
        check(Theme.QUICK_RAIL_GAP_DP >= 24, "24 dp or more");
        String control = src("QuickControl");
        check(control.contains("Theme.QUICK_RAIL_GAP_DP") && !control.contains("Theme.TARGET_GAP_DP"), "the button's gap is the keep-clear gap, not the 12 dp one");
        // Row 67: the panel never covers the rail when it can go to the rail's inner side (now QuickPlace.place, quick-hub Q8)
        for (float density : DENSITIES) {
            int gap = Math.round(Theme.QUICK_PANEL_GAP_DP * density);
            int buttonGap = Math.round(Theme.QUICK_RAIL_GAP_DP * density);
            int width = Math.round(Theme.QUICK_PANEL_WIDTH_DP * density);
            int panelH = 700;
            Rig r = new Rig(density, 1f, CAR);
            int size = Math.round(Theme.quickButtonDp(1) * density);
            int keep = QuickPlace.keepOut(density, 1);
            for (boolean right : new boolean[] {true, false}) {
                for (int rx = 0; rx + r.up.width <= CAR[0]; rx += 150) {
                    int[] rail = {rx, 300, Math.round(r.up.width), Math.round(r.up.collapsedHeight())};
                    int[] spot = QuickPlace.spot(right, Theme.QUICK_Y_DEFAULT, CAR[0], CAR[1], size, keep, rail, buttonGap);
                    int[] at = QuickPlace.place(rail, QuickPlace.STYLE_UPRIGHT, new int[] {spot[0], spot[1], size, size}, QuickPlace.OPEN_BUTTON, width, panelH, CAR, gap);
                    check(at[0] >= 0 && at[0] + width <= CAR[0], "on screen");
                    boolean room = rail[0] - gap >= width || CAR[0] - rail[0] - rail[2] - gap >= width;
                    if (room) {
                        check(at[0] + width <= rail[0] || at[0] >= rail[0] + rail[2], "clear of the rail: " + at[0] + " rail " + rail[0]);
                    }
                }
                // the rail flush at its edge, the default: the panel is beside the button, where it always was
                int flush = right ? CAR[0] - Math.round(r.up.width) : 0;
                int[] rail = {flush, 300, Math.round(r.up.width), 900};
                int[] spot = QuickPlace.spot(right, Theme.QUICK_Y_DEFAULT, CAR[0], CAR[1], size, keep, rail, buttonGap);
                int[] at = QuickPlace.place(rail, QuickPlace.STYLE_UPRIGHT, new int[] {spot[0], spot[1], size, size}, QuickPlace.OPEN_BUTTON, width, panelH, CAR, gap);
                // flush beside the button, or flush to the rail's inner side when the button's side would put the panel over the rail
                eq(right ? Math.min(spot[0] - gap - width, rail[0] - gap - width) : Math.max(spot[0] + size + gap, rail[0] + rail[2] + gap), at[0]);
            }
        }
        check(control.contains("rail.rect()") && control.contains("QuickPlace.place("), "the button and the panel ask where the rail is");
    }

    /* ---------------------------------------------------------------- touch */

    static void touch() throws Exception {
        for (float density : DENSITIES) {
            float slop = Theme.DRAG_SLOP_DP * density;
            // Row 71: 11 dp and held DRAG_HOLD_MS: the drag starts, no button fires
            check(!RailDrag.slipped(11 * density, 0, density), "11 dp is inside the slop");
            eq(300L, Theme.DRAG_HOLD_MS);
            // Row 72: 13 dp before 500 ms: nothing
            check(RailDrag.slipped(13 * density, 0, density), "13 dp cancels the hold");
            check(slop == 12 * density, "the slop is 12 dp");
        }
        String view = src("RailView");
        // Row 73: a flick with no long-press does nothing: no tap once it slipped, no drag without the hold
        check(view.contains("boolean tap = !slipped;"), "a slipped press is no tap");
        check(view.contains("slipped = true;\n                    Anim.cancel(hold);"), "and it cancels the hold");
        // Row 74: a long-press on a free rail at x 40 %: it does not jump
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (int[] area : new int[][] {CAR, SMALL}) {
                    RailLayout up = up(density, scale);
                    int xf = 4000;
                    int yf = 3300;
                    float[] s = RailPlace.anchor(up, xf, yf, area[0], area[1], RailPlace.gap(density));
                    Options placed = new Options(0, 0, 0, 0, Options.LEFT, 33, 40, xf, yf, Options.UPRIGHT, Options.SNAP_ALL, false, true, 80);
                    RailDragSession d = RailDragSession.begin(placed, up, row(density, scale), false, area, density, 0);
                    d.move(s[0] + area[2], s[1] + area[3], s[0] + area[2], s[1] + area[3], area, PLAIN);
                    near(s[0], d.x(), 1e-3, "no jump across");
                    near(s[1], d.y(), 1e-3, "no jump down");
                    int[] drop = d.drop(area);
                    near(xf, drop[0], Options.FINE_MAX / Math.max(1.0, area[0] - up.width) * 1.01, "the same x on a drop in place, within a pixel");
                    near(yf, drop[1], Options.FINE_MAX / Math.max(1.0, area[1] - up.collapsedHeight()) * 1.01, "the same y on a drop in place, within a pixel");
                }
            }
        }
        String start = between(src("RailPlacer"), "public void dragStart(", "public void dragMove(");
        check(start.contains("RailDragSession.begin(placed, view.layout(false), view.layout(true), view.isRow(), a, screen().density, pushed)"), "from the drawn place");
        check(!start.contains("placed.side") && !start.contains("Options.RIGHT"), "never from the side alone");
        // Row 75: a rail move or drop has no pill and no Undo entry
        for (String f : new String[] {"RailPlacer", "RailDragSession", "RailPlace"}) {
            String text = src(f);
            check(!text.contains("Undo") && !text.contains("Widgets") && !text.contains("QuickModel") && !text.contains("Saved"), f + " names no Undo");
        }
    }

    /* ---------------------------------------------------------------- hazards and rules */

    static void hazards() throws Exception {
        // H3: placement is in the free area, not in the display's pixels; the hide edge is a screen edge and keeps the display's width
        for (String f : new String[] {"RailPlacer", "QuickControl", "RailPlace", "RailDragSession"}) {
            check(!src(f).contains("heightPixels"), f + " does not place by the display's height");
        }
        check(src("RailPlacer").contains("window.freeArea()") && src("QuickControl").contains("buttonWindow.freeArea()"), "both ask the window for the free area");
        String window = src("RailWindow");
        check(window.contains("getInsetsIgnoringVisibility(android.view.WindowInsets.Type.systemBars()"), "the area is the screen less the system bars");
        // H4: the width travels in the one update with x, y and height
        check(window.contains("void placeRail(int x, int y, int width, int height)"), "one call for all four");
        check(between(window, "void placeRail(", "int[] freeArea()").contains("refit();"), "and one update");
        // H7: the position action writes all of it
        check(src("AppPrefs").contains("void setSpot(int side, int xFine, int yFine, int style, boolean hidden)"), "a place is written whole");
        // H8: a size change is picked up by the next frame, with the stored shares untouched
        check(src("DriveService").contains("placer.follow();"), "every frame follows the display");
        // Row 77: no wake lock, no vehicle write, no new permission, no animation outside Anim
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        eq(9, count(manifest, "<uses-permission"));
        for (String f : new String[] {"RailPlace", "RailDragSession", "RailPlacer", "RailView", "RailWindow", "QuickPlace", "QuickControl"}) {
            String text = src(f);
            check(!text.contains("WakeLock") && !text.contains("WAKE_LOCK") && !text.contains("setProperty") && !text.contains("setIntProperty"), f + " is read-only");
            check(!text.contains("ObjectAnimator") && !text.contains("ValueAnimator") && !text.contains("postDelayed") && !text.contains("Handler("), f + " animates through Anim");
        }
    }

    /* ---------------------------------------------------------------- S176b: the gap at the top and bottom */

    private static final int[] MASKS = {0, 1 << RailOffIcons.HUD, 1 << RailOffIcons.CHIME, 1 << RailOffIcons.VISUAL, 7};

    /**
     * The top of what shows, in the free area, worked out here from the layout's own numbers and not through RailPlace: the ring at rest, the
     * toggle when it is above the sign, an icon, the whole of a list that is out ({@code open}), for a sign centre at {@code sy}.
     */
    private static float topOf(RailLayout l, int grow, int mask, boolean open, float sy) {
        float t = RailPlace.ringR(l);
        if (l.isRow()) {
            for (int i = 0; i < RailOffIcons.COUNT; i++) {
                if ((mask >> i & 1) != 0) {
                    t = Math.max(t, -(i - 1) * (l.iconSize + l.iconGap) + l.iconSize / 2);
                }
            }
            return sy - (open ? Math.max(t, l.signCy[0]) : t);
        }
        if (grow == RailLayout.UP) {
            return sy - (open ? l.chevronH + l.signReach[0] + l.listLen() : l.toggleReach());
        }
        return sy - (mask != 0 ? Math.max(t, l.iconDistance() + l.iconSize / 2) : t);
    }

    /** The bottom of what shows: the mirror of {@link #topOf}. */
    private static float bottomOf(RailLayout l, int grow, int mask, boolean open, float sy) {
        float b = RailPlace.ringR(l);
        if (l.isRow()) {
            for (int i = 0; i < RailOffIcons.COUNT; i++) {
                if ((mask >> i & 1) != 0) {
                    b = Math.max(b, (i - 1) * (l.iconSize + l.iconGap) + l.iconSize / 2);
                }
            }
            return sy + (open ? Math.max(b, l.width - l.signCy[0]) : b);
        }
        if (grow == RailLayout.UP) {
            return sy + (mask != 0 ? Math.max(b, l.iconDistance() + l.iconSize / 2) : b);
        }
        return sy + (open ? l.chevronH + l.signReach[0] + l.listLen() : l.toggleReach());
    }

    /** Cases 1-3, 8, 12 and the px of R2, R3: the ring is the gap from the top and from the bottom, in both styles, at every size step, density and area. */
    static void gapRails() throws Exception {
        check(Theme.RAIL_TOP_GAP_DP == 0, "the gap is the one 0 dp token");
        int checked = 0;
        for (float density : DENSITIES) {
            float gap = Theme.RAIL_TOP_GAP_DP * density;
            near(gap, RailPlace.gap(density), 1e-4, "the gap is RAIL_TOP_GAP_DP at the screen's density");
            for (float scale : SIZES) {
                // one gap whatever the size step (P2): the layout's numbers move with the step, the gap does not
                near(gap, RailPlace.gap(density), 1e-4, "not scaled by the step " + scale);
                for (int[] area : new int[][] {CAR, SMALL}) {
                    for (boolean isRow : new boolean[] {false, true}) {
                        RailLayout l = isRow ? row(density, scale) : up(density, scale);
                        if (l.collapsedHeight() + 250 > area[1] || row(density, scale).widthAt(0) + 250 > area[0]) {
                            continue;
                        }
                        // a stored top of 0 and bottom of 100 % (from 0.10.2 too): the ring is a gap from the edge (S176b R10)
                        float[] top = RailPlace.anchor(l, 5000, 0, area[0], area[1], gap);
                        float[] bottom = RailPlace.anchor(l, 5000, Options.FINE_MAX, area[0], area[1], gap);
                        near(gap, top[1] - RailPlace.ringR(l), 1.01, "ring top, density " + density + " step " + scale + " row " + isRow);
                        near(area[1] - gap, bottom[1] + RailPlace.ringR(l), 1.01, "ring bottom, density " + density + " step " + scale + " row " + isRow);
                        // the clamp of a drag far past either edge is the same place, and nothing is moved for it
                        near(top[1], RailPlace.clamp(l, 700, -90000, area[0], area[1], gap)[1], 1.01, "the clamp at the top");
                        near(bottom[1], RailPlace.clamp(l, 700, 90000, area[0], area[1], gap)[1], 1.01, "the clamp at the bottom");
                        // nothing but the ring shows at the highest place of a column that opens down, the lowest of one that opens up, and of a row
                        eq(0, RailPlace.push(l, isRow ? RailLayout.RIGHT : RailLayout.DOWN, 0, false, top[1], area[1], gap));
                        eq(0, RailPlace.push(l, isRow ? RailLayout.RIGHT : RailLayout.UP, 0, false, bottom[1], area[1], gap));
                        // nothing moves with the gap but the share's room: the middle is the middle of the two limits
                        float[] mid = RailPlace.anchor(l, 5000, 5000, area[0], area[1], gap);
                        near((top[1] + bottom[1]) / 2, mid[1], 1.01, "5000 is the middle of the new range");
                        checked++;
                    }
                }
            }
        }
        check(checked > 40, "enough cases ran: " + checked);
        // the old room is not kept: at 1.5 px/dp, step 1.0, the column's ring was 97.5 px and the row's 37.5 px below the top
        RailLayout column = up(1.5f, 1f);
        near(0, RailPlace.anchor(column, 0, 0, CAR[0], CAR[1], RailPlace.gap(1.5f))[1] - RailPlace.ringR(column), 1.01, "column, 0 px");
        RailLayout flat = row(1.5f, 1f);
        near(0, RailPlace.anchor(flat, 0, 0, CAR[0], CAR[1], RailPlace.gap(1.5f))[1] - RailPlace.ringR(flat), 1.01, "flat row, 0 px");
        // font scale: the gap and the rail take no font scale
        for (String f : new String[] {"RailPlace", "RailDragSession", "RailPlacer"}) {
            String s = src(f);
            check(!s.contains("fontScale") && !s.contains("scaledDensity"), f + " takes no font scale");
        }
        check(src("RailPlacer").contains("RailPlace.gap(screen().density)"), "the gap is the screen's density alone");
        eq(1, count(src("Theme"), "RAIL_TOP_GAP_DP = 0;"));
    }

    /** Cases 4-6 and R4, R8: what shows beyond the ring is on the screen, the rail moves by what it needs and no more, and the stored place is left alone. */
    static void gapPush() throws Exception {
        int checked = 0;
        for (float density : DENSITIES) {
            float gap = RailPlace.gap(density);
            for (float scale : SIZES) {
                for (int[] area : new int[][] {CAR, SMALL}) {
                    for (boolean isRow : new boolean[] {false, true}) {
                        RailLayout l = isRow ? row(density, scale) : up(density, scale);
                        if (l.collapsedHeight() + 250 > area[1] || row(density, scale).widthAt(0) + 250 > area[0]) {
                            continue;
                        }
                        for (int grow : isRow ? new int[] {RailLayout.RIGHT} : new int[] {RailLayout.DOWN, RailLayout.UP}) {
                            for (int mask : MASKS) {
                                for (boolean open : new boolean[] {false, true}) {
                                    float[] places = {RailPlace.topLimit(l, gap), (RailPlace.topLimit(l, gap) + RailPlace.bottomLimit(l, area[1], gap)) / 2,
                                        RailPlace.bottomLimit(l, area[1], gap)};
                                    for (float sy : places) {
                                        int p = RailPlace.push(l, grow, mask, open, sy, area[1], gap);
                                        float top = topOf(l, grow, mask, open, sy + p);
                                        float bottom = bottomOf(l, grow, mask, open, sy + p);
                                        boolean fits = bottomOf(l, grow, mask, open, 0) - topOf(l, grow, mask, open, 0) + 2 * gap <= area[1];
                                        String at = "density " + density + " step " + scale + " row " + isRow + " grow " + grow + " mask " + mask + " open " + open + " at " + sy;
                                        if (fits) {
                                            check(top >= gap - 1.01, "what shows is not cut at the top: " + top + " " + at);
                                            check(bottom <= area[1] - gap + 1.01, "what shows is not cut at the bottom: " + bottom + " " + at);
                                        }
                                        // as little as is needed: a push puts the part that needed it at the gap, and no part that fits is moved
                                        float was = topOf(l, grow, mask, open, sy);
                                        float wasBottom = bottomOf(l, grow, mask, open, sy);
                                        if (was >= gap - 1.01 && wasBottom <= area[1] - gap + 1.01) {
                                            eq(0, p);
                                        } else if (p > 0) {
                                            near(gap, top, 1.01, "pushed down to the gap: " + at);
                                        } else if (p < 0) {
                                            near(area[1] - gap, bottom, 1.01, "pushed up to the gap: " + at);
                                        }
                                        checked++;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        check(checked > 1000, "enough cases ran: " + checked);
        // the example: column, 1.5 px/dp, step 1.0, the band shows an icon, at the top: the icon's top is the gap, the ring is lower by the icon and its gap to the ring
        RailLayout l = up(1.5f, 1f);
        float gap = RailPlace.gap(1.5f);
        int p = RailPlace.push(l, RailLayout.DOWN, 1, false, RailPlace.topLimit(l, gap), CAR[1], gap);
        check(p > 0, "an icon moves the rail down");
        near(gap, topOf(l, RailLayout.DOWN, 1, false, RailPlace.topLimit(l, gap) + p), 1.01, "the icon's top is the gap");
        // the push is a number for the frame: it is not in the place (P9) and it is made in the same call as the window (R4)
        String follow = between(src("RailPlacer"), "void follow()", "private void place(");
        check(!follow.contains("prefs.set") && !follow.contains("placed ="), "the push stores nothing");
        check(follow.indexOf("view.push(") > 0 && follow.indexOf("view.push(") < follow.indexOf("view.frame("), "the push is worked out for the frame it moves");
        check(follow.contains("dragging ? 0 : view.push("), "a drag is not pushed: the sign stays under the finger");
        check(between(src("RailView"), "int push(", "/** What the drag needs").contains("icons.showing()"), "the room is the icons' own (P7, P8)");
    }

    /** R5, R6 and cases 5, 8, 10: a drag never moves the sign under the finger, a drop at a limit stores the edge, a release that did not move stores nothing, tab and snaps. */
    static void gapDrops() throws Exception {
        for (float scale : SIZES) {
            RailLayout up = up(1.5f, scale);
            RailLayout row = row(1.5f, scale);
            int[] area = CAR;
            float mx = area[0] / 2f;
            float my = area[1] / 2f;
            // no part: the sign follows the finger anywhere between the limits
            RailDragSession s = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            float fx = mx + area[2];
            float fy = my + area[3];
            s.move(fx, fy + 100, fx, fy, area, PLAIN);
            near(my + 100, s.y(), 1.01, "under the finger");
            // an icon appears: this frame's sign has not moved (P11), the limit only tightens
            int[] icon = {1, 0, RailLayout.DOWN, RailLayout.RIGHT};
            s.move(fx, fy + 100, fx, fy, area, icon);
            near(my + 100, s.y(), 1.01, "an icon appearing does not move the sign");
            // at the top, with and without the icon: pinned at the limit that holds, and the share is 0 (P12), not the pixel the sign is at
            RailDragSession t = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            t.move(fx, fy - 90000, fx, fy, area, icon);
            check(t.y() > RailPlace.topLimit(up, RailPlace.gap(1.5f)) + 1, "the icon's limit is lower than the ring's");
            near(topOf(up, RailLayout.DOWN, 1, false, t.y()), RailPlace.gap(1.5f), 1.01, "the icon is at the gap");
            storedAt(up, t.drop(area), t.y(), area, "an icon-held top is stored as drawn, not as the edge (S176d)");
            t.move(fx, fy - 90000, fx, fy, area, PLAIN);
            near(topOf(up, RailLayout.DOWN, 1, false, t.y()), RailPlace.gap(1.5f), 1.01, "the limit does not loosen while the finger is down");
            storedAt(up, t.drop(area), t.y(), area, "the icon-held top is still stored as drawn (S176d)");
            RailDragSession u = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            u.move(fx, fy - 90000, fx, fy, area, PLAIN);
            near(RailPlace.gap(1.5f), u.y() - RailPlace.ringR(up), 1.01, "the ring at the gap");
            eq(0, u.drop(area)[1]);
            // the bottom, the column opening up: the share is FINE_MAX and the ring is the gap above the edge (P13)
            int[] upGrow = {0, 0, RailLayout.UP, RailLayout.LEFT};
            RailDragSession b = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            b.move(fx, fy + 90000, fx, fy, area, upGrow);
            near(area[1] - RailPlace.gap(1.5f), b.y() + RailPlace.ringR(up), 1.01, "the ring is a gap above the bottom");
            eq(Options.FINE_MAX, b.drop(area)[1]);
            // the same drag with the toggle below the sign stops where the toggle is whole, and stores that place, not the edge (S176d)
            RailDragSession c = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            c.move(fx, fy + 90000, fx, fy, area, PLAIN);
            near(area[1] - RailPlace.gap(1.5f), bottomOf(up, RailLayout.DOWN, 0, false, c.y()), 1.01, "the toggle is whole at the bottom");
            storedAt(up, c.drop(area), c.y(), area, "a toggle-held bottom is stored as drawn (S176d)");
            // a release that did not move stores nothing, also when the rail is drawn pushed (P10)
            Options atTop = new Options(0, 0, 0, 0, Options.LEFT, 0, 40, 0, 0, Options.UPRIGHT, Options.SNAP_ALL, false, true, 80);
            float homeY = RailPlace.anchor(up, atTop.xFine, atTop.yFine, area[0], area[1], RailPlace.gap(1.5f))[1];
            int pushed = RailPlace.push(up, RailLayout.DOWN, 1, false, homeY, area[1], RailPlace.gap(1.5f));
            check(pushed > 0, "the icon pushes the rail at the top");
            RailDragSession still = RailDragSession.begin(atTop, up, row, false, area, 1.5f, pushed);
            check(!still.moved(), "nothing moved yet");
            still.move(fx, fy, fx, fy, area, icon);
            check(!still.moved(), "a finger that did not go anywhere is not a move");
            near(homeY + pushed, still.y(), 1.01, "it starts from where the rail is drawn, not from the stored place");
            still.move(fx, fy + 12, fx, fy, area, icon);
            check(still.moved(), "a finger that went the slop is a move");
            // the snaps: the row's TOP and BOTTOM store 0 and FINE_MAX, and mean the ring a gap from the edge
            RailDragSession snap = new RailDragSession(up, row, Options.SNAP_ALL, 1.5f, mx, my, false);
            snap.move(fx, fy - my + 5, fx, fy, area, PLAIN);
            eq(RailPlace.TOP, snap.decision());
            int[] top = snap.drop(area);
            eq(0, top[1]);
            near(RailPlace.gap(1.5f), RailPlace.anchor(row, top[0], top[1], area[0], area[1], RailPlace.gap(1.5f))[1] - RailPlace.ringR(row), 1.01, "TOP is the new top");
            RailDragSession snapB = new RailDragSession(up, row, Options.SNAP_ALL, 1.5f, mx, my, false);
            snapB.move(fx, fy + (area[1] - my) - 5, fx, fy, area, PLAIN);
            eq(RailPlace.BOTTOM, snapB.decision());
            int[] bottom = snapB.drop(area);
            eq(Options.FINE_MAX, bottom[1]);
            near(area[1] - RailPlace.gap(1.5f), RailPlace.anchor(row, bottom[0], bottom[1], area[0], area[1], RailPlace.gap(1.5f))[1] + RailPlace.ringR(row), 1.01, "BOTTOM is the new bottom");
            // the hidden tab keeps its own share: the head's top in the room the collapsed rail leaves, as before (P14)
            RailDragSession tab = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            tab.move(fx, fy + 100, fx, fy, area, PLAIN);
            eq(RailDrag.fine(Math.round(tab.y() - up.signCy[0]), area[1], Math.round(up.windowHeightAt(0))), tab.tabFine(area));
            tab.move(fx, fy - 90000, fx, fy, area, PLAIN);
            eq(0, tab.tabFine(area));
            RailDragSession tabB = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            tabB.move(fx, fy + 90000, fx, fy, area, upGrow);
            eq(Options.FINE_MAX, tabB.tabFine(area));
        }
        // the release that did not move is not stored, and the tab and the Quick button use the code they had
        String end = between(src("RailPlacer"), "public void dragEnd(", "session = null;\n        apply(prefs.options());");
        check(end.contains("} else if (session.moved()) {") && end.indexOf("session.moved()") < end.indexOf("session.drop(a)"), "a release that did not move stores nothing");
        check(src("RailPlacer").contains("RailDrag.finePx(prefs.tabFine(placed.yFine), a[1], h)"), "the tab is placed as before");
        check(src("RailDragSession").contains("return RailDrag.fine(Math.round(sy - (liveRow ? row : up).signCy[0]), area[1], Math.round((liveRow ? row : up).windowHeightAt(0)));"),
                "the tab's share is the old one");
    }

    /** R7-R9 and case 11: the window is cut to the free area, the border is whole round what is shown, and a free area too short for the rail keeps the top. */
    static void gapWindow() throws Exception {
        for (float scale : SIZES) {
            for (boolean isRow : new boolean[] {false, true}) {
                RailLayout l = isRow ? row(1.5f, scale) : up(1.5f, scale);
                float gap = RailPlace.gap(1.5f);
                for (int grow : isRow ? new int[] {RailLayout.RIGHT, RailLayout.LEFT} : new int[] {RailLayout.DOWN, RailLayout.UP}) {
                    for (float p : new float[] {0, 0.5f, 1}) {
                        for (float sy : new float[] {RailPlace.topLimit(l, gap), RailPlace.bottomLimit(l, CAR[1], gap)}) {
                            float[] r = RailPlace.rect(l, p, grow, 700, sy);
                            int[] w = RailPlace.crop(r, CAR[0], CAR[1]);
                            check(w[0] >= 0 && w[1] >= 0 && w[0] + w[2] <= CAR[0] && w[1] + w[3] <= CAR[1], "the window box is inside the free area");
                            // only what is cut is cut: inside the area, the box is the rail's
                            check(w[1] == Math.max(0, Math.round(r[1])) && w[1] + w[3] == Math.min(CAR[1], Math.round(r[1]) + (int) Math.ceil(r[3])), "nothing else is cut");
                        }
                    }
                }
                // a ring at the highest place has a window that starts at the area's top, and a border round what is shown is whole (P20)
                float[] r = RailPlace.rect(l, 0, isRow ? RailLayout.RIGHT : RailLayout.DOWN, 700, RailPlace.topLimit(l, gap));
                check(r[1] < 0, "the box reaches above the area at the highest place");
                int[] w = RailPlace.crop(r, CAR[0], CAR[1]);
                float[] seen = RailPlace.shown(r[0], r[1], r[2], r[3], w[0], w[1], w[2], w[3]);
                near(-r[1], seen[1], 1.01, "the border starts where the window does");
                near(r[2], seen[2], 1.01, "right edge whole");
                near(w[1] + w[3] - r[1], seen[3], 1.01, "bottom edge whole");
                float[] all = RailPlace.shown(10, 20, 100, 200, 10, 20, 100, 200);
                check(all[0] == 0 && all[1] == 0 && all[2] == 100 && all[3] == 200, "a window that holds the box leaves the border as it was");
            }
        }
        String draw = between(src("RailView"), "private void drawStyle(", "/** What the list holds");
        check(draw.contains("RailPlace.shown(r[0], r[1], w, h, winX, winY, winW, winH)") && draw.contains("renderer.drawBorder(c, seen[0], seen[1], seen[2], seen[3],"),
                "the border is drawn round what the window shows");
        check(!draw.contains("drawBorder(c, 0, 0, w, h"), "no border with an edge outside the window");
        check(src("RailView").contains("RailPlace.crop(bounds(sx, sy, true), areaW, areaH)"), "the view's window is cut to the free area");
        // no window flag, type or origin change: the window class and the flags are as they were
        String window = src("RailWindow");
        eq(1, count(window, "windows.getCurrentWindowMetrics()"));
        check(!window.contains("TYPE_") && !window.contains("FLAG_") && window.contains("Theme.WINDOW_FLAGS") && window.contains("Theme.WINDOW_TYPE"), "flags and type are Theme's, as before");
        // a free area shorter than the rail: the ring's top place holds (today's rule, case 11)
        for (boolean isRow : new boolean[] {false, true}) {
            RailLayout l = isRow ? row(1.5f, 1f) : up(1.5f, 1f);
            float gap = RailPlace.gap(1.5f);
            int shortH = Math.round(l.collapsedHeight()) - 60;
            float[] a = RailPlace.anchor(l, 5000, 5000, 1000, shortH, gap);
            float[] c = RailPlace.clamp(l, 500, -9000, 1000, shortH, gap);
            check(c[1] >= RailPlace.topLimit(l, gap) - 1.01, "no crash and the top is the limit");
            check(a[1] > 0, "an anchor is found");
            int p = RailPlace.push(l, isRow ? RailLayout.RIGHT : RailLayout.DOWN, 7, true, RailPlace.topLimit(l, gap), shortH, gap);
            check(p >= 0, "the top wins when both do not fit");
        }
    }

    /** What a drop stored, drawn again: the sign comes back to where it was drawn, within a pixel. */
    private static void storedAt(RailLayout l, int[] stored, float y, int[] area, String what) {
        near(y, RailPlace.anchor(l, stored[0], stored[1], area[0], area[1], GAP)[1], 1.01, what);
    }

    /** A stored upright place at {@code yFine}, left at 40 %. */
    private static Options placedAt(int yFine) {
        return new Options(0, 0, 0, 0, Options.LEFT, yFine / Options.FINE_UNIT, 40, 4000, yFine, Options.UPRIGHT, Options.SNAP_ALL, false, true, 80);
    }

    /** S176d, refuter 249 must-fixes 1-3 and its missed plants (Q6, Q8, Q16, Q19), at every size step. */
    static void gapRework() throws Exception {
        int[] area = CAR;
        float mx = area[0] / 2f;
        float my = area[1] / 2f;
        float fx = mx + area[2];
        float fy = my + area[3];
        int[] icon = {1, 0, RailLayout.DOWN, RailLayout.RIGHT};
        int[] upIcon = {1, 0, RailLayout.UP, RailLayout.LEFT};
        int[] opened = {0, 1, RailLayout.DOWN, RailLayout.RIGHT};
        int[] openedUp = {0, 1, RailLayout.UP, RailLayout.LEFT};
        int[] all = {7, 0, RailLayout.DOWN, RailLayout.RIGHT};
        int[] allUp = {7, 0, RailLayout.UP, RailLayout.LEFT};
        int[] upGrow = {0, 0, RailLayout.UP, RailLayout.LEFT};
        int checked = 0;
        float slop = Theme.RAIL_MOVE_SLOP_DP * 1.5f;
        for (float scale : SIZES) {
            RailLayout up = up(1.5f, scale);
            RailLayout row = row(1.5f, scale);
            String at = " at step " + scale;
            float top = RailPlace.topLimit(up, GAP);
            float bottom = RailPlace.bottomLimit(up, area[1], GAP);
            // Must-fix 1: held still at the top, a part appears: the sign moves nothing (the limit only tightens, never past the place drawn)
            for (int[] part : new int[][] {icon, opened, all, upGrow, openedUp}) {
                RailDragSession t = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
                t.move(fx, fy - 90000, fx, fy, area, PLAIN);
                float held = t.y();
                near(top, held, 1.01, "the ring is at its top" + at);
                t.move(fx, fy - 90000, fx, fy, area, part);
                near(held, t.y(), 0.01, "a part appearing while the sign is held at the top moves nothing" + at + " " + Arrays.toString(part));
                checked++;
            }
            for (int[] part : new int[][] {upIcon, openedUp, allUp, PLAIN, icon}) {
                RailDragSession t = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
                t.move(fx, fy + 90000, fx, fy, area, upGrow);
                float held = t.y();
                near(bottom, held, 1.01, "the ring is at its bottom" + at);
                t.move(fx, fy + 90000, fx, fy, area, part);
                near(held, t.y(), 0.01, "a part appearing while the sign is held at the bottom moves nothing" + at + " " + Arrays.toString(part));
                checked++;
            }
            for (int dir : new int[] {-1, 1}) {
                RailDragSession r = new RailDragSession(up, row, Options.SNAP_ALL, 1.5f, mx, my, false);
                r.move(fx, fy + dir * 90000, fx, fy, area, PLAIN);
                check(r.row(), "the flat row shows at the edge" + at);
                float held = r.y();
                r.move(fx, fy + dir * 90000, fx, fy, area, all);
                near(held, r.y(), 0.01, "a part appearing on the held row moves nothing" + at + " " + dir);
                checked++;
            }
            // and the finger still takes the sign away from there, whole
            RailDragSession away = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            away.move(fx, fy - 90000, fx, fy, area, icon);
            away.move(fx, fy + 100, fx, fy, area, icon);
            near(my + 100, away.y(), 1.01, "the finger takes the sign off the limit" + at);

            // Must-fix 2: a push never leaks into storage; a release inside the slop is no move, up or down, either axis
            for (int yFine : new int[] {0, Options.FINE_MAX}) {
                Options o = placedAt(yFine);
                int[] part = yFine == 0 ? icon : upIcon;
                float home = RailPlace.anchor(up, o.xFine, o.yFine, area[0], area[1], GAP)[1];
                int pushed = RailPlace.push(up, part[2], part[0], false, home, area[1], GAP);
                check(pushed != 0, "the icon pushes the stored place" + at + " " + yFine);
                RailDragSession b = RailDragSession.begin(o, up, row, false, area, 1.5f, pushed);
                near(home + pushed, b.y(), 0.001, "begin starts from the drawn place" + at + " " + yFine);
                for (float d : new float[] {0.3f, -0.3f, 5f, -5f, slop - 0.1f, -(slop - 0.1f)}) {
                    RailDragSession s = RailDragSession.begin(o, up, row, false, area, 1.5f, pushed);
                    s.move(fx, fy + d, fx, fy, area, part);
                    check(!s.moved(), "a drift of " + d + " px is no move" + at + " " + yFine);
                    s.move(fx + d, fy, fx, fy, area, part);
                    check(!s.moved(), "a sideways drift of " + d + " px is no move" + at + " " + yFine);
                    checked++;
                }
                for (float[] d : new float[][] {{0, slop}, {0, -slop}, {slop, 0}, {-slop, 0}}) {
                    RailDragSession s = RailDragSession.begin(o, up, row, false, area, 1.5f, pushed);
                    s.move(fx + d[0], fy + d[1], fx, fy, area, part);
                    check(s.moved(), "the slop itself is a move" + at + " " + Arrays.toString(d));
                }
                RailDragSession keeps = RailDragSession.begin(o, up, row, false, area, 1.5f, pushed);
                keeps.move(fx, fy + 3 * slop, fx, fy, area, part);
                keeps.move(fx, fy, fx, fy, area, part);
                check(keeps.moved(), "once the finger has gone the slop it is a move, back or not" + at);
            }

            // S176e rows 1-3: the slop counts from where the long-press was recognised, not from where the finger went down
            for (float roll : new float[] {9f, 11.9f}) {
                float px = fx + roll * 1.5f;
                RailDragSession r1 = RailDragSession.begin(placedAt(5000), up, row, false, area, 1.5f, 0);
                r1.pressed(px, fy);
                r1.move(px, fy, fx, fy, area, PLAIN);
                check(!r1.moved(), "a roll of " + roll + " dp before the long-press, then lifted, is no move" + at);
                r1.move(px + 7.9f * 1.5f, fy, fx, fy, area, PLAIN);
                check(!r1.moved(), "a roll of " + roll + " dp then 7.9 dp after the long-press is no move" + at);
                r1.move(px + 8f * 1.5f, fy, fx, fy, area, PLAIN);
                check(r1.moved(), "8 dp after the long-press is a move" + at);
                checked++;
            }
            // A drop stores the place drawn; only the ring itself at its limit (+-1 px) stores the edge (S176d, Q19)
            RailDragSession ringTop = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            ringTop.move(fx, fy - 90000, fx, fy, area, PLAIN);
            eq(0, ringTop.drop(area)[1]);
            RailDragSession ringBottom = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            ringBottom.move(fx, fy + 90000, fx, fy, area, upGrow);
            eq(Options.FINE_MAX, ringBottom.drop(area)[1]);
            for (float off : new float[] {1f, 3f}) {
                RailDragSession s = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
                s.move(fx, fy + (top + off - my), fx, fy, area, PLAIN);
                near(top + off, s.y(), 0.01, "the finger puts the sign " + off + " px under the top");
                if (off <= 1) {
                    eq(0, s.drop(area)[1]);
                } else {
                    check(s.drop(area)[1] > 0, "3 px under the top is no edge" + at);
                    storedAt(up, s.drop(area), s.y(), area, "3 px under the top is stored as drawn" + at);
                }
                RailDragSession e = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
                e.move(fx, fy + (bottom - off - my), fx, fy, area, upGrow);
                near(bottom - off, e.y(), 0.01, "the finger puts the sign " + off + " px over the bottom");
                if (off <= 1) {
                    eq(Options.FINE_MAX, e.drop(area)[1]);
                } else {
                    check(e.drop(area)[1] < Options.FINE_MAX, "3 px over the bottom is no edge" + at);
                    storedAt(up, e.drop(area), e.y(), area, "3 px over the bottom is stored as drawn" + at);
                }
                checked++;
            }
            RailDragSession heldBottom = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            heldBottom.move(fx, fy + 90000, fx, fy, area, PLAIN);
            check(bottom - heldBottom.y() > 1, "the toggle holds the bottom above the ring's limit" + at);
            check(heldBottom.drop(area)[1] < Options.FINE_MAX, "a drop held by the toggle at the bottom stores no edge" + at);
            storedAt(up, heldBottom.drop(area), heldBottom.y(), area, "a toggle-held bottom is stored as drawn" + at);
            RailDragSession heldTop = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            heldTop.move(fx, fy - 90000, fx, fy, area, upGrow);
            check(heldTop.y() - top > 1, "the toggle holds the top below the ring's limit" + at);
            check(heldTop.drop(area)[1] > 0, "a drop held by the toggle at the top stores no edge" + at);
            storedAt(up, heldTop.drop(area), heldTop.y(), area, "a toggle-held top is stored as drawn" + at);

            // C6: the hidden tab is the place drawn at the moment of hiding, and the bottom or top when the sign is held at one
            RailDragSession tabBottom = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            tabBottom.move(fx, fy + 90000, fx, fy, area, PLAIN);
            eq(Options.FINE_MAX, tabBottom.tabFine(area));
            RailDragSession tabTop = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            tabTop.move(fx, fy - 90000, fx, fy, area, upGrow);
            eq(0, tabTop.tabFine(area));
            RailDragSession tabMid = new RailDragSession(up, row, Options.SNAP_OFF, 1.5f, mx, my, false);
            tabMid.move(fx, fy + 100, fx, fy, area, PLAIN);
            eq(RailDrag.fine(Math.round(tabMid.y() - up.signCy[0]), area[1], Math.round(up.windowHeightAt(0))), tabMid.tabFine(area));

            // Q16: begin starts from the stored place moved by the push, in both directions
            for (int pushed : new int[] {37, -41}) {
                RailDragSession b = RailDragSession.begin(placedAt(5000), up, row, false, area, 1.5f, pushed);
                near(RailPlace.anchor(up, 4000, 5000, area[0], area[1], GAP)[1] + pushed, b.y(), 0.001, "begin adds the push" + at);
            }
            checked++;
        }
        check(checked > 20 * SIZES.length, "enough cases ran: " + checked);

        // Q6: the ring's radius is half the box less the glow margin SignRenderer keeps (its reach is half the box), and what it reaches at rest
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                RailLayout l = up(density, scale);
                float box = l.signBox[0];
                float d = SignRenderer.diameterOf(box);
                near(box / 2 - d * Theme.GLOW_WIDTH, RailPlace.ringR(l), 1e-3, "the ring's radius is what is left of the box's half after the glow margin: density " + density + " step " + scale);
                near(SignRenderer.reachNeeded(WarningLook.DEFAULT, d), RailPlace.ringR(l), 1e-3, "the ring at rest is what the renderer reaches with no effect");
            }
        }

        // Q8: while the toggle circles the sign the push is worked out for the layout that holds the sign, so a turn never moves it
        for (float scale : SIZES) {
            RailLayout l = up(1.5f, scale);
            RailTurn turn = new RailTurn(new Clock(), RailLayout.DOWN, RailLayout.UP);
            check(turn.set(RailLayout.UP, 1), "the toggle starts to circle");
            check(turn.active(), "it is on its way");
            eq(RailLayout.DOWN, turn.layoutDir());
            eq(RailLayout.UP, turn.dir());
            float top = RailPlace.topLimit(l, GAP);
            eq(0, RailPlace.push(l, turn.layoutDir(), 0, false, top, CAR[1], GAP));
            check(RailPlace.push(l, turn.dir(), 0, false, top, CAR[1], GAP) > 0, "the direction it turns to would push the sign: it is not the one that is laid out");
        }
        String view = src("RailView");
        String push = between(view, "int push(", "/** What the drag needs");
        check(push.contains("turns.row.layoutDir() : turns.up.layoutDir()") && !push.contains(".dir()"), "the push is for the layout that holds the sign");
        String showing = between(view, "int[] showing()", "/** True from the moment a list");
        check(showing.contains("turns.up.layoutDir()") && showing.contains("turns.row.layoutDir()") && !showing.contains(".dir()"), "so is what the drag is told");

        // Must-fix 3: the toggle is never drawn outside the window cut to the free area, at any point of its circle, at every step, both limits and between
        int ran = 0;
        int moving = 0;
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (int[] a : new int[][] {CAR, SMALL}) {
                    for (boolean isRow : new boolean[] {false, true}) {
                        RailLayout l = isRow ? row(density, scale) : up(density, scale);
                        float g = RailPlace.gap(density);
                        float lo = RailPlace.topLimit(l, g);
                        float hi = RailPlace.bottomLimit(l, a[1], g);
                        if (hi - lo < 100 || RailPlace.headSize(l)[0] + 20 > a[0]) {
                            continue;
                        }
                        for (float sy = lo; sy <= hi + 0.5f; sy += 3) {
                            for (float sx : new float[] {l.signCx[0], a[0] / 4f, a[0] / 2f, a[0] - l.signCx[0]}) {
                                int side = RailPlace.arcSide(l, sx, sy, a[0], a[1], g);
                                ran++;
                                if (side == 0) {
                                    continue;
                                }
                                moving++;
                                int[] w = RailPlace.crop(RailPlace.arcRect(l, sx, sy, side), a[0], a[1]);
                                float half = l.chevronH / 2;
                                for (int step = 0; step <= 40; step++) {
                                    float[] v = l.arcAt(step / 40f, side);
                                    float cx = sx + (isRow ? v[0] : v[1]);
                                    float cy = sy + (isRow ? v[1] : v[0]);
                                    String where = "density " + density + " step " + scale + " row " + isRow + " sy " + sy + " sx " + sx + " side " + side + " u " + step;
                                    check(cx - half >= w[0] - 0.51 && cx + half <= w[0] + w[2] + 0.51 && cy - half >= w[1] - 0.51 && cy + half <= w[1] + w[3] + 0.51,
                                            "the toggle is drawn inside the cropped window: " + where);
                                    check(cy - half >= -0.51 && cy + half <= a[1] + 0.51 && cx - half >= -0.51 && cx + half <= a[0] + 0.51, "and inside the free area: " + where);
                                }
                            }
                        }
                        if (!isRow) {
                            eq(0, RailPlace.arcSide(l, a[0] / 2f, lo, a[0], a[1], g));
                            eq(0, RailPlace.arcSide(l, a[0] / 2f, hi, a[0], a[1], g));
                        }
                    }
                }
            }
        }
        check(ran > 5000 * SIZES.length && moving > 3000 * SIZES.length, "enough places, and the toggle still moves where it fits: " + ran + " " + moving);

        // S176e: the long-press point reaches the session (a JVM cannot run the view), and the slop is measured from it
        String railView = src("RailView");
        check(between(railView, "public void run()", "RailView(Context").contains("host.dragStart(lastX, lastY);"), "the hold passes the finger's place");
        check(between(railView, "case MotionEvent.ACTION_DOWN:", "case MotionEvent.ACTION_UP:").contains("lastX = rawX;"), "the finger's place is kept on down and move");
        eq(2, count(between(railView, "public boolean onTouchEvent", "case MotionEvent.ACTION_UP:"), "lastX = rawX;"));
        check(between(src("RailPlacer"), "public void dragStart(", "public void dragMove(").contains("session.pressed(rawX, rawY);"), "the place goes to the session");
        check(between(src("RailDragSession"), "void move(", "boolean was").contains("pressedAt ? pressX : startRawX"), "the slop is from the press point");
        // the token, and what the slop is measured on
        eq(1, count(src("Theme"), "RAIL_MOVE_SLOP_DP = 8;"));
        check(src("RailDragSession").contains("Theme.RAIL_MOVE_SLOP_DP * density"), "the slop is dp at the screen's density, not scaled");
    }

    /* ---------------------------------------------------------------- S178, S179, S179a, S183 (brief 260) */

    /** The toggle's arrow as the view draws it at rest: how far the near edge of its stroke is from the sign's centre, along the rail, in pixels (the halo is left out, S179a O6). */
    private static float arrowInk(RailLayout l, int grow, float open, float k) {
        float[] pose = l.togglePose(open, grow, false, 0, 1);
        boolean isRow = l.isRow();
        double rad = Math.toRadians(pose[2]);
        float cx = isRow ? pose[0] : pose[1];
        float cy = isRow ? pose[1] : pose[0];
        float halfW = Theme.RAIL_CHEVRON_W_DP * k / 2;
        float halfH = Theme.RAIL_CHEVRON_H_DP * k / 2;
        float cos = (float) Math.cos(rad);
        float sin = (float) Math.sin(rad);
        float[][] points = {{-halfW, -halfH}, {0, halfH}, {halfW, -halfH}};
        float signAlong = l.headOffset(open, grow) + l.signOffset(grow);
        float away = RailLayout.before(grow) ? -1 : 1;
        float near = Float.MAX_VALUE;
        for (float[] p : points) {
            float px = cx + p[0] * cos - p[1] * sin;
            float py = cy + p[0] * sin + p[1] * cos;
            near = Math.min(near, away * ((isRow ? px : py) - signAlong));
        }
        return near - Theme.RAIL_CHEVRON_STROKE_DP * k / 2;
    }

    static void arrowGap() throws Exception {
        // at rest the arrow's ink is RAIL_ARROW_GAP_DP x step beyond the resting ring, +-1 px, in the column and the row, either side, list closed or open
        int checked = 0;
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (boolean isRow : new boolean[] {false, true}) {
                    RailLayout l = isRow ? row(density, scale) : up(density, scale);
                    float k = density * scale;
                    float ring = SignRenderer.diameterOf(l.signBox[0]) * Theme.RING_OUTER;
                    for (int grow : isRow ? new int[] {RailLayout.RIGHT, RailLayout.LEFT} : new int[] {RailLayout.DOWN, RailLayout.UP}) {
                        for (float open : new float[] {0f, 1f}) {
                            String at = " density " + density + " step " + scale + " row " + isRow + " grow " + grow + " open " + open;
                            float ink = arrowInk(l, grow, open, k);
                            near(ring + Theme.RAIL_ARROW_GAP_DP * k, ink, 1.0, "the ink's near edge is 6 dp x step beyond the resting ring" + at);
                            check(ink > ring + 3 * k, "the resting ring never covers the arrow" + at);
                            // the whole toggle box is inside the head, so the window and the list's start are as before (S179a O4)
                            float along = l.toggleAlong(open, grow);
                            float head = l.headOffset(open, grow);
                            check(along - l.chevronH / 2 >= head - 1e-3 && along + l.chevronH / 2 <= head + l.headLen() + 1e-3, "the toggle's box is inside the head" + at);
                            checked++;
                        }
                    }
                    // the head, and so the list's start and the share maths, are what they were: the sign zone to the edge of its reach, then the toggle's row (S179a O4)
                    near(isRow ? l.listTop + l.chevronH : l.signCy[0] + l.signReach[0] + l.chevronH, l.headLen(), 1e-3, "the head's length is unchanged");
                    // today the ink was about 47 dp past the ring at step 1.0 (researcher 244)
                    if (!isRow && scale == 1f && density == 1f) {
                        float was = l.signReach[0] + l.chevronH / 2 - (Theme.RAIL_CHEVRON_H_DP + Theme.RAIL_CHEVRON_STROKE_DP) / 2f - ring;
                        check(was > 40 && arrowInk(l, RailLayout.DOWN, 0, k) - ring < was / 2, "far closer than the " + was + " dp it was");
                    }
                }
            }
        }
        eq(DENSITIES.length * SIZES.length * 8, checked);
        // the token and where it is used (a JVM cannot draw: source pin)
        eq(1, count(src("Theme"), "RAIL_ARROW_GAP_DP = 6;"));
        eq(1, count(src("Theme"), "RAIL_ICON_GAP_DP = 6;"));
        String layout = src("RailLayout");
        check(layout.contains("Theme.RAIL_ARROW_GAP_DP") && layout.contains("Theme.RAIL_ICON_GAP_DP"), "the layout puts the arrow and off icons at their gaps beyond the resting ring");
        check(layout.contains("Theme.RAIL_CHEVRON_H_DP") && layout.contains("Theme.RAIL_CHEVRON_STROKE_DP"), "measured to the arrow's ink, not its centre");
        // glow and shake may pass under the arrow: the arrow is drawn after the sign
        String draw = between(src("RailView"), "private void drawStyle(", "/** What the list holds");
        check(draw.indexOf("sign(c, l, 0);") < draw.indexOf("chevron(c, l, open, turn);"), "the arrow is drawn on top of the sign");
        // the head, the list's start and the share maths do not change (S179a O4)
        check(layout.contains("return listTop + chevronH;"), "headLen is as it was");
    }

    static void arrowTouch() throws Exception {
        // S179a O3: a square, never under 56 dp, centred on the arrow and winning over the ring; nothing else of the old toggle row is a target
        int checked = 0;
        int overlapping = 0;
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                for (boolean isRow : new boolean[] {false, true}) {
                    RailLayout l = isRow ? row(density, scale) : up(density, scale);
                    float half = l.chevronH / 2;
                    check(l.chevronH >= Theme.TOUCH_MIN_DP * density - 1e-3, "the square is at least 56 dp at the screen's density");
                    float ringR = SignRenderer.diameterOf(l.signBox[0]) * Theme.RING_OUTER;
                    for (int grow : isRow ? new int[] {RailLayout.RIGHT, RailLayout.LEFT} : new int[] {RailLayout.DOWN, RailLayout.UP}) {
                        for (float open : new float[] {0f, 1f}) {
                            String at = " density " + density + " step " + scale + " row " + isRow + " grow " + grow + " open " + open;
                            float along = l.toggleAlong(open, grow);
                            float across = l.toggleAcross();
                            float signAlong = l.headOffset(open, grow) + l.signOffset(grow);
                            eq(RailLayout.CHEVRON, hitAt(l, along, across, open, grow));
                            for (float da : new float[] {-half + 0.5f, half - 0.5f}) {
                                for (float dc : new float[] {-half + 0.5f, half - 0.5f}) {
                                    eq(RailLayout.CHEVRON, hitAt(l, along + da, across + dc, open, grow));
                                }
                            }
                            // one pixel past each side of the square is nothing: not the rail's whole breadth, not the old row
                            eq(RailLayout.NONE, hitAt(l, along, across + half + 1, open, grow));
                            eq(RailLayout.NONE, hitAt(l, along, across - half - 1, open, grow));
                            eq(RailLayout.NONE, hitAt(l, along, 0, open, grow));
                            eq(RailLayout.NONE, hitAt(l, along, l.width, open, grow));
                            // the square reaches into the ring and wins there; the sign has no tap action
                            float toward = RailLayout.before(grow) ? 1 : -1;
                            float inRing = along + toward * (half - 1);
                            eq(RailLayout.CHEVRON, hitAt(l, inRing, across, open, grow));
                            if (Math.abs(inRing - signAlong) < ringR) {
                                overlapping++;
                            }
                            // a touch on the ring outside the square, and on the sign's centre, is nothing
                            eq(RailLayout.NONE, hitAt(l, signAlong, across, open, grow));
                            eq(RailLayout.NONE, hitAt(l, signAlong, across + half + 1, open, grow));
                            // the empty room between the resting ring and the arrow is the toggle's
                            float room = signAlong + (RailLayout.before(grow) ? -1 : 1) * (ringR + Theme.RAIL_ARROW_GAP_DP * density * scale / 2);
                            eq(RailLayout.CHEVRON, hitAt(l, room, across, open, grow));
                            // past the square, away from the sign, it is not the toggle either
                            float beyond = RailLayout.before(grow) ? along - half - 1 : along + half + 1;
                            check(hitAt(l, beyond, across, open, grow) != RailLayout.CHEVRON, "the square ends where it should" + at);
                            checked++;
                        }
                    }
                }
            }
        }
        eq(DENSITIES.length * SIZES.length * 8, checked);
        check(overlapping > 20, "the square does reach into the ring where the steps are small: " + overlapping);
        String hit = between(src("RailLayout"), "int hit(float x, float y, float progress, int grow) {", "if (row) {");
        check(hit.contains("toggleAlong(progress, grow)"), "the square is about the arrow's centre");
        check(!hit.contains("across >= 0 && across <= width"), "not the rail's whole breadth");
    }

    private static int hitAt(RailLayout l, float along, float across, float open, int grow) {
        return l.isRow() ? l.hit(along, across, open, grow) : l.hit(across, along, open, grow);
    }

    /** What the rule in {@link RailPlace#grow} compares, written out: the room a side has, in pixels (a row: the free length beyond its open list on the tighter end, negative when it overflows). */
    private static float roomOf(RailLayout l, int dir, float sx, float sy, float areaW, float areaH) {
        if (l.isRow()) {
            float startAfter = sx - l.signOffset(RailLayout.RIGHT);
            float startBefore = sx - l.signOffset(RailLayout.LEFT);
            float freeAfter = Math.min(startAfter - l.before, areaW - (startAfter + l.headLen()) - l.after);
            float freeBefore = Math.min(startBefore - l.after, areaW - (startBefore + l.headLen()) - l.before);
            return dir == RailLayout.RIGHT ? freeAfter : freeBefore;
        }
        return dir == RailLayout.DOWN ? areaH - (sy - l.signOffset(RailLayout.DOWN) + l.headLen()) : sy - l.signOffset(RailLayout.UP);
    }

    static void arrowLiveSide() throws Exception {
        // S179a O1, O2, O7: during a drag the side follows grow(), but changes only when the new side's room beats the old by 24 dp; settled, the pure rule
        int changes = 0;
        int held = 0;
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                float g = RailPlace.gap(density);
                float hyst = Theme.RAIL_SIDE_HYST_DP * density;
                for (int[] area : new int[][] {CAR, SMALL}) {
                    RailLayout u = up(density, scale);
                    RailLayout r = row(density, scale);
                    for (boolean isRow : new boolean[] {false, true}) {
                        RailLayout l = isRow ? r : u;
                        {
                            for (int sweep = 0; sweep < 2; sweep++) {
                                float from = isRow ? l.signCx[0] : RailPlace.topLimit(l, g);
                                float to = isRow ? area[0] - (l.widthAt(0) - l.signCx[0]) : RailPlace.bottomLimit(l, area[1], g);
                                if (to - from < 50) {
                                    continue;
                                }
                                // the sweep starts on the side the place has, so one crossing is one change
                                int cur = isRow ? RailPlace.grow(l, sweep == 0 ? from : to, area[1] / 2f, area[0], area[1]) : RailPlace.grow(l, area[0] / 2f, sweep == 0 ? from : to, area[0], area[1]);
                                int flips = 0;
                                for (float at = sweep == 0 ? from : to; sweep == 0 ? at <= to : at >= from; at += sweep == 0 ? 2 : -2) {
                                    float sx = isRow ? at : area[0] / 2f;
                                    float sy = isRow ? area[1] / 2f : at;
                                    int[] d = RailPlace.decisionLive(isRow ? RailLayout.DOWN : cur, isRow ? cur : RailLayout.RIGHT, u, r, sx, sy, area[0], area[1], g, hyst);
                                    int got = isRow ? d[1] : d[0];
                                    int pure = RailPlace.grow(l, sx, sy, area[0], area[1]);
                                    String where = "at " + at + " step " + scale + " density " + density + " row " + isRow + " cur " + cur + " sweep " + sweep;
                                    float heldRoom = roomOf(l, cur, sx, sy, area[0], area[1]);
                                    float beat = roomOf(l, pure, sx, sy, area[0], area[1]) - (isRow ? Math.min(0, heldRoom) : heldRoom);
                                    boolean forced = isRow && cur == RailLayout.LEFT && sx - l.signOffset(RailLayout.LEFT) < 0;
                                    if (got != cur) {
                                        eq(pure, got);
                                        check(forced || beat >= hyst - 1e-3, "it changes side only when the new side's room beats the old by 24 dp: " + beat + " " + where);
                                        flips++;
                                        changes++;
                                    } else if (pure != cur) {
                                        check(beat < hyst && !forced, "held back only inside the band: " + beat + " " + where);
                                        held++;
                                    }
                                    // the side it is on is kept, and the side the toggle circles on is the place's
                                    int[] again = RailPlace.decisionLive(isRow ? RailLayout.DOWN : got, isRow ? got : RailLayout.RIGHT, u, r, sx, sy, area[0], area[1], g, hyst);
                                    eq(got, isRow ? again[1] : again[0]);
                                    eq(RailPlace.arcSide(l, sx, sy, area[0], area[1], g), isRow ? d[3] : d[2]);
                                    // settled: the pure rule alone, whatever side it was on
                                    int[] settled = RailPlace.decision(u, r, sx, sy, area[0], area[1], g);
                                    eq(pure, isRow ? settled[1] : settled[0]);
                                    cur = got;
                                }
                                check(flips <= 1, "no flicker over a sweep: " + flips + " step " + scale + " density " + density + " row " + isRow);
                            }
                        }
                    }
                }
            }
        }
        check(changes > 20 && held > 20, "the sweeps cross the band both ways: " + changes + " " + held);
        // a row whose head would leave the screen on the left is not held before the head by the band, at any place of it and every step (the band alone would hold it in about a quarter of them)
        int forced = 0;
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                RailLayout u = up(density, scale);
                RailLayout r = row(density, scale);
                for (int[] area : new int[][] {CAR, SMALL}) {
                    for (float sx = -40; sx < r.signOffset(RailLayout.LEFT); sx += 1) {
                        int[] d = RailPlace.decisionLive(RailLayout.DOWN, RailLayout.LEFT, u, r, sx, area[1] / 2f, area[0], area[1], RailPlace.gap(density), Theme.RAIL_SIDE_HYST_DP * density);
                        eq(RailLayout.RIGHT, d[1]);
                        forced++;
                    }
                }
            }
        }
        check(forced > 5000, "places checked: " + forced);
        // the hysteresis is the token, in dp at the screen's density
        eq(1, count(src("Theme"), "RAIL_SIDE_HYST_DP = 24;"));
        check(src("RailPlacer").contains("Theme.RAIL_SIDE_HYST_DP * screen().density);"), "dp at the screen's density, not scaled by the step");
    }

    static void arrowFlatBand() throws Exception {
        // S179a O1, O7 (refuter 262): the flat row's room is the free length beyond its open list, so the 24 dp band compares real room and the live side
        // follows the pure rule within the band, dragging either way; away from the band the live side is the pure one (a drop at x=1600 gives the same)
        int switches = 0;
        int far = 0;
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                RailLayout u = up(density, scale);
                RailLayout r = row(density, scale);
                float g = RailPlace.gap(density);
                float hyst = Theme.RAIL_SIDE_HYST_DP * density;
                int[] area = CAR;
                float sy = area[1] / 2f;
                int from = Math.round(r.signCx[0]);
                int to = Math.round(area[0] - (r.widthAt(0) - r.signCx[0]));
                for (int sweep = 0; sweep < 2; sweep++) {
                    int step = sweep == 0 ? 1 : -1;
                    int start = sweep == 0 ? from : to;
                    int pure0 = RailPlace.grow(r, start, sy, area[0], area[1]);
                    int cur = pure0;
                    int pureAt = Integer.MIN_VALUE;
                    int liveAt = Integer.MIN_VALUE;
                    int[] live = new int[to - from + 1];
                    for (int x = start; x >= from && x <= to; x += step) {
                        int pure = RailPlace.grow(r, x, sy, area[0], area[1]);
                        cur = RailPlace.decisionLive(RailLayout.DOWN, cur, u, r, x, sy, area[0], area[1], g, hyst)[1];
                        if (pure != pure0 && pureAt == Integer.MIN_VALUE) {
                            pureAt = x;
                        }
                        if (cur != pure0 && liveAt == Integer.MIN_VALUE) {
                            liveAt = x;
                        }
                        live[x - from] = cur;
                    }
                    String where = " step " + scale + " density " + density + " sweep " + sweep;
                    if (pureAt == Integer.MIN_VALUE) {
                        continue;
                    }
                    check(liveAt != Integer.MIN_VALUE, "the live side switches too:" + where);
                    float lag = (liveAt - pureAt) * step;
                    check(lag >= -1 && lag <= hyst + 2, "the live side switches within 24 dp of the pure rule's switch: " + lag + " px, band " + hyst + where);
                    switches++;
                    for (int x = from; x <= to; x++) {
                        if (Math.abs(x - pureAt) > hyst + 2) {
                            eq(RailPlace.grow(r, x, sy, area[0], area[1]), live[x - from]);
                            far++;
                        }
                    }
                    // The drop beyond the band on the side the sweep went to: the side it was on is the side the pure rule gives. It was x=1600, the middle of
                    // the car's screen, until the Quick tile's longer row put the switch itself there (quick-hub O5)
                    int drop = pureAt + step * Math.round(hyst + 4);
                    if (scale == 1f && drop >= from && drop <= to) {
                        eq(RailPlace.decision(u, r, drop, sy, area[0], area[1], g)[1], live[drop - from]);
                    }
                }
            }
        }
        check(switches >= 12 && far > 5000, "the sweeps cross the band: " + switches + " " + far);
    }

    static void arrowSettle() throws Exception {
        // refuter 262: what follow() hands to the turns on every frame, run: while a finger drags the rail the live side is applied (it is not left for the drop)
        int moved = 0;
        for (float density : DENSITIES) {
            for (float scale : SIZES) {
                RailLayout u = up(density, scale);
                RailLayout r = row(density, scale);
                float g = RailPlace.gap(density);
                float hyst = Theme.RAIL_SIDE_HYST_DP * density;
                int[] area = CAR;
                for (boolean isRow : new boolean[] {false, true}) {
                    RailLayout l = isRow ? r : u;
                    Rail x = new Rail();
                    int from = Math.round(isRow ? l.signCx[0] : RailPlace.topLimit(l, g));
                    int to = Math.round(isRow ? area[0] - (l.widthAt(0) - l.signCx[0]) : RailPlace.bottomLimit(l, area[1], g));
                    int curUp = RailLayout.DOWN;
                    int curRow = RailLayout.RIGHT;
                    for (int at = from; at <= to; at += 4) {
                        float sx = isRow ? at : area[0] * 0.2f;
                        float sy = isRow ? area[1] / 2f : at;
                        int[] want = RailPlace.decisionLive(curUp, curRow, u, r, sx, sy, area[0], area[1], g, hyst);
                        RailPlace.settle(x.turns, true, false, u, r, sx, sy, area[0], area[1], g, hyst);
                        x.clock.t += 16;
                        // the arc runs on its own clock; the side it is on is the one the live rule gave
                        curUp = want[0];
                        curRow = want[1];
                    }
                    for (int i = 0; i < 80; i++) {
                        x.clock.t += 16;
                        RailPlace.settle(x.turns, true, false, u, r, isRow ? to : area[0] * 0.2f, isRow ? area[1] / 2f : to, area[0], area[1], g, hyst);
                    }
                    // the finger is still down: the sides it is on are the live rule's, not the ones it started with
                    eq(curUp, x.turns.up.dir());
                    eq(curRow, x.turns.row.dir());
                    if (isRow ? curRow != RailLayout.RIGHT : curUp != RailLayout.DOWN) {
                        moved++;
                    }
                    // and with the finger up the pure rule decides, whatever side it was on
                    RailPlace.settle(x.turns, false, false, u, r, isRow ? to : area[0] * 0.2f, isRow ? area[1] / 2f : to, area[0], area[1], g, hyst);
                    for (int i = 0; i < 80; i++) {
                        x.clock.t += 16;
                        RailPlace.settle(x.turns, false, false, u, r, isRow ? to : area[0] * 0.2f, isRow ? area[1] / 2f : to, area[0], area[1], g, hyst);
                    }
                    int[] pure = RailPlace.decision(u, r, isRow ? to : area[0] * 0.2f, isRow ? area[1] / 2f : to, area[0], area[1], g);
                    eq(pure[0], x.turns.up.dir());
                    eq(pure[1], x.turns.row.dir());
                }
            }
        }
        check(moved >= 12, "the drag moves the side while the finger is down: " + moved);
    }

    static void arrowDrag() throws Exception {
        // S179 rows 5, 7, 8, 9, 10; S179a O2, O8: the arrow circles live during a drag, once per crossing, on the same arc; the list shuts at the start and comes back
        int arcs = 0;
        for (float scale : SIZES) {
            RailLayout u = up(1.5f, scale);
            RailLayout r = row(1.5f, scale);
            float g = GAP;
            float hyst = Theme.RAIL_SIDE_HYST_DP * 1.5f;
            int[] area = CAR;
            float sx = area[0] * 0.2f;
            // drag the sign from the top to the bottom with the list stored open and held shut: one arc, with the list shut, before the finger stops
            Rail x = new Rail();
            x.turns.start(true);
            x.turns.hold(true);
            boolean was = false;
            int started = 0;
            int startedAt = -1;
            float top = RailPlace.topLimit(u, g);
            float bottom = RailPlace.bottomLimit(u, area[1], g);
            int frames = 0;
            for (float sy = top; sy <= bottom; sy += 4) {
                int[] d = RailPlace.decisionLive(x.turns.up.dir(), x.turns.row.dir(), u, r, sx, sy, area[0], area[1], g, hyst);
                x.turns.decide(d[0], d[1], d[2], d[3]);
                x.clock.t += 16;
                check(!(x.turns.up.active() && x.motion.progress() > 0), "the arc runs with the list shut, never over an open one");
                check(!x.motion.target(), "the list stays shut during the drag");
                if (x.turns.up.active() && !was) {
                    started++;
                    startedAt = frames;
                }
                was = x.turns.up.active();
                frames++;
            }
            eq(1, started);
            check(startedAt < frames - 5, "the arc starts during the drag, not after it: " + startedAt + " of " + frames);
            arcs += started;
            // the finger holds still: the owner still decides on every frame, and the list stays shut until the drop
            for (int i = 0; i < 40; i++) {
                x.clock.t += 16;
                int[] d = RailPlace.decisionLive(x.turns.up.dir(), x.turns.row.dir(), u, r, sx, bottom, area[0], area[1], g, hyst);
                x.turns.decide(d[0], d[1], d[2], d[3]);
            }
            eq(RailLayout.UP, x.turns.up.dir());
            check(!x.motion.target() && x.motion.progress() == 0, "the list is still shut");
            // the drop: the pure rule; the arrow is already there, so no second arc; the list opens on that side
            int[] pure = RailPlace.decision(u, r, sx, bottom, area[0], area[1], g);
            eq(x.turns.up.dir(), pure[0]);
            x.turns.hold(false);
            x.turns.decide(pure[0], pure[1], pure[2], pure[3]);
            check(!x.turns.up.active(), "no second arc at the drop (O2)");
            x.run(Theme.RAIL_SLIDE_MS + 100, pure[0], pure[1]);
            eq(1f, x.motion.progress());
            // cross and cross back before the arc ends: it turns back along the same side
            Rail y = new Rail();
            y.turns.start(false);
            y.turns.hold(true);
            y.turns.decide(RailLayout.UP, RailLayout.RIGHT, 1, 1);
            y.clock.t += 100;
            float mid = y.turns.up.u();
            y.turns.decide(RailLayout.DOWN, RailLayout.RIGHT, -1, 1);
            eq(1, y.turns.up.side());
            near(mid, y.turns.up.u(), 1e-6, "no jump");
        }
        eq(SIZES.length, arcs);
        // a direction change with the list open waits for it to shut; a hold shuts it
        Rail w = new Rail();
        w.turns.start(true);
        w.turns.decide(RailLayout.UP, RailLayout.RIGHT, 1, 1);
        check(!w.turns.up.active(), "the list is open: the toggle waits for it");
        w.turns.hold(true);
        for (int i = 0; i < 100; i++) {
            w.clock.t += 16;
            w.turns.decide(RailLayout.UP, RailLayout.RIGHT, 1, 1);
            check(!(w.turns.up.active() && w.motion.progress() > 0), "turns only with the list shut");
        }
        eq(RailLayout.UP, w.turns.up.dir());
        w.turns.hold(false);
        w.run(Theme.RAIL_SLIDE_MS + 100, RailLayout.UP, RailLayout.RIGHT);
        eq(1f, w.motion.progress());
        // the row's mirror swaps only with the list shut, and the hold shuts it first (O7)
        Rail q = new Rail();
        q.style.snap(true);
        q.turns.start(true);
        q.turns.decide(RailLayout.DOWN, RailLayout.LEFT, 1, 1);
        check(!q.turns.row.active() && q.turns.row.dir() == RailLayout.RIGHT, "the row's list is open: the mirror waits");
        q.turns.hold(true);
        boolean mirrored = false;
        for (int i = 0; i < 100; i++) {
            q.clock.t += 16;
            q.turns.decide(RailLayout.DOWN, RailLayout.LEFT, 1, 1);
            check(!(q.turns.row.active() && q.motion.progress() > 0), "the mirror turns only with the list shut");
            mirrored |= q.turns.row.active();
        }
        check(mirrored && q.turns.row.dir() == RailLayout.LEFT, "and then it turns");
        // a hold on a rail whose list is stored shut changes nothing there
        Rail z = new Rail();
        z.turns.start(false);
        z.turns.hold(true);
        z.turns.hold(false);
        check(!z.turns.moving() && !z.motion.target(), "nothing opens");
        // the placer and the view, which a JVM cannot run (source pins)
        String placer = src("RailPlacer");
        String follow = between(placer, "void follow()", "private void place(");
        check(follow.contains("view.settleGrows(dragging, snapGrows, "), "the placer hands the decision, with whether a finger is down, to the view (arrowSettle runs what it does)");
        String settle = between(src("RailPlace"), "static void settle(", "static float[] bounds(");
        check(settle.contains("dragging ? decisionLive(turns.up.dir(), turns.row.dir(), ") && settle.contains(": decision("), "while the finger is down the live rule decides, from the side it is on");
        check(settle.contains("turns.decide(d[0], d[1], d[2], d[3]);") && settle.contains("turns.snap(d[0], d[1]);"), "its answer goes in as it is: no side negated or swapped");
        String hand = between(src("RailView"), "void settleGrows(", "}");
        check(hand.contains("RailPlace.settle(turns, dragging, snap, layout, rowLayout, ") && !hand.contains("if"), "the view hands every frame on, drag or not");
        check(!follow.contains("!dragging"), "no part of the decision waits for the drop");
        check(between(placer, "public void dragStart(", "public void dragMove(").contains("view.holdList(true);"), "the list shuts when the drag starts");
        String end = between(placer, "public void dragEnd(", "DisplayMetrics m = screen();");
        check(end.contains("view.holdList(false);"), "and comes back when it ends, for a cancel as well");
        check(end.indexOf("view.holdList(false);") < end.indexOf("apply(placed);"), "before the place is applied");
        check(between(src("RailView"), "void holdList(", "}").contains("turns.hold(on);"), "the view hands it to the turns");
        check(between(src("RailTurns"), "private void advance() {", "/** How a style shows").contains("&& !held"), "a held list stays shut");
        // refuter 229's missed plants: the arrow's turn, its side and the order of the pose are the layout's, passed on as they are
        String view = src("RailView");
        check(view.contains("double degrees = pose[2];"), "the arrow is turned by the pose");
        check(view.contains("float cx = row ? pose[0] : pose[1];") && view.contains("float cy = row ? pose[1] : pose[0];"), "the pose is not mirrored");
    }

    static void slideTime() throws Exception {
        // S178 (S179a O5): Slide.active() is time, from the set that changes the target until the scaled span has run; snap() ends it at once
        for (Theme.Timing timing : Theme.Timing.values()) {
            Clock c = new Clock();
            Anim.Slide s = new Anim.Slide(c, timing);
            check(!s.active(), "idle " + timing);
            s.set(true);
            check(s.active(), "active the moment it is set, with no time gone " + timing);
            c.t += timing.ms - 1;
            check(s.active(), "still active one ms before the span ends " + timing);
            c.t += 1;
            check(!s.active(), "over when the span has run " + timing);
            eq(1f, s.progress());
            // a reversal runs over the span times the distance left
            s.set(false);
            c.t += timing.ms / 4;
            float p = s.progress();
            s.set(true);
            long len = Math.round(timing.ms * (1 - p));
            check(s.active(), "active at once after the turn-back " + timing);
            c.t += len - 2;
            check(s.active(), "a little left " + timing);
            c.t += 3;
            check(!s.active(), "ended on the scaled span " + timing);
            // snap ends it at once, either way
            s.set(false);
            c.t += 1;
            check(s.active(), "on its way " + timing);
            s.snap(false);
            check(!s.active() && s.progress() == 0f, "snap to the target ends it " + timing);
            s.set(true);
            c.t += 1;
            s.snap(false);
            check(!s.active() && s.progress() == 0f && !s.target(), "snap to the other end ends it " + timing);
            // the same target again starts nothing
            s.set(false);
            check(!s.active(), "the same target again " + timing);
        }
        Anim.Slide plain = new Anim.Slide(new Clock());
        plain.set(true);
        check(plain.active(), "the default timing too");
        String slide = between(src("Anim"), "static final class Slide {", "/** A place in pixels");
        check(slide.contains("clock.now() - start < run"), "active is the clock's, not the value's");
        check(!slide.contains("return progress() != (open ? 1 : 0);"), "no value-based active in the slide");
    }

    static void styleCrossfadeTime() throws Exception {
        // S178: the style and the direction decided in the same millisecond: no arc during the crossfade, one after it (a 0 ms advance; the 1 ms case is in turnSequence)
        for (boolean toRow : new boolean[] {true, false}) {
            Rail x = new Rail();
            x.turns.start(false);
            x.style.snap(!toRow);
            x.turns.snap(toRow ? RailLayout.DOWN : RailLayout.UP, toRow ? RailLayout.RIGHT : RailLayout.LEFT);
            x.style.set(toRow);
            int up = toRow ? RailLayout.UP : RailLayout.DOWN;
            int rw = toRow ? RailLayout.LEFT : RailLayout.RIGHT;
            x.frame(up, rw);
            check(!x.turns.up.active() && !x.turns.row.active(), "no arc in the same millisecond");
            check(x.turns.turning() && x.turns.moving(), "the turn waits and frames run");
            int frames = 0;
            for (int i = 0; i < 200; i++) {
                x.clock.t += 16;
                x.frame(up, rw);
                check(!(x.style.active() && (x.turns.up.active() || x.turns.row.active())), "never an arc and a crossfade together: " + i);
                if (!x.style.active() && (toRow ? x.turns.row : x.turns.up).active()) {
                    frames++;
                }
            }
            check(frames > 5, "the arc runs after the crossfade: " + frames);
            check(!x.turns.moving(), "and then it is over");
        }
        String advance = between(src("RailTurns"), "private void advance() {", "/** How a style shows");
        check(advance.contains("style.active()"), "the crossfade is the style's time");
        check(!advance.contains("s < 1") && !advance.contains("s > 0"), "the style's value does not decide that a crossfade runs");
    }

    static void nudgeHold() throws Exception {
        // S183: one nudge per hold, 260 ms, out and back, peak at the token; drawn only
        check(Theme.RAIL_NUDGE_MS == 260 && Theme.RAIL_NUDGE_SCALE == 1.28f, "the tokens");
        eq(Theme.RAIL_NUDGE_MS, Theme.Timing.RAIL_NUDGE.ms);
        // S183e: the peak is min(1.28, the largest scale at which the nudged ring stays inside the window); the glow may be clipped
        StringBuilder table = new StringBuilder();
        // S183f: the shake look counts: the ring and the shake, both grown with the head, stay inside
        WarningLook shake = WarningLook.builder().size(WarningLook.Size.SIGN).motion(WarningLook.Motion.SHAKE).build();
        float lowest = 9;
        float lowestShake = 9;
        for (WarningLook look : new WarningLook[] {WarningLook.DEFAULT, shake}) {
            for (float density : DENSITIES) {
                for (float scale : SIZES) {
                    for (boolean isRow : new boolean[] {false, true}) {
                        RailLayout l = isRow ? row(density, scale) : up(density, scale);
                        float d = SignRenderer.diameterOf(l.signBox[0]);
                        float reach = d * Theme.SCALE_SIGN * Theme.RING_OUTER + SignRenderer.shakeAmp(look, d);
                        float peak = RailMotion.nudgePeak(l, look);
                        float grown = peak * reach;
                        String at = (look == shake ? " shake" : " plain") + " at " + density + " x " + scale + (isRow ? " row" : " upright");
                        check(peak >= 1f && peak <= Theme.RAIL_NUDGE_SCALE + 1e-6f, "the peak is between 1 and the token" + at);
                        check(grown <= l.signCy[0] + 1e-3, "the grown ring and shake fit above the sign" + at);
                        check(grown <= l.width / 2 + 1e-3, "and beside it" + at);
                        check(l.signCy[0] + grown <= l.windowHeightAt(0) + 1e-3, "and below it" + at);
                        float room = Math.min(Math.min(l.signCy[0], l.width / 2), l.windowHeightAt(0) - l.signCy[0]);
                        if (Theme.RAIL_NUDGE_SCALE * reach <= room) {
                            eq(Theme.RAIL_NUDGE_SCALE, peak);
                        } else {
                            near(room / reach, peak, 1e-4, "the cap is the fit" + at);
                        }
                        // the drawn path, at the half way of a nudge with this peak: a peak below the token is what is drawn
                        Clock dc = new Clock();
                        RailMotion dm = new RailMotion(dc);
                        dm.nudge();
                        dc.t = 1000 + Theme.RAIL_NUDGE_MS / 2;
                        float drawn = dm.nudgeScale(peak);
                        near(peak, drawn, 1e-4, "the drawn scale reaches the fitted peak" + at);
                        check(drawn * reach <= room + 1e-3, "Larger + shake + over the limit + hold stays inside" + at);
                        if (look == shake) {
                            lowestShake = Math.min(lowestShake, peak);
                        } else {
                            lowest = Math.min(lowest, peak);
                        }
                        table.append(at).append(" -> ").append(peak).append((char) 10);
                    }
                }
            }
        }
        check(lowestShake < lowest && lowestShake < Theme.RAIL_NUDGE_SCALE, "with the shake the peak is lower: " + lowestShake + " against " + lowest);
        System.out.println("nudge peak by size:" + (char) 10 + table);
        System.out.println("lowest peak without shake " + lowest + ", with shake " + lowestShake);
        check(src("RailView").contains("motion.nudgeScale(RailMotion.nudgePeak(l, signOf(l, 0).look))"), "the view draws the nudge with the fitted peak (source pin; the drawing itself is a car check)");
        Clock c = new Clock();
        RailMotion m = new RailMotion(c);
        eq(1f, m.nudgeScale());
        check(!m.nudging(), "nothing before a hold");
        m.nudge();
        check(m.nudging(), "it starts the frame the hold is recognised");
        eq(1f, m.nudgeScale());
        float prev = 1f;
        float peak = 1f;
        long peakAt = -1;
        for (long t = 0; t <= Theme.RAIL_NUDGE_MS; t++) {
            c.t = 1000 + t;
            float k = m.nudgeScale();
            check(k >= 1f - 1e-6f && k <= Theme.RAIL_NUDGE_SCALE + 1e-6f, "never outside 1 and the peak at " + t);
            if (t * 2 <= Theme.RAIL_NUDGE_MS) {
                check(k >= prev - 1e-6f, "out at " + t);
            } else {
                check(k <= prev + 1e-6f, "and back at " + t);
            }
            if (k > peak) {
                peak = k;
                peakAt = t;
            }
            prev = k;
        }
        near(Theme.RAIL_NUDGE_SCALE, peak, 1e-4, "the peak");
        check(Math.abs(peakAt - Theme.RAIL_NUDGE_MS / 2) <= 1, "half way: " + peakAt);
        // ease out then ease in: a quarter of the way is already past half of the rise; three quarters in it is still above half (it falls slowly first)
        c.t = 1000 + Theme.RAIL_NUDGE_MS / 4;
        check(m.nudgeScale() - 1 > (Theme.RAIL_NUDGE_SCALE - 1) * 0.5, "ease out");
        c.t = 1000 + 3 * Theme.RAIL_NUDGE_MS / 4;
        check(m.nudgeScale() - 1 > (Theme.RAIL_NUDGE_SCALE - 1) * 0.5, "ease in: slow at first, so past half of the fall is still above half of the rise");
        c.t = 1000 + Theme.RAIL_NUDGE_MS;
        check(!m.nudging() && m.nudgeScale() == 1f, "over at 260 ms: no frame, plain size");
        c.t += 500;
        eq(1f, m.nudgeScale());
        // it is a drawing only: the list, its target and its progress are not touched
        RailMotion list = new RailMotion(c);
        list.start(true);
        list.nudge();
        c.t += 50;
        check(list.target() && list.progress() == 1f && !list.moving(), "the list is as it was");
        // frames follow the nudge and nothing else, and not while a tab
        String view = src("RailView");
        check(view.contains("|| !hidden && motion.nudging();"), "frames run while it nudges, and not on a tab");
        // when: the hold is recognised, once, after the drag begins (which first snaps an arc to its end); never on a tap, a move or the drag
        String hold = between(view, "public void run() {", "RailView(Context");
        eq(1, count(view, "motion.nudge()"));
        check(hold.contains("motion.nudge();"), "the call is in the hold");
        check(hold.indexOf("host.dragStart(lastX, lastY);") < hold.indexOf("motion.nudge();"), "after the drag begins");
        check(hold.contains("if (!hidden)"), "a tab has no head to nudge");
        String touch = between(view, "public boolean onTouchEvent", "void release()");
        check(!touch.contains("nudge"), "no nudge from a down, a move, a tap or a cancel");
        check(count(src("RailPlacer"), "nudge") == 0 && count(src("RailDragSession"), "nudge") == 0 && count(src("RailPlace"), "nudge") == 0, "the stored place and the places never see it");
        check(!between(view, "private int touchTarget(", "private void endTouch()").contains("nudge"), "the touch areas do not move");
        // how it is drawn: the head (sign, icons, arrow) about the sign's centre; not the list
        String draw = between(view, "private void drawStyle(", "/** What the list holds");
        check(draw.contains("motion.nudgeScale(RailMotion.nudgePeak(l, signOf(l, 0).look))"), "scaled by the motion's scale");
        eq(3, count(draw, "c.scale("));
        check(draw.contains("anchorX - r[0]") && draw.contains("anchorY - r[1]"), "about the sign's centre");
        check(!draw.substring(draw.indexOf("if (open > 0) {"), draw.lastIndexOf("c.save();", draw.indexOf("chevron(c, l, open, turn);"))).contains("scale("), "the list is not scaled");
        String nudge = between(src("RailMotion"), "void nudge()", "float nudgeScale()");
        check(!nudge.contains("slide"), "the nudge leaves the list alone");
    }

    /* ---------------------------------------------------------------- X1, X1a: the drag window */

    /** The car profile's free area (1600 x 849 dp at 1.333 px/dp) and the display (2133 x 1333). */
    private static final int[][] DRAG_AREAS = {{2133, 1132, 0, 201}, {2133, 1333, 0, 0}};
    private static final float DRAG_DENSITY = 1.333f;

    /** One drag, frame by frame, as RailPlacer.follow() does it: the grown-only union, then the window for where the sign is. */
    private static final class Dw {
        final Rig r;
        final RailLayout mirror;
        final Rail rail = new Rail();
        final Set<String> sizes = new HashSet<>();
        final Set<String> old = new HashSet<>();
        int[] u;
        int free;
        int clamped;
        int arcs;
        private boolean wasActive;

        Dw(Rig r, float scale) {
            this.r = r;
            mirror = rowMirror(r.density, scale);
            rail.turns.start(false);
            rail.turns.hold(true);
        }

        /** The finger at a point of the free area; returns the window {x, y, width, height}. */
        int[] at(double x, double y) {
            r.finger(x, y);
            float sx = r.s.x();
            float sy = r.s.y();
            // the owner decides the arrow's side live, one frame at a time, as the drag does (X1d)
            rail.clock.t += 16;
            RailPlace.settle(rail.turns, true, false, r.up, r.row, sx, sy, r.area[0], r.area[1], r.gap(), Theme.RAIL_SIDE_HYST_DP * r.density);
            if (rail.turns.up.active() && !wasActive) {
                arcs++;
            }
            wasActive = rail.turns.up.active();
            u = RailPlace.dragUnion(r.up, r.row, mirror, Theme.RAIL_DRAG_NUDGE_MAX, u);
            int[] w = RailPlace.dragWindow(u, sx, sy, r.area[0], r.area[1]);
            sizes.add(w[2] + "x" + w[3]);
            int[] c = RailPlace.crop(RailPlace.bounds(r.s.row() ? 1 : 0, 0, r.up, rail.turns.up, r.row, rail.turns.row, sx, sy, true), r.area[0], r.area[1]);
            old.add(c[2] + "x" + c[3]);
            check(w[0] >= 0 && w[1] >= 0 && w[0] + w[2] <= r.area[0] && w[1] + w[3] <= r.area[1], "the window is inside the visible area: " + Arrays.toString(w));
            check(sx >= w[0] && sx <= w[0] + w[2] && sy >= w[1] && sy <= w[1] + w[3], "the sign is inside the window");
            check(sx >= 0 && sx <= r.area[0] && sy >= 0 && sy <= r.area[1], "the sign is inside the visible area");
            boolean loose = w[0] == Math.round(sx) + u[0] && w[1] == Math.round(sy) + u[1];
            if (loose) {
                free++;
                for (RailLayout l : new RailLayout[] {r.up, r.row, mirror}) {
                    for (int dir : l.isRow() ? new int[] {RailLayout.LEFT, RailLayout.RIGHT} : new int[] {RailLayout.UP, RailLayout.DOWN}) {
                        float[] h = RailPlace.rect(l, 0, dir, sx, sy);
                        float n = Theme.RAIL_DRAG_NUDGE_MAX;
                        float left = sx + (h[0] - sx) * n;
                        float top = sy + (h[1] - sy) * n;
                        float right = sx + (h[0] + h[2] - sx) * n;
                        float bottom = sy + (h[1] + h[3] - sy) * n;
                        check(left >= w[0] - 0.51 && top >= w[1] - 0.51 && right <= w[0] + w[2] + 0.51 && bottom <= w[1] + w[3] + 0.51,
                                "the head at the largest nudge is inside the window: " + Arrays.toString(w) + " head " + left + "," + top + "," + right + "," + bottom);
                    }
                }
            } else {
                clamped++;
            }
            return w;
        }
    }

    private static Dw dragRig(int snap, int[] area, float scale, float left, float top, boolean rowNow) {
        Rig r = new Rig(DRAG_DENSITY, scale, area);
        r.start(snap, left, top, rowNow);
        return new Dw(r, scale);
    }

    static void dragWindowCrossing() throws Exception {
        // X-C1, X-C2, X-C6, X-C8, X-C10, X-C11, X-C16: one size for the whole drag, the sign under the finger, fractional steps at 1.333 px/dp
        int arcs = 0;
        int oldResized = 0;
        for (int[] area : DRAG_AREAS) {
            for (float scale : SIZES) {
                for (float step : new float[] {0.8f, 1.0f, 1.4f, 0.37f}) {
                    float px = step * DRAG_DENSITY;
                    // across the middle, back and forth, 480 frames, upright, the sign grabbed where it stands
                    Dw d = dragRig(Options.SNAP_OFF, area, scale, area[0] * 0.3f, area[1] * 0.4f, false);
                    double x = area[0] * 0.3 + d.r.up.signCx[0];
                    double y = area[1] * 0.4 + d.r.up.signCy[0];
                    double dir = 1;
                    for (int i = 0; i < 480; i++) {
                        x += dir * px;
                        if (x > area[0] * 0.7 || x < area[0] * 0.3) {
                            dir = -dir;
                        }
                        d.at(x, y);
                        near(x, d.r.s.x(), 1.01, "the sign's centre follows the finger across");
                    }
                    eq(1, d.sizes.size());
                    check(d.free > 400, "the drag in the middle is not held at an edge: " + d.free);
                    arcs += d.arcs;
                    oldResized += d.old.size() > 1 ? 1 : 0;
                    // down the middle (the list opens the other way over the crossing), the same
                    Dw v = dragRig(Options.SNAP_OFF, area, scale, area[0] * 0.5f, area[1] * 0.2f, false);
                    x = area[0] * 0.5 + v.r.up.signCx[0];
                    for (double yy = area[1] * 0.2; yy < area[1] * 0.8; yy += px) {
                        v.at(x, yy + v.r.up.signCy[0]);
                    }
                    eq(1, v.sizes.size());
                    oldResized += v.old.size() > 1 ? 1 : 0;
                    // X-C10: with snap All the style flips on the way to the top and back: still one size
                    Dw s = dragRig(Options.SNAP_ALL, area, scale, area[0] * 0.4f, area[1] * 0.3f, false);
                    int flips = 0;
                    boolean was = false;
                    double sx0 = area[0] * 0.4 + s.r.up.signCx[0];
                    for (int i = 0; i < 160; i++) {
                        s.at(sx0, area[1] * 0.3 + s.r.up.signCy[0] - i * px * 2);
                        flips += s.r.s.row() != was ? 1 : 0;
                        was = s.r.s.row();
                    }
                    for (int i = 0; i < 160; i++) {
                        s.at(sx0, i * px * 2);
                        flips += s.r.s.row() != was ? 1 : 0;
                        was = s.r.s.row();
                    }
                    check(flips >= 1, "the style flipped during the drag: " + flips);
                    eq(1, s.sizes.size());
                }
            }
        }
        check(arcs >= DRAG_AREAS.length * SIZES.length, "the arrow circled on the crossings: " + arcs);
        check(oldResized > 0, "the scenario would have resized the old window (the test can see the fault): " + oldResized);
        // X-C6: the flat row dragged along its edge keeps one size too
        for (int[] area : DRAG_AREAS) {
            Dw f = dragRig(Options.SNAP_ALL, area, 1f, area[0] * 0.3f, 0, true);
            for (double fx = area[0] * 0.2; fx < area[0] * 0.9; fx += 1.1 * DRAG_DENSITY) {
                f.at(fx, 2);
            }
            eq(1, f.sizes.size());
        }
    }

    static void dragWindowEdges() throws Exception {
        // X-C3: along the top, the bottom, the left and the right, and into the four corners: one size, the window stays inside the visible
        // area, the sign moves inside it and never leaves the area
        for (int[] area : DRAG_AREAS) {
            for (float scale : SIZES) {
                for (int snap : new int[] {Options.SNAP_OFF, Options.SNAP_ALL}) {
                    Dw d = dragRig(snap, area, scale, area[0] * 0.4f, area[1] * 0.4f, false);
                    double mx = area[0] * 0.4 + d.r.up.signCx[0];
                    double my = area[1] * 0.4 + d.r.up.signCy[0];
                    double step = 1.3 * DRAG_DENSITY;
                    for (double y : new double[] {-60, area[1] + 60}) {
                        for (double x = -60; x <= area[0] + 60; x += step) {
                            d.at(x, y);
                        }
                    }
                    for (double x : new double[] {-60, area[0] + 60}) {
                        for (double y = -60; y <= area[1] + 60; y += step) {
                            d.at(x, y);
                        }
                    }
                    for (double[] c : new double[][] {{-60, -60}, {area[0] + 60, -60}, {-60, area[1] + 60}, {area[0] + 60, area[1] + 60}, {mx, my}}) {
                        for (int i = 0; i < 10; i++) {
                            d.at(c[0], c[1]);
                        }
                    }
                    eq(1, d.sizes.size());
                    check(d.clamped > 0, "the window met the edges: " + d.clamped);
                    if (snap == Options.SNAP_OFF) {
                        // the old path cropped the window to the visible area on moves near an edge
                        check(d.old.size() > 1, "the old window resized along the edges (the test can see the fault)");
                    }
                }
            }
        }
    }

    static void dragWindowGrowOnly() throws Exception {
        // X1a: the size is whole pixels, holds the head on either side in every style at the largest nudge, and only grows; a layout change
        // mid-drag grows it at most once and nothing shrinks it (X-C15)
        for (float scale : SIZES) {
            RailLayout u = RailLayout.of(DRAG_DENSITY, scale, true, true, Options.OSM);
            RailLayout r = RailLayout.rowOf(DRAG_DENSITY, scale, true, true, Options.OSM);
            RailLayout m = RailLayout.rowMirrorOf(DRAG_DENSITY, scale, true, true, Options.OSM);
            int[] a = RailPlace.dragUnion(u, r, m, Theme.RAIL_DRAG_NUDGE_MAX, null);
            check(a[0] < 0 && a[1] < 0 && a[0] + a[2] > 0 && a[1] + a[3] > 0, "the sign's centre is inside it");
            int[] plain = RailPlace.dragUnion(u, r, m, 1f, null);
            check(a[2] > plain[2] && a[3] > plain[3], "the nudge makes it bigger than the heads alone");
            eq(Arrays.toString(a), Arrays.toString(RailPlace.dragUnion(u, r, m, Theme.RAIL_DRAG_NUDGE_MAX, a)));
            int changes = 0;
            int[] prev = a;
            boolean[][] sources = {{false, false}, {true, false}, {false, true}, {true, true}, {false, false}, {true, true}};
            for (boolean[] s : sources) {
                for (int hud : new int[] {Options.OSM, Options.CAR}) {
                    RailLayout nu = RailLayout.of(DRAG_DENSITY, scale, s[0], s[1], hud);
                    RailLayout nr = RailLayout.rowOf(DRAG_DENSITY, scale, s[0], s[1], hud);
                    RailLayout nm = RailLayout.rowMirrorOf(DRAG_DENSITY, scale, s[0], s[1], hud);
                    int[] own = RailPlace.dragUnion(nu, nr, nm, Theme.RAIL_DRAG_NUDGE_MAX, null);
                    int[] next = RailPlace.dragUnion(nu, nr, nm, Theme.RAIL_DRAG_NUDGE_MAX, prev);
                    check(next[0] <= prev[0] && next[1] <= prev[1] && next[0] + next[2] >= prev[0] + prev[2] && next[1] + next[3] >= prev[1] + prev[3], "never smaller");
                    check(next[0] <= own[0] && next[1] <= own[1] && next[0] + next[2] >= own[0] + own[2] && next[1] + next[3] >= own[1] + own[3], "holds the new layout whole");
                    changes += Arrays.equals(next, prev) ? 0 : 1;
                    prev = next;
                }
            }
            check(changes <= 3, "a few grows at most, never a shrink: " + changes);
            int[] last = prev;
            for (boolean[] s : sources) {
                RailLayout nu = RailLayout.of(DRAG_DENSITY, scale, s[0], s[1], Options.OSM);
                RailLayout nr = RailLayout.rowOf(DRAG_DENSITY, scale, s[0], s[1], Options.OSM);
                RailLayout nm = RailLayout.rowMirrorOf(DRAG_DENSITY, scale, s[0], s[1], Options.OSM);
                eq(Arrays.toString(last), Arrays.toString(RailPlace.dragUnion(nu, nr, nm, Theme.RAIL_DRAG_NUDGE_MAX, last)));
            }
            // a swap to a bigger layout grows once, and the next frame with the same layout changes nothing
            RailLayout small = RailLayout.of(DRAG_DENSITY, scale, false, false, Options.OSM);
            RailLayout smallRow = RailLayout.rowOf(DRAG_DENSITY, scale, false, false, Options.OSM);
            RailLayout smallMirror = RailLayout.rowMirrorOf(DRAG_DENSITY, scale, false, false, Options.OSM);
            int[] s0 = RailPlace.dragUnion(small, smallRow, smallMirror, Theme.RAIL_DRAG_NUDGE_MAX, null);
            int[] s1 = RailPlace.dragUnion(u, r, m, Theme.RAIL_DRAG_NUDGE_MAX, s0);
            eq(Arrays.toString(s1), Arrays.toString(RailPlace.dragUnion(u, r, m, Theme.RAIL_DRAG_NUDGE_MAX, s1)));
        }
        // a size step that changes mid-drag is the one change that does make a layout bigger or smaller: the window grows with it and never shrinks back
        for (float from : SIZES) {
            for (float to : SIZES) {
                int[] was = RailPlace.dragUnion(up(DRAG_DENSITY, from), row(DRAG_DENSITY, from), rowMirror(DRAG_DENSITY, from), Theme.RAIL_DRAG_NUDGE_MAX, null);
                int[] now = RailPlace.dragUnion(up(DRAG_DENSITY, to), row(DRAG_DENSITY, to), rowMirror(DRAG_DENSITY, to), Theme.RAIL_DRAG_NUDGE_MAX, was);
                int[] own = RailPlace.dragUnion(up(DRAG_DENSITY, to), row(DRAG_DENSITY, to), rowMirror(DRAG_DENSITY, to), Theme.RAIL_DRAG_NUDGE_MAX, null);
                check(now[0] <= was[0] && now[1] <= was[1] && now[0] + now[2] >= was[0] + was[2] && now[1] + now[3] >= was[1] + was[3], "never smaller: " + from + " to " + to);
                check(now[0] <= own[0] && now[1] <= own[1] && now[0] + now[2] >= own[0] + own[2] && now[1] + now[3] >= own[1] + own[3], "holds the new layout whole");
                eq(to > from, !Arrays.equals(was, now));
            }
        }
        // the position is rounded, never the size: fractional anchors give the same width and height
        int[] u = RailPlace.dragUnion(up(DRAG_DENSITY, 1f), row(DRAG_DENSITY, 1f), rowMirror(DRAG_DENSITY, 1f), Theme.RAIL_DRAG_NUDGE_MAX, null);
        for (int i = 0; i < 1000; i++) {
            float fx = 700 + i * 0.37f;
            float fy = 500 + i * 0.53f;
            int[] w = RailPlace.dragWindow(u, fx, fy, 2133, 1132);
            eq(u[2], w[2]);
            eq(u[3], w[3]);
        }
    }

    static void dragWindowListShut() throws Exception {
        // X-C4, X-C9: a drag that starts with the list open snaps it shut at once, in both directions, with no slide for a window to follow
        for (int grow : new int[] {RailLayout.DOWN, RailLayout.UP}) {
            Rail x = new Rail();
            x.turns.start(false);
            x.run(Theme.RAIL_SLIDE_MS + 100, grow, RailLayout.RIGHT);
            x.turns.open(true);
            x.run(Theme.RAIL_SLIDE_MS + 100, grow, RailLayout.RIGHT);
            check(x.motion.progress() == 1f && x.motion.target() && x.turns.up.dir() == grow, "the list is open, on the side asked");
            x.turns.hold(true);
            check(x.motion.progress() == 0f && !x.motion.target() && !x.motion.moving(), "shut in the same call: no close animation");
            for (int i = 0; i < 40; i++) {
                x.clock.t += 16;
                x.turns.decide(grow, RailLayout.RIGHT, 1, 1);
                eq(0f, x.motion.progress());
            }
            // the drop opens it again, sliding, as today
            x.turns.hold(false);
            check(x.motion.target() && x.motion.moving(), "it opens again after the drop");
        }
        // a stored shut list is left alone
        Rail z = new Rail();
        z.turns.start(false);
        z.turns.hold(true);
        check(!z.motion.target() && z.motion.progress() == 0f, "still shut");
        // the drop: the window is today's bounds, smaller than the drag's, in one update (X-C5, X-C12)
        for (float scale : SIZES) {
            RailLayout u = up(DRAG_DENSITY, scale);
            RailLayout r = row(DRAG_DENSITY, scale);
            Rail t = new Rail();
            t.turns.start(false);
            int[] un = RailPlace.dragUnion(u, r, rowMirror(DRAG_DENSITY, scale), Theme.RAIL_DRAG_NUDGE_MAX, null);
            int[] c = RailPlace.crop(RailPlace.bounds(0, 0, u, t.turns.up, r, t.turns.row, 900, 600, true), 2133, 1132);
            check(c[2] < un[2] && c[3] < un[3], "the settled window is smaller than the drag's: " + Arrays.toString(c) + " against " + Arrays.toString(un));
        }
    }

    static void dragWindowWiring() throws Exception {
        String placer = src("RailPlacer");
        String view = src("RailView");
        String follow = between(placer, "void follow()", "private void place(");
        // X-C7: the hidden tab's own window is placed before the drag window comes in
        check(follow.indexOf("if (view.isHidden())") >= 0 && follow.indexOf("dragUnion") > follow.indexOf("return;\n        }"), "the tab keeps its own 76 x 120 window");
        // one decision, "a finger drags", gives the window its one size; the frame uses the pure function
        check(follow.contains("dragUnion = dragging ? view.dragUnion(dragUnion) : null;"), "the union is the drag's alone, grown from the one before");
        check(follow.contains("int[] r = view.frame(s[0], s[1] + pushed, a[0], a[1], dragUnion);"), "frame() is given the union");
        check(follow.indexOf("dragUnion = dragging") < follow.indexOf("view.frame("), "the union is worked out for the frame it sizes");
        String frame = between(view, "int[] frame(float sx, float sy, int areaW, int areaH, int[] drag) {", "return r;");
        check(frame.contains("drag != null ? RailPlace.dragWindow(drag, sx, sy, areaW, areaH) : RailPlace.crop(bounds(sx, sy, true), areaW, areaH);"),
                "while dragging frame() calls the pure function, never the crop");
        eq(1, count(frame, "RailPlace.crop("));
        check(between(view, "int[] dragUnion(int[] prev) {", "}").contains("bounds(0, 0, true)") && frame.contains("invalidate();"), "tight grow-only drag window and redraw when sliding inside a clamped edge window");
        check(count(src("Theme"), "RAIL_DRAG_NUDGE_MAX = 1.30f;") == 1, "the bound is the token, 1.30");
        // X-C13: the hold alone gives the drag window, in the same frame, after the list is shut and the place is known
        String start = between(placer, "public void dragStart(", "public void dragMove(");
        check(start.indexOf("view.holdList(true);") > 0 && start.indexOf("session.pressed(") > start.indexOf("RailDragSession.begin("), "the session is made first");
        check(start.lastIndexOf("follow();") > start.indexOf("session.pressed(") && count(start, "follow();") == 1, "dragStart updates the frame itself, after the session exists");
        // X-C5, X-C12, X-C14: a drop, a cancel and a fling to hide end the drag in one place, before anything is applied
        String end = between(placer, "public void dragEnd(", "apply(prefs.options());\n    }");
        check(end.contains("dragging = false;\n        dragUnion = null;"), "the drag is over: the union goes with it");
        check(end.indexOf("dragUnion = null;") < end.indexOf("if (cancelled) {") && end.indexOf("dragUnion = null;") < end.indexOf("apply(placed);"), "for a cancel as well, before the place is applied");
        check(end.indexOf("dragUnion = null;") < end.indexOf("prefs.setTab("), "and for a fling to hide");
        eq(1, count(placer, "dragUnion = null;"));
        // X-C17: the quick button keeps using the settled frame, not the window that is placed
        check(follow.contains("int[] settled = view.settledFrame();") && follow.contains("rect[i] = settled[i];"), "the quick button's rectangle is the settled one");
        check(between(view, "int[] settledFrame() {", "/** Asks for").contains("bounds(anchorX, anchorY, false)"), "worked out from the bounds at rest");
        // the list snaps shut at the start of a drag, in the turns' own hold
        check(between(src("RailTurns"), "void hold(boolean on) {", "/** The list's stored state. */").contains("if (on) {\n            motion.shut();"), "hold(true) shuts the list at once");
        check(between(src("RailMotion"), "void shut() {", "}").contains("slide.snap(false);"), "with no slide");
        // no new window flag, permission or size rule: placeRail is the one call that moves the window
        eq(1, count(between(placer, "private void place(", "/** A tap on the toggle"), "window.placeRail("));
    }
}
