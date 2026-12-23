package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Developer mode (S140, S146 11, S152) and What's new (S139, S150 P9, S152): the tap count, the first-open decision and the
 * bundled changelog, on the JVM; what needs a screen is checked by reading the source and is listed as not run on a car.
 */
public final class ReleaseTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    /** The approved text of 0.9.0 to 0.9.3 (whats-new changelog-draft.md), word for word: the bundled file must not change it (C3). */
    private static final String APPROVED = "## 0.9.3\nFixed\n- The top panel now turns dark with the car's automatic night switch.\n"
            + "- Settings and the map keep your open page and place when the screen refreshes.\n\n"
            + "## 0.9.2\nChanged\n- The speed sign on the HUD starts smaller, at 45 percent. Your saved size stays.\n\n"
            + "## 0.9.1\nNew\n- The HUD guide shows a label in all four corners.\n\n"
            + "## 0.9.0\nNew\n- Speed limits for Peninsular Malaysia, next to Singapore.\n"
            + "- Roads without a limit in Malaysia show the sign with a dash, and no warning.\n\n"
            + "Changed\n- The HUD area starts at the widest the car shows whole (your saved values stay).\n"
            + "- The Saved and Undo pill shows once when you let go of a slider, not while you drag.\n"
            + "- The editor map draws faster, because it only draws what is on screen.\n\n"
            + "Fixed\n- HUD guide labels no longer get cut off at the screen edge.\n"
            + "- Edits on roads that now have no limit no longer break the editor.\n";

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("D2 to D4, D7: taps 1 and 2 say nothing, 3 to 6 count down, 7 turns on, more taps never turn it off", ReleaseTests::tapCount);
        run("D5: a gap of 1999 and 2000 ms goes on, 2001 starts again at 1", ReleaseTests::tapGap);
        run("D6, O6: leaving About starts the count again", ReleaseTests::tapReset);
        run("N1 to N7: the first open: fresh, update from a build that stored nothing, numeric compare, same version, downgrade", ReleaseTests::firstOpen);
        run("N3, N5: what the page lists, newest first, only versions above the last seen and up to the installed", ReleaseTests::listed);
        run("C4: a bad changelog fails: duplicate, unknown heading, empty heading, bad version, stray text", ReleaseTests::badChangelog);
        run("R77 the reader takes one summary before the first heading", ReleaseTests::summaries);
        run("R77 every bundled version has a short summary, shown before the groups", ReleaseTests::bundledSummaries);
        run("C1 to C3, C6: the bundled changelog parses, has the build's version, keeps the approved text, lists the drafts", ReleaseTests::bundled);
        run("D1, D8 to D10, N8, N10: developer mode and What's new are wired through the stored keys, Reset leaves them", ReleaseTests::wiring);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " release cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   release " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL release " + name + ": " + t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void eq(Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("expected " + expected + " but was " + actual);
        }
    }

    private static String read(String rel) throws Exception {
        return new String(Files.readAllBytes(probeDir.resolve(rel)), StandardCharsets.UTF_8);
    }

    private static void tapCount() {
        DevMode d = new DevMode();
        long t = 1000;
        for (int i = 1; i <= 2; i++) {
            DevMode.Result r = d.tap(t += 300, false);
            check(!r.turnedOn && r.hint.isEmpty(), "tap " + i + " counts without a hint");
        }
        String[] hints = {"4 more taps to turn on developer mode.", "3 more taps to turn on developer mode.",
            "2 more taps to turn on developer mode.", "1 more tap to turn on developer mode."};
        for (int i = 0; i < hints.length; i++) {
            DevMode.Result r = d.tap(t += 300, false);
            check(!r.turnedOn, "tap " + (i + 3) + " does not turn it on");
            eq(hints[i], r.hint);
        }
        DevMode.Result on = d.tap(t += 300, false);
        check(on.turnedOn, "tap 7 turns it on");
        check(on.hint.contains("Car readings") && on.hint.contains("test switches"), "the message names Car readings and the test switches (A2)");
        for (int i = 0; i < 7; i++) {
            DevMode.Result more = d.tap(t += 300, true);
            check(!more.turnedOn && more.hint.contains("already on"), "tap while on says it is on and never turns it off");
        }
        eq(7, Theme.DEV_TAPS);
        eq(2000L, Theme.DEV_TAP_GAP_MS);
        eq(3, Theme.DEV_HINT_AFTER);
    }

    private static void tapGap() {
        for (long gap : new long[] {1999, 2000}) {
            DevMode d = new DevMode();
            d.tap(0, false);
            d.tap(gap, false);
            d.tap(2 * gap, false);
            eq("3 more taps to turn on developer mode.", d.tap(3 * gap, false).hint);
        }
        DevMode d = new DevMode();
        d.tap(0, false);
        d.tap(100, false);
        d.tap(200, false);
        eq("3 more taps to turn on developer mode.", d.tap(300, false).hint);
        // 2001 ms after the last tap the count starts again at 1 (no hint)
        eq("", d.tap(300 + 2001, false).hint);
        // and it is counted from 1: six more quick taps turn it on at the 7th of the new count
        DevMode.Result last = null;
        for (int i = 2; i <= 7; i++) {
            last = d.tap(300 + 2001 + i * 10, false);
        }
        check(last.turnedOn, "the restarted count reached 7");
    }

    private static void tapReset() {
        DevMode d = new DevMode();
        for (int i = 0; i < 6; i++) {
            d.tap(i * 100L, false);
        }
        d.reset();
        DevMode.Result r = d.tap(700, false);
        check(!r.turnedOn && r.hint.isEmpty(), "one tap after leaving About is the first");
    }

    private static void firstOpen() {
        WhatsNew.Plan fresh = WhatsNew.plan(null, false, "0.10.0");
        check(!fresh.show && "0.10.0".equals(fresh.store), "N1: a fresh install shows nothing and stores the installed version");
        WhatsNew.Plan update = WhatsNew.plan(null, true, "0.10.0");
        check(update.show && update.store == null, "N2: no last seen but stored settings is an update: shown, stored on Done");
        WhatsNew.Plan next = WhatsNew.plan("0.10.0", true, "0.10.1");
        check(next.show && next.store == null, "N3: last seen 0.10.0, installed 0.10.1");
        WhatsNew.Plan numeric = WhatsNew.plan("0.9.3", true, "0.10.0");
        check(numeric.show, "N4: 0.9.3 to 0.10.0 compares by number");
        check(Changelog.compare("0.10.0", "0.9.3") > 0 && Changelog.compare("0.9.3", "0.10.0") < 0, "0.10.0 is above 0.9.3");
        check(Changelog.compare("1.0.0", "0.99.99") > 0 && Changelog.compare("0.0.9", "0.0.10") < 0, "every part by number");
        WhatsNew.Plan same = WhatsNew.plan("0.10.0", true, "0.10.0");
        check(!same.show && same.store == null, "N6: the same version name shows nothing and stores nothing");
        WhatsNew.Plan down = WhatsNew.plan("0.10.1", true, "0.10.0");
        check(!down.show && "0.10.0".equals(down.store), "N7: a downgrade shows nothing and stores the installed version");
        WhatsNew.Plan junk = WhatsNew.plan("garbage", true, "0.10.0");
        check(junk.show && junk.store == null, "a stored value that is not a version counts as none");
        WhatsNew.Plan junkFresh = WhatsNew.plan("garbage", false, "0.10.0");
        check(!junkFresh.show && "0.10.0".equals(junkFresh.store), "and with nothing else stored it is a fresh install");
    }

    private static void listed() {
        List<Changelog.Entry> all = Changelog.parse("## 0.10.1\nFixed\n- a\n\n## 0.10.0\nNew\n- b\n\n## 0.9.4\nChanged\n- c\n\n## 0.9.3\nFixed\n- d\n");
        eq(Arrays.asList("0.10.1", "0.10.0", "0.9.4", "0.9.3"), versions(all));
        eq(Arrays.asList("0.10.0", "0.9.4"), versions(Changelog.since(all, "0.9.3", "0.10.0")));
        eq(Arrays.asList("0.10.1"), versions(Changelog.since(all, "0.10.0", "0.10.1")));
        eq(Arrays.asList("0.10.1", "0.10.0", "0.9.4", "0.9.3"), versions(Changelog.since(all, null, "0.10.1")));
        eq(Arrays.asList("0.9.4", "0.9.3"), versions(Changelog.since(all, null, "0.9.4")));
        eq(new ArrayList<String>(), versions(Changelog.since(all, "0.10.1", "0.10.1")));
        // the parse sorts by number whatever the file's order
        eq(Arrays.asList("0.10.0", "0.9.3"), versions(Changelog.parse("## 0.9.3\nFixed\n- d\n\n## 0.10.0\nNew\n- b\n")));
    }

    private static List<String> versions(List<Changelog.Entry> entries) {
        List<String> out = new ArrayList<>();
        for (Changelog.Entry e : entries) {
            out.add(e.version);
        }
        return out;
    }

    private static void badChangelog() {
        String[] bad = {
            "## 0.9.3\nFixed\n- a\n\n## 0.9.3\nNew\n- b\n",
            "## 0.9.3\nBroken\n- a\n",
            "## 0.9.3\nFixed\n",
            "## 0.9.3\nFixed\n- a\nNew\n",
            "## 0.9\nFixed\n- a\n",
            "## v0.9.3\nFixed\n- a\n",
            "## 0.9.3 final\nFixed\n- a\n",
            "## 0.9.3\n- a\n",
            "stray\n## 0.9.3\nFixed\n- a\n",
            "## 0.9.3\nFixed\n- a\nFixed\n- b\n",
            "## 0.9.3\n",
            "## 0.9.3\nFixed\n- \n",
        };
        for (String text : bad) {
            try {
                Changelog.parse(text);
                throw new AssertionError("accepted: " + text.replace("\n", "|"));
            } catch (IllegalArgumentException expected) {
                // refused
            }
        }
        List<Changelog.Entry> ok = Changelog.parse("## 0.9.3 DRAFT\nFixed\n- a\n");
        check(ok.get(0).draft, "the DRAFT mark is kept");
        check(!Changelog.parse("## 0.9.3\nFixed\n- a\n").get(0).draft, "an approved entry is not a draft");
    }

    private static void summaries() {
        eq(null, Changelog.parse("## 0.9.3\nFixed\n- a\n").get(0).summary);
        eq("Short.", Changelog.parse("## 0.9.3\nIn brief: Short.\nFixed\n- a\n").get(0).summary);
        List<Changelog.Entry> two = Changelog.parse("## 0.9.3\nIn brief: Old.\nFixed\n- a\n## 0.9.4\nNew\n- b\n");
        eq(null, two.get(0).summary);
        eq("Old.", two.get(1).summary);
        String[] bad = {
            "## 0.9.3\nIn brief: a\nIn brief: b\nFixed\n- a\n",
            "## 0.9.3\nIn brief:\nFixed\n- a\n",
            "## 0.9.3\nIn brief:   \nFixed\n- a\n",
            "## 0.9.3\nFixed\nIn brief: a\n- a\n",
            "## 0.9.3\nFixed\n- a\nIn brief: a\n",
            "In brief: a\n## 0.9.3\nFixed\n- a\n",
            "## 0.9.3\nIn brief: a\n",
        };
        for (String text : bad) {
            try {
                Changelog.parse(text);
                throw new AssertionError("accepted: " + text.replace("\n", "|"));
            } catch (IllegalArgumentException expected) {
                // refused
            }
        }
    }

    private static void bundledSummaries() throws Exception {
        List<String> missing = new ArrayList<>();
        for (Changelog.Entry e : Changelog.parse(read("res/raw/changelog.txt"))) {
            if (e.summary == null || e.summary.length() > 160) {
                missing.add(e.version);
            }
        }
        check(missing.isEmpty(), "no summary, or over 160 characters: " + missing);
        String view = read("src/com/zkerhub/link/app/WhatsNewView.java").replaceAll("\\s+", "");
        int head = view.indexOf("card.addView(head);");
        int brief = view.indexOf("if(e.summary!=null){TextViewbrief=Ui.text(c,e.summary,false,false);brief.setTypeface(Typeface.DEFAULT_BOLD);card.addView(brief,Ui.below(c,-1));}");
        check(head >= 0 && brief > head && brief < view.indexOf("for(intg=0;g<Changelog.GROUPS.length;g++)"), "under the version's title, before the groups, bold, in the main text colour");
    }

    private static void bundled() throws Exception {
        String text = read("res/raw/changelog.txt");
        List<Changelog.Entry> all = Changelog.parse(text);
        String installed = null;
        for (String line : read("version.properties").split("\r?\n")) {
            if (line.startsWith("versionName=")) {
                installed = line.substring("versionName=".length()).trim();
            }
        }
        check(installed != null, "version.properties has a versionName");
        List<String> found = versions(all);
        check(found.contains(installed), "C2: the changelog has an entry for the version being built, " + installed + ": " + found);
        eq(installed, found.get(0));
        // C3: 0.9.0 to 0.9.3 are the approved text, entry by entry
        List<Changelog.Entry> approved = Changelog.parse(APPROVED);
        eq(4, approved.size());
        for (Changelog.Entry a : approved) {
            Changelog.Entry b = null;
            for (Changelog.Entry e : all) {
                if (e.version.equals(a.version)) {
                    b = e;
                }
            }
            check(b != null, "the approved version " + a.version + " is there");
            eq(a.lines, b.lines);
            check(!b.draft, a.version + " is approved, not a draft");
        }
        // C6: the S142 HUD defaults line is in 0.10.0
        boolean hudLine = false;
        for (Changelog.Entry e : all) {
            for (List<String> group : e.lines) {
                for (String l : group) {
                    hudLine |= e.version.equals("0.10.0") && l.contains("0 percent across and 45 percent down");
                }
            }
        }
        check(hudLine, "C6: 0.10.0 states the S142 HUD defaults");
        // The drafts wait for the owner's approval (S152 O10): the test says so every run
        List<String> drafts = new ArrayList<>();
        for (Changelog.Entry e : all) {
            if (e.draft) {
                drafts.add(e.version);
            }
        }
        System.out.println("NOTE changelog DRAFT entries, text not yet approved by the owner: " + drafts);
        // C1: the page's text comes only from the file
        String page = read("src/com/zkerhub/link/app/WhatsNewView.java");
        check(page.contains("Changelog.load("), "the page reads the bundled file");
        check(!page.contains("Speed limits for Peninsular Malaysia"), "no copy of the text in Java");
    }

    private static void wiring() throws Exception {
        String about = read("src/com/zkerhub/link/app/SettingsActivity.java");
        String hub = read("src/com/zkerhub/link/app/SpeedLimitActivity.java");
        String prefs = read("src/com/zkerhub/link/app/AppPrefs.java");
        String codec = read("src/com/zkerhub/link/app/SettingsCodec.java");
        check(prefs.contains("\"dev_mode\"") && prefs.contains("\"last_seen_version\""), "the two stored keys");
        check(!codec.contains("DEV_MODE") && !codec.contains("LAST_SEEN") && !codec.contains("dev_mode") && !codec.contains("last_seen"),
                "D10: Reset keys never name them");
        for (String key : SettingsCodec.RESET_KEYS) {
            check(!key.equals(AppPrefsKeys.dev()) && !key.equals(AppPrefsKeys.seen()), "Reset leaves " + key);
        }
        check(about.contains("new DevMode()") && about.contains("SystemClock.elapsedRealtime()") && about.contains(".tap("), "About counts taps on elapsed real time");
        check(about.contains("devMode.reset()"), "leaving About resets the count");
        check(about.contains("setDevMode(false)") && about.contains("setDevMode(true)"), "the switch turns it off, the taps on");
        check(about.contains("\"What's new\"") && about.contains("WhatsNewView."), "About opens What's new");
        String hubFlat = hub.replaceAll("\\s+", "");
        check(hubFlat.indexOf("devShown=prefs.devMode();") >= 0 && hubFlat.indexOf("devShown=prefs.devMode();") < hubFlat.indexOf("cards(page);") && hubFlat.contains("SettingsPages.cards(devShown)"),
                "the Car readings card is built only when developer mode is on (UI step 7: the registry's cards)");
        check(hub.contains("WhatsNew.plan(") && hub.contains("WhatsNewView.") && hub.contains("setLastSeen("), "the hub decides and stores the last seen version");
        String view = read("src/com/zkerhub/link/app/WhatsNewView.java");
        check(view.contains("Installed"), "the page tags the installed version");
    }

    /** The two stored key names, read from AppPrefs (package-private constants). */
    private static final class AppPrefsKeys {
        static String dev() {
            return AppPrefs.DEV_MODE;
        }

        static String seen() {
            return AppPrefs.LAST_SEEN;
        }
    }
}
