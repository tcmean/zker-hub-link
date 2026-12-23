package com.zkerhub.link.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The app part's stored settings (DECISIONS S64). Every engine field and every option has its own key (see
 * {@link SettingsCodec}); reading goes through the codec, so a wrong or absurd stored value gives the default for that key
 * and never an exception. Nothing here says whether the drive is running: that is read from the live service, so a killed
 * process shows "Stopped" (F7).
 */
final class AppPrefs implements QuickItems.Store {
    static final String FILE = "speed_limit";
    static final String ASKED_LOCATION = "asked_location";
    /** What the hub remembers of the location asks (U16, U17): refused for good, the rationale ever seen, the denials in a row with none. */
    static final String LOCATION_REFUSED = "location_refused";
    static final String LOCATION_SEEN = "location_seen";
    static final String LOCATION_DENIALS = "location_denials";
    /** The guided setup's own notes (S135a O13): not settings, so Reset all and the section Resets leave them. */
    static final String W_SEEN = "w_seen";
    static final String W_DONE = "w_done";
    static final String W_STEP = "w_step";
    static final String W_BASE = "w_base";
    /** Set by the Speed Limit screen just before it opens the Settings screen for the setup's first start; the Settings screen takes it. */
    static final String W_OPEN = "w_open";
    /** Counts the changes to the owner's corrections; the running drive reads the edits file again when it moves (A7). */
    static final String EDITS_REV = "edits_rev";
    /** Last known car location ("lat,lon,accM") kept for approximate map positioning when underground without GPS. */
    static final String LAST_LOC = "last_loc";
    /** Developer mode (S140) and the last version whose What's new was seen (S139). The probe reads both by these names (ReadingsLook); a test pins that. */
    static final String DEV_MODE = "dev_mode";
    static final String LAST_SEEN = "last_seen_version";
    /** Developer switch (S186b): keep the sign when the screen sleeps. Off by default; counted only while developer mode is on. */
    static final String KEEP_SIGN = "keep_sign";
    /** Developer switch (L13): screen checks keep running while the car moves. Off by default; counted only while developer mode is on. */
    static final String KEEP_CHECKS = "keep_checks";
    /** Developer switch (release-1-1-1 R7): the update check offers pre-release builds too. Off by default; counted only while developer mode is on. */
    static final String TEST_BUILDS = "test_builds";

    /** The hidden tab's own height in hundredths of a percent; it lives only while the rail is hidden (R183). */
    private static final String TAB_Y = "o_ty";

    /** Told every key this instance writes (and its new value); the guided setup uses its own instance, so only its own controls reach it. */
    interface Sink {
        void wrote(String key, Object value);
    }

    /** Process-wide staged drag writes (F4): merged on top in {@link #all} so the 500 ms drive tick sees live places while a drag saves once on release. */
    private static final Object DRAG_LOCK = new Object();
    private static Map<String, Object> staged;

    private final SharedPreferences prefs;
    private Sink sink;

    AppPrefs(Context context) {
        this(context.getSharedPreferences(FILE, Context.MODE_PRIVATE));
    }

    /** Over a store the caller gives: a test drives the real write paths with a store of its own. */
    AppPrefs(SharedPreferences store) {
        prefs = store;
    }

    private Map<String, ?> all() {
        Map<String, ?> m = prefs.getAll();
        if (!m.containsKey(SettingsCodec.POWER_SCREEN_LOOK)) {
            // D30a: the centre screen's Look is fixed in place the first time the settings are read, from the older Analog switch and the HUD's Look of that moment
            prefs.edit().putInt(SettingsCodec.POWER_SCREEN_LOOK, PowerBar.migratedScreenLook(m)).apply();
            m = prefs.getAll();
        }
        synchronized (DRAG_LOCK) {
            if (staged == null || staged.isEmpty()) {
                return m;
            }
            Map<String, Object> merged = new HashMap<>(m);
            for (Map.Entry<String, Object> e : staged.entrySet()) {
                if (e.getValue() == null) {
                    merged.remove(e.getKey());
                } else {
                    merged.put(e.getKey(), e.getValue());
                }
            }
            return merged;
        }
    }

    /** The engine settings now stored. */
    @Override
    public Settings settings() {
        return SettingsCodec.settings(all());
    }

    /** The settings a drive starts with, and every live change after it: the engine fields as stored. */
    Settings drive() {
        return settings();
    }

    @Override
    public Options options() {
        return SettingsCodec.options(all());
    }

    boolean chimeOn() {
        return settings().chimeOn;
    }

    void setChimeOn(boolean on) {
        putBool(SettingsCodec.CHIME_ON, on);
    }

    /** The gear tone settings now stored (G1 to G7). */
    GearTones gearTones() {
        return GearTones.from(all());
    }

    /** The Gear tones switch: the home row and the page write this one key. */
    void setGearOn(boolean on) {
        putBool(SettingsCodec.GEAR_ON, on);
    }

    /** The name of the chime now chosen, for the quick button (S67). */
    public String chimeName() {
        return ChimeCatalogue.name(settings().chimeSound);
    }

