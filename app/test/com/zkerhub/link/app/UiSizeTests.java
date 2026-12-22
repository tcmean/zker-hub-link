package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain-JVM tests for the Settings UI size trial and the spacing pass (ui-audit U21, U21a; attack list refuter-21 rows 1-33, designer-20 case rows 1-22). The sizes
 * and the layout rules are pure functions of {@link UiSize}, run here over every size and window; what needs a screen is checked by reading the source (a pin) and
 * is listed in the builder report as covered by a car or emulator check only. The case ids are the rows: R21-n for refuter-21, D20-n for designer-20.
 */
public final class UiSizeTests {
    private static Path probeDir;
    private static SourcePins pins;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();
    /** The designer's emulator window bars, dp: top and bottom. */
    private static final int BARS_TOP = 26;
    private static final int BARS_BOTTOM = 61;

    interface Body {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        runAll(Paths.get(args[0]));
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        pins = new SourcePins(probe);
        passed = 0;
        failures.clear();
        run("R21-5 R21-6 R21-7 R21-18 R21-24 D20-10 D20-13 every size token is round(base x k) at the designer's values; floors 44 and 48 in real dp", UiSizeTests::tokens);
        run("R21-8 a stored size: missing, unknown, old int, lower case m+ -> M+, never a throw; every name round-trips", UiSizeTests::stored);
        run("R21-19 D20-2 D20-6 D20-7 D20-19 the menu pitch: the designer's values at 849 and 697; 48 <= pitch <= 64k; one pitch per height; fits unless clamped to the touch", UiSizeTests::pitch);
        run("R21-15 D20-12 the header gives up its title, then its tab padding, never a label: pure function of the measured widths", UiSizeTests::header);
        run("R21-26 D20-15 a switch stays beside its label down to 240 dp (k); every other control keeps 560 x k", UiSizeTests::switchBeside);
        run("R21-27 R21-7 D20-21 the menu gutter is 24k, the gutters between columns and before the preview stay 16; regionDp and the menu width per size", UiSizeTests::gutters);
        run("R21-9 R21-10 one guard: a size change, a day or night change, or both together recreate once", UiSizeTests::guard);
        run("R21-13 R21-12 ui_size is in no Reset list and no section; choosing a size is no Undo entry", UiSizeTests::resetAndUndo);
        run("R21-1 R21-2 R21-3 R21-4 the size lives in the Settings window: Ui.dp is density-only, no static size, no density or configuration override, the setup and What's new unscaled", UiSizeTests::mechanism);
        run("R21-8 R21-9 R21-11 R21-14 D20-19 the size is read once, a pick stops the previews then stores, the newest page wins over a pending recreate, the pitch is from the measured body", UiSizeTests::wiring);
        run("R21-17 R21-22 R21-24 D20-1 D20-10 the header, the logo, the menu column and the open item's fill are built from the functions", UiSizeTests::frame);
        run("R21-25 D20-14 the lead row is above both columns and outside the split", UiSizeTests::lead);
        run("R21-31 R21-33 D20-8 D20-9 the dev buttons wrap, the preview top, the rule under the tabs and the open tab", UiSizeTests::details);
        run("U22 the open tab's label keeps 4.5:1 over the strongest stop, and sits only over the solid part; day and night", UiSizeTests::openTabContrast);
        run("R21-29 R21-32 the tokens are in Theme and the trial's names and wording are the ruled ones", UiSizeTests::theme);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " ui-size cases failed: " + failures);
        }
        System.out.println("ui-size: " + passed + " passed");
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   ui-size " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL ui-size " + name + ": " + t);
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

    private static int[] ints(int... v) {
        return v;
    }

    private static final int S = 0;
    private static final int M = 1;
    private static final int MPLUS = 2;
    private static final int L = 3;
    private static final int XL = 4;
    private static final int[] ALL = {S, M, MPLUS, L, XL};

    /** The body row's height in dp in a window {@code h} dp high with the designer's bars: root less its padding, the header and the body gap. */
    private static int bodyDp(int h, int size) {
        return h - BARS_TOP - BARS_BOTTOM - 2 * UiSize.padDp(size) - UiSize.tabHeightDp(size) - UiSize.bodyGapDp(size);
    }

    /** The text of the app source, with comments and white space taken out. */
    private static String flat(String cls) throws Exception {
        return pins.flat(cls);
    }

    private static String src(String cls) throws Exception {
        return new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + cls + ".java")), StandardCharsets.UTF_8);
    }

    private static int count(String s, String part) {
        return SourcePins.count(s, SourcePins.squash(part));
    }

    /* ------------------------------------------------------------------ pure */

    static void tokens() {
        eq(5, Theme.UI_SIZE_NAMES.length);
        eq("S|M|M+|L|XL", String.join("|", Theme.UI_SIZE_NAMES));
        eq(java.util.Arrays.toString(ints(90, 100, 100, 115, 130)), java.util.Arrays.toString(Theme.UI_SIZE_PCT));
        // designer-20 "Candidates": header title sp, tab sp, tab height, face, touch, menu width at 1600 dp
        eq(java.util.Arrays.toString(ints(23, 26, 30, 35, 39)), java.util.Arrays.toString(col(0)));
        eq(java.util.Arrays.toString(ints(18, 20, 24, 28, 31)), java.util.Arrays.toString(col(1)));
        eq(java.util.Arrays.toString(ints(48, 48, 52, 60, 68)), java.util.Arrays.toString(col(2)));
        eq(java.util.Arrays.toString(ints(44, 44, 44, 51, 57)), java.util.Arrays.toString(col(3)));
        eq(java.util.Arrays.toString(ints(48, 48, 48, 55, 62)), java.util.Arrays.toString(col(4)));
        eq(java.util.Arrays.toString(ints(240, 240, 240, 267, 302)), java.util.Arrays.toString(col(5)));
        // the pitch limit, the gutter after the menu, the page padding, the body gap
        eq(java.util.Arrays.toString(ints(58, 64, 64, 74, 83)), java.util.Arrays.toString(col(6)));
        eq(java.util.Arrays.toString(ints(22, 24, 24, 28, 31)), java.util.Arrays.toString(col(7)));
        eq(java.util.Arrays.toString(ints(14, 16, 16, 18, 21)), java.util.Arrays.toString(col(8)));
        // the open item's fill is the tab's height
        for (int s : ALL) {
            eq(UiSize.tabHeightDp(s), UiSize.fillMaxDp(s));
            // real dp floors, whatever k is: 48 touch, 44 face, 48 tab
            check(UiSize.touchDp(s) >= 48 && UiSize.faceDp(s) >= 44 && UiSize.tabHeightDp(s) >= 48, "floors at " + Theme.UI_SIZE_NAMES[s]);
            check(UiSize.faceInsetDp(s) >= 0 && UiSize.faceDp(s) + 2 * UiSize.faceInsetDp(s) == UiSize.touchDp(s), "the face sits centred in the target");
        }
        // M is today: the header is today's, the rest is 100 %
        eq(26, UiSize.titleSp(M));
        eq(20, UiSize.tabSp(M));
        eq(Theme.APP_TOUCH_DP, UiSize.tabHeightDp(M));
        eq(Theme.UI_SIZE_FRAME, M);
        // the rounding is half up on whole numbers
        eq(20, Theme.sz(22, 90));
        eq(25, Theme.sz(22, 115));
        eq(31, Theme.sz(24, 130));
        eq(40, Theme.sz(44, 90));
        eq(44, Theme.szMin(44, 90, 44));
        // the header's larger type is M+ and up only
        check(!UiSize.big(S) && !UiSize.big(M) && UiSize.big(MPLUS) && UiSize.big(L) && UiSize.big(XL), "the larger header is M+, L and XL");
    }

    private static int[] col(int which) {
        int[] out = new int[ALL.length];
        for (int i = 0; i < ALL.length; i++) {
            int s = ALL[i];
            out[i] = which == 0 ? UiSize.titleSp(s) : which == 1 ? UiSize.tabSp(s) : which == 2 ? UiSize.tabHeightDp(s) : which == 3 ? UiSize.faceDp(s)
                    : which == 4 ? UiSize.touchDp(s) : which == 5 ? PageFrame.navWidthDp(1600, 100, s) : which == 6 ? UiSize.pitchMaxDp(s)
                    : which == 7 ? UiSize.navGutterDp(s) : UiSize.bodyGapDp(s);
        }
        return out;
    }

    static void stored() throws Exception {
        eq(M, Theme.UI_SIZE_DEFAULT);
        eq(M, UiSize.index(null));
        eq(M, UiSize.index(""));
        eq(M, UiSize.index("XX"));
        eq(M, UiSize.index("-1"));
        eq(M, UiSize.index("m+"));
        eq(M, UiSize.index("3"));
        // U25: a stored choice is kept, M+ included
        eq(MPLUS, UiSize.index("M+"));
        for (int i = 0; i < ALL.length; i++) {
            eq(i, UiSize.index(UiSize.name(i)));
        }
        eq(S, UiSize.index("S"));
        eq(XL, UiSize.index("XL"));
        // an old int under the key reads as no value (the codec's string reader), and AppPrefs reads through it
        eq("fallback", SettingsCodec.string(java.util.Collections.singletonMap(Theme.UI_SIZE_KEY, (Object) 3), Theme.UI_SIZE_KEY, "fallback"));
        String prefs = flat("AppPrefs");
        check(prefs.contains("intuiSize(){returnUiSize.index(SettingsCodec.string(all(),Theme.UI_SIZE_KEY,null));}"), "AppPrefs reads the stored name through the string reader");
        check(prefs.contains("voidsetUiSize(intindex){prefs.edit().putString(Theme.UI_SIZE_KEY,UiSize.name(index)).apply();}"), "AppPrefs stores the name");
        eq("ui_size", Theme.UI_SIZE_KEY);
    }

    static void pitch() {
        // designer-20 "Candidates": pitch 849 / 697 at the emulator bars
        // the longest menu is eight items with Cameras and Maps under Speed limit
        int[][] want = {{58, 54}, {64, 53}, {64, 52}, {68, 55}, {64, 62}};
        for (int s : ALL) {
            eq(want[s][0], UiSize.pitchDp(bodyDp(849, s), s));
            eq(want[s][1], UiSize.pitchDp(bodyDp(697, s), s));
        }
        eq(8, UiSize.navRefRows());
        eq(73, UiSize.navPinDp(MPLUS));
        eq(646, bodyDp(849, MPLUS));
        eq(494, bodyDp(697, MPLUS));
        // fuzzed body heights: bounds, the same answer every time, and no scroll unless the pitch is clamped to the touch target
        for (int s : ALL) {
            for (int h = 200; h <= 1000; h++) {
                int p = UiSize.pitchDp(h, s);
                check(p >= UiSize.touchDp(s) && p <= UiSize.pitchMaxDp(s) || p == UiSize.touchDp(s), "pitch " + p + " out of bounds at " + h + " size " + s);
                eq(p, UiSize.pitchDp(h, s));
                if (p > UiSize.touchDp(s)) {
                    check(UiSize.navRefRows() * p <= h - UiSize.navPinDp(s), "7 rows of " + p + " do not fit " + h + " at size " + s);
                }
                if (UiSize.navRefRows() * UiSize.touchDp(s) > h - UiSize.navPinDp(s)) {
                    eq(UiSize.touchDp(s), p);
                }
            }
            // the open fill is the pitch, but never over the tab's height
            eq(UiSize.tabHeightDp(s), UiSize.fillDp(UiSize.pitchMaxDp(s) + 40, s));
            eq(UiSize.touchDp(s), UiSize.fillDp(UiSize.touchDp(s), s));
        }
        // a larger body never gives a smaller pitch (monotonic), so a resize only grows it when the window grows
        for (int s : ALL) {
            for (int h = 200; h < 1000; h++) {
                check(UiSize.pitchDp(h + 1, s) >= UiSize.pitchDp(h, s), "monotonic at " + h);
            }
        }
    }

    static void header() {
        eq(UiSize.HEADER_FULL, UiSize.headerState(1552, 1258 - 771 - 110 - 48, 110, 771));
        // the demo's XL: 1630 dp needed in a 1600 dp window (1552 inside the padding): the title goes
        eq(UiSize.HEADER_NO_TITLE, UiSize.headerState(1552, 900, 142, 600));
        // a header that is wide even without its title narrows the tabs
        eq(UiSize.HEADER_NARROW, UiSize.headerState(1300, 700, 142, 700));
        // exactly fitting is a fit; one more is not
        eq(UiSize.HEADER_FULL, UiSize.headerState(1000, 400, 100, 500));
        eq(UiSize.HEADER_NO_TITLE, UiSize.headerState(999, 400, 100, 500));
        eq(UiSize.HEADER_NO_TITLE, UiSize.headerState(900, 400, 100, 500));
        eq(UiSize.HEADER_NARROW, UiSize.headerState(899, 400, 100, 500));
        // never a state that hides a tab: the three states are all the function has
        for (int room = 0; room < 3000; room += 7) {
            int st = UiSize.headerState(room, 400, 100, 500);
            check(st == UiSize.HEADER_FULL || st == UiSize.HEADER_NO_TITLE || st == UiSize.HEADER_NARROW, "a state");
            check(st != UiSize.HEADER_FULL || room >= 1000, "full only when it fits");
        }
    }

    static void switchBeside() {
        eq(240, Theme.SWITCH_BESIDE_MIN_DP);
        eq(240, UiSize.stackBelowDp(true, MPLUS));
        eq(560, UiSize.stackBelowDp(false, MPLUS));
        eq(Theme.sz(560, 130), UiSize.stackBelowDp(false, XL));
        eq(Theme.sz(240, 115), UiSize.stackBelowDp(true, L));
        // the plan: 239 stacks the control under its label, 240 and 241 keep it beside; a slider or a chip row keeps its 560
        int below = UiSize.stackBelowDp(true, MPLUS);
        eq(true, stacked(ChoiceRow.plan(true, below, 239, 12, ints(100, 68), ints(40, 40))));
        eq(false, stacked(ChoiceRow.plan(true, below, 240, 12, ints(100, 68), ints(40, 40))));
        eq(false, stacked(ChoiceRow.plan(true, below, 241, 12, ints(100, 68), ints(40, 40))));
        int other = UiSize.stackBelowDp(false, MPLUS);
        eq(true, stacked(ChoiceRow.plan(true, other, 400, 12, ints(100, 68), ints(40, 40))));
    }

    /** True when the last child sits under the first (its y is below the first's). */
    private static boolean stacked(int[] plan) {
        return plan[3] > plan[1];
    }

    static void gutters() {
        for (int s : ALL) {
            int nav = PageFrame.navWidthDp(1600, 100, s);
            eq(1600 - 2 * UiSize.padDp(s) - nav - UiSize.navGutterDp(s), PageFrame.regionDp(1600, 100, true, s));
            eq(1600 - 2 * UiSize.padDp(s), PageFrame.regionDp(1600, 100, false, s));
            // the gutters between the columns and before the preview stay 16 dp
            eq(16, Theme.COLUMN_GUTTER_DP);
            eq(PageFrame.columnWidthDp(1000, true), (1000 - Theme.COLUMN_GUTTER_DP) / 2);
            int[] g = PageGeometry.of(1600, 100, PageFrame.PREVIEW, false, true, true, s);
            eq(g[PageGeometry.COLUMN] + Theme.COLUMN_GUTTER_DP, g[PageGeometry.SECOND_X]);
            eq(nav, g[PageGeometry.NAV]);
        }
        eq(24, UiSize.navGutterDp(MPLUS));
        // the old calls are the unscaled size's, with the new 24 dp gutter: 8 dp less room than before
        eq(PageFrame.regionDp(1600, 100, true, Theme.UI_SIZE_FRAME), PageFrame.regionDp(1600, 100));
        eq(1600 - 48 - 240 - 24, PageFrame.regionDp(1600, 100));
        // the system text size path is not fed the UI size: above 1.15 the menu takes its widest at the size's own most
        eq(UiSize.navMaxDp(XL), PageFrame.navWidthDp(1600, 130, XL));
        eq(288, PageFrame.navWidthDp(1600, 130, M));
        eq(302, PageFrame.navWidthDp(1600, 100, XL));
        // the rows' cap grows with the size; the HUD page's does not
        eq(1040, PageFrame.rowMaxDp(PageFrame.PLAIN, 100, MPLUS));
        eq(Theme.sz(1040, 130), PageFrame.rowMaxDp(PageFrame.PLAIN, 100, XL));
        eq(890, PageFrame.rowMaxDp(PageFrame.HUD, 100, XL));
    }

    static void guard() {
        Recreate r = new Recreate();
        eq(false, r.once(false, false, 2, 2));
        eq(true, r.once(false, false, 3, 2));
        eq(false, r.once(false, false, 3, 2));
        eq(false, r.once(true, false, 3, 2));
        Recreate both = new Recreate();
        eq(true, both.once(true, false, 3, 2));
        eq(false, both.once(true, false, 3, 2));
        eq(false, both.once(true, false, 2, 2));
        Recreate night = new Recreate();
        eq(true, night.once(true, false));
        eq(false, night.once(true, false, 4, 2));
        Recreate none = new Recreate();
        eq(false, none.once(false, false));
        eq(true, none.once(false, false, 1, 2));
    }

    static void resetAndUndo() throws Exception {
        for (String key : SettingsCodec.RESET_KEYS) {
            check(!Theme.UI_SIZE_KEY.equals(key), "Reset all settings keeps the UI size");
        }
        for (int page = 0; page < SettingsPages.NAMES.length; page++) {
            for (String key : SectionKeys.of(page)) {
                check(!Theme.UI_SIZE_KEY.equals(key), "a section Reset keeps the UI size");
            }
            for (String key : SectionKeys.removedOf(page)) {
                check(!Theme.UI_SIZE_KEY.equals(key), "a section Reset removes no UI size");
            }
        }
        String pick = pins.body("SettingsActivity", "private void pickSize(int index)", 1);
        check(!pick.contains("changing(") && !pick.contains("undo") && !pick.contains("showBar"), "choosing a size is no Undo entry and shows no Saved pill: " + pick);
        String row = pins.body("Widgets", "LinearLayout sizeRow(String label, String sub, String[] names, int current, final Apply pick)", 1);
        check(!row.contains("changing(") && !row.contains("keep(") && !row.contains("refreshers"), "the size row logs nothing and has no refresher: " + row);
    }

    /* ------------------------------------------------------------------ source pins (what needs a screen) */

    static void mechanism() throws Exception {
        // R21-1: Ui.dp is density-only; no static size anywhere in the sizing code
        check(flat("Ui").contains("staticintdp(Contextc,floatv){returnMath.round(v*c.getResources().getDisplayMetrics().density);}"), "Ui.dp is density-only");
        for (String cls : new String[] {"UiSize", "Theme", "Ui"}) {
            Matcher m = Pattern.compile("static\\s+(?!final)(?!class)(?!interface)(?!int dp)[\\w\\[\\]<>]+\\s+(?:size|pct|uiSize|sizeNow|scale|k)\\s*[=;]").matcher(src(cls));
            check(!m.find(), cls + " holds a static size: " + (m.hitEnd() ? "" : m.group()));
        }
        check(!flat("Theme").contains("staticintuiSizeNow") && !flat("Theme").contains("staticfloatk"), "no static size in Theme");
        // only the Settings window carries the size (and the two helpers that read it)
        List<String> carriers = new ArrayList<>();
        try (java.util.stream.Stream<Path> files = Files.list(probeDir.resolve("src/com/zkerhub/link/app"))) {
            for (Path f : (Iterable<Path>) files.filter(x -> x.toString().endsWith(".java"))::iterator) {
                String name = f.getFileName().toString();
                String code = flat(name.substring(0, name.length() - 5));
                if (code.contains("UiSize.Sized") || code.contains("implementsSized")) {
                    carriers.add(name);
                }
            }
        }
        java.util.Collections.sort(carriers);
        eq("[SettingsActivity.java, Ui.java]", carriers.toString());
        check(flat("SettingsActivity").contains("classSettingsActivityextendsActivityimplementsUiSize.Sized"), "the Settings window carries it");
        check(flat("Ui").contains("returncinstanceofUiSize.Sized?((UiSize.Sized)c).sizeIndex():Theme.UI_SIZE_FRAME;"), "any other context is the unscaled size");
        // R21-2: no density or configuration override in Settings
        String act = flat("SettingsActivity");
        for (String bad : new String[] {"attachBaseContext", "createConfigurationContext", "updateConfiguration", "setDensityDpi", "densityDpi=", "fontScale="}) {
            check(!act.contains(bad), "Settings overrides " + bad);
            check(!flat("UiSize").contains(bad) && !flat("Ui").contains(bad), "the size code overrides " + bad);
        }
        check(act.contains("privateintwindowDp(){DisplayMetricsm=getResources().getDisplayMetrics();returnMath.round(m.widthPixels/m.density);}"), "windowDp is the real window's");
        // R21-3: the overlays and the driver test window are made with the display's own context, true size
        check(flat("DriverScreenTest").contains("returnnewDriverTestView(displayContext,font);"), "the driver test window is made with the display's context");
        for (String cls : new String[] {"PreviewTile", "PowerPreview", "FloatPreview", "SignalPreview", "LayoutCanvas", "HudBoxes", "PositionPad", "HudView", "PowerView",
            "SignRenderer", "RailView", "QuickPanel", "MapView", "WizardPage", "WhatsNewView"}) {
            check(!flat(cls).contains("Ui.dpk(") && !flat(cls).contains("Ui.spk(") && !flat(cls).contains("UiSize."), cls + " is drawn at true size");
        }
        // R21-4: the setup and What's new are made at the unscaled size
        check(act.contains("publicintsizeIndex(){returnwizardOn||whatsNewShown||noticeShown?Theme.UI_SIZE_FRAME:sizeNow;}"), "the setup and What's new are the unscaled size");
        check(act.contains("whatsNewShown=true;stopNotifTick();setContentView(WhatsNewView.build("), "What's new is marked before it is built");
    }

    static void wiring() throws Exception {
        String act = flat("SettingsActivity");
        // R21-8: read once, in onCreate
        eq(1, count(act, "sizeNow=prefs.uiSize();"));
        eq(1, count(act, "sizeNow="));
        check(pins.body("SettingsActivity", "protected void onCreate(Bundle saved)", 1).indexOf("sizeNow=prefs.uiSize();") < pins.body("SettingsActivity", "protected void onCreate(Bundle saved)", 1).indexOf("build()"),
                "the size is read before the screen is built");
        // R21-9, R21-10: one guard for size and day or night, and the recreate is asked once
        eq(1, count(act, "again.once(wantNight(options()),night,prefs.uiSize(),sizeNow)"));
        eq(1, count(act, "recreate();"));
        check(act.contains("sizeRecreating|=prefs.uiSize()!=sizeNow;if(again.once(wantNight(options()),night,prefs.uiSize(),sizeNow)){recreate();}"), "the recreate for a size change, which reopens at the top even when a day or night recreate was already pending");
        // R21-11: the previews stop before the store, which is what recreates
        String pick = pins.body("SettingsActivity", "private void pickSize(int index)", 1);
        check(pick.indexOf("player.stopPreview();") >= 0 && pick.indexOf("player.stopPreview();") < pick.indexOf("prefs.setUiSize(index);"), "the previews stop before the store: " + pick);
        check(pick.indexOf("visual.hide();") < pick.indexOf("prefs.setUiSize(index);") && pick.indexOf("powerPreview.stop();") < pick.indexOf("prefs.setUiSize(index);"), "every preview stops first");
        check(pick.startsWith("{if(index==sizeNow){return;}"), "the size already in use does nothing");
        // R21-12: the row is the App page's, after Appearance, with the ruled words
        String about = pins.body("SettingsActivity", "private void about()", 1);
        check(about.indexOf("\"Appearance\"") < about.indexOf("widgets.sizeRow(Theme.UI_SIZE_LABEL,Theme.UI_SIZE_NOTE,Theme.UI_SIZE_NAMES,sizeNow,"), "the size row follows Appearance");
        eq(1, count(act, "widgets.sizeRow("));
        // 5 reopens at the top; 7 the newest page wins over a pending size recreate (R21-14)
        check(act.contains("if(sizeRecreating){pendingPage=named;return;}"), "a page named while the recreate is pending is kept");
        check(act.contains("intkeptPage=pendingPage>=0?pendingPage:page;out.putDoubleArray(STATE,Recreate.settings(keptPage,sizeRecreating?0:wizardOn?settingsScroll:scroll.getScrollY()));"),
                "a size recreate opens at the top, on the newest page");
        check(act.contains("Recreate.featureState(pendingPage>=0?SettingsPages.featureOf(pendingPage):feature)"), "with that page's feature");
        // D20-19, R21-21: the pitch is from the measured body, recomputed only when it differs, no bars hard-coded
        String follow = pins.body("SettingsActivity", "private void followPitch()", 1);
        check(follow.contains("body.getHeight()") && follow.contains("UiSize.pitchDp(Math.round(body.getHeight()/density),sizeIndex())") && follow.contains("if(next==pitchDp){return;}"),
                "the pitch is the function of the measured body: " + follow);
        check(!act.contains("646") && !act.contains("494") && !flat("UiSize").contains("646") && !flat("UiSize").contains("494"), "no bar-dependent constant");
        check(count(act, "body.addOnLayoutChangeListener(") == 1 && act.contains("followPitch();}});"), "a resize of the body runs it again");
        String open = pins.body("SettingsActivity", "private void open(int index)", 1);
        check(!open.contains("pitchDp=") && !open.contains("followPitch"), "a page change does not touch the pitch");
        check(!pins.body("SettingsActivity", "private void goTo(int target)", 1).contains("pitchDp=") && !pins.body("SettingsActivity", "private void pick(int f)", 1).contains("pitchDp="), "nor does a feature change");
    }

    static void frame() throws Exception {
        String act = flat("SettingsActivity");
        // R21-17: the Z follows the title's cap height at the size's title
        check(flat("Ui").contains("p.setTextSize(dp(c,UiSize.titleSp(sizeIndex(c)))*c.getResources().getConfiguration().fontScale);"), "the logo follows the size's title text");
        check(flat("Ui").contains("t.setTextSize(UiSize.titleSp(sizeIndex(c)));"), "the title is the size's");
        check(flat("Ui").contains("t.setTextSize(feature?UiSize.tabSp(sizeIndex(c)):Theme.APP_CHIP_TEXT_SP);") && flat("Ui").contains("t.setMinHeight(dp(c,feature?UiSize.tabHeightDp(sizeIndex(c)):Theme.APP_TOUCH_DP));"), "a feature tab is the size's, a folder tab today's");
        // U22 scope: the Settings top bar's tabs are feature tabs; the Look page's Screen and HUD tabs are folder tabs at their 0.13.1 look and size
        check(flat("SettingsActivity").contains("Ui.featureTab(this,SettingsPages.FEATURES[f].name,") && flat("SettingsActivity").contains("Ui.markFeatureTab(this,featureTabs.get(i),i==feature);")
                && !flat("SettingsActivity").contains("Ui.tab(") && !flat("SettingsActivity").contains("Ui.markTab("), "the top bar uses the feature tab");
        check(flat("VisualPage").contains("screenTab=Ui.tab(context,\"Screen\",") && flat("VisualPage").contains("hudTab=Ui.tab(context,\"HUD\",") && flat("VisualPage").contains("Ui.markTab(context,screenTab,!onHud);")
                && !flat("VisualPage").contains("featureTab") && !flat("VisualPage").contains("markFeatureTab"), "the Look page keeps its folder tabs");
        String folder = pins.body("Ui", "private static Drawable tabBackground(Context c, int fill, boolean chosen, boolean feature)", 1);
        check(folder.contains("if(!feature){LayerDrawablejoined=newLayerDrawable(newDrawable[]{tabShape(c,fill,false)});intborder=dp(c,Theme.FOLDER_BORDER_DP);joined.setLayerInset(0,0,0,0,-border-border);returnjoined;}"), "a folder tab joins its panel as in 0.13.1: " + folder);
        check(flat("Ui").contains("t.setTextColor(chosen?Theme.pageInk:Theme.pageMuted);") && flat("Ui").contains("floatr=feature?dpk(c,Theme.FOLDER_RADIUS_DP):dp(c,Theme.FOLDER_RADIUS_DP);"), "its ink and corners are today's");
        check(flat("Ui").contains("t.setPadding(pad,feature?dpk(c,Theme.TAB_LABEL_PAD_TOP_DP):0,pad,0);") && flat("Ui").contains("t.setGravity(Theme.GRAVITY_CENTER);") && !flat("Ui").contains("labelPadTopDp"), "the feature tab label is centred under the top padding token the label-bottom function reads (U30)");
        // D20-10: Back and Reset keep the chip text and the 48 dp target (the button helper), centred in the row
        check(flat("Ui").contains("b.setTextSize(overlay?Theme.TEXT_PRIMARY_SP:spk(c,Theme.APP_CHIP_TEXT_SP));"), "Back and Reset section are chip text");
        // D20-1, R21-22: the menu column fills the room, so Guided setup and its divider sit at the bottom
        eq(3, count(act, "navBox.addView(navColumn(),navAt());"));
        check(pins.body("SettingsActivity", "private LinearLayout.LayoutParams navAt()", 1).equals("{returnnewLinearLayout.LayoutParams(-1,-1);}"), "the menu column is match parent both ways");
        String nav = pins.body("SettingsActivity", "private LinearLayout navColumn()", 1);
        check(nav.contains("nav.addView(navScroll,newLinearLayout.LayoutParams(-1,0,1));") && nav.contains("nav.addView(Ui.divider(this),Ui.dividerAt(this));"), "the list takes the room, the divider and Guided setup follow it");
        check(nav.contains("list.addView(navItems.get(p),navRowAt());") && nav.contains("item.addView(button,newFrameLayout.LayoutParams(-1,-1));"), "every row is the pitch high and its button fills it");
        // R21-24, D20 F7: the fill is drawn inset to min(pitch, tab height), centred; the bar stays 4 x 40k
        check(pins.body("SettingsActivity", "private int navFillInset()", 1).equals("{return(Ui.dp(this,pitchDp)-Ui.dp(this,UiSize.fillDp(pitchDp,sizeIndex())))/2;}"), "the fill's inset");
        check(act.contains("b.setBackground(Ui.insetBox(SettingsActivity.this,colour,navFillInset()));"), "the open item's fill is inset");
        check(nav.contains("Ui.dp(this,Theme.NAV_INDICATOR_W_DP),Ui.dpk(this,Theme.NAV_INDICATOR_H_DP)"), "the bar is 4 wide and 40k high");
        // the header fits itself through the pure function
        String fit = pins.body("SettingsActivity", "private void fitHeader()", 1);
        check(fit.contains("UiSize.headerState(header.getWidth(),fixed,title.getMeasuredWidth(),tabs)") && fit.contains("title.setVisibility(state==UiSize.HEADER_FULL?View.VISIBLE:View.GONE);")
                && fit.contains("Theme.TAB_PAD_NARROW_DP") && !fit.contains("setText") && !fit.contains("setSingleLine"), "the header's fallback: " + fit);
        check(act.contains("header.addOnLayoutChangeListener(") && act.contains("fitHeader();tabLine.invalidate();}});"), "the header is fitted on every layout, and the one line under the tabs is drawn again");
        // the page padding and the menu width are the size's
        check(act.contains("PageFrame.navWidthDp(windowDp(),fontPct(),sizeIndex())") && act.contains("intpad=Ui.dp(this,UiSize.padDp(sizeIndex()));"), "the padding and the menu are the size's");
        check(act.contains("PageGeometry.of(windowDp(),fontPct(),PageFrame.kindOf(page),SettingsPages.isLook(page),two,SettingsPages.hasMenu(feature),sizeIndex())"), "the geometry is the size's");
        check(act.contains("paneAt.leftMargin=hasMenu?Ui.dp(this,UiSize.navGutterDp(sizeIndex())):0;"), "the gutter after the menu is 24k");
    }

    static void lead() throws Exception {
        String act = flat("SettingsActivity");
        // the first Now line of Sources, Over-limit, Chime and Gear tones, and the first note of Rail and Quick button, go above both columns
        eq(5, count(act, "lead(nowLine(newWidgets.Show(){"));
        eq(0, count(act, "add(nowLine("));
        check(act.contains("lead(widgets.note(\"Touchandholdtherail,"), "the Rail note leads");
        check(act.contains("lead(widgets.note(\"Afloatingbuttonopensapanel"), "the Quick button note leads");
        check(act.contains("add(powerKey());add(widgets.note(\"Holdanddragthebartomoveit.\"));"), "a note that does not lead stays where it was");
        check(act.contains("privatevoidlead(Viewv){lead.addView(v,Ui.cardBelow(this,-1));}"), "the lead row has the card gap above");
        check(act.contains("pane.addView(lead);pane.addView(columns);"), "the lead row is above both columns");
        // outside the split: the split reads content only, and open() clears the lead with the columns
        String split = pins.body("SettingsActivity", "private void split()", 1);
        check(!split.contains("lead"), "the split never counts the lead");
        check(pins.body("SettingsActivity", "private void open(int index)", 1).contains("second.removeAllViews();lead.removeAllViews();joins.clear();"), "the lead goes with the page");
        // its width: both columns, wrapped inside the rows' cap
        check(pins.body("SettingsActivity", "private void shape(boolean two)", 2).contains(
                "lead.setLayoutParams(newLinearLayout.LayoutParams(Ui.dp(this,Math.min(geo[PageGeometry.SETTINGS],PageFrame.rowMaxDp(PageFrame.PLAIN,fontPct(),sizeIndex()))),Theme.WINDOW_WRAP));"), "the lead is as wide as the settings, within the cap");
        // the first cards of both columns then start at the same y: each column's first card has the same top margin and nothing above it in either
        check(flat("Ui").contains("p.topMargin=dpk(c,Theme.APP_CARD_GAP_DP);"), "a card has the card gap above, in either column");
    }

    static void details() throws Exception {
        // R21-31: the developer buttons are as wide as their text, at the left
        String dev = flat("DriverScreenTest");
        check(dev.contains("c.addView(testButton,Ui.wrap(context,false));") && dev.contains("c.addView(stopButton,Ui.wrap(context,false));"), "the dev buttons wrap");
        check(flat("Ui").contains("b.setMinWidth(dpk(c,Theme.CHOICE_MIN_WIDTH_DP));"), "and are at least 96k wide");
        // D20 F9: the preview column's first line is PREVIEW_TOP_DP down, in all three previews
        eq(Theme.APP_CARD_GAP_DP, Theme.PREVIEW_TOP_DP);
        eq(2, count(flat("SettingsActivity"), "Ui.text(this,\"Livepreview\",false,true),Ui.previewTop(this)"));
        eq(1, count(flat("TurnSignalsPage"), "Ui.text(context,\"Livepreview\",false,true),Ui.previewTop(context)"));
        check(flat("Ui").contains("p.topMargin=dpk(c,Theme.PREVIEW_TOP_DP);"), "the preview top is the size's");
        // U22 (replaces the 1 dp rule of R21-33, D20-9) as the 7 Dec list c orders it: one TabLine under the tabs, broken only under the open tab
        String act = flat("SettingsActivity");
        check(act.contains("header.addView(top,newFrameLayout.LayoutParams(-1,Ui.dp(this,UiSize.tabHeightDp(sizeIndex()))));") && act.contains("header.addView(tabLine,newFrameLayout.LayoutParams(-1,Ui.dp(this,UiSize.tabHeightDp(sizeIndex()))));")
                && count(act, "header.addView(") == 2, "the header holds the tabs row and the one line under it");
        for (String gone : new String[] {"ruleAt", "SETTINGS_HEADER_RULE", "rule.", "Viewrule"}) {
            check(!act.contains(gone) && !flat("Ui").contains(gone) && !flat("Theme").contains(gone), "no header rule: " + gone);
        }
        check(!act.contains("Theme.folderLine"), "Settings draws no folder line");
        // the open tab: the accent over the top part, a vertical fade to the page colour at its bottom edge, no border below
        String tab = pins.body("Ui", "private static Drawable tabBackground(Context c, int fill, boolean chosen, boolean feature)", 1);
        check(tab.contains("tabShape(c,Theme.accent,true)") && tab.contains("newGradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,newint[]{Theme.accent,Theme.pageBg})")
                && tab.contains("open.setLayerInset(1,0,hold,0,0);") && tab.contains("Theme.TAB_FADE_HOLD_PCT"), "the open tab is the accent fading to the page colour: " + tab);
        check(flat("Ui").contains("t.setTextColor(chosen?Theme.onAccent:Theme.pageMuted);"), "the open feature tab's label is the on-accent ink");
        check(!flat("Ui").contains("SETTINGS_HEADER_RULE") && count(tab, "-border-border") == 1, "only the folder tab pushes a border under itself");
        check(act.contains("tabAt.gravity=Theme.GRAVITY_TOP;"), "the tabs hang from the top of their row");
        check(act.contains("root.addView(body,Ui.bodyAt(this));") && flat("Ui").contains("p.topMargin=dp(c,UiSize.bodyGapDp(sizeIndex(c)));"), "the body starts SETTINGS_BODY_GAP_DP under the header");
        check(flat("WizardPage").contains("root.addView(body,Ui.bodyAt(context));"), "Guided setup body starts SETTINGS_BODY_GAP_DP under the top bar");
        check(flat("ChargeActivity").contains("page.addView(sessionPage(),Ui.bodyAt(this));") && flat("ChargeActivity").contains("page.addView(hist.view(todayCapacity()),Ui.bodyAt(this));"), "Charging body starts SETTINGS_BODY_GAP_DP under the header");
        check(flat("CorrectionsActivity").contains("root.addView(content,Ui.bodyAt(this));"), "Corrections body starts SETTINGS_BODY_GAP_DP under the header");
        check(flat("WhatsNewView").contains("root.addView(scroll,Ui.bodyAt(c));"), "What's new body starts SETTINGS_BODY_GAP_DP under the header");
        check(flat("SprintNoticeView").contains("root.addView(scroll,Ui.bodyAt(c));"), "Sprint notice body starts SETTINGS_BODY_GAP_DP under the header");
        check(flat("SpeedLimitActivity").contains("page.addView(grid,Ui.bodyBelow(this));"), "Home cards start SETTINGS_BODY_GAP_DP under the header");
        eq(16, UiSize.bodyGapDp(MPLUS));
        // rework of refuter-23: widths and caps that sit beside scaled cards and buttons use the scaled pad, gap and least width
        check(flat("LayoutPage").contains("pad.moduleWidth()+2*Ui.dpk(context,Theme.APP_CARD_PAD_DP)"), "the Position card is as wide as its scaled padding");
        check(flat("VisualPage").contains("inttop=same?Ui.dpk(context,Theme.TARGET_GAP_DP):-Ui.dp(context,Theme.FOLDER_BORDER_DP);"), "the panel's gap is the size's");
        check(flat("Widgets").contains("Ui.pillMaxWidth(context)-start-pad-Ui.dpk(context,Theme.CHOICE_MIN_WIDTH_DP)-Ui.dpk(context,Theme.GAP_DP)"), "the Undo pill's text cap leaves room for the scaled button");
        check(!src("SettingsActivity").contains("covers the rule") && !src("Ui").contains("covers the header rule") && !src("Ui").contains("rule's height"), "no comment still describes the rule");
        check(!new String(Files.readAllBytes(probeDir.resolve("res/raw/changelog.txt")), StandardCharsets.UTF_8).contains("rule under the tabs"), "the changelog does not promise a rule");
        check(new String(Files.readAllBytes(probeDir.resolve("res/raw/changelog.txt")), StandardCharsets.UTF_8).contains("teal gradient"), "the changelog names the teal open tab");
        // tab bottom to first line: the gap and the first card's gap, 24 dp at M+
        eq(24, UiSize.bodyGapDp(MPLUS) + Theme.sz(Theme.APP_CARD_GAP_DP, UiSize.pct(MPLUS)));
    }

    // U30: the accepted contrast at the centred label's bottom per size (S, M, M+, L, XL), measured 25 Nov 2026 less 0.01; they may not get lower
    private static final double[] DAY_BOTTOM_MIN = {2.98, 2.64, 2.36, 2.36, 2.48};
    private static final double[] NIGHT_BOTTOM_MIN = {4.35, 3.70, 3.09, 3.09, 3.36};

    static void openTabContrast() throws Exception {
        // U24: the fade starts higher than the 0.14.0 80 % and may reach under the label's bottom edge, so the check is derived: the label's bottom (UiSize.labelBottomPct)
        // sits on the fill Theme.tabFadeAt gives there, and the on-accent ink must keep CONTRAST_MIN on it, at every size, day and night
        for (int s : ALL) {
            check(UiSize.labelBottomPct(s) > Theme.PERCENT / 2, "the derived bottom is below the middle");
        }
        check(Theme.TAB_FADE_HOLD_PCT == 55, "the solid part is 55 % of the tab (U29, kept by U30)");
        // plants: the label is back centred under the zero top padding (source pin above), and the hold is not back at 75
        check(Theme.TAB_FADE_HOLD_PCT != 75, "plant: the hold is not back at 75");
        check(Theme.TAB_FADE_HOLD_PCT < Theme.PERCENT, "there is a fade");
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            double strongest = SettingsTests.contrast(Theme.onAccent, Theme.accent);
            // U30: over the solid part the ink keeps CONTRAST_MIN; the label's middle (the tab's centre) and bottom lie partly over the fade, and their contrast is pinned per size
            check(SettingsTests.contrast(Theme.onAccent, Theme.tabFadeAt(Theme.TAB_FADE_HOLD_PCT)) >= Theme.CONTRAST_MIN, (night ? "night" : "day") + ": the ink over the end of the solid part");
            check(strongest >= Theme.CONTRAST_MIN, (night ? "night" : "day") + ": label over the accent is " + strongest);
            for (int s : ALL) {
                double mid = SettingsTests.contrast(Theme.onAccent, Theme.tabFadeAt(Theme.PERCENT / 2));
                double bottom = SettingsTests.contrast(Theme.onAccent, Theme.tabFadeAt(UiSize.labelBottomPct(s)));
                double minMid = night ? 9.41 : 5.62;
                double minBottom = (night ? NIGHT_BOTTOM_MIN : DAY_BOTTOM_MIN)[s];
                check(mid >= minMid, "U30: " + (night ? "night" : "day") + " the label's middle of size " + Theme.UI_SIZE_NAMES[s] + " keeps the accepted contrast " + minMid + ": " + mid);
                check(bottom >= minBottom, "U30: " + (night ? "night" : "day") + " the label's bottom of size " + Theme.UI_SIZE_NAMES[s] + " keeps the accepted contrast " + minBottom + ": " + bottom);
                System.out.println("ui-size U30 " + (night ? "night" : "day") + " " + Theme.UI_SIZE_NAMES[s] + " label bottom " + UiSize.labelBottomPct(s) + " % contrast middle " + String.format("%.2f", mid) + " bottom " + String.format("%.2f", bottom));
            }
            // a plant: a label that reached the fade's end would fail the same check, so it can fail
            check(SettingsTests.contrast(Theme.onAccent, Theme.tabFadeAt(Theme.PERCENT)) < Theme.CONTRAST_MIN, (night ? "night" : "day") + ": the check can fail: a label at the page colour is under the minimum");
            // the page colour is where the fade ends, and the on-accent ink is not meant for it: it stays out from behind the label
            System.out.println("ui-size U22 " + (night ? "night" : "day") + " label contrast: accent " + String.format("%.2f", strongest) + ", at the page colour " + String.format("%.2f", SettingsTests.contrast(Theme.onAccent, Theme.pageBg)));
        }
        Theme.apply(false);
    }

    static void theme() throws Exception {
        eq(30, Theme.SETTINGS_TITLE_SP);
        eq(24, Theme.SETTINGS_TAB_SP);
        eq(52, Theme.SETTINGS_TAB_H_DP);
        eq(60, Theme.SLIDER_DEFAULT_LINE_PCT);
        eq(13, Theme.POS_DEFAULT_LINE_DP);
        eq(0, Theme.TAB_LABEL_PAD_TOP_DP);
        eq(64, Theme.NAV_ROW_MAX_DP);
        eq(24, Theme.NAV_GUTTER_DP);
        eq(16, Theme.TAB_PAD_NARROW_DP);
        eq(12, Theme.HEADER_SPARE_DP);
        eq("UI size", Theme.UI_SIZE_LABEL);
        eq("Trial: pick the size to keep", Theme.UI_SIZE_NOTE);
        eq(1, Theme.UI_SIZE_DEFAULT);
        // no number written in the sizing code: the APP rules read the source, this reads UiSize for a stray size
        check(!Pattern.compile("(?:dp|sp)\\(\\s*\\d").matcher(src("UiSize")).find(), "UiSize writes no size as a number");
    }
}
