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
 * Plain-JVM tests for the floating power bar's button strip, mini bar and hold nudge (DECISIONS power-float-controls C1, C1a, C2; rows FC1 to
 * FC22). Pure logic (strip placement, button hit, mini geometry, the rail keep-clear, the hide timer, the close state, the nudge) is driven
 * directly; what only a window or an activity wires is a source pin that fails on a plant. The rows only a car or a screen can show (the
 * labels at 1.0 and 1.3 on a real head unit, the touch itself) are listed in the builder report.
 */
public final class PowerControlsTests {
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
        run("FC1 FC4 FC11: the strip sits across the bar's thin side on the side with more room, inside the free area, for every place, size and area", PowerControlsTests::stripPlace);
        run("FC12: a button is at least the touch floor, its width grows with the text size, and a touch finds its button", PowerControlsTests::buttons);
        run("FC2 FC3 FC18: the strip hides after the Theme time, on a second tap, a button, a drag, sleep and Exit, and no timer is left pending", PowerControlsTests::hideTimer);
        run("FC5: Settings names the Power bar page by its name; the activity reads it in onCreate and onNewIntent (Settings already open on Sign shows Power bar)", PowerControlsTests::settingsPage);
        run("FC6 FC19 FC20: Close drops the floating bar and its poll for this drive, Reset and the switch leave it alone, a new drive clears it", PowerControlsTests::closeState);
        run("C4: the strip offers Minimize only for a meter or a bar thicker than the thin bar, Restore on the thin bar a look was minimized into, never Minimize there", PowerControlsTests::stripItems);
        run("C4 FC7 FC8 FC10 FC20: Minimize turns the look into the thin bar in place (never docked), Restore brings it back at its stored place, the state is stored, an older edge mini is migrated, Reset clears it and keeps the places", PowerControlsTests::miniStore);
        run("D31 M1-M3: a minimized meter is the thin bar at the bar look's stored length and thickness, the Theme default when none is stored, never smaller", PowerControlsTests::miniOfMeter);
        run("D31 G1 G2: on a meter a side switch starts the new side from 0 and glides; frames stop at rest; a bar keeps both bands", PowerControlsTests::sideSwitchGlide);
        run("C4 FC7: a bar's thin bar is the longer of 40 % and the touch floor, the thicker of 50 % and 6 dp", PowerControlsTests::miniGeometry);
        run("D13a: the plate takes the light ink in day and night, off it is the page's own theme", PowerControlsTests::inkChoice);
        run("D13d: the text tone reads 4.5:1 over the worst plate for every chosen colour, Fixed and by level, keeps the hue, is cached, and is used by the plate draw only", PowerControlsTests::textTone);
        run("D13e: the text tone cache holds one look's whole rise (a second rise computes no tone), replaces its oldest entry when full, clears on a colour change", PowerControlsTests::toneCache);
        run("D13e: PowerBarDraw.same tells looks apart by every setting the colour function reads, brake included", PowerControlsTests::sameLooks);
        run("D13a: text >= 4.5:1, marks and fills (or their outline) >= 3:1 on the plate, every meter look, both modes, every colour", PowerControlsTests::inkContrast);
        run("D13a: the outline is dark on a light fill and light on a dark one, at every outline of the draw", PowerControlsTests::outlineAdapts);
        run("FC2 FC14 FC17: a hold lifted where it was shows no strip and saves no place; the strip never changes the bar's window or stored place", PowerControlsTests::holdAndBox);
        run("FC13 FC22 C2: the nudge is the rail's, once per hold, fitted to the window, drawn only, and its frames end with it", PowerControlsTests::nudge);
        run("FC1 FC13 wiring pins: the strip is its own window with the rail's flags, no animator, no new permission, flag or Theme-less number", PowerControlsTests::wiring);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " power-controls cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   power-controls " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL power-controls " + name + ": " + t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    /** The drawn thickness in dp of a bar {@code dp} thick (rounded to pixels) at the peak of its hold nudge, in a 56 dp window. */
    private static float grown(int dp, float d) {
        int px = Math.round(dp * d);
        return px * PowerControls.nudgePeak(px, Math.round(56 * d), d) / d;
    }

