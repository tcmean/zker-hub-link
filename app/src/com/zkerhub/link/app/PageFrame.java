package com.zkerhub.link.app;

/**
 * The shape of a Settings page (DECISIONS S122, S122b, S124b, S146 point 18): how wide the side menu and the preview are, how wide
 * the rows may be, and whether the rows need a second column. Every number is in the unit the caller passes (dp for widths, pixels
 * for heights) and holds no view, so the rules are tested without a screen. The split is a pure function of the measured heights, so
 * the same page at the same size always splits the same way.
 */
final class PageFrame {
    /** What a page shows beside its rows: nothing, the live preview, or the HUD pages' wider rows. */
    static final int PLAIN = 0;
    static final int PREVIEW = 1;
    static final int HUD = 2;
    /** The Layout page: its canvas takes the whole room, as in the mockup. */
    static final int FULL = 3;

    private PageFrame() {
    }

    private static int clamp(int least, int v, int most) {
        return Math.max(least, Math.min(most, v));
    }

    /** The side menu: a share of the window between the least and the most, and the most above the wide text size. */
    static int navWidthDp(int windowDp, int fontPct) {
        return navWidthDp(windowDp, fontPct, Theme.UI_SIZE_FRAME);
    }

    /** {@link #navWidthDp} at the UI size {@code size} (an index into {@link Theme#UI_SIZE_NAMES}): the least and the most are that size's. */
    static int navWidthDp(int windowDp, int fontPct, int size) {
        return UiSize.navWidthDp(windowDp, fontPct, size);
    }

    /** The preview column, on the pages that have one. */
    static int previewWidthDp(int windowDp) {
        return clamp(Theme.PREVIEW_MIN_DP, windowDp * Theme.PREVIEW_SHARE_PCT / Theme.PERCENT, Theme.PREVIEW_MAX_DP);
    }

    /** The widest a one-column page lets its rows be; the wide and preview widths grow with the text size, the HUD page's does not. */
    static int rowMaxDp(int kind, int fontPct) {
        return rowMaxDp(kind, fontPct, Theme.UI_SIZE_FRAME);
    }

    /** {@link #rowMaxDp} at the UI size {@code size}: the rows' cap grows with it, the HUD page's (beside a true-size preview) does not. */
    static int rowMaxDp(int kind, int fontPct, int size) {
        if (kind == HUD) {
            return Theme.ROW_MAX_HUD_PAGE_DP;
        }
        return Theme.sz(kind == PREVIEW ? Theme.ROW_MAX_PREVIEW_DP : Theme.ROW_MAX_WIDE_DP, UiSize.pct(size)) * fontPct / Theme.PERCENT;
    }

    /** The room right of the side menu: the window less the page padding, the menu and the gutter after it. */
    static int regionDp(int windowDp, int fontPct) {
        return regionDp(windowDp, fontPct, true);
    }

    /** The same for a feature with one page, which has no side menu (A3): the window less the page padding. */
    static int regionDp(int windowDp, int fontPct, boolean menu) {
        return regionDp(windowDp, fontPct, menu, Theme.UI_SIZE_FRAME);
    }

    /** {@link #regionDp} at the UI size {@code size}: the page padding and the gutter after the menu (NAV_GUTTER_DP) are that size's. */
    static int regionDp(int windowDp, int fontPct, boolean menu, int size) {
        return windowDp - 2 * UiSize.padDp(size) - (menu ? navWidthDp(windowDp, fontPct, size) + UiSize.navGutterDp(size) : 0);
    }

    /**
     * The width the settings take. Without a preview, all the room in two columns and up to the row cap in one. With a preview, the
     * preview keeps at least its least width; one column takes the wider of its cap and half the room, two take all that is left.
     */
    static int settingsWidthDp(int windowDp, int fontPct, int kind, boolean two) {
        return settingsWidthDp(windowDp, fontPct, kind, two, true);
    }

    /** {@link #settingsWidthDp} with or without the side menu. */
    static int settingsWidthDp(int windowDp, int fontPct, int kind, boolean two, boolean menu) {
        return settingsWidthDp(windowDp, fontPct, kind, two, menu, Theme.UI_SIZE_FRAME);
    }

    /** {@link #settingsWidthDp} at the UI size {@code size}. */
    static int settingsWidthDp(int windowDp, int fontPct, int kind, boolean two, boolean menu, int size) {
        int region = regionDp(windowDp, fontPct, menu, size);
        if (kind == PLAIN || kind == FULL) {
            return two || kind == FULL ? region : Math.min(region, rowMaxDp(kind, fontPct, size));
        }
        int room = region - Theme.COLUMN_GUTTER_DP;
        int cap = room - previewWidthDp(windowDp);
        return two ? cap : Math.min(Math.max(rowMaxDp(kind, fontPct, size), (room + 1) / 2), cap);
    }

