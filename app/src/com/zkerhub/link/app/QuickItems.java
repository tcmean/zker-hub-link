package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The quick-button items and what one tap on each does (DECISIONS S14, S67). Pure Java, so the screens never switch over
 * the items: they ask for a face, a tap and a few flags here. A stored item changes its own settings key and remembers the
 * value it had, which is all Undo puts back; the three session items (visual switch, snooze, hide everything) change the
 * {@link QuickSession}. A tap that cannot change anything (a limit reached, an item that is not there yet) changes nothing
 * and says why. The chime sound and the look cycle through the B-2 and B-4 hooks; an item without a hook is listed as not available.
 */
final class QuickItems {
    enum Item {
        CHIME("Chime"), SOUND("Chime sound"), VOLUME("Volume"), RISING("Rising volume"), VISUAL("Visual warning"),
        LOOK("Visual look"), MARGIN("Margin"), UNIT("Margin unit"), HUD_SOURCE("HUD source"), HUD_SIGN("HUD sign"),
        SNOOZE("Snooze"), SIZE("Rail size"), HIDE("Hide everything"),
        // The Power bar and Turn signals tabs' items (quick-hub Q1, Q5): after HIDE, so every stored slot value keeps its meaning
        FLOAT_BAR("Floating bar"), HUD_BAR("HUD bar"), POWER_LOOK("Power bar look"), MINIMIZE("Minimize bar"),
        POWER_PAGE("Open Power bar settings"), HUD_SIGNALS("HUD signals"), SIGNAL_LOOK("Signal look"), TURN_PAGE("Open Turn signals settings"),
        MARK_CAMERA("Mark camera"), EDGE_WARNING("Edge warning");

        final String label;

        Item(String label) {
            this.label = label;
        }
    }

    /** The most items the panel's Sign tab holds (S14). */
    static final int MAX = 8;
    /** The items a Settings slot can hold: the twelve before Hide everything. Hide everything is pinned under every tab and the other items belong to their tabs (Q5 O3). */
    static final int SLOT_ITEMS = Item.HIDE.ordinal();
    static final int VOLUME_STEP = 10;
    static final int MARGIN_STEP = 1;
    static final String[] SIZE_NAMES = {"Small", "Medium", "Large", "Extra large"};
    private static final String[] HUD_NAMES = {"First available", "OSM", "Car"};

    /** The stored settings the items read and write; the preferences implement it, and so does a test. */
    interface Store {
        Settings settings();

        Options options();

        boolean hudOn();

        int railSize();

        Map<String, Object> snapshot();

        /** Puts back only the given keys; a null value removes the key. */
        void restore(Map<String, Object> saved);

        void putBool(String key, boolean v);

        void putNumber(String key, long v);

        /** The name of the chime sound now chosen (B-2 hook). */
        String chimeName();

        /** Chooses the next chime sound; the key it writes is {@link SettingsCodec#CHIME_SOUND}. */
        int cycleChime();

        /** The name of the look now in use, or null when the stored look matches none (B-4 hook). */
        String lookName();

        /** Switches to the next look and returns its name; it writes {@link SettingsCodec#LOOK_SCREEN} and {@link SettingsCodec#LOOK_HUD}. */
        String cycleLook();

        /** The panel tab last used, and storing it (a UI preference); a store without one is always on Sign. */
        default int quickTab() {
            return QuickTabs.SIGN;
        }

        default void setQuickTab(int tab) {
        }
    }

    /** What one tap did. {@code before} holds the stored values it replaced; {@code sessionUndo} undoes a session item. */
    static final class Tap {
        final String message;
        final boolean changed;
        final Map<String, Object> before;
        final Runnable sessionUndo;
        /** The Settings page this tap opens ({@link SettingsPages} constant), or -1 for a tap that opens none. */
        final int page;

        Tap(String message, boolean changed, Map<String, Object> before, Runnable sessionUndo) {
            this(message, changed, before, sessionUndo, -1);
        }

