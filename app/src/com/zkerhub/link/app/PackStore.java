package com.zkerhub.link.app;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Manages downloaded offline regional map packs under {@code <filesDir>/maps/<regionId>/}, plus the cached
 * {@code manifest.json}. Pure Java (takes a {@link File} root) so zip-slip, zip-bomb, atomic swap, and rollback
 * are tested on plain JVM.
 */
final class PackStore {
    static final String MANIFEST_URL = GitHubClient.MANIFEST_URL;
    static final String FILE_PACK_JSON = "pack.json";
    static final String FILE_LIMITS = "limits.bin";
    static final String FILE_CAMERAS = "cameras.bin";
    static final String FILE_MAPBG = "mapbg.bin";
    private static final String MANIFEST_CACHE = "manifest_cache.json";
    private static final String TMP_DIR = ".tmp";
    private static final Set<String> ALLOWED_ENTRIES = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList(FILE_PACK_JSON, FILE_LIMITS, FILE_CAMERAS, FILE_MAPBG)));
    /** Generous future-proof safety caps: 100 MB compressed zip, 250 MB uncompressed pack. */
    static final long MAX_ZIP_BYTES = 100L * 1024 * 1024;
    static final long MAX_UNZIP_BYTES = 250L * 1024 * 1024;
    private static final long FREE_SPACE_MARGIN = 50L * 1024 * 1024;

    private final File root;

    PackStore(File root) {
        this.root = root;
    }

    static PackStore open(File filesDir) {
        return new PackStore(new File(filesDir, "maps"));
    }

    File root() {
        return root;
    }

    File packDir(String id) {
        if (!PackMeta.validId(id)) {
            throw new IllegalArgumentException("Invalid pack id: " + id);
        }
        return new File(root, id);
    }

    File tempZip(String id) {
        if (!PackMeta.validId(id)) {
            throw new IllegalArgumentException("Invalid pack id: " + id);
        }
        File tmp = new File(root, TMP_DIR);
        tmp.mkdirs();
        return new File(tmp, id + ".zip.part");
    }

    /** Checks that enough free space exists for downloading and extracting {@code installedBytes}. */
    boolean hasSpaceFor(long installedBytes) {
        root.mkdirs();
        long need = Math.max(installedBytes, 1024L * 1024) * 5 / 2 + FREE_SPACE_MARGIN;
        return root.getUsableSpace() >= need;
    }

    /** Lists all valid downloaded packs on disk, sorted by country then name. */
    List<PackMeta> downloaded() {
        List<PackMeta> out = new ArrayList<>();
        File[] dirs = root.listFiles();
        if (dirs == null) {
            return out;
        }
        for (File d : dirs) {
            if (!d.isDirectory() || d.getName().startsWith(".") || !PackMeta.validId(d.getName())) {
                continue;
            }
            PackMeta meta = readInstalled(d);
            if (meta != null && meta.id.equals(d.getName())) {
                out.add(meta);
            }
        }
        Collections.sort(out, new Comparator<PackMeta>() {
            @Override
            public int compare(PackMeta a, PackMeta b) {
                int c = a.country.compareToIgnoreCase(b.country);
                return c != 0 ? c : a.name.compareToIgnoreCase(b.name);
            }
        });
        return out;
    }

    /**
     * The ids of every pack folder on disk, whole or not, by name. A damaged or incomplete one is a map that cannot be read, never
     * an absent one (release-1-1-1 R36). The temp folder of an unfinished download or install has a dot and is not one.
     */
    List<String> folders() {
        List<String> out = new ArrayList<>();
        File[] dirs = root.listFiles();
        if (dirs == null) {
            return out;
        }
        for (File d : dirs) {
            if (d.isDirectory() && PackMeta.validId(d.getName())) {
                out.add(d.getName());
            }
        }
        Collections.sort(out);
        return out;
    }

    /**
     * Whether another map may be loaded for the edit check (R37): the free heap, the limit less what is in use, is at least 6 times
     * its limits file, so the check never puts the drive short of memory. The two counts are ART's; unreadable ones mean no.
     */
    static boolean roomFor(int maxMb, String bytesAllocated, String bytesFreed, long limitsBytes) {
        try {
            long used = Long.parseLong(bytesAllocated) - Long.parseLong(bytesFreed);
            return maxMb * 1024L * 1024 - used >= 6 * limitsBytes;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** Lists all active installed packs: downloaded packs plus bundled SG+MY unless disabled. */
    List<PackMeta> installed(boolean bundledDisabled, PackMeta bundledMeta) {
        List<PackMeta> out = downloaded();
        if (!bundledDisabled && bundledMeta != null) {
            out.add(bundledMeta);
        }
        return out;
    }

    PackMeta readInstalled(String id) {
        if (!PackMeta.validId(id)) {
            return null;
        }
        return readInstalled(new File(root, id));
    }

    private PackMeta readInstalled(File dir) {
        File metaFile = new File(dir, FILE_PACK_JSON);
        File limFile = new File(dir, FILE_LIMITS);
        File camFile = new File(dir, FILE_CAMERAS);
        File bgFile = new File(dir, FILE_MAPBG);
        if (!metaFile.isFile() || !limFile.isFile() || !camFile.isFile() || !bgFile.isFile()) {
            return null;
        }
        try {
            String json = new String(Files.readAllBytes(metaFile.toPath()), StandardCharsets.UTF_8);
            PackMeta m = PackMeta.parsePackJson(json);
            if (m == null) {
                return null;
            }
            long actualBytes = metaFile.length() + limFile.length() + camFile.length() + bgFile.length();
            PackMeta out = new PackMeta(m.id, m.name, m.country, m.dataDate, m.limitsFormat, m.camerasFormat, m.bgFormat,
                    m.roadCount, m.cameraCount, m.downloadBytes, actualBytes, m.sha256, m.url,
                    m.coreBounds, m.bounds, m.coarseBox, m.fineBox, m.credits, m.landmarkNames, m.landmarkAt, false);
            out.homeRoadCount = m.homeRoadCount;
            out.homeCameraCount = m.homeCameraCount;
            return out;
        } catch (IOException e) {
            return null;
        }
    }

    /** The installed packs that may be chosen: a superseded download is left out (R46). */
    List<PackMeta> choosable(boolean bundledDisabled, PackMeta bundledMeta, List<PackMeta.Part> parts) {
        List<PackMeta> out = new ArrayList<>();
        for (PackMeta p : installed(bundledDisabled, bundledMeta)) {
            if (!PackMeta.superseded(p, parts, bundledDisabled)) {
                out.add(p);
            }
        }
        return out;
    }

    /** {@code id}, or the bundled map's when {@code id} is a superseded download: the stored choice moves to the map that holds its country. */
    String standIn(String id, boolean bundledDisabled, List<PackMeta.Part> parts) {
        return id != null && PackMeta.superseded(readInstalled(id), parts, bundledDisabled) ? PackMeta.BUNDLED_ID : id;
    }

    /** {@link RegionSelector#pick} over what may be chosen. */
    String choose(double lat, double lon, String storedId, boolean bundledDisabled, PackMeta bundledMeta, List<PackMeta.Part> parts) {
        return RegionSelector.pick(lat, lon, standIn(storedId, bundledDisabled, parts), choosable(bundledDisabled, bundledMeta, parts));
    }

    /** Total bytes used by downloaded packs on disk. */
    long totalDiskBytes() {
        long sum = 0;
        for (PackMeta p : downloaded()) {
            sum += p.installedBytes;
        }
        return sum;
    }

    /**
     * Safely unzips, validates (zip-slip, zip-bomb, format version, limits/cameras CRC32), and atomically installs
     * {@code zipFile} into {@code maps/<expectedId>/}. Rolls back cleanly on any error.
     */
    PackMeta installZip(File zipFile, String expectedId, long expectedInstalledBytes) throws IOException {
        if (!PackMeta.validId(expectedId)) {
            throw new IOException("Invalid pack id");
        }
        if (zipFile == null || !zipFile.isFile()) {
            throw new IOException("Pack zip is missing");
        }
        File tmp = new File(root, TMP_DIR);
        tmp.mkdirs();
        File stage = new File(tmp, expectedId + ".stage");
        deleteTree(stage);
        if (!stage.mkdirs()) {
            throw new IOException("Cannot create staging directory");
        }
        try {
            long maxUnzip = expectedInstalledBytes > 0
                    ? Math.min(MAX_UNZIP_BYTES, expectedInstalledBytes * 6 / 5 + 2L * 1024 * 1024)
                    : MAX_UNZIP_BYTES;
            extractSafe(zipFile, stage, maxUnzip);

            PackMeta meta = readInstalled(stage);
            if (meta == null) {
                throw new IOException("Pack is missing required files or has unreadable pack.json");
            }
            if (!expectedId.equals(meta.id)) {
                throw new IOException("Pack id mismatch: expected " + expectedId + " but got " + meta.id);
            }
            if (!meta.formatSupported()) {
                throw new IOException("Pack requires a newer version of Zker Hub Link");
            }
            // Validate binary headers & CRC32s before touching any existing installed map
            try (InputStream in = new FileInputStream(new File(stage, FILE_LIMITS))) {
                OsmLimits.load(in);
            }
            try (InputStream in = new FileInputStream(new File(stage, FILE_CAMERAS))) {
                CameraFile.load(in, meta.camerasFormat);
            }

            File dest = new File(root, expectedId);
            File backup = new File(tmp, expectedId + ".old");
            deleteTree(backup);
            boolean hadOld = dest.exists();
            if (hadOld) {
                moveDir(dest, backup);
            }
            try {
                moveDir(stage, dest);
            } catch (IOException e) {
                if (hadOld && backup.exists()) {
                    try {
                        moveDir(backup, dest);
                    } catch (IOException ignored) {
                        // best effort rollback
                    }
                }
                throw e;
            }
            deleteTree(backup);
            return readInstalled(dest);
        } finally {
            deleteTree(stage);
        }
    }

    /** Removes a downloaded pack from disk. Returns true if removed. */
    boolean remove(String id) {
        if (!PackMeta.validId(id)) {
            return false;
        }
        File dir = new File(root, id);
        if (!dir.exists()) {
            return false;
        }
        deleteTree(dir);
        return !dir.exists();
    }

    /** Cleans up any leftover temp files from interrupted downloads. */
    void cleanTemp() {
        deleteTree(new File(root, TMP_DIR));
    }

    /** Downloads the remote map manifest JSON using the audited GitHubClient limit. */
    static String fetchManifestJson() throws IOException {
        return GitHubClient.getText(MANIFEST_URL, "application/json", GitHubClient.MAX_TEXT_BYTES);
    }

    /** Downloads a regional pack zip using the audited GitHubClient and PackStore size cap. */
    static void downloadPackZip(PackMeta remote, File dest, GitHubClient.Progress progress,
            java.util.concurrent.atomic.AtomicBoolean cancelled) throws IOException {
        GitHubClient.downloadFile(remote.url, dest, MAX_ZIP_BYTES, remote.sha256, remote.downloadBytes, progress, cancelled);
    }

    /** Saves the last fetched manifest JSON so offline status can be shown later. */
    void saveManifestCache(String json) {
        if (json == null) {
            return;
        }
        root.mkdirs();
        File tmp = new File(root, MANIFEST_CACHE + ".tmp");
        File dest = new File(root, MANIFEST_CACHE);
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(json.getBytes(StandardCharsets.UTF_8));
            out.flush();
            out.getFD().sync();
        } catch (IOException e) {
            tmp.delete();
            return;
        }
        try {
            Files.move(tmp.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            try {
                Files.move(tmp.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                tmp.delete();
            }
        }
    }

    PackMeta.Manifest readManifestCache() {
        File f = new File(root, MANIFEST_CACHE);
        if (!f.isFile()) {
            return null;
        }
        try {
            return PackMeta.parseManifest(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        } catch (IOException e) {
            return null;
        }
    }

    long manifestCacheTime() {
        File f = new File(root, MANIFEST_CACHE);
        return f.isFile() ? f.lastModified() : 0L;
    }

    private static void extractSafe(File zipFile, File stageDir, long maxUnzipBytes) throws IOException {
        Set<String> seen = new HashSet<>();
        long total = 0;
        byte[] buf = new byte[64 * 1024];
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (entry.isDirectory() || name == null || name.contains("/") || name.contains("\\")
                        || name.contains("..") || !ALLOWED_ENTRIES.contains(name)) {
                    throw new IOException("Disallowed zip entry: " + name);
                }
                if (!seen.add(name)) {
                    throw new IOException("Duplicate zip entry: " + name);
                }
                File outFile = new File(stageDir, name);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    int n;
                    while ((n = zis.read(buf)) > 0) {
                        total += n;
                        if (total > maxUnzipBytes) {
                            throw new IOException("Uncompressed pack exceeded size limit");
                        }
                        fos.write(buf, 0, n);
                    }
                    fos.flush();
                }
                zis.closeEntry();
            }
        }
        if (!seen.containsAll(ALLOWED_ENTRIES)) {
            throw new IOException("Pack zip is incomplete (found " + seen.size() + " of " + ALLOWED_ENTRIES.size() + " files)");
        }
    }

    private static void moveDir(File from, File to) throws IOException {
        try {
            Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Files.move(from.toPath(), to.toPath());
        }
    }

    static void deleteTree(File f) {
        if (f == null || !f.exists()) {
            return;
        }
        File[] kids = f.listFiles();
        if (kids != null) {
            for (File k : kids) {
                deleteTree(k);
            }
        }
        f.delete();
    }
}
