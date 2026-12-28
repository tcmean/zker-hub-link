package com.zkerhub.link.app;

import android.view.View;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Plain-JVM tests for A7, the owner's speed-limit corrections (DECISIONS S66, S68; refuter-87 K66 to K80 except K78, the
 * average-speed zones, which are not in this build). The map data comes from the real limits.bin or from small fixtures run
 * through the real encoder (node on PATH). The Android classes are stubs that throw here, so the parts that need a device
 * (the draw time and heap K67, the pinch K70, the edits list scroll K80, the keyboard in K76) are listed as not run.
 */
public final class CorrectionsTests {
    private static final double LAT0 = 1.3;
    private static final double LON0 = 103.8;
    private static final double M_PER_DEG = 111195;
    private static final double PIE_LAT = 1.3393659;
    private static final double PIE_LON = 103.6799249;

    private static Path probeDir;
    private static Path work;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();
    private static OsmLimits real;

    private interface Body {
        void run() throws Exception;
    }

    private static final class Clock implements DriveController.Clock {
        long t = 1000;

        @Override
        public long now() {
            return t;
        }
    }

    private static final class Chimes implements DriveController.ChimeSink {
        int plays;
        int cancels;

        @Override
        public void play(int volumePct, long lengthMs) {
            plays++;
        }

