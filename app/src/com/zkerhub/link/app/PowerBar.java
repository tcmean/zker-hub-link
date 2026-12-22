package com.zkerhub.link.app;

import java.util.Map;

/**
 * The power bar's rules (DECISIONS power-bar D3, D4). Pure Java: what the car's three readings mean, the smoothing, the look read from the
 * stored settings, the bands and cells to draw, and where the centre-screen bar's window goes. Every number is a {@link Theme} value.
 *
 * <p>A centre-zero bar: acceleration grows right of the centre (up when vertical), regeneration left of it (down). The acceleration is the
 * accelerator depth over "Full bar at"; the regeneration is a full band while the power flow reports a regeneration code, or, with the
 * brake-strength switch on, the brake depth over "Full regen at" while it does. A value of 255 (the car's parked value), a negative, a
 * non-number, an error and a refusal are 0, never a crash. The power flow is read as an exact integer: about 604 million, where a float
 * would run neighbouring codes together.</p>
 */
final class PowerBar {
    static final int HORIZONTAL = 0;
    static final int VERTICAL = 1;
    static final int ROUND = 0;
    static final int SQUARE = 1;
    static final int SOLID = 0;
    static final int SEGMENTED = 1;
    /** How a segmented bar fills: whole cells, or the leading cell part by part (power-bar D10). */
    static final int STEP = 0;
    static final int SMOOTH = 1;
    /** What a cell shows: not lit, acceleration, regeneration. */
    static final int CELL_OFF = 0;
    static final int CELL_ACCEL = 1;
    static final int CELL_REGEN = 2;
    /** The HUD's Look: the bar, or an analog style (M8d; later builds add styles after the sweep). */
    static final int LOOK_BAR = 0;
    static final int LOOK_SWEEP = 1;
    /** Whether the glow while rising can be drawn: a meter with the option on and the acceleration shown. Otherwise the glide asks for no frames for it (M9b). */
    static boolean riseWanted(boolean meter, Look look) {
        return meter && look.riseGlow && look.show != SHOW_REGEN;
    }

    /** Whether the Glow while rising rows apply: the HUD or the centre screen draws an analog meter. */
    static boolean meterOptionsFree(Look look) {
        return look.hudMeter() || look.screenMeter();
    }

    /** Whether the colour by level applies to the look: every look but the zone meters (zoned sweep, shift, eco), which keep their zone colours in both modes (power-bar D12, D12a). */
    static boolean colourFree(Look look) {
        return PowerColour.zone(look) < 0 || PowerColour.zone(look.forScreen()) < 0;
    }

    /** What a Look id is (Theme.POWER_LOOK_KINDS): the bar, an analog meter, or a glow along the edge. */
    static final int KIND_BAR = 0;
    static final int KIND_METER = 1;
    static final int KIND_EDGE = 2;
    /** The HUD's power edge looks (hud-edge-glow B2, D4): after the meter, so a stored Look keeps its meaning. */
    static final int LOOK_EDGE_FILL = 2;
    static final int LOOK_EDGE_BRIGHT = 3;
    static final int LOOK_EDGE_SPLIT = 4;
    static final int LOOK_EDGE_TWO = 5;
    static final int LOOK_EDGE_LED = 6;
    /**
     * The other nineteen analog meters' Look ids (power-meters M9), after the edge looks so a stored Look keeps its meaning; each is KIND_METER in Theme.POWER_LOOK_KINDS. A UI class writes
     * only numbers up to 8, so the first two are here and the others are Theme's ({@code Theme.POWER_LOOK_ZONED} on).
     */
    static final int LOOK_DIAL = 7;
    static final int LOOK_HALF = 8;
    /** What the bar, the edge looks and the meters show (M1, M9a): both sides, the acceleration alone or the regeneration alone, the one side over the whole length from the start. */
    static final int SHOW_BOTH = 0;
    static final int SHOW_ACCEL = 1;
    static final int SHOW_REGEN = 2;
    /** The split circle's cut: acceleration on the top half, or on the right half. */
    static final int CUT_TB = 0;
    static final int CUT_LR = 1;
    /** The edge a power edge look sits on: bottom (default) or top. */
    static final int EDGE_BOTTOM = 0;
    static final int EDGE_TOP = 1;

    private PowerBar() {
    }

    /** What the three places share, and each place's own size: read from the stored settings, every value inside its Theme range. */
    static final class Look {
        boolean floatOn;
        boolean hudOn;
        /** The floating meter or thick bar is minimized to the thin bar in place (power-float-controls C4). */
        boolean mini;
        int orient;
        int hudOrient;
        int corner;
        int style;
        int fill;
        int accelColour;
        int regenColour;
        int track;
        int full;
        int smooth;
        boolean brake;
        int brakeFull;
        int regenLen;
        /** The regeneration estimate (power-bar D27a): 0 Off (the band at the regen length while the car regenerates), 1 A, 2 B, 3 C, 4 D; Full at in hundredths of a g, Lift point in percent pedal, Smoothing in tenths of a second, Car mass in kg, Regen max in kW. */
        int regenEst;
        int regenAFull;
        int regenLift;
        int regenTau;
        int regenMass;
        int regenKw;
        int len;
        int thick;
        /** Whether the bar look has its own stored length and thickness (D31): the thin bar uses them, else the Theme default. */
        boolean lenSet;
        boolean thickSet;
        int hudLen;
        int hudThick;
        int hudLook;
        /** The centre screen's own Look id (power-bar D30): the bar or a meter, never an edge look. */
        int screenLook;
        int meterSize;
        int meterHud;
        boolean labels;
        boolean marks;
        boolean peak;
        int edgeAt;
        int edgeThick;
        int edgeLen;
        int edgePos;
        int edgeStr;
        int edgeReach;
        int segs;
        /** How far in from the top and the bottom edge a signal band on that edge pushes the power band (E7a, D10); 0 each where there is none. */
        int[] edgeIn = new int[2];
        /** Glow while rising (M3): on or off, and its strength in percent; the split circle's cut. */
        boolean riseGlow;
        int riseStr;
        int cut;
        /** Colour by level (D12): the colour changes with the share (else each side keeps its chosen colour), and the colour at full, an index of POWER_COLOURS. */
        boolean levelColour;
        int fullColour;
        /** The regeneration's colour at full, an index of POWER_COLOURS. */
        int fullRegen;
        /** Stand out on the map (D13): the centre-screen bar and meter get a plate and an outline. */
        boolean stand;
        /** The glow's strength in percent of D26a's alphas and the outline choice (power-bar D26c): the stored values while Adjust is on, else the defaults. */
        int glowPct;
        int outlineMode;
        /** Whether the Adjust switch is on (it only shows its two rows; the values above are already the defaults while it is off). */
        boolean standAdjust;
        int show;
        /** Visibility of each place (power-bar D14a): how far its faint parts are lifted, in percent; each place draws with its own. */
        int visHud;
        int visCentre;
        /** Opacity of the whole bar or meter in each place (power-bar D28a), in percent. */
        int opHud = Theme.ITEM_OPACITY_DEFAULT;
        int opCentre = Theme.ITEM_OPACITY_DEFAULT;
        /** The Visibility, the Opacity and the Look the drawing in hand uses: as read; a place's drawing sets its own with {@link #withPlace}. */
        int vis;
        int op = Theme.ITEM_OPACITY_DEFAULT;

