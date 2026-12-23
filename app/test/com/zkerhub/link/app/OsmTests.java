package com.zkerhub.link.app;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Tests for the offline OSM limits lookup. Fixtures are small Overpass-style JSON files run through the real encoder
 * (tools/osm-limits/build.mjs, so node must be on PATH). Called from ProbeTests; throws if any case fails.
 */
public final class OsmTests {
    private static final double LAT0 = 1.3;
    private static final double LON0 = 103.8;
    private static final double M_PER_DEG = 111195;

    private static Path probeDir;
    private static Path work;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private interface Body {
        void run() throws Exception;
    }

    /** A synthetic way: points are metres east and north of the origin. */
    private static final class Way {
        final long id;
        final String[] tags;
        final double[][] xy;

        Way(long id, String[] tags, double[]... xy) {
            this.id = id;
            this.tags = tags;
            this.xy = xy;
        }
    }

    private static Way way(long id, String highway, String maxspeed, String oneway, double[]... xy) {
        List<String> t = new ArrayList<>(Arrays.asList("highway", highway));
        if (maxspeed != null) {
            t.add("maxspeed");
            t.add(maxspeed);
        }
        if (oneway != null) {
            t.add("oneway");
            t.add(oneway);
        }
        return new Way(id, t.toArray(new String[0]), xy);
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

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        work = Files.createTempDirectory("osm-tests");
        passed = 0;
        failures.clear();
        try {
            run("parallel service road 8 m from an expressway", OsmTests::parallelService);
            run("expressway over a local road at a crossing", OsmTests::crossing);
            run("junction corner", OsmTests::corner);
            run("U-turn on a two-way road", OsmTests::uTurn);
            run("oneway road driven the wrong way", OsmTests::wrongWay);
            run("no road within range; accuracy widens it", OsmTests::outOfRange);
            run("untagged way gives 50 marked default", OsmTests::untagged);
            run("maxspeed values", OsmTests::maxspeedValues);
            run("hysteresis keeps the way unless 5 m nearer or 60 degrees off", OsmTests::hysteresis);
            run("round trip is exact to 1e-6 degrees, long ways joined", OsmTests::roundTrip);
            run("bad files are refused", OsmTests::badFiles);
            run("school zone way gives 40 all day", OsmTests::schoolZone);
            run("a flipped payload byte is refused", OsmTests::flippedByte);
            run("a limit of 151 is refused", OsmTests::limitTooHigh);
            run("version 3: names, stretch ids and their index", OsmTests::namesAndStretches);
            run("v4 case 9: versions 2 and 3 are refused with a clear error", OsmTests::olderVersionsRefused);
            run("v4 case 6, 5: a cell not in the sparse grid is empty; points outside the data give nothing", OsmTests::sparseGrid);
            run("v4 cases 2, 3, 4: Malaysian ways: tagged limit only, never the class default", OsmTests::malaysiaWays);
            run("v4 S125d: untagged Malaysian roads near tagged ones are no-limit records", OsmTests::noLimitRecords);
            run("v4 S125d: a no-limit match gives nothing to the editor", OsmTests::noLimitInEditor);
            run("v4 case 10: a truncated or corrupt file is refused, never a crash", OsmTests::corruptV4);
            run("v4 case 1: lookups equal a full scan of every record on a dense sample", OsmTests::lookupsMatchFullScan);
            run("a corrupt names section is refused", OsmTests::badNames);
            run("Singapore file: size, counts, date", OsmTests::realFileHeader);
            run("Singapore file: names and pure stretches", OsmTests::realNames);
            run("Singapore spot checks: expressway, arterial, residential", OsmTests::spotChecks);
            run("Singapore file: bounded work over a grid of fixes", OsmTests::boundedWork);
            run("v4 case 1: the shipped file matches a full scan over Singapore", OsmTests::realMatchesFullScan);
            run("v4 cases 2, 4, 5: border points in the shipped file", OsmTests::realBorders);
            run("v4 case 7, 8: size, parse time and heap of the shipped file", OsmTests::realCost);
        } finally {
            try (java.util.stream.Stream<Path> s = Files.walk(work)) {
                s.sorted(java.util.Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
            }
        }
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " OSM cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   OSM " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL OSM " + name + ": " + t);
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

    /** Writes Overpass-style JSON, runs the node encoder on it, loads the result. */
    private static OsmLimits fixture(Way... ways) throws Exception {
        return OsmLimits.parse(fixtureBytes(ways));
    }

    private static byte[] fixtureBytes(Way... ways) throws Exception {
        return fixtureBytes(new String[0], ways);
    }

    private static byte[] fixtureBytes(String[] extraArgs, Way... ways) throws Exception {
        return fixtureBytes(extraArgs, ways, null);
    }

    /** As fixtureBytes, with the Malaysian ways (the encoder's --my-from file) too. */
    private static byte[] fixtureBytes(String[] extraArgs, Way[] ways, Way[] malaysia) throws Exception {
        StringBuilder json = new StringBuilder("{\"osm3s\":{\"timestamp_osm_base\":\"2026-11-03T12:00:00Z\"},\"elements\":[");
        for (int i = 0; i < ways.length; i++) {
            Way w = ways[i];
            json.append(i == 0 ? "" : ",").append("{\"type\":\"way\",\"id\":").append(w.id).append(",\"tags\":{");
            for (int k = 0; k < w.tags.length; k += 2) {
                json.append(k == 0 ? "" : ",").append('"').append(w.tags[k]).append("\":\"").append(w.tags[k + 1]).append('"');
            }
            json.append("},\"geometry\":[");
            for (int k = 0; k < w.xy.length; k++) {
                json.append(k == 0 ? "" : ",").append(String.format(java.util.Locale.ROOT, "{\"lat\":%.7f,\"lon\":%.7f}", lat(w.xy[k][1]), lon(w.xy[k][0])));
            }
            json.append("]}");
        }
        json.append("]}");
        Path in = Files.createTempFile(work, "roads", ".json");
        Path out = Files.createTempFile(work, "roads", ".bin");
        Files.write(in, json.toString().getBytes(StandardCharsets.UTF_8));
        List<String> myArgs = new ArrayList<>();
        if (malaysia != null) {
            StringBuilder my = new StringBuilder("{\"osm3s\":{\"timestamp_osm_base\":\"2026-11-05T12:00:00Z\"},\"elements\":[");
            for (int i = 0; i < malaysia.length; i++) {
                Way w = malaysia[i];
                my.append(i == 0 ? "" : ",").append("{\"type\":\"way\",\"id\":").append(w.id).append(",\"tags\":{");
                for (int k = 0; k < w.tags.length; k += 2) {
                    my.append(k == 0 ? "" : ",").append('"').append(w.tags[k]).append("\":\"").append(w.tags[k + 1]).append('"');
                }
                my.append("},\"geometry\":[");
                for (int k = 0; k < w.xy.length; k++) {
                    my.append(k == 0 ? "" : ",").append(String.format(java.util.Locale.ROOT, "{\"lat\":%.7f,\"lon\":%.7f}", lat(w.xy[k][1]), lon(w.xy[k][0])));
                }
                my.append("]}");
            }
            my.append("]}");
            Path myIn = Files.createTempFile(work, "my", ".json");
            Files.write(myIn, my.toString().getBytes(StandardCharsets.UTF_8));
            myArgs.add("--my-from");
            myArgs.add(myIn.toString());
        }
        Path script = probeDir.resolve("..").resolve("tools").resolve("osm-limits").resolve("build.mjs").normalize();
        List<String> cmd = new ArrayList<>(Arrays.asList("node", script.toString(), "--include-service", "--no-zones", "--from", in.toString(), "--out", out.toString()));
        cmd.addAll(Arrays.asList(extraArgs));
        cmd.addAll(myArgs);
        Process proc = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        byte[] log = readAll(proc);
        check(proc.waitFor() == 0, "encoder failed: " + new String(log, StandardCharsets.UTF_8));
        return Files.readAllBytes(out);
    }

    private static byte[] readAll(Process proc) throws IOException {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[4096];
        int n;
        while ((n = proc.getInputStream().read(b)) > 0) {
            o.write(b, 0, n);
        }
        return o.toByteArray();
    }

    private static double sevenDecimals(double v) {
        return Double.parseDouble(String.format(java.util.Locale.ROOT, "%.7f", v));
    }

    private static OsmLimits.Result at(OsmLimits l, double x, double y, double heading, double accuracy) {
        return l.lookup(lat(y), lon(x), heading, accuracy);
    }

    private static void expect(OsmLimits.Result r, long way, int limit, boolean isDefault) {
        check(r != null, "no result, expected way " + way);
        check(r.wayId == way && r.limitKmh == limit && r.isDefault == isDefault,
                "expected way " + way + " " + limit + (isDefault ? " default" : "") + " but got " + r);
    }

    /* ------------------------------------------------------------------ */

    static void parallelService() throws Exception {
        OsmLimits l = fixture(
                way(1, "motorway", "80", "yes", p(-500, 0), p(500, 0)),
                way(2, "service", "30", null, p(-500, 8), p(500, 8)));
        expect(at(l, 0, 0, 90, 5), 1, 80, false);
        l.reset();
        expect(at(l, 0, 1.5, 90, 5), 1, 80, false);
        l.reset();
        // Against the expressway's direction its lane is not matched, the service road is
        expect(at(l, 0, 0, 270, 5), 2, 30, false);
        l.reset();
        // Heading unknown: nearest wins
        expect(at(l, 0, 6.5, Double.NaN, 5), 2, 30, false);
    }

    static void crossing() throws Exception {
        OsmLimits l = fixture(
                way(1, "motorway", "90", "yes", p(-300, 0), p(300, 0)),
                way(2, "residential", "40", null, p(0, -300), p(0, 300)));
        expect(at(l, 0, 0, 90, 5), 1, 90, false);
        l.reset();
        expect(at(l, 0, 0, 0, 5), 2, 40, false);
        l.reset();
        expect(at(l, 0, 0, 180, 5), 2, 40, false);
        l.reset();
        expect(at(l, 0, 0, 80, 5), 1, 90, false);
    }

    static void corner() throws Exception {
        OsmLimits l = fixture(
                way(1, "residential", "40", null, p(-200, 0), p(0, 0)),
                way(2, "tertiary", "60", null, p(0, 0), p(0, 200)));
        expect(at(l, -15, 0, 90, 5), 1, 40, false);
        l.reset();
        expect(at(l, 0, 15, 0, 5), 2, 60, false);
        l.reset();
        expect(at(l, 0, 0, 90, 5), 1, 40, false);
        l.reset();
        expect(at(l, 0, 0, 0, 5), 2, 60, false);
        l.reset();
        // Just past the corner on the new road, still carrying the old heading: the road under the car wins
        expect(at(l, 0, 12, 90, 5), 2, 60, false);
    }

    static void uTurn() throws Exception {
        OsmLimits l = fixture(way(1, "primary", "60", null, p(-300, 0), p(300, 0)));
        expect(at(l, 50, 0, 90, 5), 1, 60, false);
        expect(at(l, 52, 1, 180, 5), 1, 60, false);
        expect(at(l, 50, 0, 270, 5), 1, 60, false);
        expect(at(l, 40, 0, 270, 5), 1, 60, false);
    }

    static void wrongWay() throws Exception {
        OsmLimits l = fixture(
                way(1, "primary", "70", "yes", p(-200, 0), p(200, 0)),
                way(2, "primary", "50", "-1", p(-200, 500), p(200, 500)));
        expect(at(l, 0, 0, 90, 5), 1, 70, false);
        eq(null, at(l, 0, 0, 270, 5));
        expect(at(l, 0, 500, 270, 5), 2, 50, false);
        eq(null, at(l, 0, 500, 90, 5));
        // Unknown heading matches either way
        expect(at(l, 0, 0, Double.NaN, 5), 1, 70, false);
    }

    static void outOfRange() throws Exception {
        OsmLimits l = fixture(way(1, "primary", "60", null, p(-300, 0), p(300, 0)));
        eq(null, at(l, 0, 100, 90, 5));
        eq(null, at(l, 0, 25, 90, 10));
        expect(at(l, 0, 15, 90, 10), 1, 60, false);
        OsmLimits.Result wide = at(l, 0, 100, 90, 150);
        expect(wide, 1, 60, false);
        check(Math.abs(wide.distanceM - 100) < 0.5, "distance " + wide.distanceM);
        eq(null, at(l, 0, 250, 90, 1000));
        eq(null, at(l, 0, 100, 90, Double.NaN));
        eq(null, l.lookup(Double.NaN, LON0, 90, 5));
        // Far outside the file's grid
        eq(null, l.lookup(-33.9, 18.4, 90, 50));
    }

    static void untagged() throws Exception {
        OsmLimits l = fixture(
                way(1, "residential", null, null, p(-100, 0), p(100, 0)),
                way(2, "residential", "50", null, p(-100, 200), p(100, 200)));
        OsmLimits.Result r = at(l, 0, 0, 90, 5);
        expect(r, 1, 50, true);
        check(r.distanceM < 0.5, "distance " + r.distanceM);
        expect(at(l, 0, 200, 90, 5), 2, 50, false);
    }

    static void maxspeedValues() throws Exception {
        String[][] cases = {
            {"50", "50", "false"}, {"60 km/h", "60", "false"}, {"SG:urban", "50", "false"}, {"none", "50", "true"},
            {"30 mph", "48", "false"}, {"signals", "50", "true"}, {"80;60", "80", "false"}, {"4", "50", "true"},
            {"200", "50", "true"}, {" 70 ", "70", "false"}, {"70kmh", "70", "false"},
        };
        Way[] ways = new Way[cases.length];
        for (int i = 0; i < cases.length; i++) {
            ways[i] = way(10 + i, "tertiary", cases[i][0], null, p(-50, i * 100), p(50, i * 100));
        }
        OsmLimits l = fixture(ways);
        for (int i = 0; i < cases.length; i++) {
            expect(at(l, 0, i * 100, Double.NaN, 5), 10 + i, Integer.parseInt(cases[i][1]), Boolean.parseBoolean(cases[i][2]));
        }
    }

    static void hysteresis() throws Exception {
        OsmLimits l = fixture(
                way(1, "tertiary", "50", null, p(-300, 0), p(300, 0)),
                way(2, "secondary", "70", null, p(-300, 12), p(300, 12)),
                way(3, "residential", "40", null, p(500, -200), p(500, 200)),
                way(4, "residential", "30", null, p(400, 0), p(900, 0)));
        expect(at(l, 0, -3, 90, 5), 1, 50, false);
        // Road 2 is nearer by 2 m only: stay on 1
        expect(at(l, 0, 7, 90, 5), 1, 50, false);
        // Nearer by 8 m: switch
        expect(at(l, 0, 10, 90, 5), 2, 70, false);
        // Road 1 is only 4 m farther than road 2 here, and 2 is the previous way: stay on 2
        expect(at(l, 0, 8, 90, 5), 2, 70, false);
        l.reset();
        // Crossing: nearest is road 4 (1 m), road 3 is 3 m away and the only one along the heading 0
        expect(at(l, 503, 1, 90, 5), 4, 30, false);
        // Same spot, heading now north: road 4 is 90 degrees off, so the keep rule gives way
        expect(at(l, 503, 1, 0, 5), 3, 40, false);
    }

    static void roundTrip() throws Exception {
        Random r = new Random(11);
        double[][] pts = new double[41][];
        double x = -400;
        double y = 30;
        for (int i = 0; i < pts.length; i++) {
            x += 10 + r.nextDouble() * 15;
            y += r.nextDouble() * 20 - 10;
            pts[i] = p(x, y);
        }
        OsmLimits l = fixture(way(77, "secondary", "60", null, pts), way(5, "service", null, "yes", p(0, 300), p(80, 300)));
        eq(2, l.wayCount());
        // 40 segments are cut into records of 16, 16 and 8 that share their boundary node, plus the service way
        eq(4, l.recordCount());
        eq(17 + 17 + 9 + 2, l.nodeCount());
        eq(20261103, l.dataDate());
        int[] g = l.geometry(77);
        eq(pts.length * 2, g.length);
        for (int i = 0; i < pts.length; i++) {
            // The fixture writes 7 decimals; the file must hold that value rounded to 6
            eq(Math.round(sevenDecimals(lat(pts[i][1])) * 1e6), (long) g[2 * i]);
            eq(Math.round(sevenDecimals(lon(pts[i][0])) * 1e6), (long) g[2 * i + 1]);
        }
        eq(0, l.geometry(999).length);
    }

    static void badFiles() throws Exception {
        OsmLimits good = fixture(way(1, "primary", "60", null, p(0, 0), p(100, 0)));
        // The encoder's output is not exposed; build bad inputs from nothing
        byte[][] bad = {new byte[0], new byte[48], "SGLM".getBytes(StandardCharsets.US_ASCII), new byte[200]};
        for (byte[] b : bad) {
            boolean threw = false;
            try {
                OsmLimits.parse(b);
            } catch (IOException e) {
                threw = true;
            }
            check(threw, "accepted a bad file of " + b.length + " bytes");
        }
        check(good.wayCount() == 1, "good fixture");
        boolean threw = false;
        try {
            OsmLimits.load(new ByteArrayInputStream(new byte[10]));
        } catch (IOException e) {
            threw = true;
        }
        check(threw, "stream of 10 bytes");
    }

    private static Way tagged(long id, String... extra) {
        List<String> t = new ArrayList<>(Arrays.asList("highway", "primary", "maxspeed", "60"));
        t.addAll(Arrays.asList(extra));
        return new Way(id, t.toArray(new String[0]), new double[][] {p(0, 0), p(100, 0)});
    }

    static void schoolZone() throws Exception {
        String hours = "40 @ (Mo-Su 06:30-07:45, 12:00-14:30; PH off; SH off)";
        OsmLimits l = fixture(tagged(1, "maxspeed:conditional", hours));
        expect(at(l, 50, 0, Double.NaN, 5), 1, 40, false);
        OsmLimits m = fixture(tagged(3, "hazard", "school_zone"));
        expect(at(m, 50, 0, Double.NaN, 5), 3, 40, false);
        OsmLimits plain = fixture(tagged(4));
        expect(at(plain, 50, 0, Double.NaN, 5), 4, 60, false);
        OsmLimits no = fixture(tagged(5, "school_zone", "no"));
        expect(at(no, 50, 0, Double.NaN, 5), 5, 60, false);
        OsmLimits slow = fixture(new Way(7, new String[] {"highway", "primary", "maxspeed", "30", "hazard", "school_zone"}, new double[][] {p(0, 0), p(100, 0)}));
        expect(at(slow, 50, 0, Double.NaN, 5), 7, 30, false);
    }

    private static void expectRefused(byte[] b, String why) {
        try {
            OsmLimits.parse(b);
        } catch (IOException e) {
            return;
        }
        throw new AssertionError("accepted " + why);
    }

    static void flippedByte() throws Exception {
        byte[] good = fixtureBytes(way(1, "primary", "60", null, p(0, 0), p(100, 0)));
        OsmLimits.parse(good);
        for (int at : new int[] {25, 48, 52, good.length - 1}) {
            byte[] bad = good.clone();
            bad[at] ^= 1;
            expectRefused(bad, "a file with byte " + at + " flipped");
        }
    }

    static void limitTooHigh() throws Exception {
        byte[] b = fixtureBytes(way(1, "primary", "60", null, p(0, 0), p(100, 0)));
        // First record: varint id delta (1 byte), then the limit byte; fix the checksum so only the range check can refuse it
        b[49] = (byte) 151;
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(b, 0, 44);
        crc.update(b, 48, b.length - 48);
        long v = crc.getValue();
        for (int i = 0; i < 4; i++) {
            b[44 + i] = (byte) (v >>> (8 * i));
        }
        expectRefused(b, "a limit of 151");
        b[49] = (byte) 150;
        crc.reset();
        crc.update(b, 0, 44);
        crc.update(b, 48, b.length - 48);
        v = crc.getValue();
        for (int i = 0; i < 4; i++) {
            b[44 + i] = (byte) (v >>> (8 * i));
        }
        OsmLimits.parse(b);
    }

    private static Way named(long id, String name, String limit, double[]... xy) {
        List<String> t = new ArrayList<>(Arrays.asList("highway", "primary"));
        if (name != null) {
            t.add("name");
            t.add(name);
        }
        t.add("maxspeed");
        t.add(limit);
        return new Way(id, t.toArray(new String[0]), xy);
    }

    private static Way[] chain() {
        return new Way[] {
            named(1, "Main Road", "60", p(0, 0), p(100, 0)),
            named(2, "Main Road", "60", p(100, 0), p(200, 0)),
            named(3, "Main Road", "70", p(200, 0), p(300, 0)),
            named(4, null, "60", p(0, 50), p(100, 50)),
            named(5, null, "60", p(100, 50), p(200, 50)),
            named(6, "Café Road", "60", p(0, 90), p(100, 90)),
        };
    }

    static void namesAndStretches() throws Exception {
        OsmLimits l = fixture(chain());
        check(l.hasNames(), "hasNames");
        eq(6, l.recordCount());
        eq("Main Road", l.nameOf(0));
        eq("Main Road", l.nameOf(2));
        eq(null, l.nameOf(3));
        eq("Café Road", l.nameOf(5));
        eq(2, l.nameCount());
        eq(l.stretchOf(0), l.stretchOf(1));
        check(l.stretchOf(1) != l.stretchOf(2), "a different limit is a different stretch");
        check(l.stretchOf(3) != l.stretchOf(4), "unnamed ways stand alone");
        eq(5, l.stretchCount());
        int[] s = l.stretchRecords(l.stretchOf(0));
        check(Arrays.equals(new int[] {0, 1}, s), "stretch records " + Arrays.toString(s));
        eq(0, l.stretchRecords(-1).length);
        eq(0, l.stretchRecords(99).length);
    }

    static void olderVersionsRefused() throws Exception {
        for (String version : new String[] {"2", "3"}) {
            byte[] old = fixtureBytes(new String[] {"--format", version}, chain());
            try {
                OsmLimits.parse(old);
            } catch (IOException e) {
                check(e.getMessage().contains("version " + version) && e.getMessage().contains("version 4"), "message for v" + version + ": " + e.getMessage());
                continue;
            }
            throw new AssertionError("accepted a version " + version + " file");
        }
        byte[] v4 = fixtureBytes(chain());
        eq(4, v4[4] & 0xff);
        OsmLimits l = OsmLimits.parse(v4);
        check(l.hasNames() && l.nameCount() == 2 && l.stretchCount() == 5, "v4 carries names and stretches");
        // A future version is refused too
        byte[] next = v4.clone();
        next[4] = 5;
        refix(next);
        expectRefused(next, "version 5");
    }

    private static final double[] EMPTY_SPOT = {10000, 10000};

    static void sparseGrid() throws Exception {
        OsmLimits l = fixture(
                way(1, "primary", "70", null, p(0, 0), p(300, 0)),
                way(2, "primary", "60", null, p(20000, 20000), p(20300, 20000)));
        expect(at(l, 100, 0, Double.NaN, 5), 1, 70, false);
        expect(at(l, 20100, 20000, Double.NaN, 5), 2, 60, false);
        // The middle of the box has no listed cell: empty, and the widest circle does not find the roads 14 km away
        check(at(l, EMPTY_SPOT[0], EMPTY_SPOT[1], Double.NaN, 5) == null, "empty cell");
        check(at(l, EMPTY_SPOT[0], EMPTY_SPOT[1], Double.NaN, 200) == null, "empty cells, widest circle");
        eq(0, l.near(lat(EMPTY_SPOT[1]), lon(EMPTY_SPOT[0]), 500, 10).length);
        eq(1, l.near(lat(0), lon(150), 500, 10).length);
        // Outside the box on every side, and far away: Borneo, southern Thailand, the sea
        double[][] outside = {{1.5535, 110.3593}, {7.0086, 100.4747}, {1.2, 104.3}, {0, 0}, {-90, 0}, {90, 180}, {1.3, 103.0}};
        long t0 = System.nanoTime();
        for (double[] o : outside) {
            l.reset();
            check(l.lookup(o[0], o[1], Double.NaN, 200) == null, "something at " + o[0] + "," + o[1]);
            check(l.lookup(o[0], o[1], 90, 5) == null, "something at " + o[0] + "," + o[1] + " with a heading");
            eq(0, l.near(o[0], o[1], 5000, 5).length);
        }
        check((System.nanoTime() - t0) / 1_000_000 < 1000, "outside lookups are quick");
    }

    private static Way malaysiaWay(long id, String maxspeed, double[]... xy) {
        return malaysiaRoad(id, "primary", maxspeed, xy);
    }

    private static Way malaysiaRoad(long id, String highway, String maxspeed, double[]... xy) {
        List<String> t = new ArrayList<>(Arrays.asList("highway", highway));
        if (maxspeed != null) {
            t.add("maxspeed");
            t.add(maxspeed);
        }
        return new Way(id, t.toArray(new String[0]), xy);
    }

    static void malaysiaWays() throws Exception {
        Way[] sg = {
            way(1, "residential", null, null, p(-300, 0), p(300, 0)),
            way(2, "primary", "60", null, p(-300, 2000), p(300, 2000)),
        };
        Way[] my = {
            malaysiaWay(100, "90", p(-300, 30), p(300, 30)),
            malaysiaWay(101, null, p(-300, 5000), p(300, 5000)),
            malaysiaWay(102, "none", p(-300, 6000), p(300, 6000)),
            malaysiaWay(103, "50", p(-300, 7000), p(300, 7000)),
        };
        OsmLimits l = OsmLimits.parse(fixtureBytes(new String[0], sg, my));
        // Only the tagged Malaysian ways are in the file: the untagged ones are 5 km or more from a tagged one
        eq(4, l.wayCount());
        eq(4, l.recordCount());
        check(l.malaysiaOf(l.recordOfWay(100)) && l.malaysiaOf(l.recordOfWay(103)), "flagged Malaysian");
        check(!l.malaysiaOf(l.recordOfWay(1)) && !l.malaysiaOf(l.recordOfWay(2)), "Singapore not flagged");
        eq(-1, l.recordOfWay(101));
        eq(-1, l.recordOfWay(102));
        // Case 2: a Malaysian way gives its own tag
        OsmLimits.Result r = at(l, 0, 7000, Double.NaN, 5);
        expect(r, 103, 50, false);
        check(r.malaysia, "result is Malaysian");
        // Case 3: an untagged Malaysian road gives nothing, never 50 as a default
        check(at(l, 0, 5000, Double.NaN, 5) == null, "untagged Malaysian road");
        check(at(l, 0, 6000, Double.NaN, 5) == null, "maxspeed=none Malaysian road");
        check(at(l, 0, 5000, 90, 200) == null, "untagged Malaysian road, wide circle");
        // Singapore keeps its class default
        r = at(l, 0, 0.5, Double.NaN, 5);
        expect(r, 1, 50, true);
        check(!r.malaysia, "Singapore result");
        expect(at(l, 0, 2000, Double.NaN, 5), 2, 60, false);
        // Case 4: two roads 30 m apart; the nearer one answers, and a Malaysian way never carries the default
        l.reset();
        r = at(l, 0, 27, Double.NaN, 5);
        expect(r, 100, 90, false);
        check(r.malaysia, "Malaysian side of the border");
        l.reset();
        expect(at(l, 0, 3, Double.NaN, 5), 1, 50, true);
        for (double y = -10; y <= 40; y += 0.5) {
            l.reset();
            OsmLimits.Result any = at(l, 0, y, Double.NaN, 20);
            check(any != null, "a road within 20 m at y=" + y);
            check(any.malaysia ? !any.isDefault && any.limitKmh == 90 : any.isDefault && any.limitKmh == 50, "country and limit agree at y=" + y + ": " + any);
        }
        // A zeroed limit makes a no-limit record, whose name and stretch entries the file no longer has: the bytes left over are refused
        byte[] bytes = fixtureBytes(new String[0], new Way[0], new Way[] {malaysiaWay(100, "90", p(0, 0), p(100, 0))});
        byte[] bad = bytes.clone();
        bad[49] = 0;
        refix(bad);
        expectRefused(bad, "a Malaysian record without a limit");
    }

    private static Way[] noLimitMy() {
        return new Way[] {
            malaysiaWay(100, "90", p(-300, 0), p(300, 0)),
            malaysiaRoad(101, "residential", null, p(-300, 15), p(300, 15)),
            malaysiaRoad(102, "motorway_link", null, p(300, 0), p(400, 10), p(500, 40), p(600, 90)),
            malaysiaRoad(103, "residential", null, p(0, -200), p(0, 200)),
            malaysiaRoad(104, "residential", null, p(-300, 500), p(300, 500)),
            malaysiaRoad(105, "tertiary", "none", p(-300, -25), p(300, -25)),
        };
    }

    /** S125d: untagged Malaysian roads beside, crossing and joining a tagged one are stored as "no limit", clipped to the part near it. */
    static void noLimitRecords() throws Exception {
        OsmLimits l = OsmLimits.parse(fixtureBytes(new String[0], new Way[0], noLimitMy()));
        for (int id : new int[] {101, 102, 103, 105}) {
            int r = l.recordOfWay(id);
            check(r >= 0 && l.noLimit(r) && l.malaysiaOf(r) && l.limitOf(r) == 0, "way " + id + " is a no-limit record");
            eq(null, l.nameOf(r));
            eq(-1, l.stretchOf(r));
        }
        check(!l.noLimit(l.recordOfWay(100)), "the tagged way");
        eq(-1, l.recordOfWay(104));
        eq(1, l.stretchCount());
        eq(1, l.stretchRecords(0).length);
        // Clipped to the near part: the crossing road keeps about 30 m each side of the tagged road, the ramp its first 30 m
        double cross = 0;
        int[] g = l.geometry(103);
        for (int i = 0; i < g.length; i += 2) {
            cross = Math.max(cross, Math.abs((g[i] * 1e-6 - LAT0) * M_PER_DEG));
        }
        check(cross > 25 && cross < 45, "the crossing road reaches " + cross + " m from the origin");
        g = l.geometry(102);
        double ramp = Math.hypot((g[g.length - 1] * 1e-6 - LON0) * M_PER_DEG * Math.cos(Math.toRadians(LAT0)) - 300, (g[g.length - 2] * 1e-6 - LAT0) * M_PER_DEG);
        check(ramp > 25 && ramp < 45, "the ramp reaches " + ramp + " m past the tagged road's end");
        // The tagged road answers on its own, and a fix on an untagged road beside it gives no limit
        expect(at(l, 100, 0, Double.NaN, 5), 100, 90, false);
        for (double[] pt : new double[][] {{100, 15}, {100, 12}, {0, 10}, {0, -10}, {310, 1.5}, {100, -25}}) {
            l.reset();
            check(at(l, pt[0], pt[1], Double.NaN, 5) == null, "no limit at " + pt[0] + "," + pt[1]);
            l.reset();
            check(at(l, pt[0], pt[1], Double.NaN, 20) == null, "no limit at " + pt[0] + "," + pt[1] + ", 20 m accuracy");
        }
        // The ramp is one way, along its nodes (north-east): the right way gives no limit, the wrong way the tagged road
        l.reset();
        check(at(l, 310, 1.5, 80, 5) == null, "ramp, right way");
        l.reset();
        expect(at(l, 310, 1.5, 260, 5), 100, 90, false);
        // The hysteresis keeps a no-limit way too: from the untagged road onto the tagged one only when 5 m nearer
        l.reset();
        check(at(l, 100, 15, Double.NaN, 5) == null, "on the untagged road");
        check(at(l, 100, 9, Double.NaN, 5) == null, "still the untagged road, 9 m from the tagged one");
        expect(at(l, 100, 2, Double.NaN, 5), 100, 90, false);
    }

    /** S125d: a "no limit" record is not a limit to the editor, the map or the stretch search. */
    static void noLimitInEditor() throws Exception {
        OsmLimits l = OsmLimits.parse(fixtureBytes(new String[0], new Way[0], noLimitMy()));
        OsmLimits plain = OsmLimits.parse(fixtureBytes(new String[0], new Way[0], new Way[] {malaysiaWay(100, "90", p(-300, 0), p(300, 0))}));
        int[] near = l.near(lat(15), lon(100), 60, 20);
        check(near.length == 1 && l.wayOf(near[0]) == 100, "near gives the tagged road only: " + Arrays.toString(near));
        Corrections c = new Corrections(l, new EditStore());
        eq(1, c.at(lat(15), lon(100), 60, 20).size());
        eq(100L, c.at(lat(15), lon(100), 60, 20).get(0).ways[0]);
        MapGeometry g = MapGeometry.build(l);
        MapGeometry bare = MapGeometry.build(plain);
        eq(bare.segments(0), g.segments(0));
        eq(bare.width(), g.width());
        eq(bare.height(), g.height());
    }

    static void corruptV4() throws Exception {
        Way[] sg = {way(1, "residential", null, null, p(-300, 0), p(300, 0)), way(2, "primary", "60", null, p(-300, 400), p(300, 400))};
        Way[] my = {malaysiaWay(100, "90", p(-300, 30), p(300, 30)), malaysiaWay(103, "50", p(-300, 700), p(300, 900))};
        byte[] good = fixtureBytes(new String[0], sg, my);
        OsmLimits.parse(good);
        // Every shorter file is refused, with and without a repaired checksum
        for (int len = 0; len < good.length; len++) {
            expectRefused(Arrays.copyOf(good, len), "a file cut to " + len);
            if (len >= 48) {
                byte[] cut = Arrays.copyOf(good, len);
                refix(cut);
                expectRefused(cut, "a file cut to " + len + " with its checksum repaired");
            }
        }
        // Every byte after the header changed to a few other values, checksum repaired: refused with an IOException or still
        // a well formed file, never another exception
        int refused = 0;
        int accepted = 0;
        for (int at = 0; at < good.length; at++) {
            if (at >= 44 && at < 48) {
                continue;
            }
            for (int v : new int[] {0, 1, 3, 0x7f, 0x80, 0xff}) {
                byte[] bad = good.clone();
                if ((bad[at] & 0xff) == v) {
                    continue;
                }
                bad[at] = (byte) v;
                refix(bad);
                try {
                    OsmLimits.parse(bad);
                    accepted++;
                } catch (IOException e) {
                    refused++;
                }
            }
        }
        check(refused > accepted, "most damage is refused: " + refused + " refused, " + accepted + " accepted");
        // And without the repair, the checksum catches every single changed byte
        for (int at = 0; at < good.length; at++) {
            byte[] bad = good.clone();
            bad[at] ^= 0x10;
            expectRefused(bad, "byte " + at + " changed");
        }
        // The app's own loader answers null for a damaged file: no limits, no crash
        check(DriveController.parseMap(Arrays.copyOf(good, good.length - 1)) == null, "parseMap on a truncated file");
        check(DriveController.parseMap(new byte[0]) == null, "parseMap on an empty file");
        check(DriveController.parseMap(fixtureBytes(new String[] {"--format", "3"}, chain())) == null, "parseMap on a version 3 file");
        check(DriveController.parseMap(good) != null, "parseMap on the good file");
    }

    /** Distance in metres from a point to the nearest part of a record's line, by the same maths as the lookup. */
    private static double scanDistance(OsmLimits l, int r, double lat, double lon) {
        double mPerLon = M_PER_DEG * Math.cos(Math.toRadians(lat));
        double best = Double.MAX_VALUE;
        double px = 0;
        double py = 0;
        for (int i = 0; i < l.nodesOf(r); i++) {
            double x = (l.lonOf(r, i) * 1e-6 - lon) * mPerLon;
            double y = (l.latOf(r, i) * 1e-6 - lat) * M_PER_DEG;
            if (i > 0) {
                double dx = x - px;
                double dy = y - py;
                double len2 = dx * dx + dy * dy;
                double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, -(px * dx + py * dy) / len2));
                best = Math.min(best, Math.hypot(px + t * dx, py + t * dy));
            }
            px = x;
            py = y;
        }
        return best;
    }

