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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain-JVM tests for the other nineteen analog meters, Glow while rising and End colour (power-meters M9; rows MS1-MS22 per meter, the M8g tests). Each meter is
 * run as a pure draw plan at every size of both places, font 1.0 and 1.3, day and night, labels and marks on and off, in the shares of a drive; the glide, the rise
 * strength and the keys are run on a fake clock; what the views and the page only wire is pinned in the source. The rows only a car or a screen can show are in the
 * builder report.
 */
public final class PowerMetersTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    /** The meters by Look id, and the ones that draw a needle or a big figure. */
    private static final int FIRST = PowerBar.LOOK_DIAL;
    private static final int LAST = Theme.POWER_LOOK_DRUM;
    private static final Set<Integer> NEEDLE = new HashSet<>(Arrays.asList(PowerBar.LOOK_DIAL, PowerBar.LOOK_HALF, Theme.POWER_LOOK_TWIN, Theme.POWER_LOOK_DIGITAL));
    private static final Set<Integer> FIGURE = new HashSet<>(Arrays.asList(PowerBar.LOOK_HALF, Theme.POWER_LOOK_ZONED, Theme.POWER_LOOK_DIGITAL, Theme.POWER_LOOK_MINIMAL, Theme.POWER_LOOK_SEGMENTED,
            Theme.POWER_LOOK_SPLIT, Theme.POWER_LOOK_ECO, Theme.POWER_LOOK_RINGS, Theme.POWER_LOOK_MATRIX, Theme.POWER_LOOK_TAPE, Theme.POWER_LOOK_GLOWRING, Theme.POWER_LOOK_ORBIT, Theme.POWER_LOOK_LADDER, Theme.POWER_LOOK_DRUM));
    private static final double[][] SHARES = {{0, 0}, {0.02, 0}, {0.3, 0}, {0.6, 0}, {1, 0}, {0, 0.35}, {0, 1}, {1, 1}};
    /** The shares of the box sizes: the floating meter's 120 to 480 dp at 1 and 2 density, and the HUD's 80 to 300 px. */
    private static final int[] WIDTHS = {80, 120, 140, 200, 300, 480, 960};

    public static void main(String[] args) throws Exception {
        runAll(java.nio.file.Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize());
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("MS8 M9: the Look names and kinds are one table; every new id is a meter and never an edge look or the bar; an unknown id is the bar", PowerMetersTests::ids);
        run("MS6 MS16 M9: every op, text and halo of every meter is inside its box at every size, font 1.0 and 1.3, both token sets, labels and marks on and off, with the glow and the End colour on", PowerMetersTests::inBox);
        run("MS2 M9: every meter draws nothing of a value at rest, the acceleration colour for a light and a full share, the regeneration colour for charging, and its figure", PowerMetersTests::values);
        run("MS4 M7: a needle meter draws a hairline and a hollow hub with no fill, shade or glow behind the needle", PowerMetersTests::needles);
        run("M9 M3: Glow while rising is off by default, draws nothing at rest or when charging, grows with the strength and the user's strength, and stays inside the box", PowerMetersTests::glow);
        run("M9 M3 D12: Fixed by default, the colour by level shades each side along the one colour function, and the zoned sweep ignores it", PowerMetersTests::endColour);
        run("MS17 M9: the night plan draws no day token; a colour is a token, the user's pick, or an alpha or a mix of them", PowerMetersTests::tokens);
        run("MS18 M9: replay() makes the plan's calls one for one for every new op kind; an extra draw fails; the replay decides nothing", PowerMetersTests::replay);
        run("MS5 M9: the rise strength follows the rate, fades over its time on the clock and is cleared by stop; the glide asks for frames only while it shows and none at rest", PowerMetersTests::riseGlide);
        run("MS13 MS22 M9: the five new keys are in both Resets and the page's section, default to off, 100 % and the top-and-bottom cut, fall back when damaged, and reach sameAs and the draw's redraw", PowerMetersTests::keys);
        run("MS7 MS15 MS21 M9: every new meter's HUD box is inside the area, off the car's boxes, at the ten to seven shape, ignores Direction; the screen follows the HUD's style", PowerMetersTests::places);
        run("M8g: the look row with the HUD on the bar and Analog stored on is dimmed with its note; a meter with no room is a box of no size through box()", PowerMetersTests::rowAndHide);
        run("M9a: every meter has the shape of its drawing, its size is the longer side, cut to the area by one scale, on the HUD and the screen", PowerMetersTests::aspect);
        run("M9a M1: Show defaults to Both, is one key in both Resets, and an old or damaged store reads Both", PowerMetersTests::showKey);
        run("M9a M1: the bar's bands and cells with one side are the whole length from the start and the other side is not drawn", PowerMetersTests::showBar);
        run("M9a M1: every edge look with one side draws that side over the whole band from its start, and only that side", PowerMetersTests::showEdges);
        run("M9a M1: every meter with one side draws only that side, its fill from the start of its scale over the whole sweep or length", PowerMetersTests::showMeters);
        run("M9b: one side shows only its label in every meter, the zoned sweep ignores End colour even in its glow, End colour keeps every rounded shape, the option rows follow the look, frames stop with no glow to draw, a slow rise glows", PowerMetersTests::m9b);
        run("MS11 M9: the plan classes hold no Android class, timer or colour literal; the replay's only new calls are drawCircle and drawRoundRect; the page has the new rows", PowerMetersTests::pins);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " power meter cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   power meters " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL power meters " + name + ": " + t);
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

    private static Map<String, Object> stored(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    private static PowerBar.Look look(int id, Object... kv) {
        Map<String, Object> m = stored(SettingsCodec.POWER_HUD_LOOK, id);
        m.putAll(stored(kv));
        return PowerBar.look(m);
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

    private static List<PowerMeter.Op> plan(PowerBar.Look look, float w, float h, boolean night, double a, double r, float scale, double rise) {
        return PowerMeter.plan(look, w, h, night, a, r, 0, scale, rise);
    }

    private static boolean sameOp(PowerMeter.Op x, PowerMeter.Op y) {
        return x.kind == y.kind && x.colour == y.colour && x.x == y.x && x.y == y.y && x.a == y.a && x.b == y.b && x.c == y.c && x.d == y.d && x.stroke == y.stroke
                && x.round == y.round && (x.text == null ? y.text == null : x.text.equals(y.text)) && x.align == y.align;
    }

    private static boolean samePlan(List<PowerMeter.Op> a, List<PowerMeter.Op> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!sameOp(a.get(i), b.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static int rgb(int colour) {
        return colour & Theme.POWER_ALPHA_KEEP;
    }

    private static boolean opaque(int colour) {
        return (colour >>> Theme.POWER_ALPHA_SHIFT) == Theme.ALPHA_MAX;
    }

    private static boolean meets(float[] a, float[] b) {
        return a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3];
    }

    /* ------------------------------------------------------------------ ids */

    static void ids() {
        eq(28, Theme.POWER_LOOK_NAMES.length);
        eq(Theme.POWER_LOOK_NAMES.length, Theme.POWER_LOOK_KINDS.length);
        eq(21, LAST - FIRST + 1);
        eq(LAST - FIRST + 1, Theme.POWER_M_BOARD.length);
        Set<String> names = new HashSet<>(Arrays.asList(Theme.POWER_LOOK_NAMES));
        eq(Theme.POWER_LOOK_NAMES.length, names.size());
        for (int id = FIRST; id <= LAST; id++) {
            PowerBar.Look l = look(id);
            eq(id, l.hudLook);
            eq(PowerBar.KIND_METER, Theme.POWER_LOOK_KINDS[id]);
            check(l.hudMeter() && !l.hudEdge(), "look " + id + " is a meter and no edge look");
            check(Theme.POWER_M_BOARD[id - FIRST][0] > 0 && Theme.POWER_M_BOARD[id - FIRST][1] > 0, "a board for " + id);
        }
        for (int id = 2; id <= 6; id++) {
            eq(PowerBar.KIND_EDGE, Theme.POWER_LOOK_KINDS[id]);
        }
        eq(Theme.POWER_LOOK_LADDER, look(Theme.POWER_LOOK_NAMES.length).hudLook);
        check(look(Theme.POWER_LOOK_NAMES.length).hudLook == Theme.POWER_LOOK_LADDER && look(Theme.POWER_LOOK_NAMES.length).hudMeter(), "an unknown Look falls back to default Tape ladder");
        eq("Aviation tape", Theme.POWER_LOOK_NAMES[Theme.POWER_LOOK_TAPE]);
    }

    /* ------------------------------------------------------------------ every op inside its box */

    private static void checkPlan(List<PowerMeter.Op> plan, float w, float h, String at) {
        check(!plan.isEmpty() && plan.size() < Theme.POWER_M_OPS_MAX, "a plan of " + plan.size() + " ops " + at);
        for (PowerMeter.Op o : plan) {
            float[] b = PowerMeter.bounds(o);
            check(b[0] >= -0.01f && b[1] >= -0.01f && b[2] <= w + 0.01f && b[3] <= h + 0.01f, "op " + o.kind + " " + java.util.Arrays.toString(b) + " is outside " + w + "x" + h + " " + at);
            if (o.kind == PowerMeter.TEXT) {
                check(o.a >= Theme.POWER_METER_MIN_TEXT_PX, "text " + o.text + " of " + o.a + " px is under the least " + at);
            }
        }
        for (int i = 0; i < plan.size(); i++) {
            for (int j = i + 1; j < plan.size(); j++) {
                if (plan.get(i).kind == PowerMeter.TEXT && plan.get(j).kind == PowerMeter.TEXT) {
                    check(!meets(PowerMeter.textBounds(plan.get(i)), PowerMeter.textBounds(plan.get(j))), "two texts meet " + plan.get(i).text + " " + plan.get(j).text + " " + at);
                }
            }
        }
    }

    static void inBox() {
        int plans = 0;
        for (int id = FIRST; id <= LAST; id++) {
            for (int longer : WIDTHS) {
                int[] boxOf = PowerBar.meterBox(id, longer, Integer.MAX_VALUE, Integer.MAX_VALUE);
                int w = boxOf[0];
                float h = boxOf[1];
                for (boolean labels : new boolean[] {true, false}) {
                    for (boolean marks : new boolean[] {true, false}) {
                        for (int cut : new int[] {0, 1}) {
                            PowerBar.Look l = look(id, SettingsCodec.POWER_METER_LABELS, labels, SettingsCodec.POWER_METER_MARKS, marks, SettingsCodec.POWER_METER_CUT, cut,
                                    SettingsCodec.POWER_RISE_GLOW, true, SettingsCodec.POWER_END_ACCEL, 3, SettingsCodec.POWER_END_REGEN, 5);
                            for (double[] s : SHARES) {
                                for (float scale : new float[] {1f, 1.3f}) {
                                    for (boolean night : new boolean[] {false, true}) {
                                        for (double rise : new double[] {0, 1}) {
                                            checkPlan(plan(l, w, h, night, s[0], s[1], scale, rise), w, h,
                                                    "look " + id + " " + w + " labels " + labels + " marks " + marks + " cut " + cut + " shares " + s[0] + "," + s[1] + " x" + scale + " night " + night + " rise " + rise);
                                            plans++;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // the sweep's own plan with the new options on
        for (int w : WIDTHS) {
            float h = PowerBar.meterHeight(w);
            PowerBar.Look l = look(PowerBar.LOOK_SWEEP, SettingsCodec.POWER_RISE_GLOW, true, SettingsCodec.POWER_END_ACCEL, 3, SettingsCodec.POWER_END_REGEN, 5);
            for (double[] s : SHARES) {
                checkPlan(PowerMeter.plan(l, w, h, true, s[0], s[1], 0.5, 1f, 1), w, h, "sweep " + w + " " + s[0] + "," + s[1]);
                plans++;
            }
        }
        check(plans > 10000, "ran " + plans + " plans");
        System.out.println("inBox: " + plans + " plans");
    }

    /* ------------------------------------------------------------------ values */

    /** Whether a mark of the plan (no text) is this colour; {@code any} counts a see-through one too (the glow ring's band is glow). */
    private static boolean hasFill(List<PowerMeter.Op> plan, int colour, boolean any) {
        for (PowerMeter.Op o : plan) {
            if (o.kind != PowerMeter.TEXT && (any || opaque(o.colour)) && rgb(o.colour) == rgb(colour)) {
                return true;
            }
        }
        return false;
    }

    /** The figure: the biggest numeric text of the plan, as digits. */
    private static String figureOf(List<PowerMeter.Op> plan) {
        PowerMeter.Op best = null;
        for (PowerMeter.Op o : plan) {
            if (o.kind == PowerMeter.TEXT && o.text.matches("[0-9]+%?( %)?") && (best == null || o.a > best.a)) {
                best = o;
            }
        }
        return best == null ? null : best.text.replaceAll("[^0-9]", "");
    }

    static void values() {
        for (int id = FIRST; id <= LAST; id++) {
            PowerBar.Look l = look(id, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_ACCEL_COLOUR, 2, SettingsCodec.POWER_REGEN_COLOUR, 3);
            int ac = Theme.POWER_COLOURS[2];
            int rc = Theme.POWER_COLOURS[3];
            List<PowerMeter.Op> rest = plan(l, 480, 336, true, 0, 0, 1, 0);
            boolean any = id == Theme.POWER_LOOK_GLOWRING || id == Theme.POWER_LOOK_BLADE || id == Theme.POWER_LOOK_CHEVRON;
            check(!hasFill(rest, ac, any) && !hasFill(rest, rc, any), "look " + id + " draws a value at rest");
            check(hasFill(plan(l, 480, 336, true, 0.6, 0, 1, 0), ac, any), "look " + id + " draws no acceleration colour for a light share");
            check(hasFill(plan(l, 480, 336, true, 1, 0, 1, 0), ac, any), "look " + id + " draws no acceleration colour at full");
            check(hasFill(plan(l, 480, 336, true, 0, 1, 1, 0), rc, any), "look " + id + " draws no regeneration colour when charging");
            check(!hasFill(plan(l, 480, 336, true, 0.6, 0, 1, 0), rc, any) || id == Theme.POWER_LOOK_TWIN || id == Theme.POWER_LOOK_RINGS || id == Theme.POWER_LOOK_SPLIT || id == Theme.POWER_LOOK_SHIFT || id == Theme.POWER_LOOK_ZONED,
                    "look " + id + " draws the regeneration colour while accelerating");
            if (FIGURE.contains(id)) {
                eq("0", figureOf(rest));
                eq("60", figureOf(plan(l, 480, 336, true, 0.6, 0, 1, 0)));
                eq("100", figureOf(plan(l, 480, 336, true, 1, 0, 1, 0)));
                eq("35", figureOf(plan(l, 480, 336, true, 0, 0.35, 1, 0)));
            }
            // a share grows the drawn fill: more or longer ops at full than at a light share, for the arc and bar fills
            List<PowerMeter.Op> light = plan(l, 480, 336, true, 0.3, 0, 1, 0);
            List<PowerMeter.Op> full = plan(l, 480, 336, true, 1, 0, 1, 0);
            check(!samePlan(light, full) && !samePlan(light, rest), "look " + id + " does not change with the share");
            // labels off draws no small label, only the big figure; a plan with labels on has at least as many texts
            PowerBar.Look quiet = look(id, SettingsCodec.POWER_METER_LABELS, false);
            int onTexts = 0;
            int offTexts = 0;
            for (PowerMeter.Op o : plan(look(id), 480, 336, true, 0.6, 0, 1, 0)) {
                onTexts += o.kind == PowerMeter.TEXT ? 1 : 0;
            }
            for (PowerMeter.Op o : plan(quiet, 480, 336, true, 0.6, 0, 1, 0)) {
                offTexts += o.kind == PowerMeter.TEXT ? 1 : 0;
            }
            check(offTexts <= onTexts && (FIGURE.contains(id) ? offTexts >= 1 : offTexts == 0), "labels off keeps only the figure for look " + id + ": " + offTexts + " of " + onTexts);
            // marks off draws fewer lines
            check(count(plan(look(id, SettingsCodec.POWER_METER_MARKS, false), 480, 336, true, 0.6, 0, 1, 0), PowerMeter.LINE) <= count(plan(look(id), 480, 336, true, 0.6, 0, 1, 0), PowerMeter.LINE),
                    "marks off draws no more lines for look " + id);
        }
    }

    private static int count(List<PowerMeter.Op> plan, int kind) {
        int n = 0;
        for (PowerMeter.Op o : plan) {
            n += o.kind == kind ? 1 : 0;
        }
        return n;
    }

    /* ------------------------------------------------------------------ needles */

    static void needles() {
        for (int id : NEEDLE) {
            for (boolean glowOn : new boolean[] {false, true}) {
                for (double[] s : SHARES) {
                    PowerBar.Look l = look(id, SettingsCodec.POWER_RISE_GLOW, glowOn);
                    List<PowerMeter.Op> plan = plan(l, 480, 336, true, s[0], s[1], 1, 1);
                    int rings = 0;
                    int from = 0;
                    for (int i = 0; i < plan.size(); i++) {
                        PowerMeter.Op o = plan.get(i);
                        if (o.kind == PowerMeter.CIRCLE && o.stroke > 0) {
                            rings++;
                            check(i > 0 && plan.get(i - 1).kind == PowerMeter.LINE && plan.get(i - 1).round, "the hub ring follows the needle's hairline in look " + id);
                            check(i + 1 < plan.size() && plan.get(i + 1).kind == PowerMeter.CIRCLE && plan.get(i + 1).stroke == 0, "the hub's centre dot follows the ring in look " + id);
                            // nothing filled between the previous dial's hub and this needle
                            for (int k = from; k < i - 1; k++) {
                                PowerMeter.Op b = plan.get(k);
                                boolean filled = b.kind == PowerMeter.FLAG || b.kind == PowerMeter.RECT && b.stroke == 0 || b.kind == PowerMeter.CIRCLE && b.stroke == 0;
                                check(!filled, "a fill or shade (" + b.kind + ") is behind the needle of look " + id + " shares " + Arrays.toString(s) + " glow " + glowOn);
                            }
                            from = i + 2;
                        }
                    }
                    eq(id == Theme.POWER_LOOK_TWIN ? 2 : 1, rings);
                }
            }
        }
    }

    /* ------------------------------------------------------------------ glow */

    /** The biggest radius among the ops from {@code from} on (the glow's rings, which a plan ends with). */
    private static float biggest(List<PowerMeter.Op> plan, int from) {
        float r = 0;
        for (PowerMeter.Op o : plan.subList(Math.min(from, plan.size()), plan.size())) {
            r = Math.max(r, o.a);
        }
        return r;
    }

    static void glow() {
        eq(false, look(FIRST).riseGlow);
        eq(Theme.POWER_RISE_STR_DEFAULT, look(FIRST).riseStr);
        for (int id = PowerBar.LOOK_SWEEP; id <= LAST; id++) {
            if (id >= 2 && id < FIRST) {
                continue;
            }
            PowerBar.Look off = look(id);
            PowerBar.Look on = look(id, SettingsCodec.POWER_RISE_GLOW, true);
            // off draws what it drew; on at rest or charging draws the same as off
            for (double[] s : new double[][] {{0, 0}, {0.01, 0}, {0, 0.5}, {0, 1}}) {
                check(samePlan(plan(off, 480, 336, true, s[0], s[1], 1, 1), plan(on, 480, 336, true, s[0], s[1], 1, 1)), "glow on draws something at " + Arrays.toString(s) + " in look " + id);
            }
            // a rise with the strength at 0 draws none
            check(samePlan(plan(off, 480, 336, true, 0.6, 0, 1, 1), plan(off, 480, 336, true, 0.6, 0, 1, 0)), "the glow is drawn while off in look " + id);
            check(samePlan(plan(on, 480, 336, true, 0.6, 0, 1, 0), plan(off, 480, 336, true, 0.6, 0, 1, 0)), "the glow is drawn with no rise in look " + id);
            // rising: the meter's own ops, then the glow's rings, bigger with the rise and with the user's strength
            List<PowerMeter.Op> bare = plan(off, 480, 336, true, 0.6, 0, 1, 1);
            List<PowerMeter.Op> lit = plan(on, 480, 336, true, 0.6, 0, 1, 1);
            check(lit.size() > bare.size() + Theme.POWER_M_HALO_RINGS - 1, "no glow rings added while rising in look " + id + ": " + lit.size() + " of " + bare.size());
            check(samePlan(bare, lit.subList(0, bare.size())), "the glow changed the meter's own ops in look " + id);
            for (PowerMeter.Op o : lit.subList(bare.size(), lit.size())) {
                check(o.kind == PowerMeter.CIRCLE && o.stroke == 0, "the glow is filled circles only in look " + id);
            }
            check(biggest(lit, bare.size()) >= biggest(plan(on, 480, 336, true, 0.6, 0, 1, 0.3), bare.size()), "the glow does not grow with the rise in look " + id);
            PowerBar.Look strong = look(id, SettingsCodec.POWER_RISE_GLOW, true, SettingsCodec.POWER_RISE_STR, Theme.POWER_RISE_STR_MAX);
            PowerBar.Look weak = look(id, SettingsCodec.POWER_RISE_GLOW, true, SettingsCodec.POWER_RISE_STR, Theme.POWER_RISE_STR_MIN);
            int tail = plan(off, 480, 336, true, 0.6, 0, 1, 1).size();
            check(biggest(plan(weak, 480, 336, true, 0.6, 0, 1, 1), tail) <= biggest(plan(strong, 480, 336, true, 0.6, 0, 1, 1), tail), "the strength slider does not grow the glow in look " + id);
            check(!samePlan(plan(weak, 480, 336, true, 0.6, 0, 1, 1), plan(strong, 480, 336, true, 0.6, 0, 1, 1)), "the strength slider changes nothing in look " + id);
        }
    }

    /* ------------------------------------------------------------------ End colour */

    private static double dist(int a, int b) {
        double d = 0;
        for (int shift : Theme.POWER_M_CHANNEL_SHIFTS) {
            double x = (a >> shift) & Theme.ALPHA_MAX;
            double y = (b >> shift) & Theme.ALPHA_MAX;
            d += Math.abs(x - y);
        }
        return d;
    }

    /** The opaque colours of the filled parts of a plan (the parts the outline goes round). */
    private static List<Integer> litColours(List<PowerMeter.Op> plan) {
        List<Integer> out = new ArrayList<>();
        for (PowerMeter.Op o : plan) {
            if ((o.part == PowerMeter.PART_FILL) && o.kind != PowerMeter.TEXT) {
                out.add(rgb(o.colour));
            }
        }
        return out;
    }

    /** The colours a night plan draws that are not a token, the track, white or the eco meter's green band: what the look takes from the user's colour and the colour by level. */
    private static Set<Integer> dataColours(List<PowerMeter.Op> plan, PowerBar.Look look) {
        Set<Integer> skip = new HashSet<>(Arrays.asList(rgb(Theme.POWER_METER_INK[1]), rgb(Theme.POWER_METER_MUTED[1]), rgb(Theme.POWER_METER_RED[1]), rgb(Theme.POWER_METER_BG[1]),
                rgb(PowerBar.trackColour(look.track)), rgb(Theme.POWER_M_WHITE), rgb(Theme.POWER_M_ECO_GREEN)));
        Set<Integer> out = new HashSet<>();
        for (PowerMeter.Op o : plan) {
            if (o.kind != PowerMeter.TEXT && !skip.contains(rgb(o.colour))) {
                out.add(rgb(o.colour));
            }
        }
        return out;
    }

    static void endColour() {
        // D12: Fixed is each side's chosen colour; Changes with level runs the acceleration from it through amber to the colour at full, the regeneration light to deep blue
        int ac = Theme.POWER_COLOURS[0];
        int rc = Theme.POWER_COLOURS[2];
        int full = Theme.POWER_COLOURS[1];
        eq(true, look(FIRST).levelColour);
        eq(Theme.POWER_COLOURS[Theme.POWER_FULL_COLOUR_DEFAULT], Theme.POWER_COLOURS[look(FIRST).fullColour]);
        for (int id = PowerBar.LOOK_SWEEP; id <= LAST; id++) {
            if (id >= 2 && id < FIRST) {
                continue;
            }
            PowerBar.Look off = look(id, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_REGEN_COLOUR, 2);
            PowerBar.Look on = look(id, SettingsCodec.POWER_REGEN_COLOUR, 2, SettingsCodec.POWER_COLOUR_MODE, 1, SettingsCodec.POWER_FULL_COLOUR, 1, SettingsCodec.POWER_BRAKE, true);
            if (PowerColour.zone(on) >= 0) {
                for (double[] s : SHARES) {
                    check(samePlan(plan(off, 480, 336, true, s[0], s[1], 1, 0), plan(on, 480, 336, true, s[0], s[1], 1, 0)), "a zone meter took the colour by level at " + Arrays.toString(s));
                }
                continue;
            }
            // Fixed: every part of a side is its chosen colour (a token, the track or white apart)
            eq(new HashSet<>(Arrays.asList(rgb(ac))), dataColours(plan(off, 480, 336, true, 1, 0, 1, 0), off));
            eq(new HashSet<>(Arrays.asList(rgb(rc))), dataColours(plan(off, 480, 336, true, 0, 1, 1, 0), off));
            check(!samePlan(plan(off, 480, 336, true, 1, 0, 1, 0), plan(on, 480, 336, true, 1, 0, 1, 0)), "the colour by level changes nothing for the acceleration in look " + id);
            check(!samePlan(plan(off, 480, 336, true, 0, 1, 1, 0), plan(on, 480, 336, true, 0, 1, 1, 0)), "the colour by level changes nothing for the regeneration in look " + id);
            boolean soft = id == Theme.POWER_LOOK_GLOWRING || id == Theme.POWER_LOOK_ORBIT;
            // a soft look (the Glow ring's layers, the Orbit comet) is all soft parts, which get no glow and no outline (D26b 3); the blade's body and the chevrons are fills
            check(soft == litColours(plan(off, 480, 336, true, 1, 0, 1, 0)).isEmpty(), "filled parts marked wrongly in look " + id);
            // on: the fill runs from the colour toward the colour at full, ending near it at full
            Set<Integer> run = dataColours(plan(on, 480, 336, true, 1, 0, 1, 0), on);
            check(run.size() >= 2, "no shaded run for the acceleration in look " + id + ": " + run.size());
            double nearest = Double.MAX_VALUE;
            double farthest = 0;
            for (int c : run) {
                nearest = Math.min(nearest, dist(c, full));
                farthest = Math.max(farthest, dist(c, full));
            }
            check(nearest < dist(ac, full) * 0.45, "the fill never nears the colour at full in look " + id + ": " + nearest);
            check(farthest >= dist(ac, full) * 0.4, "the fill does not start from the plain colour in look " + id + ": " + farthest);
            check(dataColours(plan(on, 480, 336, true, 0, 1, 1, 0), on).size() >= 2, "no shaded run for the regeneration in look " + id);
            // a light share stays near the plain colour: the colour follows the value
            double lightNearest = Double.MAX_VALUE;
            for (int c : dataColours(plan(on, 480, 336, true, 0.2, 0, 1, 0), on)) {
                lightNearest = Math.min(lightNearest, dist(c, full));
            }
            check(lightNearest > nearest, "a light share is as near the colour at full as a full one in look " + id);
        }
        // the colour at full does nothing while Fixed
        check(samePlan(plan(look(PowerBar.LOOK_DIAL, SettingsCodec.POWER_COLOUR_MODE, 0), 480, 336, true, 0.7, 0.3, 1, 0), plan(look(PowerBar.LOOK_DIAL, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_FULL_COLOUR, 4), 480, 336, true, 0.7, 0.3, 1, 0)), "the colour at full changed a Fixed plan");
    }

    /* ------------------------------------------------------------------ tokens */

    static void tokens() throws Exception {
        Set<Integer> day = new HashSet<>();
        day.add(rgb(Theme.POWER_METER_INK[0]));
        day.add(rgb(Theme.POWER_METER_MUTED[0]));
        day.add(rgb(Theme.POWER_METER_RED[0]));
        day.add(rgb(Theme.POWER_METER_BG[0]));
        day.removeAll(Arrays.asList(rgb(Theme.POWER_METER_INK[1]), rgb(Theme.POWER_METER_MUTED[1]), rgb(Theme.POWER_METER_RED[1]), rgb(Theme.POWER_METER_BG[1])));
        check(day.size() == 4, "the day tokens differ from the night ones");
        for (int id = FIRST; id <= LAST; id++) {
            PowerBar.Look plain = look(id, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_ACCEL_COLOUR, 2, SettingsCodec.POWER_REGEN_COLOUR, 3);
            PowerBar.Look shaded = look(id, SettingsCodec.POWER_ACCEL_COLOUR, 2, SettingsCodec.POWER_REGEN_COLOUR, 3, SettingsCodec.POWER_END_ACCEL, 4, SettingsCodec.POWER_END_REGEN, 5,
                    SettingsCodec.POWER_RISE_GLOW, true);
            Set<Integer> allowed = new HashSet<>();
            for (int night = 0; night < 2; night++) {
                allowed.add(rgb(Theme.POWER_METER_INK[night]));
                allowed.add(rgb(Theme.POWER_METER_MUTED[night]));
                allowed.add(rgb(Theme.POWER_METER_RED[night]));
                allowed.add(rgb(Theme.POWER_METER_BG[night]));
            }
            allowed.add(rgb(PowerBar.trackColour(look(id).track)));
            allowed.add(rgb(Theme.POWER_COLOURS[2]));
            allowed.add(rgb(Theme.POWER_COLOURS[3]));
            allowed.add(rgb(Theme.POWER_M_AMBER));
            allowed.add(rgb(Theme.POWER_M_ECO_GREEN));
            allowed.add(rgb(Theme.POWER_M_WHITE));
            for (double[] s : SHARES) {
                for (PowerMeter.Op o : plan(plain, 480, 336, true, s[0], s[1], 1, 1)) {
                    check(!day.contains(rgb(o.colour)), "a day token on the night plan of look " + id + ": " + Integer.toHexString(o.colour));
                    check(allowed.contains(rgb(o.colour)), "a colour that is no token or pick in look " + id + ": " + Integer.toHexString(o.colour));
                }
                for (PowerMeter.Op o : plan(shaded, 480, 336, true, s[0], s[1], 1, 1)) {
                    check(!day.contains(rgb(o.colour)), "a day token on the night plan with the options on in look " + id + ": " + Integer.toHexString(o.colour));
                }
                // the day plan does use the day tokens
            }
            boolean dayInk = false;
            for (PowerMeter.Op o : plan(plain, 480, 336, false, 0.6, 0, 1, 0)) {
                dayInk |= rgb(o.colour) == rgb(Theme.POWER_METER_INK[0]) || rgb(o.colour) == rgb(Theme.POWER_METER_MUTED[0]);
            }
            check(dayInk, "the day plan has no day token in look " + id);
        }
        // the views: the HUD takes the night tokens only, the screen the theme's
        String hv = flat(code("HudView"));
        check(hv.contains("power.meter(meter,true,") && !hv.substring(hv.indexOf("voidpower(boolean"), hv.indexOf("voidpowerStop()")).contains("Theme.night"), "the HUD meter takes the night tokens only");
    }

    /* ------------------------------------------------------------------ replay */

    static void replay() throws Exception {
        int calls = 0;
        for (int id = FIRST; id <= LAST; id++) {
            for (boolean on : new boolean[] {false, true}) {
                PowerBar.Look l = on ? look(id, SettingsCodec.POWER_RISE_GLOW, true, SettingsCodec.POWER_END_ACCEL, 4, SettingsCodec.POWER_END_REGEN, 3) : look(id);
                for (double[] s : SHARES) {
                    List<PowerMeter.Op> plan = plan(l, 480, 336, id % 2 == 0, s[0], s[1], 1, 1);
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
                    draw.replay(canvas);
                    List<String> want = new ArrayList<>();
                    for (PowerMeter.Op o : plan) {
                        want.addAll(Arrays.asList(PowerTests.expected(o).split("\\|")));
                    }
                    eq(want, rec.calls);
                    calls += rec.calls.size();
                }
            }
        }
        check(calls > 5000, "replayed " + calls + " calls");
        // the replay decides nothing: no Theme value but the arc's up angle, no maths
        String draw = flat(code("PowerBarDraw"));
        String replay = draw.substring(draw.indexOf("voidreplay("), draw.indexOf("privatevoidsolid("));
        check(replay.contains("c.clipRect(o.x,o.d,o.a,o.stroke);") && replay.contains("c.clipRect(o.d,o.y,o.stroke,o.b);"), "a clipped piece clips to its own numbers");
        check(!replay.replace("Theme.POWER_METER_UP_DEG", "").contains("Theme.") && !replay.contains("Math.") && !replay.contains("PowerBar.") && !replay.contains("PowerMeter.plan"), "the replay decides nothing");
        eq(1, count(replay, "c.drawCircle("));
        eq(2, count(replay, "c.drawRoundRect("));   // M9b: the rectangle and the clipped part of a shaded fill
        check(replay.contains("c.drawCircle(o.x,o.y,o.a,paint);") && replay.contains("c.drawRoundRect(rect,o.c,o.c,paint);"), "the new ops replay their own numbers");
    }

    private static int count(String s, String part) {
        int n = 0;
        for (int at = s.indexOf(part); at >= 0; at = s.indexOf(part, at + part.length())) {
            n++;
        }
        return n;
    }

    /* ------------------------------------------------------------------ the rise strength and the glide */

    private static final class Clock implements Anim.Clock {
        long t = 5000;

        @Override
        public long now() {
            return t;
        }
    }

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

    static void riseGlide() throws Exception {
        // the strength: rate over the full rate, never over 1; a small rise is none; it fades linearly over its time and then is 0
        Clock clock = new Clock();
        PowerRise rise = new PowerRise(clock);
        rise.update(0);
        check(!rise.showing(), "nothing before a rise");
        clock.t += 100;
        rise.update(0.02);
        double slow = rise.value();
        near(0.2 / Theme.POWER_RISE_FULL, slow, 1e-9);
        clock.t += 100;
        rise.update(0.5);
        near(1, rise.value(), 1e-9);
        clock.t += Theme.POWER_RISE_GLOW_MS / 2;
        near(0.5, rise.value(), 1e-9);
        rise.update(0.5);
        near(0.5, rise.value(), 1e-9);
        clock.t += Theme.POWER_RISE_GLOW_MS;
        near(0, rise.value(), 1e-9);
        check(!rise.showing(), "faded out");
        rise.update(0.2);
        near(0, rise.value(), 1e-9);
        clock.t += 1;
        rise.update(0.2 + Theme.POWER_RISE_MIN / 2);
        near(0, rise.value(), 1e-9);
        // falling does not glow
        clock.t += 100;
        rise.update(0.1);
        near(0, rise.value(), 1e-9);
        clock.t += 100;
        rise.update(0.9);
        check(rise.showing(), "a rise shows");
        rise.clear();
        near(0, rise.value(), 1e-9);

        // the glide: the frame loop runs while the glow shows and stops when it has faded and the glide has ended; none at rest
        Clock c = new Clock();
        Loop loop = new Loop();
        PowerGlide glide = new PowerGlide(c, loop);
        glide.riseOn(true);
        glide.to(0, 0);
        eq(0, loop.starts);
        glide.to(0, 0);
        glide.frame();
        eq(0, loop.starts);
        near(0, glide.rise(), 0);
        c.t += 100;
        glide.to(0.8, 0);
        check(loop.on, "a rise asks for frames");
        c.t += 100;
        glide.frame();
        check(glide.rise() > 0 && loop.on, "the glow shows while the glide runs");
        c.t += Theme.POWER_GLIDE_MS;
        glide.frame();
        check(glide.rise() > 0 || !loop.on, "the glide ended");
        // hold at the target: the glow fades by the clock, then the frame loop stops
        for (int i = 0; i < 40 && loop.on; i++) {
            c.t += 20;
            glide.to(0.8, 0);
            glide.frame();
        }
        check(!loop.on, "the frame loop ran on past the glow's fade");
        near(0, glide.rise(), 0);
        int starts = loop.starts;
        glide.to(0.8, 0);
        glide.frame();
        c.t += 1000;
        glide.frame();
        eq(starts, loop.starts);
        check(!loop.on, "frames at rest");
        // a fall asks for none beyond the glide's own
        glide.to(0, 0);
        c.t += Theme.POWER_GLIDE_MS + 10;
        glide.frame();
        check(!loop.on && glide.rise() == 0, "a fall shows no glow and ends its frames");
        // the switch off: no strength, a stop clears it
        glide.riseOn(false);
        glide.to(0.9, 0);
        c.t += 100;
        glide.to(0.9, 0);
        near(0, glide.rise(), 0);
        glide.riseOn(true);
        c.t += 100;
        glide.to(0.1, 0);
        c.t += Theme.POWER_GLIDE_MS + 10;
        glide.frame();
        glide.to(0.9, 0);
        c.t += 100;
        glide.frame();
        check(glide.rise() > 0, "rising again glows");
        glide.stop();
        near(0, glide.rise(), 0);
        check(!loop.on, "a stop ends the frames");
        // the draw: a strength change is a change to draw, and a bar has none
        PowerBarDraw draw = new PowerBarDrawProbe().draw();
        check(draw != null, "a draw");
    }

    /** The draw is built through the recording shells of PowerTests; here only the redraw decision of a strength change is run. */
    private static final class PowerBarDrawProbe {
        PowerBarDraw draw() throws Exception {
            PowerBarDraw draw = PowerTests.shell(PowerBarDraw.class);
            PowerTests.put(draw, "paint", PowerTests.shell(PowerTests.RecPaint.class));
            PowerTests.put(draw, "rect", PowerTests.shell(PowerTests.RecRect.class));
            PowerTests.put(draw, "path", PowerTests.shell(PowerTests.RecPath.class));
            PowerBar.Look l = look(PowerBar.LOOK_DIAL, SettingsCodec.POWER_RISE_GLOW, true);
            draw.meter(true, true, 0);
            draw.rise(0);
            check(draw.set(l, false, 480, 336, 0.5, 0), "the first set draws");
            check(!draw.set(l, false, 480, 336, 0.5, 0), "the same again does not");
            draw.rise(0.5);
            check(draw.set(l, false, 480, 336, 0.5, 0), "a new strength draws");
            check(!draw.set(l, false, 480, 336, 0.5, 0), "and the same strength does not");
            draw.meter(false, true, 0);
            draw.rise(0.9);
            check(draw.set(look(0), false, 480, 24, 0.5, 0), "a bar draws");
            draw.rise(0.1);
            check(!draw.set(look(0), false, 480, 24, 0.5, 0), "a rise strength is nothing to a bar");
            return draw;
        }
    }

    private static void near(double expected, double actual, double tol) {
        if (Math.abs(expected - actual) > tol) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    /* ------------------------------------------------------------------ keys */

    static void keys() throws Exception {
        String[] mine = {SettingsCodec.POWER_RISE_GLOW, SettingsCodec.POWER_RISE_STR, SettingsCodec.POWER_END_ACCEL, SettingsCodec.POWER_END_REGEN, SettingsCodec.POWER_METER_CUT};
        eq(Arrays.asList("pw_rglow", "pw_rstr", "pw_eacc", "pw_ereg", "pw_mcut"), Arrays.asList(mine));
        Set<String> reset = new HashSet<>(Arrays.asList(SettingsCodec.RESET_KEYS));
        Set<String> section = PowerTests.powerSection();
        List<String> all = Arrays.asList(SettingsCodec.POWER_KEYS);
        for (String k : mine) {
            check(reset.contains(k) && section.contains(k) && all.contains(k), k + " is in both Resets and the page's section");
        }
        PowerBar.Look d = PowerBar.look(new HashMap<String, Object>());
        eq(false, d.riseGlow);
        eq(Theme.POWER_RISE_STR_DEFAULT, d.riseStr);
        eq(true, d.levelColour);
        eq(Theme.POWER_FULL_COLOUR_DEFAULT, d.fullColour);
        eq(true, d.stand);
        eq(PowerBar.CUT_TB, d.cut);
        // damaged values are the defaults
        eq(Theme.POWER_RISE_STR_DEFAULT, PowerBar.look(stored(SettingsCodec.POWER_RISE_STR, 15)).riseStr);
        eq(Theme.POWER_RISE_STR_DEFAULT, PowerBar.look(stored(SettingsCodec.POWER_RISE_STR, 500)).riseStr);
        eq(Theme.POWER_RISE_STR_MAX, PowerBar.look(stored(SettingsCodec.POWER_RISE_STR, Theme.POWER_RISE_STR_MAX)).riseStr);
        // an old End colour is read once (D12): damaged falls back to default (Changes with level); on is Changes with level to that colour
        eq(true, PowerBar.look(stored(SettingsCodec.POWER_END_ACCEL, 99)).levelColour);
        eq(true, PowerBar.look(stored(SettingsCodec.POWER_END_ACCEL, Theme.POWER_COLOURS.length)).levelColour);
        eq(Theme.POWER_COLOURS.length - 1, PowerBar.look(stored(SettingsCodec.POWER_END_ACCEL, Theme.POWER_COLOURS.length)).fullColour);
        eq(true, PowerBar.look(stored(SettingsCodec.POWER_END_REGEN, "x")).levelColour);
        eq(PowerBar.CUT_TB, PowerBar.look(stored(SettingsCodec.POWER_METER_CUT, 5)).cut);
        eq(PowerBar.CUT_LR, PowerBar.look(stored(SettingsCodec.POWER_METER_CUT, 1)).cut);
        eq(true, PowerBar.look(stored(SettingsCodec.POWER_RISE_GLOW, true)).riseGlow);
        eq(Arrays.asList("Fixed", "Changes with level"), Arrays.asList(Theme.POWER_COLOUR_MODE_NAMES));
        // every key reaches sameAs and the draw's redraw
        PowerBar.Look base = PowerBar.look(new HashMap<String, Object>());
        Object[][] changes = {{SettingsCodec.POWER_RISE_GLOW, true}, {SettingsCodec.POWER_RISE_STR, 50}, {SettingsCodec.POWER_END_ACCEL, 3}, {SettingsCodec.POWER_END_REGEN, 3}, {SettingsCodec.POWER_METER_CUT, 1}};
        String draw = flat(code("PowerBarDraw"));
        for (Object[] c : changes) {
            PowerBar.Look other = PowerBar.look(stored(c));
            check(!base.sameAs(other), c[0] + " reaches sameAs");
        }
        for (String f : new String[] {"riseGlow", "riseStr", "levelColour", "fullColour", "stand", "cut"}) {
            check(draw.contains("a." + f + "==b." + f), f + " reaches the draw's comparison");
        }
        // a change of any of them is a different plan for the meter that reads it
        PowerBar.Look split = look(Theme.POWER_LOOK_SPLIT);
        check(!samePlan(plan(split, 480, 336, true, 0.5, 0, 1, 0), plan(look(Theme.POWER_LOOK_SPLIT, SettingsCodec.POWER_METER_CUT, 1), 480, 336, true, 0.5, 0, 1, 0)), "the cut changes the split circle");
        check(samePlan(plan(look(PowerBar.LOOK_DIAL), 480, 336, true, 0.5, 0, 1, 0), plan(look(PowerBar.LOOK_DIAL, SettingsCodec.POWER_METER_CUT, 1), 480, 336, true, 0.5, 0, 1, 0)), "the cut is the split circle's alone");
    }

    /* ------------------------------------------------------------------ places */

    static void places() {
        int boxes = 0;
        for (int id = FIRST; id <= LAST; id++) {
            for (HudMode mode : HudMode.values()) {
                for (int hudSize : new int[] {Theme.POWER_METER_HUD_MIN, Theme.POWER_METER_HUD_DEFAULT, Theme.POWER_METER_HUD_MAX}) {
                    for (int orient : new int[] {0, 1}) {
                        Map<String, Object> m = stored(SettingsCodec.POWER_HUD_LOOK, id, SettingsCodec.POWER_METER_HUD_SIZE, hudSize, SettingsCodec.POWER_HUD_ORIENT, orient);
                        int[] area = HudPlaces.area(m);
                        int[] b = PowerHud.box(m, mode);
                        boxes++;
                        if (!PowerHud.room(b)) {
                            continue;
                        }
                        check(b[0] >= area[0] && b[1] >= area[1] && b[0] + b[2] <= area[0] + area[2] && b[1] + b[3] <= area[1] + area[3], "meter " + id + " is outside the area " + Arrays.toString(b));
                        eq(Arrays.asList(PowerBar.meterBox(id, Math.max(b[2], b[3]), Integer.MAX_VALUE, Integer.MAX_VALUE)[0], PowerBar.meterBox(id, Math.max(b[2], b[3]), Integer.MAX_VALUE, Integer.MAX_VALUE)[1]), Arrays.asList(b[2], b[3]));
                        // the plan fits the box it is given
                        checkPlan(plan(PowerBar.look(m), b[2], b[3], true, 0.6, 0, 1, 1), b[2], b[3], "HUD box " + Arrays.toString(b));
                    }
                }
            }
            // the screen: Analog follows the HUD's style, for every new id
            PowerBar.Look on = look(id, SettingsCodec.POWER_SCREEN_ANALOG, true);
            check(on.screenMeter() && on.meterShown(), "Analog on the screen follows the HUD's meter " + id);
            check(!look(PowerBar.LOOK_BAR, SettingsCodec.POWER_SCREEN_ANALOG, true).screenMeter(), "Analog on the screen needs a HUD meter");
        }
        check(boxes > 100, "ran " + boxes + " boxes");
    }

    /* ------------------------------------------------------------------ M8g */

    static void rowAndHide() {
        // the HUD on the bar and Analog stored on: the screen's Look row is dimmed and the note shown, and the screen draws the bar
        PowerBar.Look barOn = PowerBar.look(stored(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR, SettingsCodec.POWER_SCREEN_ANALOG, true));
        check(!barOn.screenMeter() && !barOn.meterShown(), "Analog is stored on but the HUD is the bar, so the screen is the bar");
        for (int id = PowerBar.LOOK_SWEEP; id <= LAST; id++) {
            if (id >= 2 && id < FIRST) {
                continue;
            }
            check(look(id, SettingsCodec.POWER_SCREEN_ANALOG, true).screenMeter(), "the older Analog switch with a meter on the HUD is that meter on the screen");
        }
        // a meter in the smallest area is placed inside it, never hidden by the car (L11)
        for (int id = FIRST; id <= LAST; id++) {
            Map<String, Object> m = stored(SettingsCodec.POWER_HUD_LOOK, id);
            int[] tiny = {690, 120, 60, 60};
            int[] b = PowerHud.box(m, HudMode.STANDARD, tiny);
            check(PowerHud.room(b) && b[0] >= tiny[0] && b[1] >= tiny[1] && b[0] + b[2] <= tiny[0] + tiny[2] && b[1] + b[3] <= tiny[1] + tiny[3], "L11: the car hides nothing, so the meter is placed inside the small area: " + Arrays.toString(b));
            check(PowerHud.room(PowerHud.box(m, HudMode.STANDARD)), "the whole display holds the meter " + id);
        }
    }

    /* ------------------------------------------------------------------ source pins */

    static void pins() throws Exception {
        for (String file : new String[] {"PowerMeters", "PowerRise"}) {
            String src = new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + file + ".java")), StandardCharsets.UTF_8);
            check(!src.contains("import android") && !src.contains("android."), file + " holds no Android class");
            String c = flat(code(file));
            check(!c.contains("Anim.after") && !c.contains("postDelayed") && !c.contains("Handler") && !c.contains("Timer") && !c.contains("Anim.Every") && !c.contains("Random"), file + " owns no timer or chance");
            check(!c.matches("(?s).*0[xX][0-9a-fA-F]{6,8}.*"), file + " has no colour literal");
        }
        String allow = new String(Files.readAllBytes(probeDir.resolve("test/app-allowlist.txt")), StandardCharsets.UTF_8);
        check(allow.contains("\nandroid/graphics/Canvas#drawCircle\n") && allow.contains("\nandroid/graphics/Canvas#drawRoundRect\n"), "the two draw calls the new ops need are already allowed");
        String page = flat(code("SettingsActivity"));
        for (String key : new String[] {"POWER_RISE_GLOW", "POWER_RISE_STR", "POWER_COLOUR_MODE", "POWER_FULL_COLOUR", "POWER_STAND", "POWER_METER_CUT"}) {
            check(page.contains("SettingsCodec." + key + ","), "the Power bar page has the row of " + key);
        }
        // settings-structure SS4 (merged, rc-0129): the rows are hidden by a rule, not dimmed; the rules themselves are checked in the look loop below
        check(page.contains("powerRule(Applies.Power.COLOUR_MODE)") && page.contains("powerRule(Applies.Power.COLOUR_FULL_ROWS)") && page.contains("widgets.note(Theme.POWER_END_ZONED_NOTE),powerRule(Applies.Power.COLOUR_ZONED_NOTE)"),
                "Colour is hidden with its note for the zoned sweep");
        check(page.contains("powerRule(Applies.Power.SPLIT_CUT)"), "the cut row is hidden unless the Look is the split circle");
        eq("The zoned sweep, shift and eco meters keep their zone colours", Theme.POWER_END_ZONED_NOTE);
        // the views hand the switch to the glide and draw its strength on every set and every frame
        String pv = flat(code("PowerView"));
        String hv = flat(code("HudView"));
        check(pv.contains("glide.riseOn(PowerBar.riseWanted(meter,next));") && hv.contains("powerGlide.riseOn(PowerBar.riseWanted(meter,look));"), "the views hand the switch to the glide");
        eq(2, count(pv, "draw.rise(glide.rise());"));
        check(hv.contains("power.rise(glides?powerGlide.rise():previewRise);") && hv.contains("power.rise(powerGlide.rise());"), "the HUD view draws the glide's strength, on set and on a frame");
        check(flat(code("PowerPreview")).contains("hud.showRise(playing?glide.rise():look.riseGlow?Theme.POWER_RISE_DEMO:0);"), "the page's preview shows the glow");
        // PowerMeter and PowerBarDraw: the plan is made once, from one place, with the glide's strength
        String draw = flat(code("PowerBarDraw"));
        eq(1, count(draw, "PowerMeter.plan("));
        check(draw.contains("(pendingMeter&&rise!=pendingRise)"), "a new strength is a change to draw");
        String g = flat(code("PowerGlide"));
        check(g.contains("if(!active()&&!(peakOn&&peak.falling(accel()))&&!(riseOn&&rise.showing())){moving=false;loop.stop();}"), "frames only while a glide runs, the peak falls or the glow shows");
    }

    /* ------------------------------------------------------------------ M9a: the shape of each meter */

    static void aspect() {
        int tall = 0;
        for (int id = PowerBar.LOOK_SWEEP; id <= LAST; id++) {
            if (id >= 2 && id < FIRST) {
                continue;
            }
            float[] board = PowerBar.board(id);
            for (int want : new int[] {Theme.POWER_METER_HUD_MIN, Theme.POWER_METER_HUD_DEFAULT, Theme.POWER_METER_HUD_MAX, Theme.POWER_METER_SIZE_MIN, Theme.POWER_METER_SIZE_DEFAULT, Theme.POWER_METER_SIZE_MAX}) {
                int[] b = PowerBar.meterBox(id, want, Integer.MAX_VALUE, Integer.MAX_VALUE);
                eq(want, Math.max(b[0], b[1]));
                check(Math.abs(b[0] / (double) b[1] - board[0] / board[1]) < 0.03 + Math.max(board[0] / board[1], board[1] / board[0]) / Math.min(b[0], b[1]), "the shape of meter " + id + " at " + want + ": " + b[0] + "x" + b[1]);
                // cut to a place: the same shape, inside the place, never squashed
                int[] cut = PowerBar.meterBox(id, want, want / 3 + 1, want / 2 + 1);
                check(cut[0] <= want / 3 + 1 && cut[1] <= want / 2 + 1 && cut[0] > 0 && cut[1] > 0, "cut inside the place " + Arrays.toString(cut));
                check(Math.abs(cut[0] / (double) cut[1] - board[0] / board[1]) < 0.06 + 2 * Math.max(board[0] / board[1], board[1] / board[0]) / Math.min(cut[0], cut[1]), "cut keeps the shape of meter " + id + " " + Arrays.toString(cut));
            }
            int[] shown = PowerBar.meterBox(id, 200, Integer.MAX_VALUE, Integer.MAX_VALUE);
            tall += shown[1] > shown[0] ? 1 : 0;
        }
        // the tall ones are the vertical bar and the three tapes (aviation tape, ladder, drum); the others are wide or square
        eq(4, tall);
        int[] tape = PowerBar.meterBox(Theme.POWER_LOOK_TAPE, 200, 9999, 9999);
        check(tape[1] == 200 && tape[0] < 200, "the tape is tall, its height is the size");
        int[] blade = PowerBar.meterBox(Theme.POWER_LOOK_BLADE, 200, 9999, 9999);
        check(blade[0] == 200 && blade[1] < 100, "the blade is wide, its width is the size");
        check(PowerBar.meterBox(PowerBar.LOOK_SWEEP, 240, 9999, 9999)[1] == 168 && PowerBar.meterWidth(240, 9999, 9999) == 240, "the sweep is still ten to seven");
        // the screen: the window box holds the meter at the size set, in density, and the touch floor does not squash it
        for (int id : new int[] {Theme.POWER_LOOK_TAPE, Theme.POWER_LOOK_BLADE, PowerBar.LOOK_DIAL}) {
            for (float density : new float[] {1f, 2f}) {
                PowerBar.Look l = look(id, SettingsCodec.POWER_SCREEN_ANALOG, true, SettingsCodec.POWER_METER_SIZE, 240);
                int[] size = PowerBar.floatSize(l, density, new int[] {3000, 2000, 0, 0});
                eq(Math.round(240 * density), Math.max(size[2], size[3]));
                int[] want = PowerBar.meterBox(id, Math.round(240 * density), 3000, 2000);
                eq(Arrays.asList(want[0], want[1]), Arrays.asList(size[2], size[3]));
                int[] small = PowerBar.floatSize(l, density, new int[] {300, 150, 0, 0});
                check(small[2] <= 300 && small[3] <= 150, "the meter is cut to the free area");
            }
        }
    }

    /* ------------------------------------------------------------------ M9a M1: Show */

    static void showKey() throws Exception {
        eq("pw_show", SettingsCodec.POWER_SHOW);
        check(Arrays.asList(SettingsCodec.POWER_KEYS).contains(SettingsCodec.POWER_SHOW) && Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.POWER_SHOW)
                && PowerTests.powerSection().contains(SettingsCodec.POWER_SHOW), "Show is in both Resets and the page's section");
        eq(Arrays.asList("Both", "Acceleration only", "Regen only"), Arrays.asList(Theme.POWER_SHOW_NAMES));
        eq(PowerBar.SHOW_BOTH, PowerBar.look(new HashMap<String, Object>()).show);
        eq(PowerBar.SHOW_ACCEL, PowerBar.look(stored(SettingsCodec.POWER_SHOW, 1)).show);
        eq(PowerBar.SHOW_REGEN, PowerBar.look(stored(SettingsCodec.POWER_SHOW, 2)).show);
        for (Object bad : new Object[] {3, -1, 99, "x", 1.5, true}) {
            eq(PowerBar.SHOW_BOTH, PowerBar.look(stored(SettingsCodec.POWER_SHOW, bad)).show);
        }
        check(!PowerBar.look(new HashMap<String, Object>()).sameAs(PowerBar.look(stored(SettingsCodec.POWER_SHOW, 1))), "Show reaches sameAs");
        check(flat(code("PowerBarDraw")).contains("a.show==b.show"), "Show reaches the draw's comparison");
        String page = flat(code("SettingsActivity"));
        check(page.contains("SettingsCodec.POWER_SHOW,PowerBar.indexes(Theme.POWER_SHOW_NAMES.length)"), "the Power bar page has the Show choice");
        PowerBarDraw draw = PowerTests.shell(PowerBarDraw.class);
        PowerTests.put(draw, "paint", PowerTests.shell(PowerTests.RecPaint.class));
        PowerTests.put(draw, "rect", PowerTests.shell(PowerTests.RecRect.class));
        PowerTests.put(draw, "path", PowerTests.shell(PowerTests.RecPath.class));
        draw.meter(false, true, 0);
        check(draw.set(PowerBar.look(new HashMap<String, Object>()), false, 480, 24, 0.5, 0), "the first set draws");
        check(draw.set(PowerBar.look(stored(SettingsCodec.POWER_SHOW, 1)), false, 480, 24, 0.5, 0), "a Show change draws");
    }

    static void showBar() throws Exception {
        for (boolean vertical : new boolean[] {false, true}) {
            for (double share : new double[] {0, 0.02, 0.3, 0.5, 1}) {
                float w = vertical ? 24 : 480;
                float h = vertical ? 480 : 24;
                float len = vertical ? h : w;
                // acceleration only: the regeneration's share is not drawn, the acceleration's band is the whole length from the start
                float[][] acc = PowerBar.bands(vertical, w, h, share, 1, PowerBar.SHOW_ACCEL);
                check(acc[1][2] <= acc[1][0] || acc[1][3] <= acc[1][1], "the regeneration band is drawn with Acceleration only");
                float[][] reg = PowerBar.bands(vertical, w, h, 1, share, PowerBar.SHOW_REGEN);
                check(reg[0][2] <= reg[0][0] || reg[0][3] <= reg[0][1], "the acceleration band is drawn with Regeneration only");
                for (float[] band : new float[][] {acc[0], reg[1]}) {
                    if (share == 0) {
                        continue;
                    }
                    if (vertical) {
                        near(h, band[3], 1e-3);
                        near(share * len, band[3] - band[1], 1e-3);
                    } else {
                        near(0, band[0], 1e-3);
                        near(share * len, band[2] - band[0], 1e-3);
                    }
                }
                float[][] both = PowerBar.bands(vertical, w, h, share, 0, PowerBar.SHOW_BOTH);
                float[][] old = PowerBar.bands(vertical, w, h, share, 0);
                check(Arrays.deepEquals(both, old), "Both is the bar as it was");
            }
        }
        // the cells: all 2 * segs of the one side, lit from the start
        for (int segs : new int[] {Theme.POWER_SEGMENTS_MIN, Theme.POWER_SEGMENTS, Theme.POWER_SEGMENTS_MAX}) {
            PowerBar.Look both = PowerBar.look(stored(SettingsCodec.POWER_SEGMENTS, segs));
            PowerBar.Look one = PowerBar.look(stored(SettingsCodec.POWER_SEGMENTS, segs, SettingsCodec.POWER_SHOW, 1));
            eq(segs, PowerBar.litCells(both));
            eq(2 * segs, PowerBar.litCells(one));
            for (boolean vertical : new boolean[] {false, true}) {
                for (double share : new double[] {0, 0.3, 0.5, 1}) {
                    int lit = PowerBar.lit(share, 2 * segs);
                    int seen = 0;
                    for (int i = 0; i < 2 * segs; i++) {
                        int fromStart = PowerBar.fromStart(vertical, 2 * segs, i);
                        int state = PowerBar.oneState(vertical, 2 * segs, i, lit, true);
                        eq(fromStart < lit ? PowerBar.CELL_ACCEL : PowerBar.CELL_OFF, state);
                        eq(fromStart < lit ? PowerBar.CELL_REGEN : PowerBar.CELL_OFF, PowerBar.oneState(vertical, 2 * segs, i, lit, false));
                        seen += state == PowerBar.CELL_ACCEL ? 1 : 0;
                    }
                    eq(lit, seen);
                    // the smooth cells fill from the start: the part of a cell grows from its start side
                    float[] cell = {10, 20, 30, 40};
                    float[] part = PowerBar.onePart(vertical, cell, 0.5);
                    if (vertical) {
                        near(40, part[3], 1e-4);
                        near(30, part[1], 1e-4);
                    } else {
                        near(10, part[0], 1e-4);
                        near(20, part[2], 1e-4);
                    }
                }
            }
        }
        // the draw sends one side to the one-side drawing and the bands through Show
        String draw = flat(code("PowerBarDraw"));
        check(draw.contains("PowerBar.bands(vertical,width,height,accel,regen,look.show)") && draw.contains("if(look.show!=PowerBar.SHOW_BOTH){oneSideCells(c,thick);return;}"), "the bar's draw takes Show");
    }

    private static final class EdgeRec implements PowerEdge.Sink {
        final List<float[]> rects = new ArrayList<>();
        final List<Integer> colours = new ArrayList<>();

        @Override
        public void rect(float left, float top, float right, float bottom, int colour) {
            rects.add(new float[] {left, top, right, bottom});
            colours.add(colour);
        }

        @Override
        public void glow(float left, float right, float edgeY, float depth, boolean down, int colour, float alpha) {
            rects.add(new float[] {left, edgeY, right, edgeY});
            colours.add(colour);
        }

        /** The extent (smallest left, largest right) of the marks of this colour (alpha ignored): null when none. */
        float[] extent(int colour) {
            float[] out = null;
            for (int i = 0; i < rects.size(); i++) {
                if (rgb(colours.get(i)) == rgb(colour) && rects.get(i)[2] > rects.get(i)[0]) {
                    out = out == null ? new float[] {rects.get(i)[0], rects.get(i)[2]} : new float[] {Math.min(out[0], rects.get(i)[0]), Math.max(out[1], rects.get(i)[2])};
                }
            }
            return out;
        }
    }

    static void showEdges() {
        int[] area = HudLayout.fullArea();
        int ac = Theme.POWER_COLOURS[0];
        int rc = Theme.POWER_COLOURS[1];
        for (int id = 2; id <= 6; id++) {
            for (int show : new int[] {PowerBar.SHOW_ACCEL, PowerBar.SHOW_REGEN}) {
                for (double share : new double[] {0.3, 0.5, 1}) {
                    PowerBar.Look l = look(id, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_SHOW, show, SettingsCodec.POWER_ACCEL_COLOUR, 0, SettingsCodec.POWER_REGEN_COLOUR, 1, SettingsCodec.POWER_TRACK, 0);
                    EdgeRec rec = new EdgeRec();
                    // the shown side at the share and the other at full: only the shown side may be drawn
                    PowerEdge.draw(rec, l, area, new int[0][], new int[2], show == PowerBar.SHOW_ACCEL ? share : 1, show == PowerBar.SHOW_REGEN ? share : 1);
                    int shown = show == PowerBar.SHOW_ACCEL ? ac : rc;
                    int other = show == PowerBar.SHOW_ACCEL ? rc : ac;
                    check(rec.extent(other) == null, "the other side is drawn in look " + id + " show " + show);
                    float[] e = rec.extent(shown);
                    check(e != null, "nothing of the shown side in look " + id + " show " + show);
                    boolean[] tops = PowerEdge.tops(l);
                    float[] band = PowerEdge.band(area, tops[PowerEdge.firstSide(l)], l.edgeThick, l.edgeLen, l.edgePos, 0);
                    near(band[0], e[0], id == PowerBar.LOOK_EDGE_LED ? band[2] - band[0] : 1e-3);
                    if (id != PowerBar.LOOK_EDGE_BRIGHT && id != PowerBar.LOOK_EDGE_LED) {
                        near(band[0] + share * (band[2] - band[0]), e[1], 1e-2);
                    }
                    if (id == PowerBar.LOOK_EDGE_LED) {
                        check(e[0] < band[0] + (band[2] - band[0]) / (2 * l.segs) + 1, "the first cell is at the start " + e[0] + " " + band[0]);
                        check(e[1] <= band[0] + (band[2] - band[0]) * (Math.round(share * 2 * l.segs) + 1) / (2 * l.segs), "the lit cells run from the start, not past the share");
                    }
                    if (id == PowerBar.LOOK_EDGE_TWO) {
                        eq(1, PowerEdge.sides(l));
                        eq(show == PowerBar.SHOW_REGEN ? 1 : 0, PowerEdge.firstSide(l));
                        eq(1, PowerEdge.zones(l, area, new int[2]).size());
                    }
                }
            }
            // Both is what it was: two sides from the centre
            PowerBar.Look both = look(id, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_ACCEL_COLOUR, 0, SettingsCodec.POWER_REGEN_COLOUR, 1, SettingsCodec.POWER_TRACK, 0);
            EdgeRec rec = new EdgeRec();
            PowerEdge.draw(rec, both, area, new int[0][], new int[2], 0.5, 0.5);
            check(rec.extent(ac) != null && (id == PowerBar.LOOK_EDGE_BRIGHT || rec.extent(rc) != null), "Both draws both sides in look " + id);
            eq(id == PowerBar.LOOK_EDGE_TWO ? 2 : 1, PowerEdge.sides(both));
        }
    }

    /** The meters whose fill is one arc of their own geometry: the slots 2 and 3 are the scale's start and end angles. */
    private static float[] arcGeometry(int id) {
        if (id == PowerBar.LOOK_DIAL) {
            return Theme.POWER_M_DIAL;
        }
        if (id == PowerBar.LOOK_HALF) {
            return Theme.POWER_M_HALF;
        }
        if (id == Theme.POWER_LOOK_MINIMAL) {
            return Theme.POWER_M_MINIMAL;
        }
        if (id == Theme.POWER_LOOK_DIGITAL) {
            return Theme.POWER_M_DIGITAL;
        }
        if (id == Theme.POWER_LOOK_ECO) {
            return Theme.POWER_M_ECO;
        }
        return null;
    }

    private static PowerMeter.Op opaqueArc(List<PowerMeter.Op> plan, int colour) {
        PowerMeter.Op best = null;
        for (PowerMeter.Op o : plan) {
            if (o.kind == PowerMeter.ARC && opaque(o.colour) && rgb(o.colour) == rgb(colour) && !o.round && o.stroke > 0 && (best == null || o.stroke > best.stroke)) {
                best = o;
            }
        }
        return best;
    }

    static void showMeters() {
        int ac = Theme.POWER_COLOURS[0];
        int rc = Theme.POWER_COLOURS[1];
        for (int id = PowerBar.LOOK_SWEEP; id <= LAST; id++) {
            if (id >= 2 && id < FIRST) {
                continue;
            }
            PowerBar.Look accel = look(id, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_SHOW, 1, SettingsCodec.POWER_ACCEL_COLOUR, 0, SettingsCodec.POWER_REGEN_COLOUR, 1);
            PowerBar.Look regen = look(id, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_SHOW, 2, SettingsCodec.POWER_ACCEL_COLOUR, 0, SettingsCodec.POWER_REGEN_COLOUR, 1);
            boolean soft = id == Theme.POWER_LOOK_GLOWRING || id == Theme.POWER_LOOK_BLADE || id == Theme.POWER_LOOK_CHEVRON;
            for (int want : new int[] {Theme.POWER_METER_HUD_MIN, 240, Theme.POWER_METER_SIZE_MAX}) {
                int[] box = PowerBar.meterBox(id, want, Integer.MAX_VALUE, Integer.MAX_VALUE);
                for (boolean night : new boolean[] {false, true}) {
                    for (double share : new double[] {0, 0.02, 0.3, 0.6, 1}) {
                        // the shown side moves, the other is at full and must not be drawn
                        List<PowerMeter.Op> pa = PowerMeter.plan(accel, box[0], box[1], night, share, 1, share, 1f, 0);
                        List<PowerMeter.Op> pr = PowerMeter.plan(regen, box[0], box[1], night, 1, share, share, 1f, 0);
                        checkPlan(pa, box[0], box[1], "show accel look " + id);
                        checkPlan(pr, box[0], box[1], "show regen look " + id);
                        check(!hasFill(pa, rc, id == Theme.POWER_LOOK_GLOWRING), "the regeneration is drawn with Acceleration only in look " + id);
                        check(!hasFill(pr, ac, id == Theme.POWER_LOOK_GLOWRING), "the acceleration is drawn with Regeneration only in look " + id);
                        if (share >= 0.3) {
                            check(hasFill(pa, ac, soft), "the acceleration is not drawn in look " + id);
                            check(hasFill(pr, rc, soft), "the regeneration is not drawn in look " + id);
                        }
                        if (FIGURE.contains(id) && want >= 240) {
                            eq(Long.toString(Math.round(share * 100)), figureOf(pa));
                            eq(Long.toString(Math.round(share * 100)), figureOf(pr));
                        }
                    }
                }
                // the fill starts at the start of the scale and covers the whole of it at full
                float[] geo = arcGeometry(id);
                PowerMeter.Op full = opaqueArc(PowerMeter.plan(accel, box[0], box[1], true, 0.5, 0, 0, 1f, 0), ac);
                if (geo != null && full != null) {
                    near(geo[2], full.b, 1e-3);
                    near((geo[3] - geo[2]) * 0.5, full.c, 1e-3);
                    PowerMeter.Op back = opaqueArc(PowerMeter.plan(regen, box[0], box[1], true, 0, 0.5, 0, 1f, 0), rc);
                    check(back != null, "no regeneration fill in look " + id);
                    near(geo[2], back.b, 1e-3);
                    near((geo[3] - geo[2]) * 0.5, back.c, 1e-3);
                    // both sides is from the middle, as it was
                    PowerMeter.Op mid = opaqueArc(PowerMeter.plan(look(id, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_ACCEL_COLOUR, 0), box[0], box[1], true, 0.5, 0, 0, 1f, 0), ac);
                    near((geo[2] + geo[3]) / 2, mid.b, 1e-3);
                }
                if (id == PowerBar.LOOK_SWEEP) {
                    PowerMeter.Op sa = opaqueArc(PowerMeter.plan(accel, box[0], box[1], true, 0.5, 0, 0, 1f, 0), ac);
                    PowerMeter.Op sr = opaqueArc(PowerMeter.plan(regen, box[0], box[1], true, 0, 0.5, 0, 1f, 0), rc);
                    near(PowerMeter.angle(0), sa.b, 1e-3);
                    near(Theme.POWER_METER_SWEEP * 0.5, sa.c, 1e-3);
                    near(PowerMeter.angle(0), sr.b, 1e-3);
                    near(Theme.POWER_METER_SWEEP * 0.5, sr.c, 1e-3);
                    check(opaqueArc(PowerMeter.plan(regen, box[0], box[1], true, 0, 0, 0, 1f, 0), Theme.POWER_METER_RED[1]) == null, "the red zone is drawn with Regeneration only");
                    for (PowerMeter.Op o : PowerMeter.plan(regen, box[0], box[1], true, 0, 0.5, 0.5, 1f, 0)) {
                        check(o.kind != PowerMeter.FLAG, "the peak flag is drawn with Regeneration only");
                    }
                }
            }
        }
        // the ruler and the vertical bar: the fill's own rectangle starts at the start of the bar and covers the share of its length
        for (int id : new int[] {Theme.POWER_LOOK_RULER, Theme.POWER_LOOK_VERTICAL}) {
            boolean ruler = id == Theme.POWER_LOOK_RULER;
            float[] board = PowerBar.board(id);
            int[] box = PowerBar.meterBox(id, 480, Integer.MAX_VALUE, Integer.MAX_VALUE);
            float s = Math.min(box[0] / board[0], box[1] / board[1]);
            float ox = (box[0] - board[0] * s) / 2;
            float oy = (box[1] - board[1] * s) / 2;
            float[] g = ruler ? Theme.POWER_M_RULER : Theme.POWER_M_VERTICAL;
            for (int show : new int[] {1, 2}) {
                PowerBar.Look l = look(id, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_SHOW, show, SettingsCodec.POWER_ACCEL_COLOUR, 0, SettingsCodec.POWER_REGEN_COLOUR, 1);
                int colour = show == 1 ? ac : rc;
                List<PowerMeter.Op> plan = PowerMeter.plan(l, box[0], box[1], true, show == 1 ? 0.5 : 0, show == 2 ? 0.5 : 0, 0, 1f, 0);
                PowerMeter.Op fill = null;
                for (PowerMeter.Op o : plan) {
                    if (o.kind == PowerMeter.RECT && o.stroke == 0 && opaque(o.colour) && rgb(o.colour) == rgb(colour)) {
                        fill = o;
                    }
                }
                check(fill != null, "no fill in look " + id);
                if (ruler) {
                    near(ox + g[0] * s, fill.x, 0.01);
                    near(ox + (g[0] + g[1] * 0.5) * s, fill.a, 0.01);
                } else {
                    near(oy + g[3] * s, fill.b, 0.01);
                    near(oy + (g[3] - (g[3] - g[2]) * 0.5) * s, fill.y, 0.01);
                }
            }
        }
    }

    /* ------------------------------------------------------------------ M9b */

    static void m9b() throws Exception {
        // the labels of the other side: not a text op of it in any meter with one side shown (text ops are read, not only marks)
        Set<String> chargeWords = new HashSet<>(Arrays.asList("CHG", "CHARGE", "REGEN"));
        Set<String> powerWords = new HashSet<>(Arrays.asList("PWR", "POWER"));
        for (int id = PowerBar.LOOK_SWEEP; id <= LAST; id++) {
            if (id >= 2 && id < FIRST) {
                continue;
            }
            for (int want : new int[] {240, Theme.POWER_METER_SIZE_MAX}) {
                int[] box = PowerBar.meterBox(id, want, Integer.MAX_VALUE, Integer.MAX_VALUE);
                for (double share : new double[] {0, 0.3, 0.6, 1}) {
                    PowerBar.Look accel = look(id, SettingsCodec.POWER_SHOW, 1);
                    PowerBar.Look regen = look(id, SettingsCodec.POWER_SHOW, 2);
                    for (PowerMeter.Op o : PowerMeter.plan(accel, box[0], box[1], true, share, 1, share, 1f, 0)) {
                        check(o.kind != PowerMeter.TEXT || !chargeWords.contains(o.text), "Acceleration only draws " + o.text + " in look " + id);
                    }
                    for (PowerMeter.Op o : PowerMeter.plan(regen, box[0], box[1], true, 1, share, share, 1f, 0)) {
                        check(o.kind != PowerMeter.TEXT || !powerWords.contains(o.text), "Regen only draws " + o.text + " in look " + id);
                    }
                }
            }
            // and the zone name of the zoned sweep is charge-side only when charging; Both still draws both labels where it did
        }
        boolean both = false;
        for (PowerMeter.Op o : plan(look(Theme.POWER_LOOK_VERTICAL), 480, 336, true, 0.5, 0, 1, 0)) {
            both |= o.kind == PowerMeter.TEXT && o.text.equals("CHG");
        }
        check(both, "Both still draws CHG on the vertical bar");

        // the zoned sweep ignores End colour everywhere, its rise glow too
        for (double[] s : SHARES) {
            PowerBar.Look off = look(Theme.POWER_LOOK_ZONED, SettingsCodec.POWER_RISE_GLOW, true);
            PowerBar.Look on = look(Theme.POWER_LOOK_ZONED, SettingsCodec.POWER_RISE_GLOW, true, SettingsCodec.POWER_END_ACCEL, 4, SettingsCodec.POWER_END_REGEN, 5);
            for (double rise : new double[] {0.3, 1}) {
                check(samePlan(plan(off, 480, 336, true, s[0], s[1], 1, rise), plan(on, 480, 336, true, s[0], s[1], 1, rise)), "End colour changed the zoned sweep at " + Arrays.toString(s) + " rise " + rise);
            }
        }

        // End colour never changes a shape: the shaded fill is the same rounded shape in clipped parts that cover its whole length
        int ac = Theme.POWER_COLOURS[0];
        for (int id : new int[] {Theme.POWER_LOOK_BLADE, Theme.POWER_LOOK_VERTICAL, Theme.POWER_LOOK_RULER, Theme.POWER_LOOK_DIGITAL}) {
            for (int show : new int[] {0, 1}) {
                PowerBar.Look plain = look(id, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_SHOW, show, SettingsCodec.POWER_ACCEL_COLOUR, 0);
                PowerBar.Look shaded = look(id, SettingsCodec.POWER_SHOW, show, SettingsCodec.POWER_ACCEL_COLOUR, 0, SettingsCodec.POWER_END_ACCEL, 2);
                int[] box = PowerBar.meterBox(id, 480, Integer.MAX_VALUE, Integer.MAX_VALUE);
                PowerMeter.Op shape = null;
                for (PowerMeter.Op o : plan(plain, box[0], box[1], true, 0.7, 0, 1, 0)) {
                    if (o.kind == PowerMeter.RECT && o.stroke == 0 && (rgb(o.colour) == rgb(ac))) {
                        shape = o;
                    }
                }
                check(shape != null && shape.c > 0, "the plain fill is a rounded shape in look " + id);
                int pieces = 0;
                boolean vert = false;
                float from = Float.MAX_VALUE;
                float to = -Float.MAX_VALUE;
                for (PowerMeter.Op o : plan(shaded, box[0], box[1], true, 0.7, 0, 1, 0)) {
                    if (o.kind == PowerMeter.CLIPPED) {
                        pieces++;
                        vert = o.round;
                        check(Math.abs(shape.c - o.c) < 1e-3, "shape " + id + " show " + show + " c " + shape.c + " " + o.c);
                        check(Math.abs(shape.x - o.x) < 1e-3, "shape " + id + " show " + show + " x " + shape.x + " " + o.x);
                        check(Math.abs(shape.y - o.y) < 1e-3, "shape " + id + " show " + show + " y " + shape.y + " " + o.y);
                        check(Math.abs(shape.a - o.a) < 1e-3, "shape " + id + " show " + show + " a " + shape.a + " " + o.a);
                        check(Math.abs(shape.b - o.b) < 1e-3, "shape " + id + " show " + show + " b " + shape.b + " " + o.b);
                        from = Math.min(from, o.d);
                        to = Math.max(to, o.stroke);
                    }
                    check(!(o.kind == PowerMeter.RECT && o.stroke == 0 && rgb(o.colour) == rgb(ac) && opaque(o.colour)), "a square piece of the fill in look " + id);
                }
                check(pieces > 2, "the shaded fill is pieces in look " + id);
                float lo = vert ? shape.y : shape.x;
                float hi = vert ? shape.b : shape.a;
                // the parts run over the whole shape's length (the blade's flat is its own rect, hence the shape's own extent)
                near(lo, from, 0.01);
                near(hi, to, 0.5);
            }
        }

        // the rows: Glow while rising and End colour apply to meters only; the zoned sweep keeps its colours
        for (int id = 0; id < Theme.POWER_LOOK_NAMES.length; id++) {
            // the screen draws the same look where it can (D30), so the rows follow that look in both places
            PowerBar.Look l = look(id, SettingsCodec.POWER_SCREEN_LOOK, PowerBar.screenLookOk(id) ? id : PowerBar.LOOK_BAR);
            check(PowerBar.meterOptionsFree(l) == (l.hudMeter()), "the glow rows follow the look " + id);
            check(Applies.powerRow(Applies.Power.RISE_GLOW, l) == l.hudMeter() && Applies.powerRow(Applies.Power.RISE_NOTE, l) == !l.hudMeter() && Applies.powerRow(Applies.Power.RISE_STRENGTH, l) == (l.hudMeter() && l.riseGlow),
                    "the rise rules follow the look " + id);
            check(Applies.powerRow(Applies.Power.COLOUR_MODE, l) == PowerBar.colourFree(l) && Applies.powerRow(Applies.Power.COLOUR_ZONED_NOTE, l) == !PowerBar.colourFree(l)
                    && Applies.powerRow(Applies.Power.COLOUR_FULL_ROWS, l) == (PowerBar.colourFree(l) && l.levelColour) && Applies.powerRow(Applies.Power.SPLIT_CUT, l) == (id == Theme.POWER_LOOK_SPLIT),
                    "the colour and cut rules follow the look " + id);
            check(PowerBar.colourFree(l) == !(l.hudMeter() && (id == Theme.POWER_LOOK_ZONED || id == Theme.POWER_LOOK_SHIFT || id == Theme.POWER_LOOK_ECO)), "the Colour rows follow the look " + id);
        }
        check(!PowerBar.meterOptionsFree(look(PowerBar.LOOK_BAR)) && !PowerBar.meterOptionsFree(look(2)) && PowerBar.meterOptionsFree(look(PowerBar.LOOK_DIAL)), "bar and edge looks are not free");
        String act = flat(code("SettingsActivity"));
        check(act.contains("powerRule(Applies.Power.RISE_GLOW)") && act.contains("powerRule(Applies.Power.RISE_STRENGTH)") && act.contains("widgets.note(Theme.POWER_METER_ONLY_NOTE),powerRule(Applies.Power.RISE_NOTE)"), "the page hides the rows with a note");
        eq("Glow while rising applies to analog meters only", Theme.POWER_METER_ONLY_NOTE);

        // frames stop as soon as no glow can be drawn: Regen only, a bar, an option off
        PowerBar.Look regenLook = look(PowerBar.LOOK_DIAL, SettingsCodec.POWER_SHOW, 2, SettingsCodec.POWER_RISE_GLOW, true);
        PowerBar.Look bothLook = look(PowerBar.LOOK_DIAL, SettingsCodec.POWER_RISE_GLOW, true);
        check(!PowerBar.riseWanted(true, regenLook) && PowerBar.riseWanted(true, bothLook) && !PowerBar.riseWanted(false, bothLook)
                && !PowerBar.riseWanted(true, look(PowerBar.LOOK_DIAL)) && PowerBar.riseWanted(true, look(PowerBar.LOOK_DIAL, SettingsCodec.POWER_SHOW, 1, SettingsCodec.POWER_RISE_GLOW, true)), "riseWanted");
        for (boolean regenOnly : new boolean[] {true, false}) {
            Clock c = new Clock();
            Loop loop = new Loop();
            PowerGlide glide = new PowerGlide(c, loop);
            glide.riseOn(PowerBar.riseWanted(true, regenOnly ? regenLook : bothLook));
            glide.to(0, 0);
            c.t += 100;
            glide.to(0.9, 0);
            c.t += 100;
            glide.frame();
            if (regenOnly) {
                // the glide's own frames run for the 240 ms glide; the glow adds none of its own
                c.t += 100;
                glide.frame();
                c.t += Theme.POWER_GLIDE_MS;
                glide.frame();
                check(!loop.on && glide.rise() == 0, "frames run on with Regen only after the glide");
            } else {
                c.t += Theme.POWER_GLIDE_MS;
                glide.frame();
                check(loop.on, "the glow keeps the frames while it shows");
            }
        }

        // a slow rise glows: 0.03 over ten frames and 0.021 over eighteen
        for (int frames : new int[] {10, 18}) {
            Clock c = new Clock();
            PowerRise rise = new PowerRise(c);
            rise.update(0.1);
            double step = (frames == 10 ? 0.03 : 0.021) / frames; // 18 frames of 16 ms are 288 ms, inside the 300 ms window
            for (int i = 1; i <= frames; i++) {
                c.t += 16;
                rise.update(0.1 + step * i);
            }
            check(rise.showing(), "a slow rise of " + step * frames + " over " + frames + " frames does not glow");
        }
        // a rise under the least within the window does not, and a fall does not
        Clock c = new Clock();
        PowerRise rise = new PowerRise(c);
        rise.update(0.1);
        for (int i = 1; i <= 30; i++) {
            c.t += 16;
            rise.update(0.1 + 0.0005 * i);
        }
        check(!rise.showing(), "a rise of 0.015 glows");
        eq("0.02", Double.toString(Theme.POWER_RISE_MIN));
    }
}