    private static void near(float expected, float actual, float tol, String message) {
        if (Math.abs(expected - actual) > tol) {
            throw new AssertionError(message + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static void eq(Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static String code(String name) throws Exception {
        String src = new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + name + ".java")), StandardCharsets.UTF_8);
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

    private static Map<String, Object> stored(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    private static boolean inside(int x, int y, int w, int h, int[] area) {
        return x >= 0 && y >= 0 && x + w <= area[0] && y + h <= area[1];
    }

    private static boolean meets(int[] a, int[] b) {
        return a[0] < b[0] + b[2] && a[0] + a[2] > b[0] && a[1] < b[1] + b[3] && a[1] + a[3] > b[1];
    }

    private static final int[][] AREAS = {{1920, 720, 0, 0}, {1920, 660, 0, 60}, {720, 1920, 0, 0}, {960, 720, 0, 0}, {480, 320, 20, 40}, {300, 100, 0, 0}, {200, 1200, 10, 10}};

    /* ------------------------------------------------------------------ the strip */

    static void stripPlace() {
        for (int[] area : AREAS) {
            for (boolean vertical : new boolean[] {false, true}) {
                for (float scale : new float[] {1f, 1.3f}) {
                    int[] strip = PowerControls.stripSize(vertical, 1f, scale, area, 3);
                    check(strip[0] <= area[0] && strip[1] <= area[1], "the strip is cut to the area");
                    int bw = vertical ? 56 : 300;
                    int bh = vertical ? 300 : 56;
                    bw = Math.min(bw, area[0]);
                    bh = Math.min(bh, area[1]);
                    // Every place on a grid of fractions of the room, which takes in each edge and each corner
                    for (int fx = 0; fx <= 4; fx++) {
                        for (int fy = 0; fy <= 4; fy++) {
                            int x = (area[0] - bw) * fx / 4;
                            int y = (area[1] - bh) * fy / 4;
                            int[] bar = {x, y, bw, bh};
                            int[] before = bar.clone();
                            int[] at = PowerControls.stripAt(bar, strip[0], strip[1], vertical, 8, area);
                            check(Arrays.equals(before, bar), "placing the strip never touches the bar's box (FC14)");
                            check(inside(at[0], at[1], strip[0], strip[1], area), "inside the free area at " + Arrays.toString(bar) + " in " + Arrays.toString(area));
                            // The side with more room: below or right when the bar is on the near half, else above or left
                            if (vertical) {
                                int right = area[0] - (x + bw);
                                boolean roomRight = right >= strip[0] + 8;
                                boolean roomLeft = x >= strip[0] + 8;
                                if (roomRight && (right >= x || !roomLeft)) {
                                    eq(x + bw + 8, at[0]);
                                } else if (roomLeft && x > right) {
                                    eq(x - 8 - strip[0], at[0]);
                                }
                                if (roomRight || roomLeft) {
                                    check(!meets(at(at, strip), bar), "beside the bar, not on it");
                                }
                            } else {
                                int below = area[1] - (y + bh);
                                boolean roomBelow = below >= strip[1] + 8;
                                boolean roomAbove = y >= strip[1] + 8;
                                if (roomBelow && (below >= y || !roomAbove)) {
                                    eq(y + bh + 8, at[1]);
                                } else if (roomAbove && y > below) {
                                    eq(y - 8 - strip[1], at[1]);
                                }
                                if (roomBelow || roomAbove) {
                                    check(!meets(at(at, strip), bar), "beside the bar, not on it");
                                }
                            }
                        }
                    }
                }
            }
        }
        // A bar at the bottom puts a horizontal strip above it; one at the top puts it below; across the thin side only
        int[] area = {1920, 720, 0, 0};
        int[] strip = PowerControls.stripSize(false, 1f, 1f, area, 3);
        int[] low = PowerControls.stripAt(new int[] {800, 640, 300, 56}, strip[0], strip[1], false, 8, area);
        check(low[1] + strip[1] <= 640, "above a low bar");
        int[] high = PowerControls.stripAt(new int[] {800, 10, 300, 56}, strip[0], strip[1], false, 8, area);
        check(high[1] >= 66, "below a high bar");
        // The area shrinks (rail moves, rotation): the same call cuts it into the new area again (FC11)
        int[] small = {400, 300, 0, 0};
        int[] cut = PowerControls.stripAt(new int[] {800, 640, 300, 56}, strip[0], strip[1], false, 8, small);
        check(inside(cut[0], cut[1], Math.min(strip[0], small[0]), Math.min(strip[1], small[1]), small), "re-clamped into a smaller area");
    }

    private static int[] at(int[] at, int[] size) {
        return new int[] {at[0], at[1], size[0], size[1]};
    }

    static void buttons() {
        for (float density : new float[] {1f, 1.5f, 2f}) {
            for (float scale : new float[] {0.85f, 1f, 1.3f}) {
                int[] b = PowerControls.buttonSize(density, scale);
                int floor = Math.round(Theme.TOUCH_MIN_DP * density);
                check(b[0] >= floor && b[1] >= floor, "a button is never under the touch floor");
            }
            check(PowerControls.buttonSize(density, 1.3f)[0] > PowerControls.buttonSize(density, 1f)[0], "the button widens with the text size");
        }
        eq(true, Theme.POWER_STRIP_BTN_W_DP >= Theme.TOUCH_MIN_DP && Theme.POWER_STRIP_BTN_H_DP >= Theme.TOUCH_MIN_DP);
        eq("Minimize", Theme.POWER_STRIP_LABELS[PowerControls.MINIMIZE]);
        eq("Settings", Theme.POWER_STRIP_LABELS[PowerControls.SETTINGS]);
        eq("Close", Theme.POWER_STRIP_LABELS[PowerControls.CLOSE]);
        // A touch finds its button in a row and in a column, and none outside
        eq(0, PowerControls.buttonAt(10, 10, false, 88, 72, 264, 72));
        eq(1, PowerControls.buttonAt(100, 10, false, 88, 72, 264, 72));
        eq(2, PowerControls.buttonAt(263, 71, false, 88, 72, 264, 72));
        eq(-1, PowerControls.buttonAt(264, 10, false, 88, 72, 264, 72));
        eq(-1, PowerControls.buttonAt(-1, 10, false, 88, 72, 264, 72));
        eq(0, PowerControls.buttonAt(10, 10, true, 88, 72, 88, 216));
        eq(1, PowerControls.buttonAt(10, 80, true, 88, 72, 88, 216));
        eq(2, PowerControls.buttonAt(10, 215, true, 88, 72, 88, 216));
        eq(-1, PowerControls.buttonAt(10, 216, true, 88, 72, 88, 216));
    }

    /* ------------------------------------------------------------------ the hide timer */

    /** A host that records what the strip window and the one timer are doing. */
    private static final class Fake implements PowerStripState.Host {
        boolean up;
        boolean pending;
        int shows;
        int hides;

        @Override
        public void showStrip() {
            up = true;
            shows++;
        }

        @Override
        public void hideStrip() {
            up = false;
            hides++;
        }

        @Override
        public void arm() {
            pending = true;
        }

        @Override
        public void disarm() {
            pending = false;
        }
    }

    static void hideTimer() throws Exception {
        eq(4000L, Theme.POWER_CONTROLS_HIDE_MS);
        eq(Theme.POWER_CONTROLS_HIDE_MS, Theme.Timing.POWER_CONTROLS_HIDE.ms);
        // A tap shows it with its timer; the timer running out hides it and leaves nothing pending
        Fake f = new Fake();
        PowerStripState s = new PowerStripState(f);
        s.tapBar();
        check(f.up && f.pending && s.shown(), "a tap shows the strip and arms the one timer");
        s.timeout();
        check(!f.up && !f.pending && !s.shown(), "the timer hides it");
        // A second tap on the bar
        s.tapBar();
        s.tapBar();
        check(!f.up && !f.pending, "a second tap hides it, and its timer is cancelled (FC18)");
        // Every other way it goes, with the timer still armed before: a button, a drag start, sleep, Exit, a window that goes away
        for (String why : new String[] {"button", "drag", "sleep", "exit", "teardown"}) {
            s.tapBar();
            check(f.up && f.pending, why);
            s.hide();
            check(!f.up && !s.shown(), why + ": the strip is down");
            check(!f.pending, why + ": no hide timer left pending (FC18)");
        }
        // A hide with nothing up is safe and leaves nothing armed
        s.hide();
        s.hide();
        check(!f.pending && !f.up, "hide twice");
        // The tap that follows a hide shows it again
        int shows = f.shows;
        s.tapBar();
        eq(shows + 1, f.shows);
        // The window pins: the real timer is Anim.after on the Theme timing, cancelled by the same runnable, and hide cancels it
        String strip = flat(code("PowerStrip"));
        check(strip.contains("publicvoidarm(){Anim.cancel(timeout);Anim.after(Theme.Timing.POWER_CONTROLS_HIDE,timeout);}"), "the timer is the Theme timing, one at a time");
        check(strip.contains("publicvoiddisarm(){Anim.cancel(timeout);}"), "disarm cancels the same runnable");
        check(strip.contains("voidhide(){state.hide();}") && strip.contains("privatevoidpress(intbutton){state.hide();"), "a button and a hide go through the state, which cancels the timer");
        String win = flat(code("PowerWindow"));
        check(win.contains("voidhide(){strip.hide();view.release();"), "the window's hide (sleep, Exit, teardown, Close) takes the strip and its timer");
        check(win.contains("publicvoiddragStart(){if(look==null){return;}strip.hide();"), "a drag start hides the strip (FC2)");
        String drive = flat(code("DriveService"));
        check(drive.contains("powerWindow.hide();powerWindow=null;"), "the end of the drive hides it (Exit)");
        String view = flat(code("PowerView"));
        check(view.contains("host.dragStart();nudge.start();"), "the hold is a drag; no tap follows it");
        check(view.contains("if(was){host.dragEnd(cancelled);}elseif(tap){host.tap();}"), "a drag tells the host of the drop, never of a tap");
    }

    /* ------------------------------------------------------------------ Settings */

    static void settingsPage() throws Exception {
        // the name is a "feature/page" key; a name from before the grouping still opens the page that replaced it; no name, or an unknown one, is no page (SS2, refuter-02 row 3)
        eq(SettingsPages.POWER_LOOK, PowerControls.pageOf("Power bar"));
        eq(SettingsPages.POWER_SCREEN, PowerControls.pageOf("Power bar/Screen"));
        eq(SettingsPages.SIGN, PowerControls.pageOf("Sign"));
        eq(-1, PowerControls.pageOf(null));
        eq(-1, PowerControls.pageOf("Nonsense"));
        eq(-1, PowerControls.pageOf("Power bar/Nonsense"));
        for (int p = 0; p < SettingsPages.KEYS.length; p++) {
            eq(p, PowerControls.pageOf(SettingsPages.KEYS[p]));
        }
        String win = flat(code("PowerWindow"));
        // quick-hub QH10: the button and the quick panel's rows open Settings through the one link, which names the page by its "feature/page" key
        String link = flat(code("SettingsLink"));
        check(win.contains("SettingsLink.open(context,SettingsPages.POWER_SCREEN)"), "the button names the Power bar Screen page, through the link");
        check(link.contains("newIntent(context,SettingsActivity.class).putExtra(PowerControls.EXTRA_PAGE,SettingsPages.KEYS[page])"), "and the link names it by its key");
        check(link.contains(".addFlags(Theme.INTENT_NEW_TASK|Theme.INTENT_SINGLE_TOP)"), "it opens as the rail's Settings button does: one task, one instance");
        String act = flat(code("SettingsActivity"));
        check(act.contains("intnamed=saved==null?PowerControls.pageOf(getIntent().getStringExtra(PowerControls.EXTRA_PAGE)):-1;if(named>=0){page=named;"), "onCreate opens the named page, not on a recreate");
        String onNew = act.substring(act.indexOf("protectedvoidonNewIntent(Intentintent)"));
        onNew = onNew.substring(0, onNew.indexOf("privatevoidapplyTheme()"));
        check(onNew.contains("intnamed=PowerControls.pageOf(intent.getStringExtra(PowerControls.EXTRA_PAGE));if(named<0){return;}"), "a name that is no page changes nothing");
        // the named page opens through goTo, which builds the menu of the page's feature again before it opens it (refuter-02 row 4: the side menu was left on the old feature)
        check(onNew.contains("goTo(named);"), "Settings already open on Sign opens Power bar, in its feature");
        String goTo = act.substring(act.indexOf("privatevoidgoTo(inttarget)"));
        goTo = goTo.substring(0, goTo.indexOf("}privatevoid") + 1);
        check(goTo.contains("feature=f;") && goTo.contains("navBox.removeAllViews();navBox.addView(navColumn(),navAt());open(target);showFeature();"), "the menu is made again for the page's feature, then the page opens: " + goTo);
        check(onNew.contains("if(wizardOn){endWizard();}") && onNew.contains("if(whatsNewShown){closeWhatsNew();}"), "the setup and What's new give way");
        // Back is the rail's Settings button's: the same flags and no new task affinity or taskbar entry
        String drive = flat(code("DriveService"));
        check(drive.contains("startActivity(newIntent(this,SettingsActivity.class).addFlags(Theme.INTENT_NEW_TASK|Theme.INTENT_SINGLE_TOP));"), "the rail's own button is unchanged");
        // The manifest keeps the one private single-top instance, no new activity
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        check(manifest.contains("SettingsActivity\" android:exported=\"false\" android:launchMode=\"singleTop\""), "Settings is private and single-top");
    }

    /* ------------------------------------------------------------------ Close */

    static void closeState() throws Exception {
        // The poll: a closed bar with the HUD bar off has none; with the HUD bar on it still polls for it
        check(PowerBar.floatWanted(true, true, false, false), "open and wanted");
        check(!PowerBar.floatWanted(true, true, false, true), "closed is not wanted");
        check(!PowerBar.pollWanted(PowerBar.floatWanted(true, true, false, true) && true, false), "Close with the HUD bar off stops the poll (FC19)");
        check(PowerBar.pollWanted(PowerBar.floatWanted(true, true, false, true), true), "the HUD bar's own poll goes on");
        for (boolean awake : new boolean[] {false, true}) {
            for (boolean on : new boolean[] {false, true}) {
                for (boolean hidden : new boolean[] {false, true}) {
                    eq(PowerBar.floatWanted(awake, on, hidden), PowerBar.floatWanted(awake, on, hidden, false));
                    check(!PowerBar.floatWanted(awake, on, hidden, true), "closed beats every other state");
                }
            }
        }
        // The state is the drive's field: Close sets it, Show again and a new drive clear it, and with no drive running there is no line
        DriveService.showFloatAgain();
        check(!DriveService.floatHidden(), "no drive running, no Hidden line");
        DriveService.closeFloat();
        check(!DriveService.floatHidden(), "closed with no drive running still shows no line");
        DriveService.showFloatAgain();
        String drive = flat(code("DriveService"));
        check(drive.contains("privatestaticvolatilebooleanfloatClosed;") && drive.contains("staticvoidcloseFloat(){floatClosed=true;Runnablewatcher=floatWatcher;if(watcher!=null){watcher.run();}}") && drive.contains("staticvoidshowFloatAgain(){floatClosed=false;}"), "one drive field");
        check(drive.contains("staticbooleanfloatHidden(){returnrunning&&floatClosed;}"), "the line needs a running drive");
        check(drive.contains("privatevoidbeginDrive(){//") || drive.contains("privatevoidbeginDrive(){floatClosed=false;"), "a new drive clears it");
        check(drive.contains("PowerBar.floatWanted(awake,bar.floatOn,session.hidden()||ownHides(),floatClosed)"), "the drive reads it in floatWanted");
        check(drive.contains("powerWindow.apply(floating,bar);") && !drive.contains("obstacle("), "the drive places the window with no rail obstacle (C4, power-bar: no keep-out from the rail)");
        // Close hides the window at once and sets the field; Reset and the switch never name it
        String win = flat(code("PowerWindow"));
        check(win.contains("publicvoidclose(){DriveService.closeFloat();hide();}"), "Close closes for this drive and hides now");
        for (String file : new String[] {"SettingsCodec", "SectionKeys", "AppPrefs"}) {
            check(!code(file).contains("floatClosed") && !code(file).contains("closeFloat") && !code(file).contains("showFloatAgain"), file + " leaves the closed state alone (Reset, the switch)");
        }
        // The page: the line and its button only while closed; Show again clears it, no stored key
        String act = flat(code("SettingsActivity"));
        String page = act.substring(act.indexOf("private<VextendsView>voidjoinWhen("), act.indexOf("privatevoidquick()"));
        check(page.contains("\"Hiddenforthisdrive\"") && page.contains("\"Showagain\"") && page.contains("DriveService.showFloatAgain();widgets.refreshAll();"), "the page's line and button");
        check(page.contains("closed.setVisibility(DriveService.floatHidden()?View.VISIBLE:View.GONE);"), "shown only while hidden for this drive");
        // C2b: Close tells an open Settings at once (a watcher set while it is in front); with none open nothing happens
        final int[] told = {0};
        DriveService.watchFloat(new Runnable() {
            @Override
            public void run() {
                told[0]++;
            }
        });
        DriveService.closeFloat();
        eq(1, told[0]);
        DriveService.watchFloat(null);
        DriveService.closeFloat();
        eq(1, told[0]);
        DriveService.showFloatAgain();
        check(act.contains("DriveService.watchFloat(newRunnable(){@Overridepublicvoidrun(){widgets.refreshAll();}});"), "Settings asks to be told while it is in front");
        check(act.contains("protectedvoidonPause(){stopNotifTick();prefs.unlisten(changed);DriveService.watchFloat(null);"), "and stops asking when it leaves");
        check(!act.contains("removeExtra"), "removeExtra is gone (a recreate has saved state)");
    }

    /* ------------------------------------------------------------------ the strip's buttons per look (C4) */

    private static PowerBar.Look meterLook(Object... kv) {
        Map<String, Object> m = stored(SettingsCodec.POWER_SCREEN_ANALOG, true, SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_SWEEP);
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return PowerBar.look(m);
    }

    /* ------------------------------------------------------------------ D31: the thin bar of a meter, the one-side glide */

    static void miniOfMeter() throws Exception {
        int[] area = {1920, 720, 0, 0};
        for (float density : new float[] {1f, 1.5f, 2f}) {
            // M2: nothing stored for the bar look: the Theme default, whatever the horizontal or vertical direction
            for (int orient : new int[] {PowerBar.HORIZONTAL, PowerBar.VERTICAL}) {
                PowerBar.Look none = meterLook(SettingsCodec.POWER_ORIENT, orient, SettingsCodec.POWER_MINI, true);
                int[] m = PowerControls.miniSize(none, density, area);
                eq(Math.round(Theme.POWER_MINI_LEN_DEFAULT_DP * density), none.vertical() ? m[3] : m[2]);
                eq(Math.round(Theme.POWER_MINI_THICK_DEFAULT_DP * density), none.vertical() ? m[2] : m[3]);
            }
            // M1 / M3: a stored length and thickness over the default are used; under it, the default holds
            for (int len : new int[] {Theme.POWER_LEN_DP_MIN, 152, 160, 280, 504, Theme.POWER_LEN_DP_MAX}) {
                for (int thick : new int[] {Theme.POWER_THICK_DP_MIN, 6, 14, 24, 60, Theme.POWER_THICK_DP_MAX}) {
                    PowerBar.Look look = meterLook(SettingsCodec.POWER_LEN, len, SettingsCodec.POWER_THICK, thick, SettingsCodec.POWER_MINI, true);
                    int[] m = PowerControls.miniSize(look, density, area);
                    int drawnLen = look.vertical() ? m[3] : m[2];
                    int drawnThick = look.vertical() ? m[2] : m[3];
                    eq(Math.round(Math.max(len, Theme.POWER_MINI_LEN_DEFAULT_DP) * density), drawnLen);
                    eq(Math.round(Math.max(thick, Theme.POWER_MINI_THICK_DEFAULT_DP) * density), drawnThick);
                    check(drawnLen >= Math.round(Theme.POWER_MINI_LEN_DEFAULT_DP * density) && drawnThick >= Math.round(Theme.POWER_MINI_THICK_DEFAULT_DP * density), "never smaller than the default");
                }
            }
            // only one of the two stored: the other is the default
            PowerBar.Look lenOnly = meterLook(SettingsCodec.POWER_LEN, 400, SettingsCodec.POWER_MINI, true);
            int[] lo = PowerControls.miniSize(lenOnly, density, area);
            eq(Math.round(400 * density), lenOnly.vertical() ? lo[3] : lo[2]);
            eq(Math.round(Theme.POWER_MINI_THICK_DEFAULT_DP * density), lenOnly.vertical() ? lo[2] : lo[3]);
        }
        // a stored value equal to the unset default still counts as stored
        PowerBar.Look same = meterLook(SettingsCodec.POWER_LEN, Theme.POWER_LEN_DP_DEFAULT, SettingsCodec.POWER_MINI, true);
        eq(Theme.POWER_LEN_DP_DEFAULT, Math.round(PowerControls.thinLenDp(same)));
        eq(Theme.POWER_MINI_LEN_DEFAULT_DP, Math.round(PowerControls.thinLenDp(meterLook(SettingsCodec.POWER_MINI, true))));
    }

    static void sideSwitchGlide() throws Exception {
        final int[] loops = {0, 0};
        final long[] now = {1000};
        PowerGlide g = new PowerGlide(new Anim.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        }, new PowerGlide.Loop() {
            @Override
            public void start() {
                loops[0]++;
            }

            @Override
            public void stop() {
                loops[1]++;
            }
        });
        // G1: a one-side look drawn with accel 0.6, then regen 0.4: glides continuously across 0 from +0.6 to -0.4 without jumping
        g.oneSide(true);
        g.to(0.6, 0);
        now[0] += Theme.POWER_GLIDE_MS + 1;
        g.frame();
        eq(0.6, g.accel());
        g.to(0, 0.4);
        eq(0.0, g.regen());
        eq(0.6, g.accel());
        now[0] += Theme.POWER_GLIDE_MS / 2;
        check(g.accel() > 0 && g.accel() < 0.6 && g.regen() == 0, "halfway from +0.6 to -0.4 is +0.1: " + g.accel());
        now[0] += Theme.POWER_GLIDE_MS / 4;
        check(g.regen() > 0 && g.regen() < 0.4 && g.accel() == 0, "past 0 the new side is between 0 and its value: " + g.regen());
        now[0] += Theme.POWER_GLIDE_MS;
        eq(0.4, g.regen());
        // and back seamlessly across 0 from -0.4 to +0.7
        g.to(0.7, 0);
        eq(0.0, g.accel());
        eq(0.4, g.regen());
        now[0] += Theme.POWER_GLIDE_MS + 1;
        eq(0.7, g.accel());
        // the same side again glides from where it is, not from 0
        g.to(0.2, 0);
        now[0] += Theme.POWER_GLIDE_MS / 2;
        check(g.accel() > 0.2 && g.accel() < 0.7, "the same side glides from the drawn value: " + g.accel());
        // G2: frames only while moving: at rest the loop stops
        now[0] += Theme.POWER_GLIDE_MS + 1;
        int stops = loops[1];
        g.frame();
        check(loops[1] == stops + 1 && !g.active(), "at rest the loop stops");
        // a two-side look (the bar) keeps both bands moving as before: no reset
        PowerGlide bar = new PowerGlide(new Anim.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        }, new PowerGlide.Loop() {
            @Override
            public void start() {
            }

            @Override
            public void stop() {
            }
        });
        bar.to(0.6, 0);
        now[0] += Theme.POWER_GLIDE_MS + 1;
        bar.to(0, 0.4);
        eq(0.6, bar.accel());
        // wiring: every view of a meter says so
        for (String name : new String[] {"PowerView", "PowerPreview", "HudView"}) {
            check(flat(code(name)).contains("lide.oneSide(meter);"), name + " tells the glide a meter shows one side");
        }
    }

    static void stripItems() throws Exception {
        // A bar thicker than the thin bar it would become offers Minimize; one that is not thicker does not (the Theme floor is the threshold)
        for (int thick = Theme.POWER_THICK_DP_MIN; thick <= Theme.POWER_THICK_DP_MAX; thick++) {
            PowerBar.Look bar = PowerBar.look(stored(SettingsCodec.POWER_THICK, thick));
            int thin = Math.max(thick * Theme.POWER_MINI_THICK_PCT / Theme.PERCENT, Theme.POWER_MINI_THICK_MIN_DP);
            eq(thick > thin, PowerControls.canMinimize(bar));
            eq(thick > Theme.POWER_MINI_THICK_MIN_DP, PowerControls.canMinimize(bar));
            int[] items = PowerControls.items(bar);
            if (thick > thin) {
                check(Arrays.equals(new int[] {PowerControls.MINIMIZE, PowerControls.SETTINGS, PowerControls.CLOSE}, items), "a thick bar offers Minimize, Settings, Close at " + thick);
            } else {
                check(Arrays.equals(new int[] {PowerControls.SETTINGS, PowerControls.CLOSE}, items), "a thin bar offers Settings and Close only at " + thick + ": " + Arrays.toString(items));
            }
        }
        // The default bar is not thin; the thinnest are
        check(PowerControls.canMinimize(PowerBar.look(new HashMap<String, Object>())), "the default bar can minimize");
        check(!PowerControls.canMinimize(PowerBar.look(stored(SettingsCodec.POWER_THICK, Theme.POWER_MINI_THICK_MIN_DP))), "a 6 dp bar is the thin bar");
        // A meter always offers Minimize, whatever the bar's own thickness is
        for (int thick : new int[] {Theme.POWER_THICK_DP_MIN, Theme.POWER_MINI_THICK_MIN_DP, Theme.POWER_THICK_DP_DEFAULT, Theme.POWER_THICK_DP_MAX}) {
            PowerBar.Look meter = meterLook(SettingsCodec.POWER_THICK, thick);
            check(meter.meterShown() && Arrays.equals(new int[] {PowerControls.MINIMIZE, PowerControls.SETTINGS, PowerControls.CLOSE}, PowerControls.items(meter)), "a meter offers Minimize at " + thick);
        }
        // Minimized: Restore in the first place, never Minimize, for the bar and the meter alike
        for (PowerBar.Look look : new PowerBar.Look[] {PowerBar.look(stored(SettingsCodec.POWER_MINI, true)), meterLook(SettingsCodec.POWER_MINI, true),
                PowerBar.look(stored(SettingsCodec.POWER_MINI, true, SettingsCodec.POWER_THICK, 2))}) {
            check(Arrays.equals(new int[] {PowerControls.RESTORE, PowerControls.SETTINGS, PowerControls.CLOSE}, PowerControls.items(look)), "a minimized look offers Restore, Settings, Close");
        }
        eq(4, Theme.POWER_STRIP_LABELS.length);
        eq("Restore", Theme.POWER_STRIP_LABELS[PowerControls.RESTORE]);
        check(Theme.POWER_STRIP_ICONS.length == 3 && Theme.POWER_STRIP_ICONS[2].length == 4, "Restore has an icon (a square)");
        // A strip of two buttons is shorter than one of three; both cut to the area
        for (int[] area : AREAS) {
            for (boolean vertical : new boolean[] {false, true}) {
                int[] two = PowerControls.stripSize(vertical, 1f, 1f, area, 2);
                int[] three = PowerControls.stripSize(vertical, 1f, 1f, area, 3);
                check(two[0] <= area[0] && two[1] <= area[1] && three[0] <= area[0] && three[1] <= area[1], "cut to the area");
                check(vertical ? two[1] < three[1] || three[1] == area[1] : two[0] < three[0] || three[0] == area[0], "two buttons are shorter than three");
            }
        }
        // The window offers what the look says, and a touch presses the item its button shows
        String win = flat(code("PowerWindow"));
        check(win.contains("strip.tapBar(newint[]{winX,winY,winW,winH},look.vertical(),window.freeArea(),PowerControls.items(look));"), "the tap offers the look's items");
        String strip = flat(code("PowerStrip"));
        check(strip.contains("press(items[pressed]);"), "a touch presses the item its button shows");
        check(strip.contains("elseif(button==PowerControls.RESTORE){actions.restore();}"), "Restore acts");
    }

    /* ------------------------------------------------------------------ minimize into the thin bar (C4) */

    static void miniStore() throws Exception {
        PowerBar.Look d = PowerBar.look(new HashMap<String, Object>());
        eq(false, d.mini);
        eq(true, PowerBar.look(stored(SettingsCodec.POWER_MINI, true)).mini);
        check(!d.sameAs(PowerBar.look(stored(SettingsCodec.POWER_MINI, true))), "minimized reaches the look, so the window follows it");
        // The thin bar's own place: default, clamped, and the older build's docked edge read as that edge (migration)
        eq(Theme.POWER_FLOAT_X_DEFAULT, PowerBar.miniX(new HashMap<String, Object>()));
        eq(Theme.POWER_FLOAT_Y_DEFAULT, PowerBar.miniY(new HashMap<String, Object>()));
        eq(1234, PowerBar.miniX(stored(SettingsCodec.POWER_MINI_X, 1234)));
        eq(Options.FINE_MAX, PowerBar.miniX(stored(SettingsCodec.POWER_MINI_X, 99999)));
        eq(0, PowerBar.miniX(stored(SettingsCodec.POWER_MINI_X, -5)));
        eq(Options.FINE_MAX, PowerBar.miniY(stored(SettingsCodec.POWER_MINI_Y, 99999)));
        eq(0, PowerBar.miniY(stored(SettingsCodec.POWER_MINI_Y, -5)));
        eq(0, PowerBar.miniX(stored(SettingsCodec.POWER_MINI_EDGE, 0)));
        eq(Options.FINE_MAX, PowerBar.miniX(stored(SettingsCodec.POWER_MINI_EDGE, 1)));
        eq(Options.FINE_MAX, PowerBar.miniX(stored(SettingsCodec.POWER_MINI_EDGE, 7)));
        eq(0, PowerBar.miniX(stored(SettingsCodec.POWER_MINI_EDGE, -3)));
        eq(2500, PowerBar.miniX(stored(SettingsCodec.POWER_MINI_EDGE, 1, SettingsCodec.POWER_MINI_X, 2500)));
        // An older store (minimized to the right edge at a height) shows as the thin bar at that edge and height, inside the area, then follows C4
        Map<String, Object> old = stored(SettingsCodec.POWER_MINI, true, SettingsCodec.POWER_MINI_EDGE, 1, SettingsCodec.POWER_MINI_Y, 3000);
        PowerBar.Look oldLook = PowerBar.look(old);
        int[] area = {1600, 849, 0, 0};
        int[] m = PowerControls.miniSize(oldLook, 1f, area);
        int[] at = PowerBar.floatBox(PowerBar.miniX(old), PowerBar.miniY(old), m[0], m[1], area);
        eq(area[0], at[0] + m[0]);
        eq(RailDrag.finePx(3000, area[1], m[1]), at[1]);
        // Reset: minimized is a look key (the page's and the global Reset bring the full look back); the thin bar's place and the old edge are places and survive both
        Set<String> reset = new HashSet<>(Arrays.asList(SettingsCodec.RESET_KEYS));
        Set<String> section = new HashSet<>(Arrays.asList(SectionKeys.of(SettingsPages.POWER_SCREEN)));
        check(reset.contains(SettingsCodec.POWER_MINI) && section.contains(SettingsCodec.POWER_MINI), "Reset clears minimized (FC20)");
        for (String place : new String[] {SettingsCodec.POWER_MINI_X, SettingsCodec.POWER_MINI_Y, SettingsCodec.POWER_MINI_EDGE}) {
            check(!reset.contains(place) && !section.contains(place), "Reset keeps " + place + " (FC20)");
            for (int p = 0; p < SettingsPages.NAMES.length; p++) {
                check(!Arrays.asList(SectionKeys.of(p)).contains(place), "no section owns " + place);
            }
        }
        check(new HashSet<>(Arrays.asList(SettingsCodec.POWER_MINI, SettingsCodec.POWER_MINI_X, SettingsCodec.POWER_MINI_Y, SettingsCodec.POWER_MINI_EDGE)).size() == 4 && SettingsCodec.POWER_MINI_X.startsWith("pw_"), "key names");
        // Stored keys are the preferences' own, so a new drive and a restart of the app show the same state (FC10): nothing of it is in DriveService or a session
        for (String file : new String[] {"DriveService", "QuickSession", "PowerView", "PowerStrip"}) {
            check(!code(file).contains("POWER_MINI"), file + " keeps no copy of the minimized state");
        }
        // Minimize turns the look into the thin bar where it was: centred on the look's window, inside the area, never docked or hidden
        for (int[] a : new int[][] {{1600, 849, 0, 0}, {1600, 697, 0, 0}, {720, 1920, 0, 0}, {300, 100, 0, 0}}) {
            for (int[] full : new int[][] {{700, 490}, {280, 56}, {56, 280}, {400, 400}}) {
                int fw = Math.min(full[0], a[0]);
                int fh = Math.min(full[1], a[1]);
                for (int fx = 0; fx <= 4; fx++) {
                    for (int fy = 0; fy <= 4; fy++) {
                        int[] box = {(a[0] - fw) * fx / 4, (a[1] - fh) * fy / 4, fw, fh};
                        int[] before = box.clone();
                        int[] thin = {Math.min(112, a[0]), Math.min(56, a[1])};
                        int[] to = PowerControls.miniAt(box, thin[0], thin[1], a);
                        check(Arrays.equals(before, box), "minimizing never changes the look's own box");
                        check(inside(to[0], to[1], thin[0], thin[1], a), "inside the area at " + Arrays.toString(box) + " in " + Arrays.toString(a));
                        int cx = box[0] + fw / 2;
                        int cy = box[1] + fh / 2;
                        boolean freeX = cx - thin[0] / 2 >= 0 && cx - thin[0] / 2 + thin[0] <= a[0];
                        boolean freeY = cy - thin[1] / 2 >= 0 && cy - thin[1] / 2 + thin[1] <= a[1];
                        if (freeX) {
                            check(Math.abs(to[0] + thin[0] / 2 - cx) <= 1, "centred across at " + Arrays.toString(box));
                        }
                        if (freeY) {
                            check(Math.abs(to[1] + thin[1] / 2 - cy) <= 1, "centred down at " + Arrays.toString(box));
                        }
                    }
                }
            }
        }
        // A look in the middle of the area is not moved to an edge
        int[] mid = PowerControls.miniAt(new int[] {600, 300, 400, 200}, 112, 56, new int[] {1600, 849, 0, 0});
        check(mid[0] > 0 && mid[0] + 112 < 1600 && mid[1] > 0 && mid[1] + 56 < 849, "in the middle stays in the middle");
        // The window pins: Minimize writes the switch and the thin bar's own place and never the look's stored place; Restore clears the switch only; a drag of the thin bar stores its own place
        String win = flat(code("PowerWindow"));
        String minimize = win.substring(win.indexOf("voidminimizeBar(){"), win.indexOf("privatevoidrestoreBar(){"));
        String ctl = flat(code("PowerControls"));
        check(ctl.contains("miniAt(newint[]{winX,winY,winW,winH},mini[0],mini[1],area)") && ctl.contains("w.put(SettingsCodec.POWER_MINI,true);w.put(SettingsCodec.POWER_MINI_X,fine[0]);w.put(SettingsCodec.POWER_MINI_Y,fine[1]);returnw;}") && minimize.contains("prefs.writeHud(PowerControls.minimizeWrites(look,density,winX,winY,winW,winH,window.freeArea()));"), "Minimize");
        check(!minimize.contains("POWER_X") && !minimize.contains("POWER_Y") && !minimize.contains("POWER_MINI_EDGE") && !ctl.contains("w.put(SettingsCodec.POWER_X") && !ctl.contains("w.put(SettingsCodec.POWER_Y"), "Minimize leaves the look's stored place alone, so Restore brings it back there");
        String restore = win.substring(win.indexOf("privatevoidrestoreBar(){"), win.indexOf("privatevoidopenSettings(){"));
        check(restore.contains("prefs.writeHud(PowerControls.restoreWrites());") && !restore.contains("POWER_X") && !restore.contains("POWER_Y") && !restore.contains("POWER_MINI_X") && !restore.contains("POWER_MINI_Y"), "Restore clears the switch and nothing else");
        check(win.contains("prefs.writeHud(PowerBar.floatWrites(look,fine[0],fine[1]));") && flat(code("PowerBar")).contains("if(look.mini){returnnewString[]{SettingsCodec.POWER_MINI_X,SettingsCodec.POWER_MINI_Y};}"), "the thin bar's drag is its own place, the look's its own (D31: and its kind's)");
        check(win.contains("int[]fine=look.mini?prefs.powerMiniPlace():prefs.powerPlace();"), "the thin bar rests at its own place");
        check(win.contains("look.mini?PowerControls.miniSize(look,density,area):PowerBar.floatSize(look,density,area)"), "the thin bar has its own size");
        // No edge docking, no rail keep-clear, no flush drawing: the thin bar is placed like the look it came from
        for (String file : new String[] {"PowerWindow", "PowerControls", "PowerView", "PowerBar"}) {
            String src = code(file);
            for (String bad : new String[] {"nearestEdge", "miniBarX", "alongEdge", "clearOfRail", "miniFineFor", "dock(", "miniEdge", "obstacle"}) {
                check(!src.contains(bad), file + " still docks to an edge: " + bad + " (C4)");
            }
        }
        check(!flat(code("DriveService")).contains("obstacle"), "the drive hands no obstacle to the thin bar");
        check(flat(code("DriveService")).contains("powerWindow.apply(floating,bar);"), "the drive still places the window");
        // quick-hub Q1: the quick panel's Minimize comes to the same method as the strip's (package-visible), and nothing is written while the window is down
        check(minimize.contains("!window.shown()") && !win.contains("privatevoidminimizeBar(){"), "Minimize is shared and writes nothing while no bar shows");
        check(flat(code("PowerControls")).contains("staticMap<String,Object>restoreWrites(){Map<String,Object>w=newHashMap<>();w.put(SettingsCodec.POWER_MINI,false);returnw;}"), "Restore is the shared write");
    }

    /* ------------------------------------------------------------------ the thin bar */

    static void miniGeometry() throws Exception {
        for (float density : new float[] {1f, 1.5f, 2f}) {
            for (int orient : new int[] {PowerBar.HORIZONTAL, PowerBar.VERTICAL}) {
                for (int len = Theme.POWER_LEN_DP_MIN; len <= Theme.POWER_LEN_DP_MAX; len += Theme.POWER_LEN_DP_STEP * 7) {
                    for (int thick = Theme.POWER_THICK_DP_MIN; thick <= Theme.POWER_THICK_DP_MAX; thick += Theme.POWER_THICK_DP_STEP * 2) {
                        PowerBar.Look look = PowerBar.look(stored(SettingsCodec.POWER_ORIENT, orient, SettingsCodec.POWER_LEN, len, SettingsCodec.POWER_THICK, thick));
                        int[] area = {1920, 720, 0, 0};
                        int[] m = PowerControls.miniSize(look, density, area);
                        int floor = Math.round(56 * density);
                        boolean vertical = look.vertical();
                        int drawnLen = vertical ? m[3] : m[2];
                        int drawnThick = vertical ? m[2] : m[3];
                        eq(Math.max(Math.round(len * density * 0.4f), floor), drawnLen);
                        eq(Math.max(Math.round(thick * density * 0.5f), Math.round(6 * density)), drawnThick);
                        check(drawnLen >= floor && drawnThick >= Math.round(6 * density), "the floors hold");
                        // The window's thin side is the touch floor (the bar's own thickness is under it), the other is the bar's length
                        eq(Math.max(drawnThick, floor), vertical ? m[0] : m[1]);
                        eq(drawnLen, vertical ? m[1] : m[0]);
                        check(drawnLen < Math.round(len * density) || drawnLen == floor, "shorter than the full bar unless the floor says so");
                    }
                }
            }
        }
        // The window follows the area: cut to it
        PowerBar.Look thin = PowerBar.look(stored(SettingsCodec.POWER_ORIENT, PowerBar.VERTICAL, SettingsCodec.POWER_THICK, Theme.POWER_THICK_DP_MIN));
        int[] tiny = PowerControls.miniSize(thin, 1f, new int[] {40, 30, 0, 0});
        check(tiny[0] <= 40 && tiny[1] <= 30, "cut to a tiny area");
        // A minimized meter is the thin bar of the bar's own size and direction, and is not drawn as the meter
        PowerBar.Look meter = meterLook(SettingsCodec.POWER_MINI, true);
        check(meter.screenMeter() && !meter.meterShown(), "a minimized meter look shows no meter");
        int[] mm = PowerControls.miniSize(meter, 1f, new int[] {1600, 849, 0, 0});
        eq(Theme.POWER_MINI_LEN_DEFAULT_DP, mm[2]);
    }

    /* ------------------------------------------------------------------ hold, strip and the box */

    static void holdAndBox() throws Exception {
        check(!PowerControls.moved(10, 20, 10, 20), "a hold lifted where it was moved nothing");
        check(PowerControls.moved(10, 20, 11, 20) && PowerControls.moved(10, 20, 10, 19), "one pixel is a move");
        String win = flat(code("PowerWindow"));
        check(win.contains("if(!cancelled&&PowerControls.moved(originX,originY,lastX,lastY)){"), "a drop that did not move stores nothing (FC17)");
        // The tap is only for a press that neither held nor slipped nor was cancelled (FC2, FC17): a hold is a drag, so it never shows the strip
        String view = flat(code("PowerView"));
        check(view.contains("booleantap=!was&&!slipped&&!cancelled;"), "a hold, a slip and a cancel are no tap");
        // The strip is its own window: the bar's window gets no size or place from it (FC14)
        check(win.contains("placeWindow();view.set(look,barW,barH,accel,regen,window.shown());"), "the bar's window is its own box");
        check(win.contains("strip.follow(newint[]{winX,winY,winW,winH},look.vertical(),area,PowerControls.items(look));"), "the strip follows the bar, never the other way");
        String place = win.substring(win.indexOf("privatevoidplace(){"), win.indexOf("privateint[]restAt("));
        check(!place.contains("strip.shown()") && !place.contains("stripSize") && !place.contains("PowerStrip"), "nothing of the strip enters the bar's size or place");
        // The strip's window is another RailWindow: the bar's is never asked to grow
        String strip = flat(code("PowerStrip"));
        check(strip.contains("window=RailWindow.powerStrip(context);") && !strip.contains("RailWindow.powerBar("), "its own window");
        check(!strip.contains("prefs") && !strip.contains("POWER_X") && !strip.contains("POWER_Y") && !strip.contains("writeHud"), "the strip stores no place");
        // The tick re-fits a strip that is up, so a rail that moves or a rotation never leaves it outside the area (FC11)
        check(strip.contains("voidfollow(int[]box,booleanisVertical,int[]free,int[]offered){items=offered.clone();bar=box.clone();vertical=isVertical;area=free.clone();if(state.shown()){placeAt();}}"), "follow re-places it");
    }

    /* ------------------------------------------------------------------ the nudge */

    static void nudge() throws Exception {
        final long[] now = {1000};
        RailMotion motion = new RailMotion(new Anim.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        });
        // C2a/C2b: the thickness grows to max(x1.24, +6 dp), never past 56 dp: 8 dp -> 14, 12 dp -> 18, 52 dp -> 56 (the length is not grown)
        eq(1.24f, Theme.POWER_NUDGE_SCALE);
        eq(6, Theme.POWER_NUDGE_ADD_DP);
        for (float d : new float[] {1f, 1.5f, 2.625f}) {
            near(14f, grown(8, d), 0.2f, "8 dp -> 14 dp at " + d);
            near(18f, grown(12, d), 0.2f, "12 dp -> 18 dp at " + d);
            near(56f, grown(52, d), 0.2f, "52 dp -> 56 dp at " + d);
            near(30f * 1.24f, grown(30, d), 0.2f, "30 dp -> the share where it is larger");
        }
        float peak = PowerControls.nudgePeak(8, 56, 1f);
        eq(1f, PowerControls.nudgePeak(56, 56, 1f));
        eq(1f, PowerControls.nudgePeak(0, 56, 1f));
        eq(1f, PowerControls.nudgePeak(60, 56, 1f));
        eq(1f, PowerControls.nudgePeak(20, 20, 1f));
        // Once per hold: nothing before it, the peak at half the time, back to 1 at the end, and none after (the rail's own motion)
        eq(1f, motion.nudgeScale(peak));
        check(!motion.nudging(), "no nudge before a hold");
        motion.nudge();
        check(motion.nudging(), "a hold starts it");
        now[0] += Theme.RAIL_NUDGE_MS / 2;
        check(Math.abs(motion.nudgeScale(peak) - peak) < 0.001f, "the peak half way");
        now[0] += Theme.RAIL_NUDGE_MS;
        eq(1f, motion.nudgeScale(peak));
        check(!motion.nudging(), "the frames end with it");
        // The same fitted nudge as the sign: the bar's helper is the rail's motion, and the strength is the fixed Theme token
        String nudge = flat(code("PowerNudge"));
        check(nudge.contains("newRailMotion(") && nudge.contains("motion.nudge();frames.start();") && nudge.contains("motion.nudgeScale(PowerControls.nudgePeak(bar,win,density))"), "the rail's motion, fitted to the window");
        check(nudge.contains("redraw.run();if(!motion.nudging()){frames.stop();}"), "a frame draws, and the loop stops when the nudge is over: no frames after");
        eq(1, nudge.split("newAnim\\.Frames\\(", -1).length - 1);
        check(!nudge.contains("Handler") && !nudge.contains("Animator") && !nudge.contains("postDelayed"), "frames are Anim.Frames only");
        // Once per hold: only the hold's runnable starts it; drawn only: the view scales the canvas and asks the host for no move
        String view = flat(code("PowerView"));
        eq(1, view.split("nudge\\.start\\(\\)", -1).length - 1);
        check(view.contains("if(!slipped&&!dragging){dragging=true;downX=lastX;downY=lastY;host.dragStart();nudge.start();}"), "once per hold, when it is drag-ready");
        check(view.contains("c.translate(pivotX,pivotY);c.scale(sx,sy);c.translate(-pivotX,-pivotY);") && view.contains("barW<barH?nudge.scale(barW,boxW,density):1f;floatsy=meter?sx:barW<barH?1f:nudge.scale(barH,boxH,density);"), "drawn about the bar, the thickness only, fitted to its window");
        check(view.contains("voidrelease(){up=false;glide.stop();nudge.stop();"), "a window that goes away has no frame loop left");
        String win = flat(code("PowerWindow"));
        check(!win.contains("nudge") && !win.contains("Nudge"), "the window and the stored place never move for it");
        String draw = flat(code("PowerBarDraw"));
        check(!draw.contains("nudge"), "the bar's own drawing knows nothing of it");
        // The nudge strength is the fixed one (the slider was withdrawn, S183d): the bar reads no setting for it
        check(!view.contains("prefs") && !nudge.contains("prefs") && !nudge.contains("SettingsCodec"), "no setting is read");
    }