    /** Lookups with no heading against a scan of every record: null exactly when no road is within the radius. */
    private static int compareWithScan(OsmLimits l, double[][] points, double radius) {
        int hits = 0;
        for (double[] pt : points) {
            double nearest = Double.MAX_VALUE;
            double nearestNone = Double.MAX_VALUE;
            for (int r = 0; r < l.recordCount(); r++) {
                double d = scanDistance(l, r, pt[0], pt[1]);
                nearest = Math.min(nearest, d);
                if (l.noLimit(r)) {
                    nearestNone = Math.min(nearestNone, d);
                }
            }
            l.reset();
            OsmLimits.Result res = l.lookup(pt[0], pt[1], Double.NaN, radius);
            if (nearest > radius) {
                check(res == null, "a result " + res + " where the nearest road is " + nearest + " m away at " + pt[0] + "," + pt[1]);
            } else if (nearestNone < nearest + 1e-6) {
                // The nearest road is a no-limit one (S125d): nothing, unless a tagged road is just as near
                check(res == null || res.distanceM <= nearest + 1e-6, "a result " + res + " where the nearest road is a no-limit one at " + pt[0] + "," + pt[1]);
            } else {
                check(res != null, "no result where a road is " + nearest + " m away at " + pt[0] + "," + pt[1]);
                check(res.distanceM >= nearest - 1e-6 && res.distanceM <= nearest + 10 + 1e-6, "distance " + res.distanceM + " against nearest " + nearest);
                hits++;
            }
        }
        return hits;
    }

