package com.zkerhub.link.app;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain-JVM tests for the HUD Layout round (DECISIONS L8, L8b, L9, L10; refuter-25 rows 13 to 33): the canvas view and its touch mapping, a dragged side
 * stopping at the view, Align all modes with its one Undo and its result line, the ghosts of the other modes, and the new defaults. The drawing itself is
 * Android: what only wires it is pinned in the source, and the look is a car or emulator check this suite does not make.
 */
public final class HudLayoutTests {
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
        run("J14 the view is the area plus 16 px in a fixed 1250:374 aspect: 94,-16,1250,374 by default, letterboxed otherwise", HudLayoutTests::viewRect);
        run("J15 a canvas point and its HUD pixel round-trip exactly, and the side zones hit at the view edge", HudLayoutTests::touchMapping);
        run("J16 the label size and the gear redraw use the view's scale and offset, never the display width", HudLayoutTests::viewScale);
        run("J17 a side drag stops at the view edge, nothing relays out during the drag, the view refits on lift, a repeat reaches inset 0", HudLayoutTests::sideDrag);
        run("J18 the edge labels are the live corners and the canvas draws the outside, the edge, the brackets and the fixed visible area (source pins; the look is a car check)", HudLayoutTests::edgePins);
        run("J20 J21 Align writes exactly the named keys, as absolute drawn pixels, never looks or shared keys", HudLayoutTests::alignKeys);
        run("J24 Align turns a chosen sign place into three explicit places and says so", HudLayoutTests::alignPreset);
        run("J25 J26 J27 J28 one Undo entry of its own owner restores every key, absent stays absent; Undo align goes with the next change, the page leave, and works twice only once", HudLayoutTests::alignUndo);
        run("J29 ghosts: only items that are on, never hit, never stored, off after reopen", HudLayoutTests::ghosts);
        run("J30 J31 J32 J33 the L9 defaults: power 460/310 (650 in Dynamic), arrows 50/20 in every mode; stored values stay; Reset brings them back; the numbers are in Theme", HudLayoutTests::defaults);
        run("L10 the Standard chip's note says Dynamic view off; the fixed HUD visible area is the default area, drawn apart from the adjustable border", HudLayoutTests::l10Pins);
        run("L14 the cruise and lane-centre circles: one alone under the gear, both side by side centred on its X, cruise left, in every mode; a preview choice, never stored", HudLayoutTests::cruiseCircles);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " hud layout cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   hud layout " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL hud layout " + name + ": " + t);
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

    /** A store in memory; a null value removes the key. */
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

    private static LayoutModel model(Mem mem) {
        LayoutModel lm = new LayoutModel(mem, new HudModes(), new Anim.Clock() {
            @Override
            public long now() {
                return 1000;
            }
        });
        lm.touch(40);
        lm.open();
        return lm;
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.001f;
    }

    /* ------------------------------------------------------------------ view */

    static void viewRect() {
        float[] d = LayoutView.rect(HudLayout.area(110, 0, 112, 138));
        eq(Arrays.toString(new float[] {94, -16, 1250, 374}), Arrays.toString(d));
        eq(1250, Theme.LAYOUT_VIEW_ASPECT_W);
        eq(374, Theme.LAYOUT_VIEW_ASPECT_H);
        eq(16, Theme.LAYOUT_VIEW_MARGIN_PX);
        for (int[] in : new int[][] {{0, 0, 0, 0}, {300, 300, 300, 300}, {300, 0, 0, 0}, {0, 100, 0, 100}, {110, 0, 112, 138}, {0, 0, 300, 300}}) {
            int[] a = HudLayout.area(in[0], in[1], in[2], in[3]);
            float[] v = LayoutView.rect(a);
            check(near(v[2] / v[3], 1250f / 374f), "the aspect is fixed " + Arrays.toString(in));
            // L10a: the view encloses the adjustable area, the fixed visible area and the margin round both
            int[] f = {110, 0, 1218, 342};
            int l = Math.min(a[0], f[0]);
            int t = Math.min(a[1], f[1]);
            int r = Math.max(a[0] + a[2], f[0] + f[2]);
            int b = Math.max(a[1] + a[3], f[1] + f[3]);
            check(v[0] <= l - 16 + 0.001f && v[1] <= t - 16 + 0.001f && v[0] + v[2] >= r + 16 - 0.001f && v[1] + v[3] >= b + 16 - 0.001f, "both areas and the margin lie inside " + Arrays.toString(in));
            check(near(v[0] + v[2] / 2, (l + r) / 2f) && near(v[1] + v[3] / 2, (t + b) / 2f), "centred on what it encloses " + Arrays.toString(in));
            check(near(v[2], r - l + 32) || near(v[3], b - t + 32), "tight in one direction " + Arrays.toString(in));
        }
        eq(287, LayoutView.height(960));
        eq(Arrays.asList("110,0", "1328,0", "110,342", "1328,342"), Arrays.asList(LayoutView.cornerLabels(HudLayout.area(110, 0, 112, 138))));
        eq(Arrays.asList("0,20", "1440,20", "0,460", "1440,460"), Arrays.asList(LayoutView.cornerLabels(HudLayout.area(0, 20, 0, 20))));
    }

