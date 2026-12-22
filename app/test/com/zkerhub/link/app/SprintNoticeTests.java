package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain-JVM tests for the Sprint safety notice (sprint-timer builder-40: SP43, SP44, SP45, refuter-39 rows Q1-Q21). The gate's rule runs for real; what only Android draws (the page, the
 * notice, the back key, the day or night change) is held by source pins and listed in the report as EMULATOR rows (Q2, Q9-Q11, Q13-Q18 on the device). Nothing here ran on the car.
 */
public final class SprintNoticeTests {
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
        run("Q1 Q3: Arm checks the notice before it calls armNow, in SprintArm, and armNow has no other caller", SprintNoticeTests::q1);
        run("Q2: both Arm buttons go through SprintArm and each passes the runnable that opens the notice", SprintNoticeTests::q2);
        run("Q4 Q5: a simulated run needs no notice; the real Arm does; Again and re-arm do not pass through the gate", SprintNoticeTests::q4);
        run("Q6: only the version now is accepted: older, newer, none and a wrong type ask again", SprintNoticeTests::q6);
        run("Q7: Reset all removes the acceptance once", SprintNoticeTests::q7);
        run("Q8: the acceptance key is in the reset list and the declaration only, never a codec map", SprintNoticeTests::q8);
        run("Q9 Q12 Q21: the one write is the accept button, before the Arm it runs; Cancel, Close and the lifecycle never write", SprintNoticeTests::q9);
        run("Q10 Q11 Q13: Back is Cancel, the page is built with the notice flag, and the home keeps it through a recreate", SprintNoticeTests::q10);
        run("Q15 Q18: the body scrolls with the buttons under it; reading again has Close alone; About and the page button store nothing", SprintNoticeTests::q15);
        run("Q16 Q17: the warning line is on the page in the caution colour, above the actions row", SprintNoticeTests::q16);
        run("Q19: every word and the version are in Theme and are the approved text", SprintNoticeTests::q19);
        run("Z1 Z2 SP49: Settings > Sprint arms only through the gate, the gate passes developer mode, Simulated run is developer mode only", SprintNoticeTests::z1);
        run("Z3 Z4: the open notice survives a recreate; it never draws over What's new and does what What's new does to the page", SprintNoticeTests::z3);
        run("Z6 Z8: the Sprint section keeps the notice acceptance and the meter's places; hidden rows store nothing", SprintNoticeTests::z6);
        run("Q20: seven permissions, no web link, no WebView, no network in the new classes", SprintNoticeTests::q20);
        System.out.println("sprint notice: " + passed + " passed, " + failures.size() + " failed");
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " sprint notice cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   sprint notice " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL sprint notice " + name + ": " + t);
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

    private static Map<String, Object> stored(Object version) {
        Map<String, Object> m = new HashMap<>();
        if (version != null) {
            m.put(SettingsCodec.SPRINT_NOTICE, version);
        }
        return m;
    }

    private static List<Path> sources() throws Exception {
        List<Path> all = new ArrayList<>();
        try (java.util.stream.Stream<Path> s = Files.list(probeDir.resolve("src/com/zkerhub/link/app"))) {
            s.filter(p -> p.toString().endsWith(".java")).forEach(all::add);
        }
        return all;
    }

    /** How many times {@code part} (white space aside) is in the code of the classes other than those named. */
    private static int count(String part, String... except) throws Exception {
        int n = 0;
        List<String> skip = Arrays.asList(except);
        for (Path p : sources()) {
            String cls = p.getFileName().toString().replace(".java", "");
            if (!skip.contains(cls)) {
                n += SourcePins.count(pins().flat(cls), SourcePins.squash(part));
            }
        }
        return n;
    }

    private static void q1() throws Exception {
        String arm = pins().flat("SprintArm");
        int gate = arm.indexOf("{if(prefs.sprintNoticeNeeded(simulated)){askNotice.run();return\"\";}returnSprintOverlay.armNow(");
        check(gate > 0 && arm.indexOf("staticStringarm(finalActivityscreen,AppPrefsprefs,booleansimulated,RunnableaskNotice)") > 0, "the gate is the first statement and armNow comes after it: " + arm);
        eq(0, count("SprintOverlay.armNow(", "SprintArm", "SprintOverlay"));
        eq(0, count("sprintNoticeNeeded(", "SprintArm", "AppPrefs"));
    }

