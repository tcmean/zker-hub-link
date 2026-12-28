package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Gear tones and the Display pages at full width (release-1-1-1 briefs 49, 51, 52: R79 to R88): the two unequal columns, the fixed sides, the pair of Play
 * and Gap, the gear tabs' line and highlight, the Layout page's arrangement and the 1.1.2 changelog.
 */
public final class DisplayWideTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();
    private static final int[] WINDOWS = {1600, 1280, 1100};

    private DisplayWideTests() {
    }

    public static void runAll(Path dir) throws Exception {
        probeDir = dir;
        passed = 0;
        failures.clear();
        run("R80 Gear tones and Display HUD: a 400 dp side column, the rest beside it, one column when that would be under 480", DisplayWideTests::columns);
        run("R80 the Quick button page takes all the room; the four lead rows take all of it", DisplayWideTests::quick);
        run("R80 every other page's geometry is what it was", DisplayWideTests::others);
        run("R80 named columns: decided without heights, drawn at once", DisplayWideTests::sides);
        run("R80 Play and Gap: side by side from 380 dp halves; the hidden Gap keeps its room", DisplayWideTests::pair);
        run("R80 Rail: left and right rows in their order; Quick button: the switch leads", DisplayWideTests::rows);
        run("R81 R82 the gear tabs: equal, on one panel line, the open one filled as the top bar's", DisplayWideTests::tabs);
        run("R86 the Layout page's lower part at each width", DisplayWideTests::stage);
        run("R83 R85 R86 the match buttons fit the Position title row; at 1600 x 849 every control is in view (modelled)", DisplayWideTests::fit);
        run("R83 to R86 the Layout page is wired", DisplayWideTests::layoutWiring);
        run("R87 R88 one 1.1.2 entry holds every line of 1.1.1", DisplayWideTests::changelog);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " display cases failed: " + failures);
        }
    }

    private interface Case {
        void run() throws Exception;
    }

    private static void run(String name, Case c) {
        try {
            c.run();
            passed++;
            System.out.println("ok   display: " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL display: " + name + ": " + t);
        }
    }

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }

    private static void eq(Object want, Object got) {
        check(want.equals(got), "expected <" + want + "> but was <" + got + ">");
    }

    private static int[] plain(int page, int window, boolean two) {
        return PageGeometry.of(window, 100, PageFrame.kindOf(page), SettingsPages.isLook(page), two, true);
    }

    private static int[] geo(int page, int window, boolean two) {
        return PageGeometry.forPage(page, plain(page, window, two), two, PageFrame.regionDp(window, 100, true));
    }

    /** Columns, first width, second width, all the settings' width. */
    private static String shape(int[] g) {
        return g[PageGeometry.COLUMNS] + " " + g[PageGeometry.COLUMN] + " " + g[PageGeometry.SECOND_W] + " " + g[PageGeometry.SETTINGS];
    }

    private static void columns() {
        eq("2 400 872 1288", shape(geo(SettingsPages.GEAR, 1600, true)));
        eq("2 400 560 976", shape(geo(SettingsPages.GEAR, 1280, true)));
        eq("1 796 0 796", shape(geo(SettingsPages.GEAR, 1100, true)));
        eq("2 872 400 1288", shape(geo(SettingsPages.DISPLAY_HUD, 1600, true)));
        eq("2 560 400 976", shape(geo(SettingsPages.DISPLAY_HUD, 1280, true)));
        eq("1 796 0 796", shape(geo(SettingsPages.DISPLAY_HUD, 1100, true)));
        eq("1 1288 0 1288", shape(geo(SettingsPages.GEAR, 1600, false)));
        // the edge: the wide column keeps 480 dp
        int[] base = plain(SettingsPages.GEAR, 1600, true);
        eq(2, PageGeometry.forPage(SettingsPages.GEAR, base, true, 896)[PageGeometry.COLUMNS]);
        eq(1, PageGeometry.forPage(SettingsPages.GEAR, base, true, 895)[PageGeometry.COLUMNS]);
        eq(416, geo(SettingsPages.GEAR, 1600, true)[PageGeometry.SECOND_X]);
    }

    private static void quick() {
        for (int w : WINDOWS) {
            int room = PageFrame.regionDp(w, 100, true);
            eq("1 " + room + " 0 " + room, shape(geo(SettingsPages.QUICK, w, true)));
        }
        for (int page : new int[] {SettingsPages.GEAR, SettingsPages.DISPLAY_HUD, SettingsPages.QUICK, SettingsPages.MAPS}) {
            eq(1288, PageFrame.leadWidthDp(page, 1288, 100, Theme.UI_SIZE_FRAME));
        }
        eq(1040, PageFrame.leadWidthDp(SettingsPages.SOURCES, 1288, 100, Theme.UI_SIZE_FRAME));
    }

    private static void others() {
        for (int page = 0; page < SettingsPages.KEYS.length; page++) {
            if (page == SettingsPages.GEAR || page == SettingsPages.DISPLAY_HUD || page == SettingsPages.QUICK) {
                continue;
            }
            for (int w : WINDOWS) {
                for (boolean two : new boolean[] {false, true}) {
                    check(Arrays.equals(plain(page, w, two), geo(page, w, two)), "page " + SettingsPages.KEYS[page] + " at " + w);
                }
            }
        }
        eq("2 436 436 888", shape(geo(SettingsPages.RAIL, 1600, true)));
        eq(1, geo(SettingsPages.RAIL, 1280, true)[PageGeometry.COLUMNS]);
    }

    private static void sides() throws Exception {
        for (int page = 0; page < SettingsPages.KEYS.length; page++) {
            eq(page == SettingsPages.GEAR || page == SettingsPages.DISPLAY_HUD || page == SettingsPages.RAIL, PageFrame.fixedSides(page));
        }
        SourcePins p = new SourcePins(probeDir);
        p.same("SettingsActivity", "private void placeSides()", "{ int n = content.getChildCount(); if (rightFrom < 0 || n <= rightFrom) { return; } "
                + "int[] column = PageFrame.sides(new int[n], rightFrom, geometry(true)[PageGeometry.COLUMNS]); if (column[n - 1] == 1) { toSecond(column); } }");
        String act = p.flat("SettingsActivity");
        check(act.contains("if(PageFrame.fixedSides(page)){placeSides();return;}intn=content.getChildCount();int[]two=geometry(true);"), "the split needs no heights");
        check(act.contains("visual.showTiles();if(PageFrame.fixedSides(page)){split();}else{settle();}"), "in the call that opens the page");
        check(act.contains("SettingsActivity.this.shape(false);if(PageFrame.fixedSides(page)){placeSides();}"), "and in the call that resizes it");
        check(act.contains("geo[PageGeometry.COLUMNS]==2?Ui.dp(this,geo[PageGeometry.SECOND_W]):column"), "the second column has its own width");
    }

    private static void pair() throws Exception {
        for (int width : new int[] {872, 848, 796, 776}) {
            check(!PairRow.stacks(width, 16, 380), width + " keeps two halves");
        }
        for (int width : new int[] {775, 560}) {
            check(PairRow.stacks(width, 16, 380), width + " stacks");
        }
        eq(380, Theme.PAIR_HALF_MIN_DP);
        String act = new SourcePins(probeDir).flat("SettingsActivity");
        check(act.contains("keptGear(gapRow(SettingsCodec.GEAR_GAP_ALL,true,0),Applies.Gear.ALL_GAP,-1)),Applies.Gear.ALL_REPEAT,-1));"), "all gears: Gap beside Play, its room kept");
        check(act.contains("keptGear(gapRow(SettingsCodec.GEAR_GAP[g],false,g),Applies.Gear.EACH_GAP,g)),Applies.Gear.EACH_PLAY,g));panel.addView(whenGear(toneGrid("), "each gear: the pair, then the tones");
        check(act.contains("returnwidgets.dependentKept(row,gearRule(which,g));"), "kept, not gone");
    }

    private static void rows() throws Exception {
        SourcePins p = new SourcePins(probeDir);
        String rail = p.body("SettingsActivity", "private void rail()", 1);
        String[] order = {"\"Railside\"", "\"Railsnapping\"", "\"Railhidden\"", "\"Hiddentab\"", "\"Railposition\"", "rightFrom=joins.size();",
            "\"ShowoverlayoverZkerHubLinkscreens\"", "\"ShowthesigninP\"", "\"Railsize\"", "\"Railbackground\"", "\"Showhowoldavalueis\""};
        int at = 0;
        for (String part : order) {
            int next = rail.indexOf(part, at);
            check(next > at, "Rail: " + part + " in its place");
            at = next;
        }
        String quick = p.body("SettingsActivity", "private void quick()", 1);
        check(quick.contains("lead(widgets.toggle(\"Showthequickbutton\""), "the switch leads");
    }

    private static void tabs() throws Exception {
        SourcePins p = new SourcePins(probeDir);
        String tabs = p.flat("GearTabs");
        check(tabs.contains("newLinearLayout.LayoutParams(0,Theme.WINDOW_FILL,1f)"), "four equal tabs of one height");
        check(tabs.contains("Ui.markGearTab(context,tab[g],g==open);"), "marked as a gear tab");
        String card = p.body("SettingsActivity", "private LinearLayout gearCard()", 1);
        check(card.contains("box.addView(tabs.view(),Ui.below(this,-1));") && card.contains("Ui.folder(this,panel,true);box.addView(panel,Ui.onPanelEdge(this));"),
                "one panel under them, whose border is the line");
        check(!card.contains("TabLine"), "no second line");
        String mark = p.body("Ui", "static void markGearTab(", 1);
        check(mark.contains("t.setTag(chosen?OPEN_GEAR:Boolean.FALSE);") && mark.contains("newint[]{Theme.accent,Theme.surface}")
                && mark.contains("tabShape(c,Theme.accent,false)") && mark.contains("t.setBackground(tabBackground(c,Theme.tabRest,false,false));")
                && mark.contains("t.setTextColor(chosen?Theme.onAccent:Theme.pageMuted);"), "the accent fading into the panel; the others recessed");
        check(p.flat("Ui").contains("if(t.getTag()==OPEN_GEAR){returnfalse;}"), "a finger does not take the fill away");
        check(p.body("Ui", "static void markTab(", 1).contains("chosen?Theme.tabChosen:Theme.tabRest,chosen,false"), "the Look page's tabs keep their look");
    }

    private static void stage() {
        eq(1234, Theme.LAYOUT_STACK_UNDER_DP);
        int[] h = {302, 64, 385};
        eq("[[0, 0, 772], [0, 310, 772], [788, 0, 500], [385]]", Arrays.deepToString(LayoutStage.plan(1288, 1234, 500, 16, 8, h)));
        eq("[[0, 0, 976], [0, 310, 460], [476, 310, 500], [695]]", Arrays.deepToString(LayoutStage.plan(976, 1234, 500, 16, 8, h)));
        eq("[[0, 0, 796], [0, 310, 280], [296, 310, 500], [695]]", Arrays.deepToString(LayoutStage.plan(796, 1234, 500, 16, 8, h)));
        eq(718, LayoutStage.plan(1234, 1234, 500, 16, 8, h)[0][2]);
        eq(1233, LayoutStage.plan(1233, 1234, 500, 16, 8, h)[0][2]);
    }

    /** A text line's height in dp at {@code sp}. */
    private static int line(int sp) {
        return (sp * 4 + 2) / 3;
    }

    private static void fit() {
        int pad = Theme.APP_CARD_PAD_DP;
        int gap = Theme.TARGET_GAP_DP;
        int touch = Theme.APP_TOUCH_DP;
        int arrow = Theme.POS_ARROW_DP;
        int module = PositionPad.moduleHeightPx(Theme.POS_LABEL_DP + Theme.POS_DEFAULT_LINE_DP, Theme.POS_SLIDER_DP, Theme.POS_ROW_GAP_DP, 3 * arrow + 2 * Theme.POS_GAP_DP);
        int card = 3 * arrow + 2 * Theme.POS_GAP_DP + Theme.POS_COL_GAP_DP + Theme.POS_DOWN_COL_DP + 2 * pad + Theme.LAYOUT_MOVE_COL_W_DP + Theme.POS_COL_GAP_DP;
        eq(500, card);
        // the title row: "Position" and the two buttons, whole on one line. Widths are Roboto's at these sizes (the car's font), rounded up: "Position" at 22 sp
        // is 81 dp, "Match height" and "Match distance" at 20 sp are 117 and 138 (the generous TextWidth model gives 505 dp for the 484 and cannot say)
        int sum = 81 + Theme.GAP_DP + Theme.TARGET_GAP_DP;
        for (int text : new int[] {117, 138}) {
            sum += Math.max(Theme.CHOICE_MIN_WIDTH_DP, text + 2 * Theme.BUTTON_PAD_DP);
        }
        eq(22, Theme.TEXT_PRIMARY_SP);
        eq(20, Theme.APP_CHIP_TEXT_SP);
        check(sum <= card - 2 * pad, "title row " + sum + " in " + (card - 2 * pad));
        // heights at 1288 dp of room
        int modes = 2 * pad + line(Theme.TEXT_PRIMARY_SP) + 3 * (gap + Theme.LAYOUT_MODE_BTN_H_DP);
        int canvas = 842 * Theme.LAYOUT_VIEW_ASPECT_H / Theme.LAYOUT_VIEW_ASPECT_W;
        int tools = 4 * touch + 3 * gap;
        int shift = 2 * pad + touch + gap + line(Theme.TEXT_SECONDARY_SP) + 2 * (gap + line(Theme.TEXT_PRIMARY_SP) + gap + touch);
        int presets = 2 * pad + touch;
        int position = 2 * pad + touch + gap + module;
        int[][] at = LayoutStage.plan(1288, Theme.LAYOUT_STACK_UNDER_DP, card, Theme.POS_COL_GAP_DP, Theme.APP_CARD_GAP_DP, new int[] {shift, presets, position});
        int controls = Theme.APP_CARD_GAP_DP + touch + Theme.APP_CARD_GAP_DP + Math.max(modes, Math.max(canvas, tools)) + Theme.APP_CARD_GAP_DP + at[3][0];
        // the scroll room of a 849 dp window (design-48)
        check(controls <= 737, "controls end at " + controls);
    }

    private static void layoutWiring() throws Exception {
        String page = new SourcePins(probeDir).flat("LayoutPage");
        check(page.contains("above.addView(statusLine,newLinearLayout.LayoutParams(0,Theme.WINDOW_WRAP,1f));") && page.indexOf("above.addView(insetLine,") < page.indexOf("\"Resetlayout\""),
                "status, insets, Reset layout in one line");
        check(page.contains("shiftTitle.addView(shiftStyleLayoutChip,") && page.contains("shiftTitle.addView(shiftStyleCarChip,") && !page.contains("WrapRow"), "Shift style on the title row");
        check(page.contains("stage.addView(shiftCard);stage.addView(widgets.custom(\"Positionpresets\",\"\",places));stage.addView(moduleCard);page.addView(stage,"), "the three of the lower part");
        check(page.indexOf("page.addView(stage,") < page.indexOf("note=Ui.text("), "notes last");
        check(page.contains("newLinearLayout.LayoutParams(toolsWidth(tools),Theme.WINDOW_WRAP)") && page.contains("for(Stringchoice:Theme.HUD_CRUISE_CHOICES){"), "the tools keep one width");
        check(page.contains("line.addView(matchRow,matchAt);") && !page.contains("pad.side().addView(matchRow"), "the match buttons are in the title row, not under the pad");
        check(page.contains("positionDot.setVisibility(signal?View.GONE:View.VISIBLE);positionTitle.setVisibility(signal?View.GONE:View.VISIBLE);"), "an arrow: the title is Position alone");
        check(page.contains("line.setMinimumHeight(Ui.dp(context,UiSize.touchDp(Ui.sizeIndex(context))));"), "the title row keeps one height");
    }

    private static void changelog() throws Exception {
        String log = new String(Files.readAllBytes(probeDir.resolve("res/raw/changelog.txt")), StandardCharsets.UTF_8);
        String top = log.substring(log.indexOf("## 1.1.2\n"), log.indexOf("\n## 1.0.0"));
        check(top.startsWith("## 1.1.2\nIn brief: Download maps for Australia and more regions, update the app from inside it, more Malaysian road limits, and roomier Gear tones and Display settings pages.\n"), "the top");
        check(!log.contains("## 1.1.1") && !log.contains("## 1.1.0"), "no entry between");
        List<String> lines = Arrays.asList(top.split("\n"));
        for (String kept : new String[] {
            "- Built-in map updated to 20 Dec 2026, now with Malaysian primary and secondary roads: about twice the length of Malaysian roads you can set a limit on.",
            "- App updates (App > About): check for a new version, read what changed, then download and install it from the app.",
            "- Internet: the app can now go online, only for maps and app updates from GitHub and only when you tap. Android asks you before it installs an update.",
            "- Map editor: a menu to switch between your maps, and a Settings button in the top bar.",
            "- Edit list: an edit that stopped working is highlighted and says why.",
            "- Speed limit > HUD: Sign face, Black or White, for the inside of the sign's ring.",
            "- Speed limit > Edge: more colours (Red, Orange, Amber, Yellow, Green, Blue, Indigo, Violet, Magenta, White) and Police, a flashing red and blue with a safety notice.",
            "- Quick settings: an Edge warning On/Off switch, chosen in Display > Quick button.",
            "- Developer mode (App > About): Include test builds, so the update check also offers pre-release builds, with a Test builds pill while it is on; and a list of the storage the app uses. On the Maps page: a switch for the GPS map change.",
            "- What's new: every version now starts with a short summary.",
            "- Thanks to the members of the Zeekr 7X SG WhatsApp group and of Zeekr Owners Community Malaysia (ZOCM) for feedback and ideas.",
            "- Home, Speed limit card: also says whether the app may use the internet.",
            "- Home, HUD card: \"Navigation view\" on or off, instead of \"Navigation\".",
            "- Speed cameras: alerts on the screen and the HUD now fade in and out smoothly in all 7 looks.",
            "- Downloaded maps: some Singapore roads, near the border and far from it, were treated as Malaysian. Such a download is set aside by itself and the built-in map is used instead; update or remove it on the Maps page.",
            "- Map editor: no more crash when you switch maps, and a GPS position outside the map no longer moves the view away.",
            "- Map editor: the Undo bar goes after 6 seconds and no longer comes back after a light or dark change or a return to the page.",
            "- Map editor: the camera edit list updates at once when you mark a camera.",
            "- Edit list: an edit no longer reads \"road changed\" when its road is on another map.",
            "- Large maps, such as Western Australia and Queensland, load with less memory.",
            "- Map editor and Charging page: they change fully when you switch between light and dark in Settings.",
            "- Charging: Charger kWh keeps up to 3 decimal places, Efficiency also shows for short top-ups, the charging limit on the purple battery bar is a dashed line, and each saved provider has its remove button in the same chip.",
            "- About: Check for updates sits on the right of its card; credits and notices updated for the maps, their sources and contributors."}) {
            check(lines.contains(kept), "kept: " + kept);
        }
        for (String part : new String[] {"Singapore and Peninsular Malaysia stay built in. More regions appear in the list as they are added.",
                "- Maps page: uses the full width, with the built-in map first. The built-in map shows Singapore and Peninsular Malaysia separately, with what a download of each adds, and can be turned off.",
                "- Display, Layout: rearranged so that every control fits on the car's screen; Match height and Match distance stand at the top of the Position card, and Reset area is now Reset layout, above the picture.",
                "- Gear tones and Display (HUD, Rail, Quick button) pages: use the full width, with related settings side by side.",
                "- Gear tones, each gear: the gear tabs fill the card, with the open one highlighted.",
                "- About: the version line also shows the build number, and says \"read only app on the car\"."}) {
            check(top.contains(part), "holds: " + part);
        }
        for (String[] brief : new String[][] {{"1.0.0", "Most features are switched on out of the box, the charging tracker starts sooner, and many layout, power bar and charging fixes."},
                {"0.21.4", "The app no longer closes as it opens; the charging chart shows power and battery with the peak marked."},
                {"0.20.78", "New About cards for licence (Apache-2.0), safety and credits."},
                {"0.20.61", "A round Quick settings button, a shorter default edge length for the blind spot alert and a fix for spoken camera alerts."},
                {"0.20.25", "Every Settings tab keeps a left menu."},
                {"0.13.2", "Chimes no longer cut off navigation voice, the sign and power bar stay on over the app's own screens, and Car readings gets a Regen sweep step."}}) {
            String found = null;
            for (Changelog.Entry e : Changelog.parse(log)) {
                if (e.version.equals(brief[0])) {
                    found = e.summary;
                }
            }
            eq(brief[1], String.valueOf(found));
        }
    }
}
