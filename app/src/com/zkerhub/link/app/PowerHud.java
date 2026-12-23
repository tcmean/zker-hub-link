package com.zkerhub.link.app;

import java.util.HashMap;
import java.util.Map;

/**
 * Where the power bar goes on the HUD (power-bar D3, D4, D29, D31). Pure Java over the stored settings, like {@link HudArrows}. Each HUD mode has its own
 * place for each kind, a left and a top in HUD pixels: the Bar kind (the solid and segmented bars) and the Meter kind (every analog meter) keep a place
 * each, and a look switches to its kind's place (D29). No key means the kind's default: the bar 380 px across and 310 px down from the visible area's left and
 * top (L9); the meter centred in the area. A place that is read or written is cut to the visible area and nothing else (L11): the bar and the meter rest
 * wherever they are put, over the car's boxes too. The bar's size is the look's HUD length and thickness (swapped when the HUD bar is vertical), cut to
 * the area's sides.
 */
final class PowerHud {
    private PowerHud() {
    }

    /** The bar's width and height in the area: the look's HUD length and thickness, cut to the area. */
    static int[] size(PowerBar.Look look, int[] area) {
        if (look.hudMeter()) {
            return PowerBar.meterBox(look.hudLook, look.meterHud, area[2], area[3]);
        }
        int length = Math.min(look.hudLen, look.hudVertical() ? area[3] : area[2]);
        int thick = Math.min(look.hudThick, look.hudVertical() ? area[2] : area[3]);
        return look.hudVertical() ? new int[] {thick, length} : new int[] {length, thick};
    }

    /** The nearest {left, top} for a box of w by h that lies inside {@code area}: the place cut to the area and nothing else (L11). */
    static int[] clampPlace(int left, int top, int w, int h, int[] area) {
        return new int[] {PowerBar.clamp(left, area[0], Math.max(area[0], area[0] + area[2] - w)), PowerBar.clamp(top, area[1], Math.max(area[1], area[1] + area[3] - h))};
    }

    private static boolean whole(Object v) {
        return v instanceof Integer || v instanceof Long;
    }

    /** The kind of the HUD look's place: Bar, Vertical or Meter (D29, D31). The edge looks keep the Bar kind. */
    static int group(Map<String, ?> m) {
        return PowerBar.group(PowerBar.look(m), false);
    }

    /** Whether the HUD look keeps its place under the Meter kind: the round and arc meters. */
    static boolean meterKind(Map<String, ?> m) {
        return group(m) == PowerBar.GROUP_METER;
    }

    /** The two keys of a mode's last-set place of a kind. */
    static String[] keys(int group, HudMode mode) {
        return (group == PowerBar.GROUP_METER ? SettingsCodec.POWER_HUD_METER_KEYS : group == PowerBar.GROUP_VERTICAL ? SettingsCodec.POWER_HUD_VERT_KEYS
                : SettingsCodec.POWER_HUD_KEYS)[mode.ordinal()].clone();
    }

    /** The keys of one mode's bar (Bar kind) place. */
    static String[] keys(HudMode mode) {
        return keys(PowerBar.GROUP_BAR, mode);
    }

    /**
     * The keys of one mode's place for the look the HUD has now (D31): the kind's last-set place, then the look's own place; a drag writes all four, and Undo and Align
     * name them.
     */
    static String[] keys(Map<String, ?> m, HudMode mode) {
        PowerBar.Look look = PowerBar.look(m);
        String[] kind = keys(PowerBar.group(look, false), mode);
        String[] own = SettingsCodec.powerHudLookKeys(PowerBar.slot(look, false), mode);
        return new String[] {kind[0], kind[1], own[0], own[1]};
    }

    private static int[] pair(Map<String, ?> m, String[] k) {
        if (!whole(m.get(k[0])) || !whole(m.get(k[1]))) {
            return null;
        }
        return new int[] {SettingsCodec.integer(m, k[0], 0), SettingsCodec.integer(m, k[1], 0)};
    }

    /** The stored left and top of a mode for a look: its own place, else its kind's last-set place, else null (D31). */
    static int[] stored(Map<String, ?> m, HudMode mode, PowerBar.Look look) {
        int[] own = pair(m, SettingsCodec.powerHudLookKeys(PowerBar.slot(look, false), mode));
        return own != null ? own : pair(m, keys(PowerBar.group(look, false), mode));
    }

