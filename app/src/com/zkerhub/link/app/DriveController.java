package com.zkerhub.link.app;

import java.io.IOException;

/**
 * Joins the position and speed inputs, the offline OSM file and {@link WarningEngine}, and answers what the rail should
 * show (DECISIONS S47, S48). Pure Java: the clock and the chime are passed in. Every event is stamped with the clock at
 * the moment it is delivered (G9), so the engine never sees time go backwards. Call it from one thread.
 */
final class DriveController implements CarInputs.Sink {
    interface Clock extends Anim.Clock {
    }

    interface ChimeSink {
        /** Starts one chime. */
        void play(int volumePct, long lengthMs);

        /** CHIME_CANCEL: stops any chime that is playing. */
        void cancel();
    }

    /** Below this speed the direction of travel is not trusted, so OSM is asked without a heading (F10). */
    static final double MIN_HEADING_KMH = 5;
    private static final int NONE = -1;

    private OsmLimits osm;
    private final Clock clock;
    private final ChimeSink chimes;
    private final WarningEngine engine;
    private Settings settings;
    private Options options;
    private final Anim.Fx fx;
    private final Anim.Level cautionFx;
    private Output last;
    private boolean unavailable;
    private long gpsStamp = NONE;
    private double gpsKmh;
    private long carStamp = NONE;
    private double carKmh;
    private String carWhy;
    /** The last gear the car reported; unknown until it does (S144e). */
    private Event.Gear gear = Event.Gear.UNKNOWN;
    /** Whether the car is in P (S187b), and the switch that asks the sign to hide there. */
    private final ParkWatch park = new ParkWatch();
    private boolean showInP = true;
    /** The HUD double blink (overlimit-blink): its switch, read at each refresh from the stored setting, and its schedule. */
    private boolean hudDoubleBlink;
    private final DoubleBlink pairs = new DoubleBlink();
    /** The P hide as of the last {@link #state}: the double blink reads this copy, so the one predicate stays decided in {@link #pHidden} only (P6). */
    private boolean parkedNow;
    /** The engine's state at the last {@link #pairsSync}, to tell a return from FADING to ON. */
    private Output.State pairsState = Output.State.OFF;
    private long osmStamp = NONE;
    private int osmLimit;
    private boolean osmDefault;
    /** What the quick button has already told the engine (S67): the chime muted, the visual on, everything shown. */
    private boolean quickMuted;
    private boolean quickVisual = true;
    private boolean quickShown = true;
    private EditStore edits;
    private OsmLimits.Result osmResult;
    private boolean osmEdited;
    /** The sign's rest in each place (sign-fade, sign-no-limit): one of each for this drive, so a new drive starts at full with both timers at 0 (O20). */
    private final SignRest screenRest = new SignRest();
    private final SignRest hudRest = new SignRest();
    private final SignRest.Input restIn = new SignRest.Input();
    private SignRest.Place screenPlace = SignRest.Place.NONE;
    private SignRest.Place hudPlace = SignRest.Place.NONE;
    /** The rolling number of each place (sign-roll SR6): the clock and the gate live here, so the places roll together and the frame loop knows when nothing does. */
    private final RollSlot[] rolls = {new RollSlot(), new RollSlot(), new RollSlot()};
    private final boolean[] rollSeen = new boolean[SignRoll.PLACES];
    private int rollStyle = SignRoll.ONE_STEP;
    private SignRoll.Gate rollGate;
    private boolean rollMoving;
    /** The speed is over the limit by the rest's own predicate, from the last {@link #rest}. */
    private boolean overNow;
    /** Optional speed-camera alert engine (A6); null when no camera file or user cameras are attached. */
    /** The first map of the drive is still being read. */
    private boolean reading;
    private CameraEngine cameras;

    /** One place's roll: the number it showed at the last refresh, its mark, the roll playing (as it began) with its start, and the gate's key when it began. */
    private static final class RollSlot {
        String shown;
        boolean mark;
        SignRoll plan;
        long start;
        long key;
    }

    /** {@code osm} is null when the map file could not be read: the OSM tile then says "Map error". */
    DriveController(OsmLimits osm, Clock clock, Settings settings, ChimeSink chimes) {
        this(osm, clock, settings, Options.defaults(), chimes);
    }

    DriveController(OsmLimits osm, Clock clock, Settings settings, Options options, ChimeSink chimes) {
        this.osm = osm;
        this.clock = clock;
        this.settings = settings;
        this.options = options;
        this.chimes = chimes;
        this.fx = new Anim.Fx(clock);
        this.cautionFx = new Anim.Level(clock);
        this.engine = new WarningEngine(settings);
    }

