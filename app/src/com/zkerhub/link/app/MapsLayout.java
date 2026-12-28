package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Where everything on Speed limit, Maps goes (R67, R68): the columns, the order of the cards, the buttons and what makes the page be
 * built again. It holds no view, so every case is tested without a screen. Widths are dp.
 */
final class MapsLayout {
    /** The buttons of an installed card, in the order they stand. */
    static final int USE = 0;
    static final int UPDATE = 1;
    static final int UPDATE_BLOCKED = 2;
    static final int REMOVE = 3;
    static final int CANCEL = 4;

    static final String USE_NOW = "Use now";
    static final String CHECK = "Check for updates";
    static final String DOWNLOAD = "Download";
    static final String AUTO_ON = "GPS auto-switch: On";
    static final String AUTO_OFF = "GPS auto-switch: Off";
    static final String CONFIRM_REMOVE = "Confirm remove";
    static final String OFF_LINE = "Off. Not used until you turn it on again.";
    /** The longest of each, for the widths. */
    private static final String LONGEST_UPDATE = "Update (39.6 MB)";
    private static final String LONGEST_NAME = "East Malaysia (Sabah & Sarawak)";
    private static final String USUAL_STATUS = "6 maps installed · Newer download for Singapore and Peninsular Malaysia";

    private MapsLayout() {
    }

    /** What the page shows, in order: the built-in map's card first, on or off, then the downloads, then what can be downloaded. */
    static final class Plan {
        /** The built-in map while it is in the list; null when it is off or its header could not be read. */
        PackMeta builtIn;
        /** It is switched off: its card stays first, apart from the list (R68 10). */
        boolean offCard;
        /** No map is enabled. */
        boolean empty;
        final List<PackMeta> downloads = new ArrayList<>();
        final List<PackMeta> available = new ArrayList<>();
        /** The update list has been fetched, and everything on it. */
        boolean checked;
        final List<PackMeta> published = new ArrayList<>();
    }

    static Plan plan(boolean bundledOff, List<PackMeta> installed, PackMeta.Manifest manifest) {
        Plan out = new Plan();
        out.offCard = bundledOff;
        out.empty = installed.isEmpty();
        Set<String> have = new HashSet<>();
        for (PackMeta p : installed) {
            have.add(p.id);
            if (p.bundled) {
                out.builtIn = p;
            } else {
                out.downloads.add(p);
            }
        }
        out.checked = manifest != null;
        if (manifest != null) {
            for (PackMeta p : manifest.packs) {
                out.published.add(p);
                if (!have.contains(p.id)) {
                    out.available.add(p);
                }
            }
        }
        return out;
    }

    /** The cards in rows of {@code columns}, read left to right and then down; an odd last card keeps its place beside an empty one. */
    static <T> List<List<T>> grid(List<T> cards, int columns) {
        List<List<T>> out = new ArrayList<>();
        for (int i = 0; i < cards.size(); i += columns) {
            List<T> row = new ArrayList<>();
            for (int j = i; j < i + columns; j++) {
                row.add(j < cards.size() ? cards.get(j) : null);
            }
            out.add(row);
        }
        return out;
    }

    private static int textDp(String s, int sp, int fontPct, int size) {
        return s.length() * Theme.sz(sp, UiSize.pct(size)) * fontPct / Theme.PERCENT * Theme.MAPS_CHAR_PCT / Theme.PERCENT;
    }

    private static int buttonDp(String label, int fontPct, int size) {
        int pct = UiSize.pct(size);
        return Math.max(Theme.sz(Theme.CHOICE_MIN_WIDTH_DP, pct), textDp(label, Theme.APP_CHIP_TEXT_SP, fontPct, size) + 2 * Theme.sz(Theme.BUTTON_PAD_DP, pct));
    }