    /* ------------------------------------------------------------------ wiring */

    static void wiring() throws Exception {
        // The strip's window is the rail's kind, with the rail's flags and no new one
        String win = flat(code("RailWindow"));
        check(win.contains("staticRailWindowpowerStrip(Contextcontext){returnnewRailWindow(context);}"), "the strip's window is the rail's kind");
        eq(0, RailWindow.flags() & 16);
        eq(0, RailWindow.flags() & 128);
        eq(8, RailWindow.flags() & 8);
        // Frames: none in the strip (no loop, no animator: it appears and goes at once); the nudge's is the one new loop
        for (String file : new String[] {"PowerStrip", "PowerControls", "PowerStripState"}) {
            String src = code(file);
            for (String bad : new String[] {"Anim.Frames", "Anim.Every", "ValueAnimator", "ObjectAnimator", ".animate(", "Choreographer", "postDelayed", "Handler", "AlphaAnimation", "setAlpha"}) {
                check(!src.contains(bad), file + " uses " + bad + " (FC13)");
            }
            for (String bad : new String[] {"WakeLock", "KEEP_SCREEN", "keepScreenOn", "Permission", "BroadcastReceiver", "registerReceiver"}) {
                check(!src.contains(bad), file + " uses " + bad);
            }
        }
        // Every number of the strip is Theme's: the labels, sizes, gap, timing and the mini's shares
        String strip = flat(code("PowerStrip"));
        check(strip.contains("Theme.POWER_STRIP_LABELS[item]") && strip.contains("Theme.POWER_STRIP_GAP_DP*density") && strip.contains("Theme.Timing.POWER_CONTROLS_HIDE"), "Theme's labels, gap and time");
        check(strip.contains("Theme.railBg") && strip.contains("Theme.control") && strip.contains("Theme.railInk"), "Theme colours");
        String controls = flat(code("PowerControls"));
        check(controls.contains("Theme.POWER_MINI_LEN_PCT") && controls.contains("Theme.POWER_MINI_THICK_PCT") && controls.contains("Theme.POWER_MINI_THICK_MIN_DP") && controls.contains("Theme.TOUCH_MIN_DP"), "Theme's mini shares and floors");
        eq(40, Theme.POWER_MINI_LEN_PCT);
        eq(50, Theme.POWER_MINI_THICK_PCT);
        eq(6, Theme.POWER_MINI_THICK_MIN_DP);
        // A button takes a press only when it lands and lifts on the same button, and hides the strip before it acts
        check(strip.contains("intpressed=at>=0&&at==down?at:-1;"), "land and lift on the same button");
        check(strip.contains("privatevoidpress(intbutton){state.hide();if(button==PowerControls.MINIMIZE){actions.minimize();}elseif(button==PowerControls.RESTORE){actions.restore();}elseif(button==PowerControls.SETTINGS){actions.settings();}elseif(button==PowerControls.CLOSE){actions.close();}}"), "each button hides the strip, then acts");
        // The drive hands the thin bar nothing of the rail: it is placed like the look it came from (C4)
        check(!flat(code("DriveService")).contains("powerWindow.obstacle"), "no obstacle for the thin bar");
        // No new permission: the manifest is unchanged by this work
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        eq(9, count(manifest, "<uses-permission"));
    }

