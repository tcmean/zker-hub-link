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

    /** Fetches the latest stable GitHub release for {@code tcmean/zker-hub-link} and aggregates notes newer than {@code currentVersion}. */
    static Release fetchLatest(String currentVersion) throws IOException {
        String json = GitHubClient.getText(RELEASES_URL, "application/vnd.github+json", GitHubClient.MAX_TEXT_BYTES);
        return parseLatest(json, currentVersion);
    }

    /** Pure-Java parser for GitHub's {@code /releases} JSON array. */
    static Release parseLatest(String json, String currentVersion) throws IOException {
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
        List<Release> newer = new ArrayList<>();
        for (Object item : arr) {
            Map<String, Object> rel = MiniJson.obj(item);
            if (rel == null || MiniJson.bool(rel, "draft", false) || MiniJson.bool(rel, "prerelease", false)) {
                continue;
            }
            Release cand = fromReleaseMap(rel);
            if (cand == null) {
                continue;
            }
            if (best == null || compareVersions(cand.versionName, best.versionName) > 0) {
                best = cand;
            }
            if (currentVersion == null || compareVersions(cand.versionName, currentVersion) > 0) {
                newer.add(cand);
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
            if (!r.notes.trim().isEmpty()) {
                if (notes.length() > 0) {
                    notes.append("\n\n");
                }
                notes.append(r.tagName).append("\n").append(r.notes.trim());
            }
        }
        return new Release(best.tagName, best.versionName, best.apkName, best.apkUrl, best.apkBytes, best.sha256, notes.toString());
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
