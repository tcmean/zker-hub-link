package com.zkerhub.link.app;

/**
 * The stored keys each Settings page owns, for its "Reset section" button (DECISIONS S83, S124b 3, settings-structure SS1 to SS3). No key is in two
 * sections, and the saved looks, the rail's place, its hidden state and the theme are in none: a section Reset never touches another page. App
 * owns no keys; "Reset all settings" stays there. Layout owns only its "Car blockage" switch (L4); its own "Reset layout" button puts the area and the open mode's sign
 * back (S129). Speed limit's HUD page does not reset the sign's place: places are put back on Layout (SS3). Sign and Edge share the stored looks (one
 * text for the screen look and one for the HUD look), so none of them owns a look key: each owns the look's fields it shows ({@link #fieldsOf}),
 * and its Reset puts only those fields back to the default look's values. The two power-bar directions are written, not removed: a removed key
 * would fall back to the old shared direction (refuter-02 row 9), see {@link #writtenOf}.
 */
final class SectionKeys {
    private static final String[][] KEYS = {
        // Speed limit: Sources (with the Speed group), Over-limit, Sign, Edge, Chime, HUD
        {SettingsCodec.OSM, SettingsCodec.CAR, SettingsCodec.HUD_SOURCE, SettingsCodec.LIMIT_STALE, SettingsCodec.SIGN_BADGE,
            SettingsCodec.GPS_FALLBACK, SettingsCodec.CAR_STALE},
        {SettingsCodec.MASTER, SettingsCodec.WARN_VISUAL, SettingsCodec.HUD_DOUBLE_BLINK, SettingsCodec.HUD_DBL_SPEED, SettingsCodec.MARGIN_PERCENT, SettingsCodec.MARGIN, SettingsCodec.CLEAR_BY, SettingsCodec.MIN_TIME,
            SettingsCodec.WARN_DEFAULT, SettingsCodec.SNOOZE_LEN},
        {SettingsCodec.GLOW_STRENGTH, SettingsCodec.SIGN_OP_SCREEN, SettingsCodec.SL_SCREEN, SettingsCodec.SIGN_ROLL,
            SettingsCodec.SIGN_NOLIMIT_SCREEN, SettingsCodec.SIGN_FADE_NOT_SCREEN, SettingsCodec.SIGN_FADE_NOT_PCT_SCREEN, SettingsCodec.SIGN_FADE_NOT_S_SCREEN,
            SettingsCodec.SIGN_FADE_SAME_SCREEN, SettingsCodec.SIGN_FADE_SAME_PCT_SCREEN, SettingsCodec.SIGN_FADE_SAME_S_SCREEN},
        {},
        {SettingsCodec.CHIME_ON, SettingsCodec.CHIME_SOUND, SettingsCodec.CHIME_REPEAT, SettingsCodec.CHIME_LENGTH, SettingsCodec.CHIME_GAP,
            SettingsCodec.VOLUME, SettingsCodec.CHIME_CHANNEL, SettingsCodec.RISING, SettingsCodec.RISING_START, SettingsCodec.RISING_MAX,
            SettingsCodec.RISING_AT, SettingsCodec.FADE},
        {SettingsCodec.HUD_ON, SettingsCodec.HUD_SIZE, SettingsCodec.SIGN_OP_HUD, SettingsCodec.HUD_SIGN_WHITE,
            SettingsCodec.SIGN_NOLIMIT_HUD, SettingsCodec.SIGN_FADE_NOT_HUD, SettingsCodec.SIGN_FADE_NOT_PCT_HUD, SettingsCodec.SIGN_FADE_NOT_S_HUD,
            SettingsCodec.SIGN_FADE_SAME_HUD, SettingsCodec.SIGN_FADE_SAME_PCT_HUD, SettingsCodec.SIGN_FADE_SAME_S_HUD},
        // Power bar: Look, Screen, HUD
        {SettingsCodec.POWER_STYLE, SettingsCodec.POWER_CORNER, SettingsCodec.POWER_FILL, SettingsCodec.POWER_ACCEL_COLOUR,
            SettingsCodec.POWER_REGEN_COLOUR, SettingsCodec.POWER_REGEN_LEN, SettingsCodec.POWER_TRACK, SettingsCodec.POWER_FULL,
            SettingsCodec.POWER_SMOOTH, SettingsCodec.POWER_BRAKE, SettingsCodec.POWER_BRAKE_FULL, SettingsCodec.POWER_REGEN_EST, SettingsCodec.POWER_REGEN_AFULL,
            SettingsCodec.POWER_REGEN_LIFT, SettingsCodec.POWER_REGEN_TAU, SettingsCodec.POWER_REGEN_MASS, SettingsCodec.POWER_REGEN_KW, SettingsCodec.POWER_METER_LABELS,
            SettingsCodec.POWER_METER_MARKS, SettingsCodec.POWER_METER_PEAK, SettingsCodec.POWER_SEGMENTS,
            SettingsCodec.POWER_RISE_GLOW, SettingsCodec.POWER_RISE_STR, SettingsCodec.POWER_END_ACCEL, SettingsCodec.POWER_END_REGEN,
            SettingsCodec.POWER_COLOUR_MODE, SettingsCodec.POWER_FULL_COLOUR, SettingsCodec.POWER_FULL_REGEN, SettingsCodec.POWER_METER_CUT, SettingsCodec.POWER_SHOW},
        {SettingsCodec.POWER_FLOAT, SettingsCodec.POWER_SCREEN_ANALOG, SettingsCodec.POWER_ORIENT, SettingsCodec.POWER_LEN,
            SettingsCodec.POWER_THICK, SettingsCodec.POWER_METER_SIZE, SettingsCodec.POWER_MINI, SettingsCodec.POWER_STAND, SettingsCodec.POWER_STAND_ADJUST, SettingsCodec.POWER_STAND_GLOW, SettingsCodec.POWER_STAND_OUTLINE, SettingsCodec.POWER_VIS_SCREEN,
            SettingsCodec.POWER_SCREEN_LOOK, SettingsCodec.POWER_OP_SCREEN},
        {SettingsCodec.POWER_HUD, SettingsCodec.POWER_HUD_LOOK, SettingsCodec.POWER_HUD_ORIENT, SettingsCodec.POWER_HUD_LEN,
            SettingsCodec.POWER_HUD_THICK, SettingsCodec.POWER_METER_HUD_SIZE, SettingsCodec.POWER_EDGE, SettingsCodec.POWER_EDGE_THICK,
            SettingsCodec.POWER_EDGE_LEN, SettingsCodec.POWER_EDGE_STR, SettingsCodec.POWER_EDGE_REACH, SettingsCodec.POWER_VIS_HUD, SettingsCodec.POWER_OP_HUD},
        // Turn signals: the switch, the looks and the two match switches (SS3), no place
        {SettingsCodec.HUD_SIGNALS, SettingsCodec.HUD_SIG_LOOK, SettingsCodec.HUD_SIG_STRENGTH, SettingsCodec.HUD_SIG_REACH, SettingsCodec.HUD_SIG_BAND,
            SettingsCodec.HUD_SIG_AW, SettingsCodec.HUD_SIG_AH, SettingsCodec.HUD_SIG_SHAPE, SettingsCodec.HUD_SIG_COLOUR,
            SettingsCodec.HUD_SIG_SWEEP_EDGE, SettingsCodec.HUD_SIG_LEN, SettingsCodec.SIGNAL_OP_HUD, SettingsCodec.HUD_MATCH_HEIGHT, SettingsCodec.HUD_MATCH_DISTANCE},
        // Display: HUD (the visible area), Layout, Rail, Quick button
        {SettingsCodec.HUD_INSET_LEFT, SettingsCodec.HUD_INSET_TOP, SettingsCodec.HUD_INSET_RIGHT, SettingsCodec.HUD_INSET_BOTTOM, SettingsCodec.HUD_AREA_FULL},
        {SettingsCodec.HUD_CAR_BLOCKAGE},
        {SettingsCodec.SHOW_OVER_OWN, SettingsCodec.SHOW_AGE, SettingsCodec.SHOW_IN_P, SettingsCodec.OPACITY, SettingsCodec.RAIL_SIZE, SettingsCodec.RAIL_EXPANDED,
            SettingsCodec.SNAP, SettingsCodec.TAB_LOOK},
        {SettingsCodec.QUICK_ON, SettingsCodec.QUICK_SLOT_0, SettingsCodec.QUICK_SLOT_1, SettingsCodec.QUICK_SLOT_2,
            SettingsCodec.QUICK_SLOT_3, SettingsCodec.QUICK_SLOT_4, SettingsCodec.QUICK_SLOT_5, SettingsCodec.QUICK_SLOT_6,
            SettingsCodec.QUICK_SLOT_7},
        // App
        {},
        // Gear tones (its own tab; its page number follows the others)
        SettingsCodec.GEAR_KEYS,
        // Charging (its own store, charge-tracker E4: Reset all and the codec never touch it, so it owns no key)
        {},
        // Sprint (settings-tidy S8, SP31): the measure and the HUD meter's switch and width; never the safety notice's acceptance (only Reset all removes it, refuter-03 P1) and never the meter's places
        {AppPrefs.SPRINT_START, AppPrefs.SPRINT_END, AppPrefs.SPRINT_UNIT, SettingsCodec.SPRINT_HUD_ON, SettingsCodec.SPRINT_HUD_W},
        // Blind spot (hud-bsm): switch, look, bar thickness, glow strength/reach, edge length, opacity, pulse period and blink timing
        {SettingsCodec.HUD_BSM, SettingsCodec.HUD_BSM_STYLE, SettingsCodec.HUD_BSM_THICK, SettingsCodec.HUD_BSM_STRENGTH,
            SettingsCodec.HUD_BSM_REACH, SettingsCodec.HUD_BSM_LENGTH, SettingsCodec.HUD_BSM_OPACITY, SettingsCodec.HUD_BSM_PULSE_MS, SettingsCodec.HUD_BSM_BLINK_MS},
        // Speed cameras (A6, under Speed limit): switch, types, distance, margin, direction, HUD and chime options (never wipes user marks or mutes)
        SettingsCodec.CAM_KEYS,
        // Offline maps (under Speed limit): downloaded packs and bundled-map toggle are managed on the page, never wiped by Reset
        {},
    };

