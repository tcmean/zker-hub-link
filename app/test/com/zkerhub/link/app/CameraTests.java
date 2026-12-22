package com.zkerhub.link.app;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.zip.CRC32;

/**
 * Tests for the speed-camera file reader and the camera-ahead lookup (A6 pieces P1 and P2, case rows J1 to J8, J20, J21 and
 * refuter 05 attacks 1, 2, 3 and 10). Fixtures are built by an encoder of the format in tools/speed-cameras/cameras.mjs.
 * Called from ProbeTests; throws if any case fails.
 */
public final class CameraTests {
    private static final double LAT0 = 1.3;
    private static final double LON0 = 103.8;
    private static final double M_PER_DEG = 111195;
    private static final int FIXED = CameraFile.TYPE_FIXED;
    private static final int MOBILE = CameraFile.TYPE_MOBILE;
    private static final int RED = CameraFile.TYPE_RED_LIGHT;
    private static final int UNKNOWN = CameraFile.BEARING_UNKNOWN;

    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private interface Body {
        void run() throws Exception;
    }

    /** A synthetic camera: metres east and north of the origin. */
    private static final class Cam {
        final double x;
        final double y;
        final int type;
        final int bearing;

        Cam(double x, double y, int type, int bearing) {
            this.x = x;
            this.y = y;
            this.type = type;
            this.bearing = bearing;
        }
    }

    private static final class FakeClock implements Anim.Clock {
        long t;

        @Override
        public long now() {
            return t;
        }
    }

    private static double lat(double y) {
        return LAT0 + y / M_PER_DEG;
    }

    private static double lon(double x) {
        return LON0 + x / (M_PER_DEG * Math.cos(Math.toRadians(LAT0)));
    }

    /** The encoded file: records sorted by latitude, ids 1 to n, a good CRC. */
    private static byte[] encode(List<Cam> cams) {
        List<Cam> sorted = new ArrayList<>(cams);
        Collections.sort(sorted, (a, b) -> Double.compare(a.y, b.y));
        ByteBuffer b = ByteBuffer.allocate(32 + 20 * sorted.size()).order(ByteOrder.LITTLE_ENDIAN);
        b.put((byte) 'S').put((byte) 'G').put((byte) 'C').put((byte) 'M');
        b.putShort((short) 2).putShort((short) 0);
        b.putInt(20261110).putInt(20240606).putInt(20240801).putInt(20261101);
        b.putInt(sorted.size()).putInt(0);
        long id = 1;
        for (Cam c : sorted) {
            b.putInt((int) Math.round(lat(c.y) * 1e6)).putInt((int) Math.round(lon(c.x) * 1e6));
            b.put((byte) c.type).put((byte) 1).putShort((short) (c.bearing == UNKNOWN ? 0xffff : c.bearing));
            b.putLong(id++);
        }
        return seal(b.array());
    }

