package com.zkerhub.link.app;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/**
 * The owner's own speed-limit corrections (DECISIONS S66, S68, map redesign M5, M10). An edit names the OSM ways of one stretch, each
 * with the metres along the way it covers (the whole way for an edit made before stretches were cut at junctions), the limit it
 * had, the limit the owner chose and the date. Every edit has its own id and creation time, and is never matched, merged or
 * de-duplicated by its range: at a metre the narrowest covering range wins, and of equal width the later made edit wins. That one
 * rule decides the drive's lookup, the editor, the status and Undo. It is found by way id in constant time, so the drive asks it on
 * every fix. Pure Java: the file is given to the constructor and nothing here knows Android.
 *
 * <p>The file is text, one edit to a line, closed by a line with the count and a checksum, so a cut-off file is never
 * taken for a whole one. A save writes a temp file, copies the last good file to the backup, then renames the temp file over
 * the real one (ATOMIC_MOVE). A damaged or newer file gives an empty store; the backup is left alone and the damaged file
 * is moved aside on the first save, never overwritten. The backup then stays as it is, whatever is saved after, until the owner
 * restores it or dismisses it (a marker file keeps that over a restart); the first damaged file kept is never replaced. One
 * level of Undo is kept in the file too, so it survives a restart. A file from before ids (header ZLE1) gets ids and times in file
 * order, oldest first, and is written with them on the next save. Not thread safe: use it from one thread and read the file again to follow another process.
 */
final class EditStore {
    static final int MIN_KMH = 5;
    /** The highest limit the owner can set: the highest posted one we know of (UAE). */
    static final int MAX_KMH = 160;
    /** The highest original limit an edit keeps: a map's limit is one byte. */
    static final int MAX_ORIGINAL_KMH = 255;
    static final int STEP_KMH = 5;
    static final int MAX_EDITS = 2000;

    static final int OK = 0;
    static final int BAD_LIMIT = 1;
    static final int FULL = 2;
    static final int NO_WAYS = 3;
    static final int SAVE_FAILED = 4;
    /** A school-zone piece cannot be edited (S68). Returned by {@link Corrections}. */
    static final int ZONE = 5;
    /** The end of a way's range that runs to the way's end (from 0: the whole way). */
    static final int WHOLE = -1;

    private static final String HEADER = "ZLE2";
    /** The header of a file written before edits had ids and times. */
    private static final String OLD_HEADER = "ZLE1";
    private static final String FOOTER = "END";
    private static final int MAX_ROAD_CHARS = 120;

    /**
     * One correction. Immutable. Its id and time belong to it, not to its metres: a partial Remove leaves an edit of the same id
     * and time with fewer metres, and changing its limit keeps both.
     */
    static final class Edit {
        /** Unique in a store, from 1; 0 for an edit that is in none. */
        final int id;
        /** When it was made, in milliseconds: the later made edit wins over an earlier one of the same width. */
        final long time;
        final long[] ways;
        /** Metres along each way where the edit starts, and where it ends ({@link #WHOLE}: the way's end). Parallel to ways. */
        final int[] from;
        final int[] to;
        final String road;
        /** The limit the stretch had in the map: 0 for a way with no tag. */
        final int original;
        final int limit;
        /** yyyymmdd. */
        final int date;
        /** yyyymmdd the limit was last changed (map redesign M10a): the date the sheet shows. Not the creation time that decides ties. */
        final int changed;

        Edit(long[] ways, String road, int original, int limit, int date) {
            this(ways, new int[ways.length], whole(ways.length), road, original, limit, date);
        }

        Edit(long[] ways, int[] from, int[] to, String road, int original, int limit, int date) {
            this(0, 0, ways, from, to, road, original, limit, date);
        }

        Edit(int id, long time, long[] ways, int[] from, int[] to, String road, int original, int limit, int date) {
            this(id, time, ways, from, to, road, original, limit, date, date);
        }

