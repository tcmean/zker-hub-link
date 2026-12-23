package com.zkerhub.link.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.CRC32;

/**
 * The offline speed-camera file (sg_cameras.bin, format version 2, built by tools/speed-cameras, DECISIONS S126f to S126h).
 * Pure Java: it knows nothing of Android, the network or the car. A file that fails any check is refused with an
 * {@link IOException} whose message says why (the About screen shows it), so the cameras stay off and nothing crashes.
 * Contains data from data.gov.sg (Singapore Open Data Licence) and OpenStreetMap contributors (ODbL).
 *
 * <p>Layout, little-endian: a 32-byte header (magic "SGCM", u16 version, u16 flags, u32 build date, u32 speed-camera list
 * date, u32 mobile-site list date, u32 OSM date, u32 record count, u32 CRC32 of every byte but these last four), then
 * 20-byte records sorted by latitude (i32 lat, i32 lon in micro-degrees, u8 type and red-light flag, u8 sources, u16 bearing,
 * u64 id). The sort is what {@link #lowerBound} searches.
 */
public final class CameraFile {
    public static final int TYPE_FIXED = 0;
    public static final int TYPE_MOBILE = 1;
    public static final int TYPE_RED_LIGHT = 2;
    /** User-added camera ("My cameras", S126e): stored in app preferences, never in sg_cameras.bin. */
    public static final int TYPE_USER = 3;
    /** The bearing of a camera whose direction of travel is not known. */
    public static final int BEARING_UNKNOWN = -1;

    private static final int HEADER_BYTES = 32;
    private static final int RECORD_BYTES = 20;
    private static final int VERSION = 2;
    private static final int CRC_AT = 28;
    private static final int COUNT_AT = 24;
    private static final int TYPE_MASK = 0x7f;
    private static final int RED_FLAG = 0x80;
    private static final int BEARING_NONE = 0xffff;
    private static final int MAX_BEARING = 359;
    private static final int MAX_RECORDS = 100000;
    private static final int BUFFER_BYTES = 1 << 16;
    private static final int BYTE = 0xff;
    private static final long U32 = (1L << 32) - 1;

    private final int buildDate;
    private final int speedDate;
    private final int mobileDate;
    private final int osmDate;
    private final int[] lat;
    private final int[] lon;
    private final byte[] type;
    private final boolean[] redLight;
    private final byte[] sources;
    private final short[] bearing;
    private final long[] id;

    /** The record count and the OSM date from the header alone, or null when it is not a camera file. */
    static int[] head(InputStream in) throws IOException {
        byte[] b = new byte[HEADER_BYTES];
        for (int got = 0; got < HEADER_BYTES;) {
            int n = in.read(b, got, HEADER_BYTES - got);
            if (n < 0) {
                return null;
            }
            got += n;
        }
        if (b[0] != 'S' || b[1] != 'G' || b[2] != 'C' || b[3] != 'M' || u16(b, 4) != VERSION) {
            return null;
        }
        return new int[] {(int) u32(b, COUNT_AT), (int) u32(b, 20)};
    }

