package com.zkerhub.link.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.Layout;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * The brand-styled views of the Speed Limit and Settings screens (DECISIONS S65): text, buttons and boxes built from
 * {@link Theme} only, so no Material default colour shows. Targets are at least {@code TOUCH_MIN_DP} high, text is 22 or
 * 16 (S79), and a press shows within the feedback time. Views are made for the Theme of the moment; a screen builds again
 * after a day or night change.
 */
final class Ui {
    private Ui() {
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** The UI size index the views made with {@code c} are made at: the Settings window's own, or {@link Theme#UI_SIZE_FRAME} (100 percent) for any other context (U21a 6). */
    static int sizeIndex(Context c) {
        return c instanceof UiSize.Sized ? ((UiSize.Sized) c).sizeIndex() : Theme.UI_SIZE_FRAME;
    }

    /** The size factor of {@code c} in percent. */
    static int pct(Context c) {
        return UiSize.pct(sizeIndex(c));
    }

    /** {@code base} dp at the UI size of {@code c}, in pixels; {@link #dp} itself stays density-only. */
    static int dpk(Context c, int base) {
        return dp(c, Theme.sz(base, pct(c)));
    }

    /** {@code base} sp at the UI size of {@code c}. */
    static int spk(Context c, int base) {
        return Theme.sz(base, pct(c));
    }

    static GradientDrawable box(Context c, int colour) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(colour);
        d.setCornerRadius(dpk(c, Theme.RADIUS_M_DP));
        return d;
    }

    /** {@link #box} with {@code inset} pixels of nothing above and below it, so it is drawn smaller than the view that holds it, centred (the menu's open fill, designer-20 F7). */
    static Drawable insetBox(Context c, int colour, int inset) {
        LayerDrawable d = new LayerDrawable(new Drawable[] {box(c, colour)});
        d.setLayerInset(0, 0, inset, 0, inset);
        return d;
    }

    /** A button or chip's shape (S124 idea 13): the fill with a CONTROL_EDGE_DP edge in the control colour, so it can be told from the card. */
    static GradientDrawable edged(Context c, int fill) {
        return edged(c, fill, Theme.control);
    }

    /** {@link #edged} with the edge in {@code edge}: a status pill's own colour (home-cards HC12). */
    static GradientDrawable edged(Context c, int fill, int edge) {
        return edged(c, fill, edge, Theme.CONTROL_EDGE_DP);
    }

    /** {@link #edged} with the edge {@code edgeDp} wide: a chosen quick choice's accent edge (home-cards HC18). */
    static GradientDrawable edged(Context c, int fill, int edge, int edgeDp) {
        GradientDrawable d = box(c, fill);
        d.setStroke(dp(c, edgeDp), edge);
        return d;
    }

    /** An app control's shape (SS7): the edged box APP_VISUAL_DP high inside a APP_TOUCH_DP touch target, so the view is the target and the fill is the smaller shape. */
    static Drawable appEdged(Context c, int fill) {
        return appEdged(c, fill, Theme.control);
    }

    /** {@link #appEdged} with the edge in {@code edge}. */
    static Drawable appEdged(Context c, int fill, int edge) {
        return appEdged(c, fill, edge, Theme.CONTROL_EDGE_DP);
    }

    /** {@link #appEdged} with the edge {@code edgeDp} wide. */
    static Drawable appEdged(Context c, int fill, int edge, int edgeDp) {
        int inset = dp(c, UiSize.faceInsetDp(sizeIndex(c)));
        LayerDrawable face = new LayerDrawable(new Drawable[] {edged(c, fill, edge, edgeDp)});
        face.setLayerInset(0, 0, inset, 0, inset);
        return face;
    }