        Edit(int id, long time, long[] ways, int[] from, int[] to, String road, int original, int limit, int date, int changed) {
            this.id = id;
            this.time = time;
            this.ways = ways.clone();
            this.from = from.clone();
            this.to = to.clone();
            this.road = road == null ? "" : tidy(road);
            this.original = original;
            this.limit = limit;
            this.date = date;
            this.changed = changed;
        }

        /** True when entry {@code i} covers this metre of its way: from its start up to, not including, its end ({@link #WHOLE}: the way's end). */
        boolean coversMetre(int i, int metre) {
            return from[i] <= metre && (to[i] == WHOLE || metre < to[i]);
        }

        /** True when entry {@code i} shares some metres with a record that spans these metres of its way: for drawing, not for the sign. */
        boolean overlaps(int i, int startM, int endM) {
            return (from[i] < endM && (to[i] == WHOLE || startM < to[i])) || (from[i] == startM && startM == endM);
        }

        /** How many metres entry {@code i} covers: the narrowest entry that covers a record wins. */
        long span(int i) {
            return to[i] == WHOLE ? Long.MAX_VALUE - from[i] : to[i] - (long) from[i];
        }

        boolean same(int i, long way, int fromM, int toM) {
            return ways[i] == way && from[i] == fromM && to[i] == toM;
        }

        /** True when its ranges are exactly these metres of these ways, in any order: it is that stretch's own edit. */
        boolean ownTo(long[] w, int[] f, int[] t) {
            if (ways.length != w.length) {
                return false;
            }
            for (int k = 0; k < w.length; k++) {
                boolean found = false;
                for (int i = 0; i < ways.length && !found; i++) {
                    found = same(i, w[k], f[k], t[k]);
                }
                if (!found) {
                    return false;
                }
            }
            return true;
        }

        /** The same edit (id and time) over other metres. */
        Edit withRanges(long[] w, int[] f, int[] t) {
            return new Edit(id, time, w, f, t, road, original, limit, date, changed);
        }

        /** The same edit (id and time) with another limit. */
        Edit withLimit(int kmh, int day) {
            return new Edit(id, time, ways, from, to, road, original, kmh, date, day);
        }
    }

    /** The time source for creation times. */
    interface Clock {
        long now();
    }

    private static int[] whole(int n) {
        int[] to = new int[n];
        Arrays.fill(to, WHOLE);
        return to;
    }

    /** True when {@code a} (of width {@code spanA}) wins over {@code b}: the narrower, and of equal width the later made, then the higher id. */
    private static boolean beats(Edit a, long spanA, Edit b, long spanB) {
        if (b == null) {
            return true;
        }
        if (spanA != spanB) {
            return spanA < spanB;
        }
        return a.time != b.time ? a.time > b.time : a.id > b.id;
    }

    private final File file;
    /** In the order of their ids, which is the order they were made. */
    private final List<Edit> edits = new ArrayList<>();
    private final Map<Long, List<Edit>> byWay = new HashMap<>();
    /** The last change for Undo: the edits as they were before (none for an add), and the edit it made (none for a removal). */
    private final List<Edit> undoBefore = new ArrayList<>();
    private Edit undoAfter;
    private int nextId = 1;
    private long lastTime;
    private boolean damaged;
    private boolean dismissed;
    private boolean saveFailed;
    /** Test hook: runs after the temp file is written and before it is renamed. */
    Runnable beforeRename;
    /** Test hook: the clock the creation times come from, in milliseconds. */
    Clock clock = new Clock() {
        @Override
        public long now() {
            return System.currentTimeMillis();
        }
    };

    /** A store that is only in memory. */
    EditStore() {
        this.file = null;
    }

    EditStore(File file) {
        this.file = file;
    }

    static boolean valid(int kmh) {
        return kmh >= MIN_KMH && kmh <= MAX_KMH && kmh % STEP_KMH == 0;
    }

    /** The next valid limit one step up (+1) or down (-1) from {@code kmh}, kept in range; the same value at either end. */
    static int step(int kmh, int direction) {
        int snapped = Math.round(kmh / (float) STEP_KMH) * STEP_KMH;
        return Math.max(MIN_KMH, Math.min(MAX_KMH, snapped + direction * STEP_KMH));
    }

