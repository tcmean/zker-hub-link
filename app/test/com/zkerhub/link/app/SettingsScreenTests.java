package com.zkerhub.link.app;

import android.view.MotionEvent;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain-JVM tests for S83 (brief 106): the Settings screens follow the approved mockup. The new pure classes
 * ({@code SettingsPages}, {@code SectionKeys}, {@code SliderGesture}) are reached by name, so a missing one fails the case and not the
 * compile. The Android classes are stubs that throw here, so what needs a screen (the drawing, the touch handling, the scroll
 * position) is checked by reading the source and is listed as not run on a screen in the builder report.
 */
public final class SettingsScreenTests {
    private static final String PKG = "com.zkerhub.link.app.";
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("S83 J1 the pages are in the mockup's order with its names", SettingsScreenTests::pageOrder);
        run("S83 J2 slider maths: a tap maps to a value, snaps to the step, stops at the ends; minus and plus step", SettingsScreenTests::sliderMaths);
        run("S83 J2 every range uses the touch slider and no SeekBar is left", SettingsScreenTests::everyRangeSlides);
        run("S83 J3 a drag gives one Undo entry, a second drag a second", SettingsScreenTests::dragOneUndo);
        run("S83 J4 no tap path rebuilds the page or moves the scroll position", SettingsScreenTests::noScrollJump);
        run("S83 J5 toggles are drawn as switches", SettingsScreenTests::switches);
        run("S83 J6 the mockup's labels and option names are on the pages", SettingsScreenTests::mockupLabels);
        run("S83 J7 Reset section resets only that section's keys", SettingsScreenTests::sectionReset);
        run("S83 layout: three columns, bordered rows, nav icons, the preview column", SettingsScreenTests::layout);
        run("brief 118 a swipe across a slider scrolls the page and a tap needs no move past the touch slop", SettingsScreenTests::sliderTouch);
        run("brief 124 a tap lifts to the value under the press", SettingsScreenTests::tapNoJitter);
        run("brief 124 a tap with jitter under the slop changes nothing until the lift and takes the press point", SettingsScreenTests::tapWithJitter);
        run("brief 124 a tap on the same step makes no entry", SettingsScreenTests::tapOnTheSameStep);
        run("brief 124 a horizontal drag blocks the page once and gives one entry", SettingsScreenTests::horizontalDrag);
        run("brief 124 a vertical swipe the page takes, then cancelled, changes nothing", SettingsScreenTests::verticalSwipeCancelled);
        run("brief 124 a diagonal move is a drag or a scroll by its longer side", SettingsScreenTests::diagonalMoves);
        run("brief 124 a second finger is ignored", SettingsScreenTests::secondFinger);
        run("S111 map: every action constant maps as the table says, a second finger is ignored", SettingsScreenTests::actionMapping);
        run("S111 row 6 a second finger down and up through the mapping leaves the drag alone", SettingsScreenTests::secondFingerThroughMap);
        run("S111 row 8 an UP or CANCEL arriving twice lifts once", SettingsScreenTests::endTwice);
        run("S111 row 5 a diagonal the page takes, then cancelled", SettingsScreenTests::diagonalCancelled);
        run("S111 row 7 a cancel does not jump", SettingsScreenTests::cancelDoesNotJump);
        run("S111 rows 9 and 10 the Undo bar is held through a drag and hides once, one toast time after the lift", SettingsScreenTests::undoBarTiming);
        run("S111 the Undo bar hides one toast time after the last change and Undo stops the timer", SettingsScreenTests::undoBarAfterChange);
        run("S111a row 11 a - or + tap or hold gives one entry and the bar hides one toast time after the release", SettingsScreenTests::stepperUndo);
        run("S111 the Undo bar's owner: every statement that holds, releases, cancels, hides and restores is as written", SettingsScreenTests::undoBarOwner);
        run("S111 the test timer runs the earliest pending fire first", SettingsScreenTests::fakeTimerOrder);
        run("S111 a lift soon after the last move hides the bar one toast time after the lift, with one timer", SettingsScreenTests::liftSoonAfterMove);
        run("S111a a - or + hold and a drag are one entry and Undo restores the value from before the first change", SettingsScreenTests::holdUndoRestoresFirst);
        run("brief 124 a cancel in the middle of a drag keeps the value and ends the touch", SettingsScreenTests::cancelMidDrag);
        run("brief 124 a lift point that differs from the press point", SettingsScreenTests::liftPointDiffers);
        run("brief 124 the Undo window stays open while a drag is held and counts down from the lift", SettingsScreenTests::undoHeldDuringDrag);
        run("brief 118 a touch that changes nothing makes no Undo entry; the first change makes it", SettingsScreenTests::noEmptyEntry);
        run("brief 118 the empty track and the switch off-state are 3:1 against their background, day and night", SettingsScreenTests::controlContrast);
        run("brief 118 the Preview label shows the real hold time", SettingsScreenTests::previewLabel);
        run("brief 118 a drag longer than the Undo window keeps its entry", SettingsScreenTests::undoWindow);
        run("brief 118 a label wraps at a space and never inside a word", SettingsScreenTests::noHyphens);
        run("brief 118 the sound grid plays the new chime from the start", SettingsScreenTests::gridRestarts);
        run("S113 the Undo pill: Theme values, a floating wrap-width pill capped at half the screen", SettingsScreenTests::undoPill);
        run("S113 the composited pill keeps 4.5:1 for its text and 3:1 for the Undo button, day and night", SettingsScreenTests::undoPillContrast);
        run("S114 the look rows sit in the folder panel and the tabs on its top edge, all from Theme", SettingsScreenTests::folderTabs);
        run("S114 the tab labels are 4.5:1 and the folder border 3:1, day and night", SettingsScreenTests::folderContrast);
        run("brief 153 every arrow of the nudge bar has one fixed size, and the side menu sits at the top", SettingsScreenTests::padAndMenu);
        run("brief 160 the drive starts when the screen comes to the front, Park is gone, Exit closes everything in order", SettingsScreenTests::startAndExit);
        run("S124 step 1 idea 2: the 4 dp scale, the touch sizes and the radii are in Theme and the old gaps and radii use them", SettingsScreenTests::spacingScale);
        run("S124 step 1 idea 13: a 1 dp control edge on every button and chip, 3:1 on the surface and the page, day and night", SettingsScreenTests::controlEdge);
        run("S124 step 1 idea 13 (S89b): the Anim crossfade over THEME_FADE_MS and the rail opacity change that uses it", SettingsScreenTests::themeCrossfade);
        run("S124 step 1 idea 13: railSignFace dims the rail sign at night, a picked face and the HUD are left alone", SettingsScreenTests::railSignFace);
        run("S146 step 2 frame: the menu is 15 % of the window between 232 and 288 dp and 288 above text 1.15; the preview is 24 % between 320 and 440", SettingsScreenTests::frameWidths);
        run("S146 step 2 frame: the row caps grow with the text except on the HUD pages, and the settings width follows the preview", SettingsScreenTests::frameRowCaps);
        run("S122b step 2 columns: one when the rows fit, two split once between groups, a group never parted, the same input the same split", SettingsScreenTests::frameColumns);
        run("S124b 17 step 2: the columns are decided once when a page opens, from the laid-out heights, and never again", SettingsScreenTests::frameDecidedOnce);
        run("S124b 1 step 2: the open page is stored by name, an unknown or missing name opens Sources, a recreate keeps its own", SettingsScreenTests::frameOpenPage);
        run("S124b 24 step 2: a switch and the rows that depend on it are joined, and the pages with a preview are the look, overlay and HUD", SettingsScreenTests::frameGroupsAndPreview);
        run("S124b 24 step 2: the groups the page recorded reach the split, and the stored open page is not a drive setting (S124b ruling)", SettingsScreenTests::frameJoinsAndDrive);
        run("S124c rows 21-22: the look fields are on one page each, Reset puts back only that page's fields, the switch and tabs are on all three", SettingsScreenTests::lookFields);
        run("S121, S124b 20: a card of sliders shares five columns, the track keeps its least width, a narrow row stacks its control", SettingsScreenTests::sliderGrid);
        run("F1a F-C1..F-C8, F-C12, F-C14: a row's whole layout is one pure plan of the measured width; side by side the label block and control are centred, stacked they are top-aligned",
                SettingsScreenTests::rowPlan);
        run("F1a F-C3, F-C9, F-C11, F-C12, F-C14: measure plans once from its own width, layout only applies it, every card fills its column, the panel's padding counts",
                SettingsScreenTests::rowWidthPins);
        run("F1b: the width -1 chain (row line, add(), join(), the Guided setup row), a plan on every measure, the panel's argument, the About card's note, the last child's own line, no layout on a missing column, stacked slider rows",
                SettingsScreenTests::rowFixPins);
        run("S146 step 2 nav: the open item has a raised fill, bold ink and an accent bar; the ink is 4.5:1 on both fills, day and night", SettingsScreenTests::frameNav);
        run("S146 step 2 nav (b06): the menu item is painted with the exact ink, fill, bar and weight for open and closed, day and night", SettingsScreenTests::frameNavPaint);
        run("S122b step 2 settle (b06): the split fits the page's own height, never cuts a group, on random lists", SettingsScreenTests::frameSettle);
        run("D26 fault 1: a row showing or hiding splits the page in the same call, never drawing one column in between", SettingsScreenTests::resplitNoFlash);
        run("S124b 1 step 2 (b06): every page is stored and read back as itself", SettingsScreenTests::frameStoredPage);
        run("S124b step 2 drive (b06): the drive's listener ignores the stored open page and routes the other keys", SettingsScreenTests::frameDriveListener);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " settings screen cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   screen " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL screen " + name + ": " + t);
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