    /** The preview column's width: what the settings leave of the room. */
    static int previewColumnDp(int windowDp, int fontPct, int kind, boolean two) {
        return previewColumnDp(windowDp, fontPct, kind, two, true);
    }

    /** {@link #previewColumnDp} with or without the side menu. */
    static int previewColumnDp(int windowDp, int fontPct, int kind, boolean two, boolean menu) {
        return previewColumnDp(windowDp, fontPct, kind, two, menu, Theme.UI_SIZE_FRAME);
    }

    /** {@link #previewColumnDp} at the UI size {@code size}. */
    static int previewColumnDp(int windowDp, int fontPct, int kind, boolean two, boolean menu, int size) {
        return regionDp(windowDp, fontPct, menu, size) - Theme.COLUMN_GUTTER_DP - settingsWidthDp(windowDp, fontPct, kind, two, menu, size);
    }

    /** One column of the settings, given the width they take. */
    static int columnWidthDp(int settingsDp, boolean two) {
        return two ? (settingsDp - Theme.COLUMN_GUTTER_DP) / 2 : settingsDp;
    }

    /**
     * Which column each block goes in, from the heights measured in one column. One column (all 0) when the blocks fit in
     * {@code body}; otherwise the blocks are cut once, between two groups (a block with {@code joins} true stays with the one before
     * it, so a switch and the rows that depend on it are never apart), where the taller column is the shortest, the earliest cut on a
     * tie. A single group cannot be cut and stays in one column, which then scrolls.
     */
    static int[] columns(int[] heights, boolean[] joins, int gap, int body) {
        return columns(heights, joins, gap, body, false);
    }

    /**
     * {@link #columns} that, with {@code firstFull}, also never cuts where the second column would be taller than the first: the first column
     * is filled first, so no page has a short column beside a full one (F4b). A page with no such cut stays in one column.
     */
    static int[] columns(int[] heights, boolean[] joins, int gap, int body, boolean firstFull) {
        int n = heights.length;
        int[] out = new int[n];
        int total = 0;
        for (int i = 0; i < n; i++) {
            total += heights[i] + (i > 0 ? gap : 0);
        }
        if (total <= body) {
            return out;
        }
        int best = -1;
        int bestTall = total;
        for (int cut = 1; cut < n; cut++) {
            if (joins[cut]) {
                continue;
            }
            int a = 0;
            for (int i = 0; i < cut; i++) {
                a += heights[i] + (i > 0 ? gap : 0);
            }
            int b = 0;
            for (int i = cut; i < n; i++) {
                b += heights[i] + (i > cut ? gap : 0);
            }
            if (firstFull && a < b) {
                continue;
            }
            int tall = Math.max(a, b);
            if (tall < bestTall) {
                bestTall = tall;
                best = cut;
            }
        }
        if (best < 0) {
            return out;
        }
        for (int i = best; i < n; i++) {
            out[i] = 1;
        }
        return out;
    }

    /** Whether the taller of the columns is higher than the body, so the pane scrolls with its fade. */
    static boolean scrolls(int[] heights, int[] column, int gap, int body) {
        int[] sum = new int[2];
        int[] count = new int[2];
        for (int i = 0; i < heights.length; i++) {
            int c = column[i];
            sum[c] += heights[i] + (count[c] > 0 ? gap : 0);
            count[c]++;
        }
        return Math.max(sum[0], sum[1]) > body;
    }

    /** The page a stored name opens: a key of the pages, an older name (Sign for the old look page's, S124c), the first page for any unknown name. */
    static int pageNamed(String name) {
        return SettingsPages.pageOf(name);
    }

    /** How many cards the hub has across a window {@code windowDp} wide (B3): as many columns of HUB_CARD_MIN_DP as fit, at most HUB_COLUMNS_MAX; the text size changes none of it. */
    static int hubColumns(int windowDp) {
        int room = windowDp - 2 * Theme.PAGE_PAD_DP + Theme.SPACE_L_DP;
        return clamp(1, room / (Theme.HUB_CARD_MIN_DP + Theme.SPACE_L_DP), Theme.HUB_COLUMNS_MAX);
    }

    /** One column's width: the window less the page padding and the gaps, shared by the columns (376 dp at 1600 dp across four). */
    static int hubCardWidthDp(int windowDp, int columns) {
        return (windowDp - 2 * Theme.PAGE_PAD_DP - (columns - 1) * Theme.SPACE_L_DP) / columns;
    }

