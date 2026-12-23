package com.zkerhub.link.app;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure-Java speed-camera alert engine (A6 P3 + Phase 2, DECISIONS S126a, S126c, S126e, S126i–S126o).
 * Combines {@link CameraAhead} with driver camera settings, speed/limit state, and off-switches
 * (Gear P, Snooze, Hide everything, Global chime off, Visual off) to produce a {@link CameraState},
 * decide immediate camera chimes, track spoken TTS triggers, and honour S126m ("Stay unmute until passed").
 */
final class CameraEngine {
    static final int MOBILE_HIDE = 0;
    static final int MOBILE_OVER = 1;
    static final int MOBILE_SHOW = 2;

    /** Driver camera preferences snapshot. */
    static final class Config {
        boolean on = true;
        boolean fixed = true;
        boolean redLight = true;
        /** {@link #MOBILE_HIDE}, {@link #MOBILE_OVER} or {@link #MOBILE_SHOW}. */
        int mobileMode = MOBILE_SHOW;
        boolean myCameras = true;
        /** {@link CameraAhead#AUTO} (-1) or an index into {@link Theme#CAM_TRIGGER_CHOICES_M}. */
        int trigger = CameraAhead.AUTO;
        /** Over-limit margin near a camera in km/h (0, 5 or 10). */
        int marginKmh = 0;
        boolean unknownBothWays = true;
        boolean hud = true;
        boolean hudDist = true;
        boolean chime = true;
        /** Also chime on approach even when driving at or below the speed limit. */
        boolean chimeAlways = false;
        /** False = chime once per camera; true = repeat every {@link Theme#CAM_REPEAT_GAP_MS} while over limit. */
        boolean repeatUntilClear = false;
        /** Own camera chime volume in percent (S126c item 4: 10..100 %, default 80 %). */
        int volume = Theme.CAM_VOLUME_DEF;
        /** Selected visual look (0..6, default 0 Icon & distance, S126i/S126j). */
        int look = Theme.CAM_LOOK_ICON_DIST;
        /** Banner position on screen (0..100 %, S126j). */
        int bannerX = Theme.CAM_BANNER_X_DEF;
        int bannerY = Theme.CAM_BANNER_Y_DEF;
        /** Banner position on HUD (0..100 %, S126j). */
        int hudBannerX = Theme.CAM_HUD_BANNER_X_DEF;
        int hudBannerY = Theme.CAM_HUD_BANNER_Y_DEF;
        /** Optional Android TTS spoken alert (S126c item 5, default off). */
        boolean spoken = false;
    }

    private final CameraAhead ahead;
    private final Anim.Clock clock;
    private Config config = new Config();
    private final Set<Long> chimedIds = new HashSet<>();
    private final Set<Long> spokenIds = new HashSet<>();
    private long lastChimeMs = Long.MIN_VALUE;
    /** S126m: camera recently muted from the rail stays shown as "Muted" until passed even if a 2nd camera is in range. */
    private long railMutedId;
    private CameraState state = CameraState.NONE;
    private CameraState hudState = CameraState.NONE;
    private String pendingSpeech;
    private double lastLat = Double.NaN;
    private double lastLon = Double.NaN;
    private double lastHeading = Double.NaN;
    private double lastGpsKmh = Double.NaN;
    private int lastTriggerM = Theme.CAM_TRIGGER_EXPRESSWAY_M;

    CameraEngine(CameraFile file, Anim.Clock clock) {
        this.ahead = new CameraAhead(file, clock);
        this.clock = clock;
        applyAheadConfig();
    }

    void setConfig(Config next) {
        config = next == null ? new Config() : next;
        applyAheadConfig();
    }

    private void applyAheadConfig() {
        CameraAhead.Config c = new CameraAhead.Config();
        c.trigger = config.trigger;
        c.unknownBothWays = config.unknownBothWays;
        c.fixed = config.fixed;
        c.redLight = config.redLight;
        c.mobile = config.mobileMode != MOBILE_HIDE;
        c.myCameras = config.myCameras;
        ahead.setConfig(c);
    }

