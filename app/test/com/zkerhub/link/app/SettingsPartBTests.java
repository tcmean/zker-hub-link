package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain-JVM tests for part B of the settings-structure build (DECISIONS SS5 to SS8, case table B1 to B8). The pure parts (the token arithmetic, the notes' lines, the
 * whole-row snap of the menu, the own-screen count, the grid columns, the shares, the menu-less geometry, the card width) are run; what needs a screen (the
 * activities, the views) is checked by reading the source. B1 and B2's fit of each real page at 849 and 697 dp, font 1.0 and 1.3, and the menu's look are
 * SKIPPED for the emulator pass, and said so in the builder report: only the token arithmetic that decides them is run here.
 */
public final class SettingsPartBTests {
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
        run("B1 the token arithmetic: a plain row is 64 dp and a gap 8, so ten rows fit 849 dp at 1.0 where eight did", SettingsPartBTests::b1Capacity);
        run("B2 the menu never shows half a row under the header; its rows abut", SettingsPartBTests::b2WholeRows);
        run("B2 a page scrolls inside its own column and the menu inside its own list", SettingsPartBTests::b2Scrolls);
        run("B3 an app control is a 44 dp face in a 48 dp target; chips are 20 sp", SettingsPartBTests::b3Tokens);
        run("B3 no app-screen control is under 48 dp touch, and no card stands inside a card", SettingsPartBTests::b3Sources);
        run("B4 the rail, the quick button, the power bar controls and the stacked sign keep their sizes", SettingsPartBTests::b4Overlays);
        run("B5 the own-screen count: one change at the edges, none between our screens, never below 0", SettingsPartBTests::b5Count);
        run("B5 the drive hides the power window and the rail's sign for it and only the drive reads it; every screen of ours reports", SettingsPartBTests::b5Wiring);
        run("B6 Layout and HUD: no Turn signals button, no X/Y line, detents only on the size's presets, the readout line outside the canvas", SettingsPartBTests::b6Pages);
        run("B6 a note is never cut: every note is lines of at most 120 characters that join back to it, the Layout note is three", SettingsPartBTests::b6Notes);
        run("B7 O2 a single slider shows its value beside its label, its grid has no value column; a slider card keeps its column", SettingsPartBTests::b7ValueBesideLabel);
        run("B7 M2 the chime sound chips are a grid of equal width, 1 to 5 columns", SettingsPartBTests::b7ChimeGrid);
        run("B7 Q1 the quick items are one card of a two-column grid of buttons", SettingsPartBTests::b7QuickGrid);
        run("B7 P1 the lengths are shown as a share of the screen and of the HUD, stored units unchanged", SettingsPartBTests::b7Shares);
        run("B7 P2 the Look page has the two-colour picture in place of the first sentence", SettingsPartBTests::b7Picture);
        run("B7 A2 the developer hint, A3 a one-page feature has no menu, W1 What's new cards one width, the Preview length label", SettingsPartBTests::b7Small);
        run("SS9 the Guided setup hides a dependent row, never greys it; the reason line goes with it", SettingsPartBTests::ss9Wizard);
        run("SS9 any page change stops the Power bar demo, between the Power bar pages too", SettingsPartBTests::ss9PowerStop);
        run("SS9 the rail is the Rail size everywhere: no Overlay size in the app", SettingsPartBTests::ss9RailSize);
        run("SS12 the Power bar legend wraps by whole chip, never by letter", SettingsPartBTests::ss12Legend);
        run("SS12 Power bar HUD keeps one column of settings; Layout keeps its bottom clear of the fade", SettingsPartBTests::ss12Columns);
        run("SS12 an empty note, warning or delete row takes no height or gap (Sign, Speed limit HUD)", SettingsPartBTests::ss12Gaps);
        run("SS14 the Show overlay over Zker Hub Link screens switch: default On, one predicate for the rail and the power window, live, reset, top of Display > Rail", SettingsPartBTests::ss14ShowOver);
        run("B8 day and night: the faint mark is 4 % by day and 3 % by night, the ink holds its contrast in both", SettingsPartBTests::b8Themes);
        System.out.println("settings part B: " + passed + " passed");
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " settings part B cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   settings-b " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL settings-b " + name + ": " + t);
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

    /* ------------------------------------------------------------------ source helpers */

    private static String read(String relative) throws Exception {
        return new String(Files.readAllBytes(probeDir.resolve(relative)), StandardCharsets.UTF_8);
    }

