package com.zkerhub.link.app;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The folder tabs of the Gear tones page in each-gear mode (settings-tidy G4): equal tabs, one per gear, across the panel, the open one filled as the top bar's open tab (R82). Which gear is
 * open is page state: a tap only tells the page, and nothing here stores anything. The Settings top bar's own tabs stay feature tabs (U22), which is why these are not built in the screen.
 */
final class GearTabs {
    /** What the page does when a tab is tapped. */
    interface Pick {
        void to(int gear);
    }

    private final Context context;
    private final TextView[] tab;
    private final LinearLayout strip;

    GearTabs(Context context, int gears, final Pick pick) {
        this.context = context;
        tab = new TextView[gears];
        strip = Ui.row(context);
        // The strip is raised, so the chosen tab draws over the panel's top border and the two read as one piece (S114)
        strip.setZ(Theme.FOLDER_LIFT);
        for (int g = 0; g < gears; g++) {
            final int which = g;
            tab[g] = Ui.tab(context, "", new Runnable() {
                @Override
                public void run() {
                    pick.to(which);
                }
            });
            // Every tab as high as the highest (a match-parent child takes no baseline), so their bottoms lie on the one line
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, Theme.WINDOW_FILL, 1f);
            at.leftMargin = g > 0 ? Ui.dpk(context, Theme.TARGET_GAP_DP) : 0;
            strip.addView(tab[g], at);
        }
    }

    View view() {
        return strip;
    }

    /** The tab texts and which gear is open, drawn again at every refresh. */
    void show(String[] texts, int open) {
        for (int g = 0; g < tab.length; g++) {
            if (!texts[g].contentEquals(tab[g].getText())) {
                tab[g].setText(texts[g]);
            }
            Ui.markGearTab(context, tab[g], g == open);
        }
    }
}
