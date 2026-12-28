package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.List;

/**
 * The speed-limit warning state machine and chime scheduler (DECISIONS S26, as amended by S27 and S28). Pure Java, no
 * Android types, no clock: time comes only from the events, in whole milliseconds, and the output depends only on the
 * events and their timestamps (never on how fast they were delivered). Every event does a fixed amount of work and
 * the engine keeps no growing collection.
 *
 * <p>Not thread-safe: call it from one thread.</p>
 */
final class WarningEngine {
    /** GPS speed is stale when older than this. */
    static final long GPS_STALE_MS = 3000;
    static final int MAX_SPEED = 300;
    static final int MIN_LIMIT = 5;
    static final int MAX_LIMIT = 255;
    private static final long NONE = Long.MIN_VALUE;

    private Settings settings;
    private Output.State state = Output.State.OFF;
    private Output.Source source = Output.Source.NONE;
    private long lastTime = NONE;
    private int dropped;

    private long carTime = NONE;
    private int carSpeed;
    private long gpsTime = NONE;
    private int gpsSpeed;
    private long limitTime = NONE;
    private int limit;
    private boolean limitIsDefault;
    private Event.Gear gear = Event.Gear.UNKNOWN;
    private boolean muted;
    private boolean visualOn = true;
    private boolean shown = true;

    private long overSince;
    private long fadeStart;
    private boolean episodeChimed;
    private long lastChimeStart = NONE;
    private long lastChimeLength;
    /** Set while handling a switch-on or unmute: that deliberate action chimes at once, inside the gap (S32). */
    private boolean chimeNow;

    WarningEngine() {
        this(Settings.defaults());
    }

    WarningEngine(Settings settings) {
        this.settings = settings;
    }

    /**
     * The warning point T: the speed the driver may reach without a warning. Integer maths, so 15 % of 100 is exactly
     * 115 (a float product gives 114).
     */
    static int threshold(int limit, boolean percent, int margin) {
        if (percent) {
            return (int) (((long) limit * (100 + margin)) / 100);
        }
        return limit + margin;
    }

    Output onEvent(Event e) {
        if (e.time < lastTime) {
            return answer(e.time, new ArrayList<Output.Chime>(), false, true);
        }
        int rounded = 0;
        if (e.type == Event.Type.CAR_SPEED || e.type == Event.Type.GPS_SPEED) {
            if (Double.isNaN(e.speed) || Double.isInfinite(e.speed)) {
                return refuse(e);
            }
            double r = Math.floor(e.speed + 0.5);
            if (r < 0 || r > MAX_SPEED) {
                return refuse(e);
            }
            rounded = (int) r;
        } else if (e.type == Event.Type.LIMIT && !e.noLimit && (e.limit < MIN_LIMIT || e.limit > MAX_LIMIT)) {
            return refuse(e);
        } else if (e.type == Event.Type.SETTINGS && e.settings == null) {
            return refuse(e);
        }
        long now = e.time;
        lastTime = now;
        boolean cancel = false;
        if (e.type == Event.Type.CAR_SPEED) {
            carTime = now;
            carSpeed = rounded;
        } else if (e.type == Event.Type.GPS_SPEED) {
            gpsTime = now;
            gpsSpeed = rounded;
        } else if (e.type == Event.Type.LIMIT) {
            limitTime = now;
            limit = e.noLimit ? 0 : e.limit;
            limitIsDefault = e.flag;
            if (e.noLimit) {
                limitTime = NONE;
            }
        } else if (e.type == Event.Type.GEAR) {
            Event.Gear g = e.gear == null ? Event.Gear.UNKNOWN : e.gear;
            if (g == Event.Gear.P) {
                cancel = gear != Event.Gear.P;
                lastChimeStart = NONE;
            }
            gear = g;
        } else if (e.type == Event.Type.SETTINGS) {
            Settings old = settings;
            settings = e.settings;
            if (!settings.masterOn) {
                cancel = old.masterOn;
                lastChimeStart = NONE;
            }
            chimeNow = !old.chimeOn && settings.chimeOn;
            if (old.chimeOn && !settings.chimeOn) {
                cancel = true;
            }
        } else if (e.type == Event.Type.MUTE) {
            cancel = e.flag && !muted;
            chimeNow = !e.flag && muted;
            muted = e.flag;
        } else if (e.type == Event.Type.VISUAL) {
            visualOn = e.flag;
        } else if (e.type == Event.Type.DISPLAY) {
            cancel = !e.flag && shown;
            shown = e.flag;
        }
        List<Output.Chime> chimes = new ArrayList<>(1);
        evaluate(now, chimes);
        chimeNow = false;
        return answer(now, chimes, cancel, false);
    }