        /** A copy of this look that a place draws with its own Visibility, its own Opacity and its own Look id (the centre screen's, {@link #screenLook}, or the HUD's). */
        Look withPlace(int pct, int opacity, int lookId) {
            Look c = new Look();
            c.floatOn = floatOn;
            c.hudOn = hudOn;
            c.mini = mini;
            c.orient = orient;
            c.hudOrient = hudOrient;
            c.corner = corner;
            c.style = style;
            c.fill = fill;
            c.accelColour = accelColour;
            c.regenColour = regenColour;
            c.track = track;
            c.full = full;
            c.smooth = smooth;
            c.brake = brake;
            c.brakeFull = brakeFull;
            c.regenLen = regenLen;
            c.regenEst = regenEst;
            c.regenAFull = regenAFull;
            c.regenLift = regenLift;
            c.regenTau = regenTau;
            c.regenMass = regenMass;
            c.regenKw = regenKw;
            c.len = len;
            c.thick = thick;
            c.lenSet = lenSet;
            c.thickSet = thickSet;
            c.hudLen = hudLen;
            c.hudThick = hudThick;
            c.hudLook = lookId;
            c.screenLook = screenLook;
            c.meterSize = meterSize;
            c.meterHud = meterHud;
            c.labels = labels;
            c.marks = marks;
            c.peak = peak;
            c.edgeAt = edgeAt;
            c.edgeThick = edgeThick;
            c.edgeLen = edgeLen;
            c.edgePos = edgePos;
            c.edgeStr = edgeStr;
            c.edgeReach = edgeReach;
            c.segs = segs;
            c.edgeIn = edgeIn;
            c.riseGlow = riseGlow;
            c.riseStr = riseStr;
            c.cut = cut;
            c.levelColour = levelColour;
            c.fullColour = fullColour;
            c.fullRegen = fullRegen;
            c.stand = stand;
            c.glowPct = glowPct;
            c.outlineMode = outlineMode;
            c.standAdjust = standAdjust;
            c.show = show;
            c.visHud = visHud;
            c.visCentre = visCentre;
            c.opHud = opHud;
            c.opCentre = opCentre;
            c.vis = pct;
            c.op = opacity;
            return c;
        }

        /** Whether the centre-screen bar is vertical. */
        boolean vertical() {
            return orient == VERTICAL;
        }

        /** Whether the HUD bar is vertical: it has its own direction (power-bar D9). */
        boolean hudVertical() {
            return hudOrient == VERTICAL;
        }

        /** Whether the HUD draws an analog meter: its Look is the sweep. */
        boolean hudMeter() {
            return Theme.POWER_LOOK_KINDS[hudLook] == KIND_METER;
        }

        /** Whether the HUD draws a power edge look along its edge (hud-edge-glow B2): its Look is one of the edge looks. */
        boolean hudEdge() {
            return Theme.POWER_LOOK_KINDS[hudLook] == KIND_EDGE;
        }

        /** Whether the centre screen draws a meter: its own Look is one (D30). */
        boolean screenMeter() {
            return Theme.POWER_LOOK_KINDS[screenLook] == KIND_METER;
        }

        /** The look the centre screen's window draws: this one with the screen's Look, Visibility and Opacity (D30, D28a). */
        Look forScreen() {
            return withPlace(visCentre, opCentre, screenLook);
        }

        /** Whether the floating window draws the meter now: the meter look, and not minimized (a minimized look is always the thin bar, power-float-controls C3, C4). */
        boolean meterShown() {
            return screenMeter() && !mini;
        }

        boolean any() {
            return floatOn || hudOn;
        }

        /** Whether every setting is the same as {@code o}'s. */
        boolean sameAs(Look o) {
            return o != null && floatOn == o.floatOn && hudOn == o.hudOn && mini == o.mini && orient == o.orient && hudOrient == o.hudOrient && corner == o.corner && style == o.style && fill == o.fill
                    && accelColour == o.accelColour && regenColour == o.regenColour && track == o.track && full == o.full && smooth == o.smooth
                    && brake == o.brake && brakeFull == o.brakeFull && regenLen == o.regenLen && regenEst == o.regenEst && regenAFull == o.regenAFull && regenLift == o.regenLift && regenTau == o.regenTau
                    && regenMass == o.regenMass && regenKw == o.regenKw && len == o.len && thick == o.thick && lenSet == o.lenSet && thickSet == o.thickSet && hudLen == o.hudLen && hudThick == o.hudThick
                    && hudLook == o.hudLook && screenLook == o.screenLook && meterSize == o.meterSize && meterHud == o.meterHud && labels == o.labels
                    && marks == o.marks && peak == o.peak
                    && edgeAt == o.edgeAt && edgeThick == o.edgeThick && edgeLen == o.edgeLen && edgePos == o.edgePos && edgeStr == o.edgeStr && edgeReach == o.edgeReach
                    && segs == o.segs && riseGlow == o.riseGlow && riseStr == o.riseStr && levelColour == o.levelColour && fullColour == o.fullColour && fullRegen == o.fullRegen && stand == o.stand && glowPct == o.glowPct && outlineMode == o.outlineMode && standAdjust == o.standAdjust && cut == o.cut && show == o.show && visHud == o.visHud && visCentre == o.visCentre && opHud == o.opHud && opCentre == o.opCentre && vis == o.vis && op == o.op
                    && java.util.Arrays.equals(edgeIn, o.edgeIn);
        }
    }

    /** The stored values of a choice with {@code n} options: 0 up to n - 1. */
    static long[] indexes(int n) {
        long[] out = new long[n];
        for (int i = 0; i < n; i++) {
            out[i] = i;
        }
        return out;
    }

    static int clamp(int v, int low, int high) {
        return Math.max(low, Math.min(high, v));
    }

    /** One stored number on its slider's grid inside {@code low} to {@code high}; off the grid or out of range is the default. */
    static int onGrid(Map<String, ?> m, String key, int low, int high, int step, int fallback) {
        int v = SettingsCodec.integer(m, key, fallback);
        return v < low || v > high || (v - low) % step != 0 ? fallback : v;
    }