    /**
     * Two when half the room holds the widest a card can get: the three buttons of a download in a row, or a long name with what
     * stands right of it. Nothing a card shows at the moment changes the answer (R68 1).
     */
    static int columns(int windowDp, int fontPct, int size) {
        int gap = Theme.TARGET_GAP_DP;
        int half = (PageFrame.regionDp(windowDp, fontPct, true, size) - gap) / 2;
        int row = buttonDp(USE_NOW, fontPct, size) + buttonDp(LONGEST_UPDATE, fontPct, size) + buttonDp(CONFIRM_REMOVE, fontPct, size) + 2 * gap;
        int named = textDp(LONGEST_NAME, Theme.TEXT_PRIMARY_SP, fontPct, size) + gap + Math.max(Theme.MAPS_SIDE_TEXT_DP, buttonDp(DOWNLOAD, fontPct, size));
        return half >= Math.max(row, named) + 2 * Theme.CARD_PAD_DP ? 2 : 1;
    }

    /** Whether the top card's buttons stand right of its title and status (R68 8). */
    static boolean buttonsBeside(int windowDp, int fontPct, int size, boolean developer) {
        int gap = Theme.TARGET_GAP_DP;
        int need = textDp(USUAL_STATUS, Theme.TEXT_SECONDARY_SP, fontPct, size) + gap + buttonDp(CHECK, fontPct, size)
                + (developer ? gap + buttonDp(AUTO_OFF, fontPct, size) : 0);
        return need <= PageFrame.regionDp(windowDp, fontPct, true, size) - 2 * Theme.CARD_PAD_DP;
    }

    /** An installed card's buttons; Remove is always the last, at the card's right end. */
    static List<Integer> actions(boolean busy, boolean active, boolean superseded, boolean update, boolean supported) {
        List<Integer> out = new ArrayList<>();
        if (busy) {
            out.add(CANCEL);
            return out;
        }
        if (!active && !superseded) {
            out.add(USE);
        }
        if (update) {
            out.add(supported ? UPDATE : UPDATE_BLOCKED);
        }
        out.add(REMOVE);
        return out;
    }

    /** The storage the downloaded maps take, set-aside ones too; the built-in map is part of the app (R69). */
    static String storageLine(List<PackMeta> downloads) {
        long bytes = 0;
        for (PackMeta p : downloads) {
            bytes += p.installedBytes;
        }
        return bytes > 0 ? PackMeta.formatBytes(bytes) + " used by downloads" : "No downloads";
    }

    static String removeLabel(boolean builtIn, boolean confirming) {
        return builtIn ? (confirming ? "Confirm disable" : "Disable") : (confirming ? CONFIRM_REMOVE : "Remove");
    }

    /** Whether a tap comes too soon after the built-in map was turned off or on to be meant (R68 7). */
    static boolean guarded(long now, long toggledAt) {
        return toggledAt != 0 && now - toggledAt < Theme.MAPS_TOGGLE_GUARD_MS;
    }

    static final int TAP_ARM = 0;
    static final int TAP_IGNORED = 1;
    static final int TAP_CONFIRM = 2;

    /** What a tap on Remove or Disable does: {@code asking} is whether that card's button is the one that asked at {@code askedAt}. */
    static int confirmTap(boolean asking, long now, long askedAt) {
        if (!asking || now - askedAt > Theme.MAP_CONFIRM_MS) {
            return TAP_ARM;
        }
        // The second tap of a double tap is not the confirmation (R70 d, R73)
        return guarded(now, askedAt) ? TAP_IGNORED : TAP_CONFIRM;
    }

    /** Everything that decides which views the page has. A download's progress is not part of it (R68 2). */
    static String built(int columns, boolean beside, Plan plan, String activeId, String busyId, String confirmingId) {
        StringBuilder s = new StringBuilder();
        s.append(columns).append(beside).append(plan.offCard).append(plan.empty).append(plan.checked);
        add(s, plan.builtIn);
        s.append("/");
        for (PackMeta p : plan.downloads) {
            add(s, p);
        }
        s.append("/");
        for (PackMeta p : plan.published) {
            add(s, p);
        }
        return s.append("/").append(activeId).append("/").append(busyId).append("/").append(confirmingId).toString();
    }

    private static void add(StringBuilder s, PackMeta p) {
        if (p != null) {
            s.append("|").append(p.id).append(",").append(p.name).append(",").append(p.dataDate).append(",").append(p.sha256).append(",").append(p.url)
                    .append(",").append(p.shownRoads()).append(",").append(p.shownCameras()).append(",").append(p.downloadBytes)
                    .append(",").append(p.installedBytes).append(",").append(p.formatSupported());
        }
    }
}