    private static void q2() throws Exception {
        for (String cls : new String[] {"SettingsActivity", "SpeedLimitActivity"}) {
            String code = pins().flat(cls);
            check(code.contains("SprintArm.arm(this,prefs,simulated,newRunnable(){"), cls + " passes the notice runnable");
        }
        eq(2, count("SprintArm.arm(", "SprintArm"));
    }

    private static void q4() throws Exception {
        check(!SprintNotice.needed(stored(null), true, true), "simulated with nothing stored");
        check(SprintNotice.needed(stored(null), false, true), "real with nothing stored");
        check(SprintNotice.needed(stored(null), true, false), "a stale Simulated button with developer mode off is a real Arm and asks (SP48)");
        check(SprintNotice.needed(stored(null), false, false), "real, developer mode off");
        check(!SprintNotice.needed(stored(Theme.SPRINT_NOTICE_VERSION), false, true), "accepted");
        // again() and rearm go through SprintOverlay.arm / SprintRun.rearm, not the gate (SP45 O1)
        eq(0, count("sprintNoticeNeeded(", "SprintArm", "AppPrefs"));
        check(!pins().flat("SprintSession").contains("SprintNotice") && !pins().flat("SprintOverlay").contains("SprintNotice"), "no gate in the session or the overlay");
    }

    private static void q6() {
        int v = Theme.SPRINT_NOTICE_VERSION;
        check(!SprintNotice.needed(stored(v), false, true), "same version");
        check(SprintNotice.needed(stored(v - 1), false, true), "older");
        check(SprintNotice.needed(stored(v + 1), false, true), "newer");
        check(SprintNotice.needed(stored(0), false, true), "zero");
        check(SprintNotice.needed(stored(Boolean.TRUE), false, true), "a boolean is not a version");
        check(v >= 1, "the version starts at 1");
    }

    private static void q7() {
        List<String> reset = Arrays.asList(SettingsCodec.RESET_KEYS);
        eq(1, java.util.Collections.frequency(reset, SettingsCodec.SPRINT_NOTICE));
        Map<String, Object> store = stored(Theme.SPRINT_NOTICE_VERSION);
        for (String key : SettingsCodec.RESET_KEYS) {
            store.remove(key);
        }
        check(SprintNotice.needed(store, false, true), "after Reset all the notice is asked again");
    }

    private static void q8() throws Exception {
        String codec = pins().flat("SettingsCodec");
        eq(2, SourcePins.count(codec, "SPRINT_NOTICE"));
        check(codec.contains("staticfinalStringSPRINT_NOTICE=\"sprint_notice_v\";"), "declared once");
        check(codec.contains("RESET_KEYS={SPRINT_NOTICE,"), "in the reset list");
        eq(0, count("SettingsCodec.SPRINT_NOTICE", "AppPrefs", "SprintNotice"));
    }

    private static void q9() throws Exception {
        // the accept is the only write: AppPrefs defines it, and each screen's accept runnable calls it once
        eq(2, count("prefs.acceptSprintNotice();", "AppPrefs"));
        String setup = pins().flat("SettingsActivity");
        String home = pins().flat("SpeedLimitActivity");
        check(setup.contains("@Overridepublicvoidrun(){prefs.acceptSprintNotice();closeNotice();arm(false);}"), "settings: write, close, then Arm whatever it answers");
        check(home.contains("@Overridepublicvoidrun(){prefs.acceptSprintNotice();closeNotice();armSprint(false);}"), "home: write, close, then Arm");
        check(setup.contains("privatevoidcloseNotice(){noticeShown=false;build();restoreScroll(noticeScroll);}"), "settings Cancel only closes");
        check(home.contains("privatevoidcloseNotice(){noticeOpen=false;setContentView(scroll);refresh();}"), "home Cancel only closes");
        eq(0, count("acceptSprintNotice(", "AppPrefs", "SettingsActivity", "SpeedLimitActivity"));
        String view = pins().flat("SprintNoticeView");
        check(!view.contains("AppPrefs") && !view.contains("prefs") && !view.contains("SharedPreferences"), "the view stores nothing");
        // the accept button is the first and the Cancel button runs close, never accept
        check(view.contains("bar.addView(Ui.button(c,Theme.SPRINT_NOTICE_ACCEPT,true,accept));bar.addView(Ui.button(c,Theme.SPRINT_NOTICE_CANCEL,false,close));"), "accept runs accept, Cancel runs close");
        check(pins().body("AppPrefs", "void acceptSprintNotice(", 1).contains("writes.put(SettingsCodec.SPRINT_NOTICE,Theme.SPRINT_NOTICE_VERSION);"), "it writes the version now");
    }

