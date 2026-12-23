package com.zkerhub.link.app;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain-JVM tests for the map page of the redesign (map-redesign B2, builder 06): Option A's layout numbers, the sheet's auto-pan, the
 * country background and its reader, the grey layer and the Coverage view, the budgets, day and night without a recreate, and the
 * contrast of every background colour. The rows are the case table of M4 (C1 to C13) and refuter-02's rows 8, 10 to 12 and 14 to 17.
 * The views cannot run on the JVM: what they do is pinned in source, and what only a screen shows (a rendered shot, a frame time, a
 * finger on the car) is not tested here and is named SKIPPED in the report.
 */
public final class MapUiTests {
    private static final float[] FONTS = {1.0f, 1.3f};
    private static final int[] WINDOWS_DP = {849, 697};
    private static final float DENSITY = 1.5f;

    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();
    private static OsmLimits real;
    private static MapGeometry realGeometry;

    private interface Body {
        void run() throws Exception;
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("B2 tokens: the 48 dp row, 44 dp visual and 48 dp touch, the 420 dp sheet, the chip 40 dp; the old 76/80/240 dp tokens are gone", MapUiTests::tokens);
        run("C1: top row, pill, sheet and legend card never overlap and the sheet fits the map, four windows (1600x849, 1600x697, font 1.0, 1.3)", MapUiTests::layoutNeverOverlaps);
        run("C1: every control is touched at 48 dp and looked at at 44 (chips 40); the pad is what is left", MapUiTests::targets);
        run("C2, row 15: a road under the sheet at the east edge is panned clear of the sheet, the pill and the edges; one already clear does not move", MapUiTests::autoPan);
        run("C2, row 15: the pan is one eased move that ends exactly, a new one starts from where the view is, and a frame loop lives only while it runs", MapUiTests::oneMove);
        run("C3: a picked untagged stretch highlights its own records only, for Singapore and Malaysia, and the sheet says No limit", MapUiTests::untaggedPick);
        run("C4, rows 10, 11: grey lines from 50 m per pixel in, none below; the tagged call never gets a grey line and the grey call only grey", MapUiTests::greyThreshold);
        run("C7, row 10: each layer has its own budget; tagged roads are never thinned for grey lines or the background, over Singapore and Kuala Lumpur", MapUiTests::budgets);
        run("C4, row 16: a grey pick stays highlighted when zoomed out past the threshold, and the sheet is not closed by a zoom", MapUiTests::pickSurvivesZoom);
        run("C5: a school-zone stretch hides Save, the stepper and the chips and shows the badge; the zone text stays", MapUiTests::schoolZone);
        run("C6, row 12: the Coverage view has its own legend (Tagged, No tag) and two colours equal to no band, no edit, no selection, no dot colour, day and night", MapUiTests::coverage);
        run("row 11: the legend's No tag entry is there only while the grey lines are drawn", MapUiTests::legendFollowsGrey);
        run("M3, M3a: mapbg.bin reads: land and borders in two tiers, five zoom bands thinning, names by the rule (Latin, airports and checkpoints one each)", MapUiTests::backgroundReads);
        run("M3: a damaged or foreign background file reads as none, never as an error; the fine box is the tool's", MapUiTests::backgroundDamaged);
        run("row 14: the background is made once on the load thread; bands share arrays; a frame builds nothing, and a day or night change only sets paints", MapUiTests::backgroundCache);
        run("C8, row 8: day or night makes no recreate and loads nothing again; view, pick (by stretch), unsaved limit and Coverage are put back", MapUiTests::dayNight);
        run("C13: land, sea, coast, border, place text, every line colour: contrast against land and sea, day and night", MapUiTests::contrast);
        run("C12: a 2 km stretch, a 5 m stretch and the Causeway are each tapped from a finger's distance at three zooms", MapUiTests::extremes);
        run("M13: one mark for a place (Changi, Tuas, Johor Bahru, Malacca once each), landmark coordinates within 2 km of the data's, the real file has no untranslated name", MapUiTests::onePlace);
        run("M14: a tap 10 px from a coloured road always finds a road; an edited untagged road is tapped at every zoom", MapUiTests::tapNeverMisses);
        run("M13: an untagged road is tapped only while the grey lines are drawn or in Coverage; the sheet keeps a gap below", MapUiTests::tapAndSheet);
        run("M11: the Edits list shows the day the limit was last changed", MapUiTests::editsListDate);
        System.out.println("map ui tests: " + passed + " passed, " + failures.size() + " failed");
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " map ui tests failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   map ui " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL map ui " + name + ": " + t);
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

