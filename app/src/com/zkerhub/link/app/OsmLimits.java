package com.zkerhub.link.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.zip.CRC32;

/**
 * Offline speed limits from OpenStreetMap roads (limits.bin, format version 4, built by tools/osm-limits): Singapore and
 * Peninsular Malaysia in one file. A file with flags bit 1 (map redesign M5) also names the untagged ways and cuts them into
 * stretches at their junctions, so an untagged road can be tapped, edited and found. Pure Java: it knows nothing of Android, the network or the car. Map data (c)
 * OpenStreetMap contributors, ODbL.
 *
 * <p>Not thread safe: {@link #lookup} keeps the previous way for hysteresis, so call it from one thread.
 */
public final class OsmLimits {
    /** The limit the LTA applies where a Singapore road carries no tag. A Malaysian road never gets it (DECISIONS S125a). */
    public static final int DEFAULT_LIMIT_KMH = 50;
    /** The search circle is max(this, accuracy), with accuracy capped at {@link #MAX_RADIUS_M}. */
    public static final double MIN_RADIUS_M = 20;
    public static final double MAX_RADIUS_M = 200;
    /** The widest circle {@link #near} reads, so a tap can never scan the island. */
    private static final double MAX_NEAR_M = 20000;

    private static final int HEADER_BYTES = 48;
    private static final int VERSION = 4;
    private static final int FLAG_NAMES = 1;
    /** Flags bit 1: the "no limit" records are named and in stretches, and untagged ways are cut at junctions. */
    private static final int FLAG_UNTAGGED = 2;
    /** Added to the oneway byte of a Malaysian record. */
    private static final int MALAYSIA = 4;
    private static final double M_PER_DEG = 111195;
    private static final double TIE_M = 10;
    private static final double ALIGNED_DEG = 45;
    private static final double SWITCH_NEARER_M = 5;
    private static final double SWITCH_BEARING_DEG = 60;
    private static final double WRONG_WAY_DEG = 90;
    private static final int MAX_RECORDS = 2000;
    private static final int MAX_CANDIDATES = 1024;

    /** One answer. {@code distanceM} is from the position to the matched road segment. */
    public static final class Result {
        public final int limitKmh;
        public final boolean isDefault;
        /** True when the way is in Malaysia. Such a result always has a tagged limit, never the class default. */
        public final boolean malaysia;
        public final long wayId;
        public final double distanceM;
        /** The record (a way, or a piece of one cut at a school zone or a junction) that matched. */
        public final int record;
        /**
         * True for an untagged Malaysian road ("no limit" record) from {@link #lookup(double, double, double, double, boolean)}: it
         * has no limit of its own, so {@link #limitKmh} is 0, and only an edit of the owner gives it one.
         */
        public final boolean untagged;
        /** Metres from the start of the matched record to the nearest point of it (0 when the result was made without a position). */
        public final double alongM;

        Result(int limitKmh, boolean isDefault, long wayId, double distanceM, int record) {
            this(limitKmh, isDefault, false, wayId, distanceM, record);
        }

        Result(int limitKmh, boolean isDefault, boolean malaysia, long wayId, double distanceM, int record) {
            this(limitKmh, isDefault, malaysia, wayId, distanceM, record, false);
        }

        Result(int limitKmh, boolean isDefault, boolean malaysia, long wayId, double distanceM, int record, boolean untagged) {
            this(limitKmh, isDefault, malaysia, wayId, distanceM, record, untagged, 0);
        }

        Result(int limitKmh, boolean isDefault, boolean malaysia, long wayId, double distanceM, int record, boolean untagged, double alongM) {
            this.alongM = alongM;
            this.untagged = untagged;
            this.limitKmh = limitKmh;
            this.isDefault = isDefault;
            this.malaysia = malaysia;
            this.wayId = wayId;
            this.distanceM = distanceM;
            this.record = record;
        }

        @Override
        public String toString() {
            return limitKmh + (isDefault ? " (default)" : "") + " way " + wayId + " at " + Math.round(distanceM * 10) / 10.0 + " m";
        }
    }