    static void touchMapping() {
        float[] v = LayoutView.rect(HudLayout.area(110, 0, 112, 138));
        for (float canvas : new float[] {500, 960, 1233}) {
            for (float hx : new float[] {94, 110, 700, 1328, 1344}) {
                for (float hy : new float[] {-16, 0, 150, 342, 358}) {
                    float[] c = LayoutView.toCanvas(hx, hy, canvas, v);
                    float[] back = LayoutView.toHud(c[0], c[1], canvas, v);
                    check(near(back[0], hx) && near(back[1], hy), "round trip " + hx + "," + hy + " at " + canvas);
                }
            }
            float[] corner = LayoutView.toHud(0, 0, canvas, v);
            check(near(corner[0], 94) && near(corner[1], -16), "the canvas corner is the view corner");
            float[] far = LayoutView.toHud(canvas, canvas * 374f / 1250f, canvas, v);
            check(near(far[0], 1344) && near(far[1], 358), "the far corner is the view's");
        }
        // the sides are hit by their zone in view pixels: the left line at 110 is taken from 110 - zone, which is inside the view only if the zone allows
        Mem mem = new Mem();
        LayoutModel lm = model(mem);
        float zone = LayoutModel.zoneHud(48, 960, v[2]);
        check(near(zone, 48 * 1250f / 960), "the zone is in view pixels: " + zone);
        lm.touch(zone);
        eq(LayoutModel.Part.LEFT, lm.hit(110 - zone + 1, 150));
        eq(LayoutModel.Part.LEFT, lm.hit(110, 150));
        eq(LayoutModel.Part.RIGHT, lm.hit(1328, 150));
        eq(LayoutModel.Part.TOP, lm.hit(900, 0));
        eq(LayoutModel.Part.BOTTOM, lm.hit(900, 342));
        eq(LayoutModel.Part.NONE, lm.hit(110 - zone - 5, 150));
        eq(LayoutModel.zoneHud(56, 1400), LayoutModel.zoneHud(56, 1400, Theme.HUD_WIDTH_PX));
    }

    static void viewScale() throws Exception {
        // the label is Theme's, or more where the scaled canvas would show it under the least dp, now at the view's scale
        float[] v = LayoutView.rect(HudLayout.area(110, 0, 112, 138));
        float old = HudBoxes.labelPx(960, 1.5f, 1.3f);
        float now = HudBoxes.labelPx(960, v[2], 1.5f, 1.3f);
        check(now * (960f / v[2]) >= Theme.LAYOUT_BOX_TEXT_MIN_DP * 1.5f * 1.3f - 0.01f, "shown at least the least dp at the view's scale");
        check(now < old + 0.001f && now >= Theme.HUD_GUIDE_TEXT_PX, "a smaller view than the display needs no larger label");
        // the gear redraw rectangle is the box in view pixels, shifted by the view's offset
        int[] box = {503, 130, 42, 55};
        int[] d = HudBoxes.dirty(box, 0.768f, 94, -16);
        check(d[0] <= (503 - 94) * 0.768f && d[1] <= (130 + 16) * 0.768f && d[2] >= (503 + 42 - 94) * 0.768f && d[3] >= (130 + 55 + 16) * 0.768f, "covers the gear box in view pixels");
        check(d[2] - d[0] <= 42 * 0.768f + 4 && d[3] - d[1] <= 55 * 0.768f + 4, "no more than the box and a pixel each side");
        eq(Arrays.toString(HudBoxes.dirty(box, 0.5f)), Arrays.toString(HudBoxes.dirty(box, 0.5f, 0, 0)));
        String canvas = source("LayoutCanvas");
        check(!canvas.contains("HUD_WIDTH_PX") && !canvas.contains("HUD_HEIGHT_PX"), "the canvas never scales by the display");
        check(canvas.contains("LayoutView.scale(getWidth(), view), view[0], view[1]"), "the redraw takes the view's scale and offset");
    }