    private static String source(String name) throws Exception {
        return new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + name + ".java")), StandardCharsets.UTF_8);
    }

    /** The source without comments, so a word in prose is not a reference; string literals stay. */
    private static String code(String name) throws Exception {
        // One pass over strings, characters and comments, so a // inside a string stays and a trailing // comment goes
        Matcher m = Pattern.compile("\"(?:\\\\.|[^\"\\\\\n])*\"|'(?:\\\\.|[^'\\\\\n])*'|(?s:/\\*.*?\\*/)|//[^\n]*").matcher(source(name));
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            char first = m.group().charAt(0);
            m.appendReplacement(out, Matcher.quoteReplacement(first == '"' || first == '\'' ? m.group() : ""));
        }
        m.appendTail(out);
        return out.toString();
    }

    /** The source without comments and string literals. */
    private static String bare(String name) throws Exception {
        return code(name).replaceAll("\"(\\\\.|[^\"\\\\])*\"", "\"\"");
    }

    private static Object field(String cls, String name) throws Exception {
        return Class.forName(PKG + cls).getDeclaredField(name).get(null);
    }

    private static Object invoke(Object target, Class<?> cls, String name, Object... args) throws Exception {
        for (Method m : cls.getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterTypes().length == args.length) {
                m.setAccessible(true);
                return m.invoke(target, args);
            }
        }
        throw new AssertionError("no method " + name + "/" + args.length + " in " + cls.getName());
    }

    private static Object statics(String cls, String name, Object... args) throws Exception {
        return invoke(null, Class.forName(PKG + cls), name, args);
    }

    /* ------------------------------------------------------------------ J1 */

    static void pageOrder() throws Exception {
        String[] names = (String[]) field("SettingsPages", "NAMES");
        // The pages by feature (SS1, SS2): Speed limit, Power bar, Turn signals, Gear tones, Display, App; three of them are called HUD
        eq(Arrays.asList("Sources", "Over-limit", "Sign", "Edge", "Chime", "HUD", "Look", "Screen", "HUD", "Turn signals", "HUD", "Layout", "Rail", "Quick button", "About", "Gear tones", "Charging", "Sprint", "Blind spot", "Cameras", "Maps"),
                Arrays.asList(names));
        String page = code("SettingsActivity");
        check(page.contains("SettingsPages.NAMES"), "the nav is built from the one list of names");
        // Pages are found by constant (S124c): each page has its constant, and the builder open() calls for it goes with it
        String[][] pages = {{"Sources", "SOURCES", "sources();"}, {"Over-limit", "OVER", "overLimit();"},
            {"Sign", "SIGN", "visual.build(page)"}, {"Edge", "EDGE", "visual.build(page)"},
            {"Chime", "CHIME", "chime();"}, {"HUD", "SPEED_HUD", "hud.build(page)"}, {"Look", "POWER_LOOK", "powerLook();"}, {"Screen", "POWER_SCREEN", "powerScreen();"},
            {"HUD", "POWER_HUD", "powerHud();"}, {"Turn signals", "TURN", "turn.build()"}, {"HUD", "DISPLAY_HUD", "hud.build(page)"},
            {"Layout", "LAYOUT", "layout.build()"}, {"Rail", "RAIL", "rail();"}, {"Quick button", "QUICK", "quick();"}, {"About", "ABOUT", "about();"},
            {"Gear tones", "GEAR", "gearTones();"}, {"Charging", "CHARGING", "charging();"}, {"Sprint", "SPRINT", "sprint();"}, {"Blind spot", "BLIND_SPOT", "bsm.build()"}, {"Cameras", "CAMERAS", "cam.build("}, {"Maps", "MAPS", "maps.build("}};
        eq(names.length, pages.length);
        String open = page.substring(page.indexOf("private void open(int index)"));
        open = open.substring(0, open.indexOf("visual.showTiles();"));
        for (int i = 0; i < pages.length; i++) {
            String[] p = pages[i];
            eq(names[i], p[0]);
            eq(i, field("SettingsPages", p[1]));
            boolean look = p[2].startsWith("visual.build");
            String head = look ? "SettingsPages.isLook(page))" : "page == SettingsPages." + p[1] + ")";
            int from = open.indexOf(head);
            check(from >= 0, "open() has a branch for " + p[1]);
            int to = open.indexOf("} else if (", from + head.length());
            String branch = open.substring(from, to < 0 ? open.length() : to);
            check(branch.contains(p[2]), "the " + p[1] + " page opens with " + p[2] + " but its branch is: " + branch);
            for (String[] q : pages) {
                check(q[2].equals(p[2]) || !branch.contains(q[2]), "the " + p[1] + " page also builds " + q[2]);
            }
        }
        // The two look pages are the only ones the look test names, and the old names open Sign (S124c, SS2)
        for (int i = 0; i < names.length; i++) {
            eq(i == SettingsPages.SIGN || i == SettingsPages.EDGE, SettingsPages.isLook(i));
        }
        eq(SettingsPages.SIGN, PageFrame.pageNamed("Visual warning"));
        eq(SettingsPages.SIGN, PageFrame.pageNamed("Colours"));
    }

    /* ------------------------------------------------------------------ J2 */

    private static long valueAt(float x, float left, float right, long min, long max, long step) throws Exception {
        return (Long) statics("SliderGesture", "valueAt", x, left, right, min, max, step);
    }

    static void sliderMaths() throws Exception {
        // 0 to 100 in tens, track from x = 100 to x = 500 (400 px, so 40 px a step)
        eq(0L, valueAt(100f, 100f, 500f, 0L, 100L, 10L));
        eq(100L, valueAt(500f, 100f, 500f, 0L, 100L, 10L));
        eq(50L, valueAt(300f, 100f, 500f, 0L, 100L, 10L));
        eq(50L, valueAt(319f, 100f, 500f, 0L, 100L, 10L));
        eq(60L, valueAt(321f, 100f, 500f, 0L, 100L, 10L));
        eq(0L, valueAt(-1000f, 100f, 500f, 0L, 100L, 10L));
        eq(100L, valueAt(9000f, 100f, 500f, 0L, 100L, 10L));
        // A range that does not start at zero and a step that does not divide it: always a value on the grid, never past the end
        eq(200L, valueAt(0f, 0f, 100f, 200L, 2000L, 100L));
        eq(2000L, valueAt(100f, 0f, 100f, 200L, 2000L, 100L));
        eq(1100L, valueAt(50f, 0f, 100f, 200L, 2000L, 100L));
        eq(10L, valueAt(0f, 0f, 90f, 10L, 100L, 5L));
        for (int x = -10; x <= 110; x++) {
            long v = valueAt(x, 0f, 100f, 10L, 100L, 7L);
            check(v >= 10 && v <= 100 && (v - 10) % 7 == 0 || v == 100, "a value on the grid or the end for x=" + x + ": " + v);
        }
        // A track of no width never divides by zero
        eq(5L, valueAt(7f, 3f, 3f, 5L, 50L, 5L));
        // snap, minus and plus
        eq(55L, statics("SliderGesture", "snap", 57L, 10L, 100L, 5L));
        eq(100L, statics("SliderGesture", "snap", 99L, 10L, 100L, 5L));
        eq(10L, statics("SliderGesture", "snap", -4L, 10L, 100L, 5L));
        eq(65L, statics("SliderGesture", "nudge", 60L, 1, 10L, 100L, 5L));
        eq(55L, statics("SliderGesture", "nudge", 60L, -1, 10L, 100L, 5L));
        eq(100L, statics("SliderGesture", "nudge", 100L, 1, 10L, 100L, 5L));
        eq(10L, statics("SliderGesture", "nudge", 10L, -1, 10L, 100L, 5L));
        eq(100L, statics("SliderGesture", "nudge", 97L, 1, 10L, 100L, 5L));
        // The ranges are the settings' own (Settings clamps to the same numbers)
        eq(200L, field("Theme", "CHIME_LENGTH_MIN"));
        eq(2000L, field("Theme", "CHIME_LENGTH_MAX"));
        eq(200L, field("Theme", "CHIME_GAP_MIN"));
        eq(10000L, field("Theme", "CHIME_GAP_MAX"));
        eq(10, field("Theme", "VOLUME_MIN"));
        eq(100, field("Theme", "VOLUME_MAX"));
        eq(1, field("Theme", "RISING_AT_MIN"));
        eq(30, field("Theme", "RISING_AT_MAX"));
        // The thumb and the track follow the S83 sizes
        check((Integer) field("Theme", "SLIDER_TRACK_DP") >= 12, "the track is at least 12 dp");
        check((Integer) field("Theme", "SLIDER_THUMB_DP") >= (Integer) field("Theme", "SLIDER_DEFAULT_H_DP"), "the thumb is at least the default mark's height (U24)");
        check((Integer) field("Theme", "SLIDER_THUMB_DP") >= (Integer) field("Theme", "SLIDER_TRACK_DP"), "the thumb is the wider");
        String slider = bare("Slider");
        check(slider.contains("UiSize.touchDp(Ui.sizeIndex(context))") && slider.contains("getHeight()"), "the whole row height is the touch area");
        check(slider.contains("requestDisallowInterceptTouchEvent(true)"), "a drag is not taken by the scrolling page");
        check(!slider.contains("SeekBar"), "the slider is drawn here, not a SeekBar");
    }

    static void everyRangeSlides() throws Exception {
        String act = code("SettingsActivity");
        for (String key : new String[] {"CHIME_LENGTH", "CHIME_GAP", "VOLUME", "RISING_START", "RISING_MAX", "RISING_AT"}) {
            check(Pattern.compile("(?:slider|spec)\\([^;]*SettingsCodec\\." + key + "\\b").matcher(act).find(), "a slider for " + key);
        }
        check(code("VisualPage").contains("widgets.sliderOf(") || code("VisualPage").contains("widgets.slider("), "edge strength is a slider");
        String hud = code("HudPage");
        check(!hud.contains("SeekBar"), "the HUD page has no SeekBar");
        check(hud.contains("widgets.sliderOf("), "the HUD X, Y and size are sliders");
        for (String f : new String[] {"SettingsActivity", "Widgets", "VisualPage", "HudPage"}) {
            check(!bare(f).contains("SeekBar"), f + " uses a SeekBar");
        }
        // − and + sit at the ends and the value shows next to it
        String widgets = code("Widgets");
        check(widgets.contains("\"−\"") && widgets.contains("\"+\""), "minus and plus at the ends");
    }

    /* ------------------------------------------------------------------ J3 */

    static void dragOneUndo() throws Exception {
        Class<?> cls = Class.forName(PKG + "SliderGesture");
        Object g = cls.getDeclaredConstructor(long.class, long.class, long.class).newInstance(0L, 100L, 10L);
        invoke(g, cls, "setSpan", 0f, 400f);
        eq(0, invoke(g, cls, "entries"));
        invoke(g, cls, "press", 40f, 10f);
        eq(2, invoke(g, cls, "track", 80f, 10f, 8f));
        invoke(g, cls, "reach", 80f);
        invoke(g, cls, "reach", 200f);
        invoke(g, cls, "reach", 399f);
        invoke(g, cls, "end");
        eq(1, invoke(g, cls, "entries"));
        eq(100L, invoke(g, cls, "value"));
        // A tap that moves the value is a drag that does not move: still one entry
        invoke(g, cls, "press", 0f, 10f);
        invoke(g, cls, "reach", 0f);
        invoke(g, cls, "end");
        eq(2, invoke(g, cls, "entries"));
        eq(0L, invoke(g, cls, "value"));
        // Moves before a press (a stray event) open no entry
        invoke(g, cls, "reach", 300f);
        eq(2, invoke(g, cls, "entries"));
        eq(0L, invoke(g, cls, "value"));
        // The view asks the page for the Undo snapshot only when a drag starts, never on a move
        String slider = bare("Slider");
        eq(1, count(slider, ".begin("));
        String widgets = bare("Widgets");
        Matcher m = Pattern.compile("new Slider\\(").matcher(widgets);
        check(m.find(), "Widgets makes the slider");
        String begin = widgets.substring(widgets.indexOf("void begin()"));
        check(begin.substring(0, begin.indexOf('}') + 1).contains("keep("), "begin keeps the Undo snapshot");
        String set = widgets.substring(widgets.indexOf("void set(long"));
        check(!set.substring(0, set.indexOf('}') + 1).contains("changing("), "a move does not make an entry");
    }

    private static int count(String s, String what) {
        int n = 0;
        for (int at = s.indexOf(what); at >= 0; at = s.indexOf(what, at + 1)) {
            n++;
        }
        return n;
    }

    /* ------------------------------------------------------------------ J4 */

    static void noScrollJump() throws Exception {
        String act = bare("SettingsActivity");
        // The stored-change listener updates the page in place; only a day/night change may rebuild it
        String changed = act.substring(act.indexOf("private void onStoredChange()"));
        changed = changed.substring(0, changed.indexOf("\n    }\n"));
        check(!changed.contains("opacity"), "a rail background change does not rebuild the page: " + changed);
        check(changed.contains("SettingsPages.rebuilds("), "the one rule for a rebuild is a pure function");
        int build = changed.indexOf("build()");
        check(build < 0 || changed.lastIndexOf("if (", build) >= 0, "a rebuild is conditional");
        // Everything that builds a page again sits inside the one rebuild branch; the other branch only refreshes the rows
        int branch = changed.indexOf("} else {");
        check(branch > 0, "a stored change has a rebuild branch and a refresh branch");
        String refresh = changed.substring(branch);
        for (String call : new String[] {"open(", "build(", "rebuild(", "applyTheme(", "clear(", "removeAllViews(", "setContentView("}) {
            check(!refresh.contains(call), "a stored change that keeps day or night calls " + call + ": " + refresh);
        }
        // open() is called from build(), the nav buttons, the feature picker (UI step 7) and the page the power bar's Settings button names (onNewIntent, C1a) and refreshAbout (N1c: the one About rebuild path, reached only from the version taps and the developer Off button; merge rc-0126: 6 calls) and nowhere else, so no stored-change path reaches it
        // hud-edge-glow B1: plus the Turn signals link's Runnable, which the HUD and Layout pages call to open the page (a button, not a stored-change path)
        // merge rc-0127: 6 + the Turn signals link's Runnable (B1) = 7; settings-structure: the link goes through goTo (the page is of another feature, so the menu is made again first) and the picker is the top bar's tabs = 6
        eq(6, count(act, "open("));
        check(!changed.contains("open("), "onStoredChange never opens a page");
        // The rule itself: only a change of day or night rebuilds
        eq(Boolean.FALSE, statics("SettingsPages", "rebuilds", false, false));
        eq(Boolean.FALSE, statics("SettingsPages", "rebuilds", true, true));
        eq(Boolean.TRUE, statics("SettingsPages", "rebuilds", true, false));
        eq(Boolean.TRUE, statics("SettingsPages", "rebuilds", false, true));
        for (String f : new String[] {"SettingsActivity", "Widgets", "VisualPage", "HudPage", "Slider", "SwitchView", "ChoiceRow"}) {
            String src = bare(f);
            for (String call : new String[] {"scrollTo(", "fullScroll(", "smoothScrollTo(", "scrollBy(", "requestFocus(", "setScrollY(", "setScrollX(",
                "arrowScroll(", "pageScroll("}) {
                if (f.equals("SettingsActivity") && call.equals("setScrollY(")) {
                    continue;
                }
                check(!src.contains(call), f + " calls " + call);
            }
        }
        // Where the scroll position is put back (a day or night change builds a new page), it is read first and written once
        check(count(act, "setScrollY(") <= 1, "the one place that restores the position");
        // Nothing inside the page takes the focus, so a button that goes away cannot hand it to the first view and scroll to it
        check(act.contains("FOCUS_BLOCK_DESCENDANTS"), "the page's views take no focus");
        // Taps that change a value refresh the rows; none of them builds the screen again
        String widgets = bare("Widgets");
        check(!widgets.contains("build()") && !widgets.contains("setContentView") && !widgets.contains("removeAllViews"),
                "Widgets never rebuilds a page");
        // The preference listener of the activity reaches onStoredChange only
        Matcher l = Pattern.compile("onSharedPreferenceChanged\\([^)]*\\)\\s*\\{([^}]*)\\}").matcher(act);
        check(l.find(), "the listener is in the activity");
        eq("onStoredChange();", l.group(1).trim());
    }

    /* ------------------------------------------------------------------ J5 */

    static void switches() throws Exception {
        String widgets = code("Widgets");
        String toggle = widgets.substring(widgets.indexOf("LinearLayout toggle("), widgets.indexOf("LinearLayout choice("));
        check(toggle.contains("new SwitchView("), "a toggle is a switch");
        check(!toggle.contains("\"On\"") && !toggle.contains("\"Off\""), "a toggle is not an On/Off text button");
        String sw = bare("SwitchView");
        check(sw.contains("extends View") && sw.contains("Theme.stateOk"), "the switch is drawn, green when on");
        check(!bare("SwitchView").contains("android.widget.Switch"), "not the framework switch");
        check(sw.contains("Theme.SWITCH_WIDTH_DP") && sw.contains("Theme.SWITCH_HEIGHT_DP"), "the switch sizes come from Theme");
    }

    /* ------------------------------------------------------------------ J6 */

    private static void has(String file, String... labels) throws Exception {
        String src = code(file);
        for (String l : labels) {
            check(src.contains("\"" + l + "\""), file + " has the label \"" + l + "\"");
        }
    }

    static void mockupLabels() throws Exception {
        // D-A #7: the letters are gone and the names are plain; F2: a plain on or off is a switch (Screen edge, Glow, Border, Blink); the old Rail border and Sign border names went with the chips
        has("VisualPage", "Red ring", "Inverted", "Amber then red", "Larger number", "Larger sign", "Both larger", "All edges",
                "Both sides", "Top & bottom", "Top only", "Bottom only", "Solid band", "HUD warning",
                "Same as screen", "Separate", "Colour", "Motion", "Size", "Where", "Style", "Strength", "Screen edge", "Glow", "Border", "Blink",
                "Start from a look", "Saved looks", "＋ Save current");
        for (String gone : new String[] {"A Sign colour", "B Sign motion", "C Edge: where", "C Edge: style", "C Edge: strength", "C Edge: colour", "D Sign size", "D Sign glow", "E Border", "F Blink", "Rail border"}) {
            check(!code("VisualPage").contains("\"" + gone + "\""), "the old name is gone: " + gone);
        }
        has("SettingsActivity", "GPS fallback", "Switch to GPS after", "Margin mode",
                "Warn above limit +", "Clear after dropping by", "Minimum time over", "Reset section",
                "Sound", "Repeat", "Repeat while over", "Each chime", "Length", "Gap", "Volume",
                "Rising volume", "Start", "Max", "Full at +");
        has("HudPage", "Position presets", "Position", "Size");
        // The sliders and the reset are the position control's (F1, F4: Left / right and Up / down, not Across and Down)
        has("PositionPad", "Left / right", "Up / down", "Reset position");
        // The old wording of the linked-look switch and its tabs is gone
        check(!code("VisualPage").contains("\"Same as the screen\"") && !code("VisualPage").contains("\"Its own\""), "the old HUD wording is gone");
        // The tabs show only when Separate is chosen
        String visual = bare("VisualPage");
        check(visual.contains("tabs.setVisibility("), "the Screen and HUD tabs show only with Separate");
        // Each edge colour button carries a colour dot
        check(visual.contains("Theme.edge[") || visual.contains("dot"), "the edge colour buttons carry a dot");
        // The one-row nudge bar with Reset at its end (S173)
        String hud = code("HudPage");
        check(!hud.contains("bar()") && !hud.contains("pad()") && code("PositionPad").contains("\"Reset position\""), "the HUD position control has Reset position");
    }

    /* ------------------------------------------------------------------ J7 */

    @SuppressWarnings("unchecked")
    private static Set<String> keys(int page) throws Exception {
        String[] k = (String[]) statics("SectionKeys", "of", page);
        return new HashSet<>(Arrays.asList(k));
    }

    static void sectionReset() throws Exception {
        Set<String> all = new HashSet<>();
        int total = 0;
        for (int page = 0; page < SettingsPages.NAMES.length; page++) {
            Set<String> k = keys(page);
            total += k.size();
            all.addAll(k);
        }
        eq(total, all.size());
        // Nothing is shared between two sections, so one Reset cannot touch another page
        check(keys(at("Sources")).contains(SettingsCodec.OSM) && keys(at("Sources")).contains(SettingsCodec.CAR) && keys(at("Sources")).contains(SettingsCodec.HUD_SOURCE)
                && keys(at("Sources")).contains(SettingsCodec.LIMIT_STALE), "Sources");
        eq(new HashSet<>(Arrays.asList(SettingsCodec.OSM, SettingsCodec.CAR, SettingsCodec.HUD_SOURCE, SettingsCodec.LIMIT_STALE, SettingsCodec.SIGN_BADGE, SettingsCodec.GPS_FALLBACK,
                SettingsCodec.CAR_STALE)), keys(at("Sources")));
        eq(new HashSet<>(Arrays.asList(SettingsCodec.MASTER, SettingsCodec.WARN_VISUAL, SettingsCodec.HUD_DOUBLE_BLINK, SettingsCodec.HUD_DBL_SPEED, SettingsCodec.MARGIN_PERCENT, SettingsCodec.MARGIN, SettingsCodec.CLEAR_BY,
                SettingsCodec.MIN_TIME, SettingsCodec.WARN_DEFAULT, SettingsCodec.SNOOZE_LEN)), keys(at("Over-limit")));
        // The look pages share the stored looks, so none of them owns a look key: each owns the look fields it shows (S124b 3, S124c)
        check(!all.contains(SettingsCodec.LOOK_SCREEN) && !all.contains(SettingsCodec.LOOK_HUD) && !all.contains(SettingsCodec.LOOK_SAME), "no section owns a look key");
        // sign-fade and sign-no-limit: the screen's seven rest keys are Sign's, no more
        eq(new HashSet<>(Arrays.asList(SettingsCodec.GLOW_STRENGTH, SettingsCodec.SIGN_OP_SCREEN, SettingsCodec.SL_SCREEN, SettingsCodec.SIGN_NOLIMIT_SCREEN, SettingsCodec.SIGN_FADE_NOT_SCREEN,
                SettingsCodec.SIGN_FADE_NOT_PCT_SCREEN, SettingsCodec.SIGN_FADE_NOT_S_SCREEN, SettingsCodec.SIGN_FADE_SAME_SCREEN, SettingsCodec.SIGN_FADE_SAME_PCT_SCREEN, SettingsCodec.SIGN_FADE_SAME_S_SCREEN, SettingsCodec.SIGN_ROLL)), keys(at("Sign")));
        eq(0, keys(at("Edge")).size());
        lookFields();
        check(keys(at("Chime")).contains(SettingsCodec.CHIME_SOUND) && keys(at("Chime")).contains(SettingsCodec.RISING_AT) && keys(at("Chime")).contains(SettingsCodec.VOLUME),
                "Chime");
        eq(new HashSet<>(Arrays.asList(SettingsCodec.SHOW_AGE, SettingsCodec.SHOW_IN_P, SettingsCodec.OPACITY, SettingsCodec.RAIL_SIZE,
                SettingsCodec.RAIL_EXPANDED, SettingsCodec.SHOW_OVER_OWN, SettingsCodec.SNAP, SettingsCodec.TAB_LOOK)), keys(SettingsPages.RAIL));
        check(!all.contains(SettingsCodec.THEME), "Theme moved to App > Appearance and is in no section (V1)");
        eq(new HashSet<>(Arrays.asList(SettingsCodec.QUICK_ON, SettingsCodec.QUICK_SLOT_0, SettingsCodec.QUICK_SLOT_1, SettingsCodec.QUICK_SLOT_2,
                SettingsCodec.QUICK_SLOT_3, SettingsCodec.QUICK_SLOT_4, SettingsCodec.QUICK_SLOT_5, SettingsCodec.QUICK_SLOT_6,
                SettingsCodec.QUICK_SLOT_7)), keys(at("Quick button")));
        eq(new HashSet<>(Arrays.asList(SettingsCodec.HUD_CAR_BLOCKAGE)), keys(SettingsPages.LAYOUT));   // the Layout page has its own Reset area (S129); its section Reset puts the Car blockage switch back (L4)
        // Speed limit > HUD resets the sign's switch and size, not its place (SS3); Display > HUD resets the visible area
        eq(new HashSet<>(Arrays.asList(SettingsCodec.HUD_ON, SettingsCodec.HUD_SIZE, SettingsCodec.SIGN_OP_HUD, SettingsCodec.HUD_SIGN_WHITE, SettingsCodec.SIGN_NOLIMIT_HUD, SettingsCodec.SIGN_FADE_NOT_HUD,
                SettingsCodec.SIGN_FADE_NOT_PCT_HUD, SettingsCodec.SIGN_FADE_NOT_S_HUD, SettingsCodec.SIGN_FADE_SAME_HUD, SettingsCodec.SIGN_FADE_SAME_PCT_HUD, SettingsCodec.SIGN_FADE_SAME_S_HUD)), keys(SettingsPages.SPEED_HUD));
        eq(new HashSet<>(Arrays.asList(SettingsCodec.HUD_INSET_LEFT, SettingsCodec.HUD_INSET_TOP, SettingsCodec.HUD_INSET_RIGHT, SettingsCodec.HUD_INSET_BOTTOM, SettingsCodec.HUD_AREA_FULL)),
                keys(SettingsPages.DISPLAY_HUD));
        Set<String> turnKeys = new HashSet<>(Arrays.asList(SettingsCodec.SIGNAL_KEYS));
        turnKeys.add(SettingsCodec.HUD_MATCH_HEIGHT);
        turnKeys.add(SettingsCodec.HUD_MATCH_DISTANCE);
        turnKeys.add(SettingsCodec.SIGNAL_OP_HUD);
        eq(turnKeys, keys(SettingsPages.TURN));
        eq(new HashSet<>(Arrays.asList(SettingsCodec.HUD_BSM, SettingsCodec.HUD_BSM_STYLE, SettingsCodec.HUD_BSM_THICK,
                SettingsCodec.HUD_BSM_STRENGTH, SettingsCodec.HUD_BSM_REACH, SettingsCodec.HUD_BSM_LENGTH,
                SettingsCodec.HUD_BSM_OPACITY, SettingsCodec.HUD_BSM_PULSE_MS, SettingsCodec.HUD_BSM_BLINK_MS)), keys(SettingsPages.BLIND_SPOT));
        eq(0, keys(SettingsPages.ABOUT).size());
        // The saved looks, the rail's place and the hidden state are in no section
        for (String never : new String[] {SettingsCodec.LOOK_OWN, SettingsCodec.SIDE, SettingsCodec.Y, SettingsCodec.HIDDEN, SettingsCodec.X,
                SettingsCodec.XF, SettingsCodec.YF, SettingsCodec.STYLE}) {
            check(!all.contains(never), never + " is in no section");
        }
        // Every key a section resets is one the global Reset or the HUD page already owns
        Set<String> known = new HashSet<>(Arrays.asList(SettingsCodec.RESET_KEYS));
        known.addAll(Arrays.asList(SettingsCodec.HUD_X, SettingsCodec.HUD_Y, SettingsCodec.HUD_SIZE, SettingsCodec.HUD_PX_STANDARD_X,
                SettingsCodec.HUD_PX_STANDARD_Y, SettingsCodec.HUD_PX_DYNAMIC_X, SettingsCodec.HUD_PX_DYNAMIC_Y, SettingsCodec.HUD_PX_NAVIGATION_X,
                SettingsCodec.HUD_PX_NAVIGATION_Y, SettingsCodec.HUD_PLACE));
        check(known.containsAll(all), "no unknown key: " + all);
        // The button resets exactly that list and shows the Undo bar first
        String prefs = bare("AppPrefs");
        check(prefs.contains("void resetKeys("), "AppPrefs resets a list of keys");
        String act = code("SettingsActivity");
        check(act.contains("SectionKeys.of(page)") && act.contains("widgets.changing("), "Reset section uses the section's keys and the Undo bar");
        // The button's own method resets that list and nothing wider: the global reset is not reached from it
        String reset = act.substring(act.indexOf("private void resetSection()"));
        reset = reset.substring(0, reset.indexOf("\n    }\n"));
        check(reset.contains("prefs.resetKeys(SectionKeys.removedOf(page))") && reset.contains("prefs.writeHud(SectionKeys.defaultWrites(page))"), "Reset section resets the section's keys: " + reset);
        for (String wide : new String[] {"resetSettings(", "RESET_KEYS", "resetAll(", "clear()"}) {
            check(!reset.contains(wide), "Reset section reaches the global reset through " + wide);
        }
        check(reset.indexOf("widgets.changing(") < reset.indexOf("prefs.resetKeys("), "the Undo snapshot is kept before the keys go");
        String resetKeys = prefs.substring(prefs.indexOf("void resetKeys("));
        resetKeys = resetKeys.substring(0, resetKeys.indexOf("\n    }\n"));
        check(resetKeys.contains("for (String key : keys)") && resetKeys.contains("e.remove(key)") && !resetKeys.contains("RESET_KEYS")
                && !resetKeys.contains("clear()"), "AppPrefs.resetKeys removes only the keys it is given: " + resetKeys);
    }

    /* ------------------------------------------------------------------ brief 118 */

    private static Object newGesture() throws Exception {
        Class<?> cls = Class.forName(PKG + "SliderGesture");
        Object g = cls.getDeclaredConstructor(long.class, long.class, long.class).newInstance(0L, 100L, 10L);
        invoke(g, cls, "setSpan", 0f, 400f);
        return g;
    }

    static void sliderTouch() throws Exception {
        Class<?> cls = Class.forName(PKG + "SliderGesture");
        float slop = 8f;
        // Inside the slop nothing is decided
        Object g = newGesture();
        invoke(g, cls, "press", 100f, 50f);
        eq(1, invoke(g, cls, "track", 105f, 56f, slop));
        // Across the track past the slop: the page's, and the value stays
        eq(3, invoke(g, cls, "track", 108f, 70f, slop));
        eq(Boolean.FALSE, invoke(g, cls, "reach", 300f));
        eq(0L, invoke(g, cls, "value"));
        eq(0, invoke(g, cls, "entries"));
        // A touch the page took stays the page's, even if it later moves along the track
        eq(3, invoke(g, cls, "track", 380f, 70f, slop));
        eq(Boolean.FALSE, invoke(g, cls, "dragging"));
        invoke(g, cls, "end");
        // Along the track past the slop: a drag, and it stays one even if it later moves across
        g = newGesture();
        invoke(g, cls, "press", 100f, 50f);
        eq(2, invoke(g, cls, "track", 120f, 52f, slop));
        eq(Boolean.TRUE, invoke(g, cls, "reach", 120f));
        eq(2, invoke(g, cls, "track", 130f, 200f, slop));
        eq(Boolean.TRUE, invoke(g, cls, "dragging"));
        // A diagonal move that is longer across than along is a scroll; one longer along is a drag
        g = newGesture();
        invoke(g, cls, "press", 100f, 50f);
        eq(3, invoke(g, cls, "track", 115f, 80f, slop));
        g = newGesture();
        invoke(g, cls, "press", 100f, 50f);
        eq(2, invoke(g, cls, "track", 140f, 70f, slop));
        // A finger lifted without a move past the slop is a tap that jumps: the press position is the target
        g = newGesture();
        invoke(g, cls, "press", 200f, 50f);
        eq(1, invoke(g, cls, "track", 203f, 52f, slop));
        eq(Boolean.TRUE, invoke(g, cls, "reach", invoke(g, cls, "downX")));
        eq(50L, invoke(g, cls, "value"));
        // The view is a thin adapter: the slop is the system's, every event goes to the gesture (the cases below drive it), and the
        // page is only ever blocked, never freed again
        String s = bare("Slider");
        check(s.contains("slop = ViewConfiguration.get(context).getScaledTouchSlop();"), "the slop is the system touch slop, unscaled by anything else");
        String touch = s.substring(s.indexOf("public boolean onTouchEvent"));
        touch = touch.substring(0, touch.indexOf("\n    }\n"));
        check(touch.contains("gesture.touch(kind, e.getX(), e.getY(), slop, host)"), "the view hands every event, with the system slop, to the gesture: " + touch);
        check(touch.contains("SliderGesture.map(e.getActionMasked(), e.getActionIndex())"), "the view only asks the mapping, with the masked action and its index: " + touch);
        check(!s.contains("requestDisallowInterceptTouchEvent(false)"), "the page is never blocked and freed again");
    }

    static void actionMapping() {
        // The mirrored constants are the platform's (the stubs on the test classpath still carry the constant values)
        eq(MotionEvent.ACTION_DOWN, SliderGesture.ACTION_DOWN);
        eq(MotionEvent.ACTION_UP, SliderGesture.ACTION_UP);
        eq(MotionEvent.ACTION_MOVE, SliderGesture.ACTION_MOVE);
        eq(MotionEvent.ACTION_CANCEL, SliderGesture.ACTION_CANCEL);
        // Every action constant, for the first finger
        eq(SliderGesture.DOWN, SliderGesture.map(MotionEvent.ACTION_DOWN, 0));
        eq(SliderGesture.UP, SliderGesture.map(MotionEvent.ACTION_UP, 0));
        eq(SliderGesture.MOVE, SliderGesture.map(MotionEvent.ACTION_MOVE, 0));
        eq(SliderGesture.CANCEL, SliderGesture.map(MotionEvent.ACTION_CANCEL, 0));
        // A second finger's down and up are ignored, at any index, and so is every other action
        eq(SliderGesture.IGNORE, SliderGesture.map(MotionEvent.ACTION_POINTER_DOWN, 0));
        eq(SliderGesture.IGNORE, SliderGesture.map(MotionEvent.ACTION_POINTER_DOWN, 1));
        eq(SliderGesture.IGNORE, SliderGesture.map(MotionEvent.ACTION_POINTER_UP, 0));
        eq(SliderGesture.IGNORE, SliderGesture.map(MotionEvent.ACTION_POINTER_UP, 1));
        eq(SliderGesture.IGNORE, SliderGesture.map(MotionEvent.ACTION_OUTSIDE, 0));
        eq(SliderGesture.IGNORE, SliderGesture.map(MotionEvent.ACTION_HOVER_MOVE, 0));
        eq(SliderGesture.IGNORE, SliderGesture.map(MotionEvent.ACTION_SCROLL, 0));
        // A down or up that is about another finger is not the first finger's
        eq(SliderGesture.IGNORE, SliderGesture.map(MotionEvent.ACTION_DOWN, 1));
        eq(SliderGesture.IGNORE, SliderGesture.map(MotionEvent.ACTION_UP, 1));
    }

    /** S111 row 6, through the mapping: the second finger's down and up change nothing and the drag carries on. */
    static void secondFingerThroughMap() {
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.map(MotionEvent.ACTION_DOWN, 0), 40f, 50f);
        send(g, r, SliderGesture.map(MotionEvent.ACTION_MOVE, 0), 100f, 50f);
        send(g, r, SliderGesture.map(MotionEvent.ACTION_POINTER_DOWN, 1), 380f, 50f);
        send(g, r, SliderGesture.map(MotionEvent.ACTION_MOVE, 0), 120f, 50f);
        send(g, r, SliderGesture.map(MotionEvent.ACTION_POINTER_UP, 1), 380f, 50f);
        eq(Boolean.TRUE, g.dragging());
        eq(Arrays.asList("block", "begin", "set30"), r.log);
        send(g, r, SliderGesture.map(MotionEvent.ACTION_MOVE, 0), 200f, 50f);
        send(g, r, SliderGesture.map(MotionEvent.ACTION_UP, 0), 200f, 50f);
        eq(Arrays.asList("block", "begin", "set30", "set50", "lift"), r.log);
        eq(1, g.entries());
    }

    /** S111 row 8: a second UP or CANCEL, in any order, is ignored. */
    static void endTwice() {
        int[][] orders = {{SliderGesture.UP, SliderGesture.UP}, {SliderGesture.CANCEL, SliderGesture.CANCEL},
            {SliderGesture.UP, SliderGesture.CANCEL}, {SliderGesture.CANCEL, SliderGesture.UP}};
        for (int[] order : orders) {
            for (boolean drag : new boolean[] {false, true}) {
                SliderGesture g = gesture();
                Recorder r = new Recorder();
                send(g, r, SliderGesture.DOWN, 40f, 50f);
                if (drag) {
                    send(g, r, SliderGesture.MOVE, 100f, 50f);
                }
                send(g, r, order[0], 100f, 50f);
                int lifts = Collections.frequency(r.log, "lift");
                send(g, r, order[1], 100f, 50f);
                String what = Arrays.toString(order) + (drag ? " drag" : " tap");
                // A cancel before any move is the page's taking an undecided touch: it changes nothing, so there is nothing to lift
                int once = order[0] == SliderGesture.CANCEL && !drag ? 0 : 1;
                eq(once, lifts);
                check(Collections.frequency(r.log, "lift") == once, "lift is called " + once + " time(s) for " + what + ": " + r.log);
                eq(once, g.entries());
                check(Collections.frequency(r.log, "begin") == once, "begin is called " + once + " time(s) for " + what + ": " + r.log);
            }
        }
        // An end with no touch at all does nothing
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.UP, 100f, 50f);
        send(g, r, SliderGesture.CANCEL, 100f, 50f);
        eq(Arrays.asList(), r.log);
        // A touch that changed nothing never lifts, however often it ends
        send(g, r, SliderGesture.DOWN, 3f, 50f);
        send(g, r, SliderGesture.UP, 3f, 50f);
        send(g, r, SliderGesture.UP, 3f, 50f);
        send(g, r, SliderGesture.CANCEL, 3f, 50f);
        eq(Arrays.asList(), r.log);
    }

    /** S111 row 5: a diagonal with dy past dx and the slop is the page's; the cancel that follows lifts nothing. */
    static void diagonalCancelled() {
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 100f, 50f);
        send(g, r, SliderGesture.MOVE, 112f, 70f);
        send(g, r, SliderGesture.CANCEL, 112f, 70f);
        eq(Arrays.asList(), r.log);
        eq(0L, g.value());
        eq(0, g.entries());
        eq(Boolean.FALSE, g.dragging());
    }

    /** S111 row 7: a cancel on a drag sitting still on a step keeps that value and does not jump to the cancel point. */
    static void cancelDoesNotJump() {
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 40f, 50f);
        send(g, r, SliderGesture.MOVE, 100f, 50f);
        send(g, r, SliderGesture.CANCEL, 390f, 50f);
        eq(30L, g.value());
        // A tap the page takes before any move changes nothing
        g = gesture();
        r = new Recorder();
        send(g, r, SliderGesture.DOWN, 200f, 50f);
        send(g, r, SliderGesture.CANCEL, 390f, 50f);
        eq(0L, g.value());
        eq(Arrays.asList(), r.log);
    }

    /** S111 rows 9 and 10: the Undo window held through a long drag, hiding once at the lift plus one toast time. */
    static void undoBarTiming() {
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 40f, 50f);
        send(g, r, SliderGesture.MOVE, 100f, 50f);
        eq(Boolean.FALSE, r.visible);
        // Hold still for much longer than the window: the timer fires and nothing happens; the bar is not up (S127)
        int sets = r.timer.sets;
        r.advanceTo(30000);
        eq(Boolean.FALSE, r.visible);
        eq(0, r.hides);
        eq(sets, r.timer.sets);
        eq(-1L, r.timer.due());
        send(g, r, SliderGesture.MOVE, 200f, 50f);
        r.advanceTo(40000);
        eq(Boolean.FALSE, r.visible);
        send(g, r, SliderGesture.UP, 200f, 50f);
        eq(Boolean.TRUE, r.visible);
        eq(40000L + 6000, r.timer.due());
        // There is no early-fire branch: a timer that fires ahead of the deadline hides the bar and sets nothing again
        r.clock.t = 40000 + 100;
        int setsAtLift = r.timer.sets;
        eq(Boolean.TRUE, r.window.fire());
        eq(setsAtLift, r.timer.sets);
        eq(-1L, r.timer.due());
        r.visible = true;
        r.window.change();
        // One toast time after the change, once
        r.clock.t = 40000;
        r.window.change();
        r.advanceTo(40000 + 5999);
        eq(Boolean.TRUE, r.visible);
        r.advanceTo(40000 + 6000);
        eq(Boolean.FALSE, r.visible);
        eq(1, r.hides);
        eq(-1L, r.timer.due());
        r.advanceTo(100000);
        eq(1, r.hides);
        eq(Boolean.FALSE, r.window.open());
    }

    /** The timer fires after the toast time from a plain change, with a drag that never held, and the bar goes at that time, once. */
    static void undoBarAfterChange() throws Exception {
        Recorder r = new Recorder();
        r.visible = true;
        r.clock.t = 1000;
        r.window.change();
        eq(1000L + 6000, r.timer.due());
        r.advanceTo(1000 + 5999);
        eq(Boolean.TRUE, r.visible);
        r.advanceTo(1000 + 6000);
        eq(Boolean.FALSE, r.visible);
        eq(1, r.hides);
        // A second change before the time pushes it out and sets one timer, not two
        r.visible = true;
        r.window.change();
        r.clock.t += 3000;
        r.window.change();
        eq(1, r.timer.pending.size());
        eq(r.clock.t + 6000, r.timer.due());
        // The first setting never fires: at its time (6000 after the first change) the bar is still up
        r.advanceTo(r.clock.t + 3000);
        eq(Boolean.TRUE, r.visible);
        eq(1, r.hides);
        r.advanceTo(r.clock.t + 3000);
        eq(Boolean.FALSE, r.visible);
        eq(2, r.hides);
        // Undo hands back the first value, stops the timer and hides the bar once
        Recorder u = new Recorder();
        u.prefs.put("k", 0);
        u.step();
        u.step();
        u.undo();
        eq(0, u.back.get("k"));
        eq(0, u.timer.pending.size());
        eq(Boolean.FALSE, u.visible);
        eq(1, u.hides);
        eq(null, u.window.entry());
        // Undo during a held drag hides the bar: the hold is let go, so the next fire says hide
        u = new Recorder();
        u.changing();
        u.window.hold();
        u.undo();
        eq(Boolean.FALSE, u.window.holding());
        eq(Boolean.FALSE, u.window.open());
        eq(0, u.timer.pending.size());
        eq(Boolean.FALSE, u.visible);
        eq(1, u.hides);
    }

    /** The fake itself: two fires pending run earliest first, and cancel removes them all. */
    static void fakeTimerOrder() {
        Fake clock = new Fake();
        FakeTimer t = new FakeTimer(clock);
        eq(-1L, t.due());
        t.after(5000);
        clock.t = 1000;
        t.after(100);
        eq(1100L, t.due());
        t.fired();
        eq(5000L, t.due());
        t.after(7000);
        eq(2, t.pending.size());
        t.cancel();
        eq(-1L, t.due());
    }

    /** Q6: a lift soon after the last move leaves one timer, so the bar hides one toast time after the lift, not after the move. */
    static void liftSoonAfterMove() {
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 40f, 50f);
        send(g, r, SliderGesture.MOVE, 100f, 50f);
        r.advanceTo(2000);
        send(g, r, SliderGesture.UP, 100f, 50f);
        eq(1, r.timer.pending.size());
        eq(2000L + 6000, r.timer.due());
        r.advanceTo(2000 + 5999);
        eq(Boolean.TRUE, r.visible);
        eq(0, r.hides);
        r.advanceTo(2000 + 6000);
        eq(Boolean.FALSE, r.visible);
        eq(1, r.hides);
    }

    /** Q1: a - or + hold of 80 steps is one entry, and Undo puts back the value from before the first step. */
    static void holdUndoRestoresFirst() {
        Recorder r = new Recorder();
        r.prefs.put("k", 0);
        for (int i = 0; i < 80; i++) {
            r.step();
            r.advanceTo(r.clock.t + Theme.Timing.HOLD_REPEAT.ms);
        }
        eq(1, r.entries);
        r.undo();
        eq(0, r.back.get("k"));
        // A drag is one entry the same way, and Undo restores the pre-drag value
        SliderGesture g = gesture();
        Recorder d = new Recorder();
        d.prefs.put("k", -1);
        send(g, d, SliderGesture.DOWN, 40f, 50f);
        for (int x = 60; x <= 300; x += 20) {
            send(g, d, SliderGesture.MOVE, x, 50f);
        }
        send(g, d, SliderGesture.UP, 300f, 50f);
        eq(1, d.entries);
        d.undo();
        eq(-1, d.back.get("k"));
    }

    /** The statements in the Undo bar's owner, matched whole (whitespace aside), so a guard or an extra call cannot hide. */
    static void undoBarOwner() throws Exception {
        String w = bare("Widgets");
        same(w, "public void after(long ms)", "{Anim.after(Theme.Timing.TOAST,hideBar);}");
        same(w, "public void cancel()", "{Anim.cancel(hideBar);}");
        same(w, "private final Runnable hideBar", "{@Overridepublicvoidrun(){if(!series.fire()){return;}if(bar!=null){bar.setVisibility(View.GONE);}}}");
        same(w, "void undo()", "{Map<String,Object>back=series.undo();if(back!=null){prefs.restore(back);for(Runnablehook:undoHooks){hook.run();}}hideBar.run();refreshAll();}");
        same(w, "void changing(", "{keep(keys);showBar(what);}");
        same(w, "private void keep(", "{series.changing(prefs.snapshot(),keys);}");
        same(w, "private void showBar(", "{if(pillShown(Theme.UNDO_SETTINGS,barText!=null)){barText.setText(Ui.label(\"\"+what));bar.setVisibility(View.VISIBLE);}}");
        same(w, "private void hidePill()", "{if(bar!=null){bar.setVisibility(View.GONE);}}");
        same(w, "private void keepUndo()", "{series.change();}");
        // S127: a drag shows no bar until the lift, and hides one left up from another setting when it starts
        same(w, "public void begin()", "{hidePill();keep(sp.keys);series.hold();}");
        same(w, "public void set(long v)", "{sp.apply.to(v);keepUndo();showValue(shown,line(sp,v));}");
        same(w, "public void lift()", "{series.release();showBar(sp.label);}");
        same(w, "boolean step()", "{longnow=current.get();longnext=SliderGesture.nudge(now,direction,lo,hi,step);if(next==now){returnfalse;}if(!stepped){stepped=true;hidePill();keep(keys);series.hold();}apply.to(next);refreshAll();returntrue;}");
        same(w, "void release()", "{Anim.cancel(begin);every.stop();}");
        // S127: the - and + buttons show the bar once, when the finger leaves, and a screen that leaves lets the window go without it
        same(w, "void done(boolean show)", "{release();if(stepped){stepped=false;series.release();if(show){showBar(label);}}}");
        eq(3, count(w, "done("));
        eq(1, count(w, "done(true)"));
        eq(1, count(w, "done(false)"));
        eq(2, count(w, "stopHold(h);"));
        // The window is held and let go in exactly one place each, and the owner keeps no window of its own
        // The slider's begin, the held button's first step, and the Layout canvas's dragBegin hold; the slider's lift, the button's done and dragLift let go (S129b)
        eq(3, count(w, "series.hold("));
        eq(3, count(w, "series.release("));
        eq(0, count(w, "window"));
        eq(0, count(w, "pending"));
        eq(1, count(w, "Anim.after(Theme.Timing.TOAST"));
        // The bar's runnable is declared, scheduled, cancelled twice and run once, and the restore happens once
        eq(5, count(w, "hideBar"));
        eq(2, count(w, "Anim.cancel(hideBar"));
        eq(1, count(w, "prefs.restore("));
        // UndoSeries keeps the snapshot rule behind one guard, and a firing clears the entry
        String s = bare("UndoSeries");
        same(s, "void changing(Map<String, Object> now", "{if(pending==null){pending=newHashMap<>();}for(Stringkey:keys){if(!pending.containsKey(key)){pending.put(key,now.get(key));}}window.change();}");
        same(s, "boolean fire()", "{if(!window.fire()){returnfalse;}pending=null;returntrue;}");
        same(s, "> undo()", "{window.close();returnpending;}");
    }

    /** The body of the first member after {@code marker}, braces balanced, with all whitespace taken out, must equal {@code expected}. */
    private static void same(String src, String marker, String expected) {
        int at = src.indexOf(marker);
        check(at >= 0, "no " + marker);
        check(count(src, marker) == 1, marker + " occurs " + count(src, marker) + " times, not once");
        int open = src.indexOf('{', at);
        int depth = 0;
        int end = open;
        for (int i = open; i < src.length(); i++) {
            char c = src.charAt(i);
            depth += c == '{' ? 1 : c == '}' ? -1 : 0;
            if (depth == 0) {
                end = i;
                break;
            }
        }
        String body = src.substring(open, end + 1).replaceAll("[ \t\r\n]+", "");
        check(body.equals(expected), marker + " is not " + expected + " but " + body);
    }

    /** S111a row 11: a - or + tap or hold goes through changing() and the real UndoWindow as it did before S111. */
    static void stepperUndo() throws Exception {
        // A tap: one change, no hold, the bar hides one toast time after it
        Recorder r = new Recorder();
        r.step();
        eq(Boolean.FALSE, r.visible);
        r.stepsEnd();
        eq(1, r.entries);
        eq(Boolean.FALSE, r.window.holding());
        eq(1, r.timer.pending.size());
        r.advanceTo(r.clock.t + 5999);
        eq(Boolean.TRUE, r.visible);
        r.advanceTo(r.clock.t + 1);
        eq(Boolean.FALSE, r.visible);
        eq(1, r.hides);
        // A hold: a step every repeat, still one entry, and the bar hides TOAST_MS after the last step (the release)
        r = new Recorder();
        long repeat = Theme.Timing.HOLD_REPEAT.ms;
        long release = 0;
        for (int i = 0; i < 80; i++) {
            r.step();
            release = r.clock.t;
            r.advanceTo(r.clock.t + repeat);
        }
        eq(1, r.entries);
        eq(Boolean.FALSE, r.visible);
        eq(0, r.hides);
        check(r.timer.pending.size() <= 1, "a held step repeat arms no timer of its own");
        release = r.clock.t;
        r.stepsEnd();
        eq(Boolean.TRUE, r.visible);
        eq(release + 6000, r.timer.due());
        r.advanceTo(release + 5999);
        eq(Boolean.TRUE, r.visible);
        r.advanceTo(release + 6000);
        eq(Boolean.FALSE, r.visible);
        eq(1, r.hides);
        // A new tap after the bar went is a new entry
        r.step();
        r.stepsEnd();
        eq(2, r.entries);
        check(Theme.Timing.TOAST.ms == 6000, "the test's six seconds are the toast time");
    }

    /* ------------------------------------------------------------------ brief 124: behaviour of the touch, event by event */

    private static final float SLOP = 8f;

    /** What the gesture told its host, in order, and the window an Undo bar would keep. */
    private static final class Recorder implements SliderGesture.Host {
        final List<String> log = new ArrayList<>();
        final Fake clock = new Fake();
        final FakeTimer timer = new FakeTimer(clock);
        final UndoSeries window = new UndoSeries(clock, 6000, timer);
        final Map<String, Object> prefs = new HashMap<>();
        boolean visible;
        int hides;
        int entries;
        int stored;
        Map<String, Object> back;

        /** What Widgets.changing does before a store: the real UndoSeries rule on a stored value, and the bar shows. */
        void changing() {
            Map<String, Object> before = window.entry();
            window.changing(new HashMap<>(prefs), "k");
            if (window.entry() != before) {
                entries++;
            }
            visible = true;
        }

        /** What Widgets.keep does: the snapshot and the window, no bar (S127). */
        void keep() {
            Map<String, Object> before = window.entry();
            window.changing(new HashMap<>(prefs), "k");
            if (window.entry() != before) {
                entries++;
            }
        }

        boolean stepping;

        /** One - or + step as Widgets.HoldButton.step does it: the first one keeps the entry, holds the window and hides a bar left up; none shows the bar. */
        void step() {
            if (!stepping) {
                stepping = true;
                visible = false;
                keep();
                window.hold();
            }
            prefs.put("k", ++stored);
        }

        /** The finger leaves a - or + button (HoldButton.done): the countdown starts and the bar shows, once. */
        void stepsEnd() {
            if (stepping) {
                stepping = false;
                window.release();
                visible = true;
            }
        }

        /** The Undo button: the values to put back, then the bar goes as hideBar does. */
        void undo() {
            back = window.undo();
            if (window.fire()) {
                visible = false;
                hides++;
            }
        }

        /** Time passes to t: every pending fire that comes due runs, in order, as the Undo bar's owner would hide the bar. */
        void advanceTo(long t) {
            while (timer.due() >= 0 && timer.due() <= t) {
                clock.t = timer.due();
                timer.fired();
                if (window.fire()) {
                    visible = false;
                    hides++;
                }
            }
            clock.t = t;
        }

        @Override
        public void begin() {
            log.add("begin");
            visible = false;
            keep();
            window.hold();
        }

        @Override
        public void set(long value) {
            log.add("set" + value);
            prefs.put("k", ++stored);
            window.change();
        }

        @Override
        public void block() {
            log.add("block");
        }

        @Override
        public void lift() {
            log.add("lift");
            window.release();
            visible = true;
        }
    }

    private static final class Fake implements Anim.Clock {
        long t;

        @Override
        public long now() {
            return t;
        }
    }

    /** The timer of an Undo window as the real one behaves: every {@code after} adds a pending fire, and only {@code cancel} removes them. */
    private static final class FakeTimer implements UndoWindow.Timer {
        final Fake clock;
        final List<Long> pending = new ArrayList<>();
        int sets;

        FakeTimer(Fake clock) {
            this.clock = clock;
        }

        @Override
        public void after(long ms) {
            pending.add(clock.t + ms);
            sets++;
        }

        @Override
        public void cancel() {
            pending.clear();
        }

        /** The earliest pending fire, or -1 for none. */
        long due() {
            long first = -1;
            for (long p : pending) {
                if (first < 0 || p < first) {
                    first = p;
                }
            }
            return first;
        }

        /** The earliest fire has run. */
        void fired() {
            pending.remove(Long.valueOf(due()));
        }
    }

    /** A gesture on a 0 to 100 slider in steps of 10 over a 400 px track: 40 px a step. */
    private static SliderGesture gesture() {
        SliderGesture g = new SliderGesture(0, 100, 10);
        g.setSpan(0f, 400f);
        return g;
    }

    private static void send(SliderGesture g, Recorder r, int action, float x, float y) {
        g.touch(action, x, y, SLOP, r);
    }

    static void tapNoJitter() {
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 200f, 50f);
        eq(Arrays.asList(), r.log);
        send(g, r, SliderGesture.UP, 200f, 50f);
        eq(Arrays.asList("begin", "set50", "lift"), r.log);
        eq(50L, g.value());
        eq(1, g.entries());
    }

    static void tapWithJitter() {
        // Press at 218 is 5.45 steps (50); the jitter to 225 is 5.6 (60) and is under the slop, and so is the lift
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 218f, 50f);
        send(g, r, SliderGesture.MOVE, 222f, 52f);
        send(g, r, SliderGesture.MOVE, 225f, 55f);
        eq(Arrays.asList(), r.log);
        eq(0L, g.value());
        send(g, r, SliderGesture.UP, 225f, 55f);
        eq(Arrays.asList("begin", "set50", "lift"), r.log);
        eq(50L, g.value());
        eq(1, g.entries());
    }

    static void tapOnTheSameStep() {
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 3f, 50f);
        send(g, r, SliderGesture.UP, 3f, 50f);
        eq(Arrays.asList(), r.log);
        eq(0, g.entries());
    }

    static void horizontalDrag() {
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 40f, 50f);
        send(g, r, SliderGesture.MOVE, 44f, 51f);
        eq(Arrays.asList(), r.log);
        send(g, r, SliderGesture.MOVE, 100f, 52f);
        send(g, r, SliderGesture.MOVE, 200f, 55f);
        send(g, r, SliderGesture.MOVE, 200f, 55f);
        send(g, r, SliderGesture.UP, 380f, 55f);
        // The page is blocked once, at the decision; one begin, one set for each new value, and the lift does not jump
        eq(Arrays.asList("block", "begin", "set30", "set50", "lift"), r.log);
        eq(50L, g.value());
        eq(1, g.entries());
    }

    static void verticalSwipeCancelled() {
        // Under the slop the touch is still undecided when the page takes it: the cancel must not act as a lift
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 200f, 50f);
        send(g, r, SliderGesture.MOVE, 203f, 54f);
        send(g, r, SliderGesture.CANCEL, 203f, 54f);
        eq(Arrays.asList(), r.log);
        eq(0L, g.value());
        eq(0, g.entries());
        // Past the slop across the track: decided as the page's; the cancel that follows changes nothing either
        g = gesture();
        send(g, r, SliderGesture.DOWN, 200f, 50f);
        send(g, r, SliderGesture.MOVE, 203f, 70f);
        send(g, r, SliderGesture.MOVE, 380f, 120f);
        send(g, r, SliderGesture.CANCEL, 380f, 120f);
        eq(Arrays.asList(), r.log);
        eq(0L, g.value());
        eq(0, g.entries());
        // A lift of a swipe the gesture decided is the page's too
        g = gesture();
        send(g, r, SliderGesture.DOWN, 200f, 50f);
        send(g, r, SliderGesture.MOVE, 203f, 70f);
        send(g, r, SliderGesture.UP, 203f, 70f);
        eq(Arrays.asList(), r.log);
        eq(0, g.entries());
    }

    static void diagonalMoves() {
        // Longer across than along: the page's
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 100f, 50f);
        send(g, r, SliderGesture.MOVE, 115f, 80f);
        send(g, r, SliderGesture.MOVE, 300f, 80f);
        send(g, r, SliderGesture.UP, 300f, 80f);
        eq(Arrays.asList(), r.log);
        eq(0L, g.value());
        // Longer along than across: a drag
        g = gesture();
        r = new Recorder();
        send(g, r, SliderGesture.DOWN, 100f, 50f);
        send(g, r, SliderGesture.MOVE, 140f, 70f);
        eq(Arrays.asList("block", "begin", "set40"), r.log);
    }

    static void secondFinger() {
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 120f, 50f);
        send(g, r, SliderGesture.IGNORE, 380f, 50f);
        send(g, r, SliderGesture.UP, 120f, 50f);
        eq(Arrays.asList("begin", "set30", "lift"), r.log);
        eq(30L, g.value());
        // Mid-drag a second finger down or up neither moves the value nor ends the touch
        g = gesture();
        r = new Recorder();
        send(g, r, SliderGesture.DOWN, 40f, 50f);
        send(g, r, SliderGesture.MOVE, 100f, 50f);
        send(g, r, SliderGesture.IGNORE, 380f, 50f);
        send(g, r, SliderGesture.IGNORE, 380f, 50f);
        eq(Arrays.asList("block", "begin", "set30"), r.log);
        eq(Boolean.TRUE, g.dragging());
        send(g, r, SliderGesture.MOVE, 200f, 50f);
        eq(50L, g.value());
    }

    static void cancelMidDrag() {
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 40f, 50f);
        send(g, r, SliderGesture.MOVE, 100f, 50f);
        send(g, r, SliderGesture.CANCEL, 300f, 50f);
        // The value reached stays, the cancel is a lift that moves nothing, and the touch is over
        eq(Arrays.asList("block", "begin", "set30", "lift"), r.log);
        eq(30L, g.value());
        eq(1, g.entries());
        eq(Boolean.FALSE, g.dragging());
        send(g, r, SliderGesture.MOVE, 300f, 50f);
        eq(4, r.log.size());
    }

    static void liftPointDiffers() {
        // A drag decided early: the lift point, far away, is not taken; the last move is
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        send(g, r, SliderGesture.DOWN, 40f, 50f);
        send(g, r, SliderGesture.MOVE, 100f, 50f);
        send(g, r, SliderGesture.UP, 390f, 50f);
        eq(30L, g.value());
        // An undecided touch: the lift takes the press, not the lift point
        g = gesture();
        r = new Recorder();
        send(g, r, SliderGesture.DOWN, 100f, 50f);
        send(g, r, SliderGesture.UP, 106f, 50f);
        eq(30L, g.value());
        eq(Arrays.asList("begin", "set30", "lift"), r.log);
    }

    static void undoHeldDuringDrag() throws Exception {
        // A touch that changes nothing holds nothing: the window runs out on its own
        SliderGesture g = gesture();
        Recorder r = new Recorder();
        r.window.change();
        send(g, r, SliderGesture.DOWN, 3f, 50f);
        r.advanceTo(7000);
        eq(Boolean.FALSE, r.window.open());
        // A cancel also starts the countdown
        g = gesture();
        r = new Recorder();
        send(g, r, SliderGesture.DOWN, 40f, 50f);
        send(g, r, SliderGesture.MOVE, 100f, 50f);
        r.advanceTo(30000);
        eq(Boolean.TRUE, r.window.open());
        send(g, r, SliderGesture.CANCEL, 100f, 50f);
        eq(30000L + 6000, r.timer.due());
        r.advanceTo(36000);
        eq(Boolean.FALSE, r.window.open());
        eq(Boolean.FALSE, r.visible);
    }

    static void noEmptyEntry() throws Exception {
        Class<?> cls = Class.forName(PKG + "SliderGesture");
        Object g = newGesture();
        // The thumb is at 0. A tap on the same step changes nothing: no entry, no notice
        invoke(g, cls, "press", 3f, 10f);
        eq(Boolean.FALSE, invoke(g, cls, "reach", 3f));
        invoke(g, cls, "end");
        eq(0, invoke(g, cls, "entries"));
        // A drag that moves the value opens its entry once, at the first change
        invoke(g, cls, "press", 3f, 10f);
        invoke(g, cls, "track", 60f, 10f, 8f);
        eq(Boolean.TRUE, invoke(g, cls, "reach", 60f));
        eq(1, invoke(g, cls, "entries"));
        invoke(g, cls, "reach", 120f);
        invoke(g, cls, "reach", 3f);
        invoke(g, cls, "end");
        eq(1, invoke(g, cls, "entries"));
        // The host is asked for the snapshot only when the gesture opened an entry, and before the first set (the cases above and
        // "tapNoJitter" and "horizontalDrag" below check the order of the calls event by event)
        String g2 = bare("SliderGesture");
        check(g2.indexOf("host.begin()") > 0 && g2.indexOf("host.begin()") < g2.indexOf("host.set("), "begin comes before the first set");
        check(g2.indexOf("host.begin()") == g2.lastIndexOf("host.begin()"), "begin is called nowhere else");
    }

    static void controlContrast() throws Exception {
        check((Double) field("Theme", "CONTROL_CONTRAST_MIN") >= 3.0, "the least is 3:1");
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            int[][] pairs = Theme.controlPairs();
            check(pairs.length >= 3, "the empty track on the card, on the page, and the knob on the off switch");
            for (int[] p : pairs) {
                double ratio = SettingsTests.contrast(p[0], p[1]);
                check(ratio >= Theme.CONTROL_CONTRAST_MIN, (night ? "night" : "day") + " " + Integer.toHexString(p[0]) + " on "
                        + Integer.toHexString(p[1]) + " is only " + String.format("%.2f", ratio));
            }
            check(pairs[0][0] == Theme.control && pairs[0][1] == Theme.surface, "the first pair is the track on the card");
        }
        Theme.apply(false);
        // The track and the off switch are drawn in that colour
        check(bare("Slider").contains("Theme.control"), "the empty track uses the control colour");
        String sw = bare("SwitchView");
        check(sw.contains("on ? Theme.stateOk : Theme.control"), "the off switch uses the control colour");
        check(sw.contains("on ? Theme.onAccent : Theme.pageInk"), "the off knob is the page ink, which the pairs check against the pill");
    }

    /** The colour {@code top} (with its alpha) gives when drawn over the opaque {@code under}. */
    private static int over(int top, int under) {
        int a = top >>> 24;
        int out = 0xFF000000;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int c = (((top >> shift) & 0xFF) * a + ((under >> shift) & 0xFF) * (255 - a) + 127) / 255;
            out |= c << shift;
        }
        return out;
    }

    static void undoPill() throws Exception {
        eq(80, field("Theme", "PILL_ALPHA_PCT"));
        eq(50, field("Theme", "PILL_MAX_WIDTH_PCT"));
        check((Integer) field("Theme", "PILL_RADIUS_DP") >= 28, "the radius rounds the whole 56 dp button's height");
        eq(field("Theme", "TEXT_SECONDARY_SP"), field("Theme", "PILL_TEXT_SP"));
        Theme.apply(false);
        eq(0xCC, Theme.pillBg() >>> 24);
        eq(Theme.surface & 0xFFFFFF, Theme.pillBg() & 0xFFFFFF);
        String w = bare("Widgets");
        String bar = w.substring(w.indexOf("LinearLayout undoBar()"), w.indexOf("void changing("));
        check(bar.contains("Ui.pill(") && !bar.contains("Theme.surface"), "the pill background comes from the Theme alpha");
        check(bar.contains("setEllipsize(TextUtils.TruncateAt.END)") && bar.contains("setSingleLine(true)"), "the text is cut with an ellipsis");
        check(bar.contains("Ui.pillMaxWidth(") && bar.contains("Theme.PILL_TEXT_SP"), "the cap and text size come from the Theme");
        check(!bar.contains("-1") && !bar.contains("MATCH_PARENT") && !bar.contains("1)"), "no match-parent width and no weight in the pill");
        String ui = bare("Ui");
        check(ui.contains("Theme.PILL_RADIUS_DP") && ui.contains("Theme.pillBg()") && ui.contains("Theme.PILL_MAX_WIDTH_PCT"), "Ui reads the Theme");
        String s = bare("SettingsActivity");
        String build = s.substring(s.indexOf("private void build()"), s.indexOf("private LinearLayout navColumn()"));
        check(build.contains("new FrameLayout(this)") && build.contains("Ui.pillParams(this)"), "the pill floats in a FrameLayout");
        check(ui.contains("new FrameLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP, Theme.PILL_GRAVITY)"),
                "the pill is wrap width, bottom-centre");
        eq(0x51, field("Theme", "PILL_GRAVITY"));
        check(!build.contains("root.addView(widgets.undoBar()"), "the pill is not a row of the page column");
    }

    static void undoPillContrast() throws Exception {
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            String mode = night ? "night" : "day";
            double worstText = 99;
            double worstButton = 99;
            for (int page : new int[] {Theme.pageBg, Theme.surface, Theme.raised, Theme.line}) {
                int pill = over(Theme.pillBg(), page);
                worstText = Math.min(worstText, SettingsTests.contrast(Theme.pageInk, pill));
                worstButton = Math.min(worstButton, SettingsTests.contrast(Theme.accent, pill));
            }
            double label = SettingsTests.contrast(Theme.onAccent, Theme.accent);
            System.out.println("     pill " + mode + " text " + String.format("%.2f", worstText) + " button edge " + String.format("%.2f", worstButton)
                    + " label " + String.format("%.2f", label));
            check(worstText >= Theme.CONTRAST_MIN, mode + " text on the pill " + worstText);
            check(worstButton >= Theme.CONTROL_CONTRAST_MIN, mode + " Undo button against the pill " + worstButton);
            check(label >= Theme.CONTRAST_MIN, mode + " Undo label on its button " + label);
        }
        Theme.apply(false);
    }

    static void folderTabs() throws Exception {
        String v = bare("VisualPage");
        check(v.contains("groups(panel)") && !v.contains("groups(page)"), "groups adds into the panel, not the page");
        check(v.contains("private void groups(LinearLayout panel)"), "groups takes the panel");
        check(v.contains("page.addView(tabs") && v.contains("page.addView(panel"), "the page holds the tab strip and the panel");
        check(v.indexOf("page.addView(tabs") < v.indexOf("page.addView(panel"), "the tabs come first, on the panel's top edge");
        check(v.contains("Ui.tab(") && v.contains("Ui.markTab(") && v.contains("Ui.folder("), "the folder shapes come from Ui");
        check(!v.contains("Ui.mark(context, screenTab") && !v.contains("Ui.mark(context, hudTab"), "the tabs are no longer plain buttons");
        check(v.contains("tabs.setVisibility(same ? View.GONE : View.VISIBLE)") && !v.contains("panel.setVisibility"), "the panel stays when the tabs hide");
        String ui = bare("Ui");
        String folder = ui.substring(ui.indexOf("static GradientDrawable tabShape"));
        for (String t : new String[] {"Theme.FOLDER_RADIUS_DP", "Theme.FOLDER_BORDER_DP", "Theme.FOLDER_INSET_DP", "Theme.FOLDER_TAB_PAD_DP",
            "Theme.folderLine", "Theme.tabChosen", "Theme.tabRest"}) {
            check(ui.contains(t), "Ui reads " + t);
            check(field("Theme", t.substring(6)) != null, t + " is in Theme");
        }
        check(!folder.contains("0x"), "no colour literal in the folder shapes");
        check(bare("VisualPage").contains("Theme.FOLDER_LIFT"), "the strip is raised over the panel border from Theme");
    }

    /** Source check (the views cannot run on the JVM): whole statements, comments stripped. */
    static void padAndMenu() throws Exception {
        // The position control's arrows (fine-position, was the nudge bar S173): every arrow has one fixed Theme size, never the height of a limit; the page has no bar of its own
        String hud = bare("HudPage");
        eq(0, count(hud, "private ChoiceRow bar()"));
        eq(0, count(hud, "pad()"));
        eq(1, count(bare("PositionPad").replaceAll("\s+", ""), "setMeasuredDimension(Ui.dp(context,Theme.POS_ARROW_DP),Ui.dp(context,Theme.POS_ARROW_DP));"));
        // Ui.weighted gives the cell the height it is asked for, and the old call still means wrap
        String ui = bare("Ui");
        same(ui, "weighted(Context c, float weight, boolean gapBefore)", "{returnweighted(c,weight,gapBefore,Theme.WINDOW_WRAP);}");
        same(ui, "weighted(Context c, float weight, boolean gapBefore, int height)",
                "{LinearLayout.LayoutParamsp=newLinearLayout.LayoutParams(0,height,weight);if(gapBefore){p.leftMargin=dpk(c,Theme.TARGET_GAP_DP);}returnp;}");
        // The body row: one gravity, top, set right after the row is made, and the columns added after it
        String act = bare("SettingsActivity");
        // settings-structure SS2: the top bar holds the five feature tabs (one Ui.tab each, from the registry) and no picker, page name or pop-up list;
        // a change of the shown dependent rows decides the columns again (SS4)
        same(act, "private void build()", "{RailWindow.paintBars(this);builtDensity=getResources().getDisplayMetrics().density;builtFont=getResources().getConfiguration().fontScale;LinearLayoutroot=Ui.column(this);intpad=Ui.dp(this,UiSize.padDp(sizeIndex()));root"
                + ".setPadding(pad,pad,pad,pad);pitchDp=UiSize.touchDp(sizeIndex());headerNarrow=false;LinearLayouttop=Ui.row(thi"
                + "s);top.addView(Ui.button(this,\"\",false,newRunnable(){@Overridepublicvoidrun(){finish();}}));top.addView(Ui.b"
                + "areLogo(this,Ui.logoBarePx(this)),Ui.bareAt(this,Ui.logoBarePx(this)));Viewlogo=top.getChildAt(top.getChildCount()-1);title=Ui.title(this,\"\");title.setPadd"
                + "ing(Ui.dpk(this,Theme.TARGET_GAP_DP),0,0,0);top.addView(title);featureTabs.clear();for(intf=0;f<SettingsPages."
                + "FEATURES.length;f++){finalintwhich=f;TextViewtab=Ui.featureTab(this,SettingsPages.FEATURES[f].name,newRunnable"
                + "(){@Overridepublicvoidrun(){pick(which);}});featureTabs.add(tab);LinearLayout.LayoutParamstabAt=Ui.wrap(this,t"
                + "rue);tabAt.gravity=Theme.GRAVITY_TOP;top.addView(tab,tabAt);}top.addView(newView(this),newLinearLayout.LayoutP"
                + "arams(0,0,1));resetSection=Ui.button(this,\"\",false,newRunnable(){@Overridepublicvoidrun(){resetSection();}})"
                + ";top.addView(resetSection);header=newFrameLayout(this);header.addView(top,newFrameLayout.LayoutParams(-1,Ui.dp"
                + "(this,UiSize.tabHeightDp(sizeIndex()))));tabLine=newTabLine(this,featureTabs,logo,resetSection);header.addView(tabLine,newFrameLayout.LayoutParams(-1,Ui.dp"
                + "(this,UiSize.tabHeightDp(sizeIndex()))));header.addOnLayoutChangeListener(newView.OnLayoutChangeListener(){@Ov"
                + "erridepublicvoidonLayoutChange(Viewv,intl,intt,intr,intb,intol,intot,intor,intob){fitHeader();tabLine.invalidate();}});root.addView"
                + "(header);intgutter=Ui.dp(this,UiSize.navGutterDp(sizeIndex()));body=Ui.row(this);body.setGravity(Theme.GRAVITY"
                + "_TOP);body.addOnLayoutChangeListener(newView.OnLayoutChangeListener(){@OverridepublicvoidonLayoutChange(Viewv,"
                + "intl,intt,intr,intb,intol,intot,intor,intob){followPitch();}});navBox=Ui.column(this);navBox.addView(navColumn"
                + "(),navAt());LinearLayout.LayoutParamsmenuAt=newLinearLayout.LayoutParams(Ui.dp(this,PageFrame.navWidthDp(windo"
                + "wDp(),fontPct(),sizeIndex())),-1);body.addView(navBox,menuAt);scroll=newScrollView(this);scroll.setDescendantF"
                + "ocusability(Theme.FOCUS_BLOCK_DESCENDANTS);scroll.setVerticalFadingEdgeEnabled(true);scroll.setFadingEdgeLengt"
                + "h(Ui.dp(this,Theme.PAGE_FADE_DP));content=Ui.column(this);second=Ui.column(this);LinearLayoutcolumns=Ui.row(th"
                + "is);columns.setGravity(Theme.GRAVITY_TOP);columns.addView(content);columns.addView(second);lead=Ui.column(this"
                + ");pane=Ui.column(this);pane.addView(lead);pane.addView(columns);scroll.addView(pane);paneAt=newLinearLayout.La"
                + "youtParams(0,-1,1);paneAt.leftMargin=gutter;body.addView(scroll,paneAt);previewBox=previewColumn();previewUnde"
                + "r=false;body.addView(previewBox,newLinearLayout.LayoutParams(0,-1));root.addView(body,Ui.bodyAt(this));FrameLa"
                + "youtframe=newFrameLayout(this);frame.setBackgroundColor(Theme.pageBg);frame.addView(Ui.faint(this),newFrameLay"
                + "out.LayoutParams(-1,-1));frame.addView(root,newFrameLayout.LayoutParams(-1,-1));frame.addView(widgets.undoBar("
                + "),Ui.pillParams(this));window=frame;widgets.onShowHide(newRunnable(){@Overridepublicvoidrun(){resplit();}});se"
                + "tContentView(frame);open(page);showFeature();}");
        eq(1, count(act, "body.setGravity("));
        eq(3, count(act, "Theme.GRAVITY_TOP"));   // the body row, and the row that holds the settings columns (S146 step 2), and the tabs hanging from the top of their row (U21)
        check(bare("Theme").contains("GRAVITY_TOP = 0x30;"), "the top gravity is Gravity.TOP");
        eq(2, count(bare("Theme"), "GRAVITY_TOP"));
    }

    /* ------------------------------------------------------------------ brief 160 (S120 to S120d) */

    static void startAndExit() throws Exception {
        String act = code("SpeedLimitActivity");
        String bare = bare("SpeedLimitActivity");
        // 1/3: the open decision is called from the screen once each, and the front is read in onStart
        eq(1, count(bare, "open.opened()"));
        eq(1, count(bare, "OpenStart.cameToFront("));
        eq(0, count(bare, "open.shouldStart("));
        eq(1, count(bare, "AppStart.resumed(this, open)"));
        same(act, "protected void onStart()",
                "{super.onStart();AppStart.started();if(recreated){recreated=false;}elseif(!trip){open.opened();}trip=false;}");
        same(act, "protected void onResume()",
                "{super.onResume();startRetry.resumed();if(AppStart.resumed(this,open)){if(carMoving()){whatsNewPending=false;}onStartTapped(true);}noDisplay=false;refresh();refresher.start();}");
        eq(1, count(bare.replaceAll("\\s+", ""), "recreated=!OpenStart.cameToFront(saved!=null,screenShown);screenShown=true;"));
        // 5: the trips to the overlay settings and (U16) to this app's system page are marked, so their return is not a new open
        eq(2, count(bare, "trip = true;"));
        // 11: no Park on the screen
        eq(0, count(act, "ACTION_PARK"));
        eq(0, count(act, "Park (stop)"));
        eq(0, count(act, "park"));
        // S177: no Start or Stop button on the home screen; the drive stops from Exit, the notification, gear P or sleep
        eq(0, count(act, "send(DriveService.ACTION_STOP)"));
        eq(0, count(act, "Start (Drive)"));
        eq(0, count(act, "\"Stop\""));
        eq(0, count(act, "stopTapped"));
        eq(0, count(code("OpenStart"), "stopTapped"));
        eq(0, count(act, "tappedOverlayStep"));
        eq(0, count(code("OpenStart"), "tappedOverlayStep"));
        eq(0, count(act, "Ui.enable(start"));
        eq(0, count(act, "Ui.enable(stop"));
        eq(0, count(bare, "private TextView start;"));
        eq(0, count(bare, "private TextView stop;"));
        eq(1, count(act, "\"Exit\""));
        // S177a O6, O12: the note names no Start and no park
        eq(0, count(act, "tap Start"));
        eq(1, count(act, "then leave Speed Limit and open it again."));
        eq(0, count(act, "!auto"));
        eq(0, count(code("OpenStart"), "park"));
        // S177a O1: no moving gate on the drive start (carMoving is the guided setup's only: its definition and two calls)
        eq(3, count(bare, "carMoving()"));
        String startBody = between(act, "private void onStartTapped(", "private void send(");
        check(!startBody.contains("carMoving") && !startBody.contains("moving(") && !startBody.contains("pollSpeed")
                && !startBody.contains("carGear") && !startBody.contains("carKmh"), "the drive start has a moving gate");
        String startNow = between(code("OpenStart"), "boolean shouldStart(", "static boolean cameToFront(");
        check(!startNow.contains("moving") && !startNow.contains("Gear") && !startNow.contains("speed"), "shouldStart has a moving gate");
        // S177a O8, O9: the gear is cleared, then read, in its own method; it is called once, from refresh() after syncCheck
        same(act, "private void readGear()", "{carGear=Event.Gear.UNKNOWN;carFeed.pollGear();}");
        eq(2, count(bare, "readGear()"));
        eq(1, count(bare, "readGear();"));
        eq(1, count(bare.replaceAll("\\s+", ""), "followTheme();syncCheck();readGear();showState();"));
        check(!between(act, "private void watchCar()", "private void showCarControls()").contains("readGear"), "readGear in watchCar");
        check(!between(act, "private void syncCheck()", "private void readGear()").contains("readGear"), "readGear in syncCheck");
        eq(0, count(act, "\"Running\""));
        eq(0, count(act, "\"Stopped\""));
        eq(1, count(act, "OpenStart.statusText(running(), carGear)"));   // U14: the one chip, written by showState() only when it changed
        // 11: the notification's Stop and the stops that count for S120d
        String service = bare("DriveService");
        // ui step 3: the three intents come from one maker, action(code, name); Stop is the first (NotifyTests pins the rest)
        eq(1, count(service, "action(0, ACTION_STOP)"));
        // S177 (off switch), S177a O10: the notification keeps its Stop action and says where else to end the drive
        String serviceText = code("DriveService");
        // ui step 3: Stop is the first of three titles, built in one loop (NotifyTests.actionList, stopKept fail if it goes)
        eq(1, count(serviceText.replaceAll("\s+", ""), "newString[]{\"Stop\",ChimeToggle.actionLabel(chimeOn),\"Exit\"}"));
        eq(1, count(serviceText, "Use Stop or Exit here, or Exit in the app"));
        eq(0, count(serviceText, "Off on the rail"));
        eq(1, count(service, "OpenStart.markStopped()"));
        eq(0, count(service, "onPark"));
        eq(1, count(service.replaceAll("\\s+", ""), "if(ACTION_STOP.equals(action)){OpenStart.markStopped();stopDrive();}"));
        // 10/9/6/8/7/12: Exit, in this order, each step once
        // ui step 3: the same steps now live in AppExit.all (the hub and the notification both call it), then the screen closes
        String exitCode = code("AppExit");
        same(exitCode, "static void all(Context c)",
                "{OpenStart.markExited();if(DriveService.running()){c.stopService(newIntent(c,DriveService.class));}"
                + "c.stopService(newIntent().setClassName(c,\"com.zkerhub.link.readings.BackgroundWatch\"));"
                + "ChargeService.stop((ContextWrapper)c);ScreenCheck.get(c).off();QuickSession.shared().setHidden(false);QuickSession.shared().endSnooze();"
                + "OpenStart.clearStopped();"
                + "for(ActivityManager.AppTaskt:((ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE)).getAppTasks()){t.finishAndRemoveTask();}}");
        same(act, "private void exit()", "{AppExit.all(this);finish();}");
        eq(1, count(bare, "exit();"));
        // 9: Exit never starts the drive service: AppExit has no startService, and the hub's exit() does not call send
        check(!bare("AppExit").contains("startService") && !between(act, "private void exit()", "@Override\n    public void onRequestPermissionsResult").contains("send("), "Exit starts a service");
        // 10: no process kill anywhere in the app
        for (String f : new String[] {"SpeedLimitActivity", "DriveService", "SettingsActivity", "CorrectionsActivity", "OpenStart"}) {
            String c = bare(f);
            check(!c.contains("killProcess") && !c.contains("System.exit") && !c.contains("Runtime.getRuntime"), f + " ends the process");
        }
        // 10: the allowlist grew by exactly these members
        String allow = new String(Files.readAllBytes(probeDir.resolve("test/app-allowlist.txt")), StandardCharsets.UTF_8);
        for (String line : new String[] {"android/app/ActivityManager#getAppTasks", "android/app/ActivityManager$AppTask#finishAndRemoveTask",
                "android/content/ContextWrapper#stopService", "android/app/Activity#onStart"}) {
            eq(1, count(allow, "\n" + line + "\n") + count(allow, "\n" + line + " #"));
        }
        check(!allow.contains("killProcess") && !allow.contains("System#exit"), "no process kill on the allowlist");
        // brief 165: the allowlist is the 492 lines of the start-exit diff (485 before, 2 comment lines and these 5), and no kill member;
        // 0.8.9 merge: plus about-density's 7 (a comment and 6 members; its Activity#getSystemService is the one kept), 499;
        // brief 171 (S89a): plus a comment and 4 members (recreate, onSaveInstanceState, putDoubleArray, getDoubleArray), 504;
        // S124 step 1 merge: plus a comment and the Anim crossfade's two members (Activity#findViewById, ViewGroup#removeView), 507 (one comment line more than first counted)
        // free rail (builder 177): plus a comment and the 15 window-metrics, layer and rect members of the free area, 523 merged
        // S141 (sign-grow): plus Paint.Style#FILL_AND_STROKE and Typeface#create for the heavier number, 525 merged
        // guided setup (S150a): plus Activity#onBackPressed, for Back as Not now or Close, 526
        // merge rc-0102: the guided setup's onBackPressed and the one-look onBackPressed are the same entry, so 534 merged (not 535)
        // any-start (S186c): plus a comment and PowerManager#isInteractive, 536
        // S146 step 2 (builder 04): plus a comment and the 5 members of the settings frame (pane height, fade, layout params, bold), 531
        // merge ui-0110 (rc-0103b + ui-step2): both sides additions, one ScrollView#setVerticalFadingEdgeEnabled entry in common, 542
        // UI step 4 (builder 12): plus a comment and View#onAttachedToWindow and ViewGroup#setClipChildren, for the slider's bubble, 545
        // merge rc-0110: plus any-start's comment and PowerManager#isInteractive (S186c), 547
        eq(1, count(allow, "\nandroid/view/View#onAttachedToWindow\n"));
        eq(1, count(allow, "\nandroid/view/ViewGroup#setClipChildren\n"));
        // builder 07 (power-meters B-M1): 561 + a comment line and android/graphics/Canvas#drawArc (M8c, the sweep is arcs), 563
        // merge rc-0111: both sides additions (rc-0110 551 + ui-step7 comment and 9 members (the logo's Path and drawPath, the running-service list by name, the menu's scroll and its two bounds, the hub card's least height)), 561
        // merge rc-0124: both sides' additions (power-meters 563 + driver screen test (DD3, builder 03): a two-line comment and Display#getFlags, 3 lines), 566
        // merge rc-0125: plus power-float-controls C1a/C2b (a comment and 6 members: Context#startActivity, Intent#putExtra and getStringExtra, Activity#getIntent, setIntent and onNewIntent), 573
        // merge rc-0125 + settings-fit: plus F5h's comment and Rect#<init>, Paint#getTextBounds (Rect#height was already listed), 576
        // merge rc-0126: plus notification-missing N1 (the About notification readout: 15 lines, its reads, the focus override and their reasons), 591
        // hud-edge-glow B2: plus a comment and the four gradient members of the power edge glow (LinearGradient#<init>, Shader, Shader$TileMode#CLAMP, Paint#setShader) and the preview's two View hooks (onWindowVisibilityChanged, onDetachedFromWindow), 583
        // hud-signals-b1 (builder 02): plus a comment and 7 entries, the gradient fills of the turn-signal looks (D4a), 584
        // merge rc-0127: both sides, 598 (591 + B2's 7) + B1's 8 lines (a comment and 7 entries) less the 2 entries B2 already lists (Shader, Paint#setShader) = 604
        // notif-channel N2d: plus a comment and 1 member for the DEFAULT drive channel (enableVibration with its reason), 607
        // merge rc-0128 (power-colour): plus the one RadialGradient#<init> with its comment (power-bar D12a, the Stand out plate), 609
        // merge rc-0128 (map-redesign): plus map-ui's ScrollView#onMeasure (the editor panel's capped scroll), 610
        // merge rc-0129 (layout-boxes L3): plus DashPathEffect#<init>, Paint#setPathEffect and the PathEffect class, the dashed car boxes, 613
        // merge rc-0129 (quick-hub): plus a comment and six entries (View#setWillNotDraw, setPadding, setOnTouchListener, getDefaultSize, LayoutParams#height, TextView#setMaxLines), 620
        // home D-B (B3): plus a comment and three entries (Intent#parseUri, Activity#shouldShowRequestPermissionRationale, TextView#getVisibility), 624
        // fine-position F8: plus a comment and two entries (MotionEvent#getPointerId, findPointerIndex: the position control reads only its owner finger), 627 after the merge with home D-B; gear-tones G11a adds a comment and two entries (setOnAudioFocusChangeListener, the listener class), 630
        // ui-size (builder 22): plus a comment and nine entries (the Settings frame measures and fits itself: layout listeners, getHeight, measure, LayoutParams), 637; U22 adds a comment and GradientDrawable$Orientation, 639; merged with gear-tones G11a (+3, 642)
        // ui-audit U24b (builder 26): plus a comment and four entries (the styled default line under a slider's value), 647
        // sprint-overlay (builder 21): plus a comment and Activity#moveTaskToBack (Arm sends the task to the back), 649
        // sprint-looks S1 (builder-30): plus two comments, Typeface#createFromFile and Context#getFilesDir (the sprint clock's bundled font), 653
        // owner-list 7 Dec: plus a comment, View#getLeft and View#getRight (the one line under the tabs); both merged in rc-0174, 656
        // charge-tracker E2/E3b: File#listFiles, File#getName (the charge log's folder scan) and CarSensors#readFloat; merged with rc-0174, 659
        // charge-tracker E4: plus four comment lines and nine entries (the Open action, the last write, the device boot count for the status record with its ContentResolver, the time, the typed boxes), 671
        // speed-cameras S126c item 5: plus one comment line and seven TextToSpeech entries (optional spoken camera alert, default off, no permission), 679
        // home-cards HC10: plus one comment line and one entry (LinearLayout#setContentDescription, the Charging card's tap area), 681
        // home-cards HC18: plus one comment line and one entry (TextView#setSelected, the chosen quick choice), 683
        // charging-page 02: plus two comment lines and 13 entries (gzip streams, File#length, Character), 698
        // charging-page 10: plus one comment line and three entries (ValueAnimator#areAnimatorsEnabled, for "remove animations", and LayoutParams#bottomMargin, the "i" button), 702
        // charging-page 36: plus one entry (ViewConfiguration#getDoubleTapTimeout, the quick button's double tap), 703
        // day/night density fix + HUD rear car icon drawable: +1 DisplayMetrics#scaledDensity, +3 Context#getDrawable / Drawable#draw / Drawable#setBounds, 707
        // offline-maps & in-app-updater: +1 comment and 31 entries (zip pack extraction, SHA-256, Handler#post, ApkFileProvider, PackageManager#canRequestPackageInstalls), 739
        // release-1-1-1: plus one comment line and ListView#dispatchTouchEvent (the edit list's touch), 741
        // release-1-1-1 rework 08: plus one comment line, ActivityManager#getMemoryClass and Debug#getRuntimeStat (the room for another map), 744
        // release-1-1-1 brief 31: a blank line, two comment lines, Looper#isCurrentThread and WeakReference (made and read), 750
        eq(750, count(allow, "\n"));
        eq(1, count(allow, "\nandroid/view/Display#getFlags\n"));
        eq(1, count(allow, "\nandroid/app/Activity#getSystemService\n"));
        check(!allow.replaceAll("(?m)^#.*$", "").toLowerCase().contains("kill"), "a kill member on the allowlist");
        // brief 165: the Exit button's click handler calls exit() and nothing else; Settings only opens its screen
        same(act, "button(actions, \"Exit\", false, new Runnable()", "{@Overridepublicvoidrun(){exit();}}");
        // 7 Dec list d: the Settings button became the card's icon; its handler is the same two calls
        check(act.replaceAll("\\s+", "").contains("c.id==SettingsPages.CARD_SPEED){returnnewRunnable(){@Overridepublicvoidrun(){prefs.setSettingsPage(SettingsPages.speedPage(prefs.settingsPage()));startActivity(newIntent(SpeedLimitActivity.this,SettingsActivity.class));}};}"),
                "the Speed limit icon only opens Settings");
        // brief 165: the stop flag is cleared in exit() only: one call in all app source, none in a refresh, a service or the engine
        int clears = 0;
        int flagWrites = 0;
        try (java.util.stream.Stream<Path> files = Files.list(probeDir.resolve("src/com/zkerhub/link/app"))) {
            for (Path p : (Iterable<Path>) files::iterator) {
                String name = p.getFileName().toString();
                String c = bare(name.substring(0, name.length() - ".java".length()));
                clears += count(c, "clearStopped(");
                flagWrites += writes(c, "stopped");
                if (!name.equals("AppExit.java")) {
                    eq(0, count(c, "OpenStart.clearStopped("));
                }
            }
        }
        // S186c: opened() no longer clears (nothing but sleep and Exit does): the definition, onSleep() and Exit's call; the writes stay two
        eq(3, clears);
        eq(2, flagWrites);
        same(code("OpenStart"), "void opened()", "{if(away){away=false;return;}attempts=1;overlayRetried=false;locationRetried=false;front=true;}");
        same(code("OpenStart"), "static void onSleep()", "{clearStopped();SprintSession.sleeping();}");
        eq(1, count(bare("AppExit"), "OpenStart.clearStopped();"));
        same(code("OpenStart"), "static void clearStopped()", "{stopped=false;}");
        same(code("OpenStart"), "static void markStopped()", "{stopped=true;}");
        // brief 165: every write to screenShown, recreated and trip, and the bodies that hold them
        eq(1, writes(bare, "screenShown"));
        eq(2, writes(bare, "recreated"));
        eq(4, writes(bare, "trip"));
        eq(3, count(bare, "screenShown"));
        eq(4, count(bare, "recreated"));
        eq(6, count(bare, "trip"));
        same(act, "protected void onDestroy()", "{player.stopPreview();super.onDestroy();}");
        same(code("OpenStart"), "static boolean cameToFront(", "{return!(hadSavedState&&processShowedScreen);}");
        // 12: Exit code uses no number above 8 and no colour
        String exit = between(act, "private void exit()", "@Override\n    public void onRequestPermissionsResult") + exitCode;
        check(!Pattern.compile("\\b(?:[9]|[1-9][0-9]+)\\b").matcher(exit.replaceAll("\"[^\"]*\"", "\"\"")).find(), "a number above 8 in Exit");
        check(!exit.contains("Color.") && !exit.contains("0x"), "Exit has no colour");
    }

    /** Assignments to a name (not comparisons). */
    private static int writes(String s, String name) {
        int n = 0;
        Matcher m = Pattern.compile("\\b" + name + "\\s*=[^=]").matcher(s);
        while (m.find()) {
            n++;
        }
        return n;
    }

    private static String between(String s, String from, String to) {
        int a = s.indexOf(from);
        check(a >= 0, "no " + from);
        int b = s.indexOf(to, a);
        check(b > a, "no " + to + " after " + from);
        return s.substring(a, b);
    }

    static void folderContrast() throws Exception {
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            int ink = (Integer) field("Theme", "pageInk");
            int muted = (Integer) field("Theme", "pageMuted");
            int chosen = (Integer) field("Theme", "tabChosen");
            int rest = (Integer) field("Theme", "tabRest");
            int line = (Integer) field("Theme", "folderLine");
            double a = SettingsTests.contrast(ink, chosen);
            double b = SettingsTests.contrast(muted, rest);
            double c = SettingsTests.contrast(line, (Integer) field("Theme", "surface"));
            double d = SettingsTests.contrast(line, (Integer) field("Theme", "pageBg"));
            System.out.println((night ? "night" : "day") + " tab contrast: chosen label " + String.format("%.2f", a) + ", rest label "
                    + String.format("%.2f", b) + ", border on panel " + String.format("%.2f", c) + ", border on page " + String.format("%.2f", d));
            check(a >= Theme.CONTRAST_MIN && b >= Theme.CONTRAST_MIN, "a tab label is under 4.5:1");
            check(c >= Theme.CONTROL_CONTRAST_MIN && d >= Theme.CONTROL_CONTRAST_MIN, "the border is under 3:1");
        }
        Theme.apply(false);
    }

    static void previewLabel() throws Exception {
        eq("▶ Preview 12 s", statics("Ui", "previewLabel", 12));
        for (String f : new String[] {"SettingsActivity", "VisualPage"}) {
            check(!code(f).contains("Preview 5 s") && !code(f).matches("(?s).*\"▶ Preview \\d+ s\".*"), f + " spells out the preview time");
        }
        check(code("SettingsActivity").contains("Ui.previewLabel(") && code("VisualPage").contains("Ui.previewLabel("), "both buttons use the one label");
    }

    static void undoWindow() throws Exception {
        String w = bare("Widgets");
        String set = w.substring(w.indexOf("void set(long"));
        set = set.substring(0, set.indexOf('}') + 1);
        check(set.contains("keepUndo()"), "every new value starts the Undo window again: " + set);
        check(!set.contains("changing("), "a move does not make an entry");
        String keep = w.substring(w.indexOf("void keepUndo()"));
        keep = keep.substring(0, keep.indexOf("\n    }\n"));
        check(keep.contains("series.change()") && w.contains("Anim.after(Theme.Timing.TOAST, hideBar)") , "the window is the toast time: " + keep);
    }

    static void noHyphens() throws Exception {
        String ui = bare("Ui");
        String text = ui.substring(ui.indexOf("static TextView text("));
        text = text.substring(0, text.indexOf("\n    }\n"));
        check(text.contains("setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)"), "Ui.text turns hyphenation off: " + text);
        // The call is already allowed on TextView, so the allowlist took no new entry for it
        String allow = new String(Files.readAllBytes(probeDir.resolve("test/app-allowlist.txt")), StandardCharsets.UTF_8);
        check(allow.contains("android/widget/TextView#setHyphenationFrequency"), "the allowlist has the call");
        // The slider's slop call is the one new entry, with its reason in the line above
        int at = allow.indexOf("android/view/ViewConfiguration#getScaledTouchSlop");
        check(at > 0 && allow.lastIndexOf("# Brief 118:", at) > allow.lastIndexOf("\n\n", at), "the new allowlist entry has a reason");
    }

    static void gridRestarts() throws Exception {
        String act = code("SettingsActivity");
        String grid = act.substring(act.indexOf("widgets.choiceThen(\"Sound\""));
        grid = grid.substring(0, grid.indexOf("}));"));
        check(grid.contains("player.previewAgain()") && !grid.contains("player.preview()"), "a tap restarts the preview: " + grid);
        String sequencer = bare("ChimeSequencer");
        String again = sequencer.substring(sequencer.indexOf("boolean previewAgain("));
        again = again.substring(0, again.indexOf("\n    }\n"));
        check(again.contains("stopPreview()") && again.indexOf("stopPreview()") < again.indexOf("preview(volumePct"), "it stops, then starts: " + again);
    }

    /* ------------------------------------------------------------------ S124 step 1: tokens */

    static void spacingScale() throws Exception {
        int[] steps = {4, 8, 12, 16, 24, 32};
        String[] names = {"SPACE_XS_DP", "SPACE_S_DP", "SPACE_M_DP", "SPACE_L_DP", "SPACE_XL_DP", "SPACE_XXL_DP"};
        for (int i = 0; i < names.length; i++) {
            eq(steps[i], field("Theme", names[i]));
        }
        eq(48, field("Theme", "TOUCH_FLOOR_DP"));
        eq(56, field("Theme", "TOUCH_MIN_DP"));
        eq(64, field("Theme", "TOUCH_COMFORT_DP"));
        eq(8, field("Theme", "RADIUS_S_DP"));
        eq(16, field("Theme", "RADIUS_M_DP"));
        eq(12, field("Theme", "CARD_PAD_DP"));
        eq(field("Theme", "TARGET_GAP_DP"), field("Theme", "CARD_PAD_DP"));
        eq(12, field("Theme", "PAGE_GAP_DP"));
        // The gaps, insets and radii that were already on the scale are the scale's names now
        eq(field("Theme", "SPACE_S_DP"), field("Theme", "GAP_DP"));
        eq(field("Theme", "SPACE_M_DP"), field("Theme", "TARGET_GAP_DP"));
        eq(field("Theme", "SPACE_L_DP"), field("Theme", "BUTTON_PAD_DP"));
        eq(field("Theme", "SPACE_XL_DP"), field("Theme", "PAGE_PAD_DP"));
        eq(field("Theme", "RADIUS_M_DP"), field("Theme", "RAIL_RADIUS_DP"));
        eq(field("Theme", "RADIUS_M_DP"), field("Theme", "FOLDER_RADIUS_DP"));
        eq(field("Theme", "SPACE_M_DP"), field("Theme", "FOLDER_INSET_DP"));
        eq(field("Theme", "SPACE_XL_DP"), field("Theme", "FOLDER_TAB_PAD_DP"));
        String ui = bare("Ui");
        check(ui.contains("Theme.APP_CARD_PAD_DP"), "a row card pads by APP_CARD_PAD_DP (SS5)");
        check(ui.contains("setCornerRadius(dpk(c, Theme.RADIUS_M_DP))"), "a button and a card are rounded by RADIUS_M_DP");
    }

    static void controlEdge() throws Exception {
        eq(1, field("Theme", "CONTROL_EDGE_DP"));
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            for (int under : new int[] {Theme.surface, Theme.pageBg}) {
                double ratio = SettingsTests.contrast(Theme.control, under);
                check(ratio >= Theme.CONTROL_CONTRAST_MIN, (night ? "night" : "day") + " control edge on " + Integer.toHexString(under)
                        + " is only " + String.format("%.2f", ratio));
            }
        }
        Theme.apply(false);
        String ui = bare("Ui");
        check(ui.contains("static GradientDrawable edged(Context c, int fill)") && ui.contains("Theme.CONTROL_EDGE_DP") && ui.contains("Theme.control"),
                "one edged box, a CONTROL_EDGE_DP stroke in the control colour");
        String button = ui.substring(ui.indexOf("static TextView button("), ui.indexOf("static void enable("));
        check(button.contains("face(c, rest, overlay)") && button.contains("face(ctx, pressed, overlay)") && button.contains("face(ctx, rest, overlay)")
                && ui.contains("return overlay ? edged(c, fill) : appEdged(c, fill);") && ui.contains("new LayerDrawable(new Drawable[] {edged(c, fill, edge, edgeDp)})")
                && ui.contains("return appEdged(c, fill, Theme.control);") && ui.contains("return edged(c, fill, Theme.control);"),
                "a button has the edge at rest and while pressed");
        String mark = ui.substring(ui.indexOf("static void mark("), ui.indexOf("static LinearLayout row("));
        check(mark.contains("appEdged(c, on ? Theme.accent : Theme.raised)"), "a chosen or idle option keeps the edge");
        // The position control's arrows draw their own edged face: the control edge at rest, the accent ring pressed
        String padSrc = bare("PositionPad").replaceAll("\s+", "");
        check(padSrc.contains("d.setStroke(Ui.dp(context,pressed?Theme.POS_RING_DP:Theme.CONTROL_EDGE_DP),pressed?Theme.accent:Theme.control);"), "the pad's arrows are edged");
        for (String chips : new String[] {"Widgets"}) {
            String src = bare(chips);
            check(src.contains("Ui.appEdged(context, Theme.line)") && src.contains("Ui.appEdged(context, Theme.raised)"), chips + " chips are edged");
            check(!src.contains("Ui.box(context, Theme.raised)") && !src.contains("Ui.box(context, Theme.line)"), chips + " has no un-edged chip");
        }
    }

    static void themeCrossfade() throws Exception {
        eq(250L, field("Theme", "THEME_FADE_MS"));
        eq(field("Theme", "THEME_FADE_MS"), Theme.Timing.valueOf("THEME_FADE").ms);
        final long[] now = {1000};
        Anim.Clock clock = new Anim.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        };
        Class<?> cls = Class.forName(PKG + "Anim$Crossfade");
        java.lang.reflect.Constructor<?> ctor = cls.getDeclaredConstructor(Anim.Clock.class);
        ctor.setAccessible(true);
        Object fade = ctor.newInstance(clock);
        eq(1f, invoke(fade, cls, "alpha"));
        eq(true, invoke(fade, cls, "active"));
        now[0] += Theme.THEME_FADE_MS / 2;
        eq(0.5f, invoke(fade, cls, "alpha"));
        now[0] += Theme.THEME_FADE_MS / 2;
        eq(0f, invoke(fade, cls, "alpha"));
        eq(false, invoke(fade, cls, "active"));
        now[0] += Theme.THEME_FADE_MS;
        eq(0f, invoke(fade, cls, "alpha"));
        // The helper runs the rebuild between the snapshot and the fade, and every live switch goes through it
        String anim = bare("Anim");
        check(anim.contains("static void crossfade(Activity") && anim.contains("rebuild.run()") && anim.contains("new Crossfade(")
                && anim.indexOf("rebuild.run()") < anim.indexOf("new Crossfade("), "Anim.crossfade rebuilds, then fades the old picture out");
        check(anim.contains("Theme.Timing.THEME_FADE"), "the fade length is the Theme timing");
        // S89b: a day or night switch recreates the screens (S89a), so only the remaining crossfade, the rail opacity change, is checked
        String limit = code("SpeedLimitActivity");
        String follow = limit.substring(limit.indexOf("private void followTheme()"), limit.indexOf("private void refresh()"));
        check(follow.contains("o.opacity != opacity") && follow.contains("Anim.crossfade(this,") && follow.contains("buildPage()")
                && follow.indexOf("o.opacity != opacity") < follow.indexOf("Anim.crossfade(this,"), "Speed Limit: an opacity change crossfades");
        check(follow.contains("recreate();"), "Speed Limit: a day or night change recreates (S89b)");
    }

    static void railSignFace() throws Exception {
        Theme.apply(false);
        eq(0xFFFFFFFF, field("Theme", "railSignFace"));
        Theme.apply(true);
        int dimmed = (Integer) field("Theme", "railSignFace");
        check(dimmed != Theme.signFace, "at night the rail face is not the white sign face");
        check(SettingsTests.contrast(dimmed, 0xFF000000) < SettingsTests.contrast(Theme.signFace, 0xFF000000), "and it is dimmer");
        eq(0xFFE6E9EC, dimmed);
        // The rail's colours use it when the face is not picked, the HUD never does, a picked face is left alone
        eq(dimmed, SignRenderer.faceColour(false, false));
        eq(Theme.signFace, SignRenderer.faceColour(false, true));
        eq(Theme.hudFace, SignRenderer.faceColour(true, false));
        eq(Theme.hudFace, SignRenderer.faceColour(true, true));
        eq(dimmed, SignRenderer.palette(false)[0]);
        eq(Theme.hudFace, SignRenderer.palette(true)[0]);
        Theme.apply(false);
        eq(Theme.hudFace, SignRenderer.palette(true)[0]);
        // The number and the edited mark are still 4.5:1 on the dimmed face
        Theme.apply(true);
        check(SettingsTests.contrast(Theme.signInk, dimmed) >= Theme.CONTRAST_MIN, "the number on the dimmed face");
        check(SettingsTests.contrast(Theme.signEdited, dimmed) >= Theme.CONTRAST_MIN, "the edited mark on the dimmed face");
        boolean listed = false;
        for (int[] p : Theme.textPairs()) {
            listed |= p[1] == dimmed;
        }
        check(listed, "the dimmed face is in the text-contrast pairs");
        Theme.apply(false);
        // Only the paint of the screen look reads it
        String sign = bare("SignRenderer");
        check(sign.contains("static int faceColour(boolean hud, boolean picked)") && sign.contains("Theme.railSignFace"), "one place picks the face");
        for (String f : new String[] {"HudView", "RailView", "PreviewTile", "HudWindow"}) {
            check(!bare(f).contains("railSignFace"), f + " does not name the rail face itself");
        }
    }

    /* ------------------------------------------------------------------ layout */

    static void layout() throws Exception {
        String act = code("SettingsActivity");
        check(act.contains("previewColumn") || act.contains("preview column"), "a preview column");
        check(act.contains("new PreviewTile(") || code("VisualPage").contains("PreviewTile"), "the column shows the look's sign");
        check(act.contains("new NavIcon("), "nav buttons carry an icon");
        check(code("Widgets").contains("Ui.card("), "rows are bordered cards");
        check(bare("Ui").contains("setStroke(") && bare("Ui").contains("Theme.CARD_BORDER_DP"), "a 1 px border from Theme");
        eq(1, field("Theme", "CARD_BORDER_DP"));
        check(!source("SettingsActivity").contains("Developer"), "no Developer page");
        check(bare("NavIcon").contains("extends View"), "the icon is drawn");
    }

    /* ------------------------------------------------------------------ S146 step 2: the frame */

    static void frameWidths() {
        eq(232, PageFrame.navWidthDp(1000, 100));    // 15 % is 150: raised to the least
        eq(288, PageFrame.navWidthDp(2133, 100));    // 15 % is 320: cut to the most
        eq(240, PageFrame.navWidthDp(1600, 100));    // 15 % is 240: as is
        eq(288, PageFrame.navWidthDp(1600, 130));    // above text 1.15 the most
        eq(240, PageFrame.navWidthDp(1600, 115));    // 1.15 itself is not above it
        eq(320, PageFrame.previewWidthDp(1000));
        eq(440, PageFrame.previewWidthDp(2133));
        eq(384, PageFrame.previewWidthDp(1600));
        // the room is the window less 2 x the page padding, the menu and its gutter
        eq(2133 - 48 - 288 - 24, PageFrame.regionDp(2133, 100));
    }

    static void frameRowCaps() {
        eq(1040, PageFrame.rowMaxDp(PageFrame.PLAIN, 100));
        eq(1352, PageFrame.rowMaxDp(PageFrame.PLAIN, 130));
        eq(1055, PageFrame.rowMaxDp(PageFrame.PREVIEW, 100));
        eq(890, PageFrame.rowMaxDp(PageFrame.HUD, 100));
        eq(890, PageFrame.rowMaxDp(PageFrame.HUD, 130));
        // a plain page keeps its rows to the cap, left-aligned in a pane that is wider
        eq(1040, PageFrame.settingsWidthDp(2133, 100, PageFrame.PLAIN, false));
        eq(PageFrame.regionDp(2133, 100), PageFrame.settingsWidthDp(2133, 100, PageFrame.PLAIN, true));
        // a preview page: the settings, the gutter and the preview add up to the region
        for (int kind : new int[] {PageFrame.PREVIEW, PageFrame.HUD}) {
            for (int fontPct : new int[] {100, 130}) {
                for (boolean two : new boolean[] {false, true}) {
                    int set = PageFrame.settingsWidthDp(2133, fontPct, kind, two);
                    int prev = PageFrame.previewColumnDp(2133, fontPct, kind, two);
                    eq(PageFrame.regionDp(2133, fontPct), set + prev + 16);
                    check(prev >= PageFrame.previewWidthDp(2133) - 1, "the preview keeps its least width: " + prev);
                }
            }
        }
        // the layout page takes the whole room
        eq(PageFrame.regionDp(2133, 100), PageFrame.settingsWidthDp(2133, 100, PageFrame.FULL, false));
        eq(PageFrame.FULL, PageFrame.kindOf(SettingsPages.LAYOUT));
        eq(PageFrame.HUD, PageFrame.kindOf(SettingsPages.SPEED_HUD));
        eq(PageFrame.PLAIN, PageFrame.kindOf(SettingsPages.DISPLAY_HUD));
        eq(PageFrame.PLAIN, PageFrame.kindOf(SettingsPages.CHIME));
        for (String name : new String[] {"Sign", "Edge"}) {
            eq(PageFrame.PREVIEW, PageFrame.kindOf(at(name)));
        }
        // two columns and the gutter between them fill the settings
        eq(502, PageFrame.columnWidthDp(1020, true));
        eq(1020, PageFrame.columnWidthDp(1020, false));
    }

    private static String cols(int[] column) {
        StringBuilder s = new StringBuilder();
        for (int c : column) {
            s.append(c);
        }
        return s.toString();
    }

    static void frameColumns() {
        boolean[] none = new boolean[5];
        // fits: one column (5 x 100 and 4 gaps of 10 is 540)
        eq("00000", cols(PageFrame.columns(new int[] {100, 100, 100, 100, 100}, none, 10, 540)));
        // one pixel short: 2 + 3 and 3 + 2 are equally tall, so the earlier cut, order kept
        eq("00111", cols(PageFrame.columns(new int[] {100, 100, 100, 100, 100}, none, 10, 539)));
        eq("01111", cols(PageFrame.columns(new int[] {500, 100, 100, 100, 100}, none, 10, 600)));
        // a joined block never starts the second column
        eq("0001", cols(PageFrame.columns(new int[] {100, 100, 100, 300}, new boolean[] {false, true, true, false}, 10, 500)));
        // one group cannot be cut: it stays in one column, which then scrolls
        eq("000", cols(PageFrame.columns(new int[] {400, 400, 400}, new boolean[] {false, true, true}, 10, 500)));
        // a cut is made when it shortens the taller column at all, even if two columns still scroll (then the pane scrolls with the fade)
        eq("01", cols(PageFrame.columns(new int[] {900, 10}, new boolean[] {false, false}, 10, 500)));
        eq("", cols(PageFrame.columns(new int[0], new boolean[0], 10, 500)));
        // deterministic: no memory of an earlier call
        int[] h = {120, 90, 300, 80, 80, 140};
        boolean[] j = {false, false, false, true, false, false};
        String first = cols(PageFrame.columns(h, j, 12, 500));
        eq(first, cols(PageFrame.columns(h, j, 12, 500)));
        int cut = first.indexOf('1');
        check(cut < 0 || !j[cut], "never cut at a joined block: " + first);
        check(!first.contains("10"), "the order is kept: " + first);
        // scrolls: the taller column against the body
        eq(Boolean.FALSE, PageFrame.scrolls(new int[] {100, 100}, new int[] {0, 1}, 10, 100));
        eq(Boolean.TRUE, PageFrame.scrolls(new int[] {100, 100}, new int[] {0, 0}, 10, 200));
        eq(Boolean.FALSE, PageFrame.scrolls(new int[] {100, 100}, new int[] {0, 0}, 10, 210));
    }

    static void frameDecidedOnce() throws Exception {
        String act = bare("SettingsActivity");
        eq(1, count(act, "shape(true)"));
        // once when a page opens; rows that appear or vanish (SS4: resplit) decide again at once, in the same call (D26 fault 1)
        eq(1, count(act, "settle();"));
        // shape(true) is reached only from the runnable that settle posts, so a row that grows later never changes the columns
        int settle = act.indexOf("private void settle()");
        int end = act.indexOf("private LinearLayout navColumn()");
        check(settle > 0 && end > settle && act.substring(settle, end).contains("shape(true)"), "the one place the second column is made");
        check(act.substring(settle, end).contains("scroll.post("), "after the page is laid out");
        // F4a attack 1, 3: the heights are those the rows have at the two-column width (measured there), and the split is made again only when the window's size changes (reflow)
        String settleBody = act.substring(settle, end);
        check(settleBody.contains("v.measure(View.MeasureSpec.makeMeasureSpec(widthPx, Theme.MEASURE_EXACTLY), View.MeasureSpec.makeMeasureSpec(0, Theme.MEASURE_UNSPECIFIED));")
                && settleBody.contains("return v.getMeasuredHeight();"), "from the heights the rows have at the width they are given");
        check(settleBody.contains("PageFrame.placeShown(shown, two[PageGeometry.COLUMNS], Ui.dp(this, two[PageGeometry.COLUMN]), new PageFrame.HeightAt() {"), "given the geometry's two-column width, over the rows that are shown");
        eq(3, count(settleBody, "split();")); // settle, resplit, reflow
        // the activity only forwards: the one call to the rule, with the page's own height (the rule itself is run in frameSettle)
        check(settleBody.contains("}, joins, gap, scroll.getHeight());"), "the rule gets the groups the page recorded, and the pane's own height");
        eq(1, count(settleBody, "PageFrame.placeShown("));
        eq(1, count(settleBody, "getHeight()"));
        eq(1, count(settleBody, "joins"));
        check(!settleBody.contains("nCopies") && !settleBody.contains("PREVIEW") && !settleBody.contains(" / 2"), "no other source for the split");
        // the pane is one scroll view round both columns, with the fade; the menu has its own
        check(act.contains("pane.addView(columns)") && act.contains("scroll.addView(pane)"), "one pane scrolls");
        check(act.contains("setVerticalFadingEdgeEnabled(true)"), "with the fade");
        check(act.contains("navBox.addView(navColumn(), navAt())") && act.contains("navScroll.setVerticalFadingEdgeEnabled(true)")
                && act.contains("navScroll.addView(list)"), "the menu's list scrolls on its own, with the fade");
        check(act.contains("Recreate.page(kept"), "a recreate restores the page it had");
    }

    static void frameOpenPage() throws Exception {
        for (int i = 0; i < SettingsPages.KEYS.length; i++) {
            eq(i, PageFrame.pageNamed(SettingsPages.KEYS[i]));
        }
        eq(0, PageFrame.pageNamed(null));
        eq(0, PageFrame.pageNamed(""));
        eq(0, PageFrame.pageNamed("Cameras"));
        eq("s_page", SettingsCodec.SETTINGS_PAGE);
        check(PageFrame.pageKey(0).equals(SettingsPages.KEYS[0]) && !PageFrame.pageKey(0).equals(PageFrame.pageKey(1)), "each page has its own stored name");
        for (int i = 0; i < SettingsPages.NAMES.length; i++) {
            eq(i, PageFrame.pageNamed(PageFrame.pageKey(i)));
        }
        check(bare("AppPrefs").contains("putString(SettingsCodec.SETTINGS_PAGE, PageFrame.pageKey(page))"), "the page is stored under its own name");
        String act = bare("SettingsActivity");
        check(act.contains("prefs.setSettingsPage(page)"), "opening a page stores it");
        check(act.contains("kept == null ? prefs.settingsPage()"), "a fresh start opens the stored page");
        // the key is not a setting: no Reset and no section owns it
        for (String k : SettingsCodec.RESET_KEYS) {
            check(!k.equals(SettingsCodec.SETTINGS_PAGE), "Reset all leaves the open page alone");
        }
        for (int p = 0; p < SettingsPages.NAMES.length; p++) {
            for (String k : SectionKeys.of(p)) {
                check(!k.equals(SettingsCodec.SETTINGS_PAGE), "no section owns the open page");
            }
        }
        check(!bare("PageFrame").matches("(?s).*page\\s*==\\s*[0-9].*"), "no numeric page literal");
    }

    static void frameGroupsAndPreview() throws Exception {
        String act = bare("SettingsActivity");
        eq(11, count(act, "join(widgets."));   // GPS fallback and its Switch to GPS after, margin, the Rising volume card, joinWhen, the quick items (one in a loop), the Pedals group, the three About developer switches
        check(count(code("SettingsActivity"), "join(widgets.dependent(widgets.sliderCard(\"Rising volume\"") == 1 && code("SettingsActivity").indexOf("widgets.spec(\"Full at +\"") > code("SettingsActivity").indexOf("join(widgets.dependent(widgets.sliderCard(\"Rising volume\""),
                "the Rising volume card, with its three sliders, follows its switch");
        check(PageFrame.hasPreview(at("Sign")) && PageFrame.hasPreview(at("Edge")) && PageFrame.hasPreview(SettingsPages.RAIL) && PageFrame.hasPreview(SettingsPages.SPEED_HUD),
                "the look, rail and Speed limit's HUD have a preview");
        for (int p : new int[] {SettingsPages.SOURCES, SettingsPages.OVER, SettingsPages.CHIME, SettingsPages.QUICK, SettingsPages.DISPLAY_HUD,
                SettingsPages.LAYOUT, SettingsPages.ABOUT}) {
            check(!PageFrame.hasPreview(p), "no preview on page " + SettingsPages.NAMES[p]);
        }
        // the Reset button is in the top bar, and the preview column holds none
        int reset = act.indexOf("resetSection = Ui.button(");
        check(reset > act.indexOf("LinearLayout top = Ui.row(this)") && reset < act.indexOf("root.addView(header)"), "Reset section is in the top bar");
        int pc = act.indexOf("private ScrollView previewColumn()");
        check(pc > 0 && !act.substring(pc, act.indexOf("private void resetSection()")).contains("resetSection"), "the preview column has no Reset");
    }

    static void frameNav() throws Exception {
        String act = bare("SettingsActivity");
        int mark = act.indexOf("private void markNav(");
        String body = act.substring(mark, act.indexOf("private ScrollView previewColumn()"));
        // the item's look is what PageFrame.paintNav says (run below); the activity only forwards each part to its views, once
        check(body.contains("PageFrame.paintNav(") && body.contains("b.setTextColor(colour)") && body.contains("icon.colour(colour)")
                && body.contains("b.setBackground(Ui.insetBox(SettingsActivity.this, colour, navFillInset()))") && body.contains("b.setTypeface(heavy ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT)")
                && body.contains("bar.setBackground(Ui.box(SettingsActivity.this, colour))") && body.contains("bar.setVisibility(shown ? View.VISIBLE : View.INVISIBLE)"),
                "each part of the item goes to its view as given");
        eq(1, count(body, "setTextColor("));
        eq(1, count(body, ".colour("));
        eq(2, count(body, "setBackground("));
        check(!act.contains("Theme.onAccent"), "the nav never draws white on the raised fill");
        // The menu draws only in the colours the contrast checks below read: no other Theme colour in its code
        String nav = act.substring(act.indexOf("private LinearLayout navColumn()"), act.indexOf("private void markNav("));
        check(!nav.contains("setTextColor(") && !nav.contains(".colour(") && !nav.contains("navInk(") && !nav.contains("navBar("), "the item is coloured only in markNav");
        eq(1, count(nav, "Theme.line"));   // the pressed fill
        check(!nav.contains("Theme.pageInk") && !nav.contains("Theme.pageMuted") && !nav.contains("Theme.accent") && !nav.contains("Theme.raised"),
                "no other colour in the menu code");
        check(act.contains("Theme.NAV_INDICATOR_W_DP") && act.contains("Theme.NAV_INDICATOR_H_DP") && act.contains("Theme.NAV_LABEL_X_DP")
                && act.contains("Theme.NAV_ICON_X_DP"), "the bar and the icon and label positions are tokens");
        eq(4, field("Theme", "NAV_INDICATOR_W_DP"));
        eq(40, field("Theme", "NAV_INDICATOR_H_DP"));
        eq(56, field("Theme", "NAV_LABEL_X_DP"));
        eq(16, field("Theme", "NAV_ICON_X_DP"));
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            String m = night ? "night" : "day";
            // the exact colours: ink is the page ink, the open fill is raised, the others have none, the bar is the accent
            eq(Theme.pageInk, PageFrame.navInk());
            eq(Theme.raised, PageFrame.navFill(true));
            eq(0, PageFrame.navFill(false));
            eq(Theme.accent, PageFrame.navBar());
            check(SettingsTests.contrast(PageFrame.navInk(), PageFrame.navFill(true)) >= Theme.CONTRAST_MIN, m + " the open item's ink on its fill");
            check(SettingsTests.contrast(PageFrame.navInk(), Theme.pageBg) >= Theme.CONTRAST_MIN, m + " an item's ink on the page");
            check(SettingsTests.contrast(PageFrame.navBar(), Theme.pageBg) >= Theme.CONTROL_CONTRAST_MIN, m + " the bar on the page");
            check(SettingsTests.contrast(PageFrame.navBar(), PageFrame.navFill(true)) >= Theme.CONTROL_CONTRAST_MIN, m + " the bar on the open item's fill");
        }
        Theme.apply(false);
    }

    static void frameJoinsAndDrive() throws Exception {
        // the page's recorded groups reach the rule: a joined view is never where the second column starts
        List<Boolean> joins = Arrays.asList(false, true, true, false);
        eq("0001", cols(PageFrame.columnsFor(new int[] {100, 100, 100, 300}, joins, 10, 500)));
        eq("0000", cols(PageFrame.columnsFor(new int[] {100, 100, 100, 100}, Arrays.asList(false, true, true, true), 10, 300)));
        eq("0011", cols(PageFrame.columnsFor(new int[] {200, 100, 100, 100}, Arrays.asList(false, false, false, false), 10, 400)));
        // the same heights with the groups dropped would cut inside the group
        check(!cols(PageFrame.columnsFor(new int[] {100, 100, 100, 100}, Arrays.asList(false, true, true, true), 10, 300)).contains("1"),
                "one group of four is not cut");
        // the stored open page never re-applies the drive (like the edits counter and the rail's list)
        check(!DriveService.isSetting(SettingsCodec.SETTINGS_PAGE), "the open page is not a setting");
        check(DriveService.isSetting(SettingsCodec.MARGIN) && DriveService.isSetting(SettingsCodec.RAIL_EXPANDED) && DriveService.isSetting(AppPrefs.EDITS_REV),
                "every other key still reaches the drive");
    }

    /** The index of the page with this name: pages are found by name, so a new page cannot shift a test onto another (S124c). */
    private static int at(String name) {
        int i = Arrays.asList(SettingsPages.NAMES).indexOf(name);
        check(i >= 0, "no page named " + name);
        return i;
    }

    /* ------------------------------------------------------------------ S124c: Sign, Edge and Colours, and the S121 grid */

    private static final String[] LOOK_FIELDS = {"colour", "motion", "edge", "where", "style", "strength", "edgeColour", "size", "signPct", "numberPct", "glow", "border", "blink"};

    /** A look with every field off its default, so a Reset shows which fields it put back. */
    private static WarningLook moved() {
        return WarningLook.builder().colour(WarningLook.Colour.INVERTED).motion(WarningLook.Motion.SHAKE).edge(true).where(WarningLook.Where.DRIVER)
                .style(WarningLook.Style.OUTLINE).strength(60).edgeColour(WarningLook.EdgeColour.BLUE).size(WarningLook.Size.BOTH).signPct(110).numberPct(120).glow(false)
                .border(true).blink(true).build();
    }

    static void lookFields() throws Exception {
        // Every look field belongs to exactly one page
        java.util.List<String> seen = new ArrayList<>();
        for (String name : new String[] {"Sign", "Edge"}) {
            seen.addAll(Arrays.asList(SectionKeys.fieldsOf(at(name))));
        }
        eq(new HashSet<>(Arrays.asList(LOOK_FIELDS)), new HashSet<>(seen));
        eq(LOOK_FIELDS.length, seen.size());
        for (int p = 0; p < SettingsPages.NAMES.length; p++) {
            check(SettingsPages.isLook(p) || SectionKeys.fieldsOf(p).length == 0, "only the look pages have look fields: " + SettingsPages.NAMES[p]);
        }
        // Row 21: Reset on one page puts back only that page's fields, in each look while the HUD has its own (the HUD look differs from the screen look)
        WarningLook m = moved();
        WarningLook h = WarningLook.builder().colour(WarningLook.Colour.AMBER_RED).motion(WarningLook.Motion.NONE).edge(true).where(WarningLook.Where.TOP)
                .style(WarningLook.Style.BAND).strength(30).edgeColour(WarningLook.EdgeColour.WHITE).size(WarningLook.Size.NUMBER).signPct(115).numberPct(125).glow(false)
                .border(true).blink(true).build();
        for (String f : LOOK_FIELDS) {
            check(!Looks.encode(Looks.withDefaults(m, new String[] {f})).equals(Looks.encode(m)), "the screen look is off its default in " + f);
            check(!Looks.encode(Looks.withDefaults(h, new String[] {f})).equals(Looks.encode(h)), "the HUD look is off its default in " + f);
        }
        Map<String, Object> stored = new HashMap<>();
        stored.put(SettingsCodec.LOOK_SCREEN, Looks.encode(m));
        stored.put(SettingsCodec.LOOK_HUD, Looks.encode(h));
        stored.put(SettingsCodec.LOOK_SAME, false);
        for (int p = 0; p < SettingsPages.NAMES.length; p++) {
            String name = SettingsPages.NAMES[p];
            Map<String, Object> w = SectionKeys.lookWrites(p, stored);
            if (SectionKeys.fieldsOf(p).length == 0) {
                eq(0, w.size());
                continue;
            }
            check(!w.containsKey(SettingsCodec.LOOK_SAME) && !w.containsKey(SettingsCodec.LOOK_OWN), name + " leaves Same and the saved looks");
            eq(Looks.encode(Looks.withDefaults(m, SectionKeys.fieldsOf(p))), Looks.encode(Looks.decode((String) w.get(SettingsCodec.LOOK_SCREEN))));
            eq(Looks.encode(Looks.withDefaults(h, SectionKeys.fieldsOf(p))), Looks.encode(Looks.decode((String) w.get(SettingsCodec.LOOK_HUD))));
        }
        // The Colours page is gone (its saved looks are on Sign): the old name opens Sign, and no page has a look field but Sign and Edge
        eq(SettingsPages.SIGN, PageFrame.pageNamed("Colours"));
        // The Sign page's Reset puts the colour back with the sign, and leaves the edge as it was
        WarningLook sign = Looks.decode((String) SectionKeys.lookWrites(at("Sign"), stored).get(SettingsCodec.LOOK_SCREEN));
        eq(m.where, sign.where);
        eq(WarningLook.DEFAULT.colour, sign.colour);
        eq(WarningLook.DEFAULT.motion, sign.motion);
        eq(WarningLook.DEFAULT.blink, sign.blink);
        // Same: one Reset writes the one look to both
        stored.put(SettingsCodec.LOOK_SAME, true);
        Map<String, Object> both = SectionKeys.lookWrites(at("Edge"), stored);
        eq(both.get(SettingsCodec.LOOK_SCREEN), both.get(SettingsCodec.LOOK_HUD));
        eq(new HashSet<>(Arrays.asList(SettingsCodec.LOOK_SCREEN, SettingsCodec.LOOK_HUD)), new HashSet<>(Arrays.asList(Looks.undoKeys(new String[0]))));
        // The button: the page's keys and fields only, the Undo covers both look texts, enabled by SectionKeys.resets
        String act = bare("SettingsActivity");
        String reset = act.substring(act.indexOf("private void resetSection()"));
        reset = reset.substring(0, reset.indexOf("\n    }\n"));
        check(reset.contains("SectionKeys.lookWrites(page, prefs.snapshot())") && reset.contains("SectionKeys.fieldsOf(page)") && reset.contains("Looks.undoKeys(keys)")
                && act.contains("SectionKeys.resets(page)"), "Reset section on a look page uses the open page's fields");
        check(!reset.contains("SettingsPages."), "Reset section names no page of its own: " + reset);
        // Row 22: the Same or Separate switch and the Screen and HUD tabs are built for every look page, bound to the same keys, once each
        String visual = code("VisualPage");
        String build = visual.substring(visual.indexOf("LinearLayout build(int which)"), visual.indexOf("private void groups("));
        check(build.contains("\"HUD warning\"") && build.contains("SettingsCodec.LOOK_SAME") && build.contains("\"Screen\"") && build.contains("\"HUD\""),
                "the switch and the tabs");
        // The page number is read in build() only to guard the Now line and the saved looks, which are on Sign (Colours was folded into it): a second guard would leave the switch or the tabs off a page
        eq(2, count(build, "section"));
        eq(2, count(build, "which"));
        check(build.contains("section = which;") && build.contains("if (section == SettingsPages.SIGN) {"), "the one guard is the Now line and the saved looks, on Sign");
        eq(1, count(visual, "SettingsCodec.LOOK_SAME"));
        // Each row is on its own page: the label sits inside the block of that page
        String groups = visual.substring(visual.indexOf("private void groups("), visual.indexOf("private void add(LinearLayout"));
        String[][] where = {{"Colour", "SIGN"}, {"Motion", "SIGN"}, {"Size", "SIGN"}, {"Glow", "SIGN"},
            {"Glow strength", "SIGN"}, {"Border", "SIGN"}, {"Blink", "SIGN"}, {"Screen edge", "EDGE"}, {"Where", "EDGE"},
            {"Style", "EDGE"}, {"Strength", "EDGE"}, {"Colour", "EDGE"}};
        int edgeBlock = groups.indexOf("if (section == SettingsPages.EDGE)");
        for (String[] w : where) {
            // the Edge's Colour is the second "Colour": it is looked for inside the Edge block
            int at = groups.indexOf("\"" + w[0] + "\"", w[1].equals("EDGE") ? edgeBlock : 0);
            check(at > 0, "the row " + w[0]);
            int guard = groups.lastIndexOf("if (section == SettingsPages.", at);
            check(groups.startsWith("if (section == SettingsPages." + w[1] + ")", guard), w[0] + " is on " + w[1]);
        }
        // The saved looks are added inside the Sign guard and nowhere else
        int guard = build.indexOf("if (section == SettingsPages.SIGN) {");
        String block = build.substring(guard, build.indexOf("page.addView(widgets.pick(\"HUD warning\""));
        for (String view : new String[] {"addView(widgets.custom(\"Start from a look\"", "addView(widgets.custom(\"Saved looks\"", "addView(deletes,", "addView(saveNote,"}) {
            eq(1, count(build, view));
            check(block.contains(view), view + " is inside the Colours guard");
        }
    }

    static void sliderGrid() throws Exception {
        int touch = 56;
        int track = 160;
        int value = 112;
        int gap = 12;
        int cap = 200;
        // A card of 700 with a short widest label (below the stack width of 600): side by side, the label as wide as it, the track the rest
        int[] c = SliderPlan.columns(700, 600, 150, touch, track, value, gap, cap);
        eq(Arrays.asList(0, 150, 56, 700 - 150 - 2 * 56 - 112 - 4 * 12, 56, 112), asList(c));
        eq(700 - 4 * 12, c[1] + c[2] + c[3] + c[4] + c[5]);
        // A longer label stops at its cap and wraps
        eq(200, SliderPlan.columns(900, 600, 400, touch, track, value, gap, cap)[1]);
        // A narrow card: the label never takes the track's room, the card stacks instead and the track keeps its least width
        for (int width = 700; width >= 296; width -= 31) {
            int[] n = SliderPlan.columns(width, 0, 400, touch, track, value, gap, cap);
            check(n[3] >= track, "track " + n[3] + " at " + width);
            eq(56, n[2]);
            eq(56, n[4]);
            eq(112, n[5]);
        }
        eq(1, SliderPlan.columns(500, 0, 400, touch, track, value, gap, cap)[0]);
        // Every row of a card takes the one set of widths (the plan gives one set), from the widest label of any row
        SliderPlan.Result three = SliderPlan.layout(3, 900, 600, touch, track, value, gap, cap, new FakeCells(new int[] {80, 300, 150}, 30));
        for (int r = 1; r < 3; r++) {
            for (int col = 0; col < SliderPlan.COLUMNS; col++) {
                eq(three.w[col], three.w[r * SliderPlan.COLUMNS + col]);
                eq(three.x[col], three.x[r * SliderPlan.COLUMNS + col]);
            }
        }
        eq(200, three.w[0]);
        String grid = bare("SliderGrid");
        check(grid.contains("SliderPlan.layout(getChildCount() / COLUMNS, width, stackBelow, touch, trackMin, valueCol, gap, labelCap,"), "the grid measures with the plan");
        check(grid.contains("labelCap = SliderPlan.scaled(Ui.dp(context, Theme.SLIDER_LABEL_MAX_DP), font)") && grid.contains("valueCol = SliderPlan.scaled(Ui.dp(context, Theme.SLIDER_VALUE_COL_DP), font)")
                && grid.contains("trackMin = Ui.dp(context, Theme.MIN_TRACK_DP)"), "the caps are Theme values, and the label and value columns follow the text size");
        eq(200, field("Theme", "SLIDER_LABEL_MAX_DP"));
        eq(112, field("Theme", "SLIDER_VALUE_COL_DP"));
        String widgets = bare("Widgets");
        check(widgets.contains("p.value.setGravity(Theme.GRAVITY_RIGHT_CENTER)"), "the values are right-aligned");
        // The cards that have several sliders use it, and so does a slider under its own label block
        String act = code("SettingsActivity");
        // The Chime page has two; the Gear tones page has none since settings-tidy G5 and G6 (the gap and the volume are sliders of their own)
        check(count(act, "widgets.sliderCard(") == 2 && act.contains("\"Each chime\"") && act.contains("\"Rising volume\"") && !act.contains("\"Each tone\""), "the Chime cards, and no Gear tones card");
        check(code("HudPage").contains("widgets.sliderCard(\"Visible area\""), "the HUD area card");
        // Row 20: under 560 dp (times the text size) the control goes under the label
        eq(560, field("Theme", "ROW_STACK_BELOW_DP"));
        // The stack width in the plan: the control goes under the label below it and beside it from it (the numbers of the old stacks() pins)
        eq(true, stacked(plan(true, 560, 559, new int[] {100, 100}, new int[] {40, 40})));
        eq(false, stacked(plan(true, 560, 560, new int[] {100, 100}, new int[] {40, 40})));
        eq(false, stacked(plan(true, 560, 400, new int[] {100}, new int[] {40})));
        eq(false, stacked(plan(false, 560, 400, new int[] {100, 100}, new int[] {40, 40})));
        // Source pin (the row needs a Context): the width is multiplied by the text size, never divided, less the card's padding and the panel's on both sides
        check(widgets.contains("float scale = switchControl ? 1f : context.getResources().getConfiguration().fontScale;")
                && widgets.contains("int below = Math.round(Ui.dp(context, UiSize.stackBelowDp(switchControl, Ui.sizeIndex(context))) * scale) - (plain ? 0 : 2 * Ui.dpk(context, Theme.APP_CARD_PAD_DP)) - 2 * panelInset;")
                && widgets.contains(".stackBelow(below)"), "a row stacks below 560 dp times the text size");
    }

    private static final int GAP = 8;

    /** The parts of a slider card for the plan: each row's label is as wide as the width given (at most {@code natural[row]}), the other parts are one line high. */
    static final class FakeCells implements SliderPlan.Cells {
        final int[] natural;
        final int line;

        FakeCells(int[] natural, int line) {
            this.natural = natural;
            this.line = line;
        }

        @Override
        public int labelWidth(int row, int atMost) {
            return Math.min(natural[row], atMost);
        }

        @Override
        public int height(int row, int col, int width) {
            return col == 0 ? line * (1 + (natural[row] > width ? (natural[row] - 1) / Math.max(1, width) : 0)) : line;
        }
    }

    private static int[] plan(boolean pushLast, int below, int width, int[] w, int[] h) throws Exception {
        return (int[]) statics("ChoiceRow", "plan", pushLast, below, width, GAP, w, h);
    }

    /** Whether the last child of a plan sits under the first: at the left on a line of its own. */
    private static boolean stacked(int[] p) {
        int n = (p.length - 2) / 2;
        return p[2 * (n - 1) + 1] > 0 && p[2 * (n - 1)] == 0;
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

    /** F1a: the plan is one pure function; rows F-C1 to F-C8, F-C12 and F-C14 on it. */
    static void rowPlan() throws Exception {
        // F-C1: wider than the stack width: the control beside the label, one line, the control at the right edge, both centred on the line
        int[] w = {200, 150};
        int[] h = {40, 50};
        int[] p = plan(true, 560, 700, w, h);
        eq(Arrays.asList(0, 5, 550, 0, 50, 358), asList(p));
        // F-C2: narrower: the control under the label, the height holds it fully, top-aligned in its own line
        p = plan(true, 560, 400, w, h);
        eq(Arrays.asList(0, 0, 0, 40 + GAP, 40 + GAP + 50, 200), asList(p));
        fits(p, 400, w, h, "F-C2");
        // F-C3: exactly at the stack width and one either side; the same call gives the same plan (measure and layout share it)
        eq(true, stacked(plan(true, 560, 559, w, h)));
        eq(false, stacked(plan(true, 560, 560, w, h)));
        eq(false, stacked(plan(true, 560, 561, w, h)));
        eq(asList(plan(true, 560, 560, w, h)), asList(plan(true, 560, 560, w, h)));
        // F-C4: measured twice with different widths (the two passes of a LinearLayout): the last plan is the plan of the last width only
        plan(true, 560, 700, w, h);
        eq(asList(plan(true, 560, 400, w, h)), asList(p));
        // Centred side by side, top-aligned when stacked: a tall label block with a short control, and the other way round
        p = plan(true, 560, 700, new int[] {200, 150}, new int[] {90, 30});
        eq(0, p[1]);
        eq(30, p[3]);
        p = plan(true, 560, 700, new int[] {200, 150}, new int[] {30, 90});
        eq(30, p[1]);
        eq(0, p[3]);
        p = plan(true, 560, 400, new int[] {200, 150}, new int[] {90, 30});
        eq(0, p[1]);
        eq(90 + GAP, p[3]);
        // F-C5: chips wider than the row even when stacked wrap to more lines, nothing clipped (the chip group is a row without pushLast)
        w = new int[] {150, 150, 150, 150};
        h = new int[] {44, 44, 44, 44};
        p = plan(false, 0, 400, w, h);
        eq(Arrays.asList(0, 0, 158, 0, 0, 52, 158, 52, 96, 308), asList(p));
        fits(p, 400, w, h, "F-C5");
        // F-C6, F-C7, F-C8: a switch, a button, a chip group and a hidden control, at 1.0 and 1.3 times the text size
        int[][] kinds = {{300, 60}, {260, 48}, {700, 96}, {-1, 0}};
        int[] belows = {560 - 32, Math.round(560 * 1.3f) - 32};
        for (int below : belows) {
            for (int[] kind : kinds) {
                for (int labelW = 120; labelW <= 640; labelW += 40) {
                    for (int width = 200; width <= 1100; width += 7) {
                        int[] ww = {labelW, kind[0]};
                        int[] hh = {labelW > 400 ? 90 : 56, kind[1]};
                        p = plan(true, below, width, ww, hh);
                        fits(p, width, ww, hh, "F-C6/7/8 below " + below + " width " + width + " label " + labelW + " kind " + kind[0]);
                        // F-C12: a plain chip group measured again at the width it reported plans the same lines and height
                        if (width >= 200) {
                            int[] cw = {Math.min(labelW, width), 90, 140, 200};
                            int[] ch = {44, 44, 44, 44};
                            int[] first = plan(false, 0, width, cw, ch);
                            eq(asList(first), asList(plan(false, 0, first[first.length - 1], cw, ch)));
                        }
                    }
                }
            }
        }
        // A hidden child takes no room: no gap, no line
        p = plan(true, 560, 700, new int[] {200, -1}, new int[] {40, 0});
        eq(Arrays.asList(0, 0, 0, 0, 40, 200), asList(p));
        // F-C14: another width is another plan (a window resize or split screen decides again)
        check(!asList(plan(true, 560, 700, new int[] {200, 150}, new int[] {40, 50})).equals(asList(plan(true, 560, 500, new int[] {200, 150}, new int[] {40, 50}))),
                "the plan follows the width");
    }

    /** D26 fault 1: resplit moves rows to one column and splits in the same call; a posted split would let one frame draw one column. */
    static void resplitNoFlash() throws Exception {
        String body = between(bare("SettingsActivity"), "private void resplit()", "private void reflow()");
        check(body.contains("shape(false);") && body.contains("split();"), "resplit shapes and splits: " + body);
        check(!body.contains("settle()") && !body.contains("post("), "resplit posts nothing, so no frame draws between: " + body);
        check(body.indexOf("shape(false);") < body.indexOf("split();"), "the split follows the one-column shape in the same call");
    }

    /** F1a source pins (a row needs a Context): one decision per measure, cards that fill, the panel's padding counted. */
    static void rowWidthPins() throws Exception {
        String row = bare("ChoiceRow");
        // F-C3, F-C14: onMeasure plans from the width it was given, on every call; onLayout only applies the stored plan
        String measure = between(row, "protected void onMeasure(", "protected void onLayout(");
        check(measure.contains("int max = View.MeasureSpec.getSize(widthSpec);") && measure.contains("planned = layout(pushLast, stackBelow, max, gap, labelMin, n, new Sizer() {"),
                "onMeasure plans from the width of its own spec: " + measure);
        check(!measure.contains("getWidth()") && !measure.contains("return;"), "onMeasure plans every time");
        String layout = row.substring(row.indexOf("protected void onLayout("));
        check(!layout.contains("stacks(") && !layout.contains("plan(") && !layout.contains("layout(pushLast") && !layout.contains("right - left") && !layout.contains("lineBreak"),
                "onLayout never decides again: " + layout);
        check(layout.contains("planned[2 * i]") && layout.contains("planned[2 * i + 1]"), "onLayout puts each child where the plan says");
        eq(0, count(row, "stacks("));
        // F-C12: a setting row reports the width it was offered; the height is the plan's, whatever the spec says
        check(measure.contains("boolean fills = pushLast && max > 0;") && measure.contains("setMeasuredDimension(fills ? max : resolveSize(planned[2 * n + 1], widthSpec), planned[2 * n]);"),
                "a row reports its offered width and the plan's whole height");
        // F-C9, F-C11: every card of the three pages fills its column; only tabs, loose notes and the delete row wrap
        String visual = bare("VisualPage");
        check(visual.contains("page.addView(panel, Ui.cardBelow(context, -1));"), "the panel fills");
        check(visual.contains("private void add(LinearLayout page, View v) {\n        page.addView(v, Ui.cardBelow(context, -1));"), "the rows of the panel fill");
        check(visual.contains("page.addView(widgets.custom(\"\", \"\", used), Ui.cardBelow(context, -1));") && visual.contains("page.addView(widgets.custom(\"\", \"\", saved), Ui.cardBelow(context, -1));"), "Saved looks fills");
        // Only the loose lines wrap (the Now line, the delete row, the save note, the HUD warning note and the tabs; the saved looks cards and the panel fill), so a page cannot grow a wrap-width card unseen
        eq(5, count(visual, "Ui.below(context, Theme.WINDOW_WRAP)"));
        eq(4, count(bare("HudPage"), "Ui.below(context, Theme.WINDOW_WRAP)"));   // Speed limit > HUD: the note and the too-large line; Display > HUD: the Now line and the note
        eq(5, count(bare("LayoutPage"), "Ui.below(context, Theme.WINDOW_WRAP)"));   // the five notes, last; the status, the insets and the match buttons are in title lines (R86)
        // The panel's padding counts toward the stack width, and only while the panel's rows are built
        check(visual.contains("widgets.panelInset(Ui.dp(context, Theme.FOLDER_INSET_DP));\n        widgets.plainRows(true);\n        groups(panel);\n        widgets.plainRows(false);\n        widgets.panelInset(0);"), "the panel's padding counts");
        String hud = code("HudPage");
        String layoutPage = code("LayoutPage");
        for (String card : new String[] {"widgets.toggle(\"HUD sign\"", "widgets.custom(\"Position presets\"", "positionCard(),",
            "widgets.sliderOf(\"Size\"", "areaCard(),", "widgets.custom(\"HUD visible area\"", "widgets.sliderCard(\"Visible area\""}) {
            check(wide(hud, card), "HudPage: " + card + " fills");
        }
        for (String card : new String[] {"widgets.stacked(\"HUD mode\"", "widgets.custom(\"Position presets\""}) {
            check(wide(layoutPage, card), "LayoutPage: " + card + " fills");
        }
        // The panel's padding counted: the stack width is the column's less both paddings (F-C3 inside the panel); on the narrow column the same rows still stack
        check(bare("Widgets").contains("- 2 * panelInset;"), "the stack width is less the panel's padding");
        // F-C14, G2: a window resize shapes the page again, and the rows plan again from their new width
        String act = bare("SettingsActivity");
        String conf = act.substring(act.indexOf("public void onConfigurationChanged("));
        conf = conf.substring(0, conf.indexOf("\n    }\n"));
        check(conf.contains("reflow();") && conf.contains("wizard.reflow(windowDp());"), "a configuration change shapes the page again");
        String reflow = between(act, "private void reflow() {", "((View) scroll).requestLayout();");
        check(reflow.contains("PageReflow.runIfResized(") && reflow.contains("SettingsActivity.this.shape(false);") && act.contains("((View) scroll).requestLayout();"), "the reflow gives the columns their new geometry and asks for layout");
    }

    /** F1b (refuter 04): the plants that escaped F1a, each with the line it breaks. */
    static void rowFixPins() throws Exception {
        // The row's own line fills the card (a wrap width would plan at the content's width, F-C11)
        String widgets = bare("Widgets");
        String rowBody = between(widgets, "private LinearLayout row(", "private int stackWidth(boolean switchControl)");
        check(rowBody.contains("c.addView(line, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));"), "the setting row's line is width -1: " + rowBody);
        // Every view between a row and content is width -1: add() and join() of the page, the rows of the Guided setup summary
        String act = bare("SettingsActivity");
        String add = between(act, "private void add(View v) {", "private void join(View v) {");
        check(add.contains("content.addView(v, Ui.cardBelow(this, -1));"), "add() fills the column: " + add);
        String join = between(act, "private void join(View v) {", "private static final long[] MODES");
        check(join.contains("content.addView(v, Ui.cardBelow(this, -1));"), "join() fills the column: " + join);
        String wizard = bare("WizardPage");
        String change = wizard.substring(wizard.indexOf("new ChoiceRow(context).pushLast();"));
        change = change.substring(0, change.indexOf("return card;"));
        check(change.contains("card.addView(line, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));"), "the Guided setup row fills its card: " + change);
        eq(1, count(wizard, "new ChoiceRow(context).pushLast()"));
        // The plan is made on every measure: no condition in front of it, no early return, and it sits at the top level of the method
        String measure = between(bare("ChoiceRow"), "protected void onMeasure(", "protected void onLayout(");
        check(measure.contains("\n        planned = layout(pushLast, stackBelow, max, gap, labelMin, n, new Sizer() {"),"the plan is unconditional: " + measure);
        check(!measure.contains("planned ==") && !measure.contains("planned !=") && !measure.contains("if (planned"), "the plan is not made once: " + measure);
        // The panel's padding is the argument, not a constant
        check(widgets.contains("void panelInset(int px) {\n        panelInset = px;\n    }"), "panelInset keeps its argument");
        // The About card: the note is the sub-text of the developer card, the words are the owner's, and nothing else shows the note
        String about = code("SettingsActivity");
        check(about.contains("add(widgets.action(DevMode.OFF_LABEL, DevMode.NOTE, \"Turn off\", new Runnable() {"), "the note is the card's sub-text");
        eq(1, count(about, "DevMode.NOTE"));
        eq(1, count(about, "DevMode.OFF_LABEL"));
        String devMode = code("DevMode");
        check(devMode.contains("NOTE = \"Turning this off hides Car readings and all developer options below.\";")
                && devMode.contains("OFF_LABEL = \"Developer mode\";"), "the developer card's words");
        check(code("Widgets").contains("LinearLayout action(String label, String sub, String button, Runnable run) {\n        return row(label, sub, 0, Ui.button(context, button, false, run));"),
                "action(): the sub-text is the card's, the button its control");
        // A Guided setup rebuild has no columns to reflow (the crash at onConfigurationChanged)
        String conf = about.substring(about.indexOf("public void onConfigurationChanged("));
        conf = conf.substring(0, conf.indexOf("\n    }\n"));
        check(conf.contains("} else if (content != null && second != null && scroll != null) {\n            reflow();"), "no reflow on a missing column: " + conf);
        // The last child of a stacked row goes on a line of its own, and only that one (three children, a hidden one after)
        int[] p = plan(true, 560, 400, new int[] {100, 100, 100}, new int[] {40, 40, 40});
        eq(Arrays.asList(0, 0, 108, 0, 0, 48, 88, 208), asList(p));
        p = plan(true, 560, 400, new int[] {100, 100, -1}, new int[] {40, 40, 0});
        eq(Arrays.asList(0, 0, 0, 48, 0, 0, 88, 100), asList(p));
        p = plan(true, 560, 700, new int[] {100, 100, 100}, new int[] {40, 40, 40});
        eq(Arrays.asList(0, 0, 108, 0, 600, 0, 40, 316), asList(p));
        // HUD Position (and every slider card) at a narrow width: the label above the slider, the slider the whole width, the track never squeezed
        int[] st = SliderPlan.columns(400, 560, 150, 56, 160, 112, 12, 200);
        eq(Arrays.asList(1, 400 - 112 - 12, 56, 400 - 2 * 56 - 2 * 12, 56, 112), asList(st));
        for (int width = 296; width <= 700; width += 13) {
            int[] n = SliderPlan.columns(width, 560, 150, 56, 160, 112, 12, 200);
            check(n[3] >= 160, "the track keeps its least width at " + width);
        }
        String grid = bare("SliderGrid");
        String gm = between(grid, "protected void onMeasure(", "protected void onLayout(");
        check(gm.contains("planned = SliderPlan.layout(getChildCount() / COLUMNS, width, stackBelow,") && !gm.contains("stacked ="), "the grid plans once per measure: " + gm);
        String gl = grid.substring(grid.indexOf("protected void onLayout("));
        check(gl.contains("planned.x[i], planned.y[i], planned.x[i] + planned.w[i], planned.y[i] + planned.h[i]") && !gl.contains("stackBelow") && !gl.contains("width <")
                && !gl.contains("SliderPlan."), "the grid's layout only applies the plan: " + gl);
        check(widgets.contains("new SliderGrid(context).stackBelow(stackWidth(false))"), "a slider card stacks at the width a row does");
        check(code("HudPage").contains("widgets.wide(\"Position\""), "the HUD Position card holds the position control at the card's width");
    }

    /** The statement that adds {@code card} ends with a width of -1 (the first {@code Ui.below(} after it). */
    private static boolean wide(String src, String card) {
        int at = src.indexOf(card);
        check(at >= 0, "no " + card);
        // The card's gap is the Theme's APP_CARD_GAP_DP (SS5): Ui.cardBelow, as wide as the column, like Ui.below was
        int plain = src.indexOf("Ui.below(context, ", at);
        int cardAt = src.indexOf("Ui.cardBelow(context, ", at);
        boolean cards = cardAt > 0 && (plain < 0 || cardAt < plain);
        String call = cards ? "Ui.cardBelow(context, " : "Ui.below(context, ";
        int below = cards ? cardAt : plain;
        return below > 0 && src.startsWith("-1)", below + call.length());
    }

    private static java.util.List<Integer> asList(int[] a) {
        java.util.List<Integer> l = new ArrayList<>();
        for (int v : a) {
            l.add(v);
        }
        return l;
    }

    // ---- builder 06: behaviour seams for the frame (refuter 05 N1-N10) ----

    /** The preferences kept in a map, for the code that reads and writes the stored open page. */
    private static final class MapPrefs implements android.content.SharedPreferences {
        final Map<String, Object> data = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<String, Object>(data);
        }

        @Override
        public String getString(String key, String def) {
            return data.containsKey(key) ? (String) data.get(key) : def;
        }

        @Override
        public Set<String> getStringSet(String key, Set<String> def) {
            return def;
        }

        @Override
        public int getInt(String key, int def) {
            return data.containsKey(key) ? (Integer) data.get(key) : def;
        }

        @Override
        public long getLong(String key, long def) {
            return data.containsKey(key) ? (Long) data.get(key) : def;
        }

        @Override
        public float getFloat(String key, float def) {
            return data.containsKey(key) ? (Float) data.get(key) : def;
        }

        @Override
        public boolean getBoolean(String key, boolean def) {
            return data.containsKey(key) ? (Boolean) data.get(key) : def;
        }

        @Override
        public boolean contains(String key) {
            return data.containsKey(key);
        }

        @Override
        public Editor edit() {
            final MapPrefs self = this;
            return new Editor() {
                private final Map<String, Object> pending = new HashMap<>();

                @Override
                public Editor putString(String key, String value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putStringSet(String key, Set<String> values) {
                    pending.put(key, values);
                    return this;
                }

                @Override
                public Editor putInt(String key, int value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putLong(String key, long value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putFloat(String key, float value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putBoolean(String key, boolean value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor remove(String key) {
                    pending.put(key, null);
                    return this;
                }

                @Override
                public Editor clear() {
                    self.data.clear();
                    return this;
                }

                @Override
                public boolean commit() {
                    apply();
                    return true;
                }

                @Override
                public void apply() {
                    for (Map.Entry<String, Object> e : pending.entrySet()) {
                        if (e.getValue() == null) {
                            self.data.remove(e.getKey());
                        } else {
                            self.data.put(e.getKey(), e.getValue());
                        }
                    }
                    pending.clear();
                }
            };
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        }
    }

    /** What one menu item was told to show; the last call to each part is what the screen would show. */
    private static final class NavRecord implements PageFrame.NavPaint {
        int ink = -1;
        int fill = -1;
        int barColour = -1;
        int calls;
        boolean bold;
        boolean barShown;

        @Override
        public void ink(int colour) {
            ink = colour;
            calls++;
        }

        @Override
        public void fill(int colour) {
            fill = colour;
            calls++;
        }

        @Override
        public void bold(boolean on) {
            bold = on;
            calls++;
        }

        @Override
        public void bar(int colour, boolean shown) {
            barColour = colour;
            barShown = shown;
            calls++;
        }
    }

    static void frameNavPaint() throws Exception {
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            String m = night ? "night " : "day ";
            for (boolean open : new boolean[] {false, true}) {
                NavRecord r = new NavRecord();
                PageFrame.paintNav(r, open);
                String w = m + (open ? "open" : "closed") + " item";
                eq(4, r.calls);
                eq(Theme.pageInk, r.ink);
                eq(open ? Theme.raised : 0, r.fill);
                eq(Theme.accent, r.barColour);
                eq(open, r.barShown);
                eq(open, r.bold);
                check(SettingsTests.contrast(r.ink, open ? r.fill : Theme.pageBg) >= Theme.CONTRAST_MIN, w + ": the ink painted is readable on what it sits on");
            }
        }
        Theme.apply(false);
    }

    static void frameSettle() throws Exception {
        List<Boolean> none = Arrays.asList(false, false, false, false);
        // the page's own height is what the rule fits against, less one gap
        eq("0000", cols(PageFrame.settleColumns(new int[] {100, 100, 100, 100}, none, 10, 440)));
        eq("0011", cols(PageFrame.settleColumns(new int[] {100, 100, 100, 100}, none, 10, 430)));
        eq("0011", cols(PageFrame.settleColumns(new int[] {100, 100, 100, 100}, none, 10, 300)));
        eq("0011", cols(PageFrame.settleColumns(new int[] {100, 100, 100, 100}, none, 10, 429)));
        // a switch and its rows are not parted, at two heights
        List<Boolean> group = Arrays.asList(false, true, true, true);
        eq("0000", cols(PageFrame.settleColumns(new int[] {100, 100, 100, 100}, group, 10, 300)));
        eq("0000", cols(PageFrame.settleColumns(new int[] {100, 100, 100, 100}, group, 10, 600)));
        List<Boolean> twoGroups = Arrays.asList(false, true, false, true);
        eq("0011", cols(PageFrame.settleColumns(new int[] {100, 100, 100, 100}, twoGroups, 10, 300)));
        // on any list of heights and groups at any page height, no group is cut and the order is kept
        java.util.Random rnd = new java.util.Random(7);
        for (int t = 0; t < 400; t++) {
            int n = 1 + rnd.nextInt(9);
            int[] h = new int[n];
            List<Boolean> j = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                h[i] = 40 + rnd.nextInt(200);
                j.add(i > 0 && rnd.nextInt(3) > 0);
            }
            int page = 100 + rnd.nextInt(900);
            String s = cols(PageFrame.settleColumns(h, j, 10, page));
            int cut = s.indexOf('1');
            check(cut < 0 || !j.get(cut), "no group cut: " + s + " " + j);
            check(!s.contains("10"), "order kept: " + s);
            // a taller page never splits what a shorter one kept whole
            String taller = cols(PageFrame.settleColumns(h, j, 10, page + 200));
            check(!(taller.contains("1") && !s.contains("1")), "a taller page does not split what a shorter one kept whole");
        }
        // the page's height and half of it differ here, so a wrong source is seen
        eq("000", cols(PageFrame.settleColumns(new int[] {100, 100, 100}, Arrays.asList(false, false, false), 10, 330)));
        check(cols(PageFrame.settleColumns(new int[] {100, 100, 100}, Arrays.asList(false, false, false), 10, 160)).contains("1"), "half the height splits");
    }

    static void frameStoredPage() throws Exception {
        MapPrefs store = new MapPrefs();
        AppPrefs prefs = new AppPrefs(store);
        eq(0, prefs.settingsPage());
        for (int k = SettingsPages.NAMES.length - 1; k >= 0; k--) {
            prefs.setSettingsPage(k);
            eq(k, prefs.settingsPage());
            eq(SettingsPages.KEYS[k], store.data.get(SettingsCodec.SETTINGS_PAGE));
        }
        for (int k = 0; k < SettingsPages.NAMES.length; k++) {
            prefs.setSettingsPage(k);
            eq(k, prefs.settingsPage());
        }
    }

    static void frameDriveListener() throws Exception {
        final List<String> calls = new ArrayList<>();
        DriveService.Reactions r = new DriveService.Reactions() {
            @Override
            public void edits() {
                calls.add("edits");
            }

            @Override
            public void rail() {
                calls.add("rail");
            }

            @Override
            public void settings() {
                calls.add("settings");
            }
        };
        DriveService.route(SettingsCodec.SETTINGS_PAGE, r);
        eq("[]", calls.toString());
        DriveService.route(AppPrefs.EDITS_REV, r);
        eq("[edits]", calls.toString());
        calls.clear();
        DriveService.route(SettingsCodec.RAIL_EXPANDED, r);
        eq("[rail]", calls.toString());
        calls.clear();
        DriveService.route(SettingsCodec.MARGIN, r);
        eq("[settings]", calls.toString());
        // the service's listener only hands the key to that rule
        String service = bare("DriveService");
        int at = service.indexOf("public void onSharedPreferenceChanged(");
        int to = service.indexOf("prefs.listen(changed)");
        check(at > 0 && to > at, "the listener is found");
        String body = service.substring(at, to);
        check(body.contains("route(key, reactions);"), "the listener hands every key to the rule");
        check(!body.contains("onSettingsChanged") && !body.contains("onRailChanged") && !body.contains("onEditsChanged") && !body.contains("if ("),
                "the listener decides nothing itself");
        eq(1, count(service, "onSettingsChanged();"));
    }
}
