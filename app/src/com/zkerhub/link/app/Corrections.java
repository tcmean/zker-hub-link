package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What the corrections screen asks of the map file and the edit store (DECISIONS S66, S68): the stretches under a tap, the
 * search by road name, the edit of a stretch and whether an old edit still matches the map. A stretch is the ways of one road
 * name and one limit joined end to end, an untagged one the part of its ways between two junctions (map redesign M5); on a file
 * without names (version 2) every way is a stretch of its own and search is off. An edit of a stretch is kept as the way ids and
 * the metres it covers on each. Pure Java, called from the one thread of the screen.
 */
final class Corrections {
    /** Search results are cut at this many, and {@link Search#more} says so. */
    static final int MAX_RESULTS = 100;
    /** How many records a tap reads before they are grouped into stretches. */
    private static final int NEAR_RECORDS = 256;

    /** How far a stretch edit's ends may lie from a stretch boundary of the map before the road counts as changed, in metres. */
    static final int ALIGN_M = 15;
    /** The text for a stretch with no limit tag (map redesign M5): Singapore uses the default, Malaysia shows nothing. */
    static final String NO_TAG_SG = "No limit tag (the app uses 50)";
    static final String NO_TAG_MY = "No limit tag (no limit shown)";

    /** An edit's ways are all in the map, only some of them are, or none is. */
    static final int INTACT = 0;
    static final int PARTLY_CHANGED = 1;
    static final int GONE = 2;

    /** One stretch of road. */
    static final class Stretch {
        /** The stretch id in the file, or -1 on a file without names. */
        final int id;
        /** The road name, or null for an unnamed way. */
        final String road;
        final int[] records;
        /** The OSM way ids, ascending; a way appears once for each separate range of it (a looped way can give two). */
        final long[] ways;
        /** The metres along each way that the stretch covers, parallel to ways: {@link EditStore#WHOLE} as the end for a whole way. */
        final int[] from;
        final int[] to;
        /** True for a Malaysian stretch (no class default applies). */
        final boolean malaysia;
        /** The limit in the map: 0 for a way with no tag. */
        final int original;
        /** How many of its records are school-zone pieces: they stay capped, the rest of the stretch takes the edit (S68). */
        final int zoneRecords;
        /** Every record is a school-zone piece, so there is nothing to edit. */
        final boolean zone;

        Stretch(int id, String road, int[] records, long[] ways, int[] from, int[] to, boolean malaysia, int original, int zoneRecords) {
            this.id = id;
            this.road = road;
            this.records = records;
            this.ways = ways;
            this.from = from;
            this.to = to;
            this.malaysia = malaysia;
            this.original = original;
            this.zoneRecords = zoneRecords;
            this.zone = zoneRecords == records.length;
        }

        /** The limit the drive uses for the map: the default 50 when a Singapore way has no tag. */
        int shown() {
            return Corrections.shown(original);
        }

        /** The words for the map limit: "No limit tag" and what the drive does, or the number. */
        String mapText() {
            return original == 0 ? (malaysia ? NO_TAG_MY : NO_TAG_SG) : shown() + " km/h";
        }
    }

    /** A stored map limit as the drive uses it: 0 (no tag) is the default 50. */
    static int shown(int stored) {
        return stored == 0 ? OsmLimits.DEFAULT_LIMIT_KMH : stored;
    }

    static final class Search {
        final List<Stretch> items;
        /** More stretches matched than are listed. */
        final boolean more;

        Search(List<Stretch> items, boolean more) {
            this.items = items;
            this.more = more;
        }
    }

    private final OsmLimits map;
    private final EditStore edits;
    private String[] folded;
    private int[] rank;

    Corrections(OsmLimits map, EditStore edits) {
        this.map = map;
        this.edits = edits;
    }

    EditStore edits() {
        return edits;
    }

    OsmLimits map() {
        return map;
    }

