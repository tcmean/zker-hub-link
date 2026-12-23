package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The country background of the corrections map (map redesign M1, M3, M3a): land, sea, coastline and country borders, then the
 * names of cities, towns, airports and the land checkpoints. It is read once from mapbg.bin (written by
 * tools/osm-limits/build-background.mjs: magic "SGBG", version 1, layers of rings or lines in 1e-5 degrees as zigzag varint
 * deltas, then the names) into float arrays in the map's own metres, so a frame only draws. There are two tiers: the coarse one
 * covers the whole map; the fine one is kept only inside {@link #FINE_BOX} (Singapore and the Strait) and is drawn over it at
 * {@link Theme#MAP_FINE_BELOW_M_PER_PX} and closer. Each zoom band (the level of {@link MapViewport#level()}) has its own thinned copy of the
 * coarse tier, made here once, never in a frame. A frame culls the coastline and border segments to the screen under a budget of
 * their own ({@link Theme#MAP_MAX_BACKGROUND_SEGMENTS}); the tagged roads' and the grey lines' budgets are not touched. Pure Java.
 */
final class MapBackground {
    static final int CITY = 1;
    static final int TOWN = 2;
    static final int AIRPORT = 3;
    static final int ATTRACTION = 4;
    static final int CHECKPOINT = 5;
    /** A well-known place of the fixed list (M12): not from the file. */
    static final int LANDMARK = 6;
    /** The fixed list: name, latitude, longitude (degrees). */
    static final String[] LANDMARK_NAMES = {"Marina Bay", "Sentosa", "Changi Airport", "Jurong Island", "Woodlands Checkpoint", "Tuas Checkpoint",
        "Johor Bahru", "Petronas Towers", "KL Tower", "Putrajaya", "Genting Highlands", "Malacca City", "Penang Bridge", "Ipoh", "Port Dickson"};
    static final double[][] LANDMARK_AT = {{1.2834, 103.8607}, {1.2494, 103.8303}, {1.3644, 103.9915}, {1.2660, 103.6990}, {1.4460, 103.7690}, {1.3400, 103.6360},
        {1.4655, 103.7578}, {3.1579, 101.7116}, {3.1528, 101.7038}, {2.9264, 101.6964}, {3.4234, 101.7930}, {2.1896, 102.2501}, {5.3400, 100.3450}, {4.5975, 101.0901}, {2.5225, 101.7963}};
    /** The tier-1 box of build-background.mjs (south, west, north, east in degrees); a test pins it to the tool's. */
    static final double[] FINE_BOX = {1.15, 103.4, 1.75, 104.15};
    /** The box the coarse tier was cut to (south, west, north, east): its edges are not a coast. */
    static final double[] COARSE_BOX = {1.1, 99.6, 6.8, 104.7};
    /** Nodes closer than this to the last kept one are dropped from the coarse tier, per zoom band (metres). */
    private static final double[] SPACING_M = {0, 0, 0, 150, 400, 900};
    private static final int BANDS = SPACING_M.length;
    private static final int LAND = 1;
    private static final int BORDER = 2;
    private static final double E5 = 1e-5;
    private static final double SAME_PLACE_M = 5000;

    private final MapGeometry geo;
    private final double[] fineBox;
    private final double[] coarseBox;
    private final String[] landmarkNames;
    private final double[][] landmarkAt;
    private final float fineMinX;
    private final float fineMinY;
    private final float fineMaxX;
    private final float fineMaxY;
    /** Per band: land rings as points (x, y), and where each ring starts (in points; one more entry than rings). */
    private final float[][] landPts = new float[BANDS][];
    private final int[][] landStart = new int[BANDS][];
    /** Coastline and border segments (x1, y1, x2, y2) outside the fine box, and inside it (hidden when the fine tier is drawn), per band. */
    private final float[][] coastOut = new float[BANDS][];
    private final float[][] coastIn = new float[BANDS][];
    private final float[][] borderOut = new float[BANDS][];
    private final float[][] borderIn = new float[BANDS][];
    private float[] finePts = new float[0];
    private int[] fineStart = new int[] {0};
    private float[] fineCoast = new float[0];
    private float[] fineBorder = new float[0];
    private float[] nameXs = new float[0];
    private float[] nameYs = new float[0];
    private int[] nameKinds = new int[0];
    private String[] nameTexts = new String[0];

    private MapBackground(MapGeometry geo, double[] fineBox, double[] coarseBox, String[] landmarkNames, double[][] landmarkAt) {
        this.geo = geo;
        this.fineBox = fineBox != null && fineBox.length == 4 ? fineBox : FINE_BOX;
        this.coarseBox = coarseBox != null && coarseBox.length == 4 ? coarseBox : COARSE_BOX;
        this.landmarkNames = landmarkNames != null ? landmarkNames : LANDMARK_NAMES;
        this.landmarkAt = landmarkAt != null ? landmarkAt : LANDMARK_AT;
        fineMinX = (float) geo.xOf(this.fineBox[1]);
        fineMinY = (float) geo.yOf(this.fineBox[0]);
        fineMaxX = (float) geo.xOf(this.fineBox[3]);
        fineMaxY = (float) geo.yOf(this.fineBox[2]);
    }

    /** Reads a stream whole and parses it with the bundled SG+MY boxes and landmarks. */
    static MapBackground load(java.io.InputStream in, MapGeometry geo) throws java.io.IOException {
        return load(in, geo, FINE_BOX, COARSE_BOX, LANDMARK_NAMES, LANDMARK_AT);
    }

    /** Reads a stream whole and parses it with the given region pack's boxes and landmarks. */
    static MapBackground load(java.io.InputStream in, MapGeometry geo, double[] fineBox, double[] coarseBox, String[] landmarkNames, double[][] landmarkAt) throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[1 << 14];
        for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
            out.write(buffer, 0, n);
        }
        return parse(out.toByteArray(), geo, fineBox, coarseBox, landmarkNames, landmarkAt);
    }

    /** The background in the file, placed in the metres of {@code geo}, or null when the file is not one (no background is then drawn). */
    static MapBackground parse(byte[] b, MapGeometry geo) {
        return parse(b, geo, FINE_BOX, COARSE_BOX, LANDMARK_NAMES, LANDMARK_AT);
    }

    static MapBackground parse(byte[] b, MapGeometry geo, double[] fineBox, double[] coarseBox, String[] landmarkNames, double[][] landmarkAt) {
        try {
            return read(b, geo, fineBox, coarseBox, landmarkNames, landmarkAt);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static MapBackground read(byte[] b, MapGeometry geo, double[] fineBox, double[] coarseBox, String[] landmarkNames, double[][] landmarkAt) {
        if (b == null || b.length < 6 || b[0] != 'S' || b[1] != 'G' || b[2] != 'B' || b[3] != 'G' || b[4] != 1) {
            return null;
        }
        int[] at = {5};
        int layers = b[at[0]++] & 0xff;
        List<List<int[]>> land = new ArrayList<>();
        List<List<int[]>> border = new ArrayList<>();
        for (int t = 0; t < 2; t++) {
            land.add(new ArrayList<int[]>());
            border.add(new ArrayList<int[]>());
        }
        for (int l = 0; l < layers; l++) {
            int kind = b[at[0]++] & 0xff;
            int tier = b[at[0]++] & 0xff;
            int rings = (int) varint(b, at);
            if (tier > 1 || rings < 0 || rings > b.length) {
                return null;
            }
            for (int r = 0; r < rings; r++) {
                int count = (int) varint(b, at);
                if (count < 0 || count > b.length) {
                    return null;
                }
                int[] ring = new int[count * 2];
                int la = 0;
                int lo = 0;
                for (int k = 0; k < count; k++) {
                    la += unzig(varint(b, at));
                    lo += unzig(varint(b, at));
                    ring[k * 2] = la;
                    ring[k * 2 + 1] = lo;
                }
                if (kind == LAND) {
                    land.get(tier).add(ring);
                } else if (kind == BORDER) {
                    border.get(tier).add(ring);
                }
            }
        }
        int names = (int) varint(b, at);
        if (names < 0 || names > b.length) {
            return null;
        }
        List<String> texts = new ArrayList<>();
        List<int[]> places = new ArrayList<>();
        int la = 0;
        int lo = 0;
        for (int n = 0; n < names; n++) {
            int kind = b[at[0]++] & 0xff;
            la += unzig(varint(b, at));
            lo += unzig(varint(b, at));
            int len = (int) varint(b, at);
            if (len < 0 || at[0] + len > b.length) {
                return null;
            }
            texts.add(new String(b, at[0], len, StandardCharsets.UTF_8));
            at[0] += len;
            places.add(new int[] {kind, la, lo, texts.size() - 1});
        }
        MapBackground bg = new MapBackground(geo, fineBox, coarseBox, landmarkNames, landmarkAt);
        bg.build(land, border);
        bg.names(places, texts);
        return bg;
    }

    private static long varint(byte[] b, int[] at) {
        long n = 0;
        long m = 1;
        int x;
        do {
            x = b[at[0]++] & 0xff;
            n += (x & 127) * m;
            m *= 128;
            if (m > (1L << 42)) {
                throw new IllegalStateException("varint too long");
            }
        } while ((x & 128) != 0);
        return n;
    }

    private static int unzig(long n) {
        return (int) ((n & 1) != 0 ? -(n + 1) / 2 : n / 2);
    }

    private void build(List<List<int[]>> land, List<List<int[]>> border) {
        for (int band = 0; band < BANDS; band++) {
            if (band > 0 && SPACING_M[band] == SPACING_M[band - 1]) {
                landPts[band] = landPts[band - 1];
                landStart[band] = landStart[band - 1];
                coastOut[band] = coastOut[band - 1];
                coastIn[band] = coastIn[band - 1];
                borderOut[band] = borderOut[band - 1];
                borderIn[band] = borderIn[band - 1];
                continue;
            }
            Pieces ring = new Pieces();
            Pieces coastO = new Pieces();
            Pieces coastI = new Pieces();
            for (int[] r : land.get(0)) {
                ring.begin();
                thin(r, SPACING_M[band], ring, coarseBox, coastO, coastI);
            }
            landPts[band] = ring.points.array();
            landStart[band] = ring.starts();
            coastOut[band] = coastO.segments.array();
            coastIn[band] = coastI.segments.array();
            Pieces borderO = new Pieces();
            Pieces borderI = new Pieces();
            for (int[] line : border.get(0)) {
                thin(line, SPACING_M[band], null, null, borderO, borderI);
            }
            borderOut[band] = borderO.segments.array();
            borderIn[band] = borderI.segments.array();
        }
        Pieces ring = new Pieces();
        Pieces coastO = new Pieces();
        Pieces coastI = new Pieces();
        for (int[] r : land.get(1)) {
            ring.begin();
            thin(r, 0, ring, fineBox, coastO, coastI);
        }
        finePts = ring.points.array();
        fineStart = ring.starts();
        fineCoast = concat(coastO.segments.array(), coastI.segments.array());
        Pieces borderO = new Pieces();
        Pieces borderI = new Pieces();
        for (int[] line : border.get(1)) {
            thin(line, 0, null, null, borderO, borderI);
        }
        fineBorder = concat(borderO.segments.array(), borderI.segments.array());
    }

    private static float[] concat(float[] a, float[] b) {
        float[] out = Arrays.copyOf(a, a.length + b.length);
        for (int i = 0; i < b.length; i++) {
            out[a.length + i] = b[i];
        }
        return out;
    }

    /** Points of rings and segments of lines, grown as they are made. */
    private static final class Pieces {
        final FloatList points = new FloatList();
        final FloatList segments = new FloatList();
        private final List<Integer> ringStarts = new ArrayList<>();

        void begin() {
            ringStarts.add(points.length() / 2);
        }

        int[] starts() {
            int[] out = new int[ringStarts.size() + 1];
            for (int i = 0; i < ringStarts.size(); i++) {
                out[i] = ringStarts.get(i);
            }
            out[ringStarts.size()] = points.length() / 2;
            return out;
        }
    }

    private static final class FloatList {
        private float[] a = new float[256];
        private int n;

        void add(float v) {
            if (n == a.length) {
                a = Arrays.copyOf(a, n * 2);
            }
            a[n++] = v;
        }

        int length() {
            return n;
        }

        float[] array() {
            return Arrays.copyOf(a, n);
        }
    }

    /**
     * Thins one ring or line to {@code spacingM} (the first and last nodes stay), adds its points to {@code ring} (rings only), and
     * sorts its segments into {@code outside} and {@code inside} the fine box by their middle. A segment lying along an edge of
     * {@code edgeBox} (both ends on one edge of it) is a cut of the box, not a coast, and is left out.
     */
    private void thin(int[] pts, double spacingM, Pieces ring, double[] edgeBox, Pieces outside, Pieces inside) {
        int count = pts.length / 2;
        double spacing2 = spacingM * spacingM;
        float lastX = 0;
        float lastY = 0;
        int lastLa = 0;
        int lastLo = 0;
        boolean have = false;
        for (int i = 0; i < count; i++) {
            int la = pts[i * 2];
            int lo = pts[i * 2 + 1];
            float x = (float) geo.xOf(lo * E5);
            float y = (float) geo.yOf(la * E5);
            if (have && i < count - 1 && spacingM > 0 && (x - lastX) * (double) (x - lastX) + (y - lastY) * (double) (y - lastY) < spacing2) {
                continue;
            }
            if (ring != null) {
                ring.points.add(x);
                ring.points.add(y);
            }
            if (have && !(edgeBox != null && onEdge(lastLa, lastLo, la, lo, edgeBox))) {
                Pieces to = inFineBox((lastX + x) / 2, (lastY + y) / 2) ? inside : outside;
                to.segments.add(lastX);
                to.segments.add(lastY);
                to.segments.add(x);
                to.segments.add(y);
            }
            lastX = x;
            lastY = y;
            lastLa = la;
            lastLo = lo;
            have = true;
        }
    }

    private boolean inFineBox(float x, float y) {
        return x >= fineMinX && x <= fineMaxX && y >= fineMinY && y <= fineMaxY;
    }

    /** Both ends lie on one edge of the box (box in degrees: south, west, north, east; points in 1e-5 degrees). */
    private static boolean onEdge(int la0, int lo0, int la1, int lo1, double[] box) {
        int south = (int) Math.round(box[0] / E5);
        int west = (int) Math.round(box[1] / E5);
        int north = (int) Math.round(box[2] / E5);
        int east = (int) Math.round(box[3] / E5);
        return (la0 == south && la1 == south) || (la0 == north && la1 == north) || (lo0 == west && lo1 == west) || (lo0 == east && lo1 == east);
    }

    /** The names a frame may draw, by the rule of M3: cities and towns in Latin script, airports and the land checkpoints (one mark for each name); no other landmark. */
    private void names(List<int[]> places, List<String> texts) {
        int[] order = {CITY, LANDMARK, TOWN, AIRPORT, CHECKPOINT};
        List<float[]> xy = new ArrayList<>();
        List<Integer> kinds = new ArrayList<>();
        List<String> keep = new ArrayList<>();
        for (int kind : order) {
            if (kind == LANDMARK) {
                addLandmarks(xy, kinds, keep);
                continue;
            }
            for (int[] p : places) {
                if (p[0] != kind) {
                    continue;
                }
                String text = texts.get(p[3]);
                if (text.trim().isEmpty() || !latin(text)) {
                    continue;
                }
                if (kind == AIRPORT) {
                    text = airportLabel(text);
                    if (text == null) {
                        continue;
                    }
                }
                float x = (float) geo.xOf(p[2] * E5);
                float y = (float) geo.yOf(p[1] * E5);
                // One mark for a place (M13): a name that says what a kept name, or a fixed landmark, says within 5 km is dropped; the fixed English name stays
                if (sameplace(text, kind, x, y, xy, kinds, keep)) {
                    continue;
                }
                if (kind == CHECKPOINT) {
                    String stem = stem(text);
                    boolean dup = false;
                    for (int i = 0; i < keep.size() && !dup; i++) {
                        dup = kinds.get(i) == CHECKPOINT && keep.get(i).equalsIgnoreCase(stem)
                                && Math.hypot(xy.get(i)[0] - x, xy.get(i)[1] - y) < Theme.MAP_LANDMARK_MERGE_M;
                    }
                    if (dup) {
                        continue;
                    }
                    text = stem;
                }
                xy.add(new float[] {x, y});
                kinds.add(kind);
                keep.add(text);
            }
        }
        int n = keep.size();
        nameXs = new float[n];
        nameYs = new float[n];
        nameKinds = new int[n];
        nameTexts = new String[n];
        for (int i = 0; i < n; i++) {
            nameXs[i] = xy.get(i)[0];
            nameYs[i] = xy.get(i)[1];
            nameKinds[i] = kinds.get(i);
            nameTexts[i] = keep.get(i);
        }
    }

    /** The region's landmarks: every place is kept, with its own English name. */
    private void addLandmarks(List<float[]> xy, List<Integer> kinds, List<String> keep) {
        int count = Math.min(landmarkNames.length, landmarkAt.length);
        for (int n = 0; n < count; n++) {
            xy.add(new float[] {(float) geo.xOf(landmarkAt[n][1]), (float) geo.yOf(landmarkAt[n][0])});
            kinds.add(LANDMARK);
            keep.add(landmarkNames[n]);
        }
    }

    /** Words too common in place names to say two names are one place (M14). */
    private static final String[] GENERIC = {"airport", "airstrip", "international", "checkpoint", "city", "port", "village", "tower", "towers", "island", "bay", "bandar", "bandaraya", "kampung",
        "pulau", "highlands", "bridge", "sungai", "bharu", "baru", "taman", "pekan", "kuala", "tanjung", "air", "batu", "bukit", "teluk", "jalan"};

    /** The name's words (lower case) without the generic ones, joined by a space. */
    private static String core(String name) {
        StringBuilder sb = new StringBuilder();
        for (String w : name.toLowerCase(java.util.Locale.ROOT).split("[^a-zà-ÿ]+")) {
            if (!w.isEmpty() && !java.util.Arrays.asList(GENERIC).contains(w)) {
                sb.append(sb.length() == 0 ? "" : " ").append(w);
            }
        }
        return sb.toString();
    }

    /** True when the two names, taken without their generic words, still say the same: one holds the other, or they share a word of four letters or more. */
    static boolean sharesWord(String a, String b) {
        String x = core(a);
        String y = core(b);
        if (x.isEmpty() || y.isEmpty()) {
            String p = a.toLowerCase(java.util.Locale.ROOT);
            String q = b.toLowerCase(java.util.Locale.ROOT);
            return p.contains(q) || q.contains(p);
        }
        if (x.contains(y) || y.contains(x)) {
            return true;
        }
        for (String w : x.split(" ")) {
            if (w.length() < 4) {
                continue;
            }
            for (String v : y.split(" ")) {
                if (v.equals(w)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** An airport's English label (M14): "Bandar Udara X" and "Lapangan Terbang X" become "X Airport"; null when there is nothing Latin to say. */
    static String airportLabel(String name) {
        String n = name.trim();
        String low = n.toLowerCase(java.util.Locale.ROOT) + " ";
        for (String prefix : new String[] {"bandar udara ", "lapangan terbang "}) {
            if (low.startsWith(prefix)) {
                n = n.substring(Math.min(n.length(), prefix.length())).replaceAll("(?i)\\b(antarabangsa|internasional)\\b", "").replaceAll("\\s+", " ").trim();
                return n.isEmpty() ? null : n + " Airport";
            }
        }
        return n;
    }

    /** The name at (x, y) is one the kept names or the fixed list already give, within 5 km. */
    private boolean sameplace(String text, int kind, float x, float y, List<float[]> xy, List<Integer> kinds, List<String> keep) {
        for (int i = 0; i < keep.size(); i++) {
            // An airport or a checkpoint keeps its dot beside a town of its name; the town wins the label (M14)
            if ((kind == AIRPORT || kind == CHECKPOINT) && (kinds.get(i) == TOWN || kinds.get(i) == CITY)) {
                continue;
            }
            if (Math.hypot(xy.get(i)[0] - x, xy.get(i)[1] - y) < SAME_PLACE_M && sharesWord(text, keep.get(i))) {
                return true;
            }
        }
        int count = Math.min(landmarkNames.length, landmarkAt.length);
        for (int n = 0; n < count; n++) {
            if (Math.hypot(geo.xOf(landmarkAt[n][1]) - x, geo.yOf(landmarkAt[n][0]) - y) < SAME_PLACE_M && sharesWord(text, landmarkNames[n])) {
                return true;
            }
        }
        return false;
    }

    /** A checkpoint's name without its bracket: "Tuas (heavy vehicles)" is "Tuas". */
    static String stem(String name) {
        int open = name.indexOf('(');
        return (open > 0 ? name.substring(0, open) : name).trim();
    }

    /**
     * True when no character is of another script (Greek, Cyrillic, Arabic, Thai, Indic and the other alphabets from U+0370 to U+1DFF, Greek
     * extended, and the Chinese, Japanese and Korean blocks from U+2E80): a name in another script is not shown (M3). Latin with its accents
     * (to U+024F and U+1E00 to U+1EFF) and the punctuation between pass.
     */
    static boolean latin(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 0x0370 && c <= 0x1DFF) || (c >= 0x1F00 && c <= 0x1FFF) || c >= 0x2E80) {
                return false;
            }
        }
        return true;
    }

    static int bands() {
        return BANDS;
    }

    float fineMinX() {
        return fineMinX;
    }

    float fineMinY() {
        return fineMinY;
    }

    float fineMaxX() {
        return fineMaxX;
    }

    float fineMaxY() {
        return fineMaxY;
    }

    float[] landPoints(int band) {
        return landPts[band];
    }

    int[] landStarts(int band) {
        return landStart[band];
    }

    float[] finePoints() {
        return finePts;
    }

    int[] fineStarts() {
        return fineStart;
    }

    /** Coastline segments of a band outside the fine box (always drawn), and inside it (drawn only without the fine tier). */
    float[] coastOutside(int band) {
        return coastOut[band];
    }

    float[] coastInside(int band) {
        return coastIn[band];
    }

    float[] borderOutside(int band) {
        return borderOut[band];
    }

    float[] borderInside(int band) {
        return borderIn[band];
    }

    float[] fineCoast() {
        return fineCoast;
    }

    float[] fineBorder() {
        return fineBorder;
    }

    int nameCount() {
        return nameTexts.length;
    }

    String nameText(int i) {
        return nameTexts[i];
    }

    float nameX(int i) {
        return nameXs[i];
    }

    float nameY(int i) {
        return nameYs[i];
    }

    int nameKind(int i) {
        return nameKinds[i];
    }

    /** The most zoomed-out view (metres to the pixel) a name of this kind is drawn at. */
    static float nameBelowMPerPx(int kind) {
        return kind == CITY ? Theme.MAP_CITY_BELOW_M_PER_PX : kind == TOWN ? Theme.MAP_TOWN_BELOW_M_PER_PX : kind == LANDMARK ? Theme.MAP_LANDMARK_LIST_BELOW_M_PER_PX : Theme.MAP_LANDMARK_BELOW_M_PER_PX;
    }

    /**
     * Copies the segments of {@code src} that meet the box (minX, minY, maxX, maxY) into {@code out} from {@code at}, never past
     * {@code budget} segments in all; returns the new fill (in floats). Makes no objects.
     */
    static int cull(float[] src, double minX, double minY, double maxX, double maxY, float[] out, int at, int budget) {
        int limit = Math.min(budget * 4, out.length);
        for (int i = 0; i + 3 < src.length && at + 4 <= limit; i += 4) {
            float x1 = src[i];
            float y1 = src[i + 1];
            float x2 = src[i + 2];
            float y2 = src[i + 3];
            if (Math.max(x1, x2) < minX || Math.min(x1, x2) > maxX || Math.max(y1, y2) < minY || Math.min(y1, y2) > maxY) {
                continue;
            }
            out[at++] = x1;
            out[at++] = y1;
            out[at++] = x2;
            out[at++] = y2;
        }
        return at;
    }
}
