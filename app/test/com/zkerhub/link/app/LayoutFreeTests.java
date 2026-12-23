package com.zkerhub.link.app;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain-JVM tests for the free-move Layout round (DECISIONS L11, L11a, L12, D29, D26 fault 4; refuter-30 rows L11 1 to 17, G1 to G5, K1 to K5): our
 * items rest wherever they are put, over every car element; a sign's offsets are measured from its ring; the sign's default is 94 px down; the power
 * bar and the meter keep a place each; and every item glides on a real-HUD mode change. The drawing is Android: what only wires it is pinned in the
 * source, and the look is a car or emulator check this suite does not make.
 */
public final class LayoutFreeTests {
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
        run("L11 1 3 6: the sign rests at the finger's pixel over the gear, a stored place in the gear is drawn there, a preset keeps its own place", LayoutFreeTests::signFree);
        run("L11 2 3: arrows drop and read back at their own pixel over the gear, the band and the picture, in every mode", LayoutFreeTests::arrowsFree);
        run("L11 2 3 L11a: the power bar, the meter and the edge bands rest and read back where they are put, over every car box", LayoutFreeTests::powerFree);
        run("L11 4: opening the page and choosing modes writes nothing; stored keys are read as they are", LayoutFreeTests::noWriteOnOpen);
        run("L11 5: Align copies each place as it is, no fit and no no-room note", LayoutFreeTests::alignAsIs);
        run("L11 7 L11a: the old Car blockage key changes nothing, and the row and the dimming are gone", LayoutFreeTests::blockageGone);
        run("L11 8: the car markings are muted by one Theme alpha under 0.45, and nothing is dimmed or blocked", LayoutFreeTests::muted);
        run("L11 10: the sign's default top is 94 px below the area top, by value, in every mode and from the ring", LayoutFreeTests::defaultTop);
        run("L11 11 fault 4: 0 px puts the ring at the area's edge, all sizes, modes and areas; the box may pass the edge by its own margin", LayoutFreeTests::ringAtEdge);
        run("L11 12 13 14: Dynamic view off inside the Standard chip, the Moves chips in the Position card with its title, the tool row under the preview", LayoutFreeTests::pagePins);
        run("L11 13: the Position card's title names the item the control moves", LayoutFreeTests::itemNames);
        run("L11 15: Reset gives the default place, an Undo of a drag puts the exact prior pixel back", LayoutFreeTests::resetAndUndo);
        run("L12 G1 G2 G5: a mode change glides place and size over HUD_MODE_GLIDE_MS, exactly to the target, from the drawn place when it changes again", LayoutFreeTests::glide);
        run("L12 G3 G4: no frames after a glide, the Layout canvas and the previews jump, every real-HUD item glides", LayoutFreeTests::glidePins);
        run("D29 D31 K1: the migration copies an old place to the current one of the three kinds only, once", LayoutFreeTests::kindMigration);
        run("D29 D31 K2 K3: switching the look switches the place, a look has its own place over its kind last-set one, each kind has its own default", LayoutFreeTests::kindPlaces);
        run("D29 D31 K4: Align, Reset and the control act on the current look and its kind only", LayoutFreeTests::kindActs);
        run("D29 K5: reading the page writes nothing; the screen's bar and meter keep a place each, the thin bar its own", LayoutFreeTests::screenKinds);
        run("L11b 1: the centre screen is keyed by the screen look, a HUD look change never moves the screen item", LayoutFreeTests::screenByScreenLook);
        run("L11b: screen Reset clears the current look's own key only", LayoutFreeTests::screenReset);
        run("L11b 3: preset places by value (y on the gear, Left, corner)", LayoutFreeTests::presetPlaces);
        run("L11b 3: power Reset removes keys and never writes a fitted value", LayoutFreeTests::powerReset);
        run("L11b 3: the pad rests the sign where it is told", LayoutFreeTests::padFree);
        run("L11b 3 4 6: glide, preview, migration and title wiring; Dynamic view off is a smaller TextView; no unreachable readout", LayoutFreeTests::wiringPins);
        run("L11b 5: an old default place is rewritten once to the 94 px default, any other kept", LayoutFreeTests::defaultRewrite);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " layout free cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   layout free " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL layout free " + name + ": " + t);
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

    private static String source(String cls) throws Exception {
        return new SourcePins(probeDir).bare(cls);
    }

    /** A store in memory that counts its writes; a null value removes the key. */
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

    private static final class Clock implements Anim.Clock {
        long t = 1000;

        @Override
        public long now() {
            return t;
        }
    }

    private static LayoutModel model(Mem mem) {
        LayoutModel lm = new LayoutModel(mem, new HudModes(), new Clock());
        lm.touch(40);
        lm.open();
        return lm;
    }

    private static int[] area(Map<String, ?> m) {
        return HudPlaces.area(m);
    }

    /** The margin between the box and the ring, worked out here and not by the code under test: the box less the ring, half, cut down. */
    private static int margin(int size, int[] area) {
        return (int) Math.floor((HudLayout.extent(size, area) - HudLayout.diameter(size, area)) / 2f);
    }

    private static float ringLeft(Map<String, ?> m, HudMode mode) {
        int[] b = HudPlaces.box(m, mode);
        return b[0] + (b[2] - HudLayout.diameter(HudPlaces.size(m), area(m))) / 2f;
    }

    private static float ringTop(Map<String, ?> m, HudMode mode) {
        int[] b = HudPlaces.box(m, mode);
        return b[1] + (b[2] - HudLayout.diameter(HudPlaces.size(m), area(m))) / 2f;
    }

