package com.zkerhub.link.app;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Plain-JVM tests for settings-tidy stage A (builder-04: the Gear tones rows G1-G9 and Sprint as a Settings tab S1-S8; refuter-03 rows Z1-Z12). What a window draws (fit at 849 and 697 dp,
 * day and night, the 8-tab header at every UI size, the recreate) is held by source pins here and is an EMULATOR row in the report. Expected values are written out, not read from the classes.
 */
public final class SettingsTidyTests {
    private static int passed;
    private static final List<String> failures = new ArrayList<>();
    private static Path probeDir;

    interface Body {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        runAll(java.nio.file.Paths.get(args[0]));
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("G1 G9: Gear tones order, joins and the rows' rules", SettingsTidyTests::gearOrder);
        run("G2 Z10: the tone grid is the chime's grid; a tap on the chosen tone plays it and writes nothing, adds no Undo entry", SettingsTidyTests::toneGrid);
        run("G4 Z9: each gear's rows are made for their own gear; the tabs are page state", SettingsTidyTests::gearTabs);
        run("G5 G6 G8: the gap and the volume are sliders of their own, the channel is an info row", SettingsTidyTests::gearRows);
        run("Z11 Z12: a tone never plays over the chime, and leaving the page stops a preview", SettingsTidyTests::gearPlayback);
        run("S1 Z5 Z7: Sprint is the fifth tab, the setup screen is gone, the card, the overlay and the intent open Settings at Sprint", SettingsTidyTests::sprintTab);
        run("S3 S4 S5: a unit's presets in two rows, every preset once; a tap stores the measure; a custom measure marks no chip", SettingsTidyTests::presets);
        run("S2 S6 S8 Z6: the Now line, the HUD rows follow their switch, Reset section puts back its five keys and nothing else", SettingsTidyTests::sprintRows);
        System.out.println("settings tidy A: " + passed + " passed, " + failures.size() + " failed");
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " settings tidy A cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   settings tidy A " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL settings tidy A " + name + ": " + t);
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

    private static SourcePins pins() {
        return new SourcePins(probeDir);
    }

    private static int at(String code, String part) {
        int i = code.indexOf(SourcePins.squash(part));
        check(i >= 0, "not in the source: " + part);
        return i;
    }

    private static String gearPage() throws Exception {
        return pins().body("SettingsActivity", "private void gearTones()", 1);
    }

    private static void gearOrder() throws Exception {
        String page = gearPage();
        // R80: the lead, then the side column (Volume, Settle time, Channel, note), then what plays in the wide one
        int[] order = {at(page, "lead(nowLine("), at(page, "lead(widgets.toggle(\"Gear tones\""), at(page, "add(whenGear(widgets.slider(\"Volume\""),
            at(page, "add(whenGear(widgets.slider(\"Settle time\""), at(page, "add(whenGear(channelLine()"), at(page, "add(whenGear(widgets.note(\"The over-limit chime always wins"),
            at(page, "rightFrom = joins.size();"), at(page, "add(whenGear(widgets.choice(\"Tone for\""), at(page, "add(whenGear(gearPlayOn(), Applies.Gear.ALL_PLAY"),
            at(page, "add(whenGear(new PairRow(this, widgets.choice(\"Play\""), at(page, "keptGear(gapRow(SettingsCodec.GEAR_GAP_ALL, true, 0), Applies.Gear.ALL_GAP"),
            at(page, "join(whenGear(toneGrid(\"Tone\", SettingsCodec.GEAR_TONE_ALL, -1), Applies.Gear.ALL_TONE"), at(page, "add(whenGear(gearCard(), Applies.Gear.EACH_PICK")};
        for (int i = 1; i < order.length; i++) {
            check(order[i] > order[i - 1], "row " + i + " is after row " + (i - 1));
        }
        // the rules: Volume, Channel, Settle and the note follow the switch only, in both modes (G6); the all-gears rows hide in each-gear mode
        for (Applies.Gear row : new Applies.Gear[] {Applies.Gear.VOLUME, Applies.Gear.MODE}) {
            check(Applies.gearRow(row, true, true, false, false) && Applies.gearRow(row, true, false, false, false), row + " shows in both modes");
        }
        check(Applies.gearRow(Applies.Gear.ALL_PLAY, true, false, true, false) && !Applies.gearRow(Applies.Gear.ALL_PLAY, true, true, true, false), "Plays in is for all gears");
        check(Applies.gearRow(Applies.Gear.ALL_GAP, true, false, true, true) && !Applies.gearRow(Applies.Gear.ALL_GAP, true, false, true, false), "the gap needs Repeat");
        check(!Applies.gearRow(Applies.Gear.EACH_TONE, true, true, false, false), "a gear that is Off has no tone grid");
        check(!Applies.gearRow(Applies.Gear.EACH_GAP, true, true, true, false), "and a gear that plays once has no gap");
        // one volume row in the page, not three cards named "Each tone" (Z8: nothing writes the default when a row hides)
        check(SourcePins.count(pins().flat("SettingsActivity"), "GEAR_VOLUME") == 1, "one volume slider");
    }

