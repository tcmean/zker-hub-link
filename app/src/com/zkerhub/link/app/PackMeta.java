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
    /** 5 marks a pack with a limit above 150, which apps before 1.1.3 cannot read. */
    static final int SUPPORTED_LIMITS_FORMAT = 5;
    /** The format of a pack that names none, and of the built-in map. */
    static final int DEFAULT_LIMITS_FORMAT = 4;
    static final int SUPPORTED_CAMERAS_FORMAT = 3;
    /** The cameras format from which a camera file may hold no cameras. */
    static final int CAMERAS_FORMAT_EMPTY = 3;
    /** The format of a pack that names none, and of the built-in map, which must have cameras. */
    static final int DEFAULT_CAMERAS_FORMAT = 2;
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
    /** Roads and cameras of the pack's own country only (release-1-1-1 R5), -1 when the file does not say. */
    int homeRoadCount = -1;
    int homeCameraCount = -1;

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
                dataDate, DEFAULT_LIMITS_FORMAT, DEFAULT_CAMERAS_FORMAT, SUPPORTED_BG_FORMAT,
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
        int lf = MiniJson.numInt(m, "limitsFormat", DEFAULT_LIMITS_FORMAT);
        int cf = MiniJson.numInt(m, "camerasFormat", DEFAULT_CAMERAS_FORMAT);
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
        PackMeta out = new PackMeta(id, name, country, dataDate, lf, cf, bf, roads, cams, dlBytes, instBytes, sha, url,
                core, buf, coarse, fine, credits,
                lmNames.toArray(new String[0]), lmCoords.toArray(new double[0][]), false);
        out.homeRoadCount = MiniJson.numInt(m, "homeRoadCount", -1);
        out.homeCameraCount = MiniJson.numInt(m, "homeCameraCount", -1);
        return out;
    }

    /** A number as every map card writes it: thousands separated by commas. */
    static String count(int n) {
        String tail = "";
        int left = n;
        while (left >= 1000) {
            tail = "," + String.valueOf(1000 + left % 1000).substring(1) + tail;
            left /= 1000;
        }
        return left + tail;
    }

    /** The downloadable card's title: the country and the region, or one name when they are the same. */
    String cardTitle() {
        return country.isEmpty() || country.equals(name) ? name : country + " — " + name;
    }

    /** The road and camera counts to show: the own country's when the pack says them. */
    int shownRoads() {
        return homeRoadCount >= 0 ? homeRoadCount : roadCount;
    }

    int shownCameras() {
        return homeCameraCount >= 0 ? homeCameraCount : cameraCount;
    }

    /** A map without speed cameras (R71): a count of 0 means that only from format {@link #CAMERAS_FORMAT_EMPTY}. */
    boolean withoutCameras() {
        return camerasFormat >= CAMERAS_FORMAT_EMPTY && cameraCount == 0;
    }

    /** One country's share of the bundled map, from {@code res/raw/bundled_maps.json} (R6). */
    static final class Part {
        final String id;
        final String name;
        final int dataDate;
        final int roadCount;
        final int cameraCount;

        Part(String id, String name, int dataDate, int roadCount, int cameraCount) {
            this.id = id;
            this.name = name;
            this.dataDate = dataDate;
            this.roadCount = roadCount;
            this.cameraCount = cameraCount;
        }

        /** The Maps page block's first line. */
        String line() {
            return "Data " + CameraData.formatDate(dataDate) + " · " + count(roadCount) + " roads · " + count(cameraCount) + " cameras";
        }

        /** A download of this country from an earlier date, or from the broken builder (no own-country counts), is set aside (R46). */
        boolean supersedes(PackMeta download) {
            return download.id.equals(id) && (download.dataDate < dataDate || download.homeRoadCount < 0);
        }

        /** The block's second line (R30), the first that fits, or null for none. {@code installed} is this country's download. */
        String compare(PackMeta installed, Manifest manifest) {
            if (installed != null) {
                return supersedes(installed) ? USED_INSTEAD : "Downloaded map installed (" + CameraData.formatDate(installed.dataDate) + ").";
            }
            if (manifest == null) {
                return "Tap Check for updates to compare.";
            }
            PackMeta remote = find(manifest, id);
            if (remote == null) {
                return null;
            }
            if (!remote.formatSupported()) {
                return "The download needs a newer app version.";
            }
            String head = "Download (" + CameraData.formatDate(remote.dataDate) + "): ";
            if (remote.homeRoadCount < 0 || remote.homeCameraCount < 0) {
                return head + count(remote.roadCount) + " roads, incl. nearby border roads";
            }
            int roads = remote.homeRoadCount - roadCount;
            int cameras = remote.homeCameraCount - cameraCount;
            // A figure that is equal is left out (R38)
            String difference = roads == 0 && cameras == 0 ? "same roads and cameras"
                    : (roads == 0 ? "" : signed(roads) + " roads") + (roads == 0 || cameras == 0 ? "" : ", ")
                    + (cameras == 0 ? "" : signed(cameras) + " cameras");
            return head + difference + (remote.dataDate > dataDate ? ", newer data" : remote.dataDate < dataDate ? ", older data" : "");
        }

        private static String signed(int n) {
            return (n < 0 ? "-" : "+") + count(Math.abs(n));
        }
    }

    private static PackMeta find(Manifest manifest, String id) {
        for (PackMeta p : manifest.packs) {
            if (p.id.equals(id)) {
                return p;
            }
        }
        return null;
    }

    /** The Maps page's words for a download that is set aside (R47). */
    static final String NOT_USED = "Not used: the map in the app is newer or corrected. Update or remove this one.";

    /** The same, said in the bundled card's own block. */
    static final String USED_INSTEAD = "Used instead of your downloaded map, which is older or faulty.";

    /**
     * Whether a download is never chosen (R46): the bundled map is enabled, holds its country and is newer or corrected. With no
     * parts (bundled_maps.json unreadable) nothing is. The download stays on disk.
     */
    static boolean superseded(PackMeta download, List<Part> parts, boolean bundledOff) {
        if (bundledOff || download == null || download.bundled) {
            return false;
        }
        for (Part part : parts) {
            if (part.supersedes(download)) {
                return true;
            }
        }
        return false;
    }

    /** The bundled map's parts, empty when the text is missing or damaged. */
    static List<Part> parseBundled(String json) {
        List<Part> out = new ArrayList<>();
        try {
            Map<String, Object> root = MiniJson.obj(MiniJson.parse(json));
            if (root == null || MiniJson.numInt(root, "schemaVersion", 0) != 1) {
                return out;
            }
            for (Object o : MiniJson.arr(root.get("parts"))) {
                Map<String, Object> m = MiniJson.obj(o);
                Part p = new Part(MiniJson.str(m, "id", ""), MiniJson.str(m, "name", ""), MiniJson.numInt(m, "dataDate", 0),
                        MiniJson.numInt(m, "roadCount", -1), MiniJson.numInt(m, "cameraCount", -1));
                if (!validId(p.id) || p.name.isEmpty() || p.dataDate <= 0 || p.roadCount < 0 || p.cameraCount < 0) {
                    return new ArrayList<>();
                }
                out.add(p);
            }
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
        return out;
    }

    /** "Newer download for ..." for the parts whose download is newer and not installed, or null. */
    static String newerDownloads(List<Part> parts, Map<String, PackMeta> installed, Manifest manifest) {
        String names = "";
        for (Part part : parts) {
            PackMeta remote = manifest == null ? null : find(manifest, part.id);
            if (remote != null && !installed.containsKey(part.id) && remote.formatSupported() && remote.dataDate > part.dataDate) {
                names += (names.isEmpty() ? "" : " and ") + part.name;
            }
        }
        return names.isEmpty() ? null : "Newer download for " + names;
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
