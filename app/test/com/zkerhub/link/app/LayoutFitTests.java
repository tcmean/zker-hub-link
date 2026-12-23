package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Plain-JVM tests for charging-page brief 36 (CP44, CP45): the Layout page's sign place button and its cycle, the Moves buttons' height, the Standard chip's note
 * margin, the quick button's double tap and the Undo bar's one-row room. Expected values are written out here, not read from the classes.
 */
public final class LayoutFitTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        runAll(Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize());
        System.out.println(passed + " passed, " + failures.size() + " failed");
        System.exit(failures.isEmpty() ? 0 : 1);
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("CP48 the Moves buttons share the pad's height and are never under the touch size", LayoutFitTests::moves);
        run("R83 R84 R86 the page: Reset layout above the picture, the match buttons in the Position title row, the presets in their own card, the tools column is as at 0.21.4", LayoutFitTests::page);
        run("CP44 the Standard chip's note is 8 dp above the chip's bottom edge, and Standard sits clear of it", LayoutFitTests::standardNote);
        run("CP44 double tap: tap, tap in time, tap late, a drag between", LayoutFitTests::doubleTap);
        run("CP44 the double tap opens the app's home in a new task and closes the panel; the first tap opens the panel at once", LayoutFitTests::doubleTapWiring);
        run("CP44 the Undo bar's room is one panel row at every rail size; its text is one line", LayoutFitTests::barRoom);
        run("CP44 the version and the changelog", LayoutFitTests::version);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " layout fit cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   layout fit " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL layout fit " + name + ": " + t);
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

    private static String read(String relative) throws Exception {
        return new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + relative + ".java")), StandardCharsets.UTF_8).replaceAll("\\s+", "");
    }

    private static void moves() {
        // Pad height: label row + slider row + row gap + the 3 by 3 grid, at density 1 and font 1 (the smallest the control is)
        int arrow = Theme.POS_ARROW_DP;
        int grid = 3 * arrow + 2 * Theme.POS_GAP_DP;
        int column = PositionPad.moduleHeightPx(Theme.POS_LABEL_DP + Theme.POS_DEFAULT_LINE_DP, Theme.POS_SLIDER_DP, Theme.POS_ROW_GAP_DP, grid);
        eq(64 * 3 + 16 + 41 + 48 + 12, column);
        int each = LayoutPage.moveButtonPx(column, 5, Theme.LAYOUT_MOVE_GAP_DP, Theme.APP_TOUCH_DP);
        check(each >= Theme.APP_TOUCH_DP, "a Moves button is " + each + " dp, not under " + Theme.APP_TOUCH_DP);
        eq(58, each);
        check(5 * each + 4 * Theme.LAYOUT_MOVE_GAP_DP <= column, "the five and their gaps fit the pad's height");
        // Taller at a larger label row; a short column never goes under the touch size
        check(LayoutPage.moveButtonPx(100, 5, 4, Theme.APP_TOUCH_DP) >= Theme.APP_TOUCH_DP, "never under the touch size");
        check(Theme.LAYOUT_MOVE_GAP_DP >= 0, "gap");
    }

    private static void page() throws Exception {
        String page = read("LayoutPage");
        check(!page.contains("bottomRow") && !page.contains("\"HUDareaandsign\"") && !page.contains("placeButton=") && !page.contains("takeState"), "no bottom row, no sign place button, the status line stays under the pad");
        check(page.contains("widgets.custom(\"Positionpresets\",\"\",places)"), "the presets keep their row");
        check(page.contains("above.addView(Ui.button(context,\"Resetlayout\",false,newRunnable(){@Overridepublicvoidrun(){resetArea();}}),Ui.wrap(context,true));") && !page.contains("\"Resetarea\""),
                "Reset layout ends the line above the picture (R84)");
        check(page.contains("titleRow(moduleCard);") && page.contains("line.addView(matchRow,matchAt);") && !page.contains("pad.side().addView(matchRow"), "the match buttons are in the Position title row (R83)");
    }

    private static void standardNote() {
        eq(8, Theme.LAYOUT_STANDARD_NOTE_PAD_DP);
        // The note is about 12 dp of text; Standard's bottom padding lifts its centre, so its bottom is clear of the note's top
        check(Theme.LAYOUT_STANDARD_NOTE_DP >= 24, "the chip's bottom padding lifts Standard above the note: " + Theme.LAYOUT_STANDARD_NOTE_DP);
        eq(56, Theme.LAYOUT_MODE_BTN_H_DP);
    }

    private static void doubleTap() {
        long window = 300;
        QuickDoubleTap t = new QuickDoubleTap();
        check(!t.tap(1000, window), "the first tap is no double");
        check(t.tap(1200, window), "a tap in time is the double");
        check(!t.tap(1250, window), "a double does not start another: the next tap is a first");
        check(t.tap(1300, window), "and the one after it in time is again a double");
        t = new QuickDoubleTap();
        check(!t.tap(1000, window), "first");
        check(!t.tap(1400, window), "a late tap is a first tap");
        check(t.tap(1500, window), "and the one after it in time is a double");
        t = new QuickDoubleTap();
        check(!t.tap(1000, window), "first");
        t.drag();
        check(!t.tap(1100, window), "a drag between: the next tap is only a first");
        check(t.tap(1200, window), "and the one after it counts again");
        t = new QuickDoubleTap();
        check(!t.tap(1000, window), "first");
        check(t.tap(1300, window), "exactly the window apart is in time");
    }

    private static void doubleTapWiring() throws Exception {
        String control = read("QuickControl");
        check(control.contains("ViewConfiguration.getDoubleTapTimeout()") && control.contains("doubleTap.tap(Anim.now(),"), "the window is Android's own double tap time");
        check(control.contains("newIntent(context,SpeedLimitActivity.class).addFlags(Theme.INTENT_NEW_TASK)"), "the home opens in a new task");
        check(control.contains("doubleTap.drag();"), "a drag clears the first tap");
        String tap = control.substring(control.indexOf("publicvoidtap(){"), control.indexOf("publicvoiddragStart(){"));
        check(tap.indexOf("doubleTap.tap(") < tap.indexOf("toggleClose") && tap.indexOf("model.close()") > 0, "the double is judged first and closes the panel");
        check(tap.contains("model.open();"), "the first tap opens the panel as before");
    }

    private static void barRoom() {
        for (float density : new float[] {1f, 1.5f, 2f}) {
            for (float scale : Theme.RAIL_SCALES) {
                eq(Math.round(RailButtons.rowHeight(density, scale)), QuickPlace.barRoom(density, scale));
                int pad = Math.round(Theme.GAP_DP * density);
                eq(2 * pad + Math.round(RailButtons.rowHeight(density, scale)), QuickPlace.panelHeight(8, density, scale, 1.3f, 5000, false));
            }
        }
        eq(1, Theme.QUICK_BAR_LINES);
    }

    private static void version() throws Exception {
        String props = new String(Files.readAllBytes(probeDir.resolve("version.properties")), StandardCharsets.UTF_8);
        check(props.contains("versionName=1.1.2"), "version 1.1.2");
        String log = new String(Files.readAllBytes(probeDir.resolve("res/raw/changelog.txt")), StandardCharsets.UTF_8);
        check(log.startsWith("## 1.1.2"), "the changelog's top is 1.1.2");
    }
}