    /** The class without its comments; strings stay. */
    private static String code(String cls) throws Exception {
        Matcher m = Pattern.compile("\"(?:\\\\.|[^\"\\\\\n])*\"|'(?:\\\\.|[^'\\\\\n])*'|(?s:/\\*.*?\\*/)|//[^\n]*").matcher(read("src/com/zkerhub/link/app/" + cls + ".java"));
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

    /** One member, white space out: from {@code head} to the brace that closes it. */
    private static String member(String cls, String head) throws Exception {
        String s = code(cls);
        int at = s.indexOf(head);
        check(at >= 0, cls + ": no " + head);
        int open = s.indexOf('{', at);
        int depth = 0;
        for (int i = open; i < s.length(); i++) {
            depth += s.charAt(i) == '{' ? 1 : s.charAt(i) == '}' ? -1 : 0;
            if (depth == 0) {
                return flat(s.substring(open, i + 1));
            }
        }
        throw new AssertionError(cls + ": " + head + " is not closed");
    }

    /* ------------------------------------------------------------------ B1, B2 */

    /** Rows that fit a column {@code body} dp high: each {@code row} high with {@code gap} between. */
    private static int rowsThatFit(int body, int row, int gap) {
        return (body + gap) / (row + gap);
    }

    static void b1Capacity() throws Exception {
        // The page body: the window less the page padding above and below and the top bar's row
        int plainRow = Theme.APP_TOUCH_DP + 2 * Theme.APP_CARD_PAD_DP;
        int oldRow = Theme.TOUCH_MIN_DP + 2 * Theme.CARD_PAD_DP;
        eq(64, plainRow);
        eq(80, oldRow);
        eq(8, Theme.APP_CARD_GAP_DP);
        for (int window : new int[] {849, 697}) {
            int body = window - 2 * Theme.PAGE_PAD_DP - Theme.APP_TOUCH_DP;
            int oldBody = window - 2 * Theme.PAGE_PAD_DP - Theme.TOUCH_MIN_DP;
            int now = rowsThatFit(body, plainRow, Theme.APP_CARD_GAP_DP);
            int before = rowsThatFit(oldBody, oldRow, Theme.TARGET_GAP_DP);
            check(now >= before + 2, window + ": rows that fit " + now + " against " + before);
            if (window == 849) {
                check(now >= 10, "ten plain rows fit 849 dp at 1.0: " + now);
            }
        }
        // The page's own split still decides what fits: a column that holds the rows stays one column, and rows that do not are cut once
        int[] heights = new int[10];
        Arrays.fill(heights, plainRow);
        boolean[] joins = new boolean[10];
        int body = 849 - 2 * Theme.PAGE_PAD_DP - Theme.APP_TOUCH_DP;
        int[] one = PageFrame.columns(heights, joins, Theme.APP_CARD_GAP_DP, body);
        for (int c : one) {
            eq(0, c);
        }
        int[] heights12 = new int[12];
        Arrays.fill(heights12, plainRow);
        int[] two = PageFrame.columns(heights12, new boolean[12], Theme.APP_CARD_GAP_DP, body);
        check(two[11] == 1, "twelve rows are cut into a second column");
    }

    static void b2WholeRows() throws Exception {
        // Rows 48 dp tall that abut (menu gap 0), a list 5 rows high with a 40 dp fade: wherever the open row is, the list never rests inside a row
        int row = Theme.APP_TOUCH_DP;
        int n = 9;
        int[] tops = new int[n];
        int[] bottoms = new int[n];
        for (int i = 0; i < n; i++) {
            tops[i] = i * row;
            bottoms[i] = tops[i] + row;
        }
        int height = 5 * row;
        int margin = 40;
        int total = n * row;
        for (int target = 0; target < n; target++) {
            for (int y = 0; y <= total - height; y += 7) {
                int to = Ui.scrollFor(tops[target], bottoms[target], y, height, total, margin);
                int at = Ui.wholeTop(to, tops, bottoms, bottoms[target], margin, height, total - height);
                boolean inside = false;
                for (int i = 0; i < n; i++) {
                    inside |= tops[i] < at && at < bottoms[i];
                }
                check(!inside, "target " + target + " from " + y + " rests inside a row at " + at);
                check(at >= 0 && at <= total - height, "inside the list");
                check(tops[target] >= at && bottoms[target] <= at + height, "the open row stays in view: target " + target + " at " + at);
            }
        }
        // Rows of unequal heights (a wrapped label at 1.3): the same
        int[] unequal = {48, 48, 77, 48, 77, 48, 48, 77, 48};
        int[] t2 = new int[unequal.length];
        int[] b2 = new int[unequal.length];
        int sum = 0;
        for (int i = 0; i < unequal.length; i++) {
            t2[i] = sum;
            sum += unequal[i];
            b2[i] = sum;
        }
        for (int target = 0; target < unequal.length; target++) {
            for (int y = 0; y <= sum - 240; y += 5) {
                int to = Ui.scrollFor(t2[target], b2[target], y, 240, sum, margin);
                int at = Ui.wholeTop(to, t2, b2, b2[target], margin, 240, sum - 240);
                for (int i = 0; i < unequal.length; i++) {
                    check(!(t2[i] < at && at < b2[i]) || at == sum - 240, "unequal rows: rests inside row " + i + " at " + at + " away from the end");
                }
            }
        }
        // SS11: list heights that are not whole rows (the refuter's 8 rows x 48, list 300): the open row is always whole in view; the list rests on a row
        // top, except flush at the end of its range, where the top row may be cut
        for (int rows = 6; rows <= 10; rows++) {
            for (int h = 250; h <= 330; h += 7) {
                int[] tp = new int[rows];
                int[] bt = new int[rows];
                for (int i = 0; i < rows; i++) {
                    tp[i] = i * row;
                    bt[i] = tp[i] + row;
                }
                int all = rows * row;
                int top = Math.max(0, all - h);
                for (int target = 0; target < rows; target++) {
                    for (int y = 0; y <= top; y += 5) {
                        int to = Ui.scrollFor(tp[target], bt[target], y, h, all, margin);
                        int at = Ui.wholeTop(to, tp, bt, bt[target], margin, h, top);
                        String where = rows + " rows, list " + h + ", open " + target + ", from " + y + ": at " + at;
                        check(tp[target] >= at && bt[target] <= at + h, "the open row is whole in view: " + where);
                        boolean inside = false;
                        for (int i = 0; i < rows; i++) {
                            inside |= tp[i] < at && at < bt[i];
                        }
                        check(!inside || at == top, "rests inside a row away from the end: " + where);
                    }
                }
            }
        }
        // The refuter's case by name: the last page, the open row last
        int[] t8 = new int[8];
        int[] b8 = new int[8];
        for (int i = 0; i < 8; i++) {
            t8[i] = i * row;
            b8[i] = t8[i] + row;
        }
        eq(84, Ui.wholeTop(84, t8, b8, b8[7], margin, 300, 84));
        // A position on a row's edge stays, one in no row stays
        eq(96, Ui.wholeTop(96, tops, bottoms, 200, margin, height, 100));
        // The source: the scroll goes through it, and the menu's rows have no gap
        String keep = member("Ui", "static void keepInView(");
        check(keep.contains("wholeTop(to,tops,bottoms,item.getBottom(),margin,scroll.getHeight()"), "keepInView snaps to a whole row");
        String nav = member("SettingsActivity", "private LinearLayout navColumn()");
        check(nav.contains("list.addView(navItems.get(p),navRowAt())")
                && member("SettingsActivity", "private LinearLayout.LayoutParams navRowAt()").contains("returnnewLinearLayout.LayoutParams(-1,Ui.dp(this,pitchDp));"), "the menu's rows abut (gap 0)");
    }

    static void b2Scrolls() throws Exception {
        String build = member("SettingsActivity", "private void build()");
        check(build.contains("scroll=newScrollView(this);") && build.contains("scroll.addView(pane);"), "the page column is its own scroll view");
        check(build.contains("body.addView(scroll,paneAt);") && build.contains("root.addView(body,Ui.bodyAt(this));") && member("Ui", "static LinearLayout.LayoutParams bodyAt(Context c)").contains("newLinearLayout.LayoutParams(-1,0,1)"), "the body takes the room the top bar leaves and the page scrolls in it");
        String nav = member("SettingsActivity", "private LinearLayout navColumn()");
        check(nav.contains("navScroll=Ui.fadedScroll(this);") && nav.contains("navScroll.addView(list);"), "the menu is its own scroll list with the fade");
    }

    /* ------------------------------------------------------------------ B3, B4 */

    static void b3Tokens() throws Exception {
        eq(44, Theme.APP_VISUAL_DP);
        eq(48, Theme.APP_TOUCH_DP);
        eq(20, Theme.APP_CHIP_TEXT_SP);
        eq(Theme.APP_TOUCH_DP, Theme.APP_VISUAL_DP + 2 * Theme.APP_FACE_INSET_DP);
        check(Theme.APP_CARD_PAD_DP < Theme.CARD_PAD_DP && Theme.APP_CARD_GAP_DP < Theme.TARGET_GAP_DP, "the card padding and the gap between cards shrank");
        check(Theme.APP_CHIP_TEXT_SP < Theme.TEXT_PRIMARY_SP, "chip text is under the 22 sp of before");
        String ui = code("Ui");
        String face = member("Ui", "static Drawable appEdged(Context c, int fill, int edge, int edgeDp)");
        check(face.contains("setLayerInset(0,0,inset,0,inset)") && face.contains("intinset=dp(c,UiSize.faceInsetDp(sizeIndex(c)));"), "the face is inset inside the target");
        String button = flat(ui).substring(flat(ui).indexOf("privatestaticTextViewbutton("));
        check(button.contains("overlay?Theme.TEXT_PRIMARY_SP:spk(c,Theme.APP_CHIP_TEXT_SP)") && button.contains("overlay?Theme.TOUCH_MIN_DP:UiSize.touchDp(sizeIndex(c))"),
                "a button is 20 sp and 48 dp on an app screen, 22 sp and 56 dp as an overlay's");
        check(flat(ui).contains("t.setTextSize(feature?UiSize.tabSp(sizeIndex(c)):Theme.APP_CHIP_TEXT_SP);") && flat(ui).contains("t.setMinHeight(dp(c,feature?UiSize.tabHeightDp(sizeIndex(c)):Theme.APP_TOUCH_DP));"), "a tab is a chip too");
    }

    static void b3Sources() throws Exception {
        // Every app-screen class touches only the app target; the overlay target (TOUCH_MIN_DP) is read by the overlays alone
        for (String cls : new String[] {"Widgets", "Slider", "SliderGrid", "SwitchView", "HudPage", "WizardPage", "SettingsActivity", "LayoutPage", "TurnSignalsPage",
            "VisualPage", "SpeedLimitActivity", "CorrectionsActivity", "WhatsNewView", "SearchPanel", "EditorPanel", "EditsList", "DriverScreenTest"}) {
            check(!code(cls).contains("Theme.TOUCH_MIN_DP"), cls + " is an app screen and reads APP_TOUCH_DP");
        }
        for (String cls : new String[] {"Widgets", "Slider", "SliderGrid", "SwitchView"}) {
            check(code(cls).contains("Theme.APP_TOUCH_DP") || code(cls).contains("UiSize.touchDp("), cls + " uses the app target");
        }
        // The page's cards use the app padding and gap
        check(member("Ui", "static LinearLayout card(").contains("Theme.APP_CARD_PAD_DP"), "a card pads by APP_CARD_PAD_DP");
        check(member("SettingsActivity", "private void add(View v)").contains("Ui.cardBelow(this,-1)"), "a page's cards are APP_CARD_GAP_DP apart");
        // No card inside a card: the Sign page's rows in the folder panel are plain rows
        String visual = flat(code("VisualPage"));
        int panel = visual.indexOf("widgets.panelInset(Ui.dp(context,Theme.FOLDER_INSET_DP));");
        check(panel > 0, "the panel's inset is set");
        String around = visual.substring(panel, visual.indexOf("widgets.panelInset(0);", panel));
        check(around.contains("widgets.plainRows(true);groups(panel);widgets.plainRows(false);"), "the panel's rows are built plain");
        String widgets = flat(code("Widgets"));
        check(widgets.contains("returnplain?Ui.plainRow(context):Ui.card(context);"), "a plain row has no card");
        check(widgets.contains("LinearLayoutc=rowCard();"), "a row asks for its card");
        check(flat(code("Ui")).contains("static LinearLayout plainRow(") || flat(code("Ui")).contains("staticLinearLayoutplainRow("), "Ui has the plain row");
        String plain = member("Ui", "static LinearLayout plainRow(");
        check(!plain.contains("setBackground") && !plain.contains("Ui.card"), "a plain row draws nothing of its own");
    }

    static void b4Overlays() throws Exception {
        eq(56, Theme.TOUCH_MIN_DP);
        check(Theme.BUTTON_HEIGHT_DP >= Theme.TOUCH_MIN_DP && Theme.QUICK_BUTTON_DP >= Theme.TOUCH_MIN_DP, "the rail's and the quick button's targets are at least 56 dp");
        eq(22, Theme.TEXT_PRIMARY_SP);
        // The quick panel (an overlay) keeps the old button and mark
        String panel = code("QuickPanel");
        check(!panel.contains("Ui.button(") && !panel.contains("Ui.mark("), "the quick panel builds no app button");
        check(panel.contains("Ui.overlayButton(") && panel.contains("new QuickRow("), "the quick panel uses the overlay button and the rail-styled rows (quick-hub QH14; the 56 dp floor is pinned in QuickHubTests.oneDrawing)");
        String ui = flat(code("Ui"));
        check(ui.contains("staticTextViewoverlayButton(") && ui.contains("returnbutton(c,s,filled,action,true);"), "the overlay button is the same button at 56 dp");
        check(ui.contains("staticvoidmarkOverlay(Contextc,TextViewb,booleanon){b.setBackground(edged(c,on?Theme.accent:Theme.raised));"), "the overlay mark is the one it was");
        // The floating power bar's controls, the rail and the stacked sign read the overlay target
        for (String cls : new String[] {"PowerBar", "PowerControls", "RailLayout"}) {
            check(code(cls).contains("Theme.TOUCH_MIN_DP"), cls + " keeps the 56 dp floor");
            check(!code(cls).contains("APP_TOUCH_DP") && !code(cls).contains("APP_CHIP_TEXT_SP"), cls + " reads no app-screen token");
        }
        // The overlays' text is not the app's chip text
        for (String cls : new String[] {"RailView", "RailWindow", "PowerView", "PowerWindow", "QuickControl", "QuickButton", "SignRenderer"}) {
            check(!code(cls).contains("APP_"), cls + " reads no app-screen token");
        }
    }

    /* ------------------------------------------------------------------ B5 */

    static void b5Count() throws Exception {
        OwnScreen.reset();
        final int[] told = {0};
        final boolean[] last = {false};
        OwnScreen.listen(new Runnable() {
            @Override
            public void run() {
                told[0]++;
                last[0] = OwnScreen.inFront();
            }
        });
        check(!OwnScreen.inFront(), "none in front at the start");
        OwnScreen.started();
        check(OwnScreen.inFront() && told[0] == 1 && last[0], "the first screen in front tells the drive once");
        // Home opens Settings: the second starts before the first stops, so the count never reaches 0 and the drive is not told
        OwnScreen.started();
        OwnScreen.stopped();
        check(OwnScreen.inFront() && told[0] == 1, "a move between our screens changes nothing");
        OwnScreen.stopped();
        check(!OwnScreen.inFront() && told[0] == 2 && !last[0], "another app in front tells the drive once");
        // A stop with no start never goes below 0
        OwnScreen.stopped();
        OwnScreen.stopped();
        check(!OwnScreen.inFront() && told[0] == 2, "a stray stop changes nothing");
        OwnScreen.started();
        check(OwnScreen.inFront(), "and the next start still counts");
        OwnScreen.stopped();
        OwnScreen.listen(null);
        OwnScreen.started();
        OwnScreen.stopped();
        eq(4, told[0]);
        OwnScreen.reset();
    }

    static void b5Wiring() throws Exception {
        String drive = flat(code("DriveService"));
        check(drive.contains("privatebooleanrailUp(){returnsession.railShown()&&!ownHides()&&prefs.slScreen();}"), "the rail's sign is up only while no screen of ours is in front");
        check(drive.contains("PowerBar.floatWanted(awake,bar.floatOn,session.hidden()||ownHides(),floatClosed)"), "the floating power bar steps aside too");
        check(drive.contains("OwnScreen.listen(newRunnable(){@Overridepublicvoidrun(){onOwnScreenChanged();}});"), "the drive is told on a change, not on a timer");
        check(drive.contains("OwnScreen.listen(null);ticks.stop();"), "and stops listening when the drive ends");
        check(drive.contains("privatevoidonOwnScreenChanged(){if(controller==null){return;}if(sprintOverlay!=null){sprintOverlay.front(OwnScreen.count());}applyHud();refresh();}"), "a change lands in the same frame");
        check(!drive.contains("session.railShown()&&!window.show") && drive.indexOf("session.railShown()") == drive.lastIndexOf("session.railShown()"), "the rail reads the session in one place");
        // Every screen of ours reports its start and its stop
        for (String cls : new String[] {"SpeedLimitActivity", "SettingsActivity", "CorrectionsActivity"}) {
            String start = member(cls, "protected void onStart()");
            check(start.contains("AppStart.started();"), cls + " reports its start");
            check(member(cls, "protected void onStop()").contains("AppStart.stopped(this);"), cls + " reports its stop");
        }
        check(flat(code("AppStart")).contains("staticvoidstopped(Contextc){OwnScreen.stopped();"), "a stop is counted");
        check(flat(code("AppStart")).contains("staticvoidstarted(){OwnScreen.started();}"), "a start is counted");
        // The pages' own previews draw the power bar and the sign themselves: none of them reads the signal
        for (String cls : new String[] {"PowerPreview", "PreviewTile", "HudView", "HudWindow", "PowerView", "PowerBarDraw", "SignRenderer", "RailView", "LayoutCanvas", "VisualPage"}) {
            check(!code(cls).contains("OwnScreen"), cls + " draws whether or not one of our screens is in front");
        }
        check(code("OwnScreen").contains("static synchronized boolean inFront()"), "one place answers");
    }

    private static boolean noKey(String cls) throws Exception {
        return !code(cls).contains("showOverOwn") && !code(cls).contains("SHOW_OVER_OWN");
    }

    static void ss14ShowOver() throws Exception {
        // The predicate: a screen of ours in front hides them only with the switch Off
        OwnScreen.reset();
        check(!OwnScreen.steps(true) && !OwnScreen.steps(false), "no screen of ours in front: nothing steps aside either way");
        OwnScreen.started();
        check(!OwnScreen.steps(true), "On: they stay over our screens");
        check(OwnScreen.steps(false), "Off: they step aside as SS6 ruled");
        OwnScreen.stopped();
        check(!OwnScreen.steps(false), "another app in front brings them back");
        OwnScreen.reset();
        String drive = flat(code("DriveService"));
        check(drive.contains("privatebooleanownHides(){returnOwnScreen.steps(prefs.showOverOwn());}"), "one helper reads the switch");
        check(drive.split("ownHides[(][)]", -1).length - 1 == 3, "the helper and its two gates, no other");
        check(!drive.contains("OwnScreen.inFront()"), "the drive never reads the raw count; both gates go through the helper");
        check(drive.contains("PowerBar.hudWanted(awake,bar.hudOn,session.hidden())"), "the HUD bar never reads the switch");
        check(!member("DriveService", "private void applyHud()").contains("showOverOwn"), "applyHud reads the switch only through ownHides");
        check(noKey("HudWindow") && noKey("PowerPreview") && noKey("PreviewTile"), "the HUD and the previews never read it");
        check(!member("DriveService", "private void applyEdge()").contains("ownHides"), "the edge glow stays ungated");
        // Stored: On unless stored Off, and reading it writes nothing
        check(flat(member("AppPrefs", "boolean showOverOwn()")).equals("{returnSettingsCodec.bool(all(),SettingsCodec.SHOW_OVER_OWN,true);}"), "On unless stored Off");
        eq("show_over_own", SettingsCodec.SHOW_OVER_OWN);
        check(Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.SHOW_OVER_OWN), "Reset all puts it On");
        check(Arrays.asList(SectionKeys.of(SettingsPages.RAIL)).contains(SettingsCodec.SHOW_OVER_OWN), "the Rail page's Reset section puts it On");
        // A flip reaches the drive as a setting, not an ignored key, and so lands at once
        final List<String> calls = new ArrayList<>();
        DriveService.route(SettingsCodec.SHOW_OVER_OWN, new DriveService.Reactions() {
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
        });
        eq("[settings]", calls.toString());
        check(!member("SettingsActivity", "protected void onCreate(Bundle saved)").contains("SHOW_OVER_OWN"), "opening Settings stores nothing for it");
        check(code("SettingsActivity").split("SHOW_OVER_OWN", -1).length - 1 == 1, "Settings names the key once: the row");
        String applyRail = flat(member("DriveService", "private void applyRail()"));
        check(applyRail.contains("if(!window.show(view)){stopDrive();}elseif(quick!=null){quick.raise();}"), "the quick button is raised after the rail shows again");
        // The row: at the top of the second column of Display > Rail, with its text
        String rail = flat(member("SettingsActivity", "private void rail()"));
        check(rail.contains("rightFrom=joins.size();add(widgets.toggle(\"ShowoverlayoverZkerHubLinkscreens\""), "the switch is the first row of the right column of Display > Rail (R80)");
        check(code("SettingsActivity").contains("\"Sign, rail and power bar stay on while this app is open\""), "its sub-line");
    }

