package com.zkerhub.link.app;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Gear tones (DECISIONS G1 to G7; refuter-01 rows T1 to T20 and notes N1 to N6): the twenty synthesized tones, the settings, when a tone plays
 * (settle, baseline, repeat, pause, warning), the one-at-a-time sequencer with its priorities, the feed and its one timer, and the page, home
 * row and drive wiring as source pins. Plain JVM: T21 (audible over music without audio focus, shift-to-tone delay) is a car check, and the
 * page and the home row on a screen are the emulator's fit check.
 */
public final class GearToneTests {
    interface Body {
        void run() throws Exception;
    }

    private static final List<String> failures = new ArrayList<>();
    private static int passed;
    private static Path probeDir;

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("T1 a warning chime beats a gear tone, in either order", GearToneTests::warningBeatsGear);
        run("T2 a gear tone is not a warning and not a preview", GearToneTests::gearIsNeitherWarningNorPreview);
        run("T3 a gear tone plays its own sound, never the chime's", GearToneTests::ownSound);
        run("T4 the volume is applied once: the wave peaks at the chime's 100 % gain", GearToneTests::volumeOnce);
        run("T5 G11 the gear path asks for audio focus like the chime and gives it back on every release", GearToneTests::gearFocus);
        run("T5 G11a focus clients: a gear tone ending under a chime leaves the chime its focus; none leaks on any end path", GearToneTests::focusClients);
        run("T5 G11a Hear: a tap in the hold's silence plays again, a tap while audible stops", GearToneTests::hearInSilence);
        run("T5 G11 a gear tone's track is held 600 ms at least, the next repeat is not dropped by the hold", GearToneTests::holdMin);
        run("T6 the 100 ms read never reaches the drive's own gear read", GearToneTests::ownRead);
        run("T7 master off: no timer and no read; on and off at once while the drive runs", GearToneTests::masterSwitch);
        run("T8 a flicker plays nothing, a held gear plays after the settle, a failed read is no change", GearToneTests::settle);
        run("T9 no tone at the start of a drive, nor after reads that fail and end on the same gear", GearToneTests::baseline);
        run("T10 a repeat stops at the first good read of another gear; a failed read pauses it with no catch-up", GearToneTests::repeatStopsAndPauses);
        run("T11 the next tone starts one gap after the last one ended; a gap of 0.2 s never overlaps", GearToneTests::gapRule);
        run("T12 a tone dropped for a warning chime is not queued; the repeat resumes a gap after the warning", GearToneTests::droppedForWarning);
        run("T12 G9 the deferred flag and the flicker rule are in the engine's source", GearToneTests::deferredPin);
        run("T13 every stop path ends the timer and the repeat", GearToneTests::stopPaths);
        run("T14 the gap has the chime's range, step and a 1 s default; a wild stored value is held to the range", GearToneTests::gapRange);
        run("T15 the keys: defaults, wrong types, Reset, the stored types; an update comes up master off", GearToneTests::keys);
        run("T16 each row shows only while it applies; hiding writes nothing", GearToneTests::hiding);
        run("T17 the home switch and the page switch are one key, both directions", GearToneTests::oneSwitch);
        run("T18 the test button: refused during a warning, a second tap stops it, a repeat does not lock it out", GearToneTests::testButton);
        run("T19 a tone is rendered once and kept: a repeat renders nothing", GearToneTests::renderOnce);
        run("T20 class gates: no switch, no big enum, no volume change, the new classes are classified, the page and the keys are in their tables", GearToneTests::gates);
        run("tones: twenty, distinct names, short, unclipped, no click at the ends, noise is the same every time", GearToneTests::tones);
        run("N1 N2 N3 N4 N5 the rulings: the drive's own, no mute, a 0.6 s settle, the chime's channel, the test tone of the gear", GearToneTests::rulings);
        run("defaults G3 G5: master off, P Step down, R Beep pair repeating 1 s, N off, D Step up, 40 %", GearToneTests::defaults);
        run("G13a G13b the settle: 0 by default, a tone on the first read, the next gear replaces it, the slider and its keys", GearToneTests::settleTime);
        run("SS15 Gear tones is its own tab after Turn signals: one page, no menu, the channel line with a link to Chime", GearToneTests::ownTab);
        run("wiring: the page, the sheet, the home row and the drive", GearToneTests::wiring);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " gear tone cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   gear " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL gear " + name + ": " + t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void eq(Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static String flat(String cls) throws Exception {
        return new SourcePins(probeDir).flat(cls);
    }

    private static boolean has(String cls, String part) throws Exception {
        return flat(cls).contains(SourcePins.squash(part));
    }

    private static int count(String text, String part) {
        int n = 0;
        String p = SourcePins.squash(part);
        for (int i = text.indexOf(p); i >= 0; i = text.indexOf(p, i + p.length())) {
            n++;
        }
        return n;
    }

    /* ------------------------------------------------------------------ fakes */

    private static final class Clock implements Anim.Clock {
        long t = 1000;

        @Override
        public long now() {
            return t;
        }
    }

    private static final class Track implements ChimeSequencer.Handle {
        final boolean gear;
        final int sound;
        final int volume;
        final int channel;
        final Clock clock;
        int releases;
        boolean faded;
        boolean deferFade;
        boolean fadePending;
        ChimeFocus focus;

        Track(Clock clock, boolean gear, int sound, int volume, int channel) {
            this.clock = clock;
            this.gear = gear;
            this.sound = sound;
            this.volume = volume;
            this.channel = channel;
        }

        @Override
        public boolean done() {
            return false;
        }

        @Override
        public void release() {
            releases++;
            if (focus != null) {
                focus.abandon();
            }
        }

        @Override
        public void fadeOutAndRelease() {
            faded = true;
            if (deferFade) {
                fadePending = true;
                return;
            }
            release();
        }

        boolean live() {
            return releases == 0;
        }
    }

    /** The platform's focus clients: a request with no listener is one client for everything, a request with its own listener is its own. */
    private static final class Audio implements ChimeFocus.Audio {
        static final Object SHARED = new Object();
        boolean shareClient;
        final java.util.Set<Object> held = new java.util.HashSet<>();
        int requests;
        int abandons;

        @Override
        public Object request(int channel) {
            requests++;
            Object client = shareClient ? SHARED : new Object();
            held.add(client);
            return client;
        }

        @Override
        public void abandon(Object token) {
            abandons++;
            held.remove(token);
        }
    }

    private static final class Rig implements ChimeSequencer.Device, ChimeSequencer.Choice {
        final Clock clock = new Clock();
        final List<Track> started = new ArrayList<>();
        final Audio audio = new Audio();
        boolean deferFades;
        int chimeSound = 3;
        int channel = Settings.CHANNEL_WARNING;
        final ChimeSequencer seq = new ChimeSequencer(this, clock, this);

        @Override
        public ChimeSequencer.Handle start(int volumePct, long lengthMs, int sound, int channelNow) {
            Track t = new Track(clock, false, sound, volumePct, channelNow);
            focused(t);
            started.add(t);
            return t;
        }

        @Override
        public ChimeSequencer.Handle startGear(int volumePct, int tone, int channelNow) {
            Track t = new Track(clock, true, tone, volumePct, channelNow);
            focused(t);
            started.add(t);
            return t;
        }

        @Override
        public int sound() {
            return chimeSound;
        }

        @Override
        public int channel() {
            return channel;
        }

        /** What the speaker does at a start: a focus of its own, asked for, and given back with the track. */
        private void focused(Track t) {
            t.focus = new ChimeFocus(audio);
            t.focus.request(t.channel);
            t.deferFade = deferFades;
        }

        /** The fade-outs a test held back come to their end. */
        void finishFades() {
            for (Track t : started) {
                if (t.fadePending) {
                    t.fadePending = false;
                    t.release();
                }
            }
        }

        int live() {
            int n = 0;
            for (Track t : started) {
                n += t.live() ? 1 : 0;
                check(t.releases <= 1, "a track was released twice");
            }
            return n;
        }

        void advance(long ms) {
            clock.t += ms;
            seq.poll();
        }
    }

    /** The engine's sound side, recording what it was asked. */
    private static final class Sound implements GearToneEngine.Sink {
        final List<long[]> played = new ArrayList<>();
        long now;
        boolean warning;
        boolean refuse;
        int stops;

        @Override
        public boolean playTone(int volumePct, int tone) {
            if (refuse) {
                return false;
            }
            played.add(new long[] {now, volumePct, tone});
            return true;
        }

        @Override
        public boolean warningPlaying() {
            return warning;
        }

        @Override
        public void stopTone() {
            stops++;
        }

        List<Long> times() {
            List<Long> out = new ArrayList<>();
            for (long[] p : played) {
                out.add(p[0]);
            }
            return out;
        }
    }

    private static GearTones stored(Object... pairs) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            m.put((String) pairs[i], pairs[i + 1]);
        }
        return GearTones.from(m);
    }

    /** The settle the older rows were written for (G7 N3); the default is 0 now (G13a), so those rows set it, as the owner would with the slider. */
    private static final long SETTLE = 600;

    private static GearTones on(Object... pairs) {
        // the settle comes first so a row that sets its own settle wins
        Object[] all = new Object[pairs.length + 4];
        all[0] = SettingsCodec.GEAR_SETTLE;
        all[1] = SETTLE;
        System.arraycopy(pairs, 0, all, 2, pairs.length);
        all[pairs.length + 2] = SettingsCodec.GEAR_ON;
        all[pairs.length + 3] = true;
        return stored(all);
    }

    /** Master on with every other value its default: a settle of 0 (G13a). */
    private static GearTones onNow(Object... pairs) {
        Object[] all = Arrays.copyOf(pairs, pairs.length + 2);
        all[pairs.length] = SettingsCodec.GEAR_ON;
        all[pairs.length + 1] = true;
        return stored(all);
    }

    private static final class Drive {
        final Sound sound = new Sound();
        final GearToneEngine engine = new GearToneEngine(sound);

        Drive(GearTones gears) {
            engine.settings(gears);
        }

        void read(Event.Gear gear, long t) {
            sound.now = t;
            engine.read(gear, t);
        }
    }

    /** The settings of a drive that repeats R and plays D once, with the given gap for R. */
    private static GearTones repeatingR(long gapMs) {
        return on(SettingsCodec.GEAR_GAP[GearTones.R], gapMs);
    }

    /* ------------------------------------------------------------------ T1, T2, T3 */

    static void warningBeatsGear() {
        // A gear tone does not start while a warning chime plays
        Rig r = new Rig();
        r.seq.play(60, 500);
        check(!r.seq.playGear(40, 5), "no gear tone over a warning chime");
        eq(1, r.started.size());
        eq(1, r.live());
        check(r.seq.warning(), "the warning is still the one held");
        // A warning chime starts while a gear tone plays: the tone fades out and the chime plays
        Rig q = new Rig();
        check(q.seq.playGear(40, 5), "a gear tone starts when nothing plays");
        q.advance(20);
        q.seq.play(60, 500);
        eq(2, q.started.size());
        check(!q.started.get(0).faded && !q.started.get(0).live(), "the gear tone was released at once, not faded (G11a)");
        check(q.started.get(1).live() && !q.started.get(1).gear, "the warning chime plays");
        eq(1, q.live());
        check(q.seq.warning() && !q.seq.gearPlaying(), "the chime is the one held");
        // A gear tone replaces a preview (R9), and a second gear tone is dropped while one plays
        Rig p = new Rig();
        p.seq.preview(60, 500);
        check(p.seq.playGear(40, 5), "the gear tone replaces a preview");
        check(!p.seq.previewing() && p.seq.gearPlaying(), "the gear tone is the one held");
        check(!p.seq.playGear(40, 6), "one gear tone at a time");
        eq(1, p.live());
    }

    static void gearIsNeitherWarningNorPreview() throws Exception {
        Rig r = new Rig();
        r.seq.playGear(40, 5);
        check(r.seq.active() && r.seq.gearPlaying(), "held");
        check(!r.seq.warning(), "a gear tone is not a warning chime");
        check(!r.seq.previewing(), "a gear tone is not a preview");
        check(has("ChimePlayer", "boolean warningPlaying() { sequencer.poll(); return sequencer.warning(); }"),
                "the player's warningPlaying asks the sequencer for a warning, not for anything held but a preview");
        // The ordinary cancel of the engine (P, mute, chime off) leaves a gear tone alone; a warning is cancelled as before
        r.seq.cancel();
        check(r.seq.gearPlaying() && r.live() == 1, "cancel does not stop a gear tone");
        r.seq.cancelGear();
        check(!r.seq.active() && r.live() == 0 && r.started.get(0).faded, "cancelGear fades it out");
        // It ends by the clock like any chime
        r.seq.playGear(40, 5);
        r.advance(Math.max(GearToneCatalogue.lengthMs(5), Theme.GEAR_TONE_HOLD_MIN_MS) + Theme.CHIME_END_MARGIN_MS);
        check(!r.seq.active() && r.live() == 0, "the tone ended by the clock");
    }

    static void ownSound() throws Exception {
        Rig r = new Rig();
        r.chimeSound = 7;
        r.seq.playGear(40, 9);
        eq(9, r.started.get(0).sound);
        check(r.started.get(0).gear, "started through the gear path");
        r.seq.cancelGear();
        r.seq.play(60, 500);
        check(!r.started.get(1).gear && r.started.get(1).sound == 7, "the chime still plays the chime's sound");
        String player = flat("ChimePlayer");
        check(player.contains("GearToneWave.render(Theme.CHIME_RATE_HZ,tone)"), "the device renders the gear tone, not a chime");
        eq(1, count(player, "ChimeWave.render("));
    }

    /* ------------------------------------------------------------------ T4, T5 */

    static void volumeOnce() throws Exception {
        double full = ChimeCatalogue.gain(Theme.PERCENT) * 32767;
        for (int tone = 1; tone <= GearToneCatalogue.COUNT; tone++) {
            int peak = 0;
            for (short s : GearToneWave.render(Theme.CHIME_RATE_HZ, tone)) {
                peak = Math.max(peak, Math.abs(s));
            }
            check(Math.abs(peak - full) <= 2, "tone " + tone + " peaks at the chime's 100 % gain: " + peak + " vs " + full);
        }
        // The track's volume is the one place the owner's percent is applied: the device sets it once, from the volume it is given
        String player = flat("ChimePlayer");
        int at = player.indexOf("startGear(");
        check(at > 0, "the speaker has a gear start");
        String body = player.substring(at, player.indexOf("}}", at + 400));
        eq(1, count(body, "track.setVolume("));
        check(body.contains("floatvolume=Math.max(0,Math.min(Theme.PERCENT,volumePct))/(float)Theme.PERCENT;"), "the volume is a share of 100");
        check(!body.contains("ChimeCatalogue.gain") && !body.contains("volumePct,tone"), "no second volume in the wave");
    }

    static void gearFocus() throws Exception {
        String player = flat("ChimePlayer");
        // The chime and the gear tone each request once; one release path abandons for both
        eq(1, count(player, "requestAudioFocus("));
        eq(1, count(player, "abandonAudioFocusRequest("));
        check(has("ChimePlayer", "AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).setOnAudioFocusChangeListener(new AudioManager.OnAudioFocusChangeListener()"),
                "each request is built with a new listener of its own, in the one request method");
        int at = player.indexOf("startGear(");
        String body = player.substring(at, player.indexOf("}}", at + 400));
        check(body.contains("ChimeFocusfocus=newChimeFocus(clients);"), "the gear start has a focus of its own");
        check(body.contains("Playingp=newPlaying(audio,track,focus,volume);"), "the focus rides on the track, so its release gives it back");
        check(body.indexOf("focus.request(channel)") > body.indexOf("Playingp=newPlaying("), "focus is asked for only once the release path exists");
        check(body.contains("p.release();"), "a failed write or play releases the track and the focus");
        check(player.contains("track.release();focus.abandon();"), "release gives the focus back");
    }

    /** A tone short enough to be over before the hold is. */
    private static int shortTone() {
        for (int tone = GearToneCatalogue.FIRST_ID; tone < GearToneCatalogue.FIRST_ID + GearToneCatalogue.COUNT; tone++) {
            if (GearToneCatalogue.lengthMs(tone) + Theme.CHIME_END_MARGIN_MS + Theme.CHIME_POLL_MS < Theme.GEAR_TONE_HOLD_MIN_MS) {
                return tone;
            }
        }
        throw new AssertionError("no short tone");
    }

    static void focusClients() {
        // The model itself: with one shared client the old order loses the chime's focus, so the model can see the bug
        Audio shared = new Audio();
        shared.shareClient = true;
        ChimeFocus gearFocus = new ChimeFocus(shared);
        ChimeFocus chimeFocus = new ChimeFocus(shared);
        gearFocus.request(1);
        chimeFocus.request(1);
        gearFocus.abandon();
        check(shared.held.isEmpty(), "model: one shared client, so the gear abandon takes the chime's focus");
        // A gear tone under a warning chime: released at once, before the chime asks; the chime keeps its own focus to its end
        Rig r = new Rig();
        r.deferFades = true;
        int tone = shortTone();
        r.seq.playGear(40, tone);
        eq(1, r.audio.held.size());
        r.seq.play(60, 500);
        check(!r.started.get(0).faded && r.started.get(0).releases == 1, "the gear tone is released at once, not faded");
        eq(1, r.audio.held.size());
        r.finishFades();
        eq(1, r.audio.held.size());
        check(r.seq.warning(), "the chime is held");
        r.advance(500 + Theme.CHIME_END_MARGIN_MS);
        eq(0, r.audio.held.size());
        eq(r.audio.requests, r.audio.abandons);
        // Every end path gives back what it asked for
        Rig e = new Rig();
        e.seq.playGear(40, tone);
        e.advance(Theme.GEAR_TONE_HOLD_MIN_MS + Theme.CHIME_END_MARGIN_MS);
        eq(0, e.audio.held.size());
        e.seq.playGear(40, tone);
        e.seq.cancelGear();
        eq(0, e.audio.held.size());
        e.seq.playGear(40, tone);
        e.advance(GearToneCatalogue.lengthMs(tone) + Theme.CHIME_END_MARGIN_MS);
        e.seq.playGear(40, tone);
        check(e.audio.held.size() == 1, "a repeat takes over from the silence: one focus held");
        e.seq.cancelGear();
        e.seq.previewGear(40, tone);
        e.seq.previewGear(40, tone);
        eq(0, e.audio.held.size());
        e.seq.previewGear(40, tone);
        e.seq.playGear(40, tone);
        e.seq.cancelGear();
        e.seq.play(60, 500);
        e.seq.cancel();
        e.advance(1000);
        eq(0, e.audio.held.size());
        eq(e.audio.requests, e.audio.abandons);
        for (Track t : e.started) {
            check(t.releases <= 1, "a track was released twice");
        }
    }

    static void hearInSilence() {
        int tone = shortTone();
        Rig r = new Rig();
        check(r.seq.previewGear(40, tone), "Hear plays");
        r.advance(10);
        check(!r.seq.previewGear(40, tone) && r.live() == 0, "a tap while the tone is audible stops it");
        check(r.seq.previewGear(40, tone), "and the next plays");
        r.advance(GearToneCatalogue.lengthMs(tone) + Theme.CHIME_END_MARGIN_MS);
        check(r.live() == 1, "only the silence is left");
        check(r.seq.previewGear(40, tone), "a tap in the silence plays the tone again");
        eq(1, r.live());
        eq(3, r.started.size());
        eq(0, r.audio.held.size() - 1);
    }

    static void holdMin() throws Exception {
        eq(600L, Theme.GEAR_TONE_HOLD_MIN_MS);
        for (int tone = GearToneCatalogue.FIRST_ID; tone < GearToneCatalogue.FIRST_ID + GearToneCatalogue.COUNT; tone++) {
            long len = GearToneCatalogue.lengthMs(tone);
            short[] raw = GearToneWave.render(Theme.CHIME_RATE_HZ, tone);
            short[] held = GearToneWave.held(raw, Theme.CHIME_RATE_HZ);
            check(held.length * (long) Theme.MS_PER_S >= Theme.GEAR_TONE_HOLD_MIN_MS * Theme.CHIME_RATE_HZ, "tone " + tone + " wave holds 600 ms");
            check(held.length >= raw.length && java.util.Arrays.equals(raw, java.util.Arrays.copyOf(held, raw.length)), "tone " + tone + " keeps its own samples first");
            Rig r = new Rig();
            check(r.seq.playGear(40, tone), "tone " + tone + " starts");
            long hold = Math.max(len, Theme.GEAR_TONE_HOLD_MIN_MS);
            r.advance(hold + Theme.CHIME_END_MARGIN_MS - Theme.CHIME_POLL_MS);
            check(r.live() == 1, "tone " + tone + " is still held before the hold ends");
            r.advance(Theme.CHIME_POLL_MS);
            check(r.live() == 0, "tone " + tone + " is released at the hold plus the margin");
            // The repeat rule: a tone's own end, not the hold, sets when the next may start
            Rig q = new Rig();
            q.seq.playGear(40, tone);
            q.advance(len + Theme.CHIME_END_MARGIN_MS);
            check(q.seq.playGear(40, tone), "tone " + tone + " repeats at its own length");
            eq(2, q.started.size());
            eq(1, q.started.get(0).releases);
            check(q.live() == 1, "only the new track is live");
        }
    }

    /* ------------------------------------------------------------------ T6, T7 */

    private static final class FakeSource implements CarFeed.Source {
        int reads;
        int gearCode = 0x200220;

        @Override
        public String read(int id) {
            reads++;
            return "0x" + Integer.toHexString(gearCode);
        }
    }

    private static final class Timers extends GearToneFeed {
        int made;
        int starts;
        int stops;
        Runnable step;

        Timers(AppPrefs prefs, GearToneEngine.Sink sink, FakeSource source, Clock clock) {
            super(prefs, sink, source, clock);
        }

        @Override
        Ticker ticker(Runnable s) {
            made++;
            step = s;
            return new Ticker() {
                @Override
                public void start() {
                    starts++;
                }

                @Override
                public void stop() {
                    stops++;
                }
            };
        }
    }

    static void ownRead() throws Exception {
        String feedSrc = flat("GearToneFeed");
        for (String banned : new String[] {"pollGear", "onGearRead", "ParkWatch", "HudShift", "onGear(", "CarSensors"}) {
            check(!feedSrc.contains(banned), "the gear tone feed does not touch " + banned);
        }
        check(feedSrc.contains("CarFeed.readGear(source)"), "it takes one fresh read through the car feed's own reader");
        check(Theme.GEAR_POLL_MS == 100 && Theme.Timing.GEAR_POLL.ms == 100, "a 100 ms read (G13d)");
        check(Theme.CAR_GEAR_POLL_MS == 1000 && Theme.P_STALE_MS == 2 * Theme.CAR_GEAR_POLL_MS, "the drive's own gear rate and the P check are as they were");
        // CarFeed and DriveController are untouched by this feature: their gear paths have no gear tone in them
        for (String cls : new String[] {"CarFeed", "DriveController", "ParkWatch", "HudShift"}) {
            check(!flat(cls).contains("GearTone"), cls + " knows nothing of gear tones");
        }
        // One poll reads the car once, and the feed's reads change nothing the drive keeps
        WizardTests.Store store = new WizardTests.Store();
        store.data.put(SettingsCodec.GEAR_ON, true);
        Sound sound = new Sound();
        FakeSource source = new FakeSource();
        Timers feed = new Timers(new AppPrefs(store), sound, source, new Clock());
        Event.Gear shown = HudShift.shared().gear();
        feed.apply();
        feed.poll();
        eq(1, source.reads);
        check(HudShift.shared().gear() == shown, "the HUD's live gear is not set by the gear tone read");
    }

    static void masterSwitch() throws Exception {
        WizardTests.Store store = new WizardTests.Store();
        AppPrefs prefs = new AppPrefs(store);
        Sound sound = new Sound();
        FakeSource source = new FakeSource();
        Timers feed = new Timers(prefs, sound, source, new Clock());
        // Off (the default): no timer, no read, however often the drive applies
        feed.apply();
        feed.apply();
        eq(0, feed.made);
        eq(0, source.reads);
        check(!feed.running(), "no timer while the switch is off");
        // Turned on while the drive runs: one timer, started at once
        prefs.putBool(SettingsCodec.GEAR_ON, true);
        feed.apply();
        feed.apply();
        eq(1, feed.made);
        eq(1, feed.starts);
        check(feed.running(), "the timer runs");
        feed.step.run();
        eq(1, source.reads);
        // Turned off: the timer stops at once and a tone that sounds is stopped
        int stopsBefore = sound.stops;
        prefs.putBool(SettingsCodec.GEAR_ON, false);
        feed.apply();
        eq(1, feed.stops);
        check(!feed.running() && sound.stops > stopsBefore, "stopped and faded");
        int reads = source.reads;
        feed.apply();
        eq(reads, source.reads);
        // On again: a new timer, and a new baseline
        prefs.putBool(SettingsCodec.GEAR_ON, true);
        feed.apply();
        eq(2, feed.made);
        check(has("DriveService", "private void onSettingsChanged() { if (controller == null) { return; }")
                && flat("DriveService").contains("gearTones.apply();"), "the drive applies the switch at every stored change");
    }

    /* ------------------------------------------------------------------ T8 to T12 */

    static void settle() {
        long settle = SETTLE;
        // P to D, held: D plays when it has read the same for the settle time, not before
        Drive d = new Drive(on());
        d.read(Event.Gear.P, 0);
        d.read(Event.Gear.D, 100);
        d.read(Event.Gear.D, 100 + settle - 1);
        eq(0, d.sound.played.size());
        d.read(Event.Gear.D, 100 + settle);
        eq(Arrays.asList(100 + settle), d.sound.times());
        eq(4L, d.sound.played.get(0)[2]);
        eq((long) GearTones.DEFAULT_VOLUME, d.sound.played.get(0)[1]);
        // P to R to P in under a settle: nothing; R to D to R: nothing for the D that did not hold
        Drive f = new Drive(on());
        f.read(Event.Gear.P, 0);
        f.read(Event.Gear.R, 250);
        f.read(Event.Gear.P, 500);
        f.read(Event.Gear.P, 5000);
        eq(0, f.sound.played.size());
        // P-R-D: R does not hold, only D plays
        Drive g = new Drive(on());
        g.read(Event.Gear.P, 0);
        g.read(Event.Gear.R, 100);
        g.read(Event.Gear.D, 400);
        g.read(Event.Gear.D, 800);
        eq(0, g.sound.played.size());
        g.read(Event.Gear.D, 1000);
        eq(1, g.sound.played.size());
        eq(4L, g.sound.played.get(0)[2]);
        // A failed read is not a change and does not reset a candidate
        Drive h = new Drive(on());
        h.read(Event.Gear.P, 0);
        h.read(Event.Gear.D, 100);
        h.read(Event.Gear.UNKNOWN, 400);
        h.read(Event.Gear.D, 700);
        eq(1, h.sound.played.size());
        // N is off by default: a settled N plays nothing
        Drive n = new Drive(on());
        n.read(Event.Gear.D, 0);
        n.read(Event.Gear.N, 100);
        n.read(Event.Gear.N, 1000);
        eq(0, n.sound.played.size());
    }

    static void baseline() {
        Drive d = new Drive(on());
        d.read(Event.Gear.D, 0);
        d.read(Event.Gear.D, 1000);
        eq(0, d.sound.played.size());
        // Reads that fail and end on the same gear are no change (T9, R4)
        d.read(Event.Gear.UNKNOWN, 1250);
        d.read(Event.Gear.UNKNOWN, 1500);
        d.read(Event.Gear.D, 3000);
        d.read(Event.Gear.D, 4000);
        eq(0, d.sound.played.size());
        // The first good read after failed ones is the baseline when none was taken
        Drive e = new Drive(on());
        e.read(Event.Gear.UNKNOWN, 0);
        e.read(Event.Gear.UNKNOWN, 250);
        e.read(Event.Gear.P, 500);
        e.read(Event.Gear.P, 5000);
        eq(0, e.sound.played.size());
        // Master off forgets the baseline: when it is turned on the gear the car is in is the baseline again
        d.engine.settings(stored());
        d.engine.settings(on());
        d.read(Event.Gear.P, 6000);
        d.read(Event.Gear.P, 7000);
        eq(0, d.sound.played.size());
        // The drive's own settings call with the same values changes nothing of the baseline
        Drive f = new Drive(on());
        f.read(Event.Gear.P, 0);
        f.engine.settings(on());
        f.read(Event.Gear.D, 100);
        f.engine.settings(on());
        f.read(Event.Gear.D, 800);
        eq(1, f.sound.played.size());
    }

    static void repeatStopsAndPauses() {
        long len = GearToneCatalogue.lengthMs(13);
        // R repeats every 1 s after its tone ended
        Drive d = new Drive(repeatingR(1000));
        d.read(Event.Gear.P, 0);
        d.read(Event.Gear.R, 100);
        d.read(Event.Gear.R, 700);
        eq(1, d.sound.played.size());
        eq(13L, d.sound.played.get(0)[2]);
        check(d.engine.repeating(), "repeating");
        long second = 700 + len + 1000;
        d.read(Event.Gear.R, second - 1);
        eq(1, d.sound.played.size());
        d.read(Event.Gear.R, second);
        eq(Arrays.asList(700L, second), d.sound.times());
        // A single read of another gear (a flicker) keeps the repeat; back in R it goes on with no catch-up (G9)
        d.read(Event.Gear.P, second + 100);
        check(d.engine.repeating(), "one read of another gear does not stop the repeat");
        d.read(Event.Gear.R, second + 2000);
        eq(2, d.sound.played.size());
        d.read(Event.Gear.R, second + 2000 + 999);
        eq(2, d.sound.played.size());
        d.read(Event.Gear.R, second + 2000 + 1000);
        eq(3, d.sound.played.size());
        // The other gear held for the settle time ends it; no tone of R after that
        long t0 = second + 5000;
        d.read(Event.Gear.P, t0);
        d.read(Event.Gear.P, t0 + SETTLE - 1);
        check(d.engine.repeating(), "still repeating before the settle");
        d.read(Event.Gear.P, t0 + SETTLE);
        check(!d.engine.repeating(), "the other gear settled: the repeat stops");
        // P's own tone plays once (Step down); no more of R's
        eq(4, d.sound.played.size());
        eq(5L, d.sound.played.get(3)[2]);
        // A failed read pauses it; the same gear back resumes it with no catch-up
        Drive p = new Drive(repeatingR(1000));
        p.read(Event.Gear.P, 0);
        p.read(Event.Gear.R, 100);
        p.read(Event.Gear.R, 700);
        p.read(Event.Gear.UNKNOWN, 1000);
        p.read(Event.Gear.UNKNOWN, 5000);
        eq(1, p.sound.played.size());
        p.read(Event.Gear.R, 9000);
        eq(1, p.sound.played.size());
        check(p.engine.repeating(), "resumed");
        p.read(Event.Gear.R, 9000 + 999);
        eq(1, p.sound.played.size());
        p.read(Event.Gear.R, 9000 + 1000);
        eq(2, p.sound.played.size());
        p.read(Event.Gear.R, 9000 + 1000 + len + 1000);
        eq(3, p.sound.played.size());
        // A failed read before the next tone is due does not delay or hasten it
        Drive q = new Drive(repeatingR(1000));
        q.read(Event.Gear.P, 0);
        q.read(Event.Gear.R, 100);
        q.read(Event.Gear.R, 700);
        q.read(Event.Gear.UNKNOWN, 800);
        q.read(Event.Gear.R, 900);
        q.read(Event.Gear.R, 700 + len + 1000);
        eq(2, q.sound.played.size());
        // A failed read pauses, and a good read of another gear stops it for good
        Drive s = new Drive(repeatingR(1000));
        s.read(Event.Gear.P, 0);
        s.read(Event.Gear.R, 100);
        s.read(Event.Gear.R, 700);
        s.read(Event.Gear.UNKNOWN, 800);
        s.read(Event.Gear.P, 900);
        s.read(Event.Gear.P, 900 + SETTLE);
        check(!s.engine.repeating(), "stopped");
    }

    static void gapRule() {
        long len = GearToneCatalogue.lengthMs(13);
        for (long gap : new long[] {Theme.CHIME_GAP_MIN, 1000, Theme.CHIME_GAP_MAX}) {
            Drive d = new Drive(repeatingR(gap));
            d.read(Event.Gear.P, 0);
            d.read(Event.Gear.R, 100);
            d.read(Event.Gear.R, 700);
            long next = 700 + len + gap;
            d.read(Event.Gear.R, next - 1);
            eq(1, d.sound.played.size());
            d.read(Event.Gear.R, next);
            eq(Arrays.asList(700L, next), d.sound.times());
        }
        // Through the sequencer on a clock: with the shortest gap the second tone is accepted, never dropped, and two never sound together
        final Rig r = new Rig();
        GearToneEngine.Sink sink = new GearToneEngine.Sink() {
            @Override
            public boolean playTone(int volumePct, int tone) {
                return r.seq.playGear(volumePct, tone);
            }

            @Override
            public boolean warningPlaying() {
                return r.seq.warning();
            }

            @Override
            public void stopTone() {
                r.seq.cancelGear();
            }
        };
        GearToneEngine engine = new GearToneEngine(sink);
        engine.settings(repeatingR(Theme.CHIME_GAP_MIN));
        engine.read(Event.Gear.P, r.clock.t);
        r.advance(100);
        engine.read(Event.Gear.R, r.clock.t);
        for (int i = 0; i < 80; i++) {
            r.advance(50);
            engine.read(Event.Gear.R, r.clock.t);
            check(r.live() <= 1, "never two tracks at once");
        }
        check(r.started.size() >= 6, "the repeats all played: " + r.started.size());
        for (Track t : r.started) {
            check(t.gear && t.sound == 13, "every one is R's tone");
        }
    }

    static void droppedForWarning() {
        long len = GearToneCatalogue.lengthMs(13);
        // A once tone is dropped and never queued
        Drive d = new Drive(on());
        d.read(Event.Gear.P, 0);
        d.sound.warning = true;
        d.read(Event.Gear.D, 100);
        d.read(Event.Gear.D, 700);
        d.sound.warning = false;
        d.read(Event.Gear.D, 800);
        d.read(Event.Gear.D, 5000);
        eq(0, d.sound.played.size());
        // A repeating gear: its first tone is dropped, and the next comes a gap after the warning ends
        Drive r = new Drive(repeatingR(1000));
        r.read(Event.Gear.P, 0);
        r.sound.warning = true;
        r.read(Event.Gear.R, 100);
        r.read(Event.Gear.R, 700);
        r.read(Event.Gear.R, 1500);
        r.read(Event.Gear.R, 3000);
        eq(0, r.sound.played.size());
        r.sound.warning = false;
        r.read(Event.Gear.R, 3100);
        r.read(Event.Gear.R, 3100 + 999);
        eq(0, r.sound.played.size());
        r.read(Event.Gear.R, 3100 + 1000);
        eq(Arrays.asList(4100L), r.sound.times());
        // A repeat that is due while a warning plays is dropped too, and resumes a gap after it
        Drive s = new Drive(repeatingR(1000));
        s.read(Event.Gear.P, 0);
        s.read(Event.Gear.R, 100);
        s.read(Event.Gear.R, 700);
        s.sound.warning = true;
        s.read(Event.Gear.R, 700 + len + 1000);
        s.read(Event.Gear.R, 6000);
        eq(1, s.sound.played.size());
        s.sound.warning = false;
        s.read(Event.Gear.R, 6100);
        s.read(Event.Gear.R, 7099);
        eq(1, s.sound.played.size());
        s.read(Event.Gear.R, 7100);
        eq(2, s.sound.played.size());
    }

    static void deferredPin() throws Exception {
        String src = flat("GearToneEngine");
        check(src.contains("if(p.repeat){repeating=true;deferred=true;}return;"), "a repeating tone dropped for a warning sets deferred (the next one comes a gap after the warning)");
        check(count(src, "deferred=true;") == 2, "deferred is set where a tone is dropped and where a due repeat meets a warning");
        check(src.contains("if(repeating){paused=true;}if(candidate!=gear)"), "one read of another gear pauses the repeat and does not end it (G9)");
    }

    /* ------------------------------------------------------------------ T13 */

    static void stopPaths() throws Exception {
        WizardTests.Store store = new WizardTests.Store();
        store.data.put(SettingsCodec.GEAR_ON, true);
        store.data.put(SettingsCodec.GEAR_GAP[GearTones.R], 1000L);
        Sound sound = new Sound();
        FakeSource source = new FakeSource();
        final Clock clock = new Clock();
        Timers feed = new Timers(new AppPrefs(store), sound, source, clock);
        feed.apply();
        source.gearCode = 0x200230;
        feed.poll();
        clock.t += 100;
        source.gearCode = 0x200240;
        feed.poll();
        clock.t += 700;
        sound.now = clock.t;
        feed.poll();
        eq(1, sound.played.size());
        // The drive ends: the timer stops, the tone is faded out and nothing comes after
        int stops = sound.stops;
        feed.stop();
        check(!feed.running() && feed.stops == 1, "the timer stopped");
        check(sound.stops > stops, "a tone that sounds was stopped");
        clock.t += 60000;
        feed.poll();
        feed.poll();
        eq(1, sound.played.size());
        // Teardown (stopDrive, onDestroy, sleep and Exit all end there) stops the feed; the feed is made with the drive and dropped with it
        String drive = flat("DriveService");
        int at = drive.indexOf("privatevoidteardown(){");
        check(at > 0, "teardown");
        String body = drive.substring(at, drive.indexOf("@OverridepublicvoidonDestroy()", at));
        check(body.contains("if(gearTones!=null){gearTones.stop();gearTones=null;}"), "teardown stops the gear tone feed");
        check(body.indexOf("gearTones.stop()") < body.indexOf("chime.cancel()"), "the feed stops before the player is cancelled");
        check(has("DriveService", "gearTones = GearToneFeed.real(prefs, chime);"), "made with the drive, over the same player");
        check(has("DriveService", "gearTones.apply();"), "applied when the drive starts");
        eq(1, count(flat("DriveService"), "GearToneFeed.real("));
    }

    /* ------------------------------------------------------------------ T14 to T17 */

    static void gapRange() throws Exception {
        eq(200L, Theme.CHIME_GAP_MIN);
        eq(10000L, Theme.CHIME_GAP_MAX);
        eq(200L, Theme.CHIME_GAP_STEP);
        eq(1000L, GearTones.DEFAULT_GAP_MS);
        for (int g = 0; g < GearTones.GEARS; g++) {
            eq(1000L, GearTones.defaults().gapMs[g]);
            eq(Theme.CHIME_GAP_MAX, stored(SettingsCodec.GEAR_GAP[g], 99999L).gapMs[g]);
            eq(Theme.CHIME_GAP_MIN, stored(SettingsCodec.GEAR_GAP[g], 0L).gapMs[g]);
            eq(Theme.CHIME_GAP_MIN, stored(SettingsCodec.GEAR_GAP[g], -5L).gapMs[g]);
            eq(1000L, stored(SettingsCodec.GEAR_GAP[g], "x").gapMs[g]);
            eq(3000L, stored(SettingsCodec.GEAR_GAP[g], 3000).gapMs[g]);
            check(SettingsCodec.isLong(SettingsCodec.GEAR_GAP[g]), "a gap is stored as a long, like the chime's");
        }
        eq(Theme.CHIME_GAP_MAX, stored(SettingsCodec.GEAR_GAP_ALL, 99999L).gapAllMs);
        eq(1000L, GearTones.defaults().gapAllMs);
        check(SettingsCodec.isLong(SettingsCodec.GEAR_GAP_ALL), "long");
        // The widget is the chime's: its range and step come from the same Theme values
        String page = flat("SettingsActivity");
        check(count(page, "Theme.CHIME_GAP_MIN,Theme.CHIME_GAP_MAX,Theme.CHIME_GAP_STEP") >= 2, "the chime's gap and the gear gaps use one range");
        check(count(page, "SettingsCodec.GEAR_GAP_ALL") >= 1 && count(page, "SettingsCodec.GEAR_GAP[g]") >= 1, "the page has a gap for all gears and one for each");
        eq(Theme.VOLUME_MIN, stored(SettingsCodec.GEAR_VOLUME, 0).volume);
        eq(Theme.VOLUME_MAX, stored(SettingsCodec.GEAR_VOLUME, 500).volume);
    }

    static void keys() {
        String[] all = allKeys();
        eq(23, all.length);
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String key : all) {
            check(seen.add(key), key + " is in the list twice");
            check(Arrays.asList(SettingsCodec.RESET_KEYS).contains(key), key + " is put back by Reset all");
            check(Arrays.asList(SectionKeys.of(SettingsPages.GEAR)).contains(key), key + " is reset by the page's Reset section");
            for (int page = 0; page < SettingsPages.NAMES.length; page++) {
                check(page == SettingsPages.GEAR || !Arrays.asList(SectionKeys.of(page)).contains(key), key + " is on one page only");
            }
        }
        eq(all.length, SectionKeys.of(SettingsPages.GEAR).length);
        check(SectionKeys.resets(SettingsPages.GEAR), "the page has a Reset section");
        // An install from before: nothing stored for gear tones, so master off and every other value its default (G5)
        GearTones old = GearTones.from(new HashMap<String, Object>(SettingsCodec.encode(Settings.defaults())));
        check(!old.on, "an update comes up with gear tones off");
        check(!GearTones.defaults().on, "a fresh install too");
        // Wrong types and wild values give the default for that key only
        GearTones g = stored(SettingsCodec.GEAR_ON, "yes", SettingsCodec.GEAR_EACH, 3, SettingsCodec.GEAR_TONE_ALL, "x",
                SettingsCodec.GEAR_TONE[GearTones.D], 99, SettingsCodec.GEAR_TONE[GearTones.P], 0, SettingsCodec.GEAR_TONE[GearTones.R], 20,
                SettingsCodec.GEAR_PLAY[GearTones.N], "no");
        check(!g.on && g.each && g.toneAll == 1, "wrong types read as the defaults");
        eq(4, g.tone[GearTones.D]);
        eq(5, g.tone[GearTones.P]);
        eq(20, g.tone[GearTones.R]);
        check(!g.play[GearTones.N], "N's default is off");
        // Written and read back
        WizardTests.Store store = new WizardTests.Store();
        AppPrefs prefs = new AppPrefs(store);
        prefs.putBool(SettingsCodec.GEAR_ON, true);
        prefs.putBool(SettingsCodec.GEAR_EACH, false);
        prefs.putNumber(SettingsCodec.GEAR_TONE_ALL, 17);
        prefs.putNumber(SettingsCodec.GEAR_GAP_ALL, 2400);
        prefs.putNumber(SettingsCodec.GEAR_VOLUME, 65);
        prefs.putBool(SettingsCodec.GEAR_REPEAT_ALL, true);
        GearTones back = prefs.gearTones();
        check(back.on && !back.each && back.repeatAll, "booleans");
        eq(17, back.toneAll);
        eq(2400L, back.gapAllMs);
        eq(65, back.volume);
        check(store.data.get(SettingsCodec.GEAR_GAP_ALL) instanceof Long, "the gap is a long in the store");
        check(store.data.get(SettingsCodec.GEAR_VOLUME) instanceof Integer, "the volume an int");
    }

    private static String[] allKeys() {
        List<String> keys = new ArrayList<>(Arrays.asList(SettingsCodec.GEAR_ON, SettingsCodec.GEAR_EACH, SettingsCodec.GEAR_TONE_ALL,
                SettingsCodec.GEAR_REPEAT_ALL, SettingsCodec.GEAR_GAP_ALL, SettingsCodec.GEAR_VOLUME, SettingsCodec.GEAR_SETTLE));
        keys.addAll(Arrays.asList(SettingsCodec.GEAR_PLAY));
        keys.addAll(Arrays.asList(SettingsCodec.GEAR_TONE));
        keys.addAll(Arrays.asList(SettingsCodec.GEAR_REPEAT));
        keys.addAll(Arrays.asList(SettingsCodec.GEAR_GAP));
        return keys.toArray(new String[0]);
    }

    static void hiding() throws Exception {
        // Master off: every row but the switch (and the Now line) is gone
        for (Applies.Gear row : Applies.Gear.values()) {
            check(!Applies.gearRow(row, false, true, true, true), row + " is hidden while the switch is off");
            check(!Applies.gearRow(row, false, false, true, true), row + " is hidden while the switch is off, all gears");
        }
        // Each gear mode shows the per-gear rows and hides the all-gears rows; all gears the other way round
        check(Applies.gearRow(Applies.Gear.EACH_PICK, true, true, true, false), "the gear chips are in each-gear mode");
        check(!Applies.gearRow(Applies.Gear.EACH_PICK, true, false, true, false), "not in all-gears mode");
        check(Applies.gearRow(Applies.Gear.ALL_TONE, true, false, true, false) && !Applies.gearRow(Applies.Gear.ALL_TONE, true, true, true, false),
                "the all-gears tone only in all-gears mode");
        check(Applies.gearRow(Applies.Gear.ALL_PLAY, true, false, true, false) && !Applies.gearRow(Applies.Gear.ALL_PLAY, true, true, true, false), "play on");
        check(Applies.gearRow(Applies.Gear.ALL_REPEAT, true, false, true, false) && !Applies.gearRow(Applies.Gear.ALL_REPEAT, true, true, true, false), "once or repeat");
        // The gap: all gears only with Repeat; one gear's only while that gear is on Repeat. Arguments: row, master, each, gear on, repeat
        check(Applies.gearRow(Applies.Gear.ALL_GAP, true, false, true, true) && !Applies.gearRow(Applies.Gear.ALL_GAP, true, false, true, false), "all-gears gap needs Repeat");
        check(Applies.gearRow(Applies.Gear.EACH_GAP, true, true, true, true) && !Applies.gearRow(Applies.Gear.EACH_GAP, true, true, true, false), "the gear's gap needs Repeat");
        // Each gear: its tone only while it plays; Off hides the tone and the gap
        check(Applies.gearRow(Applies.Gear.EACH_TONE, true, true, true, false) && !Applies.gearRow(Applies.Gear.EACH_TONE, true, true, false, false),
                "the gear's tone needs the gear on");
        check(!Applies.gearRow(Applies.Gear.EACH_GAP, true, true, false, true), "a gear that is off has no gap row");
        // Volume: the master switch only
        check(Applies.gearRow(Applies.Gear.VOLUME, true, true, false, false) && Applies.gearRow(Applies.Gear.VOLUME, true, false, false, false), "volume shows with the switch");
        // Hiding writes nothing: the rules are pure and the page asks them through the one helper
        String page = flat("SettingsActivity");
        check(page.contains("widgets.dependent(") && page.contains("Applies.gearRow("), "the page hides rows through Dependents and Applies");
    }

    static void oneSwitch() throws Exception {
        WizardTests.Store store = new WizardTests.Store();
        AppPrefs prefs = new AppPrefs(store);
        check(!prefs.gearTones().on, "off");
        prefs.setGearOn(true);
        check(Boolean.TRUE.equals(store.data.get(SettingsCodec.GEAR_ON)) && prefs.gearTones().on, "the home switch writes the one key");
        // The page's toggle writes through putBool(key) with the same key: a flip from either side is seen by the other
        prefs.putBool(SettingsCodec.GEAR_ON, false);
        check(!prefs.gearTones().on, "the page's switch turned it off for the home row");
        prefs.setGearOn(!prefs.gearTones().on);
        check(prefs.gearTones().on, "and the home row turned it on again");
        check(has("AppPrefs", "void setGearOn(boolean on) { putBool(SettingsCodec.GEAR_ON, on); }"), "one writer");
        check(has("SettingsActivity", "widgets.toggle(\"Gear tones\", \"A short sound when the gear changes\", SettingsCodec.GEAR_ON,"), "the page's switch is that key");
        check(flat("SpeedLimitActivity").contains("prefs.setGearOn(!prefs.gearTones().on)"), "the home row flips it");
        // Both refresh from the stored value: the home row's text is rewritten at every refresh
        check(flat("SpeedLimitActivity").contains("GearTonesgears=prefs.gearTones();") && flat("SpeedLimitActivity").contains("show(gearLine,gears.summary(carGear));"), "the home strip reads the stored settings");
        // D23 fix 3 (U15): the home on/off is a switch like Chime, on the same key, read back from the stored value at every refresh
        String home = flat("SpeedLimitActivity");
        check(home.contains("privateSwitchViewgearSwitch;") && home.contains("gearSwitch=newSwitchView(this);"), "the home gear on/off is a SwitchView");
        check(home.contains("Ui.tapSwitch(this,gearSwitch,") && !home.contains("Ui.switchRow(this,\"Geartones\""), "the home gear switch is a bare switch in the Gear tones strip (U27)");
        check(home.contains("gearSwitch.set(gears.on);"), "the switch shows the stored value live");
        check(!home.contains("Geartones:on") && !home.contains("Geartones:off") && !home.contains("gearSwitch.setText("), "the home gear on/off is a text button again");
    }

    /* ------------------------------------------------------------------ T18, T19 */

    static void testButton() throws Exception {
        // Refused during a warning chime; a second tap stops it; a tap after it ended plays again
        Rig r = new Rig();
        r.seq.play(60, 500);
        check(!r.seq.previewGear(40, 5), "no test tone over a warning chime");
        check(!r.seq.previewGearAgain(40, 5), "no test tone over a warning chime (from the sheet)");
        eq(1, r.started.size());
        r.seq.cancel();
        check(r.seq.previewGear(40, 5), "the test tone plays");
        check(r.seq.previewing() && !r.seq.gearPlaying(), "it is a preview");
        check(!r.seq.previewGear(40, 5), "the second tap stops it");
        check(!r.seq.active() && r.started.get(1).faded, "stopped with a fade");
        // The sheet's tap restarts: the new tone is heard from the start
        check(r.seq.previewGearAgain(40, 6), "a tap on a tone");
        check(r.seq.previewGearAgain(40, 7), "and on another");
        eq(7, r.started.get(r.started.size() - 1).sound);
        eq(1, r.live());
        // A gear tone of a repeat does not lock the button: it is held only while it sounds, and the preview works in the gap
        Rig q = new Rig();
        final Rig rig = q;
        GearToneEngine engine = new GearToneEngine(new GearToneEngine.Sink() {
            @Override
            public boolean playTone(int volumePct, int tone) {
                return rig.seq.playGear(volumePct, tone);
            }

            @Override
            public boolean warningPlaying() {
                return rig.seq.warning();
            }

            @Override
            public void stopTone() {
                rig.seq.cancelGear();
            }
        });
        engine.settings(repeatingR(1000));
        engine.read(Event.Gear.P, q.clock.t);
        q.advance(100);
        engine.read(Event.Gear.R, q.clock.t);
        q.advance(700);
        engine.read(Event.Gear.R, q.clock.t);
        check(q.seq.gearPlaying(), "the first tone sounds");
        q.advance(Math.max(GearToneCatalogue.lengthMs(13), Theme.GEAR_TONE_HOLD_MIN_MS) + Theme.CHIME_END_MARGIN_MS);
        check(!q.seq.active() && engine.repeating(), "in the gap nothing is held and the repeat goes on");
        check(q.seq.previewGear(40, 5), "the test button works between two repeats");
        // Source: the home and the page buttons go through the player's gear preview
        check(flat("SpeedLimitActivity").contains("player.previewGear("), "the home row's play button");
        check(!flat("SettingsActivity").contains("player.previewGear("), "no Hear button on the page: a tone plays when it is tapped (G2)");
        check(flat("SettingsActivity").contains("player.previewGearAgain("), "the tone grid plays the tone just chosen from the start");
    }

    static void renderOnce() throws Exception {
        int before = GearToneWave.renders();
        short[] a = GearToneWave.render(Theme.CHIME_RATE_HZ, 12);
        int afterFirst = GearToneWave.renders();
        check(afterFirst == before || afterFirst == before + 1, "the first ask renders at most once");
        for (int i = 0; i < 50; i++) {
            check(GearToneWave.render(Theme.CHIME_RATE_HZ, 12) == a, "the same samples again");
        }
        eq(afterFirst, GearToneWave.renders());
        // A new tone is one more render, a new rate another
        int b = GearToneWave.renders();
        GearToneWave.render(Theme.CHIME_RATE_HZ, 18);
        GearToneWave.render(Theme.CHIME_RATE_HZ, 18);
        check(GearToneWave.renders() - b <= 1, "a second tone renders once");
        // A bad id reads as the first tone, and is cached with it
        check(GearToneWave.render(Theme.CHIME_RATE_HZ, 999) == GearToneWave.render(Theme.CHIME_RATE_HZ, 1), "an unknown id is the first tone");
        // The chime's own render is not routed through the cache, and the gear device only asks the cache
        check(has("ChimePlayer", "short[] wave = GearToneWave.render(Theme.CHIME_RATE_HZ, tone);"), "the gear device takes the kept samples");
    }

    /* ------------------------------------------------------------------ T20 and the rest */

    static void gates() throws Exception {
        String[] classes = {"GearToneCatalogue", "GearToneWave", "GearTones", "GearToneEngine", "GearToneFeed"};
        for (String cls : classes) {
            String src = flat(cls);
            check(!src.contains("switch("), cls + " has no switch");
            check(!src.contains("enum"), cls + " has no enum: the twenty tones are rows of a table, not values");
            check(!src.contains("setStreamVolume") && !src.contains("AudioManager"), cls + " never changes the car's volume");
        }
        for (String ui : new String[] {"ChimePlayer", "ChimeSequencer", "SettingsActivity", "SpeedLimitActivity", "DriveService"}) {
            String src = flat(ui);
            check(!src.contains("setStreamVolume") && !src.contains("WakeLock") && !src.contains("PowerManager.WAKE"), ui + " has no volume change and no wake lock");
        }
        check(!probeAllow("setStreamVolume"), "setStreamVolume is nowhere in the app allowlist");
        // The allowlist and the permissions are what they were: the gear tones call nothing new
        String manifest = new String(java.nio.file.Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), java.nio.charset.StandardCharsets.UTF_8);
        eq(9, count(manifest, "<uses-permission"));
        check(!manifest.contains("WAKE_LOCK") && !manifest.contains("MODIFY_AUDIO") && !manifest.contains("RECORD_AUDIO") && !manifest.contains("BLUETOOTH"),
                "no new permission");
        // The page and its keys are in their tables
        eq("Gear tones", SettingsPages.NAMES[SettingsPages.GEAR]);
        eq("Gear tones/Gear tones", SettingsPages.KEYS[SettingsPages.GEAR]);
        eq(SettingsPages.FEATURE_GEAR, SettingsPages.featureOf(SettingsPages.GEAR));
        eq(SettingsPages.GEAR, SettingsPages.pageOf("Gear tones/Gear tones"));
        // The tone list is a table in a non-UI class: the page and the sheet do not spell out its count
        check(!flat("SettingsActivity").contains("GearToneCatalogue.COUNT"), "the page does not spell out the count");
    }

    private static boolean probeAllow(String word) throws Exception {
        return new String(java.nio.file.Files.readAllBytes(probeDir.resolve("test/app-allowlist.txt")), java.nio.charset.StandardCharsets.UTF_8).contains(word);
    }

    static void tones() {
        eq(20, GearToneCatalogue.COUNT);
        java.util.Set<String> names = new java.util.HashSet<>();
        long total = 0;
        for (int tone = 1; tone <= GearToneCatalogue.COUNT; tone++) {
            String name = GearToneCatalogue.name(tone);
            check(name != null && !name.isEmpty() && names.add(name), "tone " + tone + " has its own name: " + name);
            long len = GearToneCatalogue.lengthMs(tone);
            check(len >= 50 && len <= 700, "tone " + tone + " is short: " + len + " ms");
            total += len;
            short[] w = GearToneWave.render(Theme.CHIME_RATE_HZ, tone);
            eq((int) Math.round(Theme.CHIME_RATE_HZ * len / 1000.0), w.length);
            int peak = 0;
            for (short s : w) {
                peak = Math.max(peak, Math.abs(s));
                check(s != Short.MIN_VALUE, "no clipped sample in tone " + tone);
            }
            check(peak > 0, "tone " + tone + " is not silent");
            check(Math.abs(w[0]) <= 0.02 * 32767 && Math.abs(w[w.length - 1]) <= 0.02 * 32767, "tone " + tone + " has no click at its ends: " + w[0] + ", " + w[w.length - 1]);
            // No jump between two samples beyond what a 5 kHz sine at this peak makes (a click would be a step)
            double limit = 2 * Math.PI * 5000 / Theme.CHIME_RATE_HZ * peak * 1.05 + 1;
            int worst = 0;
            for (int i = 1; i < w.length; i++) {
                worst = Math.max(worst, Math.abs(w[i] - w[i - 1]));
            }
            if (!hasSquare(tone)) {
                check(worst <= limit, "tone " + tone + " has no step: " + worst + " vs " + limit);
            }
        }
        check(total <= 4100, "all twenty are about 4 s together: " + total);
        // Noise is the same every time
        check(Arrays.equals(GearToneWave.make(Theme.CHIME_RATE_HZ, 3), GearToneWave.make(Theme.CHIME_RATE_HZ, 3))
                && Arrays.equals(GearToneWave.make(Theme.CHIME_RATE_HZ, 16), GearToneWave.make(Theme.CHIME_RATE_HZ, 16)), "a noise tone renders the same twice");
        // An id outside 1 to 20 reads as the first
        eq(GearToneCatalogue.name(1), GearToneCatalogue.name(0));
        eq(GearToneCatalogue.name(1), GearToneCatalogue.name(21));
        eq(20, GearToneCatalogue.chipIds().length);
        eq(20, GearToneCatalogue.chipNames().length);
        eq("1 Glass tick", GearToneCatalogue.chipNames()[0]);
        eq("13 Beep pair", GearToneCatalogue.chipNames()[12]);
    }

    private static boolean hasSquare(int tone) {
        for (double[] note : GearToneCatalogue.notes(tone)) {
            if (note[GearToneCatalogue.WAVE] == GearToneCatalogue.SQUARE) {
                return true;
            }
        }
        return false;
    }

    static void rulings() throws Exception {
        // N1: only while the drive runs: the feed is made with the drive and has no start of its own
        eq(1, count(flat("DriveService"), "GearToneFeed.real("));
        for (String cls : new String[] {"SettingsActivity", "SpeedLimitActivity", "WizardPage"}) {
            check(!flat(cls).contains("GearToneFeed"), cls + " never makes a feed: no tone outside the drive");
        }
        // N2: the chime's Mute, Chime off, Snooze and Hide everything do not reach it
        for (String cls : new String[] {"GearToneEngine", "GearToneFeed", "GearTones"}) {
            String src = flat(cls).toLowerCase();
            check(!src.contains("mute") && !src.contains("snooz") && !src.contains("session") && !src.contains("chimeon") && !src.contains("hidden"), cls + " ignores mute, snooze and hide");
        }
        // N3 amended by G13a: the settle is 0 by default and the owner's slider sets it; no extra spacing, no calls check
        eq(0L, Theme.GEAR_SETTLE_MS);
        check(!flat("GearToneEngine").contains("getMode") && !flat("ChimePlayer").contains("getActivePlaybackConfigurations"), "no call or voice prompt detection");
        // N4: the chime's channel
        Rig r = new Rig();
        r.channel = Settings.CHANNEL_WARNING;
        r.seq.playGear(40, 4);
        eq(Settings.CHANNEL_WARNING, r.started.get(0).channel);
        eq(40, r.started.get(0).volume);
        // N5: the test tone is the current gear's when a good gear is known, else D's
        GearTones each = on();
        eq(5, each.testTone(Event.Gear.P));
        eq(13, each.testTone(Event.Gear.R));
        eq(1, each.testTone(Event.Gear.N));
        eq(4, each.testTone(Event.Gear.D));
        eq(4, each.testTone(Event.Gear.UNKNOWN));
        eq(17, on(SettingsCodec.GEAR_EACH, false, SettingsCodec.GEAR_TONE_ALL, 17).testTone(Event.Gear.R));
        // The same gear is shown on the home row, with the repeat mark
        eq("R: Beep pair" + GearTones.REPEAT_MARK, each.summary(Event.Gear.R));
        eq("D: Step up", each.summary(Event.Gear.UNKNOWN));
        eq("R: off", on(SettingsCodec.GEAR_PLAY[GearTones.R], false).summary(Event.Gear.R));
        eq("All: Glass tick", on(SettingsCodec.GEAR_EACH, false).summary(Event.Gear.D));
        eq("All: Glass tick" + GearTones.REPEAT_MARK, on(SettingsCodec.GEAR_EACH, false, SettingsCodec.GEAR_REPEAT_ALL, true).summary(Event.Gear.D));
        eq("Off", GearTones.defaults().summary(Event.Gear.D));
    }

    static void defaults() {
        GearTones d = GearTones.defaults();
        check(!d.on, "master off (G5)");
        check(d.each, "each gear");
        eq(40, d.volume);
        eq(1, d.toneAll);
        check(!d.repeatAll, "once for all gears");
        check(d.play[GearTones.P] && d.play[GearTones.R] && !d.play[GearTones.N] && d.play[GearTones.D], "P R D on, N off");
        eq(5, d.tone[GearTones.P]);
        eq(13, d.tone[GearTones.R]);
        eq(1, d.tone[GearTones.N]);
        eq(4, d.tone[GearTones.D]);
        check(!d.repeat[GearTones.P] && d.repeat[GearTones.R] && !d.repeat[GearTones.N] && !d.repeat[GearTones.D], "only R repeats");
        eq("Step down", GearToneCatalogue.name(d.tone[GearTones.P]));
        eq("Beep pair", GearToneCatalogue.name(d.tone[GearTones.R]));
        eq("Step up", GearToneCatalogue.name(d.tone[GearTones.D]));
        // The plans
        GearTones.Plan r = GearTones.defaults().plan(Event.Gear.R);
        check(r != null && r.repeat && r.gapMs == 1000 && r.tone == 13 && r.volume == 40, "R repeats every 1 s");
        check(GearTones.defaults().plan(Event.Gear.N) == null && GearTones.defaults().plan(Event.Gear.UNKNOWN) == null, "N and an unknown gear play nothing");
        GearTones all = on(SettingsCodec.GEAR_EACH, false, SettingsCodec.GEAR_TONE_ALL, 9, SettingsCodec.GEAR_REPEAT_ALL, true, SettingsCodec.GEAR_GAP_ALL, 2000L);
        GearTones.Plan a = all.plan(Event.Gear.D);
        check(a != null && a.tone == 9 && a.repeat && a.gapMs == 2000, "all gears: one tone, one repeat, one gap");
        check(all.plan(Event.Gear.N) == null, "N stays off in all-gears mode until it is turned on");
        eq("Now: off", GearTones.defaults().nowLine());
        check(on().nowLine().startsWith("Now: on · each gear · P Step down"), on().nowLine());
        check(on().nowLine().contains("R Beep pair, repeats every 1 s") && on().nowLine().endsWith("40 %"), on().nowLine());
    }


    /* ------------------------------------------------------------------ G13a, G13b, SS15 */

    static void settleTime() throws Exception {
        // G13a: the default is 0 and a tone plays on the first good read of a new gear
        eq(0L, GearTones.defaults().settleMs);
        Drive d = new Drive(onNow());
        d.read(Event.Gear.P, 0);
        eq(0, d.sound.played.size());
        d.read(Event.Gear.D, 100);
        eq(Arrays.asList(100L), d.sound.times());
        eq(4L, d.sound.played.get(0)[2]);
        // Another gear while a tone plays: the new gear's tone replaces it at once, with the sound stopped first and nothing queued
        int stops = d.sound.stops;
        d.read(Event.Gear.R, 350);
        eq(2, d.sound.played.size());
        eq(13L, d.sound.played.get(1)[2]);
        check(d.sound.stops > stops, "the sounding tone is stopped before the new gear's tone starts");
        // A repeat stops at the first good read of a different gear, no settle
        check(d.engine.repeating(), "R repeats");
        d.read(Event.Gear.P, 600);
        check(!d.engine.repeating(), "the next different gear stops the repeat at once");
        eq(3, d.sound.played.size());
        eq(5L, d.sound.played.get(2)[2]);
        // A newly settled gear stops a sounding tone even when it has no tone of its own (G13c)
        Drive n = new Drive(onNow());
        n.read(Event.Gear.P, 0);
        n.read(Event.Gear.D, 100);
        int before = n.sound.stops;
        n.read(Event.Gear.N, 200);
        check(n.sound.stops > before, "N plays nothing and still stops D's tone");
        eq(1, n.sound.played.size());
        // G13d: reads come every 100 ms, so a settle of 0.1 s waits one poll and 0.3 s three
        for (long steps = 1; steps <= 3; steps += 2) {
            Drive s = new Drive(onNow(SettingsCodec.GEAR_SETTLE, steps * 100));
            s.read(Event.Gear.P, 0);
            for (long k = 0; k <= steps; k++) {
                s.read(Event.Gear.D, 100 + k * Theme.GEAR_POLL_MS);
                eq(k < steps ? 0 : 1, s.sound.played.size());
            }
            eq(Arrays.asList(100 + steps * 100), s.sound.times());
        }
        check(flat("GearToneFeed").contains("newAnim.Every(Theme.Timing.GEAR_POLL,step)"), "the feed's one timer runs at the gear poll");
        // G13b: the slider's key, range, step and the hold of a wild stored value
        eq(1000L, Theme.GEAR_SETTLE_MAX_MS);
        eq(100L, Theme.GEAR_SETTLE_STEP_MS);
        eq(300L, stored(SettingsCodec.GEAR_SETTLE, 300L).settleMs);
        eq(1000L, stored(SettingsCodec.GEAR_SETTLE, 90000L).settleMs);
        eq(0L, stored(SettingsCodec.GEAR_SETTLE, -5L).settleMs);
        eq(0L, stored(SettingsCodec.GEAR_SETTLE, "x").settleMs);
        // With a settle of 0.3 s the tone waits for it, a flicker shorter than that plays nothing
        Drive s = new Drive(on(SettingsCodec.GEAR_SETTLE, 300L));
        s.read(Event.Gear.P, 0);
        s.read(Event.Gear.D, 100);
        s.read(Event.Gear.D, 399);
        eq(0, s.sound.played.size());
        s.read(Event.Gear.D, 400);
        eq(Arrays.asList(400L), s.sound.times());
        // The setting changes the next read with no restart: the engine takes it from settings()
        s.engine.settings(onNow());
        s.read(Event.Gear.R, 500);
        eq(2, s.sound.played.size());
        // Stored as a long, put back by both Resets
        WizardTests.Store store = new WizardTests.Store();
        AppPrefs prefs = new AppPrefs(store);
        prefs.putNumber(SettingsCodec.GEAR_SETTLE, 700);
        eq(700L, prefs.gearTones().settleMs);
        check(store.data.get(SettingsCodec.GEAR_SETTLE) instanceof Long, "the settle is a long in the store");
        // The page: the slider card, its range from Theme, its default from the defaults, the sub-line of G13b, in the Reset section
        String page = flat("SettingsActivity");
        check(page.contains(SourcePins.squash("\"Settle time\"")), "the slider is on the page");
        check(page.contains(SourcePins.squash("\"Wait this long in a new gear before its tone plays, so gears you pass through stay quiet. 0 plays at once.\"")),
                "the sub-line is the reworded one of settings-tidy G7");
        check(page.contains("SettingsCodec.GEAR_SETTLE,0,Theme.GEAR_SETTLE_MAX_MS,Theme.GEAR_SETTLE_STEP_MS"),
                "range 0 to 1 s in 0.1 s steps");
        check(page.contains("Widgets.fixed(GearTones.defaults().settleMs)"), "the default mark follows the default");
        check(Arrays.asList(SectionKeys.of(SettingsPages.GEAR)).contains(SettingsCodec.GEAR_SETTLE), "the Gear tones Reset section puts it back");
        check(Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.GEAR_SETTLE), "Reset all puts it back");
    }

    static void ownTab() throws Exception {
        // SS15: Gear tones is its own feature after Turn signals, one page, no side menu; Speed limit's menu has six pages
        String[] names = new String[SettingsPages.FEATURES.length];
        for (int f = 0; f < names.length; f++) {
            names[f] = SettingsPages.FEATURES[f].name;
        }
        eq(Arrays.asList("Speed limit", "Power bar", "Turn signals", "Blind spot", "Gear tones", "Sprint", "Charging", "Display", "App"), Arrays.asList(names));
        eq(4, SettingsPages.FEATURE_GEAR);
        eq(SettingsPages.FEATURE_GEAR, SettingsPages.featureOf(SettingsPages.GEAR));
        eq(1, SettingsPages.FEATURES[SettingsPages.FEATURE_GEAR].pages.length);
        check(SettingsPages.hasMenu(SettingsPages.FEATURE_GEAR), "every feature tab keeps the side menu");
        eq(8, SettingsPages.FEATURES[SettingsPages.FEATURE_SPEED].pages.length);
        for (int p : SettingsPages.FEATURES[SettingsPages.FEATURE_SPEED].pages) {
            check(p != SettingsPages.GEAR, "Speed limit's menu has no Gear tones");
        }
        eq("Gear tones/Gear tones", SettingsPages.KEYS[SettingsPages.GEAR]);
        eq(SettingsPages.GEAR, SettingsPages.pageOf("Gear tones/Gear tones"));
        // The channel line names the chime's channel and links to Chime
        String page = flat("SettingsActivity");
        check(page.contains(SourcePins.squash("widgets.custom(\"Channel\", \"Set on Speed limit › Chime\", row)")), "the channel info row (G8)");
        check(page.contains(SourcePins.squash("Ui.button(this, \"Open Chime ›\", false,")) && page.contains("goTo(SettingsPages.CHIME)"), "its button opens Chime, unfilled");
        // G13d: the value is set inside the watch from the live channel, never from a fixed name
        check(page.contains(SourcePins.squash("value.setText(prefs.settings().chimeChannel == Settings.CHANNEL_NAVIGATION ? \"Navigation\" : \"Warning\");")), "the channel value follows the live channel");
    }

    static void wiring() throws Exception {
        // The page: after Chime, a Now line, the switch, the mode, the rows by mode, the sheet and Choose
        String page = flat("SettingsActivity");
        check(page.contains("page==SettingsPages.GEAR"), "the page opens");
        check(!java.nio.file.Files.exists(probeDir.resolve("src/com/zkerhub/link/app/GearToneSheet.java")), "the tone sheet is gone (O3)");
        check(page.contains("GearToneCatalogue.chipNames()") && page.contains("widgets.choiceTone("), "the page lists the twenty names as a grid");
        check(page.contains("SettingsCodec.GEAR_EACH") && page.contains("SettingsCodec.GEAR_VOLUME"), "mode and volume rows");
        check(flat("Widgets").contains("}},newAllow(){@Overridepublicbooleanof(longv){if(v==current.get()){after.run();returnfalse;}returntrue;}},true);"), "the tone grid is the chime grid's (grid = true), and the chosen tone again only plays");
        // Home: one row in the Speed limit card with a play button and the switch, tapping the text opens the page
        String home = flat("SpeedLimitActivity");
        check(home.contains("SettingsPages.GEAR"), "the home row opens the page");
        check(home.contains("prefs.setGearOn("), "the switch");
        // Drive: the feed is applied on stored changes and ticks
        String drive = flat("DriveService");
        check(count(drive, "gearTones.apply();") >= 3, "applied at the start, at a stored change and at a tick");
        // The Settings screen is told what is in front: the preview of the sheet stops when the page changes
        check(page.contains("player.stopPreview();"), "leaving a page stops a test tone");
    }
}
