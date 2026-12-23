package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Plain-JVM tests for {@link WarningEngine}: every row of DECISIONS S26 (as amended by S27), every item of
 * refuter-03, the S27 threshold checks, a flood test and the rapid over/under swings O1-O10 of S28. Each case is one
 * table row (id, input, expected, actual). {@code ProbeTests} calls {@link #all()}, which throws if any row fails.
 * Run with {@code -Dengine.table=1} to print the whole table with the O1-O10 timelines.
 */
public final class EngineTests {
    private static final class Row {
        final String id;
        final String input;
        final String expected;
        final String actual;
        final boolean pass;

        Row(String id, String input, String expected, String actual, boolean pass) {
            this.id = id;
            this.input = input;
            this.expected = expected;
            this.actual = actual;
            this.pass = pass;
        }
    }

    private static final List<Row> rows = new ArrayList<>();

    interface Case {
        void run() throws Exception;
    }

    interface Speed {
        double at(long t);
    }

    public static void all() {
        rows.clear();
        Object[][] cases = {
            {"S26 rows 1-10", (Case) EngineTests::s1to10},
            {"S26 rows 11-18", (Case) EngineTests::s11to18},
            {"S26 rows 19-26", (Case) EngineTests::s19to26},
            {"S26 rows 27-30", (Case) EngineTests::s27to30},
            {"refuter-03 items 1-11", (Case) EngineTests::r1to11},
            {"refuter-03 items 12-22", (Case) EngineTests::r12to22},
            {"S27 thresholds", (Case) EngineTests::thresholds},
            {"flood", (Case) EngineTests::flood},
            {"S28 swings O1-O8", (Case) EngineTests::swings},
            {"S28 random swings O9-O10", (Case) EngineTests::randomSwings},
            {"S32 follow-ups", (Case) EngineTests::s32},
        };
        for (Object[] c : cases) {
            try {
                ((Case) c[1]).run();
            } catch (Throwable t) {
                rows.add(new Row("EXC " + c[0], "", "no exception", t.toString(), false));
            }
        }
        boolean table = System.getProperty("engine.table") != null;
        int failed = 0;
        StringBuilder bad = new StringBuilder();
        for (Row r : rows) {
            if (table) {
                System.out.println("| " + r.id + " | " + r.input + " | " + r.expected + " | " + r.actual + " | "
                        + (r.pass ? "PASS" : "FAIL") + " |");
            }
            if (!r.pass) {
                failed++;
                bad.append("\n  ").append(r.id).append(": expected <").append(r.expected).append("> actual <")
                        .append(r.actual).append('>');
            }
        }
        System.out.println("     engine table: " + rows.size() + " rows, " + failed + " failed");
        if (failed > 0) {
            throw new AssertionError(failed + " engine rows failed:" + bad);
        }
    }

    private static void row(String id, String input, String expected, Object actual) {
        String a = String.valueOf(actual);
        rows.add(new Row(id, input, expected, a, expected.equals(a)));
    }

    /** A property row: {@code measured} is what was seen, {@code ok} whether it meets {@code expected}. */
    private static void prop(String id, String input, String expected, boolean ok, String measured) {
        rows.add(new Row(id, input, expected, measured, ok));
    }

    /* ---------------------------------------------------------------- rig */

    private static Settings.Builder base() {
        return Settings.defaults().toBuilder().limitStaleMs(60000);
    }

    private static Settings.Builder chimey() {
        return base().chimeOn(true);
    }

    /** An engine plus a record of every change: state, source, chimes, cancels. Limit 70 is sent at t = 0. */
    private static final class Rig {
        final WarningEngine eng;
        final List<String> timeline = new ArrayList<>();
        final List<String> sources = new ArrayList<>();
        final List<Output.Chime> chimes = new ArrayList<>();
        final List<Long> cancels = new ArrayList<>();
        Output out;
        private Output.State state = Output.State.OFF;
        private Output.Source source = Output.Source.NONE;

        Rig(Settings s) {
            this(s, true);
        }

        Rig(Settings s, boolean limit70) {
            eng = new WarningEngine(s);
            if (limit70) {
                limit(0, 70);
            }
        }

        Output send(Event e) {
            out = eng.onEvent(e);
            if (out.state != state) {
                state = out.state;
                timeline.add(out.time + ":" + out.state);
            }
            if (out.source != source) {
                source = out.source;
                sources.add(out.time + ":" + out.source);
            }
            chimes.addAll(out.chimes);
            if (out.cancel) {
                cancels.add(out.time);
            }
            return out;
        }

        Output limit(long t, int l) {
            return send(Event.limit(t, l, false));
        }

        Output car(long t, double v) {
            return send(Event.carSpeed(t, v));
        }

        Output gps(long t, double v) {
            return send(Event.gpsSpeed(t, v));
        }

        Output tick(long t) {
            return send(Event.tick(t));
        }

        Output set(long t, Settings s) {
            return send(Event.settings(t, s));
        }

        Output gear(long t, Event.Gear g) {
            return send(Event.gear(t, g));
        }

        /** Car speed and a tick at every {@code step} ms from {@code from} (inclusive) to {@code to} (exclusive). */
        Rig run(long from, long to, long step, Speed f) {
            for (long t = from; t < to; t += step) {
                car(t, f.at(t));
                tick(t);
            }
            return this;
        }

        Rig hold(long from, long to, double v) {
            return run(from, to, 100, t -> v);
        }

        String tl() {
            return String.join(" ", timeline);
        }

        String src() {
            return String.join(" ", sources);
        }

        String ch() {
            List<String> l = new ArrayList<>();
            for (Output.Chime c : chimes) {
                l.add(c.time + "/" + c.volume);
            }
            return String.join(" ", l);
        }
    }

    /** The state after sending each speed in turn, 100 ms apart, with limit 70. */
    private static Output.State after(Settings s, double... speeds) {
        Rig r = new Rig(s);
        long t = 0;
        for (double v : speeds) {
            r.car(t, v);
            t += 100;
        }
        return r.out.state;
    }

    private static List<Long> starts(Rig r) {
        List<Long> l = new ArrayList<>();
        for (Output.Chime c : r.chimes) {
            l.add(c.time);
        }
        return l;
    }

    private static long minGap(Rig r) {
        long min = Long.MAX_VALUE;
        for (int i = 1; i < r.chimes.size(); i++) {
            min = Math.min(min, r.chimes.get(i).time - r.chimes.get(i - 1).time);
        }
        return min;
    }

    private static long maxGap(Rig r) {
        long max = 0;
        for (int i = 1; i < r.chimes.size(); i++) {
            max = Math.max(max, r.chimes.get(i).time - r.chimes.get(i - 1).time);
        }
        return max;
    }

    private static int count(String s, String what) {
        int n = 0;
        for (int i = s.indexOf(what); i >= 0; i = s.indexOf(what, i + 1)) {
            n++;
        }
        return n;
    }

    private static double osc(long t0, long t, double hi, double lo) {
        return ((t - t0) / 300) % 2 == 0 ? hi : lo;
    }

    /* ------------------------------------------------------- S26 rows */

    private static void s1to10() {
        Settings zero = base().minTimeMs(0).build();
        // 1
        Rig r = new Rig(base().minTimeMs(0).marginKmh(3).build());
        r.car(0, 73);
        String a = r.out.state.toString();
        r.car(100, 74);
        row("S1 warning point km/h", "limit 70, margin 3: speeds 73, 74", "OFF ON", a + " " + r.out.state);
        // 2
        r = new Rig(base().minTimeMs(0).marginPercent(10).build());
        r.car(0, 77);
        a = r.out.state.toString();
        r.car(100, 78);
        row("S2 warning point %", "limit 70, 10%: speeds 77, 78", "OFF ON", a + " " + r.out.state);
        // 3
        r = new Rig(base().minTimeMs(0).marginPercent(7).build());
        r.limit(0, 50);
        r.car(0, 53);
        a = r.out.state.toString();
        r.car(100, 54);
        row("S3 % rounding", "limit 50, 7%: speeds 53, 54", "OFF ON", a + " " + r.out.state);
        // 4
        r = new Rig(base().build());
        r.hold(0, 1000, 71);
        r.car(1000, 70);
        row("S4 minimum time", "over 0.9 s (71), then 70 at 1.0 s", "0:PENDING 1000:OFF", r.tl());
        // 5
        r = new Rig(base().build());
        r.hold(0, 1100, 71);
        row("S5 minimum time met", "over from 0 to 1.0 s", "0:PENDING 1000:ON", r.tl());
        // 6
        r = new Rig(zero);
        r.car(0, 71);
        row("S6 minimum time 0", "one over event", "0:ON", r.tl());
        // 7
        r = new Rig(zero);
        r.car(0, 75);
        r.car(100, 70);
        r.car(200, 69);
        r.car(300, 68);
        row("S7 clear-by hysteresis", "ON at 75, then 70, 69, 68", "0:ON 300:FADING", r.tl());
        // 8
        r = new Rig(base().build());
        r.hold(0, 1100, 75);
        r.car(1100, 60);
        r.car(1500, 75);
        row("S8 re-cross during fade", "ON, FADING at 1.1 s, 75 at 1.5 s (400 ms later)",
                "0:PENDING 1000:ON 1100:FADING 1500:ON", r.tl());
        Rig r8 = new Rig(base().build());
        r8.hold(0, 1100, 75);
        r8.car(1100, 60);
        r8.car(1899, 75);
        String within = r8.out.state.toString();
        Rig r8b = new Rig(base().build());
        r8b.hold(0, 1100, 75);
        r8b.car(1100, 60);
        r8b.car(1900, 75);
        row("S8b re-cross at the fade edge", "FADING at 1.1 s; 75 at 1.899 s (separately) and at 1.900 s",
                "ON then PENDING", within + " then " + r8b.out.state);
        // 9
        r = new Rig(base().build());
        r.hold(0, 1100, 75);
        r.car(1100, 60);
        r.tick(1899);
        String at1899 = r.out.state.toString();
        r.car(1900, 60);
        row("S9 fade ends", "FADING at 1.1 s with no re-cross", "FADING at 799 ms, OFF at 800 ms",
                at1899 + " at 799 ms, " + r.out.state + " at 800 ms");
        // 10
        r = new Rig(zero);
        r.car(0, 70);
        r.car(100, 75);
        r.car(200, 70);
        String stays = r.out.state.toString();
        r.car(300, 65);
        row("S10 5 km/h steps, clear-by 2", "70, 75, 70, 65", "ON at 70, FADING at 65",
                stays + " at 70, " + r.out.state + " at 65");
    }

    private static void s11to18() {
        // 11
        Rig r = new Rig(base().build());
        r.car(0, 75);
        r.gps(0, 75);
        r.tick(2000);
        r.tick(2001);
        row("S11 car speed stale", "car at 0, GPS fresh; ticks at 2000 and 2001 ms", "0:CAR 2001:GPS", r.src());
        // 12
        r.car(2200, 75);
        row("S12 car speed returns", "car event at 2.2 s", "0:CAR 2001:GPS 2200:CAR", r.src());
        // 13
        r = new Rig(chimey().minTimeMs(0).gpsFallback(false).build());
        r.hold(0, 100, 75);
        for (long t = 100; t <= 3000; t += 100) {
            r.tick(t);
        }
        r.tick(3801);
        row("S13 GPS fallback off", "ON at 0, car silent, no GPS",
                "src 0:CAR 2100:NONE; 0:ON 2100:FADING 2900:OFF; chimes 0/60",
                "src " + r.src() + "; " + r.tl() + "; chimes " + r.ch());
        // 14
        r = new Rig(chimey().minTimeMs(0).build());
        r.car(0, 75);
        r.gps(0, 75);
        r.tick(2001);
        r.tick(3000);
        r.tick(3001);
        r.tick(3801);
        row("S14 both stale", "car and GPS read at 0, then ticks only",
                "src 0:CAR 2001:GPS 3001:NONE; 0:ON 3001:FADING 3801:OFF; chimes 0/60",
                "src " + r.src() + "; " + r.tl() + "; chimes " + r.ch());
        // 15
        r = new Rig(base().minTimeMs(0).build());
        r.car(0, 75);
        r.send(Event.noLimit(500));
        row("S15 limit missing while ON", "ON, then no limit", "0:ON 500:FADING", r.tl());
        // 16
        r = new Rig(base().minTimeMs(0).build(), false);
        r.send(Event.limit(0, 50, true));
        r.hold(0, 500, 100);
        String off = r.tl();
        Rig w = new Rig(base().minTimeMs(0).warnOnDefault(true).build(), false);
        w.send(Event.limit(0, 50, true));
        w.car(0, 60);
        row("S16 OSM default 50", "limit 50 (default flag), speed 100; warn-on-default off / on",
                "[] / 0:ON", "[" + off + "] / " + w.tl());
        // 17
        r = new Rig(base().minTimeMs(0).build());
        r.car(0, 80);
        r.limit(100, 90);
        row("S17 limit changes while ON", "ON at 80, limit 70 to 90", "0:ON 100:FADING", r.tl());
        // 18
        r = new Rig(base().build(), false);
        r.limit(0, 90);
        r.car(0, 80);
        r.limit(1000, 60);
        r.hold(1000, 2100, 80);
        row("S18 limit drops", "speed 80, limit 90 to 60 at 1 s", "1000:PENDING 2000:ON", r.tl());
    }

    private static void s19to26() {
        // 19
        Rig r = new Rig(base().chimeOn(true).chimeRepeat(false).chimeLengthMs(200).chimeGapMs(200).minTimeMs(0)
                .build());
        r.car(0, 75);
        r.car(100, 60);
        r.car(500, 75);
        r.car(1000, 75);
        r.car(1100, 60);
        r.car(1900, 60);
        r.car(2000, 75);
        row("S19 chime once", "ON at 0, FADING, re-cross at 500 and 1000 (no chime), OFF at 1900, new episode at 2000",
                "chimes 0/60 2000/60", "chimes " + r.ch());
        // 20
        r = new Rig(chimey().minTimeMs(0).build());
        r.run(0, 12000, 500, t -> 75);
        r.car(12000, 60);
        r.run(12100, 14000, 100, t -> 60);
        row("S20 chime repeat", "length 0.5 s, gap 5 s, ON at 0; FADING at 12 s",
                "0/60 5500/60 11000/60; cancels []", r.ch() + "; cancels " + r.cancels);
        // 21
        r = new Rig(chimey().minTimeMs(0).chimeLengthMs(2000).chimeGapMs(200).build());
        r.hold(0, 7000, 75);
        prop("S21 gap extremes", "gap 0.2 s, length 2.0 s", "0 2200 4400 6600, never overlapping",
                r.ch().equals("0/60 2200/60 4400/60 6600/60") && minGap(r) >= 2000, r.ch());
        // 22
        r = new Rig(chimey().minTimeMs(0).chimeLengthMs(200).chimeGapMs(200).rising(true, 30, 100, 10).build());
        r.car(0, 75);
        r.car(1000, 70);
        r.car(2000, 80);
        r.car(3000, 95);
        r.car(4000, 72);
        row("S22 rising volume", "start 30, max 100, at +10; speeds 75, 70, 80, 95, 72 (T 70)",
                "0/65 1000/30 2000/100 3000/100 4000/44", r.ch());
        // 23
        r = new Rig(chimey().minTimeMs(0).chimeLengthMs(200).chimeGapMs(200).rising(true, 80, 40, 10).build());
        r.car(0, 75);
        r.car(1000, 70);
        r.car(2000, 80);
        row("S23 start above max", "start 80, max 40", "0/40 1000/40 2000/40", r.ch());
        // 24
        r = new Rig(chimey().minTimeMs(0).build());
        Output m = r.send(Event.mute(0, true));
        r.car(0, 75);
        row("S24 mute", "muted (the mute event cancels), then ON", "cancel true; 0:ON; chimes []",
                "cancel " + m.cancel + "; " + r.tl() + "; chimes [" + r.ch() + "]");
        // 25
        r = new Rig(chimey().minTimeMs(0).build());
        r.send(Event.visual(0, false));
        r.car(0, 75);
        row("S25 visual off, chime on", "visual off, ON", "ON, visual false, chime 0/60",
                r.out.state + ", visual " + r.out.visual + ", chime " + r.ch());
        // 26
        r = new Rig(base().minTimeMs(0).build());
        r.car(0, 75);
        r.set(100, base().minTimeMs(0).marginKmh(10).build());
        row("S26 settings change while ON", "ON at 75, margin raised to 10 (T 80) at 100 ms",
                "0:ON 100:FADING", r.tl());
    }

    private static void s32() {
        // N2: switch-on and unmute chime at once, inside the gap
        Rig r = new Rig(base().minTimeMs(0).chimeOn(true).build());
        r.car(0, 75);
        r.set(1000, base().minTimeMs(0).chimeOn(false).build());
        r.set(2000, base().minTimeMs(0).chimeOn(true).build());
        row("S32 N2 switch on while ON", "chime on at 0, off at 1000, on at 2000 (gap 5 s)", "0/60 2000/60", r.ch());
        r = new Rig(base().minTimeMs(0).chimeOn(true).build());
        r.car(0, 75);
        r.send(Event.mute(1000, true));
        r.send(Event.mute(2000, false));
        row("S32 N2 unmute while ON", "chime on, ON at 0, mute at 1000, unmute at 2000", "0/60 2000/60", r.ch());
        // N1: no overflow near Long.MAX_VALUE
        long big = Long.MAX_VALUE - 3000;
        r = new Rig(chimey().minTimeMs(0).build(), false);
        r.limit(big, 70);
        r.car(big, 75);
        r.car(big + 1000, 75);
        r.car(big + 2000, 75);
        row("S32 N1 no overflow", "chime at MAX-3000, speeds at +1 s and +2 s (length 0.5 s, gap 5 s)",
                (big + "/60"), r.ch());
        // N5: out-of-range settings are clamped
        Settings lo = Settings.defaults().toBuilder().marginKmh(-5).clearBy(-1).minTimeMs(-1).carStaleMs(-1)
                .limitStaleMs(-1).chimeLengthMs(0).chimeGapMs(0).volume(0).rising(true, 0, 0, 0).fadeMs(-1).build();
        Settings hi = Settings.defaults().toBuilder().marginKmh(99).clearBy(99).minTimeMs(99999).carStaleMs(99999)
                .limitStaleMs(999999).chimeLengthMs(99999).chimeGapMs(99999).volume(999).rising(true, 999, 999, 99)
                .fadeMs(-1).build();
        row("S32 N5 clamp low", "every field below its range",
                "0 0 0 1000 5000 200 200 10 10 10 1 200",
                lo.margin + " " + lo.clearBy + " " + lo.minTimeMs + " " + lo.carStaleMs + " " + lo.limitStaleMs
                        + " " + lo.chimeLengthMs + " " + lo.chimeGapMs + " " + lo.volume + " " + lo.risingStart
                        + " " + lo.risingMax + " " + lo.risingAt + " " + lo.fadeMs);
        Rig z = new Rig(base().minTimeMs(0).carStaleMs(0).build());
        for (long t = 0; t < 5000; t += 100) {
            z.car(t, 75);
            z.tick(t + 50);
        }
        row("S36 car stale 0 clamps to 1000", "stored car stale 0; car speed 75 every 100 ms, ticks between",
                "1000 0:ON", Settings.defaults().toBuilder().carStaleMs(0).build().carStaleMs + " " + z.tl());
        row("S32 N5 clamp high", "every field above its range",
                "20 5 3000 5000 60000 2000 10000 100 100 100 30",
                hi.margin + " " + hi.clearBy + " " + hi.minTimeMs + " " + hi.carStaleMs + " " + hi.limitStaleMs
                        + " " + hi.chimeLengthMs + " " + hi.chimeGapMs + " " + hi.volume + " " + hi.risingStart
                        + " " + hi.risingMax + " " + hi.risingAt);
    }

    private static void s27to30() {
        // 27
        Rig r = new Rig(base().minTimeMs(0).build());
        r.car(1000, 75);
        Output d = r.car(500, 60);
        Output same = r.car(1000, 60);
        row("S27 clock jump", "event at 500 after 1000; equal time 1000 is accepted",
                "dropped, count 1, ON; equal time kept (FADING)",
                (d.dropped ? "dropped" : "kept") + ", count " + d.droppedTotal + ", " + d.state + "; equal time "
                        + (same.dropped ? "dropped" : "kept") + " (" + same.state + ")");
        // 29
        r = new Rig(base().minTimeMs(0).build());
        String o1 = r.car(0, -5).dropped + "/" + r.out.droppedTotal;
        String o2 = r.car(10, 400).dropped + "/" + r.out.droppedTotal;
        String o3 = r.car(20, Double.NaN).dropped + "/" + r.out.droppedTotal;
        String o4 = r.car(30, 300).dropped + "/" + r.out.droppedTotal;
        String o5 = r.car(40, 0).dropped + "/" + r.out.droppedTotal;
        row("S29 negative or absurd speed", "-5, 400, NaN dropped; 300 and 0 kept",
                "true/1 true/2 true/3 false/3 false/3", o1 + " " + o2 + " " + o3 + " " + o4 + " " + o5);
        // 30
        r = new Rig(chimey().minTimeMs(0).build());
        r.car(0, 75);
        Output p = r.gear(100, Event.Gear.P);
        row("S30 gear P from ON", "ON, gear P", "OFF, cancel true", p.state + ", cancel " + p.cancel);
        Rig f = new Rig(base().minTimeMs(0).build());
        f.car(0, 75);
        f.car(100, 60);
        Output pf = f.gear(200, Event.Gear.P);
        Rig pe = new Rig(base().build());
        pe.car(0, 75);
        Output pp = pe.gear(100, Event.Gear.P);
        row("S30b gear P from FADING and PENDING", "FADING then P; PENDING then P", "OFF OFF", pf.state + " " + pp.state);
    }

    /* ------------------------------------------------ refuter-03 items */

    private static void r1to11() {
        // 1
        Rig r = new Rig(base().minTimeMs(0).build());
        r.car(0, 75);
        r.gear(100, Event.Gear.N);
        String n = r.out.state.toString();
        r.gear(200, Event.Gear.D);
        r.gear(300, Event.Gear.R);
        r.gear(400, Event.Gear.UNKNOWN);
        String rest = r.out.state.toString();
        r.gear(500, Event.Gear.P);
        row("R1 gear is a typed input", "ON; N, D, R, UNKNOWN keep it; P ends it", "ON ON OFF",
                n + " " + rest + " " + r.out.state);
        // 2
        Rig a = new Rig(chimey().minTimeMs(0).build());
        a.car(0, 75);
        boolean cp = a.gear(100, Event.Gear.P).cancel;
        Rig b = new Rig(chimey().minTimeMs(0).build());
        b.car(0, 75);
        boolean cm = b.send(Event.mute(100, true)).cancel;
        Rig c = new Rig(chimey().minTimeMs(0).build());
        c.car(0, 75);
        boolean co = c.set(100, chimey().minTimeMs(0).chimeOn(false).build()).cancel;
        Rig d = new Rig(chimey().minTimeMs(0).build());
        d.car(0, 75);
        boolean ch = d.send(Event.display(100, false)).cancel;
        Rig e = new Rig(chimey().minTimeMs(0).build());
        e.car(0, 75);
        boolean cmaster = e.set(100, chimey().minTimeMs(0).masterOn(false).build()).cancel;
        Rig f = new Rig(chimey().minTimeMs(0).build());
        f.car(0, 75);
        boolean cf = f.car(100, 60).cancel;
        row("R2 chime cancel", "gear P, mute, chime off, display hidden, master off; then FADING",
                "true true true true true false", cp + " " + cm + " " + co + " " + ch + " " + cmaster + " " + cf);
        // 3
        Rig s = new Rig(base().minTimeMs(0).build());
        s.car(0, 75);
        Output so = s.set(100, base().minTimeMs(0).marginKmh(10).build());
        Rig l = new Rig(base().minTimeMs(0).build());
        l.car(0, 80);
        Output lo = l.limit(100, 90);
        row("R3 changes act at their own time", "margin change and limit change, no speed event after",
                "FADING FADING", so.state + " " + lo.state);
        // 4
        r = new Rig(base().minTimeMs(0).build());
        r.car(0, 75);
        r.send(Event.limit(100, 50, true));
        r.car(900, 75);
        r.car(1000, 75);
        row("R4 OSM default fades", "ON at 60, limit becomes default 50", "0:ON 100:FADING 900:OFF", r.tl());
        // 5 (the flood itself is in flood())
        // 6 (thresholds())
        // 7
        String x70 = after(base().minTimeMs(0).build(), 70.0).toString();
        String x704 = after(base().minTimeMs(0).build(), 70.4).toString();
        String x705 = after(base().minTimeMs(0).build(), 70.5).toString();
        String x71 = after(base().minTimeMs(0).build(), 71.0).toString();
        Settings p7 = base().minTimeMs(0).marginPercent(7).build();
        Rig g = new Rig(p7);
        g.limit(0, 50);
        g.gps(0, 53.2);
        String gps532 = g.out.state.toString();
        row("R7 decimal speeds are rounded first", "limit 70: 70.0, 70.4, 70.5, 71.0; L50 7%: GPS 53.2",
                "OFF OFF ON ON OFF", x70 + " " + x704 + " " + x705 + " " + x71 + " " + gps532);
        // 8
        Settings c2 = base().minTimeMs(0).clearBy(2).build();
        Settings c1 = base().minTimeMs(0).clearBy(1).build();
        Settings c5 = base().minTimeMs(0).clearBy(5).build();
        row("R8 clear-by boundary", "T 70 after ON at 75: c2 68.0, 68.1, 68.5; c1 69, 70; c5 70, 65",
                "FADING FADING ON FADING ON ON FADING",
                after(c2, 75, 68.0) + " " + after(c2, 75, 68.1) + " " + after(c2, 75, 68.5) + " "
                        + after(c1, 75, 69) + " " + after(c1, 75, 70) + " " + after(c5, 75, 70) + " "
                        + after(c5, 75, 70, 65));
        // S181: clear-by 0 clears at the warning point, starts only above it
        Settings c0 = base().minTimeMs(2000).clearBy(0).build();
        Rig z0 = new Rig(c0);
        z0.car(0, 71);
        z0.car(2000, 71);
        z0.car(2100, 70);
        Rig z1 = new Rig(c0);
        z1.car(0, 70);
        z1.car(2000, 70);
        row("S181 clear-by 0", "T 70, min 2 s: 71 at 0 and 2 s; then 70. Apart: 70 at 0 and 2 s",
                "0:PENDING 2000:ON 2100:FADING; OFF",
                z0.tl() + "; " + z1.out.state);
        row("S181 clear-by range", "min token, default, 0 and 5 stored",
                "0 2 0 5", Theme.CLEAR_BY_MIN + " " + Settings.defaults().clearBy + " "
                        + Settings.defaults().toBuilder().clearBy(0).build().clearBy + " "
                        + Settings.defaults().toBuilder().clearBy(5).build().clearBy);
        // 9
        r = new Rig(base().marginKmh(3).minTimeMs(3000).build());
        r.car(0, 74);
        r.car(1000, 73);
        r.car(2000, 74);
        r.car(3000, 74);
        String at3000 = r.out.state.toString();
        r.car(4000, 74);
        r.car(5000, 74);
        row("R9 PENDING resets at or below T", "T 73, min 3 s; 74, 73, 74, 74, 74, 74 at 1 s steps",
                "0:PENDING 1000:OFF 2000:PENDING 5000:ON; PENDING at 3 s", r.tl() + "; " + at3000 + " at 3 s");
        // 10
        Rig u = new Rig(base().minTimeMs(3000).build());
        u.hold(0, 3000, 71);
        u.tick(2999);
        u.car(2999, 70);
        Rig v = new Rig(base().minTimeMs(3000).build());
        v.hold(0, 2999, 71);
        v.tick(2999);
        String p2999 = v.out.state.toString();
        v.car(3000, 71);
        row("R10 minimum-time boundary", "min 3 s: over for 2.999 s then under; over for 3.000 s",
                "never ON (" + "0:PENDING 2999:OFF); PENDING at 2999, ON at 3000",
                "never ON (" + u.tl() + "); " + p2999 + " at 2999, " + v.out.state + " at 3000");
        // 11
        Rig t1 = new Rig(base().carStaleMs(1000).build());
        t1.car(0, 75);
        t1.gps(0, 75);
        t1.tick(1000);
        t1.tick(1001);
        Rig t5 = new Rig(base().carStaleMs(5000).build());
        t5.car(0, 75);
        t5.gps(4000, 75);
        t5.tick(5000);
        t5.tick(5001);
        Rig tk = new Rig(base().build());
        tk.car(0, 75);
        tk.gps(0, 75);
        for (long t = 100; t <= 2200; t += 100) {
            tk.tick(t);
        }
        row("R11 car stale boundary, ticks only", "1 s: ticks at 1000, 1001; 5 s: 5000, 5001; 2 s: ticks only",
                "0:CAR 1001:GPS | 0:CAR 5001:GPS | 0:CAR 2100:GPS",
                t1.src() + " | " + t5.src() + " | " + tk.src());
    }

    private static void r12to22() {
        // 12
        Rig g = new Rig(base().minTimeMs(0).build());
        g.gps(0, 75);
        g.tick(3000);
        String s3000 = g.out.state.toString();
        g.tick(3001);
        Rig l = new Rig(base().minTimeMs(0).limitStaleMs(10000).build());
        l.hold(0, 10000, 75);
        l.car(10000, 75);
        String s10000 = l.out.state.toString();
        l.tick(10001);
        row("R12 GPS and limit staleness", "GPS age 3000 / 3001; limit age 10000 / 10001 while ON",
                "ON FADING | ON FADING",
                s3000 + " " + g.out.state + " | " + s10000 + " " + l.out.state);
        // 13
        Rig p = new Rig(base().minTimeMs(3000).carStaleMs(1000).build());
        for (long t = 0; t <= 3100; t += 100) {
            if (t <= 400) {
                p.car(t, 75);
            }
            p.gps(t, 74);
            p.tick(t);
        }
        Rig q = new Rig(base().minTimeMs(3000).carStaleMs(1000).gpsFallback(false).build());
        for (long t = 0; t <= 3100; t += 100) {
            if (t <= 400) {
                q.car(t, 75);
            }
            q.tick(t);
        }
        row("R13 source switch in PENDING", "car 75 for 0.4 s then silent, GPS 74, min time 3 s; and no GPS fallback",
                "0:PENDING 3000:ON src 0:CAR 1500:GPS | 0:PENDING 1500:OFF",
                p.tl() + " src " + p.src() + " | " + q.tl());
        // 14
        Rig f = new Rig(base().minTimeMs(0).carStaleMs(1000).fadeMs(2000).build());
        f.car(0, 75);
        f.gps(0, 75);
        f.car(100, 68);
        for (long t = 200; t <= 1300; t += 100) {
            f.gps(t, 75);
        }
        row("R14 source switch in FADING", "FADING on car 68 (fade 2 s); car goes stale, GPS reads 75",
                "0:ON 100:FADING 1200:ON src 0:CAR 1200:GPS", f.tl() + " src " + f.src());
        // 15
        Rig s = new Rig(chimey().minTimeMs(0).build());
        s.run(0, 20000, 100, t -> (t / 1000) % 2 == 0 ? 75 : 60);
        prop("R15 chime across ON-FADING-ON", "75/60 swing every 1 s, gap 5 s, length 0.5 s",
                "0 6000 12000 18000, never closer than 5500", s.ch().equals("0/60 6000/60 12000/60 18000/60")
                        && minGap(s) >= 5500, s.ch());
        // 16
        Rig e = new Rig(chimey().minTimeMs(0).chimeLengthMs(200).chimeGapMs(200).rising(true, 30, 100, 10).build());
        e.car(0, 75);
        e.car(1000, 69);
        Rig w = new Rig(chimey().minTimeMs(0).marginKmh(5).rising(true, 30, 100, 10).build());
        w.car(0, 80);
        row("R16 rising volume from T, sampled at the chime", "speed 69 in the clear band (T 70); T 75, speed 80",
                "0/65 1000/30 | 0/65", e.ch() + " | " + w.ch());
        // 17
        Rig a = new Rig(chimey().minTimeMs(0).chimeLengthMs(2000).build());
        a.hold(0, 100, 75);
        a.set(100, chimey().minTimeMs(0).chimeLengthMs(200).chimeGapMs(200).build());
        a.hold(200, 2300, 75);
        Rig b = new Rig(chimey().minTimeMs(0).chimeGapMs(10000).build());
        b.hold(0, 1000, 75);
        b.set(1000, chimey().minTimeMs(0).chimeGapMs(200).build());
        Rig c = new Rig(base().minTimeMs(0).chimeOn(false).build());
        c.car(0, 75);
        c.set(100, chimey().minTimeMs(0).build());
        Rig o = new Rig(base().minTimeMs(0).chimeRepeat(false).chimeOn(false).build());
        o.car(0, 75);
        o.set(100, base().minTimeMs(0).chimeRepeat(false).chimeOn(true).build());
        Rig o2 = new Rig(base().minTimeMs(0).chimeRepeat(false).chimeOn(true).build());
        o2.car(0, 75);
        o2.set(50, base().minTimeMs(0).chimeRepeat(false).chimeOn(false).build());
        o2.set(100, base().minTimeMs(0).chimeRepeat(false).chimeOn(true).build());
        row("R17 settings change mid-chime", "length 2 s to 0.2 s; gap 10 s to 0.2 s; chime on while ON (repeat, once); off and on in once mode",
                "0/60 2200/60 | 0/60 1000/60 | 100/60 | 100/60 | 0/60",
                a.ch() + " | " + b.ch() + " | " + c.ch() + " | " + o.ch() + " | " + o2.ch());
        // 18
        Rig y = new Rig(chimey().chimeRepeat(false).chimeLengthMs(200).chimeGapMs(200).build());
        y.hold(0, 1100, 75);
        y.car(1100, 60);
        y.tick(1200);
        y.tick(1300);
        y.gear(1400, Event.Gear.P);
        y.gear(1600, Event.Gear.D);
        y.hold(1600, 2700, 75);
        row("R18 D-P-D within the fade", "ON, FADING at 1.1 s, P at 1.4 s, D at 1.6 s with speed over, once-chime",
                "0:PENDING 1000:ON 1100:FADING 1400:OFF 1600:PENDING 2600:ON; chimes 1000/60 2600/60",
                y.tl() + "; chimes " + y.ch());
        // 19
        String[] orders = new String[2];
        for (int k = 0; k < 2; k++) {
            Rig z = new Rig(base().minTimeMs(0).build());
            z.hold(0, 5000, 80);
            if (k == 0) {
                z.car(5000, 80);
                z.limit(5000, 90);
            } else {
                z.limit(5000, 90);
                z.car(5000, 80);
            }
            orders[k] = z.out.state.toString();
        }
        row("R19 simultaneous events", "speed 80 and limit 70 to 90 at the same time, both orders", "FADING FADING",
                orders[0] + " " + orders[1]);
        // 20
        Rig lp = new Rig(base().build());
        lp.hold(0, 500, 80);
        lp.limit(500, 60);
        lp.hold(500, 1100, 80);
        Rig lq = new Rig(base().build());
        lq.hold(0, 500, 80);
        lq.limit(500, 90);
        row("R20 limit change while PENDING", "limit 70 to 60 (still over); limit 70 to 90 (now under)",
                "0:PENDING 1000:ON | 0:PENDING 500:OFF", lp.tl() + " | " + lq.tl());
        // 21
        Settings k20 = base().minTimeMs(0).marginKmh(20).build();
        Rig m = new Rig(k20);
        m.limit(0, 130);
        m.car(0, 150);
        String t150 = m.out.state.toString();
        m.car(100, 151);
        Settings p20 = base().minTimeMs(0).marginPercent(20).build();
        Rig n = new Rig(p20);
        n.limit(0, 90);
        n.car(0, 108);
        String t108 = n.out.state.toString();
        n.car(100, 109);
        Rig lim = new Rig(base().build(), false);
        lim.limit(0, 4);
        lim.limit(1, 151);
        lim.limit(2, 5);
        lim.limit(3, 150);
        Rig sp = new Rig(base().build());
        sp.car(0, 301);
        sp.car(1, 300);
        row("R21 margin and range extremes",
                "20 km/h at 130; 20% at 90; 0% equals 0 km/h; limits 4, 151 dropped, 5, 150 kept; speed 301 dropped",
                "OFF ON | OFF ON | 70=70 | 2 dropped | 1 dropped",
                t150 + " " + m.out.state + " | " + t108 + " " + n.out.state + " | "
                        + WarningEngine.threshold(70, true, 0) + "=" + WarningEngine.threshold(70, false, 0) + " | "
                        + lim.out.droppedTotal + " dropped | " + sp.out.droppedTotal + " dropped");
        // 22
        Rig g1 = new Rig(chimey().minTimeMs(0).chimeLengthMs(200).chimeGapMs(10000).build());
        g1.hold(0, 21000, 75);
        Rig g2 = new Rig(chimey().minTimeMs(0).chimeLengthMs(200).chimeGapMs(200).build());
        g2.hold(0, 1700, 75);
        row("R22 gap extremes", "gap 10 s, length 0.2 s; gap 0.2 s, length 0.2 s",
                "0/60 10200/60 20400/60 | 0/60 400/60 800/60 1200/60 1600/60", g1.ch() + " | " + g2.ch());
    }

    private static void thresholds() {
        row("T-L100p13", "limit 100, 13%", "113", WarningEngine.threshold(100, true, 13));
        row("T-L100p15", "limit 100, 15%", "115", WarningEngine.threshold(100, true, 15));
        row("T-L100p16", "limit 100, 16%", "116", WarningEngine.threshold(100, true, 16));
        row("T-L25p16", "limit 25, 16%", "29", WarningEngine.threshold(25, true, 16));
        row("T-L50p7", "limit 50, 7%", "53", WarningEngine.threshold(50, true, 7));
        row("T-L90p20", "limit 90, 20%", "108", WarningEngine.threshold(90, true, 20));
        row("R6 float error cases through the engine", "L100 15%: speeds 115 then 116", "OFF ON",
                after2(100, base().minTimeMs(0).marginPercent(15).build(), 115) + " "
                        + after2(100, base().minTimeMs(0).marginPercent(15).build(), 116));
    }

    private static Output.State after2(int limit, Settings s, double speed) {
        Rig r = new Rig(s, false);
        r.limit(0, limit);
        r.car(0, speed);
        return r.out.state;
    }

    /* ------------------------------------------------------------ flood */

    private static void flood() {
        // 28 / R5: 1,000 mixed events in 1 s, the same events delivered with pauses, must agree event by event.
        Settings s = chimey().build();
        Random rnd = new Random(11);
        List<Event> events = new ArrayList<>();
        events.add(Event.limit(0, 70, false));
        for (int i = 0; i < 1000; i++) {
            long t = i;
            events.add(i % 5 == 4 ? Event.tick(t) : Event.carSpeed(t, 60 + rnd.nextInt(21)));
        }
        List<String> fast = feed(s, events, 0);
        List<String> slow = feed(s, events, 97);
        boolean same = fast.equals(slow);
        boolean bounded = true;
        WarningEngine probe = new WarningEngine(s);
        for (Event e : events) {
            bounded &= probe.onEvent(e).chimes.size() <= 1;
        }
        prop("S28 event flood: same as slow", "1,000 mixed car and tick events in 1 s, fast vs paused",
                "identical outputs, at most one chime per event", same && bounded,
                "identical=" + same + ", bounded=" + bounded + ", last=" + fast.get(fast.size() - 1));
        // R5: flood covering less than the minimum time, ending over -> PENDING, not ON; and a full second -> ON
        List<Event> shortFlood = new ArrayList<>();
        shortFlood.add(Event.limit(0, 70, false));
        for (int i = 0; i < 1000; i++) {
            shortFlood.add(Event.carSpeed(i / 2, i == 999 ? 80 : (i % 2 == 0 ? 80 : 60)));
        }
        List<String> sfFast = feed(base().build(), shortFlood, 0);
        List<String> sfSlow = feed(base().build(), shortFlood, 131);
        String last = sfFast.get(sfFast.size() - 1);
        List<Event> longFlood = new ArrayList<>();
        longFlood.add(Event.limit(0, 70, false));
        for (int i = 0; i <= 1000; i++) {
            longFlood.add(Event.carSpeed(i, 80));
        }
        List<String> lfFast = feed(base().build(), longFlood, 0);
        String lastLong = lfFast.get(lfFast.size() - 1);
        prop("R5 flood shorter than the minimum time", "1,000 events in 0.5 s ending over; then 1.0 s of over",
                "PENDING (same as slow) ; ON at 1.0 s",
                sfFast.equals(sfSlow) && last.contains("PENDING") && lastLong.contains(" ON "),
                last + " ; " + lastLong);
    }

    private static List<String> feed(Settings s, List<Event> events, int pauseEvery) {
        WarningEngine e = new WarningEngine(s);
        List<String> out = new ArrayList<>();
        int n = 0;
        for (Event ev : events) {
            out.add(e.onEvent(ev).toString());
            if (pauseEvery > 0 && ++n % pauseEvery == 0) {
                try {
                    Thread.sleep(1);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        return out;
    }

    /* ------------------------------------------------------ S28 swings */

    private static Rig o3(Settings s) {
        Rig r = new Rig(s);
        r.hold(0, 1500, 75);
        r.run(1500, 13500, 100, t -> osc(1500, t, 71, 67));
        return r;
    }

    private static void swings() {
        // O1
        Rig r = new Rig(chimey().build());
        r.run(0, 10000, 100, t -> osc(0, t, 71, 70));
        prop("O1 71/70 every 300 ms from OFF", "10 s", "never ON, 17 PENDING, no chime",
                !r.tl().contains("ON") && count(r.tl(), "PENDING") == 17 && r.chimes.isEmpty(),
                "pending " + count(r.tl(), "PENDING") + ", chimes [" + r.ch() + "]; " + r.tl());
        // O2
        r = new Rig(chimey().build());
        r.hold(0, 1500, 75);
        r.run(1500, 13500, 100, t -> osc(1500, t, 71, 69));
        row("O2 ON then 71/69", "ON at 1 s, then swing to 13.4 s (12 s, to show the 3rd chime)",
                "0:PENDING 1000:ON; chimes 1000/60 6500/60 12000/60", r.tl() + "; chimes " + r.ch());
        // O3
        r = o3(chimey().build());
        prop("O3 ON then 71/67", "ON at 1 s, then swing to 13.4 s",
                "no OFF, FADING and ON alternate, chimes 5500 to 6100 apart",
                !r.tl().contains("OFF") && count(r.tl(), "FADING") >= 18 && r.chimes.size() >= 3
                        && minGap(r) >= 5500 && maxGap(r) <= 6100,
                "chimes " + r.ch() + "; " + r.tl());
        // O4
        r = new Rig(chimey().build());
        r.run(0, 30000, 100, t -> (t / 1500) % 2 == 0 ? 75 : 60);
        String grid = "1000/60 7000/60 13000/60 19000/60 25000/60";
        prop("O4 75 for 1.5 s / 60 for 1.5 s, 10 cycles", "chime repeat",
                "chimes " + grid + " (5500 or more apart)", r.ch().equals(grid) && minGap(r) >= 5500,
                "chimes " + r.ch() + "; " + r.tl());
        // O5
        Rig once = new Rig(chimey().chimeRepeat(false).build());
        once.run(0, 30000, 100, t -> (t / 1500) % 2 == 0 ? 75 : 60);
        prop("O5 O4 with chime once", "chime once", "chimes " + grid + " (5500 or more apart)",
                once.ch().equals(grid) && minGap(once) >= 5500, "chimes " + once.ch() + "; min gap " + minGap(once));
        // O6
        r = new Rig(chimey().build());
        r.run(0, 10000, 100, t -> (t % 1100) < 900 ? 75 : 60);
        prop("O6 75 for 0.9 s / 60 for 0.2 s", "10 s", "never ON, no chime", !r.tl().contains("ON") && r.chimes.isEmpty(),
                "chimes [" + r.ch() + "]; PENDING x" + count(r.tl(), "PENDING"));
        // O7
        // The car is silent for 2 s in every 4, and is read as stale 1 s later, so for that second the
        // engine holds the last car speed. The baseline is one source fed that same effective speed.
        Rig base3 = new Rig(chimey().build());
        Rig o7 = new Rig(chimey().carStaleMs(1000).build());
        double lastCar = 75;
        long lastCarT = 0;
        for (long t = 0; t < 13500; t += 100) {
            double v = t < 1500 ? 75 : osc(1500, t, 71, 67);
            if ((t / 2000) % 2 == 0) {
                o7.car(t, v);
                lastCar = v;
                lastCarT = t;
                base3.car(t, v);
            } else {
                o7.gps(t, v);
                base3.car(t, t - lastCarT <= 1000 ? lastCar : v);
            }
            o7.tick(t);
            base3.tick(t);
        }
        prop("O7 O3 with the source switching every 2 s", "car, GPS, car ... (car stale after 1 s; baseline holds the same car speed)",
                "same states and chimes as the one-source baseline; source CAR/GPS alternate",
                o7.tl().equals(base3.tl()) && o7.ch().equals(base3.ch()) && o7.sources.size() == 7,
                "src " + o7.src() + "; same timeline " + o7.tl().equals(base3.tl()) + "; same chimes "
                        + o7.ch().equals(base3.ch()));
        // O8
        r = o3(chimey().build());
        int before = r.cancels.size();
        r.gear(13500, Event.Gear.P);
        boolean cancelled = r.cancels.size() == before + 1;
        r.gear(13500, Event.Gear.D);
        r.run(13500, 15000, 100, t -> 75);
        String tail = r.tl().substring(r.tl().lastIndexOf("13500:OFF"));
        row("O8 O3, then P, then D at once with 75", "P and D at 13.5 s",
                "13500:OFF 13500:PENDING 14500:ON; chime 14500; true",
                tail + "; chime " + r.chimes.get(r.chimes.size() - 1).time + "; " + cancelled);
    }

    private static void randomSwings() {
        String a = invariants(chimey().build(), 7, 5500, 1000);
        prop("O9 random 60-80, seed 7, 600 events over 60 s", "limit 70, min 1 s, length 0.5 s, gap 5 s",
                "invariants hold (OK ...)", a.startsWith("OK"), a);
        String b = invariants(chimey().minTimeMs(0).chimeLengthMs(200).chimeGapMs(200).build(), 7, 400, 0);
        prop("O10 O9 with min time 0, gap 0.2 s, length 0.2 s", "same events", "invariants hold, chimes 400 ms or more apart",
                b.startsWith("OK"), b);
    }

    /** Runs 600 random speeds (60-80, one per 100 ms) and returns "OK ..." or the first broken invariant. */
    private static String invariants(Settings s, long seed, long minChimeGap, long minTime) {
        Random rnd = new Random(seed);
        WarningEngine e = new WarningEngine(s);
        e.onEvent(Event.limit(0, 70, false));
        Output.State prev = Output.State.OFF;
        long fadeStart = -1;
        long overRunStart = -1;
        boolean prevOver = false;
        long lastChime = Long.MIN_VALUE;
        long smallestGap = Long.MAX_VALUE;
        int chimes = 0;
        int transitions = 0;
        List<String> allowed = Arrays.asList("OFF>PENDING", "PENDING>OFF", "PENDING>ON", "ON>FADING", "FADING>ON",
                "FADING>OFF", "FADING>PENDING");
        for (int i = 0; i < 600; i++) {
            long t = i * 100L;
            int v = 60 + rnd.nextInt(21);
            boolean over = v > 70;
            if (over && !prevOver) {
                overRunStart = t;
            }
            prevOver = over;
            Output o = e.onEvent(Event.carSpeed(t, v));
            if (o.state != prev) {
                transitions++;
                String arrow = prev + ">" + o.state;
                boolean zeroMinOffOn = minTime == 0 && arrow.equals("OFF>ON");
                if (!allowed.contains(arrow) && !zeroMinOffOn) {
                    return "BAD arrow " + arrow + " at " + t;
                }
                if (o.state == Output.State.ON && prev != Output.State.FADING) {
                    if (!over || t - overRunStart < minTime) {
                        return "BAD ON without " + minTime + " ms over at " + t;
                    }
                }
                if (prev == Output.State.FADING && t - fadeStart > s.fadeMs) {
                    return "BAD fade lasted " + (t - fadeStart) + " at " + t;
                }
                if (o.state == Output.State.FADING) {
                    fadeStart = t;
                    if (v > 68) {
                        return "BAD FADING at speed " + v + " at " + t;
                    }
                }
                if (arrow.equals("PENDING>OFF") && over) {
                    return "BAD PENDING>OFF while over at " + t;
                }
                prev = o.state;
            }
            if (o.state == Output.State.FADING && t - fadeStart > s.fadeMs) {
                return "BAD fade still on at " + t;
            }
            for (Output.Chime c : o.chimes) {
                if (o.state != Output.State.ON) {
                    return "BAD chime outside ON at " + t;
                }
                if (lastChime != Long.MIN_VALUE) {
                    smallestGap = Math.min(smallestGap, c.time - lastChime);
                    if (c.time - lastChime < minChimeGap) {
                        return "BAD chime gap " + (c.time - lastChime) + " at " + t;
                    }
                }
                lastChime = c.time;
                chimes++;
            }
        }
        return "OK transitions=" + transitions + " chimes=" + chimes + " smallestChimeGap="
                + (smallestGap == Long.MAX_VALUE ? "n/a" : String.valueOf(smallestGap));
    }
}