        Tap(String message, boolean changed, Map<String, Object> before, Runnable sessionUndo, int page) {
            this.message = message;
            this.changed = changed;
            this.before = before;
            this.sessionUndo = sessionUndo;
            this.page = page;
        }
    }

    private QuickItems() {
    }

    /** S14's default eight, in order. */
    static Item[] defaults() {
        return new Item[] {Item.CHIME, Item.SOUND, Item.VOLUME, Item.VISUAL, Item.LOOK, Item.HUD_SOURCE, Item.MARGIN, Item.SNOOZE};
    }

    /** The one validity rule for a stored slot value: any of the twelve Sign items, Mark camera or Edge warning. Empty (-1), Hide everything and other tab items are not valid. */
    static boolean valid(int slot) {
        return (slot >= 0 && slot < SLOT_ITEMS) || slot == Item.MARK_CAMERA.ordinal() || slot == Item.EDGE_WARNING.ordinal();
    }

    /** What Settings shows for a stored slot value: the item's name, or Empty for an empty or unknown value. */
    static String slotLabel(int slot) {
        return valid(slot) ? Item.values()[slot].label : "Empty";
    }

    /** The items for stored slot values (an ordinal, or -1 for empty): empty, unknown and repeated slots are left out. */
    static Item[] fromSlots(int[] slots) {
        Item[] all = Item.values();
        List<Item> out = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (int s : slots) {
            if (valid(s) && seen.add(s) && out.size() < MAX) {
                out.add(all[s]);
            }
        }
        return out.toArray(new Item[0]);
    }

    /** All selectable slot values for the Quick button dropdown: Empty (-1), the 12 Sign items, Mark camera, and Edge warning. */
    static int[] slotOptions() {
        int[] order = new int[SLOT_ITEMS + 3];
        order[0] = -1;
        for (int i = 0; i < SLOT_ITEMS; i++) {
            order[i + 1] = i;
        }
        order[SLOT_ITEMS + 1] = Item.MARK_CAMERA.ordinal();
        order[SLOT_ITEMS + 2] = Item.EDGE_WARNING.ordinal();
        return order;
    }

    /** Assigns {@code value} to {@code slots[slot]}; if another slot already holds {@code value}, swaps the two slots cleanly. */
    static void pick(int[] slots, int slot, int value) {
        if (slots == null || slot < 0 || slot >= slots.length) {
            return;
        }
        int clean = valid(value) ? value : -1;
        int prev = slots[slot];
        if (clean >= 0) {
            for (int i = 0; i < slots.length; i++) {
                if (i != slot && slots[i] == clean) {
                    slots[i] = prev;
                }
            }
        }
        slots[slot] = clean;
    }

    /**
     * The value slot {@code slot} takes on its next tap in Settings: the following item that no other slot holds, then empty
     * (-1), then round to the first item again.
     */
    static int next(int[] slots, int slot) {
        int[] order = slotOptions();
        Set<Integer> used = new HashSet<>();
        for (int i = 0; i < slots.length; i++) {
            if (i != slot && valid(slots[i])) {
                used.add(slots[i]);
            }
        }
        int curIdx = slots[slot] >= SLOT_ITEMS ? order.length - 1 : 0;
        for (int i = 0; i < order.length; i++) {
            if (order[i] == slots[slot]) {
                curIdx = i;
                break;
            }
        }
        for (int step = 1; step <= order.length; step++) {
            int v = order[(curIdx + step) % order.length];
            if (v < 0 || !used.contains(v)) {
                return v;
            }
        }
        return -1;
    }

    static boolean isStepper(Item item) {
        return item == Item.VOLUME || item == Item.MARGIN;
    }

    /** True for a row that opens a Settings page: it changes nothing, so it has no Undo. */
    static boolean opensPage(Item item) {
        return item == Item.POWER_PAGE || item == Item.TURN_PAGE;
    }

    /** False for an item without a hook yet: it shows, gives feedback and changes nothing. Every item has one now. */
    static boolean available(Item item) {
        return true;
    }

