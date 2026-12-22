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
import java.util.Set;

/**
 * Plain-JVM tests for the three tape meters (power-meters M10, M10a, M10b; rows T1-T15 of designer-15 plus the ladder's lit ticks and the drum's carets): the Aviation
 * tape redrawn as the Rail tape, and the new Tape ladder and Tape drum. Each is run as a pure draw plan at every HUD and floating size, every value from -100 to 100
 * and the three Show modes; the replay is run on a recording canvas. The rows only a car or a screen can show (T16, T17) are in the builder report.
 */
public final class PowerTapeTests {
    private static int passed;
    private static final List<String> failures = new ArrayList<>();
    private static Path probeDir;

    interface Body {
        void run() throws Exception;
    }

    private static final int[] LOOKS = {Theme.POWER_LOOK_TAPE, Theme.POWER_LOOK_LADDER, Theme.POWER_LOOK_DRUM};
    private static final int[] SHOWS = {PowerBar.SHOW_BOTH, PowerBar.SHOW_ACCEL, PowerBar.SHOW_REGEN};

    public static void main(String[] args) throws Exception {
        runAll(java.nio.file.Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize());
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("T1 M10a: no frame, panel, window or read-out: no rectangle that is not a lit part, no outlined rectangle, in any tape plan", PowerTapeTests::noPanel);
        run("T2: at rest the figure is 0 and muted, the pointer is muted, no strip and no lit tick, the word is IDLE where it fits", PowerTapeTests::idle);
        run("T3: the pointer is fixed, the tape moves under it by the share, the strip runs from zero to the pointer, the ladder lights the ticks between", PowerTapeTests::pointer);
        run("T4: regeneration in Both draws below the zero line in the regeneration colour, numerals unsigned", PowerTapeTests::regen);
        run("T5 M9b: one side has scale 0 to 1, no zero line and only its own word", PowerTapeTests::oneSide);
        run("T6: Fixed is the side's colour, Changes with level colours each strip piece and lit tick at its own tape value, the pointer at the value", PowerTapeTests::colours);
        run("T7: the end fade: full alpha within 60 units of the pointer, smooth to 0 at 94, nothing drawn beyond", PowerTapeTests::fade);
        run("T8: every size, value and Show: the figure is kept, every op inside the box, every text at least 14 px, ops under the cap", PowerTapeTests::sizes);
        run("T9: the numerals are all or none, chosen by the widest one fitting its column and the 25 % spacing", PowerTapeTests::numerals);
        run("T10: minor ticks are dropped when under 4 px apart", PowerTapeTests::minors);
        run("T11: Labels off and Marks off give the compact layout; Marks off also removes the numerals and the ticks", PowerTapeTests::labelsMarks);
        run("T12: Glow while rising is the last ops and the bare plan is an unchanged prefix", PowerTapeTests::glow);
        run("T13 M10a: the figure and the numerals are bold, the word is not; the replay sets a typeface for every text", PowerTapeTests::bold);
        run("T14 D13: Stand out marks only the strip pieces and lit ticks as filled parts; the outline's alpha follows the part's, the text tone keeps its alpha", PowerTapeTests::standOut);
        run("T15 M10b: the tokens, the ids, the names and the choosers; Track opacity is hidden for the tapes; the plan is the same twice", PowerTapeTests::wiring);
        run("M10b B: the ladder lights the ticks from zero to the value in their own level colours, a head line sits at the pointer", PowerTapeTests::ladderLit);
        run("M10b C: the drum's figure stays clear of both carets at every size from HUD 80 px, and the carets draw back before the figure goes under 14 px", PowerTapeTests::drumCarets);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " tape meter cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   tape meters " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL tape meters " + name + ": " + t);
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

    /* ------------------------------------------------------------------ helpers */

    private static PowerBar.Look look(int id, Object... kv) {
        Map<String, Object> m = new HashMap<>();
        m.put(SettingsCodec.POWER_HUD_LOOK, id);
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return PowerBar.look(m);
    }

    private static List<PowerMeter.Op> plan(PowerBar.Look look, int[] box, double a, double r, float scale, double rise) {
        return PowerMeter.plan(look, box[0], box[1], true, a, r, 0, scale, rise);
    }

    /** The shares of a value from -100 to 100: acceleration above zero, regeneration below. */
    private static double[] shares(int v) {
        return new double[] {v > 0 ? v / 100.0 : 0, v < 0 ? -v / 100.0 : 0};
    }

    /** The boxes of a look: the HUD's 80 to 300 px in steps of 4 and the floating window's 120 to 480 in steps of 8, by the shape of the board. */
    private static List<int[]> boxes(int id, int hudStep, int floatStep) {
        List<int[]> out = new ArrayList<>();
        for (int size = 80; size <= 300; size += hudStep) {
            out.add(PowerBar.meterBox(id, size, Integer.MAX_VALUE, Integer.MAX_VALUE));
        }
        for (int size = 120; size <= 480; size += floatStep) {
            out.add(PowerBar.meterBox(id, size, Integer.MAX_VALUE, Integer.MAX_VALUE));
        }
        return out;
    }

    private static float[] tokens(int id) {
        return id == Theme.POWER_LOOK_TAPE ? Theme.POWER_M_TAPE : id == Theme.POWER_LOOK_LADDER ? Theme.POWER_M_LADDER : Theme.POWER_M_DRUM;
    }

    /** The board's scale and offset for a box, as the plan makes them. */
    private static final class Geo {
        final float s;
        final float ox;
        final float oy;
        final float[] t;
        final int id;

        Geo(int id, int[] box) {
            float[] b = Theme.POWER_M_BOARD[id - PowerBar.LOOK_DIAL];
            s = Math.min(box[0] / b[0], box[1] / b[1]);
            ox = (box[0] - b[0] * s) / 2;
            oy = (box[1] - b[1] * s) / 2;
            t = tokens(id);
            this.id = id;
        }

        float X(double x) {
            return ox + (float) x * s;
        }

        float Y(double y) {
            return oy + (float) y * s;
        }

        double bx(double px) {
            return (px - ox) / s;
        }

        double by(double py) {
            return (py - oy) / s;
        }

        double yc() {
            return t[0];
        }

        double perUnit() {
            return t[1];
        }

        /** The widths (board units) of a horizontal line's roles: zero, major, minor, lit major, lit minor, head. */
        double wZero() {
            return id == Theme.POWER_LOOK_TAPE ? t[15] : id == Theme.POWER_LOOK_LADDER ? t[21] : t[28];
        }

        double wMajor() {
            return id == Theme.POWER_LOOK_TAPE ? t[9] : id == Theme.POWER_LOOK_LADDER ? t[12] : t[26];
        }

        double wMinor() {
            return id == Theme.POWER_LOOK_TAPE ? t[10] : id == Theme.POWER_LOOK_LADDER ? t[13] : t[27];
        }

        double wHead() {
            return t[18];
        }
    }

    private static boolean wide(PowerMeter.Op o, Geo g, double board) {
        return Math.abs(o.stroke / g.s - board) < 1e-3;
    }

    private static int alphaOf(int colour) {
        return colour >>> Theme.POWER_ALPHA_SHIFT;
    }

    private static int rgb(int colour) {
        return colour & Theme.POWER_ALPHA_KEEP;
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

    /** The figure: the first bold digit text of the plan, which every tape adds before anything else. */
    private static PowerMeter.Op figure(List<PowerMeter.Op> plan) {
        for (PowerMeter.Op o : plan) {
            if (o.kind == PowerMeter.TEXT && o.bold && o.text.matches("[0-9]+")) {
                return o;
            }
        }
        return null;
    }

    /** The numerals: the bold digit texts after the figure. */
    private static List<PowerMeter.Op> numerals(List<PowerMeter.Op> plan) {
        List<PowerMeter.Op> out = new ArrayList<>();
        PowerMeter.Op fig = figure(plan);
        for (PowerMeter.Op o : plan) {
            if (o != fig && o.kind == PowerMeter.TEXT && o.bold) {
                out.add(o);
            }
        }
        return out;
    }

    private static PowerMeter.Op word(List<PowerMeter.Op> plan) {
        for (PowerMeter.Op o : plan) {
            if (o.kind == PowerMeter.TEXT && !o.bold) {
                return o;
            }
        }
        return null;
    }

    /** The horizontal lines of a plan: ticks, the zero line and the ladder's head line. */
    private static List<PowerMeter.Op> hLines(List<PowerMeter.Op> plan) {
        List<PowerMeter.Op> out = new ArrayList<>();
        for (PowerMeter.Op o : plan) {
            if (o.kind == PowerMeter.LINE && o.y == o.b) {
                out.add(o);
            }
        }
        return out;
    }

    private static List<PowerMeter.Op> zeroLines(List<PowerMeter.Op> plan, Geo g) {
        List<PowerMeter.Op> out = new ArrayList<>();
        for (PowerMeter.Op o : hLines(plan)) {
            if (wide(o, g, g.wZero())) {
                out.add(o);
            }
        }
        return out;
    }

    private static List<PowerMeter.Op> ticks(List<PowerMeter.Op> plan, Geo g) {
        List<PowerMeter.Op> out = new ArrayList<>();
        for (PowerMeter.Op o : hLines(plan)) {
            boolean head = g.id == Theme.POWER_LOOK_LADDER && wide(o, g, g.wHead());
            if (!head && !wide(o, g, g.wZero())) {
                out.add(o);
            }
        }
        return out;
    }

    /** The smooth step of the fade, written here: 3u^2 - 2u^3. */
    private static double fadeAt(double dy) {
        double d = Math.abs(dy);
        if (d <= 60) {
            return 1;
        }
        if (d >= 94) {
            return 0;
        }
        double u = (94 - d) / 34;
        return 3 * u * u - 2 * u * u * u;
    }

    private static boolean meets(float[] a, float[] b) {
        return a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3];
    }

    private static String flat(String s) {
        return s.replaceAll("\\s+", "");
    }

    private static String read(String file) throws Exception {
        return new String(Files.readAllBytes(probeDir.resolve(file)), StandardCharsets.UTF_8);
    }

    private static boolean samePlanOp(PowerMeter.Op x, PowerMeter.Op y) {
        return x.kind == y.kind && x.colour == y.colour && x.x == y.x && x.y == y.y && x.a == y.a && x.b == y.b && x.c == y.c && x.d == y.d && x.stroke == y.stroke
                && x.round == y.round && (x.text == null ? y.text == null : x.text.equals(y.text)) && x.align == y.align && x.part == y.part && x.bold == y.bold;
    }

    /* ------------------------------------------------------------------ T1 */

    static void noPanel() {
        int plans = 0;
        for (int id : LOOKS) {
            for (int[] box : boxes(id, 12, 40)) {
                for (int show : SHOWS) {
                    for (int v : new int[] {-100, -37, 0, 4, 37, 100}) {
                        double[] s = shares(v);
                        for (PowerMeter.Op o : plan(look(id, SettingsCodec.POWER_SHOW, show), box, s[0], s[1], 1f, 0)) {
                            check(o.kind != PowerMeter.RECT, "a rectangle in tape " + id + " " + Arrays.toString(box));
                            check(o.kind != PowerMeter.CLIPPED || (o.part == PowerMeter.PART_FILL), "an unlit clipped part in tape " + id);
                        }
                        plans++;
                    }
                }
            }
        }
        check(plans > 500, "ran " + plans);
    }

    /* ------------------------------------------------------------------ T2 */

    static void idle() {
        for (int id : LOOKS) {
            int[] box = PowerBar.meterBox(id, 200, 9999, 9999);
            Geo g = new Geo(id, box);
            PowerBar.Look l = look(id);
            List<PowerMeter.Op> p = plan(l, box, 0, 0, 1f, 0);
            PowerMeter.Op fig = figure(p);
            check(fig != null && fig.text.equals("0"), "the figure of tape " + id);
            eq(Theme.POWER_METER_MUTED[1], fig.colour);
            List<PowerMeter.Op> flags = ofKind(p, PowerMeter.FLAG);
            check(flags.size() == (id == Theme.POWER_LOOK_DRUM ? 2 : 1), "the pointers of tape " + id + ": " + flags.size());
            for (PowerMeter.Op f : flags) {
                eq(Theme.POWER_METER_MUTED[1], f.colour);
            }
            check(ofKind(p, PowerMeter.CLIPPED).isEmpty(), "a strip at rest in tape " + id);
            for (PowerMeter.Op o : p) {
                check(!(o.kind == PowerMeter.LINE && (o.part == PowerMeter.PART_FILL)), "a lit line at rest in tape " + id);
            }
            PowerMeter.Op w = word(p);
            check(w != null && w.text.equals(Theme.POWER_M_IDLE), "the word at rest in tape " + id + ": " + (w == null ? null : w.text));
            check(g.s > 0, "geometry");
        }
    }

    /* ------------------------------------------------------------------ T3 */

    /** The strip's ends in board y: the union of the clip windows of its pieces, or null. */
    private static double[] stripSpan(List<PowerMeter.Op> p, Geo g) {
        double lo = Double.MAX_VALUE;
        double hi = -Double.MAX_VALUE;
        for (PowerMeter.Op o : ofKind(p, PowerMeter.CLIPPED)) {
            lo = Math.min(lo, g.by(o.d));
            hi = Math.max(hi, g.by(o.stroke));
        }
        return lo == Double.MAX_VALUE ? null : new double[] {lo, hi};
    }

    static void pointer() {
        for (int id : LOOKS) {
            int[] box = PowerBar.meterBox(id, 300, 9999, 9999);
            Geo g = new Geo(id, box);
            for (int show : new int[] {PowerBar.SHOW_BOTH, PowerBar.SHOW_ACCEL}) {
                for (int k = 1; k <= 40; k++) {
                    double a = k / 40.0;
                    List<PowerMeter.Op> p = plan(look(id, SettingsCodec.POWER_SHOW, show), box, a, 0, 1f, 0);
                    for (PowerMeter.Op f : ofKind(p, PowerMeter.FLAG)) {
                        check(Math.abs(f.y - g.Y(g.yc())) < 0.01, "the pointer moved at share " + a + " in tape " + id);
                    }
                    // the tape moves under the pointer: every tick sits on the grid of values, the value at the pointer being the share
                    for (PowerMeter.Op o : ticks(p, g)) {
                        double v = a - (g.by(o.y) - g.yc()) / g.perUnit();
                        check(Math.abs(v / 0.05 - Math.round(v / 0.05)) < 1e-3, "a tick at value " + v + " is off the grid at share " + a + " in tape " + id);
                    }
                    for (PowerMeter.Op o : zeroLines(p, g)) {
                        check(Math.abs((g.by(o.y) - g.yc()) / g.perUnit() - a) < 1e-4, "the zero line is not " + a + " under the pointer");
                    }
                    double[] span = stripSpan(p, g);
                    if (id != Theme.POWER_LOOK_LADDER) {
                        check(span != null, "no strip at share " + a);
                        double want = Math.min(g.yc() + a * g.perUnit(), g.yc() + 94);
                        check(Math.abs(span[0] - g.yc()) < 0.6, "the strip does not start at the pointer: " + span[0]);
                        check(span[1] <= want + 0.6 && span[1] >= want - 4.5, "the strip does not end at zero: " + span[1] + " for " + want);
                    } else {
                        check(span == null, "the ladder has a strip");
                    }
                }
            }
        }
    }

    /* ------------------------------------------------------------------ T4 */

    static void regen() {
        int regen = Theme.POWER_COLOURS[3];
        for (int id : LOOKS) {
            int[] box = PowerBar.meterBox(id, 300, 9999, 9999);
            Geo g = new Geo(id, box);
            PowerBar.Look l = look(id, SettingsCodec.POWER_REGEN_COLOUR, 3);
            for (double r : new double[] {0.1, 0.2, 0.4}) {
                List<PowerMeter.Op> p = plan(l, box, 0, r, 1f, 0);
                List<PowerMeter.Op> zero = zeroLines(p, g);
                check(!zero.isEmpty(), "no zero line in Both for regeneration in tape " + id);
                double zeroY = g.by(zero.get(0).y);
                check(Math.abs((zeroY - g.yc()) / g.perUnit() + r) < 1e-4, "the zero line is not above the pointer by the share");
                double[] span = stripSpan(p, g);
                if (id != Theme.POWER_LOOK_LADDER) {
                    check(span[0] >= zeroY - 0.6 && span[1] <= g.yc() + 0.6, "the strip is not below the zero line, from it to the pointer");
                    for (PowerMeter.Op o : ofKind(p, PowerMeter.CLIPPED)) {
                        eq(rgb(regen), rgb(o.colour));
                    }
                } else {
                    int lit = 0;
                    for (PowerMeter.Op o : ticks(p, g)) {
                        if ((o.part == PowerMeter.PART_FILL)) {
                            lit++;
                            check(g.by(o.y) > zeroY - 0.01 && g.by(o.y) <= g.yc() + 0.01, "a lit tick is not below the zero line");
                            eq(rgb(regen), rgb(o.colour));
                        }
                    }
                    check(lit > 0, "no lit ticks for regeneration");
                }
                for (PowerMeter.Op o : p) {
                    if (o.kind == PowerMeter.TEXT) {
                        check(o.text.matches("[0-9]+|" + Theme.POWER_METER_POWER_TEXT + "|" + Theme.POWER_METER_CHARGE_TEXT + "|" + Theme.POWER_M_IDLE), "a signed or odd text: " + o.text);
                    }
                }
                PowerMeter.Op w = word(p);
                check(w == null || w.text.equals(Theme.POWER_METER_CHARGE_TEXT), "the word of regeneration is " + (w == null ? null : w.text));
            }
        }
    }

    /* ------------------------------------------------------------------ T5 */

    static void oneSide() {
        for (int id : LOOKS) {
            int[] box = PowerBar.meterBox(id, 300, 9999, 9999);
            Geo g = new Geo(id, box);
            for (int show : new int[] {PowerBar.SHOW_ACCEL, PowerBar.SHOW_REGEN}) {
                PowerBar.Look l = look(id, SettingsCodec.POWER_SHOW, show);
                for (double v : new double[] {0, 0.13, 0.5, 0.9, 1}) {
                    List<PowerMeter.Op> p = show == PowerBar.SHOW_ACCEL ? plan(l, box, v, 0, 1f, 0) : plan(l, box, 0, v, 1f, 0);
                    check(zeroLines(p, g).isEmpty(), "a zero line with one side in tape " + id);
                    for (PowerMeter.Op o : ticks(p, g)) {
                        double tv = v - (g.by(o.y) - g.yc()) / g.perUnit();
                        check(tv > -1e-6 && tv < 1 + 1e-6, "a tick at value " + tv + " outside 0 to 1 in tape " + id);
                    }
                    Set<String> allowed = new HashSet<>(Arrays.asList("0", "25", "50", "75", "100"));
                    for (PowerMeter.Op o : numerals(p)) {
                        check(allowed.contains(o.text), "numeral " + o.text + " on a 0 to 1 scale");
                    }
                    PowerMeter.Op w = word(p);
                    String own = show == PowerBar.SHOW_ACCEL ? Theme.POWER_METER_POWER_TEXT : Theme.POWER_METER_CHARGE_TEXT;
                    check(w == null || w.text.equals(v == 0 ? Theme.POWER_M_IDLE : own), "the word " + (w == null ? null : w.text) + " for one side " + show);
                }
            }
            // Both: acceleration says PWR and never CHG, regeneration the other way
            PowerMeter.Op wa = word(plan(look(id), box, 0.5, 0, 1f, 0));
            PowerMeter.Op wr = word(plan(look(id), box, 0, 0.5, 1f, 0));
            check(wa != null && wa.text.equals(Theme.POWER_METER_POWER_TEXT) && wr != null && wr.text.equals(Theme.POWER_METER_CHARGE_TEXT), "the words of Both");
        }
    }

    /* ------------------------------------------------------------------ T6 */

    /** The share of a plan op's centre along the tape, from its board y. */
    private static double valueAt(Geo g, double sv, double boardY) {
        return sv - (boardY - g.yc()) / g.perUnit();
    }

    static void colours() {
        for (int id : LOOKS) {
            int[] box = PowerBar.meterBox(id, 300, 9999, 9999);
            Geo g = new Geo(id, box);
            PowerBar.Look fixed = look(id, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_REGEN_COLOUR, 2);
            PowerBar.Look level = look(id, SettingsCodec.POWER_REGEN_COLOUR, 2, SettingsCodec.POWER_COLOUR_MODE, 1, SettingsCodec.POWER_FULL_COLOUR, 1, SettingsCodec.POWER_BRAKE, true);
            double lapV = Theme.POWER_M_END_LAP_LEN / g.perUnit();
            for (boolean accel : new boolean[] {true, false}) {
                for (double share : new double[] {0.3, 0.6, 1}) {
                    double a = accel ? share : 0;
                    double r = accel ? 0 : share;
                    double sv = accel ? share : -share;
                    // the pointer is the colour at the value
                    for (PowerBar.Look l : new PowerBar.Look[] {fixed, level}) {
                        List<PowerMeter.Op> p = plan(l, box, a, r, 1f, 0);
                        for (PowerMeter.Op f : ofKind(p, PowerMeter.FLAG)) {
                            eq(PowerColour.colourAt(l, accel, share, true), f.colour);
                        }
                    }
                    // Fixed: every strip piece and lit tick is the side's own colour
                    int base = PowerColour.base(fixed, accel);
                    for (PowerMeter.Op o : plan(fixed, box, a, r, 1f, 0)) {
                        if ((o.part == PowerMeter.PART_FILL)) {
                            eq(rgb(base), rgb(o.colour));
                        }
                    }
                    // Changes with level: each piece is the colour at its own tape value
                    List<PowerMeter.Op> p = plan(level, box, a, r, 1f, 0);
                    Set<Integer> seen = new HashSet<>();
                    for (PowerMeter.Op o : p) {
                        if (!(o.part == PowerMeter.PART_FILL)) {
                            continue;
                        }
                        double[] at;
                        if (o.kind == PowerMeter.CLIPPED) {
                            double mid = g.by((o.d + o.stroke) / 2);
                            at = new double[] {valueAt(g, sv, mid - 0.2), valueAt(g, sv, mid), valueAt(g, sv, mid + 0.2)};
                        } else if (o.kind == PowerMeter.LINE && !wide(o, g, g.wHead())) {
                            at = new double[] {valueAt(g, sv, g.by(o.y))};
                        } else {
                            continue;
                        }
                        boolean hit = false;
                        for (double v : at) {
                            double u = Math.max(0, Math.min(1, accel ? v : -v));
                            hit |= rgb(PowerColour.colourAt(level, accel, u, true)) == rgb(o.colour);
                        }
                        check(hit, "a lit part is not the colour at its own tape value, tape " + id + " accel " + accel + " share " + share + " lapV " + lapV);
                        seen.add(rgb(o.colour));
                    }
                    if (share == 1) {
                        check(seen.size() >= 3, "no run of colours with the colour by level: " + seen.size() + " in tape " + id);
                    }
                }
            }
        }
    }

    /* ------------------------------------------------------------------ T7 */

    static void fade() {
        for (int id : LOOKS) {
            for (int size : new int[] {140, 200, 300}) {
                int[] box = PowerBar.meterBox(id, size, 9999, 9999);
                Geo g = new Geo(id, box);
                int partial = 0;
                for (double a : new double[] {0, 0.37, 0.8, 1}) {
                    for (int show : new int[] {PowerBar.SHOW_BOTH, PowerBar.SHOW_ACCEL}) {
                        List<PowerMeter.Op> p = plan(look(id, SettingsCodec.POWER_SHOW, show), box, a, 0, 1f, 0);
                        for (PowerMeter.Op o : hLines(p)) {
                            double dy = g.by(o.y) - g.yc();
                            check(Math.abs(dy) <= 94 + 0.01, "a line beyond the fade at " + dy + " in tape " + id);
                            int want = (int) Math.round(255 * fadeAt(dy));
                            check(Math.abs(alphaOf(o.colour) - want) <= 1 || (id == Theme.POWER_LOOK_LADDER && Math.abs(dy) < 1e-6), "tick alpha " + alphaOf(o.colour) + " for " + want + " at " + dy + " in tape " + id);
                            partial += alphaOf(o.colour) > 0 && alphaOf(o.colour) < 255 ? 1 : 0;
                        }
                        PowerMeter.Op fig = figure(p);
                        for (PowerMeter.Op o : numerals(p)) {
                            double centre = g.by(o.y) - (Theme.POWER_METER_ASCENT - Theme.POWER_METER_DESCENT) / 2 * g.t[5];
                            double dy = centre - g.yc();
                            check(Math.abs(dy) <= 94 + 0.01, "a numeral beyond the fade at " + dy);
                            int want = (int) Math.round(255 * fadeAt(dy));
                            if (id == Theme.POWER_LOOK_DRUM) {
                                check(alphaOf(o.colour) <= want + 1, "a drum numeral stronger than the fade: " + alphaOf(o.colour) + " for " + want);
                            } else {
                                check(Math.abs(alphaOf(o.colour) - want) <= 1, "numeral alpha " + alphaOf(o.colour) + " for " + want + " at " + dy);
                            }
                            partial += alphaOf(o.colour) > 0 && alphaOf(o.colour) < 255 ? 1 : 0;
                        }
                        check(alphaOf(fig.colour) == 255, "the figure is faint");
                        PowerMeter.Op w = word(p);
                        check(w == null || alphaOf(w.colour) == 255, "the word is faint");
                        for (PowerMeter.Op f : ofKind(p, PowerMeter.FLAG)) {
                            check(alphaOf(f.colour) == 255, "the pointer is faint");
                        }
                        for (PowerMeter.Op o : ofKind(p, PowerMeter.CLIPPED)) {
                            double mid = g.by((o.d + o.stroke) / 2);
                            check(Math.abs(mid - g.yc()) <= 94 + 0.01, "a strip piece beyond the fade");
                            if (Math.abs(mid - g.yc()) <= 60 - 0.01) {
                                check(alphaOf(o.colour) == 255, "a strip piece within 60 units is not opaque: " + alphaOf(o.colour));
                            }
                            check(Math.abs(alphaOf(o.colour) - Math.round(255 * fadeAt(mid - g.yc()))) <= 1, "a strip piece's alpha is not the fade's");
                        }
                    }
                }
                check(partial > 0, "no mark fades at all in tape " + id);
            }
        }
    }

    /* ------------------------------------------------------------------ T8 */

    private static void checkPlan(List<PowerMeter.Op> plan, int[] box, String at) {
        check(!plan.isEmpty() && plan.size() < Theme.POWER_M_OPS_MAX, "a plan of " + plan.size() + " ops " + at);
        for (PowerMeter.Op o : plan) {
            float[] b = PowerMeter.bounds(o);
            check(b[0] >= -0.01f && b[1] >= -0.01f && b[2] <= box[0] + 0.01f && b[3] <= box[1] + 0.01f, "op " + o.kind + " " + Arrays.toString(b) + " is outside the box " + at);
            if (o.kind == PowerMeter.TEXT) {
                check(o.a >= Theme.POWER_METER_MIN_TEXT_PX, "text " + o.text + " of " + o.a + " px is under the least " + at);
            }
        }
        List<PowerMeter.Op> texts = ofKind(plan, PowerMeter.TEXT);
        for (int i = 0; i < texts.size(); i++) {
            for (int j = i + 1; j < texts.size(); j++) {
                check(!meets(PowerMeter.textBounds(texts.get(i)), PowerMeter.textBounds(texts.get(j))), "two texts meet " + texts.get(i).text + " " + texts.get(j).text + " " + at);
            }
        }
    }

    static void sizes() {
        int plans = 0;
        for (int id : LOOKS) {
            for (int[] box : boxes(id, 4, 8)) {
                for (int show : SHOWS) {
                    PowerBar.Look l = look(id, SettingsCodec.POWER_SHOW, show);
                    for (int v = -100; v <= 100; v++) {
                        double[] s = shares(v);
                        List<PowerMeter.Op> p = plan(l, box, s[0], s[1], 1f, 0);
                        String at = "tape " + id + " " + box[0] + "x" + box[1] + " show " + show + " value " + v;
                        checkPlan(p, box, at);
                        PowerMeter.Op fig = figure(p);
                        check(fig != null, "no figure " + at);
                        int want = show == PowerBar.SHOW_BOTH ? Math.abs(v) : show == PowerBar.SHOW_ACCEL ? Math.max(v, 0) : Math.max(-v, 0);
                        eq(Integer.toString(want), fig.text);
                        plans++;
                    }
                }
            }
        }
        // the numerals and the text size factor: inside the box and over the least size at 1.3 too (the figure may go where it cannot fit at that size)
        for (int id : LOOKS) {
            for (int[] box : boxes(id, 20, 40)) {
                for (int v : new int[] {-100, -37, 0, 37, 100}) {
                    double[] s = shares(v);
                    checkPlan(plan(look(id), box, s[0], s[1], 1.3f, 0), box, "x1.3 tape " + id + " " + box[0] + "x" + box[1] + " value " + v);
                    plans++;
                }
            }
        }
        System.out.println("tape sizes: " + plans + " plans");
        check(plans > 100000, "ran " + plans);
    }

    /* ------------------------------------------------------------------ T9 */

    /** Whether the widest numeral fits, written here from the tokens: its width at the drawn size inside the column, its height inside 25 % of the tape. */
    private static boolean fits(Geo g, float scale) {
        double drawn = Math.max(Theme.POWER_METER_MIN_TEXT_PX, g.t[5] * g.s) * scale;
        double column = g.id == Theme.POWER_LOOK_DRUM ? g.t[6] * g.s : g.X(g.t[4]);
        return PowerMeter.textWidth("100", (float) drawn) <= column && (Theme.POWER_METER_ASCENT + Theme.POWER_METER_DESCENT) * drawn <= 0.25 * g.perUnit() * g.s;
    }

    static void numerals() {
        int normal = 0;
        int compact = 0;
        for (int id : LOOKS) {
            for (int[] box : boxes(id, 4, 8)) {
                Geo g = new Geo(id, box);
                for (float scale : new float[] {1f, 1.3f}) {
                    for (int v : new int[] {0, 37, -62, 100}) {
                        double[] s = shares(v);
                        List<PowerMeter.Op> p = plan(look(id), box, s[0], s[1], scale, 0);
                        List<PowerMeter.Op> nums = numerals(p);
                        boolean fit = fits(g, scale);
                        String at = "tape " + id + " " + box[0] + "x" + box[1] + " x" + scale + " value " + v;
                        check(!nums.isEmpty() ? fit : true, "numerals drawn where the widest does not fit " + at);
                        if (id != Theme.POWER_LOOK_DRUM) {
                            PowerMeter.Op fig = figure(p);
                            if (fig != null) {
                                boolean isNormal = Math.abs(fig.x - g.X(g.t[id == Theme.POWER_LOOK_TAPE ? 19 : 25])) < 0.01;
                                check(isNormal == fit, "the layout is " + (isNormal ? "normal" : "compact") + " but the widest numeral " + (fit ? "fits" : "does not fit") + " " + at);
                                if (isNormal) {
                                    normal++;
                                    check(!nums.isEmpty(), "the normal layout has no numeral " + at);
                                } else {
                                    compact++;
                                    check(nums.isEmpty(), "the compact layout has numerals " + at);
                                }
                            }
                        } else if (scale == 1f && v == 37 && fit) {
                            check(!nums.isEmpty(), "the drum shows no numeral where they fit " + at);
                        }
                    }
                }
            }
        }
        check(normal > 100 && compact > 20, "normal " + normal + " compact " + compact);
    }

    /* ------------------------------------------------------------------ T10 */

    static void minors() {
        int with = 0;
        int without = 0;
        for (int id : LOOKS) {
            for (int[] box : boxes(id, 4, 8)) {
                Geo g = new Geo(id, box);
                List<PowerMeter.Op> p = plan(look(id), box, 0.37, 0, 1f, 0);
                int n = 0;
                for (PowerMeter.Op o : hLines(p)) {
                    n += wide(o, g, g.wMinor()) || (id == Theme.POWER_LOOK_LADDER && wide(o, g, g.t[15])) ? 1 : 0;
                }
                boolean want = 0.05 * g.perUnit() * g.s >= 4;
                check((n > 0) == want, "minor ticks " + n + " at " + g.s + " for tape " + id + " " + box[0] + "x" + box[1] + " want " + want);
                with += n > 0 ? 1 : 0;
                without += n > 0 ? 0 : 1;
            }
        }
        check(with > 20 && without > 0, "with " + with + " without " + without);
    }

    /* ------------------------------------------------------------------ T11 */

    static void labelsMarks() {
        for (int id : LOOKS) {
            int[] box = PowerBar.meterBox(id, 300, 9999, 9999);
            Geo g = new Geo(id, box);
            List<PowerMeter.Op> full = plan(look(id), box, 0.37, 0, 1f, 0);
            check(!numerals(full).isEmpty() && word(full) != null && !hLines(full).isEmpty(), "the full plan of tape " + id);
            List<PowerMeter.Op> noLabels = plan(look(id, SettingsCodec.POWER_METER_LABELS, false), box, 0.37, 0, 1f, 0);
            check(figure(noLabels) != null && word(noLabels) == null && numerals(noLabels).isEmpty() && !hLines(noLabels).isEmpty(), "Labels off keeps the figure and the ticks only, tape " + id);
            List<PowerMeter.Op> noMarks = plan(look(id, SettingsCodec.POWER_METER_MARKS, false), box, 0.37, 0, 1f, 0);
            check(figure(noMarks) != null && word(noMarks) != null && numerals(noMarks).isEmpty() && ticks(noMarks, g).isEmpty() && zeroLines(noMarks, g).isEmpty(), "Marks off removes the ticks and the numerals, tape " + id);
            if (id != Theme.POWER_LOOK_DRUM) {
                int at = id == Theme.POWER_LOOK_TAPE ? 19 : 25;
                eq(g.X(g.t[at]), figure(full).x);
                eq(g.X(g.t[at] + g.t[g.t.length - 1]), figure(noLabels).x);
                eq(g.X(g.t[at] + g.t[g.t.length - 1]), figure(noMarks).x);
            }
        }
    }

    /* ------------------------------------------------------------------ T12 */

    static void glow() {
        for (int id : LOOKS) {
            int[] box = PowerBar.meterBox(id, 300, 9999, 9999);
            Geo g = new Geo(id, box);
            PowerBar.Look l = look(id, SettingsCodec.POWER_RISE_GLOW, true);
            List<PowerMeter.Op> bare = plan(l, box, 0.5, 0, 1f, 0);
            List<PowerMeter.Op> lit = plan(l, box, 0.5, 0, 1f, 1);
            check(lit.size() > bare.size(), "no glow in tape " + id);
            for (int i = 0; i < bare.size(); i++) {
                check(samePlanOp(bare.get(i), lit.get(i)), "the bare plan is not a prefix at " + i + " in tape " + id);
            }
            for (int i = bare.size(); i < lit.size(); i++) {
                PowerMeter.Op o = lit.get(i);
                check(o.kind == PowerMeter.CIRCLE, "a glow op that is not a circle");
                check(Math.abs(o.y - g.Y(g.yc())) < 0.01, "the glow is not at the pointer");
            }
            check(plan(l, box, 0, 0.5, 1f, 1).size() == plan(l, box, 0, 0.5, 1f, 0).size(), "a glow while charging in tape " + id);
        }
    }

    /* ------------------------------------------------------------------ T13 */

    private static List<String> replayCalls(List<PowerMeter.Op> plan, boolean stand, int[] faces) throws Exception {
        PowerTests.Rec rec = new PowerTests.Rec();
        PowerTests.RecPaint paint = PowerTests.shell(PowerTests.RecPaint.class);
        paint.rec = rec;
        PowerTests.RecPath path = PowerTests.shell(PowerTests.RecPath.class);
        path.rec = rec;
        PowerTests.RecCanvas canvas = PowerTests.shell(PowerTests.RecCanvas.class);
        canvas.rec = rec;
        PowerBarDraw draw = PowerTests.shell(PowerBarDraw.class);
        PowerTests.put(draw, "paint", paint);
        PowerTests.put(draw, "rect", PowerTests.shell(PowerTests.RecRect.class));
        PowerTests.put(draw, "path", path);
        PowerTests.put(draw, "plan", plan);
        PowerTests.put(draw, "look", PowerBar.look(new java.util.HashMap<String, Object>()));
        PowerTests.put(draw, "stand", stand);
        PowerTests.put(draw, "outlinePx", stand ? 3f : 0f);
        PowerTests.put(draw, "density", stand ? 3f : 0f);
        PowerTests.put(draw, "glowPct", stand ? 100 : 0);
        PowerTests.put(draw, "outlineMode", stand ? 1 : 0);
        draw.replay(canvas);
        faces[0] = rec.faces;
        return rec.calls;
    }

    static void bold() throws Exception {
        for (int id : LOOKS) {
            int[] box = PowerBar.meterBox(id, 300, 9999, 9999);
            List<PowerMeter.Op> p = plan(look(id), box, 0.37, 0, 1f, 0);
            check(figure(p) != null && figure(p).bold, "the figure is not bold in tape " + id);
            check(!numerals(p).isEmpty(), "no numerals");
            for (PowerMeter.Op o : p) {
                if (o.kind != PowerMeter.TEXT) {
                    check(!o.bold, "a bold mark that is not a text");
                } else if (o.text.matches(Theme.POWER_METER_POWER_TEXT + "|" + Theme.POWER_METER_CHARGE_TEXT + "|" + Theme.POWER_M_IDLE)) {
                    check(!o.bold, "the word is bold");
                } else {
                    check(o.bold, "the figure or a numeral is not bold: " + o.text);
                }
            }
            int[] faces = new int[1];
            replayCalls(p, false, faces);
            eq(ofKind(p, PowerMeter.TEXT).size(), faces[0]);
        }
        String draw = flat(read("src/com/zkerhub/link/app/PowerBarDraw.java"));
        check(draw.contains("paint.setTypeface(o.bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);"), "the replay sets the face from the op's own flag");
        check(flat(read("test/app-allowlist.txt")).contains("android/graphics/Typeface#DEFAULT_BOLD"), "the bold face is allowed");
    }

    /* ------------------------------------------------------------------ T14 */

    static void standOut() throws Exception {
        for (int id : LOOKS) {
            int[] box = PowerBar.meterBox(id, 300, 9999, 9999);
            Geo g = new Geo(id, box);
            PowerBar.Look l = look(id, SettingsCodec.POWER_STAND, true);
            // the second plan is a share where the strip's ends fade
            List<PowerMeter.Op> p = plan(l, box, 0.9, 0, 1f, 0);
            int lit = 0;
            for (PowerMeter.Op o : p) {
                check((o.part == PowerMeter.PART_FILL) == (o.kind == PowerMeter.CLIPPED || (id == Theme.POWER_LOOK_LADDER && o.kind == PowerMeter.LINE && !wide(o, g, g.wZero()) && (o.stroke / g.s > g.wMajor() + 1e-3 || wide(o, g, g.wHead())))),
                        "the filled parts are marked wrongly: kind " + o.kind + " lit " + (o.part == PowerMeter.PART_FILL) + " in tape " + id);
                lit += (o.part == PowerMeter.PART_FILL) ? 1 : 0;
            }
            check(lit > 0 || id == Theme.POWER_LOOK_LADDER, "no filled part to outline in tape " + id);
            // the glow follows the part's alpha (power-bar D26b 5, the tape's one glow fading with the strip)
            boolean faded = false;
            List<String> calls = replayCalls(p, true, new int[1]);
            for (PowerMeter.Op o : p) {
                if (!(o.part == PowerMeter.PART_FILL)) {
                    continue;
                }
                int own = alphaOf(o.colour);
                int base = PowerInk.outline(o.colour | 0xFF000000);
                int want = rgb(base) | (Math.round(alphaOf(base) * own / 255f) << Theme.POWER_ALPHA_SHIFT);
                eq(want, PowerInk.outlineOf(o.colour));
                if (own < 255 && own > 0) {
                    faded = true;
                    boolean found = false;
                    int glow = (int) Math.round(Theme.ALPHA_MAX * Theme.POWER_HALO_ALPHA[0][0] * (own / (double) Theme.ALPHA_MAX)) << Theme.POWER_ALPHA_SHIFT;
                    for (String call : calls) {
                        found |= call.contains(" " + glow + "/");
                    }
                    check(found, "the faded part's glow is not at its own alpha: " + Integer.toHexString(glow));
                }
            }
            check(faded || id == Theme.POWER_LOOK_LADDER, "no faded filled part in tape " + id);
        }
        // the text tone keeps the alpha of the colour it lifts
        int dark = 0xFF1B2330;
        int lifted = PowerColour.textTone(dark);
        check(rgb(lifted) != rgb(dark), "the day ink is not lifted under the glow");
        int half = (dark & Theme.POWER_ALPHA_KEEP) | (0x80 << Theme.POWER_ALPHA_SHIFT);
        eq(0x80, alphaOf(PowerColour.textTone(half)));
        eq(rgb(lifted), rgb(PowerColour.textTone(half)));
        eq(lifted, PowerColour.textTone(dark));
        // and on the plate the replay draws a faded numeral in its tone at its own alpha
        int[] box = PowerBar.meterBox(Theme.POWER_LOOK_TAPE, 300, 9999, 9999);
        List<PowerMeter.Op> p = plan(look(Theme.POWER_LOOK_TAPE, SettingsCodec.POWER_STAND, true), box, 0.37, 0, 1f, 0);
        List<String> calls = replayCalls(p, true, new int[1]);
        boolean checked = false;
        for (PowerMeter.Op o : numerals(p)) {
            if (alphaOf(o.colour) < 255 && alphaOf(o.colour) > 0) {
                int tone = PowerColour.textTone(o.colour);
                eq(alphaOf(o.colour), alphaOf(tone));
                boolean found = false;
                for (String call : calls) {
                    found |= call.startsWith("text " + o.text + " ") && call.contains(" " + tone + "/FILL/");
                }
                check(found, "a faded numeral is not replayed in its tone");
                checked = true;
            }
        }
        check(checked, "no faded numeral");
    }

    /* ------------------------------------------------------------------ T15 and M10b wiring */

    static void wiring() throws Exception {
        eq(26, Theme.POWER_M_TAPE.length);
        eq(32, Theme.POWER_M_LADDER.length);
        eq(40, Theme.POWER_M_DRUM.length);
        eq("100", Theme.POWER_M_TAPE_FIT);
        eq(4.0, Theme.POWER_M_TAPE_MINOR_MIN_PX);
        String theme = read("src/com/zkerhub/link/app/Theme.java");
        check(!theme.contains("POWER_M_HILITE_H") && !theme.contains("POWER_M_READ_LINE"), "the slab's tokens are gone");
        eq(26, Theme.POWER_LOOK_LADDER);
        eq(27, Theme.POWER_LOOK_DRUM);
        eq("Aviation tape", Theme.POWER_LOOK_NAMES[Theme.POWER_LOOK_TAPE]);
        eq("Tape ladder", Theme.POWER_LOOK_NAMES[Theme.POWER_LOOK_LADDER]);
        eq("Tape drum", Theme.POWER_LOOK_NAMES[Theme.POWER_LOOK_DRUM]);
        eq(28, Theme.POWER_LOOK_NAMES.length);
        eq(PowerBar.KIND_METER, Theme.POWER_LOOK_KINDS[Theme.POWER_LOOK_LADDER]);
        eq(PowerBar.KIND_METER, Theme.POWER_LOOK_KINDS[Theme.POWER_LOOK_DRUM]);
        for (int id : new int[] {Theme.POWER_LOOK_LADDER, Theme.POWER_LOOK_DRUM}) {
            // the chooser stores the id and it is a meter on the HUD and, with Analog on, on the screen
            PowerBar.Look l = look(id, SettingsCodec.POWER_SCREEN_ANALOG, true);
            eq(id, l.hudLook);
            check(l.hudMeter() && l.screenMeter(), "the look " + id + " is not a meter");
            int[] box = PowerBar.meterBox(id, 200, 9999, 9999);
            check(box[1] == 200 && box[0] < 200, "the tape is tall, its height is the size: " + Arrays.toString(box));
        }
        long[] idx = PowerBar.indexes(Theme.POWER_LOOK_NAMES.length);
        boolean ladder = false;
        boolean drum = false;
        for (long i : idx) {
            ladder |= i == Theme.POWER_LOOK_LADDER;
            drum |= i == Theme.POWER_LOOK_DRUM;
        }
        check(ladder && drum, "the chooser's indexes reach both new looks");
        String page = flat(read("src/com/zkerhub/link/app/SettingsActivity.java"));
        check(page.contains("SettingsCodec.POWER_HUD_LOOK,PowerBar.indexes(Theme.POWER_LOOK_NAMES.length),Theme.POWER_LOOK_NAMES,"), "the HUD chooser lists every name");
        check(page.contains("powerRule(Applies.Power.TRACK)"), "Track opacity has its rule");
        check(flat(read("src/com/zkerhub/link/app/QuickItems.java")).contains("intnextBar=(bar+1)%Theme.POWER_LOOK_NAMES.length;"), "the quick cycle visits every name");
        // Track opacity: hidden under a tape, shown for the rest and where a plain bar still draws under a tape
        for (int id : LOOKS) {
            check(!Applies.powerRow(Applies.Power.TRACK, look(id, SettingsCodec.POWER_FLOAT, false)), "Track opacity shows with the HUD tape " + id + " and no screen bar");
            check(!Applies.powerRow(Applies.Power.TRACK, look(id, SettingsCodec.POWER_FLOAT, true, SettingsCodec.POWER_SCREEN_ANALOG, true)), "Track opacity shows with the tape " + id + " on both");
            check(Applies.powerRow(Applies.Power.TRACK, look(id, SettingsCodec.POWER_FLOAT, true, SettingsCodec.POWER_SCREEN_ANALOG, false)), "Track opacity is hidden though the screen draws the bar");
        }
        check(Applies.powerRow(Applies.Power.TRACK, look(PowerBar.LOOK_DIAL)) && Applies.powerRow(Applies.Power.TRACK, look(PowerBar.LOOK_BAR)), "Track opacity is hidden for another look");
        // the same inputs give the same plan, and a plan at rest never changes (no frame is asked for)
        for (int id : LOOKS) {
            int[] box = PowerBar.meterBox(id, 140, 9999, 9999);
            List<PowerMeter.Op> x = plan(look(id), box, 0, 0, 1f, 0);
            List<PowerMeter.Op> y = plan(look(id), box, 0, 0, 1f, 0);
            eq(x.size(), y.size());
            for (int i = 0; i < x.size(); i++) {
                check(samePlanOp(x.get(i), y.get(i)), "the plan at rest changes");
            }
        }
    }

    /* ------------------------------------------------------------------ B: the ladder */

    static void ladderLit() {
        int id = Theme.POWER_LOOK_LADDER;
        int[] box = PowerBar.meterBox(id, 300, 9999, 9999);
        Geo g = new Geo(id, box);
        PowerBar.Look level = look(id, SettingsCodec.POWER_COLOUR_MODE, 1, SettingsCodec.POWER_FULL_COLOUR, 1);
        for (double a : new double[] {0.2, 0.37, 0.6, 1}) {
            List<PowerMeter.Op> p = plan(level, box, a, 0, 1f, 0);
            int lit = 0;
            double top = 0;
            Set<Integer> colours = new HashSet<>();
            for (PowerMeter.Op o : ticks(p, g)) {
                double v = valueAt(g, a, g.by(o.y));
                boolean inside = v > 1e-6 && v <= a + 1e-6;
                check((o.part == PowerMeter.PART_FILL) == inside, "tick at value " + v + " lit " + (o.part == PowerMeter.PART_FILL) + " for share " + a);
                if ((o.part == PowerMeter.PART_FILL)) {
                    lit++;
                    top = Math.max(top, v);
                    // longer, bolder and in the colour of its own level
                    check(o.stroke / g.s > g.wMajor() + 1e-3, "a lit tick is not bolder");
                    eq(rgb(PowerColour.colourAt(level, true, Math.round(v / 0.05) * 0.05, true)), rgb(o.colour));
                    colours.add(rgb(o.colour));
                    check(Math.abs(o.a - o.x) > 0, "an empty tick");
                } else {
                    check(o.stroke / g.s <= g.wMajor() + 1e-3, "an unlit tick is bold");
                }
            }
            check(lit > 0, "no lit tick at share " + a);
            check(Math.abs(top - Math.floor(a / 0.05 + 1e-6) * 0.05) < 1e-6, "the lit block does not reach the value: " + top + " for " + a);
            if (a == 1) {
                check(colours.size() >= 3, "the lit ticks are not shaded by level: " + colours.size());
            }
            // the head line sits at the pointer in the pointer's colour
            int heads = 0;
            for (PowerMeter.Op o : hLines(p)) {
                if (wide(o, g, g.wHead())) {
                    heads++;
                    check(Math.abs(o.y - g.Y(g.yc())) < 0.01 && (o.part == PowerMeter.PART_FILL) && o.colour == ofKind(p, PowerMeter.FLAG).get(0).colour, "the head line is not at the pointer in its colour");
                }
            }
            eq(1, heads);
        }
        // Fixed: the lit ticks are the side's colour and longer than the plain ones
        List<PowerMeter.Op> p = plan(look(id), box, 0.5, 0, 1f, 0);
        double plain = 0;
        double litLen = 0;
        for (PowerMeter.Op o : ticks(p, g)) {
            if ((o.part == PowerMeter.PART_FILL)) {
                litLen = Math.max(litLen, o.a - o.x);
            } else {
                plain = Math.max(plain, o.a - o.x);
            }
        }
        check(litLen > plain, "the lit ticks are not longer: " + litLen + " against " + plain);
    }

    /* ------------------------------------------------------------------ C: the drum */

    static void drumCarets() {
        int id = Theme.POWER_LOOK_DRUM;
        int carets = 0;
        int backed = 0;
        for (int size = 80; size <= 300; size++) {
            int[] box = PowerBar.meterBox(id, size, 9999, 9999);
            Geo g = new Geo(id, box);
            for (int v : new int[] {0, 5, 9, 10, 37, 99, 100, -100, -62}) {
                double[] s = shares(v);
                List<PowerMeter.Op> p = plan(look(id), box, s[0], s[1], 1f, 0);
                PowerMeter.Op fig = figure(p);
                String at = "drum " + box[0] + "x" + box[1] + " value " + v;
                check(fig != null, "no figure " + at);
                check(fig.a >= Theme.POWER_METER_MIN_TEXT_PX, "the figure is under 14 px " + at);
                List<PowerMeter.Op> flags = ofKind(p, PowerMeter.FLAG);
                check(flags.size() == 0 || flags.size() == 2, "the carets are " + flags.size() + " " + at);
                for (PowerMeter.Op f : flags) {
                    check(!meets(PowerMeter.textBounds(fig), PowerMeter.bounds(f)), "the figure touches a caret " + at);
                    check(Math.abs(f.y - g.Y(g.yc())) < 0.01, "a caret is off the pointer line " + at);
                }
                carets += flags.size();
                if (flags.size() == 2) {
                    double backL = g.t[22] - g.bx(flags.get(0).x);
                    double backR = g.bx(flags.get(1).x) - g.t[24];
                    backed += backL > 1e-3 ? 1 : 0;
                    check(Math.abs(backL - backR) < 1e-3, "the carets do not draw back together " + at);
                    check(g.bx(flags.get(0).x) - g.t[23] >= g.t[38] - 1e-3, "a caret is shorter than the least " + at);
                }
                if (size >= 100 || (v != 100 && v != -100)) {
                    // wherever the figure fits between the carets as drawn, the figure is the unshrunk size or the largest that clears
                    check(flags.size() == 2, "the carets are missing " + at);
                }
            }
        }
        // the numerals fade out round the figure and the word: alpha is the tape's fade times a smooth step over the ramp that starts at the figure's and the word's reach
        int[] bigBox = PowerBar.meterBox(id, 300, 9999, 9999);
        Geo bg = new Geo(id, bigBox);
        int ramped = 0;
        for (int k = 0; k <= 40; k++) {
            List<PowerMeter.Op> p = plan(look(id), bigBox, k / 40.0, 0, 1f, 0);
            PowerMeter.Op fig = figure(p);
            PowerMeter.Op word = word(p);
            float mid = bg.Y(bg.yc());
            float[] fb = PowerMeter.textBounds(fig);
            double drawn = Math.max(Theme.POWER_METER_MIN_TEXT_PX, bg.t[5] * bg.s);
            double fitH = (Theme.POWER_METER_ASCENT + Theme.POWER_METER_DESCENT) * drawn;
            double gapIn = Math.max(mid - fb[1], (word == null ? fb[3] : PowerMeter.textBounds(word)[3]) - mid) / bg.s + fitH / 2 / bg.s + bg.t[36];
            for (PowerMeter.Op o : numerals(p)) {
                double dy = bg.by(o.y) - (Theme.POWER_METER_ASCENT - Theme.POWER_METER_DESCENT) / 2 * bg.t[5] - bg.yc();
                double u = Math.max(0, Math.min(1, (Math.abs(dy) - gapIn) / bg.t[35]));
                double want = 255 * fadeAt(dy) * u * u * (3 - 2 * u);
                check(Math.abs(alphaOf(o.colour) - want) <= 1.5, "a drum numeral at " + dy + " has alpha " + alphaOf(o.colour) + " not " + want);
                ramped += u > 0 && u < 1 ? 1 : 0;
            }
        }
        check(ramped > 0, "no numeral in the ramp round the figure");
        // at HUD 80 to 84 px the three-digit figure is already at the least size and still touches the carets as drawn: the carets draw back
        for (int size = 80; size <= 84; size++) {
            int[] box = PowerBar.meterBox(id, size, 9999, 9999);
            Geo g = new Geo(id, box);
            List<PowerMeter.Op> p = plan(look(id), box, 1, 0, 1f, 0);
            PowerMeter.Op fig = figure(p);
            check(fig != null && fig.text.equals("100"), "the 100 is missing at HUD " + size);
            check(fig.a >= Theme.POWER_METER_MIN_TEXT_PX, "under 14 px at HUD " + size);
            List<PowerMeter.Op> flags = ofKind(p, PowerMeter.FLAG);
            check(flags.size() == 2 && g.bx(flags.get(0).x) < g.t[22] - 1e-3, "the carets did not draw back at HUD " + size);
        }
        check(carets > 1000 && backed > 0, "carets " + carets + " backed " + backed);
    }
}
