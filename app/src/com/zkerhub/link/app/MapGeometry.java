package com.zkerhub.link.app;

import java.util.Arrays;

/**
 * The roads of limits.bin as lines for the corrections map (DECISIONS S66). It is built once, from the whole file, into
 * float arrays: one array of line segments (x1, y1, x2, y2 in metres east and north of the middle of the data) for each
 * limit colour at each level of detail. Consecutive ways of one colour that meet end to end are first joined into one road,
 * and a coarser level keeps fewer nodes of it and leaves out the shortest roads, measured on the whole road, so a long road
 * never breaks into dashes. Each level also has thinner tiers (only the longer roads), which a frame over its budget steps to
 * without changing the level. Drawing is one call per colour and makes no objects. Each colour's segments are sorted into a grid of square cells, so a frame can
 * draw only the cells on the screen. Pure Java: the view and the thread that builds it are elsewhere.
 */
final class MapGeometry {
    static final int BUCKETS = Theme.MAP_BUCKETS;
    /** The colour group of the untagged roads (the grey layer): drawn by {@link #drawGreyWithin}, under a budget of its own, and only from the zoom threshold. */
    static final int GREY = 0;
    /** Nodes closer than this to the last kept one are dropped, per level (metres). */
    private static final double[] TOLERANCE_M = {0, 25, 100, 200, 500, 1200};
    /** Roads (joined ways) shorter than this are left out, per level (metres). */
    private static final double[] MIN_LENGTH_M = {0, 40, 100, 200, 800, 3000};
    /** The thinner tiers of every level: tier 0 is the level; each tier after it keeps only roads 1.6 times as long and drops more nodes. */
    static final int TIERS = 9;
    /** The side of a grid cell, per level (metres). */
    private static final double[] CELL_M = {1500, 3000, 12000, 24000, 60000, 120000};
    /** No segment is longer than this, per level (metres): a longer one is cut into pieces, so a frame knows how far back to look. */
    private static final double[] PIECE_M = {500, 1000, 2500, 5000, 12000, 25000};
    private static final double M_PER_DEG = 111195;
    private static final double MICRO = 1e-6;

    /** Receives the lines of one colour: the first {@code count} floats of {@code pts}, four to a segment. */
    interface Sink {
        void lines(int bucket, float[] pts, int count);
    }

    /** Called with the finished geometry, or null if it could not be built. */
    interface Done {
        void ready(MapGeometry g);
    }

    private final OsmLimits map;
    /** Per layer (level * TIERS + tier) and colour. */
    private final float[][][] lines;
    /** Per layer and colour: sorted non-empty cell keys (row * cols + col) and where each cell's segments start in {@code lines} (sparse grid, saves ~55-70 MB on large states). */
    private final int[][][] cellKeys;
    private final int[][][] cellStart;
    /** Per layer: the grid's size in cells. */
    private final int[] columns = new int[CELL_M.length * TIERS];
    private final int[] rows = new int[CELL_M.length * TIERS];
    /** Per colour, the segments of the cells a frame draws, gathered here; grows to the largest frame and is kept. */
    private final float[][] gathered = new float[Theme.MAP_BUCKETS][];
    private final int[] gatheredCount = new int[Theme.MAP_BUCKETS];
    private int lastDrawn;
    private int lastTier;
    private int lastGreyDrawn;
    private int lastGreyTier;
    /** The tier the last frame drew, per level: a frame starts from it, so the road set does not flicker while panning. One for the tagged roads, one for the grey layer. */
    private final int[] heldTier = new int[CELL_M.length];
    private final int[] heldGreyTier = new int[CELL_M.length];
    private final double latRef;
    private final double lonRef;
    private final double mPerLon;
    private final float minX;
    private final float maxX;
    private final float minY;
    private final float maxY;
    /** The box a view fits: every drawn road, tagged or untagged (map redesign M5). */
    private final float fitMinX;
    private final float fitMaxX;
    private final float fitMinY;
    private final float fitMaxY;

