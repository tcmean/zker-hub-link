package com.zkerhub.link.app;

import java.io.File;

/**
 * Measures app internal storage and cache usage for About's developer-mode section.
 * Pure Java (no Android imports); read-only walk capped by depth so symlinks never loop.
 */
final class StorageInfo {
    private static final int MAX_DEPTH = 6;
    private static final long KB = 1024L;
    private static final long MB = 1024L * 1024L;

    private StorageInfo() {
    }

    /** Formats a human-readable multi-line breakdown of app data, maps, charging, prefs and cache. */
    static String summary(File filesDir, File cacheDir) {
        long maps = dirBytes(filesDir == null ? null : new File(filesDir, "maps"), 0);
        long charge = dirBytes(filesDir == null ? null : new File(filesDir, "charge"), 0);
        long filesTotal = dirBytes(filesDir, 0);
        long otherFiles = Math.max(0L, filesTotal - maps - charge);
        File parent = filesDir == null ? null : filesDir.getParentFile();
        long prefs = dirBytes(parent == null ? null : new File(parent, "shared_prefs"), 0);
        long cache = dirBytes(cacheDir, 0);
        long total = filesTotal + prefs + cache;
        return "App storage & cache: " + formatBytes(total) + " total"
                + "\nFiles: " + formatBytes(filesTotal)
                + " (Maps " + formatBytes(maps)
                + " · Charging " + formatBytes(charge)
                + " · Other " + formatBytes(otherFiles) + ")"
                + "\nSettings: " + formatBytes(prefs) + " · Cache: " + formatBytes(cache);
    }

    /** Recursive size of {@code f} in bytes, capped at {@link #MAX_DEPTH}. */
    static long dirBytes(File f, int depth) {
        if (f == null || !f.exists() || depth > MAX_DEPTH) {
            return 0L;
        }
        if (f.isFile()) {
            return Math.max(0L, f.length());
        }
        File[] children = f.listFiles();
        if (children == null) {
            return 0L;
        }
        long sum = 0L;
        for (File c : children) {
            sum += dirBytes(c, depth + 1);
        }
        return sum;
    }

    /** Formats {@code bytes} as B, KB, or MB without String.format (class gate). */
    static String formatBytes(long bytes) {
        long b = Math.max(0L, bytes);
        if (b < KB) {
            return b + " B";
        }
        if (b < MB) {
            long tenths = (b * 10L + KB / 2L) / KB;
            return (tenths / 10L) + "." + (tenths % 10L) + " KB";
        }
        long tenths = (b * 10L + MB / 2L) / MB;
        return (tenths / 10L) + "." + (tenths % 10L) + " MB";
    }
}
