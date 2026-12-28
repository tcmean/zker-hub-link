package com.zkerhub.link.app;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Behaviour tests of the Settings layout rules (DECISIONS F4, F4a; rows G1 to G19): every layout decision is a pure function (PageGeometry,
 * ChoiceRow.layout, SliderPlan, PageFrame.placeRows, WizardStart, PageReflow), run here over the width x text-size grid with the one text-width
 * model (TextWidth). A rule is tested by what the function returns; a source pin is used only to show the views and the activity call the
 * function (and say so). What only a screen can show (G10, the Guided setup and day/night paths) is in the car-profile screenshots.
 */
public final class FitTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private static final int[] FONTS = {100, 115, 130};
    private static final int[] WINDOWS = {1000, 1600, 2133};
    private static final int[] KINDS = {PageFrame.PLAIN, PageFrame.PREVIEW, PageFrame.HUD, PageFrame.FULL};
    private static final int GAP = 12;
    private static final int TOUCH = Theme.APP_TOUCH_DP;

    private FitTests() {
    }

    interface Body {
        void run() throws Exception;
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("G1 every page kind x window x text size: columns fit the window, none under the least width, no overlap", FitTests::g1);
        run("G2 a width change gives the page the geometry of the new width, with no memory of the old one", FitTests::g2);
        run("G3 every row type x widths 200..1200 x text sizes: the height holds every child, children inside the row, no overlap", FitTests::g3);
        run("G4 a row measured again at the width it reported plans the same", FitTests::g4);
        run("G5 slider rows x widths x text sizes: track at least its least, label and value apart, rows and lines separated", FitTests::g5);
        run("G6 the stack width +-1: one decision, the same every time", FitTests::g6);
        run("G7 the Guided setup starts without a stored-change listener that can reach a missing page", FitTests::g7);
        run("G8 the Guided setup is never asked for a column it does not have (wiring; the emulator run is the car-profile check)", FitTests::g8);
        run("G11 the split is made from the heights at the two-column width", FitTests::g11);
        run("G11b the split fills the first column first: no page has a short column beside a full one", FitTests::g11b);
        run("G12 a live shrink 2133 -> 1000 puts every row back in one column of the new width", FitTests::g12);
        run("G13 1000 dp at text 1.3: one 640 dp column and the preview under it", FitTests::g13);
        run("G14 the Guided setup's middle column keeps at least the least width", FitTests::g14);
        run("G15 the hub's cards and the Layout page keep their least width at the grid", FitTests::g15);
        run("G16 above the stack width the label block is measured beside the control, so a long sub-text never pushes it down", FitTests::g16);
        run("G17 a slider line fits the row's width or the row stacks", FitTests::g17);
        run("G18 the slider value text fits its column at every text size", FitTests::g18);
        run("G19 tick labels are drawn only where they do not touch", FitTests::g19);
        run("F5b the faint mark is centred in the window on both axes, at the same height share", FitTests::faintCentred);
        run("F5h a config change that leaves the window size alone does not reflow; a width or a height change does", FitTests::f5hResize);
        run("F5h the open page is clear of both fades of the menu, which fades at its top as well", FitTests::f5hMenu);
        run("F5h the faint mark and the divider take no touches", FitTests::f5hTouches);
        run("F5h the top-bar logo is the title's capital height, measured from the paint", FitTests::f5hLogo);
        run("F4 wiring: the views take their layout from the functions (pins; the rules themselves are G1 to G19)", FitTests::wiring);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " fit cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   fit " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL fit " + name + ": " + t);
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

    private static List<Integer> list(int... a) {
        List<Integer> l = new ArrayList<>();
        for (int v : a) {
            l.add(v);
        }
        return l;
    }

    /* ------------------------------------------------------------------ G1 to G2, G12, G13 */

    static void g1() {
        for (int kind : KINDS) {
            for (boolean panel : new boolean[] {false, true}) {
                for (int w : WINDOWS) {
                    for (int f : FONTS) {
                        for (boolean want : new boolean[] {false, true}) {
                            int[] g = PageGeometry.of(w, f, kind, panel, want);
                            String at = "kind " + kind + " panel " + panel + " window " + w + " font " + f + " two " + want;
                            int min = PageGeometry.minColumnDp(panel);
                            check(g[PageGeometry.COLUMNS] == 1 || g[PageGeometry.COLUMNS] == 2, at + ": columns");
                            check(!want ? g[PageGeometry.COLUMNS] == 1 : g[PageGeometry.COLUMNS] >= 1, at + ": no second column unasked");
                            check(g[PageGeometry.COLUMN] >= min, at + ": a column of " + g[PageGeometry.COLUMN] + " is under the least " + min);
                            // the columns and the gutter between them are the settings' width
                            eq(g[PageGeometry.SETTINGS], g[PageGeometry.COLUMNS] * g[PageGeometry.COLUMN] + (g[PageGeometry.COLUMNS] - 1) * Theme.COLUMN_GUTTER_DP
                                    + (g[PageGeometry.COLUMNS] == 2 && (g[PageGeometry.SETTINGS] - Theme.COLUMN_GUTTER_DP) % 2 == 1 ? 1 : 0));
                            // the window: padding, menu, gutter, settings, and the preview beside them unless it is under them
                            int used = 2 * Theme.PAGE_PAD_DP + g[PageGeometry.NAV] + Theme.NAV_GUTTER_DP + g[PageGeometry.SETTINGS];
                            boolean preview = kind == PageFrame.PREVIEW || kind == PageFrame.HUD;
                            if (preview && g[PageGeometry.UNDER] == 0) {
                                used += Theme.COLUMN_GUTTER_DP + g[PageGeometry.PREVIEW];
                                check(g[PageGeometry.PREVIEW] >= PageFrame.previewWidthDp(w) - 1, at + ": the preview keeps its least width beside the settings");
                            }
                            check(used <= w, at + ": " + used + " dp used of " + w);
                            if (!preview) {
                                eq(0, g[PageGeometry.PREVIEW]);
                                eq(0, g[PageGeometry.UNDER]);
                            }
                            if (g[PageGeometry.UNDER] == 1) {
                                eq(g[PageGeometry.SETTINGS], g[PageGeometry.PREVIEW]);
                            }
                        }
                    }
                }
            }
        }
        // The numbers of the review (refuter 07): the car window and the others, a Sign page with a preview
        int[] g = PageGeometry.of(1600, 100, PageFrame.PREVIEW, false, false);
        eq(list(1, 888, 888, 384, 0), list(g[PageGeometry.COLUMNS], g[PageGeometry.COLUMN], g[PageGeometry.SETTINGS], g[PageGeometry.PREVIEW], g[PageGeometry.UNDER]));
        eq(list(2, 436, 384), list(PageGeometry.of(1600, 100, PageFrame.PREVIEW, false, true)[PageGeometry.COLUMNS],
                PageGeometry.of(1600, 100, PageFrame.PREVIEW, false, true)[PageGeometry.COLUMN], PageGeometry.of(1600, 100, PageFrame.PREVIEW, false, true)[PageGeometry.PREVIEW]));
        eq(list(2, 412, 384), list(PageGeometry.of(1600, 130, PageFrame.PREVIEW, false, true)[PageGeometry.COLUMNS],
                PageGeometry.of(1600, 130, PageFrame.PREVIEW, false, true)[PageGeometry.COLUMN], PageGeometry.of(1600, 130, PageFrame.PREVIEW, false, true)[PageGeometry.PREVIEW]));
        eq(list(1, 360), list(PageGeometry.of(1000, 100, PageFrame.PREVIEW, false, true)[PageGeometry.COLUMNS], PageGeometry.of(1000, 100, PageFrame.PREVIEW, false, true)[PageGeometry.COLUMN]));
        eq(list(2, 650, 440), list(PageGeometry.of(2133, 100, PageFrame.PREVIEW, false, true)[PageGeometry.COLUMNS],
                PageGeometry.of(2133, 100, PageFrame.PREVIEW, false, true)[PageGeometry.COLUMN], PageGeometry.of(2133, 100, PageFrame.PREVIEW, false, true)[PageGeometry.PREVIEW]));
        eq(1055, PageGeometry.of(2133, 100, PageFrame.PREVIEW, false, false)[PageGeometry.COLUMN]);
    }

    static void g2() {
        // Every call is a function of the window and the text size alone: a page opened in a window, a window changed to it, and a window changed
        // back all give the same columns (a cached or stale width would differ), and another window gives other widths
        for (int kind : KINDS) {
            for (int f : FONTS) {
                int[] first = PageGeometry.of(1600, f, kind, false, true);
                PageGeometry.of(1000, f, kind, false, true);
                PageGeometry.of(2133, f, kind, false, true);
                eq(list(first), list(PageGeometry.of(1600, f, kind, false, true)));
            }
        }
        check(PageGeometry.of(2133, 100, PageFrame.PLAIN, false, true)[PageGeometry.COLUMN] != PageGeometry.of(1600, 100, PageFrame.PLAIN, false, true)[PageGeometry.COLUMN],
                "another window, another column width");
        check(PageGeometry.of(1600, 100, PageFrame.PLAIN, false, true)[PageGeometry.COLUMN] != PageGeometry.of(1000, 100, PageFrame.PLAIN, false, true)[PageGeometry.COLUMN],
                "another window, another column width");
        eq(PageGeometry.allowedColumns(2133, 100, PageFrame.PREVIEW, false), 2);
        eq(PageGeometry.allowedColumns(1000, 100, PageFrame.PREVIEW, false), 1);
    }

    /** The page's two columns as the activity keeps them: rows in the first column and in the second. */
    private static final class FakePage implements PageReflow.Host {
        final List<Integer> content = new ArrayList<>();
        final List<Integer> second = new ArrayList<>();
        int window;
        int columnDp;
        int shaped;
        int menuKept;
        final int[] rowHeightsWide = {150, 150, 150, 150, 150, 150};

        FakePage(int window) {
            this.window = window;
        }

        int height(int row, int widthPx) {
            // A row stacks its control under a column narrower than the stack width and is then taller
            return widthPx < 560 ? 240 : rowHeightsWide[row];
        }

        void open() {
            content.clear();
            second.clear();
            for (int i = 0; i < rowHeightsWide.length; i++) {
                content.add(i);
            }
            columnDp = PageGeometry.of(window, 100, PageFrame.PREVIEW, false, false)[PageGeometry.COLUMN];
            split();
        }

        void split() {
            int[] geo = PageGeometry.of(window, 100, PageFrame.PREVIEW, false, true);
            boolean[] none = new boolean[content.size()];
            List<Boolean> joins = new ArrayList<>();
            for (int i = 0; i < none.length; i++) {
                joins.add(false);
            }
            int[] column = PageFrame.placeRows(geo[PageGeometry.COLUMNS], geo[PageGeometry.COLUMN], content.size(), new PageFrame.HeightAt() {
                @Override
                public int of(int row, int widthPx) {
                    return height(content.get(row), widthPx);
                }
            }, joins, GAP, 700);
            if (column.length > 0 && column[column.length - 1] == 1) {
                for (int i = column.length - 1; i >= 0; i--) {
                    if (column[i] == 1) {
                        second.add(0, content.remove(i));
                    }
                }
                columnDp = geo[PageGeometry.COLUMN];
            }
        }

        @Override
        public void rowsToFirst() {
            content.addAll(second);
            second.clear();
            java.util.Collections.sort(content);
        }

        @Override
        public void shape() {
            shaped++;
            columnDp = PageGeometry.of(window, 100, PageFrame.PREVIEW, false, false)[PageGeometry.COLUMN];
        }

        @Override
        public void splitAfterLayout() {
            split();
        }

        @Override
        public void menuInView() {
            menuKept++;
        }
    }

    static void g12() {
        FakePage page = new FakePage(2133);
        page.open();
        check(!page.second.isEmpty(), "at 2133 dp the rows are split in two columns: " + page.second);
        eq(650, page.columnDp);
        page.window = 1000;
        PageReflow.run(page);
        eq(list(0, 1, 2, 3, 4, 5), page.content);
        check(page.second.isEmpty(), "1000 dp has one column: nothing is left in the second");
        eq(360, page.columnDp);
        eq(1, page.shaped);
        page.window = 2133;
        PageReflow.run(page);
        check(!page.second.isEmpty(), "back at 2133 dp the page splits again");
        eq(650, page.columnDp);
        eq(2, page.shaped);
        // The sequence is the same three steps in the same order on every change
        final List<String> steps = new ArrayList<>();
        PageReflow.run(new PageReflow.Host() {
            @Override
            public void rowsToFirst() {
                steps.add("rows");
            }

            @Override
            public void shape() {
                steps.add("shape");
            }

            @Override
            public void splitAfterLayout() {
                steps.add("split");
            }

            @Override
            public void menuInView() {
                steps.add("menu");
            }
        });
        eq(Arrays.asList("rows", "shape", "split", "menu"), steps);
    }

    static void g13() {
        int[] g = PageGeometry.of(1000, 130, PageFrame.PREVIEW, false, true);
        eq(list(1, 640, 640, 1), list(g[PageGeometry.COLUMNS], g[PageGeometry.COLUMN], g[PageGeometry.SETTINGS], g[PageGeometry.UNDER]));
        eq(640, g[PageGeometry.PREVIEW]);
        int[] h = PageGeometry.of(1000, 130, PageFrame.HUD, false, true);
        eq(list(1, 640, 1), list(h[PageGeometry.COLUMNS], h[PageGeometry.COLUMN], h[PageGeometry.UNDER]));
        // At the car's window the preview stays beside the settings at both text sizes
        eq(0, PageGeometry.of(1600, 130, PageFrame.PREVIEW, false, true)[PageGeometry.UNDER]);
    }

    /* ------------------------------------------------------------------ the rows: G3, G4, G6, G16 */

    /** A setting row for the plan: the label block (a title and a long sub-text, which wrap in the width they are given) and a control. */
    private static final class Row implements ChoiceRow.Sizer {
        final int font;
        final int[] controlW;
        final int[] controlH;
        final String title = "Screen edge";
        final String sub = "Shows a coloured edge round the screen while the speed is over the limit, and keeps it there until the speed drops again";
        final int[] lastW;
        final int[] lastH;

        Row(int font, int[] controlW, int[] controlH) {
            this.font = font;
            this.controlW = controlW;
            this.controlH = controlH;
            lastW = new int[controlW.length + 1];
            lastH = new int[controlW.length + 1];
        }

        int lineHeight(int sp) {
            return Math.round(sp * font / 100f * 1.25f);
        }

        @Override
        public int[] size(int child, int atMost) {
            int w;
            int h;
            if (child == 0) {
                int natural = Math.max(TextWidth.dp(title, Theme.TEXT_PRIMARY_SP, font), TextWidth.dp(sub, Theme.TEXT_SECONDARY_SP, font));
                w = Math.min(atMost, natural);
                h = TextWidth.lines(title, Theme.TEXT_PRIMARY_SP, font, w) * lineHeight(Theme.TEXT_PRIMARY_SP)
                        + TextWidth.lines(sub, Theme.TEXT_SECONDARY_SP, font, w) * lineHeight(Theme.TEXT_SECONDARY_SP);
            } else {
                w = controlW[child - 1];
                h = controlH[child - 1];
            }
            lastW[child] = w;
            lastH[child] = h;
            return new int[] {w, h};
        }
    }

    private static int below(int font) {
        return Math.round(Theme.ROW_STACK_BELOW_DP * font / 100f) - 2 * Theme.APP_CARD_PAD_DP;
    }

    /** No child outside the row, none over another, and the height holds the lowest; hidden children (width below 0) are left out. */
    private static void fits(int[] p, int width, int[] w, int[] h, String what) {
        int n = w.length;
        for (int i = 0; i < n; i++) {
            if (w[i] < 0) {
                continue;
            }
            int x = p[2 * i];
            int y = p[2 * i + 1];
            check(x >= 0 && x + w[i] <= Math.max(width, w[i]), what + ": child " + i + " inside the width, x " + x + " w " + w[i] + " in " + width);
            check(y >= 0 && y + h[i] <= p[2 * n], what + ": child " + i + " inside the height, y " + y + " h " + h[i] + " in " + p[2 * n]);
            for (int j = i + 1; j < n; j++) {
                if (w[j] < 0) {
                    continue;
                }
                boolean apart = x + w[i] <= p[2 * j] || p[2 * j] + w[j] <= x || y + h[i] <= p[2 * j + 1] || p[2 * j + 1] + h[j] <= y;
                check(apart, what + ": children " + i + " and " + j + " do not overlap");
            }
        }
    }

    private static int[] sizes(int[] last, int n) {
        return Arrays.copyOf(last, n);
    }

    static void g3() {
        String[] names = {"switch", "button", "chips", "hidden"};
        for (int f : FONTS) {
            int[][] cw = {{96}, {TextWidth.dp("Reset all settings", Theme.TEXT_PRIMARY_SP, f) + 32}, {520}, {-1}};
            int[][] ch = {{48}, {56}, {96}, {0}};
            for (int k = 0; k < cw.length; k++) {
                for (int width = 200; width <= 1200; width++) {
                    Row row = new Row(f, cw[k], ch[k]);
                    int[] p = ChoiceRow.layout(true, below(f), width, GAP, Theme.ROW_LABEL_MIN_DP, 2, row);
                    fits(p, width, sizes(row.lastW, 2), sizes(row.lastH, 2), names[k] + " font " + f + " width " + width);
                }
            }
            // A plain chip group (no control at the right): chips wrap to more lines, never clipped
            for (int width = 200; width <= 1200; width++) {
                int[] w = {150, 120, 200, 90, 260};
                final int[] h = {44, 44, 44, 44, 44};
                int[] p = ChoiceRow.layout(false, 0, width, GAP, 0, 5, fixed(w, h));
                fits(p, width, w, h, "chips font " + f + " width " + width);
            }
        }
    }

    private static ChoiceRow.Sizer fixed(final int[] w, final int[] h) {
        return new ChoiceRow.Sizer() {
            @Override
            public int[] size(int child, int atMost) {
                return new int[] {w[child], h[child]};
            }
        };
    }

    static void g4() {
        for (int f : FONTS) {
            for (int width = 200; width <= 1200; width++) {
                int[] w = {150, 90, 140, 200};
                int[] h = {44, 44, 44, 44};
                int[] first = ChoiceRow.layout(false, 0, width, GAP, 0, 4, fixed(w, h));
                int reported = first[first.length - 1];
                eq(list(first), list(ChoiceRow.layout(false, 0, reported, GAP, 0, 4, fixed(w, h))));
                // A setting row reports the width it was offered, so measuring it again there is the same call
                Row a = new Row(f, new int[] {260}, new int[] {56});
                Row b = new Row(f, new int[] {260}, new int[] {56});
                eq(list(ChoiceRow.layout(true, below(f), width, GAP, Theme.ROW_LABEL_MIN_DP, 2, a)), list(ChoiceRow.layout(true, below(f), width, GAP, Theme.ROW_LABEL_MIN_DP, 2, b)));
            }
        }
    }

    /** Whether the last child of a plan is under the first, at the left on a line of its own. */
    private static boolean stacked(int[] p, int n) {
        return p[2 * (n - 1) + 1] > 0 && p[2 * (n - 1)] == 0;
    }

    static void g6() {
        for (int f : FONTS) {
            int below = below(f);
            boolean[] want = {true, false, false};
            for (int d = -1; d <= 1; d++) {
                for (int again = 0; again < 2; again++) {
                    Row row = new Row(f, new int[] {96}, new int[] {48});
                    int[] p = ChoiceRow.layout(true, below, below + d, GAP, Theme.ROW_LABEL_MIN_DP, 2, row);
                    eq(want[d + 1], stacked(p, 2));
                }
            }
        }
    }

    static void g16() {
        for (int f : FONTS) {
            int[] controls = {96, TextWidth.dp("Reset all settings", Theme.TEXT_PRIMARY_SP, f) + 32};
            for (int control : controls) {
                for (int width = below(f); width <= 1200; width++) {
                    Row row = new Row(f, new int[] {control}, new int[] {56});
                    int[] p = ChoiceRow.layout(true, below(f), width, GAP, Theme.ROW_LABEL_MIN_DP, 2, row);
                    String at = "font " + f + " control " + control + " width " + width;
                    check(row.lastW[0] <= width - control - GAP, at + ": the label block is measured beside the control, not at the full width, it is " + row.lastW[0]);
                    check(!stacked(p, 2), at + ": the control stays beside its label");
                    eq(width - control, p[2]);
                    // one line: the control starts level with the label block's line
                    check(p[3] < row.lastH[0], at + ": same line");
                }
            }
        }
        // A control too wide to leave the label its least room stacks (never a sliver of label)
        Row wide = new Row(100, new int[] {500}, new int[] {56});
        check(stacked(ChoiceRow.layout(true, 560, 600, GAP, Theme.ROW_LABEL_MIN_DP, 2, wide), 2), "a 500 dp control in 600 dp leaves the label under its least room: it stacks");
        eq(Integer.valueOf(560 - 96 - GAP), Integer.valueOf(ChoiceRow.labelMax(true, 560, 560, GAP, 96)));
        eq(Integer.valueOf(500), Integer.valueOf(ChoiceRow.labelMax(true, 560, 500, GAP, 96)));
        eq(Integer.valueOf(500), Integer.valueOf(ChoiceRow.labelMax(false, 560, 500, GAP, 96)));
    }

    /* ------------------------------------------------------------------ the sliders: G5, G17, G18, G19 */

    private static final String[] LABELS = {"Across", "Distance from the top edge", "Down", "Opacity of the sign"};

    /** The parts of three slider rows at a text size: labels wrap in the width they get, a value is one line, the track of the second row carries ticks. */
    private static final class Cells implements SliderPlan.Cells {
        final int font;

        Cells(int font) {
            this.font = font;
        }

        int line() {
            return Math.round(Theme.TEXT_PRIMARY_SP * font / 100f * 1.25f);
        }

        @Override
        public int labelWidth(int row, int atMost) {
            return Math.min(TextWidth.dp(LABELS[row], Theme.TEXT_PRIMARY_SP, font), atMost);
        }

        @Override
        public int height(int row, int col, int width) {
            if (col == 0) {
                return TextWidth.lines(LABELS[row], Theme.TEXT_PRIMARY_SP, font, Math.max(1, width)) * line();
            }
            if (col == 2 && row == 1) {
                return 88;
            }
            return col == SliderPlan.COLUMNS - 1 ? line() : TOUCH;
        }
    }

    private static int bottom(SliderPlan.Result r, int row) {
        int b = 0;
        for (int c = 0; c < SliderPlan.COLUMNS; c++) {
            b = Math.max(b, r.y[row * SliderPlan.COLUMNS + c] + r.h[row * SliderPlan.COLUMNS + c]);
        }
        return b;
    }

    private static int top(SliderPlan.Result r, int row) {
        int t = Integer.MAX_VALUE;
        for (int c = 0; c < SliderPlan.COLUMNS; c++) {
            if (r.h[row * SliderPlan.COLUMNS + c] > 0) {
                t = Math.min(t, r.y[row * SliderPlan.COLUMNS + c]);
            }
        }
        return t;
    }

    private static SliderPlan.Result plan(int rows, int width, int f) {
        float font = f / 100f;
        return SliderPlan.layout(rows, width, Math.round(Theme.ROW_STACK_BELOW_DP * font) - 2 * Theme.APP_CARD_PAD_DP, TOUCH, Theme.MIN_TRACK_DP,
                SliderPlan.scaled(Theme.SLIDER_VALUE_COL_DP, font), GAP, SliderPlan.scaled(Theme.SLIDER_LABEL_MAX_DP, font), new Cells(f));
    }

    static void g5() {
        eq(48, TOUCH);   // the app screens' touch target (SS7): the grid's slider fit is swept at it
        int least = 2 * TOUCH + 2 * GAP + Theme.MIN_TRACK_DP;
        for (int f : FONTS) {
            for (int width = least; width <= 1200; width++) {
                int rows = 4;
                SliderPlan.Result r = plan(rows, width, f);
                String at = "font " + f + " width " + width + (r.stacked ? " stacked" : " side by side");
                int n = SliderPlan.COLUMNS;
                for (int row = 0; row < rows; row++) {
                    int track = r.w[row * n + 2];
                    check(track >= Theme.MIN_TRACK_DP, at + ": track " + track + " row " + row);
                    eq(r.w[2], track);
                    for (int c = 0; c < n; c++) {
                        int i = row * n + c;
                        check(r.x[i] >= 0 && r.x[i] + r.w[i] <= width, at + ": part " + c + " of row " + row + " inside the card");
                        check(r.y[i] >= 0 && r.y[i] + r.h[i] <= r.total, at + ": part " + c + " of row " + row + " inside the height");
                        for (int d = c + 1; d < n; d++) {
                            int j = row * n + d;
                            boolean apart = r.x[i] + r.w[i] <= r.x[j] || r.x[j] + r.w[j] <= r.x[i] || r.y[i] + r.h[i] <= r.y[j] || r.y[j] + r.h[j] <= r.y[i];
                            check(apart, at + ": parts " + c + " and " + d + " of row " + row + " apart");
                        }
                    }
                    // the label's box and the value's box are disjoint, with the gap between them when they share a line
                    int label = row * n;
                    int value = row * n + n - 1;
                    boolean sameLine = r.y[label] < r.y[value] + r.h[value] && r.y[value] < r.y[label] + r.h[label];
                    check(!sameLine || r.x[label] + r.w[label] + GAP <= r.x[value], at + ": label and value apart on row " + row);
                    if (r.stacked) {
                        int lineTop = Math.min(r.y[row * n + 1], Math.min(r.y[row * n + 2], r.y[row * n + 3]));
                        int headBottom = Math.max(r.y[label] + r.h[label], r.y[value] + r.h[value]);
                        check(lineTop >= headBottom + GAP, at + ": the slider line is a gap under the label line on row " + row);
                    }
                    if (row > 0) {
                        check(top(r, row) >= bottom(r, row - 1) + GAP, at + ": row " + row + " a gap under row " + (row - 1));
                    }
                }
                check(r.total >= bottom(r, rows - 1), at + ": the height holds the last row");
                if (!r.stacked) {
                    check(width >= Math.round(Theme.ROW_STACK_BELOW_DP * f / 100f) - 2 * Theme.APP_CARD_PAD_DP, at + ": side by side only from the stack width");
                }
            }
        }
        // a card with no rows has no height
        eq(0, plan(0, 600, 100).total);
    }

    static void g17() {
        for (int f : FONTS) {
            for (int width = 296; width <= 1200; width++) {
                SliderPlan.Result r = plan(3, width, f);
                int right = 0;
                for (int i = 0; i < r.x.length; i++) {
                    right = Math.max(right, r.x[i] + r.w[i]);
                }
                check(right <= width, "font " + f + " width " + width + ": the slider line reaches " + right);
                if (!r.stacked) {
                    // side by side means the whole line, with the track at its least, fits the width
                    int fixed = 2 * TOUCH + SliderPlan.scaled(Theme.SLIDER_VALUE_COL_DP, f / 100f) + 4 * GAP;
                    check(width - fixed - r.w[0] >= Theme.MIN_TRACK_DP, "font " + f + " width " + width + ": side by side with a track under its least");
                }
            }
        }
    }

    static void g18() {
        for (int f : FONTS) {
            int col = SliderPlan.scaled(Theme.SLIDER_VALUE_COL_DP, f / 100f);
            int text = TextWidth.dp(Theme.SLIDER_VALUE_SAMPLE, Theme.TEXT_PRIMARY_SP, f);
            check(text <= col, "font " + f + ": \"" + Theme.SLIDER_VALUE_SAMPLE + "\" is " + text + " dp, its column " + col);
        }
        check(SliderPlan.scaled(Theme.SLIDER_VALUE_COL_DP, 1.3f) > SliderPlan.scaled(Theme.SLIDER_VALUE_COL_DP, 1.0f), "the column grows with the text");
    }

    static void g19() {
        long[][] sets = {{0, 25, 50, 75, 100}, {0, 35, 65, 95}, {1000, 1500, 2000, 2500}, {0, 100}, {10, 20, 30, 40}, {10000, 12500, 15000, 17500, 20000}};
        int dropped = 0;
        for (int f : FONTS) {
            for (long[] stops : sets) {
                for (int track = 160; track <= 900; track++) {
                    float[] centre = new float[stops.length];
                    float[] width = new float[stops.length];
                    long min = stops[0];
                    long max = stops[stops.length - 1];
                    boolean allFit = true;
                    for (int i = 0; i < stops.length; i++) {
                        centre[i] = track * (stops[i] - min) / (float) (max - min);
                        width[i] = TextWidth.dp(String.valueOf(stops[i]), Theme.TEXT_TICK_SP, f);
                    }
                    for (int i = 1; i < stops.length; i++) {
                        allFit &= centre[i] - width[i] / 2 - (centre[i - 1] + width[i - 1] / 2) >= Theme.SPACE_S_DP;
                    }
                    boolean[] shown = SliderPlan.tickLabels(centre, width, Theme.SPACE_S_DP);
                    String at = "font " + f + " stops " + stops.length + " track " + track;
                    check(shown[0], at + ": the first label is drawn");
                    int previous = -1;
                    int count = 0;
                    for (int i = 0; i < stops.length; i++) {
                        if (!shown[i]) {
                            continue;
                        }
                        count++;
                        if (previous >= 0) {
                            check(centre[i] - width[i] / 2 - (centre[previous] + width[previous] / 2) >= Theme.SPACE_S_DP, at + ": labels " + previous + " and " + i + " do not touch");
                        }
                        previous = i;
                    }
                    if (allFit) {
                        eq(stops.length, count);
                    } else {
                        dropped++;
                    }
                }
            }
        }
        // the grid reaches widths where labels would touch, so the rule is run on cases that drop some
        check(dropped > 100, "cases with touching labels: " + dropped);
    }

    /* ------------------------------------------------------------------ the split, the wizard, the hub: G11, G14, G15 */

    static void g11() {
        List<Boolean> joins = Arrays.asList(false, false, false, false, false);
        PageFrame.HeightAt rows = new PageFrame.HeightAt() {
            @Override
            public int of(int row, int widthPx) {
                // a row stacks its control under a narrower column and is taller there
                return widthPx < 560 ? 200 : 100;
            }
        };
        // At the one-column width the five rows fit the 600 high page; at the two-column width (440) they do not, and the split is made from those heights
        int[] one = PageFrame.placeRows(2, 896, 5, rows, joins, GAP, 600);
        eq("00000", cols(one));
        int[] two = PageFrame.placeRows(2, 440, 5, rows, joins, GAP, 600);
        check(two[4] == 1, "split at the two-column width: " + cols(two));
        check(cols(two).startsWith("0") && cols(two).contains("1"), "both columns have rows: " + cols(two));
        // A window that allows one column never splits
        eq("00000", cols(PageFrame.placeRows(1, 440, 5, rows, joins, GAP, 600)));
        eq(0, PageFrame.placeRows(2, 440, 0, rows, new ArrayList<Boolean>(), GAP, 600).length);
    }

    /**
     * F4b: the split fills the first column first. A page never has one column empty or short beside a full one: the Quick button page
     * (a loose note, then one joined group of cards) stays in one column, and on any page that does split the first column is at least
     * as tall as the second.
     */
    static void g11b() {
        // note, then four cards that must stay together: the only cut would leave the note alone in column 1
        List<Boolean> quick = Arrays.asList(false, false, true, true, true);
        final int[] quickH = {60, 300, 300, 300, 300};
        for (int body : new int[] {849 - 24, 697 - 24}) {
            int[] col = PageFrame.placeRows(2, 440, 5, new PageFrame.HeightAt() {
                @Override
                public int of(int row, int widthPx) {
                    return quickH[row];
                }
            }, quick, GAP, body);
            eq("00000", cols(col));
        }
        // every row list of a few shapes, at both body heights: whatever the split, column 0 is the first and the taller
        int[][] shapes = {{100, 100, 100, 100, 100}, {60, 300, 300}, {300, 60, 60, 60}, {120, 240, 120, 240, 120, 240}, {90, 90}};
        for (int[] shape : shapes) {
            for (int body : new int[] {849 - 24, 697 - 24}) {
                final int[] h = shape;
                List<Boolean> joins = new ArrayList<>();
                for (int i = 0; i < h.length; i++) {
                    joins.add(false);
                }
                int[] col = PageFrame.placeRows(2, 440, h.length, new PageFrame.HeightAt() {
                    @Override
                    public int of(int row, int widthPx) {
                        return h[row];
                    }
                }, joins, GAP, body);
                check(col[0] == 0, "the first row is in the first column: " + cols(col));
                int[] sum = new int[2];
                int[] n = new int[2];
                for (int i = 0; i < h.length; i++) {
                    sum[col[i]] += h[i] + (n[col[i]] > 0 ? GAP : 0);
                    n[col[i]]++;
                }
                check(sum[0] >= sum[1], "the first column is filled first: " + cols(col) + " " + sum[0] + " vs " + sum[1]);
            }
        }
    }

    private static String cols(int[] c) {
        StringBuilder s = new StringBuilder();
        for (int v : c) {
            s.append(v);
        }
        return s.toString();
    }

    static void g14() {
        for (int w : WINDOWS) {
            int[] c = PageGeometry.wizard(w);
            int room = w - 2 * Theme.PAGE_PAD_DP;
            String at = "window " + w;
            check(c[PageGeometry.WIZ_MIDDLE] >= Theme.MIN_COLUMN_DP, at + ": the middle column is " + c[PageGeometry.WIZ_MIDDLE]);
            check(c[PageGeometry.WIZ_EXPLAIN] >= Theme.WIZ_EXPLAIN_MIN_DP && c[PageGeometry.WIZ_PREVIEW] >= Theme.WIZ_PREVIEW_MIN_DP, at + ": the side columns keep their least");
            check(c[PageGeometry.WIZ_EXPLAIN] <= Theme.WIZ_EXPLAIN_DP && c[PageGeometry.WIZ_PREVIEW] <= Theme.WIZ_PREVIEW_DP, at + ": no wider than the design");
            eq(room, c[0] + c[1] + c[2]);
        }
        // The car window keeps the designed side columns, and the narrow window gives way
        eq(list(360, 812, 380), list(PageGeometry.wizard(1600)));
        check(PageGeometry.wizard(1000)[PageGeometry.WIZ_PREVIEW] < Theme.WIZ_PREVIEW_DP, "a narrow window narrows the preview first");
    }

    static void g15() {
        for (int w : new int[] {1000, 1300, 1600, 2133}) {
            for (int f : FONTS) {
                // B3 (U14): the columns and their width do not depend on the text size; a column is never under 376 dp once one fits
                int columns = PageFrame.hubColumns(w);
                int card = PageFrame.hubCardWidthDp(w, columns);
                check(columns >= 1 && columns <= Theme.HUB_COLUMNS_MAX, "hub " + w + "/" + f + ": columns " + columns);
                check(w < 2 * Theme.PAGE_PAD_DP + Theme.HUB_CARD_MIN_DP || card >= Theme.HUB_CARD_MIN_DP, "hub " + w + "/" + f + ": a column of " + card + " dp is under the least");
                check(columns * card + (columns - 1) * Theme.SPACE_L_DP + 2 * Theme.PAGE_PAD_DP <= w, "hub " + w + "/" + f + ": the cards fit the window");
                // the Layout page: its settings take the whole room, in columns no narrower than the least
                int[] g = PageGeometry.of(w, f, PageFrame.FULL, false, true);
                check(g[PageGeometry.COLUMN] >= Theme.MIN_COLUMN_DP, "Layout " + w + "/" + f + ": column " + g[PageGeometry.COLUMN]);
                eq(PageFrame.regionDp(w, f), PageGeometry.of(w, f, PageFrame.FULL, false, false)[PageGeometry.SETTINGS]);
            }
        }
        // the car window: four columns of 376 dp with 16 dp gutters, at every text size (B3, H1)
        eq(4, PageFrame.hubColumns(1600));
        eq(376, PageFrame.hubCardWidthDp(1600, 4));
        eq(3, PageFrame.hubColumns(1599));
    }

    /* ------------------------------------------------------------------ F5b */
    static void faintCentred() throws Exception {
        // F-L2: the window sizes of the car (1600x849 and 1600x697 dp at 1.5 px per dp) and a few others
        int[][] windows = {{2400, 1274}, {2400, 1046}, {1000, 600}, {3200, 2000}, {640, 640}};
        for (int[] win : windows) {
            float[] m = Ui.faintMark(win[0], win[1]);
            float height = m[2];
            float width = Theme.LOGO_MARK_W * height / Theme.LOGO_MARK_H;
            String at = win[0] + "x" + win[1];
            check(Math.abs(height - win[1] * 0.58f) < 0.01f, at + ": height is 58 % of the window, was " + height);
            check(Math.abs((m[0] - width / 2f) - win[0] / 2f) < 0.01f, at + ": horizontal centre is the window centre");
            check(Math.abs((m[1] - height / 2f) - win[1] / 2f) < 0.01f, at + ": vertical centre is the window centre");
        }
        SourcePins p = new SourcePins(probeDir);
        p.times("Ui", "float[] m = faintMark(getWidth(), getHeight()); icons.faint(canvas, m[0], m[1], m[2]);", 1);
    }

    /* ------------------------------------------------------------------ F5h */
    static void f5hResize() throws Exception {
        FakePage page = new FakePage(2133);
        page.open();
        List<Integer> first = new ArrayList<>(page.content);
        List<Integer> second = new ArrayList<>(page.second);
        check(!second.isEmpty(), "two columns at 2133 dp");
        // a day or night flip: the same width and height. Nothing is touched, whatever the rows have grown to
        check(!PageReflow.runIfResized(page, 2133, 1274, 2133, 1274), "the same size does not reflow");
        eq(first, page.content);
        eq(second, page.second);
        eq(0, page.shaped);
        check(PageReflow.runIfResized(page, 2133, 1274, 1000, 1274), "a narrower window reflows");
        eq(1, page.shaped);
        check(PageReflow.runIfResized(page, 1000, 1274, 1000, 600), "a lower window reflows");
        eq(2, page.shaped);
        check(PageReflow.runIfResized(page, 1000, 600, 2133, 600), "a wider window reflows");
        eq(3, page.shaped);
        // F5i: every reflow brings the open page clear of the menu fades; one that did not run leaves the menu alone
        eq(3, page.menuKept);
        SourcePins p = new SourcePins(probeDir);
        p.times("SettingsActivity", "PageReflow.runIfResized(new PageReflow.Host() {", 1);
        p.times("SettingsActivity", "PageReflow.run(", 0);
        p.times("SettingsActivity", "}, shapedW, shapedH, windowDp(), windowHeightDp());", 1);
        p.times("SettingsActivity", "shapedW = windowDp(); shapedH = windowHeightDp();", 1);
        // F5i (refuter-09 P3): the size is recorded where the page is shaped, never before the check; the activity cannot run on the JVM
        p.times("SettingsActivity", "private void shape(boolean two) { shapedW = windowDp(); shapedH = windowHeightDp();", 1);
        p.times("SettingsActivity", "shapedW =", 2);
        p.times("SettingsActivity", "shapedH =", 2);
        p.times("SettingsActivity", "public void menuInView() { if (navScroll != null) { Ui.keepInView(navScroll, navItems.get(page), Ui.dp(SettingsActivity.this, Theme.PAGE_FADE_DP)); } }", 1);
        p.same("PageReflow", "static void run(Host host)", "{host.rowsToFirst(); host.shape(); host.splitAfterLayout(); host.menuInView();}");
        p.same("PageReflow", "static boolean resized(int lastW, int lastH, int w, int h)", "{return lastW != w || lastH != h;}");
    }

    static void f5hMenu() throws Exception {
        // list 400 high in a child 1000 high, fades of 40: an item at 480..560 sits clear of both when scrolled to 460..540 and over
        eq(0, Ui.scrollFor(0, 80, 0, 400, 1000, 40));
        eq(0, Ui.scrollFor(0, 80, 300, 400, 1000, 40));
        eq(600, Ui.scrollFor(920, 1000, 0, 400, 1000, 40));
        eq(200, Ui.scrollFor(480, 560, 0, 400, 1000, 40));
        eq(200, Ui.scrollFor(480, 560, 200, 400, 1000, 40));
        eq(440, Ui.scrollFor(480, 560, 600, 400, 1000, 40));
        for (int y = 0; y <= 600; y += 10) {
            for (int top = 0; top <= 920; top += 40) {
                int to = Ui.scrollFor(top, top + 80, y, 400, 1000, 40);
                check(to >= 0 && to <= 600, "inside the list: " + to);
                check(to == 0 || top - 40 >= to, "clear of the top fade: item " + top + " from " + y + " to " + to);
                check(to == 600 || top + 80 + 40 <= to + 400, "clear of the bottom fade: item " + top + " from " + y + " to " + to);
            }
        }
        SourcePins p = new SourcePins(probeDir);
        p.times("SettingsActivity", "if (navScroll != null) { Ui.keepInView(navScroll, navItems.get(page), Ui.dp(this, Theme.PAGE_FADE_DP)); }", 1);
        p.times("SettingsActivity", "navScroll = Ui.fadedScroll(this);", 1);
        p.times("SettingsActivity", "navScroll = new ScrollView(this);", 0);
        p.same("Ui", "static ScrollView fadedScroll(Context c)", "{return new ScrollView(c) { @Override protected float getTopFadingEdgeStrength() { return ((ScrollView) this).getScrollY() > 0 ? 1f : 0f; } };}");
    }

    static void f5hTouches() throws Exception {
        SourcePins p = new SourcePins(probeDir);
        // whole-body pins: a click listener, setClickable or setFocusable on either view changes the text
        p.same("Ui", "static View divider(Context c)", "{View v = new View(c); GradientDrawable d = new GradientDrawable(); d.setColor(Theme.line); v.setBackground(d); return v;}");
        p.same("Ui", "static View faint(Context c)", "{final Icons icons = new Icons(); return new View(c) { @Override protected void onDraw(Canvas canvas) {"
                + " float[] m = faintMark(getWidth(), getHeight()); icons.faint(canvas, m[0], m[1], m[2]); } };}");
    }

    static void f5hLogo() throws Exception {
        SourcePins p = new SourcePins(probeDir);
        p.times("Theme", "LOGO_CAP_SHARE_PCT", 0);
        p.times("Ui", "LOGO_CAP_SHARE_PCT", 0);
        p.same("Ui", "static int logoCapPx(Context c)", "{Paint p = new Paint(); p.setTextSize(dp(c, UiSize.titleSp(sizeIndex(c))) * c.getResources().getConfiguration().fontScale);"
                + " p.setTypeface(Typeface.DEFAULT); Rect r = new Rect(); p.getTextBounds(\"H\", 0, 1, r); return r.height();}");
    }

    /* ------------------------------------------------------------------ G7, G8 and the wiring */

    /** The screen's stored-change listener as the activity has it: a write while it listens reaches the page, which must exist. */
    private static final class FakeScreen implements WizardStart.Host {
        boolean listening;
        Object page;
        final List<String> order = new ArrayList<>();

        void write() {
            if (listening) {
                // the listener refreshes the page: a missing page is the crash
                page.hashCode();
            }
        }

        @Override
        public void unlisten() {
            order.add("unlisten");
            listening = false;
        }

        @Override
        public void make() {
            order.add("make");
            write();
            page = new Object();
        }

        @Override
        public void listen() {
            order.add("listen");
            listening = true;
        }
    }

    static void g7() {
        // A fresh install: the screen is listening when the Guided setup is asked for, and the page's constructor stores a setting
        FakeScreen screen = new FakeScreen();
        screen.listening = true;
        WizardStart.run(screen, true);
        eq(Arrays.asList("unlisten", "make", "listen"), screen.order);
        check(screen.page != null && screen.listening, "the page exists and the screen listens again");
        // A start inside onCreate: not listening yet (onResume registers it later); the page is made and nothing else
        FakeScreen created = new FakeScreen();
        WizardStart.run(created, false);
        eq(Arrays.asList("make"), created.order);
        check(created.page != null && !created.listening, "no listener started behind the resume's back");
    }

    static void g8() throws Exception {
        SourcePins p = new SourcePins(probeDir);
        String act = p.flat("SettingsActivity");
        // a configuration change while the Guided setup is open reaches the page and never a missing column
        check(act.contains("if(wizardOn){if(wizard!=null){wizard.reflow(windowDp());}}elseif(content!=null&&second!=null&&scroll!=null){reflow();}"), "the configuration change forks on the Guided setup");
        // a stored change heard with no page yet does not refresh it
        check(act.contains("elseif(wizardOn){widgets.refreshAll();if(wizard!=null){wizard.refresh();}}"), "a stored change with no page yet refreshes nothing");
        check(act.contains("WizardStart.run(newWizardStart.Host(){"), "the setup is started in the sequence of the start rule");
        check(act.contains("},changed!=null);"), "the screen tells the sequence whether it is listening");
    }

    static void wiring() throws Exception {
        SourcePins p = new SourcePins(probeDir);
        // the views decide nothing: each takes the stack width, the minimum and the plan from the functions
        p.same("ChoiceRow", "ChoiceRow stackBelow(int px)", "{stackBelow = px; return this;}");
        p.same("ChoiceRow", "ChoiceRow labelMin(int px)", "{labelMin = px; return this;}");
        p.same("SliderGrid", "SliderGrid stackBelow(int px)", "{stackBelow = px; return this;}");
        p.times("ChoiceRow", "planned = layout(pushLast, stackBelow, max, gap, labelMin, n, new Sizer() {", 1);
        // the row plans on every measure from its own width, and lays out exactly where the plan says (whole-body pins: a plan kept in a tag or made once changes them)
        p.same("ChoiceRow", "protected void onMeasure(int widthSpec, int heightSpec)",
                "{int max = View.MeasureSpec.getSize(widthSpec); if (gridMax > 0 && max > 0) { planGrid(max); } else { planFree(max, widthSpec, heightSpec); }}");
        p.same("ChoiceRow", "private void planFree(int max, int widthSpec, int heightSpec)",
                "{int n = getChildCount();"
                + " planned = layout(pushLast, stackBelow, max, gap, labelMin, n, new Sizer() {"
                + " @Override public int[] size(int i, int atMost) { View child = getChildAt(i); if (child.getVisibility() == GONE) { return new int[] {-1, 0}; }"
                + " measureChild(child, atMost == max ? widthSpec : View.MeasureSpec.makeMeasureSpec(atMost, Theme.MEASURE_AT_MOST), heightSpec);"
                + " return new int[] {child.getMeasuredWidth(), child.getMeasuredHeight()}; } });"
                + " boolean fills = pushLast && max > 0;"
                + " setMeasuredDimension(fills ? max : resolveSize(planned[2 * n + 1], widthSpec), planned[2 * n]);}");
        p.same("ChoiceRow", "protected void onLayout(boolean changed, int left, int top, int right, int bottom)",
                "{if (planned == null || planned.length != 2 * getChildCount() + 2) { return; }"
                + " for (int i = 0; i < getChildCount(); i++) { View child = getChildAt(i); if (child.getVisibility() != GONE) {"
                + " child.layout(planned[2 * i], planned[2 * i + 1], planned[2 * i] + child.getMeasuredWidth(), planned[2 * i + 1] + child.getMeasuredHeight()); } } }");
        p.times("SliderGrid", "planned = SliderPlan.layout(getChildCount() / COLUMNS, width, stackBelow, touch, trackMin, valueCol, gap, labelCap, new SliderPlan.Cells() {", 1);
        p.times("Widgets", ".pushLast().stackBelow(below).labelMin(Ui.dpk(context, Theme.ROW_LABEL_MIN_DP))", 1);
        p.times("Widgets", "new SliderGrid(context).stackBelow(stackWidth(false))", 2);
        // the page's geometry is read from the window every time, not kept
        p.same("SettingsActivity", "private int[] geometry(boolean two)",
                "{return PageGeometry.forPage(page, PageGeometry.of(windowDp(), fontPct(), PageFrame.kindOf(page), SettingsPages.isLook(page), two, SettingsPages.hasMenu(feature), sizeIndex()), "
                        + "two, PageFrame.regionDp(windowDp(), fontPct(), SettingsPages.hasMenu(feature), sizeIndex()));}");
        p.same("SettingsActivity", "private int windowDp()", "{DisplayMetrics m = getResources().getDisplayMetrics(); return Math.round(m.widthPixels / m.density);}");
        p.times("SettingsActivity", "int[] geo = geometry(two);", 1);
        p.times("SettingsActivity", "PageReflow.runIfResized(new PageReflow.Host() {", 1);
        // rows measured for the split are asked to measure again, so a page left in one column is not drawn with the two-column sizes (About at 1.3: its Screen line was cut)
        p.times("SettingsActivity", "}, joins, gap, scroll.getHeight()); column = PageFrame.sides(column, rightFrom, two[PageGeometry.COLUMNS]); for (int i = 0; i < n; i++) { content.getChildAt(i).requestLayout(); } if (n == 0 || column[n - 1] == 0) { return; }", 1);
        // the stack width is the Theme's, multiplied by the text size
        p.times("Slider", "boolean[] drawn = SliderPlan.tickLabels(centre, width, Ui.dpk(context, Theme.SPACE_S_DP));", 1);
        // every Theme number the rules use is there
        eq(320, Theme.MIN_COLUMN_DP);
        eq(344, Theme.MIN_COLUMN_PANEL_DP);
        eq(160, Theme.MIN_TRACK_DP);
    }
}