    private static void q10() throws Exception {
        String setup = pins().flat("SettingsActivity");
        String home = pins().flat("SpeedLimitActivity");
        check(setup.contains("elseif(noticeShown){closeNotice();}else{super.onBackPressed();}}"), "settings Back is Cancel");
        check(home.contains("publicvoidonBackPressed(){if(noticeOpen){closeNotice();}"), "home Back is Cancel");
        // Settings is made again by a day or night change (S89a): the notice and its asking flag go through the saved state and nothing is stored on the way back (Z3)
        check(setup.contains("out.putDoubleArray(STATE_NOTICE,newdouble[]{noticeShown?1:0,noticeAsk?1:0});"), "settings saves the notice and the ask flag");
        check(setup.contains("if(!wizardOn&&notice!=null&&notice.length==2&&notice[0]>0&&page==SettingsPages.SPRINT){noticeScroll=Recreate.scrollY(kept);showNotice(notice[1]>0);}"), "and shows the notice again after a recreate");
        check(!pins().body("SettingsActivity", "private void showNotice(boolean ask)", 1).contains("prefs."), "showing it stores nothing");
        check(setup.contains("returnSprintNoticeView.build(this,noticeAsk,newRunnable(){"), "the view is made again from the flags");
        check(home.contains("setContentView(noticeOpen?noticeView():scroll);"), "home page build keeps the notice");
        check(home.contains("out.putBoolean(NOTICE_OPEN,noticeOpen);") && home.contains("noticeOpen=saved!=null&&saved.getBoolean(NOTICE_OPEN);"), "the home keeps it through a recreate");
        check(home.contains("Anim.crossfade(this,newRunnable(){@Overridepublicvoidrun(){applyTheme();buildPage();}"), "a rebuild goes through buildPage, which keeps the notice");
    }

    private static void q15() throws Exception {
        String view = pins().flat("SprintNoticeView");
        check(view.contains("root.addView(scroll,Ui.bodyAt(c));ChoiceRowbar=newChoiceRow(c);"), "the body takes the room left below the header gap and the buttons are under it");
        check(view.contains("if(ask){bar.addView(") && view.contains("}else{bar.addView(Ui.button(c,Theme.SPRINT_NOTICE_CLOSE,true,close));}"), "reading again: Close alone");
        check(view.contains("if(ask){body.addView(Ui.text(c,Theme.SPRINT_NOTICE_CONFIRM,"), "the confirm line only when asking");
        String about = pins().flat("SettingsActivity");
        check(about.contains("showWhatsNew();setContentView(SprintNoticeView.build(this,false,null,newRunnable(){"), "About reads it again: not asking, no accept");
        check(about.contains("add(Ui.button(this,Theme.SPRINT_NOTICE_ABOUT_ROW,false,"), "the About row");
        String setup = pins().flat("SettingsActivity");
        check(setup.contains("Ui.button(this,Theme.SPRINT_NOTICE_BUTTON,false,newRunnable(){@Overridepublicvoidrun(){showNotice(false);}}));"), "the page button reads it again");
    }

    private static void q16() throws Exception {
        String setup = pins().flat("SettingsActivity");
        int line = setup.indexOf("Ui.text(this,Theme.SPRINT_WARNING_LINE,false,false);warning.setTextColor(Theme.warnInk);card.addView(warning,");
        int arm = setup.indexOf("actions.addView(Ui.button(this,\"Arm\"");
        int hud = setup.indexOf("Theme.SPRINT_HUD_NO_HUD_NOTE");
        check(line > 0 && arm > line && line > hud, "the line is after the longest content and before the actions row, in the caution colour");
    }