    /** The stretch a record belongs to. */
    Stretch stretchOf(int record) {
        int id = map.stretchOf(record);
        int[] records;
        if (id >= 0) {
            records = map.stretchRecords(id);
        } else {
            long way = map.wayOf(record);
            int first = map.recordOfWay(way);
            int last = first;
            while (last + 1 < map.recordCount() && map.wayOf(last + 1) == way) {
                last++;
            }
            records = new int[last - first + 1];
            for (int i = 0; i < records.length; i++) {
                records[i] = first + i;
            }
        }
        // One range per run of records that are side by side in the file: a looped way has its first and last records in one stretch
        // with the records of other stretches between, and the stretch covers only its own metres
        long[] ways = new long[records.length];
        int[] first = new int[records.length];
        int[] last = new int[records.length];
        int n = 0;
        int zoneRecords = 0;
        // The map limit is the road's own: a zone piece carries the zone cap instead
        int base = records[0];
        for (int r : records) {
            if (n == 0 || ways[n - 1] != map.wayOf(r) || last[n - 1] + 1 != r) {
                first[n] = r;
                ways[n++] = map.wayOf(r);
            }
            last[n - 1] = r;
            if (map.clipped(r)) {
                zoneRecords++;
            } else if (map.clipped(base)) {
                base = r;
            }
        }
        int[] from = new int[n];
        int[] to = new int[n];
        for (int i = 0; i < n; i++) {
            // The whole way only when the run holds every record of it, else the metres its records span
            boolean wholeWay = (first[i] == 0 || map.wayOf(first[i] - 1) != ways[i])
                    && (last[i] + 1 == map.recordCount() || map.wayOf(last[i] + 1) != ways[i]);
            from[i] = wholeWay ? 0 : map.startMetre(first[i]);
            to[i] = wholeWay ? EditStore.WHOLE : map.endMetre(last[i]);
        }
        return new Stretch(id, map.nameOf(records[0]), records, Arrays.copyOf(ways, n), from, to, map.malaysiaOf(base), map.limitOf(base), zoneRecords);
    }

    /** The stretches within {@code radiusM} of a point, nearest first, at most {@code max}: a tap on the map. */
    List<Stretch> at(double lat, double lon, double radiusM, int max) {
        return at(lat, lon, radiusM, max, true, new int[0]);
    }

    /**
     * As {@link #at(double, double, double, int)}, but only roads that are drawn count, and they count before the cap (M14): an untagged
     * road when the grey lines are shown or when one of its records is in {@code edited} (sorted record numbers, drawn at every zoom).
     */
    List<Stretch> at(double lat, double lon, double radiusM, int max, boolean greyShown, int[] edited) {
        List<Stretch> out = new ArrayList<>();
        List<Long> seen = new ArrayList<>();
        for (int r : map.near(lat, lon, radiusM, NEAR_RECORDS)) {
            Stretch s = stretchOf(r);
            if (!MapLayout.tappable(s.original, greyShown, anyIn(s.records, edited))) {
                continue;
            }
            // A stretch id means the file has names; without them the first record of the way stands for it
            Long key = s.id >= 0 ? (long) s.id : -1L - s.records[0];
            if (!seen.contains(key)) {
                seen.add(key);
                out.add(s);
                if (out.size() == max) {
                    break;
                }
            }
        }
        return out;
    }

    private static boolean anyIn(int[] records, int[] sorted) {
        for (int r : records) {
            if (Arrays.binarySearch(sorted, r) >= 0) {
                return true;
            }
        }
        return false;
    }

    boolean searchOn() {
        return map.hasNames() && map.nameCount() > 0;
    }

    private static String fold(String s) {
        return s.toLowerCase(Locale.ROOT);
    }

    private void prepare() {
        if (folded != null) {
            return;
        }
        int count = map.nameCount();
        folded = new String[count];
        Integer[] order = new Integer[count];
        for (int i = 0; i < count; i++) {
            folded[i] = fold(map.name(i));
            order[i] = i;
        }
        Arrays.sort(order, new java.util.Comparator<Integer>() {
            @Override
            public int compare(Integer a, Integer b) {
                int c = folded[a].compareTo(folded[b]);
                return c != 0 ? c : a - b;
            }
        });
        rank = new int[count];
        for (int i = 0; i < count; i++) {
            rank[order[i]] = i;
        }
    }

    /** Stretches whose road name holds every word of the query, in any case; sorted by name, cut at {@link #MAX_RESULTS}. */
    Search search(String query) {
        String q = query == null ? "" : fold(query).trim();
        if (!searchOn() || q.isEmpty()) {
            return new Search(new ArrayList<Stretch>(), false);
        }
        prepare();
        String[] words = q.split("\\s+");
        boolean[] match = new boolean[folded.length];
        for (int i = 0; i < folded.length; i++) {
            boolean all = true;
            for (String w : words) {
                all &= folded[i].contains(w);
            }
            match[i] = all;
        }
        boolean[] taken = new boolean[map.stretchCount()];
        long[] keys = new long[16];
        int n = 0;
        for (int r = 0; r < map.recordCount(); r++) {
            int name = map.nameIndexOf(r);
            int stretch = map.stretchOf(r);
            if (name < 0 || !match[name] || taken[stretch]) {
                continue;
            }
            taken[stretch] = true;
            if (n == keys.length) {
                keys = Arrays.copyOf(keys, n * 2);
            }
            keys[n++] = ((long) rank[name] << 32) | r;
        }
        Arrays.sort(keys, 0, n);
        List<Stretch> items = new ArrayList<>();
        for (int i = 0; i < n && i < MAX_RESULTS; i++) {
            items.add(stretchOf((int) keys[i]));
        }
        return new Search(items, n > MAX_RESULTS);
    }

