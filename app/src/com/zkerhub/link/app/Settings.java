package com.zkerhub.link.app;

/**
 * The warning engine's settings: an immutable value. Defaults are the † values of {@code settings-01.md} as listed
 * in DECISIONS S26. Build a changed copy with {@code toBuilder()}; {@code build()} clamps every value to its range.
 * All durations are whole milliseconds, all speeds whole km/h.
 */
final class Settings {
    /** The chime channels (S35): Navigation lowers the music under the chime, Warning is the alarm group. */
    static final int CHANNEL_NAVIGATION = 0;
    static final int CHANNEL_WARNING = 1;

    final boolean masterOn;
    final boolean marginPercent;
    /** 0-20, in km/h or in percent depending on {@link #marginPercent}. */
    final int margin;
    final int clearBy;
    final long minTimeMs;
    final long carStaleMs;
    final boolean gpsFallback;
    final long limitStaleMs;
    final boolean warnOnDefault;
    /** Whether the sign carries a "d" (guessed default) or "e" (corrected limit) badge on its ring (7 Dec list a). The warning rule does not read it. */
    final boolean signBadge;
    final boolean chimeOn;
    /** True: repeat while over the limit. False: one chime per episode. */
    final boolean chimeRepeat;
    final long chimeLengthMs;
    final long chimeGapMs;
    /** Which chime (its id, see ChimeCatalogue), and which channel it plays on. Both are read when a chime starts. */
    final int chimeSound;
    final int chimeChannel;
    final int volume;
    final boolean rising;
    final int risingStart;
    final int risingMax;
    /** Overspeed in km/h, above the warning point, at which the rising volume reaches its maximum. */
    final int risingAt;
    /** How long a quick-button snooze lasts, in minutes (S166). */
    final int snoozeMin;
    final long fadeMs;

    private Settings(Builder b) {
        masterOn = b.masterOn;
        marginPercent = b.marginPercent;
        margin = clamp(b.margin, 0, 20);
        clearBy = clamp(b.clearBy, Theme.CLEAR_BY_MIN, Theme.CLEAR_BY_MAX);
        minTimeMs = clamp(b.minTimeMs, 0, 3000);
        carStaleMs = clamp(b.carStaleMs, 1000, 5000);
        gpsFallback = b.gpsFallback;
        limitStaleMs = clamp(b.limitStaleMs, 5000, 60000);
        warnOnDefault = b.warnOnDefault;
        signBadge = b.signBadge;
        chimeOn = b.chimeOn;
        chimeRepeat = b.chimeRepeat;
        chimeLengthMs = clamp(b.chimeLengthMs, 200, 2000);
        chimeGapMs = clamp(b.chimeGapMs, 200, 10000);
        chimeSound = ChimeCatalogue.clamp(b.chimeSound);
        chimeChannel = clamp(b.chimeChannel, CHANNEL_NAVIGATION, CHANNEL_WARNING);
        volume = clamp(b.volume, 10, 100);
        rising = b.rising;
        risingStart = clamp(b.risingStart, 10, 100);
        risingMax = clamp(b.risingMax, 10, 100);
        risingAt = clamp(b.risingAt, 1, 30);
        snoozeMin = clamp(b.snoozeMin, Theme.SNOOZE_MIN_MIN, Theme.SNOOZE_MIN_MAX);
        fadeMs = clamp(b.fadeMs, Theme.FADE_MS_MIN, Theme.FADE_MS_MAX);
    }

    static Settings defaults() {
        return new Builder().build();
    }

    Builder toBuilder() {
        Builder b = new Builder();
        b.masterOn = masterOn;
        b.marginPercent = marginPercent;
        b.margin = margin;
        b.clearBy = clearBy;
        b.minTimeMs = minTimeMs;
        b.carStaleMs = carStaleMs;
        b.gpsFallback = gpsFallback;
        b.limitStaleMs = limitStaleMs;
        b.warnOnDefault = warnOnDefault;
        b.signBadge = signBadge;
        b.chimeOn = chimeOn;
        b.chimeRepeat = chimeRepeat;
        b.chimeLengthMs = chimeLengthMs;
        b.chimeGapMs = chimeGapMs;
        b.chimeSound = chimeSound;
        b.chimeChannel = chimeChannel;
        b.volume = volume;
        b.rising = rising;
        b.risingStart = risingStart;
        b.risingMax = risingMax;
        b.risingAt = risingAt;
        b.snoozeMin = snoozeMin;
        b.fadeMs = fadeMs;
        return b;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static long clamp(long v, long lo, long hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    static final class Builder {
        private boolean masterOn = true;
        private boolean marginPercent;
        private int margin;
        private int clearBy = 2;
        private long minTimeMs = 1000;
        private long carStaleMs = 2000;
        private boolean gpsFallback = true;
        private long limitStaleMs = 10000;
        private boolean warnOnDefault;
        private boolean signBadge = false;
        private boolean chimeOn = true;
        private boolean chimeRepeat = true;
        private long chimeLengthMs = 500;
        private long chimeGapMs = 5000;
        private int chimeSound;
        private int chimeChannel = CHANNEL_WARNING;
        private int volume = 60;
        private boolean rising;
        private int risingStart = 30;
        private int risingMax = 100;
        private int risingAt = 10;
        private int snoozeMin = Theme.SNOOZE_MIN_DEFAULT;
        private long fadeMs = 800;

        Builder masterOn(boolean v) { masterOn = v; return this; }
        Builder marginKmh(int v) { marginPercent = false; margin = v; return this; }
        Builder marginPercent(int v) { marginPercent = true; margin = v; return this; }
        Builder clearBy(int v) { clearBy = v; return this; }
        Builder minTimeMs(long v) { minTimeMs = v; return this; }
        Builder carStaleMs(long v) { carStaleMs = v; return this; }
        Builder gpsFallback(boolean v) { gpsFallback = v; return this; }
        Builder limitStaleMs(long v) { limitStaleMs = v; return this; }
        Builder warnOnDefault(boolean v) { warnOnDefault = v; return this; }
        Builder signBadge(boolean v) { signBadge = v; return this; }
        Builder chimeOn(boolean v) { chimeOn = v; return this; }
        Builder chimeRepeat(boolean v) { chimeRepeat = v; return this; }
        Builder chimeLengthMs(long v) { chimeLengthMs = v; return this; }
        Builder chimeGapMs(long v) { chimeGapMs = v; return this; }
        Builder chimeSound(int v) { chimeSound = v; return this; }
        Builder chimeChannel(int v) { chimeChannel = v; return this; }
        Builder volume(int v) { volume = v; return this; }
        Builder rising(boolean on, int start, int max, int at) {
            rising = on;
            risingStart = start;
            risingMax = max;
            risingAt = at;
            return this;
        }
        Builder snoozeMin(int v) { snoozeMin = v; return this; }
        Builder fadeMs(long v) { fadeMs = v; return this; }

        Settings build() {
            return new Settings(this);
        }
    }
}
