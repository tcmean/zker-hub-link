package com.zkerhub.link.app;

/**
 * Where the parts of the map page sit (map redesign B2, Option A of map-proposal-11): the map fills the page under a 48 dp top row;
 * over it the zoom pill at the top right, the legend card at the bottom left and, when a stretch is picked, the 420 dp editor
 * sheet docked right, left of the pill. The page builds its margins from these numbers, and the tests put the same numbers
 * through the four measured windows, so what is tested is what is drawn. Everything is dp; pure Java.
 */
final class MapLayout {
    /** Whether the editor may open a pack: one that is listed. A map that is switched off is not. */
    static boolean opens(java.util.List<PackMeta> maps, String id) {
        for (PackMeta p : maps) {
            if (p.id.equals(id)) {
                return true;
            }
        }
        return false;
    }

    /** The loading text of Map and corrections: with the map's name where the list has it (R62). */
    static String loading(java.util.List<PackMeta> maps, String id) {
        for (PackMeta p : maps) {
            if (p.id.equals(id)) {
                return "Loading… " + p.name;
            }
        }
        return "Loading…";
    }

    private MapLayout() {
    }

    /** A box in dp from the map's top left: left, top, right, bottom. */
    static final class Box {
        final float left;
        final float top;
        final float right;
        final float bottom;

        Box(float left, float top, float right, float bottom) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        boolean overlaps(Box o) {
            return left < o.right && o.left < right && top < o.bottom && o.top < bottom;
        }

        float width() {
            return right - left;
        }

        float height() {
            return bottom - top;
        }
    }

    /** The invisible pad on each side of a control: the target is {@link Theme#MAP_TARGET_DP}, the control {@link Theme#MAP_VISUAL_DP}. */
    static float pad() {
        return pad(Theme.MAP_VISUAL_DP);
    }

    /** The pad round a control {@code visualDp} high (the quick chips are {@link Theme#MAP_CHIP_DP}). */
    static float pad(int visualDp) {
        return (Theme.MAP_TARGET_DP - visualDp) / 2f;
    }

    /** The zoom pill's touch box, with {@code cells} cells (zoom in, zoom out, all, me when there is a fix, coverage) on a map of {@code w} dp. */
    static Box pill(float w, int cells) {
        float right = w - (Theme.MAP_OVERLAY_GAP_DP - pad());
        float top = Theme.MAP_OVERLAY_GAP_DP - pad();
        return new Box(right - Theme.MAP_TARGET_DP, top, right, top + cells * Theme.MAP_TARGET_DP);
    }

    /** How far the sheet's right edge is from the map's right edge: the pill, the pad and a gap on each side of it. */
    static float sheetRightMargin() {
        return Theme.MAP_OVERLAY_GAP_DP + Theme.MAP_VISUAL_DP + Theme.MAP_OVERLAY_GAP_DP;
    }

    /** The editor sheet on a map of {@code w} by {@code h} dp, {@code contentH} dp tall when whole; it never passes the map less a gap above and below. */
    static Box sheet(float w, float h, float contentH) {
        float right = w - sheetRightMargin();
        float top = Theme.MAP_OVERLAY_GAP_DP;
        float height = Math.min(contentH, h - 2 * Theme.MAP_OVERLAY_GAP_DP);
        return new Box(right - Theme.MAP_SHEET_W_DP, top, right, top + Math.max(0, height));
    }

    /** The most height the sheet may take on a map {@code h} dp tall. */
    static float sheetRoom(float h) {
        return Math.max(0, h - 2 * Theme.MAP_OVERLAY_GAP_DP);
    }

    /**
     * How far the legend card's right limit is from the map's right edge: past the sheet and a gap when a sheet is shown, else past
     * the pill and a gap. The card is as wide as it needs within what is left of the map from its own left gap.
     */
    static float legendRightMargin(boolean sheetOpen) {
        return (sheetOpen ? sheetRightMargin() + Theme.MAP_SHEET_W_DP : Theme.MAP_OVERLAY_GAP_DP + Theme.MAP_TARGET_DP - pad()) + Theme.MAP_OVERLAY_GAP_DP;
    }

    /** The widest the legend card may be on a map {@code w} dp wide. */
    static float legendMaxWidth(float w, boolean sheetOpen) {
        return Math.max(0, w - Theme.MAP_OVERLAY_GAP_DP - legendRightMargin(sheetOpen));
    }

    /** The legend card anchored at the bottom left, {@code cardW} by {@code cardH} dp. */
    static Box legend(float h, float cardW, float cardH) {
        float left = Theme.MAP_OVERLAY_GAP_DP;
        float bottom = h - Theme.MAP_OVERLAY_GAP_DP;
        return new Box(left, bottom - cardH, left + cardW, bottom);
    }

    /** The part of the map (in px, from its top left) a picked road is kept in: clear of the sheet column, the pill and the edges. */
    static Box free(float wPx, float hPx, boolean sheetOpen, float density) {
        float margin = Theme.MAP_PAN_MARGIN_DP * density;
        float right = sheetOpen ? wPx - (sheetRightMargin() + Theme.MAP_SHEET_W_DP) * density : wPx - (Theme.MAP_OVERLAY_GAP_DP + Theme.MAP_TARGET_DP) * density;
        return new Box(margin, margin, right - margin, hPx - margin);
    }

    /**
     * How far a view must move (px; x then y) to bring a road's box inside {@code free}: nothing when it is already inside, the least
     * move that does it, or centring on an axis where the road is wider than the room.
     */
    static float[] panFor(Box road, Box free) {
        return new float[] {shift(road.left, road.right, free.left, free.right), shift(road.top, road.bottom, free.top, free.bottom)};
    }

    private static float shift(float lo, float hi, float freeLo, float freeHi) {
        if (hi - lo > freeHi - freeLo) {
            return (freeLo + freeHi) / 2 - (lo + hi) / 2;
        }
        if (lo < freeLo) {
            return freeLo - lo;
        }
        if (hi > freeHi) {
            return freeHi - hi;
        }
        return 0;
    }

    /** True when the untagged lines are drawn at this zoom: from the threshold in, and at every zoom in the Coverage view. */
    static boolean greyShown(double metresPerPx, boolean coverage) {
        return coverage || metresPerPx <= Theme.MAP_GREY_BELOW_M_PER_PX;
    }

    /** True when a stretch may be picked by a tap: it is drawn. A tagged one always; an untagged one (no map limit) while the grey lines are drawn, or when an edit draws it (M13, M14). */
    static boolean tappable(int mapLimit, boolean greyShown, boolean edited) {
        return mapLimit != 0 || greyShown || edited;
    }

    /** True when the fine tier of the background is drawn at this zoom. */
    static boolean fineShown(double metresPerPx) {
        return metresPerPx <= Theme.MAP_FINE_BELOW_M_PER_PX;
    }
}
