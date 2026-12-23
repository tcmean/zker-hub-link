package com.zkerhub.link.app;

/**
 * Every colour, size and timing of the app part (CLAUDE.md, DECISIONS S48 G4). Other classes read these with getstatic:
 * the values are set in the static block or in {@link #apply}, so javac cannot copy them into a caller as a literal.
 * Sizes are dp, times are milliseconds, colours are ARGB.
 */
final class Theme {
    /* timing */
    static final long FADE_MS;
    static final long RISE_MS;
    /** How long the sign and its number take to grow to the large size (S141); they shrink over the fade time. */
    static final long GROW_MS;
    /** The growth curve, a cubic-bezier from (0,0) to (1,1) with these two control points (S141). */
    static final float GROW_EASE_X1;
    static final float GROW_EASE_Y1;
    static final float GROW_EASE_X2;
    static final float GROW_EASE_Y2;
    /** The 3 of a cubic bezier (EASE_STEPS, the halvings used to solve the curve, is declared with the glide below). */
    static final int EASE_COEF;
    /** The number's font weight, the heaviest there is (S141); a font with no such weight gets a stroke of this share of the text size. */
    static final int NUMBER_WEIGHT;
    static final float NUMBER_STROKE;
    /** The text size the font's weights are compared at, and the first Android version that can ask for a weight. */
    static final float NUMBER_PROBE_SIZE;
    static final String NUMBER_PROBE_TEXT;
    static final float NUMBER_PROBE_SAME;
    static final int TYPEFACE_WEIGHT_API;
    static final long PULSE_MS;
    static final long TICK_MS;
    static final long PAGE_REFRESH_MS;
    /** The drive's start is tried once more this long after Android refused it as the screen opened. */
    static final long START_RETRY_MS;
    /** The About notification readout is read again this often, while About is shown in developer mode (N1). */
    static final long NOTIF_PROBE_MS;
    static final long SHOW_AGE_AFTER_MS;
    static final long CHIME_FADE_MS;
    static final int CHIME_FADE_STEPS;
    static final int CHIME_RATE_HZ;
    static final long CHIME_STEP_MS;
    static final long GPS_INTERVAL_MS;
    static final long HOLD_DELAY_MS;
    static final long HOLD_REPEAT_MS;
    static final long CHIME_POLL_MS;
    /** How long a touch must rest on the rail before a drag starts (S65 G1). */
    static final long DRAG_HOLD_MS;
    static final long SIGN_DOUBLE_TAP_MS;
    /** How long the undo bar stays up. */
    static final long TOAST_MS;
    /** Whether the quick panel offers Undo, and whether Settings and guided setup show the Saved pill (SS17); the stored Undo logic stays either way. */
    static final boolean UNDO_QUICK;
    static final boolean UNDO_SETTINGS;
    /** How long the HUD border stays after the HUD page is left (S117). */
    /** The crossfade of a live day or night switch (S124 idea 13). */
    static final long THEME_FADE_MS;
    /** The quick panel closes this long after the last tap (S14). */
    static final long QUICK_CLOSE_MS;
    /** A tap on the button this soon after a tap outside the panel is the same touch: it closes the panel, it does not reopen it. */
    static final long QUICK_TOGGLE_MS;
    /** How often the drive asks the car for its speed and its gear (S57). A first guess; measure on the car. */
    static final long CAR_SPEED_POLL_MS;
    static final long CAR_GEAR_POLL_MS;
    /** Gear tones read the gear this often, only while they are on (G3): the 1 s read above would make a tone up to 1.6 s late. */
    static final long GEAR_POLL_MS;
    /** The Settle time a new gear must read the same before its tone plays: its default (G13a: 0, a tone on the first read) and the slider's top and step (G13b). */
    static final long GEAR_SETTLE_MS;
    static final long GEAR_SETTLE_MAX_MS;
    static final long GEAR_SETTLE_STEP_MS;
    /** "Show the sign in P" (S187b): how many good P reads in a row make it P, and how long without a good read ends it (two gear polls). */
    static final int P_READS;
    static final long P_STALE_MS;
    /** The turn-signal arrows on the HUD (hud-signals D3, D5): how often both indicators are read while the drive shows them, how long a value that stays 1 is mirrored before the app blinks the arrow itself, and that blink's half period (about 1.5 Hz). */
    static final long HUD_SIGNAL_POLL_MS;
    static final long HUD_SIGNAL_HOLD_MS;
    static final long HUD_SIGNAL_BLINK_HALF_MS;
    /** Blind-spot HUD alert (hud-bsm): poll interval, calm pulse period & alpha bounds, fast blink half-period & alpha bounds, glow geometry, colours and slider ranges. */
    static final long HUD_BSM_POLL_MS;
    static final long BSM_PULSE_PERIOD_MS;
    static final long BSM_PULSE_MIN_MS;
    static final long BSM_PULSE_MAX_MS;
    static final long BSM_PULSE_STEP_MS;
    static final float BSM_PULSE_MIN_ALPHA;
    static final float BSM_PULSE_MAX_ALPHA;
    static final long BSM_BLINK_HALF_MS;
    static final long BSM_BLINK_MIN_MS;
    static final long BSM_BLINK_MAX_MS;
    static final long BSM_BLINK_STEP_MS;
    /** Smooth HUD fade-in and fade-out durations for Blind spot, Speed limit sign and Power bar. */
    static final long HUD_FADE_IN_MS;
    static final long HUD_FADE_OUT_MS;
    static final float BSM_BLINK_ON_ALPHA;
    static final float BSM_BLINK_OFF_ALPHA;
    static final float BSM_BLINK_DEPTH_SCALE;
    static final double BSM_TWO_PI;
    static final int BSM_CORE_PX;
    static final int BSM_BAR_ONLY_PX;
    static final int BSM_THICK_MIN;
    static final int BSM_THICK_MAX;
    static final int BSM_THICK_DEF;
    static final int BSM_DEPTH_MIN_PX;
    static final int BSM_DEPTH_MAX_PX;
    static final int BSM_STRENGTH_MIN;
    static final int BSM_STRENGTH_MAX;
    static final int BSM_STRENGTH_DEF;
    static final int BSM_REACH_MIN;
    static final int BSM_REACH_MAX;
    static final int BSM_REACH_DEF;
    static final int BSM_LEN_MIN;
    static final int BSM_LEN_MAX;
    static final int BSM_LEN_DEF;
    static final String[] BSM_STYLE_NAMES;
    static final float[] BSM_GRAD_STOPS;
    static final float[] BSM_GRAD_ALPHAS;
    static final int BSM_ORANGE;
    static final int BSM_CORE;
    static final int BSM_RAW_NO_READING;
    static final int CAR_BSM_LEFT;
    static final int CAR_BSM_RIGHT;
    /** How often the HUD Dynamic switch is read while a drive or the Layout page needs it (S129f). Slow: a mode flips rarely, and the read shares the reader lock with the speed poll. */
    static final long CAR_MODE_POLL_MS;
    static final long CAR_MODE_FAST_POLL_MS;
    /**
     * The car's HUD Dynamic switch, IHUD.SETTING_FUNC_HUD_SR_MODE (S129f). Kept here, with the other numbers the app part may not write
     * itself: eight hex digits with a top byte are what the class-file check takes for a colour, and only Theme may hold one.
     */
    static final int CAR_HUD_SR_MODE;
    /** The car's HUD navigation-information switch, SETTING_FUNC_HUD_DISPLAY_NAVI (S167a). Read only; kept here for the same reason as the Dynamic switch's number. */
    static final int CAR_HUD_NAV_INFO;
    /** Live HUD navigation projection active state via DimInteraction.registerProjectionScreenEventCallback (1 = active, 0 = off). */
    static final int CAR_HUD_NAV_ACTIVE;
    /** The car's left and right turn indicators, BCM_FUNC_LIGHT_LEFT_TRUN_SIGNAL and BCM_FUNC_LIGHT_RIGHT_TRUN_SIGNAL (hud-signals D1, D2). Read only; kept here for the same reason as the Dynamic switch's number. */
    static final int CAR_TURN_LEFT;
    static final int CAR_TURN_RIGHT;
    /** The Layout page's live status line (S167, S167a): the two labels, the words for each reading, the joiner, and the note under the mode choice when the car's navigation info is off. */
    static final String HUD_STATUS_MODE_LABEL;
    static final String HUD_STATUS_NAV_LABEL;
    static final String HUD_STATUS_STANDARD;
    static final String HUD_STATUS_DYNAMIC;
    static final String HUD_STATUS_ON;
    static final String HUD_STATUS_OFF;
    static final String HUD_STATUS_NOT_READ;
    static final String HUD_STATUS_JOIN;
    static final String HUD_STATUS_NAV_OFF_NOTE;
    static final String POWER_NO_ROOM_NOTE;
    /** The numbers of the Settings pages above 8 (a UI class may not write a number above 8): Turn signals, then Display (HUD, Layout, Rail, Quick button), then About (settings-structure SS1, SS2). */
    static final int PAGE_DISPLAY_HUD;
    static final int PAGE_LAYOUT;
    static final int PAGE_RAIL;
    static final int PAGE_QUICK;
    static final int PAGE_ABOUT;
    /** The Gear tones page (its own feature tab after Turn signals): its number follows the pages that were there first. */
    static final int PAGE_GEAR;
    /** The Charging page (its own feature tab before Display): numbered after the others. */
    static final int PAGE_CHARGE;
    /** The Sprint page (its own feature tab after Gear tones, settings-tidy S1): numbered after the others. */
    static final int PAGE_SPRINT;
    /** The Blind spot page (its own feature tab after Turn signals): numbered after the others. */
    static final int PAGE_BSM;
    /** The Speed cameras page (under Speed limit, A6): numbered after the others. */
    static final int PAGE_CAMERAS;
    static final int PAGE_MAPS;
    static final long MAP_CONFIRM_MS;
    static final long MAP_BYTES_PER_MB;
    static final long MAP_BYTES_PER_KB;
    static final int INSTALL_PACKAGES_API;
    static final int INSTALL_APK_FLAGS;
    static final int APK_READ_ONLY_MODE;
    /** The Blind spot home card id (above 8, so held in Theme). */
    static final int CARD_BSM;
    /** The names a stored open page had before the pages were grouped by feature, and the key each opens now (SS2): the two lists go with each other. */
    static final String[] PAGE_OLD_NAMES;
    static final String[] PAGE_OLD_KEYS;
    /** How long every app item on the real HUD glides to another mode's place, and its cubic-bezier (S129d, L12). */
    static final long HUD_MODE_GLIDE_MS;
    static final float[] MODE_MOVE_EASE;
    /** A chime ends at its length plus this, by the clock, even if the end marker never comes (S56). */
    static final long CHIME_END_MARGIN_MS;
    /** A gear tone's track is held at least this long, padded with silence, so the car's output has started before it ends (gear-tones G11). */
    static final long GEAR_TONE_HOLD_MIN_MS;
    /** Speed cameras (A6, S126o, S126p): geometry, timing, setting choices and screen/HUD badge tokens. */
    static final int CAM_BEARING_TOL_DEG;
    static final double CAM_CORRIDOR_M;
    static final double CAM_CORRIDOR_HYST_M;
    static final double CAM_PASSED_M;
    static final double CAM_ZONE_HYST_M;
    static final long CAM_GPS_HOLD_MS;
    static final int CAM_EXPRESSWAY_MIN_KMH;
    static final int CAM_TRIGGER_EXPRESSWAY_M;
    static final int CAM_TRIGGER_OTHER_M;
    static final int[] CAM_TRIGGER_CHOICES_M;
    static final int[] CAM_TRIGGER_IDS;
    static final int CAM_DIST_STEP_M;
    static final String[] CAM_TRIGGER_NAMES;
    static final int[] CAM_MARGIN_CHOICES;
    static final String[] CAM_MARGIN_NAMES;
    static final int[] CAM_MOBILE_CHOICES;
    static final String[] CAM_MOBILE_NAMES;
    /** The 7 approved speed-camera looks (S126i, S126j): default 0 Icon & distance. */
    static final int CAM_LOOK_ICON_DIST;
    static final int CAM_LOOK_ICON_ONLY;
    static final int CAM_LOOK_DIST_BAR;
    static final int CAM_LOOK_BADGE_SIGN;
    static final int CAM_LOOK_RING;
    static final int CAM_LOOK_BANNER;
    static final int CAM_LOOK_EDGE_GLOW;
    static final int[] CAM_LOOK_IDS;
    static final String[] CAM_LOOK_NAMES;
    static final int CAM_BANNER_X_DEF;
    static final int CAM_BANNER_Y_DEF;
    static final int CAM_HUD_BANNER_X_DEF;
    static final int CAM_HUD_BANNER_Y_DEF;
    static final int CAM_BAR_H_DP;
    static final int CAM_BAR_GAP_DP;
    static final int CAM_RING_STROKE_DP;
    static final int CAM_RING_HALO_STROKE_DP;
    static final int CAM_RING_PAD_DP;
    static final int CAM_SIGN_BADGE_DP;
    static final int CAM_BANNER_H_DP;
    static final int CAM_HUD_BANNER_W_PX;
    static final int CAM_HUD_BANNER_H_PX;
    static final int CAM_HUD_BAR_H_PX;
    static final int CAM_HUD_EDGE_W_PX;
    static final float CAM_HUD_RING_STROKE_PX;
    static final int CAM_BAR_TRACK;
    static final int CAM_RING_HALO;
    static final int CAM_EDGE_WARN_BG;
    static final int CAM_EDGE_INFO_BG;
    static final float CAM_RING_SIGN_SHARE;
    static final float CAM_BADGE_SIGN_OFFSET;
    static final float CAM_BANNER_SUB_SCALE;
    static final int CAM_POS_STEP;
    static final int CAM_MONTHS_PER_YEAR;
    static final int CAM_VOLUME_DEF;
    static final int CAM_VOLUME_MIN;
    static final int CAM_VOLUME_MAX;
    static final int CAM_VOLUME_STEP;
    static final long CAM_REPEAT_GAP_MS;
    static final long CAM_DIST_ROLL_MS;
    static final int CAM_SAMPLE_W_DP;
    static final int CAM_SAMPLE_H_DP;
    static final int CAM_USER_MAX;
    static final long CAM_PREVIEW_MS;
    static final int CAM_PREVIEW_DIST_M;
    static final int CAM_BADGE_GAP_DP;
    static final int CAM_BADGE_H_DP;
    static final int CAM_BADGE_PAD_X_DP;
    static final int CAM_BADGE_ICON_DP;
    static final int CAM_BADGE_TEXT_DP;
    static final int CAM_BADGE_RADIUS_DP;
    static final float CAM_BADGE_BORDER_DP;
    static final int CAM_HUD_GAP_PX;
    static final int CAM_HUD_H_PX;
    static final int CAM_HUD_PAD_X_PX;
    static final int CAM_HUD_ICON_PX;
    static final int CAM_HUD_TEXT_PX;
    static final int CAM_HUD_RADIUS_PX;
    static final float CAM_HUD_STROKE_PX;
    static final int CAM_WARN_RED;
    static final int CAM_AMBER;
    static final int CAM_INFO_INK;
    static final int CAM_MUTED_INK;
    static final int CAM_PILL_BG;
    static final int CAM_PILL_WARN_BG;
    static final int CAM_PILL_MUTED_BG;
    static final int CAM_HUD_WARN_INK;
    static final int CAM_HUD_INFO_INK;
    static final int CAM_HUD_WARN_BG;
    static final int CAM_HUD_INFO_BG;
    static final float CAM_ICON_STROKE_SHARE;
    static final float CAM_ICON_CORNER_SHARE;
    static final float CAM_ICON_LENS_SHARE;
    static final float CAM_ICON_DOT_SHARE;
    static final float CAM_RED_LIGHT_RADIUS;
    static final float CAM_MOBILE_LEG_TOP;
    static final float CAM_MOBILE_LEG_SPREAD;
    static final float CAM_USER_PIN_SCALE;
    static final float CAM_BADGE_GAP_SHARE;
    static final float CAM_MUTE_SLASH_PAD;

    /** The timings {@link Anim} accepts (S55): it takes one of these, never a raw duration. */
    enum Timing {
        FADE(Theme.FADE_MS), RISE(Theme.RISE_MS), GROW(Theme.GROW_MS), PULSE(Theme.PULSE_MS), TICK(Theme.TICK_MS), PAGE_REFRESH(Theme.PAGE_REFRESH_MS), START_RETRY(Theme.START_RETRY_MS), NOTIF_PROBE(Theme.NOTIF_PROBE_MS),
        CHIME_STEP(Theme.CHIME_STEP_MS), CHIME_POLL(Theme.CHIME_POLL_MS), HOLD_DELAY(Theme.HOLD_DELAY_MS),
        HOLD_REPEAT(Theme.HOLD_REPEAT_MS), CAR_SPEED_POLL(Theme.CAR_SPEED_POLL_MS), CAR_GEAR_POLL(Theme.CAR_GEAR_POLL_MS), GEAR_POLL(Theme.GEAR_POLL_MS), CAR_MODE_POLL(Theme.CAR_MODE_POLL_MS), CAR_MODE_FAST_POLL(Theme.CAR_MODE_FAST_POLL_MS), HUD_SIGNAL_POLL(Theme.HUD_SIGNAL_POLL_MS), HUD_BSM_POLL(Theme.HUD_BSM_POLL_MS), POWER_POLL(Theme.POWER_POLL_MS),
        DRAG_HOLD(Theme.DRAG_HOLD_MS), SIGN_DOUBLE_TAP(Theme.SIGN_DOUBLE_TAP_MS), TOAST(Theme.TOAST_MS), QUICK_CLOSE(Theme.QUICK_CLOSE_MS),
        PANEL_OPEN(Theme.PANEL_OPEN_MS), PANEL_CLOSE(Theme.PANEL_CLOSE_MS), BUTTON_PRESS(Theme.BUTTON_PRESS_MS),
        RAIL_SLIDE(Theme.RAIL_SLIDE_MS), RAIL_TURN(Theme.RAIL_TURN_MS), RAIL_ICON(Theme.RAIL_ICON_MS), RAIL_ICON_MARK(Theme.RAIL_ICON_MARK_MS), RAIL_NUDGE(Theme.RAIL_NUDGE_MS), RAIL_JIGGLE_IDLE(Theme.RAIL_JIGGLE_IDLE_MS), RAIL_CHROME_IDLE(Theme.RAIL_CHROME_IDLE_MS), POWER_CONTROLS_HIDE(Theme.POWER_CONTROLS_HIDE_MS), SIGN_FADE_IN(Theme.SIGN_FADE_IN_MS),
        THEME_FADE(Theme.THEME_FADE_MS), BUBBLE_HIDE(Theme.BUBBLE_HIDE_MS),
        DRIVER_TEST(Theme.DRIVER_TEST_MS), DRIVER_TEST_POLL(Theme.DRIVER_TEST_POLL_MS), LOCATION_CHECK(Theme.LOCATION_CHECK_MS), CHARGE_POLL(Theme.CHARGE_POLL_MS),
        CHARGE_PAGE(Theme.CHARGE_PAGE_MS), CHARGE_ABOUT(Theme.CHARGE_ABOUT_MS), CAM_PREVIEW(Theme.CAM_PREVIEW_MS),
        CHARGE_GLIDE(Theme.CHARGE_GLIDE_MS), CHARGE_ROLL(Theme.CHARGE_ROLL_MS), CHARGE_END(Theme.CHARGE_END_MS), CHARGE_GLOW(Theme.CHARGE_GLOW_MS), CHARGE_BREATH(Theme.CHARGE_BREATH_MS),
        CHARGE_LIGHT_FAST(Theme.CHARGE_LIGHT_FAST_MS), CHARGE_LIGHT_MID(Theme.CHARGE_LIGHT_MID_MS), CHARGE_LIGHT_SLOW(Theme.CHARGE_LIGHT_SLOW_MS);

        final long ms;

        Timing(long ms) {
            this.ms = ms;
        }
    }

    /* numbers that UI classes may not write themselves (S55) */
    static final int ALPHA_MAX;
    static final int PERCENT;
    static final int MS_PER_S;
    /** Pixels per dp are dpi over this base density (the About Screen lines, S119). */
    static final int SCREEN_BASE_DPI;
    static final double TAU;
    static final float GPS_MAX_BEARING_ERROR_DEG;
    static final double CHIME_FULL_SCALE;
    /** The most a chime may be at its first and last sample, and between two samples, as a share of the full scale (K34). */
    static final double CHIME_EDGE_LEVEL;
    static final double CHIME_JUMP_MAX;
    /* Android's own values, kept here so no UI class writes a bare number */
    static final int WINDOW_WRAP;
    static final int WINDOW_TYPE;
    static final int WINDOW_FLAGS;
    static final int WINDOW_FORMAT;
    static final int WINDOW_GRAVITY_LEFT;
    static final int WINDOW_GRAVITY_RIGHT;
    static final int PENDING_IMMUTABLE;
    static final int FIRST_TYPED_FOREGROUND_API;
    /** The drive notification shows at most this many actions: Stop, Chime, Exit (S173 step 3). */
    static final int NOTIF_ACTIONS_MAX;
    static final int AUDIO_USAGE_NAVIGATION;
    /** USAGE_ALARM: the "Warning" channel of S35, with its own volume where the car provides it. */
    static final int AUDIO_USAGE_WARNING;
    static final int NIGHT_MASK;
    static final int NIGHT_YES;
    /** android.R.id.content: the frame the screen of an Activity is put in. */
    static final int CONTENT_VIEW_ID;
    static final int GRAVITY_CENTER;
    static final int GRAVITY_CENTER_VERTICAL;
    static final int GRAVITY_CENTER_HORIZONTAL;
    /** Gravity.END (right) with the vertical centre: the values of a slider card line up on their right edge (S121). */
    static final int GRAVITY_RIGHT_CENTER;
    /** View.MeasureSpec EXACTLY, AT_MOST and UNSPECIFIED: held here so a UI class names no mode number (S55). */
    static final int MEASURE_EXACTLY;
    static final int MEASURE_AT_MOST;
    static final int MEASURE_UNSPECIFIED;
    static final int GRAVITY_LEFT_CENTER;
    static final int GRAVITY_TOP;
    static final int GRAVITY_BOTTOM;
    /** Gravity of the legend card (bottom left) and of the pill and the sheet (top right) over the map. */
    static final int GRAVITY_LEFT_BOTTOM;
    static final int GRAVITY_RIGHT_TOP;
    /** ViewGroup.FOCUS_BLOCK_DESCENDANTS: a page whose views must never take the focus (S83). */
    static final int FOCUS_BLOCK_DESCENDANTS;
    static final int INTENT_NEW_TASK;
    static final int INTENT_SINGLE_TOP;
    static final int INTENT_CLEAR_TOP;

    /* the quick button and its panel (S14, S67, S73 G7) */
    static final int QUICK_BUTTON_DP;
    /** Icon size shares inside the circular floating quick button (app Z-logo and crossed-eye when hidden). */
    static final float QUICK_CIRCLE_LOGO_SHARE;
    static final float QUICK_CIRCLE_ICON_SHARE;
    static final int QUICK_PANEL_WIDTH_DP;
    /** How many lines the Undo bar's text may take; its room is one panel row (quick-hub O2, CP44). */
    static final int QUICK_BAR_LINES;
    /** How long after an outside touch closed the panel opened from the rail the Quick tile's tap still counts as the toggle that closed it, ms. */
    static final long QUICK_RAIL_TOGGLE_MS;
    /** The gap between the quick panel and what it opens beside, the rail or the button: flush, so zero (QH7, Q8a). */
    static final int QUICK_PANEL_GAP_DP;
    /** The Snooze length slider: its range, step and default in minutes (S166), and a minute is this many seconds (for the face's minutes left). */
    static final int SNOOZE_MIN_MIN;
    static final int SNOOZE_MIN_MAX;
    static final int SNOOZE_MIN_STEP;
    static final int SNOOZE_MIN_DEFAULT;
    static final int S_PER_MIN;
    static final int HOURS_PER_DAY;
    /* the driver screen test on About (DD2, DD3): the display's size in real pixels, the box's share of its right edge and top, the box, and the lists' names */
    static final long DRIVER_TEST_MS;
    static final long DRIVER_TEST_POLL_MS;
    static final int DRIVER_WIDTH_PX;
    static final int DRIVER_HEIGHT_PX;
    static final int DRIVER_BOX_RIGHT_PCT;
    static final int DRIVER_BOX_TOP_PCT;
    static final float DRIVER_TEST_TEXT_DP;
    static final int DRIVER_TEST_PAD_DP;
    static final int DRIVER_TEST_BG;
    static final int DRIVER_TEST_INK;
    static final String DRIVER_TEST_TEXT;
    static final int[] DISPLAY_FLAG_BITS;
    static final String[] DISPLAY_FLAG_NAMES;
    static final String[] DISPLAY_STATE_NAMES;
    /* the panel's open and close motion and the button's press (S78) */
    static final long PANEL_OPEN_MS;
    static final long PANEL_CLOSE_MS;
    /** The rail list's slide open or closed, and the chevron's half turn with it (S93, S96). */
    static final long RAIL_SLIDE_MS;
    /** The toggle's half circle round the main sign when the list's direction changes (S145): no value was decided, so it is the slide's time and curve. */
    static final long RAIL_TURN_MS;
    /** The whole nudge, out and back (S183). */
    static final long RAIL_NUDGE_MS;
    /** iOS-style jiggle mode on the centre-screen sign: cycle period, idle auto-exit timeout, horizontal amplitude (dp), vertical bounce share. */
    static final long RAIL_JIGGLE_MS;
    static final long RAIL_JIGGLE_IDLE_MS;
    static final float RAIL_JIGGLE_AMP_DP;
    static final float RAIL_JIGGLE_Y_SHARE;
    static final float RAIL_JIGGLE_SCALE_AMP;
    /** Auto-fade for rail chevron arrow and off-icons (no chime / no HUD): idle timeout, fade-in and fade-out durations (ms). */
    static final long RAIL_CHROME_IDLE_MS;
    static final long RAIL_CHROME_FADE_IN_MS;
    static final long RAIL_CHROME_FADE_OUT_MS;
    /** Camera+ confirmation badge shown on the sign (or hidden tab) after marking a speed camera. */
    static final long CAM_MARK_EFFECT_MS;
    static final long CAM_MARK_IN_MS;
    static final long CAM_MARK_OUT_MS;
    static final float CAM_MARK_SCALE_FROM;
    static final float CAM_MARK_DISC_SHARE;
    static final float CAM_MARK_TAB_SHARE;
    static final float CAM_MARK_DISC_ALPHA;
    static final float CAM_MARK_RING_SHARE;
    static final float CAM_MARK_BODY_W;
    static final float CAM_MARK_BODY_H;
    static final float CAM_MARK_BODY_Y;
    static final float CAM_MARK_BODY_R;
    static final float CAM_MARK_BUMP_W;
    static final float CAM_MARK_BUMP_H;
    static final float CAM_MARK_LENS_R;
    static final float CAM_MARK_PLUS_X;
    static final float CAM_MARK_PLUS_Y;
    static final float CAM_MARK_PLUS_ARM;
    static final float CAM_MARK_PLUS_STROKE;
    /** The rail's off icons (S149, S161, S161c): the whole fade-then-mark run, the mark's own span, and the share of the run that the fade takes. */
    static final long RAIL_ICON_MS;
    static final long RAIL_ICON_MARK_MS;
    static final float RAIL_ICON_FADE_SHARE;
    /** The off icons' side in dp; one stroke for all three, the brand icon stroke at this size (S161b O2). */
    static final int RAIL_ICON_DP;
    /** A rail list button's height as a share of BUTTON_HEIGHT_DP; the touch minimum is the floor (S161, S161b O3). */
    static final float RAIL_BUTTON_HEIGHT_SHARE;
    /** The HUD icon's box {x, y, width, height, radius}, the chime icon's note as lines {x1, y1, x2, y2} (stem, beam, flag) and heads {x, y, r}, and the sleeping Z's {x, y, side}, all on the brand grid (S149 O9, S161c). */
    static final float[] ICON_HUD;
    static final float[][] ICON_NOTE;
    static final float[][] ICON_NOTE_HEADS;
    static final float[][] ICON_Z;
    static final float ICON_Z_RISE;
    /** The chevron: a half turn over the whole slide, the row it sits in, its drawn size and stroke, and the stroke of its halo, wider than the chevron's (S93, S94). */
    static final float CHEVRON_TURN_DEG;
    static final int RAIL_CHEVRON_ROW_DP;
    static final int RAIL_CHEVRON_W_DP;
    static final int RAIL_CHEVRON_H_DP;
    static final int RAIL_CHEVRON_STROKE_DP;
    static final int RAIL_CHEVRON_HALO_DP;
    /** The rail's glow strength slider and its curve: 30 % is the glow of before (S97). */
    static final int GLOW_STRENGTH_DEFAULT;
    /** The thinnest ring drawn, in pixels, so a small HUD sign still shows one (S95). */
    static final float RING_MIN_PX;
    static final int GLOW_STRENGTH_MIN;
    static final int GLOW_STRENGTH_STEP;
    static final int GLOW_REF_PCT;
    static final float GLOW_REF_REACH;
    /** Each item starts this long after the one before it. */
    static final long PANEL_ITEM_STAGGER_MS;
    static final float PANEL_SCALE_FROM;
    static final long BUTTON_PRESS_MS;
    static final float BUTTON_PRESS_SCALE;
    /** The ease curves: ease-out is 1 - (1 - t)^n and ease-in is t^n. */
    static final double EASE_POWER;
    /** The bisection of the glide's cubic-bezier: at most this many steps, stopping within this distance. */
    static final int EASE_STEPS;
    static final double EASE_EPS;
    /** The panel's window flags: the rail's two, and FLAG_WATCH_OUTSIDE_TOUCH so a tap outside is seen and still reaches the app below. */
    static final int QUICK_PANEL_FLAGS;
    static final int WINDOW_GRAVITY_CENTER_LEFT;
    static final int WINDOW_GRAVITY_CENTER_RIGHT;
    /** Where the button starts, in percent of the room above and below it: clear of the rail's default place. */
    static final int QUICK_Y_DEFAULT;
    /** Brand icons: a 24 unit grid and a stroke of 1.7 (S65), and the quick button's sliders as rows of {y, knob x, knob radius}. */
    static final float BRAND_ICON_GRID;
    /** The buffer a small bundled text file is read with. */
    static final int READ_BUFFER_BYTES;
    /** The warning triangle of the edit list, lines on the {@code BRAND_ICON_GRID}. */
    static final float[][] ICON_WARNING_LINES;
    static final float ICON_STROKE;
    static final float ICON_LEFT;
    static final float ICON_RIGHT;
    static final float[][] ICON_SLIDERS;
    /** The eye shown on the button while everything is hidden: left, top, right, bottom on the grid, then the pupil's radius. */
    static final float[] ICON_EYE;
    /** Rail sizes: Small, Medium, Large and Extra large, as a multiple of the drawn size; Medium is the 0.8.0 rail. */
    static final float[] RAIL_SCALES;
    static final int RAIL_SIZE_DEFAULT;

    /* sign and rail proportions, shares of the sign or of the rail box */
    static final float DEFAULT_MARK_DROP;
    static final float BADGE_RADIUS;
    static final float BADGE_TEXT;
    /** The "d" or "e" badge on the sign's ring (7 Dec list a): its radius as a share of the drawn diameter, the cosine of its 45 degrees, and its letter's size as a share of that radius. */
    static final float SIGN_TAG_R;
    static final float SIGN_TAG_COS;
    static final float SIGN_TAG_TEXT;
    /** The badge's outline as a share of the sign ring's stroke. */
    static final float SIGN_TAG_RING;
    static final float SPEED_BASELINE;
    static final float SPEED_TEXT_SHARE;
    static final float SPEED_LABEL_SHARE;
    static final float BUTTON_BASELINE;
    static final float BUTTON_TEXT_SHARE;
    static final float TILE_LABEL_SHARE;
    /* the rail (S85): a sign that is not the HUD's, a source with no value, the buttons, the baselines of the lines */
    static final float RAIL_SMALL_SIGN;
    static final float RAIL_DIM_ALPHA;
    static final float RAIL_BUTTON_SHARE;
    static final float CAPTION_BASELINE;
    static final float SPEED_LINE_BASELINE;
    static final float NOTE_LINE_BASELINE;
    /** How far above a caption's baseline its dot's centre sits, as a share of the text size. */
    static final float DOT_RISE;

    /* sign, as shares of its outer diameter D (S23, S54) */
    static final float RING_WIDTH;
    static final float RING_OUTER;
    static final float GLOW_WIDTH;
    static final float GLOW_STRENGTH;
    /** Rings the sign glow is drawn in, and the most one ring may differ from the next, as a share of the peak (S77). */
    static final int GLOW_STEPS;
    static final float GLOW_MAX_STEP;
    static final float PULSE_LOW;
    static final float NUMBER_SIZE;
    static final float NUMBER_MAX_WIDTH;
    static final float MARK_SIZE;

    /* warning effects (S10, S16 to S23, S65 G3): shares of the sign's diameter D unless said otherwise */
    /** Larger sign and Larger number (S16), reached when the warning is fully on. */
    static final float SCALE_SIGN;
    static final float SCALE_NUMBER;
    /** How much larger the Larger sign and Larger number choices draw, in percent: the slider range, its step, and the top, which is the SCALE value above (S188). */
    static final int SIGN_GROW_MIN;
    static final int SIGN_GROW_MAX;
    static final int NUMBER_GROW_MIN;
    static final int NUMBER_GROW_MAX;
    static final int GROW_STEP;
    /** The widest the number may be at full Larger number, as a share of the sign; the ring's inside is 0.756. */
    static final float NUMBER_MAX_WIDTH_LARGE;
    /** Shake: how far the sign moves to each side, and how many shakes there are in one pulse period. */
    static final float SHAKE_AMP;
    static final float SHAKE_CYCLES;
    /** HUD blink: blinks in one pulse period, and the opacity of the dark half. */
    static final float BLINK_CYCLES;
    static final float BLINK_LOW;
    /** Where in a blink cycle the bright half ends. */
    static final float BLINK_SPLIT;
    /** The double blink speed (7 Dec list b): the steps, the half of a pair at each (its two dark halves and its bright one), and the step that is stored by default. Then the level of the dark half, the wait from the trigger to the pair, and the least between two pair starts, ms. */
    static final int DBL_SPEED_MIN;
    static final int DBL_SPEED_MAX;
    static final int DBL_SPEED_DEFAULT;
    static final long[] DBL_HALF_MS;
    static final String[] DBL_SPEED_NAMES;
    static final float DBL_LOW;
    static final long DBL_LEAD_MS;
    static final long DBL_FLOOR_MS;
    /** The border round the rail, dp, and round the HUD sign, pixels. */
    static final int BORDER_DP;
    static final int HUD_BORDER_PX;
    static final int HUD_BORDER_RADIUS_PX;
    /* the screen edge (S18, S20, S21): strength in percent, sizes as shares of the shorter side of the display */
    static final int EDGE_STRENGTH_MIN;
    static final int EDGE_STRENGTH_MAX;
    static final int EDGE_STRENGTH_STEP;
    static final int EDGE_STRENGTH_DEFAULT;
    /** Layers an edge glow is drawn in; enough that no step shows (S77). */
    static final int EDGE_STEPS;
    static final float EDGE_DEPTH_MAX;
    static final float EDGE_OUTLINE_MAX;
    static final float EDGE_BAND_MAX;
    static final float EDGE_CORNER_MAX;
    /** Darkest a glow, band or outline gets at the lowest strength, and the most a tint gets at the highest. */
    static final float EDGE_BRIGHT_MIN;
    static final float EDGE_TINT_MAX;
    /** The rail sits on the right, the driver's side of the Zeekr 7X (right-hand drive). */
    static final boolean DRIVER_SIDE_RIGHT;
    /** Android 12 blocks touches through a full-screen overlay unless its alpha is at most 0.8 (K20). */
    static final float EDGE_WINDOW_ALPHA;
    static final int WINDOW_FILL;
    /** A chip row's value when the stored value is none of its chips (a custom sprint measure, a HUD width off the chips): no chip is filled. */
    static final long NO_CHIP;
    static final int EDGE_WINDOW_FLAGS;
    static final int EDGE_WINDOW_GRAVITY;
    /** The seven edge colours (S21): Red, Orange, Amber, Yellow, Magenta, Blue, White, by day and by night. */
    static final int[] EDGE_DAY;
    static final int[] EDGE_NIGHT;
    static final long EDGE_POLICE_MS;
    static final String EDGE_POLICE_NOTICE;
    /* the Visual page (B-4): saved looks, Preview, tiles */
    /** Most looks the user can save; Standard, Calm and Loud come on top of these (S64 Q14). */
    static final int LOOKS_MAX;
    /** The Preview length slider (S87): the hold in seconds, its range, step and default; the hard limit is the hold, the fade and this margin, so it stops whatever the clock does (K47). */
    static final int PREVIEW_LEN_MIN_S;
    static final int PREVIEW_LEN_MAX_S;
    static final int PREVIEW_LEN_STEP_S;
    static final int PREVIEW_LEN_DEFAULT_S;
    static final long PREVIEW_MARGIN_MS;
    /** Most buttons in one row of a choice; a longer choice is split into two rows. */
    static final int CHOICE_ROW_MAX;
    /** A Preview tile: height in dp. */
    static final int PREVIEW_TILE_DP;

    /* the 4 dp scale (S124 idea 2): six spacing steps, three touch sizes, two radii; a gap, an inset or a radius is one of these */
    static final int SPACE_XS_DP;
    static final int SPACE_S_DP;
    static final int SPACE_M_DP;
    static final int SPACE_L_DP;
    static final int SPACE_XL_DP;
    static final int SPACE_XXL_DP;
    /** A card's padding: the gap between targets, named, so no screen grows. */
    static final int CARD_PAD_DP;
    static final int RADIUS_S_DP;
    static final int RADIUS_M_DP;
    /** Never below 48 dp, and only for a button inside a 56 dp bar; 64 dp for a target tapped again and again. */
    static final int TOUCH_FLOOR_DP;
    static final int TOUCH_COMFORT_DP;
    /** The 1 dp edge in the control colour round every button and chip (S124 idea 13). */
    static final int CONTROL_EDGE_DP;

    /* rail, dp */
    static final int RAIL_WIDTH_DP;
    static final int RAIL_PAD_DP;
    static final int RAIL_RADIUS_DP;
    /** The Undo pill (S113): fully rounded, its text at the description size, wide as its content up to PILL_MAX_WIDTH_PCT of the screen. */
    static final int PILL_RADIUS_DP;
    static final int PILL_ALPHA_PCT;
    static final int PILL_MAX_WIDTH_PCT;
    static final int PILL_PAD_START_DP;
    static final int PILL_PAD_DP;
    static final int PILL_MARGIN_DP;
    static final int PILL_TEXT_SP;
    /** Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL. */
    static final int PILL_GRAVITY;
    static final int SIGN_DP;
    static final int TILE_HEIGHT_DP;
    static final int SPEED_HEIGHT_DP;
    static final int BUTTON_HEIGHT_DP;
    static final int GAP_DP;
    static final int TILE_TEXT_DP;
    static final int SPEED_TEXT_DP;
    static final int BUTTON_TEXT_DP;
    /* the rail's redesign (S85): the caption under a sign, its dot, the two-line speed block and the border */
    static final int CAPTION_HEIGHT_DP;
    static final int CAPTION_GAP_DP;
    static final int RAIL_DOT_DP;
    static final int SPEED_LINE_DP;
    static final int SPEED_NOTE_LINE_DP;
    static final int RAIL_SPEED_TEXT_DP;
    static final int RAIL_LINE_DP;

    /* the app's own screens (SS5, SS7): 44 dp controls with a 48 dp touch target, 20 sp chips, tighter cards; the overlays keep TOUCH_MIN_DP and the rail text */
    static final int APP_TOUCH_DP;
    static final int APP_VISUAL_DP;
    /** The space above and below a control's face inside its touch target: half the difference. */
    static final int APP_FACE_INSET_DP;
    static final int APP_CHIP_TEXT_SP;
    static final int APP_CARD_PAD_DP;
    static final int APP_CARD_GAP_DP;

    /* car UI numbers (S65, researcher-69): targets, gaps, text, icons, contrast */
    static final int TOUCH_MIN_DP;
    static final int TARGET_GAP_DP;
    static final int TEXT_PRIMARY_SP;
    static final int TEXT_SECONDARY_SP;
    static final int TEXT_TITLE_SP;
    static final int CHOICE_MIN_WIDTH_DP;
    /** The home Speed limit card's switch pills (U27f): the side padding of each pill, and the gap between its label and its switch, dp. */
    static final int HOME_PILL_PAD_DP;
    static final int HOME_PILL_GAP_DP;
    static final int BUTTON_PAD_DP;
    static final int ICON_LARGE_DP;
    /** The settings glyph on a home card (7 Dec list d), in dp; its touch target is APP_TOUCH_DP. */
    static final int CARD_GEAR_DP;
    static final int ICON_MID_DP;
    static final int ICON_SMALL_DP;
    static final int LABEL_MAX_CHARS;
    /** What a note may be split at inside a sentence (L1): a space. */
    static final String WORD_BREAK;
    static final long FEEDBACK_MS;
    static final double CONTRAST_MIN;
    /** Least contrast of a control drawn without text (the empty slider track, the switch when off) against the card or page behind it. */
    static final double CONTROL_CONTRAST_MIN;
    /** The side menu's width is this share of the window (percent), between the least and the most (round 3, S146 point 18). */
    static final int NAV_SHARE_PCT;
    static final int NAV_MIN_DP;
    static final int NAV_MAX_DP;
    /** The open page's bar at the menu's left edge, and where an item's icon and label start. */
    static final int NAV_INDICATOR_W_DP;
    static final int NAV_INDICATOR_H_DP;
    static final int NAV_ICON_X_DP;
    static final int NAV_LABEL_X_DP;
    /** Above this text size (percent) the side menu takes its widest. */
    static final int WIDE_FONT_PCT;
    /** Between the columns of the body: the menu, the settings and the preview. */
    static final int COLUMN_GUTTER_DP;
    /** The fixed side column of the Gear tones and Display HUD pages (R79); the wide column beside it is never under SIDE_WIDE_MIN_DP, else the page has one. */
    static final int SIDE_COLUMN_DP;
    static final int SIDE_WIDE_MIN_DP;
    /** The least half of a pair of rows side by side (Play and Gap); under it the second goes under the first. */
    static final int PAIR_HALF_MIN_DP;
    /** A Layout page narrower than this gives Auto shift its whole width, with the presets beside the Position card under it (R86). */
    static final int LAYOUT_STACK_UNDER_DP;
    /** The width the rows may take on a page without a preview, with a preview and on the HUD pages, at text size 1.0 (the first two grow with the text). */
    static final int ROW_MAX_WIDE_DP;
    static final int ROW_MAX_PREVIEW_DP;
    static final int ROW_MAX_HUD_PAGE_DP;
    /** The fade where a page that still scrolls is cut. */
    static final int PAGE_FADE_DP;
    /** A settings column narrower than this (times the text size) puts a row's control under its label (S124b 20). */
    static final int ROW_STACK_BELOW_DP;
    /** A card of several sliders shares five columns (S121): the label column is the widest label up to this, the value column is fixed. */
    static final int SLIDER_LABEL_MAX_DP;
    static final int SLIDER_VALUE_COL_DP;
    /**
     * The layout least widths (F4, F4a): a settings column is never narrower than MIN_COLUMN_DP (inside the Look pages' panel, MIN_COLUMN_PANEL_DP),
     * a slider's track never under MIN_TRACK_DP, and a row's label block keeps at least ROW_LABEL_MIN_DP beside its control or the control goes under it.
     */
    static final int MIN_COLUMN_DP;
    static final int MIN_COLUMN_PANEL_DP;
    static final int MIN_TRACK_DP;
    static final int ROW_LABEL_MIN_DP;
    /** The least width of the Guided setup's explanation and preview columns; the middle one is never under MIN_COLUMN_DP. */
    static final int WIZ_EXPLAIN_MIN_DP;
    static final int WIZ_PREVIEW_MIN_DP;
    /** The shared text-width model (F4a): an em is the text size; a digit, a space and any other character are this many percent of one. */
    static final int TEXT_DIGIT_EM_PCT;
    static final int TEXT_SPACE_EM_PCT;
    static final int TEXT_LETTER_EM_PCT;
    /** The widest value a slider shows, which the value column must hold at every text size. */
    static final String SLIDER_VALUE_SAMPLE;
    static final int VALUE_WIDTH_DP;
    static final int SEEKBAR_MAX;
    /* overlay drag and hide (S65 G1, G2), dp */
    static final int DRAG_SLOP_DP;
    static final int HIDE_EDGE_DP;
    static final int HIDE_TRAVEL_DP;
    /* free rail placement (S88, S88a, S136): the snap zone, its leave margin, the quick button's keep-clear gap, the row style's sizes, dp */
    /** A rail place is kept in hundredths of a percent, 0 to this (S88). */
    static final int FINE_MAX;
    /** How long a read of the free area is kept, ms. */
    static final long AREA_CACHE_MS;
    static final int SNAP_ZONE_DP;
    static final int SNAP_LEAVE_DP;
    static final int QUICK_RAIL_GAP_DP;
    /** How far the quick button keeps from the screen edge, the status bar and the dock: the rail's own distance from its main sign to its window edge (S148). */
    static final int RAIL_KEEP_OUT_DP;
    /** The gap in dp, not scaled by the size step, between the free area's top or bottom and the nearest visible part of the free rail at rest (S176b R2, R3). */
    static final int RAIL_TOP_GAP_DP;
    /** How far a finger must go from where the long-press was recognised before a drag of the free rail counts as a move, in dp, not scaled: a release before that stores nothing (S176d). */
    static final int RAIL_MOVE_SLOP_DP;
    /** How far the toggle's arrow keeps from the edge of the resting ring, in dp times the rail's size step: the near edge of the arrow's ink, halo left out. */
    static final int RAIL_ARROW_GAP_DP;
    /** How far the off icons (HUD / chime / visual) keep from the edge of the resting ring, in dp times the rail's size step. */
    static final int RAIL_ICON_GAP_DP;
    /** While a drag of the free rail is on, the toggle changes side only when the new side's room beats the old side's by this much, in dp, not scaled (S179a O1). */
    static final int RAIL_SIDE_HYST_DP;
    /** The largest the head grows in a nudge, as a share: the drag window is sized to hold the head this big on either side, so a nudge is never clipped (X1a). */
    static final float RAIL_DRAG_NUDGE_MAX;
    /** The nudge that tells a hold is ready to move the rail: the head grows to this share and back over {@link #RAIL_NUDGE_MS}, drawn only (S183). */
    static final float RAIL_NUDGE_SCALE;
    /** The power bar's hold nudge grows its thickness to the larger of this share and the added dp below, never past {@link #TOUCH_MIN_DP} (power-float-controls C2a). */
    static final float POWER_NUDGE_SCALE;
    static final int POWER_NUDGE_ADD_DP;
    static final int ROW_COLUMN_DP;
    static final int ROW_BUTTON_DP;
    static final int TAB_WIDTH_DP;
    static final int TAB_HEIGHT_DP;
    /** The hidden tab's ring is this many times as thick while the warning is fully on; it fades with the warning (H1a). */
    static final float TAB_WARN_RING_FACTOR;
    /** Where the hidden tab's round side starts on the circle and how far it sweeps, in degrees: from the top, half way round (H1a). */
    static final float TAB_ARC_START_DEG;
    static final float TAB_ARC_SWEEP_DEG;
    /** The corner turn of the Ring pill and the Plate, in degrees (H2). */
    static final float TAB_CORNER_SWEEP_DEG;
    /** The hidden tab's looks, by their stored number: Flag (the default), Ring pill, Plate (H2). */
    static final int TAB_FLAG;
    static final int TAB_PILL;
    static final int TAB_PLATE;
    static final int TAB_LOOK_DEFAULT;
    static final String[] TAB_LOOK_NAMES;
    /** The tab's ring at rest as a share of the sign's ring: the ring narrows before the number does (H2c). */
    static final float TAB_RING_SHARE;
    /** How far the tab's number stays clear of the ring at its thickest and of the Plate's stripe, in dp (H2c). */
    static final float TAB_NUMBER_GAP_DP;
    /** How far the tab's number stays from the flat edge side, in dp (H2c). */
    static final float TAB_NUMBER_EDGE_DP;
    /** A digit's height as a share of the text size, for keeping the number clear of the Flag's round side (H2c). */
    static final float TAB_DIGIT_HEIGHT;
    /** The corner radius of the Ring pill and of the Plate, and the Plate's stripe, as shares of the tab's height: proposal-02 designs 3 and 4 (H2). */
    static final float TAB_PILL_CORNER;
    static final float TAB_PLATE_CORNER;
    static final float TAB_STRIPE;
    /** The Plate's stripe narrows toward its top and bottom ends to this share of its width, smoothly along the corner (H4a). */
    static final float TAB_STRIPE_END_SHARE;
    static final int OPACITY_DEFAULT;
    /** The rail background slider: 0 to 100 % in steps of 5 (S94). */
    static final int OPACITY_MIN;
    static final int OPACITY_STEP;
    static final int[] OPACITY_CHOICES;
    /** The options of the choice rows (S64): milliseconds for the times, km/h for the clear-by. */
    static final long[] LIMIT_STALE_CHOICES;
    static final long[] CAR_STALE_CHOICES;
    static final long[] MIN_TIME_CHOICES;
    static final long[] CLEAR_BY_CHOICES;
    /** The options of the Chime page (B-2): milliseconds for the length and the gap, whole percent for the volumes, km/h. */
    static final long[] CHIME_LENGTH_CHOICES;
    static final long[] CHIME_GAP_CHOICES;
    static final long[] VOLUME_CHOICES;
    static final long[] RISING_AT_CHOICES;
    static final int MARGIN_MAX;
    /* S83 (brief 106): the touch slider, the switch, the bordered rows, the three columns and the ranges the sliders cover */
    static final int SLIDER_TRACK_DP;
    static final int SLIDER_THUMB_DP;
    static final int SLIDER_VALUE_DP;
    static final int SWITCH_WIDTH_DP;
    static final int SWITCH_HEIGHT_DP;
    static final int SWITCH_INSET_DP;
    static final int CARD_BORDER_DP;
    /* S114: the folder panel of the Visual page and the tabs on its top edge */
    static final int FOLDER_RADIUS_DP;
    static final int FOLDER_BORDER_DP;
    static final int FOLDER_INSET_DP;
    static final int FOLDER_TAB_PAD_DP;
    /** How far the tab strip is raised, so that it draws over the panel's top border. */
    static final int FOLDER_LIFT;
    static final int PREVIEW_SHARE_PCT;
    static final int PREVIEW_MIN_DP;
    static final int PREVIEW_MAX_DP;
    static final int PREVIEW_COL_TILE_DP;
    /** The guided setup (S135): the width of the explanation column and of the preview column, in dp. */
    static final int WIZ_EXPLAIN_DP;
    static final int WIZ_PREVIEW_DP;
    static final int WIZ_TIP_H_DP;
    static final int WIZ_TIP_SIGN_DP;
    static final int WIZ_TIP_CYCLE_MS;
    static final float WIZ_TIP_TAP1_END;
    static final float WIZ_TIP_TAP2_END;
    static final float WIZ_TIP_HOLD_END;
    static final float WIZ_TIP_JIGGLE_END;
    static final float WIZ_TIP_NUDGE_END;
    static final float WIZ_TIP_SHOW_END;
    static final float WIZ_TIP_RING_STROKE_DP;
    static final float WIZ_TIP_RING_GROW;
    static final float WIZ_TIP_SHIFT_DP;
    static final float WIZ_TIP_POWER_W_DP;
    static final float WIZ_TIP_POWER_H_DP;
    static final float WIZ_TIP_POWER_MINI_H_DP;
    static final float WIZ_TIP_APP_W_DP;
    static final float WIZ_TIP_APP_H_DP;
    static final float WIZ_TIP_PILL_TEXT_DP;
    static final float WIZ_TIP_BADGE_PAD_X_DP;
    static final float WIZ_TIP_BADGE_PAD_Y_DP;
    static final float WIZ_TIP_BADGE_INSET_DP;
    static final int WIZ_TIP_BADGE_ALPHA_PCT;
    /** The "within the limit" Try a speed button is the limit minus this; the "well over" one is the warning point plus WIZ_DEMO_OVER_KMH. */
    static final int WIZ_DEMO_UNDER_KMH;
    static final int WIZ_DEMO_OVER_KMH;
    /** The limits whose warning points the margin step lists. */
    static final int[] WIZ_EXAMPLE_LIMITS;
    /** The chimes "Play as a warning" plays, with the chosen gap. */
    static final int WIZ_CHIME_REPEATS;
    /** A kept Try a speed choice above this is damaged state, not a speed. */
    static final int WIZ_TRIED_MAX;
    static final int WIZ_TIMELINE_H_DP;
    static final int NAV_ICON_STROKE_DP;
    static final int DOT_DP;
    static final int PAD_CELL_DP;
    static final int ICON_GRID;
    /** The Visual icon, in grid units: how far the box is in from the top and bottom (and its corner radius), and the ring's radius (S161a). */
    static final int NAV_GLYPH_BOX;
    static final int NAV_GLYPH_RING;
    static final int SAMPLE_LIMIT;
    static final long CHIME_LENGTH_MIN;
    static final long CHIME_LENGTH_MAX;
    static final long CHIME_LENGTH_STEP;
    static final long CHIME_GAP_MIN;
    static final long CHIME_GAP_MAX;
    static final long CHIME_GAP_STEP;
    static final int VOLUME_MIN;
    static final int VOLUME_MAX;
    static final int VOLUME_STEP;
    static final int RISING_AT_MIN;
    static final int RISING_AT_MAX;
    static final int CAR_STALE_MIN_S;
    static final int CAR_STALE_MAX_S;
    static final int CLEAR_BY_MIN;
    static final int CLEAR_BY_MAX;
    static final int MIN_TIME_MAX_S;
    static final float DISABLED_ALPHA;
    static final int FADE_MS_MIN;
    static final int FADE_MS_MAX;
    /* Android's own bits for the system bars, set by RailWindow */
    static final int BARS_LIGHT_FLAGS;
    /* WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS (8) | APPEARANCE_LIGHT_NAVIGATION_BARS (16), set by RailWindow */
    static final int BARS_LIGHT_APPEARANCE;
    /* Build.VERSION_CODES.R: the first Android with Window.getInsetsController */
    static final int BARS_CONTROLLER_SDK;
    /** The Theme setting: follow the car, always dark, always light. */
    static final int THEME_FOLLOW;
    static final int THEME_DARK;
    static final int THEME_LIGHT;

    /* rail list density (U3 RL1, RL2, RT3; U5 Q21 to Q23): the text floor, the buttons' icon and word, the no-limit tab's number */
    /** Every text in the rail's list is at least this many dp at the normal rail size; it scales with the size step but never goes under RAIL_TEXT_MIN_DP. */
    static final int RAIL_TEXT_FLOOR_DP;
    static final int RAIL_TEXT_MIN_DP;
    /** The quick panel's row and tab text, dp at the normal rail size: one step above the rail list's floor (quick-hub Q12). */
    static final int QUICK_ROW_TEXT_DP;
    /** The margin row's value share, against 1 for each sign and unit segment (Q11). */
    static final float QUICK_MARGIN_FACE_WEIGHT;
    /** A list button's icon side and the gap between the icon and its word, dp at the normal rail size. */
    static final int RAIL_BTN_ICON_DP;
    static final int RAIL_BTN_GAP_DP;
    /** The word under a button's icon: where its baseline lies in the line the text takes, a share of the text size. */
    static final float RAIL_BTN_WORD_BASELINE;
    /** The opacity of the hidden tab's number when its source has no limit; the ring and the face keep RAIL_DIM_ALPHA. */
    static final float TAB_NO_LIMIT_INK_ALPHA;
    /** The settings glyph on the 24 unit grid: the ring and the hub as circles (x, y, radius), the eight teeth as lines. */
    static final float[][] ICON_GEAR_CIRCLES;
    static final float[][] ICON_GEAR_TEETH;

    /* the Speed Limit screen, dp and sp */
    static final int PAGE_PAD_DP;
    static final int PAGE_GAP_DP;
    static final int PAGE_TITLE_SP;
    static final int PAGE_TEXT_SP;
    static final int PAGE_SMALL_SP;
    /** Developer mode (S140): taps on the About version line that turn it on, the longest gap that keeps a count going, and the tap from which a hint counts down. */
    static final int DEV_TAPS;
    static final long DEV_TAP_GAP_MS;
    static final int DEV_HINT_AFTER;
    /** What's new (W1): a version's card is at most this wide, dp. */
    static final int WN_CARD_MAX_DP;

    /* the HUD sign (S53, S54): a 1440x480 display in HUD pixels, not dp */
    static final int HUD_WIDTH_PX;
    static final int HUD_HEIGHT_PX;
    /** Sign diameter at 100 %. */
    static final int HUD_SIGN_PX;
    static final int HUD_SIZE_MIN;
    static final int HUD_SIZE_MAX;
    static final int HUD_DEFAULT_SIZE;
    static final int[] HUD_SIZE_PRESETS;
    /** The default Across and Down, in percent of the free range: the "Left" place (S142, S154). */
    static final int HUD_X_DEFAULT;
    static final int HUD_Y_PRESET;
    /** The sign's Down default before 0.14.1, in percent: only to recognise an old default place once (L11b 5). */
    static final int HUD_Y_PRESET_OLD;
    static final int HUD_STEP_PCT;
    /** The space between the sign and the car's gear for the places beside it, in HUD pixels (S154). */
    static final int HUD_GEAR_GAP_PX;
    /** The turn-signal arrows (hud-signals D3, D5): the arrow's size at 100 % and its least width at any size, the head and the shaft of its shape, and the space between our sign and an arrow moved off it. */
    static final int HUD_SIGNAL_W_PX;
    static final int HUD_SIGNAL_H_PX;
    static final int HUD_SIGNAL_HEAD_PX;
    static final int HUD_SIGNAL_SHAFT_PX;
    static final int HUD_SIGNAL_MIN_PX;
    static final int HUD_SIGNAL_GAP_PX;
    /** The stroke of the one-pixel columns an arrow is drawn from, a little over one so a scaled canvas leaves no gap. */
    static final float HUD_SIGNAL_LINE_PX;
    /** The power bar (power-bar D3, D4): the car's accelerator depth, brake depth and power flow ids (read only, kept here like the indicators' ids), and the power-flow codes that mean regeneration (0x24010115/16/17, and the hybrid REGBRAKE 0x2401010A/B/C, harmless on the 7X). */
    static final int CAR_ACCEL_DEPTH;
    static final int CAR_BRAKE_DEPTH;
    static final int CAR_POWER_FLOW;
    static final int[] POWER_REGEN_CODES;
    /** The one poll of the three readings, the value the car gives while parked (read as 0), and the smoothing: its time constants in ms, off, light and strong, and their names. */
    static final long POWER_POLL_MS;
    /** The charging tracker's rules (charge-tracker C5, C6, designer-02 sections 3 and 5): the current floor in A, the reads in a row that start and end a session, the wait for the plug (default and most), the wait for current (default, most, and the stop after plug-in when it is Off), the silence that ends a session as lost, the cap, the quiet that ends it as finished when the car says nothing (the fallback, C7), and the age of a stop hold. */
    static final double CHARGE_MIN_AMPS;
    static final int CHARGE_START_READS;
    static final int CHARGE_END_READS;
    static final long CHARGE_WAIT_DEFAULT_MS;
    static final long CHARGE_WAIT_MAX_MS;
    static final long CHARGE_PLUG_WAIT_DEFAULT_MS;
    static final long CHARGE_PLUG_WAIT_MAX_MS;
    static final long CHARGE_PLUG_OFF_MS;
    static final long CHARGE_LOST_MS;
    static final long CHARGE_CAP_MS;
    static final long CHARGE_DONE_MS;
    static final long CHARGE_HOLD_MS;
    /** The charging maths: the longest step summed as one piece, the longest step with narrow bounds, the kW step the car reports, the half step of a whole-number percent, the charger figure's last digit, the widest range in points that still shows a number, and the value that means no reading. */
    static final long CHARGE_STEP_MS;
    static final long CHARGE_GAP_NEAR_MS;
    static final double CHARGE_KW_STEP;
    static final double CHARGE_PCT_HALF;
    static final double CHARGE_CHARGER_DIGIT;
    static final double CHARGE_SHOW_POINTS;
    static final double CHARGE_NO_READING;
    /** Unit and formula numbers of the maths: ms in an hour, W in a kW, the phases of a three-phase charger, a share as a percent, the largest ratio kept, and the plausible largest volts, amps and kW (a reading beyond them is a bad read). */
    static final double CHARGE_MS_PER_HOUR;
    static final long CHARGE_MINUTE_MS;
    static final long CHARGE_SECOND_MS;
    static final int CHARGE_INDEX_FIELDS;
    static final double CHARGE_TEN;
    static final long CHARGE_HOUR_MS;
    static final double CHARGE_W_PER_KW;
    static final int CHARGE_PHASES;
    static final double CHARGE_PERCENT;
    static final double CHARGE_RATIO_CAP;
    static final double CHARGE_MAX_VOLTS;
    static final double CHARGE_MAX_AMPS;
    static final double CHARGE_MAX_KW;
    /** The charge log: the flush interval, the age (wall time) up to which an open session resumes, the most traces and summaries kept, and the longest text a summary field keeps. */
    static final long CHARGE_FLUSH_MS;
    static final long CHARGE_RESUME_MS;
    /** How many charges stay in History (CP8): the choices, the default, the value that stands for Unlimited, and at most this many are archived in one call of a save (the rest are left to the batch). */
    static final int[] CHARGE_KEEP_OPTIONS;
    static final int CHARGE_KEEP_DEFAULT;
    static final int CHARGE_KEEP_UNLIMITED;
    /** How long a batch lets the others at the charge files between two charges, in ms. */
    static final long CHARGE_BATCH_REST_MS;
    static final int CHARGE_ARCHIVE_STEP;
    /** History's rows (CP7, T31): the widths of the columns of a charge row and of an archive row (when and where, energy, battery, peak, time, efficiency, Trip 2), the gap between columns, the heights of a row and of a month, and the least width of the power chart. */
    static final int[] CHARGE_HIST_COLS;
    static final int[] CHARGE_HIST_ARCH_COLS;
    static final int CHARGE_HIST_GAP_DP;
    static final int CHARGE_HIST_ROW_H_DP;
    static final int CHARGE_HIST_MONTH_H_DP;
    static final int CHARGE_HIST_MINI_MIN_DP;
    /** The provider text (CP4): its longest length in characters. The index: its field count before 0.21 and now. Bytes the archive and the unpacked-size read take at once. */
    static final int CHARGE_PROVIDER_CHARS;
    static final int CHARGE_OLD_INDEX_FIELDS;
    /** Character types that stay with the character before them in a provider text: format (joiner, tags) and modifier (skin tone). */
    static final int CHARGE_TYPE_FORMAT;
    /** A start that no charge has: "no charge is kept out of the trim". */
    static final long CHARGE_NO_START;
    /** The regional indicator letters: two of them make a flag, and a provider text is never cut between them. */
    static final int CHARGE_REGIONAL_FIRST;
    static final int CHARGE_REGIONAL_LAST;
    static final int CHARGE_TYPE_MODIFIER;
    static final int CHARGE_COPY_BYTES;
    /** The traces the live page's cache holds at once. */
    static final int CHARGE_CACHE_TRACES;
    static final int CHARGE_FIELD_CHARS;
    /** The charging service (E3b): its tick, the slower read while waiting or plugged, the state rows, the drive's watch, the one-shot check, the notification refresh, the wait before the watch asks again, the timing slack. */
    static final long CHARGE_POLL_MS;
    static final long CHARGE_SLOW_MS;
    static final long CHARGE_STATE_MS;
    static final long CHARGE_WATCH_MS;
    /** Poll interval while parked in P (unplugged) and while plugged in waiting for charging to begin. */
    static final long CHARGE_WATCH_PARKED_MS;
    static final long CHARGE_WATCH_PLUGGED_MS;
    static final long CHARGE_CHECK_MS;
    static final long CHARGE_NOTE_MS;
    static final long CHARGE_ASK_AGAIN_MS;
    static final long CHARGE_SLACK_MS;
    /** How long after a session starts the tracker keeps asking the car for Trip 2 while its figures are missing. */
    static final long CHARGE_TRIP_RETRY_MS;
    /** The charging screens (E4): how long since its last write an open trace still counts as live, the page's redraw and the About rows' tick, and at most this many time ticks on the plot. */
    static final long CHARGE_LIVE_MS;
    static final long CHARGE_PAGE_MS;
    static final long CHARGE_ABOUT_MS;
    /** A plot label is rounded to this many parts of 1 (thousandths), so a step like 0.05 is written whole. */
    static final double CHARGE_MILLI;
    /** Bytes per KiB for formatting charging history disk usage. */
    static final double CHARGE_KIB;
    /** The plug icon of the Charging card and tab: its number among the feature icons. */
    static final int ICON_PLUG;
    /** The side-mirror alert icon of the Blind spot card and tab: its number among the feature icons. */
    static final int ICON_BSM;
    /** The status record: its field count, and how old its last write may be before the tracker reads as Off (three ticks of the service). */
    static final int CHARGE_RECORD_FIELDS;
    static final long CHARGE_STALE_MS;
    /**
     * The This charge page's motion (charging-page CP9, CP24): the bar and the curve tips glide to a new reading, a changed digit rolls, the end is one glow and a change to the
     * finished figures, the light runs through the bar (faster at higher power) and the tips and the pill breathe.
     */
    static final long CHARGE_GLIDE_MS;
    static final long CHARGE_ROLL_MS;
    static final long CHARGE_END_MS;
    static final long CHARGE_GLOW_MS;
    static final long CHARGE_BREATH_MS;
    static final long CHARGE_LIGHT_FAST_MS;
    static final long CHARGE_LIGHT_MID_MS;
    static final long CHARGE_LIGHT_SLOW_MS;
    /** The power from which the light runs fast and from which it runs at a medium speed, kW. */
    static final double CHARGE_FAST_KW;
    static final double CHARGE_MID_KW;
    /** Time left (O11): the least and the most the rise is measured over, the rise that settles a window, and the time over which none is shown, in hours. */
    static final long CHARGE_LEFT_MIN_MS;
    static final long CHARGE_LEFT_MAX_MS;
    static final double CHARGE_LEFT_RISE_PCT;
    static final long CHARGE_LEFT_HIDE_H;
    /** The time left when none is shown. */
    static final long CHARGE_NO_LEFT;
    /** How near the end percentage must be to the limit to say "Reached" (O13), in points. */
    static final double CHARGE_REACHED_POINTS;
    /** The minute grid (CP24b): the steps in minutes, the most labels and the least room between two labels, dp. */
    static final int[] CHARGE_MINUTE_STEPS;
    static final int CHARGE_GRID_LABELS_MAX;
    static final int CHARGE_GRID_LABEL_GAP_DP;
    /** The light's width as a share of the bar, how far past each end it runs, and the breath's lowest opacity, in percent. */
    static final int CHARGE_LIGHT_WIDTH_PCT;
    static final int CHARGE_LIGHT_TRAVEL_PCT;
    static final int CHARGE_BREATH_LOW_PCT;
    /** The glow's widest spread in dp and the share of the efficiency bar and the figures that count up during the end change. */
    static final int CHARGE_GLOW_DP;
    /** The glow's layers, and the strongest layer's opacity (of 255). */
    static final int CHARGE_GLOW_STEPS;
    static final int CHARGE_GLOW_ALPHA;
    static final int CHARGE_TIP_PULSE_DP;
    /** The page's own sizes: the battery percentage and its unit (sp), the bar, the pill, the Trip 2 strip and a tile's label, all dp or sp as named. */
    /** The size of a card's heading and of a row's value on the page, sp. */
    static final int CHARGE_HEAD_SP;
    /** A unit's size beside its figure in the Trip 2 strip, percent of the figure's. */
    static final int CHARGE_UNIT_PCT;
    static final int CHARGE_SOC_SP;
    static final int CHARGE_SOC_UNIT_SP;
    static final int CHARGE_BAR_H_DP;
    static final int CHARGE_BAR_R_DP;
    static final int CHARGE_BAR_LABEL_H_DP;
    static final int CHARGE_PILL_H_DP;
    static final int CHARGE_STRIP_H_DP;
    static final int CHARGE_EFF_BAR_H_DP;
    static final int CHARGE_INFO_DP;
    static final int CHARGE_TILE_R_DP;
    /** The fade of the stale figures' colour, percent of their own colour left. */
    /** A colour's RGB part, where its alpha sits and the pulse ring's alpha at its start (of 255). */
    static final int CHARGE_RGB_MASK;
    static final int CHARGE_ALPHA_SHIFT;
    static final int CHARGE_TIP_ALPHA;
    /** How solid the plate behind the chart's peak label is (0 to 255): a curve under it still shows (CP43). */
    static final int CHARGE_PEAK_PLATE_ALPHA;
    static final int CHARGE_STALE_PCT;
    /** The share of the bar that is dimmed up to the start percentage, percent. */
    static final int CHARGE_WAS_PCT;
    /** Both ends of the light's cut, as the opacity of the light's brightest part, percent. */
    static final int CHARGE_LIGHT_ALPHA_PCT;
    /** The calendar fields the charging screens read for a time on a page: the hour of the day and the minute (their numbers are Android's, above 8). */
    static final int CHARGE_HOUR_FIELD;
    static final int CHARGE_MINUTE_FIELD;
    /** The share a mantissa may be over a nice step before it takes the next, for the float error of a power of ten. */
    static final double CHARGE_NICE_SLACK;
    /** The typed capacity's range and step in kWh, and where its stepper starts when none is set (the owner's pack, C3: never stored until tapped). */
    static final double CHARGE_CAP_MIN_KWH;
    static final double CHARGE_CAP_MAX_KWH;
    static final double CHARGE_CAP_STEP_KWH;
    static final double CHARGE_CAP_START_KWH;
    /** The car's own battery figure (0x9083, amp-hours, CP34): a raw from MIN to MAX is taken, times the pack's published nominal voltage in volts. */
    /** How many times the Charging settings tab asks the car for its size, about once a page tick, before it stops. */
    static final int CHARGE_LATE_ASKS;
    static final double CHARGE_HALF_UP_SLACK;
    static final double CHARGE_CAR_RAW_MIN;
    static final double CHARGE_CAR_RAW_MAX;
    static final double CHARGE_PACK_VOLTS;
    /** The Charging page: the right column's width, the plot's margins (left and right axes, top, bottom), its strokes, text, dots and least height, all dp or sp. */
    static final int CHARGE_PANEL_W_DP;
    static final int CHARGE_AXIS_W_DP;
    static final int CHARGE_PLOT_PAD_DP;
    static final int CHARGE_PLOT_TOP_DP;
    static final int CHARGE_PLOT_BOTTOM_DP;
    static final int CHARGE_LINE_DP;
    static final int CHARGE_GRID_DP;
    static final int CHARGE_PLOT_TEXT_SP;
    static final int CHARGE_DOT_DP;
    static final int CHARGE_PLOT_MIN_H_DP;
    /** Vertical shaded gradient opacity (%) at the top of each active charging curve fill. */
    static final int CHARGE_FILL_ALPHA_PCT;
    /** The compact mini power chart on the home Charging card: height, inner padding, area fill alpha, and peak label sp. */
    static final int CHARGE_MINI_H_DP;
    static final int CHARGE_HISTORY_MINI_W_DP;
    static final int CHARGE_MINI_PAD_DP;
    static final int CHARGE_MINI_FILL_ALPHA;
    static final int CHARGE_MINI_TEXT_SP;
    /**
     * The home Charging card when it is big (home-cards HC9, HC11, HC16): the left column's width, the gap to the chart, the chart's height, the figures' value size and
     * the least it shrinks to, the caption size, the gap between figures, the label size, the peak dot and its ring, the gap between a label and what it names, the share of the
     * chart's height the highest power reaches, the least points that make the card big, and the touch height of the tap area.
     */
    static final int CHARGE_CARD_LEFT_DP;
    static final int CHARGE_CARD_GAP_DP;
    static final int CHARGE_CARD_CHART_H_DP;
    static final int CHARGE_CARD_FIGURE_SP;
    static final int CHARGE_CARD_FIGURE_MIN_SP;
    static final int CHARGE_CARD_CAPTION_SP;
    static final int CHARGE_CARD_FIGURE_GAP_DP;
    static final int CHARGE_CARD_LABEL_SP;
    static final int CHARGE_CARD_PEAK_R_DP;
    static final int CHARGE_CARD_RING_DP;
    static final int CHARGE_CARD_LABEL_GAP_DP;
    static final double CHARGE_CARD_PEAK_SHARE;
    static final int CHARGE_CARD_BIG_POINTS;
    static final int CHARGE_CARD_TAP_DP;
    /** The units of a figure beside its number: their size in sp at the full value size, and the gap to the number; and the Sprint card's two quick choices' end speeds and their least button widths (HC18, HC19, HC26). */
    static final int CHARGE_CARD_UNIT_SP;
    static final int CHARGE_CARD_UNIT_GAP_DP;
    static final int SPRINT_QUICK_FIRST;
    static final int SPRINT_QUICK_SECOND;
    static final int SPRINT_QUICK_MIN_DP;
    static final int SPRINT_QUICK_ARROW_DP;
    static final int SPRINT_QUICK_MARK_DP;
    /** A status pill's fill: the state colour at this percent over the surface (home-cards HC12). */
    static final int PILL_FILL_PCT;
    /** The set-in of the Sign page's screen group under its switch, dp (home-cards HC14). */
    static final int SIGN_GROUP_INSET_DP;
    static final int CHARGE_INPUT_W_DP;
    /** The charger kWh box, wide enough for its whole hint at the primary text size. */
    static final int CHARGE_INPUT_WIDE_DP;
    static final int CHARGE_TICK_DP;
    /** Shareable charging infographic QR: downsampled curve points, QR size, quiet zone, card width and scrim. */
    static final int CHARGE_SHARE_POINTS;
    static final int CHARGE_QR_SIDE_DP;
    static final int CHARGE_QR_QUIET;
    static final int CHARGE_QR_CARD_W_DP;
    static final int CHARGE_QR_SCRIM;
    /** The glide of a drawn bar to the newest reading: its time (the poll and a little over, so a late poll does not stall it), the share below which a target counts as 0, and how near the smoothing must be to a target to land on it (power-bar D6, D6a). */
    static final long POWER_GLIDE_MS;
    static final double POWER_ZERO_SHARE;
    static final double POWER_SNAP;
    static final int POWER_SENTINEL;
    static final long[] POWER_SMOOTH_MS;
    static final String[] POWER_SMOOTH_NAMES;
    /** The look choices, in the order of the stored value: orientation, corner, style. */
    static final String[] POWER_ORIENT_NAMES;
    static final String[] POWER_CORNER_NAMES;
    static final String[] POWER_STYLE_NAMES;
    /** How a segmented bar fills, in the order of the stored value: whole cells, or the leading cell part by part (power-bar D10). */
    static final String[] POWER_FILL_NAMES;
    /** The palette of the two bands, as stored index, name and colour, and the defaults of each. */
    static final String[] POWER_COLOUR_NAMES;
    static final int[] POWER_COLOURS;
    static final int POWER_ACCEL_COLOUR_DEFAULT;
    static final int POWER_REGEN_COLOUR_DEFAULT;
    /** "Full bar at": the pedal depth, in the car's own units, that fills the bar; never below the minimum, so no divide by zero. */
    static final int POWER_FULL_MIN;
    static final int POWER_FULL_MAX;
    static final int POWER_FULL_STEP;
    static final int POWER_FULL_DEFAULT;
    /** "Full regen at": the brake depth, in the car's units, that fills the regen band when its strength follows the brake pedal. */
    static final int POWER_BRAKE_FULL;
    static final int POWER_BRAKE_FULL_MIN;
    static final int POWER_BRAKE_FULL_MAX;
    static final int POWER_BRAKE_FULL_STEP;
    /** "Regen length": how much of the regen side the band fills while the car regenerates (and the most a brake-scaled band reaches), in percent; the car's own screen shows about a third (power-bar D7). */
    static final int POWER_REGEN_ON_PCT;
    static final int POWER_REGEN_ON_MIN;
    static final int POWER_REGEN_ON_MAX;
    static final int POWER_REGEN_ON_STEP;
    /** The regeneration estimate (power-bar D27, D27a, D27b): the choice (names, default), its tuning rows as stored whole numbers (Full at in hundredths of a g, Smoothing in tenths of a second, Lift point in percent pedal, Car mass in kg, Regen max in kW) and their grids. */
    static final String[] POWER_REGEN_EST_NAMES;
    static final int POWER_REGEN_EST_DEFAULT;
    static final int POWER_REGEN_AFULL_MIN;
    static final int POWER_REGEN_AFULL_MAX;
    static final int POWER_REGEN_AFULL_STEP;
    static final int POWER_REGEN_AFULL_DEFAULT;
    static final int POWER_REGEN_LIFT_MIN;
    static final int POWER_REGEN_LIFT_MAX;
    static final int POWER_REGEN_LIFT_STEP;
    static final int POWER_REGEN_LIFT_DEFAULT;
    static final int POWER_REGEN_TAU_MIN;
    static final int POWER_REGEN_TAU_MAX;
    static final int POWER_REGEN_TAU_STEP;
    static final int POWER_REGEN_TAU_DEFAULT;
    static final int POWER_REGEN_MASS_MIN;
    static final int POWER_REGEN_MASS_MAX;
    static final int POWER_REGEN_MASS_STEP;
    static final int POWER_REGEN_MASS_DEFAULT;
    static final int POWER_REGEN_KW_MIN;
    static final int POWER_REGEN_KW_MAX;
    static final int POWER_REGEN_KW_STEP;
    static final int POWER_REGEN_KW_DEFAULT;
    /** The estimate's maths: the units of a stored value, standard gravity, km/h per m/s, the coast-down line (base g plus a g per km/h squared), how far above it counts as slowing, the speed that gives B its full weight, how long a failed speed read is held, B's attack and release, the floor of C while the car says regeneration and the share of A in C. */
    static final double POWER_REGEN_G_STEP;
    static final double POWER_REGEN_TAU_UNIT_S;
    static final double POWER_REGEN_GRAVITY;
    static final double POWER_REGEN_KMH_PER_MPS;
    static final double POWER_REGEN_COAST_BASE_G;
    static final double POWER_REGEN_COAST_V2_G;
    static final double POWER_REGEN_MARGIN_G;
    static final double POWER_REGEN_B_FULL_KMH;
    static final long POWER_REGEN_HOLD_MS;
    static final long POWER_REGEN_B_ATTACK_MS;
    static final long POWER_REGEN_B_RELEASE_MS;
    static final double POWER_REGEN_FLOOR;
    static final double POWER_REGEN_BLEND;
    static final double POWER_REGEN_W_PER_KW;
    /** The base of the digits the readout and the sliders write. */
    static final int POWER_REGEN_DECIMAL;
    /** The background track's opacity, in percent. */
    static final int POWER_TRACK_MIN;
    static final int POWER_TRACK_MAX;
    static final int POWER_TRACK_STEP;
    static final int POWER_TRACK_DEFAULT;
    /** Visibility of the faint parts of the bar, the edge looks and the meters (power-bar D14a), in percent, one slider per place; the ceilings the lift moves each part class toward (mark, empty part, dim zone, glass panel). */
    static final int POWER_VIS_MIN;
    static final int POWER_VIS_MAX;
    static final int POWER_VIS_STEP;
    static final int POWER_VIS_HUD_DEFAULT;
    static final int POWER_VIS_SCREEN_DEFAULT;
    static final double[] POWER_VIS_CEIL;
    /** Opacity of a whole item in one place (power-bar D28a): the lowest, the highest, the step and the default, in percent. */
    static final int ITEM_OPACITY_MIN;
    static final int ITEM_OPACITY_MAX;
    static final int ITEM_OPACITY_STEP;
    static final int ITEM_OPACITY_DEFAULT;
    /**
     * The sign's rest (SF1, SF3, NL1): how long a lost limit shows the dash before the sign may go, the least the faded sign shows of the full sign in
     * all (item Opacity times the fade, in percent; hiding is not held to it), and the two fade options' "fade to" share and wait, each with its range.
     */
    static final long SIGN_NO_LIMIT_MS;
    /** Every time the sign comes back from its rest, to full (HF3). */
    static final long SIGN_FADE_IN_MS;
    /** How long a "fade to" slider's sample shows on the Sign page's tile after its last move (O19). */
    static final long SIGN_FADE_SAMPLE_MS;
    static final int SIGN_FADE_FLOOR;
    static final int SIGN_FADE_TO_MIN;
    static final int SIGN_FADE_TO_MAX;
    static final int SIGN_FADE_TO_STEP;
    static final int SIGN_NOT_OVER_FADE_DEFAULT;
    static final int SIGN_SAME_FADE_DEFAULT;
    static final int SIGN_NOT_OVER_S_MIN;
    static final int SIGN_NOT_OVER_S_MAX;
    static final int SIGN_NOT_OVER_S_STEP;
    static final int SIGN_NOT_OVER_S_DEFAULT;
    static final int SIGN_SAME_S_MIN;
    static final int SIGN_SAME_S_MAX;
    static final int SIGN_SAME_S_STEP;
    static final int SIGN_SAME_S_DEFAULT;
    /**
     * The number that rolls when the limit changes (sign-roll SR4, SR5): one step takes {@code SIGN_ROLL_MS}; through the numbers takes that plus {@code SIGN_ROLL_STEP_MS} for each further step
     * of {@code SIGN_ROLL_STEP_KMH}, at most {@code SIGN_ROLL_MAX_MS}, and plays as one step when it is one step or more than {@code SIGN_ROLL_MAX_STEPS}. The first and last
     * {@code SIGN_ROLL_FIT_MS} are the number standing and going. The gap is the travel beyond the window, in text sizes; the clearance is its share of the
     * sign's diameter (never under one pixel) and the least the digits may be scaled to. The Preview plays from {@code SIGN_ROLL_SAMPLE_FROM} to {@code SIGN_ROLL_SAMPLE} and back after the hold.
     */
    static final long SIGN_ROLL_MS;
    static final long SIGN_ROLL_STEP_MS;
    static final long SIGN_ROLL_MAX_MS;
    static final long SIGN_ROLL_FIT_MS;
    static final float SIGN_ROLL_GAP;
    static final float SIGN_ROLL_CLEAR;
    static final float SIGN_ROLL_MIN_SCALE;
    static final int SIGN_ROLL_STEP_KMH;
    static final int SIGN_ROLL_MAX_STEPS;
    static final long SIGN_ROLL_HOLD_MS;
    static final int SIGN_ROLL_SAMPLE_FROM;
    static final int SIGN_ROLL_SAMPLE;
    /** The Limit change Preview (7 Dec list h): the numbers the sign shows one after the other, each held this long, and the wait of the "same limit" fade in the demo, in whole seconds (the real wait is longer). */
    static final int[] LIMIT_DEMO_SCRIPT;
    static final long LIMIT_DEMO_HOLD_MS;
    static final int LIMIT_DEMO_SAME_S;
    static final String[] SIGN_ROLL_NAMES;
    static final int SIGN_ROLL_DEFAULT;
    /** The mark's top when the sign has no mark: far below any digit. How far the rolling digits' window reaches to either side of a digit, in text sizes: never a clip of the sides. */
    static final float SIGN_ROLL_NO_MARK;
    static final float SIGN_ROLL_SIDE;
    /** Half the width of the sign's roll clip, in sign diameters. */
    static final float SIGN_ROLL_CLIP_SIDE;
    /** The digits the roll measures, and the text size it measures them at. */
    static final String SIGN_ROLL_DIGITS;
    static final float SIGN_ROLL_REF;
    /** The base the roll gate's size keys are mixed in: any number larger than a window's side in pixels. */
    static final long SIGN_ROLL_KEY;
    /** How far a digit's round ink dips under the baseline, in text sizes: the digits' ink is measured as a height from the baseline, which has none of it. */
    static final float SIGN_ROLL_OVERSHOOT;
    /** Peak diameter multiplier during a speed-limit roll so limit changes catch the eye on the HUD and screen without clipping inside the sign box. */
    static final float SIGN_ROLL_GROW_SCALE;
    /** The most text operations a rolling number puts in the hidden tab's plan: three columns, two digits each, in both inks. */
    static final int SIGN_ROLL_TEXT_OPS;
    /** The divisor that gives a half: the picture's middle and corner, a centred card's side gap. */
    static final int HALF_DIV;
    /** The Power bar page's two-colour picture (P2): its size, and how far each band grows from the middle (percent of its half). */
    static final int POWER_KEY_W_DP;
    static final int POWER_KEY_H_DP;
    static final int POWER_KEY_ACCEL_PCT;
    static final int POWER_KEY_REGEN_PCT;
    /** The most columns the chime sound grid has (M2). */
    static final int CHIME_GRID_COLS_MAX;
    /** The columns of the Quick button page's item grid (Q1). */
    static final int QUICK_GRID_COLS;
    static final int QUICK_CHOICE_COLS;
    /** The bar on the centre screen, in dp: length and thickness. The HUD bar's own, in HUD pixels, follow; their largest is one that still fits clear of the car's boxes in every mode (a 600 by 44 bar at the foot of the area). */
    static final int POWER_LEN_DP_MIN;
    static final int POWER_LEN_DP_MAX;
    static final int POWER_LEN_DP_STEP;
    static final int POWER_LEN_DP_DEFAULT;
    static final int POWER_THICK_DP_MIN;
    static final int POWER_THICK_DP_MAX;
    static final int POWER_THICK_DP_STEP;
    static final int POWER_THICK_DP_DEFAULT;
    static final int POWER_HUD_LEN_MIN;
    static final int POWER_HUD_LEN_MAX;
    static final int POWER_HUD_LEN_STEP;
    static final int POWER_HUD_LEN_DEFAULT;
    static final int POWER_HUD_THICK_MIN;
    static final int POWER_HUD_THICK_MAX;
    static final int POWER_HUD_THICK_STEP;
    static final int POWER_HUD_THICK_DEFAULT;
    /** How many cells a segmented bar has per side of the centre, the gap between cells and the round corner, as a share of the bar's thickness. */
    static final int POWER_SEGMENTS;
    static final int POWER_GAP_PCT;
    static final int POWER_RADIUS_PCT;
    /** A gap is at most this share of a cell's pitch, and a bar thinner than this many pixels is drawn solid, its cells being too small to see (power-bar D8). */
    static final int POWER_GAP_PITCH_PCT;
    static final int POWER_CELLS_MIN_PX;
    /** The place of the centre-screen bar before it is dragged, in hundredths of a percent of the free area's room (like the rail's). */
    static final int POWER_FLOAT_X_DEFAULT;
    static final int POWER_FLOAT_Y_DEFAULT;
    /** The centre-screen meter's own place before it is dragged: centred (D29). */
    static final int POWER_FLOAT_METER_X_DEFAULT;
    static final int POWER_FLOAT_METER_Y_DEFAULT;
    /** The centre-screen Vertical kind's own place before it is dragged (D31): the right side, centred down. */
    static final int POWER_FLOAT_VERT_X_DEFAULT;
    static final int POWER_FLOAT_VERT_Y_DEFAULT;
    /** The HUD Vertical kind's default: across from the area's left (Standard/Dynamic and Navigation) and up from its bottom (D31, CP49). */
    static final int POWER_HUD_VERT_DEFAULT_ACROSS;
    static final int POWER_HUD_VERT_DEFAULT_ACROSS_NAV;
    static final int POWER_HUD_VERT_DEFAULT_DOWN;
    /** The Look ids whose place is the Vertical kind: the vertical bar gauge and the three tapes (D31). The vertical bar itself is {@link #POWER_SLOT_VERTICAL_BAR}. */
    static final int[] POWER_LOOK_VERTICAL_IDS;
    static final int POWER_SLOT_VERTICAL_BAR;
    /* The floating bar's button strip and its mini bar (power-float-controls C1, C1a) */
    /** The strip hides itself after this long with no touch. */
    static final long POWER_CONTROLS_HIDE_MS;
    /** One strip button's size in dp (its width grows with the text size), and the gap between the strip and the bar. */
    static final int POWER_STRIP_BTN_W_DP;
    static final int POWER_STRIP_BTN_H_DP;
    static final int POWER_STRIP_GAP_DP;
    /** The strip's labels, by button: Minimize, Settings, Close, Restore (power-float-controls C4). */
    static final String[] POWER_STRIP_LABELS;
    /** The mini bar: its length and thickness as a percent of the full bar's, and the thinnest it is drawn, in dp (its length never goes under the touch floor). */
    static final int POWER_MINI_LEN_PCT;
    static final int POWER_MINI_THICK_PCT;
    static final int POWER_MINI_THICK_MIN_DP;
    /** A meter minimized to the thin bar when the bar look has no stored length or thickness (D31, MINI_DEFAULT): its length and thickness in dp; a stored size is used but never goes under these. */
    static final int POWER_MINI_LEN_DEFAULT_DP;
    static final int POWER_MINI_THICK_DEFAULT_DP;
    /** The strip's icons that are not the sliders, on the 24 grid as polylines: minimize, close, restore (a square). */
    static final float[][][] POWER_STRIP_ICONS;
    /** What the previews and the Layout canvas show of the acceleration band, in percent of the bar's half (the regen band shows the Regen length). */
    static final int POWER_PREVIEW_ACCEL_PCT;
    /** How much of the Power bar > Screen tile the bar or meter may fill, as a share of the tile (power-bar D26 fault 2). */
    static final float POWER_PREVIEW_FIT;
    /** The track's colour: the HUD grey, with the track opacity as its alpha. */
    static final int powerTrack;
    /** The mask that keeps a colour's red, green and blue, and the shift of its alpha byte, for the track's opacity. */
    static final int POWER_ALPHA_KEEP;
    static final int POWER_ALPHA_SHIFT;
    /** The analog meter (power-meters M8-M8d): the HUD's Look choice, the centre screen's Analog choice, the size ranges per place and the shared labels, marks and peak switches. */
    static final String[] POWER_LOOK_NAMES;
    static final int POWER_METER_SIZE_MIN;
    static final int POWER_METER_SIZE_MAX;
    static final int POWER_METER_SIZE_STEP;
    static final int POWER_METER_SIZE_DEFAULT;
    static final int POWER_METER_HUD_MIN;
    static final int POWER_METER_HUD_MAX;
    static final int POWER_METER_HUD_STEP;
    static final int POWER_METER_HUD_DEFAULT;
    /** The meter's drawing board (width by height, ten to seven), the arc's centre, radius, stroke and angles (degrees from straight up, clockwise), the red zone, the marks and the peak flag, all in board units. */
    static final float POWER_METER_UP_DEG;
    static final float POWER_METER_W;
    static final float POWER_METER_H;
    static final int POWER_METER_ASPECT_PCT;
    static final float POWER_METER_CX;
    static final float POWER_METER_CY;
    static final float POWER_METER_R;
    static final float POWER_METER_STROKE;
    static final float POWER_METER_START;
    static final float POWER_METER_SWEEP;
    static final float POWER_METER_RED_R;
    static final float POWER_METER_RED_W;
    static final double POWER_METER_RED_START;
    static final int POWER_METER_TICKS;
    static final float POWER_METER_TICK_R0;
    static final float POWER_METER_TICK_R_ODD;
    static final float POWER_METER_TICK_R_EVEN;
    static final float POWER_METER_TICK_W_ODD;
    static final float POWER_METER_TICK_W_EVEN;
    static final float POWER_METER_PEAK_R0;
    static final float POWER_METER_PEAK_R1;
    static final float POWER_METER_PEAK_W;
    static final float POWER_METER_FLAG_R;
    static final float POWER_METER_FLAG_HALF;
    /** The peak marker: shown above this share, held this long on the clock, then falling this many shares per second (M8c). */
    static final double POWER_PEAK_MIN;
    static final long POWER_PEAK_HOLD_MS;
    static final double POWER_PEAK_FALL;
    /** The meter's text: sizes and places on the board, the least size in pixels, and the width model (per cent of the size per character, ascent and descent) every fit test uses. */
    static final float POWER_METER_FIGURE_SIZE;
    static final float POWER_METER_FIGURE_DY;
    static final float POWER_METER_PEAK_SIZE;
    static final float POWER_METER_PEAK_DY;
    static final float POWER_METER_SIDE_SIZE;
    static final float POWER_METER_SIDE_DX;
    static final float POWER_METER_SIDE_DY;
    static final float POWER_METER_MIN_TEXT_PX;
    static final float POWER_METER_CHAR_W;
    static final float POWER_METER_CAP_W;
    static final String POWER_METER_CAPITALS;
    static final float POWER_METER_ASCENT;
    static final float POWER_METER_DESCENT;
    static final String POWER_METER_PEAK_TEXT;
    static final String POWER_METER_CHARGE_TEXT;
    static final String POWER_METER_POWER_TEXT;
    /** The meter's ink, its small text and its red zone, by day (index 0) and by night (index 1); the HUD uses the night ones only. */
    static final int[] POWER_METER_INK;
    static final int[] POWER_METER_MUTED;
    static final int[] POWER_METER_RED;
    /* hud-edge-glow B2: the power edge looks (D2, D4, D4a, D4b, D7, D10) */
    static final int POWER_EDGE_THICK_MIN;
    static final int POWER_EDGE_THICK_MAX;
    static final int POWER_EDGE_THICK_STEP;
    static final int POWER_EDGE_THICK_DEFAULT;
    static final int POWER_EDGE_LEN_MIN;
    static final int POWER_EDGE_LEN_MAX;
    static final int POWER_EDGE_LEN_STEP;
    static final int POWER_EDGE_LEN_DEFAULT;
    static final int POWER_EDGE_POS_MIN;
    static final int POWER_EDGE_POS_MAX;
    static final int POWER_EDGE_POS_STEP;
    static final int POWER_EDGE_POS_DEFAULT;
    static final int POWER_EDGE_STR_MIN;
    static final int POWER_EDGE_STR_MAX;
    static final int POWER_EDGE_STR_STEP;
    static final int POWER_EDGE_STR_DEFAULT;
    static final int POWER_EDGE_REACH_MIN;
    static final int POWER_EDGE_REACH_MAX;
    static final int POWER_EDGE_REACH_STEP;
    static final int POWER_EDGE_REACH_DEFAULT;
    static final int POWER_SEGMENTS_MIN;
    static final int POWER_SEGMENTS_MAX;
    static final int POWER_SEGMENTS_STEP;
    static final String[] POWER_EDGE_NAMES;
    /** What each Look is, by its id, in the order of POWER_LOOK_NAMES: PowerBar.KIND_BAR, KIND_METER or KIND_EDGE. A later meter takes a new id and a row here, no id comparison anywhere (D11). */
    static final int[] POWER_LOOK_KINDS;
    /**
     * The other nineteen analog meters, Glow while rising and End colour (power-meters M9, proposal-05), one block. Each meter has a board ({@link #POWER_M_BOARD}, width and height, in the order of
     * the Look ids from {@code PowerBar.LOOK_DIAL}) and a geometry array, its slots listed in the meter's plan ({@code PowerMeters}); angles are degrees from straight up, clockwise.
     */
    /** The Look ids of the meters after the half-moon (PowerBar.LOOK_DIAL and LOOK_HALF are 7 and 8), in the order of POWER_LOOK_NAMES. */
    static final int POWER_LOOK_ZONED;
    static final int POWER_LOOK_VERTICAL;
    static final int POWER_LOOK_TWIN;
    static final int POWER_LOOK_DIGITAL;
    static final int POWER_LOOK_MINIMAL;
    static final int POWER_LOOK_SEGMENTED;
    static final int POWER_LOOK_SHIFT;
    static final int POWER_LOOK_SPLIT;
    static final int POWER_LOOK_ECO;
    static final int POWER_LOOK_RULER;
    static final int POWER_LOOK_RINGS;
    static final int POWER_LOOK_MATRIX;
    static final int POWER_LOOK_TAPE;
    static final int POWER_LOOK_GLOWRING;
    static final int POWER_LOOK_BLADE;
    static final int POWER_LOOK_CHEVRON;
    static final int POWER_LOOK_ORBIT;
    static final int POWER_LOOK_LADDER;
    static final int POWER_LOOK_DRUM;
    static final float[][] POWER_M_BOARD;
    static final float[] POWER_M_DIAL;
    static final float[] POWER_M_HALF;
    static final float[] POWER_M_ZONED;
    static final float[] POWER_M_VERTICAL;
    static final float[] POWER_M_TWIN;
    static final float[] POWER_M_DIGITAL;
    static final float[] POWER_M_MINIMAL;
    static final float[] POWER_M_SEGMENTED;
    static final float[] POWER_M_SHIFT;
    static final float[] POWER_M_SPLIT;
    static final float[] POWER_M_ECO;
    static final float[] POWER_M_RULER;
    static final float[] POWER_M_RINGS;
    static final float[] POWER_M_MATRIX;
    static final float[] POWER_M_TAPE;
    static final float[] POWER_M_LADDER;
    static final float[] POWER_M_DRUM;
    static final float[] POWER_M_GLOWRING;
    static final float[] POWER_M_BLADE;
    static final float[] POWER_M_CHEVRON;
    static final float[] POWER_M_ORBIT;
    static final double[][] POWER_M_ZONES;
    static final String[] POWER_M_SCALE;
    static final int[] POWER_M_CHANNEL_SHIFTS;
    static final int[] POWER_METER_BG;
    static final int POWER_M_AMBER;
    static final int POWER_M_ECO_GREEN;
    static final int POWER_M_WHITE;
    static final int POWER_M_TICKS;
    static final double POWER_M_ZERO_AT;
    /** The most ops a meter's plan may hold: a cost bound the tests hold every plan to. */
    static final int POWER_M_OPS_MAX;
    static final double POWER_M_MIN_DEG;
    static final double POWER_M_MIN_LEN;
    static final double POWER_M_EPS;
    static final double POWER_M_END_STEP_DEG;
    static final double POWER_M_END_LAP_DEG;
    static final double POWER_M_END_STEP_LEN;
    static final double POWER_M_END_LAP_LEN;
    static final int POWER_M_HALO_RINGS;
    static final double POWER_M_HALO_LAYER;
    static final double POWER_M_HALO_CORE;
    static final double POWER_M_HALO_CORE_R;
    static final float POWER_M_HALO_MIN_PX;
    static final double POWER_M_GLOW_BASE;
    static final double POWER_M_GLOW_GROW;
    static final double POWER_M_GLOW_MIN;
    static final float POWER_METER_GLOW_R;
    static final double POWER_M_MARKER_MIN;
    static final double POWER_M_CENTRE_GAP;
    static final double POWER_M_LEAD;
    static final float POWER_M_TICK_W;
    static final double POWER_M_TAPE_MINOR_MIN_PX;
    static final double POWER_M_TAPE_ALPHA_MIN;
    static final String POWER_M_TAPE_FIT;
    static final double POWER_M_TAPE_STEP;
    static final int POWER_M_TAPE_MAJOR;
    static final double POWER_M_ZONE_HIGH;
    static final double POWER_M_ZONE_WARN;
    static final double POWER_M_ZONE_TOP;
    static final double POWER_M_ECO_LIMIT;
    static final double POWER_M_ECO_MAX;
    static final double POWER_M_FULL_TURN;
    static final double POWER_M_HALF_TURN;
    static final double POWER_M_QUARTER;
    static final double POWER_M_QUARTER_3;
    static final String POWER_M_IDLE;
    static final String POWER_M_READY;
    static final String POWER_M_POWER_WORD;
    static final String POWER_M_CHARGE_WORD;
    static final String POWER_M_ECO_WORD;
    static final String POWER_M_MAX_WORD;
    static final String POWER_M_PERCENT;
    static final String POWER_M_PERCENT_WORD;
    static final String POWER_M_POWER_LABEL;
    static final String POWER_M_REGEN_LABEL;
    /** Glow while rising: it fades out over this many ms once the value holds or falls, reaches full strength at a rise of this many shares per second, and ignores a rise smaller than the epsilon; its strength slider (percent), and the glow the page's preview shows at rest. */
    static final long POWER_RISE_GLOW_MS;
    static final double POWER_RISE_FULL;
    static final double POWER_RISE_MIN;
    static final int POWER_RISE_KEEP;
    static final String POWER_METER_ONLY_NOTE;
    static final int POWER_RISE_STR_MIN;
    static final int POWER_RISE_STR_MAX;
    static final int POWER_RISE_STR_STEP;
    static final int POWER_RISE_STR_DEFAULT;
    static final double POWER_RISE_DEMO;
    /** The split circle's cut. */
    /** Show (power-meters M1, M9a): both sides, acceleration only or regeneration only; with one side its scale, zones and lights are the whole length from the start. */
    static final String[] POWER_SHOW_NAMES;
    static final String[] POWER_M_SCALE_ONE;
    static final double[][] POWER_M_ZONES_ACCEL;
    static final double[][] POWER_M_ZONES_REGEN;
    static final int POWER_M_SHIFT_ONE_WARN;
    static final int POWER_M_SHIFT_ONE_DANGER;
    static final float POWER_M_TWIN_ONE_CX;
    static final float POWER_M_RINGS_ONE_R;
    static final float POWER_M_RINGS_ONE_W;
    static final String[] POWER_CUT_NAMES;
    static final String POWER_END_ZONED_NOTE;
    /** Colour by level (power-bar D12): the choices, the default colour at full (an index of POWER_COLOURS: Red), where the acceleration reaches amber, the steps a colour is cut into (so a glow's gradient is rebuilt a few times over a rise, never per frame), and the regeneration's light blue. */
    static final String[] POWER_COLOUR_MODE_NAMES;
    static final int POWER_FULL_COLOUR_DEFAULT;
    static final double POWER_LEVEL_MID;
    static final double POWER_LEVEL_HIGH;
    static final double POWER_LEVEL_HIGH_SHARE;
    /** Share of the lower half spent in vivid blue before crossing to amber through a warm-white bridge so PWR never passes through green. */
    static final double POWER_BLUE_HOLD;
    static final int POWER_BLUE_MID;
    static final int POWER_BLUE_BRIDGE;
    static final int POWER_LEVEL_STEPS;
    /** Colour at full for the regeneration: its default, an index of POWER_COLOURS (Blue); and where the zone meters (zoned sweep, shift, eco) turn amber and red, as a share of the side, with both sides and with one: {warn both, danger both, warn one, danger one} in that order. */
    static final int POWER_FULL_REGEN_DEFAULT;
    static final double[][] POWER_ZONE_EDGES;
    /** Stand out on the map (power-bar D26): the glow's three black copies under every drawn part, each grown by this many dp ({@code POWER_HALO_GROW_DP}, widest first) at this alpha (day then night, widest first), the two outer ones moved down by the drop in dp, the glow's colour; the reference map tones the glow core must keep a part readable over (day then night: a light and a mid one); the least contrast of a mark or fill (3) and of a text (4.5) against the glow core; and how far the window is grown so the glow is never cut. The outline's width in dp and its two colours follow. */
    static final double[] POWER_HALO_GROW_DP;
    static final double[][] POWER_HALO_ALPHA;
    static final double POWER_HALO_DROP_DP;
    static final int POWER_HALO_COLOUR;
    static final int[][] POWER_MAP_TONES;
    static final double POWER_STAND_MARK_MIN;
    static final double POWER_STAND_TEXT_MIN;
    static final double POWER_HALO_MARGIN_DP;
    static final int POWER_STAND_CACHE;
    /** Stand out's Adjust rows (power-bar D26c, D26f): the glow strength in percent of D26a's alphas (range, step, default), and the outline choice: its names and indexes (Off, Where needed, Always) and the default. */
    static final int POWER_GLOW_MIN;
    static final int POWER_GLOW_MAX;
    static final int POWER_GLOW_STEP;
    static final int POWER_GLOW_DEFAULT;
    static final String[] POWER_OUTLINE_NAMES;
    static final int POWER_OUTLINE_OFF;
    static final int POWER_OUTLINE_NEEDED;
    static final int POWER_OUTLINE_ALWAYS;
    /** HSV vivid-blending constants {satEps, 60, 120, 180, 240, 300, 360, 6, 4} for level-based power bar colors. */
    static final double[] POWER_HSV;
    /** The text tone on the glow (power-bar D13d, D26a): the steps from the chosen colour to white, the white it blends toward, the cache size, and the WCAG constants. */
    static final int POWER_TEXT_STEPS;
    static final int POWER_TEXT_TARGET;
    static final int POWER_TEXT_CACHE;
    static final double[] POWER_WCAG;
    static final int POWER_STAND_OUTLINE_DP;
    static final int POWER_STAND_OUTLINE;
    /** The outline on a dark fill, and the relative luminance (0 to 1) at which a fill counts as light: a light fill gets the dark outline, a dark one the light outline (power-bar D13a); the gamma and weights that luminance is made with. */
    static final int POWER_STAND_OUTLINE_LIGHT;
    static final double POWER_STAND_LUM_SPLIT;
    static final double POWER_LUM_GAMMA;
    static final double[] POWER_LUM_WEIGHTS;
    /** The gap kept to a car box and to the route rows, in HUD pixels; a piece of a band shorter than this many band thicknesses is not drawn (D4). */
    static final int POWER_EDGE_GAP_PX;
    static final int POWER_EDGE_PIECE_MIN_THICKS;
    /** The gap between a signal band and the power band stacked inside it on the same edge, in HUD pixels (hud-edge-glow E7a, D10). */
    static final int POWER_EDGE_STACK_GAP_PX;
    /** How far a glow reaches past the band at reach 100 %: whole-edge brightness least and most (it deepens with the share), split, two edges. */
    static final int POWER_EDGE_DEPTH_MIN_PX;
    static final int POWER_EDGE_DEPTH_SPAN_PX;
    static final int POWER_EDGE_SPLIT_GLOW_PX;
    static final int POWER_EDGE_TWO_GLOW_PX;
    /** The gap at the centre of the split look and of the LED strip, in HUD pixels. */
    static final int POWER_EDGE_SPLIT_GAP_PX;
    static final int POWER_EDGE_LED_GAP_PX;
    /** The whole-edge look's alpha: the least, and what the share adds (proposal-03). */
    static final float POWER_EDGE_ALPHA_MIN;
    static final float POWER_EDGE_ALPHA_SPAN;
    /** The split and two-edge looks draw the glow of the filled part at this share of the band colour. */
    static final float POWER_EDGE_GLOW_ALPHA;
    /** The preview's demo: the whole run in ms, the loop in ms, the accelerator pedal's keys (time, share) and the window of the regen (D6a). */
    static final long POWER_DEMO_RUN_MS;
    static final long POWER_DEMO_LOOP_MS;
    static final double[][] POWER_DEMO_PEDAL;
    static final long[] POWER_DEMO_REGEN_MS;
    static final float HUD_OUTLINE_PX;
    static final String HUD_PREVIEW_TEXT;
    static final int HUD_WINDOW_FLAGS;
    static final int HUD_WINDOW_GRAVITY;
    /* the HUD visible area (S100 to S103): insets from each side of the 1440x480 display, in HUD pixels */
    static final int HUD_INSET_MIN;
    static final int HUD_INSET_MAX;
    static final int HUD_INSET_STEP;
    static final int HUD_INSET_LEFT;
    static final int HUD_INSET_TOP;
    static final int HUD_INSET_RIGHT;
    static final int HUD_INSET_BOTTOM;
    /** The area never gets smaller than this in either direction, so two big insets cannot cross. */
    static final int HUD_AREA_MIN_PX;
    /** The border lines shown while the area is adjusted (S103). */
    static final float HUD_GUIDE_PX;
    static final float HUD_GUIDE_CORNER_PX;
    static final float HUD_GUIDE_TEXT_PX;
    static final float HUD_GUIDE_LABEL_GAP_PX;
    /* the Layout page (S129b, S129d): the touch zone either side of a border line, its faint shade while dragged, the car graphics drawn faintly */
    static final int LAYOUT_SIDE_TOUCH_DP;
    /** How far inside its line a side of the area takes a touch (CP51); the outside reach is LAYOUT_SIDE_TOUCH_DP. */
    static final int LAYOUT_SIDE_TOUCH_IN_DP;
    static final float LAYOUT_ZONE_ALPHA;
    static final float LAYOUT_CAR_ALPHA;
    /** How much of the car layer's strength the items that only show with a route keep. */
    static final float LAYOUT_ROUTE_FADE;
    /**
     * The car's own HUD items per state (S157, S157a; reports/HUD car graphics positions.md), each as x, y, width, height in HUD pixels,
     * measured or estimated as that document says; never touchable. The states are Standard, Dynamic (no navigation) and Dynamic with
     * navigation. Row 0 of every state is the gear, row 1 of both Dynamic states is the car's environment box ("Car environment", opaque, it
     * hides our sign). The places and the Layout canvas both read these rows.
     */
    static final int HUD_CAR_STANDARD;
    static final int HUD_CAR_DYNAMIC;
    static final int HUD_CAR_DYNAMIC_NAV;
    static final int HUD_CAR_GEAR_ROW;
    /**
     * The car's cruise and lane-centre circles under the gear (L14; measured from the owner's grid photo of 16 Nov, plus or minus 8 px): their diameter, the
     * gap from the gear box's bottom to a circle's top, the gap between two shown together, their colour and the sample set speed in the cruise circle.
     */
    static final int HUD_CRUISE_DIAMETER_PX;
    static final int HUD_CRUISE_BELOW_GEAR_PX;
    static final int HUD_CRUISE_GAP_PX;
    static final int hudCruise;
    static final String HUD_CRUISE_SAMPLE;
    /** What the Layout page's "Show cruise circles" switch reads for 0, 1 and 2. */
    static final String[] HUD_CRUISE_CHOICES;
    static final int HUD_CAR_VIEW_ROW;
    /** The car picture's row (the Dynamic states' "Car icon" box): the plain outlined placeholder, and with the band the blockage (L8). */
    static final int HUD_CAR_ICON_ROW;
    /**
     * The car view's blocked band (L8, measured from the owner's photos, plus or minus 8 to 10 px): its thickness inside the car view row, as top, left, right,
     * bottom. The four rectangles it cuts from the row, and the car picture's row, are the blockage; the clear inside of the view is not.
     */
    static final int[] HUD_CAR_BAND;
    /** The state each HUD mode shows, in one place (L8a): {not navigating, navigating} per HudMode ordinal; Navigation uses the route layout until the owner says otherwise. */
    static final int[][] HUD_CAR_STATE;
    static final int[][][] HUD_CAR_ROWS;
    static final String[][] HUD_CAR_NAMES;
    /** What Standard also draws with a route: the turn arrow, street, minimap and arrival, shown dimmed on the Layout canvas. */
    static final int[][] HUD_CAR_ROUTE_ROWS;
    static final String[] HUD_CAR_ROUTE_NAMES;
    /** The shorter form of each name, tried when the full one does not fit its box; the same shape as the names (L1). */
    static final String[][] HUD_CAR_SHORT;
    static final String[] HUD_CAR_ROUTE_SHORT;
    /* the labels and drawings in the car boxes (L1): the least text, in dp at font 1.0 (it grows with the font scale), the gap, the car drawing and the live gear letter */
    static final float LAYOUT_BOX_TEXT_MIN_DP;
    static final float LAYOUT_LABEL_GAP_PX;
    /** The dash and the gap of the car boxes' outline (L3), in display pixels. */
    static final float LAYOUT_DASH_PX;
    static final float LAYOUT_DASH_GAP_PX;
    /**
     * The label of the car's blocked band (L4, L8) and the strength and line gap of its dimming and hatch. Our items keep out of the band and the
     * car picture while the Layout "Car blockage" switch is on.
     */
    static final String HUD_CAR_BLOCK_NAME;
    static final String HUD_CAR_BLOCK_SHORT;
    /** Rear-view white 2026 Zeekr 7X drawable drawn inside the HUD Layout "Car icon" box. */
    static final String HUD_CAR_ICON_RES;
    static final float HUD_CAR_ICON_PAD;
    static final float HUD_CAR_ICON_ASPECT;
    static final float LAYOUT_BLOCK_FILL_ALPHA;
    static final float LAYOUT_BLOCK_HATCH_ALPHA;
    /** B1 HUD Layout styling: warm amber keep-out band, precision corner brackets, and subtle AR lane guides. */
    static final int hudBlockAmber;
    static final float LAYOUT_BLOCK_EDGE_ALPHA;
    static final float LAYOUT_BLOCK_TEXT_ALPHA;
    static final float LAYOUT_BLOCK_RADIUS_PX;
    static final float LAYOUT_BOX_FILL_ALPHA;
    static final float LAYOUT_BRACKET_PX;
    static final float LAYOUT_BRACKET_MAX_SHARE;
    static final float LAYOUT_LANE_ALPHA;
    static final float[] LAYOUT_LANE_FRAC;
    static final float LAYOUT_HATCH_GAP_PX;
    /**
     * The new defaults of every HUD mode (L9, owner 14 Nov 2026), as the position pad shows them from the visible area's left and top: the power bar's
     * left/right and up/down, and the turn-signal arrows' distance from their own side and up/down. Stored values stay.
     */
    static final int POWER_HUD_DEFAULT_ACROSS;
    static final int POWER_HUD_DEFAULT_DOWN;
    /** The bar kind's default distance from the area's left in Dynamic (CP50), which has its own place. */
    static final int POWER_HUD_DEFAULT_ACROSS_DYNAMIC;
    /** The default places the Position card reads at Reset position (CP50), per mode in the order Standard, Dynamic, Navigation, each {left/right, up/down} in px: the sign counts from its ring, the sprint meter from its box. */
    static final int[][] HUD_SIGN_DEFAULT_AT;
    static final int[][] SPRINT_HUD_DEFAULT_AT;
    static final int HUD_ARROW_DEFAULT_INSET;
    static final int HUD_ARROW_DEFAULT_DOWN;
    /**
     * The Layout canvas's view (L8, designer-24 item 4): the visible area plus this margin each side, in a fixed aspect (its width and height at the
     * default area), the edge line, its corner brackets (dp) and corner labels (dp), what is outside the area (colour, strength, text).
     */
    static final int LAYOUT_VIEW_MARGIN_PX;
    static final int LAYOUT_VIEW_ASPECT_W;
    static final int LAYOUT_VIEW_ASPECT_H;
    static final float LAYOUT_EDGE_LINE_DP;
    static final float LAYOUT_EDGE_CORNER_DP;
    /** The corner brackets' stroke in dp, the share of a ghost's shorter side its tag takes, and a full turn in radians (the ghost sign's dashes). */
    static final float LAYOUT_EDGE_BRACKET_DP;
    static final float LAYOUT_GHOST_TAG_SHARE;
    static final float LAYOUT_FULL_TURN;
    static final float LAYOUT_EDGE_LABEL_DP;
    static final float LAYOUT_OUTSIDE_ALPHA;
    static final String LAYOUT_OUTSIDE_TEXT;
    /** The ghosts of "Show other modes" (L8, item 5): one colour per HUD mode (Standard, Dynamic, Navigation), strength, dash and gap in HUD pixels, and the tags. */
    static final int[] LAYOUT_GHOST_COLOURS;
    static final String[] LAYOUT_GHOST_TAGS;
    static final float LAYOUT_GHOST_ALPHA;
    static final float LAYOUT_GHOST_DASH_PX;
    static final float LAYOUT_GHOST_GAP_PX;
    static final float LAYOUT_GHOST_STROKE_PX;
    /** The part of the display outside the visible area, shaded on the Layout canvas. */
    static final int hudOutside;
    /** The fixed "HUD visible area" border of the Layout canvas (L10): the measured default area, drawn apart from the adjustable yellow border; colour and label. */
    static final int hudVisible;
    static final String LAYOUT_VISIBLE_TEXT;
    /** The small note on the Standard chip (L10): Standard is the car's "Dynamic view off" HUD, which has no car view band. */
    static final String LAYOUT_STANDARD_NOTE;
    /** The note's size in sp (scaled like the chip text), the room it takes at the chip's bottom in dp, and where it sits (bottom, centred): L11b 4. */
    static final int LAYOUT_STANDARD_NOTE_SP;
    static final int LAYOUT_STANDARD_NOTE_DP;
    static final int LAYOUT_STANDARD_NOTE_GRAVITY;
    /** Uniform tall height (dp) for all three HUD mode buttons so "Dynamic view off" fits cleanly inside Standard. */
    static final int LAYOUT_MODE_BTN_H_DP;
    static final int LAYOUT_STANDARD_NOTE_PAD_DP;
    /** Compact vertical element-switcher column beside the Position pad on HUD Layout (dp). */
    static final int LAYOUT_MOVE_COL_W_DP;
    static final int LAYOUT_MOVE_BTN_H_DP;
    static final int LAYOUT_MOVE_GAP_DP;
    /** The gear letter: its largest size, the share of the box height and of the box width a glyph takes, its strength, and what it shows when the gear is not known. */
    static final float LAYOUT_GEAR_LETTER_PX;
    static final float LAYOUT_LETTER_H;
    static final float LAYOUT_LETTER_W;
    static final float LAYOUT_LETTER_ALPHA;
    static final String HUD_GEAR_UNKNOWN;
    /* the screen check (S70, S101, S104): sizes in display pixels, text in dp or px as named */
    static final int SCREEN_CHECK_MATCH;
    static final int SCREEN_CHECK_FLAGS;
    static final float SCREEN_CHECK_ALPHA;
    static final float SCREEN_CHECK_TEXT_DP;
    static final float SCREEN_CHECK_OUTLINE_PX;
    /** The three modes of the check, in the order the button goes through them. */
    static final String[] SCREEN_CHECK_MODES;
    /** Rulers: how far in they reach, the tick spacing, every how many ticks one is long and numbered, and the sizes. */
    static final int RULER_REACH_PX;
    static final int RULER_TICK_PX;
    static final int RULER_LONG_EVERY;
    static final float RULER_TICK_LEN_PX;
    static final float RULER_LONG_LEN_PX;
    static final float RULER_STROKE_PX;
    static final float RULER_NUMBER_GAP_PX;
    /** Where along a side its ruler sits, as a share of that side's length: left, right, top, bottom. */
    static final float[] RULER_AT;
    static final String RULER_LETTERS;
    static final int[] RULER_COLOURS;
    /** The percentage grid: a line every this many percent, its colour and width, and where its labels sit. */
    static final int GRID_PCT;
    static final int GRID_COLOUR;
    static final float GRID_STROKE_PX;
    static final float GRID_LABEL_X_AT;
    static final float GRID_LABEL_Y_AT;
    /** Grid and centre text as a share of the ruler text size. */
    static final float GRID_TEXT_SCALE;
    /** The matrix: cell size, two tones, the line colours, every how many lines one is bright, and the two label sizes. */
    /** The letters that name the matrix columns: A to Z, then AA, AB and on. */
    static final String MATRIX_LETTERS;
    static final int MATRIX_CELL_PX;
    static final int[] MATRIX_TONES;
    static final int MATRIX_LINE_COLOUR;
    static final int MATRIX_MAJOR_COLOUR;
    static final int MATRIX_MAJOR_EVERY;
    static final float MATRIX_LINE_PX;
    static final float MATRIX_MAJOR_PX;
    static final float MATRIX_NAME_PX;
    static final float MATRIX_COORD_PX;
    /** Car graphics (S130): marker size, grid spacing, labelled-line spacing, colours (violet: the car uses none), sizes, steps. */
    static final int CAR_GFX_MARKER_PX;
    static final int CAR_GFX_GRID_PX;
    static final int CAR_GFX_LABEL_EVERY_PX;
    /** The fine look (S156): a line every 5 px, a stronger one every 25 px, a label every 50 px. */
    static final int CAR_GFX_FINE_GRID_PX;
    static final int CAR_GFX_FINE_STRONG_EVERY_PX;
    static final int CAR_GFX_FINE_LABEL_EVERY_PX;
    static final int CAR_GFX_COLOUR;
    static final int CAR_GFX_GRID_COLOUR;
    static final int CAR_GFX_MAJOR_COLOUR;
    static final float CAR_GFX_LINE_PX;
    static final float CAR_GFX_MAJOR_PX;
    static final float CAR_GFX_MARKER_STROKE_PX;
    static final float CAR_GFX_TEXT_PX;
    static final float CAR_GFX_GAP_PX;
    /** The one line a screen check shows on the home card after the car moved and stopped it (L13). */
    static final String CHECK_STOPPED_NOTE;
    static final String CAR_GFX_INSTRUCTION;
    static final int SCREEN_CHECK_OUTLINE;
    static final int SCREEN_CHECK_INK;
    /** The HUD colours never change with day or night (S54 item 5). Black shows as see-through on the HUD. */
    static final int hudBg;
    static final int hudFace;
    static final int hudInk;
    static final int hudRed;
    static final int hudMark;
    /** The turn-signal arrows on the HUD, lit (hud-signals D3): the night green of the state colour. */
    static final int hudSignal;
    /** The turn-signal arrow's fill: the green of the 7X cluster's own indicator, sampled from the owner's photo (hud-edge-glow D8, D8a). */
    static final int SIGNAL_CAR_GREEN;
    /* hud-signals-b1 (hud-edge-glow D4, D4a, D7, D9, D10): the turn-signal looks, their sliders and the timings; every number of the edge looks is here */
    static final String[] SIGNAL_LOOK_NAMES;
    /** Display order of looks in the Look card: Arrow with halo sits beside Arrow while stored IDs stay unchanged. */
    static final int[] SIGNAL_LOOK_ORDER;
    static final String[] SIGNAL_COLOUR_NAMES;
    /** Car green (the default), amber, white and blue, opaque; the strength and the glow scale the alpha when drawn. */
    static final int[] SIGNAL_COLOURS;
    static final int SIGNAL_STRENGTH_MIN;
    static final int SIGNAL_STRENGTH_MAX;
    static final int SIGNAL_STRENGTH_DEF;
    static final int SIGNAL_REACH_MIN;
    static final int SIGNAL_REACH_MAX;
    static final int SIGNAL_REACH_DEF;
    static final int SIGNAL_BAND_MIN;
    static final int SIGNAL_BAND_MAX;
    static final int SIGNAL_BAND_DEF;
    static final int SIGNAL_ARROW_MIN;
    static final int SIGNAL_ARROW_MAX;
    /** The arrow's size when none is stored (7 Dec list f): fixed, in HUD pixels, whatever the sign's size. */
    static final int SIGNAL_ARROW_DEFAULT_W;
    static final int SIGNAL_ARROW_DEFAULT_H;
    /** The shape ids no longer offered (7 Dec list f): Current arrow and Curved turn arrow; a stored one is drawn as Car style. */
    static final int[] SIGNAL_SHAPE_GONE;
    static final int SIGNAL_LEN_MIN;
    static final int SIGNAL_LEN_DEF;
    static final int SIGNAL_SWEEP_LEN_DEF;
    /** A band's position is stored in thousandths of its edge, from the edge's centre: -500 to +500. */
    static final int SIGNAL_POS_RANGE;
    static final int SIGNAL_POS_STEP;
    static final int SIGNAL_GAP_PX;
    static final int SIGNAL_MIN_LIT_PX;
    static final long SIGNAL_SWEEP_RUN_MS;
    static final int SIGNAL_SWEEP_TAIL_PCT;
    static final int SIGNAL_PREVIEW_HEAD_PCT;
    /** What a look's glow reaches at Reach 100 %, in HUD pixels: soft glow, sweep head, corner glow, arrow halo, neon line, chevron march. */
    static final int SIGNAL_REACH_SOFT_PX;
    static final int SIGNAL_REACH_SWEEP_PX;
    static final int SIGNAL_REACH_CORNER_PX;
    static final int SIGNAL_REACH_HALO_PX;
    static final int SIGNAL_REACH_NEON_PX;
    static final int SIGNAL_REACH_MARCH_PX;
    static final float SIGNAL_NEON_GLOW_PX;
    static final float SIGNAL_SWEEP_HEAD_BAND;
    static final float SIGNAL_TAIL_GLOW_BAND;
    static final int SIGNAL_MARCH_PITCH_PX;
    static final int SIGNAL_MARCH_SIZE_PX;
    static final int SIGNAL_MARCH_INSET_PX;
    /** The march (7 Dec list g): chevrons across each row, pointing outward and lit in turn from the inner one to the outer; how many, and the pitch between them in HUD pixels. */
    static final int SIGNAL_MARCH_COLS;
    static final int SIGNAL_MARCH_COL_PX;
    static final int SIGNAL_MARCH_LINE_PCT;
    static final float SIGNAL_MARCH_LINE_MIN_PX;
    static final long SIGNAL_MARCH_PERIOD_MS;
    /** The glow's alpha stops: the soft glow's three steps and where they sit past the band, the sweep tail's, and the head's. */
    static final float[] SIGNAL_SOFT_ALPHA;
    static final float[] SIGNAL_SOFT_AT;
    static final float[] SIGNAL_TAIL_ALPHA;
    static final float[] SIGNAL_TAIL_GLOW_ALPHA;
    static final float[] SIGNAL_TAIL_AT;
    static final float[] SIGNAL_HEAD_ALPHA;
    static final float[] SIGNAL_HEAD_AT;
    static final float SIGNAL_CORNER_ALPHA;
    static final float SIGNAL_CORNER_MID_ALPHA;
    static final float SIGNAL_CORNER_MID_AT;
    static final float SIGNAL_CORNER_ARM;
    static final float SIGNAL_NEON_ALPHA;
    static final float SIGNAL_NEON_GLOW_ALPHA;
    static final float SIGNAL_HALO_ALPHA;
    /** Above this strength a glow is drawn twice (the proposal's added passes). */
    static final int SIGNAL_PASS_AT_PCT;
    static final int RGB_MASK;
    static final int SIGNAL_RIGHT;
    /** The demo of the Turn signals page: how long it runs and when each part of it starts, in milliseconds from its start. */
    static final long SIGNAL_DEMO_MS;
    static final long[] SIGNAL_DEMO_AT;
    /** The sweep edge's names and the sliders' unit. */
    static final String[] SIGNAL_EDGE_NAMES;
    static final String SIGNAL_NOTE_FALLBACK;
    static final String SIGNAL_NOTE_NO_GLOW;
    static final int SIGNAL_PREVIEW_H_DP;
    static final int PAGE_TURN;
    static final int SIGNAL_ALPHA_SHIFT;
    /** A dark moment between the demo's right-only part and its hazard part, so both sides turn on together and stay in phase. */
    static final long SIGNAL_DEMO_GAP_MS;
    /** A chevron's rise and fall as a share of its size. */
    static final float SIGNAL_MARCH_RISE;
    /** What a side that is not lit is given for its time since it turned on. */
    static final long SIGNAL_DARK;
    /** A band position is stored in thousandths of its edge. */
    static final int SIGNAL_PERMILLE;
    /** The arrow shapes (D2, D8): Car style's id, the order the page lists them in (Car style first), their names, and for ids 1 to 12 the kind, line width, path commands and unit-box points. */
    static final int SIGNAL_SHAPE_CAR;
    static final int[] SIGNAL_SHAPE_ORDER;
    static final String[] SIGNAL_SHAPE_NAMES;
    static final int[] SIGNAL_SHAPE_KIND;
    static final float[] SIGNAL_SHAPE_LW;
    static final int[][] SIGNAL_SHAPE_CMD;
    static final float[][] SIGNAL_SHAPE_PTS;
    static final int SIGNAL_DIM_ROWS;
    static final float SIGNAL_DIM_ALPHA;
    static final String SIGNAL_PREVIEW_LABEL;
    static final String SIGNAL_LINK_LABEL;
    static final int hudAmber;
    /** The border lines of the HUD visible area while it is adjusted (S103). */
    static final int hudGuide;
    /** The "edited" mark under the number of a corrected limit (A7). */
    static final int hudEdited;

    /* the corrections map (A7, S66): stroke widths in dp, colours per limit group */
    static final int MAP_BUCKETS;
    static final float MAP_LINE_DP;
    static final float MAP_EDITED_DP;
    static final float MAP_SELECTED_DP;
    /** The most road segments one frame of the map draws; a wide view uses a coarser level to stay under it. */
    static final int MAP_MAX_SEGMENTS;
    /** How many stretches a tap lists, and how many rows of the edits list are shown before it scrolls. */
    static final int MAP_CANDIDATES;
    /** How far from a finger a road still counts on the map, dp: half of a 76 dp target. */
    static final float MAP_HIT_RADIUS_DP;
    /** One press of a zoom button. */
    static final float MAP_ZOOM_STEP;
    /* map-ui (ui-audit D-D, U6): you-are-here dot, legend, steppers, quick chips, the map's least height */
    /** The you-are-here dot's radius and its halo's radius, dp. */
    static final float MAP_ME_DP;
    static final float MAP_ME_HALO_DP;
    static final int MAP_ME_HALO_ALPHA_PCT;
    /** Approximate / estimated car location glow circle on the map editor when underground or without live GPS. */
    static final float MAP_ME_APPROX_MIN_DP;
    static final float MAP_ME_APPROX_MAX_DP;
    static final double MAP_ME_APPROX_DEFAULT_M;
    static final float MAP_ME_APPROX_OUTER_SCALE;
    static final float MAP_ME_APPROX_RING_DP;
    static final float MAP_ME_DOT_RING_DP;
    static final int MAP_ME_APPROX_AURA_ALPHA_PCT;
    static final int MAP_ME_APPROX_FILL_ALPHA_PCT;
    static final int MAP_ME_APPROX_RING_ALPHA_PCT;
    static final long LAST_LOC_SAVE_MS;
    static final double LAST_LOC_MIN_M;
    static final double EARTH_RADIUS_M;
    /** Speed-camera markers on the map editor: dot, contrast ring, facing arrow, selection halo, hit radius and road-side snap distance. */
    static final float MAP_CAM_DOT_DP;
    static final float MAP_CAM_RING_DP;
    static final float MAP_CAM_ARROW_DP;
    static final float MAP_CAM_HEAD_DP;
    static final float MAP_CAM_STROKE_DP;
    static final float MAP_CAM_PICK_HALO_DP;
    static final float MAP_CAM_PICK_ARROW_DP;
    static final float MAP_CAM_HIT_DP;
    static final float MAP_CAM_ROAD_SNAP_M;
    /** Half-width in metres of the initial auto-zoom box around the car when opening the map editor. */
    static final double MAP_OPEN_ME_RADIUS_M;
    static final int MAP_CAM_MUTED_ALPHA_PCT;
    static final float MAP_CAM_HEAD_DEG;
    static final int MAP_CAM_HALF_TURN;
    static final int MAP_CAM_FULL_TURN;
    static final double MAP_CAM_MICRO;
    static final int[] MAP_CAM_TYPES;
    static final String[] MAP_CAM_COMPASS;
    /** Legend swatch side, dp. */
    static final int MAP_SWATCH_DP;
    /** The value between the editor's minus and plus buttons (sp). */
    static final int MAP_VALUE_SP;
    /** The quick limit chips of the editor, km/h; each is a valid EditStore limit. */
    static final int[] MAP_QUICK_LIMITS;
    /** A position fix older than this is not shown (ms), and how often the age is checked. */
    static final long LOCATION_FRESH_MS;
    static final long LOCATION_CHECK_MS;

    /* map redesign B2 (M1, M5, U9): Option A layout, the country background, the grey layer, the Coverage view and the sheet's auto-pan; one block */
    /** The top row's height, a control's visible size and its touch target, dp: the target is the visible size and an invisible pad on each side. */
    static final int MAP_TOP_ROW_DP;
    static final int MAP_VISUAL_DP;
    static final int MAP_TARGET_DP;
    static final int MAP_PILL_W_DP;
    static final int MAP_PILL_H_DP;
    static final int MAP_PILL_ICON_DP;
    static final int MAP_PILL_SYMBOL_SP;
    static final float[] MAP_GPS_ARROW_PTS;
    /** A quick chip looks this high (dp) and is touched at MAP_TARGET_DP. */
    static final int MAP_CHIP_DP;
    /** The editor sheet's width, and the gap between the map's edge, the pill, the sheet and the legend card, dp. */
    /** A map read that ran out of memory is tried again no sooner than this. */
    static final long MAP_READ_AGAIN_MS;
    /** A character's usual width as a percent of its text size, for the Maps page's widths (R68 1). */
    static final int MAPS_CHAR_PCT;
    /** After the built-in map is turned off or on, how long that button ignores taps (R68 7). */
    static final long MAPS_TOGGLE_GUARD_MS;
    /** The width of the words that stand right of a map that needs a newer app. */
    static final int MAPS_SIDE_TEXT_DP;
    static final int MAP_SHEET_W_DP;
    /** The sheet's inner padding, and the least width of its Save, Next road and Remove buttons, dp. */
    static final int MAP_SHEET_PAD_DP;
    static final int MAP_ACTION_MIN_W_DP;
    static final int MAP_OVERLAY_GAP_DP;
    /** The least width of one segment of the Map / Edits / Search control, dp; and the text size of the map page's buttons, sp. */
    static final int MAP_SEGMENT_MIN_W_DP;
    static final int MAP_BUTTON_SP;
    /** The quick chips of the sheet sit in this many columns. */
    static final int MAP_CHIP_COLUMNS;
    /** The sheet's auto-pan: how long it takes (ms) and the room it leaves round the road (dp). */
    static final int MAP_PAN_MS;
    static final int MAP_PAN_MARGIN_DP;
    /** The untagged lines (the grey layer) are drawn at this many metres to the pixel and closer, and in the Coverage view at every zoom; their width, dp. */
    static final float MAP_GREY_BELOW_M_PER_PX;
    static final float MAP_GREY_LINE_DP;
    /** Segment budgets of one frame, one for each layer, so no layer takes another's room: the tagged roads keep MAP_MAX_SEGMENTS. */
    static final int MAP_MAX_GREY_SEGMENTS;
    static final int MAP_MAX_BACKGROUND_SEGMENTS;
    /** The country background: the fine tier is drawn at this many metres to the pixel and closer; coastline and border widths, dp. */
    static final float MAP_FINE_BELOW_M_PER_PX;
    static final float MAP_COAST_DP;
    static final float MAP_BORDER_DP;
    /** Place and landmark names: text size (sp), the most names a frame draws, and the metres to the pixel they show at (cities, towns, landmarks). */
    static final int MAP_PLACE_SP;
    static final int MAP_MAX_NAMES;
    static final float MAP_CITY_BELOW_M_PER_PX;
    static final float MAP_TOWN_BELOW_M_PER_PX;
    static final float MAP_LANDMARK_BELOW_M_PER_PX;
    /** The fixed list of well-known places (M12) shows from this many metres to the pixel, where about fifteen names do not crowd. */
    static final float MAP_LANDMARK_LIST_BELOW_M_PER_PX;
    /** A landmark mark's radius, dp. Checkpoints of one name within this many metres are one mark. */
    static final float MAP_LANDMARK_DP;
    static final int MAP_LANDMARK_MERGE_M;
    /** The coastline and the border only need this much contrast against the land and the sea (they are quiet lines); a road colour needs CONTROL_CONTRAST_MIN. */
    static final double MAP_BG_LINE_CONTRAST_MIN;
    /** The legend card: its opacity over the map (0 to 255) and its swatch corner, dp. */
    static final int MAP_LEGEND_ALPHA;
    static final int MAP_SWATCH_RADIUS_DP;

    /* UI step 4 (S173, ideas 6 and 9): the HUD nudge bar and the slider's detents, bubble and ticks */
    /* The common position control (fine-position F1 to F3): an arrow held this long steps POS_ACCEL1_STEP, then POS_ACCEL2_STEP, units per repeat (the repeat is HOLD_REPEAT) */
    static final long POS_ACCEL1_MS;
    static final int POS_ACCEL1_STEP;
    static final long POS_ACCEL2_MS;
    static final int POS_ACCEL2_STEP;
    /** The pad: an arrow's side and the gap between cells, the gap between the pad and the Down column, the Down column's width (wider at a larger text size), dp. */
    static final int POS_ARROW_DP;
    static final int POS_GAP_DP;
    static final int POS_COL_GAP_DP;
    static final int POS_DOWN_COL_DP;
    static final int POS_DOWN_COL_BIG_DP;
    /** The label line's height at the text size 1, the Across slider's row, the gap above the pad, the side panel's least width, dp. */
    static final int POS_LABEL_DP;
    /** The extra height of the pad's label row for the default line under each readout (dp, U24b). */
    static final int POS_DEFAULT_LINE_DP;
    static final int POS_SLIDER_DP;
    static final int POS_ROW_GAP_DP;
    static final int POS_SIDE_MIN_DP;
    /** A pressed arrow's face: this share (percent) of the accent over the raised face, and its ring, dp. */
    static final int POS_PRESS_PCT;
    static final int POS_RING_DP;
    /** The size of the glyph of what moves, in the pad's centre, and of the Screen page's preview tile's bar edge, dp. */
    static final int POS_GLYPH_DP;
    /** The dash and gap of the partner arrow's outline on the Layout canvas, in HUD pixels. */
    static final int POS_DASH_PX;
    /** A drag lands on a detent within this many thousandths of the slider's range (the mockup's share 0.02). */
    static final int SLIDER_DETENT_PERMILLE;
    static final int PERMILLE_WHOLE;
    /** The thumb while a finger is down, the value bubble above it, and the bubble's wait after the lift, dp and ms. */
    static final int SLIDER_THUMB_HELD_DP;
    static final int SLIDER_BUBBLE_W_DP;
    static final int SLIDER_BUBBLE_H_DP;
    static final int SLIDER_BUBBLE_GAP_DP;
    static final long BUBBLE_HIDE_MS;
    /** A detent's tick: width, height, the gap under the track, the extra row height for its labels (dp), and the label size (sp). */
    static final int SLIDER_TICK_W_DP;
    static final int SLIDER_TICK_H_DP;
    static final int SLIDER_TICK_GAP_DP;
    static final int SLIDER_TICK_ROOM_DP;
    /** The default mark of every slider: a notch across the track at the setting's default, its width and its whole height (dp). */
    static final int SLIDER_DEFAULT_W_DP;
    static final int SLIDER_DEFAULT_H_DP;
    /** The default mark's outline in page ink (dp), and the size of the "Default N" line under a slider's value, percent of the value's text (U24b). */
    static final int SLIDER_DEFAULT_OUTLINE_DP;
    static final int SLIDER_DEFAULT_LINE_PCT;
    /** The span flag of the styled default line: Spanned.SPAN_EXCLUSIVE_EXCLUSIVE. */
    static final int SPAN_EXCLUSIVE;
    /** How much page ink the default mark takes into the accent, percent (U24). */
    static final int SLIDER_DEFAULT_INK_PCT;
    static final int TEXT_TICK_SP;
    /** Detent labels show when a slider has no more than this many. */
    static final int SLIDER_TICK_LABELS_MAX;
    /** The nudge arrows on the 24 grid as polylines of x, y pairs: left, right, up, down (the mockup's l, r, u, d). */
    static final float[][] ICON_ARROWS;
    /** The circular reset arrow on the 24 grid: ring polyline and arrowhead polyline. */
    static final float[] ICON_RESET_RING;
    static final float[] ICON_RESET_HEAD;
    /* UI step 7 (DECISIONS S118, S118a, S124 ideas 15 to 18, S174, S184, S185): the hub, the feature list, the running-now strip and the logo */
    /** The hub header's least height, a card's least width (whatever the text size), the most cards across, a card's padding, and the rows the tall card spans when the columns are all across (D-B, B3). */
    static final int HUB_HEADER_H_DP;
    static final int HUB_CARD_MIN_DP;
    static final int HUB_COLUMNS_MAX;
    static final int HUB_CARD_PAD_DP;
    static final int HUB_TALL_ROWS;
    /** A strip chip's height, and the feature list's width over Settings. */
    static final int STRIP_H_DP;
    /** How many of this app's running services the hub asks for when it looks for the watch. */
    static final int SERVICES_LISTED_MAX;
    static final int FEATURE_POP_W_DP;
    /** The logo's tile on the hub header and on About, the faint mark's height (percent of the window), inset and opacity (percent) by day and by night. */
    static final int LOGO_HEADER_DP;
    static final int LOGO_ABOUT_DP;
    static final int LOGO_FAINT_SHARE_PCT;
    static final int NAV_DIVIDER_DP;
    static final int LOGO_FAINT_ALPHA_DAY_PCT;
    static final int LOGO_FAINT_ALPHA_NIGHT_PCT;
    /** The icon's 1024 unit tile, where its two bars sit on it, and the bars' own box (the mark is 612 by 498 units, LG5). */
    static final int LOGO_TILE_UNITS;
    static final int LOGO_MARK_X;
    static final int LOGO_MARK_Y;
    static final int LOGO_MARK_W;
    static final int LOGO_MARK_H;
    /** The top bar logo's height as percent of the title's cap height (LG5). */
    static final int LOGO_BARE_CAP_PCT;
    /**
     * The Settings UI size trial (ui-audit U21): five sizes, each a factor in percent of today's sizes and a flag for the larger header (title, tabs and tab
     * height of the designer-20 header). Stored by name under UI_SIZE_KEY; a missing or unknown name is UI_SIZE_DEFAULT. UI_SIZE_FRAME is the size of a
     * screen that is not scaled (the setup, What's new, every other screen): 100 percent, today's header.
     */
    static final String UI_SIZE_KEY;
    static final String[] UI_SIZE_NAMES;
    static final int[] UI_SIZE_PCT;
    static final boolean[] UI_SIZE_BIG;
    static final int UI_SIZE_DEFAULT;
    static final int UI_SIZE_FRAME;
    static final String UI_SIZE_LABEL;
    static final String UI_SIZE_NOTE;
    /** The larger header's title and tab text and tab height at 100 percent (designer-20 "Header and tabs type"). */
    static final int SETTINGS_TITLE_SP;
    static final int SETTINGS_TAB_SP;
    static final int SETTINGS_TAB_H_DP;
    /** The gap under the header, the rule under the tabs, and the menu's pitch limit, gutter and the open item's fill limit (designer-20 "Spacing tokens"). */
    static final int SETTINGS_BODY_GAP_DP;
    /** The open tab's fill (U22): the accent, solid for TAB_FADE_HOLD_PCT of its height, then fading to the page colour at its bottom edge; the centred label lies partly over the fade (U30); its contrast at the middle and bottom is pinned in UiSizeTests. */
    static final int TAB_FADE_HOLD_PCT;
    /** The feature tab's label: centred, pushed down by this much at the top (dp at 100 percent), and a line as tall as this share of the text size (U30: back where it was before U29); where its bottom lies is UiSize.labelBottomPct, partly over the fade. */
    static final int TAB_LABEL_PAD_TOP_DP;
    static final int TAB_LABEL_LINE_PCT;
    static final int NAV_ROW_MAX_DP;
    static final int NAV_GUTTER_DP;
    /** A header that does not fit gives the title up first, then narrows the tab padding to this (at 100 percent). */
    static final int TAB_PAD_NARROW_DP;
    /** The least gap kept between the title and the first tab when the header is fitted (dp at 100 percent). */
    static final int HEADER_SPARE_DP;
    /** A setting row's switch stays beside its label down to a column this wide (at 100 percent): the label's least, the switch and the gap. */
    static final int SWITCH_BESIDE_MIN_DP;
    /** The top of the preview column (dp at 100 percent), so "Live preview" lines up with the page's first line. */
    static final int PREVIEW_TOP_DP;
    /** The top and bottom bar as x, y corners in mark units. */
    static final float[] LOGO_TOP_BAR;
    static final float[] LOGO_BOTTOM_BAR;
    /** The feature icons on the 24 unit grid (idea 15, 16; power bar and turn signals, D-B): lines as x1, y1, x2, y2; a circle as x, y, radius; a rounded box as x, y, width, height, radius. Per kind, empty for none. */
    static final float[][][] ICON_FEATURE_LINES;
    static final float[][] ICON_FEATURE_CIRCLE;
    static final float[][] ICON_FEATURE_BOX;

    /* colours, changed by apply() when the car switches between day and night */
    static boolean night;
    /** Zker Hub brand tokens (researcher-68, theme.ts). The pages, the rail and every control read these. */
    static int pageBg;
    static int surface;
    /** The built-in map's card on the Maps page: a light blue over the card colour, and the edge its buttons have on it (R68 3). */
    static int bundledTint;
    static int bundledEdge;
    static int raised;
    static int line;
    /** The folder border and the two tab fills (S114): the border is 3:1 or better on the panel and the page. */
    static int folderLine;
    static int tabChosen;
    static int tabRest;
    /** The empty slider track and the off switch: 3:1 or better on the card and the page. */
    static int control;
    static int accent;
    /** The default mark of a slider (U24): the accent mixed with the page ink, so it is its own colour, apart from the detent ticks and the track; 3:1 on the card and the page. */
    static int sliderDefault;
    static int onAccent;
    static int stateOk;
    /** The logo's flat tile and two bars: the icon's own colours in both themes (S184, LG7); the faint mark's colour (S118a, bars only). */
    static int logoTile;
    /** The bare Z in the Settings top bar (LG5, pair P1): its two bars, by day and by night. */
    static int logoBareTop;
    static int logoBareBottom;
    static int logoTop;
    static int logoBottom;
    static int logoFaint;
    static int railBg;
    /** The chevron and the halo round it: the sign part has no background, so the chevron brings its own contrast (S94). */
    static int chevronInk;
    static int chevronHalo;
    /** The glow strength now in use, 0 to 100 (S97); the signs read it when they are styled. */
    static int glowPct;
    static int railInk;
    static int railMuted;
    static int signFace;
    /** The rail's sign face: white by day, dimmed at night so it is not the brightest thing in the cabin. The HUD never uses it (S54). */
    static int railSignFace;
    static int signInk;
    static int signRed;
    static int amber;
    /** The amber that is dark enough to read as text on the rail by day (S85). */
    static int warnInk;
    static int osmGreen;
    static int carPurple;
    /** Distinct Battery % series colour on the charging chart (Zker Hub purple, separate from Power cyan). */
    static int chargePct;
    static int buttonBg;
    static int buttonInk;
    static int pageInk;
    static int pageMuted;
    /** The number of an inverted sign: white on the red disc, by day and by night. */
    static int invertedInk;
    static int signEdited;
    /** The corrections map: background, one line colour per limit group (no tag, 30 and below, 40 ... 90 and above), the owner's edits, the selection and its text. */
    static int mapBg;
    static int[] mapLines = new int[8];
    static int mapEdited;
    static int mapSelected;
    /** The you-are-here dot and its halo: a colour none of the eight limit groups, the edits or the selection has. */
    static int mapMe;
    static int mapMeHalo;
    static int mapMeApproxAura;
    static int mapMeApproxFill;
    static int mapMeApproxRing;
    static int mapNote;
    /** The country background (map redesign M3a): land, sea, coastline, border and the place and landmark text, day and night; and the Coverage view's two line colours (tagged, no tag), neither a limit-group colour. */
    static int mapLand;
    static int mapSea;
    static int mapCoast;
    static int mapBorder;
    static int mapPlace;
    /** The legend card's fill: the surface colour at MAP_LEGEND_ALPHA. */
    static int mapLegendBg;
    static int mapCoverTagged;
    static int mapCoverUntagged;
    /** The seven edge colours for the current day or night. */
    static int[] edge = new int[7];

    /** Sprint timing (SP1-SP12, designer-01 section 2). Arming: good reads at 0 (standing) or below the start (rolling), a gear this fresh. */
    static final long SPRINT_ARM_STANDING_MS;
    static final long SPRINT_ARM_ROLLING_MS;
    static final double SPRINT_ROLL_BELOW_KMH;
    static final long SPRINT_GEAR_FRESH_MS;
    /** An armed sprint with no move rests after this long. */
    static final long SPRINT_REST_MS;
    /** Ends without a result: creep (back to 0 before this speed), not a launch (this speed within this time), a drop under the peak, no new peak, failed reads, non-D gear reads, too long. */
    static final double SPRINT_CREEP_KMH;
    static final double SPRINT_LAUNCH_KMH;
    static final long SPRINT_LAUNCH_MS;
    static final double SPRINT_DROP_KMH;
    static final long SPRINT_NO_PEAK_MS;
    static final int SPRINT_FAIL_READS;
    static final long SPRINT_FAIL_MS;
    static final int SPRINT_GEAR_READS;
    static final long SPRINT_MAX_MS;
    /** The car's update gap U is at least this (T5, until SP-Q1 measures it); the percentiles for U (edge gaps) and s (read gaps). */
    static final double SPRINT_U_FLOOR_MS;
    static final int SPRINT_U_PCT;
    static final int SPRINT_S_PCT;
    /** Digits of a result (T8): two decimals up to this accuracy, one up to the next, else whole seconds. */
    static final long SPRINT_DECIMAL_BASE;
    static final double SPRINT_TWO_DEC_MAX_MS;
    static final double SPRINT_ONE_DEC_MAX_MS;
    /** Splits: the steps Auto chooses from, the most rows it allows, and the two fixed steps. */
    static final int[] SPRINT_SPLIT_STEPS;
    static final int SPRINT_SPLIT_ROWS;
    static final int SPRINT_SPLIT_FIXED_A;
    static final int SPRINT_SPLIT_FIXED_B;
    /** Custom measure limits (km/h) and the least end when the start is 0 (the first reading above 0 is 1). */
    static final int SPRINT_CUSTOM_START_MAX;
    static final int SPRINT_CUSTOM_END_MAX;
    static final int SPRINT_END_FROM_ZERO_MIN;
    /** The start lights' random hold (ms) and the seeded source's constants. */
    static final long SPRINT_HOLD_MIN_MS;
    static final long SPRINT_HOLD_MAX_MS;
    static final long SPRINT_SEED_MUL;
    static final long SPRINT_SEED_ADD;
    static final int SPRINT_SEED_SHIFT;
    static final double KMH_PER_MPH;
    /** The measures: standing km/h ends, standing mph ends, rolling km/h and mph as {start, end} pairs. */
    static final int[] SPRINT_STANDING_KMH;
    static final int[] SPRINT_STANDING_MPH;
    static final int[][] SPRINT_ROLLING_KMH;
    static final int[][] SPRINT_ROLLING_MPH;
    /** The default measure's end (0-100 km/h). */
    static final int SPRINT_DEFAULT_END_KMH;
    /** The sprint's own sampling time (SP1, SP16): the least, the most and the default, in ms; a stored value is kept inside them. */
    static final long SPRINT_SAMPLE_MIN_MS;
    static final long SPRINT_SAMPLE_MAX_MS;
    static final long SPRINT_SAMPLE_DEFAULT_MS;
    /** Close by itself (SP10, Q13): the overlay stays this long after a result or a stop, counted again from the car's standstill. */
    static final long SPRINT_CLOSE_MS;
    /** How many read faults the sprint session keeps (the newest). */
    static final int SPRINT_FAULT_KEEP;
    /** The sprint overlay's size rules (SP6, SP19, designer-02 sections 1-3), in dp: the grid, the least and greatest width and height, and the shares of the free area they are cut to (per mille). */
    static final int SPRINT_STEP_DP;
    static final int SPRINT_W_MIN_DP;
    static final int SPRINT_W_MAX_DP;
    static final int SPRINT_H_MIN_DP;
    static final int SPRINT_H_MAX_DP;
    static final int SPRINT_PM;
    /** What a floor of a share is nudged by so a share that lands on a whole number does not drop under it. */
    static final double SPRINT_EPS;
    static final int SPRINT_W_SHARE_PM;
    static final int SPRINT_H_SHARE_PM;
    /** The Small, Medium (default) and Large presets: width and height; the free height from which the tall record is used; the room's margin and the clear gap round the other overlays. */
    static final int[] SPRINT_PRESET_SMALL_DP;
    static final int[] SPRINT_PRESET_MEDIUM_DP;
    static final int[] SPRINT_PRESET_LARGE_DP;
    /** C1 Capsule corner radius outside strips (dp) and C2 Round Pod bounds, default size, clearance, board geometry and 25-row layout table (designer-04 2.1). */
    static final int SPRINT_CAPSULE_CORNER_DP;
    static final int SPRINT_POD_MIN_DP;
    static final int SPRINT_POD_MAX_DP;
    static final int SPRINT_POD_DEFAULT_DP;
    static final int SPRINT_POD_CLEAR_DP;
    static final int SPRINT_POD_BOARD_W;
    static final int SPRINT_POD_BOARD_H;
    static final int SPRINT_POD_ARC_CY;
    static final int[][] SPRINT_POD_TABLE;
    static final String[] SPRINT_OVERLAY_PRESET_NAMES;
    static final int SPRINT_TALL_FREE_H_DP;
    static final int SPRINT_ROOM_DP;
    static final int SPRINT_CLEAR_DP;
    /** The fixed parts: margin (under the strip height, and from it), gap, limit sign, close, handle touch area, the clearance round a handle, the least text, main figure and speed. */
    static final int SPRINT_MARGIN_LOW_DP;
    static final int SPRINT_MARGIN_DP;
    static final int SPRINT_GAP_DP;
    static final int SPRINT_SIGN_DP;
    static final int SPRINT_CLOSE_DP;
    static final int SPRINT_GRIP_DP;
    static final int SPRINT_GRIP_CLEAR_DP;
    static final int SPRINT_TEXT_MIN_DP;
    static final int SPRINT_MAIN_MIN_DP;
    static final int SPRINT_SPEED_MIN_DP;
    /** Where the five named layouts change: the strip's height, the block's, the tall layout's width and the wide layout's width. */
    static final int SPRINT_STRIP_H_DP;
    static final int SPRINT_BLOCK_H_DP;
    static final int SPRINT_PANEL_W_DP;
    static final int SPRINT_WIDE_W_DP;
    /** Strip: the least width left for a splits column and for a meter; its column's width (least, most, per 100 of extra); the clock's (least, per 100 of extra over its base, base, most as per mille of height). */
    static final int SPRINT_STRIP_SPLIT_DP;
    static final int SPRINT_STRIP_METER_DP;
    static final int SPRINT_SPLIT_COL_MIN_DP;
    static final int SPRINT_SPLIT_COL_MAX_DP;
    static final int SPRINT_SPLIT_COL_PCT;
    static final int SPRINT_CLOCK_MIN_DP;
    static final int SPRINT_CLOCK_PCT;
    static final int SPRINT_CLOCK_BASE_DP;
    static final int SPRINT_STRIP_CLOCK_PM;
    static final int SPRINT_BLOCK_CLOCK_PM;
    /** Block, tall, panel and wide: the width that brings a splits column; tall's height that does and its rows' base; the clock's and the meter's shares (percent). */
    static final int SPRINT_BLOCK_SPLIT_DP;
    static final int SPRINT_TALL_SPLIT_DP;
    static final int SPRINT_TALL_ROWS_DP;
    static final int SPRINT_TALL_CLOCK_PCT;
    static final int SPRINT_TALL_CLOCK_MIN_DP;
    static final int SPRINT_PANEL_METER_PCT;
    static final int SPRINT_PANEL_CLOCK_MIN_DP;
    static final int SPRINT_PANEL_CLOCK_MAX_DP;
    static final int SPRINT_PANEL_CLOCK_PCT;
    static final int SPRINT_WIDE_METER_PCT;
    static final int SPRINT_WIDE_CLOCK_PCT;
    static final int SPRINT_WIDE_ONE_METER_PCT;
    /** A split row: its pitch and the gap inside the pitch, its text's side padding and gap, its text size (least, most, big rows' most). */
    static final int SPRINT_ROW_PITCH_DP;
    static final int SPRINT_ROW_GAP_DP;
    static final int SPRINT_ROW_PAD_DP;
    static final int SPRINT_ROW_TEXT_GAP_DP;
    static final int SPRINT_ROW_MAX_DP;
    static final int SPRINT_ROW_BIG_DP;
    static final int SPRINT_ROW_MAX_H_DP;
    /** The standing buttons: the least size, the most, and the width under which only Again shows. */
    static final int SPRINT_BUTTON_MIN_W_DP;
    static final int SPRINT_BUTTON_MIN_H_DP;
    static final int SPRINT_BUTTON_MAX_W_DP;
    static final int SPRINT_BUTTON_MAX_H_DP;
    static final int SPRINT_BUTTON_PAIR_W_DP;
    static final int SPRINT_BUTTON_TEXT_PAD_DP;
    static final int SPRINT_BUTTON_TEXT_DP;
    /** The least a meter look needs (width, height) before it falls back to Lamp strip, and then to the plain speed; Lamp strip and Chevron run's two shapes. */
    static final int[] SPRINT_RIM_MIN_DP;
    static final int[] SPRINT_NEEDLE_MIN_DP;
    static final int[] SPRINT_COLUMN_MIN_DP;
    static final int[] SPRINT_LAMP_SIDE_MIN_DP;
    static final int[] SPRINT_LAMP_OVER_MIN_DP;
    /** Segment clock's segment height must be this share (percent) of the main figure's least; the Flip board's card share of the digit (percent) and widths per digit and dot (per mille). */
    static final int SPRINT_SEG_PCT;
    static final int SPRINT_FLIP_CARD_PCT;
    static final int SPRINT_FLIP_DIGIT_PM;
    static final int SPRINT_FLIP_DOT_PM;
    static final int SPRINT_SEG_DIGIT_PM;
    static final int SPRINT_SEG_DOT_PM;
    static final int SPRINT_SEG_TRIM_PM;
    /** Text widths: the stress share (percent) over Roboto Regular's advances for the car's own font, the advances of ' ' to '~' and of the extra characters (per mille of the size), and what an unknown character takes. */
    static final int SPRINT_TEXT_STRESS_PCT;
    static final char SPRINT_GLYPH_FIRST;
    /** The decimal point a clock's digits are told from. */
    static final char SPRINT_DOT;
    /** The digit a clock's template is made of: the widest and tallest of a tabular face. */
    static final char SPRINT_TEMPLATE_DIGIT;
    static final int[] SPRINT_GLYPH_PM;
    static final String SPRINT_GLYPH_EXTRA;
    static final int[] SPRINT_GLYPH_EXTRA_PM;
    static final int SPRINT_GLYPH_UNKNOWN_PM;
    /**
     * The sprint clock's and speed's own face (SP29 B3, Titillium Web Bold 700, SIL OFL): the file in res/raw and its size, the characters it holds with their advances (per mille of the size,
     * read from the TTF's cmap and hmtx; a test checks them), the share of the size the point and tenths take, their ink alpha (percent) and a digit's height (percent of the size).
     */
    static final String SPRINT_B3_RAW;
    static final String SPRINT_B3_FILE;
    static final String SPRINT_B3_CHARS;
    static final int[] SPRINT_B3_PM;
    static final int SPRINT_B3_TENTH_PCT;
    static final int SPRINT_B3_TENTH_ALPHA_PCT;
    static final int SPRINT_B3_CAP_PCT;
    /** A font file's table directory header, and the buffer its copy from res/raw reads with. */
    static final int SPRINT_B3_HEADER_BYTES;
    static final int SPRINT_B3_BUFFER_BYTES;
    /** The sprint's Motorsport sweep (SP29 A, S2): the board is the power meter's; the figure and its chord (board units), the cropped board of the Compact look {left, top, width, height}, and the parts' sizes in board units. */
    static final String SPRINT_DEV_SEP;
    static final String SPRINT_DEV_FONT;
    static final int SPRINT_SWEEP_FIGURE;
    static final int SPRINT_SWEEP_CHORD;
    static final int[] SPRINT_SWEEP_COMPACT;
    static final float SPRINT_SWEEP_FIGURE_DY;
    static final int SPRINT_SWEEP_UNIT;
    static final int SPRINT_SWEEP_END_LABEL;
    static final int SPRINT_SWEEP_END_R;
    static final int SPRINT_SWEEP_UNIT_DY;
    static final int SPRINT_SWEEP_NEEDLE_R0;
    static final int SPRINT_SWEEP_NEEDLE_R1;
    static final float SPRINT_SWEEP_NEEDLE_W;
    static final int SPRINT_SWEEP_LAMP_R;
    static final float SPRINT_SWEEP_LAMP_DOT;
    static final int SPRINT_SWEEP_START_DY;
    static final int SPRINT_SWEEP_START_DY_COMPACT;
    static final int SPRINT_SWEEP_START_DX;
    static final float SPRINT_SWEEP_START_DOT;
    static final float SPRINT_SWEEP_CUT_W;
    static final int SPRINT_SWEEP_TINT_PCT;
    static final int SPRINT_SWEEP_MAX_TICKS;
    /** The sprint meter on the HUD (SP29, SP30, builder-34 S3): the width in HUD pixels (least, greatest, step, default, the three chips), the width from which the whole board is drawn, the clear gap round the sign, the least digit height, the
     * board's height share of its width, the centre figure's vertical centre in board units, the search's grid, shrink step and anchor gap, and the settled frames a glide is checked at. */
    static final int SPRINT_HUD_W_MIN;
    static final int SPRINT_HUD_W_MAX;
    static final int SPRINT_HUD_W_STEP;
    static final int SPRINT_HUD_W_DEFAULT;
    static final int[] SPRINT_HUD_CHIPS;
    static final String[] SPRINT_HUD_CHIP_NAMES;
    /** The four clocks the HUD's figure is sized for, one per template ("88.8", "888.8", "88.88", "888.88"): the least width keeps their digits at the least height. */
    static final String[] SPRINT_HUD_CLOCKS;
    static final int SPRINT_HUD_FULL_MIN;
    static final int SPRINT_HUD_CLEAR_PX;
    static final int SPRINT_HUD_DIGIT_MIN_PX;
    static final int SPRINT_HUD_FULL_H_PCT;
    static final int SPRINT_HUD_FIGURE_Y;
    static final int SPRINT_HUD_GRID_PX;
    static final int SPRINT_HUD_SHRINK_PX;
    static final int SPRINT_HUD_ANCHOR_PX;
    static final boolean SPRINT_HUD_DEFAULT_ON;
    static final String SPRINT_HUD_STOPPED_TEXT;
    static final String SPRINT_HUD_NO_HUD_NOTE;
    static final String SPRINT_HUD_SWITCH_LABEL;
    static final String SPRINT_HUD_PART_NAME;
    /** The Sprint safety notice (SP43, SP44, reports/disclaimer-01.md): the version of its text (a changed text raises it and asks again), and all its words. */
    static final int SPRINT_NOTICE_VERSION;
    static final String SPRINT_WARNING_LINE;
    static final String SPRINT_NOTICE_TITLE;
    static final String SPRINT_NOTICE_INTRO;
    /** The five points, each a bold head and its text. */
    static final String[][] SPRINT_NOTICE_POINTS;
    static final String SPRINT_NOTICE_LIABILITY_HEAD;
    static final String SPRINT_NOTICE_LIABILITY;
    static final String SPRINT_NOTICE_ACCEPT;
    static final String SPRINT_NOTICE_CANCEL;
    static final String SPRINT_NOTICE_CLOSE;
    static final String SPRINT_NOTICE_CONFIRM;
    /** The button on the Sprint page and the row in About that open the notice to read again. */
    static final String SPRINT_NOTICE_BUTTON;
    static final String SPRINT_NOTICE_ABOUT_ROW;
    /** The Layout page's frozen sample of the meter: a Running clock and the share of the range it stands at. */
    static final String SPRINT_HUD_SAMPLE_CLOCK;
    static final int SPRINT_HUD_SAMPLE_LEVEL_PCT;
    /** The HUD meter's colours: the night tokens only (the HUD is dark, M8c), alpha 1.0. */
    static final int sprintHudInk;
    static final int sprintHudMuted;
    static final int sprintHudTrack;
    static final int sprintHudFill;
    static final int sprintHudZone;
    static final int sprintHudOk;
    static final int sprintHudPanel;
    static final int sprintHudTint;
    /** The panel's background alpha (percent): the least that keeps the text at 4.5:1 over the worst map, and the default. */
    static final int SPRINT_BG_MIN_PCT;
    static final int SPRINT_BG_DEFAULT_PCT;
    /** The state words, each with its short form for a narrow box, and the measure labels, results and split values the fit rules are tried with. */
    static final String[][] SPRINT_WORDS;
    static final String[] SPRINT_LABELS;
    static final String[] SPRINT_RESULTS;
    static final String[] SPRINT_PM_TEXTS;
    static final String[] SPRINT_SPEED_TEXTS;
    /** How a block's text is sized (designer-02 section 2): the share of a box the speed and the main figure fill, a digit's height as a share of its size, the unit's size and the line under a figure. */
    static final int SPRINT_BOX_FILL_PCT;
    static final int SPRINT_BOX_FILL_97_PCT;
    static final int SPRINT_CAP_PCT;
    static final int SPRINT_UNIT_MIN_BOX_DP;
    static final int SPRINT_UNIT_LEAD_PCT;
    static final int SPRINT_UNIT_PCT;
    static final int SPRINT_UNIT_MAX_DP;
    static final int SPRINT_SUB_PCT;
    static final int SPRINT_SUB_MAX_DP;
    static final int SPRINT_SUB_LEAD_PCT;
    static final int SPRINT_SUB_CAP_PCT;
    /** The meters' own sizes: Rim sweep's shape, ring, label room and the share of its speed; Needle dial's shape and speed; Column wall's and Lamp strip's speed box. */
    static final double SPRINT_RIM_ASPECT;
    static final int SPRINT_RIM_THICK_MIN_DP;
    static final int SPRINT_RIM_THICK_PCT;
    static final int SPRINT_RIM_LABELS_DP;
    static final int SPRINT_RIM_LABEL_ROOM_DP;
    static final int SPRINT_RIM_TICK_ROOM_DP;
    static final int SPRINT_RIM_FILL_PCT;
    static final int SPRINT_RIM_CHORD_PM;
    static final double SPRINT_NEEDLE_ASPECT;
    static final int SPRINT_NEEDLE_SPEED_PCT;
    static final int SPRINT_COLUMN_SPEED_MIN_DP;
    static final int SPRINT_COLUMN_SPEED_PCT;
    static final int SPRINT_COLUMN_SPEED_H_PM;
    static final int SPRINT_LAMP_SPEED_MIN_DP;
    static final int SPRINT_LAMP_SPEED_PCT;
    static final int SPRINT_LAMP_SPEED_H_PM;
    static final int SPRINT_LAMP_ROW_PCT;
    /** The ordinary split row the column's form is chosen by, a row still to come, and the sign before a time's uncertainty. */
    static final String SPRINT_ROW_ORDINARY_TIME;
    static final String SPRINT_ROW_ORDINARY_PM;
    static final String SPRINT_ROW_ORDINARY_GAP;
    static final String SPRINT_ROW_PENDING;
    static final String SPRINT_ROW_PM_SIGN;
    /** The sprint overlay's touch (designer-02 section 3): the lift grown round the close button, the slop before a move and before a resize, and the dead band past a grid step. */
    static final int SPRINT_CLOSE_SLOP_DP;
    static final int SPRINT_MOVE_SLOP_DP;
    static final int SPRINT_RESIZE_SLOP_DP;
    static final int SPRINT_DEAD_DP;
    /** The least time between two redraws of a running panel (at most 10 a second, O39). */
    static final long SPRINT_REDRAW_MS;
    /** The glide (ms) of the sprint needle and sweep arc to a new speed lasts the last gap between speed changes, kept between these two. */
    static final long SPRINT_NEEDLE_GLIDE_MIN_MS;
    static final long SPRINT_NEEDLE_GLIDE_MAX_MS;
    /** Precision steps for the sprint sweep arc in SprintContent.key() so fractional speed changes redraw smoothly. */
    static final int SPRINT_SWEEP_KEY_STEPS;
    /** The Simulated run's made-up car: standing, then an even pull to the top, a hold, and a braking to a stop. */
    static final long SPRINT_SIM_REST_MS;
    static final double SPRINT_SIM_ACCEL_KMH_S;
    static final double SPRINT_SIM_TOP_KMH;
    static final long SPRINT_SIM_HOLD_MS;
    static final double SPRINT_SIM_BRAKE_KMH_S;
    /** The panel's drawing: the cross of the close button, the stroke of the handle marks and their length, the corner of a button, the arc of the rim sweep. */
    static final int SPRINT_CROSS_DP;
    /** The App button's house: the walls' half width and the eaves' height under the roof's start, as a share of the icon's half size. */
    static final int SPRINT_HOUSE_WALL_PCT;
    static final int SPRINT_HOUSE_EAVE_PCT;
    static final int SPRINT_STROKE_DP;
    static final int SPRINT_HANDLE_DP;
    static final int SPRINT_CORNER_DP;
    static final int SPRINT_ARC_START_DEG;
    static final int SPRINT_ARC_SWEEP_DEG;
    /** The tint of a button's fill and of the rim's empty track, as a share of the ink. */
    static final int SPRINT_TRACK_PCT;
    static final int SPRINT_BUTTON_PCT;
    /** The text of the developer line is this much smaller than the sub line. */
    static final int SPRINT_DEV_PCT;
    /** The sign's ring is this share of its radius; the rim's arc is drawn in steps of this many degrees. */
    static final int SPRINT_RING_PCT;
    /** Where the head's two lines sit in its box, as a share of its height. */
    static final int SPRINT_HEAD_TOP_PCT;
    static final int SPRINT_HEAD_LOW_PCT;
    /** The text between the parts of a content's key. */
    static final String SPRINT_KEY_SEP;
    static final int SPRINT_ARC_STEP_DEG;
    /** How many measure buttons a row of the setup page holds. */
    static final int SPRINT_SETUP_PER_ROW;
    /** The segments lit for each digit 0-9, one bit each: top, top right, bottom right, bottom, bottom left, top left, middle. */
    static final int[] SPRINT_SEG_MASKS;
    /** The characters the segment masks are for, in order. */
    static final String SPRINT_SEG_DIGITS;

    static {
        // The 4 dp scale (S124 idea 2) comes first: the gaps, insets and radii below are made from it
        SPACE_XS_DP = 4;
        SPACE_S_DP = 8;
        SPACE_M_DP = 12;
        SPACE_L_DP = 16;
        SPACE_XL_DP = 24;
        SPACE_XXL_DP = 32;
        CARD_PAD_DP = SPACE_M_DP;
        RADIUS_S_DP = 8;
        RADIUS_M_DP = 16;
        TOUCH_FLOOR_DP = 48;
        TOUCH_COMFORT_DP = 64;
        CONTROL_EDGE_DP = 1;

        FADE_MS = 800;
        RISE_MS = 150;
        GROW_MS = 800;
        GROW_EASE_X1 = 0.2f;
        GROW_EASE_Y1 = 0;
        GROW_EASE_X2 = 0;
        GROW_EASE_Y2 = 1;
        EASE_COEF = 3;
        NUMBER_WEIGHT = 900;
        NUMBER_STROKE = 0.03f;
        NUMBER_PROBE_SIZE = 100;
        NUMBER_PROBE_TEXT = "0123456789";
        NUMBER_PROBE_SAME = 1e-3f;
        TYPEFACE_WEIGHT_API = 28;
        PULSE_MS = 1000;
        TICK_MS = 500;
        PAGE_REFRESH_MS = 1000;
        START_RETRY_MS = 1000;
        NOTIF_PROBE_MS = 2000;
        SHOW_AGE_AFTER_MS = 2000;
        CHIME_FADE_MS = 40;
        CHIME_FADE_STEPS = 4;
        CHIME_RATE_HZ = 22050;
        CHIME_STEP_MS = CHIME_FADE_MS / CHIME_FADE_STEPS;
        GPS_INTERVAL_MS = 1000;
        // Hold an arrow: 400 ms before it repeats, then 10 a second (S53 H7)
        HOLD_DELAY_MS = 400;
        HOLD_REPEAT_MS = 100;
        CHIME_POLL_MS = 50;
        DRAG_HOLD_MS = 300;
        SIGN_DOUBLE_TAP_MS = 300;
        TOAST_MS = 6000;
        UNDO_QUICK = false;
        UNDO_SETTINGS = false;
        THEME_FADE_MS = 250;
        QUICK_CLOSE_MS = 5000;
        QUICK_TOGGLE_MS = 150;
        CAR_SPEED_POLL_MS = 200;
        CAR_GEAR_POLL_MS = 1000;
        GEAR_POLL_MS = 100;
        GEAR_SETTLE_MS = 0;
        GEAR_SETTLE_MAX_MS = 1000;
        GEAR_SETTLE_STEP_MS = 100;
        P_READS = 2;
        P_STALE_MS = 2 * CAR_GEAR_POLL_MS;
        SPRINT_ARM_STANDING_MS = 1000;
        SPRINT_ARM_ROLLING_MS = 500;
        SPRINT_ROLL_BELOW_KMH = 2;
        SPRINT_GEAR_FRESH_MS = 1500;
        SPRINT_REST_MS = 300000;
        SPRINT_CREEP_KMH = 5;
        SPRINT_LAUNCH_KMH = 10;
        SPRINT_LAUNCH_MS = 3000;
        SPRINT_DROP_KMH = 3;
        SPRINT_NO_PEAK_MS = 4000;
        SPRINT_FAIL_READS = 3;
        SPRINT_FAIL_MS = 500;
        SPRINT_GEAR_READS = 2;
        SPRINT_MAX_MS = 120000;
        SPRINT_U_FLOOR_MS = 100;
        SPRINT_U_PCT = 10;
        SPRINT_S_PCT = 90;
        SPRINT_DECIMAL_BASE = 10;
        SPRINT_TWO_DEC_MAX_MS = 50;
        SPRINT_ONE_DEC_MAX_MS = 500;
        SPRINT_SPLIT_STEPS = new int[] {1, 2, 5, 10, 20, 25, 50};
        SPRINT_SPLIT_ROWS = 5;
        SPRINT_SPLIT_FIXED_A = 10;
        SPRINT_SPLIT_FIXED_B = 20;
        SPRINT_CUSTOM_START_MAX = 249;
        SPRINT_CUSTOM_END_MAX = 250;
        SPRINT_END_FROM_ZERO_MIN = 2;
        SPRINT_HOLD_MIN_MS = 200;
        SPRINT_HOLD_MAX_MS = 3000;
        SPRINT_SEED_MUL = 6364136223846793005L;
        SPRINT_SEED_ADD = 1442695040888963407L;
        SPRINT_SEED_SHIFT = 33;
        KMH_PER_MPH = 1.609344;
        SPRINT_STANDING_KMH = new int[] {50, 60, 80, 100, 120, 130, 160, 200};
        SPRINT_STANDING_MPH = new int[] {30, 60, 100};
        SPRINT_ROLLING_KMH = new int[][] {{60, 100}, {80, 120}, {100, 150}, {100, 200}};
        SPRINT_ROLLING_MPH = new int[][] {{5, 60}, {30, 50}, {50, 70}, {60, 130}};
        SPRINT_DEFAULT_END_KMH = 100;
        SPRINT_SAMPLE_MIN_MS = 20;
        SPRINT_SAMPLE_MAX_MS = 200;
        SPRINT_SAMPLE_DEFAULT_MS = 20;
        SPRINT_CLOSE_MS = 20000;
        SPRINT_FAULT_KEEP = 20;
        SPRINT_STEP_DP = 8;
        SPRINT_W_MIN_DP = 416;
        SPRINT_W_MAX_DP = 1120;
        SPRINT_H_MIN_DP = 104;
        SPRINT_H_MAX_DP = 480;
        SPRINT_PM = 1000;
        SPRINT_EPS = 1e-9;
        SPRINT_W_SHARE_PM = 700;
        SPRINT_H_SHARE_PM = 625;
        SPRINT_PRESET_SMALL_DP = new int[] {640, 120};
        SPRINT_PRESET_MEDIUM_DP = new int[] {568, 368};
        SPRINT_PRESET_LARGE_DP = new int[] {1120, 480};
        SPRINT_CAPSULE_CORNER_DP = 40;
        SPRINT_POD_MIN_DP = 288;
        SPRINT_POD_MAX_DP = 480;
        SPRINT_POD_DEFAULT_DP = 384;
        SPRINT_POD_CLEAR_DP = SPACE_S_DP;
        SPRINT_POD_BOARD_W = 240;
        SPRINT_POD_BOARD_H = 168;
        SPRINT_POD_ARC_CY = 118;
        SPRINT_POD_TABLE = new int[][] {
            {288, 93, 139, 109, 73, 196},
            {296, 97, 141, 115, 76, 200},
            {304, 101, 143, 122, 79, 203},
            {312, 106, 147, 126, 80, 210},
            {320, 110, 149, 133, 83, 214},
            {328, 114, 152, 135, 86, 219},
            {336, 119, 156, 139, 87, 225},
            {344, 123, 158, 145, 90, 229},
            {352, 127, 160, 151, 93, 233},
            {360, 132, 164, 156, 94, 239},
            {368, 136, 167, 162, 96, 244},
            {376, 140, 169, 168, 99, 248},
            {384, 145, 173, 168, 101, 255},
            {392, 149, 176, 175, 103, 260},
            {400, 152, 179, 179, 106, 264},
            {408, 155, 183, 183, 108, 269},
            {416, 159, 187, 189, 109, 275},
            {424, 162, 191, 193, 111, 281},
            {432, 165, 194, 197, 114, 285},
            {440, 168, 197, 201, 117, 290},
            {448, 172, 202, 203, 118, 297},
            {456, 176, 206, 206, 120, 302},
            {464, 179, 210, 210, 122, 308},
            {472, 182, 213, 214, 125, 312},
            {480, 185, 217, 218, 127, 318}};
        SPRINT_OVERLAY_PRESET_NAMES = new String[] {"Round pod", "Panel"};
        SPRINT_TALL_FREE_H_DP = 773;
        SPRINT_ROOM_DP = SPACE_XL_DP;
        SPRINT_CLEAR_DP = SPACE_XL_DP;
        SPRINT_MARGIN_LOW_DP = SPACE_M_DP;
        SPRINT_MARGIN_DP = SPACE_L_DP;
        SPRINT_GAP_DP = SPACE_M_DP;
        SPRINT_SIGN_DP = 72;
        SPRINT_CLOSE_DP = 72;
        SPRINT_GRIP_DP = 64;
        SPRINT_GRIP_CLEAR_DP = SPACE_S_DP;
        SPRINT_TEXT_MIN_DP = 18;
        SPRINT_MAIN_MIN_DP = 44;
        SPRINT_SPEED_MIN_DP = 40;
        SPRINT_STRIP_H_DP = 176;
        SPRINT_BLOCK_H_DP = 288;
        SPRINT_PANEL_W_DP = 544;
        SPRINT_WIDE_W_DP = 912;
        SPRINT_STRIP_SPLIT_DP = 520;
        SPRINT_STRIP_METER_DP = 400;
        SPRINT_SPLIT_COL_MIN_DP = 150;
        SPRINT_SPLIT_COL_MAX_DP = 320;
        SPRINT_SPLIT_COL_PCT = 20;
        SPRINT_CLOCK_MIN_DP = 124;
        SPRINT_CLOCK_PCT = 36;
        SPRINT_CLOCK_BASE_DP = 212;
        SPRINT_STRIP_CLOCK_PM = 2600;
        SPRINT_BLOCK_CLOCK_PM = 2800;
        SPRINT_BLOCK_SPLIT_DP = 640;
        SPRINT_TALL_SPLIT_DP = 292;
        SPRINT_TALL_ROWS_DP = 260;
        SPRINT_TALL_CLOCK_PCT = 32;
        SPRINT_TALL_CLOCK_MIN_DP = 64;
        SPRINT_PANEL_METER_PCT = 65;
        SPRINT_PANEL_CLOCK_MIN_DP = 88;
        SPRINT_PANEL_CLOCK_MAX_DP = 190;
        SPRINT_PANEL_CLOCK_PCT = 46;
        SPRINT_WIDE_METER_PCT = 50;
        SPRINT_WIDE_CLOCK_PCT = 26;
        SPRINT_WIDE_ONE_METER_PCT = 56;
        SPRINT_ROW_PITCH_DP = 36;
        SPRINT_ROW_GAP_DP = SPACE_XS_DP;
        SPRINT_ROW_PAD_DP = 10;
        SPRINT_ROW_TEXT_GAP_DP = 14;
        SPRINT_ROW_MAX_DP = 24;
        SPRINT_ROW_BIG_DP = 28;
        SPRINT_ROW_MAX_H_DP = 64;
        SPRINT_BUTTON_MIN_W_DP = 72;
        SPRINT_BUTTON_MIN_H_DP = 56;
        SPRINT_BUTTON_MAX_W_DP = 160;
        SPRINT_BUTTON_MAX_H_DP = 72;
        SPRINT_BUTTON_PAIR_W_DP = 220;
        SPRINT_BUTTON_TEXT_PAD_DP = 16;
        SPRINT_BUTTON_TEXT_DP = 24;
        SPRINT_RIM_MIN_DP = new int[] {140, 122};
        SPRINT_NEEDLE_MIN_DP = new int[] {204, 178};
        SPRINT_COLUMN_MIN_DP = new int[] {260, 140};
        SPRINT_LAMP_SIDE_MIN_DP = new int[] {200, 40};
        SPRINT_LAMP_OVER_MIN_DP = new int[] {120, 150};
        SPRINT_SEG_PCT = 71;
        SPRINT_FLIP_CARD_PCT = 82;
        SPRINT_FLIP_DIGIT_PM = 680;
        SPRINT_FLIP_DOT_PM = 200;
        SPRINT_SEG_DIGIT_PM = 690;
        SPRINT_SEG_DOT_PM = 250;
        SPRINT_SEG_TRIM_PM = 140;
        SPRINT_TEXT_STRESS_PCT = 108;
        SPRINT_GLYPH_FIRST = ' ';
        SPRINT_DOT = '.';
        SPRINT_TEMPLATE_DIGIT = '8';
        SPRINT_GLYPH_PM = new int[] {248, 258, 320, 616, 562, 732, 622, 175, 342, 348, 431, 567, 197, 276, 264, 413, 562, 562, 562, 562, 562, 562, 562, 562, 562, 562, 242, 211, 508, 549, 523, 473,
            898, 652, 623, 651, 656, 568, 553, 681, 713, 272, 552, 627, 539, 873, 713, 688, 631, 688, 616, 594, 597, 648, 637, 887, 627, 601, 599, 265, 411, 265, 418, 451, 309,
            544, 562, 523, 564, 530, 348, 562, 551, 243, 239, 507, 243, 877, 552, 570, 562, 568, 339, 516, 327, 551, 484, 751, 496, 473, 496, 338, 244, 338, 680};
        SPRINT_GLYPH_EXTRA = "\u00b1\u2212\u2013\u00b7";
        SPRINT_GLYPH_EXTRA_PM = new int[] {535, 572, 656, 261};
        SPRINT_GLYPH_UNKNOWN_PM = 1000;
        SPRINT_B3_RAW = "titillium_web_700_digits";
        SPRINT_B3_FILE = "titillium_web_700_digits.ttf";
        SPRINT_B3_CHARS = " +-./0123456789:hkmps\u00b1\u2013\u2212";
        SPRINT_B3_PM = new int[] {220, 560, 408, 256, 466, 560, 560, 560, 560, 560, 560, 560, 560, 560, 560, 256, 553, 515, 839, 544, 472, 560, 614, 560};
        SPRINT_B3_TENTH_PCT = 62;
        SPRINT_B3_TENTH_ALPHA_PCT = 78;
        SPRINT_B3_CAP_PCT = 67;
        SPRINT_B3_HEADER_BYTES = 12;
        SPRINT_B3_BUFFER_BYTES = 4096;
        SPRINT_DEV_SEP = " \u00b7 ";
        SPRINT_DEV_FONT = "digit font not loaded";
        SPRINT_SWEEP_FIGURE = 64;
        SPRINT_SWEEP_CHORD = 112;
        SPRINT_SWEEP_COMPACT = new int[] {31, 29, 178, 127};
        SPRINT_SWEEP_FIGURE_DY = -6;
        SPRINT_SWEEP_UNIT = 16;
        SPRINT_SWEEP_END_LABEL = 14;
        SPRINT_SWEEP_END_R = 104;
        SPRINT_SWEEP_UNIT_DY = 30;
        SPRINT_SWEEP_NEEDLE_R0 = 62;
        SPRINT_SWEEP_NEEDLE_R1 = 94;
        SPRINT_SWEEP_NEEDLE_W = 2.4f;
        SPRINT_SWEEP_LAMP_R = 108;
        SPRINT_SWEEP_LAMP_DOT = 3.5f;
        SPRINT_SWEEP_START_DY = 44;
        SPRINT_SWEEP_START_DY_COMPACT = -50;
        SPRINT_SWEEP_START_DX = 14;
        SPRINT_SWEEP_START_DOT = 4;
        SPRINT_SWEEP_CUT_W = 1.5f;
        SPRINT_SWEEP_TINT_PCT = 40;
        SPRINT_SWEEP_MAX_TICKS = 10;
        SPRINT_HUD_W_MIN = 144;
        SPRINT_HUD_W_MAX = 300;
        SPRINT_HUD_W_STEP = 4;
        SPRINT_HUD_W_DEFAULT = 200;
        SPRINT_HUD_CHIPS = new int[] {160, 200, 260};
        SPRINT_HUD_CHIP_NAMES = new String[] {"Small", "Medium", "Large"};
        SPRINT_HUD_CLOCKS = new String[] {"4.6", "46.6", "4.66", "123.45"};
        SPRINT_HUD_FULL_MIN = 180;
        SPRINT_HUD_CLEAR_PX = 16;
        SPRINT_HUD_DIGIT_MIN_PX = 24;
        SPRINT_HUD_FULL_H_PCT = 70;
        SPRINT_HUD_FIGURE_Y = 104;
        SPRINT_HUD_GRID_PX = 2;
        SPRINT_HUD_SHRINK_PX = 8;
        SPRINT_HUD_ANCHOR_PX = 24;
        SPRINT_HUD_DEFAULT_ON = true;
        SPRINT_HUD_STOPPED_TEXT = "\u2013";
        SPRINT_HUD_NO_HUD_NOTE = "No HUD found now";
        SPRINT_HUD_SWITCH_LABEL = "Show on the HUD";
        SPRINT_HUD_PART_NAME = "Sprint meter";
        SPRINT_NOTICE_VERSION = 1;
        SPRINT_WARNING_LINE = "\u26A0 Use only where it is legal and safe, such as a closed track. Obey all traffic laws and speed limits. You are responsible for how you drive.";
        SPRINT_NOTICE_TITLE = "Before you use Sprint";
        SPRINT_NOTICE_INTRO = "Sprint measures how long your car takes to go from one speed to another. It is a timing tool only. It does not tell you when, where or how to accelerate.";
        SPRINT_NOTICE_POINTS = new String[][] {
            {"Obey the law.", "Always follow traffic laws, speed limits and road signs. Never use Sprint to race, to speed, or to drive in a way that breaks the law."},
            {"Only where it is safe.", "Use Sprint only on a closed track or private ground where you have permission, or where hard acceleration is legal and safe, with no other road users, pedestrians or obstacles nearby. Check the road, weather and your car's condition first."},
            {"Keep your eyes on the road.", "Set Sprint up while parked. Do not look at or touch the screen while you accelerate. The timer can be read later."},
            {"You are in control.", "You alone are responsible for how you drive and for everything that follows from it, including fines, damage, injury or death."},
            {"Results are estimates.", "Times come from the car's speed readings and the phone's clock and may be wrong. Do not rely on them for any official, safety or legal purpose."}};
        SPRINT_NOTICE_LIABILITY_HEAD = "No liability.";
        SPRINT_NOTICE_LIABILITY = "To the fullest extent permitted by law, the makers of Zker Hub Link accept no responsibility or liability for any loss, damage, injury, death, fine or penalty arising from the use of Sprint or from the way the car is driven while it is in use. Sprint is provided \"as is\", without any warranty.";
        SPRINT_NOTICE_ACCEPT = "I understand and accept";
        SPRINT_NOTICE_CANCEL = "Cancel";
        SPRINT_NOTICE_CLOSE = "Close";
        SPRINT_NOTICE_CONFIRM = "By tapping " + SPRINT_NOTICE_ACCEPT + " you confirm that you have read this notice and agree to it.";
        SPRINT_NOTICE_BUTTON = "Safety notice";
        SPRINT_NOTICE_ABOUT_ROW = "Sprint safety notice";
        SPRINT_HUD_SAMPLE_CLOCK = "4.6";
        SPRINT_HUD_SAMPLE_LEVEL_PCT = 64;
        sprintHudInk = 0xFFE8EEF0;
        sprintHudMuted = 0xFFA3AFB5;
        sprintHudTrack = 0x38E8EEF0;
        sprintHudFill = 0xFF53C7E4;
        sprintHudZone = 0xFFE0A100;
        sprintHudOk = 0xFF63CF92;
        sprintHudPanel = 0xFF000000;
        sprintHudTint = 0x66E0A100;
        SPRINT_BG_MIN_PCT = 85;
        SPRINT_BG_DEFAULT_PCT = 90;
        SPRINT_WORDS = new String[][] {
            {"Slow down to 0", "Slow down"}, {"Slow down below 248", "Below 248"}, {"Put it in D", "Put in D"}, {"Ready", "Ready"}, {"Go", "Go"},
            {"Speed lost, stop to re-arm", "Speed lost"}, {"Speed lost, slow below 248 to re-arm", "Speed lost"}, {"Speed lost, re-armed", "Speed lost"},
            {"Stopped: lifted", "Lifted"}, {"Stopped: no speed from the car", "No speed"}, {"Stopped: gear", "Gear"}, {"Stopped: left the page", "Left"},
            {"Stopped: drive ended", "Ended"}, {"Stopped: too long", "Too long"}, {"Too slow", "Too slow"}, {"Stopped", "Stopped"},
            {"Moved a little: hold still", "Hold still"}, {"Jump start", "Jump"}, {"New best", "New best"}, {"Same as best", "As best"}, {"+12.3 s to best", "+12.3 s"},
            {"Ready: tap for lights", "Tap: lights"}, {"Resting: tap to arm", "Tap: arm"}, {"Done", "Done"}};
        SPRINT_LABELS = new String[] {"0-100 km/h", "0-60 mph", "60-130 mph", "123-249 km/h"};
        SPRINT_RESULTS = new String[] {"0.0", "59.9", "60.0", "99.9", "100.0", "119", "119.9", "9.99", "99.99", "123.45"};
        SPRINT_PM_TEXTS = new String[] {"\u00b1 0.3 s", "\u00b1 1 s", "under"};
        SPRINT_SPEED_TEXTS = new String[] {"--", "0", "88", "250"};
        SPRINT_BOX_FILL_PCT = 98;
        SPRINT_BOX_FILL_97_PCT = 97;
        SPRINT_CAP_PCT = 75;
        SPRINT_UNIT_MIN_BOX_DP = 78;
        SPRINT_UNIT_LEAD_PCT = 125;
        SPRINT_UNIT_PCT = 18;
        SPRINT_UNIT_MAX_DP = 30;
        SPRINT_SUB_PCT = 17;
        SPRINT_SUB_MAX_DP = 30;
        SPRINT_SUB_LEAD_PCT = 135;
        SPRINT_SUB_CAP_PCT = 76;
        SPRINT_RIM_ASPECT = 1.715;
        SPRINT_RIM_THICK_MIN_DP = 10;
        SPRINT_RIM_THICK_PCT = 12;
        SPRINT_RIM_LABELS_DP = 150;
        SPRINT_RIM_LABEL_ROOM_DP = 46;
        SPRINT_RIM_TICK_ROOM_DP = 8;
        SPRINT_RIM_FILL_PCT = 93;
        SPRINT_RIM_CHORD_PM = 1720;
        SPRINT_NEEDLE_ASPECT = 1.72;
        SPRINT_NEEDLE_SPEED_PCT = 42;
        SPRINT_COLUMN_SPEED_MIN_DP = 96;
        SPRINT_COLUMN_SPEED_PCT = 36;
        SPRINT_COLUMN_SPEED_H_PM = 1100;
        SPRINT_LAMP_SPEED_MIN_DP = 88;
        SPRINT_LAMP_SPEED_PCT = 36;
        SPRINT_LAMP_SPEED_H_PM = 2200;
        SPRINT_LAMP_ROW_PCT = 36;
        SPRINT_ROW_ORDINARY_TIME = "12.3";
        SPRINT_ROW_ORDINARY_PM = "0.3";
        SPRINT_ROW_ORDINARY_GAP = "+1.2";
        SPRINT_ROW_PENDING = "\u2013";
        SPRINT_ROW_PM_SIGN = "\u00b1";
        SPRINT_CLOSE_SLOP_DP = 16;
        SPRINT_MOVE_SLOP_DP = 16;
        SPRINT_RESIZE_SLOP_DP = 8;
        SPRINT_DEAD_DP = 4;
        SPRINT_REDRAW_MS = 16;
        SPRINT_NEEDLE_GLIDE_MIN_MS = 140;
        SPRINT_NEEDLE_GLIDE_MAX_MS = 500;
        SPRINT_SWEEP_KEY_STEPS = 1000;
        SPRINT_SIM_REST_MS = 3000;
        SPRINT_SIM_ACCEL_KMH_S = 18;
        SPRINT_SIM_TOP_KMH = 140;
        SPRINT_SIM_HOLD_MS = 3000;
        SPRINT_SIM_BRAKE_KMH_S = 45;
        SPRINT_CROSS_DP = 26;
        SPRINT_HOUSE_WALL_PCT = 70;
        SPRINT_HOUSE_EAVE_PCT = 20;
        SPRINT_STROKE_DP = 4;
        SPRINT_HANDLE_DP = 24;
        SPRINT_CORNER_DP = 12;
        SPRINT_ARC_START_DEG = 150;
        SPRINT_ARC_SWEEP_DEG = 240;
        SPRINT_TRACK_PCT = 22;
        SPRINT_BUTTON_PCT = 14;
        SPRINT_DEV_PCT = 80;
        SPRINT_RING_PCT = 28;
        SPRINT_HEAD_TOP_PCT = 30;
        SPRINT_HEAD_LOW_PCT = 72;
        SPRINT_KEY_SEP = "|";
        SPRINT_ARC_STEP_DEG = 4;
        SPRINT_SETUP_PER_ROW = 4;
        SPRINT_SEG_DIGITS = "0123456789";
        SPRINT_SEG_MASKS = new int[] {0x3F, 0x06, 0x5B, 0x4F, 0x66, 0x6D, 0x7D, 0x07, 0x7F, 0x6F};
        CAR_HUD_SR_MODE = 0x27100900;
        CAR_HUD_NAV_INFO = 0x27030300;
        CAR_HUD_NAV_ACTIVE = 0x2703FF01;
        CAR_TURN_LEFT = 0x21051100;
        CAR_TURN_RIGHT = 0x21051200;
        CAR_BSM_LEFT = 0x28070201;
        CAR_BSM_RIGHT = 0x28070202;
        HUD_STATUS_MODE_LABEL = "Car HUD now: ";
        HUD_STATUS_NAV_LABEL = "Navigation info on HUD: ";
        HUD_STATUS_STANDARD = "Standard";
        HUD_STATUS_DYNAMIC = "Dynamic";
        HUD_STATUS_ON = "On";
        HUD_STATUS_OFF = "Off";
        HUD_STATUS_NOT_READ = "Not read";
        HUD_STATUS_JOIN = "  ·  ";
        HUD_STATUS_NAV_OFF_NOTE = "Car's navigation info is off";
        POWER_NO_ROOM_NOTE = "No room for the power bar here";
        PAGE_DISPLAY_HUD = 10;
        PAGE_LAYOUT = 11;
        PAGE_RAIL = 12;
        PAGE_QUICK = 13;
        PAGE_ABOUT = 14;
        PAGE_GEAR = 15;
        PAGE_CHARGE = 16;
        PAGE_SPRINT = 17;
        PAGE_BSM = 18;
        PAGE_CAMERAS = 19;
        PAGE_MAPS = 20;
        MAP_CONFIRM_MS = 5000L;
        MAP_BYTES_PER_MB = 1048576L;
        MAP_BYTES_PER_KB = 1024L;
        INSTALL_PACKAGES_API = 26;
        INSTALL_APK_FLAGS = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION | android.content.Intent.FLAG_ACTIVITY_NEW_TASK;
        APK_READ_ONLY_MODE = android.os.ParcelFileDescriptor.MODE_READ_ONLY;
        CARD_BSM = 9;
        PAGE_OLD_NAMES = "Sources|Over-limit|Sign|Edge|Chime|Speed & GPS|Colours|Visual warning|HUD|Overlay|Quick button|Layout|Power bar|Turn signals|About|Speed limit/Gear tones".split("\\|");
        PAGE_OLD_KEYS = ("Speed limit/Sources|Speed limit/Over-limit|Speed limit/Sign|Speed limit/Edge|Speed limit/Chime|Speed limit/Sources|Speed limit/Sign|Speed limit/Sign|"
                + "Speed limit/HUD|Display/Rail|Display/Quick button|Display/Layout|Power bar/Look|Turn signals/Turn signals|App/About|Gear tones/Gear tones").split("\\|");
        CAR_MODE_POLL_MS = 1000;
        CAR_MODE_FAST_POLL_MS = 100;
        HUD_SIGNAL_POLL_MS = 100;
        HUD_SIGNAL_HOLD_MS = 1000;
        HUD_SIGNAL_BLINK_HALF_MS = 333;
        HUD_BSM_POLL_MS = 100;
        BSM_PULSE_PERIOD_MS = 1600;
        BSM_PULSE_MIN_MS = 600;
        BSM_PULSE_MAX_MS = 3000;
        BSM_PULSE_STEP_MS = 100;
        BSM_PULSE_MIN_ALPHA = 0.22f;
        BSM_PULSE_MAX_ALPHA = 0.72f;
        BSM_BLINK_HALF_MS = 95;
        BSM_BLINK_MIN_MS = 50;
        BSM_BLINK_MAX_MS = 300;
        BSM_BLINK_STEP_MS = 5;
        HUD_FADE_IN_MS = 220;
        HUD_FADE_OUT_MS = 280;
        BSM_BLINK_ON_ALPHA = 1.0f;
        BSM_BLINK_OFF_ALPHA = 0.06f;
        BSM_BLINK_DEPTH_SCALE = 1.25f;
        BSM_TWO_PI = 2.0 * Math.PI;
        BSM_CORE_PX = 8;
        BSM_BAR_ONLY_PX = 14;
        BSM_THICK_MIN = 2;
        BSM_THICK_MAX = 40;
        BSM_THICK_DEF = 10;
        BSM_DEPTH_MIN_PX = 48;
        BSM_DEPTH_MAX_PX = 180;
        BSM_STRENGTH_MIN = 20;
        BSM_STRENGTH_MAX = 100;
        BSM_STRENGTH_DEF = 85;
        BSM_REACH_MIN = 20;
        BSM_REACH_MAX = 100;
        BSM_REACH_DEF = 60;
        BSM_LEN_MIN = 20;
        BSM_LEN_MAX = 100;
        BSM_LEN_DEF = 35;
        BSM_STYLE_NAMES = new String[] {"Glow and bar", "Glow only", "Solid bar only"};
        BSM_GRAD_STOPS = new float[] {0f, 0.22f, 0.55f, 1f};
        BSM_GRAD_ALPHAS = new float[] {1.0f, 0.68f, 0.24f, 0f};
        BSM_ORANGE = 0xFFFF6D00;
        BSM_CORE = 0xFFFF9E3D;
        BSM_RAW_NO_READING = 255;
        HUD_MODE_GLIDE_MS = 600;
        MODE_MOVE_EASE = new float[] {0.33f, 0.67f, 0.67f, 1f};
        CHIME_END_MARGIN_MS = 100;
        GEAR_TONE_HOLD_MIN_MS = 600;
        CAM_BEARING_TOL_DEG = 45;
        CAM_CORRIDOR_M = 40;
        CAM_CORRIDOR_HYST_M = 10;
        CAM_PASSED_M = 15;
        CAM_ZONE_HYST_M = 30;
        CAM_GPS_HOLD_MS = 10000;
        CAM_EXPRESSWAY_MIN_KMH = 80;
        CAM_TRIGGER_EXPRESSWAY_M = 300;
        CAM_TRIGGER_OTHER_M = 150;
        CAM_TRIGGER_CHOICES_M = new int[] {150, 300, 500};
        CAM_TRIGGER_IDS = new int[] {-1, 0, 1, 2};
        CAM_DIST_STEP_M = 10;
        CAM_TRIGGER_NAMES = new String[] {"Auto (300 / 150 m)", "150 m", "300 m", "500 m"};
        CAM_MARGIN_CHOICES = new int[] {0, 5, 10};
        CAM_MARGIN_NAMES = new String[] {"+0 km/h", "+5 km/h", "+10 km/h"};
        CAM_MOBILE_CHOICES = new int[] {0, 1, 2};
        CAM_MOBILE_NAMES = new String[] {"Hide", "Over limit", "Show"};
        CAM_LOOK_ICON_DIST = 0;
        CAM_LOOK_ICON_ONLY = 1;
        CAM_LOOK_DIST_BAR = 2;
        CAM_LOOK_BADGE_SIGN = 3;
        CAM_LOOK_RING = 4;
        CAM_LOOK_BANNER = 5;
        CAM_LOOK_EDGE_GLOW = 6;
        CAM_LOOK_IDS = new int[] {0, 1, 2, 3, 4, 5, 6};
        CAM_LOOK_NAMES = new String[] {"Icon & distance", "Icon only", "Distance bar", "Badge on sign", "Camera ring", "Banner", "Edge glow"};
        CAM_BANNER_X_DEF = 50;
        CAM_BANNER_Y_DEF = 10;
        CAM_HUD_BANNER_X_DEF = 50;
        CAM_HUD_BANNER_Y_DEF = 15;
        CAM_BAR_H_DP = 5;
        CAM_BAR_GAP_DP = 4;
        CAM_RING_STROKE_DP = 4;
        CAM_RING_HALO_STROKE_DP = 8;
        CAM_RING_PAD_DP = 4;
        CAM_SIGN_BADGE_DP = 24;
        CAM_BANNER_H_DP = 42;
        CAM_HUD_BANNER_W_PX = 300;
        CAM_HUD_BANNER_H_PX = 52;
        CAM_HUD_BAR_H_PX = 6;
        CAM_HUD_EDGE_W_PX = 18;
        CAM_HUD_RING_STROKE_PX = 4f;
        CAM_BAR_TRACK = 0x55FFFFFF;
        CAM_RING_HALO = 0x55FF9F0A;
        CAM_EDGE_WARN_BG = 0x88FF3B30;
        CAM_EDGE_INFO_BG = 0x66FF9F0A;
        CAM_RING_SIGN_SHARE = 0.44f;
        CAM_BADGE_SIGN_OFFSET = 0.34f;
        CAM_BANNER_SUB_SCALE = 0.85f;
        CAM_POS_STEP = 5;
        CAM_MONTHS_PER_YEAR = 12;
        CAM_VOLUME_DEF = 80;
        CAM_VOLUME_MIN = 10;
        CAM_VOLUME_MAX = 100;
        CAM_VOLUME_STEP = 10;
        CAM_REPEAT_GAP_MS = 4000;
        CAM_DIST_ROLL_MS = 400;
        CAM_SAMPLE_W_DP = 156;
        CAM_SAMPLE_H_DP = 76;
        CAM_USER_MAX = 500;
        CAM_PREVIEW_MS = 6000;
        CAM_PREVIEW_DIST_M = 220;
        CAM_BADGE_GAP_DP = 6;
        CAM_BADGE_H_DP = 28;
        CAM_BADGE_PAD_X_DP = 8;
        CAM_BADGE_ICON_DP = 16;
        CAM_BADGE_TEXT_DP = 13;
        CAM_BADGE_RADIUS_DP = 14;
        CAM_BADGE_BORDER_DP = 1.5f;
        CAM_HUD_GAP_PX = 8;
        CAM_HUD_H_PX = 36;
        CAM_HUD_PAD_X_PX = 10;
        CAM_HUD_ICON_PX = 20;
        CAM_HUD_TEXT_PX = 18;
        CAM_HUD_RADIUS_PX = 18;
        CAM_HUD_STROKE_PX = 2f;
        CAM_WARN_RED = 0xFFFF3B30;
        CAM_AMBER = 0xFFFF9F0A;
        CAM_INFO_INK = 0xFFFFFFFF;
        CAM_MUTED_INK = 0xFFA0A8B8;
        CAM_PILL_BG = 0xCC12161E;
        CAM_PILL_WARN_BG = 0xE6B01818;
        CAM_PILL_MUTED_BG = 0xB312161E;
        CAM_HUD_WARN_INK = 0xFFFF5252;
        CAM_HUD_INFO_INK = 0xFFEDEFF5;
        CAM_HUD_WARN_BG = 0x66991111;
        CAM_HUD_INFO_BG = 0x4412161E;
        CAM_ICON_STROKE_SHARE = 0.11f;
        CAM_ICON_CORNER_SHARE = 0.16f;
        CAM_ICON_LENS_SHARE = 0.22f;
        CAM_ICON_DOT_SHARE = 0.08f;
        CAM_RED_LIGHT_RADIUS = 0.13f;
        CAM_MOBILE_LEG_TOP = 0.58f;
        CAM_MOBILE_LEG_SPREAD = 0.34f;
        CAM_USER_PIN_SCALE = 0.30f;
        CAM_BADGE_GAP_SHARE = 0.35f;
        CAM_MUTE_SLASH_PAD = 0.14f;

        ALPHA_MAX = 255;
        PERCENT = 100;
        MS_PER_S = 1000;
        SCREEN_BASE_DPI = 160;
        TAU = 2 * Math.PI;
        GPS_MAX_BEARING_ERROR_DEG = 45;
        CHIME_FULL_SCALE = 32767 * 0.9;
        CHIME_EDGE_LEVEL = 0.02;
        CHIME_JUMP_MAX = 0.5;
        // WindowManager.LayoutParams: WRAP_CONTENT, TYPE_APPLICATION_OVERLAY, FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL, then
        // PixelFormat.TRANSLUCENT and Gravity.TOP with LEFT or RIGHT (the rail is placed by x and y). Never FLAG_KEEP_SCREEN_ON (128): ProbeTests checks it.
        WINDOW_WRAP = -2;
        WINDOW_TYPE = 2038;
        WINDOW_FLAGS = 8 | 32;
        WINDOW_FORMAT = -3;
        WINDOW_GRAVITY_LEFT = 0x30 | 0x03;
        WINDOW_GRAVITY_RIGHT = 0x30 | 0x05;
        QUICK_PANEL_WIDTH_DP = 420;
        QUICK_BAR_LINES = 1;
        QUICK_RAIL_TOGGLE_MS = 600;
        QUICK_PANEL_GAP_DP = 0;
        SNOOZE_MIN_MIN = 1;
        SNOOZE_MIN_MAX = 30;
        SNOOZE_MIN_STEP = 1;
        SNOOZE_MIN_DEFAULT = 5;
        S_PER_MIN = 60;
        PANEL_OPEN_MS = 180;
        PANEL_CLOSE_MS = 120;
        RAIL_SLIDE_MS = 320;
        RAIL_TURN_MS = RAIL_SLIDE_MS;
        RAIL_NUDGE_MS = 260;
        RAIL_NUDGE_SCALE = 1.28f;
        RAIL_JIGGLE_MS = 160;
        RAIL_JIGGLE_IDLE_MS = 5000;
        RAIL_JIGGLE_AMP_DP = 1.6f;
        RAIL_JIGGLE_Y_SHARE = 0.35f;
        RAIL_JIGGLE_SCALE_AMP = 0.012f;
        RAIL_CHROME_IDLE_MS = 4000;
        RAIL_CHROME_FADE_IN_MS = 180;
        RAIL_CHROME_FADE_OUT_MS = 450;
        CAM_MARK_EFFECT_MS = 1400;
        CAM_MARK_IN_MS = 180;
        CAM_MARK_OUT_MS = 450;
        CAM_MARK_SCALE_FROM = 0.75f;
        CAM_MARK_DISC_SHARE = 0.44f;
        CAM_MARK_TAB_SHARE = 0.38f;
        CAM_MARK_DISC_ALPHA = 0.88f;
        CAM_MARK_RING_SHARE = 0.11f;
        CAM_MARK_BODY_W = 0.48f;
        CAM_MARK_BODY_H = 0.34f;
        CAM_MARK_BODY_Y = 0.08f;
        CAM_MARK_BODY_R = 0.12f;
        CAM_MARK_BUMP_W = 0.20f;
        CAM_MARK_BUMP_H = 0.14f;
        CAM_MARK_LENS_R = 0.18f;
        CAM_MARK_PLUS_X = 0.46f;
        CAM_MARK_PLUS_Y = -0.44f;
        CAM_MARK_PLUS_ARM = 0.24f;
        CAM_MARK_PLUS_STROKE = 0.13f;
        POWER_NUDGE_SCALE = 1.24f;
        POWER_NUDGE_ADD_DP = 6;
        RAIL_ICON_MS = 480;
        RAIL_ICON_MARK_MS = 240;
        RAIL_ICON_FADE_SHARE = 0.5f;
        RAIL_ICON_DP = 24;
        RAIL_BUTTON_HEIGHT_SHARE = 0.85f;
        CHEVRON_TURN_DEG = 180;
        RAIL_CHEVRON_ROW_DP = 40;
        RAIL_CHEVRON_W_DP = 22;
        RAIL_CHEVRON_H_DP = 11;
        RAIL_CHEVRON_STROKE_DP = 3;
        RAIL_CHEVRON_HALO_DP = 9;
        GLOW_STRENGTH_DEFAULT = 70;
        RING_MIN_PX = 1;
        glowPct = GLOW_STRENGTH_DEFAULT;
        GLOW_STRENGTH_MIN = 0;
        GLOW_STRENGTH_STEP = 5;
        GLOW_REF_PCT = 30;
        GLOW_REF_REACH = 0.67f;
        PANEL_ITEM_STAGGER_MS = 20;
        PANEL_SCALE_FROM = 0.85f;
        BUTTON_PRESS_MS = 100;
        BUTTON_PRESS_SCALE = 0.94f;
        EASE_POWER = 3;
        EASE_STEPS = 40;
        EASE_EPS = 1e-6;
        // FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL | FLAG_WATCH_OUTSIDE_TOUCH. Never FLAG_KEEP_SCREEN_ON (128): ProbeTests checks it.
        QUICK_PANEL_FLAGS = 8 | 32 | 0x00040000;
        // Gravity.CENTER_VERTICAL with LEFT or RIGHT
        WINDOW_GRAVITY_CENTER_LEFT = 0x10 | 0x03;
        WINDOW_GRAVITY_CENTER_RIGHT = 0x10 | 0x05;
        QUICK_Y_DEFAULT = 10;
        BRAND_ICON_GRID = 24f;
        READ_BUFFER_BYTES = 4096;
        ICON_WARNING_LINES = new float[][] {{12, 3, 22, 21}, {22, 21, 2, 21}, {2, 21, 12, 3}, {12, 10, 12, 14.5f}, {12, 17.5f, 12, 18}};
        ICON_STROKE = 1.7f;
        ICON_LEFT = 4f;
        ICON_RIGHT = 20f;
        ICON_SLIDERS = new float[][] {{6f, 9f, 2.2f}, {12f, 15f, 2.2f}, {18f, 8f, 2.2f}};
        ICON_EYE = new float[] {2f, 6f, 22f, 18f, 3f};
        ICON_HUD = new float[] {3f, 7f, 18f, 10f, 2f};
        ICON_NOTE = new float[][] {{9f, 6f, 9f, 18f}, {9f, 6f, 19f, 4f}, {19f, 4f, 19f, 16f}};
        ICON_NOTE_HEADS = new float[][] {{6f, 18f, 3f}, {16f, 16f, 3f}};
        ICON_Z = new float[][] {{11f, 14f, 4f}, {14f, 9f, 5f}, {17f, 3f, 6f}};
        ICON_Z_RISE = 3f;
        RAIL_SCALES = new float[] {0.8f, 1f, 1.2f, 1.4f};
        RAIL_SIZE_DEFAULT = 1;
        PENDING_IMMUTABLE = 0x04000000;
        FIRST_TYPED_FOREGROUND_API = 29;
        NOTIF_ACTIONS_MAX = 3;
        AUDIO_USAGE_NAVIGATION = 12;
        AUDIO_USAGE_WARNING = 4;
        NIGHT_MASK = 0x30;
        NIGHT_YES = 0x20;
        // Intent.FLAG_ACTIVITY_NEW_TASK and FLAG_ACTIVITY_SINGLE_TOP: Settings opens from the service as one instance
        // Gravity.CENTER and Gravity.CENTER_VERTICAL
        CONTENT_VIEW_ID = 0x01020002;
        GRAVITY_CENTER = 0x11;
        GRAVITY_CENTER_VERTICAL = 0x10;
        GRAVITY_CENTER_HORIZONTAL = 0x01;
        GRAVITY_RIGHT_CENTER = 0x15;
        MEASURE_EXACTLY = 1 << 30;
        MEASURE_AT_MOST = Integer.MIN_VALUE;
        MEASURE_UNSPECIFIED = 0;
        GRAVITY_LEFT_CENTER = 0x13;
        GRAVITY_TOP = 0x30;
        GRAVITY_BOTTOM = 0x50;
        GRAVITY_LEFT_BOTTOM = 0x50 | 0x03;
        GRAVITY_RIGHT_TOP = 0x30 | 0x05;
        FOCUS_BLOCK_DESCENDANTS = 0x60000;
        INTENT_NEW_TASK = 0x10000000;
        INTENT_SINGLE_TOP = 0x20000000;
        INTENT_CLEAR_TOP = 0x04000000;

        DEFAULT_MARK_DROP = 2.4f;
        BADGE_RADIUS = 0.15f;
        BADGE_TEXT = 1.6f;
        SIGN_TAG_R = 0.12f;
        SIGN_TAG_COS = 0.70710678f;
        SIGN_TAG_TEXT = 1.4f;
        SIGN_TAG_RING = 0.5f;
        SPEED_BASELINE = 0.62f;
        SPEED_TEXT_SHARE = 0.62f;
        SPEED_LABEL_SHARE = 0.3f;
        BUTTON_BASELINE = 0.64f;
        BUTTON_TEXT_SHARE = 0.8f;
        TILE_LABEL_SHARE = 0.4f;
        RAIL_SMALL_SIGN = 0.78f;
        RAIL_DIM_ALPHA = 0.55f;
        RAIL_BUTTON_SHARE = 0.82f;
        CAPTION_BASELINE = 0.74f;
        SPEED_LINE_BASELINE = 0.76f;
        NOTE_LINE_BASELINE = 0.78f;
        DOT_RISE = 0.32f;

        // Shares of the sign's outer diameter D, from the approved mockup's CSS (S54 item 1)
        RING_WIDTH = 0.09f;
        RING_OUTER = 0.5f;
        GLOW_WIDTH = 0.134f;
        GLOW_STRENGTH = 0.45f;
        GLOW_STEPS = 32;
        GLOW_MAX_STEP = 0.08f;
        PULSE_LOW = 0.55f;
        NUMBER_SIZE = 0.36f;
        NUMBER_MAX_WIDTH = 0.62f;
        MARK_SIZE = 0.085f;

        SCALE_SIGN = 1.3f;
        SCALE_NUMBER = 1.45f;
        SIGN_GROW_MIN = 105;
        SIGN_GROW_MAX = Math.round(SCALE_SIGN * 100);
        NUMBER_GROW_MIN = 105;
        NUMBER_GROW_MAX = Math.round(SCALE_NUMBER * 100);
        GROW_STEP = 5;
        NUMBER_MAX_WIDTH_LARGE = 0.66f;
        SHAKE_AMP = 0.04f;
        SHAKE_CYCLES = 6;
        BLINK_CYCLES = 2;
        BLINK_LOW = 0.25f;
        BLINK_SPLIT = 0.5f;
        DBL_SPEED_MIN = 1;
        DBL_SPEED_MAX = 5;
        DBL_SPEED_DEFAULT = 3;
        DBL_HALF_MS = new long[] {300, 250, 200, 150, 100};
        DBL_SPEED_NAMES = new String[] {"Slow", "Slower", "Normal", "Faster", "Fast"};
        DBL_LOW = 0;
        DBL_LEAD_MS = 400;
        DBL_FLOOR_MS = 1000;
        BORDER_DP = 3;
        HUD_BORDER_PX = 6;
        HUD_BORDER_RADIUS_PX = 24;
        EDGE_STRENGTH_MIN = 10;
        EDGE_STRENGTH_MAX = 100;
        EDGE_STRENGTH_STEP = 10;
        EDGE_STRENGTH_DEFAULT = 50;
        EDGE_STEPS = 32;
        EDGE_DEPTH_MAX = 0.2f;
        EDGE_OUTLINE_MAX = 0.012f;
        EDGE_BAND_MAX = 0.04f;
        EDGE_CORNER_MAX = 0.3f;
        EDGE_BRIGHT_MIN = 0.4f;
        EDGE_TINT_MAX = 0.5f;
        DRIVER_SIDE_RIGHT = true;
        EDGE_WINDOW_ALPHA = 0.8f;
        WINDOW_FILL = -1;
        NO_CHIP = -1;
        // FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS, so it covers the whole
        // screen. Never FLAG_KEEP_SCREEN_ON (128): ProbeTests checks it.
        EDGE_WINDOW_FLAGS = 8 | 16 | 256 | 512;
        // Gravity.TOP | Gravity.LEFT
        EDGE_WINDOW_GRAVITY = 0x30 | 0x03;
        EDGE_DAY = new int[] {0xFFD4242A, 0xFFE8710A, 0xFFE0A100, 0xFFD9C200, 0xFF1EA849, 0xFF2F6BFF, 0xFF4B38D8, 0xFF8B3DFF, 0xFFC21FA8, 0xFFF4F5F7, 0xFF1E4EFF};
        EDGE_NIGHT = new int[] {0xFFE5484D, 0xFFF08A2E, 0xFFEFB62A, 0xFFE8D530, 0xFF34D066, 0xFF5A8CFF, 0xFF7060F0, 0xFFA66BFF, 0xFFD94BC0, 0xFFE9EDF2, 0xFF4270FF};
        EDGE_POLICE_MS = 220L;
        EDGE_POLICE_NOTICE = "Safety notice: Flashing blue and red mimics emergency vehicles and may be distracting or restricted in some regions. Use with caution.";
        LOOKS_MAX = 5;
        PREVIEW_LEN_MIN_S = 5;
        PREVIEW_LEN_MAX_S = 30;
        PREVIEW_LEN_STEP_S = 1;
        PREVIEW_LEN_DEFAULT_S = 5;
        PREVIEW_MARGIN_MS = 2000;
        CHOICE_ROW_MAX = 5;
        PREVIEW_TILE_DP = 220;


        RAIL_WIDTH_DP = 132;
        QUICK_CIRCLE_LOGO_SHARE = 0.50f;
        QUICK_CIRCLE_ICON_SHARE = 0.48f;
        RAIL_PAD_DP = 10;
        RAIL_RADIUS_DP = RADIUS_M_DP;
        PILL_RADIUS_DP = 100;
        PILL_ALPHA_PCT = 80;
        PILL_MAX_WIDTH_PCT = 50;
        PILL_PAD_START_DP = 20;
        PILL_PAD_DP = 8;
        PILL_MARGIN_DP = 12;
        PILL_TEXT_SP = 16;
        PILL_GRAVITY = 0x50 | 0x01;
        SIGN_DP = 104;
        QUICK_BUTTON_DP = Math.round(SIGN_DP / (1 + 2 * GLOW_WIDTH));
        TILE_HEIGHT_DP = 66;
        SPEED_HEIGHT_DP = 62;
        BUTTON_HEIGHT_DP = 76;
        GAP_DP = SPACE_S_DP;
        TILE_TEXT_DP = 30;
        SPEED_TEXT_DP = 30;
        BUTTON_TEXT_DP = 16;
        CAPTION_HEIGHT_DP = 24;
        CAPTION_GAP_DP = 4;
        RAIL_DOT_DP = 8;
        SPEED_LINE_DP = 30;
        SPEED_NOTE_LINE_DP = 22;
        RAIL_SPEED_TEXT_DP = 22;
        RAIL_LINE_DP = 1;

        RAIL_TEXT_FLOOR_DP = 16;
        RAIL_TEXT_MIN_DP = 14;
        QUICK_ROW_TEXT_DP = 18;
        QUICK_MARGIN_FACE_WEIGHT = 3;
        RAIL_BTN_ICON_DP = 24;
        RAIL_BTN_GAP_DP = 2;
        RAIL_BTN_WORD_BASELINE = 0.8f;
        TAB_NO_LIMIT_INK_ALPHA = 0.70f;
        ICON_GEAR_CIRCLES = new float[][] {{12f, 12f, 7f}, {12f, 12f, 2.6f}};
        ICON_GEAR_TEETH = new float[][] {{19f, 12f, 22f, 12f}, {16.95f, 16.95f, 19.07f, 19.07f}, {12f, 19f, 12f, 22f}, {7.05f, 16.95f, 4.93f, 19.07f},
                {5f, 12f, 2f, 12f}, {7.05f, 7.05f, 4.93f, 4.93f}, {12f, 5f, 12f, 2f}, {16.95f, 7.05f, 19.07f, 4.93f}};

        HUD_WIDTH_PX = 1440;
        HUD_HEIGHT_PX = 480;
        HUD_SIGN_PX = 180;
        HUD_SIZE_MIN = 10;
        HUD_SIZE_MAX = 100;
        HUD_DEFAULT_SIZE = 45;
        HUD_SIZE_PRESETS = new int[] {10, 20, 30, 40, 50, 60, 70, 80, 90, 100};
        HUD_X_DEFAULT = 0;
        HUD_Y_PRESET = 36;
        HUD_Y_PRESET_OLD = 45;
        HUD_STEP_PCT = 1;
        HUD_GEAR_GAP_PX = 20;
        HUD_SIGNAL_W_PX = 64;
        HUD_SIGNAL_H_PX = 56;
        HUD_SIGNAL_HEAD_PX = 32;
        HUD_SIGNAL_SHAFT_PX = 28;
        HUD_SIGNAL_MIN_PX = 24;
        HUD_SIGNAL_GAP_PX = 20;
        HUD_SIGNAL_LINE_PX = 1.5f;
        CAR_ACCEL_DEPTH = 0x00101400;
        CAR_BRAKE_DEPTH = 0x00101300;
        CAR_POWER_FLOW = 0x24010100;
        POWER_REGEN_CODES = new int[] {0x24010115, 0x24010116, 0x24010117, 0x2401010A, 0x2401010B, 0x2401010C};
        POWER_POLL_MS = 200;
        CHARGE_MIN_AMPS = 0.5;
        CHARGE_START_READS = 2;
        CHARGE_END_READS = 2;
        CHARGE_WAIT_DEFAULT_MS = 5 * 60_000L;
        CHARGE_WAIT_MAX_MS = 30 * 60_000L;
        CHARGE_PLUG_WAIT_DEFAULT_MS = 12 * 3_600_000L;
        CHARGE_PLUG_WAIT_MAX_MS = 24 * 3_600_000L;
        CHARGE_PLUG_OFF_MS = 2 * 60_000L;
        CHARGE_LOST_MS = 30 * 60_000L;
        CHARGE_CAP_MS = 24 * 3_600_000L;
        CHARGE_DONE_MS = 10 * 60_000L;
        CHARGE_HOLD_MS = 24 * 3_600_000L;
        CHARGE_STEP_MS = 15_000;
        CHARGE_GAP_NEAR_MS = 2 * 60_000L;
        CHARGE_KW_STEP = 0.05;
        CHARGE_PCT_HALF = 0.5;
        CHARGE_CHARGER_DIGIT = 0.05;
        CHARGE_SHOW_POINTS = 10;
        CHARGE_NO_READING = 255;
        CHARGE_MS_PER_HOUR = 3_600_000;
        CHARGE_MINUTE_MS = 60_000L;
        CHARGE_SECOND_MS = 1000L;
        CHARGE_INDEX_FIELDS = 31;
        CHARGE_REGIONAL_FIRST = 0x1F1E6;
        CHARGE_REGIONAL_LAST = 0x1F1FF;
        CHARGE_TYPE_FORMAT = Character.FORMAT;
        CHARGE_NO_START = Long.MIN_VALUE;
        CHARGE_TYPE_MODIFIER = Character.MODIFIER_SYMBOL;
        CHARGE_OLD_INDEX_FIELDS = 16;
        CHARGE_PROVIDER_CHARS = 24;
        CHARGE_COPY_BYTES = 8192;
        CHARGE_CACHE_TRACES = 2;
        CHARGE_TEN = 10;
        CHARGE_HOUR_MS = 3_600_000L;
        CHARGE_W_PER_KW = 1000;
        CHARGE_PHASES = 3;
        CHARGE_PERCENT = 100;
        CHARGE_RATIO_CAP = 9.99;
        CHARGE_MAX_VOLTS = 1000;
        CHARGE_MAX_AMPS = 700;
        CHARGE_MAX_KW = 400;
        CHARGE_FLUSH_MS = 30_000;
        CHARGE_RESUME_MS = 30 * 60_000L;
        CHARGE_KEEP_OPTIONS = new int[] {30, 90, 180, 365, 0};
        CHARGE_KEEP_DEFAULT = 90;
        CHARGE_KEEP_UNLIMITED = 0;
        CHARGE_BATCH_REST_MS = 5;
        CHARGE_ARCHIVE_STEP = 3;
        CHARGE_HIST_COLS = new int[] {270, 140, 180, 115, 130, 105, 160};
        CHARGE_HIST_ARCH_COLS = new int[] {280, 150, 200, 130, 150};
        CHARGE_HIST_GAP_DP = 14;
        CHARGE_HIST_ROW_H_DP = 84;
        CHARGE_HIST_MONTH_H_DP = 64;
        CHARGE_HIST_MINI_MIN_DP = 120;
        CHARGE_FIELD_CHARS = 40;
        CHARGE_POLL_MS = 5_000L;
        CHARGE_SLOW_MS = 60_000L;
        CHARGE_STATE_MS = 30_000L;
        CHARGE_WATCH_MS = 10_000L;
        CHARGE_WATCH_PARKED_MS = 5_000L;
        CHARGE_WATCH_PLUGGED_MS = 2_000L;
        CHARGE_CHECK_MS = 20_000L;
        CHARGE_NOTE_MS = 30_000L;
        CHARGE_ASK_AGAIN_MS = 5 * 60_000L;
        CHARGE_SLACK_MS = 500L;
        CHARGE_TRIP_RETRY_MS = 30_000L;
        CHARGE_LIVE_MS = 3 * 60_000L;
        CHARGE_PAGE_MS = 2_000L;
        CHARGE_ABOUT_MS = 1_000L;
        CHARGE_MILLI = 1000;
        CHARGE_KIB = 1024;
        ICON_PLUG = 9;
        ICON_BSM = 10;
        CHARGE_RECORD_FIELDS = 6;
        CHARGE_STALE_MS = 3 * CHARGE_POLL_MS;
        CHARGE_GLIDE_MS = 400;
        CHARGE_ROLL_MS = 300;
        CHARGE_END_MS = 800;
        CHARGE_GLOW_MS = 1_600;
        CHARGE_BREATH_MS = 2_000;
        CHARGE_LIGHT_FAST_MS = 1_600;
        CHARGE_LIGHT_MID_MS = 2_400;
        CHARGE_LIGHT_SLOW_MS = 4_000;
        CHARGE_FAST_KW = 100;
        CHARGE_MID_KW = 22;
        CHARGE_LEFT_MIN_MS = 2 * 60_000L;
        CHARGE_LEFT_MAX_MS = 30 * 60_000L;
        CHARGE_LEFT_RISE_PCT = 1;
        CHARGE_LEFT_HIDE_H = 99;
        CHARGE_NO_LEFT = -1;
        CHARGE_REACHED_POINTS = 0.5;
        CHARGE_MINUTE_STEPS = new int[] {1, 2, 5, 10, 15, 30, 60, 120};
        CHARGE_GRID_LABELS_MAX = 12;
        CHARGE_GRID_LABEL_GAP_DP = 48;
        CHARGE_LIGHT_WIDTH_PCT = 30;
        CHARGE_LIGHT_TRAVEL_PCT = 130;
        CHARGE_BREATH_LOW_PCT = 35;
        CHARGE_GLOW_DP = 12;
        CHARGE_GLOW_STEPS = 4;
        CHARGE_GLOW_ALPHA = 200;
        CHARGE_TIP_PULSE_DP = 16;
        CHARGE_HEAD_SP = 18;
        CHARGE_UNIT_PCT = 75;
        CHARGE_SOC_SP = 48;
        CHARGE_SOC_UNIT_SP = 22;
        CHARGE_BAR_H_DP = 56;
        CHARGE_BAR_R_DP = 12;
        CHARGE_BAR_LABEL_H_DP = 20;
        CHARGE_PILL_H_DP = 32;
        CHARGE_STRIP_H_DP = 64;
        CHARGE_EFF_BAR_H_DP = 34;
        CHARGE_INFO_DP = 48;
        CHARGE_TILE_R_DP = 12;
        CHARGE_RGB_MASK = 0x00FFFFFF;
        CHARGE_ALPHA_SHIFT = 24;
        CHARGE_TIP_ALPHA = 102;
        CHARGE_PEAK_PLATE_ALPHA = 140;
        CHARGE_STALE_PCT = 45;
        CHARGE_WAS_PCT = 45;
        CHARGE_LIGHT_ALPHA_PCT = 45;
        CHARGE_HOUR_FIELD = java.util.Calendar.HOUR_OF_DAY;
        CHARGE_MINUTE_FIELD = java.util.Calendar.MINUTE;
        CHARGE_NICE_SLACK = 1e-9;
        CHARGE_CAP_MIN_KWH = 20;
        CHARGE_CAP_MAX_KWH = 150;
        CHARGE_CAP_STEP_KWH = 0.5;
        CHARGE_CAP_START_KWH = 100;
        CHARGE_LATE_ASKS = 15;
        CHARGE_HALF_UP_SLACK = 1e-7;
        CHARGE_CAR_RAW_MIN = 140;
        CHARGE_CAR_RAW_MAX = 155;
        CHARGE_PACK_VOLTS = 685;
        CHARGE_PANEL_W_DP = 536;
        CHARGE_AXIS_W_DP = 56;
        CHARGE_PLOT_PAD_DP = 12;
        CHARGE_PLOT_TOP_DP = 28;
        CHARGE_PLOT_BOTTOM_DP = 32;
        CHARGE_LINE_DP = 2;
        CHARGE_GRID_DP = 1;
        CHARGE_PLOT_TEXT_SP = 14;
        CHARGE_DOT_DP = 5;
        CHARGE_PLOT_MIN_H_DP = 280;
        CHARGE_FILL_ALPHA_PCT = 28;
        CHARGE_MINI_H_DP = 56;
        CHARGE_HISTORY_MINI_W_DP = 220;
        CHARGE_MINI_PAD_DP = 6;
        CHARGE_MINI_FILL_ALPHA = 48;
        CHARGE_MINI_TEXT_SP = 11;
        CHARGE_CARD_LEFT_DP = 424;
        CHARGE_CARD_GAP_DP = SPACE_L_DP;
        CHARGE_CARD_CHART_H_DP = 152;
        CHARGE_CARD_FIGURE_SP = 34;
        CHARGE_CARD_FIGURE_MIN_SP = 22;
        CHARGE_CARD_CAPTION_SP = 16;
        CHARGE_CARD_FIGURE_GAP_DP = 24;
        CHARGE_CARD_LABEL_SP = 14;
        CHARGE_CARD_PEAK_R_DP = 5;
        CHARGE_CARD_RING_DP = 2;
        CHARGE_CARD_LABEL_GAP_DP = SPACE_XS_DP;
        CHARGE_CARD_PEAK_SHARE = 0.8;
        CHARGE_CARD_BIG_POINTS = 2;
        CHARGE_CARD_TAP_DP = TOUCH_FLOOR_DP;
        CHARGE_CARD_UNIT_SP = 20;
        CHARGE_CARD_UNIT_GAP_DP = 5;
        SPRINT_QUICK_FIRST = 60;
        SPRINT_QUICK_SECOND = 100;
        SPRINT_QUICK_MIN_DP = 64;
        SPRINT_QUICK_ARROW_DP = TOUCH_FLOOR_DP;
        SPRINT_QUICK_MARK_DP = 2;
        PILL_FILL_PCT = 22;
        SIGN_GROUP_INSET_DP = SPACE_L_DP;
        CHARGE_INPUT_W_DP = 150;
        CHARGE_INPUT_WIDE_DP = 200;
        CHARGE_TICK_DP = 4;
        CHARGE_SHARE_POINTS = 24;
        CHARGE_QR_SIDE_DP = 360;
        CHARGE_QR_QUIET = 4;
        CHARGE_QR_CARD_W_DP = 760;
        CHARGE_QR_SCRIM = 0xCC000000;
        POWER_GLIDE_MS = 240;
        POWER_ZERO_SHARE = 0.02;
        POWER_SNAP = 0.005;
        POWER_SENTINEL = 255;
        POWER_SMOOTH_MS = new long[] {0, 150, 500};
        POWER_SMOOTH_NAMES = new String[] {"Off", "Light", "Strong"};
        POWER_ORIENT_NAMES = new String[] {"Horizontal", "Vertical"};
        POWER_CORNER_NAMES = new String[] {"Round", "Square"};
        POWER_STYLE_NAMES = new String[] {"Solid", "Segmented"};
        POWER_FILL_NAMES = new String[] {"Step", "Smooth"};
        POWER_COLOUR_NAMES = new String[] {"Green", "Blue", "Amber", "Red", "White"};
        POWER_COLOURS = new int[] {0xFF00C853, 0xFF2979FF, 0xFFE0A100, 0xFFE02A30, 0xFFFFFFFF};
        POWER_ACCEL_COLOUR_DEFAULT = 0;
        POWER_REGEN_COLOUR_DEFAULT = 1;
        POWER_FULL_MIN = 5;
        POWER_FULL_MAX = 100;
        POWER_FULL_STEP = 5;
        POWER_FULL_DEFAULT = 100;
        POWER_BRAKE_FULL = 20;
        POWER_BRAKE_FULL_MIN = 5;
        POWER_BRAKE_FULL_MAX = 100;
        POWER_BRAKE_FULL_STEP = 5;
        POWER_REGEN_ON_PCT = 30;
        POWER_REGEN_ON_MIN = 10;
        POWER_REGEN_ON_MAX = 100;
        POWER_REGEN_ON_STEP = 5;
        POWER_REGEN_EST_NAMES = new String[] {"Off", "A Slowing", "B Pedal lift", "C Blend", "D Power"};
        POWER_REGEN_EST_DEFAULT = 3;
        POWER_REGEN_AFULL_MIN = 5;
        POWER_REGEN_AFULL_MAX = 30;
        POWER_REGEN_AFULL_STEP = 1;
        POWER_REGEN_AFULL_DEFAULT = 15;
        POWER_REGEN_LIFT_MIN = 5;
        POWER_REGEN_LIFT_MAX = 40;
        POWER_REGEN_LIFT_STEP = 1;
        POWER_REGEN_LIFT_DEFAULT = 15;
        POWER_REGEN_TAU_MIN = 2;
        POWER_REGEN_TAU_MAX = 20;
        POWER_REGEN_TAU_STEP = 1;
        POWER_REGEN_TAU_DEFAULT = 10;
        POWER_REGEN_MASS_MIN = 1800;
        POWER_REGEN_MASS_MAX = 3000;
        POWER_REGEN_MASS_STEP = 50;
        POWER_REGEN_MASS_DEFAULT = 2400;
        POWER_REGEN_KW_MIN = 50;
        POWER_REGEN_KW_MAX = 200;
        POWER_REGEN_KW_STEP = 5;
        POWER_REGEN_KW_DEFAULT = 100;
        POWER_REGEN_G_STEP = 0.01;
        POWER_REGEN_TAU_UNIT_S = 0.1;
        POWER_REGEN_GRAVITY = 9.80665;
        POWER_REGEN_KMH_PER_MPS = 3.6;
        POWER_REGEN_COAST_BASE_G = 0.010;
        POWER_REGEN_COAST_V2_G = 1.6e-6;
        POWER_REGEN_MARGIN_G = 0.01;
        POWER_REGEN_B_FULL_KMH = 30;
        POWER_REGEN_HOLD_MS = 1000;
        POWER_REGEN_B_ATTACK_MS = 150;
        POWER_REGEN_B_RELEASE_MS = 500;
        POWER_REGEN_FLOOR = 0.1;
        POWER_REGEN_BLEND = 0.5;
        POWER_REGEN_W_PER_KW = 1000;
        POWER_REGEN_DECIMAL = 10;
        POWER_TRACK_MIN = 0;
        POWER_TRACK_MAX = 100;
        POWER_TRACK_STEP = 5;
        POWER_TRACK_DEFAULT = 35;
        POWER_VIS_MIN = 0;
        POWER_VIS_MAX = 100;
        POWER_VIS_STEP = 10;
        POWER_VIS_HUD_DEFAULT = 30;
        POWER_VIS_SCREEN_DEFAULT = 0;
        POWER_VIS_CEIL = new double[] {1.0, 0.65, 0.5, 0.15};
        ITEM_OPACITY_MIN = 30;
        ITEM_OPACITY_MAX = 100;
        ITEM_OPACITY_STEP = 10;
        ITEM_OPACITY_DEFAULT = 100;
        SIGN_NO_LIMIT_MS = 3000;
        SIGN_FADE_IN_MS = 300;
        SIGN_FADE_SAMPLE_MS = 1500;
        SIGN_FADE_FLOOR = 10;
        SIGN_FADE_TO_MIN = 10;
        SIGN_FADE_TO_MAX = 90;
        SIGN_FADE_TO_STEP = 10;
        SIGN_NOT_OVER_FADE_DEFAULT = 60;
        SIGN_SAME_FADE_DEFAULT = 40;
        SIGN_NOT_OVER_S_MIN = 1;
        SIGN_NOT_OVER_S_MAX = 60;
        SIGN_NOT_OVER_S_STEP = 1;
        SIGN_NOT_OVER_S_DEFAULT = 5;
        SIGN_SAME_S_MIN = 5;
        SIGN_SAME_S_MAX = 300;
        SIGN_SAME_S_STEP = 5;
        SIGN_SAME_S_DEFAULT = 30;
        SIGN_ROLL_MS = 1500;
        SIGN_ROLL_STEP_MS = 260;
        SIGN_ROLL_MAX_MS = 3200;
        SIGN_ROLL_FIT_MS = 130;
        SIGN_ROLL_GAP = 0.12f;
        SIGN_ROLL_CLEAR = 0.02f;
        SIGN_ROLL_MIN_SCALE = 0.85f;
        SIGN_ROLL_STEP_KMH = 10;
        SIGN_ROLL_MAX_STEPS = 12;
        SIGN_ROLL_HOLD_MS = 700;
        SIGN_ROLL_SAMPLE_FROM = 60;
        SIGN_ROLL_SAMPLE = 90;
        LIMIT_DEMO_SCRIPT = new int[] {60, 80, 100, 80, 60};
        LIMIT_DEMO_HOLD_MS = 2000;
        LIMIT_DEMO_SAME_S = 1;
        SIGN_ROLL_NAMES = new String[] {"One step", "Through the numbers"};
        SIGN_ROLL_DEFAULT = 0;
        SIGN_ROLL_NO_MARK = 1e30f;
        SIGN_ROLL_SIDE = 4;
        SIGN_ROLL_CLIP_SIDE = 2;
        SIGN_ROLL_DIGITS = "0123456789";
        SIGN_ROLL_REF = 100;
        SIGN_ROLL_KEY = 65537;
        SIGN_ROLL_OVERSHOOT = 0.02f;
        SIGN_ROLL_GROW_SCALE = 1.20f;
        SIGN_ROLL_TEXT_OPS = 12;
        POWER_KEY_W_DP = 240;
        POWER_KEY_H_DP = 24;
        POWER_KEY_ACCEL_PCT = 70;
        POWER_KEY_REGEN_PCT = 40;
        HALF_DIV = 2;
        CHIME_GRID_COLS_MAX = 5;
        QUICK_GRID_COLS = 4;
        QUICK_CHOICE_COLS = 5;
        POWER_LEN_DP_MIN = 96;
        POWER_LEN_DP_MAX = 720;
        POWER_LEN_DP_STEP = 8;
        POWER_LEN_DP_DEFAULT = 280;
        POWER_THICK_DP_MIN = 1;
        POWER_THICK_DP_MAX = 96;
        POWER_THICK_DP_STEP = 1;
        POWER_THICK_DP_DEFAULT = 24;
        POWER_HUD_LEN_MIN = 120;
        POWER_HUD_LEN_MAX = 600;
        POWER_HUD_LEN_STEP = 10;
        POWER_HUD_LEN_DEFAULT = 360;
        POWER_HUD_THICK_MIN = 1;
        POWER_HUD_THICK_MAX = 44;
        POWER_HUD_THICK_STEP = 1;
        POWER_HUD_THICK_DEFAULT = 28;
        POWER_SEGMENTS = 10;
        POWER_GAP_PCT = 12;
        POWER_RADIUS_PCT = 50;
        POWER_GAP_PITCH_PCT = 25;
        POWER_CELLS_MIN_PX = 3;
        POWER_FLOAT_X_DEFAULT = 5000;
        POWER_FLOAT_Y_DEFAULT = 8500;
        POWER_FLOAT_METER_X_DEFAULT = 5000;
        POWER_FLOAT_METER_Y_DEFAULT = 5000;
        POWER_FLOAT_VERT_X_DEFAULT = 9000;
        POWER_FLOAT_VERT_Y_DEFAULT = 5000;
        POWER_HUD_VERT_DEFAULT_ACROSS = 465;
        POWER_HUD_VERT_DEFAULT_ACROSS_NAV = 280;
        POWER_HUD_VERT_DEFAULT_DOWN = 85;
        POWER_SLOT_VERTICAL_BAR = 28;
        POWER_CONTROLS_HIDE_MS = 4000;
        POWER_STRIP_BTN_W_DP = 88;
        POWER_STRIP_BTN_H_DP = 72;
        POWER_STRIP_GAP_DP = 8;
        POWER_STRIP_LABELS = new String[] {"Minimize", "Settings", "Close", "Restore"};
        POWER_MINI_LEN_PCT = 40;
        POWER_MINI_THICK_PCT = 50;
        POWER_MINI_THICK_MIN_DP = 6;
        POWER_MINI_LEN_DEFAULT_DP = 160;
        POWER_MINI_THICK_DEFAULT_DP = 14;
        POWER_STRIP_ICONS = new float[][][] {{{6f, 18f, 18f, 18f}}, {{6f, 6f, 18f, 18f}, {18f, 6f, 6f, 18f}}, {{6f, 6f, 18f, 6f}, {18f, 6f, 18f, 18f}, {18f, 18f, 6f, 18f}, {6f, 18f, 6f, 6f}}};
        POWER_PREVIEW_ACCEL_PCT = 60;
        POWER_PREVIEW_FIT = 0.9f;
        POWER_ALPHA_KEEP = 0x00FFFFFF;
        POWER_ALPHA_SHIFT = 24;
        POWER_METER_SIZE_MIN = 120;
        POWER_METER_SIZE_MAX = 480;
        POWER_METER_SIZE_STEP = 8;
        POWER_METER_SIZE_DEFAULT = 200;
        POWER_METER_HUD_MIN = 80;
        POWER_METER_HUD_MAX = 300;
        POWER_METER_HUD_STEP = 4;
        POWER_METER_HUD_DEFAULT = 140;
        POWER_METER_UP_DEG = 90;
        POWER_METER_W = 240;
        POWER_METER_H = 168;
        POWER_METER_ASPECT_PCT = 70;
        POWER_METER_CX = 120;
        POWER_METER_CY = 118;
        POWER_METER_R = 80;
        POWER_METER_STROKE = 18;
        POWER_METER_START = -115;
        POWER_METER_SWEEP = 230;
        POWER_METER_RED_R = 98;
        POWER_METER_RED_W = 3;
        POWER_METER_RED_START = 0.85;
        POWER_METER_TICKS = 8;
        POWER_METER_TICK_R0 = 92;
        POWER_METER_TICK_R_ODD = 96;
        POWER_METER_TICK_R_EVEN = 100;
        POWER_METER_TICK_W_ODD = 1;
        POWER_METER_TICK_W_EVEN = 1.8f;
        POWER_METER_PEAK_R0 = 69;
        POWER_METER_PEAK_R1 = 91;
        POWER_METER_PEAK_W = 2.4f;
        POWER_METER_FLAG_R = 104;
        POWER_METER_FLAG_HALF = 6;
        POWER_PEAK_MIN = 0.03;
        POWER_PEAK_HOLD_MS = 1500;
        POWER_PEAK_FALL = 0.6;
        POWER_METER_FIGURE_SIZE = 40;
        POWER_METER_FIGURE_DY = -6;
        POWER_METER_PEAK_SIZE = 10;
        POWER_METER_PEAK_DY = 16;
        POWER_METER_SIDE_SIZE = 9;
        POWER_METER_SIDE_DX = 84;
        POWER_METER_SIDE_DY = 34;
        POWER_METER_MIN_TEXT_PX = 14;
        POWER_METER_CHAR_W = 0.62f;
        POWER_METER_CAP_W = 0.7f;
        POWER_METER_CAPITALS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        POWER_METER_ASCENT = 0.8f;
        POWER_METER_DESCENT = 0.22f;
        POWER_METER_PEAK_TEXT = "PEAK ";
        POWER_METER_CHARGE_TEXT = "CHG";
        POWER_METER_POWER_TEXT = "PWR";
        POWER_METER_INK = new int[] {0xFF1B2330, 0xFFE9EDF2};
        POWER_METER_MUTED = new int[] {0xFF5B6574, 0xFF9AA3B0};
        POWER_METER_RED = new int[] {0xFFD02027, 0xFFE02A30};
        POWER_EDGE_THICK_MIN = 1;
        POWER_EDGE_THICK_MAX = 60;
        POWER_EDGE_THICK_STEP = 1;
        POWER_EDGE_THICK_DEFAULT = 14;
        POWER_EDGE_LEN_MIN = 20;
        POWER_EDGE_LEN_MAX = 100;
        POWER_EDGE_LEN_STEP = 5;
        POWER_EDGE_LEN_DEFAULT = 100;
        POWER_EDGE_POS_MIN = -50;
        POWER_EDGE_POS_MAX = 50;
        POWER_EDGE_POS_STEP = 1;
        POWER_EDGE_POS_DEFAULT = 0;
        POWER_EDGE_STR_MIN = 10;
        POWER_EDGE_STR_MAX = 150;
        POWER_EDGE_STR_STEP = 10;
        POWER_EDGE_STR_DEFAULT = 100;
        POWER_EDGE_REACH_MIN = 25;
        POWER_EDGE_REACH_MAX = 250;
        POWER_EDGE_REACH_STEP = 25;
        POWER_EDGE_REACH_DEFAULT = 100;
        POWER_SEGMENTS_MIN = 4;
        POWER_SEGMENTS_MAX = 30;
        POWER_SEGMENTS_STEP = 1;
        POWER_EDGE_NAMES = new String[] {"Bottom", "Top"};
        POWER_LOOK_KINDS = new int[] {0, 1, 2, 2, 2, 2, 2, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1};
        POWER_LOOK_NAMES = new String[] {"Bar", "Motorsport sweep", "Edge fill", "Whole-edge brightness", "Split soft edge", "Two edges", "LED segments", "Dial 270", "Half-moon", "Zoned sweep", "Vertical bar gauge",
            "Twin dials", "Digital and needle", "Minimal arc", "Segmented arc", "Shift-light strip", "Split circle", "Eco arc", "Ruler gauge", "Concentric rings", "Dot-matrix arc", "Aviation tape", "Glow ring", "Light blade",
            "Chevron stack", "Orbit comet", "Tape ladder", "Tape drum"};
        POWER_LOOK_ZONED = 9;
        POWER_LOOK_VERTICAL = 10;
        POWER_LOOK_TWIN = 11;
        POWER_LOOK_DIGITAL = 12;
        POWER_LOOK_MINIMAL = 13;
        POWER_LOOK_SEGMENTED = 14;
        POWER_LOOK_SHIFT = 15;
        POWER_LOOK_SPLIT = 16;
        POWER_LOOK_ECO = 17;
        POWER_LOOK_RULER = 18;
        POWER_LOOK_RINGS = 19;
        POWER_LOOK_MATRIX = 20;
        POWER_LOOK_TAPE = 21;
        POWER_LOOK_GLOWRING = 22;
        POWER_LOOK_BLADE = 23;
        POWER_LOOK_CHEVRON = 24;
        POWER_LOOK_ORBIT = 25;
        POWER_LOOK_LADDER = 26;
        POWER_LOOK_DRUM = 27;
        POWER_LOOK_VERTICAL_IDS = new int[] {POWER_LOOK_VERTICAL, POWER_LOOK_TAPE, POWER_LOOK_LADDER, POWER_LOOK_DRUM};
        POWER_M_BOARD = new float[][] {{200, 200}, {240, 146}, {220, 166}, {100, 240}, {280, 146}, {240, 120}, {200, 128}, {200, 200}, {300, 70}, {200, 200}, {220, 140}, {320, 84}, {200, 200}, {220, 168}, {142, 200}, {200, 200},
            {320, 84}, {316, 94}, {200, 200}, {142, 200}, {142, 200}};
        POWER_M_DIAL = new float[] {100, 100, -135, 135, 80, 2.5f, 6, 60, 64, 70, 2, 1, 47, 9, 60, 10, 1.6f, 6, 1.8f, 24, 11, 34, 166, 184};
        POWER_M_HALF = new float[] {120, 120, -90, 90, 88, 26, 70, 106, 104, 112, 109, 74, 1.6f, 6, 1.8f, 30, 11, 34, 206, 134, 15, 98};
        POWER_M_ZONED = new float[] {110, 102, -120, 120, 76, 12, 68, 84, 88, 94, 1.5f, 22, 86, 100, 6, 20, 96, 12, 118, 2, 0.28f};
        POWER_M_VERTICAL = new float[] {18, 26, 24, 216, 5, 16, 0.05f, 0.35f, 4, 6, 16, 11, 20, 9, 15, 7, 24, 9, 10, 230, 10, 1.2f};
        POWER_M_TWIN = new float[] {-100, 100, 92, 52, 7, 58, 64, 1.8f, 1, 34, 11, 48, 8, 1.6f, 6, 1.8f, 20, 75, 205};
        POWER_M_DIGITAL = new float[] {64, 92, -90, 90, 48, 5, 52, 54, 58, 1, 42, 1.6f, 6, 1.8f, 20, 178, 48, 52, 86, 12, 130, 102, 96, 6};
        POWER_M_MINIMAL = new float[] {100, 96, -100, 100, 78, 3, 4, 68, 72, 1.5f, 8, 3, 26, 34, 92, 118, 11};
        POWER_M_SEGMENTED = new float[] {100, 100, -135, 135, 78, 13, 27, 1.2f, 60, 72, 2, 40, 98, 130, 11, 24};
        POWER_M_SHIFT = new float[] {21, 15, 13.6f, 22, 5.6f, 8, 0.18f, 17, 19, 34, 40, 1.2f, 50, 9, 63, 9, 22, 278, 22};
        POWER_M_SPLIT = new float[] {100, 100, 78, 13, 7, 10, 15, 13, 5.5f, 2, 54, 9, 66, 95, 2, 34, 96, 122, 10, 24};
        POWER_M_ECO = new float[] {110, 112, -100, 100, 84, 13, 0.5f, 0.7f, 21, 17, 0.16f, 104, 18, 128, 11, 26};
        POWER_M_RULER = new float[] {14, 292, 30, 16, 5, 13, 0.05f, 0.35f, 40, 2, 12, 6, 24, 9, 4, 6, 14, 2, 26, 10, 9, 5, 10, 8, 24};
        POWER_M_RINGS = new float[] {100, 100, -135, 135, 86, 62, 13, 5, 3, 1, 2.5f, 1.8f, 190, 10, 70, 130, 30, 97, 120, 9};
        POWER_M_MATRIX = new float[] {110, 112, -120, 120, 4, 88, 12, 3.2f, 0.2f, 8.5f, 1.25f, 40, 98, 1.2f, 0.45f, 30, 108, 130, 9, 34};
        // ladder: pointer y, tape per unit, fade in, fade out, label x (right edge), label size, major x0, minor x0, tick x1, lit major x0, lit minor x0, lit x1, major w, minor w, lit major w, lit minor w, head x0, head x1, head w, zero x0, zero x1, zero w, pointer tip x, pointer base x, pointer half, figure x, figure size, word x, word dy, word size, glow r, compact x shift
        POWER_M_LADDER = new float[] {100, 190, 60, 94, 37, 14, 43, 51, 59, 41, 47, 69, 2.2f, 1.3f, 3.4f, 2.6f, 39, 71, 3.6f, 39, 71, 3, 74, 85, 7, 89, 26, 90, 28, 10, 22, -19};
        // drum: pointer y, tape per unit, fade in, fade out, label x (centre), label size, label max w, strip left x, strip w, strip right x, major l x0, x1, major r x0, x1, minor l x0, x1, minor r x0, x1, zero l x0, x1, zero r x0, x1, caret l tip, base, caret r tip, base, major w, minor w, zero w, caret half, figure x, figure size, word x, word dy, word size, gap ramp, gap pad, glow r, caret min length, figure to caret gap
        POWER_M_DRUM = new float[] {100, 190, 60, 94, 71, 14, 58, 3, 6, 133, 12, 28, 114, 130, 12, 20, 122, 130, 3, 30, 112, 139, 40, 30, 102, 112, 2.4f, 1.4f, 3, 6, 71, 30, 71, 31, 10, 14, 2, 20, 2, 1};
        POWER_M_TAPE = new float[] {100, 190, 60, 94, 39, 14, 43, 51, 59, 2.4f, 1.4f, 63, 6, 41, 71, 3, 73, 84, 7, 88, 26, 89, 28, 10, 22, -20};
        POWER_M_GLOWRING = new float[] {100, 100, 76, -135, 135, 1.6f, 62, 0.8f, 0.6f, 13, 19, 16, 1.2f, 0.8f, 5, 3, 16, 24, 12, 4, 0.05f, 0.09f, 0.35f, 20, 66, 86, 1.4f, 0.7f, 34, 96, 122, 10, 184, 9, 36, 164, 9};
        POWER_M_BLADE = new float[] {18, 284, 26, 14, 6, 13, 0.05f, 0.35f, 2, 0.6f, 2, 1.2f, 0.28f, 26, 3.4f, 3, 4, 12, 18, 15, 28, 9, 8, 9, 24};
        POWER_M_CHEVRON = new float[] {20, 20, 13.8f, 34, 13, 4, 9, 3.2f, 1.8f, 0.5f, 0.5f, 1.5f, 0.8f, 0.22f, 14, 54, 1.2f, 0.6f, 56, 61, 71, 9, 86, 9, 26, 38, 278};
        POWER_M_ORBIT = new float[] {100, 100, 74, -135, 135, 1.2f, 3, 7, 58, 0.8f, 0.7f, 1.4f, 10, 13, 16, 1.2f, 0.8f, 1.6f, 0.6f, 8, 1.2f, 3.6f, 1.4f, 2.3f, 0.1f, 0.24f, 0.55f, 1, 22, 4.4f, 3, 66, 82, 1.2f, 0.6f, 32, 96, 120, 10, 186, 9, 38, 162};
        POWER_M_ZONES = new double[][] {{0, 0.5}, {0.5, 0.8}, {0.8, 0.93}, {0.93, 1}};
        POWER_M_SCALE = new String[] {"100", "50", "0", "50", "100"};
        POWER_M_CHANNEL_SHIFTS = new int[] {16, 8, 0};
        POWER_METER_BG = new int[] {0xFFFCFBF9, 0xFF151D22};
        POWER_M_AMBER = 0xFFE0A100;
        POWER_M_ECO_GREEN = 0xFF63CF92;
        POWER_M_WHITE = 0xFFFFFFFF;
        POWER_M_TICKS = 8;
        POWER_M_ZERO_AT = 0.5;
        POWER_M_OPS_MAX = 600;
        POWER_M_MIN_DEG = 0.05;
        POWER_M_MIN_LEN = 0.4;
        POWER_M_EPS = 0.001;
        POWER_M_END_STEP_DEG = 4;
        POWER_M_END_LAP_DEG = 0.35;
        POWER_M_END_STEP_LEN = 4;
        POWER_M_END_LAP_LEN = 0.35;
        POWER_M_HALO_RINGS = 6;
        POWER_M_HALO_LAYER = 0.14;
        POWER_M_HALO_CORE = 0.9;
        POWER_M_HALO_CORE_R = 0.22;
        POWER_M_HALO_MIN_PX = 2;
        POWER_M_GLOW_BASE = 0.7;
        POWER_M_GLOW_GROW = 0.6;
        POWER_M_GLOW_MIN = 0.01;
        POWER_METER_GLOW_R = 26;
        POWER_M_MARKER_MIN = 0.01;
        POWER_M_CENTRE_GAP = 0.9;
        POWER_M_LEAD = 0.55;
        POWER_M_TICK_W = 1.8f;
        POWER_M_TAPE_MINOR_MIN_PX = 4;
        POWER_M_TAPE_ALPHA_MIN = 0.01;
        POWER_M_TAPE_FIT = "100";
        POWER_M_TAPE_STEP = 0.05;
        POWER_M_TAPE_MAJOR = 5;
        POWER_M_ZONE_HIGH = 0.6;
        POWER_M_ZONE_WARN = 0.8;
        POWER_M_ZONE_TOP = 0.93;
        POWER_M_ECO_LIMIT = 0.4;
        POWER_M_ECO_MAX = 0.85;
        POWER_M_FULL_TURN = 360;
        POWER_M_HALF_TURN = 180;
        POWER_M_QUARTER = 90;
        POWER_M_QUARTER_3 = 270;
        POWER_M_IDLE = "IDLE";
        POWER_M_READY = "READY";
        POWER_M_POWER_WORD = "POWER";
        POWER_M_CHARGE_WORD = "CHARGE";
        POWER_M_ECO_WORD = "ECO";
        POWER_M_MAX_WORD = "MAX";
        POWER_M_PERCENT = "%";
        POWER_M_PERCENT_WORD = " %";
        POWER_M_POWER_LABEL = "POWER";
        POWER_M_REGEN_LABEL = "REGEN";
        POWER_RISE_GLOW_MS = 300;
        POWER_RISE_FULL = 0.4;
        POWER_RISE_MIN = 0.02;
        POWER_RISE_KEEP = 64;
        POWER_METER_ONLY_NOTE = "Glow while rising applies to analog meters only";
        POWER_RISE_STR_MIN = 10;
        POWER_RISE_STR_MAX = 150;
        POWER_RISE_STR_STEP = 10;
        POWER_RISE_STR_DEFAULT = 100;
        POWER_RISE_DEMO = 0.8;
        POWER_SHOW_NAMES = new String[] {"Both", "Acceleration only", "Regen only"};
        POWER_M_SCALE_ONE = new String[] {"0", "25", "50", "75", "100"};
        POWER_M_ZONES_ACCEL = new double[][] {{0, 0.6}, {0.6, 0.9}, {0.9, 1}};
        POWER_M_ZONES_REGEN = new double[][] {{0, 1}};
        POWER_M_SHIFT_ONE_WARN = 15;
        POWER_M_SHIFT_ONE_DANGER = 18;
        POWER_M_TWIN_ONE_CX = 140;
        POWER_M_RINGS_ONE_R = 80;
        POWER_M_RINGS_ONE_W = 18;
        POWER_CUT_NAMES = new String[] {"Top and bottom", "Left and right"};
        POWER_END_ZONED_NOTE = "The zoned sweep, shift and eco meters keep their zone colours";
        POWER_COLOUR_MODE_NAMES = new String[] {"Fixed", "Changes with level"};
        POWER_FULL_COLOUR_DEFAULT = 3;
        POWER_LEVEL_MID = 0.3125;
        POWER_LEVEL_HIGH = 0.75;
        POWER_LEVEL_HIGH_SHARE = 0.35;
        POWER_BLUE_HOLD = 0.60;
        POWER_BLUE_MID = 0xFF6BB0FF;
        POWER_BLUE_BRIDGE = 0xFFFFF2CC;
        POWER_LEVEL_STEPS = 32;
        POWER_FULL_REGEN_DEFAULT = 1;
        POWER_ZONE_EDGES = new double[][] {{0.6, 0.86, 0.6, 0.9}, {0.7, 0.9, 0.75, 0.9}, {0.4, 0.85, 0.4, 0.85}};
        POWER_HALO_GROW_DP = new double[] {3.5, 2, 1};
        POWER_HALO_ALPHA = new double[][] {{0.18, 0.35, 0.70}, {0.15, 0.30, 0.60}};
        POWER_HALO_DROP_DP = 1;
        POWER_HALO_COLOUR = 0xFF000000;
        POWER_MAP_TONES = new int[][] {{0xFFFFFFFF, 0xFFAFC6D9}, {0xFF141A20, 0xFF4A5562}};
        POWER_STAND_MARK_MIN = 3.0;
        POWER_STAND_TEXT_MIN = 4.5;
        POWER_HALO_MARGIN_DP = POWER_HALO_GROW_DP[0] + POWER_HALO_DROP_DP;
        POWER_TEXT_STEPS = 100;
        POWER_TEXT_TARGET = 0xFFFFFFFF;
        POWER_HSV = new double[] {0.001, 60.0, 120.0, 180.0, 240.0, 300.0, 360.0, 6.0, 4.0};
        POWER_TEXT_CACHE = 2 * (POWER_LEVEL_STEPS + 1) + 8;
        POWER_STAND_CACHE = 2 * POWER_TEXT_CACHE;
        POWER_GLOW_MIN = 0;
        POWER_GLOW_MAX = 200;
        POWER_GLOW_STEP = 10;
        POWER_GLOW_DEFAULT = 100;
        POWER_OUTLINE_NAMES = new String[] {"Off", "Where needed", "Always"};
        POWER_OUTLINE_OFF = 0;
        POWER_OUTLINE_NEEDED = 1;
        POWER_OUTLINE_ALWAYS = 2;
        POWER_WCAG = new double[] {0.03928, 12.92, 0.055, 1.055, 2.4, 0.05};
        POWER_STAND_OUTLINE_DP = 1;
        POWER_STAND_OUTLINE = 0xB3000000;
        POWER_STAND_OUTLINE_LIGHT = 0xB3FFFFFF;
        POWER_STAND_LUM_SPLIT = 0.18;
        POWER_LUM_GAMMA = 2.2;
        POWER_LUM_WEIGHTS = new double[] {0.2126, 0.7152, 0.0722};
        POWER_EDGE_GAP_PX = 12;
        POWER_EDGE_PIECE_MIN_THICKS = 2;
        POWER_EDGE_STACK_GAP_PX = 4;
        POWER_EDGE_DEPTH_MIN_PX = 60;
        POWER_EDGE_DEPTH_SPAN_PX = 80;
        POWER_EDGE_SPLIT_GLOW_PX = 30;
        POWER_EDGE_TWO_GLOW_PX = 14;
        POWER_EDGE_SPLIT_GAP_PX = 10;
        POWER_EDGE_LED_GAP_PX = 12;
        POWER_EDGE_ALPHA_MIN = 0.15f;
        POWER_EDGE_ALPHA_SPAN = 0.8f;
        POWER_EDGE_GLOW_ALPHA = 0.9f;
        POWER_DEMO_RUN_MS = 10000;
        POWER_DEMO_LOOP_MS = 8000;
        // idle, light, full, hold, release; the regen follows between the two times below, then idle again
        POWER_DEMO_PEDAL = new double[][] {{0, 0}, {600, 0}, {1600, 0.55}, {2300, 0.25}, {3300, 1}, {4000, 1}, {4500, 0}, {8000, 0}};
        POWER_DEMO_REGEN_MS = new long[] {5000, 6600};
        HUD_OUTLINE_PX = 3;
        HUD_PREVIEW_TEXT = "60";
        // FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE | FLAG_LAYOUT_IN_SCREEN | FLAG_LAYOUT_NO_LIMITS, so the position is in
        // display pixels. Never FLAG_KEEP_SCREEN_ON (128): ProbeTests checks it.
        HUD_WINDOW_FLAGS = 8 | 16 | 256 | 512;
        // Gravity.TOP | Gravity.LEFT
        HUD_WINDOW_GRAVITY = 0x30 | 0x03;
        HUD_INSET_MIN = 0;
        HUD_INSET_MAX = 300;
        HUD_INSET_STEP = 2;
        // Defaults from S142 (owner, 9 Nov 2026): left 110, top 0, right 112, bottom 138; earlier measurements S102, S128, S128a, S128b
        HUD_INSET_LEFT = 110;
        HUD_INSET_TOP = 0;
        HUD_INSET_RIGHT = 112;
        HUD_INSET_BOTTOM = 138;
        HUD_AREA_MIN_PX = 60;
        HUD_GUIDE_PX = 4;
        HUD_GUIDE_CORNER_PX = 48;
        HUD_GUIDE_TEXT_PX = 28;
        HUD_GUIDE_LABEL_GAP_PX = 8;
        LAYOUT_SIDE_TOUCH_DP = 48;
        LAYOUT_SIDE_TOUCH_IN_DP = 12;
        LAYOUT_ZONE_ALPHA = 0.18f;
        // The car markings are muted reference only (L11): weaker than the 0.45 they had, one number for the gear, the car view, the picture and the route rows
        LAYOUT_CAR_ALPHA = 0.3f;
        LAYOUT_ROUTE_FADE = 0.5f;
        HUD_CAR_STANDARD = 0;
        HUD_CAR_DYNAMIC = 1;
        HUD_CAR_DYNAMIC_NAV = 2;
        HUD_CAR_GEAR_ROW = 0;
        HUD_CRUISE_DIAMETER_PX = 62;
        HUD_CRUISE_BELOW_GEAR_PX = 35;
        HUD_CRUISE_GAP_PX = 8;
        hudCruise = 0xFF4D8FE8;
        HUD_CRUISE_SAMPLE = "65";
        HUD_CRUISE_CHOICES = new String[] {"None", "Cruise", "Both"};
        HUD_CAR_VIEW_ROW = 1;
        HUD_CAR_ICON_ROW = 2;
        // Top, left, right, bottom: the larger measured value of each (designer-24; the right band 41 to 46 px in Dynamic, 27 with a route)
        HUD_CAR_BAND = new int[] {64, 34, 44, 34};
        HUD_CAR_STATE = new int[][] {{HUD_CAR_STANDARD, HUD_CAR_STANDARD}, {HUD_CAR_DYNAMIC, HUD_CAR_DYNAMIC_NAV}, {HUD_CAR_DYNAMIC_NAV, HUD_CAR_DYNAMIC_NAV}};
        HUD_CAR_ROWS = new int[][][] {
            // Standard: the gear only (estimated; no environment box seen)
            {{695, 130, 50, 55}},
            // Dynamic, no navigation: gear (measured), car view (measured), car icon (measured)
            {{503, 130, 42, 55}, {695, 30, 414, 270}, {863, 193, 78, 70}},
            // Dynamic with navigation: gear, car view, car icon, and the three Navi info rows flush edge-to-edge (x 941..1242; y 33..80, 80..250, 250..305)
            {{321, 130, 43, 66}, {512, 30, 416, 274}, {682, 195, 75, 58}, {941, 33, 301, 47}, {941, 80, 301, 170}, {941, 250, 301, 55}}};
        HUD_CAR_NAMES = new String[][] {
            {"Gear / Speed"},
            {"Gear / Speed", "Car environment", "Car icon"},
            {"Gear / Speed", "Car environment", "Car icon", "Turn, street", "Minimap", "Arrival"}};
        HUD_CAR_SHORT = new String[][] {
            {"Gear"},
            {"Gear", "Car", "Icon"},
            {"Gear", "Car", "Icon", "Turn", "Minimap", "Arrival"}};
        // Standard with a route: measured from photo 4 (L17e): the turn block at the left and Arrival, no minimap
        HUD_CAR_ROUTE_ROWS = new int[][] {{257, 105, 187, 178}, {910, 249, 369, 56}};
        HUD_CAR_ROUTE_NAMES = new String[] {"Turn, street, with route", "Arrival, with route"};
        HUD_CAR_ROUTE_SHORT = new String[] {"Turn", "Arrival"};
        LAYOUT_BOX_TEXT_MIN_DP = 14;
        LAYOUT_LABEL_GAP_PX = 6;
        LAYOUT_DASH_PX = 18;
        LAYOUT_DASH_GAP_PX = 12;
        HUD_CAR_BLOCK_NAME = "BLOCKED BY CAR";
        HUD_CAR_BLOCK_SHORT = "BLOCKED";
        hudBlockAmber = 0xFFE8A864;
        HUD_CAR_ICON_RES = "hud_zeekr7x_rear";
        HUD_CAR_ICON_PAD = 0.04f;
        HUD_CAR_ICON_ASPECT = 160f / 145f;
        LAYOUT_BLOCK_FILL_ALPHA = 0.15f;
        LAYOUT_BLOCK_HATCH_ALPHA = 0.3f;
        LAYOUT_BLOCK_EDGE_ALPHA = 0.55f;
        LAYOUT_BLOCK_TEXT_ALPHA = 0.90f;
        LAYOUT_BLOCK_RADIUS_PX = 8f;
        LAYOUT_BOX_FILL_ALPHA = 0.045f;
        LAYOUT_BRACKET_PX = 28f;
        LAYOUT_BRACKET_MAX_SHARE = 0.36f;
        LAYOUT_LANE_ALPHA = 0.28f;
        // {topInset, botInset, topPad, botPad} as fractions of the Car environment box
        LAYOUT_LANE_FRAC = new float[] {0.35f, 0.18f, 0.11f, 0.07f};
        LAYOUT_HATCH_GAP_PX = 24;
        POWER_HUD_DEFAULT_ACROSS = 460;
        POWER_HUD_DEFAULT_DOWN = 310;
        POWER_HUD_DEFAULT_ACROSS_DYNAMIC = 650;
        HUD_SIGN_DEFAULT_AT = new int[][] {{150, 125}, {150, 125}, {40, 125}};
        SPRINT_HUD_DEFAULT_AT = new int[][] {{310, 80}, {310, 190}, {130, 190}};
        HUD_ARROW_DEFAULT_INSET = 50;
        HUD_ARROW_DEFAULT_DOWN = 20;
        LAYOUT_VIEW_MARGIN_PX = 16;
        // The default area 1218 by 342 plus the margin each side
        LAYOUT_VIEW_ASPECT_W = 1250;
        LAYOUT_VIEW_ASPECT_H = 374;
        LAYOUT_EDGE_LINE_DP = 2;
        LAYOUT_EDGE_CORNER_DP = 20;
        LAYOUT_EDGE_BRACKET_DP = 4;
        LAYOUT_GHOST_TAG_SHARE = 0.5f;
        LAYOUT_FULL_TURN = (float) (2 * Math.PI);
        LAYOUT_EDGE_LABEL_DP = 12;
        LAYOUT_OUTSIDE_ALPHA = 0.85f;
        LAYOUT_OUTSIDE_TEXT = "Outside the HUD";
        LAYOUT_GHOST_COLOURS = new int[] {0xFF6FA8FF, 0xFFD08CFF, 0xFF5FD3A0};
        LAYOUT_GHOST_TAGS = new String[] {"S", "D", "N"};
        LAYOUT_GHOST_ALPHA = 0.8f;
        LAYOUT_GHOST_DASH_PX = 8;
        LAYOUT_GHOST_GAP_PX = 6;
        LAYOUT_GHOST_STROKE_PX = 3;
        hudOutside = 0xFF2B3138;
        hudVisible = 0xFF53C7E4;
        LAYOUT_VISIBLE_TEXT = "HUD visible area";
        LAYOUT_STANDARD_NOTE = "Dynamic view off";
        LAYOUT_STANDARD_NOTE_SP = 10;
        LAYOUT_STANDARD_NOTE_DP = 24;
        // Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
        LAYOUT_STANDARD_NOTE_GRAVITY = 0x50 | 0x01;
        LAYOUT_MODE_BTN_H_DP = 56;
        LAYOUT_STANDARD_NOTE_PAD_DP = 8;
        LAYOUT_MOVE_COL_W_DP = 164;
        LAYOUT_MOVE_BTN_H_DP = 38;
        LAYOUT_MOVE_GAP_DP = 4;
        LAYOUT_GEAR_LETTER_PX = 44;
        LAYOUT_LETTER_H = 0.6f;
        LAYOUT_LETTER_W = 0.8f;
        LAYOUT_LETTER_ALPHA = 0.8f;
        HUD_GEAR_UNKNOWN = "—";
        // LayoutParams.MATCH_PARENT
        SCREEN_CHECK_MATCH = -1;
        // Same four flags as the HUD window; never FLAG_KEEP_SCREEN_ON (128): ScreenCheckTests checks it.
        SCREEN_CHECK_FLAGS = 8 | 16 | 256 | 512;
        SCREEN_CHECK_ALPHA = 0.8f;
        SCREEN_CHECK_TEXT_DP = 24;
        SCREEN_CHECK_OUTLINE_PX = 4;
        SCREEN_CHECK_MODES = new String[] {"Off", "Rulers", "Matrix", "Car graphics", "Car graphics, fine"};
        RULER_REACH_PX = 300;
        RULER_TICK_PX = 10;
        RULER_LONG_EVERY = 5;
        RULER_TICK_LEN_PX = 14;
        RULER_LONG_LEN_PX = 30;
        RULER_STROKE_PX = 3;
        RULER_NUMBER_GAP_PX = 4;
        RULER_AT = new float[] {0.5f, 0.5f, 0.3f, 0.7f};
        RULER_LETTERS = "LRTB";
        // Left red, right yellow, top cyan, bottom green: none is black, which is see-through on the HUD
        RULER_COLOURS = new int[] {0xFFFF3030, 0xFFFFE000, 0xFF00E5FF, 0xFF40FF40};
        GRID_PCT = 10;
        GRID_COLOUR = 0x66FFFFFF;
        GRID_STROKE_PX = 1;
        GRID_LABEL_X_AT = 0.38f;
        GRID_LABEL_Y_AT = 0.5f;
        GRID_TEXT_SCALE = 0.6f;
        MATRIX_LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        MATRIX_CELL_PX = 40;
        MATRIX_TONES = new int[] {0xFF303030, 0xFF585858};
        MATRIX_LINE_COLOUR = 0xFF8C8C8C;
        MATRIX_MAJOR_COLOUR = 0xFFFFFFFF;
        MATRIX_MAJOR_EVERY = 5;
        MATRIX_LINE_PX = 1;
        MATRIX_MAJOR_PX = 3;
        MATRIX_NAME_PX = 16;
        MATRIX_COORD_PX = 11;
        CAR_GFX_MARKER_PX = 40;
        CAR_GFX_GRID_PX = 10;
        CAR_GFX_LABEL_EVERY_PX = 50;
        CAR_GFX_FINE_GRID_PX = 5;
        CAR_GFX_FINE_STRONG_EVERY_PX = 25;
        CAR_GFX_FINE_LABEL_EVERY_PX = 50;
        CAR_GFX_COLOUR = 0xFFFFD000;
        CAR_GFX_GRID_COLOUR = 0x59FFD000;
        CAR_GFX_MAJOR_COLOUR = 0x99FFD000;
        CAR_GFX_LINE_PX = 1;
        CAR_GFX_MAJOR_PX = 2;
        CAR_GFX_MARKER_STROKE_PX = 4;
        CAR_GFX_TEXT_PX = 16;
        CAR_GFX_GAP_PX = 6;
        CHECK_STOPPED_NOTE = "Stopped: the car moved";
        HOURS_PER_DAY = 24;
        DRIVER_TEST_MS = 5000;
        DRIVER_TEST_POLL_MS = 250;
        DRIVER_WIDTH_PX = 2560;
        DRIVER_HEIGHT_PX = 536;
        DRIVER_BOX_RIGHT_PCT = 20;
        DRIVER_BOX_TOP_PCT = 30;
        DRIVER_TEST_TEXT_DP = 24;
        DRIVER_TEST_PAD_DP = 8;
        DRIVER_TEST_BG = 0xFFFFFFFF;
        DRIVER_TEST_INK = 0xFF000000;
        DRIVER_TEST_TEXT = "Zker Hub Link test";
        // Display.FLAG_SUPPORTS_PROTECTED_BUFFERS, SECURE, PRIVATE, PRESENTATION, ROUND, CAN_SHOW_WITH_INSECURE_KEYGUARD
        DISPLAY_FLAG_BITS = new int[] {1, 2, 4, 8, 16, 32};
        DISPLAY_FLAG_NAMES = new String[] {"SUPPORTS_PROTECTED_BUFFERS", "SECURE", "PRIVATE", "PRESENTATION", "ROUND", "CAN_SHOW_WITH_INSECURE_KEYGUARD"};
        // Display.STATE_UNKNOWN to STATE_ON_SUSPEND, by value
        DISPLAY_STATE_NAMES = new String[] {"UNKNOWN", "OFF", "ON", "DOZE", "DOZE_SUSPEND", "VR", "ON_SUSPEND"};
        CAR_GFX_INSTRUCTION = "Take one photo with the check on, then tap Hide and take one with it off";
        SCREEN_CHECK_OUTLINE = 0xFF000000;
        SCREEN_CHECK_INK = 0xFFFFFFFF;
        hudBg = 0xFF000000;
        hudFace = 0xFF000000;
        hudInk = 0xFFFFFFFF;
        hudRed = 0xFFE02A30;
        hudMark = 0xFF9AA3B0;
        hudSignal = 0xFF63CF92;
        SIGNAL_CAR_GREEN = 0xFF3EE07A;
        SIGNAL_LOOK_NAMES = new String[] {"Arrow", "Edge strip", "Soft glow", "Sweep", "Corner glow", "Arrow with halo", "Neon line", "Chevron march"};
        SIGNAL_LOOK_ORDER = new int[] {0, 5, 1, 2, 3, 4, 6, 7};
        SIGNAL_COLOUR_NAMES = new String[] {"Car green", "Amber", "White", "Blue"};
        SIGNAL_COLOURS = new int[] {0xFF3EE07A, 0xFFFFB000, 0xFFFFFFFF, 0xFF4FA8FF};
        SIGNAL_STRENGTH_MIN = 10;
        SIGNAL_STRENGTH_MAX = 150;
        SIGNAL_STRENGTH_DEF = 100;
        SIGNAL_REACH_MIN = 25;
        SIGNAL_REACH_MAX = 250;
        SIGNAL_REACH_DEF = 100;
        SIGNAL_BAND_MIN = 2;
        SIGNAL_BAND_MAX = 60;
        SIGNAL_BAND_DEF = 14;
        SIGNAL_ARROW_MIN = 24;
        SIGNAL_ARROW_MAX = 120;
        SIGNAL_ARROW_DEFAULT_W = 35;
        SIGNAL_ARROW_DEFAULT_H = 35;
        SIGNAL_SHAPE_GONE = new int[] {1, 10};
        SIGNAL_LEN_MIN = 20;
        SIGNAL_LEN_DEF = 100;
        SIGNAL_SWEEP_LEN_DEF = 50;
        SIGNAL_POS_RANGE = 500;
        SIGNAL_POS_STEP = 10;
        SIGNAL_GAP_PX = 12;
        SIGNAL_MIN_LIT_PX = 24;
        SIGNAL_SWEEP_RUN_MS = 300;
        SIGNAL_SWEEP_TAIL_PCT = 85;
        SIGNAL_PREVIEW_HEAD_PCT = 45;
        SIGNAL_REACH_SOFT_PX = 150;
        SIGNAL_REACH_SWEEP_PX = 36;
        SIGNAL_REACH_CORNER_PX = 190;
        SIGNAL_REACH_HALO_PX = 30;
        SIGNAL_REACH_NEON_PX = 70;
        SIGNAL_REACH_MARCH_PX = 12;
        SIGNAL_NEON_GLOW_PX = 24;
        SIGNAL_SWEEP_HEAD_BAND = 1.1f;
        SIGNAL_TAIL_GLOW_BAND = 2.2f;
        SIGNAL_MARCH_PITCH_PX = 80;
        SIGNAL_MARCH_SIZE_PX = 34;
        SIGNAL_MARCH_INSET_PX = 34;
        SIGNAL_MARCH_COLS = 3;
        SIGNAL_MARCH_COL_PX = 30;
        SIGNAL_MARCH_LINE_PCT = 65;
        SIGNAL_MARCH_LINE_MIN_PX = 1.5f;
        SIGNAL_MARCH_PERIOD_MS = 300;
        SIGNAL_SOFT_ALPHA = new float[] {0.9f, 0.5f, 0.14f};
        SIGNAL_SOFT_AT = new float[] {0.25f, 0.6f};
        SIGNAL_TAIL_ALPHA = new float[] {1f, 0.72f, 0f};
        SIGNAL_TAIL_GLOW_ALPHA = new float[] {0.42f, 0.2f, 0f};
        SIGNAL_TAIL_AT = new float[] {0f, 0.55f, 1f};
        SIGNAL_HEAD_ALPHA = new float[] {0.9f, 0.8f, 0f};
        SIGNAL_HEAD_AT = new float[] {0f, 0.25f, 1f};
        SIGNAL_CORNER_ALPHA = 0.95f;
        SIGNAL_CORNER_MID_ALPHA = 0.4f;
        SIGNAL_CORNER_MID_AT = 0.4f;
        SIGNAL_CORNER_ARM = 0.5f;
        SIGNAL_NEON_ALPHA = 0.3f;
        SIGNAL_NEON_GLOW_ALPHA = 0.8f;
        SIGNAL_HALO_ALPHA = 0.6f;
        SIGNAL_PASS_AT_PCT = 100;
        RGB_MASK = 0x00FFFFFF;
        SIGNAL_RIGHT = 1;
        SIGNAL_DEMO_MS = 10000;
        SIGNAL_DEMO_AT = new long[] {0, 3000, 6000, 9000};
        SIGNAL_EDGE_NAMES = new String[] {"Top", "Bottom"};
        SIGNAL_NOTE_FALLBACK = "Too little room for this look in this HUD mode: it shows as the arrow there.";
        SIGNAL_NOTE_NO_GLOW = "Strength and reach do nothing on this look.";
        SIGNAL_PREVIEW_H_DP = 150;
        PAGE_TURN = 9;
        SIGNAL_ALPHA_SHIFT = 24;
        SIGNAL_DEMO_GAP_MS = 200;
        SIGNAL_MARCH_RISE = 1f / 3f;
        SIGNAL_DARK = -1;
        SIGNAL_PERMILLE = 1000;
        SIGNAL_SHAPE_CAR = 13;
        SIGNAL_SHAPE_ORDER = new int[] {13, 2, 3, 4, 5, 6, 7, 8, 9, 11, 12};
        SIGNAL_SHAPE_NAMES = new String[] {"Car style", "Chevron", "Double chevron", "Triple chevron", "Triangle", "Slim arrow", "Outline arrow",
            "Rounded arrow", "Line arrow", "Notched arrow", "Tag arrow"};
        // kind: 0 fill, 1 open line, 2 closed line, 3 fill with a rounded line; commands: 0 move, 1 line, 2 cubic, 3 close
        SIGNAL_SHAPE_KIND = new int[] {0, 1, 1, 1, 0, 0, 2, 3, 1, 1, 0, 0};
        SIGNAL_SHAPE_LW = new float[] {0f, 0.24f, 0.2f, 0.15f, 0f, 0f, 0.11f, 0.18f, 0.14f, 0.14f, 0f, 0f};
        SIGNAL_SHAPE_CMD = new int[][] {
            {0, 1, 1, 1, 1, 1, 1, 3}, {0, 1, 1}, {0, 1, 1, 0, 1, 1}, {0, 1, 1, 0, 1, 1, 0, 1, 1}, {0, 1, 1, 3}, {0, 1, 1, 1, 1, 1, 1, 3},
            {0, 1, 1, 1, 1, 1, 1, 3}, {0, 1, 1, 1, 1, 1, 1, 3}, {0, 1, 0, 1, 1}, {0, 1, 2, 1, 0, 1, 1}, {0, 1, 1, 1, 1, 1, 1, 1, 3}, {0, 1, 1, 1, 1, 3}};
        SIGNAL_SHAPE_PTS = new float[][] {
            {0, .5f, .4375f, 0, .4375f, .2857f, 1, .2857f, 1, .7143f, .4375f, .7143f, .4375f, 1},
            {.7f, 0, 0, .5f, .7f, 1},
            {.5f, 0, 0, .5f, .5f, 1, 1, 0, .5f, .5f, 1, 1},
            {.34f, 0, 0, .5f, .34f, 1, .67f, 0, .33f, .5f, .67f, 1, 1, 0, .66f, .5f, 1, 1},
            {0, .5f, 1, 0, 1, 1},
            {0, .5f, .42f, .04f, .42f, .38f, 1, .38f, 1, .62f, .42f, .62f, .42f, .96f},
            {0, .5f, .4375f, 0, .4375f, .2857f, 1, .2857f, 1, .7143f, .4375f, .7143f, .4375f, 1},
            {0, .5f, .4375f, 0, .4375f, .2857f, 1, .2857f, 1, .7143f, .4375f, .7143f, .4375f, 1},
            {1, .5f, 0, .5f, .4f, 0, 0, .5f, .4f, 1},
            {.92f, 1, .92f, .62f, .92f, .46f, .8f, .36f, .62f, .36f, .05f, .36f, .36f, .02f, 0, .36f, .36f, .7f},
            {0, .5f, .5f, 0, .5f, .28f, 1, .28f, .84f, .5f, 1, .72f, .5f, .72f, .5f, 1},
            {0, .5f, .36f, 0, 1, 0, 1, 1, .36f, 1}};
        SIGNAL_DIM_ROWS = 9;
        SIGNAL_DIM_ALPHA = 0.4f;
        SIGNAL_PREVIEW_LABEL = "Preview 10 s";
        SIGNAL_LINK_LABEL = "Turn signals settings";
        powerTrack = 0xFF9AA3B0;
        hudAmber = 0xFFE0A100;
        hudGuide = 0xFFFFD000;
        hudEdited = 0xFF53C7E4;
        MAP_BUCKETS = 8;
        MAP_LINE_DP = 2;
        MAP_EDITED_DP = 6;
        MAP_SELECTED_DP = 10;
        MAP_MAX_SEGMENTS = 5000;
        MAP_CANDIDATES = 6;
        MAP_HIT_RADIUS_DP = 38;
        MAP_ZOOM_STEP = 1.6f;
        MAP_ME_DP = 9;
        MAP_ME_HALO_DP = 22;
        MAP_ME_HALO_ALPHA_PCT = 30;
        MAP_ME_APPROX_MIN_DP = 38;
        MAP_ME_APPROX_MAX_DP = 110;
        MAP_ME_APPROX_DEFAULT_M = 80;
        MAP_ME_APPROX_OUTER_SCALE = 1.28f;
        MAP_ME_APPROX_RING_DP = 2;
        MAP_ME_DOT_RING_DP = 2.5f;
        MAP_ME_APPROX_AURA_ALPHA_PCT = 10;
        MAP_ME_APPROX_FILL_ALPHA_PCT = 20;
        MAP_ME_APPROX_RING_ALPHA_PCT = 62;
        LAST_LOC_SAVE_MS = 120_000L;
        LAST_LOC_MIN_M = 100.0;
        EARTH_RADIUS_M = 6_371_000.0;
        MAP_CAM_DOT_DP = 7;
        MAP_CAM_RING_DP = 2;
        MAP_CAM_ARROW_DP = 18;
        MAP_CAM_HEAD_DP = 6;
        MAP_CAM_STROKE_DP = 2.5f;
        MAP_CAM_PICK_HALO_DP = 18;
        MAP_CAM_PICK_ARROW_DP = 28;
        MAP_CAM_HIT_DP = 26;
        MAP_CAM_ROAD_SNAP_M = 45;
        MAP_OPEN_ME_RADIUS_M = 600;
        MAP_CAM_MUTED_ALPHA_PCT = 40;
        MAP_CAM_HEAD_DEG = 150;
        MAP_CAM_HALF_TURN = 180;
        MAP_CAM_FULL_TURN = 360;
        MAP_CAM_MICRO = 1e6;
        MAP_CAM_TYPES = new int[] {CameraFile.TYPE_FIXED, CameraFile.TYPE_RED_LIGHT, CameraFile.TYPE_MOBILE, CameraFile.TYPE_USER};
        MAP_CAM_COMPASS = new String[] {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        MAP_SWATCH_DP = 16;
        MAP_VALUE_SP = 26;
        MAP_QUICK_LIMITS = new int[] {30, 40, 50, 60, 70, 80, 90, 110};
        LOCATION_FRESH_MS = 10000;
        LOCATION_CHECK_MS = 1000;
        MAP_TOP_ROW_DP = 48;
        MAP_VISUAL_DP = 44;
        MAP_TARGET_DP = 48;
        MAP_PILL_W_DP = 60;
        MAP_PILL_H_DP = 64;
        MAP_PILL_ICON_DP = 26;
        MAP_PILL_SYMBOL_SP = 24;
        MAP_GPS_ARROW_PTS = new float[] {0.90f, 0.10f, 0.52f, 0.92f, 0.42f, 0.58f, 0.08f, 0.48f};
        MAP_CHIP_DP = 40;
        MAP_READ_AGAIN_MS = 60000L;
        MAPS_CHAR_PCT = 52;
        MAPS_TOGGLE_GUARD_MS = 600L;
        MAPS_SIDE_TEXT_DP = 168;
        MAP_SHEET_W_DP = 420;
        MAP_SHEET_PAD_DP = 16;
        MAP_ACTION_MIN_W_DP = 96;
        MAP_OVERLAY_GAP_DP = 12;
        MAP_SEGMENT_MIN_W_DP = 120;
        MAP_BUTTON_SP = 18;
        MAP_CHIP_COLUMNS = 4;
        MAP_PAN_MS = 300;
        MAP_PAN_MARGIN_DP = 24;
        MAP_GREY_BELOW_M_PER_PX = 50;
        MAP_GREY_LINE_DP = 1;
        MAP_MAX_GREY_SEGMENTS = 4000;
        MAP_MAX_BACKGROUND_SEGMENTS = 6000;
        MAP_FINE_BELOW_M_PER_PX = 100;
        MAP_COAST_DP = 1;
        MAP_BORDER_DP = 1;
        MAP_PLACE_SP = 14;
        MAP_MAX_NAMES = 60;
        MAP_CITY_BELOW_M_PER_PX = 2000;
        MAP_TOWN_BELOW_M_PER_PX = 120;
        MAP_LANDMARK_BELOW_M_PER_PX = 60;
        MAP_LANDMARK_LIST_BELOW_M_PER_PX = 400;
        MAP_LANDMARK_DP = 4;
        MAP_LANDMARK_MERGE_M = 3000;
        MAP_BG_LINE_CONTRAST_MIN = 1.4;
        MAP_LEGEND_ALPHA = 240;
        MAP_SWATCH_RADIUS_DP = 3;

        PAGE_PAD_DP = SPACE_XL_DP;
        PAGE_GAP_DP = SPACE_M_DP;
        PAGE_TITLE_SP = 26;
        PAGE_TEXT_SP = 22;
        PAGE_SMALL_SP = 16;
        DEV_TAPS = 7;
        DEV_TAP_GAP_MS = 2000;
        DEV_HINT_AFTER = 3;
        WN_CARD_MAX_DP = 900;

        // App screens (S79, smaller than S65): 56 dp targets, 12 dp between them, 22 and 16 text, 26 titles, 4.5:1 contrast
        TOUCH_MIN_DP = 56;
        APP_TOUCH_DP = 48;
        APP_VISUAL_DP = 44;
        APP_FACE_INSET_DP = (APP_TOUCH_DP - APP_VISUAL_DP) / 2;
        APP_CHIP_TEXT_SP = 20;
        APP_CARD_PAD_DP = SPACE_S_DP;
        APP_CARD_GAP_DP = SPACE_S_DP;
        TARGET_GAP_DP = SPACE_M_DP;
        TEXT_PRIMARY_SP = 22;
        TEXT_SECONDARY_SP = 16;
        TEXT_TITLE_SP = 26;
        CHOICE_MIN_WIDTH_DP = 96;
        BUTTON_PAD_DP = SPACE_L_DP;
        HOME_PILL_PAD_DP = SPACE_M_DP;
        HOME_PILL_GAP_DP = SPACE_S_DP;
        ICON_LARGE_DP = 32;
        CARD_GEAR_DP = 24;
        ICON_MID_DP = 28;
        ICON_SMALL_DP = 20;
        LABEL_MAX_CHARS = 120;
        WORD_BREAK = " ";
        FEEDBACK_MS = 250;
        CONTRAST_MIN = 4.5;
        CONTROL_CONTRAST_MIN = 3.0;
        NAV_SHARE_PCT = 15;
        NAV_MIN_DP = 232;
        NAV_MAX_DP = 288;
        NAV_INDICATOR_W_DP = 4;
        NAV_INDICATOR_H_DP = 40;
        NAV_ICON_X_DP = SPACE_L_DP;
        NAV_LABEL_X_DP = 56;
        WIDE_FONT_PCT = 115;
        COLUMN_GUTTER_DP = SPACE_L_DP;
        SIDE_COLUMN_DP = 400;
        SIDE_WIDE_MIN_DP = 480;
        PAIR_HALF_MIN_DP = 380;
        LAYOUT_STACK_UNDER_DP = 1234;
        ROW_MAX_WIDE_DP = 1040;
        ROW_MAX_PREVIEW_DP = 1055;
        ROW_MAX_HUD_PAGE_DP = 890;
        PAGE_FADE_DP = SPACE_XL_DP;
        ROW_STACK_BELOW_DP = 560;
        SLIDER_LABEL_MAX_DP = 200;
        SLIDER_VALUE_COL_DP = 112;
        MIN_COLUMN_DP = 320;
        MIN_COLUMN_PANEL_DP = 344;
        MIN_TRACK_DP = 160;
        ROW_LABEL_MIN_DP = 160;
        WIZ_EXPLAIN_MIN_DP = 280;
        WIZ_PREVIEW_MIN_DP = 280;
        TEXT_DIGIT_EM_PCT = 56;
        TEXT_SPACE_EM_PCT = 30;
        TEXT_LETTER_EM_PCT = 62;
        SLIDER_VALUE_SAMPLE = "120 km/h";
        VALUE_WIDTH_DP = 140;
        SEEKBAR_MAX = 100;
        DRAG_SLOP_DP = 12;
        HIDE_EDGE_DP = 40;
        HIDE_TRAVEL_DP = 24;
        FINE_MAX = 10000;
        AREA_CACHE_MS = 500;
        SNAP_ZONE_DP = 16;
        SNAP_LEAVE_DP = 4;
        QUICK_RAIL_GAP_DP = SPACE_XL_DP;
        RAIL_KEEP_OUT_DP = (RAIL_WIDTH_DP - SIGN_DP) / 2;
        RAIL_TOP_GAP_DP = 0;
        RAIL_MOVE_SLOP_DP = 8;
        RAIL_ARROW_GAP_DP = 6;
        RAIL_ICON_GAP_DP = 6;
        RAIL_SIDE_HYST_DP = 24;
        RAIL_DRAG_NUDGE_MAX = 1.30f;
        ROW_COLUMN_DP = 132;
        ROW_BUTTON_DP = 108;
        TAB_WIDTH_DP = 76;
        TAB_HEIGHT_DP = 120;
        TAB_WARN_RING_FACTOR = 1.6f;
        TAB_ARC_START_DEG = -90f;
        TAB_ARC_SWEEP_DEG = 180f;
        TAB_CORNER_SWEEP_DEG = 90f;
        TAB_FLAG = 0;
        TAB_PILL = 1;
        TAB_PLATE = 2;
        TAB_LOOK_DEFAULT = TAB_FLAG;
        TAB_LOOK_NAMES = new String[] {"Flag", "Ring pill", "Plate"};
        TAB_RING_SHARE = 0.9f;
        TAB_NUMBER_GAP_DP = 3;
        TAB_NUMBER_EDGE_DP = 2;
        TAB_DIGIT_HEIGHT = 0.72f;
        TAB_PILL_CORNER = 0.25f;
        TAB_PLATE_CORNER = 0.15f;
        TAB_STRIPE = 0.115f;
        TAB_STRIPE_END_SHARE = 0f;
        OPACITY_DEFAULT = 80;
        OPACITY_MIN = 0;
        OPACITY_STEP = 5;
        OPACITY_CHOICES = new int[] {40, 60, 80, 100};
        LIMIT_STALE_CHOICES = new long[] {5000, 10000, 20000, 30000, 60000};
        CAR_STALE_CHOICES = new long[] {1000, 2000, 3000, 5000};
        MIN_TIME_CHOICES = new long[] {0, 1000, 2000, 3000};
        CLEAR_BY_CHOICES = new long[] {1, 2, 3, 5};
        CHIME_LENGTH_CHOICES = new long[] {200, 500, 1000, 1500, 2000};
        CHIME_GAP_CHOICES = new long[] {200, 1000, 3000, 5000, 10000};
        VOLUME_CHOICES = new long[] {20, 40, 60, 80, 100};
        RISING_AT_CHOICES = new long[] {5, 10, 15, 20, 30};
        MARGIN_MAX = 20;
        SLIDER_TRACK_DP = 14;
        SLIDER_THUMB_DP = 28;
        SLIDER_VALUE_DP = 96;
        SWITCH_WIDTH_DP = 68;
        SWITCH_HEIGHT_DP = 36;
        SWITCH_INSET_DP = 4;
        CARD_BORDER_DP = 1;
        FOLDER_RADIUS_DP = RADIUS_M_DP;
        FOLDER_BORDER_DP = 1;
        FOLDER_INSET_DP = SPACE_M_DP;
        FOLDER_TAB_PAD_DP = SPACE_XL_DP;
        FOLDER_LIFT = 1;
        PREVIEW_SHARE_PCT = 24;
        PREVIEW_MIN_DP = 320;
        PREVIEW_MAX_DP = 440;
        PREVIEW_COL_TILE_DP = 140;
        WIZ_EXPLAIN_DP = 360;
        WIZ_PREVIEW_DP = 380;
        WIZ_TIP_H_DP = 104;
        WIZ_TIP_SIGN_DP = 60;
        WIZ_TIP_CYCLE_MS = 3800;
        WIZ_TIP_TAP1_END = 0.16f;
        WIZ_TIP_TAP2_END = 0.32f;
        WIZ_TIP_HOLD_END = 0.28f;
        WIZ_TIP_JIGGLE_END = 0.60f;
        WIZ_TIP_NUDGE_END = 0.36f;
        WIZ_TIP_SHOW_END = 0.88f;
        WIZ_TIP_RING_STROKE_DP = 2.5f;
        WIZ_TIP_RING_GROW = 0.35f;
        WIZ_TIP_SHIFT_DP = 36f;
        WIZ_TIP_POWER_W_DP = 136f;
        WIZ_TIP_POWER_H_DP = 24f;
        WIZ_TIP_POWER_MINI_H_DP = 7f;
        WIZ_TIP_APP_W_DP = 68f;
        WIZ_TIP_APP_H_DP = 46f;
        WIZ_TIP_PILL_TEXT_DP = 10f;
        WIZ_TIP_BADGE_PAD_X_DP = 8f;
        WIZ_TIP_BADGE_PAD_Y_DP = 3f;
        WIZ_TIP_BADGE_INSET_DP = 8f;
        WIZ_TIP_BADGE_ALPHA_PCT = 16;
        WIZ_DEMO_UNDER_KMH = 5;
        WIZ_DEMO_OVER_KMH = 10;
        WIZ_EXAMPLE_LIMITS = new int[] {50, 70, 90};
        WIZ_CHIME_REPEATS = 3;
        WIZ_TRIED_MAX = 400;
        WIZ_TIMELINE_H_DP = 72;
        NAV_ICON_STROKE_DP = 2;
        DOT_DP = 14;
        PAD_CELL_DP = 104;
        ICON_GRID = 12;
        NAV_GLYPH_BOX = 3;
        NAV_GLYPH_RING = 2;
        SAMPLE_LIMIT = 70;
        CHIME_LENGTH_MIN = 200;
        CHIME_LENGTH_MAX = 2000;
        CHIME_LENGTH_STEP = 100;
        CHIME_GAP_MIN = 200;
        CHIME_GAP_MAX = 10000;
        CHIME_GAP_STEP = 200;
        VOLUME_MIN = 10;
        VOLUME_MAX = 100;
        VOLUME_STEP = 5;
        RISING_AT_MIN = 1;
        RISING_AT_MAX = 30;
        CAR_STALE_MIN_S = 1;
        CAR_STALE_MAX_S = 5;
        CLEAR_BY_MIN = 0;
        CLEAR_BY_MAX = 5;
        MIN_TIME_MAX_S = 3;
        DISABLED_ALPHA = 0.4f;
        FADE_MS_MIN = 200;
        FADE_MS_MAX = 2000;
        // View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR: dark icons on the light canvas
        BARS_LIGHT_FLAGS = 0x2000 | 0x10;
        BARS_LIGHT_APPEARANCE = 8 | 16;
        BARS_CONTROLLER_SDK = 30;
        THEME_FOLLOW = 0;
        THEME_DARK = 1;
        THEME_LIGHT = 2;

        POS_ACCEL1_MS = 1500;
        POS_ACCEL1_STEP = 5;
        POS_ACCEL2_MS = 3000;
        POS_ACCEL2_STEP = 20;
        POS_ARROW_DP = TOUCH_COMFORT_DP;
        POS_GAP_DP = SPACE_S_DP;
        POS_COL_GAP_DP = 16;
        POS_DOWN_COL_DP = 80;
        POS_DOWN_COL_BIG_DP = 104;
        POS_LABEL_DP = 28;
        POS_DEFAULT_LINE_DP = 13;
        POS_SLIDER_DP = 48;
        POS_ROW_GAP_DP = SPACE_M_DP;
        POS_SIDE_MIN_DP = 140;
        POS_PRESS_PCT = 24;
        POS_RING_DP = 2;
        POS_GLYPH_DP = 32;
        POS_DASH_PX = 12;
        SLIDER_DETENT_PERMILLE = 20;
        PERMILLE_WHOLE = 1000;
        SLIDER_THUMB_HELD_DP = 52;
        SLIDER_BUBBLE_W_DP = 72;
        SLIDER_BUBBLE_H_DP = 44;
        SLIDER_BUBBLE_GAP_DP = 8;
        BUBBLE_HIDE_MS = 150;
        SLIDER_TICK_W_DP = 2;
        SLIDER_TICK_H_DP = 10;
        SLIDER_TICK_GAP_DP = 4;
        SLIDER_TICK_ROOM_DP = 12;
        SLIDER_DEFAULT_W_DP = 3;
        SLIDER_DEFAULT_H_DP = 26;
        SLIDER_DEFAULT_OUTLINE_DP = 1;
        SLIDER_DEFAULT_LINE_PCT = 60;
        SPAN_EXCLUSIVE = 33;
        SLIDER_DEFAULT_INK_PCT = 50;
        TEXT_TICK_SP = 14;
        SLIDER_TICK_LABELS_MAX = 4;
        ICON_ARROWS = new float[][] {{15f, 5f, 8f, 12f, 15f, 19f}, {9f, 5f, 16f, 12f, 9f, 19f}, {5f, 15f, 12f, 8f, 19f, 15f}, {5f, 9f, 12f, 16f, 19f, 9f}};
        ICON_RESET_RING = new float[] {7.0f, 7.8f, 9.8f, 5.9f, 13.1f, 5.6f, 16.2f, 7.0f, 18.3f, 10.3f, 18.3f, 13.7f, 16.2f, 17.0f, 12.6f, 18.5f, 8.8f, 17.6f, 6.4f, 15.3f};
        ICON_RESET_HEAD = new float[] {7.0f, 4.3f, 7.0f, 7.8f, 10.5f, 7.8f};
        HUB_HEADER_H_DP = 72;
        HUB_CARD_MIN_DP = 376;
        HUB_COLUMNS_MAX = 4;
        HUB_CARD_PAD_DP = SPACE_L_DP;
        HUB_TALL_ROWS = 2;
        STRIP_H_DP = 56;
        SERVICES_LISTED_MAX = Integer.MAX_VALUE;
        FEATURE_POP_W_DP = 320;
        LOGO_HEADER_DP = 64;
        LOGO_ABOUT_DP = 96;
        LOGO_FAINT_SHARE_PCT = 58;
        NAV_DIVIDER_DP = 1;
        LOGO_FAINT_ALPHA_DAY_PCT = 4;
        LOGO_FAINT_ALPHA_NIGHT_PCT = 3;
        LOGO_TILE_UNITS = 1024;
        LOGO_MARK_X = 206;
        LOGO_MARK_Y = 263;
        LOGO_MARK_W = 612;
        LOGO_MARK_H = 498;
        LOGO_TOP_BAR = new float[] {0f, 0f, 612f, 0f, 423f, 154.5f, 0f, 154.5f};
        LOGO_BOTTOM_BAR = new float[] {189f, 343.5f, 612f, 343.5f, 612f, 498f, 0f, 498f};
        LOGO_BARE_CAP_PCT = 115;
        UI_SIZE_KEY = "ui_size";
        UI_SIZE_NAMES = new String[] {"S", "M", "M+", "L", "XL"};
        UI_SIZE_PCT = new int[] {90, 100, 100, 115, 130};
        UI_SIZE_BIG = new boolean[] {false, false, true, true, true};
        UI_SIZE_DEFAULT = 1;
        UI_SIZE_FRAME = 1;
        UI_SIZE_LABEL = "UI size";
        UI_SIZE_NOTE = "Trial: pick the size to keep";
        SETTINGS_TITLE_SP = 30;
        SETTINGS_TAB_SP = 24;
        SETTINGS_TAB_H_DP = 52;
        SETTINGS_BODY_GAP_DP = SPACE_L_DP;
        TAB_FADE_HOLD_PCT = 55;
        TAB_LABEL_PAD_TOP_DP = 0;
        TAB_LABEL_LINE_PCT = 125;
        NAV_ROW_MAX_DP = 64;
        NAV_GUTTER_DP = SPACE_XL_DP;
        TAB_PAD_NARROW_DP = SPACE_L_DP;
        HEADER_SPARE_DP = SPACE_M_DP;
        SWITCH_BESIDE_MIN_DP = ROW_LABEL_MIN_DP + SWITCH_WIDTH_DP + TARGET_GAP_DP;
        PREVIEW_TOP_DP = APP_CARD_GAP_DP;
        // sign, HUD, readings, watch, camera, app, power bar, turn signals
        ICON_FEATURE_LINES = new float[][][] {
            {{9f, 12f, 15f, 12f}},
            {},
            {{4f, 19f, 4f, 9f}, {9f, 19f, 9f, 5f}, {14f, 19f, 14f, 12f}, {19f, 19f, 19f, 15f}},
            {{12f, 9f, 12f, 13f}, {12f, 13f, 14.5f, 15.5f}, {9f, 3f, 15f, 3f}},
            {{16f, 11f, 21f, 8f}, {21f, 8f, 21f, 16f}, {21f, 16f, 16f, 13f}},
            {{12f, 3f, 12f, 5f}, {12f, 19f, 12f, 21f}, {3f, 12f, 5f, 12f}, {19f, 12f, 21f, 12f}, {5.6f, 5.6f, 7f, 7f}, {17f, 17f, 18.4f, 18.4f},
                {5.6f, 18.4f, 7f, 17f}, {17f, 7f, 18.4f, 5.6f}},
            {{6f, 12f, 12f, 12f}},
            {{9f, 7f, 4f, 12f}, {4f, 12f, 9f, 17f}, {15f, 7f, 20f, 12f}, {20f, 12f, 15f, 17f}},
            {{12f, 7.5f, 12f, 7.6f}, {12f, 10.5f, 12f, 10.6f}, {12f, 13.5f, 12f, 13.6f}, {12f, 16.5f, 12f, 16.6f}},
            {{9f, 3f, 9f, 8f}, {15f, 3f, 15f, 8f}, {12f, 17f, 12f, 21f}},
            {{15f, 9f, 15f, 15f}, {18.5f, 6.5f, 18.5f, 17.5f}, {21.5f, 4.5f, 21.5f, 19.5f}}};
        ICON_FEATURE_CIRCLE = new float[][] {{12f, 12f, 8.5f}, {}, {}, {12f, 13f, 7f}, {}, {12f, 12f, 3f}, {}, {}, {}, {}, {}};
        ICON_FEATURE_BOX = new float[][] {{}, ICON_HUD, {}, {}, {3f, 7f, 13f, 10f, 2f}, {}, {3f, 9f, 18f, 6f, 1.5f}, {}, {7.5f, 3f, 9f, 18f, 3f}, {6f, 8f, 12f, 9f, 2f}, {3f, 6f, 8f, 12f, 2f}};

        apply(false);
    }

    private Theme() {
    }

    /** The audio usage of a chime channel (S35); a value that is not a channel gives Warning. */
    static int audioUsage(int channel) {
        return channel == Settings.CHANNEL_NAVIGATION ? AUDIO_USAGE_NAVIGATION : AUDIO_USAGE_WARNING;
    }

    /** The floating quick button's side in dp at a rail size step: its normal size scaled like the rail, never under the touch minimum (Q4, QH13). */
    static int quickButtonDp(int railSize) {
        int step = Math.max(0, Math.min(RAIL_SCALES.length - 1, railSize));
        return Math.max(TOUCH_MIN_DP, Math.round(QUICK_BUTTON_DP * RAIL_SCALES[step]));
    }

    /** True when the given {@code Configuration.uiMode} says night. */
    static boolean isNight(int uiMode) {
        return (uiMode & NIGHT_MASK) == NIGHT_YES;
    }

    /** The light-bar appearance bits for day, none for night (S89). */
    static int barsAppearance(boolean night) {
        return night ? 0 : BARS_LIGHT_APPEARANCE;
    }

    /** A dp or sp value at a UI size of {@code pct} percent, rounded to the nearest whole (halves up): every Settings size is a function of it. */
    static int sz(int base, int pct) {
        return (base * pct + PERCENT / 2) / PERCENT;
    }

    /** {@link #sz} that never goes under {@code floor} (the 44 dp face and the 48 dp touch target of SS7). */
    static int szMin(int base, int pct, int floor) {
        return Math.max(floor, sz(base, pct));
    }

    /** Night or day for a Theme setting (follow the car, always dark, always light) and the car's uiMode (S65). */
    static boolean nightFor(int mode, int uiMode) {
        if (mode == THEME_DARK) {
            return true;
        }
        if (mode == THEME_LIGHT) {
            return false;
        }
        return isNight(uiMode);
    }

    /** Sets every colour for day or night, with the rail at its default opacity (S47). */
    static void apply(boolean isNight) {
        apply(isNight, OPACITY_DEFAULT);
    }

    /** Sets every colour for day or night. {@code railOpacityPct} is how opaque the rail background is. */
    static void apply(boolean isNight, int railOpacityPct) {
        night = isNight;
        signFace = 0xFFFFFFFF;
        railSignFace = isNight ? 0xFFE6E9EC : signFace;
        signInk = 0xFF15181D;
        signRed = 0xFFD4242A;
        amber = 0xFFE0A100;
        invertedInk = 0xFFFFFFFF;
        // On the sign's white face in both modes, 4.5:1 or better
        signEdited = 0xFF076F97;
        edge =isNight ? EDGE_NIGHT.clone() : EDGE_DAY.clone();
        int railAlpha = ALPHA_MAX * Math.max(0, Math.min(PERCENT, railOpacityPct)) / PERCENT;
        if (isNight) {
            pageBg = 0xFF0E1417;
            surface = 0xFF151D22;
            raised = 0xFF1F2A30;
            line = 0xFF27333A;
            control = 0xFF5F6F78;
            pageInk = 0xFFE8EEF0;
            pageMuted = 0xFFA3AFB5;
            accent = 0xFF53C7E4;
            onAccent = 0xFF0E1417;
            stateOk = 0xFF63CF92;
            logoFaint = 0xFFFFFFFF;
            logoBareTop = 0xFFBDE5F1;
            logoBareBottom = 0xFFFFFFFF;
            mapLines = new int[] {0xFF9AA3B0, 0xFF5A8CFF, 0xFF53C7E4, 0xFF63CF92, 0xFFE8D530, 0xFFF08A2E, 0xFFE5484D, 0xFFD94BC0};
            mapEdited = 0xFFFF6FB5;
            mapSelected = 0xFFFFFFFF;
            mapMe = 0xFF8E5BFF;
            mapLand = 0xFF182329;
            mapSea = 0xFF0A1318;
            mapCoast = 0xFF2E3E47;
            mapBorder = 0xFF5A6E7A;
            mapPlace = 0xFF8C9AA3;
            mapCoverTagged = 0xFF5BB5A2;
            mapCoverUntagged = 0xFFFF5C93;
        } else {
            pageBg = 0xFFF2F0EC;
            surface = 0xFFFCFBF9;
            raised = 0xFFE9E6E1;
            line = 0xFFD8D5CF;
            control = 0xFF7C858B;
            pageInk = 0xFF172329;
            pageMuted = 0xFF4A5155;
            accent = 0xFF076F97;
            onAccent = 0xFFFFFFFF;
            stateOk = 0xFF227555;
            logoFaint = 0xFF076F97;
            logoBareTop = 0xFF3593B9;
            logoBareBottom = 0xFF076F97;
            mapLines = new int[] {0xFF6B7480, 0xFF2F6BFF, 0xFF076F97, 0xFF227555, 0xFF9A7B00, 0xFFC25E00, 0xFFD4242A, 0xFFC21FA8};
            mapEdited = 0xFFB0005A;
            mapSelected = 0xFF172329;
            mapMe = 0xFF5B2EE0;
            mapLand = 0xFFFAF8F5;
            mapSea = 0xFFD3E2E9;
            mapCoast = 0xFF9FB6C0;
            mapBorder = 0xFF7C8C96;
            mapPlace = 0xFF4F575C;
            mapCoverTagged = 0xFF2F7F6F;
            mapCoverUntagged = 0xFFD6336C;
        }
        // The icon's own colours, day and night alike (S184)
        logoTile = 0xFF087EAA;
        logoTop = 0xFFBDE5F1;
        logoBottom = 0xFFFFFFFF;
        bundledTint = isNight ? mix(surface, 0xFF3F8FE0, 22) : mix(surface, 0xFF2F8FD0, 16);
        bundledEdge = isNight ? 0xFF8796A0 : 0xFF5F6A71;
        folderLine = control;
        tabChosen = surface;
        tabRest = pageBg;
        mapBg = pageBg;
        mapMeHalo = (mapMe & 0x00FFFFFF) | ((ALPHA_MAX * MAP_ME_HALO_ALPHA_PCT / PERCENT) << 24);
        mapMeApproxAura = (mapMe & 0x00FFFFFF) | ((ALPHA_MAX * MAP_ME_APPROX_AURA_ALPHA_PCT / PERCENT) << 24);
        mapMeApproxFill = (mapMe & 0x00FFFFFF) | ((ALPHA_MAX * MAP_ME_APPROX_FILL_ALPHA_PCT / PERCENT) << 24);
        mapMeApproxRing = (mapMe & 0x00FFFFFF) | ((ALPHA_MAX * MAP_ME_APPROX_RING_ALPHA_PCT / PERCENT) << 24);
        mapNote = pageInk;
        mapLegendBg = (surface & 0x00FFFFFF) | (MAP_LEGEND_ALPHA << 24);
        railBg = (surface & 0x00FFFFFF) | (railAlpha << 24);
        chevronInk = pageInk;
        chevronHalo = surface;
        railInk = pageInk;
        railMuted = pageMuted;
        sliderDefault = mix(accent, pageInk, SLIDER_DEFAULT_INK_PCT);
        buttonBg = raised;
        buttonInk = pageInk;
        osmGreen = stateOk;
        carPurple = accent;
        chargePct = isNight ? 0xFFB79CF0 : 0xFF6D4AC9;
        warnInk = isNight ? amber : 0xFF8A5A00;
    }

    /** The faint mark's opacity now in use, percent: LOGO_FAINT_ALPHA_DAY_PCT by day and LOGO_FAINT_ALPHA_NIGHT_PCT by night (S118). */
    static int logoFaintAlphaPct() {
        return night ? LOGO_FAINT_ALPHA_NIGHT_PCT : LOGO_FAINT_ALPHA_DAY_PCT;
    }

    /** The faint mark's colour with its opacity, as drawn over the page. */
    static int logoFaintFill() {
        return (logoFaint & 0x00FFFFFF) | ((ALPHA_MAX * logoFaintAlphaPct() / PERCENT) << 24);
    }

    /** Translucent top colour for the shaded gradient under a charging chart curve. */
    static int chargeFillTop(int colour) {
        return (colour & 0x00FFFFFF) | ((ALPHA_MAX * CHARGE_FILL_ALPHA_PCT / PERCENT) << 24);
    }

    /** Fully transparent bottom colour matching a charging chart curve's hue. */
    static int chargeFillBot(int colour) {
        return colour & 0x00FFFFFF;
    }

    /** The page colour with the faint mark over it: the colour behind text and controls where the mark is. */
    static int pageUnderMark() {
        int a = logoFaintAlphaPct();
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int back = (pageBg >> shift) & 0xFF;
            int front = (logoFaint >> shift) & 0xFF;
            out |= ((back * (PERCENT - a) + front * a) / PERCENT) << shift;
        }
        return out;
    }

    /** {@code front} over {@code back} at {@code pct} percent of front, opaque, per channel. */
    static int mix(int back, int front, int pct) {
        int out = ALPHA_MAX << 24;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int b = (back >> shift) & ALPHA_MAX;
            int f = (front >> shift) & ALPHA_MAX;
            out |= ((b * (PERCENT - pct) + f * pct) / PERCENT) << shift;
        }
        return out;
    }

    /** The open feature tab's fill {@code pct} percent down its height (U22, U24): the accent to TAB_FADE_HOLD_PCT, then a straight fade to the page colour at the bottom. */
    static int tabFadeAt(int pct) {
        if (pct <= TAB_FADE_HOLD_PCT) {
            return accent;
        }
        return mix(accent, pageBg, (pct - TAB_FADE_HOLD_PCT) * PERCENT / (PERCENT - TAB_FADE_HOLD_PCT));
    }

    /** The Undo pill's fill: the surface colour at PILL_ALPHA_PCT (S113). */
    static int pillBg() {
        return (surface & 0x00FFFFFF) | ((ALPHA_MAX * PILL_ALPHA_PCT / PERCENT) << 24);
    }

    /** A status pill's colour for its state (home-cards HC12): green, amber, red or grey, numbered as in {@link HomeCards}. */
    static int pillColour(int state) {
        return new int[] {stateOk, amber, signRed, control}[state];
    }

    /** A status pill's fill: its state colour at PILL_FILL_PCT over the surface, opaque, in the current mode. */
    static int pillFill(int state) {
        return mix(surface, pillColour(state), PILL_FILL_PCT);
    }

    /** A pressed position arrow's face (fine-position): the accent at POS_PRESS_PCT over the raised face, opaque, in the current mode. */
    static int posPressed() {
        int out = ALPHA_MAX << 24;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int top = (accent >> shift) & ALPHA_MAX;
            int under = (raised >> shift) & ALPHA_MAX;
            out |= ((top * POS_PRESS_PCT + under * (PERCENT - POS_PRESS_PCT)) / PERCENT) << shift;
        }
        return out;
    }

    /** Every text colour with the background it is drawn on, in the current mode: {foreground, background}. */
    static int[][] textPairs() {
        int railOver = (surface & 0x00FFFFFF) | (ALPHA_MAX << 24);
        return new int[][] {
            {pageInk, tabChosen}, {pageMuted, tabRest}, {pageInk, pageBg}, {pageMuted, pageBg}, {pageInk, surface}, {pageMuted, surface}, {pageInk, raised}, {pageMuted, raised},
            {accent, pageBg}, {accent, surface}, {accent, raised}, {onAccent, accent}, {stateOk, raised},
            {pageInk, pillFill(0)}, {pageInk, pillFill(1)}, {pageInk, pillFill(2)}, {pageInk, pillFill(3)},
            {pageInk, pageUnderMark()}, {pageMuted, pageUnderMark()}, {accent, pageUnderMark()},
            {railInk, railOver}, {railMuted, railOver}, {buttonInk, buttonBg}, {railMuted, buttonBg}, {osmGreen, buttonBg},
            {carPurple, buttonBg}, {signInk, signFace}, {signEdited, signFace}, {mapNote, mapBg},
            {warnInk, railOver}, {accent, railOver}, {signInk, railSignFace}, {signEdited, railSignFace}, {hudEdited, hudFace}, {hudMark, hudFace}, {mapPlace, mapLand}, {mapPlace, mapSea}, {pageInk, bundledTint}, {pageMuted, bundledTint},
        };
    }

    /** Every control drawn without text with the colour behind it, in the current mode: {foreground, background}; each needs CONTROL_CONTRAST_MIN. */
    static int[][] controlPairs() {
        return new int[][] {{control, surface}, {control, pageBg}, {control, pageUnderMark()}, {pageInk, control}, {chevronInk, chevronHalo},
            {folderLine, surface}, {folderLine, pageBg}, {sliderDefault, surface}, {sliderDefault, pageBg},
            {bundledEdge, bundledTint}, {accent, bundledTint}};
    }
}
