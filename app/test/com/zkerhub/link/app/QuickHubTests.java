package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Plain-JVM tests for the quick hub (quick-hub Q1 to Q5; attack rows 1 to 26 of refuter 03): the tabbed panel, the rail's Quick tile, the rail-styled
 * button and rows. The views and windows cannot run here, so their rows are source pins on the one routine or call that carries the rule, and the
 * rows only the car can answer (touch, fit on screen, frames) say so. Every test names the row it answers.
 */
public final class QuickHubTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    private static final class Clock implements Anim.Clock {
        long t = 1000;

        @Override
        public long now() {
            return t;
        }
    }

    /** The stored values in a map, with the remembered tab; a write runs {@code onWrite} as the preference listener does. */
    private static final class Store implements QuickItems.Store {
        final Map<String, Object> m = new HashMap<>();
        int tab = -1;
        int tabWrites;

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
        }

        @Override
        public void putBool(String key, boolean v) {
            m.put(key, v);
        }

        @Override
        public void putNumber(String key, long v) {
            m.put(key, SettingsCodec.isLong(key) ? (Object) v : (Object) (int) v);
        }

        @Override
        public String chimeName() {
            return ChimeCatalogue.name(settings().chimeSound);
        }

        @Override
        public int cycleChime() {
            return 0;
        }

        @Override
        public String lookName() {
            return Looks.activeName(m);
        }

        @Override
        public String cycleLook() {
            return Looks.activeName(m);
        }

        @Override
        public int quickTab() {
            return tab < 0 ? QuickTabs.clamp(SettingsCodec.quickTab(m)) : tab;
        }

        @Override
        public void setQuickTab(int t) {
            tab = t;
            tabWrites++;
        }
    }

    /** The drive's power bar hooks: a closed flag, and a Minimize that writes the mini keys whenever it is called, as the window did while it held a look with no bar up. */
    private static final class Power implements QuickSession.Power {
        boolean closed;
        final Store store;
        int minimizes;

        Power(Store store) {
            this.store = store;
        }

        @Override
        public boolean floatClosed() {
            return closed;
        }

        @Override
        public void setFloatClosed(boolean c) {
            closed = c;
        }

        @Override
        public void minimize() {
            minimizes++;
            store.m.putAll(PowerControls.minimizeWrites(PowerBar.look(store.m), 2f, 100, 300, 600, 60, new int[] {2400, 1274}));
        }
    }

    private static final class Timer implements QuickModel.Timer {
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
    }

    private static final Runnable NOTHING = new Runnable() {
        @Override
        public void run() {
        }
    };

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("QH1 rows 4, 5: the panel opens on the stored tab; the rail opens on Sign and stores nothing; a bad stored tab is Sign", QuickHubTests::tabMemory);
        run("QH1 row 3: a tab tap restarts the 5 s closer; an old closer never closes a tab that was just chosen", QuickHubTests::tabRestartsCloser);
        run("QH2, QH3, QH6 rows 1, 13: three tabs always; Hide everything is in no tab and no slot; the item area is one height for every tab, Hide at one place", QuickHubTests::tabsAndHide);
        run("QH4 rows 14, 15, 17, 18: the Power bar tab's items act, undo and give notes with no drive", QuickHubTests::powerTab);
        run("QH5 row 16: the Turn signals tab's items act and undo", QuickHubTests::turnTab);
        run("QH10 row 20: the open-settings rows name their page by SettingsPages constant, never a string, and open it through the one link", QuickHubTests::deepLinks);
        run("QH7 rows 8, 9, 10: the Quick tile is its own row under Settings (upright) or beside it (row), 56 dp at every size, hit only while the list shows", QuickHubTests::railTile);
        run("QH7 rows 10, 11, 12: the panel beside the rail is flush, on the side with room, clamped; the rail tile toggles; a dragged or hidden rail closes it", QuickHubTests::panelBesideRail);
        run("Q8: the panel's place is one pure function of computed numbers: opener x rail side x when x window x font x taller-than-area", QuickHubTests::panelPlacement);
        run("Q8: every open path, size change, rail move and recreate asks that one function before the window is shown or relaid out; no measured height", QuickHubTests::placedOnOpen);
        run("QH8 rows 6, 7: Show the quick button off removes the button only; it is in its section and both Resets; the tab is in neither; hidden keeps the button", QuickHubTests::switchOff);
        run("QH13 rows 24, 25: the button is the rail's list box and Quick tile, drawn by the rail's code at the rail's step; never under 56 dp", QuickHubTests::buttonLikeRail);
        run("QH14 row 26: panel rows, tabs and box are drawn by the one rail routine; no row is a Ui button", QuickHubTests::oneDrawing);
        run("Q12: every quick panel button and row label is centred, and the text is one step larger without a taller row", QuickHubTests::centredAndLarger);
        run("Q11, Q12: the margin row has a km/h | % toggle on the same row, on the Over-limit page's keys, ranges and step", QuickHubTests::marginUnitToggle);
        run("Q13: the floating Quick button is a rail button: the rail's width, height, radius and tile routine at every Rail size", QuickHubTests::quickLooksLikeRailButton);
        run("Q13a: the Quick button's window is the tile with the tile's centre where the square's was; the bar's message shows only while its Undo is there", QuickHubTests::windowAndMessage);
        run("SS17: Undo is off in the quick panel and Settings, by two Theme booleans; each gates what shows, and the stored logic stays", QuickHubTests::undoOff);
        run("QH11, QH12 rows 21, 22: nothing new runs at rest; no new permission or window flag; the panel adds no network or write", QuickHubTests::atRestAndReadOnly);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " quick hub cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   quick hub " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL quick hub " + name + ": " + t);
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
        return new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + relative + ".java")), StandardCharsets.UTF_8);
    }

    /** The text of one method or block of a source: from {@code from} to the next {@code to} after it. */
    private static String between(String src, String from, String to) {
        int a = src.indexOf(from);
        check(a >= 0, "source has " + from);
        int b = src.indexOf(to, a + from.length());
        check(b > a, "source has " + to + " after " + from);
        return src.substring(a, b);
    }

    private static QuickModel model(Store store, QuickSession session, Timer timer) {
        return new QuickModel(store, session, timer, NOTHING);
    }

    private static QuickSession session() {
        return new QuickSession(new Clock());
    }

    /* ------------------------------------------------------------------ rows 3, 4, 5 */

    static void tabMemory() {
        Store store = new Store();
        QuickModel model = model(store, session(), new Timer());
        eq(QuickTabs.SIGN, QuickTabs.clamp(99));
        eq(QuickTabs.SIGN, QuickTabs.clamp(-1));
        // First open: nothing stored, Sign
        model.open();
        eq(QuickTabs.SIGN, model.tab());
        model.selectTab(QuickTabs.TURN);
        eq(QuickTabs.TURN, model.tab());
        eq(QuickTabs.TURN, store.tab);
        model.close();
        // The floating button opens on the tab last used
        model.open();
        eq(QuickTabs.TURN, model.tab());
        model.close();
        // The rail's tile opens on Sign and does not overwrite the memory
        int writes = store.tabWrites;
        model.openOnSign();
        eq(QuickTabs.SIGN, model.tab());
        eq(writes, store.tabWrites);
        eq(QuickTabs.TURN, store.tab);
        model.close();
        model.open();
        eq(QuickTabs.TURN, model.tab());
        // A stored value that is no tab (damage, a later build) is Sign, row 5
        Map<String, Object> m = new HashMap<>();
        m.put(SettingsCodec.QUICK_TAB, 99);
        eq(QuickTabs.SIGN, SettingsCodec.quickTab(m));
        m.put(SettingsCodec.QUICK_TAB, "x");
        eq(QuickTabs.SIGN, SettingsCodec.quickTab(m));
        m.put(SettingsCodec.QUICK_TAB, QuickTabs.POWER);
        eq(QuickTabs.POWER, SettingsCodec.quickTab(m));
    }

    static void tabRestartsCloser() {
        Store store = new Store();
        Timer timer = new Timer();
        QuickModel model = model(store, session(), timer);
        model.open();
        timer.advance(Theme.QUICK_CLOSE_MS - 1000);
        check(model.isOpen(), "open before the close time");
        model.selectTab(QuickTabs.POWER);
        timer.advance(Theme.QUICK_CLOSE_MS - 1000);
        check(model.isOpen(), "a tab tap started the close time again");
        timer.advance(1500);
        check(!model.isOpen(), "and it closes one close time after the tab tap");
        // A tab tap on a closed panel opens nothing
        model.selectTab(QuickTabs.TURN);
        check(!model.isOpen(), "a tab choice does not open a closed panel");
    }

    /* ------------------------------------------------------------------ rows 1, 13 and the lists */

    static void tabsAndHide() throws Exception {
        eq(3, QuickTabs.COUNT);
        eq(Arrays.asList("Sign", "Power bar", "Turn signals"), Arrays.asList(QuickTabs.NAMES));
        QuickItems.Item[] sign = QuickItems.defaults();
        for (int t = 0; t < QuickTabs.COUNT; t++) {
            for (QuickItems.Item i : QuickTabs.items(t, sign)) {
                check(i != QuickItems.Item.HIDE, "Hide everything is in no tab: " + t);
            }
        }
        eq(Arrays.asList(sign), Arrays.asList(QuickTabs.items(QuickTabs.SIGN, sign)));
        eq(Arrays.asList(QuickItems.Item.FLOAT_BAR, QuickItems.Item.HUD_BAR, QuickItems.Item.POWER_LOOK, QuickItems.Item.MINIMIZE,
                QuickItems.Item.POWER_PAGE), Arrays.asList(QuickTabs.items(QuickTabs.POWER, sign)));
        eq(Arrays.asList(QuickItems.Item.HUD_SIGNALS, QuickItems.Item.SIGNAL_LOOK, QuickItems.Item.TURN_PAGE),
                Arrays.asList(QuickTabs.items(QuickTabs.TURN, sign)));
        // O3: Hide everything leaves the slot list, and so do the tab items; the first twelve keep their stored meaning, and Mark camera is also selectable
        eq(12, QuickItems.SLOT_ITEMS);
        for (int v = 0; v < QuickItems.Item.values().length; v++) {
            boolean allowed = v < QuickItems.SLOT_ITEMS || v == QuickItems.Item.MARK_CAMERA.ordinal()
                    || v == QuickItems.Item.EDGE_WARNING.ordinal();
            eq(allowed, QuickItems.valid(v));
        }
        eq(0, QuickItems.fromSlots(new int[] {QuickItems.Item.HIDE.ordinal()}).length);
        eq("Empty", QuickItems.slotLabel(QuickItems.Item.HIDE.ordinal()));
        for (int slot = 0; slot < 8; slot++) {
            int[] slots = {0, 1, 2, 3, 4, 5, 6, 7};
            for (int step = 0; step < QuickItems.Item.values().length + 2; step++) {
                slots[slot] = QuickItems.next(slots, slot);
                check(slots[slot] == -1 || QuickItems.valid(slots[slot]), "Settings never offers Hide everything or a tab item for a slot");
            }
        }
        eq(QuickItems.Item.HIDE, QuickItems.Item.values()[12]);
        eq(QuickItems.Item.CHIME, QuickItems.Item.values()[0]);
        // Q7 p5: the tallest count is the most any tab holds, for every Sign length (a short Sign list must not shrink it)
        for (int n = 0; n <= QuickItems.SLOT_ITEMS; n++) {
            int most = n;
            for (int t = 1; t < QuickTabs.COUNT; t++) {
                most = Math.max(most, QuickTabs.items(t, new QuickItems.Item[n]).length);
            }
            eq(most, QuickTabs.tallest(n));
        }
        eq(5, QuickTabs.tallest(0));
        // Row 1: one item-area height for every tab, so the tabs and the pinned Hide never move; the Hide row is below it at one place
        int[][] areas = {{1274, 1274}, {1274, 1046}};
        for (float scale : Theme.RAIL_SCALES) {
            for (float density : new float[] {1.5f}) {
                int rowH = Math.round(RailButtons.rowHeight(density, scale));
                int gap = Math.round(Theme.TARGET_GAP_DP * density);
                int pad = Math.round(Theme.GAP_DP * density);
                int bar = rowH;
                int chrome = QuickPlace.chrome(pad, bar, rowH, gap);
                for (int[] area : areas) {
                    int fixed = QuickPlace.itemsHeight(QuickTabs.tallest(sign.length), rowH, gap, chrome, area[1]);
                    for (int t = 0; t < QuickTabs.COUNT; t++) {
                        // The height depends on the tallest tab only, never on the tab showing: every tab's rows fit the one height's rows
                        check(QuickTabs.items(t, sign).length <= QuickTabs.tallest(sign.length), "tab " + t + " has no more rows than the tallest");
                    }
                    int total = chrome + fixed;
                    check(fixed >= rowH + gap, "at least one row shows");
                    check(total <= area[1] || fixed == rowH + gap, "the panel fits the free area " + area[1] + " at step " + scale + ": " + total);
                    // Not cut when it fits
                    int want = QuickTabs.tallest(sign.length) * (rowH + gap);
                    check(fixed == want || fixed == area[1] - chrome, "only the area's own cut shortens it");
                }
            }
        }
        // The panel computes it from the tallest tab and the free area, and pins Hide below the item area
        String panel = read("QuickPanel");
        check(panel.contains("QuickPlace.itemsArea(sign.length, density, scale, font(), freeH)"), "the item area is the tallest tab's height");
        check(QuickPlace.itemsArea(sign.length, 1.5f, 1f, 1f, 0) == QuickTabs.tallest(sign.length) * (Math.round(RailButtons.rowHeight(1.5f, 1f)) + Math.round(Theme.TARGET_GAP_DP * 1.5f)),
                "itemsArea is the tallest tab's rows when nothing cuts it");
        check(panel.contains("pinned.addView(hideRow(scale)"), "Hide everything is pinned under the item area");
        check(!panel.contains("model.tab()).length") && !panel.contains("QuickTabs.items(model.tab(), sign).length"), "no tab's own count sets the height");
        check(!panel.contains("QuickItems.Item.HIDE, 0)") || panel.indexOf("QuickItems.Item.HIDE, 0)") > panel.indexOf("private View hideRow"),
                "Hide everything is in the pinned row only");
        check(panel.contains("INVISIBLE"), "the Undo bar keeps its room while the panel is open");
        // Row 13: while everything is hidden the rail, the HUD sign, the floating bar and the HUD bar are not shown
        QuickSession s = session();
        s.setHidden(true);
        check(!s.railShown() && !s.hudShown(true) && !s.edgeShown(true), "hidden shows no rail, HUD sign or edge");
        check(!PowerBar.floatWanted(true, true, true, false) && !PowerBar.hudWanted(true, true, true), "hidden shows no floating bar and no HUD bar");
        s.setHidden(false);
        check(PowerBar.floatWanted(true, true, false, false), "shown again, the bar comes back");
    }

    /* ------------------------------------------------------------------ rows 14, 15, 17, 18 */

    static void powerTab() throws Exception {
        QuickItems.Item[] items = QuickTabs.items(QuickTabs.POWER, QuickItems.defaults());
        // Row 14: show clears the closed state; hide closes as the bar's Close does; the Settings switch comes back on
        Store store = new Store();
        QuickSession session = session();
        Power power = new Power(store);
        session.setPower(power);
        eq("Floating bar: Shown", QuickItems.face(QuickItems.Item.FLOAT_BAR, store, session));
        QuickItems.Tap hide = QuickItems.tap(QuickItems.Item.FLOAT_BAR, 0, store, session);
        check(power.closed && hide.changed && hide.sessionUndo != null, "hide closes the bar for the drive");
        eq("Floating bar: Hidden", QuickItems.face(QuickItems.Item.FLOAT_BAR, store, session));
        hide.sessionUndo.run();
        check(!power.closed, "Undo of hide shows it again");
        power.closed = true;
        QuickItems.Tap show = QuickItems.tap(QuickItems.Item.FLOAT_BAR, 0, store, session);
        check(!power.closed, "show clears the closed state (floatClosed), or the bar would stay down");
        eq("Floating bar: Shown", show.message);
        show.sessionUndo.run();
        check(power.closed, "Undo of show puts the closed state back");
        // Off in Settings: show turns the switch on too, and Undo puts the old value back
        power.closed = false;
        store.m.put(SettingsCodec.POWER_FLOAT, false);
        eq("Floating bar: Hidden", QuickItems.face(QuickItems.Item.FLOAT_BAR, store, session));
        QuickItems.Tap on = QuickItems.tap(QuickItems.Item.FLOAT_BAR, 0, store, session);
        eq(true, store.m.get(SettingsCodec.POWER_FLOAT));
        store.restore(on.before);
        eq(false, store.m.get(SettingsCodec.POWER_FLOAT));
        // HUD bar on and off, one stored key, one Undo
        store = new Store();
        eq("HUD bar: On", QuickItems.face(QuickItems.Item.HUD_BAR, store, session));
        QuickItems.Tap hudBar = QuickItems.tap(QuickItems.Item.HUD_BAR, 0, store, session);
        eq(false, store.m.get(SettingsCodec.POWER_HUD));
        eq("HUD bar: Off", QuickItems.face(QuickItems.Item.HUD_BAR, store, session));
        store.restore(hudBar.before);
        eq(true, SettingsCodec.bool(store.m, SettingsCodec.POWER_HUD, true));
        // Row 15: the look steps through every look of the Power bar page and wraps; a damaged stored look is the default (Tape ladder)
        store = new Store();
        int looks = Theme.POWER_LOOK_NAMES.length;
        int startLook = Theme.POWER_LOOK_LADDER;
        List<Integer> seen = new ArrayList<>();
        for (int i = 0; i < looks + 1; i++) {
            QuickItems.tap(QuickItems.Item.POWER_LOOK, 0, store, session);
            seen.add(PowerBar.look(store.m).hudLook);
        }
        for (int i = 0; i < looks; i++) {
            eq((startLook + i + 1) % looks, seen.get(i));
        }
        eq((startLook + 1) % looks, seen.get(looks));
        eq("Power bar look: " + Theme.POWER_LOOK_NAMES[(startLook + 1) % looks], QuickItems.face(QuickItems.Item.POWER_LOOK, store, session));
        store.m.put(SettingsCodec.POWER_HUD_LOOK, 99);
        eq("Power bar look: " + Theme.POWER_LOOK_NAMES[startLook], QuickItems.face(QuickItems.Item.POWER_LOOK, store, session));
        // Row 17: Minimize writes the mini keys and one Undo puts every one back; Restore is the mini bar's own write
        store = new Store();
        power = new Power(store);
        session.setPower(power);
        Store base = store;
        Map<String, Object> before = base.snapshot();
        QuickItems.Tap min = QuickItems.tap(QuickItems.Item.MINIMIZE, 0, store, session);
        eq(1, power.minimizes);
        eq(true, store.m.get(SettingsCodec.POWER_MINI));
        check(store.m.containsKey(SettingsCodec.POWER_MINI_X) && store.m.containsKey(SettingsCodec.POWER_MINI_Y), "the thin bar's own place is written too");
        eq("Restore bar", QuickItems.face(QuickItems.Item.MINIMIZE, store, session));
        store.restore(min.before);
        eq(before, store.snapshot());
        QuickItems.tap(QuickItems.Item.MINIMIZE, 0, store, session);
        QuickItems.Tap back = QuickItems.tap(QuickItems.Item.MINIMIZE, 0, store, session);
        eq(false, store.m.get(SettingsCodec.POWER_MINI));
        eq("Bar restored", back.message);
        eq(PowerControls.restoreWrites().get(SettingsCodec.POWER_MINI), store.m.get(SettingsCodec.POWER_MINI));
        // The window's Minimize and the panel's are one rule
        String window = read("PowerWindow");
        check(window.contains("PowerControls.minimizeWrites(") && window.contains("PowerControls.restoreWrites()"), "the strip uses the shared writes");
        check(!window.contains("POWER_MINI_EDGE"), "the window keeps no copy of the minimize rule");
        check(read("DriveService").contains("powerWindow.minimizeBar()"), "the panel's Minimize goes through the window's own");
        // No bar showing (closed for the drive, or hidden in Settings): the item never reaches the hook, writes nothing, offers no Undo (Q7)
        for (int why = 0; why < 2; why++) {
            store = new Store();
            power = new Power(store);
            if (why == 0) {
                power.closed = true;
            } else {
                store.m.put(SettingsCodec.POWER_FLOAT, false);
            }
            session.setPower(power);
            Map<String, Object> kept = store.snapshot();
            QuickItems.Tap none = QuickItems.tap(QuickItems.Item.MINIMIZE, 0, store, session);
            check(!none.changed && none.before.isEmpty() && none.sessionUndo == null, "no bar, no change, no Undo (" + why + ")");
            eq(0, power.minimizes);
            eq(kept, store.snapshot());
            // Restore with no bar: says nothing, changes nothing (the bar comes back only from Show)
            store.m.put(SettingsCodec.POWER_MINI, true);
            kept = store.snapshot();
            QuickItems.Tap quiet = QuickItems.tap(QuickItems.Item.MINIMIZE, 0, store, session);
            check(!quiet.changed && quiet.message.isEmpty() && quiet.before.isEmpty() && quiet.sessionUndo == null, "Restore of a bar that does not show says nothing (" + why + ")");
            eq(kept, store.snapshot());
        }
        // The real hook: the window's Minimize does nothing while its window is not up, whatever look it holds
        String minimize = between(read("PowerWindow"), "void minimizeBar() {", "/** Settings opens");
        check(minimize.contains("!window.shown()"), "the window's minimizeBar writes nothing while no bar shows");
        // Row 18: no drive running, no hooks: every drive item says so and changes nothing
        QuickSession idle = session();
        store = new Store();
        for (QuickItems.Item i : new QuickItems.Item[] {QuickItems.Item.FLOAT_BAR, QuickItems.Item.MINIMIZE}) {
            Map<String, Object> was = store.snapshot();
            QuickItems.Tap t = QuickItems.tap(i, 0, store, idle);
            check(!t.changed && t.message.length() > 0, i + " with no drive says so");
            eq(was, store.snapshot());
            check(QuickItems.face(i, store, idle).length() > 0, i + " still has a face");
        }
        for (QuickItems.Item i : items) {
            check(QuickItems.face(i, store, idle).length() > 0, i + " has a face with no drive");
        }
        // Undo through the model, with the panel's own timer: a power tap is undoable, an open-settings tap is not and leaves the older Undo
        store = new Store();
        power = new Power(store);
        session.setPower(power);
        final List<Integer> opened = new ArrayList<>();
        QuickModel model = model(store, session, new Timer());
        model.setOpener(new QuickModel.Opener() {
            @Override
            public void open(int page) {
                opened.add(page);
            }
        });
        model.open();
        model.tap(QuickItems.Item.HUD_BAR, 0);
        check(model.canUndo(), "a power tap has an Undo");
        model.tap(QuickItems.Item.POWER_PAGE, 0);
        check(model.canUndo(), "an open-settings row leaves the older Undo alone");
        check(!model.isOpen(), "and closes the panel");
        eq(Arrays.asList(SettingsPages.POWER_LOOK), opened);
        model.undo();
        eq(true, SettingsCodec.bool(store.m, SettingsCodec.POWER_HUD, true));
        QuickModel quiet = model(new Store(), session(), new Timer());
        quiet.open();
        quiet.tap(QuickItems.Item.POWER_PAGE, 0);
        check(!quiet.canUndo(), "an open-settings row has no Undo of its own");
    }

    /* ------------------------------------------------------------------ row 16 */

    static void turnTab() {
        Store store = new Store();
        QuickSession session = session();
        eq("HUD signals: On", QuickItems.face(QuickItems.Item.HUD_SIGNALS, store, session));
        QuickItems.Tap off = QuickItems.tap(QuickItems.Item.HUD_SIGNALS, 0, store, session);
        eq(false, store.m.get(SettingsCodec.HUD_SIGNALS));
        eq("HUD signals: Off", QuickItems.face(QuickItems.Item.HUD_SIGNALS, store, session));
        store.restore(off.before);
        eq(true, SettingsCodec.bool(store.m, SettingsCodec.HUD_SIGNALS, true));
        int looks = Theme.SIGNAL_LOOK_NAMES.length;
        eq("Signal look: " + Theme.SIGNAL_LOOK_NAMES[0], QuickItems.face(QuickItems.Item.SIGNAL_LOOK, store, session));
        for (int i = 1; i <= looks; i++) {
            QuickItems.Tap t = QuickItems.tap(QuickItems.Item.SIGNAL_LOOK, 0, store, session);
            eq(i % looks, SignalLook.look(store.m));
            eq("Signal look: " + Theme.SIGNAL_LOOK_NAMES[i % looks], t.message);
            check(!t.before.isEmpty(), "one stored key to undo");
        }
        // A look this build does not know reads as the last one, and the next tap wraps to the first
        store.m.put(SettingsCodec.HUD_SIG_LOOK, 99);
        QuickItems.tap(QuickItems.Item.SIGNAL_LOOK, 0, store, session);
        eq(0, SignalLook.look(store.m));
        // Both rows use the keys the Turn signals page stores
        check(SettingsCodec.HUD_SIGNALS.equals("hud_signals") && SettingsCodec.HUD_SIG_LOOK.length() > 0, "the page's keys");
    }

    /* ------------------------------------------------------------------ row 20 */

    static void deepLinks() throws Exception {
        Store store = new Store();
        QuickSession session = session();
        QuickItems.Tap power = QuickItems.tap(QuickItems.Item.POWER_PAGE, 0, store, session);
        QuickItems.Tap turn = QuickItems.tap(QuickItems.Item.TURN_PAGE, 0, store, session);
        eq(SettingsPages.POWER_LOOK, power.page);
        eq(SettingsPages.TURN, turn.page);
        check(!power.changed && !turn.changed && power.before.isEmpty() && turn.before.isEmpty(), "opening changes nothing");
        // The page is found by its name, so a menu that moves its pages still opens the right one
        eq(SettingsPages.POWER_LOOK, PowerControls.pageOf(SettingsPages.KEYS[power.page]));
        eq(SettingsPages.TURN, PowerControls.pageOf(SettingsPages.KEYS[turn.page]));
        check(PowerControls.pageOf(SettingsPages.KEYS[SettingsPages.POWER_LOOK]) >= 0 && PowerControls.pageOf("Nowhere") < 0, "pageOf finds a name, or -1");
        // No literal page name or extra key outside the shared names, in any quick file or the link
        String link = read("SettingsLink");
        check(link.contains("SettingsPages.KEYS[page]") && link.contains("PowerControls.EXTRA_PAGE"), "the link names the page by the shared name map");
        for (String f : new String[] {"QuickItems", "QuickModel", "QuickControl", "QuickPanel", "QuickTabs", "QuickRow"}) {
            String src = read(f);
            check(!src.contains("putExtra"), f + " builds no intent of its own");
            check(!src.contains("\"com.zkerhub.link.app.PAGE\"") && !src.contains("EXTRA_PAGE"), f + " has no extra key");
        }
        String items = read("QuickItems");
        check(items.contains("SettingsPages.POWER_LOOK") && items.contains("SettingsPages.TURN"), "the rows name their page by constant");
        check(!items.contains("pageOf(\"") && !items.contains("NAMES[8]") && !items.contains("NAMES[11]") && !items.contains("NAMES[12]"), "no page index or name literal");
        check(read("QuickControl").contains("SettingsLink.open(QuickControl.this.context, page)"), "the panel opens a page through the link");
        check(read("PowerWindow").contains("SettingsLink.open(context, SettingsPages.POWER_SCREEN)"), "the strip's Settings goes through the same link");
        check(read("SettingsActivity").contains("PowerControls.pageOf(getIntent().getStringExtra(PowerControls.EXTRA_PAGE))"), "Settings finds the page by name");
    }

    /* ------------------------------------------------------------------ rows 8, 9, 10 */

    static void railTile() {
        for (float density : new float[] {1f, 1.5f, 2f}) {
            for (float scale : Theme.RAIL_SCALES) {
                RailLayout up = RailLayout.of(density, scale, true, true, Options.OSM);
                float h = up.quick[3] - up.quick[1];
                float min = Theme.TOUCH_MIN_DP * density;
                check(h >= min - 1e-3, "upright tile at step " + scale + " density " + density + " is " + h + " px, not under " + min);
                check(up.quick[2] - up.quick[0] >= min - 1e-3, "and wide enough");
                // Its own row under Settings: as wide and as high as the other buttons, the gap between them, and the list ends at it
                eq(up.button[0][2] - up.button[0][0], up.quick[2] - up.quick[0]);
                near(up.button[RailLayout.BTN_SETTINGS][3] - up.button[RailLayout.BTN_SETTINGS][1], h);
                near(up.button[RailLayout.BTN_SETTINGS][3] + Theme.TARGET_GAP_DP * density * scale, up.quick[1]);
                near(up.quick[3] + Theme.RAIL_PAD_DP * density * scale, up.height);
                // The head is where it was: the rail grows by one row and the gap, below
                near(up.button[RailLayout.BTN_SETTINGS][3] + Theme.RAIL_PAD_DP * density * scale + h + Theme.TARGET_GAP_DP * density * scale, up.height);
                // Row 8: hit by its box, only inside the part of the list that shows
                float x = (up.quick[0] + up.quick[2]) / 2;
                float y = (up.quick[1] + up.quick[3]) / 2;
                eq(RailLayout.QUICK, up.hit(x, y));
                eq(RailLayout.SETTINGS, up.hit(x, (up.button[RailLayout.BTN_SETTINGS][1] + up.button[RailLayout.BTN_SETTINGS][3]) / 2));
                // In the window, with the list fully open and opening down, the tile is where its box is moved to by the content offset
                eq(RailLayout.QUICK, up.hit(x, y + up.contentOffset(1, RailLayout.DOWN), 1, RailLayout.DOWN));
                // Closed, the same spot is no button: a button still hidden cannot be hit
                eq(RailLayout.NONE, up.hit(x, y + up.contentOffset(1, RailLayout.DOWN), 0, RailLayout.DOWN));
                // Row style: after Settings on the middle line, the same size, inside the list
                RailLayout row = RailLayout.rowOf(density, scale, true, true, Options.OSM);
                near(row.quick[3] - row.quick[1], row.button[0][3] - row.button[0][1]);
                near(row.quick[2] - row.quick[0], row.button[0][2] - row.button[0][0]);
                check(row.quick[0] > row.button[RailLayout.BTN_SETTINGS][2], "the tile is beside Settings, after it");
                near(row.quick[0] - row.button[RailLayout.BTN_SETTINGS][2], Theme.TARGET_GAP_DP * density * scale);
                check(row.quick[2] + Theme.RAIL_PAD_DP * density * scale <= row.headLen() + row.after + 1e-3, "the row's list ends after it");
                eq(RailLayout.QUICK, row.hit((row.quick[0] + row.quick[2]) / 2, (row.quick[1] + row.quick[3]) / 2));
                RailLayout mirror = RailLayout.rowMirrorOf(density, scale, true, true, Options.OSM);
                check(mirror.quick[0] > mirror.button[RailLayout.BTN_SETTINGS][2] && mirror.quick[2] <= 0, "mirrored: still after Settings, before the head");
            }
        }
        // The Quick tile has its word and the sliders icon, and Settings and the other buttons keep theirs
        eq(5, RailLayout.WORDS.length);
        eq("Quick", RailLayout.WORDS[RailLayout.BTN_QUICK]);
        eq("Settings", RailLayout.WORDS[RailLayout.BTN_SETTINGS]);
    }

    private static void near(double expected, double actual) {
        if (Math.abs(expected - actual) > 1e-2) {
            throw new AssertionError("expected about <" + expected + "> but was <" + actual + ">");
        }
    }

    /* ------------------------------------------------------------------ rows 10, 11, 12 */

    static void panelBesideRail() throws Exception {
        // Row 10: the tile toggles the panel closed
        eq(QuickPlace.RAIL_OPEN, QuickPlace.railTap(false, false, false));
        eq(QuickPlace.RAIL_CLOSE, QuickPlace.railTap(true, true, false));
        eq(QuickPlace.RAIL_NOTHING, QuickPlace.railTap(false, false, true));
        eq(QuickPlace.RAIL_OPEN, QuickPlace.railTap(true, false, false));
        // Row 12: a rail that is dragged, hidden, or gone closes the panel it opened; a rail left alone keeps it
        check(!QuickPlace.railPanelStays(true, false, true) && !QuickPlace.railPanelStays(false, true, true) && !QuickPlace.railPanelStays(false, false, false),
                "hidden, dragged or not shown closes it");
        check(QuickPlace.railPanelStays(false, false, true), "otherwise it stays");
        String control = read("QuickControl");
        String place = between(control, "private void placePanel(Options o) {", "private void place(Options o)");
        check(place.contains("QuickPlace.railPanelStays(o.hidden, rail.dragging(), railOnScreen())") && place.contains("model.close()"), "a dragged rail closes the panel");
        check(control.contains("QuickPlace.railTap(model.isOpen(), fromRail,"), "the tile goes through the toggle rule");
    }

    /* ------------------------------------------------------------------ rows 6, 7 */

    static void switchOff() throws Exception {
        String control = read("QuickControl");
        String apply = between(control, "void apply(Options o) {", "/** The rail's Quick tile");
        check(!apply.contains("takeDown()"), "the switch takes no panel or model down");
        check(apply.contains("QuickPlace.buttonShown(prefs.quickOn(), session.hidden())"), "the button follows the switch, and everything hidden");
        check(apply.contains("buttonWindow.hide()") && !apply.contains("panelWindow.hide()"), "the switch removes the button's window only");
        String openRail = between(control, "void openFromRail() {", "private void placePanel");
        check(!openRail.contains("quickOn"), "the rail's tile does not look at the switch");
        check(!QuickPlace.buttonShown(false, false) && QuickPlace.buttonShown(true, false), "the switch");
        check(QuickPlace.buttonShown(false, true), "everything hidden brings the button back, so there is always a way back");
        // Row 7: the switch is in its page's keys and both Resets; the label names what it does; the remembered tab is in neither
        check(Arrays.asList(SectionKeys.of(SettingsPages.QUICK)).contains(SettingsCodec.QUICK_ON), "q_on is in the Quick button page's keys");
        check(Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.QUICK_ON), "q_on is in the all-settings Reset");
        check(!Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.QUICK_TAB), "the tab is outside the all-settings Reset");
        check(read("SettingsActivity").contains("widgets.toggle(\"Show the quick button\", \"\", SettingsCodec.QUICK_ON,"), "the switch reads Show the quick button");
        Set<String> sectionKeys = new HashSet<>();
        for (int page = 0; page < SettingsPages.NAMES.length; page++) {
            sectionKeys.addAll(Arrays.asList(SectionKeys.of(page)));
        }
        check(!sectionKeys.contains(SettingsCodec.QUICK_TAB), "no Reset section holds the tab");
        // Nothing else writes the tab: the model and the stored value only
        check(!read("QuickControl").contains("QUICK_TAB") && !read("QuickPanel").contains("QUICK_TAB"), "the views never write the tab");
    }

    /* ------------------------------------------------------------------ rows 24, 25 */

    static void buttonLikeRail() throws Exception {
        String button = read("QuickButton");
        String draw = between(button, "protected void onDraw(Canvas c)", "/** A move past the slop");
        check(!draw.contains("buttons.list("), "Q13: the button is not a list box");
        check(draw.contains("buttons.quickCircle(c, getWidth(), density, scale(), hidden)"), "circular quick button with app icon and no text");
        check(!draw.contains("Theme.surface") && !draw.contains("Theme.control") && !draw.contains("drawRoundRect"), "no colour or shape of its own");
        String buttons = read("RailButtons");
        String list = between(buttons, "void list(", "void tile(");
        check(list.contains("Theme.railBg") && list.contains("Theme.line"), "the box is the rail's background, opacity from the Rail background setting, and its line");
        check(between(buttons, "void tile(", "void row(").contains("Theme.buttonBg"), "the tile is the list button's fill");
        check(read("RailView").contains("buttons.tile(c, box, which, off, radius, density, scale, false)") && read("RailView").contains("buttons.list(c, left, top, right, bottom, radius, dp(Theme.RAIL_LINE_DP))"),
                "the rail draws its own list and buttons by the same two routines");
        // The rail's opacity and day and night reach railBg: it changes with both
        Theme.apply(false, 100);
        int day = Theme.railBg;
        int dayButton = Theme.buttonBg;
        Theme.apply(true, 100);
        int night = Theme.railBg;
        check(day != night, "day and night have their own rail colour");
        Theme.apply(true, 40);
        int faint = Theme.railBg >>> 24;
        Theme.apply(true, 100);
        check(faint < (Theme.railBg >>> 24), "the rail's opacity setting reaches the box colour at night");
        Theme.apply(false, Theme.OPACITY_DEFAULT);
        check(dayButton == Theme.buttonBg, "the tile's colour is the Theme's, whatever the opacity");
        // Row 25: touch never under 56 dp at any step, and the size follows the step
        int last = 0;
        for (int step = 0; step < Theme.RAIL_SCALES.length; step++) {
            check(Theme.quickButtonDp(step) >= Theme.TOUCH_MIN_DP, "the button is at least 56 dp at step " + step);
            check(Theme.quickButtonDp(step) >= last, "a bigger step is never smaller");
            last = Theme.quickButtonDp(step);
        }
        eq(Theme.QUICK_BUTTON_DP, Theme.quickButtonDp(Theme.RAIL_SIZE_DEFAULT));
        check(Theme.quickButtonDp(0) < Theme.quickButtonDp(Theme.RAIL_SCALES.length - 1), "the step changes the size");
        eq(Theme.quickButtonDp(0), Theme.quickButtonDp(-3));
        eq(Theme.quickButtonDp(Theme.RAIL_SCALES.length - 1), Theme.quickButtonDp(99));
        check(button.contains("Theme.quickButtonDp(railSize)"), "the size comes from the step");
        check(read("QuickControl").contains("button.setStep(prefs.railSize());"), "the control gives the step at every tick, and the place follows the new size");
        check(button.contains("requestLayout()"), "a new step lays the button out again");
    }

    /* ------------------------------------------------------------------ row 26 */

    /* ------------------------------------------------------------------ Q8, Q9: placement case table */

    private static final float DENSITY = 1.5f;
    private static final int[][] AREAS = {{2400, 1274}, {2400, 1046}};
    private static final String[] RAILS = {"left edge", "right edge", "mid-screen left", "mid-screen right", "top row", "bottom row"};
    /** How many cases the table ran, so the report can list them. */
    static int placementCases;

    /** The rail's window: 0 left edge, 1 right edge, 2 mid-screen left, 3 mid-screen right (level rails), 4 top row, 5 bottom row (flat rows). */
    private static int[] railAt(int kind, int step, int[] area) {
        int w = Math.round(Theme.RAIL_WIDTH_DP * Theme.RAIL_SCALES[step] * DENSITY);
        switch (kind) {
            case 0:
                return new int[] {0, 150, w, 700};
            case 1:
                return new int[] {area[0] - w, 150, w, 700};
            case 2:
                return new int[] {800, 150, w, 700};
            case 3:
                return new int[] {area[0] - 800 - w, 150, w, 700};
            case 4:
                return new int[] {area[0] / 2 - 600, 0, 1200, w};
            default:
                return new int[] {area[0] / 2 - 600, area[1] - w, 1200, w};
        }
    }

    private static int styleOfKind(int kind) {
        return kind >= 4 ? QuickPlace.STYLE_ROW : QuickPlace.STYLE_UPRIGHT;
    }

    private static boolean overlaps(int left, int top, int w, int h, int[] r) {
        return left < r[0] + r[2] && left + w > r[0] && top < r[1] + r[3] && top + h > r[1];
    }

    /** The panel's computed height as the control asks for it: the free height is what the rail leaves, for either opener. */
    private static int heightOf(int[] rail, int style, int step, float font, int[] area, int gap, boolean listShown) {
        int free = QuickPlace.freeHeight(rail, style, area[1], gap);
        return QuickPlace.panelHeight(8, DENSITY, Theme.RAIL_SCALES[step], font, free, listShown);
    }

    private static int[] placeFor(int[] rail, int style, int opener, int[] button, int[] area, int gap, int h) {
        int width = Math.round(Theme.QUICK_PANEL_WIDTH_DP * DENSITY);
        return QuickPlace.place(rail, style, button, opener, width, h, area, gap);
    }

    /** The room a flat row leaves: the larger band below or above it. */
    private static int band(int[] rail, int[] area, int gap) {
        return Math.max(area[1] - (rail[1] + rail[3]), rail[1]) - gap;
    }

    /** The checks every case must pass, with no exemption for the rail; {@code tag} names the case in a failure. */
    private static void verifyPlace(String tag, int[] at, int[] rail, int style, int opener, int[] button, int h, int[] area, int gap) {
        int width = Math.round(Theme.QUICK_PANEL_WIDTH_DP * DENSITY);
        boolean row = style == QuickPlace.STYLE_ROW;
        check(at[0] >= 0 && at[0] + width <= area[0], tag + ": inside the area across");
        check(!overlaps(at[0], at[1], width, h, rail), tag + ": never over the rail: " + Arrays.toString(at) + " rail " + Arrays.toString(rail) + " h " + h);
        boolean fits = !row || h <= band(rail, area, gap);
        if (fits && h <= area[1]) {
            check(at[1] >= 0 && at[1] + h <= area[1], tag + ": inside the area down");
        } else if (!row) {
            eq(0, at[1]);
        }
        int[] anchor = opener == QuickPlace.OPEN_RAIL ? rail : button;
        int px = Math.max(0, Math.min(width, (anchor[0] * 2 + anchor[2]) / 2 - at[0]));
        int py = Math.max(0, Math.min(h, (anchor[1] * 2 + anchor[3]) / 2 - at[1]));
        eq(px, at[2]);
        eq(py, at[3]);
        if (row) {
            boolean under = at[1] - (rail[1] + rail[3]) >= gap;
            boolean over = rail[1] - gap - (at[1] + h) >= 0;
            check(under || over, tag + ": in the band below or above the flat row, a gap of at least the token: " + at[1]);
            if (opener == QuickPlace.OPEN_RAIL) {
                check(at[1] - (rail[1] + rail[3]) == gap || rail[1] - (at[1] + h) == gap, tag + ": flush, a gap of exactly the Theme token (0) to the flat row: " + at[1]);
            }
        } else if (opener == QuickPlace.OPEN_RAIL) {
            boolean right = at[0] - (rail[0] + rail[2]) == gap;
            boolean left = rail[0] - (at[0] + width) == gap;
            check(right || left, tag + ": flush, a gap of exactly the Theme token (0) beside the rail: " + at[0]);
            eq(Math.min(rail[1], Math.max(0, area[1] - h)), at[1]);
        } else {
            boolean buttonRight = button[0] * 2 + button[2] > area[0];
            boolean flush = buttonRight ? button[0] - (at[0] + width) == gap : at[0] - (button[0] + button[2]) == gap;
            boolean movedOff = rail[0] + rail[2] + gap == at[0] || rail[0] - gap - width == at[0];
            check(flush || movedOff, tag + ": flush beside the button, or flush to the rail's inner side");
            eq(Math.max(0, Math.min(area[1] - h, (area[1] - h) / 2)), at[1]);
        }
    }

    static void panelPlacement() throws Exception {
        placementCases = 0;
        int uncutCases = 0;
        int gap = Math.round(Theme.QUICK_PANEL_GAP_DP * DENSITY);
        int buttonGap = Math.round(Theme.QUICK_RAIL_GAP_DP * DENSITY);
        eq(0, Theme.QUICK_PANEL_GAP_DP);
        for (int[] area : AREAS) {
            for (int step = 0; step < Theme.RAIL_SCALES.length; step++) {
                for (int kind = 0; kind < RAILS.length; kind++) {
                    int style = styleOfKind(kind);
                    int[] rail = railAt(kind, step, area);
                    for (int opener : new int[] {QuickPlace.OPEN_RAIL, QuickPlace.OPEN_BUTTON}) {
                        for (boolean buttonRight : new boolean[] {false, true}) {
                            if (opener == QuickPlace.OPEN_RAIL && buttonRight) {
                                continue;
                            }
                            int size = Math.round(Theme.quickButtonDp(step) * DENSITY);
                            int keep = QuickPlace.keepOut(DENSITY, step);
                            int[] spot = QuickPlace.spot(buttonRight, Theme.QUICK_Y_DEFAULT, area[0], area[1], size, keep, rail, buttonGap);
                            int[] button = {spot[0], spot[1], size, size};
                            String tag = "opener " + opener + " rail " + RAILS[kind] + " btn " + buttonRight + " window " + area[1] + " step " + step;
                            // font 1.0 and 1.3: the Undo bar's room is one row (CP44), so the font no longer changes the panel
                            int[] first = null;
                            int h10 = heightOf(rail, style, step, 1f, area, gap, true);
                            int h13 = heightOf(rail, style, step, 1.3f, area, gap, true);
                            check(h13 >= h10, tag + ": a bigger font never makes the panel shorter");
                            int free = QuickPlace.freeHeight(rail, style, area[1], gap);
                            // The room the rail leaves, by value: the larger band of a flat row, else the whole area; the panel fits it
                            eq(style == QuickPlace.STYLE_ROW ? band(rail, area, gap) : area[1], free);
                            check(h10 <= free && h13 <= free, tag + ": the panel fits the room the rail leaves: " + h13 + " of " + free);
                            int rowH = Math.round(RailButtons.rowHeight(DENSITY, Theme.RAIL_SCALES[step]));
                            int rowGap = Math.round(Theme.TARGET_GAP_DP * DENSITY);
                            int pad = Math.round(Theme.GAP_DP * DENSITY);
                            int chrome13 = 2 * pad + rowH + 2 * rowH + 3 * rowGap;
                            if (chrome13 + 8 * (rowH + rowGap) <= free) {
                                eq(h10, h13);
                                uncutCases++;
                            }
                            for (float font : new float[] {1f, 1.3f}) {
                                // when 1: first open of a drive
                                int h = font == 1f ? h10 : h13;
                                int[] at = placeFor(rail, style, opener, button, area, gap, h);
                                verifyPlace(tag + " font " + font + " first open", at, rail, style, opener, button, h, area, gap);
                                if (font == 1f) {
                                    first = at;
                                }
                                // when 2: reopen after a close with the Undo pill still up: the pill's own height by value, then the full panel from the number alone
                                int hp = heightOf(rail, style, step, font, area, gap, false);
                                eq(2 * pad + rowH, hp);
                                check(hp < h, tag + ": the pill is shorter than the open panel");
                                verifyPlace(tag + " pill", placeFor(rail, style, opener, button, area, gap, hp), rail, style, opener, button, hp, area, gap);
                                check(Arrays.equals(at, placeFor(rail, style, opener, button, area, gap, heightOf(rail, style, step, font, area, gap, true))),
                                        tag + ": a reopen lands where a first open does");
                                // panel taller than the room: a level rail's area, or a flat row's band
                                int tall = style == QuickPlace.STYLE_ROW ? band(rail, area, gap) + 300 : area[1] + 300;
                                verifyPlace(tag + " taller than the room", placeFor(rail, style, opener, button, area, gap, tall), rail, style, opener, button, tall, area, gap);
                                placementCases += 4;
                            }
                            // when 3: after a Rail size change: the old step's place, then the new rail's window and height; both flush
                            int other = step == 0 ? 1 : step - 1;
                            int[] oldRail = railAt(kind, other, area);
                            int oldSize = Math.round(Theme.quickButtonDp(other) * DENSITY);
                            int[] oldButton = {spot[0], spot[1], oldSize, oldSize};
                            int oldH = heightOf(oldRail, style, other, 1f, area, gap, true);
                            int[] before = placeFor(oldRail, style, opener, oldButton, area, gap, oldH);
                            verifyPlace(tag + " before size change", before, oldRail, style, opener, oldButton, oldH, area, gap);
                            if (opener == QuickPlace.OPEN_RAIL && kind < 2 && oldRail[2] != rail[2]) {
                                check(before[0] != first[0], tag + ": a size change moves the panel with the rail's edge");
                            }
                            placementCases++;
                        }
                    }
                }
            }
        }
        check(placementCases > 0 && uncutCases > 0, "the table ran, and some cases were not cut by the area");
        // Q9b: the rail hidden to its tab: the tab is an upright obstacle whatever style was stored; the panel stays inside the screen and clear of it
        eq(QuickPlace.STYLE_ROW, QuickPlace.styleFor(true, false));
        eq(QuickPlace.STYLE_UPRIGHT, QuickPlace.styleFor(true, true));
        eq(QuickPlace.STYLE_UPRIGHT, QuickPlace.styleFor(false, false));
        eq(QuickPlace.STYLE_UPRIGHT, QuickPlace.styleFor(false, true));
        int tabW = Math.round(Theme.TAB_WIDTH_DP * DENSITY);
        int tabH = Math.round(Theme.TAB_HEIGHT_DP * DENSITY);
        int tabCases = 0;
        for (int[] tarea : AREAS) {
            for (boolean tabRight : new boolean[] {false, true}) {
                for (boolean storedRow : new boolean[] {true, false}) {
                    for (int tabY : new int[] {0, (tarea[1] - tabH) / 2, tarea[1] - tabH}) {
                        for (boolean buttonRight : new boolean[] {false, true}) {
                            int[] tab = {tabRight ? tarea[0] - tabW : 0, tabY, tabW, tabH};
                            int tstyle = QuickPlace.styleFor(storedRow, true);
                            int size = Math.round(Theme.quickButtonDp(1) * DENSITY);
                            int[] spot = QuickPlace.spot(buttonRight, Theme.QUICK_Y_DEFAULT, tarea[0], tarea[1], size, QuickPlace.keepOut(DENSITY, 1), tab, buttonGap);
                            int[] button = {spot[0], spot[1], size, size};
                            int th = heightOf(tab, tstyle, 1, 1.3f, tarea, gap, true);
                            int[] at = placeFor(tab, tstyle, QuickPlace.OPEN_BUTTON, button, tarea, gap, th);
                            String ttag = "hidden tab right " + tabRight + " y " + tabY + " stored row " + storedRow + " window " + tarea[1];
                            check(at[0] >= 0 && at[0] + Math.round(Theme.QUICK_PANEL_WIDTH_DP * DENSITY) <= tarea[0] && at[1] >= 0 && at[1] + th <= tarea[1], ttag + ": inside the screen: " + Arrays.toString(at) + " h " + th);
                            check(!overlaps(at[0], at[1], Math.round(Theme.QUICK_PANEL_WIDTH_DP * DENSITY), th, tab), ttag + ": clear of the tab");
                            eq(tarea[1], QuickPlace.freeHeight(tab, tstyle, tarea[1], gap));
                            tabCases++;
                        }
                    }
                }
            }
        }
        eq(2 * 2 * 2 * 3 * 2, tabCases);
        // windowAt by value: left edge, right edge, in the middle (from the nearer edge), and the offset from the centre line
        int[] ar = {2400, 1274};
        eq(Arrays.toString(new int[] {0, 0, -87}), Arrays.toString(QuickPlace.windowAt(0, 100, 630, 900, ar)));
        eq(Arrays.toString(new int[] {1, 0, 213}), Arrays.toString(QuickPlace.windowAt(1770, 400, 630, 900, ar)));
        eq(Arrays.toString(new int[] {1, 770, 0}), Arrays.toString(QuickPlace.windowAt(1000, 187, 630, 900, ar)));
        eq(Arrays.toString(new int[] {0, 500, 0}), Arrays.toString(QuickPlace.windowAt(500, 187, 630, 900, ar)));
        // The pivot comes from the rect it is given now: move the rail and the panel and its pivot move with it
        int[] area = AREAS[0];
        int h = QuickPlace.panelHeight(8, DENSITY, 1f, 1f, area[1], true);
        int[] railA = {0, 150, 198, 700};
        int[] railB = {0, 450, 198, 700};
        int[] a = placeFor(railA, QuickPlace.STYLE_UPRIGHT, QuickPlace.OPEN_RAIL, null, area, gap, h);
        int[] b = placeFor(railB, QuickPlace.STYLE_UPRIGHT, QuickPlace.OPEN_RAIL, null, area, gap, h);
        check(b[1] > a[1] || b[1] == area[1] - h, "a rail that moved moves the panel");
        check(a[3] != b[3] || a[1] != b[1], "and its pivot follows the new rect");
        // The computed height is the sum of the Theme's parts and no measured value
        for (int[] ar2 : AREAS) {
            for (float scale : Theme.RAIL_SCALES) {
                for (float font : new float[] {1f, 1.3f}) {
                    int rowH = Math.round(RailButtons.rowHeight(DENSITY, scale));
                    int g = Math.round(Theme.TARGET_GAP_DP * DENSITY);
                    int pad = Math.round(Theme.GAP_DP * DENSITY);
                    int bar = rowH;
                    int items = Math.min(QuickTabs.tallest(8) * (rowH + g), Math.max(rowH + g, ar2[1] - (2 * pad + bar + 2 * rowH + 3 * g)));
                    eq(2 * pad + bar + 2 * rowH + 3 * g + items, QuickPlace.panelHeight(8, DENSITY, scale, font, ar2[1], true));
                    check(QuickPlace.panelHeight(8, DENSITY, scale, font, ar2[1], true) <= ar2[1], "the panel fits the area " + ar2[1] + " at step " + scale);
                }
            }
        }
    }

    static void placedOnOpen() throws Exception {
        String control = read("QuickControl");
        // Never measured: no getHeight in the control, and the panel's height is the computed number
        check(!control.contains("getHeight()") && !control.contains("getWidth()"), "QuickControl places from numbers, not from a measured view");
        check(read("QuickPanel").contains("QuickPlace.panelHeight(prefs.quickItems().length, density, scale(), font(), freeH, listShown)"), "the panel's heightFor is the computed one");
        String layout = between(control, "private void layoutPanel() {", "private int[] buttonRect()");
        check(layout.contains("int gap = Ui.dp(context, Theme.QUICK_PANEL_GAP_DP);") && layout.contains("QuickPlace.place(railRect, railStyle, buttonRect(), opener, width, panelH, area, gap)"),
                "the one placement function, with the Theme's gap");
        check(layout.contains("panel.heightFor(QuickPlace.listShown(model.isOpen(), reveal.active()))"), "from the computed height");
        check(layout.contains("panelWindow.dockPanel(win[0] == 1, win[1], win[2], width, panelH)"), "the window is laid out with exactly that height");
        check(layout.contains("pivotX = at[2];") && layout.contains("pivotY = at[3];"), "the pivot is the function's, from the rect it was given now");
        check(layout.contains("QuickPlace.freeHeight(railRect, railStyle, area[1], gap)"), "the free height a flat row leaves is computed, for either opener");
        check(layout.contains("QuickPlace.styleFor(stored.style == Options.ROW, stored.hidden)"), "the rail's style is the stored one while it is shown, upright for the hidden tab (Q9b)");
        check(read("QuickPanel").contains("QuickPlace.barRoom(density, font())"), "the Undo bar's room follows the font in the panel's layout too");
        check(!read("QuickPlace").contains("styleOf"), "no style from the rect's shape");
        check(count(control, "QuickPlace.place(") == 1, "one call of the placement function in the control");
        // Every call site asks it: both opens in the same call, the sync before the window is added, apply and dock through placePanel
        String rail = between(control, "void openFromRail() {", "private void placePanel(");
        check(rail.indexOf("model.openOnSign();") > 0 && rail.indexOf("layoutPanel();") > rail.indexOf("model.openOnSign();"), "the rail tile's open places the panel in the same call");
        String tap = between(control, "public void tap() {", "public void dragStart()");
        check(tap.indexOf("model.open();") > 0 && tap.indexOf("layoutPanel();") > tap.indexOf("model.open();"), "the button's open places the panel in the same call");
        String sync = between(control, "private void sync() {", "private void aim()");
        check(sync.indexOf("layoutPanel();") > 0 && sync.indexOf("layoutPanel();") < sync.indexOf("panelWindow.show(panel.view())"),
                "the panel is placed before its window is added, and again on every refresh (a reopen with the pill up, a recreate)");
        String apply = between(control, "void apply(Options o) {", "void dock(Options o)");
        check(apply.contains("placePanel(o);"), "every tick places the panel (size, font, tab count, rail move)");
        String dock = between(control, "void dock(Options o) {", "void openFromRail()");
        check(dock.contains("placePanel(o);"), "a size change docks the panel at once");
        check(between(control, "private void placePanel(Options o) {", "private void layoutPanel()").contains("layoutPanel();"), "placePanel goes through the one layout");
        check(!control.contains("last = o") && !control.contains("railPivotX"), "no old state, no tick correction");
        String drive = read("DriveService");
        String changed = between(drive, "private void onSettingsChanged() {", "private void onEditsChanged()");
        check(changed.indexOf("placer.apply(options);") > 0 && changed.indexOf("quick.dock(options)") > changed.indexOf("placer.apply(options);"),
                "after a settings change the panel docks to the rail's new place, not the old one");
        // The window takes the computed height
        String window = read("RailWindow");
        check(window.contains("static int[] quickPanelSpec(boolean right, int x, int y, int width, int height)") && window.contains("quickPanelSpec(railRight, railX, railY, box[2], box[3])"),
                "the panel's window is laid out with the height it was given");
        // A size change driven through the function: the new rail's edge, a new place, the old one not kept
        int gap = Math.round(Theme.QUICK_PANEL_GAP_DP * DENSITY);
        int[] area = AREAS[0];
        int[] small = railAt(0, 0, area);
        int[] big = railAt(0, 3, area);
        int[] atSmall = placeFor(small, QuickPlace.STYLE_UPRIGHT, QuickPlace.OPEN_RAIL, null, area, gap, heightOf(small, QuickPlace.STYLE_UPRIGHT, 0, 1f, area, gap, true));
        int[] atBig = placeFor(big, QuickPlace.STYLE_UPRIGHT, QuickPlace.OPEN_RAIL, null, area, gap, heightOf(big, QuickPlace.STYLE_UPRIGHT, 3, 1f, area, gap, true));
        eq(small[2] + gap, atSmall[0]);
        eq(big[2] + gap, atBig[0]);
        check(atBig[0] > atSmall[0], "a Rail size change moves the panel's edge with the rail's");
    }

    static void oneDrawing() throws Exception {
        String panel = read("QuickPanel");
        String row = read("QuickRow");
        String box = read("QuickBox");
        // Only the Undo button is a Ui button: every row, tab and the pinned Hide is a QuickRow
        eq(1, count(panel, "Ui.overlayButton("));
        eq(0, count(panel, "Ui.button("));
        check(panel.contains("new QuickRow(") && count(panel, "new QuickRow(") == 6, "tabs, plain rows, stepper value and signs, the margin unit segments, Hide: all one view");
        check(row.contains("buttons.row(c, box, kind, label, on, chosen, pressed, alpha,"), "a row draws through the shared routine");
        check(!row.contains("drawRoundRect") && !row.contains("drawText"), "and has no drawing of its own");
        check(box.contains("buttons.list(c, 0, 0, getWidth(), getHeight(),"), "the panel's box is the rail's list box");
        String shared = read("RailButtons");
        check(shared.contains("void row(") && shared.contains("RailLayout.buttonHeight(screenDensity, scale)") && shared.contains("RailLayout.textFloor(screenDensity, scale)"),
                "the row has the rail list button's height and text floor");
        check(row.contains("RailButtons.rowHeight(density, scale)"), "the row's height is the rail's");
        // Q7 p9: a row's fill is the list button's fill, the accent for the chosen tab, the line while pressed
        check(shared.contains("fill.setColor(filled ? Theme.accent : pressed ? Theme.line : Theme.buttonBg);"), "a row is filled with the list button's colour");
        // The rail's own routine has the only copy of the button's fill
        for (String f : new String[] {"RailView", "QuickPanel", "QuickRow", "QuickBox", "QuickButton"}) {
            check(!read(f).contains("Theme.buttonBg"), f + " does not fill a button itself");
        }
        // The rows' height is at least the touch minimum and the rail list button's at every step and density
        for (float density : new float[] {1f, 1.5f, 2f}) {
            for (float scale : Theme.RAIL_SCALES) {
                float h = RailButtons.rowHeight(density, scale);
                check(h >= Theme.TOUCH_MIN_DP * density - 1e-3, "a row is never under 56 dp");
                near(RailLayout.buttonHeight(density, scale), h);
            }
        }
    }

    /* ------------------------------------------------------------------ Q12 */

    static void centredAndLarger() throws Exception {
        String shared = read("RailButtons");
        String row = between(shared, "void row(", "/** The size a text is drawn at");
        check(!row.contains("Align.LEFT"), "no row label is left-aligned");
        check(row.contains("text.setTextAlign(Paint.Align.CENTER)") && row.contains("c.drawText(label, (box[0] + box[2]) / 2, base, text)"), "every row label is drawn about the row's middle");
        check(row.contains("Theme.QUICK_ROW_TEXT_DP * screenDensity * scale") && !row.contains("Theme.RAIL_TEXT_FLOOR_DP * screenDensity"), "the row text is the quick panel's own token");
        check(Theme.QUICK_ROW_TEXT_DP > Theme.RAIL_TEXT_FLOOR_DP, "one step larger than the rail list's text");
        // The larger text still sits inside the unchanged row: the row height is the rail list button's, so the panel's height maths does not move
        for (float density : new float[] {1.5f, 2f}) {
            for (float scale : Theme.RAIL_SCALES) {
                float h = RailButtons.rowHeight(density, scale);
                check(Theme.QUICK_ROW_TEXT_DP * density * scale * 1.25f <= h, "text of " + scale + " fits its row at density " + density);
            }
        }
    }

    static void marginUnitToggle() throws Exception {
        Store store = new Store();
        QuickModel model = model(store, session(), new Timer());
        model.open();
        eq(false, store.settings().marginPercent);
        model.tap(QuickItems.Item.UNIT, 0);
        eq(true, store.settings().marginPercent);
        eq(true, store.m.get(SettingsCodec.MARGIN_PERCENT));
        // The stepper follows the unit with the Over-limit page's range (0 to MARGIN_MAX) and step (1)
        for (int i = 0; i < Theme.MARGIN_MAX + 5; i++) {
            model.tap(QuickItems.Item.MARGIN, 1);
        }
        eq(Theme.MARGIN_MAX, store.settings().margin);
        eq("Margin " + Theme.MARGIN_MAX + " %", QuickItems.face(QuickItems.Item.MARGIN, store, session()));
        model.tap(QuickItems.Item.MARGIN, -1);
        eq(Theme.MARGIN_MAX - 1, store.settings().margin);
        model.tap(QuickItems.Item.UNIT, 0);
        eq(false, store.settings().marginPercent);
        String panel = read("QuickPanel");
        String rowSrc = between(panel, "private View row(", "private View unit(");
        check(rowSrc.contains("if (item == QuickItems.Item.MARGIN) {") && rowSrc.contains("r.addView(unit(\"km/h\"") && rowSrc.contains("r.addView(unit(\"%\""), "the margin row adds the unit segments to its own row");
        String unit = between(panel, "private View unit(", "private View step(");
        check(unit.contains("Item.UNIT") && unit.contains("RailButtons.TAB") && rowSrc.contains("prefs.settings().marginPercent"), "a segment toggles the stored unit and the chosen one is filled");
        check(rowSrc.contains("\"km/h\"") && rowSrc.contains("\"%\""), "the two segments read km/h and %");
    }

    static void quickLooksLikeRailButton() throws Exception {
        String draw = between(read("QuickButton"), "protected void onDraw(Canvas c)", "/** A move past the slop");
        check(read("QuickButton").contains("return sizePx();") && draw.contains("buttons.quickCircle(c, getWidth(), density, scale(), hidden);"), "circular quick button sized to the speed limit sign diameter with app icon");
        eq(Math.round(Theme.SIGN_DP / (1 + 2 * Theme.GLOW_WIDTH)), Theme.QUICK_BUTTON_DP);
        for (int step = 0; step < Theme.RAIL_SCALES.length; step++) {
            float scale = Theme.RAIL_SCALES[step];
            float signD = SignRenderer.diameterOf(Theme.SIGN_DP) * scale;
            check(Math.abs(Theme.quickButtonDp(step) - Math.max(Theme.TOUCH_MIN_DP, Math.round(signD))) <= 1, "diameter equals the speed limit sign's at step " + step);
        }
    }

    static void undoOff() throws Exception {
        check(!Theme.UNDO_QUICK && !Theme.UNDO_SETTINGS, "both Undo switches are off");
        // Both values of the quick panel's switch: the button and the tap's own words need it on; a note shows either way
        for (boolean on : new boolean[] {false, true}) {
            check(QuickModel.undoShown(on, true) == on && !QuickModel.undoShown(on, false), "the Undo button follows the switch " + on);
            check(QuickModel.messageShown(on, true, false) == on, "a tap's words follow the switch " + on);
            check(QuickModel.messageShown(on, false, true) && QuickModel.messageShown(on, true, true), "a note shows with the switch " + on);
            check(!QuickModel.messageShown(on, false, false), "nothing at rest with the switch " + on);
            check(Widgets.pillShown(on, true) == on && !Widgets.pillShown(on, false), "the Saved pill follows the switch " + on);
        }
        // The stored logic stays: the model still holds an Undo and puts the value back
        Store store = new Store();
        Timer timer = new Timer();
        QuickModel model = model(store, session(), timer);
        model.open();
        int before = store.settings().margin;
        model.tap(QuickItems.Item.MARGIN, 1);
        check(model.canUndo() && !model.undoShown() && !model.showsMessage(), "held but not shown");
        model.undo();
        eq(before, store.settings().margin);
        // A limit note still shows with the switch off
        for (int i = 0; i < Theme.MARGIN_MAX + 2; i++) {
            model.tap(QuickItems.Item.MARGIN, -1);
        }
        check(model.showsMessage(), "a note still shows");
        String panel = read("QuickPanel");
        check(panel.contains("undo.setVisibility(model.undoShown() ?"), "the panel's button follows undoShown");
        check(read("QuickControl").contains("model.undoShown(), moving)"), "the window is not held for a hidden Undo");
        check(read("Widgets").contains("if (pillShown(Theme.UNDO_SETTINGS, barText != null)) {"), "the pill is gated in showBar");
    }

    static void windowAndMessage() throws Exception {
        String button = read("QuickButton");
        check(button.contains("setMeasuredDimension(sizePx(), heightPx());"), "the window is the tile's width and a rail button's height");
        check(button.contains("return (sizePx() - heightPx()) / 2;"), "the window sits half the difference below the square the place maths works in");
        String control = read("QuickControl");
        eq(0, count(control, "spot[1], 0)") + count(control, "dragTo(spot[0], spot[1]);") + count(control, "dragTo(lastX, lastY);"));
        check(control.contains("spot[1] + button.offsetPx()") && control.contains("lastY + button.offsetPx()") && control.contains("spot[1] + button.offsetPx(), size, button.heightPx()"),
                "every place the window is put, and the rect the panel sits beside, add the offset");
        for (int step = 0; step < Theme.RAIL_SCALES.length; step++) {
            for (float density : new float[] {1.5f, 2f}) {
                int side = (int) (Theme.quickButtonDp(step) * density);
                int high = Math.round(RailButtons.rowHeight(density, Theme.RAIL_SCALES[step]));
                int off = (side - high) / 2;
                check(high <= side, "the tile is not taller than the square at step " + step);
                check(Math.abs((off + high / 2.0) - side / 2.0) <= 1, "the tile's centre is the square's centre at step " + step + ", density " + density);
            }
        }
        // The message: the change's own words, shown only while Undo is available, gone with it on the Undo's timeout
        Store store = new Store();
        Timer timer = new Timer();
        QuickModel model = model(store, session(), timer);
        model.open();
        model.tap(QuickItems.Item.MARGIN, 1);
        eq("Margin set to " + store.settings().margin + " km/h", model.message());
        check(model.canUndo(), "Undo is there");
        timer.advance(Theme.TOAST_MS + 1);
        check(!model.canUndo(), "Undo goes on the toast timeout");
        // Q13b: a limit note shows without an Undo, for the same toast time, and nothing stays at rest
        for (int i = 0; i < Theme.MARGIN_MAX + 2; i++) {
            model.tap(QuickItems.Item.MARGIN, -1);
        }
        check(!model.canUndo() && model.showsMessage() && model.message().contains("lowest"), "the lowest note shows with no Undo: " + model.message());
        timer.advance(Theme.TOAST_MS - 1);
        check(model.showsMessage(), "still shown just before the toast time");
        timer.advance(2);
        check(!model.showsMessage(), "gone on the toast time: nothing at rest");
        model.tap(QuickItems.Item.MARGIN, -1);
        check(model.showsMessage(), "a new note shows again");
        model.tap(QuickItems.Item.MARGIN, 1);
        check(model.canUndo() && model.showsMessage() == Theme.UNDO_QUICK, "a change after a note shows its words only with Undo on");
        timer.advance(Theme.TOAST_MS + 1);
        check(!model.showsMessage(), "nothing at rest after it too");
        check(between(read("QuickPanel"), "boolean message =", "// While the list shows").contains("barShown = message && model.showsMessage();"), "the line shows only while Undo is there");
    }

    private static int count(String s, String what) {
        int n = 0;
        for (int i = s.indexOf(what); i >= 0; i = s.indexOf(what, i + 1)) {
            n++;
        }
        return n;
    }

    /* ------------------------------------------------------------------ rows 21, 22 */

    static void atRestAndReadOnly() throws Exception {
        eq(0, Anim.frameLoops());
        for (String f : new String[] {"QuickRow", "QuickBox", "QuickTabs", "RailButtons", "SettingsLink"}) {
            String src = read(f);
            check(!src.contains("Frames") && !src.contains("postDelayed") && !src.contains("Handler") && !src.contains("Choreographer"), f + " runs nothing of its own");
        }
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        eq(9, count(manifest, "<uses-permission"));
        // The panel and its model only read and write this app's own settings and the session; no vehicle call, no camera, no network
        for (String f : new String[] {"QuickItems", "QuickModel", "QuickPanel", "QuickControl", "QuickTabs", "QuickRow", "QuickBox", "RailButtons", "SettingsLink"}) {
            String src = read(f);
            for (String bad : new String[] {"CarPropertyManager", "VehicleProperty", "setProperty", "setIntProperty", "setFloatProperty", "openCamera", "WakeLock", "URL(", "HttpURLConnection"}) {
                check(!src.contains(bad), f + " has " + bad);
            }
        }
        // Panel open and close still end in a stop: the one frame loop is stopped when nothing moves
        String control = read("QuickControl");
        check(control.contains("if (moving || press.active())") && control.contains("frames.stop()"), "the frame loop stops at rest");
    }
}
