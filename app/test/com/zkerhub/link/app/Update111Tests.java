package com.zkerhub.link.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/**
 * 1.1.1 (release-1-1-1 brief 03): the test builds switch (U rows, R7 to R11, R25 to R29), the bundled map's two parts on the Maps page
 * (M rows, R13, R30), the edit list's states (E rows, R14 to R24), the credits and the version.
 */
public final class Update111Tests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private Update111Tests() {
    }

    public static void runAll(Path dir) throws Exception {
        probeDir = dir;
        passed = 0;
        failures.clear();
        run("U1 U2 R7 R29 the switch counts only in developer mode, goes with it, and is not a user setting", Update111Tests::stored);
        run("U1 U2 R7 switch off is today: stable only, today's notes, today's words", Update111Tests::switchOff);
        run("U5 U6 U7 U12 R8 R27 switch on: highest of stable and pre, stable wins a tie, no digest, debug or draft never", Update111Tests::switchOn);
        run("U3 U5 U6 U8 U9 R9 R28 the card's words", Update111Tests::words);
        run("U13 R10 an older pre-release's notes are left out", Update111Tests::notes);
        run("R25 U10 U11 run numbers: a late answer is not current; cancelling until the old thread ends", Update111Tests::runs);
        run("R11 U4 R26 the card and the page are wired", Update111Tests::cardWiring);
        run("M1 to M6 R30 the second line of each part", Update111Tests::partLines);
        run("M7 M8 R6 bundled_maps.json missing or damaged gives no parts", Update111Tests::partsFile);
        run("R5 R30 home counts are read from the manifest, the installed pack and the status line", Update111Tests::homeCounts);
        run("E1 to E4 R19 R21 states by metres", Update111Tests::states);
        run("E5 E6 R20 other maps: one at a time, only when needed, unreadable is unknown", Update111Tests::otherMaps);
        run("R21 the texts and buttons", Update111Tests::texts);
        run("E5 E10 E11 R22 answers are held by key; a late run is ignored", Update111Tests::checker);
        run("E7 E8 E9 E10 R23 order and summary", Update111Tests::order);
        run("R24 E11 which map the editor loads again", Update111Tests::reload);
        run("E2 E3 the highlight reads in light and dark", Update111Tests::contrasts);
        run("E2 E7 E11 R15 R22 R24 the list and the editor are wired", Update111Tests::editorWiring);
        run("E12 2,000 edits on the bundled map are judged in under 1 s", Update111Tests::many);
        run("R17 credits and version 1.1.2", Update111Tests::release);
        run("R53 from 1.0.0 and from 1.1.0 What's new holds every change since 1.0.0, once", Update111Tests::wholeChangelog);
        run("R36 a damaged or incomplete pack folder is a map that could not be read", Update111Tests::damagedPacks);
        run("R37 another map is loaded only with 6 times its limits.bin free", Update111Tests::memory);
        run("U10 the switch clears the found release, the APK and the message", Update111Tests::switchClears);
        run("E10 a removed or re-made edit is checked again", Update111Tests::rechecked);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " 1.1.1 cases failed: " + failures);
        }
    }

    private interface Case {
        void run() throws Exception;
    }

    private static void run(String name, Case c) {
        try {
            c.run();
            passed++;
            System.out.println("ok   1.1.1: " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL 1.1.1: " + name + ": " + t);
        }
    }

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }

    private static void eq(Object want, Object got) {
        if (want == null ? got != null : !want.equals(got)) {
            throw new AssertionError("expected <" + want + "> but was <" + got + ">");
        }
    }

    private static String src(String path) throws IOException {
        return new String(Files.readAllBytes(probeDir.resolve(path)), StandardCharsets.UTF_8);
    }

    private static String code(String name) throws IOException {
        return src("src/com/zkerhub/link/app/" + name + ".java");
    }

    /* ---------------------------------------------------------------- update card */

    private static void stored() {
        WizardTests.Store store = new WizardTests.Store();
        AppPrefs prefs = new AppPrefs(store);
        eq("test_builds", AppPrefs.TEST_BUILDS);
        check(!prefs.testBuilds(), "default off");
        store.edit().putBoolean(AppPrefs.TEST_BUILDS, true).apply();
        check(!prefs.testBuilds(), "stored on but developer mode off");
        prefs.setDevMode(true);
        check(prefs.testBuilds(), "on with developer mode");
        prefs.setDevMode(false);
        prefs.setDevMode(true);
        check(!prefs.testBuilds(), "removed with developer mode");
        check(!WizardModel.hasSettings(Arrays.asList(AppPrefs.TEST_BUILDS)), "not a user setting");
    }

    private static final String SHA = "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789";

    private static String rel(String version, boolean pre, boolean draft, boolean digest, boolean debug, String body) {
        String apk = "zker-hub-link-" + version + (debug ? "-debug" : "") + ".apk";
        return "{\"tag_name\":\"v" + version + "\",\"draft\":" + draft + ",\"prerelease\":" + pre + ",\"body\":\"" + body + "\",\"assets\":[{\"name\":\"" + apk
                + "\",\"size\":4800000," + (digest ? "\"digest\":\"sha256:" + SHA + "\"," : "") + "\"browser_download_url\":\"https://github.com/x/" + apk + "\"}]}";
    }

    private static AppUpdater.Release parse(String current, boolean tests, String... releases) throws IOException {
        return AppUpdater.parseLatest("[" + String.join(",", releases) + "]", current, tests);
    }

    private static void switchOff() throws Exception {
        String[] all = {rel("1.2.0", true, false, true, false, "pre"), rel("1.1.1", false, false, false, false, "stable")};
        AppUpdater.Release r = parse("1.0.0", false, all);
        eq("1.1.1", r.versionName);
        eq("stable", r.notes.substring(r.notes.indexOf('\n') + 1));
        check(!r.test, "not a test build");
        eq("New version v1.1.1 (4.5 MB) available (current: 1.0.0).", AppUpdater.foundLine(r, "1.0.0", false));
        eq("Up to date", AppUpdater.upToDate(false));
    }

    private static void switchOn() throws Exception {
        AppUpdater.Release r = parse("1.0.0", true, rel("1.1.1", false, false, true, false, "s"), rel("1.2.0", true, false, true, false, "p"));
        eq("1.2.0", r.versionName);
        check(r.test, "a test build");
        AppUpdater.Release tie = parse("1.0.0", true, rel("1.1.1", true, false, true, false, "p"), rel("1.1.1", false, false, true, false, "s"));
        check(!tie.test, "the stable one wins at equal version");
        eq("v1.1.1\ns", tie.notes);
        check(!parse("1.0.0", true, rel("1.1.1", false, false, true, false, "s"), rel("1.1.1", true, false, true, false, "p")).test, "in either order");
        AppUpdater.Release kept = parse("1.0.0", true, rel("1.1.0", false, false, true, false, "s"), rel("2.0.0", true, false, false, false, "no digest"),
                rel("2.1.0", true, false, true, true, "debug"), rel("2.2.0", true, true, true, false, "draft"), rel("2.3.0", false, false, false, false, "stable no digest"));
        eq("1.1.0", kept.versionName);
        eq(null, parse("1.0.0", true, rel("2.0.0", true, false, false, false, "x")));
    }

    private static void words() throws Exception {
        AppUpdater.Release pre = parse("1.1.0", true, rel("1.1.1", true, false, true, false, ""));
        eq("Test build v1.1.1 (4.5 MB) available (current: 1.1.0).", AppUpdater.foundLine(pre, "1.1.0", true));
        AppUpdater.Release stable = parse("1.1.0", true, rel("1.1.1", false, false, true, false, ""));
        eq("Stable v1.1.1 (4.5 MB) available (current: 1.1.0).", AppUpdater.foundLine(stable, "1.1.0", true));
        eq("Up to date, test builds included", AppUpdater.upToDate(true));
        check(!AppUpdater.newer(parse("1.1.1", true, rel("1.1.1", true, false, true, false, "")), "1.1.1"), "running the newest");
        check(!AppUpdater.newer(parse("2.0.0", true, rel("1.1.1", true, false, true, false, "")), "2.0.0"), "never a downgrade");
        check(!AppUpdater.newer(null, "1.0.0"), "nothing found");
        check(code("UpdateCard").contains("\"Test builds\""), "the pill's words");
        check(code("UpdateCard").contains("\"Current version: \" + AppBuild.LABEL"), "idle names the running version");
    }

    private static void notes() throws Exception {
        AppUpdater.Release r = parse("1.0.0", true, rel("1.1.1", false, false, true, false, "1.1.1 new and 1.1.0 text"), rel("1.1.0", true, false, true, false, "1.1.0 text"));
        eq("v1.1.1\n1.1.1 new and 1.1.0 text", r.notes);
        AppUpdater.Release later = parse("1.0.0", true, rel("1.2.0", true, false, true, false, "next"), rel("1.1.1", false, false, true, false, "s"),
                rel("1.1.0", true, false, true, false, "old"));
        eq("v1.2.0\nnext\n\nv1.1.1\ns", later.notes);
        // With no stable newer than the running build, every newer pre-release's notes stay
        AppUpdater.Release only = parse("1.1.1", true, rel("1.3.0", true, false, true, false, "c"), rel("1.2.0", true, false, true, false, "b"),
                rel("1.1.1", false, false, true, false, "s"));
        eq("v1.3.0\nc\n\nv1.2.0\nb", only.notes);
    }

    private static void runs() {
        AppUpdater.Runs runs = new AppUpdater.Runs();
        check(!runs.cancelling(), "idle");
        int first = runs.start();
        check(runs.current(first) && !runs.cancelling(), "running");
        runs.cancel();
        check(!runs.current(first), "a late answer changes nothing");
        check(runs.cancelling(), "cancelling until the old thread ends");
        final int[] fired = {0};
        runs.whenIdle(() -> fired[0]++);
        runs.ended();
        eq(1, fired[0]);
        check(!runs.cancelling(), "ended");
        int next = runs.start();
        check(runs.current(next), "the next run is current");
        runs.ended();
        eq(1, fired[0]);
        runs.cancel();
        check(!runs.cancelling(), "a cancel with nothing running");
    }

    private static void cardWiring() throws Exception {
        String card = code("UpdateCard");
        check(card.contains("prefs.testBuilds()"), "the card reads the switch");
        check(card.contains("Cancelling..."), "the cancelling button");
        int pill = card.indexOf("pill.setVisibility(prefs.testBuilds()");
        check(pill > 0 && pill < card.indexOf("if (checking) {"), "U4: the pill is set before any state of the card returns");
        int done = card.indexOf("if (!RUNS.current(run))");
        check(done > 0 && card.indexOf("if (!RUNS.current(run))", done + 1) > 0, "both the check and the download drop a late answer");
        check(card.lastIndexOf("launchInstaller();\n                        }") > card.lastIndexOf("if (!RUNS.current(run))"), "the installer opens only after the late test");
        String stop = card.substring(card.indexOf("void stop()"));
        check(stop.substring(0, stop.indexOf("\n    }")).contains("cancelRunning()"), "leaving the page cancels");
        String page = code("SettingsActivity");
        check(page.contains("updateCard.sync()"), "the switch refreshes the card at once");
        check(page.contains("widgets.toggle(DevMode.TEST_BUILDS_LABEL, DevMode.TEST_BUILDS_NOTE, AppPrefs.TEST_BUILDS"), "the developer switch");
        check(GitHubClient.RELEASES_URL.endsWith("per_page=30"), "30 releases");
        eq(2 * 1024 * 1024, GitHubClient.MAX_TEXT_BYTES);
    }

    /* ---------------------------------------------------------------- maps page */

    private static final String PARTS = "{\"schemaVersion\":1,\"parts\":[{\"id\":\"sg\",\"name\":\"Singapore\",\"dataDate\":20261220,\"roadCount\":1000,\"cameraCount\":50},"
            + "{\"id\":\"my-peninsular\",\"name\":\"Peninsular Malaysia\",\"dataDate\":20261220,\"roadCount\":5000,\"cameraCount\":20}]}";

    private static PackMeta pack(String id, int date, int homeRoads, int homeCams, int format) {
        return PackMeta.parsePackJson("{\"id\":\"" + id + "\",\"name\":\"X\",\"dataDate\":" + date + ",\"roadCount\":9999,\"cameraCount\":99,\"limitsFormat\":" + format
                + (homeRoads < 0 ? "" : ",\"homeRoadCount\":" + homeRoads + ",\"homeCameraCount\":" + homeCams) + "}");
    }

    private static PackMeta.Manifest manifest(PackMeta... packs) {
        return new PackMeta.Manifest(1, "2026-12-21", Arrays.asList(packs));
    }

    private static void partLines() {
        PackMeta.Part sg = PackMeta.parseBundled(PARTS).get(0);
        eq("Data 2026-12-20 · 1,000 roads · 50 cameras", sg.line());
        eq("Tap Check for updates to compare.", sg.compare(null, null));
        eq(null, sg.compare(null, manifest(pack("au-vic", 20261220, 1, 1, 4))));
        eq("Download (2026-12-20): same roads and cameras", sg.compare(null, manifest(pack("sg", 20261220, 1000, 50, 4))));
        eq("Download (2026-12-27): +1,234 roads, +5 cameras, newer data", sg.compare(null, manifest(pack("sg", 20261227, 2234, 55, 4))));
        eq("Download (2026-12-20): +1,234 roads", sg.compare(null, manifest(pack("sg", 20261220, 2234, 50, 4))));
        eq("Download (2026-12-20): -5 cameras", sg.compare(null, manifest(pack("sg", 20261220, 1000, 45, 4))));
        eq("Download (2026-12-01): -120 roads, older data", sg.compare(null, manifest(pack("sg", 20261201, 880, 50, 4))));
        eq("Download (2026-12-27): same roads and cameras, newer data", sg.compare(null, manifest(pack("sg", 20261227, 1000, 50, 4))));
        eq("Download (2026-12-20): 9,999 roads, incl. nearby border roads", sg.compare(null, manifest(pack("sg", 20261220, -1, -1, 4))));
        eq("The download needs a newer app version.", sg.compare(null, manifest(pack("sg", 20261227, 2000, 50, 6))));
        eq("Downloaded map installed (2026-12-20).", sg.compare(pack("sg", 20261220, 1000, 50, 4), null));
        eq("Used instead of your downloaded map, which is older or faulty.",
                sg.compare(pack("sg", 20261201, 1000, 50, 4), manifest(pack("sg", 20261227, 1, 1, 4))));
    }

    private static void partsFile() throws Exception {
        eq(2, PackMeta.parseBundled(PARTS).size());
        for (String bad : new String[] {null, "", "{", "[]", "{\"schemaVersion\":2,\"parts\":[]}", "{\"schemaVersion\":1,\"parts\":[]}",
                "{\"schemaVersion\":1,\"parts\":[{\"id\":\"sg\"}]}"}) {
            check(PackMeta.parseBundled(bad).isEmpty(), "damaged: " + bad);
        }
        String page = code("MapsPage");
        check(code("MapCache").contains("getIdentifier(\"bundled_maps\", \"raw\""), "a missing file is id 0, not a compile error");
        check(page.contains("!parts.isEmpty()"), "with no parts the card is as today");
        // M8: a disabled bundled map is not listed, so it has no card and no blocks
        check(new PackStore(probeDir.resolve("no-such-folder").toFile()).installed(true, PackMeta.bundled(20261220, 1, 1)).isEmpty(), "disabled: no bundled card");
        check(page.contains("p.bundled && !parts.isEmpty()"), "blocks only on the bundled card");
    }

    private static void homeCounts() throws Exception {
        PackMeta p = pack("sg", 20261220, 1000, 50, 4);
        eq(1000, p.homeRoadCount);
        eq(50, p.homeCameraCount);
        eq(1000, p.shownRoads());
        eq(9999, pack("sg", 20261220, -1, -1, 4).shownRoads());
        check(code("PackStore").contains("out.homeRoadCount = m.homeRoadCount;"), "kept for an installed pack");
        List<PackMeta.Part> parts = PackMeta.parseBundled(PARTS);
        Map<String, PackMeta> installed = new HashMap<>();
        eq(null, PackMeta.newerDownloads(parts, installed, null));
        eq(null, PackMeta.newerDownloads(parts, installed, manifest(pack("sg", 20261220, 1, 1, 4))));
        eq("Newer download for Singapore", PackMeta.newerDownloads(parts, installed, manifest(pack("sg", 20261227, 1, 1, 4))));
        eq("Newer download for Singapore and Peninsular Malaysia",
                PackMeta.newerDownloads(parts, installed, manifest(pack("sg", 20261227, 1, 1, 4), pack("my-peninsular", 20261227, 1, 1, 4))));
        installed.put("sg", pack("sg", 20261227, 1, 1, 4));
        eq(null, PackMeta.newerDownloads(parts, installed, manifest(pack("sg", 20261227, 1, 1, 4))));
    }

    /* ---------------------------------------------------------------- edit states */

    private static byte[] lastFile;

    /** A map of straight roads, each {way id, length in metres}, ids ascending. */
    static OsmLimits map(long... pairs) throws IOException {
        int n = pairs.length / 2;
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        long prevId = 0;
        int lat0 = 1_300_000;
        int lon0 = 103_800_000;
        int curLat = lat0;
        int curLon = lon0;
        for (int r = 0; r < n; r++) {
            varint(body, pairs[2 * r] - prevId);
            prevId = pairs[2 * r];
            body.write(60);
            body.write(0);
            varint(body, 2);
            int lat = lat0;
            int lon = lon0 + r * 1000;
            varint(body, zigzag(lat - curLat));
            varint(body, zigzag(lon - curLon));
            int end = lat + (int) Math.round(pairs[2 * r + 1] / 111195.0 * 1e6);
            varint(body, zigzag(end - lat));
            varint(body, zigzag(0));
            curLat = end;
            curLon = lon;
        }
        varint(body, 0);
        varint(body, 0);
        for (int r = 0; r < n; r++) {
            varint(body, 0);
        }
        for (int r = 0; r < n; r++) {
            varint(body, zigzag(r == 0 ? 0 : 1));
        }
        byte[] payload = body.toByteArray();
        byte[] full = new byte[48 + payload.length];
        full[0] = 'S';
        full[1] = 'G';
        full[2] = 'L';
        full[3] = 'M';
        full[4] = 4;
        full[6] = 1;
        int[] head = {20261220, n, n, 2 * n, lat0, lon0, 10000, 100, 100};
        for (int i = 0; i < head.length; i++) {
            i32(full, 8 + 4 * i, head[i]);
        }
        System.arraycopy(payload, 0, full, 48, payload.length);
        CRC32 crc = new CRC32();
        crc.update(full, 0, 44);
        crc.update(full, 48, payload.length);
        i32(full, 44, (int) crc.getValue());
        lastFile = full;
        return OsmLimits.parse(full);
    }

    private static void i32(byte[] b, int at, int v) {
        for (int i = 0; i < 4; i++) {
            b[at + i] = (byte) (v >>> (8 * i));
        }
    }

    private static void varint(ByteArrayOutputStream out, long v) {
        while ((v & ~0x7fL) != 0) {
            out.write((int) ((v & 0x7f) | 0x80));
            v >>>= 7;
        }
        out.write((int) v);
    }

    private static long zigzag(int v) {
        return ((v << 1) ^ (v >> 31)) & 0xffffffffL;
    }

    /** An edit of ranges {way, from, to}; to -1 is the way's end. */
    private static EditStore.Edit edit(int id, int limit, long... triples) {
        int n = triples.length / 3;
        long[] ways = new long[n];
        int[] from = new int[n];
        int[] to = new int[n];
        for (int i = 0; i < n; i++) {
            ways[i] = triples[3 * i];
            from[i] = (int) triples[3 * i + 1];
            to[i] = (int) triples[3 * i + 2];
        }
        return new EditStore.Edit(id, id, ways, from, to, "Road", 60, limit, 20261201);
    }

    private static final class Fake implements EditHealth.Source {
        final String name;
        final OsmLimits map;
        final Throwable fault;
        int opened;

        Fake(String name, OsmLimits map, Throwable fault) {
            this.name = name;
            this.map = map;
            this.fault = fault;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public OsmLimits open() throws IOException {
            opened++;
            if (fault instanceof IOException) {
                throw (IOException) fault;
            }
            if (fault instanceof RuntimeException) {
                throw (RuntimeException) fault;
            }
            if (fault instanceof Error) {
                throw (Error) fault;
            }
            return map;
        }
    }

    private static EditHealth.Answer judge(OsmLimits shown, EditStore.Edit e, EditHealth.Source... others) {
        return EditHealth.judge(shown, Arrays.asList(e), Arrays.asList(others))[0];
    }

    private static void states() throws Exception {
        OsmLimits shown = map(10, 500, 20, 200);
        eq(EditHealth.WORKING, judge(shown, edit(1, 50, 10, 0, -1)).state);
        eq(EditHealth.WORKING, judge(shown, edit(1, 50, 10, 0, 500, 20, 0, 200)).state);
        // Within ALIGN_M, and cut points that moved: a range inside a way that has no cut there still works
        eq(EditHealth.WORKING, judge(shown, edit(1, 50, 20, 0, 214)).state);
        eq(EditHealth.WORKING, judge(shown, edit(1, 50, 10, 123, 321)).state);
        check(Corrections.status(shown, edit(1, 50, 10, 123, 321)) == Corrections.PARTLY_CHANGED, "the old rule is unchanged");
        eq(EditHealth.PARTLY, judge(shown, edit(1, 50, 20, 0, 400)).state);
        eq(EditHealth.PARTLY, judge(shown, edit(1, 50, 10, 0, -1, 30, 0, -1)).state);
        eq(EditHealth.NOT_WORKING, judge(shown, edit(1, 50, 30, 0, -1, 40, 0, 90)).state);
        eq(EditHealth.NOT_WORKING, judge(shown, edit(1, 50, 20, 300, 400)).state);
        eq(EditHealth.NOT_WORKING, judge(shown, edit(1, 50, 20, 300, -1)).state);
        EditHealth.Answer elsewhere = judge(shown, edit(1, 50, 30, 0, -1), new Fake("Peninsular Malaysia", map(30, 100), null));
        eq(EditHealth.OTHER_MAP, elsewhere.state);
        eq("Peninsular Malaysia", elsewhere.where);
        eq(EditHealth.OTHER_MAP, judge(shown, edit(1, 50, 10, 0, -1, 30, 0, -1), new Fake("B", map(30, 100), null)).state);
        eq(EditHealth.OTHER_MAP, judge(shown, edit(1, 50, 20, 0, 400), new Fake("B", map(20, 400), null)).state);
        eq(EditHealth.PARTLY, judge(shown, edit(1, 50, 20, 0, 600), new Fake("B", map(20, 400), null)).state);
        eq(EditHealth.PARTLY, judge(shown, edit(1, 50, 30, 0, 600), new Fake("B", map(30, 400), null)).state);
    }

    private static void otherMaps() throws Exception {
        OsmLimits shown = map(10, 500);
        Fake a = new Fake("A", map(30, 100), null);
        eq(EditHealth.WORKING, judge(shown, edit(1, 50, 10, 0, -1), a).state);
        eq(0, a.opened);
        Fake b = new Fake("B", map(40, 100), null);
        EditHealth.Answer[] two = EditHealth.judge(shown, Arrays.asList(edit(1, 50, 30, 0, -1), edit(2, 50, 30, 0, 90)), Arrays.<EditHealth.Source>asList(a, b));
        eq(EditHealth.OTHER_MAP, two[0].state);
        eq(EditHealth.OTHER_MAP, two[1].state);
        eq(1, a.opened);
        eq(0, b.opened);
        Throwable[] faults = {new IOException("x"), new IllegalStateException("x"), new OutOfMemoryError("x"), null};
        for (Throwable fault : faults) {
            Fake bad = new Fake("Bad", null, fault);
            eq(EditHealth.UNKNOWN, judge(shown, edit(1, 50, 30, 0, -1), bad).state);
            // A later map that has it all still answers
            eq(EditHealth.OTHER_MAP, judge(shown, edit(1, 50, 30, 0, -1), bad, a).state);
        }
    }

    private static void texts() {
        eq("Partly working: part of this road was redrawn in the map, so your limit covers only some of it.", EditHealth.text(new EditHealth.Answer(EditHealth.PARTLY, ""), true));
        String gone = "Not working: not in any map on this device. Removed a map? Download it again. Road redrawn? ";
        eq(gone + "Set it with Find road.", EditHealth.text(new EditHealth.Answer(EditHealth.NOT_WORKING, ""), true));
        eq(gone + "Set it again on the map.", EditHealth.text(new EditHealth.Answer(EditHealth.NOT_WORKING, ""), false));
        eq("On another map: Peninsular Malaysia.", EditHealth.text(new EditHealth.Answer(EditHealth.OTHER_MAP, "Peninsular Malaysia"), true));
        eq("Checking your other maps...", EditHealth.text(new EditHealth.Answer(EditHealth.CHECKING, ""), true));
        eq("Could not check your other maps.", EditHealth.text(new EditHealth.Answer(EditHealth.UNKNOWN, ""), true));
        eq(null, EditHealth.text(new EditHealth.Answer(EditHealth.WORKING, ""), true));
        eq(null, EditHealth.text(null, true));
        for (int state = 0; state <= EditHealth.UNKNOWN; state++) {
            for (boolean named : new boolean[] {true, false}) {
                String t = EditHealth.text(new EditHealth.Answer(state, "A"), named);
                check(t == null || !t.toLowerCase(java.util.Locale.ROOT).matches(".*(remove this|then remove|remove it|remove the edit).*"), "no text advises removing an edit: " + t);
            }
            check(EditHealth.problem(state) == (state == EditHealth.PARTLY || state == EditHealth.NOT_WORKING), "problem " + state);
        }
        eq(EditHealth.BUTTON_MAP, EditHealth.button(null, true));
        eq(EditHealth.BUTTON_MAP, EditHealth.button(new EditHealth.Answer(EditHealth.WORKING, ""), true));
        eq(EditHealth.BUTTON_MAP, EditHealth.button(new EditHealth.Answer(EditHealth.PARTLY, ""), true));
        eq(EditHealth.BUTTON_FIND, EditHealth.button(new EditHealth.Answer(EditHealth.NOT_WORKING, ""), true));
        eq(EditHealth.BUTTON_NONE, EditHealth.button(new EditHealth.Answer(EditHealth.NOT_WORKING, ""), false));
        for (int state : new int[] {EditHealth.OTHER_MAP, EditHealth.CHECKING, EditHealth.UNKNOWN}) {
            eq(EditHealth.BUTTON_NONE, EditHealth.button(new EditHealth.Answer(state, ""), true));
        }
    }

    /** Runs what the checker posts only when the test says. */
    private static final class Queue implements EditHealth.Checker.Threads {
        final List<Runnable> back = new ArrayList<>();
        final List<Runnable> front = new ArrayList<>();

        @Override
        public void background(Runnable r) {
            back.add(r);
        }

        @Override
        public void main(Runnable r) {
            front.add(r);
        }

        static void drain(List<Runnable> list) {
            while (!list.isEmpty()) {
                list.remove(0).run();
            }
        }
    }

    private static void checker() throws Exception {
        OsmLimits shown = map(10, 500);
        Queue q = new Queue();
        EditHealth.Checker c = new EditHealth.Checker(q);
        Fake other = new Fake("B", map(30, 100), null);
        EditHealth.Others others = () -> Arrays.<EditHealth.Source>asList(other);
        final int[] told = {0};
        Runnable changed = () -> told[0]++;
        EditStore.Edit good = edit(1, 50, 10, 0, -1);
        EditStore.Edit away = edit(2, 50, 30, 0, -1);
        List<EditStore.Edit> list = new ArrayList<>(Arrays.asList(good, away));
        c.check(shown, "p", list, others, changed);
        eq(null, c.answer(away, "p"));
        list.clear();
        eq(0, other.opened);
        q.back.remove(0).run();
        check(q.front.size() == 2, "the first answers, then the others' answers: " + q.front.size());
        q.front.remove(0).run();
        eq(EditHealth.WORKING, c.answer(good, "p").state);
        eq(EditHealth.CHECKING, c.answer(away, "p").state);
        Queue.drain(q.front);
        eq(EditHealth.OTHER_MAP, c.answer(away, "p").state);
        eq(2, told[0]);
        // A limit change does not recheck; another shown map does
        c.check(shown, "p", Arrays.asList(good, edit(2, 80, 30, 0, -1)), others, changed);
        check(q.back.isEmpty(), "a limit change does not recheck");
        eq(null, c.answer(away, "other map"));
        // A late run is ignored
        c.invalidate();
        c.check(shown, "p", Arrays.asList(away), others, changed);
        Runnable old = q.back.remove(0);
        old.run();
        c.invalidate();
        int before = told[0];
        Queue.drain(q.front);
        eq(null, c.answer(away, "p"));
        eq(before, told[0]);
        // A run that has not started when it is replaced loads nothing
        c.check(shown, "p", Arrays.asList(away), others, changed);
        c.invalidate();
        int opened = other.opened;
        Queue.drain(q.back);
        eq(opened, other.opened);
        // An edit added while a run is out: the new run answers the older pending one too
        c.check(shown, "p", Arrays.asList(away), others, changed);
        q.back.remove(0).run();
        q.front.remove(0).run();
        c.check(shown, "p", Arrays.asList(away, good), others, changed);
        Queue.drain(q.front);
        Queue.drain(q.back);
        Queue.drain(q.front);
        eq(EditHealth.OTHER_MAP, c.answer(away, "p").state);
        eq(EditHealth.WORKING, c.answer(good, "p").state);
    }

    private static void order() {
        List<String> alpha = Arrays.asList("A", "B", "C");
        Map<String, Integer> problems = new HashMap<>();
        eq(alpha, EditHealth.order(alpha, problems, new ArrayList<String>(), true));
        eq(null, EditHealth.summary(0));
        eq("1 edit needs attention", EditHealth.summary(1));
        eq("2 edits need attention", EditHealth.summary(2));
        problems.put("C", 2);
        eq(Arrays.asList("C", "A", "B"), EditHealth.order(alpha, problems, alpha, true));
        eq(alpha, EditHealth.order(alpha, problems, alpha, false));
        eq(Arrays.asList("C", "B", "D"), EditHealth.order(Arrays.asList("B", "C", "D"), problems, Arrays.asList("C", "B"), false));
        check(EditHealth.resort(false, new LinkedHashSet<>(alpha), new LinkedHashSet<>(alpha)), "untouched: move");
        check(!EditHealth.resort(true, new LinkedHashSet<>(alpha), new LinkedHashSet<>(alpha)), "touched: answers move nothing");
        check(EditHealth.resort(true, new LinkedHashSet<>(alpha), new LinkedHashSet<>(Arrays.asList("A"))), "an edit removed or re-made: at once");
    }

    private static void reload() {
        PackMeta sg = pack("sg", 20261201, 1, 1, 4);
        String stamp = EditHealth.stamp(sg);
        eq(null, EditHealth.reloadTo("sg", stamp, Arrays.asList(sg), "my-peninsular"));
        eq("sg", EditHealth.reloadTo("sg", stamp, Arrays.asList(pack("sg", 20261220, 1, 1, 4)), "sg"));
        eq("my-peninsular", EditHealth.reloadTo("sg", stamp, new ArrayList<PackMeta>(), "my-peninsular"));
        eq(null, EditHealth.reloadTo("sg", stamp, new ArrayList<PackMeta>(), "sg"));
        PackMeta bundled = PackMeta.bundled(20261201, 1, 1);
        eq(null, EditHealth.reloadTo(PackMeta.BUNDLED_ID, EditHealth.stamp(bundled), Arrays.asList(PackMeta.bundled(20261202, 2, 2)), "sg"));
        eq("sg", EditHealth.reloadTo(PackMeta.BUNDLED_ID, EditHealth.stamp(bundled), Arrays.asList(sg), "sg"));
    }

    private static void contrasts() {
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            int fill = Theme.pillFill(1);
            check(PowerColour.contrast(Theme.pageInk, fill) >= 4.5, "reason text, night " + night);
            check(PowerColour.contrast(Theme.warnInk, fill) >= 3, "icon on the tint, night " + night);
            check(PowerColour.contrast(Theme.warnInk, Theme.surface) >= 3, "edge on the card, night " + night);
            check(PowerColour.contrast(Theme.warnInk, Theme.pageBg) >= 3, "edge on the page, night " + night);
        }
        Theme.apply(false);
    }

    private static void editorWiring() throws Exception {
        String list = code("EditsList");
        check(!list.contains("road changed"), "the old note is gone");
        check(!list.contains("Corrections.status("), "rows do not ask the old rule");
        check(list.contains("Ui.warningIcon(") && list.contains("Theme.pillFill(1)") && list.contains("Theme.warnInk"), "highlight: tint, edge and icon");
        check(list.contains("setBackground(null)"), "a recycled row is cleared");
        check(!list.contains("setMaxLines") && !list.contains("setEllipsize"), "the reason is never cut");
        check(list.contains("EditHealth.summary(") && list.contains("EditHealth.order("), "summary and order");
        String screen = code("CorrectionsActivity");
        check(screen.contains("MapCache.addListener(mapListener)") && screen.contains("MapCache.removeListener(mapListener)"), "listens and stops listening");
        check(screen.indexOf("MapCache.removeListener(mapListener)") > screen.indexOf("protected void onDestroy()"), "in onDestroy");
        check(screen.contains("list.opened()"), "problem groups first when the list is opened");
        check(screen.contains("health.invalidate()") && screen.contains("EditHealth.toShow("), "R24");
        check(screen.contains("EditHealth.sources(store, shownId, bundled, "), "other maps: every download and the bundled one");
    }

    private static void many() throws Exception {
        OsmLimits shown;
        try (InputStream in = Files.newInputStream(probeDir.resolve("res/raw/limits.bin"))) {
            shown = OsmLimits.load(in);
        }
        List<EditStore.Edit> edits = new ArrayList<>();
        for (int i = 0; i < EditStore.MAX_EDITS; i++) {
            long way = shown.wayOf((int) ((long) i * (shown.recordCount() - 1) / EditStore.MAX_EDITS));
            // One in ten names a way no map has, so the other maps are read
            edits.add(edit(i + 1, 50, i % 10 == 0 ? Long.MAX_VALUE - i : way, 0, i % 3 == 0 ? -1 : 20));
        }
        final OsmLimits other = shown;
        long start = System.nanoTime();
        EditHealth.Answer[] answers = EditHealth.judge(shown, edits, Arrays.<EditHealth.Source>asList(new Fake("B", other, null)));
        long ms = (System.nanoTime() - start) / 1_000_000;
        System.out.println("     2,000 edits on " + shown.recordCount() + " records: " + ms + " ms");
        eq(EditStore.MAX_EDITS, answers.length);
        eq(EditHealth.NOT_WORKING, answers[0].state);
        eq(EditHealth.WORKING, answers[3].state);
        check(ms < 1000, "took " + ms + " ms");
        check(code("CorrectionsActivity").contains("new Thread(r).start()"), "off the UI thread");
    }

    /** Maps as the screen gives them, reading the pack folders the way MapCache does. */
    private static final class Disk implements EditHealth.Maps {
        final PackStore store;
        final List<String> loaded = new ArrayList<>();
        OsmLimits held;
        String heldId;
        boolean room = true;
        long asked;

        Disk(PackStore store) {
            this.store = store;
        }

        @Override
        public OsmLimits held(String id) {
            return id.equals(heldId) ? held : null;
        }

        @Override
        public long limitsBytes(String id) {
            return PackMeta.BUNDLED_ID.equals(id) ? 1000 : new java.io.File(store.packDir(id), PackStore.FILE_LIMITS).length();
        }

        @Override
        public boolean roomFor(long bytes) {
            asked = bytes;
            return room;
        }

        @Override
        public OsmLimits load(String id) throws IOException {
            loaded.add(id);
            if (PackMeta.BUNDLED_ID.equals(id)) {
                return map(90, 100);
            }
            try (InputStream in = new java.io.FileInputStream(new java.io.File(store.packDir(id), PackStore.FILE_LIMITS))) {
                return OsmLimits.load(in);
            }
        }
    }

    /** A map file of one road, way 1000, the bytes of {@link #map}. */
    private static byte[] roadFile() throws IOException {
        lastFile = null;
        map(1000, 100);
        return lastFile;
    }

    private static void write(java.io.File dir, String name, byte[] bytes) throws IOException {
        dir.mkdirs();
        Files.write(new java.io.File(dir, name).toPath(), bytes);
    }

    private static int stateWith(Disk disk, String shownId) throws IOException {
        return EditHealth.judge(map(10, 500), Arrays.asList(edit(1, 50, 1000, 0, -1)),
                EditHealth.sources(disk.store, shownId, PackMeta.bundled(20261220, 1, 1), disk))[0].state;
    }

    private static void damagedPacks() throws Exception {
        java.io.File files = Files.createTempDirectory("zhl-111-packs").toFile();
        try {
            PackStore store = PackStore.open(files);
            java.io.File dir = store.packDir("sg");
            byte[] json = "{\"id\":\"sg\",\"name\":\"Singapore\",\"dataDate\":20261220}".getBytes(StandardCharsets.UTF_8);
            byte[] road = roadFile();
            // Leftovers of an unfinished install are not packs
            write(new java.io.File(store.root(), ".tmp/au-vic.stage"), PackStore.FILE_PACK_JSON, json);
            write(new java.io.File(store.root(), ".tmp"), "au-nsw.zip.part", json);
            eq(EditHealth.NOT_WORKING, stateWith(new Disk(store), PackMeta.BUNDLED_ID));
            String[] whole = {PackStore.FILE_PACK_JSON, PackStore.FILE_LIMITS, PackStore.FILE_CAMERAS, PackStore.FILE_MAPBG};
            for (String damage : new String[] {"", "cut pack.json", "no pack.json", "no cameras.bin", "no limits.bin", "cut limits.bin"}) {
                PackStore.deleteTree(dir);
                for (String f : whole) {
                    write(dir, f, f.equals(PackStore.FILE_PACK_JSON) ? json : road);
                }
                if (damage.startsWith("cut ")) {
                    java.io.File f = new java.io.File(dir, damage.substring(4));
                    byte[] all = Files.readAllBytes(f.toPath());
                    Files.write(f.toPath(), Arrays.copyOf(all, all.length / 2));
                } else if (damage.startsWith("no ")) {
                    check(new java.io.File(dir, damage.substring(3)).delete(), damage);
                }
                eq(damage + " " + (damage.isEmpty() ? EditHealth.OTHER_MAP : EditHealth.UNKNOWN), damage + " " + stateWith(new Disk(store), PackMeta.BUNDLED_ID));
            }
        } finally {
            PackStore.deleteTree(files);
        }
    }

    private static void memory() throws Exception {
        long mb = 1024 * 1024;
        // 256 MB limit, 156 MB in use: 100 MB free
        String allocated = String.valueOf(400 * mb);
        String freed = String.valueOf(244 * mb);
        check(PackStore.roomFor(256, allocated, freed, 100 * mb / 6), "exactly 6 times");
        check(!PackStore.roomFor(256, allocated, freed, 100 * mb / 6 + 1), "one byte more");
        check(!PackStore.roomFor(256, null, freed, 1) && !PackStore.roomFor(256, "x", "y", 1), "unreadable figures: no room");
        java.io.File files = Files.createTempDirectory("zhl-111-room").toFile();
        try {
            Disk disk = new Disk(PackStore.open(files));
            disk.room = false;
            eq(EditHealth.UNKNOWN, stateWith(disk, "sg"));
            eq(0, disk.loaded.size());
            eq(1000L, disk.asked);
            // A map already held needs no room and is not loaded again
            disk.held = map(1000, 100);
            disk.heldId = PackMeta.BUNDLED_ID;
            eq(EditHealth.OTHER_MAP, stateWith(disk, "sg"));
            eq(0, disk.loaded.size());
        } finally {
            PackStore.deleteTree(files);
        }
        SourcePins pins = new SourcePins(probeDir);
        pins.times("CorrectionsActivity", "return PackStore.roomFor(((ActivityManager) getSystemService(Context.ACTIVITY_SERVICE)).getMemoryClass(), "
                + "Debug.getRuntimeStat(\"art.gc.bytes-allocated\"), Debug.getRuntimeStat(\"art.gc.bytes-freed\"), bytes);", 1);
        pins.times("CorrectionsActivity", "return MapCache.held(id);", 1);
        pins.times("CorrectionsActivity", "return MapCache.limitsBytes(app, id);", 1);
        pins.times("CorrectionsActivity", "return MapCache.limitsOf(app, id);", 1);
    }

    private static void switchClears() throws Exception {
        SourcePins pins = new SourcePins(probeDir);
        pins.same("UpdateCard", "void sync()", "{ boolean now = prefs.testBuilds(); if (now == tests) { return; } tests = now; "
                + "cancelRunning(); latest = null; readyApk = null; message = null; render(); }");
        pins.same("UpdateCard", "private void cancelRunning()", "{ if (!checking && !downloading) { return; } RUNS.cancel(); "
                + "if (cancelFlag != null) { cancelFlag.set(true); } checking = false; downloading = false; cancelFlag = null; message = null; }");
        check(pins.body("SettingsActivity", "private void onStoredChange()", 1).startsWith("{if(updateCard!=null){updateCard.sync();}"),
                "every stored change reaches the card first");
    }

    private static void rechecked() throws Exception {
        OsmLimits shown = map(10, 500);
        Queue q = new Queue();
        EditHealth.Checker c = new EditHealth.Checker(q);
        EditHealth.Others none = () -> new ArrayList<EditHealth.Source>();
        EditStore.Edit gone = edit(1, 50, 30, 0, -1);
        EditStore.Edit again = edit(2, 50, 10, 0, -1);
        c.check(shown, "p", Arrays.asList(gone), none, () -> { });
        Queue.drain(q.back);
        Queue.drain(q.front);
        eq(EditHealth.NOT_WORKING, c.answer(gone, "p").state);
        // Removed and set again: the new edit has no answer until it is checked
        eq(null, c.answer(again, "p"));
        c.check(shown, "p", Arrays.asList(again), none, () -> { });
        Queue.drain(q.back);
        Queue.drain(q.front);
        eq(EditHealth.WORKING, c.answer(again, "p").state);
        SourcePins pins = new SourcePins(probeDir);
        pins.same("CorrectionsActivity", "public void changed()", "{ if (!edits.saveFailed()) { prefs.editsChanged(); } refreshNotice(); undoShow.changed(); refreshUndo(); "
                + "if (corrections != null) { refreshEdited(); editor.refresh(); checkEdits(); list.refresh(); search.refresh(); } }");
        pins.times("CorrectionsActivity", "health.check(map, String.valueOf(shownId), edits.all(), ", 1);
        pins.times("EditsList", "if (corrections.edits().remove(e)) { host.changed(); }", 1);
    }

    private static void wholeChangelog() throws Exception {
        List<Changelog.Entry> all = Changelog.parse(src("res/raw/changelog.txt"));
        for (String seen : new String[] {"1.0.0", "1.1.0", "1.1.1"}) {
            List<Changelog.Entry> shown = Changelog.since(all, seen, "1.1.2");
            eq(1, shown.size());
            eq("1.1.2", shown.get(0).version);
            eq(13, shown.get(0).lines.get(0).size());
            eq(7, shown.get(0).lines.get(1).size());
            eq(11, shown.get(0).lines.get(2).size());
        }
        eq("1.0.0", all.get(2).version);
    }

    private static void release() throws Exception {
        String[] groups = {"Members of the Zeekr 7X SG WhatsApp group", "Members of Zeekr Owners Community Malaysia (ZOCM)"};
        String notice = src("../NOTICE");
        String readme = src("../README.md");
        for (String g : groups) {
            check(AboutCredits.all().contains(g), "About names " + g);
            check(notice.contains(g), "NOTICE names " + g);
            check(readme.contains(g), "README names " + g);
        }
        check(AboutCredits.all().contains("Community feedback and ideas") && notice.contains("Community feedback and ideas")
                && readme.contains("Community feedback and ideas"), "the heading");
        check(src("version.properties").contains("versionName=1.1.3"), "version");
        String log = src("res/raw/changelog.txt");
        check(log.startsWith("## 1.1.3\nIn brief: "), "the changelog's top");
        String top = log.substring(log.indexOf("## 1.1.2\nIn brief: "), log.indexOf("## 1.0.0"));
        check(top.split("\n")[2].equals("New"), "the 1.1.2 entry");
        for (String word : new String[] {"Test builds", "Peninsular Malaysia", "20 Dec 2026", "Fixed", "Zeekr 7X SG WhatsApp group", "ZOCM", "road changed",
                "- What's new: every version now starts with a short summary.", "- Home, Speed limit card: also says whether the app may use the internet.",
                "- Home, HUD card: \"Navigation view\" on or off, instead of \"Navigation\"."}) {
            check(top.contains(word), "1.1.2 says " + word);
        }
    }
}
