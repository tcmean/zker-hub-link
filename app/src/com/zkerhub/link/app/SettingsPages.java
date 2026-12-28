package com.zkerhub.link.app;

/**
 * The pages of Settings, grouped by feature (DECISIONS S83, S124c, settings-structure SS1, SS2): Speed limit (Sources, Over-limit, Sign, Edge,
 * Chime, HUD), Power bar (Look, Screen, HUD), Turn signals, Gear tones (SS15), Sprint, Charging, Display (HUD, Layout, Rail, Quick button) and App (About). Three pages are called HUD,
 * so the open page is stored as "feature/page" ({@link #KEYS}); the names of before the grouping still open a page ({@link Theme#PAGE_OLD_NAMES}). Sign and
 * Edge share the stored looks (S124c). Also the feature registry (S124 idea 16), the hub's cards (idea 15) and the running-now strip
 * (idea 17), which a new feature joins by adding one entry. Holds no view, so the order, the rebuild rule and the registry are tested without a screen.
 */
final class SettingsPages {
    static final int SOURCES = 0;
    static final int OVER = 1;
    static final int SIGN = 2;
    static final int EDGE = 3;
    static final int CHIME = 4;
    static final int SPEED_HUD = 5;
    static final int POWER_LOOK = 6;
    static final int POWER_SCREEN = 7;
    static final int POWER_HUD = 8;
    // Not literals: UI classes take numbers above 8 from Theme (S55), and a constant here would also be copied into SettingsActivity
    /** The Turn signals page: every turn-signal setting (hud-edge-glow D5, D9). */
    static final int TURN = Theme.PAGE_TURN;
    static final int DISPLAY_HUD = Theme.PAGE_DISPLAY_HUD;
    static final int LAYOUT = Theme.PAGE_LAYOUT;
    static final int RAIL = Theme.PAGE_RAIL;
    static final int QUICK = Theme.PAGE_QUICK;
    static final int ABOUT = Theme.PAGE_ABOUT;
    /** The Gear tones page: its own feature tab after Turn signals, numbered after the others (SS15). */
    static final int GEAR = Theme.PAGE_GEAR;
    /** The Charging page: its own feature tab before Display, numbered after the others (charge-tracker E4, C5). */
    static final int CHARGING = Theme.PAGE_CHARGE;
    /** The Sprint page: its own feature tab after Gear tones, numbered after the others (settings-tidy S1). */
    static final int SPRINT = Theme.PAGE_SPRINT;
    /** The Blind spot page: its own feature tab after Turn signals, numbered after the others (hud-bsm). */
    static final int BLIND_SPOT = Theme.PAGE_BSM;
    /** The Speed cameras page: under Speed limit right after HUD (A6). */
    static final int CAMERAS = Theme.PAGE_CAMERAS;
    /** The Offline maps manager page: under Speed limit right after Cameras. */
    static final int MAPS = Theme.PAGE_MAPS;

    // Split from one string: a twenty-name array literal would put a size above 8 in a UI class, and those take numbers from Theme
    /** What the menu shows for each page. */
    static final String[] NAMES = "Sources|Over-limit|Sign|Edge|Chime|HUD|Look|Screen|HUD|Turn signals|HUD|Layout|Rail|Quick button|About|Gear tones|Charging|Sprint|Blind spot|Cameras|Maps".split("\\|");
    /** What each page is stored and named under: its feature, a slash and its name (SS2). */
    static final String[] KEYS = ("Speed limit/Sources|Speed limit/Over-limit|Speed limit/Sign|Speed limit/Edge|Speed limit/Chime|Speed limit/HUD|"
            + "Power bar/Look|Power bar/Screen|Power bar/HUD|Turn signals/Turn signals|Display/HUD|Display/Layout|Display/Rail|Display/Quick button|App/About|Gear tones/Gear tones|Charging/Charging|Sprint/Sprint|Blind spot/Blind spot|Speed limit/Cameras|Speed limit/Maps").split("\\|");