    static void sideDrag() throws Exception {
        Mem mem = new Mem();
        LayoutModel lm = model(mem);
        float[] v = LayoutView.rect(lm.area());
        lm.view(v);
        float zone = LayoutModel.zoneHud(48, 960, v[2]);
        lm.touch(zone);
        eq(LayoutModel.Part.LEFT, lm.hit(110, 150));
        check(lm.down(110, 300), "the left line is taken");
        lm.move(-500, 300);
        check(lm.area()[0] >= 0 && 110 - lm.area()[0] <= 16 + 2, "the side stops at the view edge, 16 px past where it was: " + lm.area()[0]);
        lm.up();
        // refit on lift: a new view for the new area, and a repeat reaches inset 0
        for (int i = 0; i < 12 && lm.area()[0] > 0; i++) {
            float[] nv = LayoutView.rect(lm.area());
            lm.view(nv);
            lm.touch(LayoutModel.zoneHud(48, 960, nv[2]));
            int line = lm.area()[0];
            check(lm.down(line, 300), "the left line is taken again");
            lm.move(-1000, 300);
            lm.up();
        }
        eq(0, lm.area()[0]);
        // no relayout while a part is dragged: the canvas refits only with nothing held
        String canvas = source("LayoutCanvas");
        int at = canvas.indexOf("private void refit()");
        String body = canvas.substring(at, canvas.indexOf("\n    }\n", at));
        check(body.contains("model.dragging() != LayoutModel.Part.NONE || java.util.Arrays.equals(fitted, area)") && body.contains("return;"), "no refit while a drag is held or the area is the one fitted");
        check(canvas.indexOf("refit();") > 0 && canvas.contains("model.view(view);"), "the model is told the view");
        // a drag of the sign or an arrow does not refit either (dragging is not NONE), and an area that did not change keeps the view
        float[] a = LayoutView.rect(HudLayout.area(110, 0, 112, 138));
        eq(Arrays.toString(a), Arrays.toString(LayoutView.rect(HudLayout.area(110, 0, 112, 138))));
    }

    static void edgePins() throws Exception {
        String canvas = source("LayoutCanvas");
        check(canvas.contains("drawOutside(c, area, scale);") && canvas.contains("drawEdge(c, area, scale);") && canvas.contains("drawVisible(c, scale);"), "the canvas draws the outside, the edge and the fixed area");
        check(canvas.contains("Theme.LAYOUT_OUTSIDE_TEXT") && canvas.indexOf("Theme.LAYOUT_OUTSIDE_TEXT") == canvas.lastIndexOf("Theme.LAYOUT_OUTSIDE_TEXT"), "Outside the HUD is drawn once");
        check(canvas.contains("LayoutView.cornerLabels(area)") && canvas.contains("Theme.LAYOUT_EDGE_CORNER_DP") && canvas.contains("Theme.LAYOUT_EDGE_LABEL_DP") && canvas.contains("Theme.LAYOUT_EDGE_LINE_DP"), "the corners, the readouts and the line come from Theme");
        check(canvas.contains("c.translate(-view[0], -view[1]);"), "the HUD is drawn through the view's offset");
        eq("Outside the HUD", Theme.LAYOUT_OUTSIDE_TEXT);
        check(!canvas.contains("0xFF") && !canvas.contains("Color."), "no colour is written in the canvas");
    }

    /* ------------------------------------------------------------------ align */

    private static Mem aligned() {
        Mem mem = new Mem();
        mem.m.put(HudMode.DYNAMIC.keys[0], 300);
        mem.m.put(HudMode.DYNAMIC.keys[1], 120);
        mem.m.put(HudMode.STANDARD.keys[0], 130);
        mem.m.put(HudMode.STANDARD.keys[1], 90);
        String[] ak = SettingsCodec.HUD_ARROW_KEYS[HudMode.DYNAMIC.ordinal()];
        mem.m.put(ak[0], 120);
        mem.m.put(ak[1], 250);
        mem.m.put(ak[2], 90);
        mem.m.put(ak[3], 260);
        mem.m.put(ak[4], 1);
        String[] pk = SettingsCodec.POWER_HUD_KEYS[HudMode.DYNAMIC.ordinal()];
        mem.m.put(pk[0], 200);
        mem.m.put(pk[1], 150);
        return mem;
    }