    private static void toneGrid() throws Exception {
        String widgets = pins().flat("Widgets");
        String grid = widgets.substring(widgets.indexOf("LinearLayoutchoiceTone("), widgets.indexOf("LinearLayoutchoiceAfter("));
        check(grid.contains("}},newAllow(){@Overridepublicbooleanof(longv){if(v==current.get()){after.run();returnfalse;}returntrue;}},true);"), "the chosen tone again: plays, refused before anything else; the grid is the chime's");
        // Z10: the chooser asks the Allow before changing(), so a refused tap adds no Undo entry and no Saved pill
        check(widgets.contains("if(allow!=null&&!allow.of(v)){return;}changing(label,keys);apply.to(v);refreshAll();"), "the Allow comes before changing");
        check(grid.contains("prefs.putNumber(key,v);after.run();"), "a new tone is stored, then played");
        String page = pins().body("SettingsActivity", "private LinearLayout toneGrid(", 1);
        check(page.contains("widgets.choiceTone(label,\"Taptochooseandhearit\",key,GearToneCatalogue.chipIds(),GearToneCatalogue.chipNames(),"), "the twenty tones, the key it was made for");
        check(page.contains("player.previewGearAgain(g<0?t.toneAll:t.tone[g],t.volume);"), "played from the start at the stored volume");
        eq(20, GearToneCatalogue.chipIds().length);
        eq(20, GearToneCatalogue.chipNames().length);
        check(!Files.exists(probeDir.resolve("src/com/zkerhub/link/app/GearToneSheet.java")), "the tone sheet is gone");
    }

    private static void gearTabs() throws Exception {
        String card = pins().body("SettingsActivity", "private LinearLayout gearCard()", 1);
        // Z9: the key of each tone grid is fixed in the loop by its own gear; the open gear only decides which one shows
        check(card.contains("toneGrid(\"Tone\",SettingsCodec.GEAR_TONE[g],g),Applies.Gear.EACH_TONE,g)"), "tone grid of gear g is for GEAR_TONE[g]");
        check(card.contains("gapRow(SettingsCodec.GEAR_GAP[g],false,g),Applies.Gear.EACH_GAP,g)"), "and so is its gap");
        check(card.contains("newString[]{SettingsCodec.GEAR_PLAY[which],SettingsCodec.GEAR_REPEAT[which]}"), "and its play mode");
        check(!pins().flat("SettingsActivity").contains("GEAR_TONE[gearOpen]") && !pins().flat("SettingsActivity").contains("tone[gearOpen]"), "no key is taken from the open gear");
        // the tabs only change page state and refresh: no write, no Undo entry (G-8)
        check(card.contains("publicvoidto(intgear){gearOpen=gear;widgets.refreshAll();}"), "a tab tap sets the page state and refreshes");
        String tabs = pins().flat("GearTabs");
        check(!tabs.contains("prefs") && !tabs.contains("changing") && tabs.contains("Ui.tab(context,\"\",newRunnable(){"), "the tabs store nothing");
        check(card.contains("GearTones.LETTERS[g]+\"·\"+now"), "a tab reads \"R · Beep pair ↻\" or \"N · off\"");
        // the tabs are folder tabs and live outside SettingsActivity, whose own tabs are feature tabs (U22)
        check(!pins().flat("SettingsActivity").contains("Ui.tab("), "the top bar's tabs stay feature tabs");
        String keys = Arrays.asList(SettingsCodec.GEAR_KEYS).toString();
        check(keys.contains(SettingsCodec.GEAR_ON) && !keys.contains("gearOpen"), "the open tab is not a stored key");
    }