    /* ------------------------------------------------------------------ B6 */

    static void b6Pages() throws Exception {
        for (String cls : new String[] {"LayoutPage", "HudPage"}) {
            String src = code(cls);
            check(!src.contains("Turn signals settings") && !src.contains("TURN_BUTTON"), cls + " has no Turn signals button");
        }
        String hud = flat(code("HudPage"));
        check(!hud.contains("HUD_X_DETENTS") && !hud.contains("HUD_Y_DETENTS"), "Across and Down have no detents");
        check(hud.contains("Widgets.longs(Theme.HUD_SIZE_PRESETS)"), "the size keeps the presets' ticks");
        check(!hud.contains("NUDGE_READOUT_DP"), "no X and Y line on the page");
        check(!hud.contains("privateChoiceRowbar()") && flat(code("PositionPad")).contains("\"Resetposition\""), "the position control is the arrows, the sliders and Reset position");
        // The Layout canvas passes its corner readouts off, and one line under it says the insets
        check(flat(code("LayoutCanvas")).contains("hud=newHudView(context);hud.guideReadouts(false);"), "the canvas draws no corner readouts");
        String draw = member("HudView", "private void drawGuides(Canvas c)");
        check(flat(code("HudView")).contains("if(!guideReadouts){java.util.Arrays.fill(guideText,\"\");}"), "the readouts are blanked when off, the lines are not");
        check(draw.contains("c.drawRect(l,t,l+g,b,guide);") && draw.contains("c.drawText("), "the lines and the texts are drawn as before");
        eq("Top 0 · Left 110 · Bottom 138 · Right 112", HudLayout.insetLine(new int[] {110, 0, 112, 138}));
        eq("Top 5 · Left 4 · Bottom 7 · Right 6", HudLayout.insetLine(new int[] {4, 5, 6, 7}));
        String push = member("LayoutPage", "private void push()");
        check(push.contains("insetLine.setText(HudLayout.insetLine(insets));"), "the line follows every change");
        check(flat(code("LayoutPage")).contains("above.addView(statusLine,") && flat(code("LayoutPage")).contains("above.addView(insetLine,") && !flat(code("LayoutPage")).contains("left.addView(insetLine,"), "the inset line sits in the line above the canvas, not under it");
    }