    /** The name the one look page had before it was split; a stored open page with it opens Sign (S124c). */
    static final String OLD_LOOK_PAGE = "Visual warning";

    /** The probe's screen and its background watch, named as strings only: the app part may not refer to their classes (S61, the class gate). */
    static final String READINGS_SCREEN = "com.zkerhub.link.readings.MainActivity";
    /** The charging page, named as a string for the tracker's notification: the service opens it by name and names no screen class (charge-tracker E4, C12). */
    static final String CHARGE_SCREEN = "com.zkerhub.link.app.ChargeActivity";
    static final String WATCH_SERVICE = "com.zkerhub.link.readings.BackgroundWatch";

    private SettingsPages() {
    }

    /** One feature of the app (idea 16): its name, icon and the Settings pages it owns. */
    static final class Feature {
        final String name;
        final int icon;
        final int[] pages;

        Feature(String name, int icon, int[] pages) {
            this.name = name;
            this.icon = icon;
            this.pages = pages;
        }
    }

    /**
     * The features Settings lists, in order: nine tabs in the top bar in every mode (SS2, SS3, hud-bsm). Car readings and Watches are not here: the
     * home screen's cards are the way in. Split into two arrays so no array literal exceeds 8 elements (S55).
     */
    private static final Feature[] FIRST_FEATURES = {
        new Feature("Speed limit", Icons.FEATURE_SIGN, new int[] {SOURCES, OVER, SIGN, EDGE, CHIME, SPEED_HUD, CAMERAS, MAPS}),
        new Feature("Power bar", Icons.FEATURE_HUD, new int[] {POWER_LOOK, POWER_SCREEN, POWER_HUD}),
        new Feature("Turn signals", Icons.FEATURE_HUD, new int[] {TURN}),
        new Feature("Blind spot", Icons.FEATURE_BSM, new int[] {BLIND_SPOT}),
        new Feature("Gear tones", Icons.FEATURE_HUD, new int[] {GEAR})};
    private static final Feature[] LAST_FEATURES = {
        new Feature("Sprint", Icons.FEATURE_READINGS, new int[] {SPRINT}),
        new Feature("Charging", Icons.FEATURE_PLUG, new int[] {CHARGING}),
        new Feature("Display", Icons.FEATURE_HUD, new int[] {DISPLAY_HUD, LAYOUT, RAIL, QUICK}),
        new Feature("App", Icons.FEATURE_APP, new int[] {ABOUT})};
    static final Feature[] FEATURES = joinedFeatures(FIRST_FEATURES, LAST_FEATURES);

    private static Feature[] joinedFeatures(Feature[] first, Feature[] last) {
        Feature[] all = java.util.Arrays.copyOf(first, first.length + last.length);
        for (int i = 0; i < last.length; i++) {
            all[first.length + i] = last[i];
        }
        return all;
    }

    static final int FEATURE_SPEED = 0;
    static final int FEATURE_POWER = 1;
    static final int FEATURE_TURN = 2;
    static final int FEATURE_BSM = 3;
    static final int FEATURE_GEAR = 4;
    static final int FEATURE_SPRINT = 5;
    static final int FEATURE_CHARGE = 6;
    static final int FEATURE_DISPLAY = 7;
    static final int FEATURE_APP = 8;

    /** Whether a feature has a side menu: true for every tab except App (About), which needs no sidebar. */
    static boolean hasMenu(int feature) {
        return feature != FEATURE_APP;
    }

    /** The feature open on a recreate: the kept one when it owns the page, else the page's own (a damaged state). */
    static int openFeature(int kept, int page) {
        return kept >= 0 && kept == featureOf(page) ? kept : featureOf(page);
    }

    /** The page the Speed limit card's Settings opens: the stored page when it is a Speed limit page, else the feature's first. */
    static int speedPage(int stored) {
        return featureOf(stored) == FEATURE_SPEED ? stored : FEATURES[FEATURE_SPEED].pages[0];
    }