    private final int dataDate;
    private final int wayCount;
    private final int recordCount;
    private final int nodeCount;
    private final int lat0;
    private final int lon0;
    private final int cell;
    private final int cols;
    private final int rows;
    private final long[] recWay;
    private final byte[] recLimit;
    private final byte[] recOneway;
    private final boolean[] recMalaysia;
    private final int[] recNodeStart;
    private final int[] nodeLat;
    private final int[] nodeLon;
    /** The non-empty grid cells (row * cols + col) ascending, where cellStart[i] to cellStart[i + 1] of cellRecords are theirs. */
    private final int[] cellKeys;
    private final int[] cellStart;
    private final int[] cellRecords;
    private final String[] names;
    private final int[] recName;
    private final int[] recStretch;
    /** Flags bit 1: the "no limit" records are named and in stretches. */
    private final boolean untaggedNamed;
    private final int stretchCount;
    private final int[] stretchStart;
    private final int[] stretchRecords;
    private final int[] seen;
    private int stamp;
    private long previousWay = -1;

    private int candCount;
    private final long[] candWay = new long[MAX_CANDIDATES];
    private final int[] candRecord = new int[MAX_CANDIDATES];
    private final double[] candDist = new double[MAX_CANDIDATES];
    private final double[] candDiff = new double[MAX_CANDIDATES];
    private final double[] candAlong = new double[MAX_CANDIDATES];
    private final int[] candLimit = new int[MAX_CANDIDATES];