    /** Writes the CRC over every byte but the CRC field itself. */
    private static byte[] seal(byte[] a) {
        CRC32 crc = new CRC32();
        crc.update(a, 0, 28);
        crc.update(a, 32, a.length - 32);
        ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN).putInt(28, (int) crc.getValue());
        return a;
    }

    private static CameraFile file(Cam... cams) throws IOException {
        return CameraFile.parse(encode(Arrays.asList(cams)));
    }

    /** A lookup with a clock and the explicit 300 m trigger unless the test sets another. */
    private static final class Rig {
        final FakeClock clock = new FakeClock();
        final CameraAhead ahead;
        final CameraAhead.Config config = new CameraAhead.Config();

        Rig(CameraFile f) {
            ahead = new CameraAhead(f, clock);
            config.trigger = 1;
            ahead.setConfig(config);
        }

        /** A fix at (x, y) metres, at 50 km/h, limit unknown. */
        void fix(double x, double y, double heading) {
            ahead.onFix(lat(y), lon(x), heading, 50, CameraAhead.NO_LIMIT);
        }

        boolean zone() {
            return ahead.inCameraZone();
        }
    }

    /** A camera {@code d} metres along heading {@code h} from the origin and {@code cross} metres to the right of it. */
    private static Cam along(double h, double d, double cross, int type, int bearing) {
        double s = Math.sin(Math.toRadians(h));
        double c = Math.cos(Math.toRadians(h));
        return new Cam(d * s + cross * c, d * c - cross * s, type, bearing);
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("J1 attack 1: bad CRC, version, size, no records, magic, truncated, bad record are refused with a reason", CameraTests::refused);
        run("J1: a good file parses and keeps every field", CameraTests::parsesGood);
        run("J1: the shipped file: 538 records, types, dates, sorted, unique ids", CameraTests::shippedFile);
        run("J2: a lookup reads a few records, not the file, and takes under 1 ms", CameraTests::searchCost);
        run("J3: ahead, in tolerance and corridor, within the trigger: marked, distance rounded to the step", CameraTests::marked);
        run("J3: the shipped file: 100 m before a real camera it is ahead", CameraTests::shippedAhead);
        run("J4 attack 2: bearing 180 off, 179 off and the 0/359 wrap; the tolerance edge", CameraTests::bearings);
        run("J5: unknown bearing: both ways marks, skip does not", CameraTests::unknownBearing);
        run("J6: below 5 km/h or with no heading the last state is held", CameraTests::holdWhenSlow);
        run("J7 attack 3: a parallel road 25 m off, a crossing flyover: no mark", CameraTests::parallelAndFlyover);
        run("J8: Auto 300 on an expressway, 150 elsewhere; 150, 300 and 500 are exact", CameraTests::triggers);
        run("J20 attack 10: GPS jitter at the zone edge does not flicker the zone", CameraTests::hysteresis);
        run("J21: GPS loss holds 10 s, then clears; a fix without a position does not count", CameraTests::gpsLoss);
        run("passed: more than 15 m behind, or out of the corridor; reported once; not matched again", CameraTests::passedCameras);
        run("muted: never in the zone, the next camera still warns, a pass is still reported", CameraTests::mutedCameras);
        run("types: each switch removes its cameras; a merged red-light camera follows the red-light switch", CameraTests::typeSwitches);
        run("P3 store: muted set, user cameras round-trip, negative IDs, slow unknown bearing and 500 cap", CameraTests::storeRules);
        run("P3 engine: margin, immediate chime, repeat once/until, mobile modes, off-switches and user cameras", CameraTests::engineRules);
        run("Phase 2: all 7 looks, banner position, spoken phrase trigger, S126m stay-unmute-until-passed", CameraTests::phase2Rules);
        run("Phase 3: S126q tracked-exit passes, camera volume, staleness, My cameras edit, S126o no bindService", CameraTests::phase3Rules);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " camera cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   CAM " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL CAM " + name + ": " + t);
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
    }

    private static void refuses(byte[] bytes, String reason, String why) {
        try {
            CameraFile.parse(bytes);
        } catch (IOException e) {
            check(e.getMessage() != null && e.getMessage().contains(reason), why + ": message '" + e.getMessage() + "' lacks '" + reason + "'");
            return;
        } catch (RuntimeException e) {
            throw new AssertionError(why + ": crashed with " + e);
        }
        throw new AssertionError(why + ": was accepted");
    }

    private static byte[] with(byte[] a, int at, int value, int size) {
        byte[] c = a.clone();
        ByteBuffer b = ByteBuffer.wrap(c).order(ByteOrder.LITTLE_ENDIAN);
        if (size == 2) {
            b.putShort(at, (short) value);
        } else {
            b.put(at, (byte) value);
        }
        return c;
    }

    /* ---------------------------------------------------------------- J1 */

    private static void refused() {
        byte[] good = encode(Arrays.asList(new Cam(0, 0, FIXED, 0), new Cam(0, 100, FIXED, 90), new Cam(0, 200, MOBILE, UNKNOWN)));
        byte[] flipped = good.clone();
        flipped[32 + 3] ^= 1;
        refuses(flipped, "checksum", "one flipped record byte");
        refuses(with(good, 36, 5, 1), "checksum", "a record changed without a new CRC");
        refuses(seal(with(good, 4, 1, 2)), "version 1", "version 1");
        refuses(seal(with(good, 4, 3, 2)), "version 3", "version 3");
        byte[] longer = Arrays.copyOf(good, good.length + 1);
        refuses(seal(longer), "size", "one byte too long");
        byte[] shorter = Arrays.copyOf(good, good.length - 20);
        refuses(seal(shorter), "size", "a record short of the count");
        refuses(Arrays.copyOf(good, good.length - 7), "size", "truncated mid-record");
        byte[] none = Arrays.copyOf(good, 32);
        ByteBuffer.wrap(none).order(ByteOrder.LITTLE_ENDIAN).putInt(24, 0);
        refuses(seal(none), "no cameras", "n = 0");
        refuses(Arrays.copyOf(good, 31), "short", "31 bytes");
        refuses(new byte[0], "short", "empty");
        refuses(seal(with(good, 0, 'X', 1)), "magic", "wrong magic");
        refuses(seal(with(good, 32 + 8, 3, 1)), "type", "type 3");
        refuses(seal(with(good, 32 + 10, 360, 2)), "bearing", "bearing 360");
        byte[] unsorted = encode(Arrays.asList(new Cam(0, 0, FIXED, 0), new Cam(0, 100, FIXED, 0)));
        ByteBuffer.wrap(unsorted).order(ByteOrder.LITTLE_ENDIAN).putInt(32, (int) Math.round(lat(500) * 1e6));
        refuses(seal(unsorted), "sorted", "records out of latitude order");
    }

    private static void parsesGood() throws IOException {
        CameraFile f = file(new Cam(0, 0, FIXED, 0), new Cam(0, 100, RED, 359), new Cam(0, 200, MOBILE, UNKNOWN));
        check(f.count() == 3, "3 records");
        check(f.buildDate() == 20261110 && f.speedListDate() == 20240606 && f.mobileListDate() == 20240801 && f.osmDate() == 20261101, "dates");
        check(f.type(0) == FIXED && f.type(1) == RED && f.type(2) == MOBILE, "types");
        check(f.bearing(0) == 0 && f.bearing(1) == 359 && f.bearing(2) == UNKNOWN, "bearings, unknown is " + UNKNOWN);
        check(f.id(0) == 1 && f.id(2) == 3, "ids");
        check(Math.abs(f.latE6(1) - lat(100) * 1e6) < 1, "latitude");
        check(f.lowerBound(f.latE6(1)) == 1 && f.lowerBound(Integer.MAX_VALUE) == 3 && f.lowerBound(Integer.MIN_VALUE) == 0, "lowerBound");
    }

    private static void shippedFile() throws IOException {
        byte[] bytes = Files.readAllBytes(probeDir.resolve("res/raw/sg_cameras.bin"));
        CameraFile f = CameraFile.load(new java.io.ByteArrayInputStream(bytes));
        check(f.count() == 538, "538 records, got " + f.count());
        int fixed = 0;
        int mobile = 0;
        int red = 0;
        int unknown = 0;
        Set<Long> ids = new HashSet<>();
        for (int i = 0; i < f.count(); i++) {
            fixed += f.type(i) == FIXED ? 1 : 0;
            mobile += f.type(i) == MOBILE ? 1 : 0;
            red += f.type(i) == RED ? 1 : 0;
            unknown += f.bearing(i) == UNKNOWN ? 1 : 0;
            ids.add(f.id(i));
            check(i == 0 || f.latE6(i) >= f.latE6(i - 1), "sorted by latitude at " + i);
        }
        check(fixed == 425 && mobile == 8 && red == 105, "types 425/8/105, got " + fixed + "/" + mobile + "/" + red);
        check(unknown == 349, "349 unknown bearings, got " + unknown);
        check(ids.size() == 538, "ids unique");
        check(f.speedListDate() == 20240606 && f.buildDate() > 20260000, "dates read: " + f.buildDate() + " " + f.speedListDate());
    }

    /* ---------------------------------------------------------------- J2 */

    private static void searchCost() throws IOException {
        Random r = new Random(7);
        List<Cam> cams = new ArrayList<>();
        for (int i = 0; i < 266; i++) {
            cams.add(new Cam(r.nextDouble() * 40000, r.nextDouble() * 25000, FIXED, r.nextInt(360)));
        }
        Rig rig = new Rig(CameraFile.parse(encode(cams)));
        int most = 0;
        long start = System.nanoTime();
        int fixes = 2000;
        for (int i = 0; i < fixes; i++) {
            rig.clock.t += 1000;
            rig.fix(r.nextDouble() * 40000, r.nextDouble() * 25000, r.nextInt(360));
            most = Math.max(most, rig.ahead.scanned());
        }
        double msEach = (System.nanoTime() - start) / 1e6 / fixes;
        check(most <= 30, "most records read by one fix: " + most + " of 266");
        check(msEach < 1, "average " + msEach + " ms per fix");
    }

    /* ---------------------------------------------------------------- J3 */

    private static void marked() throws IOException {
        Rig rig = new Rig(file(new Cam(0, 200, FIXED, 0)));
        rig.fix(0, 0, 0);
        check(rig.zone(), "200 m ahead is in the zone");
        CameraAhead.Camera c = rig.ahead.nearest();
        check(c.shownM == 200 && c.id == 1 && c.type == FIXED, "shown 200, id 1, fixed");
        rig.fix(0, -3, 0);
        check(rig.ahead.nearest().shownM == 200, "203 m shows 200: " + rig.ahead.nearest().shownM);
        rig.fix(0, -6, 0);
        check(rig.ahead.nearest().shownM == 210, "206 m shows 210: " + rig.ahead.nearest().shownM);
        rig = new Rig(file(new Cam(0, 299, FIXED, 0)));
        rig.fix(0, 0, 0);
        check(rig.zone(), "299 m is inside 300");
        rig = new Rig(file(new Cam(0, 301, FIXED, 0)));
        rig.fix(0, 0, 0);
        check(!rig.zone(), "301 m is outside 300");
        rig = new Rig(file(new Cam(0, -50, FIXED, 0)));
        rig.fix(0, 0, 0);
        check(!rig.zone(), "a camera behind the car is not ahead");
    }

    private static void shippedAhead() throws IOException {
        CameraFile f = CameraFile.parse(Files.readAllBytes(probeDir.resolve("res/raw/sg_cameras.bin")));
        int tried = 0;
        for (int i = 0; i < f.count() && tried < 20; i++) {
            if (f.type(i) != FIXED || f.bearing(i) == UNKNOWN) {
                continue;
            }
            tried++;
            double h = f.bearing(i);
            double cLat = f.latE6(i) / 1e6;
            double cLon = f.lonE6(i) / 1e6;
            double s = Math.sin(Math.toRadians(h));
            double c = Math.cos(Math.toRadians(h));
            double carLat = cLat - 100 * c / M_PER_DEG;
            double carLon = cLon - 100 * s / (M_PER_DEG * Math.cos(Math.toRadians(cLat)));
            FakeClock clock = new FakeClock();
            CameraAhead a = new CameraAhead(f, clock);
            a.onFix(carLat, carLon, h, 60, 70);
            check(a.inCameraZone(), "camera " + i + " is ahead 100 m before it");
            boolean found = false;
            for (CameraAhead.Camera cam : a.ahead()) {
                found |= cam.id == f.id(i);
            }
            check(found, "camera " + i + " is in the list");
        }
        check(tried == 20, "20 real cameras tried");
    }

    /* ---------------------------------------------------------------- J4 */

    private static boolean markedAt(double heading, int bearing, double d) throws IOException {
        Rig rig = new Rig(file(along(heading, d, 0, FIXED, bearing)));
        rig.fix(0, 0, heading);
        return rig.zone();
    }

    private static void bearings() throws IOException {
        check(markedAt(0, 0, 100), "same direction is marked");
        check(!markedAt(180, 0, 100), "180 off is not marked");
        check(!markedAt(179, 0, 100), "179 off is not marked");
        check(!markedAt(0, 180, 100), "camera bearing 180, heading 0: not marked");
        check(markedAt(359, 0, 100), "heading 359 against camera bearing 0 wraps to 1 off: marked");
        check(markedAt(0, 359, 100), "heading 0 against camera bearing 359: marked");
        check(markedAt(340, 25, 100), "340 against 25 is 45 off across north: marked");
        check(markedAt(45, 0, 100), "45 off is on the edge: marked");
        check(!markedAt(46, 0, 100), "46 off is out");
        check(markedAt(315, 0, 100), "315 against 0 is 45 off: marked");
        check(!markedAt(314, 0, 100), "314 against 0 is 46 off: not marked");
        check(markedAt(90, 90, 100) && markedAt(270, 270, 100), "east and west travel");
        check(!markedAt(90, 270, 100), "opposite on an east-west road: not marked");
    }

    /* ---------------------------------------------------------------- J5 */

    private static void unknownBearing() throws IOException {
        Rig rig = new Rig(file(new Cam(0, 100, FIXED, UNKNOWN)));
        rig.fix(0, 0, 0);
        check(rig.zone(), "both ways is the default: unknown bearing is marked");
        rig.config.unknownBothWays = false;
        rig.ahead.setConfig(rig.config);
        rig.fix(0, 0, 0);
        check(!rig.zone(), "skip: the unknown-bearing camera is not marked");
        Rig known = new Rig(file(new Cam(0, 100, FIXED, 0)));
        known.config.unknownBothWays = false;
        known.ahead.setConfig(known.config);
        known.fix(0, 0, 0);
        check(known.zone(), "skip does not affect a camera with a bearing");
    }

    /* ---------------------------------------------------------------- J6 */

    private static void holdWhenSlow() throws IOException {
        Rig rig = new Rig(file(new Cam(0, 200, FIXED, 0)));
        rig.fix(0, 0, 0);
        check(rig.zone(), "in the zone at 50 km/h");
        rig.clock.t += 1000;
        rig.ahead.onFix(lat(-800), lon(0), Double.NaN, 3, CameraAhead.NO_LIMIT);
        check(rig.zone() && rig.ahead.nearest().shownM == 200, "3 km/h with no heading: held, same distance");
        rig.clock.t += 1000;
        rig.ahead.onFix(lat(-800), lon(0), 180, 4.9, CameraAhead.NO_LIMIT);
        check(rig.zone(), "4.9 km/h with a heading: held");
        rig.clock.t += 1000;
        rig.ahead.onFix(lat(-800), lon(0), Double.NaN, Double.NaN, CameraAhead.NO_LIMIT);
        check(rig.zone(), "no speed and no heading: held");
        rig.clock.t += 1000;
        rig.ahead.onFix(lat(-800), lon(0), Double.NaN, 50, CameraAhead.NO_LIMIT);
        check(rig.zone(), "no heading at 50 km/h: held");
        for (int i = 0; i < 20; i++) {
            rig.clock.t += 1000;
            rig.ahead.onFix(lat(0), lon(0), Double.NaN, 0, CameraAhead.NO_LIMIT);
        }
        check(rig.zone(), "stopped for 20 s with fixes arriving: still held (the GPS hold is for lost fixes)");
        rig.clock.t += 1000;
        rig.ahead.onFix(lat(-800), lon(0), 0, 5, CameraAhead.NO_LIMIT);
        check(!rig.zone(), "5 km/h with a heading far from the camera: the state follows the fix");
        Rig fresh = new Rig(file(new Cam(0, 200, FIXED, 0)));
        fresh.ahead.onFix(lat(0), lon(0), 0, 2, CameraAhead.NO_LIMIT);
        check(!fresh.zone(), "slow from the start: nothing to hold, no mark");
    }

    /* ---------------------------------------------------------------- J7 */

    private static void parallelAndFlyover() throws IOException {
        check(!markedAtCross(45), "a camera on a parallel road 45 m off is not marked");
        check(!markedAtCross(-45), "45 m to the left is not marked");
        check(!markedAtCross(41), "41 m is outside the 40 m corridor");
        check(markedAtCross(39), "39 m is inside the corridor");
        check(markedAtCross(-39), "39 m to the left is inside the corridor");
        Rig rig = new Rig(file(along(0, 100, 5, FIXED, 90)));
        rig.fix(0, 0, 0);
        check(!rig.zone(), "a camera on a road crossing over (bearing 90 off) in the corridor is not marked");
    }

    private static boolean markedAtCross(double cross) throws IOException {
        Rig rig = new Rig(file(along(0, 100, cross, FIXED, 0)));
        rig.fix(0, 0, 0);
        return rig.zone();
    }

    /* ---------------------------------------------------------------- J8 */

    private static boolean zoneAt(int choice, int limit, double d) throws IOException {
        Rig rig = new Rig(file(new Cam(0, d, FIXED, 0)));
        rig.config.trigger = choice;
        rig.ahead.setConfig(rig.config);
        rig.ahead.onFix(lat(0), lon(0), 0, 60, limit);
        return rig.zone();
    }

    private static void triggers() throws IOException {
        int auto = CameraAhead.AUTO;
        check(zoneAt(auto, 90, 290) && !zoneAt(auto, 90, 310), "Auto, limit 90: 300 m");
        check(zoneAt(auto, 80, 290) && !zoneAt(auto, 80, 310), "Auto, limit 80 (the expressway threshold): 300 m");
        check(!zoneAt(auto, 79, 290) && zoneAt(auto, 79, 140) && !zoneAt(auto, 79, 160), "Auto, limit 79: 150 m");
        check(zoneAt(auto, 50, 140) && !zoneAt(auto, 50, 160), "Auto, limit 50: 150 m");
        check(zoneAt(auto, CameraAhead.NO_LIMIT, 290) && !zoneAt(auto, CameraAhead.NO_LIMIT, 310), "Auto, no limit: 300 m");
        check(zoneAt(0, 90, 149) && !zoneAt(0, 90, 151), "fixed 150 even on an expressway");
        check(zoneAt(1, 50, 299) && !zoneAt(1, 50, 301), "fixed 300 even on a local road");
        check(zoneAt(2, 50, 499) && !zoneAt(2, 50, 501), "fixed 500");
    }

    /* ---------------------------------------------------------------- J20 */

    private static void hysteresis() throws IOException {
        Rig rig = new Rig(file(new Cam(0, 1000, FIXED, 0)));
        rig.config.trigger = 0;
        rig.ahead.setConfig(rig.config);
        double[] dists = {160, 152, 149, 158, 142, 165, 178, 170, 182, 170, 153, 149};
        boolean[] want = {false, false, true, true, true, true, true, true, false, false, false, true};
        for (int i = 0; i < dists.length; i++) {
            rig.clock.t += 1000;
            rig.fix(0, 1000 - dists[i], 0);
            check(rig.zone() == want[i], "step " + i + " at " + dists[i] + " m: zone " + rig.zone() + ", wanted " + want[i]);
        }
        Random r = new Random(3);
        Rig jitter = new Rig(file(new Cam(0, 1000, FIXED, 0)));
        jitter.config.trigger = 0;
        jitter.ahead.setConfig(jitter.config);
        int changes = 0;
        boolean last = false;
        for (int i = 0; i < 300; i++) {
            jitter.clock.t += 1000;
            jitter.fix(0, 1000 - (150 + (r.nextDouble() * 20 - 10)), 0);
            boolean z = jitter.zone();
            changes += z != last ? 1 : 0;
            last = z;
        }
        check(changes <= 1, "150 m +-10 m jitter flipped the zone " + changes + " times");
        check(last, "and it ended inside");
    }

    /* ---------------------------------------------------------------- J21 */

    private static void gpsLoss() throws IOException {
        Rig rig = new Rig(file(new Cam(0, 200, FIXED, 0)));
        rig.clock.t = 5000;
        rig.fix(0, 0, 0);
        check(rig.zone(), "in the zone");
        rig.clock.t = 5000 + 9999;
        check(rig.zone(), "9.999 s after the last fix: held");
        rig.clock.t = 5000 + 10000;
        check(rig.zone(), "10.000 s after: held");
        rig.clock.t = 5000 + 10001;
        check(!rig.zone() && rig.ahead.ahead().isEmpty(), "10.001 s after: cleared");
        rig.clock.t = 30000;
        rig.fix(0, 0, 0);
        check(rig.zone(), "a new fix finds it again");
        rig.clock.t = 33000;
        rig.ahead.onFix(Double.NaN, Double.NaN, 0, 50, CameraAhead.NO_LIMIT);
        rig.clock.t = 40500;
        check(!rig.zone(), "a fix without a position at 33 s does not refresh the hold: cleared at 40.5 s");
        rig.fix(0, 0, 0);
        rig.clock.t += 20000;
        rig.fix(0, 0, 0);
        check(rig.zone(), "a fix after a long gap is processed fresh");
    }

    /* ---------------------------------------------------------------- passed, muted, switches */

    private static void passedCameras() throws IOException {
        Rig rig = new Rig(file(new Cam(0, 100, FIXED, 0)));
        rig.fix(0, 0, 0);
        check(rig.zone(), "ahead");
        rig.fix(0, 100, 0);
        check(rig.zone(), "beside the car (0 m): still ahead");
        rig.fix(0, 114, 0);
        check(rig.zone() && rig.ahead.takePassed().isEmpty(), "14 m behind: not yet passed");
        rig.fix(0, 116, 0);
        check(!rig.zone(), "16 m behind: passed");
        check(rig.ahead.takePassed().equals(Collections.singletonList(1L)), "the pass is reported once, with the id");
        check(rig.ahead.takePassed().isEmpty(), "and not again");
        rig.fix(0, 90, 0);
        check(!rig.zone(), "a passed camera is not matched again while in its window");
        Rig left = new Rig(file(along(0, 100, 5, FIXED, 0)));
        left.fix(0, 0, 0);
        check(left.zone(), "ahead in the corridor");
        // S126p 1: 10 m corridor hysteresis holds at 45 m cross-track (40 + 10 = 50 m)
        left.ahead.onFix(lat(20), lon(50), 0, 50, CameraAhead.NO_LIMIT);
        check(left.zone(), "45 m cross-track holds inside 50 m corridor hysteresis (S126p 1)");
        left.ahead.onFix(lat(20), lon(60), 0, 50, CameraAhead.NO_LIMIT);
        check(!left.zone() && left.ahead.takePassed().size() == 1, "55 m cross-track leaves corridor after being ahead: passed");
    }

    private static void mutedCameras() throws IOException {
        Rig rig = new Rig(file(new Cam(0, 100, FIXED, 0), new Cam(0, 200, FIXED, 0)));
        Set<Long> muted = new HashSet<>();
        rig.ahead.setMuted(muted);
        rig.fix(0, 0, 0);
        check(rig.ahead.ahead().size() == 2 && rig.ahead.nearest().id == 1, "two ahead, the nearest first");
        muted.add(1L);
        check(rig.zone() && rig.ahead.nearest().id == 2, "first muted: the second still warns");
        check(rig.ahead.ahead().get(0).muted && !rig.ahead.ahead().get(1).muted, "the muted flag is on the first");
        muted.add(2L);
        check(!rig.zone(), "both muted: not in the zone");
        rig.fix(0, 116, 0);
        check(rig.ahead.takePassed().contains(1L), "a muted camera's pass is still reported");
        muted.remove(1L);
        muted.remove(2L);
        check(rig.zone() && rig.ahead.nearest().id == 2, "unmuted again: the second camera is ahead");
    }

    private static void typeSwitches() throws IOException {
        Rig rig = new Rig(file(new Cam(0, 100, FIXED, 0), new Cam(0, 120, MOBILE, 0), new Cam(0, 140, RED, 0)));
        rig.fix(0, 0, 0);
        check(rig.ahead.ahead().size() == 3, "all three on");
        rig.config.fixed = false;
        rig.ahead.setConfig(rig.config);
        rig.fix(0, 0, 0);
        check(rig.ahead.ahead().size() == 2 && rig.ahead.nearest().type == MOBILE, "fixed off");
        rig.config.mobile = false;
        rig.ahead.setConfig(rig.config);
        rig.fix(0, 0, 0);
        check(rig.ahead.ahead().size() == 1 && rig.ahead.nearest().type == RED, "mobile off");
        rig.config.redLight = false;
        rig.ahead.setConfig(rig.config);
        rig.fix(0, 0, 0);
        check(!rig.zone(), "all off");
        // A fixed camera that absorbed a red-light record carries the flag (S126f): the red-light switch governs it
        byte[] merged = encode(Arrays.asList(new Cam(0, 100, FIXED, 0)));
        merged[32 + 8] = (byte) 0x80;
        Rig m = new Rig(CameraFile.parse(seal(merged)));
        m.config.redLight = false;
        m.ahead.setConfig(m.config);
        m.fix(0, 0, 0);
        check(!m.zone(), "a flagged fixed camera is off with the red-light switch");
        m.config.redLight = true;
        m.config.fixed = false;
        m.ahead.setConfig(m.config);
        m.fix(0, 0, 0);
        check(m.zone() && m.ahead.nearest().redLight, "and on with it, whatever the fixed switch says");
    }

    private static void storeRules() {
        Set<Long> muted = new HashSet<>(Arrays.asList(42L, -3L, 999999999999L));
        String encodedMuted = CameraStore.formatMuted(muted);
        check(CameraStore.parseMuted(encodedMuted).equals(muted), "muted IDs round-trip including negative user IDs");
        check(CameraStore.parseMuted("").isEmpty() && CameraStore.parseMuted("bad,7").equals(Collections.singleton(7L)), "corrupt muted tokens skipped");

        List<CameraStore.UserCamera> users = new ArrayList<>();
        CameraStore.UserCamera u1 = CameraStore.markHere(users, 1.3521, 103.8198, 90.4, 50, 20261214);
        check(u1 != null && u1.id == -1 && u1.bearing == 90, "moving mark stores negative ID and rounded heading");
        CameraStore.UserCamera u2 = CameraStore.markHere(users, 1.3530, 103.8200, 180.0, 2.0, 20261214);
        check(u2 != null && u2.id == -2 && u2.bearing == CameraFile.BEARING_UNKNOWN, "slow/parked mark stores unknown bearing");
        List<CameraStore.UserCamera> back = CameraStore.parseUsers(CameraStore.formatUsers(users));
        check(back.size() == 2 && back.get(0).id == -1 && back.get(0).bearing == 90 && back.get(1).id == -2 && back.get(1).bearing == CameraFile.BEARING_UNKNOWN,
                "user cameras round-trip cleanly");
        check(CameraStore.removeUser(back, -1) && back.size() == 1 && back.get(0).id == -2, "removeUser removes by ID");

        List<CameraStore.UserCamera> full = new ArrayList<>();
        for (int i = 0; i < Theme.CAM_USER_MAX; i++) {
            check(CameraStore.markHere(full, 1.35, 103.82, 0, 50, 0) != null, "can add up to 500 user cameras");
        }
        check(CameraStore.markHere(full, 1.35, 103.82, 0, 50, 0) == null, "501st user camera is refused (S126e)");
    }

    private static void engineRules() throws IOException {
        final long[] now = {1000};
        CameraEngine eng = new CameraEngine(file(new Cam(0, 100, FIXED, 0)), new Anim.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        });
        CameraEngine.Config cfg = new CameraEngine.Config();
        cfg.marginKmh = 5;
        eng.setConfig(cfg);
        eng.onFix(lat(0), lon(0), 0, 74, 70);
        check(!eng.evaluate(74, 70, true, false, false, false, true, true), "within +5 margin: no chime");
        check(eng.state().active && !eng.state().over && eng.state().hudShow && eng.state().hudDist, "approaching badge shown without warning");
        // Over limit + margin (76 > 70 + 5): immediate chime skipping Minimum time over
        check(eng.evaluate(76, 70, true, false, false, false, true, true), "over limit+margin fires immediately");
        check(eng.state().over && eng.state().warnVisual, "state marks over and warnVisual");
        check(!eng.evaluate(76, 70, true, false, false, false, true, true), "once mode does not repeat immediately");
        // Repeat until clear
        cfg.repeatUntilClear = true;
        eng.setConfig(cfg);
        now[0] += Theme.CAM_REPEAT_GAP_MS - 1;
        check(!eng.evaluate(76, 70, true, false, false, false, true, true), "no repeat before gap");
        now[0] += 1;
        check(eng.evaluate(76, 70, true, false, false, false, true, true), "repeat fires after gap");
        // Off-switches (S126o)
        now[0] += Theme.CAM_REPEAT_GAP_MS;
        check(!eng.evaluate(76, 70, true, true, false, false, true, true) && !eng.state().active, "Gear P hides badge and silences chime");
        check(!eng.evaluate(76, 70, true, false, true, false, true, true) && !eng.state().active, "Hide everything hides badge and silences chime");
        check(!eng.evaluate(76, 70, true, false, false, true, true, true) && eng.state().active && !eng.state().warnVisual, "Snooze silences chime and visual flash");
        check(eng.evaluate(76, 70, true, false, false, false, false, true) && eng.state().warnVisual, "Speed limit chime off leaves camera chime independent");
        now[0] += Theme.CAM_REPEAT_GAP_MS;
        eng.onFix(lat(0), lon(0), 0, 76, 70);
        check(eng.evaluate(76, 70, true, false, false, false, true, false) && !eng.state().warnVisual, "Visual off hides visual flash but keeps icon and chime");
        // Mobile cameras default to MOBILE_SHOW (alerts even within limit); MOBILE_OVER hides while within limit, shows + warns when over
        CameraEngine mob = new CameraEngine(file(new Cam(0, 100, MOBILE, 0)), new Anim.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        });
        mob.onFix(lat(0), lon(0), 0, 60, 70);
        mob.evaluate(60, 70, true, false, false, false, true, true);
        check(mob.state().active && !mob.state().over, "default MOBILE_SHOW alerts on mobile camera within limit");
        CameraEngine.Config overOnly = new CameraEngine.Config();
        overOnly.mobileMode = CameraEngine.MOBILE_OVER;
        mob.setConfig(overOnly);
        mob.evaluate(60, 70, true, false, false, false, true, true);
        check(!mob.state().active, "MOBILE_OVER hides mobile camera when within limit");
        check(mob.evaluate(75, 70, true, false, false, false, true, true) && mob.state().active && mob.state().over, "MOBILE_OVER shows and chimes when over limit");
        // User-added camera works even when file is null
        CameraEngine userOnly = new CameraEngine(null, new Anim.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        });
        List<CameraStore.UserCamera> mine = new ArrayList<>();
        CameraStore.markHere(mine, lat(100), lon(0), 0, 50, 0);
        userOnly.setUserCameras(mine);
        userOnly.onFix(lat(0), lon(0), 0, 60, 50);
        check(userOnly.evaluate(60, 50, true, false, false, false, true, true) && userOnly.state().active && userOnly.state().user,
                "user camera detected and chimed even with no binary file");
    }

    private static void phase2Rules() throws IOException {
        // All 7 looks and Banner position stored/clamped round-trip
        java.util.Map<String, Object> stored = new java.util.HashMap<>();
        stored.put(SettingsCodec.CAM_LOOK, Theme.CAM_LOOK_BANNER);
        stored.put(SettingsCodec.CAM_BANNER_X, 120);
        stored.put(SettingsCodec.CAM_BANNER_Y, -10);
        stored.put(SettingsCodec.CAM_HUD_BANNER_X, 35);
        stored.put(SettingsCodec.CAM_HUD_BANNER_Y, 75);
        stored.put(SettingsCodec.CAM_SPOKEN, true);
        CameraEngine.Config parsed = CameraEngine.fromStored(stored);
        check(parsed.look == Theme.CAM_LOOK_BANNER && parsed.bannerX == 100 && parsed.bannerY == 0
                && parsed.hudBannerX == 35 && parsed.hudBannerY == 75 && parsed.spoken,
                "all Phase 2 settings parse and clamp cleanly");
        CameraState sample = CameraEngine.previewState(parsed);
        check(sample.look == Theme.CAM_LOOK_BANNER && sample.progress() > 0f && sample.progress() < 1f
                && sample.spokenPhrase().equals("Speed camera, 220 metres")
                && sample.typeLabel().equals("Speed camera"),
                "preview state carries chosen look, progress and spoken phrase");

        // Spoken TTS triggers once per camera, respects Snooze/Global chime off, and resets after pass
        final long[] now = {1000};
        CameraEngine tts = new CameraEngine(file(new Cam(0, 100, RED, 0)), new Anim.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        });
        CameraEngine.Config cfg = new CameraEngine.Config();
        cfg.spoken = true;
        tts.setConfig(cfg);
        tts.onFix(lat(0), lon(0), 0, 60, 70);
        tts.evaluate(60, 70, true, false, false, true, true, true);
        check(tts.takePendingSpeech() == null, "snoozed suppresses spoken alert");
        tts.evaluate(60, 70, true, false, false, false, false, true);
        String phrase = tts.takePendingSpeech();
        check(phrase != null && phrase.startsWith("Red light camera, "), "speed limit chime off leaves spoken alert independent: " + phrase);
        tts.evaluate(60, 70, true, false, false, false, true, true);
        check(tts.takePendingSpeech() == null, "spoken phrase does not repeat for same camera");

        // S126m: two cameras in range; muting camera 1 from rail keeps camera 1 on rail as Muted until passed,
        // while camera 2 still warns on HUD and chime
        CameraEngine two = new CameraEngine(file(new Cam(0, 100, FIXED, 0), new Cam(0, 200, FIXED, 0)), new Anim.Clock() {
            @Override
            public long now() {
                return now[0];
            }
        });
        two.onFix(lat(0), lon(0), 0, 100, 90);
        Set<Long> muted = new HashSet<>();
        muted.add(1L);
        two.setMuted(muted);
        two.noteRailMuted(1L);
        boolean chimed2 = two.evaluate(100, 90, true, false, false, false, true, true);
        check(chimed2, "second unmuted camera still chimes while first is muted on rail (S126m)");
        check(two.state().active && two.state().id == 1L && two.state().muted, "rail keeps first camera as Muted until passed (S126m)");
        check(two.hudState().active && two.hudState().id == 2L && !two.hudState().muted, "HUD shows second active camera");
        // Pass camera 1 (116 m > 100 + 15 m): rail switches to camera 2
        two.onFix(lat(116), lon(0), 0, 100, 90);
        two.evaluate(100, 90, true, false, false, false, true, true);
        check(two.state().active && two.state().id == 2L && !two.state().muted, "after passing camera 1, rail moves to camera 2");

        // Coordinate formatting for My/Muted lists
        check(CameraData.formatCoords(1352100, 103819800).equals("1.3521, 103.8198"), "micro-degree coords format cleanly");
    }

    private static void phase3Rules() throws Exception {
        // S126q: turning >30 deg away from a tracked camera reports it once via takePassed()
        Rig turnAway = new Rig(file(new Cam(0, 100, FIXED, 0)));
        turnAway.fix(0, 0, 0);
        check(turnAway.zone(), "tracked ahead initially");
        turnAway.fix(0, 0, 90);
        check(!turnAway.zone(), "turned 90 deg away: no longer in zone");
        check(turnAway.ahead.takePassed().equals(Collections.singletonList(1L)), "S126q: bearing-away exit reports via takePassed()");
        check(turnAway.ahead.takePassed().isEmpty(), "reported once only");

        // S126q: GPS hold expiry (10 s) also reports tracked camera via takePassed() so S126m mute never sticks
        Rig gpsDrop = new Rig(file(new Cam(0, 100, FIXED, 0)));
        gpsDrop.fix(0, 0, 0);
        check(gpsDrop.zone(), "tracked before tunnel");
        gpsDrop.clock.t += Theme.CAM_GPS_HOLD_MS + 1;
        check(!gpsDrop.zone(), "expired after 10 s");
        check(gpsDrop.ahead.takePassed().equals(Collections.singletonList(1L)), "S126q: GPS hold expiry reports tracked camera as passed");

        // Camera chime volume setting (S126c item 4)
        java.util.Map<String, Object> volMap = new java.util.HashMap<>();
        volMap.put(SettingsCodec.CAM_VOLUME, 60);
        CameraEngine.Config volCfg = CameraEngine.fromStored(volMap);
        check(volCfg.volume == 60, "camera chime volume reads stored value");
        volMap.put(SettingsCodec.CAM_VOLUME, 200);
        check(CameraEngine.fromStored(volMap).volume == Options.VOLUME_MAX, "camera chime volume clamps high");
        volMap.put(SettingsCodec.CAM_VOLUME, 0);
        check(CameraEngine.fromStored(volMap).volume == Options.VOLUME_MIN, "camera chime volume clamps low");

        // Staleness helper (S126b item 7): >12 months old is flagged honestly
        check(CameraData.isStale(20240606, 20261105), "2024-06-06 vs 2026-11-05 is stale (>12 months)");
        check(!CameraData.isStale(20260101, 20261105), "10 months is not stale");
        check(!CameraData.isStale(20251105, 20261105), "exactly 12 months is not stale");
        check(CameraData.isStale(20251104, 20261105), "12 months + 1 day is stale");

        // My cameras parked edit: type cycle and direction cycle (S126e)
        List<CameraStore.UserCamera> mine = new ArrayList<>();
        CameraStore.UserCamera u = CameraStore.markHere(mine, 1.35, 103.82, 45, 50, 0);
        check(u != null && u.type == CameraFile.TYPE_USER && u.bearing == 45, "starts as My camera at 45 deg");
        check(CameraStore.cycleUserType(mine, u.id) && mine.get(0).type == CameraFile.TYPE_FIXED, "cycles to Fixed");
        check(CameraStore.cycleUserType(mine, u.id) && mine.get(0).type == CameraFile.TYPE_RED_LIGHT, "cycles to Red-light");
        check(CameraStore.cycleUserType(mine, u.id) && mine.get(0).type == CameraFile.TYPE_MOBILE, "cycles to Mobile");
        check(CameraStore.cycleUserType(mine, u.id) && mine.get(0).type == CameraFile.TYPE_USER, "cycles back to My camera");
        check(CameraStore.cycleUserDirection(mine, u.id) && mine.get(0).bearing == 225, "flips 45 -> 225");
        check(CameraStore.cycleUserDirection(mine, u.id) && mine.get(0).bearing == CameraFile.BEARING_UNKNOWN, "flips 225 -> Both ways");
        check(CameraStore.cycleUserDirection(mine, u.id) && mine.get(0).bearing == 0, "flips Both ways -> 0 deg");

        // S126o item 8: no bindService anywhere in com.zkerhub.link.app (spoken alert uses TextToSpeech only)
        java.nio.file.Path appDir = probeDir.resolve("src/com/zkerhub/link/app");
        try (java.util.stream.Stream<java.nio.file.Path> files = java.nio.file.Files.list(appDir)) {
            for (java.nio.file.Path f : files.collect(java.util.stream.Collectors.toList())) {
                if (f.toString().endsWith(".java")) {
                    String src = new String(java.nio.file.Files.readAllBytes(f), java.nio.charset.StandardCharsets.UTF_8);
                    check(!src.contains("bindService("), f.getFileName() + " must not call bindService (S126o 8)");
                }
            }
        }

        // Map editor speed camera road-side placement (LHT: left of A->B faces A->B, right faces B->A)
        // Northbound two-way road (dx=0, dy=100): tap west (offX=-5) -> 0 deg (N), tap east (offX=+5) -> 180 deg (S)
        check(MapCameraPlacement.resolveBearing(0, 100, -5, 50, 0) == 0, "LHT two-way N/S road: left (west) side faces North (0 deg)");
        check(MapCameraPlacement.resolveBearing(0, 100, 5, 50, 0) == 180, "LHT two-way N/S road: right (east) side faces South (180 deg)");
        // Eastbound two-way road (dx=100, dy=0): tap north (offY=+5) -> 90 deg (E), tap south (offY=-5) -> 270 deg (W)
        check(MapCameraPlacement.resolveBearing(100, 0, 50, 5, 0) == 90, "LHT two-way E/W road: left (north) side faces East (90 deg)");
        check(MapCameraPlacement.resolveBearing(100, 0, 50, -5, 0) == 270, "LHT two-way E/W road: right (south) side faces West (270 deg)");
        // Diagonal NE two-way road (dx=100, dy=100): left (NW) -> 45 deg, right (SE) -> 225 deg
        check(MapCameraPlacement.resolveBearing(100, 100, 40, 60, 0) == 45, "LHT two-way NE road: left side faces 45 deg");
        check(MapCameraPlacement.resolveBearing(100, 100, 60, 40, 0) == 225, "LHT two-way NE road: right side faces 225 deg");
        // One-way road ignores side and always follows one-way direction
        check(MapCameraPlacement.resolveBearing(0, 100, 5, 50, 1) == 0, "one-way forward always faces forward");
        check(MapCameraPlacement.resolveBearing(0, 100, -5, 50, 2) == 180, "one-way reverse always faces reverse");
        // Bearing labels & flip
        check("Both ways".equals(MapCameraPlacement.bearingLabel(CameraFile.BEARING_UNKNOWN)), "unknown bearing formats as Both ways");
        check("90° E".equals(MapCameraPlacement.bearingLabel(90)), "90 deg formats as 90° E");
        check(MapCameraPlacement.flipBearing(45) == 225 && MapCameraPlacement.flipBearing(CameraFile.BEARING_UNKNOWN) == 0, "flipBearing flips 180 deg");
        // Hit-testing picks nearest camera within radius and prefers user camera on exact ties
        List<MapCameraPlacement.MapCamera> markers = new ArrayList<>();
        markers.add(new MapCameraPlacement.MapCamera(10L, false, 1350000, 103820000, 100f, 100f, CameraFile.TYPE_FIXED, false, 90, false));
        markers.add(new MapCameraPlacement.MapCamera(-1L, true, 1350000, 103820000, 100f, 100f, CameraFile.TYPE_USER, false, 270, false));
        markers.add(new MapCameraPlacement.MapCamera(20L, false, 1351000, 103820000, 300f, 300f, CameraFile.TYPE_RED_LIGHT, true, 0, false));
        MapCameraPlacement.MapCamera hitTie = MapCameraPlacement.hitTest(markers, 100, 100, 20);
        check(hitTie != null && hitTie.id == -1L, "hitTest prefers user camera on tie");
        check(MapCameraPlacement.hitTest(markers, 200, 200, 20) == null, "hitTest returns null outside radius");
        // CameraStore.saveUser adds new and updates existing user camera in place
        List<CameraStore.UserCamera> savedList = new ArrayList<>();
        CameraStore.UserCamera added = CameraStore.saveUser(savedList, 0, 1352100, 103819800, CameraFile.TYPE_FIXED, 90, 20261214);
        check(added != null && added.id == -1L && added.type == CameraFile.TYPE_FIXED && added.bearing == 90, "saveUser adds new camera with negative ID");
        CameraStore.UserCamera edited = CameraStore.saveUser(savedList, added.id, 1352200, 103819900, CameraFile.TYPE_RED_LIGHT, 270, 20261215);
        check(edited != null && edited.id == added.id && savedList.size() == 1 && edited.latE6 == 1352200 && edited.bearing == 270 && edited.createdDay == 20261214,
                "saveUser updates existing user camera in place preserving ID and createdDay");

        // Mark camera in Quick button settings slots & sign double-tap wiring
        int markOrd = QuickItems.Item.MARK_CAMERA.ordinal();
        check(QuickItems.valid(markOrd) && "Mark camera".equals(QuickItems.slotLabel(markOrd)), "Mark camera is a valid Quick button slot");
        int[] slots = {0, 1, 2, 3, 4, 5, 6, 7};
        boolean sawMark = false;
        for (int step = 0; step < QuickItems.SLOT_ITEMS + 5; step++) {
            slots[0] = QuickItems.next(slots, 0);
            if (slots[0] == markOrd) {
                sawMark = true;
                break;
            }
        }
        check(sawMark, "QuickItems.next offers Mark camera in Quick button slots");
        String railSrc = new String(java.nio.file.Files.readAllBytes(appDir.resolve("RailView.java")), java.nio.charset.StandardCharsets.UTF_8);
        check(railSrc.contains("host.signDoubleTap();") && railSrc.contains("Theme.Timing.SIGN_DOUBLE_TAP"),
                "RailView wires sign double-tap for both visible sign and hidden tab");

        // Separate toggle to chime on approach even when under the speed limit
        final long[] clk = {1000L};
        CameraEngine underEng = new CameraEngine(file(new Cam(0, 100, FIXED, 0)), new Anim.Clock() {
            @Override
            public long now() {
                return clk[0];
            }
        });
        java.util.Map<String, Object> alwaysMap = new java.util.HashMap<>();
        alwaysMap.put(SettingsCodec.CAM_CHIME_ALWAYS, true);
        CameraEngine.Config alwaysCfg = CameraEngine.fromStored(alwaysMap);
        check(alwaysCfg.chimeAlways, "CAM_CHIME_ALWAYS reads true from stored prefs");
        underEng.setConfig(alwaysCfg);
        underEng.onFix(lat(0), lon(0), 0, 60, 90);
        check(underEng.evaluate(60, 90, true, false, false, false, true, true), "chimes once on approach under the limit when chimeAlways is on");
        check(!underEng.evaluate(60, 90, true, false, false, false, true, true), "does not repeat under the limit");

        // Quick button dropdown slotOptions & pick (with clean swap when picking an item already in another slot)
        int[] opts = QuickItems.slotOptions();
        int edgeOrd = QuickItems.Item.EDGE_WARNING.ordinal();
        check(opts.length == QuickItems.SLOT_ITEMS + 3 && opts[0] == -1 && opts[opts.length - 2] == markOrd && opts[opts.length - 1] == edgeOrd,
                "slotOptions lists Empty, 12 Sign items, Mark camera, and Edge warning");
        int[] pickSlots = {0, 1, 2, 3, 4, 5, 6, 7};
        QuickItems.pick(pickSlots, 0, markOrd);
        check(pickSlots[0] == markOrd, "pick assigns Mark camera directly");
        QuickItems.pick(pickSlots, 0, 1);
        check(pickSlots[0] == 1 && pickSlots[1] == markOrd, "picking an item used in another slot swaps cleanly");

        // Camera+ mark confirmation animation and auto-fading rail chevron/off-icons
        final long[] mClk = {5000L};
        RailMotion rm = new RailMotion(new Anim.Clock() {
            @Override
            public long now() {
                return mClk[0];
            }
        });
        check(!rm.camMarkActive() && rm.camMarkAlpha() == 0f, "camera mark badge inactive initially");
        rm.markCamera();
        check(rm.camMarkActive(), "camera mark badge active after markCamera()");
        mClk[0] += Theme.CAM_MARK_IN_MS / 2;
        check(rm.camMarkAlpha() > 0f && rm.camMarkAlpha() < 1f && rm.camMarkScale() > Theme.CAM_MARK_SCALE_FROM, "pops in smoothly");
        mClk[0] = 5000L + Theme.CAM_MARK_IN_MS + 100;
        check(rm.camMarkAlpha() == 1f && rm.camMarkScale() == 1f, "holds at full alpha and scale");
        mClk[0] = 5000L + Theme.CAM_MARK_EFFECT_MS + 1;
        check(!rm.camMarkActive() && rm.camMarkAlpha() == 0f, "ends cleanly after CAM_MARK_EFFECT_MS");

        check(rm.chromeAlpha() == 1f && !rm.chromeMoving(), "chrome visible initially");
        rm.chromeHide();
        check(rm.chromeMoving(), "chrome fades out");
        mClk[0] += Theme.RAIL_CHROME_FADE_OUT_MS / 2;
        check(rm.chromeAlpha() > 0f && rm.chromeAlpha() < 1f, "mid fade-out");
        mClk[0] += Theme.RAIL_CHROME_FADE_OUT_MS;
        check(rm.chromeAlpha() == 0f && !rm.chromeMoving(), "fully faded out when idle");
        rm.chromeShow();
        check(rm.chromeMoving(), "chrome fades back in on touch");
        mClk[0] += Theme.RAIL_CHROME_FADE_IN_MS;
        check(rm.chromeAlpha() == 1f && !rm.chromeMoving(), "fully visible after fade-in");
    }
}