    /** Whether a Look id can be the centre screen's: the bar or a meter (D30). */
    static boolean screenLookOk(int id) {
        return id >= LOOK_BAR && id < Theme.POWER_LOOK_KINDS.length && Theme.POWER_LOOK_KINDS[id] != KIND_EDGE;
    }

    /**
     * The centre screen's Look for a store that has none (D30, D30a): the older Analog switch on and the HUD a meter give that meter, anything else the bar. The app writes it
     * once, the first time it reads the settings ({@link AppPrefs}), so the screen never follows a later change of the HUD's Look; this read-only form serves a map with no key.
     */
    static int migratedScreenLook(Map<String, ?> m) {
        int hud = SettingsCodec.integer(m, SettingsCodec.POWER_HUD_LOOK, LOOK_BAR);
        hud = hud < LOOK_BAR || hud >= Theme.POWER_LOOK_NAMES.length ? LOOK_BAR : hud;
        return SettingsCodec.bool(m, SettingsCodec.POWER_SCREEN_ANALOG, false) && Theme.POWER_LOOK_KINDS[hud] == KIND_METER ? hud : LOOK_BAR;
    }

    /** The look from the stored settings; a missing or damaged value is its default. */
    static Look look(Map<String, ?> m) {
        return look(m, HudModes.shared().shown());
    }