    private MapGeometry(OsmLimits map) {
        this.map = map;
        int fitMinLat = Integer.MAX_VALUE;
        int fitMaxLat = Integer.MIN_VALUE;
        int fitMinLon = Integer.MAX_VALUE;
        int fitMaxLon = Integer.MIN_VALUE;
        for (int r = 0; r < map.recordCount(); r++) {
            if (!drawn(r)) {
                continue;
            }
            for (int i = 0; i < map.nodesOf(r); i++) {
                fitMinLat = Math.min(fitMinLat, map.latOf(r, i));
                fitMaxLat = Math.max(fitMaxLat, map.latOf(r, i));
                fitMinLon = Math.min(fitMinLon, map.lonOf(r, i));
                fitMaxLon = Math.max(fitMaxLon, map.lonOf(r, i));
            }
        }
        boolean none = fitMinLat > fitMaxLat;
        latRef = none ? 0 : (fitMinLat + (long) fitMaxLat) / 2.0 * MICRO;
        lonRef = none ? 0 : (fitMinLon + (long) fitMaxLon) / 2.0 * MICRO;
        mPerLon = M_PER_DEG * Math.cos(Math.toRadians(latRef));
        fitMinX = none ? 0 : (float) xOf(fitMinLon * MICRO);
        fitMaxX = none ? 0 : (float) xOf(fitMaxLon * MICRO);
        fitMinY = none ? 0 : (float) yOf(fitMinLat * MICRO);
        fitMaxY = none ? 0 : (float) yOf(fitMaxLat * MICRO);
        minX = fitMinX;
        maxX = fitMaxX;
        minY = fitMinY;
        maxY = fitMaxY;
        lines = new float[TOLERANCE_M.length * TIERS][BUCKETS][];
        cellKeys = new int[TOLERANCE_M.length * TIERS][BUCKETS][];
        cellStart = new int[TOLERANCE_M.length * TIERS][BUCKETS][];
        Chains chains = join();
        for (int level = 0; level < TOLERANCE_M.length; level++) {
            for (int t = 0; t < TIERS; t++) {
                columns[level * TIERS + t] = (int) ((maxX - minX) / cellOf(level, t)) + 1;
                rows[level * TIERS + t] = (int) ((maxY - minY) / cellOf(level, t)) + 1;
            }
            buildLevel(level, chains);
        }
        for (int b = 0; b < BUCKETS; b++) {
            gathered[b] = new float[0];
        }
    }

    /** Builds the geometry on the calling thread. The screen uses {@link #buildAsync}. */
    static MapGeometry build(OsmLimits map) {
        return new MapGeometry(map);
    }

    /** Builds it on a thread of its own and hands it to {@code done} from that thread, once. */
    static void buildAsync(final OsmLimits map, final Done done) {
        start(new Runnable() {
            @Override
            public void run() {
                MapGeometry g = null;
                try {
                    g = new MapGeometry(map);
                } catch (RuntimeException | OutOfMemoryError e) {
                    g = null;
                }
                done.ready(g);
            }
        });
    }

    /** Where the map file comes from. */
    interface Source {
        /** The parsed file, or null if it cannot be read. */
        OsmLimits open();
    }

    /** Called with the map and its geometry, both null if the file could not be read. */
    interface Loaded {
        void ready(OsmLimits map, MapGeometry g);
    }

    /** Why a load gave nothing: the file is missing or damaged, or the device ran out of memory reading or building it. */
    static final int LOADED = 0;
    static final int UNREADABLE = 1;
    static final int MEMORY = 2;

    /** Called with the map, its geometry and {@link #LOADED}, or both null and the reason. */
    interface Outcome {
        void ready(OsmLimits map, MapGeometry g, int status);
    }

    /** Reads the file and builds the geometry on a thread of its own, then calls {@code done} from that thread, once. */
    static void loadAsync(final Source source, final Loaded done) {
        loadAsync(source, new Outcome() {
            @Override
            public void ready(OsmLimits map, MapGeometry g, int status) {
                done.ready(map, g);
            }
        });
    }

    /** As {@link #loadAsync(Source, Loaded)}, saying why when there is nothing: an out-of-memory is not a damaged file. */
    static void loadAsync(final Source source, final Outcome done) {
        start(new Runnable() {
            @Override
            public void run() {
                OsmLimits map = null;
                MapGeometry g = null;
                int status = UNREADABLE;
                try {
                    map = source.open();
                    g = map == null ? null : new MapGeometry(map);
                    status = g == null ? UNREADABLE : LOADED;
                } catch (OutOfMemoryError e) {
                    g = null;
                    status = MEMORY;
                } catch (RuntimeException e) {
                    g = null;
                }
                done.ready(g == null ? null : map, g, status);
            }
        });
    }