    private OsmLimits(byte[] b) throws IOException {
        if (b.length < HEADER_BYTES || b[0] != 'S' || b[1] != 'G' || b[2] != 'L' || b[3] != 'M') {
            throw new IOException("not a limits file");
        }
        int version = u16(b, 4);
        if (version != VERSION) {
            throw new IOException("unsupported limits file version " + version + ", this app reads version " + VERSION);
        }
        int flags = u16(b, 6);
        if (flags != FLAG_NAMES && flags != (FLAG_NAMES | FLAG_UNTAGGED)) {
            throw new IOException("unknown limits flags " + flags);
        }
        untaggedNamed = (flags & FLAG_UNTAGGED) != 0;
        dataDate = i32(b, 8);
        wayCount = i32(b, 12);
        recordCount = i32(b, 16);
        nodeCount = i32(b, 20);
        lat0 = i32(b, 24);
        lon0 = i32(b, 28);
        cell = i32(b, 32);
        cols = i32(b, 36);
        rows = i32(b, 40);
        CRC32 crc = new CRC32();
        crc.update(b, 0, 44);
        crc.update(b, HEADER_BYTES, b.length - HEADER_BYTES);
        if (crc.getValue() != (i32(b, 44) & 4294967295L)) {
            throw new IOException("limits checksum mismatch");
        }
        // Every record and node takes at least one byte, so counts above the file size are corrupt. The grid is sparse, so
        // its size is only bounded by what a cell number can hold
        if (recordCount < 0 || nodeCount < 0 || wayCount < 0 || cell <= 0 || cols <= 0 || rows <= 0
                || recordCount > b.length || nodeCount > b.length || (long) cols * rows > Integer.MAX_VALUE) {
            throw new IOException("corrupt limits header");
        }
        recWay = new long[recordCount];
        recLimit = new byte[recordCount];
        recOneway = new byte[recordCount];
        recMalaysia = new boolean[recordCount];
        recNodeStart = new int[recordCount + 1];
        nodeLat = new int[nodeCount];
        nodeLon = new int[nodeCount];
        int[] pos = {HEADER_BYTES};
        long id = 0;
        int lat = lat0;
        int lon = lon0;
        int n = 0;
        for (int r = 0; r < recordCount; r++) {
            id += varint(b, pos);
            if (pos[0] + 2 > b.length) {
                throw new IOException("truncated limits file");
            }
            recWay[r] = id;
            recLimit[r] = b[pos[0]++];
            int flag = b[pos[0]++] & 0xff;
            if ((flag & 3) == 3 || flag > MALAYSIA + 2) {
                throw new IOException("limits oneway byte " + flag + " in record " + r);
            }
            recOneway[r] = (byte) (flag & 3);
            recMalaysia[r] = flag >= MALAYSIA;
            long count = varint(b, pos);
            if (count < 2 || n + count > nodeCount) {
                throw new IOException("corrupt limits record " + r);
            }
            recNodeStart[r] = n;
            for (int i = 0; i < count; i++) {
                lat += unzigzag(varint(b, pos));
                lon += unzigzag(varint(b, pos));
                nodeLat[n] = lat;
                nodeLon[n] = lon;
                n++;
            }
        }
        recNodeStart[recordCount] = n;
        if (n != nodeCount) {
            throw new IOException("limits node count mismatch");
        }
        long cellCount = varint(b, pos);
        // Every listed cell takes at least three bytes
        if (cellCount > b.length / 3) {
            throw new IOException("corrupt limits grid");
        }
        cellKeys = new int[(int) cellCount];
        cellStart = new int[(int) cellCount + 1];
        int[] list = new int[Math.max(16, recordCount)];
        int total = 0;
        long key = 0;
        for (int c = 0; c < cellCount; c++) {
            long delta = varint(b, pos);
            key += delta;
            if (key >= (long) cols * rows || (c > 0 && delta == 0)) {
                throw new IOException("corrupt limits grid cell " + c);
            }
            cellKeys[c] = (int) key;
            cellStart[c] = total;
            long count = varint(b, pos);
            if (count < 1 || count > recordCount) {
                throw new IOException("corrupt limits grid cell " + c);
            }
            long rec = 0;
            for (long i = 0; i < count; i++) {
                rec += varint(b, pos);
                if (rec >= recordCount) {
                    throw new IOException("corrupt limits grid");
                }
                if (total == list.length) {
                    list = Arrays.copyOf(list, list.length * 2);
                }
                list[total++] = (int) rec;
            }
        }
        cellStart[(int) cellCount] = total;
        cellRecords = Arrays.copyOf(list, total);
        long nameCount = varint(b, pos);
        if (nameCount > b.length) {
            throw new IOException("corrupt limits names");
        }
        names = new String[(int) nameCount];
        for (int i = 0; i < names.length; i++) {
            long len = varint(b, pos);
            if (len > b.length - pos[0]) {
                throw new IOException("corrupt limits names");
            }
            names[i] = utf8(b, pos[0], (int) len);
            pos[0] += (int) len;
        }
        recName = new int[recordCount];
        for (int r = 0; r < recordCount; r++) {
            // Flags bit 1: the name is listed per stretch, after the stretch ids
            if (untaggedNamed || noLimit(r)) {
                continue;
            }
            long idx = varint(b, pos);
            if (idx > names.length) {
                throw new IOException("limits name index out of range in record " + r);
            }
            recName[r] = (int) idx;
        }
        recStretch = new int[recordCount];
        long stretch = 0;
        int top = -1;
        for (int r = 0; r < recordCount; r++) {
            if (noLimit(r) && !untaggedNamed) {
                recStretch[r] = -1;
                continue;
            }
            long v = varint(b, pos);
            if (untaggedNamed) {
                // 0 is no stretch (a "no limit" remnant); else the delta from the last stretch id, plus 1
                if (v == 0) {
                    recStretch[r] = -1;
                    continue;
                }
                v--;
            }
            stretch += unzigzag(v);
            if (stretch < 0 || stretch >= recordCount) {
                throw new IOException("limits stretch id out of range in record " + r);
            }
            recStretch[r] = (int) stretch;
            top = Math.max(top, (int) stretch);
        }
        stretchCount = top + 1;
        if (untaggedNamed) {
            int[] stretchName = new int[stretchCount];
            for (int s = 0; s < stretchCount; s++) {
                long idx = varint(b, pos);
                if (idx > names.length) {
                    throw new IOException("limits name index out of range in stretch " + s);
                }
                stretchName[s] = (int) idx;
            }
            for (int r = 0; r < recordCount; r++) {
                recName[r] = recStretch[r] < 0 ? 0 : stretchName[recStretch[r]];
            }
        }
        stretchStart = new int[stretchCount + 1];
        for (int r = 0; r < recordCount; r++) {
            if (recStretch[r] >= 0) {
                stretchStart[recStretch[r] + 1]++;
            }
        }
        for (int s = 0; s < stretchCount; s++) {
            stretchStart[s + 1] += stretchStart[s];
        }
        stretchRecords = new int[stretchStart[stretchCount]];
        int[] fill = Arrays.copyOf(stretchStart, stretchCount);
        for (int r = 0; r < recordCount; r++) {
            if (recStretch[r] >= 0) {
                stretchRecords[fill[recStretch[r]]++] = r;
            }
        }
        if (pos[0] != b.length) {
            throw new IOException("trailing bytes in limits file");
        }
        seen = new int[recordCount];
    }

