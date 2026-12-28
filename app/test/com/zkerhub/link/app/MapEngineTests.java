package com.zkerhub.link.app;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Plain-JVM tests for the map redesign's engine (map-redesign M5, builder 02; refuter-02 rows 1 to 7, 9, 13, 18 and 19): stretch edits
 * kept as way id and metres, untagged roads that are looked up, tapped and edited like any other, an edit that follows a data
 * rebuild without moving to a neighbour, and the memory failure that does not say "damaged". The maps are small fixtures run through
 * the real encoder (node on PATH) with the redesign switch. Rows that need a screen (8, 10 to 12, 14 to 17) are the next build's.
 */
public final class MapEngineTests {
    private static final double SG_LAT = 1.3;
    private static final double SG_LON = 103.8;
    private static final double MY_LAT = 3.1;
    private static final double MY_LON = 101.7;
    private static final double M_PER_DEG = 111195;
    private static final int DATE = 20261112;

    private static Path probeDir;
    private static Path work;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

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

    private static final class Quiet implements DriveController.ChimeSink {
        @Override
        public void play(int volumePct, long lengthMs) {
        }

        @Override
        public void cancel() {
        }
    }

    /** A road in metres east and north of its country's origin (Singapore or the Malaysian one). */
    private static final class Road {
        final long id;
        final boolean my;
        final String highway;
        final String name;
        final String limit;
        final String oneway;
        final double[][] xy;

        Road(long id, boolean my, String highway, String name, String limit, String oneway, double[]... xy) {
            this.id = id;
            this.my = my;
            this.highway = highway;
            this.name = name;
            this.limit = limit;
            this.oneway = oneway;
            this.xy = xy;
        }
    }

    private static double[] p(double x, double y) {
        return new double[] {x, y};
    }

    private static Road my(long id, String highway, String name, String limit, double[]... xy) {
        return new Road(id, true, highway, name, limit, null, xy);
    }

    private static Road sg(long id, String highway, String name, String limit, double[]... xy) {
        return new Road(id, false, highway, name, limit, null, xy);
    }

    private static double lat(boolean my, double y) {
        return (my ? MY_LAT : SG_LAT) + y / M_PER_DEG;
    }

    private static double lon(boolean my, double x) {
        double l0 = my ? MY_LAT : SG_LAT;
        return (my ? MY_LON : SG_LON) + x / (M_PER_DEG * Math.cos(Math.toRadians(l0)));
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        work = Files.createTempDirectory("map-engine-tests");
        passed = 0;
        failures.clear();
        try {
            run("rows 1, 3: an edit on an untagged Malaysian stretch gives the live sign its limit; a plain lookup still finds none", MapEngineTests::untaggedEditUsed);
            run("row 1: no edit, no limit; removing the edit puts the no-limit state back", MapEngineTests::untaggedNoEditNoLimit);
            run("sign-fade L9: an untagged stretch with the owner's edit shows the sign; with the edit removed the hide-when-no-limit option takes it away after 3 s", MapEngineTests::untaggedHides);
            run("row 2: an untagged Malaysian trunk is tapped to one stretch; a remnant beside a tagged road is not offered", MapEngineTests::untaggedTap);
            run("row 3: a new untagged edit is INTACT, found by recordOf; a remnant-only way is still gone", MapEngineTests::untaggedStatus);
            run("row 4: the sheet text says Singapore uses 50 and Malaysia shows no limit", MapEngineTests::noTagText);
            run("row 5: a way cut into A and B: an edit on A never reaches B, and editing B keeps A", MapEngineTests::noLeak);
            run("row 5: Undo and Remove of one stretch leave the other edit alone", MapEngineTests::undoPerStretch);
            run("row 5: an edit of the whole way made before stretches still applies to every stretch; a stretch edit beats it on its own", MapEngineTests::migration);
            run("row 5: the file keeps a whole way as a plain id and a stretch as id:from-to; both read back", MapEngineTests::fileRoundTrip);
            run("row 6: after a rebuild with the junction moved the edit stays on its own metres: partly changed, never on a neighbour", MapEngineTests::rebuildMovedJunction);
            run("row 6: a rebuild that changes nothing, a small shift, a longer way, a removed way", MapEngineTests::rebuildOthers);
            run("M6: an edit applies by the metre of the matched point, never by a piece's midpoint: junction removed, moved either way, only A edited", MapEngineTests::editsByMetre);
            run("M6: an edit that runs to the way's end still honours its start metre", MapEngineTests::tailStartHonoured);
            run("M6: overlapping edits: the narrowest range wins at a metre, in both insertion orders", MapEngineTests::narrowestWins);
            run("M6: the editor finds a whole-way edit on each of its stretches (exact first, then the narrowest that overlaps)", MapEngineTests::editorFindsOverlap);
            run("M6: removing an edit gives back exactly the value the data gives (untagged Malaysia, untagged Singapore, tagged)", MapEngineTests::removalByValue);
            run("M9: a looped way's stretch is saved as its own two ranges, never the whole way; an edit of it stays off the stretches between", MapEngineTests::loopStretch);
            run("M9: the real loop stretches 24435, 117080 and 130829: an edit covers their records and no other record of the way", MapEngineTests::realLoopStretches);
            run("M9: Remove on a stretch takes only its metres out of a partial edit; the other stretches keep theirs", MapEngineTests::partialRemove);
            run("M9: range end is exclusive, the matched metre is clamped to its record, the holding edit is the narrowest one that holds the stretch", MapEngineTests::rangeEdges);
            run("M9: an edit from a metre to the way's end has its start checked on a rebuild", MapEngineTests::tailStartStatus);
            run("row 7: dual carriageway: an edit on one carriageway is not used by the other; a tap between offers both, each its own lines", MapEngineTests::dualCarriageway);
            run("row 7: a Singapore untagged stretch is cut, named and edited the same way", MapEngineTests::singaporeStretch);
            run("row 9: the map's bounds contain an untagged trunk far from every tagged road", MapEngineTests::boundsHoldUntagged);
            run("row 13: an out-of-memory load says memory, not damaged; a bad file says damaged; the screen shows each", MapEngineTests::memoryNotDamaged);
            run("M10 T1: the narrower edit wins at a metre whichever was made first; saving Q again changes Q's own edit, no third one", MapEngineTests::m10Narrowest);
            run("M10 T2: Remove on the inner edit shows the wide one again over every metre", MapEngineTests::m10RemoveInner);
            run("M10 T3: old 0-400 edit, B set, Remove A and C, Undo: B 60, A none, C 80; the piece keeps id and time", MapEngineTests::m10RemoveAC);
            run("M10 T4: the older edit's limit changed later keeps its time: B still 60 after Remove A and C", MapEngineTests::m10OlderLimitChanged);
            run("M10 T5: identical ranges, different times: the later wins, removing it shows the older, a file's order does not decide", MapEngineTests::m10IdenticalRanges);
            run("M10 T6: partial remove, Undo, remove again: the same pieces and ids, also across a restart", MapEngineTests::m10UndoRedo);
            run("M10 T7: loop stretch set, Remove, Undo (twice): the exact metres and id each time", MapEngineTests::m10LoopExact);
            run("M10 T8: Remove from the Edits list takes every piece; a partial Remove keeps the edit's other ways; an old handle finds it by id", MapEngineTests::m10ListRemove);
            run("M10 T9: a piece starts and ends exactly at a record boundary: start inclusive, end exclusive, no 1 m offset", MapEngineTests::m10Boundaries);
            run("M10a: an old file's Undo is cleared by the upgrade (refuter-06's file)", MapEngineTests::m10aOldUndo);
            run("M10a: the sheet shows the day the limit was last changed; creation date and time stay", MapEngineTests::m10aChangedDate);
            run("M10 T10: a file without ids loads with ids and times in file order, saves, reloads and saves to the same bytes", MapEngineTests::m10OldFile);
            run("row 19: limits.bin at most 7 MB (M8, R2) and the background at most 300 KB; the real map has stretches", MapEngineTests::sizes);
        } finally {
            deleteTree(work);
        }
        System.out.println("map engine tests: " + passed + " passed, " + failures.size() + " failed");
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " map engine tests failed: " + failures);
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
            System.out.println("ok   map engine " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL map engine " + name + ": " + t);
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

    /* ------------------------------------------------------------------ fixtures */

    private static String json(List<Road> roads) {
        StringBuilder json = new StringBuilder("{\"osm3s\":{\"timestamp_osm_base\":\"2026-11-12T12:00:00Z\"},\"elements\":[");
        for (int i = 0; i < roads.size(); i++) {
            Road w = roads.get(i);
            json.append(i == 0 ? "" : ",").append("{\"type\":\"way\",\"id\":").append(w.id).append(",\"tags\":{\"highway\":\"").append(w.highway).append('"');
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
                json.append(k == 0 ? "" : ",").append(String.format(Locale.ROOT, "{\"lat\":%.7f,\"lon\":%.7f}", lat(w.my, w.xy[k][1]), lon(w.my, w.xy[k][0])));
            }
            json.append("]}");
        }
        return json.append("]}").toString();
    }

