package com.zkerhub.link.app;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The single ClassGate-audited outbound HTTPS client for Zker Hub Link.
 * Makes read-only {@code GET} requests strictly over HTTPS to allowlisted GitHub hosts, with manual redirect
 * validation (max 5 hops), hard byte caps, streaming SHA-256 verification, and zero car or user telemetry.
 */
final class GitHubClient {
    static final int CONNECT_TIMEOUT_MS = 10000;
    static final int READ_TIMEOUT_MS = 20000;
    static final int MAX_REDIRECTS = 5;
    static final int MAX_TEXT_BYTES = 2 * 1024 * 1024;
    private static final String USER_AGENT = "ZkerHubLink/" + AppBuild.LABEL;
    /** Offline map pack manifest URL (hosted on tcmean/zker-hub-link-maps). */
    static final String MANIFEST_URL =
            "https://github.com/tcmean/zker-hub-link-maps/releases/download/maps-v1/manifest.json";
    /** GitHub Releases API URL for in-app APK update checks. */
    static final String RELEASES_URL =
            "https://api.github.com/repos/tcmean/zker-hub-link/releases?per_page=30";

    /** Only these GitHub hosts may be contacted (including release asset redirect targets). */
    private static final Set<String> ALLOWED_HOSTS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "api.github.com",
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "codeload.github.com")));

    interface Progress {
        void onProgress(long downloaded, long total);
    }

    private GitHubClient() {
    }

    /** Validates that {@code value} is an HTTPS URL without credentials on an allowlisted GitHub host. */
    static URL validateUrl(String value) throws IOException {
        if (value == null || value.isEmpty()) {
            throw new IOException("Empty URL");
        }
        URL url = new URL(value);
        if (!"https".equalsIgnoreCase(url.getProtocol())) {
            throw new IOException("Only HTTPS URLs are allowed");
        }
        if (url.getUserInfo() != null) {
            throw new IOException("URL credentials are not allowed");
        }
        String host = url.getHost() == null ? "" : url.getHost().toLowerCase(Locale.ROOT);
        if (!ALLOWED_HOSTS.contains(host)) {
            throw new IOException("Host is not allowed: " + host);
        }
        return url;
    }

    /** Fetches UTF-8 text (e.g. {@code manifest.json} or GitHub Releases API JSON) up to {@code maxBytes}. */
    static String getText(String url, String acceptHeader, int maxBytes) throws IOException {
        int cap = Math.min(maxBytes, MAX_TEXT_BYTES);
        HttpURLConnection conn = open(url, acceptHeader);
        try {
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("GitHub returned HTTP " + code);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16 * 1024];
            try (InputStream in = new BufferedInputStream(conn.getInputStream())) {
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                    if (out.size() > cap) {
                        throw new IOException("Response exceeded size limit");
                    }
                }
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            conn.disconnect();
        }
    }

    /**
     * Streams a file from an allowlisted GitHub URL into {@code target}, verifying exact byte length (when
     * {@code expectedBytes > 0}) and SHA-256 hex digest (required). Deletes {@code target} on any error or cancel.
     */
    static void downloadFile(String url, File target, long maxBytes, String expectedSha256, long expectedBytes,
            Progress progress, AtomicBoolean cancelled) throws IOException {
        if (!isValidSha256(expectedSha256)) {
            throw new IOException("Missing or invalid SHA-256 digest");
        }
        MessageDigest digest = sha256();
        HttpURLConnection conn = open(url, "application/octet-stream");
        try {
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("Download failed: HTTP " + code);
            }
            long contentLen = conn.getContentLengthLong();
            if (contentLen > maxBytes) {
                throw new IOException("File exceeds maximum allowed size");
            }
            File parent = target.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw new IOException("Cannot create download folder");
            }
            byte[] buf = new byte[64 * 1024];
            long done = 0;
            long total = expectedBytes > 0 ? expectedBytes : contentLen;
            try (InputStream in = new BufferedInputStream(conn.getInputStream());
                 OutputStream out = new FileOutputStream(target)) {
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (cancelled != null && cancelled.get()) {
                        throw new IOException("Download cancelled");
                    }
                    out.write(buf, 0, n);
                    digest.update(buf, 0, n);
                    done += n;
                    if (done > maxBytes) {
                        throw new IOException("Download exceeded size limit");
                    }
                    if (progress != null) {
                        progress.onProgress(done, total);
                    }
                }
                out.flush();
            }
            if (contentLen > 0 && done != contentLen) {
                throw new IOException("Download truncated (" + done + " of " + contentLen + " bytes)");
            }
            verifyDigest(expectedSha256, digest.digest(), expectedBytes, done);
        } catch (IOException e) {
            target.delete();
            throw e;
        } finally {
            conn.disconnect();
        }
    }

    static boolean isValidSha256(String hex) {
        if (hex == null || hex.length() != 64) {
            return false;
        }
        for (int i = 0; i < 64; i++) {
            char c = hex.charAt(i);
            boolean ok = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    static void verifyDigest(String expectedHex, byte[] actualBytes, long expectedSize, long actualSize) throws IOException {
        if (expectedSize > 0 && actualSize != expectedSize) {
            throw new IOException("Downloaded size mismatch (" + actualSize + " vs " + expectedSize + ")");
        }
        String got = toHex(actualBytes);
        if (!got.equalsIgnoreCase(expectedHex)) {
            throw new IOException("SHA-256 verification failed");
        }
    }

    static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >>> 4) & 15, 16));
            sb.append(Character.forDigit(b & 15, 16));
        }
        return sb.toString();
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpURLConnection open(String url, String acceptHeader) throws IOException {
        URL next = validateUrl(url);
        for (int hops = 0; hops <= MAX_REDIRECTS; hops++) {
            HttpURLConnection conn = (HttpURLConnection) next.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            if (acceptHeader != null) {
                conn.setRequestProperty("Accept", acceptHeader);
            }
            conn.setInstanceFollowRedirects(false);
            try {
                int code = conn.getResponseCode();
                if (code != 301 && code != 302 && code != 303 && code != 307 && code != 308) {
                    return conn;
                }
                String loc = conn.getHeaderField("Location");
                if (loc == null) {
                    throw new IOException("Redirect without Location header");
                }
                next = validateUrl(new URL(next, loc).toString());
            } catch (IOException e) {
                conn.disconnect();
                throw e;
            }
            conn.disconnect();
        }
        throw new IOException("Too many redirects");
    }
}