    /** The stored left and top of a mode for the look the HUD has now, or null when it has none. */
    static int[] stored(Map<String, ?> m, HudMode mode) {
        return stored(m, mode, PowerBar.look(m));
    }

    /**
     * The default place of a kind in {@code area} for a box of w by h (L9, D29, D31): the bar at {@link Theme#POWER_HUD_DEFAULT_ACROSS} and
     * {@link Theme#POWER_HUD_DEFAULT_DOWN} from the area's left and top; the vertical kind at its own two numbers; the meter centred in the area. Cut to the area.
     */
    static int[] defaultPlace(HudMode mode, int group, int w, int h, int[] area) {
        if (group == PowerBar.GROUP_METER) {
            return clampPlace(area[0] + (area[2] - w) / 2, area[1] + (area[3] - h) / 2, w, h, area);
        }
        if (group == PowerBar.GROUP_VERTICAL) {
            int across = mode == HudMode.NAVIGATION ? Theme.POWER_HUD_VERT_DEFAULT_ACROSS_NAV : Theme.POWER_HUD_VERT_DEFAULT_ACROSS;
            int down = Math.max(0, area[3] - h - Theme.POWER_HUD_VERT_DEFAULT_DOWN);
            return clampPlace(area[0] + across, area[1] + down, w, h, area);
        }
        return clampPlace(area[0] + (mode == HudMode.DYNAMIC ? Theme.POWER_HUD_DEFAULT_ACROSS_DYNAMIC : Theme.POWER_HUD_DEFAULT_ACROSS), area[1] + Theme.POWER_HUD_DEFAULT_DOWN, w, h, area);
    }

    /**
     * A mode's bar box now: left, top, width and height in HUD pixels, inside the area and wherever the look's place puts it (L11, D31). With no room at all (an area
     * too small for any meter) it is a box of width and height 0, which is not drawn and cannot be touched; see {@link #room}.
     */
    static int[] box(Map<String, ?> m, HudMode mode) {
        return box(m, mode, HudPlaces.area(m));
    }

    /** {@link #box(Map, HudMode)} in a given visible area: the one place the no-room box of width and height 0 is made (a test gives it an area too small for any meter). */
    static int[] box(Map<String, ?> m, HudMode mode, int[] area) {
        PowerBar.Look look = PowerBar.look(m, mode);
        if (look.hudEdge()) {
            // An edge look does not depend on the bar's room (D4a E8a): it is the band along its edge, cut by nothing
            return edgeBox(look, area, mode);
        }
        int[] wh = size(look, area);
        if (wh[0] <= 0 || wh[1] <= 0) {
            return new int[] {area[0], area[1], 0, 0};
        }
        int[] at = stored(m, mode, look);
        int[] p = at == null ? defaultPlace(mode, PowerBar.group(look, false), wh[0], wh[1], area) : clampPlace(at[0], at[1], wh[0], wh[1], area);
        return new int[] {p[0], p[1], wh[0], wh[1]};
    }

    /** The edge look's box in a mode: the area's band (hud-edge-glow B2); nothing else is stored for it, and the car's boxes cut nothing (L11a). */
    static int[] edgeBox(PowerBar.Look look, int[] area, HudMode mode) {
        return PowerEdge.box(look, area, look.edgeIn, PowerEdge.obstacles(HudCar.state(mode, HudCar.navigating())));
    }

    /** Whether the box is one that is drawn: the bar has room in this mode. */
    static boolean room(int[] box) {
        return box[2] > 0 && box[3] > 0;
    }

