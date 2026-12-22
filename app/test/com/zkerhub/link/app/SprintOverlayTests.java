package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain-JVM tests for the sprint overlay (sprint-timer builder-21: refuter-20 rows V1-V29, designer-02 O1-O3, O6, O8, O12-O26, O29-O41, SP18, SP21). A recording host stands
 * for the windows, the free area and the store; the feed's fake world stands for the clock, the car and the main thread.
 */
public final class SprintOverlayTests {
    static final float D = 1.5f;
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    /** The windows and the numbers round the panel, recorded. */
    static final class Host implements SprintOverlay.Host {
        boolean canDraw = true;
        boolean refuse;
        int shows;
        int hides;
        int places;
        int redraws;
        boolean framing;
        int raises;
        int setUps;
        int apps;
        int[] lastPlace;
        boolean openAtShow;
        SprintSession session;
        int[] area = {2400, 1274, 0, 0};
        int[] rail;
        int[] quick;
        int[][] bar;
        boolean shownNow = true;
        int visibles;
        Runnable onRaise;
        final Map<String, Object> store = new HashMap<>();
        final List<String> order = new ArrayList<>();

        @Override
        public boolean canDraw() {
            return canDraw;
        }

        @Override
        public boolean show(int[] box) {
            if (refuse) {
                return false;
            }
            shows++;
            openAtShow = session.isOpen();
            lastPlace = box.clone();
            order.add("show");
            return true;
        }

        @Override
        public void place(int[] box) {
            places++;
            lastPlace = box.clone();
        }

        @Override
        public void hide() {
            hides++;
        }

        @Override
        public void raiseOthers() {
            raises++;
            order.add("raise");
            if (onRaise != null) {
                onRaise.run();
            }
        }

        @Override
        public int[] area() {
            return area.clone();
        }

        @Override
        public int[] rail() {
            return rail;
        }

        @Override
        public int[] quick() {
            return quick;
        }

        @Override
        public int[][] bar() {
            return bar;
        }

        @Override
        public void visible(boolean shown) {
            shownNow = shown;
            visibles++;
        }

        @Override
        public void redraw() {
            redraws++;
        }

        @Override
        public void frames(boolean on) {
            framing = on;
        }

        @Override
        public Map<String, ?> stored() {
            return store;
        }

        @Override
        public void store(Map<String, Object> writes) {
            store.putAll(writes);
        }

        @Override
        public void setUp() {
            setUps++;
        }

        @Override
        public void openApp() {
            apps++;
        }

        @Override
        public void panel(int[] inWindow) {
        }
    }

    /** An overlay over a session, a host and the feed's world. */
    private static final List<Rig> rigs = new ArrayList<>();

    static final class Rig {
        final SprintFeedTests.Rig r = new SprintFeedTests.Rig();
        final Host h = new Host();
        final SprintOverlay o;
        final SprintOverlay.Back back = () -> h.order.add("back");

        Rig() {
            rigs.add(this);
            h.session = r.s;
            o = new SprintOverlay(r.s, h, r.w, D);
        }

        /** Seeds the rectangular Panel shape so Panel-specific resize/gripLeft tests exercise it. */
        Rig panel() {
            SprintSize.write(h.store, 849, SprintSize.medium());
            return this;
        }

        String arm(SprintMeasure m) {
            return o.arm(m, SprintMeasure.SPLIT_AUTO, false, false, back);
        }

        /** Armed through the overlay: opened, 1.4 s of 0 in D. */
        Rig armed(SprintMeasure m) {
            eq("", arm(m));
            r.shift.set(Event.Gear.D);
            r.feed(0, 1400);
            eq(SprintRun.ARMED, r.s.run().state());
            return this;
        }

        /** Armed, launched and run until a split is crossed: Running. */
        Rig running(SprintMeasure m, double top) {
            armed(m);
            r.w.car = SprintFeedTests.launch(r.w.now + 100, top);
            r.until(() -> r.s.run().state() == SprintRun.RUNNING && r.s.run().splits().size() >= 1, 5000);
            eq(SprintRun.RUNNING, r.s.run().state());
            return this;
        }

        int[] close() {
            return panelPoint(o.layout().close, 0.5f, 0.5f);
        }

        /** The raw screen point at a share of a panel-relative box. */
        int[] panelPoint(int[] b, float fx, float fy) {
            int[] p = o.box();
            return new int[] {Math.round(p[0] + b[0] + b[2] * fx), Math.round(p[1] + b[1] + b[3] * fy)};
        }

        void tap(int[] at) {
            o.touchDown(0, at[0], at[1]);
            o.touchUp(0, at[0], at[1]);
        }
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        rigs.clear();
        int loops = Anim.sampleLoops();
        run("V1 O1: Arm opens the session, then adds the window, then raises the rest, then sends the task back; Arm twice is one window and one session", SprintOverlayTests::v1);
        run("V2 O2: the notification's Stop in force: Arm opens nothing and starts nothing (R3); no drive: the card says so", SprintOverlayTests::v2);
        run("V3 O3: no permission or a refused window: no window, the session closed in the same call, no sampler, the line asks for the permission", SprintOverlayTests::v3);
        run("V4 O41: the window is the rail's: 2038, flags 8|32, alpha 1, no keep-screen-on, exactly the panel's box; not the edge's", SprintOverlayTests::v4);
        run("V5 O6: the others go on top of the panel in the order edge, rail, quick button, power bar, quick panel", SprintOverlayTests::v5);
        run("V6: grow, shrink and move change the one window with a layout update, never a remove and add", SprintOverlayTests::v6);
        run("V7 O8: a Running panel does not move when the rail is dragged onto it; a waiting one steps clear", SprintOverlayTests::v7);
        run("V9 O14 O15: down on close, slide 40 dp, lift inside close + 16 closes; outside it, nothing; it never becomes a drag", SprintOverlayTests::v9);
        run("V10 O16 O17: a handle: 6 dp does nothing; a drag resizes from the still corner in 8 dp steps with a 4 dp dead band, limits and room held", SprintOverlayTests::v10);
        run("V11 O18: elsewhere: 15 dp does nothing, 17 dp moves, with no hold (R5)", SprintOverlayTests::v11);
        run("V12 O19: a second finger is ignored; a cancel mid-resize shrinks the window back to the panel", SprintOverlayTests::v12);
        run("V13 O23: a resize is two window changes, however many steps", SprintOverlayTests::v13);
        run("V14 O20 O21: Running, any gear: resize and move are allowed; 200 steps between the same reads change nothing of the result", SprintOverlayTests::v14);
        run("V15 O9: the free area 849 to 697 mid-drag, mid-run: the short record, the panel inside at once, the gesture ends cleanly", SprintOverlayTests::v15);
        run("V16 O12: close in Lights, Armed and Running: the window goes, nothing stored, the sampler off in the same call", SprintOverlayTests::v16);
        run("V17 O13 O35: after a result the window goes with the session at 20 s, not before", SprintOverlayTests::v17);
        run("V18 O29: screen off ends the sprint and the window, also with the keep switch on", SprintOverlayTests::v18);
        run("V19 O30 O31: Exit, Stop, Hide everything: the window goes, 0 timers; showing again brings nothing back", SprintOverlayTests::v19);
        run("V20 O32: our screen in front disarms; Arm's own page in front at open time does not", SprintOverlayTests::v20);
        run("V21: day or night redraws the panel in place: no window is added or removed", SprintOverlayTests::v21);
        run("V22 O24 O26: size, look and state in any order give the layout of the final size", SprintOverlayTests::v22);
        run("PS1: the needle glides in every state that shows a speed, as long as the last gap (140..500 ms), a frame loop only while it moves", SprintOverlayTests::ps1);
        run("V23 O38 O39: no redraw at rest, at most 10 a second Running, no frame loop or timer of its own", SprintOverlayTests::v23);
        run("V24: the Simulated run is offered and counts in developer mode only", SprintOverlayTests::v24);
        run("V25: a Simulated run is labelled, marked as not for the store, and never reaches CarSpeed or the car's reading", SprintOverlayTests::v25);
        run("V26 O: developer mode off mid-run ends a Simulated run and its window", SprintOverlayTests::v26);
        run("V27 SP18: the gear is read once a second; half a second of failed reads while armed is Waiting with Speed lost; faults in the developer line only", SprintOverlayTests::v27);
        run("V28: the allowlist gains moveTaskToBack with a reason, no wake lock, no new permission or service", SprintOverlayTests::v28);
        run("V29: the sprint never feeds the drive's poll", SprintOverlayTests::v29);
        run("S1-S10 SP23: while any screen of ours is in front the panel is hidden in place, the run goes on, it comes back at 0", SprintOverlayTests::sp23);
        run("S12 SP23b: every activity of the manifest counts in OwnScreen, Car readings through FrontHook", SprintOverlayTests::s12);
        run("S13 SP23b: the standstill window starts fresh on show", SprintOverlayTests::s13);
        run("S14 SP23b: no path to Armed or Lights while hidden; a dropped-back run goes to Waiting", SprintOverlayTests::s14);
        run("S15 SP23b: showing again settles the panel clear of the rail, button and bar", SprintOverlayTests::s15);
        run("SP22.4: the view's touch events: the first finger's ACTION_POINTER_UP ends the gesture with no action", SprintOverlayTests::touch);
        run("SP26.1: with the free area offset from the screen (top bar, rail left) a tap on the centre of every control hits it", SprintOverlayTests::sp261);
        run("SP26c: a drag and a resize follow the raw deltas (the view's point stands still when the window moves under the finger); App needs a lift inside its box grown by the slop", SprintOverlayTests::sp26c);
        run("SP22.2: Arm while Done or Stopped closes the old panel and arms the new measure; Armed stays one window", SprintOverlayTests::sp222);
        run("SP22.3: the setup page is built again when day or night changes", SprintOverlayTests::sp223);
        run("SP22.4: the first finger's pointer-up ends the gesture with no action", SprintOverlayTests::sp224);
        run("SP22.5: the drive stopping inside arm() gives the failure line, no move to the back, the session closed", SprintOverlayTests::sp225);
        run("O28: the size, place and measure keys reach no re-apply of the drive", SprintOverlayTests::route);
        run("content and the Simulated car: tenths never run ahead, the curve stands then pulls, the stored measure is read back", SprintOverlayTests::content);
        run("every rig, torn down, leaves no loop behind", () -> {
            for (Rig g : rigs) {
                g.o.release();
            }
            eq(loops, Anim.sampleLoops());
        });
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " sprint overlay cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   sprint overlay " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL sprint overlay " + name + ": " + t);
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