    /** The look fields each look page shows, by the names {@link Looks#resetFields} reads; no field is on two pages. */
    private static final String[] SIGN_FIELDS = {"colour", "motion", "size", "signPct", "numberPct", "glow", "border", "blink"};
    private static final String[] EDGE_FIELDS = {"edge", "where", "style", "strength", "edgeColour"};

    private SectionKeys() {
    }

    /** The keys of one page (an index of {@link SettingsPages}); a copy, so nobody edits the table. */
    static String[] of(int page) {
        return KEYS[page].clone();
    }

    /**
     * The keys of the page whose Reset writes the default and does not remove the key: a direction removed would fall back to the shared
     * direction an older version stored (PowerBar), which may be the other one. Empty for every page but the two power-bar pages with a direction.
     */
    static String[] writtenOf(int page) {
        if (page == SettingsPages.POWER_SCREEN) {
            return new String[] {SettingsCodec.POWER_ORIENT};
        }
        if (page == SettingsPages.POWER_HUD) {
            return new String[] {SettingsCodec.POWER_HUD_ORIENT};
        }
        return new String[0];
    }

    /** The keys a page's Reset removes, so each goes back to its default: the page's keys but the written ones. */
    static String[] removedOf(int page) {
        java.util.List<String> out = new java.util.ArrayList<>(java.util.Arrays.asList(KEYS[page]));
        out.removeAll(java.util.Arrays.asList(writtenOf(page)));
        return out.toArray(new String[0]);
    }

