package com.zkerhub.link.app;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * A broken or older Singapore or Peninsular Malaysia download is not used over the bundled map (release-1-1-1 R46, R47, brief 13).
 * The broken packs are the published zips where {@code ZKER_PACK_DIST} (or {@code tools/maps/dist}) holds them; without them the
 * bundled map's files stand in, under the same pack.json fields.
 */
public final class SupersededTests {
    private static final double[] SINGAPORE = {1.3521, 103.8198};
    private static final double[] KUALA_LUMPUR = {3.1390, 101.6869};
    private static Path probeDir;
    private static File real;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private SupersededTests() {
    }

    public static void runAll(Path dir) throws Exception {
        probeDir = dir;
        passed = 0;
        failures.clear();
        String dist = System.getenv("ZKER_PACK_DIST");
        File at = dist != null ? new File(dist) : dir.resolve("../tools/maps/dist").toFile();
        real = new File(at, "sg.zip").isFile() && new File(at, "my-peninsular.zip").isFile() ? at : null;
        System.out.println("     superseded maps: " + (real != null ? "the real zips in " + real : "stand-in packs (no zips found)"));
        run("R46 the upgrade from 1.1.0 with a broken pack active: the first start uses the bundled map", SupersededTests::upgrade);
        run("R46 auto-switch off and the broken pack stored as active: the bundled map", SupersededTests::stored);
        run("R46 an older pack is set aside, newer date or not of the broken builder", SupersededTests::olderAndUncounted);
        run("R46 a newer good pack, and one of the bundle's date, are used", SupersededTests::goodPack);
        run("R46 with the bundled map disabled or bundled_maps.json unreadable nothing is superseded", SupersededTests::disabled);
        run("R46 other regions are untouched", SupersededTests::otherRegions);
        run("R47 an update is offered for a pack of the same date", SupersededTests::updateOffered);
        run("R47 the Maps page's words", SupersededTests::words);
        run("R46 R47 every chooser leaves a superseded pack out; the edit check keeps it", SupersededTests::wiring);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " superseded-map cases failed: " + failures);
        }
    }

    private interface Case {
        void run() throws Exception;
    }

    private static void run(String name, Case c) {
        try {
            c.run();
            passed++;
            System.out.println("ok   superseded: " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL superseded: " + name + ": " + t);
        }
    }

    private static void eq(Object want, Object got) {
        if (want == null ? got != null : !want.equals(got)) {
            throw new AssertionError("expected <" + want + "> but was <" + got + ">");
        }
    }

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }

    private static List<PackMeta.Part> parts() throws Exception {
        List<PackMeta.Part> parts = PackMeta.parseBundled(new String(Files.readAllBytes(probeDir.resolve("res/raw/bundled_maps.json")), StandardCharsets.UTF_8));
        eq(2, parts.size());
        return parts;
    }

    private static int bundleDate() throws Exception {
        return parts().get(0).dataDate;
    }

    private static final PackMeta BUNDLED = PackMeta.bundled(20261220, 1, 1);

    private interface With {
        void run(PackStore store) throws Exception;
    }

    private static void withStore(With w) throws Exception {
        File files = Files.createTempDirectory("zhl-superseded").toFile();
        try {
            w.run(PackStore.open(files));
        } finally {
            PackStore.deleteTree(files);
        }
    }

    /** Installs a pack as 1.1.0 downloaded it: the bundle's date, no own-country counts. */
    private static void broken(PackStore store, String id) throws Exception {
        if (real != null) {
            File copy = store.tempZip(id);
            Files.copy(new File(real, id + ".zip").toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
            store.installZip(copy, id, 0);
            return;
        }
        File dir = store.packDir(id);
        dir.mkdirs();
        String[][] files = {{"limits.bin", PackStore.FILE_LIMITS}, {"sg_cameras.bin", PackStore.FILE_CAMERAS}, {"mapbg.bin", PackStore.FILE_MAPBG}};
        for (String[] f : files) {
            Files.copy(probeDir.resolve("res/raw/" + f[0]), new File(dir, f[1]).toPath());
        }
        String bounds = id.equals("sg") ? "[1.15,103.58,1.48,104.1]" : id.equals("my-peninsular") ? "[1.25,99.6,6.75,104.55]" : "[-39.2,140.9,-33.9,150.0]";
        write(store, id, "{\"id\":\"" + id + "\",\"name\":\"" + id + "\",\"dataDate\":" + bundleDate() + ",\"coreBounds\":" + bounds
                + ",\"bounds\":" + bounds + "}");
    }

    private static void write(PackStore store, String id, String json) throws Exception {
        Files.write(new File(store.packDir(id), PackStore.FILE_PACK_JSON).toPath(), json.getBytes(StandardCharsets.UTF_8));
    }

    /** The installed pack's pack.json with another date, and with own-country counts when {@code counted}. */
    private static void rewrite(PackStore store, String id, int date, boolean counted) throws Exception {
        String json = new String(Files.readAllBytes(new File(store.packDir(id), PackStore.FILE_PACK_JSON).toPath()), StandardCharsets.UTF_8).trim();
        json = json.replaceFirst("\"dataDate\"\\s*:\\s*[0-9]+", "\"dataDate\":" + date).replaceAll(",\\s*\"home(Road|Camera)Count\"\\s*:\\s*[0-9]+", "");
        if (counted) {
            json = json.substring(0, json.length() - 1) + ",\"homeRoadCount\":1000,\"homeCameraCount\":10}";
        }
        write(store, id, json);
        eq(date, store.readInstalled(id).dataDate);
    }

    private static String start(PackStore store, double[] at, String storedId, boolean bundledOff) throws Exception {
        return store.choose(at == null ? Double.NaN : at[0], at == null ? Double.NaN : at[1], storedId, bundledOff, BUNDLED, parts());
    }

    private static void upgrade() throws Exception {
        withStore(store -> {
            broken(store, "sg");
            broken(store, "my-peninsular");
            eq(PackMeta.BUNDLED_ID, start(store, SINGAPORE, "sg", false));
            eq(PackMeta.BUNDLED_ID, start(store, KUALA_LUMPUR, "my-peninsular", false));
            eq(PackMeta.BUNDLED_ID, start(store, null, "sg", false));
            eq(PackMeta.BUNDLED_ID, start(store, SINGAPORE, null, false));
            check(store.readInstalled("sg") != null && store.readInstalled("my-peninsular") != null, "nothing is deleted");
        });
    }

    private static void stored() throws Exception {
        withStore(store -> {
            broken(store, "sg");
            // Another download sorts first: the stand-in is still the bundled map
            broken(store, "au-vic");
            eq(PackMeta.BUNDLED_ID, start(store, null, "sg", false));
            eq(PackMeta.BUNDLED_ID, store.standIn("sg", false, parts()));
        });
    }

    private static void olderAndUncounted() throws Exception {
        withStore(store -> {
            broken(store, "sg");
            rewrite(store, "sg", bundleDate() - 1, true);
            eq(PackMeta.BUNDLED_ID, start(store, SINGAPORE, "sg", false));
            rewrite(store, "sg", bundleDate() + 10, false);
            eq(PackMeta.BUNDLED_ID, start(store, SINGAPORE, "sg", false));
            eq(1, store.choosable(false, BUNDLED, parts()).size());
        });
    }

    private static void goodPack() throws Exception {
        withStore(store -> {
            broken(store, "sg");
            for (int date : new int[] {bundleDate(), bundleDate() + 10}) {
                rewrite(store, "sg", date, true);
                eq("sg", start(store, SINGAPORE, "sg", false));
                eq("sg", start(store, SINGAPORE, PackMeta.BUNDLED_ID, false));
                eq("sg", start(store, null, "sg", false));
                eq(2, store.choosable(false, BUNDLED, parts()).size());
            }
        });
    }

    private static void disabled() throws Exception {
        withStore(store -> {
            broken(store, "sg");
            eq("sg", start(store, SINGAPORE, "sg", true));
            eq("sg", start(store, null, "sg", true));
            eq("sg", store.standIn("sg", true, parts()));
            List<PackMeta.Part> none = new ArrayList<>();
            eq("sg", store.standIn("sg", false, none));
            eq(2, store.choosable(false, BUNDLED, none).size());
        });
    }

    private static void otherRegions() throws Exception {
        withStore(store -> {
            broken(store, "au-vic");
            eq("au-vic", store.standIn("au-vic", false, parts()));
            eq("au-vic", start(store, null, "au-vic", false));
            eq(2, store.choosable(false, BUNDLED, parts()).size());
        });
    }

    private static PackMeta remote(int date, boolean counted) {
        return PackMeta.parsePackJson("{\"id\":\"sg\",\"name\":\"Singapore\",\"dataDate\":" + date + ",\"sha256\":\"ab\""
                + (counted ? ",\"homeRoadCount\":1000,\"homeCameraCount\":10" : "") + "}");
    }

    private static void updateOffered() throws Exception {
        withStore(store -> {
            broken(store, "sg");
            PackMeta installed = store.readInstalled("sg");
            check(MapsPage.hasUpdate(installed, remote(installed.dataDate, true)), "same date, the published one has the counts");
            check(MapsPage.hasUpdate(installed, remote(installed.dataDate - 5, true)), "whatever the dates");
            check(!MapsPage.hasUpdate(installed, remote(installed.dataDate, false)), "the same broken pack is no update");
            rewrite(store, "sg", installed.dataDate, true);
            check(!MapsPage.hasUpdate(store.readInstalled("sg"), remote(installed.dataDate, true)), "a counted pack of the same date is current");
        });
    }

    private static final String NOT_USED = "Not used: the map in the app is newer or corrected. Update or remove this one.";

    private static void words() throws Exception {
        eq(NOT_USED, PackMeta.NOT_USED);
        withStore(store -> {
            broken(store, "sg");
            PackMeta.Part sg = parts().get(0);
            eq(PackMeta.USED_INSTEAD, sg.compare(store.readInstalled("sg"), null));
            rewrite(store, "sg", bundleDate() - 1, true);
            eq(PackMeta.USED_INSTEAD, sg.compare(store.readInstalled("sg"), null));
            rewrite(store, "sg", bundleDate(), true);
            check(sg.compare(store.readInstalled("sg"), null).startsWith("Downloaded map installed ("), "a good one");
        });
        check(new String(Files.readAllBytes(probeDir.resolve("res/raw/changelog.txt")), StandardCharsets.UTF_8).contains("set aside by itself"), "changelog");
    }

    private static void wiring() throws Exception {
        SourcePins pins = new SourcePins(probeDir);
        pins.times("MapCache", "String chosen = store.choose(lat, lon, storedId, prefs.mapBundledOff(), bundledMeta(context), bundledParts(context));", 1);
        pins.times("MapCache", "String target = store.choose(lat, lon, current, prefs.mapBundledOff(), bundledMeta(context), bundledParts(context));", 1);
        pins.times("MapCache", "packId = store.standIn(packId, prefs.mapBundledOff(), bundledParts(context));", 1);
        pins.times("MapCache", "return PackStore.open(context.getFilesDir()).choosable(new AppPrefs(context).mapBundledOff(), bundledMeta(context), bundledParts(context));", 1);
        pins.times("MapCache", "List<PackMeta> installed = choosable(context);", 1);
        pins.times("MapCache", "store.installed(", 0);
        pins.times("DriveService", "java.util.List<PackMeta> installed = MapCache.choosable(this);", 1);
        pins.times("DriveService", ".installed(", 0);
        pins.times("CorrectionsActivity", "installedPacks = MapCache.choosable(this);", 4);
        pins.times("CorrectionsActivity", ".installed(", 0);
        pins.times("MapsPage", "boolean superseded = PackMeta.superseded(p, parts, prefs.mapBundledOff());", 1);
        pins.times("MapsLayout", "if (!active && !superseded) {", 1);
        pins.times("MapsPage", "if (superseded) { c.addView(Ui.text(context, PackMeta.NOT_USED, false, false)); }", 1);
        // The edit check still counts it as a map on the device
        pins.times("EditHealth", "List<String> ids = store.folders();", 1);
    }
}