    private Output refuse(Event e) {
        return answer(e.time, new ArrayList<Output.Chime>(), false, true);
    }

    private Output answer(long time, List<Output.Chime> chimes, boolean cancel, boolean wasDropped) {
        if (wasDropped) {
            dropped++;
        }
        return new Output(time, state, source, visualOn, chimes, cancel, wasDropped, dropped);
    }

    private void evaluate(long now, List<Output.Chime> chimes) {
        boolean carFresh = carTime != NONE && now - carTime <= settings.carStaleMs;
        boolean gpsFresh = gpsTime != NONE && now - gpsTime <= GPS_STALE_MS;
        int speed = 0;
        if (carFresh) {
            source = Output.Source.CAR;
            speed = carSpeed;
        } else if (settings.gpsFallback && gpsFresh) {
            source = Output.Source.GPS;
            speed = gpsSpeed;
        } else {
            source = Output.Source.NONE;
        }

        if (gear == Event.Gear.P || !settings.masterOn || !shown) {
            toOff();
            return;
        }

        boolean limitUsable = limitTime != NONE && now - limitTime <= settings.limitStaleMs
                && (!limitIsDefault || settings.warnOnDefault);
        boolean valid = limitUsable && source != Output.Source.NONE;
        int t = threshold(limit, settings.marginPercent, settings.margin);
        boolean over = valid && speed > t;

        if (state == Output.State.FADING && now - fadeStart >= settings.fadeMs) {
            toOff();
        }
        if (state == Output.State.OFF && over) {
            state = Output.State.PENDING;
            overSince = now;
        }
        if (state == Output.State.PENDING) {
            if (!over) {
                toOff();
            } else if (now - overSince >= settings.minTimeMs) {
                state = Output.State.ON;
            }
        } else if (state == Output.State.ON) {
            if (!valid || speed <= t - settings.clearBy) {
                state = Output.State.FADING;
                fadeStart = now;
            }
        } else if (state == Output.State.FADING) {
            if (over) {
                state = Output.State.ON;
            }
        }

        if (state == Output.State.ON) {
            chime(now, speed - t, chimes);
        }
    }

    /** Ends the episode: the next time over the limit starts fresh. The chime memory is kept (S28). */
    private void toOff() {
        state = Output.State.OFF;
        episodeChimed = false;
    }

    private void chime(long now, int overspeed, List<Output.Chime> chimes) {
        if (!settings.chimeOn || muted || (!settings.chimeRepeat && episodeChimed)) {
            return;
        }
        if (!chimeNow && lastChimeStart != NONE && now - lastChimeStart < lastChimeLength + settings.chimeGapMs) {
            return;
        }
        chimes.add(new Output.Chime(now, volume(overspeed)));
        lastChimeStart = now;
        lastChimeLength = settings.chimeLengthMs;
        episodeChimed = true;
    }

    /** Volume in whole percent, sampled when the chime starts. Overspeed is measured from the warning point. */
    private int volume(int overspeed) {
        return volumeFor(settings, overspeed);
    }

    /** The volume of a chime at an overspeed under the given settings: the guided setup plays its test chimes with the same rule. */
    static int volumeFor(Settings settings, int overspeed) {
        if (!settings.rising) {
            return settings.volume;
        }
        int at = settings.risingAt;
        int os = Math.max(0, Math.min(at, overspeed));
        long num = (long) settings.risingStart * at + (long) (settings.risingMax - settings.risingStart) * os;
        int v = (int) ((2 * num + at) / (2L * at));
        return Math.min(v, settings.risingMax);
    }
}