    /** Chooses the next of the chimes (the first after the last) and returns its id. Does not play it. */
    public int cycleChime() {
        int next = ChimeCatalogue.next(settings().chimeSound);
        prefs.edit().putInt(SettingsCodec.CHIME_SOUND, next).apply();
        return next;
    }

    @Override
    public void putBool(String key, boolean v) {
        wrote(key, v);
        prefs.edit().putBoolean(key, v).apply();
    }

    /** Takes the keys this instance writes from now on (null for none): what a setup control stores is recorded where it is stored. */
    void record(Sink s) {
        sink = s;
    }

    private void wrote(String key, Object value) {
        if (sink != null) {
            sink.wrote(key, value);
        }
    }

    /** Stores a number with the type the key uses (long for the times, int for the rest). */
    @Override
    public void putNumber(String key, long v) {
        if (SettingsCodec.isLong(key)) {
            wrote(key, v);
            prefs.edit().putLong(key, v).apply();
        } else {
            int n = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, v));
            wrote(key, n);
            prefs.edit().putInt(key, n).apply();
        }
    }

    /** Every stored value, to pick keys from and put back with {@link #restore} (Undo). */
    @Override
    public Map<String, Object> snapshot() {
        return new HashMap<String, Object>(all());
    }

    /** Puts back only the given keys: a key with a null value was not stored then, so it is removed. Other keys stay as they are. */
    @Override
    public void restore(Map<String, Object> saved) {
        cancelDrag();
        SharedPreferences.Editor e = prefs.edit();
        for (Map.Entry<String, Object> v : saved.entrySet()) {
            Object o = v.getValue();
            wrote(v.getKey(), o);
            if (o == null) {
                e.remove(v.getKey());
            } else if (o instanceof Boolean) {
                e.putBoolean(v.getKey(), (Boolean) o);
            } else if (o instanceof Integer) {
                e.putInt(v.getKey(), (Integer) o);
            } else if (o instanceof Long) {
                e.putLong(v.getKey(), (Long) o);
            } else if (o instanceof String) {
                e.putString(v.getKey(), (String) o);
            }
        }
        e.apply();
    }

    /** Removes only the given keys, so each goes back to its default (a Settings page's "Reset section"). */
    void resetKeys(String... keys) {
        cancelDrag();
        SharedPreferences.Editor e = prefs.edit();
        for (String key : keys) {
            e.remove(key);
        }
        e.apply();
    }

    /** Developer mode: off until the About version line is tapped 7 times. Reset never touches it (S146 D10). */
    boolean devMode() {
        return prefs.getBoolean(DEV_MODE, false);
    }

    void setDevMode(boolean on) {
        putBool(DEV_MODE, on);
        if (!on) {
            // Turning developer mode off turns its sleep switch off too (S186c)
            prefs.edit().remove(KEEP_SIGN).apply();
        }
        if (!on) {
            // and the screen tests' switch (L13)
            prefs.edit().remove(KEEP_CHECKS).apply();
        }
        if (!on) {
            prefs.edit().remove(TEST_BUILDS).apply();
        }
    }

    /** The Settings UI size now stored, as an index into {@link Theme#UI_SIZE_NAMES}: M+ when none is stored or the name is unknown (U21). */
    int uiSize() {
        return UiSize.index(SettingsCodec.string(all(), Theme.UI_SIZE_KEY, null));
    }

    /** Stores the UI size by its name. Not a setting of any page: no Undo entry, and neither Reset all nor a section Reset touches it (U21a 3). */
    void setUiSize(int index) {
        prefs.edit().putString(Theme.UI_SIZE_KEY, UiSize.name(index)).apply();
    }

    /** The Drive notification choice (N2e): true = Silent. The drive reads it once, when it starts. */
    boolean driveNotifQuiet() {
        return prefs.getBoolean(SettingsCodec.DRIVE_NOTIF_QUIET, false);
    }

    /** The stored developer switch alone (S186b); the drive ANDs it with developer mode at screen off. */
    boolean keepSign() {
        return prefs.getBoolean(KEEP_SIGN, false);
    }

    /** Whether screen checks keep running while the car moves (L13): the stored switch AND developer mode. */
    boolean keepChecks() {
        return devMode() && prefs.getBoolean(KEEP_CHECKS, false);
    }

    /** Whether the update check offers test builds (R7): the stored switch AND developer mode. */
    boolean testBuilds() {
        return devMode() && prefs.getBoolean(TEST_BUILDS, false);
    }

    /** The version whose What's new was seen last, or null when none is stored. */
    String lastSeen() {
        return prefs.getString(LAST_SEEN, null);
    }

    void setLastSeen(String version) {
        prefs.edit().putString(LAST_SEEN, version).apply();
    }

    /** True when anything is stored besides the last seen version: this is an update from a build that never stored it (S150 P9). */
    boolean anyStored() {
        for (String key : all().keySet()) {
            if (!LAST_SEEN.equals(key)) {
                return true;
            }
        }
        return false;
    }

    /** Reset: every setting back to its default. The rail's place and hidden state and the HUD's place stay (K7). */
    void resetSettings() {
        cancelDrag();
        SharedPreferences.Editor e = prefs.edit();
        for (String key : SettingsCodec.RESET_KEYS) {
            e.remove(key);
        }
        e.apply();
    }

    /** The screen look now stored (B-4). */
    WarningLook screenLook() {
        return Looks.screen(all());
    }

    /** The sign's Opacity in percent on the centre screen or on the HUD (power-bar D28a). */
    int signOpacity(boolean hud) {
        return SettingsCodec.itemOpacity(all(), hud ? SettingsCodec.SIGN_OP_HUD : SettingsCodec.SIGN_OP_SCREEN);
    }

    /** One place's sign rest (sign-fade SF1, NL1): the options with their shares and waits. Read at a tick or a stored change, never per frame. */
    SignRest.Config signRest(boolean hud) {
        return SettingsCodec.signRest(all(), hud);
    }

    /** How the sign's number rolls (sign-roll SR4): {@link SignRoll#ONE_STEP} or {@link SignRoll#THROUGH}. Read at a tick or a stored change, never per frame. */
    int signRoll() {
        return SettingsCodec.signRoll(all());
    }

    /** The HUD look: the screen look while the HUD follows it. */
    WarningLook hudLook() {
        return Looks.hud(all());
    }

    /** The names of Standard, Calm, Loud and the saved looks, in cycle order (hook for the quick button, A3c). */
    List<String> lookNames() {
        return Looks.names(all());
    }

    /** The name of the look in use, or null when the stored look matches none. */
    @Override
    public String lookName() {
        return Looks.activeName(all());
    }

    /** Switches to the next look and returns its name; the running drive picks it up through the change listener. */
    @Override
    public String cycleLook() {
        storeLooks(Looks.cycle(all()));
        return Looks.activeName(all());
    }

    /** Stores what a {@link Looks} change returned; null (a refused change) stores nothing. */
    void storeLooks(Map<String, Object> writes) {
        if (writes == null) {
            return;
        }
        SharedPreferences.Editor e = prefs.edit();
        for (Map.Entry<String, Object> w : writes.entrySet()) {
            wrote(w.getKey(), w.getValue());
            if (w.getValue() instanceof Boolean) {
                e.putBoolean(w.getKey(), (Boolean) w.getValue());
            } else if (w.getValue() instanceof String) {
                e.putString(w.getKey(), (String) w.getValue());
            } else {
                e.remove(w.getKey());
            }
        }
        e.apply();
    }

    /** Where the rail is: its side, its height as a share, and whether it is hidden. */
    void setPlace(int side, int yPct, boolean hidden) {
        prefs.edit().putInt(SettingsCodec.SIDE, side).putInt(SettingsCodec.Y, yPct).putBoolean(SettingsCodec.HIDDEN, hidden)
                .apply();
    }

    /** A free place, in one write: the side the tab would take, the left and top as shares, the style and whether it is hidden (S88). */
    void setSpot(int side, int xFine, int yFine, int style, boolean hidden) {
        prefs.edit().putInt(SettingsCodec.SIDE, side).putInt(SettingsCodec.X, Math.round(xFine / (float) Options.FINE_UNIT))
                .putInt(SettingsCodec.Y, Math.round(yFine / (float) Options.FINE_UNIT)).putInt(SettingsCodec.XF, xFine)
                .putInt(SettingsCodec.YF, yFine).putInt(SettingsCodec.STYLE, style).putBoolean(SettingsCodec.HIDDEN, hidden).remove(TAB_Y)
                .apply();
    }

    /** A rail that goes to its tab: the side and the tab's own height. The place and style it comes back to stay as they were (S136a O3, R183). */
    void setTab(int side, int yFine) {
        prefs.edit().putInt(SettingsCodec.SIDE, side).putInt(TAB_Y, yFine).putBoolean(SettingsCodec.HIDDEN, true).apply();
    }

    /** The hidden tab's height, or {@code fallback} when it was hidden without a drag. */
    int tabFine(int fallback) {
        return prefs.getInt(TAB_Y, fallback);
    }

    /** The style alone: a horizontal rail whose edge the new snapping choice no longer uses turns upright (S136a O1). */
    void setStyle(int style) {
        prefs.edit().putInt(SettingsCodec.STYLE, style).apply();
    }

    void setHidden(boolean hidden) {
        SharedPreferences.Editor e = prefs.edit().putBoolean(SettingsCodec.HIDDEN, hidden);
        if (!hidden) {
            e.remove(TAB_Y);
        }
        e.apply();
    }

    /** The rail's size step: an index into {@link Theme#RAIL_SCALES}. */
    @Override
    public int railSize() {
        return SettingsCodec.railSize(all());
    }

    /** The hidden tab's look: {@code Theme.TAB_FLAG}, {@code TAB_PILL} or {@code TAB_PLATE} (H2). */
    public int tabLook() {
        return SettingsCodec.tabLook(all());
    }

    /** The Preview length in seconds, 5 to 30 (S87). */
    int previewSeconds() {
        return SettingsCodec.previewSeconds(all());
    }

    /** Whether the Preview also plays on the real HUD (S144a). */
    boolean hudPreview() {
        return SettingsCodec.hudPreview(all());
    }

    /** Whether the rail's list is open (S93): closed by default, and kept across drives. */
    boolean railExpanded() {
        return SettingsCodec.railExpanded(all());
    }

    void setRailExpanded(boolean open) {
        putBool(SettingsCodec.RAIL_EXPANDED, open);
    }

    /** The glow strength of the sign's ring, 0 to 100 % (S97). */
    int glowStrength() {
        return SettingsCodec.glowStrength(all());
    }

    /** The quick button's on switch (S67): on by default. */
    boolean quickOn() {
        return SettingsCodec.bool(all(), SettingsCodec.QUICK_ON, true);
    }

    int quickSide() {
        return SettingsCodec.quickSide(all());
    }

    int quickY() {
        return SettingsCodec.quickY(all());
    }

    /** The quick button's side and height; a drag stores it. */
    void setQuickPlace(int side, int yPct) {
        prefs.edit().putInt(SettingsCodec.QUICK_SIDE, side).putInt(SettingsCodec.QUICK_Y, yPct).apply();
    }

    /** The quick panel's remembered tab (a UI preference: no Reset puts it back). */
    @Override
    public int quickTab() {
        return SettingsCodec.quickTab(all());
    }

    @Override
    public void setQuickTab(int tab) {
        prefs.edit().putInt(SettingsCodec.QUICK_TAB, QuickTabs.clamp(tab)).apply();
    }

    /** The items in the panel, in order. */
    QuickItems.Item[] quickItems() {
        return SettingsCodec.quickItems(all());
    }

    /** The slot values as the Settings page shows them, -1 for an empty slot. */
    int[] quickSlots() {
        return SettingsCodec.quickSlots(all());
    }

    /** Stores a whole item list, so a slot that was never stored does not fall back to the default. */
    void setQuickSlots(int[] slots) {
        SharedPreferences.Editor e = prefs.edit();
        for (int i = 0; i < SettingsCodec.QUICK_SLOTS.length; i++) {
            e.putInt(SettingsCodec.QUICK_SLOTS[i], slots[i]);
        }
        e.apply();
    }

    /** The page Settings had open, as an index of {@link SettingsPages#NAMES}; the first page when none is stored or the name is unknown. */
    int settingsPage() {
        return PageFrame.pageNamed(SettingsCodec.string(all(), SettingsCodec.SETTINGS_PAGE, null));
    }

    void setSettingsPage(int page) {
        prefs.edit().putString(SettingsCodec.SETTINGS_PAGE, PageFrame.pageKey(page)).apply();
    }

    /** The change listener must be held in a field by its owner: the preferences keep only a weak reference (K3). */
    void listen(SharedPreferences.OnSharedPreferenceChangeListener l) {
        prefs.registerOnSharedPreferenceChangeListener(l);
    }

    void unlisten(SharedPreferences.OnSharedPreferenceChangeListener l) {
        prefs.unregisterOnSharedPreferenceChangeListener(l);
    }

    /** Tells the running drive that the corrections file changed. */
    void editsChanged() {
        prefs.edit().putInt(EDITS_REV, SettingsCodec.integer(all(), EDITS_REV, 0) + 1).apply();
    }

    /** The guided setup was left on purpose (Not now, Close, Finish) or was opened from Settings: it does not open by itself again. */
    boolean wizardSeen() {
        return prefs.getBoolean(W_SEEN, false);
    }

    void setWizardSeen() {
        prefs.edit().putBoolean(W_SEEN, true).apply();
    }

    /** The guided setup was finished once. */
    boolean wizardDone() {
        return prefs.getBoolean(W_DONE, false);
    }

    void setWizardDone() {
        prefs.edit().putBoolean(W_DONE, true).putInt(W_STEP, 0).apply();
    }

    /** The step the setup was last on (1 and up), for Continue; 0 for none. */
    int wizardStep() {
        return prefs.getInt(W_STEP, 0);
    }

    void setWizardStep(int step) {
        prefs.edit().putInt(W_STEP, step).apply();
    }

    /** The setup's starting point and marks as text, for Undo all (S150 P4); empty for none. */
    String wizardBase() {
        return SettingsCodec.string(all(), W_BASE, "");
    }

    void setWizardBase(String text) {
        prefs.edit().putString(W_BASE, text).apply();
    }

    /** The first-start setup is asked for: the Speed Limit screen sets it and the Settings screen takes it (and clears it). */
    void requestWizard() {
        prefs.edit().putBoolean(W_OPEN, true).apply();
    }

    boolean takeWizardRequest() {
        boolean asked = prefs.getBoolean(W_OPEN, false);
        if (asked) {
            prefs.edit().remove(W_OPEN).apply();
        }
        return asked;
    }

    /** True when the user has stored any setting: a key other than the app's own notes (see {@link WizardModel#hasSettings}). */
    boolean hasStoredSettings() {
        return WizardModel.hasSettings(all().keySet());
    }

    boolean askedLocation() {
        return prefs.getBoolean(ASKED_LOCATION, false);
    }

    void setAskedLocation() {
        prefs.edit().putBoolean(ASKED_LOCATION, true).apply();
    }

    boolean locationRefused() {
        return prefs.getBoolean(LOCATION_REFUSED, false);
    }

    boolean locationSeen() {
        return prefs.getBoolean(LOCATION_SEEN, false);
    }

    int locationDenials() {
        return prefs.getInt(LOCATION_DENIALS, -1);
    }

    /** Writes what the asks left behind. A grant stores zero and false, never deletes: a missing count reads as an earlier build's (U18). */
    void setLocationHistory(boolean seen, int denials, boolean refused) {
        prefs.edit().putBoolean(LOCATION_SEEN, seen).putInt(LOCATION_DENIALS, denials).putBoolean(LOCATION_REFUSED, refused).apply();
    }

    /** Whether the notes of the location asks say anything: a rationale seen, a denial counted or a refusal for good. */
    boolean locationHistoryKept() {
        return locationSeen() || locationDenials() > 0 || locationRefused();
    }

    /** The rationale was showing when an ask was made: that is seen for good. */
    void setLocationSeen() {
        prefs.edit().putBoolean(LOCATION_SEEN, true).apply();
    }

    void setLocationDenials(int denials) {
        prefs.edit().putInt(LOCATION_DENIALS, denials).apply();
    }

    /** The HUD sign switch (S54 item 6): on by default. */
    @Override
    public boolean hudOn() {
        return SettingsCodec.bool(all(), SettingsCodec.HUD_ON, true);
    }

    void setHudOn(boolean on) {
        putBool(SettingsCodec.HUD_ON, on);
    }

    /** Whether the sign, rail and power bar stay on over our own screens (SS14); On unless stored Off. */
    boolean showOverOwn() {
        return SettingsCodec.bool(all(), SettingsCodec.SHOW_OVER_OWN, true);
    }

    /** The "Show the sign in P" switch (S187): on by default. */
    boolean showInP() {
        return SettingsCodec.bool(all(), SettingsCodec.SHOW_IN_P, true);
    }

    /** The sign and rail on the centre screen (U27c): on by default; off hides them, the Quick button and the HUD stay. */
    boolean slScreen() {
        return SettingsCodec.bool(all(), SettingsCodec.SL_SCREEN, true);
    }

    /** The over-limit flash, edge and ring (U27c): on by default; shows only while the over-limit warning is on too. */
    boolean warnVisual() {
        return SettingsCodec.bool(all(), SettingsCodec.WARN_VISUAL, true);
    }

    /** The HUD double blink (overlimit-blink D10): off by default; shows only while the visual warning is on too. */
    boolean hudDoubleBlink() {
        return SettingsCodec.bool(all(), SettingsCodec.HUD_DOUBLE_BLINK, false);
    }

    /** The HUD double blink's speed step (7 Dec list b): 1 to 5, 3 by default; a value outside the range is cut to it. */
    int hudDoubleBlinkSpeed() {
        return SettingsCodec.stepped(all(), SettingsCodec.HUD_DBL_SPEED, Theme.DBL_SPEED_MIN, Theme.DBL_SPEED_MAX, 1, Theme.DBL_SPEED_DEFAULT);
    }

    /** The turn-signal arrows switch (hud-signals D3): on by default. */
    boolean hudSignals() {
        return SettingsCodec.bool(all(), SettingsCodec.HUD_SIGNALS, true);
    }

    /** Auto-shift HUD elements when the car toggles Dynamic view: fallback default (on by default). */
    boolean hudShiftDynamic() {
        return SettingsCodec.bool(all(), SettingsCodec.HUD_SHIFT_DYNAMIC, true);
    }

    /** Auto-shift HUD elements when live HUD navigation turns on/off: fallback default (off by default). */
    boolean hudShiftNav() {
        return SettingsCodec.bool(all(), SettingsCodec.HUD_SHIFT_NAV, false);
    }

    /** How enabled elements shift: {@link HudModes#STYLE_LAYOUT} (0) or {@link HudModes#STYLE_CAR} (1, left only by car distance). */
    int hudShiftStyle() {
        int raw = SettingsCodec.integer(all(), SettingsCodec.HUD_SHIFT_STYLE, HudModes.STYLE_LAYOUT);
        return raw == HudModes.STYLE_CAR ? HudModes.STYLE_CAR : HudModes.STYLE_LAYOUT;
    }

    /** Whether element {@code item} ({@code HudModes.ITEM_*}) auto-shifts for Dynamic view. */
    boolean hudShiftDynamic(int item) {
        Map<String, ?> m = all();
        boolean fallback = SettingsCodec.bool(m, SettingsCodec.HUD_SHIFT_DYNAMIC, true);
        return item >= 0 && item < SettingsCodec.HUD_SHIFT_DYN_KEYS.length
            ? SettingsCodec.bool(m, SettingsCodec.HUD_SHIFT_DYN_KEYS[item], fallback) : fallback;
    }

    /** Whether element {@code item} ({@code HudModes.ITEM_*}) auto-shifts for Navigation. */
    boolean hudShiftNav(int item) {
        Map<String, ?> m = all();
        boolean fallback = SettingsCodec.bool(m, SettingsCodec.HUD_SHIFT_NAV, false);
        return item >= 0 && item < SettingsCodec.HUD_SHIFT_NAV_KEYS.length
            ? SettingsCodec.bool(m, SettingsCodec.HUD_SHIFT_NAV_KEYS[item], fallback) : fallback;
    }

    /** Per-element Dynamic view auto-shift flags in {@code HudModes.ITEM_*} order. */
    boolean[] hudShiftDynamicAll() {
        boolean[] out = new boolean[HudModes.ITEM_COUNT];
        for (int i = 0; i < out.length; i++) {
            out[i] = hudShiftDynamic(i);
        }
        return out;
    }

    /** Per-element Navigation auto-shift flags in {@code HudModes.ITEM_*} order. */
    boolean[] hudShiftNavAll() {
        boolean[] out = new boolean[HudModes.ITEM_COUNT];
        for (int i = 0; i < out.length; i++) {
            out[i] = hudShiftNav(i);
        }
        return out;
    }

    /** The HUD blind-spot monitoring edge alert switch (hud-bsm): off until switched on. */
    boolean hudBsm() {
        return HudBsm.on(all());
    }

    int hudBsmStyle() {
        return HudBsm.style(all());
    }

    int hudBsmThick() {
        return HudBsm.thick(all());
    }

    int hudBsmStrength() {
        return HudBsm.strength(all());
    }

    int hudBsmReach() {
        return HudBsm.reach(all());
    }

    int hudBsmLength() {
        return HudBsm.length(all());
    }

    int hudBsmOpacity() {
        return HudBsm.opacity(all());
    }

    int hudBsmPulseMs() {
        return HudBsm.pulseMs(all());
    }

    int hudBsmBlinkMs() {
        return HudBsm.blinkMs(all());
    }

    HudBsm.Config hudBsmConfig() {
        return HudBsm.config(all());
    }

    /** The turn-signal looks for a mode (hud-edge-glow D4a): every look setting, the area and the boxes the bands keep off. */
    SignalSpec signalSpec(HudMode mode) {
        HudModes modes = HudModes.shared();
        return modes.editing() == null && mode == modes.shown()
            ? modes.resolveSignalSpec(hudStored()) : SignalSpec.of(hudStored(), mode);
    }

    /** The two arrows' drawn boxes of a mode: left, top, width, height in display pixels (the left arrow's, then the right's). */
    int[][] hudArrows(HudMode mode) {
        HudModes modes = HudModes.shared();
        return modes.editing() == null && mode == modes.shown()
            ? modes.resolveArrows(hudStored(), hudArea()) : HudArrows.boxes(hudStored(), mode);
    }

    /** The power bar's switches, look and sizes (power-bar D3), every value inside its Theme range; a place with no direction of its own starts from the old shared one, never from the other place (D9, D9a). */
    PowerBar.Look powerLook() {
        return PowerBar.look(all());
    }

    /** The centre-screen power bar's stored place: left and top in hundredths of a percent of the free area's room. */
    int[] powerPlace() {
        migratePlaces();
        return new int[] {PowerBar.floatX(all()), PowerBar.floatY(all())};
    }

    /** The thin bar's stored place (power-float-controls C4): left and top in hundredths of a percent of the free area's room. */
    int[] powerMiniPlace() {
        return new int[] {PowerBar.miniX(all()), PowerBar.miniY(all())};
    }

    /** The power bar's drawn box on the HUD for a mode: left, top, width and height in display pixels, inside the area and off the car's boxes. */
    int[] hudPowerBox(HudMode mode) {
        HudModes modes = HudModes.shared();
        return modes.editing() == null && mode == modes.shown()
            ? modes.resolvePowerBox(hudStored(), hudArea()) : PowerHud.box(hudStored(), mode);
    }

    /** Where Standard's sign sits, 0 to 100 % of its free range, worked out from its place in pixels (S54 item 4, S129d). */
    int hudX() {
        return HudPlaces.percent(hudStored())[0];
    }

    int hudY() {
        return HudPlaces.percent(hudStored())[1];
    }

    /**
     * The stored settings with Standard's sign place in pixels: an old percentage place is converted the first time it is read, once,
     * with no change on the HUD (S129d). Dynamic and Navigation have no place until the user sets one.
     */
    Map<String, ?> hudStored() {
        Map<String, Object> converted = HudPlaces.migration(all());
        if (!converted.isEmpty()) {
            writeHud(converted);
        }
        Map<String, Object> fresh = HudPlaces.defaultMigration(all());
        if (!fresh.isEmpty()) {
            writeHud(fresh);
        }
        migratePlaces();
        return all();
    }

    /** The one migration of D29: an older place of the bar and the meter together goes to the kind selected now, once (nothing old left, nothing written). */
    private void migratePlaces() {
        Map<String, Object> moved = PowerHud.migration(all());
        if (!moved.isEmpty()) {
            writeHud(moved);
        }
    }

    /** The drawn box of a mode: left, top and side in display pixels, inside the visible area. */
    int[] hudBox(HudMode mode) {
        HudModes modes = HudModes.shared();
        if (modes.editing() == null && mode == modes.shown()) {
            return modes.resolveSignBox(hudStored(), hudArea(), hudSize());
        }
        return HudPlaces.box(hudStored(), mode);
    }

    /** Applies the writes of {@link HudPlaces}: a number is stored, a null removes the key. One edit, so a listener sees one change. */
    void writeHud(Map<String, Object> writes) {
        SharedPreferences.Editor e = prefs.edit();
        for (Map.Entry<String, Object> w : writes.entrySet()) {
            if (w.getValue() == null) {
                e.remove(w.getKey());
            } else if (w.getValue() instanceof Boolean) {
                e.putBoolean(w.getKey(), (Boolean) w.getValue());
            } else {
                e.putInt(w.getKey(), (Integer) w.getValue());
            }
        }
        e.apply();
    }

    /** Holds drag changes in memory without touching storage until {@link #commitDrag} (F4). */
    void stageHud(Map<String, Object> writes) {
        if (writes == null || writes.isEmpty()) {
            return;
        }
        synchronized (DRAG_LOCK) {
            if (staged == null) {
                staged = new HashMap<>();
            }
            staged.putAll(writes);
        }
    }

    /** Commits all staged drag changes in one edit, or writes nothing if every staged key matches what is already stored (F4). */
    boolean commitDrag() {
        Map<String, Object> pending;
        synchronized (DRAG_LOCK) {
            if (staged == null || staged.isEmpty()) {
                staged = null;
                return false;
            }
            pending = staged;
            staged = null;
        }
        Map<String, ?> stored = prefs.getAll();
        boolean changed = false;
        for (Map.Entry<String, Object> e : pending.entrySet()) {
            Object now = stored.get(e.getKey());
            Object want = e.getValue();
            if (want == null ? now != null : !want.equals(now)) {
                changed = true;
                break;
            }
        }
        if (changed) {
            writeHud(pending);
        }
        return changed;
    }

    /** Discards any staged drag changes without writing to storage. */
    static void cancelDrag() {
        synchronized (DRAG_LOCK) {
            staged = null;
        }
    }

    /** True while staged drag changes are waiting in memory. */
    static boolean hasStaged() {
        synchronized (DRAG_LOCK) {
            return staged != null && !staged.isEmpty();
        }
    }

    /** The stored sprint measure's three keys; kept apart from the settings, so a change reaches no re-apply (the keys start with {@link SprintSize#PREFIX}). */
    static final String SPRINT_START = SprintSize.PREFIX + "ms";
    static final String SPRINT_END = SprintSize.PREFIX + "me";
    static final String SPRINT_UNIT = SprintSize.PREFIX + "mu";

    /** What the sprint measures: the stored measure, else 0-100 km/h. */
    SprintMeasure sprintMeasure() {
        Map<String, ?> m = all();
        return SprintMeasure.of(SettingsCodec.integer(m, SPRINT_START, 0), SettingsCodec.integer(m, SPRINT_END, Theme.SPRINT_DEFAULT_END_KMH),
                SettingsCodec.integer(m, SPRINT_UNIT, SprintMeasure.KMH));
    }

    void setSprintMeasure(SprintMeasure measure) {
        Map<String, Object> writes = new HashMap<>();
        writes.put(SPRINT_START, measure.start);
        writes.put(SPRINT_END, measure.end);
        writes.put(SPRINT_UNIT, measure.unit);
        writeHud(writes);
    }

    /** True when Arm must show the safety notice first: a real Arm and the stored version is not the notice's version now (SP45 O4). */
    boolean sprintNoticeNeeded(boolean simulated) {
        return SprintNotice.needed(all(), simulated, devMode());
    }

    /** The accept button's one write: the version of the notice now. */
    void acceptSprintNotice() {
        Map<String, Object> writes = new HashMap<>();
        writes.put(SettingsCodec.SPRINT_NOTICE, Theme.SPRINT_NOTICE_VERSION);
        writeHud(writes);
    }

    /** The sprint meter's "Show on the HUD" switch (on by default). */
    boolean sprintHudOn() {
        return SprintHud.on(all());
    }

    void setSprintHudOn(boolean on) {
        Map<String, Object> writes = new HashMap<>();
        writes.put(SettingsCodec.SPRINT_HUD_ON, on);
        writeHud(writes);
    }

    /** The sprint meter's width in HUD pixels. */
    int sprintHudWidth() {
        return SprintHud.width(all());
    }

    void setSprintHudWidth(int width) {
        Map<String, Object> writes = new HashMap<>();
        writes.put(SettingsCodec.SPRINT_HUD_W, SprintHud.clampWidth(width));
        writeHud(writes);
    }

    /** The sprint meter's box in a mode: left, top, width, height in display pixels, or null when no place clear of the sign is left. */
    int[] sprintHudBox(HudMode mode) {
        HudModes modes = HudModes.shared();
        return modes.editing() == null && mode == modes.shown()
            ? modes.resolveSprintBox(hudStored(), hudArea()) : SprintHud.box(hudStored(), mode);
    }

    /** One inset, stopped at the sign (S129c): the slider cannot take a side past the drawn box of any mode that has a place. */
    void setHudInset(int side, int value) {
        writeHud(HudPlaces.sideWrites(hudStored(), side, value));
    }

    int hudSize() {
        return HudLayout.clampSize(SettingsCodec.integer(all(), SettingsCodec.HUD_SIZE, HudLayout.DEFAULT_SIZE));
    }

    /** One inset of the HUD visible area in HUD pixels (S103); {@code side} is 0 left, 1 top, 2 right, 3 bottom. */
    int hudInset(int side) {
        int[] defaults = {Theme.HUD_INSET_LEFT, Theme.HUD_INSET_TOP, Theme.HUD_INSET_RIGHT, Theme.HUD_INSET_BOTTOM};
        return HudLayout.clampInset(SettingsCodec.integer(all(), SettingsCodec.HUD_INSETS[side], defaults[side]));
    }

    /** The four stored insets, left, top, right and bottom: the values the sliders and the HUD border labels show (S103, S117b). */
    int[] hudInsets() {
        return new int[] {hudInset(0), hudInset(1), hudInset(2), hudInset(3)};
    }

    /** The HUD visible area: left, top, width, height (S100, S103). */
    int[] hudArea() {
        return HudLayout.area(hudInset(0), hudInset(1), hudInset(2), hudInset(3));
    }

    /** Whether the yellow HUD visible-area border draws a full box instead of corners only. */
    boolean hudAreaFull() {
        return SettingsCodec.hudAreaFull(all());
    }

    boolean hudSignWhite() {
        Object v = all().get(SettingsCodec.HUD_SIGN_WHITE);
        if (v instanceof Boolean) {
            return (Boolean) v;
        }
        return SettingsCodec.integer(all(), SettingsCodec.HUD_SIGN_WHITE, 0) != 0;
    }

    /**
     * Stores Standard's place (percent from the HUD page's sliders) and the size, clamped so a stored value is always inside the
     * display (S53 H6). A size change keeps each mode's centre (S129e 6). The old percentage keys are no longer written.
     */
    void setHud(int x, int y, int size) {
        writeHud(HudPlaces.setPercent(hudStored(), x, y, size));
    }

    /** Speed camera settings snapshot (A6). */
    CameraEngine.Config camConfig() {
        return CameraEngine.fromStored(all());
    }

    boolean camOn() {
        return SettingsCodec.bool(all(), SettingsCodec.CAM_ON, true);
    }

    void setCamOn(boolean on) {
        putBool(SettingsCodec.CAM_ON, on);
    }

    java.util.Set<Long> camMuted() {
        return CameraStore.parseMuted(SettingsCodec.string(all(), SettingsCodec.CAM_MUTED, ""));
    }

    void setCamMuted(java.util.Set<Long> ids) {
        prefs.edit().putString(SettingsCodec.CAM_MUTED, CameraStore.formatMuted(ids)).apply();
    }

    boolean toggleCamMuted(long id) {
        java.util.Set<Long> muted = camMuted();
        boolean nowMuted;
        if (muted.contains(id)) {
            muted.remove(id);
            nowMuted = false;
        } else {
            muted.add(id);
            nowMuted = true;
        }
        setCamMuted(muted);
        return nowMuted;
    }

    java.util.List<CameraStore.UserCamera> camUsers() {
        return CameraStore.parseUsers(SettingsCodec.string(all(), SettingsCodec.CAM_USER_LIST, ""));
    }

    void setCamUsers(java.util.List<CameraStore.UserCamera> users) {
        prefs.edit().putString(SettingsCodec.CAM_USER_LIST, CameraStore.formatUsers(users)).apply();
    }

    String mapActiveId() {
        return SettingsCodec.string(all(), SettingsCodec.MAP_ACTIVE_ID, PackMeta.BUNDLED_ID);
    }

    boolean mapBundledOff() {
        return SettingsCodec.bool(all(), SettingsCodec.MAP_BUNDLED_OFF, false);
    }

    boolean mapAutoSwitch() {
        return SettingsCodec.bool(all(), SettingsCodec.MAP_AUTO_SWITCH, true);
    }

    void setMapAutoSwitch(boolean on) {
        prefs.edit().putBoolean(SettingsCodec.MAP_AUTO_SWITCH, on).apply();
    }

    void putString(String key, String value) {
        prefs.edit().putString(key, value).apply();
    }
}