    void setMuted(Set<Long> ids) {
        ahead.setMuted(ids);
        if (railMutedId != 0 && (ids == null || !ids.contains(railMutedId))) {
            railMutedId = 0;
        }
    }

    /** Records that the driver just muted {@code cameraId} from the rail (S126m: stays unmute-able until passed). */
    void noteRailMuted(long cameraId) {
        railMutedId = cameraId;
    }

    void setUserCameras(List<CameraStore.UserCamera> users) {
        ahead.setUserCameras(users);
    }

    /** Hot-swaps the active region's speed-camera dataset when switching or updating map packs. */
    void setFile(CameraFile next) {
        if (ahead.setFile(next)) {
            state = CameraState.NONE;
            hudState = CameraState.NONE;
        }
    }

    /** Records a GPS fix and updates the camera-ahead window. */
    void onFix(double lat, double lon, double headingDeg, double gpsKmh, int limitKmh) {
        if (!Double.isNaN(lat) && !Double.isNaN(lon)) {
            lastLat = lat;
            lastLon = lon;
            lastHeading = headingDeg;
            lastGpsKmh = gpsKmh;
        }
        lastTriggerM = activeTriggerM(limitKmh);
        if (!config.on) {
            return;
        }
        ahead.onFix(lat, lon, headingDeg, gpsKmh, limitKmh);
        drainPassed();
    }

    private int activeTriggerM(int limitKmh) {
        if (config.trigger != CameraAhead.AUTO && config.trigger >= 0 && config.trigger < Theme.CAM_TRIGGER_CHOICES_M.length) {
            return Theme.CAM_TRIGGER_CHOICES_M[config.trigger];
        }
        return limitKmh < 0 || limitKmh >= Theme.CAM_EXPRESSWAY_MIN_KMH
                ? Theme.CAM_TRIGGER_EXPRESSWAY_M : Theme.CAM_TRIGGER_OTHER_M;
    }

    double lastLat() {
        return lastLat;
    }

    double lastLon() {
        return lastLon;
    }

    double lastHeading() {
        return lastHeading;
    }

    double lastGpsKmh() {
        return lastGpsKmh;
    }

    boolean hasFix() {
        return !Double.isNaN(lastLat) && !Double.isNaN(lastLon);
    }

    private void drainPassed() {
        List<Long> passed = ahead.takePassed();
        if (!passed.isEmpty()) {
            chimedIds.removeAll(passed);
            spokenIds.removeAll(passed);
            if (railMutedId != 0 && passed.contains(railMutedId)) {
                railMutedId = 0;
            }
        }
    }