    private static void start(Runnable work) {
        Thread t = new Thread(work);
        t.setDaemon(true);
        t.start();
    }

    /** The box round some segments: minX, minY, maxX, maxY; all 0 for none. */
    static double[] bounds(float[] segments) {
        double[] box = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int i = 0; i + 1 < segments.length; i += 2) {
            box[0] = Math.min(box[0], segments[i]);
            box[1] = Math.min(box[1], segments[i + 1]);
            box[2] = Math.max(box[2], segments[i]);
            box[3] = Math.max(box[3], segments[i + 1]);
        }
        return segments.length == 0 ? new double[4] : box;
    }

    /** The colour group of a limit: no tag, 30 and below, 40, 50, 60, 70, 80, 90 and above. */
    static int bucket(int limit) {
        if (limit <= 0) {
            return 0;
        }
        int step = limit <= 30 ? 1 : limit <= 40 ? 2 : limit <= 50 ? 3 : limit <= 60 ? 4 : limit <= 70 ? 5 : limit <= 80 ? 6 : 7;
        return Math.min(step, BUCKETS - 1);
    }

    /** True for a record the map draws: any with a limit, and an untagged road of the grey layer (not the remnant beside a tagged road, S125d). */
    private boolean drawn(int record) {
        return !map.noLimit(record) || map.editable(record);
    }

    int levels() {
        return TOLERANCE_M.length;
    }

    float width() {
        return fitMaxX - fitMinX;
    }

    float height() {
        return fitMaxY - fitMinY;
    }

    float minX() {
        return fitMinX;
    }

    float minY() {
        return fitMinY;
    }

    double xOf(double lon) {
        return (lon - lonRef) * mPerLon;
    }

    double yOf(double lat) {
        return (lat - latRef) * M_PER_DEG;
    }

    double lonOf(double x) {
        return lonRef + x / mPerLon;
    }

    double latOf(double y) {
        return latRef + y / M_PER_DEG;
    }

    /** The number of line segments at a level. */
    int segments(int level) {
        return segments(level, 0);
    }

    /** The number of line segments at a tier of a level. */
    int segments(int level, int tier) {
        int total = 0;
        for (float[] a : lines[level * TIERS + tier]) {
            total += a.length / 4;
        }
        return total;
    }

    /** Hands the lines of every colour that has any at this level to the sink; returns how many calls that made. */
    int draw(int level, Sink sink) {
        int calls = 0;
        float[][] at = lines[level * TIERS];
        for (int b = 0; b < at.length; b++) {
            if (at[b].length > 0) {
                sink.lines(b, at[b], at[b].length);
                calls++;
            }
        }
        return calls;
    }

    /**
     * As {@link #draw(int, Sink)}, but only the segments in the grid cells that meet the box (minX, minY, maxX, maxY in metres):
     * exactly the segments that meet the box. Allocates only when a frame needs more room than
     * any before it.
     */
    int draw(int level, double fromX, double fromY, double toX, double toY, Sink sink) {
        gather(level, 0, fromX, fromY, toX, toY);
        return hand(sink);
    }

    /**
     * As {@link #draw(int, double, double, double, double, Sink)} at {@code level} (the one the zoom asks for, which is never
     * changed here), but over {@code budget} segments the frame goes to a thinner tier of the level, which leaves out the shortest
     * roads, and the thinnest is drawn whatever it holds. The tier of the last frame is the start, and it goes back to a fuller
     * one only when that fits with room to spare, so panning does not flicker. {@link #lastTier()} is the tier drawn and
     * {@link #lastDrawn()} its segment count.
     */
    int drawWithin(int level, int budget, double fromX, double fromY, double toX, double toY, Sink sink) {
        int tier = within(level, budget, fromX, fromY, toX, toY, heldTier, 1, BUCKETS);
        lastTier = tier;
        lastDrawn = drawnIn(1, BUCKETS);
        hand(sink, 1, BUCKETS);
        return level;
    }

    /**
     * The grey layer of the untagged roads, drawn the same way as {@link #drawWithin} but over a budget of its own and its own
     * thin tiers: the tagged roads are never thinned for it, nor it for them (M5).
     */
    int drawGreyWithin(int level, int budget, double fromX, double fromY, double toX, double toY, Sink sink) {
        int tier = within(level, budget, fromX, fromY, toX, toY, heldGreyTier, GREY, GREY + 1);
        lastGreyTier = tier;
        lastGreyDrawn = drawnIn(GREY, GREY + 1);
        hand(sink, GREY, GREY + 1);
        return level;
    }

    /** The tier a frame of the colours {@code from} to {@code to} (exclusive) goes down to, to fit the budget; the colours' segments are gathered at it. */
    private int within(int level, int budget, double fromX, double fromY, double toX, double toY, int[] held, int from, int to) {
        int top = TIERS - 1;
        int tier = Math.min(held[level], top);
        gather(level, tier, fromX, fromY, toX, toY, from, to);
        boolean stepped = false;
        while (drawnIn(from, to) > budget && tier < top) {
            gather(level, ++tier, fromX, fromY, toX, toY, from, to);
            stepped = true;
        }
        while (!stepped && tier > 0) {
            gather(level, tier - 1, fromX, fromY, toX, toY, from, to);
            if (drawnIn(from, to) > budget * 0.9) {
                gather(level, tier, fromX, fromY, toX, toY, from, to);
                break;
            }
            tier--;
        }
        held[level] = tier;
        return tier;
    }

    /** The segments the last gather of the colours {@code from} to {@code to} (exclusive) holds. */
    private int drawnIn(int from, int to) {
        int total = 0;
        for (int b = from; b < to; b++) {
            total += gatheredCount[b] / 4;
        }
        return total;
    }

    /** Forgets the tiers of the last frames, for a frame that has nothing to do with them. */
    void resetTiers() {
        Arrays.fill(heldTier, 0);
        Arrays.fill(heldGreyTier, 0);
    }

    /** The tier the last {@link #drawWithin} drew: 0 is every road of the level. */
    int lastTier() {
        return lastTier;
    }

    /** How many segments the last draw handed to its sink. */
    int lastDrawn() {
        return lastDrawn;
    }

    /** The tier the last {@link #drawGreyWithin} drew, and its segment count. */
    int lastGreyTier() {
        return lastGreyTier;
    }

    int lastGreyDrawn() {
        return lastGreyDrawn;
    }

    /** Gathers, per colour, the segments that meet the box and sit in the cells near it; the rest of the cells' segments stay out. */
    private void gather(int level, int tier, double fromX, double fromY, double toX, double toY) {
        gather(level, tier, fromX, fromY, toX, toY, 0, BUCKETS);
        lastDrawn = drawnIn(0, BUCKETS);
    }

    /** As above for the colours {@code first} to {@code last} (exclusive) only; the other colours' gathered segments are left as they are. */
    private void gather(int level, int tier, double fromX, double fromY, double toX, double toY, int first, int last) {
        int layer = level * TIERS + tier;
        double cell = cellOf(level, tier);
        // A segment is in the cell of its lower left corner and is no longer than a piece, so it can start a piece before the box
        double reach = PIECE_M[level];
        int c0 = Math.max(0, (int) Math.floor((fromX - reach - minX) / cell));
        int c1 = Math.min(columns[layer] - 1, (int) Math.floor((toX - minX) / cell));
        int r0 = Math.max(0, (int) Math.floor((fromY - reach - minY) / cell));
        int r1 = Math.min(rows[layer] - 1, (int) Math.floor((toY - minY) / cell));
        int cols = columns[layer];
        for (int b = first; b < last; b++) {
            int[] keys = cellKeys[layer][b];
            int[] start = cellStart[layer][b];
            float[] src = lines[layer][b];
            if (keys.length == 0 || c0 > c1 || r0 > r1) {
                gatheredCount[b] = 0;
                continue;
            }
            int count = 0;
            for (int r = r0; r <= r1; r++) {
                int lo = r * cols + c0;
                int hi = r * cols + c1;
                int k0 = lowerBound(keys, lo);
                if (k0 < keys.length && keys[k0] <= hi) {
                    int k1 = upperBound(keys, hi, k0);
                    count += start[k1] - start[k0];
                }
            }
            gatheredCount[b] = 0;
            if (count == 0) {
                continue;
            }
            if (gathered[b].length < count * 4) {
                gathered[b] = new float[count * 5];
            }
            float[] out = gathered[b];
            int at = 0;
            for (int r = r0; r <= r1; r++) {
                int lo = r * cols + c0;
                int hi = r * cols + c1;
                int k0 = lowerBound(keys, lo);
                if (k0 >= keys.length || keys[k0] > hi) {
                    continue;
                }
                int k1 = upperBound(keys, hi, k0);
                int from = start[k0];
                int to = start[k1];
                for (int i = from * 4; i < to * 4; i += 4) {
                    float x1 = src[i];
                    float y1 = src[i + 1];
                    float x2 = src[i + 2];
                    float y2 = src[i + 3];
                    if (Math.max(x1, x2) < fromX || Math.min(x1, x2) > toX || Math.max(y1, y2) < fromY || Math.min(y1, y2) > toY) {
                        continue;
                    }
                    out[at++] = x1;
                    out[at++] = y1;
                    out[at++] = x2;
                    out[at++] = y2;
                }
            }
            gatheredCount[b] = at;
        }
    }

    private static int lowerBound(int[] a, int target) {
        int lo = 0;
        int hi = a.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (a[mid] < target) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    private static int upperBound(int[] a, int target, int from) {
        int lo = from;
        int hi = a.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (a[mid] <= target) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    private int hand(Sink sink) {
        return hand(sink, 0, BUCKETS);
    }

    private int hand(Sink sink, int first, int last) {
        int calls = 0;
        for (int b = first; b < last; b++) {
            if (gatheredCount[b] > 0) {
                sink.lines(b, gathered[b], gatheredCount[b]);
                calls++;
            }
        }
        return calls;
    }

    /** The segments of some records at full detail, for the selection and the edits drawn over the map. */
    float[] segmentsOf(int[] records) {
        float[] out = new float[16];
        int n = 0;
        for (int r : records) {
            for (int i = 1; i < map.nodesOf(r); i++) {
                if (n + 4 > out.length) {
                    out = Arrays.copyOf(out, out.length * 2);
                }
                out[n++] = (float) xOf(map.lonOf(r, i - 1) * MICRO);
                out[n++] = (float) yOf(map.latOf(r, i - 1) * MICRO);
                out[n++] = (float) xOf(map.lonOf(r, i) * MICRO);
                out[n++] = (float) yOf(map.latOf(r, i) * MICRO);
            }
        }
        return Arrays.copyOf(out, n);
    }

    /** Ways of one colour joined end to end: the nodes of every road (x, y in metres) one after the other, and where each starts. */
    private static final class Chains {
        float[] pts = new float[1 << 16];
        int used;
        int[] start = new int[1 << 12];
        int[] colour = new int[1 << 12];
        int count;
        /** Each road's length along its nodes (metres). */
        float[] length = new float[0];

        void begin(int b) {
            if (count + 2 > start.length) {
                start = Arrays.copyOf(start, start.length * 2);
                colour = Arrays.copyOf(colour, colour.length * 2);
            }
            start[count] = used;
            colour[count] = b;
            count++;
            start[count] = used;
        }

        void add(float x, float y) {
            if (used + 2 > pts.length) {
                pts = Arrays.copyOf(pts, pts.length * 2);
            }
            pts[used++] = x;
            pts[used++] = y;
            start[count] = used;
        }
    }

    private int endLat(int entry) {
        int r = entry >> 1;
        return map.latOf(r, (entry & 1) == 0 ? 0 : map.nodesOf(r) - 1);
    }

    private int endLon(int entry) {
        int r = entry >> 1;
        return map.lonOf(r, (entry & 1) == 0 ? 0 : map.nodesOf(r) - 1);
    }

    private static int slot(int lat, int lon, int mask) {
        int h = lat * 31 + lon;
        h ^= h >>> 15;
        h *= 40503;
        h ^= h >>> 13;
        return h & mask;
    }

    /**
     * The one way of the same colour that meets the end {@code entry} (way * 2 + end) and no other, or -1 where the end meets
     * none, a junction of several, or itself.
     */
    private int partner(int entry, int[] head, int[] next, int mask) {
        int lat = endLat(entry);
        int lon = endLon(entry);
        int colour = bucket(map.limitOf(entry >> 1));
        int found = -1;
        for (int e = head[slot(lat, lon, mask)]; e >= 0; e = next[e]) {
            if (e != entry && endLat(e) == lat && endLon(e) == lon && bucket(map.limitOf(e >> 1)) == colour) {
                if (found >= 0 || (e >> 1) == (entry >> 1)) {
                    return -1;
                }
                found = e;
            }
        }
        return found;
    }

    /** Joins the ways of every colour that meet end to end, and only two at a meeting, into roads. */
    private Chains join() {
        int n = map.recordCount();
        int size = Integer.highestOneBit(Math.max(16, n * 2)) * 2;
        int mask = size - 1;
        int[] head = new int[size];
        Arrays.fill(head, -1);
        int[] next = new int[n * 2];
        for (int r = 0; r < n; r++) {
            if (!drawn(r)) {
                continue;
            }
            for (int end = 0; end < 2; end++) {
                int e = r * 2 + end;
                int h = slot(endLat(e), endLon(e), mask);
                next[e] = head[h];
                head[h] = e;
            }
        }
        Chains chains = new Chains();
        boolean[] done = new boolean[n];
        for (int r = 0; r < n; r++) {
            if (!drawn(r) || done[r]) {
                continue;
            }
            // Back to the first way of the road (a ring comes round to where it began), then forward along it
            int cur = r;
            int from = 0;
            for (int guard = 0; guard < n; guard++) {
                int p = partner(cur * 2 + from, head, next, mask);
                if (p < 0 || (p >> 1) == r) {
                    break;
                }
                cur = p >> 1;
                from = 1 - (p & 1);
            }
            chains.begin(bucket(map.limitOf(r)));
            boolean first = true;
            while (true) {
                done[cur] = true;
                int nodes = map.nodesOf(cur);
                for (int k = first ? 0 : 1; k < nodes; k++) {
                    int i = from == 0 ? k : nodes - 1 - k;
                    chains.add((float) xOf(map.lonOf(cur, i) * MICRO), (float) yOf(map.latOf(cur, i) * MICRO));
                }
                first = false;
                int p = partner(cur * 2 + 1 - from, head, next, mask);
                if (p < 0 || done[p >> 1]) {
                    break;
                }
                cur = p >> 1;
                from = p & 1;
            }
        }
        chains.length = new float[chains.count];
        for (int c = 0; c < chains.count; c++) {
            double length = 0;
            for (int i = chains.start[c] + 2; i < chains.start[c + 1]; i += 2) {
                length += Math.hypot(chains.pts[i] - chains.pts[i - 2], chains.pts[i + 1] - chains.pts[i - 1]);
            }
            chains.length[c] = (float) length;
        }
        return chains;
    }

    /** The shortest road a tier of a level keeps (metres). The finest level, which keeps every node, starts its thin tiers higher up, to keep them small. */
    private static double minLength(int level, int tier) {
        return tier == 0 ? MIN_LENGTH_M[level] : Math.max(MIN_LENGTH_M[level], 60) * Math.pow(1.6, level == 0 ? tier * 2 + 2 : tier);
    }

    private void buildLevel(int level, Chains chains) {
        float[] kept = new float[64];
        for (int t = 0; t < TIERS; t++) {
            float[][] data = new float[BUCKETS][1024];
            int[] used = new int[BUCKETS];
            double minLength = minLength(level, t);
            // A thinner tier also drops more nodes
            double tolerance = level == 0 ? 10 * t : TOLERANCE_M[level] * (1 + 0.5 * t);
            double tolerance2 = tolerance * tolerance;
            for (int c = 0; c < chains.count; c++) {
                if (chains.length[c] < minLength) {
                    continue;
                }
                int from = chains.start[c];
                int count = (chains.start[c + 1] - from) / 2;
                if (kept.length < count * 2) {
                    kept = new float[count * 2];
                }
                int k = 0;
                double length = 0;
                double lastX = 0;
                double lastY = 0;
                for (int i = 0; i < count; i++) {
                    double x = chains.pts[from + i * 2];
                    double y = chains.pts[from + i * 2 + 1];
                    boolean end = i == count - 1;
                    if (i > 0) {
                        double dx = x - lastX;
                        double dy = y - lastY;
                        if (!end && dx * dx + dy * dy < tolerance2) {
                            continue;
                        }
                        length += Math.sqrt(dx * dx + dy * dy);
                    }
                    kept[k++] = (float) x;
                    kept[k++] = (float) y;
                    lastX = x;
                    lastY = y;
                }
                if (k < 4 || length < minLength) {
                    continue;
                }
                int b = chains.colour[c];
                for (int i = 2; i < k; i += 2) {
                    // A segment longer than a piece is cut into pieces no longer than one
                    int pieces = (int) Math.ceil(Math.max(Math.abs(kept[i] - kept[i - 2]), Math.abs(kept[i + 1] - kept[i - 1])) / PIECE_M[level]);
                    pieces = Math.max(1, pieces);
                    if (used[b] + pieces * 4 > data[b].length) {
                        data[b] = Arrays.copyOf(data[b], Math.max(used[b] + pieces * 4, data[b].length * 2));
                    }
                    for (int p = 0; p < pieces; p++) {
                        float t0 = p / (float) pieces;
                        float t1 = (p + 1) / (float) pieces;
                        data[b][used[b]++] = kept[i - 2] + (kept[i] - kept[i - 2]) * t0;
                        data[b][used[b]++] = kept[i - 1] + (kept[i + 1] - kept[i - 1]) * t0;
                        data[b][used[b]++] = p == pieces - 1 ? kept[i] : kept[i - 2] + (kept[i] - kept[i - 2]) * t1;
                        data[b][used[b]++] = p == pieces - 1 ? kept[i + 1] : kept[i - 1] + (kept[i + 1] - kept[i - 1]) * t1;
                    }
                }
            }
            for (int b = 0; b < BUCKETS; b++) {
                sortIntoCells(level, t, b, Arrays.copyOf(data[b], used[b]));
            }
        }
    }

    /** The grid cell of a segment: row by row, from its lower left corner. */
    private int cellOf(int layer, double cell, float[] s, int i) {
        int c = (int) ((Math.min(s[i], s[i + 2]) - minX) / cell);
        int r = (int) ((Math.min(s[i + 1], s[i + 3]) - minY) / cell);
        return Math.min(r, rows[layer] - 1) * columns[layer] + Math.min(c, columns[layer] - 1);
    }

    /** The side of a grid cell at a tier of a level (metres): the thinner tiers hold few segments, so their cells are big. */
    private static double cellOf(int level, int tier) {
        return tier == 0 ? CELL_M[level] : CELL_M[level] * 8;
    }

    /** Puts the segments of one colour at one level in sparse cell order and keeps only non-empty cell keys and starts. */
    private void sortIntoCells(int level, int tier, int bucket, float[] segments) {
        int layer = level * TIERS + tier;
        int m = segments.length / 4;
        if (m == 0) {
            lines[layer][bucket] = segments;
            cellKeys[layer][bucket] = new int[0];
            cellStart[layer][bucket] = new int[] {0};
            return;
        }
        double cell = cellOf(level, tier);
        long[] keyIdx = new long[m];
        for (int i = 0; i < m; i++) {
            int key = cellOf(layer, cell, segments, i * 4);
            keyIdx[i] = (((long) key) << 32) | (long) i;
        }
        Arrays.sort(keyIdx);
        int distinct = 1;
        int prevKey = (int) (keyIdx[0] >>> 32);
        for (int i = 1; i < m; i++) {
            int key = (int) (keyIdx[i] >>> 32);
            if (key != prevKey) {
                distinct++;
                prevKey = key;
            }
        }
        int[] keys = new int[distinct];
        int[] start = new int[distinct + 1];
        float[] sorted = new float[segments.length];
        int k = 0;
        prevKey = (int) (keyIdx[0] >>> 32);
        keys[0] = prevKey;
        start[0] = 0;
        for (int i = 0; i < m; i++) {
            int key = (int) (keyIdx[i] >>> 32);
            if (key != prevKey) {
                k++;
                keys[k] = key;
                start[k] = i;
                prevKey = key;
            }
            int srcAt = ((int) keyIdx[i]) * 4;
            int dstAt = i * 4;
            sorted[dstAt] = segments[srcAt];
            sorted[dstAt + 1] = segments[srcAt + 1];
            sorted[dstAt + 2] = segments[srcAt + 2];
            sorted[dstAt + 3] = segments[srcAt + 3];
        }
        start[distinct] = m;
        lines[layer][bucket] = sorted;
        cellKeys[layer][bucket] = keys;
        cellStart[layer][bucket] = start;
    }
}