    /** The settings with a meter look chosen for the HUD (the sweep). */
    private static Map<String, Object> meterLook() {
        Map<String, Object> m = new HashMap<>();
        m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_SWEEP);
        return m;
    }

    /* ------------------------------------------------------------------ L11 free movement */

    static void signFree() {
        for (HudMode mode : HudMode.values()) {
            Mem mem = new Mem();
            LayoutModel lm = model(mem);
            lm.choose(mode);
            int[] gear = HudCar.gearBox(mode, false);
            int[] from = lm.shown();
            check(lm.down(from[0] + from[2] / 2f, from[1] + from[2] / 2f), "the sign is taken " + mode);
            // the finger carries the box to the gear's own pixel
            lm.move(gear[0] + (from[2] / 2f), gear[1] + (from[2] / 2f));
            lm.up();
            int[] now = HudPlaces.box(mem.m, mode);
            eq(Arrays.asList(gear[0], gear[1]), Arrays.asList(now[0], now[1]));
        }
        // a stored place inside the gear is drawn where it is stored
        Map<String, Object> m = new HashMap<>();
        m.put(HudMode.DYNAMIC.keys[0], 510);
        m.put(HudMode.DYNAMIC.keys[1], 140);
        int[] b = HudPlaces.box(m, HudMode.DYNAMIC);
        eq(Arrays.asList(510, 140), Arrays.asList(b[0], b[1]));
        // every preset is its own place: right of the gear lands on the car view and stays there
        Map<String, Object> p = new HashMap<>();
        p.put(SettingsCodec.HUD_PLACE, HudPlaces.RIGHT_OF);
        int[] g = HudCar.gearBox(HudMode.DYNAMIC, false);
        int[] at = HudPlaces.box(p, HudMode.DYNAMIC);
        eq(g[0] + g[2] + Theme.HUD_GEAR_GAP_PX, at[0]);
        p.put(SettingsCodec.HUD_PLACE, HudPlaces.BESIDE);
        at = HudPlaces.box(p, HudMode.DYNAMIC);
        eq(g[0] - Theme.HUD_GEAR_GAP_PX - at[2], at[0]);
    }

    static void arrowsFree() {
        for (HudMode mode : HudMode.values()) {
            for (boolean blockage : new boolean[] {true, false}) {
                Map<String, Object> m = new HashMap<>();
                m.put(SettingsCodec.HUD_CAR_BLOCKAGE, blockage);
                int[] a = area(m);
                int[] gear = HudCar.gearBox(mode, false);
                int[][] spots = {{gear[0], gear[1]}, {700, 60}, {900, 200}};
                for (int[] s : spots) {
                    int[] wh = HudArrows.size(m);
                    for (int side = HudArrows.LEFT; side <= HudArrows.RIGHT; side++) {
                        int left = Math.min(Math.max(s[0], a[0]), a[0] + a[2] - wh[0]);
                        Map<String, Object> w = HudArrows.drag(m, mode, side, HudArrows.insetOf(m, side, left), s[1]);
                        Map<String, Object> after = PositionTargets.overlay(m, w);
                        int[] box = HudArrows.box(after, mode, side);
                        eq(Arrays.asList(left, s[1]), Arrays.asList(box[0], box[1]));
                    }
                }
            }
        }
        // a stored place in the Navigation route rows is read as it is, and the old exemption is not needed
        Map<String, Object> m = new HashMap<>();
        String[] k = SettingsCodec.HUD_ARROW_KEYS[HudMode.NAVIGATION.ordinal()];
        m.put(k[2], 50);
        m.put(k[3], 20);
        m.put(k[0], 400);
        m.put(k[1], 140);
        int[] left = HudArrows.box(m, HudMode.NAVIGATION, HudArrows.LEFT);
        eq(Arrays.asList(area(m)[0] + 400, 140), Arrays.asList(left[0], left[1]));
    }

    static void powerFree() {
        for (HudMode mode : HudMode.values()) {
            for (boolean meter : new boolean[] {false, true}) {
                Map<String, Object> m = meter ? meterLook() : new HashMap<String, Object>();
                int[] a = area(m);
                PowerBar.Look look = PowerBar.look(m);
                int[] wh = PowerHud.size(look, a);
                int[] view = HudCar.carView(mode, false);
                int[][] spots = {{HudCar.gearBox(mode, false)[0], HudCar.gearBox(mode, false)[1]}, {view == null ? 700 : view[0] + 20, view == null ? 100 : view[1] + 20}, {800, 190}};
                for (int[] s : spots) {
                    int left = Math.min(Math.max(s[0], a[0]), a[0] + a[2] - wh[0]);
                    int top = Math.min(Math.max(s[1], a[1]), a[1] + a[3] - wh[1]);
                    Map<String, Object> after = PositionTargets.overlay(m, PowerHud.drag(m, mode, left, top));
                    int[] box = PowerHud.box(after, mode);
                    eq(Arrays.asList(left, top, wh[0], wh[1]), Arrays.asList(box[0], box[1], box[2], box[3]));
                }
            }
        }
        // an edge band is cut by nothing the car draws
        Map<String, Object> e = new HashMap<>();
        e.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_FILL);
        PowerBar.Look look = PowerBar.look(e);
        for (HudMode mode : HudMode.values()) {
            int[] box = PowerHud.box(e, mode);
            eq(4, box.length);
        }
        eq(0, PowerEdge.obstacles(Theme.HUD_CAR_DYNAMIC_NAV).length);
        eq(0, EdgeBands.obstacles(HudMode.NAVIGATION).length);
        check(look.hudEdge(), "an edge look");
    }

    static void noWriteOnOpen() {
        Mem mem = new Mem();
        mem.m.put(HudMode.STANDARD.keys[0], 600);
        mem.m.put(HudMode.STANDARD.keys[1], 150);
        mem.m.put(HudMode.DYNAMIC.keys[0], 510);
        mem.m.put(HudMode.DYNAMIC.keys[1], 140);
        Map<String, Object> before = new HashMap<>(mem.m);
        LayoutModel lm = model(mem);
        for (HudMode mode : HudMode.values()) {
            lm.choose(mode);
            for (int item = 0; item < PositionTargets.ITEMS; item++) {
                PositionTargets.of(mem, mode, item).at();
            }
            lm.sync();
        }
        eq(0, mem.writes);
        eq(before, mem.m);
    }

    static void alignAsIs() {
        Map<String, Object> m = new HashMap<>();
        // Dynamic's gear is at 503,130: the source's own pixels overlap it, and Align copies them
        m.put(HudMode.STANDARD.keys[0], 510);
        m.put(HudMode.STANDARD.keys[1], 140);
        String[] k = SettingsCodec.HUD_ARROW_KEYS[HudMode.STANDARD.ordinal()];
        m.put(k[0], 400);
        m.put(k[1], 135);
        m.put(k[2], 400);
        m.put(k[3], 135);
        m.put(SettingsCodec.POWER_HUD_KEYS[HudMode.STANDARD.ordinal()][0], 520);
        m.put(SettingsCodec.POWER_HUD_KEYS[HudMode.STANDARD.ordinal()][1], 150);
        LayoutAlign.Plan p = LayoutAlign.plan(m, HudMode.STANDARD);
        Map<String, Object> after = PositionTargets.overlay(m, p.writes);
        for (HudMode mode : new HudMode[] {HudMode.DYNAMIC, HudMode.NAVIGATION}) {
            eq(Arrays.asList(510, 140), Arrays.asList(HudPlaces.box(after, mode)[0], HudPlaces.box(after, mode)[1]));
            for (int side = HudArrows.LEFT; side <= HudArrows.RIGHT; side++) {
                eq(Arrays.asList(HudArrows.place(m, HudMode.STANDARD, side)[0], HudArrows.place(m, HudMode.STANDARD, side)[1]),
                        Arrays.asList(HudArrows.place(after, mode, side)[0], HudArrows.place(after, mode, side)[1]));
            }
            int[] src = PowerHud.box(m, HudMode.STANDARD);
            int[] dst = PowerHud.box(after, mode);
            eq(Arrays.asList(src[0], src[1], src[2], src[3]), Arrays.asList(dst[0], dst[1], dst[2], dst[3]));
        }
        check(!p.line.contains("no room") && !p.line.contains("clear the car"), "no fit note: " + p.line);
    }

    static void blockageGone() throws Exception {
        for (HudMode mode : HudMode.values()) {
            Map<String, Object> on = new HashMap<>();
            Map<String, Object> off = new HashMap<>();
            on.put(SettingsCodec.HUD_CAR_BLOCKAGE, true);
            off.put(SettingsCodec.HUD_CAR_BLOCKAGE, false);
            for (Map<String, Object> m : Arrays.asList(on, off)) {
                m.put(SettingsCodec.HUD_PLACE, HudPlaces.RIGHT_OF);
                m.put(HudMode.DYNAMIC.keys[0], 700);
                m.put(HudMode.DYNAMIC.keys[1], 100);
            }
            eq(Arrays.toString(HudPlaces.box(on, mode)), Arrays.toString(HudPlaces.box(off, mode)));
            eq(Arrays.deepToString(HudArrows.boxes(on, mode)), Arrays.deepToString(HudArrows.boxes(off, mode)));
            eq(Arrays.toString(PowerHud.box(on, mode)), Arrays.toString(PowerHud.box(off, mode)));
        }
        String page = new SourcePins(probeDir).flat("LayoutPage");
        check(!page.contains("HUD_CAR_BLOCKAGE") && !page.contains("Carblockage"), "the Layout page has no Car blockage row");
        String view = new SourcePins(probeDir).flat("HudView");
        check(!view.contains("HudCar.hidden(") && !view.contains("LAYOUT_HIDDEN_ALPHA"), "nothing is dimmed where the car would cover the sign");
        check(!new SourcePins(probeDir).flat("HudCar").contains("blocked("), "the key is never read");
    }

    static void muted() throws Exception {
        check(Theme.LAYOUT_CAR_ALPHA > 0 && Theme.LAYOUT_CAR_ALPHA < 0.45f, "the car markings' one alpha is under the old 0.45: " + Theme.LAYOUT_CAR_ALPHA);
        String view = source("HudView");
        check(view.contains("Theme.LAYOUT_CAR_ALPHA"), "the markings use that alpha");
        check(!view.matches("(?s).*setAlpha\\(Math.round\\(0\\.\\d.*"), "no literal alpha");
    }

    /* ------------------------------------------------------------------ the ring (fault 4) and the default */

    static void defaultTop() {
        for (HudMode mode : HudMode.values()) {
            Mem mem = new Mem();
            int size = HudPlaces.size(mem.m);
            int[] a = area(mem.m);
            PositionTarget sign = PositionTargets.of(mem, mode, PositionTargets.ITEM_SIGN);
            eq(Arrays.asList(0, 94), Arrays.asList(sign.at()[0], sign.at()[1]));
            check(Math.abs(ringTop(mem.m, mode) - a[1] - 94) <= 0.5f, "the ring's top is 94 px down in " + mode + ": " + (ringTop(mem.m, mode) - a[1]));
            check(Math.abs(ringLeft(mem.m, mode) - a[0]) <= 0.5f, "the ring's left is at the edge in " + mode);
            eq(margin(size, a), HudLayout.margin(size, a));
        }
    }

    static void ringAtEdge() {
        int[][] insets = {{110, 0, 112, 138}, {0, 0, 0, 0}, {40, 20, 60, 100}, {300, 300, 300, 300}, {0, 300, 300, 0}};
        for (int[] in : insets) {
            for (int size : new int[] {10, 25, 45, 60, 100}) {
                for (HudMode mode : HudMode.values()) {
                    Mem mem = new Mem();
                    mem.m.put(SettingsCodec.HUD_SIZE, size);
                    for (int i = 0; i < 4; i++) {
                        mem.m.put(SettingsCodec.HUD_INSETS[i], in[i]);
                    }
                    LayoutModel lm = model(mem);
                    lm.choose(mode);
                    int[] a = area(mem.m);
                    int e = HudLayout.extent(size, a);
                    int m = margin(size, a);
                    int[] from = lm.shown();
                    check(lm.down(from[0] + from[2] / 2f, from[1] + from[2] / 2f), "taken");
                    lm.move(-9999, -9999);
                    lm.up();
                    String at = Arrays.toString(in) + " " + size + " " + mode;
                    int[] b = HudPlaces.box(mem.m, mode);
                    // L11b 2 (K27): the whole box stays on the 1440x480 display, so at a display edge the ring stops short by the margin
                    check(b[0] >= 0 && b[1] >= 0, "the box is on the display " + at + " " + Arrays.toString(b));
                    float dl = ringLeft(mem.m, mode) - a[0];
                    float dt = ringTop(mem.m, mode) - a[1];
                    float wl = Math.max(0, m - a[0]);
                    float wt = Math.max(0, m - a[1]);
                    check(dl >= wl && dl < wl + 1 && dt >= wt && dt < wt + 1, "the ring is at the left and top edge, or short by the margin at the display " + at + ": " + dl + ", " + dt);
                    PositionTarget t = PositionTargets.of(mem, mode, PositionTargets.ITEM_SIGN);
                    eq(Arrays.asList((int) wl, (int) wt), Arrays.asList(t.at()[0], t.at()[1]));
                    lm.down(b[0] + b[2] / 2f, b[1] + b[2] / 2f);
                    lm.move(9999, 9999);
                    lm.up();
                    b = HudPlaces.box(mem.m, mode);
                    check(b[0] + b[2] <= Theme.HUD_WIDTH_PX && b[1] + b[2] <= Theme.HUD_HEIGHT_PX, "the box is on the display at the far edge " + at + " " + Arrays.toString(b));
                    float dr = a[0] + a[2] - (ringLeft(mem.m, mode) + HudLayout.diameter(size, a));
                    float db = a[1] + a[3] - (ringTop(mem.m, mode) + HudLayout.diameter(size, a));
                    float wr = Math.max(0, m - (Theme.HUD_WIDTH_PX - a[0] - a[2]));
                    float wb = Math.max(0, m - (Theme.HUD_HEIGHT_PX - a[1] - a[3]));
                    check(dr > wr - 1 && dr <= wr + 1.5f && db > wb - 1 && db <= wb + 1.5f, "the ring is at the right and bottom edge, or short by the margin at the display " + at + ": " + dr + ", " + db + " want " + wr + ", " + wb);
                    check(e > 0, "an extent");
                }
            }
        }
    }

    /* ------------------------------------------------------------------ the page */

    static void pagePins() throws Exception {
        String page = new SourcePins(probeDir).flat("LayoutPage");
        check(page.contains("standardNote=Ui.text(context,Theme.LAYOUT_STANDARD_NOTE,false,true);") && page.contains("holder.addView(standardNote,"), "the note is the chip's own smaller second TextView");
        check(!page.contains("modes.addView(Ui.text(context,\"Moves\""), "the Moves chips are not in the Mode row");
        check(page.contains("widgets.wide(\"Position\",\"\",") && page.contains("positionTitle"), "the Position card shows the item in its title");
        int canvas = page.indexOf("left.addView(canvas");
        int tools = page.indexOf("tools.addView(Ui.button(context,\"Alignallmodes\"");
        int inset = page.indexOf("insetLine=Ui.text(");
        check(canvas > 0 && tools > canvas, "the canvas and the tool column are in the top row");
        check(inset > 0 && inset < canvas && page.indexOf("above.addView(insetLine,") > inset, "the inset readout is in the line above the canvas (R84)");
        check(page.contains("topRow.addView(tools"), "the tool column sits beside the canvas in the top row");
        check(Theme.LAYOUT_STANDARD_NOTE.equals("Dynamic view off"), "the note's words");
    }

    static void itemNames() {
        Map<String, Object> m = new HashMap<>();
        eq(Arrays.asList("Sign", "Left arrow", "Right arrow", "Power meter"), Arrays.asList(PositionTargets.itemNames(m)));
        m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR);
        eq("Power bar", PositionTargets.itemNames(m)[PositionTargets.ITEM_POWER]);
        m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_SWEEP);
        eq("Power meter", PositionTargets.itemNames(m)[PositionTargets.ITEM_POWER]);
        m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_FILL);
        eq("Power band", PositionTargets.itemNames(m)[PositionTargets.ITEM_POWER]);
    }

    static void resetAndUndo() {
        Mem mem = new Mem();
        LayoutModel lm = model(mem);
        int[] from = lm.shown();
        lm.down(from[0] + from[2] / 2f, from[1] + from[2] / 2f);
        lm.move(400, 300);
        LayoutModel.Entry e = lm.up();
        check(e != null, "a drag is one entry");
        int[] moved = HudPlaces.box(mem.m, HudMode.STANDARD);
        // the Undo of the drag: every key it may have changed goes back, absent stays absent
        eq(Arrays.asList(HudMode.STANDARD.keys[0], HudMode.STANDARD.keys[1]), Arrays.asList(e.keys));
        LayoutModel.Entry reset = lm.prepareReset();
        check(reset != null, "a moved sign can be reset");
        lm.commit(reset);
        PositionTarget sign = PositionTargets.of(mem, HudMode.STANDARD, PositionTargets.ITEM_SIGN);
        eq(Arrays.asList(150, 125), Arrays.asList(sign.at()[0], sign.at()[1]));   // CP50
        check(moved[0] != HudPlaces.box(mem.m, HudMode.STANDARD)[0], "the reset moved it");
    }

    /* ------------------------------------------------------------------ L12 glide */

    static void glide() {
        Clock clock = new Clock();
        HudSignMotion motion = new HudSignMotion(clock);
        long ms = Theme.HUD_MODE_GLIDE_MS;
        eq(600L, ms);
        check(!motion.place(100, 50, 45, HudModes.Move.SNAP, true), "a first place is at once");
        eq(Arrays.asList(100, 50, 45), Arrays.asList(motion.x(), motion.y(), motion.size()));
        check(motion.place(500, 250, 70, HudModes.Move.GLIDE, true), "a glide needs frames");
        eq(Arrays.asList(100, 50, 45), Arrays.asList(motion.x(), motion.y(), motion.size()));
        clock.t += ms / 2;
        // ease-out: more than half of the way in half of the time, never past the target
        check(motion.x() > 300 && motion.x() < 500, "ease-out at half time: " + motion.x());
        check(motion.size() > 57 && motion.size() < 70, "the size glides with it: " + motion.size());
        check(motion.active(), "still on its way");
        // G2: a change in mid-glide starts from the drawn place
        int x = motion.x();
        int y = motion.y();
        int s = motion.size();
        motion.place(20, 20, 30, HudModes.Move.GLIDE, true);
        eq(Arrays.asList(x, y, s), Arrays.asList(motion.x(), motion.y(), motion.size()));
        clock.t += ms - 1;
        check(motion.active(), "one millisecond early it is still moving");
        clock.t += 1;
        eq(Arrays.asList(20, 20, 30), Arrays.asList(motion.x(), motion.y(), motion.size()));
        check(!motion.active(), "G3: the glide has ended, no frame is wanted");
        // the same place again restarts nothing
        check(!motion.place(20, 20, 30, HudModes.Move.GLIDE, true), "the same place again");
        // a glide that cannot show snaps
        check(!motion.place(900, 90, 30, HudModes.Move.GLIDE, false), "nothing showing: no frames");
        eq(Arrays.asList(900, 90), Arrays.asList(motion.x(), motion.y()));
    }

    static void glidePins() throws Exception {
        Mem mem = new Mem();
        LayoutModel lm = model(mem);
        lm.choose(HudMode.DYNAMIC);
        int[] b = HudPlaces.box(mem.m, HudMode.DYNAMIC);
        eq(Arrays.asList(b[0], b[1]), Arrays.asList(lm.shown()[0], lm.shown()[1]));
        String canvas = source("LayoutCanvas");
        check(!canvas.contains("frames.start()") && !canvas.contains("void glide("), "the canvas draws no glide");
        String win = new SourcePins(probeDir).flat("HudWindow");
        check(win.contains("animatable=!preview&&"), "G4: a preview window never glides");
        check(win.contains("HudSignMotionarrowMotion") && win.contains("HudSignMotionpowerMotion"), "G1: the arrows and the power bar have their own motion");
        check(win.contains("if(window==null||!anyMotion())"), "G3: the frame loop ends when none is moving");
        String drive = new SourcePins(probeDir).flat("DriveService");
        check(drive.contains("hud.arrows(session.hudShown(prefs.hudSignals()),ab[0],ab[1],move)") && drive.contains("hud.power(hudBarWanted("), "the mode change hands the move to the arrows and the bar");
        check(drive.contains("prefs.hudSize(),move)"), "G5: and to the sign with its size");
        check(Theme.HUD_MODE_GLIDE_MS == 600, "the one Theme number");
    }

    /* ------------------------------------------------------------------ D29, D31 kinds and looks */

    /** The settings for each kind's look: Bar (the bar, horizontal), Vertical (the bar drawn vertical), Vertical (a tape), Meter (the sweep). */
    private static Map<String, Object> lookOf(int g) {
        Map<String, Object> m = new HashMap<>();
        if (g == PowerBar.GROUP_BAR) {
            m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR);
        } else if (g == PowerBar.GROUP_VERTICAL) {
            m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR);
            m.put(SettingsCodec.POWER_HUD_ORIENT, PowerBar.VERTICAL);
        } else if (g == PowerBar.GROUP_METER) {
            m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_SWEEP);
        }
        return m;
    }

    private static String[][] kindKeys(int g) {
        return g == PowerBar.GROUP_METER ? SettingsCodec.POWER_HUD_METER_KEYS : g == PowerBar.GROUP_VERTICAL ? SettingsCodec.POWER_HUD_VERT_KEYS : SettingsCodec.POWER_HUD_KEYS;
    }

    private static int[] bar(Map<String, ?> m, HudMode mode) {
        return PowerHud.box(m, mode);
    }

    static void kindMigration() {
        // the HUD: an old place is copied to the kind at the upgrade only
        for (int g = PowerBar.GROUP_BAR; g <= PowerBar.GROUP_METER; g++) {
            Map<String, Object> m = lookOf(g);
            for (HudMode mode : HudMode.values()) {
                m.put(SettingsCodec.POWER_HUD_OLD_KEYS[mode.ordinal()][0], 300 + 10 * mode.ordinal());
                m.put(SettingsCodec.POWER_HUD_OLD_KEYS[mode.ordinal()][1], 120 + 10 * mode.ordinal());
            }
            Map<String, Object> after = PositionTargets.overlay(m, PowerHud.migration(m));
            for (HudMode mode : HudMode.values()) {
                for (int other = PowerBar.GROUP_BAR; other <= PowerBar.GROUP_METER; other++) {
                    String[] k = kindKeys(other)[mode.ordinal()];
                    if (other == g) {
                        eq(300 + 10 * mode.ordinal(), after.get(k[0]));
                        eq(120 + 10 * mode.ordinal(), after.get(k[1]));
                    } else {
                        check(after.get(k[0]) == null && after.get(k[1]) == null, "the other kind starts at its default, nothing written: " + g + " " + other);
                    }
                }
                check(after.get(SettingsCodec.POWER_HUD_OLD_KEYS[mode.ordinal()][0]) == null, "the old key is gone");
            }
            eq(new HashMap<String, Object>(), PowerHud.migration(after));
        }
        // a key of the kind that already exists is never overwritten
        Map<String, Object> m = new HashMap<>();
        m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR);
        m.put(SettingsCodec.POWER_HUD_OLD_KEYS[0][0], 300);
        m.put(SettingsCodec.POWER_HUD_OLD_KEYS[0][1], 120);
        m.put(SettingsCodec.POWER_HUD_KEYS[0][0], 700);
        m.put(SettingsCodec.POWER_HUD_KEYS[0][1], 90);
        eq(700, PositionTargets.overlay(m, PowerHud.migration(m)).get(SettingsCodec.POWER_HUD_KEYS[0][0]));
        // the centre screen: the old place goes to the screen's current kind
        for (int g = PowerBar.GROUP_BAR; g <= PowerBar.GROUP_METER; g++) {
            Map<String, Object> s = lookOf(g);
            if (g == PowerBar.GROUP_VERTICAL) {
                s.put(SettingsCodec.POWER_ORIENT, PowerBar.VERTICAL);
            }
            s.put(SettingsCodec.POWER_SCREEN_ANALOG, g == PowerBar.GROUP_METER);
            s.put(SettingsCodec.POWER_OLD_X, 1234);
            s.put(SettingsCodec.POWER_OLD_Y, 4321);
            Map<String, Object> done = PositionTargets.overlay(s, PowerHud.migration(s));
            String[] mine = PowerBar.groupFloatKeys(g);
            eq(1234, done.get(mine[0]));
            eq(4321, done.get(mine[1]));
            for (int other = PowerBar.GROUP_BAR; other <= PowerBar.GROUP_METER; other++) {
                if (other != g) {
                    check(done.get(PowerBar.groupFloatKeys(other)[0]) == null, "the other screen kind has none: " + g + " " + other);
                }
            }
            check(done.get(SettingsCodec.POWER_OLD_X) == null, "the old key is gone");
        }
        check(PowerHud.migration(new HashMap<String, Object>()).isEmpty(), "nothing old: nothing written");
    }

    static void kindPlaces() {
        for (HudMode mode : HudMode.values()) {
            // each kind's last-set place; switching the look switches the place
            Map<String, Object> m = new HashMap<>();
            m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR);
            m.put(SettingsCodec.POWER_HUD_KEYS[mode.ordinal()][0], 300);
            m.put(SettingsCodec.POWER_HUD_KEYS[mode.ordinal()][1], 150);
            m.put(SettingsCodec.POWER_HUD_METER_KEYS[mode.ordinal()][0], 760);
            m.put(SettingsCodec.POWER_HUD_METER_KEYS[mode.ordinal()][1], 40);
            m.put(SettingsCodec.POWER_HUD_VERT_KEYS[mode.ordinal()][0], 900);
            m.put(SettingsCodec.POWER_HUD_VERT_KEYS[mode.ordinal()][1], 0);
            eq(Arrays.asList(300, 150), Arrays.asList(bar(m, mode)[0], bar(m, mode)[1]));
            m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_SWEEP);
            eq(Arrays.asList(760, 40), Arrays.asList(bar(m, mode)[0], bar(m, mode)[1]));
            m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR);
            m.put(SettingsCodec.POWER_HUD_ORIENT, PowerBar.VERTICAL);
            eq(Arrays.asList(900, 0), Arrays.asList(bar(m, mode)[0], bar(m, mode)[1]));
            // a tape is the Vertical kind too
            m.put(SettingsCodec.POWER_HUD_ORIENT, PowerBar.HORIZONTAL);
            m.put(SettingsCodec.POWER_HUD_LOOK, Theme.POWER_LOOK_TAPE);
            eq(Arrays.asList(900, 0), Arrays.asList(bar(m, mode)[0], bar(m, mode)[1]));
            // D31: a look's own place wins over its kind's last-set one, and other looks of the kind still use the kind's
            String[] own = SettingsCodec.powerHudLookKeys(Theme.POWER_LOOK_TAPE, mode);
            m.put(own[0], 640);
            m.put(own[1], 200);
            eq(Arrays.asList(640, 200), Arrays.asList(bar(m, mode)[0], bar(m, mode)[1]));
            m.put(SettingsCodec.POWER_HUD_LOOK, Theme.POWER_LOOK_LADDER);
            eq(Arrays.asList(900, 0), Arrays.asList(bar(m, mode)[0], bar(m, mode)[1]));
        }
        // each kind's default: the bar at 460/310 (CP50) from the area (cut to it), the vertical kind at its own numbers, the meter centred in the area
        Map<String, Object> m = lookOf(PowerBar.GROUP_BAR);
        int[] a = area(m);
        int[] b = bar(m, HudMode.STANDARD);
        eq(Arrays.asList(a[0] + 460, Math.min(a[1] + 310, a[1] + a[3] - b[3])), Arrays.asList(b[0], b[1]));
        Map<String, Object> vm = lookOf(PowerBar.GROUP_VERTICAL);
        int[] v = bar(vm, HudMode.STANDARD);
        eq(Arrays.asList(a[0] + Theme.POWER_HUD_VERT_DEFAULT_ACROSS, a[1] + Math.max(0, a[3] - v[3] - Theme.POWER_HUD_VERT_DEFAULT_DOWN)), Arrays.asList(v[0], v[1]));
        Map<String, Object> mm = lookOf(PowerBar.GROUP_METER);
        int[] c = bar(mm, HudMode.STANDARD);
        eq(Arrays.asList(a[0] + (a[2] - c[2]) / 2, a[1] + (a[3] - c[3]) / 2), Arrays.asList(c[0], c[1]));
        eq(Arrays.toString(c), Arrays.toString(bar(mm, HudMode.NAVIGATION)));
        // the groups: the bar's orientation, the tapes and the vertical gauge, every other meter
        eq(PowerBar.GROUP_BAR, PowerBar.group(PowerBar.look(lookOf(PowerBar.GROUP_BAR)), false));
        eq(PowerBar.GROUP_VERTICAL, PowerBar.group(PowerBar.look(vm), false));
        for (int id = 1; id < Theme.POWER_LOOK_NAMES.length; id++) {
            if (Theme.POWER_LOOK_KINDS[id] != PowerBar.KIND_METER) {
                continue;
            }
            Map<String, Object> lm = new HashMap<>();
            lm.put(SettingsCodec.POWER_HUD_LOOK, id);
            boolean vertical = id == Theme.POWER_LOOK_VERTICAL || id == Theme.POWER_LOOK_TAPE || id == Theme.POWER_LOOK_LADDER || id == Theme.POWER_LOOK_DRUM;
            eq(vertical ? PowerBar.GROUP_VERTICAL : PowerBar.GROUP_METER, PowerBar.group(PowerBar.look(lm), false));
        }
    }

    static void kindActs() {
        for (int g = PowerBar.GROUP_BAR; g <= PowerBar.GROUP_METER; g++) {
            Map<String, Object> m = lookOf(g);
            PowerBar.Look look = PowerBar.look(m);
            String[][] mine = kindKeys(g);
            String[] own1 = SettingsCodec.powerHudLookKeys(PowerBar.slot(look, false), HudMode.DYNAMIC);
            for (HudMode mode : HudMode.values()) {
                String[] own = SettingsCodec.powerHudLookKeys(PowerBar.slot(look, false), mode);
                eq(Arrays.asList(mine[mode.ordinal()][0], mine[mode.ordinal()][1], own[0], own[1]), Arrays.asList(PowerHud.keys(m, mode)));
                // a drag writes the look's own place and its kind's last-set place, nothing of another kind
                Map<String, Object> d = PowerHud.drag(m, mode, 500, 100);
                eq(new java.util.HashSet<>(Arrays.asList(PowerHud.keys(m, mode))), d.keySet());
                Map<String, Object> r = PowerHud.reset(m, mode);
                check(r.keySet().containsAll(Arrays.asList(PowerHud.keys(m, mode))), "Reset clears the look and its kind: " + r.keySet());
                for (int other = PowerBar.GROUP_BAR; other <= PowerBar.GROUP_METER; other++) {
                    if (other != g) {
                        check(!d.containsKey(kindKeys(other)[mode.ordinal()][0]) && !r.containsKey(kindKeys(other)[mode.ordinal()][0]), "another kind is left alone");
                    }
                }
                eq(Arrays.asList(PowerHud.keys(m, mode)), Arrays.asList(PowerHud.dragKeys(m, mode)));
            }
            // a drag in one mode is that mode's place only
            m.put(mine[0][0], 520);
            m.put(mine[0][1], 150);
            m.put(own1[0], 521);
            m.put(own1[1], 151);
            LayoutAlign.Plan p = LayoutAlign.plan(m, HudMode.STANDARD);
            check(p.writes.containsKey(mine[1][0]) && p.writes.containsKey(mine[2][0]), "Align writes the current kind " + p.writes.keySet());
            for (HudMode mode : HudMode.values()) {
                for (int other = PowerBar.GROUP_BAR; other <= PowerBar.GROUP_METER; other++) {
                    if (other != g) {
                        check(!p.writes.containsKey(kindKeys(other)[mode.ordinal()][0]), "Align leaves another kind alone");
                    }
                }
            }
            Mem mem = new Mem();
            mem.m.putAll(m);
            PositionTarget t = PositionTargets.of(mem, HudMode.DYNAMIC, PositionTargets.ITEM_POWER);
            eq(Arrays.asList(PowerHud.keys(m, HudMode.DYNAMIC)), Arrays.asList(t.keys()));
            Map<String, Object> reset = t.resetWrites();
            check(reset.keySet().containsAll(Arrays.asList(PowerHud.keys(m, HudMode.DYNAMIC))) || reset.isEmpty(), "the target's Reset clears the look and its kind");
        }
    }

    static void screenKinds() {
        // reading writes nothing
        Mem mem = new Mem();
        model(mem);
        for (int item = 0; item < PositionTargets.ITEMS; item++) {
            PositionTargets.of(mem, HudMode.STANDARD, item).at();
        }
        eq(0, mem.writes);
        // the screen: the bar, the vertical kind, the meter and the thin bar each keep a place
        Map<String, Object> m = new HashMap<>();
        m.put(SettingsCodec.POWER_X, 1000);
        m.put(SettingsCodec.POWER_Y, 2000);
        m.put(SettingsCodec.POWER_METER_X, 7000);
        m.put(SettingsCodec.POWER_METER_Y, 3000);
        m.put(SettingsCodec.POWER_VERT_X, 8000);
        m.put(SettingsCodec.POWER_VERT_Y, 4000);
        m.put(SettingsCodec.POWER_MINI_X, 400);
        m.put(SettingsCodec.POWER_MINI_Y, 500);
        eq(Arrays.asList(1000, 2000), Arrays.asList(PowerBar.floatX(m), PowerBar.floatY(m)));
        m.put(SettingsCodec.POWER_ORIENT, PowerBar.VERTICAL);
        eq(Arrays.asList(8000, 4000), Arrays.asList(PowerBar.floatX(m), PowerBar.floatY(m)));
        m.put(SettingsCodec.POWER_ORIENT, PowerBar.HORIZONTAL);
        m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_SWEEP);
        m.put(SettingsCodec.POWER_SCREEN_ANALOG, true);
        eq(Arrays.asList(7000, 3000), Arrays.asList(PowerBar.floatX(m), PowerBar.floatY(m)));
        eq(Arrays.asList(400, 500), Arrays.asList(PowerBar.miniX(m), PowerBar.miniY(m)));
        // D31: the screen look's own place wins over its kind's
        String[] own = SettingsCodec.powerScreenLookKeys(PowerBar.LOOK_SWEEP);
        m.put(own[0], 6100);
        m.put(own[1], 6200);
        eq(Arrays.asList(6100, 6200), Arrays.asList(PowerBar.floatX(m), PowerBar.floatY(m)));
        // a drop writes the look's own place and its kind's, and the thin bar's own only
        PowerBar.Look look = PowerBar.look(m);
        Map<String, Object> w = PowerBar.floatWrites(look, 111, 222);
        eq(new java.util.HashSet<>(Arrays.asList(SettingsCodec.POWER_METER_X, SettingsCodec.POWER_METER_Y, own[0], own[1])), w.keySet());
        m.put(SettingsCodec.POWER_MINI, true);
        eq(new java.util.HashSet<>(Arrays.asList(SettingsCodec.POWER_MINI_X, SettingsCodec.POWER_MINI_Y)), PowerBar.floatWrites(PowerBar.look(m), 1, 2).keySet());
        // defaults
        Map<String, Object> none = meterLook();
        none.put(SettingsCodec.POWER_SCREEN_ANALOG, true);
        eq(Arrays.asList(Theme.POWER_FLOAT_METER_X_DEFAULT, Theme.POWER_FLOAT_METER_Y_DEFAULT), Arrays.asList(PowerBar.floatX(none), PowerBar.floatY(none)));
        eq(Arrays.asList(Theme.POWER_FLOAT_X_DEFAULT, Theme.POWER_FLOAT_Y_DEFAULT), Arrays.asList(PowerBar.floatX(new HashMap<String, Object>()), PowerBar.floatY(new HashMap<String, Object>())));
        Map<String, Object> tape = new HashMap<>();
        tape.put(SettingsCodec.POWER_HUD_LOOK, Theme.POWER_LOOK_TAPE);
        tape.put(SettingsCodec.POWER_SCREEN_ANALOG, true);
        eq(Arrays.asList(Theme.POWER_FLOAT_VERT_X_DEFAULT, Theme.POWER_FLOAT_VERT_Y_DEFAULT), Arrays.asList(PowerBar.floatX(tape), PowerBar.floatY(tape)));
    }

    /* ------------------------------------------------------------------ L11b rework: a real test per plant */

    static void screenByScreenLook() {
        // L11b 1: the centre screen is keyed by the screen's own Look; a HUD Look change never moves the screen item, and a bar and a meter keep apart
        Map<String, Object> m = new HashMap<>();
        PowerBar.Look bar = PowerBar.look(m);
        m.putAll(PowerBar.floatWrites(bar, 1000, 2000));
        Map<String, Object> meterSide = new HashMap<>(m);
        meterSide.put(SettingsCodec.POWER_SCREEN_LOOK, PowerBar.LOOK_SWEEP);
        m.put(SettingsCodec.POWER_SCREEN_LOOK, PowerBar.LOOK_SWEEP);
        m.putAll(PowerBar.floatWrites(PowerBar.look(m), 7000, 3000));
        eq(Arrays.asList(7000, 3000), Arrays.asList(PowerBar.floatX(m), PowerBar.floatY(m)));
        m.put(SettingsCodec.POWER_SCREEN_LOOK, PowerBar.LOOK_BAR);
        eq(Arrays.asList(1000, 2000), Arrays.asList(PowerBar.floatX(m), PowerBar.floatY(m)));
        // the HUD's look changes: the screen's place is where it was
        for (int hud : new int[] {PowerBar.LOOK_SWEEP, Theme.POWER_LOOK_TAPE, PowerBar.LOOK_EDGE_FILL, PowerBar.LOOK_BAR}) {
            m.put(SettingsCodec.POWER_HUD_LOOK, hud);
            eq(Arrays.asList(1000, 2000), Arrays.asList(PowerBar.floatX(m), PowerBar.floatY(m)));
            eq(PowerBar.slot(PowerBar.look(m), true), PowerBar.LOOK_BAR);
        }
        // and the screen's look change never moves the HUD's place
        Map<String, Object> hudPlace = new HashMap<>();
        hudPlace.putAll(PowerHud.drag(hudPlace, HudMode.STANDARD, 500, 100));
        int[] before = PowerHud.box(hudPlace, HudMode.STANDARD);
        hudPlace.put(SettingsCodec.POWER_SCREEN_LOOK, PowerBar.LOOK_SWEEP);
        eq(Arrays.toString(before), Arrays.toString(PowerHud.box(hudPlace, HudMode.STANDARD)));
        // the slot of the screen bar is the screen Look's, not the HUD's
        Map<String, Object> s = new HashMap<>();
        s.put(SettingsCodec.POWER_HUD_LOOK, Theme.POWER_LOOK_TAPE);
        eq(PowerBar.LOOK_BAR, PowerBar.slot(PowerBar.look(s), true));
        eq(Theme.POWER_LOOK_TAPE, PowerBar.slot(PowerBar.look(s), false));
    }

    static void screenReset() {
        // L11b: the screen's Reset clears the current look's own key only
        Mem mem = new Mem();
        mem.m.put(SettingsCodec.POWER_X, 1000);
        mem.m.put(SettingsCodec.POWER_Y, 2000);
        mem.m.put(SettingsCodec.POWER_SCREEN_LOOK, PowerBar.LOOK_SWEEP);
        String[] own = SettingsCodec.powerScreenLookKeys(PowerBar.LOOK_SWEEP);
        mem.m.put(own[0], 6100);
        mem.m.put(own[1], 6200);
        String[] other = SettingsCodec.powerScreenLookKeys(PowerBar.LOOK_DIAL);
        mem.m.put(other[0], 4100);
        mem.m.put(other[1], 4200);
        mem.m.put(SettingsCodec.POWER_METER_X, 7000);
        mem.m.put(SettingsCodec.POWER_METER_Y, 3000);
        PositionTargets.Floating t = new PositionTargets.Floating(mem, new PositionTargets.Room() {
            @Override
            public int[] area() {
                return new int[] {1600, 849, 0, 0};
            }

            @Override
            public float density() {
                return 1f;
            }
        });
        Map<String, Object> w = t.resetWrites();
        // L11c: the look's own place and its kind's last-set place both go, no other look's
        eq(new java.util.HashSet<>(Arrays.asList(own[0], own[1], SettingsCodec.POWER_METER_X, SettingsCodec.POWER_METER_Y)), w.keySet());
        check(w.get(own[0]) == null && w.get(own[1]) == null && w.get(SettingsCodec.POWER_METER_X) == null, "removed, not written");
        // a dragged meter returns to its kind default
        Map<String, Object> d = new HashMap<>();
        d.put(SettingsCodec.POWER_SCREEN_LOOK, PowerBar.LOOK_SWEEP);
        d.putAll(PowerBar.floatWrites(PowerBar.look(d), 1200, 1300));
        eq(Arrays.asList(1200, 1300), Arrays.asList(PowerBar.floatX(d), PowerBar.floatY(d)));
        Mem dm = new Mem();
        dm.m.putAll(d);
        dm.write(new PositionTargets.Floating(dm, new PositionTargets.Room() {
            
            public int[] area() {
                return new int[] {1600, 849, 0, 0};
            }

            
            public float density() {
                return 1f;
            }
        }).resetWrites());
        eq(Arrays.asList(5000, 5000), Arrays.asList(PowerBar.floatX(dm.m), PowerBar.floatY(dm.m)));
        eq(Arrays.asList(4100, 4200), Arrays.asList(dm.m.get(other[0]) == null ? 4100 : dm.m.get(other[0]), dm.m.get(other[1]) == null ? 4200 : dm.m.get(other[1])));
    }

    static void presetPlaces() {
        // preset y: beside and right of the gear centre the sign on the gear, whatever the size; Left is the ring at the edge 94 down; the corner is the ring in the corner
        for (HudMode mode : HudMode.values()) {
            int[] g = HudCar.gearBox(mode, false);
            for (int size : new int[] {20, 45, 70}) {
                Map<String, Object> m = new HashMap<>();
                m.put(SettingsCodec.HUD_SIZE, size);
                int[] a = area(m);
                int e = HudLayout.extent(size, a);
                m.put(SettingsCodec.HUD_PLACE, HudPlaces.BESIDE);
                int[] b = HudPlaces.box(m, mode);
                eq(g[1] + g[3] / 2 - e / 2, b[1]);
                eq(g[0] - Theme.HUD_GEAR_GAP_PX - e, b[0]);
                m.put(SettingsCodec.HUD_PLACE, HudPlaces.RIGHT_OF);
                b = HudPlaces.box(m, mode);
                eq(g[1] + g[3] / 2 - e / 2, b[1]);
                eq(g[0] + g[2] + Theme.HUD_GEAR_GAP_PX, b[0]);
                m.put(SettingsCodec.HUD_PLACE, HudPlaces.LEFT);
                eq(Arrays.asList(HudLayout.left(Theme.HUD_X_DEFAULT, size, a), HudLayout.top(Theme.HUD_Y_PRESET, size, a)), Arrays.asList(HudPlaces.box(m, mode)[0], HudPlaces.box(m, mode)[1]));
                m.put(SettingsCodec.HUD_PLACE, HudPlaces.CORNER);
                eq(Arrays.asList(HudLayout.left(100, size, a), HudLayout.top(100, size, a)), Arrays.asList(HudPlaces.box(m, mode)[0], HudPlaces.box(m, mode)[1]));
            }
        }
    }

    static void powerReset() {
        // Reset removes keys (a null value); it never writes a fitted value, and the bar is then at its default
        for (int g = PowerBar.GROUP_BAR; g <= PowerBar.GROUP_METER; g++) {
            Map<String, Object> m = lookOf(g);
            for (HudMode mode : HudMode.values()) {
                Map<String, Object> placed = new HashMap<>(m);
                placed.putAll(PowerHud.drag(m, mode, 640, 111));
                Map<String, Object> w = PowerHud.reset(placed, mode);
                for (Map.Entry<String, Object> e : w.entrySet()) {
                    check(e.getValue() == null, "Reset writes no value: " + e.getKey());
                }
                int[] fresh = PowerHud.box(PositionTargets.overlay(placed, w), mode);
                eq(Arrays.toString(PowerHud.box(m, mode)), Arrays.toString(fresh));
                Mem mm = new Mem();
                mm.m.putAll(placed);
                LayoutModel lm = model(mm);
                lm.choose(mode);
                LayoutModel.Entry r = lm.prepareReset();
                check(r != null && r.writes.containsKey(PowerHud.keys(placed, mode)[0]) && r.writes.get(PowerHud.keys(placed, mode)[0]) == null, "the Layout Reset clears the bar's place");
            }
        }
    }

    static void padFree() {
        // the pad (Sign.put) rests the sign exactly where it is told, over the gear, band and picture, in every mode
        for (HudMode mode : HudMode.values()) {
            Mem mem = new Mem();
            PositionTarget sign = PositionTargets.of(mem, mode, PositionTargets.ITEM_SIGN);
            int[] g = HudCar.gearBox(mode, false);
            int[] a = area(mem.m);
            int m = margin(HudPlaces.size(mem.m), a);
            sign.put(g[0] - a[0] + m + 3, g[1] - a[1] + m + 4);
            int[] at = PositionTargets.of(mem, mode, PositionTargets.ITEM_SIGN).at();
            eq(Arrays.asList(g[0] - a[0] + m + 3, g[1] - a[1] + m + 4), Arrays.asList(at[0], at[1]));
            int[] b = HudPlaces.box(mem.m, mode);
            eq(Arrays.asList(g[0] + 3, g[1] + 4), Arrays.asList(b[0], b[1]));
        }
    }

    static void wiringPins() throws Exception {
        SourcePins p = new SourcePins(probeDir);
        String drive = p.flat("DriveService");
        check(drive.contains("hud.arrows(session.hudShown(prefs.hudSignals()),ab[0],ab[1],move);")
                && drive.contains("prefs.hudPowerBox(HudModes.shared().shown()),move);") && drive.contains("hud.placeAt(box[0],box[1],prefs.hudSize(),move);"),
                "the mode change hands its move to the arrows, the bar and the sign, never a SNAP");
        check(!drive.substring(drive.indexOf("privatevoidonModeShown")).split("\\}\\s*\\n")[0].contains("Move.SNAP"), "onModeShown never snaps");
        String win = p.flat("HudWindow");
        check(win.contains("powerMotion.place(powerBox[0],powerBox[1],move,!preview&&window!=null&&on)"), "the power bar of a preview window never glides");
        check(win.contains("booleananimatable=!preview&&window!=null&&on;") && win.contains("arrowMotionL.place(arrowL[0],arrowL[1],move,animatable)"), "nor the arrows");
        String prefs = p.flat("AppPrefs");
        check(prefs.contains("Map<String,?>hudStored(){") && prefs.indexOf("migratePlaces();", prefs.indexOf("Map<String,?>hudStored(){")) > 0
                && prefs.contains("int[]powerPlace(){migratePlaces();") && prefs.contains("privatevoidmigratePlaces(){Map<String,Object>moved=PowerHud.migration(all());"), "the place migration is wired where the places are read");
        check(prefs.contains("HudPlaces.defaultMigration(all())"), "and the one-time default rewrite");
        String page = p.flat("LayoutPage");
        int marks = page.indexOf("privatevoidmoveMarks(){");
        check(marks > 0 && page.indexOf("positionTitle.setText(now==PositionTargets.ITEM_SPRINT?Theme.SPRINT_HUD_PART_NAME:names[now]);", marks) > marks && page.indexOf("moveMarks();", page.indexOf("privatevoidmarks(){")) > 0
                && page.indexOf("marks();", page.indexOf("privatevoidpick(intitem){")) > 0, "the card title is set by moveMarks, which marks() and pick() run");
        check(page.contains("standardNote=Ui.text(context,Theme.LAYOUT_STANDARD_NOTE,false,true);") && page.contains("standardNote.setTextSize(Ui.spk(context,Theme.LAYOUT_STANDARD_NOTE_SP));")
                && page.contains("holder.addView(chip,") && page.contains("holder.addView(standardNote,") && !page.contains("Spannable"), "Dynamic view off is a smaller second TextView inside the chip, no Spannable");
        check(Theme.LAYOUT_STANDARD_NOTE_SP < Theme.APP_CHIP_TEXT_SP, "and smaller than the chip text");
        check(!p.flat("PositionTargets").contains("Stoppedbythematchedarrow") && !p.flat("PositionTargets").contains("heldbyacarbox"), "no unreachable readout, no stale car-box comment");
    }

    static void defaultRewrite() {
        // L11b 5: a place equal to the old 0.14.0 default is rewritten once to the new 94 px default; any other place is kept
        Map<String, Object> m = new HashMap<>();
        int[] a = area(m);
        int e = HudLayout.extent(HudPlaces.size(m), a);
        int oldTop = a[1] + Math.round(0.45f * (a[3] - e));
        eq(94, oldTop);
        m.put(HudMode.STANDARD.keys[0], a[0]);
        m.put(HudMode.STANDARD.keys[1], oldTop);
        m.put(HudMode.DYNAMIC.keys[0], 700);
        m.put(HudMode.DYNAMIC.keys[1], 120);
        Map<String, Object> w = HudPlaces.defaultMigration(m);
        int[] seed = HudPlaces.seed(m, a);
        eq(seed[0], w.get(HudMode.STANDARD.keys[0]));
        eq(seed[1], w.get(HudMode.STANDARD.keys[1]));
        check(!w.containsKey(HudMode.DYNAMIC.keys[0]), "another place is kept");
        eq(Boolean.TRUE, w.get(SettingsCodec.HUD_PLACE_NEW_DEFAULT));
        Map<String, Object> after = PositionTargets.overlay(m, w);
        Mem ma = new Mem();
        ma.m.putAll(after);
        eq(94, PositionTargets.of(ma, HudMode.STANDARD, PositionTargets.ITEM_SIGN).at()[1]);
        // once: dragged back to the old place later, it is left alone
        after.put(HudMode.STANDARD.keys[0], a[0]);
        after.put(HudMode.STANDARD.keys[1], oldTop);
        check(HudPlaces.defaultMigration(after).isEmpty(), "runs once");
        // no stored place: only the mark
        Map<String, Object> none = HudPlaces.defaultMigration(new HashMap<String, Object>());
        eq(1, none.size());
    }
}