    /** The look in a mode: the mode decides whether a signal band is drawn on a power band's edge (D18), so how far the power band stacks in. */
    static Look look(Map<String, ?> m, HudMode mode) {
        Look l = new Look();
        l.floatOn = SettingsCodec.bool(m, SettingsCodec.POWER_FLOAT, true);
        l.hudOn = SettingsCodec.bool(m, SettingsCodec.POWER_HUD, true);
        int shared = SettingsCodec.integer(m, SettingsCodec.POWER_ORIENT_SHARED, HORIZONTAL);
        l.orient = clamp(SettingsCodec.integer(m, SettingsCodec.POWER_ORIENT, shared), HORIZONTAL, Theme.POWER_ORIENT_NAMES.length - 1);
        l.hudOrient = clamp(SettingsCodec.integer(m, SettingsCodec.POWER_HUD_ORIENT, shared), HORIZONTAL, Theme.POWER_ORIENT_NAMES.length - 1);
        l.mini = SettingsCodec.bool(m, SettingsCodec.POWER_MINI, false);
        l.corner = clamp(SettingsCodec.integer(m, SettingsCodec.POWER_CORNER, ROUND), ROUND, Theme.POWER_CORNER_NAMES.length - 1);
        l.style = clamp(SettingsCodec.integer(m, SettingsCodec.POWER_STYLE, SOLID), SOLID, Theme.POWER_STYLE_NAMES.length - 1);
        l.fill = clamp(SettingsCodec.integer(m, SettingsCodec.POWER_FILL, STEP), STEP, Theme.POWER_FILL_NAMES.length - 1);
        l.accelColour = clamp(SettingsCodec.integer(m, SettingsCodec.POWER_ACCEL_COLOUR, Theme.POWER_ACCEL_COLOUR_DEFAULT), 0, Theme.POWER_COLOURS.length - 1);
        l.regenColour = clamp(SettingsCodec.integer(m, SettingsCodec.POWER_REGEN_COLOUR, Theme.POWER_REGEN_COLOUR_DEFAULT), 0, Theme.POWER_COLOURS.length - 1);
        l.track = onGrid(m, SettingsCodec.POWER_TRACK, Theme.POWER_TRACK_MIN, Theme.POWER_TRACK_MAX, Theme.POWER_TRACK_STEP, Theme.POWER_TRACK_DEFAULT);
        l.full = onGrid(m, SettingsCodec.POWER_FULL, Theme.POWER_FULL_MIN, Theme.POWER_FULL_MAX, Theme.POWER_FULL_STEP, Theme.POWER_FULL_DEFAULT);
        l.smooth = clamp(SettingsCodec.integer(m, SettingsCodec.POWER_SMOOTH, 0), 0, Theme.POWER_SMOOTH_MS.length - 1);
        l.brake = SettingsCodec.bool(m, SettingsCodec.POWER_BRAKE, false);
        l.brakeFull = onGrid(m, SettingsCodec.POWER_BRAKE_FULL, Theme.POWER_BRAKE_FULL_MIN, Theme.POWER_BRAKE_FULL_MAX, Theme.POWER_BRAKE_FULL_STEP,
                Theme.POWER_BRAKE_FULL);
        l.regenLen = onGrid(m, SettingsCodec.POWER_REGEN_LEN, Theme.POWER_REGEN_ON_MIN, Theme.POWER_REGEN_ON_MAX, Theme.POWER_REGEN_ON_STEP,
                Theme.POWER_REGEN_ON_PCT);
        l.regenEst = onGrid(m, SettingsCodec.POWER_REGEN_EST, 0, Theme.POWER_REGEN_EST_NAMES.length - 1, 1, Theme.POWER_REGEN_EST_DEFAULT);
        l.regenAFull = onGrid(m, SettingsCodec.POWER_REGEN_AFULL, Theme.POWER_REGEN_AFULL_MIN, Theme.POWER_REGEN_AFULL_MAX, Theme.POWER_REGEN_AFULL_STEP,
                Theme.POWER_REGEN_AFULL_DEFAULT);
        l.regenLift = onGrid(m, SettingsCodec.POWER_REGEN_LIFT, Theme.POWER_REGEN_LIFT_MIN, Theme.POWER_REGEN_LIFT_MAX, Theme.POWER_REGEN_LIFT_STEP,
                Theme.POWER_REGEN_LIFT_DEFAULT);
        l.regenTau = onGrid(m, SettingsCodec.POWER_REGEN_TAU, Theme.POWER_REGEN_TAU_MIN, Theme.POWER_REGEN_TAU_MAX, Theme.POWER_REGEN_TAU_STEP,
                Theme.POWER_REGEN_TAU_DEFAULT);
        l.regenMass = onGrid(m, SettingsCodec.POWER_REGEN_MASS, Theme.POWER_REGEN_MASS_MIN, Theme.POWER_REGEN_MASS_MAX, Theme.POWER_REGEN_MASS_STEP,
                Theme.POWER_REGEN_MASS_DEFAULT);
        l.regenKw = onGrid(m, SettingsCodec.POWER_REGEN_KW, Theme.POWER_REGEN_KW_MIN, Theme.POWER_REGEN_KW_MAX, Theme.POWER_REGEN_KW_STEP, Theme.POWER_REGEN_KW_DEFAULT);
        l.len = onGrid(m, SettingsCodec.POWER_LEN, Theme.POWER_LEN_DP_MIN, Theme.POWER_LEN_DP_MAX, Theme.POWER_LEN_DP_STEP, Theme.POWER_LEN_DP_DEFAULT);
        l.thick = onGrid(m, SettingsCodec.POWER_THICK, Theme.POWER_THICK_DP_MIN, Theme.POWER_THICK_DP_MAX, Theme.POWER_THICK_DP_STEP, Theme.POWER_THICK_DP_DEFAULT);
        l.lenSet = l.len != Theme.POWER_LEN_DP_DEFAULT || SettingsCodec.integer(m, SettingsCodec.POWER_LEN, -1) == l.len;
        l.thickSet = l.thick != Theme.POWER_THICK_DP_DEFAULT || SettingsCodec.integer(m, SettingsCodec.POWER_THICK, -1) == l.thick;
        l.hudLen = onGrid(m, SettingsCodec.POWER_HUD_LEN, Theme.POWER_HUD_LEN_MIN, Theme.POWER_HUD_LEN_MAX, Theme.POWER_HUD_LEN_STEP, Theme.POWER_HUD_LEN_DEFAULT);
        l.hudThick = onGrid(m, SettingsCodec.POWER_HUD_THICK, Theme.POWER_HUD_THICK_MIN, Theme.POWER_HUD_THICK_MAX, Theme.POWER_HUD_THICK_STEP,
                Theme.POWER_HUD_THICK_DEFAULT);
        int looks = SettingsCodec.integer(m, SettingsCodec.POWER_HUD_LOOK, Theme.POWER_LOOK_LADDER);
        // A Look this build does not know (a later build's style, damage) is the default, never the nearest style
        l.hudLook = looks < LOOK_BAR || looks >= Theme.POWER_LOOK_NAMES.length ? Theme.POWER_LOOK_LADDER : looks;
        // The centre screen's own Look (D30). An older store has only the Analog switch: on, the screen drew the HUD's meter, so that is the Look it becomes; off or a bar HUD, the bar
        int own = SettingsCodec.integer(m, SettingsCodec.POWER_SCREEN_LOOK, -1);
        int migrated = migratedScreenLook(m);
        // A Look that is not the bar or a meter (an edge look, a later build's id, damage) is the bar
        l.screenLook = m.containsKey(SettingsCodec.POWER_SCREEN_LOOK) ? (screenLookOk(own) ? own : LOOK_BAR) : migrated;
        l.meterSize = onGrid(m, SettingsCodec.POWER_METER_SIZE, Theme.POWER_METER_SIZE_MIN, Theme.POWER_METER_SIZE_MAX, Theme.POWER_METER_SIZE_STEP,
                Theme.POWER_METER_SIZE_DEFAULT);
        l.meterHud = onGrid(m, SettingsCodec.POWER_METER_HUD_SIZE, Theme.POWER_METER_HUD_MIN, Theme.POWER_METER_HUD_MAX, Theme.POWER_METER_HUD_STEP,
                Theme.POWER_METER_HUD_DEFAULT);
        l.labels = SettingsCodec.bool(m, SettingsCodec.POWER_METER_LABELS, true);
        l.marks = SettingsCodec.bool(m, SettingsCodec.POWER_METER_MARKS, true);
        l.peak = SettingsCodec.bool(m, SettingsCodec.POWER_METER_PEAK, true);
        l.edgeAt = clamp(SettingsCodec.integer(m, SettingsCodec.POWER_EDGE, EDGE_BOTTOM), EDGE_BOTTOM, EDGE_TOP);
        l.edgeThick = onGrid(m, SettingsCodec.POWER_EDGE_THICK, Theme.POWER_EDGE_THICK_MIN, Theme.POWER_EDGE_THICK_MAX, Theme.POWER_EDGE_THICK_STEP, Theme.POWER_EDGE_THICK_DEFAULT);
        l.edgeLen = onGrid(m, SettingsCodec.POWER_EDGE_LEN, Theme.POWER_EDGE_LEN_MIN, Theme.POWER_EDGE_LEN_MAX, Theme.POWER_EDGE_LEN_STEP, Theme.POWER_EDGE_LEN_DEFAULT);
        l.edgePos = onGrid(m, SettingsCodec.POWER_EDGE_POS, Theme.POWER_EDGE_POS_MIN, Theme.POWER_EDGE_POS_MAX, Theme.POWER_EDGE_POS_STEP, Theme.POWER_EDGE_POS_DEFAULT);
        l.edgeStr = onGrid(m, SettingsCodec.POWER_EDGE_STR, Theme.POWER_EDGE_STR_MIN, Theme.POWER_EDGE_STR_MAX, Theme.POWER_EDGE_STR_STEP, Theme.POWER_EDGE_STR_DEFAULT);
        l.edgeReach = onGrid(m, SettingsCodec.POWER_EDGE_REACH, Theme.POWER_EDGE_REACH_MIN, Theme.POWER_EDGE_REACH_MAX, Theme.POWER_EDGE_REACH_STEP, Theme.POWER_EDGE_REACH_DEFAULT);
        l.segs = onGrid(m, SettingsCodec.POWER_SEGMENTS, Theme.POWER_SEGMENTS_MIN, Theme.POWER_SEGMENTS_MAX, Theme.POWER_SEGMENTS_STEP, Theme.POWER_SEGMENTS);
        l.riseGlow = SettingsCodec.bool(m, SettingsCodec.POWER_RISE_GLOW, false);
        l.riseStr = onGrid(m, SettingsCodec.POWER_RISE_STR, Theme.POWER_RISE_STR_MIN, Theme.POWER_RISE_STR_MAX, Theme.POWER_RISE_STR_STEP, Theme.POWER_RISE_STR_DEFAULT);
        // An End colour from an older build (0 off, else a colour of POWER_COLOURS plus one) is read once: with one on and no choice of the new setting stored, the look changes with level to that colour (D12)
        int oldAccel = onGrid(m, SettingsCodec.POWER_END_ACCEL, 0, Theme.POWER_COLOURS.length, 1, 0);
        int oldRegen = onGrid(m, SettingsCodec.POWER_END_REGEN, 0, Theme.POWER_COLOURS.length, 1, 0);
        int old = Math.max(oldAccel, oldRegen);
        l.levelColour = m.containsKey(SettingsCodec.POWER_COLOUR_MODE) ? onGrid(m, SettingsCodec.POWER_COLOUR_MODE, 0, Theme.POWER_COLOUR_MODE_NAMES.length - 1, 1, 1) == 1 : true;
        l.fullColour = onGrid(m, SettingsCodec.POWER_FULL_COLOUR, 0, Theme.POWER_COLOURS.length - 1, 1, oldAccel > 0 && !m.containsKey(SettingsCodec.POWER_FULL_COLOUR) ? oldAccel - 1 : Theme.POWER_FULL_COLOUR_DEFAULT);
        l.fullRegen = onGrid(m, SettingsCodec.POWER_FULL_REGEN, 0, Theme.POWER_COLOURS.length - 1, 1, oldRegen > 0 && !m.containsKey(SettingsCodec.POWER_FULL_REGEN) ? oldRegen - 1 : Theme.POWER_FULL_REGEN_DEFAULT);
        l.stand = SettingsCodec.bool(m, SettingsCodec.POWER_STAND, true);
        // Adjust off: the defaults, whatever is stored for the two values (D26c)
        boolean adjust = SettingsCodec.bool(m, SettingsCodec.POWER_STAND_ADJUST, false);
        l.standAdjust = adjust;
        l.glowPct = adjust ? onGrid(m, SettingsCodec.POWER_STAND_GLOW, Theme.POWER_GLOW_MIN, Theme.POWER_GLOW_MAX, Theme.POWER_GLOW_STEP, Theme.POWER_GLOW_DEFAULT) : Theme.POWER_GLOW_DEFAULT;
        l.outlineMode = adjust ? onGrid(m, SettingsCodec.POWER_STAND_OUTLINE, Theme.POWER_OUTLINE_OFF, Theme.POWER_OUTLINE_ALWAYS, 1, Theme.POWER_OUTLINE_NEEDED) : Theme.POWER_OUTLINE_NEEDED;
        l.show = onGrid(m, SettingsCodec.POWER_SHOW, SHOW_BOTH, Theme.POWER_SHOW_NAMES.length - 1, 1, SHOW_BOTH);
        l.visHud = onGrid(m, SettingsCodec.POWER_VIS_HUD, Theme.POWER_VIS_MIN, Theme.POWER_VIS_MAX, Theme.POWER_VIS_STEP, Theme.POWER_VIS_HUD_DEFAULT);
        l.visCentre = onGrid(m, SettingsCodec.POWER_VIS_SCREEN, Theme.POWER_VIS_MIN, Theme.POWER_VIS_MAX, Theme.POWER_VIS_STEP, Theme.POWER_VIS_SCREEN_DEFAULT);
        l.opHud = SettingsCodec.itemOpacity(m, SettingsCodec.POWER_OP_HUD);
        l.opCentre = SettingsCodec.itemOpacity(m, SettingsCodec.POWER_OP_SCREEN);
        // after the Show: the band stacks only on an edge it is drawn on (D20)
        l.edgeIn = PowerEdge.inwardOf(m, l, mode);
        l.cut = onGrid(m, SettingsCodec.POWER_METER_CUT, CUT_TB, Theme.POWER_CUT_NAMES.length - 1, 1, CUT_TB);
        return l;
    }