    /**
     * Evaluates the current camera alert state and returns {@code true} if an immediate camera chime
     * should play right now (S126k: skips "Minimum time over"; S126o: respects Park, Snooze, Hide,
     * Global chime off, Visual off). Also queues a spoken TTS phrase once per camera when enabled.
     */
    boolean evaluate(double speedKmh, int limitKmh, boolean limitFresh,
            boolean parked, boolean hidden, boolean snoozed, boolean globalChimeOn, boolean visualOn) {
        drainPassed();
        if (!config.on || parked || hidden) {
            state = CameraState.NONE;
            hudState = CameraState.NONE;
            return false;
        }
        List<CameraAhead.Camera> list = ahead.ahead();
        if (list.isEmpty()) {
            state = CameraState.NONE;
            hudState = CameraState.NONE;
            return false;
        }
        int trigM = activeTriggerM(limitFresh ? limitKmh : CameraAhead.NO_LIMIT);
        lastTriggerM = trigM;
        boolean overNow = limitFresh && limitKmh > 0 && !Double.isNaN(speedKmh)
                && Math.floor(speedKmh + 0.5) > limitKmh + config.marginKmh;

        // Pick nearest active unmuted camera (for HUD, chime, speech, and rail unless railMutedId is still in range)
        CameraAhead.Camera activeCam = null;
        CameraAhead.Camera heldMuted = null;
        for (CameraAhead.Camera c : list) {
            if (c.muted) {
                if (railMutedId != 0 && c.id == railMutedId) {
                    heldMuted = c;
                }
                continue;
            }
            if (!c.redLight && !c.user && c.type == CameraFile.TYPE_MOBILE && config.mobileMode == MOBILE_OVER && !overNow) {
                continue;
            }
            if (activeCam == null) {
                activeCam = c;
            }
        }
        if (activeCam == null) {
            CameraAhead.Camera mutedCam = heldMuted != null ? heldMuted : (list.get(0).muted ? list.get(0) : null);
            if (mutedCam != null) {
                state = buildState(mutedCam, trigM, true, false, false, false, false);
                hudState = CameraState.NONE;
                return false;
            }
            state = CameraState.NONE;
            hudState = CameraState.NONE;
            return false;
        }
        boolean over = overNow;
        boolean warnVisual = over && visualOn && !snoozed;
        boolean hudShow = config.hud;
        boolean hudDist = config.hud && config.hudDist;
        CameraState live = buildState(activeCam, trigM, false, over, warnVisual, hudShow, hudDist);
        hudState = live;
        // S126m: if driver just muted a camera on the rail and it has not been passed yet, keep showing it as muted on the rail so a 2nd tap unmutes it while the next camera still warns on HUD & chime
        state = heldMuted != null
                ? buildState(heldMuted, trigM, true, false, false, hudShow, hudDist)
                : live;

        // Camera chime and spoken alert operate independently of the speed-limit chime switch (Snooze still silences both)
        if (config.spoken && !snoozed && !spokenIds.contains(activeCam.id)) {
            spokenIds.add(activeCam.id);
            pendingSpeech = live.spokenPhrase();
        }
        if ((!over && !config.chimeAlways) || snoozed || !config.chime) {
            return false;
        }
        long now = clock.now();
        if (!chimedIds.contains(activeCam.id)) {
            chimedIds.add(activeCam.id);
            lastChimeMs = now;
            return true;
        }
        if (over && config.repeatUntilClear && (lastChimeMs == Long.MIN_VALUE || now - lastChimeMs >= Theme.CAM_REPEAT_GAP_MS)) {
            lastChimeMs = now;
            return true;
        }
        return false;
    }

    private CameraState buildState(CameraAhead.Camera c, int trigM, boolean muted, boolean over,
            boolean warnVisual, boolean hudShow, boolean hudDist) {
        return new CameraState(true, c.id, c.type, c.redLight, c.user, c.shownM, trigM,
                muted, over, warnVisual, hudShow, hudDist, config.look,
                config.bannerX, config.bannerY, config.hudBannerX, config.hudBannerY);
    }

    /** Returns and clears any pending spoken TTS phrase queued by {@link #evaluate}, or null. */
    String takePendingSpeech() {
        String out = pendingSpeech;
        pendingSpeech = null;
        return out;
    }

    /** The latest camera state for the centre-screen rail. */
    CameraState state() {
        return state;
    }

    /** The latest camera state for the HUD (still shows next unmuted camera even when S126m holds a muted one on the rail). */
    CameraState hudState() {
        return hudState;
    }

    /** Configured camera chime volume (10..100 %, S126c item 4). */
    int volume() {
        return config.volume;
    }

    /** True while an unmuted camera is active ahead. */
    boolean inZone() {
        return hudState.active && !hudState.muted;
    }

    /** Sample camera state for the "Test camera alert" preview in Settings using the user's chosen look & banner position. */
    static CameraState previewState(Config cfg) {
        Config c = cfg == null ? new Config() : cfg;
        return new CameraState(true, 0, CameraFile.TYPE_FIXED, false, false,
                Theme.CAM_PREVIEW_DIST_M, Theme.CAM_TRIGGER_EXPRESSWAY_M, false, true, true,
                c.hud, c.hud && c.hudDist, c.look, c.bannerX, c.bannerY, c.hudBannerX, c.hudBannerY);
    }