    static void lookupsMatchFullScan() throws Exception {
        Random rnd = new Random(7);
        List<Way> sg = new ArrayList<>();
        List<Way> my = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            double x = rnd.nextDouble() * 6000 - 3000;
            double y = rnd.nextDouble() * 6000 - 3000;
            double[][] pts = new double[2 + rnd.nextInt(5)][];
            for (int k = 0; k < pts.length; k++) {
                x += rnd.nextDouble() * 120 - 40;
                y += rnd.nextDouble() * 120 - 60;
                pts[k] = p(x, y);
            }
            if (i % 3 == 0) {
                my.add(malaysiaWay(1000 + i, "90", pts));
            } else {
                sg.add(way(1 + i, "tertiary", i % 4 == 0 ? null : "50", null, pts));
            }
        }
        OsmLimits l = OsmLimits.parse(fixtureBytes(new String[0], sg.toArray(new Way[0]), my.toArray(new Way[0])));
        // A dense sample, every 100 m over the box
        List<double[]> points = new ArrayList<>();
        for (double y = -3500; y <= 3500; y += 100) {
            for (double x = -3500; x <= 3500; x += 100) {
                points.add(new double[] {lat(y), lon(x)});
            }
        }
        int hits = compareWithScan(l, points.toArray(new double[0][]), 20);
        int wide = compareWithScan(l, points.subList(0, 700).toArray(new double[0][]), 150);
        check(hits > 15 && wide > 15, "the sample has roads in it: " + hits + ", " + wide);
        System.out.println("     compared " + points.size() + " points with a full scan at 20 m (" + hits + " on a road) and 700 at 150 m (" + wide + ")");
    }

    private static final double[] SG_BOX = {1.158, 1.482, 103.60, 104.09};

    static void realMatchesFullScan() throws Exception {
        OsmLimits l = real();
        Random rnd = new Random(11);
        double[][] points = new double[2500][];
        for (int i = 0; i < points.length; i++) {
            points[i] = new double[] {SG_BOX[0] + rnd.nextDouble() * (SG_BOX[1] - SG_BOX[0]), SG_BOX[2] + rnd.nextDouble() * (SG_BOX[3] - SG_BOX[2])};
        }
        int hits = compareWithScan(l, points, 20);
        System.out.println("     " + points.length + " random points over Singapore against a scan of " + l.recordCount() + " records: " + hits + " on a road");
        check(hits > 100, "hits " + hits);
    }

    static void realBorders() throws Exception {
        OsmLimits l = real();
        // The Johor-Singapore Causeway, untagged: Singapore's class default
        OsmLimits.Result r = l.lookup(1.452628, 103.769254, Double.NaN, 5);
        check(r != null && !r.malaysia && r.isDefault && r.limitKmh == 50, "Causeway " + r);
        // Tuas, the Second Link on the Singapore side
        l.reset();
        r = l.lookup(1.350663, 103.633203, Double.NaN, 5);
        check(r != null && !r.malaysia && r.isDefault && r.limitKmh == 50, "Second Link, Singapore " + r);
        // Lebuhraya Hubungan Kedua on the Malaysian side: its 110, never a default
        l.reset();
        r = l.lookup(1.363107, 103.616824, Double.NaN, 5);
        check(r != null && r.malaysia && !r.isDefault && r.limitKmh == 110 && r.wayId == 32877162L, "Second Link, Malaysia " + r);
        check(l.malaysiaOf(r.record), "malaysiaOf");
        // Jalan Stulang Darat, Johor Bahru
        l.reset();
        r = l.lookup(1.469201, 103.772186, Double.NaN, 5);
        check(r != null && r.malaysia && !r.isDefault && r.limitKmh == 60 && r.wayId == 759972734L, "Johor Bahru " + r);
        // The Johor Bahru CIQ has no tagged road within 20 m
        l.reset();
        check(l.lookup(1.4632, 103.7646, Double.NaN, 20) == null, "CIQ");
        // Outside both: Kuching, Hat Yai, the Strait
        for (double[] o : new double[][] {{1.5535, 110.3593}, {7.0086, 100.4747}, {1.2, 104.3}}) {
            l.reset();
            check(l.lookup(o[0], o[1], Double.NaN, 200) == null, "outside " + o[0] + "," + o[1]);
        }
        // A Singapore record is never a no-limit record; a remnant has no name and no stretch, an untagged stretch has a stretch
        int my = 0;
        int none = 0;
        for (int i = 0; i < l.recordCount(); i++) {
            if (l.malaysiaOf(i)) {
                my++;
            }
            if (l.noLimit(i)) {
                none++;
                check(l.malaysiaOf(i) && (l.editable(i) ? l.stretchOf(i) >= 0 : l.nameOf(i) == null && l.stretchOf(i) == -1), "no-limit record " + i);
            }
        }
        check(my - none > 20000 && none > 20000, "Malaysian records " + my + ", no limit " + none);
        System.out.println("     Malaysian records " + my + " of " + l.recordCount() + ", " + none + " of them no limit");
        // Refuter 02's example: the untagged ramp beside a 110 road gave 110
        l.reset();
        check(l.lookup(1.60674, 103.615043, Double.NaN, 5) == null, "the untagged ramp");
    }

    static void realCost() throws Exception {
        Path f = probeDir.resolve("res/raw/limits.bin");
        byte[] bytes = Files.readAllBytes(f);
        check(bytes.length <= 7_000_000, "limits.bin is " + bytes.length + " bytes, over the 7 MB cap (map redesign M8, raised by R2)");
        Runtime rt = Runtime.getRuntime();
        long best = Long.MAX_VALUE;
        long heap = 0;
        for (int i = 0; i < 5; i++) {
            System.gc();
            long before = rt.totalMemory() - rt.freeMemory();
            long t0 = System.nanoTime();
            OsmLimits l = OsmLimits.parse(bytes);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            System.gc();
            long after = rt.totalMemory() - rt.freeMemory();
            if (i > 0) {
                best = Math.min(best, ms);
            }
            heap = Math.max(heap, after - before);
            check(l.recordCount() > 100000, "records " + l.recordCount());
        }
        System.out.println("     limits.bin " + bytes.length + " bytes; JVM parse " + best + " ms (best of 4 after a warm-up); parsed size about " + (heap / 1048576) + " MB of heap");
        check(best < 5000, "parse took " + best + " ms");
    }

    private static void refix(byte[] b) {
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(b, 0, 44);
        crc.update(b, 48, b.length - 48);
        long v = crc.getValue();
        for (int i = 0; i < 4; i++) {
            b[44 + i] = (byte) (v >>> (8 * i));
        }
    }

    private static int indexOf(byte[] b, String s) {
        byte[] n = s.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i + n.length <= b.length; i++) {
            if (Arrays.equals(Arrays.copyOfRange(b, i, i + n.length), n)) {
                return i;
            }
        }
        return -1;
    }

    static void badNames() throws Exception {
        byte[] good = fixtureBytes(chain());
        OsmLimits.parse(good);
        int at = indexOf(good, "Main Road");
        byte[] longLen = good.clone();
        longLen[at - 1] = 0x7f;
        refix(longLen);
        expectRefused(longLen, "a name longer than the file");
        byte[] badUtf = good.clone();
        badUtf[at] = (byte) 0xff;
        refix(badUtf);
        expectRefused(badUtf, "a name that is not UTF-8");
        // 6 records: 6 name indexes, then 6 stretch deltas
        byte[] badIdx = good.clone();
        badIdx[good.length - 12] = 99;
        refix(badIdx);
        expectRefused(badIdx, "a name index past the table");
        byte[] badStretch = good.clone();
        badStretch[good.length - 1] = 0x7e;
        refix(badStretch);
        expectRefused(badStretch, "a stretch id past the records");
        byte[] cut = Arrays.copyOf(good, good.length - 2);
        refix(cut);
        expectRefused(cut, "a truncated stretch list");
        byte[] extra = Arrays.copyOf(good, good.length + 1);
        refix(extra);
        expectRefused(extra, "a byte after the stretch list");
        byte[] flags = good.clone();
        flags[6] = 2;
        refix(flags);
        expectRefused(flags, "an unknown flag");
    }

    /* ---- the real Singapore file ---- */

    private static OsmLimits real;

    private static OsmLimits real() throws IOException {
        if (real == null) {
            Path f = probeDir.resolve("res/raw/limits.bin");
            check(Files.exists(f), "missing " + f + "; run node tools/osm-limits/build.mjs");
            try (java.io.InputStream in = Files.newInputStream(f)) {
                real = OsmLimits.load(in);
            }
        }
        return real;
    }

    static void realFileHeader() throws Exception {
        long size = Files.size(probeDir.resolve("res/raw/limits.bin"));
        // The target was 4 MB (S125d); the untagged Malaysian trunks and the stretch lists raise it to 4.6 MB (map redesign M3, M4 C11), M8 (owner, 13 Nov 2026) capped it at 5 MB, and R2 (owner, 22 Dec 2026) at 7 MB for the untagged primary and secondary roads
        check(size <= 7_000_000, "file size " + size);
        OsmLimits l = real();
        java.util.Set<Long> sgWays = new java.util.HashSet<>();
        for (int r = 0; r < l.recordCount(); r++) {
            if (!l.malaysiaOf(r)) {
                sgWays.add(l.wayOf(r));
            }
        }
        check(Math.abs(sgWays.size() - 78706) <= 78706 * 0.02, "Singapore way count " + sgWays.size());
        check(l.recordCount() >= l.wayCount() && l.nodeCount() > l.recordCount(), "counts " + l.recordCount() + "/" + l.nodeCount());
        check(l.dataDate() >= 20260101 && l.dataDate() < 20400101, "data date " + l.dataDate());
    }

    static void realNames() throws Exception {
        OsmLimits l = real();
        check(l.hasNames(), "the shipped file has names");
        check(l.nameCount() > 1000, "names " + l.nameCount());
        check(l.stretchCount() > 5000 && l.stretchCount() < l.recordCount(), "stretches " + l.stretchCount());
        int[] seen = new int[l.stretchCount()];
        int named = 0;
        for (int s = 0; s < l.stretchCount(); s++) {
            int[] recs = l.stretchRecords(s);
            check(recs.length > 0, "empty stretch " + s);
            seen[s] = recs.length;
            for (int r : recs) {
                eq(s, l.stretchOf(r));
                eq(l.nameOf(recs[0]), l.nameOf(r));
            }
        }
        int total = 0;
        for (int n : seen) {
            total += n;
        }
        int none = 0;
        for (int r = 0; r < l.recordCount(); r++) {
            // A remnant (the part of an untagged road beside a tagged one) is in no stretch; an untagged stretch is in one (map redesign M5)
            if (l.noLimit(r) && !l.editable(r)) {
                none++;
            } else if (l.nameOf(r) != null) {
                named++;
            }
        }
        eq(l.recordCount() - none, total);
        check(named > total / 2, "named records " + named);
        System.out.println("     names " + l.nameCount() + ", stretches " + l.stretchCount() + ", named records " + named + " of " + l.recordCount());
    }

    /** Coordinates and tags are from the Overpass response of 3 Nov 2026 (the mid vertex of each way). */
    static void spotChecks() throws Exception {
        OsmLimits l = real();
        // Pan-Island Expressway, way 479564873: highway=motorway maxspeed=80 oneway=yes, running west
        expect(l.lookup(1.3393659, 103.6799249, 270, 5), 479564873L, 80, false);
        l.reset();
        // Alexandra Road, way 44584676: highway=primary maxspeed=60 oneway=yes, running south
        expect(l.lookup(1.2830389, 103.801311, 180, 5), 44584676L, 60, false);
        l.reset();
        // Puay Hee Avenue, way 122258967: highway=residential maxspeed=40, two-way
        expect(l.lookup(1.3321735, 103.8726993, Double.NaN, 5), 122258967L, 40, false);
        l.reset();
        // The expressway is not matched against its direction of travel
        OsmLimits.Result wrong = l.lookup(1.3393659, 103.6799249, 90, 5);
        check(wrong == null || wrong.wayId != 479564873L, "wrong-way match " + wrong);
    }

    static void boundedWork() throws Exception {
        OsmLimits l = real();
        Random r = new Random(5);
        int found = 0;
        long t0 = System.nanoTime();
        for (int i = 0; i < 5000; i++) {
            OsmLimits.Result res = l.lookup(1.25 + r.nextDouble() * 0.2, 103.65 + r.nextDouble() * 0.35, r.nextBoolean() ? r.nextDouble() * 360 : Double.NaN, 200);
            if (res != null) {
                found++;
                check(res.distanceM <= 200.0001 && res.limitKmh >= 5 && res.limitKmh <= 150, "result " + res);
            }
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;
        System.out.println("     5000 lookups at 200 m accuracy: " + found + " found, " + ms + " ms");
        check(ms < 30_000, "5000 lookups took " + ms + " ms");
    }
}