    /** The feature that owns a page. */
    static int featureOf(int page) {
        for (int f = 0; f < FEATURES.length; f++) {
            for (int p : FEATURES[f].pages) {
                if (p == page) {
                    return f;
                }
            }
        }
        return FEATURE_SPEED;
    }

    /**
     * The page a stored name opens, or -1 for a name that is no page (or none): a key of {@link #KEYS}, or a name from before the pages were grouped by
     * feature (S124c: the one look page was split; SS2: three pages are called HUD), which opens the key {@link Theme#PAGE_OLD_KEYS} gives it.
     */
    static int pageOrNone(String key) {
        for (int i = 0; i < KEYS.length; i++) {
            if (KEYS[i].equals(key)) {
                return i;
            }
        }
        for (int i = 0; i < Theme.PAGE_OLD_NAMES.length; i++) {
            if (Theme.PAGE_OLD_NAMES[i].equals(key)) {
                return pageOrNone(Theme.PAGE_OLD_KEYS[i]);
            }
        }
        return -1;
    }

    /** The page a stored name opens: the first page for a name that is no page. */
    static int pageOf(String key) {
        return Math.max(0, pageOrNone(key));
    }

    /** One card of the hub (idea 15): its name and icon, the page its button opens (-1 for none), whether it is for developer mode, not built, wide (the rest of its row), tall (two rows) or a pair (one column of the row beside the tall card, U27a, charge-tracker C4). */
    static final class Card {
        final int id;
        final String name;
        final int icon;
        final int page;
        final boolean dev;
        final boolean soon;
        final boolean wide;
        final boolean tall;
        final boolean pair;

        Card(int id, String name, int icon, int page, boolean dev, boolean soon, boolean wide, boolean tall, boolean pair) {
            this.id = id;
            this.name = name;
            this.icon = icon;
            this.page = page;
            this.dev = dev;
            this.soon = soon;
            this.wide = wide;
            this.tall = tall;
            this.pair = pair;
        }
    }

    // Two arrays joined: a nine-card array literal would put a size above 8 in a UI class, and those take numbers from Theme (S55)
    private static final Card[] FIRST_CARDS = {
        new Card(0, "Speed limit", Icons.FEATURE_SIGN, -1, false, false, false, true, false),
        new Card(1, "HUD", Icons.FEATURE_HUD, LAYOUT, false, false, false, false, false),
        new Card(2, "Power bar", Icons.FEATURE_POWER, POWER_LOOK, false, false, false, false, false),
        new Card(3, "Turn signals", Icons.FEATURE_SIGNALS, TURN, false, false, false, false, false),
        new Card(Theme.CARD_BSM, "Blind spot", Icons.FEATURE_BSM, BLIND_SPOT, false, false, false, false, true),
        new Card(6, "Gear tones", Icons.FEATURE_GEAR, GEAR, false, false, false, false, true),
        new Card(7, "Sprint", Icons.FEATURE_READINGS, -1, false, false, false, false, true)};
    private static final Card[] LAST_CARDS = {
        new Card(8, "Charging", Icons.FEATURE_PLUG, CHARGING, false, false, false, false, false),
        new Card(4, "Car readings", Icons.FEATURE_READINGS, -1, true, false, false, false, false)};
    static final Card[] CARDS = joined(FIRST_CARDS, LAST_CARDS);

    private static Card[] joined(Card[] first, Card[] last) {
        Card[] all = java.util.Arrays.copyOf(first, first.length + last.length);
        for (int i = 0; i < last.length; i++) {
            all[first.length + i] = last[i];
        }
        return all;
    }
    static final int CARD_SPEED = 0;
    static final int CARD_HUD = 1;
    static final int CARD_POWER = 2;
    static final int CARD_TURN = 3;
    static final int CARD_READINGS = 4;
    static final int CARD_CAMERA = 5;
    static final int CARD_GEAR = 6;
    /** The Sprint card (designer-01 section 6): the measure, Arm and Set up. */
    static final int CARD_SPRINT = 7;
    /** The Charging card (charge-tracker C4, home-cards HC7): the tracker's status and the last charge; one column, two when it has a chart to show. */
    static final int CARD_CHARGE = 8;
    /** The Blind spot card (hud-bsm): HUD toggle, live summary and gear icon to Blind spot settings. */
    static final int CARD_BSM = Theme.CARD_BSM;