    private static void gearRows() throws Exception {
        String page = pins().flat("SettingsActivity");
        check(page.contains("widgets.slider(\"Gapbetweenrepeats\",\"\",key,Theme.CHIME_GAP_MIN,Theme.CHIME_GAP_MAX,Theme.CHIME_GAP_STEP,"), "the gap is a slider of its own");
        check(page.contains("widgets.slider(\"Volume\",\"\",SettingsCodec.GEAR_VOLUME,Theme.VOLUME_MIN,Theme.VOLUME_MAX,Theme.VOLUME_STEP,"), "the volume is a slider of its own");
        check(!page.contains("\"Eachtone\"") && !page.contains("whenNoGap") && !page.contains("gapSpec(") && !page.contains("gearVolumeSpec("), "no card of Each tone");
        check(page.contains("returnwidgets.custom(\"Channel\",\"SetonSpeedlimit›Chime\",row);"), "the channel row names where it is set");
        check(page.contains("value.setText(prefs.settings().chimeChannel==Settings.CHANNEL_NAVIGATION?\"Navigation\":\"Warning\");") && page.contains("Ui.button(this,\"OpenChime›\",false,"), "its value follows the channel and the button is not filled");
        check(page.contains("\"Playsin\"") && !page.contains("\"Playon\""), "Plays in");
        eq(200L, Theme.CHIME_GAP_MIN);
        eq(1000L, GearTones.defaults().gapAllMs);
        eq(40, GearTones.defaults().volume);
    }

    private static void gearPlayback() throws Exception {
        // Z11: the grid only asks the player's gear preview, which the player refuses over a warning chime (T18 holds that row); the page never stops a chime
        String grid = pins().body("SettingsActivity", "private LinearLayout toneGrid(", 1);
        check(!grid.contains("stop") && !grid.contains("cancel") && grid.contains("player.previewGearAgain("), "the tap only asks to preview");
        // Z12: every page change and a pause stop a preview (the sheet's own stop went with the sheet)
        check(pins().body("SettingsActivity", "private void open(int index)", 1).contains("player.stopPreview();"), "a page change stops it");
        check(pins().body("SettingsActivity", "protected void onPause()", 1).contains("player.stopPreview();"), "and a pause");
        check(!pins().flat("SettingsActivity").contains("closeToneSheet"), "no sheet to close");
    }

