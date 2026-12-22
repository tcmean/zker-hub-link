package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Metadata for one offline regional map pack (either the bundled SG+MY fallback or a downloaded pack from
 * {@code tcmean/zker-hub-link-maps}). Pure Java.
 */
final class PackMeta {
    static final String BUNDLED_ID = "bundled-sg-my";
    static final int SUPPORTED_LIMITS_FORMAT = 4;
    static final int SUPPORTED_CAMERAS_FORMAT = 2;
    static final int SUPPORTED_BG_FORMAT = 1;

    final String id;
    final String name;
    final String country;
    final int dataDate;
    final int limitsFormat;
    final int camerasFormat;
    final int bgFormat;
    final int roadCount;
    final int cameraCount;
    final long downloadBytes;
    final long installedBytes;
    final String sha256;
    final String url;
    /** Tight core bounds [south, west, north, east] in degrees. */
    final double[] coreBounds;
    /** Buffered coverage bounds [south, west, north, east] in degrees (includes 3-8 km border overlap). */
    final double[] bounds;
    final double[] coarseBox;
    final double[] fineBox;
    final String credits;
    final String[] landmarkNames;
    final double[][] landmarkAt;
    final boolean bundled;

    PackMeta(String id, String name, String country, int dataDate, int limitsFormat, int camerasFormat, int bgFormat,
            int roadCount, int cameraCount, long downloadBytes, long installedBytes, String sha256, String url,
            double[] coreBounds, double[] bounds, double[] coarseBox, double[] fineBox, String credits,
            String[] landmarkNames, double[][] landmarkAt, boolean bundled) {
        this.id = id;
        this.name = name;
        this.country = country;
        this.dataDate = dataDate;
        this.limitsFormat = limitsFormat;
        this.camerasFormat = camerasFormat;
        this.bgFormat = bgFormat;
        this.roadCount = roadCount;
        this.cameraCount = cameraCount;
        this.downloadBytes = downloadBytes;
        this.installedBytes = installedBytes;
        this.sha256 = sha256 == null ? "" : sha256;
        this.url = url == null ? "" : url;
        this.coreBounds = coreBounds;
        this.bounds = bounds != null ? bounds : coreBounds;
        this.coarseBox = coarseBox;
        this.fineBox = fineBox;
        this.credits = credits == null ? "" : credits;
        this.landmarkNames = landmarkNames != null ? landmarkNames : new String[0];
        this.landmarkAt = landmarkAt != null ? landmarkAt : new double[0][];
        this.bundled = bundled;
    }

    /** Virtual metadata for the SG+MY dataset bundled in {@code app/res/raw/}. */
    static PackMeta bundled(int dataDate, int roadCount, int cameraCount) {
        double[] core = {1.15, 99.60, 6.75, 104.55};
        double[] buf = {1.10, 99.55, 6.80, 104.70};
        return new PackMeta(BUNDLED_ID, "Singapore & Peninsular Malaysia", "Singapore & Malaysia",
                dataDate, SUPPORTED_LIMITS_FORMAT, SUPPORTED_CAMERAS_FORMAT, SUPPORTED_BG_FORMAT,
                roadCount, cameraCount, 0L, 4748023L, "", "",
                core, buf, MapBackground.COARSE_BOX, MapBackground.FINE_BOX,
                "OpenStreetMap contributors (ODbL 1.0); data.gov.sg / LTA & SPF (Singapore Open Data Licence 1.0)",
                MapBackground.LANDMARK_NAMES, MapBackground.LANDMARK_AT, true);
    }

    boolean formatSupported() {
        return limitsFormat <= SUPPORTED_LIMITS_FORMAT
                && camerasFormat <= SUPPORTED_CAMERAS_FORMAT
                && bgFormat <= SUPPORTED_BG_FORMAT;
    }

    boolean inCore(double lat, double lon) {
        return inBox(coreBounds, lat, lon);
    }

    boolean inBounds(double lat, double lon) {
        return inBox(bounds, lat, lon);
    }

    double coreAreaDeg2() {
        if (coreBounds == null || coreBounds.length != 4) {
            return Double.MAX_VALUE;
        }
        return Math.max(0.0, coreBounds[2] - coreBounds[0]) * Math.max(0.0, coreBounds[3] - coreBounds[1]);
    }

    /** Approximate distance in metres inside {@link #coreBounds} (negative if outside). */
    double marginInsideCoreM(double lat, double lon) {
        if (coreBounds == null || coreBounds.length != 4) {
            return -Double.MAX_VALUE;
        }
        double dLat = Math.min(lat - coreBounds[0], coreBounds[2] - lat) * 111195.0;
        double cos = Math.max(0.1, Math.cos(Math.toRadians(lat)));
        double dLon = Math.min(lon - coreBounds[1], coreBounds[3] - lon) * 111195.0 * cos;
        return Math.min(dLat, dLon);
    }

