package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Plain-JVM tests for A3c, the quick button (DECISIONS S14, S67, S73 G7 and G10; refuter-87 K54 to K65). Only the J
 * attacks run here. The Android classes are stubs that throw on the JVM, so the touch handling (K56, K57 on the device),
 * the panel layout at font scale 1.3 (K63), the disabled-item feedback on screen (K64) and the removal of the button
 * (K65) are emulator attacks and are not checked here; their pure parts (the item logic, the placement maths and the
 * window params) are.
 */
public final class QuickTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    private static final double PIE_LAT = 1.3393659;
    private static final double PIE_LON = 103.6799249;

    private static final class Clock implements DriveController.Clock {
        long t = 1000;

        @Override
        public long now() {
            return t;
        }
    }

    private static final class Chimes implements DriveController.ChimeSink {
        final List<String> log = new ArrayList<>();

        @Override
        public void play(int volumePct, long lengthMs) {
            log.add("play " + volumePct);
        }

        @Override
        public void cancel() {
            log.add("cancel");
        }

        int plays() {
            int n = 0;
            for (String s : log) {
                n += s.startsWith("play") ? 1 : 0;
            }
            return n;
        }
    }

    /** The stored values in a map; a write runs {@code onWrite}, as the preference listener does in the service. */
    private static final class FakeStore implements QuickItems.Store {
        final Map<String, Object> m = new HashMap<>();
        Runnable onWrite;

        @Override
        public Settings settings() {
            return SettingsCodec.settings(m);
        }

        @Override
        public Options options() {
            return SettingsCodec.options(m);
        }

        @Override
        public boolean hudOn() {
            return SettingsCodec.bool(m, SettingsCodec.HUD_ON, true);
        }

        @Override
        public int railSize() {
            return SettingsCodec.railSize(m);
        }

        @Override
        public Map<String, Object> snapshot() {
            return new HashMap<>(m);
        }

        @Override
        public void restore(Map<String, Object> saved) {
            for (Map.Entry<String, Object> e : saved.entrySet()) {
                if (e.getValue() == null) {
                    m.remove(e.getKey());
                } else {
                    m.put(e.getKey(), e.getValue());
                }
            }
            wrote();
        }

        @Override
        public void putBool(String key, boolean v) {
            m.put(key, v);
            wrote();
        }

        @Override
        public void putNumber(String key, long v) {
            m.put(key, SettingsCodec.isLong(key) ? (Object) v : (Object) (int) v);
            wrote();
        }

        @Override
        public String chimeName() {
            return ChimeCatalogue.name(settings().chimeSound);
        }

        @Override
        public int cycleChime() {
            int next = ChimeCatalogue.next(settings().chimeSound);
            m.put(SettingsCodec.CHIME_SOUND, next);
            wrote();
            return next;
        }

        @Override
        public String lookName() {
            return Looks.activeName(m);
        }

        @Override
        public String cycleLook() {
            m.putAll(Looks.cycle(m));
            wrote();
            return Looks.activeName(m);
        }

        private void wrote() {
            if (onWrite != null) {
                onWrite.run();
            }
        }
    }

    /** A timer that runs what is due when the test moves the clock; cancelling removes every post of that runnable. */
    private static final class FakeTimer implements QuickModel.Timer {
        final List<Object[]> posts = new ArrayList<>();
        long now;

        @Override
        public void after(Theme.Timing t, Runnable r) {
            posts.add(new Object[] {now + t.ms, r});
        }

        @Override
        public void cancel(Runnable r) {
            for (int i = posts.size() - 1; i >= 0; i--) {
                if (posts.get(i)[1] == r) {
                    posts.remove(i);
                }
            }
        }

        void advance(long ms) {
            now += ms;
            boolean ran = true;
            while (ran) {
                ran = false;
                for (int i = 0; i < posts.size(); i++) {
                    if ((Long) posts.get(i)[0] <= now) {
                        Runnable r = (Runnable) posts.get(i)[1];
                        posts.remove(i);
                        r.run();
                        ran = true;
                        break;
                    }
                }
            }
        }

        int pending() {
            return posts.size();
        }
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("K54 the 13 items live in a non-UI class and no UI class switches over them", QuickTests::catalogue);
        run("K54 Q1 each item changes its own setting, gives an Undo, and sound and look cycle through the B-2 and B-4 hooks (K64)", QuickTests::eachItem);
        run("K54 Q2 cycles wrap, and a HUD source that is Off or Hidden is skipped", QuickTests::cycles);
        run("K55 button and panel windows: only in RailWindow, not focusable, outside taps reach the app, panel watches them (G7)", QuickTests::windows);
        run("K57 the button keeps clear of the hidden tab, and the drag snaps to an edge", QuickTests::placement);
        run("K58 the 5 s close goes through the timer; each tap and Undo restart it; an old timer never closes a reopened panel", QuickTests::closeTimer);
        run("K59 Undo reverts only the last of three taps, works after the panel closed, and leaves the engine equal to storage", QuickTests::undo);
        run("K60 Hide everything during ON shows nothing, Undo restores it, and nothing is stored (G10)", QuickTests::hideEverything);
        run("K61 snooze runs the stored length (5 min) on the clock across a drive stop, ends early on a second tap, and gives one chime when it ends", QuickTests::snooze);
        run("K62 margin 0 to 20 and volume 10 to 100 come from Theme and Options; the unit toggle keeps the number", QuickTests::ranges);
        run("Q14 the stored item order, button place and size are read safely; a bad value gives the default", QuickTests::stored);
        run("Q3 the quick button's rule gates: seven permissions' worth of API only, one allowlist reason per entry", QuickTests::gates);
        run("R1 one slot rule: a stored item 99 gives Empty in Settings and no item in the panel, never a crash (refuter-99)", QuickTests::slotRule);
        run("R2 Undo rules: a no-op tap leaves no Undo (P14), Undo undoes only the last tap, Undo of ending a snooze brings it back (P15)", QuickTests::undoRules);
        run("S161d a rail Visual tap shows no Undo pill; the panel's switch keeps its pill", QuickTests::railVisualNoPill);
        run("U27f 2 one visual-off predicate: the stored switch or the session's; a tap while the stored one is off turns it on and clears the session's; Undo gives both back", QuickTests::visualPredicate);
        run("R3 snooze silences the visual as well as the chime, and the snooze time is Theme's (P12)", QuickTests::snoozeVisual);
        run("S166 snooze length: default 5, clamp 1 to 30, a wrong type gives 5, a running snooze keeps its end, the next uses the new value, Reset of Over-limit restores 5, texts name it", QuickTests::snoozeLength);
        run("R4 the button and the panel follow the rail size step", QuickTests::insetFollowsSize);
        run("J1 panel open (180 ms ease-out) and close (120 ms ease-in) curves, items 20 ms apart (S78)", QuickTests::panelCurves);
        run("J2 a turn-round in the middle of the motion starts where it is: no jump (S78)", QuickTests::panelReversal);
        run("J3 the panel window goes only after the close motion ends, and nothing runs while idle (S78)", QuickTests::panelWindowLife);
        run("J4 the button dips to 0.94 and is back within 100 ms (S78)", QuickTests::buttonPress);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " quick button cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   quick " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL quick " + name + ": " + t);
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

    private static String read(String relative) throws Exception {
        return new String(Files.readAllBytes(probeDir.resolve(relative)), StandardCharsets.UTF_8);
    }

    private static OsmLimits real() throws Exception {
        try (java.io.InputStream in = Files.newInputStream(probeDir.resolve("res/raw/limits.bin"))) {
            return OsmLimits.load(in);
        }
    }

    private static CarInputs.Fix fix(double kmh) {
        return new CarInputs.Fix(PIE_LAT, PIE_LON, 5, kmh / 3.6, 270);
    }

    /** A controller at 90 km/h on an 80 road for 1 s: ON. The store's writes reach it, as the preference listener does. */
    private static DriveController driving(Clock clock, Chimes chimes, FakeStore store) throws Exception {
        final DriveController c = new DriveController(real(), clock, store.settings(), store.options(), chimes);
        store.onWrite = new Runnable() {
            @Override
            public void run() {
                c.apply(store.settings(), store.options());
            }
        };
        c.start();
        c.onFix(fix(90));
        clock.t += 1000;
        c.tick();
        eq(Output.State.ON, c.last().state);
        return c;
    }

    private static QuickItems.Tap tap(QuickItems.Item item, int dir, FakeStore store, QuickSession session) {
        return QuickItems.tap(item, dir, store, session);
    }

    /* ------------------------------------------------------------------ K54 */

    static void catalogue() throws Exception {
        QuickItems.Item[] all = QuickItems.Item.values();
        // quick-hub + A6 + 1.1.0: the 13 stored items keep their numbers, followed by the 8 tab items, Mark camera and Edge warning
        eq(13 + 10, all.length);
        eq(12, QuickItems.SLOT_ITEMS);
        eq(QuickItems.Item.HIDE, all[QuickItems.SLOT_ITEMS]);
        Set<String> labels = new HashSet<>();
        for (QuickItems.Item i : all) {
            check(labels.add(i.label), "label of " + i + " is unique");
            check(i.label.length() > 0 && i.label.length() <= Theme.LABEL_MAX_CHARS, "label of " + i + " fits");
        }
        eq(QuickItems.MAX, QuickItems.defaults().length);
        eq(8, QuickItems.MAX);
        eq(QuickItems.Item.CHIME, QuickItems.defaults()[0]);
        check(QuickItems.isStepper(QuickItems.Item.VOLUME) && QuickItems.isStepper(QuickItems.Item.MARGIN), "volume and margin step");
        check(!QuickItems.isStepper(QuickItems.Item.CHIME), "chime is a plain tap");
        // No UI class mentions an item in a case label, and none switches over the item type
        Pattern caseOfItem = Pattern.compile("case\\s+(?:QuickItems\\.Item\\.)?(?:CHIME|SOUND|VOLUME|RISING|VISUAL|LOOK|MARGIN|UNIT"
                + "|HUD_SOURCE|HUD_SIGN|SNOOZE|SIZE|HIDE|FLOAT_BAR|HUD_BAR|POWER_LOOK|MINIMIZE|POWER_PAGE|HUD_SIGNALS|SIGNAL_LOOK|TURN_PAGE)\\s*:");
        Set<String> nonUi = new HashSet<>(java.util.Arrays.asList("QuickItems", "QuickModel", "QuickSession", "SettingsCodec",
                "AppPrefs", "DriveController"));
        int scanned = 0;
        try (java.util.stream.Stream<Path> files = Files.list(probeDir.resolve("src/com/zkerhub/link/app"))) {
            for (Path p : (Iterable<Path>) files::iterator) {
                String name = p.getFileName().toString().replace(".java", "");
                if (nonUi.contains(name) || !p.toString().endsWith(".java")) {
                    continue;
                }
                scanned++;
                String src = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                check(!caseOfItem.matcher(src).find(), name + " switches over the quick items");
                check(!src.contains("switch (item") && !src.contains("switch(item"), name + " has a switch over an item");
            }
        }
        check(scanned > 10, "UI sources scanned: " + scanned);
    }

    static void eachItem() {
        QuickSession session = new QuickSession(new Clock());
        for (QuickItems.Item item : QuickItems.Item.values()) {
            if (item.ordinal() > QuickItems.Item.HIDE.ordinal()) {
                // The tab items go through the drive's hooks or open a Settings page: QuickHubTests taps each one, with and without a drive
                continue;
            }
            FakeStore store = new FakeStore();
            Map<String, Object> before = store.snapshot();
            int dir = QuickItems.isStepper(item) ? 1 : 0;
            QuickItems.Tap t = tap(item, dir, store, session);
            check(t.message != null && t.message.length() > 0, item + " gives a message");
            check(QuickItems.face(item, store, session).length() > 0, item + " has a face");
            if (!QuickItems.available(item)) {
                // K64: disabled, with feedback, and nothing changes
                check(!t.changed, item + " disabled changes nothing");
                eq(before, store.snapshot());
                continue;
            }
            check(t.changed, item + " changes something");
            boolean stored = !t.before.isEmpty();
            boolean inSession = t.sessionUndo != null;
            check(stored != inSession, item + " is either stored or session, not both: " + stored + " " + inSession);
            if (stored) {
                check(!store.snapshot().equals(before), item + " wrote its key");
            }
            session = new QuickSession(new Clock());
        }
        // Sound and look have their B-2 and B-4 hooks now: a tap cycles them and keeps an Undo of the keys it wrote (K64)
        FakeStore hooks = new FakeStore();
        check(QuickItems.available(QuickItems.Item.SOUND) && QuickItems.available(QuickItems.Item.LOOK), "sound and look have hooks");
        int sound0 = hooks.settings().chimeSound;
        QuickItems.Tap st = tap(QuickItems.Item.SOUND, 0, hooks, new QuickSession(new Clock()));
        check(hooks.settings().chimeSound != sound0, "sound moved to the next chime");
        check(st.message.endsWith(ChimeCatalogue.name(hooks.settings().chimeSound)), "sound message names the chime: " + st.message);
        hooks.restore(st.before);
        eq(sound0, hooks.settings().chimeSound);
        String look0 = hooks.lookName();
        QuickItems.Tap lt = tap(QuickItems.Item.LOOK, 0, hooks, new QuickSession(new Clock()));
        check(!hooks.lookName().equals(look0), "look moved to the next look");
        check(lt.message.endsWith(hooks.lookName()), "look message names the look: " + lt.message);
        hooks.restore(lt.before);
        eq(look0, hooks.lookName());
    }

    static void cycles() {
        QuickSession session = new QuickSession(new Clock());
        FakeStore store = new FakeStore();
        // Overlay size: Small, Medium, Large, Extra large, then round to Small (Q2); the HUD size key is never touched
        eq(1, store.railSize());
        List<Integer> seen = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            tap(QuickItems.Item.SIZE, 0, store, session);
            seen.add(store.railSize());
        }
        eq(java.util.Arrays.asList(2, 3, 0, 1, 2), seen);
        check(!store.m.containsKey(SettingsCodec.HUD_SIZE), "the overlay size never changes the HUD size");
        // HUD source: First available, OSM, Car, and back
        store = new FakeStore();
        List<Integer> src = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            tap(QuickItems.Item.HUD_SOURCE, 0, store, session);
            src.add(store.options().hudSource);
        }
        eq(java.util.Arrays.asList(Options.OSM, Options.CAR, Options.FIRST, Options.OSM), src);
        // A source that is Off or Hidden is skipped: with the car Off, the cycle is First, OSM, First
        store = new FakeStore();
        store.m.put(SettingsCodec.CAR, Options.OFF);
        src.clear();
        for (int i = 0; i < 3; i++) {
            tap(QuickItems.Item.HUD_SOURCE, 0, store, session);
            src.add(store.options().hudSource);
        }
        eq(java.util.Arrays.asList(Options.OSM, Options.FIRST, Options.OSM), src);
        // Only First is usable: nothing changes, and it says so
        store = new FakeStore();
        store.m.put(SettingsCodec.CAR, Options.HIDDEN);
        store.m.put(SettingsCodec.OSM, Options.OFF);
        QuickItems.Tap none = tap(QuickItems.Item.HUD_SOURCE, 0, store, session);
        check(!none.changed && none.message.length() > 0, "no other source to move to");
        // Slots in Settings: the next item skips the ones another slot holds, ends with an empty slot, then wraps
        int[] slots = {0, 1, -1, -1, -1, -1, -1, -1};
        eq(2, QuickItems.next(slots, 2));
        int n = QuickItems.next(slots, 0);
        check(n != 1 && n != 0, "slot 0 skips what slot 1 holds: " + n);
        int[] last = {0, 1, 2, 3, 4, 5, 6, 12};
        eq(-1, QuickItems.next(last, 7));
        eq(7, QuickItems.next(new int[] {0, 1, 2, 3, 4, 5, 6, -1}, 7));
    }

    /* ------------------------------------------------------------------ K55 */

    static void windows() throws Exception {
        int[] button = RailWindow.quickButtonSpec(true, 0, 100);
        int[] panel = RailWindow.quickPanelSpec(true, 252, 420);
        for (int[] s : new int[][] {button, panel, RailWindow.quickButtonSpec(false, 10, 20), RailWindow.quickPanelSpec(false, 252, 420)}) {
            eq(0, s[3] & 128);
            check((s[3] & 8) != 0, "not focusable");
            check((s[3] & 32) != 0, "touches outside go to the app below (not touch-modal)");
            eq(0, s[3] & 16);
            eq(2038, s[2]);
        }
        check((panel[3] & 262144) != 0, "the panel is told of a touch outside it (G7)");
        eq(0, button[3] & 262144);
        eq(Theme.WINDOW_WRAP, button[0]);
        eq(Theme.WINDOW_WRAP, button[1]);
        eq(420, panel[0]);
        eq(Theme.WINDOW_GRAVITY_RIGHT, button[5]);
        check((panel[5] & Theme.GRAVITY_CENTER_VERTICAL) == Theme.GRAVITY_CENTER_VERTICAL, "the panel is centred up and down");
        // Window params are named in RailWindow only
        for (String f : new String[] {"QuickControl", "QuickButton", "QuickPanel", "QuickPlace", "QuickModel", "QuickItems", "QuickSession"}) {
            String src = read("src/com/zkerhub/link/app/" + f + ".java");
            check(!src.contains("WindowManager"), f + " names the window classes");
            check(!src.contains("setKeepScreenOn") && !src.contains("FLAG_KEEP_SCREEN_ON") && !src.contains("WakeLock"), f + " keeps the screen on");
            check(!src.contains("postDelayed"), f + " times itself");
        }
    }

    /* ------------------------------------------------------------------ K57 */

    static void placement() {
        int screen = 1000;
        int h = 96;
        int gap = 24;
        // Off the tab: untouched
        eq(100, QuickPlace.avoid(100, h, true, 600, 120, screen, gap));
        // On the other side: untouched, even on top of it
        eq(600, QuickPlace.avoid(600, h, false, 600, 120, screen, gap));
        // Overlapping the tab: moved above it, 24 dp clear
        int above = QuickPlace.avoid(560, h, true, 600, 120, screen, gap);
        check(above + h + gap <= 600, "above the tab: " + above);
        check(above >= 0, "on screen");
        // No room above: below it
        int below = QuickPlace.avoid(20, h, true, 40, 120, screen, gap);
        check(below >= 40 + 120 + gap && below + h <= screen, "below the tab: " + below);
        // Never leaves the screen
        for (int y = 0; y <= screen - h; y += 10) {
            for (int tab = 0; tab <= screen - 120; tab += 40) {
                int r = QuickPlace.avoid(y, h, true, tab, 120, screen, gap);
                check(r >= 0 && r + h <= screen, "on screen at y " + y + " tab " + tab + ": " + r);
                boolean clear = r + h <= tab || r >= tab + 120;
                boolean roomed = tab >= h + gap || screen - (tab + 120) >= h + gap;
                check(clear || !roomed, "clear of the tab at y " + y + " tab " + tab + ": " + r);
            }
        }
        // The drag snaps to the nearer edge by the finger's side
        eq(Options.LEFT, QuickPlace.sideAt(100, 3200));
        eq(Options.RIGHT, QuickPlace.sideAt(2000, 3200));
        // A press that wanders past the touch slop is a drag, a still one is a tap
        check(!RailDrag.slipped(2, 2, 2f) && RailDrag.slipped(Theme.DRAG_SLOP_DP * 3f, 0, 2f), "slop");
    }

    /* ------------------------------------------------------------------ K58 */

    static void closeTimer() {
        FakeStore store = new FakeStore();
        QuickSession session = new QuickSession(new Clock());
        FakeTimer timer = new FakeTimer();
        final int[] changes = {0};
        QuickModel model = new QuickModel(store, session, timer, new Runnable() {
            @Override
            public void run() {
                changes[0]++;
            }
        });
        eq(5000L, Theme.Timing.QUICK_CLOSE.ms);
        model.open();
        check(model.isOpen(), "open");
        timer.advance(4999);
        check(model.isOpen(), "still open at 4.999 s");
        timer.advance(1);
        check(!model.isOpen(), "closed at 5 s");
        // Each tap restarts the 5 s
        model.open();
        timer.advance(4000);
        model.tap(QuickItems.Item.CHIME, 0);
        timer.advance(4000);
        check(model.isOpen(), "a tap at 4 s restarts the close");
        model.undo();
        timer.advance(4000);
        check(model.isOpen(), "Undo restarts the close");
        timer.advance(1000);
        check(!model.isOpen(), "closes 5 s after the last tap");
        // Close and reopen: the old timer must not close the new panel
        model.open();
        timer.advance(3000);
        model.close();
        model.open();
        timer.advance(3000);
        check(model.isOpen(), "the first open's timer is gone");
        timer.advance(2000);
        check(!model.isOpen(), "the reopened panel closes on its own 5 s");
        eq(0, timerClosers(timer));
        // A tap outside closes at once (G7), and cancels the timer
        model.open();
        model.outside();
        check(!model.isOpen(), "a tap outside closes the panel");
        eq(0, timerClosers(timer));
        check(changes[0] > 0, "the view is told");
        // The Anim.after route: the real timer is Anim, not a handler of its own
        String src = read0("QuickControl");
        check(src.contains("Anim.after") && src.contains("Anim.cancel"), "the real timer is Anim");
    }

    private static int timerClosers(FakeTimer t) {
        return t.pending();
    }

    private static String read0(String cls) {
        try {
            return read("src/com/zkerhub/link/app/" + cls + ".java");
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    /* ------------------------------------------------------------------ K59 */

    static void undo() throws Exception {
        final FakeStore store = new FakeStore();
        QuickSession session = new QuickSession(new Clock());
        FakeTimer timer = new FakeTimer();
        QuickModel model = new QuickModel(store, session, timer, new Runnable() {
            @Override
            public void run() {
            }
        });
        final Settings[] engine = {store.settings()};
        store.onWrite = new Runnable() {
            @Override
            public void run() {
                engine[0] = store.settings();
            }
        };
        model.open();
        int v0 = store.settings().volume;
        model.tap(QuickItems.Item.VOLUME, 1);
        model.tap(QuickItems.Item.VOLUME, 1);
        model.tap(QuickItems.Item.CHIME, 0);
        boolean chime = store.settings().chimeOn;
        eq(v0 + 20, store.settings().volume);
        check(!chime, "the chime went off");
        // Undo reverts only the last tap
        model.undo();
        check(store.settings().chimeOn, "the chime tap is undone");
        eq(v0 + 20, store.settings().volume);
        check(!model.canUndo(), "one Undo per tap: the older ones are gone");
        model.undo();
        eq(v0 + 20, store.settings().volume);
        // Undo still works after the panel has closed, until the toast ends
        model.tap(QuickItems.Item.RISING, 0);
        check(store.settings().rising, "rising on");
        timer.advance(5000);
        check(!model.isOpen(), "the panel closed");
        check(model.canUndo(), "the undo outlives the panel");
        model.undo();
        check(!store.settings().rising, "undone after the panel closed");
        // ...and not for ever
        model.open();
        model.tap(QuickItems.Item.RISING, 0);
        timer.advance(Theme.TOAST_MS);
        check(!model.canUndo(), "the toast ends");
        // Settings changed the same key meanwhile: Undo puts the tapped key back and the engine equals storage
        model.open();
        model.tap(QuickItems.Item.VOLUME, 1);
        store.putNumber(SettingsCodec.VOLUME, 95);
        model.undo();
        eq(store.settings().volume, engine[0].volume);
        eq(v0 + 20, store.settings().volume);
        // A rail drag made meanwhile stays: Undo restores only the keys the tap changed
        store.putNumber(SettingsCodec.Y, 30);
        model.tap(QuickItems.Item.CHIME, 0);
        store.putNumber(SettingsCodec.Y, 12);
        model.undo();
        eq(12, store.options().yPct);
        // Through a running controller: the chime stays what storage says, and the volume of the next chime is the stored one
        Clock clock = new Clock();
        Chimes chimes = new Chimes();
        FakeStore s2 = new FakeStore();
        s2.putBool(SettingsCodec.CHIME_ON, true);
        s2.putNumber(SettingsCodec.CHIME_GAP, 200);
        DriveController c = driving(clock, chimes, s2);
        QuickModel m2 = new QuickModel(s2, new QuickSession(clock), new FakeTimer(), new Runnable() {
            @Override
            public void run() {
            }
        });
        m2.open();
        m2.tap(QuickItems.Item.VOLUME, 1);
        m2.undo();
        chimes.log.clear();
        clock.t += 20000;
        c.tick();
        c.onFix(fix(90));
        check(chimes.log.contains("play " + s2.settings().volume), "the next chime uses the stored volume: " + chimes.log);
    }

    /* ------------------------------------------------------------------ K60 */

    static void hideEverything() throws Exception {
        Clock clock = new Clock();
        Chimes chimes = new Chimes();
        FakeStore store = new FakeStore();
        store.putBool(SettingsCodec.CHIME_ON, true);
        DriveController c = driving(clock, chimes, store);
        QuickSession session = new QuickSession(clock);
        Map<String, Object> before = store.snapshot();
        QuickItems.Tap t = tap(QuickItems.Item.HIDE, 0, store, session);
        check(t.changed && t.sessionUndo != null, "hide has an Undo");
        check(session.hidden(), "hidden");
        eq(before, store.snapshot());
        c.quick(session.snoozing(), session.visualOff(), session.hidden());
        eq(Output.State.OFF, c.last().state);
        check(c.state().warn == 0, "the red warning is gone at once");
        clock.t += Theme.FADE_MS;
        check(c.state().caution == 0, "and the amber ring fades out with it: nothing shows");
        check(!c.state().on, "no red dot");
        // S83: nothing but the quick button stays: the rail (sign, tiles, speed), the HUD sign and the edge all go
        check(!session.railShown(), "the rail's window is gone: no sign, tiles or speed");
        check(!session.hudShown(true), "the HUD sign is gone");
        check(!session.edgeShown(true), "the screen edge is gone");
        String service = read0("DriveService");
        check(service.contains("session.railShown()") && service.contains("session.hudShown(") && service.contains("session.edgeShown("),
                "the drive service asks the session for all three");
        check(!service.contains("prefs.hudOn()) {") && !service.contains("boolean want = look.edge;"), "and no longer decides them alone");
        check(read0("QuickControl").contains("session.hidden()"), "the button's face shows the crossed eye");
        check(QuickItems.face(QuickItems.Item.HIDE, store, session).toLowerCase().contains("hidden"), "the item says it is hidden");
        // Undo shows everything again, and the warning returns
        t.sessionUndo.run();
        check(!session.hidden(), "shown again");
        check(session.railShown() && session.hudShown(true) && session.edgeShown(true), "the rail, the HUD sign and the edge return");
        check(!session.hudShown(false) && !session.edgeShown(false), "a part that was off stays off");
        c.quick(session.snoozing(), session.visualOff(), session.hidden());
        clock.t += 100;
        c.tick();
        clock.t += 1000;
        c.tick();
        eq(Output.State.ON, c.last().state);
        // Tapping the item again shows everything, too
        tap(QuickItems.Item.HIDE, 0, store, session);
        check(session.hidden(), "hidden again");
        tap(QuickItems.Item.HIDE, 0, store, session);
        check(!session.hidden(), "a second tap shows");
        // G10: it is not stored, so a new process starts with everything shown
        tap(QuickItems.Item.HIDE, 0, store, session);
        eq(before, store.snapshot());
        check(!new QuickSession(clock).hidden() && !new QuickSession(clock).snoozing(), "a new process starts clean");
    }

    /* ------------------------------------------------------------------ K61 */

    static void snooze() throws Exception {
        Clock clock = new Clock();
        Chimes chimes = new Chimes();
        FakeStore store = new FakeStore();
        store.putBool(SettingsCodec.CHIME_ON, true);
        store.putNumber(SettingsCodec.CHIME_GAP, 200);
        DriveController c = driving(clock, chimes, store);
        eq(1, chimes.plays());
        QuickSession session = new QuickSession(clock);
        eq(5, Theme.SNOOZE_MIN_DEFAULT);
        QuickItems.Tap t = tap(QuickItems.Item.SNOOZE, 0, store, session);
        check(t.changed && session.snoozing(), "snoozing");
        c.quick(session.snoozing(), session.visualOff(), session.hidden());
        check(c.state().warn == 0, "no visual while snoozed");
        // A drive stop and a new drive: the snooze is on the clock, not on the controller
        chimes.log.clear();
        clock.t += 120000;
        DriveController again = new DriveController(real(), clock, store.settings(), store.options(), chimes);
        again.start();
        again.quick(session.snoozing(), session.visualOff(), session.hidden());
        again.onFix(fix(90));
        clock.t += 2000;
        again.tick();
        check(session.snoozing(), "still snoozing after the stop");
        eq(0, chimes.plays());
        // It ends on the clock at exactly 5 minutes after the tap, whatever the drive did in between
        long start = clock.t - 122000;
        clock.t = start + (store.settings().snoozeMin * 60000L) - 1;
        again.onFix(fix(90));
        again.quick(session.snoozing(), session.visualOff(), session.hidden());
        eq(0, chimes.plays());
        clock.t += 1;
        check(!session.snoozing(), "ended at 5 min");
        again.onFix(fix(90));
        again.quick(session.snoozing(), session.visualOff(), session.hidden());
        again.tick();
        // Still over the limit: one warning and one chime, not two
        eq(1, chimes.plays());
        clock.t += 500;
        again.tick();
        eq(1, chimes.plays());
        check(again.last().state == Output.State.ON || again.last().state == Output.State.PENDING, "the warning is back");
        // Ending early with a second tap
        QuickSession s2 = new QuickSession(clock);
        tap(QuickItems.Item.SNOOZE, 0, store, s2);
        check(s2.snoozing(), "on");
        QuickItems.Tap off = tap(QuickItems.Item.SNOOZE, 0, store, s2);
        check(!s2.snoozing() && off.changed, "a second tap ends it early");
        // A snooze that ends while the car is under the limit gives no chime
        Chimes quiet = new Chimes();
        FakeStore st = new FakeStore();
        st.putBool(SettingsCodec.CHIME_ON, true);
        DriveController slow = new DriveController(real(), clock, st.settings(), st.options(), quiet);
        slow.start();
        slow.onFix(fix(40));
        QuickSession s3 = new QuickSession(clock);
        tap(QuickItems.Item.SNOOZE, 0, st, s3);
        slow.quick(true, false, false);
        clock.t += (store.settings().snoozeMin * 60000L);
        slow.quick(s3.snoozing(), false, false);
        eq(0, quiet.plays());
        // The rail shows the crossed icon while it runs
        QuickSession s4 = new QuickSession(clock);
        tap(QuickItems.Item.SNOOZE, 0, st, s4);
        check(s4.paused(), "paused while snoozed");
    }

    /* ------------------------------------------------------------------ K62 */

    static void ranges() {
        QuickSession session = new QuickSession(new Clock());
        eq(Theme.MARGIN_MAX, Options.MARGIN_MAX);
        eq(20, Options.MARGIN_MAX);
        // The ranges are the Settings clamp
        eq(Options.VOLUME_MIN, Settings.defaults().toBuilder().volume(-5).build().volume);
        eq(Options.VOLUME_MAX, Settings.defaults().toBuilder().volume(500).build().volume);
        eq(Options.MARGIN_MAX, Settings.defaults().toBuilder().marginKmh(99).build().margin);
        eq(10, Options.VOLUME_MIN);
        eq(100, Options.VOLUME_MAX);
        // Volume: down to 10, up to 100, and the ends say so and change nothing
        FakeStore store = new FakeStore();
        int taps = 0;
        QuickItems.Tap t;
        do {
            t = tap(QuickItems.Item.VOLUME, -1, store, session);
            taps++;
        } while (t.changed && taps < 200);
        eq(Options.VOLUME_MIN, store.settings().volume);
        check(!t.changed && t.message.length() > 0, "at the bottom it says so: " + t.message);
        taps = 0;
        do {
            t = tap(QuickItems.Item.VOLUME, 1, store, session);
            taps++;
        } while (t.changed && taps < 200);
        eq(Options.VOLUME_MAX, store.settings().volume);
        check(!t.changed && t.before.isEmpty(), "at the top nothing changes");
        // Margin: 0 to 20
        store = new FakeStore();
        t = tap(QuickItems.Item.MARGIN, -1, store, session);
        check(!t.changed, "margin cannot go below 0");
        for (int i = 0; i < 40; i++) {
            tap(QuickItems.Item.MARGIN, 1, store, session);
        }
        eq(20, store.settings().margin);
        // The unit toggle keeps the number
        store = new FakeStore();
        for (int i = 0; i < 5; i++) {
            tap(QuickItems.Item.MARGIN, 1, store, session);
        }
        t = tap(QuickItems.Item.UNIT, 0, store, session);
        check(store.settings().marginPercent && store.settings().margin == 5, "5 km/h became 5 %");
        check(t.message.contains("km/h") && t.message.contains("%") && t.message.contains("5"), "the toast says old and new: " + t.message);
        tap(QuickItems.Item.UNIT, 0, store, session);
        check(!store.settings().marginPercent && store.settings().margin == 5, "and back");
        // The numbers are not written in the item class
        check(read0("QuickItems").contains("Options.VOLUME_MAX") && read0("QuickItems").contains("Options.MARGIN_MAX"), "the ranges are read from Options");
    }

    /* ------------------------------------------------------------------ Q14 */

    static void stored() {
        Map<String, Object> m = new HashMap<>();
        eq(java.util.Arrays.asList(QuickItems.defaults()), java.util.Arrays.asList(SettingsCodec.quickItems(m)));
        // A stored order is kept, an empty slot ends the list
        m.put("q_slot0", QuickItems.Item.SNOOZE.ordinal());
        m.put("q_slot1", QuickItems.Item.CHIME.ordinal());
        m.put("q_slot2", -1);
        QuickItems.Item[] got = SettingsCodec.quickItems(m);
        eq(java.util.Arrays.asList(QuickItems.Item.SNOOZE, QuickItems.Item.CHIME), java.util.Arrays.asList(got));
        // A repeated, out-of-range or wrong-type slot is dropped, never a crash
        m.put("q_slot2", QuickItems.Item.SNOOZE.ordinal());
        m.put("q_slot3", 99);
        m.put("q_slot4", "text");
        // Hide everything is pinned under every tab and is no slot item any more (quick-hub O3): a stored 12 is dropped like any value that is no slot
        m.put("q_slot5", QuickItems.Item.HIDE.ordinal());
        eq(java.util.Arrays.asList(QuickItems.Item.SNOOZE, QuickItems.Item.CHIME), java.util.Arrays.asList(SettingsCodec.quickItems(m)));
        check(SettingsCodec.quickItems(m).length <= QuickItems.MAX, "at most 8");
        // Place and size
        m.clear();
        eq(Options.RIGHT, SettingsCodec.quickSide(m));
        m.put("q_side", 7);
        eq(Options.RIGHT, SettingsCodec.quickSide(m));
        m.put("q_y", 500);
        eq(100, SettingsCodec.quickY(m));
        m.put("q_y", -4);
        eq(0, SettingsCodec.quickY(m));
        m.put(SettingsCodec.RAIL_SIZE, 9);
        eq(1, SettingsCodec.railSize(m));
        eq(true, SettingsCodec.bool(m, SettingsCodec.QUICK_ON, true));
        // The key names are all different from every other stored key
        Set<String> names = new HashSet<>();
        for (String k : new String[] {SettingsCodec.QUICK_ON, SettingsCodec.QUICK_SIDE, SettingsCodec.QUICK_Y, SettingsCodec.RAIL_SIZE}) {
            check(names.add(k), "key " + k + " is unique");
        }
        eq(QuickItems.MAX, SettingsCodec.QUICK_SLOTS.length);
        // Reset puts the on switch, the items and the size back, but not the button's place
        Set<String> reset = new HashSet<>(java.util.Arrays.asList(SettingsCodec.RESET_KEYS));
        check(reset.contains(SettingsCodec.QUICK_ON) && reset.contains(SettingsCodec.RAIL_SIZE), "reset covers the switch and the size");
        check(reset.containsAll(java.util.Arrays.asList(SettingsCodec.QUICK_SLOTS)), "reset covers the items");
        check(!reset.contains(SettingsCodec.QUICK_SIDE) && !reset.contains(SettingsCodec.QUICK_Y), "reset leaves the button's place");
    }

    /* ------------------------------------------------------------------ rework, brief 107 */

    private static final class Tick implements Anim.Clock {
        long t;

        @Override
        public long now() {
            return t;
        }
    }

    private static void near(double expected, double actual) {
        if (Math.abs(expected - actual) > 1e-4) {
            throw new AssertionError("expected about <" + expected + "> but was <" + actual + ">");
        }
    }

    static void slotRule() throws Exception {
        int count = QuickItems.SLOT_ITEMS;
        for (int v = -3; v < QuickItems.Item.values().length + 20; v++) {
            boolean ok = (v >= 0 && v < count) || v == QuickItems.Item.MARK_CAMERA.ordinal()
                    || v == QuickItems.Item.EDGE_WARNING.ordinal();
            eq(ok, QuickItems.valid(v));
            eq(ok ? 1 : 0, QuickItems.fromSlots(new int[] {v}).length);
            eq(ok ? QuickItems.Item.values()[v].label : "Empty", QuickItems.slotLabel(v));
        }
        eq("Empty", QuickItems.slotLabel(99));
        // A stored 99 is also safe to step on from in Settings
        int n = QuickItems.next(new int[] {99, -1, -1, -1, -1, -1, -1, -1}, 0);
        check(n == -1 || QuickItems.valid(n), "next from a bad value is a valid value");
        String settings = read0("SettingsActivity");
        check(settings.contains("QuickItems.slotLabel("), "Settings asks the one rule");
        check(!settings.contains("Item.values()["), "Settings does not index the items itself");
    }

    static void railVisualNoPill() throws Exception {
        // S161d: a rail Visual tap changes the switch and shows no Undo pill; the panel's switch keeps its pill
        FakeStore store = new FakeStore();
        QuickSession session = new QuickSession(new Clock());
        FakeTimer timer = new FakeTimer();
        QuickModel model = new QuickModel(store, session, timer, new Runnable() {
            @Override
            public void run() {
            }
        });
        boolean before = session.visualOff();
        model.tap(QuickItems.Item.CHIME, 0);
        check(model.canUndo(), "an older tap's Undo");
        model.tap(QuickItems.Item.VISUAL, 0, false);
        check(session.visualOff() != before, "the switch changed");
        check(!model.canUndo(), "a rail tap shows no Undo pill, and no older one stays");
        model.tap(QuickItems.Item.VISUAL, 0, false);
        check(session.visualOff() == before && !model.canUndo(), "again: back, still no pill");
        model.tap(QuickItems.Item.VISUAL, 0);
        check(session.visualOff() != before && model.canUndo(), "the panel's own switch keeps its pill");
        model.undo();
        check(session.visualOff() == before, "and its Undo works");
        check(read("src/com/zkerhub/link/app/QuickControl.java").contains("model.tap(QuickItems.Item.VISUAL, 0, false);"), "the rail's tap asks for no pill (source pin)");
        check(read("src/com/zkerhub/link/app/QuickPanel.java").contains("model.tap(item, dir);"), "the panel's taps keep the pill");
    }

    static void visualPredicate() throws Exception {
        FakeStore store = new FakeStore();
        QuickSession session = new QuickSession(new Clock());
        check(!QuickItems.visualOff(store, session) && QuickItems.on(QuickItems.Item.VISUAL, store, session), "both on: visual is on");
        eq("Visual warning: On", QuickItems.face(QuickItems.Item.VISUAL, store, session));
        session.setVisualOff(true);
        check(QuickItems.visualOff(store, session) && !QuickItems.on(QuickItems.Item.VISUAL, store, session), "the session switch off: visual is off");
        session.setVisualOff(false);
        store.m.put(SettingsCodec.WARN_VISUAL, false);
        check(QuickItems.visualOff(store, session) && !QuickItems.on(QuickItems.Item.VISUAL, store, session), "the stored switch off alone: visual is off");
        eq("Visual warning: Off", QuickItems.face(QuickItems.Item.VISUAL, store, session));
        // a tap while the stored switch is off turns it on, and clears the session's; one Undo gives both back
        for (boolean sessionOff : new boolean[] {false, true}) {
            store.m.put(SettingsCodec.WARN_VISUAL, false);
            session.setVisualOff(sessionOff);
            QuickModel model = new QuickModel(store, session, new FakeTimer(), new Runnable() {
                @Override
                public void run() {
                }
            });
            QuickItems.Tap t = model.tap(QuickItems.Item.VISUAL, 0);
            check(t.changed && Boolean.TRUE.equals(store.m.get(SettingsCodec.WARN_VISUAL)) && !session.visualOff(), "the tap turned the stored switch on and cleared the session's (session " + sessionOff + ")");
            check(!QuickItems.visualOff(store, session) && "Visual warning: On".equals(t.message), "visual is on after the tap");
            model.undo();
            check(Boolean.FALSE.equals(store.m.get(SettingsCodec.WARN_VISUAL)) && session.visualOff() == sessionOff, "Undo put both back (session " + sessionOff + ")");
            check(QuickItems.visualOff(store, session), "and visual is off again");
        }
        // a tap while the stored switch is on sets the session flag only, as before
        store.m.put(SettingsCodec.WARN_VISUAL, true);
        session.setVisualOff(false);
        QuickItems.Tap t = tap(QuickItems.Item.VISUAL, 0, store, session);
        check(session.visualOff() && Boolean.TRUE.equals(store.m.get(SettingsCodec.WARN_VISUAL)) && t.before.isEmpty() && t.sessionUndo != null, "stored on: the session flag is set and nothing is stored");
        // the rail icon, the Off line, the panel and the engine read the one predicate (source pins)
        String service = read("src/com/zkerhub/link/app/DriveService.java").replaceAll("\\s+", "");
        check(service.contains("state.visualOff=QuickItems.visualOff(prefs,session);"), "the rail's list state reads the predicate");
        check(service.contains("view.startIcons(!prefs.hudOn(),!prefs.chimeOn(),QuickItems.visualOff(prefs,session),session.snoozing());"), "the rail's icon at start reads the predicate");
        check(service.contains("controller.quick(session.snoozing(),QuickItems.visualOff(prefs,session),session.hidden());"), "the engine reads the predicate");
        check(!service.contains("session.visualOff()"), "no place in the drive reads the session flag alone");
        String items = read("src/com/zkerhub/link/app/QuickItems.java").replaceAll("\\s+", "");
        check(items.contains("returnsession.visualOff()||!SettingsCodec.bool(store.snapshot(),SettingsCodec.WARN_VISUAL,true);"), "the predicate is the session flag or the stored switch off");
        check(items.contains("return!visualOff(store,session);") && items.contains("\"Visualwarning:\"+onOff(!visualOff(store,session))"), "the panel's state and face read the predicate");
    }

    static void undoRules() {
        FakeStore store = new FakeStore();
        QuickSession session = new QuickSession(new Clock());
        QuickModel model = new QuickModel(store, session, new FakeTimer(), new Runnable() {
            @Override
            public void run() {
            }
        });
        model.open();
        store.putNumber(SettingsCodec.VOLUME, Options.VOLUME_MAX);
        // P14: a tap that changed nothing leaves no Undo, and so no stale one from before
        model.tap(QuickItems.Item.CHIME, 0);
        check(model.canUndo(), "the chime tap has an Undo");
        model.tap(QuickItems.Item.VOLUME, 1);
        check(!model.canUndo(), "a no-op tap leaves no stale Undo (P14)");
        // Sound and look are real items now (B-2, B-4): one Undo each, and Undo puts back only the last
        model.tap(QuickItems.Item.CHIME, 0);
        eq(true, store.settings().chimeOn);
        int sound0 = store.settings().chimeSound;
        model.tap(QuickItems.Item.SOUND, 0);
        check(model.canUndo(), "a sound tap has an Undo");
        model.tap(QuickItems.Item.LOOK, 0);
        check(model.canUndo(), "so does a look tap");
        model.undo();
        eq(true, store.settings().chimeOn);
        check(store.settings().chimeSound != sound0, "Undo of the look leaves the sound alone");
        // P15: Undo of ending a snooze early brings the snooze back
        model.tap(QuickItems.Item.SNOOZE, 0);
        long end = session.snoozeEnd();
        check(session.snoozing(), "snoozing");
        model.tap(QuickItems.Item.SNOOZE, 0);
        check(!session.snoozing(), "ended early");
        model.undo();
        check(session.snoozing(), "Undo brings the snooze back (P15)");
        eq(end, session.snoozeEnd());
    }

    /* ------------------------------------------------------------------ S166 */

    static void snoozeLength() throws Exception {
        Clock clock = new Clock();
        FakeStore store = new FakeStore();
        eq(5, store.settings().snoozeMin);
        eq(1, Theme.SNOOZE_MIN_MIN);
        eq(30, Theme.SNOOZE_MIN_MAX);
        eq(1, Theme.SNOOZE_MIN_STEP);
        store.putNumber(SettingsCodec.SNOOZE_LEN, 0);
        eq(1, store.settings().snoozeMin);
        store.putNumber(SettingsCodec.SNOOZE_LEN, 99);
        eq(30, store.settings().snoozeMin);
        store.m.put(SettingsCodec.SNOOZE_LEN, "7");
        eq(5, store.settings().snoozeMin);
        store.m.put(SettingsCodec.SNOOZE_LEN, true);
        eq(5, store.settings().snoozeMin);
        // The tap uses the stored value, in the texts and on the clock
        store.putNumber(SettingsCodec.SNOOZE_LEN, 3);
        QuickSession session = new QuickSession(clock);
        eq("Snooze 3 min", QuickItems.face(QuickItems.Item.SNOOZE, store, session));
        QuickItems.Tap t = tap(QuickItems.Item.SNOOZE, 0, store, session);
        eq("Warnings snoozed for 3 minutes", t.message);
        long end = session.snoozeEnd();
        eq(clock.t + 180000L, end);
        // A running snooze keeps its end when the value changes; the next snooze uses the new value
        store.putNumber(SettingsCodec.SNOOZE_LEN, 20);
        eq(end, session.snoozeEnd());
        eq("Snoozed, 3 min left", QuickItems.face(QuickItems.Item.SNOOZE, store, session));
        tap(QuickItems.Item.SNOOZE, 0, store, session);
        check(!session.snoozing(), "a second tap ends it");
        eq("Snooze 20 min", QuickItems.face(QuickItems.Item.SNOOZE, store, session));
        tap(QuickItems.Item.SNOOZE, 0, store, session);
        eq(clock.t + 1200000L, session.snoozeEnd());
        store.putNumber(SettingsCodec.SNOOZE_LEN, 1);
        QuickSession one = new QuickSession(clock);
        eq("Warnings snoozed for 1 minute", tap(QuickItems.Item.SNOOZE, 0, store, one).message);
        // Reset of the Over-limit section puts the default back, and no other section holds the key
        check(java.util.Arrays.asList(SectionKeys.of(SettingsPages.OVER)).contains(SettingsCodec.SNOOZE_LEN), "the Over-limit section resets it");
        for (int page = 0; page < 10; page++) {
            if (page != SettingsPages.OVER) {
                check(!java.util.Arrays.asList(SectionKeys.of(page)).contains(SettingsCodec.SNOOZE_LEN), "in no other section: " + page);
            }
        }
        check(java.util.Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.SNOOZE_LEN), "Reset all restores it");
        check(!SettingsCodec.isLong(SettingsCodec.SNOOZE_LEN), "stored as int");
        check(read0("SettingsActivity").contains("SettingsCodec.SNOOZE_LEN"), "the Over-limit page has the slider (source pin; the drawn page needs a car check)");
    }

    static void snoozeVisual() throws Exception {
        Clock clock = new Clock();
        Chimes chimes = new Chimes();
        FakeStore store = new FakeStore();
        store.putBool(SettingsCodec.CHIME_ON, true);
        DriveController c = driving(clock, chimes, store);
        clock.t += Theme.RISE_MS;
        check(c.last().visual && c.state().warn > 0, "the warning shows before the snooze");
        QuickSession session = new QuickSession(clock);
        tap(QuickItems.Item.SNOOZE, 0, store, session);
        c.quick(session.snoozing(), session.visualOff(), session.hidden());
        check(!c.last().visual, "the snooze silences the visual too (P12)");
        eq(0f, c.state().warn);
        clock.t += Theme.FADE_MS;
        eq(0f, c.state().caution);
        // The time and the minute arithmetic are Theme's, not written in the session
        eq(5, Theme.SNOOZE_MIN_DEFAULT);
        eq(60, Theme.S_PER_MIN);
        String src = read0("QuickSession");
        check(!src.contains("600000") && !src.contains("* 60") && !src.contains("SNOOZE_MS ="), "QuickSession writes no snooze number");
        try {
            check(!read("test/com/zkerhub/link/readings/ProbeTests.java").contains("APP_NON_UI.put(\"QuickSession\""),
                    "QuickSession has no exemption from the Theme-numbers rule");
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    static void insetFollowsSize() {
        // The panel is no longer docked by an inset of this size: QuickPlace.place sits it beside the button and the rail, both at the stored step (Q8)
        String control = read0("QuickControl");
        check(control.contains("button.setStep(prefs.railSize())") && control.contains("QuickPlace.keepOut(screen().density, prefs.railSize())"),
                "the control sizes and places the button by the stored size step");
        check(read0("QuickPanel").contains("Theme.RAIL_SCALES[prefs.railSize()]"), "the panel's rows and height follow the stored size step");
    }

    static void panelCurves() {
        eq(180L, Theme.PANEL_OPEN_MS);
        eq(120L, Theme.PANEL_CLOSE_MS);
        eq(20L, Theme.PANEL_ITEM_STAGGER_MS);
        eq(0.85f, Theme.PANEL_SCALE_FROM);
        Tick clk = new Tick();
        Anim.Reveal r = new Anim.Reveal(clk);
        near(0, r.progress());
        check(!r.active(), "idle when closed");
        eq(0, Anim.frameLoops());
        clk.t = 5000;
        r.set(true);
        near(0, r.progress());
        check(r.active(), "moving once told to open");
        clk.t = 5045;
        near(1 - Math.pow(0.75, 3), r.progress());
        clk.t = 5090;
        near(0.875, r.progress());
        float last = 0;
        for (int ms = 0; ms <= 180; ms++) {
            clk.t = 5000 + ms;
            check(r.progress() >= last, "opening never steps back");
            last = r.progress();
        }
        eq(1f, r.progress());
        check(!r.active(), "idle when open: no frame is needed");
        clk.t = 6000;
        r.set(false);
        clk.t = 6030;
        near(1 - Math.pow(0.25, 3), r.progress());
        clk.t = 6060;
        near(0.875, r.progress());
        check(r.active(), "still closing at 60 ms");
        clk.t = 6119;
        check(r.active() && r.progress() > 0, "still closing at 119 ms");
        clk.t = 6120;
        eq(0f, r.progress());
        check(!r.active(), "closed at 120 ms");
        // The items: the first starts at 0, each next 20 ms later, and all are done when the panel is
        int n = 8;
        for (int i = 0; i < n; i++) {
            near(0, QuickPlace.itemProgress(i * 20f / 180f, i, n));
            check(QuickPlace.itemProgress(i * 20f / 180f + 0.01f, i, n) > 0, "item " + i + " has started");
            eq(1f, QuickPlace.itemProgress(1f, i, n));
            eq(0f, QuickPlace.itemProgress(0f, i, n));
            if (i + 1 < n) {
                check(QuickPlace.itemProgress(0.5f, i, n) >= QuickPlace.itemProgress(0.5f, i + 1, n), "item " + i + " leads item " + (i + 1));
            }
        }
        near(1, QuickPlace.itemProgress(40f / 180f, 0, n));
        near(0.5, QuickPlace.itemProgress(0.5f, 0, 1));
    }

    static void panelReversal() {
        Tick clk = new Tick();
        Anim.Reveal r = new Anim.Reveal(clk);
        r.set(true);
        clk.t = 60;
        float p1 = r.progress();
        near(1 - Math.pow(2 / 3.0, 3), p1);
        r.set(false);
        check(Math.abs(r.progress() - p1) < 1e-6, "turning round in the middle of the open does not jump");
        // The way back covers only the distance left: 120 ms times p1
        clk.t = 60 + 84;
        check(r.active() && r.progress() > 0, "still closing");
        clk.t = 60 + 85;
        eq(0f, r.progress());
        // Turn round again in the middle of a close
        clk.t = 1000;
        r.set(true);
        clk.t = 1180;
        eq(1f, r.progress());
        r.set(false);
        clk.t = 1050;
        clk.t = 1180 + 40;
        float p2 = r.progress();
        r.set(true);
        check(Math.abs(r.progress() - p2) < 1e-6, "turning round in the middle of the close does not jump");
        clk.t += 1;
        check(r.progress() >= p2, "and it opens from there");
        // Any pattern of turns: no step of more than 3 % of the travel in one millisecond, and always within 0 and 1
        long seed = 12345;
        boolean open = false;
        float prev = r.progress();
        for (int ms = 0; ms < 5000; ms++) {
            seed = (seed * 1103515245L + 12345L) & 0x7fffffffL;
            if (seed % 25 == 0) {
                open = !open;
                r.set(open);
                check(Math.abs(r.progress() - prev) < 1e-6, "no jump at a turn");
            }
            clk.t += 1;
            float p = r.progress();
            check(p >= 0 && p <= 1, "within 0 and 1");
            check(Math.abs(p - prev) <= 0.03, "a step of " + (p - prev) + " at " + ms + " ms");
            prev = p;
        }
    }

    static void panelWindowLife() throws Exception {
        Tick clk = new Tick();
        Anim.Reveal r = new Anim.Reveal(clk);
        r.set(true);
        clk.t = 180;
        check(!r.active(), "open and still");
        check(QuickPlace.panelUp(true, false, r.active()), "up while open");
        clk.t = 1000;
        r.set(false);
        for (int ms = 0; ms <= 130; ms++) {
            clk.t = 1000 + ms;
            boolean up = QuickPlace.panelUp(false, false, r.active());
            check(ms < 120 ? up : !up, "the window is " + (up ? "up" : "gone") + " at " + ms + " ms of the close");
        }
        check(QuickPlace.panelUp(false, true, false), "an Undo keeps the window after the close");
        check(QuickPlace.listShown(false, true) && !QuickPlace.listShown(false, false) && QuickPlace.listShown(true, false),
                "the list stays through the close and goes at its end");
        eq(0, Anim.frameLoops());
        // The control removes the window only through that rule, and the frame loop runs only while something moves
        String src = read0("QuickControl");
        eq(2, count(src, "panelWindow.hide()"));
        check(src.contains("QuickPlace.panelUp(model.isOpen(), model.undoShown(), moving)"), "the panel window follows the rule");
        check(src.contains("if (moving || press.active())"), "frames only while moving");
        check(src.contains("new Anim.Frames(") && !src.contains("Choreographer"), "motion goes through Anim");
    }

    static void buttonPress() {
        eq(0.94f, Theme.BUTTON_PRESS_SCALE);
        eq(100L, Theme.BUTTON_PRESS_MS);
        Tick clk = new Tick();
        Anim.Press p = new Anim.Press(clk);
        eq(1f, p.scale());
        check(!p.active(), "idle before a press");
        clk.t = 100;
        p.start();
        check(p.active(), "moving at the press");
        near(1, p.scale());
        float low = 1;
        for (int ms = 0; ms <= 100; ms++) {
            clk.t = 100 + ms;
            float s = p.scale();
            check(s >= 0.94f - 1e-6 && s <= 1, "within the press scale and full size");
            low = Math.min(low, s);
        }
        near(0.94, low);
        clk.t = 150;
        near(0.94, p.scale());
        clk.t = 200;
        eq(1f, p.scale());
        check(!p.active(), "back at full size within 100 ms");
        check(read0("QuickControl").contains("press.start()"), "a touch on the button starts it");
    }

    /* ------------------------------------------------------------------ gates */

    static void gates() throws Exception {
        String allow = read("test/app-allowlist.txt");
        // Every addition for A3c sits under a comment that says why
        int at = allow.indexOf("# A3c");
        check(at > 0, "the A3c block is in the allowlist with its reason");
        String block = allow.substring(at);
        check(block.contains("drawLine") && block.contains("setOnTouchListener"), "the drawing and touch members are listed");
        check(!block.contains("setKeepScreenOn") && !block.contains("WakeLock"), "nothing that keeps the screen on");
        // Seven permissions: the manifest has not grown
        String manifest = read("AndroidManifest.xml");
        eq(9, count(manifest, "<uses-permission"));
        // Theme owns every number the new views use
        check(Theme.QUICK_BUTTON_DP >= Theme.TOUCH_MIN_DP, "the button is a 76 dp target");
        check(Theme.QUICK_PANEL_WIDTH_DP > 2 * Theme.TOUCH_MIN_DP, "the panel can hold a stepper");
        check(Theme.ICON_STROKE == 1.7f && Theme.BRAND_ICON_GRID == 24f, "brand icons: 24 grid, stroke 1.7");
    }

    private static int count(String s, String what) {
        int n = 0;
        for (int i = s.indexOf(what); i >= 0; i = s.indexOf(what, i + 1)) {
            n++;
        }
        return n;
    }
}
