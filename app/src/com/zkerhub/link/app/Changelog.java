package com.zkerhub.link.app;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The one changelog (S139): res/raw/changelog.txt, read by the What's new page and by the build test. A version is
 * "## 0.10.0" (or "## 0.10.0 DRAFT" while the owner has not approved its text), then at most one "In brief: " line (R77), then New, Changed and Fixed headings, each
 * with "- " lines. Anything else (a bad version, a repeated version, an unknown or empty heading, a line outside a
 * heading) is an error, so a bad file fails the test and never reaches the page. Pure Java apart from {@link #load}.
 */
final class Changelog {
    static final String[] GROUPS = {"New", "Changed", "Fixed"};
    private static final String DRAFT = "DRAFT";
    private static final String BRIEF = "In brief:";
    private static final String VERSION = "\\d{1,4}\\.\\d{1,4}\\.\\d{1,4}";

    static final class Entry {
        final String version;
        final boolean draft;
        /** One list per {@link #GROUPS} name, in that order; empty for a group the version does not have. */
        final List<List<String>> lines;

        /** The "In brief:" line without those words, or null when the version has none. */
        final String summary;

        Entry(String version, boolean draft, String summary, List<List<String>> lines) {
            this.version = version;
            this.summary = summary;
            this.draft = draft;
            this.lines = lines;
        }
    }

    private Changelog() {
    }

    /** The bundled file, newest version first. */
    static List<Entry> load(Context context) throws IOException {
        int id = context.getResources().getIdentifier("changelog", "raw", context.getPackageName());
        InputStream in = context.getResources().openRawResource(id);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n = in.read(buf); n >= 0; n = in.read(buf)) {
                out.write(buf, 0, n);
            }
            return parse(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } finally {
            in.close();
        }
    }

    /** The entries of a changelog text, newest first. Throws IllegalArgumentException on anything the format does not allow. */
    static List<Entry> parse(String text) {
        List<Entry> entries = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String version = null;
        boolean draft = false;
        String summary = null;
        List<List<String>> lines = null;
        boolean[] opened = new boolean[GROUPS.length];
        int group = -1;
        for (String raw : text.split("\r?\n", -1)) {
            String line = raw.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("## ")) {
                finish(entries, version, draft, summary, lines, opened);
                summary = null;
                String[] parts = line.substring(3).trim().split("\\s+");
                version = parts[0];
                if (!valid(version) || parts.length > 2 || parts.length == 2 && !DRAFT.equals(parts[1])) {
                    throw new IllegalArgumentException("bad version line: " + line);
                }
                draft = parts.length == 2;
                if (!seen.add(version)) {
                    throw new IllegalArgumentException("version listed twice: " + version);
                }
                lines = new ArrayList<>();
                for (int i = 0; i < GROUPS.length; i++) {
                    lines.add(new ArrayList<String>());
                }
                opened = new boolean[GROUPS.length];
                group = -1;
            } else if (version == null) {
                throw new IllegalArgumentException("text before the first version: " + line);
            } else if (line.startsWith(BRIEF)) {
                String brief = line.substring(BRIEF.length()).trim();
                if (summary != null || group >= 0 || brief.isEmpty()) {
                    throw new IllegalArgumentException(version + ": one summary, not empty, before the first heading: " + line);
                }
                summary = brief;
            } else if (line.startsWith("- ")) {
                if (group < 0) {
                    throw new IllegalArgumentException(version + ": a line outside New, Changed or Fixed: " + line);
                }
                String item = line.substring(2).trim();
                if (item.isEmpty()) {
                    throw new IllegalArgumentException(version + ": an empty line under " + GROUPS[group]);
                }
                lines.get(group).add(item);
            } else {
                group = Arrays.asList(GROUPS).indexOf(line);
                if (group < 0) {
                    throw new IllegalArgumentException(version + ": unknown heading: " + line);
                }
                if (opened[group]) {
                    throw new IllegalArgumentException(version + ": " + line + " listed twice");
                }
                opened[group] = true;
            }
        }
        finish(entries, version, draft, summary, lines, opened);
        Collections.sort(entries, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return Changelog.compare(b.version, a.version);
            }
        });
        return entries;
    }

    private static void finish(List<Entry> entries, String version, boolean draft, String summary, List<List<String>> lines, boolean[] opened) {
        if (version == null) {
            return;
        }
        boolean any = false;
        for (int i = 0; i < lines.size(); i++) {
            List<String> g = lines.get(i);
            if (opened[i] && g.isEmpty()) {
                throw new IllegalArgumentException(version + ": " + GROUPS[i] + " has no lines");
            }
            any |= !g.isEmpty();
        }
        if (!any) {
            throw new IllegalArgumentException(version + " has no lines");
        }
        entries.add(new Entry(version, draft, summary, lines));
    }

    /** True for three whole numbers with dots, as the build's versionName. */
    static boolean valid(String v) {
        return v != null && v.matches(VERSION);
    }

    /** By number, part by part: 0.10.0 is above 0.9.3. */
    static int compare(String a, String b) {
        if (!valid(a) || !valid(b)) {
            throw new IllegalArgumentException("not a version: " + a + " or " + b);
        }
        String[] x = a.split("\\.");
        String[] y = b.split("\\.");
        for (int i = 0; i < x.length; i++) {
            int p = Integer.parseInt(x[i]);
            int q = Integer.parseInt(y[i]);
            if (p != q) {
                return p < q ? -1 : 1;
            }
        }
        return 0;
    }

    /** The entries above {@code lastSeen} (every one when it is null) up to and including {@code installed}, newest first. */
    static List<Entry> since(List<Entry> all, String lastSeen, String installed) {
        List<Entry> out = new ArrayList<>();
        for (Entry e : all) {
            if (compare(e.version, installed) <= 0 && (lastSeen == null || compare(e.version, lastSeen) > 0)) {
                out.add(e);
            }
        }
        return out;
    }
}
