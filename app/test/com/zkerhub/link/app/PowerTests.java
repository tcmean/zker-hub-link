package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain-JVM tests for the power bar (DECISIONS power-bar D3, D4, bucket power-bar). The rows are D3's case table 1 to 14, the twelve attacks of
 * refuter 03 (r3-1 to r3-12) and D4's rulings; each test name starts with its row ids. What the views and the windows only wire is pinned in the
 * source; the rows only a car or a screen can show are listed in the builder report.
 */
public final class PowerTests {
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
        run("D3 1 2 3 6 r3-4 r3-5: the readings mean 0 for the parked value, errors and non-numbers; half and over scale; no divide by zero", PowerTests::depths);
        run("D5 r5: every look key reaches sameAs, so a look change reaches the open HUD window", PowerTests::lookSameAs);
        run("D3 4 r3-3 D4: regeneration is the exact integer codes 0x24010115/16/17 and 0x2401010A/B/C; every other code, a float collapse and junk are none", PowerTests::regenCodes);
        run("D3 5 D4: with the brake switch on the band is the brake depth over Full regen at; off, a full band; the default scale is 20", PowerTests::brakeScale);
        run("D7 R1-R5: the regen band is the Regen length (default 30) while the car regenerates, any of the six codes; the brake share is scaled to it; Reset restores it", PowerTests::regenLength);
        run("D3 14 r3-12: smoothing eases on elapsed time, never past the value, two steps equal one; off jumps", PowerTests::smoothing);
        run("D3 9 1 2 3: the bands start at the centre, acceleration right or up, regeneration left or down, never past the ends", PowerTests::bands);
        run("D3 style: segmented cells tile the bar, light from the centre and a share under the zero share lights none; corners and track opacity", PowerTests::cells);
        run("D6a C1-C5 C12 C14 C20: a share under the zero share is 0 in both styles; a cell needs the rounded share; the feed zeroes the target before the smoothing", PowerTests::zeroShare);
        run("D31a: a stepped bar or LED strip redraws when a drawn cell colour moves with the level, not only when a lit count does", PowerTests::steppedColour);
        run("D31a: through the real feed and glide, a one-side look restarts from 0 only when the drawn side changes, at every smoothing and Show", PowerTests::oneSideGlide);
        run("D6a C5 C18: a release reaches exactly 0 in finite polls; the smoothing lands within the snap; segmented redraws by lit count", PowerTests::easeSnap);
        run("D6a C6-C8 C19 C21: the glide is linear over the glide time on one clock, ends by time on the exact target, restarts from the drawn value, no stall", PowerTests::glide);
        run("D6a C9 C10: a stop is 0 at once with no frame request, a reading of 0 glides, a reshow snaps", PowerTests::glideStop);
        run("D6a C10 C11 C13 C15-C18 source pins: frames from Anim.Frames only, none while hidden, detached, dropped or stopped, previews at once, the HUD invalidates the bar's box", PowerTests::drawWiring);
        run("D3 6 r3-1 r3-6: the feed reads the two or three readings through the one door, one timer, started once, stopped on every end, brake only when on", PowerTests::feed);
        run("D3 14 r3-7: smoothing runs on the feed's clock and stop forgets it; the first reading after a start is taken as it is", PowerTests::feedSmoothing);
        run("D3 10 11 12 r3-6 r3-7 D4 sleep: both places off, a sleeping screen and hidden everything draw nothing and poll nothing; one place on polls", PowerTests::wanted);
        run("D3 7 r3-9 r3-10: the floating box stays inside the free area for every area, size and orientation, and a stored place survives a different area", PowerTests::floatingBox);
        run("D3 7 r3-9 D4: the floating window is exactly the bar's box, touchable, no window flag 128, long-press drag, a tap is the host's (C1), no keep-out", PowerTests::floatingWindow);
        run("D3 8 r3-11 D4: the HUD box is inside the area and off the car's boxes for every mode, orientation and size", PowerTests::hudBoxSweep);
        run("D3 8 r3-11: a drag on the Layout page stores one place for the edited mode, clamped, one Undo entry; Reset writes the edited mode's two keys only", PowerTests::layoutDrag);
        run("D3 13 r3-8: the HUD window is wanted for the bar alone and covers the display while it shows; every size fits its area", PowerTests::hudWindow);
        run("D8 T1-T5: thickness goes down to 1 on both bars, the window keeps the touch floor, the corner never passes half, cells below 3 px draw solid, old values stay", PowerTests::thin);
        run("D8a D9 D10 T7 DR1-DR5 SF1-SF5: a thin segmented bar glides, each place has its own direction, a smooth segmented bar fills its leading cell part by part", PowerTests::directionsAndFill);
        run("D3 customizable r3-12: keys, ranges, defaults; Reset puts back everything but places; the section counts", PowerTests::keys);
        run("D1 D2 D3 r3-1 r3-2 D4: the ids and regeneration codes are named in Theme only, and the gate admits exactly nine", PowerTests::ids);
        run("D3 7 8 12 source pins: drive wiring, teardown, sleep, Layout canvas and page, view and window drawing, Settings page", PowerTests::wiring);
        run("MS1 MS8 MS12 MS19 MS20 MS21: the Look is the bar by default and for an unknown one, the bar's sizes and glide are today's, the screen's Analog follows the HUD's style", PowerTests::meterBarUnchanged);
        run("MS2 MS4 M8a: the sweep's fills end at share x sweep from the centre, regeneration at its Regen length the other way, no needle or shade, labels, marks and the red zone", PowerTests::meterPlan);
        run("MS3 MS14: the peak holds 1500 ms by the clock then falls at 0.6 per second to the drawn share; the acceleration only; off is none", PowerTests::peakHold);
        run("MS5 MS14: frames only while gliding or the peak falls; none in the hold, at rest, after stop or with the switch off; no view timer", PowerTests::peakFrames);
        run("MS6 MS16: every op and text (font 1.0 and 1.3, shared width model) is inside the box at every size of both places; the screen box keeps its shape and the touch floor", PowerTests::meterFits);
        run("MS7 MS15: the HUD meter is clamped like the bar, scaled uniformly or hidden, never on car boxes, ignores Direction", PowerTests::meterHud);
        run("MS17: the HUD meter uses night tokens only; every colour is a Theme token or the user's pick", PowerTests::meterColours);
        run("MS11 MS18: onDraw and the replay decide nothing; drawArc is pinned useCenter false and the only new allowlist call", PowerTests::meterReplay);
        run("MS13 MS22: every meter key is in both Resets and reaches the redraw; a Reset is Bar and Analog off", PowerTests::meterKeys);
        run("MS9 MS10 MS19: the Power bar page rows, ranges, the dimmed screen Look with its note and guard; previews draw demo shares with no frame", PowerTests::meterPage);
        run("M8e: no meter text meets the peak flag at any peak value, size or font; a refused screen Look pick logs no Undo entry", PowerTests::meterSweepFixes);
        run("M8f: replay() on a recording canvas makes the plan's calls one for one; the page's dim and note follow the HUD Look on open and on change; a forced small HUD area hides the meter; capitals are 0.7 em", PowerTests::meterRework);
        run("C3: the screen view paints one draw of the look between its save and restore and nothing outside; a minimized meter look is the thin bar; the meter hold swells the meter in the window grown for the drag", PowerTests::onePaint);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " power cases failed: " + failures);
        }
    }

    /** D8 T1-T5: the bars go down to 1 and stay drawable, touchable and tidy. */
    private static void thin() throws Exception {
        eq(1, Theme.POWER_THICK_DP_MIN);
        eq(1, Theme.POWER_HUD_THICK_MIN);
        eq(1, Theme.POWER_THICK_DP_STEP);
        eq(1, Theme.POWER_HUD_THICK_STEP);
        eq(96, Theme.POWER_THICK_DP_MAX);
        eq(24, Theme.POWER_THICK_DP_DEFAULT);
        eq(44, Theme.POWER_HUD_THICK_MAX);
        eq(28, Theme.POWER_HUD_THICK_DEFAULT);
        // T1: a thickness of 1 is read as 1 and gives a bar at least one pixel thick, at any density
        PowerBar.Look one = PowerBar.look(stored(SettingsCodec.POWER_THICK, 1, SettingsCodec.POWER_HUD_THICK, 1));
        eq(1, one.thick);
        eq(1, one.hudThick);
        PowerBar.Look oneUp = PowerBar.look(stored(SettingsCodec.POWER_THICK, 1, SettingsCodec.POWER_ORIENT, 1));
        for (float density : new float[] {1f, 1.5f, 2f}) {
            int[] area = {1920, 720, 0, 0};
            int[] h = PowerBar.floatSize(one, density, area);
            check(h[3] >= 1 && h[3] == Math.round(density), "a thin bar is " + density + " px tall at density " + density + ": " + h[3]);
            // T2: the window is still the touch floor on its thin side, the bar centred in it, either way up
            eq(Math.round(Theme.TOUCH_MIN_DP * density), h[1]);
            int[] v = PowerBar.floatSize(oneUp, density, area);
            eq(Math.round(Theme.TOUCH_MIN_DP * density), v[0]);
            check(v[2] >= 1, "a thin vertical bar is visible");
        }
        // T3: the corner never passes half the thickness, at any thickness
        for (float t : new float[] {0.5f, 1, 1.5f, 2, 3, 4, 8, 24, 96}) {
            check(PowerBar.radius(t, PowerBar.ROUND) <= t / 2 + 1e-6f, "radius at " + t);
            check(PowerBar.radius(t, PowerBar.ROUND) > 0, "a round corner is round at " + t);
        }
        // T4: below 3 px a segmented bar is drawn solid, from 3 up in cells; solid stays solid
        check(!PowerBar.cells(PowerBar.SEGMENTED, 1) && !PowerBar.cells(PowerBar.SEGMENTED, 2) && !PowerBar.cells(PowerBar.SEGMENTED, 2.9f), "under 3 px is solid");
        check(PowerBar.cells(PowerBar.SEGMENTED, 3) && PowerBar.cells(PowerBar.SEGMENTED, 96), "3 px and up is cells");
        check(!PowerBar.cells(PowerBar.SOLID, 96), "a solid bar has no cells");
        String draw = flat(code("PowerBarDraw"));
        check(draw.contains("if(PowerBar.cells(look.style,thick)){cells(c,thick);}"), "the drawing asks the same rule");
        // The gap is 12 percent of the thickness, never over a quarter of a cell
        near(3.6, PowerBar.gap(30, 20), 1e-4);
        near(1, PowerBar.gap(30, 4), 1e-4);
        near(0.12, PowerBar.gap(1, 10), 1e-4);
        for (float t = 1; t <= 96; t++) {
            for (float pitch : new float[] {1, 5, 20, 36}) {
                float g = PowerBar.gap(t, pitch);
                check(g <= pitch / 4 + 1e-6f && g <= t * 0.12f + 1e-6f && g >= 0, "gap " + t + " " + pitch);
            }
        }
        // T5: what was stored before is read as it was
        for (int old : new int[] {8, 12, 24, 52, 96}) {
            eq(old, PowerBar.look(stored(SettingsCodec.POWER_THICK, old)).thick);
        }
        for (int old : new int[] {8, 10, 28, 44}) {
            eq(old, PowerBar.look(stored(SettingsCodec.POWER_HUD_THICK, old)).hudThick);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   power " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL power " + name + ": " + t);
            if (System.getProperty("powtrace") != null) {
                t.printStackTrace(System.out);
            }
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

    /** D8a D9 D10: a thin segmented bar glides like a solid one, each place has its own direction, a smooth segmented bar fills its leading cell part by part. */
    private static void directionsAndFill() throws Exception {
        // T7 SF4: below 3 px a segmented bar is solid in every way, so it glides, in both fill modes; from 3 px a stepped one does not, a smooth one does
        for (int fill : new int[] {PowerBar.STEP, PowerBar.SMOOTH}) {
            check(PowerBar.glides(PowerBar.SEGMENTED, fill, 1) && PowerBar.glides(PowerBar.SEGMENTED, fill, 2) && PowerBar.glides(PowerBar.SEGMENTED, fill, 2.9f), "thin segmented glides, fill " + fill);
            check(PowerBar.glides(PowerBar.SOLID, fill, 1) && PowerBar.glides(PowerBar.SOLID, fill, 96), "solid glides, fill " + fill);
        }
        check(!PowerBar.glides(PowerBar.SEGMENTED, PowerBar.STEP, 3) && !PowerBar.glides(PowerBar.SEGMENTED, PowerBar.STEP, 96), "a stepped segmented bar from 3 px does not glide");
        check(PowerBar.glides(PowerBar.SEGMENTED, PowerBar.SMOOTH, 3) && PowerBar.glides(PowerBar.SEGMENTED, PowerBar.SMOOTH, 96), "a smooth segmented bar glides (SF3)");
        // a thin or smooth bar redraws by share; only whole cells redraw by lit count
        String draw = flat(code("PowerBarDraw"));
        check(draw.contains("booleanstepped=!meter&&(edgeBox!=null?next.hudLook==PowerBar.LOOK_EDGE_LED&&next.fill==PowerBar.STEP:PowerBar.cells(next.style,up?w:h)&&next.fill==PowerBar.STEP);"), "only whole cells redraw by lit count");
        check(draw.contains("if(PowerBar.cells(look.style,thick)){cells(c,thick);}else{solid(c,radius);}"), "a thin bar is drawn solid in both fill modes (SF4)");
        // SF1 D9a: the leading cell's part is drawn through a clip of cellPart, inside save and restore, so only that part of the cell shows (the JVM has no canvas: a source pin)
        check(draw.contains("float[]part=PowerBar.cellPart(vertical,n,index,r,fill);")
                && draw.contains("c.save();c.clipRect(part[0],part[1],part[2],part[3]);c.drawRoundRect(rect,radius,radius,paint);c.restore();"), "a smooth cell is drawn through its clip");
        check(draw.contains("if(look.fill==PowerBar.SMOOTH){smooth(c,r,i,radius);continue;}"), "the smooth fill is drawn in its own way");
        // SF1: 0.37 of 10 cells is 3 full cells and 0.7 of the 4th, the rest empty; the cells add up to the share
        double sum = 0;
        for (int k = 0; k < 10; k++) {
            double f = PowerBar.cellFill(0.37, 10, k);
            near(k < 3 ? 1 : k == 3 ? 0.7 : 0, f, 1e-9);
            sum += f;
        }
        near(3.7, sum, 1e-9);
        for (double share : new double[] {0, 0.02, 0.05, 0.5, 0.999, 1, 1.5, -1}) {
            double total = 0;
            for (int k = 0; k < 10; k++) {
                double f = PowerBar.cellFill(share, 10, k);
                check(f >= 0 && f <= 1, "fill in range " + share + " " + k);
                total += f;
            }
            near(Math.max(0, Math.min(1, share)) * 10, total, 1e-9);
        }
        eq(0.0, PowerBar.cellFill(PowerBar.zero(0.01), 10, 0));
        // the part of a cell filled grows from the centre outward and stays inside the cell (the gaps stay empty)
        float[] cell = {10, 0, 30, 6};
        float[] right = PowerBar.cellPart(false, 10, 12, cell, 0.5);
        float[] left = PowerBar.cellPart(false, 10, 3, cell, 0.5);
        float[] top = PowerBar.cellPart(true, 10, 3, cell, 0.25);
        float[] bottom = PowerBar.cellPart(true, 10, 12, cell, 0.25);
        check(right[0] == 10 && right[2] == 20 && right[1] == 0 && right[3] == 6, "acceleration right of the centre fills from its centre edge");
        check(left[0] == 20 && left[2] == 30, "regeneration left of the centre fills from its centre edge");
        check(top[3] == 6 && top[1] == 4.5f, "vertical acceleration fills up from its bottom edge");
        check(bottom[1] == 0 && bottom[3] == 1.5f, "vertical regeneration fills down from its top edge");
        eq(true, PowerBar.accelCell(false, 10, 10));
        eq(false, PowerBar.accelCell(false, 10, 9));
        eq(true, PowerBar.accelCell(true, 10, 0));
        eq(false, PowerBar.accelCell(true, 10, 19));
        eq(0, PowerBar.fromCentre(10, 9));
        eq(0, PowerBar.fromCentre(10, 10));
        eq(9, PowerBar.fromCentre(10, 0));
        eq(9, PowerBar.fromCentre(10, 19));
        // SF2 SF5: Step is the default and rounds to whole cells as before; the stored fill stays in range
        eq(PowerBar.STEP, PowerBar.look(new HashMap<String, Object>()).fill);
        eq(4, PowerBar.lit(0.37, 10));
        eq(PowerBar.SMOOTH, PowerBar.look(stored(SettingsCodec.POWER_FILL, 1)).fill);
        eq(PowerBar.SMOOTH, PowerBar.look(stored(SettingsCodec.POWER_FILL, 9)).fill);
        eq(PowerBar.STEP, PowerBar.look(stored(SettingsCodec.POWER_FILL, -4)).fill);
        // DR1: the screen and the HUD each have their own direction, in either mix
        PowerBar.Look screenVert = PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR, SettingsCodec.POWER_ORIENT, 1, SettingsCodec.POWER_HUD_ORIENT, 0));
        PowerBar.Look hudVert = PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR, SettingsCodec.POWER_ORIENT, 0, SettingsCodec.POWER_HUD_ORIENT, 1));
        check(screenVert.vertical() && !screenVert.hudVertical(), "vertical on the screen, horizontal on the HUD");
        check(!hudVert.vertical() && hudVert.hudVertical(), "horizontal on the screen, vertical on the HUD");
        int[] area = {1920, 720, 0, 0};
        int[] f = PowerBar.floatSize(screenVert, 1f, area);
        check(f[2] < f[3], "the floating bar is tall: " + f[2] + "x" + f[3]);
        f = PowerBar.floatSize(hudVert, 1f, area);
        check(f[2] > f[3], "the floating bar stays wide: " + f[2] + "x" + f[3]);
        // DR4: the HUD bar's size and clamp follow the HUD direction, not the screen's
        int[] hudArea = {0, 0, 1000, 500};
        int[] sz = PowerHud.size(screenVert, hudArea);
        check(sz[0] > sz[1], "the HUD bar is wide when the HUD is horizontal: " + sz[0] + "x" + sz[1]);
        sz = PowerHud.size(hudVert, hudArea);
        check(sz[0] < sz[1], "the HUD bar is tall when the HUD is vertical: " + sz[0] + "x" + sz[1]);
        String hud = flat(code("PowerHud"));
        check(!hud.contains("look.vertical()") && count(hud, "look.hudVertical()") >= 2, "every HUD place and clamp uses the HUD's direction");
        // DR2 D9a: an old store with one shared direction gives both places that value; a place never takes the other place's direction
        for (int old : new int[] {0, 1}) {
            Map<String, Object> m = stored(SettingsCodec.POWER_ORIENT_SHARED, old);
            eq(old, PowerBar.look(m).orient);
            eq(old, PowerBar.look(m).hudOrient);
            m.put(SettingsCodec.POWER_ORIENT, 1 - old);
            eq(1 - old, PowerBar.look(m).orient);
            eq(old, PowerBar.look(m).hudOrient);
            m.remove(SettingsCodec.POWER_ORIENT);
            m.put(SettingsCodec.POWER_HUD_ORIENT, 1 - old);
            eq(old, PowerBar.look(m).orient);
            eq(1 - old, PowerBar.look(m).hudOrient);
        }
        // D9a: a fresh store or one after Reset has no shared direction, so changing the screen's leaves the HUD's at its default, in the look and in what is written
        for (int dir : new int[] {0, 1}) {
            Map<String, Object> m = stored(SettingsCodec.POWER_ORIENT, dir);
            eq(dir, PowerBar.look(m).orient);
            eq(PowerBar.HORIZONTAL, PowerBar.look(m).hudOrient);
            m = stored(SettingsCodec.POWER_HUD_ORIENT, dir);
            eq(PowerBar.HORIZONTAL, PowerBar.look(m).orient);
            eq(dir, PowerBar.look(m).hudOrient);
        }
        eq(PowerBar.HORIZONTAL, PowerBar.look(new HashMap<String, Object>()).hudOrient);
        Set<String> afterReset = new HashSet<>(Arrays.asList(SettingsCodec.RESET_KEYS));
        check(afterReset.contains(SettingsCodec.POWER_ORIENT_SHARED), "Reset removes the old shared direction, so no place falls back to it");
        check(Arrays.asList(SettingsCodec.POWER_KEYS).contains(SettingsCodec.POWER_ORIENT_SHARED), "the page's Reset removes it too");
        String prefsSrc = flat(code("AppPrefs"));
        check(prefsSrc.contains("PowerBar.LookpowerLook(){returnPowerBar.look(all());}"), "reading the look writes nothing");
        check(!flat(code("PowerBar")).contains("POWER_HUD_ORIENT,l.orient"), "the HUD never falls back to the screen's direction");
        // DR3 SF5: the page's Reset and the global one put back both directions and the fill, each key listed once
        Set<String> reset = new HashSet<>(Arrays.asList(SettingsCodec.RESET_KEYS));
        Set<String> section = powerSection();
        for (String k : new String[] {SettingsCodec.POWER_ORIENT, SettingsCodec.POWER_HUD_ORIENT, SettingsCodec.POWER_FILL}) {
            check(reset.contains(k) && section.contains(k), "Reset puts back " + k);
        }
        check(!SettingsCodec.POWER_HUD_ORIENT.equals(SettingsCodec.POWER_ORIENT) && !SettingsCodec.POWER_FILL.equals(SettingsCodec.POWER_STYLE), "the new keys are their own");
        eq(2, Theme.POWER_FILL_NAMES.length);
        eq("Step", Theme.POWER_FILL_NAMES[PowerBar.STEP]);
        eq("Smooth", Theme.POWER_FILL_NAMES[PowerBar.SMOOTH]);
        // the page: both direction rows and the fill row, each through its own key, and the old shared row is gone
        String raw = code("SettingsActivity");
        String page = raw.substring(raw.indexOf("private <V extends View> void joinWhen("), raw.indexOf("private void quick()"));
        check(page.contains("widgets.choice(\"Direction on the screen\", \"Horizontal grows right, vertical grows up\", SettingsCodec.POWER_ORIENT,"), "the screen direction row");
        check(page.contains("widgets.choice(\"Direction on the HUD\", \"\", SettingsCodec.POWER_HUD_ORIENT,"), "the HUD direction row");
        check(page.contains("widgets.choice(\"Segment fill\"") && page.contains("SettingsCodec.POWER_FILL, PowerBar.indexes(Theme.POWER_FILL_NAMES.length), Theme.POWER_FILL_NAMES,"), "the fill row");
        check(!page.contains("widgets.choice(\"Direction\","), "no shared direction row");
        check(flat(page).contains("returnprefs.powerLook().hudOrient;") && flat(page).contains("returnprefs.powerLook().fill;"), "the rows show the stored values");
    }

    private static void near(double expected, double actual, double tolerance) {
        if (!(Math.abs(expected - actual) <= tolerance)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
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

    /* ------------------------------------------------------------------ doubles */

    private static final class Clock implements Anim.Clock {
        long t = 5000;

        @Override
        public long now() {
            return t;
        }
    }

    private static final class Ticks implements HudModeFeed.Ticker {
        int starts;
        int stops;

        @Override
        public void start(Runnable poll) {
            starts++;
        }

        @Override
        public void stop() {
            stops++;
        }
    }

    /** A car that answers per id, remembers which ids were asked, and can throw like a refusing gate. */
    private static final class Car implements CarFeed.Source {
        String accel = "0";
        String brake = "0";
        String flow = "0";
        boolean refuse;
        final Set<Integer> asked = new HashSet<>();
        int reads;

        @Override
        public String read(int id) {
            reads++;
            asked.add(id);
            if (refuse) {
                throw new IllegalStateException("refused");
            }
            return id == Theme.CAR_ACCEL_DEPTH ? accel : id == Theme.CAR_BRAKE_DEPTH ? brake : id == Theme.CAR_POWER_FLOW ? flow : "!gate";
        }
    }

    private static final class Seen implements PowerFeed.Listener {
        double accel = -1;
        double regen = -1;
        int calls;
        int stops;

        @Override
        public void onStop() {
            stops++;
        }

        @Override
        public void onPower(double a, double r) {
            accel = a;
            regen = r;
            calls++;
        }
    }

    private static Map<String, Object> stored(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        // L8: the car blockage is on (the default), so the boxes these cases pin keep off the gear, the band and the picture; the switch off is covered in LayoutBoxTests
        m.put(SettingsCodec.HUD_CAR_BLOCKAGE, true);
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    private static final String REGEN = Long.toString(0x24010115L);

    /* ------------------------------------------------------------------ what the readings mean */

    static void depths() {
        // Row 1: nothing pressed is empty
        eq(0.0, PowerBar.accel("0", 100));
        eq(0.0, PowerBar.accel("0.0", 100));
        // Row 2: half of Full bar at is half
        near(0.5, PowerBar.accel("50", 100), 1e-12);
        near(0.5, PowerBar.accel("12", 24), 1e-12);
        near(0.5, PowerBar.accel("2.5", 5), 1e-12);
        // Row 3: over Full bar at is full and never more
        eq(1.0, PowerBar.accel("100", 100));
        eq(1.0, PowerBar.accel("101", 100));
        eq(1.0, PowerBar.accel("1000000", 5));
        eq(1.0, PowerBar.accel("254.9", 5));
        // Row 6 and r3-4: 255 in any form, errors, refusals and junk are 0, and nothing throws
        for (String bad : new String[] {"255", "255.0", "255.00", "+255", "2.55E2", "255f", " 255 ", "255.0d", "!gate", "!error", "!absent", "!", "", " ", null, "NaN",
            "Infinity", "-Infinity", "abc", "12abc", "-1", "-0.5", "0x", "1,5", "--5"}) {
            eq(0.0, PowerBar.depth(bad));
            eq(0.0, PowerBar.accel(bad, 100));
            eq(0.0, PowerBar.regen(REGEN, bad, true, 20, 100));
        }
        // The nearest numbers to 255 are real readings
        check(PowerBar.depth("254") == 254 && PowerBar.depth("254.999") > 254 && PowerBar.depth("255.001") > 255, "neighbours of 255 are values");
        // r3-5: Full bar at never divides by zero: the smallest, zero, a negative and the extremes
        for (int full : new int[] {Theme.POWER_FULL_MIN, 0, -1, -100, Integer.MIN_VALUE, Integer.MAX_VALUE, 1}) {
            for (String depth : new String[] {"0", "10", "0.5", "100"}) {
                double v = PowerBar.accel(depth, full);
                check(!Double.isNaN(v) && !Double.isInfinite(v) && v >= 0 && v <= 1, "accel of " + depth + " at full " + full + " is " + v);
            }
        }
        eq(0.0, PowerBar.accel("0", 0));
        eq(0.0, PowerBar.regen(REGEN, "0", true, 0, 100));
        eq(1.0, PowerBar.accel("10", 0));
        near(1.0, PowerBar.accel("10", Theme.POWER_FULL_MIN), 1e-12);
        near(0.5, PowerBar.accel("2.5", Theme.POWER_FULL_MIN), 1e-12);
        for (int full : new int[] {0, -5, Integer.MIN_VALUE}) {
            double v = PowerBar.regen(REGEN, "10", true, full, 100);
            check(!Double.isNaN(v) && !Double.isInfinite(v) && v >= 0 && v <= 1, "regen at full " + full + " is " + v);
        }
    }

    /** Every look key reaches {@link PowerBar.Look#sameAs}: it says two looks differ exactly when some field does (the HUD window redraws on that). */
    static void lookSameAs() throws Exception {
        java.lang.reflect.Field[] fields = PowerBar.Look.class.getDeclaredFields();
        PowerBar.Look base = PowerBar.look(new HashMap<String, Object>());
        eq(true, base.sameAs(PowerBar.look(new HashMap<String, Object>())));
        check(!base.sameAs(null), "never the same as nothing");
        Set<String> moved = new HashSet<>();
        int[] tries = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 120, 150, 200, 250, 300, 400, 500, 600, 1850, 2000, 2500};
        List<String> lookKeys = new ArrayList<>(Arrays.asList(SettingsCodec.POWER_KEYS));
        // the edge position is a place: in no Reset, but it is still a look field the window redraws on
        lookKeys.add(SettingsCodec.POWER_EDGE_POS);
        // the turn signals' sweep band sets the power band's inward offset on a shared edge (E7a): a look field too
        lookKeys.addAll(Arrays.asList(SettingsCodec.HUD_SIG_LOOK, SettingsCodec.HUD_SIG_BAND, SettingsCodec.HUD_SIG_SWEEP_EDGE));
        for (String key : lookKeys) {
            for (Object v : new Object[] {true, false}) {
                moved.addAll(compareLooks(fields, base, stored(key, v)));
            }
            for (int v : tries) {
                moved.addAll(compareLooks(fields, base, stored(key, v)));
            }
        }
        // the inward offset moves only with an edge look and a signal band on its edge (E7a, D18), so it is compared from an edge look's base
        PowerBar.Look edgeBase = PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_FILL, SettingsCodec.HUD_SIG_SWEEP_EDGE, 1));
        for (int v : new int[] {SignalLook.ARROW, SignalLook.SWEEP}) {
            moved.addAll(compareLooks(fields, edgeBase, stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_FILL, SettingsCodec.HUD_SIG_SWEEP_EDGE, 1, SettingsCodec.HUD_SIG_LOOK, v)));
        }
        // Stand out's two values count only while Adjust is on (D26c), so they are compared from an Adjust-on base
        PowerBar.Look adjustBase = PowerBar.look(stored(SettingsCodec.POWER_STAND_ADJUST, true));
        for (int v : tries) {
            moved.addAll(compareLooks(fields, adjustBase, stored(SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_GLOW, v)));
            moved.addAll(compareLooks(fields, adjustBase, stored(SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_OUTLINE, v)));
        }
        for (java.lang.reflect.Field f : fields) {
            // the Visibility of the drawing in hand is not read from a store: a place sets it, and its Opacity, with withPlace (PowerVisTests pins the copy and that it reaches sameAs)
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) && !f.getName().equals("vis") && !f.getName().equals("op")) {
                check(moved.contains(f.getName()), "a stored value moves the look's " + f.getName());
            }
        }
    }

    private static Set<String> compareLooks(java.lang.reflect.Field[] fields, PowerBar.Look base, Map<String, Object> m) throws Exception {
        PowerBar.Look other = PowerBar.look(m);
        Set<String> diff = new HashSet<>();
        for (java.lang.reflect.Field f : fields) {
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) && !java.util.Objects.deepEquals(f.get(base), f.get(other))) {
                diff.add(f.getName());
            }
        }
        eq(diff.isEmpty(), base.sameAs(other));
        eq(diff.isEmpty(), other.sameAs(base));
        return diff;
    }

    static void regenCodes() {
        // Decimal or 0x hex only: a leading zero is still decimal, so "010" is 10, never the octal 8
        eq(Long.valueOf(10), PowerBar.exact("010"));
        eq(Long.valueOf(604045589L), PowerBar.exact("0604045589"));
        eq(Long.valueOf(0x24010115L), PowerBar.exact("0x24010115"));
        check(PowerBar.exact("08") != null && PowerBar.exact("08") == 8L, "08 is decimal");
        check(!PowerBar.regenCode("0" + Long.toOctalString(0x24010115L)), "an octal spelling is not a code");
        for (long c : new long[] {0x24010115L, 0x24010116L, 0x24010117L, 0x2401010AL, 0x2401010BL, 0x2401010CL}) {
            check(PowerBar.regenCode(Long.toString(c)), "decimal " + c);
            check(PowerBar.regenCode("0x" + Long.toHexString(c)), "hex " + Long.toHexString(c));
            check(PowerBar.regenCode(Long.toString(c) + ".0"), "whole with a fraction of zero " + c);
            check(PowerBar.regenCode(" " + c + " "), "padded " + c);
            eq(1.0, PowerBar.regen(Long.toString(c), null, false, 20, 100));
        }
        eq(1.0, PowerBar.regen("6.04045589E8", null, false, 20, 100));
        // r3-3: the codes are about 604 million; neighbours, other modes and every other code are no regeneration
        for (long c = 0x24010100L; c <= 0x24010120L; c++) {
            boolean want = c == 0x24010115L || c == 0x24010116L || c == 0x24010117L || c == 0x2401010AL || c == 0x2401010BL || c == 0x2401010CL;
            eq(want, PowerBar.regenCode(Long.toString(c)));
        }
        for (String none : new String[] {null, "", "!gate", "!error", "!absent", "0", "1", "255", "abc", "NaN", "604045589.5", "604045588.9", "-604045589", "0x", "6.04045589E8x"}) {
            check(!PowerBar.regenCode(none), "no regeneration for " + none);
        }
        eq(0.0, PowerBar.regen("604045587", null, false, 20, 100));
        eq(0.0, PowerBar.regen("604045588", null, false, 20, 100));
        // A float32 collapses the three neighbouring codes into one number: why the decode is an exact integer (the plant is a cast to float)
        check((float) 0x24010113 == (float) 0x24010114 && (float) 0x24010114 == (float) 0x24010115, "a float runs the codes together");
        check(PowerBar.regenCode("604045589") && !PowerBar.regenCode("604045587"), "the exact decode tells them apart");
    }

    static void brakeScale() {
        eq(20, Theme.POWER_BRAKE_FULL);
        // Row 5: brake switch on, brake at half its scale is half the band; the scale is Full regen at
        near(0.5, PowerBar.regen(REGEN, "10", true, 20, 100), 1e-12);
        near(0.5, PowerBar.regen(REGEN, "5", true, 10, 100), 1e-12);
        eq(1.0, PowerBar.regen(REGEN, "20", true, 20, 100));
        eq(1.0, PowerBar.regen(REGEN, "40", true, 20, 100));
        eq(0.0, PowerBar.regen(REGEN, "0", true, 20, 100));
        // Switch off: a full band whatever the brake says, and the brake text is never needed
        eq(1.0, PowerBar.regen(REGEN, "10", false, 20, 100));
        eq(1.0, PowerBar.regen(REGEN, null, false, 20, 100));
        eq(1.0, PowerBar.regen(REGEN, "255", false, 20, 100));
        // Not regenerating: no band, whatever the brake says
        eq(0.0, PowerBar.regen("0", "10", true, 20, 100));
        eq(0.0, PowerBar.regen("0", "10", false, 20, 100));
        eq(0.0, PowerBar.regen(null, "10", true, 20, 100));
    }

    static void regenLength() throws Exception {
        // R2: the default is 30 percent, not a full band
        eq(30, Theme.POWER_REGEN_ON_PCT);
        eq(30, PowerBar.look(new HashMap<String, Object>()).regenLen);
        check(PowerBar.look(new HashMap<String, Object>()).regenLen != 100, "the default is not a full band");
        // R1: every regeneration code, rear (0x24010115), front/AWD (0x24010116/17) and the hybrid three, gives the band at the set length
        int[] codes = {0x24010115, 0x24010116, 0x24010117, 0x2401010A, 0x2401010B, 0x2401010C};
        eq(6, Theme.POWER_REGEN_CODES.length);
        for (int c : codes) {
            near(0.3, PowerBar.regen(Long.toString(c), null, false, 20, Theme.POWER_REGEN_ON_PCT), 1e-12);
            near(0.1, PowerBar.regen(Long.toString(c), null, false, 20, 10), 1e-12);
            near(0.6, PowerBar.regen("0x" + Long.toHexString(c), "7", false, 20, 60), 1e-12);
        }
        eq(0.0, PowerBar.regen("604045588", null, false, 20, 35));
        // R3: the slider's ends are kept; outside, off the grid or the wrong type is the default
        eq(10, PowerBar.look(stored(SettingsCodec.POWER_REGEN_LEN, 10)).regenLen);
        eq(100, PowerBar.look(stored(SettingsCodec.POWER_REGEN_LEN, 100)).regenLen);
        eq(55, PowerBar.look(stored(SettingsCodec.POWER_REGEN_LEN, 55)).regenLen);
        for (Object bad : new Object[] {5, 0, 105, -10, 37, "x", true}) {
            eq(30, PowerBar.look(stored(SettingsCodec.POWER_REGEN_LEN, bad)).regenLen);
        }
        eq(10, Theme.POWER_REGEN_ON_MIN);
        eq(100, Theme.POWER_REGEN_ON_MAX);
        PowerBar.Look a = PowerBar.look(stored(SettingsCodec.POWER_REGEN_LEN, 10));
        check(!a.sameAs(PowerBar.look(new HashMap<String, Object>())), "a different Regen length is a different look");
        // R4: with the brake switch on, the brake share is scaled to the set most
        near(0.175, PowerBar.regen(REGEN, "10", true, 20, 35), 1e-12);
        near(0.35, PowerBar.regen(REGEN, "20", true, 20, 35), 1e-12);
        near(0.35, PowerBar.regen(REGEN, "99", true, 20, 35), 1e-12);
        near(0.5, PowerBar.regen(REGEN, "10", true, 20, 100), 1e-12);
        near(0.05, PowerBar.regen(REGEN, "10", true, 20, 10), 1e-12);
        eq(0.0, PowerBar.regen(REGEN, "0", true, 20, 35));
        eq(0.0, PowerBar.regen("0", "10", true, 20, 35));
        // R5: Reset puts it back: in the look keys, the global Reset and the page's section
        check(Arrays.asList(SettingsCodec.POWER_KEYS).contains(SettingsCodec.POWER_REGEN_LEN), "a look key");
        check(Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.POWER_REGEN_LEN), "in the global Reset");
        check(powerSection().contains(SettingsCodec.POWER_REGEN_LEN), "in the page's Reset section");
        // The feed passes the setting; the page has the slider under the regen colour on Theme's range; the previews follow it
        check(flat(code("PowerFeed")).contains("l.brake,l.brakeFull,l.regenLen)"), "the feed passes the Regen length");
        String raw = code("SettingsActivity");
        String page = raw.substring(raw.indexOf("private <V extends View> void joinWhen("), raw.indexOf("private void quick()"));
        check(page.contains("widgets.slider(\"Regen length\"") && page.indexOf("Regeneration colour") < page.indexOf("Regen length"), "the slider follows the regen colour");
        check(flat(page).contains("SettingsCodec.POWER_REGEN_LEN,Theme.POWER_REGEN_ON_MIN,Theme.POWER_REGEN_ON_MAX,Theme.POWER_REGEN_ON_STEP"), "its range is Theme's");
        check(flat(code("HudWindow")).contains("(powerLook==null?Theme.POWER_REGEN_ON_PCT:powerLook.regenLen)/(double)Theme.PERCENT:powerRegen"), "the HUD preview shows the set length");
    }

    static void smoothing() {
        long light = Theme.POWER_SMOOTH_MS[1];
        long strong = Theme.POWER_SMOOTH_MS[2];
        eq(0L, Theme.POWER_SMOOTH_MS[0]);
        check(light > 0 && strong > light, "light is slower than off and faster than strong");
        eq(3, Theme.POWER_SMOOTH_NAMES.length);
        // Off is no smoothing at all
        eq(0.8, PowerBar.ease(0.1, 0.8, 200, 0));
        eq(0.8, PowerBar.ease(0.1, 0.8, 0, 0));
        // Row 14: it moves toward the value, never past it, up and down
        for (long tau : new long[] {light, strong}) {
            double v = 0;
            double last = 0;
            for (int i = 0; i < 200; i++) {
                v = PowerBar.ease(v, 1, 200, tau);
                check(v >= last && v <= 1, "rising never overshoots (tau " + tau + ", step " + i + "): " + v);
                last = v;
            }
            near(1, v, 1e-6);
            v = 1;
            last = 1;
            for (int i = 0; i < 200; i++) {
                v = PowerBar.ease(v, 0.25, 200, tau);
                check(v <= last && v >= 0.25, "falling never undershoots: " + v);
                last = v;
            }
            check(PowerBar.ease(0, 1, 200, tau) > 0 && PowerBar.ease(0, 1, 200, tau) < 1, "one step is part of the way");
        }
        // Huge and absurd steps stay between the two values
        for (long dt : new long[] {Long.MAX_VALUE, 1_000_000_000L, 1, 0, -5, Long.MIN_VALUE}) {
            double v = PowerBar.ease(0.2, 0.9, dt, strong);
            check(v >= 0.2 && v <= 0.9, "dt " + dt + " gave " + v);
        }
        // Strong is slower than light for the same step
        check(PowerBar.ease(0, 1, 200, strong) < PowerBar.ease(0, 1, 200, light), "strong eases more slowly");
        // r3-12: on elapsed time, not per tick: two 100 ms steps are one 200 ms step, and 1 x 200 differs from 1 x 100
        for (long tau : new long[] {light, strong}) {
            Random r = new Random(7);
            for (int i = 0; i < 500; i++) {
                double from = r.nextDouble();
                double to = r.nextDouble();
                long a = 1 + r.nextInt(400);
                long b = 1 + r.nextInt(400);
                double step = PowerBar.ease(from, to, a, tau);
                // D6a: within the snap of the target the smoothing lands on it, so the equality holds for the samples that stay outside it
                if (Math.abs(to - step) <= Theme.POWER_SNAP || Math.abs(to - PowerBar.ease(from, to, a + b, tau)) <= Theme.POWER_SNAP) {
                    continue;
                }
                near(PowerBar.ease(from, to, a + b, tau), PowerBar.ease(step, to, b, tau), 1e-9);
            }
            check(PowerBar.ease(0, 1, 100, tau) != PowerBar.ease(0, 1, 200, tau), "the elapsed time matters");
        }
    }

    /* ------------------------------------------------------------------ what is drawn */

    static void bands() {
        float w = 300;
        float h = 30;
        // Horizontal: acceleration to the right of the centre, regeneration to the left
        float[][] b = PowerBar.bands(false, w, h, 0.5, 0.25);
        eq(Arrays.toString(new float[] {150, 0, 225, 30}), Arrays.toString(b[0]));
        eq(Arrays.toString(new float[] {112.5f, 0, 150, 30}), Arrays.toString(b[1]));
        // Vertical: acceleration up, regeneration down
        float[][] v = PowerBar.bands(true, h, w, 0.5, 0.25);
        eq(Arrays.toString(new float[] {0, 75, 30, 150}), Arrays.toString(v[0]));
        eq(Arrays.toString(new float[] {0, 150, 30, 187.5f}), Arrays.toString(v[1]));
        // Row 1: nothing is empty; row 3: full ends at the bar's end and never past it, whatever is given
        for (boolean vertical : new boolean[] {false, true}) {
            float bw = vertical ? h : w;
            float bh = vertical ? w : h;
            float[][] zero = PowerBar.bands(vertical, bw, bh, 0, 0);
            check(zero[0][2] - zero[0][0] == 0 || zero[0][3] - zero[0][1] == 0, "no acceleration band");
            check(zero[1][2] - zero[1][0] == 0 || zero[1][3] - zero[1][1] == 0, "no regeneration band");
            for (double over : new double[] {1, 1.5, 100, Double.MAX_VALUE, Double.POSITIVE_INFINITY}) {
                float[][] full = PowerBar.bands(vertical, bw, bh, over, over);
                for (float[] band : full) {
                    check(band[0] >= 0 && band[1] >= 0 && band[2] <= bw && band[3] <= bh, "inside the bar at " + over + ": " + Arrays.toString(band));
                }
            }
            for (double under : new double[] {-1, -100, Double.NEGATIVE_INFINITY, Double.NaN}) {
                float[][] none = PowerBar.bands(vertical, bw, bh, under, under);
                for (float[] band : none) {
                    check(band[0] >= 0 && band[1] >= 0 && band[2] <= bw && band[3] <= bh, "inside the bar at " + under + ": " + Arrays.toString(band));
                }
            }
        }
        // Row 9: vertical acceleration is above the centre line and regeneration below it
        float[][] vert = PowerBar.bands(true, 20, 200, 1, 1);
        eq(0f, vert[0][1]);
        eq(100f, vert[0][3]);
        eq(100f, vert[1][1]);
        eq(200f, vert[1][3]);
    }

    static void cells() {
        int n = Theme.POWER_SEGMENTS;
        eq(0, PowerBar.lit(0, n));
        eq(0, PowerBar.lit(0.01, n));   // D6a: no forced first cell
        eq(1, PowerBar.lit(0.05, n));
        eq(n, PowerBar.lit(1, n));
        eq(n, PowerBar.lit(5, n));
        eq(0, PowerBar.lit(-1, n));
        eq(n / 2, PowerBar.lit(0.5, n));
        for (boolean vertical : new boolean[] {false, true}) {
            float bw = vertical ? 30 : 400;
            float bh = vertical ? 400 : 30;
            float gap = PowerBar.gap(30, bw / (2 * n));
            check(gap > 0 && gap < 30, "a gap is part of the thickness");
            float last = 0;
            for (int i = 0; i < 2 * n; i++) {
                float[] c = PowerBar.cell(vertical, bw, bh, n, i, gap);
                float from = vertical ? c[1] : c[0];
                float to = vertical ? c[3] : c[2];
                check(to > from, "a cell has a size");
                check(i == 0 || from >= last, "cells do not overlap");
                check(i == 0 ? from == 0 : from > last - 0.001, "cell " + i + " follows the one before");
                last = to;
                check(c[0] >= 0 && c[1] >= 0 && c[2] <= bw && c[3] <= bh, "cell " + i + " inside the bar");
            }
            near(vertical ? bh : bw, last, 0.001);
            // Lit from the centre outward; acceleration right (up), regeneration left (down)
            int aboutAccel = 0;
            int aboutRegen = 0;
            for (int i = 0; i < 2 * n; i++) {
                int s = PowerBar.cellState(vertical, n, i, 3, 2);
                aboutAccel += s == PowerBar.CELL_ACCEL ? 1 : 0;
                aboutRegen += s == PowerBar.CELL_REGEN ? 1 : 0;
            }
            eq(3, aboutAccel);
            eq(2, aboutRegen);
            eq(vertical ? PowerBar.CELL_ACCEL : PowerBar.CELL_REGEN, PowerBar.cellState(vertical, n, n - 1, 3, 2));   // the cell beside the centre, first half
            eq(vertical ? PowerBar.CELL_REGEN : PowerBar.CELL_ACCEL, PowerBar.cellState(vertical, n, n, 3, 2));       // the cell beside the centre, second half
            eq(PowerBar.CELL_OFF, PowerBar.cellState(vertical, n, 0, 3, 2));
            eq(PowerBar.CELL_OFF, PowerBar.cellState(vertical, n, 2 * n - 1, 3, 2));
        }
        // Corners and the track
        eq(0f, PowerBar.radius(30, PowerBar.SQUARE));
        eq(15f, PowerBar.radius(30, PowerBar.ROUND));
        eq(0, PowerBar.trackColour(0) >>> 24);
        eq(Theme.ALPHA_MAX, PowerBar.trackColour(Theme.PERCENT) >>> 24);
        eq(Theme.powerTrack & Theme.POWER_ALPHA_KEEP, PowerBar.trackColour(35) & Theme.POWER_ALPHA_KEEP);
        check(PowerBar.trackColour(20) >>> 24 < PowerBar.trackColour(60) >>> 24, "more opacity is more alpha");
        eq(PowerBar.trackColour(Theme.PERCENT), PowerBar.trackColour(1000));
        eq(PowerBar.trackColour(0), PowerBar.trackColour(-5));
    }

    /* ------------------------------------------------------------------ the feed */

    static void feed() throws Exception {
        Car car = new Car();
        Clock clock = new Clock();
        Ticks ticks = new Ticks();
        Seen seen = new Seen();
        PowerFeed feed = new PowerFeed(car, ticks, clock, seen);
        PowerBar.Look look = PowerBar.look(stored(SettingsCodec.POWER_REGEN_EST, 0));
        feed.look(look);
        // Nothing is read, nothing is told, until it starts
        feed.poll();
        eq(0, car.reads);
        eq(0, seen.calls);
        // Row 10 of r3-6: one timer, started once; a second start does nothing; it reads at once
        feed.start();
        feed.start();
        eq(1, ticks.starts);
        check(feed.running(), "running");
        // Brake switch off: two reads per poll, never the brake (D4)
        eq(2, car.reads);
        eq(new HashSet<>(Arrays.asList(Theme.CAR_ACCEL_DEPTH, Theme.CAR_POWER_FLOW)), car.asked);
        // Rows 1, 2, 3, 4
        car.accel = "0";
        car.flow = "0";
        feed.poll();
        eq(0.0, seen.accel);
        eq(0.0, seen.regen);
        car.accel = "50";
        feed.poll();
        near(0.5, seen.accel, 1e-12);
        car.accel = "100";
        car.flow = REGEN;
        feed.poll();
        eq(1.0, seen.accel);
        near(Theme.POWER_REGEN_ON_PCT / 100.0, seen.regen, 1e-12);
        // Row 6: sentinels, errors and refusals are 0 and nothing throws
        for (String bad : new String[] {"255", "255.0", "!error", "!gate", "NaN", null, "x"}) {
            car.accel = bad;
            car.flow = bad;
            feed.poll();
            eq(0.0, seen.accel);
            eq(0.0, seen.regen);
        }
        car.refuse = true;
        feed.poll();
        eq(0.0, seen.accel);
        eq(0.0, seen.regen);
        car.refuse = false;
        check(!car.asked.contains(Theme.CAR_BRAKE_DEPTH), "the brake was never read with its switch off");
        // The brake is read, with its own scale, once the switch is on
        PowerBar.Look braking = PowerBar.look(stored(SettingsCodec.POWER_BRAKE, true, SettingsCodec.POWER_BRAKE_FULL, 20, SettingsCodec.POWER_REGEN_LEN, 100));
        feed.look(braking);
        car.accel = "0";
        car.flow = REGEN;
        car.brake = "10";
        int before = car.reads;
        feed.poll();
        eq(3, car.reads - before);
        near(0.5, seen.regen, 1e-12);
        check(car.asked.contains(Theme.CAR_BRAKE_DEPTH), "the brake is read with its switch on");
        car.brake = "255";
        feed.poll();
        eq(0.0, seen.regen);
        // The end: the timer stops once, the listener is told nothing is shown, nothing is read afterwards
        car.accel = "80";
        car.brake = "10";
        car.flow = REGEN;
        feed.poll();
        check(seen.accel > 0 && seen.regen > 0, "both bands are up before the end");
        int calls = seen.calls;
        int reads = car.reads;
        feed.stop();
        // D6a: the stop is its own call, told once; it is not a reading of 0 (which the bars would glide to)
        eq(calls, seen.calls);
        eq(1, seen.stops);
        feed.stop();
        eq(1, ticks.stops);
        eq(1, seen.stops);
        check(!feed.running(), "stopped");
        check(seen.accel > 0 && seen.regen > 0, "the last readings are left alone: stop is not a 0");
        feed.poll();
        eq(reads, car.reads);
        // It starts again after a stop, with one more timer
        feed.start();
        eq(2, ticks.starts);
        // One timer for the whole feed: the real ticker is one Anim.Every on the one timing, and no other timer is made
        String src = code("PowerFeed");
        eq(1, count(src, "new Anim.Every("));
        check(src.contains("Theme.Timing.POWER_POLL"), "the poll timing is the Theme's");
        eq(200L, Theme.Timing.POWER_POLL.ms);
        eq(200L, Theme.POWER_POLL_MS);
        for (String other : new String[] {"Anim.after(", "new Anim.Frames(", "new Thread", "Handler", "Timer", "postDelayed"}) {
            check(!src.contains(other), "PowerFeed makes its own " + other);
        }
        // Only the three readings, from Theme, through the one door
        String f = flat(src);
        check(f.contains("read(Theme.CAR_ACCEL_DEPTH)") && f.contains("read(Theme.CAR_POWER_FLOW)") && f.contains("read(Theme.CAR_BRAKE_DEPTH)"), "the ids come from Theme");
        check(f.contains("booleanneedBrake=l.brake||choice==RegenEstimate.A||choice==RegenEstimate.C||choice==RegenEstimate.D;Stringbrake=needBrake?read(Theme.CAR_BRAKE_DEPTH):null;"), "the brake is read only while its switch is on or an estimate that uses it is chosen (D27b O5)");
        check(src.contains("CarSensors.read(id)"), "the real source is the one door");
    }

    static void feedSmoothing() {
        Car car = new Car();
        Clock clock = new Clock();
        Seen seen = new Seen();
        PowerFeed feed = new PowerFeed(car, new Ticks(), clock, seen);
        PowerBar.Look strong = PowerBar.look(stored(SettingsCodec.POWER_SMOOTH, 2));
        feed.look(strong);
        car.accel = "100";
        feed.start();
        // The first reading is taken as it is: a bar that starts mid-drive does not climb from nothing
        eq(1.0, seen.accel);
        // Then it eases down toward 0 on elapsed time, between the two values and falling
        car.accel = "0";
        double last = 1;
        int landed = -1;
        for (int i = 0; i < 30; i++) {
            clock.t += Theme.POWER_POLL_MS;
            feed.poll();
            if (landed < 0) {
                check(seen.accel < last && seen.accel >= 0, "step " + i + ": " + seen.accel);
                landed = seen.accel == 0 ? i : landed;
            } else {
                eq(0.0, seen.accel);   // D6a: it lands exactly on 0 and stays
            }
            last = seen.accel;
        }
        check(landed > 0, "it eased for some polls and then landed on 0: " + landed);
        // The same elapsed time in different tick sizes lands on the same value
        Seen sa = new Seen();
        Seen sb = new Seen();
        Clock ca = new Clock();
        Clock cb = new Clock();
        Car one = new Car();
        Car two = new Car();
        PowerFeed fa = new PowerFeed(one, new Ticks(), ca, sa);
        PowerFeed fb = new PowerFeed(two, new Ticks(), cb, sb);
        fa.look(strong);
        fb.look(strong);
        one.accel = "100";
        two.accel = "100";
        fa.start();
        fb.start();
        one.accel = "0";
        two.accel = "0";
        for (int i = 0; i < 4; i++) {
            ca.t += 100;
            fa.poll();
        }
        cb.t += 400;
        fb.poll();
        near(sb.accel, sa.accel, 1e-9);
        // A stop forgets it: the next start takes the first reading as it is
        feed.stop();
        car.accel = "50";
        feed.start();
        near(0.5, seen.accel, 1e-12);
        // Off: every poll is the value itself
        Seen so = new Seen();
        Car co = new Car();
        Clock cc = new Clock();
        PowerFeed fo = new PowerFeed(co, new Ticks(), cc, so);
        fo.look(PowerBar.look(new HashMap<String, Object>()));
        co.accel = "100";
        fo.start();
        co.accel = "0";
        cc.t += 10;
        fo.poll();
        eq(0.0, so.accel);
    }

    /* ------------------------------------------------------------------ when it shows and polls */

    static void wanted() throws Exception {
        // Row 10: floating off, HUD on: only the HUD, and the poll runs
        check(!PowerBar.floatWanted(true, false, false) && PowerBar.hudWanted(true, true, false), "only the HUD");
        check(PowerBar.pollWanted(false, true), "the poll runs for the HUD alone");
        check(PowerBar.pollWanted(true, false), "the poll runs for the floating bar alone");
        check(PowerBar.pollWanted(true, true), "both");
        // Row 11: both off: nothing drawn, no poll
        check(!PowerBar.floatWanted(true, false, false) && !PowerBar.hudWanted(true, false, false), "both off draws nothing");
        check(!PowerBar.pollWanted(false, false), "both off polls nothing");
        // Row 12 and D4: a sleeping screen takes both down and stops the poll, whatever the switches and the developer switch say
        for (boolean on : new boolean[] {false, true}) {
            check(!PowerBar.floatWanted(false, on, false) && !PowerBar.hudWanted(false, on, false), "asleep draws nothing");
        }
        // Hide everything hides both
        check(!PowerBar.floatWanted(true, true, true) && !PowerBar.hudWanted(true, true, true), "hidden everything");
        check(PowerBar.floatWanted(true, true, false) && PowerBar.hudWanted(true, true, false), "both on and awake");
        // Defaults: both places on
        PowerBar.Look d = PowerBar.look(new HashMap<String, Object>());
        check(d.floatOn && d.hudOn && d.any(), "both places default on");
        check(!PowerBar.look(stored(SettingsCodec.POWER_FLOAT, false, SettingsCodec.POWER_HUD, false)).any(), "both off");
        // The drive decides it exactly so (source): the screen state and the switches go through these rules, and the poll starts and stops from them
        String drive = flat(code("DriveService"));
        check(drive.contains("booleanawake=getSystemService(PowerManager.class).isInteractive();"), "applyHud asks whether the screen is on");
        check(drive.contains("PowerBar.hudWanted(awake,bar.hudOn,session.hidden())"), "the HUD bar needs the screen, its switch and nothing hidden");
        check(drive.contains("PowerBar.floatWanted(awake,bar.floatOn,session.hidden()||ownHides(),floatClosed)"), "the floating bar needs the screen, its switch, nothing hidden and no Close (C1a)");
        check(drive.contains("PowerBar.pollWanted(floating&&powerWindow.shown(),hudBar&&hud.showing())"), "the poll needs a bar that is really up");
        check(drive.contains("powerFeed.start()") && drive.contains("powerFeed.stop()"), "the drive starts and stops the feed");
        eq(1, count(drive, "powerFeed.start()"));
        eq(0, count(drive, "newPowerFeed("));
        check(drive.contains("PowerFeed.real("), "the drive uses the real feed");
        // Every way the settings or the session change reaches applyHud, which ends in applyPower
        check(drive.contains("applyPower(bar,awake,hudBar);"), "applyHud ends in applyPower");
        String hudBody = drive.substring(drive.indexOf("privatevoidapplyHud()"), drive.indexOf("privatevoidapplyPower("));
        check(hudBody.contains("applyPower(bar,awake,hudBar);"), "applyPower is called from applyHud");
        for (String caller : new String[] {"privatevoidonQuickChanged()", "privatevoidonSettingsChanged()", "privatevoidonTick()"}) {
            int from = drive.indexOf(caller);
            check(from > 0 && drive.substring(from, Math.min(drive.length(), from + 700)).contains("applyHud();"), caller + " reaches applyHud");
        }
        // Sleep kept by the developer switch (S186b): the receiver still takes the bars down at once
        String off = drive.substring(drive.indexOf("screenOff=newBroadcastReceiver()"), drive.indexOf("registerReceiver(screenOff"));
        check(off.contains("OpenStart.endsOnScreenOff(awake,prefs.devMode(),prefs.keepSign())"), "the drive's own sleep rule is untouched");
        check(off.contains("elseif(controller!=null){") && off.contains("applyHud();"), "a drive kept through sleep still re-applies the bars");
        // The end of the drive: the feed stops and the window goes
        String teardown = drive.substring(drive.indexOf("privatevoidteardown()"));
        check(teardown.contains("powerFeed.stop()") && teardown.contains("powerWindow.hide()"), "the drive's end stops the feed and takes the bar down");
        // The pages that only preview never start a poll
        for (String page : new String[] {"HudPage", "LayoutPage", "PowerWindow", "PowerView", "SettingsActivity"}) {
            check(!code(page).contains("PowerFeed"), page + " polls");
        }
    }

    /* ------------------------------------------------------------------ the bar on the centre screen */

    private static final int[][] AREAS = {{1920, 720, 0, 0}, {1920, 660, 0, 60}, {720, 1920, 0, 0}, {960, 720, 0, 0}, {480, 320, 20, 40}, {300, 100, 0, 0},
        {64, 64, 0, 0}, {1, 1, 0, 0}, {200, 1200, 10, 10}};

    static void floatingBox() {
        for (int[] area : AREAS) {
            for (float density : new float[] {1f, 1.5f, 2f, 3f}) {
                for (int orient = 0; orient <= 1; orient++) {
                    for (int len : new int[] {Theme.POWER_LEN_DP_MIN, Theme.POWER_LEN_DP_DEFAULT, Theme.POWER_LEN_DP_MAX}) {
                        for (int thick : new int[] {Theme.POWER_THICK_DP_MIN, Theme.POWER_THICK_DP_DEFAULT, Theme.POWER_THICK_DP_MAX}) {
                            PowerBar.Look look = PowerBar.look(stored(SettingsCodec.POWER_ORIENT, orient, SettingsCodec.POWER_LEN, len, SettingsCodec.POWER_THICK, thick));
                            int[] s = PowerBar.floatSize(look, density, area);
                            String at = Arrays.toString(area) + " density " + density + " orient " + orient + " len " + len + " thick " + thick + " -> " + Arrays.toString(s);
                            // The bar is inside its window, and the window inside the free area
                            check(s[0] > 0 && s[1] > 0 && s[2] > 0 && s[3] > 0, "sizes " + at);
                            check(s[2] <= s[0] && s[3] <= s[1] && s[0] <= area[0] && s[1] <= area[1], "bar in window in area " + at);
                            // The window is as long as the bar, at least; on the long side it is exactly the bar
                            if (orient == 0) {
                                eq(s[2], s[0]);
                            } else {
                                eq(s[3], s[1]);
                            }
                            // Every stored place, and every dragged one, gives a window inside the area
                            for (int fx : new int[] {0, 1, 2500, 5000, 9999, Options.FINE_MAX, -100, 123456}) {
                                for (int fy : new int[] {0, 1, 5000, 8500, Options.FINE_MAX, -1, 99999}) {
                                    int[] b = PowerBar.floatBox(fx, fy, s[0], s[1], area);
                                    check(b[0] >= 0 && b[1] >= 0 && b[0] + s[0] <= area[0] && b[1] + s[1] <= area[1], "box " + Arrays.toString(b) + " " + at);
                                }
                            }
                            for (int px : new int[] {Integer.MIN_VALUE / 2, -1, 0, 7, 1000, Integer.MAX_VALUE / 2}) {
                                int[] b = PowerBar.clampTo(px, px, s[0], s[1], area);
                                check(b[0] >= 0 && b[1] >= 0 && b[0] + s[0] <= area[0] && b[1] + s[1] <= area[1], "clamp " + Arrays.toString(b) + " " + at);
                            }
                        }
                    }
                }
            }
        }
        // Row 7: a drop stores a place that comes back to within a pixel, so it survives a restart; the corners are reachable
        int[] area = {1920, 660, 0, 60};
        PowerBar.Look look = PowerBar.look(new HashMap<String, Object>());
        int[] s = PowerBar.floatSize(look, 2f, area);
        for (int[] corner : new int[][] {{0, 0}, {area[0], 0}, {0, area[1]}, {area[0], area[1]}, {-50, -50}, {area[0] + 500, area[1] + 500}}) {
            int[] at = PowerBar.clampTo(corner[0], corner[1], s[0], s[1], area);
            int[] fine = PowerBar.floatFine(at[0], at[1], s[0], s[1], area);
            int[] back = PowerBar.floatBox(fine[0], fine[1], s[0], s[1], area);
            check(Math.abs(back[0] - at[0]) <= 1 && Math.abs(back[1] - at[1]) <= 1, "the stored place comes back " + Arrays.toString(at) + " " + Arrays.toString(back));
        }
        int[] tl = PowerBar.clampTo(-9, -9, s[0], s[1], area);
        eq(0, tl[0]);
        eq(0, tl[1]);
        int[] br = PowerBar.clampTo(99999, 99999, s[0], s[1], area);
        eq(area[0] - s[0], br[0]);
        eq(area[1] - s[1], br[1]);
        // The stored keys are read with a default, clamped, and a wrong type is the default
        eq(Theme.POWER_FLOAT_X_DEFAULT, PowerBar.floatX(new HashMap<String, Object>()));
        eq(Theme.POWER_FLOAT_Y_DEFAULT, PowerBar.floatY(new HashMap<String, Object>()));
        eq(Options.FINE_MAX, PowerBar.floatX(stored(SettingsCodec.POWER_X, 999999)));
        eq(0, PowerBar.floatY(stored(SettingsCodec.POWER_Y, -5)));
        eq(Theme.POWER_FLOAT_X_DEFAULT, PowerBar.floatX(stored(SettingsCodec.POWER_X, "left")));
        eq(1234, PowerBar.floatX(stored(SettingsCodec.POWER_X, 1234)));
        // r3-10: the same stored place on a rotated area, and on a bigger bar, is still inside: the place is shares of the room, cut again each time
        for (int[] a : new int[][] {{1920, 660, 0, 60}, {660, 1920, 60, 0}, {400, 300, 0, 0}}) {
            for (int len : new int[] {Theme.POWER_LEN_DP_MIN, Theme.POWER_LEN_DP_MAX}) {
                int[] size = PowerBar.floatSize(PowerBar.look(stored(SettingsCodec.POWER_LEN, len)), 2f, a);
                int[] b = PowerBar.floatBox(Options.FINE_MAX, Options.FINE_MAX, size[0], size[1], a);
                check(b[0] + size[0] <= a[0] && b[1] + size[1] <= a[1], "after the area or the size changed");
            }
        }
    }

    static void floatingWindow() throws Exception {
        // r3-9: the window flags are the rail's: touchable, not focusable, never keep-screen-on (128), never full-screen; its size is the box
        int flags = RailWindow.flags();
        eq(0, flags & 16);      // FLAG_NOT_TOUCHABLE
        eq(0, flags & 128);     // FLAG_KEEP_SCREEN_ON
        eq(8, flags & 8);       // FLAG_NOT_FOCUSABLE
        eq(0, flags & 256);     // FLAG_LAYOUT_IN_SCREEN: placed inside the bars, in the free area
        eq(0, flags & 512);     // FLAG_LAYOUT_NO_LIMITS
        int[] spec = RailWindow.spec(false, 40, 50, 300, 48);
        eq(300, spec[0]);
        eq(48, spec[1]);
        eq(flags, spec[3]);
        eq(40, spec[6]);
        eq(50, spec[7]);
        check(spec[0] != Theme.WINDOW_FILL && spec[1] != Theme.WINDOW_FILL && spec[0] != Theme.SCREEN_CHECK_MATCH, "never full-screen");
        String win = flat(code("RailWindow"));
        check(win.contains("staticRailWindowpowerBar(Contextcontext){returnnewRailWindow(context);}"), "the power bar's window is the rail's kind");
        String pw = flat(code("PowerWindow"));
        check(pw.contains("RailWindow.powerBar(context)"), "PowerWindow uses it");
        check(pw.contains("window.placeRail(room[0],room[1],room[2],room[3]);") && pw.contains("PowerControls.glowBox(box[0],box[1],winW+grow[0],winH+grow[1],margin,area)") && pw.contains("intx=dragging?lastX:winX;") && pw.contains("dragging&&look!=null&&look.meterShown()?"), "the window is the box (a meter's is grown only for a drag, C3)");
        for (String banned : new String[] {"edge(", "onDisplay(", "checkWindowOn(", "quickPanel(", "WINDOW_FILL", "hudFlags", "edgeFlags", "QuickPlace", "RailPlace", "railRect", "keepOut"}) {
            check(!pw.contains(banned), "PowerWindow uses " + banned);
        }
        // It is cut to the free area at every drop, again at every size or area change (the tick), and a drag is cut as it goes
        check(pw.contains("window.freeArea()"), "the free area is asked");
        check(pw.contains("PowerBar.floatSize(look,density,area)") && pw.contains("PowerBar.floatBox(fine[0],fine[1],winW,winH,area)"), "every place cuts to the area and the size of the moment");
        check(pw.contains("PowerBar.clampTo(lastX,lastY,winW,winH,area)") && pw.contains("PowerBar.clampTo(originX+Math.round(rawX-startRawX),originY+Math.round(rawY-startRawY),winW,winH,area)"), "a drag is cut");
        check(pw.contains("voidapply(booleanwanted,PowerBar.Looknext){look=next;if(!wanted){hide();return;}place();"), "apply places before it shows, every call");
        // The drop is stored, as shares of the room, and not on a cancel
        check(pw.contains("if(!cancelled&&PowerControls.moved(originX,originY,lastX,lastY)){int[]fine=PowerBar.floatFine(lastX,lastY,winW,winH,window.freeArea());"), "a drop that moved stores the place (C1a: a hold lifted unmoved saves none)");
        check(pw.contains("prefs.writeHud(PowerBar.floatWrites(look,fine[0],fine[1]));"), "the place is stored under the look's own keys and its kind's (D31)");
        // The view: a long-press then a drag; a tap is the host's; a press that slips first is no drag; the window is its box
        String view = flat(code("PowerView"));
        check(view.contains("Anim.after(Theme.Timing.DRAG_HOLD,hold);"), "the long-press is the rail's hold");
        check(view.contains("if(!slipped&&!dragging){dragging=true;downX=lastX;downY=lastY;host.dragStart();nudge.start();}"), "the hold starts the drag (and the one nudge, C2) unless the finger slipped");
        check(view.contains("RailDrag.slipped(rawX-downX,rawY-downY,density)"), "a press that wanders off cancels the hold");
        check(view.contains("if(was){host.dragEnd(cancelled);}elseif(tap){host.tap();}")&&view.contains("booleantap=!was&&!slipped&&!cancelled;"), "a release without a drag or a slip is the host's tap (C1); a slip or a cancel tells nobody");
        check(!view.contains("performClick") && !view.contains("setOnClickListener"), "no click listener");
        eq(0, count(view, "getParent"));
        check(view.contains("Anim.cancel(hold);"), "a lift or a cancel drops the pending hold");
        // The window grows to the touch floor, never past the area
        int[] size = PowerBar.floatSize(PowerBar.look(stored(SettingsCodec.POWER_THICK, Theme.POWER_THICK_DP_MIN)), 1f, new int[] {1920, 720, 0, 0});
        eq(Theme.TOUCH_MIN_DP, size[1]);
        eq(56, Theme.TOUCH_MIN_DP);
        eq(Theme.POWER_THICK_DP_MIN, size[3]);
        int[] vertical = PowerBar.floatSize(PowerBar.look(stored(SettingsCodec.POWER_ORIENT, 1, SettingsCodec.POWER_THICK, Theme.POWER_THICK_DP_MIN)), 1f, new int[] {1920, 720, 0, 0});
        eq(Theme.TOUCH_MIN_DP, vertical[0]);
        check(vertical[3] > vertical[2], "vertical is taller than wide");
        // No keep-out from the rail or the Quick button: the drive hands the window nothing of them
        String drive = flat(code("DriveService"));
        check(drive.contains("newPowerWindow(this,prefs)"), "the window is made with the preferences only");
    }

    /* ------------------------------------------------------------------ the bar on the HUD */

    private static boolean meets(int[] a, int[] b) {
        return a[0] < b[0] + b[2] && a[0] + a[2] > b[0] && a[1] < b[1] + b[3] && a[1] + a[3] > b[1];
    }

    private static boolean inside(int[] box, int[] area) {
        return box[0] >= area[0] && box[1] >= area[1] && box[0] + box[2] <= area[0] + area[2] && box[1] + box[3] <= area[1] + area[3];
    }

    private static boolean meetsCar(HudMode mode, int[] box) {
        if (!PowerHud.room(box)) {
            return false;
        }
        for (int[] c : CarBoxes.on(mode)) {
            if (meets(box, c)) {
                return true;
            }
        }
        return false;
    }

    /** Whether any place at all inside {@code area} is clear of the car's boxes for the mode, by looking at every pixel row and column. */
    private static boolean someClearPlace(HudMode mode, int w, int h, int[] area) {
        for (int x = area[0]; x + w <= area[0] + area[2]; x++) {
            for (int y = area[1]; y + h <= area[1] + area[3]; y++) {
                if (!meetsCar(mode, new int[] {x, y, w, h})) {
                    return true;
                }
            }
        }
        return false;
    }

    private static final int[][] INSETS = {{110, 0, 112, 138}, {0, 0, 0, 0}, {300, 0, 300, 300}, {110, 100, 112, 100}, {200, 40, 100, 200}, {0, 110, 0, 300}};

    /** The cases of the sweep that drew a shorter bar and that drew none (power-bar D5). */
    private static int shorter;
    private static int hidden;
    private static int cases;

    /** One box of the sweep (L11): inside the area, the look's full length and thickness, always drawn, wherever the car's boxes are. */
    private static void sweepBox(HudMode mode, int[] b, int[] area, Map<String, Object> m, String at) {
        cases++;
        PowerBar.Look look = PowerBar.look(m);
        int[] wh = PowerHud.size(look, area);
        check(inside(b, area), "inside the area " + at);
        check(PowerHud.room(b), "always drawn " + at);
        eq(Arrays.asList(wh[0], wh[1]), Arrays.asList(b[2], b[3]));
        // A drag writes the place only: the stored length is never changed by what is drawn
        Map<String, Object> written = PowerHud.drag(m, mode, b[0], b[1]);
        eq(new HashSet<>(Arrays.asList(PowerHud.keys(m, mode))), written.keySet());
        eq(look.hudLen, PowerBar.look(m).hudLen);
    }

    static void hudBoxSweep() {
        int boxes = 0;
        shorter = 0;
        hidden = 0;
        cases = 0;
        for (int[] in : INSETS) {
            for (HudMode mode : HudMode.values()) {
                for (int orient = 0; orient <= 1; orient++) {
                    for (int len : new int[] {Theme.POWER_HUD_LEN_MIN, Theme.POWER_HUD_LEN_DEFAULT, Theme.POWER_HUD_LEN_MAX}) {
                        for (int thick : new int[] {Theme.POWER_HUD_THICK_MIN, Theme.POWER_HUD_THICK_DEFAULT, Theme.POWER_HUD_THICK_MAX}) {
                            Map<String, Object> m = stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR, SettingsCodec.POWER_HUD_ORIENT, orient, SettingsCodec.POWER_HUD_LEN, len, SettingsCodec.POWER_HUD_THICK, thick,
                                    SettingsCodec.HUD_INSET_LEFT, in[0], SettingsCodec.HUD_INSET_TOP, in[1], SettingsCodec.HUD_INSET_RIGHT, in[2], SettingsCodec.HUD_INSET_BOTTOM, in[3]);
                            int[] area = HudPlaces.area(m);
                            int[] b = PowerHud.box(m, mode);
                            String at = mode + " orient " + orient + " " + len + "x" + thick + " insets " + Arrays.toString(in) + " -> " + Arrays.toString(b);
                            check(inside(b, area), "inside the area " + at);
                            // A vertical bar is tall, a horizontal one wide, and its sides are the look's, cut to the area
                            int[] wh = PowerHud.size(PowerBar.look(m), area);
                            check(orient == 0 ? wh[0] == Math.min(len, area[2]) && wh[1] == Math.min(thick, area[3]) : wh[1] == Math.min(len, area[3]) && wh[0] == Math.min(thick, area[2]), "size " + at);
                            sweepBox(mode, b, area, m, at);
                            // Every place that is stored, even one on the car's boxes or outside the display, is cut and moved
                            for (int[] at2 : new int[][] {{0, 0}, {700, 140}, {1439, 479}, {-500, -500}, {5000, 5000}, {900, 220}}) {
                                Map<String, Object> m2 = new HashMap<>(m);
                                m2.putAll(stored(SettingsCodec.POWER_HUD_KEYS[mode.ordinal()][0], at2[0], SettingsCodec.POWER_HUD_KEYS[mode.ordinal()][1], at2[1]));
                                sweepBox(mode, PowerHud.box(m2, mode), area, m2, "stored " + Arrays.toString(at2) + " " + at);
                                boxes++;
                            }
                        }
                    }
                }
            }
        }
        check(boxes > 1000, "swept " + boxes);
        // Nothing is drawn shorter or hidden by the car's boxes any more (L11)
        eq(0, shorter);
        eq(0, hidden);
        // The box without room has no size
        check(!PowerHud.room(new int[] {5, 5, 0, 0}), "a zero box is not a bar");
        System.out.println("hudBoxSweep: " + cases + " cases (" + boxes + " stored places), " + shorter + " drawn shorter, " + hidden + " not drawn");
        // Row 13: the biggest bar, at the default area, has a clear place in every mode (the Theme maxima were chosen so)
        for (HudMode mode : HudMode.values()) {
            for (int orient = 0; orient <= 1; orient++) {
                Map<String, Object> m = stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR, SettingsCodec.POWER_HUD_ORIENT, orient, SettingsCodec.POWER_HUD_LEN, Theme.POWER_HUD_LEN_MAX, SettingsCodec.POWER_HUD_THICK,
                        Theme.POWER_HUD_THICK_MAX);
                int[] b = PowerHud.box(m, mode);
                check(PowerHud.room(b) && inside(b, HudPlaces.area(m)), "the largest bar is clear: " + mode + " " + orient + " " + Arrays.toString(b));
                int[] whole = HudPlaces.area(m);
                // L9, L10a: the default sits 380 px across and 310 px down from the area, so with the band on the longest bar is drawn where it has room; exact boxes (default area, switch on)
                int[][][] want = {{{570, 298, 600, 44}, {575, 0, 44, 342}}, {{728, 298, 600, 44}, {575, 0, 44, 342}}, {{570, 298, 600, 44}, {390, 0, 44, 342}}};   // L11, D31, CP50: the bar over every car box (Dynamic cut to the area), the vertical kind at its own default
                eq(Arrays.toString(want[mode.ordinal()][orient]), Arrays.toString(b));
            }
        }
        // The default (L9, CP50) is 460 px across (650 in Dynamic) and 310 px down from the area's left and top, as the pad shows it
        int[] area = HudPlaces.area(new HashMap<String, Object>());
        for (HudMode dm : HudMode.values()) {
            int[] d = PowerHud.box(stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR), dm);
            eq(area[0] + (dm == HudMode.DYNAMIC ? 650 : 460), d[0]);
            eq(area[1] + 310, d[1]);
            eq(460, Theme.POWER_HUD_DEFAULT_ACROSS);
            eq(650, Theme.POWER_HUD_DEFAULT_ACROSS_DYNAMIC);
            eq(310, Theme.POWER_HUD_DEFAULT_DOWN);
        }
        // Each mode keeps its own place
        Map<String, Object> m = stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR, SettingsCodec.POWER_HUD_KEYS[0][0], 150, SettingsCodec.POWER_HUD_KEYS[0][1], 300);
        eq(150, PowerHud.box(m, HudMode.STANDARD)[0]);
        check(PowerHud.box(m, HudMode.DYNAMIC)[0] != 150, "another mode has no place of its own");
        eq(Arrays.asList(150, 300), Arrays.asList(PowerHud.stored(m, HudMode.STANDARD)[0], PowerHud.stored(m, HudMode.STANDARD)[1]));
        check(PowerHud.stored(m, HudMode.DYNAMIC) == null, "none stored");
        check(PowerHud.stored(stored(SettingsCodec.POWER_HUD_KEYS[0][0], "x", SettingsCodec.POWER_HUD_KEYS[0][1], 5), HudMode.STANDARD) == null, "a wrong type is none");
    }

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

        Map<String, Object> snapshot(String... keys) {
            Map<String, Object> s = new HashMap<>();
            for (String k : keys) {
                s.put(k, m.get(k));
            }
            return s;
        }
    }

    private static LayoutModel model(Mem store) {
        LayoutModel lm = new LayoutModel(store, new HudModes(), new Clock());
        lm.touch(40);
        lm.open();
        return lm;
    }

    /** A page with the sign and the arrows off, so a touch on the bar is the bar's. */
    private static Mem bare() {
        Mem mem = new Mem();
        mem.m.put(SettingsCodec.HUD_ON, false);
        mem.m.put(SettingsCodec.HUD_SIGNALS, false);
        mem.m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR);
        return mem;
    }

    static void layoutDrag() {
        int drags = 0;
        for (HudMode mode : HudMode.values()) {
            for (int orient = 0; orient <= 1; orient++) {
                for (int len : new int[] {Theme.POWER_HUD_LEN_MIN, Theme.POWER_HUD_LEN_DEFAULT, Theme.POWER_HUD_LEN_MAX}) {
                    for (int thick : new int[] {Theme.POWER_HUD_THICK_MIN, Theme.POWER_HUD_THICK_MAX}) {
                        for (int tx = 0; tx <= Theme.HUD_WIDTH_PX; tx += 160) {
                            for (int ty = 0; ty <= Theme.HUD_HEIGHT_PX; ty += 80) {
                                Mem mem = bare();
                                mem.m.put(SettingsCodec.POWER_HUD_ORIENT, orient);
                                mem.m.put(SettingsCodec.POWER_HUD_LEN, len);
                                mem.m.put(SettingsCodec.POWER_HUD_THICK, thick);
                                LayoutModel lm = model(mem);
                                lm.choose(mode);
                                eq(mode, lm.mode());
                                int[] area = lm.area();
                                int[] was = lm.power();
                                if (!PowerHud.room(was)) {
                                    // No room in this mode (power-bar D5): nothing is drawn and nothing can be touched
                                    check(!lm.powerOn(), "no room is not on");
                                    check(lm.hit(was[0], was[1]) != LayoutModel.Part.POWER, "a bar with no room is not touched");
                                    continue;
                                }
                                Map<String, Object> snap = mem.snapshot(PowerHud.allKeys());
                                String at = mode + " orient " + orient + " " + len + "x" + thick + " to " + tx + "," + ty;
                                // Row 8: the finger takes the bar, drags it to a point, and lets go
                                eq(LayoutModel.Part.POWER, lm.hit(was[0] + was[2] / 2f, was[1] + was[3] / 2f));
                                check(lm.down(was[0] + was[2] / 2f, was[1] + was[3] / 2f), "the bar takes the touch " + at);
                                eq(LayoutModel.Part.POWER, lm.dragging());
                                eq(len, PowerBar.look(mem.m).hudLen);
                                eq(mode, lm.owner());
                                eq(Arrays.asList(PowerHud.keys(mem.m, mode)), Arrays.asList(lm.dragKeys()));
                                lm.move(tx, ty);
                                int[] live = lm.power();
                                check(inside(live, area), "inside the area while dragging " + at);
                                LayoutModel.Entry e = lm.up();
                                eq(len, PowerBar.look(mem.m).hudLen);
                                eq(thick, PowerBar.look(mem.m).hudThick);
                                int[] now = lm.power();
                                check(inside(now, area), "inside the area " + at);
                                // One entry when it ended somewhere else, none when it ended where it began
                                eq(!Arrays.equals(was, now), e != null);
                                if (e != null) {
                                    eq("HUD power bar · " + mode.label, e.label);
                                    eq(mode, e.mode);
                                    eq(Arrays.asList(PowerHud.keys(mem.m, mode)), Arrays.asList(e.keys));
                                    check(PowerHud.stored(mem.m, mode) != null, "the place is stored for the mode " + at);
                                } else {
                                    eq(snap, mem.snapshot(PowerHud.allKeys()));
                                }
                                // Only the edited mode's two keys were written, and nothing else on the page
                                for (HudMode other : HudMode.values()) {
                                    if (other != mode) {
                                        check(PowerHud.stored(mem.m, other) == null, "another mode's place is untouched " + at);
                                    }
                                }
                                for (String k : mem.m.keySet()) {
                                    check(k.startsWith("pw_") || k.equals(SettingsCodec.HUD_ON) || k.equals(SettingsCodec.HUD_SIGNALS), "no stray key " + k);
                                }
                                // The Undo snapshot of the entry's keys puts the place back
                                mem.write(snap);
                                eq(Arrays.toString(was), Arrays.toString(lm.power()));
                                drags++;
                            }
                        }
                    }
                }
            }
        }
        check(drags > 1000, "dragged " + drags);
        // The bar is off: it is not drawn and not touched
        Mem off = bare();
        off.m.put(SettingsCodec.POWER_HUD, false);
        LayoutModel lo = model(off);
        check(!lo.powerOn(), "off");
        int[] box = lo.power();
        check(lo.hit(box[0] + box[2] / 2f, box[1] + box[3] / 2f) != LayoutModel.Part.POWER, "an off bar cannot be touched");
        // The order of a touch: the sign wins over the bar, an arrow over the bar, the bar over a side
        Mem both = new Mem();
        both.m.put(SettingsCodec.HUD_SIGNALS, false);
        LayoutModel lb = model(both);
        int[] sign = lb.shown();
        int[] pbox = lb.power();
        if (meets(new int[] {sign[0], sign[1], sign[2], sign[2]}, pbox)) {
            eq(LayoutModel.Part.SIGN, lb.hit(sign[0] + sign[2] / 2f, sign[1] + sign[2] / 2f));
        }
        // D5 hit order: inside its box the bar is taken, even on the bottom line; outside the box a side within reach keeps the touch
        // L9: the default is no longer on the bottom line, so the bar is stored there (cut to the area's bottom) for this order of touches
        Mem bottom = bare();
        bottom.m.put(SettingsCodec.POWER_HUD_KEYS[0][0], 400);
        bottom.m.put(SettingsCodec.POWER_HUD_KEYS[0][1], 1000);
        LayoutModel ls = model(bottom);
        int[] sb = ls.power();
        int[] sa = ls.area();
        eq(sa[1] + sa[3], sb[1] + sb[3]);
        eq(LayoutModel.Part.POWER, ls.hit(sb[0] + sb[2] / 2f, sb[1] + sb[3] - 1));
        eq(LayoutModel.Part.BOTTOM, ls.hit(sb[0] + sb[2] / 2f, sb[1] + sb[3] + 5));
        eq(LayoutModel.Part.BOTTOM, ls.hit(sb[0] + sb[2] + 10, sb[1] + sb[3]));
        // Reset area: the edited mode's two keys only; another mode's place stays; nothing floating
        Mem mem = bare();
        for (HudMode mode : HudMode.values()) {
            mem.m.put(SettingsCodec.POWER_HUD_KEYS[mode.ordinal()][0], 400 + 20 * mode.ordinal());
            mem.m.put(SettingsCodec.POWER_HUD_KEYS[mode.ordinal()][1], 200);
        }
        mem.m.put(SettingsCodec.POWER_X, 1234);
        mem.m.put(SettingsCodec.POWER_Y, 4321);
        LayoutModel lm = model(mem);
        lm.choose(HudMode.DYNAMIC);
        LayoutModel.Entry reset = lm.prepareReset();
        check(reset != null, "a Reset entry");
        Set<String> keys = new HashSet<>(Arrays.asList(reset.keys));
        for (String k : PowerHud.keys(HudMode.DYNAMIC)) {
            check(keys.contains(k) && reset.writes.containsKey(k) && reset.writes.get(k) == null, "Reset removes " + k);
        }
        for (HudMode other : new HudMode[] {HudMode.STANDARD, HudMode.NAVIGATION}) {
            for (String k : PowerHud.keys(other)) {
                check(!keys.contains(k) && !reset.writes.containsKey(k), "Reset leaves " + k);
            }
        }
        for (String k : new String[] {SettingsCodec.POWER_X, SettingsCodec.POWER_Y}) {
            check(!keys.contains(k) && !reset.writes.containsKey(k), "Reset leaves the floating place " + k);
        }
        for (String k : SettingsCodec.POWER_KEYS) {
            check(!keys.contains(k), "Reset area leaves the look key " + k);
        }
        // D11: the mode's two keys and the edge band's position, which Layout's Reset place takes back to the centre
        eq(5, PowerHud.reset(HudMode.DYNAMIC).size());   // D31: the bar kind's two, the bar look's own two, and the edge position
        check(PowerHud.reset(HudMode.DYNAMIC).containsKey(SettingsCodec.POWER_EDGE_POS), "Reset place takes the edge position");
        eq(3 * (3 * 2 + 29 * 2), PowerHud.allKeys().length);   // D31: three kinds and 29 look slots, in every mode
    }

    static void hudWindow() throws Exception {
        // r3-8: the window is wanted for the bar alone, and covers the display while it shows
        check(HudLayout.windowWanted(false, false, false, true), "the bar alone wants the window");
        check(!HudLayout.windowWanted(false, false, false, false), "nothing wants none");
        check(HudLayout.windowWanted(true, false, false, false) && HudLayout.windowWanted(false, true, false, false) && HudLayout.windowWanted(false, false, true, false), "the other terms still do");
        int[] area = HudLayout.fullArea();
        int[] w = HudLayout.windowAt(false, false, false, true, 300, 100, 45, area);
        eq(Arrays.asList(0, 0, Theme.HUD_WIDTH_PX, Theme.HUD_HEIGHT_PX), Arrays.asList(w[0], w[1], w[2], w[3]));
        String drive = flat(code("DriveService"));
        check(drive.contains("HudLayout.windowWanted(sign,HudWindow.borderOn(),arrows,hudBar,meter!=null,bsm)"), "applyHud passes the bar's term");
        String window = flat(code("HudWindow"));
        check(window.contains("HudLayout.windowAt(sign.look.edge,preview,guides,arrowsOn||powerOn||bsmCfg.on||bsmDemoOn,"), "the window is the display while the bar shows");
        check(window.contains("booleanon=wanted&&PowerHud.room(box);"), "a box with no room draws nothing");
        check(window.contains("if(powerOn==on&&look.sameAs(powerLook)&&java.util.Arrays.equals(powerBox,box)){return;}"), "a change of look reaches the open window");
        // The drawing: the view draws the bar in display pixels, after the sign and before the border lines
        String view = flat(code("HudView"));
        check(view.contains("if(powerShow){power.draw(c,powerBox[0],powerBox[1]);}"), "the bar is drawn");
        check(view.indexOf("power.draw(") > view.indexOf("c.drawPath(arrowPath,arrow);") && view.indexOf("power.draw(") < view.indexOf("drawGuides(c);"), "after the arrows, before the guides");
        // It redraws only when something changed
        check(view.contains("if(moved||looks){invalidate();}"), "the view redraws only on a change");
        check(flat(code("PowerBarDraw")).contains("booleanchanged=look==null||modeChanged||edgeChanged||up!=vertical||w!=width||h!=height||!PowerBar.sameShares(stepped,PowerBar.litCells(next),accel,regen,a,r)||!same(look,next);"), "the bar remembers what it drew");
        // The window passes the drive's shares, and a preview window its demo ones
        check(window.contains("returndemoOn?demoAccel:preview?Theme.POWER_PREVIEW_ACCEL_PCT/(double)Theme.PERCENT:powerAccel;"), "a preview shows the demo share");
        // Row 13: at every size the HUD bar fits the area; the bar is cut to the area's sides
        for (int[] in : INSETS) {
            for (int orient = 0; orient <= 1; orient++) {
                for (int len = Theme.POWER_HUD_LEN_MIN; len <= Theme.POWER_HUD_LEN_MAX; len += Theme.POWER_HUD_LEN_STEP) {
                    PowerBar.Look look = PowerBar.look(stored(SettingsCodec.POWER_HUD_ORIENT, orient, SettingsCodec.POWER_HUD_LEN, len));
                    int[] a = HudLayout.area(in[0], in[1], in[2], in[3]);
                    int[] s = PowerHud.size(look, a);
                    check(s[0] <= a[2] && s[1] <= a[3] && s[0] > 0 && s[1] > 0, "size in the area " + Arrays.toString(in) + " " + len);
                }
            }
        }
    }

    /* ------------------------------------------------------------------ the glide and the zero (power-bar D6, D6a) */

    /** A frame loop that only counts, so the glide's requests can be seen. */
    private static final class Loop implements PowerGlide.Loop {
        boolean on;
        int starts;

        @Override
        public void start() {
            on = true;
            starts++;
        }

        @Override
        public void stop() {
            on = false;
        }
    }

    static void zeroShare() throws Exception {
        // C1 C14: at rest nothing is lit and no sliver is filled, in both styles and both orientations
        int n = Theme.POWER_SEGMENTS;
        for (boolean vertical : new boolean[] {false, true}) {
            float[][] none = PowerBar.bands(vertical, 100, 100, 0, 0);
            check(none[0][2] - none[0][0] == 0 || none[0][3] - none[0][1] == 0, "no acceleration sliver at rest");
            check(none[1][2] - none[1][0] == 0 || none[1][3] - none[1][1] == 0, "no regeneration sliver at rest");
            for (int i = 0; i < 2 * n; i++) {
                eq(PowerBar.CELL_OFF, PowerBar.cellState(vertical, n, i, PowerBar.lit(0, n), PowerBar.lit(0, n)));
                // C2: the two tiny shares light nothing once the zero rule has been applied
                eq(PowerBar.CELL_OFF, PowerBar.cellState(vertical, n, i, PowerBar.lit(PowerBar.zero(0.01), n), PowerBar.lit(PowerBar.zero(0.019), n)));
            }
            // C3: 0.06 is one cell and a solid 6 % of the half; 0.05 is one cell; C4: 0.04 and 0.045 are none, and 0.04 is still a 4 % solid band
            eq(1, PowerBar.lit(0.06, n));
            eq(1, PowerBar.lit(0.05, n));
            eq(0, PowerBar.lit(0.045, n));
            eq(0, PowerBar.lit(0.04, n));
            for (double share : new double[] {0.06, 0.04}) {
                float[][] b = PowerBar.bands(vertical, 100, 100, share, 0);
                near(share * 50, vertical ? b[0][3] - b[0][1] : b[0][2] - b[0][0], 1e-4);
            }
            eq(PowerBar.CELL_ACCEL, PowerBar.cellState(vertical, n, vertical ? n - 1 : n, 1, 0));
        }
        eq(0.0, PowerBar.zero(0.01));
        eq(0.0, PowerBar.zero(0.019));
        eq(0.02, PowerBar.zero(0.02));
        eq(0.5, PowerBar.zero(0.5));
        eq(0.0, PowerBar.zero(0));
        eq(0.02, Theme.POWER_ZERO_SHARE);
        eq(0.005, Theme.POWER_SNAP);
        // C20 C12 through the feed: depth 1 and 2 at Full 100 are nothing and 0.02, at Full 5 they are 0.2 and 0.4; the zero rule runs on the target, before the smoothing
        Car car = new Car();
        Seen seen = new Seen();
        PowerFeed feed = new PowerFeed(car, new Ticks(), new Clock(), seen);
        feed.look(PowerBar.look(stored(SettingsCodec.POWER_REGEN_EST, 0)));
        feed.start();
        car.accel = "1";
        feed.poll();
        eq(0.0, seen.accel);
        car.accel = "2";
        feed.poll();
        eq(0.02, seen.accel);
        feed.look(PowerBar.look(stored(SettingsCodec.POWER_FULL, 5)));
        car.accel = "1";
        feed.poll();
        near(0.2, seen.accel, 1e-12);
        car.accel = "2";
        feed.poll();
        near(0.4, seen.accel, 1e-12);
        // C12: a regeneration code is the same share as 0.12.0 when it is above the zero share, with the brake switch off and on
        car.accel = "0";
        car.flow = REGEN;
        feed.look(PowerBar.look(stored(SettingsCodec.POWER_REGEN_EST, 0)));
        feed.poll();
        near(Theme.POWER_REGEN_ON_PCT / 100.0, seen.regen, 1e-12);
        feed.look(PowerBar.look(stored(SettingsCodec.POWER_BRAKE, true, SettingsCodec.POWER_BRAKE_FULL, 20, SettingsCodec.POWER_REGEN_LEN, 100)));
        car.brake = "10";
        feed.poll();
        near(0.5, seen.regen, 1e-12);
        car.brake = "0.3";   // 0.015 of the scale: under the zero share
        feed.poll();
        eq(0.0, seen.regen);
        car.brake = "0.4";   // exactly the zero share: it shows
        feed.poll();
        near(0.02, seen.regen, 1e-12);
        // The zero rule is the feed's alone: it is never applied to a drawn value
        for (String file : new String[] {"PowerGlide", "PowerBarDraw", "PowerView", "HudView", "PowerWindow"}) {
            String src = code(file);
            check(!src.contains("POWER_ZERO_SHARE") && !src.contains("PowerBar.zero("), file + " applies the zero rule to a drawn value");
        }
        String f = flat(code("PowerFeed"));
        check(f.contains("PowerBar.zero(PowerBar.accel(pedal,l.full))") && f.contains("PowerBar.zero(regen(l,flow,pedal,now))") && f.contains("returnPowerBar.regen(flow,brake,l.brake,l.brakeFull,l.regenLen);"), "the feed zeroes the targets, the regeneration from either path");
        check(f.indexOf("PowerBar.zero(regen(") < f.indexOf("PowerBar.ease("), "before the smoothing");
    }

    static void easeSnap() {
        // C5: a release with the strongest smoothing reaches exactly 0 in a finite number of polls, and then no cell is lit
        long strong = Theme.POWER_SMOOTH_MS[2];
        double v = 1;
        int polls = 0;
        while (v != 0 && polls < 200) {
            v = PowerBar.ease(v, 0, Theme.POWER_POLL_MS, strong);
            polls++;
        }
        eq(0.0, v);
        check(polls < 60, "finite: " + polls);
        eq(0, PowerBar.lit(v, Theme.POWER_SEGMENTS));
        // The same through the feed, with the zero rule and the elapsed clock
        Car car = new Car();
        Clock clock = new Clock();
        Seen seen = new Seen();
        PowerFeed feed = new PowerFeed(car, new Ticks(), clock, seen);
        feed.look(PowerBar.look(stored(SettingsCodec.POWER_SMOOTH, 2)));
        car.accel = "100";
        feed.start();
        eq(1.0, seen.accel);
        car.accel = "0";
        int n = 0;
        while (seen.accel != 0 && n < 200) {
            clock.t += Theme.POWER_POLL_MS;
            feed.poll();
            n++;
        }
        eq(0.0, seen.accel);
        eq(0, PowerBar.lit(seen.accel, Theme.POWER_SEGMENTS));
        // Within the snap of a target it lands on it; further away it does not
        eq(0.5, PowerBar.ease(0.5 - Theme.POWER_SNAP / 2, 0.5, 10, strong));
        check(PowerBar.ease(0.5 - 2 * Theme.POWER_SNAP, 0.5, 10, strong) < 0.5, "outside the snap it is still easing");
        // Segmented redraws only when a lit count changes; solid when a share does
        PowerBar.Look fixedBar = PowerBar.look(stored(SettingsCodec.POWER_COLOUR_MODE, 0));
        PowerBar.Look levelBar = PowerBar.look(stored(SettingsCodec.POWER_COLOUR_MODE, 1));
        check(PowerBar.sameDrawn(fixedBar, false, Theme.POWER_SEGMENTS, 0.51, 0, 0.54, 0), "0.51 and 0.54 are both 5 cells, in one colour (Fixed)");
        check(!PowerBar.sameDrawn(levelBar, false, Theme.POWER_SEGMENTS, 0.51, 0, 0.54, 0), "the same 5 cells in a colour that moved with the level redraw (D31a)");
        check(!PowerBar.sameShares(true, Theme.POWER_SEGMENTS, 0.54, 0, 0.56, 0), "5 then 6 cells");
        check(!PowerBar.sameShares(true, Theme.POWER_SEGMENTS, 0, 0.1, 0, 0.2), "regeneration lit count changes");
        check(!PowerBar.sameShares(false, Theme.POWER_SEGMENTS, 0.51, 0, 0.54, 0), "a solid bar redraws on any share");
        check(PowerBar.sameShares(false, Theme.POWER_SEGMENTS, 0.5, 0.25, 0.5, 0.25), "and not on none");
    }

    /** D31a: set() says "draw" for a colour that moved while no lit count did (a stepped bar at Changes with level, and the LED edge); at rest and in Fixed it says no. */
    static void steppedColour() throws Exception {
        Object[][] cases = {
            {4, 0.375, 0.622, PowerBar.LOOK_BAR},
            {10, 0.15, 0.249, PowerBar.LOOK_BAR},
            {10, 0.15, 0.249, PowerBar.LOOK_EDGE_LED},
        };
        for (Object[] c : cases) {
            int segs = (Integer) c[0];
            double from = (Double) c[1];
            double to = (Double) c[2];
            int id = (Integer) c[3];
            boolean edge = id == PowerBar.LOOK_EDGE_LED;
            for (int mode : new int[] {0, 1}) {
                PowerBar.Look l = PowerBar.look(stored(SettingsCodec.POWER_STYLE, PowerBar.SEGMENTED, SettingsCodec.POWER_SEGMENTS, segs, SettingsCodec.POWER_FILL, PowerBar.STEP,
                        SettingsCodec.POWER_COLOUR_MODE, mode, SettingsCodec.POWER_HUD_LOOK, id, SettingsCodec.POWER_SMOOTH, 0));
                check(PowerBar.lit(from, PowerBar.litCells(l)) == PowerBar.lit(to, PowerBar.litCells(l)), "the case keeps the lit count");
                PowerBarDraw draw = shell(PowerBarDraw.class);
                draw.place(l.vis, l.op, l.hudLook);
                if (edge) {
                    draw.edge(new int[] {0, 0, 1600, 849}, new int[] {100, 100, 400, 20});
                }
                check(draw.set(l, false, 400, 40, from, 0), "the first set draws");
                check(!draw.set(l, false, 400, 40, from, 0), "the same again does not");
                boolean moved = draw.set(l, false, 400, 40, to, 0);
                check(moved == (mode == 1), "segs " + segs + " look " + id + " mode " + mode + ": same lit count, redraw " + moved);
                check(!draw.set(l, false, 400, 40, to, 0), "and then at rest no redraw");
            }
        }
    }

    /** One poll's drawn value of a look that shows {@code show}: acceleration first, else regeneration, as a meter picks its side. */
    private static double drawnOf(PowerGlide g, int show) {
        if (show == PowerBar.SHOW_ACCEL) {
            return g.accel();
        }
        if (show == PowerBar.SHOW_REGEN) {
            return g.regen();
        }
        return g.accel() > 0 ? g.accel() : g.regen();
    }

    private static int sideOf(int show, double accel, double regen) {
        if (show != PowerBar.SHOW_REGEN && accel > 0) {
            return 1;
        }
        return show != PowerBar.SHOW_ACCEL && regen > 0 ? 2 : 0;
    }

    /** What a script does to a glide fed by the real feed: the drops of the drawn value to 0 at a poll, and the drops that were no change of the drawn side. */
    private static int[] glideRun(String[][] script, int show, int smooth, boolean oneSide) throws Exception {
        final Clock clock = new Clock();
        final PowerGlide g = new PowerGlide(clock, new PowerGlide.Loop() {
            @Override
            public void start() {
            }

            @Override
            public void stop() {
            }
        });
        g.oneSide(oneSide);
        g.show(show);
        final int[] out = {0, 0};
        final int showNow = show;
        Car car = new Car();
        PowerFeed feed = new PowerFeed(car, new Ticks(), clock, new PowerFeed.Listener() {
            @Override
            public void onStop() {
            }

            @Override
            public void onPower(double a, double r) {
                double pre = drawnOf(g, showNow);
                int was = sideOf(showNow, g.accel(), g.regen());
                g.to(a, r);
                double post = drawnOf(g, showNow);
                if (pre > 0 && post == 0 && (a > 0 || r > 0)) {
                    out[0]++;
                    int now = sideOf(showNow, a, r);
                    if (!(now != 0 && now != was)) {
                        out[1]++;
                    }
                }
            }
        });
        feed.look(PowerBar.look(stored(SettingsCodec.POWER_REGEN_EST, 0, SettingsCodec.POWER_SMOOTH, smooth, SettingsCodec.POWER_SHOW, show)));
        for (int i = 0; i < script.length; i++) {
            car.accel = script[i][0];
            car.flow = script[i][1];
            if (i == 0) {
                feed.start();
            } else {
                feed.poll();
            }
            // the frames between polls: the drawn value only moves by the glide
            for (int k = 0; k < Theme.POWER_POLL_MS / 50; k++) {
                clock.t += 50;
                g.frame();
            }
        }
        return out;
    }

    /** D31a: pedal press from regen, 10-12 % pedal held with regen, strong smoothing on a lift, each way of Show, every smoothing: no drop to 0 that the old glide lacks, but at a change of the drawn side. */
    static void oneSideGlide() throws Exception {
        String[][] press = new String[14][];
        String[] pedal = {"0", "0", "4", "8", "13", "17", "22", "28", "35", "40", "40", "40", "40", "40"};
        for (int i = 0; i < press.length; i++) {
            press[i] = new String[] {pedal[i], REGEN};
        }
        String[][] hold = new String[16][];
        String[] held = {"0", "10", "12", "11", "10", "12", "11", "10", "12", "11", "10", "12", "11", "10", "12", "11"};
        for (int i = 0; i < hold.length; i++) {
            hold[i] = new String[] {held[i], REGEN};
        }
        String[][] lift = new String[14][];
        String[] down = {"100", "100", "100", "60", "30", "10", "5", "0", "0", "0", "0", "0", "0", "0"};
        for (int i = 0; i < lift.length; i++) {
            lift[i] = new String[] {down[i], i < 4 ? "0" : REGEN};
        }
        String[][] clean = new String[12][];
        for (int i = 0; i < clean.length; i++) {
            clean[i] = i < 5 ? new String[] {"60", "0"} : new String[] {"0", REGEN};
        }
        String[][][] scripts = {press, hold, lift, clean};
        String[] names = {"press", "hold", "lift", "clean"};
        int cases = 0;
        for (int sc = 0; sc < scripts.length; sc++) {
            for (int show : new int[] {PowerBar.SHOW_BOTH, PowerBar.SHOW_ACCEL, PowerBar.SHOW_REGEN}) {
                for (int smooth = 0; smooth < Theme.POWER_SMOOTH_MS.length; smooth++) {
                    int[] old = glideRun(scripts[sc], show, smooth, false);
                    int[] now = glideRun(scripts[sc], show, smooth, true);
                    eq(0, old[0]);
                    eq(0, now[0]);   // seamless signed glide: zero discontinuous drops to 0 at any poll
                    eq(0, now[1]);
                    cases++;
                }
            }
        }
        // Seamless signed zero-crossing at 60 fps: +60% -> -100% -> +60% crosses 0 smoothly with zero jump and zero reversal
        for (int smooth = 0; smooth < Theme.POWER_SMOOTH_MS.length; smooth++) {
            final Clock clk = new Clock();
            final PowerGlide g = new PowerGlide(clk, new PowerGlide.Loop() {
                @Override
                public void start() {
                }

                @Override
                public void stop() {
                }
            });
            g.oneSide(true);
            g.show(PowerBar.SHOW_BOTH);
            Car car = new Car();
            car.accel = "60";
            car.flow = "0";
            PowerFeed feed = new PowerFeed(car, new Ticks(), clk, new PowerFeed.Listener() {
                @Override
                public void onPower(double a, double r) {
                    g.to(a, r);
                }

                @Override
                public void onStop() {
                    g.stop();
                }
            });
            feed.look(PowerBar.look(stored(SettingsCodec.POWER_REGEN_EST, 0, SettingsCodec.POWER_SMOOTH, smooth, SettingsCodec.POWER_REGEN_LEN, 100)));
            feed.start();
            double prev = g.accel() - g.regen();
            boolean crossedDown = false;
            boolean crossedUp = false;
            for (int ms = 16; ms <= 3200; ms += 16) {
                clk.t = ms;
                if (ms >= 400 && ms < 1800) {
                    car.accel = "0";
                    car.flow = REGEN;
                } else if (ms >= 1800) {
                    car.accel = "60";
                    car.flow = "0";
                }
                if (ms % 200 < 16) {
                    feed.poll();
                }
                g.frame();
                double net = g.accel() - g.regen();
                check(Math.abs(net - prev) < 0.12, "no frame jump at smooth " + smooth + " ms=" + ms + ": " + prev + " -> " + net);
                if (ms >= 424 && ms < 1800) {
                    check(net <= prev + 1e-9, "monotonic down across 0 at smooth " + smooth + " ms=" + ms);
                }
                if (ms >= 1824) {
                    check(net >= prev - 1e-9, "monotonic up across 0 at smooth " + smooth + " ms=" + ms);
                }
                if (prev > 0 && net <= 0) {
                    crossedDown = true;
                }
                if (ms >= 1800 && prev < 0 && net >= 0) {
                    crossedUp = true;
                }
                prev = net;
            }
            check(crossedDown && crossedUp, "crossed 0 seamlessly both ways at smooth " + smooth);
        }
        eq(36, cases);
    }

    static void glide() {
        // C6: a step 0 to 1 with smoothing off passes between the values on frames and is 1 at the glide time; it is not one jump
        eq(240L, Theme.POWER_GLIDE_MS);
        check(Theme.POWER_GLIDE_MS > Theme.POWER_POLL_MS, "the glide outlasts the poll, so a late poll does not stall it");
        Clock clock = new Clock();
        Loop loop = new Loop();
        PowerGlide g = new PowerGlide(clock, loop);
        g.to(0, 0);
        check(!loop.on && !g.active(), "the first target is taken as it is: no motion");
        long t0 = clock.t;
        g.to(1, 0.5);
        check(loop.on && g.active(), "a new target asks for frames");
        eq(0.0, g.accel());
        clock.t += 100;
        near(100 / 240.0, g.accel(), 1e-12);
        near(0.5 * 100 / 240.0, g.regen(), 1e-12);
        double last = -1;
        boolean between = false;
        for (int i = 0; i < 40; i++) {
            double a = g.accel();
            check(a >= last && a <= 1, "monotonic and never past the target: " + a);
            between |= a > 0 && a < 1;
            last = a;
            clock.t += 6;
        }
        check(between, "it passed through between-values");
        // C7: it ends by the clock, exactly on the target, and then no frame is wanted
        clock.t = t0 + 239;
        check(g.active() && g.accel() < 1, "just before the glide time it is still moving");
        clock.t = t0 + 240;
        check(!g.active(), "ended by time");
        eq(1.0, g.accel());
        eq(0.5, g.regen());
        g.frame();
        check(!loop.on, "the frame after the end stops the loop");
        int starts = loop.starts;
        g.to(1, 0.5);
        eq(starts, loop.starts);
        check(!loop.on, "a steady value asks for no frame");
        g.frame();
        check(!loop.on, "and a frame at rest keeps it stopped");
        // C8: a new value at 100 ms starts from the drawn value: no jump, monotonic, ends exactly on the new target
        clock.t = 9000;
        g.to(0, 0);
        clock.t += 100;
        double drawn = g.accel();
        near(1 - 100 / 240.0, drawn, 1e-12);
        g.to(1, 0.5);
        eq(drawn, g.accel());
        last = drawn;
        for (int i = 1; i <= 24; i++) {
            clock.t += 10;
            double a = g.accel();
            check(a >= last - 1e-12 && a <= 1, "no jump back at " + i + ": " + a);
            last = a;
        }
        eq(1.0, g.accel());
        // the same target again mid-glide changes nothing (no restart)
        clock.t = 20000;
        g.to(0, 0);
        clock.t += 50;
        double mid = g.accel();
        g.to(0, 0);
        eq(mid, g.accel());
        // A glide to the value that is drawn already still runs by the clock, not by a compare of the values
        clock.t = 30000;
        g.to(1, 1);
        clock.t += 120;
        double half = g.accel();
        g.to(half, g.regen());
        check(g.active(), "a glide ends by the clock, not by a compare");
        clock.t += Theme.POWER_GLIDE_MS;
        check(!g.active(), "and is over after the glide time");
        eq(half, g.accel());
        // C21: a negative elapsed time counts as none: the value is where the glide began, never behind it
        clock.t = 40000;
        g.snap(0.2, 0.2);
        g.to(0.9, 0.9);
        clock.t -= 50;
        eq(0.2, g.accel());
        check(g.active(), "still moving");
        // zero is not applied to a drawn value: a share in the glide between 0 and 0.02 is shown as it is
        clock.t = 50000;
        g.snap(0, 0);
        g.to(0.02, 0);
        clock.t += 60;
        near(0.005, g.accel(), 1e-12);
    }

    static void glideStop() throws Exception {
        // C9: a stop is 0 at once and ends the loop; a reading of 0 glides there; the next value after a stop is taken as it is (a reshow snaps)
        Clock clock = new Clock();
        Loop loop = new Loop();
        PowerGlide g = new PowerGlide(clock, loop);
        g.to(0, 0);
        g.to(1, 1);
        clock.t += 100;
        check(g.accel() > 0 && loop.on, "mid-glide");
        g.stop();
        eq(0.0, g.accel());
        eq(0.0, g.regen());
        check(!loop.on && !g.active(), "stopped: no frame request");
        g.to(0.7, 0.3);
        eq(0.7, g.accel());
        eq(0.3, g.regen());
        check(!loop.on, "a reshow snaps and asks for no frame");
        g.to(0.2, 0.2);
        check(loop.on, "the next one glides again");
        Loop other = new Loop();
        PowerGlide z = new PowerGlide(clock, other);
        z.to(0, 0);
        z.to(1, 1);
        clock.t += 100;
        z.to(0, 0);
        check(z.accel() > 0 && other.on, "a reading of 0 glides down; it is not a stop");
        // D6a reshow (refuter 10 must-fix 3): a window that comes back is placed (a snap of the held 0) before the feed's first reading; that reading shows as it is
        Loop back = new Loop();
        PowerGlide b = new PowerGlide(clock, back);
        b.to(0, 0);
        b.to(1, 1);
        clock.t += 100;
        b.stop();
        b.snap(0, 0);
        b.to(0.6, 0.2);
        eq(0.6, b.accel());
        eq(0.2, b.regen());
        check(!back.on && !b.active(), "the first reading after a reshow is taken as it is, with no glide from 0 and no frame request");
        b.to(0.1, 0.1);
        check(back.on, "and the next reading glides");
        Loop first = new Loop();
        PowerGlide f = new PowerGlide(clock, first);
        f.snap(0, 0);
        f.to(0.5, 0.5);
        eq(0.5, f.accel());
        check(!first.on, "the first reading after a start shows at once, though the hidden window was placed first");
        String gl = flat(code("PowerGlide"));
        check(gl.contains("voidsnap(doubleaccel,doubleregen){fromAccel=accel;fromRegen=regen;toAccel=accel;toRegen=regen;moving=false;loop.stop();if(peakOn){peak.clear();peak.update(accel);}if(riseOn){rise.clear();rise.update(accel);}}"), "a snap does not end the fresh state");
        check(gl.contains("if(fresh){snap(accel,regen);fresh=false;return;}"), "the first target is taken as it is");
        // A snap (a preview, a segmented bar, a view that is not up) is at once and ends any loop
        z.snap(0.3, 0.1);
        eq(0.3, z.accel());
        eq(0.1, z.regen());
        check(!other.on, "a snap ends the loop");
        // C19: polls arriving 190, 210 and 250 ms apart: the drawn value never goes back, and never rests more than one frame before the next poll
        for (long gap : new long[] {190, 210, 250}) {
            Clock c = new Clock();
            Loop lp = new Loop();
            PowerGlide p = new PowerGlide(c, lp);
            p.to(0, 0);
            double prev = 0;
            long longest = 0;
            for (int poll = 1; poll <= 12; poll++) {
                p.to(poll / 12.0, 0);
                long still = 0;
                for (long ms = 0; ms < gap; ms++) {
                    double a = p.accel();
                    check(a >= prev, "never backwards at gap " + gap + ": " + a + " after " + prev);
                    still = a == prev ? still + 1 : 0;
                    longest = Math.max(longest, still);
                    prev = a;
                    c.t++;
                }
            }
            check(longest <= 16, "gap " + gap + ": the bar rests " + longest + " ms before the next poll (one frame is 16)");
        }
    }

    static void drawWiring() throws Exception {
        // C15: frames come from Anim.Frames alone: no Choreographer, no postInvalidateOnAnimation, no handler, no second poll timer
        String draw = flat(code("PowerBarDraw"));
        eq(1, count(draw, "newAnim.Frames(onFrame)"));
        for (String file : new String[] {"PowerBar", "PowerGlide", "PowerBarDraw", "PowerView", "PowerWindow", "PowerHud", "PowerFeed", "HudView", "HudWindow"}) {
            String src = code(file);
            for (String bad : new String[] {"postInvalidateOnAnimation", "Choreographer", "postOnAnimation", "postDelayed", "Handler", "ValueAnimator", "new Timer", "TimerTask"}) {
                check(!src.contains(bad), file + " uses " + bad);
            }
            if (file.equals("HudView")) {
                // hud-edge-glow D4a: the one loop of its own is the turn-signal looks' (a sweep or a march), never a timer
                eq(1, count(flat(src), "newAnim.Frames("));
                check(!src.contains("new Anim.Every("), "HudView makes no timer");
            } else if (!file.equals("PowerFeed") && !file.equals("PowerBarDraw") && !file.equals("HudWindow")) {
                check(!src.contains("new Anim.Frames(") && !src.contains("new Anim.Every("), file + " makes a loop or a timer of its own");
            }
        }
        // C11: the one poll timer is still the feed's; the two views glide on their own loops
        eq(1, count(code("PowerFeed"), "new Anim.Every("));
        check(!code("PowerView").contains("Anim.Every") && !code("HudView").contains("Anim.Every"), "the views have no timer");
        String pv = flat(code("PowerView"));
        check(pv.contains("PowerGlideglide=PowerBarDraw.glide("), "the floating view has its own glide");
        check(flat(code("HudView")).contains("PowerGlidepowerGlide=PowerBarDraw.glide("), "the HUD view has its own glide");
        // C10: a view that is not up asks for no frame: a solid bar glides only while attached, a frame on a detached view stops the loop, detaching stops it
        check(pv.contains("meter=next.meterShown();this.up=up&&PowerBar.glides(meter,next.style,next.fill,next.vertical()?w:h);glide.oneSide(meter);glide.peakOn(meter&&next.peak);glide.riseOn(PowerBar.riseWanted(meter,next));if(this.up){glide.to(accel,regen);}else{glide.snap(accel,regen);}"), "the floating bar glides only while its window is up and the bar glides or is a meter");
        check(pv.contains("privatevoidframe(){if(!up||look==null){glide.stop();return;}glide.frame();"), "a frame on a view that is not up stops the loop");
        // The two calls are told apart: a hidden floating bar must not start a loop from either (refuter 10 must-fix 1)
        check(!pv.contains("getParent"), "the owner says whether the window is up");
        String pw = flat(code("PowerWindow"));
        check(pw.contains("voidlevels(doublenextAccel,doublenextRegen){accel=nextAccel;regen=nextRegen;if(look!=null){view.set(look,barW,barH,accel,regen,window.shown());}}"), "levels gives the view the window's real state");
        check(pw.contains("placeWindow();view.set(look,barW,barH,accel,regen,window.shown());}"), "place gives the view the window's real state");
        eq(2, count(pw, "view.set("));
        check(pv.contains("voidrelease(){up=false;glide.stop();") && pv.contains("voidstop(){up=false;glide.stop();}"), "release and stop end the loop");
        String hv = flat(code("HudView"));
        check(hv.contains("booleanedgeLook=look!=null&&look.hudEdge();booleanmeter=look!=null&&look.hudMeter();powerUp=show&&glides&&look!=null&&(edgeLook?PowerBar.edgeGlides(look):PowerBar.glides(meter,look.style,look.fill,look.hudVertical()?box[2]:box[3]));") && hv.contains("}elseif(powerUp){powerGlide.to(accel,regen);}else{powerGlide.snap(accel,regen);}"), "the HUD bar glides only while up, gliding or a meter, and not a preview");
        check(hv.contains("if(!show){powerGlide.stop();}"), "a hidden bar stops its loop");
        check(hv.contains("voidpowerStop(){powerUp=false;powerGlide.stop();}"), "the HUD view's stop ends its loop (refuter 10 must-fix 2: drop mid-glide leaves none)");
        check(hv.contains("privatevoidpowerFrame(){if(!powerUp||!powerShow||powerLook==null){powerGlide.stop();return;}powerGlide.frame();"), "a frame on a view that is not up stops the loop");
        check(!hv.contains("isAttachedToWindow")&&!pv.contains("isAttachedToWindow")&&!hv.contains("onDetachedFromWindow")&&!pv.contains("onDetachedFromWindow")&&!hv.contains("getParent"), "no new framework call: the owners stop the loops");
        String win = flat(code("HudWindow"));
        check(win.contains("view.powerStop();}if(window!=null){window.hide();}"), "dropping the HUD window stops the bar's loop before the window goes");
        check(win.contains("voidpowerStop(){powerAccel=0;powerRegen=0;if(view!=null){view.powerStop();}}"), "the feed's stop reaches the HUD view");
        String floating = flat(code("PowerWindow"));
        check(floating.contains("voidstop(){accel=0;regen=0;view.stop();}"), "the feed's stop reaches the floating view");
        check(floating.contains("voidhide(){strip.hide();view.release();"), "hiding the floating window stops its loop (and takes the strip with it, C1a)");
        String drive = flat(code("DriveService"));
        check(drive.contains("publicvoidonStop(){if(powerWindow!=null){powerWindow.stop();}if(hud!=null){hud.powerStop();}}"), "the drive passes the feed's stop to both bars");
        // C16: the previews show their values at once: the Layout canvas and a preview window never glide
        check(flat(code("LayoutCanvas")).contains("powerLook.regenLen/(double)Theme.PERCENT,false);"), "the Layout canvas passes no glide");
        eq(3, count(win, "shownRegen(),glides())"));
        check(win.contains("return!preview&&!demoOn&&window!=null&&window.shown();"), "a preview never glides");
        // C17: a frame of the HUD bar redraws only the bar's box
        String frame = hv.substring(hv.indexOf("privatevoidpowerFrame()"), hv.indexOf("voidpowerStop()"));
        check(frame.contains("invalidate(powerBox[0],powerBox[1],powerBox[0]+powerBox[2],powerBox[1]+powerBox[3]);") && !frame.contains("invalidate();"), "a frame invalidates the bar's box only");
        // C13: a bar cut short by a car box glides at its drawn size: the sizes are the box's, in the call and in the frame
        check(hv.contains("power.set(look,look.hudVertical(),box[2],box[3],powerGlide.accel(),powerGlide.regen())") && frame.contains("power.set(powerLook,powerLook.hudVertical(),powerBox[2],powerBox[3],"), "the glide draws at the box's size, in the HUD's own direction");
        // C18: a segmented bar draws the target and invalidates on a lit-count change only
        check(draw.contains("!PowerBar.sameShares(stepped,PowerBar.litCells(next),accel,regen,a,r)") && draw.contains("booleanstepped=!meter&&(edgeBox!=null?next.hudLook==PowerBar.LOOK_EDGE_LED&&next.fill==PowerBar.STEP:PowerBar.cells(next.style,up?w:h)&&next.fill==PowerBar.STEP);"), "the bar redraws by lit count when it is in whole cells and not a meter");
        check(pv.contains("PowerBar.glides(meter,next.style,next.fill,next.vertical()?w:h)") && !pv.contains("next.style==PowerBar.SOLID") && !PowerBar.glides(false, PowerBar.SEGMENTED, PowerBar.STEP, 96), "only a stepped segmented floating bar does not glide (a meter does, MS12)");
        // The glide's frame loop is the glide's: no frame is asked for by the views directly
        check(!pv.contains("frames.start()") && !hv.contains("frames.start()"), "the views ask the glide, not the loop");
        // The feed's stop is not a reading of 0
        String feed = flat(code("PowerFeed"));
        check(feed.contains("seeded=false;accel=0;regen=0;listener.onStop();}"), "the feed's stop is its own call");
        check(!feed.contains("listener.onPower(0,0)"), "and never a reading of 0");
    }

    /* ------------------------------------------------------------------ settings */

    static void keys() throws Exception {
        PowerBar.Look d = PowerBar.look(new HashMap<String, Object>());
        eq(true, d.floatOn);
        eq(true, d.hudOn);
        eq(PowerBar.HORIZONTAL, d.orient);
        eq(PowerBar.HORIZONTAL, d.hudOrient);
        eq(PowerBar.ROUND, d.corner);
        eq(PowerBar.SOLID, d.style);
        eq(PowerBar.STEP, d.fill);
        eq(Theme.POWER_ACCEL_COLOUR_DEFAULT, d.accelColour);
        eq(Theme.POWER_REGEN_COLOUR_DEFAULT, d.regenColour);
        eq(Theme.POWER_TRACK_DEFAULT, d.track);
        eq(Theme.POWER_FULL_DEFAULT, d.full);
        eq(100, d.full);
        eq(0, d.smooth);
        eq(false, d.brake);
        eq(Theme.POWER_BRAKE_FULL, d.brakeFull);
        eq(Theme.POWER_LEN_DP_DEFAULT, d.len);
        eq(Theme.POWER_THICK_DP_DEFAULT, d.thick);
        eq(Theme.POWER_HUD_LEN_DEFAULT, d.hudLen);
        eq(Theme.POWER_HUD_THICK_DEFAULT, d.hudThick);
        check(d.sameAs(PowerBar.look(new HashMap<String, Object>())), "the same look is the same");
        // Every range: the ends and the default are on the slider's grid, a value off it or outside it, or of the wrong type, is the default
        Object[][] sliders = {
            {SettingsCodec.POWER_TRACK, Theme.POWER_TRACK_MIN, Theme.POWER_TRACK_MAX, Theme.POWER_TRACK_STEP, Theme.POWER_TRACK_DEFAULT},
            {SettingsCodec.POWER_FULL, Theme.POWER_FULL_MIN, Theme.POWER_FULL_MAX, Theme.POWER_FULL_STEP, Theme.POWER_FULL_DEFAULT},
            {SettingsCodec.POWER_BRAKE_FULL, Theme.POWER_BRAKE_FULL_MIN, Theme.POWER_BRAKE_FULL_MAX, Theme.POWER_BRAKE_FULL_STEP, Theme.POWER_BRAKE_FULL},
            {SettingsCodec.POWER_LEN, Theme.POWER_LEN_DP_MIN, Theme.POWER_LEN_DP_MAX, Theme.POWER_LEN_DP_STEP, Theme.POWER_LEN_DP_DEFAULT},
            {SettingsCodec.POWER_THICK, Theme.POWER_THICK_DP_MIN, Theme.POWER_THICK_DP_MAX, Theme.POWER_THICK_DP_STEP, Theme.POWER_THICK_DP_DEFAULT},
            {SettingsCodec.POWER_HUD_LEN, Theme.POWER_HUD_LEN_MIN, Theme.POWER_HUD_LEN_MAX, Theme.POWER_HUD_LEN_STEP, Theme.POWER_HUD_LEN_DEFAULT},
            {SettingsCodec.POWER_HUD_THICK, Theme.POWER_HUD_THICK_MIN, Theme.POWER_HUD_THICK_MAX, Theme.POWER_HUD_THICK_STEP, Theme.POWER_HUD_THICK_DEFAULT}};
        for (Object[] s : sliders) {
            String key = (String) s[0];
            int lo = (Integer) s[1];
            int hi = (Integer) s[2];
            int step = (Integer) s[3];
            int def = (Integer) s[4];
            check(lo < hi && step > 0 && (hi - lo) % step == 0 && (def - lo) % step == 0 && def >= lo && def <= hi, key + " has a grid and a default on it");
            for (int v = lo; v <= hi; v += step) {
                eq(v, PowerBar.onGrid(stored(key, v), key, lo, hi, step, def));
            }
            for (Object bad : new Object[] {lo - 1, hi + 1, lo + 1, Integer.MIN_VALUE, Integer.MAX_VALUE, "x", 1.5, true, null}) {
                if (step == 1 && bad != null && bad.equals(lo + 1)) {
                    continue;   // one past the end is on a grid of step 1
                }
                Map<String, Object> m = new HashMap<>();
                if (bad != null) {
                    m.put(key, bad);
                }
                eq(def, PowerBar.onGrid(m, key, lo, hi, step, def));
            }
        }
        check(Theme.POWER_FULL_MIN > 0 && Theme.POWER_BRAKE_FULL_MIN > 0, "no scale can be zero");
        // The choices stay in range
        PowerBar.Look big = PowerBar.look(stored(SettingsCodec.POWER_ORIENT, 99, SettingsCodec.POWER_CORNER, -3, SettingsCodec.POWER_STYLE, 7, SettingsCodec.POWER_ACCEL_COLOUR, 50,
                SettingsCodec.POWER_REGEN_COLOUR, -1, SettingsCodec.POWER_SMOOTH, 9));
        eq(1, big.orient);
        eq(0, big.corner);
        eq(1, big.style);
        eq(Theme.POWER_COLOURS.length - 1, big.accelColour);
        eq(0, big.regenColour);
        eq(Theme.POWER_SMOOTH_MS.length - 1, big.smooth);
        eq(Theme.POWER_COLOURS.length, Theme.POWER_COLOUR_NAMES.length);
        // D11 PC1: the power bar's Green and Blue are deep, fully saturated, so they read on the HUD
        eq(0xFF00C853, Theme.POWER_COLOURS[0]);
        eq("Green", Theme.POWER_COLOUR_NAMES[0]);
        eq(0xFF2979FF, Theme.POWER_COLOURS[1]);
        eq("Blue", Theme.POWER_COLOUR_NAMES[1]);
        // Reset: every look key is in the global Reset and in the page's section; no place is in either
        Set<String> reset = new HashSet<>(Arrays.asList(SettingsCodec.RESET_KEYS));
        // The count is a named list: the 20 keys of power-bar (thin-bar) and the 7 of the analog meter (M8d) and the minimized switch (power-float-controls C1a), and the 6 of the HUD edge looks (hud-edge-glow B2), and the 6 of Glow while rising, End colour, the split cut (M9) and Show (M9a), and the 3 of colour by level and Stand out on the map (D12, D13), in order
        Set<String> section = powerSection();
        eq(Arrays.asList("pw_float", "pw_hud", "pw_sori", "pw_orient", "pw_hori", "pw_corner", "pw_style", "pw_fill", "pw_acc", "pw_reg", "pw_track", "pw_full", "pw_smooth", "pw_brake", "pw_brakefull",
                "pw_regenlen", "pw_rest", "pw_rafull", "pw_rlift", "pw_rtau", "pw_rmass", "pw_rkw", "pw_len", "pw_thick", "pw_hlen", "pw_hthick", "pw_hlook", "pw_sanalog", "pw_msize", "pw_mhsize", "pw_mlabels", "pw_mmarks", "pw_mpeak", "pw_mini",
                "pw_eedge", "pw_ethick", "pw_elen", "pw_estr", "pw_ereach", "pw_segs", "pw_rglow", "pw_rstr", "pw_eacc", "pw_ereg", "pw_cmode", "pw_cfull", "pw_cfullr", "pw_stand", "pw_standadj", "pw_standglow", "pw_standline", "pw_mcut", "pw_show", "pw_vishud", "pw_visscr", "pw_slook", "pw_opscr", "pw_ophud"),
                Arrays.asList(SettingsCodec.POWER_KEYS));
        for (String k : SettingsCodec.POWER_KEYS) {
            check(reset.contains(k), "the global Reset puts back " + k);
            // the old shared direction is in Reset all only: a page's Reset writes its own direction, never removes it to fall back on the shared one (SS2 Q5, refuter-02 row 9)
            check(section.contains(k) != k.equals(SettingsCodec.POWER_ORIENT_SHARED), "the pages' Reset sections put back " + k);
        }
        eq(SettingsCodec.POWER_KEYS.length - 1, section.size());
        List<String> places = new ArrayList<>(Arrays.asList(SettingsCodec.POWER_X, SettingsCodec.POWER_Y));
        places.addAll(Arrays.asList(PowerHud.allKeys()));
        for (String k : places) {
            check(!reset.contains(k), "the global Reset leaves the place " + k);
            check(!section.contains(k), "the page's Reset leaves the place " + k);
            for (int p = 0; p < SettingsPages.NAMES.length; p++) {
                check(!Arrays.asList(SectionKeys.of(p)).contains(k), "no section owns the place " + k);
            }
        }
        // No key is in two sections (the new one adds none to another page) and the key names are all new
        Set<String> seen = new HashSet<>();
        for (int p = 0; p < SettingsPages.NAMES.length; p++) {
            for (String k : SectionKeys.of(p)) {
                check(seen.add(k), k + " is in two sections");
            }
        }
        Set<String> names = new HashSet<>();
        for (String k : SettingsCodec.POWER_KEYS) {
            check(names.add(k) && k.startsWith("pw_"), k);
        }
        for (String k : places) {
            check(names.add(k), "a key used twice: " + k);
        }
        // The key lists of the page are the codec's, and the Settings page's Reset button is enabled
        check(SectionKeys.resets(SettingsPages.POWER_LOOK) && SectionKeys.resets(SettingsPages.POWER_SCREEN) && SectionKeys.resets(SettingsPages.POWER_HUD), "each of the three pages has a Reset section");
        // The page: every key has its row, every range its Theme value
        String act = flat(code("SettingsActivity"));
        String raw = code("SettingsActivity");
        String rawPage = raw.substring(raw.indexOf("private <V extends View> void joinWhen("), raw.indexOf("private void quick()"));
        String page = act.substring(act.indexOf("private<VextendsView>voidjoinWhen("), act.indexOf("privatevoidquick()"));
        for (String key : new String[] {"POWER_FLOAT", "POWER_HUD", "POWER_ORIENT", "POWER_HUD_ORIENT", "POWER_CORNER", "POWER_STYLE", "POWER_FILL", "POWER_ACCEL_COLOUR", "POWER_REGEN_COLOUR", "POWER_TRACK",
            "POWER_FULL", "POWER_SMOOTH", "POWER_BRAKE", "POWER_BRAKE_FULL", "POWER_REGEN_LEN", "POWER_LEN", "POWER_THICK", "POWER_HUD_LEN", "POWER_HUD_THICK"}) {
            eq(1, count(page, "SettingsCodec." + key + ","));
        }
        check(!page.contains("POWER_X") && !page.contains("POWER_Y"), "the page has no place control");
        for (String t : new String[] {"POWER_TRACK_MIN", "POWER_FULL_MIN", "POWER_BRAKE_FULL_MIN", "POWER_LEN_DP_MIN", "POWER_THICK_DP_MIN", "POWER_HUD_LEN_MIN", "POWER_HUD_THICK_MIN"}) {
            check(page.contains("Theme." + t + ","), "the range of " + t + " is Theme's");
        }
        check(rawPage.contains("widgets.toggle(\"Regen strength from brake pedal\"") && rawPage.contains("joinWhen(widgets.slider(\"Full regen at\""), "Full regen at follows its switch");
        check(rawPage.indexOf("Regen strength from brake pedal") < rawPage.indexOf("Full regen at"), "the switch comes first");
        check(!page.contains("prefs.put") && !page.contains("SharedPreferences"), "the rows store through the widgets, which keep an Undo entry each");
        for (String name : new String[] {"Show on the centre screen", "Show on the HUD", "Direction on the screen", "Direction on the HUD", "Corners", "Style", "Segment fill", "Acceleration colour", "Regeneration colour", "Track opacity", "Full bar at",
            "Smoothing", "Regen strength from brake pedal", "Full regen at", "Length on the screen", "Thickness on the screen", "Length on the HUD", "Thickness on the HUD"}) {
            check(rawPage.contains("\"" + name + "\""), "the page has " + name);
        }
        eq(Arrays.asList("Look", "Screen", "HUD"), Arrays.asList(SettingsPages.NAMES[SettingsPages.POWER_LOOK], SettingsPages.NAMES[SettingsPages.POWER_SCREEN], SettingsPages.NAMES[SettingsPages.POWER_HUD]));
        eq("Power bar", SettingsPages.FEATURES[SettingsPages.FEATURE_POWER].name);
        eq(Arrays.asList(SettingsPages.POWER_LOOK, SettingsPages.POWER_SCREEN, SettingsPages.POWER_HUD), java.util.stream.IntStream.of(SettingsPages.FEATURES[SettingsPages.FEATURE_POWER].pages).boxed().collect(java.util.stream.Collectors.toList()));
    }

    /* ------------------------------------------------------------------ ids */

    /** The keys the three Power bar pages' Reset sections put back together: what the one Power bar page's section was before the grouping (SS2). */
    static Set<String> powerSection() {
        Set<String> out = new HashSet<>();
        for (int p : new int[] {SettingsPages.POWER_LOOK, SettingsPages.POWER_SCREEN, SettingsPages.POWER_HUD}) {
            out.addAll(Arrays.asList(SectionKeys.of(p)));
        }
        return out;
    }

    static void ids() throws Exception {
        eq(0x00101400, Theme.CAR_ACCEL_DEPTH);
        eq(0x00101300, Theme.CAR_BRAKE_DEPTH);
        eq(0x24010100, Theme.CAR_POWER_FLOW);
        eq(Arrays.asList(0x24010115, 0x24010116, 0x24010117, 0x2401010A, 0x2401010B, 0x2401010C), Arrays.asList(Theme.POWER_REGEN_CODES[0], Theme.POWER_REGEN_CODES[1],
                Theme.POWER_REGEN_CODES[2], Theme.POWER_REGEN_CODES[3], Theme.POWER_REGEN_CODES[4], Theme.POWER_REGEN_CODES[5]));
        eq(6, Theme.POWER_REGEN_CODES.length);
        eq(255, Theme.POWER_SENTINEL);
        String theme = flat(code("Theme"));
        check(theme.contains("CAR_ACCEL_DEPTH=0x00101400;") && theme.contains("CAR_BRAKE_DEPTH=0x00101300;") && theme.contains("CAR_POWER_FLOW=0x24010100;"), "the ids are in Theme");
        // Nobody else spells an id or a code
        for (String file : new String[] {"PowerBar", "PowerFeed", "PowerHud", "PowerWindow", "PowerView", "PowerBarDraw", "DriveService", "HudWindow", "HudView", "LayoutModel"}) {
            String src = code(file);
            check(!Pattern.compile("0[xX](?:_*[0-9a-fA-F]){8}").matcher(src).find() && !src.contains("101400") && !src.contains("101300") && !src.contains("24010100")
                    && !src.contains("24010115") && !src.contains("604045"), file + " spells an id or a code");
        }
        // The pedals and the flow come from Theme in the feed; the door's own pin is in ProbeTests (nine ids, the sensor and the function paths)
        String gate = flat(new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/readings/CarSensors.java")), StandardCharsets.UTF_8));
        check(gate.contains("id!=ACCEL_DEPTH&&id!=BRAKE_DEPTH&&id!=POWER_FLOW"), "the gate admits the three");
        eq(1, count(gate, "id!=SPEED"));
        eq(8, count(gate, "&&id!="));
    }

    /* ------------------------------------------------------------------ wiring */

    static void wiring() throws Exception {
        // Layout page: the canvas draws the bar with demo shares, the touch outline, the preview and the drive's window follow every edit
        String canvas = flat(code("LayoutCanvas"));
        check(canvas.contains("hud.power(model.powerOn(),powerLook,power,"), "the canvas draws the bar");
        check(canvas.contains("p==LayoutModel.Part.POWER"), "the dragged bar has its outline");
        String page = flat(code("LayoutPage"));
        check(page.contains("HudWindow.powerLayout(bar.hudOn,bar,PowerHud.box(m,model.mode()));"), "the drive's window follows the Layout page");
        check(page.contains("preview.power(bar.hudOn,bar,PowerHud.box(m,mode));"), "the preview draws the bar");
        eq(4, count(page, "previewPower("));   // its definition and its three callers
        // Window and view
        String win = flat(code("HudWindow"));
        check(win.contains("staticvoidpowerLayout(booleanon,PowerBar.Looklook,int[]box){if(current!=null&&!current.preview){current.power(on,look,box);}}"), "a preview is moved by its page only");
        check(win.contains("view.power(powerOn,powerLook,boxAt(powerMotion,powerBox),shownAccel(),shownRegen(),glides());"), "the window gives the view the bar");
        // The model: the bar is touched after the sign and the arrows, before a side, and is one Undo entry per drag
        String model = flat(code("LayoutModel"));
        check(model.indexOf("returnPart.SIGN;") > 0 && model.indexOf("returnPart.SIGN;") < model.indexOf("taken=i==0?Part.ARROW_LEFT"), "arrows after the sign");
        check(model.indexOf("returntaken;") < model.indexOf("Part[]parts={Part.LEFT") && model.indexOf("Part[]parts={Part.LEFT") < model.indexOf("returnPart.POWER;") && model.indexOf("returnPart.POWER;") < model.indexOf("returnbest;"),
                "the bar after the arrows, the sides found first so one within reach outside the bar's box keeps the touch");
        check(model.contains("if(inBox||near&&best==Part.NONE){returnPart.POWER;}"), "inside its box the bar wins over a side; outside it a side within reach does");
        check(flat(code("LayoutPage")).contains("Theme.POWER_NO_ROOM_NOTE") && flat(code("Theme")).contains("POWER_NO_ROOM_NOTE=\"Noroomforthepowerbarhere\""), "the Layout page says when the mode has no room");
        check(model.contains("store.stage(PowerHud.drag(m,owner,Math.round(x-gripX),Math.round(y-gripY)));"), "a drag stages the clamped place");
        check(model.contains("w.putAll(PowerHud.reset(m,mode));"), "Reset area puts the edited mode's bar back");
        // The Settings page is added to the nav and opens its builder
        String act = flat(code("SettingsActivity"));
        check(act.contains("elseif(page==SettingsPages.POWER_LOOK){powerLook();}elseif(page==SettingsPages.POWER_SCREEN){powerScreen();}elseif(page==SettingsPages.POWER_HUD){powerHud();}"), "the three pages open their rows");
        check(flat(code("NavIcon")).contains("PageFrame.isPower(page)"), "the pages have an icon");
        // No new permission, wake lock, receiver or window flag 128; the drive makes no receiver for the bars
        for (String file : new String[] {"PowerBar", "PowerFeed", "PowerHud", "PowerWindow", "PowerView", "PowerBarDraw", "PowerGlide"}) {
            String src = code(file);
            for (String banned : new String[] {"WakeLock", "BroadcastReceiver", "registerReceiver", "KEEP_SCREEN", "setKeepScreenOn", "keepScreenOn", "setValue", "setFunctionValue", "Permission"}) {
                check(!src.contains(banned), file + " uses " + banned);
            }
        }
        String drive = flat(code("DriveService"));
        eq(1, count(drive, "newBroadcastReceiver()"));
        // The power bar's drawing takes every colour and size from Theme
        String draw = flat(code("PowerBarDraw"));
        check(draw.contains("PowerColour.barAt(look,true,accel)") && draw.contains("PowerColour.barAt(look,false,regen)") && draw.contains("PowerBar.trackColour(look.track,look.vis)") && !draw.contains("Theme.POWER_COLOURS"), "colours are Theme's, through the one colour function");
        // The Theme timing is one number, and the smoothing's are Theme's
        check(flat(code("PowerFeed")).contains("Theme.POWER_SMOOTH_MS[l.smooth]"), "the smoothing is Theme's");
    }

    /* ------------------------------------------------------------------ power-meters B-M1 (M8, M8a-M8d; rows MS1-MS22) */

    private static PowerBar.Look sweepLook(Object... kv) {
        Map<String, Object> m = stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_SWEEP, SettingsCodec.POWER_COLOUR_MODE, 0);
        m.putAll(stored(kv));
        return PowerBar.look(m);
    }

    private static List<PowerMeter.Op> ofKind(List<PowerMeter.Op> plan, int kind) {
        List<PowerMeter.Op> out = new ArrayList<>();
        for (PowerMeter.Op o : plan) {
            if (o.kind == kind) {
                out.add(o);
            }
        }
        return out;
    }

    private static PowerMeter.Op fillOf(List<PowerMeter.Op> plan, int colour) {
        for (PowerMeter.Op o : ofKind(plan, PowerMeter.ARC)) {
            if (o.colour == colour && o.stroke > 0 && o.a > 0 && !o.round) {
                return o;
            }
        }
        return null;
    }

    private static List<Integer> toList(int[] a) {
        List<Integer> out = new ArrayList<>();
        for (int v : a) {
            out.add(v);
        }
        return out;
    }

    /** MS1 MS8 MS12 MS19 MS20 MS21: the Look defaults to the bar, the bar's own sizes and gliding are exactly today's, and the centre screen's Analog needs the HUD's style. */
    static void meterBarUnchanged() throws Exception {
        PowerBar.Look d = PowerBar.look(new HashMap<String, Object>());
        eq(Theme.POWER_LOOK_LADDER, d.hudLook);
        eq(PowerBar.LOOK_BAR, d.screenLook);
        check(d.hudMeter() && !d.screenMeter(), "default is Tape ladder on HUD, Bar on screen");
        eq(Theme.POWER_METER_SIZE_DEFAULT, d.meterSize);
        eq(Theme.POWER_METER_HUD_DEFAULT, d.meterHud);
        eq(true, d.labels);
        eq(true, d.marks);
        eq(true, d.peak);
        // MS8: a Look this build does not know, a damaged one and a wrong type fall back to default; a size off its grid is the default
        for (Object bad : new Object[] {Theme.POWER_LOOK_NAMES.length + 1, -1, Theme.POWER_LOOK_NAMES.length, "sweep", 1.5, true}) {
            eq(Theme.POWER_LOOK_LADDER, PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, bad)).hudLook);
        }
        eq(PowerBar.LOOK_SWEEP, PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, 1)).hudLook);
        eq(Theme.POWER_METER_SIZE_DEFAULT, PowerBar.look(stored(SettingsCodec.POWER_METER_SIZE, 123)).meterSize);
        eq(Theme.POWER_METER_HUD_DEFAULT, PowerBar.look(stored(SettingsCodec.POWER_METER_HUD_SIZE, 81)).meterHud);
        eq(Theme.POWER_METER_SIZE_MAX, PowerBar.look(stored(SettingsCodec.POWER_METER_SIZE, Theme.POWER_METER_SIZE_MAX)).meterSize);
        eq(Theme.POWER_METER_HUD_MIN, PowerBar.look(stored(SettingsCodec.POWER_METER_HUD_SIZE, Theme.POWER_METER_HUD_MIN)).meterHud);
        // MS1: with the bar the window size is today's formula, the HUD size is today's, and only a solid bar glides
        for (int[] area : new int[][] {{1600, 849, 0, 0}, {1920, 660, 0, 60}, {480, 320, 20, 40}}) {
            for (float density : new float[] {1f, 2f}) {
                for (int orient = 0; orient <= 1; orient++) {
                    PowerBar.Look l = PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR, SettingsCodec.POWER_ORIENT, orient, SettingsCodec.POWER_HUD_ORIENT, orient, SettingsCodec.POWER_SCREEN_ANALOG, true));
                    int length = Math.min(Math.round(l.len * density), orient == 1 ? area[1] : area[0]);
                    int thick = Math.min(Math.round(l.thick * density), orient == 1 ? area[0] : area[1]);
                    int bw = orient == 1 ? thick : length;
                    int bh = orient == 1 ? length : thick;
                    int floor = Math.round(Theme.TOUCH_MIN_DP * density);
                    eq(Arrays.asList(Math.min(Math.max(bw, floor), area[0]), Math.min(Math.max(bh, floor), area[1]), bw, bh), toList(PowerBar.floatSize(l, density, area)));
                    int[] hud = PowerHud.size(l, new int[] {0, 0, area[0], area[1]});
                    eq(orient == 1 ? Arrays.asList(Math.min(l.hudThick, area[0]), Math.min(l.hudLen, area[1])) : Arrays.asList(Math.min(l.hudLen, area[0]), Math.min(l.hudThick, area[1])),
                            toList(hud));
                }
            }
        }
        check(PowerBar.glides(false, PowerBar.SOLID, PowerBar.STEP, 96) && !PowerBar.glides(false, PowerBar.SEGMENTED, PowerBar.STEP, 96), "a bar glides solid, not stepped segmented, as before");
        // MS12: a meter glides whatever the stored Style
        check(PowerBar.glides(true, PowerBar.SEGMENTED, PowerBar.STEP, 96) && PowerBar.glides(true, PowerBar.SOLID, PowerBar.STEP, 96), "a meter glides in both Styles");
        String draw = flat(code("PowerBarDraw"));
        check(draw.contains("if(meter){c.save();c.translate(x,y);replay(c);c.restore();return;}floatthick=vertical?width:height;"), "the bar's own drawing is untouched behind the meter's branch");
        // MS19: the HUD's Bar shows the bar on the screen though Analog is stored on; MS20: a HUD style plus Analog is the meter in both places
        PowerBar.Look barHud = PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, 0, SettingsCodec.POWER_SCREEN_ANALOG, true));
        check(!barHud.hudMeter() && !barHud.screenMeter(), "MS19 HUD Bar: the screen draws the bar");
        PowerBar.Look both = sweepLook(SettingsCodec.POWER_SCREEN_ANALOG, true);
        check(both.hudMeter() && both.screenMeter(), "MS20 HUD Motorsport and Analog on: both draw the meter");
        check(!sweepLook().screenMeter() && sweepLook().hudMeter(), "Analog off: only the HUD draws it");
        String pv = flat(code("PowerView"));
        String hv = flat(code("HudView"));
        check(pv.contains("meter=next.meterShown();") && hv.contains("booleanmeter=look!=null&&look.hudMeter();"), "each place asks its own switch");
        // MS21 replaced by D30: the screen has a Look of its own (a stored one wins), and the older Analog switch is read once as the HUD's meter
        check(flat(code("PowerBar")).contains("booleanscreenMeter(){returnTheme.POWER_LOOK_KINDS[screenLook]==KIND_METER;}"), "the screen's Look decides the screen");
        check(PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, 1, SettingsCodec.POWER_SCREEN_ANALOG, true)).screenMeter()
                && !PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, 0, SettingsCodec.POWER_SCREEN_ANALOG, true)).screenMeter(), "MS21 the older Analog switch follows the HUD's Look once");
        check(PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, 1, SettingsCodec.POWER_SCREEN_LOOK, 0)).hudMeter()
                && !PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, 1, SettingsCodec.POWER_SCREEN_LOOK, 0)).screenMeter(), "D30 a stored screen Look is not the HUD's");
        String drive = flat(code("DriveService"));
        check(drive.contains("PowerBar.Lookbar=prefs.powerLook();") && drive.contains("powerWindow.apply(floating,bar);"), "the drive hands the screen window the stored look every tick");
    }

    /** MS2 MS4: the sweep's fills end at share x sweep from the centre, regeneration the other way at its Regen length, no needle, no shade. */
    static void meterPlan() {
        PowerBar.Look look = sweepLook(SettingsCodec.POWER_METER_LABELS, false, SettingsCodec.POWER_METER_MARKS, false);
        int ac = Theme.POWER_COLOURS[look.accelColour];
        int rc = Theme.POWER_COLOURS[look.regenColour];
        double[][] cases = {{0, 0}, {0.02, 0}, {0.3, 0}, {0.6, 0}, {1, 0}, {0, 0.35}, {0, 1}, {1.5, 0}};
        for (double[] c : cases) {
            for (float s : new float[] {1f, 2f}) {
                List<PowerMeter.Op> plan = PowerMeter.plan(look, Theme.POWER_METER_W * s, Theme.POWER_METER_H * s, true, c[0], c[1], 0, 1);
                PowerMeter.Op a = fillOf(plan, ac);
                PowerMeter.Op r = fillOf(plan, rc);
                double ua = Math.min(1, c[0]);
                if (c[0] > 0) {
                    check(a != null, "an acceleration fill at " + c[0]);
                    near(PowerMeter.angle(0.5), a.b, 1e-3);
                    near(PowerMeter.angle(0.5 + 0.5 * ua), a.b + a.c, 1e-3);
                    near(Theme.POWER_METER_SWEEP * 0.5 * ua, a.c, 1e-3);
                } else {
                    check(a == null, "no acceleration fill at rest");
                }
                if (c[1] > 0) {
                    check(r != null, "a regeneration fill at " + c[1]);
                    near(PowerMeter.angle(0.5), r.b + r.c, 1e-3);
                    near(Theme.POWER_METER_SWEEP * 0.5 * c[1], r.c, 1e-3);
                } else {
                    check(r == null, "no regeneration fill at " + c[1]);
                }
                // M8a: no needle and no hub, no shade: a plan is arcs and texts only (no marks, no peak here)
                for (PowerMeter.Op o : plan) {
                    check(o.kind == PowerMeter.ARC || o.kind == PowerMeter.TEXT, "only arcs and text, no needle: " + o.kind);
                }
            }
        }
        // idle is the track and the red zone and a figure at rest
        List<PowerMeter.Op> idle = PowerMeter.plan(look, 240, 168, true, 0, 0, 0, 1);
        eq(2, ofKind(idle, PowerMeter.ARC).size());
        eq("0", ofKind(idle, PowerMeter.TEXT).get(0).text);
        eq(Theme.POWER_METER_MUTED[1], ofKind(idle, PowerMeter.TEXT).get(0).colour);
        // full acceleration ends at the sweep's far end, where the red zone ends
        PowerMeter.Op full = fillOf(PowerMeter.plan(look, 240, 168, true, 1, 0, 0, 1), ac);
        near(Theme.POWER_METER_START + Theme.POWER_METER_SWEEP, full.b + full.c, 1e-3);
        eq("100", ofKind(PowerMeter.plan(look, 240, 168, true, 1, 0, 0, 1), PowerMeter.TEXT).get(0).text);
        // D7: the regeneration the car gives is the Regen length of the sweep's lower half
        double regen = PowerBar.regen(REGEN, "0", false, Theme.POWER_BRAKE_FULL, look.regenLen);
        PowerMeter.Op rg = fillOf(PowerMeter.plan(look, 240, 168, true, 0, regen, 0, 1), rc);
        near(Theme.POWER_METER_SWEEP * 0.5 * look.regenLen / 100.0, rg.c, 1e-3);
        // the zero rule: a share under the zero share is zero before it reaches the plan (the feed), so the plan draws exactly what it is given
        check(PowerBar.zero(0.01) == 0, "the feed's zero rule is the bar's");
        // the red zone starts at the Theme's share of the acceleration half
        PowerMeter.Op red = ofKind(idle, PowerMeter.ARC).get(1);
        near(PowerMeter.angle(0.5 + 0.5 * Theme.POWER_METER_RED_START), red.b, 1e-3);
        near(Theme.POWER_METER_START + Theme.POWER_METER_SWEEP, red.b + red.c, 1e-3);
        // marks: nine ticks; labels: CHG and PWR; the peak: a mark and a flag at the peak's angle
        PowerBar.Look rich = sweepLook();
        List<PowerMeter.Op> p2 = PowerMeter.plan(rich, 480, 336, true, 0.3, 0, 0.5, 1);
        eq(Theme.POWER_METER_TICKS + 1 + 1, ofKind(p2, PowerMeter.LINE).size());
        eq(1, ofKind(p2, PowerMeter.FLAG).size());
        List<String> words = new ArrayList<>();
        for (PowerMeter.Op o : ofKind(p2, PowerMeter.TEXT)) {
            words.add(o.text);
        }
        check(words.containsAll(Arrays.asList("30", "PEAK 50", "CHG", "PWR")), "figure, peak and side labels: " + words);
        // labels off: the figure stays, the small labels go
        List<PowerMeter.Op> p3 = PowerMeter.plan(sweepLook(SettingsCodec.POWER_METER_LABELS, false), 480, 336, true, 0.3, 0, 0.5, 1);
        eq(1, ofKind(p3, PowerMeter.TEXT).size());
        eq("30", ofKind(p3, PowerMeter.TEXT).get(0).text);
        // marks off: no tick lines (the peak mark stays)
        eq(1, ofKind(PowerMeter.plan(sweepLook(SettingsCodec.POWER_METER_MARKS, false), 480, 336, true, 0.3, 0, 0.5, 1), PowerMeter.LINE).size());
    }

    /** MS3 MS14: the peak holds by the clock, then falls at the Theme rate to the drawn share; a higher share is the new peak; it never falls early. */
    static void peakHold() {
        eq(1500L, Theme.POWER_PEAK_HOLD_MS);
        near(0.6, Theme.POWER_PEAK_FALL, 0);
        Clock clock = new Clock();
        PowerPeak p = new PowerPeak(clock);
        p.update(0.8);
        near(0.8, p.value(), 0);
        clock.t += 1499;
        p.update(0.2);
        near(0.8, p.value(), 0);
        check(!p.falling(0.2), "held at 1499 ms");
        clock.t += 1;
        p.update(0.2);
        near(0.8, p.value(), 1e-12);
        check(p.falling(0.2), "falling from 1500 ms");
        clock.t += 1000;
        p.update(0.1);
        near(0.8 - 0.6, p.value(), 1e-9);
        clock.t += 100;
        p.update(0.1);
        near(0.8 - 0.6 - 0.06, p.value(), 1e-9);
        // a poll that comes late (the loop was not running) still counts the fall from the end of the hold
        PowerPeak late = new PowerPeak(clock);
        late.update(0.8);
        clock.t += 2500;
        late.update(0.1);
        near(0.8 - 0.6, late.value(), 1e-9);
        // never below the drawn share, and then nothing falls
        clock.t += 60000;
        p.update(0.1);
        near(0.1, p.value(), 0);
        check(!p.falling(0.1), "no frames once it has reached the drawn share");
        // a higher share is the new peak and its hold starts again
        p.update(0.9);
        near(0.9, p.value(), 0);
        clock.t += 1400;
        p.update(0.0);
        near(0.9, p.value(), 0);
        p.clear();
        near(0, p.value(), 0);
        // the glide keeps it: tracks the drawn acceleration, not the regeneration, and is 0 when the switch is off
        Clock c2 = new Clock();
        PowerGlide g = new PowerGlide(c2, new Loop());
        g.to(0, 0.5);
        eq(0.0, g.peak());
        g.peakOn(true);
        g.to(0, 0.5);
        eq(0.0, g.peak());
        g.snap(0.7, 0);
        near(0.7, g.peak(), 0);
        g.peakOn(false);
        eq(0.0, g.peak());
        // the plan: below the least share no flag; above it a flag on the peak's radius at the peak's angle
        PowerBar.Look look = sweepLook();
        eq(0, ofKind(PowerMeter.plan(look, 240, 168, true, 0.1, 0, Theme.POWER_PEAK_MIN, 1), PowerMeter.FLAG).size());
        PowerMeter.Op flag = ofKind(PowerMeter.plan(look, 240, 168, true, 0.1, 0, 0.5, 1), PowerMeter.FLAG).get(0);
        double deg = PowerMeter.angle(0.75);
        double mx = (flag.a + flag.c) / 2;
        double my = (flag.b + flag.d) / 2;
        near(Theme.POWER_METER_FLAG_R, Math.hypot(mx - Theme.POWER_METER_CX, my - Theme.POWER_METER_CY), 1e-3);
        near(Theme.POWER_METER_CX + Theme.POWER_METER_FLAG_R * Math.sin(Math.toRadians(deg)), mx, 1e-3);
    }

    /** M8e: the flag never covers a label or the figure at any peak, size or font; the screen Look asks before the Undo entry is made. */
    static void meterSweepFixes() throws Exception {
        PowerBar.Look look = sweepLook();
        for (float[] box : new float[][] {{240, 168}, {480, 336}, {120, 84}, {300, 210}}) {
            for (float scale : new float[] {1f, 1.3f}) {
                for (int pct = 0; pct <= 100; pct++) {
                    List<PowerMeter.Op> plan = PowerMeter.plan(look, box[0], box[1], true, 0.3, 0, pct / 100.0, scale);
                    for (PowerMeter.Op flag : ofKind(plan, PowerMeter.FLAG)) {
                        for (PowerMeter.Op text : ofKind(plan, PowerMeter.TEXT)) {
                            float[] f = PowerMeter.bounds(flag);
                            float[] t = PowerMeter.bounds(text);
                            check(!(f[0] < t[2] && t[0] < f[2] && f[1] < t[3] && t[1] < f[3]), "flag meets \"" + text.text + "\" at peak " + pct + " box " + box[0] + " font " + scale);
                        }
                    }
                }
            }
        }
        // the figure and the peak figure stay while the flag is clear of them
        eq(1, ofKind(PowerMeter.plan(look, 240, 168, true, 0.3, 0, 0.5, 1), PowerMeter.FLAG).size());
        String act = flat(code("SettingsActivity"));
        check(act.contains("SettingsCodec.POWER_SCREEN_LOOK,screenLookIds(),screenLookNames()") && !act.contains("screenAnalogApply"), "D30: the screen Look is a plain choice, so there is no refused pick to log");
        check(flat(code("Widgets")).contains("if(allow!=null&&!allow.of(v)){return;}changing(label,keys);"), "a refused pick returns before changing()");
    }

    /** MS5 MS14: frames run only while the glide moves or the peak falls; the hold, rest, a stop and the end of the fall ask for none; the end of the hold is noticed on a poll. */
    static void peakFrames() throws Exception {
        Clock clock = new Clock();
        Loop loop = new Loop();
        PowerGlide g = new PowerGlide(clock, loop);
        g.peakOn(true);
        g.to(0.8, 0);
        check(!loop.on, "the first reading is taken as it is, no frames");
        long t0 = clock.t;
        clock.t += 10;
        g.to(0.1, 0);
        // the glide's first look at the drawn share was still 0.8, which is the peak held again: the hold runs from here
        long held = clock.t;
        check(loop.on, "the glide asks for frames");
        for (int i = 0; i < 30; i++) {
            clock.t += 10;
            g.frame();
        }
        check(!loop.on, "the glide is over and the peak is held: no frames");
        near(0.8, g.peak(), 0);
        // inside the hold a poll asks for nothing; the poll after the hold's end starts the fall
        clock.t = held + 1490;
        g.to(0.1, 0);
        check(!loop.on, "a poll inside the hold: no frames");
        near(0.8, g.peak(), 0);
        clock.t = held + 1600;
        g.to(0.1, 0);
        check(loop.on, "a poll after the hold notices its end and the frames start");
        int frames = 0;
        double last = g.peak();
        while (loop.on && frames < 1000) {
            clock.t += 100;
            g.frame();
            frames++;
            check(g.peak() <= last + 1e-12, "the peak never rises while it falls");
            last = g.peak();
            if (loop.on) {
                near(0.8 - 0.6 * (clock.t - (held + 1500)) / 1000.0, g.peak(), 1e-9);
            }
        }
        check(frames > 5 && frames < 20, "it fell on frames and then stopped: " + frames);
        near(0.1, g.peak(), 0);
        g.to(0.1, 0);
        check(!loop.on, "at rest nothing runs");
        // a stop, a hide and a sleep are the glide's stop: peak 0, no frames
        g.to(0.9, 0);
        clock.t += 10;
        g.to(0.2, 0);
        check(loop.on, "gliding again");
        g.stop();
        check(!loop.on, "stop ends the loop");
        eq(0.0, g.peak());
        // the switch off: a falling or held peak is forgotten and nothing is asked for
        g.to(0.8, 0);
        g.peakOn(false);
        clock.t += 5000;
        g.to(0.8, 0);
        check(!loop.on && g.peak() == 0, "peak hold off: no frames, no marker");
        // wiring: no view or plan class owns a timer for the peak; the views only hand the switch and read the glide
        String pv = flat(code("PowerView"));
        String hv = flat(code("HudView"));
        eq(1, count(pv, "Anim.after("));
        check(!pv.contains("PowerPeak") && !hv.contains("PowerPeak") && !hv.contains("Anim.after("), "no peak clock in a view");
        for (String file : new String[] {"PowerPeak", "PowerMeter", "PowerGlide", "PowerBarDraw"}) {
            String s = flat(code(file));
            check(!s.contains("Anim.after") && !s.contains("postDelayed") && !s.contains("Handler") && !s.contains("Timer") && !s.contains("Anim.Every"), file + " owns no timer");
        }
        check(pv.contains("glide.peakOn(meter&&next.peak);") && hv.contains("powerGlide.peakOn(meter&&look.peak);"), "the views hand the switch to the glide");
        check(count(pv, "draw.meter(meter,Theme.night,glide.peak());") == 2, "the screen view draws the glide's peak, on set and on a frame");
        check(hv.contains("power.meter(meter,true,powerGlide.peak());") && hv.contains("power.meter(powerLook.hudMeter(),true,powerGlide.peak());"), "the HUD view draws the glide's peak, on set and on a frame");
        String gl = flat(code("PowerGlide"));
        check(gl.contains("notePeak();if(!active()&&!(peakOn&&peak.falling(accel()))&&!(riseOn&&rise.showing())){moving=false;loop.stop();}"), "the frame loop runs on while the peak falls or the growth glow shows");
        check(gl.contains("if(accel==toAccel&&regen==toRegen){notePeak();return;}"), "a poll with the same reading still notices the end of the hold");
        check(gl.contains("snap(0,0);peak.clear();rise.clear();fresh=true;"), "a stop clears the peak and the growth glow");
    }

    private static void inBox(List<PowerMeter.Op> plan, float w, float h, float textScale, String at) {
        float eps = 0.01f;
        boolean figure = false;
        for (PowerMeter.Op o : plan) {
            float[] b = PowerMeter.bounds(o);
            check(b[0] >= -eps && b[1] >= -eps && b[2] <= w + eps && b[3] <= h + eps, "op " + o.kind + (o.text == null ? "" : " " + o.text) + " " + Arrays.toString(b) + " outside " + w + "x" + h + " " + at);
            if (o.kind == PowerMeter.TEXT) {
                check(o.a >= Theme.POWER_METER_MIN_TEXT_PX * textScale - eps, "text " + o.text + " at " + o.a + " is under the least size " + at);
                figure |= o.text.matches("[0-9]+");
            }
        }
        check(figure, "the big figure is always drawn " + at);
        List<PowerMeter.Op> texts = ofKind(plan, PowerMeter.TEXT);
        for (int i = 0; i < texts.size(); i++) {
            for (int j = i + 1; j < texts.size(); j++) {
                float[] a = PowerMeter.textBounds(texts.get(i));
                float[] c = PowerMeter.textBounds(texts.get(j));
                check(!(a[0] < c[2] && c[0] < a[2] && a[1] < c[3] && c[1] < a[3]), "texts " + texts.get(i).text + " and " + texts.get(j).text + " cover each other " + at);
            }
        }
    }

    private static final double[][] SHARES = {{0, 0}, {0.02, 0}, {0.5, 0}, {1, 0}, {0, 0.35}, {0, 1}, {1, 1}};

    private static void sweepPlans(PowerBar.Look look, float w, float h, String at) {
        for (double[] s : SHARES) {
            for (double peak : new double[] {0, 0.5, 1}) {
                for (float scale : new float[] {1f, 1.3f}) {
                    for (boolean night : new boolean[] {false, true}) {
                        inBox(PowerMeter.plan(look, w, h, night, s[0], s[1], peak, scale), w, h, scale, at + " shares " + Arrays.toString(s) + " peak " + peak + " scale " + scale);
                    }
                }
            }
        }
    }

    /** MS6 MS16: every op's bounds (half stroke, round caps, the flag) and every text (at font 1.3, by the shared model) lie in the box at every size, both places. */
    static void meterFits() {
        int plans = 0;
        for (boolean marks : new boolean[] {true, false}) {
            for (boolean labels : new boolean[] {true, false}) {
                PowerBar.Look look = sweepLook(SettingsCodec.POWER_METER_MARKS, marks, SettingsCodec.POWER_METER_LABELS, labels);
                // the HUD: every slider step
                for (int w = Theme.POWER_METER_HUD_MIN; w <= Theme.POWER_METER_HUD_MAX; w += Theme.POWER_METER_HUD_STEP) {
                    sweepPlans(look, w, PowerBar.meterHeight(w), "HUD " + w);
                    plans++;
                }
                // the screen: every slider step, at the densities the car may have
                for (float density : new float[] {1f, 1.5f, 2f}) {
                    for (int dp = Theme.POWER_METER_SIZE_MIN; dp <= Theme.POWER_METER_SIZE_MAX; dp += Theme.POWER_METER_SIZE_STEP) {
                        int w = Math.round(dp * density);
                        sweepPlans(look, w, PowerBar.meterHeight(w), "screen " + dp + " dp x" + density);
                        plans++;
                    }
                }
            }
        }
        check(plans > 400, "swept " + plans);
        // the screen box: the meter keeps its shape inside the free area and the touch floor, in every area, density and size
        for (int[] area : AREAS) {
            for (float density : new float[] {1f, 1.5f, 2f, 3f}) {
                for (int dp : new int[] {Theme.POWER_METER_SIZE_MIN, Theme.POWER_METER_SIZE_DEFAULT, Theme.POWER_METER_SIZE_MAX}) {
                    PowerBar.Look look = sweepLook(SettingsCodec.POWER_SCREEN_ANALOG, true, SettingsCodec.POWER_METER_SIZE, dp);
                    int[] s = PowerBar.floatSize(look, density, area);
                    String at = Arrays.toString(area) + " x" + density + " " + dp + " dp -> " + Arrays.toString(s);
                    check(s[2] <= s[0] && s[3] <= s[1] && s[0] <= area[0] && s[1] <= area[1], "meter in window in area " + at);
                    check(s[2] <= Math.max(1, Math.round(dp * density)), "never wider than asked " + at);
                    if (s[2] > 0 && area[0] >= 200 && area[1] >= 200) {
                        eq(PowerBar.meterHeight(s[2]), s[3]);
                    }
                    int floor = Math.round(Theme.TOUCH_MIN_DP * density);
                    check(s[0] >= Math.min(floor, area[0]) && s[1] >= Math.min(floor, area[1]), "the touch floor " + at);
                }
            }
        }
        // the car's window: 1600 x 849 dp holds the biggest meter
        int[] big = PowerBar.floatSize(sweepLook(SettingsCodec.POWER_SCREEN_ANALOG, true, SettingsCodec.POWER_METER_SIZE, Theme.POWER_METER_SIZE_MAX), 1f, new int[] {1600, 849, 0, 0});
        eq(Arrays.asList(480, 336, 480, 336), toList(big));
        // M8c: the least text height and the shape numbers are the ruled ones, so a Theme edit that makes the fit tests easier is seen
        eq(14f, Theme.POWER_METER_MIN_TEXT_PX);
        near(0.85, Theme.POWER_METER_RED_START, 0);
        eq(8, Theme.POWER_METER_TICKS);
        eq(Arrays.asList(-115f, 230f), Arrays.asList(Theme.POWER_METER_START, Theme.POWER_METER_SWEEP));
        // the shape is the board's: ten to seven
        near(Theme.POWER_METER_W * Theme.POWER_METER_ASPECT_PCT / 100.0, Theme.POWER_METER_H, 1e-6);
    }

    /** MS7 MS15: the HUD meter is clamped like the bar: inside the area, never on the car's boxes, scaled uniformly or hidden, never squashed, and it ignores Direction. */
    static void meterHud() {
        int boxes = 0;
        int smaller = 0;
        int gone = 0;
        for (int[] in : INSETS) {
            for (HudMode mode : HudMode.values()) {
                for (int size : new int[] {Theme.POWER_METER_HUD_MIN, Theme.POWER_METER_HUD_DEFAULT, 200, Theme.POWER_METER_HUD_MAX}) {
                    Map<String, Object> base = stored(SettingsCodec.POWER_HUD_LOOK, 1, SettingsCodec.POWER_METER_HUD_SIZE, size, SettingsCodec.HUD_INSET_LEFT, in[0],
                            SettingsCodec.HUD_INSET_TOP, in[1], SettingsCodec.HUD_INSET_RIGHT, in[2], SettingsCodec.HUD_INSET_BOTTOM, in[3]);
                    int[] area = HudPlaces.area(base);
                    for (int[] at : new int[][] {null, {0, 0}, {700, 140}, {1439, 479}, {-500, -500}, {5000, 5000}, {900, 220}}) {
                        for (int orient = 0; orient <= 1; orient++) {
                            Map<String, Object> m = new HashMap<>(base);
                            m.put(SettingsCodec.POWER_ORIENT, orient);
                            if (at != null) {
                                m.putAll(stored(SettingsCodec.POWER_HUD_KEYS[mode.ordinal()][0], at[0], SettingsCodec.POWER_HUD_KEYS[mode.ordinal()][1], at[1]));
                            }
                            int[] b = PowerHud.box(m, mode);
                            String where = mode + " size " + size + " insets " + Arrays.toString(in) + " place " + Arrays.toString(at) + " orient " + orient + " -> " + Arrays.toString(b);
                            boxes++;
                            if (!PowerHud.room(b)) {
                                gone++;
                                int w = Math.min(Theme.POWER_METER_HUD_MIN, PowerHud.size(PowerBar.look(m), area)[0]);
                                check(!someClearPlace(mode, w, PowerBar.meterHeight(w), area), "hidden with room " + where);
                                continue;
                            }
                            check(inside(b, area), "inside the area " + where);
                            eq(PowerBar.meterHeight(b[2]), b[3]);
                            int[] asked = PowerHud.size(PowerBar.look(m), area);
                            check(b[2] <= asked[0], "never larger than asked " + where);
                            if (b[2] < asked[0]) {
                                smaller++;
                                check(b[2] >= Math.min(Theme.POWER_METER_HUD_MIN, asked[0]), "never below the least size " + where);
                            }
                            // Direction is ignored: the same box for the other orientation
                            Map<String, Object> other = new HashMap<>(m);
                            other.put(SettingsCodec.POWER_ORIENT, 1 - orient);
                            eq(toList(b), toList(PowerHud.box(other, mode)));
                        }
                    }
                }
            }
        }
        check(boxes > 1000, "swept " + boxes);
        eq(0, smaller);   // L11: nothing is scaled down by the car any more
        System.out.println("meterHud: " + boxes + " boxes, " + smaller + " scaled down, " + gone + " not drawn");
        // a drag stores the place as asked for the meter too, over the car (L11)
        for (HudMode mode : HudMode.values()) {
            Map<String, Object> m = stored(SettingsCodec.POWER_HUD_LOOK, 1);
            Map<String, Object> w = PowerHud.drag(m, mode, 700, 140);
            m.putAll(w);
            int[] b = PowerHud.box(m, mode);
            check(inside(b, HudPlaces.area(m)) && b[0] == 700 && b[1] == 140, "a dragged meter rests where it is put " + mode);
        }
        // M8b: the HUD size range, the screen's, and the 56 dp floor
        eq(Arrays.asList(80, 300, 4, 140), Arrays.asList(Theme.POWER_METER_HUD_MIN, Theme.POWER_METER_HUD_MAX, Theme.POWER_METER_HUD_STEP, Theme.POWER_METER_HUD_DEFAULT));
        eq(Arrays.asList(120, 480, 8, 200), Arrays.asList(Theme.POWER_METER_SIZE_MIN, Theme.POWER_METER_SIZE_MAX, Theme.POWER_METER_SIZE_STEP, Theme.POWER_METER_SIZE_DEFAULT));
        check(Theme.POWER_METER_SIZE_MIN >= Theme.TOUCH_MIN_DP, "the smallest meter is above the touch floor");
    }

    /** MS17: the HUD draws night tokens only, the screen the current ones; every colour is a Theme token or the user's pick. */
    static void meterColours() throws Exception {
        PowerBar.Look look = sweepLook(SettingsCodec.POWER_ACCEL_COLOUR, 2, SettingsCodec.POWER_REGEN_COLOUR, 3);
        for (boolean night : new boolean[] {false, true}) {
            int m = night ? 1 : 0;
            Set<Integer> allowed = new HashSet<>(Arrays.asList(PowerBar.trackColour(look.track), Theme.POWER_COLOURS[2], Theme.POWER_COLOURS[3], Theme.POWER_METER_INK[m],
                    Theme.POWER_METER_MUTED[m], Theme.POWER_METER_RED[m]));
            for (double[] s : SHARES) {
                for (PowerMeter.Op o : PowerMeter.plan(look, 480, 336, night, s[0], s[1], 0.5, 1)) {
                    check(allowed.contains(o.colour), "a colour that is no token for night=" + night + ": " + Integer.toHexString(o.colour) + " kind " + o.kind);
                }
            }
        }
        check(Theme.POWER_METER_INK[0] != Theme.POWER_METER_INK[1] && Theme.POWER_METER_MUTED[0] != Theme.POWER_METER_MUTED[1], "day and night tokens differ");
        String hv = flat(code("HudView"));
        String hudPower = hv.substring(hv.indexOf("voidpower(boolean"), hv.indexOf("voidpowerStop()"));
        check(hudPower.contains("power.meter(meter,true,") && hudPower.contains("power.meter(powerLook.hudMeter(),true,") && !hudPower.contains("Theme.night"), "the HUD meter takes the night tokens only");
        check(flat(code("PowerView")).contains("Theme.night"), "the screen meter follows day and night");
        check(!code("PowerMeter").matches("(?s).*0[xX][0-9a-fA-F]{6,8}.*"), "the plan has no colour literal");
    }

    /** MS11 MS18: onDraw and the draw call only replay the plan; drawArc is the one new call, with useCenter false. */
    static void meterReplay() throws Exception {
        String pv = flat(code("PowerView"));
        // C3: the onDraw pin became a behaviour check, onePaint: the view paints through PowerView.paint, once, and onDraw touches no canvas itself
        String pvDraw = pv.substring(pv.indexOf("protectedvoidonDraw(Canvasc){"));
        pvDraw = pvDraw.substring(0, pvDraw.indexOf("staticvoidpaint("));
        check(count(pvDraw, "paint(c,draw,x,y,sx,sy,") == 1 && !pvDraw.contains("c.") && !pvDraw.contains("draw.draw("), "the screen view's onDraw is one paint call and draws nothing itself");
        String hv = flat(code("HudView"));
        check(hv.contains("if(powerShow){power.draw(c,powerBox[0],powerBox[1]);}"), "the HUD view draws the power part with the one draw call");
        String draw = flat(code("PowerBarDraw"));
        String replay = draw.substring(draw.indexOf("voidreplay("), draw.indexOf("privatevoidsolid("));
        check(!replay.replace("Theme.POWER_METER_UP_DEG", "").contains("Theme.") && !replay.contains("Math.") && !replay.contains("PowerBar.") && !replay.contains("PowerMeter.plan"),
                "the replay decides nothing: no Theme value, no maths, no plan of its own");
        check(draw.contains("plan=PowerMeter.plan(next,w,h,PowerInk.nightTokens(night,stand),a,r,peak,1,rise);") && count(draw, "PowerMeter.plan(") == 1, "the plan is built in one place, on a change");
        // the op's own arc and, with Stand out on, its glow copy (power-bar D26a): the two places an arc is drawn
        eq(2, count(draw, "c.drawArc("));
        check(draw.contains("c.drawArc(rect,o.b-Theme.POWER_METER_UP_DEG-turn,sweep+turn+turn,false,paint);"), "the glow's arc is useCenter false too");
        check(draw.contains("c.drawArc(rect,o.b-Theme.POWER_METER_UP_DEG,o.c,false,paint);"), "drawArc with useCenter false");
        java.io.File[] files = probeDir.resolve("src/com/zkerhub/link/app").toFile().listFiles();
        for (java.io.File f : files) {
            if (f.getName().endsWith(".java") && !f.getName().equals("PowerBarDraw.java")) {
                check(!new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).contains("drawArc("), f.getName() + " draws no arc");
            }
        }
        String allow = new String(Files.readAllBytes(probeDir.resolve("test/app-allowlist.txt")), StandardCharsets.UTF_8);
        eq(1, count(allow, "\nandroid/graphics/Canvas#drawArc\n"));
        eq(1, count(allow, "\nandroid/graphics/Canvas#drawPath\n"));
        String bare = allow.replaceAll("(?m)^#.*$", "");
        // hud-edge-glow D4a: gradients are allowed for the turn-signal looks, plus power-bar D12a's one RadialGradient#<init> for the Stand out plate, as exactly these entries, so a new one fails here
        java.util.Set<String> gradients = new java.util.TreeSet<>();
        for (String line : bare.split("\n")) {
            if (line.contains("Shader") || line.contains("Gradient") && !line.contains("GradientDrawable")) {
                gradients.add(line.trim());
            }
        }
        eq(new java.util.TreeSet<>(Arrays.asList("android/graphics/LinearGradient", "android/graphics/LinearGradient#<init>", "android/graphics/RadialGradient", "android/graphics/RadialGradient#<init>", "android/graphics/Shader", "android/graphics/Shader$TileMode", "android/graphics/Shader$TileMode#CLAMP", "android/graphics/Paint#setShader")), gradients);
        for (String banned : new String[] {"SweepGradient", "ComposeShader", "BitmapShader", "MaskFilter", "Blur", "ColorFilter", "Xfermode", "drawBitmap", "RenderEffect", "setShadowLayer"}) {
            check(!bare.contains(banned), "no " + banned + " on the allowlist (M8c)");
        }
        check(replay.contains("ink(o.colour);"), "the colour is the plan's");
    }

    /** MS13 MS22: every meter key reaches the redraw, the Settings page and both Resets; a Reset puts the Look back to Bar and the switch off. */
    static void meterKeys() throws Exception {
        List<String> added = Arrays.asList(SettingsCodec.POWER_HUD_LOOK, SettingsCodec.POWER_SCREEN_ANALOG, SettingsCodec.POWER_METER_SIZE, SettingsCodec.POWER_METER_HUD_SIZE,
                SettingsCodec.POWER_METER_LABELS, SettingsCodec.POWER_METER_MARKS, SettingsCodec.POWER_METER_PEAK);
        Set<String> reset = new HashSet<>(Arrays.asList(SettingsCodec.RESET_KEYS));
        Set<String> section = powerSection();
        for (String k : added) {
            check(reset.contains(k), "the global Reset puts back " + k);
            check(section.contains(k), "the page's Reset puts back " + k);
            check(k.startsWith("pw_") && Arrays.asList(SettingsCodec.POWER_KEYS).contains(k), k);
        }
        // MS22: set every key away from its default, take the Reset's keys out, and the look is the default one: Bar, Analog off
        Map<String, Object> m = stored(SettingsCodec.POWER_HUD_LOOK, 1, SettingsCodec.POWER_SCREEN_ANALOG, true, SettingsCodec.POWER_METER_SIZE, 400, SettingsCodec.POWER_METER_HUD_SIZE, 200,
                SettingsCodec.POWER_METER_LABELS, false, SettingsCodec.POWER_METER_MARKS, false, SettingsCodec.POWER_METER_PEAK, false);
        check(PowerBar.look(m).screenMeter(), "set");
        for (String k : SettingsCodec.RESET_KEYS) {
            m.remove(k);
        }
        PowerBar.Look r = PowerBar.look(m);
        check(r.sameAs(PowerBar.look(new HashMap<String, Object>())), "Reset is the default look");
        eq(Theme.POWER_LOOK_LADDER, r.hudLook);
        eq(PowerBar.LOOK_BAR, r.screenLook);
        check(r.hudMeter() && !r.screenMeter(), "Tape ladder on HUD and Bar on screen");
        // MS13: a change of any key that the meter's plan reads is a different plan (so the draw redraws), and the draw's own comparison names each
        PowerBar.Look base = sweepLook();
        List<String> basePlan = planText(base);
        for (Object[] change : new Object[][] {{SettingsCodec.POWER_TRACK, 80}, {SettingsCodec.POWER_ACCEL_COLOUR, 3}, {SettingsCodec.POWER_REGEN_COLOUR, 0}, {SettingsCodec.POWER_METER_MARKS, false},
            {SettingsCodec.POWER_METER_LABELS, false}}) {
            check(!basePlan.equals(planText(sweepLook((String) change[0], change[1]))), "the plan changes with " + change[0]);
        }
        String same = flat(code("PowerBarDraw"));
        same = same.substring(same.indexOf("privatestaticbooleansame("), same.indexOf("voiddraw("));
        for (String f : new String[] {"corner", "style", "fill", "accelColour", "regenColour", "track", "labels", "marks", "hudLook", "op"}) {
            check(same.contains("a." + f + "==b." + f), "the draw's same() compares " + f);
        }
        String draw = flat(code("PowerBarDraw"));
        check(draw.contains("booleanmodeChanged=meter!=pendingMeter||night!=pendingNight||peak!=pendingPeak||(pendingMeter&&rise!=pendingRise)||stand!=pendingStand||outlinePx!=pendingOutline||density!=pendingDensity||glowPct!=pendingGlow||outlineMode!=pendingOutlineMode;"), "a change of meter, tokens, peak, growth glow or the stand-out outline and glow redraws");
        check(flat(code("HudWindow")).contains("look.sameAs(powerLook)"), "a look change reaches the open HUD window");
    }

    private static List<String> planText(PowerBar.Look look) {
        List<String> out = new ArrayList<>();
        for (PowerMeter.Op o : PowerMeter.plan(look, 240, 168, true, 0.4, 0.0, 0.6, 1)) {
            out.add(o.kind + ":" + Integer.toHexString(o.colour) + ":" + o.x + ":" + o.y + ":" + o.a + ":" + o.b + ":" + o.c + ":" + o.text);
        }
        return out;
    }

    /** MS9 MS10 MS19: the Power bar page has the Look rows, sizes and switches from Theme; the screen's Analog is dimmed with the note and refuses without a HUD style; previews draw demo shares. */
    static void meterPage() throws Exception {
        String act = flat(code("SettingsActivity"));
        String page = act.substring(act.indexOf("private<VextendsView>voidjoinWhen("), act.indexOf("privatevoidquick()"));
        for (String key : new String[] {"POWER_HUD_LOOK", "POWER_SCREEN_LOOK", "POWER_METER_SIZE", "POWER_METER_HUD_SIZE", "POWER_METER_LABELS", "POWER_METER_MARKS", "POWER_METER_PEAK"}) {
            eq(1, count(page, "SettingsCodec." + key));
        }
        for (String t : new String[] {"POWER_METER_SIZE_MIN", "POWER_METER_SIZE_MAX", "POWER_METER_SIZE_STEP", "POWER_METER_HUD_MIN", "POWER_METER_HUD_MAX", "POWER_METER_HUD_STEP"}) {
            check(page.contains("Theme." + t + ","), "the range of " + t + " is Theme's");
        }
        check(page.contains("Theme.POWER_LOOK_NAMES"), "the choices' names are Theme's");
        // D30: the centre screen's Look is its own choice of the bar or a meter (no edge look), with no note and no guard on the HUD's Look
        check(page.contains("SettingsCodec.POWER_SCREEN_LOOK,screenLookIds(),screenLookNames()") && page.contains("powerRule(Applies.Power.SCREEN_LOOK)") && !page.contains("setAlpha"),
                "D30: the screen Look is its own choice, hidden with the bar's switch, not dimmed");
        check(!page.contains("screenAnalogApply") && !page.contains("POWER_SCREEN_NOTE") && !flat(code("Theme")).contains("POWER_SCREEN_NOTE"), "D30: no Analog guard and no note");
        check(Theme.POWER_LOOK_NAMES[0].equals("Bar") && Theme.POWER_LOOK_NAMES.length == 28 && Theme.POWER_LOOK_NAMES[1].equals("Motorsport sweep"), "the Look is the bar or a style");
        // MS10: the Layout canvas and every preview show the demo shares at once, with no frame
        check(flat(code("LayoutCanvas")).contains("powerLook.regenLen/(double)Theme.PERCENT,false);"), "the Layout canvas passes no glide");
        PowerBar.Look look = sweepLook();
        PowerMeter.Op demo = fillOf(PowerMeter.plan(look, 240, 168, true, Theme.POWER_PREVIEW_ACCEL_PCT / 100.0, look.regenLen / 100.0, Theme.POWER_PREVIEW_ACCEL_PCT / 100.0, 1),
                Theme.POWER_COLOURS[look.accelColour]);
        near(Theme.POWER_METER_SWEEP * 0.5 * Theme.POWER_PREVIEW_ACCEL_PCT / 100.0, demo.c, 1e-3);
        Clock clock = new Clock();
        Loop loop = new Loop();
        PowerGlide g = new PowerGlide(clock, loop);
        g.peakOn(true);
        g.snap(0.6, 0.35);
        check(!loop.on, "a preview asks for no frame");
        near(0.6, g.peak(), 0);
        check(flat(code("PowerWindow")).contains("PowerBar.floatSize(look,density,area)"), "the floating meter takes the bar's window rules");
    }

    /** What a replay made on the recording canvas: one string per call, with the paint as it was at the call. */
    static final class Rec {
        final List<String> calls = new ArrayList<>();
        final List<String> points = new ArrayList<>();
        int colour;
        Object style;
        float stroke;
        Object cap;
        /** The stroke join as the replay last set it (null while it never did). */
        Object join;
        /** The join in force at each rounded rectangle drawn. */
        final List<Object> rrJoins = new ArrayList<>();
        float size;
        Object align;
        /** How many times the replay set a typeface (once for every text it drew). */
        int faces;

        String stroked() {
            return colour + "/" + style + "/" + stroke + "/" + cap;
        }

        String filled() {
            return colour + "/" + style;
        }

        String texted() {
            return colour + "/" + style + "/" + size + "/" + align;
        }

        String paint() {
            return colour + "/" + style + "/" + stroke + "/" + cap + "/" + size + "/" + align;
        }

        /** The paint of a circle or a rectangle: its colour, its style and its stroke width (no cap, which those do not set). */
        String shaped() {
            return colour + "/" + style + "/" + stroke;
        }
    }

    static final class RecPaint extends android.graphics.Paint {
        Rec rec;

        @Override
        public void setColor(int c) {
            rec.colour = c;
        }

        @Override
        public void setStyle(Style s) {
            rec.style = s;
        }

        @Override
        public void setStrokeWidth(float w) {
            rec.stroke = w;
        }

        @Override
        public void setStrokeCap(Cap c) {
            rec.cap = c;
        }

        @Override
        public void setStrokeJoin(Join j) {
            rec.join = j;
        }

        @Override
        public void setTextSize(float s) {
            rec.size = s;
        }

        @Override
        public void setTextAlign(Align a) {
            rec.align = a;
        }

        @Override
        public android.graphics.Typeface setTypeface(android.graphics.Typeface t) {
            rec.faces++;
            return t;
        }
    }

    static final class RecRect extends android.graphics.RectF {
        @Override
        public void set(float l, float t, float r, float b) {
            left = l;
            top = t;
            right = r;
            bottom = b;
        }
    }

    static final class RecPath extends android.graphics.Path {
        Rec rec;

        @Override
        public void reset() {
            rec.points.clear();
        }

        @Override
        public void moveTo(float x, float y) {
            rec.points.add("m" + x + "," + y);
        }

        @Override
        public void lineTo(float x, float y) {
            rec.points.add("l" + x + "," + y);
        }

        @Override
        public void close() {
            rec.points.add("z");
        }
    }

    /** Records the four calls a replay may make; any other draw call reaches the Android stub and throws, which fails the case. */
    static final class RecCanvas extends android.graphics.Canvas {
        Rec rec;

        @Override
        public void drawArc(android.graphics.RectF o, float start, float sweep, boolean centre, android.graphics.Paint p) {
            rec.calls.add("arc " + o.left + "," + o.top + "," + o.right + "," + o.bottom + " " + start + " " + sweep + " " + centre + " " + rec.stroked());
        }

        @Override
        public void drawLine(float x1, float y1, float x2, float y2, android.graphics.Paint p) {
            rec.calls.add("line " + x1 + "," + y1 + "," + x2 + "," + y2 + " " + rec.stroked());
        }

        @Override
        public void drawPath(android.graphics.Path path, android.graphics.Paint p) {
            rec.calls.add("path " + rec.points + " " + rec.filled());
        }

        @Override
        public int save() {
            rec.calls.add("save");
            return 0;
        }

        @Override
        public void restore() {
            rec.calls.add("restore");
        }

        @Override
        public void translate(float dx, float dy) {
            rec.calls.add("translate " + dx + "," + dy);
        }

        @Override
        public boolean clipRect(float l, float t, float r, float b) {
            rec.calls.add("clip " + l + "," + t + "," + r + "," + b);
            return true;
        }

        @Override
        public void drawCircle(float cx, float cy, float r, android.graphics.Paint p) {
            rec.calls.add("circle " + cx + "," + cy + "," + r + " " + rec.shaped());
        }

        @Override
        public void drawRoundRect(android.graphics.RectF o, float rx, float ry, android.graphics.Paint p) {
            rec.rrJoins.add(rec.join);
            rec.calls.add("rrect " + o.left + "," + o.top + "," + o.right + "," + o.bottom + " " + rx + "," + ry + " " + rec.shaped());
        }

        @Override
        public void drawText(String t, float x, float y, android.graphics.Paint p) {
            rec.calls.add("text " + t + " " + x + "," + y + " " + rec.texted());
        }
    }

    static <T> T shell(Class<T> type) throws Exception {
        java.lang.reflect.Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return type.cast(((sun.misc.Unsafe) f.get(null)).allocateInstance(type));
    }

    static void put(Object target, String field, Object value) throws Exception {
        java.lang.reflect.Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    /** What the plan says one op must make on the canvas, written here from the op's numbers and not from the replay's code. */
    static String expected(PowerMeter.Op o) {
        String cap = o.round ? "ROUND" : "BUTT";
        switch (o.kind) {
            case PowerMeter.ARC:
                return "arc " + (o.x - o.a) + "," + (o.y - o.a) + "," + (o.x + o.a) + "," + (o.y + o.a) + " " + (o.b - Theme.POWER_METER_UP_DEG) + " " + o.c + " false " + o.colour
                        + "/STROKE/" + o.stroke + "/" + cap;
            case PowerMeter.LINE:
                return "line " + o.x + "," + o.y + "," + o.a + "," + o.b + " " + o.colour + "/STROKE/" + o.stroke + "/" + cap;
            case PowerMeter.CLIPPED:
                return "save|clip " + (o.round ? o.x + "," + o.d + "," + o.a + "," + o.stroke : o.d + "," + o.y + "," + o.stroke + "," + o.b) + "|rrect " + o.x + "," + o.y + "," + o.a + "," + o.b + " " + o.c + "," + o.c + " " + o.colour + "/FILL/0.0|restore";
            case PowerMeter.CIRCLE:
                return "circle " + o.x + "," + o.y + "," + o.a + " " + o.colour + "/" + (o.stroke > 0 ? "STROKE" : "FILL") + "/" + o.stroke;
            case PowerMeter.RECT:
                return "rrect " + o.x + "," + o.y + "," + o.a + "," + o.b + " " + o.c + "," + o.c + " " + o.colour + "/" + (o.stroke > 0 ? "STROKE" : "FILL") + "/" + o.stroke;
            case PowerMeter.FLAG:
                return "path [m" + o.x + "," + o.y + ", l" + o.a + "," + o.b + ", l" + o.c + "," + o.d + ", z] " + o.colour + "/FILL";
            default:
                String al = o.align == PowerMeter.LEFT ? "LEFT" : o.align == PowerMeter.RIGHT ? "RIGHT" : "CENTER";
                return "text " + o.text + " " + o.x + "," + o.y + " " + o.colour + "/FILL/" + o.a + "/" + al;
        }
    }

    /** Every call the power view's draw may make, in order: the structure of the draw, not its numbers. */
    static final class EventCanvas extends android.graphics.Canvas {
        List<String> events;

        @Override
        public int save() {
            events.add("save");
            return 0;
        }

        @Override
        public void restore() {
            events.add("restore");
        }

        @Override
        public void translate(float dx, float dy) {
            events.add("translate");
        }

        @Override
        public void scale(float sx, float sy) {
            events.add("scale " + sx + "," + sy);
        }

        @Override
        public boolean clipRect(float l, float t, float r, float b) {
            events.add("clip");
            return true;
        }

        @Override
        public void drawColor(int colour) {
            events.add("drawColor");
        }

        @Override
        public void drawArc(android.graphics.RectF o, float start, float sweep, boolean centre, android.graphics.Paint p) {
            events.add("draw");
        }

        @Override
        public void drawLine(float x1, float y1, float x2, float y2, android.graphics.Paint p) {
            events.add("draw");
        }

        @Override
        public void drawPath(android.graphics.Path path, android.graphics.Paint p) {
            events.add("draw");
        }

        @Override
        public void drawText(String t, float x, float y, android.graphics.Paint p) {
            events.add("draw");
        }

        @Override
        public void drawRoundRect(android.graphics.RectF r, float rx, float ry, android.graphics.Paint p) {
            events.add("draw");
        }
    }

    private static PowerBarDraw recordingDraw(PowerBar.Look look, boolean meter) throws Exception {
        Rec rec = new Rec();
        RecPaint paint = shell(RecPaint.class);
        paint.rec = rec;
        RecPath path = shell(RecPath.class);
        path.rec = rec;
        PowerBarDraw draw = shell(PowerBarDraw.class);
        put(draw, "paint", paint);
        put(draw, "rect", shell(RecRect.class));
        put(draw, "path", path);
        draw.meter(meter, false, 0.5);
        check(draw.set(look, false, 480, meter ? 336 : 24, 0.5, 0.25), "the draw took the look");
        return draw;
    }

    /** C3: the screen view's one draw is exactly one draw of the look between its save and its restore, with nothing drawn outside them. */
    static void onePaint() throws Exception {
        for (boolean meter : new boolean[] {false, true}) {
            EventCanvas c = shell(EventCanvas.class);
            c.events = new ArrayList<>();
            PowerView.paint(c, recordingDraw(meter ? sweepLook() : PowerBar.look(new HashMap<String, Object>()), meter), 3, 4, 1.2f, 1.2f, 10, 20);
            List<String> e = c.events;
            String at = (meter ? "meter " : "bar ") + e;
            check(e.size() > 4, "the look was drawn " + at);
            eq("save", e.get(0));
            check(e.get(1).equals("translate") && e.get(2).equals("scale 1.2,1.2") && e.get(3).equals("translate"), "the scale is the nudge's, about the pivot " + at);
            // the first save's own restore is the last event: nothing is drawn after it
            int depth = 0;
            for (int i = 0; i < e.size(); i++) {
                depth += e.get(i).equals("save") ? 1 : e.get(i).equals("restore") ? -1 : 0;
                check(depth > 0 || i == e.size() - 1, "nothing is drawn outside the one save and restore " + at);
            }
            eq(0, depth);
            eq("restore", e.get(e.size() - 1));
            // one draw of the look: the draw's own save, translate, the plan or the cells, restore; no second pass
            int saves = 0;
            for (String s : e) {
                saves += s.equals("save") ? 1 : 0;
            }
            check(saves >= 2 && !e.contains("drawColor"), "one look inside " + at);
            EventCanvas once = shell(EventCanvas.class);
            once.events = new ArrayList<>();
            recordingDraw(meter ? sweepLook() : PowerBar.look(new HashMap<String, Object>()), meter).draw(once, 3, 4);
            List<String> inner = new ArrayList<>(e.subList(4, e.size() - 1));
            eq(once.events, inner);
        }
        // C3: minimized with the meter look, the floating window is the thin bar (the mini bar's size, direction and colours); restored, the meter
        PowerBar.Look full = sweepLook(SettingsCodec.POWER_SCREEN_ANALOG, true);
        PowerBar.Look mini = sweepLook(SettingsCodec.POWER_SCREEN_ANALOG, true, SettingsCodec.POWER_MINI, true);
        check(full.meterShown() && !mini.meterShown() && mini.screenMeter(), "a minimized meter look is not drawn as the meter");
        check(!PowerBar.look(new HashMap<String, Object>()).meterShown() && !sweepLook().meterShown(), "no meter look, no meter");
        int[] area = {1600, 849, 0, 0};
        int[] box = PowerControls.miniSize(mini, 1f, area);
        check(box[2] != Math.round(mini.meterSize * 1f) && box[3] == Theme.POWER_MINI_THICK_DEFAULT_DP, "the mini is the thin bar's size " + Arrays.toString(box));
        String pv = flat(code("PowerView"));
        check(pv.contains("meter=next.meterShown();") && !pv.contains("next.screenMeter()") && !pv.contains("look.screenMeter()"), "the view draws the meter only through meterShown");
        // C3: the hold swells the meter by the C2a share for its short side, whole, never past its window; a window with no room does not
        for (float density : new float[] {1f, 2f}) {
            for (int dp : new int[] {Theme.POWER_METER_SIZE_MIN, Theme.POWER_METER_SIZE_DEFAULT, Theme.POWER_METER_SIZE_MAX}) {
                PowerBar.Look look = sweepLook(SettingsCodec.POWER_SCREEN_ANALOG, true, SettingsCodec.POWER_METER_SIZE, dp);
                int[] s = PowerBar.floatSize(look, density, area);
                eq(1f, PowerControls.meterPeak(s[2], s[3], s[0], s[1], density));
                int[] g = PowerControls.meterGrow(s[2], s[3], s[0], s[1], density, area);
                check(g[0] > 0 && g[1] > 0, "the drag window has room " + dp + " dp x" + density + " " + Arrays.toString(g));
                float peak = PowerControls.meterPeak(s[2], s[3], s[0] + g[0], s[1] + g[1], density);
                check(peak > 1.2f && peak <= Math.max(Theme.POWER_NUDGE_SCALE, (s[3] + Theme.POWER_NUDGE_ADD_DP * density) / s[3]) + 0.0001f, "the meter swells in the grown window " + peak);
                check(s[2] * peak <= s[0] + g[0] + 0.001f && s[3] * peak <= s[1] + g[1] + 0.001f, "and stays inside it");
            }
        }
        check(PowerControls.meterGrow(480, 336, 480, 336, 1f, new int[] {480, 336, 0, 0})[0] == 0, "no room in the free area, no growth");
        String view = flat(code("PowerView"));
        String draw = view.substring(view.indexOf("protectedvoidonDraw(Canvasc){"));
        check(draw.contains("floatsx=meter?nudge.scaleMeter(barW,barH,boxW,boxH,density):") && draw.contains("floatsy=meter?sx:"), "the meter's hold swell uses the meter's rule, whole");
        check(flat(code("PowerNudge")).contains("motion.nudgeScale(PowerControls.meterPeak(barW,barH,winW,winH,density))"), "the swell is the meter peak");
        String win = flat(code("PowerWindow"));
        check(win.contains("dragging&&look!=null&&look.meterShown()?PowerControls.meterGrow(barW,barH,winW,winH,density,window.freeArea())") && win.contains("window.placeRail(room[0],room[1],room[2],room[3]);")
                && count(win, "placeWindow();") == 3, "the drag grows the meter's window about the meter, at the start, on each move and on each place");
    }

    /** M8f: behaviour of the replay, the page's dim and note, the hidden HUD meter and the capital width. */
    static void meterRework() throws Exception {
        // the replay on a recording canvas: one call per op, in order, with the plan's numbers; an extra draw or a different number fails
        int calls = 0;
        for (double[] s : SHARES) {
            for (boolean night : new boolean[] {false, true}) {
                List<PowerMeter.Op> plan = PowerMeter.plan(sweepLook(), 480, 336, night, s[0], s[1], 0.5, 1);
                Rec rec = new Rec();
                RecPaint paint = shell(RecPaint.class);
                paint.rec = rec;
                RecPath path = shell(RecPath.class);
                path.rec = rec;
                RecCanvas canvas = shell(RecCanvas.class);
                canvas.rec = rec;
                PowerBarDraw draw = shell(PowerBarDraw.class);
                put(draw, "paint", paint);
                put(draw, "rect", shell(RecRect.class));
                put(draw, "path", path);
                put(draw, "plan", plan);
                put(draw, "look", PowerBar.look(new HashMap<String, Object>()));
                draw.replay(canvas);
                List<String> want = new ArrayList<>();
                for (PowerMeter.Op o : plan) {
                    want.add(expected(o));
                }
                eq(want, rec.calls);
                calls += rec.calls.size();
            }
        }
        check(calls > 100, "replayed " + calls + " calls");
        // the page builds, opens and changes through that one refresh; the screen Look is a dependent row, not dimmed
        String act = flat(code("SettingsActivity"));
        String page = act.substring(act.indexOf("private<VextendsView>voidjoinWhen("), act.indexOf("privatevoidquick()"));
        check(!page.contains("widgets.track(newRunnable") && !page.contains("dim.setAlpha(") && page.contains("powerRule(Applies.Power.SCREEN_LOOK)"), "SS4: the screen Look is a dependent row, not dimmed");
        // the rule itself (D30): the screen's Look applies while the bar shows on the screen, whatever the HUD draws
        check(Applies.powerRow(Applies.Power.SCREEN_LOOK, PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_SWEEP))), "a meter on the HUD: the screen's Look applies");
        check(Applies.powerRow(Applies.Power.SCREEN_LOOK, PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR))), "D30: a bar on the HUD: the screen's Look still applies");
        Map<String, Object> noScreen = stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_SWEEP);
        noScreen.put(SettingsCodec.POWER_FLOAT, false);
        check(!Applies.powerRow(Applies.Power.SCREEN_LOOK, PowerBar.look(noScreen)), "no bar on the screen: the Look is hidden");
        // a HUD area as small as an area gets: the meter is placed inside it as it is, never hidden by the car (L11)
        int[] area = {690, 120, 60, 60};
        int[] tiny = PowerHud.box(stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_SWEEP), HudMode.STANDARD, area);
        check(PowerHud.room(tiny) && tiny[0] >= area[0] && tiny[1] >= area[1] && tiny[0] + tiny[2] <= area[0] + area[2] && tiny[1] + tiny[3] <= area[1] + area[3], "placed inside the small area: " + Arrays.toString(tiny));
        check(!PowerHud.room(new int[] {area[0], area[1], 0, 0}), "a box of no size is not drawn");
        // M8f: capitals are 0.7 em wide, the rest 0.62
        near(0.7, Theme.POWER_METER_CAP_W, 1e-6);
        near(210, PowerMeter.textWidth("PWR", 100), 1e-3);
        near(466, PowerMeter.textWidth("PEAK 55", 100), 1e-3);
    }
}
