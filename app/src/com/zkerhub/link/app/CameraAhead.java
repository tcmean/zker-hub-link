package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which speed cameras are ahead of the car, and whether it is in a camera zone (DECISIONS S126o rows 1 to 4 and 9).
 * Pure Java: fixes come in through {@link #onFix}, time from the {@link Anim.Clock} it is given. Every number is a
 * {@link Theme} token. Not thread safe: call it from one thread.
 *
 * <p>A camera is ahead when it is in front of the car, within {@link Theme#CAM_CORRIDOR_M} either side of the car's line,
 * the car's heading is within {@link Theme#CAM_BEARING_TOL_DEG} of the camera's direction of travel, and it is no farther
 * than the trigger distance. It stays ahead until the trigger distance plus {@link Theme#CAM_ZONE_HYST_M}, and is passed
 * when it is more than {@link Theme#CAM_PASSED_M} behind or has left the corridor. A passed camera is not matched again
 * until the car has left its search window. Below {@link DriveController#MIN_HEADING_KMH}, or with no heading or speed,
 * the last state is held; with no fix for {@link Theme#CAM_GPS_HOLD_MS} it is cleared (no dead reckoning).
 */
final class CameraAhead {
    /** {@link Config#trigger}: the warning distance follows the road (300 m on an expressway, else 150 m). */
    static final int AUTO = -1;
    /** The limit argument of {@link #onFix} when no limit is known. */
    static final int NO_LIMIT = -1;

    private static final double M_PER_DEG = 111195;
    private static final double MICRO = 1e-6;
    private static final double HALF_TURN_DEG = 180;
    private static final double FULL_TURN_DEG = 360;
    private static final long NONE = Long.MIN_VALUE;

    /** What the driver chose; the caller hands in a new one when a setting changes. */
    static final class Config {
        /** {@link #AUTO}, or an index into {@link Theme#CAM_TRIGGER_CHOICES_M}. */
        int trigger = AUTO;
        /** A camera of unknown direction: warn both ways (true) or skip it (false). */
        boolean unknownBothWays = true;
        boolean fixed = true;
        boolean mobile = true;
        boolean redLight = true;
        /** User-added "My cameras" (S126e). */
        boolean myCameras = true;
    }

    /** One camera ahead, as of the last fix. */
    static final class Camera {
        final int record;
        final long id;
        final int type;
        final boolean redLight;
        final boolean user;
        /** Straight-line distance, metres. */
        final double distanceM;
        /** The distance rounded to {@link Theme#CAM_DIST_STEP_M}, as shown. */
        final int shownM;
        final boolean muted;

        Camera(int record, long id, int type, boolean redLight, double distanceM, boolean muted) {
            this(record, id, type, redLight, false, distanceM, muted);
        }

        Camera(int record, long id, int type, boolean redLight, boolean user, double distanceM, boolean muted) {
            this.record = record;
            this.id = id;
            this.type = type;
            this.redLight = redLight;
            this.user = user;
            this.distanceM = distanceM;
            this.shownM = (int) (Math.floor(distanceM / Theme.CAM_DIST_STEP_M + 0.5) * Theme.CAM_DIST_STEP_M);
            this.muted = muted;
        }
    }

    private CameraFile file;
    private final Anim.Clock clock;
    private final double windowM;
    private Config config = new Config();
    private Set<Long> muted = new HashSet<>();
    private List<CameraStore.UserCamera> userCameras = new ArrayList<>();
    private long lastFix = NONE;
    private final Map<Integer, Long> tracking = new HashMap<>();
    private final Set<Integer> passed = new HashSet<>();
    private final List<Camera> ahead = new ArrayList<>();
    private final List<Long> newlyPassed = new ArrayList<>();
    private int scanned;

    CameraAhead(CameraFile file, Anim.Clock clock) {
        this.file = file;
        this.clock = clock;
        int most = Math.max(Theme.CAM_TRIGGER_EXPRESSWAY_M, Theme.CAM_TRIGGER_OTHER_M);
        for (int m : Theme.CAM_TRIGGER_CHOICES_M) {
            most = Math.max(most, m);
        }
        this.windowM = most + Theme.CAM_ZONE_HYST_M;
    }

    void setConfig(Config next) {
        config = next;
    }

    /** The ids the driver muted. The set is read on every query, so the caller may change it between fixes. */
    void setMuted(Set<Long> ids) {
        muted = ids == null ? new HashSet<Long>() : ids;
    }

    /** User-added "My cameras" (S126e). */
    void setUserCameras(List<CameraStore.UserCamera> list) {
        userCameras = list == null ? new ArrayList<CameraStore.UserCamera>() : new ArrayList<>(list);
    }

    /**
     * Hot-swaps the active region's camera dataset and clears stale per-record tracking state; the file it already has changes
     * nothing (R74). Returns whether it was another.
     */
    boolean setFile(CameraFile next) {
        if (next == file) {
            return false;
        }
        this.file = next;
        tracking.clear();
        passed.clear();
        ahead.clear();
        newlyPassed.clear();
        return true;
    }

    /** Records looked at by the last fix; a test checks it stays far below the file size. */
    int scanned() {
        return scanned;
    }

    /**
     * One GPS fix. {@code headingDeg} and {@code kmh} may be NaN; {@code limitKmh} is {@link #NO_LIMIT} when none is known.
     * A fix without a position is not a fix.
     */
    void onFix(double lat, double lon, double headingDeg, double kmh, int limitKmh) {
        if (Double.isNaN(lat) || Double.isNaN(lon)) {
            return;
        }
        long now = clock.now();
        expire(now);
        lastFix = now;
        if (Double.isNaN(headingDeg) || Double.isNaN(kmh) || kmh < DriveController.MIN_HEADING_KMH) {
            return; // parked or no heading: hold the last state (S126o 9)
        }
        match(lat, lon, headingDeg, trigger(limitKmh));
    }

    private int trigger(int limitKmh) {
        if (config.trigger != AUTO) {
            return Theme.CAM_TRIGGER_CHOICES_M[config.trigger];
        }
        // No road class in the app: a posted limit of 80 or more stands for an expressway, no limit counts as one (S126o 1)
        return limitKmh < 0 || limitKmh >= Theme.CAM_EXPRESSWAY_MIN_KMH ? Theme.CAM_TRIGGER_EXPRESSWAY_M : Theme.CAM_TRIGGER_OTHER_M;
    }

    private void match(double lat, double lon, double heading, int trigger) {
        double cosLat = Math.cos(Math.toRadians(lat));
        double dLat = windowM / M_PER_DEG;
        double dLon = windowM / (M_PER_DEG * cosLat);
        int loLat = (int) Math.floor((lat - dLat) / MICRO);
        int loLon = (int) Math.floor((lon - dLon) / MICRO);
        int hiLon = (int) Math.ceil((lon + dLon) / MICRO);
        int hiLat = (int) Math.ceil((lat + dLat) / MICRO);
        double sin = Math.sin(Math.toRadians(heading));
        double cos = Math.cos(Math.toRadians(heading));
        Map<Integer, Long> nextTracking = new HashMap<>();
        Set<Integer> nextPassed = new HashSet<>();
        List<Camera> nextAhead = new ArrayList<>();
        scanned = 0;
        if (file != null) {
            int from = file.lowerBound(loLat);
            for (int i = from; i < file.count() && file.latE6(i) <= hiLat; i++) {
                scanned++;
                if (file.lonE6(i) < loLon || file.lonE6(i) > hiLon || !categoryOn(i)) {
                    continue;
                }
                matchOne(i, file.id(i), file.latE6(i), file.lonE6(i), file.type(i), file.redLight(i), false,
                        file.bearing(i), lat, lon, cosLat, sin, cos, heading, trigger, nextTracking, nextPassed, nextAhead);
            }
        }
        if (config.myCameras && !userCameras.isEmpty()) {
            for (int idx = 0; idx < userCameras.size(); idx++) {
                CameraStore.UserCamera u = userCameras.get(idx);
                if (u.latE6 < loLat || u.latE6 > hiLat || u.lonE6 < loLon || u.lonE6 > hiLon) {
                    continue;
                }
                int key = -(idx + 1);
                matchOne(key, u.id, u.latE6, u.lonE6, u.type, u.type == CameraFile.TYPE_RED_LIGHT, true,
                        u.bearing, lat, lon, cosLat, sin, cos, heading, trigger, nextTracking, nextPassed, nextAhead);
            }
        }
        // S126q: any previously tracked camera that is no longer tracked (turned >30 deg away, left corridor,
        // passed >15 m behind, left trigger+hyst, left search window, or category toggled off) is reported once via takePassed()
        for (Map.Entry<Integer, Long> prev : tracking.entrySet()) {
            if (!nextTracking.containsKey(prev.getKey())) {
                if (!newlyPassed.contains(prev.getValue())) {
                    newlyPassed.add(prev.getValue());
                }
            }
        }
        tracking.clear();
        tracking.putAll(nextTracking);
        passed.clear();
        passed.addAll(nextPassed);
        ahead.clear();
        ahead.addAll(nextAhead);
    }

    private void matchOne(int key, long id, int latE6, int lonE6, int type, boolean redLight, boolean user,
            int camBearing, double lat, double lon, double cosLat, double sin, double cos, double heading, int trigger,
            Map<Integer, Long> nextTracking, Set<Integer> nextPassed, List<Camera> nextAhead) {
        if (passed.contains(key)) {
            nextPassed.add(key);
            return;
        }
        double dx = (lonE6 * MICRO - lon) * M_PER_DEG * cosLat;
        double dy = (latE6 * MICRO - lat) * M_PER_DEG;
        double along = dx * sin + dy * cos;
        double cross = Math.abs(dx * cos - dy * sin);
        double dist = Math.sqrt(dx * dx + dy * dy);
        boolean bearingOk = bearingMatchesValue(camBearing, heading);
        if (tracking.containsKey(key)) {
            // S126p 1: once tracked inside the 20 m corridor, hold up to 20 + 10 = 30 m so lane changes / GPS jitter do not drop it
            if (along < -Theme.CAM_PASSED_M || cross > Theme.CAM_CORRIDOR_M + Theme.CAM_CORRIDOR_HYST_M) {
                nextPassed.add(key);
            } else if (bearingOk && dist <= trigger + Theme.CAM_ZONE_HYST_M) {
                nextTracking.put(key, id);
            }
        } else if (along > 0 && cross <= Theme.CAM_CORRIDOR_M && bearingOk && dist <= trigger) {
            nextTracking.put(key, id);
        }
        if (nextTracking.containsKey(key)) {
            nextAhead.add(new Camera(key, id, type, redLight, user, dist, false));
        }
    }

    private boolean categoryOn(int i) {
        if (file.redLight(i)) {
            return config.redLight;
        }
        return file.type(i) == CameraFile.TYPE_MOBILE ? config.mobile : config.fixed;
    }

    private boolean bearingMatchesValue(int b, double heading) {
        if (b == CameraFile.BEARING_UNKNOWN) {
            return config.unknownBothWays;
        }
        double diff = Math.abs(heading - b) % FULL_TURN_DEG;
        if (diff > HALF_TURN_DEG) {
            diff = FULL_TURN_DEG - diff;
        }
        return diff <= Theme.CAM_BEARING_TOL_DEG;
    }

    /** No fix for {@link Theme#CAM_GPS_HOLD_MS}: the camera state is cleared and tracked cameras report as passed (S126q). */
    private void expire(long now) {
        if (lastFix != NONE && now - lastFix > Theme.CAM_GPS_HOLD_MS) {
            for (Long id : tracking.values()) {
                if (!newlyPassed.contains(id)) {
                    newlyPassed.add(id);
                }
            }
            tracking.clear();
            passed.clear();
            ahead.clear();
            lastFix = NONE;
        }
    }

    /** The cameras ahead, nearest first, muted ones included and marked. */
    List<Camera> ahead() {
        expire(clock.now());
        List<Camera> out = new ArrayList<>();
        for (Camera c : ahead) {
            out.add(new Camera(c.record, c.id, c.type, c.redLight, c.user, c.distanceM, muted.contains(c.id)));
        }
        Collections.sort(out, new Comparator<Camera>() {
            @Override
            public int compare(Camera a, Camera b) {
                return Double.compare(a.distanceM, b.distanceM);
            }
        });
        return out;
    }

    /** The nearest camera ahead that is not muted, or null. */
    Camera nearest() {
        for (Camera c : ahead()) {
            if (!c.muted) {
                return c;
            }
        }
        return null;
    }

    /** True while an unmuted, enabled camera is ahead within the trigger distance (and not yet past the exit distance). */
    boolean inCameraZone() {
        return nearest() != null;
    }

    /** Ids of the cameras passed since the last call, muted ones included: a mute lasts until its camera is passed. */
    List<Long> takePassed() {
        expire(clock.now());
        List<Long> out = new ArrayList<>(newlyPassed);
        newlyPassed.clear();
        return out;
    }
}