    /** The store in the app's files folder, not yet read: call {@link #load}. */
    static EditStore open(File filesDir) {
        return new EditStore(new File(filesDir, "corrections.txt"));
    }

    private static String tidy(String s) {
        String t = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim();
        return t.length() <= MAX_ROAD_CHARS ? t : t.substring(0, MAX_ROAD_CHARS);
    }

    int size() {
        return edits.size();
    }

    /** The edits in the order they were made. */
    List<Edit> all() {
        return new ArrayList<>(edits);
    }

    /** The latest made edit that has any part of a way, or null. */
    Edit forWay(long way) {
        List<Edit> list = byWay.get(way);
        Edit best = null;
        if (list != null) {
            for (Edit e : list) {
                if (best == null || beats(e, 0, best, 0)) {
                    best = e;
                }
            }
        }
        return best;
    }

    /**
     * The edit shown for a stretch whose parts are these metres of these ways, or null (map redesign M10): of the edits that hold
     * every part, else of those that share some metres with any part, the narrowest wins and the later made wins a tie.
     */
    Edit shownFor(long[] ways, int[] fromM, int[] toM) {
        List<Edit> candidates = new ArrayList<>();
        for (long w : ways) {
            List<Edit> list = byWay.get(w);
            for (int i = 0; list != null && i < list.size(); i++) {
                if (!candidates.contains(list.get(i))) {
                    candidates.add(list.get(i));
                }
            }
        }
        Edit holding = null;
        long holdingSpan = 0;
        Edit sharing = null;
        long sharingSpan = 0;
        for (Edit e : candidates) {
            boolean all = true;
            long held = 0;
            long narrow = -1;
            for (int k = 0; k < ways.length; k++) {
                long own = -1;
                for (int i = 0; i < e.ways.length; i++) {
                    if (e.ways[i] != ways[k] || !(e.from[i] < end(toM[k]) && fromM[k] < end(e.to[i]))) {
                        continue;
                    }
                    narrow = narrow < 0 ? e.span(i) : Math.min(narrow, e.span(i));
                    if (e.from[i] <= fromM[k] && end(e.to[i]) >= end(toM[k])) {
                        own = own < 0 ? e.span(i) : Math.min(own, e.span(i));
                    }
                }
                all &= own >= 0;
                held = Math.max(held, own);
            }
            if (narrow < 0) {
                continue;
            }
            if (all && beats(e, held, holding, holdingSpan)) {
                holding = e;
                holdingSpan = held;
            }
            if (beats(e, narrow, sharing, sharingSpan)) {
                sharing = e;
                sharingSpan = narrow;
            }
        }
        return holding != null ? holding : sharing;
    }

    /** A range's end as a number: {@link #WHOLE} is the way's end, past every metre. */
    private static long end(int to) {
        return to == WHOLE ? Long.MAX_VALUE : to;
    }

    /**
     * The edit that applies at a looked-up position, or null (map redesign M10): of the edits whose range on the way holds the
     * metre of the matched point, the narrowest range wins and the later made edit wins a tie. The metre is the point's own, never
     * the middle of its record, so an edit never reaches metres it did not cover when it was made, whatever a rebuilt map cut. A
     * school-zone piece never takes an edit (S68), so the zone's own limit stands.
     */
    Edit applies(OsmLimits map, OsmLimits.Result r) {
        List<Edit> list = byWay.get(r.wayId);
        if (list == null || map.clipped(r.record)) {
            return null;
        }
        int metre = -1;
        Edit best = null;
        long bestSpan = 0;
        for (Edit e : list) {
            for (int i = 0; i < e.ways.length; i++) {
                if (e.ways[i] != r.wayId) {
                    continue;
                }
                if (metre < 0) {
                    metre = metreOf(map, r);
                }
                if (e.coversMetre(i, metre) && beats(e, e.span(i), best, bestSpan)) {
                    best = e;
                    bestSpan = e.span(i);
                }
            }
        }
        return best;
    }

