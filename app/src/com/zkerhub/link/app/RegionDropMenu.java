package com.zkerhub.link.app;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/**
 * Anchored drop-down region picker for {@link CorrectionsActivity} with a smooth drop-down transition.
 */
final class RegionDropMenu {
    interface Pick {
        void onPick(PackMeta pack);
    }

    private final Context context;
    private final FrameLayout overlay;
    private final LinearLayout card;
    private final FrameLayout.LayoutParams cardAt;
    private Anim.Frames drop;

    RegionDropMenu(Context context) {
        this.context = context;
        overlay = new FrameLayout(context);
        overlay.setVisibility(View.GONE);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                close();
            }
        });
        card = Ui.column(context);
        card.setBackground(Ui.edged(context, Theme.surface));
        int pad = Ui.dp(context, Theme.CARD_PAD_DP);
        card.setPadding(pad, pad, pad, pad);
        cardAt = new FrameLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP, Theme.WINDOW_GRAVITY_LEFT);
        cardAt.topMargin = Ui.dp(context, Theme.APP_TOUCH_DP) + Ui.dp(context, Theme.PAGE_PAD_DP);
        cardAt.leftMargin = Ui.dp(context, Theme.PAGE_PAD_DP);
        overlay.addView(card, cardAt);
    }

    View view() {
        return overlay;
    }

    boolean isOpen() {
        return overlay.getVisibility() == View.VISIBLE;
    }

    void close() {
        if (drop != null) {
            drop.stop();
        }
        overlay.setVisibility(View.GONE);
    }

    void open(View anchor, List<PackMeta> packs, String currentId, final Pick onPick) {
        card.removeAllViews();
        card.addView(Ui.text(context, "Select map", true, false));
        for (int i = 0; i < packs.size(); i++) {
            final PackMeta p = packs.get(i);
            final boolean current = p.id.equals(currentId);
            String label = current ? "✓ " + p.name : p.name;
            TextView item = MapUi.button(context, label, current, Theme.MAP_SEGMENT_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
                @Override
                public void run() {
                    close();
                    onPick.onPick(p);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP);
            lp.topMargin = Ui.dp(context, Theme.TARGET_GAP_DP);
            card.addView(item, lp);
        }
        int pad = Ui.dp(context, Theme.PAGE_PAD_DP);
        final int targetTop = pad + anchor.getBottom() + Ui.dp(context, Theme.SPACE_XS_DP);
        final int dropDist = Ui.dp(context, Theme.SPACE_M_DP);
        cardAt.leftMargin = Math.max(pad, pad + anchor.getLeft());
        cardAt.topMargin = targetTop - dropDist;
        card.setLayoutParams(cardAt);
        final View cardView = card;
        cardView.setAlpha(0f);
        overlay.setVisibility(View.VISIBLE);
        if (drop != null) {
            drop.stop();
        }
        final long startMs = Anim.now();
        drop = new Anim.Frames(new Runnable() {
            @Override
            public void run() {
                float u = Math.min(1f, (Anim.now() - startMs) / (float) Theme.PANEL_OPEN_MS);
                float t = 1f - (1f - u) * (1f - u);
                cardView.setAlpha(t);
                cardAt.topMargin = targetTop - Math.round(dropDist * (1f - t));
                card.setLayoutParams(cardAt);
                if (t >= 1f) {
                    drop.stop();
                }
            }
        });
        drop.start();
    }
}
