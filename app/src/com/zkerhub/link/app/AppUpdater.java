package com.zkerhub.link.app;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Pure-Java GitHub release checker & downloader for Zker Hub Link ({@code tcmean/zker-hub-link}).
 * Verifies every downloaded APK against GitHub's native {@code asset.digest} ({@code sha256:...}) and exact byte size
 * before handing it to Android's package installer via {@link ApkFileProvider}.
 */
final class AppUpdater {
    static final String RELEASES_URL = GitHubClient.RELEASES_URL;
    static final long MAX_APK_BYTES = 150L * 1024 * 1024;
    static final String UPDATE_DIR = "update";
    static final String UPDATE_APK = "update.apk";
    private static final String SHA256_PREFIX = "sha256:";

    static final class Release {
        final String tagName;
        final String versionName;
        final String apkName;
        final String apkUrl;
        final long apkBytes;
        final String sha256;
        final String notes;
        /** A pre-release: offered only with the test builds switch on. */
        boolean test;

        Release(String tagName, String versionName, String apkName, String apkUrl, long apkBytes, String sha256, String notes) {
            this.tagName = tagName;
            this.versionName = versionName;
            this.apkName = apkName;
            this.apkUrl = apkUrl;
            this.apkBytes = apkBytes;
            this.sha256 = sha256;
            this.notes = notes == null ? "" : notes;
        }
    }

    private AppUpdater() {
    }

    /**
     * Fetches the highest GitHub release for {@code tcmean/zker-hub-link} (stable only, or with {@code tests} pre-releases too) and
     * aggregates notes newer than {@code currentVersion}.
     */
    static Release fetchLatest(String currentVersion, boolean tests) throws IOException {
        String json = GitHubClient.getText(RELEASES_URL, "application/vnd.github+json", GitHubClient.MAX_TEXT_BYTES);
        return parseLatest(json, currentVersion, tests);
    }

    /** Stable releases only. */
    static Release parseLatest(String json, String currentVersion) throws IOException {
        return parseLatest(json, currentVersion, false);
    }

    /**
     * Pure-Java parser for GitHub's {@code /releases} JSON array. With {@code tests} (release-1-1-1 R8, R27) pre-releases count, a
     * release without a valid digest is passed over, and at equal version the stable one wins.
     */
    static Release parseLatest(String json, String currentVersion, boolean tests) throws IOException {
        List<Object> arr;
        try {
            arr = MiniJson.arr(MiniJson.parse(json));
        } catch (RuntimeException e) {
            throw new IOException("Unreadable GitHub releases response");
        }
        if (arr == null) {
            throw new IOException("Unreadable GitHub releases response");
        }
        Release best = null;
        String newestStable = null;
        List<Release> newer = new ArrayList<>();
        for (Object item : arr) {
            Map<String, Object> rel = MiniJson.obj(item);
            if (rel == null || MiniJson.bool(rel, "draft", false) || (!tests && MiniJson.bool(rel, "prerelease", false))) {
                continue;
            }
            Release cand = fromReleaseMap(rel);
            if (cand == null || (tests && cand.sha256.isEmpty())) {
                continue;
            }
            cand.test = MiniJson.bool(rel, "prerelease", false);
            int order = best == null ? 1 : compareVersions(cand.versionName, best.versionName);
            if (order > 0 || (order == 0 && best.test && !cand.test)) {
                best = cand;
            }
            if (currentVersion == null || compareVersions(cand.versionName, currentVersion) > 0) {
                newer.add(cand);
                if (!cand.test && (newestStable == null || compareVersions(cand.versionName, newestStable) > 0)) {
                    newestStable = cand.versionName;
                }
            }
        }
        if (best == null) {
            return null;
        }
        Collections.sort(newer, new Comparator<Release>() {
            @Override
            public int compare(Release a, Release b) {
                return compareVersions(b.versionName, a.versionName);
            }
        });
        StringBuilder notes = new StringBuilder();
        for (Release r : newer) {
            // A newer stable release's own notes already hold the pre-releases before it (R10)
            boolean held = r.test && newestStable != null && compareVersions(r.versionName, newestStable) <= 0;
            if (!held && !r.notes.trim().isEmpty()) {
                if (notes.length() > 0) {
                    notes.append("\n\n");
                }
                notes.append(r.tagName).append("\n").append(r.notes.trim());
            }
        }
        Release out = new Release(best.tagName, best.versionName, best.apkName, best.apkUrl, best.apkBytes, best.sha256, notes.toString());
        out.test = best.test;
        return out;
    }

    /** True when {@code r} is newer than the running build: never a downgrade. */
    static boolean newer(Release r, String current) {
        return r != null && compareVersions(r.versionName, current) > 0;
    }

