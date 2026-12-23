package com.zkerhub.link.app;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.util.List;

/**
 * The What's new page (S139): one card per version, newest first, its summary and then under New, Changed and Fixed, from the bundled changelog
 * only. After an update it lists the versions since the last seen one and its button is Done; from About it lists every
 * version and its button is Close. Every card is one width, the room the page has or WN_CARD_MAX_DP,
 * whichever is less, centred (W1), and the list scrolls.
 */
final class WhatsNewView {
    private WhatsNewView() {
    }

    /** The width of every card, dp (W1): the window less the page padding, and at most WN_CARD_MAX_DP. */
    static int cardWidthDp(int windowDp) {
        return Math.min(windowDp - 2 * Theme.PAGE_PAD_DP, Theme.WN_CARD_MAX_DP);
    }

    /**
     * @param lastSeen the last seen version, or null for every version
     * @param update true after an update (the button is Done), false from About (Close)
     * @param done runs when the button is pressed
     */
    static View build(Context c, String lastSeen, String installed, boolean update, final Runnable done) {
        List<Changelog.Entry> list;
        try {
            list = Changelog.since(Changelog.load(c), lastSeen, installed);
        } catch (IOException | RuntimeException e) {
            list = java.util.Collections.emptyList();
        }
        LinearLayout root = Ui.column(c);
        root.setBackgroundColor(Theme.pageBg);
        root.setFitsSystemWindows(true);
        int pad = Ui.dp(c, Theme.PAGE_PAD_DP);
        root.setPadding(pad, pad, pad, pad);
        LinearLayout top = Ui.row(c);
        top.addView(Ui.title(c, "What's new"));
        TextView ver = Ui.text(c, "  · " + installed, true, true);
        top.addView(ver);
        root.addView(top);

        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalFadingEdgeEnabled(true);
        LinearLayout body = Ui.column(c);
        String lead = update
                ? "Updated " + (lastSeen == null ? "" : "from " + lastSeen + " ") + "to " + installed + ". "
                    + (list.size() == 1 ? "Here is what changed." : "Here is what changed in the versions since, newest first.")
                : "Every version, newest first.";
        body.addView(Ui.text(c, lead, false, true));
        LinearLayout cards = Ui.column(c);
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        int width = Ui.dp(c, cardWidthDp(Math.round(m.widthPixels / m.density)));
        int room = m.widthPixels - 2 * pad;
        for (Changelog.Entry e : list) {
            LinearLayout.LayoutParams at = Ui.below(c, width);
            at.leftMargin = Math.max(0, (room - width) / Theme.HALF_DIV);
            cards.addView(card(c, e, installed), at);
        }
        body.addView(cards, Ui.below(c, Theme.WINDOW_WRAP));
        scroll.addView(body);
        root.addView(scroll, Ui.bodyAt(c));

        LinearLayout bar = Ui.row(c);
        bar.addView(Ui.text(c, "Open it again any time: Settings › App › About › What's new.", false, true),
                new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
        bar.addView(Ui.button(c, update ? "Done" : "Close", true, done));
        root.addView(bar, Ui.below(c, -1));
        return root;
    }

    private static View card(Context c, Changelog.Entry e, String installed) {
        LinearLayout card = Ui.card(c);
        TextView head = Ui.title(c, e.version + (e.version.equals(installed) ? "  · Installed" : ""));
        card.addView(head);
        if (e.summary != null) {
            TextView brief = Ui.text(c, e.summary, false, false);
            brief.setTypeface(Typeface.DEFAULT_BOLD);
            card.addView(brief, Ui.below(c, -1));
        }
        int[] colours = {Theme.stateOk, Theme.accent, Theme.warnInk};
        for (int g = 0; g < Changelog.GROUPS.length; g++) {
            List<String> lines = e.lines.get(g);
            if (lines.isEmpty()) {
                continue;
            }
            TextView h = Ui.text(c, Changelog.GROUPS[g], true, false);
            h.setTextColor(colours[g]);
            card.addView(h, Ui.below(c, -1));
            for (String l : lines) {
                card.addView(Ui.text(c, "• " + l, false, false), Ui.below(c, -1));
            }
        }
        return card;
    }
}