    /** The card with this id (the table is in the order the hub shows them, not in id order). */
    static Card card(int id) {
        for (Card c : CARDS) {
            if (c.id == id) {
                return c;
            }
        }
        return null;
    }

    /** The cards the hub shows, in order: Car readings only in developer mode (S137, S146 3); the watches are inside it (U1). */
    static java.util.List<Card> cards(boolean dev) {
        java.util.List<Card> out = new java.util.ArrayList<>();
        for (Card c : CARDS) {
            if (dev || !c.dev) {
                out.add(c);
            }
        }
        return out;
    }

    /** The Car readings card's chip while a watch runs: a status only, no Start, Stop or Cancel (S177, S177a O11). */
    static final String WATCH_CHIP = "Watch running";

    /** Whether the probe's watch service is among the running services of this app (read by class name; no bind, no receiver). */
    static boolean watchRunning(java.util.List<String> serviceClasses) {
        return serviceClasses.contains(WATCH_SERVICE);
    }

    /** The Power bar card's status line: the selected styles on the centre screen and on the HUD. */
    static String powerStatus(int screenLook, int hudLook) {
        int max = Theme.POWER_LOOK_NAMES.length - 1;
        String screen = Theme.POWER_LOOK_NAMES[Math.max(0, Math.min(max, screenLook))];
        String hud = Theme.POWER_LOOK_NAMES[Math.max(0, Math.min(max, hudLook))];
        return "Screen: " + screen + " · HUD: " + hud;
    }

    /** The Turn signals card's status line: the selected HUD signal style. */
    static String signalStatus(int look) {
        int max = Theme.SIGNAL_LOOK_NAMES.length - 1;
        return "HUD: " + Theme.SIGNAL_LOOK_NAMES[Math.max(0, Math.min(max, look))];
    }

    /** The HUD card's status line (idea 15). */
    static String hudStatus(boolean on, int sizePct, int xPct, int yPct) {
        return "Sign " + (on ? "on" : "off") + " · " + sizePct + " % · X " + xPct + " % · Y " + yPct + " %";
    }

    /** The HUD card's live mode status line: Dynamic view on/off and Navigation view on/off. */
    static String hudModeStatus(boolean dynamicOn, boolean navOn) {
        return "Dynamic view " + (dynamicOn ? "on" : "off") + " · Navigation view " + (navOn ? "on" : "off");
    }

    /**
     * Whether a stored change needs the whole screen built again: only when day or night changed, because every colour is
     * set when a view is made. Any other change updates the rows where they stand, so the page keeps its scroll position.
     */
    static boolean rebuilds(boolean nightNow, boolean nightBefore) {
        return nightNow != nightBefore;
    }

    /** The one rule for the notification readout tick (N1d): About open, developer mode on, no setup, no What's new, the window focused. */
    static boolean readoutWanted(int page, boolean devMode, boolean setup, boolean whatsNew, boolean focus) {
        return page == ABOUT && devMode && !setup && !whatsNew && focus;
    }

    /** The one rule for the About page's charging rows tick (T40): About open, no setup, no What's new, the window focused. */
    static boolean chargeRowsWanted(int page, boolean setup, boolean whatsNew, boolean focus) {
        return page == ABOUT && !setup && !whatsNew && focus;
    }

    /** Whether the page shows the warning look's rows (Sign or Edge). */
    static boolean isLook(int page) {
        return page == SIGN || page == EDGE;
    }
}
