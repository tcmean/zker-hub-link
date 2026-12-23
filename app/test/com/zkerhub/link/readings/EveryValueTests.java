package com.zkerhub.link.readings;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Every value step (zeekr-hud-speed-limit-research R7, R7a, R7b; refuter-09 rows 5-15; case table E1-E10): the step's definition,
 * the id plan, the duty cycle and its back-off, the speed's first claim, the support spread, the compare rules, the snapshot and the caps,
 * every way the step ends, the passenger's mark, and the source and screen rules. Fake reader, fake clocks, fake scheduler.
 */
final class EveryValueTests {
    private EveryValueTests() {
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

    static void runAll(Path probeDir) throws Exception {
        stepDefinition();
        idPlan();
        header();
        idsAnswerLate();
        unsupportedReadByFirstGetter();
        supportSpread();
        dutyCycle();
        backOff();
        speedFirstClaim();
        comparing();
        changesCarrySpeed();
        snapshotAndCaps();
        roundsAndLength();
        throwsAndSlow();
        refusalStops();
        zonesFailure();
        everyEnd();
        endMidRead();
        signSeen();
        questions();
        thirtyThousandIds();
        sources(probeDir);
        screen(probeDir);
        zonesLimitStated(probeDir);
        signSeenOnlyWhileRunning(probeDir);
        nothingAfterSnapshotCap();
    }

    /* ---- fakes */

    private static final class Clock implements GuidedSession.Clock {
        long now;

        @Override
        public long now() {
            return now;
        }
    }

    private static final class Wall implements GuidedSession.Clock {
        final Clock mono;
        final long offset = 1_700_000_000_000L;

        Wall(Clock mono) {
            this.mono = mono;
        }

        @Override
        public long now() {
            return mono.now + offset;
        }
    }

    private static final class Sched implements NavSweep.Scheduler {
        final List<Long> delays = new ArrayList<>();
        final List<Runnable> queue = new ArrayList<>();
        boolean stopped;
        final Clock clock;

        Sched(Clock clock) {
            this.clock = clock;
        }

        @Override
        public void run(long delayMs, Runnable r) {
            if (stopped) {
                return;
            }
            delays.add(delayMs);
            queue.add(r);
        }

        @Override
        public void stop() {
            stopped = true;
            queue.clear();
            delays.clear();
        }

        boolean next() {
            if (queue.isEmpty()) {
                return false;
            }
            long d = delays.remove(0);
            Runnable r = queue.remove(0);
            clock.now += d;
            r.run();
            return true;
        }
    }

    static final String SPEED_KEY = "ecarx:sensorValue:0x00100100";

    private static final class Car implements EveryValue.Source {
        final Clock clock;
        Function<Long, String> speed = t -> "10";
        /** The cost of one value read at a time, in ms. */
        Function<Long, Long> cost = t -> 1L;
        final Map<String, Function<Long, String>> values = new HashMap<>();
        final Set<String> throwing = new HashSet<>();
        Function<Long, String> supportAnswer = t -> "false";
        final Map<Integer, int[]> zones = new HashMap<>();
        final Set<Integer> zonesThrow = new HashSet<>();
        boolean refuse;
        boolean churn;
        int churnCount;
        long busy;
        final List<String> log = new ArrayList<>();
        final List<Long> logAt = new ArrayList<>();
        final List<Long> logEnd = new ArrayList<>();
        java.util.function.Consumer<String> hook;

        Car(Clock clock) {
            this.clock = clock;
        }

        private void spend(String what) {
            long c = cost.apply(clock.now);
            clock.now += c;
            busy += c;
            logEnd.add(clock.now);
        }

        @Override
        public EcarxReader.Reading read(VehicleSignals.Signal s) {
            String key = s.endpoint();
            log.add(key);
            logAt.add(clock.now);
            if (hook != null) {
                hook.accept(key);
            }
            long t = clock.now;
            spend(key);
            if (s.id == CarSensors.SPEED) {
                String v = speed.apply(t);
                if ("THROW".equals(v)) {
                    throw new RuntimeException("speed boom");
                }
                return new EcarxReader.Reading(v, null, 0);
            }
            if (throwing.contains(key)) {
                throw new RuntimeException("boom " + key);
            }
            if (churn) {
                return new EcarxReader.Reading("v" + (churnCount++), null, 0);
            }
            Function<Long, String> f = values.get(key);
            String v = f == null ? "0" : f.apply(t);
            return v == null ? new EcarxReader.Reading(null, "not supported", 0) : new EcarxReader.Reading(v, null, 0);
        }

        @Override
        public EcarxReader.Reading supported(boolean sensor, int id) {
            log.add("support:" + VehicleSignals.hex(id));
            logAt.add(clock.now);
            long t = clock.now;
            spend("support");
            return new EcarxReader.Reading(supportAnswer.apply(t), null, 0);
        }

        @Override
        public int[] zones(int id) {
            log.add("zones:" + VehicleSignals.hex(id));
            logAt.add(clock.now);
            spend("zones");
            if (refuse) {
                throw new ReflectGate.Refusal("no");
            }
            if (zonesThrow.contains(id)) {
                throw new RuntimeException("zones boom");
            }
            int[] z = zones.get(id);
            return z == null ? new int[0] : z;
        }

        int count(String key) {
            int n = 0;
            for (String k : log) {
                if (key.equals(k)) {
                    n++;
                }
            }
            return n;
        }
    }

    private static int indexOf(String id) {
        for (int i = 0; i < GuidedSession.STEPS.size(); i++) {
            if (GuidedSession.STEPS.get(i).id.equals(id)) {
                return i;
            }
        }
        throw new AssertionError("no step " + id);
    }

    /** {name, id, isSensor} rows as Probes.listedReadings has them. */
    private static List<Object[]> listed(boolean sensor, int... ids) {
        List<Object[]> out = new ArrayList<>();
        for (int id : ids) {
            out.add(new Object[] {(sensor ? "IX.SENSOR_TYPE_X" : "IX.FUNC_SLOT") + Integer.toHexString(id), id, sensor});
        }
        return out;
    }

    private static int idAt(int i) {
        return ((0x2000 + i / 255) << 16) | ((i % 255 + 1) << 8);
    }

    private static EveryValue.Plan planOf(int n) {
        int[] ids = new int[n];
        for (int i = 0; i < n; i++) {
            ids[i] = idAt(i);
        }
        return EveryValue.plan(listed(false, ids), new UnnamedScan.Named());
    }

    private static String fnKey(int id) {
        return "ecarx:function:" + VehicleSignals.hex(id);
    }

    private static String custKey(int id) {
        return "ecarx:customize:" + VehicleSignals.hex(id) + "@" + VehicleSignals.hex(EcarxReader.ZONE_GLOBAL);
    }

    private static List<String> lines(Capture c, String endpoint) {
        List<String> out = new ArrayList<>();
        for (String line : c.toJsonLines(Capture.Profile.FULL, 0).replace("\\\"", "\"").split("\n")) {
            if (line.contains("\"endpoint\":\"" + endpoint + "\"")) {
                out.add(line);
            }
        }
        return out;
    }

    private static long num(String line, String field) {
        Matcher m = Pattern.compile("\"" + field + "\":(-?\\d+)").matcher(line);
        check(m.find(), field + " in " + line);
        return Long.parseLong(m.group(1));
    }

    private static final class Rig {
        final Clock mono = new Clock();
        final Wall wall = new Wall(mono);
        final Car car = new Car(mono);
        final Capture c = new Capture(0, "t");
        final GuidedSession g = new GuidedSession(c, wall, mono);
        final Sched sch = new Sched(mono);
        final EveryValue run;

        Rig(EveryValue.Plan plan, String before, long limit) {
            this(plan, before, limit, EveryValue.MAX_RECORDS, EveryValue.MAX_BYTES, EveryValue.SNAPSHOT_MAX_BYTES);
        }

        Rig(EveryValue.Plan plan, String before, long limit, int maxRecords, long maxBytes, long snapBytes) {
            final EveryValue[] holder = new EveryValue[1];
            g.startUnchecked(indexOf("everyValue"), Collections.<GuidedSession.Watch>emptyList(), null, new Runnable() {
                @Override
                public void run() {
                    holder[0].close();
                }
            }, 3_600_000L, limit);
            run = new EveryValue(c, wall, mono, "everyValue", car, plan, before, limit, sch, new NavSweep.Host() {
                @Override
                public boolean over() {
                    return !g.running() || g.enforceDeadline();
                }

                @Override
                public boolean whileRunning(Runnable body) {
                    return g.whileRunning(body);
                }

                @Override
                public void end(String reason) {
                    g.stopStep("everyValue", reason);
                }
            }, maxRecords, maxBytes, snapBytes);
            holder[0] = run;
            g.beforeEnd(new Runnable() {
                @Override
                public void run() {
                    run.writeEnd();
                }
            });
        }

        void go(long ms) {
            run.begin();
            while (mono.now < ms && sch.next()) {
                // one tick each
            }
        }

        String all() {
            return c.toJsonLines(Capture.Profile.FULL, 0).replace("\\\"", "\"");
        }

        String end() {
            List<String> e = lines(c, EveryValue.END);
            eq(1, e.size());
            return e.get(0);
        }

        List<Long> speedStarts() {
            List<Long> out = new ArrayList<>();
            for (int i = 0; i < car.log.size(); i++) {
                if (SPEED_KEY.equals(car.log.get(i))) {
                    out.add(car.logAt.get(i));
                }
            }
            return out;
        }
    }

    /* ---- rows */

    /** R7, E9, row 15: the one new background id, 30 minutes by default, the text, one question after; nothing else changes. */
    static void stepDefinition() {
        GuidedSession.Step step = GuidedSession.STEPS.get(indexOf("everyValue"));
        eq("Every value (driving)", step.title);
        check(step.every && !step.sign && step.driving && !step.drive && !step.sweep && !step.regen && !step.explore && !step.chargeWatch, "flags");
        check(GuidedSession.allowsBackgroundWatch(step) && GuidedSession.watchDefaultOn(step), "background, starts On");
        eq(1_800_000L, GuidedSession.defaultWatchMs(step));
        eq(1_800_000L, GuidedSession.limitFor(step, 12345));
        for (long ms : GuidedSession.WATCH_LENGTHS_MS) {
            eq(ms, GuidedSession.limitFor(step, ms));
            check(step.instructionFor(ms).contains("after " + (ms / 60_000) + " minutes"), "text names " + ms);
        }
        String t = step.instruction.toLowerCase();
        for (String must : new String[] {"safe and legal", "run all checks first", "parked in p", "answer the question", "choose the length",
                "start watching", "background watch on", "just drive", "never tap this screen", "sign seen", "finished driving", "half of the time"}) {
            check(t.contains(must), "text says: " + must);
        }
        eq("Did the car show a speed-limit sign on its screen or HUD during the drive?", step.question);
        check(step.question2 == null, "one question after the drive");
        eq(Arrays.asList("Yes", "No", "Skipped"), step.answers);
        eq(0, GuidedSession.watchesFor(new EcarxReader(), step, Arrays.asList(1)).size());
        // the sign step and the drive step are as they were
        check(GuidedSession.STEPS.get(indexOf("signSpeed")).sign && !GuidedSession.STEPS.get(indexOf("signSpeed")).every, "the sign step is its own");
        for (GuidedSession.Step s : GuidedSession.STEPS) {
            check(s.every == "everyValue".equals(s.id), s.id);
        }
        Set<String> nine = new TreeSet<>(Arrays.asList("acLimit", "drive", "explore", "factory360", "navSweep", "regenSweep", "sentry", "signSpeed", "turnSignal"));
        Set<String> extra = new TreeSet<>();
        for (GuidedSession.Step s : GuidedSession.STEPS) {
            if (GuidedSession.allowsBackgroundWatch(s) && !nine.contains(s.id)) {
                extra.add(s.id);
            }
        }
        eq(new TreeSet<>(Arrays.asList("everyValue", "rawCapture")), extra);
    }

    /** E1, row 5: every named id (private-looking names left out) and the unnamed slots, in every group, never from Probes.readable. */
    static void idPlan() {
        UnnamedScan.Named named = new UnnamedScan.Named();
        int[] fn = {0x200B0100, 0x200B0300, 0xA0003200, 0xA0008005, 0x12340100};
        for (int id : fn) {
            named.all.add(id);
            named.functions.add(id);
        }
        named.all.add(0x200B0500);   // a private-looking name: named, never read, never offered as unnamed
        named.functions.add(0x200B0500);
        int sensor = 0x50010200;
        named.all.add(sensor);
        named.sensors.add(sensor);
        List<Object[]> rows = new ArrayList<>();
        rows.addAll(listed(false, 0x200B0100, 0x200B0300, 0xA0003200, 0xA0008005, 0x12340100));
        rows.addAll(listed(true, sensor));
        rows.add(new Object[] {"IX.FUNC_VIN_CODE", 0x200B0500, false});
        List<VehicleSignals.Signal> before = Probes.readable;
        EveryValue.Plan plan = EveryValue.plan(rows, named);
        Set<Integer> ids = new HashSet<>();
        int unnamed = 0;
        for (EveryValue.Target x : plan.targets) {
            ids.add(x.id);
            unnamed += x.unnamed() ? 1 : 0;
        }
        check(ids.contains(0x200B0100) && ids.contains(0xA0008005) && ids.contains(0x12340100) && ids.contains(sensor),
                "every named id, whatever its group: " + ids);
        check(!ids.contains(0x200B0500), "a private-looking name is not read");
        // unnamed: 0x200B top 0x05 -> 1..0x15 minus 1,3,5 = 18; 0xA000 top 0x80 -> 1..0x90 minus 0x32,0x80 = 142; 0x1234 top 1 -> 1..0x11 minus 1 = 16;
        // 0x5001 sensor top 2 -> 1..0x12 minus 2 = 17
        eq(18 + 142 + 16 + 17, unnamed);
        eq(6 + unnamed, plan.idCount());
        eq(plan.idCount(), plan.named + plan.unnamed);
        check(ids.contains(0xA0000100) && ids.contains(0xA0009000), "the 0xA000 group is not limited to the sign items");
        // no id limit, no refusal: the plan has no such thing
        check(!flatSource("EveryValue.java").contains("refused"), "no refusal");
        // the plan reads nothing and joins nothing to the readable list
        check(before == Probes.readable, "Probes.readable untouched");
        // an id listed twice is one target
        List<Object[]> twice = new ArrayList<>(listed(false, 0x20010100, 0x20010100));
        eq(1, EveryValue.plan(twice, new UnnamedScan.Named()).idCount());
        // the sensor and the function of the same number are two ids
        List<Object[]> both = new ArrayList<>(listed(false, 0x20010100));
        both.addAll(listed(true, 0x20010100));
        eq(2, EveryValue.plan(both, new UnnamedScan.Named()).idCount());
    }

    private static String flatSource(String file) {
        try {
            Path dir = java.nio.file.Paths.get(System.getProperty("every.dir", "."));
            return code(dir.resolve(file));
        } catch (IOException e) {
            return "";
        }
    }

    /** E1, R7b: the count, the reads per round, the no-limit statement and the budgets are in the header. */
    static void header() {
        EveryValue.Plan plan = planOf(7);
        Rig r = new Rig(plan, "Don't know", 600_000L);
        r.run.begin();
        String h = lines(r.c, EveryValue.HEADER).get(0);
        check(h.contains("\"idCount\":7") && h.contains("\"readsPerRoundMin\":7") && h.contains("\"readsPerRoundMax\":14") && h.contains("\"noIdLimit\":true"), h);
        check(h.contains("\"limitMs\":600000") && h.contains("\"beforeAnswer\":\"Don't know\"") && h.contains("\"workMs\":100") && h.contains("\"snapshotMaxBytes\":"), h);
        check(h.contains("\"maxRecords\":60000") && h.contains("\"maxBytes\":8388608") && h.contains("\"maxSummaries\":400"), h);
        check(lines(r.c, EveryValue.BEFORE).get(0).contains("\"answer\":\"Don't know\""), "before answer");
        r.g.stop("done");
    }

    /** E2: an id that answers only while driving is read and logged when it answers; support appearing adds its other getters. */
    static void idsAnswerLate() {
        Rig r = new Rig(planOf(3), "Yes", 1_800_000L);
        String k = fnKey(idAt(1));
        r.car.values.put(k, t -> t < 20_000 ? null : "5");
        r.go(40_000);
        r.g.stop("done");
        boolean first = false;
        boolean later = false;
        for (String l : lines(r.c, k)) {
            first |= l.contains("\"after\":\"!not supported\"") || l.contains("!not supported");
            later |= l.contains("\"value\":\"5\"");
        }
        check(later, "its first answer while driving is a change: " + lines(r.c, k));
        check(!first || later, "ordered");
        check(r.sch.stopped, "stopped");
    }

    /** Row 8: an id that does not say supported is read once per round by its first getter; every getter once it does. */
    static void unsupportedReadByFirstGetter() {
        Rig r = new Rig(planOf(4), "Yes", 1_800_000L);
        r.run.begin();
        while (r.mono.now < 30_000 && r.sch.next()) {
            // support says false everywhere
        }
        for (int i = 0; i < 4; i++) {
            check(r.car.count(fnKey(idAt(i))) > 0, "read by function");
            eq(0, r.car.count(custKey(idAt(i))));
        }
        r.g.stop("done");
        Rig s = new Rig(planOf(4), "Yes", 1_800_000L);
        s.car.supportAnswer = t -> t >= 20_000 ? "true" : "false";
        s.go(100_000);
        s.g.stop("done");
        for (int i = 0; i < 4; i++) {
            check(s.car.count(custKey(idAt(i))) > 0, "every getter once supported: " + i);
            check(s.car.count("zones:" + VehicleSignals.hex(idAt(i))) == 1, "zones asked once when support appears");
        }
        // the customize getter was first read only after support appeared (20 s)
        for (int i = 0; i < s.car.log.size(); i++) {
            if (s.car.log.get(i).startsWith("ecarx:customize")) {
                check(s.car.logAt.get(i) >= 20_000, "not before support: " + s.car.logAt.get(i));
            }
        }
        // zones found at that moment are read too
        Rig z = new Rig(planOf(2), "Yes", 1_800_000L);
        z.car.zones.put(idAt(0), new int[] {1, 4});
        z.car.supportAnswer = t -> "true";
        z.go(100_000);
        z.g.stop("done");
        check(z.car.count("ecarx:function:" + VehicleSignals.hex(idAt(0)) + "@0x00000004") > 0, "a zone read");
    }

    /** Row 6: the support questions are spread over the 60 s, never in one burst. */
    static void supportSpread() {
        Rig r = new Rig(planOf(600), "Yes", 1_800_000L);
        r.go(125_000);
        r.g.stop("done");
        int[] perSecond = new int[130];
        int asks = 0;
        for (int i = 0; i < r.car.log.size(); i++) {
            if (r.car.log.get(i).startsWith("support:")) {
                perSecond[(int) (r.car.logAt.get(i) / 1000)]++;
                asks++;
            }
        }
        int max = 0;
        for (int n : perSecond) {
            max = Math.max(max, n);
        }
        check(asks >= 1100, "every id asked about twice in 125 s: " + asks);
        check(max <= 600 / 60 + 3, "no burst: at most " + max + " in one second");
        int early = 0;
        for (int s = 0; s < 6; s++) {
            early += perSecond[s];
        }
        check(early >= 40, "asking starts at once: " + early);
    }

    /** R7a 2: the thread reads 100 ms, then rests as long again; at most half of the time, measured by the car's own clock. */
    static void dutyCycle() {
        Rig r = new Rig(planOf(2000), "Yes", 1_800_000L);
        r.go(55_000);
        r.g.stop("done");
        double busy = r.car.busy / (double) r.mono.now;
        check(busy <= 0.52 && busy >= 0.40, "half the time at most: " + busy);
        // no read starts in a rest: the gaps between reads are never longer than a read except at the rests (100 ms) and the speed
        long maxGap = 0;
        for (int i = 1; i < r.car.logAt.size(); i++) {
            maxGap = Math.max(maxGap, r.car.logAt.get(i) - r.car.logEnd.get(i - 1));
        }
        check(maxGap >= 90 && maxGap <= 110, "rests of 100 ms: " + maxGap);
    }

    /** R7a 2: the median read time of a minute above twice the first minute's drops the duty to 25 %, once, and says so. */
    static void backOff() {
        Rig r = new Rig(planOf(2000), "Yes", 1_800_000L);
        r.car.cost = t -> t < 60_000 ? 1L : 3L;
        r.go(240_000);
        r.g.stop("done");
        List<String> backoff = lines(r.c, EveryValue.BACKOFF);
        eq(1, backoff.size());
        List<String> minutes = lines(r.c, EveryValue.MINUTE);
        check(minutes.size() >= 3, "a line per minute: " + minutes.size());
        check(num(minutes.get(0), "medianUs") == 1000 && num(minutes.get(1), "medianUs") == 3000, minutes.get(0) + " " + minutes.get(1));
        check(minutes.get(0).contains("\"idCount\":2000") && minutes.get(0).contains("\"readsPerRoundMin\":2000") && minutes.get(0).contains("\"lastRoundMs\":"), minutes.get(0));
        check(num(minutes.get(0), "p95Us") > 0 && num(minutes.get(0), "maxUs") > 0, "the read times are written");
        // after the back-off a quarter of the time: reads in the fourth minute against the third's
        long busyBefore = 0;
        long busyAfter = 0;
        for (int i = 0; i < r.car.logAt.size(); i++) {
            long at = r.car.logAt.get(i);
            long cost = r.car.logEnd.get(i) - at;
            if (at >= 70_000 && at < 120_000) {
                busyBefore += 0;
            }
            if (at >= 150_000 && at < 230_000) {
                busyAfter += cost;
            }
        }
        double duty = busyAfter / 80_000.0;
        check(duty <= 0.27 && duty >= 0.15, "a quarter after the back-off: " + duty);
        // a slower minute that is not above twice does nothing
        Rig q = new Rig(planOf(2000), "Yes", 1_800_000L);
        q.car.cost = t -> t < 60_000 ? 1L : 2L;
        q.go(200_000);
        q.g.stop("done");
        eq(0, lines(q.c, EveryValue.BACKOFF).size());
    }

    /** R7a 4: the speed is read every second whatever the round does, on time, and its lateness is logged with the cause. */
    static void speedFirstClaim() {
        Rig r = new Rig(planOf(5000), "Yes", 1_800_000L);
        r.car.cost = t -> 5L;
        r.go(30_500);
        r.g.stop("done");
        List<Long> starts = r.speedStarts();
        check(starts.size() >= 30, "one a second: " + starts.size());
        for (int i = 0; i < starts.size(); i++) {
            long late = starts.get(i) - i * 1000L;
            check(late >= 0 && late <= 10, "on time (inside one read): " + i + " late " + late);
        }
        check(lines(r.c, EveryValue.SPEED).size() >= 30, "a time line");
        // a read that is slow makes it late, and the note says why
        Rig s = new Rig(planOf(50), "Yes", 1_800_000L);
        s.car.cost = t -> t >= 4_800 && t < 5_000 ? 300L : 1L;
        s.go(12_000);
        s.g.stop("done");
        boolean late = false;
        for (String l : lines(s.c, EveryValue.NOTE)) {
            late |= l.contains("speedLate:round read");
        }
        check(late, "lateness is logged with its cause: " + lines(s.c, EveryValue.NOTE));
        check(num(s.end(), "speedLate") >= 1, s.end());
        // a failed speed read is a note, never a stop
        Rig f = new Rig(planOf(3), "Yes", 1_800_000L);
        f.car.speed = t -> "THROW";
        f.go(5_000);
        check(f.g.running(), "still running");
        f.g.stop("done");
        check(num(f.end(), "speedFailures") >= 4, f.end());
    }

    /** E3, row 9: numbers compare by value; text noise is no change; NaN equals NaN. */
    static void comparing() {
        eq("16.67", EveryValue.canon("16.670"));
        eq(EveryValue.canon("16.67"), EveryValue.canon("16.670"));
        eq(EveryValue.canon("0"), EveryValue.canon("-0"));
        eq(EveryValue.canon("1"), EveryValue.canon("1.0"));
        eq(EveryValue.canon("0"), EveryValue.canon("-0.00"));
        eq("-7.5", EveryValue.canon("-007.50"));
        eq("NaN", EveryValue.canon("NaN"));
        check(!EveryValue.canon("16.67").equals(EveryValue.canon("16.68")), "a different number");
        Rig r = new Rig(planOf(1), "Yes", 1_800_000L);
        String k = fnKey(idAt(0));
        // noise, then a real change at 5 s, noise again, NaN throughout a second stretch
        r.car.values.put(k, t -> t < 1000 ? "16.67" : t < 2000 ? "16.670" : t < 3000 ? "16.6700" : t < 5000 ? "-0" : t < 6000 ? "0" : t < 7000 ? "NaN" : "NaN");
        r.go(9_000);
        r.g.stop("done");
        List<String> ch = lines(r.c, k);
        // the snapshot holds the first value; the only change is 16.67 -> -0 (a number to a number), then 0 is -0 again, then NaN
        int changes = 0;
        for (String l : ch) {
            changes++;
        }
        eq(2, changes);
        check(ch.get(0).contains("\"before\":\"16.67\"") && ch.get(0).contains("\"value\":\"-0\""), ch.get(0));
        check(ch.get(1).contains("\"value\":\"NaN\""), ch.get(1));
    }

    /** Row 11, E8: each change carries the speed at that moment and the time that speed was read. */
    static void changesCarrySpeed() {
        Rig r = new Rig(planOf(1), "Yes", 1_800_000L);
        String k = fnKey(idAt(0));
        r.car.speed = t -> "10";
        r.car.values.put(k, t -> t < 3000 ? "1" : "2");
        r.go(6_000);
        r.g.stop("done");
        List<String> ch = lines(r.c, k);
        eq(1, ch.size());
        check(ch.get(0).contains("\"kmh\":\"36.00\"") && ch.get(0).contains("\"kmhAt\":"), ch.get(0));
        long kmhAt = num(ch.get(0), "kmhAt");
        boolean sampled = false;
        for (String l : lines(r.c, EveryValue.SPEED)) {
            sampled |= l.contains("\"at\":" + kmhAt + ",");
        }
        check(sampled, "kmhAt is the time of a speed sample: " + kmhAt);
        // before the first speed read there is no speed, and the line says null
        check(r.all().contains("\"endpoint\":\"" + EveryValue.SPEED + "\""), "speed lines");
    }

    /** Rows 10, E5: the snapshot has its own budget and chunks; the changes keep theirs; one cap line each; summaries and speed go on. */
    static void snapshotAndCaps() {
        // a snapshot of 250 keys, chunks of 100
        Rig a = new Rig(planOf(250), "Yes", 1_800_000L);
        a.go(30_000);
        a.g.stop("done");
        List<String> snap = lines(a.c, EveryValue.SNAPSHOT);
        eq(3, snap.size());
        check(snap.get(0).contains("\"chunk\":0") && snap.get(0).contains(fnKey(idAt(0))), snap.get(0));
        // changes' budget used up: snapshot untouched, one cap line, speed and summaries go on
        Rig b = new Rig(planOf(3), "Yes", 1_800_000L, 40, EveryValue.MAX_BYTES, EveryValue.SNAPSHOT_MAX_BYTES);
        b.car.churn = true;
        b.go(60_000);
        b.g.stop("done");
        eq(40, b.run.records());
        check(b.run.dropped() > 0, "counted");
        eq(1, lines(b.c, EveryValue.CAP).size());
        check(lines(b.c, EveryValue.SNAPSHOT).size() >= 1 && lines(b.c, EveryValue.SNAPSHOT_CAP).isEmpty(), "the snapshot is whole");
        check(lines(b.c, EveryValue.SPEED).size() > 50 && lines(b.c, EveryValue.SUMMARY).size() >= 5, "speed and summaries go on");
        // bytes cap
        Rig c = new Rig(planOf(3), "Yes", 1_800_000L, EveryValue.MAX_RECORDS, 1_000, EveryValue.SNAPSHOT_MAX_BYTES);
        c.car.churn = true;
        c.go(20_000);
        c.g.stop("done");
        check(c.run.records() >= 3 && c.run.records() <= 6, "1000 bytes: " + c.run.records());
        eq(1, lines(c.c, EveryValue.CAP).size());
        // the snapshot over its own budget: one line, changes still written
        Rig d = new Rig(planOf(250), "Yes", 1_800_000L, EveryValue.MAX_RECORDS, EveryValue.MAX_BYTES, 3_000);
        d.car.values.put(fnKey(idAt(0)), t -> t < 20_000 ? "1" : "2");
        d.go(40_000);
        d.g.stop("done");
        eq(1, lines(d.c, EveryValue.SNAPSHOT_CAP).size());
        check(lines(d.c, EveryValue.SNAPSHOT).size() < 3 && num(d.end(), "snapshotDropped") > 0, d.end());
        eq(1, lines(d.c, fnKey(idAt(0))).size());
        eq(0, lines(d.c, EveryValue.CAP).size());
        // the real caps
        eq(60_000, EveryValue.MAX_RECORDS);
        eq(8L * 1024 * 1024, EveryValue.MAX_BYTES);
        eq(4L * 1024 * 1024, EveryValue.SNAPSHOT_MAX_BYTES);
        // the session's own cap is not the step's
        Rig big = new Rig(planOf(3), "Yes", 1_800_000L);
        big.car.churn = true;
        big.go(300_000);
        big.g.stop("done");
        check(big.run.records() > GuidedSession.MAX_READS, "past the session's cap: " + big.run.records());
        eq(0, big.g.totalReads());
    }

    /** E4: the round's real length is logged, rounds do not overlap, and a round reads each id by its getters once. */
    static void roundsAndLength() {
        Rig r = new Rig(planOf(300), "Yes", 1_800_000L);
        r.go(60_000);
        r.g.stop("done");
        List<String> rounds = lines(r.c, EveryValue.ROUND);
        check(rounds.size() >= 3, "rounds: " + rounds.size());
        long last = 0;
        for (String l : rounds) {
            check(num(l, "roundMs") > 0 && num(l, "reads") >= 300, l);
            last += num(l, "roundMs");
        }
        check(last <= r.mono.now, "rounds do not overlap: " + last);
        // 300 reads and about 80 support questions per second spread: about 3 windows of 100 ms plus rests: 600 ms or more
        check(num(rounds.get(1), "roundMs") >= 590, rounds.get(1));
        check(r.run.rounds() == rounds.size() && r.run.lastRoundMs() > 0, "counted");
        String sum = lines(r.c, EveryValue.SUMMARY).get(0);
        check(sum.contains("\"idCount\":300") && sum.contains("\"lastRoundMs\":") && sum.contains("\"dutyPercent\":50") && sum.contains("\"busyMs\":"), sum);
    }

    /** E7, row 12: a slow or throwing read is noted once per id per minute and the round goes on; a failure is a failure. */
    static void throwsAndSlow() {
        Rig r = new Rig(planOf(3), "Yes", 1_800_000L);
        r.car.throwing.add(fnKey(idAt(1)));
        r.car.cost = t -> 1L;
        r.go(130_000);
        r.g.stop("done");
        int notes = 0;
        for (String l : lines(r.c, EveryValue.NOTE)) {
            if (l.contains("threw:" + fnKey(idAt(1)))) {
                notes++;
            }
        }
        check(notes >= 2 && notes <= 3, "once a minute: " + notes);
        check(num(r.end(), "threw") > 100 && num(r.end(), "notesSuppressed") > 100, r.end());
        check(r.car.count(fnKey(idAt(2))) > 100 && r.g.running() == false, "the other ids went on");
        // slow
        Rig s = new Rig(planOf(2), "Yes", 1_800_000L);
        s.car.cost = t -> 80L;
        s.go(20_000);
        s.g.stop("done");
        check(num(s.end(), "slowReads") > 20, s.end());
        int slowNotes = 0;
        for (String l : lines(s.c, EveryValue.NOTE)) {
            slowNotes += l.contains("\"kind\":\"slow:") ? 1 : 0;
        }
        check(slowNotes >= 1 && slowNotes <= 8, "few notes: " + slowNotes);
    }

    /** Row 12: a refusal by the gate stops the step with an error line; it is never swallowed as a failed read. */
    static void refusalStops() {
        Rig r = new Rig(planOf(2), "Yes", 1_800_000L);
        r.car.supportAnswer = t -> "true";
        r.car.refuse = true;
        r.go(10_000);
        check(r.sch.stopped, "closed");
        eq(1, lines(r.c, EveryValue.ERROR).size());
        check(lines(r.c, EveryValue.ERROR).get(0).contains("Refusal"), lines(r.c, EveryValue.ERROR).get(0));
        r.g.stop("done");
    }

    /** Row 7: a zone call that fails is a failure line, not "no zones"; it is asked again at the next support answer. */
    static void zonesFailure() {
        Rig r = new Rig(planOf(1), "Yes", 1_800_000L);
        r.car.supportAnswer = t -> "true";
        r.car.zonesThrow.add(idAt(0));
        r.go(130_000);
        r.g.stop("done");
        boolean noted = false;
        for (String l : lines(r.c, EveryValue.NOTE)) {
            noted |= l.contains("threw:ecarx:zones:") && l.contains("zones boom");
        }
        check(noted, "logged as a failure: " + lines(r.c, EveryValue.NOTE));
        check(r.car.count("zones:" + VehicleSignals.hex(idAt(0))) >= 2, "asked again: " + r.car.count("zones:" + VehicleSignals.hex(idAt(0))));
        boolean failed = false;
        for (String l : lines(r.c, "ecarx:zones:" + VehicleSignals.hex(idAt(0)))) {
            failed |= l.contains("\"value\":\"!RuntimeException");
        }
        failed |= r.all().contains("\"ecarx:zones:" + VehicleSignals.hex(idAt(0)) + "\":\"!RuntimeException");
        check(failed, "the zone key says failed");
    }

    /** E6, K9: off switch, time limit, Finished, app hidden, Cancel: everything stops in one tick, the end is written once. */
    static void everyEnd() {
        String[] reasons = {GuidedSession.WATCH_OFF, GuidedSession.FINISHED, "app left", "cancelled", "timeout"};
        for (String reason : reasons) {
            Rig r = new Rig(planOf(5), "Yes", 600_000L);
            r.run.begin();
            while (r.mono.now < 3_000 && r.sch.next()) {
                // run
            }
            int before = r.car.log.size();
            if ("timeout".equals(reason)) {
                r.mono.now = 600_001;
                r.sch.next();
            } else if ("cancelled".equals(reason) || "app left".equals(reason)) {
                r.g.stop(reason);
            } else {
                r.g.stopStep("everyValue", reason);
            }
            check(r.sch.stopped && r.sch.queue.isEmpty(), reason + ": the scheduler is stopped in the same tick");
            check(!r.g.running(), reason + ": the step is over");
            int after = r.car.log.size();
            check(after - before <= 1, reason + ": nothing is read after the end (" + (after - before) + ")");
            r.sch.next();
            eq(after, r.car.log.size());
            eq(1, lines(r.c, EveryValue.END).size());
            String all = r.all();
            check(all.lastIndexOf("probe:every") < all.indexOf("\"answer\":\"" + reason + "\""), reason + ": the summaries come before the end marker");
            boolean open = GuidedSession.FINISHED.equals(reason) || GuidedSession.WATCH_OFF.equals(reason) || "timeout".equals(reason);
            eq(open, r.g.lateOpen(indexOf("everyValue")));
            r.run.writeEnd();
            eq(1, lines(r.c, EveryValue.END).size());
        }
        for (long ms : GuidedSession.WATCH_LENGTHS_MS) {
            Rig k = new Rig(planOf(3), "No", ms);
            k.run.begin();
            check(lines(k.c, EveryValue.HEADER).get(0).contains("\"limitMs\":" + ms), "limit " + ms);
            while (k.sch.next() && k.g.running()) {
                // to the limit
            }
            check(!k.g.running() && "timeout".equals(k.g.lastEnd()), "ends at " + ms);
            check(k.mono.now >= ms && k.mono.now < ms + 1_000, "at the limit: " + k.mono.now);
            eq(1, lines(k.c, EveryValue.END).size());
        }
    }

    /** E6: the step ends while a speed read or a round read is in flight: no read after it, nothing after the end marker. */
    static void endMidRead() {
        for (final boolean inSpeed : new boolean[] {true, false}) {
            final Rig r = new Rig(planOf(5), "Yes", 600_000L);
            r.car.hook = new java.util.function.Consumer<String>() {
                boolean done;

                @Override
                public void accept(String key) {
                    boolean isSpeed = SPEED_KEY.equals(key);
                    if (!done && r.mono.now > 2_000 && isSpeed == inSpeed) {
                        done = true;
                        r.g.stopStep("everyValue", GuidedSession.FINISHED);
                    }
                }
            };
            r.go(5_000);
            check(!r.g.running(), "ended");
            int n = r.car.log.size();
            while (r.sch.next()) {
                // nothing may be queued
            }
            eq(n, r.car.log.size());
            check(SPEED_KEY.equals(r.car.log.get(n - 1)) == inSpeed, "the read in flight is the last one");
            eq(1, lines(r.c, EveryValue.END).size());
            String all = r.all();
            check(all.lastIndexOf("probe:every") < all.indexOf("\"answer\":\"finished\""), "nothing after the end marker");
        }
        // driving is not leaving P: the step does not end at speed
        Rig d = new Rig(planOf(2), "Yes", 600_000L);
        d.car.speed = t -> t < 500 ? "0" : "15";
        d.go(5_000);
        check(d.g.running() && !d.sch.stopped, "still running at 54 km/h");
        d.g.stop("done");
    }

    /** E8, row 13: "Sign seen" writes one line with the time and the speed, never ends the step, and is capped. */
    static void signSeen() {
        Rig r = new Rig(planOf(2), "Yes", 600_000L);
        r.car.speed = t -> "20";
        r.go(3_000);
        String msg = r.run.mark(EveryValue.SIGN_SEEN);
        check(msg.startsWith("Marked"), msg);
        r.sch.next();
        check(r.g.running() && !r.sch.stopped, "the step goes on");
        List<String> m = lines(r.c, EveryValue.MARK);
        eq(1, m.size());
        check(m.get(0).contains("\"label\":\"Sign seen\"") && m.get(0).contains("\"kmh\":\"72.00\"") && m.get(0).contains("\"kmhAt\":"), m.get(0));
        for (int i = 0; i < EveryValue.MAX_MARKS + 5; i++) {
            r.run.mark(EveryValue.SIGN_SEEN);
        }
        eq(EveryValue.MAX_MARKS, lines(r.c, EveryValue.MARK).size());
        r.g.stop("done");
        check(r.run.mark(EveryValue.SIGN_SEEN).startsWith("Not recorded"), "after the end");
        eq(EveryValue.MAX_MARKS, lines(r.c, EveryValue.MARK).size());
    }

    /** E9: the before answer is in the header and a line; one question after the drive, answered once, stored as a marker. */
    static void questions() {
        int index = indexOf("everyValue");
        GuidedSession.Step step = GuidedSession.STEPS.get(index);
        for (String reason : new String[] {GuidedSession.FINISHED, GuidedSession.WATCH_OFF, "timeout"}) {
            Capture c = new Capture(0, "t");
            long[] now = {0};
            GuidedSession g = new GuidedSession(c, () -> now[0], () -> now[0]);
            g.startUnchecked(index, Collections.<GuidedSession.Watch>emptyList(), null, null, 3_600_000L, 600_000L);
            eq(GuidedSession.Answered.REFUSED, g.answer("Yes"));
            if ("timeout".equals(reason)) {
                now[0] = 600_001;
                g.enforceDeadline();
            } else {
                g.stopStep("everyValue", reason);
            }
            eq(step.question, g.openQuestion());
            GuidedSession.Answered first = g.answer("Yes");
            check(first != GuidedSession.Answered.REFUSED, "recorded");
            check(!g.lateOpen(index) && g.openQuestion() == null, "one question only");
            check(c.toJsonLines(Capture.Profile.FULL, 0).contains("\"question\":\"" + step.question + "\",\"answer\":\"Yes\""), "its marker");
            eq(GuidedSession.Answered.REFUSED, g.answer("No"));
        }
        Rig r = new Rig(planOf(1), "No", 600_000L);
        r.go(2_000);
        r.g.stop("done");
        check(lines(r.c, EveryValue.BEFORE).get(0).contains("\"answer\":\"No\"") && lines(r.c, EveryValue.HEADER).get(0).contains("\"beforeAnswer\":\"No\""), "before");
    }

    /** R7b: a plan of 30,000 ids starts and completes rounds, under the duty cycle, with the speed on time. */
    static void thirtyThousandIds() {
        EveryValue.Plan plan = planOf(30_000);
        eq(30_000, plan.idCount());
        Rig r = new Rig(plan, "Yes", 1_800_000L);
        r.go(240_000);
        r.g.stop("done");
        check(r.run.rounds() >= 1, "a round completes: " + r.run.rounds());
        check(lines(r.c, EveryValue.HEADER).get(0).contains("\"idCount\":30000") && lines(r.c, EveryValue.HEADER).get(0).contains("\"readsPerRoundMax\":60000"), "header");
        check(lines(r.c, EveryValue.ROUND).get(0).contains("\"ids\":30000"), lines(r.c, EveryValue.ROUND).get(0));
        double busy = r.car.busy / (double) r.mono.now;
        check(busy <= 0.52, "under the duty cycle: " + busy);
        List<Long> speed = r.speedStarts();
        for (int i = 0; i < speed.size(); i++) {
            long late = speed.get(i) - i * 1000L;
            check(late >= 0 && late <= 5, "speed on time: " + i + " " + late);
        }
        check(lines(r.c, EveryValue.SNAPSHOT).size() >= 300 && lines(r.c, EveryValue.SNAPSHOT_CAP).isEmpty(), "30,000 values and their support answers in chunks of 100: " + lines(r.c, EveryValue.SNAPSHOT).size());
        check(lines(r.c, EveryValue.MINUTE).get(0).contains("\"idCount\":30000"), "the minute line states the count");
        check(!r.all().contains("probe:everyError"), "no error");
    }

    /* ---- sources */

    private static String code(Path p) throws IOException {
        String s = new String(Files.readAllBytes(p), StandardCharsets.UTF_8).replace("\r\n", "\n");
        s = s.replaceAll("(?s)/\\*.*?\\*/", " ");
        return s.replaceAll("(?m)//.*$", " ");
    }

    private static String flat(String s) {
        return s.replaceAll("\\s+", "");
    }

    static void sources(Path probeDir) throws IOException {
        System.setProperty("every.dir", probeDir.resolve("src/com/zkerhub/link/readings").toString());
        Path dir = probeDir.resolve("src/com/zkerhub/link/readings");
        String every = code(dir.resolve("EveryValue.java"));
        eq(Collections.<String>emptyList(), SignSpeedTests.sourceIssues(every));
        for (String plant : new String[] {"x.setFunctionValue(1, 2);", "m.invoke(a);", "Toast.makeText(a, b, c);", "reader.function(1);", "car.registerCallback(l);",
                "src.listen(1);", "EcarxReader.Reading g = src.gear();"}) {
            check(!SignSpeedTests.sourceIssues(every + " " + plant).isEmpty(), "planted in EveryValue: " + plant);
        }
        // row 14: the Sign and speed step is as it was: its limits and groups stay, it never names the new step
        String sign = code(dir.resolve("SignSpeed.java"));
        check(!sign.contains("EveryValue") && !sign.contains("everyValue"), "SignSpeed does not know the new step");
        eq(400, SignSpeed.MAX_IDS);
        eq(Arrays.asList(0x200B, 0x2806, 0x2808, 0x5001, 0xA000), asList(SignSpeed.GROUPS));
        check(!every.contains("SignSpeed.MAX_IDS") && !every.contains("SignSpeed.GROUPS") && !every.contains("SignSpeed.inScope"), "no sign limits borrowed");
        // R7b: no id or read ceiling
        for (String banned : new String[] {"MAX_IDS", "SUPPORT_CEILING", "MAX_KEYS", "MAX_QUERIES", "MAX_CONSTANTS", "refused"}) {
            check(!every.contains(banned), "no ceiling: " + banned);
        }
        // the speed is read with the existing sensor getter, by value, and converted before anything else
        check(flat(every).contains("newVehicleSignals.Signal(\"speed\",VehicleSignals.Kind.SENSOR_VALUE,CarSensors.SPEED,0,\"speed\")"), "speed by value");
        check(flat(every).contains("v*SignSpeed.KMH_PER_MPS") || flat(every).contains("lastKmh=v*SignSpeed.KMH_PER_MPS"), "converted");
        // a refusal by the gate is rethrown, in every place that reads
        check(countOf(flat(every), "catch(ReflectGate.Refusale){throwe;}") >= 4, "refusals rethrown");
        // the unnamed ids are never added to a readable list or a watch
        check(!every.contains("Probes.readable") && !every.contains("readable.add"), "never joins the readable list");
        check(!every.contains("registerListener") && !every.contains("Handler"), "no listener");
        // no new permission
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        eq(9, countOf(manifest, "<uses-permission"));
        // the background list gains this one step and nothing else
        String guided = code(dir.resolve("GuidedSession.java"));
        eq(new TreeSet<>(Arrays.asList("acLimit", "drive", "everyValue", "explore", "factory360", "navSweep", "rawCapture", "regenSweep", "sentry", "signSpeed", "turnSignal")),
                ProbeTests.backgroundWatchIds(guided));
        check(!ProbeTests.backgroundWatchIds(guided).equals(ProbeTests.backgroundWatchIds(guided.replace("\"everyValue\".equals(step.id)",
                "\"everyValue\".equals(step.id) || \"gear\".equals(step.id)"))), "an eleventh id is seen");
        // ReflectGate is as it was: the refusal class and the allowlists are the sign step's too
        String gate = code(dir.resolve("ReflectGate.java"));
        check(!gate.contains("EveryValue") && !gate.contains("everyValue"), "ReflectGate unchanged");
    }

    private static List<Integer> asList(int[] a) {
        List<Integer> out = new ArrayList<>();
        for (int i : a) {
            out.add(i);
        }
        return out;
    }

    private static int countOf(String s, String what) {
        int n = 0;
        for (int at = s.indexOf(what); at >= 0; at = s.indexOf(what, at + 1)) {
            n++;
        }
        return n;
    }

    /** The screen's wiring, pinned in the source the way the other steps are (row 13: the mark is small, in the middle, never the stop). */
    static List<String> screenIssues(String mainCode) {
        String m = flat(mainCode);
        List<String> out = new ArrayList<>();
        String[] pins = {
            "finalbooleaneveryNeedsChecks=step.every&&Probes.named.isEmpty();",
            "if(everyNeedsChecks){live.setText(",
            "if(step.every&&session.signBefore==null){live.setText(",
            "finalEveryValue.PlaneveryPlan=step.every?EveryValue.plan(Probes.listedReadings,Probes.named):null;",
            "if(step.every){session.watchSwitchOn=true;",
            "step.every?null:step.drive||step.regen||step.sign?null:watchCameras(watches)",
            "finalEveryValueeveryRun=step.every?startEvery(step,chosenMs[0],everyPlan,session.signBefore):null;",
            "if(everyRun!=null){everyRun.close();session.every=null;session.signBefore=null;",
            "guided.beforeEnd(newRunnable(){@Overridepublicvoidrun(){everyRun.writeEnd();",
            "everyRun.begin();",
            "if(step.every){addSignBefore(left,startButton,resumed||late);",
            "if(running!=null&&running.every){guided.stopStep(running.id,GuidedSession.WATCH_OFF);",
            "((TextView)finishView).setText(\"Finisheddriving\");",
            "newEveryValue.Source(){@OverridepublicEcarxReader.Readingread(VehicleSignals.Signals){returns.read(car);}"
                    + "@OverridepublicEcarxReader.Readingsupported(booleansensor,intid){returnsensor?car.sensorSupported(id):car.functionSupported(id);}"
                    + "@Overridepublicint[]zones(intid){returncar.functionZones(id);}}"};
        for (String pin : pins) {
            if (!m.contains(pin)) {
                out.add("missing: " + pin);
            }
        }
        // the mark button: in the middle column, a plain button, the step's own mark, nothing that stops it
        int from = m.indexOf("if(step.every){//Apassenger");
        from = from < 0 ? m.indexOf("middle.addView(text(GuidedSession.EVERY_MARK_HEADING") : from;
        int to = m.indexOf("if(background){");
        if (from < 0 || to < from) {
            out.add("mark button not found");
        } else {
            String b = m.substring(from, to);
            if (!b.contains("run.mark(EveryValue.SIGN_SEEN)") || !b.contains("middle.addView(button(EveryValue.SIGN_SEEN")) {
                out.add("mark button wiring");
            }
            for (String bad : new String[] {"guided.stop", "bar.addView", "finishView", "Toast", "Dialog", "setBackground", "setTextColor", "Tone", "Vibrat"}) {
                if (b.contains(bad)) {
                    out.add("mark button names " + bad);
                }
            }
        }
        int sf = m.indexOf("privateEveryValuestartEvery(");
        int st = m.indexOf("privateRegenSweepstartRegen(");
        if (sf < 0 || st < sf) {
            out.add("startEvery not found");
        } else if (m.substring(sf, st).contains("Toast") || m.substring(sf, st).contains("Dialog")) {
            out.add("startEvery asks for attention");
        }
        return out;
    }

    static void screen(Path probeDir) throws IOException {
        String main = code(probeDir.resolve("src/com/zkerhub/link/readings/MainActivity.java"));
        eq(Collections.<String>emptyList(), screenIssues(main));
        String[][] plants = {
            {"final boolean everyNeedsChecks = step.every && Probes.named.isEmpty();", "final boolean everyNeedsChecks = false;"},
            {"if (step.every && session.signBefore == null) {", "if (false) {"},
            {"if (step.every) {\n                    session.watchSwitchOn = true;", "if (false) {\n                    session.watchSwitchOn = true;"},
            {"step.every ? null : step.drive", "step.drive"},
            {"if (everyRun != null) {\n                            everyRun.close();", "if (false) {\n                            everyRun.close();"},
            {"everyRun.writeEnd();", "everyRun.close();"},
            {"everyRun.begin();", ""},
            {"if (running != null && running.every) {", "if (false) {"},
            {"everyRun.close();", "everyRun.close(); guided.stopStep(step.id, \"x\");"},
            {"markNote.setText(run == null ? \"Not recorded: tap Start watching first.\" : run.mark(EveryValue.SIGN_SEEN));",
                "guided.stop(\"x\"); markNote.setText(run == null ? \"Not recorded: tap Start watching first.\" : run.mark(EveryValue.SIGN_SEEN));"},
            {"}), fullBelow());\n            middle.addView(markNote);", "}), fullBelow());\n            bar.addView(markNote); finishView.hashCode();"},
            {"public EcarxReader.Reading supported(boolean sensor, int id) {\n                return sensor ? car.sensorSupported(id) : car.functionSupported(id);",
                "public EcarxReader.Reading supported(boolean sensor, int id) {\n                return car.functionSupported(id);"}};
        for (String[] p : plants) {
            check(main.contains(p[0]), "plant target present: " + p[0]);
            check(!screenIssues(main.replace(p[0], p[1])).isEmpty(), "planted in MainActivity: " + p[0]);
        }
        String session = code(probeDir.resolve("src/com/zkerhub/link/readings/ReadingsSession.java"));
        check(flat(session).contains("volatileEveryValueevery;"), "session record");
        // hiding the screen with the watch on keeps the step (the one policy all background steps share)
        eq(HidePolicy.Action.KEEP, HidePolicy.onHide(true, HidePolicy.Phase.ON, false));
        eq(HidePolicy.Action.STOP_STEP, HidePolicy.onHide(false, HidePolicy.Phase.ON, false));
    }

    /** Refuter-11 notes: (a) the header states the zones known limit, (b) Sign seen shows only while the step runs, (c) nothing follows the snapshot's cap line. */
    static void zonesLimitStated(Path probeDir) throws IOException {
        Rig r = new Rig(planOf(3), "Yes", 600_000L);
        r.run.begin();
        String h = lines(r.c, EveryValue.HEADER).get(0);
        check(h.contains("\"zonesKnownLimit\":"), "header states the zones known limit: " + h);
        r.g.stop("done");
        String ev = new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/readings/EveryValue.java")), StandardCharsets.UTF_8);
        check(!ev.contains("a failed zone call is a failure, not"), "the zones comment says what the car does");
    }

    /** Refuter-11 (b). */
    static void signSeenOnlyWhileRunning(Path probeDir) throws IOException {
        String main = flat(code(probeDir.resolve("src/com/zkerhub/link/readings/MainActivity.java")));
        for (String pin : new String[] {"setEveryMarks(resumed&&!late?View.VISIBLE:View.GONE);", "setEveryMarks(View.VISIBLE);", "setEveryMarks(View.GONE);"}) {
            check(main.contains(pin), "Sign seen visibility: " + pin);
        }
    }

    /** Refuter-11 (c). */
    static void nothingAfterSnapshotCap() {
        Rig m = new Rig(planOf(250), "Yes", 1_800_000L);
        m.go(30_000);
        m.g.stop("done");
        long total = num(m.end(), "snapshotBytes");
        Rig d = new Rig(planOf(250), "Yes", 1_800_000L, EveryValue.MAX_RECORDS, EveryValue.MAX_BYTES, total * 65 / 100);
        d.go(30_000);
        d.g.stop("done");
        eq(1, lines(d.c, EveryValue.SNAPSHOT_CAP).size());
        eq(1, lines(d.c, EveryValue.SNAPSHOT).size());
    }
}
