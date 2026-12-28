package com.zkerhub.link.app;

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
 * Plain-JVM tests for the settings-structure build (DECISIONS SS1 to SS4; refuter-02's attack rows 1 to 19 and the dependent rows of SS4). The pure parts
 * (the page registry, the stored names, the Reset sections, the rules of {@link Applies}, the Now lines, the split over shown rows) are run; what needs a
 * screen (the activities, the views) is checked by reading the source, and the rows only a car or an emulator can show are SKIPPED and listed in the
 * builder report (row 12: the fit of the menus and the top bar at 849 and 697 dp, font 1.0 and 1.3).
 */
public final class SettingsStructureTests {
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
        run("row 1 the stored-name map: every older name opens the page that replaced it, an unknown one the first", SettingsStructureTests::row1NameMap);
        run("row 2 the three HUD pages have three keys, and the open page is stored under its key", SettingsStructureTests::row2DistinctKeys);
        run("row 3 an intent's page name is a key or an older name, and an unknown one keeps the stored page", SettingsStructureTests::row3IntentNames);
        run("row 4 onNewIntent builds the menu of the page's feature before it opens the page", SettingsStructureTests::row4OnNewIntent);
        run("row 5 the ways into Settings name the pages of the new structure", SettingsStructureTests::row5DeepLinks);
        run("row 6 the texts that name a path name pages that exist", SettingsStructureTests::row6PathTexts);
        run("row 7 every moved key is in exactly one section, the one the table gives", SettingsStructureTests::row7OneSection);
        run("row 8 Reset all keeps its keys and the places survive it", SettingsStructureTests::row8ResetAll);
        run("row 9 a power-bar Reset writes the page's direction, and a removed key could not fall back on the shared one", SettingsStructureTests::row9ResetDirection);
        run("row 10 the Reset section button is hidden where nothing resets", SettingsStructureTests::row10ResetHidden);
        run("row 11 the match switches are in the Turn signals section, the preview switch in none", SettingsStructureTests::row11MatchAndPreview);
        run("row 13 every page has its menu item and its icon", SettingsStructureTests::row13Menu);
        run("row 14 an Undo reaches across a feature switch: the pill and its series belong to the screen, not to a page", SettingsStructureTests::row14UndoAcross);
        run("row 15 a page or feature change stops the chime test, the previews, their frames and Also on HUD", SettingsStructureTests::row15StopsOnChange);
        run("row 16 the six tabs are the same in every mode, and Watches and Car readings are not among them", SettingsStructureTests::row16Tabs);
        run("row 17 a recreate keeps the feature, the page and the scroll, and Appearance is on About", SettingsStructureTests::row17Recreate);
        run("SS4 each dependent row has its rule, and the rule says shown only while the parent is on and the choice uses it", SettingsStructureTests::ss4Rules);
        run("SS4 the Turn signals rows by look and by switch", SettingsStructureTests::ss4Turn);
        run("SS4 the Power bar rows by look and by switch", SettingsStructureTests::ss4Power);
        run("SS4 every dependent row of every page goes through one helper, and the pages name their rules", SettingsStructureTests::ss4Wiring);
        run("SS4 a hidden row is hidden, not greyed, and nothing stored is touched by hiding", SettingsStructureTests::ss4HiddenNotGreyed);
        run("SS4 the layout engine sees a hidden row as absent and decides the columns again when rows appear or go", SettingsStructureTests::ss4Split);
        run("D-A the Now lines, and the age on the Sources line follows its switch (U11)", SettingsStructureTests::nowLines);
        run("D-A the folded pages: saved looks on Sign, the Speed group on Sources, Theme under App, switches for plain on or off", SettingsStructureTests::folded);
        System.out.println("settings-structure: " + passed + " passed");
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " settings-structure cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   settings-structure " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL settings-structure " + name + ": " + t);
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

    private static int count(String s, String what) {
        int n = 0;
        for (int at = s.indexOf(what); at >= 0; at = s.indexOf(what, at + 1)) {
            n++;
        }
        return n;
    }

    private static Set<String> keys(int page) {
        return new HashSet<>(Arrays.asList(SectionKeys.of(page)));
    }

    /* ------------------------------------------------------------------ rows 1 to 3 */

    static void row1NameMap() throws Exception {
        Object[][] older = {{"Sources", SettingsPages.SOURCES}, {"Speed & GPS", SettingsPages.SOURCES}, {"Over-limit", SettingsPages.OVER},
            {"Sign", SettingsPages.SIGN}, {"Colours", SettingsPages.SIGN}, {"Visual warning", SettingsPages.SIGN}, {"Edge", SettingsPages.EDGE},
            {"Chime", SettingsPages.CHIME}, {"HUD", SettingsPages.SPEED_HUD}, {"Overlay", SettingsPages.RAIL}, {"Quick button", SettingsPages.QUICK},
            {"Layout", SettingsPages.LAYOUT}, {"Power bar", SettingsPages.POWER_LOOK}, {"Turn signals", SettingsPages.TURN}, {"About", SettingsPages.ABOUT}, {"Speed limit/Gear tones", SettingsPages.GEAR}};
        eq(older.length, Theme.PAGE_OLD_NAMES.length);
        eq(Theme.PAGE_OLD_NAMES.length, Theme.PAGE_OLD_KEYS.length);
        for (Object[] o : older) {
            eq(o[1], SettingsPages.pageOf((String) o[0]));
            eq(o[1], PageFrame.pageNamed((String) o[0]));
            check(Arrays.asList(Theme.PAGE_OLD_NAMES).contains(o[0]), "the table lists " + o[0]);
        }
        for (String key : Theme.PAGE_OLD_KEYS) {
            check(SettingsPages.pageOrNone(key) >= 0 && Arrays.asList(SettingsPages.KEYS).contains(key), "an older name opens a real key: " + key);
        }
        eq(0, SettingsPages.pageOf("Cameras"));
        eq(0, SettingsPages.pageOf(null));
        eq(-1, SettingsPages.pageOrNone("Cameras"));
    }

    static void row2DistinctKeys() throws Exception {
        eq(SettingsPages.NAMES.length, SettingsPages.KEYS.length);
        eq(new HashSet<>(Arrays.asList(SettingsPages.KEYS)).size(), SettingsPages.KEYS.length);
        int huds = 0;
        for (int p = 0; p < SettingsPages.NAMES.length; p++) {
            huds += SettingsPages.NAMES[p].equals("HUD") ? 1 : 0;
            eq(p, PageFrame.pageNamed(PageFrame.pageKey(p)));
        }
        eq(3, huds);
        check(!SettingsPages.KEYS[SettingsPages.SPEED_HUD].equals(SettingsPages.KEYS[SettingsPages.POWER_HUD])
                && !SettingsPages.KEYS[SettingsPages.POWER_HUD].equals(SettingsPages.KEYS[SettingsPages.DISPLAY_HUD])
                && !SettingsPages.KEYS[SettingsPages.SPEED_HUD].equals(SettingsPages.KEYS[SettingsPages.DISPLAY_HUD]), "the three HUD pages have three keys");
        check(flat(code("AppPrefs")).contains("putString(SettingsCodec.SETTINGS_PAGE,PageFrame.pageKey(page))"), "the page is stored under its key");
        check(flat(code("PageFrame")).contains("returnSettingsPages.KEYS[page];"), "the key is the registry's");
    }

    static void row3IntentNames() throws Exception {
        eq(SettingsPages.POWER_SCREEN, PowerControls.pageOf("Power bar/Screen"));
        eq(SettingsPages.POWER_LOOK, PowerControls.pageOf("Power bar"));
        eq(-1, PowerControls.pageOf(null));
        eq(-1, PowerControls.pageOf("Power bar/Nope"));
        String create = flat(member("SettingsActivity", "protected void onCreate(Bundle saved)"));
        check(create.contains("intnamed=saved==null?PowerControls.pageOf(getIntent().getStringExtra(PowerControls.EXTRA_PAGE)):-1;if(named>=0){page=named;}"),
                "onCreate opens the named page; no name or an unknown one keeps the stored page");
        check(flat(member("SettingsActivity", "protected void onNewIntent(Intent intent)")).contains("if(named<0){return;}"), "a name that is no page changes nothing");
    }

    /* ------------------------------------------------------------------ row 4, 5, 6 */

    static void row4OnNewIntent() throws Exception {
        String onNew = member("SettingsActivity", "protected void onNewIntent(Intent intent)");
        check(onNew.contains("goTo(named);"), "the named page opens through goTo");
        String goTo = member("SettingsActivity", "private void goTo(int target)");
        check(goTo.contains("navBox.removeAllViews();navBox.addView(navColumn(),navAt());open(target);showFeature();"), "the menu is made again, then the page opens: " + goTo);
        check(goTo.indexOf("navBox.removeAllViews()") < goTo.indexOf("open(target)") && goTo.contains("feature=f;"), "the feature is the page's own before the menu is made");
    }

    static void row5DeepLinks() throws Exception {
        check(flat(code("PowerWindow")).contains("SettingsLink.open(context,SettingsPages.POWER_SCREEN)") && flat(code("SettingsLink")).contains("putExtra(PowerControls.EXTRA_PAGE,SettingsPages.KEYS[page])"), "the floating bar's Settings button opens Power bar > Screen");
        check(flat(code("SpeedLimitActivity")).contains("c.id==SettingsPages.CARD_HUD){returnopenPage(SettingsPages.LAYOUT);") && !code("SpeedLimitActivity").contains("\"Adjust\""), "the HUD card's settings icon opens Display > HUD layout");
        for (SettingsPages.Card c : SettingsPages.CARDS) {
            if (c.name.equals("HUD")) {
                eq(SettingsPages.LAYOUT, c.page);
            }
        }
        check(!code("DriveService").contains("EXTRA_PAGE"), "the rail's Settings button names no page: the stored one opens");
        eq(SettingsPages.SPEED_HUD, SettingsPages.speedPage(SettingsPages.SPEED_HUD));
        eq(SettingsPages.SOURCES, SettingsPages.speedPage(SettingsPages.ABOUT));
        eq(SettingsPages.SOURCES, SettingsPages.speedPage(SettingsPages.RAIL));
        check(flat(code("SpeedLimitActivity")).contains("prefs.setSettingsPage(SettingsPages.ABOUT);"), "App settings opens App > About");
    }

    static void row6PathTexts() throws Exception {
        check(code("WizardPage").contains("Settings › Speed limit › Edge, HUD tab") && !code("WizardPage").contains("Visual warning, HUD tab"), "the setup names the Edge page");
        check(code("WhatsNewView").contains("Settings › App › About › What's new") && !code("WhatsNewView").contains("Settings, About,"), "What's new says where it is");
        check(code("SettingsActivity").contains("Also on Display › Layout for every HUD mode.") && !code("SettingsActivity").contains("the HUD bar is placed on Layout"), "the HUD bar's note names Display > Layout");
        // no text of the app names a page that is gone
        for (String name : new String[] {"\"Colours\"", "\"Speed & GPS\"", "\"Overlay\""}) {
            for (String file : new String[] {"SettingsActivity", "VisualPage", "HudPage", "LayoutPage", "WizardPage", "SpeedLimitActivity", "WhatsNewView", "PowerWindow", "NavIcon", "PageFrame", "SettingsPages"}) {
                check(!code(file).contains(name), file + " names the page " + name + " that is gone");
            }
        }
    }

    /* ------------------------------------------------------------------ rows 7 to 11 */

    private static Set<String> set(String... keys) {
        return new HashSet<>(Arrays.asList(keys));
    }

    static void row7OneSection() throws Exception {
        Set<String> power = set(SettingsCodec.POWER_STYLE, SettingsCodec.POWER_CORNER, SettingsCodec.POWER_FILL, SettingsCodec.POWER_ACCEL_COLOUR, SettingsCodec.POWER_REGEN_COLOUR,
                SettingsCodec.POWER_REGEN_LEN, SettingsCodec.POWER_TRACK, SettingsCodec.POWER_FULL, SettingsCodec.POWER_SMOOTH, SettingsCodec.POWER_BRAKE, SettingsCodec.POWER_BRAKE_FULL,
                SettingsCodec.POWER_REGEN_EST, SettingsCodec.POWER_REGEN_AFULL, SettingsCodec.POWER_REGEN_LIFT, SettingsCodec.POWER_REGEN_TAU, SettingsCodec.POWER_REGEN_MASS, SettingsCodec.POWER_REGEN_KW,
                SettingsCodec.POWER_METER_LABELS, SettingsCodec.POWER_METER_MARKS, SettingsCodec.POWER_METER_PEAK, SettingsCodec.POWER_SEGMENTS,
                // the 0.12.8 rows (rc-0129): Glow while rising, the colour by level, the split cut and Show
                SettingsCodec.POWER_RISE_GLOW, SettingsCodec.POWER_RISE_STR, SettingsCodec.POWER_END_ACCEL, SettingsCodec.POWER_END_REGEN, SettingsCodec.POWER_COLOUR_MODE,
                SettingsCodec.POWER_FULL_COLOUR, SettingsCodec.POWER_FULL_REGEN, SettingsCodec.POWER_METER_CUT, SettingsCodec.POWER_SHOW);
        eq(power, keys(SettingsPages.POWER_LOOK));
        eq(set(SettingsCodec.POWER_FLOAT, SettingsCodec.POWER_SCREEN_ANALOG, SettingsCodec.POWER_ORIENT, SettingsCodec.POWER_LEN, SettingsCodec.POWER_THICK, SettingsCodec.POWER_METER_SIZE,
                SettingsCodec.POWER_MINI, SettingsCodec.POWER_STAND, SettingsCodec.POWER_STAND_ADJUST, SettingsCodec.POWER_STAND_GLOW, SettingsCodec.POWER_STAND_OUTLINE, SettingsCodec.POWER_VIS_SCREEN, SettingsCodec.POWER_SCREEN_LOOK, SettingsCodec.POWER_OP_SCREEN), keys(SettingsPages.POWER_SCREEN));
        eq(set(SettingsCodec.POWER_HUD, SettingsCodec.POWER_HUD_LOOK, SettingsCodec.POWER_HUD_ORIENT, SettingsCodec.POWER_HUD_LEN, SettingsCodec.POWER_HUD_THICK,
                SettingsCodec.POWER_METER_HUD_SIZE, SettingsCodec.POWER_EDGE, SettingsCodec.POWER_EDGE_THICK, SettingsCodec.POWER_EDGE_LEN, SettingsCodec.POWER_EDGE_STR,
                SettingsCodec.POWER_EDGE_REACH, SettingsCodec.POWER_VIS_HUD, SettingsCodec.POWER_OP_HUD), keys(SettingsPages.POWER_HUD));
        eq(set(SettingsCodec.OSM, SettingsCodec.CAR, SettingsCodec.HUD_SOURCE, SettingsCodec.LIMIT_STALE, SettingsCodec.SIGN_BADGE, SettingsCodec.GPS_FALLBACK, SettingsCodec.CAR_STALE),
                keys(SettingsPages.SOURCES));
        eq(set(SettingsCodec.HUD_ON, SettingsCodec.HUD_SIZE, SettingsCodec.SIGN_OP_HUD, SettingsCodec.HUD_SIGN_WHITE, SettingsCodec.SIGN_NOLIMIT_HUD, SettingsCodec.SIGN_FADE_NOT_HUD, SettingsCodec.SIGN_FADE_NOT_PCT_HUD,
                SettingsCodec.SIGN_FADE_NOT_S_HUD, SettingsCodec.SIGN_FADE_SAME_HUD, SettingsCodec.SIGN_FADE_SAME_PCT_HUD, SettingsCodec.SIGN_FADE_SAME_S_HUD), keys(SettingsPages.SPEED_HUD));
        eq(set(SettingsCodec.HUD_INSET_LEFT, SettingsCodec.HUD_INSET_TOP, SettingsCodec.HUD_INSET_RIGHT, SettingsCodec.HUD_INSET_BOTTOM, SettingsCodec.HUD_AREA_FULL), keys(SettingsPages.DISPLAY_HUD));
        eq(set(SettingsCodec.SHOW_AGE, SettingsCodec.SHOW_IN_P, SettingsCodec.OPACITY, SettingsCodec.RAIL_SIZE, SettingsCodec.RAIL_EXPANDED, SettingsCodec.SHOW_OVER_OWN, SettingsCodec.SNAP, SettingsCodec.TAB_LOOK),
                keys(SettingsPages.RAIL));
        // no key is in two sections (the sum of the sections is the union), and Theme is in none
        Set<String> all = new HashSet<>();
        int total = 0;
        for (int p = 0; p < SettingsPages.KEYS.length; p++) {
            total += keys(p).size();
            all.addAll(keys(p));
        }
        eq(total, all.size());
        check(!all.contains(SettingsCodec.THEME), "Theme is in no section");
        // the sign's place is in none: places are put back on Layout (SS3)
        for (String k : SettingsCodec.HUD_PLACE_KEYS) {
            check(!all.contains(k) || k.equals(SettingsCodec.HUD_SIZE), "the sign's place " + k + " is in no section");
        }
    }

    static void row8ResetAll() throws Exception {
        Set<String> reset = new HashSet<>(Arrays.asList(SettingsCodec.RESET_KEYS));
        for (int p = 0; p < SettingsPages.KEYS.length; p++) {
            // the sign's size is the one key of a section that Reset all leaves, as the HUD page's section always held it (a place and size, SS3)
            Set<String> section = keys(p);
            section.remove(SettingsCodec.HUD_SIZE);
            check(reset.containsAll(section), "Reset all puts back what page " + p + "'s section puts back");
        }
        check(reset.contains(SettingsCodec.THEME) && reset.contains(SettingsCodec.POWER_ORIENT_SHARED) && reset.contains(SettingsCodec.HUD_PREVIEW), "Reset all keeps Theme, the old shared direction and the preview switch");
        // the places survive it: the sign's, the rail's, the bars'
        for (String place : new String[] {SettingsCodec.HUD_X, SettingsCodec.HUD_Y, SettingsCodec.HUD_PLACE, SettingsCodec.HUD_PX_STANDARD_X, SettingsCodec.HUD_PX_DYNAMIC_Y,
            SettingsCodec.HUD_PX_NAVIGATION_X, SettingsCodec.SIDE, SettingsCodec.X, SettingsCodec.Y, SettingsCodec.HIDDEN, SettingsCodec.POWER_X, SettingsCodec.LOOK_OWN}) {
            check(!reset.contains(place), "Reset all leaves " + place);
        }
        check(flat(member("SettingsActivity", "private void about()")).contains("widgets.changing(\"Resetallsettings\",SettingsCodec.RESET_KEYS);prefs.resetSettings();"), "Reset all is as it was");
    }

    /** Applies a page's Reset to a stored map the way the screen does: the removed keys go, the written ones are written. */
    private static Map<String, Object> afterReset(Map<String, Object> stored, int page) {
        Map<String, Object> m = new HashMap<>(stored);
        for (String k : SectionKeys.removedOf(page)) {
            m.remove(k);
        }
        m.putAll(SectionKeys.defaultWrites(page));
        return m;
    }

    static void row9ResetDirection() throws Exception {
        // an older version stored one shared direction, vertical; the page's own key is vertical too
        Map<String, Object> stored = new HashMap<>();
        stored.put(SettingsCodec.POWER_ORIENT_SHARED, PowerBar.VERTICAL);
        stored.put(SettingsCodec.POWER_ORIENT, PowerBar.VERTICAL);
        stored.put(SettingsCodec.POWER_HUD_ORIENT, PowerBar.VERTICAL);
        PowerBar.Look screen = PowerBar.look(afterReset(stored, SettingsPages.POWER_SCREEN));
        eq(PowerBar.HORIZONTAL, screen.orient);
        eq(PowerBar.VERTICAL, screen.hudOrient);   // the other page is not touched
        PowerBar.Look hud = PowerBar.look(afterReset(stored, SettingsPages.POWER_HUD));
        eq(PowerBar.HORIZONTAL, hud.hudOrient);
        eq(PowerBar.VERTICAL, hud.orient);
        // a removed key would have fallen back on the shared vertical one: the trap
        Map<String, Object> removed = new HashMap<>(stored);
        removed.remove(SettingsCodec.POWER_ORIENT);
        eq(PowerBar.VERTICAL, PowerBar.look(removed).orient);
        // the written key is in the page's keys (the Undo snapshot covers it, so Undo puts back an absent key as absent), and is not removed
        for (int[] pk : new int[][] {{SettingsPages.POWER_SCREEN, 0}, {SettingsPages.POWER_HUD, 1}}) {
            String key = pk[1] == 0 ? SettingsCodec.POWER_ORIENT : SettingsCodec.POWER_HUD_ORIENT;
            check(keys(pk[0]).contains(key), "the page owns " + key);
            check(!Arrays.asList(SectionKeys.removedOf(pk[0])).contains(key), "its Reset does not remove " + key);
            eq(Arrays.asList(key), Arrays.asList(SectionKeys.writtenOf(pk[0])));
            eq(PowerBar.HORIZONTAL, SectionKeys.defaultWrites(pk[0]).get(key));
        }
        eq(0, SectionKeys.writtenOf(SettingsPages.POWER_LOOK).length);
        eq(0, SectionKeys.writtenOf(SettingsPages.SIGN).length);
        // Undo: the snapshot is taken before the Reset over every key of the page, a missing key as null, and puts back what was there
        Map<String, Object> before = new HashMap<>();
        before.put(SettingsCodec.POWER_ORIENT_SHARED, PowerBar.VERTICAL);
        Map<String, Object> snapshot = new HashMap<>();
        for (String k : SectionKeys.of(SettingsPages.POWER_SCREEN)) {
            snapshot.put(k, before.get(k));
        }
        Map<String, Object> after = afterReset(before, SettingsPages.POWER_SCREEN);
        for (Map.Entry<String, Object> e : snapshot.entrySet()) {
            if (e.getValue() == null) {
                after.remove(e.getKey());
            } else {
                after.put(e.getKey(), e.getValue());
            }
        }
        eq(before, after);
        String reset = member("SettingsActivity", "private void resetSection()");
        check(reset.contains("widgets.changing(\"Resetsection\",fields.length==0?keys:Looks.undoKeys(keys));prefs.resetKeys(SectionKeys.removedOf(page));prefs.writeHud(SectionKeys.defaultWrites(page));"),
                "the Reset snapshots every key of the page, removes the removable ones and writes the directions: " + reset);
        check(flat(code("SettingsActivity")).contains("StringkeysOfPage=") || reset.contains("String[]keys=SectionKeys.of(page);"), "the snapshot is of the page's own keys");
    }

    static void row10ResetHidden() throws Exception {
        for (int p = 0; p < SettingsPages.KEYS.length; p++) {
            eq(p != SettingsPages.ABOUT && p != SettingsPages.CHARGING && p != SettingsPages.MAPS, SectionKeys.resets(p));   // Layout resets its Car blockage switch (layout-boxes L4, merged in rc-0129)
        }
        check(member("SettingsActivity", "private void open(int index)").contains("resetSection.setVisibility(SectionKeys.resets(page)?View.VISIBLE:View.GONE);"), "the button is hidden where nothing resets");
    }

    static void row11MatchAndPreview() throws Exception {
        check(keys(SettingsPages.TURN).contains(SettingsCodec.HUD_MATCH_HEIGHT) && keys(SettingsPages.TURN).contains(SettingsCodec.HUD_MATCH_DISTANCE), "Match height and Match distance are in the Turn signals section");
        for (int p = 0; p < SettingsPages.KEYS.length; p++) {
            check(!keys(p).contains(SettingsCodec.HUD_PREVIEW), "the preview switch is in no section: page " + p);
        }
        check(Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.HUD_PREVIEW), "Reset all puts it back");
        check(!keys(SettingsPages.SPEED_HUD).containsAll(Arrays.asList(SettingsCodec.HUD_X, SettingsCodec.HUD_Y)) && !keys(SettingsPages.SPEED_HUD).contains(SettingsCodec.HUD_PLACE),
                "Speed limit > HUD's Reset does not reset the sign's place (SS3)");
    }

    /* ------------------------------------------------------------------ rows 13 to 17 */

    static void row13Menu() throws Exception {
        String nav = member("SettingsActivity", "private LinearLayout navColumn()");
        check(nav.contains("for(inti=0;i<SettingsPages.NAMES.length;i++)") && nav.contains("newNavIcon(this,i)") && nav.contains("button.setText(SettingsPages.NAMES[i]);"), "one item and one icon for each page, by its number");
        String icon = flat(code("NavIcon"));
        for (String page : new String[] {"SOURCES", "OVER", "SIGN", "EDGE", "CHIME", "RAIL", "LAYOUT", "SPEED_HUD", "DISPLAY_HUD", "TURN", "BLIND_SPOT", "CAMERAS"}) {
            check(icon.contains("page==SettingsPages." + page), "the icon of " + page);
        }
        check(icon.contains("PageFrame.isPower(page)"), "the icon of the Power bar pages");
        check(!icon.contains("SettingsPages.SPEED)") && !icon.contains("SettingsPages.COLOURS") && !icon.contains("SettingsPages.OVERLAY"), "no icon for a page that is gone");
        eq(9, SettingsPages.FEATURES.length);
        for (SettingsPages.Feature f : SettingsPages.FEATURES) {
            // Speed limit has eight pages with Cameras and Maps under Speed limit
            check(f.pages.length <= 8, f.name + " has at most 8 menu items");
        }
        // SKIPPED here (screen only): the menus and the top bar fit at 849 and 697 dp, font 1.0 and 1.3 (row 12)
    }

    static void row14UndoAcross() throws Exception {
        String clear = member("Widgets", "void clear()");
        check(!clear.contains("series") && !clear.contains("bar") && !clear.contains("hideBar"), "a page change forgets the page's rows, not the Undo series or its pill: " + clear);
        check(!member("SettingsActivity", "private void pick(int f)").contains("widgets.stop") && !member("SettingsActivity", "private void open(int index)").contains("widgets.stop("), "a tab or a page change stops no Undo");
        check(flat(code("SettingsActivity")).contains("frame.addView(widgets.undoBar(),Ui.pillParams(this));"), "the pill floats over the whole screen, whatever the page");
    }

    static void row15StopsOnChange() throws Exception {
        String open = member("SettingsActivity", "private void open(int index)");
        check(open.contains("player.stopPreview();visual.hide();"), "the chime test and the look previews stop first on a page change: " + open);
        check(open.indexOf("player.stopPreview();") < open.indexOf("if(page==SettingsPages.SOURCES)") && open.contains("turn.hide();") && open.contains("hud.hide();") && open.contains("layout.hide();"),
                "every page's preview stops before the next page is built");
        check(open.contains("shape(false);"), "the Power bar demo stops through the shape of the page (it is the pages' own)");
        check(member("SettingsActivity", "private void shape(boolean two)").contains("}else{powerPreview.stop();}"), "another page ends the power demo");
        check(code("VisualPage").contains("hudRun.sync(false, false, DriveService.running(), null);"), "Also on HUD ends with the page");
        String pick = member("SettingsActivity", "private void pick(int f)");
        check(pick.contains("open("), "a feature change opens a page, so it stops them too");
        check(member("SettingsActivity", "private void goTo(int target)").contains("open(target);"), "a deep link opens a page, so it stops them too");
    }

    static void row16Tabs() throws Exception {
        List<String> names = new ArrayList<>();
        for (SettingsPages.Feature f : SettingsPages.FEATURES) {
            names.add(f.name);
        }
        eq(Arrays.asList("Speed limit", "Power bar", "Turn signals", "Blind spot", "Gear tones", "Sprint", "Charging", "Display", "App"), names);
        check(!names.contains("Watches") && !names.contains("Car readings"), "Watches and Car readings are not tabs");
        String build = member("SettingsActivity", "private void build()");
        check(build.contains("for(intf=0;f<SettingsPages.FEATURES.length;f++)") && !build.contains("devMode"), "the tabs are built from the registry, with no developer branch");
        check(!code("SettingsActivity").contains("pickable") && !code("SettingsActivity").contains("featureList"), "no pop-up list is left");
    }

    static void row17Recreate() throws Exception {
        for (int p = 0; p < SettingsPages.KEYS.length; p++) {
            eq(p, Recreate.page(Recreate.settings(p, 40), SettingsPages.NAMES.length));
            eq(40, Recreate.scrollY(Recreate.settings(p, 40)));
            eq(SettingsPages.featureOf(p), SettingsPages.openFeature(Recreate.featureOf(Recreate.featureState(SettingsPages.featureOf(p)), SettingsPages.FEATURES.length), p));
        }
        String about = member("SettingsActivity", "private void about()");
        check(about.contains("widgets.choice(\"Appearance\",\"\",SettingsCodec.THEME,"), "Appearance is on About and stores the theme");
        check(!member("SettingsActivity", "private void rail()").contains("SettingsCodec.THEME"), "the Rail page holds no Theme");
        check(flat(code("SettingsActivity")).contains("out.putDoubleArray(STATE_FEATURE,Recreate.featureState(pendingPage>=0?SettingsPages.featureOf(pendingPage):feature));"), "the feature is saved for the recreate a theme change makes");
    }

    /* ------------------------------------------------------------------ SS4 */

    static void ss4Rules() throws Exception {
        // Edge: Where, Style, Strength and Colour only with the screen edge on
        for (boolean edge : new boolean[] {false, true}) {
            eq(edge, Applies.edgeRows(WarningLook.DEFAULT.toBuilder().edge(edge).build()));
        }
        // Sign: the two grow sliders by the size choice, the glow strength by the glow switch
        for (WarningLook.Size size : WarningLook.Size.values()) {
            WarningLook l = WarningLook.DEFAULT.toBuilder().size(size).build();
            eq(size == WarningLook.Size.SIGN || size == WarningLook.Size.BOTH, Applies.signGrows(l));
            eq(size == WarningLook.Size.NUMBER || size == WarningLook.Size.BOTH, Applies.numberGrows(l));
        }
        for (boolean glow : new boolean[] {false, true}) {
            eq(glow, Applies.glowStrength(WarningLook.DEFAULT.toBuilder().glow(glow).build()));
        }
        // Sources, Over-limit, Chime
        eq(true, Applies.switchToGps(true));
        eq(false, Applies.switchToGps(false));
        eq(true, Applies.overLimitRows(true));
        eq(false, Applies.overLimitRows(false));
        for (boolean chime : new boolean[] {false, true}) {
            eq(chime, Applies.chimeRows(chime));
            for (boolean rising : new boolean[] {false, true}) {
                eq(chime && rising, Applies.risingLevels(chime, rising));
            }
        }
        eq(true, Applies.hiddenTab(true));
        eq(false, Applies.hiddenTab(false));
        eq(true, Applies.quickItems(true));
        eq(false, Applies.quickItems(false));
        eq(true, Applies.brakeFull(true));
        eq(false, Applies.brakeFull(false));
        eq(false, Applies.regenLength(true));
        eq(true, Applies.regenLength(false));
    }

    static void ss4Turn() throws Exception {
        for (Applies.Turn row : Applies.Turn.values()) {
            for (int look = 0; look < Theme.SIGNAL_LOOK_NAMES.length; look++) {
                for (boolean height : new boolean[] {false, true}) {
                    check(!Applies.turnRow(row, false, look, height), "the switch is off: every row is hidden: " + row + " look " + look);
                }
            }
        }
        for (int look = 0; look < Theme.SIGNAL_LOOK_NAMES.length; look++) {
            check(Applies.turnRow(Applies.Turn.LOOK, true, look, true) && Applies.turnRow(Applies.Turn.COLOUR, true, look, true) && Applies.turnRow(Applies.Turn.MATCH_HEIGHT, true, look, true),
                    "the Look, the colour and Match height show with the switch on, look " + look);
            eq(SignalLook.arrowLook(look), Applies.turnRow(Applies.Turn.SHAPE, true, look, true));
            eq(SignalLook.arrowLook(look), Applies.turnRow(Applies.Turn.ARROW_W, true, look, true));
            eq(SignalLook.arrowLook(look), Applies.turnRow(Applies.Turn.ARROW_H, true, look, true));
            eq(SignalLook.arrowLook(look), Applies.turnRow(Applies.Turn.MATCH_DISTANCE, true, look, true));
            eq(look == SignalLook.SWEEP, Applies.turnRow(Applies.Turn.SWEEP_EDGE, true, look, true));
            eq(SignalLook.glows(look), Applies.turnRow(Applies.Turn.STRENGTH, true, look, true));
            eq(SignalLook.glows(look), Applies.turnRow(Applies.Turn.REACH, true, look, true));
            eq(SignalLook.hasBand(look), Applies.turnRow(Applies.Turn.BAND, true, look, true));
            eq(SignalLook.hasPlace(look), Applies.turnRow(Applies.Turn.LENGTH, true, look, true));
            eq(SignalLook.hasPlace(look), Applies.turnRow(Applies.Turn.RESET_POSITION, true, look, true));
        }
        // at least one look hides each of the look-dependent rows and at least one shows it, so none of them is always or never there
        for (Applies.Turn row : new Applies.Turn[] {Applies.Turn.SHAPE, Applies.Turn.SWEEP_EDGE, Applies.Turn.STRENGTH, Applies.Turn.BAND, Applies.Turn.LENGTH}) {
            boolean shown = false;
            boolean hidden = false;
            for (int look = 0; look < Theme.SIGNAL_LOOK_NAMES.length; look++) {
                boolean on = Applies.turnRow(row, true, look, true);
                shown |= on;
                hidden |= !on;
            }
            check(shown && hidden, row + " is shown by some looks and hidden by others");
        }
    }

    private static PowerBar.Look look(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return PowerBar.look(m);
    }

    static void ss4Power() throws Exception {
        // the two switches: screen rows by the centre-screen switch, HUD rows by the HUD switch
        PowerBar.Look off = look(SettingsCodec.POWER_FLOAT, false, SettingsCodec.POWER_HUD, false, SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_SWEEP);
        for (Applies.Power row : new Applies.Power[] {Applies.Power.SCREEN_ROWS, Applies.Power.HUD_ROWS, Applies.Power.HUD_METER, Applies.Power.SCREEN_METER, Applies.Power.SCREEN_LOOK, Applies.Power.METER_GROUP}) {
            check(!Applies.powerRow(row, off), row + " is hidden while both bars are off");
        }
        PowerBar.Look on = look(SettingsCodec.POWER_FLOAT, true, SettingsCodec.POWER_HUD, true, SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_SWEEP, SettingsCodec.POWER_SCREEN_ANALOG, true);
        check(Applies.powerRow(Applies.Power.SCREEN_ROWS, on) && Applies.powerRow(Applies.Power.HUD_ROWS, on) && Applies.powerRow(Applies.Power.HUD_METER, on) && Applies.powerRow(Applies.Power.SCREEN_METER, on)
                && Applies.powerRow(Applies.Power.SCREEN_LOOK, on) && Applies.powerRow(Applies.Power.METER_GROUP, on), "an analog HUD and screen with both bars on shows the meter rows");
        PowerBar.Look bar = look(SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_BAR);
        check(!Applies.powerRow(Applies.Power.HUD_METER, bar) && !Applies.powerRow(Applies.Power.SCREEN_METER, bar) && !Applies.powerRow(Applies.Power.METER_GROUP, bar) && Applies.powerRow(Applies.Power.SCREEN_LOOK, bar),
                "a bar on the HUD: no meter rows, and the screen's own Look row stays (D30)");
        // the HUD's edge looks: the band's rows on every edge look, Strength and Reach only on a glow look, nothing on a bar or a meter
        for (int hudLook = 0; hudLook < Theme.POWER_LOOK_NAMES.length; hudLook++) {
            PowerBar.Look l = look(SettingsCodec.POWER_HUD_LOOK, hudLook);
            boolean edge = Theme.POWER_LOOK_KINDS[hudLook] == PowerBar.KIND_EDGE;
            boolean glow = hudLook == PowerBar.LOOK_EDGE_BRIGHT || hudLook == PowerBar.LOOK_EDGE_SPLIT || hudLook == PowerBar.LOOK_EDGE_TWO;
            for (Applies.Edge row : Applies.Edge.values()) {
                boolean strength = row == Applies.Edge.STRENGTH || row == Applies.Edge.REACH;
                eq(edge && (!strength || glow), Applies.powerEdgeRow(row, l));
            }
        }
        // the pedal rows: Full regen at with the brake switch, the regen length without it; the segment rows with cells (a segmented bar, or the LED strip)
        PowerBar.Look brake = look(SettingsCodec.POWER_BRAKE, true);
        check(Applies.powerRow(Applies.Power.BRAKE_FULL, brake) && !Applies.powerRow(Applies.Power.REGEN_LEN, brake), "brake strength on: Full regen at shows, the regen length is hidden");
        PowerBar.Look noBrake = look(SettingsCodec.POWER_BRAKE, false);
        check(!Applies.powerRow(Applies.Power.BRAKE_FULL, noBrake) && Applies.powerRow(Applies.Power.REGEN_LEN, noBrake), "brake strength off: the other way round");
        check(Applies.powerRow(Applies.Power.SEGMENTS, look(SettingsCodec.POWER_STYLE, PowerBar.SEGMENTED)) && !Applies.powerRow(Applies.Power.SEGMENTS, look(SettingsCodec.POWER_STYLE, PowerBar.SOLID)),
                "the segment rows follow the Style");
        check(Applies.powerRow(Applies.Power.SEGMENTS, look(SettingsCodec.POWER_STYLE, PowerBar.SOLID, SettingsCodec.POWER_HUD_LOOK, PowerBar.LOOK_EDGE_LED)), "the LED strip has segments too");
    }

    static void ss4Wiring() throws Exception {
        String act = flat(code("SettingsActivity"));
        // Over-limit: every row below the switch; Chime: every row below the switch and the levels under Rising volume; Sources: Switch to GPS after
        for (String row : new String[] {"Visualwarning", "Marginmode", "Warnabovelimit+", "Clearafterdroppingby", "Minimumtimeover", "Snoozelength", "Warnwhenthelimitisthedefault50"}) {
            check(act.contains("whenOverLimit(widgets.") && act.contains("\"" + row + "\""), row);
        }
        eq(7, count(act, "whenOverLimit(widgets."));
        eq(5, count(act, "whenChime(widgets."));   // Sound, Repeat, Each chime, Plays on, Rising volume; the levels are under the Rising volume switch
        check(act.contains("join(widgets.dependent(widgets.sliderCard(\"Risingvolume\"") && act.contains("Applies.risingLevels(prefs.settings().chimeOn,prefs.settings().rising)"), "the rising volume levels under their switch");
        check(act.contains("widgets.dependent(widgets.stepper(\"SwitchtoGPSafter\"") && act.contains("Applies.switchToGps(prefs.settings().gpsFallback)"), "Switch to GPS after under its switch");
        check(act.contains("widgets.dependent(widgets.choice(\"Hiddentab\"") && act.contains("Applies.hiddenTab(options().hidden)"), "Hidden tab under Rail hidden");
        check(act.contains("join(widgets.dependent(widgets.cycleGrid(\"Items\"") && act.contains("Applies.quickItems(prefs.quickOn())"), "the quick items under the Quick button switch");
        // Power bar pages
        String hud = member("SettingsActivity", "private void powerHud()");
        for (String row : new String[] {"\"LookontheHUD\"", "\"DirectionontheHUD\"", "\"LengthontheHUD\"", "\"ThicknessontheHUD\"", "\"MetersizeontheHUD\"", "\"Edge\"", "\"Edgethickness\"", "\"Edgelength\"", "\"Edgeposition\"",
            "\"Glowstrength\"", "\"Glowreach\""}) {
            check(hud.contains("joinWhen(widgets.") && hud.contains(row), row);
        }
        check(hud.contains("Applies.Edge.AT") && hud.contains("Applies.Edge.REACH") && hud.contains("Applies.Edge.RESET") && hud.contains("Applies.Power.HUD_METER"), "the edge rows and the meter size ask Applies");
        String screen = member("SettingsActivity", "private void powerScreen()");
        check(screen.contains("Applies.Power.SCREEN_ROWS") && screen.contains("Applies.Power.SCREEN_METER") && screen.contains("Applies.Power.SCREEN_LOOK"), "the screen rows ask Applies");
        String look = member("SettingsActivity", "private void powerLook()");
        check(look.contains("Applies.Power.SEGMENTS") && look.contains("Applies.Power.BRAKE_FULL") && look.contains("Applies.Power.REGEN_LEN") && look.contains("Applies.Power.METER_GROUP"), "the look rows ask Applies");
        // Turn signals: every row through row(), which asks Applies.turnRow
        String turn = flat(code("TurnSignalsPage"));
        check(turn.contains("returnApplies.turnRow(which,prefs.hudSignals(),SignalLook.look(m),HudArrows.matchHeight(m));"), "the Turn signals rows ask Applies.turnRow");
        for (Applies.Turn row : Applies.Turn.values()) {
            check(turn.contains("Applies.Turn." + row.name() + ","), "the Turn signals page has the row " + row);
        }
        // Edge and Sign
        String visual = flat(code("VisualPage"));
        check(visual.contains("Applies.edgeRows(l)") && visual.contains("Applies.signGrows(l)") && visual.contains("Applies.numberGrows(l)") && visual.contains("Applies.glowStrength(l)"), "the look rows ask Applies");
        eq(5, count(visual, "edgeOn));")); // Where, Style, Strength, Colour, Police notice
    }

    static void ss4HiddenNotGreyed() throws Exception {
        String dep = flat(code("Dependents"));
        check(dep.contains("returnadd(row,rule,View.GONE);") && dep.contains("row.setVisibility(on?View.VISIBLE:hidden);") && dep.contains("rows.get(i).setVisibility(on?View.VISIBLE:off.get(i));"), "a dependent row is GONE");
        // only a row that keeps its place is INVISIBLE, and only the Gear tones gap asks for that (R80)
        check(dep.contains("returnadd(row,rule,View.INVISIBLE);") && dep.split("View.INVISIBLE", -1).length == 2, "one way to keep a row's place");
        eq(1, count(flat(code("SettingsActivity")), "widgets.dependentKept("));
        eq(3, count(flat(code("SettingsActivity")), "keptGear("));
        check(!dep.contains("setAlpha") && !dep.contains("setEnabled") && !dep.contains("DIM"), "never greyed or dimmed");
        // hiding writes nothing: the helper knows no store, and the rules are pure functions of what is read
        for (String store : new String[] {"AppPrefs", "SharedPreferences", "putNumber", "putBool", "putString", "resetKeys", "restore", "storeLooks", "writeHud", "remove("}) {
            check(!dep.contains(store), "the helper does not touch the store: " + store);
        }
        for (String page : new String[] {"TurnSignalsPage", "VisualPage"}) {
            String src = code(page);
            check(!src.contains("setAlpha(") && !src.contains("SIGNAL_DIM"), page + " dims no row (SS4)");
        }
        String act = code("SettingsActivity");
        check(!act.contains("dim.setAlpha") && !act.contains("RAIL_DIM_ALPHA"), "no row of Settings is dimmed in place of hidden");
        // the rules are given values and answer, they do not write
        String rules = flat(code("Applies"));
        check(!rules.contains("prefs") && !rules.contains("put") && !rules.contains("SettingsCodec"), "Applies reads what it is given and writes nothing");
        // a value is kept: a stored size choice that hides the slider leaves the slider's stored value as it was (the rule takes the look, never changes it)
        WarningLook look = WarningLook.DEFAULT.toBuilder().size(WarningLook.Size.NONE).signPct(110).numberPct(120).build();
        eq(false, Applies.signGrows(look));
        eq(110, look.signPct);
        eq(120, look.numberPct);
        WarningLook again = look.toBuilder().size(WarningLook.Size.BOTH).build();
        eq(true, Applies.signGrows(again));
        eq(110, again.signPct);
    }

    static void ss4Split() throws Exception {
        final int[] h = {100, 100, 100, 100, 100, 100};
        final List<Boolean> joins = Arrays.asList(false, false, true, false, false, true);
        PageFrame.HeightAt heights = new PageFrame.HeightAt() {
            @Override
            public int of(int row, int widthPx) {
                return h[row];
            }
        };
        boolean[] all = {true, true, true, true, true, true};
        int[] whole = PageFrame.placeShown(all, 2, 500, heights, joins, 10, 400);
        eq(Arrays.asList(0, 0, 0, 1, 1, 1), asList(whole));
        // the same rows with two hidden: the page now fits one column and is not cut; a hidden row is not a group of its own and has no height
        boolean[] some = {true, true, false, false, true, false};
        int[] cut = PageFrame.placeShown(some, 2, 500, heights, joins, 10, 400);
        eq(Arrays.asList(0, 0, 0, 0, 0, 0), asList(cut));
        // a hidden row goes with the shown row before it, so it shows under its parent
        int[] under = PageFrame.placeShown(new boolean[] {true, true, true, true, false, false}, 2, 500, heights, joins, 10, 250);
        eq(under[3], under[4]);
        eq(under[4], under[5]);
        // the rows that appear change the decision: the page that fitted one column needs two
        eq(false, asList(cut).contains(1));
        eq(true, asList(whole).contains(1));
        // wiring: the helper tells the page, the page decides again from the shown rows
        String dep = flat(code("Dependents"));
        check(dep.contains("if(any&&changed!=null){changed.run();}"), "the helper tells the page when rows appeared or went");
        check(flat(code("Widgets")).contains("dependents.sync();") && flat(code("Widgets")).contains("voidonShowHide(Runnabler){dependents.onChange(r);}"), "every refresh asks the rules, and the page's callback is the helper's");
        String build = member("SettingsActivity", "private void build()");
        check(build.contains("widgets.onShowHide(newRunnable(){@Overridepublicvoidrun(){resplit();}});"), "the screen decides its columns again when told");
        String resplit = member("SettingsActivity", "private void resplit()");
        check(resplit.contains("second.removeView(v);content.addView(v);") && resplit.contains("shape(false);split();") && !resplit.contains("settle()") && !resplit.contains("post("), "the second column goes back, the page is shaped again and the split is decided from the shown rows");
        String split = flat(code("SettingsActivity"));
        check(split.contains("shown[i]=content.getChildAt(i).getVisibility()!=View.GONE;") && split.contains("PageFrame.placeShown(shown,"), "the split reads which rows are shown");
    }

    private static List<Integer> asList(int[] a) {
        List<Integer> out = new ArrayList<>();
        for (int v : a) {
            out.add(v);
        }
        return out;
    }

    /* ------------------------------------------------------------------ D-A */

    static void nowLines() throws Exception {
        // Sources: where the speed comes from, why the car gave none, and, with the switch on, how old the limit is (U11)
        String[] drive = {"GPS", "gate", "7 s"};
        check(NowLines.sources(drive, true).contains("GPS") && NowLines.sources(drive, true).contains("car: gate") && NowLines.sources(drive, true).contains("7 s"), "the age shows with the switch on");
        check(!NowLines.sources(drive, false).contains("7 s") && NowLines.sources(drive, false).contains("car: gate"), "and not with it off, whatever the drive passes");
        check(NowLines.sources(new String[] {"Car", null, ""}, true).equals("Now: speed from Car"), "no reason, no age: only the word");
        eq("Now: no drive running", NowLines.sources(null, true));
        String act = flat(code("SettingsActivity"));
        check(act.contains("NowLines.sources(DriveService.sourceNow(),options().showAge)"), "the page passes the stored switch");
        check(member("SettingsActivity", "private void rail()").contains("SettingsCodec.SHOW_AGE") && member("SettingsActivity", "private void rail()").contains("\"Showhowoldavalueis\""), "the switch is on the Rail page");
        check(flat(code("DriveService")).contains("sourceNow=newString[]{state.speedLabel,state.carWhy,state.osmAge};") && flat(code("DriveService")).contains("returnrunning?sourceNow:null;"), "the drive hands its state over, and none while it does not run");
        // Over-limit, Chime, Sign
        eq("Now: warns above 74 km/h at a 70 limit", NowLines.over(true, false, 4, 70));
        eq("Now: warns above 77 km/h at a 70 limit", NowLines.over(true, true, 10, 70));
        eq("Now: no over-limit warning", NowLines.over(false, false, 4, 70));
        eq("Now: chime off", NowLines.chime(false, 0, false, 500, 80, true));
        check(NowLines.chime(true, 0, false, 500, 80, true).startsWith("Now: " + ChimeCatalogue.name(0) + ", once, 0.5 s, 80 %, navigation"), "the chime's line: " + NowLines.chime(true, 0, false, 500, 80, true));
        eq("Now: Red ring, pulse, larger sign, glow, border", NowLines.sign(WarningLook.DEFAULT.toBuilder().colour(WarningLook.Colour.RED).motion(WarningLook.Motion.PULSE).size(WarningLook.Size.SIGN)
                .glow(true).border(true).blink(false).build()));
        eq("On the HUD now: speed sign on · turn signals off · power bar on · Standard view", NowLines.hud(true, false, true, "Standard"));
    }

    static void folded() throws Exception {
        String visual = flat(code("VisualPage"));
        check(visual.contains("widgets.custom(\"Startfromalook\"") && visual.contains("widgets.custom(\"Savedlooks\",\"Uptofive\",saved)"), "the saved looks are on Sign (Colours was folded into it)");
        check(!SettingsPages.isLook(SettingsPages.SPEED_HUD) && SettingsPages.isLook(SettingsPages.SIGN) && SettingsPages.isLook(SettingsPages.EDGE), "two look pages");
        String sources = member("SettingsActivity", "private void sources()");
        check(sources.contains("group(\"Speed\")") && sources.contains("\"GPSfallback\"") && sources.contains("\"SwitchtoGPSafter\""), "the Speed group is on Sources");
        check(sources.contains("\"Map\"") && sources.contains("\"Car\"") && !sources.contains("\"OpenStreetMap\"") && !sources.contains("\"Carreading\""), "the sources are named Map and Car (S3)");
        check(!code("SettingsActivity").contains("\"Primary speed\"") && !code("SettingsActivity").contains("\"Warning point now\""), "the read-only rows went (their words are in the sub-texts and the Now line)");
        for (String switchLabel : new String[] {"\"Screenedge\"", "\"Glow\"", "\"Border\"", "\"Blink\""}) {
            check(visual.contains("flagRow(" + switchLabel), "a plain on or off is a switch: " + switchLabel);
        }
        check(flat(code("Widgets")).contains("LinearLayoutswitchOf("), "the helper for a look field's switch exists");
        check(member("SettingsActivity", "private void about()").contains("\"Appearance\""), "Theme is under App");
        check(member("SettingsActivity", "private void rail()").contains("\"Resetrailposition\""), "V3 the rail's reset button");
        check(member("SettingsActivity", "private void powerLook()").contains("group(\"Pedals\")") && member("SettingsActivity", "private void powerLook()").contains("group(\"Meter\")"), "Pedals and Meter groups (Q8)");
    }
}
