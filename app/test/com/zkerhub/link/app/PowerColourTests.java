package com.zkerhub.link.app;

import java.lang.reflect.Method;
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
 * Plain-JVM tests for colour by level and Stand out on the map (power-bar D12, D13, D26). The colour oracle is written here from the decision's numbers and not from
 * {@link PowerColour}: every look (the solid and segmented bar, the five edge looks, the twenty meters) is run at shares 0, 0.5, 0.9 and 1 for both sides and
 * each colour it draws must be one the oracle gives; the source is searched for any other colour source in the draw classes; the glow is run on a recording canvas against an oracle written from D26a. What the JVM cannot draw (the view, the window) is pinned in the source.
 */
public final class PowerColourTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    private static final double[] SHARES = {0, 0.5, 0.9, 1};
    /** The meters, the sweep before them: the Look ids of every analog meter. */
    private static final int FIRST_METER = PowerBar.LOOK_SWEEP;
    private static final int LAST_METER = Theme.POWER_LOOK_DRUM;

    public static void main(String[] args) throws Exception {
        runAll(java.nio.file.Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize());
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("D12 CL1: the colour function is Fixed or by level, the values written from the decision (amber at half, the colour at full, light to deep blue)", PowerColourTests::function);
        run("D12 CL2: every look (bar solid and segmented, five edge looks, twenty meters) draws only colours the function gives at shares 0, 0.5, 0.9, 1 on both sides", PowerColourTests::everyLook);
        run("D31a: the segmented arc's lit cells are the solid arc's colour at every level, inside a cell too", PowerColourTests::segmentedArc);
        run("D12 CL3: D25a: a segmented bar colours each lit cell as the solid bar colours that span (Fixed or by level), the gaps uncoloured", PowerColourTests::cells);
        run("D12 CL4: no draw class has a colour source of its own: one colourAt, zone colours in the zoned sweep alone", PowerColourTests::oneSource);
        run("D12a CL6: the zone meters (zoned sweep, shift, eco) keep their zone colours in both modes, through the one function", PowerColourTests::zones);
        run("D12 CL5: an old End colour on becomes Changes with level to that colour, once; a stored choice wins; the keys are in both Resets", PowerColourTests::migration);
        run("D26 G1: with the effect off every look replays exactly as before, in both modes and both colour modes; the plan is the same on or off", PowerColourTests::glowOff);
        run("D26 G4 G5 G7 G9 G10 G12 G15: every glow copy comes before the first part, three per part grown 3.5, 2, 1 dp, the outer two 1 dp lower, alpha ring x part; the outline sits between glow and part", PowerColourTests::glowReplay);
        run("D26 G5: the solid and segmented bar draw their glow first, grown by the steps", PowerColourTests::glowBar);
        run("D26b 3: every op has a part type; cut, glass and soft parts get no glow and no outline; the types are pinned", PowerColourTests::partTypes);
        run("D26b 4 G8: the pieces of a strip or stepped run share one glow, grown only at the ends of the whole shape", PowerColourTests::glowSeams);
        run("D26b 5 G10: a faded part has a faded glow", PowerColourTests::glowAlpha);
        run("D26d 1: a pieced shape's glow has the same alpha at a seam as mid-piece (no lap overlap), arcs, strips and stepped bars, every ring", PowerColourTests::glowSeamAlpha);
        run("D26c A1 A2: the label and sub-line, the Adjust switch under Stand out, the two rows under Adjust, each by its own rule", PowerColourTests::adjustRows);
        run("D26c A3: the glow strength scales every ring alpha, 0 draws none, 200 clamps at 1", PowerColourTests::glowStrength);
        run("D26c A4: the outline choice Off, Where needed, Always, on the meters and the bar", PowerColourTests::outlineChoice);
        run("D26c A5: the keys are in both Resets and the page, defaults 100 % and Where needed, values count only with Adjust on", PowerColourTests::adjustKeys);
        run("D26c A6 A7: a changed value redraws the open window; the HUD reads and draws none of it", PowerColourTests::adjustPlaces);
        run("D26e: an arc run's glow is one arc per ring over the whole run in its own caps; a round end's glow reaches no farther than stroke/2 + g from the end centre; one alpha along the run", PowerColourTests::roundRunGlow);
        run("D26d 2: the bar's band glow is clipped to the band grown by the step; its rings come in order, widest first", PowerColourTests::glowBarBand);
        run("D26d 2 G18: a set() that changes nothing asks for no redraw, counted on the real view; a change asks for one", PowerColourTests::viewRedraws);
        run("D26d 3: the brake depth source (regen blue to red) reaches a colour under 3:1 by day, which is outlined between its glow and itself", PowerColourTests::brakeOutline);
        run("D26d 5: a framed rectangle's glow and outline keep the square join", PowerColourTests::framedJoin);
        run("D26a G11: the outline goes on a fill or mark under 3:1 against the glow core, and the outline then reads, over the whole grid", PowerColourTests::outlineRule);
        run("D26a G13 G14: the ink is light in both modes; the text tone reads 4.5:1 over every tone, keeps its hue, is one tone for both modes", PowerColourTests::textTones);
        run("D26a G15: a text has a stroked glow before it and is drawn filled", PowerColourTests::textHalo);
        run("D26a G16 G17: outline answers are cached per colour and mode, sized from Theme, cleared on a colour change; no allocation in the glow", PowerColourTests::glowCache);
        run("D26a G18 G19: no redraw for a steady value, one for night or density; the plate clause is gone", PowerColourTests::glowRedraw);
        run("D26 G2 G3 G6 G20 G21 G26: the plate is gone, the signal looks keep the one radial gradient, no edge look on the screen view, nothing on the HUD, no banned call, default on", PowerColourTests::glowPlaces);
        run("D26b 1 G22 G23 G24: the window grows by the glow margin round an unmoved box, never smaller, nudge room is the box", PowerColourTests::glowWindow);
        run("D12b F1: Fixed mode draws every meter look exactly as f52c129 did (stored plans over every look, Show, colour pair, day and night, labels, glow, ten shares)", PowerColourTests::fixedIsF52c129);
        run("D12b F2: D25a: the LED edge cells are coloured as the solid edge at that level", PowerColourTests::ledCells);
        run("D12b F4: the outline is by part type: the same parts are marked whatever colour is chosen, White included", PowerColourTests::outlineByPart);
        run("D12c F5: the plain bar draws the same whatever look the HUD shows: no zone meter's zones on the screen bar", PowerColourTests::barIgnoresHud);
        run("D12d RC1: the Regeneration colour changes what every look draws on the regeneration side, in both modes and both sources", PowerColourTests::regenChoice);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " power colour cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   power colour " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL power colour " + name + ": " + t);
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

    private static String raw(String name) throws Exception {
        return new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + name + ".java")), StandardCharsets.UTF_8);
    }

    /** The source without strings and comments. */
    private static String code(String name) throws Exception {
        String src = raw(name);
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
        for (int i = s.indexOf(part); i >= 0; i = s.indexOf(part, i + part.length())) {
            n++;
        }
        return n;
    }

    private static int rgb(int colour) {
        return colour & 0xFFFFFF;
    }

    /* ------------------------------------------------------------------ the oracle */

    private static final int AMBER = 0xE0A100;
    private static final int[] PALETTE = {0x00C853, 0x2979FF, 0xE0A100, 0xE02A30, 0xFFFFFF};

    private static int lerp(int a, int b, double u) {
        return PowerColour.mixVivid(a, b, u) & 0xFFFFFF;
    }

    /** The colour the decision gives: Fixed is the chosen colour; by level the acceleration runs base, amber at half, full; the regeneration its chosen colour (to its colour at full while the brake depth is read); 32 steps. */
    private static int oracle(boolean accelSide, double share, int baseIndex, int fullIndex, int regenFull, boolean level) {
        return oracle(accelSide, share, baseIndex, fullIndex, regenFull, level, false);
    }

    private static int oracle(boolean accelSide, double share, int baseIndex, int fullIndex, int regenFull, boolean level, boolean brake) {
        if (!level) {
            return PALETTE[baseIndex];
        }
        double u = Math.round(Math.max(0, Math.min(1, share)) * 32) / 32.0;
        if (!accelSide) {
            return brake ? lerp(PALETTE[baseIndex], PALETTE[regenFull], u) : PALETTE[baseIndex];
        }
        double mid = Theme.POWER_LEVEL_MID;
        double high = Theme.POWER_LEVEL_HIGH;
        double hs = Theme.POWER_LEVEL_HIGH_SHARE;
        if (u <= mid) {
            return PowerColour.mixAccelLow(0xFF000000 | PALETTE[baseIndex], 0xFF000000 | AMBER, u / mid) & 0xFFFFFF;
        }
        double k = u <= high ? hs * (u - mid) / (high - mid) : hs + (1 - hs) * (u - high) / (1 - high);
        return lerp(AMBER, PALETTE[fullIndex], k);
    }

    /** Every colour either side's oracle can give for this look's settings, at the steps of 1/32. */
    private static Set<Integer> allowed(PowerBar.Look l, boolean accelSide) {
        Set<Integer> out = new HashSet<>();
        for (int i = 0; i <= 32; i++) {
            out.add(oracle(accelSide, i / 32.0, accelSide ? l.accelColour : l.regenColour, l.fullColour, l.fullRegen, l.levelColour, l.brake));
        }
        return out;
    }

    /* ------------------------------------------------------------------ CL1 */

    private static void function() {
        eq(1, Theme.POWER_FULL_REGEN_DEFAULT);
        eq(0.3125, Theme.POWER_LEVEL_MID);
        eq(0.75, Theme.POWER_LEVEL_HIGH);
        eq(32, Theme.POWER_LEVEL_STEPS);
        eq(3, Theme.POWER_FULL_COLOUR_DEFAULT);
        eq(Arrays.asList("Fixed", "Changes with level"), Arrays.asList(Theme.POWER_COLOUR_MODE_NAMES));
        for (int accel = 0; accel < PALETTE.length; accel++) {
            for (int regen = 0; regen < PALETTE.length; regen++) {
                for (int full = 0; full < PALETTE.length; full++) {
                    int regenFull = (full + 2) % PALETTE.length;
                    PowerBar.Look fixed = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_COLOUR_MODE, 0, SettingsCodec.POWER_ACCEL_COLOUR, accel, SettingsCodec.POWER_REGEN_COLOUR, regen, SettingsCodec.POWER_FULL_COLOUR, full,
                            SettingsCodec.POWER_FULL_REGEN, regenFull);
                    PowerBar.Look level = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_ACCEL_COLOUR, accel, SettingsCodec.POWER_REGEN_COLOUR, regen, SettingsCodec.POWER_FULL_COLOUR, full,
                            SettingsCodec.POWER_FULL_REGEN, regenFull, SettingsCodec.POWER_COLOUR_MODE, 1);
                    PowerBar.Look braking = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_ACCEL_COLOUR, accel, SettingsCodec.POWER_REGEN_COLOUR, regen, SettingsCodec.POWER_FULL_COLOUR, full,
                            SettingsCodec.POWER_FULL_REGEN, regenFull, SettingsCodec.POWER_COLOUR_MODE, 1, SettingsCodec.POWER_BRAKE, true);
                    for (int i = -2; i <= 34; i++) {
                        double share = i / 32.0;
                        // Fixed: the chosen colour at every level, opaque
                        eq(0xFF000000 | PALETTE[accel], PowerColour.colourAt(fixed, true, share));
                        eq(0xFF000000 | PALETTE[regen], PowerColour.colourAt(fixed, false, share));
                        eq(0xFF000000 | oracle(true, share, accel, full, regenFull, true), PowerColour.colourAt(level, true, share));
                        eq(0xFF000000 | oracle(false, share, regen, full, regenFull, true), PowerColour.colourAt(level, false, share));
                        eq(0xFF000000 | oracle(false, share, regen, full, regenFull, true, true), PowerColour.colourAt(braking, false, share));
                    }
                    eq(0xFF000000 | PALETTE[accel], PowerColour.colourAt(level, true, 0));
                    eq(0xFF000000 | AMBER, PowerColour.colourAt(level, true, Theme.POWER_LEVEL_MID));
                    eq(0xFF000000 | PALETTE[full], PowerColour.colourAt(level, true, 1));
                    eq(0xFF000000 | PALETTE[regen], PowerColour.colourAt(level, false, 1));
                    eq(0xFF000000 | PALETTE[regen], PowerColour.colourAt(braking, false, 0));
                    eq(0xFF000000 | PALETTE[regenFull], PowerColour.colourAt(braking, false, 1));
                }
            }
        }
        // Blue -> Amber -> Red acceleration never passes through green (where G > R and G > B)
        PowerBar.Look blueAccel = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_COLOUR_MODE, 1, SettingsCodec.POWER_ACCEL_COLOUR, 1, SettingsCodec.POWER_FULL_COLOUR, 3);
        for (int i = 0; i <= 32; i++) {
            int c = PowerColour.colourAt(blueAccel, true, i / 32.0);
            int r = (c >> 16) & 255;
            int g = (c >> 8) & 255;
            int b = c & 255;
            check(!(g > r && g > b), "blue-to-amber acceleration turned green at " + i + "/32: " + Integer.toHexString(c));
        }
        // the regeneration runs from the blue it defaults to, to the blue it defaults to at full, at every level, whatever the acceleration's colour at full: it never turns the acceleration's red
        PowerBar.Look red = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_COLOUR_MODE, 1, SettingsCodec.POWER_FULL_COLOUR, 3, SettingsCodec.POWER_BRAKE, true);
        for (int i = 0; i <= 32; i++) {
            int c = PowerColour.colourAt(red, false, i / 32.0);
            int blue = c & 255;
            int redChannel = (c >> 16) & 255;
            check(blue >= 0xD0 && redChannel <= 0x30, "the regeneration at " + i + "/32 is not blue: " + Integer.toHexString(c));
        }
        // the colour is cut into steps, so a glow's gradient is rebuilt a few times over a rise and never per frame
        PowerBar.Look level = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_COLOUR_MODE, 1);
        eq(PowerColour.colourAt(level, true, 0.5), PowerColour.colourAt(level, true, 0.5 + 0.4 / 32));
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i <= 1000; i++) {
            seen.add(PowerColour.colourAt(level, true, i / 1000.0));
        }
        check(seen.size() <= 33, "colours over a rise: " + seen.size());
        // a share out of range or not a number is cut, never a crash
        eq(PowerColour.colourAt(level, true, 0), PowerColour.colourAt(level, true, -3));
        eq(PowerColour.colourAt(level, true, 1), PowerColour.colourAt(level, true, 9));
    }

    /* ------------------------------------------------------------------ CL2 */

    /** The colours (rgb) of every colour-bearing op of a meter plan, text and tokens apart. */
    private static Set<Integer> planColours(List<PowerMeter.Op> plan, PowerBar.Look look) {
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

    private static void everyLook() throws Exception {
        int cases = 0;
        for (boolean level : new boolean[] {false, true}) {
            for (int accelIndex : new int[] {0, 4}) {
                for (int full : new int[] {1, 3}) {
                    Object[] kv = {SettingsCodec.POWER_COLOUR_MODE, level ? 1 : 0, SettingsCodec.POWER_ACCEL_COLOUR, accelIndex, SettingsCodec.POWER_REGEN_COLOUR, 1, SettingsCodec.POWER_FULL_COLOUR, full, SettingsCodec.POWER_FULL_REGEN, full == 1 ? 4 : 2};
                    for (int id = FIRST_METER; id <= LAST_METER; id++) {
                        if (id >= 2 && id < PowerBar.LOOK_DIAL) {
                            continue;
                        }
                        PowerBar.Look l = look(id, kv);
                        for (double s : SHARES) {
                            for (boolean accelSide : new boolean[] {true, false}) {
                                double a = accelSide ? s : 0;
                                double r = accelSide ? 0 : s;
                                List<PowerMeter.Op> plan = PowerMeter.plan(l, 480, 336, true, a, r, 0, 1f, 0);
                                if (PowerColour.zone(l) >= 0) {
                                    // the zone meters keep their zone colours in both modes: the colour setting changes nothing
                                    PowerBar.Look fixed = look(id, SettingsCodec.POWER_ACCEL_COLOUR, accelIndex, SettingsCodec.POWER_REGEN_COLOUR, 1);
                                    List<PowerMeter.Op> base = PowerMeter.plan(fixed, 480, 336, true, a, r, 0, 1f, 0);
                                    check(plan.size() == base.size(), "the zoned sweep changed with the colour at " + s);
                                    for (int i = 0; i < plan.size(); i++) {
                                        eq(base.get(i).colour, plan.get(i).colour);
                                    }
                                    continue;
                                }
                                Set<Integer> ok = allowed(l, accelSide);
                                for (int c : planColours(plan, l)) {
                                    check(ok.contains(c), "look " + id + " level " + level + " side " + (accelSide ? "accel" : "regen") + " share " + s + " draws " + Integer.toHexString(c));
                                }
                                cases++;
                            }
                        }
                    }
                    // the five edge looks, both sides, through the recorded fills and glows
                    for (int id : new int[] {PowerBar.LOOK_EDGE_FILL, PowerBar.LOOK_EDGE_BRIGHT, PowerBar.LOOK_EDGE_SPLIT, PowerBar.LOOK_EDGE_TWO, PowerBar.LOOK_EDGE_LED}) {
                        for (int fillMode : new int[] {PowerBar.STEP, PowerBar.SMOOTH}) {
                            PowerBar.Look l = look(id, kv);
                            PowerBar.Look lf = look(id, concat(kv, SettingsCodec.POWER_FILL, fillMode));
                            for (double s : SHARES) {
                                for (boolean accelSide : new boolean[] {true, false}) {
                                    final List<Integer> colours = new ArrayList<>();
                                    PowerEdge.draw(recorder(colours), lf, HudLayout.fullArea(), PowerEdge.obstacles(0), new int[2], accelSide ? s : 0, accelSide ? 0 : s);
                                    Set<Integer> ok = allowed(l, accelSide);
                                    Set<Integer> track = new HashSet<>(Arrays.asList(rgb(PowerBar.trackColour(l.track))));
                                    for (int c : colours) {
                                        check(ok.contains(rgb(c)) || track.contains(rgb(c)) || allowed(l, !accelSide).contains(rgb(c)) && s == 0, "edge look " + id + " level " + level + " share " + s + " draws " + Integer.toHexString(c));
                                    }
                                    cases++;
                                }
                            }
                        }
                    }
                    // the bar, solid and segmented, stepped and smooth, both directions
                    for (int style : new int[] {PowerBar.SOLID, PowerBar.SEGMENTED}) {
                        for (int fillMode : new int[] {PowerBar.STEP, PowerBar.SMOOTH}) {
                            for (boolean vertical : new boolean[] {false, true}) {
                                PowerBar.Look l = look(PowerBar.LOOK_BAR, concat(kv, SettingsCodec.POWER_STYLE, style, SettingsCodec.POWER_FILL, fillMode));
                                for (double s : SHARES) {
                                    for (boolean accelSide : new boolean[] {true, false}) {
                                        for (int colour : barColours(l, vertical, 400, 40, accelSide ? s : 0, accelSide ? 0 : s, false)) {
                                            boolean fine = allowed(l, accelSide).contains(rgb(colour)) || rgb(colour) == rgb(PowerBar.trackColour(l.track));
                                            check(fine, "bar style " + style + " fill " + fillMode + " vertical " + vertical + " level " + level + " share " + s + " draws " + Integer.toHexString(colour));
                                        }
                                        cases++;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        check(cases > 1500, "ran " + cases + " cases");
        System.out.println("everyLook: " + cases + " cases");
    }

    private static Object[] concat(Object[] a, Object... b) {
        Object[] out = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    private static PowerEdge.Sink recorder(final List<Integer> colours) {
        return new PowerEdge.Sink() {
            @Override
            public void rect(float left, float top, float right, float bottom, int colour) {
                colours.add(colour);
            }

            @Override
            public void glow(float left, float right, float edgeY, float depth, boolean down, int colour, float alpha) {
                colours.add(colour);
            }
        };
    }

    /* ------------------------------------------------------------------ the bar on a recording canvas */

    private static final Pattern RRECT = Pattern.compile("^rrect (\\S+) (\\S+) (-?\\d+)/(\\w+)/(\\S+)$");

    /** What the bar draws on a recording canvas: its calls. */
    private static List<String> barCalls(PowerBar.Look l, boolean vertical, float w, float h, double a, double r, boolean stand) throws Exception {
        PowerTests.Rec rec = new PowerTests.Rec();
        PowerTests.RecPaint paint = PowerTests.shell(PowerTests.RecPaint.class);
        paint.rec = rec;
        PowerTests.RecCanvas canvas = PowerTests.shell(PowerTests.RecCanvas.class);
        canvas.rec = rec;
        PowerBarDraw draw = PowerTests.shell(PowerBarDraw.class);
        PowerTests.put(draw, "paint", paint);
        PowerTests.put(draw, "rect", PowerTests.shell(PowerTests.RecRect.class));
        PowerTests.put(draw, "look", l);
        PowerTests.put(draw, "vertical", vertical);
        PowerTests.put(draw, "width", w);
        PowerTests.put(draw, "height", h);
        PowerTests.put(draw, "accel", a);
        PowerTests.put(draw, "regen", r);
        PowerTests.put(draw, "stand", stand);
        PowerTests.put(draw, "outlinePx", stand ? 3f : 0f);
        float thick = vertical ? w : h;
        boolean cells = PowerBar.cells(l.style, thick);
        Method m = cells ? PowerBarDraw.class.getDeclaredMethod("cells", android.graphics.Canvas.class, float.class)
                : PowerBarDraw.class.getDeclaredMethod("solid", android.graphics.Canvas.class, float.class);
        m.setAccessible(true);
        m.invoke(draw, canvas, cells ? thick : PowerBar.radius(thick, l.corner));
        return rec.calls;
    }

    /** The colours of the round rectangles a bar draws, in order (the outline's too when {@code stand}). */
    private static List<Integer> barColours(PowerBar.Look l, boolean vertical, float w, float h, double a, double r, boolean stand) throws Exception {
        List<Integer> out = new ArrayList<>();
        for (String call : barCalls(l, vertical, w, h, a, r, stand)) {
            if (call.startsWith("rrect")) {
                Matcher m = RRECT.matcher(call);
                check(m.matches(), call);
                out.add(Integer.parseInt(m.group(3)));
            }
        }
        return out;
    }

    /* ------------------------------------------------------------------ CL3 */

    private static void cells() throws Exception {
        // D25a C1, C2: every lit cell is the colour the solid bar draws at the same level (by level and Fixed, both sides, step and smooth, every show); the gaps are no fill
        for (int mode : new int[] {0, 1}) {
            for (int show : new int[] {PowerBar.SHOW_BOTH, PowerBar.SHOW_ACCEL, PowerBar.SHOW_REGEN}) {
                for (int fillMode : new int[] {PowerBar.STEP, PowerBar.SMOOTH}) {
                    for (boolean vertical : new boolean[] {false, true}) {
                        for (double s : new double[] {0.3, 0.5, 0.9, 1}) {
                            for (boolean accelSide : new boolean[] {true, false}) {
                                if (show == PowerBar.SHOW_ACCEL && !accelSide || show == PowerBar.SHOW_REGEN && accelSide) {
                                    continue;
                                }
                                PowerBar.Look seg = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STYLE, PowerBar.SEGMENTED, SettingsCodec.POWER_COLOUR_MODE, mode, SettingsCodec.POWER_SEGMENTS, 10,
                                        SettingsCodec.POWER_SHOW, show, SettingsCodec.POWER_FILL, fillMode, SettingsCodec.POWER_BRAKE, true, SettingsCodec.POWER_FULL_REGEN, 4);
                                PowerBar.Look solid = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_COLOUR_MODE, mode, SettingsCodec.POWER_SHOW, show, SettingsCodec.POWER_BRAKE, true, SettingsCodec.POWER_FULL_REGEN, 4);
                                float w = vertical ? 40 : 400;
                                float h = vertical ? 400 : 40;
                                Set<Integer> want = new HashSet<>();
                                for (int c : barColours(solid, vertical, w, h, accelSide ? s : 0, accelSide ? 0 : s, false)) {
                                    if (rgb(c) != rgb(PowerBar.trackColour(solid.track))) {
                                        want.add(rgb(c));
                                    }
                                }
                                Set<Integer> lit = new HashSet<>();
                                int litRects = 0;
                                for (int c : barColours(seg, vertical, w, h, accelSide ? s : 0, accelSide ? 0 : s, false)) {
                                    if (rgb(c) != rgb(PowerBar.trackColour(seg.track))) {
                                        lit.add(rgb(c));
                                        litRects++;
                                    }
                                }
                                check(!want.isEmpty(), "the solid bar draws a fill");
                                eq(want, lit);
                                // D31a: the lit cells are as many as the share rounds to (a whole cell each in Step)
                                if (fillMode == PowerBar.STEP) {
                                    eq(PowerBar.lit(s, PowerBar.litCells(seg)), litRects);
                                }
                            }
                        }
                    }
                }
            }
        }
        // C2: the cells leave gaps; a full segmented bar is not one rectangle
        PowerBar.Look seg = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STYLE, PowerBar.SEGMENTED, SettingsCodec.POWER_SEGMENTS, 10);
        int rects = 0;
        for (String call : barCalls(seg, false, 400, 40, 1, 0, false)) {
            if (call.startsWith("rrect")) {
                rects++;
            }
        }
        check(rects >= 2 * seg.segs, "cells are drawn apart, with gaps: " + rects);
        // D31a: no fill covers a gap, checked by extent: every lit cell's fill lies inside one cell, and the fills' total length is the lit cells' length
        for (boolean vertical : new boolean[] {false, true}) {
            for (double s : new double[] {0.5, 1}) {
                float w = vertical ? 40 : 400;
                float h = vertical ? 400 : 40;
                float span = vertical ? h : w;
                float gap = PowerBar.gap(vertical ? w : h, span / (2 * seg.segs));
                double filled = 0;
                int fills = 0;
                for (String call : barCalls(seg, vertical, w, h, s, 0, false)) {
                    Matcher m = Pattern.compile("^rrect (\\S+),(\\S+),(\\S+),(\\S+) \\S+ (-?\\d+)/\\S+/\\S+$").matcher(call);
                    if (!m.matches() || rgb(Integer.parseInt(m.group(5))) == rgb(PowerBar.trackColour(seg.track))) {
                        continue;
                    }
                    float from = Float.parseFloat(m.group(vertical ? 2 : 1));
                    float to = Float.parseFloat(m.group(vertical ? 4 : 3));
                    boolean inside = false;
                    for (int i = 0; i < 2 * seg.segs; i++) {
                        float[] c = PowerBar.cell(vertical, w, h, seg.segs, i, gap);
                        inside |= from >= c[vertical ? 1 : 0] - 1e-3f && to <= c[vertical ? 3 : 2] + 1e-3f;
                    }
                    check(inside, "a fill from " + from + " to " + to + " covers a gap");
                    filled += to - from;
                    fills++;
                }
                eq(PowerBar.lit(s, seg.segs), fills);
                check(Math.abs(fills * (span / (2 * seg.segs) - gap) - filled) <= seg.segs, "the fills' length is the lit cells' length: " + filled);
            }
        }
        // a solid bar is one colour, the whole share's
        PowerBar.Look solid = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_COLOUR_MODE, 1);
        for (double s : new double[] {0.3, 0.5, 0.9, 1}) {
            Set<Integer> got = new HashSet<>();
            for (int c : barColours(solid, false, 400, 40, s, 0, false)) {
                if (rgb(c) != rgb(PowerBar.trackColour(solid.track))) {
                    got.add(rgb(c));
                }
            }
            eq(new HashSet<>(Arrays.asList(oracle(true, s, solid.accelColour, solid.fullColour, solid.fullRegen, true))), got);
        }
    }

    /* ------------------------------------------------------------------ D25a on the segmented arc */

    private static void segmentedArc() {
        // D31a: a lit cell of the segmented arc is coloured as the solid arc is, along the scale and inside the cell; the trim is the only gap
        float[] g = Theme.POWER_M_SEGMENTED;
        int n = (int) g[6];
        double cell = (g[3] - g[2]) / n;
        int pieces = (int) Math.ceil((cell - 2 * g[7]) / Theme.POWER_M_END_STEP_DEG);
        check(pieces >= 2, "a cell is drawn in at least two pieces, so its colour can run");
        int checks = 0;
        for (int mode : new int[] {0, 1}) {
            for (int show : new int[] {PowerBar.SHOW_ACCEL, PowerBar.SHOW_REGEN}) {
                boolean accelSide = show == PowerBar.SHOW_ACCEL;
                PowerBar.Look l = look(PowerBar.LOOK_DIAL + 7, SettingsCodec.POWER_COLOUR_MODE, mode, SettingsCodec.POWER_SHOW, show, SettingsCodec.POWER_ACCEL_COLOUR, 1, SettingsCodec.POWER_REGEN_COLOUR, 2, SettingsCodec.POWER_BRAKE, true, SettingsCodec.POWER_FULL_REGEN, 4);
                for (double s : new double[] {0.1, 0.25, 0.4, 0.55, 0.7, 0.85, 1}) {
                    List<PowerMeter.Op> plan = PowerMeter.plan(l, 480, 336, true, accelSide ? s : 0, accelSide ? 0 : s, 0, 1f, 0);
                    Set<Integer> colours = new HashSet<>();
                    int lit = 0;
                    for (PowerMeter.Op o : plan) {
                        if (o.kind != PowerMeter.ARC || rgb(o.colour) == rgb(PowerBar.trackColour(l.track))) {
                            continue;
                        }
                        double at = (o.b - g[2]) / cell;
                        int i = (int) Math.floor(at + 1e-6);
                        int j = (int) Math.floor((at - i) * pieces + 1e-6);
                        double u = (i + (j + 0.5) / pieces) / n;
                        eq(rgb(PowerColour.colourAt(l, accelSide, u)), rgb(o.colour));
                        colours.add(rgb(o.colour));
                        lit++;
                        checks++;
                    }
                    check(lit >= pieces, "the lit cells are drawn at " + s);
                    if (mode == 1) {
                        check(s < 1 || colours.size() > n, "inside a cell the colour runs: " + colours.size() + " colours in " + n + " cells at " + s);
                    } else {
                        eq(1, colours.size());
                    }
                }
            }
        }
        check(checks > 100, "ran " + checks + " pieces");
    }

    /* ------------------------------------------------------------------ D12d */

    /** What a look draws on its regeneration side alone, at {@code s}: the colours of every part (rgb), the plan, the recorded fills or the bar's round rectangles. */
    private static Set<Integer> regenDrawn(PowerBar.Look l, int id, double s) throws Exception {
        Set<Integer> out = new HashSet<>();
        if (id >= FIRST_METER && id <= LAST_METER) {
            out.addAll(planColours(PowerMeter.plan(l, 480, 336, true, 0, s, 0, 1f, 0), l));
        } else if (id == PowerBar.LOOK_BAR) {
            for (boolean vertical : new boolean[] {false, true}) {
                for (int c : barColours(l, vertical, vertical ? 40 : 400, vertical ? 400 : 40, 0, s, false)) {
                    out.add(rgb(c));
                }
            }
        } else {
            List<Integer> colours = new ArrayList<>();
            PowerEdge.draw(recorder(colours), l, HudLayout.fullArea(), PowerEdge.obstacles(0), new int[2], 0, s);
            for (int c : colours) {
                out.add(rgb(c));
            }
        }
        return out;
    }

    private static void regenChoice() throws Exception {
        int cases = 0;
        List<Integer> ids = new ArrayList<>();
        for (int id = FIRST_METER; id <= LAST_METER; id++) {
            if (id < 2 || id >= PowerBar.LOOK_DIAL) {
                ids.add(id);
            }
        }
        ids.addAll(Arrays.asList(PowerBar.LOOK_BAR, PowerBar.LOOK_EDGE_FILL, PowerBar.LOOK_EDGE_BRIGHT, PowerBar.LOOK_EDGE_SPLIT, PowerBar.LOOK_EDGE_TWO, PowerBar.LOOK_EDGE_LED));
        for (int id : ids) {
            for (int mode = 0; mode < 2; mode++) {
                for (boolean brake : new boolean[] {false, true}) {
                    for (int show : new int[] {PowerBar.SHOW_BOTH, PowerBar.SHOW_REGEN}) {
                        for (int style : new int[] {PowerBar.SOLID, PowerBar.SEGMENTED}) {
                            // brake depth reads a band at less than full; on/off draws the band whole, and a share inside it as well
                            for (double s : brake ? new double[] {0.3, 0.6} : new double[] {0.5, 1}) {
                                Set<Integer> first = null;
                                for (int regen : new int[] {0, 2}) {
                                    String at = "look " + id + " mode " + mode + " brake " + brake + " show " + show + " style " + style + " share " + s + " regen " + regen;
                                    PowerBar.Look l = look(id, SettingsCodec.POWER_COLOUR_MODE, mode, SettingsCodec.POWER_BRAKE, brake, SettingsCodec.POWER_REGEN_COLOUR, regen,
                                            SettingsCodec.POWER_FULL_REGEN, 1, SettingsCodec.POWER_ACCEL_COLOUR, 1, SettingsCodec.POWER_STYLE, style, SettingsCodec.POWER_SHOW, show);
                                    Set<Integer> got = regenDrawn(l, id, s);
                                    check(!got.isEmpty(), at + " draws nothing for the regeneration");
                                    // regen on or off, and Fixed: the chosen colour is what is drawn
                                    check(brake && mode == 1 || got.contains(rgb(PALETTE[regen])), at + " does not draw the Regeneration colour");
                                    if (first == null) {
                                        first = got;
                                    } else {
                                        check(!first.equals(got), at + ": the Regeneration colour changed nothing drawn");
                                    }
                                }
                                cases++;
                            }
                        }
                    }
                }
            }
        }
        check(cases > 300, "ran " + cases + " cases");
        // on/off regen is the chosen colour in both modes, never the colour at full; the brake depth runs from the chosen colour to the colour at full
        for (int mode = 0; mode < 2; mode++) {
            PowerBar.Look onOff = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_COLOUR_MODE, mode, SettingsCodec.POWER_REGEN_COLOUR, 0, SettingsCodec.POWER_FULL_REGEN, 4);
            for (double s : new double[] {0, 0.5, 1}) {
                eq(0xFF000000 | PALETTE[0], PowerColour.colourAt(onOff, false, s));
            }
        }
        PowerBar.Look braking = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_COLOUR_MODE, 1, SettingsCodec.POWER_BRAKE, true, SettingsCodec.POWER_REGEN_COLOUR, 0, SettingsCodec.POWER_FULL_REGEN, 4);
        eq(0xFF000000 | PALETTE[0], PowerColour.colourAt(braking, false, 0));
        eq(0xFF000000 | PALETTE[4], PowerColour.colourAt(braking, false, 1));
    }

    /* ------------------------------------------------------------------ CL4 */

    private static void oneSource() throws Exception {
        String[] draws = {"PowerBarDraw", "PowerEdge", "PowerEdgeDraw", "PowerEdgeShaders", "PowerMeter", "PowerMeters", "PowerView", "HudView"};
        for (String name : draws) {
            String c = code(name);
            check(!c.contains("Theme.POWER_COLOURS") && !c.contains("POWER_REGEN_LOW") && !c.contains("POWER_REGEN_HIGH") && !c.contains("POWER_LEVEL_"), name + " has a colour source of its own");
            check(!c.contains("endAccel") && !c.contains("endRegen") && !c.contains("POWER_END_NAMES"), name + " still has the End colour");
        }
        // mix lives in PowerColour alone; nobody else blends a colour
        for (String name : new String[] {"PowerBarDraw", "PowerEdge", "PowerEdgeDraw", "PowerMeter", "PowerMeters"}) {
            check(!Pattern.compile("\\bmix\\(").matcher(code(name)).find(), name + " blends a colour itself");
        }
        // amber and the zone red are the one function's alone, zone meters included
        String meters = code("PowerMeters");
        check(!meters.contains("POWER_M_AMBER") && !meters.contains("POWER_METER_RED") && !Pattern.compile("[^a-zA-Z_]red[^a-zA-Z_]").matcher(meters).find(), "a meter draws amber or the zone red on its own");
        check(!code("PowerMeter").contains("POWER_M_AMBER") && !code("PowerEdge").contains("POWER_M_AMBER") && !code("PowerBarDraw").contains("POWER_M_AMBER"), "a draw class draws amber on its own");
        // every draw path asks the one function
        check(count(code("PowerBarDraw"), "PowerColour.barAt(") >= 4 && count(code("PowerMeters"), "PowerColour.colourAt(") >= 1 && count(code("PowerMeter"), "PowerColour.colourAt(") >= 3
                && count(code("PowerEdge"), "PowerColour.colourAt(") >= 3, "a draw path does not ask colourAt");
        check(flat(code("PowerBarDraw")).contains("PowerEdge.flatColours(look,accel,regen)"), "the edge glow's gradients are built from the same colours the fills use");
    }

    /* ------------------------------------------------------------------ CL6 */

    private static void zones() {
        int[] ids = {Theme.POWER_LOOK_ZONED, Theme.POWER_LOOK_SHIFT, Theme.POWER_LOOK_ECO};
        double[][] edges = {{0.6, 0.86, 0.6, 0.9}, {0.7, 0.9, 0.75, 0.9}, {0.4, 0.85, 0.4, 0.85}};
        for (int k = 0; k < ids.length; k++) {
            for (int mode = 0; mode < 2; mode++) {
                for (int show : new int[] {PowerBar.SHOW_BOTH, PowerBar.SHOW_ACCEL}) {
                    PowerBar.Look l = look(ids[k], SettingsCodec.POWER_COLOUR_MODE, mode, SettingsCodec.POWER_SHOW, show);
                    eq(k, PowerColour.zone(l));
                    // the screen draws the same zone meter (D30: a screen Look of its own), so neither place is free
                    eq(false, PowerBar.colourFree(look(ids[k], SettingsCodec.POWER_SCREEN_LOOK, ids[k], SettingsCodec.POWER_COLOUR_MODE, mode, SettingsCodec.POWER_SHOW, show)));
                    eq(true, PowerBar.colourFree(l));
                    double warn = edges[k][show == PowerBar.SHOW_BOTH ? 0 : 2];
                    double danger = edges[k][show == PowerBar.SHOW_BOTH ? 1 : 3];
                    for (int night = 0; night < 2; night++) {
                        int red = rgb(Theme.POWER_METER_RED[night]);
                        for (double s : new double[] {0, warn - 0.01, warn + 0.01, danger - 0.01, danger + 0.01, 1}) {
                            int want = s > danger ? red : s > warn ? AMBER : PALETTE[l.accelColour];
                            eq(0xFF000000 | want, PowerColour.colourAt(l, true, s, night == 1));
                        }
                    }
                    eq(0xFF000000 | PALETTE[l.regenColour], PowerColour.colourAt(l, false, 1, true));
                }
            }
        }
        // every other look is free
        for (int id = 0; id < Theme.POWER_LOOK_NAMES.length; id++) {
            boolean zone = id == Theme.POWER_LOOK_ZONED || id == Theme.POWER_LOOK_SHIFT || id == Theme.POWER_LOOK_ECO;
            eq(!zone, PowerBar.colourFree(look(id, SettingsCodec.POWER_SCREEN_LOOK, PowerBar.screenLookOk(id) ? id : PowerBar.LOOK_BAR)));
        }
        // the plans: a zoned sweep and a shift meter at full show the acceleration colour, amber and the zone red in both modes
        for (int id : new int[] {Theme.POWER_LOOK_ZONED, Theme.POWER_LOOK_SHIFT}) {
            for (int mode = 0; mode < 2; mode++) {
                PowerBar.Look l = look(id, SettingsCodec.POWER_COLOUR_MODE, mode);
                Set<Integer> got = new HashSet<>();
                for (PowerMeter.Op o : PowerMeter.plan(l, 480, 336, true, 1, 0, 0, 1f, 0)) {
                    if (o.kind != PowerMeter.TEXT) {
                        got.add(rgb(o.colour));
                    }
                }
                check(got.contains(PALETTE[l.accelColour]) && got.contains(AMBER) && got.contains(rgb(Theme.POWER_METER_RED[1])), "zone colours missing in look " + id + " mode " + mode);
            }
        }
        // the eco meter's zone word at full is the zone red, in both modes
        for (int mode = 0; mode < 2; mode++) {
            boolean red = false;
            for (PowerMeter.Op o : PowerMeter.plan(look(Theme.POWER_LOOK_ECO, SettingsCodec.POWER_COLOUR_MODE, mode), 480, 336, true, 1, 0, 0, 1f, 0)) {
                red |= o.kind == PowerMeter.TEXT && o.text.equals(Theme.POWER_M_MAX_WORD) && rgb(o.colour) == rgb(Theme.POWER_METER_RED[1]);
            }
            check(red, "the eco word is not the zone red, mode " + mode);
        }
        // the page note is shown for each zone meter
        check(Theme.POWER_END_ZONED_NOTE.contains("zone"), "the zone note");
    }

    /* ------------------------------------------------------------------ CL5 */

    private static void migration() {
        // no stored choice and no old End colour: Changes with level, red at full
        PowerBar.Look fresh = PowerBar.look(new HashMap<String, Object>());
        eq(true, fresh.levelColour);
        eq(3, fresh.fullColour);
        eq(Theme.POWER_FULL_REGEN_DEFAULT, fresh.fullRegen);
        // an old End colour (the colour index plus one) on: Changes with level, each side to its own old colour at full (D12a)
        for (int end = 1; end <= PALETTE.length; end++) {
            PowerBar.Look a = PowerBar.look(stored(SettingsCodec.POWER_END_ACCEL, end));
            eq(true, a.levelColour);
            eq(end - 1, a.fullColour);
            eq(Theme.POWER_FULL_REGEN_DEFAULT, a.fullRegen);
            PowerBar.Look r = PowerBar.look(stored(SettingsCodec.POWER_END_REGEN, end));
            eq(true, r.levelColour);
            eq(end - 1, r.fullRegen);
            eq(Theme.POWER_FULL_COLOUR_DEFAULT, r.fullColour);
        }
        eq(true, PowerBar.look(stored(SettingsCodec.POWER_END_ACCEL, 0, SettingsCodec.POWER_END_REGEN, 0)).levelColour);
        // both old colours land on their own sides
        PowerBar.Look pair = PowerBar.look(stored(SettingsCodec.POWER_END_ACCEL, 2, SettingsCodec.POWER_END_REGEN, 5));
        eq(1, pair.fullColour);
        eq(4, pair.fullRegen);
        // a stored choice wins over an old one: Fixed stays Fixed (Reset clears the old keys with it), and a stored colour at full wins
        eq(false, PowerBar.look(stored(SettingsCodec.POWER_END_ACCEL, 4, SettingsCodec.POWER_COLOUR_MODE, 0)).levelColour);
        PowerBar.Look both = PowerBar.look(stored(SettingsCodec.POWER_END_ACCEL, 4, SettingsCodec.POWER_COLOUR_MODE, 1, SettingsCodec.POWER_FULL_COLOUR, 1));
        eq(true, both.levelColour);
        eq(1, both.fullColour);
        eq(true, PowerBar.look(stored(SettingsCodec.POWER_COLOUR_MODE, 1)).levelColour);
        eq(3, PowerBar.look(stored(SettingsCodec.POWER_COLOUR_MODE, 1)).fullColour);
        // damaged values are the defaults
        eq(true, PowerBar.look(stored(SettingsCodec.POWER_COLOUR_MODE, 7)).levelColour);
        eq(3, PowerBar.look(stored(SettingsCodec.POWER_FULL_COLOUR, 99)).fullColour);
        eq(3, PowerBar.look(stored(SettingsCodec.POWER_FULL_COLOUR, "red")).fullColour);
        // the old keys stay in both Resets so a Reset ends the migration too, and the new ones join them
        Set<String> reset = new HashSet<>(Arrays.asList(SettingsCodec.RESET_KEYS));
        Set<String> section = PowerTests.powerSection();
        for (String k : new String[] {SettingsCodec.POWER_END_ACCEL, SettingsCodec.POWER_END_REGEN, SettingsCodec.POWER_COLOUR_MODE, SettingsCodec.POWER_FULL_COLOUR, SettingsCodec.POWER_FULL_REGEN, SettingsCodec.POWER_STAND}) {
            check(reset.contains(k) && section.contains(k) && Arrays.asList(SettingsCodec.POWER_KEYS).contains(k), k + " is in both Resets");
        }
        eq("pw_cmode", SettingsCodec.POWER_COLOUR_MODE);
        eq("pw_cfull", SettingsCodec.POWER_FULL_COLOUR);
        eq("pw_cfullr", SettingsCodec.POWER_FULL_REGEN);
        eq(3, PowerBar.look(stored(SettingsCodec.POWER_FULL_REGEN, 99)).fullColour);
        eq(Theme.POWER_FULL_REGEN_DEFAULT, PowerBar.look(stored(SettingsCodec.POWER_FULL_REGEN, 99)).fullRegen);
    }

    /* ------------------------------------------------------------------ SO3 */

    private static boolean samePlan(List<PowerMeter.Op> a, List<PowerMeter.Op> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            PowerMeter.Op x = a.get(i);
            PowerMeter.Op y = b.get(i);
            if (x.kind != y.kind || x.colour != y.colour || x.x != y.x || x.y != y.y || x.a != y.a || x.b != y.b || x.c != y.c || x.d != y.d || x.stroke != y.stroke || x.round != y.round
                    || (x.text == null ? y.text != null : !x.text.equals(y.text)) || x.align != y.align) {
                return false;
            }
        }
        return true;
    }

    private static List<String> replay(List<PowerMeter.Op> plan, boolean stand) throws Exception {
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
        draw.replay(canvas);
        return rec.calls;
    }

    /** Whether a replayed call is drawn in one of the outline colours (D13a: dark on a light fill, light on a dark one). */
    private static boolean isOutline(String call) {
        // the outline's own colour, its alpha scaled by the faded part's (the tape's strip, M10a); PowerTapeTests pins the scale exactly
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(-?\\d+)/[A-Za-z]+/").matcher(call);
        if (!m.find()) {
            return false;
        }
        int colour = Integer.parseInt(m.group(1));
        for (int outline : new int[] {Theme.POWER_STAND_OUTLINE, Theme.POWER_STAND_OUTLINE_LIGHT}) {
            if ((colour & Theme.POWER_ALPHA_KEEP) == (outline & Theme.POWER_ALPHA_KEEP) && (colour >>> Theme.POWER_ALPHA_SHIFT) > 0 && (colour >>> Theme.POWER_ALPHA_SHIFT) <= (outline >>> Theme.POWER_ALPHA_SHIFT)) {
                return true;
            }
        }
        return false;
    }

    private static void barIgnoresHud() throws Exception {
        int cases = 0;
        for (int hud = 0; hud < Theme.POWER_LOOK_NAMES.length; hud++) {
            for (int mode = 0; mode < 2; mode++) {
                for (int style : new int[] {PowerBar.SOLID, PowerBar.SEGMENTED}) {
                    for (int show : new int[] {PowerBar.SHOW_BOTH, PowerBar.SHOW_ACCEL, PowerBar.SHOW_REGEN}) {
                        Object[] kv = {SettingsCodec.POWER_COLOUR_MODE, mode, SettingsCodec.POWER_STYLE, style, SettingsCodec.POWER_SHOW, show, SettingsCodec.POWER_STAND, true};
                        PowerBar.Look screen = look(hud, kv);
                        PowerBar.Look plain = look(PowerBar.LOOK_BAR, kv);
                        for (int k = 0; k <= 20; k++) {
                            for (boolean vertical : new boolean[] {false, true}) {
                                double a = k / 20.0;
                                eq(barCalls(plain, vertical, vertical ? 40 : 400, vertical ? 400 : 40, a, 0, true), barCalls(screen, vertical, vertical ? 40 : 400, vertical ? 400 : 40, a, 0, true));
                                eq(barCalls(plain, vertical, vertical ? 40 : 400, vertical ? 400 : 40, 0, a, true), barCalls(screen, vertical, vertical ? 40 : 400, vertical ? 400 : 40, 0, a, true));
                                cases++;
                            }
                        }
                    }
                }
            }
        }
        check(cases > 3000, "ran " + cases + " cases");
        check(!code("PowerBarDraw").contains("PowerColour.colourAt"), "the bar asks the colour function with the HUD look's zones");
    }

    /* ------------------------------------------------------------------ D12b */

    private static void fixedIsF52c129() throws Exception {
        List<String> stored = Files.readAllLines(probeDir.resolve("test/f52c129-plans.txt"), StandardCharsets.UTF_8);
        List<String> now = PlanGrid.lines();
        check(stored.size() > 900, "the stored plans are missing: " + stored.size());
        eq(stored.size(), now.size());
        for (int i = 0; i < stored.size(); i++) {
            // The four looks of power-bar D14a R1 to R4 changed on purpose: PowerVisTests compares them with plans stored after the raise
            if (!now.get(i).matches("id(22|23|24|25) .*")) {
                eq(stored.get(i), now.get(i));
            }
        }
    }

    private static void ledCells() {
        // D25a: every lit LED cell is the colour the flat edge fill has at that level, whatever the cell's place
        for (boolean one : new boolean[] {false, true}) {
            for (int mode : new int[] {0, 1}) {
                for (double level : new double[] {0.3, 0.6, 1}) {
                    PowerBar.Look led = look(PowerBar.LOOK_EDGE_LED, SettingsCodec.POWER_COLOUR_MODE, mode, SettingsCodec.POWER_SEGMENTS, 10, SettingsCodec.POWER_FILL, PowerBar.STEP,
                            SettingsCodec.POWER_SHOW, one ? PowerBar.SHOW_ACCEL : PowerBar.SHOW_BOTH, SettingsCodec.POWER_TRACK, 0);
                    final List<Integer> colours = new ArrayList<>();
                    PowerEdge.draw(recorder(colours), led, HudLayout.fullArea(), PowerEdge.obstacles(0), new int[2], level, 0);
                    Set<Integer> got = new HashSet<>();
                    for (int c : colours) {
                        got.add(rgb(c));
                    }
                    check(!got.isEmpty(), "the LED strip draws");
                    eq(new HashSet<>(Arrays.asList(rgb(PowerEdge.flatColours(led, level, 0)[0]))), got);
                }
            }
        }
    }

    /* ------------------------------------------------------------------ D26 glow (power-bar D26a, D26b; refuter-36 rows G1-G26) */

    /** The glow's numbers as D26a gives them, written here and not read from Theme (the oracle). */
    private static final double[] GLOW_GROW = {3.5, 2, 1};
    private static final double[][] GLOW_ALPHA = {{0.18, 0.35, 0.70}, {0.15, 0.30, 0.60}};
    private static final double GLOW_DROP = 1;
    private static final int[][] GLOW_TONES = {{0xFFFFFF, 0xAFC6D9}, {0x141A20, 0x4A5562}};
    /** Every look the centre screen draws as a meter: the sweep and the twenty meters. */
    private static List<Integer> meterIds() {
        List<Integer> ids = new ArrayList<>();
        for (int id = FIRST_METER; id <= LAST_METER; id++) {
            if (id >= 2 && id < PowerBar.LOOK_DIAL) {
                continue;
            }
            ids.add(id);
        }
        return ids;
    }

    private static final double[][] SHARE_PAIRS = {{0, 0}, {0.6, 0}, {1, 0}, {0, 0.4}, {1, 1}};

    /** The replay of a plan on a recording canvas, with the glow on or off, in a mode and at a density. */
    static List<String> replayAt(List<PowerMeter.Op> plan, boolean stand, boolean night, float density) throws Exception {
        PowerTests.Rec rec = new PowerTests.Rec();
        lastRec = rec;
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
        PowerTests.put(draw, "look", look(PowerBar.LOOK_BAR).withPlace(Theme.ITEM_OPACITY_DEFAULT, opTest, PowerBar.LOOK_BAR));
        PowerTests.put(draw, "stand", stand);
        PowerTests.put(draw, "night", night);
        PowerTests.put(draw, "density", stand ? density : 0f);
        PowerTests.put(draw, "glowPct", stand ? glowTest : 0);
        PowerTests.put(draw, "outlineMode", stand ? outlineTest : 0);
        PowerTests.put(draw, "outlinePx", stand ? density : 0f);
        draw.replay(canvas);
        if (stand) {
            check(rec.join == android.graphics.Paint.Join.MITER, "the stroke join is not put back after the glow");
        } else {
            check(rec.join == null, "the glow's join was set with the effect off");
        }
        return rec.calls;
    }

    private static boolean sameCall(String want, String got) {
        Pattern num = Pattern.compile("-?\\d+(?:\\.\\d+)?(?:E-?\\d+)?");
        if (!num.matcher(want).replaceAll("#").equals(num.matcher(got).replaceAll("#"))) {
            return false;
        }
        Matcher a = num.matcher(want);
        Matcher b = num.matcher(got);
        while (a.find() && b.find()) {
            double x = Double.parseDouble(a.group());
            double y = Double.parseDouble(b.group());
            if (Math.abs(x - y) > 1e-3 + 1e-5 * Math.abs(x)) {
                return false;
            }
        }
        return true;
    }

    private static void sameCalls(List<String> want, List<String> got, String what) {
        eq(want.size(), got.size());
        for (int i = 0; i < want.size(); i++) {
            check(sameCall(want.get(i), got.get(i)), what + " call " + i + ": wanted <" + want.get(i) + "> got <" + got.get(i) + ">");
        }
    }

    /** The glow colour of copy {@code ring} under a part of this colour, from D26a's alphas. */
    private static int glowColour(int ring, boolean night, int part) {
        double own = (part >>> 24) / 255.0;
        return (int) Math.round(255 * Math.min(1, GLOW_ALPHA[night ? 1 : 0][ring] * glowTest / 100.0) * own) << 24;
    }

    private static boolean glowless(PowerMeter.Op o) {
        return o.part == PowerMeter.PART_CUT || o.part == PowerMeter.PART_GLASS || o.part == PowerMeter.PART_SOFT;
    }

    /** The other piece of op i's shape before it (step -1) or after it (1), or -1. */
    private static int peerOf(List<PowerMeter.Op> plan, int i, int step) {
        int group = plan.get(i).group;
        if (group == 0) {
            return -1;
        }
        for (int j = i + step; j >= 0 && j < plan.size(); j += step) {
            if (plan.get(j).group == group) {
                return j;
            }
        }
        return -1;
    }

    private static boolean joined(List<PowerMeter.Op> plan, int i, int step) {
        return peerOf(plan, i, step) >= 0;
    }

    /** The calls of the glow of one op, ring by ring, as D26a and D26b describe them (the oracle). */
    private static List<String> glowOracle(List<PowerMeter.Op> plan, int i, boolean night, double d) {
        PowerMeter.Op o = plan.get(i);
        List<String> out = new ArrayList<>();
        if (glowless(o)) {
            return out;
        }
        boolean before = joined(plan, i, -1);
        boolean after = joined(plan, i, 1);
        // the pieces of one arc are one arc to the glow: the first draws it over the whole run (D26e)
        int lastOfRun = i;
        if (o.kind == PowerMeter.ARC && o.group > 0) {
            if (before) {
                return out;
            }
            for (int j = peerOf(plan, i, 1); j >= 0; j = peerOf(plan, j, 1)) {
                lastOfRun = j;
            }
        }
        for (int ring = 0; ring < 3; ring++) {
            int colour = glowColour(ring, night, o.colour);
            if ((colour >>> 24) == 0) {
                continue;
            }
            double g = GLOW_GROW[ring] * d;
            double dy = ring < 2 ? GLOW_DROP * d : 0;
            switch (o.kind) {
                case PowerMeter.ARC: {
                    // one arc over the whole run in the run's own end caps: a round end is grown by its cap, a butt end by g (D26e)
                    double sweep = plan.get(lastOfRun).b + plan.get(lastOfRun).c - o.b;
                    double turn = o.round ? 0 : Math.toDegrees(g / o.a) * (sweep < 0 ? -1 : 1);
                    out.add("arc " + (o.x - o.a) + "," + (o.y - o.a + dy) + "," + (o.x + o.a) + "," + (o.y + o.a + dy) + " " + (o.b - Theme.POWER_METER_UP_DEG - turn) + " " + (sweep + turn + turn) + " false "
                            + colour + "/STROKE/" + (o.stroke + 2 * g) + "/" + (o.round ? "ROUND" : "BUTT"));
                    break;
                }
                case PowerMeter.LINE: {
                    double dx = o.a - o.x;
                    double dv = o.b - o.y;
                    double len = Math.sqrt(dx * dx + dv * dv);
                    double ux = o.round || len <= 0 ? 0 : g * dx / len;
                    double uy = o.round || len <= 0 ? 0 : g * dv / len;
                    out.add("line " + (o.x - ux) + "," + (o.y - uy + dy) + "," + (o.a + ux) + "," + (o.b + uy + dy) + " " + colour + "/STROKE/" + (o.stroke + 2 * g) + "/" + (o.round ? "ROUND" : "BUTT"));
                    break;
                }
                case PowerMeter.CIRCLE:
                    out.add("circle " + o.x + "," + (o.y + dy) + "," + (o.stroke > 0 ? o.a : o.a + g) + " " + colour + "/" + (o.stroke > 0 ? "STROKE/" + (o.stroke + 2 * g) : "FILL/0.0"));
                    break;
                case PowerMeter.CLIPPED: {
                    double lo = before ? 0 : g;
                    double far = after ? plan.get(peerOf(plan, i, 1)).d : o.stroke + g;
                    String clip = o.round ? "clip " + (o.x - g) + "," + (o.d - lo + dy) + "," + (o.a + g) + "," + (far + dy) : "clip " + (o.d - lo) + "," + (o.y - g + dy) + "," + far + "," + (o.b + g + dy);
                    out.add("save");
                    out.add(clip);
                    out.add("rrect " + (o.x - g) + "," + (o.y - g + dy) + "," + (o.a + g) + "," + (o.b + g + dy) + " " + (o.c + g) + "," + (o.c + g) + " " + colour + "/FILL/0.0");
                    out.add("restore");
                    break;
                }
                case PowerMeter.RECT: {
                    boolean framed = o.stroke > 0;
                    double pad = framed ? 0 : g;
                    out.add("rrect " + (o.x - pad) + "," + (o.y - pad + dy) + "," + (o.a + pad) + "," + (o.b + pad + dy) + " " + (o.c + pad) + "," + (o.c + pad) + " " + colour + "/"
                            + (framed ? "STROKE/" + (o.stroke + 2 * g) : "FILL/0.0"));
                    break;
                }
                case PowerMeter.FLAG:
                    out.add("path [m" + o.x + "," + (o.y + dy) + ", l" + o.a + "," + (o.b + dy) + ", l" + o.c + "," + (o.d + dy) + ", z] " + colour + "/FILL_AND_STROKE");
                    break;
                default: {
                    String al = o.align == PowerMeter.LEFT ? "LEFT" : o.align == PowerMeter.RIGHT ? "RIGHT" : "CENTER";
                    out.add("text " + o.text + " " + o.x + "," + (o.y + dy) + " " + colour + "/STROKE/" + o.a + "/" + al);
                    break;
                }
            }
        }
        return out;
    }

    private static double wcagY(int colour) {
        double sum = 0;
        double[] w = {0.2126, 0.7152, 0.0722};
        for (int i = 0; i < 3; i++) {
            double v = ((colour >> (16 - 8 * i)) & 255) / 255.0;
            sum += w[i] * (v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4));
        }
        return sum;
    }

    private static double ratio(int a, int b) {
        double x = wcagY(a);
        double y = wcagY(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    /** The reference map tone with the glow core over it, from D26a's alphas. */
    private static int coreOver(boolean night, int tone) {
        double clear = 1;
        for (double a : GLOW_ALPHA[night ? 1 : 0]) {
            clear *= 1 - a;
        }
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            out |= (int) Math.round(((GLOW_TONES[night ? 1 : 0][tone] >> shift) & 255) * clear) << shift;
        }
        return out;
    }

    /** Whether a colour is under 3:1 against the glow core over either tone of the mode (the oracle of the outline rule). */
    private static boolean needsOutline(int colour, boolean night) {
        for (int tone = 0; tone < 2; tone++) {
            if (ratio(colour, coreOver(night, tone)) < 3.0) {
                return true;
            }
        }
        return false;
    }

    private static boolean outlineCall(String call) {
        Matcher m = Pattern.compile("(-?\\d+)/[A-Z_]+(?:/|$)").matcher(call);
        if (!m.find()) {
            return false;
        }
        int colour = Integer.parseInt(m.group(1));
        for (int outline : new int[] {0xB3000000, 0xB3FFFFFF}) {
            if ((colour & 0xFFFFFF) == (outline & 0xFFFFFF) && (colour >>> 24) > 0 && (colour >>> 24) <= (outline >>> 24)) {
                return true;
            }
        }
        return false;
    }

    private static PowerMeter.Op toned(PowerMeter.Op o) {
        return o.kind == PowerMeter.TEXT ? new PowerMeter.Op(o.kind, PowerColour.textTone(o.colour), o.x, o.y, o.a, o.b, o.c, o.d, o.stroke, o.round, o.text, o.align) : o;
    }

    static List<PowerMeter.Op> planOf(int id, boolean night, boolean level, double[] s, boolean stand) {
        return planOf(id, night, level, s, stand, -1);
    }

    /** As above with colour choice {@code v} (0 to 4) for both sides and their colour at full; -1 is the defaults. */
    private static List<PowerMeter.Op> planOf(int id, boolean night, boolean level, double[] s, boolean stand, int v) {
        PowerBar.Look l = v < 0 ? look(id, SettingsCodec.POWER_STAND, stand, SettingsCodec.POWER_COLOUR_MODE, level ? 1 : 0)
                : look(id, SettingsCodec.POWER_STAND, stand, SettingsCodec.POWER_COLOUR_MODE, level ? 1 : 0, SettingsCodec.POWER_ACCEL_COLOUR, v, SettingsCodec.POWER_REGEN_COLOUR, (v + 1) % 5,
                        SettingsCodec.POWER_FULL_COLOUR, (v + 3) % 5, SettingsCodec.POWER_FULL_REGEN, (v + 2) % 5);
        return PowerMeter.plan(l, 480, 336, PowerInk.nightTokens(night, stand), s[0], s[1], 0.5, 1f, 1);
    }

    /** G1: the effect off is the plain replay, call for call, every look, both modes, both colour modes; the plan is the same on or off. */
    private static void glowOff() throws Exception {
        int cases = 0;
        for (int id : meterIds()) {
            for (boolean level : new boolean[] {false, true}) {
                for (boolean night : new boolean[] {false, true}) {
                    for (double[] s : SHARE_PAIRS) {
                        List<PowerMeter.Op> plan = planOf(id, night, level, s, false);
                        List<String> want = new ArrayList<>();
                        for (PowerMeter.Op o : plan) {
                            want.addAll(Arrays.asList(PowerTests.expected(o).split("\\|")));
                        }
                        eq(want, replayAt(plan, false, night, 2f));
                        cases++;
                    }
                }
            }
        }
        check(cases > 400, "ran " + cases);
        for (int id : meterIds()) {
            check(samePlan(planOf(id, true, true, SHARE_PAIRS[1], true), planOf(id, true, true, SHARE_PAIRS[1], false)), "the plan changed with the effect on, look " + id);
        }
    }

    /** G4 G5 G7 G9 G10 G12 G15: with the effect on, every glow copy comes first, then each part with its outline (only where needed) under it; the text takes its tone. */
    private static void glowReplay() throws Exception {
        int cases = 0;
        int[] glows = new int[1];
        int outlines = 0;
        for (int id : meterIds()) {
            for (boolean level : new boolean[] {false, true}) {
                for (boolean night : new boolean[] {false, true}) {
                    for (double[] s : SHARE_PAIRS) {
                        for (int v = -1; v < 5; v++) {
                            outlines += replayCase(planOf(id, night, level, s, true, v), night, "look " + id, glows);
                            cases++;
                        }
                    }
                }
            }
        }
        check(cases > 400 && glows[0] > 10000, "cases " + cases + " glow calls " + glows[0]);
        // No colour the app can give is under 3:1 today (the worst is the red by day at 3.15), so the outline is run on a plan of every kind of part in a colour that is (the
        // blue-to-red blend of D26a): each fill and mark of it is outlined by day, between its glow and itself
        int bad = 0xFF974A83;
        List<PowerMeter.Op> synth = new ArrayList<>();
        PowerMeter.Op[] ops = {
            new PowerMeter.Op(PowerMeter.ARC, bad, 100, 100, 50, 0, 90, 0, 8, false, null, 0),
            new PowerMeter.Op(PowerMeter.ARC, bad, 100, 100, 50, 90, 90, 0, 8, true, null, 0),
            new PowerMeter.Op(PowerMeter.LINE, bad, 10, 10, 60, 10, 0, 0, 4, false, null, 0),
            new PowerMeter.Op(PowerMeter.CIRCLE, bad, 30, 30, 5, 0, 0, 0, 0, false, null, 0),
            new PowerMeter.Op(PowerMeter.RECT, bad, 5, 5, 60, 20, 4, 0, 0, false, null, 0),
            new PowerMeter.Op(PowerMeter.CLIPPED, bad, 5, 5, 60, 90, 4, 10, 40, true, null, 0),
            new PowerMeter.Op(PowerMeter.FLAG, bad, 5, 5, 15, 5, 10, 15, 0, false, null, 0),
            new PowerMeter.Op(PowerMeter.TEXT, bad, 20, 40, 12, 0, 0, 0, 0, false, "100", PowerMeter.CENTRE)};
        for (int i = 0; i < ops.length; i++) {
            ops[i].part = i == 7 ? PowerMeter.PART_TEXT : i % 2 == 0 ? PowerMeter.PART_FILL : PowerMeter.PART_MARK;
            synth.add(ops[i]);
        }
        PowerMeter.Op soft = new PowerMeter.Op(PowerMeter.CIRCLE, bad, 30, 30, 5, 0, 0, 0, 0, false, null, 0);
        soft.part = PowerMeter.PART_SOFT;
        synth.add(soft);
        int outlined = replayCase(synth, false, "synthetic day", glows);
        eq(7, outlined);
        // by night the blend reads on the glow core (3.18): no outline
        eq(0, replayCase(synth, true, "synthetic night", glows));
    }

    /** One plan on the recording canvas: every glow copy first (as the oracle has them), then each part, with an outline in front of it when it is a fill or mark whose colour needs one. Returns the outlines. */
    private static int replayCase(List<PowerMeter.Op> plan, boolean night, String what, int[] glows) throws Exception {
        List<String> got = replayAt(plan, true, night, 2f);
        List<String> want = new ArrayList<>();
        for (int i = 0; i < plan.size(); i++) {
            want.addAll(glowOracle(plan, i, night, 2));
        }
        glows[0] += want.size();
        sameCalls(want, got.subList(0, want.size()), "glow of " + what);
        int at = want.size();
        int outlines = 0;
        for (PowerMeter.Op o : plan) {
            List<String> main = Arrays.asList(PowerTests.expected(toned(o)).split("\\|"));
            boolean outlined = (o.part == PowerMeter.PART_FILL || o.part == PowerMeter.PART_MARK) && (outlineTest == 2 || outlineTest == 1 && needsOutline(o.colour | 0xFF000000, night));
            int first = -1;
            for (int k = at; k + main.size() <= got.size() && k < at + 8; k++) {
                if (got.subList(k, k + main.size()).equals(main)) {
                    first = k;
                    break;
                }
            }
            check(first >= 0, "part not found after its outline: " + what + " " + main.get(0));
            if (outlined) {
                check(first > at, "a part that needs an outline has none: " + what + " " + o.part + " " + Integer.toHexString(o.colour) + " " + got.subList(Math.max(0, at - 2), Math.min(got.size(), at + 3)));
                boolean seen = false;
                for (int k = at; k < first; k++) {
                    seen |= outlineCall(got.get(k));
                }
                check(seen, "no outline colour before the part: " + got.subList(at, first));
                outlines++;
            } else {
                eq(at, first);
            }
            at = first + main.size();
        }
        eq(got.size(), at);
        return outlines;
    }

    /** G7 D26b 3: no glow and no outline on a cut, a glass panel or a soft part; the types are pinned in test/power-parts.txt. */
    private static void partTypes() throws Exception {
        StringBuilder table = new StringBuilder();
        Set<Integer> seenTypes = new HashSet<>();
        for (int id : meterIds()) {
            java.util.TreeSet<String> kinds = new java.util.TreeSet<>();
            for (boolean level : new boolean[] {false, true}) {
                for (double[] s : SHARE_PAIRS) {
                    for (PowerMeter.Op o : planOf(id, true, level, s, true)) {
                        kinds.add(o.kind + ":" + o.part);
                        seenTypes.add(o.part);
                        if (glowless(o)) {
                            check(glowOracle(Arrays.asList(o), 0, true, 1).isEmpty(), "a glow on a cut, glass or soft part");
                            check(!outlineWanted(o), "an outline on a cut, glass or soft part");
                        }
                    }
                }
            }
            table.append("look ").append(id).append(' ').append(String.join(" ", kinds)).append('\n');
        }
        eq(7, seenTypes.size());
        Path pin = probeDir.resolve("test/power-parts.txt");
        if (System.getProperty("writeparts") != null) {
            Files.write(pin, table.toString().getBytes(StandardCharsets.UTF_8));
        }
        eq(new String(Files.readAllBytes(pin), StandardCharsets.UTF_8).replace("\r\n", "\n"), table.toString());
    }

    private static boolean outlineWanted(PowerMeter.Op o) {
        return o.part == PowerMeter.PART_FILL || o.part == PowerMeter.PART_MARK;
    }

    /** G8 G9: the pieces of one tape strip or stepped run share a group, so their glow has no seam; the glow of a joined end is not grown. */
    private static void glowSeams() throws Exception {
        for (int id : new int[] {Theme.POWER_LOOK_TAPE, Theme.POWER_LOOK_LADDER, Theme.POWER_LOOK_DRUM}) {
            List<PowerMeter.Op> plan = planOf(id, true, true, new double[] {0.6, 0}, true);
            java.util.Map<Integer, Integer> groups = new java.util.TreeMap<>();
            for (PowerMeter.Op o : plan) {
                if (o.kind == PowerMeter.CLIPPED) {
                    check(o.group > 0, "a strip piece with no group: look " + id);
                    groups.merge(o.group, 1, Integer::sum);
                }
            }
            if (id != Theme.POWER_LOOK_LADDER) {
                eq(id == Theme.POWER_LOOK_DRUM ? 2 : 1, groups.size());
                for (int n : groups.values()) {
                    check(n > 2, "a strip in " + n + " pieces");
                }
            }
        }
        List<PowerMeter.Op> plan = planOf(Theme.POWER_LOOK_TAPE, true, true, new double[] {0.6, 0}, true);
        int pieces = 0;
        for (int i = 0; i < plan.size(); i++) {
            if (plan.get(i).kind != PowerMeter.CLIPPED) {
                continue;
            }
            pieces++;
            List<String> ring0 = glowOracle(plan, i, true, 1);
            PowerMeter.Op o = plan.get(i);
            double g = GLOW_GROW[0];
            String clip = ring0.get(1);
            String[] p = clip.substring(5).split(",");
            double top = Double.parseDouble(p[1]);
            double bottom = Double.parseDouble(p[3]);
            double dy = GLOW_DROP;
            check(joined(plan, i, -1) ? Math.abs(top - (o.d + dy)) < 1e-3 : Math.abs(top - (o.d - g + dy)) < 1e-3, "the strip's glow start is grown across a seam");
            check(joined(plan, i, 1) ? Math.abs(bottom - (plan.get(peerOf(plan, i, 1)).d + dy)) < 1e-3 : Math.abs(bottom - (o.stroke + g + dy)) < 1e-3, "the strip's glow end is grown across a seam or overlaps the next piece");
        }
        check(pieces > 3, "pieces " + pieces);
        // the stepped sweep arc is one run per side too
        PowerBar.Look sweep = look(PowerBar.LOOK_SWEEP, SettingsCodec.POWER_COLOUR_MODE, 1);
        int grouped = 0;
        for (PowerMeter.Op o : PowerMeter.plan(sweep, 480, 336, true, 0.8, 0, 0, 1f, 0)) {
            grouped += o.group > 0 ? 1 : 0;
        }
        check(grouped > 3, "the stepped sweep's pieces are not grouped " + grouped);
    }

    /** G10: Visibility lifts the glow with its part: the glow's alpha is the ring's times the part's. */
    private static void glowAlpha() throws Exception {
        PowerMeter.Op half = new PowerMeter.Op(PowerMeter.LINE, 0x80FFFFFF, 0, 0, 10, 0, 0, 0, 2, true, null, 0);
        PowerMeter.Op full = new PowerMeter.Op(PowerMeter.LINE, 0xFFFFFFFF, 0, 0, 10, 0, 0, 0, 2, true, null, 0);
        List<String> h = glowOracle(Arrays.asList(half), 0, false, 1);
        List<String> f = glowOracle(Arrays.asList(full), 0, false, 1);
        check(!h.equals(f), "a faded part has the full glow");
        List<PowerMeter.Op> plan = Arrays.asList(half);
        List<String> got = replayAt(plan, true, false, 1f);
        sameCalls(h, got.subList(0, h.size()), "half part");
        eq((long) (glowColour(2, false, 0x80FFFFFF) >>> 24), Math.round(255 * 0.70 * (0x80 / 255.0)));
        // a part with no alpha has no glow at all
        eq(0, glowOracle(Arrays.asList(new PowerMeter.Op(PowerMeter.LINE, 0x00FFFFFF, 0, 0, 10, 0, 0, 0, 2, true, null, 0)), 0, false, 1).size());
    }

    /** G11: the outline rule. A fill or mark that reads 3:1 on the glow core over the tones needs none; every fill and mark either reads or has an outline that does, for the whole grid. */
    private static void outlineRule() throws Exception {
        // the cases the design gives: defaults need none; the worst blend by day needs one
        for (int c : Theme.POWER_COLOURS) {
            for (boolean night : new boolean[] {false, true}) {
                eq(needsOutline(c, night), PowerInk.outlined(c, night));
            }
        }
        for (int c : new int[] {Theme.POWER_COLOURS[0], Theme.POWER_COLOURS[1], Theme.POWER_COLOURS[2], Theme.POWER_COLOURS[3]}) {
            check(!PowerInk.outlined(c, false) && !PowerInk.outlined(c, true), "a default colour is outlined: " + Integer.toHexString(c));
        }
        check(PowerInk.outlined(0xFF974A83, false), "the worst blend (blue to red at 0.60) has no outline by day");
        check(!PowerInk.outlined(0xFF974A83, true), "the blend is outlined at night");
        eq(Theme.POWER_STAND_OUTLINE_LIGHT, PowerInk.outline(0xFF974A83));
        int outlinedNow = 0;
        List<String> bad = new ArrayList<>();
        for (int id : meterIds()) {
            for (boolean level : new boolean[] {false, true}) {
                for (int accel = 0; accel < 5; accel++) {
                    for (int full = 0; full < 5; full++) {
                        for (boolean night : new boolean[] {false, true}) {
                            PowerBar.Look l = look(id, SettingsCodec.POWER_STAND, true, SettingsCodec.POWER_COLOUR_MODE, level ? 1 : 0, SettingsCodec.POWER_ACCEL_COLOUR, accel, SettingsCodec.POWER_REGEN_COLOUR,
                                    (accel + 2) % 5, SettingsCodec.POWER_FULL_COLOUR, full, SettingsCodec.POWER_FULL_REGEN, (full + 1) % 5);
                            for (int k = 0; k <= 10; k++) {
                                for (double[] s : new double[][] {{k / 10.0, 0}, {0, k / 10.0}}) {
                                    for (PowerMeter.Op o : PowerMeter.plan(l, 480, 336, PowerInk.nightTokens(night, true), s[0], s[1], 0.5, 1f, 1)) {
                                        if (!outlineWanted(o) || (o.colour >>> 24) < 255) {
                                            continue;
                                        }
                                        boolean reads = !needsOutline(o.colour, night);
                                        eq(!reads, PowerInk.outlined(o.colour, night));
                                        if (reads) {
                                            continue;
                                        }
                                        outlinedNow++;
                                        // outlined: it reads against its own outline over the worst backdrop
                                        int out = PowerInk.outline(o.colour);
                                        double least = 99;
                                        for (int tone = 0; tone < 2; tone++) {
                                            int back = coreOver(night, tone);
                                            double a = (out >>> 24) / 255.0;
                                            int comp = 0;
                                            for (int shift = 16; shift >= 0; shift -= 8) {
                                                comp |= (int) Math.round(((out >> shift) & 255) * a + ((back >> shift) & 255) * (1 - a)) << shift;
                                            }
                                            least = Math.min(least, ratio(o.colour, comp));
                                        }
                                        if (least < 3.0) {
                                            bad.add("look " + id + " " + Integer.toHexString(o.colour) + (night ? " night " : " day ") + least);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // every colour either side's function can give, whatever the look: the ones under 3:1 are exactly the ones the rule outlines
        int reachable = 0;
        for (int accel = 0; accel < 5; accel++) {
            for (int regen = 0; regen < 5; regen++) {
                for (int full = 0; full < 5; full++) {
                    for (int fullRegen = 0; fullRegen < 5; fullRegen++) {
                        PowerBar.Look l = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_COLOUR_MODE, 1, SettingsCodec.POWER_ACCEL_COLOUR, accel, SettingsCodec.POWER_REGEN_COLOUR, regen, SettingsCodec.POWER_FULL_COLOUR, full,
                                SettingsCodec.POWER_FULL_REGEN, fullRegen);
                        for (int k = 0; k <= 20; k++) {
                            for (boolean side : new boolean[] {true, false}) {
                                int c = PowerColour.colourAt(l, side, k / 20.0);
                                for (boolean night : new boolean[] {false, true}) {
                                    eq(needsOutline(c, night), PowerInk.outlined(c, night));
                                    reachable += needsOutline(c, night) ? 1 : 0;
                                }
                            }
                        }
                    }
                }
            }
        }
        eq(0, reachable);
        java.util.TreeSet<String> uniq = new java.util.TreeSet<>(bad);
        check(uniq.isEmpty(), "outlined parts that do not read against their outline (" + uniq.size() + "): " + new ArrayList<>(uniq).subList(0, Math.min(6, uniq.size())));
    }

    /** G13 G14: the ink is light in both modes; every text tone reads 4.5:1 on the glow core over every tone of both modes, keeps its hue, and is one tone for both modes. */
    private static void textTones() {
        check(PowerInk.nightTokens(false, true) && PowerInk.nightTokens(true, true), "the ink under the glow is the light one in day and night");
        check(!PowerInk.nightTokens(false, false), "off: the page's own theme");
        List<Integer> colours = new ArrayList<>();
        for (int c : Theme.POWER_COLOURS) {
            colours.add(c);
        }
        for (int i = 0; i <= 32; i++) {
            colours.add(PowerColour.mix(Theme.POWER_COLOURS[3], 0xFF00C853, i / 32.0));
            colours.add(PowerColour.mix(0xFF2979FF, Theme.POWER_COLOURS[3], i / 32.0));
        }
        colours.add(Theme.POWER_METER_INK[1]);
        colours.add(Theme.POWER_METER_MUTED[1]);
        for (int c : colours) {
            int tone = PowerColour.textTone(c);
            eq(tone, PowerColour.textTone(c));
            for (boolean night : new boolean[] {false, true}) {
                for (int t = 0; t < 2; t++) {
                    check(ratio(tone, coreOver(night, t)) >= 4.5, "text tone " + Integer.toHexString(tone) + " of " + Integer.toHexString(c) + " is " + ratio(tone, coreOver(night, t)));
                }
            }
            float[] a = java.awt.Color.RGBtoHSB((c >> 16) & 255, (c >> 8) & 255, c & 255, null);
            float[] b = java.awt.Color.RGBtoHSB((tone >> 16) & 255, (tone >> 8) & 255, tone & 255, null);
            if (tone != c && a[1] > 0.3 && b[1] > 0.05) {
                float d = Math.abs(a[0] - b[0]);
                check(Math.min(d, 1 - d) * 360 <= 10, "the tone changed hue: " + Integer.toHexString(c));
            }
        }
        eq(0xFFE9666A & 0xFFFFFF, PowerColour.textTone(Theme.POWER_COLOURS[3]) & 0xFFFFFF);
        eq(0xFFFFFFFF, PowerColour.textTone(0xFFFFFFFF));
    }

    /** G15: a text's glow is a stroked copy in the text's face; the text itself is drawn filled, in its tone, after every glow. */
    private static void textHalo() throws Exception {
        List<PowerMeter.Op> plan = planOf(PowerBar.LOOK_SWEEP, true, false, new double[] {0.6, 0}, true);
        List<String> calls = replayAt(plan, true, true, 2f);
        int stroked = 0;
        int filled = 0;
        for (String c : calls) {
            if (c.startsWith("text ")) {
                if (c.contains("/STROKE/")) {
                    stroked++;
                } else {
                    check(c.contains("/FILL/"), c);
                    filled++;
                }
            }
        }
        check(filled > 0 && stroked == 3 * filled, "text glow copies " + stroked + " for " + filled + " texts");
        int lastGlow = -1;
        int firstFill = Integer.MAX_VALUE;
        for (int i = 0; i < calls.size(); i++) {
            if (calls.get(i).startsWith("text ") && calls.get(i).contains("/STROKE/")) {
                lastGlow = i;
            }
            if (calls.get(i).startsWith("text ") && calls.get(i).contains("/FILL/")) {
                firstFill = Math.min(firstFill, i);
            }
        }
        check(lastGlow < firstFill, "a text glow after a text");
    }

    /** G16 G17: the outline answers are remembered per colour and mode; sized from Theme, cleared on a colour change; the glow and the replay allocate nothing. */
    private static void glowCache() throws Exception {
        PowerColour.clearTones();
        PowerBar.Look l = look(PowerBar.LOOK_SWEEP, SettingsCodec.POWER_STAND, true, SettingsCodec.POWER_COLOUR_MODE, 1);
        for (int pass = 0; pass < 2; pass++) {
            int before = PowerInk.flagComputed;
            int tones = PowerColour.toneComputed;
            for (boolean night : new boolean[] {false, true}) {
                for (int k = 0; k <= 20; k++) {
                    List<PowerMeter.Op> plan = PowerMeter.plan(l, 480, 336, true, k / 20.0, 0, 0.5, 1f, 1);
                    replayAt(plan, true, night, 2f);
                }
            }
            if (pass == 1) {
                eq(before, PowerInk.flagComputed);
                eq(tones, PowerColour.toneComputed);
            } else {
                check(PowerInk.flagComputed > before, "the first rise computed no outline answer");
            }
        }
        int kept = PowerInk.flagComputed;
        PowerColour.clearTones();
        PowerInk.outlined(0xFF123456, false);
        check(PowerInk.flagComputed == kept + 1, "a colour change did not clear the answers");
        check(flat(code("PowerInk")).contains("newint[Theme.POWER_STAND_CACHE]"), "the outline cache is sized from Theme");
        String draw = code("PowerBarDraw");
        for (String m : new String[] {"private void glow(", "private float growPx(", "private float dropPx(", "private int haloColour(", "private void halo(", "private void shape(", "private boolean outlined(", "private int peer(",
            "private void flag(", "void replay("}) {
            int at = draw.indexOf(m);
            check(at >= 0, m);
            int end = draw.indexOf("\n    }\n", at);
            String body = draw.substring(at, end);
            check(!body.contains("new ") && !body.contains("for (PowerMeter.Op"), m + " allocates");
        }
    }

    /** G18 G19: a steady value asks for no redraw with the effect on; a day or night change asks for one; the plate's redraw clause is gone. */
    private static void glowRedraw() throws Exception {
        PowerBarDraw draw = PowerTests.shell(PowerBarDraw.class);
        PowerBar.Look l = look(PowerBar.LOOK_SWEEP, SettingsCodec.POWER_STAND, true);
        draw.meter(true, false, 0);
        draw.stand(true, 2f, 100, 1);
        draw.place(0, Theme.ITEM_OPACITY_DEFAULT, l.hudLook);
        check(draw.set(l, false, 480, 336, 0.5, 0), "the first set must draw");
        for (int i = 0; i < 5; i++) {
            draw.meter(true, false, 0);
            draw.stand(true, 2f, 100, 1);
            check(!draw.set(l, false, 480, 336, 0.5, 0), "a steady value asked for a redraw");
        }
        draw.meter(true, true, 0);
        check(draw.set(l, false, 480, 336, 0.5, 0), "night did not redraw");
        draw.meter(true, true, 0);
        check(!draw.set(l, false, 480, 336, 0.5, 0), "the same night redrew");
        draw.stand(true, 3f, 100, 1);
        draw.meter(true, true, 0);
        check(draw.set(l, false, 480, 336, 0.5, 0), "a density change did not redraw");
        // the day and the night glow differ: the first copy's alpha
        List<PowerMeter.Op> plan = planOf(PowerBar.LOOK_SWEEP, false, false, new double[] {0.6, 0}, true);
        List<String> day = replayAt(plan, true, false, 2f);
        List<String> night = replayAt(plan, true, true, 2f);
        check(!day.get(0).equals(night.get(0)), "day and night glow alike");
        String view = code("PowerView");
        check(!view.contains("plateNight") && !view.contains("Plate"), "the plate's redraw is still in the view");
    }

    /** G2 G3 G6 G20 G21: the plate is gone, the radial gradient stays for the signal looks, the screen view never draws an edge look, the HUD has no effect, and no banned call. */
    private static void glowPlaces() throws Exception {
        for (String gone : new String[] {"PowerPlate", "PowerPlateDraw", "PowerPlateShaders"}) {
            check(!Files.exists(probeDir.resolve("src/com/zkerhub/link/app/" + gone + ".java")), gone + " is still there");
        }
        for (String field : new String[] {"POWER_STAND_PCT", "POWER_STAND_FADE_DP", "POWER_STAND_BLACK"}) {
            boolean found = true;
            try {
                Theme.class.getDeclaredField(field);
            } catch (NoSuchFieldException e) {
                found = false;
            }
            check(!found, field + " is still in Theme");
        }
        String allow = new String(Files.readAllBytes(probeDir.resolve("test/app-allowlist.txt")), StandardCharsets.UTF_8);
        eq(1, count(allow, "android/graphics/RadialGradient#<init>"));
        check(allow.contains("SignalPainter"), "the allowlist line has the signal looks' reason");
        check(raw("SignalPainter").contains("new RadialGradient("), "SignalPainter does not use the radial gradient the allowlist keeps");
        for (String name : new String[] {"PowerView", "PowerBarDraw", "PowerInk", "PowerColour", "PowerMeter", "PowerMeters", "PowerWindow", "PowerControls"}) {
            check(!raw(name).contains("Gradient") && !raw(name).contains("Shader"), name + " uses a gradient");
        }
        check(!code("PowerView").contains(".edge("), "the screen view draws an edge look");
        for (String name : new String[] {"PowerView", "PowerBarDraw", "PowerInk", "PowerWindow"}) {
            for (String banned : new String[] {"setMaskFilter", "setShadowLayer", "LAYER_TYPE_SOFTWARE", "BlurMaskFilter", "SweepGradient", "RenderEffect", "Xfermode", "setLayerType", "saveLayer", "drawBitmap", "Bitmap"}) {
                check(!code(name).contains(banned), name + " uses " + banned);
            }
        }
        for (String name : new String[] {"HudView", "HudWindow", "HudLayout", "PowerHud", "PowerPreview", "LayoutCanvas"}) {
            String c = code(name);
            check(!c.contains(".stand(") && !c.contains("POWER_STAND") && !c.contains("POWER_HALO"), name + " draws the glow or the outline");
        }
        String view = flat(code("PowerView"));
        check(view.contains("draw.stand(next.stand,density,next.glowPct,next.outlineMode);"), "the screen view sets the effect");
        String bd = flat(code("PowerBarDraw"));
        check(bd.contains("voidstand(booleanon,floatdensity,intglow,intoutlineMode){pendingStand=on;pendingOutline=on?Theme.POWER_STAND_OUTLINE_DP*density:0;pendingDensity=on?density:0;pendingGlow=on?glow:0;pendingOutlineMode=on?outlineMode:0;}"), "the effect is a pending state of the draw");
        // the HUD never says stand: a draw that was never told has no glow (a replay with the effect off has none, G1)
        eq(true, PowerBar.look(new HashMap<String, Object>()).stand);
        eq(false, PowerBar.look(stored(SettingsCodec.POWER_STAND, false)).stand);
        eq("pw_stand", SettingsCodec.POWER_STAND);
        check(!PowerBar.look(new HashMap<String, Object>()).sameAs(PowerBar.look(stored(SettingsCodec.POWER_STAND, false))), "the effect reaches sameAs");
        Set<String> reset = new HashSet<>(Arrays.asList(SettingsCodec.RESET_KEYS));
        check(reset.contains(SettingsCodec.POWER_STAND) && PowerTests.powerSection().contains(SettingsCodec.POWER_STAND), "Stand out is in both Resets");
        String page = flat(code("SettingsActivity"));
        check(raw("SettingsActivity").contains("widgets.toggle(\"Stand out\", \"A soft dark glow around every part so it reads over any background.\""), "the row's label and sub-line");
        check(!raw("SettingsActivity").contains("A soft dark plate"), "the row still says plate");
    }

    /** G22 G23 G24: the window is the look's box grown by at least the glow's reach on every side, cut to the area; the box never moves; the window is never smaller than the box. */
    private static void glowWindow() throws Exception {
        int cases = 0;
        for (float density : new float[] {1f, 1.5f, 2f, 3f}) {
            int margin = (int) Math.ceil(4.5 * density);
            check(margin >= 4.5 * density, "margin");
            eq((int) Math.ceil(Theme.POWER_HALO_MARGIN_DP * density), margin);
            for (int[] area : new int[][] {{1600, 849, 0, 0}, {400, 300, 10, 10}, {120, 80, 0, 0}}) {
                for (int w : new int[] {10, 48, 120, 400, 1600}) {
                    for (int h : new int[] {10, 48, 200, 849}) {
                        for (int x : new int[] {0, 3, 100, area[0] / 2, area[0]}) {
                            for (int y : new int[] {0, 3, 100, area[1] / 2, area[1]}) {
                                int bw = Math.min(w, area[0]);
                                int bh = Math.min(h, area[1]);
                                int[] box = PowerBar.clampTo(x, y, bw, bh, area);
                                int[] g = PowerControls.glowBox(box[0], box[1], bw, bh, margin, area);
                                cases++;
                                check(g[2] >= bw && g[3] >= bh, "the window is smaller than the box");
                                check(g[0] >= 0 && g[1] >= 0 && g[0] + g[2] <= area[0] && g[1] + g[3] <= area[1], "the window leaves the area");
                                eq(box[0], g[0] + g[4]);
                                eq(box[1], g[1] + g[5]);
                                eq(g[2], g[4] + bw + g[6]);
                                eq(g[3], g[5] + bh + g[7]);
                                // room each side is the margin unless the area's own edge is there
                                check(g[4] >= margin || g[0] == 0 || g[2] == area[0], "left room " + Arrays.toString(g));
                                check(g[5] >= margin || g[1] == 0 || g[3] == area[1], "top room " + Arrays.toString(g));
                                check(g[6] >= margin || g[0] + g[2] == area[0] || g[2] == area[0], "right room " + Arrays.toString(g));
                                check(g[7] >= margin || g[1] + g[3] == area[1] || g[3] == area[1], "bottom room " + Arrays.toString(g));
                                // no margin, no change: the window is the box
                                int[] none = PowerControls.glowBox(box[0], box[1], bw, bh, 0, area);
                                eq(Arrays.toString(new int[] {box[0], box[1], bw, bh, 0, 0, 0, 0}), Arrays.toString(none));
                            }
                        }
                    }
                }
            }
        }
        check(cases > 3000, "ran " + cases);
        // an open area grows the window by the margin on all four sides, the look's own place unchanged
        int[] open = PowerControls.glowBox(200, 100, 120, 80, 5, new int[] {1600, 849, 0, 0});
        eq(Arrays.toString(new int[] {195, 95, 130, 90, 5, 5, 5, 5}), Arrays.toString(open));
        // the window, the touch floor and the stored place: the size and the shares are the look's box's, in the source
        String win = flat(code("PowerWindow"));
        check(win.contains("PowerBar.floatBox(fine[0],fine[1],winW,winH,area)") && win.contains("PowerBar.floatFine(lastX,lastY,winW,winH,window.freeArea())"), "the stored place is the look's box's");
        check(win.contains("intmargin=look!=null&&look.stand?(int)Math.ceil(Theme.POWER_HALO_MARGIN_DP*density):0;") && win.contains("view.room(room[4],room[5],room[6],room[7]);")
                && win.contains("window.placeRail(room[0],room[1],room[2],room[3]);"), "the window is grown by the glow's margin, only with the effect on");
        check(win.contains("strip.follow(newint[]{winX,winY,winW,winH}") && win.contains("strip.tapBar(newint[]{winX,winY,winW,winH}"), "the strip follows the look's box");
        String view = flat(code("PowerView"));
        check(view.contains("intboxW=getWidth()-padLeft-padRight;") && view.contains("nudge.scaleMeter(barW,barH,boxW,boxH,density)") && view.contains("nudge.scale(barW,boxW,density)") && view.contains("nudge.scale(barH,boxH,density)"),
                "the nudge's room is the look's box, less the margin");
        check(view.contains("floatx=padLeft+(boxW-barW)/2f;") && view.contains("floaty=padTop+(boxH-barH)/2f;"), "the look is drawn in its own box");
        // the touch target: the window is the old window plus room, so the touch floor in floatSize is unchanged with the effect on or off
        for (int id : new int[] {PowerBar.LOOK_BAR, PowerBar.LOOK_DIAL, Theme.POWER_LOOK_ORBIT}) {
            for (int[] area : new int[][] {{3000, 2000, 0, 0}, {400, 300, 10, 10}}) {
                PowerBar.Look on = look(id, SettingsCodec.POWER_STAND, true, SettingsCodec.POWER_SCREEN_ANALOG, true);
                PowerBar.Look off = look(id, SettingsCodec.POWER_STAND, false, SettingsCodec.POWER_SCREEN_ANALOG, true);
                eq(Arrays.toString(PowerBar.floatSize(off, 1.5f, area)), Arrays.toString(PowerBar.floatSize(on, 1.5f, area)));
            }
        }
    }

    /** G5 on the bar: the solid and the segmented bar, every fill, show and direction, draw every glow copy before any part, grown by the steps and moved down for the outer two. */
    private static void glowBar() throws Exception {
        int cases = 0;
        for (int style : new int[] {PowerBar.SOLID, PowerBar.SEGMENTED}) {
            for (int fillMode : new int[] {PowerBar.STEP, PowerBar.SMOOTH}) {
                for (int show : new int[] {PowerBar.SHOW_BOTH, PowerBar.SHOW_ACCEL, PowerBar.SHOW_REGEN}) {
                    for (boolean vertical : new boolean[] {false, true}) {
                        for (double[] s : new double[][] {{0, 0}, {0.6, 0}, {0, 0.4}}) {
                            PowerBar.Look l = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STYLE, style, SettingsCodec.POWER_FILL, fillMode, SettingsCodec.POWER_SHOW, show, SettingsCodec.POWER_STAND, true,
                                    SettingsCodec.POWER_TRACK, 100);
                            // the draw's own save and translate come first; the parts follow
                            List<String> calls = barDraw(l, vertical, vertical ? 40 : 400, vertical ? 400 : 40, s[0], s[1], true, false, 2f);
                            calls = calls.subList(2, calls.size());
                            List<String> plain = barDraw(l, vertical, vertical ? 40 : 400, vertical ? 400 : 40, s[0], s[1], false, false, 2f);
                            plain = plain.subList(2, plain.size());
                            // the glow copies are the black rounded rectangles before the first part: three per glowed part, in the ring pattern
                            // (a band's or a part's copies are clipped, so the saves, clips and restores between them are skipped)
                            int glow = 0;
                            int end = 0;
                            while (end < calls.size() && (!calls.get(end).startsWith("rrect") || isBlackRRect(calls.get(end)))) {
                                glow += calls.get(end).startsWith("rrect") ? 1 : 0;
                                end++;
                            }
                            // three copies per glowed part: the track and each band of a solid bar; each cell of cells (a smooth cell's lit part is one more)
                            float thick = vertical ? 40 : 40;
                            int parts;
                            if (PowerBar.cells(l.style, thick)) {
                                parts = 2 * l.segs;
                                if (fillMode == PowerBar.STEP) {
                                    check(3 * parts == glow, "cells glow " + glow + " for " + parts + " cells, fill " + fillMode + " show " + l.show + " shares " + s[0] + "/" + s[1]);
                                } else {
                                    check(glow >= 3 * parts, "smooth cells glow " + glow);
                                }
                            } else {
                                parts = 1;
                                for (float[] b : PowerBar.bands(vertical, vertical ? 40 : 400, vertical ? 400 : 40, s[0], s[1], l.show)) {
                                    parts += b[2] > b[0] && b[3] > b[1] ? 1 : 0;
                                }
                                check(3 * parts == glow, "solid bar glow " + glow + " for " + parts + " parts, show " + l.show + " vertical " + vertical + " shares " + s[0] + "/" + s[1] + " style " + style);
                            }
                            check(glow % 3 == 0 && glow >= 3, "glow copies " + glow + " for " + style + "/" + fillMode + "/" + show + " " + calls.subList(0, Math.min(5, calls.size())));
                            // the plain draw's calls are all still there, after the glow (outlines aside)
                            List<String> rest = new ArrayList<>(calls.subList(end, calls.size()));
                            for (String c : plain) {
                                int at = rest.indexOf(c);
                                check(at >= 0, "the effect lost a call of the bar: " + c);
                                rest.remove(at);
                            }
                            for (String c : rest) {
                                check(outlineCall(c) || c.startsWith("save") || c.startsWith("clip") || c.startsWith("restore") || c.startsWith("translate") || isBlackRRect(c), "an extra call: " + c);
                            }
                            // the first three copies are the first part's shape grown 3.5, 2, 1 dp (density 2), the outer two 1 dp lower
                            double[] gr = {7, 4, 2};
                            Matcher m0 = Pattern.compile("^rrect (\\S+),(\\S+),(\\S+),(\\S+) (\\S+),(\\S+) (-?\\d+)/FILL/0.0$").matcher(calls.get(0));
                            check(m0.matches(), calls.get(0));
                            double w0 = Double.parseDouble(m0.group(3)) - Double.parseDouble(m0.group(1));
                            double w1 = Double.parseDouble(calls.get(1).split(" ")[1].split(",")[2]) - Double.parseDouble(calls.get(1).split(" ")[1].split(",")[0]);
                            double w2 = Double.parseDouble(calls.get(2).split(" ")[1].split(",")[2]) - Double.parseDouble(calls.get(2).split(" ")[1].split(",")[0]);
                            check(Math.abs((w0 - w1) - 2 * (gr[0] - gr[1])) < 1e-3 && Math.abs((w1 - w2) - 2 * (gr[1] - gr[2])) < 1e-3, "the copies are not grown by 3.5, 2 and 1 dp");
                            double t0 = Double.parseDouble(m0.group(2));
                            double t1 = Double.parseDouble(calls.get(1).split(" ")[1].split(",")[1]);
                            double t2 = Double.parseDouble(calls.get(2).split(" ")[1].split(",")[1]);
                            check(Math.abs((t1 - t0) - (gr[0] - gr[1])) < 1e-3 && Math.abs(t2 - t1) < 1e-3, "the outer two copies are not 1 dp lower");
                            cases++;
                        }
                    }
                }
            }
        }
        check(cases > 60, "ran " + cases);
        // the same bar with the effect off draws no glow
        PowerBar.Look off = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND, false);
        for (String c : barDraw(off, false, 400, 40, 0.6, 0.3, false, false, 2f)) {
            check(!c.startsWith("clip -") && !c.contains("translate -"), c);
            check(!isBlackRRect(c), "a glow with the effect off");
        }
    }

    private static boolean isBlackRRect(String call) {
        Matcher m = Pattern.compile("^rrect .* (-?\\d+)/FILL/0.0$").matcher(call);
        return m.matches() && (Integer.parseInt(m.group(1)) & 0xFFFFFF) == 0 && (Integer.parseInt(m.group(1)) >>> 24) > 0 && (Integer.parseInt(m.group(1)) >>> 24) <= 0xB3;
    }

    /** The bar's whole draw (glow pass and parts) on a recording canvas. */
    private static List<String> barDraw(PowerBar.Look l, boolean vertical, float w, float h, double a, double r, boolean stand, boolean night, float density) throws Exception {
        PowerTests.Rec rec = new PowerTests.Rec();
        PowerTests.RecPaint paint = PowerTests.shell(PowerTests.RecPaint.class);
        paint.rec = rec;
        paint.setStyle(android.graphics.Paint.Style.FILL);
        PowerTests.RecCanvas canvas = PowerTests.shell(PowerTests.RecCanvas.class);
        canvas.rec = rec;
        PowerBarDraw draw = PowerTests.shell(PowerBarDraw.class);
        PowerTests.put(draw, "paint", paint);
        PowerTests.put(draw, "rect", PowerTests.shell(PowerTests.RecRect.class));
        PowerTests.put(draw, "look", l);
        PowerTests.put(draw, "vertical", vertical);
        PowerTests.put(draw, "width", w);
        PowerTests.put(draw, "height", h);
        PowerTests.put(draw, "accel", a);
        PowerTests.put(draw, "regen", r);
        PowerTests.put(draw, "stand", stand);
        PowerTests.put(draw, "night", night);
        PowerTests.put(draw, "density", stand ? density : 0f);
        PowerTests.put(draw, "glowPct", stand ? glowTest : 0);
        PowerTests.put(draw, "outlineMode", stand ? outlineTest : 0);
        PowerTests.put(draw, "outlinePx", stand ? density : 0f);
        draw.draw(canvas, 0, 0);
        return rec.calls;
    }

    /** D26 O1 amends D12b: the part type, never the colour match, decides which parts may be outlined: the same parts are marked whatever colour is chosen. */
    private static void outlineByPart() throws Exception {
        check(!code("PowerMeters").contains("data.contains"), "the outline is chosen by colour match");
        for (int id : meterIds()) {
            for (double[] s : new double[][] {{0.6, 0}, {1, 0}, {0, 0.4}, {1, 1}}) {
                List<Integer> base = null;
                for (int colour = 0; colour < 5; colour++) {
                    PowerBar.Look l = look(id, SettingsCodec.POWER_STAND, true, SettingsCodec.POWER_ACCEL_COLOUR, colour, SettingsCodec.POWER_REGEN_COLOUR, colour);
                    List<Integer> marks = new ArrayList<>();
                    List<PowerMeter.Op> plan = PowerMeter.plan(l, 480, 336, true, s[0], s[1], 0, 1f, 1);
                    for (int i = 0; i < plan.size(); i++) {
                        marks.add(plan.get(i).part);
                    }
                    if (base == null) {
                        base = marks;
                    }
                    eq(base, marks);
                }
            }
        }
    }

    /* ------------------------------------------------------------------ D26d rework (refuter-41) */

    private static PowerTests.Rec lastRec;
    /** The glow strength (percent) and the outline choice the helpers draw with; the defaults unless a test sets them. */
    private static int glowTest = 100;
    /** The Opacity (percent) the replay draws with; a test that sets it puts it back (power-bar D28b). */
    static int opTest = 100;
    private static int outlineTest = 1;

    private static final Pattern ARC_COLOUR = Pattern.compile(" false (-?\\d+)/STROKE");
    private static final Pattern FILL_COLOUR = Pattern.compile(" (-?\\d+)/FILL");

    /** The span a glow call covers along its shape: an arc's angles, or a clip's y (round) or x; {lo, hi, alpha 0 to 1}. */
    private static double[] glowSpan(PowerMeter.Op o, List<String> calls, int ring) {
        int stride = calls.size() / 3;
        if (o.kind == PowerMeter.ARC) {
            String[] p = calls.get(ring * stride).split(" ");
            double a = Double.parseDouble(p[2]);
            double b = a + Double.parseDouble(p[3]);
            Matcher m = ARC_COLOUR.matcher(calls.get(ring * stride));
            check(m.find(), calls.get(ring * stride));
            return new double[] {Math.min(a, b), Math.max(a, b), (Integer.parseInt(m.group(1)) >>> 24) / 255.0};
        }
        String[] n = calls.get(ring * stride + 1).substring(5).split(",");
        Matcher m = FILL_COLOUR.matcher(calls.get(ring * stride + 2));
        check(m.find(), calls.get(ring * stride + 2));
        double lo = Double.parseDouble(n[o.round ? 1 : 0]);
        double hi = Double.parseDouble(n[o.round ? 3 : 2]);
        return new double[] {lo, hi, (Integer.parseInt(m.group(1)) >>> 24) / 255.0};
    }

    /** D26d 1: where the pieces of one shape meet, the glow is no darker than mid-piece: the alpha of every ring, composited over the pieces that cover the point. */
    private static void glowSeamAlpha() throws Exception {
        int pairs = 0;
        for (int id : meterIds()) {
            for (double[] s : new double[][] {{0.6, 0}, {0, 0.4}, {1, 1}, {0.85, 0}}) {
                List<PowerMeter.Op> plan = planOf(id, false, true, s, true, 2);
                List<String> got = replayAt(plan, true, false, 2f);
                List<List<String>> per = new ArrayList<>();
                int at = 0;
                for (int i = 0; i < plan.size(); i++) {
                    int n = glowOracle(plan, i, false, 2).size();
                    per.add(got.subList(at, at + n));
                    at += n;
                }
                for (int i = 0; i < plan.size(); i++) {
                    int next = peerOf(plan, i, 1);
                    if (next < 0 || per.get(i).isEmpty() || per.get(next).isEmpty() || (plan.get(i).colour >>> 24) != (plan.get(next).colour >>> 24)) {
                        continue;
                    }
                    PowerMeter.Op o = plan.get(i);
                    double sign = o.kind == PowerMeter.ARC && o.c < 0 ? -1 : 1;
                    for (int ring = 0; ring < 3; ring++) {
                        double[] mine = glowSpan(o, per.get(i), ring);
                        double[] theirs = glowSpan(plan.get(next), per.get(next), ring);
                        double seam = sign > 0 ? theirs[0] : theirs[1];
                        double eps = 1e-3 * (mine[1] - mine[0]);
                        double mid = (mine[0] + mine[1]) / 2;
                        double want = cover(plan, per, o.group, ring, mid);
                        double before = cover(plan, per, o.group, ring, seam - sign * eps);
                        double after = cover(plan, per, o.group, ring, seam + sign * eps);
                        check(Math.abs(before - want) < 1e-9 && Math.abs(after - want) < 1e-9, "look " + id + " ring " + ring + ": the glow at a seam is " + before + " / " + after + ", mid-piece " + want);
                        pairs++;
                    }
                }
            }
        }
        check(pairs > 300, "seams checked " + pairs);
    }

    /** The alpha at {@code p} along a shape from every piece of {@code group} whose ring {@code ring} copy covers it, one over the other. */
    private static double cover(List<PowerMeter.Op> plan, List<List<String>> per, int group, int ring, double p) {
        double clear = 1;
        for (int j = 0; j < plan.size(); j++) {
            if (plan.get(j).group != group || per.get(j).isEmpty()) {
                continue;
            }
            double[] span = glowSpan(plan.get(j), per.get(j), ring);
            if (p >= span[0] && p <= span[1]) {
                clear *= 1 - span[2];
            }
        }
        return 1 - clear;
    }

    /** D26d 2 (G9, ring order): the bar's band glow is cut to the band grown by the ring's step and drop, and a part's three copies come widest first. */
    private static void glowBarBand() throws Exception {
        PowerBar.Look l = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STYLE, PowerBar.SOLID, SettingsCodec.POWER_SHOW, PowerBar.SHOW_BOTH, SettingsCodec.POWER_STAND, true, SettingsCodec.POWER_TRACK, 100);
        List<String> calls = barDraw(l, false, 400, 40, 0.6, 0, true, false, 2f);
        calls = calls.subList(2, calls.size());
        float[] b = PowerBar.bands(false, 400, 40, 0.6, 0, l.show)[0];
        for (int ring = 0; ring < 3; ring++) {
            // the track's copies, then the band's, each ring's alpha from D26a in order
            int track = alphaOf(calls.get(ring));
            eq((long) Math.round(255 * GLOW_ALPHA[0][ring]), (long) track);
            eq((long) Math.round(255 * GLOW_ALPHA[0][ring]), (long) alphaOf(calls.get(3 + 4 * ring + 2)));
            double g = GLOW_GROW[ring] * 2;
            double dy = ring < 2 ? GLOW_DROP * 2 : 0;
            check(calls.get(3 + 4 * ring).equals("save"), calls.get(3 + 4 * ring));
            String want = "clip " + (b[0] - g) + "," + (b[1] - g + dy) + "," + (b[2] + g) + "," + (b[3] + g + dy);
            check(sameCall(want, calls.get(3 + 4 * ring + 1)), "band clip of ring " + ring + ": wanted <" + want + "> got <" + calls.get(3 + 4 * ring + 1) + ">");
        }
    }

    private static int alphaOf(String call) {
        Matcher m = Pattern.compile(" (-?\\d+)/FILL").matcher(call);
        check(m.find(), call);
        return Integer.parseInt(m.group(1)) >>> 24;
    }

    /** D26d 2 (G18): on the real view, a set() that changes nothing asks for no redraw; a changed value asks for one. Counted as the calls to View.invalidate, which the stub refuses. */
    private static void viewRedraws() throws Exception {
        PowerView view = PowerTests.shell(PowerView.class);
        PowerTests.put(view, "draw", PowerTests.shell(PowerBarDraw.class));
        PowerTests.put(view, "glide", new PowerGlide(new Anim.Clock() {
            @Override
            public long now() {
                return 0;
            }
        }, new PowerGlide.Loop() {
            @Override
            public void start() {
            }

            @Override
            public void stop() {
            }
        }));
        PowerTests.put(view, "density", 2f);
        PowerBar.Look l = look(PowerBar.LOOK_SWEEP, SettingsCodec.POWER_STAND, true, SettingsCodec.POWER_SCREEN_ANALOG, true);
        int[] asked = new int[1];
        for (int i = 0; i < 6; i++) {
            try {
                view.set(l, 480, 336, 0.5, 0, false);
            } catch (RuntimeException e) {
                check(String.valueOf(e.getMessage()).contains("Stub"), "unexpected " + e);
                asked[0]++;
            }
        }
        eq(1, asked[0]);
        try {
            view.set(l, 480, 336, 0.7, 0, false);
            check(false, "a changed value asked for no redraw");
        } catch (RuntimeException e) {
            check(String.valueOf(e.getMessage()).contains("Stub"), "unexpected " + e);
        }
        try {
            view.set(l, 480, 336, 0.7, 0, false);
        } catch (RuntimeException e) {
            check(false, "an unchanged set asked for a redraw: " + e);
        }
    }

    /** D26d 3: with the brake depth source the regen side runs from blue to red; a colour on the way is under 3:1 by day, so it is outlined, in front of its part and after every glow copy. */
    private static void brakeOutline() throws Exception {
        PowerBar.Look l = look(PowerBar.LOOK_SWEEP, SettingsCodec.POWER_STAND, true, SettingsCodec.POWER_COLOUR_MODE, 1, SettingsCodec.POWER_BRAKE, true, SettingsCodec.POWER_REGEN_COLOUR, 1,
                SettingsCodec.POWER_FULL_REGEN, 3);
        int found = 0;
        for (int k = 0; k <= 20; k++) {
            int c = PowerColour.colourAt(l, false, k / 20.0);
            eq(needsOutline(c, false), PowerInk.outlined(c, false));
            found += PowerInk.outlined(c, false) ? 1 : 0;
        }
        check(found > 0, "no brake colour is outlined by day");
        int outlines = 0;
        int[] glows = new int[1];
        for (int k = 1; k <= 20; k++) {
            outlines += replayCase(PowerMeter.plan(l, 480, 336, PowerInk.nightTokens(false, true), 0, k / 20.0, 0, 1f, 0), false, "brake share " + k, glows);
        }
        check(outlines > 0, "no brake part was outlined in a plan");
        // by night the same colours read on the glow
        int night = 0;
        for (int k = 1; k <= 20; k++) {
            night += replayCase(PowerMeter.plan(l, 480, 336, PowerInk.nightTokens(true, true), 0, k / 20.0, 0, 1f, 0), true, "brake night " + k, glows);
        }
        check(night <= outlines, "night outlines more than day");
    }

    /** D26d 5: a framed rectangle (glow, outline and the part) is drawn with the square join; the round join is for flags and text. */
    private static void framedJoin() throws Exception {
        PowerMeter.Op frame = new PowerMeter.Op(PowerMeter.RECT, 0xFF974A83, 5, 5, 60, 20, 0, 0, 2, false, null, 0);
        frame.part = PowerMeter.PART_FILL;
        List<PowerMeter.Op> plan = new ArrayList<>();
        plan.add(frame);
        replayAt(plan, true, false, 2f);
        // three glow copies, the outline, the frame itself
        eq(5, lastRec.rrJoins.size());
        for (Object j : lastRec.rrJoins) {
            eq(android.graphics.Paint.Join.MITER, j);
        }
        eq(android.graphics.Paint.Join.MITER, lastRec.join);
    }

    /** D26e: the pieces of one arc are one arc to the glow: one call per ring over the whole run, in the run's own caps (round where the run is round), so a round end's glow reaches only stroke/2 + g from the end centre. */
    private static void roundRunGlow() throws Exception {
        int runs = 0;
        int roundRuns = 0;
        for (int id : meterIds()) {
            for (double[] s : new double[][] {{0.6, 0}, {0, 0.4}, {1, 1}, {0.85, 0}}) {
                List<PowerMeter.Op> plan = planOf(id, false, true, s, true, 2);
                List<String> got = replayAt(plan, true, false, 2f);
                List<List<String>> per = new ArrayList<>();
                int at = 0;
                for (int i = 0; i < plan.size(); i++) {
                    int n = glowOracle(plan, i, false, 2).size();
                    per.add(got.subList(at, at + n));
                    at += n;
                }
                for (int i = 0; i < plan.size(); i++) {
                    PowerMeter.Op o = plan.get(i);
                    if (o.kind != PowerMeter.ARC || o.group == 0) {
                        continue;
                    }
                    if (peerOf(plan, i, -1) >= 0) {
                        eq(0, per.get(i).size());
                        continue;
                    }
                    int last = i;
                    for (int j = peerOf(plan, i, 1); j >= 0; j = peerOf(plan, j, 1)) {
                        last = j;
                    }
                    double total = plan.get(last).b + plan.get(last).c - o.b;
                    eq(3, per.get(i).size());
                    for (int ring = 0; ring < 3; ring++) {
                        String call = per.get(i).get(ring);
                        String[] p = call.split(" ");
                        double start = Double.parseDouble(p[2]);
                        double sweep = Double.parseDouble(p[3]);
                        String[] tail = p[5].split("/");
                        double g = GLOW_GROW[ring] * 2;
                        double width = Double.parseDouble(tail[2]);
                        eq((long) (glowColour(ring, false, o.colour) >>> 24), (long) (Integer.parseInt(tail[0]) >>> 24));
                        check(Math.abs(width - (o.stroke + 2 * g)) < 1e-3, call);
                        if (o.round) {
                            // no glow point is farther than stroke/2 + g from the arc's end centre: the cap is round and the glow ends where the arc does
                            eq("ROUND", tail[3]);
                            check(Math.abs(start - (o.b - Theme.POWER_METER_UP_DEG)) < 1e-3 && Math.abs(sweep - total) < 1e-3, "a round run's glow is not over the arc's own sweep: " + call);
                            check(width / 2 <= o.stroke / 2 + g + 1e-3, call);
                            roundRuns += ring == 0 ? 1 : 0;
                        } else {
                            eq("BUTT", tail[3]);
                        }
                    }
                    runs++;
                }
            }
        }
        check(runs > 20 && roundRuns > 5, "runs " + runs + " round " + roundRuns);
    }

    /* ------------------------------------------------------------------ D26c Adjust (power-bar D26c, D26f rows A1-A7) */

    private static PowerBar.Look standLook(Object... kv) {
        Object[] all = new Object[kv.length + 2];
        all[0] = SettingsCodec.POWER_STAND;
        all[1] = true;
        System.arraycopy(kv, 0, all, 2, kv.length);
        return look(PowerBar.LOOK_BAR, all);
    }

    /** A1 A2: the label and its sub-line, the Adjust switch under Stand out and the two rows under Adjust, in that order, each by its own rule. */
    private static void adjustRows() throws Exception {
        String src = raw("SettingsActivity");
        int stand = src.indexOf("widgets.toggle(\"Stand out\", \"A soft dark glow around every part so it reads over any background.\"");
        int adjust = src.indexOf("widgets.toggle(\"Adjust\"");
        int glow = src.indexOf("widgets.slider(\"Glow strength\"");
        int outline = src.indexOf("widgets.choice(\"Outline\"");
        check(stand > 0 && adjust > stand && glow > adjust && outline > glow, "the rows are not Stand out, Adjust, Glow strength, Outline in order");
        check(!src.contains("Stand out on the map"), "the old label is still there");
        String page = flat(src);
        check(page.contains("SettingsCodec.POWER_STAND_ADJUST,newWidgets.Value(){@Overridepubliclongget(){returnprefs.powerLook().standAdjust?1:0;}}),powerRule(Applies.Power.STAND_ADJUST));"), "Adjust's rule");
        check(page.contains("SettingsCodec.POWER_STAND_GLOW,Theme.POWER_GLOW_MIN,Theme.POWER_GLOW_MAX,Theme.POWER_GLOW_STEP,"), "the slider's range is Theme's");
        check(page.contains("Theme.POWER_OUTLINE_NAMES,newWidgets.Value(){@Overridepubliclongget(){returnprefs.powerLook().outlineMode;}},false),powerRule(Applies.Power.STAND_ROWS));"), "the outline choice's rule");
        eq(2, count(page, "powerRule(Applies.Power.STAND_ROWS)"));
        eq(Arrays.asList("Off", "Where needed", "Always"), Arrays.asList(Theme.POWER_OUTLINE_NAMES));
        eq(0, Theme.POWER_GLOW_MIN);
        eq(200, Theme.POWER_GLOW_MAX);
        eq(100, Theme.POWER_GLOW_DEFAULT);
        eq(Theme.POWER_OUTLINE_NEEDED, 1);
        // the rules: Adjust shows only while the bar is on the screen and Stand out is on; the rows only while Adjust is on too
        for (boolean floatOn : new boolean[] {false, true}) {
            for (boolean stand1 : new boolean[] {false, true}) {
                for (boolean adj : new boolean[] {false, true}) {
                    PowerBar.Look l = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_FLOAT, floatOn, SettingsCodec.POWER_STAND, stand1, SettingsCodec.POWER_STAND_ADJUST, adj);
                    eq(floatOn && stand1, Applies.powerRow(Applies.Power.STAND_ADJUST, l));
                    eq(floatOn && stand1 && adj, Applies.powerRow(Applies.Power.STAND_ROWS, l));
                }
            }
        }
    }

    /** A3: the strength scales every ring's alpha linearly, 0 draws no glow, 200 clamps at alpha 1; the replay follows the oracle at every step. */
    private static void glowStrength() throws Exception {
        try {
            int[] glows = new int[1];
            for (int pct = Theme.POWER_GLOW_MIN; pct <= Theme.POWER_GLOW_MAX; pct += Theme.POWER_GLOW_STEP) {
                glowTest = pct;
                for (boolean night : new boolean[] {false, true}) {
                    replayCase(planOf(PowerBar.LOOK_SWEEP, night, false, new double[] {0.6, 0.0}, true), night, "strength " + pct, glows);
                    replayCase(planOf(Theme.POWER_LOOK_TAPE, night, true, new double[] {0.6, 0.0}, true), night, "strength " + pct, glows);
                }
                // the bar: the first part's three copies
                PowerBar.Look l = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STYLE, PowerBar.SOLID, SettingsCodec.POWER_STAND, true, SettingsCodec.POWER_TRACK, 100);
                List<String> calls = barDraw(l, false, 400, 40, 0.6, 0, true, false, 2f);
                List<String> glowCalls = new ArrayList<>();
                for (String c : calls.subList(2, calls.size())) {
                    if (c.startsWith("rrect")) {
                        glowCalls.add(c);
                    }
                }
                for (int ring = 0; ring < 3; ring++) {
                    long want = pct == 0 ? -1 : Math.round(255 * Math.min(1, GLOW_ALPHA[0][ring] * pct / 100.0));
                    if (pct == 0) {
                        check(glowCalls.isEmpty() || !isBlackRRect(glowCalls.get(0)), "a glow at strength 0");
                    } else {
                        eq(want, (long) alphaOf(glowCalls.get(ring)));
                    }
                }
            }
            // the named values: linear below, clamped above (day, ring 2 is 0.70)
            glowTest = 50;
            eq((long) Math.round(255 * 0.35), (long) (glowColour(2, false, 0xFFFFFFFF) >>> 24));
            glowTest = 200;
            eq(255L, (long) (glowColour(2, false, 0xFFFFFFFF) >>> 24) & 255L);
            eq((long) Math.round(255 * 0.36), (long) (glowColour(0, false, 0xFFFFFFFF) >>> 24));
            glowTest = 0;
            eq(0, glowOracle(planOf(PowerBar.LOOK_SWEEP, false, false, new double[] {0.6, 0}, true), 0, false, 2).size());
        } finally {
            glowTest = 100;
        }
    }

    /** A4: Off draws no outline, Always outlines every fill and mark, Where needed is D26a's rule; the bar and the meters both. */
    private static void outlineChoice() throws Exception {
        int bad = 0xFF974A83;
        int good = 0xFF00C853;
        try {
            for (int mode = 0; mode <= 2; mode++) {
                outlineTest = mode;
                for (int colour : new int[] {bad, good}) {
                    List<PowerMeter.Op> plan = new ArrayList<>();
                    PowerMeter.Op[] ops = {
                        new PowerMeter.Op(PowerMeter.ARC, colour, 100, 100, 50, 0, 90, 0, 8, false, null, 0),
                        new PowerMeter.Op(PowerMeter.LINE, colour, 10, 10, 60, 10, 0, 0, 4, false, null, 0),
                        new PowerMeter.Op(PowerMeter.CIRCLE, colour, 30, 30, 5, 0, 0, 0, 0, false, null, 0)};
                    ops[0].part = PowerMeter.PART_FILL;
                    ops[1].part = PowerMeter.PART_MARK;
                    ops[2].part = PowerMeter.PART_EMPTY;
                    plan.addAll(Arrays.asList(ops));
                    int outlined = replayCase(plan, false, "mode " + mode, new int[1]);
                    // the empty part is never outlined; the fill and the mark are by the choice
                    eq(mode == 0 ? 0 : mode == 2 ? 2 : colour == bad ? 2 : 0, outlined);
                }
            }
            // the bar: its fills (default colours need none) are outlined only by Always
            PowerBar.Look l = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND, true, SettingsCodec.POWER_STYLE, PowerBar.SOLID);
            int[] counts = new int[3];
            for (int mode = 0; mode <= 2; mode++) {
                outlineTest = mode;
                counts[mode] = barDraw(l, false, 400, 40, 0.6, 0.3, true, false, 2f).size();
            }
            eq(counts[0], counts[1]);
            check(counts[2] > counts[1], "Always draws no more outlines on the bar than Where needed: " + Arrays.toString(counts));
            // and the cells
            PowerBar.Look cells = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND, true, SettingsCodec.POWER_STYLE, PowerBar.SEGMENTED);
            for (int mode = 0; mode <= 2; mode++) {
                outlineTest = mode;
                counts[mode] = barDraw(cells, false, 400, 40, 0.6, 0.3, true, false, 2f).size();
            }
            eq(counts[0], counts[1]);
            check(counts[2] > counts[1], "Always draws no more outlines on the cells: " + Arrays.toString(counts));
        } finally {
            outlineTest = 1;
        }
    }

    /** A5: the keys are look keys in both Resets and the Screen page's; the defaults are 100 % and Where needed; the two values count only while Adjust is on; damaged values are the default. */
    private static void adjustKeys() throws Exception {
        Set<String> reset = new HashSet<>(Arrays.asList(SettingsCodec.RESET_KEYS));
        Set<String> section = PowerTests.powerSection();
        for (String k : new String[] {SettingsCodec.POWER_STAND_ADJUST, SettingsCodec.POWER_STAND_GLOW, SettingsCodec.POWER_STAND_OUTLINE}) {
            check(reset.contains(k) && section.contains(k) && Arrays.asList(SettingsCodec.POWER_KEYS).contains(k), k + " is in both Resets");
            check(flat(raw("SectionKeys")).contains("SettingsCodec." + keyName(k)), k + " is not in the Screen page's section");
        }
        eq("pw_standadj", SettingsCodec.POWER_STAND_ADJUST);
        eq("pw_standglow", SettingsCodec.POWER_STAND_GLOW);
        eq("pw_standline", SettingsCodec.POWER_STAND_OUTLINE);
        PowerBar.Look def = look(PowerBar.LOOK_BAR);
        eq(100, def.glowPct);
        eq(1, def.outlineMode);
        eq(false, def.standAdjust);
        // Adjust off: whatever is stored is ignored
        PowerBar.Look off = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND_GLOW, 50, SettingsCodec.POWER_STAND_OUTLINE, 2);
        eq(100, off.glowPct);
        eq(1, off.outlineMode);
        // Adjust on: read, off-grid and out-of-range are the defaults
        PowerBar.Look on = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_GLOW, 50, SettingsCodec.POWER_STAND_OUTLINE, 2);
        eq(50, on.glowPct);
        eq(2, on.outlineMode);
        eq(200, look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_GLOW, 200).glowPct);
        eq(0, look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_GLOW, 0).glowPct);
        eq(100, look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_GLOW, 210).glowPct);
        eq(100, look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_GLOW, 55).glowPct);
        eq(100, look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_GLOW, "x").glowPct);
        eq(1, look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_OUTLINE, 3).outlineMode);
        eq(1, look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_OUTLINE, -1).outlineMode);
        // a Reset (the keys taken out) is the default look
        Map<String, Object> m = stored(SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_GLOW, 50, SettingsCodec.POWER_STAND_OUTLINE, 2);
        for (String k : SettingsCodec.RESET_KEYS) {
            m.remove(k);
        }
        check(PowerBar.look(m).sameAs(PowerBar.look(new HashMap<String, Object>())), "a Reset is not the default look");
    }

    private static String keyName(String key) throws Exception {
        for (java.lang.reflect.Field f : SettingsCodec.class.getDeclaredFields()) {
            if (f.getType() == String.class && java.lang.reflect.Modifier.isStatic(f.getModifiers()) && key.equals(f.get(null)) && f.getName().startsWith("POWER_STAND")) {
                return f.getName();
            }
        }
        throw new AssertionError(key);
    }

    /** A6 A7: a change of either value reaches the look's comparison and the draw's, so an open window redraws; the HUD draws and reads none of it. */
    private static void adjustPlaces() throws Exception {
        PowerBar.Look a = look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_GLOW, 100);
        check(!a.sameAs(look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_GLOW, 150)), "the strength does not reach sameAs");
        check(!a.sameAs(look(PowerBar.LOOK_BAR, SettingsCodec.POWER_STAND_ADJUST, true, SettingsCodec.POWER_STAND_OUTLINE, 0)), "the outline does not reach sameAs");
        PowerBarDraw draw = PowerTests.shell(PowerBarDraw.class);
        PowerBar.Look l = look(PowerBar.LOOK_SWEEP, SettingsCodec.POWER_STAND, true);
        draw.meter(true, false, 0);
        draw.stand(true, 2f, 100, 1);
        draw.place(0, Theme.ITEM_OPACITY_DEFAULT, l.hudLook);
        check(draw.set(l, false, 480, 336, 0.5, 0), "the first set must draw");
        draw.meter(true, false, 0);
        draw.stand(true, 2f, 100, 1);
        check(!draw.set(l, false, 480, 336, 0.5, 0), "unchanged: no redraw");
        draw.meter(true, false, 0);
        draw.stand(true, 2f, 150, 1);
        check(draw.set(l, false, 480, 336, 0.5, 0), "a new strength did not redraw");
        draw.meter(true, false, 0);
        draw.stand(true, 2f, 150, 2);
        check(draw.set(l, false, 480, 336, 0.5, 0), "a new outline choice did not redraw");
        // the screen view passes both from the look; the HUD classes know neither
        check(flat(code("PowerView")).contains("draw.stand(next.stand,density,next.glowPct,next.outlineMode);"), "the screen view passes the look's values");
        for (String name : new String[] {"HudView", "HudWindow", "HudLayout", "PowerHud", "PowerPreview", "LayoutCanvas"}) {
            String c = code(name);
            for (String banned : new String[] {"glowPct", "outlineMode", "standAdjust", "POWER_GLOW", "POWER_OUTLINE", "POWER_STAND"}) {
                check(!c.contains(banned), name + " reads " + banned);
            }
        }
        // a draw never told (the HUD's) has no glow whatever the look says: the replay with the effect off is the plain one at any strength
        try {
            glowTest = 200;
            outlineTest = 2;
            for (int id : new int[] {PowerBar.LOOK_SWEEP, Theme.POWER_LOOK_TAPE}) {
                List<PowerMeter.Op> plan = planOf(id, true, true, new double[] {0.6, 0}, false);
                List<String> want = new ArrayList<>();
                for (PowerMeter.Op o : plan) {
                    want.addAll(Arrays.asList(PowerTests.expected(o).split("\\|")));
                }
                eq(want, replayAt(plan, false, true, 2f));
            }
        } finally {
            glowTest = 100;
            outlineTest = 1;
        }
    }
}