    /**
     * Metres along its way of the point a lookup matched. The record's own metres bound it, the last metre of a record belonging
     * to the next one, so a point is always in the stretch its record is in whatever the rounding of the ends.
     */
    static int metreOf(OsmLimits map, OsmLimits.Result r) {
        int start = map.startMetre(r.record);
        int end = map.endMetre(r.record);
        return Math.max(start, Math.min(Math.max(start, end - 1), start + (int) Math.round(r.alongM)));
    }

    boolean damaged() {
        return damaged;
    }

    /** The last save did not reach the file: the changes are in memory only, and the drive keeps the edits of the file. */
    boolean saveFailed() {
        return saveFailed;
    }

    /** A damaged file has not been settled: the owner has neither restored the backup nor dismissed it. The backup is kept. */
    boolean unresolved() {
        return file != null && !dismissed && (damaged || sibling(".held").exists());
    }

    /** The owner keeps what is there and lets the backup go: the next save may replace it. */
    void dismissBackup() {
        dismissed = true;
        if (file != null) {
            sibling(".held").delete();
        }
    }

    private File sibling(String suffix) {
        return new File(file.getPath() + suffix);
    }

    boolean backupAvailable() {
        return file != null && sibling(".bak").isFile();
    }

    /**
     * Reads the file. True if it was whole or absent. False if it was cut off, damaged or from a newer version: the store
     * is then empty and {@link #damaged} says so. A missing file with a backup (a crash between the two renames) reads the backup.
     */
    boolean load() {
        clear();
        damaged = false;
        dismissed = false;
        if (file == null) {
            return true;
        }
        if (!file.exists()) {
            if (sibling(".bak").isFile()) {
                read(sibling(".bak"));
            }
            return true;
        }
        if (read(file)) {
            return true;
        }
        clear();
        damaged = true;
        return false;
    }

    private void clear() {
        edits.clear();
        byWay.clear();
        undoBefore.clear();
        undoAfter = null;
        nextId = 1;
        lastTime = 0;
    }

    /** Puts the backup in place of a damaged file. */
    boolean restoreBackup() {
        if (!backupAvailable()) {
            return false;
        }
        // Still marked damaged or held here, so the save does not copy the file over the backup; a backup that cannot be read changes nothing
        if (!read(sibling(".bak")) || !save()) {
            return false;
        }
        dismissBackup();
        return true;
    }

    private boolean read(File f) {
        List<Edit> loaded = new ArrayList<>();
        List<Edit> before = new ArrayList<>();
        Edit after = null;
        try {
            byte[] bytes = Files.readAllBytes(f.toPath());
            String text = new String(bytes, StandardCharsets.UTF_8);
            int end = text.lastIndexOf(FOOTER + "\t");
            boolean legacy = text.startsWith(OLD_HEADER + "\n");
            if (end < 0 || !text.endsWith("\n") || !(legacy || text.startsWith(HEADER + "\n"))) {
                return false;
            }
            String body = text.substring(0, end);
            String[] foot = text.substring(end, text.length() - 1).split("\t", -1);
            CRC32 crc = new CRC32();
            crc.update(body.getBytes(StandardCharsets.UTF_8));
            if (foot.length != 3 || Long.parseLong(foot[2]) != crc.getValue()) {
                return false;
            }
            String[] lines = body.split("\n", -1);
            int top = 0;
            long topTime = 0;
            for (int i = 1; i < lines.length - 1; i++) {
                String[] fields = lines[i].split("\t", -1);
                if (fields.length != (legacy ? 6 : fields.length == 9 ? 9 : 8)) {
                    return false;
                }
                // A file from before ids: the edits take ids and times in file order, oldest first
                int id = legacy ? 0 : Integer.parseInt(fields[6]);
                long time = legacy ? 0 : Long.parseLong(fields[7]);
                if (!legacy && (id < 1 || time < 0)) {
                    return false;
                }
                Edit e = parse(fields, id, time);

                if (e == null) {
                    return false;
                }
                top = Math.max(top, id);
                topTime = Math.max(topTime, time);
                if (fields[0].equals("E")) {
                    loaded.add(e);
                } else if (fields[0].equals("B")) {
                    before.add(e);
                } else if (fields[0].equals("A")) {
                    after = e;
                } else {
                    return false;
                }
            }
            if (Integer.parseInt(foot[1]) != loaded.size() || loaded.size() > MAX_EDITS) {
                return false;
            }
            if (legacy) {
                loaded = numbered(loaded, 0);
                // The Undo bar of the old format does not survive the upgrade (M10a)
                before = new ArrayList<>();
                after = null;
                top = loaded.size();
                topTime = top;
            }
            for (int i = 0; i < loaded.size(); i++) {
                for (int k = 0; k < i; k++) {
                    if (loaded.get(k).id == loaded.get(i).id) {
                        return false;
                    }
                }
            }
            nextId = Math.max(1, top + 1);
            lastTime = topTime;
        } catch (IOException | RuntimeException e) {
            return false;
        }
        edits.clear();
        edits.addAll(loaded);
        sortById();
        undoBefore.clear();
        undoBefore.addAll(before);
        undoAfter = after;
        reindex();
        return true;
    }

