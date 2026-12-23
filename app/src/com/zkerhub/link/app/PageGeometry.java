package com.zkerhub.link.app;

/**
 * Where the columns of a Settings page go for the window it is in (F4, L1): a pure function of the window width, the text size and the page
 * kind, so the same page in the same window always has the same columns, and a change of window or text size is one more call. No column is
 * narrower than {@link Theme#MIN_COLUMN_DP} ({@link Theme#MIN_COLUMN_PANEL_DP} inside a Look page's panel): a page that cannot fit two
 * columns that wide has one, and a page whose settings cannot keep that width beside the preview has the preview under them. Widths are dp.
 * Which blocks go in which column is {@link PageFrame#columns}, from the heights measured at the width given here.
 */
final class PageGeometry {
    /** The indexes of what {@link #of} returns. */
    static final int COLUMNS = 0;
    static final int COLUMN = 1;
    static final int SETTINGS = 2;
    static final int PREVIEW = 3;
    static final int UNDER = 4;
    static final int NAV = 5;
    static final int SECOND_X = 6;
    static final int SECOND_W = 7;
    static final int SIZE = 8;
    /** The indexes of what {@link #wizard} returns. */
    static final int WIZ_EXPLAIN = 0;
    static final int WIZ_MIDDLE = 1;
    static final int WIZ_PREVIEW = 2;

    private PageGeometry() {
    }

    /** The least a column may be: wider inside a Look page's panel, which takes some of its width for itself. */
    static int minColumnDp(boolean panel) {
        return panel ? Theme.MIN_COLUMN_PANEL_DP : Theme.MIN_COLUMN_DP;
    }

    /**
     * The columns of a page: {@code wantTwo} asks for two. Returns the number of columns (1 or 2), one column's width, the width of all the
     * settings, the preview's width (the whole of the settings' width when it is {@code UNDER} them, 0 on a page with none), 1 when the preview
     * is under the settings, the menu's width and the second column's x within the settings.
     */
    static int[] of(int windowDp, int fontPct, int kind, boolean panel, boolean wantTwo) {
        return of(windowDp, fontPct, kind, panel, wantTwo, true);
    }

    /**
     * The same for a feature with one page, which has no side menu and no gutter after it (A3): {@code menu} false gives the menu width 0, and the
     * settings start at the page padding.
     */
    static int[] of(int windowDp, int fontPct, int kind, boolean panel, boolean wantTwo, boolean menu) {
        return of(windowDp, fontPct, kind, panel, wantTwo, menu, Theme.UI_SIZE_FRAME);
    }

    /** {@link #of} at the UI size {@code size}: the page padding, the menu and its gutter and the rows' cap are that size's. */
    static int[] of(int windowDp, int fontPct, int kind, boolean panel, boolean wantTwo, boolean menu, int size) {
        int min = minColumnDp(panel);
        boolean preview = kind == PageFrame.PREVIEW || kind == PageFrame.HUD;
        boolean two = wantTwo;
        int settings = PageFrame.settingsWidthDp(windowDp, fontPct, kind, two, menu, size);
        int column = PageFrame.columnWidthDp(settings, two);
        if (two && column < min) {
            two = false;
            settings = PageFrame.settingsWidthDp(windowDp, fontPct, kind, false, menu, size);
            column = settings;
        }
        int under = 0;
        int prev = preview ? PageFrame.previewColumnDp(windowDp, fontPct, kind, two, menu, size) : 0;
        if (preview && settings < min) {
            under = 1;
            settings = PageFrame.regionDp(windowDp, fontPct, menu, size);
            column = settings;
            prev = settings;
        }
        int[] out = new int[SIZE];
        out[COLUMNS] = two ? 2 : 1;
        out[COLUMN] = column;
        out[SETTINGS] = settings;
        out[PREVIEW] = prev;
        out[UNDER] = under;
        out[NAV] = menu ? PageFrame.navWidthDp(windowDp, fontPct, size) : 0;
        out[SECOND_X] = two ? column + Theme.COLUMN_GUTTER_DP : 0;
        out[SECOND_W] = two ? column : 0;
        return out;
    }

    /**
     * {@code geo}, the columns {@link #of} gave, as {@code page} has them in {@code regionDp} of room (R79, R80): the Quick button page is one column
     * over all of it; Gear tones has a side column at the left and Display HUD one at the right, the other column taking the rest, or one column when
     * the rest would be under {@link Theme#SIDE_WIDE_MIN_DP}. Every other page keeps {@code geo}.
     */
    static int[] forPage(int page, int[] geo, boolean wantTwo, int regionDp) {
        boolean sideLeft = page == SettingsPages.GEAR;
        if (!sideLeft && page != SettingsPages.DISPLAY_HUD && page != SettingsPages.QUICK) {
            return geo;
        }
        int wide = regionDp - Theme.SIDE_COLUMN_DP - Theme.COLUMN_GUTTER_DP;
        boolean two = page != SettingsPages.QUICK && wantTwo && wide >= Theme.SIDE_WIDE_MIN_DP;
        int[] out = geo.clone();
        out[COLUMNS] = two ? 2 : 1;
        out[SETTINGS] = regionDp;
        out[COLUMN] = !two ? regionDp : sideLeft ? Theme.SIDE_COLUMN_DP : wide;
        out[SECOND_W] = !two ? 0 : sideLeft ? wide : Theme.SIDE_COLUMN_DP;
        out[SECOND_X] = two ? out[COLUMN] + Theme.COLUMN_GUTTER_DP : 0;
        return out;
    }

    /** How many columns the page may have in this window: 2 when two of at least the least width fit, else 1. */
    static int allowedColumns(int windowDp, int fontPct, int kind, boolean panel) {
        return of(windowDp, fontPct, kind, panel, true)[COLUMNS];
    }

    /**
     * The three columns of the Guided setup: the explanation, the rows and the preview, in dp, from the room between the page's padding.
     * The rows keep at least {@link Theme#MIN_COLUMN_DP}: the preview gives way first, down to its least, then the explanation.
     */
    static int[] wizard(int windowDp) {
        int room = windowDp - 2 * Theme.PAGE_PAD_DP;
        int explain = Theme.WIZ_EXPLAIN_DP;
        int preview = Theme.WIZ_PREVIEW_DP;
        int middle = room - explain - preview;
        if (middle < Theme.MIN_COLUMN_DP) {
            int deficit = Theme.MIN_COLUMN_DP - middle;
            int fromPreview = Math.min(deficit, preview - Theme.WIZ_PREVIEW_MIN_DP);
            preview -= fromPreview;
            explain -= Math.min(deficit - fromPreview, explain - Theme.WIZ_EXPLAIN_MIN_DP);
            middle = room - explain - preview;
        }
        return new int[] {explain, middle, preview};
    }
}
