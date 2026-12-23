package com.zkerhub.link.app;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Pure-JVM unit tests for offline multi-region map packs (sparse MapGeometry, MiniJson, PackMeta,
 * RegionSelector, PackStore) and the in-app GitHub APK updater (GitHubClient, AppUpdater, ApkFileProvider).
 */
public final class OfflineMapsAndUpdaterTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private OfflineMapsAndUpdaterTests() {
    }

    public static void runAll(Path dir) throws Exception {
        probeDir = dir;
        passed = 0;
        failures.clear();
        run("sparse MapGeometry handles 2500 km WA span without dense grid blowup", OfflineMapsAndUpdaterTests::sparseGeometryWaSpan);
        run("MiniJson parses objects, arrays, escapes, numbers, booleans, nulls", OfflineMapsAndUpdaterTests::miniJson);
        run("PackMeta parses manifest.json & pack.json and validates ids and formats", OfflineMapsAndUpdaterTests::packMeta);
        run("RegionSelector handles no-GPS, nested SG/MY, downloaded override, and 2.5 km hysteresis", OfflineMapsAndUpdaterTests::regionSelector);
        run("PackStore installs valid zip, rejects zip-slip/unknown/corrupt, rolls back cleanly", OfflineMapsAndUpdaterTests::packStore);
        run("GitHubClient validates strict HTTPS GitHub hosts and verifies SHA-256 + size", OfflineMapsAndUpdaterTests::githubClient);
        run("AppUpdater parses GitHub releases, aggregates notes, compares semver, and ApkFileProvider gates paths", OfflineMapsAndUpdaterTests::appUpdaterAndProvider);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size())
                    + " offline-maps/updater cases failed: " + failures);
        }
    }

    private interface Case {
        void run() throws Exception;
    }

    private static void run(String name, Case c) {
        try {
            c.run();
            passed++;
            System.out.println("ok   offline-maps: " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL offline-maps: " + name + ": " + t);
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

    private static void putU16(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xff);
        b[off + 1] = (byte) ((v >>> 8) & 0xff);
    }

    private static void putI32(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xff);
        b[off + 1] = (byte) ((v >>> 8) & 0xff);
        b[off + 2] = (byte) ((v >>> 16) & 0xff);
        b[off + 3] = (byte) ((v >>> 24) & 0xff);
    }

    private static void putVarint(ByteArrayOutputStream out, long v) {
        while ((v & ~0x7fL) != 0) {
            out.write((int) ((v & 0x7f) | 0x80));
            v >>>= 7;
        }
        out.write((int) (v & 0x7f));
    }

    private static long zigzag(int v) {
        return ((long) v << 1) ^ ((long) (v >> 31));
    }

    /** Builds a valid SGLM v4 limits binary with the given stretches. */
    private static byte[] buildSglmV4(double[][] coords, int[] limits, String[] names) {
        int n = limits.length;
        int totalNodes = 0;
        int minLat = Integer.MAX_VALUE;
        int maxLat = Integer.MIN_VALUE;
        int minLon = Integer.MAX_VALUE;
        int maxLon = Integer.MIN_VALUE;
        for (double[] c : coords) {
            totalNodes += c.length / 2;
            for (int i = 0; i < c.length; i += 2) {
                int la = (int) Math.round(c[i] * 1e6);
                int lo = (int) Math.round(c[i + 1] * 1e6);
                minLat = Math.min(minLat, la);
                maxLat = Math.max(maxLat, la);
                minLon = Math.min(minLon, lo);
                maxLon = Math.max(maxLon, lo);
            }
        }
        int cell = 10000;
        int cols = Math.max(1, (maxLon - minLon) / cell + 2);
        int rows = Math.max(1, (maxLat - minLat) / cell + 2);

        ByteArrayOutputStream body = new ByteArrayOutputStream();
        long prevId = 0;
        int curLat = minLat;
        int curLon = minLon;
        for (int r = 0; r < n; r++) {
            long wayId = 1000L + r;
            putVarint(body, wayId - prevId);
            prevId = wayId;
            body.write(limits[r] & 0xff);
            body.write(0); // flags: two-way, non-MY
            double[] c = coords[r];
            int pts = c.length / 2;
            putVarint(body, pts);
            for (int p = 0; p < pts; p++) {
                int la = (int) Math.round(c[p * 2] * 1e6);
                int lo = (int) Math.round(c[p * 2 + 1] * 1e6);
                putVarint(body, zigzag(la - curLat));
                putVarint(body, zigzag(lo - curLon));
                curLat = la;
                curLon = lo;
            }
        }
        // Grid: 0 cells (MapGeometry reads records directly)
        putVarint(body, 0);
        // Names table
        putVarint(body, names.length);
        for (String name : names) {
            byte[] nb = name.getBytes(StandardCharsets.UTF_8);
            putVarint(body, nb.length);
            body.write(nb, 0, nb.length);
        }
        for (int r = 0; r < n; r++) {
            putVarint(body, r + 1);
        }
        // Stretch IDs (zigzag delta per record: 0, 1, 2, ...)
        int prevStretch = 0;
        for (int r = 0; r < n; r++) {
            putVarint(body, zigzag(r - prevStretch));
            prevStretch = r;
        }
        byte[] payload = body.toByteArray();
        byte[] full = new byte[48 + payload.length];
        full[0] = 'S';
        full[1] = 'G';
        full[2] = 'L';
        full[3] = 'M';
        putU16(full, 4, 4); // version 4
        putU16(full, 6, 1); // FLAG_NAMES
        putI32(full, 8, 20261221);
        putI32(full, 12, n);
        putI32(full, 16, n);
        putI32(full, 20, totalNodes);
        putI32(full, 24, minLat);
        putI32(full, 28, minLon);
        putI32(full, 32, cell);
        putI32(full, 36, cols);
        putI32(full, 40, rows);
        System.arraycopy(payload, 0, full, 48, payload.length);
        CRC32 crc = new CRC32();
        crc.update(full, 0, 44);
        crc.update(full, 48, payload.length);
        putI32(full, 44, (int) crc.getValue());
        return full;
    }

    /* ------------------------------------------------------------------ 1. Sparse MapGeometry */

    static void sparseGeometryWaSpan() throws Exception {
        // Two roads separated by ~2,200 km (Perth to Kununurra in WA) — old dense grid would allocate ~60 MB!
        double[][] coords = {
            {-31.9505, 115.8605, -31.9520, 115.8650},
            {-15.7736, 128.7386, -15.7750, 128.7420}
        };
        int[] limits = {60, 110};
        String[] names = {"St Georges Terrace", "Victoria Highway"};
        byte[] bin = buildSglmV4(coords, limits, names);
        OsmLimits map = OsmLimits.load(new ByteArrayInputStream(bin));
        MapGeometry geom = MapGeometry.build(map);
        MapGeometry.Sink counter = new MapGeometry.Sink() {
            @Override
            public void lines(int bucket, float[] segments, int count) {
            }
        };
        double px = geom.xOf(115.8620);
        double py = geom.yOf(-31.9510);
        int perthSegs = geom.draw(0, px - 5000, py - 5000, px + 5000, py + 5000, counter);
        check(perthSegs >= 1, "Perth road drawn: " + perthSegs);

        double kx = geom.xOf(128.7400);
        double ky = geom.yOf(-15.7740);
        int kunSegs = geom.draw(0, kx - 5000, ky - 5000, kx + 5000, ky + 5000, counter);
        check(kunSegs >= 1, "Kununurra road drawn: " + kunSegs);

        double mx = geom.xOf(122.0);
        double my = geom.yOf(-24.0);
        eq(0, geom.draw(0, mx - 5000, my - 5000, mx + 5000, my + 5000, counter));
    }

    /* ------------------------------------------------------------------ 2. MiniJson */

    static void miniJson() {
        String sample = "{\"a\": 42, \"b\": -3.5, \"c\": true, \"d\": false, \"e\": null, "
                + "\"s\": \"hi\\n\\t\\\"\\\\\\u0041\", \"arr\": [1, {\"k\": \"v\"}]}";
        Map<String, Object> obj = MiniJson.obj(MiniJson.parse(sample));
        eq(42L, MiniJson.numLong(obj, "a", 0));
        eq(-3.5, MiniJson.numDouble(obj, "b", 0));
        eq(true, MiniJson.bool(obj, "c", false));
        eq(false, MiniJson.bool(obj, "d", true));
        eq("def", MiniJson.str(obj, "e", "def"));
        eq("hi\n\t\"\\A", MiniJson.str(obj, "s", ""));
        List<Object> arr = MiniJson.arr(obj.get("arr"));
        eq(2, arr.size());
        eq("v", MiniJson.str(MiniJson.obj(arr.get(1)), "k", ""));
        boolean threw = false;
        try {
            MiniJson.parse("{bad");
        } catch (IllegalArgumentException expected) {
            threw = true;
        }
        check(threw, "malformed JSON throws IllegalArgumentException");
    }

    /* ------------------------------------------------------------------ 3. PackMeta */

    static void packMeta() {
        String manifestJson = "{"
                + "\"schemaVersion\": 1,"
                + "\"generatedAt\": \"2026-12-21T00:00:00Z\","
                + "\"packs\": ["
                + "  {\"id\":\"au-vic\",\"name\":\"Victoria\",\"country\":\"AU\",\"dataDate\":20261221,"
                + "   \"coreBounds\":[-39.2,140.9,-33.9,150.0],\"bounds\":[-39.2,140.9,-33.9,150.0],"
                + "   \"downloadBytes\":18500000,\"installedBytes\":35000000,"
                + "   \"sha256\":\"0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef\","
                + "   \"limitsFormat\":4,\"camerasFormat\":2,\"bgFormat\":1,"
                + "   \"url\":\"https://github.com/tcmean/zker-hub-link-maps/releases/download/maps-v1/au-vic.zip\"},"
                + "  {\"id\":\"../evil\",\"name\":\"Bad\",\"country\":\"XX\",\"dataDate\":20261221,\"bounds\":[0,0,1,1],\"limitsFormat\":4,\"camerasFormat\":2,\"bgFormat\":1},"
                + "  {\"id\":\"future\",\"name\":\"Future\",\"country\":\"AU\",\"dataDate\":20270101,\"bounds\":[0,0,1,1],\"limitsFormat\":99,\"camerasFormat\":2,\"bgFormat\":1}"
                + "]}";
        PackMeta.Manifest m = PackMeta.parseManifest(manifestJson);
        check(m != null, "manifest parsed");
        eq(2, m.packs.size()); // "../evil" rejected
        PackMeta vic = m.packs.get(0);
        eq("au-vic", vic.id);
        check(vic.formatSupported(), "v4/v2/v1 supported");
        check(vic.inBounds(-37.8136, 144.9631), "Melbourne inside VIC");
        check(!vic.inBounds(1.3521, 103.8198), "Singapore outside VIC");
        PackMeta future = m.packs.get(1);
        check(!future.formatSupported(), "v99 unsupported");
    }

    /* ------------------------------------------------------------------ 4. RegionSelector */

    static void regionSelector() {
        PackMeta bundled = PackMeta.bundled(20261201, 50000, 1000);
        PackMeta sg = new PackMeta("sg", "Singapore", "SG", 20261221, 4, 2, 1, 20000, 500, 0, 0, null, null,
                new double[] {1.15, 103.58, 1.50, 104.12}, new double[] {1.15, 103.58, 1.50, 104.12},
                null, null, null, null, null, false);
        PackMeta my = new PackMeta("my-peninsular", "Peninsular Malaysia", "MY", 20261221, 4, 2, 1, 80000, 500, 0, 0, null, null,
                new double[] {1.20, 99.60, 6.75, 104.50}, new double[] {1.20, 99.60, 6.75, 104.50},
                null, null, null, null, null, false);
        PackMeta vic = new PackMeta("au-vic", "Victoria", "AU", 20261221, 4, 2, 1, 90000, 500, 0, 0, null, null,
                new double[] {-39.20, 140.90, -33.90, 150.00}, new double[] {-39.20, 140.90, -33.90, 150.00},
                null, null, null, null, null, false);
        PackMeta nsw = new PackMeta("au-nsw", "New South Wales", "AU", 20261221, 4, 2, 1, 100000, 500, 0, 0, null, null,
                new double[] {-37.60, 140.90, -28.10, 153.70}, new double[] {-37.60, 140.90, -28.10, 153.70},
                null, null, null, null, null, false);

        List<PackMeta> all = Arrays.asList(sg, my, vic, nsw, bundled);

        // No GPS -> keeps active if installed, else first
        eq("au-vic", RegionSelector.pick(Double.NaN, Double.NaN, "au-vic", all));
        eq("sg", RegionSelector.pick(Double.NaN, Double.NaN, "missing", all));

        // Singapore (1.35, 103.82) is inside sg, my, and bundled -> downloaded sg wins (smaller area + non-bundled)
        eq("sg", RegionSelector.pick(1.3521, 103.8198, null, all));

        // Border hysteresis: active = vic, car is at -37.59 (only 1 km inside NSW overlap, still deep inside VIC) -> stays vic
        eq("au-vic", RegionSelector.pick(-37.59, 149.0, "au-vic", all));

        // Car crosses past VIC north edge (-33.90) by 5 km to -33.85 (clearly inside NSW, outside VIC) -> switches to au-nsw
        eq("au-nsw", RegionSelector.pick(-33.85, 149.0, "au-vic", all));
    }

    /* ------------------------------------------------------------------ 5. PackStore */

    static void packStore() throws Exception {
        Path tmp = Files.createTempDirectory("zhl-packstore-test");
        try {
            PackStore store = PackStore.open(tmp.toFile());
            byte[] limits = buildSglmV4(
                    new double[][] {{-37.81, 144.96, -37.82, 144.97}},
                    new int[] {60},
                    new String[] {"Flinders Street"});
            byte[] cams = Files.readAllBytes(probeDir.resolve("res/raw/sg_cameras.bin"));
            byte[] bg = new byte[] {'S', 'G', 'B', 'G', 1, 0, 0};
            String packJson = "{\"id\":\"au-vic\",\"name\":\"Victoria\",\"country\":\"AU\",\"dataDate\":20261221,"
                    + "\"coreBounds\":[-39.2,140.9,-33.9,150.0],\"bounds\":[-39.2,140.9,-33.9,150.0],"
                    + "\"limitsFormat\":4,\"camerasFormat\":2,\"bgFormat\":1}";

            // Valid 4-file zip install
            File validZip = tmp.resolve("au-vic.zip").toFile();
            writeZip(validZip, new String[] {"pack.json", "limits.bin", "cameras.bin", "mapbg.bin"},
                    new byte[][] {packJson.getBytes(StandardCharsets.UTF_8), limits, cams, bg});
            PackMeta installed = store.installZip(validZip, "au-vic", 0);
            eq("au-vic", installed.id);
            eq(20261221, installed.dataDate);
            check(new File(store.packDir("au-vic"), PackStore.FILE_LIMITS).isFile(), "limits.bin installed");

            // Zip-slip rejection
            File slipZip = tmp.resolve("slip.zip").toFile();
            writeZip(slipZip, new String[] {"../escape.txt"}, new byte[][] {"nope".getBytes(StandardCharsets.UTF_8)});
            boolean slipRejected = false;
            try {
                store.installZip(slipZip, "au-nsw", 0);
            } catch (IOException expected) {
                slipRejected = true;
            }
            check(slipRejected, "zip-slip must fail");
            check(!tmp.resolve("escape.txt").toFile().exists(), "zip-slip did not write outside");

            // Unknown entry rejection
            File extraZip = tmp.resolve("extra.zip").toFile();
            writeZip(extraZip, new String[] {"pack.json", "limits.bin", "cameras.bin", "mapbg.bin", "evil.sh"},
                    new byte[][] {packJson.getBytes(StandardCharsets.UTF_8), limits, cams, bg, "echo".getBytes(StandardCharsets.UTF_8)});
            boolean extraRejected = false;
            try {
                store.installZip(extraZip, "au-nsw", 0);
            } catch (IOException expected) {
                extraRejected = true;
            }
            check(extraRejected, "unknown zip entry must fail");

            // Corrupt limits.bin update must roll back and preserve existing au-vic
            File corruptZip = tmp.resolve("corrupt.zip").toFile();
            String v2Json = packJson.replace("20261221", "20261222");
            writeZip(corruptZip, new String[] {"pack.json", "limits.bin", "cameras.bin", "mapbg.bin"},
                    new byte[][] {v2Json.getBytes(StandardCharsets.UTF_8), "CORRUPT".getBytes(StandardCharsets.UTF_8), cams, bg});
            boolean corruptRejected = false;
            try {
                store.installZip(corruptZip, "au-vic", 0);
            } catch (IOException expected) {
                corruptRejected = true;
            }
            check(corruptRejected, "corrupt limits.bin must fail");
            PackMeta afterRollback = store.readInstalled("au-vic");
            check(afterRollback != null && afterRollback.dataDate == 20261221, "existing pack preserved after rollback");

            // Manifest cache round-trip
            String mJson = "{\"schemaVersion\":1,\"generatedAt\":\"2026-12-21\",\"packs\":[]}";
            store.saveManifestCache(mJson);
            PackMeta.Manifest cached = store.readManifestCache();
            check(cached != null && "2026-12-21".equals(cached.generatedAt), "manifest cache round-trip");

            // Remove pack
            check(store.remove("au-vic"), "remove returns true");
            check(store.readInstalled("au-vic") == null, "pack removed");
        } finally {
            PackStore.deleteTree(tmp.toFile());
        }
    }

    private static void writeZip(File out, String[] names, byte[][] contents) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(out))) {
            for (int i = 0; i < names.length; i++) {
                zos.putNextEntry(new ZipEntry(names[i]));
                zos.write(contents[i]);
                zos.closeEntry();
            }
        }
    }

    /* ------------------------------------------------------------------ 6. GitHubClient */

    static void githubClient() throws Exception {
        GitHubClient.validateUrl("https://github.com/tcmean/zker-hub-link-maps/releases/download/maps-v1/manifest.json");
        GitHubClient.validateUrl("https://api.github.com/repos/tcmean/zker-hub-link/releases");
        GitHubClient.validateUrl("https://objects.githubusercontent.com/foo/bar");
        GitHubClient.validateUrl("https://release-assets.githubusercontent.com/foo/bar");

        for (String bad : new String[] {
            "http://github.com/tcmean/zker-hub-link",
            "https://evil.example.com/manifest.json",
            "https://github.com.evil.com/manifest.json",
            "https://user:pass@github.com/tcmean/zker-hub-link",
            "file:///etc/passwd",
            ""
        }) {
            boolean rejected = false;
            try {
                GitHubClient.validateUrl(bad);
            } catch (IOException expected) {
                rejected = true;
            }
            check(rejected, "must reject URL: " + bad);
        }

        byte[] data = "zker-hub-link-verify".getBytes(StandardCharsets.UTF_8);
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
        String hex = GitHubClient.toHex(digest);
        GitHubClient.verifyDigest(hex, digest, data.length, data.length);

        boolean wrongSize = false;
        try {
            GitHubClient.verifyDigest(hex, digest, data.length + 1, data.length);
        } catch (IOException expected) {
            wrongSize = true;
        }
        check(wrongSize, "wrong size rejected");

        boolean wrongHash = false;
        try {
            GitHubClient.verifyDigest("0000000000000000000000000000000000000000000000000000000000000000", digest, data.length, data.length);
        } catch (IOException expected) {
            wrongHash = true;
        }
        check(wrongHash, "wrong sha256 rejected");
    }

    /* ------------------------------------------------------------------ 7. AppUpdater & ApkFileProvider */

    static void appUpdaterAndProvider() throws Exception {
        eq(0, AppUpdater.compareVersions("1.0.0", "v1.0.0"));
        check(AppUpdater.compareVersions("1.1.0", "1.0.0") > 0, "1.1.0 > 1.0.0");
        check(AppUpdater.compareVersions("1.0.10", "1.0.2") > 0, "1.0.10 > 1.0.2");
        check(AppUpdater.compareVersions("0.21.9", "1.0.0") < 0, "0.21.9 < 1.0.0");

        String releasesJson = "["
                + "{\"tag_name\":\"v1.3.0-rc1\",\"draft\":false,\"prerelease\":true,\"body\":\"RC\",\"assets\":[]},"
                + "{\"tag_name\":\"v1.2.0\",\"draft\":false,\"prerelease\":false,\"body\":\"Added AU maps\",\"assets\":["
                + "  {\"name\":\"zker-hub-link-1.2.0-debug.apk\",\"size\":5000000,\"browser_download_url\":\"https://github.com/tcmean/zker-hub-link/releases/download/v1.2.0/zker-hub-link-1.2.0-debug.apk\"},"
                + "  {\"name\":\"zker-hub-link-1.2.0.apk\",\"size\":4800000,\"digest\":\"sha256:abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789\",\"browser_download_url\":\"https://github.com/tcmean/zker-hub-link/releases/download/v1.2.0/zker-hub-link-1.2.0.apk\"}"
                + "]},"
                + "{\"tag_name\":\"v1.1.0\",\"draft\":false,\"prerelease\":false,\"body\":\"Added updater\",\"assets\":["
                + "  {\"name\":\"zker-hub-link-1.1.0.apk\",\"size\":4700000,\"browser_download_url\":\"https://github.com/tcmean/zker-hub-link/releases/download/v1.1.0/zker-hub-link-1.1.0.apk\"}"
                + "]},"
                + "{\"tag_name\":\"v1.0.0\",\"draft\":false,\"prerelease\":false,\"body\":\"Initial\",\"assets\":[]}"
                + "]";
        AppUpdater.Release r = AppUpdater.parseLatest(releasesJson, "1.0.0");
        check(r != null, "found latest release");
        eq("1.2.0", r.versionName);
        eq("zker-hub-link-1.2.0.apk", r.apkName);
        eq(4800000L, r.apkBytes);
        eq("abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789", r.sha256);
        check(r.notes.contains("Added AU maps") && r.notes.contains("Added updater") && !r.notes.contains("Initial"),
                "aggregates notes strictly newer than current: " + r.notes);

        // ApkFileProvider path gate
        check(ApkFileProvider.validPath("/update.apk"), "/update.apk allowed");
        check(!ApkFileProvider.validPath("/other.apk"), "/other.apk rejected");
        check(!ApkFileProvider.validPath("/../update.apk"), "traversal rejected");
        check(!ApkFileProvider.validPath(null), "null rejected");
    }
}
