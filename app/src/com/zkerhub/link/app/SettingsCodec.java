package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The pure layer between stored values and {@link Settings} / {@link Options} (DECISIONS S64, refuter-67 K1, K2). It reads
 * a map such as {@code SharedPreferences.getAll()}: a value of the wrong type, a missing key or an out-of-range value gives
 * the default or the clamped value for that one key and never an exception. The engine fields clamp in
 * {@link Settings}; the others clamp in {@link Options}. {@link #encode} is the reverse and loads back unchanged.
 */
final class SettingsCodec {
    /* engine fields */
    static final String MASTER = "s_master";
    /** Home and Settings switches (U27c): the sign and rail on the centre screen, and the over-limit flash, edge and ring; both on by default, read as plain flags. */
    static final String SL_SCREEN = "sl_screen";
    static final String WARN_VISUAL = "warn_visual";
    /** The HUD sign blinks twice each chime interval while over the limit, on top of its look (overlimit-blink D10): off by default, read as a plain flag. */
    static final String HUD_DOUBLE_BLINK = "hud_double_blink";
    /** How fast the HUD double blink goes, a step from {@link Theme#DBL_SPEED_MIN} to {@link Theme#DBL_SPEED_MAX} (7 Dec list b). */
    static final String HUD_DBL_SPEED = "hud_dbl_speed";
    static final String MARGIN_PERCENT = "s_margin_pct";
    static final String MARGIN = "s_margin";
    static final String CLEAR_BY = "s_clear";
    static final String MIN_TIME = "s_min_time";
    static final String CAR_STALE = "s_car_stale";
    static final String GPS_FALLBACK = "s_gps_fallback";
    static final String LIMIT_STALE = "s_limit_stale";
    static final String WARN_DEFAULT = "s_warn_default";
    static final String SIGN_BADGE = "s_sign_badge";
    static final String CHIME_ON = "chime_on";
    static final String CHIME_REPEAT = "s_chime_repeat";
    static final String CHIME_LENGTH = "s_chime_len";
    static final String CHIME_GAP = "s_chime_gap";
    static final String CHIME_SOUND = "s_chime_sound";
    static final String CHIME_CHANNEL = "s_chime_channel";
    /** Drive notification on About (N2e): false = With sound (the DEFAULT channel), true = Silent (the LOW channel). Read by the service, not part of Settings. */
    static final String DRIVE_NOTIF_QUIET = "drive_notif_quiet";
    static final String VOLUME = "s_volume";
    static final String RISING = "s_rising";
    static final String RISING_START = "s_rising_start";
    static final String RISING_MAX = "s_rising_max";
    static final String RISING_AT = "s_rising_at";
    static final String SNOOZE_LEN = "s_snooze_min";
    static final String FADE = "s_fade";
    /*
     * Gear tones (G1 to G7): not engine fields, so they are kept apart from Settings and read by GearTones. The master switch is off until the
     * owner turns it on (G5). Per gear, in the order P, R, N, D: whether it plays, its tone (1 to 20), Once or Repeat, and the gap between repeats.
     * With one tone for all gears the same "plays" keys say which gears are on, and the "all" tone, repeat and gap apply to them.
     */
    static final String GEAR_ON = "g_on";
    static final String GEAR_EACH = "g_each";
    static final String GEAR_TONE_ALL = "g_tone_all";
    static final String GEAR_REPEAT_ALL = "g_rep_all";
    static final String GEAR_GAP_ALL = "g_gap_all";
    static final String GEAR_VOLUME = "g_volume";
    /** The Settle time (G13b): how long a new gear must read the same before its tone plays, in ms. */
    static final String GEAR_SETTLE = "g_settle";
    static final String GEAR_PLAY_P = "g_on_p";
    static final String GEAR_PLAY_R = "g_on_r";
    static final String GEAR_PLAY_N = "g_on_n";
    static final String GEAR_PLAY_D = "g_on_d";
    static final String GEAR_TONE_P = "g_tone_p";
    static final String GEAR_TONE_R = "g_tone_r";
    static final String GEAR_TONE_N = "g_tone_n";
    static final String GEAR_TONE_D = "g_tone_d";
    static final String GEAR_REPEAT_P = "g_rep_p";
    static final String GEAR_REPEAT_R = "g_rep_r";
    static final String GEAR_REPEAT_N = "g_rep_n";
    static final String GEAR_REPEAT_D = "g_rep_d";
    static final String GEAR_GAP_P = "g_gap_p";
    static final String GEAR_GAP_R = "g_gap_r";
    static final String GEAR_GAP_N = "g_gap_n";
    static final String GEAR_GAP_D = "g_gap_d";
    static final String[] GEAR_PLAY = {GEAR_PLAY_P, GEAR_PLAY_R, GEAR_PLAY_N, GEAR_PLAY_D};
    static final String[] GEAR_TONE = {GEAR_TONE_P, GEAR_TONE_R, GEAR_TONE_N, GEAR_TONE_D};
    static final String[] GEAR_REPEAT = {GEAR_REPEAT_P, GEAR_REPEAT_R, GEAR_REPEAT_N, GEAR_REPEAT_D};
    static final String[] GEAR_GAP = {GEAR_GAP_P, GEAR_GAP_R, GEAR_GAP_N, GEAR_GAP_D};
    /* options */
    static final String OSM = "o_osm";
    static final String CAR = "o_car";
    static final String HUD_SOURCE = "o_hud_source";
    static final String THEME = "o_theme";
    static final String SIDE = "o_side";
    static final String Y = "o_y";
    static final String HIDDEN = "o_hidden";
    /** The rail's free place and style, and the Rail snapping choice (S88, S88a). A rail stored before has no x or style. */
    static final String X = "o_x";
    static final String STYLE = "o_style";
    /** The same place in hundredths of a percent (S88). */
    static final String XF = "o_xf";
    static final String YF = "o_yf";
    static final String SNAP = "o_snap";
    static final String SHOW_AGE = "o_age";
    static final String OPACITY = "o_opacity";
    /* the quick button (S14, S67): on or off, its place, the rail's size, and which item is in each of the 8 slots (-1 is empty) */
    static final String QUICK_ON = "q_on";
    static final String QUICK_SIDE = "q_side";
    static final String QUICK_Y = "q_y";
    /** The panel tab last used, a UI preference like the button's place: in neither Reset (quick-hub Q5 O6). */
    static final String QUICK_TAB = "q_tab";
    static final String RAIL_SIZE = "o_rail_size";
    /** The hidden tab's look: 0 Flag, 1 Ring pill, 2 Plate (H2). */
    static final String TAB_LOOK = "o_tab_look";
    /** Whether the rail's list is open (S93): false, closed, until the chevron is tapped. */
    static final String RAIL_EXPANDED = "o_rail_open";
    /** How strongly the sign's ring glows, 0 to 100 % (S97). */
    static final String GLOW_STRENGTH = "v_glow";
    /** The Preview length in seconds (S87); not in Reset, in no section. */
    static final String PREVIEW_SECONDS = "v_preview_s";
    /** Whether the Preview also plays on the real HUD (S144a): off by default; in no section, set Off by Reset all. */
    static final String HUD_PREVIEW = "v_hud_prev";
    static final String QUICK_SLOT_0 = "q_slot0";
    static final String QUICK_SLOT_1 = "q_slot1";
    static final String QUICK_SLOT_2 = "q_slot2";
    static final String QUICK_SLOT_3 = "q_slot3";
    static final String QUICK_SLOT_4 = "q_slot4";
    static final String QUICK_SLOT_5 = "q_slot5";
    static final String QUICK_SLOT_6 = "q_slot6";
    static final String QUICK_SLOT_7 = "q_slot7";
    static final String[] QUICK_SLOTS = {QUICK_SLOT_0, QUICK_SLOT_1, QUICK_SLOT_2, QUICK_SLOT_3, QUICK_SLOT_4, QUICK_SLOT_5,
        QUICK_SLOT_6, QUICK_SLOT_7};
    /* the HUD sign, kept as they were in A4 */
    static final String HUD_ON = "hud_on";
    static final String HUD_X = "hud_x";
    static final String HUD_Y = "hud_y";
    static final String HUD_SIZE = "hud_size";
    /* the HUD visible area (S103): the four insets in HUD pixels, left, top, right, bottom */
    static final String HUD_INSET_LEFT = "hud_in_l";
    static final String HUD_INSET_TOP = "hud_in_t";
    static final String HUD_INSET_RIGHT = "hud_in_r";
    static final String HUD_INSET_BOTTOM = "hud_in_b";
    static final String[] HUD_INSETS = {HUD_INSET_LEFT, HUD_INSET_TOP, HUD_INSET_RIGHT, HUD_INSET_BOTTOM};
    /** Whether the yellow HUD visible-area border draws a full box (true) or corner brackets only (false, default). */
    static final String HUD_AREA_FULL = "hud_area_full";
    /** White disc with black number inside the HUD speed limit ring (default off: black/transparent face with white number). */
    static final String HUD_SIGN_WHITE = "hud_sign_white";
    /* the sign's place for each HUD mode (S129d, S131): the drawn box's left and top in HUD pixels; no key for Dynamic or Navigation means unplaced, a copy of Standard */
    static final String HUD_PX_STANDARD_X = "hud_px_s_x";
    static final String HUD_PX_STANDARD_Y = "hud_px_s_y";
    static final String HUD_PX_DYNAMIC_X = "hud_px_d_x";
    static final String HUD_PX_DYNAMIC_Y = "hud_px_d_y";
    static final String HUD_PX_NAVIGATION_X = "hud_px_n_x";
    static final String HUD_PX_NAVIGATION_Y = "hud_px_n_y";
    /*
     * The sprint meter on the HUD (SP29, SP30, SP31): its switch (on by default), its width in HUD pixels, and its place for each HUD mode in the order of {@link HudMode}: the box's left and top.
     * The prefix is not the overlay's ({@code spr_}), so the overlay's Reset leaves the HUD alone and the drive sends these keys to their own reaction, never to the full re-apply. Reset all puts the
     * switch and the width back (they are in {@link #RESET_KEYS}) and keeps the places (K7, SP31 1).
     */
    static final String SPRINT_HUD_PREFIX = "sprh_";
    static final String SPRINT_HUD_ON = SPRINT_HUD_PREFIX + "on";
    /** The version of the Sprint safety notice the user accepted (SP45): in {@link #RESET_KEYS}, so Reset all asks again; a plain key of its own, never in a settings map the codec reads. */
    static final String SPRINT_NOTICE = "sprint_notice_v";
    static final String SPRINT_START = AppPrefs.SPRINT_START;
    static final String SPRINT_END = AppPrefs.SPRINT_END;
    static final String SPRINT_UNIT = AppPrefs.SPRINT_UNIT;
    static final String SPRINT_HUD_W = SPRINT_HUD_PREFIX + "w";
    static final String[][] SPRINT_HUD_KEYS = {{SPRINT_HUD_PREFIX + "sx", SPRINT_HUD_PREFIX + "sy"}, {SPRINT_HUD_PREFIX + "dx", SPRINT_HUD_PREFIX + "dy"}, {SPRINT_HUD_PREFIX + "nx", SPRINT_HUD_PREFIX + "ny"}};
    /** The chosen place of the sign (S154, S154c): 1 Left, 2 Beside gear, 3 Right of gear, 4 Bottom right; no key means a custom place. */
    static final String HUD_PLACE = "hud_place";
    /** Set once the 94 px default has been applied to an old default place (L11b 5): never reset, never read as a setting. */
    static final String HUD_PLACE_NEW_DEFAULT = "hud_p94";
    /** The turn-signal arrows on the HUD (hud-signals D3, D4, D6): the "Turn signals" switch, and the two global "Match height" and "Match distance from edges" switches; all three are on by default. */
    static final String HUD_SIGNALS = "hud_signals";
    /** Auto-shift HUD elements when Dynamic view or live HUD navigation turns on/off, per element and shift style (0 saved layout, 1 follow car left only). */
    static final String HUD_SHIFT_DYNAMIC = "hud_shift_dyn";
    static final String HUD_SHIFT_NAV = "hud_shift_nav";
    static final String HUD_SHIFT_STYLE = "hud_shift_style";
    static final String HUD_SHIFT_DYN_SIGN = "hud_shift_dyn_sign";
    static final String HUD_SHIFT_DYN_SIGNALS = "hud_shift_dyn_sig";
    static final String HUD_SHIFT_DYN_POWER = "hud_shift_dyn_pwr";
    static final String HUD_SHIFT_DYN_SPRINT = "hud_shift_dyn_spr";
    static final String HUD_SHIFT_NAV_SIGN = "hud_shift_nav_sign";
    static final String HUD_SHIFT_NAV_SIGNALS = "hud_shift_nav_sig";
    static final String HUD_SHIFT_NAV_POWER = "hud_shift_nav_pwr";
    static final String HUD_SHIFT_NAV_SPRINT = "hud_shift_nav_spr";
    static final String[] HUD_SHIFT_DYN_KEYS = {HUD_SHIFT_DYN_SIGN, HUD_SHIFT_DYN_SIGNALS, HUD_SHIFT_DYN_POWER, HUD_SHIFT_DYN_SPRINT};
    static final String[] HUD_SHIFT_NAV_KEYS = {HUD_SHIFT_NAV_SIGN, HUD_SHIFT_NAV_SIGNALS, HUD_SHIFT_NAV_POWER, HUD_SHIFT_NAV_SPRINT};
    /** Blind-spot edge alert on the HUD (hud-bsm): switch (off until switched on), look (both/glow/bar), bar thickness, glow strength, reach, edge length, opacity, pulse period and blink half-step. */
    static final String HUD_BSM = "hud_bsm";
    static final String HUD_BSM_STYLE = "hud_bsm_style";
    static final String HUD_BSM_THICK = "hud_bsm_thick";
    static final String HUD_BSM_STRENGTH = "hud_bsm_str";
    static final String HUD_BSM_REACH = "hud_bsm_rch";
    static final String HUD_BSM_LENGTH = "hud_bsm_len";
    static final String HUD_BSM_OPACITY = "hud_bsm_op";
    static final String HUD_BSM_PULSE_MS = "hud_bsm_pulse";
    static final String HUD_BSM_BLINK_MS = "hud_bsm_blink";
    /** Speed cameras (A6, S126): master toggle, camera types, trigger distance, over-limit margin, unknown direction, HUD/chime options, muted IDs and user-added cameras. */
    static final String CAM_ON = "cam_on";
    static final String CAM_FIXED = "cam_fixed";
    static final String CAM_RED_LIGHT = "cam_red";
    static final String CAM_MOBILE = "cam_mob";
    static final String CAM_MY = "cam_my";
    static final String CAM_TRIGGER = "cam_trig";
    static final String CAM_MARGIN = "cam_margin";
    static final String CAM_UNKNOWN = "cam_unk";
    static final String CAM_HUD = "cam_hud";
    static final String CAM_HUD_DIST = "cam_hdist";
    static final String CAM_CHIME = "cam_chime";
    static final String CAM_CHIME_ALWAYS = "cam_chime_always";
    static final String CAM_REPEAT = "cam_rep";
    static final String CAM_VOLUME = "cam_vol";
    static final String CAM_LOOK = "cam_look";
    static final String CAM_BANNER_X = "cam_bx";
    static final String CAM_BANNER_Y = "cam_by";
    static final String CAM_HUD_BANNER_X = "cam_hbx";
    static final String CAM_HUD_BANNER_Y = "cam_hby";
    static final String CAM_SPOKEN = "cam_tts";
    /** Muted camera IDs and user-added "My cameras" list (not in SectionKeys so Reset section preserves user marks/mutes). */
    static final String CAM_MUTED = "cam_muted";
    static final String CAM_USER_LIST = "cam_users";
    /** Active regional map pack ID, bundled SG+MY disable flag, and dev-mode GPS auto-switch flag (not in Reset keys). */
    static final String MAP_ACTIVE_ID = "map_active_id";
    static final String MAP_BUNDLED_OFF = "map_bundled_off";
    static final String MAP_AUTO_SWITCH = "map_auto_switch";
    static final String[] CAM_KEYS = {CAM_ON, CAM_FIXED, CAM_RED_LIGHT, CAM_MOBILE, CAM_MY, CAM_TRIGGER, CAM_MARGIN,
        CAM_UNKNOWN, CAM_HUD, CAM_HUD_DIST, CAM_CHIME, CAM_CHIME_ALWAYS, CAM_REPEAT, CAM_VOLUME, CAM_LOOK, CAM_BANNER_X, CAM_BANNER_Y,
        CAM_HUD_BANNER_X, CAM_HUD_BANNER_Y, CAM_SPOKEN};
    /** The Layout page's "Car blockage" switch (L4): on by default; on draws the car's blocked area and keeps our items out of it. */
    static final String HUD_CAR_BLOCKAGE = "hud_car_block";
    /** "Show the sign in P" (S187): on by default; off hides the live sign on the rail head and the HUD while the car is parked. */
    static final String SHOW_IN_P = "show_in_p";
    /** Whether the sign, the rail and the floating power bar stay on while one of our own screens is in front (SS14): on by default. */
    static final String SHOW_OVER_OWN = "show_over_own";
    static final String HUD_MATCH_HEIGHT = "hud_ar_mh";
    static final String HUD_MATCH_DISTANCE = "hud_ar_md";
    /*
     * The turn-signal looks (hud-edge-glow D4, D7, D9): one global look and its settings. No key means the default: look 0, Car style, today's arrow size
     * (until a width or height is stored, then both), Car green, sweep on the top edge, length 100 % (50 % for the sweep), no offset.
     */
    static final String HUD_SIG_LOOK = "hud_sg_look";
    static final String HUD_SIG_STRENGTH = "hud_sg_str";
    static final String HUD_SIG_REACH = "hud_sg_rch";
    static final String HUD_SIG_BAND = "hud_sg_band";
    static final String HUD_SIG_AW = "hud_sg_aw";
    static final String HUD_SIG_AH = "hud_sg_ah";
    static final String HUD_SIG_SHAPE = "hud_sg_shape";
    static final String HUD_SIG_COLOUR = "hud_sg_col";
    static final String HUD_SIG_SWEEP_EDGE = "hud_sg_sedge";
    static final String HUD_SIG_LEN = "hud_sg_len";
    /** An edge band's position along its edge, per side, in thousandths of the edge from its centre, and which side was moved last: places, so no Reset section clears them. */
    static final String HUD_SIG_POS_LEFT = "hud_sg_pl";
    static final String HUD_SIG_POS_RIGHT = "hud_sg_pr";
    static final String HUD_SIG_POS_LAST = "hud_sg_plast";
    /** What the Turn signals page's Reset section puts back: the switch and every look setting, and no place. */
    static final String[] SIGNAL_KEYS = {HUD_SIGNALS, HUD_SIG_LOOK, HUD_SIG_STRENGTH, HUD_SIG_REACH, HUD_SIG_BAND, HUD_SIG_AW, HUD_SIG_AH, HUD_SIG_SHAPE,
        HUD_SIG_COLOUR, HUD_SIG_SWEEP_EDGE, HUD_SIG_LEN};
    /** The band positions the page's "Reset position" and the Layout page's Undo carry. */
    static final String[] SIGNAL_POS_KEYS = {HUD_SIG_POS_LEFT, HUD_SIG_POS_RIGHT, HUD_SIG_POS_LAST};
    /**
     * The arrows' places for each HUD mode, in the order of {@link HudMode}: the left arrow's inset from the area's left edge and its top, the right arrow's inset from the
     * area's right edge and its top, in HUD pixels, then which arrow was dragged last (0 left, 1 right). No key means the default place.
     */
    static final String[][] HUD_ARROW_KEYS = {
        {"hud_ar_s_li", "hud_ar_s_lt", "hud_ar_s_ri", "hud_ar_s_rt", "hud_ar_s_last"},
        {"hud_ar_d_li", "hud_ar_d_lt", "hud_ar_d_ri", "hud_ar_d_rt", "hud_ar_d_last"},
        {"hud_ar_n_li", "hud_ar_n_lt", "hud_ar_n_ri", "hud_ar_n_rt", "hud_ar_n_last"}};
    /** What the HUD page's place and size controls may change, for their Undo snapshot: the old percentage keys, the size, the six pixel places, the chosen place and the arrows' keys of every mode. */
    static final String[] HUD_PLACE_KEYS = withArrows(new String[] {HUD_X, HUD_Y, HUD_SIZE, HUD_PX_STANDARD_X, HUD_PX_STANDARD_Y, HUD_PX_DYNAMIC_X, HUD_PX_DYNAMIC_Y,
        HUD_PX_NAVIGATION_X, HUD_PX_NAVIGATION_Y, HUD_PLACE});
    /**
     * The power bar (power-bar D3, D4): the two places' switches (both on by default), the look every place shares (orientation, corner, style, the two colours, the
     * track's opacity, "Full bar at", the smoothing, the brake-strength switch and "Full regen at"), and each place's own size.
     */
    static final String POWER_FLOAT = "pw_float";
    static final String POWER_HUD = "pw_hud";
    /** The centre-screen bar's own direction (power-bar D9). */
    static final String POWER_ORIENT = "pw_sori";
    /** The one direction both places shared before D9: only read, as the start value of each place that has no direction of its own; Reset removes it (D9a). */
    static final String POWER_ORIENT_SHARED = "pw_orient";
    /** The HUD bar's own direction (power-bar D9). */
    static final String POWER_HUD_ORIENT = "pw_hori";
    /** How a segmented bar fills (power-bar D10): whole cells or smoothly. */
    static final String POWER_FILL = "pw_fill";
    static final String POWER_CORNER = "pw_corner";
    static final String POWER_STYLE = "pw_style";
    static final String POWER_ACCEL_COLOUR = "pw_acc";
    static final String POWER_REGEN_COLOUR = "pw_reg";
    static final String POWER_TRACK = "pw_track";
    static final String POWER_FULL = "pw_full";
    static final String POWER_SMOOTH = "pw_smooth";
    static final String POWER_BRAKE = "pw_brake";
    static final String POWER_BRAKE_FULL = "pw_brakefull";
    static final String POWER_REGEN_LEN = "pw_regenlen";
    /** The regeneration estimate (power-bar D27a): which one (0 Off, A, B, C, D), Full at, Lift point, Smoothing, Car mass and Regen max. Look keys: both Resets put them back. */
    static final String POWER_REGEN_EST = "pw_rest";
    static final String POWER_REGEN_AFULL = "pw_rafull";
    static final String POWER_REGEN_LIFT = "pw_rlift";
    static final String POWER_REGEN_TAU = "pw_rtau";
    static final String POWER_REGEN_MASS = "pw_rmass";
    static final String POWER_REGEN_KW = "pw_rkw";
    static final String POWER_LEN = "pw_len";
    static final String POWER_THICK = "pw_thick";
    static final String POWER_HUD_LEN = "pw_hlen";
    static final String POWER_HUD_THICK = "pw_hthick";
    /** The analog meter (M8d): the HUD's Look (0 Bar, then the styles), whether the centre screen follows it, the size on each place, and the labels, marks and peak-hold switches. */
    static final String POWER_HUD_LOOK = "pw_hlook";
    static final String POWER_SCREEN_ANALOG = "pw_sanalog";
    static final String POWER_METER_SIZE = "pw_msize";
    static final String POWER_METER_HUD_SIZE = "pw_mhsize";
    static final String POWER_METER_LABELS = "pw_mlabels";
    static final String POWER_METER_MARKS = "pw_mmarks";
    static final String POWER_METER_PEAK = "pw_mpeak";
    /** Glow while rising (on or off, strength) and the End colour of each side (0 off), for the meters (M9); the split circle's cut (0 top and bottom, 1 left and right). Look keys: Reset puts them back. */
    static final String POWER_RISE_GLOW = "pw_rglow";
    /** Show: 0 both sides, 1 acceleration only, 2 regeneration only (M1, M9a). A look key: Reset puts it back. */
    static final String POWER_SHOW = "pw_show";
    static final String POWER_RISE_STR = "pw_rstr";
    static final String POWER_END_ACCEL = "pw_eacc";
    static final String POWER_END_REGEN = "pw_ereg";
    /** Colour by level (power-bar D12): 0 fixed, 1 changes with level; the colour at full, an index of POWER_COLOURS. They replace the two End colour keys above, which are kept only to be read once (a store with an End colour on becomes Changes with level) and cleared by Reset. Look keys. */
    static final String POWER_COLOUR_MODE = "pw_cmode";
    static final String POWER_FULL_COLOUR = "pw_cfull";
    /** The regeneration's own colour at full (an index of POWER_COLOURS; an old regeneration End colour migrates to it). A look key. */
    static final String POWER_FULL_REGEN = "pw_cfullr";
    /** Stand out on the map (power-bar D13): a plate and an outline behind the centre-screen bar or meter, on or off. A look key. */
    static final String POWER_STAND = "pw_stand";
    /** Stand out's Adjust (power-bar D26c): the switch, the glow strength in percent and the outline choice (0 off, 1 where needed, 2 always). Look keys; the two values count only while Adjust is on. */
    static final String POWER_STAND_ADJUST = "pw_standadj";
    static final String POWER_STAND_GLOW = "pw_standglow";
    static final String POWER_STAND_OUTLINE = "pw_standline";
    static final String POWER_METER_CUT = "pw_mcut";
    /** Visibility of the faint parts on the HUD and on the centre screen (power-bar D14a), each place its own. Look keys: Reset puts them back. */
    static final String POWER_VIS_HUD = "pw_vishud";
    static final String POWER_VIS_SCREEN = "pw_visscr";
    /** The centre screen's own Look (power-bar D30): a Look id, the bar or a meter; with no key it is read from the older Analog switch below. A look key. */
    static final String POWER_SCREEN_LOOK = "pw_slook";
    /** Opacity of the whole item in each place (power-bar D28a), in percent: the power bar or meter, the speed limit sign, and the turn signals (HUD only). Look keys: Reset puts them back. */
    static final String POWER_OP_SCREEN = "pw_opscr";
    static final String POWER_OP_HUD = "pw_ophud";
    static final String SIGN_OP_SCREEN = "sg_opscr";
    static final String SIGN_OP_HUD = "sg_ophud";
    static final String SIGNAL_OP_HUD = "hud_sg_ophud";
    /**
     * The sign's rest, each place its own (sign-fade SF1, sign-no-limit NL1): "Hide when no limit is known", "Fade when not over the limit" with its fade-to share and its
     * wait, "Fade when the limit stays the same" with its share and wait. All off by default. Reset puts them back: the screen's seven with Sign, the HUD's seven with HUD.
     */
    static final String SIGN_NOLIMIT_SCREEN = "sg_nl_scr";
    static final String SIGN_NOLIMIT_HUD = "sg_nl_hud";
    static final String SIGN_FADE_NOT_SCREEN = "sg_fn_scr";
    static final String SIGN_FADE_NOT_HUD = "sg_fn_hud";
    static final String SIGN_FADE_NOT_PCT_SCREEN = "sg_fnop_scr";
    static final String SIGN_FADE_NOT_PCT_HUD = "sg_fnop_hud";
    static final String SIGN_FADE_NOT_S_SCREEN = "sg_fnt_scr";
    static final String SIGN_FADE_NOT_S_HUD = "sg_fnt_hud";
    static final String SIGN_FADE_SAME_SCREEN = "sg_fs_scr";
    static final String SIGN_FADE_SAME_HUD = "sg_fs_hud";
    static final String SIGN_FADE_SAME_PCT_SCREEN = "sg_fsop_scr";
    static final String SIGN_FADE_SAME_PCT_HUD = "sg_fsop_hud";
    static final String SIGN_FADE_SAME_S_SCREEN = "sg_fst_scr";
    static final String SIGN_FADE_SAME_S_HUD = "sg_fst_hud";
    /** How the sign's number rolls when the limit changes (sign-roll SR4): 0 one step, 1 through the numbers. One setting for the rail, the tab and the HUD; Reset puts it back with Sign. */
    static final String SIGN_ROLL = "sg_roll";
    /** The seven keys of one place, in the order of the rows. */
    static final String[] SIGN_REST_SCREEN = {SIGN_NOLIMIT_SCREEN, SIGN_FADE_NOT_SCREEN, SIGN_FADE_NOT_PCT_SCREEN, SIGN_FADE_NOT_S_SCREEN,
        SIGN_FADE_SAME_SCREEN, SIGN_FADE_SAME_PCT_SCREEN, SIGN_FADE_SAME_S_SCREEN};
    static final String[] SIGN_REST_HUD = {SIGN_NOLIMIT_HUD, SIGN_FADE_NOT_HUD, SIGN_FADE_NOT_PCT_HUD, SIGN_FADE_NOT_S_HUD,
        SIGN_FADE_SAME_HUD, SIGN_FADE_SAME_PCT_HUD, SIGN_FADE_SAME_S_HUD};
    /**
     * The HUD's power edge looks (hud-edge-glow B2): which edge (0 bottom, 1 top), the band's thickness, its length, its strength and reach (the glow looks),
     * and the segments per side every segmented look draws. Look keys: Reset puts them back.
     */
    static final String POWER_EDGE = "pw_eedge";
    static final String POWER_EDGE_THICK = "pw_ethick";
    static final String POWER_EDGE_LEN = "pw_elen";
    static final String POWER_EDGE_STR = "pw_estr";
    static final String POWER_EDGE_REACH = "pw_ereach";
    static final String POWER_SEGMENTS = "pw_segs";
    /** The band's position along its edge, -50 to +50 percent of the edge from its centre (D7). A place, like the bar's: no section or global Reset touches it; the Power bar page's "Reset position" row and Layout's Reset place put it back. */
    static final String POWER_EDGE_POS = "pw_epos";
    /** The floating meter or thick bar is minimized to the thin bar in place (power-float-controls C4). A look key: Reset brings the full look back. */
    static final String POWER_MINI = "pw_mini";
    /** The thin bar's left and top in hundredths of a percent of the free area's room; no key means the default. Places: never reset. */
    static final String POWER_MINI_X = "pw_minix";
    static final String POWER_MINI_Y = "pw_miniy";
    /** Read only: the edge an older build docked the mini bar to (0 left, 1 right); with no left of its own it is shown there as the thin bar (C4). Never written, never reset. */
    static final String POWER_MINI_EDGE = "pw_miniedge";
    /** The centre-screen bar's place (the Bar kind), left and top in hundredths of a percent of the free area's room; no key means the default. Never reset (a place, like the rail's) (D29). */
    static final String POWER_X = "pw_bx";
    static final String POWER_Y = "pw_by";
    /** The centre-screen meter's own place, the same unit (D29). */
    static final String POWER_METER_X = "pw_mx";
    static final String POWER_METER_Y = "pw_my";
    /** The centre-screen place of the Vertical kind (vertical bars and tapes), the same unit (D31). */
    static final String POWER_VERT_X = "pw_vx";
    static final String POWER_VERT_Y = "pw_vy";
    /** Read only, by the one migration: the place an older build stored for the bar and the meter together. Never written. */
    static final String POWER_OLD_X = "pw_x";
    static final String POWER_OLD_Y = "pw_y";
    /** The HUD bar's place for each HUD mode (the Bar kind: solid and segmented), in the order of {@link HudMode}: left and top in HUD pixels; no key means the default. Never reset by the global Reset (D29). */
    static final String[][] POWER_HUD_KEYS = {{"pw_hud_s_bx", "pw_hud_s_by"}, {"pw_hud_d_bx", "pw_hud_d_by"}, {"pw_hud_n_bx", "pw_hud_n_by"}};
    /** The HUD meter's place for each HUD mode (the Meter kind: every analog meter), same shape (D29). */
    static final String[][] POWER_HUD_METER_KEYS = {{"pw_hud_s_mx", "pw_hud_s_my"}, {"pw_hud_d_mx", "pw_hud_d_my"}, {"pw_hud_n_mx", "pw_hud_n_my"}};
    /** The HUD place of the Vertical kind (vertical bars and tapes), same shape: the last place set for any look of that kind (D31). */
    static final String[][] POWER_HUD_VERT_KEYS = {{"pw_hud_s_vx", "pw_hud_s_vy"}, {"pw_hud_d_vx", "pw_hud_d_vy"}, {"pw_hud_n_vx", "pw_hud_n_vy"}};
    /** One look's own HUD place in a mode (D31): the look's slot (its Look id, or {@link Theme#POWER_SLOT_VERTICAL_BAR} for the vertical bar), left and top in HUD pixels. */
    static String[] powerHudLookKeys(int slot, HudMode mode) {
        String m = mode == HudMode.STANDARD ? "s" : mode == HudMode.DYNAMIC ? "d" : "n";
        return new String[] {"pw_hud_" + m + "_l" + slot + "x", "pw_hud_" + m + "_l" + slot + "y"};
    }
    /** One look's own centre-screen place (D31), the same unit as {@link #POWER_X}. */
    static String[] powerScreenLookKeys(int slot) {
        return new String[] {"pw_sl" + slot + "x", "pw_sl" + slot + "y"};
    }
    /** Read only, by the one migration: the places an older build stored for both kinds together. Never written. */
    static final String[][] POWER_HUD_OLD_KEYS = {{"pw_hud_s_x", "pw_hud_s_y"}, {"pw_hud_d_x", "pw_hud_d_y"}, {"pw_hud_n_x", "pw_hud_n_y"}};
    /** What the page's Reset puts back and the global Reset too: the switches, the look and the sizes, but no place. */
    static final String[] POWER_KEYS = {POWER_FLOAT, POWER_HUD, POWER_ORIENT, POWER_ORIENT_SHARED, POWER_HUD_ORIENT, POWER_CORNER, POWER_STYLE, POWER_FILL, POWER_ACCEL_COLOUR, POWER_REGEN_COLOUR,
        POWER_TRACK, POWER_FULL, POWER_SMOOTH, POWER_BRAKE, POWER_BRAKE_FULL, POWER_REGEN_LEN, POWER_REGEN_EST, POWER_REGEN_AFULL, POWER_REGEN_LIFT, POWER_REGEN_TAU, POWER_REGEN_MASS, POWER_REGEN_KW, POWER_LEN, POWER_THICK, POWER_HUD_LEN, POWER_HUD_THICK,
        POWER_HUD_LOOK, POWER_SCREEN_ANALOG, POWER_METER_SIZE, POWER_METER_HUD_SIZE, POWER_METER_LABELS, POWER_METER_MARKS, POWER_METER_PEAK, POWER_MINI,
        POWER_EDGE, POWER_EDGE_THICK, POWER_EDGE_LEN, POWER_EDGE_STR, POWER_EDGE_REACH, POWER_SEGMENTS,
        POWER_RISE_GLOW, POWER_RISE_STR, POWER_END_ACCEL, POWER_END_REGEN, POWER_COLOUR_MODE, POWER_FULL_COLOUR, POWER_FULL_REGEN, POWER_STAND, POWER_STAND_ADJUST, POWER_STAND_GLOW, POWER_STAND_OUTLINE, POWER_METER_CUT, POWER_SHOW, POWER_VIS_HUD, POWER_VIS_SCREEN, POWER_SCREEN_LOOK, POWER_OP_SCREEN, POWER_OP_HUD};
    /* the warning looks (B-4): the screen look and the HUD look as text, whether the HUD follows the screen, the saved looks */
    static final String LOOK_SCREEN = "v_screen";
    static final String LOOK_HUD = "v_hud";
    static final String LOOK_SAME = "v_same";
    static final String LOOK_OWN = "v_own";
    /** The page Settings has open, by its name, so it opens there again (S124b 1). Not a setting: Reset never touches it. */
    static final String SETTINGS_PAGE = "s_page";

    /** The keys stored as long; every other number is stored as int. */
    private static final Set<String> LONG_KEYS = new HashSet<>(Arrays.asList(MIN_TIME, CAR_STALE, LIMIT_STALE, CHIME_LENGTH,
            CHIME_GAP, FADE, GEAR_SETTLE, GEAR_GAP_ALL, GEAR_GAP_P, GEAR_GAP_R, GEAR_GAP_N, GEAR_GAP_D));

    /** What the Gear tones page's Reset section and Reset all put back: every gear-tone key. */
    static final String[] GEAR_KEYS = {GEAR_ON, GEAR_EACH, GEAR_TONE_ALL, GEAR_REPEAT_ALL, GEAR_GAP_ALL, GEAR_VOLUME, GEAR_SETTLE,
        GEAR_PLAY_P, GEAR_PLAY_R, GEAR_PLAY_N, GEAR_PLAY_D, GEAR_TONE_P, GEAR_TONE_R, GEAR_TONE_N, GEAR_TONE_D,
        GEAR_REPEAT_P, GEAR_REPEAT_R, GEAR_REPEAT_N, GEAR_REPEAT_D, GEAR_GAP_P, GEAR_GAP_R, GEAR_GAP_N, GEAR_GAP_D};

    /** What Reset puts back to the default: every setting, and the rail's list closed, but not the rail's place or hidden state, nor the HUD's or the button's place, nor the saved looks. */
    static final String[] RESET_KEYS = {SPRINT_NOTICE, SPRINT_HUD_ON, SPRINT_HUD_W, AppPrefs.SPRINT_START, AppPrefs.SPRINT_END, AppPrefs.SPRINT_UNIT, MASTER, SL_SCREEN, WARN_VISUAL, HUD_DOUBLE_BLINK, HUD_DBL_SPEED, MARGIN_PERCENT, MARGIN, CLEAR_BY, MIN_TIME, CAR_STALE, GPS_FALLBACK, LIMIT_STALE,
        WARN_DEFAULT, SIGN_BADGE, CHIME_ON, CHIME_REPEAT, CHIME_LENGTH, CHIME_GAP, CHIME_SOUND, CHIME_CHANNEL, VOLUME, RISING, RISING_START, RISING_MAX, RISING_AT, SNOOZE_LEN, FADE,
        OSM, CAR, HUD_SOURCE, THEME, SHOW_AGE, SHOW_IN_P, SHOW_OVER_OWN, OPACITY, SNAP, TAB_LOOK, HUD_ON, HUD_SIGNALS, HUD_SHIFT_DYNAMIC, HUD_SHIFT_NAV, HUD_SHIFT_STYLE, HUD_SHIFT_DYN_SIGN, HUD_SHIFT_DYN_SIGNALS, HUD_SHIFT_DYN_POWER, HUD_SHIFT_DYN_SPRINT, HUD_SHIFT_NAV_SIGN, HUD_SHIFT_NAV_SIGNALS, HUD_SHIFT_NAV_POWER, HUD_SHIFT_NAV_SPRINT, HUD_BSM, HUD_BSM_STYLE, HUD_BSM_THICK, HUD_BSM_STRENGTH, HUD_BSM_REACH, HUD_BSM_LENGTH, HUD_BSM_OPACITY, HUD_BSM_PULSE_MS, HUD_BSM_BLINK_MS, HUD_CAR_BLOCKAGE, HUD_MATCH_HEIGHT, HUD_MATCH_DISTANCE, HUD_SIG_LOOK, HUD_SIG_STRENGTH, HUD_SIG_REACH, HUD_SIG_BAND, HUD_SIG_AW, HUD_SIG_AH, HUD_SIG_SHAPE, HUD_SIG_COLOUR, HUD_SIG_SWEEP_EDGE, HUD_SIG_LEN, HUD_INSET_LEFT, HUD_INSET_TOP, HUD_INSET_RIGHT, HUD_INSET_BOTTOM, HUD_AREA_FULL, HUD_SIGN_WHITE, LOOK_SCREEN, LOOK_HUD, LOOK_SAME,
        HUD_PREVIEW, GLOW_STRENGTH, QUICK_ON, RAIL_SIZE, RAIL_EXPANDED, QUICK_SLOT_0, QUICK_SLOT_1, QUICK_SLOT_2,
        QUICK_SLOT_3, QUICK_SLOT_4, QUICK_SLOT_5, QUICK_SLOT_6, QUICK_SLOT_7,
        POWER_FLOAT, POWER_HUD, POWER_ORIENT, POWER_ORIENT_SHARED, POWER_HUD_ORIENT, POWER_CORNER, POWER_STYLE, POWER_FILL, POWER_ACCEL_COLOUR, POWER_REGEN_COLOUR, POWER_TRACK, POWER_FULL, POWER_SMOOTH,
        POWER_BRAKE, POWER_BRAKE_FULL, POWER_REGEN_LEN, POWER_REGEN_EST, POWER_REGEN_AFULL, POWER_REGEN_LIFT, POWER_REGEN_TAU, POWER_REGEN_MASS, POWER_REGEN_KW, POWER_LEN, POWER_THICK, POWER_HUD_LEN, POWER_HUD_THICK,
        POWER_HUD_LOOK, POWER_SCREEN_ANALOG, POWER_METER_SIZE, POWER_METER_HUD_SIZE, POWER_METER_LABELS, POWER_METER_MARKS, POWER_METER_PEAK, POWER_MINI,
        POWER_EDGE, POWER_EDGE_THICK, POWER_EDGE_LEN, POWER_EDGE_STR, POWER_EDGE_REACH, POWER_SEGMENTS,
        POWER_RISE_GLOW, POWER_RISE_STR, POWER_END_ACCEL, POWER_END_REGEN, POWER_COLOUR_MODE, POWER_FULL_COLOUR, POWER_FULL_REGEN, POWER_STAND, POWER_STAND_ADJUST, POWER_STAND_GLOW, POWER_STAND_OUTLINE, POWER_METER_CUT, POWER_SHOW, POWER_VIS_HUD, POWER_VIS_SCREEN, POWER_SCREEN_LOOK, POWER_OP_SCREEN, POWER_OP_HUD, SIGN_OP_SCREEN, SIGN_OP_HUD, SIGNAL_OP_HUD,
        SIGN_ROLL,
        SIGN_NOLIMIT_SCREEN, SIGN_FADE_NOT_SCREEN, SIGN_FADE_NOT_PCT_SCREEN, SIGN_FADE_NOT_S_SCREEN, SIGN_FADE_SAME_SCREEN, SIGN_FADE_SAME_PCT_SCREEN, SIGN_FADE_SAME_S_SCREEN,
        SIGN_NOLIMIT_HUD, SIGN_FADE_NOT_HUD, SIGN_FADE_NOT_PCT_HUD, SIGN_FADE_NOT_S_HUD, SIGN_FADE_SAME_HUD, SIGN_FADE_SAME_PCT_HUD, SIGN_FADE_SAME_S_HUD,
        DRIVE_NOTIF_QUIET,
        GEAR_ON, GEAR_EACH, GEAR_TONE_ALL, GEAR_REPEAT_ALL, GEAR_GAP_ALL, GEAR_VOLUME, GEAR_SETTLE,
        GEAR_PLAY_P, GEAR_PLAY_R, GEAR_PLAY_N, GEAR_PLAY_D, GEAR_TONE_P, GEAR_TONE_R, GEAR_TONE_N, GEAR_TONE_D,
        GEAR_REPEAT_P, GEAR_REPEAT_R, GEAR_REPEAT_N, GEAR_REPEAT_D, GEAR_GAP_P, GEAR_GAP_R, GEAR_GAP_N, GEAR_GAP_D,
        CAM_ON, CAM_FIXED, CAM_RED_LIGHT, CAM_MOBILE, CAM_MY, CAM_TRIGGER, CAM_MARGIN, CAM_UNKNOWN, CAM_HUD, CAM_HUD_DIST, CAM_CHIME, CAM_CHIME_ALWAYS, CAM_REPEAT, CAM_VOLUME,
        CAM_LOOK, CAM_BANNER_X, CAM_BANNER_Y, CAM_HUD_BANNER_X, CAM_HUD_BANNER_Y, CAM_SPOKEN};

    private SettingsCodec() {
    }

    private static String[] withArrows(String[] keys) {
        List<String> all = new ArrayList<>(Arrays.asList(keys));
        for (String[] row : HUD_ARROW_KEYS) {
            all.addAll(Arrays.asList(row));
        }
        return all.toArray(new String[0]);
    }

    static boolean isLong(String key) {
        return LONG_KEYS.contains(key);
    }

    static boolean bool(Map<String, ?> m, String key, boolean fallback) {
        Object v = m.get(key);
        return v instanceof Boolean ? (Boolean) v : fallback;
    }

    /** An int from an Integer or a Long (cut to the int range); anything else is the fallback. */
    static int integer(Map<String, ?> m, String key, int fallback) {
        Object v = m.get(key);
        if (v instanceof Integer) {
            return (Integer) v;
        }
        if (v instanceof Long) {
            return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, (Long) v));
        }
        return fallback;
    }

    /** An item's Opacity in percent (power-bar D28a): into 30 to 100 and onto the step; a missing or damaged value is 100. */
    static int itemOpacity(Map<String, ?> m, String key) {
        Object v = m.get(key);
        if (!(v instanceof Integer) && !(v instanceof Long)) {
            return Theme.ITEM_OPACITY_DEFAULT;
        }
        int c = Math.max(Theme.ITEM_OPACITY_MIN, Math.min(Theme.ITEM_OPACITY_MAX, integer(m, key, Theme.ITEM_OPACITY_DEFAULT)));
        return Math.min(Theme.ITEM_OPACITY_MAX, (c - Theme.ITEM_OPACITY_MIN + Theme.ITEM_OPACITY_STEP / 2) / Theme.ITEM_OPACITY_STEP * Theme.ITEM_OPACITY_STEP + Theme.ITEM_OPACITY_MIN);
    }

    /** A stepped number (a share or a wait): into its range and onto its step; a missing or damaged value is the default. */
    static int stepped(Map<String, ?> m, String key, int min, int max, int step, int fallback) {
        Object v = m.get(key);
        if (!(v instanceof Integer) && !(v instanceof Long)) {
            return fallback;
        }
        int c = Math.max(min, Math.min(max, integer(m, key, fallback)));
        return Math.min(max, (c - min + step / 2) / step * step + min);
    }

    /** One place's sign rest from the stored values (sign-fade SF1, NL1): every option off when no key is stored, every number inside its range and onto its step. */
    static SignRest.Config signRest(Map<String, ?> m, boolean hud) {
        String[] k = hud ? SIGN_REST_HUD : SIGN_REST_SCREEN;
        return new SignRest.Config(bool(m, k[0], false), bool(m, k[1], false),
                stepped(m, k[2], Theme.SIGN_FADE_TO_MIN, Theme.SIGN_FADE_TO_MAX, Theme.SIGN_FADE_TO_STEP, Theme.SIGN_NOT_OVER_FADE_DEFAULT),
                stepped(m, k[3], Theme.SIGN_NOT_OVER_S_MIN, Theme.SIGN_NOT_OVER_S_MAX, Theme.SIGN_NOT_OVER_S_STEP, Theme.SIGN_NOT_OVER_S_DEFAULT),
                bool(m, k[4], false),
                stepped(m, k[5], Theme.SIGN_FADE_TO_MIN, Theme.SIGN_FADE_TO_MAX, Theme.SIGN_FADE_TO_STEP, Theme.SIGN_SAME_FADE_DEFAULT),
                stepped(m, k[6], Theme.SIGN_SAME_S_MIN, Theme.SIGN_SAME_S_MAX, Theme.SIGN_SAME_S_STEP, Theme.SIGN_SAME_S_DEFAULT));
    }

    /** The number's roll style from the stored values: 0 (one step) or 1 (through the numbers); a missing, damaged or any other value is the default. */
    static int signRoll(Map<String, ?> m) {
        Object v = m.get(SIGN_ROLL);
        if (v instanceof Integer || v instanceof Long) {
            long n = integer(m, SIGN_ROLL, -1);
            if (n == SignRoll.ONE_STEP || n == SignRoll.THROUGH) {
                return (int) n;
            }
        }
        return Theme.SIGN_ROLL_DEFAULT;
    }

    /** A stored text; anything else is the fallback. */
    static String string(Map<String, ?> m, String key, String fallback) {
        Object v = m.get(key);
        return v instanceof String ? (String) v : fallback;
    }

    static long longValue(Map<String, ?> m, String key, long fallback) {
        Object v = m.get(key);
        if (v instanceof Long) {
            return (Long) v;
        }
        if (v instanceof Integer) {
            return (Integer) v;
        }
        return fallback;
    }

    /** The engine settings from stored values. A fade time outside its range is ignored (S65 G4). */
    static Settings settings(Map<String, ?> m) {
        Settings d = Settings.defaults();
        Settings.Builder b = d.toBuilder();
        b.masterOn(bool(m, MASTER, d.masterOn));
        int margin = integer(m, MARGIN, d.margin);
        if (bool(m, MARGIN_PERCENT, d.marginPercent)) {
            b.marginPercent(margin);
        } else {
            b.marginKmh(margin);
        }
        b.clearBy(integer(m, CLEAR_BY, d.clearBy));
        b.minTimeMs(longValue(m, MIN_TIME, d.minTimeMs));
        b.carStaleMs(longValue(m, CAR_STALE, d.carStaleMs));
        b.gpsFallback(bool(m, GPS_FALLBACK, d.gpsFallback));
        b.limitStaleMs(longValue(m, LIMIT_STALE, d.limitStaleMs));
        b.warnOnDefault(bool(m, WARN_DEFAULT, d.warnOnDefault));
        b.signBadge(bool(m, SIGN_BADGE, d.signBadge));
        b.chimeOn(bool(m, CHIME_ON, d.chimeOn));
        b.chimeRepeat(bool(m, CHIME_REPEAT, d.chimeRepeat));
        b.chimeLengthMs(longValue(m, CHIME_LENGTH, d.chimeLengthMs));
        b.chimeGapMs(longValue(m, CHIME_GAP, d.chimeGapMs));
        b.chimeSound(integer(m, CHIME_SOUND, d.chimeSound));
        b.chimeChannel(integer(m, CHIME_CHANNEL, d.chimeChannel));
        b.volume(integer(m, VOLUME, d.volume));
        b.rising(bool(m, RISING, d.rising), integer(m, RISING_START, d.risingStart), integer(m, RISING_MAX, d.risingMax),
                integer(m, RISING_AT, d.risingAt));
        b.snoozeMin(integer(m, SNOOZE_LEN, d.snoozeMin));
        long fade = longValue(m, FADE, Theme.FADE_MS);
        b.fadeMs(fade < Theme.FADE_MS_MIN || fade > Theme.FADE_MS_MAX ? Theme.FADE_MS : fade);
        return b.build();
    }

    static Options options(Map<String, ?> m) {
        Options d = Options.defaults();
        return new Options(integer(m, OSM, d.osm), integer(m, CAR, d.car), integer(m, HUD_SOURCE, d.hudSource),
                integer(m, THEME, d.theme), integer(m, SIDE, d.side), integer(m, Y, d.yPct), integer(m, X, Options.X_FROM_SIDE),
                integer(m, XF, Options.NO_FINE), integer(m, YF, Options.NO_FINE), integer(m, STYLE, d.style), integer(m, SNAP, d.snap), bool(m, HIDDEN, d.hidden), bool(m, SHOW_AGE, d.showAge),
                integer(m, OPACITY, d.opacity));
    }

    /** The side of the quick button: left or right; anything else is the right, the driver's side. */
    static int quickSide(Map<String, ?> m) {
        int v = integer(m, QUICK_SIDE, Options.RIGHT);
        return v == Options.LEFT ? Options.LEFT : Options.RIGHT;
    }

    /** The quick button's height as a share of the room above and below it. */
    static int quickY(Map<String, ?> m) {
        return Math.max(0, Math.min(Options.Y_MAX, integer(m, QUICK_Y, Theme.QUICK_Y_DEFAULT)));
    }

    /** The quick panel's remembered tab: a stored value that is no tab is the first, Sign. */
    static int quickTab(Map<String, ?> m) {
        return QuickTabs.clamp(integer(m, QUICK_TAB, QuickTabs.SIGN));
    }

    /** The rail's size step, an index into {@link Theme#RAIL_SCALES}. */
    static int railSize(Map<String, ?> m) {
        int v = integer(m, RAIL_SIZE, Theme.RAIL_SIZE_DEFAULT);
        return v < 0 || v >= Theme.RAIL_SCALES.length ? Theme.RAIL_SIZE_DEFAULT : v;
    }

    /** The hidden tab's look; the Flag when nothing, or anything but one of the three, is stored (H2). */
    static int tabLook(Map<String, ?> m) {
        int v = integer(m, TAB_LOOK, Theme.TAB_LOOK_DEFAULT);
        return v < Theme.TAB_FLAG || v > Theme.TAB_PLATE ? Theme.TAB_LOOK_DEFAULT : v;
    }

    /** Whether the rail's list is open; closed when nothing, or anything but a yes or no, is stored. */
    static boolean railExpanded(Map<String, ?> m) {
        return bool(m, RAIL_EXPANDED, false);
    }

    /** The glow strength, 0 to 100 %, on its 5 % steps; a value off the steps or outside the range is the default (S97). */
    static int glowStrength(Map<String, ?> m) {
        int v = integer(m, GLOW_STRENGTH, Theme.GLOW_STRENGTH_DEFAULT);
        return v < Theme.GLOW_STRENGTH_MIN || v > Theme.PERCENT || v % Theme.GLOW_STRENGTH_STEP != 0 ? Theme.GLOW_STRENGTH_DEFAULT : v;
    }

    /** The Preview length in seconds, held to the Theme range (S87). */
    static int previewSeconds(Map<String, ?> m) {
        int v = integer(m, PREVIEW_SECONDS, Theme.PREVIEW_LEN_DEFAULT_S);
        return Math.max(Theme.PREVIEW_LEN_MIN_S, Math.min(Theme.PREVIEW_LEN_MAX_S, v));
    }

    /** Whether the Preview also plays on the HUD; Off unless stored On. */
    static boolean hudPreview(Map<String, ?> m) {
        return bool(m, HUD_PREVIEW, false);
    }

    /** Whether the yellow HUD visible-area border shows a full box; Off (corners only) by default. */
    static boolean hudAreaFull(Map<String, ?> m) {
        return bool(m, HUD_AREA_FULL, false);
    }

    /** The slot values as stored; -1 for an empty or unreadable slot. */
    static int[] quickSlots(Map<String, ?> m) {
        int[] slots = new int[QUICK_SLOTS.length];
        boolean any = false;
        for (int i = 0; i < slots.length; i++) {
            slots[i] = integer(m, QUICK_SLOTS[i], -1);
            any |= m.containsKey(QUICK_SLOTS[i]);
        }
        if (!any) {
            QuickItems.Item[] d = QuickItems.defaults();
            for (int i = 0; i < slots.length; i++) {
                slots[i] = i < d.length ? d[i].ordinal() : -1;
            }
        }
        return slots;
    }

    /**
     * The items in the panel, in order. Nothing stored gives the default eight; otherwise a slot that is empty, repeats an
     * earlier item or holds no item is left out, so a bad stored value never crashes and never doubles an item.
     */
    static QuickItems.Item[] quickItems(Map<String, ?> m) {
        return QuickItems.fromSlots(quickSlots(m));
    }

    /** Every engine field as it is stored, with the type the editor uses. */
    static Map<String, Object> encode(Settings s) {
        Map<String, Object> m = new HashMap<>();
        m.put(MASTER, s.masterOn);
        m.put(MARGIN_PERCENT, s.marginPercent);
        m.put(MARGIN, s.margin);
        m.put(CLEAR_BY, s.clearBy);
        m.put(MIN_TIME, s.minTimeMs);
        m.put(CAR_STALE, s.carStaleMs);
        m.put(GPS_FALLBACK, s.gpsFallback);
        m.put(LIMIT_STALE, s.limitStaleMs);
        m.put(WARN_DEFAULT, s.warnOnDefault);
        m.put(SIGN_BADGE, s.signBadge);
        m.put(CHIME_ON, s.chimeOn);
        m.put(CHIME_REPEAT, s.chimeRepeat);
        m.put(CHIME_LENGTH, s.chimeLengthMs);
        m.put(CHIME_GAP, s.chimeGapMs);
        m.put(CHIME_SOUND, s.chimeSound);
        m.put(CHIME_CHANNEL, s.chimeChannel);
        m.put(VOLUME, s.volume);
        m.put(RISING, s.rising);
        m.put(RISING_START, s.risingStart);
        m.put(RISING_MAX, s.risingMax);
        m.put(RISING_AT, s.risingAt);
        m.put(SNOOZE_LEN, s.snoozeMin);
        m.put(FADE, s.fadeMs);
        return m;
    }

    static Map<String, Object> encode(Options o) {
        Map<String, Object> m = new HashMap<>();
        m.put(OSM, o.osm);
        m.put(CAR, o.car);
        m.put(HUD_SOURCE, o.hudSource);
        m.put(THEME, o.theme);
        m.put(SIDE, o.side);
        m.put(Y, o.yPct);
        m.put(X, o.xPct);
        m.put(XF, o.xFine);
        m.put(YF, o.yFine);
        m.put(STYLE, o.style);
        m.put(SNAP, o.snap);
        m.put(HIDDEN, o.hidden);
        m.put(SHOW_AGE, o.showAge);
        m.put(OPACITY, o.opacity);
        return m;
    }
}