    /** Backwards-compatible overload for tests. */
    static CameraState previewState(boolean hud, boolean hudDist) {
        Config c = new Config();
        c.hud = hud;
        c.hudDist = hudDist;
        return previewState(c);
    }

    /** Parses a {@link Config} from stored settings map. */
    static Config fromStored(java.util.Map<String, ?> map) {
        Config c = new Config();
        c.on = SettingsCodec.bool(map, SettingsCodec.CAM_ON, true);
        c.fixed = SettingsCodec.bool(map, SettingsCodec.CAM_FIXED, true);
        c.redLight = SettingsCodec.bool(map, SettingsCodec.CAM_RED_LIGHT, true);
        int mob = SettingsCodec.integer(map, SettingsCodec.CAM_MOBILE, MOBILE_SHOW);
        c.mobileMode = mob < MOBILE_HIDE || mob > MOBILE_SHOW ? MOBILE_SHOW : mob;
        c.myCameras = SettingsCodec.bool(map, SettingsCodec.CAM_MY, true);
        int trig = SettingsCodec.integer(map, SettingsCodec.CAM_TRIGGER, CameraAhead.AUTO);
        c.trigger = trig < CameraAhead.AUTO || trig >= Theme.CAM_TRIGGER_CHOICES_M.length ? CameraAhead.AUTO : trig;
        int margin = SettingsCodec.integer(map, SettingsCodec.CAM_MARGIN, 0);
        c.marginKmh = margin == 5 || margin == 10 ? margin : 0;
        c.unknownBothWays = SettingsCodec.bool(map, SettingsCodec.CAM_UNKNOWN, true);
        c.hud = SettingsCodec.bool(map, SettingsCodec.CAM_HUD, true);
        c.hudDist = SettingsCodec.bool(map, SettingsCodec.CAM_HUD_DIST, true);
        c.chime = SettingsCodec.bool(map, SettingsCodec.CAM_CHIME, true);
        c.chimeAlways = SettingsCodec.bool(map, SettingsCodec.CAM_CHIME_ALWAYS, false);
        c.repeatUntilClear = SettingsCodec.bool(map, SettingsCodec.CAM_REPEAT, false);
        c.volume = Math.max(Options.VOLUME_MIN, Math.min(Options.VOLUME_MAX,
                SettingsCodec.integer(map, SettingsCodec.CAM_VOLUME, Theme.CAM_VOLUME_DEF)));
        int look = SettingsCodec.integer(map, SettingsCodec.CAM_LOOK, Theme.CAM_LOOK_ICON_DIST);
        c.look = look < 0 || look >= Theme.CAM_LOOK_NAMES.length ? Theme.CAM_LOOK_ICON_DIST : look;
        c.bannerX = clampPct(SettingsCodec.integer(map, SettingsCodec.CAM_BANNER_X, Theme.CAM_BANNER_X_DEF));
        c.bannerY = clampPct(SettingsCodec.integer(map, SettingsCodec.CAM_BANNER_Y, Theme.CAM_BANNER_Y_DEF));
        c.hudBannerX = clampPct(SettingsCodec.integer(map, SettingsCodec.CAM_HUD_BANNER_X, Theme.CAM_HUD_BANNER_X_DEF));
        c.hudBannerY = clampPct(SettingsCodec.integer(map, SettingsCodec.CAM_HUD_BANNER_Y, Theme.CAM_HUD_BANNER_Y_DEF));
        c.spoken = SettingsCodec.bool(map, SettingsCodec.CAM_SPOKEN, false);
        return c;
    }

    private static int clampPct(int v) {
        return Math.max(0, Math.min(Theme.PERCENT, v));
    }
}