    /**
     * Live apply (S64): one SETTINGS event carries the new snapshot into the running engine, stamped with the clock at
     * delivery like every other event (K4). The state it is in (ON, FADING, PENDING) is re-evaluated by the engine, and
     * the next chime uses the new values. Call it from the one thread that delivers events.
     */
    void apply(Settings next, Options nextOptions) {
        settings = next;
        boolean osmWasUsed = Options.used(options.osm);
        options = nextOptions;
        handle(engine.onEvent(Event.settings(clock.now(), next)));
        // Turning the OSM source off takes its limit away from the engine at once
        if (osmWasUsed && !Options.used(options.osm)) {
            osmStamp = NONE;
            handle(engine.onEvent(Event.noLimit(clock.now())));
        }
    }

    /**
     * The quick button's session switches (S67). A snooze mutes the chime and the visual together, the visual switch takes
     * the visual alone, and Hide everything is the engine's display event. Only a change is sent, so calling this at every
     * tick costs nothing. When a snooze ends over the limit the unmute gives the one chime and the visual returns.
     */
    void quick(boolean snoozed, boolean visualOff, boolean hidden) {
        boolean visual = !snoozed && !visualOff;
        boolean shown = !hidden;
        if (snoozed != quickMuted) {
            quickMuted = snoozed;
            handle(engine.onEvent(Event.mute(clock.now(), snoozed)));
        }
        if (visual != quickVisual) {
            quickVisual = visual;
            handle(engine.onEvent(Event.visual(clock.now(), visual)));
        }
        if (shown != quickShown) {
            quickShown = shown;
            handle(engine.onEvent(Event.display(clock.now(), shown)));
        }
    }