    private static String readTool(String path) throws IOException {
        return new String(Files.readAllBytes(probeDir.resolve("../tools/" + path).normalize()), StandardCharsets.UTF_8);
    }

    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(probeDir.resolve(path)), StandardCharsets.UTF_8);
    }

    /** The source with comments taken out, so a word in a comment is not code. */
    private static String code(String file) throws IOException {
        return read("src/com/zkerhub/link/app/" + file + ".java").replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
    }

    private static String flat(String s) {
        return s.replaceAll("\\s+", "");
    }

    private static String body(String src, String head) {
        int at = src.indexOf(head);
        check(at >= 0, "no " + head);
        int end = src.indexOf("\n    }\n", at);
        return src.substring(at, end < 0 ? src.length() : end);
    }

    private static OsmLimits real() throws IOException {
        if (real == null) {
            try (java.io.InputStream in = Files.newInputStream(probeDir.resolve("res/raw/limits.bin"))) {
                real = OsmLimits.load(in);
            }
        }
        return real;
    }

    private static MapGeometry geometry() throws Exception {
        if (realGeometry == null) {
            realGeometry = MapGeometry.build(real());
        }
        return realGeometry;
    }

    /* ------------------------------------------------------------------ layout */

    static void tokens() throws Exception {
        eq(48, Theme.MAP_TOP_ROW_DP);
        eq(44, Theme.MAP_VISUAL_DP);
        eq(48, Theme.MAP_TARGET_DP);
        eq(40, Theme.MAP_CHIP_DP);
        eq(420, Theme.MAP_SHEET_W_DP);
        eq(50f, Theme.MAP_GREY_BELOW_M_PER_PX);
        check(Theme.MAP_TARGET_DP >= 48, "the car's touch minimum");
        String theme = code("Theme");
        for (String gone : new String[] {"MAP_CONTROL_DP", "MAP_STEP_BUTTON_DP", "MAP_MIN_HEIGHT_DP"}) {
            check(!theme.contains(gone), gone + " is back");
        }
        // The new tokens sit in one block of the Theme
        int first = theme.indexOf("static final int MAP_TOP_ROW_DP;");
        int last = theme.indexOf("static final int MAP_SWATCH_RADIUS_DP;");
        check(first > 0 && last > first, "one declaration block");
        check(theme.indexOf("MAP_SHEET_W_DP", first) < last && theme.indexOf("MAP_MAX_GREY_SEGMENTS", first) < last
                && theme.indexOf("MAP_MAX_BACKGROUND_SEGMENTS", first) < last && theme.indexOf("MAP_PAN_MS", first) < last, "the layout, budget and pan tokens are in the block");
    }

    /** The map's size in dp on a window: the page less its padding, the 48 dp row (or the title's line, if more) and a shown Undo bar. */
    private static float[] map(int windowDp, float font) {
        float row = Math.max(Theme.MAP_TOP_ROW_DP, Theme.TEXT_TITLE_SP * 1.25f * font);
        float undo = Theme.TOUCH_MIN_DP + 3 * Theme.GAP_DP;
        return new float[] {1600 - 2 * Theme.PAGE_PAD_DP, windowDp - 2 * Theme.PAGE_PAD_DP - row - undo};
    }

    /** The tallest sheet: a two-line title, a four-line note, the stepper, two rows of chips, the badge or two rows of buttons, and the padding. */
    private static float sheetContent(float font) {
        float line = 1.25f * font;
        return 2 * Theme.MAP_SHEET_PAD_DP + 2 * Theme.TEXT_PRIMARY_SP * line + 4 * Theme.TEXT_SECONDARY_SP * line + 6 * Theme.TARGET_GAP_DP
                + Theme.MAP_TARGET_DP + 2 * Theme.MAP_TARGET_DP + 2 * Theme.MAP_TARGET_DP;
    }

    static void layoutNeverOverlaps() throws Exception {
        int cases = 0;
        for (int window : WINDOWS_DP) {
            for (float font : FONTS) {
                float[] m = map(window, font);
                float w = m[0];
                float h = m[1];
                String at = "1600x" + window + " font " + font + ": map " + w + "x" + h;
                MapLayout.Box pill = MapLayout.pill(w, 5);
                check(pill.left >= 0 && pill.right <= w && pill.top >= 0 && pill.bottom <= h, "the pill is in the map, " + at);
                MapLayout.Box sheet = MapLayout.sheet(w, h, sheetContent(font));
                check(sheet.left >= 0 && sheet.right <= w && sheet.top >= 0 && sheet.bottom <= h, "the sheet is in the map, " + at);
                check(sheet.bottom <= h - Theme.MAP_OVERLAY_GAP_DP && sheet.top >= Theme.MAP_OVERLAY_GAP_DP, "a gap above and below the sheet, " + at);
                check(!sheet.overlaps(pill), "sheet and pill do not meet, " + at);
                check(pill.left - sheet.right >= Theme.MAP_OVERLAY_GAP_DP - 2 * MapLayout.pad() - 0.001f, "a gap between sheet and pill, " + at);
                // The legend card, as wide and tall as it may be, with the sheet shown and without it
                for (boolean open : new boolean[] {true, false}) {
                    float maxW = MapLayout.legendMaxWidth(w, open);
                    check(maxW > 400, "the legend has room: " + maxW + ", " + at);
                    float rowDp = Theme.TEXT_SECONDARY_SP * 1.25f * font + Theme.GAP_DP;
                    MapLayout.Box legend = MapLayout.legend(h, maxW, Theme.MAP_TARGET_DP + 3 * rowDp + 2 * Theme.MAP_OVERLAY_GAP_DP);
                    check(legend.left >= 0 && legend.right <= w && legend.top >= 0, "the legend is in the map, " + at);
                    check(!legend.overlaps(pill), "legend and pill do not meet, " + at);
                    if (open) {
                        check(!legend.overlaps(sheet), "legend and sheet do not meet, " + at);
                    }
                    cases++;
                }
                // A sheet taller than the map is cut to the room and scrolls: it never passes the map less the gaps
                MapLayout.Box tall = MapLayout.sheet(w, h, 5000);
                check(tall.height() <= MapLayout.sheetRoom(h) + 0.001f && tall.bottom <= h - Theme.MAP_OVERLAY_GAP_DP + 0.001f, "a tall sheet is cut, " + at);
                // The map is the whole page under the row: the sheet and the pill do not take its height
                check(h >= 697 - 2 * Theme.PAGE_PAD_DP - 2 * 48 - Theme.TOUCH_MIN_DP - 3 * Theme.GAP_DP - 0.5f - 12, "the map keeps its height, " + at);
            }
        }
        eq(8, cases);
        // The page builds its margins from these numbers
        String act = code("CorrectionsActivity");
        check(act.contains("sheetAt.rightMargin = Ui.dp(this, MapLayout.sheetRightMargin());"), "the sheet's margin is MapLayout's");
        check(act.contains("legendAt.rightMargin = Ui.dp(this, MapLayout.legendRightMargin(editor.open()));"), "the legend's room follows the sheet");
        check(act.contains("new FrameLayout.LayoutParams(Ui.dp(this, Theme.MAP_SHEET_W_DP), Theme.WINDOW_WRAP, Theme.GRAVITY_RIGHT_TOP)"), "a 420 dp sheet, as tall as its content");
        check(flat(act).contains("pillAt.topMargin=Ui.dp(this,Theme.MAP_OVERLAY_GAP_DP-MapLayout.pad());"), "the pill's place is MapLayout's");
        check(act.contains("top.setMinimumHeight(Ui.dp(this, Theme.MAP_TOP_ROW_DP));"), "a 48 dp top row");
        check(act.indexOf("top.addView(MapUi.button(this, \"‹ Back\"") > 0 && act.indexOf("top.addView(tabs);") > act.indexOf("top.addView(title, "), "Back, the title, then the tabs, in one row");
    }

    static void targets() throws Exception {
        String ui = code("MapUi");
        check(ui.contains("b.setMinHeight(Ui.dp(c, Theme.MAP_TARGET_DP));"), "a button is 48 dp high at least");
        check(ui.contains("b.setMinWidth(Ui.dp(c, minWidthDp));"), "and as wide as it is asked");
        check(ui.contains("int pad = Ui.dp(c, MapLayout.pad(visualDp));") && ui.contains("layers.setLayerInset(0, pad, pad, pad, pad);"), "the shape is inset by the pad");
        eq(2f, MapLayout.pad());
        eq(4f, MapLayout.pad(Theme.MAP_CHIP_DP));
        String panel = code("EditorPanel");
        eq(0L, Pattern.compile("(?<!Map)Ui\\.button\\(").matcher(panel).results().count());
        check(panel.contains("MapUi.button(context, \"×\", false, Theme.MAP_TARGET_DP, Theme.MAP_VISUAL_DP"), "a close button at the target size");
        check(panel.contains("Theme.MAP_TARGET_DP, Theme.MAP_CHIP_DP"), "the chips are 40 dp");
        // The stepper (kept from the old stepperLook test): minus and plus are the target's width, not weighted, the value at its own 26 sp between them
        eq(26, Theme.MAP_VALUE_SP);
        String ctor = body(panel, "EditorPanel(Context context, Corrections corrections, Host host)");
        check(ctor.contains("value.setTextSize(Theme.MAP_VALUE_SP);"), "the value at its own size");
        int from = ctor.indexOf("stepper = Ui.row(context)");
        int to = ctor.indexOf("view.addView(stepper");
        check(from > 0 && to > from, "the stepper block");
        String block = ctor.substring(from, to);
        eq(2, count(block, "new LinearLayout.LayoutParams(Ui.dp(context, Theme.MAP_TARGET_DP), Theme.WINDOW_WRAP)"));
        check(!block.contains("Ui.weighted(") && !block.contains("Theme.VALUE_WIDTH_DP"), "the stepper buttons are not weighted and the value takes the room between");
        // Every control of the page: the zoom pill, the segments, Back, the sheet
        String act = code("CorrectionsActivity");
        check(act.contains("MapUi.zoomCell(this, \"+\"") && act.contains("MapUi.zoomCell(this, \"−\"") && act.contains("MapUi.cell(this, \"All\"") && act.contains("MapUi.gpsCell(this,"), "the pill cells");
        check(code("MapUi").contains("b.setMinHeight(Ui.dp(c, Theme.MAP_TARGET_DP));\n        b.setMinWidth(Ui.dp(c, Theme.MAP_TARGET_DP));"), "a pill cell is 48 by 48 at least");
        // The page's notice and Undo bar keep their 56 dp buttons (the design does not size them); every control of the map page is a MapUi one
        eq(3L, Pattern.compile("(?<!Map)Ui\\.button\\(").matcher(act).results().count());
        for (String kept : new String[] {"Ui.button(this, \"Restore backup\"", "Ui.button(this, \"Dismiss\"", "Ui.button(this, \"Undo\""}) {
            check(act.contains(kept), kept);
        }
        check(Theme.MAP_HIT_RADIUS_DP * 2 >= Theme.MAP_TARGET_DP, "a tap on a road reaches at least a 48 dp target");
        // The legend is no target
        check(!code("LegendView").contains("setOnClickListener") && !code("LegendView").contains("onTouchEvent"), "the legend is not a touch target");
    }

    private static int count(String s, String part) {
        int n = 0;
        for (int at = s.indexOf(part); at >= 0; at = s.indexOf(part, at + part.length())) {
            n++;
        }
        return n;
    }

    /* ------------------------------------------------------------------ auto-pan */

    static void autoPan() throws Exception {
        for (int window : WINDOWS_DP) {
            for (float font : FONTS) {
                float[] m = map(window, font);
                float wPx = m[0] * DENSITY;
                float hPx = m[1] * DENSITY;
                MapLayout.Box free = MapLayout.free(wPx, hPx, true, DENSITY);
                MapLayout.Box sheet = MapLayout.sheet(m[0], m[1], sheetContent(font));
                MapLayout.Box sheetPx = new MapLayout.Box(sheet.left * DENSITY, sheet.top * DENSITY, sheet.right * DENSITY, sheet.bottom * DENSITY);
                MapLayout.Box pill = MapLayout.pill(m[0], 5);
                MapLayout.Box pillPx = new MapLayout.Box(pill.left * DENSITY, pill.top * DENSITY, pill.right * DENSITY, pill.bottom * DENSITY);
                String at = "1600x" + window + " font " + font;
                check(free.right <= sheetPx.left - Theme.MAP_PAN_MARGIN_DP * DENSITY + 0.5f, "the free area ends before the sheet, " + at);
                // A road in the right third, under the sheet, and one at the east edge near the bottom corner
                MapLayout.Box[] roads = {
                    new MapLayout.Box(wPx * 0.70f, hPx * 0.30f, wPx * 0.78f, hPx * 0.40f),
                    new MapLayout.Box(wPx - 40, hPx - 90, wPx - 10, hPx - 30),
                    new MapLayout.Box(wPx * 0.80f, 5, wPx * 0.95f, 60),
                    new MapLayout.Box(-80, hPx * 0.5f, -20, hPx * 0.6f)};
                for (MapLayout.Box road : roads) {
                    float[] by = MapLayout.panFor(road, free);
                    MapLayout.Box moved = new MapLayout.Box(road.left + by[0], road.top + by[1], road.right + by[0], road.bottom + by[1]);
                    check(moved.left >= free.left - 0.01f && moved.right <= free.right + 0.01f && moved.top >= free.top - 0.01f && moved.bottom <= free.bottom + 0.01f,
                            "the road is in the free area after the move, " + at + " " + Arrays.toString(by));
                    check(!moved.overlaps(sheetPx) && !moved.overlaps(pillPx), "the road is clear of the sheet and the pill, " + at);
                    check(moved.left >= 0 && moved.right <= wPx && moved.top >= 0 && moved.bottom <= hPx, "the road is in the view (clamped), " + at);
                }
                // A road already clear does not move
                MapLayout.Box clear = new MapLayout.Box(free.left + 50, free.top + 50, free.left + 150, free.top + 120);
                eq(0f, MapLayout.panFor(clear, free)[0]);
                eq(0f, MapLayout.panFor(clear, free)[1]);
                // A road longer than the room is centred, never pushed off the other side
                MapLayout.Box wide = new MapLayout.Box(free.left - 400, free.top + 10, free.right + 400, free.top + 40);
                float[] by = MapLayout.panFor(wide, free);
                check(Math.abs((wide.left + wide.right) / 2 + by[0] - (free.left + free.right) / 2) < 0.01f, "a road wider than the room is centred, " + at);
            }
        }
        // Without a sheet the free area reaches the pill, not the sheet's column
        MapLayout.Box withSheet = MapLayout.free(2400, 1000, true, DENSITY);
        MapLayout.Box without = MapLayout.free(2400, 1000, false, DENSITY);
        check(without.right > withSheet.right + Theme.MAP_SHEET_W_DP * DENSITY - 1, "no sheet, more room");
        // The map view uses it with the sheet, and a pick moves the view once through the motion
        String view = code("MapView");
        check(view.contains("MapLayout.panFor(road, MapLayout.free(getWidth(), getHeight(), sheetOpen, density))") && view.contains("motion.start(by[0], by[1]);"), "keepClear pans by panFor over free");
        check(code("CorrectionsActivity").contains("mapView.keepClear(MapGeometry.bounds(geometry.segmentsOf(s.records)), true);"), "a picked stretch is kept clear of the sheet");
    }

    static void oneMove() throws Exception {
        final long[] now = {1000};
        MapPan pan = new MapPan(new Anim.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        });
        float[] out = new float[2];
        check(!pan.running(), "nothing runs at rest");
        pan.start(0, 0);
        check(!pan.running(), "a zero move is no move");
        pan.start(300, -120);
        check(pan.running(), "a move runs");
        float sx = 0;
        float sy = 0;
        float last = -1;
        int steps = 0;
        while (pan.running() && steps < 1000) {
            now[0] += 16;
            pan.step(out);
            sx += out[0];
            sy += out[1];
            check(out[0] >= last - 0.001f || last < 0 || out[0] >= 0, "it only goes one way");
            last = out[0];
            steps++;
        }
        check(!pan.running(), "it ends");
        check(Math.abs(sx - 300) < 0.01f && Math.abs(sy + 120) < 0.01f, "it ends exactly where asked: " + sx + ", " + sy);
        check(steps * 16 >= Theme.MAP_PAN_MS - 16 && steps * 16 <= Theme.MAP_PAN_MS + 32, "it takes the Theme time: " + steps * 16 + " ms");
        pan.step(out);
        eq(0f, out[0]);
        eq(0f, out[1]);
        // A second move starts from the view as it is: the sum is the second move alone
        pan.start(100, 0);
        now[0] += 150;
        pan.step(out);
        float part = out[0];
        check(part > 0 && part < 100, "part of the way");
        pan.start(-50, 0);
        float total = 0;
        for (int i = 0; i < 100 && pan.running(); i++) {
            now[0] += 16;
            pan.step(out);
            total += out[0];
        }
        check(Math.abs(total + 50) < 0.01f, "the new move is its own: " + total);
        // A finger stops it where it is
        pan.start(200, 0);
        pan.cancel();
        check(!pan.running(), "cancel stops it");
        // No frame loop is left running by any of it, and the view holds none of its own
        eq(0, Anim.frameLoops());
        String motion = code("MapMotion");
        check(motion.contains("frames.start();") && flat(motion).contains("if(!pan.running()){frames.stop();}"), "the loop stops when the move does");
        check(flat(motion).contains("pan.cancel();frames.stop();"), "cancel stops the loop");
        String view = code("MapView");
        for (String bad : new String[] {"Anim.Frames", "Choreographer", "postOnAnimation", "postInvalidateOnAnimation", "ValueAnimator", "postDelayed"}) {
            check(!view.contains(bad), "MapView holds " + bad);
        }
        check(view.contains("motion.cancel();") && count(view, "motion.cancel();") >= 4, "a finger, a zoom, a fit and a show stop the move");
        check(code("CorrectionsActivity").contains("mapView.stopMotion();"), "leaving the screen stops it");
    }

    /* ------------------------------------------------------------------ grey layer and budgets */

    static void untaggedPick() throws Exception {
        OsmLimits map = real();
        Corrections cor = new Corrections(map, new EditStore());
        MapGeometry geo = geometry();
        boolean sg = false;
        boolean my = false;
        for (int r = 0; r < map.recordCount() && !(sg && my); r++) {
            if (map.limitOf(r) != 0 || (!map.editable(r) && map.malaysiaOf(r))) {
                continue;
            }
            boolean mal = map.malaysiaOf(r);
            if ((mal && my) || (!mal && sg)) {
                continue;
            }
            Corrections.Stretch s = cor.stretchOf(r);
            if (s.records.length == 0 || s.id < 0) {
                continue;
            }
            // The stretch is part of its way: the lines of the pick are its records' lines, not the way's
            int way = 0;
            for (int q = map.recordOfWay(map.wayOf(r)); q < map.recordCount() && map.wayOf(q) == map.wayOf(r); q++) {
                way++;
            }
            if (way == s.records.length) {
                continue;
            }
            float[] lines = geo.segmentsOf(s.records);
            int segments = 0;
            for (int rec : s.records) {
                segments += map.nodesOf(rec) - 1;
            }
            eq(segments * 4, lines.length);
            Set<Integer> mine = new HashSet<>();
            for (int rec : s.records) {
                mine.add(rec);
            }
            for (int q = map.recordOfWay(map.wayOf(r)); q < map.recordCount() && map.wayOf(q) == map.wayOf(r); q++) {
                if (!mine.contains(q) && map.stretchOf(q) == s.id) {
                    throw new AssertionError("a record of the stretch is missing");
                }
            }
            check(s.mapText().startsWith("No limit tag"), "the sheet says there is no limit tag: " + s.mapText());
            check(s.original == 0, "no map limit");
            if (mal) {
                my = true;
                eq(Corrections.NO_TAG_MY, s.mapText());
            } else {
                sg = true;
                eq(Corrections.NO_TAG_SG, s.mapText());
            }
        }
        check(sg && my, "found an untagged stretch of a longer way in Singapore (" + sg + ") and in Malaysia (" + my + ")");
        // The stepper starts from the sheet's value and offers every quick chip; Save is the one writer (pinned in the panel)
        String panel = code("EditorPanel");
        check(panel.contains("pending.reset(initial(e, s.shown()));"), "the sheet starts from the map's value for an untagged stretch");
    }

    /** Records of a sink by colour, for a frame. */
    private static final class Count implements MapGeometry.Sink {
        final int[] segments = new int[Theme.MAP_BUCKETS];

        @Override
        public void lines(int bucket, float[] pts, int count) {
            segments[bucket] += count / 4;
        }

        int tagged() {
            int n = 0;
            for (int b = 1; b < segments.length; b++) {
                n += segments[b];
            }
            return n;
        }
    }

    private static MapViewport view(MapGeometry g, double lat, double lon, double mPerPx) {
        MapViewport vp = new MapViewport(g);
        vp.resize(2400, 1274);
        vp.focus(g.xOf(lon), g.yOf(lat), 2400 * mPerPx);
        return vp;
    }

    static void greyThreshold() throws Exception {
        check(MapLayout.greyShown(50, false), "drawn at the threshold");
        check(MapLayout.greyShown(10, false), "drawn closer");
        check(!MapLayout.greyShown(50.1, false), "hidden past it");
        check(!MapLayout.greyShown(600, false), "hidden at the fit view");
        check(MapLayout.greyShown(600, true) && MapLayout.greyShown(5000, true), "the Coverage view shows them at every zoom");
        MapGeometry g = geometry();
        double[] box = new double[4];
        // Singapore and Kuala Lumpur at 20 m per pixel: grey lines exist, in the grey call only
        for (double[] at : new double[][] {{1.3521, 103.8198}, {3.139, 101.6869}}) {
            MapViewport vp = view(g, at[0], at[1], 20);
            vp.cullBox(box, 2.6f);
            Count tagged = new Count();
            Count grey = new Count();
            g.resetTiers();
            g.drawWithin(vp.level(), Theme.MAP_MAX_SEGMENTS, box[0], box[1], box[2], box[3], tagged);
            g.drawGreyWithin(vp.level(), Theme.MAP_MAX_GREY_SEGMENTS, box[0], box[1], box[2], box[3], grey);
            eq(0, tagged.segments[MapGeometry.GREY]);
            check(tagged.tagged() > 100, "tagged roads are drawn: " + tagged.tagged());
            check(grey.segments[MapGeometry.GREY] > 50, "grey lines are drawn at " + at[0] + ": " + grey.segments[MapGeometry.GREY]);
            eq(0, grey.tagged());
        }
        // The page draws them only when the zoom says so, and the selection outside that condition (C4, row 16)
        String view = code("MapView");
        int open = view.indexOf("protected void onDraw");
        String draw = view.substring(open, view.indexOf("private void stroke("));
        check(flat(draw).contains("if(MapLayout.greyShown(metresPerPx,coverage)){geometry.drawGreyWithin("), "the grey call is behind the threshold");
        check(draw.indexOf("drawGreyWithin(") < draw.indexOf("drawWithin("), "grey under the tagged roads");
        // The edits and the selection follow the roads with nothing between: not inside the grey threshold or any other condition
        check(flat(draw).contains("c.drawLines(edited,editedPaint);c.drawLines(selected,selectedPaint);c.restore();"), "the selection is drawn whatever the zoom");
    }

    static void budgets() throws Exception {
        MapGeometry g = geometry();
        double[] box = new double[4];
        int worstTagged = 0;
        int worstGrey = 0;
        int greyViews = 0;
        int underBudget = 0;
        for (double[] at : new double[][] {{1.3521, 103.8198}, {3.139, 101.6869}, {1.4927, 103.7414}, {4.5975, 101.0901}}) {
            for (double mPerPx : new double[] {50, 45, 40, 35, 30, 25, 20, 15, 10, 5}) {
                MapViewport vp = view(g, at[0], at[1], mPerPx);
                vp.cullBox(box, 2.6f);
                g.resetTiers();
                Count alone = new Count();
                g.drawWithin(vp.level(), Theme.MAP_MAX_SEGMENTS, box[0], box[1], box[2], box[3], alone);
                int tierAlone = g.lastTier();
                int drawnAlone = g.lastDrawn();
                // The same frame with the grey layer drawn first: the tagged roads are not thinned for it
                g.resetTiers();
                Count grey = new Count();
                g.drawGreyWithin(vp.level(), Theme.MAP_MAX_GREY_SEGMENTS, box[0], box[1], box[2], box[3], grey);
                Count tagged = new Count();
                g.drawWithin(vp.level(), Theme.MAP_MAX_SEGMENTS, box[0], box[1], box[2], box[3], tagged);
                eq(tierAlone, g.lastTier());
                eq(drawnAlone, g.lastDrawn());
                eq(alone.tagged(), tagged.tagged());
                check(g.lastDrawn() <= Theme.MAP_MAX_SEGMENTS, "tagged within its budget: " + g.lastDrawn());
                check(g.lastGreyDrawn() <= Theme.MAP_MAX_GREY_SEGMENTS || g.lastGreyTier() == MapGeometry.TIERS - 1, "grey within its budget: " + g.lastGreyDrawn());
                eq(g.lastGreyDrawn(), grey.segments[MapGeometry.GREY]);
                worstTagged = Math.max(worstTagged, g.lastDrawn());
                worstGrey = Math.max(worstGrey, g.lastGreyDrawn());
                // The tagged roads are thinned only for the tagged budget: when the whole level fits it, the frame is the whole level,
                // whatever the grey layer or the background hold in the same view
                g.resetTiers();
                g.drawWithin(vp.level(), Integer.MAX_VALUE, box[0], box[1], box[2], box[3], new Count());
                int whole = g.lastDrawn();
                eq(0, g.lastTier());
                g.resetTiers();
                g.drawGreyWithin(vp.level(), Theme.MAP_MAX_GREY_SEGMENTS, box[0], box[1], box[2], box[3], new Count());
                g.drawWithin(vp.level(), Theme.MAP_MAX_SEGMENTS, box[0], box[1], box[2], box[3], new Count());
                if (whole <= Theme.MAP_MAX_SEGMENTS) {
                    eq(0, g.lastTier());
                    eq(whole, g.lastDrawn());
                } else {
                    check(g.lastTier() > 0, "a level over the budget is thinned");
                }
                greyViews += g.lastGreyDrawn() > 0 ? 1 : 0;
                // A budget of exactly the whole level, with grey lines gathered first: the grey lines take none of it
                g.resetTiers();
                g.drawGreyWithin(vp.level(), Theme.MAP_MAX_GREY_SEGMENTS, box[0], box[1], box[2], box[3], new Count());
                int greyHere = g.lastGreyDrawn();
                g.drawWithin(vp.level(), whole, box[0], box[1], box[2], box[3], new Count());
                eq(0, g.lastTier());
                underBudget += greyHere > 0 && whole > 0 ? 1 : 0;
            }
        }
        System.out.println("map ui budgets: worst frame " + worstTagged + " tagged of " + Theme.MAP_MAX_SEGMENTS + ", " + worstGrey + " grey of " + Theme.MAP_MAX_GREY_SEGMENTS);
        check(greyViews >= 8, "views with grey lines: " + greyViews);
        check(underBudget >= 1, "views where the grey lines and the tagged roads were drawn together: " + underBudget);
        check(Theme.MAP_MAX_SEGMENTS == 5000 && Theme.MAP_MAX_GREY_SEGMENTS > 0 && Theme.MAP_MAX_BACKGROUND_SEGMENTS > 0, "three budgets, the tagged one as before");
        // The background has its own budget, and the culling never goes past it
        float[] src = new float[4 * 100];
        for (int i = 0; i < 100; i++) {
            src[i * 4 + 2] = 1;
        }
        float[] out = new float[4 * 100];
        eq(4 * 10, MapBackground.cull(src, -1, -1, 2, 2, out, 0, 10));
        eq(0, MapBackground.cull(src, 5, 5, 6, 6, out, 0, 10));
        String view = code("MapView");
        check(view.contains("new float[Theme.MAP_MAX_BACKGROUND_SEGMENTS * 4]"), "the background's buffer is its own, sized by its budget");
        check(view.contains("geometry.drawWithin(viewport.level(), Theme.MAP_MAX_SEGMENTS,") && view.contains("geometry.drawGreyWithin(viewport.level(), Theme.MAP_MAX_GREY_SEGMENTS,"),
                "the view gives each layer its own budget");
        // A grey layer is built for every level: the Coverage view shows it at every zoom
        for (int level = 0; level < g.levels(); level++) {
            check(g.segments(level, 0) > 0, "level " + level + " has lines");
        }
    }

    static void pickSurvivesZoom() throws Exception {
        String act = code("CorrectionsActivity");
        // The sheet and the pick are not touched by a change of zoom: only the legend follows the grey layer
        String grey = body(act, "public void greyChanged(boolean shown)");
        check(flat(grey).equals("publicvoidgreyChanged(booleanshown){refreshLegend();"), "a zoom past the threshold changes the legend only: " + flat(grey));
        String view = code("MapView");
        check(flat(view).contains("c.drawLines(selected,selectedPaint);"), "the selected lines are drawn");
        String sync = body(view, "private void syncGrey()");
        check(!sync.contains("setSelected") && !sync.contains("selected ="), "syncing the grey state leaves the selection alone");
        check(!body(act, "public void selected(Corrections.Stretch s)").contains("greyShown"), "the pick does not depend on the grey layer");
        // The selected record is the one the sheet shows, and nothing else sets it
        eq(1, count(act, "selectedRecord = s == null"));
        eq(1, count(act, "selectedStretch = s;"));
    }

    static void schoolZone() throws Exception {
        String panel = code("EditorPanel");
        String refresh = body(panel, "void refresh()");
        check(refresh.contains("saveButton.setVisibility(s.zone ? View.GONE : View.VISIBLE);"), "Save is hidden for a zone");
        check(refresh.contains("badge.setVisibility(s.zone ? View.VISIBLE : View.GONE);"), "the badge is shown for a zone");
        check(refresh.contains("stepper.setVisibility(s.zone ? View.GONE : View.VISIBLE);") && refresh.contains("chips.setVisibility(s.zone ? View.GONE : View.VISIBLE);"), "no stepper or chips");
        eq("School zone: the limit stays.", EditorPanel.ZONE_TEXT);
        check(panel.contains("badge = Ui.text(context, ZONE_TEXT, false, false);"), "the badge says the zone text");
        check(!refresh.contains("text.append(\". \").append(ZONE_TEXT)"), "the zone text is not said twice");
        // The engine still refuses an edit on a zone (a belt over the hidden button)
        check(body(panel, "private void save()").contains("code == EditStore.ZONE"), "a save on a zone says so");
    }

    /* ------------------------------------------------------------------ coverage, legend */

    private static int[] bandColours() {
        int[] all = new int[Theme.MAP_BUCKETS + 3];
        for (int i = 0; i < Theme.MAP_BUCKETS; i++) {
            all[i] = Theme.mapLines[i];
        }
        all[Theme.MAP_BUCKETS] = Theme.mapEdited;
        all[Theme.MAP_BUCKETS + 1] = Theme.mapSelected;
        all[Theme.MAP_BUCKETS + 2] = Theme.mapMe;
        return all;
    }

    static void coverage() throws Exception {
        eq(Arrays.asList("Tagged", "No tag"), Arrays.asList(MapView.legendLabels(true, false)));
        eq(Arrays.asList("Tagged", "No tag"), Arrays.asList(MapView.legendLabels(true, true)));
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            String mode = night ? "night" : "day";
            int[] legend = MapView.legendColours(true, false);
            eq(2, legend.length);
            eq(Theme.mapCoverTagged, legend[0]);
            eq(Theme.mapCoverUntagged, legend[1]);
            check(legend[0] != legend[1], mode + ": the two colours differ");
            for (int colour : bandColours()) {
                check(colour != legend[0] && colour != legend[1], mode + ": a coverage colour equals a band, edit, selection or dot colour: " + Integer.toHexString(colour));
            }
            for (int colour : new int[] {legend[0], legend[1]}) {
                check(contrast(colour, Theme.mapLand) >= Theme.CONTROL_CONTRAST_MIN && contrast(colour, Theme.mapSea) >= Theme.CONTROL_CONTRAST_MIN,
                        mode + ": a coverage colour is seen on land and sea");
            }
        }
        // The two colours are those of coverage-my.html, day and night
        Theme.apply(false);
        eq(0xFF2F7F6F, Theme.mapCoverTagged);
        eq(0xFFD6336C, Theme.mapCoverUntagged);
        Theme.apply(true);
        eq(0xFF5BB5A2, Theme.mapCoverTagged);
        eq(0xFFFF5C93, Theme.mapCoverUntagged);
        Theme.apply(false);
        // The switch reads no data and builds no geometry
        String act = code("CorrectionsActivity");
        // M12: the switch is on the legend card, not a cell of the pill
        check(!act.contains("\"Cov\"") && !act.contains("coverageCell"), "a Cov cell is back in the pill");
        check(act.contains("limitsSwitch = MapUi.button(this, \"Limits\"") && act.contains("coverageSwitch = MapUi.button(this, \"Coverage\"")
                && act.indexOf("legendCard.addView(choose);") < act.indexOf("legendCard.addView(legend);"), "Limits / Coverage on top of the legend card, 48 dp targets (MapUi)");
        check(act.contains("frame.addView(legendCard, legendAt);"), "the card is on the map");
        // The label fits at 1.3: two segments of the least width side by side are narrower than the card's room with the sheet open
        for (float font : FONTS) {
            float label = ("Coverage".length() * 0.62f * Theme.MAP_BUTTON_SP * font) + 2 * Theme.TARGET_GAP_DP;
            check(Math.max(Theme.MAP_SEGMENT_MIN_W_DP, label) * 2 < MapLayout.legendMaxWidth(1552, true), "the switch fits the card at font " + font);
        }
        String cell = body(act, "private void chooseCoverage(boolean on)");
        check(cell.contains("mapView.setCoverage(on);") && cell.contains("refreshLegend();"), "the switch sets the view and the legend");
        for (String load : new String[] {"MapFile", "loadAsync", "new MapGeometry", "MapGeometry.build", "assemble(", "build("}) {
            check(!cell.contains(load), "Coverage reloads: " + load);
        }
        String view = code("MapView");
        String set = body(view, "void setCoverage(boolean on)");
        check(!set.contains("new ") && !set.toLowerCase().contains("geometry") && !set.contains("build(") && !set.contains("load"), "setCoverage only flips a flag: " + set);
        check(flat(body(view, "private Paint paintOf(int bucket)")).contains("if(coverage){returnbucket==MapGeometry.GREY?coverUntagged:coverTagged;}"), "the sink paints by coverage");
    }

    static void legendFollowsGrey() throws Exception {
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            List<String> with = Arrays.asList(MapView.legendLabels(false, true));
            List<String> without = Arrays.asList(MapView.legendLabels(false, false));
            check(with.contains("No tag") && !without.contains("No tag"), "No tag only while the grey lines are drawn");
            eq(with.size() - 1, without.size());
            int[] colours = MapView.legendColours(false, false);
            eq(without.size(), colours.length);
            eq(Theme.mapLines[1], colours[0]);
            eq(Theme.mapSelected, colours[colours.length - 1]);
            eq(Theme.mapEdited, colours[colours.length - 2]);
            eq(with.size(), MapView.legendColours(false, true).length);
            eq(Theme.mapLines[0], MapView.legendColours(false, true)[0]);
        }
        Theme.apply(false);
        // The no-argument legend is the full one
        eq(Arrays.asList(MapView.legendLabels(false, true)), Arrays.asList(MapView.legendLabels()));
        // The view tells its host when the threshold is crossed, and the page redraws its legend from the view's own state
        String view = code("MapView");
        check(flat(body(view, "private void syncGrey()")).contains("booleannow=greyShown();if(now!=greyNow){greyNow=now;host.greyChanged(now);}"), "the host hears of every crossing");
        for (String head : new String[] {"void zoomBy(float factor)", "void fit()", "void showBox(double[] box)", "void restoreView(double centreX, double centreY, double scale)", "void viewChanged()", "void setCoverage(boolean on)"}) {
            check(body(view, head).contains("syncGrey();"), head + " tells the host");
        }
        check(view.contains("syncGrey();\n                    invalidate();\n                } else {"), "a pinch tells the host");
    }

    /* ------------------------------------------------------------------ background */

    private static MapBackground background() throws Exception {
        byte[] file = Files.readAllBytes(probeDir.resolve("res/raw/mapbg.bin"));
        MapBackground bg = MapBackground.parse(file, geometry());
        check(bg != null, "the real file reads");
        return bg;
    }

    static void backgroundReads() throws Exception {
        MapBackground bg = background();
        eq(6, MapBackground.bands());
        int[] counts = new int[6];
        for (int band = 0; band < 6; band++) {
            counts[band] = bg.coastOutside(band).length / 4 + bg.coastInside(band).length / 4;
            check(counts[band] > 100, "band " + band + " has a coastline: " + counts[band]);
            check(bg.landStarts(band).length > 100 && bg.landPoints(band).length > 1000, "band " + band + " has land rings");
            check(bg.borderOutside(band).length + bg.borderInside(band).length > 100, "band " + band + " has a border");
        }
        for (int band = 1; band < 6; band++) {
            check(counts[band] <= counts[band - 1], "a coarser band never has more coastline: " + Arrays.toString(counts));
        }
        check(counts[5] < counts[2] / 2, "the coarsest band is thinner: " + Arrays.toString(counts));
        // Bands that thin the same share one array
        check(bg.landPoints(0) == bg.landPoints(1) && bg.landPoints(1) == bg.landPoints(2) && bg.landPoints(3) != bg.landPoints(2), "bands of one thinning share");
        // The fine tier covers Singapore and the Strait, with its own coast and a border piece
        check(bg.finePoints().length > 5000 && bg.fineCoast().length > 4000 && bg.fineBorder().length > 0, "the fine tier");
        // No coastline lies along an edge of the box the coast was cut to: the sea is not walled in
        MapGeometry g = geometry();
        double south = g.yOf(MapBackground.COARSE_BOX[0]);
        double north = g.yOf(MapBackground.COARSE_BOX[2]);
        double west = g.xOf(MapBackground.COARSE_BOX[1]);
        double east = g.xOf(MapBackground.COARSE_BOX[3]);
        for (float[] segs : new float[][] {bg.coastOutside(0), bg.coastInside(0)}) {
            for (int i = 0; i + 3 < segs.length; i += 4) {
                boolean alongEdge = (Math.abs(segs[i + 1] - south) < 0.5 && Math.abs(segs[i + 3] - south) < 0.5) || (Math.abs(segs[i + 1] - north) < 0.5 && Math.abs(segs[i + 3] - north) < 0.5)
                        || (Math.abs(segs[i] - west) < 0.5 && Math.abs(segs[i + 2] - west) < 0.5) || (Math.abs(segs[i] - east) < 0.5 && Math.abs(segs[i + 2] - east) < 0.5);
                check(!alongEdge, "a coast segment lies along the box edge");
            }
        }
        // Names: Latin script only, cities first, an airport and the checkpoints once each, no attraction, no bus stop
        Set<String> seen = new HashSet<>();
        boolean city = false;
        boolean airport = false;
        int lastRank = 0;
        int[] rank = {0, 0, 2, 3, 9, 4, 1};
        for (int i = 0; i < bg.nameCount(); i++) {
            String name = bg.nameText(i);
            check(MapBackground.latin(name), "a name in another script: " + name);
            check(bg.nameKind(i) != MapBackground.ATTRACTION, "an attraction is drawn: " + name);
            check(rank[bg.nameKind(i)] >= lastRank, "names are in priority order: " + name);
            lastRank = rank[bg.nameKind(i)];
            city |= bg.nameKind(i) == MapBackground.CITY && name.equals("Kuala Lumpur");
            airport |= bg.nameKind(i) == MapBackground.AIRPORT;
            if (bg.nameKind(i) == MapBackground.CHECKPOINT) {
                check(!name.contains("("), "a checkpoint is its stem: " + name);
                check(seen.add(name.toLowerCase()), "a checkpoint twice: " + name);
            }
        }
        check(city && airport, "Kuala Lumpur and an airport are there");
        landmarkList(bg);
        check(seen.contains("padang besar") && seen.contains("bukit kayu hitam"), "the far checkpoints are marks: " + seen);
        check(bg.nameCount() > 100 && bg.nameCount() < 600, "names: " + bg.nameCount());
        // The rule itself
        check(MapBackground.latin("Kuala Lumpur") && MapBackground.latin("Pulau Ubin – Changi") && MapBackground.latin("Sungai Petani Ünter"), "Latin and accents pass");
        check(!MapBackground.latin("ยะลา") && !MapBackground.latin("Johor 新山") && !MapBackground.latin("Москва"), "other scripts do not");
        eq("Tuas", MapBackground.stem("Tuas (heavy vehicles)"));
        eq("Woodlands", MapBackground.stem("Woodlands"));
        // Each kind has a zoom it shows at
        check(MapBackground.nameBelowMPerPx(MapBackground.CITY) > MapBackground.nameBelowMPerPx(MapBackground.TOWN)
                && MapBackground.nameBelowMPerPx(MapBackground.TOWN) > MapBackground.nameBelowMPerPx(MapBackground.AIRPORT), "cities show furthest out, then towns, then landmarks");
        // The size the file may be (C11)
        check(Files.size(probeDir.resolve("res/raw/mapbg.bin")) <= 300_000L, "the file is at most 300 KB");
    }

    /** M12: each place of the fixed list is on the map once (by its own name or one the file already had), drawn small and only from a non-crowding zoom. */
    private static void landmarkList(MapBackground bg) {
        eq(15, MapBackground.LANDMARK_NAMES.length);
        eq(15, MapBackground.LANDMARK_AT.length);
        for (String want : MapBackground.LANDMARK_NAMES) {
            boolean have = false;
            for (int i = 0; i < bg.nameCount(); i++) {
                String got = bg.nameText(i).toLowerCase();
                have |= want.toLowerCase().contains(got) || got.contains(want.toLowerCase());
            }
            check(have, "a listed landmark is missing: " + want);
        }
        for (String own : new String[] {"Marina Bay", "Sentosa", "Jurong Island", "Petronas Towers", "KL Tower", "Genting Highlands", "Penang Bridge"}) {
            boolean kind6 = false;
            for (int i = 0; i < bg.nameCount(); i++) {
                kind6 |= bg.nameKind(i) == MapBackground.LANDMARK && bg.nameText(i).equals(own);
            }
            check(kind6, own + " is drawn as a landmark");
        }
        float list = MapBackground.nameBelowMPerPx(MapBackground.LANDMARK);
        check(list <= 500 && list > MapBackground.nameBelowMPerPx(MapBackground.AIRPORT) && list < MapBackground.nameBelowMPerPx(MapBackground.CITY),
                "the list shows from a non-crowding zoom, not the widest: " + list);
    }

    /** Where the data (places.json and landmarks.json of the Overpass cache, 13 Nov 2026) puts the places the fixed list names; null where it has none. */
    private static final double[][] DATA_REF = {null, {1.2559, 103.8203}, {1.3513, 103.9951}, null, {1.4456, 103.7682}, {1.3473, 103.6356},
        {1.4582, 103.7649}, {3.1580, 101.7118}, null, {2.9180, 101.6841}, {3.4237, 101.7934}, {2.1943, 102.2487}, {5.3555, 100.3517}, {4.5987, 101.0900}, {2.5262, 101.8106}};

    private static double metres(double la0, double lo0, double la1, double lo1) {
        double dy = (la1 - la0) * 111195;
        double dx = (lo1 - lo0) * 111195 * Math.cos(Math.toRadians(la0));
        return Math.hypot(dx, dy);
    }

    static void onePlace() throws Exception {
        MapBackground bg = background();
        MapGeometry g = geometry();
        // Each fixed landmark is the only name of its place within 5 km (a name sharing a word with it is the same place)
        for (int n = 0; n < MapBackground.LANDMARK_NAMES.length; n++) {
            String want = MapBackground.LANDMARK_NAMES[n];
            double x = g.xOf(MapBackground.LANDMARK_AT[n][1]);
            double y = g.yOf(MapBackground.LANDMARK_AT[n][0]);
            int marks = 0;
            for (int i = 0; i < bg.nameCount(); i++) {
                if (Math.hypot(bg.nameX(i) - x, bg.nameY(i) - y) < 5000 && MapBackground.sharesWord(bg.nameText(i), want)) {
                    marks++;
                    check(bg.nameKind(i) == MapBackground.LANDMARK, want + " is also " + bg.nameText(i) + " (kind " + bg.nameKind(i) + ")");
                }
            }
            eq(1, marks);
            if (DATA_REF[n] != null) {
                double off = metres(DATA_REF[n][0], DATA_REF[n][1], MapBackground.LANDMARK_AT[n][0], MapBackground.LANDMARK_AT[n][1]);
                check(off <= 2000, want + " is " + (int) off + " m from the data's place");
            }
        }
        // Marina Bay is within 2 km of a coordinate fixed here (not read from the code under test)
        check(metres(1.2800, 103.8570, MapBackground.LANDMARK_AT[0][0], MapBackground.LANDMARK_AT[0][1]) <= 2000, "Marina Bay is by the bay");
        // M14: places with generic words stay, no Malay or Indonesian airport words, an airport reads in English
        java.util.Set<String> all = new java.util.HashSet<>();
        for (int i = 0; i < bg.nameCount(); i++) {
            all.add(bg.nameText(i).toLowerCase(java.util.Locale.ROOT));
            String low = bg.nameText(i).toLowerCase(java.util.Locale.ROOT);
            check(!low.contains("bandar udara") && !low.contains("lapangan terbang"), "a Malay or Indonesian airport name: " + bg.nameText(i));
        }
        check(all.contains("wakaf bharu") && all.contains("sungai pakning"), "Wakaf Bharu and Sungai Pakning stay: " + all.contains("wakaf bharu") + all.contains("sungai pakning"));
        check(!MapBackground.sharesWord("Wakaf Bharu", "Kota Bharu") && !MapBackground.sharesWord("Sungai Pakning", "Sungai Petani") && !MapBackground.sharesWord("Bukit Batok", "Bukit Timah"), "generic words do not make two places one");
        check(MapBackground.sharesWord("Sitiawan", "Sitiawan Airstrip") && MapBackground.sharesWord("Johor Bahru", "Johor Bahru"), "the same place still merges");
        eq("Sungai Selari Airport", MapBackground.airportLabel("Bandar Udara Sungai Selari"));
        eq("Melaka Airport", MapBackground.airportLabel("Lapangan Terbang Antarabangsa Melaka"));
        eq("Changi Airport", MapBackground.airportLabel("Changi Airport"));
        check(MapBackground.airportLabel("Bandar Udara") == null, "nothing to say: no label");
        // Towns come before airports for the label
        String names = code("MapBackground");
        check(names.contains("{CITY, LANDMARK, TOWN, AIRPORT, CHECKPOINT}"), "towns win the label over airport marks");
        // Petronas Towers is in Kuala Lumpur, nowhere near Singapore or the data's other points
        double[] kl = MapBackground.LANDMARK_AT[7];
        check(kl[0] > 3.0 && kl[0] < 3.3 && kl[1] > 101.6 && kl[1] < 101.8, "Petronas Towers is in Kuala Lumpur");
        // The names are English: no name of the real file is in another script, and the Malacca airport is not in Malay
        for (int i = 0; i < bg.nameCount(); i++) {
            check(MapBackground.latin(bg.nameText(i)) && !bg.nameText(i).startsWith("Lapangan Terbang"), "an untranslated name: " + bg.nameText(i));
        }
        check(MapBackground.sharesWord("Changi Airport", "Singapore Changi Airport") && !MapBackground.sharesWord("Tuas", "Woodlands") && !MapBackground.sharesWord("Airport", "Changi Tower"), "sharesWord");
        check(Files.size(probeDir.resolve("res/raw/mapbg.bin")) <= 300_000L, "the file is at most 300 KB");
        String tool = readTool("osm-limits/build-background.mjs");
        check(tool.contains("tags['name:en']") && tool.contains("isLatin(tags.name)"), "the tool takes name:en, else a Latin name");
    }

    /** M14, refuter-08's simulation: at 60 m/px a tap 10 px from a coloured road never says "No road here"; an edited untagged road is tapped at any zoom. */
    static void tapNeverMisses() throws Exception {
        OsmLimits map = real();
        Corrections cor = new Corrections(map, new EditStore());
        double radius = Theme.MAP_HIT_RADIUS_DP * 1.5 * 60;
        double offM = 10 * 60;
        int taps = 0;
        int misses = 0;
        String first = "";
        int seen = 0;
        for (int r = 0; r < map.recordCount(); r++) {
            if (map.limitOf(r) == 0 || ++seen % 7 != 0) {
                continue;
            }
            double lat = map.latOf(r, 0) * 1e-6 + offM / 111195;
            double lon = map.lonOf(r, 0) * 1e-6;
            taps++;
            if (cor.at(lat, lon, radius, Theme.MAP_CANDIDATES, false, new int[0]).isEmpty()) {
                misses++;
                first = first.isEmpty() ? lat + "," + lon : first;
            }
        }
        check(taps > 2000, "enough taps: " + taps);
        check(misses == 0, misses + " of " + taps + " taps near a coloured road found none, first " + first);
        // An untagged road: refused while not drawn, taken when an edit draws it
        int u = -1;
        for (int r = 0; r < map.recordCount() && u < 0; r++) {
            if (map.limitOf(r) == 0 && map.editable(r)) {
                u = r;
            }
        }
        check(u >= 0, "an untagged record");
        double ulat = map.latOf(u, 0) * 1e-6;
        double ulon = map.lonOf(u, 0) * 1e-6;
        boolean any = false;
        for (Corrections.Stretch s : cor.at(ulat, ulon, 5, Theme.MAP_CANDIDATES, false, new int[0])) {
            any |= s.original == 0;
        }
        check(!any, "an untagged road that is not drawn is not tapped");
        boolean edited = false;
        for (Corrections.Stretch s : cor.at(ulat, ulon, 5, Theme.MAP_CANDIDATES, false, new int[] {u})) {
            for (int rec : s.records) {
                edited |= rec == u;
            }
        }
        check(edited, "an edited untagged road is tapped at any zoom");
    }

    static void tapAndSheet() throws Exception {
        check(MapLayout.tappable(60, false, false) && MapLayout.tappable(60, true, false), "a tagged road is always tapped");
        check(!MapLayout.tappable(0, false, false), "an untagged road that is not drawn is not tapped");
        check(MapLayout.tappable(0, true, false), "an untagged road that is drawn is");
        check(MapLayout.tappable(0, false, true), "an edited untagged road is drawn at every zoom, so it is tapped (M14)");
        String act = code("CorrectionsActivity");
        String tapped = body(act, "public void tapped(double lat, double lon, double radiusM)");
        check(tapped.contains("corrections.at(lat, lon, radiusM, Theme.MAP_CANDIDATES, mapView.greyShown(), editedRecords)"), "a tap asks with the view's own grey state and the edited records");
        check(!tapped.contains("found.add"), "the drawn-roads filter is not after the cap (M14)");
        // The sheet's gap below, in the numbers the page uses and in the page
        for (int window : WINDOWS_DP) {
            for (float font : FONTS) {
                float[] m = map(window, font);
                MapLayout.Box tall = MapLayout.sheet(m[0], m[1], 9000);
                check(m[1] - tall.bottom >= Theme.MAP_OVERLAY_GAP_DP - 0.001f, "the sheet keeps a gap below: " + (m[1] - tall.bottom));
            }
        }
        check(act.contains("sheetAt.bottomMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP);") && act.contains("sheetAt.topMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP);"), "the sheet's margins above and below are the gap");
    }

    static void backgroundDamaged() throws Exception {
        MapGeometry g = geometry();
        byte[] file = Files.readAllBytes(probeDir.resolve("res/raw/mapbg.bin"));
        check(MapBackground.parse(null, g) == null, "no bytes");
        check(MapBackground.parse(new byte[0], g) == null, "empty");
        check(MapBackground.parse("XXXX1234".getBytes(StandardCharsets.US_ASCII), g) == null, "another magic");
        byte[] version = file.clone();
        version[4] = 2;
        check(MapBackground.parse(version, g) == null, "another version");
        for (int keep : new int[] {5, 6, 40, file.length / 2, file.length - 3}) {
            check(MapBackground.parse(Arrays.copyOf(file, keep), g) == null, "cut at " + keep + " reads as none");
        }
        byte[] junk = file.clone();
        for (int i = 20; i < 400; i++) {
            junk[i] = (byte) 0xFF;
        }
        check(MapBackground.parse(junk, g) == null, "a run of 0xFF reads as none");
        // The tool and the reader agree on the fine box
        Matcher m = Pattern.compile("FINE_BOXES = \\[\\{ south: ([\\d.]+), west: ([\\d.]+), north: ([\\d.]+), east: ([\\d.]+) \\}\\]").matcher(readTool("osm-limits/build-background.mjs"));
        check(m.find(), "the tool names its fine box");
        for (int i = 0; i < 4; i++) {
            eq(Double.parseDouble(m.group(i + 1)), MapBackground.FINE_BOX[i]);
        }
        m = Pattern.compile("BOX = \\{ south: ([\\d.]+), west: ([\\d.]+), north: ([\\d.]+), east: ([\\d.]+) \\}").matcher(readTool("osm-limits/build-background.mjs"));
        check(m.find(), "the tool names its box");
        for (int i = 0; i < 4; i++) {
            eq(Double.parseDouble(m.group(i + 1)), MapBackground.COARSE_BOX[i]);
        }
        // A missing or bad file leaves the page working without a background
        String cache = code("MapCache");
        check(cache.contains("MapBackground.load(") && cache.contains("return null;"), "the loader gives null on failure");
        check(code("MapView").contains("backdrop != null ? Theme.mapSea : Theme.mapBg") && flat(code("MapView")).contains("if(backdrop!=null){drawBackdrop("), "no background, the plain map");
    }

    static void backgroundCache() throws Exception {
        String act = code("CorrectionsActivity");
        // Made once, in the load callback on the load thread; never in assemble, retheme, a frame or a tap
        eq(1, count(act, "new BackgroundPaths("));
        eq(1, count(act, "MapFile.loadBackground("));
        int ready = act.indexOf("public void ready(");
        int made = act.indexOf("new BackgroundPaths(");
        int ui = act.indexOf("runOnUiThread(", ready);
        check(ready > 0 && made > ready && made < ui, "the paths are made before the hand-over to the screen, on the load thread");
        check(!body(act, "private void assemble()").contains("BackgroundPaths(") && !body(act, "private void retheme()").contains("BackgroundPaths("), "assemble and retheme use the made paths");
        // A frame makes no objects: the onDraw of the view, and what it calls for the background
        String view = code("MapView");
        int from = view.indexOf("protected void onDraw");
        int to = view.indexOf("One finger drags once") > 0 ? view.length() : view.length();
        String frame = view.substring(from, view.indexOf("@Override\n    public boolean onTouchEvent"));
        for (String bad : new String[] {" new ", "moveTo(", "lineTo(", ".reset()", "parse(", "build(", "loadBackground(", "BackgroundPaths(", " new Path"}) {
            check(!frame.contains(bad), "a frame does '" + bad.trim() + "'");
        }
        check(frame.contains("backdrop.land(band)") && frame.contains("backdrop.fine()"), "a frame draws the made paths");
        // Day or night sets paints and nothing else
        String restyle = body(view, "void restyle()");
        check(!restyle.contains(" new ") && !restyle.contains("backdrop") && !restyle.contains("geometry"), "restyle only sets colours");
        check(restyle.contains("landPaint.setColor(Theme.mapLand);") && restyle.contains("seaPaint.setColor(Theme.mapSea);") && restyle.contains("coastPaint.setColor(Theme.mapCoast);")
                && restyle.contains("borderPaint.setColor(Theme.mapBorder);") && restyle.contains("placePaint.setColor(Theme.mapPlace);"), "every background colour follows day and night");
        // The made paths and the parsed arrays are the same object after any number of reads
        MapBackground bg = background();
        float[] land = bg.landPoints(4);
        for (int i = 0; i < 1000; i++) {
            check(bg.landPoints(4) == land && bg.coastOutside(4) == bg.coastOutside(4), "the band arrays are made once");
        }
        String paths = code("BackgroundPaths");
        check(paths.contains("land[band] = land[band - 1];"), "bands with the same thinning share a path");
        check(!paths.contains("land(int band) {\n        return path("), "land(band) hands over the made path");
        // The names drawn in a frame are capped and make no strings
        check(frame.contains("drawn < Theme.MAP_MAX_NAMES"), "the names are capped");
    }

    /* ------------------------------------------------------------------ day and night */

    static void dayNight() throws Exception {
        String act = code("CorrectionsActivity");
        check(!act.contains("recreate("), "the map page recreates");
        String conf = body(act, "public void onConfigurationChanged(Configuration c)");
        check(conf.contains("retheme();") && !conf.contains("recreate"), "a change goes to retheme");
        String re = body(act, "private void retheme()");
        check(re.contains("Corrections.Stretch pick = selectedStretch;") && re.contains("editor.pendingValue()") && re.contains("double[] view ="), "the view, the pick and the unsaved limit are kept");
        check(flat(re).contains("if(pick!=null){editor.show(Collections.singletonList(pick),\"\");editor.restorePending(chosen);}"), "the pick (the same stretch) and the limit are put back");
        for (String load : new String[] {"MapFile", "loadAsync", "new MapGeometry", "OsmLimits", "new BackgroundPaths", "new Corrections(", "EditStore.open", "edits.load"}) {
            check(!re.contains(load), "retheme reads again: " + load);
        }
        check(re.contains("applyTheme();") && re.contains("build();") && re.contains("assemble();") && re.contains("mapView.restoreView("), "the colours, then the views, from what is loaded");
        // Coverage is the page's, kept over the rebuild and handed to the new view
        check(body(act, "private void assemble()").contains("mapView.setCoverage(coverage);"), "Coverage goes to the new view");
        check(act.contains("private boolean coverage;"), "Coverage lives in the page, not the view");
        // The bars follow the new day or night (they are set in build)
        check(body(act, "private void build()").contains("RailWindow.paintBars(this);"), "the bars take the new colours");
        // The sheet's unsaved limit is the panel's, with a way to hand it on
        String panel = code("EditorPanel");
        check(panel.contains("int pendingValue()") && panel.contains("void restorePending(int limit)"), "the panel hands its limit on");
        // Theme: day and night differ in every colour of the page's map
        Theme.apply(false);
        int[] day = {Theme.mapLand, Theme.mapSea, Theme.mapCoast, Theme.mapBorder, Theme.mapPlace, Theme.mapCoverTagged, Theme.mapCoverUntagged, Theme.mapLegendBg};
        Theme.apply(true);
        int[] night = {Theme.mapLand, Theme.mapSea, Theme.mapCoast, Theme.mapBorder, Theme.mapPlace, Theme.mapCoverTagged, Theme.mapCoverUntagged, Theme.mapLegendBg};
        Theme.apply(false);
        for (int i = 0; i < day.length; i++) {
            check(day[i] != night[i], "colour " + i + " is the same in day and night");
        }
        // The legend card is made again with the page, so it takes the new colours
        check(body(act, "private void assemble()").contains("legend = new LegendView(this,"), "the legend is made with the page");
    }

    /* ------------------------------------------------------------------ contrast */

    private static double luminance(int c) {
        double[] v = {((c >> 16) & 0xff) / 255.0, ((c >> 8) & 0xff) / 255.0, (c & 0xff) / 255.0};
        for (int i = 0; i < 3; i++) {
            v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    private static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    static void contrast() throws Exception {
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            String mode = night ? "night" : "day";
            for (int under : new int[] {Theme.mapLand, Theme.mapSea}) {
                String on = under == Theme.mapLand ? "land" : "sea";
                check(contrast(Theme.mapPlace, under) >= Theme.CONTRAST_MIN, mode + ": place text on " + on + " " + contrast(Theme.mapPlace, under));
                check(contrast(Theme.mapCoast, under) >= Theme.MAP_BG_LINE_CONTRAST_MIN, mode + ": coast on " + on + " " + contrast(Theme.mapCoast, under));
                check(contrast(Theme.mapBorder, under) >= Theme.MAP_BG_LINE_CONTRAST_MIN * 1.4, mode + ": border on " + on + " " + contrast(Theme.mapBorder, under));
                for (int i = 0; i < Theme.mapLines.length; i++) {
                    check(contrast(Theme.mapLines[i], under) >= Theme.CONTROL_CONTRAST_MIN, mode + ": limit group " + i + " on " + on + " " + contrast(Theme.mapLines[i], under));
                }
                for (int colour : new int[] {Theme.mapEdited, Theme.mapSelected, Theme.mapMe, Theme.mapCoverTagged, Theme.mapCoverUntagged}) {
                    check(contrast(colour, under) >= Theme.CONTROL_CONTRAST_MIN, mode + ": " + Integer.toHexString(colour) + " on " + on + " " + contrast(colour, under));
                }
            }
            check(contrast(Theme.mapLand, Theme.mapSea) >= 1.1, mode + ": land and sea tell apart " + contrast(Theme.mapLand, Theme.mapSea));
            // The border does not look like a road: it is none of the line colours
            for (int i = 0; i < Theme.mapLines.length; i++) {
                check(Theme.mapBorder != Theme.mapLines[i] && Theme.mapCoast != Theme.mapLines[i], mode + ": the border or coast is road colour " + i);
            }
            // The legend card's words are the page's ink on the card
            check(contrast(Theme.pageInk, Theme.mapLegendBg | 0xFF000000) >= Theme.CONTRAST_MIN, mode + ": legend words");
            // The Theme's own table has the place text on land and sea
            boolean land = false;
            boolean sea = false;
            for (int[] pair : Theme.textPairs()) {
                land |= pair[0] == Theme.mapPlace && pair[1] == Theme.mapLand;
                sea |= pair[0] == Theme.mapPlace && pair[1] == Theme.mapSea;
            }
            check(land && sea, mode + ": the place text is in the Theme's text pairs");
        }
        Theme.apply(false);
        // Land, sea and the rest are written once, in Theme
        for (String file : new String[] {"MapView", "MapBackground", "BackgroundPaths", "LegendView", "MapUi", "MapLayout", "CorrectionsActivity", "EditorPanel"}) {
            check(!Pattern.compile("0[xX](?:_*[0-9a-fA-F]){8}").matcher(code(file)).find(), file + " writes a colour");
        }
    }

    /* ------------------------------------------------------------------ extremes */

    static void extremes() throws Exception {
        OsmLimits map = real();
        Corrections cor = new Corrections(map, new EditStore());
        MapGeometry g = geometry();
        // The longest untagged stretch near 2 km, the shortest one over 4 m, both by the metres of their records
        int longRec = -1;
        double longDiff = Double.MAX_VALUE;
        int shortRec = -1;
        double shortLen = Double.MAX_VALUE;
        for (int r = 0; r < map.recordCount(); r++) {
            if (map.limitOf(r) != 0 || map.nodesOf(r) < 2 || (map.malaysiaOf(r) && !map.editable(r))) {
                continue;
            }
            double len = recordLength(map, r);
            if (Math.abs(len - 2000) < longDiff && len > 1500 && len < 2600 && map.stretchOf(r) >= 0 && map.stretchRecords(map.stretchOf(r)).length == 1) {
                longDiff = Math.abs(len - 2000);
                longRec = r;
            }
            // A tap lists the nearest MAP_CANDIDATES only, so the short one is taken where fewer roads than that lie within 250 m: every
            // road nearer to a finger 125 m off it than it is itself is one of those
            if (len >= 4 && len < shortLen && map.stretchOf(r) >= 0 && map.stretchRecords(map.stretchOf(r)).length == 1
                    && map.near(map.latOf(r, map.nodesOf(r) / 2) * 1e-6, map.lonOf(r, map.nodesOf(r) / 2) * 1e-6, 250, Theme.MAP_CANDIDATES).length < Theme.MAP_CANDIDATES) {
                shortLen = len;
                shortRec = r;
            }
        }
        check(longRec >= 0 && shortRec >= 0, "a long and a short stretch exist: " + longRec + ", " + shortRec);
        check(shortLen < 12, "the short one is a few metres: " + shortLen);
        for (int rec : new int[] {longRec, shortRec}) {
            int mid = map.nodesOf(rec) / 2;
            double lat = map.latOf(rec, mid) * 1e-6;
            double lon = map.lonOf(rec, mid) * 1e-6;
            for (double mPerPx : new double[] {50, 10, 2}) {
                MapViewport vp = view(g, lat, lon, mPerPx);
                double radius = vp.tapRadiusM(2.6f);
                // The reach is at least half a target in every direction (48 dp across), and a finger on the line, and at close zoom half a
                // target to the side, finds it
                check(radius >= Theme.MAP_TARGET_DP / 2.0 * 2.6 * mPerPx - 0.001, "the reach is half a target: " + radius + " m at " + mPerPx + " m per px");
                double off = mPerPx <= 2 ? Theme.MAP_TARGET_DP / 2.0 * 2.6 * mPerPx : 0;
                boolean found = false;
                for (Corrections.Stretch s : cor.at(lat + off / 111195.0, lon, radius, Theme.MAP_CANDIDATES)) {
                    for (int r : s.records) {
                        found |= r == rec;
                    }
                }
                check(found, "record " + rec + " (" + (int) recordLength(map, rec) + " m) is tapped at " + mPerPx + " m per px, " + (int) off + " m off the line, radius " + (int) radius);
            }
        }
        // The Causeway between Woodlands and Johor Bahru: a tap on it finds a road, from either side of the border
        MapViewport vp = view(g, 1.4640, 103.7660, 20);
        List<Corrections.Stretch> at = cor.at(1.4640, 103.7660, vp.tapRadiusM(2.6f), Theme.MAP_CANDIDATES);
        check(!at.isEmpty(), "a tap on the Causeway finds a road");
    }

    private static double recordLength(OsmLimits map, int r) {
        double total = 0;
        for (int i = 1; i < map.nodesOf(r); i++) {
            double dy = (map.latOf(r, i) - map.latOf(r, i - 1)) * 1e-6 * 111195;
            double dx = (map.lonOf(r, i) - map.lonOf(r, i - 1)) * 1e-6 * 111195 * Math.cos(Math.toRadians(map.latOf(r, i) * 1e-6));
            total += Math.sqrt(dx * dx + dy * dy);
        }
        return total;
    }

    static void editsListDate() throws Exception {
        String list = code("EditsList");
        check(list.contains("Corrections.dateText(e.changed)") && !list.contains("Corrections.dateText(e.date)"), "the row shows the changed date");
        // The sheet says the same date
        String text = code("Corrections");
        check(text.contains("km/h, set \" + dateText(e.changed)"), "the sheet shows the changed date");
        EditStore.Edit e = new EditStore.Edit(1, 5L, new long[] {7L}, new int[] {0}, new int[] {EditStore.WHOLE}, "A road", 50, 60, 20261101, 20261125);
        eq(20261125, e.changed);
        eq(20261101, e.date);
        check(!Corrections.dateText(e.changed).equals(Corrections.dateText(e.date)), "the two dates read differently");
    }
}