    /**
     * Stores an edit of a stretch. A stretch that is only school-zone pieces is refused with {@link EditStore#ZONE}; in a mixed
     * stretch the zone pieces stay capped by {@link EditStore#applies} and the rest takes the edit.
     */
    int edit(Stretch s, int limit, int date) {
        if (s.zone) {
            return EditStore.ZONE;
        }
        // The edit shown is the stretch's own when its metres are exactly the stretch's: a new limit changes it, keeping its id and time; else a new edit is made
        EditStore.Edit shown = editOf(s);
        if (exact(s, shown)) {
            return edits.setLimit(shown, limit, date);
        }
        return edits.put(s.road, s.ways, s.from, s.to, s.original, limit, date);
    }

    /**
     * The edit the editor shows for a stretch, or null (map redesign M10): the narrowest edit that holds all of it (the later made one
     * of equal width; the edit of exactly this stretch is one), else the narrowest that overlaps it.
     */
    EditStore.Edit editOf(Stretch s) {
        return edits.shownFor(s.ways, s.from, s.to);
    }

    /** True when the edit is the stretch's own: the same ways and the same metres. */
    boolean exact(Stretch s, EditStore.Edit e) {
        return e != null && e.ownTo(s.ways, s.from, s.to);
    }

    /**
     * Removes the edit shown for a stretch: an edit of whole ways (the sheet says "Remove for the whole road") goes whole, and any
     * other edit loses only this stretch's metres, so what it covers on the other stretches stays (map redesign M9).
     */
    boolean remove(Stretch s, EditStore.Edit e) {
        if (e == null) {
            return false;
        }
        return wholeRoad(e) ? edits.remove(e) : edits.removeParts(e, s.ways, s.from, s.to);
    }

    /** True for an edit of whole ways: the kind made before stretches. */
    static boolean wholeRoad(EditStore.Edit e) {
        for (int i = 0; i < e.ways.length; i++) {
            if (e.to[i] != EditStore.WHOLE || e.from[i] != 0) {
                return false;
            }
        }
        return true;
    }

    /** The editor's line for an edit: the owner's own, the whole road's, or one that covers part of the road. */
    static String yoursText(EditStore.Edit e, boolean exact) {
        String who = exact ? "Yours" : wholeRoad(e) ? "Set for the whole road" : "Set on part of this road";
        return who + ": " + e.limit + " km/h, set " + dateText(e.changed);
    }

    /** The label of the button that removes the edit shown. */
    static String removeText(EditStore.Edit e, boolean exact) {
        return !exact && wholeRoad(e) ? "Remove for the whole road" : "Remove edit";
    }

    /** The label of the button that saves the pending limit for the stretch. */
    static String saveText(EditStore.Edit e, boolean exact) {
        return !exact && e != null && wholeRoad(e) ? "Change" : "Save";
    }

    /**
     * The first record of a way the map has as a road to edit, or -1: one with a limit, or an untagged stretch (map redesign M5).
     * A way the file holds only as the "no limit" remnant near a tagged road (S125d) counts as gone: it has no stretch to open.
     */
    static int limitRecord(OsmLimits map, long way) {
        for (int r = map.recordOfWay(way); r >= 0 && r < map.recordCount() && map.wayOf(r) == way; r++) {
            if (!map.noLimit(r) || map.editable(r)) {
                return r;
            }
        }
        return -1;
    }