    /** Reads the map file; null when it is damaged or not a map (F14). */
    static OsmLimits parseMap(byte[] bytes) {
        try {
            return OsmLimits.parse(bytes);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** True when two or more of the given limits are present (not NONE) and not all equal (G7). */
    static boolean mismatch(int... limits) {
        int seen = NONE;
        for (int v : limits) {
            if (v == NONE) {
                continue;
            }
            if (seen != NONE && v != seen) {
                return true;
            }
            seen = v;
        }
        return false;
    }

    /** Manual Drive (G8): the gear is D from the start. */
    void start() {
        if (osm != null) {
            osm.reset();
        }
        handle(engine.onEvent(Event.gear(clock.now(), Event.Gear.D)));
    }

    void tick() {
        handle(engine.onEvent(Event.tick(clock.now())));
    }

    @Override
    public void onFix(CarInputs.Fix f) {
        long now = clock.now();
        unavailable = false;
        double kmh = Double.NaN;
        // A fix without a speed sends no speed event: a made-up zero would clear a warning (G10)
        if (!Double.isNaN(f.speedMps)) {
            kmh = f.speedMps * 3.6;
            gpsStamp = now;
            gpsKmh = kmh;
            handle(engine.onEvent(Event.gpsSpeed(now, kmh)));
        }
        double heading = !Double.isNaN(f.bearingDeg) && !Double.isNaN(kmh) && kmh >= MIN_HEADING_KMH ? f.bearingDeg : Double.NaN;
        if (!Options.used(options.osm) || osm == null) {
            feedCameras(f.lat, f.lon, heading, kmh, now);
            return;
        }
        // An untagged Malaysian stretch comes back too: it has a limit only if the owner gave it one (map redesign M5)
        OsmLimits.Result r = osm.lookup(f.lat, f.lon, heading, f.accuracyM, true);
        if (r != null && r.untagged && (edits == null || edits.applies(osm, r) == null)) {
            r = null;
        }
        // The HUD source is "first available": Car, TomTom, then OSM. Only OSM exists in A3a (G7)
        if (r == null) {
            osmStamp = NONE;
            handle(engine.onEvent(Event.noLimit(now)));
        refreshCaution();
        } else {
            osmStamp = now;
            takeOsm(r);
            handle(engine.onEvent(Event.limit(now, osmLimit, osmDefault)));
        }
        feedCameras(f.lat, f.lon, heading, kmh, now);
        refreshCaution();
    }

    private void feedCameras(double lat, double lon, double heading, double gpsKmh, long now) {
        if (cameras == null) {
            return;
        }
        boolean limitFresh = osm != null && osmStamp != NONE && now - osmStamp <= settings.limitStaleMs;
        cameras.onFix(lat, lon, heading, gpsKmh, limitFresh ? osmLimit : CameraAhead.NO_LIMIT);
        evaluateCameras(now, true);
    }

    private boolean evaluateCameras(long now, boolean mayPlay) {
        if (cameras == null) {
            return false;
        }
        boolean gpsFresh = gpsStamp != NONE && now - gpsStamp <= WarningEngine.GPS_STALE_MS;
        boolean carFresh = carStamp != NONE && now - carStamp <= settings.carStaleMs;
        double speedKmh = carFresh ? carKmh : gpsFresh && settings.gpsFallback ? gpsKmh : Double.NaN;
        boolean limitFresh = osm != null && osmStamp != NONE && now - osmStamp <= settings.limitStaleMs;
        boolean parked = parkedNow;
        boolean chimeNow = cameras.evaluate(speedKmh, limitFresh ? osmLimit : CameraAhead.NO_LIMIT, limitFresh,
                parked, !quickShown, quickMuted, settings.chimeOn, quickVisual);
        if (chimeNow && mayPlay && !parked) {
            chimes.play(cameras.volume(), settings.chimeLengthMs);
        }
        return chimeNow;
    }

    /** The limit of an OSM answer, or the owner's edit of its stretch (S66). An edited limit is never the default 50. */
    private void takeOsm(OsmLimits.Result r) {
        osmResult = r;
        EditStore.Edit e = edits == null ? null : edits.applies(osm, r);
        osmEdited = e != null;
        osmLimit = e != null ? e.limit : r.limitKmh;
        osmDefault = e == null && r.isDefault;
    }

    /** The owner's corrections (A7). Null for none. */
    void setEdits(EditStore next) {
        edits = next;
    }

    /** Speed-camera alert engine (A6). Null for none. */
    void setCameras(CameraEngine next) {
        cameras = next;
    }

    /** Hot-swaps the active region's OSM speed-limit dataset when switching or updating map packs. */
    void reading(boolean now) {
        reading = now;
    }

    void setMap(OsmLimits next) {
        this.osm = next;
        this.osmResult = null;
        this.osmEdited = false;
    }

    /**
     * The edits changed (a stored change reached the drive): the last OSM answer is read again with the new edits and sent as
     * a limit event, so an open warning is re-evaluated by S26 #26 within the second. Nothing is sent without a fresh answer.
     */
    void editsChanged() {
        long now = clock.now();
        if (osmResult == null || osmStamp == NONE || now - osmStamp > settings.limitStaleMs || !Options.used(options.osm)) {
            return;
        }
        if (osmResult.untagged && (edits == null || edits.applies(osm, osmResult) == null)) {
            // The edit of an untagged stretch was removed: there is no limit again
            osmResult = null;
            osmStamp = NONE;
            handle(engine.onEvent(Event.noLimit(now)));
            refreshCaution();
            return;
        }
        takeOsm(osmResult);
        handle(engine.onEvent(Event.limit(now, osmLimit, osmDefault)));
    }

    @Override
    public void onCarSpeed(double kmh) {
        long now = clock.now();
        Output o = engine.onEvent(Event.carSpeed(now, kmh));
        // Only a speed the engine took counts as fresh for the rail
        if (!o.dropped) {
            carStamp = now;
            carKmh = kmh;
        }
        handle(o);
    }

    @Override
    public void onGear(Event.Gear gear) {
        this.gear = gear;
        handle(engine.onEvent(Event.gear(clock.now(), gear)));
    }

    @Override
    public void onGearRead(Event.Gear read) {
        park.read(read, clock.now());
    }

    /** The double blink's half-length (7 Dec list b), read again at every refresh; a pair already running keeps the one it began with. */
    void hudBlinkHalf(long ms) {
        pairs.half(ms);
    }

    /** The "Show the sign in P" switch (S187), read again at every refresh. */
    void showInP(boolean on) {
        showInP = on;
    }

    /** The "Double blink on the HUD" switch (overlimit-blink D10), read again at every refresh. */
    void hudDoubleBlink(boolean on) {
        hudDoubleBlink = on;
    }

    /** The one P predicate (S187b): two good P reads in a row, none older than two polls, and a speed that shows as 0. */
    boolean inP() {
        long now = clock.now();
        return park.inP(now) && Math.floor(shownKmh(now) + 0.5) == 0;
    }

    /** True while the sign is hidden for P: the switch is off and the car is in P (S187). */
    boolean pHidden() {
        return !showInP && inP();
    }

    /** The options and the visibility of the two places, from the stored settings and the windows; read by the next {@link #state}. */
    void places(SignRest.Place screen, SignRest.Place hud) {
        screenPlace = screen;
        hudPlace = hud;
    }

    /**
     * What the rolling number needs of the places (sign-roll SR6): which of the rail's sign, the hidden tab and the HUD are drawn, the style the owner chose,
     * and the gate that knows each place's size. Read by the next {@link #state}.
     */
    void rolls(boolean rail, boolean tab, boolean hud, int style, SignRoll.Gate gate) {
        rollSeen[SignRoll.RAIL] = rail;
        rollSeen[SignRoll.TAB] = tab;
        rollSeen[SignRoll.HUD] = hud;
        rollStyle = style;
        rollGate = gate;
    }

    private double shownKmh(long now) {
        boolean gpsFresh = gpsStamp != NONE && now - gpsStamp <= WarningEngine.GPS_STALE_MS;
        boolean carFresh = carStamp != NONE && now - carStamp <= settings.carStaleMs;
        return carFresh ? carKmh : gpsFresh ? gpsKmh : 0;
    }

    /** True while the car is moving (S144e): its gear is known and not P, or its speed, as shown, is above 0. */
    boolean moving() {
        long now = clock.now();
        double kmh = shownKmh(now);
        return (gear != Event.Gear.UNKNOWN && gear != Event.Gear.P) || Math.floor(kmh + 0.5) > 0;
    }

    @Override
    public void onCarStatus(String why) {
        carWhy = why;
    }

    @Override
    public void onUnavailable() {
        unavailable = true;
    }

    private void handle(Output o) {
        last = o;
        if (o.dropped) {
            return;
        }
        if (o.cancel) {
            chimes.cancel();
        }
        long now = clock.now();
        pairsSync(now);
        // Hidden in P the chime stays silent, and none is owed when P is left: a warning there needs a speed above 0 (S187b)
        if (!pHidden()) {
            for (Output.Chime c : o.chimes) {
                chimes.play(c.volume, settings.chimeLengthMs);
            }
        }
        evaluateCameras(now, o.chimes.isEmpty());
        // A chime that was held back for P finds the schedule off: pairsSync took the P hide of the last state
        for (int i = 0; i < o.chimes.size(); i++) {
            pairs.chime(now);
        }
        fx.update(o.visual ? o.state : Output.State.OFF);
        refreshCaution();
    }

    /** Hands the double blink its schedule's inputs: the warning showing with its visual, the switch, and whether the chime sets the pairs (heard and repeating, B4 O1). */
    private void pairsSync(long now) {
        boolean on = hudDoubleBlink && last != null && last.visual && last.state == Output.State.ON && !parkedNow;
        boolean locked = settings.chimeOn && settings.chimeRepeat && !quickMuted && !parkedNow;
        Output.State state = last == null ? Output.State.OFF : last.state;
        pairs.update(now, on, locked, settings.chimeLengthMs, settings.chimeGapMs, state == Output.State.ON && pairsState == Output.State.FADING);
        pairsState = state;
    }

    /** The engine's last answer. */
    Output last() {
        return last;
    }

    /** Events the engine has refused or dropped so far. */
    int engineDropped() {
        return last == null ? 0 : last.droppedTotal;
    }

    /** True while an effect is moving, so the rail needs frames. */
    boolean animating() {
        refreshCaution();
        return fx.active() || cautionFx.active() || screenRest.active() || hudRest.active() || rollMoving;
    }

    // Above the limit itself, not the warning point (S65 G3): the amber ring shows until the warning is ON
    private boolean aboveLimit() {
        long now = clock.now();
        boolean gpsFresh = gpsStamp != NONE && now - gpsStamp <= WarningEngine.GPS_STALE_MS;
        boolean carFresh = carStamp != NONE && now - carStamp <= settings.carStaleMs;
        boolean limitFresh = osm != null && osmStamp != NONE && now - osmStamp <= settings.limitStaleMs;
        int speed = carFresh ? (int) Math.floor(carKmh + 0.5) : gpsFresh && settings.gpsFallback ? (int) Math.floor(gpsKmh + 0.5) : NONE;
        boolean limitUsable = limitFresh && (!osmDefault || settings.warnOnDefault);
        return settings.masterOn && quickShown && (last == null || last.visual) && limitUsable && speed != NONE && speed > osmLimit;
    }

    /** Hands the amber ring its yes or no; it fades on its own (S22). */
    private void refreshCaution() {
        cautionFx.set(aboveLimit());
    }

    /** The source the HUD would take with no limit yet: the one chosen if it is on, else the first that is on (car, then OSM). */
    private int hudChoice() {
        if (options.hudSource == Options.OSM && options.osm == Options.ON) {
            return Options.OSM;
        }
        if (options.hudSource == Options.CAR && options.car == Options.ON) {
            return Options.CAR;
        }
        return options.car == Options.ON ? Options.CAR : options.osm == Options.ON ? Options.OSM : Options.NONE;
    }

    /**
     * Steps the sign's rest of each place and puts the levels on the state (SF1, NL1). It reads the state's warning and caution before the P hide
     * clears them, and the limit as the HUD takes it. "Over" is a fresh limit and a fresh speed the engine would use, rounded, whatever the warning
     * switches, the snooze and Visual say (SF3 P1): the sign is full whenever a warning could show.
     */
    private void rest(RailState s, long now, boolean force, boolean parked) {
        boolean gpsFresh = gpsStamp != NONE && now - gpsStamp <= WarningEngine.GPS_STALE_MS;
        boolean carFresh = carStamp != NONE && now - carStamp <= settings.carStaleMs;
        int speed = carFresh ? (int) Math.floor(carKmh + 0.5) : gpsFresh && settings.gpsFallback ? (int) Math.floor(gpsKmh + 0.5) : NONE;
        SignRest.Input in = restIn;
        in.limitKnown = s.hudHas;
        in.number = s.hudText;
        in.speedKnown = speed != NONE;
        in.over = s.hudHas && speed != NONE && speed > osmLimit;
        overNow = in.over;
        in.force = force;
        in.mismatch = s.mismatch;
        place(in, screenPlace, parked);
        screenRest.step(now, in);
        place(in, hudPlace, parked);
        in.alert = hudPlace.alert || s.hudCamera.onHud();
        hudRest.step(now, in);
        s.fade = screenRest.level();
        s.restHidden = screenRest.hidden();
        s.hudFade = hudRest.level();
        s.hudRestHidden = hudRest.hidden();
    }

    private static void place(SignRest.Input in, SignRest.Place p, boolean parked) {
        in.config = p.config;
        in.visible = p.visible && !parked;
        in.hold = p.hold;
        in.alert = p.alert;
        in.opacity = p.opacity;
    }

    RailState state() {
        long now = clock.now();
        RailState s = new RailState();
        boolean gpsFresh = gpsStamp != NONE && now - gpsStamp <= WarningEngine.GPS_STALE_MS;
        boolean carFresh = carStamp != NONE && now - carStamp <= settings.carStaleMs;
        if (carFresh) {
            s.speedText = String.valueOf((long) Math.floor(carKmh + 0.5));
            s.speedKnown = true;
            s.speedLabel = "Car";
        } else {
            if (unavailable) {
                s.speedText = "No GPS";
            } else if (gpsFresh) {
                s.speedText = String.valueOf((long) Math.floor(gpsKmh + 0.5));
                s.speedKnown = true;
            }
            if (carWhy != null) {
                s.carWhy = carWhy;
            }
        }
        int osmShown = NONE;
        if (osm == null) {
            // While the first map is read the line stays as it is with no limit yet (R66)
            if (!reading) {
                s.osmText = "Map error";
            }
        } else if (osmStamp != NONE && now - osmStamp <= settings.limitStaleMs) {
            osmShown = osmLimit;
            s.osmText = String.valueOf(osmLimit);
            s.osmHas = true;
            s.osmDefault = osmDefault && settings.signBadge;
            s.osmEdited = osmEdited && settings.signBadge;
            long age = now - osmStamp;
            s.osmAge = options.showAge && age > Theme.SHOW_AGE_AFTER_MS ? (age / 1000) + " s" : "";
        }
        s.showOsm = options.osm == Options.ON;
        s.showCar = options.car == Options.ON;
        // The HUD source: the chosen one, or first available (S64 Q12). The car gives no limit yet, so only OSM can win
        int pick = options.hudPick(osmShown != NONE, false);
        if (pick == Options.OSM) {
            s.hudText = s.osmText;
            s.hudDefault = s.osmDefault;
            s.hudEdited = s.osmEdited;
        }
        s.hudHas = pick != Options.NONE;
        s.hudSource = pick != Options.NONE ? pick : hudChoice();
        s.mismatch = mismatch(NONE, osmShown);
        refreshCaution();
        s.caution = cautionFx.alpha();
        s.warn = fx.alpha();
        s.grow = fx.grow();
        s.pulse = fx.phase();
        s.on = last != null && last.state == Output.State.ON;
        // The rest reads the levels before the P hide clears them; it is stepped after, for the P flag
        boolean busy = s.warn > 0 || s.caution > 0 || (last != null && last.state != Output.State.OFF);
        // Hidden in P: no sign, and no warning effect of any kind reaches the rail, the edge or the HUD (S187b)
        boolean parked = pHidden();
        parkedNow = parked;
        if (parked) {
            s.signHidden = true;
            s.caution = 0;
            s.warn = 0;
            s.grow = 0;
            s.pulse = 0;
            s.on = false;
        }
        // The cameras come first: an alert on the HUD brings the sign there back from its rest (HF2)
        if (cameras != null) {
            evaluateCameras(now, false);
            s.camera = cameras.state();
            s.hudCamera = cameras.hudState();
        }
        rest(s, now, busy, parked);
        roll(s, now, busy || s.grow > 0, parked);
        pairsSync(now);
        s.hudPair = pairs.level(now);
        return s;
    }

    /**
     * Steps the rolling number of each place and puts it on the state (SR1, SR6). No roll starts, and none goes on, while the engine is not OFF, a warning, caution or growth
     * shows, or the speed is over the limit by the rest's own predicate: the number changes at once there, so a warning is never weaker or later. The roll plays from the refresh
     * whose state first has the new number, and the frame loop runs only while one does; the refresh that sees it over puts a null roll on the state and stops it.
     */
    private void roll(RailState s, long now, boolean busy, boolean parked) {
        boolean blocked = busy || overNow;
        // The "d" or "e" badge sits on the ring, so no roll makes room for a mark (7 Dec list a)
        boolean mark = false;
        s.roll = rollOf(SignRoll.RAIL, !parked && rollSeen[SignRoll.RAIL], s.hudText, mark, blocked, now);
        s.tabRoll = rollOf(SignRoll.TAB, !parked && rollSeen[SignRoll.TAB], s.hudText, false, blocked, now);
        s.hudRoll = rollOf(SignRoll.HUD, !parked && rollSeen[SignRoll.HUD], s.hudText, mark, blocked, now);
        rollMoving = s.roll != null || s.tabRoll != null || s.hudRoll != null;
    }

    private SignRoll rollOf(int place, boolean seen, String text, boolean mark, boolean blocked, long now) {
        RollSlot r = rolls[place];
        SignRoll.Gate gate = rollGate;
        if (!seen || gate == null) {
            // A place that is not drawn settles in that refresh, and a place that appears shows the settled number (P3)
            r.plan = null;
            r.shown = null;
            return null;
        }
        if (r.shown == null) {
            r.shown = text;
            r.mark = mark;
            return null;
        }
        boolean changed = !text.equals(r.shown);
        if (r.plan != null) {
            // Midway: a warning, another size or look, or a mark change settles it in this refresh, to the newest number (SR6 3, 6; O22)
            if (blocked || mark != r.mark || gate.key(place) != r.key) {
                r.plan = null;
                r.shown = text;
                r.mark = mark;
                return null;
            }
            if (changed) {
                SignRoll moment = r.plan.at(now - r.start);
                SignRoll back = moment != null && text.equals(r.plan.from) ? moment.reversed() : null;
                if (back != null) {
                    // Back to the old number: the same roll played backwards from where it is
                    r.plan = back;
                    r.start = now;
                    r.shown = text;
                    return r.plan.at(0);
                }
                if (moment != null && text.equals(r.plan.from)) {
                    // Back before the old number had left: nothing to roll
                    r.plan = null;
                    r.shown = text;
                    return null;
                }
                // A third number: the roll settles at its target and the new one starts there
                r.plan = null;
            }
        }
        if (r.plan == null && changed && !blocked && gate.rolls(place, r.shown, text, mark)) {
            r.plan = SignRoll.start(r.shown, text, rollStyle, now);
            r.start = now;
            r.key = gate.key(place);
        }
        r.shown = text;
        r.mark = mark;
        if (r.plan == null) {
            return null;
        }
        SignRoll at = r.plan.at(now - r.start);
        if (at == null) {
            r.plan = null;
        }
        return at;
    }
}
