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
 * The Sign and speed step (zeekr-hud-speed-limit-research R6, R6a; refuter-05 rows K1-K12, K3a, K4a, K8a, K10a, K10b, K12a, O1-O10):
 * the step's definition, the id list, A's reads and summaries, B's reads and changes, the one scheduler, the caps, every way the
 * step ends, the two after-questions, and the source and screen rules. Fake reader, fake clocks, fake scheduler.
 */
final class SignSpeedTests {
    private SignSpeedTests() {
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
        idList();
        beforeAnswer();
        aSteady();
        aTroubleAndRhythm();
        aJumpsAndGaps();
        aJumpTolerance();
        aWallClock();
        aJumpGapMonotonic();
        aNumbersNotText();
        bLateAnswer();
        bSensorsAndSupport();
        bThrowAndSlow();
        oneScheduler();
        caps();
        everyEnd();
        endMidRead();
        notEndedByDriving();
        afterQuestions();
        loadAndLengths();
        sources(probeDir);
        screen(probeDir);
    }

    /* ---- fakes */

    private static final class Clock implements GuidedSession.Clock {
        long now;

        @Override
        public long now() {
            return now;
        }
    }

    /** The wall clock: the monotonic one plus an offset that the tests may move (a time zone or an NTP step). */
    private static final class Wall implements GuidedSession.Clock {
        final Clock mono;
        long offset = 1_700_000_000_000L;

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

    private static final class Car implements SignSpeed.Source {
        final Clock clock;
        /** What the speed sensor says at a time: a number, or ERR, NaN, THROW or text. */
        Function<Long, String> speed = t -> "10";
        Function<Long, Long> speedCost = t -> 1L;
        long cost = 1;
        final Map<String, Function<Long, String>> values = new HashMap<>();
        final Map<String, Long> costs = new HashMap<>();
        final Set<String> throwing = new HashSet<>();
        Function<Long, String> supportAnswer = t -> "false";
        final Map<Integer, int[]> zones = new HashMap<>();
        boolean churn;
        int churnCount;
        final List<String> log = new ArrayList<>();
        final List<Long> logAt = new ArrayList<>();
        final List<String> supportLog = new ArrayList<>();
        java.util.function.Consumer<String> hook;

        Car(Clock clock) {
            this.clock = clock;
        }

        @Override
        public EcarxReader.Reading read(VehicleSignals.Signal s) {
            String key = s.endpoint();
            log.add(key);
            logAt.add(clock.now);
            if (hook != null) {
                hook.accept(key);
            }
            if (s.id == CarSensors.SPEED) {
                String v = speed.apply(clock.now);
                clock.now += speedCost.apply(clock.now);
                if ("THROW".equals(v)) {
                    throw new RuntimeException("speed boom");
                }
                if ("ERR".equals(v)) {
                    return new EcarxReader.Reading(null, "no value", 0);
                }
                return new EcarxReader.Reading(v, null, 0);
            }
            long t = clock.now;
            clock.now += costs.containsKey(key) ? costs.get(key) : cost;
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
            supportLog.add((sensor ? "s" : "f") + VehicleSignals.hex(id));
            log.add("support:" + VehicleSignals.hex(id));
            logAt.add(clock.now);
            long t = clock.now;
            clock.now += cost;
            return new EcarxReader.Reading(supportAnswer.apply(t), null, 0);
        }

        @Override
        public int[] zones(int id) {
            log.add("zones:" + VehicleSignals.hex(id));
            logAt.add(clock.now);
            clock.now += cost;
            int[] z = zones.get(id);
            return z == null ? new int[0] : z;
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
            out.add(new Object[] {"IX.NAMED_" + Integer.toHexString(id), id, sensor});
        }
        return out;
    }