    private static void q19() throws Exception {
        eq("⚠ Use only where it is legal and safe, such as a closed track. Obey all traffic laws and speed limits. You are responsible for how you drive.", Theme.SPRINT_WARNING_LINE);
        eq("Before you use Sprint", Theme.SPRINT_NOTICE_TITLE);
        eq(5, Theme.SPRINT_NOTICE_POINTS.length);
        eq("Obey the law.", Theme.SPRINT_NOTICE_POINTS[0][0]);
        eq("Only where it is safe.", Theme.SPRINT_NOTICE_POINTS[1][0]);
        eq("Keep your eyes on the road.", Theme.SPRINT_NOTICE_POINTS[2][0]);
        eq("You are in control.", Theme.SPRINT_NOTICE_POINTS[3][0]);
        eq("Results are estimates.", Theme.SPRINT_NOTICE_POINTS[4][0]);
        check(Theme.SPRINT_NOTICE_LIABILITY.endsWith("Sprint is provided \"as is\", without any warranty."), "the liability text");
        eq("By tapping I understand and accept you confirm that you have read this notice and agree to it.", Theme.SPRINT_NOTICE_CONFIRM);
        eq("I understand and accept", Theme.SPRINT_NOTICE_ACCEPT);
        eq("Cancel", Theme.SPRINT_NOTICE_CANCEL);
        // every Theme literal is the approved text of reports/disclaimer-01.md, word for word (SP48)
        eq("Sprint measures how long your car takes to go from one speed to another. It is a timing tool only. It does not tell you when, where or how to accelerate.", Theme.SPRINT_NOTICE_INTRO);
        String[][] points = {
            {"Obey the law.", "Always follow traffic laws, speed limits and road signs. Never use Sprint to race, to speed, or to drive in a way that breaks the law."},
            {"Only where it is safe.", "Use Sprint only on a closed track or private ground where you have permission, or where hard acceleration is legal and safe, with no other road users, pedestrians or obstacles nearby. Check the road, weather and your car's condition first."},
            {"Keep your eyes on the road.", "Set Sprint up while parked. Do not look at or touch the screen while you accelerate. The timer can be read later."},
            {"You are in control.", "You alone are responsible for how you drive and for everything that follows from it, including fines, damage, injury or death."},
            {"Results are estimates.", "Times come from the car's speed readings and the phone's clock and may be wrong. Do not rely on them for any official, safety or legal purpose."}};
        for (int i = 0; i < points.length; i++) {
            eq(points[i][0], Theme.SPRINT_NOTICE_POINTS[i][0]);
            eq(points[i][1], Theme.SPRINT_NOTICE_POINTS[i][1]);
        }
        eq("No liability.", Theme.SPRINT_NOTICE_LIABILITY_HEAD);
        eq("To the fullest extent permitted by law, the makers of Zker Hub Link accept no responsibility or liability for any loss, damage, injury, death, fine or penalty arising from the use of Sprint or from the way the car is driven while it is in use. Sprint is provided \"as is\", without any warranty.", Theme.SPRINT_NOTICE_LIABILITY);
        eq("Close", Theme.SPRINT_NOTICE_CLOSE);
        eq("Safety notice", Theme.SPRINT_NOTICE_BUTTON);
        eq("Sprint safety notice", Theme.SPRINT_NOTICE_ABOUT_ROW);
        // no word of it outside Theme
        List<String> words = new ArrayList<>(Arrays.asList(Theme.SPRINT_WARNING_LINE.substring(2, 30), Theme.SPRINT_NOTICE_TITLE, Theme.SPRINT_NOTICE_INTRO.substring(0, 30),
                Theme.SPRINT_NOTICE_LIABILITY_HEAD, Theme.SPRINT_NOTICE_LIABILITY.substring(0, 30), Theme.SPRINT_NOTICE_ACCEPT, Theme.SPRINT_NOTICE_BUTTON, Theme.SPRINT_NOTICE_ABOUT_ROW));
        for (String[] p : Theme.SPRINT_NOTICE_POINTS) {
            words.add(p[0]);
            words.add(p[1].substring(0, 30));
        }
        for (Path p : sources()) {
            String cls = p.getFileName().toString().replace(".java", "");
            if (!cls.equals("Theme")) {
                String code = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                for (String w : words) {
                    check(!code.contains("\"" + w), cls + " has the literal " + w);
                }
            }
        }
        check(pins().flat("SprintNotice").contains("Theme.SPRINT_NOTICE_VERSION"), "the version is read from Theme");
    }