    /**
     * What a drag to {@code left}, {@code top} writes: the place cut to the area, to the look's own keys and to its kind's last-set keys (D31). The length is never stored.
     */
    static Map<String, Object> drag(Map<String, ?> m, HudMode mode, int left, int top) {
        int[] area = HudPlaces.area(m);
        PowerBar.Look look = PowerBar.look(m);
        if (look.hudEdge()) {
            // An edge band is dragged along its edge only: the stored position is the band's centre off the edge's centre, in percent (D7, D11)
            float length = PowerEdge.span(area, look.edgeLen, 0)[1] - PowerEdge.span(area, look.edgeLen, 0)[0];
            float centre = left + length / 2 - (area[0] + area[2] / 2f);
            Map<String, Object> at = new HashMap<>();
            at.put(SettingsCodec.POWER_EDGE_POS, PowerBar.clamp(Math.round(centre * Theme.PERCENT / area[2]), Theme.POWER_EDGE_POS_MIN, Theme.POWER_EDGE_POS_MAX));
            return at;
        }
        int[] wh = size(look, area);
        int[] p = clampPlace(left, top, wh[0], wh[1], area);
        Map<String, Object> out = new HashMap<>();
        String[] k = keys(m, mode);
        for (int i = 0; i < k.length; i += 2) {
            out.put(k[i], p[0]);
            out.put(k[i + 1], p[1]);
        }
        return out;
    }

    /** The keys a drag of the bar may change: the look's four place keys, or for an edge look the one position along the edge. */
    static String[] dragKeys(Map<String, ?> m, HudMode mode) {
        return PowerBar.look(m).hudEdge() ? new String[] {SettingsCodec.POWER_EDGE_POS} : keys(m, mode);
    }

    /** Every place key of every mode, for an Undo snapshot: the three kinds and every look slot. */
    static String[] allKeys() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (HudMode mode : HudMode.values()) {
            for (int g = PowerBar.GROUP_BAR; g <= PowerBar.GROUP_METER; g++) {
                out.addAll(java.util.Arrays.asList(keys(g, mode)));
            }
            for (int slot = 0; slot <= Theme.POWER_SLOT_VERTICAL_BAR; slot++) {
                out.addAll(java.util.Arrays.asList(SettingsCodec.powerHudLookKeys(slot, mode)));
            }
        }
        return out.toArray(new String[0]);
    }

    /** What Reset writes for one mode and look: its own place and its kind's last-set place removed, so the look is at its kind's default. Another mode and another kind stay. */
    static Map<String, Object> reset(Map<String, ?> m, HudMode mode) {
        Map<String, Object> out = new HashMap<>();
        for (String key : keys(m, mode)) {
            out.put(key, null);
        }
        // The edge band's position is global, and the Layout page's Reset place takes it back to the centre too (D11)
        out.put(SettingsCodec.POWER_EDGE_POS, null);
        return out;
    }

    /** What Reset writes for one mode's horizontal bar: the Bar kind's place and the bar look's own. */
    static Map<String, Object> reset(HudMode mode) {
        Map<String, Object> out = new HashMap<>();
        for (String key : keys(PowerBar.GROUP_BAR, mode)) {
            out.put(key, null);
        }
        for (String key : SettingsCodec.powerHudLookKeys(PowerBar.LOOK_BAR, mode)) {
            out.put(key, null);
        }
        out.put(SettingsCodec.POWER_EDGE_POS, null);
        return out;
    }

    /**
     * The one migration of D29, D31: a place an older build stored for the bar and the meter together (the old HUD keys, the old centre-screen keys) is copied to the kind
     * the look has now and removed; every other kind starts at its default with nothing written. A key the kind already has is never overwritten. Empty once nothing
     * old is left, so it runs once.
     */
    static Map<String, Object> migration(Map<String, ?> m) {
        Map<String, Object> out = new HashMap<>();
        PowerBar.Look look = PowerBar.look(m);
        for (HudMode mode : HudMode.values()) {
            move(m, SettingsCodec.POWER_HUD_OLD_KEYS[mode.ordinal()], keys(PowerBar.group(look, false), mode), out);
        }
        move(m, new String[] {SettingsCodec.POWER_OLD_X, SettingsCodec.POWER_OLD_Y}, PowerBar.groupFloatKeys(PowerBar.group(look, true)), out);
        return out;
    }

    /** Copies the two old keys to the two new ones that have no value yet, and removes the old ones. */
    private static void move(Map<String, ?> m, String[] old, String[] to, Map<String, Object> out) {
        if (!m.containsKey(old[0]) && !m.containsKey(old[1])) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            if (!m.containsKey(to[i]) && whole(m.get(old[i]))) {
                out.put(to[i], SettingsCodec.integer(m, old[i], 0));
            }
            out.put(old[i], null);
        }
    }
}