    private static boolean inBox(double[] b, double lat, double lon) {
        return b != null && b.length == 4 && lat >= b[0] && lat <= b[2] && lon >= b[1] && lon <= b[3];
    }

    static PackMeta fromMap(Map<String, Object> m) {
        if (m == null) {
            return null;
        }
        String id = MiniJson.str(m, "id", "");
        String name = MiniJson.str(m, "name", "");
        if (id.isEmpty() || name.isEmpty() || !validId(id)) {
            return null;
        }
        String country = MiniJson.str(m, "country", "");
        int dataDate = MiniJson.numInt(m, "dataDate", 0);
        int lf = MiniJson.numInt(m, "limitsFormat", SUPPORTED_LIMITS_FORMAT);
        int cf = MiniJson.numInt(m, "camerasFormat", SUPPORTED_CAMERAS_FORMAT);
        int bf = MiniJson.numInt(m, "bgFormat", SUPPORTED_BG_FORMAT);
        int roads = MiniJson.numInt(m, "roadCount", 0);
        int cams = MiniJson.numInt(m, "cameraCount", 0);
        long dlBytes = MiniJson.numLong(m, "downloadBytes", 0L);
        long instBytes = MiniJson.numLong(m, "installedBytes", 0L);
        String sha = MiniJson.str(m, "sha256", "");
        String url = MiniJson.str(m, "url", "");
        double[] core = MiniJson.doubleArray(m, "coreBounds", 4);
        double[] buf = MiniJson.doubleArray(m, "bounds", 4);
        double[] coarse = MiniJson.doubleArray(m, "coarseBox", 4);
        double[] fine = MiniJson.doubleArray(m, "fineBox", 4);
        String credits = MiniJson.str(m, "credits", "");

        List<Object> lmList = MiniJson.arr(m.get("landmarks"));
        List<String> lmNames = new ArrayList<>();
        List<double[]> lmCoords = new ArrayList<>();
        if (lmList != null) {
            for (Object item : lmList) {
                Map<String, Object> lm = MiniJson.obj(item);
                String n = MiniJson.str(lm, "name", "");
                double la = MiniJson.numDouble(lm, "lat", Double.NaN);
                double lo = MiniJson.numDouble(lm, "lon", Double.NaN);
                if (!n.isEmpty() && !Double.isNaN(la) && !Double.isNaN(lo)) {
                    lmNames.add(n);
                    lmCoords.add(new double[] {la, lo});
                }
            }
        }
        return new PackMeta(id, name, country, dataDate, lf, cf, bf, roads, cams, dlBytes, instBytes, sha, url,
                core, buf, coarse, fine, credits,
                lmNames.toArray(new String[0]), lmCoords.toArray(new double[0][]), false);
    }

    static PackMeta parsePackJson(String json) {
        try {
            return fromMap(MiniJson.obj(MiniJson.parse(json)));
        } catch (RuntimeException e) {
            return null;
        }
    }

    static Manifest parseManifest(String json) {
        try {
            Map<String, Object> root = MiniJson.obj(MiniJson.parse(json));
            if (root == null) {
                return null;
            }
            int schema = MiniJson.numInt(root, "schemaVersion", 0);
            String generatedAt = MiniJson.str(root, "generatedAt", "");
            List<Object> list = MiniJson.arr(root.get("packs"));
            List<PackMeta> packs = new ArrayList<>();
            if (list != null) {
                for (Object o : list) {
                    PackMeta p = fromMap(MiniJson.obj(o));
                    if (p != null) {
                        packs.add(p);
                    }
                }
            }
            return new Manifest(schema, generatedAt, packs);
        } catch (RuntimeException e) {
            return null;
        }
    }

    static boolean validId(String id) {
        if (id == null || id.isEmpty() || id.length() > 32) {
            return false;
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    static String formatBytes(long bytes) {
        if (bytes >= 1048576L) {
            long tenths = (bytes * 10L) / 1048576L;
            return (tenths / 10L) + "." + (tenths % 10L) + " MB";
        }
        long kb = Math.max(1L, (bytes + 512L) / 1024L);
        return kb + " KB";
    }

    static final class Manifest {
        final int schemaVersion;
        final String generatedAt;
        final List<PackMeta> packs;

        Manifest(int schemaVersion, String generatedAt, List<PackMeta> packs) {
            this.schemaVersion = schemaVersion;
            this.generatedAt = generatedAt;
            this.packs = packs;
        }
    }
}