    /** True when the item's switch is on now, so the panel fills its button. */
    static boolean on(Item item, Store store, QuickSession session) {
        switch (item) {
            case CHIME:
                return store.settings().chimeOn;
            case RISING:
                return store.settings().rising;
            case VISUAL:
                return !visualOff(store, session);
            case HUD_SIGN:
                return store.hudOn();
            case SNOOZE:
                return session.snoozing();
            case HIDE:
                return session.hidden();
            case FLOAT_BAR:
                return floatShown(store, session);
            case HUD_BAR:
                return SettingsCodec.bool(store.snapshot(), SettingsCodec.POWER_HUD, true);
            case MINIMIZE:
                return SettingsCodec.bool(store.snapshot(), SettingsCodec.POWER_MINI, false);
            case HUD_SIGNALS:
                return SettingsCodec.bool(store.snapshot(), SettingsCodec.HUD_SIGNALS, true);
            case EDGE_WARNING:
                return edgeOn(store);
            default:
                return false;
        }
    }

    /** The one "visual warning off" (U27f): the session's switch is off, or the stored Visual switch is. The rail icon, the Off line, the panel and the engine all ask this. */
    static boolean visualOff(Store store, QuickSession session) {
        return session.visualOff() || !SettingsCodec.bool(store.snapshot(), SettingsCodec.WARN_VISUAL, true);
    }

    /** True when the speed limit edge visual warning is on for the screen or HUD. */
    private static boolean edgeOn(Store store) {
        Map<String, Object> snap = store.snapshot();
        return Looks.screen(snap).edge || Looks.hud(snap).edge;
    }

    /** The floating bar is on in Settings and has not been closed for this drive. */
    private static boolean floatShown(Store store, QuickSession session) {
        QuickSession.Power power = session.power();
        return SettingsCodec.bool(store.snapshot(), SettingsCodec.POWER_FLOAT, true) && (power == null || !power.floatClosed());
    }

    private static String onOff(boolean on) {
        return on ? "On" : "Off";
    }

    private static String lookLabel(String name) {
        return name == null ? "Custom" : name;
    }

    private static String margin(Settings s) {
        return s.margin + (s.marginPercent ? " %" : " km/h");
    }

    /** The text of the item now: the current value, or what a tap will do. */
    static String face(Item item, Store store, QuickSession session) {
        Settings s = store.settings();
        switch (item) {
            case CHIME:
                return "Chime: " + onOff(s.chimeOn);
            case SOUND:
                return "Chime sound: " + store.chimeName();
            case VOLUME:
                return "Volume " + s.volume;
            case RISING:
                return "Rising volume: " + onOff(s.rising);
            case VISUAL:
                return "Visual warning: " + onOff(!visualOff(store, session));
            case LOOK:
                return "Visual look: " + lookLabel(store.lookName());
            case MARGIN:
                return "Margin " + margin(s);
            case UNIT:
                return "Margin in " + (s.marginPercent ? "%" : "km/h");
            case HUD_SOURCE:
                Options o = store.options();
                return "HUD source: " + HUD_NAMES[o.hudSource] + (o.hudFellBack() ? " (fallback)" : "");
            case HUD_SIGN:
                return "HUD sign: " + onOff(store.hudOn());
            case SNOOZE:
                return session.snoozing() ? "Snoozed, " + session.snoozeMinutesLeft() + " min left" : "Snooze " + s.snoozeMin + " min";
            case SIZE:
                return "Rail size: " + SIZE_NAMES[store.railSize()];
            case FLOAT_BAR:
                return "Floating bar: " + (floatShown(store, session) ? "Shown" : "Hidden");
            case HUD_BAR:
                return "HUD bar: " + onOff(on(item, store, session));
            case POWER_LOOK:
                return "Power bar look: " + Theme.POWER_LOOK_NAMES[PowerBar.look(store.snapshot()).hudLook];
            case MINIMIZE:
                return on(item, store, session) ? "Restore bar" : "Minimize bar";
            case POWER_PAGE:
            case TURN_PAGE:
                return item.label;
            case HUD_SIGNALS:
                return "HUD signals: " + onOff(on(item, store, session));
            case SIGNAL_LOOK:
                return "Signal look: " + Theme.SIGNAL_LOOK_NAMES[SignalLook.look(store.snapshot())];
            case MARK_CAMERA:
                return "Mark camera";
            case EDGE_WARNING:
                return "Edge warning: " + onOff(edgeOn(store));
            default:
                return session.hidden() ? "Hidden: tap to show" : "Hide everything";
        }
    }