    public static OsmLimits parse(byte[] bytes) throws IOException {
        return new OsmLimits(bytes);
    }

    public static OsmLimits load(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 20);
        byte[] buf = new byte[1 << 16];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        return parse(out.toByteArray());
    }

    /** Data date as yyyymmdd. */
    public int dataDate() {
        return dataDate;
    }

    public int wayCount() {
        return wayCount;
    }

    public int recordCount() {
        return recordCount;
    }

    public int nodeCount() {
        return nodeCount;
    }

    /** True: every version 4 file carries road names and stretch ids. */
    public boolean hasNames() {
        return true;
    }

    /** Distinct road names in the file. */
    public int nameCount() {
        return names.length;
    }

    /** The road name of a record, or null if it has none. */
    public String nameOf(int record) {
        return recName[record] == 0 ? null : names[recName[record] - 1];
    }

    /** Index of the road name of a record, for {@link #name}; -1 if it has none. */
    public int nameIndexOf(int record) {
        return recName[record] - 1;
    }

    /**
     * The stretch a record belongs to, or -1 for a "no limit" record of a file without flags bit 1. A stretch is ways of one
     * name and limit joined end to end; an untagged stretch is the part of its ways between two junctions.
     */
    public int stretchOf(int record) {
        return recStretch[record];
    }

    /** Stretches in the file. */
    public int stretchCount() {
        return stretchCount;
    }

    /** The records of a stretch, ascending; empty for an unknown stretch. */
    public int[] stretchRecords(int stretch) {
        if (stretch < 0 || stretch >= stretchCount) {
            return new int[0];
        }
        return Arrays.copyOfRange(stretchRecords, stretchStart[stretch], stretchStart[stretch + 1]);
    }

    /** A distinct road name by index, 0 to {@link #nameCount()} - 1. */
    public String name(int index) {
        return names[index];
    }

    /** The OSM way id of a record. */
    public long wayOf(int record) {
        return recWay[record];
    }

    /** True when the record is a Malaysian way. It has a tagged limit or none at all: no class default applies to it (S125a). */
    public boolean malaysiaOf(int record) {
        return recMalaysia[record];
    }

    /** True when the file has flags bit 1 (map redesign M5): its untagged roads of the kept classes are stretches, see {@link #editable}. */
    public boolean untaggedStretches() {
        return untaggedNamed;
    }

    /**
     * True for a "no limit" record that is a stretch of its own (flags bit 1): a whole untagged Malaysian motorway, trunk or
     * slip road cut at its junctions. The owner can pick it, give it a limit, and a lookup can return it. The part of any other
     * class near a tagged road is only there to keep a lookup off the tagged road, and is none of these.
     */
    public boolean editable(int record) {
        return noLimit(record) && recStretch[record] >= 0;
    }

    /**
     * True for a "no limit" record: an untagged Malaysian road, or the part of one near a tagged road, that the file holds so
     * that a lookup on it finds no limit rather than the tagged road's (S125d). In a file without flags bit 1 it has no name or
     * stretch, and {@link #near} and {@link #lookup} never return it; with the flag one of the kept classes is a stretch like any
     * other ({@link #editable}): {@link #near} returns it, and {@link #lookup} when asked to include untagged roads.
     */
    public boolean noLimit(int record) {
        return recMalaysia[record] && recLimit[record] == 0;
    }

    /** The limit stored for a record: 0 means the way carries no tag (the class default in Singapore, no limit in Malaysia). */
    public int limitOf(int record) {
        return recLimit[record] & 0xff;
    }

    /** Oneway direction of a record: 0 two-way, 1 forward along its nodes, 2 reverse against its nodes. */
    public int onewayOf(int record) {
        return recOneway[record];
    }

    public int nodesOf(int record) {
        return recNodeStart[record + 1] - recNodeStart[record];
    }

    /** Latitude of node {@code i} of a record, in micro-degrees. */
    public int latOf(int record, int i) {
        return nodeLat[recNodeStart[record] + i];
    }

    public int lonOf(int record, int i) {
        return nodeLon[recNodeStart[record] + i];
    }

    private double recordLength(int record) {
        double total = 0;
        for (int n = recNodeStart[record] + 1; n < recNodeStart[record + 1]; n++) {
            double dy = (nodeLat[n] - nodeLat[n - 1]) * 1e-6 * M_PER_DEG;
            double dx = (nodeLon[n] - nodeLon[n - 1]) * 1e-6 * M_PER_DEG * Math.cos(Math.toRadians(nodeLat[n] * 1e-6));
            total += Math.sqrt(dx * dx + dy * dy);
        }
        return total;
    }

    /** Metres along its way from the way's first node to the start of a record (a way's records join at their shared node). */
    public int startMetre(int record) {
        double sum = 0;
        for (int r = record - 1; r >= 0 && recWay[r] == recWay[record]; r--) {
            sum += recordLength(r);
        }
        return (int) Math.round(sum);
    }

    /** Metres along its way from the way's first node to the end of a record. */
    public int endMetre(int record) {
        double sum = recordLength(record);
        for (int r = record - 1; r >= 0 && recWay[r] == recWay[record]; r--) {
            sum += recordLength(r);
        }
        return (int) Math.round(sum);
    }

    /** The length in metres of a way (all its records), or 0 when the file has no such way. */
    public int wayLengthM(long way) {
        int first = recordOfWay(way);
        if (first < 0) {
            return 0;
        }
        double sum = 0;
        for (int r = first; r < recordCount && recWay[r] == way; r++) {
            sum += recordLength(r);
        }
        return (int) Math.round(sum);
    }

    /** The first record of a way id, or -1 when the file has no such way. A way's records are next to each other. */
    public int recordOfWay(long way) {
        int lo = 0;
        int hi = recordCount;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (recWay[mid] < way) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo < recordCount && recWay[lo] == way ? lo : -1;
    }

    /**
     * True for a piece of a way that a school zone cut out and lowered to 40 or less (DECISIONS S38): a next-door record of
     * the same way has a higher limit. The file has no zone flag, so a way that lies wholly inside a zone is not found.
     */
    public boolean clipped(int record) {
        int limit = recLimit[record] & 0xff;
        if (limit == 0 || limit > 40) {
            return false;
        }
        for (int n = record - 1; n <= record + 1; n += 2) {
            if (n >= 0 && n < recordCount && recWay[n] == recWay[record]) {
                int other = recLimit[n] & 0xff;
                if ((other == 0 ? DEFAULT_LIMIT_KMH : other) > limit) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * The records within {@code radiusM} of a point, nearest first, at most {@code max}. It reads the same grid as
     * {@link #lookup}, so a tap costs a few cells, never the whole file. A "no limit" record is offered only if it is
     * {@link #editable}.
     */
    public int[] near(double lat, double lon, double radiusM, int max) {
        if (Double.isNaN(lat) || Double.isNaN(lon) || Math.abs(lat) > 90 || Math.abs(lon) > 180 || !(radiusM >= 0) || max <= 0) {
            return new int[0];
        }
        double radius = Math.min(radiusM, MAX_NEAR_M);
        double mPerLon = M_PER_DEG * Math.cos(Math.toRadians(lat));
        int rowLo = Math.max((int) Math.floor((lat * 1e6 - radius / M_PER_DEG * 1e6 - lat0) / cell), 0);
        int rowHi = Math.min((int) Math.floor((lat * 1e6 + radius / M_PER_DEG * 1e6 - lat0) / cell), rows - 1);
        int colLo = Math.max((int) Math.floor((lon * 1e6 - radius / mPerLon * 1e6 - lon0) / cell), 0);
        int colHi = Math.min((int) Math.floor((lon * 1e6 + radius / mPerLon * 1e6 - lon0) / cell), cols - 1);
        int[] found = new int[max];
        double[] dist = new double[max];
        int n = 0;
        stamp++;
        for (int row = rowLo; row <= rowHi; row++) {
            for (int col = colLo; col <= colHi; col++) {
                int c = Arrays.binarySearch(cellKeys, row * cols + col);
                if (c < 0) {
                    continue;
                }
                for (int i = cellStart[c]; i < cellStart[c + 1]; i++) {
                    int r = cellRecords[i];
                    if (seen[r] == stamp) {
                        continue;
                    }
                    seen[r] = stamp;
                    if (noLimit(r) && !editable(r)) {
                        continue;
                    }
                    double d = recordDistance(r, lat, lon, mPerLon);
                    if (d > radius || (n == max && d >= dist[n - 1])) {
                        continue;
                    }
                    int at = n == max ? n - 1 : n++;
                    while (at > 0 && dist[at - 1] > d) {
                        found[at] = found[at - 1];
                        dist[at] = dist[at - 1];
                        at--;
                    }
                    found[at] = r;
                    dist[at] = d;
                }
            }
        }
        return Arrays.copyOf(found, n);
    }

    /** Distance in metres from a point to the nearest part of a record's line. */
    private double recordDistance(int r, double lat, double lon, double mPerLon) {
        double best = Double.MAX_VALUE;
        double prevX = 0;
        double prevY = 0;
        for (int n = recNodeStart[r]; n < recNodeStart[r + 1]; n++) {
            double x = (nodeLon[n] * 1e-6 - lon) * mPerLon;
            double y = (nodeLat[n] * 1e-6 - lat) * M_PER_DEG;
            if (n > recNodeStart[r]) {
                double dx = x - prevX;
                double dy = y - prevY;
                double len2 = dx * dx + dy * dy;
                double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, -(prevX * dx + prevY * dy) / len2));
                double d = Math.sqrt((prevX + t * dx) * (prevX + t * dx) + (prevY + t * dy) * (prevY + t * dy));
                best = Math.min(best, d);
            }
            prevX = x;
            prevY = y;
        }
        return best;
    }

    /** Forgets the previous way, as after a long gap in fixes. */
    public void reset() {
        previousWay = -1;
    }

    /**
     * Micro-degree (lat, lon) pairs of a way in file order, records joined at their shared node; empty if the id is
     * unknown. For tests and tools.
     */
    public int[] geometry(long wayId) {
        int[] out = new int[0];
        for (int r = 0; r < recordCount; r++) {
            if (recWay[r] != wayId) {
                continue;
            }
            int from = recNodeStart[r];
            if (out.length > 0) {
                from++;
            }
            int add = (recNodeStart[r + 1] - from) * 2;
            int[] grown = Arrays.copyOf(out, out.length + add);
            for (int i = from, k = out.length; i < recNodeStart[r + 1]; i++) {
                grown[k++] = nodeLat[i];
                grown[k++] = nodeLon[i];
            }
            out = grown;
        }
        return out;
    }

    /**
     * The limit for a position. {@code headingDeg} is the direction of travel (0 = north, clockwise) or NaN when
     * unknown. Returns null when no road lies within max(20 m, accuracy), accuracy capped at 200 m, and when the best match is
     * a "no limit" record (an untagged Malaysian road, S125a and S125d). That road still counts as the previous way.
     */
    public Result lookup(double lat, double lon, double headingDeg, double accuracyM) {
        return lookup(lat, lon, headingDeg, accuracyM, false);
    }

    /**
     * {@link #lookup(double, double, double, double)}, or with {@code includeUntagged} the best match when it is a "no limit"
     * record too: a result with {@link Result#untagged} set and no limit of its own, for the caller to give the owner's edit of
     * that stretch ({@link #editable} ones only; a remnant is still null). Without an edit the caller treats it as no limit.
     */
    public Result lookup(double lat, double lon, double headingDeg, double accuracyM, boolean includeUntagged) {
        if (Double.isNaN(lat) || Double.isNaN(lon) || Math.abs(lat) > 90 || Math.abs(lon) > 180) {
            previousWay = -1;
            return null;
        }
        double radius = Double.isNaN(accuracyM) ? MIN_RADIUS_M : Math.max(MIN_RADIUS_M, Math.min(accuracyM, MAX_RADIUS_M));
        boolean hasHeading = !Double.isNaN(headingDeg);
        double mPerLon = M_PER_DEG * Math.cos(Math.toRadians(lat));
        double latMicro = lat * 1e6;
        double lonMicro = lon * 1e6;
        int rowLo = (int) Math.floor((latMicro - radius / M_PER_DEG * 1e6 - lat0) / cell);
        int rowHi = (int) Math.floor((latMicro + radius / M_PER_DEG * 1e6 - lat0) / cell);
        int colLo = (int) Math.floor((lonMicro - radius / mPerLon * 1e6 - lon0) / cell);
        int colHi = (int) Math.floor((lonMicro + radius / mPerLon * 1e6 - lon0) / cell);
        rowLo = Math.max(rowLo, 0);
        colLo = Math.max(colLo, 0);
        rowHi = Math.min(rowHi, rows - 1);
        colHi = Math.min(colHi, cols - 1);

        candCount = 0;
        int examined = 0;
        stamp++;
        for (int row = rowLo; row <= rowHi; row++) {
            for (int col = colLo; col <= colHi; col++) {
                int c = Arrays.binarySearch(cellKeys, row * cols + col);
                if (c < 0) {
                    continue;
                }
                for (int i = cellStart[c]; i < cellStart[c + 1]; i++) {
                    int r = cellRecords[i];
                    if (seen[r] == stamp) {
                        continue;
                    }
                    seen[r] = stamp;
                    if (++examined > MAX_RECORDS) {
                        row = rowHi;
                        col = colHi;
                        break;
                    }
                    scanRecord(r, lat, lon, mPerLon, radius, hasHeading, headingDeg);
                }
            }
        }
        if (candCount == 0) {
            previousWay = -1;
            return null;
        }

        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < candCount; i++) {
            nearest = Math.min(nearest, candDist[i]);
        }
        int best = -1;
        int bestAny = -1;
        for (int i = 0; i < candCount; i++) {
            if (candDist[i] > nearest + TIE_M) {
                continue;
            }
            if (bestAny < 0 || candDist[i] < candDist[bestAny]) {
                bestAny = i;
            }
            if ((!hasHeading || candDiff[i] <= ALIGNED_DEG) && (best < 0 || candDist[i] < candDist[best])) {
                best = i;
            }
        }
        if (best < 0) {
            best = bestAny;
        }

        if (previousWay >= 0 && candWay[best] != previousWay) {
            int prev = -1;
            for (int i = 0; i < candCount; i++) {
                if (candWay[i] == previousWay && (prev < 0 || candDist[i] < candDist[prev])) {
                    prev = i;
                }
            }
            if (prev >= 0 && candDist[prev] - candDist[best] < SWITCH_NEARER_M
                    && !(hasHeading && candDiff[prev] > SWITCH_BEARING_DEG)) {
                best = prev;
            }
        }
        previousWay = candWay[best];
        int limit = candLimit[best];
        if (noLimit(candRecord[best])) {
            return includeUntagged && editable(candRecord[best])
                    ? new Result(0, false, true, candWay[best], candDist[best], candRecord[best], true, candAlong[best]) : null;
        }
        boolean malaysia = recMalaysia[candRecord[best]];
        // The class default is Singapore's (S4). A Malaysian record has a limit here, so it never gets one
        return new Result(limit == 0 ? DEFAULT_LIMIT_KMH : limit, limit == 0 && !malaysia, malaysia, candWay[best], candDist[best], candRecord[best],
                false, candAlong[best]);
    }

    private void scanRecord(int r, double lat, double lon, double mPerLon, double radius, boolean hasHeading, double heading) {
        int oneway = recOneway[r];
        double prevX = 0;
        double prevY = 0;
        // Metres along the record to the start of the segment being read
        double before = 0;
        for (int n = recNodeStart[r]; n < recNodeStart[r + 1]; n++) {
            double x = (nodeLon[n] * 1e-6 - lon) * mPerLon;
            double y = (nodeLat[n] * 1e-6 - lat) * M_PER_DEG;
            if (n > recNodeStart[r]) {
                double dx = x - prevX;
                double dy = y - prevY;
                double len2 = dx * dx + dy * dy;
                double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, -(prevX * dx + prevY * dy) / len2));
                double d = Math.sqrt((prevX + t * dx) * (prevX + t * dx) + (prevY + t * dy) * (prevY + t * dy));
                double onRecord = before + t * Math.sqrt(len2);
                before += Math.sqrt(len2);
                if (d <= radius) {
                    double diff = 0;
                    boolean allowed = true;
                    if (hasHeading) {
                        double bearing = Math.toDegrees(Math.atan2(dx, dy));
                        double along = angleBetween(heading, bearing);
                        double against = 180 - along;
                        diff = oneway == 1 ? along : oneway == 2 ? against : Math.min(along, against);
                        allowed = oneway == 0 || diff <= WRONG_WAY_DEG;
                    }
                    if (allowed) {
                        addCandidate(recWay[r], r, d, diff, recLimit[r] & 0xff, onRecord);
                    }
                }
            }
            prevX = x;
            prevY = y;
        }
    }

    private void addCandidate(long way, int record, double dist, double diff, int limit, double along) {
        int slot = candCount;
        if (candCount == MAX_CANDIDATES) {
            slot = 0;
            for (int i = 1; i < candCount; i++) {
                if (candDist[i] > candDist[slot]) {
                    slot = i;
                }
            }
            if (candDist[slot] <= dist) {
                return;
            }
        } else {
            candCount++;
        }
        candWay[slot] = way;
        candRecord[slot] = record;
        candDist[slot] = dist;
        candDiff[slot] = diff;
        candLimit[slot] = limit;
        candAlong[slot] = along;
    }

    /** Smallest angle between two compass directions, 0 to 180. */
    private static double angleBetween(double a, double b) {
        double d = Math.abs(a - b) % 360;
        return d > 180 ? 360 - d : d;
    }

    private static long varint(byte[] b, int[] pos) throws IOException {
        long n = 0;
        int shift = 0;
        while (true) {
            if (pos[0] >= b.length || shift > 35) {
                throw new IOException("truncated limits file");
            }
            int v = b[pos[0]++] & 0xff;
            n |= (long) (v & 0x7f) << shift;
            if (v < 0x80) {
                return n;
            }
            shift += 7;
        }
    }

    private static String utf8(byte[] b, int from, int len) throws IOException {
        StringBuilder out = new StringBuilder(len);
        int i = from;
        int end = from + len;
        while (i < end) {
            int c = b[i++] & 0xff;
            int extra = c < 0x80 ? 0 : c >= 0xc2 && c < 0xe0 ? 1 : c >= 0xe0 && c < 0xf0 ? 2 : c >= 0xf0 && c < 0xf5 ? 3 : -1;
            if (extra < 0 || i + extra > end) {
                throw new IOException("limits name is not UTF-8");
            }
            int cp = extra == 0 ? c : c & (0x3f >> extra);
            for (int k = 0; k < extra; k++) {
                int cont = b[i++] & 0xff;
                if ((cont & 0xc0) != 0x80) {
                    throw new IOException("limits name is not UTF-8");
                }
                cp = cp << 6 | (cont & 0x3f);
            }
            boolean overlong = extra == 2 && cp < 0x800 || extra == 3 && cp < 0x10000;
            if (overlong || cp > 0x10ffff || cp >= 0xd800 && cp < 0xe000) {
                throw new IOException("limits name is not UTF-8");
            }
            out.appendCodePoint(cp);
        }
        return out.toString();
    }

    private static int unzigzag(long z) {
        return (int) ((z & 1) == 0 ? z >>> 1 : -((z + 1) >>> 1));
    }

    private static int u16(byte[] b, int at) {
        return (b[at] & 0xff) | (b[at + 1] & 0xff) << 8;
    }

    private static int i32(byte[] b, int at) {
        return (b[at] & 0xff) | (b[at + 1] & 0xff) << 8 | (b[at + 2] & 0xff) << 16 | (b[at + 3] & 0xff) << 24;
    }
}