    /* ------------------------------------------------------------------ the plate's ink and outline (power-bar D13a) */

    /** The WCAG relative luminance, written here from the standard, never from the app's own approximation. */
    private static double wcagLum(int c) {
        double sum = 0;
        double[] w = {0.2126, 0.7152, 0.0722};
        int[] shift = {16, 8, 0};
        for (int i = 0; i < 3; i++) {
            double v = ((c >> shift[i]) & 0xFF) / 255.0;
            sum += w[i] * (v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4));
        }
        return sum;
    }

    private static double wcagContrast(int a, int b) {
        double x = wcagLum(a);
        double y = wcagLum(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    /** A colour with an alpha, laid over an opaque one: what the eye gets. */
    private static int over(int top, int under) {
        double a = ((top >>> 24) & 0xFF) / 255.0;
        int out = 0xFF000000;
        for (int shift : new int[] {16, 8, 0}) {
            int t = (top >> shift) & 0xFF;
            int u = (under >> shift) & 0xFF;
            out |= (int) Math.round(t * a + u * (1 - a)) << shift;
        }
        return out;
    }

    private static String planKey(List<PowerMeter.Op> plan) {
        StringBuilder s = new StringBuilder();
        for (PowerMeter.Op o : plan) {
            s.append(o.kind).append(',').append(o.colour).append(',').append(o.x).append(',').append(o.y).append(',').append(o.a).append(',').append(o.b).append(',').append(o.c).append(',')
                    .append(o.d).append(',').append(o.stroke).append(',').append(o.round).append(',').append(o.text).append(',').append(o.align).append(',').append((o.part == PowerMeter.PART_FILL)).append(';');
        }
        return s.toString();
    }

    private static PowerBar.Look inkLook(int hudLook, Object... kv) {
        Map<String, Object> m = stored(SettingsCodec.POWER_SCREEN_ANALOG, true, SettingsCodec.POWER_HUD_LOOK, hudLook, SettingsCodec.POWER_STAND, true, SettingsCodec.POWER_METER_LABELS, true,
                SettingsCodec.POWER_METER_MARKS, true, SettingsCodec.POWER_METER_PEAK, true, SettingsCodec.POWER_RISE_GLOW, true);
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return PowerBar.look(m);
    }

    static void inkChoice() throws Exception {
        // The page's ink or the plate's: the plate up means the night (light) tokens in day and night alike; off, the page's own theme
        check(PowerInk.nightTokens(false, true) && PowerInk.nightTokens(true, true), "stand out on: the plate's light ink in day and night");
        check(!PowerInk.nightTokens(false, false) && PowerInk.nightTokens(true, false), "stand out off: the page's own theme");
        String draw = flat(code("PowerBarDraw"));
        check(draw.contains("plan=PowerMeter.plan(next,w,h,PowerInk.nightTokens(night,stand),a,r,peak,1,rise);"), "the draw takes the plan's tokens through the one choice");
        // Off: the plan is the page's own, day or night
        for (int id = 1; id < Theme.POWER_LOOK_KINDS.length; id++) {
            if (Theme.POWER_LOOK_KINDS[id] != PowerBar.KIND_METER) {
                continue;
            }
            PowerBar.Look look = inkLook(id, SettingsCodec.POWER_STAND, false);
            for (boolean night : new boolean[] {false, true}) {
                eq(planKey(PowerMeter.plan(look, 480, 336, night, 0.6, 0.2, 0.7, 1f, 0.5)), planKey(PowerMeter.plan(look, 480, 336, PowerInk.nightTokens(night, false), 0.6, 0.2, 0.7, 1f, 0.5)));
            }
            // On: day and night draw the same plate ink
            PowerBar.Look on = inkLook(id);
            eq(planKey(PowerMeter.plan(on, 480, 336, PowerInk.nightTokens(false, true), 0.6, 0.2, 0.7, 1f, 0.5)), planKey(PowerMeter.plan(on, 480, 336, PowerInk.nightTokens(true, true), 0.6, 0.2, 0.7, 1f, 0.5)));
        }
        // And the plate's ink differs from the day ink, or the choice decides nothing
        check(!planKey(PowerMeter.plan(inkLook(PowerBar.LOOK_SWEEP, SettingsCodec.POWER_STAND, false), 480, 336, false, 0.6, 0.2, 0.7, 1f, 0))
                .equals(planKey(PowerMeter.plan(inkLook(PowerBar.LOOK_SWEEP), 480, 336, PowerInk.nightTokens(false, true), 0.6, 0.2, 0.7, 1f, 0))), "day off and day on differ in ink");
    }

    /** The least contrast of a colour over any of the plates. */
    private static double worst(int colour, int[] plates) {
        double least = Double.MAX_VALUE;
        for (int p : plates) {
            least = Math.min(least, wcagContrast(colour, p));
        }
        return least;
    }

    private static double hue(int c) {
        double r = (c >> 16 & 0xFF) / 255.0;
        double g = (c >> 8 & 0xFF) / 255.0;
        double b = (c & 0xFF) / 255.0;
        double max = Math.max(r, Math.max(g, b));
        double d = max - Math.min(r, Math.min(g, b));
        if (d == 0) {
            return 0;
        }
        double h = max == r ? ((g - b) / d) % 6 : max == g ? (b - r) / d + 2 : (r - g) / d + 4;
        return (h * 60 + 360) % 360;
    }

    /** The distinct text colours of one full rise of {@code look}: each side from 0 to 1 over every level step, day and night plates, each run through the tone. */
    private static Set<Integer> rise(PowerBar.Look look) {
        Set<Integer> colours = new HashSet<>();
        for (boolean night : new boolean[] {false, true}) {
            for (int k = 0; k <= Theme.POWER_LEVEL_STEPS; k++) {
                double s = k / (double) Theme.POWER_LEVEL_STEPS;
                for (double[] share : new double[][] {{s, 0}, {0, s}, {s, s}}) {
                    for (PowerMeter.Op o : PowerMeter.plan(look, 480, 336, PowerInk.nightTokens(night, true), share[0], share[1], 0.9, 1f, 0.6)) {
                        if (o.kind == PowerMeter.TEXT) {
                            PowerColour.textTone(o.colour);
                            colours.add(o.colour);
                        }
                    }
                }
            }
        }
        return colours;
    }

    static void toneCache() throws Exception {
        // the worst look over every meter look x colour mode x Show x brake: the most distinct text colours in one rise
        int most = 0;
        PowerBar.Look worst = null;
        for (int id = PowerBar.LOOK_SWEEP; id <= Theme.POWER_LOOK_DRUM; id++) {
            if (id > PowerBar.LOOK_SWEEP && id < PowerBar.LOOK_DIAL) {
                continue;
            }
            for (int mode = 0; mode < 2; mode++) {
                for (int show : new int[] {PowerBar.SHOW_BOTH, PowerBar.SHOW_ACCEL, PowerBar.SHOW_REGEN}) {
                    for (boolean brake : new boolean[] {false, true}) {
                        PowerBar.Look look = inkLook(id, SettingsCodec.POWER_COLOUR_MODE, mode, SettingsCodec.POWER_SHOW, show, SettingsCodec.POWER_BRAKE, brake, SettingsCodec.POWER_ACCEL_COLOUR, 0,
                                SettingsCodec.POWER_REGEN_COLOUR, 1, SettingsCodec.POWER_FULL_COLOUR, 3, SettingsCodec.POWER_FULL_REGEN, 2);
                        PowerColour.clearTones();
                        int n = rise(look).size();
                        if (n > most) {
                            most = n;
                            worst = look;
                        }
                    }
                }
            }
        }
        check(worst != null && most > 2, "no text colours found: " + most);
        check(Theme.POWER_TEXT_CACHE >= most, "the cache (" + Theme.POWER_TEXT_CACHE + ") is smaller than the " + most + " text colours of one rise");
        // on that look the second and third rises compute no tone
        PowerColour.clearTones();
        rise(worst);
        int first = PowerColour.toneComputed;
        rise(worst);
        eq(first, PowerColour.toneComputed);
        rise(worst);
        eq(first, PowerColour.toneComputed);
        // when full it replaces its oldest entry: the newest colour is remembered, the oldest is worked out again
        PowerColour.clearTones();
        int n = Theme.POWER_TEXT_CACHE + 3;
        for (int i = 0; i < n; i++) {
            PowerColour.textTone(0xFF000000 | 0x101010 * (i + 1));
        }
        int before = PowerColour.toneComputed;
        PowerColour.textTone(0xFF000000 | 0x101010 * n);
        eq(before, PowerColour.toneComputed);
        PowerColour.textTone(0xFF000000 | 0x101010);
        eq(before + 1, PowerColour.toneComputed);
        // a colour setting change clears it
        PowerColour.textTone(0xFF000000 | 0x101010 * n);
        PowerColour.clearTones();
        before = PowerColour.toneComputed;
        PowerColour.textTone(0xFF000000 | 0x101010 * n);
        eq(before + 1, PowerColour.toneComputed);
        String clear = flat(code("PowerBarDraw"));
        clear = clear.substring(clear.indexOf("if(look!=null&&("), clear.indexOf("PowerColour.clearTones();"));
        for (String field : new String[] {"accelColour", "regenColour", "levelColour", "fullColour", "fullRegen"}) {
            check(clear.contains("look." + field + "!=next." + field), "a change of " + field + " does not clear the tones");
        }
    }

    /** PowerBarDraw.same: every setting colourAt reads makes two looks differ, so the bar draws again. */
    static void sameLooks() throws Exception {
        Method same = PowerBarDraw.class.getDeclaredMethod("same", PowerBar.Look.class, PowerBar.Look.class);
        same.setAccessible(true);
        PowerBar.Look base = inkLook(PowerBar.LOOK_BAR, SettingsCodec.POWER_COLOUR_MODE, 1);
        eq(true, same.invoke(null, base, inkLook(PowerBar.LOOK_BAR, SettingsCodec.POWER_COLOUR_MODE, 1)));
        Object[][] changes = {{SettingsCodec.POWER_BRAKE, true}, {SettingsCodec.POWER_ACCEL_COLOUR, 3}, {SettingsCodec.POWER_REGEN_COLOUR, 2}, {SettingsCodec.POWER_FULL_COLOUR, 1},
                {SettingsCodec.POWER_FULL_REGEN, 4}, {SettingsCodec.POWER_COLOUR_MODE, 0}, {SettingsCodec.POWER_SHOW, PowerBar.SHOW_ACCEL}, {SettingsCodec.POWER_HUD_LOOK, Theme.POWER_LOOK_ZONED}};
        for (Object[] c : changes) {
            PowerBar.Look other = inkLook(PowerBar.LOOK_BAR, SettingsCodec.POWER_COLOUR_MODE, 1, (String) c[0], c[1]);
            eq(false, same.invoke(null, base, other));
        }
    }

    static void textTone() throws Exception {
        int[] plates = new int[4];
        for (int i = 0; i < 4; i++) {
            plates[i] = PowerInk.backdrop(i / 2 == 1, i % 2);
        }
        List<Integer> colours = new ArrayList<>();
        for (int c : Theme.POWER_COLOURS) {
            colours.add(c);
        }
        // Changes with level: the colours a level can reach, sampled
        for (int accel = 0; accel < Theme.POWER_COLOURS.length; accel++) {
            for (int full = 0; full < Theme.POWER_COLOURS.length; full++) {
                PowerBar.Look look = inkLook(PowerBar.LOOK_SWEEP, SettingsCodec.POWER_ACCEL_COLOUR, accel, SettingsCodec.POWER_FULL_COLOUR, full, SettingsCodec.POWER_REGEN_COLOUR, full, SettingsCodec.POWER_FULL_REGEN, full,
                        SettingsCodec.POWER_COLOUR_MODE, 1);
                for (int k = 0; k <= 20; k++) {
                    colours.add(PowerColour.colourAt(look, true, k / 20.0));
                    colours.add(PowerColour.colourAt(look, false, k / 20.0));
                }
            }
        }
        int changed = 0;
        for (int c : colours) {
            int tone = PowerColour.textTone(c);
            check(worst(tone, plates) >= Theme.CONTRAST_MIN, "text tone of " + Integer.toHexString(c) + " is " + Integer.toHexString(tone) + " at " + worst(tone, plates));
            eq(tone, PowerColour.textTone(c));
            double dh = Math.abs(hue(tone) - hue(c));
            check(tone == 0xFFFFFFFF || Math.min(dh, 360 - dh) <= 10, "the tone of " + Integer.toHexString(c) + " keeps the hue: " + dh);
            int expect = 0xFFFFFFFF;
            for (int k = 0; k <= 100; k++) {
                int t = k == 0 ? c : PowerColour.mix(c, 0xFFFFFFFF, k / 100.0);
                if (worst(t, plates) >= Theme.CONTRAST_MIN) {
                    expect = t;
                    break;
                }
            }
            eq(expect, tone);
            changed += tone != c ? 1 : 0;
        }
        check(changed > 0, "some colour needs a tone");
        check(PowerColour.textTone(0xFFFFFFFF) == 0xFFFFFFFF, "white stays white");
        check(PowerColour.textTone(Theme.POWER_COLOURS[0]) == Theme.POWER_COLOURS[0], "a colour that reads is unchanged");
        // The draw uses it for text on the plate only: with the plate off the colour is the plan's own
        check(flat(code("PowerBarDraw")).contains("if(stand){ink(PowerColour.textTone(o.colour));}"), "the plate draw gives text its tone, and only with the plate up");
        check(!flat(code("PowerMeter")).contains("textTone") && !flat(code("PowerMeters")).contains("textTone"), "the plan is not touched by the tone");
    }

    static void inkContrast() {
        // The real plate, day and night, composited over the two extreme maps (white and black): the ink must read on all four
        int[] plates = new int[4];
        for (int i = 0; i < 4; i++) {
            plates[i] = PowerInk.backdrop(i / 2 == 1, i % 2);
        }
        int plate = plates[1];
        int texts = 0;
        int marks = 0;
        int fills = 0;
        java.util.Set<String> bad = new java.util.LinkedHashSet<>();
        List<Integer> fillColours = new ArrayList<>();
        for (int id = 0; id < Theme.POWER_LOOK_KINDS.length; id++) {
            if (Theme.POWER_LOOK_KINDS[id] != PowerBar.KIND_METER) {
                continue;
            }
            for (boolean night : new boolean[] {false, true}) {
                for (int accel = 0; accel < Theme.POWER_COLOURS.length; accel++) {
                    for (int regen = 0; regen < Theme.POWER_COLOURS.length; regen++) {
                        for (int show : new int[] {PowerBar.SHOW_BOTH, PowerBar.SHOW_ACCEL, PowerBar.SHOW_REGEN}) {
                            for (int level = 0; level <= 1; level++) {
                                PowerBar.Look look = inkLook(id, SettingsCodec.POWER_ACCEL_COLOUR, accel, SettingsCodec.POWER_REGEN_COLOUR, regen, SettingsCodec.POWER_SHOW, show,
                                        SettingsCodec.POWER_COLOUR_MODE, level);
                                for (double[] s : new double[][] {{0, 0}, {0.3, 0}, {0.7, 0}, {1, 0}, {0, 0.5}, {0.4, 0.4}, {1, 1}}) {
                                    for (PowerMeter.Op o : PowerMeter.plan(look, 480, 336, PowerInk.nightTokens(night, true), s[0], s[1], 0.9, 1f, 0.6)) {
                                        double alpha = ((o.colour >>> 24) & 0xFF) / 255.0;
                                        if (o.kind == PowerMeter.TEXT) {
                                            texts++;
                                            int tone = PowerColour.textTone(o.colour);
                                            // the three tape meters fade the ends of their numerals by alpha (M10a); the colour they fade from still has to read
                                            boolean tapeFade = id == Theme.POWER_LOOK_TAPE || id == Theme.POWER_LOOK_LADDER || id == Theme.POWER_LOOK_DRUM;
                                            if (!((alpha > 0.99 || tapeFade) && worst(tone, plates) >= Theme.CONTRAST_MIN)) {
                                                bad.add("text " + Integer.toHexString(o.colour) + " on the plate is " + worst(tone, plates));
                                            }
                                        } else if ((o.part == PowerMeter.PART_FILL)) {
                                            fills++;
                                            fillColours.add(o.colour);
                                            // A fill reads on the plate itself, or by its outline (light on a dark fill)
                                            boolean reads = true;
                                            for (int p : plates) {
                                                reads &= wcagContrast(o.colour | 0xFF000000, p) >= Theme.CONTROL_CONTRAST_MIN || wcagContrast(over(PowerInk.outline(o.colour), p), p) >= Theme.CONTROL_CONTRAST_MIN;
                                            }
                                            if (!reads) {
                                                bad.add("fill " + Integer.toHexString(o.colour) + " reads neither on the plate nor by its outline");
                                            }
                                        } else if (alpha > 0.99 && o.colour != Theme.POWER_METER_BG[1]) {
                                            // A knock-out in the meter's own background token (a separator cut, an inner dot) is a gap showing the background, not a mark to read
                                            marks++;
                                            if (worst(o.colour, plates) < Theme.CONTROL_CONTRAST_MIN) {
                                                bad.add("mark " + Integer.toHexString(o.colour) + " (kind " + o.kind + ") on the plate is " + worst(o.colour, plates));
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        for (int c : Theme.POWER_COLOURS) {
            if (worst(PowerColour.textTone(c), plates) < Theme.CONTRAST_MIN) {
                bad.add("a chosen colour as a label " + Integer.toHexString(c) + " is " + worst(PowerColour.textTone(c), plates));
            }
        }
        if (worst(Theme.POWER_METER_INK[1], plates) < Theme.CONTRAST_MIN || worst(Theme.POWER_METER_MUTED[1], plates) < Theme.CONTRAST_MIN) {
            bad.add("the plate ink is not light enough");
        }
        check(bad.isEmpty(), "ink that does not read on the plate over white or black, day and night: " + bad);
        check(texts > 1000 && marks > 1000 && fills > 1000, "the run covered text " + texts + " marks " + marks + " fills " + fills);
        // The day ink is dark: on the plate it would not read, which is why the plate has its own
        check(wcagContrast(Theme.POWER_METER_INK[0], plate) < Theme.CONTRAST_MIN, "the day ink is the dark one");
        check(worst(Theme.POWER_METER_INK[1], plates) >= Theme.CONTRAST_MIN && worst(Theme.POWER_METER_MUTED[1], plates) >= Theme.CONTRAST_MIN, "the plate ink is the light one");
    }

    static void outlineAdapts() throws Exception {
        // Every fill, light or dark: the outline is the one that stands apart from it (dark on light, light on dark), by the app's luminance
        List<Integer> fills = new ArrayList<>();
        for (int g = 0; g <= 255; g += 5) {
            fills.add(0xFF000000 | g << 16 | g << 8 | g);
        }
        for (int c : Theme.POWER_COLOURS) {
            fills.add(c);
        }
        fills.addAll(Arrays.asList(Theme.POWER_METER_INK[0], Theme.POWER_METER_INK[1], Theme.POWER_METER_MUTED[0], Theme.POWER_METER_RED[0], Theme.POWER_METER_RED[1], Theme.POWER_M_AMBER));
        int dark = 0;
        int light = 0;
        for (int fill : fills) {
            int out = PowerInk.outline(fill);
            check(out == Theme.POWER_STAND_OUTLINE || out == Theme.POWER_STAND_OUTLINE_LIGHT, "the outline is one of the two colours");
            check(wcagContrast(fill | 0xFF000000, out | 0xFF000000) >= Theme.CONTROL_CONTRAST_MIN, "the outline of " + Integer.toHexString(fill) + " stands apart from it: " + wcagContrast(fill | 0xFF000000, out | 0xFF000000));
            dark += out == Theme.POWER_STAND_OUTLINE ? 1 : 0;
            light += out == Theme.POWER_STAND_OUTLINE_LIGHT ? 1 : 0;
        }
        check(dark > 10 && light > 10, "both outlines are used: " + dark + " dark, " + light + " light");
        eq(Theme.POWER_STAND_OUTLINE, PowerInk.outline(0xFFFFFFFF));
        eq(Theme.POWER_STAND_OUTLINE_LIGHT, PowerInk.outline(0xFF1B2330));
        eq(Theme.POWER_STAND_OUTLINE_LIGHT, PowerInk.outline(0xFF000000));
        // The draw takes it from the fill at every outline: bar, cells, clipped cells and meter parts, and keeps no fixed outline colour
        String draw = flat(code("PowerBarDraw"));
        check(!draw.contains("Theme.POWER_STAND_OUTLINE)") && !draw.contains("Theme.POWER_STAND_OUTLINE;"), "no fixed outline colour in the draw");
        check(count(draw, "ink(PowerInk.outline(colour));") == 3 && draw.contains("ink(PowerInk.outlineOf(o.colour));"), "every outline follows its fill (a meter part at its own alpha)");
    }

    private static int count(String s, String part) {
        int n = 0;
        for (int at = s.indexOf(part); at >= 0; at = s.indexOf(part, at + part.length())) {
            n++;
        }
        return n;
    }
}