        @Override
        public void cancel() {
            cancels++;
        }
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        work = Files.createTempDirectory("corrections-tests");
        passed = 0;
        failures.clear();
        try {
            run("K71 limits: only 5 to 160 in steps of 5; the values live in a non-UI store", CorrectionsTests::limitValues);
            run("K71 limits: the 2001st edit is refused, a change of an existing edit is not", CorrectionsTests::editCap);
            run("K72 store: written to a temp file and renamed; a crash before the rename leaves the old file whole", CorrectionsTests::atomicWrite);
            run("K72 store: a cut-off or damaged file gives an empty store, keeps the backup and does not crash", CorrectionsTests::damagedFile);
            run("K72 store: unknown versions and duplicate way ids are handled; a stale temp file is ignored", CorrectionsTests::oddFiles);
            run("A7-5 store: Undo of the last change survives a restart", CorrectionsTests::undoSurvives);
            run("R16 store: a corrections file saved in either earlier format loads unchanged whatever map is given", CorrectionsTests::savedFileAnyMap);
            run("K73 lookup: an edit is found by way id in constant time", CorrectionsTests::constantLookup);
            run("K73 drive: an edit while ON is re-evaluated by S26 #26 with no extra chime; removing it restores the OSM limit", CorrectionsTests::liveEdit);
            run("K73 drive: the edited limit reaches the rail, the HUD sign and the warning, and a school-zone cap stays", CorrectionsTests::driveShows);
            run("K74 zone: an edit never applies inside a school-zone piece, and applies elsewhere on the same way", CorrectionsTests::schoolZone);
            run("K74 direction: an edit applies in both directions of the stretch", CorrectionsTests::bothDirections);
            run("K75 data update: a partly removed stretch is partly 'road changed'; a new stretch id alone orphans nothing", CorrectionsTests::orphans);
            run("S125d edits: an edit on a road that is now no limit shows as changed, and Show on map opens nothing", CorrectionsTests::noLimitEdit);
            run("K76 search: a file with no road names turns it off; unnamed ways are left out", CorrectionsTests::searchOff);
            run("K76 search: Malay and Chinese names, any case, partial words; results are capped", CorrectionsTests::searchMatches);
            run("K66 map: geometry is built once, off the main thread, into float arrays; coarser levels are smaller", CorrectionsTests::geometryBuilt);
            run("K66 map: one draw call per colour per level, none for an empty colour; onDraw makes no objects", CorrectionsTests::drawCalls);
            run("S130 map: only the roads on the screen are drawn, at every level, and none that show are left out; the counts are logged", CorrectionsTests::mapCulling);
            run("S131 map: no frame draws more than the segment budget at fit, 100 km, 20 km, 17 km, 5 km, 1 km and 200 m in four cities at 2374x1216 and 1920x720, nor in a walk of 1,500 pans and zooms; the counts are logged", CorrectionsTests::mapBudget);
            run("S131 map: over the budget a frame goes to a thinner tier of the same level, and back when there is room", CorrectionsTests::mapTiers);
            run("S131 map: roads of 6 px or more lost at fit, 100 km, 20 km and 17 km in four cities are within the limits, and no more than 0.9.0 loses when nothing is thinned; none of 96 px", CorrectionsTests::mapRoadsKept);
            run("S138 map: a thinned frame drawn again keeps its tier and its budget, over a walk of zooms", CorrectionsTests::mapTierHeld);
            run("S131 map: the ten longest roads are drawn along their whole length at the fit view", CorrectionsTests::mapContinuity);
            run("S131 map: a pan never changes the level, and a zoom that wobbles on a limit does not flip it", CorrectionsTests::mapLevelStable);
            run("S131 map: the frame's box is the screen and a stroke width, and onDraw uses it with the theme's budget", CorrectionsTests::mapCullBox);
            run("S131 map: the selection and the edits are the roads' whole shape, not the level's", CorrectionsTests::mapEditsFullDetail);
            run("S131 map: random frames at every level lose no segment that shows, stroke width counted", CorrectionsTests::mapCullExact);
            run("S130 map: a finger down draws the roads with a cheap paint, release draws the normal one", CorrectionsTests::cheapPaint);
            run("K68 map: no frame loop, no animator and no timer in the map or the corrections screen", CorrectionsTests::noFrameLoop);
            run("K69 tap: the grid finds the stretch within the tap radius at every zoom; a flyover gives candidates; the sea gives none", CorrectionsTests::taps);
            run("K77 mark: 'edited' is 4.5:1 on the sign by day, night and on the HUD, and the HUD box does not change", CorrectionsTests::editedMark);
            run("K79 bars: the screen paints its bars through RailWindow; no keep-screen-on anywhere; the gate lists it", CorrectionsTests::barsAndGate);
            run("K79 colours: every limit colour is at least 3:1 on the map in day and night", CorrectionsTests::mapColours);
            run("S83 zone: a stretch with school-zone pieces takes the edit, only the zone pieces stay capped; the map limit is the road's own", CorrectionsTests::mixedStretch);
            run("S83 backup: never overwritten while a damaged file is unresolved, over edits and restarts; restore or dismiss settles it", CorrectionsTests::backupHeld);
            run("S83 backup: the first damaged file kept is not replaced by a later one", CorrectionsTests::firstBadKept);
            run("S83 save: a failed save is flagged and shown, and the drive is not told", CorrectionsTests::saveFailedShown);
            run("S83 plant: a file with one changed digit fails its checksum", CorrectionsTests::checksumHolds);
            run("S83 plant: the temp file is renamed over the real one, never copied or written over it", CorrectionsTests::renameOnly);
            run("S83 plant: an edited limit is never also the default 50, on a way with no tag", CorrectionsTests::editedNotDefault);
            run("S83 plant: the drive reads the file again on a change; the screen tells the drive; the 'edited' text is drawn", CorrectionsTests::wiringHolds);
            run("S89a plant: a restored map view survives the first resize; without one the first resize fits the map", CorrectionsTests::restoredView);
            run("D-D dot: the you-are-here dot and halo are no limit band, edit, selection or accent colour, day and night, and show on the map", CorrectionsTests::dotColours);
            run("D-D fix: age from elapsedRealtime at arrival; shown 1 s short of 10 s, hidden at 10 s; a fix before the map is kept; provider off clears at once; no permission request", CorrectionsTests::freshness);
            run("D-D Me: pans and keeps the zoom, also to a fix outside the map; the dot uses the map projection", CorrectionsTests::centreOnMe);
            run("U6b Me: shows only with a fresh fix, one tap pans and keeps the zoom, a new fix never moves the view", CorrectionsTests::meBehaviour);
            run("U6b GPS and the 1 s timer run only for the Map tab of a screen in front", CorrectionsTests::positionOnMapOnly);
            run("D-D GPS: started once per resume, stopped on every pause; a fix before load is shown on load; the dot only with a fix", CorrectionsTests::gpsLifetime);
            run("D-D chips: 30 to 110 are valid limits; a chip sets the pending value only, Save writes it, the fill follows Undo", CorrectionsTests::quickChips);
            run("D-D legend: 8 bands, Edited and Selected, from Theme colours in day and night, on a card over the map", CorrectionsTests::legend);
            run("D-D zone: one sentence, no stepper and no chips for a school zone", CorrectionsTests::zoneText);
            run("D-D title, search hint and its own line, centred empty state", CorrectionsTests::titlesAndHints);
            run("D-D K68 as changed by U6: LocationFreshness holds the one Anim.Every of the screen, and no other class does", CorrectionsTests::oneFreshnessTimer);
            if (!failures.isEmpty()) {
                throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " corrections cases failed: " + failures);
            }
        } finally {
            deleteTree(work);
            check(!Files.exists(work), "the test folder " + work + " is removed");
        }
    }

    private static void deleteTree(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (java.util.stream.Stream<Path> walk = Files.walk(dir)) {
            List<Path> all = new ArrayList<>();
            walk.forEach(all::add);
            for (int i = all.size() - 1; i >= 0; i--) {
                Files.deleteIfExists(all.get(i));
            }
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   corrections " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL corrections " + name + ": " + t);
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

    private static String read(String relative) throws IOException {
        return new String(Files.readAllBytes(probeDir.resolve(relative)), StandardCharsets.UTF_8);
    }

    private static OsmLimits real() throws IOException {
        if (real == null) {
            try (java.io.InputStream in = Files.newInputStream(probeDir.resolve("res/raw/limits.bin"))) {
                real = OsmLimits.load(in);
            }
        }
        return real;
    }

    /* ------------------------------------------------------------------ fixtures */

    private static final class Road {
        final long id;
        final String name;
        final String limit;
        final String oneway;
        final double[][] xy;

        Road(long id, String name, String limit, String oneway, double[]... xy) {
            this.id = id;
            this.name = name;
            this.limit = limit;
            this.oneway = oneway;
            this.xy = xy;
        }
    }

    private static double[] p(double x, double y) {
        return new double[] {x, y};
    }

    private static double lat(double y) {
        return LAT0 + y / M_PER_DEG;
    }

    private static double lon(double x) {
        return LON0 + x / (M_PER_DEG * Math.cos(Math.toRadians(LAT0)));
    }

    private static byte[] fixtureBytes(String[] extra, Road... roads) throws Exception {
        StringBuilder json = new StringBuilder("{\"osm3s\":{\"timestamp_osm_base\":\"2026-11-03T12:00:00Z\"},\"elements\":[");
        for (int i = 0; i < roads.length; i++) {
            Road w = roads[i];
            json.append(i == 0 ? "" : ",").append("{\"type\":\"way\",\"id\":").append(w.id).append(",\"tags\":{\"highway\":\"primary\"");
            if (w.name != null) {
                json.append(",\"name\":\"").append(w.name).append('"');
            }
            if (w.limit != null) {
                json.append(",\"maxspeed\":\"").append(w.limit).append('"');
            }
            if (w.oneway != null) {
                json.append(",\"oneway\":\"").append(w.oneway).append('"');
            }
            json.append("},\"geometry\":[");
            for (int k = 0; k < w.xy.length; k++) {
                json.append(k == 0 ? "" : ",").append(String.format(Locale.ROOT, "{\"lat\":%.7f,\"lon\":%.7f}", lat(w.xy[k][1]), lon(w.xy[k][0])));
            }
            json.append("]}");
        }
        json.append("]}");
        Path in = Files.createTempFile(work, "roads", ".json");
        Path out = Files.createTempFile(work, "roads", ".bin");
        Files.write(in, json.toString().getBytes(StandardCharsets.UTF_8));
        Path script = probeDir.resolve("..").resolve("tools").resolve("osm-limits").resolve("build.mjs").normalize();
        List<String> cmd = new ArrayList<>(Arrays.asList("node", script.toString(), "--include-service", "--no-zones", "--from", in.toString(),
                "--out", out.toString()));
        cmd.addAll(Arrays.asList(extra));
        Process proc = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        java.io.ByteArrayOutputStream log = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = proc.getInputStream().read(buf)) > 0) {
            log.write(buf, 0, n);
        }
        check(proc.waitFor() == 0, "encoder failed: " + new String(log.toByteArray(), StandardCharsets.UTF_8));
        return Files.readAllBytes(out);
    }

    private static OsmLimits fixture(Road... roads) throws Exception {
        return OsmLimits.parse(fixtureBytes(new String[0], roads));
    }

    private static Road[] town() {
        return new Road[] {
            new Road(1, "Jalan Besar", "60", null, p(0, 0), p(100, 0)),
            new Road(2, "Jalan Besar", "60", null, p(100, 0), p(200, 0)),
            new Road(3, "Jalan Besar", "70", null, p(200, 0), p(300, 0)),
            new Road(4, null, "60", null, p(0, 50), p(100, 50)),
            new Road(5, "中山路", "50", null, p(0, 90), p(100, 90)),
            new Road(6, "Jalan Kayu Manis", "40", null, p(0, 130), p(100, 130)),
            new Road(7, "Jln Kayu Besar", "40", null, p(0, 170), p(100, 170)),
            new Road(8, "Café Road", "50", null, p(0, 210), p(100, 210)),
        };
    }

    private static EditStore store(File dir) {
        return new EditStore(new File(dir, "edits.txt"));
    }

    private static File tmpDir() throws IOException {
        return Files.createTempDirectory(work, "store").toFile();
    }

    /* ------------------------------------------------------------------ K71 */

    static void limitValues() throws Exception {
        eq(5, EditStore.MIN_KMH);
        eq(160, EditStore.MAX_KMH);
        for (int v : new int[] {-5, 0, 1, 4, 6, 7, 12, 99, 151, 161, 165, 200, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            check(!EditStore.valid(v), v + " must be refused");
        }
        for (int v = 5; v <= 160; v += 5) {
            check(EditStore.valid(v), v + " must be valid");
        }
        EditStore s = new EditStore();
        eq(EditStore.BAD_LIMIT, s.put("A", new long[] {1}, 60, 0, 20261104));
        eq(EditStore.BAD_LIMIT, s.put("A", new long[] {1}, 60, 4, 20261104));
        eq(EditStore.BAD_LIMIT, s.put("A", new long[] {1}, 60, 165, 20261104));
        eq(EditStore.BAD_LIMIT, s.put("A", new long[] {1}, 60, 62, 20261104));
        eq(EditStore.NO_WAYS, s.put("A", new long[0], 60, 70, 20261104));
        eq(0, s.size());
        eq(EditStore.OK, s.put("A", new long[] {1}, 60, 5, 20261104));
        eq(EditStore.OK, s.put("B", new long[] {2}, 60, 160, 20261104));
        eq(2, s.size());
        // The store is a non-UI class, so its numbers need no Theme entry
        check(read("test/com/zkerhub/link/readings/ProbeTests.java").contains("APP_NON_UI.put(\"EditStore\""), "EditStore is on the non-UI list");
    }

    static void editCap() throws Exception {
        EditStore s = new EditStore();
        for (int i = 0; i < EditStore.MAX_EDITS; i++) {
            eq(EditStore.OK, s.put("R" + i, new long[] {1000 + i}, 60, 70, 20261104));
        }
        eq(2000, s.size());
        eq(EditStore.FULL, s.put("one more", new long[] {99999}, 60, 70, 20261104));
        eq(2000, s.size());
        eq(null, s.forWay(99999));
        // Changing an edit that exists (setLimit, by its id) is not an extra edit
        eq(EditStore.OK, s.setLimit(s.forWay(1005), 90));
        eq(2000, s.size());
        eq(90, s.forWay(1005).limit);
        // Removing one makes room again
        check(s.remove(s.forWay(1000)), "remove");
        eq(EditStore.OK, s.put("one more", new long[] {99999}, 60, 70, 20261104));
        eq(2000, s.size());
    }

    /* ------------------------------------------------------------------ K72 */

    static void atomicWrite() throws Exception {
        File dir = tmpDir();
        EditStore s = store(dir);
        eq(EditStore.OK, s.put("A", new long[] {1, 2}, 60, 70, 20261104));
        File main = new File(dir, "edits.txt");
        check(main.isFile(), "the file exists after a change");
        check(!new File(dir, "edits.txt.tmp").exists(), "no temp file is left behind");
        byte[] before = Files.readAllBytes(main.toPath());
        // A crash between the temp write and the rename: the file on disk is still the old, whole one
        s.beforeRename = new Runnable() {
            @Override
            public void run() {
                throw new IllegalStateException("crash");
            }
        };
        eq(EditStore.SAVE_FAILED, s.put("B", new long[] {3}, 60, 80, 20261104));
        check(Arrays.equals(before, Files.readAllBytes(main.toPath())), "the old file is whole after a crash");
        EditStore again = store(dir);
        check(again.load(), "reloads fine");
        eq(1, again.size());
        eq(70, again.forWay(1).limit);
        s.beforeRename = null;
        check(s.save(), "the change that did not reach the file is saved by the next save");
        EditStore third = store(dir);
        check(third.load(), "reloads fine");
        eq(2, third.size());
        // The writer goes through a temp file and a rename
        String src = read("src/com/zkerhub/link/app/EditStore.java");
        check(src.contains("ATOMIC_MOVE") && src.contains(".tmp"), "temp file then atomic move");
    }

    static void damagedFile() throws Exception {
        File dir = tmpDir();
        EditStore s = store(dir);
        s.put("A", new long[] {1}, 60, 70, 20261104);
        s.put("B", new long[] {2}, 60, 80, 20261104);
        File main = new File(dir, "edits.txt");
        File backup = new File(dir, "edits.txt.bak");
        check(backup.isFile(), "the second save kept the first as a backup");
        byte[] backupBytes = Files.readAllBytes(backup.toPath());
        byte[] good = Files.readAllBytes(main.toPath());
        // Cut off in the middle
        Files.write(main.toPath(), Arrays.copyOf(good, good.length / 2));
        EditStore cut = store(dir);
        check(!cut.load(), "a cut-off file is reported");
        eq(0, cut.size());
        check(cut.damaged(), "damaged");
        check(cut.backupAvailable(), "the backup is still there");
        check(Arrays.equals(backupBytes, Files.readAllBytes(backup.toPath())), "loading leaves the backup alone");
        // Garbage, and an empty file
        for (byte[] bad : new byte[][] {"not an edits file\n".getBytes(StandardCharsets.UTF_8), new byte[0], new byte[] {0, 1, 2, (byte) 255}}) {
            Files.write(main.toPath(), bad);
            EditStore g = store(dir);
            check(!g.load(), "garbage is reported");
            eq(0, g.size());
        }
        // The first save after damage must not copy the damaged file over the backup, and keeps it for the owner
        Files.write(main.toPath(), Arrays.copyOf(good, good.length / 2));
        EditStore fresh = store(dir);
        fresh.load();
        eq(EditStore.OK, fresh.put("C", new long[] {9}, 60, 90, 20261104));
        check(Arrays.equals(backupBytes, Files.readAllBytes(backup.toPath())), "the backup is not overwritten by a damaged file");
        check(new File(dir, "edits.txt.bad").isFile(), "the damaged file is kept aside");
        EditStore back = store(dir);
        check(back.load(), "the new file is whole");
        eq(1, back.size());
        // Restoring the backup brings the earlier edit back
        main.delete();
        Files.write(main.toPath(), new byte[] {1});
        EditStore r = store(dir);
        r.load();
        check(r.restoreBackup(), "restore");
        check(r.forWay(1) != null, "the backup's edit is back");
    }

    static void oddFiles() throws Exception {
        File dir = tmpDir();
        EditStore s = store(dir);
        s.put("A", new long[] {1}, 60, 70, 20261104);
        File main = new File(dir, "edits.txt");
        String text = new String(Files.readAllBytes(main.toPath()), StandardCharsets.UTF_8);
        // An unknown version is not read as if it were ours, and is not lost
        String future = text.replaceFirst("^ZLE2", "ZLE9");
        Files.write(main.toPath(), future.getBytes(StandardCharsets.UTF_8));
        EditStore f = store(dir);
        check(!f.load(), "a newer version is not read");
        eq(0, f.size());
        f.put("Z", new long[] {7}, 50, 60, 20261104);
        check(new File(dir, "edits.txt.bad").isFile(), "the newer file was kept");
        // A stale temp file from an earlier crash never counts
        Files.write(new File(dir, "edits.txt.tmp").toPath(), "ZLE1\nE\t60\t150\t20261104\t5\tJunk\nEND\t1\t0\n".getBytes(StandardCharsets.UTF_8));
        EditStore t = store(dir);
        check(t.load(), "loads");
        eq(null, t.forWay(5));
        // Two edits naming one way are two edits (M10: told apart by id, never merged by range); the later made is found first
        EditStore d = new EditStore();
        eq(EditStore.OK, d.put("First", new long[] {1, 2, 3}, 60, 70, 20261104));
        eq(EditStore.OK, d.put("Second", new long[] {3, 4}, 60, 80, 20261104));
        eq(2, d.size());
        eq(80, d.forWay(3).limit);
        eq(70, d.forWay(1).limit);
        check(Arrays.equals(new long[] {1, 2, 3}, d.forWay(1).ways), "the first edit keeps way 3: " + Arrays.toString(d.forWay(1).ways));
        eq(EditStore.OK, d.put("Third", new long[] {1, 2, 3, 4}, 60, 90, 20261104));
        eq(3, d.size());
        // The same, read from a file
        File dir2 = tmpDir();
        EditStore w = store(dir2);
        w.put("First", new long[] {1, 2}, 60, 70, 20261104);
        String one = new String(Files.readAllBytes(new File(dir2, "edits.txt").toPath()), StandardCharsets.UTF_8);
        // A file from before ids has six fields to a line, not nine
        String line = one.split("\n")[1];
        for (int cut = 0; cut < 3; cut++) {
            line = line.substring(0, line.lastIndexOf("\t"));
        }
        String dup = line.replace("First", "Again").replace("\t70\t", "\t90\t");
        String body = "ZLE1\n" + line + "\n" + dup + "\n";
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        Files.write(new File(dir2, "edits.txt").toPath(), (body + "END\t2\t" + crc.getValue() + "\n").getBytes(StandardCharsets.UTF_8));
        EditStore r = store(dir2);
        check(r.load(), "duplicates load, each its own edit");
        eq(2, r.size());
        eq(90, r.forWay(1).limit);
        // Absurd limits in a file are refused
        String badLine = line.replace("\t70\t", "\t71\t");
        String body2 = "ZLE1\n" + badLine + "\n";
        crc = new java.util.zip.CRC32();
        crc.update(body2.getBytes(StandardCharsets.UTF_8));
        Files.write(new File(dir2, "edits.txt").toPath(), (body2 + "END\t1\t" + crc.getValue() + "\n").getBytes(StandardCharsets.UTF_8));
        EditStore a = store(dir2);
        check(!a.load(), "a limit of 71 in a file is damage");
        eq(0, a.size());
    }

    static void undoSurvives() throws Exception {
        File dir = tmpDir();
        EditStore s = store(dir);
        check(!s.canUndo(), "nothing to undo yet");
        s.put("Main", new long[] {1, 2}, 60, 70, 20261104);
        check(s.canUndo(), "an add can be undone");
        s.put("Main", new long[] {1, 2}, 60, 90, 20261104);
        EditStore restarted = store(dir);
        restarted.load();
        check(restarted.canUndo(), "the undo survives a restart");
        check(restarted.undoText().contains("Main"), "it says what it undoes: " + restarted.undoText());
        check(restarted.undo(), "undo");
        eq(70, restarted.forWay(1).limit);
        check(!restarted.canUndo(), "one level only");
        EditStore again = store(dir);
        again.load();
        eq(70, again.forWay(1).limit);
        // Undo of an add removes it; undo of a removal brings it back
        EditStore r = store(tmpDir());
        r.put("Road", new long[] {5}, 60, 80, 20261104);
        r.undo();
        eq(0, r.size());
        r.put("Road", new long[] {5}, 60, 80, 20261104);
        r.remove(r.forWay(5));
        eq(0, r.size());
        check(r.undo(), "undo the removal");
        eq(80, r.forWay(5).limit);
    }

    /* ------------------------------------------------------------------ K73 */

    static void constantLookup() throws Exception {
        EditStore s = new EditStore();
        for (int i = 0; i < EditStore.MAX_EDITS; i++) {
            s.put("R" + i, new long[] {10L * i, 10L * i + 1, 10L * i + 2, 10L * i + 3}, 60, 70, 20261104);
        }
        long start = System.nanoTime();
        int found = 0;
        for (int k = 0; k < 2_000_000; k++) {
            if (s.forWay(10L * (k % EditStore.MAX_EDITS) + 3) != null) {
                found++;
            }
        }
        long ms = (System.nanoTime() - start) / 1_000_000;
        eq(2_000_000, found);
        check(ms < 2000, "2 million lookups in 2000 edits took " + ms + " ms");
        eq(null, s.forWay(7));
    }

    private static CarInputs.Fix fix(double lat, double lon, double kmh) {
        return new CarInputs.Fix(lat, lon, 5, kmh / 3.6, 270);
    }

    private static DriveController.ChimeSink silent() {
        return new Chimes();
    }

    static void liveEdit() throws Exception {
        OsmLimits map = real();
        OsmLimits.Result at = map.lookup(PIE_LAT, PIE_LON, Double.NaN, 5);
        check(at != null && at.limitKmh == 80, "the PIE spot is 80: " + at);
        Clock clock = new Clock();
        Chimes chimes = new Chimes();
        Settings base = Settings.defaults().toBuilder().chimeOn(true).signBadge(true).build();
        DriveController c = new DriveController(map, clock, base, chimes);
        EditStore edits = new EditStore();
        c.setEdits(edits);
        c.start();
        c.onFix(fix(PIE_LAT, PIE_LON, 90));
        clock.t += 1000;
        c.tick();
        eq(Output.State.ON, c.last().state);
        int plays = chimes.plays;
        check(plays >= 1, "the warning chimed");
        // 110: the point is 110 and 90 <= 108, so the warning starts to fade (S26 #26), and nothing chimes
        edits.put("PIE", new long[] {at.wayId}, 80, 110, 20261104);
        c.editsChanged();
        eq(Output.State.FADING, c.last().state);
        eq(plays, chimes.plays);
        eq("110", c.state().osmText);
        check(c.state().osmEdited, "marked edited");
        // 85: the point is 85 and 90 is over it: the warning comes back at once, with no second chime
        edits.setLimit(edits.forWay(at.wayId), 85);
        c.editsChanged();
        eq(Output.State.ON, c.last().state);
        eq(plays, chimes.plays);
        eq("85", c.state().osmText);
        // Removing the edit gives the OSM limit back
        edits.remove(edits.forWay(at.wayId));
        c.editsChanged();
        eq("80", c.state().osmText);
        check(!c.state().osmEdited, "no longer marked");
        clock.t += 1000;
        c.onFix(fix(PIE_LAT, PIE_LON, 90));
        eq("80", c.state().osmText);
        eq(plays, chimes.plays);
    }

    static void driveShows() throws Exception {
        OsmLimits map = real();
        OsmLimits.Result at = map.lookup(PIE_LAT, PIE_LON, Double.NaN, 5);
        Clock clock = new Clock();
        DriveController c = new DriveController(map, clock, Settings.defaults().toBuilder().signBadge(true).build(), silent());
        EditStore edits = new EditStore();
        edits.put("PIE", new long[] {at.wayId}, 80, 100, 20261104);
        c.setEdits(edits);
        c.start();
        c.onFix(fix(PIE_LAT, PIE_LON, 90));
        RailState s = c.state();
        eq("100", s.osmText);
        eq("100", s.hudText);
        check(s.osmEdited && s.hudEdited, "both marked");
        check(!s.osmDefault && !s.hudDefault, "an edited limit is never the default 50");
        check(s.sign().edited, "the sign carries the mark, the same object for the rail and the HUD");
        // Over the edited limit, not the OSM one: 90 on a 100 road is no warning
        clock.t += 5000;
        c.tick();
        check(c.last().state != Output.State.ON, "90 is under the edited 100");
        // An edit on a different way changes nothing
        EditStore other = new EditStore();
        other.put("Elsewhere", new long[] {at.wayId + 1}, 80, 100, 20261104);
        DriveController d = new DriveController(map, new Clock(), Settings.defaults(), silent());
        d.setEdits(other);
        d.start();
        d.onFix(fix(PIE_LAT, PIE_LON, 90));
        eq("80", d.state().osmText);
        check(!d.state().osmEdited, "not marked");
    }

    /* ------------------------------------------------------------------ K74 */

    static void schoolZone() throws Exception {
        OsmLimits map = real();
        int clipped = 0;
        int sample = -1;
        for (int r = 0; r < map.recordCount(); r++) {
            if (map.clipped(r)) {
                clipped++;
                if (sample < 0) {
                    sample = r;
                }
            }
        }
        check(clipped > 20, "school-zone pieces found in the real file: " + clipped);
        long way = map.wayOf(sample);
        int zoneLimit = map.limitOf(sample);
        check(zoneLimit > 0 && zoneLimit <= 40, "a zone piece is at most 40: " + zoneLimit);
        EditStore edits = new EditStore();
        edits.put("Zone road", new long[] {way}, 60, 100, 20261104);
        OsmLimits.Result zone = new OsmLimits.Result(zoneLimit, false, way, 0, sample);
        eq(null, edits.applies(map, zone));
        // Another piece of the same way, outside the zone, is edited
        int outside = -1;
        for (int r = map.recordOfWay(way); r >= 0 && r < map.recordCount() && map.wayOf(r) == way; r++) {
            if (!map.clipped(r)) {
                outside = r;
            }
        }
        check(outside >= 0, "the way has a piece outside the zone");
        EditStore.Edit e = edits.applies(map, new OsmLimits.Result(map.limitOf(outside), false, way, 0, outside));
        check(e != null && e.limit == 100, "outside the zone the edit applies");
        // Corrections refuses to edit a stretch that is a school-zone piece
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch z = cor.stretchOf(sample);
        check(z.zoneRecords > 0, "the stretch holds zone pieces");
        // (The real file has no stretch of zone pieces alone, and mixedStretch covers the mixed ones)
        // A normal limit-40 road that is not a zone piece can be edited
        int plain = -1;
        for (int r = 0; r < map.recordCount() && plain < 0; r++) {
            if (map.limitOf(r) == 40 && !map.clipped(r)) {
                plain = r;
            }
        }
        check(plain >= 0 && !cor.stretchOf(plain).zone, "a plain 40 road is not a zone");
    }

    static void bothDirections() throws Exception {
        OsmLimits map = fixture(new Road(1, "Two Way", "60", null, p(0, 0), p(200, 0)),
                new Road(2, "One Way", "60", "yes", p(0, 100), p(200, 100)));
        EditStore edits = new EditStore();
        edits.put("Two Way", new long[] {1}, 60, 80, 20261104);
        edits.put("One Way", new long[] {2}, 60, 90, 20261104);
        for (double heading : new double[] {90, 270}) {
            OsmLimits.Result r = map.lookup(lat(0), lon(100), heading, 5);
            check(r != null && r.wayId == 1, "found way 1 at heading " + heading);
            EditStore.Edit e = edits.applies(map, r);
            check(e != null && e.limit == 80, "heading " + heading + " gets the edit");
        }
        OsmLimits.Result one = map.lookup(lat(100), lon(100), 90, 5);
        EditStore.Edit e = edits.applies(map, one);
        check(e != null && e.limit == 90, "the one-way road too");
    }

    /* ------------------------------------------------------------------ K75 */

    /** The bytes are written here by hand, as 1.1.0 and the builds before ids wrote them: no map update may move an edit. */
    static void savedFileAnyMap() throws Exception {
        File dir = tmpDir();
        String[] bodies = {
            "ZLE2\nE\t60\t70\t20261104\t1,2:15-240\tJalan Besar\t1\t1700000000000\nE\t0\t30\t20261105\t998\tOld Road\t2\t1700000000001\t20261201\n",
            "ZLE1\nE\t60\t70\t20261104\t1,2:15-240\tJalan Besar\nE\t0\t30\t20261105\t998\tOld Road\n"};
        List<OsmLimits> maps = Arrays.asList(fixture(town()), real(), null);
        for (String body : bodies) {
            java.util.zip.CRC32 crc = new java.util.zip.CRC32();
            crc.update(body.getBytes(StandardCharsets.UTF_8));
            byte[] saved = (body + "END\t2\t" + crc.getValue() + "\n").getBytes(StandardCharsets.UTF_8);
            File file = new File(dir, "edits-" + body.substring(0, 4) + ".txt");
            Files.write(file.toPath(), saved);
            for (OsmLimits map : maps) {
                EditStore store = new EditStore(file);
                check(store.load() && !store.damaged(), "the file loads");
                if (map != null) {
                    Corrections cor = new Corrections(map, store);
                    for (EditStore.Edit e : cor.edits().all()) {
                        Corrections.status(map, e);
                    }
                }
                List<EditStore.Edit> all = store.all();
                eq(2, all.size());
                EditStore.Edit first = all.get(0);
                EditStore.Edit second = all.get(1);
                eq("Jalan Besar", first.road);
                eq("[1, 2]", Arrays.toString(first.ways));
                eq("[0, 15]", Arrays.toString(first.from));
                eq("[" + EditStore.WHOLE + ", 240]", Arrays.toString(first.to));
                eq(60, first.original);
                eq(70, first.limit);
                eq(20261104, first.date);
                eq("Old Road", second.road);
                eq("[998]", Arrays.toString(second.ways));
                eq(30, second.limit);
                eq(body.startsWith("ZLE2") ? 20261201 : 20261105, second.changed);
                check(Arrays.equals(saved, Files.readAllBytes(file.toPath())), "reading does not rewrite the file");
            }
        }
    }

    static void orphans() throws Exception {
        OsmLimits now = fixture(town());
        Corrections cor = new Corrections(now, new EditStore());
        // The edit was made on ways 1, 2 and a way that is gone
        EditStore.Edit partly = new EditStore.Edit(new long[] {1, 2, 999}, "Jalan Besar", 60, 70, 20261104);
        eq(Corrections.PARTLY_CHANGED, Corrections.status(now, partly));
        EditStore.Edit gone = new EditStore.Edit(new long[] {998, 999}, "Old Road", 60, 70, 20261104);
        eq(Corrections.GONE, Corrections.status(now, gone));
        EditStore.Edit fine = new EditStore.Edit(new long[] {1, 2}, "Jalan Besar", 60, 70, 20261104);
        eq(Corrections.INTACT, Corrections.status(now, fine));
        // A data update that only regroups the stretches: way 2 now has another limit, so the stretch ids change
        OsmLimits regrouped = fixture(
                new Road(1, "Jalan Besar", "60", null, p(0, 0), p(100, 0)),
                new Road(2, "Jalan Besar", "50", null, p(100, 0), p(200, 0)),
                new Road(3, "Jalan Besar", "70", null, p(200, 0), p(300, 0)));
        check(now.stretchOf(now.recordOfWay(1)) == now.stretchOf(now.recordOfWay(2)), "one stretch before");
        check(regrouped.stretchOf(regrouped.recordOfWay(1)) != regrouped.stretchOf(regrouped.recordOfWay(2)), "two stretches after");
        eq(Corrections.INTACT, Corrections.status(regrouped, fine));
        // A way is removed from the update
        OsmLimits removed = fixture(new Road(1, "Jalan Besar", "60", null, p(0, 0), p(100, 0)));
        eq(Corrections.PARTLY_CHANGED, Corrections.status(removed, fine));
        // The remaining way is still edited by the drive, the gone one is not found at all
        EditStore edits = new EditStore();
        edits.put("Jalan Besar", new long[] {1, 2}, 60, 70, 20261104);
        OsmLimits.Result r = removed.lookup(lat(0), lon(50), Double.NaN, 5);
        check(edits.applies(removed, r) != null, "way 1 is still edited");
        eq(-1, removed.recordOfWay(2));
        eq(-1, removed.recordOfWay(0));
        eq(-1, removed.recordOfWay(Long.MAX_VALUE));
    }

    static void noLimitEdit() throws Exception {
        OsmLimits map = real();
        int quiet = map.recordOfWay(4585475L);
        check(quiet >= 0 && map.noLimit(quiet) && !map.editable(quiet), "way 4585475 is a no-limit remnant in the file");
        EditStore.Edit onQuiet = new EditStore.Edit(new long[] {4585475L}, "Quiet road", 60, 70, 20261104);
        eq(Corrections.GONE, Corrections.status(map, onQuiet));
        eq(-1, Corrections.recordOf(map, onQuiet));
        int tagged = -1;
        for (int r = 0; r < map.recordCount() && tagged < 0; r++) {
            if (!map.noLimit(r) && map.stretchOf(r) >= 0 && map.nameIndexOf(r) >= 0) {
                tagged = r;
            }
        }
        EditStore.Edit both = new EditStore.Edit(new long[] {4585475L, map.wayOf(tagged)}, "Mixed", 60, 70, 20261104);
        eq(Corrections.PARTLY_CHANGED, Corrections.status(map, both));
        eq(tagged, Corrections.recordOf(map, both));
        EditStore.Edit fine = new EditStore.Edit(new long[] {map.wayOf(tagged)}, "Tagged", 60, 70, 20261104);
        eq(Corrections.INTACT, Corrections.status(map, fine));
        Corrections cor = new Corrections(map, new EditStore());
        Corrections.Stretch s = cor.stretchOf(Corrections.recordOf(map, both));
        check(s.id >= 0 && !map.noLimit(s.records[0]), "the opened stretch has an id and a limit");
    }

    /* ------------------------------------------------------------------ K76 */

    static void searchOff() throws Exception {
        OsmLimits v2 = fixture(new Road(1, null, "60", null, p(0, 0), p(100, 0)));
        eq(0, v2.nameCount());
        Corrections off = new Corrections(v2, new EditStore());
        check(!off.searchOn(), "search is off when no way has a name");
        eq(0, off.search("Jalan").items.size());
        // The map still works: a tap finds the way as a stretch of its own
        List<Corrections.Stretch> hit = off.at(lat(0), lon(50), 20, 8);
        check(hit.size() == 1 && hit.get(0).ways.length == 1, "an unnamed tap gives one way: " + hit.size());
        OsmLimits v3 = fixture(town());
        Corrections on = new Corrections(v3, new EditStore());
        check(on.searchOn(), "search is on");
        // Unnamed way 4 is never a result: no query finds it
        for (String q : new String[] {"", " ", "4", "unnamed", "60"}) {
            for (Corrections.Stretch s : on.search(q).items) {
                check(s.road != null, "unnamed way in results of '" + q + "'");
                for (long w : s.ways) {
                    check(w != 4, "way 4 in results of '" + q + "'");
                }
            }
        }
        // ...but it can be tapped on the map
        List<Corrections.Stretch> tapped = on.at(lat(50), lon(50), 20, 8);
        check(tapped.size() == 1 && tapped.get(0).road == null, "the unnamed way is tappable");
    }

    static void searchMatches() throws Exception {
        OsmLimits v3 = fixture(town());
        Corrections c = new Corrections(v3, new EditStore());
        // Jalan Besar is two stretches (60 and 70), so it gives two results
        eq(2, c.search("jalan besar").items.size());
        // Any case, partial words, in any order
        eq(2, c.search("JALAN BESAR").items.size());
        eq(2, c.search("jalan bes").items.size());
        eq(2, c.search("besar jalan").items.size());
        eq(3, c.search("besar").items.size());
        eq(3, c.search("jalan").items.size());
        eq(2, c.search("kayu").items.size());
        eq(1, c.search("jln").items.size());
        // Chinese, and a name with an accent
        eq(1, c.search("中山").items.size());
        eq(1, c.search("中山路").items.size());
        eq(1, c.search("café").items.size());
        eq(1, c.search("CAFÉ").items.size());
        eq(0, c.search("nothing like it").items.size());
        eq(0, c.search("中山路路").items.size());
        // The first result of 'jalan besar' is the 60 stretch of ways 1 and 2, with its original limit
        Corrections.Stretch s = c.search("jalan besar").items.get(0);
        eq(60, s.original);
        check(Arrays.equals(new long[] {1, 2}, s.ways), "ways " + Arrays.toString(s.ways));
        eq("Jalan Besar", s.road);
        // Many matches are capped, and the cap is reported
        Road[] many = new Road[Corrections.MAX_RESULTS + 40];
        for (int i = 0; i < many.length; i++) {
            many[i] = new Road(100 + i, "Lorong " + i, (i % 2 == 0 ? "50" : "60"), null, p(i * 5, i * 20), p(i * 5 + 100, i * 20));
        }
        Corrections m = new Corrections(fixture(many), new EditStore());
        Corrections.Search all = m.search("lorong");
        eq(Corrections.MAX_RESULTS, all.items.size());
        check(all.more, "more than the cap exists");
        check(!m.search("lorong 17").more, "a narrow search is not capped");
        // A search is cheap on the real file
        Corrections real = new Corrections(real(), new EditStore());
        long start = System.nanoTime();
        Corrections.Search jalan = real.search("jalan");
        long ms = (System.nanoTime() - start) / 1_000_000;
        check(jalan.items.size() == Corrections.MAX_RESULTS && jalan.more, "jalan is capped on the real file");
        check(ms < 1000, "one search took " + ms + " ms");
        for (String q : new String[] {"road", "avenue", "lorong", "ang mo kio", "jurong", "tampines"}) {
            check(real.search(q).items.size() > 0, q + " finds something on the real file");
        }
    }

    /* ------------------------------------------------------------------ K66, K68 */

    static void geometryBuilt() throws Exception {
        OsmLimits map = real();
        long start = System.nanoTime();
        MapGeometry g = MapGeometry.build(map);
        long ms = (System.nanoTime() - start) / 1_000_000;
        check(ms < 20000, "the geometry took " + ms + " ms");
        check(g.levels() >= 3, "levels " + g.levels());
        for (int level = 1; level < g.levels(); level++) {
            check(g.segments(level) < g.segments(level - 1), "level " + level + " is smaller: " + g.segments(level) + " < " + g.segments(level - 1));
        }
        check(g.segments(0) >= map.recordCount(), "level 0 has every road: " + g.segments(0));
        check(g.width() > 20000 && g.height() > 10000, "the island is about 50 by 27 km: " + g.width() + " x " + g.height());
        // It is built off the calling thread, once, and handed over
        final Thread caller = Thread.currentThread();
        final Thread[] builtOn = new Thread[1];
        final MapGeometry[] got = new MapGeometry[1];
        final Object lock = new Object();
        MapGeometry.buildAsync(map, new MapGeometry.Done() {
            @Override
            public void ready(MapGeometry made) {
                synchronized (lock) {
                    builtOn[0] = Thread.currentThread();
                    got[0] = made;
                    lock.notifyAll();
                }
            }
        });
        synchronized (lock) {
            long until = System.currentTimeMillis() + 60000;
            while (got[0] == null && System.currentTimeMillis() < until) {
                lock.wait(500);
            }
        }
        check(got[0] != null, "the geometry arrived");
        check(builtOn[0] != caller, "built on another thread");
        // Nothing in the screen or the view asks the slow per-way scan, and the view only draws what was built
        for (String f : new String[] {"MapView", "CorrectionsActivity", "Corrections", "MapViewport", "MapGeometry"}) {
            String src = read("src/com/zkerhub/link/app/" + f + ".java");
            check(!src.contains(".geometry("), f + " calls OsmLimits.geometry()");
        }
        String activity = read("src/com/zkerhub/link/app/CorrectionsActivity.java");
        check(activity.contains("MapGeometry.loadAsync(") && !activity.contains("MapGeometry.build("),
                "the screen reads the file and builds the geometry only through loadAsync");
        check(!read("src/com/zkerhub/link/app/MapView.java").contains("MapGeometry.build"), "the view builds nothing");
    }

    static void drawCalls() throws Exception {
        OsmLimits map = real();
        MapGeometry g = MapGeometry.build(map);
        for (int level = 0; level < g.levels(); level++) {
            final int[] calls = {0};
            final boolean[] seen = new boolean[MapGeometry.BUCKETS];
            final boolean[] repeated = {false};
            final boolean[] empty = {false};
            int made = g.draw(level, new MapGeometry.Sink() {
                @Override
                public void lines(int bucket, float[] pts, int count) {
                    calls[0]++;
                    repeated[0] |= seen[bucket];
                    seen[bucket] = true;
                    empty[0] |= count == 0;
                    if (count % 4 != 0) {
                        throw new AssertionError("segments are 4 floats");
                    }
                }
            });
            eq(made, calls[0]);
            check(!repeated[0], "one call per colour at level " + level);
            check(!empty[0], "no call for an empty colour");
            check(calls[0] <= MapGeometry.BUCKETS, "at most one call per colour");
            check(calls[0] >= 4, "the island has several limits: " + calls[0]);
        }
        // The colours: 0 is no tag, then one per limit group
        eq(0, MapGeometry.bucket(0));
        check(MapGeometry.bucket(30) != MapGeometry.bucket(50), "30 and 50 differ");
        check(MapGeometry.bucket(90) == MapGeometry.bucket(150), "90 and above share a colour");
        for (int v = 0; v <= 150; v += 5) {
            check(MapGeometry.bucket(v) >= 0 && MapGeometry.bucket(v) < MapGeometry.BUCKETS, "bucket of " + v);
        }
        // onDraw makes no objects: the text between its braces has no 'new ' and no list or array literal
        String view = read("src/com/zkerhub/link/app/MapView.java");
        int at = view.indexOf("protected void onDraw(");
        check(at > 0, "MapView.onDraw exists");
        int open = view.indexOf('{', at);
        int depth = 0;
        int end = open;
        for (; end < view.length(); end++) {
            depth += view.charAt(end) == '{' ? 1 : view.charAt(end) == '}' ? -1 : 0;
            if (depth == 0) {
                break;
            }
        }
        String body = view.substring(open, end);
        check(!body.matches("(?s).*\\bnew\\s.*"), "onDraw allocates: " + body);
        check(!body.contains("String.format") && !body.contains("+ \""), "onDraw builds no text");
        check(body.contains("geometry.drawWithin(") || body.contains("geo.drawWithin("), "onDraw draws through the plan");
    }

    /** Segments, as 'x1,y1,x2,y2' strings, that a draw hands to the sink. */
    private static java.util.Map<String, Integer> drawn(MapGeometry g, int level, double[] box) {
        final java.util.Map<String, Integer> out = new java.util.HashMap<>();
        MapGeometry.Sink sink = new MapGeometry.Sink() {
            @Override
            public void lines(int bucket, float[] pts, int count) {
                for (int i = 0; i + 3 < count; i += 4) {
                    out.merge(pts[i] + "," + pts[i + 1] + "," + pts[i + 2] + "," + pts[i + 3], 1, Integer::sum);
                }
            }
        };
        if (box == null) {
            g.draw(level, sink);
        } else {
            g.draw(level, box[0], box[1], box[2], box[3], sink);
        }
        return out;
    }

    static void mapCulling() throws Exception {
        OsmLimits map = real();
        MapGeometry g = MapGeometry.build(map);
        // Kuala Lumpur, Johor Bahru and Singapore; metres to the pixel at each of the three levels of detail
        double[][] places = {{3.139, 101.687}, {1.465, 103.76}, {1.352, 103.82}};
        double[] mPerPx = {1, 5, 20};
        int total = 0;
        for (int level = 0; level < 3; level++) {
            for (double[] place : places) {
                MapViewport vp = new MapViewport(g);
                vp.resize(1920, 720);
                double x = g.xOf(place[1]);
                double y = g.yOf(place[0]);
                double half = 1920 * mPerPx[level] / 2.5 / 2;
                vp.showBox(new double[] {x - half, y - 1, x + half, y + 1});
                eq(level, vp.level());
                double[] box = new double[4];
                vp.visible(box);
                java.util.Map<String, Integer> all = drawn(g, level, null);
                java.util.Map<String, Integer> cut = drawn(g, level, box);
                int allCount = 0;
                for (int n : all.values()) {
                    allCount += n;
                }
                int cutCount = 0;
                for (int n : cut.values()) {
                    cutCount += n;
                }
                // Every segment that meets the screen is drawn
                int meeting = 0;
                for (java.util.Map.Entry<String, Integer> e : all.entrySet()) {
                    String[] p = e.getKey().split(",");
                    double x1 = Double.parseDouble(p[0]);
                    double y1 = Double.parseDouble(p[1]);
                    double x2 = Double.parseDouble(p[2]);
                    double y2 = Double.parseDouble(p[3]);
                    if (Math.max(x1, x2) >= box[0] && Math.min(x1, x2) <= box[2] && Math.max(y1, y2) >= box[1] && Math.min(y1, y2) <= box[3]) {
                        meeting += e.getValue();
                        check(cut.containsKey(e.getKey()), "a segment on the screen is missing at level " + level + ": " + e.getKey());
                    }
                }
                System.out.println("map segments per frame, level " + level + " at " + mPerPx[level] + " m/px, near " + place[0] + "," + place[1]
                        + ": before " + allCount + ", after " + cutCount + " (meeting the screen: " + meeting + ")");
                check(cutCount >= meeting, "no segment lost");
                check(cutCount < allCount / 4 || level == 2 && cutCount < allCount, "level " + level + " draws fewer segments: " + cutCount + " of " + allCount);
                total += cutCount;
            }
        }
        check(total > 0, "something is drawn");
    }

    /** The box a frame culls to, as MapView builds it: the screen and a stroke width round it. */
    private static double[] frameBox(MapViewport vp, float density, double extra) {
        double[] box = new double[4];
        vp.visible(box);
        double stroke = Theme.MAP_LINE_DP * density / vp.scale() * extra;
        box[0] -= stroke;
        box[1] -= stroke;
        box[2] += stroke;
        box[3] += stroke;
        return box;
    }

    private static MapGeometry realGeometry;

    private static MapGeometry realGeometry() throws Exception {
        if (realGeometry == null) {
            realGeometry = MapGeometry.build(real());
        }
        return realGeometry;
    }

    /** The map views of the emulator (2374x1216) and of the car's 1920x720 screen. */
    private static final int[][] MAP_VIEWS = {{2374, 1216}, {1920, 720}};
    private static final String[] CITIES = {"KL", "Ipoh", "JB", "SG"};
    private static final double[][] CITY_AT = {{3.139, 101.687}, {4.5975, 101.0901}, {1.4927, 103.7414}, {1.352, 103.82}};
    /** Metres across the view; 0 is the fit view of everything. */
    private static final double[] SHOWN_ACROSS = {0, 100000, 20000, 17000};
    private static final float MAP_DENSITY = 2.6f;

    /** A view of a city, {@code across} metres wide (0 is the whole map). */
    private static MapViewport cityView(MapGeometry g, int size, int city, double across) {
        MapViewport vp = new MapViewport(g);
        vp.resize(MAP_VIEWS[size][0], MAP_VIEWS[size][1]);
        if (across > 0) {
            vp.focus(g.xOf(CITY_AT[city][1]), g.yOf(CITY_AT[city][0]), across);
        }
        return vp;
    }

    /** One frame as MapView draws it: the level of the zoom, the culling box with its stroke, the budget. Returns the segments drawn. */
    private static int drawFrame(MapGeometry g, MapViewport vp, MapGeometry.Sink sink) {
        double[] box = new double[4];
        vp.cullBox(box, MAP_DENSITY);
        g.drawWithin(vp.level(), Theme.MAP_MAX_SEGMENTS, box[0], box[1], box[2], box[3], sink);
        int drawn = g.lastDrawn();
        // B2: the grey lines of the untagged roads are a layer of their own, drawn from the zoom threshold in, under a budget of their own
        if (MapLayout.greyShown(1 / vp.scale(), false)) {
            g.drawGreyWithin(vp.level(), Theme.MAP_MAX_GREY_SEGMENTS, box[0], box[1], box[2], box[3], sink);
        }
        return drawn;
    }

    private static final MapGeometry.Sink NOWHERE = (b, pts, c) -> { };

    static void mapBudget() throws Exception {
        MapGeometry g = realGeometry();
        check(Theme.MAP_MAX_SEGMENTS <= 5000, "the budget is a theme token of at most 5000: " + Theme.MAP_MAX_SEGMENTS);
        int worst = 0;
        double[] views = {0, 100000, 20000, 17000, 5000, 1000, 200};
        for (int size = 0; size < MAP_VIEWS.length; size++) {
            for (int city = 0; city < CITIES.length; city++) {
                for (double across : views) {
                    g.resetTiers();
                    MapViewport vp = cityView(g, size, city, across);
                    int level = vp.level();
                    int drawn = drawFrame(g, vp, NOWHERE);
                    worst = Math.max(worst, drawn);
                    check(drawn <= Theme.MAP_MAX_SEGMENTS, MAP_VIEWS[size][0] + " " + CITIES[city] + " " + (int) across + " m across draws " + drawn
                            + " segments, over the budget");
                    eq(level, vp.level());
                }
            }
            // The fit view and Peninsular Malaysia, Singapore as boxes
            MapViewport vp = cityView(g, size, 0, 0);
            vp.showBox(new double[] {g.xOf(103.6), g.yOf(1.15), g.xOf(104.1), g.yOf(1.48)});
            check(drawFrame(g, vp, NOWHERE) <= Theme.MAP_MAX_SEGMENTS, "Singapore box within the budget");
        }
        // A long random walk of pans and zooms, from a city view to anywhere: no frame over the budget, and a pan never changes the level
        for (int size = 0; size < MAP_VIEWS.length; size++) {
            java.util.Random random = new java.util.Random(20261110 + size);
            MapViewport vp = cityView(g, size, 3, 20000);
            int frames = 0;
            int changes = 0;
            for (int f = 0; f < 1500; f++) {
                int before = vp.level();
                if (random.nextInt(4) == 0) {
                    vp.zoom((float) Math.pow(2, random.nextDouble() * 1.2 - 0.6), random.nextInt(MAP_VIEWS[size][0]), random.nextInt(MAP_VIEWS[size][1]));
                } else {
                    vp.pan((random.nextInt(3) - 1) * 40, (random.nextInt(3) - 1) * 40);
                    eq(before, vp.level());
                }
                int drawn = drawFrame(g, vp, NOWHERE);
                worst = Math.max(worst, drawn);
                check(drawn <= Theme.MAP_MAX_SEGMENTS, "random frame " + f + " draws " + drawn + " segments at " + (int) (1 / vp.scale()) + " m per px");
                changes += before == vp.level() ? 0 : 1;
                frames++;
            }
            check(changes > 5, "the walk crossed levels: " + changes);
            System.out.println("map budget, " + MAP_VIEWS[size][0] + "x" + MAP_VIEWS[size][1] + ": " + frames + " random frames, " + changes + " level changes");
        }
        // The thinnest tier of the coarsest level holds fewer segments than the budget, so the fit view always fits
        check(g.segments(g.levels() - 1, MapGeometry.TIERS - 1) < Theme.MAP_MAX_SEGMENTS, "the thinnest tier fits");
        System.out.println("map budget: worst frame " + worst + " segments of " + Theme.MAP_MAX_SEGMENTS);
    }

    /** Segments, level and tier of a frame: asked for a level the zoom does not give, the frame still draws that level. */
    static void mapTiers() throws Exception {
        MapGeometry g = realGeometry();
        g.resetTiers();
        MapViewport vp = cityView(g, 0, 0, 40000);
        double[] box = new double[4];
        vp.cullBox(box, MAP_DENSITY);
        g.draw(1, box[0], box[1], box[2], box[3], NOWHERE);
        int all = g.lastDrawn();
        check(all > Theme.MAP_MAX_SEGMENTS, "level 1 holds more than the budget over KL at 40 km: " + all);
        int level = g.drawWithin(1, Theme.MAP_MAX_SEGMENTS, box[0], box[1], box[2], box[3], NOWHERE);
        eq(1, level);
        check(g.lastTier() > 0 && g.lastDrawn() <= Theme.MAP_MAX_SEGMENTS && g.lastDrawn() > 1000, "thinned to tier " + g.lastTier() + " with " + g.lastDrawn());
        // The thinner tier keeps the longer roads: every segment of it is among those of the full level
        int tier = g.lastTier();
        check(g.segments(1, tier) < g.segments(1, 0), "a thinner tier is smaller");
        // Back at a view with room, the frame comes back to the full level
        MapViewport near = cityView(g, 0, 0, 1000);
        near.cullBox(box, MAP_DENSITY);
        g.drawWithin(1, Theme.MAP_MAX_SEGMENTS, box[0], box[1], box[2], box[3], NOWHERE);
        eq(0, g.lastTier());
    }

    /** Roads of at least {@code minPx} pixels (their length along the road) that the frame does not draw: {lost, of} per size in px 6, 24, 96. */
    private static int[][] lostRoads(OsmLimits map, MapGeometry g, MapViewport vp, int w, int h) {
        final int pad = 8;
        final int gw = w + 2 * pad;
        final int gh = h + 2 * pad;
        final boolean[] covered = new boolean[gw * gh];
        drawFrame(g, vp, new MapGeometry.Sink() {
            @Override
            public void lines(int bucket, float[] pts, int count) {
                for (int i = 0; i + 3 < count; i += 4) {
                    double x1 = vp.screenX(pts[i]);
                    double y1 = vp.screenY(pts[i + 1]);
                    double x2 = vp.screenX(pts[i + 2]);
                    double y2 = vp.screenY(pts[i + 3]);
                    int steps = (int) Math.min(4000, Math.ceil(Math.hypot(x2 - x1, y2 - y1) * 2)) + 1;
                    for (int s = 0; s <= steps; s++) {
                        double t = s / (double) steps;
                        int px = (int) Math.round(x1 + (x2 - x1) * t) + pad;
                        int py = (int) Math.round(y1 + (y2 - y1) * t) + pad;
                        if (px >= 0 && py >= 0 && px < gw && py < gh) {
                            covered[py * gw + px] = true;
                        }
                    }
                }
            }
        });
        int[] sizes = {6, 24, 96};
        int[][] out = new int[2][sizes.length];
        // B2: an untagged road (no limit) is a road of the grey layer: counted only at a zoom where that layer is drawn
        boolean grey = MapLayout.greyShown(1 / vp.scale(), false);
        for (int r = 0; r < map.recordCount(); r++) {
            if (map.noLimit(r) || (map.limitOf(r) == 0 && !grey)) {
                continue;
            }
            int n = map.nodesOf(r);
            double length = 0;
            double[] xs = new double[n];
            double[] ys = new double[n];
            double minX = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE;
            double minY = Double.MAX_VALUE;
            double maxY = -Double.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                xs[i] = vp.screenX(g.xOf(map.lonOf(r, i) * 1e-6));
                ys[i] = vp.screenY(g.yOf(map.latOf(r, i) * 1e-6));
                length += i == 0 ? 0 : Math.hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1]);
                minX = Math.min(minX, xs[i]);
                maxX = Math.max(maxX, xs[i]);
                minY = Math.min(minY, ys[i]);
                maxY = Math.max(maxY, ys[i]);
            }
            if (length < sizes[0] || maxX < 0 || minX > w || maxY < 0 || minY > h) {
                continue;
            }
            // Drawn when half of its nodes on the screen have a drawn pixel within 3 px
            int on = 0;
            int hit = 0;
            for (int i = 0; i < n; i++) {
                if (xs[i] < 0 || xs[i] >= w || ys[i] < 0 || ys[i] >= h) {
                    continue;
                }
                on++;
                boolean near = false;
                for (int dy = -3; dy <= 3 && !near; dy++) {
                    for (int dx = -3; dx <= 3 && !near; dx++) {
                        int px = (int) Math.round(xs[i]) + dx + pad;
                        int py = (int) Math.round(ys[i]) + dy + pad;
                        near = px >= 0 && py >= 0 && px < gw && py < gh && covered[py * gw + px];
                    }
                }
                hit += near ? 1 : 0;
            }
            boolean gone = on > 0 && hit * 2 < on;
            for (int q = 0; q < sizes.length; q++) {
                if (length >= sizes[q]) {
                    out[1][q]++;
                    out[0][q] += gone ? 1 : 0;
                }
            }
        }
        return out;
    }

    /** Roads of 6 px or more not drawn, in 0.9.0 (0e18ca3, level by zoom, no budget), by the method of {@link #lostRoads}. Order: size, city, view. */
    private static final int[] MAIN_LOST_6 = {
        0, 9, 0, 0, /**/ 0, 1, 0, 0, /**/ 0, 16, 0, 0, /**/ 0, 17, 7, 8,
        0, 0, 517, 0, /**/ 0, 0, 103, 0, /**/ 0, 0, 140, 0, /**/ 0, 0, 5254, 0};
    /**
     * The most this build may lose of roads of 6 px and of 24 px: the counts measured on d35e021 plus 2 %. The owner accepted that
     * loss (S138): where the 5,000-segment budget bites the shortest roads go first. Zero stays zero. Map redesign: the untagged Singapore
     * ways are cut at their junctions, which splits a few more roads, so SG at 20 km on 1920x720 may lose 27 of 24 px or more (was 26).
     * R2 (22 Dec 2026, the 20 Dec data): KL at 100 km on 1920x720 may lose 60 (was 55), JB at 20 km on 2374x1216 1 (was 0).
     */
    private static final int[] LOST_6_AT_MOST = {
        4, 138, 168, 76, /**/ 4, 0, 0, 0, /**/ 4, 556, 1, 0, /**/ 4, 545, 8202, 6702,
        0, 60, 8, 3, /**/ 0, 0, 3, 0, /**/ 0, 60, 5, 0, /**/ 0, 226, 1898, 2724};
    private static final int[] LOST_24_AT_MOST = {
        0, 0, 34, 12, /**/ 0, 0, 0, 0, /**/ 0, 1, 0, 0, /**/ 0, 1, 574, 598,
        0, 0, 0, 0, /**/ 0, 0, 1, 0, /**/ 0, 0, 0, 0, /**/ 0, 1, 27, 151};

    /**
     * The 0.9 threshold for going back to a fuller tier (S138). Over views at Singapore, 14 to 40 km: a frame held at tier T stays
     * there when tier T-1 would use between 90 % and 100 % of the budget, and goes down when T-1 uses 90 % or less.
     */
    static void mapTierHeld() throws Exception {
        MapGeometry g = realGeometry();
        double[] box = new double[4];
        int budget = Theme.MAP_MAX_SEGMENTS;
        int stays = 0;
        int goesBack = 0;
        for (double across = 14000; across <= 40000; across += 250) {
            MapViewport vp = cityView(g, 0, 3, across);
            vp.cullBox(box, MAP_DENSITY);
            // The tier that fits the budget, and the first that fits 90 % of it, each from the full level
            g.resetTiers();
            g.drawWithin(1, budget, box[0], box[1], box[2], box[3], NOWHERE);
            int fits = g.lastTier();
            g.resetTiers();
            g.drawWithin(1, budget * 9 / 10, box[0], box[1], box[2], box[3], NOWHERE);
            int fitsWithRoom = g.lastTier();
            // Held at the tier with room: the thinner tier above it is between 90 % and 100 % of the budget, or it is the same tier
            g.drawWithin(1, budget, box[0], box[1], box[2], box[3], NOWHERE);
            eq(fitsWithRoom, g.lastTier());
            stays += fitsWithRoom > fits ? 1 : 0;
            // Held at a thinner tier than that, the frame comes back down to the tier with room, and no further
            g.resetTiers();
            g.drawWithin(1, budget / 2, box[0], box[1], box[2], box[3], NOWHERE);
            int thin = g.lastTier();
            g.drawWithin(1, budget, box[0], box[1], box[2], box[3], NOWHERE);
            eq(fitsWithRoom, g.lastTier());
            goesBack += thin > fitsWithRoom ? 1 : 0;
        }
        check(stays >= 3, "views where the held tier had to stay: " + stays);
        check(goesBack >= 3, "views where the held tier had to go back: " + goesBack);
    }

    static void mapRoadsKept() throws Exception {
        OsmLimits map = real();
        MapGeometry g = realGeometry();
        int row = 0;
        int unthinned = 0;
        StringBuilder problems = new StringBuilder();
        for (int size = 0; size < MAP_VIEWS.length; size++) {
            for (int city = 0; city < CITIES.length; city++) {
                for (double across : SHOWN_ACROSS) {
                    g.resetTiers();
                    MapViewport vp = cityView(g, size, city, across);
                    int[][] lost = lostRoads(map, g, vp, MAP_VIEWS[size][0], MAP_VIEWS[size][1]);
                    String name = MAP_VIEWS[size][0] + "x" + MAP_VIEWS[size][1] + " " + CITIES[city] + " " + (across == 0 ? "fit" : (int) across / 1000 + " km");
                    System.out.println("map roads lost, " + name + ": tier " + g.lastTier() + ", " + g.lastDrawn() + " segments; of " + lost[1][0] + " roads of 6 px or more "
                            + lost[0][0] + " lost (0.9.0: " + MAIN_LOST_6[row] + "), of " + lost[1][1] + " of 24 px or more " + lost[0][1] + ", of " + lost[1][2] + " of 96 px or more " + lost[0][2]);
                    if (lost[0][0] > LOST_6_AT_MOST[row]) {
                        problems.append("\n").append(name).append(": ").append(lost[0][0]).append(" roads of 6 px or more lost, at most ").append(LOST_6_AT_MOST[row]);
                    }
                    if (lost[0][1] > LOST_24_AT_MOST[row]) {
                        problems.append("\n").append(name).append(": ").append(lost[0][1]).append(" roads of 24 px or more lost, at most ").append(LOST_24_AT_MOST[row]);
                    }
                    if (lost[0][2] > 0) {
                        problems.append("\n").append(name).append(": ").append(lost[0][2]).append(" roads of 96 px or more lost");
                    }
                    if (g.lastTier() == 0) {
                        // Under the budget with every road of the level: no more lost than 0.9.0
                        // R2 (22 Dec 2026): with the untagged primary and secondary roads bundled, the grey layer (its own budget) is
                        // thinned at JB 20 km on 2374x1216 (row 10) and drops one short untagged road
                        if (lost[0][0] > MAIN_LOST_6[row] + (row == 10 ? 1 : 0)) {
                            problems.append("\n").append(name).append(": nothing thinned, ").append(lost[0][0]).append(" lost, 0.9.0 lost ").append(MAIN_LOST_6[row]);
                        }
                        unthinned++;
                    }
                    row++;
                }
            }
        }
        check(problems.length() == 0, "roads lost:" + problems);
        check(unthinned >= 10, "frames that needed no thinning: " + unthinned);
    }

    /** The longest roads of the map, drawn at the fit view of both sizes, are drawn along their whole length. */
    static void mapContinuity() throws Exception {
        OsmLimits map = real();
        MapGeometry g = realGeometry();
        double[] length = new double[map.stretchCount()];
        for (int r = 0; r < map.recordCount(); r++) {
            if (map.noLimit(r)) {
                continue;
            }
            for (int i = 1; i < map.nodesOf(r); i++) {
                double dx = g.xOf(map.lonOf(r, i) * 1e-6) - g.xOf(map.lonOf(r, i - 1) * 1e-6);
                double dy = g.yOf(map.latOf(r, i) * 1e-6) - g.yOf(map.latOf(r, i - 1) * 1e-6);
                length[map.stretchOf(r)] += Math.hypot(dx, dy);
            }
        }
        Integer[] order = new Integer[length.length];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        java.util.Arrays.sort(order, (a, b) -> Double.compare(length[b], length[a]));
        check(length[order[9]] > 90000, "ten roads of 90 km or more: " + length[order[9]]);
        for (int size = 0; size < MAP_VIEWS.length; size++) {
            g.resetTiers();
            final MapViewport vp = cityView(g, size, 0, 0);
            final int w = MAP_VIEWS[size][0];
            final int h = MAP_VIEWS[size][1];
            final int pad = 8;
            final boolean[] covered = new boolean[(w + 2 * pad) * (h + 2 * pad)];
            drawFrame(g, vp, new MapGeometry.Sink() {
                @Override
                public void lines(int bucket, float[] pts, int count) {
                    for (int i = 0; i + 3 < count; i += 4) {
                        double x1 = vp.screenX(pts[i]);
                        double y1 = vp.screenY(pts[i + 1]);
                        double x2 = vp.screenX(pts[i + 2]);
                        double y2 = vp.screenY(pts[i + 3]);
                        int steps = (int) Math.ceil(Math.hypot(x2 - x1, y2 - y1) * 2) + 1;
                        for (int s = 0; s <= steps; s++) {
                            int px = (int) Math.round(x1 + (x2 - x1) * s / steps) + pad;
                            int py = (int) Math.round(y1 + (y2 - y1) * s / steps) + pad;
                            if (px >= 0 && py >= 0 && px < w + 2 * pad && py < h + 2 * pad) {
                                covered[py * (w + 2 * pad) + px] = true;
                            }
                        }
                    }
                }
            });
            StringBuilder log = new StringBuilder();
            for (int q = 0; q < 10; q++) {
                double total = 0;
                double drawn = 0;
                for (int r : map.stretchRecords(order[q])) {
                    for (int i = 1; i < map.nodesOf(r); i++) {
                        double x1 = vp.screenX(g.xOf(map.lonOf(r, i - 1) * 1e-6));
                        double y1 = vp.screenY(g.yOf(map.latOf(r, i - 1) * 1e-6));
                        double x2 = vp.screenX(g.xOf(map.lonOf(r, i) * 1e-6));
                        double y2 = vp.screenY(g.yOf(map.latOf(r, i) * 1e-6));
                        double d = Math.hypot(x2 - x1, y2 - y1);
                        int steps = (int) Math.max(1, Math.ceil(d / 2));
                        for (int s = 0; s < steps; s++) {
                            int px = (int) Math.round(x1 + (x2 - x1) * (s + 0.5) / steps);
                            int py = (int) Math.round(y1 + (y2 - y1) * (s + 0.5) / steps);
                            boolean near = false;
                            for (int dy = -2; dy <= 2 && !near; dy++) {
                                for (int dx = -2; dx <= 2 && !near; dx++) {
                                    int qx = px + dx + pad;
                                    int qy = py + dy + pad;
                                    near = qx >= 0 && qy >= 0 && qx < w + 2 * pad && qy < h + 2 * pad && covered[qy * (w + 2 * pad) + qx];
                                }
                            }
                            total += d / steps;
                            drawn += near ? d / steps : 0;
                        }
                    }
                }
                log.append(String.format(" %.0f km %.3f", length[order[q]] / 1000, drawn / total));
                check(drawn >= total * 0.95, w + "x" + h + ": the " + (int) (length[order[q]] / 1000) + " km road is drawn along " + (int) (100 * drawn / total) + " % of its length at the fit view");
            }
            System.out.println("map continuity, " + w + "x" + h + " fit, drawn share of the ten longest roads:" + log);
        }
    }

    /** A level follows the zoom alone: a pan never changes it, and a pinch that wobbles on a limit changes it once, not on every wobble. */
    static void mapLevelStable() throws Exception {
        MapGeometry g = realGeometry();
        int checked = 0;
        for (int size = 0; size < MAP_VIEWS.length; size++) {
            for (double across : new double[] {0, 300000, 100000, 50000, 20000, 17000, 6000, 1000}) {
                MapViewport vp = cityView(g, size, 0, across);
                int level = vp.level();
                for (int pan = 0; pan < 20; pan++) {
                    vp.pan(pan % 2 == 0 ? 40 : -17, pan % 3 == 0 ? 40 : -40);
                    eq(level, vp.level());
                    g.resetTiers();
                    drawFrame(g, vp, NOWHERE);
                    eq(level, vp.level());
                    checked++;
                }
            }
        }
        // Wobbling the zoom +-10 % about every limit
        double[] limits = {2.5, 10, 40, 160, 640};
        for (double limit : limits) {
            MapViewport vp = cityView(g, 0, 0, 0);
            vp.focus(g.xOf(CITY_AT[0][1]), g.yOf(CITY_AT[0][0]), MAP_VIEWS[0][0] * limit * 1.0);
            int changes = 0;
            int last = vp.level();
            for (int i = 0; i < 40; i++) {
                double target = limit * (i % 2 == 0 ? 1.1 : 0.91);
                vp.focus(g.xOf(CITY_AT[0][1]), g.yOf(CITY_AT[0][0]), MAP_VIEWS[0][0] * target);
                changes += vp.level() == last ? 0 : 1;
                last = vp.level();
            }
            check(changes <= 1, "the level changed " + changes + " times while the zoom wobbled by 10 % about " + limit + " m per px");
        }
        // And the level still follows a real change of zoom, in both directions
        MapViewport vp = cityView(g, 0, 0, 1000);
        eq(0, vp.level());
        vp.focus(g.xOf(CITY_AT[0][1]), g.yOf(CITY_AT[0][0]), 600000);
        check(vp.level() >= 4, "a wide view is a coarse level: " + vp.level());
        vp.focus(g.xOf(CITY_AT[0][1]), g.yOf(CITY_AT[0][0]), 1000);
        eq(0, vp.level());
        System.out.println("map level: " + checked + " pans of 40 px kept the level");
    }

    /** The box a frame culls to is the screen and one stroke width round it. */
    static void mapCullBox() throws Exception {
        MapGeometry g = realGeometry();
        MapViewport vp = cityView(g, 1, 3, 5000);
        double[] shown = new double[4];
        double[] box = new double[4];
        vp.visible(shown);
        vp.cullBox(box, MAP_DENSITY);
        double stroke = Theme.MAP_LINE_DP * MAP_DENSITY / vp.scale();
        check(stroke > 1, "a stroke is more than a metre at 5 km across: " + stroke);
        near(shown[0] - stroke, box[0]);
        near(shown[1] - stroke, box[1]);
        near(shown[2] + stroke, box[2]);
        near(shown[3] + stroke, box[3]);
        String view = read("src/com/zkerhub/link/app/MapView.java");
        int open = view.indexOf("protected void onDraw");
        String body = view.substring(open, view.indexOf("One finger drags once"));
        check(body.contains("viewport.cullBox(shown, density);"), "onDraw culls to the screen and a stroke");
        check(body.contains("geometry.drawWithin(viewport.level(), Theme.MAP_MAX_SEGMENTS, shown[0], shown[1], shown[2], shown[3], sink);"),
                "onDraw draws at the zoom's level within the theme's budget, in the box with its stroke");
        check(!body.contains("shown[0] -=") && !body.contains("shown[0] ="), "onDraw leaves the box as the viewport made it");
    }

    private static void near(double expected, double actual) {
        check(Math.abs(expected - actual) < 1e-6 * Math.max(1, Math.abs(expected)), "expected " + expected + ", got " + actual);
    }

    /** The selection and the edits are the whole shape of the roads, not the level of the zoom. */
    static void mapEditsFullDetail() throws Exception {
        OsmLimits map = real();
        MapGeometry g = realGeometry();
        // Some long, bendy ways: the nodes with the most of them
        int[] records = new int[5];
        int[] best = new int[5];
        for (int r = 0; r < map.recordCount(); r++) {
            if (map.noLimit(r)) {
                continue;
            }
            int n = map.nodesOf(r);
            for (int k = 0; k < 5; k++) {
                if (n > best[k]) {
                    System.arraycopy(best, k, best, k + 1, 4 - k);
                    System.arraycopy(records, k, records, k + 1, 4 - k);
                    best[k] = n;
                    records[k] = r;
                    break;
                }
            }
        }
        float[] segments = g.segmentsOf(records);
        int expected = 0;
        for (int r : records) {
            expected += map.nodesOf(r) - 1;
        }
        check(expected >= 50, "bendy ways have nodes: " + expected);
        eq(expected * 4, segments.length);
        int at = 0;
        for (int r : records) {
            for (int i = 1; i < map.nodesOf(r); i++) {
                near(g.xOf(map.lonOf(r, i - 1) * 1e-6), segments[at]);
                near(g.yOf(map.latOf(r, i - 1) * 1e-6), segments[at + 1]);
                near(g.xOf(map.lonOf(r, i) * 1e-6), segments[at + 2]);
                near(g.yOf(map.latOf(r, i) * 1e-6), segments[at + 3]);
                at += 4;
            }
        }
        // At a wide view the level draws fewer segments of the same ways than segmentsOf gives: the selection is not from the level
        for (int level = 1; level < g.levels(); level++) {
            check(g.segments(level) < map.nodeCount(), "level " + level + " is coarser than the nodes");
        }
        // The view takes the arrays as they are, and the activity makes them from the geometry's full detail
        String view = read("src/com/zkerhub/link/app/MapView.java");
        check(view.replaceAll("\\s+", " ").contains("void setSelected(float[] segments) { selected = segments;"), "the view keeps the selection as given");
        check(view.replaceAll("\\s+", " ").contains("void setEdited(float[] segments) { edited = segments;"), "the view keeps the edits as given");
        int open = view.indexOf("protected void onDraw");
        String body = view.substring(open, view.indexOf("One finger drags once"));
        check(body.indexOf("drawWithin(") < body.indexOf("c.drawLines(edited, editedPaint);")
                && body.indexOf("c.drawLines(edited, editedPaint);") < body.indexOf("c.drawLines(selected, selectedPaint);"), "edits and selection are drawn whole, over the roads");
        String activity = read("src/com/zkerhub/link/app/CorrectionsActivity.java");
        check(activity.contains("mapView.setSelected(s == null ? NO_LINES : geometry.segmentsOf(s.records));"), "the selection is the stretch's whole shape");
        check(activity.contains("int[] records = corrections.recordsOf(edits.all());") && activity.contains("mapView.setEdited(geometry.segmentsOf(records));"), "the edits are the stretches' whole shape");
    }

    /** Random frames, over every level: each segment whose stroke reaches the screen must be among those drawn. */
    static void mapCullExact() throws Exception {
        OsmLimits map = real();
        MapGeometry g = MapGeometry.build(map);
        java.util.Random random = new java.util.Random(20261109);
        float density = 2.6f;
        for (int level = 0; level < g.levels(); level++) {
            final java.util.ArrayList<float[]> every = new java.util.ArrayList<>();
            g.draw(level, new MapGeometry.Sink() {
                @Override
                public void lines(int bucket, float[] pts, int count) {
                    for (int i = 0; i + 3 < count; i += 4) {
                        every.add(new float[] {pts[i], pts[i + 1], pts[i + 2], pts[i + 3]});
                    }
                }
            });
            check(!every.isEmpty(), "level " + level + " has segments");
            int frames = 0;
            int checkedSegments = 0;
            for (int f = 0; f < 150; f++) {
                // A frame of 30 m to 100 km across, centred on a random segment (and sometimes just off it), so it holds roads
                double across = 30 * Math.pow(3000, random.nextDouble());
                float[] at = every.get(random.nextInt(every.size()));
                double cx = (at[0] + at[2]) / 2 + (random.nextDouble() - 0.5) * across * 0.9;
                double cy = (at[1] + at[3]) / 2 + (random.nextDouble() - 0.5) * across * 0.9;
                MapViewport vp = new MapViewport(g);
                vp.resize(1920, 720);
                vp.focus(cx, cy, across);
                double[] shown = new double[4];
                vp.visible(shown);
                double half = Theme.MAP_LINE_DP * density / vp.scale() / 2;
                double[] cull = frameBox(vp, density, 1);
                final java.util.ArrayList<float[]> got = new java.util.ArrayList<>();
                g.draw(level, cull[0], cull[1], cull[2], cull[3], new MapGeometry.Sink() {
                    @Override
                    public void lines(int bucket, float[] pts, int count) {
                        for (int i = 0; i + 3 < count; i += 4) {
                            got.add(new float[] {pts[i], pts[i + 1], pts[i + 2], pts[i + 3]});
                        }
                    }
                });
                int want = meeting(every, shown, half);
                int have = meeting(got, shown, half);
                checkedSegments += want;
                check(have == want, "level " + level + ", frame " + f + " (" + (int) across + " m across): " + (want - have) + " of " + want
                        + " segments that reach the screen were not drawn");
                frames++;
            }
            check(checkedSegments > 100, "level " + level + ": the frames held roads: " + checkedSegments);
            System.out.println("map cull, level " + level + ": " + frames + " random frames, " + checkedSegments + " segments on screen, none missed");
        }
    }

    /** How many segments have their box, a half stroke wider, meeting the screen box. */
    private static int meeting(java.util.List<float[]> segments, double[] box, double half) {
        int n = 0;
        for (float[] s : segments) {
            if (Math.max(s[0], s[2]) + half >= box[0] && Math.min(s[0], s[2]) - half <= box[2]
                    && Math.max(s[1], s[3]) + half >= box[1] && Math.min(s[1], s[3]) - half <= box[3]) {
                n++;
            }
        }
        return n;
    }

    static void cheapPaint() throws Exception {
        String view = read("src/com/zkerhub/link/app/MapView.java");
        check(view.contains("touching = true;"), "a finger down sets the cheap paint");
        check(view.contains("setAntiAlias(!touching)"), "no anti-aliasing while a finger is down");
        check(view.contains("Paint.Cap.BUTT") && view.contains("Paint.Cap.ROUND"), "butt caps while a finger is down, round after");
        int up = view.indexOf("case MotionEvent.ACTION_UP:");
        int cancel = view.indexOf("case MotionEvent.ACTION_CANCEL:");
        check(up > 0 && cancel > 0, "release and cancel are handled");
        check(view.indexOf("touching = false;", up) > 0 && view.indexOf("touching = false;", cancel) > 0, "release and cancel end it");
    }

    static void noFrameLoop() throws Exception {
        for (String f : new String[] {"MapView", "CorrectionsActivity", "Corrections", "MapViewport", "MapGeometry", "EditStore", "EditorPanel",
                "EditsList", "SearchPanel", "LocationFreshness"}) {
            Path p = probeDir.resolve("src/com/zkerhub/link/app/" + f + ".java");
            check(Files.exists(p), f + " exists");
            String src = read("src/com/zkerhub/link/app/" + f + ".java");
            for (String bad : new String[] {"Choreographer", "Anim.Frames", "postInvalidateOnAnimation", "postDelayed", "ValueAnimator", "Timer",
                    "postOnAnimation", "scheduleAtFixedRate", "Anim.Every", "Anim.after"}) {
                // U6: LocationFreshness is the one class here that may hold an Anim.Every (oneFreshnessTimer counts it)
                check(!src.contains(bad) || (f.equals("LocationFreshness") && bad.equals("Anim.Every")), f + " uses " + bad);
            }
        }
        // Moving and zooming the viewport starts nothing
        MapViewport vp = new MapViewport(MapGeometry.build(fixture(town())));
        vp.resize(1000, 600);
        for (int i = 0; i < 50; i++) {
            vp.pan(13, -7);
            vp.zoom(1.1f, 500, 300);
        }
        eq(0, Anim.frameLoops());
    }

    /* ------------------------------------------------------------------ K69 */

    static void taps() throws Exception {
        OsmLimits map = real();
        Corrections cor = new Corrections(map, new EditStore());
        MapGeometry geo = MapGeometry.build(map);
        MapViewport vp = new MapViewport(geo);
        vp.resize(2000, 1200);
        float density = 2.6f;
        // The radius is 38 dp (half of a 76 dp target) in metres at every zoom, with a floor for short ways and no ceiling
        double min = MapViewport.MIN_HIT_M;
        eq(38.0, (double) Theme.MAP_HIT_RADIUS_DP);
        check(min > 0, "radius floor");
        double previous = 0;
        for (double mpp : new double[] {0.1, 0.2, 0.5, 1, 2, 5, 10, 20, 50, 100}) {
            vp.focus(0, 0, mpp * 2000);
            double radius = vp.tapRadiusM(density);
            // The viewport clamps the zoom, so the metres to the pixel are read back from it
            double shown = 1 / vp.scale();
            double want = Math.max(min, 38 * density * shown);
            check(radius >= 38 * density * shown - 1e-6, "radius " + radius + " is under 38 dp at " + shown + " m/px");
            check(Math.abs(radius - want) < want * 0.01 + 1e-6, "radius " + radius + " should be " + want + " at " + shown + " m/px");
            check(radius >= previous, "the radius never shrinks as you zoom out");
            previous = radius;
        }
        // A tap on a road finds its stretch at every zoom; the finger is 5 m off the line
        int[] records = {500, 5000, 20000, 40000, 70000};
        for (int r : records) {
            // The next record a tap offers: a remnant beside a tagged road is looked up only, so a rebuilt file may put one on a chosen index
            while (r < map.recordCount() && map.noLimit(r) && !map.editable(r)) {
                r++;
            }
            if (r >= map.recordCount()) {
                continue;
            }
            double rlat = map.latOf(r, 0) * 1e-6;
            double rlon = map.lonOf(r, 0) * 1e-6 + 5 / (M_PER_DEG * Math.cos(Math.toRadians(rlat)));
            for (double mpp : new double[] {0.3, 1, 4, 15, 60}) {
                vp.focus(geo.xOf(rlon), geo.yOf(rlat), mpp * 2000);
                List<Corrections.Stretch> hit = cor.at(rlat, rlon, vp.tapRadiusM(density), 8);
                boolean found = false;
                for (Corrections.Stretch s : hit) {
                    for (int rec : s.records) {
                        found |= rec == r;
                    }
                }
                check(found, "record " + r + " found at " + mpp + " m/px among " + hit.size());
                check(hit.size() <= 8, "at most 8 candidates");
            }
        }
        // A finger 30 dp off a road still reaches it when the map is zoomed out (K69); the old cap made that 3 to 7 px
        OsmLimits lone = fixture(new Road(1, "Lone Road", "50", null, p(0, 0), p(200, 0)));
        Corrections alone = new Corrections(lone, new EditStore());
        for (double mpp : new double[] {5, 20, 60}) {
            vp.focus(0, 0, mpp * 2000);
            double radius = vp.tapRadiusM(density);
            double off = 30 * density / vp.scale();
            check(off > 150 && off < radius, "the finger is past the old cap and inside the radius: " + off + " of " + radius + " m");
            eq(1, alone.at(lat(off), lon(100), radius, 8).size());
            eq(0, alone.at(lat(radius * 1.2), lon(100), radius, 8).size());
        }
        check(!read("src/com/zkerhub/link/app/MapViewport.java").contains("HIT_RADIUS_DP ="), "the tap radius number lives in Theme");
        // Several roads in range stay a candidate list, nearest first, when zoomed out
        OsmLimits dense = fixture(new Road(1, "Ground Road", "50", null, p(0, 0), p(2000, 0)),
                new Road(2, "Flyover", "70", null, p(1000, -1500), p(1000, 1500)),
                new Road(3, "Far Road", "50", null, p(0, 9000), p(2000, 9000)));
        MapViewport far = new MapViewport(MapGeometry.build(dense));
        far.resize(2000, 1200);
        far.focus(1000, 0, 60 * 2000);
        List<Corrections.Stretch> crowd = new Corrections(dense, new EditStore()).at(lat(30), lon(1010), far.tapRadiusM(density), 8);
        eq(2, crowd.size());
        eq("Flyover", crowd.get(0).road);
        eq("Ground Road", crowd.get(1).road);
        // The sea: far from every road at any zoom
        for (double mpp : new double[] {0.3, 5, 60, 200}) {
            vp.focus(0, 0, mpp * 2000);
            eq(0, cor.at(1.05, 104.4, vp.tapRadiusM(density), 8).size());
        }
        // A flyover over a road: two stretches under one finger, nearest first
        OsmLimits fly = fixture(new Road(1, "Ground Road", "50", null, p(0, 0), p(200, 0)),
                new Road(2, "Flyover", "70", null, p(100, -100), p(100, 100)),
                new Road(3, "Far Road", "50", null, p(0, 400), p(200, 400)));
        Corrections fc = new Corrections(fly, new EditStore());
        List<Corrections.Stretch> both = fc.at(lat(1), lon(97), MapViewport.MIN_HIT_M, 8);
        eq(2, both.size());
        eq("Ground Road", both.get(0).road);
        eq("Flyover", both.get(1).road);
        // A short way gets the minimum radius: a 6 m way is hit from 10 m away
        OsmLimits stub = fixture(new Road(1, "Stub", "30", null, p(0, 0), p(6, 0)));
        check(new Corrections(stub, new EditStore()).at(lat(10), lon(3), MapViewport.MIN_HIT_M, 8).size() == 1, "short way hit");
        // The near search itself is exact: a way just outside the radius is not returned
        check(fc.at(lat(150), lon(50), 30, 8).size() == 0, "50 m from every road with a 30 m radius finds none");
    }

    /* ------------------------------------------------------------------ K77, K79 */

    private static double luminance(int c) {
        double[] v = new double[3];
        for (int i = 0; i < 3; i++) {
            double s = ((c >> (16 - 8 * i)) & 0xff) / 255.0;
            v[i] = s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    private static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    static void editedMark() throws Exception {
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            check(contrast(Theme.signEdited, Theme.signFace) >= Theme.CONTRAST_MIN, (night ? "night" : "day") + " sign mark "
                    + String.format("%.2f", contrast(Theme.signEdited, Theme.signFace)));
            check(contrast(Theme.signEdited, Theme.signFace) >= Theme.CONTRAST_MIN, "rail mark");
            eq(Theme.signEdited, SignRenderer.editedColour(false));
        }
        Theme.apply(false);
        check(contrast(Theme.hudEdited, Theme.hudFace) >= Theme.CONTRAST_MIN, "HUD mark " + contrast(Theme.hudEdited, Theme.hudFace));
        eq(Theme.hudEdited, SignRenderer.editedColour(true));
        // The mark is part of the look, so an idle HUD still does not redraw, and a change of it does
        SignState plain = new SignState("60", 0, 0, false, false);
        SignState edited = new SignState("60", 0, 0, false, false, 0, WarningLook.DEFAULT, true);
        check(plain.sameLook(new SignState("60", 0, 0, false, false)), "the same look");
        check(!plain.sameLook(edited), "the mark changes the look");
        check(edited.sameLook(new SignState("60", 0, 0, false, false, 0, WarningLook.DEFAULT, true)), "equal when the same");
        // The HUD box does not depend on the mark: it is still the same number as before this build
        eq(297, HudLayout.extent(100));
        eq(Theme.HUD_WIDTH_PX, 1440);
        // The rail state hands the mark to the one SignState
        RailState rs = new RailState();
        rs.hudText = "60";
        rs.hudEdited = true;
        check(rs.sign().edited, "RailState passes it on");
        // An edited sign is not also 'default'
        String renderer = read("src/com/zkerhub/link/app/SignRenderer.java");
        check(renderer.contains("s.edited"), "the renderer draws it");
    }

    static void barsAndGate() throws Exception {
        String activity = read("src/com/zkerhub/link/app/CorrectionsActivity.java");
        check(activity.contains("RailWindow.paintBars(this)"), "bars go through RailWindow");
        for (String f : new String[] {"CorrectionsActivity", "MapView", "EditorPanel", "EditsList", "SearchPanel"}) {
            String src = read("src/com/zkerhub/link/app/" + f + ".java");
            for (String bad : new String[] {"getWindow()", "setStatusBarColor", "setNavigationBarColor", "setKeepScreenOn", "FLAG_KEEP_SCREEN_ON",
                    "WindowManager", "addFlags", "WAKE_LOCK"}) {
                check(!src.contains(bad), f + " uses " + bad);
            }
        }
        // The gate gap of S73: setKeepScreenOn is forbidden for the whole app part
        check(read("test/com/zkerhub/link/readings/ProbeTests.java").contains("\"setKeepScreenOn\""), "APP_FORBIDDEN lists setKeepScreenOn");
        String manifest = read("AndroidManifest.xml");
        check(manifest.contains("com.zkerhub.link.app.CorrectionsActivity"), "the screen is declared");
        check(manifest.matches("(?s).*CorrectionsActivity\"[^>]*android:exported=\"false\".*"), "and private");
    }

    static void mapColours() throws Exception {
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            String mode = night ? "night" : "day";
            eq(MapGeometry.BUCKETS, Theme.mapLines.length);
            for (int i = 0; i < Theme.mapLines.length; i++) {
                double ratio = contrast(Theme.mapLines[i], Theme.mapBg);
                check(ratio >= 3, mode + " limit colour " + i + " is only " + String.format("%.2f", ratio));
            }
            check(contrast(Theme.mapEdited, Theme.mapBg) >= 3, mode + " edited colour");
            check(contrast(Theme.mapSelected, Theme.mapBg) >= 3, mode + " selected colour");
            check(contrast(Theme.mapNote, Theme.mapBg) >= Theme.CONTRAST_MIN, mode + " map text");
            // The colours are told apart: no two limit colours are the same
            for (int i = 0; i < Theme.mapLines.length; i++) {
                for (int k = i + 1; k < Theme.mapLines.length; k++) {
                    check(Theme.mapLines[i] != Theme.mapLines[k], mode + " colours " + i + " and " + k + " are the same");
                }
            }
        }
        Theme.apply(false);
        Theme.apply(true);
        int night = Theme.mapLines[3];
        Theme.apply(false);
        check(night != Theme.mapLines[3], "day and night differ");
    }

    /* ------------------------------------------------------------------ rework after refuter 101 (S83) */

    /** The text between the braces of the method that starts at {@code head}. */
    private static String methodBody(String src, String head) {
        int at = src.indexOf(head);
        check(at >= 0, head + " exists");
        int open = src.indexOf('{', at);
        int depth = 0;
        int end = open;
        for (; end < src.length(); end++) {
            depth += src.charAt(end) == '{' ? 1 : src.charAt(end) == '}' ? -1 : 0;
            if (depth == 0) {
                break;
            }
        }
        return src.substring(open, end);
    }

    static void mixedStretch() throws Exception {
        OsmLimits map = real();
        // Ang Mo Kio Ave 3, a 60 road with a school zone on it (refuter 101)
        int amk = map.recordOfWay(19781231L);
        check(amk >= 0, "Ang Mo Kio Ave 3 is in the file");
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch s = cor.stretchOf(amk);
        check(s.zoneRecords > 0 && s.zoneRecords < s.records.length, "a mixed stretch: " + s.zoneRecords + " of " + s.records.length);
        check(!s.zone, "a mixed stretch is not a zone");
        eq(60, s.shown());
        eq(EditStore.OK, cor.edit(s, 50, 20261104));
        int zone = 0;
        int road = 0;
        for (int r : s.records) {
            EditStore.Edit e = edits.applies(map, new OsmLimits.Result(map.limitOf(r), false, map.wayOf(r), 0, r));
            if (map.clipped(r)) {
                zone++;
                eq(null, e);
            } else {
                road++;
                check(e != null && e.limit == 50, "record " + r + " takes the edit");
            }
        }
        check(zone > 0 && road > 0, "both kinds were checked: " + zone + " zone, " + road + " road");
        // The whole file: a stretch is refused only when every record is a zone piece
        boolean[] seen = new boolean[map.stretchCount()];
        int mixed = 0;
        int whole = 0;
        int wholeRecord = -1;
        for (int r = 0; r < map.recordCount(); r++) {
            int id = map.stretchOf(r);
            if (id < 0 || seen[id]) {
                continue;
            }
            seen[id] = true;
            Corrections.Stretch t = cor.stretchOf(r);
            if (t.zoneRecords == t.records.length) {
                whole++;
                wholeRecord = r;
                check(t.zone, "all zone pieces: refused");
            } else if (t.zoneRecords > 0) {
                mixed++;
                check(!t.zone, "stretch " + id + " has road outside the zone, so it can be edited");
                int base = -1;
                for (int k : t.records) {
                    if (!map.clipped(k)) {
                        base = k;
                        break;
                    }
                }
                eq(map.limitOf(base), t.original);
            }
        }
        check(mixed > 100, "mixed stretches in the real file: " + mixed);
        System.out.println("     corrections mixed stretches " + mixed + ", whole-zone stretches " + whole);
        if (wholeRecord >= 0) {
            eq(EditStore.ZONE, cor.edit(cor.stretchOf(wholeRecord), 100, 20261104));
        }
    }

    private static byte[] bytes(File f) throws IOException {
        return Files.readAllBytes(f.toPath());
    }

    /** A folder with a backup and a damaged corrections file: returns the store loaded from it. */
    private static EditStore damagedStore(File dir) throws IOException {
        EditStore s = store(dir);
        s.put("A", new long[] {1}, 60, 70, 20261104);
        s.put("B", new long[] {2}, 60, 80, 20261104);
        byte[] good = bytes(new File(dir, "edits.txt"));
        Files.write(new File(dir, "edits.txt").toPath(), Arrays.copyOf(good, good.length / 2));
        EditStore d = store(dir);
        check(!d.load(), "damaged");
        return d;
    }

    static void backupHeld() throws Exception {
        File dir = tmpDir();
        File backup = new File(dir, "edits.txt.bak");
        EditStore d = damagedStore(dir);
        byte[] kept = bytes(backup);
        check(d.unresolved(), "a damaged file is unresolved");
        // Five edits after the damage: the backup stays the backup of the good file (refuter 101: the second edit overwrote it)
        for (int i = 0; i < 5; i++) {
            eq(EditStore.OK, d.put("N" + i, new long[] {100 + i}, 60, 90, 20261104));
            check(Arrays.equals(kept, bytes(backup)), "the backup is untouched after edit " + (i + 1));
            check(d.unresolved(), "still unresolved after edit " + (i + 1));
        }
        // A restart: the file is whole now, the choice is still there, and more edits still leave the backup alone
        EditStore again = store(dir);
        check(again.load(), "whole after the save");
        check(again.unresolved(), "the choice survives a restart");
        check(again.backupAvailable(), "the backup is there to restore");
        eq(EditStore.OK, again.put("M", new long[] {200}, 60, 90, 20261104));
        check(Arrays.equals(kept, bytes(backup)), "the backup is untouched after a restart");
        // Restoring brings the earlier edits back and settles it; saves after that keep a backup again as before
        check(again.restoreBackup(), "restore");
        check(again.forWay(1) != null && again.forWay(100) == null, "the backup's edits are back");
        check(!again.unresolved(), "restored: settled");
        eq(EditStore.OK, again.put("After", new long[] {300}, 60, 90, 20261104));
        eq(EditStore.OK, again.put("After2", new long[] {301}, 60, 90, 20261104));
        check(!Arrays.equals(kept, bytes(backup)), "after restoring, the backup follows the saves again");
        EditStore restarted = store(dir);
        restarted.load();
        check(!restarted.unresolved(), "settled over a restart too");
        // Dismissing settles it as well, and the next save may replace the backup
        File dir2 = tmpDir();
        EditStore e = damagedStore(dir2);
        byte[] kept2 = bytes(new File(dir2, "edits.txt.bak"));
        eq(EditStore.OK, e.put("X", new long[] {5}, 60, 70, 20261104));
        check(e.unresolved(), "unresolved after the first edit");
        e.dismissBackup();
        check(!e.unresolved(), "dismissed");
        eq(EditStore.OK, e.put("Y", new long[] {6}, 60, 70, 20261104));
        check(!Arrays.equals(kept2, bytes(new File(dir2, "edits.txt.bak"))), "after dismissing, the backup may be replaced");
        EditStore e2 = store(dir2);
        e2.load();
        check(!e2.unresolved(), "dismissed over a restart too");
        // Dismissed before any save: the damaged file still never replaces the backup
        File dir3 = tmpDir();
        EditStore f = damagedStore(dir3);
        byte[] kept3 = bytes(new File(dir3, "edits.txt.bak"));
        f.dismissBackup();
        check(!f.unresolved(), "dismissed while the file is still damaged");
        eq(EditStore.OK, f.put("Z", new long[] {7}, 60, 70, 20261104));
        check(Arrays.equals(kept3, bytes(new File(dir3, "edits.txt.bak"))), "the damaged file never replaces the backup");
        // A backup that cannot be read changes nothing
        File dir4 = tmpDir();
        EditStore g = damagedStore(dir4);
        g.put("Keep", new long[] {9}, 60, 70, 20261104);
        Files.write(new File(dir4, "edits.txt.bak").toPath(), new byte[] {1, 2});
        check(!g.restoreBackup(), "an unreadable backup is not restored");
        check(g.forWay(9) != null, "the edits in memory are kept");
        // The screen offers the choice for as long as the store says it is unresolved
        String activity = read("src/com/zkerhub/link/app/CorrectionsActivity.java");
        String notice = methodBody(activity, "private void refreshNotice()");
        check(notice.contains("edits.unresolved()") && notice.contains("restore.setVisibility(") && notice.contains("dismiss.setVisibility("),
                "the notice follows unresolved()");
        check(!notice.contains("edits.damaged()"), "not tied to the one session's damage flag");
    }

    static void firstBadKept() throws Exception {
        File dir = tmpDir();
        EditStore d = damagedStore(dir);
        File bad = new File(dir, "edits.txt.bad");
        eq(EditStore.OK, d.put("N", new long[] {50}, 60, 90, 20261104));
        byte[] first = bytes(bad);
        check(first.length > 0, "the first damaged file is kept");
        d.dismissBackup();
        byte[] second = "a second kind of damage\n".getBytes(StandardCharsets.UTF_8);
        Files.write(new File(dir, "edits.txt").toPath(), second);
        EditStore again = store(dir);
        check(!again.load(), "damaged again");
        eq(EditStore.OK, again.put("M", new long[] {51}, 60, 90, 20261104));
        check(Arrays.equals(first, bytes(bad)), "the first damaged file is not replaced by the next");
        EditStore last = store(dir);
        check(last.load(), "the new file is whole");
        eq(1, last.size());
    }

    static void saveFailedShown() throws Exception {
        File dir = tmpDir();
        EditStore s = store(dir);
        check(!s.saveFailed(), "no failure yet");
        eq(EditStore.OK, s.put("A", new long[] {1}, 60, 70, 20261104));
        byte[] before = bytes(new File(dir, "edits.txt"));
        s.beforeRename = new Runnable() {
            @Override
            public void run() {
                throw new IllegalStateException("disk full");
            }
        };
        eq(EditStore.SAVE_FAILED, s.put("B", new long[] {2}, 60, 80, 20261104));
        check(s.saveFailed(), "the failure is flagged");
        check(Arrays.equals(before, bytes(new File(dir, "edits.txt"))), "the file the drive reads is unchanged");
        s.beforeRename = null;
        eq(EditStore.OK, s.put("B", new long[] {2}, 60, 80, 20261104));
        check(!s.saveFailed(), "the flag clears on a good save");
        // The screen: the notice says so, the drive is told only of a save that worked, and the editor keeps its message
        String activity = read("src/com/zkerhub/link/app/CorrectionsActivity.java");
        check(methodBody(activity, "private void refreshNotice()").contains("edits.saveFailed()"), "the notice shows a failed save");
        String changed = methodBody(activity, "public void changed()");
        int guard = changed.indexOf("saveFailed()");
        int tell = changed.indexOf("prefs.editsChanged()");
        check(guard >= 0 && tell > guard, "the drive is told only when the save worked");
        String panel = methodBody(read("src/com/zkerhub/link/app/EditorPanel.java"), "private void save()");
        String failed = panel.substring(panel.indexOf("EditStore.SAVE_FAILED"));
        check(failed.indexOf("refresh();") >= 0 && failed.indexOf("refresh();") < failed.indexOf("Could not write"),
                "the editor says it after it draws again, so the message stays");
        check(read("src/com/zkerhub/link/app/EditsList.java").contains("EditStore.SAVE_FAILED"), "a nudge in the list reports a failed save too");
    }

    static void restoredView() throws Exception {
        MapGeometry g = MapGeometry.build(fixture(town()));
        MapViewport fresh = new MapViewport(g);
        fresh.resize(1000, 600);
        double fit = fresh.scale();
        double cx = fresh.centreX() + 40;
        double cy = fresh.centreY() - 25;
        double zoomed = Math.min(fit * 4, 5);
        MapViewport back = new MapViewport(g);
        back.restore(cx, cy, zoomed);
        back.resize(1000, 600);
        eq(cx, back.centreX());
        eq(cy, back.centreY());
        eq(zoomed, back.scale());
        // A second size (a turn of the screen) keeps the view too, as before
        back.resize(600, 1000);
        eq(cx, back.centreX());
        // Without a restore the first size shows the whole map
        MapViewport plain = new MapViewport(g);
        plain.resize(1000, 600);
        eq(fit, plain.scale());
        check(plain.centreX() != cx, "a viewport with no restore starts at the middle of the map");
    }

    static void checksumHolds() throws Exception {
        File dir = tmpDir();
        EditStore s = store(dir);
        s.put("A", new long[] {1}, 60, 70, 20261104);
        File main = new File(dir, "edits.txt");
        String text = new String(bytes(main), StandardCharsets.UTF_8);
        // 70 becomes 80: still a valid limit, same length, same count, so only the checksum can tell
        String changed = text.replaceFirst("\nE\t60\t70\t", "\nE\t60\t80\t");
        check(!changed.equals(text), "the file was changed");
        eq(text.length(), changed.length());
        Files.write(main.toPath(), changed.getBytes(StandardCharsets.UTF_8));
        EditStore t = store(dir);
        check(!t.load(), "a changed digit is damage");
        eq(0, t.size());
        check(t.damaged(), "reported as damaged");
        String src = read("src/com/zkerhub/link/app/EditStore.java");
        check(methodBody(src, "private boolean read(File f)").contains("crc.getValue()"), "the reader compares the checksum");
    }

    static void renameOnly() throws Exception {
        String src = read("src/com/zkerhub/link/app/EditStore.java");
        check(src.matches("(?s).*Files\\.move\\(tmp\\.toPath\\(\\), file\\.toPath\\(\\),\\s*StandardCopyOption\\.ATOMIC_MOVE.*"),
                "the temp file is moved over the real one with ATOMIC_MOVE");
        for (String bad : new String[] {"Files\\.copy\\([^;]*,\\s*file\\.toPath\\(\\)", "FileOutputStream\\(file\\b", "Files\\.write\\(file\\b",
                "Files\\.write\\(file\\.toPath", "Files\\.copy\\(tmp", "Files\\.newOutputStream\\(file"}) {
            check(!java.util.regex.Pattern.compile(bad).matcher(src).find(), "the real file is written another way: " + bad);
        }
        // Everything written to the temp file is on disk before the rename
        check(src.contains("getFD().sync()"), "the temp file is synced before the rename");
    }

    static void editedNotDefault() throws Exception {
        // A way with no tag is shown as the default 50. Edited, to 50 or to another limit, it is not the default
        OsmLimits map = fixture(new Road(1, "Untagged Road", null, null, p(0, 0), p(400, 0)));
        OsmLimits.Result at = map.lookup(lat(0), lon(200), Double.NaN, 5);
        check(at != null && at.isDefault && at.limitKmh == 50, "the untagged way is the default 50: " + at);
        for (int edited : new int[] {50, 60}) {
            EditStore edits = new EditStore();
            edits.put("Untagged Road", new long[] {at.wayId}, 0, edited, 20261104);
            DriveController c = new DriveController(map, new Clock(), Settings.defaults().toBuilder().signBadge(true).build(), silent());
            c.setEdits(edits);
            c.start();
            c.onFix(fix(lat(0), lon(200), 30));
            RailState s = c.state();
            eq(String.valueOf(edited), s.osmText);
            check(s.osmEdited && s.hudEdited, edited + ": marked edited");
            check(!s.osmDefault && !s.hudDefault, edited + ": an edited limit is not the default");
            check(!s.sign().isDefault && s.sign().edited, edited + ": the sign says edited, not default");
        }
        DriveController plain = new DriveController(map, new Clock(), Settings.defaults().toBuilder().signBadge(true).build(), silent());
        plain.setEdits(new EditStore());
        plain.start();
        plain.onFix(fix(lat(0), lon(200), 30));
        check(plain.state().osmDefault && !plain.state().osmEdited, "without an edit it is the default");
    }

    static void wiringHolds() throws Exception {
        // The service reads the file again before it tells the controller
        String service = read("src/com/zkerhub/link/app/DriveService.java");
        String onChange = methodBody(service, "private void onEditsChanged()");
        int load = onChange.indexOf("edits.load()");
        int tell = onChange.indexOf("controller.editsChanged()");
        check(load >= 0 && tell > load, "onEditsChanged loads the file, then tells the controller");
        check(service.matches("(?s).*public void edits\\(\\)\\s*\\{\\s*onEditsChanged\\(\\).*"), "the counter's change reaches onEditsChanged (the key is routed in SettingsScreenTests.frameDriveListener)");
        // The screen moves the counter on every change
        String activity = read("src/com/zkerhub/link/app/CorrectionsActivity.java");
        check(methodBody(activity, "public void changed()").contains("prefs.editsChanged()"), "changed() moves the counter");
        check(methodBody(read("src/com/zkerhub/link/app/AppPrefs.java"), "void editsChanged()").contains("EDITS_REV"), "editsChanged writes the counter");
        // The letter 'e' is drawn on the sign's ring (7 Dec list a), no longer the word under the number
        String renderer = read("src/com/zkerhub/link/app/SignRenderer.java");
        check(renderer.contains("hasMark(s) ? \"d\" : \"e\""), "the sign draws the letter 'e' for an edited limit");
        // The rail draws the OSM tile from osmSign() and the HUD from hudSign(); both must carry the edit (S85)
        String railState = read("src/com/zkerhub/link/app/RailState.java");
        check(methodBody(railState, "SignState osmSign()").contains("osmDefault, 0, look, osmEdited, 0, signOpacity)"), "the rail's OSM sign carries 'edited'");
        check(methodBody(railState, "SignState hudSign()").contains("hudLook, s.edited"), "the HUD sign keeps 'edited' under its own look");
    }

    /* ------------------------------------------------------------------ map-ui (ui-audit D-D, U6) */

    private static final class Ticks implements LocationFreshness.Clock, LocationFreshness.Listener {
        long t = 5000;
        int changes;

        @Override
        public long now() {
            return t;
        }

        @Override
        public void moved() {
            changes++;
        }
    }

    private static CarInputs.Fix here(double lat, double lon) {
        return new CarInputs.Fix(lat, lon, 5, Double.NaN, Double.NaN);
    }

    /** The body of a method of the app source, for a wiring pin. */
    private static String body(String file, String head) throws IOException {
        return methodBody(read("src/com/zkerhub/link/app/" + file + ".java"), head);
    }

    private static int count(String text, String part) {
        int n = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + 1)) {
            n++;
        }
        return n;
    }

    private static List<Integer> toList(int[] a) {
        List<Integer> l = new ArrayList<>();
        for (int v : a) {
            l.add(v);
        }
        return l;
    }

    static void dotColours() throws Exception {
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            String mode = night ? "night" : "day";
            List<Integer> others = new ArrayList<>();
            for (int c : Theme.mapLines) {
                others.add(c);
            }
            others.add(Theme.mapEdited);
            others.add(Theme.mapSelected);
            others.add(Theme.accent);
            for (int c : others) {
                check(Theme.mapMe != c, mode + " the dot is the colour 0x" + Integer.toHexString(c));
                int dr = ((Theme.mapMe >> 16) & 255) - ((c >> 16) & 255);
                int dg = ((Theme.mapMe >> 8) & 255) - ((c >> 8) & 255);
                int db = (Theme.mapMe & 255) - (c & 255);
                check(Math.sqrt(dr * dr + dg * dg + db * db) >= 60, mode + " the dot is too near 0x" + Integer.toHexString(c));
            }
            check(contrast(Theme.mapMe, Theme.mapBg) >= 3, mode + " the dot on the map: " + contrast(Theme.mapMe, Theme.mapBg));
            eq(Theme.mapMe & 0xFFFFFF, Theme.mapMeHalo & 0xFFFFFF);
            int alpha = Theme.mapMeHalo >>> 24;
            check(alpha > 0 && alpha < 255, mode + " the halo is see-through: " + alpha);
        }
        Theme.apply(false);
        String view = read("src/com/zkerhub/link/app/MapView.java");
        check(view.contains("Theme.mapMe") && view.contains("Theme.mapMeHalo"), "the dot is drawn in the Theme dot colours");
        check(!view.contains("Theme.accent"), "the dot does not borrow the accent");
    }

    static void freshness() throws Exception {
        Ticks k = new Ticks();
        LocationFreshness f = new LocationFreshness(k, k);
        eq(null, f.fix());
        // A fix before any map exists is kept
        f.onFix(here(1.3, 103.8));
        check(f.fix() != null && f.fix().lat == 1.3, "the fix is held with no map");
        eq(1, k.changes);
        // Not stale just under the freshness time; stale at it, counted on the clock of the moment the fix arrived
        k.t += Theme.LOCATION_FRESH_MS - 1;
        f.check();
        check(f.fix() != null, "still shown just under the freshness time");
        eq(1, k.changes);
        k.t += 1;
        f.check();
        eq(null, f.fix());
        eq(2, k.changes);
        // A second check changes nothing and tells nobody
        f.check();
        eq(2, k.changes);
        // A new fix brings it back, and its age counts from its own arrival
        f.onFix(here(1.31, 103.81));
        k.t += Theme.LOCATION_FRESH_MS / 2;
        f.onFix(here(1.32, 103.82));
        k.t += Theme.LOCATION_FRESH_MS - 1;
        f.check();
        check(f.fix() != null && f.fix().lat == 1.32, "age counts from the latest fix");
        // The provider going off clears at once, and tells once
        int before = k.changes;
        f.onUnavailable();
        eq(null, f.fix());
        eq(before + 1, k.changes);
        f.onUnavailable();
        eq(before + 1, k.changes);
        // The clock is the monotonic one, never the wall clock
        String src = read("src/com/zkerhub/link/app/LocationFreshness.java");
        check(src.contains("SystemClock.elapsedRealtime"), "fix age is read from elapsedRealtime");
        check(!src.contains("currentTimeMillis") && !src.contains("nanoTime") && !src.contains("Date"), "no wall clock");
        // Nothing here asks for a permission
        for (String name : new String[] {"LocationFreshness", "CorrectionsActivity", "MapView", "EditorPanel", "GpsInputs"}) {
            check(!read("src/com/zkerhub/link/app/" + name + ".java").contains("requestPermissions"), name + " asks for a permission");
        }
    }

    static void centreOnMe() throws Exception {
        MapGeometry g = MapGeometry.build(fixture(town()));
        MapViewport v = new MapViewport(g);
        v.resize(1000, 600);
        v.zoom(3f, 500, 300);
        double zoom = v.scale();
        // Inside the map
        double x = g.xOf(lon(250));
        double y = g.yOf(lat(0));
        v.centreOn(x, y);
        eq(x, v.centreX());
        eq(y, v.centreY());
        eq(zoom, v.scale());
        near(500, v.screenX(x));
        // Far outside it (a fix 80 km away): the view goes there, empty, with no crash and the same zoom
        double farX = g.xOf(lon(80000));
        double farY = g.yOf(lat(-60000));
        v.centreOn(farX, farY);
        eq(farX, v.centreX());
        eq(zoom, v.scale());
        near(300, v.screenY(farY));
        double[] box = new double[4];
        v.cullBox(box, 2f);
        check(box[0] < farX && farX < box[2], "the fix is inside the frame's box");
        // The dot's place is the geometry's own projection of the fix; Me pans and keeps the zoom
        String act = body("CorrectionsActivity", "private void showMe()");
        check(act.contains("geometry.xOf(") && act.contains("geometry.yOf("), "the dot is placed by the map's projection");
        check(body("CorrectionsActivity", "private void centreOnMe()").contains("mapView.centreOn("), "Me pans the map");
        check(!body("MapViewport", "void centreOn(double x, double y)").contains("scale"), "Me keeps the zoom");
        // When zoomed out, centreOnOrZoom zooms in to the car's location; when already zoomed in closer, it keeps the closer zoom
        v.fit();
        v.zoom(0.5f, 500, 300);
        double wideScale = v.scale();
        v.centreOnOrZoom(x, y, 50);
        eq(x, v.centreX());
        eq(y, v.centreY());
        check(v.scale() > wideScale, "Me zooms in when zoomed out");
        v.zoom(3f, 500, 300);
        double closeScale = v.scale();
        v.centreOnOrZoom(x, y, 50);
        eq(closeScale, v.scale());
    }

    private static String squash(String s) {
        return s.replaceAll("\\s+", "");
    }

    /** U6b: Me and the dot by what they do. The activity cannot run on the JVM, so its glue is pinned by source (a car check covers the screen). */
    static void meBehaviour() throws Exception {
        Ticks k = new Ticks();
        LocationFreshness f = new LocationFreshness(k, k);
        // Me shows only with a fresh fix
        eq(View.GONE, LocationFreshness.meVisibility(f.fix()));
        f.onFix(here(1.3, 103.8));
        eq(View.VISIBLE, LocationFreshness.meVisibility(f.fix()));
        k.t += Theme.LOCATION_FRESH_MS - 1;
        f.check();
        eq(View.VISIBLE, LocationFreshness.meVisibility(f.fix()));
        k.t += 1;
        f.check();
        eq(View.GONE, LocationFreshness.meVisibility(f.fix()));
        f.onFix(here(1.3, 103.8));
        eq(View.VISIBLE, LocationFreshness.meVisibility(f.fix()));
        f.onUnavailable();
        eq(View.GONE, LocationFreshness.meVisibility(f.fix()));
        // Approximate fallback: retains last known fix (or seeded cached/network fix) when GPS goes stale or unavailable
        check(f.isApprox() && f.displayFix() != null, "retains last fix as approximate when GPS unavailable");
        eq(View.VISIBLE, LocationFreshness.meVisibility(f.displayFix()));
        Ticks k2 = new Ticks();
        LocationFreshness f2 = new LocationFreshness(k2, k2);
        f2.setApprox(new CarInputs.Fix(1.35, 103.82, 60, Double.NaN, Double.NaN));
        check(f2.fix() == null && f2.isApprox() && f2.displayFix() != null, "seeded approximate location shows before live GPS");
        f2.onFix(here(1.36, 103.83));
        check(!f2.isApprox() && f2.fix() == f2.displayFix(), "live GPS replaces approximate state");
        // Glowing estimate circle radius clamping across zoom levels
        check(Math.abs(MapView.approxRadiusPx(80, 0.01, 2f) - Theme.MAP_ME_APPROX_MIN_DP * 2f) < 1e-3f, "clamps to min dp when zoomed out");
        check(Math.abs(MapView.approxRadiusPx(500, 2.0, 2f) - Theme.MAP_ME_APPROX_MAX_DP * 2f) < 1e-3f, "clamps to max dp when zoomed in");
        check(Math.abs(MapView.approxRadiusPx(100, 1.0, 2f) - 100f) < 1e-3f, "scales with map accuracy metres in between");
        // A tap pans to the fix and keeps the zoom; a new fix never moves the view by itself
        MapGeometry g = MapGeometry.build(fixture(town()));
        MapViewport v = new MapViewport(g);
        v.resize(1000, 600);
        v.zoom(3f, 500, 300);
        double zoom = v.scale();
        double x0 = v.centreX();
        double y0 = v.centreY();
        f.onFix(here(lat(300), lon(900)));
        f.onFix(here(lat(-200), lon(100)));
        eq(x0, v.centreX());
        eq(y0, v.centreY());
        eq(zoom, v.scale());
        CarInputs.Fix at = f.fix();
        v.centreOn(g.xOf(at.lon), g.yOf(at.lat));
        eq(g.xOf(at.lon), v.centreX());
        eq(g.yOf(at.lat), v.centreY());
        eq(zoom, v.scale());
        f.onFix(here(lat(0), lon(250)));
        eq(g.xOf(at.lon), v.centreX());
        eq(zoom, v.scale());
        // The glue: the freshness class knows no map; the one tap pans and nothing else moves the view
        String own = read("src/com/zkerhub/link/app/LocationFreshness.java");
        for (String bad : new String[] {"MapView", "MapViewport", "centreOn", "fit()", "showBox", "viewport"}) {
            check(!own.contains(bad), "LocationFreshness touches the map: " + bad);
        }
        String act = read("src/com/zkerhub/link/app/CorrectionsActivity.java");
        eq(1, count(act, "mapView.centreOn("));
        eq(1, count(act, "mapView.fit()"));
        eq(1, count(act, "mapView.showBox("));
        eq(1, count(act, ".restore("));
        eq(squash("{CarInputs.Fix f = here.displayFix(); if (f != null && mapView != null && geometry != null) {"
                + " mapView.centreOn(geometry.xOf(f.lon), geometry.yOf(f.lat)); }"), squash(methodBody(act, "private void centreOnMe()")));
        for (String name : new String[] {"private void showMe()", "private void loaded(OsmLimits m, MapGeometry g)"}) {
            String b = methodBody(act, name);
            for (String bad : new String[] {"centreOn", "fit()", "showBox", "viewport", "zoomBy"}) {
                check(!b.contains(bad), name + " moves the view: " + bad);
            }
        }
        // The Me button does one thing: centreOnMe
        int from = act.indexOf("centre = MapUi.gpsCell(this,");
        int to = act.indexOf("centre.setVisibility(View.GONE)");
        check(from > 0 && to > from, "the My location button block");
        eq(squash("centre = MapUi.gpsCell(this, new Runnable() { @Override public void run() { centreOnMe(); } });"), squash(act.substring(from, to)));
        // The listener only redraws the dot and the button
        int l = act.indexOf("new LocationFreshness.Listener()");
        eq(squash("new LocationFreshness.Listener() { @Override public void moved() { showMe(); } }"), squash(act.substring(l, act.indexOf("});", l) + 1)));
        String view = read("src/com/zkerhub/link/app/MapView.java");
        eq(squash("{ viewport.centreOnOrZoom(x, y, Theme.MAP_OPEN_ME_RADIUS_M); syncGrey(); invalidate();"), squash(methodBody(view, "void centreOn(double x, double y)")));
        check(!methodBody(view, "void setMe(double x, double y)").contains("viewport"), "a new dot does not move the view");
    }

    /** U6b: the position and the age timer run only for the Map tab of a screen in front. */
    static void positionOnMapOnly() throws Exception {
        check(LocationFreshness.wanted(true, true), "in front, Map tab");
        check(!LocationFreshness.wanted(true, false), "in front, Edits or Search");
        check(!LocationFreshness.wanted(false, true), "not in front");
        check(!LocationFreshness.wanted(false, false), "neither");
        String act = read("src/com/zkerhub/link/app/CorrectionsActivity.java");
        String show = methodBody(act, "private void showTab(int t)");
        eq(1, count(show, "syncPosition();"));
        check(show.indexOf("tab = t;") >= 0 && show.indexOf("syncPosition();") > show.indexOf("tab = t;"), "the tab is set before the position is synced");
        // Every way to another tab goes through showTab, so every one stops or starts it
        eq(0, count(act, "tab = EDITS") + count(act, "tab = SEARCH") + count(act, "tab = MAP"));
        String sync = methodBody(act, "private void syncPosition()");
        check(sync.contains("tab == MAP"), "the Map tab is the one that wants it");
    }

    static void gpsLifetime() throws Exception {
        String act = read("src/com/zkerhub/link/app/CorrectionsActivity.java");
        String resume = methodBody(act, "protected void onResume()");
        String pause = methodBody(act, "protected void onPause()");
        String sync = methodBody(act, "private void syncPosition()");
        eq(1, count(act, "new GpsInputs("));
        eq(1, count(act, "gps.start("));
        eq(1, count(act, "here.start()"));
        eq(1, count(act, "gps.stop()"));
        eq(1, count(act, "here.stop()"));
        check(sync.contains("new GpsInputs(") && sync.contains("gps.start(here)") && sync.contains("here.start()"), "the one place that starts them");
        check(sync.contains("gps.stop()") && sync.contains("here.stop()") && sync.contains("gps = null"), "and stops them, and lets go of the receiver");
        check(sync.contains("LocationFreshness.wanted(resumed, tab == MAP)"), "wanted only while in front with the Map tab shown");
        check(sync.contains("want && gps == null") && sync.contains("!want && gps != null"), "a second start keeps one receiver; a stop with none does nothing");
        check(resume.contains("resumed = true;") && resume.contains("syncPosition();"), "resume starts them through the one place");
        check(pause.contains("resumed = false;") && pause.contains("syncPosition();"), "pause stops them through the one place");
        check(!resume.contains("gps.start(") && !pause.contains("gps.stop("), "not directly");
        check(!methodBody(act, "protected void onCreate(Bundle saved)").contains("gps.start("), "nothing starts before a resume");
        check(!methodBody(act, "protected void onDestroy()").contains("gps.start("), "nothing starts on destroy");
        // A fix before the map is loaded: loaded() draws what is kept, after the map exists
        String loaded = methodBody(act, "private void loaded(OsmLimits m, MapGeometry g)");
        check(loaded.indexOf("assemble();") >= 0 && loaded.indexOf("showMe();") > loaded.indexOf("assemble();"), "a fix kept before load is shown on load");
        String show = methodBody(act, "private void showMe()");
        check(show.contains("mapView != null") && show.contains("geometry != null"), "showMe is safe before the map is loaded");
        check(show.contains("here.fix()") && show.contains("mapView.clearMe()") && show.contains("LocationFreshness.meVisibility(f)"), "no fix: no dot, no Me");
        check(act.matches("(?s).*LocationFreshness\\.Listener\\(\\) \\{.*showMe\\(\\);.*"), "the freshness listener calls showMe");
        // The dot is only drawn with a fix
        String view = read("src/com/zkerhub/link/app/MapView.java");
        check(methodBody(view, "protected void onDraw(Canvas c)").contains("if (meShown)"), "the dot is drawn only while there is one");
        check(methodBody(view, "void clearMe()").contains("meShown = false"), "clearMe hides it");
        // A second start of the receiver keeps one listener
        check(read("src/com/zkerhub/link/app/GpsInputs.java").contains("if (listener != null) {\n            return;"), "a second start keeps one listener");
    }

    static void quickChips() throws Exception {
        eq(Arrays.asList(30, 40, 50, 60, 70, 80, 90, 110), toList(Theme.MAP_QUICK_LIMITS));
        for (int v : Theme.MAP_QUICK_LIMITS) {
            check(v >= 5 && v <= 160 && v % 5 == 0, v + " is a valid limit");
        }
        for (int start : new int[] {5, 150, 55, 110}) {
            EditorPanel.Pending p = new EditorPanel.Pending();
            p.reset(start);
            eq(start, p.value());
            int filled = 0;
            for (int chip : Theme.MAP_QUICK_LIMITS) {
                filled += p.filled(chip) ? 1 : 0;
                eq(chip == start, p.filled(chip));
            }
            check(filled <= 1, "one chip at most is filled");
            p.pick(70);
            eq(70, p.value());
            check(p.filled(70) && !p.filled(110), "a pick fills its chip");
            p.step(1);
            eq(75, p.value());
            for (int chip : Theme.MAP_QUICK_LIMITS) {
                check(!p.filled(chip), "after a step no chip equals 75");
            }
        }
        EditorPanel.Pending edge = new EditorPanel.Pending();
        edge.reset(160);
        edge.step(1);
        eq(160, edge.value());
        // A chip never writes: the store is untouched until Save, and Save writes what is pending
        OsmLimits map = fixture(town());
        EditStore edits = store(tmpDir());
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch s = cor.stretchOf(0);
        EditorPanel.Pending p = new EditorPanel.Pending();
        p.reset(EditorPanel.initial(edits.forWay(s.ways[0]), s.shown()));
        p.pick(110);
        eq(0, edits.size());
        eq(EditStore.OK, cor.edit(s, p.value(), 20261104));
        eq(110, edits.forWay(s.ways[0]).limit);
        // After Undo the pending value and the chip fill follow the store again
        check(edits.undo(), "undo");
        p.reset(EditorPanel.initial(edits.forWay(s.ways[0]), s.shown()));
        eq(s.shown(), p.value());
        check(!p.filled(110), "the chip fill does not outlive the undone edit");
        // Wiring: a chip touches the pending value only; Save writes it; a redraw resets it and the fill
        String panel = read("src/com/zkerhub/link/app/EditorPanel.java");
        String chips = methodBody(panel, "private void quickChips()");
        check(chips.contains("pending.pick(") && !chips.contains("corrections.edit") && !chips.contains("save()") && !chips.contains("host.changed"),
                "a chip sets the pending value and nothing else");
        check(methodBody(panel, "private void save()").contains("corrections.edit(s, pending.value()"), "Save writes the pending value");
        String refresh = methodBody(panel, "void refresh()");
        check(refresh.contains("pending.reset(initial(") && refresh.contains("markChips()"), "a redraw resets the value and the fill");
        check(methodBody(panel, "private void move(int direction)").contains("markChips()"), "a step moves the fill");
        check(methodBody(panel, "private void markChips()").contains("pending.filled("), "the fill is the pending value");
    }

    static void legend() throws Exception {
        eq(Arrays.asList("No tag", "≤30", "40", "50", "60", "70", "80", "90+", "Edited", "Selected"), Arrays.asList(MapView.legendLabels()));
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            int[] colours = MapView.legendColours();
            eq(MapView.legendLabels().length, colours.length);
            for (int i = 0; i < MapGeometry.BUCKETS; i++) {
                eq(Theme.mapLines[i], colours[i]);
            }
            eq(Theme.mapEdited, colours[MapGeometry.BUCKETS]);
            eq(Theme.mapSelected, colours[MapGeometry.BUCKETS + 1]);
        }
        Theme.apply(false);
        // The bands are the ones the map draws with
        eq(0, MapGeometry.bucket(0));
        eq(1, MapGeometry.bucket(30));
        eq(2, MapGeometry.bucket(40));
        eq(6, MapGeometry.bucket(80));
        eq(7, MapGeometry.bucket(90));
        String act = read("src/com/zkerhub/link/app/CorrectionsActivity.java");
        check(act.contains("MapView.legendColours(coverage, mapView.greyShown())") && act.contains("MapView.legendLabels(coverage, mapView.greyShown())"), "the legend card is built from them");
        // B2: the legend is a card over the map, after the map in the same frame (bottom left), and not a touch target
        String assemble = methodBody(act, "private void assemble()");
        int legend = assemble.indexOf("frame.addView(legendCard, legendAt);");
        check(legend > assemble.indexOf("frame.addView(mapView,"), "the legend card is over the map");
        check(!read("src/com/zkerhub/link/app/LegendView.java").contains("setOnClickListener"), "not a touch target");
    }

    static void zoneText() throws Exception {
        eq("School zone: the limit stays.", EditorPanel.ZONE_TEXT);
        String panel = read("src/com/zkerhub/link/app/EditorPanel.java");
        check(!panel.contains("A school zone keeps its limit"), "one sentence for a school zone");
        String refresh = methodBody(panel, "void refresh()");
        // B2: the zone text is the badge's text (built once with it) and is still said on a save; Save itself is hidden for a zone
        check(methodBody(panel, "EditorPanel(Context context, Corrections corrections, Host host)").contains("badge = Ui.text(context, ZONE_TEXT")
                && refresh.contains("badge.setVisibility(s.zone ? View.VISIBLE : View.GONE)") && methodBody(panel, "private void save()").contains("ZONE_TEXT"), "shown, and said on a save");
        check(refresh.contains("saveButton.setVisibility(s.zone ? View.GONE : View.VISIBLE)"), "no Save for a zone");
        check(refresh.contains("stepper.setVisibility(s.zone ? View.GONE : View.VISIBLE)"), "no stepper for a zone");
        check(refresh.contains("chips.setVisibility(s.zone ? View.GONE : View.VISIBLE)"), "no chips for a zone");
    }

    static void titlesAndHints() throws Exception {
        String act = read("src/com/zkerhub/link/app/CorrectionsActivity.java");
        check(act.contains("Ui.title(this, \"Map and corrections\")"), "the title");
        eq("Type a road name", SearchPanel.HINT);
        String search = read("src/com/zkerhub/link/app/SearchPanel.java");
        check(search.contains("box.setHint(HINT)") && search.contains("line.setText(LINE)"), "the hint and its own line");
        check(!search.contains("note.setText(LINE)"), "the line is not the note");
        check(SearchPanel.LINE.toLowerCase(Locale.ROOT).contains("as you type"), "the line says matches show as you type");
        check(SearchPanel.LINE.length() <= Theme.LABEL_MAX_CHARS, "short");
        String sentence = "No corrections yet. Tap a road on the map and choose its limit.";
        check(EditsList.EMPTY.startsWith(sentence) && EditsList.EMPTY.length() > sentence.length(), "the same sentence, then a how-to");
        String list = read("src/com/zkerhub/link/app/EditsList.java");
        check(list.contains("empty.setGravity(Theme.GRAVITY_CENTER)"), "the empty state is centred");
    }

    /** K68, as changed by U6: LocationFreshness is the one class of the map screen that may hold an Anim.Every, and it holds exactly one. */
    static void oneFreshnessTimer() throws Exception {
        String own = read("src/com/zkerhub/link/app/LocationFreshness.java");
        eq(1, count(own, "new Anim.Every(Theme.Timing.LOCATION_CHECK,"));
        eq(1, count(own, "new Anim.Every("));
        for (String bad : new String[] {"Choreographer", "Anim.Frames", "postInvalidateOnAnimation", "postDelayed", "ValueAnimator", "Timer",
                "postOnAnimation", "scheduleAtFixedRate", "Anim.after"}) {
            check(!own.contains(bad), "LocationFreshness uses " + bad);
        }
        check(methodBody(own, "void stop()").contains("tick.stop()"), "stop stops the timer");
        check(methodBody(own, "void start()").contains("tick.start()"), "start starts it");
        // No other class of the screen holds a timer
        for (String f : new String[] {"MapView", "CorrectionsActivity", "Corrections", "MapViewport", "MapGeometry", "EditStore", "EditorPanel",
                "EditsList", "SearchPanel"}) {
            check(!read("src/com/zkerhub/link/app/" + f + ".java").contains("Anim.Every"), f + " holds a timer");
        }
        // Started with the screen's resume and stopped with its pause, the only places
        String act = read("src/com/zkerhub/link/app/CorrectionsActivity.java");
        eq(1, count(act, "here.start()"));
        eq(1, count(act, "here.stop()"));
    }
}