    private static Map<String, Object> before(Store store, String... keys) {
        Map<String, Object> now = store.snapshot();
        Map<String, Object> prev = new HashMap<>();
        for (String key : keys) {
            prev.put(key, now.get(key));
        }
        return prev;
    }

    private static Tap note(String message) {
        return new Tap(message, false, new HashMap<String, Object>(), null);
    }

    private static Tap stored(String message, Map<String, Object> before) {
        return new Tap(message, true, before, null);
    }

    private static Tap toggle(Store store, String key, boolean now, String name) {
        Map<String, Object> prev = before(store, key);
        store.putBool(key, !now);
        return stored(name + ": " + onOff(!now), prev);
    }

    /** One tap. {@code dir} is -1 or 1 for a stepper's minus and plus and is ignored by every other item. */
    static Tap tap(Item item, int dir, Store store, QuickSession session) {
        Settings s = store.settings();
        switch (item) {
            case CHIME:
                return toggle(store, SettingsCodec.CHIME_ON, s.chimeOn, "Chime");
            case SOUND:
                Map<String, Object> sound = before(store, SettingsCodec.CHIME_SOUND);
                store.cycleChime();
                return stored("Chime sound: " + store.chimeName(), sound);
            case VOLUME:
                return step(store, SettingsCodec.VOLUME, s.volume, dir * VOLUME_STEP, Options.VOLUME_MIN, Options.VOLUME_MAX, "Volume", "");
            case RISING:
                return toggle(store, SettingsCodec.RISING, s.rising, "Rising volume");
            case VISUAL:
                return visual(store, session);
            case LOOK:
                Map<String, Object> look = before(store, SettingsCodec.LOOK_SCREEN, SettingsCodec.LOOK_HUD);
                return stored("Visual look: " + lookLabel(store.cycleLook()), look);
            case MARGIN:
                return step(store, SettingsCodec.MARGIN, s.margin, dir * MARGIN_STEP, 0, Options.MARGIN_MAX, "Margin",
                        s.marginPercent ? " %" : " km/h");
            case UNIT:
                Map<String, Object> prev = before(store, SettingsCodec.MARGIN_PERCENT);
                String from = margin(s);
                store.putBool(SettingsCodec.MARGIN_PERCENT, !s.marginPercent);
                return stored("Margin: " + from + " to " + margin(store.settings()), prev);
            case HUD_SOURCE:
                return hudSource(store);
            case HUD_SIGN:
                return toggle(store, SettingsCodec.HUD_ON, store.hudOn(), "HUD sign");
            case SNOOZE:
                return snooze(session, s.snoozeMin);
            case SIZE:
                int now = store.railSize();
                int to = (now + 1) % SIZE_NAMES.length;
                Map<String, Object> before = before(store, SettingsCodec.RAIL_SIZE);
                store.putNumber(SettingsCodec.RAIL_SIZE, to);
                return stored("Rail size: " + SIZE_NAMES[now] + " to " + SIZE_NAMES[to], before);
            case FLOAT_BAR:
                return floatBar(store, session);
            case HUD_BAR:
                return toggle(store, SettingsCodec.POWER_HUD, on(item, store, session), "HUD bar");
            case POWER_LOOK:
                int bar = PowerBar.look(store.snapshot()).hudLook;
                int nextBar = (bar + 1) % Theme.POWER_LOOK_NAMES.length;
                Map<String, Object> barBefore = before(store, SettingsCodec.POWER_HUD_LOOK);
                store.putNumber(SettingsCodec.POWER_HUD_LOOK, nextBar);
                return stored("Power bar look: " + Theme.POWER_LOOK_NAMES[nextBar], barBefore);
            case MINIMIZE:
                return minimize(store, session);
            case POWER_PAGE:
                return open("Opening Power bar settings", SettingsPages.POWER_LOOK);
            case HUD_SIGNALS:
                return toggle(store, SettingsCodec.HUD_SIGNALS, on(item, store, session), "HUD signals");
            case SIGNAL_LOOK:
                int signal = SignalLook.look(store.snapshot());
                int nextSignal = (signal + 1) % Theme.SIGNAL_LOOK_NAMES.length;
                Map<String, Object> signalBefore = before(store, SettingsCodec.HUD_SIG_LOOK);
                store.putNumber(SettingsCodec.HUD_SIG_LOOK, nextSignal);
                return stored("Signal look: " + Theme.SIGNAL_LOOK_NAMES[nextSignal], signalBefore);
            case TURN_PAGE:
                return open("Opening Turn signals settings", SettingsPages.TURN);
            case MARK_CAMERA:
                return markCamera(session);
            case EDGE_WARNING:
                return edgeWarning(store);
            default:
                return hide(session);
        }
    }