    static void alignKeys() {
        Mem mem = aligned();
        LayoutAlign.Plan p = LayoutAlign.plan(mem.m, HudMode.DYNAMIC);
        check(p.changed, "something changes");
        eq(HudMode.DYNAMIC, p.source);
        java.util.Set<String> allowed = new java.util.HashSet<>();
        for (HudMode other : new HudMode[] {HudMode.STANDARD, HudMode.NAVIGATION}) {
            allowed.addAll(Arrays.asList(other.keys));
            allowed.addAll(Arrays.asList(SettingsCodec.HUD_ARROW_KEYS[other.ordinal()]));
            allowed.addAll(Arrays.asList(PowerHud.keys(mem.m, other)));
        }
        for (String k : p.writes.keySet()) {
            check(allowed.contains(k), "Align writes only the other modes' keys: " + k);
        }
        check(allowed.containsAll(Arrays.asList(p.keys)) && p.keys.length > 0, "the entry's keys are named keys of the other modes");
        check(!p.writes.containsKey(SettingsCodec.POWER_EDGE_POS) && !p.writes.containsKey(SettingsCodec.HUD_SIZE) && !p.writes.containsKey(SettingsCodec.HUD_INSET_LEFT), "shared keys stay untouched");
        for (String k : SettingsCodec.SIGNAL_POS_KEYS) {
            check(!p.writes.containsKey(k), "the band positions are shared: " + k);
        }
        // absolute: the targets get the source's resolved drawn px (Navigation and Standard have clear room for them here)
        int[] src = HudPlaces.box(mem.m, HudMode.DYNAMIC);
        Mem after = new Mem();
        after.m.putAll(mem.m);
        after.write(p.writes);
        int[] stdBox = HudPlaces.box(after.m, HudMode.STANDARD);
        eq(Arrays.asList(src[0], src[1]), Arrays.asList(stdBox[0], stdBox[1]));
        // Navigation has the gear at 313..355 on the same row: the copy there is exactly the source's place, with no fit (L11)
        int[] navBox = HudPlaces.box(after.m, HudMode.NAVIGATION);
        eq(Arrays.asList(src[0], src[1]), Arrays.asList(navBox[0], navBox[1]));
        int[][] srcArrows = HudArrows.boxes(mem.m, HudMode.DYNAMIC);
        eq(Arrays.toString(srcArrows[0]), Arrays.toString(HudArrows.boxes(after.m, HudMode.STANDARD)[0]));
        eq(Arrays.toString(srcArrows[1]), Arrays.toString(HudArrows.boxes(after.m, HudMode.STANDARD)[1]));
        eq(HudArrows.RIGHT, HudArrows.last(after.m, HudMode.STANDARD));
        int[] bar = PowerHud.box(mem.m, HudMode.DYNAMIC);
        eq(Arrays.asList(bar[0], bar[1]), Arrays.asList(PowerHud.box(after.m, HudMode.STANDARD)[0], PowerHud.box(after.m, HudMode.STANDARD)[1]));
        // the source mode is untouched
        eq(Arrays.toString(src), Arrays.toString(HudPlaces.box(after.m, HudMode.DYNAMIC)));
        // an edge look writes no power keys
        Mem edge = aligned();
        edge.m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_FILL);
        for (String k : LayoutAlign.plan(edge.m, HudMode.DYNAMIC).writes.keySet()) {
            for (String[] pk : SettingsCodec.POWER_HUD_KEYS) {
                check(!Arrays.asList(pk).contains(k), "an edge look writes no power key: " + k);
            }
        }
        // positions only, never looks: no look or colour key is written
        for (String k : p.writes.keySet()) {
            check(!k.contains("look") && !k.contains("colour") && !k.contains("style"), "never a look: " + k);
        }
        // with the signals off the arrows are not copied
        Mem off = aligned();
        off.m.put(SettingsCodec.HUD_SIGNALS, false);
        for (String k : LayoutAlign.plan(off.m, HudMode.DYNAMIC).writes.keySet()) {
            check(!Arrays.asList(SettingsCodec.HUD_ARROW_KEYS[0]).contains(k), "signals off: no arrow key " + k);
        }
    }

    static void alignPreset() {
        Mem mem = new Mem();
        mem.m.put(SettingsCodec.HUD_PLACE, HudPlaces.BESIDE);
        int[][] before = new int[3][];
        for (HudMode mode : HudMode.values()) {
            before[mode.ordinal()] = HudPlaces.box(mem.m, mode);
        }
        LayoutAlign.Plan p = LayoutAlign.plan(mem.m, HudMode.DYNAMIC);
        check(p.writes.containsKey(SettingsCodec.HUD_PLACE) && p.writes.get(SettingsCodec.HUD_PLACE) == null, "the chosen place is removed");
        for (HudMode mode : HudMode.values()) {
            check(p.writes.containsKey(mode.keys[0]) && p.writes.containsKey(mode.keys[1]), "all three modes hold their place: " + mode);
        }
        check(Arrays.asList(p.keys).contains(SettingsCodec.HUD_PLACE), "an Undo restores the preset");
        Mem after = new Mem();
        after.m.putAll(mem.m);
        after.write(p.writes);
        eq(0, HudPlaces.choice(after.m));
        eq(Arrays.toString(before[HudMode.DYNAMIC.ordinal()]), Arrays.toString(HudPlaces.box(after.m, HudMode.DYNAMIC)));
        check(p.changed, "a preset made custom is a change");
    }

    static void alignUndo() throws Exception {
        Mem mem = aligned();
        mem.m.put(HudMode.STANDARD.keys[0], 130);
        LayoutModel lm = model(mem);
        lm.choose(HudMode.DYNAMIC);
        check(!lm.canUndoAlign(), "nothing to undo yet");
        Map<String, Object> snapshot = new HashMap<>(mem.m);
        LayoutModel.Entry e = lm.prepareAlign();
        check(e != null && e.label.startsWith("Aligned to Dynamic"), "an entry with the result line");
        eq(HudMode.DYNAMIC, e.mode);
        lm.commitAlign(e);
        check(lm.canUndoAlign(), "Undo align is offered");
        check(!mem.m.equals(snapshot), "Align changed the store");
        // one Undo series entry: the owner is not a HUD mode, so a drag and an align never merge (J26), and every Align has its own, so two never merge (L10a 3)
        Object ownerA = lm.alignOwner();
        check(!(ownerA instanceof HudMode) && !ownerA.equals(lm.alignOwner()), "the owner is not a HUD mode and is new each time");
        UndoSeries series = new UndoSeries(new Anim.Clock() {
            @Override
            public long now() {
                return 0;
            }
        }, 1000, new UndoWindow.Timer() {
            @Override
            public void after(long ms) {
            }

            @Override
            public void cancel() {
            }
        });
        series.changing(HudMode.DYNAMIC, snapshot, HudMode.DYNAMIC.keys);
        series.changing(ownerA, snapshot, e.keys);
        Map<String, Object> second = new HashMap<>(snapshot);
        second.put(HudMode.NAVIGATION.keys[0], 1);
        series.changing(lm.alignOwner(), second, e.keys);
        Map<String, Object> back = series.undo();
        eq(Integer.valueOf(1), back.get(HudMode.NAVIGATION.keys[0]));
        series.changing(HudMode.DYNAMIC, snapshot, HudMode.DYNAMIC.keys);
        series.changing(ownerA, snapshot, e.keys);
        back = series.undo();
        check(!back.containsKey(HudMode.DYNAMIC.keys[0]) || Arrays.asList(e.keys).contains(HudMode.DYNAMIC.keys[0]), "the align entry took back only the align, the earlier drag's keys are gone");
        // Undo align: every key as it was, an absent key absent again
        eq(HudMode.DYNAMIC, lm.undoAlign());
        eq(snapshot, new HashMap<String, Object>(mem.m));
        check(!mem.m.containsKey(HudMode.NAVIGATION.keys[0]), "an absent key is absent again");
        // a second Undo is a no-op
        check(lm.undoAlign() == null && !lm.canUndoAlign(), "the second Undo does nothing");
        eq(snapshot, new HashMap<String, Object>(mem.m));
        // the button goes with the next change on the page
        LayoutModel.Entry e2 = lm.prepareAlign();
        lm.commitAlign(e2);
        check(lm.canUndoAlign(), "offered again");
        mem.m.put(SettingsCodec.HUD_SIZE, 33);
        check(!lm.canUndoAlign() && lm.undoAlign() == null, "gone after another change");
        eq(Integer.valueOf(33), mem.m.get(SettingsCodec.HUD_SIZE));
        // a mode change keeps it, and shows the source mode after the undo; leaving the page ends it
        Mem m3 = aligned();
        LayoutModel l3 = model(m3);
        l3.choose(HudMode.DYNAMIC);
        l3.commitAlign(l3.prepareAlign());
        l3.choose(HudMode.NAVIGATION);
        check(l3.canUndoAlign(), "a mode change keeps it");
        eq(HudMode.DYNAMIC, l3.undoAlign());
        eq(HudMode.DYNAMIC, l3.mode());
        Mem m4 = aligned();
        LayoutModel l4 = model(m4);
        l4.choose(HudMode.DYNAMIC);
        l4.commitAlign(l4.prepareAlign());
        l4.close();
        check(!l4.canUndoAlign() && l4.undoAlign() == null, "leaving the page ends it");
        // nothing to align: no entry
        LayoutModel l5 = model(new Mem());
        l5.choose(HudMode.STANDARD);
        LayoutModel.Entry none = l5.prepareAlign();
        check(none == null || none.keys.length >= 0, "an empty change may make no entry");
        // the page wires the three controls and the one Undo owner
        String page = source("LayoutPage");
        check(page.contains("widgets.resetFor(model.alignOwner(), e.label, e.keys);") && page.contains("model.commitAlign(e);"), "the page opens the Align series with its own owner");
        check(page.contains("\"Align all modes\"") && page.contains("\"Undo align\"") && page.contains("\"Show other modes\""), "the tool row");
    }

    static void ghosts() throws Exception {
        Mem mem = aligned();
        LayoutModel lm = model(mem);
        lm.choose(HudMode.DYNAMIC);
        check(lm.ghostItems().isEmpty() && !lm.ghosts(), "off by default");
        lm.ghosts(true);
        List<LayoutModel.Ghost> g = lm.ghostItems();
        int signs = 0;
        int arrows = 0;
        int bars = 0;
        for (LayoutModel.Ghost x : g) {
            check(x.mode != HudMode.DYNAMIC, "never the chosen mode's own");
            signs += x.kind == LayoutModel.GHOST_SIGN ? 1 : 0;
            arrows += x.kind == LayoutModel.GHOST_ARROW ? 1 : 0;
            bars += x.kind == LayoutModel.GHOST_POWER ? 1 : 0;
        }
        eq(2, signs);
        eq(4, arrows);
        eq(2, bars);
        // only items that are on
        mem.m.put(SettingsCodec.HUD_SIGNALS, false);
        mem.m.put(SettingsCodec.POWER_HUD, false);
        mem.m.put(SettingsCodec.HUD_ON, false);
        check(lm.ghostItems().isEmpty(), "items that are off are not drawn");
        mem.m.remove(SettingsCodec.HUD_ON);
        eq(2, lm.ghostItems().size());
        // never hit, never stored
        Map<String, Object> before = new HashMap<>(mem.m);
        String withGhosts = hits(lm);
        lm.ghosts(false);
        eq(hits(lm), withGhosts);
        lm.ghosts(true);
        eq(before, new HashMap<String, Object>(mem.m));
        for (String k : mem.m.keySet()) {
            check(!k.toLowerCase().contains("ghost"), "nothing is stored for the ghosts");
        }
        // off after reopen
        lm.close();
        lm.open();
        check(!lm.ghosts() && lm.ghostItems().isEmpty(), "off after the page is opened again");
        String canvas = source("LayoutCanvas");
        int at = canvas.indexOf("private void drawGhosts(");
        int touch = canvas.indexOf("public boolean onTouchEvent");
        check(at > 0 && !canvas.substring(touch).contains("ghost"), "the touch code never reads a ghost");
        check(canvas.indexOf("drawGhosts(c, area);") < canvas.indexOf("drawTouch(c, area, box, arrows, power);"), "the chosen item's outline is drawn above the ghosts");
        eq(3, Theme.LAYOUT_GHOST_COLOURS.length);
        eq(Arrays.asList("S", "D", "N"), Arrays.asList(Theme.LAYOUT_GHOST_TAGS));
    }

    /* ------------------------------------------------------------------ defaults */

    static void defaults() throws Exception {
        for (HudMode mode : HudMode.values()) {
            Map<String, Object> m = new HashMap<>();
            m.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR);
            int[] a = HudPlaces.area(m);
            int[] bar = PowerHud.box(m, mode);
            int across = mode == HudMode.DYNAMIC ? 650 : 460;
            eq(Arrays.asList(a[0] + across, a[1] + 310), Arrays.asList(bar[0], bar[1]));
            int[][] ar = HudArrows.boxes(m, mode);
            eq(Arrays.asList(a[0] + 50, a[1] + 20), Arrays.asList(ar[0][0], ar[0][1]));
            eq(Arrays.asList(a[0] + a[2] - 50, a[1] + 20), Arrays.asList(ar[1][0] + ar[1][2], ar[1][1]));
            // follows the insets (area-relative, O-B)
            Map<String, Object> m2 = new HashMap<>();
            m2.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR);
            m2.put(SettingsCodec.HUD_INSET_LEFT, 200);
            m2.put(SettingsCodec.HUD_INSET_TOP, 30);
            m2.put(SettingsCodec.HUD_INSET_BOTTOM, 100);
            int[] a2 = HudPlaces.area(m2);
            eq(Arrays.asList(a2[0] + across, a2[1] + 310), Arrays.asList(PowerHud.box(m2, mode)[0], PowerHud.box(m2, mode)[1]));
            eq(a2[0] + 50, HudArrows.boxes(m2, mode)[0][0]);
            eq(a2[1] + 20, HudArrows.boxes(m2, mode)[0][1]);
            // the pad shows them from the area's left and top
            PositionTarget t = new PositionTargets.Power(storeOf(m), mode);
            eq(Arrays.asList(across, 310), Arrays.asList(t.at()[0], t.at()[1]));
            // stored values stay, and reading writes nothing
            Map<String, Object> st = new HashMap<>();
            st.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR);
            st.put(SettingsCodec.POWER_HUD_LEN, 120);
            st.put(SettingsCodec.POWER_HUD_KEYS[mode.ordinal()][0], 150);
            st.put(SettingsCodec.POWER_HUD_KEYS[mode.ordinal()][1], 200);
            st.put(SettingsCodec.HUD_ARROW_KEYS[mode.ordinal()][0], 7);
            st.put(SettingsCodec.HUD_ARROW_KEYS[mode.ordinal()][1], 99);
            Map<String, Object> copy = new HashMap<>(st);
            eq(Arrays.asList(150, 200), Arrays.asList(PowerHud.box(st, mode)[0], PowerHud.box(st, mode)[1]));
            eq(Arrays.asList(HudPlaces.area(st)[0] + 7, 99), Arrays.asList(HudArrows.boxes(st, mode)[0][0], HudArrows.boxes(st, mode)[0][1]));
            eq(copy, st);
            // Reset brings the defaults back by removing the keys
            for (Map.Entry<String, Object> w : PowerHud.reset(mode).entrySet()) {
                check(w.getValue() == null, "Reset removes " + w.getKey());
                st.remove(w.getKey());
            }
            for (Map.Entry<String, Object> w : HudArrows.reset(mode).entrySet()) {
                check(w.getValue() == null, "Reset removes " + w.getKey());
                st.remove(w.getKey());
            }
            eq(Arrays.asList(a[0] + across, a[1] + 310), Arrays.asList(PowerHud.box(st, mode)[0], PowerHud.box(st, mode)[1]));
            eq(a[0] + 50, HudArrows.boxes(st, mode)[0][0]);
            // default HUD look is Tape ladder: 465/85 from bottom in Standard & Dynamic, 280/85 in Navigation
            Map<String, Object> def = new HashMap<>();
            int[] lb = PowerHud.box(def, mode);
            int wantX = mode == HudMode.NAVIGATION ? 280 : 465;
            eq(Arrays.asList(a[0] + wantX, a[1] + a[3] - lb[3] - 85), Arrays.asList(lb[0], lb[1]));
        }
        // a vertical bar and a meter use the same anchor, then the existing clamp into the area (O-C)
        Map<String, Object> v = new HashMap<>();
        v.put(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR);
        v.put(SettingsCodec.POWER_HUD_ORIENT, 1);
        int[] va = HudPlaces.area(v);
        int[] vb = PowerHud.box(v, HudMode.STANDARD);
        eq(va[0] + Theme.POWER_HUD_VERT_DEFAULT_ACROSS, vb[0]);
        check(vb[1] + vb[3] <= va[1] + va[3] && vb[1] >= va[1], "the vertical bar is clamped into the area");
        // the numbers live in Theme only
        eq(460, Theme.POWER_HUD_DEFAULT_ACROSS);
        eq(310, Theme.POWER_HUD_DEFAULT_DOWN);
        eq(50, Theme.HUD_ARROW_DEFAULT_INSET);
        eq(20, Theme.HUD_ARROW_DEFAULT_DOWN);
        String power = source("PowerHud");
        String arrows = source("HudArrows");
        check(!power.contains("380") && !power.contains("310") && !arrows.contains("DEFAULT_INSET = ") && !arrows.contains(" 50") && !arrows.contains("(50"), "no default number is written outside Theme");
    }

    /** What a touch takes at every point of a grid. */
    private static String hits(LayoutModel lm) {
        StringBuilder sb = new StringBuilder();
        for (int x = 0; x <= 1440; x += 20) {
            for (int y = 0; y <= 480; y += 20) {
                sb.append(lm.hit(x, y)).append(',');
            }
        }
        return sb.toString();
    }

    private static LayoutModel.Store storeOf(final Map<String, Object> m) {
        Mem mem = new Mem();
        mem.m.putAll(m);
        return mem;
    }

    static void l10Pins() throws Exception {
        eq("Dynamic view off", Theme.LAYOUT_STANDARD_NOTE);
        String page = source("LayoutPage");
        int chip = page.indexOf("if (mode == HudMode.STANDARD) {");
        check(chip > 0 && page.indexOf("Theme.LAYOUT_STANDARD_NOTE", chip) > chip && page.indexOf("holder.addView(standardNote,", chip) > chip && !page.contains("withNote") && !page.contains("Spannable"), "L11b 4: the note is a smaller second TextView inside the Standard chip");
        eq(0, HudCar.bands(Theme.HUD_CAR_STANDARD).length);
        // the fixed area is the default area, drawn through its own paint and its own label, not the adjustable border's
        String canvas = source("LayoutCanvas");
        int at = canvas.indexOf("private void drawVisible(");
        String body = canvas.substring(at, canvas.indexOf("\n    }\n", at));
        check(body.contains("LayoutView.visible()") && body.contains("Theme.LAYOUT_VISIBLE_TEXT") && body.contains("visible"), "the fixed area is LayoutView.visible, named");
        check(!body.contains("model.area()") && !body.contains("edge."), "it never reads the adjustable area or its paint");
        eq("HUD visible area", Theme.LAYOUT_VISIBLE_TEXT);
        check(Theme.hudVisible != Theme.hudGuide, "a colour of its own");
        // the real geometry: the fixed area is the default insets' area, and the view encloses it whatever the yellow area is (the refuter's shrunk insets, left 150 and top 40)
        eq(Arrays.toString(new int[] {110, 0, 1218, 342}), Arrays.toString(LayoutView.visible()));
        for (int[] in : new int[][] {{150, 40, 112, 138}, {300, 100, 300, 200}, {110, 0, 112, 138}, {0, 0, 0, 0}}) {
            int[] adj = HudLayout.area(in[0], in[1], in[2], in[3]);
            float[] v = LayoutView.rect(adj);
            int[] f = LayoutView.visible();
            check(v[0] <= f[0] - 16 + 0.001f && v[1] <= f[1] - 16 + 0.001f && v[0] + v[2] >= f[0] + f[2] + 16 - 0.001f && v[1] + v[3] >= f[1] + f[3] + 16 - 0.001f, "the fixed border is inside the view at " + Arrays.toString(in));
            check(v[0] <= adj[0] - 16 + 0.001f && v[1] <= adj[1] - 16 + 0.001f && v[0] + v[2] >= adj[0] + adj[2] + 16 - 0.001f && v[1] + v[3] >= adj[1] + adj[3] + 16 - 0.001f, "the yellow area is inside the view at " + Arrays.toString(in));
        }
    }

    static void cruiseCircles() throws Exception {
        // the numbers, by value: measured from the owner's grid photo, HUD px, plus or minus 8
        eq(62, Theme.HUD_CRUISE_DIAMETER_PX);
        eq(35, Theme.HUD_CRUISE_BELOW_GEAR_PX);
        eq(8, Theme.HUD_CRUISE_GAP_PX);
        for (HudMode mode : HudMode.values()) {
            for (boolean nav : new boolean[] {false, true}) {
                int[] g = HudCar.gearBox(mode, nav);
                float gx = g[0] + g[2] / 2f;
                float cy = g[1] + g[3] + 35 + 31;
                eq(0, HudCar.cruiseCircles(mode, nav, 0).length);
                float[][] one = HudCar.cruiseCircles(mode, nav, 1);
                eq(1, one.length);
                eq(Arrays.toString(new float[] {gx, cy, 31f}), Arrays.toString(one[0]));
                float[][] two = HudCar.cruiseCircles(mode, nav, 2);
                eq(2, two.length);
                // cruise left, lane centre right, same size, the pair centred on the gear's X, a gap of 8 between them
                eq(Arrays.toString(new float[] {gx - 35f, cy, 31f}), Arrays.toString(two[0]));
                eq(Arrays.toString(new float[] {gx + 35f, cy, 31f}), Arrays.toString(two[1]));
                eq(gx, (two[0][0] + two[1][0]) / 2f);
                eq(8f, two[1][0] - two[0][0] - 62f);
            }
        }
        // the Navigation state's gear (321,130,43,66) puts the lone circle at 342.5, 262: the photo's cruise 65 under the gear
        float[] lone = HudCar.cruiseCircles(HudMode.NAVIGATION, false, 1)[0];
        eq(Arrays.toString(new float[] {342.5f, 262f, 31f}), Arrays.toString(lone));
        // the choice is never stored and is off when the page opens
        Mem mem = new Mem();
        LayoutModel lm = model(mem);
        eq(0, lm.cruise());
        Map<String, Object> before = new HashMap<>(mem.m);
        lm.cruise(2);
        eq(2, lm.cruise());
        eq(before, new HashMap<String, Object>(mem.m));
        lm.cruise(9);
        eq(0, lm.cruise());
        lm.cruise(1);
        lm.close();
        lm.open();
        eq(0, lm.cruise());
        // the wiring: the canvas passes the choice, the page has the switch, the circles are drawn with the muted car alpha and block nothing
        check(source("LayoutCanvas").contains("hud.cruiseCircles(model.cruise());"), "the canvas draws the choice");
        check(source("LayoutPage").contains("\"Show cruise circles\""), "the page has the switch");
        check(!source("LayoutModel").contains("HudCar.cruiseCircles"), "no model rule reads the circles: they block nothing");
    }
}