    private static void z1() throws Exception {
        String page = pins().flat("SettingsActivity");
        // Z1: the Arm button is the one gate; the screen never calls armNow itself
        check(page.contains("sprintNote=SprintArm.arm(this,prefs,simulated,newRunnable(){@Overridepublicvoidrun(){showNotice(true);}});"), "Arm asks the notice through SprintArm");
        eq(0, SourcePins.count(page, "armNow("));
        check(page.contains("actions.addView(Ui.button(this,\"Arm\",true,newRunnable(){@Overridepublicvoidrun(){arm(false);}}));"), "the filled Arm is a real one");
        // Z2: the simulated run is offered in developer mode only, and the gate treats it as real otherwise (SP48)
        check(page.contains("if(prefs.devMode()){actions.addView(Ui.button(this,\"Simulatedrun\",false,"), "Simulated run only in developer mode");
        // SP49 (refuter-43): AppPrefs passes developer mode to the gate
        check(pins().body("AppPrefs", "boolean sprintNoticeNeeded(", 1).contains("returnSprintNotice.needed(all(),simulated,devMode());"), "the gate gets devMode()");
    }

    private static void z3() throws Exception {
        String page = pins().flat("SettingsActivity");
        // Z4 (SP47, SP48): the screen the notice covers is covered as What's new covers it, and nothing more; it marks nothing seen and never opens over What's new
        String show = pins().body("SettingsActivity", "private void showNotice(boolean ask)", 1);
        check(show.contains("if(wizardOn||whatsNewShown){return;}"), "never over the setup or What's new");
        check(show.contains("leaveDriverTest();") && show.contains("stopNotifTick();") && !show.contains("whatsNewShown=true") && !show.contains("markSeen"), "the same two covering steps and no What's new mark");
        check(page.contains("returnwizardOn||whatsNewShown||noticeShown?Theme.UI_SIZE_FRAME:sizeNow;"), "the notice is drawn at the unscaled size, like What's new");
        check(page.contains("if(noticeShown){closeNotice();}goTo(named);"), "a newer request for a page closes the notice first");
        check(page.contains("!wizardOn&&!whatsNewShown&&!noticeShown&&scroll!=null&&builtMetricsDiffer()"), "a metrics rebuild leaves the notice alone");
    }

    private static void z6() throws Exception {
        List<String> section = Arrays.asList(SectionKeys.of(SettingsPages.SPRINT));
        check(section.contains(SettingsCodec.SPRINT_HUD_ON) && section.contains(SettingsCodec.SPRINT_HUD_W) && section.contains(AppPrefs.SPRINT_START)
                && section.contains(AppPrefs.SPRINT_END) && section.contains(AppPrefs.SPRINT_UNIT), "the measure, the switch and the width");
        check(!section.contains(SettingsCodec.SPRINT_NOTICE), "the acceptance is kept by Reset section (only Reset all removes it)");
        for (String[] place : SettingsCodec.SPRINT_HUD_KEYS) {
            for (String key : place) {
                check(!section.contains(key), "the meter's place " + key + " is kept");
            }
        }
        eq(5, section.size());
        // Z8: a dependent row is only hidden: the Dependents class writes nothing
        String dep = pins().flat("Dependents");
        check(!dep.contains("prefs") && !dep.contains("putBool") && !dep.contains("putNumber") && !dep.contains("SharedPreferences"), "hiding stores nothing");
        // the unit chips are page state: no write, no Undo entry
        String units = pins().body("SettingsActivity", "private LinearLayout sprintUnits()", 1);
        check(!units.contains("prefs.") && !units.contains("changing"), "the unit chips store nothing");
    }

    private static void q20() throws Exception {
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        eq(9, manifest.split("<uses-permission ", -1).length - 1);
        for (String cls : new String[] {"SprintNotice", "SprintNoticeView", "SprintArm"}) {
            String c = pins().flat(cls);
            for (String bad : new String[] {"WebView", "http", "Uri.parse", "ACTION_VIEW", "java.net", "android.net", "Linkify", "autoLink", "startActivity", "Dialog"}) {
                check(!c.contains(bad), cls + " has " + bad);
            }
        }
    }
}
