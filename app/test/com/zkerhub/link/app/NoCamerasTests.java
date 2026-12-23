package com.zkerhub.link.app;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Build 1010102 (release-1-1-1 brief 44): a map without speed cameras (R71), words that name no regions (R72), the guard on
 * "Confirm disable" (R73) and the camera file that is handed over again (R74).
 */
public final class NoCamerasTests {
    private static final double LAT0 = 1.3;
    private static final double LON0 = 103.8;
    private static final double M_PER_DEG = 111195.0;

    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private NoCamerasTests() {
    }

    public static void runAll(Path dir) throws Exception {
        probeDir = dir;
        passed = 0;
        failures.clear();
        run("R71 no records: valid with format 3, refused with 2, no value and the built-in map", NoCamerasTests::reader);
        run("R71 a truncated or damaged file with no records is refused", NoCamerasTests::damaged);
        run("R71 the install takes format 3, refuses 2 and no value, and 4 still needs an app update", NoCamerasTests::install);
        run("R71 an installed pack is read with its own format, the built-in map must have cameras", NoCamerasTests::loading);
        run("R71 the installed and the available card say No speed cameras", NoCamerasTests::cards);
        run("R71 the Cameras page's line, with own and muted counts", NoCamerasTests::status);
        run("R71 a map without cameras as the only map and next to others", NoCamerasTests::choosing);
        run("R71 in a drive the alert goes with such a map and comes back with the other", NoCamerasTests::switching);
        run("R71 an own marked camera alerts in a map without cameras", NoCamerasTests::ownCamera);
        run("R72 no region is named", NoCamerasTests::words);
        run("R73 Confirm disable ignores taps for 600 ms, and they do not restart the 5 s", NoCamerasTests::disable);
        run("R74 the same file again keeps a tracked, a muted and a just passed camera", NoCamerasTests::sameFile);
        run("R74 none again keeps an own camera tracked", NoCamerasTests::noneAgain);
        run("R74 another file, and from none to one and back, reset", NoCamerasTests::otherFile);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " build 1010102 cases failed: " + failures);
        }
    }

    private interface Case {
        void run() throws Exception;
    }

    private static void run(String name, Case c) {
        try {
            c.run();
            passed++;
            System.out.println("ok   1010102: " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL 1010102: " + name + ": " + t);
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

    /* ---------------------------------------------------------------- files */

    /** A camera file of fixed cameras that face north, each so many metres north of the start. */
    private static byte[] cameraBytes(double... north) {
        ByteBuffer b = ByteBuffer.allocate(32 + 20 * north.length).order(ByteOrder.LITTLE_ENDIAN);
        b.put((byte) 'S').put((byte) 'G').put((byte) 'C').put((byte) 'M');
        b.putShort((short) 2).putShort((short) 0);
        b.putInt(20261220).putInt(0).putInt(0).putInt(20261220);
        b.putInt(north.length).putInt(0);
        long id = 1;
        for (double m : north) {
            b.putInt((int) Math.round(lat(m) * 1e6)).putInt((int) Math.round(LON0 * 1e6));
            b.put((byte) CameraFile.TYPE_FIXED).put((byte) 1).putShort((short) 0);
            b.putLong(id++);
        }
        return seal(b.array());
    }

    private static byte[] seal(byte[] a) {
        CRC32 crc = new CRC32();
        crc.update(a, 0, 28);
        crc.update(a, 32, a.length - 32);
        ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN).putInt(28, (int) crc.getValue());
        return a;
    }

    private static double lat(double north) {
        return LAT0 + north / M_PER_DEG;
    }

    private static CameraFile read(byte[] b, int format) throws IOException {
        return CameraFile.load(new ByteArrayInputStream(b), format);
    }

    private static String refusal(byte[] b, int format) {
        try {
            read(b, format);
            return null;
        } catch (IOException e) {
            return e.getMessage();
        }
    }

    private static String json(String id, Integer format, int cameras) {
        return "{\"id\":\"" + id + "\",\"name\":\"X\",\"dataDate\":20261220,\"roadCount\":10,\"cameraCount\":" + cameras
                + ",\"coreBounds\":[1.0,103.0,2.0,104.0]" + (format == null ? "" : ",\"camerasFormat\":" + format) + "}";
    }

    /* ---------------------------------------------------------------- R71 */

    private static void reader() throws Exception {
        byte[] empty = cameraBytes();
        eq(32, empty.length);
        eq(0, read(empty, 3).count());
        eq(0, read(empty, 3).lowerBound(1_300_000));
        eq("Camera file holds no cameras", refusal(empty, 2));
        PackMeta none = PackMeta.parsePackJson(json("x", null, 0));
        eq(2, none.camerasFormat);
        eq("Camera file holds no cameras", refusal(empty, none.camerasFormat));
        try {
            CameraFile.parse(empty);
            throw new AssertionError("the built-in map's reader took no records");
        } catch (IOException expected) {
            eq("Camera file holds no cameras", expected.getMessage());
        }
        eq(2, PackMeta.bundled(1, 1, 1).camerasFormat);
        eq(1, read(cameraBytes(100), 3).count());
        eq(1, read(cameraBytes(100), 2).count());
    }

    private static void damaged() {
        byte[] empty = cameraBytes();
        check(refusal(Arrays.copyOf(empty, 31), 3).contains("too short"), "truncated");
        check(refusal(new byte[0], 3).contains("too short"), "empty");
        check(refusal(Arrays.copyOf(empty, 52), 3).contains("size does not match"), "records that the count does not have");
        byte[] one = cameraBytes(100);
        check(refusal(Arrays.copyOf(one, 32), 3).contains("size does not match"), "cut to the header");
        byte[] flipped = empty.clone();
        flipped[8] ^= 1;
        check(refusal(flipped, 3).contains("checksum"), "damaged header");
        byte[] magic = empty.clone();
        magic[0] = 'X';
        check(refusal(magic, 3).contains("magic"), "not a camera file");
    }

    private static PackMeta.Manifest manifest(PackMeta... packs) {
        return new PackMeta.Manifest(1, "2026-12-22", Arrays.asList(packs));
    }

    private static File zip(File dir, String name, String packJson, byte[] cameras) throws Exception {
        byte[] limits = Files.readAllBytes(probeDir.resolve("res/raw/limits.bin"));
        File out = new File(dir, name);
        String[] names = {"pack.json", "limits.bin", "cameras.bin", "mapbg.bin"};
        byte[][] data = {packJson.getBytes(StandardCharsets.UTF_8), limits, cameras, {'S', 'G', 'B', 'G', 1, 0, 0}};
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(out))) {
            for (int i = 0; i < names.length; i++) {
                z.putNextEntry(new ZipEntry(names[i]));
                z.write(data[i]);
                z.closeEntry();
            }
        }
        return out;
    }

    private static String installFails(PackStore store, File zip, String id) {
        try {
            store.installZip(zip, id, 0);
            return null;
        } catch (IOException e) {
            return e.getMessage();
        }
    }

    private static void install() throws Exception {
        File files = Files.createTempDirectory("zhl-nocam").toFile();
        try {
            PackStore store = PackStore.open(files);
            PackMeta got = store.installZip(zip(files, "a.zip", json("aa", 3, 0), cameraBytes()), "aa", 0);
            eq(3, got.camerasFormat);
            check(got.formatSupported(), "3 is supported");
            eq("Camera file holds no cameras", installFails(store, zip(files, "b.zip", json("bb", 2, 0), cameraBytes()), "bb"));
            eq("Camera file holds no cameras", installFails(store, zip(files, "c.zip", json("cc", null, 0), cameraBytes()), "cc"));
            eq("Pack requires a newer version of Zker Hub Link", installFails(store, zip(files, "d.zip", json("dd", 4, 0), cameraBytes()), "dd"));
            check(!PackMeta.parsePackJson(json("dd", 4, 0)).formatSupported(), "4 is newer");
            // A refused update leaves the installed one
            eq("Camera file holds no cameras", installFails(store, zip(files, "e.zip", json("aa", 2, 0), cameraBytes()), "aa"));
            eq(3, store.readInstalled("aa").camerasFormat);
            check(store.readInstalled("bb") == null && store.readInstalled("cc") == null && store.readInstalled("dd") == null, "nothing installed");
        } finally {
            PackStore.deleteTree(files);
        }
    }

    private static void loading() throws Exception {
        SourcePins pins = new SourcePins(probeDir);
        pins.times("MapCache", "cam = CameraFile.load(in, meta.camerasFormat);", 1);
        check(pins.body("MapCache", "private static CameraFile loadBundledCameras(Context context)", 1).contains("returnCameraFile.load(in);"), "strict");
        pins.times("PackStore", "CameraFile.load(in, meta.camerasFormat);", 1);
    }

    private static void cards() throws Exception {
        check(PackMeta.parsePackJson(json("aa", 3, 0)).withoutCameras(), "installed");
        check(PackMeta.parseManifest("{\"schemaVersion\":1,\"packs\":[" + json("aa", 3, 0) + "]}").packs.get(0).withoutCameras(), "available");
        check(!PackMeta.parsePackJson(json("aa", 2, 14)).withoutCameras(), "14 cameras");
        check(!PackMeta.parsePackJson(json("aa", 3, 14)).withoutCameras(), "format 3 with cameras");
        // With format 2 or none, a count of 0 says nothing, as before
        check(!PackMeta.parsePackJson(json("aa", 2, 0)).withoutCameras(), "format 2");
        check(!PackMeta.parsePackJson(json("aa", null, 0)).withoutCameras(), "no format");
        File files = Files.createTempDirectory("zhl-nocam-card").toFile();
        try {
            PackStore store = PackStore.open(files);
            store.installZip(zip(files, "a.zip", json("aa", 3, 0), cameraBytes()), "aa", 0);
            check(store.readInstalled("aa").withoutCameras(), "as read from the disk");
        } finally {
            PackStore.deleteTree(files);
        }
        SourcePins pins = new SourcePins(probeDir);
        for (String v : new String[] {"p", "r"}) {
            pins.times("MapsPage", "if (" + v + ".withoutCameras()) { if (meta.length() > 0) { meta.append(\" · \"); } meta.append(\"No speed cameras\"); }", 1);
        }
    }

    private static void status() throws Exception {
        eq("No speed cameras in this map", CameraData.statusText(0, 20261220, 0, 0));
        eq("No speed cameras in this map · 2 mine · 1 muted", CameraData.statusText(0, 20261220, 2, 1));
        eq("No speed cameras in this map · 1 muted", CameraData.statusText(0, 0, 0, 1));
        eq("280 cameras (2026-12-20)", CameraData.statusText(280, 20261220, 0, 0));
        eq("280 cameras (2026-12-20) · 2 mine · 1 muted", CameraData.statusText(280, 20261220, 2, 1));
        new SourcePins(probeDir).times("CameraData", "return statusText(file.count(), file.buildDate(), userCount, mutedCount);", 1);
    }

    private static void choosing() throws Exception {
        File files = Files.createTempDirectory("zhl-nocam-pick").toFile();
        try {
            PackStore store = PackStore.open(files);
            store.installZip(zip(files, "a.zip", json("aa", 3, 0), cameraBytes()), "aa", 0);
            PackMeta built = PackMeta.bundled(20261220, 1, 1);
            List<PackMeta.Part> parts = new ArrayList<>();
            eq("aa", store.choose(Double.NaN, Double.NaN, null, true, built, parts));
            eq("aa", store.choose(LAT0, LON0, PackMeta.BUNDLED_ID, true, built, parts));
            MapsLayout.Plan only = MapsLayout.plan(true, store.installed(true, built), null);
            check(!only.empty && only.downloads.size() == 1, "the only map");
            eq(2, store.installed(false, built).size());
            eq("aa", store.choose(Double.NaN, Double.NaN, "aa", false, built, parts));
            eq(PackMeta.BUNDLED_ID, store.choose(Double.NaN, Double.NaN, PackMeta.BUNDLED_ID, false, built, parts));
            // Outside its box the built-in map is chosen, as for any other download
            eq(PackMeta.BUNDLED_ID, store.choose(5.0, 101.0, "aa", false, built, parts));
        } finally {
            PackStore.deleteTree(files);
        }
    }

    /* ---------------------------------------------------------------- the engine */

    private static final class Drive {
        long now = 1000;
        final CameraEngine eng;

        Drive(CameraFile file) {
            eng = new CameraEngine(file, () -> now);
        }

        /** A fix so many metres north of the start, heading north, and what is then shown. */
        CameraState at(double north) {
            now += 1000;
            eng.onFix(lat(north), LON0, 0, 60, 70);
            return shown();
        }

        CameraState shown() {
            eng.evaluate(60, 70, true, false, false, false, true, true);
            return eng.state();
        }
    }

    private static CameraFile oneAhead() throws IOException {
        return CameraFile.parse(cameraBytes(100));
    }

    private static List<CameraStore.UserCamera> mine() {
        List<CameraStore.UserCamera> out = new ArrayList<>();
        CameraStore.markHere(out, lat(100), LON0, 0, 50, 0);
        return out;
    }

    private static void switching() throws Exception {
        CameraFile with = oneAhead();
        Drive d = new Drive(with);
        check(d.at(0).active, "alert");
        d.eng.setFile(read(cameraBytes(), 3));
        check(!d.shown().active && !d.at(10).active, "gone");
        d.eng.setFile(with);
        check(d.at(20).active, "back");
    }

    private static void ownCamera() throws Exception {
        Drive d = new Drive(read(cameraBytes(), 3));
        d.eng.setUserCameras(mine());
        CameraState s = d.at(0);
        check(s.active && s.user, "own camera alerts");
    }

    private static void sameFile() throws Exception {
        CameraFile file = oneAhead();
        Drive d = new Drive(file);
        check(d.at(0).active, "tracked");
        d.eng.setFile(file);
        check(d.eng.state().active && d.eng.hudState().active, "still shown, with no new fix");
        check(d.shown().active, "still tracked");

        d.eng.setMuted(new HashSet<>(Collections.singletonList(1L)));
        d.eng.noteRailMuted(1);
        check(d.shown().muted, "muted");
        d.eng.setFile(file);
        check(d.eng.state().active && d.eng.state().muted, "still muted");
        check(d.shown().muted, "and after the next look");

        Drive p = new Drive(file);
        p.at(0);
        check(!p.at(130).active, "passed");
        p.eng.setFile(file);
        check(!p.at(50).active, "a passed camera is not taken again");
    }

    private static void noneAgain() {
        Drive d = new Drive(null);
        d.eng.setUserCameras(mine());
        check(d.at(0).active, "tracked");
        d.eng.setFile(null);
        d.eng.setFile(null);
        check(d.eng.state().active, "still shown");
        check(d.shown().active, "still tracked");
    }

    private static void otherFile() throws Exception {
        Drive d = new Drive(oneAhead());
        check(d.at(0).active, "tracked");
        // The same content, another object
        d.eng.setFile(oneAhead());
        check(!d.eng.state().active && !d.shown().active, "reset");

        Drive p = new Drive(oneAhead());
        p.at(0);
        p.at(130);
        p.eng.setFile(oneAhead());
        check(p.at(50).active, "a new file forgets what was passed");

        Drive n = new Drive(null);
        n.eng.setUserCameras(mine());
        check(n.at(0).active, "own camera");
        CameraFile file = oneAhead();
        n.eng.setFile(file);
        check(!n.shown().active, "from none to one");
        check(n.at(10).active, "tracked again");
        n.eng.setFile(null);
        check(!n.shown().active, "and back");
    }

    /* ---------------------------------------------------------------- R72, R73 */

    private static void words() throws Exception {
        SourcePins pins = new SourcePins(probeDir);
        pins.times("MapsPage", "\"Tap \\\"Check for updates\\\" above to see the maps you can download.\"", 1);
        pins.times("CameraPage", "\"Alert ahead of fixed, red-light, mobile and saved cameras (offline, from the map in use)\"", 1);
        check(!pins.bare("MapsPage").contains("from GitHub (") && !pins.bare("CameraPage").contains("Peninsular"), "no region named");
    }

    private static void disable() throws Exception {
        long asked = 1000;
        eq(MapsLayout.TAP_ARM, MapsLayout.confirmTap(false, asked, 0));
        eq(MapsLayout.TAP_IGNORED, MapsLayout.confirmTap(true, asked, asked));
        eq(MapsLayout.TAP_IGNORED, MapsLayout.confirmTap(true, asked + 599, asked));
        eq(MapsLayout.TAP_CONFIRM, MapsLayout.confirmTap(true, asked + 601, asked));
        eq(MapsLayout.TAP_CONFIRM, MapsLayout.confirmTap(true, asked + Theme.MAP_CONFIRM_MS, asked));
        eq(MapsLayout.TAP_ARM, MapsLayout.confirmTap(true, asked + Theme.MAP_CONFIRM_MS + 1, asked));
        // The page: one path for Disable and Remove, and only a tap that asks sets the time
        SourcePins pins = new SourcePins(probeDir);
        pins.same("MapsPage", "private void handleRemove(PackMeta p)", "{ if (p.bundled && MapsLayout.guarded(Anim.now(), toggledAt)) { return; } "
                + "long now = Anim.now(); int tap = MapsLayout.confirmTap(p.id.equals(confirmRemoveId), now, confirmRemoveAt); "
                + "if (tap == MapsLayout.TAP_ARM) { confirmRemoveId = p.id; confirmRemoveAt = now; render(); return; } "
                + "if (tap == MapsLayout.TAP_IGNORED) { return; } confirmRemoveId = null; "
                + "if (p.bundled) { toggledAt = Anim.now(); prefs.putBool(SettingsCodec.MAP_BUNDLED_OFF, true); notice = \"Bundled SG + MY disabled\"; } "
                + "else { store.remove(p.id); notice = \"Removed \" + p.name; } render(); reloadAsync(); }");
        pins.times("MapsPage", "confirmRemoveAt = ", 1);
    }
}