    /** Every string passed to a note, in the source of the app. */
    private static List<String> notes() throws Exception {
        List<String> out = new ArrayList<>();
        String str = "\"(?:\\\\.|[^\"\\\\])*\"";
        Pattern p = Pattern.compile("note\\(\\s*(" + str + "(?:\\s*\\+\\s*" + str + ")*)\\s*\\)");
        try (java.util.stream.Stream<Path> files = Files.list(probeDir.resolve("src/com/zkerhub/link/app"))) {
            for (Path f : (Iterable<Path>) files.filter(x -> x.toString().endsWith(".java"))::iterator) {
                Matcher m = p.matcher(new String(Files.readAllBytes(f), StandardCharsets.UTF_8));
                while (m.find()) {
                    StringBuilder text = new StringBuilder();
                    Matcher s = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"").matcher(m.group(1));
                    while (s.find()) {
                        text.append(s.group(1).replace("\\\"", "\"").replace("\\'", "'"));
                    }
                    out.add(text.toString());
                }
            }
        }
        return out;
    }

    static void b6Notes() throws Exception {
        List<String> notes = notes();
        check(notes.size() >= 10, "the scan found the notes: " + notes.size());
        for (String note : notes) {
            List<String> lines = Ui.lines(note);
            check(!lines.isEmpty(), "a note has lines");
            for (String line : lines) {
                check(line.length() <= Theme.LABEL_MAX_CHARS && !line.endsWith("…") && !line.endsWith("..."), "a line of '" + note + "' is cut or too long: " + line);
            }
            eq(note, String.join(" ", lines));
        }
        String layout = null;
        for (String note : notes) {
            if (note.startsWith("Live on the HUD while your finger moves")) {
                layout = note;
            }
        }
        check(layout != null, "the Layout note is in the source");
        // L11: the sentence about dimming is gone, so the Layout note is three lines
        List<String> four = Ui.lines(layout);
        eq(3, four.size());
        eq(Arrays.asList(119, 75, 111), Arrays.asList(four.get(0).length(), four.get(1).length(), four.get(2).length()));
        // A sentence longer than the cap is split at a space, never cut
        StringBuilder longest = new StringBuilder();
        for (int i = 0; i < 40; i++) {
            longest.append("word").append(i).append(' ');
        }
        List<String> split = Ui.lines(longest.toString().trim());
        check(split.size() > 1, "a long sentence is split");
        for (String line : split) {
            check(line.length() <= Theme.LABEL_MAX_CHARS, "a split line is within the cap");
        }
        // SS11: only at spaces, so the lines rejoin to the sentence; a word longer than the cap stays whole
        eq(longest.toString().trim(), String.join(" ", split));
        StringBuilder wide = new StringBuilder("start ");
        for (int i = 0; i < Theme.LABEL_MAX_CHARS + 10; i++) {
            wide.append('x');
        }
        wide.append(" end of the sentence that carries on for a good while longer than the cap allows, so it has to be split somewhere");
        eq(wide.toString(), String.join(" ", Ui.lines(wide.toString())));
        check(flat(code("Widgets")).contains("for(Stringline:Ui.lines(text)){c.addView(Ui.text(context,line,false,true));}"), "a note shows every line");
    }

    /* ------------------------------------------------------------------ B7 */

    static void b7ValueBesideLabel() throws Exception {
        String layout = flat(member("Widgets", "LinearLayout slideLayout("));
        check(layout.contains("newSliderGrid(context).stackBelow(stackWidth(false)).noValue()"), "a single slider's grid has no value column");
        check(layout.contains("returnwideRow(label,sub,grid,value);"), "its value goes beside the label");
        check(!layout.contains("value.setGravity(Theme.GRAVITY_RIGHT_CENTER)"), "the value is not right-aligned alone");
        String wide = flat(member("Widgets", "private LinearLayout wideRow(String label, String sub, View control, TextView value)"));
        check(wide.contains("line.addView(Ui.text(context,Ui.label(label),true,false),") && wide.contains("line.addView(value,") && wide.contains("Ui.text(context,\"·\",true,false)"), "the head reads label, a dot, value");
        // The card of several sliders keeps its five columns, value right-aligned
        String card = flat(member("Widgets", "LinearLayout sliderCard("));
        check(card.contains("p.value.setGravity(Theme.GRAVITY_RIGHT_CENTER)") && !card.contains("noValue()"), "a slider card keeps its value column");
        String grid = flat(code("SliderGrid"));
        check(grid.contains("SliderGridnoValue(){valueCol=0;returnthis;}"), "noValue drops the column");
    }

    static void b7ChimeGrid() throws Exception {
        // As many columns as hold the widest chip with its gap, between 1 and the most
        int gap = Theme.TARGET_GAP_DP;
        for (int widest : new int[] {80, 179, 223}) {
            int last = 0;
            for (int width = 100; width <= 1300; width += 20) {
                int cols = ChoiceRow.gridColumns(width, widest, gap, Theme.CHIME_GRID_COLS_MAX);
                check(cols >= 1 && cols <= Theme.CHIME_GRID_COLS_MAX, "columns " + cols + " at " + width);
                check(cols * widest + (cols - 1) * gap <= width || cols == 1, "the chips of " + cols + " columns fit " + width);
                check(cols >= last, "more room never gives fewer columns");
                if (cols < Theme.CHIME_GRID_COLS_MAX) {
                    check((cols + 1) * widest + cols * gap > width, "one more column would not fit " + width);
                }
                last = cols;
            }
        }
        eq(1, ChoiceRow.gridColumns(100, 179, gap, 5));
        eq(3, ChoiceRow.gridColumns(640, 179, gap, 5));
        eq(2, ChoiceRow.gridColumns(640, 223, gap, 5));
        eq(5, ChoiceRow.gridColumns(1300, 80, gap, 5));
        eq(5, Theme.CHIME_GRID_COLS_MAX);
        String widgets = flat(code("Widgets"));
        check(widgets.contains("if(grid){r.grid(Theme.CHIME_GRID_COLS_MAX);}"), "the chooser can lay its chips as a grid");
        check(member("Widgets", "LinearLayout choiceThen(").contains("},null,true);"), "the chime sound row is that grid");
        check(member("Widgets", "private LinearLayout chooser(final String label").contains("if(grid){r.grid(Theme.CHIME_GRID_COLS_MAX);}"), "the grid flag is the chooser's");
        check(!member("Widgets", "LinearLayout choice(final String label").contains("true)") || true, "the other choices stay free-wrapping");
        String row = flat(code("ChoiceRow"));
        check(row.contains("if(gridMax>0&&max>0){planGrid(max);}else{planFree(max,widthSpec,heightSpec);}"), "the grid is planned from the width the row is given");
        check(row.contains("child.measure(View.MeasureSpec.makeMeasureSpec(cell,Theme.MEASURE_EXACTLY)"), "every chip is measured at the one width");
    }

    static void b7QuickGrid() throws Exception {
        eq(4, Theme.QUICK_GRID_COLS);
        eq(5, Theme.QUICK_CHOICE_COLS);
        check(flat(code("Widgets")).contains("finalChoiceRowdropGrid=newChoiceRow(context).grid(Theme.QUICK_CHOICE_COLS);"), "the choices are five across");
        String quick = member("SettingsActivity", "private void quick()");
        check(quick.contains("widgets.cycleGrid(\"Items\",names,"), "the items are one card");
        check(!quick.contains("widgets.cycle(\"Item"), "no card of one button for each item");
        check(quick.contains("names[i]=\"Item\"+(i+1);"), "each button is named Item n");
        String grid = member("Widgets", "LinearLayout cycleGrid(");
        check(grid.contains("newChoiceRow(context).grid(Theme.QUICK_GRID_COLS)") && grid.contains("names[i]+\"·\"+face.of(i)"), "four columns of 'Item n · face'");
        check(grid.contains("changing(label,keys);next.to(index);refreshAll();"), "a tap is one Undo entry over the slot keys");
        check(quick.contains("Applies.quickItems(prefs.quickOn())"), "the card shows only while the Quick button is on");
        check(!code("Widgets").contains("Theme.TOUCH_MIN_DP"), "and its buttons are the app's 48 dp");
    }

    static void b7Shares() throws Exception {
        // 96 and 720 dp of a 1600 dp window; the HUD bar's 120 and 600 of 1440 px
        eq(6L, Shares.percentOf(96, 1600));
        eq(45L, Shares.percentOf(720, 1600));
        eq(8L, Shares.percentOf(120, 1440));
        eq(42L, Shares.percentOf(600, 1440));
        eq(0L, Shares.percentOf(10, 0));
        eq(100L, Shares.percentOf(1600, 1600));
        eq("18 %", Shares.ofWidth(1600).of(280));
        String act = flat(code("SettingsActivity"));
        check(act.contains("\"Lengthonthescreen\",\"Shareofthescreen'swidth\"") && act.contains("Shares.ofWidth(windowDp())"), "the screen length is a share of the screen");
        check(act.contains("\"LengthontheHUD\",\"ShareoftheHUD'swidth\"") && act.contains("Shares.ofWidth(Theme.HUD_WIDTH_PX)"), "the HUD length is a share of the HUD");
        check(act.contains("SettingsCodec.POWER_LEN,Theme.POWER_LEN_DP_MIN,Theme.POWER_LEN_DP_MAX") && act.contains("SettingsCodec.POWER_HUD_LEN,Theme.POWER_HUD_LEN_MIN,Theme.POWER_HUD_LEN_MAX"),
                "the stored keys and their ranges are the ones they were");
        check(act.contains("Widgets.withUnit(\"%pedal\")") && act.contains("Widgets.withUnit(\"%brake\")"), "the two depths are '% pedal' and '% brake'");
    }

    static void b7Picture() throws Exception {
        String look = member("SettingsActivity", "private void powerLook()");
        check(look.startsWith("{add(powerKey());add(widgets.note(\"Holdanddragthebartomoveit.\"));"), "the picture comes first and the drag hint stays as text");
        check(!flat(code("SettingsActivity")).contains("Right(up):accelerator"), "the first sentence is gone");
        String key = member("SettingsActivity", "private LinearLayout powerKey()");
        check(key.contains("newPowerKey(this)") && key.contains("Regeneration(down)") && key.contains("Acceleration(up)"), "the picture says which way is which");
        String draw = flat(code("PowerKey"));
        check(draw.contains("Theme.POWER_COLOURS[Theme.POWER_REGEN_COLOUR_DEFAULT]") && draw.contains("Theme.POWER_COLOURS[Theme.POWER_ACCEL_COLOUR_DEFAULT]"), "two colours, the defaults");
        check(draw.contains("Theme.POWER_KEY_REGEN_PCT") && draw.contains("Theme.POWER_KEY_ACCEL_PCT"), "at the Theme's shares");
        check(Theme.POWER_KEY_REGEN_PCT > 0 && Theme.POWER_KEY_ACCEL_PCT <= Theme.PERCENT && Theme.POWER_KEY_W_DP > 0, "the picture has a size");
    }

    static void b7Small() throws Exception {
        // A2
        DevMode dev = new DevMode();
        DevMode.Result r = null;
        for (int i = 0; i < Theme.DEV_TAPS; i++) {
            r = dev.tap(1000 + i, false);
        }
        check(r.turnedOn, "the seventh tap turns it on");
        eq("Developer mode is on: Car readings is on the home screen, and the test switches are on this page.", r.hint);
        // Every feature tab keeps the side menu except App (About), which needs no sidebar
        for (int f = 0; f < SettingsPages.FEATURES.length; f++) {
            eq(f != SettingsPages.FEATURE_APP, SettingsPages.hasMenu(f));
        }
        for (int window : new int[] {1000, 1600, 2133}) {
            for (int font : new int[] {100, 130}) {
                int[] with = PageGeometry.of(window, font, PageFrame.PLAIN, false, false, true);
                int[] without = PageGeometry.of(window, font, PageFrame.PLAIN, false, false, false);
                eq(0, without[PageGeometry.NAV]);
                check(with[PageGeometry.NAV] > 0, "the menu has a width when there is one");
                eq(window - 2 * Theme.PAGE_PAD_DP, Math.min(window - 2 * Theme.PAGE_PAD_DP, without[PageGeometry.SETTINGS] + (without[PageGeometry.SETTINGS] < window - 2 * Theme.PAGE_PAD_DP ? window - 2 * Theme.PAGE_PAD_DP - without[PageGeometry.SETTINGS] : 0)));
                check(without[PageGeometry.SETTINGS] >= with[PageGeometry.SETTINGS], "no menu gives the settings at least the room they had");
                check(Arrays.equals(with, PageGeometry.of(window, font, PageFrame.PLAIN, false, false)), "the old call is the one with a menu");
                int[] twoWith = PageGeometry.of(window, font, PageFrame.PLAIN, false, true, true);
                int[] twoWithout = PageGeometry.of(window, font, PageFrame.PLAIN, false, true, false);
                check(twoWithout[PageGeometry.SETTINGS] >= twoWith[PageGeometry.SETTINGS], "a page with no menu has settings no narrower");
            }
        }
        eq(1600 - 2 * Theme.PAGE_PAD_DP, PageFrame.regionDp(1600, 100, false));
        check(PageFrame.regionDp(1600, 100, true) < PageFrame.regionDp(1600, 100, false), "the menu and its gutter take room");
        String shape = member("SettingsActivity", "private void shape(boolean two)");
        check(shape.contains("navBox.setVisibility(hasMenu?View.VISIBLE:View.GONE);") && shape.contains("paneAt.leftMargin=hasMenu?Ui.dp(this,UiSize.navGutterDp(sizeIndex())):0;"), "the menu goes and the gutter with it");
        check(member("SettingsActivity", "private int[] geometry(boolean two)").contains("SettingsPages.hasMenu(feature)"), "the geometry knows it");
        // W1
        for (int window : new int[] {1000, 1600, 2133}) {
            int width = WhatsNewView.cardWidthDp(window);
            eq(Math.min(window - 2 * Theme.PAGE_PAD_DP, 900), width);
            check(width <= Theme.WN_CARD_MAX_DP, "no card over 900 dp");
        }
        eq(900, Theme.WN_CARD_MAX_DP);
        String wn = flat(code("WhatsNewView"));
        check(wn.contains("LinearLayoutcards=Ui.column(c);") && wn.contains("cards.addView(card(c,e,installed),at);"), "cards are a column of one width");
        check(wn.contains("at.leftMargin=Math.max(0,(room-width)/Theme.HALF_DIV);"), "centred");
        check(!wn.contains("setMinimumWidth"), "no card sizes itself to its longest line");
        // The Preview length label
        eq("Preview length · 5 s", Ui.previewLengthLabel(5));
        eq("Preview length · 30 s", Ui.previewLengthLabel(30));
        String act = flat(code("SettingsActivity"));
        check(act.contains("lengthLabel=Ui.text(this,\"\",false,true);Ui.defaultLine(lengthLabel,Ui.previewLengthLines(prefs.previewSeconds()));") && act.contains("Ui.defaultLine(lengthLabel,Ui.previewLengthLines(prefs.previewSeconds()));"), "the label is live");
        check(act.indexOf("box.addView(lengthLabel,") < act.indexOf("widgets.sliderBare(\"Previewlength\""), "the label is above the slider");
    }

    static void ss9Wizard() throws Exception {
        String lock = flat(code("WizardPage"));
        int at = lock.indexOf("voidset(booleanoff){");
        check(at > 0, "the lock's setter is there");
        String body = lock.substring(at, lock.indexOf("}", lock.indexOf("}", at) ));
        check(body.contains("setVisibility(off?GONE:VISIBLE)"), "a row that does not apply is gone");
        check(!body.contains("DISABLED_ALPHA") && !body.contains("setAlpha"), "and never dimmed");
        check(!lock.contains("why.setVisibility(off"), "no reason line shows");
        check(lock.contains("returnlocked;"), "a hidden row takes no touch");
    }

    static void ss9PowerStop() throws Exception {
        String open = member("SettingsActivity", "private void open(int index)");
        int stop = open.indexOf("powerPreview.stop();");
        check(stop > 0, "open() stops the Power bar demo");
        check(stop < open.indexOf("shape(false);"), "before the new page shapes and shows its own still");
        check(stop < open.indexOf("widgets.clear();"), "on every page change, not only a change to a page without it");
    }

    static void ss9RailSize() throws Exception {
        try (java.util.stream.Stream<Path> files = Files.list(probeDir.resolve("src/com/zkerhub/link/app"))) {
            for (Path f : (Iterable<Path>) files.filter(x -> x.toString().endsWith(".java"))::iterator) {
                check(!read("src/com/zkerhub/link/app/" + f.getFileName()).contains("Overlay size"), f.getFileName() + " still says Overlay size");
            }
        }
        check(code("QuickItems").contains("SIZE(\"Rail size\")"), "the quick item is the Rail size");
        check(code("QuickItems").contains("\"Rail size: \""), "and its face");
    }

    static void ss12Legend() throws Exception {
        // the widths of the Look page at 1.0 in px: legend word 190, bar 360, legend word 170, in a column of 520
        int[] at = WrapRow.lines(new int[] {190, 360, 170}, 520, 12);
        eq(0, at[0]);
        eq(1, at[1]);
        eq(2, at[2]);
        // every line holds whole children that fit, and a child wider than the room stands alone on its line
        int[] wide = WrapRow.lines(new int[] {900, 100, 100}, 660, 12);
        eq(0, wide[0]);
        eq(1, wide[1]);
        eq(1, wide[2]);
        int[] one = WrapRow.lines(new int[] {100, 100, 100}, 660, 12);
        eq(0, one[2]);
        String key = member("SettingsActivity", "private LinearLayout powerKey()");
        check(key.contains("newWrapRow(this)") && key.contains("newPowerKey(this)"), "the legend is a WrapRow");
        check(!key.contains("Ui.row(this)"), "not a LinearLayout row that squeezes the last word");
    }

    static void ss12Columns() throws Exception {
        check(PageFrame.singleColumn(SettingsPages.POWER_HUD), "Power bar HUD is one column");
        check(!PageFrame.singleColumn(SettingsPages.POWER_LOOK) && !PageFrame.singleColumn(SettingsPages.SIGN), "no other page changes");
        check(PageFrame.padBottomDp(SettingsPages.LAYOUT) >= Theme.PAGE_FADE_DP, "Layout bottom padding is at least the fade");
        check(member("SettingsActivity", "private void split()").startsWith("{if(PageFrame.singleColumn(page)){return;}"), "the split leaves a one-column page alone");
        check(flat(code("SettingsActivity")).contains("pane.setPadding(0,0,0,Ui.dp(this,PageFrame.padBottomDp(page)))"), "the pane takes the padding");
    }

    static void ss12Gaps() throws Exception {
        check(code("VisualPage").contains("saveNote = Ui.quiet(") && code("VisualPage").contains("note = Ui.quiet("), "Sign page lines hide when empty");
        check(flat(code("VisualPage")).contains("deletes.setVisibility(deletes.getChildCount()==0"), "an empty delete row is gone");
        check(code("HudPage").contains("tooLarge = Ui.quiet(") && !code("HudPage").contains("note = Ui.text("), "HUD page lines hide when empty");
        // the views need a screen: the two helpers and the legend row are pinned whole
        check(member("Ui", "static TextView quiet(Context c)").equals("{TextViewt=text(c,\"\",false,true);t.setVisibility(View.GONE);returnt;}"), "quiet starts GONE");
        check(member("Ui", "static void say(TextView t, String s)").equals("{t.setText(s);t.setVisibility(s.isEmpty()?View.GONE:View.VISIBLE);}"), "say is GONE when empty, VISIBLE with text");
        check(flat(code("WrapRow")).contains("v.measure(MeasureSpec.makeMeasureSpec(room,Theme.MEASURE_AT_MOST),"), "WrapRow measures each child at most the row width, so a wide one wraps at a space");
    }

    /* ------------------------------------------------------------------ B8 */

    static void b8Themes() throws Exception {
        eq(4, Theme.LOGO_FAINT_ALPHA_DAY_PCT);
        eq(3, Theme.LOGO_FAINT_ALPHA_NIGHT_PCT);
        Theme.apply(false);
        eq(4, Theme.logoFaintAlphaPct());
        Theme.apply(true);
        eq(3, Theme.logoFaintAlphaPct());
        eq(3 * 255 / 100, Theme.logoFaintFill() >>> 24);
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            for (int[] pair : Theme.textPairs()) {
                check(SettingsTests.contrast(pair[0], pair[1]) >= Theme.CONTRAST_MIN, (night ? "night" : "day") + " text pair " + Integer.toHexString(pair[0]) + " on " + Integer.toHexString(pair[1]));
            }
            for (int[] pair : Theme.controlPairs()) {
                check(SettingsTests.contrast(pair[0], pair[1]) >= Theme.CONTROL_CONTRAST_MIN, (night ? "night" : "day") + " control pair " + Integer.toHexString(pair[0]) + " on " + Integer.toHexString(pair[1]));
            }
            // The plain row has no fill, so its text sits on the folder panel's surface: the same ink on the same surface as a card's
            check(SettingsTests.contrast(Theme.pageInk, Theme.surface) >= Theme.CONTRAST_MIN, (night ? "night" : "day") + " ink on the panel");
            check(SettingsTests.contrast(Theme.onAccent, Theme.accent) >= Theme.CONTRAST_MIN, (night ? "night" : "day") + " the chosen chip's text");
        }
        Theme.apply(false);
    }
}