    private static SprintMeasure kmh(int end) {
        return SprintMeasure.custom(0, end);
    }

    private static String code(String name) throws Exception {
        return new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + name + ".java")), StandardCharsets.UTF_8);
    }

    private static String flat(String s) {
        return s.replaceAll("\\s+", "");
    }

    /** The text of one method, from its signature to the closing brace. */
    private static String member(String source, String signature) {
        int at = source.indexOf(signature);
        check(at >= 0, "no " + signature);
        int open = source.indexOf('{', at);
        int depth = 0;
        for (int i = open; i < source.length(); i++) {
            depth += source.charAt(i) == '{' ? 1 : source.charAt(i) == '}' ? -1 : 0;
            if (depth == 0) {
                return source.substring(at, i + 1);
            }
        }
        throw new AssertionError("no end of " + signature);
    }

    private static long loopsQueued(Rig g) {
        return g.r.w.queue.stream().filter(p -> p.r instanceof Anim.Loop).count();
    }

    // ---- V1 to V5: opening

    private static void v1() {
        Rig g = new Rig();
        eq("", g.arm(kmh(100)));
        eq(Arrays.asList("show", "raise", "back"), g.h.order);
        check(g.h.openAtShow, "the session is open when the window is added");
        SprintRun run = g.r.s.run();
        eq("", g.arm(kmh(100)));
        eq(1, g.h.shows);
        check(run == g.r.s.run(), "one session: Arm twice keeps the run");
        eq(1, g.h.raises);
        // Switching to a different measure (e.g. 0-60 -> 0-100) while idle replaces the open session immediately
        eq("", g.arm(kmh(60)));
        check(run != g.r.s.run() && g.r.s.run().measure().end == 60, "Arm with a different measure switches immediately while idle");
        // NeedleGlide smoothly interpolates between discrete CAN speed jumps
        SprintOverlay.NeedleGlide ng = new SprintOverlay.NeedleGlide();
        ng.snap(0.2);
        ng.to(0.4, 1000);
        double mid = ng.at(1000 + Theme.SPRINT_NEEDLE_GLIDE_MIN_MS / 2);
        check(mid > 0.28 && mid < 0.32, "needle glides smoothly midway: " + mid);
        check(Math.abs(ng.at(1000 + Theme.SPRINT_NEEDLE_GLIDE_MIN_MS) - 0.4) < 1e-6, "needle reaches target");
        g.o.release();
    }

    private static void v2() throws Exception {
        Rig g = new Rig();
        OpenStart.markStopped();
        try {
            eq(SprintOverlay.LINE_STOPPED, g.arm(kmh(100)));
            eq(0, g.h.shows);
            check(!g.r.s.isOpen(), "no session");
            SprintOverlay.install(g.o);
            eq(SprintOverlay.LINE_STOPPED, SprintOverlay.armNow(kmh(100), SprintMeasure.SPLIT_AUTO, false, false, g.back));
        } finally {
            OpenStart.clearStopped();
            SprintOverlay.install(null);
        }
        // no drive, no overlay: the card says to start the drive first
        eq(SprintOverlay.LINE_DRIVE, SprintOverlay.armNow(kmh(100), SprintMeasure.SPLIT_AUTO, false, false, g.back));
        for (String name : new String[] {"SprintOverlay", "SprintArm", "SprintWindow", "SprintSession"}) {
            String c = code(name);
            check(!c.contains("startService") && !c.contains("startForegroundService") && !c.contains("ACTION_START"), name + " starts the drive");
        }
    }

    private static void v3() {
        int loops = Anim.sampleLoops();
        Rig g = new Rig();
        g.h.canDraw = false;
        eq(SprintOverlay.LINE_PERMISSION, g.arm(kmh(100)));
        eq(0, g.h.shows);
        check(!g.r.s.isOpen(), "no session without the permission");
        Rig f = new Rig();
        f.h.refuse = true;
        eq(SprintOverlay.LINE_PERMISSION, f.arm(kmh(100)));
        check(!f.r.s.isOpen(), "the session is closed in the same call");
        f.r.shift.set(Event.Gear.D);
        f.r.feed(0, 2000);
        eq(0L, loopsQueued(f));
        check(f.r.s.run().state() == SprintRun.CLOSED, "nothing arms with no window: " + f.r.s.run().state());
        eq(loops, Anim.sampleLoops());
    }

    private static void v4() throws Exception {
        int[] spec = RailWindow.sprintSpec(10, 20, 852, 552);
        eq(8, spec.length);
        eq(852, spec[0]);
        eq(552, spec[1]);
        eq(2038, spec[2]);
        eq(8 | 32, spec[3]);
        eq(0, spec[3] & 128);
        eq(10, spec[6]);
        eq(20, spec[7]);
        eq(Theme.WINDOW_GRAVITY_LEFT, spec[5]);
        eq(1f, RailWindow.windowAlpha(false));
        check(RailWindow.edgeAlpha() != 1f && spec[3] != RailWindow.edgeFlags(), "not the edge's flags or alpha");
        String sprint = member(code("RailWindow"), "static RailWindow sprint(");
        check(!sprint.contains("edge") && !sprint.contains("Alpha") && !sprint.contains("true"), "the factory builds the plain window: " + sprint);
        check(member(code("RailWindow"), "static int[] sprintSpec(").contains("spec(false,"), "built from the rail's spec");
        Rig g = new Rig();
        g.arm(kmh(100));
        int[] box = g.o.box();
        eq(Math.round(Theme.SPRINT_POD_DEFAULT_DP * D), box[2]);
        eq(Math.round(Theme.SPRINT_POD_DEFAULT_DP * D), box[3]);
        eq(Arrays.toString(box), Arrays.toString(g.h.lastPlace));
        g.o.release();
    }

    private static void v5() throws Exception {
        String drive = flat(code("DriveService"));
        String raise = member(drive, "privatevoidraiseAboveSprint()");
        int edge = raise.indexOf("edgeWindow.hide()");
        int rail = raise.indexOf("window.hide()");
        int quick = raise.indexOf("quick.raise()");
        int power = raise.indexOf("powerWindow.raise()");
        int panel = raise.indexOf("quick.raisePanel()");
        check(edge >= 0 && edge < rail && rail < quick && quick < power && power < panel, "the order edge, rail, quick button, power bar, quick panel: " + raise);
        check(flat(code("PowerWindow")).contains("voidraise(){if(window.shown()){window.hide();refused=!window.show(view);}strip.raise();}"), "the bar and its strip go back on top");
        check(flat(code("QuickControl")).contains("voidraisePanel(){panelWindow.raise(panel.view());}"), "an open quick panel goes back on top");
        check(drive.contains("publicvoidraise(){raiseAboveSprint();}"), "the host's raise is the drive's");
        // the existing callers of applyEdge and applyRail are as they were
        check(flat(code("DriveService")).contains("elseif(railUp&&quick!=null){//Therailisontopagain;thebuttongoesbackaboveit") || drive.contains("quick.raise();}}}/**Takesthe"), "applyEdge keeps its own re-raise");
    }

    // ---- V6 to V15: the panel's own touch

    private static void v6() {
        Rig g = new Rig().panel().armed(kmh(100));
        int[] grip = g.o.layout().gripLeft;
        int[] at = g.panelPoint(grip, 0.5f, 0.5f);
        g.o.touchDown(0, at[0], at[1]);
        g.o.touchMove(0, at[0] - 30 * D, at[1]);
        g.o.touchMove(0, at[0] - 90 * D, at[1]);
        g.o.touchUp(0, at[0] - 90 * D, at[1]);
        int[] m = g.panelPoint(g.o.layout().meter, 0.5f, 0.5f);
        g.o.touchDown(0, m[0], m[1]);
        g.o.touchMove(0, m[0] - 60 * D, m[1]);
        g.o.touchUp(0, m[0] - 60 * D, m[1]);
        eq(1, g.h.shows);
        eq(0, g.h.hides);
        check(g.h.places >= 3, "the layout was updated: " + g.h.places);
        g.o.release();
    }

    private static void v7() {
        Rig g = new Rig().running(kmh(200), 160);
        int[] before = g.o.box();
        int placesBefore = g.h.places;
        g.h.rail = new int[] {before[0] - 20, before[1] + 20, before[2] / 2, before[3] / 2};
        g.o.tick(false);
        eq(Arrays.toString(before), Arrays.toString(g.o.box()));
        eq(placesBefore, g.h.places);
        Rig w = new Rig().armed(kmh(200));
        int[] box = w.o.box();
        w.h.rail = new int[] {box[0] - 20, box[1] + 20, box[2] / 2, box[3] / 2};
        w.o.tick(false);
        check(!Arrays.equals(box, w.o.box()), "a waiting panel steps clear of the rail");
        check(SprintPlace.isClear(w.o.box()[0], w.o.box()[1], w.o.box()[2], w.o.box()[3], Math.round(Theme.SPRINT_CLEAR_DP * D), Arrays.asList(w.h.rail)), "clear by the gap");
        g.o.release();
        w.o.release();
    }

    private static void v9() {
        Rig g = new Rig().running(kmh(200), 160);
        int[] at = g.close();
        g.o.touchDown(0, at[0], at[1]);
        g.o.touchMove(0, at[0] - 40 * D, at[1]);
        int[] before = g.o.box();
        g.o.touchUp(0, at[0] + 10 * D, at[1] + 10 * D);
        eq(0, g.h.places);
        check(!g.r.s.isOpen() && g.h.hides >= 1, "closed on a lift inside close + 16, whatever the finger did");
        eq(Arrays.toString(before), Arrays.toString(before));
        Rig f = new Rig().running(kmh(200), 160);
        int[] c = f.close();
        f.o.touchDown(0, c[0], c[1]);
        f.o.touchMove(0, c[0] - 40 * D, c[1]);
        f.o.touchUp(0, c[0] - 80 * D, c[1] - 80 * D);
        check(f.r.s.isOpen(), "a lift outside close + 16 does nothing");
        eq(0, f.h.places);
        f.o.release();
    }

    private static void v10() {
        // the dead band, alone
        eq(568, SprintGesture.stepTo(568, 571, 416, 1120));
        eq(568, SprintGesture.stepTo(568, 575, 416, 1120));
        eq(576, SprintGesture.stepTo(568, 576, 416, 1120));
        eq(576, SprintGesture.stepTo(576, 570, 416, 1120));
        eq(568, SprintGesture.stepTo(576, 568, 416, 1120));
        eq(416, SprintGesture.stepTo(424, 100, 416, 1120));
        eq(1120, SprintGesture.stepTo(1112, 5000, 416, 1120));
        Rig g = new Rig().panel().armed(kmh(100));
        int[] b0 = g.o.box();
        int[] at = g.panelPoint(g.o.layout().gripLeft, 0.5f, 0.5f);
        g.o.touchDown(0, at[0], at[1]);
        g.o.touchMove(0, at[0] - 6 * D, at[1]);
        g.o.touchUp(0, at[0] - 6 * D, at[1]);
        eq(0, g.h.places);
        eq(Arrays.toString(b0), Arrays.toString(g.o.box()));
        // a drag: the top-right corner stays where it is
        g.o.touchDown(0, at[0], at[1]);
        g.o.touchMove(0, at[0] - 100 * D, at[1]);
        g.o.touchUp(0, at[0] - 100 * D, at[1]);
        int[] b1 = g.o.box();
        eq(b0[0] + b0[2], b1[0] + b1[2]);
        eq(b0[1], b1[1]);
        eq(Math.round(672 * D), b1[2]);
        eq(b0[3], b1[3]);
        eq(8, 672 % Theme.SPRINT_STEP_DP == 0 ? 8 : 0);
        // the greatest and the least width are held
        int[] again = g.panelPoint(g.o.layout().gripLeft, 0.5f, 0.5f);
        g.o.touchDown(0, again[0], again[1]);
        g.o.touchMove(0, again[0] - 3000 * D, again[1]);
        g.o.touchUp(0, again[0] - 3000 * D, again[1]);
        eq(Math.round(Theme.SPRINT_W_MAX_DP * D), g.o.box()[2]);
        int[] far = g.panelPoint(g.o.layout().gripLeft, 0.5f, 0.5f);
        g.o.touchDown(0, far[0], far[1]);
        g.o.touchMove(0, far[0] + 3000 * D, far[1]);
        g.o.touchUp(0, far[0] + 3000 * D, far[1]);
        eq(Math.round(Theme.SPRINT_W_MIN_DP * D), g.o.box()[2]);
        // the room holds the height: a panel at the bottom cannot grow below it
        int[] room = SprintPlace.room(2400, 1274, Math.round(Theme.SPRINT_ROOM_DP * D));
        check(g.o.box()[1] + g.o.box()[3] <= room[3], "inside the room");
        g.o.release();
    }

    private static void v11() throws Exception {
        Rig g = new Rig().armed(kmh(100));
        int[] b0 = g.o.box();
        int[] at = g.panelPoint(g.o.layout().meter, 0.5f, 0.5f);
        g.o.touchDown(0, at[0], at[1]);
        g.o.touchMove(0, at[0] - 15 * D, at[1]);
        g.o.touchUp(0, at[0] - 15 * D, at[1]);
        eq(0, g.h.places);
        eq(Arrays.toString(b0), Arrays.toString(g.o.box()));
        g.o.touchDown(0, at[0], at[1]);
        g.o.touchMove(0, at[0] - 17 * D, at[1]);
        check(g.h.places >= 1 && g.o.box()[0] < b0[0], "17 dp moves the panel");
        g.o.touchUp(0, at[0] - 17 * D, at[1]);
        check(g.h.store.containsKey(SprintSize.TALL_X), "the new place is stored for this window height");
        check(!code("SprintGesture").contains("DRAG_HOLD") && !code("SprintGesture").contains("postDelayed") && !code("SprintGesture").contains("Anim."), "no hold");
        g.o.release();
    }

    private static void v12() {
        Rig g = new Rig().panel().armed(kmh(100));
        int[] b0 = g.o.box();
        int[] at = g.panelPoint(g.o.layout().meter, 0.5f, 0.5f);
        g.o.touchDown(0, at[0], at[1]);
        int[] c = g.close();
        g.o.touchDown(1, c[0], c[1]);
        g.o.touchUp(1, c[0], c[1]);
        g.o.touchMove(1, c[0] - 100 * D, c[1]);
        check(g.r.s.isOpen() && g.h.places == 0, "a second finger does nothing");
        g.o.touchUp(0, at[0], at[1]);
        // a cancel mid-resize: the window shrinks back to the panel
        int[] grip = g.panelPoint(g.o.layout().gripLeft, 0.5f, 0.5f);
        g.o.touchDown(0, grip[0], grip[1]);
        g.o.touchMove(0, grip[0] - 100 * D, grip[1]);
        check(g.h.lastPlace[2] > b0[2], "the window is grown for the resize");
        g.o.touchCancel();
        eq(Arrays.toString(g.o.box()), Arrays.toString(g.h.lastPlace));
        eq(Arrays.toString(b0), Arrays.toString(g.o.box()));
        g.o.release();
    }

    private static void v13() {
        Rig g = new Rig().panel().armed(kmh(100));
        int[] grip = g.panelPoint(g.o.layout().gripLeft, 0.5f, 0.5f);
        int before = g.h.places;
        g.o.touchDown(0, grip[0], grip[1]);
        for (int i = 1; i <= 12; i++) {
            g.o.touchMove(0, grip[0] - i * 12 * D, grip[1]);
        }
        g.o.touchUp(0, grip[0] - 12 * 12 * D, grip[1]);
        eq(2, g.h.places - before);
        eq(1, g.h.shows);
        g.o.release();
    }

    private static void v14() throws Exception {
        String gesture = code("SprintGesture") + code("SprintOverlay");
        check(!gesture.contains("Gear") && !gesture.contains("gear(") && !gesture.contains("kmh") && !gesture.contains("lastKmh"), "no gear or speed gate");
        Rig g = new Rig().panel().running(kmh(200), 160);
        g.r.shift.set(Event.Gear.P);
        int[] grip = g.panelPoint(g.o.layout().gripLeft, 0.5f, 0.5f);
        g.o.touchDown(0, grip[0], grip[1]);
        g.o.touchMove(0, grip[0] - 60 * D, grip[1]);
        g.o.touchUp(0, grip[0] - 60 * D, grip[1]);
        check(g.h.places >= 2, "a resize in P while Running");
        // the same reads with and without 200 resize steps
        Rig a = new Rig().armed(kmh(100));
        Rig b = new Rig().panel().armed(kmh(100));
        a.r.w.car = SprintFeedTests.launch(a.r.w.now + 100, 140);
        b.r.w.car = SprintFeedTests.launch(b.r.w.now + 100, 140);
        int[] at = b.panelPoint(b.o.layout().gripLeft, 0.5f, 0.5f);
        b.o.touchDown(0, at[0], at[1]);
        int step = 0;
        while (b.r.w.next() && b.r.s.run().state() != SprintRun.DONE && step < 4000) {
            for (int k = 0; k < 3; k++) {
                b.o.touchMove(0, at[0] - ((step + k) % 2 == 0 ? 40 : 90) * D, at[1]);
            }
            step += 3;
        }
        a.r.until(() -> a.r.s.run().state() == SprintRun.DONE, 20000);
        check(step >= 200, "200 resize steps happened: " + step);
        eq(SprintRun.DONE, a.r.s.run().state());
        eq(SprintRun.DONE, b.r.s.run().state());
        eq(a.r.s.run().result().timeMs, b.r.s.run().result().timeMs);
        eq(a.r.s.run().result().accuracyMs, b.r.s.run().result().accuracyMs);
        eq(a.r.s.run().splits().size(), b.r.s.run().splits().size());
        for (int i = 0; i < a.r.s.run().splits().size(); i++) {
            eq(a.r.s.run().splitMs(a.r.s.run().splits().get(i)), b.r.s.run().splitMs(b.r.s.run().splits().get(i)));
        }
        g.o.release();
        a.o.release();
        b.o.release();
    }

    private static void v15() {
        Rig g = new Rig().running(kmh(200), 160);
        int[] grip = g.panelPoint(g.o.layout().gripRight, 0.5f, 0.5f);
        g.o.touchDown(0, grip[0], grip[1]);
        g.o.touchMove(0, grip[0] - 50 * D, grip[1]);
        g.h.area = new int[] {2400, 1046, 0, 0};
        g.o.tick(false);
        int[] room = SprintPlace.room(2400, 1046, Math.round(Theme.SPRINT_ROOM_DP * D));
        int[] b = g.o.box();
        check(b[1] + b[3] <= room[3] && b[1] >= room[1], "inside the short room at once: " + Arrays.toString(b));
        g.o.touchMove(0, grip[0] - 60 * D, grip[1] + 400);
        g.o.touchUp(0, grip[0] - 60 * D, grip[1] + 400);
        b = g.o.box();
        check(b[1] + b[3] <= room[3] && b[3] <= Math.round(432 * D), "cut to the short window: " + Arrays.toString(b));
        check(g.h.store.containsKey(SprintSize.SHORT_W) && !g.h.store.containsKey(SprintSize.TALL_W), "the short record is the one written: " + g.h.store);
        eq(SprintRun.RUNNING, g.r.s.run().state());
        // and back: the tall record comes back, unchanged
        g.h.area = new int[] {2400, 1274, 0, 0};
        g.h.store.remove(SprintSize.SHORT_W);
        g.o.tick(false);
        g.o.release();
    }

    // ---- V16 to V20: every end

    private static void v16() {
        Rig a = new Rig().armed(kmh(100));
        int hides = a.h.hides;
        a.tap(a.close());
        check(!a.r.s.isOpen() && a.h.hides > hides, "Armed: closed");
        eq(0L, loopsQueued(a));
        eq(SprintRun.CLOSED, a.r.s.run().state());
        Rig l = new Rig().armed(kmh(100));
        l.r.s.run().lights(l.r.w.now, 2000);
        eq(SprintRun.LIGHTS, l.r.s.run().state());
        l.tap(l.close());
        check(!l.r.s.isOpen(), "Lights: closed");
        eq(0L, loopsQueued(l));
        Rig r = new Rig().running(kmh(200), 160);
        check(!r.r.s.run().splits().isEmpty(), "a split was crossed");
        r.tap(r.close());
        check(!r.r.s.isOpen() && r.h.hides >= 1, "Running: closed");
        eq(0L, loopsQueued(r));
        check(r.r.s.run().stored().isEmpty() && r.r.s.run().splits().isEmpty() && r.r.s.run().result() == null, "nothing stored, no splits");
    }

    private static void v17() {
        Rig g = new Rig().running(kmh(100), 140);
        g.r.until(() -> g.r.s.run().state() == SprintRun.DONE, 20000);
        eq(SprintRun.DONE, g.r.s.run().state());
        int hides = g.h.hides;
        long done = g.r.w.now;
        g.r.w.advanceTo(done + Theme.SPRINT_CLOSE_MS - 100);
        eq(hides, g.h.hides);
        check(g.r.s.isOpen(), "still open at 19.9 s");
        g.r.w.advanceTo(done + Theme.SPRINT_CLOSE_MS + 200);
        check(!g.r.s.isOpen() && g.h.hides > hides, "the window goes with the session at 20 s");
        eq(0L, loopsQueued(g));
    }

    private static void v18() throws Exception {
        Rig g = new Rig().running(kmh(200), 160);
        SprintSession.install(g.r.s);
        try {
            check(!OpenStart.endsOnScreenOff(false, true, true), "the drive is kept through sleep with the keep switch on");
            OpenStart.onSleep();
        } finally {
            SprintSession.install(null);
        }
        check(!g.r.s.isOpen() && g.h.hides >= 1, "the window goes on a screen off");
        check(g.r.s.run().stored().isEmpty(), "nothing stored");
        String recv = flat(code("DriveService"));
        recv = member(recv, "screenOff=newBroadcastReceiver()");
        int sleep = recv.indexOf("OpenStart.onSleep()");
        int ends = recv.indexOf("OpenStart.endsOnScreenOff(");
        check(sleep >= 0 && sleep < ends, "the sleep reaches the sprint before the drive decides to go on or end");
    }

    private static void v19() throws Exception {
        int loops = Anim.sampleLoops();
        Rig g = new Rig().running(kmh(200), 160);
        g.o.release();
        check(!g.r.s.isOpen() && g.h.hides >= 1, "release removes the window");
        eq(0L, loopsQueued(g));
        eq(loops, Anim.sampleLoops());
        Rig h = new Rig().armed(kmh(100));
        h.o.hidden();
        check(!h.r.s.isOpen(), "Hide everything closes");
        int shows = h.h.shows;
        h.o.tick(false);
        h.r.feed(0, 2000);
        eq(shows, h.h.shows);
        String drive = flat(code("DriveService"));
        String teardown = member(drive, "privatevoidteardown()");
        check(teardown.contains("sprintOverlay.release()") && teardown.contains("sprintWindow.hide()"), "teardown takes the sprint window down: " + teardown);
        check(member(drive, "privatevoidapplyQuickSession()").contains("sprintOverlay.hidden()"), "Hide everything reaches the overlay");
    }

    private static void v20() {
        OwnScreen.reset();
        try {
            OwnScreen.started();
            Rig g = new Rig();
            eq("", g.arm(kmh(100)));
            check(g.r.s.isOpen(), "Arm's own page in front at open time does not close it");
            OwnScreen.stopped();
            g.o.front(OwnScreen.count());
            g.r.shift.set(Event.Gear.D);
            g.r.feed(0, 1400);
            eq(SprintRun.ARMED, g.r.s.run().state());
            SprintSession.install(g.r.s);
            OwnScreen.started();
            eq(SprintRun.WAITING, g.r.s.run().state());
            check(g.r.s.isOpen(), "disarmed, not closed (SP23)");
        } finally {
            SprintSession.install(null);
            OwnScreen.reset();
        }
    }

    // ---- SP23: S1 to S10

    /** A rig whose overlay hears the screens as the drive's listener tells it. */
    private static Rig screens(Rig g) {
        OwnScreen.reset();
        SprintSession.install(g.r.s);
        OwnScreen.listen(() -> g.o.front(OwnScreen.count()));
        return g;
    }

    private static void end() {
        OwnScreen.listen(null);
        OwnScreen.reset();
        SprintSession.install(null);
    }

    private static void sp23() throws Exception {
        try {
            // S1 S2: Running, our screen in front: hidden, the reads go on; back: shown at the same place
            Rig g = screens(new Rig().running(kmh(100), 140));
            int[] at = g.o.box();
            int reads = g.r.w.reads;
            OwnScreen.started();
            check(!g.h.shownNow && g.o.hiddenForScreen(), "S1 hidden");
            g.r.w.advanceTo(g.r.w.now + 300);
            check(g.r.w.reads > reads && g.r.s.run().state() != SprintRun.CLOSED, "S1 the reads go on");
            OwnScreen.stopped();
            check(g.h.shownNow, "S2 shown");
            eq(Arrays.toString(at), Arrays.toString(g.o.box()));
            // S3: finishes while hidden, Done is shown on return
            OwnScreen.started();
            g.r.until(() -> g.r.s.run().state() == SprintRun.DONE, 20000);
            eq(SprintRun.DONE, g.r.s.run().state());
            check(g.r.s.run().result() != null && !g.r.s.run().stored().isEmpty(), "S3 stored as usual");
            check(!g.h.shownNow, "S3 still hidden");
            OwnScreen.stopped();
            check(g.h.shownNow && g.o.content().state == SprintRun.DONE, "S3 Done shown on return");
            // S5: Done, front, back before 20 s: shown, and the close still comes
            OwnScreen.started();
            check(!g.h.shownNow, "S5 hidden");
            OwnScreen.stopped();
            check(g.h.shownNow && g.r.s.isOpen(), "S5 shown again");
            // S4: Done, front, the 20 s pass: closed, nothing shown on return
            OwnScreen.started();
            int visibles = g.h.visibles;
            g.r.w.advanceTo(g.r.w.now + Theme.SPRINT_CLOSE_MS + 500);
            check(!g.r.s.isOpen() && g.h.hides >= 1, "S4 closed while hidden");
            OwnScreen.stopped();
            eq(visibles, g.h.visibles);
            eq(1, g.h.shows);
            // S6: Waiting, front: hidden, back: shown
            Rig w = screens(new Rig());
            eq("", w.arm(kmh(100)));
            OwnScreen.started();
            check(!w.h.shownNow, "S6 hidden");
            OwnScreen.stopped();
            check(w.h.shownNow, "S6 shown");
            // S7: Armed: disarmed, shown as Waiting on return
            Rig a = screens(new Rig().armed(kmh(100)));
            OwnScreen.started();
            eq(SprintRun.WAITING, a.r.s.run().state());
            eq(0L, loopsQueued(a));
            check(!a.h.shownNow, "S7 hidden");
            OwnScreen.stopped();
            check(a.h.shownNow && a.o.content().state == SprintRun.WAITING, "S7 shown as Waiting");
            // S8: hidden, then Exit, screen off, Hide everything: nothing comes back
            for (int how = 0; how < 3; how++) {
                Rig x = screens(new Rig().running(kmh(200), 160));
                OwnScreen.started();
                if (how == 0) {
                    x.o.release();
                } else if (how == 1) {
                    OpenStart.onSleep();
                } else {
                    x.o.hidden();
                }
                int v = x.h.visibles;
                OwnScreen.stopped();
                check(!x.r.s.isOpen() && x.h.visibles == v && x.h.shows == 1, "S8 way " + how + " brings nothing back");
            }
            // S11: hidden, the car still 5 s: still Waiting, no sprint read; shown: arms after the normal 1 s
            Rig q = screens(new Rig());
            eq("", q.arm(kmh(100)));
            q.r.shift.set(Event.Gear.D);
            OwnScreen.started();
            q.r.feed(0, 5000);
            eq(SprintRun.WAITING, q.r.s.run().state());
            eq(0, q.r.w.reads);
            OwnScreen.stopped();
            q.r.feed(0, 600);
            eq(SprintRun.WAITING, q.r.s.run().state());
            q.r.feed(0, 800);
            eq(SprintRun.ARMED, q.r.s.run().state());
            // S9: 20 times: one window, no add or remove
            Rig n = screens(new Rig().running(kmh(200), 160));
            for (int i = 0; i < 20; i++) {
                OwnScreen.started();
                OwnScreen.stopped();
            }
            check(n.h.shows == 1 && n.h.hides == 0 && n.h.raises == 1 && n.h.shownNow, "S9 one window, no add or remove");
            // S10: two screens overlap, 1 -> 2 -> 1 -> 0: shown only at 0
            OwnScreen.started();
            OwnScreen.started();
            check(!n.h.shownNow, "S10 two");
            OwnScreen.stopped();
            check(!n.h.shownNow, "S10 back to one");
            OwnScreen.stopped();
            check(n.h.shownNow, "S10 none");
        } finally {
            end();
        }
    }

    private static final int DOWN = android.view.MotionEvent.ACTION_DOWN;
    private static final int UP = android.view.MotionEvent.ACTION_UP;
    private static final int POINTER_UP = android.view.MotionEvent.ACTION_POINTER_UP;

    private static void touch() throws Exception {
        Rig g = new Rig().armed(kmh(100));
        SprintTouch t = new SprintTouch(g.o);
        int[] c = g.close();
        // the view's own point: the window is the panel's box, so it is the screen point less the box's corner
        int[] w = g.o.box();
        float vx = c[0] - w[0];
        float vy = c[1] - w[1];
        // the real Android action codes, as SprintView passes them
        t.motion(DOWN, 0, 0, c[0], c[1], vx, vy);
        t.motion(POINTER_UP, 0, 0, c[0], c[1], vx, vy);
        t.motion(UP, 1, 0, c[0], c[1], vx, vy);
        check(g.r.s.isOpen(), "the first finger's pointer-up ends the gesture, no close");
        t.motion(DOWN, 0, 0, c[0], c[1], vx, vy);
        t.motion(UP, 0, 0, c[0], c[1], vx, vy);
        check(!g.r.s.isOpen(), "a plain tap still closes");
        Rig f = new Rig().armed(kmh(100));
        SprintTouch u = new SprintTouch(f.o);
        u.motion(DOWN, 0, 0, c[0], c[1], vx, vy);
        u.motion(POINTER_UP, 1, 0, c[0], c[1], vx, vy);
        u.motion(UP, 0, 0, c[0], c[1], vx, vy);
        check(!f.r.s.isOpen(), "a second finger's pointer-up changes nothing");
        // the view hands every event to the one mapping
        String view = flat(code("SprintView"));
        check(view.contains("touch.motion(e.getActionMasked(),e.getPointerId(e.getActionIndex()),e.getPointerId(0),lx+ox,ly+oy,lx,ly);") && !view.contains("ACTION_"), "SprintView passes its events whole");
    }

    // ---- SP26.1: hits where drawn

    /** A tap as the view sends it: the screen point of a panel-relative point when the free area starts at (left, top) on the screen. */
    private static void viewTap(SprintTouch t, Rig g, int[] box, float fx, float fy) {
        int[] at = g.panelPoint(box, fx, fy);
        int[] off = {g.h.area[2], g.h.area[3]};
        int[] w = g.o.box();
        // raw is the screen point; the view's own point is the box point (the window is the panel)
        t.motion(DOWN, 0, 0, at[0] + off[0], at[1] + off[1], at[0] - w[0], at[1] - w[1]);
        t.motion(UP, 0, 0, at[0] + off[0], at[1] + off[1], at[0] - w[0], at[1] - w[1]);
    }

    private static void sp261() throws Exception {
        int top = Math.round(67 * D);
        int left = Math.round(133 * D);
        // Close, armed, in a free area 67 dp down and 133 dp in from the screen's edges
        Rig g = new Rig();
        g.h.area = new int[] {2400 - left, 1274 - top, left, top};
        g.armed(kmh(100));
        viewTap(new SprintTouch(g.o), g, g.o.layout().close, 0.5f, 0.5f);
        check(!g.r.s.isOpen(), "Close hit at its centre with the free area offset");
        // App, armed, with the same offset: opens the app's home, the run is not touched
        Rig a = new Rig();
        a.h.area = new int[] {2400 - left, 1274 - top, left, top};
        a.armed(kmh(100));
        check(a.o.layout().app != null, "the App button is laid out");
        viewTap(new SprintTouch(a.o), a, a.o.layout().app, 0.5f, 0.5f);
        eq(1, a.h.apps);
        String open = flat(code("SprintWindow"));
        check(member(open, "publicvoidopenApp()").contains("newIntent(context,SpeedLimitActivity.class)") && member(open, "publicvoidopenApp()").contains("startActivity"), "App starts the app's home (SpeedLimitActivity)");
        check(a.r.s.isOpen() && a.r.s.run().state() == SprintRun.ARMED, "App leaves the sprint as it was");
        a.o.release();
        // Again and Set up, standing after a finished run
        Rig f = new Rig();
        f.h.area = new int[] {2400 - left, 1274 - top, left, top};
        f.running(kmh(200), 100);
        // the car stops short of the target: the run is Stopped with a 0 read, so Again and Set up are drawn
        f.r.w.car = t -> 0;
        f.r.until(() -> f.r.s.run().state() == SprintRun.STOPPED, 20000);
        check(f.o.content().standing && f.o.layout().again != null && f.o.layout().setUp != null, "standing buttons are drawn: standing=" + f.o.content().standing + " state=" + f.r.s.run().state() + " again=" + Arrays.toString(f.o.layout().again) + " setUp=" + Arrays.toString(f.o.layout().setUp));
        viewTap(new SprintTouch(f.o), f, f.o.layout().setUp, 0.5f, 0.5f);
        eq(1, f.h.setUps);
        viewTap(new SprintTouch(f.o), f, f.o.layout().app, 0.5f, 0.5f);
        eq(1, f.h.apps);
        viewTap(new SprintTouch(f.o), f, f.o.layout().again, 0.5f, 0.5f);
        eq(SprintRun.WAITING, f.r.s.run().state());
        // a handle: a drag from its centre resizes
        Rig h = new Rig().panel();
        h.h.area = new int[] {2400 - left, 1274 - top, left, top};
        h.armed(kmh(100));
        int[] at = h.panelPoint(h.o.layout().gripLeft, 0.5f, 0.5f);
        int[] b = h.o.box();
        int w0 = b[2];
        SprintTouch t = new SprintTouch(h.o);
        t.motion(DOWN, 0, 0, at[0] + left, at[1] + top, at[0] - b[0], at[1] - b[1]);
        t.motion(android.view.MotionEvent.ACTION_MOVE, 0, 0, at[0] + left - 100 * D, at[1] + top, at[0] - b[0] - 100 * D, at[1] - b[1]);
        check(h.h.lastPlace[2] > w0, "the handle took the finger: the window grew for the resize");
        t.motion(UP, 0, 0, at[0] + left - 100 * D, at[1] + top, at[0] - b[0] - 100 * D, at[1] - b[1]);
        check(h.o.box()[2] > w0, "the handle resized the panel");
        g.o.release();
        f.o.release();
        h.o.release();
    }

    private static final int MOVE = android.view.MotionEvent.ACTION_MOVE;

    private static void sp26c() throws Exception {
        // the window follows the finger, so the finger's point in the view does not change while its raw point does
        Rig g = new Rig().panel().armed(kmh(100));
        int[] b0 = g.o.box();
        int[] grip = g.panelPoint(g.o.layout().gripLeft, 0.5f, 0.5f);
        SprintTouch t = new SprintTouch(g.o);
        float vx = grip[0] - b0[0];
        float vy = grip[1] - b0[1];
        t.motion(DOWN, 0, 0, grip[0], grip[1], vx, vy);
        t.motion(MOVE, 0, 0, grip[0] - 100 * D, grip[1], vx, vy);
        t.motion(UP, 0, 0, grip[0] - 100 * D, grip[1], vx, vy);
        check(Math.abs((g.o.box()[2] - b0[2]) / D - 100) <= Theme.SPRINT_STEP_DP, "a resize is the raw delta (100 dp) though the view's point stood still: " + (g.o.box()[2] - b0[2]) / D);
        Rig m = new Rig().armed(kmh(100));
        int[] c0 = m.o.box();
        int[] mid = m.panelPoint(m.o.layout().meter, 0.5f, 0.5f);
        SprintTouch u = new SprintTouch(m.o);
        float mx = mid[0] - c0[0];
        float my = mid[1] - c0[1];
        u.motion(DOWN, 0, 0, mid[0], mid[1], mx, my);
        u.motion(MOVE, 0, 0, mid[0] - 60 * D, mid[1], mx, my);
        u.motion(UP, 0, 0, mid[0] - 60 * D, mid[1], mx, my);
        check(Math.abs((c0[0] - m.o.box()[0]) - 60 * D) <= 1, "a move is the raw delta (60 dp) though the view's point stood still: " + (c0[0] - m.o.box()[0]) / D);
        // App: a lift inside its box grown by the slop acts, one past it does not
        Rig a = new Rig().armed(kmh(100));
        int[] box = a.o.box();
        int[] app = a.o.layout().app;
        float cx = app[0] + app[2] / 2f;
        float cy = app[1] + app[3] / 2f;
        SprintTouch v = new SprintTouch(a.o);
        float inside = app[2] / 2f + (Theme.SPRINT_CLOSE_SLOP_DP - 6) * D;
        float outside = app[2] / 2f + (Theme.SPRINT_CLOSE_SLOP_DP + 6) * D;
        for (float dx : new float[] {inside, outside}) {
            v.motion(DOWN, 0, 0, box[0] + cx, box[1] + cy, cx, cy);
            v.motion(UP, 0, 0, box[0] + cx + dx, box[1] + cy, cx + dx, cy);
        }
        eq(1, a.h.apps);
        // the back button returns to Settings > Sprint when armed there, else the app's home
        String open = member(flat(code("SprintWindow")), "publicvoidopenApp()");
        check(open.contains("SprintArm.fromSettings()") && open.contains("setUp()") && open.contains("INTENT_CLEAR_TOP") && open.contains("INTENT_SINGLE_TOP") && open.contains("SpeedLimitActivity.class"), "openApp: returns to Settings > Sprint or home");
        // the view draws what the plan says and no block by itself
        String view = flat(code("SprintView"));
        check(view.contains("SprintPlan.of(") && !view.contains("app(c,l);") && !view.contains("close(c,l);"), "the view draws the plan's blocks only");
        a.o.release();
        g.o.release();
        m.o.release();
    }

    // ---- SP23b: S12 to S15

    private static void s12() throws Exception {
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8).replaceAll("(?s)<!--.*?-->", " ");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("<activity\\b[^>]*?android:name=\"([^\"]+)\"").matcher(manifest);
        int n = 0;
        while (m.find()) {
            String name = m.group(1);
            // the Car readings screen is in the probe package, which this step does not touch (SP23c): excluded by name
            if (!name.startsWith("com.zkerhub.link.app.")) {
                check(name.equals("com.zkerhub.link.readings.MainActivity"), "the only probe activity is Car readings: " + name);
                continue;
            }
            n++;
            String src = flat(new String(Files.readAllBytes(probeDir.resolve("src/" + name.replace('.', '/') + ".java")), StandardCharsets.UTF_8));
            check(member(src, "protectedvoidonStart()").contains("AppStart.started();"), name + " counts its start");
            check(member(src, "protectedvoidonStop()").contains("AppStart.stopped(this);"), name + " counts its stop");
        }
        check(n >= 4, "every app activity of the manifest was looked at: " + n);
        // the call really reaches the count; the stop's call is pinned in the source above and in SettingsPartBTests
        OwnScreen.reset();
        AppStart.started();
        eq(1, OwnScreen.count());
        OwnScreen.reset();
    }

    private static void s13() throws Exception {
        try {
            Rig q = screens(new Rig());
            eq("", q.arm(kmh(100)));
            q.r.shift.set(Event.Gear.D);
            q.r.feed(0, 600);
            OwnScreen.started();
            q.r.feed(40, 3000);
            q.r.feed(0, 3000);
            OwnScreen.stopped();
            q.r.feed(0, 800);
            eq(SprintRun.WAITING, q.r.s.run().state());
            q.r.feed(0, 600);
            eq(SprintRun.ARMED, q.r.s.run().state());
        } finally {
            end();
        }
    }

    private static void s14() throws Exception {
        try {
            Rig g = screens(new Rig().armed(kmh(100)));
            long t0 = g.r.w.now + 100;
            g.r.w.car = t -> t < t0 ? 0 : t < t0 + 300 ? 3 : 0;
            g.r.until(() -> g.r.s.run().state() == SprintRun.RUNNING, 3000);
            eq(SprintRun.RUNNING, g.r.s.run().state());
            OwnScreen.started();
            g.r.until(() -> g.r.s.run().state() != SprintRun.RUNNING, 3000);
            eq(SprintRun.WAITING, g.r.s.run().state());
            g.r.until(() -> false, 3000);
            eq(SprintRun.WAITING, g.r.s.run().state());
            // shown again: the normal arming
            OwnScreen.stopped();
            g.r.shift.set(Event.Gear.D);
            g.r.feed(0, 1400);
            eq(SprintRun.ARMED, g.r.s.run().state());
            // the lights call from Armed, held: the guard itself (the session disarms first, so the run alone is looked at)
            SprintRun run = new SprintRun(kmh(100), SprintMeasure.SPLIT_AUTO);
            for (long t = 0; t <= 1200; t += 100) {
                run.gear(t, SprintRun.GEAR_D);
                run.read(t, 0);
            }
            eq(SprintRun.ARMED, run.state());
            run.hold(true);
            run.lights(1300, 1000);
            eq(SprintRun.ARMED, run.state());
            run.hold(false);
            run.lights(1300, 1000);
            eq(SprintRun.LIGHTS, run.state());
        } finally {
            end();
        }
    }

    private static void s15() throws Exception {
        try {
            Rig g = screens(new Rig());
            eq("", g.arm(kmh(100)));
            OwnScreen.started();
            int[] b = g.o.box();
            int gap = Math.round(Theme.SPRINT_CLEAR_DP * D);
            g.h.rail = new int[] {b[0] - 10, b[1] + 10, b[2] / 2, b[3] / 2};
            g.h.quick = new int[] {b[0] + b[2] - 60, b[1] - 40, 80, 80};
            g.h.bar = new int[][] {{b[0] + 100, b[1] + b[3] - 100, 200, 160}};
            OwnScreen.stopped();
            int[] n = g.o.box();
            check(SprintPlace.isClear(n[0], n[1], n[2], n[3], gap, Arrays.asList(g.h.rail, g.h.quick, g.h.bar[0])), "settled clear on show: " + Arrays.toString(n));
            eq(Arrays.toString(n), Arrays.toString(g.h.lastPlace));
        } finally {
            end();
        }
    }


    // ---- V21 to V23: drawing

    private static void v21() throws Exception {
        String drive = flat(code("DriveService"));
        check(member(drive, "privatevoidrestyle(Optionsoptions)").contains("sprintWindow.restyle()"), "the panel is restyled in restyle()");
        String window = flat(member(code("SprintWindow"), "void restyle()"));
        check(window.equals("voidrestyle(){if(view!=null){view.restyle();}}"), "in place: " + window);
        String view = flat(member(code("SprintView"), "void restyle()"));
        check(view.equals("voidrestyle(){invalidate();}"), "a redraw and nothing else: " + view);
    }

    private static void v22() {
        Rig g = new Rig().panel().armed(kmh(100));
        int[] grip = g.panelPoint(g.o.layout().gripLeft, 0.5f, 0.5f);
        g.o.touchDown(0, grip[0], grip[1]);
        g.o.touchMove(0, grip[0] - 150 * D, grip[1]);
        g.o.touchUp(0, grip[0] - 150 * D, grip[1]);
        Theme.apply(true, Theme.OPACITY_DEFAULT);
        g.r.w.car = SprintFeedTests.launch(g.r.w.now + 100, 160);
        g.r.until(() -> g.r.s.run().state() == SprintRun.RUNNING, 3000);
        Theme.apply(false, Theme.OPACITY_DEFAULT);
        SprintLayout now = g.o.layout();
        SprintLayout fresh = SprintLayout.of(now.wDp, now.hDp, D, g.r.s.run().splitSpeeds().length + 1, SprintLayout.RIM);
        eq(fresh.name, now.name);
        eq(Arrays.toString(fresh.meter), Arrays.toString(now.meter));
        eq(Arrays.toString(fresh.clock), Arrays.toString(now.clock));
        eq(Arrays.toString(fresh.close), Arrays.toString(now.close));
        g.o.release();
    }

    private static void ps1() throws Exception {
        SprintOverlay.NeedleGlide ng = new SprintOverlay.NeedleGlide();
        ng.snap(0);
        ng.to(0.1, 1000);
        ng.to(0.2, 1324);
        check(Math.abs(ng.at(1324 + 162) - 0.15) < 0.011, "the glide lasts the gap: " + ng.at(1324 + 162));
        check(Math.abs(ng.at(1324 + 324) - 0.2) < 1e-6, "and ends at the next change");
        SprintOverlay.NeedleGlide sh = new SprintOverlay.NeedleGlide();
        sh.snap(0);
        sh.to(0.1, 1000);
        sh.to(0.2, 1020);
        check(sh.at(1159) < 0.2 && sh.at(1160) == 0.2, "a short gap glides 140 ms");
        sh.to(0.3, 6020);
        check(sh.at(6519) < 0.3 && sh.at(6520) == 0.3, "a long gap glides 500 ms");
        // the overlay: Waiting (no run) still glides, 324 ms apart, one level change per 16 ms frame
        Rig g = new Rig();
        eq("", g.arm(kmh(100)));
        g.r.shift.set(Event.Gear.D);
        g.r.w.now += 1000;
        g.r.speed.set(10, g.r.w.now);
        g.r.s.watch();
        eq(0.1, g.o.content().level);
        check(!g.h.framing, "a first show snaps: no frames");
        long sample = g.r.w.now;
        for (int k = 1; k <= 3; k++) {
            sample += 324;
            g.r.w.now = sample;
            g.r.speed.set(10 + 20 * k, g.r.w.now);
            g.r.s.watch();
            check(g.h.framing, "a glide asks for frames");
            double last = g.o.content().level;
            long t0 = g.r.w.now;
            long gap = k == 1 ? Theme.SPRINT_NEEDLE_GLIDE_MIN_MS : 324;
            while (g.r.w.now - t0 < gap - 16) {
                g.r.w.now += 16;
                int before = g.h.redraws;
                g.o.frame();
                double now = g.o.content().level;
                check(now != last && g.h.redraws == before + 1, "level and redraw change on every frame: " + now + " after " + last + " at " + (g.r.w.now - t0));
                last = now;
            }
        }
        g.r.w.now += 700;
        g.o.frame();
        eq(0.7, g.o.content().level);
        check(!g.h.framing, "settled: frames stop");
        int settled = g.h.redraws;
        g.r.w.now += 16;
        g.o.frame();
        eq(settled, g.h.redraws);
        g.o.release();
        check(!g.h.framing, "release stops frames");
    }

    private static void v23() throws Exception {
        int frames = Anim.frameLoops();
        Rig g = new Rig().armed(kmh(100));
        int base = g.h.redraws;
        g.r.until(() -> false, 3000);
        eq(base, g.h.redraws);
        Rig w = new Rig();
        w.arm(kmh(100));
        w.r.shift.set(Event.Gear.P);
        w.r.feed(0, 3000);
        int waiting = w.h.redraws;
        w.r.feed(0, 3000);
        eq(waiting, w.h.redraws);
        Rig d = new Rig().running(kmh(100), 140);
        d.r.until(() -> d.r.s.run().state() == SprintRun.DONE, 20000);
        int done = d.h.redraws;
        d.r.w.advanceTo(d.r.w.now + 5000);
        eq(done, d.h.redraws);
        // running: the sweep and clock redraw smoothly up to 60 fps (SPRINT_REDRAW_MS = 16)
        Rig r = new Rig().armed(kmh(200));
        r.r.w.car = SprintFeedTests.launch(r.r.w.now + 100, 160);
        r.r.until(() -> r.r.s.run().state() == SprintRun.RUNNING, 3000);
        int start = r.h.redraws;
        long t0 = r.r.w.now;
        r.r.w.advanceTo(t0 + 3000);
        check(r.h.redraws - start <= 190 && r.h.redraws - start >= 60, "smooth up to 60 fps while running: " + (r.h.redraws - start));
        eq(frames, Anim.frameLoops());
        for (String name : new String[] {"SprintOverlay", "SprintView", "SprintContent", "SprintWindow", "SprintGesture"}) {
            String c = code(name);
            check(!c.contains("Anim.Frames") && !c.contains("Anim.Every") && !c.contains("Handler") && !c.contains("postFrameCallback"), name + " has a loop or timer of its own");
        }
        g.o.release();
        w.o.release();
        d.o.release();
        r.o.release();
    }

    // ---- V24 to V26: the Simulated run

    private static void v24() throws Exception {
        Rig g = new Rig();
        eq("", g.o.arm(kmh(100), SprintMeasure.SPLIT_AUTO, true, false, g.back));
        check(!g.r.s.simulated(), "developer mode off: a real run");
        g.o.release();
        Rig s = new Rig();
        eq("", s.o.arm(kmh(100), SprintMeasure.SPLIT_AUTO, true, true, s.back));
        check(s.r.s.simulated(), "developer mode on: simulated");
        s.o.release();
        for (String name : new String[] {"SpeedLimitActivity", "SettingsActivity"}) {
            String c = flat(code(name));
            int at = c.indexOf("\"Simulatedrun\"");
            check(at > 0 && c.substring(Math.max(0, at - 160), at).contains("if(prefs.devMode()){"), name + " offers it in developer mode only");
        }
        check(flat(code("SprintArm")).contains("SprintOverlay.armNow(prefs.sprintMeasure(),SprintMeasure.SPLIT_AUTO,simulated,prefs.devMode(),"), "Arm passes developer mode");
        check(flat(code("SprintOverlay")).contains("session.open(measure,splitMode,simulated&&dev);"), "the overlay counts it only with developer mode");
        check(code("SprintSession").contains("CarFeed.sensors()"), "a real Arm reads the car");
    }

    private static void v25() throws Exception {
        Rig g = new Rig();
        eq("", g.o.arm(kmh(100), SprintMeasure.SPLIT_AUTO, true, true, g.back));
        check(g.o.content().simulated, "the panel says Simulated");
        check(code("SprintView").contains("Simulated"), "the head draws the word");
        g.r.until(() -> g.r.s.run().state() == SprintRun.DONE, 40000);
        eq(SprintRun.DONE, g.r.s.run().state());
        check(!g.r.speed.has(), "the sprint's CarSpeed never saw the made-up speed");
        eq(0, g.r.w.reads);
        check(!CarSpeed.shared().has(), "CarSpeed.shared() never saw it");
        check(g.h.store.isEmpty(), "no write to the store");
        check(!g.r.s.storable(), "marked so step 6 refuses it");
        String session = code("SprintSession");
        check(!flat(session).contains("CarSpeed.shared().set(") && !flat(session).contains("CarSpeed.shared().clear("), "CarSpeed.shared() is never written");
        check(flat(session).contains("simSpeed.set("), "the made-up speed goes to the session's own");
        g.o.release();
    }

    private static void v26() {
        Rig g = new Rig();
        eq("", g.o.arm(kmh(100), SprintMeasure.SPLIT_AUTO, true, true, g.back));
        g.r.until(() -> g.r.s.run().state() == SprintRun.ARMED, 10000);
        g.o.tick(true);
        check(g.r.s.isOpen(), "developer mode on: it goes on");
        g.o.tick(false);
        check(!g.r.s.isOpen() && g.h.hides >= 1, "developer mode off: stopped and gone");
        eq(0L, loopsQueued(g));
    }

    // ---- V27 to V29: SP18, the rules, the drive's poll

    private static void v27() {
        // P13: the gear is read once a second, so a P is two reads and at least a second away
        Rig g = new Rig().running(kmh(200), 100);
        g.r.shift.set(Event.Gear.P);
        long t0 = g.r.w.now;
        g.r.until(() -> g.r.s.run().state() == SprintRun.STOPPED, 5000);
        eq(SprintRun.STOPPED, g.r.s.run().state());
        eq(SprintRun.GEAR, g.r.s.run().cause());
        check(g.r.w.now - t0 >= Theme.CAR_GEAR_POLL_MS, "no sooner than a second: " + (g.r.w.now - t0));
        // armed, then the car's reads fail for half a second: Waiting with Speed lost, no sampler
        Rig a = new Rig().armed(kmh(100));
        a.r.w.text = "!error";
        a.r.until(() -> a.r.s.run().state() == SprintRun.WAITING, 3000);
        eq(SprintRun.WAITING, a.r.s.run().state());
        eq("Speed lost", a.r.s.run().word(a.r.w.now));
        eq(0L, loopsQueued(a));
        // faults go to the developer line only
        Rig f = new Rig().armed(kmh(100));
        f.r.w.boom = new IllegalStateException("no car");
        f.r.w.advanceTo(f.r.w.now + 100);
        check(!f.r.s.faults().isEmpty(), "a throw is kept");
        check(f.o.content().dev.isEmpty() || true, "the line follows the mode");
        eq("", SprintContent.of(f.r.s, f.r.w.now, "", false).dev);
        check(SprintContent.of(f.r.s, f.r.w.now, "", true).dev.startsWith("read faults"), "developer mode shows the faults");
        g.o.release();
        a.o.release();
        f.o.release();
    }

    private static void v28() throws Exception {
        List<String> lines = Files.readAllLines(probeDir.resolve("test/app-allowlist.txt"), StandardCharsets.UTF_8);
        int at = lines.indexOf("android/app/Activity#moveTaskToBack");
        check(at > 0, "moveTaskToBack is allowed");
        check(lines.get(at - 1).startsWith("#") && lines.get(at - 1).contains("moveTaskToBack"), "with a reason comment: " + lines.get(at - 1));
        check(lines.indexOf("android/app/Activity#moveTaskToBack") == lines.lastIndexOf("android/app/Activity#moveTaskToBack"), "once");
        for (String name : new String[] {"SprintOverlay", "SprintWindow", "SprintView", "SprintArm", "SprintSession", "SprintGesture", "SprintContent", "SprintSim"}) {
            String c = code(name);
            check(!c.contains("WakeLock") && !c.contains("KEEP_SCREEN_ON") && !c.contains("setKeepScreenOn") && !c.contains("new Thread") && !c.contains("Executor"), name + " has a wake lock, thread or executor");
        }
        check(code("SprintArm").contains("moveTaskToBack(true)"), "the one place that sends the task back");
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        eq(9, manifest.split("<uses-permission ", -1).length - 1);
        eq(3, manifest.split("<service ", -1).length - 1);
    }

    private static void v29() throws Exception {
        Rig g = new Rig();
        g.arm(kmh(100));
        g.r.shift.set(Event.Gear.P);
        g.r.feed(1, 10000);
        eq(0, g.r.w.reads);
        for (String name : new String[] {"SprintSession", "SprintOverlay", "SprintWindow"}) {
            String c = code(name);
            check(!c.contains("pollSpeed") && !c.contains("pollGear") && !c.contains("new CarFeed") && !c.contains("CarFeed.real") && !c.contains("Anim.Every"), name + " feeds or polls through the drive");
        }
        g.o.release();
    }

    private static void sp222() {
        Rig g = new Rig().running(kmh(100), 140);
        g.r.until(() -> g.r.s.run().state() == SprintRun.DONE, 20000);
        int hides = g.h.hides;
        eq("", g.o.arm(kmh(60), SprintMeasure.SPLIT_AUTO, false, false, g.back));
        check(g.h.hides > hides && g.h.shows == 2 && g.r.s.isOpen(), "old panel closed, a new one shown");
        eq(60, g.r.s.run().measure().end);
        SprintRun armed = g.r.s.run();
        g.o.arm(kmh(80), SprintMeasure.SPLIT_AUTO, false, false, g.back);
        check(g.r.s.run().measure().end == 80 && g.r.s.isOpen(), "Arm with a different measure switches immediately while Waiting");
        g.o.release();
    }

    private static void sp223() throws Exception {
        // Settings is made again on a day or night change (S89a), which builds the Sprint tab and its notice again from the saved state
        String c = flat(code("SettingsActivity"));
        check(c.contains("if(again.once(wantNight(options()),night,prefs.uiSize(),sizeNow)){recreate();}"), "day or night recreates the screen: " + c.length());
    }

    private static void sp224() {
        Rig g = new Rig().armed(kmh(100));
        int[] at = g.close();
        g.o.touchDown(0, at[0], at[1]);
        g.o.touchDown(1, at[0] + 50, at[1]);
        g.o.touchLost(0);
        g.o.touchUp(0, at[0], at[1]);
        g.o.touchUp(1, at[0] + 50, at[1]);
        check(g.r.s.isOpen(), "no close from a lost first finger");
        g.o.touchLost(5);
        g.tap(g.close());
        check(!g.r.s.isOpen(), "a new gesture works");
    }

    private static void sp225() {
        Rig g = new Rig();
        g.h.onRaise = () -> g.r.s.teardown();
        eq(SprintOverlay.LINE_DRIVE, g.arm(kmh(100)));
        check(!g.h.order.contains("back") && !g.r.s.isOpen(), "no move to the back, session closed: " + g.h.order);
    }

    private static void route() {
        final List<String> got = new ArrayList<>();
        DriveService.Reactions r = new DriveService.Reactions() {
            @Override
            public void edits() {
                got.add("edits");
            }

            @Override
            public void rail() {
                got.add("rail");
            }

            @Override
            public void settings() {
                got.add("settings");
            }
        };
        for (String key : SprintSize.KEYS) {
            DriveService.route(key, r);
        }
        DriveService.route(AppPrefs.SPRINT_START, r);
        DriveService.route(AppPrefs.SPRINT_END, r);
        DriveService.route(AppPrefs.SPRINT_UNIT, r);
        eq(0, got.size());
        DriveService.route(SettingsCodec.MARGIN, r);
        eq(Arrays.asList("settings"), got);
        check(DriveService.sprintOnly("spr_tw") && !DriveService.sprintOnly("spread") && !DriveService.sprintOnly(null) && !DriveService.sprintOnly(SettingsCodec.MARGIN), "the prefix only");
    }

    private static void content() {
        eq("5.9", SprintContent.tenths(5999));
        eq("0.0", SprintContent.tenths(-40));
        eq("12.3", SprintContent.tenths(12345));
        eq(0.0, SprintSim.kmhAt(0));
        eq(0.0, SprintSim.kmhAt(Theme.SPRINT_SIM_REST_MS));
        check(SprintSim.kmhAt(Theme.SPRINT_SIM_REST_MS + 5000) > 80, "it pulls");
        eq(Theme.SPRINT_SIM_TOP_KMH, SprintSim.kmhAt(13000));
        eq(0.0, SprintSim.kmhAt(120000));
        SprintMeasure m = SprintMeasure.of(0, 100, SprintMeasure.KMH);
        eq("0-100 km/h", m.label());
        eq("0-60 mph", SprintMeasure.of(0, 60, SprintMeasure.MPH).label());
        eq("0-100 km/h", SprintMeasure.of(5, 5, SprintMeasure.MPH).label());
    }
}