    /** True when metre {@code m} of a way is a boundary of the map's records of it, within {@link #ALIGN_M}: the way is cut there. */
    private static boolean boundary(OsmLimits map, long way, int m) {
        int first = map.recordOfWay(way);
        if (m <= ALIGN_M) {
            return true;
        }
        for (int r = first; r >= 0 && r < map.recordCount() && map.wayOf(r) == way; r++) {
            if (Math.abs(map.endMetre(r) - m) <= ALIGN_M) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether the map still has what an edit covers (S66: after a data update some may be gone, or have no limit now). A whole-way
     * entry needs the way; a stretch entry needs the way too, long enough for its range and cut where the stretch was cut (map
     * redesign M5): a way that changed under it makes the edit partly changed, and the edit is never moved to a neighbour.
     */
    static int status(OsmLimits map, EditStore.Edit e) {
        int present = 0;
        for (int i = 0; i < e.ways.length; i++) {
            if (limitRecord(map, e.ways[i]) < 0) {
                continue;
            }
            if (e.to[i] == EditStore.WHOLE && e.from[i] == 0) {
                present++;
                continue;
            }
            int length = map.wayLengthM(e.ways[i]);
            // A range to the way's end still has its start checked
            boolean ok = e.from[i] <= length + ALIGN_M && boundary(map, e.ways[i], e.from[i])
                    && (e.to[i] == EditStore.WHOLE || e.to[i] <= length + ALIGN_M
                            && (Math.abs(length - e.to[i]) <= ALIGN_M || boundary(map, e.ways[i], e.to[i])));
            if (ok) {
                present++;
            } else {
                return PARTLY_CHANGED;
            }
        }
        return present == e.ways.length ? INTACT : present == 0 ? GONE : PARTLY_CHANGED;
    }

    /** The metres of a way the map has as a road to edit, or -1 when it has not got it. */
    static int lengthIn(OsmLimits map, long way) {
        return limitRecord(map, way) < 0 ? -1 : map.wayLengthM(way);
    }

    /**
     * Whether a way of {@code length} metres (-1: not there) still holds all of an edit's range, within {@link #ALIGN_M}: the rule of
     * the edit list (release-1-1-1 R19), where cut points that moved change nothing. {@link #status} is the older, stricter rule.
     */
    static boolean holds(int length, int from, int to) {
        if (length < 0) {
            return false;
        }
        if (to == EditStore.WHOLE) {
            return from <= 0 || from <= length + ALIGN_M;
        }
        return to <= length + ALIGN_M;
    }

    /** A record of the edit's first way that the map still has with a limit, or -1: where the map can centre on it. */
    static int recordOf(OsmLimits map, EditStore.Edit e) {
        for (int i = 0; i < e.ways.length; i++) {
            int r = limitRecord(map, e.ways[i]);
            if (r < 0) {
                continue;
            }
            if (e.to[i] == EditStore.WHOLE) {
                return r;
            }
            // The first record of the way that lies in the edit's range
            for (int k = r; k < map.recordCount() && map.wayOf(k) == e.ways[i]; k++) {
                if (e.overlaps(i, map.startMetre(k), map.endMetre(k))) {
                    return k;
                }
            }
        }
        return -1;
    }

    /** Every record of some way ids that the map has: the lines to draw for an edit. */
    int[] recordsOf(long[] ways) {
        int[] out = new int[ways.length];
        int n = 0;
        for (long w : ways) {
            for (int r = map.recordOfWay(w); r >= 0 && r < map.recordCount() && map.wayOf(r) == w; r++) {
                if (n == out.length) {
                    out = Arrays.copyOf(out, n * 2);
                }
                out[n++] = r;
            }
        }
        return Arrays.copyOf(out, n);
    }

    /** Every record of the parts of ways that edits cover: the lines to draw for the edits. */
    int[] recordsOf(List<EditStore.Edit> list) {
        int[] out = new int[16];
        int n = 0;
        for (EditStore.Edit e : list) {
            for (int i = 0; i < e.ways.length; i++) {
                for (int r = map.recordOfWay(e.ways[i]); r >= 0 && r < map.recordCount() && map.wayOf(r) == e.ways[i]; r++) {
                    if (e.to[i] != EditStore.WHOLE && !e.overlaps(i, map.startMetre(r), map.endMetre(r))) {
                        continue;
                    }
                    if (n == out.length) {
                        out = Arrays.copyOf(out, n * 2);
                    }
                    out[n++] = r;
                }
            }
        }
        return Arrays.copyOf(out, n);
    }

    /** The length of a stretch in metres. */
    int lengthM(Stretch s) {
        double total = 0;
        for (int r : s.records) {
            for (int i = 1; i < map.nodesOf(r); i++) {
                double lat = map.latOf(r, i) * 1e-6;
                double dy = (map.latOf(r, i) - map.latOf(r, i - 1)) * 1e-6 * METRES_PER_DEGREE;
                double dx = (map.lonOf(r, i) - map.lonOf(r, i - 1)) * 1e-6 * METRES_PER_DEGREE * Math.cos(Math.toRadians(lat));
                total += Math.sqrt(dx * dx + dy * dy);
            }
        }
        return (int) Math.round(total);
    }

    private static final double METRES_PER_DEGREE = 111195;

    /** 20261104 as "2026-11-04"; anything else is shown as it is. */
    static String dateText(int yyyymmdd) {
        String d = String.valueOf(yyyymmdd);
        return d.length() == 8 ? d.substring(0, 4) + "-" + d.substring(4, 6) + "-" + d.substring(6) : d;
    }

    /** yyyymmdd of a time in UTC milliseconds, by plain day arithmetic (days since 1970 to a civil date). */
    static int yyyymmdd(long epochMillis) {
        long z = Math.floorDiv(epochMillis, 86400000L) + 719468;
        long era = Math.floorDiv(z, 146097L);
        long doe = z - era * 146097;
        long yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        long doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        long mp = (5 * doy + 2) / 153;
        long day = doy - (153 * mp + 2) / 5 + 1;
        long month = mp < 10 ? mp + 3 : mp - 9;
        long year = yoe + era * 400 + (month <= 2 ? 1 : 0);
        return (int) (year * 10000 + month * 100 + day);
    }
}