    /** A row that opens a Settings page: nothing is changed, so nothing is offered to undo. */
    private static Tap open(String message, int page) {
        return new Tap(message, false, new HashMap<String, Object>(), null, page);
    }

    /**
     * The floating bar's show or hide. Hiding closes it for this drive as the bar's own Close button does; showing puts the Settings switch on
     * if it was off and clears the closed state, so the bar really comes back. A session Undo puts the closed state back.
     */
    private static Tap floatBar(Store store, QuickSession session) {
        final QuickSession.Power power = session.power();
        if (power == null) {
            return note("Floating bar: no drive is running");
        }
        final boolean was = power.floatClosed();
        if (floatShown(store, session)) {
            power.setFloatClosed(true);
            return new Tap("Floating bar: Hidden", true, new HashMap<String, Object>(), new Runnable() {
                @Override
                public void run() {
                    power.setFloatClosed(was);
                }
            });
        }
        Map<String, Object> prev = before(store, SettingsCodec.POWER_FLOAT);
        if (!SettingsCodec.bool(store.snapshot(), SettingsCodec.POWER_FLOAT, true)) {
            store.putBool(SettingsCodec.POWER_FLOAT, true);
        }
        power.setFloatClosed(false);
        return new Tap("Floating bar: Shown", true, prev, new Runnable() {
            @Override
            public void run() {
                power.setFloatClosed(was);
            }
        });
    }

    /** Minimize the shown bar to its mini form, or bring the full bar back: the same writes as the strip's Minimize and the mini bar's tap. */
    private static Tap minimize(Store store, QuickSession session) {
        // No bar shows (hidden in Settings or closed for this drive): Minimize and Restore change nothing, and Restore says nothing
        if (!floatShown(store, session)) {
            boolean mini = SettingsCodec.bool(store.snapshot(), SettingsCodec.POWER_MINI, false);
            return note(mini ? "" : "Minimize bar: the floating bar is not showing");
        }
        Map<String, Object> prev = before(store, SettingsCodec.POWER_MINI, SettingsCodec.POWER_MINI_X, SettingsCodec.POWER_MINI_Y);
        if (SettingsCodec.bool(store.snapshot(), SettingsCodec.POWER_MINI, false)) {
            for (Map.Entry<String, Object> w : PowerControls.restoreWrites().entrySet()) {
                store.putBool(w.getKey(), (Boolean) w.getValue());
            }
            return stored("Bar restored", prev);
        }
        QuickSession.Power power = session.power();
        if (power == null) {
            return note("Minimize bar: no drive is running");
        }
        power.minimize();
        if (!SettingsCodec.bool(store.snapshot(), SettingsCodec.POWER_MINI, false)) {
            return note("Minimize bar: the floating bar is not showing");
        }
        return stored("Bar minimized", prev);
    }