    /**
     * Where each card goes on the grid, as column, columns, row and rows (all counted from 0). With every column across the tall card keeps
     * the first column over HUB_TALL_ROWS rows, the plain cards fill the first row beside it, the pair cards take one column each of the second
     * row beside it (Blind spot, Gear tones and Sprint fill its three, home-cards HC7), and the first wide card takes what is left of that row, or a row of its own
     * across the page when none is; with fewer columns the tall card comes first across the page, the plain cards one column each, in rows, and a
     * wide or pair card a row of its own. The Charging card takes the next row from its first column, two columns when {@code chargeBig} (as many as there
     * are, up to two), else one, and the plain card after it follows in the same row while a column is free.
     */
    static int[][] hubPlaces(java.util.List<SettingsPages.Card> cards, int columns, boolean chargeBig) {
        int[][] out = new int[cards.size()][];
        boolean beside = columns == Theme.HUB_COLUMNS_MAX;
        // The first row with nothing in it, the open row of plain cards and the next free column in it (columns: no open row), and the next free column of the row beside the tall card (columns: none)
        int free = 0;
        int row = 0;
        int col = columns;
        int side = columns;
        for (int i = 0; i < out.length; i++) {
            SettingsPages.Card c = cards.get(i);
            if (c.tall && beside) {
                out[i] = new int[] {0, 1, 0, Theme.HUB_TALL_ROWS};
                free = Theme.HUB_TALL_ROWS;
                row = 0;
                col = 1;
                side = 1;
            } else if (c.pair && side < columns) {
                out[i] = new int[] {side, 1, 1, 1};
                side++;
                col = columns;
            } else if (c.id == SettingsPages.CARD_CHARGE) {
                int span = chargeBig ? Math.min(2, columns) : 1;
                if (col + span > columns) {
                    row = free;
                    col = 0;
                    free++;
                }
                out[i] = new int[] {col, span, row, 1};
                col += span;
            } else if (c.wide && side < columns) {
                out[i] = new int[] {side, columns - side, 1, 1};
                side = columns;
                col = columns;
            } else if (c.wide || c.tall || c.pair) {
                out[i] = new int[] {0, columns, free, 1};
                free++;
                col = columns;
            } else {
                if (col >= columns) {
                    row = free;
                    col = 0;
                    free++;
                }
                out[i] = new int[] {col, 1, row, 1};
                col++;
            }
        }
        return out;
    }

    /** What the page shows beside its rows. */
    static int kindOf(int page) {
        if (page == SettingsPages.SPEED_HUD) {
            return HUD;
        }
        if (page == SettingsPages.LAYOUT || page == SettingsPages.CAMERAS || page == SettingsPages.MAPS) {
            return FULL;
        }
        return hasPreview(page) ? PREVIEW : PLAIN;
    }

    /** Whether the page keeps one column of settings whatever the window (SS12: the Power bar HUD page is controls left, preview right). */
    static boolean singleColumn(int page) {
        return page == SettingsPages.POWER_HUD;
    }

    /** The width of the row above the columns: the settings' within the rows' cap; the Maps, Gear tones, Display HUD and Quick button pages take all the room (R67 a, R80). */
    static int leadWidthDp(int page, int settingsDp, int fontPct, int size) {
        boolean all = page == SettingsPages.MAPS || page == SettingsPages.GEAR || page == SettingsPages.DISPLAY_HUD || page == SettingsPages.QUICK;
        return all ? settingsDp : Math.min(settingsDp, rowMaxDp(PLAIN, fontPct, size));
    }

    /** Whether the page names what each column holds (R80): its columns never depend on heights, so it is drawn in them at once. */
    static boolean fixedSides(int page) {
        return page == SettingsPages.GEAR || page == SettingsPages.DISPLAY_HUD || page == SettingsPages.RAIL;
    }

    /** The bottom padding of the page column in dp: the Layout page keeps its last line clear of the fade (SS12). */
    static int padBottomDp(int page) {
        return page == SettingsPages.LAYOUT ? Theme.PAGE_FADE_DP : 0;
    }

    /** The pages with a live preview: Sign, Edge, Speed limit's HUD, the three Power bar pages, Turn signals, Blind spot and the rail (S122, SS2, hud-bsm). */
    static boolean hasPreview(int page) {
        return SettingsPages.isLook(page) || page == SettingsPages.RAIL || page == SettingsPages.SPEED_HUD || isPower(page)
                || page == SettingsPages.TURN || page == SettingsPages.BLIND_SPOT;
    }