    /** The edits of an old file with ids and times from {@code base} + 1 in file order. */
    private static List<Edit> numbered(List<Edit> list, int base) {
        List<Edit> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            Edit e = list.get(i);
            out.add(new Edit(base + i + 1, base + i + 1, e.ways, e.from, e.to, e.road, e.original, e.limit, e.date));
        }
        return out;
    }

    private static Edit parse(String[] f, int id, long time) {
        // Each way is "id" (the whole way) or "id:from-to" (metres along the way)
        int original = Integer.parseInt(f[1]);
        int limit = Integer.parseInt(f[2]);
        int date = Integer.parseInt(f[3]);
        if (!valid(limit) || original < 0 || original > MAX_ORIGINAL_KMH) {
            return null;
        }
        String[] ids = f[4].split(",");
        long[] ways = new long[ids.length];
        int[] from = new int[ids.length];
        int[] to = whole(ids.length);
        for (int i = 0; i < ids.length; i++) {
            int colon = ids[i].indexOf(':');
            ways[i] = Long.parseLong(colon < 0 ? ids[i] : ids[i].substring(0, colon));
            if (colon >= 0) {
                int dash = ids[i].indexOf('-', colon);
                from[i] = Integer.parseInt(ids[i].substring(colon + 1, dash));
                to[i] = dash + 1 == ids[i].length() ? WHOLE : Integer.parseInt(ids[i].substring(dash + 1));
                if (from[i] < 0 || (to[i] != WHOLE && to[i] <= from[i])) {
                    return null;
                }
            }
        }
        int changed = f.length == 9 ? Integer.parseInt(f[8]) : date;
        return ways.length == 0 ? null : new Edit(id, time, ways, from, to, f[5], original, limit, date, changed);
    }

    private void sortById() {
        java.util.Collections.sort(edits, new java.util.Comparator<Edit>() {
            @Override
            public int compare(Edit a, Edit b) {
                return a.id < b.id ? -1 : a.id == b.id ? 0 : 1;
            }
        });
    }

    /** Rebuilds the way index. Nothing is merged or dropped here: edits are told apart by id, never by range. */
    private void reindex() {
        byWay.clear();
        for (Edit e : edits) {
            for (long w : e.ways) {
                List<Edit> list = byWay.get(w);
                if (list == null) {
                    byWay.put(w, list = new ArrayList<>());
                }
                if (!list.contains(e)) {
                    list.add(e);
                }
            }
        }
    }

    /** The place of the edit with this edit's id, or -1. */
    private int indexOf(Edit e) {
        for (int i = 0; e != null && e.id > 0 && i < edits.size(); i++) {
            if (edits.get(i).id == e.id) {
                return i;
            }
        }
        return -1;
    }

    /** A creation time after every one so far, from the clock. */
    private long nextTime() {
        return Math.max(clock.now(), lastTime + 1);
    }

    /**
     * Makes the edit of a stretch, here the whole of each way. It is a new edit with its own id and time; an older edit of the same
     * metres stays, and is found again when this one is removed.
     * Returns {@link #OK}, or {@link #BAD_LIMIT}, {@link #NO_WAYS}, {@link #FULL}, {@link #SAVE_FAILED} (the change is kept in
     * memory but the file is not written).
     */
    int put(String road, long[] ways, int original, int limit, int date) {
        int n = ways == null ? 0 : ways.length;
        return put(road, ways, new int[n], whole(n), original, limit, date);
    }

    /** {@link #put(String, long[], int, int, int)} for stretches: metres along each way, parallel to {@code ways}. */
    int put(String road, long[] ways, int[] from, int[] to, int original, int limit, int date) {
        if (!valid(limit)) {
            return BAD_LIMIT;
        }
        if (ways == null || ways.length == 0) {
            return NO_WAYS;
        }
        if (edits.size() >= MAX_EDITS) {
            return FULL;
        }
        long time = nextTime();
        Edit added = new Edit(nextId++, time, ways, from, to, road, original, limit, date);
        lastTime = time;
        edits.add(added);
        reindex();
        undoBefore.clear();
        undoAfter = added;
        return finish();
    }

    /** Changes the limit of an edit, which keeps its id, its time, its metres and its original limit. */
    int setLimit(Edit e, int limit) {
        return setLimit(e, limit, Corrections.yyyymmdd(clock.now()));
    }

    /** {@link #setLimit(Edit, int)} with the day it is changed, which the sheet shows. */
    int setLimit(Edit e, int limit, int day) {
        if (!valid(limit)) {
            return BAD_LIMIT;
        }
        int at = indexOf(e);
        if (at < 0) {
            return NO_WAYS;
        }
        Edit was = edits.get(at);
        Edit changed = was.withLimit(limit, day);
        edits.set(at, changed);
        undoBefore.clear();
        undoBefore.add(was);
        undoAfter = changed;
        reindex();
        return finish();
    }

    /** Removes the whole edit: every one of its ranges. */
    boolean remove(Edit e) {
        int at = indexOf(e);
        if (at < 0) {
            return false;
        }
        undoBefore.clear();
        undoBefore.add(edits.remove(at));
        undoAfter = null;
        reindex();
        finish();
        return true;
    }

    /**
     * Takes these metres of these ways out of an edit (map redesign M10): what is left of its ranges stays the same edit, with its id
     * and time, and an edit with nothing left is removed. Undo puts the edit back as it was.
     */
    boolean removeParts(Edit e, long[] ways, int[] fromM, int[] toM) {
        int at = indexOf(e);
        if (at < 0) {
            return false;
        }
        Edit was = edits.get(at);
        List<long[]> left = new ArrayList<>();
        for (int i = 0; i < was.ways.length; i++) {
            List<long[]> pieces = new ArrayList<>();
            pieces.add(new long[] {was.from[i], end(was.to[i])});
            for (int k = 0; k < ways.length; k++) {
                if (ways[k] != was.ways[i]) {
                    continue;
                }
                List<long[]> next = new ArrayList<>();
                for (long[] p : pieces) {
                    if (p[0] < end(toM[k]) && fromM[k] < p[1]) {
                        if (p[0] < fromM[k]) {
                            next.add(new long[] {p[0], fromM[k]});
                        }
                        if (end(toM[k]) < p[1]) {
                            next.add(new long[] {toM[k], p[1]});
                        }
                    } else {
                        next.add(p);
                    }
                }
                pieces = next;
            }
            for (long[] p : pieces) {
                left.add(new long[] {was.ways[i], p[0], p[1]});
            }
        }
        if (left.isEmpty()) {
            return remove(was);
        }
        long[] w = new long[left.size()];
        int[] f = new int[w.length];
        int[] t = new int[w.length];
        for (int i = 0; i < w.length; i++) {
            long[] p = left.get(i);
            w[i] = p[0];
            f[i] = (int) p[1];
            t[i] = p[2] == Long.MAX_VALUE ? WHOLE : (int) p[2];
        }
        Edit rest = was.withRanges(w, f, t);
        edits.set(at, rest);
        undoBefore.clear();
        undoBefore.add(was);
        undoAfter = rest;
        reindex();
        finish();
        return true;
    }

    boolean canUndo() {
        return !undoBefore.isEmpty() || undoAfter != null;
    }

    /** What Undo would do, in words. */
    String undoText() {
        Edit e = undoAfter != null ? undoAfter : undoBefore.isEmpty() ? null : undoBefore.get(0);
        if (e == null) {
            return "";
        }
        String road = e.road.isEmpty() ? "unnamed road" : e.road;
        if (undoAfter == null) {
            return "Removed " + road;
        }
        return (undoBefore.isEmpty() ? "Added " : "Changed ") + road;
    }

    /** Puts back the state before the last change, by id. One level. */
    boolean undo() {
        if (!canUndo()) {
            return false;
        }
        if (undoAfter != null) {
            dropId(undoAfter.id);
        }
        for (Edit e : undoBefore) {
            dropId(e.id);
            edits.add(e);
        }
        sortById();
        undoBefore.clear();
        undoAfter = null;
        reindex();
        finish();
        return true;
    }

    private void dropId(int id) {
        for (int i = 0; i < edits.size(); i++) {
            if (edits.get(i).id == id) {
                edits.remove(i);
                return;
            }
        }
    }

    private int finish() {
        return save() ? OK : SAVE_FAILED;
    }

    /** Writes the file as described above. False if it could not be written; the old file is then still whole. */
    boolean save() {
        if (file == null) {
            return true;
        }
        saveFailed = true;
        File tmp = sibling(".tmp");
        try {
            File dir = file.getAbsoluteFile().getParentFile();
            if (dir != null && !dir.isDirectory() && !dir.mkdirs()) {
                return false;
            }
            StringBuilder body = new StringBuilder(HEADER).append('\n');
            for (Edit e : edits) {
                line(body, "E", e);
            }
            for (Edit e : undoBefore) {
                line(body, "B", e);
            }
            if (undoAfter != null) {
                line(body, "A", undoAfter);
            }
            CRC32 crc = new CRC32();
            crc.update(body.toString().getBytes(StandardCharsets.UTF_8));
            body.append(FOOTER).append('\t').append(edits.size()).append('\t').append(crc.getValue()).append('\n');
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
                out.flush();
                out.getFD().sync();
            }
            keepBackup();
            if (beforeRename != null) {
                beforeRename.run();
            }
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            damaged = false;
            saveFailed = false;
            return true;
        } catch (IOException | RuntimeException e) {
            tmp.delete();
            saveFailed = true;
            return false;
        }
    }

    /**
     * Copies the last good file to the backup. A damaged file is moved aside instead, so it never replaces the backup, and the
     * backup is held (marker file) until the owner settles it. While held no copy is made. The first damaged file kept stays.
     */
    private void keepBackup() throws IOException {
        if (!file.isFile()) {
            return;
        }
        if (damaged) {
            if (!dismissed && sibling(".bak").isFile()) {
                new FileOutputStream(sibling(".held")).close();
            }
            if (!sibling(".bad").exists()) {
                Files.move(file.toPath(), sibling(".bad").toPath());
            }
            return;
        }
        if (sibling(".held").exists()) {
            return;
        }
        Files.copy(file.toPath(), sibling(".bak").toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static void line(StringBuilder out, String kind, Edit e) {
        out.append(kind).append('\t').append(e.original).append('\t').append(e.limit).append('\t').append(e.date).append('\t');
        for (int i = 0; i < e.ways.length; i++) {
            out.append(i == 0 ? "" : ",").append(e.ways[i]);
            if (e.to[i] != WHOLE || e.from[i] != 0) {
                // "id:from-to" in metres along the way; "id:from-" runs to the way's end
                out.append(':').append(e.from[i]).append('-').append(e.to[i] == WHOLE ? "" : String.valueOf(e.to[i]));
            }
        }
        out.append('\t').append(e.road).append('\t').append(e.id).append('\t').append(e.time).append('\t').append(e.changed).append('\n');
    }
}