    /* ------------------------------------------------------------------ what the readings mean */

    /** A pedal depth from the car's text: 0 for 255 in any form, a negative, NaN, an infinity, a non-number, an error, a refusal and null. */
    static double depth(String text) {
        if (text == null) {
            return 0;
        }
        String t = text.trim();
        if (t.isEmpty() || t.startsWith("!")) {
            return 0;
        }
        double v;
        try {
            v = Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return 0;
        }
        if (Double.isNaN(v) || Double.isInfinite(v) || v == Theme.POWER_SENTINEL || v < 0) {
            return 0;
        }
        return v;
    }

    /** A target share below {@link Theme#POWER_ZERO_SHARE} is 0, before any smoothing, so a tiny reading shows nothing in either style (power-bar D6a). */
    static double zero(double share) {
        return share < Theme.POWER_ZERO_SHARE ? 0 : share;
    }

    /** The acceleration as a share of the bar's half, 0 to 1: the depth over "Full bar at", which never counts as less than its minimum. */
    static double accel(String text, int full) {
        return Math.min(1, depth(text) / Math.max(full, Theme.POWER_FULL_MIN));
    }

    /** The power flow as the exact whole number the car gave, in decimal, 0x or a whole number with a fraction of zero; null for anything else. */
    static Long exact(String text) {
        if (text == null) {
            return null;
        }
        String t = text.trim();
        if (t.isEmpty() || t.startsWith("!")) {
            return null;
        }
        try {
            // decimal (a leading zero is still decimal) or 0x hex, never octal
            return t.matches("[+-]?0[xX][0-9a-fA-F]+") ? Long.decode(t) : Long.valueOf(Long.parseLong(t));
        } catch (NumberFormatException e) {
            // not a plain whole number: a spelling like 604045589.0 is still exact in a double (the codes are far below 2^53)
        }
        try {
            double d = Double.parseDouble(t);
            return d == Math.rint(d) && !Double.isInfinite(d) ? Long.valueOf((long) d) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Whether the power flow says the car is regenerating: one of the Theme codes, exactly. */
    static boolean regenCode(String flow) {
        Long code = exact(flow);
        if (code == null) {
            return false;
        }
        for (int c : Theme.POWER_REGEN_CODES) {
            if (code.longValue() == c) {
                return true;
            }
        }
        return false;
    }

    /**
     * The regeneration as a share of the bar's half: nothing unless the flow says regeneration; then the band at {@code regenLen} percent
     * ("Regen length", power-bar D7), or with {@code byBrake} the brake depth over "Full regen at" (which never counts as less than its
     * minimum), scaled to that same most.
     */
    static double regen(String flow, String brake, boolean byBrake, int brakeFull, int regenLen) {
        if (!regenCode(flow)) {
            return 0;
        }
        double most = regenLen / (double) Theme.PERCENT;
        return byBrake ? Math.min(1, depth(brake) / Math.max(brakeFull, Theme.POWER_BRAKE_FULL_MIN)) * most : most;
    }

    /**
     * One step of the smoothing: {@code cur} moves toward {@code target} by the share the elapsed {@code dtMs} gives for the time constant
     * {@code tauMs} (an exponential, so two steps of 100 ms are one of 200 ms). Never past the target; no time constant is no smoothing; within
     * {@link Theme#POWER_SNAP} of the target it lands on it, so a release reaches exactly 0 (power-bar D6).
     */
    static double ease(double cur, double target, long dtMs, long tauMs) {
        if (tauMs <= 0 || Math.abs(target - cur) <= Theme.POWER_SNAP) {
            return target;
        }
        if (dtMs <= 0) {
            return cur;
        }
        double at = cur + (target - cur) * (1 - Math.exp(-(double) dtMs / tauMs));
        if (Math.abs(target - at) <= Theme.POWER_SNAP) {
            return target;
        }
        return Math.max(Math.min(cur, target), Math.min(Math.max(cur, target), at));
    }

    /** The bar on the centre screen is wanted while the screen is on, its switch is on and everything is not hidden (D3 10, 11, D4 sleep). */
    static boolean floatWanted(boolean awake, boolean floatOn, boolean hidden) {
        return awake && floatOn && !hidden;
    }

    /** As above, and not closed from the bar's own Close button for this drive (power-float-controls C1a): a closed bar with the HUD bar off needs no poll. */
    static boolean floatWanted(boolean awake, boolean floatOn, boolean hidden, boolean closed) {
        return floatWanted(awake, floatOn, hidden) && !closed;
    }

    /** The bar on the HUD is wanted while the screen is on, its switch is on and everything is not hidden. */
    static boolean hudWanted(boolean awake, boolean hudOn, boolean hidden) {
        return awake && hudOn && !hidden;
    }

    /** The readings are polled only while a bar that is really up needs them: the centre-screen window is shown, or the HUD window is (D3 10, 11, 12). */
    static boolean pollWanted(boolean floatUp, boolean hudUp) {
        return floatUp || hudUp;
    }

    /* ------------------------------------------------------------------ what is drawn */

    private static double unit(double v) {
        return v > 0 ? Math.min(1, v) : 0;
    }

    /**
     * The two filled bands in a bar {@code w} by {@code h}, each left, top, right, bottom, acceleration first. Horizontal: acceleration to the
     * right of the centre, regeneration to the left; vertical: acceleration up, regeneration down. Never past the bar's ends.
     */
    static float[][] bands(boolean vertical, float w, float h, double accel, double regen) {
        float a = (float) unit(accel);
        float r = (float) unit(regen);
        if (!vertical) {
            float c = w / 2;
            return new float[][] {{c, 0, c + a * c, h}, {c - r * c, 0, c, h}};
        }
        float c = h / 2;
        return new float[][] {{0, c - a * c, w, c}, {0, c, w, c + r * c}};
    }

    /**
     * As {@link #bands(boolean, float, float, double, double)} for a Show (M9a): with one side that side's band is the whole length from the start (left, or the bottom when vertical),
     * in the acceleration's place when it is the acceleration; the other band is empty.
     */
    static float[][] bands(boolean vertical, float w, float h, double accel, double regen, int show) {
        if (show == SHOW_BOTH) {
            return bands(vertical, w, h, accel, regen);
        }
        float share = (float) unit(show == SHOW_ACCEL ? accel : regen);
        float[] band = vertical ? new float[] {0, h - share * h, w, h} : new float[] {0, 0, share * w, h};
        float[] none = {0, 0, 0, 0};
        return show == SHOW_ACCEL ? new float[][] {band, none} : new float[][] {none, band};
    }

    /** The cells a Show lights its share over: {@code segs} per side with both, all {@code 2 * segs} with one side. */
    static int litCells(Look look) {
        return look.show == SHOW_BOTH ? look.segs : 2 * look.segs;
    }

    /** What cell {@code index} of {@code total} shows with one side, counted from the left (the top when vertical): lit from the start, the left or the bottom. */
    static int oneState(boolean vertical, int total, int index, int lit, boolean accelSide) {
        int fromStart = vertical ? total - 1 - index : index;
        return fromStart < lit ? (accelSide ? CELL_ACCEL : CELL_REGEN) : CELL_OFF;
    }

    /** How many cells from the start cell {@code index} of {@code total} is: counted from the left, or from the bottom when vertical. */
    static int fromStart(boolean vertical, int total, int index) {
        return vertical ? total - 1 - index : index;
    }

    /** The part of cell {@code r} that a fill of 0 to 1 covers with one side, growing from the start (the left, or the bottom). */
    static float[] onePart(boolean vertical, float[] r, double fill) {
        float f = (float) fill;
        return vertical ? new float[] {r[0], r[3] - f * (r[3] - r[1]), r[2], r[3]} : new float[] {r[0], r[1], r[0] + f * (r[2] - r[0]), r[3]};
    }

    /** How many of {@code cells} a share lights: the nearest whole number, with no forced first cell (power-bar D6a). */
    static int lit(double share, int cells) {
        return (int) Math.round(unit(share) * cells);
    }

    /**
     * How much of the cell {@code fromCentre} cells out from the centre a share fills, 0 to 1: the cells behind the leading one are full, the
     * leading one holds the rest, the cells ahead are empty (power-bar D10).
     */
    static double cellFill(double share, int cells, int fromCentre) {
        return Math.max(0, Math.min(1, unit(share) * cells - fromCentre));
    }

    /** How many cells out from the centre cell {@code index} of {@code 2 * cells} is, counted from the left (the top when vertical). */
    static int fromCentre(int cells, int index) {
        return index < cells ? cells - 1 - index : index - cells;
    }

    /** Whether cell {@code index} belongs to the acceleration: the right half, or the top half when vertical. */
    static boolean accelCell(boolean vertical, int cells, int index) {
        return (index < cells) == vertical;
    }

    /** The part of cell {@code r} that a fill of 0 to 1 covers, growing from the centre outward (power-bar D10). */
    static float[] cellPart(boolean vertical, int cells, int index, float[] r, double fill) {
        boolean first = index < cells;
        float f = (float) fill;
        if (vertical) {
            // the first half is above the centre and fills upward from its bottom edge
            return first ? new float[] {r[0], r[3] - f * (r[3] - r[1]), r[2], r[3]} : new float[] {r[0], r[1], r[2], r[1] + f * (r[3] - r[1])};
        }
        return first ? new float[] {r[2] - f * (r[2] - r[0]), r[1], r[2], r[3]} : new float[] {r[0], r[1], r[0] + f * (r[2] - r[0]), r[3]};
    }

    /** Whether a power edge look glides between readings: every one but the LED strip in whole cells (D6a: a stepped segmented look has no glide). */
    static boolean edgeGlides(Look look) {
        return look.hudLook != LOOK_EDGE_LED || look.fill == SMOOTH;
    }

    /** Whether a bar of this style, fill and thickness glides between readings: every bar but one drawn in whole cells; a thin bar is solid (power-bar D8a, D10). */
    static boolean glides(int style, int fill, float thick) {
        return !cells(style, thick) || fill == SMOOTH;
    }

    /** Whether a bar drawn with the first two shares looks the same with the second two: a stepped bar of {@code cells} per side when no lit count changes, any other when no share does. */
    static boolean sameShares(boolean segmented, int cells, double accel, double regen, double nextAccel, double nextRegen) {
        if (segmented) {
            return lit(accel, cells) == lit(nextAccel, cells) && lit(regen, cells) == lit(nextRegen, cells);
        }
        return accel == nextAccel && regen == nextRegen;
    }

    /**
     * Whether a stepped bar or LED strip drawn with the first two shares looks the same with the second two: no lit count changes and the colour
     * of a lit side is the one it had, as a level-coloured fill runs on inside a cell (power-bar D31a). {@code edge} is an edge look, which takes
     * its colour from {@link PowerColour#colourAt}, the bar from {@link PowerColour#barAt}.
     */
    static boolean sameDrawn(Look look, boolean edge, int cells, double accel, double regen, double nextAccel, double nextRegen) {
        if (!sameShares(true, cells, accel, regen, nextAccel, nextRegen)) {
            return false;
        }
        return !(lit(nextAccel, cells) > 0 && colour(look, edge, true, accel) != colour(look, edge, true, nextAccel))
                && !(lit(nextRegen, cells) > 0 && colour(look, edge, false, regen) != colour(look, edge, false, nextRegen));
    }

    private static int colour(Look look, boolean edge, boolean accelSide, double share) {
        return edge ? PowerColour.colourAt(look, accelSide, unit(share)) : PowerColour.barAt(look, accelSide, unit(share));
    }

    /**
     * What cell {@code index} of the {@code 2 * cells} shows, counted from the left (the top when vertical): the cells of the first half are
     * regeneration (acceleration when vertical) and light from the centre outward.
     */
    static int cellState(boolean vertical, int cells, int index, int litAccel, int litRegen) {
        boolean first = index < cells;
        int fromCentre = first ? cells - 1 - index : index - cells;
        if (vertical) {
            return first ? (fromCentre < litAccel ? CELL_ACCEL : CELL_OFF) : (fromCentre < litRegen ? CELL_REGEN : CELL_OFF);
        }
        return first ? (fromCentre < litRegen ? CELL_REGEN : CELL_OFF) : (fromCentre < litAccel ? CELL_ACCEL : CELL_OFF);
    }

    /** Cell {@code index} of {@code 2 * cells} in a bar {@code w} by {@code h}: left, top, right, bottom, with {@code gap} between cells. */
    static float[] cell(boolean vertical, float w, float h, int cells, int index, float gap) {
        float span = (vertical ? h : w) / (2 * cells);
        float from = index * span + (index > 0 ? gap / 2 : 0);
        float to = (index + 1) * span - (index < 2 * cells - 1 ? gap / 2 : 0);
        return vertical ? new float[] {0, from, w, to} : new float[] {from, 0, to, h};
    }

    /** The gap between cells and the round corner for a bar of this thickness. */
    static float gap(float thick, float pitch) {
        return Math.min(thick * Theme.POWER_GAP_PCT / Theme.PERCENT, pitch * Theme.POWER_GAP_PITCH_PCT / Theme.PERCENT);
    }

    /** Whether a bar of this style and thickness is drawn in cells: a segmented one thick enough to show them, else it is drawn solid (D8). */
    static boolean cells(int style, float thick) {
        return style == SEGMENTED && thick >= Theme.POWER_CELLS_MIN_PX;
    }

    static float radius(float thick, int corner) {
        return corner == ROUND ? Math.min(thick * Theme.POWER_RADIUS_PCT / Theme.PERCENT, thick / 2) : 0;
    }

    /** The track's colour: the grey with the track opacity as its alpha. */
    static int trackColour(int opacityPct) {
        return (Theme.powerTrack & Theme.POWER_ALPHA_KEEP) | (Math.round(Theme.ALPHA_MAX * clamp(opacityPct, 0, Theme.PERCENT) / (float) Theme.PERCENT) << Theme.POWER_ALPHA_SHIFT);
    }

    /** The track as a place draws it: its opacity, then lifted by that place's Visibility as an empty part (power-bar D14a). */
    static int trackColour(int opacityPct, int visPct) {
        return PowerColour.lift(trackColour(opacityPct), PowerColour.EMPTY, visPct);
    }

    /* ------------------------------------------------------------------ the bar on the centre screen */

    /**
     * The window of the centre-screen bar and the bar in it, in pixels: window width and height, then the bar's. The bar is the look's length
     * and thickness (swapped when vertical), cut to the free area; the window is the bar's box, grown to the touch floor on a side where the
     * bar is thinner, so a finger can hold it. {@code area} is the free area: width, height, left inset, top inset.
     */
    static int[] floatSize(Look look, float density, int[] area) {
        if (look.screenMeter()) {
            // The meter keeps the shape of its drawing: its size is the longer side, cut to the free area by the scale that fits both ways (M9a)
            int[] box = meterBox(look.screenLook, Math.round(look.meterSize * density), area[0], area[1]);
            int w = box[0];
            int h = box[1];
            int floor = Math.round(Theme.TOUCH_MIN_DP * density);
            return new int[] {Math.min(Math.max(w, floor), area[0]), Math.min(Math.max(h, floor), area[1]), w, h};
        }
        int length = Math.min(Math.round(look.len * density), look.vertical() ? area[1] : area[0]);
        int thick = Math.min(Math.round(look.thick * density), look.vertical() ? area[0] : area[1]);
        int barW = look.vertical() ? thick : length;
        int barH = look.vertical() ? length : thick;
        int floor = Math.round(Theme.TOUCH_MIN_DP * density);
        return new int[] {Math.min(Math.max(barW, floor), area[0]), Math.min(Math.max(barH, floor), area[1]), barW, barH};
    }

    /** The meter's height for a width: the board's ten to seven shape. */
    /** The board of a meter Look in width and height: the sweep's own, or the meter's proposal drawing (M9a). */
    static float[] board(int hudLook) {
        return hudLook >= LOOK_DIAL ? Theme.POWER_M_BOARD[hudLook - LOOK_DIAL] : new float[] {Theme.POWER_METER_W, Theme.POWER_METER_H};
    }

    /**
     * The meter's box in pixels, width then height, in the shape of its drawing: {@code want} is its longer side, cut to the width and height the place has by the one scale that
     * fits both, so it is never squashed (M9a). The sweep's board is ten to seven, so its width is {@code want} as it was.
     */
    static int[] meterBox(int hudLook, int want, int maxW, int maxH) {
        float[] b = board(hudLook);
        double longer = Math.max(b[0], b[1]);
        double k = Math.min(1, Math.min(maxW / (want * b[0] / longer), maxH / (want * b[1] / longer)));
        int w = (int) Math.floor(want * b[0] / longer * k);
        return new int[] {Math.max(0, w), Math.max(0, hudLook >= LOOK_DIAL ? (int) Math.floor(want * b[1] / longer * k) : meterHeight(w))};
    }

    static int meterHeight(int w) {
        return Math.round(w * Theme.POWER_METER_ASPECT_PCT / (float) Theme.PERCENT);
    }

    /** The widest meter width not past {@code want} that fits a box {@code maxW} wide and {@code maxH} high at the board's shape. */
    static int meterWidth(int want, int maxW, int maxH) {
        int byHeight = (int) Math.floor(maxH * (double) Theme.PERCENT / Theme.POWER_METER_ASPECT_PCT);
        return Math.max(0, Math.min(want, Math.min(maxW, byHeight)));
    }

    /** Whether a view that is up glides: a meter always does whatever the stored Style (M8c); a bar as {@link #glides(int, int, float)} says. */
    static boolean glides(boolean meter, int style, int fill, float thick) {
        return meter || glides(style, fill, thick);
    }

    /** A left and top pulled inside the free area so the whole window stays on it: the one clamp of a drop, a size change and an area change. */
    static int[] clampTo(int left, int top, int w, int h, int[] area) {
        return new int[] {RailDrag.clamp(left, area[0], w), RailDrag.clamp(top, area[1], h)};
    }

    /** The window's left and top for a stored place (hundredths of a percent of the room), inside the free area. */
    static int[] floatBox(int fineX, int fineY, int w, int h, int[] area) {
        return clampTo(RailDrag.finePx(fineX, area[0], w), RailDrag.finePx(fineY, area[1], h), w, h, area);
    }

    /** The stored place for a left and top inside the free area. */
    static int[] floatFine(int left, int top, int w, int h, int[] area) {
        return new int[] {RailDrag.fine(left, area[0], w), RailDrag.fine(top, area[1], h)};
    }

    /** The thin bar's stored left (power-float-controls C4); an older build's docked edge reads as that edge (left 0, right all the room) until the bar is first moved. */
    static int miniX(Map<String, ?> m) {
        if (m.containsKey(SettingsCodec.POWER_MINI_X)) {
            return clamp(SettingsCodec.integer(m, SettingsCodec.POWER_MINI_X, Theme.POWER_FLOAT_X_DEFAULT), 0, Options.FINE_MAX);
        }
        if (m.containsKey(SettingsCodec.POWER_MINI_EDGE)) {
            return clamp(SettingsCodec.integer(m, SettingsCodec.POWER_MINI_EDGE, 0), 0, 1) == 0 ? 0 : Options.FINE_MAX;
        }
        return clamp(Theme.POWER_FLOAT_X_DEFAULT, 0, Options.FINE_MAX);
    }

    /** The thin bar's stored top, as the full bar's own place has it. */
    static int miniY(Map<String, ?> m) {
        return clamp(SettingsCodec.integer(m, SettingsCodec.POWER_MINI_Y, Theme.POWER_FLOAT_Y_DEFAULT), 0, Options.FINE_MAX);
    }

    /** The three kinds a look's place belongs to (D29, D31): the horizontal bar, the vertical bars and tapes, the round and arc meters. */
    static final int GROUP_BAR = 0;
    static final int GROUP_VERTICAL = 1;
    static final int GROUP_METER = 2;

    /** Whether a Look id is one of the vertical looks: the vertical bar gauge and the tapes. */
    private static boolean verticalId(int id) {
        for (int v : Theme.POWER_LOOK_VERTICAL_IDS) {
            if (v == id) {
                return true;
            }
        }
        return false;
    }

    /** The kind of a look's place, on the HUD or on the centre screen (D31). */
    static int group(Look l, boolean screen) {
        boolean meter = screen ? l.screenMeter() : l.hudMeter();
        if (meter) {
            return verticalId(screen ? l.screenLook : l.hudLook) ? GROUP_VERTICAL : GROUP_METER;
        }
        return (screen ? l.vertical() : l.hudVertical()) ? GROUP_VERTICAL : GROUP_BAR;
    }

    /** The slot of a look's own place: its Look id, or one of its own for the bar drawn vertical (D31). */
    static int slot(Look l, boolean screen) {
        // L11b: the centre screen is keyed by the screen's own Look, the HUD by the HUD's, so a change of one never moves the other
        int id = screen ? l.screenLook : l.hudLook;
        boolean meter = screen ? l.screenMeter() : l.hudMeter();
        if (meter) {
            return id;
        }
        return (screen ? l.vertical() : l.hudVertical()) ? Theme.POWER_SLOT_VERTICAL_BAR : id;
    }

    /** The stored keys of a kind's last-set centre-screen place, left then top. */
    static String[] groupFloatKeys(int group) {
        return group == GROUP_METER ? new String[] {SettingsCodec.POWER_METER_X, SettingsCodec.POWER_METER_Y}
                : group == GROUP_VERTICAL ? new String[] {SettingsCodec.POWER_VERT_X, SettingsCodec.POWER_VERT_Y} : new String[] {SettingsCodec.POWER_X, SettingsCodec.POWER_Y};
    }

    /** The default centre-screen place of a kind, left then top, in hundredths of a percent of the room. */
    static int[] groupFloatDefault(int group) {
        return group == GROUP_METER ? new int[] {Theme.POWER_FLOAT_METER_X_DEFAULT, Theme.POWER_FLOAT_METER_Y_DEFAULT}
                : group == GROUP_VERTICAL ? new int[] {Theme.POWER_FLOAT_VERT_X_DEFAULT, Theme.POWER_FLOAT_VERT_Y_DEFAULT} : new int[] {Theme.POWER_FLOAT_X_DEFAULT, Theme.POWER_FLOAT_Y_DEFAULT};
    }

    /**
     * The keys the centre-screen window's drag writes for a look (D31): the thin bar's own two; else the kind's last-set place and the look's own place, four keys (left and top of each).
     */
    static String[] floatKeys(Look look) {
        if (look.mini) {
            return new String[] {SettingsCodec.POWER_MINI_X, SettingsCodec.POWER_MINI_Y};
        }
        String[] kind = groupFloatKeys(group(look, true));
        String[] own = SettingsCodec.powerScreenLookKeys(slot(look, true));
        return new String[] {kind[0], kind[1], own[0], own[1]};
    }

    /** The writes of a drop of the window at the stored place {@code x}, {@code y} (D31): every key {@link #floatKeys} names. */
    static Map<String, Object> floatWrites(Look look, int x, int y) {
        Map<String, Object> w = new java.util.HashMap<>();
        String[] k = floatKeys(look);
        for (int i = 0; i < k.length; i += 2) {
            w.put(k[i], x);
            w.put(k[i + 1], y);
        }
        return w;
    }

    /** The full window's stored place for a look: its own, else its kind's last-set one, else the kind's default (D31). */
    static int[] floatPlace(Map<String, ?> m, Look look) {
        String[] own = SettingsCodec.powerScreenLookKeys(slot(look, true));
        int g = group(look, true);
        String[] kind = groupFloatKeys(g);
        int[] def = groupFloatDefault(g);
        boolean has = m.containsKey(own[0]) && m.containsKey(own[1]);
        String[] use = has ? own : kind;
        return new int[] {clamp(SettingsCodec.integer(m, use[0], def[0]), 0, Options.FINE_MAX), clamp(SettingsCodec.integer(m, use[1], def[1]), 0, Options.FINE_MAX)};
    }

    static int floatX(Map<String, ?> m) {
        return floatPlace(m, look(m))[0];
    }

    static int floatY(Map<String, ?> m) {
        return floatPlace(m, look(m))[1];
    }
}