    /** Whether the page is one of the Power bar pages, which share the power bar's own preview. */
    static boolean isPower(int page) {
        return page == SettingsPages.POWER_LOOK || page == SettingsPages.POWER_SCREEN || page == SettingsPages.POWER_HUD;
    }

    /** The split for the views of a page: {@link #columns} with the groups as the page recorded them. */
    static int[] columnsFor(int[] heights, java.util.List<Boolean> joins, int gap, int body) {
        boolean[] joined = new boolean[heights.length];
        for (int i = 0; i < joined.length; i++) {
            joined[i] = joins.get(i);
        }
        return columns(heights, joined, gap, body);
    }

    /** The split a page settles to: the measured heights of its views and the groups it recorded, against the height of the page. */
    static int[] settleColumns(int[] heights, java.util.List<Boolean> joins, int gap, int pageHeight) {
        return columnsFor(heights, joins, gap, pageHeight - gap);
    }

    /** The height a row of the page has when it is exactly {@code widthPx} wide. */
    interface HeightAt {
        int of(int row, int widthPx);
    }

    /**
     * Which column each row of the page goes in (F4a attack 1): all in the first when the window allows one column, else the split from the
     * heights the rows have at the two-column width {@code columnPx}, never from their one-column heights (a row that stacks in the narrower
     * column is taller there).
     */
    static int[] placeRows(int allowedColumns, int columnPx, int rows, HeightAt heights, java.util.List<Boolean> joins, int gap, int pageHeight) {
        if (allowedColumns < 2 || rows == 0) {
            return new int[rows];
        }
        int[] h = new int[rows];
        for (int i = 0; i < rows; i++) {
            h[i] = heights.of(i, columnPx);
        }
        boolean[] joined = new boolean[rows];
        for (int i = 0; i < rows; i++) {
            joined[i] = joins.get(i);
        }
        return columns(h, joined, gap, pageHeight - gap, true);
    }

    /**
     * {@link #placeRows} for a page with hidden rows (SS4): a row that is not shown is absent from the split, with no height, no gap and no group of its
     * own, and goes in the column of the shown row before it, so it appears under its parent. The rows are in the page's order.
     */
    static int[] placeShown(boolean[] shown, int allowedColumns, int columnPx, final HeightAt heights, java.util.List<Boolean> joins, int gap, int pageHeight) {
        int n = shown.length;
        final java.util.List<Integer> at = new java.util.ArrayList<>();
        java.util.List<Boolean> kept = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (shown[i]) {
                at.add(i);
                kept.add(joins.get(i));
            }
        }
        int[] placed = placeRows(allowedColumns, columnPx, at.size(), new HeightAt() {
            @Override
            public int of(int row, int widthPx) {
                return heights.of(at.get(row), widthPx);
            }
        }, kept, gap, pageHeight);
        int[] out = new int[n];
        int next = 0;
        int column = 0;
        for (int i = 0; i < n; i++) {
            if (shown[i]) {
                column = placed[next];
                next++;
            }
            out[i] = column;
        }
        return out;
    }

    /** A page that names the row its second column starts at (CP38): when two columns are allowed, the rows from there go right and the others left, whatever their heights. */
    static int[] sides(int[] column, int rightFrom, int allowedColumns) {
        if (rightFrom < 0 || allowedColumns < 2) {
            return column;
        }
        int[] out = new int[column.length];
        for (int i = rightFrom; i < out.length; i++) {
            out[i] = 1;
        }
        return out;
    }

    /** The name a page is stored under: its feature and its name, as the three HUD pages are told apart by it (SS2). */
    static String pageKey(int page) {
        return SettingsPages.KEYS[page];
    }

    /** What one menu item shows. The activity forwards each call to the item's views; a test records them. */
    interface NavPaint {
        void ink(int colour);

        void fill(int colour);

        void bold(boolean on);

        void bar(int colour, boolean shown);
    }

    /** Everything a menu item shows for its state: ink, fill, weight and bar. */
    static void paintNav(NavPaint paint, boolean open) {
        paint.ink(navInk());
        paint.fill(navFill(open));
        paint.bold(open);
        paint.bar(navBar(), open);
    }

    /** The menu's ink, on the open item's raised fill and on the page. */
    static int navInk() {
        return Theme.pageInk;
    }

    /** The menu item's fill: raised for the open page, none for the others. */
    static int navFill(boolean open) {
        return open ? Theme.raised : 0;
    }

    /** The bar at the open item's edge. */
    static int navBar() {
        return Theme.accent;
    }
}
