package com.zkerhub.link.app;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain-JVM tests for UI step 7 (ideas 15 to 18; DECISIONS S118, S118a, S124, S174 Step 7, S177, S177a, S180, S184, S185; refuter 08,
 * step 7 rows J1 to J4, C1 to C3, attacks 1 to 4, 6, 7). The pure parts (the registry, the cards, the strip, the hub's columns, the
 * state, the logo's colours and shape) are run; what needs a screen (the activities, the views) is checked by reading the source,
 * and the rows only a car can show are listed in the builder report.
 */
public final class HubTests {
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
        run("J1 the hub is SpeedLimitActivity: no new activity, no Start or Stop on it, one automatic start", HubTests::hubIsHome);
        run("J2 a recreate or a return from our own pages starts nothing a second time (S120d)", HubTests::recreateStartsNothing);
        run("J3 the cards (B3): four 376 dp columns at the car window whatever the text size, cards as tall as their content, in order, from any window", HubTests::hubGeometry);
        run("J4 an old stored page key maps to its feature and page; the feature is in the instance state", HubTests::keysAndState);
        run("C1 developer mode off: no Car readings or Watches card, feature or picker entry", HubTests::developerGate);
        run("C2 the strip: one status chip for each thing running, nothing running one quiet chip, no button on a chip", HubTests::strip);
        run("C3 the logo: flat tile with the bigger Z, and the bare Z in the top bar (S118a, LG7)", HubTests::logoShape);
        run("C3 the faint mark: 4 % by day and 3 % by night, text 4.5:1 and controls 3:1 over it, bars only", HubTests::faintValues);
        run("C3 the faint mark is behind Settings only, fixed; the logo is on the hub, Settings and About only", HubTests::faintPlace);
        run("A3 the attribution, the screen check and Allow location each have a home on the hub", HubTests::homes);
        run("A4 Exit ends the drive, the watch, the check and Quick, then every task", HubTests::exitEndsAll);
        run("A7 the menu lists the open feature's pages with the fade, App and Guided setup pinned under it", HubTests::menuPinned);
        run("O6 the App page has no Reset section", HubTests::appNoReset);
        run("S185 the Colours page builds no empty panel", HubTests::coloursPanel);
        run("A2 no new permission, receiver, bind or activity", HubTests::noNewPowers);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " hub cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   hub " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL hub " + name + ": " + t);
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
        Matcher m = Pattern.compile("\"(?:\\\\.|[^\"\\\\\n])*\"|'(?:\\\\.|[^'\\\\\n])*'|(?s:/\\*.*?\\*/)|//[^\n]*")
                .matcher(read("src/com/zkerhub/link/app/" + cls + ".java"));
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

    private static int count(String s, String what) {
        int n = 0;
        for (int at = s.indexOf(what); at >= 0; at = s.indexOf(what, at + 1)) {
            n++;
        }
        return n;
    }

    /** One member: from {@code head} to the brace that closes it, white space out. */
    private static String member(String cls, String head) throws Exception {
        String s = code(cls);
        int at = s.indexOf(head);
        check(at >= 0, cls + ": no " + head);
        check(s.indexOf(head, at + 1) < 0, cls + ": " + head + " twice");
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

    private static List<String> appSources() throws Exception {
        List<String> out = new ArrayList<>();
        try (java.util.stream.Stream<Path> files = Files.list(probeDir.resolve("src/com/zkerhub/link/app"))) {
            for (Path p : (Iterable<Path>) files::iterator) {
                String n = p.getFileName().toString();
                out.add(n.substring(0, n.length() - ".java".length()));
            }
        }
        return out;
    }

    /* ------------------------------------------------------------------ J1, J2 */

    static void hubIsHome() throws Exception {
        String manifest = read("AndroidManifest.xml").replaceAll("(?s)<!--.*?-->", " ");
        Matcher m = Pattern.compile("<activity\\b[^>]*?android:name=\"([^\"]+)\"").matcher(manifest);
        List<String> activities = new ArrayList<>();
        while (m.find()) {
            activities.add(m.group(1));
        }
        java.util.Collections.sort(activities);
        eq(Arrays.asList("com.zkerhub.link.app.ChargeActivity", "com.zkerhub.link.app.CorrectionsActivity", "com.zkerhub.link.app.SettingsActivity",
                "com.zkerhub.link.app.SpeedLimitActivity", "com.zkerhub.link.readings.MainActivity"), activities);
        check(!appSources().contains("HubActivity"), "the hub is SpeedLimitActivity: no HubActivity (S174 O1)");
        String act = code("SpeedLimitActivity");
        String buildPage = member("SpeedLimitActivity", "private void buildPage()");
        check(buildPage.indexOf("header(page);") >= 0 && buildPage.indexOf("header(page);") < buildPage.indexOf("cards(page);") && !buildPage.contains("statusRow"),
                "the page is the header and the cards (the running-now strip went with B3, U14)");
        // S177: no Start or Stop on the hub; the one start is the automatic one, once
        eq(1, count(act, "onStartTapped(true)"));
        for (String label : new String[] {"\"Start", "\"Stop", "\"Cancel", "\"Park"}) {
            check(!act.contains(label), "the hub has a " + label + " label");
        }
        check(!act.contains("ACTION_STOP") && !act.contains("ACTION_PARK"), "the hub sends no stop");
        // the header's buttons are App settings and Exit only
        String header = member("SpeedLimitActivity", "private void header(LinearLayout page)");
        check(header.contains("button(actions,\"Appsettings\",false,newRunnable()") && header.contains("button(actions,\"Exit\",false,newRunnable()")
                && header.contains("Ui.logo(this,Ui.dp(this,Theme.LOGO_HEADER_DP))") && count(header, "button(") == 2, "the header: logo, name, App settings, Exit");
        // the SpeedLimitActivity activity stays the one with the launcher icon (ProbeTests pins it too)
        check(Pattern.compile("<activity\\b[^>]*?android:name=\"com\\.zkerhub\\.link\\.app\\.SpeedLimitActivity\"[^>]*>\\s*<intent-filter>(?:(?!</activity>).)*?android\\.intent\\.category\\.LAUNCHER",
                Pattern.DOTALL).matcher(manifest).find(), "the launcher opens the hub");
    }

    static void recreateStartsNothing() throws Exception {
        // The pure rule: a recreate (saved state in a process that showed the screen) is not a front, so it starts nothing
        OpenStart first = new OpenStart();
        boolean recreated = !OpenStart.cameToFront(false, false);
        check(!recreated, "a new process comes to the front");
        first.opened();
        check(first.shouldStart(false), "the first open starts the drive");
        check(first.shouldStart(false), "and every later resume too (S186c)");
        OpenStart.markStopped();
        try {
            check(!first.shouldStart(false), "but not after the notification's Stop");
        } finally {
            OpenStart.clearStopped();
        }
        recreated = !OpenStart.cameToFront(true, true);
        check(recreated, "a saved state in a running process is a recreate");
        // the activity: a recreate leaves open.opened() uncalled (the recreated flag is spent instead), and no resume starts without it
        String act = code("SpeedLimitActivity");
        eq("{super.onStart();AppStart.started();if(recreated){recreated=false;}elseif(!trip){open.opened();}trip=false;}", member("SpeedLimitActivity", "protected void onStart()"));
        String resume = member("SpeedLimitActivity", "protected void onResume()");
        check(resume.contains("if(AppStart.resumed(this,open)){") && resume.contains("onStartTapped(true);") && resume.contains("refresher.start();"),
                "a resume asks AppStart whether to start (S186c)");
        eq(1, count(flat(act), "recreated=!OpenStart.cameToFront(saved!=null,screenShown);screenShown=true;"));
        eq(1, count(act, "open.opened()"));
        // the pages we open ourselves (Settings, App settings, Adjust) are plain startActivity calls with no trip flag and no start of their own
        check(!member("SpeedLimitActivity", "private void header(LinearLayout page)").contains("send("), "App settings starts no drive");
        check(!member("SpeedLimitActivity", "private void hudCard(LinearLayout card)").contains("send("), "Adjust starts no drive");
    }

    /* ------------------------------------------------------------------ J3 */

    static void hubGeometry() throws Exception {
        eq(72, Theme.HUB_HEADER_H_DP);
        eq(376, Theme.HUB_CARD_MIN_DP);
        eq(4, Theme.HUB_COLUMNS_MAX);
        eq(2, Theme.HUB_TALL_ROWS);
        eq(16, Theme.HUB_CARD_PAD_DP);
        eq(56, Theme.STRIP_H_DP);
        eq(320, Theme.FEATURE_POP_W_DP);
        // any window width: split screens and the full 2133 dp window; the text size never changes a width in dp
        for (int w = 200; w <= 2400; w++) {
            int n = PageFrame.hubColumns(w);
            check(n >= 1 && n <= 4, "columns at " + w + ": " + n);
            if (w >= 2 * Theme.PAGE_PAD_DP + Theme.HUB_CARD_MIN_DP) {
                check(PageFrame.hubCardWidthDp(w, n) >= 376, "a column at " + w + " dp is " + PageFrame.hubCardWidthDp(w, n) + " dp");
            }
            if (n < 4 && w >= 2 * Theme.PAGE_PAD_DP + 4 * 376 + 3 * Theme.SPACE_L_DP) {
                throw new AssertionError("fewer than four across at " + w + " dp when four fit");
            }
        }
        eq(4, PageFrame.hubColumns(2133));
        eq(4, PageFrame.hubColumns(1600));
        eq(3, PageFrame.hubColumns(1300));
        eq(2, PageFrame.hubColumns(1000));
        eq(1, PageFrame.hubColumns(700));
        // the cards are no taller than their content: no least height, in the one place that makes a card
        String card = member("Ui", "static LinearLayout hubCard(Context c)");
        check(card.contains("Theme.HUB_CARD_PAD_DP") && !card.contains("setMinimumHeight"), "a card has no least height of its own");
        check(!code("Theme").contains("HUB_CARD_H_DP") && !code("Ui").contains("HUB_CARD_H_DP"), "the 260 dp height is gone");
        String cardsBody = member("SpeedLimitActivity", "private void cards(LinearLayout page)");
        check(cardsBody.contains("PageFrame.hubColumns(windowDp())") && cardsBody.contains("PageFrame.hubPlaces(shown,columns,chargeBig)") && cardsBody.contains("newHubGrid(this,columns)"),
                "the activity places the cards by the pure rules");
    }

    private static List<String> featureNames() {
        List<String> out = new ArrayList<>();
        for (SettingsPages.Feature f : SettingsPages.FEATURES) {
            out.add(f.name);
        }
        return out;
    }

    private static List<Integer> pagesOf(int feature) {
        List<Integer> out = new ArrayList<>();
        for (int p : SettingsPages.FEATURES[feature].pages) {
            out.add(p);
        }
        return out;
    }

    private static String join(int[] a) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < a.length; i++) {
            b.append(i > 0 ? "," : "").append(a[i]);
        }
        return b.toString();
    }

    /* ------------------------------------------------------------------ J4 */

    static void keysAndState() throws Exception {
        // every current key ("feature/page") opens its own page, an older name opens the page that replaced it, anything else the first page (SS2; refuter-02 row 1)
        eq(SettingsPages.NAMES.length, SettingsPages.KEYS.length);
        for (int i = 0; i < SettingsPages.KEYS.length; i++) {
            eq(i, SettingsPages.pageOf(SettingsPages.KEYS[i]));
            eq(i, SettingsPages.pageOrNone(SettingsPages.KEYS[i]));
            eq(i, PageFrame.pageNamed(PageFrame.pageKey(i)));
            check(SettingsPages.KEYS[i].endsWith("/" + SettingsPages.NAMES[i]), "the key of page " + i + " is its feature and its name: " + SettingsPages.KEYS[i]);
            eq(SettingsPages.FEATURES[SettingsPages.featureOf(i)].name, SettingsPages.KEYS[i].substring(0, SettingsPages.KEYS[i].indexOf('/')));
        }
        Object[][] older = {{"Sources", SettingsPages.SOURCES}, {"Over-limit", SettingsPages.OVER}, {"Sign", SettingsPages.SIGN}, {"Edge", SettingsPages.EDGE},
            {"Chime", SettingsPages.CHIME}, {"Speed & GPS", SettingsPages.SOURCES}, {"Colours", SettingsPages.SIGN}, {"Visual warning", SettingsPages.SIGN},
            {"HUD", SettingsPages.SPEED_HUD}, {"Overlay", SettingsPages.RAIL}, {"Quick button", SettingsPages.QUICK}, {"Layout", SettingsPages.LAYOUT},
            {"Power bar", SettingsPages.POWER_LOOK}, {"Turn signals", SettingsPages.TURN}, {"About", SettingsPages.ABOUT}};
        for (Object[] o : older) {
            eq(o[1], SettingsPages.pageOf((String) o[0]));
            eq(o[1], SettingsPages.pageOrNone((String) o[0]));
            eq(o[1], PageFrame.pageNamed((String) o[0]));
        }
        eq(SettingsPages.FEATURE_SPEED, SettingsPages.featureOf(SettingsPages.pageOf("Visual warning")));
        eq(SettingsPages.FEATURE_APP, SettingsPages.featureOf(SettingsPages.pageOf("About")));
        eq(0, SettingsPages.pageOf(null));
        eq(0, SettingsPages.pageOf("Cameras"));
        eq(0, SettingsPages.pageOf(""));
        eq(-1, SettingsPages.pageOrNone(null));
        eq(-1, SettingsPages.pageOrNone("Cameras"));
        // every page belongs to exactly one feature, and the six features own the pages in the menu's order
        for (int p = 0; p < SettingsPages.NAMES.length; p++) {
            int owners = 0;
            for (SettingsPages.Feature f : SettingsPages.FEATURES) {
                for (int q : f.pages) {
                    owners += q == p ? 1 : 0;
                }
            }
            eq(1, owners);
        }
        eq(Arrays.asList("Speed limit", "Power bar", "Turn signals", "Blind spot", "Gear tones", "Sprint", "Charging", "Display", "App"), featureNames());
        eq(Arrays.asList(SettingsPages.SOURCES, SettingsPages.OVER, SettingsPages.SIGN, SettingsPages.EDGE, SettingsPages.CHIME, SettingsPages.SPEED_HUD, SettingsPages.CAMERAS, SettingsPages.MAPS),
                pagesOf(SettingsPages.FEATURE_SPEED));
        eq(Arrays.asList(SettingsPages.POWER_LOOK, SettingsPages.POWER_SCREEN, SettingsPages.POWER_HUD), pagesOf(SettingsPages.FEATURE_POWER));
        eq(Arrays.asList(SettingsPages.TURN), pagesOf(SettingsPages.FEATURE_TURN));
        eq(Arrays.asList(SettingsPages.BLIND_SPOT), pagesOf(SettingsPages.FEATURE_BSM));
        eq(Arrays.asList(SettingsPages.GEAR), pagesOf(SettingsPages.FEATURE_GEAR));
        eq(Arrays.asList(SettingsPages.DISPLAY_HUD, SettingsPages.LAYOUT, SettingsPages.RAIL, SettingsPages.QUICK), pagesOf(SettingsPages.FEATURE_DISPLAY));
        eq(Arrays.asList(SettingsPages.ABOUT), pagesOf(SettingsPages.FEATURE_APP));
        // the feature is kept in the instance state, in its own entry; a missing or damaged one reads as none
        int n = SettingsPages.FEATURES.length;
        eq(SettingsPages.FEATURE_APP, Recreate.featureOf(Recreate.featureState(SettingsPages.FEATURE_APP), n));
        eq(0, Recreate.featureOf(Recreate.featureState(0), n));
        for (double[] bad : new double[][] {null, new double[0], {1, 2}, {-1}, {n}, {Double.NaN}}) {
            eq(-1, Recreate.featureOf(bad, n));
        }
        eq(2, Recreate.page(Recreate.settings(2, 40), SettingsPages.NAMES.length));
        eq(0, Recreate.page(Recreate.settings(SettingsPages.NAMES.length, 40), SettingsPages.NAMES.length));
        // the open feature after a recreate: the kept one when it owns the page, else the page's own
        eq(SettingsPages.FEATURE_APP, SettingsPages.openFeature(SettingsPages.FEATURE_APP, SettingsPages.ABOUT));
        eq(SettingsPages.FEATURE_APP, SettingsPages.openFeature(-1, SettingsPages.ABOUT));
        eq(SettingsPages.FEATURE_SPEED, SettingsPages.openFeature(SettingsPages.FEATURE_APP, SettingsPages.SIGN));
        eq(SettingsPages.FEATURE_SPEED, SettingsPages.openFeature(SettingsPages.FEATURE_SPEED, SettingsPages.SIGN));
        String create = member("SettingsActivity", "protected void onCreate(Bundle saved)");
        check(create.contains("Recreate.featureOf(saved==null?null:saved.getDoubleArray(STATE_FEATURE),SettingsPages.FEATURES.length)")
                && create.indexOf("Recreate.featureOf(") < create.indexOf("build()"), "the feature is back before the screen is built");
        check(create.contains("feature=SettingsPages.openFeature(keptFeature,page);") && count(create, "feature=") == 1, "the kept feature is what the screen opens with, and nothing else sets it");
        String save = member("SettingsActivity", "protected void onSaveInstanceState(Bundle out)");
        check(save.contains("out.putDoubleArray(STATE_FEATURE,Recreate.featureState(pendingPage>=0?SettingsPages.featureOf(pendingPage):feature));"), "the feature is saved");
        check(code("SettingsActivity").contains("kept == null ? prefs.settingsPage()"), "a fresh start opens the stored page, and with it its feature");
    }

    /* ------------------------------------------------------------------ C1 */

    static void developerGate() throws Exception {
        List<String> off = new ArrayList<>();
        for (SettingsPages.Card c : SettingsPages.cards(false)) {
            off.add(c.name);
        }
        eq(Arrays.asList("Speed limit", "HUD", "Power bar", "Turn signals", "Blind spot", "Gear tones", "Sprint", "Charging"), off);
        List<String> on = new ArrayList<>();
        for (SettingsPages.Card c : SettingsPages.cards(true)) {
            on.add(c.name);
        }
        eq(Arrays.asList("Speed limit", "HUD", "Power bar", "Turn signals", "Blind spot", "Gear tones", "Sprint", "Charging", "Car readings"), on);
        // Car readings and Watches are not in Settings' switcher in any mode: the nine tabs are the same with developer mode on or off (SS3)
        for (SettingsPages.Feature f : SettingsPages.FEATURES) {
            check(!f.name.equals("Car readings") && !f.name.equals("Watches"), f.name + " is not a tab of Settings");
        }
        eq(9, SettingsPages.FEATURES.length);
        // the activities build both lists from the registry with the stored switch, and name no developer card of their own
        String hub = code("SpeedLimitActivity");
        check(flat(hub).contains("devShown=prefs.devMode();") && flat(hub).contains("cards(page);") && hub.contains("SettingsPages.cards(devShown)"), "the hub's cards come from the registry and developer mode");
        String cardsBuild = member("SpeedLimitActivity", "private void cards(LinearLayout page)");
        check(cardsBuild.contains("shown=SettingsPages.cards(devShown);") && count(cardsBuild, "shown=") == 1 && count(hub, "SettingsPages.CARDS") == 0
                && count(cardsBuild, "card(") == 1 && cardsBuild.contains("card(shown.get(i))"), "every card built is one the registry filter let through");
        check(!hub.contains("\"Car readings\"") && !hub.contains("\"Watches\""), "the hub names no developer card of its own");
        String bar = member("SettingsActivity", "private void build()");
        check(bar.contains("for(intf=0;f<SettingsPages.FEATURES.length;f++)") && bar.contains("Ui.featureTab(this,SettingsPages.FEATURES[f].name"), "the top bar's tabs come from the registry");
        String act = code("SettingsActivity");
        check(!act.contains("pickable(") && !act.contains("canPick(") && !act.contains("rebuildFeatures"), "developer mode changes no tab");
        String again = member("SettingsActivity", "private void refreshAbout()");
        check(!again.contains("rebuildFeatures"), "turning developer mode on or off builds no switcher");
        eq(2, count(code("SettingsActivity"), "refreshAbout();")); // both switches (tap seven times, turn off) refresh About; onResume does not (N1c, pinned in NotifyTests)
        // the Speed limit card's Settings opens the Speed limit feature, whatever page was stored (App settings stores About)
        eq(SettingsPages.SIGN, SettingsPages.speedPage(SettingsPages.SIGN));
        eq(SettingsPages.SPEED_HUD, SettingsPages.speedPage(SettingsPages.SPEED_HUD));
        eq(SettingsPages.FEATURES[SettingsPages.FEATURE_SPEED].pages[0], SettingsPages.speedPage(SettingsPages.POWER_HUD));
        eq(SettingsPages.FEATURES[SettingsPages.FEATURE_SPEED].pages[0], SettingsPages.speedPage(SettingsPages.ABOUT));
        check(flat(member("SpeedLimitActivity", "private Runnable settingsOf(SettingsPages.Card c)"))
                .contains("c.id==SettingsPages.CARD_SPEED){returnnewRunnable(){@Overridepublicvoidrun(){prefs.setSettingsPage(SettingsPages.speedPage(prefs.settingsPage()));startActivity(newIntent(SpeedLimitActivity.this,SettingsActivity.class));}};}"),
                "the Speed limit card's settings icon stores a Speed limit page before it opens Settings (7 Dec list d)");
        check(!code("SettingsActivity").contains("\"Car readings\""), "Settings names no developer feature of its own");
        // a change of developer mode builds the hub again (as before)
        check(flat(member("SpeedLimitActivity", "private void followTheme()")).startsWith("{if(!whatsNewOpen&&(prefs.devMode()!=devShown||MetricsLog.differs(laidDensity,laidFont,laidW,laidH,density(),fontScale(),windowDp(),heightDp())||chargeBigNow()!=chargeBig)){rebuild();return;}"),
                "the hub follows developer mode and a real change of the window size");
        // Speed cameras lives under Speed limit rather than as its own homepage card
        check(SettingsPages.card(SettingsPages.CARD_CAMERA) == null, "the standalone camera card was removed from the homepage");
    }

    /* ------------------------------------------------------------------ C2 */

    static void strip() throws Exception {
        // U14: the drive's state is a chip in the Speed limit card header, the watch's a chip on the Car readings card; neither has a button
        eq("Watch running", SettingsPages.WATCH_CHIP);
        check(!SettingsPages.WATCH_CHIP.contains("Start") && !SettingsPages.WATCH_CHIP.contains("Stop") && !SettingsPages.WATCH_CHIP.contains("Cancel"), "a chip shows a status only");
        eq("Running · D", OpenStart.statusText(true, Event.Gear.D));
        eq("Stopped · —", OpenStart.statusText(false, Event.Gear.UNKNOWN));
        check(!code("SettingsPages").contains("Nothing running") && !code("SettingsPages").contains("CHIP_NONE"), "the running-now strip is gone");
        // the watch is read by its service's class name, which is the real service in the manifest
        eq("com.zkerhub.link.readings.BackgroundWatch", SettingsPages.WATCH_SERVICE);
        check(Files.exists(probeDir.resolve("src/com/zkerhub/link/readings/BackgroundWatch.java")), "the service class exists under that name");
        check(read("AndroidManifest.xml").contains("<service android:name=\"" + SettingsPages.WATCH_SERVICE + "\""), "and the manifest declares it");
        check(SettingsPages.watchRunning(Arrays.asList("a.B", SettingsPages.WATCH_SERVICE)), "a running watch is seen");
        check(!SettingsPages.watchRunning(Arrays.asList("a.B", "com.zkerhub.link.app.DriveService")), "a drive is not a watch");
        check(!SettingsPages.watchRunning(new ArrayList<String>()), "no services, no watch");
        // the hub reads it from the app's own running services, builds a chip with Ui.chip only, and binds and registers nothing
        String hub = code("SpeedLimitActivity");
        String watch = member("SpeedLimitActivity", "private boolean watchRunning()");
        check(watch.contains("getRunningServices(Theme.SERVICES_LISTED_MAX)") && watch.contains("info.service.getClassName()") && watch.contains("SettingsPages.watchRunning(names)"),
                "the watch is read from the running services by name");
        String showState = member("SpeedLimitActivity", "private void showState()");
        check(showState.contains("status.setText(now);") && !showState.contains("setOnClickListener") && !hub.contains("showStatusRow"), "the drive chip is a status: no click");
        for (String action : new String[] {"stopService", "startService", "send(", "exit(", "Runnable", "Intent", "button(", "OnClick", "OnTouch", "setClickable", "DriveService", "prefs."}) {
            check(!showState.contains(action), "the chip shows a state and does nothing: " + action);
        }
        check(flat(hub).contains("watchChip=Ui.chip(this,HomeCards.watchState(true),SettingsPages.WATCH_CHIP);"), "the Car readings chip is a Ui.chip");
        // the hub's only starts and stops are the drive's send() and Exit
        eq(0, count(hub, "startService("));
        eq(0, count(hub, "stopService("));
        eq(1, count(member("SpeedLimitActivity", "private void send(String action)"), "AppStart.startDrive("));
        eq(1, count(member("AppStart", "static boolean startDrive("), "startService("));
        eq(0, count(member("SpeedLimitActivity", "private void exit()"), "stopService("));
        eq(2, count(member("AppExit", "static void all(Context c)"), "stopService("));
        String chip = member("Ui", "static TextView chip(Context c, int state, String s)");
        check(!chip.contains("setOnClickListener") && !chip.contains("setOnTouchListener") && chip.contains("UiSize.touchDp(sizeIndex(c))"), "the chip has no tap and is the button's touch height high (HC12, A8)");
        for (String banned : new String[] {"bindService", "BroadcastReceiver", "registerReceiver", "sendBroadcast"}) {
            check(!hub.contains(banned), "the hub uses " + banned);
            check(!code("SettingsActivity").contains(banned), "Settings uses " + banned);
        }
        check(flat(member("SpeedLimitActivity", "private void refresh()")).contains("showState();watchOn=watchRunning();if(watchChip!=null){"), "the chips follow the page refresh");
    }

    private static List<Integer> ints(int[] a) {
        List<Integer> out = new ArrayList<>();
        for (int v : a) {
            out.add(v);
        }
        return out;
    }

    /* ------------------------------------------------------------------ C3 */

    private static boolean inside(float[] poly, double x, double y) {
        boolean in = false;
        int n = poly.length / 2;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            double xi = poly[2 * i];
            double yi = poly[2 * i + 1];
            double xj = poly[2 * j];
            double yj = poly[2 * j + 1];
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) {
                in = !in;
            }
        }
        return in;
    }

    /** The launcher icon's own geometry (LG5 leaves the PNG as it was): the mark's box on the 1024 tile and its bars. */
    private static final int ICON_X = 308;
    private static final int ICON_Y = 346;
    private static final float[] ICON_TOP = {0f, 0f, 408f, 0f, 282f, 103f, 0f, 103f};
    private static final float[] ICON_BOTTOM = {126f, 229f, 408f, 229f, 408f, 332f, 0f, 332f};

    private static int kind(double x, double y) {
        double mx = x - ICON_X;
        double my = y - ICON_Y;
        return inside(ICON_TOP, mx, my) ? 1 : inside(ICON_BOTTOM, mx, my) ? 2 : 0;
    }

    static void logoShape() throws Exception {
        // LG7: the tile and bars are the same by day and by night; the tile is today's flat teal
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            eq(0xFF087EAA, Theme.logoTile);
            eq(0xFFBDE5F1, Theme.logoTop);
            eq(0xFFFFFFFF, Theme.logoBottom);
        }
        // the bare Z in the top bar: pair P1, by day and by night (LG5)
        Theme.apply(false);
        eq(0xFF3593B9, Theme.logoBareTop);
        eq(0xFF076F97, Theme.logoBareBottom);
        Theme.apply(true);
        eq(0xFFBDE5F1, Theme.logoBareTop);
        eq(0xFFFFFFFF, Theme.logoBareBottom);
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            String m = night ? "night" : "day";
            check(SettingsTests.contrast(Theme.logoBareTop, Theme.pageBg) >= Theme.CONTROL_CONTRAST_MIN, m + ": the bare Z's top bar reads on the page");
            check(SettingsTests.contrast(Theme.logoBareBottom, Theme.pageBg) >= Theme.CONTROL_CONTRAST_MIN, m + ": the bare Z's bottom bar reads on the page");
        }
        Theme.apply(false);
        eq(115, Theme.LOGO_BARE_CAP_PCT);
        // the launcher PNG is unchanged: its pixels still are the icon's colours where the icon's own bars are
        BufferedImage icon = javax.imageio.ImageIO.read(probeDir.resolve("branding/zker-hub-icon-1024.png").toFile());
        eq(Theme.LOGO_TILE_UNITS, icon.getWidth());
        eq(Theme.LOGO_TILE_UNITS, icon.getHeight());
        int[] want = {0xFF087EAA, Theme.logoTop, Theme.logoBottom};
        int checked = 0;
        int[] seen = new int[3];
        for (int y = 3; y < icon.getHeight() - 3; y += 5) {
            for (int x = 3; x < icon.getWidth() - 3; x += 5) {
                int k = kind(x, y);
                // away from an edge only: the same kind a few pixels round it
                if (kind(x - 3, y - 3) != k || kind(x + 3, y + 3) != k || kind(x - 3, y + 3) != k || kind(x + 3, y - 3) != k) {
                    continue;
                }
                int rgb = icon.getRGB(x, y) & 0xFFFFFF;
                int expect = want[k] & 0xFFFFFF;
                check(Math.abs((rgb >> 16) - (expect >> 16)) <= 2 && Math.abs(((rgb >> 8) & 0xFF) - ((expect >> 8) & 0xFF)) <= 2
                        && Math.abs((rgb & 0xFF) - (expect & 0xFF)) <= 2, "the icon at " + x + "," + y + " is " + Integer.toHexString(rgb) + ", the logo's kind " + k + " is " + Integer.toHexString(expect));
                seen[k]++;
                checked++;
            }
        }
        check(checked > 5000 && seen[0] > 1000 && seen[1] > 500 && seen[2] > 500, "points checked " + checked + " " + Arrays.toString(seen));
        // LG5: the mark is 612 by 498 units, centred on the tile, its bars the icon's scaled x1.5
        eq(206, Theme.LOGO_MARK_X);
        eq(263, Theme.LOGO_MARK_Y);
        eq(612, Theme.LOGO_MARK_W);
        eq(498, Theme.LOGO_MARK_H);
        eq(Theme.LOGO_TILE_UNITS, 2 * Theme.LOGO_MARK_X + Theme.LOGO_MARK_W);
        eq(Arrays.toString(new float[] {0f, 0f, 612f, 0f, 423f, 154.5f, 0f, 154.5f}), Arrays.toString(Theme.LOGO_TOP_BAR));
        eq(Arrays.toString(new float[] {189f, 343.5f, 612f, 343.5f, 612f, 498f, 0f, 498f}), Arrays.toString(Theme.LOGO_BOTTOM_BAR));
        for (int i = 0; i < ICON_TOP.length; i++) {
            check(Math.abs(Theme.LOGO_TOP_BAR[i] - ICON_TOP[i] * 1.5f) < 0.01f && Math.abs(Theme.LOGO_BOTTOM_BAR[i] - ICON_BOTTOM[i] * 1.5f) < 0.01f, "the bar corners are the icon's x1.5");
        }
        // drawn as vector shapes from the tokens (LG7, TA): the flat tile (no shader, no rim, square corners), then the bars; nothing is a bitmap
        String icons = code("Icons");
        String logo = member("Icons", "void logo(Canvas c, float x, float y, float side)");
        check(logo.contains("fill.setColor(Theme.logoTile);c.drawRect(x,y,x+side,y+side,fill);") && !logo.contains("Shader") && !logo.contains("Gradient") && !logo.contains("drawRoundRect")
                && logo.contains("Theme.LOGO_TOP_BAR") && logo.contains("Theme.LOGO_BOTTOM_BAR") && logo.contains("Theme.logoTop") && logo.contains("Theme.logoBottom")
                && logo.contains("Theme.LOGO_MARK_X*scale"),
                "the logo is the flat tile and the two bars from the tokens");
        check(!icons.contains("Shader") && !icons.contains("LinearGradient") && !code("Ui").contains("LinearGradient") && !code("Theme").contains("logoTileLight") && !code("Theme").contains("logoRim"),
                "no gradient, shader or rim on the logo");
        check(!icons.contains("Bitmap") && !icons.contains("decode") && !code("Ui").contains("Bitmap"), "the logo is not a scaled picture");
        // the bare Z (LG5): two bars in the top bar pair, no tile, no shader
        String bare = member("Icons", "void bare(Canvas c, float x, float y, float height)");
        check(count(bare, "bar(") == 2 && bare.contains("Theme.logoBareTop") && bare.contains("Theme.logoBareBottom") && bare.contains("height/Theme.LOGO_MARK_H")
                && !bare.contains("drawRect") && !bare.contains("drawRoundRect") && !bare.contains("Shader") && !bare.contains("logoTile") && !bare.contains("Theme.logoTop")
                && !bare.contains("Theme.logoBottom"), "the bare Z is the two bars in the top bar pair");
        // the sizes: 64 dp on the hub, 96 dp on About (tiles); the top bar has the bare Z at 115 % of the title's capitals (FitTests f5h for the cap height)
        eq(64, Theme.LOGO_HEADER_DP);
        eq(96, Theme.LOGO_ABOUT_DP);
        check(code("SpeedLimitActivity").contains("Ui.logo(this, Ui.dp(this, Theme.LOGO_HEADER_DP))"), "the hub header has the logo");
        String act = code("SettingsActivity");
        check(act.contains("Ui.logo(this, Ui.dp(this, Theme.LOGO_ABOUT_DP))") && count(act, "Ui.logo(") == 1, "About has the tile and nothing else in Settings does");
        String top = member("SettingsActivity", "private void build()");
        check(top.contains("top.addView(Ui.bareLogo(this,Ui.logoBarePx(this)),Ui.bareAt(this,Ui.logoBarePx(this)));") && !top.contains("Ui.logo(") && !top.contains("logoCapPx"),
                "the top bar has the bare Z, no tile");
        check(member("Ui", "static int logoBarePx(Context c)").contains("logoCapPx(c)*Theme.LOGO_BARE_CAP_PCT/Theme.PERCENT"), "the bare Z is LOGO_BARE_CAP_PCT of the cap height");
        eq(123, Ui.bareWidth(100));
        eq(612, Ui.bareWidth(498));
        eq(246, Ui.bareWidth(200));
        eq(2, Ui.bareWidth(1));
        for (int h = 1; h < 400; h++) {
            check(Ui.bareWidth(h) * Theme.LOGO_MARK_H >= h * Theme.LOGO_MARK_W && (Ui.bareWidth(h) - 1) * Theme.LOGO_MARK_H < h * Theme.LOGO_MARK_W, "the bare width rounds up, h " + h);
        }
        check(member("Ui", "static LinearLayout.LayoutParams bareAt(Context c, int height)").contains("newLinearLayout.LayoutParams(bareWidth(height),height)"), "the bare Z's place has the Z's aspect, not a square");
        check(member("Ui", "static int bareWidth(int height)").contains("(height*Theme.LOGO_MARK_W+Theme.LOGO_MARK_H-1)/Theme.LOGO_MARK_H"), "the width is rounded up in integers");
        // the bare Z is in the Settings top bar only: one call in the whole app, in build()
        for (String cls : appSources()) {
            String c = code(cls);
            int n = count(c, "bareLogo(") + count(c, "bareAt(") + count(c, ".bare(");
            if (cls.equals("Ui")) {
                eq(3, n);
            } else if (cls.equals("Icons")) {
                eq(0, count(c, "bareLogo(") + count(c, "bareAt("));
            } else if (cls.equals("SettingsActivity")) {
                eq(2, n);
                eq(2, count(top, "bareLogo(") + count(top, "bareAt("));
            } else if (cls.equals("RailButtons")) {
                eq(1, n);
            } else {
                eq(0, n);
            }
        }
        String bareView = member("Ui", "static View bareLogo(Context c, final int height)");
        check(bareView.contains("icons.bare(canvas,0,0,height)") && bareView.contains("setMeasuredDimension(bareWidth(height),height)") && !bareView.contains("icons.logo("),
                "the bare view draws the bare Z at its own size");
    }

    static void faintValues() throws Exception {
        eq(4, Theme.LOGO_FAINT_ALPHA_DAY_PCT);
        eq(3, Theme.LOGO_FAINT_ALPHA_NIGHT_PCT);
        eq(58, Theme.LOGO_FAINT_SHARE_PCT);
        Theme.apply(false);
        eq(4, Theme.logoFaintAlphaPct());
        eq(0xFF076F97, Theme.logoFaint);
        eq(4 * 255 / 100, Theme.logoFaintFill() >>> 24);
        Theme.apply(true);
        eq(3, Theme.logoFaintAlphaPct());
        eq(0xFFFFFFFF, Theme.logoFaint);
        eq(3 * 255 / 100, Theme.logoFaintFill() >>> 24);
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            String m = night ? "night" : "day";
            int under = Theme.pageUnderMark();
            check(under != Theme.pageBg, m + ": the mark changes the page colour under it");
            check(SettingsTests.contrast(Theme.pageInk, under) >= Theme.CONTRAST_MIN, m + ": the ink over the mark");
            check(SettingsTests.contrast(Theme.pageMuted, under) >= Theme.CONTRAST_MIN, m + ": the muted ink over the mark");
            check(SettingsTests.contrast(Theme.accent, under) >= Theme.CONTRAST_MIN, m + ": the accent text over the mark");
            check(SettingsTests.contrast(Theme.control, under) >= Theme.CONTROL_CONTRAST_MIN, m + ": the control edge over the mark");
            // the global text and control checks read these pairs, so they cover the mark too
            boolean text = false;
            for (int[] pair : Theme.textPairs()) {
                text |= pair[1] == under;
            }
            boolean control = false;
            for (int[] pair : Theme.controlPairs()) {
                control |= pair[1] == under;
            }
            check(text && control, m + ": the pairs list the page under the mark");
        }
        Theme.apply(false);
        // bars only, no tile (S118a): the faint drawing never uses the tile's colour or a square
        String faint = member("Icons", "void faint(Canvas c, float right, float bottom, float height)");
        check(faint.contains("Theme.logoFaintFill()") && !faint.contains("logoTile") && !faint.contains("drawRect") && count(faint, "bar(") == 2, "the faint mark is the two bars");
    }

    static void faintPlace() throws Exception {
        String act = flat(code("SettingsActivity"));
        // fixed: drawn into the window itself, under the page and above nothing, once; not inside any scrolling view
        eq(1, count(act, "Ui.faint("));
        check(act.contains("frame.addView(Ui.faint(this),newFrameLayout.LayoutParams(-1,-1));frame.addView(root,newFrameLayout.LayoutParams(-1,-1));"),
                "the faint mark is the frame's first child, behind the page");
        check(!act.contains("scroll.addView(Ui.faint") && !act.contains("content.addView(Ui.faint") && !act.contains("second.addView(Ui.faint")
                && !act.contains("navScroll.addView(Ui.faint") && !act.contains("root.addView(Ui.faint"), "it is in no scrolling view");
        String build = member("SettingsActivity", "private void build()");
        check(build.contains("Ui.faint(this)"), "it is made by the page, not the guided setup");
        check(!member("SettingsActivity", "private void buildWizard()").contains("faint"), "the guided setup has none");
        String faint = member("Ui", "static View faint(Context c)");
        check(faint.contains("protectedvoidonDraw(Canvasc"), "the view only draws");
        for (String moves : new String[] {"Anim", "animate", "translate", "postInvalidate", "invalidate", "Scroll", "setTranslation", "onTouch", "setOnClick"}) {
            check(!faint.contains(moves), "the faint mark moves or reacts: " + moves);
        }
        // never on the rail, the sign, the HUD or any other screen: only Settings (and the pieces it is made of) knows the faint mark
        for (String cls : appSources()) {
            String c = code(cls);
            boolean knows = c.contains("faint(") || c.contains("logoFaint") || c.contains("LOGO_FAINT") || c.contains("pageUnderMark");
            if (knows) {
                check(Arrays.asList("Ui", "Icons", "Theme", "SettingsActivity").contains(cls), cls + " draws or reads the faint mark");
            }
            boolean logo = c.contains("Ui.logo(") || c.contains(".logo(") || c.contains("logoTile") || c.contains("logoTop") || c.contains("bareLogo") || c.contains("logoBare");
            if (logo) {
                check(Arrays.asList("Ui", "Icons", "Theme", "SettingsActivity", "SpeedLimitActivity").contains(cls), cls + " draws the logo");
            }
        }
        for (String driving : new String[] {"RailView", "RailWindow", "HudView", "HudWindow", "HudStage", "SignRenderer", "QuickPanel", "QuickButton", "DriveService"}) {
            String c = code(driving);
            check(!c.contains("faint") && !c.contains("Faint") && !c.contains("Ui.logo(") && !c.contains("logoTile") && !c.contains("bareLogo") && !c.contains("logoBare"), driving + " is seen while driving and has no mark");
        }
    }

    /* ------------------------------------------------------------------ attacks 3, 4, 6, 7 */

    static void homes() throws Exception {
        String hub = code("SpeedLimitActivity");
        check(hub.contains("AboutCredits.SHORT"), "the hub carries the OSM and data.gov.sg credits");
        String settings = code("SettingsActivity");
        check(settings.contains("AboutCredits.all()") && settings.contains("AboutCredits.LICENCE"), "About carries them too");
        String hudCard = member("SpeedLimitActivity", "private void hudCard(LinearLayout card)");
        check(hudCard.contains("buildCheckSwitch(card);"), "the screen check is on the HUD card");
        check(hub.contains("\"Screen check: \""), "its button says Screen check: the mode (F5f)");
        String speed = member("SpeedLimitActivity", "private void speedCard(LinearLayout card)");
        check(speed.contains("button(allowRow,\"Allowlocation\"") && speed.contains("\"Chime\"") && !flat(member("SpeedLimitActivity", "private LinearLayout card(SettingsPages.Card c)")).contains("\"Testchime\"")
                && speed.contains("button(drive,\"Mapandcorrections\"") && !speed.contains("\"Settings\",false"), "Allow location, the chime toggle and the map keep their place on the Speed limit card");
        String cards = member("SpeedLimitActivity", "private LinearLayout card(SettingsPages.Card c)");
        check(cards.contains("speedCard(card);") && cards.contains("hudCard(card);"), "the cards fill from their methods");
    }

    static void exitEndsAll() throws Exception {
        String exit = member("SpeedLimitActivity", "private void exit()");
        eq("{AppExit.all(this);finish();}", exit);
        eq("{OpenStart.markExited();if(DriveService.running()){c.stopService(newIntent(c,DriveService.class));}"
                + "c.stopService(newIntent().setClassName(c,\"com.zkerhub.link.readings.BackgroundWatch\"));"
                + "ChargeService.stop((ContextWrapper)c);ScreenCheck.get(c).off();QuickSession.shared().setHidden(false);QuickSession.shared().endSnooze();"
                + "OpenStart.clearStopped();for(ActivityManager.AppTaskt:((ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE)).getAppTasks()){t.finishAndRemoveTask();}}",
                member("AppExit", "static void all(Context c)"));
        String code = code("SpeedLimitActivity");
        eq(1, count(code, "exit();"));
        check(member("SpeedLimitActivity", "private void header(LinearLayout page)").contains("button(actions,\"Exit\",false,newRunnable(){@Overridepublicvoidrun(){exit();}});"),
                "Exit on the hub calls exit() and nothing else");
    }

    static void menuPinned() throws Exception {
        String nav = member("SettingsActivity", "private LinearLayout navColumn()");
        // the list holds the open feature's pages only, scrolls on its own with the fade, and the pinned entries are outside it
        check(nav.contains("for(intp:SettingsPages.FEATURES[feature].pages){list.addView(navItems.get(p),navRowAt());}"), "only the open feature's pages are in the list, in the registry's order");
        eq(1, count(nav, "list.addView("));
        check(nav.contains("navScroll.setVerticalFadingEdgeEnabled(true);navScroll.setFadingEdgeLength(Ui.dp(this,Theme.PAGE_FADE_DP));navScroll.addView(list);"),
                "the list scrolls with the fade");
        int scroll = nav.indexOf("nav.addView(navScroll,");
        int guided = nav.indexOf("nav.addView(Ui.button(this,\"Guidedsetup\"");
        check(scroll > 0 && guided > scroll, "Guided setup is pinned after the list, outside it");
        check(nav.contains("if(feature==SettingsPages.FEATURE_SPEED){"), "Guided setup on Speed limit only");
        check(!code("SettingsActivity").contains("appItem") && !nav.contains("FEATURE_APP"), "App is a tab of the top bar and no pinned item (SS2)");
        check(!nav.contains("list.addView(Ui.button("), "nothing pinned is inside the scrolling list");
        // F5a: one divider between the list and the pinned Guided setup, on Speed limit, and in none of the list
        int divider = nav.indexOf("nav.addView(Ui.divider(this),Ui.dividerAt(this));");
        check(divider > scroll && divider < guided, "the divider is after the list and before Guided setup");
        eq(1, count(nav, "Ui.divider("));
        check(nav.contains("if(feature==SettingsPages.FEATURE_SPEED){nav.addView(Ui.divider(this),Ui.dividerAt(this));"), "the divider is there whenever something is pinned");
        check(!nav.contains("list.addView(Ui.divider"), "the divider is not in the scrolling list");
        eq(1, Theme.NAV_DIVIDER_DP);
        String ui = flat(code("Ui"));
        check(ui.contains("d.setColor(Theme.line);v.setBackground(d);") && ui.contains("p.topMargin=dpk(c,Theme.TARGET_GAP_DP);") && ui.contains("newLinearLayout.LayoutParams(-1,Math.max(1,dp(c,Theme.NAV_DIVIDER_DP)))"),
                "the divider is full width, NAV_DIVIDER_DP high, in the line colour, SPACE_M above");
        eq(12, Theme.SPACE_M_DP);
        eq(Theme.SPACE_M_DP, Theme.TARGET_GAP_DP);
        // the open page is brought into view when the list is cut
        String show = member("SettingsActivity", "private void showFeature()");
        String keep = member("Ui", "static void keepInView(final ScrollView scroll, final View item, final int margin)");
        check(show.contains("Ui.keepInView(navScroll,navItems.get(page),Ui.dp(this,Theme.PAGE_FADE_DP));") && keep.contains("scrollFor(item.getTop(),item.getBottom(),scroll.getScrollY(),scroll.getHeight(),((View)item.getParent()).getHeight(),margin)")
                && keep.contains("scroll.scrollTo(0,to)"), "the open item is brought into view");
        // 11 pages fit one feature's list and the menu is at most the 13 the mockup allows
        check(SettingsPages.FEATURES[SettingsPages.FEATURE_SPEED].pages.length <= 13, "at most 13 items in a feature's list");
        // a tab chosen shows the page its feature had open when it was left, or its first, with the feature's own menu
        String pick = member("SettingsActivity", "private void pick(int f)");
        check(pick.contains("if(f==feature){return;}lastPage[feature]=page;feature=f;navBox.removeAllViews();navBox.addView(navColumn(),navAt());open(lastPage[f]>=0?lastPage[f]:SettingsPages.FEATURES[f].pages[0]);showFeature();"),
                "a tab opens the feature's page with its own menu");
    }

    static void appNoReset() throws Exception {
        check(!SectionKeys.resets(SettingsPages.ABOUT), "the App page has no Reset section (S174 O6)");
        eq(0, SectionKeys.of(SettingsPages.ABOUT).length);
        eq(0, SectionKeys.fieldsOf(SettingsPages.ABOUT).length);
        check(flat(member("SettingsActivity", "private void open(int index)")).contains("resetSection.setVisibility(SectionKeys.resets(page)?View.VISIBLE:View.GONE);"), "the button follows the page, and is hidden where nothing resets (F3)");
        String about = member("SettingsActivity", "private void about()");
        check(!about.contains("Resetsection") && !about.contains("resetSection"), "About builds no section reset of its own");
        check(about.contains("\"Resetallsettings\""), "the global reset stays on About");
    }

    static void coloursPanel() throws Exception {
        // Colours was folded into Sign (D-A): both look pages have rows, so the panel is built on both; the Now line and the saved looks are on Sign only
        String build = flat(code("VisualPage"));
        check(build.contains("panel=Ui.column(context);page.addView(panel,Ui.cardBelow(context,-1));widgets.panelInset(Ui.dp(context,Theme.FOLDER_INSET_DP));widgets.plainRows(true);groups(panel);widgets.plainRows(false);widgets.panelInset(0);"),
                "the panel is built on a page that has rows");
        check(build.contains("if(panel!=null){Ui.folder(context,panel,!same);"), "its border is drawn only when there is one");
        eq(1, count(build, "panel=Ui.column(context);"));
        // what the page shows: the Now line and the saved looks (Sign), the switch, its note, the tabs (while Separate) and the panel, in that order
        String page = member("VisualPage", "LinearLayout build(int which)");
        int saved = page.indexOf("page.addView(widgets.custom(\"Savedlooks\"");
        int sw = page.indexOf("\"HUDwarning\"");
        int note = page.indexOf("note=Ui.quiet(");
        int tabs = page.indexOf("page.addView(tabs,");
        int panel = page.indexOf("panel=Ui.column(context);");
        check(saved > 0 && sw > saved && note > sw && tabs > note && panel > tabs, "the saved looks, the switch, its note, the tabs, then the panel");
    }

    static void noNewPowers() throws Exception {
        String manifest = read("AndroidManifest.xml").replaceAll("(?s)<!--.*?-->", " ");
        Matcher m = Pattern.compile("<uses-permission[^>]*android:name=\"([^\"]+)\"").matcher(manifest);
        int permissions = 0;
        while (m.find()) {
            permissions++;
        }
        eq(9, permissions);
        check(!manifest.contains("<receiver") && count(manifest, "<provider") == 1 && manifest.contains("com.zkerhub.link.app.ApkFileProvider"), "no receiver, only ApkFileProvider");
        for (String cls : new String[] {"SpeedLimitActivity", "SettingsActivity", "SettingsPages", "PageFrame", "Ui", "Icons", "Recreate"}) {
            String c = code(cls);
            for (String banned : new String[] {"bindService", "WakeLock", "BOOT_COMPLETED", "openCamera", "setFunctionValue"}) {
                check(!c.contains(banned), cls + " uses " + banned);
            }
        }
        // the allowlist grew only by the named members of this step
        String allow = read("test/app-allowlist.txt");
        for (String line : new String[] {"android/graphics/Path", "android/graphics/Canvas#drawPath", "android/app/ActivityManager#getRunningServices",
                "android/app/ActivityManager$RunningServiceInfo", "android/content/ComponentName#getClassName", "android/view/View#getTop",
                "android/view/View#getBottom", "android/widget/ScrollView#scrollTo", "android/widget/LinearLayout#setMinimumHeight"}) {
            eq(1, count(allow, "\n" + line + "\n"));
        }
        check(!allow.contains("bindService") && !allow.contains("ContextWrapper#bind"), "no bind on the allowlist");
    }
}