    private static Tap step(Store store, String key, int now, int by, int lo, int hi, String name, String unit) {
        int next = Math.max(lo, Math.min(hi, now + by));
        if (next == now) {
            return note(name + " " + now + unit + ": already at the " + (by < 0 ? "lowest" : "highest"));
        }
        Map<String, Object> prev = before(store, key);
        store.putNumber(key, next);
        return stored(name + " set to " + next + unit, prev);
    }

    private static Tap hudSource(Store store) {
        Options o = store.options();
        int count = Options.HUD_SOURCES.length;
        for (int i = 1; i < count; i++) {
            int candidate = (o.hudSource + i) % count;
            boolean usable = candidate == Options.FIRST || (candidate == Options.OSM && o.osm == Options.ON)
                    || (candidate == Options.CAR && o.car == Options.ON);
            if (usable) {
                Map<String, Object> prev = before(store, SettingsCodec.HUD_SOURCE);
                store.putNumber(SettingsCodec.HUD_SOURCE, candidate);
                return stored("HUD source: " + HUD_NAMES[candidate], prev);
            }
        }
        return note("HUD source: no other source is on");
    }

    private static Tap visual(Store store, final QuickSession session) {
        final boolean was = session.visualOff();
        if (!SettingsCodec.bool(store.snapshot(), SettingsCodec.WARN_VISUAL, true)) {
            // The stored switch is off: a tap turns it on and clears the session's, and one Undo gives both back (U27f)
            Map<String, Object> prev = before(store, SettingsCodec.WARN_VISUAL);
            store.putBool(SettingsCodec.WARN_VISUAL, true);
            session.setVisualOff(false);
            return new Tap("Visual warning: On", true, prev, new Runnable() {
                @Override
                public void run() {
                    session.setVisualOff(was);
                }
            });
        }
        session.setVisualOff(!was);
        return new Tap("Visual warning: " + onOff(was), true, new HashMap<String, Object>(), new Runnable() {
            @Override
            public void run() {
                session.setVisualOff(was);
            }
        });
    }

    private static Tap snooze(final QuickSession session, int minutes) {
        final long was = session.snoozeEnd();
        final boolean running = session.snoozing();
        if (running) {
            session.endSnooze();
        } else {
            session.startSnooze(minutes);
        }
        return new Tap(running ? "Snooze ended" : "Warnings snoozed for " + minutes + (minutes == 1 ? " minute" : " minutes"), true, new HashMap<String, Object>(), new Runnable() {
            @Override
            public void run() {
                session.restoreSnooze(was);
            }
        });
    }

    private static Tap markCamera(QuickSession session) {
        final QuickSession.Camera cam = session.camera();
        if (cam == null) {
            return note("Mark camera: no drive is running");
        }
        String msg = cam.markHere();
        if (msg == null) {
            return note("Mark camera: waiting for GPS or 500 limit reached");
        }
        return new Tap(msg, true, new HashMap<String, Object>(), new Runnable() {
            @Override
            public void run() {
                cam.undoLastMark();
            }
        });
    }

    /** Toggles the speed limit edge visual warning off/on on both screen and HUD while keeping all other edge settings intact. */
    private static Tap edgeWarning(Store store) {
        Map<String, Object> snap = store.snapshot();
        WarningLook screen = Looks.screen(snap);
        WarningLook hud = Looks.hud(snap);
        boolean next = !(screen.edge || hud.edge);
        Map<String, Object> prev = before(store, SettingsCodec.LOOK_SCREEN, SettingsCodec.LOOK_HUD);
        Map<String, Object> writes = new HashMap<>();
        writes.put(SettingsCodec.LOOK_SCREEN, Looks.encode(screen.toBuilder().edge(next).build()));
        writes.put(SettingsCodec.LOOK_HUD, Looks.encode(hud.toBuilder().edge(next).build()));
        store.restore(writes);
        return stored("Edge warning: " + onOff(next), prev);
    }

    private static Tap hide(final QuickSession session) {
        final boolean was = session.hidden();
        session.setHidden(!was);
        return new Tap(was ? "Everything shown" : "Everything hidden", true, new HashMap<String, Object>(), new Runnable() {
            @Override
            public void run() {
                session.setHidden(was);
            }
        });
    }
}