    private static SignSpeed.Plan planOf(int n) {
        int[] ids = new int[n];
        for (int i = 0; i < n; i++) {
            ids[i] = 0x200B0000 + ((i % 255 + 1) << 8) + i / 255;   // distinct, all in the group
        }
        return SignSpeed.plan(listed(false, ids), new UnnamedScan.Named());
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

    /** A real session on the step with a SignSpeed wired to it the way the screen wires it. */
    private static final class Rig {
        final Clock mono = new Clock();
        final Wall wall = new Wall(mono);
        final Car car = new Car(mono);
        final Capture c = new Capture(0, "t");
        final GuidedSession g = new GuidedSession(c, wall, mono);
        final Sched sch = new Sched(mono);
        final SignSpeed sweep;

        Rig(SignSpeed.Plan plan, String before, long limit) {
            this(plan, before, limit, SignSpeed.MAX_RECORDS, SignSpeed.MAX_BYTES);
        }

        Rig(SignSpeed.Plan plan, String before, long limit, int maxRecords, long maxBytes) {
            final SignSpeed[] holder = new SignSpeed[1];
            g.startUnchecked(indexOf("signSpeed"), Collections.<GuidedSession.Watch>emptyList(), null, new Runnable() {
                @Override
                public void run() {
                    holder[0].close();
                }
            }, 3_600_000L, limit);
            sweep = new SignSpeed(c, wall, mono, "signSpeed", car, plan, before, limit, sch, new NavSweep.Host() {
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
                    g.stopStep("signSpeed", reason);
                }
            }, maxRecords, maxBytes);
            holder[0] = sweep;
            g.beforeEnd(new Runnable() {
                @Override
                public void run() {
                    sweep.writeEnd();
                }
            });
        }

        /** Begins the run and works the scheduler for {@code ms} of virtual time. */
        void run(long ms) {
            sweep.begin();
            while (mono.now < ms && sch.next()) {
                // one slot each
            }
        }

        String all() {
            return c.toJsonLines(Capture.Profile.FULL, 0).replace("\\\"", "\"");
        }

        String end() {
            List<String> e = lines(c, SignSpeed.END);
            eq(1, e.size());
            return e.get(0);
        }

        int speedReads() {
            int n = 0;
            for (String k : car.log) {
                if (SPEED_KEY.equals(k)) {
                    n++;
                }
            }
            return n;
        }

        List<Long> speedTimes() {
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

    /** K12, O10: the one new background id, the 30 minute default, the text, the lengths; the drive step is as it was. */
    static void stepDefinition() {
        GuidedSession.Step step = GuidedSession.STEPS.get(indexOf("signSpeed"));
        eq("Sign and speed (driving)", step.title);
        check(step.sign && step.driving && !step.drive && !step.sweep && !step.regen && !step.explore && !step.chargeWatch, "flags");
        check(GuidedSession.allowsBackgroundWatch(step) && GuidedSession.watchDefaultOn(step), "background, starts On");
        eq(1_800_000L, GuidedSession.defaultWatchMs(step));
        eq(1_800_000L, GuidedSession.limitFor(step, 12345));
        for (long ms : GuidedSession.WATCH_LENGTHS_MS) {
            eq(ms, GuidedSession.limitFor(step, ms));
            check(step.instructionFor(ms).contains("after " + (ms / 60_000) + " minutes"), "text names " + ms);
        }
        String t = step.instruction.toLowerCase();
        for (String must : new String[] {"safe and legal", "run all checks first", "parked in p", "answer the question", "choose the length",
                "start watching", "background watch on", "just drive", "speed-limit signs", "accelerate hard", "never tap this screen",
                "finished driving"}) {
            check(t.contains(must), "text says: " + must);
        }
        eq("Did the car show a speed-limit sign on its screen or HUD during the drive?", step.question);
        eq("Did you accelerate hard at least once where it was safe?", step.question2);
        eq(Arrays.asList("Yes", "No", "Skipped"), step.answers);
        eq("Is the car's own speed-limit sign display (traffic sign recognition) on?", GuidedSession.SIGN_BEFORE_QUESTION);
        eq(Arrays.asList("Yes", "No", "Don't know"), GuidedSession.SIGN_BEFORE_ANSWERS);
        // O10: the drive step, its question and its taps are as they were; no other step has a second question
        GuidedSession.Step drive = GuidedSession.STEPS.get(indexOf("drive"));
        eq("Did you see speed-limit signs on the route?", drive.question);
        eq(Arrays.asList("Saw speed signs", "No signs on the route", "Skipped"), drive.answers);
        for (GuidedSession.Step s : GuidedSession.STEPS) {
            check(s.sign == "signSpeed".equals(s.id), s.id);
            check((s.question2 != null) == s.sign, "only this step has a second question: " + s.id);
        }
        // The session polls nothing for it: it reads on its own thread
        eq(0, GuidedSession.watchesFor(new EcarxReader(), step, Arrays.asList(1)).size());
        // K12: nothing is added to what the screen's other steps do
        eq(Arrays.asList("everyValue", "rawCapture", "signSpeed"), new ArrayList<>(new TreeSet<>(idsAllowedBeyondEight())));
    }

    private static Set<String> idsAllowedBeyondEight() {
        Set<String> eight = new TreeSet<>(Arrays.asList("acLimit", "drive", "explore", "factory360", "navSweep", "regenSweep", "sentry", "turnSignal"));
        Set<String> out = new TreeSet<>();
        for (GuidedSession.Step s : GuidedSession.STEPS) {
            if (GuidedSession.allowsBackgroundWatch(s) && !eight.contains(s.id)) {
                out.add(s.id);
            }
        }
        return out;
    }

    /** O4: the named ids of the five groups, the unnamed slots by UnnamedScan's rule, 0xA000 only in items 0x30-0x3F, a count, a limit of 400. */
    static void idList() {
        UnnamedScan.Named named = new UnnamedScan.Named();
        int[] fn = {0x200B0100, 0x200B0300, 0xA0003200, 0xA0008005, 0x12340100};
        for (int id : fn) {
            named.all.add(id);
            named.functions.add(id);
        }
        named.all.add(0x200B0500);   // a private-looking name: named, but never read
        named.functions.add(0x200B0500);
        int sensor = 0x50010200;
        named.all.add(sensor);
        named.sensors.add(sensor);
        List<Object[]> listed = new ArrayList<>();
        listed.addAll(listed(false, 0x200B0100, 0x200B0300, 0xA0003200, 0xA0008005, 0x12340100));
        listed.addAll(listed(true, sensor));
        SignSpeed.Plan plan = SignSpeed.plan(listed, named);
        Set<Integer> ids = new HashSet<>();
        int unnamed = 0;
        for (SignSpeed.Target t : plan.targets) {
            ids.add(t.id);
            unnamed += t.unnamed() ? 1 : 0;
            check(SignSpeed.inScope(t.id), "in scope: " + VehicleSignals.hex(t.id));
        }
        check(ids.contains(0x200B0100) && ids.contains(0x200B0300) && ids.contains(0xA0003200) && ids.contains(sensor), "the named ids of the groups");
        check(!ids.contains(0xA0008005) && !ids.contains(0x12340100), "outside the items or the groups: left out");
        check(!ids.contains(0x200B0500) && !ids.contains(0x200B0501), "a private-looking id is not read, and not offered as unnamed");
        // 0x200B: top named item 0x05 (the private one counts) -> items 1..0x15 minus 1, 3 and 5; 0xA000: 0x30..0x3F minus 0x32;
        // 0x5001 (sensor): top 0x02 -> items 1..0x12 minus 2
        eq(2 + 18 + 1 + 15 + 1 + 17, plan.idCount());
        eq(18 + 15 + 17, unnamed);
        for (SignSpeed.Target t : plan.targets) {
            if (t.id >>> 16 == 0xA000) {
                int item = (t.id >>> 8) & 0xFF;
                check(item >= 0x30 && item <= 0x3F, "0xA000 stays in items 0x30-0x3F");
            }
        }
        // 400 is the most: 401 is refused, and the screen says so before it starts
        check(!planOf(400).refused() && planOf(401).refused(), "above 400 ids the step refuses");
        eq(401, planOf(401).idCount());
        // the same id named twice is one id
        SignSpeed.Plan twice = SignSpeed.plan(listed(false, 0x200B0100, 0x200B0100), new UnnamedScan.Named());
        eq(1, twice.idCount());
        // A signal that lies in no group is never in scope
        for (int id : new int[] {0x00100100, 0x200A0100, 0x2807FF00, 0xA0002F00, 0xA0004000, 0x50020100}) {
            check(!SignSpeed.inScope(id), VehicleSignals.hex(id));
        }
        for (int id : new int[] {0x200B0000, 0x2806FF00, 0x28080100, 0x50010100, 0xA0003000, 0xA0003F00}) {
            check(SignSpeed.inScope(id), VehicleSignals.hex(id));
        }
    }

    /** K2, O9: the before answer is a line at the start and in the header, whatever it is; it is never lost or replaced. */
    static void beforeAnswer() {
        for (String answer : GuidedSession.SIGN_BEFORE_ANSWERS) {
            Rig r = new Rig(planOf(2), answer, 1_800_000L);
            r.run(3_000);
            List<String> b = lines(r.c, SignSpeed.BEFORE);
            eq(1, b.size());
            check(b.get(0).contains("\"answer\":\"" + answer + "\"") && b.get(0).contains("traffic sign recognition"), b.get(0));
            List<String> h = lines(r.c, SignSpeed.HEADER);
            eq(1, h.size());
            check(h.get(0).contains("\"beforeAnswer\":\"" + answer + "\""), h.get(0));
            check(h.get(0).contains("\"idCount\":2") && h.get(0).contains("\"slotMs\":20") && h.get(0).contains("0x200B0100"), h.get(0));
            check(h.get(0).contains("\"maxJumpLines\":500") && h.get(0).contains("\"maxNotes\":2000") && h.get(0).contains("\"maxSummaries\":400"), h.get(0));
            check(h.get(0).contains("\"maxRecords\":60000") && h.get(0).contains("\"limitMs\":1800000"), h.get(0));
            // the line comes right after the start marker, before the header and any value
            String all = r.all();
            check(all.indexOf("\"stepId\":\"signSpeed\"") < all.indexOf(SignSpeed.BEFORE) && all.indexOf(SignSpeed.BEFORE) < all.indexOf(SignSpeed.HEADER), "order");
            r.g.stop("done");
        }
    }

    /** K4, K4a: the same value for 10 s is one summary, no change lines; the summary says changes, not a refresh rate. */
    static void aSteady() {
        Rig r = new Rig(planOf(3), "Yes", 1_800_000L);
        r.run(25_000);
        r.g.stop("done");
        List<String> sums = lines(r.c, SignSpeed.SUMMARY);
        eq(3, sums.size());   // 10 s, 20 s, and the part window at the end
        for (String s : sums) {
            eq(0L, num(s, "changes"));
            eq(0L, num(s, "jumps"));
            check(!s.contains("gapMedianMs") && !s.contains("refresh"), s);
            check(s.contains("\"lastKmh\":\"36.00\""), s);
        }
        check(num(sums.get(0), "reads") >= 495 && num(sums.get(0), "reads") <= 505, "about 50 reads a second: " + sums.get(0));
        eq(0, lines(r.c, SPEED_KEY).size());
        eq(0, lines(r.c, SignSpeed.JUMP).size());
        // A formats: the same number written two ways is not a change (K4a)
        Rig f = new Rig(planOf(1), "Yes", 1_800_000L);
        f.car.speed = t -> (t / 100) % 2 == 0 ? "16.67" : "16.670";
        f.run(5_000);
        f.g.stop("done");
        eq(0L, num(f.end(), "changes"));
        eq(0L, num(f.end(), "jumps"));
        // O3: A's summaries are outside the session's read count and cap
        eq(0, f.g.totalReads());
    }

    /** K3, O8: a read that fails, gives NaN, text, or takes over 20 ms is counted; the rhythm keeps its slots; missed slots are skipped. */
    static void aTroubleAndRhythm() {
        Rig r = new Rig(planOf(2), "No", 1_800_000L);
        r.car.speed = t -> t >= 1000 && t < 1100 ? "ERR" : t >= 2000 && t < 2100 ? "NaN" : t >= 3000 && t < 3100 ? "abc"
                : t >= 4000 && t < 4100 ? "THROW" : "10";
        r.car.speedCost = t -> t == 6000 ? 65L : 1L;
        r.run(9_000);
        r.g.stop("done");
        String end = r.end();
        eq(10L, num(end, "failures"));   // the error and the throw: 5 slots each
        eq(10L, num(end, "notNumbers"));   // NaN and text: 5 slots each
        eq(1L, num(end, "slowReads"));
        // the failures and the odd values are noted, once per kind (not once per read)
        int notes = lines(r.c, SignSpeed.NOTE).size();
        check(notes >= 4 && notes <= 5, "one note per kind per minute: " + notes);
        // the 65 ms read ends at 6065: the slots 6020, 6040 and 6060 are skipped (three counted), the next read is on the grid at 6080
        List<Long> times = r.speedTimes();
        check(times.contains(6000L) && times.contains(6080L) && times.contains(6100L), "6000, 6080, 6100: " + times);
        for (long gone : new long[] {6020, 6040, 6060}) {
            check(!times.contains(gone), "no read at " + gone + " (no backlog)");
        }
        for (int i = 1; i < times.size(); i++) {
            check((times.get(i) - times.get(0)) % 20 == 0, "every read is on the 20 ms grid: " + times.get(i));
        }
        eq(3L, num(r.end(), "skippedSlots"));
        // the late one is told with its cause: A's own read before it was slow
        eq(1L, num(end, "lateStartLock"));
        eq(0L, num(end, "lateStartB"));
        check(num(end, "aGapMaxMs") == 80 && num(end, "aGapsOver20Ms") == 1 && num(end, "aGapsOver40Ms") == 1 && num(end, "aGapsOver100Ms") == 0, end);
        boolean lateNote = false;
        for (String n : lines(r.c, SignSpeed.NOTE)) {
            lateNote |= n.contains("late:lock") && n.contains("cause lock");
        }
        check(lateNote, "a note names the cause");
    }

    /** K5: a jump of more than 1 km/h between two reads is counted and written with both times; K5 uses km/h (O5), not m/s. */
    static void aJumpsAndGaps() {
        Rig r = new Rig(planOf(1), "Yes", 1_800_000L);
        // m/s: 10 until 5 s, 10.5 (+1.8 km/h) until 8 s, then +0.2639 m/s (0.95 km/h, no jump), then +0.2917 (1.05 km/h, a jump)
        r.car.speed = t -> t < 5000 ? "10" : t < 8000 ? "10.5" : t < 9000 ? "10.7639" : "11.0556";
        r.run(12_000);
        r.g.stop("done");
        eq(2L, num(r.end(), "jumps"));
        eq(3L, num(r.end(), "changes"));
        List<String> j = lines(r.c, SignSpeed.JUMP);
        eq(2, j.size());
        check(j.get(0).contains("\"fromKmh\":\"36.00\"") && j.get(0).contains("\"toKmh\":\"37.80\""), j.get(0));
        long fromAt = num(j.get(0), "fromAt");
        long toAt = num(j.get(0), "toAt");
        check(toAt - fromAt == 20 && num(j.get(0), "gapMs") == 20, "both times, and the gap: " + j.get(0));
        check(j.get(1).contains("\"fromKmh\":\"38.75\"") && j.get(1).contains("\"toKmh\":\"39.80\""), j.get(1));
        // the gaps between changes: smallest, median, largest, from a change every 100 ms
        Rig g = new Rig(planOf(1), "Yes", 1_800_000L);
        g.car.speed = t -> String.valueOf(10 + (t / 100) * 0.01);
        g.run(10_500);
        String sum = lines(g.c, SignSpeed.SUMMARY).get(0);
        check(sum.contains("\"gapMinMs\":100") && sum.contains("\"gapMedianMs\":100") && sum.contains("\"gapMaxMs\":100"), sum);
        // a change every other read: the gap is 20 ms
        Rig h = new Rig(planOf(1), "Yes", 1_800_000L);
        h.car.speed = t -> String.valueOf(10 + (t / 20) * 0.001);
        h.run(10_500);
        check(lines(h.c, SignSpeed.SUMMARY).get(0).contains("\"gapMedianMs\":20"), lines(h.c, SignSpeed.SUMMARY).get(0));
        // more jumps than the budget: counted, not all written
        Rig k = new Rig(planOf(1), "Yes", 1_800_000L);
        k.car.speed = t -> String.valueOf((t / 20) % 2 == 0 ? 10 : 11);
        k.run(30_000);
        k.g.stop("done");
        eq(SignSpeed.MAX_JUMP_LINES, lines(k.c, SignSpeed.JUMP).size());
        check(num(k.end(), "jumps") > SignSpeed.MAX_JUMP_LINES && num(k.end(), "jumpsDropped") > 0, k.end());
    }

    /** R7a 3 (E10): a jump is a change of more than 1 km/h + 0.01 km/h: the car's own 0.27778 m/s step (1.000008 km/h) is no jump. */
    static void aJumpTolerance() {
        Rig r = new Rig(planOf(1), "Yes", 1_800_000L);
        // m/s: steps of 1.0 km/h (0.277778), 1.000008 km/h (0.27778) and 1.02 km/h (0.283333)
        r.car.speed = t -> t < 1000 ? "10" : t < 2000 ? "10.277778" : t < 3000 ? "10.555558" : "10.838891";
        r.run(5_000);
        r.g.stop("done");
        eq(3L, num(r.end(), "changes"));
        eq(1L, num(r.end(), "jumps"));
        List<String> j = lines(r.c, SignSpeed.JUMP);
        eq(1, j.size());
        check(j.get(0).contains("\"toKmh\":\"39.02\""), j.get(0));
        eq(1.0, SignSpeed.JUMP_KMH);
        eq(0.01, SignSpeed.JUMP_TOLERANCE_KMH);
    }

    /** K3a: gaps come from the monotonic clock; the lines' stamps come from the wall clock; a wall jump breaks neither. */
    static void aWallClock() {
        Rig r = new Rig(planOf(1), "Yes", 1_800_000L);
        r.car.speed = t -> String.valueOf(10 + (t / 100) * 0.01);
        r.car.hook = new java.util.function.Consumer<String>() {
            boolean jumped;

            @Override
            public void accept(String key) {
                if (!jumped && r.mono.now >= 3_000) {
                    jumped = true;
                    r.wall.offset -= 3_600_000L;   // the wall clock steps back an hour
                }
            }
        };
        r.run(10_500);
        String sum = lines(r.c, SignSpeed.SUMMARY).get(0);
        check(num(sum, "gapMinMs") == 100 && num(sum, "gapMaxMs") == 100, "gaps from the monotonic clock: " + sum);
        check(num(sum, "aGapMaxMs") == 20 && num(sum, "aGapsOver20Ms") == 0, sum);
        r.g.stop("done");
    }

    /** R6b: a jump line's gap is monotonic: a wall clock step between the two reads does not make it negative. */
    static void aJumpGapMonotonic() {
        Rig r = new Rig(planOf(1), "Yes", 1_800_000L);
        r.car.speed = t -> t < 5000 ? "10" : "11";
        r.car.hook = new java.util.function.Consumer<String>() {
            boolean jumped;

            @Override
            public void accept(String key) {
                if (!jumped && r.mono.now >= 5_000) {
                    jumped = true;
                    r.wall.offset -= 3_600_000L;
                }
            }
        };
        r.run(6_000);
        r.g.stop("done");
        List<String> j = lines(r.c, SignSpeed.JUMP);
        eq(1, j.size());
        check(num(j.get(0), "gapMs") == 20, "the gap is monotonic: " + j.get(0));
        check(num(j.get(0), "toAt") < num(j.get(0), "fromAt"), "the wall times show the step: " + j.get(0));
    }

    /** O5, K4a: the speed is a number in m/s: text that is not a number is never a speed. */
    static void aNumbersNotText() {
        Rig r = new Rig(planOf(1), "Yes", 1_800_000L);
        r.car.speed = t -> t < 1000 ? "10" : "ten";
        r.run(2_000);
        r.g.stop("done");
        eq(0L, num(r.end(), "changes"));
        check(num(r.end(), "notNumbers") > 0, r.end());
    }

    /** K6, O7: an id unsupported at the start that answers later has its first answer logged as a change, and its zones asked again. */
    static void bLateAnswer() {
        int id = 0x200B0100;
        Rig r = new Rig(SignSpeed.plan(listed(false, id), new UnnamedScan.Named()), "Yes", 1_800_000L);
        r.car.values.put("ecarx:function:" + VehicleSignals.hex(id), t -> t < 12_000 ? null : "42");
        r.car.supportAnswer = t -> t < 15_000 ? "false" : "true";
        r.car.zones.put(id, new int[] {1, 2});
        r.run(32_000);
        r.g.stop("done");
        List<String> f = lines(r.c, "ecarx:function:" + VehicleSignals.hex(id));
        eq(2, f.size());
        check(f.get(0).contains("\"before\":null") && f.get(0).contains("\"after\":\"!not supported\""), "the first value is the snapshot: " + f.get(0));
        check(f.get(1).contains("\"before\":\"!not supported\"") && f.get(1).contains("\"after\":\"42\""), "the later answer is a change: " + f.get(1));
        List<String> sup = lines(r.c, "ecarx:functionSupported:" + VehicleSignals.hex(id));
        eq(2, sup.size());
        check(sup.get(1).contains("\"before\":\"false\"") && sup.get(1).contains("\"after\":\"true\""), sup.get(1));
        // the zones are asked when support appears (mid-drive), and then read
        check(r.car.log.contains("zones:" + VehicleSignals.hex(id)), "zones asked");
        check(lines(r.c, "ecarx:zones:" + VehicleSignals.hex(id)).size() == 1, "the zone list is written");
        check(lines(r.c, "ecarx:function:" + VehicleSignals.hex(id) + "@0x00000001").size() == 1
                && lines(r.c, "ecarx:function:" + VehicleSignals.hex(id) + "@0x00000002").size() == 1, "a zone read starts mid-drive");
        long zonesAt = r.car.logAt.get(r.car.log.indexOf("zones:" + VehicleSignals.hex(id)));
        check(zonesAt > 15_000, "not at the start: " + zonesAt);
    }

    /** O6: sensor ids get the sensor support question, functions the function one; each id once per 10 s, not once per second. */
    static void bSensorsAndSupport() {
        int fnId = 0x200B0100;
        int snId = 0x50010100;
        List<Object[]> rows = new ArrayList<>(listed(false, fnId));
        rows.addAll(listed(true, snId));
        Rig r = new Rig(SignSpeed.plan(rows, new UnnamedScan.Named()), "Yes", 1_800_000L);
        r.run(35_000);
        r.g.stop("done");
        int fnAsks = 0;
        int snAsks = 0;
        for (String s : r.car.supportLog) {
            check(s.equals("f" + VehicleSignals.hex(fnId)) || s.equals("s" + VehicleSignals.hex(snId)), "the right question per kind: " + s);
            fnAsks += s.startsWith("f") ? 1 : 0;
            snAsks += s.startsWith("s") ? 1 : 0;
        }
        check(fnAsks >= 3 && fnAsks <= 4 && snAsks >= 3 && snAsks <= 4, "once per 10 s: " + fnAsks + " and " + snAsks);
        // the sensors are read by event and by value, the functions by function and customize value
        check(r.car.log.contains("ecarx:sensorEvent:0x50010100") && r.car.log.contains("ecarx:sensorValue:0x50010100"), "sensor reads");
        check(r.car.log.contains("ecarx:function:0x200B0100") && r.car.log.contains("ecarx:customize:0x200B0100@0x80000000"), "function reads");
        check(!r.car.log.contains("ecarx:function:0x50010100") && !r.car.log.contains("ecarx:sensorValue:0x200B0100"), "no mixing of kinds");
        // the two answers are written as values, not as a read of the 'speed' step
        eq(1, lines(r.c, "ecarx:sensorSupported:0x50010100").size());
    }

    /** K7: a read that throws or is slow is noted once per id per minute; the other ids and A go on. */
    static void bThrowAndSlow() {
        int bad = 0x200B0100;
        int slow = 0x200B0200;
        int fine = 0x200B0300;
        Rig r = new Rig(SignSpeed.plan(listed(false, bad, slow, fine), new UnnamedScan.Named()), "Yes", 1_800_000L);
        r.car.throwing.add("ecarx:function:" + VehicleSignals.hex(bad));
        r.car.costs.put("ecarx:function:" + VehicleSignals.hex(slow), 45L);
        r.run(125_000);
        r.g.stop("done");
        int threw = 0;
        int slows = 0;
        for (String n : lines(r.c, SignSpeed.NOTE)) {
            threw += n.contains("threw:ecarx:function:" + VehicleSignals.hex(bad)) && n.contains("\"kind\"") ? 1 : 0;
            slows += n.contains("slow:ecarx:function:" + VehicleSignals.hex(slow)) && n.contains("\"kind\"") ? 1 : 0;
        }
        eq(3, threw);   // at the start, after 60 s, after 120 s
        eq(3, slows);
        check(num(r.end(), "bThrew") > 100 && num(r.end(), "bSlowReads") > 100, r.end());
        // the throw is a value too: its text is written once, then no change
        eq(1, lines(r.c, "ecarx:function:" + VehicleSignals.hex(bad)).size());
        check(lines(r.c, "ecarx:function:" + VehicleSignals.hex(fine)).size() == 1 && r.speedReads() > 3_000, "the others go on");
        // a B read that runs over its slot delays A: told with the cause B
        check(num(r.end(), "lateStartB") > 100 && num(r.end(), "lateStartLock") == 0, r.end());
        // A's own rhythm is still on the grid
        List<Long> times = r.speedTimes();
        for (long t : times) {
            check((t - times.get(0)) % 20 == 0, "on the grid: " + t);
        }
    }

    /** O2: in each slot A reads first and at most one B read follows; B's round takes as long as it needs and says so. */
    static void oneScheduler() {
        Rig r = new Rig(planOf(150), "Yes", 1_800_000L);
        r.car.cost = 2;
        r.run(20_000);
        r.g.stop("done");
        int sinceSpeed = 0;
        boolean first = true;
        for (String k : r.car.log) {
            if (SPEED_KEY.equals(k)) {
                sinceSpeed = 0;
                first = false;
            } else {
                check(!first, "A reads first");
                sinceSpeed++;
                check(sinceSpeed <= 1, "at most one B read per slot");
            }
        }
        // the first round (the snapshot) says how long it really took: 300 values and 15 support questions a second
        List<String> snap = lines(r.c, SignSpeed.SNAPSHOT);
        eq(1, snap.size());
        long ms = num(snap.get(0), "roundMs");
        check(ms > 5_000 && ms < 15_000 && num(snap.get(0), "values") == 300 && num(snap.get(0), "ids") == 150, "the real round length: " + snap.get(0));
        check(r.sweep.rounds() >= 1 && r.sweep.lastRoundMs() > 5_000, "rounds counted");
        // every value was written once as the snapshot
        eq(1, lines(r.c, "ecarx:function:0x200B0100").size());
        eq(1, lines(r.c, "ecarx:customize:0x200B0100@0x80000000").size());
        check(num(r.end(), "bRounds") >= 1 && r.end().contains("\"bLastRoundMs\""), r.end());
        // no A gap over a slot: B never runs over (2 ms reads)
        eq(0L, num(r.end(), "aGapsOver20Ms"));
        // the support questions are spread: no more than 15 a second on average
        int asks = 0;
        for (String k : r.car.log) {
            asks += k.startsWith("support:") ? 1 : 0;
        }
        check(asks >= 280 && asks <= 320, "150 ids, twice in 20 s: " + asks);
    }

    /** K8, K8a, O3: past the caps B changes stop, one line says so, A's summaries go on, the session's read cap is not B's. */
    static void caps() {
        Rig r = new Rig(planOf(3), "Yes", 1_800_000L, 5, SignSpeed.MAX_BYTES);
        r.car.churn = true;
        r.run(45_000);
        r.g.stop("done");
        eq(5, r.sweep.records());
        check(r.sweep.dropped() > 100, "dropped are counted: " + r.sweep.dropped());
        eq(1, lines(r.c, SignSpeed.CAP).size());   // once, not once per round
        check(lines(r.c, SignSpeed.CAP).get(0).contains("speed summaries go on"), lines(r.c, SignSpeed.CAP).get(0));
        check(lines(r.c, SignSpeed.SUMMARY).size() >= 4, "A's summaries go on: " + lines(r.c, SignSpeed.SUMMARY).size());
        check(r.end().contains("\"capped\":true"), r.end());
        // bytes: the same
        Rig b = new Rig(planOf(3), "Yes", 1_800_000L, SignSpeed.MAX_RECORDS, 1_000);
        b.car.churn = true;
        b.run(15_000);
        b.g.stop("done");
        check(b.sweep.records() >= 3 && b.sweep.records() <= 6, "1000 bytes at about 190 a record: " + b.sweep.records());
        eq(1, lines(b.c, SignSpeed.CAP).size());
        // O3: the session's own 4000-line cap is not B's: 6000 records are written, the session counts none
        Rig big = new Rig(planOf(3), "Yes", 1_800_000L);
        big.car.churn = true;
        big.run(150_000);
        big.g.stop("done");
        check(big.sweep.records() > GuidedSession.MAX_READS, "past the session's cap: " + big.sweep.records());
        eq(0, big.g.totalReads());
        eq(0, lines(big.c, SignSpeed.CAP).size());
        // the real caps
        eq(60_000, SignSpeed.MAX_RECORDS);
        eq(8L * 1024 * 1024, SignSpeed.MAX_BYTES);
    }

    /** K9, K1: off switch, time limit, Finished, app hidden, Cancel: everything stops in one tick, the end is written once. */
    static void everyEnd() {
        String[] reasons = {GuidedSession.WATCH_OFF, GuidedSession.FINISHED, "app left", "cancelled", "timeout"};
        for (String reason : reasons) {
            Rig r = new Rig(planOf(5), "Yes", 600_000L);
            r.sweep.begin();
            while (r.mono.now < 3_000 && r.sch.next()) {
                // run
            }
            int before = r.car.log.size();
            if ("timeout".equals(reason)) {
                r.mono.now = 600_001;
                r.sch.next();   // the next slot sees the limit, ends the step and closes
            } else if ("cancelled".equals(reason) || "app left".equals(reason)) {
                r.g.stop(reason);
            } else {
                r.g.stopStep("signSpeed", reason);
            }
            check(r.sch.stopped && r.sch.queue.isEmpty(), reason + ": the scheduler is stopped in the same tick");
            check(!r.g.running(), reason + ": the step is over");
            int after = r.car.log.size();
            check(after - before <= 1, reason + ": nothing is read after the end (" + (after - before) + ")");
            r.sch.next();
            eq(after, r.car.log.size());
            eq(1, lines(r.c, SignSpeed.END).size());
            String all = r.all();
            check(all.lastIndexOf("probe:sign") < all.indexOf("\"answer\":\"" + reason + "\""), reason + ": the summaries come before the end marker");
            // the after-questions show for the stops that keep the question, as D24e
            boolean open = GuidedSession.FINISHED.equals(reason) || GuidedSession.WATCH_OFF.equals(reason) || "timeout".equals(reason);
            eq(open, r.g.lateOpen(indexOf("signSpeed")));
            eq(open ? GuidedSession.STEPS.get(indexOf("signSpeed")).question : null, r.g.openQuestion());
            r.sweep.writeEnd();   // asked again: still once
            eq(1, lines(r.c, SignSpeed.END).size());
        }
        // The session ending the step without anyone closing the sweep: the next slot sees it and stops
        Rig r = new Rig(planOf(5), "Yes", 600_000L);
        r.sweep.begin();
        while (r.mono.now < 1_000 && r.sch.next()) {
            // run
        }
        r.g.stopStep("signSpeed", "x");
        int n = r.car.log.size();
        r.sch.next();
        eq(n, r.car.log.size());
        check(r.sch.stopped, "closed by its own tick");
        // K1: each length starts the step: the header carries it, the countdown and watch are the screen's (pinned below)
        for (long ms : GuidedSession.WATCH_LENGTHS_MS) {
            Rig k = new Rig(planOf(1), "No", ms);
            k.sweep.begin();
            check(lines(k.c, SignSpeed.HEADER).get(0).contains("\"limitMs\":" + ms), "limit " + ms);
            k.sch.next();
            k.g.stop("done");
        }
    }

    /** K10, K10a: the step ends while A or B is mid-read: no read after it, nothing written after the end marker, the capture closes once. */
    static void endMidRead() {
        for (final boolean inA : new boolean[] {true, false}) {
            Rig r = new Rig(planOf(5), "Yes", 600_000L);
            r.car.hook = new java.util.function.Consumer<String>() {
                boolean done;

                @Override
                public void accept(String key) {
                    boolean isA = SPEED_KEY.equals(key);
                    if (!done && r.mono.now > 2_000 && isA == inA) {
                        done = true;
                        r.g.stopStep("signSpeed", GuidedSession.FINISHED);   // another thread ends the step while this read is in flight
                    }
                }
            };
            r.run(5_000);
            check(!r.g.running(), "ended");
            int n = r.car.log.size();
            while (r.sch.next()) {
                // nothing may be queued
            }
            eq(n, r.car.log.size());
            check(SPEED_KEY.equals(r.car.log.get(n - 1)) == inA, "the read that was in flight is the last one");
            eq(1, lines(r.c, SignSpeed.END).size());
            String all = r.all();
            check(all.lastIndexOf("probe:sign") < all.indexOf("\"answer\":\"finished\""), "nothing after the end marker");
            check(r.sch.stopped, "closed");
        }
    }

    /** K10b: driving is not leaving P: the step does not end when the speed is not zero (NavSweep's host ends on leaving P). */
    static void notEndedByDriving() {
        Rig r = new Rig(planOf(2), "Yes", 600_000L);
        r.car.speed = t -> t < 500 ? "0" : "15";
        r.run(5_000);
        check(r.g.running() && !r.sch.stopped, "still running at 54 km/h");
        r.g.stop("done");
        // the source has no gear read at all
        eq(0, lines(r.c, "probe:signError").size());
    }

    /** R6, O9: two after-questions, one after the other, each its own marker; the first answer does not close the second. */
    static void afterQuestions() {
        int index = indexOf("signSpeed");
        GuidedSession.Step step = GuidedSession.STEPS.get(index);
        for (String reason : new String[] {GuidedSession.FINISHED, GuidedSession.WATCH_OFF, "timeout"}) {
            Capture c = new Capture(0, "t");
            long[] now = {0};
            GuidedSession g = new GuidedSession(c, () -> now[0], () -> now[0]);
            g.startUnchecked(index, Collections.<GuidedSession.Watch>emptyList(), null, null, 3_600_000L, 600_000L);
            eq(GuidedSession.Answered.REFUSED, g.answer("Yes"));   // hidden while it runs
            if ("timeout".equals(reason)) {
                now[0] = 600_001;
                g.enforceDeadline();
            } else {
                g.stopStep("signSpeed", reason);
            }
            eq(step.question, g.openQuestion());
            GuidedSession.Answered first = g.answer("Yes");
            eq("timeout".equals(reason) ? GuidedSession.Answered.LATE : GuidedSession.Answered.RECORDED, first);
            check(g.lateOpen(index), "the second question is open");
            eq(step.question2, g.openQuestion());
            check(c.toJsonLines(Capture.Profile.FULL, 0).contains("\"question\":\"" + step.question + "\",\"answer\":\"Yes\""), "the first has its own marker");
            eq(first, g.answer("No"));
            check(!g.lateOpen(index) && g.openQuestion() == null, "closed after the second");
            String out = c.toJsonLines(Capture.Profile.FULL, 0);
            check(out.contains("\"question\":\"" + step.question2 + "\",\"answer\":\"No\""), "the second has its own marker: " + out);
            eq(GuidedSession.Answered.REFUSED, g.answer("Yes"));
            // a started-and-cancelled step has no question open
            g.startUnchecked(index, Collections.<GuidedSession.Watch>emptyList(), null, null, 3_600_000L, 600_000L);
            g.stop("cancelled");
            check(g.openQuestion() == null && !g.lateOpen(index), "cancel: no question");
        }
        // an answer that is not one of the three is refused and the question stays
        Capture c = new Capture(0, "t");
        GuidedSession g = new GuidedSession(c, () -> 0L, () -> 0L);
        g.startUnchecked(index, Collections.<GuidedSession.Watch>emptyList(), null, null, 3_600_000L, 600_000L);
        g.stopStep("signSpeed", GuidedSession.FINISHED);
        eq(GuidedSession.Answered.REFUSED, g.answer("Don't know"));
        eq(step.question, g.openQuestion());
        // the other steps keep one question
        int ac = indexOf("regenSweep");
        g.startUnchecked(ac, Collections.<GuidedSession.Watch>emptyList(), null, null, 3_600_000L, 600_000L);
        g.stopStep("regenSweep", GuidedSession.FINISHED);
        eq(GuidedSession.Answered.RECORDED, g.answer("Yes"));
        check(!g.lateOpen(ac) && g.openQuestion() == null, "one question only");
    }

    /** K11: the load of A and B together is measured in the capture: reads per window, B reads, the gaps; the lengths all run to their limit. */
    static void loadAndLengths() {
        Rig r = new Rig(planOf(150), "Yes", 300_000L);
        r.car.cost = 2;
        r.run(31_000);
        String sum = lines(r.c, SignSpeed.SUMMARY).get(0);
        long reads = num(sum, "reads");
        long bReads = num(sum, "bReads");
        check(reads > 495 && reads < 505, "A reads in the window: " + sum);
        check(bReads > 450 && bReads <= reads, "B reads in the window (one per slot at most): " + sum);
        check(sum.contains("\"windowMs\":") && sum.contains("\"aGapMaxMs\":") && sum.contains("\"aGapsOver20Ms\":") && sum.contains("\"bLastRoundMs\":"), sum);
        r.g.stop("done");
        // each length ends the step at its limit by itself
        for (long ms : GuidedSession.WATCH_LENGTHS_MS) {
            Rig k = new Rig(planOf(3), "Yes", ms);
            k.sweep.begin();
            while (k.sch.next() && k.g.running()) {
                // to the limit
            }
            check(!k.g.running() && "timeout".equals(k.g.lastEnd()), "ends at " + ms);
            check(k.mono.now >= ms && k.mono.now < ms + 1_000, "at the limit: " + k.mono.now);
            eq(1, lines(k.c, SignSpeed.END).size());
            check(k.sch.stopped, "stopped");
        }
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

    /** K12a: the new file reads only through its Source, names no listener, no setter, no write, nothing else. */
    static List<String> sourceIssues(String code) {
        List<String> out = new ArrayList<>();
        for (String banned : new String[] {"Activity", "Handler", "Looper", "android.", "Toast", "Dialog", "MediaPlayer", "ToneGenerator", "Vibrator",
                "Notification", "WindowManager", "java.net", "Socket", "URL", "invoke(", "getMethod", "getDeclaredMethod", "Class.forName", "setFunctionValue",
                "setCustomize", "setSensor", "WakeLock", "reader.", "EcarxReader.function", "CarSensors.read", "registerCallback", "Listener",
                "addListener", "Callback", "subscribe", "getGear", "inPark", "Gear"}) {
            if (code.contains(banned)) {
                out.add("names " + banned);
            }
        }
        if (Pattern.compile("\\.set[A-Z]\\w*\\(").matcher(code.replace("scheduler.", "")).find()) {
            out.add("calls a setter");
        }
        // the only calls on the car: through the Source's three methods
        Matcher m = Pattern.compile("\\bsrc\\.(\\w+)\\(").matcher(code);
        while (m.find()) {
            if (!Arrays.asList("read", "supported", "zones").contains(m.group(1))) {
                out.add("src." + m.group(1));
            }
        }
        return out;
    }

    static void sources(Path probeDir) throws IOException {
        Path dir = probeDir.resolve("src/com/zkerhub/link/readings");
        String sign = code(dir.resolve("SignSpeed.java"));
        eq(Collections.<String>emptyList(), sourceIssues(sign));
        for (String plant : new String[] {"x.setFunctionValue(1, 2);", "car.setCustomizeFunctionValue(1, 2, 3);", "m.invoke(a);", "Toast.makeText(a, b, c);",
                "new AlertDialog.Builder(a);", "reader.function(1);", "url = new URL(a);", "r.setValue(1);", "car.registerCallback(l);",
                "src.listen(1);", "EcarxReader.Reading g = src.gear();"}) {
            check(!sourceIssues(sign + " " + plant).isEmpty(), "planted in SignSpeed: " + plant);
        }
        // O5: m/s converted before the jump check; the threshold is in km/h
        check(flat(sign).contains("Math.abs(v-lastV)*KMH_PER_MPS>JUMP_KMH+JUMP_TOLERANCE_KMH") && SignSpeed.KMH_PER_MPS == 3.6 && SignSpeed.JUMP_KMH == 1.0, "km/h jump rule");
        check(!flat(sign).contains("wall.now()-lastChange") && flat(sign).contains("longgap=end-lastChangeMono;"), "gaps from the monotonic clock");
        check(flat(sign).contains("privatevolatilelongbaseMono;") && flat(sign).contains("privatevolatilelongwindowStart;"), "writeEnd's fields are volatile");
        // the speed is read with the existing sensor getter, by value
        check(flat(sign).contains("newVehicleSignals.Signal(\"speed\",VehicleSignals.Kind.SENSOR_VALUE,CarSensors.SPEED,0,\"speed\")"), "speed by value");
        // no new permission: the manifest still asks for the seven
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        eq(9, countOf(manifest, "<uses-permission"));
        // the step's id joins the allow list and nothing else does (the whole list is checked in ProbeTests too)
        String guided = code(dir.resolve("GuidedSession.java"));
        Set<String> ids = ProbeTests.backgroundWatchIds(guided);
        eq(new TreeSet<>(Arrays.asList("acLimit", "drive", "everyValue", "explore", "factory360", "navSweep", "rawCapture", "regenSweep", "sentry", "signSpeed", "turnSignal")), ids);
        check(!ids.equals(ProbeTests.backgroundWatchIds(guided.replace("\"signSpeed\".equals(step.id)", "\"signSpeed\".equals(step.id) || \"gear\".equals(step.id)"))),
                "a tenth id is seen");
    }

    private static int countOf(String s, String what) {
        int n = 0;
        for (int at = s.indexOf(what); at >= 0; at = s.indexOf(what, at + 1)) {
            n++;
        }
        return n;
    }

    /** K2, K9, O1: the screen's wiring, pinned in the source the way the other screens are. */
    static List<String> screenIssues(String mainCode) {
        String m = flat(mainCode);
        List<String> out = new ArrayList<>();
        String[] pins = {
            // K2: Start waits for the before answer (disabled, and refused), and it is the session's record
            "if(step.sign&&session.signBefore==null){live.setText(",
            "enable(startButton,session.signBefore!=null);",
            "session.signBefore=answer;",
            "finalSignSpeed.PlansignPlan=step.sign?SignSpeed.plan(Probes.listedReadings,Probes.named):null;",
            "if(signPlan!=null&&signPlan.refused()){live.setText(",
            "finalSignSpeedsignRun=step.sign?startSign(step,chosenMs[0],signPlan,session.signBefore):null;",
            "if(step.sign){addSignBefore(left,startButton,resumed||late);}",
            // the catalogue first: the ids come from it
            "finalbooleansignNeedsChecks=step.sign&&Probes.named.isEmpty();",
            "if(sweepNeedsChecks||signNeedsChecks){live.setText(",
            // O1: Start forces the watch On, the off switch ends it, hiding with the watch on keeps it (HidePolicy, tested elsewhere)
            "if(step.sign){session.watchSwitchOn=true;",
            "if(running!=null&&running.sign){",
            "guided.stopStep(running.id,GuidedSession.WATCH_OFF);showWatch(\"Backgroundwatchoff.\");if(guided.lateOpen(session.stepIndex)){"
                    + "if(liveView!=null){liveView.setText(\"Watchingstopped.Answerwhenyou'reparked.\");}showQuestion();}else{endStep(session.stepIndex);}",
            // K9, K10: the finish chain closes it, the summary comes before the end marker, the first slot after the step has started
            "if(signRun!=null){signRun.close();session.signBefore=null;}",
            "guided.beforeEnd(newRunnable(){@Overridepublicvoidrun(){signRun.writeEnd();",
            "signRun.begin();",
            // it reads nothing else: no cameras, no session watches
            "step.drive||step.regen||step.sign?null:watchCameras(watches)",
            // the two after-questions show in the same place, one after the other
            "if(guided.openQuestion()!=null){((TextView)question).setText(guided.openQuestion());return;}",
            "finalViewquestion=text(guided.openQuestion()!=null?guided.openQuestion():step.question,",
            "((TextView)finishView).setText(\"Finisheddriving\");",
            // the reader is reached only through the one Source, and with the right question per kind (O6)
            "newSignSpeed.Source(){@OverridepublicEcarxReader.Readingread(VehicleSignals.Signals){returns.read(car);}",
            "returnsensor?car.sensorSupported(id):car.functionSupported(id);",
            "returncar.functionZones(id);"};
        for (String pin : pins) {
            if (!m.contains(pin)) {
                out.add("missing: " + pin);
            }
        }
        int from = m.indexOf("privateSignSpeedstartSign(");
        int to = m.indexOf("privateRegenSweepstartRegen(");
        if (from < 0 || to < from) {
            out.add("startSign not found");
        } else if (m.substring(from, to).contains("Toast") || m.substring(from, to).contains("Dialog")) {
            out.add("startSign asks for attention");
        }
        return out;
    }

    static void screen(Path probeDir) throws IOException {
        String main = code(probeDir.resolve("src/com/zkerhub/link/readings/MainActivity.java"));
        eq(Collections.<String>emptyList(), screenIssues(main));
        String[][] plants = {
            {"if (step.sign && session.signBefore == null) {", "if (false) {"},
            {"enable(startButton, session.signBefore != null);", "enable(startButton, true);"},
            {"session.signBefore = answer;", "session.signBefore = null;"},
            {"if (signPlan != null && signPlan.refused()) {", "if (false) {"},
            {"final boolean signNeedsChecks = step.sign && Probes.named.isEmpty();", "final boolean signNeedsChecks = false;"},
            {"if (step.sign) {\n                    session.watchSwitchOn = true;", "if (false) {\n                    session.watchSwitchOn = true;"},
            {"if (running != null && running.sign) {", "if (false) {"},
            {"if (signRun != null) {\n                            signRun.close();", "if (false) {\n                            signRun.close();"},
            {"signRun.writeEnd();", "signRun.close();"},
            {"signRun.begin();", ""},
            {"step.drive || step.regen || step.sign ? null : watchCameras(watches)", "step.drive || step.regen ? null : watchCameras(watches)"},
            {"if (guided.openQuestion() != null) {", "if (false) {"},
            {"return sensor ? car.sensorSupported(id) : car.functionSupported(id);", "return car.functionSupported(id);"}};
        for (String[] p : plants) {
            check(main.contains(p[0]), "plant target present: " + p[0]);
            check(!screenIssues(main.replace(p[0], p[1])).isEmpty(), "planted in MainActivity: " + p[0]);
        }
        // O1: hiding the screen with the watch on keeps the step, with the switch off it ends (the one policy all background steps share)
        eq(HidePolicy.Action.KEEP, HidePolicy.onHide(true, HidePolicy.Phase.ON, false));
        eq(HidePolicy.Action.KEEP, HidePolicy.onHide(true, HidePolicy.Phase.ASKED, false));
        eq(HidePolicy.Action.STOP_STEP, HidePolicy.onHide(false, HidePolicy.Phase.ON, false));
        // the session's record of the answer is a field of its own
        String session = code(probeDir.resolve("src/com/zkerhub/link/readings/ReadingsSession.java"));
        check(flat(session).contains("volatileStringsignBefore;"), "session record");
    }
}