    /** The bytes of a limits.bin built with the redesign switch from these roads. */
    private static byte[] build(Road... roads) throws Exception {
        List<Road> sg = new ArrayList<>();
        List<Road> my = new ArrayList<>();
        for (Road r : roads) {
            (r.my ? my : sg).add(r);
        }
        Path sgFile = Files.createTempFile(work, "sg", ".json");
        Path myFile = Files.createTempFile(work, "my", ".json");
        Path out = Files.createTempFile(work, "roads", ".bin");
        Files.write(sgFile, json(sg).getBytes(StandardCharsets.UTF_8));
        Files.write(myFile, json(my).getBytes(StandardCharsets.UTF_8));
        Path script = probeDir.resolve("..").resolve("tools").resolve("osm-limits").resolve("build.mjs").normalize();
        Process proc = new ProcessBuilder("node", script.toString(), "--redesign", "--no-zones", "--include-service", "--from", sgFile.toString(),
                "--my-from", myFile.toString(), "--out", out.toString()).redirectErrorStream(true).start();
        java.io.ByteArrayOutputStream log = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = proc.getInputStream().read(buf)) > 0) {
            log.write(buf, 0, n);
        }
        check(proc.waitFor() == 0, "encoder failed: " + new String(log.toByteArray(), StandardCharsets.UTF_8));
        return Files.readAllBytes(out);
    }

    private static OsmLimits map(Road... roads) throws Exception {
        return OsmLimits.parse(build(roads));
    }

    /**
     * The Malaysian fixture of rows 1 to 6: an untagged trunk, "Federal Route" (way 100), 400 m east, which a tagged road (101)
     * crosses at x = 200 (or at {@code junctionX}), so it is cut into stretches A (west) and B (east).
     */
    private static Road[] trunk(double junctionX) {
        return new Road[] {
            my(100, "trunk", "Federal Route", null, p(0, 0), p(junctionX, 0), p(400, 0)),
            my(101, "primary", "Jalan Silang", "60", p(junctionX, -150), p(junctionX, 0), p(junctionX, 150)),
        };
    }

    private static final double WEST = 100;
    private static final double EAST = 300;

    private static CarInputs.Fix fix(boolean my, double x, double y, double kmh, double bearing) {
        return new CarInputs.Fix(lat(my, y), lon(my, x), 5, kmh / 3.6, bearing);
    }

    private static Corrections.Stretch stretchAt(Corrections cor, boolean my, double x, double y) {
        List<Corrections.Stretch> found = cor.at(lat(my, y), lon(my, x), 15, 6);
        check(!found.isEmpty(), "a tap at " + x + "," + y + " finds a stretch");
        return found.get(0);
    }

    /* ------------------------------------------------------------------ rows */

    static void untaggedEditUsed() throws Exception {
        OsmLimits map = map(trunk(200));
        check(map.untaggedStretches(), "the fixture has stretches");
        Corrections cor = new Corrections(map, new EditStore());
        Corrections.Stretch a = stretchAt(cor, true, WEST, 0);
        check(map.noLimit(a.records[0]) && a.original == 0 && a.malaysia, "stretch A is an untagged Malaysian one");
        eq(EditStore.OK, cor.edit(a, 80, DATE));
        // The plain lookup keeps its old contract: an untagged road is no limit
        eq(null, map.lookup(lat(true, 0), lon(true, WEST), Double.NaN, 5));
        OsmLimits.Result r = map.lookup(lat(true, 0), lon(true, WEST), Double.NaN, 5, true);
        check(r != null && r.untagged && r.limitKmh == 0, "the untagged road comes back when asked: " + r);
        EditStore.Edit e = cor.edits().applies(map, r);
        check(e != null && e.limit == 80, "the edit applies mid-way");
        // The live sign
        Clock clock = new Clock();
        DriveController c = new DriveController(map, clock, Settings.defaults().toBuilder().signBadge(true).build(), new Quiet());
        c.setEdits(cor.edits());
        c.start();
        c.onFix(fix(true, WEST, 0, 60, 90));
        eq("80", c.state().osmText);
        check(c.state().osmEdited, "marked edited");
        check(!c.state().osmDefault, "an edited limit is never the default 50");
    }

    static void untaggedNoEditNoLimit() throws Exception {
        OsmLimits map = map(trunk(200));
        Corrections cor = new Corrections(map, new EditStore());
        Clock clock = new Clock();
        DriveController c = new DriveController(map, clock, Settings.defaults(), new Quiet());
        c.setEdits(cor.edits());
        c.start();
        c.onFix(fix(true, WEST, 0, 60, 90));
        check(!"80".equals(c.state().osmText) && !"50".equals(c.state().osmText), "no edit, no limit: " + c.state().osmText);
        eq(EditStore.OK, cor.edit(stretchAt(cor, true, WEST, 0), 80, DATE));
        c.editsChanged();
        clock.t += 1000;
        c.onFix(fix(true, WEST, 0, 60, 90));
        eq("80", c.state().osmText);
        // B was never edited
        clock.t += 1000;
        c.onFix(fix(true, EAST, 0, 60, 90));
        check(!"80".equals(c.state().osmText), "the next stretch has no limit: " + c.state().osmText);
        // Remove the edit: back to no limit, at once
        clock.t += 1000;
        c.onFix(fix(true, WEST, 0, 60, 90));
        eq("80", c.state().osmText);
        check(cor.edits().remove(cor.editOf(stretchAt(cor, true, WEST, 0))), "removed");
        c.editsChanged();
        check(!"80".equals(c.state().osmText), "removing the edit gives no limit again: " + c.state().osmText);
    }

    /** sign-fade L9 (SF4): the edit gives the sign its limit, so it shows; removing it is no limit, and the option hides the sign 3 s later (L1). */
    static void untaggedHides() throws Exception {
        OsmLimits map = map(trunk(200));
        Corrections cor = new Corrections(map, new EditStore());
        Clock clock = new Clock();
        DriveController c = new DriveController(map, clock, Settings.defaults(), new Quiet());
        c.setEdits(cor.edits());
        c.start();
        SignRest.Config hide = new SignRest.Config(true, false, 60, 5, false, 40, 30);
        c.places(new SignRest.Place(hide, true, false, 100), new SignRest.Place(hide, true, false, 100));
        eq(EditStore.OK, cor.edit(stretchAt(cor, true, WEST, 0), 80, DATE));
        c.editsChanged();
        RailState s = null;
        for (int i = 0; i < 20; i++) {
            clock.t += 250;
            if (i % 4 == 0) {
                c.onFix(fix(true, WEST, 0, 60, 90));
            }
            s = c.state();
        }
        eq("80", s.hudText);
        check(!s.restHidden && !s.hudRestHidden && s.fade == 1, "L9: the owner's limit shows the sign");
        check(cor.edits().remove(cor.editOf(stretchAt(cor, true, WEST, 0))), "removed");
        c.editsChanged();
        long gone = -1;
        for (int i = 0; i < 40; i++) {
            clock.t += 250;
            if (i % 4 == 0) {
                c.onFix(fix(true, WEST, 0, 60, 90));
            }
            s = c.state();
            if (i == 10) {
                check(!s.hudHas && !s.restHidden, "L1: 2.75 s after the edit went the dash still shows");
            }
            if (s.restHidden && gone < 0) {
                gone = i;
            }
        }
        check(gone >= 12 && gone <= 17, "L1: hidden about 3 s after the limit was lost, not before: step " + gone);
        check(s.restHidden && s.hudRestHidden, "L1: both places hide");
    }

    static void untaggedTap() throws Exception {
        // 100 is an untagged trunk, 102 an untagged residential road beside the tagged 101 (only a remnant), 103 far away
        OsmLimits map = map(my(100, "trunk", "Federal Route", null, p(0, 0), p(400, 0)),
                my(101, "primary", "Jalan Silang", "60", p(0, 200), p(400, 200)),
                my(102, "residential", "Lorong Tepi", null, p(0, 215), p(400, 215)));
        Corrections cor = new Corrections(map, new EditStore());
        List<Corrections.Stretch> hit = cor.at(lat(true, 0), lon(true, 200), 60, 6);
        eq(1, hit.size());
        eq("Federal Route", hit.get(0).road);
        eq(1, hit.get(0).ways.length);
        eq(100L, hit.get(0).ways[0]);
        // A wide tap, as at 50 m per pixel (about 100 m), still finds the trunk
        check(!cor.at(lat(true, 0), lon(true, 200), 100, 6).isEmpty(), "a wide tap finds the trunk");
        // Beside the tagged road the remnant of 102 is not a stretch: the tap offers the tagged road only
        List<Corrections.Stretch> near = cor.at(lat(true, 207), lon(true, 200), 20, 6);
        check(!near.isEmpty(), "the tagged road is offered");
        for (Corrections.Stretch s : near) {
            check(s.ways[0] != 102, "the remnant of way 102 is not offered");
        }
        int remnant = map.recordOfWay(102);
        check(remnant < 0 || map.noLimit(remnant) && !map.editable(remnant), "102 is no stretch");
    }

    static void untaggedStatus() throws Exception {
        OsmLimits map = map(trunk(200));
        Corrections cor = new Corrections(map, new EditStore());
        Corrections.Stretch a = stretchAt(cor, true, WEST, 0);
        eq(EditStore.OK, cor.edit(a, 80, DATE));
        EditStore.Edit e = cor.editOf(a);
        check(e != null, "the edit of the stretch is found");
        eq(Corrections.INTACT, Corrections.status(map, e));
        check(Corrections.recordOf(map, e) >= 0, "the map can centre on it");
        eq(map.recordOfWay(100), Corrections.recordOf(map, e));
        // A way that is only a remnant (an untagged residential beside a tagged road) is not a road to edit
        OsmLimits plain = map(my(100, "primary", "Jalan Besar", "60", p(0, 0), p(400, 0)), my(102, "residential", null, null, p(0, 12), p(400, 12)));
        int rem = plain.recordOfWay(102);
        check(rem >= 0 && plain.noLimit(rem) && !plain.editable(rem), "102 is a remnant");
        eq(Corrections.GONE, Corrections.status(plain, new EditStore.Edit(new long[] {102}, "x", 0, 70, DATE)));
    }

    static void noTagText() throws Exception {
        OsmLimits map = map(my(100, "trunk", "Federal Route", null, p(0, 0), p(300, 0)),
                sg(200, "residential", "Lorong Satu", null, p(0, 0), p(300, 0)),
                sg(201, "primary", "Jalan Raya", "70", p(0, 300), p(300, 300)));
        Corrections cor = new Corrections(map, new EditStore());
        eq("No limit tag (no limit shown)", stretchAt(cor, true, 150, 0).mapText());
        eq("No limit tag (the app uses 50)", stretchAt(cor, false, 150, 0).mapText());
        eq("70 km/h", stretchAt(cor, false, 150, 300).mapText());
        String panel = new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/EditorPanel.java")), StandardCharsets.UTF_8);
        check(panel.contains("append(s.mapText())") && !panel.contains("(no tag, the default)"), "the sheet uses the stretch's own words");
    }

    static void noLeak() throws Exception {
        OsmLimits map = map(trunk(200));
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch a = stretchAt(cor, true, WEST, 0);
        Corrections.Stretch b = stretchAt(cor, true, EAST, 0);
        check(a.id != b.id && a.ways[0] == b.ways[0], "one way, two stretches");
        eq(EditStore.OK, cor.edit(a, 80, DATE));
        OsmLimits.Result ra = map.lookup(lat(true, 0), lon(true, WEST), Double.NaN, 5, true);
        OsmLimits.Result rb = map.lookup(lat(true, 0), lon(true, EAST), Double.NaN, 5, true);
        check(edits.applies(map, ra) != null, "A is edited");
        eq(null, edits.applies(map, rb));
        eq(null, cor.editOf(b));
        eq(EditStore.OK, cor.edit(b, 90, DATE));
        eq(2, edits.size());
        eq(80, edits.applies(map, ra).limit);
        eq(90, edits.applies(map, rb).limit);
        eq(80, cor.editOf(a).limit);
        eq(90, cor.editOf(b).limit);
        // Changing A changes A only
        eq(EditStore.OK, cor.edit(a, 70, DATE));
        eq(2, edits.size());
        eq(70, edits.applies(map, ra).limit);
        eq(90, edits.applies(map, rb).limit);
    }

    static void undoPerStretch() throws Exception {
        OsmLimits map = map(trunk(200));
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch a = stretchAt(cor, true, WEST, 0);
        Corrections.Stretch b = stretchAt(cor, true, EAST, 0);
        cor.edit(a, 80, DATE);
        cor.edit(b, 90, DATE);
        check(edits.undo(), "undo B");
        eq(1, edits.size());
        eq(80, cor.editOf(a).limit);
        eq(null, cor.editOf(b));
        cor.edit(b, 90, DATE);
        check(edits.remove(cor.editOf(b)), "remove B");
        eq(80, cor.editOf(a).limit);
        check(edits.undo(), "undo the removal");
        eq(90, cor.editOf(b).limit);
        eq(80, cor.editOf(a).limit);
    }

    static void migration() throws Exception {
        OsmLimits map = map(trunk(200));
        // An edit from before: the whole of way 100, written as a plain id
        EditStore old = new EditStore();
        old.put("Federal Route", new long[] {100}, 0, 70, DATE);
        OsmLimits.Result ra = map.lookup(lat(true, 0), lon(true, WEST), Double.NaN, 5, true);
        OsmLimits.Result rb = map.lookup(lat(true, 0), lon(true, EAST), Double.NaN, 5, true);
        eq(70, old.applies(map, ra).limit);
        eq(70, old.applies(map, rb).limit);
        eq(Corrections.INTACT, Corrections.status(map, old.forWay(100)));
        // A new edit of stretch A wins on A and leaves B with the old one
        Corrections cor = new Corrections(map, old);
        eq(EditStore.OK, cor.edit(stretchAt(cor, true, WEST, 0), 80, DATE));
        eq(80, old.applies(map, ra).limit);
        eq(70, old.applies(map, rb).limit);
        eq(2, old.size());
    }

    static void fileRoundTrip() throws Exception {
        File dir = Files.createTempDirectory(work, "store").toFile();
        EditStore s = new EditStore(new File(dir, "edits.txt"));
        s.put("Whole", new long[] {1, 2}, 0, 70, DATE);
        s.put("Part", new long[] {100}, new int[] {0}, new int[] {203}, 0, 80, DATE);
        s.put("Tail", new long[] {100}, new int[] {203}, new int[] {EditStore.WHOLE}, 0, 90, DATE);
        String text = new String(Files.readAllBytes(new File(dir, "edits.txt").toPath()), StandardCharsets.UTF_8);
        // Each line ends with the edit's id and creation time (M10)
        check(text.contains("\t1,2\tWhole\t1\t"), "a whole way stays a plain id: " + text);
        check(text.contains("\t100:0-203\tPart\t2\t"), "a stretch is id:from-to: " + text);
        // A tail that runs to the end of the way is not a whole way: it keeps its start
        check(text.contains("\t100:203-\tTail\t3\t"), "the tail keeps its start: " + text);
        EditStore back = new EditStore(new File(dir, "edits.txt"));
        check(back.load(), "reads back");
        eq(3, back.size());
        eq(80, ownOf(back, 100, 0, 203).limit);
        eq(90, ownOf(back, 100, 203, EditStore.WHOLE).limit);
        eq(70, back.forWay(2).limit);
        // A file of an older version of the app (plain ids only) is read as whole ways
        Path oldFile = dir.toPath().resolve("old.txt");
        String body = "ZLE1\nE\t60\t70\t20261104\t1,2\tJalan Besar\n";
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        Files.write(oldFile, (body + "END\t1\t" + crc.getValue() + "\n").getBytes(StandardCharsets.UTF_8));
        EditStore older = new EditStore(oldFile.toFile());
        check(older.load(), "an old file reads");
        eq(1, older.size());
        eq(EditStore.WHOLE, older.forWay(1).to[0]);
        eq(EditStore.WHOLE, older.forWay(2).to[1]);
    }

    static void rebuildMovedJunction() throws Exception {
        OsmLimits before = map(trunk(200));
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(before, edits);
        Corrections.Stretch a = stretchAt(cor, true, WEST, 0);
        eq(EditStore.OK, cor.edit(a, 80, DATE));
        EditStore.Edit e = cor.editOf(a);
        eq(Corrections.INTACT, Corrections.status(before, e));
        // The rebuilt data has the crossing road 60 m further east: stretch A is now 260 m long
        OsmLimits after = map(trunk(260));
        eq(Corrections.PARTLY_CHANGED, Corrections.status(after, e));
        OsmLimits.Result west = after.lookup(lat(true, 0), lon(true, WEST), Double.NaN, 5, true);
        OsmLimits.Result inGap = after.lookup(lat(true, 0), lon(true, 230), Double.NaN, 5, true);
        OsmLimits.Result east = after.lookup(lat(true, 0), lon(true, EAST), Double.NaN, 5, true);
        // The edit covers the metres it was made on; the stretch that now holds them is edited, the neighbour is not
        check(edits.applies(after, west) != null, "the west part is still edited");
        eq(null, edits.applies(after, east));
        check(inGap != null && inGap.record == west.record, "the moved part is one stretch with the west");
        // And the other way: the crossing road 60 m further west cuts A short
        OsmLimits shorter = map(trunk(140));
        eq(Corrections.PARTLY_CHANGED, Corrections.status(shorter, e));
        // Metres 140 to 200 are in the neighbour now, but they were A's when it was made (M6: by metre); the neighbour's own metres are not
        OsmLimits.Result mid = shorter.lookup(lat(true, 0), lon(true, 170), Double.NaN, 5, true);
        check(edits.applies(shorter, mid) != null, "A's own metres 140 to 200 are still edited");
        OsmLimits.Result beyond = shorter.lookup(lat(true, 0), lon(true, 250), Double.NaN, 5, true);
        eq(null, edits.applies(shorter, beyond));
        check(edits.applies(shorter, shorter.lookup(lat(true, 0), lon(true, 70), Double.NaN, 5, true)) != null, "the west of it is edited");
    }

    /** The edit of a store that has exactly this range of a way, or null (a test's own lookup: the store never finds edits by range). */
    private static EditStore.Edit ownOf(EditStore edits, long way, int from, int to) {
        for (EditStore.Edit e : edits.all()) {
            if (e.ownTo(new long[] {way}, new int[] {from}, new int[] {to})) {
                return e;
            }
        }
        return null;
    }

    /** The limit of the edit that applies at x metres east on the trunk (untagged roads included), or -1 for none. */
    private static int appliedAt(OsmLimits map, EditStore edits, double x) {
        OsmLimits.Result r = map.lookup(lat(true, 0), lon(true, x), Double.NaN, 5, true);
        check(r != null, "the road is found at " + x);
        EditStore.Edit e = edits.applies(map, r);
        return e == null ? -1 : e.limit;
    }

    static void editsByMetre() throws Exception {
        // Edits of A (0 to 200) and B (200 on), made on the data with the junction at 200
        OsmLimits original = map(trunk(200));
        EditStore both = new EditStore();
        Corrections cor = new Corrections(original, both);
        eq(EditStore.OK, cor.edit(stretchAt(cor, true, WEST, 0), 80, DATE));
        EditStore onlyA = new EditStore();
        Corrections corA = new Corrections(original, onlyA);
        eq(EditStore.OK, corA.edit(stretchAt(corA, true, WEST, 0), 80, DATE));
        eq(EditStore.OK, cor.edit(stretchAt(cor, true, EAST, 0), 90, DATE));
        // Junction removed: the way is one stretch of 400 m. A keeps its 200 m; the metres it never covered show no edit
        OsmLimits removed = map(my(100, "trunk", "Federal Route", null, p(0, 0), p(400, 0)));
        eq(80, appliedAt(removed, onlyA, 100));
        eq(-1, appliedAt(removed, onlyA, 350));
        eq(80, appliedAt(removed, both, 100));
        eq(90, appliedAt(removed, both, 350));
        // Junction moved east to 260: the owner's B metres (200 on) keep B's limit, A's edit does not spread over them
        OsmLimits east = map(trunk(260));
        eq(80, appliedAt(east, both, 150));
        eq(90, appliedAt(east, both, 230));
        eq(90, appliedAt(east, both, 350));
        eq(80, appliedAt(east, onlyA, 150));
        eq(-1, appliedAt(east, onlyA, 230));
        eq(-1, appliedAt(east, onlyA, 350));
        // Junction moved west to 140: A's edit still covers its own metres 140 to 200, and no more
        OsmLimits west = map(trunk(140));
        eq(80, appliedAt(west, onlyA, 70));
        eq(80, appliedAt(west, onlyA, 170));
        eq(-1, appliedAt(west, onlyA, 250));
        eq(90, appliedAt(west, both, 250));
        // The live sign follows by value: 350 on the one 400 m stretch is not edited, 100 is
        Clock clock = new Clock();
        DriveController c = new DriveController(removed, clock, Settings.defaults(), new Quiet());
        c.setEdits(onlyA);
        c.start();
        c.onFix(fix(true, 350, 0, 60, 90));
        check(!"80".equals(c.state().osmText), "350 m is not A's: " + c.state().osmText);
        clock.t += 1000;
        c.onFix(fix(true, 100, 0, 60, 90));
        eq("80", c.state().osmText);
    }

    static void tailStartHonoured() throws Exception {
        OsmLimits map = map(trunk(200));
        EditStore edits = new EditStore();
        // An edit of the metres from 200 to the way's end (B) only
        eq(EditStore.OK, edits.put("Federal Route", new long[] {100}, new int[] {200}, new int[] {EditStore.WHOLE}, 0, 90, DATE));
        eq(-1, appliedAt(map, edits, WEST));
        eq(90, appliedAt(map, edits, EAST));
        // On a map where the way is one stretch, its first metres are still not covered
        OsmLimits one = map(my(100, "trunk", "Federal Route", null, p(0, 0), p(400, 0)));
        eq(-1, appliedAt(one, edits, 100));
        eq(90, appliedAt(one, edits, 300));
    }

    static void narrowestWins() throws Exception {
        OsmLimits map = map(my(100, "trunk", "Federal Route", null, p(0, 0), p(400, 0)));
        long[] way = {100};
        for (int order = 0; order < 2; order++) {
            EditStore edits = new EditStore();
            if (order == 0) {
                edits.put("Wide", way, new int[] {0}, new int[] {300}, 0, 70, DATE);
                edits.put("Narrow", way, new int[] {100}, new int[] {200}, 0, 80, DATE);
            } else {
                edits.put("Narrow", way, new int[] {100}, new int[] {200}, 0, 80, DATE);
                edits.put("Wide", way, new int[] {0}, new int[] {300}, 0, 70, DATE);
            }
            eq(2, edits.size());
            eq(80, appliedAt(map, edits, 150));
            eq(70, appliedAt(map, edits, 50));
            eq(70, appliedAt(map, edits, 250));
            eq(-1, appliedAt(map, edits, 350));
        }
        // A whole-way edit and a stretch edit, in both orders
        OsmLimits cut = map(trunk(200));
        for (int order = 0; order < 2; order++) {
            EditStore edits = new EditStore();
            Corrections cor = new Corrections(cut, edits);
            Corrections.Stretch a = stretchAt(cor, true, WEST, 0);
            if (order == 0) {
                edits.put("Federal Route", way, 0, 70, DATE);
                cor.edit(a, 80, DATE);
            } else {
                cor.edit(a, 80, DATE);
                edits.put("Federal Route", way, 0, 70, DATE);
            }
            eq(80, appliedAt(cut, edits, WEST));
            eq(70, appliedAt(cut, edits, EAST));
        }
    }

    static void editorFindsOverlap() throws Exception {
        OsmLimits map = map(trunk(200));
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch a = stretchAt(cor, true, WEST, 0);
        Corrections.Stretch b = stretchAt(cor, true, EAST, 0);
        // An edit made before stretches: the whole of the way
        edits.put("Federal Route", new long[] {100}, 0, 70, DATE);
        EditStore.Edit old = edits.forWay(100);
        check(cor.editOf(a) == old && cor.editOf(b) == old, "the old whole-way edit shows on each stretch");
        check(!cor.exact(a, old) && Corrections.wholeRoad(old), "and is the whole road's, not the stretch's own");
        eq("Set for the whole road: 70 km/h, set 2026-11-12", Corrections.yoursText(old, false));
        eq("Remove for the whole road", Corrections.removeText(old, false));
        eq("Change", Corrections.saveText(old, false));
        // Saving a limit on A adds a stretch edit and keeps the whole-way edit for the rest
        eq(EditStore.OK, cor.edit(a, 80, DATE));
        eq(2, edits.size());
        EditStore.Edit own = cor.editOf(a);
        check(own != old && own.limit == 80 && cor.exact(a, own), "A shows its own edit now");
        check(cor.editOf(b) == old, "B still shows the whole-way edit");
        eq("Yours: 80 km/h, set 2026-11-12", Corrections.yoursText(own, true));
        eq("Remove edit", Corrections.removeText(own, true));
        eq("Save", Corrections.saveText(own, true));
        // Remove on B (only the whole-way edit) removes the whole road's edit; A keeps its own
        check(edits.remove(cor.editOf(b)), "removed for the whole road");
        eq(1, edits.size());
        check(cor.editOf(a) == own && cor.editOf(b) == null, "A keeps its edit, B has none");
        // An edit of part of a stretch (neither exact nor the whole road) is found on the stretch it overlaps, and only there
        EditStore partial = new EditStore();
        Corrections cp = new Corrections(map, partial);
        partial.put("Federal Route", new long[] {100}, new int[] {50}, new int[] {120}, 0, 60, DATE);
        check(cp.editOf(a) != null && cp.editOf(b) == null, "an overlapping part is found on A only");
        check(!Corrections.wholeRoad(cp.editOf(a)), "it is not the whole road's");
        eq("Set on part of this road: 60 km/h, set 2026-11-12", Corrections.yoursText(cp.editOf(a), false));
        eq("Remove edit", Corrections.removeText(cp.editOf(a), false));
        // The sheet uses these words and the edit it found
        String panel = new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/EditorPanel.java")), StandardCharsets.UTF_8);
        check(panel.contains("Corrections.yoursText(e, exact)") && panel.contains("Corrections.removeText(e, exact)")
                && panel.contains("Corrections.saveText(e, exact)"), "the sheet takes its words from Corrections");
        check(panel.contains("corrections.exact(s, e)"), "the sheet knows whether the edit is the stretch's own");
    }

    static void removalByValue() throws Exception {
        // Untagged Malaysia: no limit, an edit, no limit again: the sign shows what it showed at first, never 0
        OsmLimits my = map(trunk(200));
        Corrections cor = new Corrections(my, new EditStore());
        Clock clock = new Clock();
        DriveController c = new DriveController(my, clock, Settings.defaults().toBuilder().signBadge(true).build(), new Quiet());
        c.setEdits(cor.edits());
        c.start();
        c.onFix(fix(true, WEST, 0, 60, 90));
        String before = c.state().osmText;
        check(!"0".equals(before) && !"80".equals(before), "the untagged start: " + before);
        eq(EditStore.OK, cor.edit(stretchAt(cor, true, WEST, 0), 80, DATE));
        c.editsChanged();
        clock.t += 1000;
        c.onFix(fix(true, WEST, 0, 60, 90));
        eq("80", c.state().osmText);
        check(cor.edits().remove(cor.editOf(stretchAt(cor, true, WEST, 0))), "removed");
        c.editsChanged();
        eq(before, c.state().osmText);
        check(!c.state().osmEdited, "not marked edited");
        clock.t += 1000;
        c.onFix(fix(true, WEST, 0, 60, 90));
        eq(before, c.state().osmText);
        // Untagged Singapore: the default 50 comes back
        OsmLimits sgMap = map(sg(200, "residential", "Lorong Satu", null, p(0, 0), p(200, 0), p(400, 0)),
                sg(201, "secondary", "Jalan Silang", "60", p(200, -100), p(200, 0), p(200, 100)));
        Corrections sc = new Corrections(sgMap, new EditStore());
        DriveController d = new DriveController(sgMap, clock, Settings.defaults().toBuilder().signBadge(true).build(), new Quiet());
        d.setEdits(sc.edits());
        d.start();
        d.onFix(fix(false, 100, 0, 60, 90));
        eq("50", d.state().osmText);
        check(d.state().osmDefault, "the default is marked");
        eq(EditStore.OK, sc.edit(stretchAt(sc, false, 100, 0), 40, DATE));
        d.editsChanged();
        eq("40", d.state().osmText);
        check(sc.edits().remove(sc.editOf(stretchAt(sc, false, 100, 0))), "removed");
        d.editsChanged();
        eq("50", d.state().osmText);
        check(d.state().osmDefault && !d.state().osmEdited, "the default again, not edited");
        // A tagged road: the map's own 60 comes back
        clock.t += 1000;
        d.onFix(fix(false, 200, 60, 60, 0));
        eq("60", d.state().osmText);
        eq(EditStore.OK, sc.edit(stretchAt(sc, false, 200, 60), 80, DATE));
        d.editsChanged();
        eq("80", d.state().osmText);
        check(sc.edits().remove(sc.editOf(stretchAt(sc, false, 200, 60))), "removed");
        d.editsChanged();
        eq("60", d.state().osmText);
        check(!d.state().osmEdited && !d.state().osmDefault, "the map's own 60");
    }


    /* ------------------------------------------------------------------ M9 (refuter-04) */

    /** What the live sign reads at a point of the Malaysian fixtures, or -1 for no edit. */
    private static int appliedXY(OsmLimits map, EditStore edits, double x, double y) {
        OsmLimits.Result r = map.lookup(lat(true, y), lon(true, x), Double.NaN, 5, true);
        check(r != null, "the road is found at " + x + "," + y);
        EditStore.Edit e = edits.applies(map, r);
        return e == null ? -1 : e.limit;
    }

    /**
     * A closed untagged way (100, a ring of 200 m sides) cut at two junctions: metres 0 to 200 (P1), 200 to 600 (P2), 600 to 800
     * (P3). Way 103 of the same class and name ends at the ring's start, which makes that node a join, so P1 and P3 are one stretch
     * (with way 103) and P2, another stretch, lies between: the loop of refuter-04.
     */
    private static Road[] loop() {
        return new Road[] {
            my(100, "trunk", "Ring Road", null, p(0, 0), p(200, 0), p(200, 200), p(0, 200), p(0, 0)),
            my(101, "primary", "Jalan Satu", "60", p(200, -150), p(200, 0)),
            my(102, "primary", "Jalan Dua", "60", p(-150, 200), p(0, 200)),
            my(103, "trunk", "Ring Road", null, p(-100, 0), p(0, 0)),
        };
    }

    static void loopStretch() throws Exception {
        OsmLimits map = map(loop());
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch l = stretchAt(cor, true, 100, 0);
        Corrections.Stretch m = stretchAt(cor, true, 200, 100);
        eq(3, l.records.length);
        eq(1, m.records.length);
        check(l.records[0] + 1 == m.records[0] && m.records[0] + 1 == l.records[1], "the other stretch lies between the loop's two records");
        // The loop stretch keeps its two ranges on the ring and is not the whole way
        eq(3, l.ways.length);
        check(l.ways[0] == 100 && l.ways[1] == 100 && l.ways[2] == 103, "two ranges on the ring, then way 103");
        check(l.from[2] == 0 && l.to[2] == EditStore.WHOLE, "way 103 is whole");
        check(l.to[0] != EditStore.WHOLE && l.to[1] != EditStore.WHOLE && l.from[1] > l.to[0], "two ranges with the other stretch's metres between");
        eq(EditStore.OK, cor.edit(l, 110, DATE));
        eq(110, appliedXY(map, edits, 100, 0));
        eq(110, appliedXY(map, edits, 0, 100));
        eq(-1, appliedXY(map, edits, 200, 100));
        eq(-1, appliedXY(map, edits, 100, 200));
        // The other stretch is edited on its own and the loop keeps its limit
        eq(EditStore.OK, cor.edit(m, 70, DATE));
        eq(70, appliedXY(map, edits, 200, 100));
        eq(70, appliedXY(map, edits, 100, 200));
        eq(110, appliedXY(map, edits, 100, 0));
        eq(110, appliedXY(map, edits, 0, 100));
        eq(Corrections.INTACT, Corrections.status(map, cor.editOf(l)));
        eq(Corrections.INTACT, Corrections.status(map, cor.editOf(m)));
        check(cor.exact(l, cor.editOf(l)), "the loop's own edit is exact for it");
        // Only a stretch that holds every record of the way is saved as the whole way
        OsmLimits one = map(my(100, "trunk", "Ring Road", null, p(0, 0), p(200, 0), p(200, 200), p(0, 200), p(0, 0)));
        Corrections.Stretch whole = stretchAt(new Corrections(one, new EditStore()), true, 100, 0);
        check(whole.ways.length == 1 && whole.to[0] == EditStore.WHOLE && whole.from[0] == 0, "a whole way is still the whole way");
    }

    /** The three real loop stretches of refuter-04 (way 42477502 stretch 24435; stretches 117080 and 130829): an edit covers their records and no others of the way. */
    static void realLoopStretches() throws Exception {
        try (java.io.InputStream in = Files.newInputStream(probeDir.resolve("res/raw/limits.bin"))) {
            OsmLimits real = OsmLimits.load(in);
            Corrections cor = new Corrections(real, new EditStore());
            for (int id : new int[] {24435, 117080, 130829}) {
                int[] records = real.stretchRecords(id);
                long way = real.wayOf(records[0]);
                if (id == 24435) {
                    eq(42477502L, way);
                }
                boolean gap = false;
                for (int i = 1; i < records.length; i++) {
                    gap |= records[i] != records[i - 1] + 1;
                }
                check(gap, "stretch " + id + " is a loop: other stretches lie between its records");
                Corrections.Stretch s = cor.stretchOf(records[0]);
                EditStore store = new EditStore();
                eq(EditStore.OK, store.put(s.road, s.ways, s.from, s.to, s.original, 110, DATE));
                EditStore.Edit e = store.forWay(way);
                int inside = 0;
                int ofWay = 0;
                for (int i : records) {
                    ofWay += real.wayOf(i) == way ? 1 : 0;
                }
                for (int k = real.recordOfWay(way); k < real.recordCount() && real.wayOf(k) == way; k++) {
                    int mid = (real.startMetre(k) + real.endMetre(k)) / 2;
                    boolean covered = false;
                    for (int i = 0; i < e.ways.length; i++) {
                        covered |= e.ways[i] == way && (e.coversMetre(i, mid) || e.coversMetre(i, real.startMetre(k)));
                    }
                    eq(real.stretchOf(k) == id, covered);
                    inside += covered ? 1 : 0;
                }
                eq(ofWay, inside);
            }
        }
    }

    /** Remove on a stretch takes that stretch's metres out of a partial edit and leaves the edit's metres on the other stretches. */
    static void partialRemove() throws Exception {
        // A partial edit over the end of A and the start of B (trunk cut at 200)
        OsmLimits map = map(trunk(200));
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch a = stretchAt(cor, true, WEST, 0);
        Corrections.Stretch b = stretchAt(cor, true, EAST, 0);
        edits.put("Federal Route", new long[] {100}, new int[] {150}, new int[] {250}, 0, 60, DATE);
        check(!Corrections.wholeRoad(cor.editOf(a)) && !cor.exact(a, cor.editOf(a)), "the edit is a part of the road");
        check(cor.remove(a, cor.editOf(a)), "removed on A");
        eq(1, edits.size());
        eq(-1, appliedAt(map, edits, 175));
        eq(60, appliedAt(map, edits, 225));
        eq(-1, appliedAt(map, edits, 275));
        check(cor.editOf(a) == null && cor.editOf(b) != null, "B still has the metres, A has none");
        // Undo puts the whole edit back
        check(edits.undo(), "undone");
        eq(60, appliedAt(map, edits, 175));
        eq(60, appliedAt(map, edits, 225));
        // On the loop, Remove on the middle stretch leaves the edit's metres on the loop stretch's two ranges
        OsmLimits ring = map(loop());
        EditStore re = new EditStore();
        Corrections rc = new Corrections(ring, re);
        Corrections.Stretch mid = stretchAt(rc, true, 200, 100);
        re.put("Ring Road", new long[] {100}, new int[] {150}, new int[] {650}, 0, 60, DATE);
        check(rc.remove(mid, rc.editOf(mid)), "removed on the middle stretch");
        eq(60, appliedXY(ring, re, 175, 0));
        eq(60, appliedXY(ring, re, 0, 180));
        eq(-1, appliedXY(ring, re, 200, 100));
        eq(-1, appliedXY(ring, re, 100, 200));
        eq(-1, appliedXY(ring, re, 50, 0));
        eq(-1, appliedXY(ring, re, 0, 50));
        // An old whole-way edit is removed whole (the sheet says so), and a stretch's own edit goes whole
        EditStore old = new EditStore();
        Corrections oc = new Corrections(map, old);
        old.put("Federal Route", new long[] {100}, 0, 70, DATE);
        check(oc.remove(stretchAt(oc, true, WEST, 0), oc.editOf(stretchAt(oc, true, WEST, 0))), "whole-way edit removed");
        eq(0, old.size());
        EditStore own = new EditStore();
        Corrections wc = new Corrections(map, own);
        eq(EditStore.OK, wc.edit(stretchAt(wc, true, WEST, 0), 80, DATE));
        check(wc.remove(stretchAt(wc, true, WEST, 0), wc.editOf(stretchAt(wc, true, WEST, 0))), "own edit removed");
        eq(0, own.size());
    }

    /** The edges of an edit's range, the clamp of the matched metre, and the choice of the holding edit (refuter-04's missed plants). */
    static void rangeEdges() throws Exception {
        OsmLimits map = map(trunk(200));
        EditStore edits = new EditStore();
        edits.put("Federal Route", new long[] {100}, new int[] {100}, new int[] {200}, 0, 80, DATE);
        EditStore.Edit e = edits.forWay(100);
        check(e.coversMetre(0, 100) && e.coversMetre(0, 199), "the range holds its first and its last metre");
        check(!e.coversMetre(0, 99) && !e.coversMetre(0, 200), "and not the metre before the start nor the end itself");
        // The last metre of a record belongs to the next one: a point 0.4 m short of the junction is A's, so B's edit does not take it
        EditStore onlyB = new EditStore();
        Corrections cor = new Corrections(map, onlyB);
        eq(EditStore.OK, cor.edit(stretchAt(cor, true, EAST, 0), 90, DATE));
        OsmLimits.Result r = map.lookup(lat(true, 0), lon(true, 199.6), Double.NaN, 5, true);
        check(r != null && map.startMetre(r.record) == 0, "the point at 199.6 m is on A's record");
        check(EditStore.metreOf(map, r) < map.endMetre(r.record), "its metre stays inside A's record: " + EditStore.metreOf(map, r));
        eq(-1, appliedAt(map, onlyB, 199.6));
        // The editor's edit for A: a whole-way edit that holds A beats a narrower edit that only shares some of it
        Corrections.Stretch a = stretchAt(cor, true, WEST, 0);
        for (int order = 0; order < 2; order++) {
            EditStore s = new EditStore();
            Corrections c = new Corrections(map, s);
            if (order == 0) {
                s.put("Federal Route", new long[] {100}, 0, 70, DATE);
                s.put("Federal Route", new long[] {100}, new int[] {50}, new int[] {120}, 0, 60, DATE);
            } else {
                s.put("Federal Route", new long[] {100}, new int[] {50}, new int[] {120}, 0, 60, DATE);
                s.put("Federal Route", new long[] {100}, 0, 70, DATE);
            }
            eq(70, c.editOf(a).limit);
        }
        // Several edits that hold A: the narrowest wins, in both orders
        for (int order = 0; order < 2; order++) {
            EditStore s = new EditStore();
            Corrections c = new Corrections(map, s);
            if (order == 0) {
                s.put("Federal Route", new long[] {100}, new int[] {0}, new int[] {300}, 0, 70, DATE);
                s.put("Federal Route", new long[] {100}, new int[] {0}, new int[] {250}, 0, 80, DATE);
            } else {
                s.put("Federal Route", new long[] {100}, new int[] {0}, new int[] {250}, 0, 80, DATE);
                s.put("Federal Route", new long[] {100}, new int[] {0}, new int[] {300}, 0, 70, DATE);
            }
            eq(80, c.editOf(a).limit);
        }
    }

    static void tailStartStatus() throws Exception {
        OsmLimits cut = map(trunk(200));
        EditStore edits = new EditStore();
        edits.put("Federal Route", new long[] {100}, new int[] {200}, new int[] {EditStore.WHOLE}, 0, 90, DATE);
        EditStore.Edit e = edits.forWay(100);
        eq(Corrections.INTACT, Corrections.status(cut, e));
        eq(Corrections.INTACT, Corrections.status(map(trunk(207)), e));
        // The way is cut 60 m away now, so the edit's start is no longer a stretch start
        eq(Corrections.PARTLY_CHANGED, Corrections.status(map(trunk(260)), e));
    }

    static void rebuildOthers() throws Exception {
        OsmLimits before = map(trunk(200));
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(before, edits);
        eq(EditStore.OK, cor.edit(stretchAt(cor, true, WEST, 0), 80, DATE));
        EditStore.Edit e = cor.editOf(stretchAt(cor, true, WEST, 0));
        eq(Corrections.INTACT, Corrections.status(map(trunk(200)), e));
        eq(Corrections.INTACT, Corrections.status(map(trunk(207)), e));
        // The way is gone from the data: the edit is gone, not on the next road
        eq(Corrections.GONE, Corrections.status(map(my(101, "primary", "Jalan Silang", "60", p(200, -150), p(200, 0), p(200, 150))), e));
        // The way is shorter than the edit's range
        eq(Corrections.PARTLY_CHANGED, Corrections.status(map(my(100, "trunk", "Federal Route", null, p(0, 0), p(120, 0))), e));
        // The same road, no crossing: the stretch is the whole way now, so the range ends before its end
        eq(Corrections.PARTLY_CHANGED, Corrections.status(map(my(100, "trunk", "Federal Route", null, p(0, 0), p(400, 0))), e));
    }

    static void dualCarriageway() throws Exception {
        // Two one-way carriageways of one trunk road 8 m apart, northbound (110) and southbound (111)
        Road north = new Road(110, true, "trunk", "Causeway", null, "yes", p(0, 0), p(300, 0));
        Road south = new Road(111, true, "trunk", "Causeway", null, "yes", p(300, 8), p(0, 8));
        OsmLimits map = map(north, south);
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        List<Corrections.Stretch> between = cor.at(lat(true, 4), lon(true, 150), 15, 6);
        eq(2, between.size());
        Corrections.Stretch chosen = null;
        for (Corrections.Stretch s : between) {
            if (s.ways[0] == 110) {
                chosen = s;
            }
        }
        check(chosen != null, "the east-going carriageway is offered");
        // Each offers only its own lines
        Corrections.Stretch other = between.get(0) == chosen ? between.get(1) : between.get(0);
        for (int r : chosen.records) {
            eq(110L, map.wayOf(r));
        }
        for (int r : other.records) {
            eq(111L, map.wayOf(r));
        }
        eq(EditStore.OK, cor.edit(chosen, 80, DATE));
        // Driving east on 110 is edited; driving west on 111, a few metres off, is not
        OsmLimits.Result eastbound = map.lookup(lat(true, 1), lon(true, 150), 90, 5, true);
        OsmLimits.Result westbound = map.lookup(lat(true, 7), lon(true, 150), 270, 5, true);
        check(eastbound != null && eastbound.wayId == 110 && edits.applies(map, eastbound) != null, "eastbound is edited: " + eastbound);
        check(westbound != null && westbound.wayId == 111, "westbound matched the other carriageway: " + westbound);
        eq(null, edits.applies(map, westbound));
        Clock clock = new Clock();
        DriveController c = new DriveController(map, clock, Settings.defaults(), new Quiet());
        c.setEdits(edits);
        c.start();
        c.onFix(fix(true, 150, 7, 60, 270));
        check(!"80".equals(c.state().osmText), "the other carriageway does not show 80: " + c.state().osmText);
        // The map highlights only the chosen stretch's lines
        MapGeometry g = MapGeometry.build(map);
        float[] lines = g.segmentsOf(cor.recordsOf(edits.all()));
        double[] box = MapGeometry.bounds(lines);
        check(lines.length > 0 && box[3] - box[1] < 5, "the edited lines are one carriageway: " + Arrays.toString(box));
    }

    static void singaporeStretch() throws Exception {
        // An untagged Singapore lane crossed by a tagged road: two stretches, named, with the default 50 until edited
        OsmLimits map = map(sg(200, "residential", "Lorong Satu", null, p(0, 0), p(200, 0), p(400, 0)),
                sg(201, "secondary", "Jalan Silang", "60", p(200, -100), p(200, 0), p(200, 100)));
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch a = stretchAt(cor, false, 100, 0);
        Corrections.Stretch b = stretchAt(cor, false, 300, 0);
        check(a.id >= 0 && b.id >= 0 && a.id != b.id, "two stretches");
        eq("Lorong Satu", a.road);
        eq(EditStore.OK, cor.edit(a, 40, DATE));
        OsmLimits.Result ra = map.lookup(lat(false, 0), lon(false, 100), Double.NaN, 5);
        OsmLimits.Result rb = map.lookup(lat(false, 0), lon(false, 300), Double.NaN, 5);
        check(ra.isDefault && rb.isDefault, "untagged Singapore roads use 50 by default");
        eq(40, edits.applies(map, ra).limit);
        eq(null, edits.applies(map, rb));
    }

    static void boundsHoldUntagged() throws Exception {
        OsmLimits map = map(my(100, "primary", "Jalan Kecil", "60", p(0, 0), p(300, 0)),
                my(200, "trunk", "Lebuhraya", null, p(50000, 20000), p(70000, 20000)));
        MapGeometry g = MapGeometry.build(map);
        double x = g.xOf(lon(true, 70000));
        double y = g.yOf(lat(true, 20000));
        check(x <= g.minX() + g.width() + 1 && x >= g.minX() - 1, "the east end of the trunk is inside the width: " + x + " in " + g.minX() + " + " + g.width());
        check(y <= g.minY() + g.height() + 1 && y >= g.minY() - 1, "the north end is inside the height: " + y);
        check(g.width() > 60000 && g.height() > 19000, "the box is the trunk's: " + g.width() + " x " + g.height());
    }

    static void memoryNotDamaged() throws Exception {
        final OsmLimits ok = map(trunk(200));
        eq(MapGeometry.MEMORY, load(new MapGeometry.Source() {
            @Override
            public OsmLimits open() {
                throw new OutOfMemoryError("test");
            }
        }));
        eq(MapGeometry.UNREADABLE, load(new MapGeometry.Source() {
            @Override
            public OsmLimits open() {
                return null;
            }
        }));
        eq(MapGeometry.UNREADABLE, load(new MapGeometry.Source() {
            @Override
            public OsmLimits open() {
                throw new IllegalStateException("damaged");
            }
        }));
        eq(MapGeometry.LOADED, load(new MapGeometry.Source() {
            @Override
            public OsmLimits open() {
                return ok;
            }
        }));
        String screen = new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/CorrectionsActivity.java")), StandardCharsets.UTF_8);
        check(screen.contains("loadNote = outOfMemory ? \"Not enough memory to open the map.\" : \"The map could not be read.\";"), "the screen says which");
        check(screen.contains("outOfMemory = status == MapGeometry.MEMORY;"), "the screen reads the reason the load gave");
    }

    private static int load(MapGeometry.Source source) throws Exception {
        final int[] status = {-1};
        final CountDownLatch done = new CountDownLatch(1);
        MapGeometry.loadAsync(source, new MapGeometry.Outcome() {
            @Override
            public void ready(OsmLimits map, MapGeometry g, int s) {
                status[0] = s;
                done.countDown();
            }
        });
        check(done.await(60, TimeUnit.SECONDS), "the load answered");
        return status[0];
    }

    /* ------------------------------------------------------------------ M10: edit identity (T1 to T10) */

    /** Way 100 (400 m, untagged) cut at x = 100 and x = 200 into P (0 to 100), Q (100 to 200) and R (200 to 400), and a far untagged way 104. */
    private static Road[] threeStretches() {
        return new Road[] {
            my(100, "trunk", "Federal Route", null, p(0, 0), p(100, 0), p(200, 0), p(400, 0)),
            my(101, "primary", "Jalan Satu", "60", p(100, -150), p(100, 0), p(100, 150)),
            my(102, "primary", "Jalan Dua", "60", p(200, -150), p(200, 0), p(200, 150)),
            my(104, "trunk", "Other Road", null, p(0, 300), p(400, 300)),
        };
    }

    private static final long[] WAY = {100};

    /** An old edit of the whole 400 m of way 100, as a numbered range. */
    private static EditStore.Edit putOld(EditStore edits, int kmh) {
        eq(EditStore.OK, edits.put("Federal Route", WAY, new int[] {0}, new int[] {400}, 0, kmh, DATE));
        return edits.forWay(100);
    }

    private static void sameRanges(EditStore.Edit a, EditStore.Edit b) {
        check(Arrays.equals(a.ways, b.ways) && Arrays.equals(a.from, b.from) && Arrays.equals(a.to, b.to),
                "ranges " + Arrays.toString(a.from) + Arrays.toString(a.to) + " and " + Arrays.toString(b.from) + Arrays.toString(b.to));
    }

    static void m10Narrowest() throws Exception {
        OsmLimits map = map(threeStretches());
        for (int order = 0; order < 2; order++) {
            EditStore edits = new EditStore();
            Corrections cor = new Corrections(map, edits);
            Corrections.Stretch q = stretchAt(cor, true, 150, 0);
            if (order == 0) {
                putOld(edits, 80);
                eq(EditStore.OK, cor.edit(q, 60, DATE));
            } else {
                eq(EditStore.OK, cor.edit(q, 60, DATE));
                putOld(edits, 80);
            }
            eq(2, edits.size());
            // T1: the narrower edit wins inside Q whichever was made first; the wide one has the rest
            eq(60, appliedAt(map, edits, 150));
            eq(80, appliedAt(map, edits, 50));
            eq(80, appliedAt(map, edits, 300));
            // Saving another limit on Q changes Q's own edit, keeping its id: no third edit
            int id = cor.editOf(q).id;
            eq(EditStore.OK, cor.edit(q, 70, DATE));
            eq(2, edits.size());
            eq(id, cor.editOf(q).id);
            eq(70, appliedAt(map, edits, 150));
        }
    }

    static void m10RemoveInner() throws Exception {
        OsmLimits map = map(threeStretches());
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch q = stretchAt(cor, true, 150, 0);
        putOld(edits, 80);
        cor.edit(q, 60, DATE);
        eq(60, cor.editOf(q).limit);
        check(cor.remove(q, cor.editOf(q)), "removed on Q");
        // T2: the wide edit shows again, and holds every metre of Q (no offset left at either end)
        eq(1, edits.size());
        for (double x : new double[] {101, 120, 150, 180, 199}) {
            eq(80, appliedAt(map, edits, x));
        }
        eq(80, cor.editOf(q).limit);
    }

    /** The old 0-400 edit and B's 60 on the three stretches, then Remove A and Remove C; the old edit's limit is changed to 80 in the list after B's edit when {@code changeLater}. */
    private static void removeAandC(boolean changeLater) throws Exception {
        OsmLimits map = map(threeStretches());
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch a = stretchAt(cor, true, 50, 0);
        Corrections.Stretch b = stretchAt(cor, true, 150, 0);
        Corrections.Stretch c = stretchAt(cor, true, 300, 0);
        EditStore.Edit old = putOld(edits, changeLater ? 70 : 80);
        int oldId = old.id;
        long oldTime = old.time;
        eq(EditStore.OK, cor.edit(b, 60, DATE));
        if (changeLater) {
            // T4: the Edits list changes the old edit's limit after B's edit was made: its creation time does not move
            eq(EditStore.OK, edits.setLimit(old, 80));
            eq(oldTime, ownOf(edits, 100, 0, 400).time);
        }
        check(cor.remove(a, cor.editOf(a)), "Remove A");
        eq(-1, appliedAt(map, edits, 50));
        check(cor.remove(c, cor.editOf(c)), "Remove C");
        eq(-1, appliedAt(map, edits, 300));
        eq(60, appliedAt(map, edits, 150));
        EditStore.Edit rest = null;
        for (EditStore.Edit e : edits.all()) {
            rest = e.limit == 80 ? e : rest;
        }
        check(rest != null && rest.id == oldId && rest.time == oldTime, "the 80 piece keeps its id and time");
        // The piece is exactly B's metres, so the rule alone (the later made wins a tie) puts 60 on top
        check(rest.ownTo(b.ways, b.from, b.to), "the 80 piece is B's own metres: " + rest.from[0] + "-" + rest.to[0] + " vs " + b.from[0] + "-" + b.to[0]);
        eq(2, edits.size());
        // T3: Undo of Remove C gives C its 80 back, B keeps 60, A none
        if (!changeLater) {
            check(edits.undo(), "undo");
            eq(2, edits.size());
            eq(-1, appliedAt(map, edits, 50));
            eq(60, appliedAt(map, edits, 150));
            eq(80, appliedAt(map, edits, 300));
            check(edits.all().get(0).id == oldId && edits.all().get(0).time == oldTime, "restored by id, with its time");
        }
    }

    static void m10RemoveAC() throws Exception {
        removeAandC(false);
    }

    static void m10OlderLimitChanged() throws Exception {
        removeAandC(true);
    }

    static void m10IdenticalRanges() throws Exception {
        OsmLimits map = map(threeStretches());
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch q = stretchAt(cor, true, 150, 0);
        eq(EditStore.OK, edits.put("Federal Route", WAY, q.from, q.to, 0, 70, DATE));
        eq(EditStore.OK, edits.put("Federal Route", WAY, q.from, q.to, 0, 90, DATE));
        // T5: two edits of one range stay two; the later made wins, and removing it reveals the older
        eq(2, edits.size());
        check(edits.all().get(0).time < edits.all().get(1).time && edits.all().get(0).id != edits.all().get(1).id, "own ids, later time");
        eq(90, appliedAt(map, edits, 150));
        eq(90, cor.editOf(q).limit);
        check(cor.remove(q, cor.editOf(q)), "removed");
        eq(70, appliedAt(map, edits, 150));
        eq(70, cor.editOf(q).limit);
        check(edits.undo(), "undo");
        eq(90, appliedAt(map, edits, 150));
        // The tie is decided by creation time, not by the place in the file: the first line is the later made edit
        File dir = Files.createTempDirectory(work, "tie").toFile();
        String body = "ZLE2\nE\t0\t90\t" + DATE + "\t100:100-200\tFirst line\t1\t9000\nE\t0\t70\t" + DATE + "\t100:100-200\tSecond line\t2\t5000\n";
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        Files.write(new File(dir, "edits.txt").toPath(), (body + "END\t2\t" + crc.getValue() + "\n").getBytes(StandardCharsets.UTF_8));
        EditStore filed = new EditStore(new File(dir, "edits.txt"));
        check(filed.load(), "reads");
        eq(90, appliedAt(map, filed, 150));
        // A new edit is later than every edit of the file, whatever the clock says
        filed.clock = () -> 1;
        eq(EditStore.OK, filed.put("Federal Route", WAY, new int[] {100}, new int[] {200}, 0, 50, DATE));
        eq(50, appliedAt(map, filed, 150));
    }

    static void m10UndoRedo() throws Exception {
        OsmLimits map = map(threeStretches());
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch a = stretchAt(cor, true, 50, 0);
        EditStore.Edit old = putOld(edits, 80);
        check(cor.remove(a, cor.editOf(a)), "Remove A");
        EditStore.Edit first = edits.all().get(0);
        check(first.id == old.id && first.time == old.time && first.from[0] == a.to[0], "the rest keeps id and time, and starts where A ended");
        check(edits.undo(), "undo");
        // T6: Undo gives back the one edit, exactly as it was
        eq(1, edits.size());
        sameRanges(old, edits.all().get(0));
        eq(old.id, edits.all().get(0).id);
        eq(80, appliedAt(map, edits, 50));
        check(cor.remove(a, cor.editOf(a)), "Remove A again");
        eq(1, edits.size());
        sameRanges(first, edits.all().get(0));
        eq(old.id, edits.all().get(0).id);
        eq(old.time, edits.all().get(0).time);
        eq(-1, appliedAt(map, edits, 50));
        eq(80, appliedAt(map, edits, 150));
        // The same through a file and a restart
        File dir = Files.createTempDirectory(work, "redo").toFile();
        EditStore s = new EditStore(new File(dir, "edits.txt"));
        Corrections sc = new Corrections(map, s);
        putOld(s, 80);
        check(sc.remove(stretchAt(sc, true, 50, 0), sc.editOf(stretchAt(sc, true, 50, 0))), "removed");
        EditStore back = new EditStore(new File(dir, "edits.txt"));
        check(back.load() && back.canUndo(), "reloads with its Undo");
        check(back.undo(), "undo after the restart");
        eq(1, back.size());
        eq(80, appliedAt(map, back, 50));
        eq(old.id, back.all().get(0).id);
    }

    static void m10LoopExact() throws Exception {
        OsmLimits map = map(loop());
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch l = stretchAt(cor, true, 100, 0);
        eq(EditStore.OK, cor.edit(l, 110, DATE));
        EditStore.Edit made = edits.all().get(0);
        check(made.ownTo(l.ways, l.from, l.to) && made.ways.length == 3, "set: the stretch's own three ranges");
        for (int round = 0; round < 2; round++) {
            // T7: Remove then Undo, twice: the same metres, the same id, each time
            check(cor.remove(l, cor.editOf(l)), "remove");
            eq(0, edits.size());
            eq(-1, appliedXY(map, edits, 100, 0));
            eq(-1, appliedXY(map, edits, 0, 100));
            check(edits.undo(), "undo");
            eq(1, edits.size());
            sameRanges(made, edits.all().get(0));
            eq(made.id, edits.all().get(0).id);
            eq(made.time, edits.all().get(0).time);
            eq(110, appliedXY(map, edits, 100, 0));
            eq(110, appliedXY(map, edits, 0, 100));
            eq(-1, appliedXY(map, edits, 200, 100));
            eq(-1, appliedXY(map, edits, 100, 200));
        }
    }

    static void m10ListRemove() throws Exception {
        OsmLimits map = map(threeStretches());
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch p = stretchAt(cor, true, 50, 0);
        Corrections.Stretch q = stretchAt(cor, true, 150, 0);
        // One edit over both ways, 0-400 each
        eq(EditStore.OK, edits.put("Both", new long[] {100, 104}, new int[] {0, 0}, new int[] {400, 400}, 0, 80, DATE));
        check(cor.remove(q, cor.editOf(q)), "Remove on Q (way 100's metres only)");
        // The way is part of the choice: way 104's metres stay whole
        eq(-1, appliedAt(map, edits, 150));
        eq(80, appliedAt(map, edits, 50));
        eq(80, appliedAt(map, edits, 300));
        eq(80, appliedXY(map, edits, 150, 300));
        eq(80, appliedXY(map, edits, 50, 300));
        EditStore.Edit split = edits.all().get(0);
        eq(3, split.ways.length);
        // T8: Remove from the Edits list takes the whole edit, every piece
        check(edits.remove(split), "removed from the list");
        eq(0, edits.size());
        eq(-1, appliedAt(map, edits, 50));
        eq(-1, appliedAt(map, edits, 300));
        eq(-1, appliedXY(map, edits, 150, 300));
        // A handle to an earlier state of the edit still finds it by its id
        EditStore fresh = new EditStore();
        EditStore.Edit one = putOld(fresh, 80);
        check(fresh.removeParts(one, p.ways, p.from, p.to), "partial");
        check(fresh.remove(one), "the old handle still finds the edit by id");
        eq(0, fresh.size());
    }

    static void m10Boundaries() throws Exception {
        OsmLimits map = map(threeStretches());
        EditStore edits = new EditStore();
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch p = stretchAt(cor, true, 50, 0);
        Corrections.Stretch q = stretchAt(cor, true, 150, 0);
        Corrections.Stretch r = stretchAt(cor, true, 300, 0);
        putOld(edits, 80);
        check(cor.remove(p, cor.editOf(p)), "Remove P");
        EditStore.Edit rest = edits.all().get(0);
        // T9: the piece starts at the metre P ended, and that metre is its first; the metre before is not covered
        eq(p.to[0], rest.from[0]);
        check(rest.coversMetre(0, p.to[0]) && !rest.coversMetre(0, p.to[0] - 1), "start is inclusive");
        // The last metre of P's last record is P's (the clamp), so the first record of Q starts the edit
        OsmLimits.Result inP = map.lookup(lat(true, 0), lon(true, 99.6), Double.NaN, 5, true);
        OsmLimits.Result inQ = map.lookup(lat(true, 0), lon(true, 100.4), Double.NaN, 5, true);
        check(inP != null && inQ != null && inP.record != inQ.record, "two records at the junction");
        eq(null, edits.applies(map, inP));
        check(edits.applies(map, inQ) != null, "Q's first record is covered");
        check(EditStore.metreOf(map, inQ) == rest.from[0], "and its first metre is the piece's start: " + EditStore.metreOf(map, inQ));
        check(cor.remove(r, cor.editOf(r)), "Remove R");
        rest = edits.all().get(0);
        eq(r.from[0], rest.to[0]);
        check(rest.coversMetre(0, r.from[0] - 1) && !rest.coversMetre(0, r.from[0]), "end is exclusive");
        OsmLimits.Result lastQ = map.lookup(lat(true, 0), lon(true, 199.6), Double.NaN, 5, true);
        OsmLimits.Result firstR = map.lookup(lat(true, 0), lon(true, 200.4), Double.NaN, 5, true);
        check(edits.applies(map, lastQ) != null, "Q's last record is covered");
        eq(null, edits.applies(map, firstR));
        check(q.to[0] == rest.to[0], "the piece is exactly Q");
    }

    static void m10OldFile() throws Exception {
        OsmLimits map = map(threeStretches());
        File dir = Files.createTempDirectory(work, "legacy").toFile();
        File file = new File(dir, "edits.txt");
        // A file from before ids: three edits, the last two of one range, and the Undo record of the last
        String line3 = "\t0\t50\t" + DATE + "\t100:100-200\tThird";
        String body = "ZLE1\nE\t0\t70\t" + DATE + "\t100\tFirst\nE\t0\t60\t" + DATE + "\t100:100-200\tSecond\nE" + line3 + "\nA" + line3 + "\n";
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        Files.write(file.toPath(), (body + "END\t3\t" + crc.getValue() + "\n").getBytes(StandardCharsets.UTF_8));
        EditStore s = new EditStore(file);
        check(s.load(), "an old file reads");
        eq(3, s.size());
        // Ids and times in file order, oldest first
        for (int i = 0; i < 3; i++) {
            eq(i + 1, s.all().get(i).id);
        }
        check(s.all().get(0).time < s.all().get(1).time && s.all().get(1).time < s.all().get(2).time, "oldest first");
        eq(50, appliedAt(map, s, 150));
        eq(70, appliedAt(map, s, 50));
        eq(70, appliedAt(map, s, 300));
        // Saved, it is a new-format file; reloaded, the same ids, times and lookups; saved again, the same bytes
        check(s.save(), "saved");
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        check(text.startsWith("ZLE2\n"), "written with ids");
        EditStore again = new EditStore(file);
        check(again.load(), "reloads");
        eq(3, again.size());
        for (int i = 0; i < 3; i++) {
            eq(s.all().get(i).id, again.all().get(i).id);
            eq(s.all().get(i).time, again.all().get(i).time);
        }
        eq(50, appliedAt(map, again, 150));
        eq(70, appliedAt(map, again, 50));
        check(again.save(), "saved again");
        eq(text, new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        // The Undo record saved by the old format does not survive the upgrade (M10a)
        check(!s.canUndo() && !again.canUndo(), "no Undo after the upgrade");
        check(!again.undo(), "nothing to undo");
        eq(3, again.size());
        // A new edit comes after the old ones and gets a new id
        eq(EditStore.OK, again.put("New", WAY, new int[] {100}, new int[] {200}, 0, 40, DATE));
        eq(40, appliedAt(map, again, 150));
        eq(4, again.all().get(3).id);
    }

    /** Refuter-06's file: X' (ways 1, 2) and Y (3, 4), with the Undo record of a put of Y that had taken way 3 from X. */
    static void m10aOldUndo() throws Exception {
        File dir = Files.createTempDirectory(work, "oldundo").toFile();
        File file = new File(dir, "edits.txt");
        String body = "ZLE1\nE\t0\t70\t" + DATE + "\t1,2\tX\nE\t0\t80\t" + DATE + "\t3,4\tY\nB\t0\t70\t" + DATE + "\t1,2,3\tX\nA\t0\t80\t" + DATE + "\t3,4\tY\n";
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        Files.write(file.toPath(), (body + "END\t2\t" + crc.getValue() + "\n").getBytes(StandardCharsets.UTF_8));
        EditStore s = new EditStore(file);
        check(s.load(), "reads");
        eq(2, s.size());
        check(!s.canUndo(), "the old Undo is cleared");
        check(!s.undo(), "Undo does nothing");
        eq(2, s.size());
        check(Arrays.equals(new long[] {1, 2}, s.forWay(1).ways) && Arrays.equals(new long[] {3, 4}, s.forWay(3).ways), "no edit gained a way");
        check(s.save(), "saved");
        EditStore back = new EditStore(file);
        check(back.load() && !back.canUndo() && back.size() == 2, "and stays cleared");
    }

    static void m10aChangedDate() throws Exception {
        OsmLimits map = map(threeStretches());
        File dir = Files.createTempDirectory(work, "changed").toFile();
        EditStore edits = new EditStore(new File(dir, "edits.txt"));
        Corrections cor = new Corrections(map, edits);
        Corrections.Stretch q = stretchAt(cor, true, 150, 0);
        eq(EditStore.OK, cor.edit(q, 60, 20261101));
        EditStore.Edit made = cor.editOf(q);
        eq(20261101, made.changed);
        eq("Yours: 60 km/h, set 2026-11-01", Corrections.yoursText(made, true));
        // Changing the limit later moves the shown date, never the creation date or time
        eq(EditStore.OK, cor.edit(q, 70, 20261120));
        EditStore.Edit later = cor.editOf(q);
        eq(made.id, later.id);
        eq(made.time, later.time);
        eq(20261101, later.date);
        eq(20261120, later.changed);
        eq("Yours: 70 km/h, set 2026-11-20", Corrections.yoursText(later, true));
        eq(EditStore.OK, edits.setLimit(later, 80, 20261125));
        eq(20261125, edits.all().get(0).changed);
        // It is kept in the file
        EditStore back = new EditStore(new File(dir, "edits.txt"));
        check(back.load(), "reads");
        eq(20261125, back.all().get(0).changed);
        eq(20261101, back.all().get(0).date);
    }

    static void sizes() throws Exception {
        long bin = Files.size(probeDir.resolve("res/raw/limits.bin"));
        check(bin <= 7_000_000L, "limits.bin is " + bin + " bytes");
        Path bg = probeDir.resolve("res/raw/mapbg.bin");
        check(Files.exists(bg), "the background file is in the raw resources");
        long bgSize = Files.size(bg);
        check(bgSize <= 300_000L, "the background is " + bgSize + " bytes");
        System.out.println("map engine sizes: limits.bin " + bin + " bytes, mapbg.bin " + bgSize + " bytes");
        try (java.io.InputStream in = Files.newInputStream(probeDir.resolve("res/raw/limits.bin"))) {
            OsmLimits real = OsmLimits.load(in);
            check(real.untaggedStretches(), "the real map has stretches");
            int editable = 0;
            for (int r = 0; r < real.recordCount(); r++) {
                if (real.editable(r)) {
                    editable++;
                }
            }
            check(editable > 20000, "the real map has untagged stretches: " + editable);
        }
    }
}