    private CameraFile(byte[] b, boolean emptyAllowed) throws IOException {
        if (b.length < HEADER_BYTES) {
            throw new IOException("Camera file is too short (" + b.length + " bytes)");
        }
        if (b[0] != 'S' || b[1] != 'G' || b[2] != 'C' || b[3] != 'M') {
            throw new IOException("Camera file has the wrong magic");
        }
        int version = u16(b, 4);
        if (version != VERSION) {
            throw new IOException("Camera file version " + version + " is not supported (needs " + VERSION + ")");
        }
        long count = u32(b, COUNT_AT);
        if (count == 0 && !emptyAllowed) {
            throw new IOException("Camera file holds no cameras");
        }
        if (count > MAX_RECORDS || b.length != HEADER_BYTES + count * RECORD_BYTES) {
            throw new IOException("Camera file size does not match its " + count + " records (" + b.length + " bytes)");
        }
        CRC32 crc = new CRC32();
        crc.update(b, 0, CRC_AT);
        crc.update(b, HEADER_BYTES, b.length - HEADER_BYTES);
        if (crc.getValue() != u32(b, CRC_AT)) {
            throw new IOException("Camera file is damaged (checksum mismatch)");
        }
        buildDate = (int) u32(b, 8);
        speedDate = (int) u32(b, 12);
        mobileDate = (int) u32(b, 16);
        osmDate = (int) u32(b, 20);
        int n = (int) count;
        lat = new int[n];
        lon = new int[n];
        type = new byte[n];
        redLight = new boolean[n];
        sources = new byte[n];
        bearing = new short[n];
        id = new long[n];
        for (int i = 0; i < n; i++) {
            int at = HEADER_BYTES + i * RECORD_BYTES;
            lat[i] = (int) u32(b, at);
            lon[i] = (int) u32(b, at + 4);
            int t = b[at + 8] & BYTE;
            int bear = u16(b, at + 10);
            if ((t & TYPE_MASK) > TYPE_RED_LIGHT) {
                throw new IOException("Camera " + i + " has an unknown type");
            }
            if (bear != BEARING_NONE && bear > MAX_BEARING) {
                throw new IOException("Camera " + i + " has a bearing above 359");
            }
            if (i > 0 && lat[i] < lat[i - 1]) {
                throw new IOException("Camera file is not sorted by latitude");
            }
            type[i] = (byte) (t & TYPE_MASK);
            redLight[i] = (t & RED_FLAG) != 0 || (t & TYPE_MASK) == TYPE_RED_LIGHT;
            sources[i] = b[at + 9];
            bearing[i] = (short) (bear == BEARING_NONE ? BEARING_UNKNOWN : bear);
            long v = 0;
            for (int k = 7; k >= 0; k--) {
                v = (v << 8) | (b[at + 12 + k] & BYTE);
            }
            id[i] = v;
        }
    }

    public static CameraFile parse(byte[] bytes) throws IOException {
        return new CameraFile(bytes, false);
    }

    public static CameraFile load(InputStream in) throws IOException {
        return parse(bytes(in));
    }

    private static byte[] bytes(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(BUFFER_BYTES);
        byte[] buf = new byte[BUFFER_BYTES];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    /** A pack's camera file: with no records it is valid only when its pack.json says so. */
    static CameraFile load(InputStream in, int camerasFormat) throws IOException {
        return new CameraFile(bytes(in), camerasFormat >= PackMeta.CAMERAS_FORMAT_EMPTY);
    }

    private static int u16(byte[] b, int at) {
        return (b[at] & BYTE) | (b[at + 1] & BYTE) << 8;
    }

    private static long u32(byte[] b, int at) {
        return (u16(b, at) | (long) u16(b, at + 2) << 16) & U32;
    }

    public int count() {
        return lat.length;
    }

    /** Dates as yyyymmdd; 0 means the source was missing. */
    public int buildDate() {
        return buildDate;
    }

    public int speedListDate() {
        return speedDate;
    }

    public int mobileListDate() {
        return mobileDate;
    }

    public int osmDate() {
        return osmDate;
    }

    public int latE6(int i) {
        return lat[i];
    }

    public int lonE6(int i) {
        return lon[i];
    }

    /** {@link #TYPE_FIXED}, {@link #TYPE_MOBILE} or {@link #TYPE_RED_LIGHT}. */
    public int type(int i) {
        return type[i];
    }

    /** True for a red-light camera and for a fixed one that absorbed a red-light record (S126f). */
    public boolean redLight(int i) {
        return redLight[i];
    }

    /** Bit 1 data.gov.sg speed list, 2 data.gov.sg mobile sites, 4 OSM. */
    public int sources(int i) {
        return sources[i] & BYTE;
    }

    /** Direction of travel the camera enforces, degrees 0 to 359, or {@link #BEARING_UNKNOWN}. */
    public int bearing(int i) {
        return bearing[i];
    }

    /** The stable id, the key for the per-camera mute. */
    public long id(int i) {
        return id[i];
    }

    /** The first record whose latitude is at least {@code latE6}; {@link #count} when there is none. */
    public int lowerBound(int latE6) {
        int lo = 0;
        int hi = lat.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (lat[mid] < latE6) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }
}