    /** What the page's Reset writes on a stored map: the written keys with the default direction, nothing for a page with none. */
    static java.util.Map<String, Object> defaultWrites(int page) {
        java.util.Map<String, Object> out = new java.util.HashMap<>();
        for (String key : writtenOf(page)) {
            out.put(key, PowerBar.HORIZONTAL);
        }
        return out;
    }

    /** The look fields of one page: empty for every page but Sign and Edge. */
    static String[] fieldsOf(int page) {
        if (page == SettingsPages.SIGN) {
            return SIGN_FIELDS.clone();
        }
        if (page == SettingsPages.EDGE) {
            return EDGE_FIELDS.clone();
        }
        return new String[0];
    }

    /** The look texts a page's Reset writes: its own fields put back in the stored looks, nothing for a page with no look fields. */
    static java.util.Map<String, Object> lookWrites(int page, java.util.Map<String, ?> stored) {
        String[] fields = fieldsOf(page);
        return fields.length == 0 ? new java.util.HashMap<String, Object>() : Looks.resetFields(stored, fields);
    }

    /** Whether the page's Reset section has anything to put back: the top bar's button is hidden where it has not (F3). */
    static boolean resets(int page) {
        return KEYS[page].length > 0 || fieldsOf(page).length > 0;
    }
}