    /** The card's line for a found release. */
    static String foundLine(Release r, String current, boolean tests) {
        String size = r.apkBytes > 0 ? " (" + PackMeta.formatBytes(r.apkBytes) + ")" : "";
        String what = !tests ? "New version " : r.test ? "Test build " : "Stable ";
        return what + r.tagName + size + " available (current: " + current + ").";
    }

    static String upToDate(boolean tests) {
        return tests ? "Up to date, test builds included" : "Up to date";
    }

    /**
     * Run numbers of the checks and downloads (R25): a cancelled run's answer is no longer current, and the card stays
     * "cancelling" until that run's thread has ended. Used on the main thread only.
     */
    static final class Runs {
        private int run;
        private int live;
        private int alive;
        private Runnable idle;

        /** A new check or download; its thread calls {@link #ended} once. */
        int start() {
            alive++;
            live = ++run;
            return run;
        }

        void cancel() {
            run++;
        }

        boolean current(int number) {
            return number == run;
        }

        boolean cancelling() {
            return alive > 0 && live != run;
        }

        /** Runs once when no thread is left. */
        void whenIdle(Runnable r) {
            idle = r;
        }

        void ended() {
            alive--;
            if (alive == 0 && idle != null) {
                Runnable r = idle;
                idle = null;
                r.run();
            }
        }
    }

    private static Release fromReleaseMap(Map<String, Object> rel) {
        String tag = MiniJson.str(rel, "tag_name", "");
        String ver = normalizeVersion(tag);
        if (ver == null) {
            return null;
        }
        List<Object> assets = MiniJson.arr(rel.get("assets"));
        if (assets == null) {
            return null;
        }
        for (Object a : assets) {
            Map<String, Object> asset = MiniJson.obj(a);
            String name = MiniJson.str(asset, "name", "");
            String low = name.toLowerCase(Locale.ROOT);
            String url = MiniJson.str(asset, "browser_download_url", "");
            if (!low.endsWith(".apk") || low.contains("-debug") || url.isEmpty()) {
                continue;
            }
            long size = MiniJson.numLong(asset, "size", 0L);
            String digest = extractSha256(MiniJson.str(asset, "digest", ""));
            String body = MiniJson.str(rel, "body", "");
            return new Release(tag, ver, name, url, size, digest, body);
        }
        return null;
    }

    /** Downloads and SHA-256-verifies {@code release} into {@code <cacheDir>/update/update.apk}. */
    static File download(Release release, File cacheDir, GitHubClient.Progress progress, AtomicBoolean cancelled) throws IOException {
        if (release == null || release.apkUrl.isEmpty()) {
            throw new IOException("No release APK URL");
        }
        if (!GitHubClient.isValidSha256(release.sha256)) {
            throw new IOException("Release is missing a valid GitHub SHA-256 digest");
        }
        File dir = new File(cacheDir, UPDATE_DIR);
        PackStore.deleteTree(dir);
        dir.mkdirs();
        File target = new File(dir, UPDATE_APK);
        GitHubClient.downloadFile(release.apkUrl, target, MAX_APK_BYTES, release.sha256, release.apkBytes, progress, cancelled);
        return target;
    }

    static String extractSha256(String digest) {
        if (digest == null || !digest.startsWith(SHA256_PREFIX)) {
            return "";
        }
        String hex = digest.substring(SHA256_PREFIX.length()).trim();
        return GitHubClient.isValidSha256(hex) ? hex : "";
    }

    /** Strips leading {@code v} and validates {@code major.minor.patch}. Returns null if not a clean semver release. */
    static String normalizeVersion(String tag) {
        if (tag == null) {
            return null;
        }
        String s = tag.trim();
        if (s.startsWith("v") || s.startsWith("V")) {
            s = s.substring(1);
        }
        String[] parts = s.split("\\.");
        if (parts.length != 3) {
            return null;
        }
        for (String p : parts) {
            if (p.isEmpty() || p.length() > 5) {
                return null;
            }
            for (int i = 0; i < p.length(); i++) {
                if (p.charAt(i) < '0' || p.charAt(i) > '9') {
                    return null;
                }
            }
        }
        return s;
    }

    /** Compares two {@code major.minor.patch} strings (returns > 0 if {@code a} is newer than {@code b}). */
    static int compareVersions(String a, String b) {
        String na = normalizeVersion(a);
        String nb = normalizeVersion(b);
        if (na == null && nb == null) {
            return 0;
        }
        if (na == null) {
            return -1;
        }
        if (nb == null) {
            return 1;
        }
        String[] pa = na.split("\\.");
        String[] pb = nb.split("\\.");
        for (int i = 0; i < 3; i++) {
            int va = Integer.parseInt(pa[i]);
            int vb = Integer.parseInt(pb[i]);
            if (va != vb) {
                return va < vb ? -1 : 1;
            }
        }
        return 0;
    }
}