    /** The gap above a card of a Settings page or the setup (SS5): a Theme value, tighter than the gap between targets. */
    static LinearLayout.LayoutParams cardBelow(Context c, int width) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, Theme.WINDOW_WRAP);
        p.topMargin = dpk(c, Theme.APP_CARD_GAP_DP);
        return p;
    }

    /** The body's place under the header: the rest of the height, SETTINGS_BODY_GAP_DP (at this size) below it. */
    static LinearLayout.LayoutParams bodyAt(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 0, 1);
        p.topMargin = dp(c, UiSize.bodyGapDp(sizeIndex(c)));
        return p;
    }

    /** A section under the header inside a scrolling page: full width, wrap height, SETTINGS_BODY_GAP_DP (at this size) below it. */
    static LinearLayout.LayoutParams bodyBelow(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP);
        p.topMargin = dp(c, UiSize.bodyGapDp(sizeIndex(c)));
        return p;
    }

    /** The preview column's first line: PREVIEW_TOP_DP from the top, so "Live preview" lines up with the page's first line (designer-20 F9). */
    static LinearLayout.LayoutParams previewTop(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP);
        p.topMargin = dpk(c, Theme.PREVIEW_TOP_DP);
        return p;
    }

    /** The Undo pill's background (S113): fully rounded, the surface colour at the Theme's opacity. */
    static GradientDrawable pill(Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Theme.pillBg());
        d.setCornerRadius(dp(c, Theme.PILL_RADIUS_DP));
        return d;
    }

    /** The Undo pill's place in a FrameLayout: wrap width, bottom-centre, a margin from the bottom edge. */
    static FrameLayout.LayoutParams pillParams(Context c) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP, Theme.PILL_GRAVITY);
        p.bottomMargin = dp(c, Theme.PILL_MARGIN_DP);
        return p;
    }

    /** The widest the Undo pill may be, in pixels: PILL_MAX_WIDTH_PCT of the screen width. */
    static int pillMaxWidth(Context c) {
        return c.getResources().getDisplayMetrics().widthPixels * Theme.PILL_MAX_WIDTH_PCT / Theme.PERCENT;
    }

    /** A setting row's card (S83): the surface colour with a 1 px line round it, and the page padding of a row inside. */
    static LinearLayout card(Context c) {
        LinearLayout card = column(c);
        GradientDrawable d = box(c, Theme.surface);
        d.setStroke(dp(c, Theme.CARD_BORDER_DP), Theme.line);
        card.setBackground(d);
        int pad = dpk(c, Theme.APP_CARD_PAD_DP);
        card.setPadding(pad, pad, pad, pad);
        return card;
    }

    /** A row that sits in a folder panel (SS5): no card of its own, so no card stands inside another; only the page padding above and below it. */
    static LinearLayout plainRow(Context c) {
        LinearLayout row = column(c);
        int pad = dpk(c, Theme.APP_CARD_PAD_DP);
        row.setPadding(0, pad, 0, pad);
        return row;
    }

    /** A tab's shape (S114): only the top corners rounded, the border all round; the radius is the size's for a feature tab, today's dp for a folder tab. */
    static GradientDrawable tabShape(Context c, int fill, boolean feature) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        float r = feature ? dpk(c, Theme.FOLDER_RADIUS_DP) : dp(c, Theme.FOLDER_RADIUS_DP);
        d.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
        d.setStroke(dp(c, Theme.FOLDER_BORDER_DP), Theme.folderLine);
        return d;
    }

    /**
     * A tab's background. A feature tab of the Settings top bar (U22) open: the accent over the top TAB_FADE_HOLD_PCT of its height, then a vertical fade to the page
     * colour at its bottom edge, with no border below, so it flows into the page; the centred label lies partly over the fade ({@link UiSize#labelBottomPct}). A folder tab (the Look
     * page's Screen and HUD) keeps its 0.13.1 look: the chosen one pushes its bottom border below the view so it joins the panel. A resting tab is recessed in both; a resting feature tab has no bottom stroke, the {@link TabLine} runs under the row.
     */
    private static Drawable tabBackground(Context c, int fill, boolean chosen, boolean feature) {
        if (!chosen && feature) {
            // A resting feature tab has no bottom stroke: its stroke is pushed out of the view, and the header's one line runs under it and its neighbours (7 Dec list c)
            LayerDrawable rest = new LayerDrawable(new Drawable[] {tabShape(c, fill, true)});
            rest.setLayerInset(0, 0, 0, 0, -dp(c, Theme.FOLDER_BORDER_DP) - dp(c, Theme.FOLDER_BORDER_DP));
            return rest;
        }
        if (!chosen) {
            return tabShape(c, fill, feature);
        }
        if (!feature) {
            LayerDrawable joined = new LayerDrawable(new Drawable[] {tabShape(c, fill, false)});
            int border = dp(c, Theme.FOLDER_BORDER_DP);
            joined.setLayerInset(0, 0, 0, 0, -border - border);
            return joined;
        }
        int hold = dp(c, UiSize.tabHeightDp(sizeIndex(c))) * Theme.TAB_FADE_HOLD_PCT / Theme.PERCENT;
        GradientDrawable fade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {Theme.accent, Theme.pageBg});
        LayerDrawable open = new LayerDrawable(new Drawable[] {tabShape(c, Theme.accent, true), fade});
        open.setLayerInset(1, 0, hold, 0, 0);
        return open;
    }

    /** A folder tab (the Look page's Screen and HUD), sized to its label at today's size; {@link #markTab} sets which look it has. */
    static TextView tab(Context c, String s, final Runnable action) {
        return tab(c, s, action, false);
    }

    /** A feature tab of the Settings top bar, at the UI size; {@link #markFeatureTab} sets which look it has. */
    static TextView featureTab(Context c, String s, final Runnable action) {
        return tab(c, s, action, true);
    }

    private static TextView tab(Context c, String s, final Runnable action, final boolean feature) {
        final TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(feature ? UiSize.tabSp(sizeIndex(c)) : Theme.APP_CHIP_TEXT_SP);
        t.setGravity(Theme.GRAVITY_CENTER);
        t.setMinHeight(dp(c, feature ? UiSize.tabHeightDp(sizeIndex(c)) : Theme.APP_TOUCH_DP));
        // A label wraps at a space and never inside a word
        t.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
        t.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        int pad = feature ? dpk(c, Theme.FOLDER_TAB_PAD_DP) : dp(c, Theme.FOLDER_TAB_PAD_DP);
        t.setPadding(pad, feature ? dpk(c, Theme.TAB_LABEL_PAD_TOP_DP) : 0, pad, 0);
        final Context ctx = c;
        t.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                // The open gear keeps its fill under a finger
                if (t.getTag() == OPEN_GEAR) {
                    return false;
                }
                int a = e.getActionMasked();
                boolean chosen = Boolean.TRUE.equals(t.getTag());
                if (a == MotionEvent.ACTION_DOWN) {
                    t.setBackground(tabBackground(ctx, Theme.line, chosen, feature));
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    t.setBackground(tabBackground(ctx, chosen ? Theme.tabChosen : Theme.tabRest, chosen, feature));
                }
                return false;
            }
        });
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                action.run();
            }
        });
        return t;
    }

    /** The chosen folder tab has the panel's fill and ink and joins it; the other is recessed, on the page colour with the muted ink (0.13.1). */
    static void markTab(Context c, TextView t, boolean chosen) {
        t.setTag(chosen);
        t.setBackground(tabBackground(c, chosen ? Theme.tabChosen : Theme.tabRest, chosen, false));
        t.setTextColor(chosen ? Theme.pageInk : Theme.pageMuted);
    }

    /** The chosen feature tab is the accent fading into the page, with the on-accent ink (U22); the other is recessed, on the page colour with the muted ink. */
    static void markFeatureTab(Context c, TextView t, boolean chosen) {
        t.setTag(chosen);
        t.setBackground(tabBackground(c, chosen ? Theme.tabChosen : Theme.tabRest, chosen, true));
        t.setTextColor(chosen ? Theme.onAccent : Theme.pageMuted);
    }

    /** The tag of the open gear's tab, which {@link #tab}'s touch leaves alone. */
    private static final Object OPEN_GEAR = new Object();

    /**
     * A Gear tones tab (R82): the open one looks like the open tab of the top bar, the accent with its ink fading at the bottom into the panel's own
     * colour, over the panel's top border; the others are the recessed folder tabs, whose own bottom border lies on that line (R81).
     */
    static void markGearTab(Context c, TextView t, boolean chosen) {
        t.setTag(chosen ? OPEN_GEAR : Boolean.FALSE);
        if (chosen) {
            int hold = dp(c, Theme.APP_TOUCH_DP) * Theme.TAB_FADE_HOLD_PCT / Theme.PERCENT;
            GradientDrawable fade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {Theme.accent, Theme.surface});
            LayerDrawable open = new LayerDrawable(new Drawable[] {tabShape(c, Theme.accent, false), fade});
            open.setLayerInset(1, 0, hold, 0, 0);
            t.setBackground(open);
        } else {
            t.setBackground(tabBackground(c, Theme.tabRest, false, false));
        }
        t.setTextColor(chosen ? Theme.onAccent : Theme.pageMuted);
    }

    /** A folder panel's place under its tabs: full width, its top border under the tabs' bottom edge, so the closed tabs' borders lie on it. */
    static LinearLayout.LayoutParams onPanelEdge(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Theme.WINDOW_FILL, Theme.WINDOW_WRAP);
        p.topMargin = -dp(c, Theme.FOLDER_BORDER_DP);
        return p;
    }

    /** The folder panel (S114): the surface fill, the border and the inset; the top left corner is square under the tabs. */
    static void folder(Context c, LinearLayout panel, boolean tabsShown) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Theme.surface);
        float r = dp(c, Theme.FOLDER_RADIUS_DP);
        d.setCornerRadii(new float[] {tabsShown ? 0 : r, tabsShown ? 0 : r, r, r, r, r, r, r});
        d.setStroke(dp(c, Theme.FOLDER_BORDER_DP), Theme.folderLine);
        panel.setBackground(d);
        int pad = dp(c, Theme.FOLDER_INSET_DP);
        panel.setPadding(pad, pad, pad, pad);
    }

    /**
     * Where a list scrolled to {@code y} must go so the item from {@code top} to {@code bottom} is clear of the fades of {@code margin} pixels at
     * both edges (F5h): the list is {@code height} high in a child {@code total} high; the first and last item rest against the edge itself.
     */
    static int scrollFor(int top, int bottom, int y, int height, int total, int margin) {
        int to = y;
        if (bottom + margin > to + height) {
            to = bottom + margin - height;
        }
        if (top - margin < to) {
            to = top - margin;
        }
        return Math.max(0, Math.min(to, total - height));
    }

    /**
     * Where a list should rest so no row is cut at its top (SS6, the half row under the header): {@code to} is moved to the top of the row it falls inside
     * (the whole row shows), unless that pushes {@code targetBottom} plus {@code margin} below the list ({@code height} high), and then to the bottom of that row (it
     * is out of sight altogether) or, when that is past {@code max}, to {@code max}. The open row always stays in view (SS11): at the end of the range ({@code to}
     * at {@code max} or past it) the list ends flush and the top row may be cut. The tops and bottoms are the rows', in order. A {@code to} on a row's edge, or in no row, stays.
     */
    static int wholeTop(int to, int[] tops, int[] bottoms, int targetBottom, int margin, int height, int max) {
        if (to >= max) {
            return to;
        }
        for (int i = 0; i < tops.length; i++) {
            if (tops[i] < to && to < bottoms[i]) {
                int up = tops[i];
                int down = bottoms[i];
                int at = targetBottom + margin > up + height ? Math.min(down, max) : up;
                return Math.max(0, Math.min(at, max));
            }
        }
        return to;
    }

    /** Brings {@code item} into view in {@code scroll}, clear of the fade at either edge of the list (S126k, F5h). */
    static void keepInView(final ScrollView scroll, final View item, final int margin) {
        scroll.post(new Runnable() {
            @Override
            public void run() {
                ViewGroup list = (ViewGroup) item.getParent();
                int to = scrollFor(item.getTop(), item.getBottom(), scroll.getScrollY(), scroll.getHeight(), ((View) item.getParent()).getHeight(), margin);
                int[] tops = new int[list.getChildCount()];
                int[] bottoms = new int[tops.length];
                for (int i = 0; i < tops.length; i++) {
                    tops[i] = list.getChildAt(i).getTop();
                    bottoms[i] = list.getChildAt(i).getBottom();
                }
                to = wholeTop(to, tops, bottoms, item.getBottom(), margin, scroll.getHeight(), Math.max(0, ((View) item.getParent()).getHeight() - scroll.getHeight()));
                if (to != scroll.getScrollY()) {
                    scroll.scrollTo(0, to);
                }
            }
        });
    }

    /** A list that fades at its top with the whole strength wherever it is scrolled down; the bottom keeps the platform's fade (F5h). */
    static ScrollView fadedScroll(Context c) {
        return new ScrollView(c) {
            @Override
            protected float getTopFadingEdgeStrength() {
                return ((ScrollView) this).getScrollY() > 0 ? 1f : 0f;
            }
        };
    }

    /** The logo (S118, S184): the app icon drawn as shapes, a tile {@code side} pixels square with its two bars. */
    static View logo(Context c, final int side) {
        final Icons icons = new Icons();
        return new View(c) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                setMeasuredDimension(side, side);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                icons.logo(canvas, 0, 0, side);
            }
        };
    }

    /** The logo at the title's cap height (S118, F5h): the height of a capital H in the title's paint, so it follows the text size setting. */
    static int logoCapPx(Context c) {
        Paint p = new Paint();
        p.setTextSize(dp(c, UiSize.titleSp(sizeIndex(c))) * c.getResources().getConfiguration().fontScale);
        p.setTypeface(Typeface.DEFAULT);
        Rect r = new Rect();
        p.getTextBounds("H", 0, 1, r);
        return r.height();
    }

    /** The bare Z of the Settings top bar (LG5): no tile; {@code height} pixels high and height x LOGO_MARK_W / LOGO_MARK_H wide. */
    static View bareLogo(Context c, final int height) {
        final Icons icons = new Icons();
        return new View(c) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                setMeasuredDimension(bareWidth(height), height);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                icons.bare(canvas, 0, 0, height);
            }
        };
    }

    /** The bare Z's height (LG5): LOGO_BARE_CAP_PCT of the title's cap height. */
    static int logoBarePx(Context c) {
        return logoCapPx(c) * Theme.LOGO_BARE_CAP_PCT / Theme.PERCENT;
    }

    /** The bare Z's width for a {@code height} (LG6), in the mark's own ratio, rounded up so the Z is never clipped. */
    static int bareWidth(int height) {
        return (height * Theme.LOGO_MARK_W + Theme.LOGO_MARK_H - 1) / Theme.LOGO_MARK_H;
    }

    /**
     * The faint mark behind Settings (S118, S118a): the two bars only, in the faint colour, as big as LOGO_FAINT_SHARE_PCT of the window
     * and centred in it (F5b, faintMark). It fills the window it is put in and draws once, so it never scrolls or moves.
     */
    static View faint(Context c) {
        final Icons icons = new Icons();
        return new View(c) {
            @Override
            protected void onDraw(Canvas canvas) {
                float[] m = faintMark(getWidth(), getHeight());
                icons.faint(canvas, m[0], m[1], m[2]);
            }
        };
    }

    /**
     * Where the faint background mark goes in a window of {@code w} x {@code h} pixels (F5b): its centre is the window's centre on both axes.
     * Returns the mark's right edge, its bottom edge and its height, as {@link Icons#faint} takes them.
     */
    static float[] faintMark(int w, int h) {
        float height = h * Theme.LOGO_FAINT_SHARE_PCT / (float) Theme.PERCENT;
        float width = Theme.LOGO_MARK_W * height / Theme.LOGO_MARK_H;
        return new float[] {(w + width) / 2f, (h + height) / 2f, height};
    }

    /** The rule between the scrolling menu and the pinned entries (F5a): a NAV_DIVIDER_DP line in the line colour. */
    static View divider(Context c) {
        View v = new View(c);
        GradientDrawable d = new GradientDrawable();
        d.setColor(Theme.line);
        v.setBackground(d);
        return v;
    }

    /** The divider's place: full width, NAV_DIVIDER_DP high, TARGET_GAP_DP (SPACE_M) above; the entry under it brings the gap below. */
    static LinearLayout.LayoutParams dividerAt(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.max(1, dp(c, Theme.NAV_DIVIDER_DP)));
        p.topMargin = dpk(c, Theme.TARGET_GAP_DP);
        return p;
    }

    /** A feature's icon (idea 15, 16) at ICON_LARGE_DP, in {@code colour}. */
    static View featureIcon(Context c, final int kind, final int colour) {
        final Icons icons = new Icons();
        final int side = dp(c, Theme.ICON_LARGE_DP);
        return new View(c) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                setMeasuredDimension(side, side);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                icons.feature(canvas, kind, 0, 0, side, colour);
            }
        };
    }

    /** The warning triangle of an edit that stopped working (release-1-1-1 R14). */
    static View warningIcon(Context c) {
        final Icons icons = new Icons();
        final int side = dp(c, Theme.ICON_LARGE_DP);
        return new View(c) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                setMeasuredDimension(side, side);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                icons.warning(canvas, side, Theme.warnInk);
            }
        };
    }

    /** The settings icon of a home card (7 Dec list d): the gear glyph at CARD_GEAR_DP, centred in an APP_TOUCH_DP target, muted and accent while pressed. */
    static TextView gearButton(Context c, final Runnable action) {
        final Icons icons = new Icons();
        final int side = dp(c, Theme.APP_TOUCH_DP);
        final int glyph = dp(c, Theme.CARD_GEAR_DP);
        final boolean[] down = new boolean[1];
        TextView v = new TextView(c) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                setMeasuredDimension(side, side);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                icons.gear(canvas, (side - glyph) / 2f, (side - glyph) / 2f, glyph, down[0] ? Theme.accent : Theme.pageMuted);
            }
        };
        v.setContentDescription("Settings");
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    down[0] = a == MotionEvent.ACTION_DOWN;
                    view.invalidate();
                }
                return false;
            }
        });
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                action.run();
            }
        });
        return v;
    }

    /** The bare Z's place in the Settings top bar (LG5): its own width and height, and the Theme gap on its left as the tile had. */
    static LinearLayout.LayoutParams bareAt(Context c, int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(bareWidth(height), height);
        p.leftMargin = dpk(c, Theme.TARGET_GAP_DP);
        return p;
    }

    /** The feature list's place over Settings: FEATURE_POP_W_DP wide, {@code left} and {@code top} pixels in. */
    static FrameLayout.LayoutParams popParams(Context c, int left, int top) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(c, Theme.FEATURE_POP_W_DP), Theme.WINDOW_WRAP);
        p.leftMargin = left;
        p.topMargin = top;
        return p;
    }

    /** A hub card (idea 15): the row card's shape with the hub's padding; it is as tall as its content, or as the grid makes it. */
    static LinearLayout hubCard(Context c) {
        LinearLayout card = card(c);
        int pad = dp(c, Theme.HUB_CARD_PAD_DP);
        card.setPadding(pad, pad, pad, pad);
        return card;
    }

    /** A slim hub card (B3): one line of icon, name, tag and text, at least STRIP_H_DP high, its text wrapping and growing it when it must. */
    static LinearLayout hubSlim(Context c) {
        LinearLayout slim = hubCard(c);
        slim.setOrientation(LinearLayout.HORIZONTAL);
        slim.setGravity(Theme.GRAVITY_CENTER_VERTICAL);
        slim.setPadding(dp(c, Theme.HUB_CARD_PAD_DP), dp(c, Theme.SPACE_S_DP), dp(c, Theme.HUB_CARD_PAD_DP), dp(c, Theme.SPACE_S_DP));
        slim.setMinimumHeight(dp(c, Theme.STRIP_H_DP));
        return slim;
    }

    /** A labelled switch in the shape of a button (F2, B3): a tap anywhere on it runs {@code flip}; {@code sw} shows the state and the page sets it. */
    static LinearLayout switchRow(Context c, String label, SwitchView sw, final Runnable flip) {
        return switchRow(c, label, sw, flip, Theme.BUTTON_PAD_DP, Theme.SPACE_M_DP, Theme.TARGET_GAP_DP);
    }

    /** The same with its own start and end padding and its own gap before the switch (U27f), all dp at the UI size. */
    static LinearLayout switchRow(Context c, String label, SwitchView sw, final Runnable flip, int padStartDp, int padEndDp, int gapDp) {
        LinearLayout row = row(c);
        TextView t = text(c, label, false, false);
        t.setTextSize(spk(c, Theme.APP_CHIP_TEXT_SP));
        row.addView(t);
        LinearLayout.LayoutParams gap = wrap(c, false);
        gap.leftMargin = dpk(c, gapDp);
        row.addView(sw, gap);
        row.setBackground(appEdged(c, Theme.raised));
        row.setPadding(dpk(c, padStartDp), 0, dpk(c, padEndDp), 0);
        row.setMinimumHeight(dp(c, UiSize.touchDp(sizeIndex(c))));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                flip.run();
            }
        });
        return row;
    }

    /** A bare switch (U27): {@code sw} in a row, with no label and no button shape; a tap on the row runs {@code flip}. */
    static LinearLayout tapSwitch(Context c, SwitchView sw, final Runnable flip) {
        LinearLayout row = row(c);
        row.addView(sw, wrap(c, false));
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                flip.run();
            }
        });
        return row;
    }

    /** The first child of {@code row} takes the room the others leave, so what follows it sits at the row's end (a switch pill's label). */
    static void stretchFirst(Context c, LinearLayout row) {
        LinearLayout.LayoutParams p = weighted(c, 1, false);
        row.getChildAt(0).setLayoutParams(p);
    }

    /** A view that takes the room left in a card, so what follows it sits at the card's bottom. */
    static View fill(Context c) {
        return new View(c);
    }

    /** Layout params for {@link #fill}: no height of its own, all the spare height of the card. */
    static LinearLayout.LayoutParams fillAt() {
        return new LinearLayout.LayoutParams(-1, 0, 1f);
    }

    /**
     * A status pill (idea 17, home-cards HC12): the app button's face, corner, edge and touch height, with a dot and the status; its fill, edge and dot are the state's
     * colour ({@link HomeCards}). It shows a status only and has no button (S177a O11); {@link #paintPill} sets its state again.
     */
    static TextView chip(Context c, int state, String s) {
        TextView t = text(c, s, false, false);
        t.setGravity(Theme.GRAVITY_CENTER_VERTICAL);
        t.setMinHeight(dp(c, UiSize.touchDp(sizeIndex(c))));
        int pad = dp(c, Theme.BUTTON_PAD_DP);
        t.setPadding(pad, 0, pad, 0);
        t.setCompoundDrawablePadding(dp(c, Theme.TARGET_GAP_DP));
        paintPill(c, t, state);
        return t;
    }

    /** A pill's face, edge, dot and text colour for {@code state}: the text stays the page ink, which reads on every state's fill by day and night. */
    static void paintPill(Context c, TextView t, int state) {
        t.setBackground(appEdged(c, Theme.pillFill(state), Theme.pillColour(state)));
        t.setCompoundDrawables(dot(c, Theme.pillColour(state)), null, null, null);
        t.setTextColor(Theme.pageInk);
    }

    /**
     * Puts a hairline first in a plain row (home-cards HC14, A9): the row's own padding above it moves under the line, so the row owns its line and a hidden row
     * leaves none behind. A plain row has the card padding above and below it and none beside it ({@link #plainRow}).
     */
    static void lineAbove(Context c, LinearLayout row) {
        row.setPadding(0, 0, 0, dpk(c, Theme.APP_CARD_PAD_DP));
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(Theme.line);
        View line = new View(c);
        line.setBackground(fill);
        row.addView(new View(c), 0, new LinearLayout.LayoutParams(-1, dpk(c, Theme.APP_CARD_PAD_DP)));
        row.addView(line, 0, new LinearLayout.LayoutParams(-1, dp(c, Theme.CARD_BORDER_DP)));
    }

    /** A hub card's head row (home-cards HC13): the full width, no space above it, so the card's own padding is all there is between its edge and the title. */
    static LinearLayout.LayoutParams hubHead() {
        return new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP);
    }

    /** A small filled dot, to put in front of a label. */
    static GradientDrawable dot(Context c, int colour) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(colour);
        int size = dp(c, Theme.DOT_DP);
        d.setSize(size, size);
        d.setBounds(0, 0, size, size);
        return d;
    }

    /** Text at the primary (22) or secondary (16) size, in the ink or muted colour of the page. */
    static TextView text(Context c, String s, boolean primary, boolean muted) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(primary ? spk(c, Theme.TEXT_PRIMARY_SP) : spk(c, Theme.TEXT_SECONDARY_SP));
        t.setTextColor(muted ? Theme.pageMuted : Theme.pageInk);
        // A label wraps at a space and never inside a word
        t.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        return t;
    }

    /** The text of a default line: "Default 50 %" (U24b). */
    static String defaultText(String value) {
        return "Default " + value;
    }

    /** A two-line readout: the value, then after the line break the default in small muted type; both lines always take their height, so nothing jumps (U24b). */
    static void defaultLine(TextView t, String s) {
        int at = s.indexOf("\n");
        SpannableString out = new SpannableString(s);
        out.setSpan(new RelativeSizeSpan(Theme.SLIDER_DEFAULT_LINE_PCT / (float) Theme.PERCENT), at + 1, s.length(), Theme.SPAN_EXCLUSIVE);
        out.setSpan(new ForegroundColorSpan(Theme.pageMuted), at + 1, s.length(), Theme.SPAN_EXCLUSIVE);
        t.setLines(2);
        t.setText(out);
    }

    /** A line that is written and cleared while the page is open: empty, it is gone and leaves no height or gap (SS12). */
    static TextView quiet(Context c) {
        TextView t = text(c, "", false, true);
        t.setVisibility(View.GONE);
        return t;
    }

    /** Writes a {@link #quiet} line: shown with text, gone without. */
    static void say(TextView t, String s) {
        t.setText(s);
        t.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** The Preview button's label with the stored hold time of the preview ("▶ Preview 5 s"). */
    static String previewLabel(int seconds) {
        return "▶ Preview " + seconds + " s";
    }

    /** The line above the Preview length slider: its name and the stored length, so the slider needs no value text of its own. */
    static String previewLengthLabel(int seconds) {
        return "Preview length · " + seconds + " s";
    }

    /** The same with the default under it (U24b). */
    static String previewLengthLines(int seconds) {
        return previewLengthLabel(seconds) + "\n" +defaultText(Theme.PREVIEW_LEN_DEFAULT_S + " s");
    }

    /** A page or section title at the title size. */
    static TextView title(Context c, String s) {
        TextView t = text(c, s, true, false);
        t.setTextSize(UiSize.titleSp(sizeIndex(c)));
        return t;
    }

    /** A button of the app's own screens (SS5, SS7): a 48 dp target with a 44 dp face, 20 sp text, at least 96 dp wide, that darkens to the accent on a press, within the feedback time. */
    static TextView button(Context c, String s, boolean filled, final Runnable action) {
        return button(c, s, filled, action, false);
    }

    /** A button of an overlay used while driving (the quick panel): at least 56 dp high, 22 sp text, as before the app screens got smaller. */
    static TextView overlayButton(Context c, String s, boolean filled, final Runnable action) {
        return button(c, s, filled, action, true);
    }

    /** A raised button with its edge in {@code edge}, for a card of another colour than the rest (R68 3). */
    static TextView edgedButton(final Context c, String s, final int edge, Runnable action) {
        final TextView b = button(c, s, false, action);
        b.setBackground(appEdged(c, Theme.raised, edge));
        b.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    b.setBackground(appEdged(c, Theme.line, edge));
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    b.setBackground(appEdged(c, Theme.raised, edge));
                }
                return false;
            }
        });
        return b;
    }

    private static TextView button(Context c, String s, boolean filled, final Runnable action, final boolean overlay) {
        final TextView b = new TextView(c);
        b.setText(s);
        b.setTextSize(overlay ? Theme.TEXT_PRIMARY_SP : spk(c, Theme.APP_CHIP_TEXT_SP));
        b.setGravity(Theme.GRAVITY_CENTER);
        b.setMinHeight(dp(c, overlay ? Theme.TOUCH_MIN_DP : UiSize.touchDp(sizeIndex(c))));
        b.setMinWidth(dpk(c, Theme.CHOICE_MIN_WIDTH_DP));
        // A label wraps at a space and never inside a word
        b.setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE);
        b.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
        int pad = dpk(c, Theme.BUTTON_PAD_DP);
        b.setPadding(pad, 0, pad, 0);
        final int rest = filled ? Theme.accent : Theme.raised;
        final int pressed = filled ? Theme.pageMuted : Theme.line;
        b.setTextColor(filled ? Theme.onAccent : Theme.pageInk);
        b.setBackground(face(c, rest, overlay));
        final Context ctx = c;
        b.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    b.setBackground(face(ctx, pressed, overlay));
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    b.setBackground(face(ctx, rest, overlay));
                }
                return false;
            }
        });
        if (action != null) {
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    action.run();
                }
            });
        }
        return b;
    }

    /** What a shaded button looks like at rest: its fill, its edge and the edge's width, and its text colour (home-cards HC18, HC22). */
    static final class Look {
        final int fill;
        final int edge;
        final int edgeDp;
        final int ink;

        Look(int fill, int edge, int edgeDp, int ink) {
            this.fill = fill;
            this.edge = edge;
            this.edgeDp = edgeDp;
            this.ink = ink;
        }
    }

    /**
     * A button of the app's own screens that wears a {@link Look}, set again with {@link #look} whenever its state changes. While pressed it shows the button's usual
     * pressed face and then goes back to its look, never to the plain face, so a press does not lose the shade.
     */
    static TextView shadedButton(Context c, String s, Runnable action) {
        final TextView b = button(c, s, false, action);
        final Context ctx = c;
        b.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    b.setBackground(appEdged(ctx, Theme.line));
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    restFace(ctx, b);
                }
                return false;
            }
        });
        return b;
    }

    /** Gives a {@link #shadedButton} its look now. */
    static void look(Context c, TextView b, Look look) {
        b.setTag(look);
        restFace(c, b);
        b.setTextColor(look.ink);
    }

    private static void restFace(Context c, TextView b) {
        Object tag = b.getTag();
        if (tag instanceof Look) {
            Look look = (Look) tag;
            b.setBackground(appEdged(c, look.fill, look.edge, look.edgeDp));
        } else {
            b.setBackground(appEdged(c, Theme.raised));
        }
    }

    /** Enables or dims a button. */
    static void enable(TextView b, boolean on) {
        b.setEnabled(on);
        b.setAlpha(on ? 1 : Theme.DISABLED_ALPHA);
    }

    private static Drawable face(Context c, int fill, boolean overlay) {
        return overlay ? edged(c, fill) : appEdged(c, fill);
    }

    /** A button for the option that is chosen now: accent fill. */
    static void mark(Context c, TextView b, boolean on) {
        b.setBackground(appEdged(c, on ? Theme.accent : Theme.raised));
        b.setTextColor(on ? Theme.onAccent : Theme.pageInk);
    }

    /** {@link #mark} for an overlay button. */
    static void markOverlay(Context c, TextView b, boolean on) {
        b.setBackground(edged(c, on ? Theme.accent : Theme.raised));
        b.setTextColor(on ? Theme.onAccent : Theme.pageInk);
    }

    static LinearLayout row(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Theme.GRAVITY_CENTER_VERTICAL);
        return r;
    }

    static LinearLayout column(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        return r;
    }

    /** Layout params with weight and the Theme gap between targets on the left. */
    static LinearLayout.LayoutParams weighted(Context c, float weight, boolean gapBefore) {
        return weighted(c, weight, gapBefore, Theme.WINDOW_WRAP);
    }

    /** The same with a fixed {@code height} in pixels, so a cell never takes the height of a limit. */
    static LinearLayout.LayoutParams weighted(Context c, float weight, boolean gapBefore, int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, height, weight);
        if (gapBefore) {
            p.leftMargin = dpk(c, Theme.TARGET_GAP_DP);
        }
        return p;
    }

    /** Layout params for a tile as wide as its column and {@code height} high, with the Theme gap above. */
    static LinearLayout.LayoutParams tile(Context c, int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, height);
        p.topMargin = dpk(c, Theme.TARGET_GAP_DP);
        return p;
    }

    /** Layout params that wrap the view, with the Theme gap on the left when {@code gapBefore}. */
    static LinearLayout.LayoutParams wrap(Context c, boolean gapBefore) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP);
        if (gapBefore) {
            p.leftMargin = dpk(c, Theme.TARGET_GAP_DP);
        }
        return p;
    }

    /** Layout params with the Theme gap above,so stacked targets are never closer than that. */
    static LinearLayout.LayoutParams below(Context c, int width) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, Theme.WINDOW_WRAP);
        p.topMargin = dpk(c, Theme.TARGET_GAP_DP);
        return p;
    }

    /**
     * A note as lines of at most LABEL_MAX_CHARS characters, none cut (L1): the text is split after a sentence end, and as many sentences as fit go
     * on one line; a sentence longer than the cap is split at a space (a word longer than the cap stays whole). Joined with a space the lines are the text again.
     */
    static List<String> lines(String s) {
        List<String> out = new ArrayList<>();
        String line = "";
        for (String sentence : s.split("(?<=[.!?]) ")) {
            while (sentence.length() > Theme.LABEL_MAX_CHARS) {
                int at = sentence.lastIndexOf(Theme.WORD_BREAK, Theme.LABEL_MAX_CHARS);
                if (at <= 0) {
                    at = sentence.indexOf(Theme.WORD_BREAK);
                }
                if (at <= 0) {
                    break;
                }
                if (!line.isEmpty()) {
                    out.add(line);
                    line = "";
                }
                out.add(sentence.substring(0, at));
                sentence = sentence.substring(at).trim();
            }
            if (line.isEmpty()) {
                line = sentence;
            } else if (line.length() + 1 + sentence.length() <= Theme.LABEL_MAX_CHARS) {
                line = line + " " + sentence;
            } else {
                out.add(line);
                line = sentence;
            }
        }
        if (!line.isEmpty()) {
            out.add(line);
        }
        return out;
    }

    /** At most 120 characters on a label (the car UI guideline); longer text is cut with an ellipsis. */
    static String label(String s) {
        return s.length() <= Theme.LABEL_MAX_CHARS ? s : s.substring(0, Theme.LABEL_MAX_CHARS - 1) + "…";
    }
}