    private static void sprintTab() throws Exception {
        String[] names = new String[SettingsPages.FEATURES.length];
        for (int f = 0; f < names.length; f++) {
            names[f] = SettingsPages.FEATURES[f].name;
        }
        eq(Arrays.asList("Speed limit", "Power bar", "Turn signals", "Blind spot", "Gear tones", "Sprint", "Charging", "Display", "App"), Arrays.asList(names));
        eq(5, SettingsPages.FEATURE_SPRINT);
        eq(6, SettingsPages.FEATURE_CHARGE);
        eq(7, SettingsPages.FEATURE_DISPLAY);
        eq(8, SettingsPages.FEATURE_APP);
        eq(SettingsPages.FEATURE_SPRINT, SettingsPages.featureOf(SettingsPages.SPRINT));
        check(SettingsPages.hasMenu(SettingsPages.FEATURE_SPRINT), "every feature tab keeps the side menu");
        eq("Sprint/Sprint", SettingsPages.KEYS[SettingsPages.SPRINT]);
        eq(SettingsPages.SPRINT, SettingsPages.pageOf("Sprint/Sprint"));
        eq(SettingsPages.NAMES.length, SettingsPages.KEYS.length);
        check(SectionKeys.resets(SettingsPages.SPRINT), "the Reset section button shows on the Sprint tab");
        // Z5: the setup screen is gone and every way in names the Settings tab
        check(!Files.exists(probeDir.resolve("src/com/zkerhub/link/app/SprintSetupActivity.java")), "SprintSetupActivity is gone");
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), java.nio.charset.StandardCharsets.UTF_8);
        check(!manifest.contains("SprintSetupActivity"), "and not in the manifest");
        check(pins().flat("SprintWindow").contains("context.startActivity(SettingsLink.to(context,SettingsPages.SPRINT));"), "the overlay's Set up opens Settings at Sprint (P4)");
        check(pins().flat("SettingsLink").contains(".addFlags(Theme.INTENT_NEW_TASK|Theme.INTENT_SINGLE_TOP)"), "with the same two flags as before");
        check(pins().body("SpeedLimitActivity", "private Runnable settingsOf(SettingsPages.Card c)", 1).contains("c.id==SettingsPages.CARD_SPRINT){returnopenPage(SettingsPages.SPRINT);}"), "the hub card's icon");
        check(pins().flat("SettingsActivity").contains("}elseif(page==SettingsPages.SPRINT){sprint();}"), "the page is built");
        // Z7: the tab count is the registry's; nothing counts seven
        check(pins().flat("SettingsActivity").contains("for(intf=0;f<SettingsPages.FEATURES.length;f++)"), "the top bar's tabs come from the registry");
        for (Path p : sourceFiles()) {
            String code = pins().flat(p.getFileName().toString().replace(".java", ""));
            check(!code.contains("SprintSetupActivity"), p.getFileName() + " still names the setup screen");
        }
    }

    private static List<Path> sourceFiles() throws Exception {
        List<Path> out = new ArrayList<>();
        try (java.util.stream.Stream<Path> s = Files.list(probeDir.resolve("src/com/zkerhub/link/app"))) {
            for (Path p : (Iterable<Path>) s.filter(x -> x.toString().endsWith(".java"))::iterator) {
                out.add(p);
            }
        }
        return out;
    }

    private static void presets() {
        eq(8, SprintMeasure.kind(SprintMeasure.KMH, false).size());
        eq(4, SprintMeasure.kind(SprintMeasure.KMH, true).size());
        eq(3, SprintMeasure.kind(SprintMeasure.MPH, false).size());
        eq(4, SprintMeasure.kind(SprintMeasure.MPH, true).size());
        List<String> labels = new ArrayList<>();
        for (int unit = SprintMeasure.KMH; unit <= SprintMeasure.MPH; unit++) {
            for (SprintMeasure m : SprintMeasure.kind(unit, false)) {
                labels.add(m.label());
                check(m.start == 0 && m.unit == unit, m.label() + " is standing in its unit");
            }
            for (SprintMeasure m : SprintMeasure.kind(unit, true)) {
                labels.add(m.label());
                check(m.start > 0 && m.unit == unit, m.label() + " is rolling in its unit");
            }
        }
        eq(19, labels.size());
        eq(19, new HashSet<>(labels).size());
        Set<String> all = new HashSet<>();
        for (SprintMeasure m : SprintMeasure.presets()) {
            all.add(m.label());
        }
        eq(all, new HashSet<>(labels));
        eq("0-50 km/h", SprintMeasure.kind(SprintMeasure.KMH, false).get(0).label());
        eq("60-100 km/h", SprintMeasure.kind(SprintMeasure.KMH, true).get(0).label());
        eq("0-30 mph", SprintMeasure.kind(SprintMeasure.MPH, false).get(0).label());
        eq("5-60 mph", SprintMeasure.kind(SprintMeasure.MPH, true).get(0).label());
        // S3: a tap stores the measure, and the stored measure is read back; a custom one is no preset (S-5: no chip filled)
        WizardTests.Store store = new WizardTests.Store();
        AppPrefs prefs = new AppPrefs(store);
        prefs.setSprintMeasure(SprintMeasure.kind(SprintMeasure.MPH, false).get(1));
        eq("0-60 mph", prefs.sprintMeasure().label());
        eq(SprintMeasure.MPH, prefs.sprintMeasure().unit);
        store.data.put(AppPrefs.SPRINT_START, 0);
        store.data.put(AppPrefs.SPRINT_END, 5);
        store.data.put(AppPrefs.SPRINT_UNIT, SprintMeasure.KMH);
        SprintMeasure custom = prefs.sprintMeasure();
        eq("0-5 km/h", custom.label());
        check(!SprintMeasure.isPreset(custom.start, custom.end, custom.unit), "no chip is filled for it");
        eq("Now: 0-5 km/h · HUD on, Medium", NowLines.sprint(custom.label(), true, 200));
    }

    private static void sprintRows() throws Exception {
        eq("Now: 0-100 km/h · HUD on, Medium", NowLines.sprint("0-100 km/h", true, 200));
        eq("Now: 0-100 km/h · HUD off", NowLines.sprint("0-100 km/h", false, 200));
        eq("Now: 0-100 km/h · HUD on, Small", NowLines.sprint("0-100 km/h", true, 160));
        eq("Now: 0-100 km/h · HUD on, 230 px", NowLines.sprint("0-100 km/h", true, 230));
        String page = pins().body("SettingsActivity", "private void sprint()", 1);
        int hudSwitch = at(page, "add(widgets.switchOf(Theme.SPRINT_HUD_SWITCH_LABEL");
        int size = at(page, "join(whenHud(widgets.pick(\"HUD size\"");
        int note = at(page, "join(whenHud(widgets.note(Theme.SPRINT_HUD_NO_HUD_NOTE), true));");
        int arm = at(page, "add(armCard());");
        check(hudSwitch < size && size < note && note < arm, "switch, then its two dependants, then the Arm card last");
        check(!page.contains("Ui.text(this,Theme.SPRINT_HUD_SWITCH_LABEL"), "the label is not shown twice (S6)");
        String card = pins().body("SettingsActivity", "private LinearLayout armCard()", 1);
        int warn = at(card, "card.addView(warning,");
        int buttons = at(card, "actions.addView(Ui.button(this,\"Arm\",true,");
        int notice = at(card, "Ui.button(this,Theme.SPRINT_NOTICE_BUTTON,false,");
        int dev = at(card, "if(prefs.devMode()){actions.addView(Ui.button(this,\"Simulatedrun\"");
        int line = at(card, "sprintLine=Ui.text(this,sprintNote,false,true);");
        check(warn < buttons && buttons < notice && notice < dev && dev < line, "warning, Arm, Safety notice, Simulated run, then the answer");
        check(card.contains("warning.setTextColor(Theme.warnInk);"), "the warning line is in the caution colour");
        check(!card.contains("dependent") && !card.contains("whenHud"), "and is never hidden");
        // S8, Z6: Reset section removes the five keys and keeps the acceptance and the places
        WizardTests.Store store = new WizardTests.Store();
        AppPrefs prefs = new AppPrefs(store);
        prefs.setSprintMeasure(SprintMeasure.kind(SprintMeasure.MPH, true).get(0));
        prefs.setSprintHudOn(false);
        prefs.setSprintHudWidth(260);
        prefs.acceptSprintNotice();
        store.data.put(SettingsCodec.SPRINT_HUD_KEYS[0][0], 12);
        store.data.put(SettingsCodec.SPRINT_HUD_KEYS[2][1], 34);
        prefs.resetKeys(SectionKeys.removedOf(SettingsPages.SPRINT));
        eq("0-100 km/h", prefs.sprintMeasure().label());
        check(prefs.sprintHudOn(), "the switch is back on");
        eq(Theme.SPRINT_HUD_W_DEFAULT, prefs.sprintHudWidth());
        eq(Theme.SPRINT_NOTICE_VERSION, store.data.get(SettingsCodec.SPRINT_NOTICE));
        eq(12, store.data.get(SettingsCodec.SPRINT_HUD_KEYS[0][0]));
        eq(34, store.data.get(SettingsCodec.SPRINT_HUD_KEYS[2][1]));
        eq(0, SectionKeys.writtenOf(SettingsPages.SPRINT).length);
    }
}
