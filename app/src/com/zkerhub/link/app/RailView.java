package com.zkerhub.link.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/**
 * The rail (DECISIONS S47, S85, S93, S136): the sign the HUD takes with a toggle by it, and, slid open by the toggle, a list with
 * one sign and caption per other source, the speed in use, the HUD and chime buttons and the settings button, all on one centred
 * axis ({@link RailLayout} holds where each goes). The sign and the toggle never move when the list opens: it grows away from them,
 * down or up, or in the flat row style right or left ({@link RailPlace}). Only the list has a background (S94). It is drawn by
 * hand so that nothing wraps or clips: every text is shrunk to fit its box. A tap on a button acts; a long-press then a drag moves the rail, and a release in the edge zone hides it (S65 G1). Hidden, it is a
 * small tab, the sign pulled into a flat-sided D that shows the limit and the warning as the sign does (H1, H1a), and a tap brings the rail back.
 */
final class RailView extends View implements SignFeed.Sink {
    /** What the rail asks its owner to do. The owner places the window and stores the place. */
    interface Host {
        void hudToggle();

        void chimeToggle();

        /** The Visual button was tapped: it goes the Quick panel's Visual item's way (S161b O5). */
        void visual();

        void settings();

        /** The Quick tile was tapped: the quick panel opens beside the rail (quick-hub Q2). */
        void quick();

        /** The chevron was tapped: the list opens or closes. */
        void chevron();

        /** The hidden tab was tapped. */
        void reveal();

        /** The long-press fired with the finger at {@code rawX}, {@code rawY}: a drag begins. */
        void dragStart(float rawX, float rawY);

        void dragMove(float rawX, float rawY, float startRawX, float startRawY);

        /** The finger lifted ({@code cancelled} false) or the touch was taken away (true). */
        void dragEnd(float rawX, float rawY, float startRawX, boolean cancelled);

        /** The camera badge pill on the rail was tapped: mute or unmute this camera ID (S126l). */
        default void camMuteToggle(long cameraId) {
        }

        /** The speed limit sign (visible or hidden tab at the side) was double-tapped: mark a speed camera here. */
        default void signDoubleTap() {
        }
    }

    private final Host host;
    private final SignRenderer renderer = new SignRenderer(SignRenderer.Look.SCREEN);
    private final float density;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chevron = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.RectF camMarkRect = new android.graphics.RectF();
    private final float[] lefts = new float[3];
    private final RailMotion motion = new RailMotion(clockNow());
    /** The small icons for what is off or snoozed, and the drawing of them (S149, S161, S161c). */
    private final RailOffIcons icons = new RailOffIcons(clockNow());
    private final Icons glyphs = new Icons();
    /** The one drawing of the list's buttons, shared with the floating quick button and the quick panel (QH13, QH14). */
    private final RailButtons buttons = new RailButtons();
    /** The speed-camera "Icon & distance" badge drawn on the rail head, and its hit rect in view pixels for one-tap Mute (S126l). */
    private final CameraBadgeDraw camBadge = new CameraBadgeDraw();
    private final float[] camRect = new float[4];
    private boolean camHit;
    private boolean covered;
    private float scale = Theme.RAIL_SCALES[Theme.RAIL_SIZE_DEFAULT];
    private RailState state = new RailState();
    private RailLayout layout;
    private RailLayout rowLayout;
    /** The row with its two sides swapped, shown when the buttons go before the head (R183). */
    private RailLayout rowMirror;
    /** Whether the flat row is the style: the progress is 0 upright, 1 a row, and between them the two are drawn one over the other. */
    private final Anim.Slide style = new Anim.Slide(clockNow());
    /** Which way the list opens in each style, the toggle's half circle round the sign when that changes, and the list's closing round it (S145). */
    private final RailTurns turns = new RailTurns(clockNow(), motion, style);
    /** The centre of the main sign in the free area, and the left, top, width and height of the window there. */
    private float anchorX;
    private float anchorY;
    private int winX;
    private int winY;
    private int winW;
    private int winH;
    /** Surface-committed window origin: updated only once the view's laid-out size matches winW/winH so async WindowManager resizes never jump on hold start or release. */
    private int drawnWinX;
    private int drawnWinY;
    private boolean drawnSet;
    private boolean hidden;
    /** The screen edge the tab is docked to: its flat side is on it, and it keeps the side it was hidden on while it is dragged (H1a). */
    private boolean tabRight;
    /** Which look the hidden tab has: Flag, Ring pill or Plate (H2). */
    private int tabLook = Theme.TAB_LOOK_DEFAULT;
    /** The size the window was last laid out at, so a new size asks for a new layout (S96 C2). */
    private int laidOutWidth;
    private int laidOutHeight;
    private int target;
    private boolean dragging;
    private boolean holdEnteredJiggle;
    private boolean slipped;
    /** A finger is on the rail, and who is told when one goes down (the sign's rest wakes by this event, not by the tick, SF3 P8). */
    private boolean touching;
    private Runnable onTouch;
    private float downX;
    private float downY;
    private float lastX;
    private float lastY;
    private boolean dragDirty;
    private final Anim.Frames dragFrames = new Anim.Frames(new Runnable() {
        @Override
        public void run() {
            flushDragMove();
        }
    });
    private long lastSignTapMs;
    private boolean pendingTabTap;
    private final Runnable pendingReveal = new Runnable() {
        @Override
        public void run() {
            if (pendingTabTap) {
                pendingTabTap = false;
                if (hidden) {
                    host.reveal();
                }
            }
        }
    };
    private final Runnable chromeHide = new Runnable() {
        @Override
        public void run() {
            if (!touching && !dragging && !hidden && !motion.target() && !motion.jiggling()) {
                motion.chromeHide();
                invalidate();
            }
        }
    };
    private final Runnable jiggleStop = new Runnable() {
        @Override
        public void run() {
            motion.stopJiggle();
            scheduleChromeHide();
            invalidate();
        }
    };
    private final Runnable hold = new Runnable() {
        @Override
        public void run() {
            if (!slipped && !dragging) {
                cancelPendingTabTap();
                if (hidden) {
                    dragging = true;
                    dragDirty = false;
                    dragFrames.start();
                    host.dragStart(lastX, lastY);
                }
                // On a visible sign, enter jiggle mode in place without resizing the window (no jump before jiggle);
                // dragStart fires as soon as the finger actually moves.
                if (!hidden) {
                    holdEnteredJiggle = true;
                    motion.nudge();
                    motion.startJiggle();
                    invalidate();
                }
            }
        }
    };

    RailView(Context context, Host host) {
        super(context);
        this.host = host;
        this.density = context.getResources().getDisplayMetrics().density;
        fill.setStyle(Paint.Style.FILL);
        chevron.setStyle(Paint.Style.STROKE);
        chevron.setStrokeCap(Paint.Cap.ROUND);
        layout = RailLayout.of(density, scale, state.showOsm, state.showCar, state.hudSource);
        rowLayout = RailLayout.rowOf(density, scale, state.showOsm, state.showCar, state.hudSource);
        rowMirror = RailLayout.rowMirrorOf(density, scale, state.showOsm, state.showCar, state.hudSource);
        scheduleChromeHide();
    }

    private void wakeChrome() {
        Anim.cancel(chromeHide);
        motion.chromeShow();
        invalidate();
    }

    private void scheduleChromeHide() {
        Anim.cancel(chromeHide);
        if (!touching && !dragging && !hidden && !motion.target() && !motion.jiggling()) {
            Anim.after(Theme.Timing.RAIL_CHROME_IDLE, chromeHide);
        }
    }

    /** Plays the Camera+ confirmation badge on the speed limit sign (or hidden tab) after a camera is marked. */
    void showCameraMarked() {
        motion.markCamera();
        invalidate();
    }

    private static Anim.Clock clockNow() {
        return new Anim.Clock() {
            @Override
            public long now() {
                return Anim.now();
            }
        };
    }

    /** Theme dp in pixels, times the rail's size step (S67); the hidden tab keeps its own size. */
    private float dp(float v) {
        return v * density * (hidden ? 1 : scale);
    }

    /** The rail's size step, an index into {@link Theme#RAIL_SCALES}. A new step lays the rail out again. */
    void setSize(int step) {
        float next = Theme.RAIL_SCALES[Math.max(0, Math.min(Theme.RAIL_SCALES.length - 1, step))];
        if (next != scale) {
            scale = next;
            layout = RailLayout.of(density, scale, state.showOsm, state.showCar, state.hudSource);
            rowLayout = RailLayout.rowOf(density, scale, state.showOsm, state.showCar, state.hudSource);
            rowMirror = RailLayout.rowMirrorOf(density, scale, state.showOsm, state.showCar, state.hudSource);
            requestLayout();
            invalidate();
        }
    }

    void setState(RailState next) {
        boolean offChanged = !hidden && (next.hudOn != state.hudOn || next.chimeOn != state.chimeOn || next.visualOff != state.visualOff);
        state = next;
        icons.set(RailOffIcons.HUD, !state.hudOn, state.snoozing);
        icons.set(RailOffIcons.CHIME, !state.chimeOn, state.snoozing);
        icons.set(RailOffIcons.VISUAL, state.visualOff, state.snoozing);
        if (offChanged) {
            wakeChrome();
            scheduleChromeHide();
        }
        // The layout changes only when the sources shown do; the window then follows the new height
        if (!layout.matches(state.showOsm, state.showCar, state.hudSource)) {
            layout = RailLayout.of(density, scale, state.showOsm, state.showCar, state.hudSource);
            rowLayout = RailLayout.rowOf(density, scale, state.showOsm, state.showCar, state.hudSource);
            rowMirror = RailLayout.rowMirrorOf(density, scale, state.showOsm, state.showCar, state.hudSource);
            requestLayout();
        }
        invalidate();
    }

    /** The rail draws the sign from {@code state.sign()}, the same object the HUD gets, so only the state is kept. */
    @Override
    public void show(RailState next, SignState sign) {
        setState(next);
    }

    /** Colours again, after day or night changed. The state and the pulse phase are kept. */
    void restyle() {
        renderer.restyle();
        invalidate();
    }

    /** The hidden tab's look, a {@code Theme.TAB_*} number; a new one redraws the tab (H2). */
    void setTabLook(int look) {
        int next = look < Theme.TAB_FLAG || look > Theme.TAB_PLATE ? Theme.TAB_LOOK_DEFAULT : look;
        if (tabLook != next) {
            tabLook = next;
            invalidate();
        }
    }

    /** Hidden: the view is the small tab, on the right edge or the left. The window wraps the view, so it resizes by itself. */
    void setHidden(boolean on, boolean right) {
        if (tabRight != right) {
            tabRight = right;
            invalidate();
        }
        if (hidden != on) {
            hidden = on;
            // Nothing moves while it is a tab: a turn on its way ends where it was going (S145a O1)
            motion.hide(on);
            turns.hide(on);
            icons.hide(on || covered);
            if (on) {
                Anim.cancel(chromeHide);
            } else {
                wakeChrome();
                scheduleChromeHide();
            }
            requestLayout();
            invalidate();
        }
    }

    /** Hide everything is on: no window, no frames, and an icon that changes meanwhile shows settled when the rail is back (S149a O4). */
    void setCovered(boolean on) {
        if (covered != on) {
            covered = on;
            icons.hide(hidden || covered);
        }
    }

    /** The off icons a drive starts with, settled at once: a stored switch that is off shows its slash from the first frame (S149a O10). */
    void startIcons(boolean hudOff, boolean chimeOff, boolean visualOff, boolean snoozed) {
        icons.hide(true);
        icons.set(RailOffIcons.HUD, hudOff, snoozed);
        icons.set(RailOffIcons.CHIME, chimeOff, snoozed);
        icons.set(RailOffIcons.VISUAL, visualOff, snoozed);
        icons.hide(hidden || covered);
    }

        boolean isHidden() {
        return hidden;
    }

    /** The drawn diameter of the head sign in the style that shows, in pixels, for the rolling number's gate (sign-roll SR6 2); 0 with no layout yet. */
    float rollDiameter() {
        RailLayout l = style.target() ? shownRow() : layout;
        return l == null ? 0 : SignRenderer.diameterOf(l.signBox[0]);
    }

    /** A number that changes with the hidden tab's window, its side and its look: a roll in it ends when any of them does (sign-roll SR6 3). */
    long tabKey() {
        return (((long) getWidth() * Theme.SIGN_ROLL_KEY + getHeight()) * Theme.SIGN_ROLL_KEY + (tabRight ? 1 : 0)) * Theme.SIGN_ROLL_KEY + tabLook;
    }

    /** The stored state of the list: open or closed. A new state slides; the same state again changes nothing (S96 C6). */
    void setExpanded(boolean open) {
        boolean was = motion.target();
        turns.open(open);
        if (open && !was) {
            wakeChrome();
        } else if (!open && was) {
            scheduleChromeHide();
        }
        invalidate();
    }

    /** The state a drive starts in, at once (S93 case 16). */
    void startExpanded(boolean open) {
        turns.start(open);
    }

    /** A tap on the chevron: turns the list round from where it is and returns the new state. */
    boolean toggleExpanded() {
        boolean next = turns.toggle();
        if (next) {
            wakeChrome();
        } else {
            scheduleChromeHide();
        }
        invalidate();
        return next;
    }

    /** True while the list, the style or the toggle's turn is moving where it can be seen: the drive keeps frames running (S93, S145). */
    boolean moving() {
        return turns.moving() || styleMoving() || icons.active() || !hidden && motion.nudging();
    }

    /** True while the toggle is on its way round the sign, or waits for the list to close first (S145a O5). */
    boolean turning() {
        return turns.turning();
    }

    /** The layout of a style: the upright rail or the flat row (with its buttons after the head: the sizes are the same either way). */
    RailLayout layout(boolean row) {
        return row ? rowLayout : layout;
    }

    /** The row as it is drawn now: the buttons before the head when the owner chose to open that way (R183). */
    private RailLayout shownRow() {
        return turns.row.dir() == RailLayout.LEFT ? rowMirror : rowLayout;
    }

    /** How far the list is open now, 0 to 1. */
    float listProgress() {
        return motion.progress();
    }

    /** True when the flat row is the style asked for. */
    boolean isRow() {
        return style.target();
    }

    /** How far the style has gone from upright (0) to the flat row (1). */
    float styleProgress() {
        return style.progress();
    }

    /**
     * The style asked for. A change turns round from where it is, through {@link Anim}, and the same style again changes nothing;
     * {@code now} puts it there at once, for a rail that is first put up or comes back from its tab.
     */
    void setRow(boolean row, boolean now) {
        boolean changed = style.target() != row || style.active();
        if (now) {
            style.snap(row);
        } else {
            style.set(row);
        }
        if (changed) {
            invalidate();
        }
    }

    /** True while the style or the list is moving where it can be seen: the drive keeps frames running (S93). */
    boolean styleMoving() {
        return !hidden && style.active();
    }

    /**
     * The way the list opens in each style, decided by the owner from the place when the rail has settled, and the side of the
     * sign the toggle circles on if that changes it (S145a). A style that is not showing takes it at once; one that is showing
     * closes its list first, then turns, then the list opens again.
     */
    void setGrows(int up, int row, int sideOfUp, int sideOfRow) {
        turns.decide(up, row, sideOfUp, sideOfRow);
    }

    /** The same, with no motion: a rail that is first put up, comes back from its tab or turns upright at once (S145a O1, O3). */
    void snapGrows(int up, int row) {
        turns.snap(up, row);
    }

    /** The owner's decision for this frame goes to the turns: live while a finger drags the rail, else settled, with no motion when {@code snap}. */
    void settleGrows(boolean dragging, boolean snap, float sx, float sy, float areaW, float areaH, float gap, float hyst) {
        RailPlace.settle(turns, dragging, snap, layout, rowLayout, sx, sy, areaW, areaH, gap, hyst);
    }

    /** A turn on its way ends where it was going, for a long-press that starts a drag (S145a O9). */
    void finishTurn() {
        turns.finish();
    }

    /** A drag of the rail starts or ends: the list shuts for it, and opens again after it if it is stored open (S179). */
    void holdList(boolean on) {
        turns.hold(on);
        invalidate();
    }

    /** The direction the list opens in the upright style now. */
    int growUp() {
        return turns.up.dir();
    }

    /** The direction the list opens in the flat row now. */
    int growRow() {
        return turns.row.dir();
    }

    /**
     * Puts the main sign's centre at {@code sx}, {@code sy} in the free area and returns the window {x, y, width, height} that holds
     * what is showing: the one style, or both while the style turns (their signs coincide, so the sign stays under the finger). The
     * window is cut to the free area, so only room the rail leaves empty, or an effect, is ever cut (S176b R7, R8). While a finger drags it ({@code drag}
     * is the drag window from {@link #dragUnion}) the window is that one size, only moved and kept inside the free area (X1a, X1b).
     */
    int[] frame(float sx, float sy, int areaW, int areaH, int[] drag) {
        float prevRelX = anchorX - winX;
        float prevRelY = anchorY - winY;
        anchorX = sx;
        anchorY = sy;
        int[] r = drag != null ? RailPlace.dragWindow(drag, sx, sy, areaW, areaH) : RailPlace.crop(bounds(sx, sy, true), areaW, areaH);
        winX = r[0];
        winY = r[1];
        winW = r[2];
        winH = r[3];
        if (!drawnSet || (Math.abs(getWidth() - winW) <= 2 && Math.abs(getHeight() - winH) <= 2)) {
            drawnWinX = winX;
            drawnWinY = winY;
            drawnSet = true;
        }
        if (anchorX - winX != prevRelX || anchorY - winY != prevRelY) {
            invalidate();
        }
        return r;
    }

    /** Tight drag window starting at the current head bounds (no jump on dragStart/dragEnd); grows only if style or toggle turns mid-drag. */
    int[] dragUnion(int[] prev) {
        float[] b = bounds(0, 0, true);
        int left = Math.round(b[0]);
        int top = Math.round(b[1]);
        int right = left + (int) Math.ceil(b[2]);
        int bottom = top + (int) Math.ceil(b[3]);
        if (prev != null) {
            left = Math.min(left, prev[0]);
            top = Math.min(top, prev[1]);
            right = Math.max(right, prev[0] + prev[2]);
            bottom = Math.max(bottom, prev[1] + prev[3]);
        }
        return new int[] {left, top, right - left, bottom - top};
    }

    /** How far the rail moves from the stored centre {@code sy} for the parts it shows now: the off icons that show or are fading, the list that is out, the toggle (S176b R4). */
    int push(float sy, int areaH, float gap) {
        boolean row = style.target();
        return RailPlace.push(row ? shownRow() : layout, row ? turns.row.layoutDir() : turns.up.layoutDir(), icons.showing(), listShowing(), sy, areaH, gap);
    }

    /** What the drag needs of the rail: the off icons' bits, whether a list is out, and the way the list opens in the column and in the row (S176b R5). */
    int[] showing() {
        return new int[] {icons.showing(), listShowing() ? 1 : 0, turns.up.layoutDir(), turns.row.layoutDir()};
    }

    /** True from the moment a list is asked for until it has slid shut. */
    private boolean listShowing() {
        return motion.target() || motion.progress() > 0;
    }

    /**
     * The rectangle of what is showing: the settled one, or with {@code moving} the one that holds the toggle's whole half circle
     * while it is on its way (S145), and both styles while the style turns.
     */
    private float[] bounds(float sx, float sy, boolean moving) {
        return RailPlace.bounds(style.progress(), motion.progress(), layout, turns.up, shownRow(), turns.row, sx, sy, moving);
    }

    /** The window the rail will have when nothing moves but the list: left, top, width, height. The quick button keeps clear of this (S145a, refuter row 43). */
    int[] settledFrame() {
        float[] r = bounds(anchorX, anchorY, false);
        return new int[] {Math.round(r[0]), Math.round(r[1]), (int) Math.ceil(r[2]), (int) Math.ceil(r[3])};
    }

    /** Asks for a new layout when the rail's size moved with the list or the style. */
    void sync() {
        if (winW != laidOutWidth || winH != laidOutHeight) {
            laidOutWidth = winW;
            laidOutHeight = winH;
            requestLayout();
        }
        invalidate();
    }

    /** The tab's width in pixels: the hidden view's whole size. */
    int tabWidthPx() {
        return (int) (Theme.TAB_WIDTH_DP * density);
    }

    int tabHeightPx() {
        return (int) (Theme.TAB_HEIGHT_DP * density);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        if (hidden) {
            setMeasuredDimension(tabWidthPx(), tabHeightPx());
        } else {
            setMeasuredDimension(winW, winH);
        }
    }

    private void write(Canvas c, String s, float x, float baseline, float sizeDp, int colour, Paint.Align align, float maxWidth,
            boolean bold) {
        write(c, s, x, baseline, sizeDp, colour, align, maxWidth, bold, 1);
    }

    private void write(Canvas c, String s, float x, float baseline, float sizeDp, int colour, Paint.Align align, float maxWidth,
            boolean bold, float opacity) {
        write(c, s, x, baseline, sizeDp, colour, align, maxWidth, bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT, opacity);
    }

    private void write(Canvas c, String s, float x, float baseline, float sizeDp, int colour, Paint.Align align, float maxWidth,
            Typeface face, float opacity) {
        text.setTypeface(face);
        boolean heavy = face == SignRenderer.numberFace() && SignRenderer.thick();
        text.setStyle(heavy ? Paint.Style.FILL_AND_STROKE : Paint.Style.FILL);
        text.setTextAlign(align);
        text.setColor(colour);
        if (opacity < 1) {
            text.setAlpha((int) (Theme.ALPHA_MAX * opacity));
        }
        float size = dp(sizeDp);
        text.setTextSize(size);
        float stroke = heavy ? SignRenderer.stroke(size) : 0;
        text.setStrokeWidth(stroke);
        // Never under the list's text floor: the layout gives the room instead (RL1, Q23)
        float shown = Math.max(RailLayout.textFloor(density, hidden ? 1 : scale), SignRenderer.fit(size, text.measureText(s) + stroke, maxWidth));
        text.setTextSize(shown);
        text.setStrokeWidth(heavy ? SignRenderer.stroke(shown) : 0);
        c.drawText(s, x, baseline, text);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        drawnWinX = winX;
        drawnWinY = winY;
        drawnSet = true;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (hidden) {
            drawTab(c);
            if (motion.camMarkActive()) {
                drawCameraMarked(c, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) * Theme.CAM_MARK_TAB_SHARE);
                invalidate();
            }
            return;
        }
        if (Math.abs(getWidth() - winW) <= 2 && Math.abs(getHeight() - winH) <= 2) {
            drawnWinX = winX;
            drawnWinY = winY;
            drawnSet = true;
        }
        float s = style.progress();
        // While the style turns, both are drawn on the one anchor, one over the other, so the sign stays where it is
        if (s < 1) {
            drawStyle(c, layout, turns.up, 1 - s);
        }
        if (s > 0) {
            drawStyle(c, shownRow(), turns.row, s);
        }
        if (motion.chromeMoving() || motion.camMarkActive()) {
            invalidate();
        }
    }

    /** One style, whole, at {@code alpha}: its head, its list as far open as it is, and its toggle. */
    private void drawStyle(Canvas c, RailLayout l, RailTurn turn, float alpha) {
        int grow = turn.layoutDir();
        float open = motion.progress();
        float[] r = RailPlace.rect(l, open, grow, anchorX, anchorY);
        float w = r[2];
        float h = r[3];
        float radius = dp(Theme.RAIL_RADIUS_DP);
        boolean row = l.isRow();
        int saved = c.save();
        if (alpha < 1) {
            c.saveLayerAlpha(0, 0, getWidth(), getHeight(), (int) (Theme.ALPHA_MAX * alpha));
        }
        c.translate(r[0] - drawnWinX, r[1] - drawnWinY);
        float head = l.headOffset(open, grow);
        float content = l.contentOffset(open, grow);
        // The head (sign, icons, arrow) nudges and jiggles about the sign's centre when unlocked to move (S183)
        float nudge = motion.nudgeScale(RailMotion.nudgePeak(l, signOf(l, 0).look)) * motion.jiggleScale();
        float jx = motion.jiggleX(density);
        float jy = motion.jiggleY(density);
        float pivotX = anchorX - r[0];
        float pivotY = anchorY - r[1];
        // The sign part has no background (S94): only the list that has slid out is on the rail's background
        c.save();
        c.translate(jx, jy);
        c.scale(nudge, nudge, pivotX, pivotY);
        // The sign stays on its own place whichever side the toggle is on (S145a O11)
        float shift = head + l.signOffset(grow) - l.signAlong();
        c.translate(row ? shift : 0, row ? 0 : shift);
        // Hidden in P only the sign's drawing goes: the head, the icons and the list keep their places (S187b)
        if (!state.signHidden) {
            sign(c, l, 0);
        }
        drawCameraBadge(c, l, r, row, shift);
        if (motion.camMarkActive()) {
            drawCameraMarked(c, l.signCx[0], l.signCy[0], SignRenderer.diameterOf(l.signBox[0]) * Theme.CAM_MARK_DISC_SHARE);
        }
        c.restore();
        c.save();
        c.translate(jx, jy);
        c.scale(nudge, nudge, pivotX, pivotY);
        offIcons(c, l, turn, head + l.signOffset(grow));
        c.restore();
        if (open > 0) {
            // The list lies beside the head, as far out as it has slid: an upright rail after it or before it, a row on both sides
            float[][] sides;
            if (row) {
                sides = new float[][] {{-l.before * open, 0, 0, h}, {l.headLen(), 0, l.headLen() + l.after * open, h}};
            } else {
                float from = grow == RailLayout.UP ? 0 : l.headLen();
                sides = new float[][] {{0, from, w, from + l.listLen() * open}};
            }
            c.save();
            c.translate(row ? head : 0, 0);
            for (float[] side : sides) {
                float left = side[0];
                float top = side[1];
                float right = side[2];
                float bottom = side[3];
                // The list's box and its 1 px border, drawn inside its edge, as the floating quick button draws it
                buttons.list(c, left, top, right, bottom, radius, dp(Theme.RAIL_LINE_DP));
                // The content stays where it is and shows as the list slides out, so a hidden button is never drawn or hit
                c.save();
                c.clipRect(left, top, right, bottom);
                c.translate(0, row ? 0 : content);
                list(c, l, l.textW, radius);
                c.restore();
            }
            c.restore();
        }
        c.save();
        c.translate(jx, jy);
        c.scale(nudge, nudge, pivotX, pivotY);
        chevron(c, l, open, turn);
        c.restore();
        // The border is whole round what is shown: a window cut to the free area never leaves it an edge short (S176b R9)
        float[] seen = RailPlace.shown(r[0], r[1], w, h, winX, winY, winW, winH);
        renderer.drawBorder(c, seen[0], seen[1], seen[2], seen[3], dp(Theme.BORDER_DP), radius, state.sign());
        c.restoreToCount(saved);
    }

    /** What the list holds: the main sign's caption, the other signs, the speed block, the buttons and the note. */
    private void list(Canvas c, RailLayout l, float inner, float radius) {
        for (int i = 0; i < l.signs; i++) {
            if (i > 0) {
                sign(c, l, i);
            }
            caption(c, l, i, inner);
        }

        write(c, state.speedLine(), l.speedCx, l.speedBase, Theme.RAIL_SPEED_TEXT_DP, Theme.railInk, Paint.Align.CENTER, inner, true);
        write(c, state.speedLabel, l.speedCx, l.sourceBase, Theme.RAIL_TEXT_FLOOR_DP, Theme.railMuted, Paint.Align.CENTER, inner, false);

        button(c, l.button[RailLayout.BTN_HUD], RailLayout.BTN_HUD, !state.hudOn, radius);
        button(c, l.button[RailLayout.BTN_CHIME], RailLayout.BTN_CHIME, !state.chimeOn, radius);
        button(c, l.button[RailLayout.BTN_VISUAL], RailLayout.BTN_VISUAL, state.visualOff, radius);
        button(c, l.button[RailLayout.BTN_SETTINGS], RailLayout.BTN_SETTINGS, false, radius);
        button(c, l.quick, RailLayout.BTN_QUICK, false, radius);
    }

    /**
     * The small icons for what is off or snoozed, in the band on the side of the sign away from the toggle: HUD, chime, Visual, in fixed
     * slots (S149a O3). {@code signAlong} is where the sign's centre is along the rail in the drawing's own coordinates. While the toggle
     * circles the sign they fade out on the side they were and fade in on the other as it arrives (S149a O6).
     */
    private void offIcons(Canvas c, RailLayout l, RailTurn turn, float signAlong) {
        int side = RailLayout.iconSide(turn.dir(), turn.active(), turn.u());
        float turnFade = RailLayout.iconTurnFade(turn.active(), turn.u());
        boolean row = l.isRow();
        float along = signAlong + side * l.iconDistance();
        float chrome = motion.chromeAlpha();
        if (chrome <= 0) {
            return;
        }
        for (int i = 0; i < RailOffIcons.COUNT; i++) {
            float fade = icons.fade(i) * turnFade * chrome;
            if (fade <= 0) {
                continue;
            }
            float across = l.iconAcross(i);
            float x = (row ? along : across) - l.iconSize / 2;
            float y = (row ? across : along) - l.iconSize / 2;
            glyphs.off(c, i, x, y, l.iconSize, Theme.chevronInk, Theme.chevronHalo, fade, icons.slash(i), icons.zzz(i));
        }
    }

    /**
     * The toggle (S136): a V that points where the list will open when it is closed and back at the head when it is open, turning in
     * step with the slide (S93, S96 C4). It sits at the head, so it never moves when the list opens. It has no background behind it,
     * so it brings its own halo for contrast (S94). Drawn with its points turned, so the view itself is never rotated.
     */
    private void chevron(Canvas c, RailLayout l, float open, RailTurn turn) {
        boolean row = l.isRow();
        int grow = turn.layoutDir();
        float[] pose = l.togglePose(open, grow, turn.active(), turn.u(), turn.side());
        double degrees = pose[2];
        float cx = row ? pose[0] : pose[1];
        float cy = row ? pose[1] : pose[0];
        float halfW = dp(Theme.RAIL_CHEVRON_W_DP) / 2;
        float halfH = dp(Theme.RAIL_CHEVRON_H_DP) / 2;
        float stroke = dp(Theme.RAIL_CHEVRON_STROKE_DP);
        // The three points of the V turned about its centre by the angle, so no view or canvas is rotated
        double turned = Math.toRadians(degrees);
        float cos = (float) Math.cos(turned);
        float sin = (float) Math.sin(turned);
        float lx = cx + (-halfW) * cos - (-halfH) * sin;
        float ly = cy + (-halfW) * sin + (-halfH) * cos;
        float tx = cx - halfH * sin;
        float ty = cy + halfH * cos;
        float rx = cx + halfW * cos - (-halfH) * sin;
        float ry = cy + halfW * sin + (-halfH) * cos;
        float ca = motion.chromeAlpha();
        if (ca <= 0) {
            return;
        }
        chevron.setColor(Theme.chevronHalo);
        chevron.setAlpha(Math.round(((Theme.chevronHalo >>> Theme.SIGNAL_ALPHA_SHIFT) & Theme.ALPHA_MAX) * ca));
        chevron.setStrokeWidth(dp(Theme.RAIL_CHEVRON_HALO_DP));
        c.drawLine(lx, ly, tx, ty, chevron);
        c.drawLine(tx, ty, rx, ry, chevron);
        chevron.setColor(Theme.chevronInk);
        chevron.setAlpha(Math.round(((Theme.chevronInk >>> Theme.SIGNAL_ALPHA_SHIFT) & Theme.ALPHA_MAX) * ca));
        chevron.setStrokeWidth(stroke);
        c.drawLine(lx, ly, tx, ty, chevron);
        c.drawLine(tx, ty, rx, ry, chevron);
        chevron.setAlpha(Theme.ALPHA_MAX);
    }

    private SignState signOf(RailLayout l, int i) {
        int kind = l.kind[i];
        return kind == RailLayout.STANDALONE || l.full[i] ? state.sign() : kind == RailLayout.OSM ? state.osmSign() : state.carSign();
    }

    /**
     * One sign. The sign that carries the warning is drawn from {@code state.sign()}, the same object the HUD gets; the other
     * sources' signs are plain. The sign is centred in its box, and the layout gives it the reach its largest ring, glow and
     * shake need, so Larger sign and Shake fit inside the rail whatever the look (K26).
     */
    private void sign(Canvas c, RailLayout l, int i) {
        // "Hide when no limit is known" blanks the head's drawing and only that, as the P hide does (NL1)
        if (i == 0 && state.restHidden) {
            return;
        }
        int kind = l.kind[i];
        SignState sign = signOf(l, i);
        boolean has = kind == RailLayout.STANDALONE ? state.hudHas : kind == RailLayout.OSM ? state.osmHas : state.carHas;
        float opacity = has ? 1 : Theme.RAIL_DIM_ALPHA;
        float box = l.signBox[i];
        renderer.draw(c, l.signCx[i], l.signCy[i], SignRenderer.diameterOf(box), l.signReach[i], sign, opacity);
    }

    /** A sign's caption: a dot, the name and, on the source the HUD takes, a "HUD" tag, centred together as one group. */
    private void caption(Canvas c, RailLayout l, int i, float inner) {
        int kind = l.kind[i];
        if (kind == RailLayout.STANDALONE) {
            return;
        }
        boolean has = kind == RailLayout.OSM ? state.osmHas : state.carHas;
        float opacity = has ? 1 : Theme.RAIL_DIM_ALPHA;
        String name = kind == RailLayout.OSM ? state.osmCaption() : state.carCaption();
        boolean tag = l.full[i];
        float size = dp(Theme.RAIL_TEXT_FLOOR_DP);
        float dot = dp(Theme.RAIL_DOT_DP);
        float gap = dp(Theme.CAPTION_GAP_DP);
        text.setTextSize(size);
        text.setTypeface(Typeface.DEFAULT);
        float nameW = text.measureText(name);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        float tagW = tag ? text.measureText("HUD") : 0;
        // The caption's text is never drawn under the floor, so its group is laid out at the size it is drawn
        float shrink = Math.max(SignRenderer.fit(1, nameW + tagW, inner - dot - gap * (tag ? 2 : 1)), RailLayout.textFloor(density, scale) / size);
        RailLayout.captionLefts(l.captionCx[i], dot, gap, nameW * shrink, tagW * shrink, lefts);
        float base = l.captionBase[i];
        fill.setColor(kind == RailLayout.OSM ? Theme.osmGreen : Theme.carPurple);
        fill.setAlpha((int) (Theme.ALPHA_MAX * opacity));
        c.drawCircle(lefts[0] + dot / 2, base - size * Theme.DOT_RISE, dot / 2, fill);
        write(c, name, lefts[1], base, Theme.RAIL_TEXT_FLOOR_DP * shrink, Theme.railInk, Paint.Align.LEFT, nameW * shrink, false, opacity);
        if (tag) {
            write(c, "HUD", lefts[2], base, Theme.RAIL_TEXT_FLOOR_DP * shrink, Theme.accent, Paint.Align.LEFT, tagW * shrink, true, opacity);
        }
    }

    /** A list button: its icon (the slash across it while the thing is off) and a short word under it (RL2). Settings has the gear. */
    private void button(Canvas c, float[] box, int which, boolean off, float radius) {
        buttons.tile(c, box, which, off, radius, density, scale, false);
    }

    /** The hidden tab (H1, H1a): the sign's own D, drawn from {@code state.sign()}; a source with no limit is faded as in the list. */
    private void drawTab(Canvas c) {
        renderer.drawTab(c, getWidth(), getHeight(), tabRight, state.tabSign(), state.hudHas ? 1 : Theme.RAIL_DIM_ALPHA, tabLook);
    }

    /** Draws the speed-camera badge on the rail head (all 7 looks) and records its hit rect in view coordinates (A6 P4/Phase 2, S126i, S126l). */
    private void drawCameraBadge(Canvas c, RailLayout l, float[] r, boolean row, float shift) {
        camBadge.drawScreen(c, state.camera, l.signCx[0], l.signCy[0], l.signBox[0], density, scale, camRect);
        if (camBadge.rolling()) {
            invalidate();
        }
        if (state.camera != null && state.camera.active) {
            float ox = r[0] - drawnWinX + (row ? shift : 0);
            float oy = r[1] - drawnWinY + (row ? 0 : shift);
            camRect[0] += ox;
            camRect[1] += oy;
            camRect[2] += ox;
            camRect[3] += oy;
        } else {
            CameraBadgeDraw.clear(camRect);
        }
    }

    /** What a touch at a point of the window lands on, in the style that is showing; nothing while the style turns (S136a row 62). */
    private int touchTarget(float x, float y) {
        boolean row = style.target();
        RailLayout l = row ? shownRow() : layout;
        int grow = row ? growRow() : growUp();
        float open = motion.progress();
        float[] r = RailPlace.rect(l, open, grow, anchorX, anchorY);
        return RailPlace.touch(style.active() || turning(), l, x - (r[0] - drawnWinX), y - (r[1] - drawnWinY), open, grow);
    }

    /** True from a finger going down on the rail until the touch ends. */
    boolean touching() {
        return touching;
    }

    /** {@code r} runs at once when a finger goes down on the rail; null for none. */
    void onTouch(Runnable r) {
        onTouch = r;
    }

    private void cancelPendingTabTap() {
        pendingTabTap = false;
        Anim.cancel(pendingReveal);
    }

    private void flushDragMove() {
        if (dragging && dragDirty) {
            dragDirty = false;
            host.dragMove(lastX, lastY, downX, downY);
        }
    }

    private void endTouch() {
        flushDragMove();
        touching = false;
        Anim.cancel(hold);
        dragFrames.stop();
        dragDirty = false;
        dragging = false;
        slipped = false;
        target = RailLayout.NONE;
        camHit = false;
    }

    /**
     * Any touch inside the rail is the rail's (S65 K8): a tap on a button acts on release, a long-press then a drag moves
     * the rail wherever the finger went down, and a press that wanders off before the long-press does nothing. A button
     * that was pressed for a drag never fires (K9).
     */
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float rawX = e.getRawX();
        float rawY = e.getRawY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                Anim.cancel(jiggleStop);
                wakeChrome();
                downX = rawX;
                downY = rawY;
                lastX = rawX;
                lastY = rawY;
                slipped = false;
                dragging = false;
                holdEnteredJiggle = false;
                target = hidden ? RailLayout.NONE : touchTarget(e.getX(), e.getY());
                camHit = !hidden && state.camera != null && state.camera.active && CameraBadgeDraw.hit(camRect, e.getX(), e.getY());
                if (hidden || !motion.jiggling()) {
                    Anim.after(Theme.Timing.DRAG_HOLD, hold);
                }
                touching = true;
                if (onTouch != null) {
                    onTouch.run();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                lastX = rawX;
                lastY = rawY;
                if (dragging) {
                    dragDirty = true;
                } else if (!slipped && RailDrag.slipped(rawX - downX, rawY - downY, density)) {
                    if (!hidden && motion.jiggleArmed()) {
                        // Already in jiggle mode: pause jiggle while dragging, anchor from current finger position (no slop jump) and coalesce WindowManager moves to VSYNC
                        downX = rawX;
                        downY = rawY;
                        dragging = true;
                        motion.pauseJiggle(true);
                        dragDirty = false;
                        dragFrames.start();
                        host.dragStart(rawX, rawY);
                        return true;
                    }
                    slipped = true;
                    Anim.cancel(hold);
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    endTouch();
                    host.dragEnd(rawX, rawY, downX, false);
                    motion.pauseJiggle(false);
                    if (hidden) {
                        motion.stopJiggle();
                    } else if (motion.jiggleArmed()) {
                        Anim.after(Theme.Timing.RAIL_JIGGLE_IDLE, jiggleStop);
                        invalidate();
                    } else {
                        scheduleChromeHide();
                    }
                } else {
                    boolean tap = !slipped;
                    boolean justJiggled = holdEnteredJiggle;
                    int hit = target;
                    boolean muteTap = camHit;
                    holdEnteredJiggle = false;
                    endTouch();
                    if (!hidden && justJiggled) {
                        // Finger lifted right after hold entered jiggle mode: keep jiggling so user can drag immediately
                        Anim.after(Theme.Timing.RAIL_JIGGLE_IDLE, jiggleStop);
                    } else if (!hidden && motion.jiggling() && tap) {
                        motion.stopJiggle();
                        invalidate();
                    } else if (tap && muteTap && state.camera != null && state.camera.active) {
                        lastSignTapMs = 0;
                        host.camMuteToggle(state.camera.id);
                    } else if (tap && hidden) {
                        if (pendingTabTap) {
                            cancelPendingTabTap();
                            host.signDoubleTap();
                        } else {
                            pendingTabTap = true;
                            Anim.after(Theme.Timing.SIGN_DOUBLE_TAP, pendingReveal);
                        }
                    } else if (tap && hit == RailLayout.HUD) {
                        lastSignTapMs = 0;
                        host.hudToggle();
                    } else if (tap && hit == RailLayout.CHIME) {
                        lastSignTapMs = 0;
                        host.chimeToggle();
                    } else if (tap && hit == RailLayout.VISUAL) {
                        lastSignTapMs = 0;
                        host.visual();
                    } else if (tap && hit == RailLayout.SETTINGS) {
                        lastSignTapMs = 0;
                        host.settings();
                    } else if (tap && hit == RailLayout.QUICK) {
                        lastSignTapMs = 0;
                        host.quick();
                    } else if (tap && hit == RailLayout.CHEVRON) {
                        lastSignTapMs = 0;
                        host.chevron();
                    } else if (tap && hit == RailLayout.NONE) {
                        long now = Anim.now();
                        if (lastSignTapMs > 0 && now - lastSignTapMs <= Theme.SIGN_DOUBLE_TAP_MS) {
                            lastSignTapMs = 0;
                            host.signDoubleTap();
                        } else {
                            lastSignTapMs = now;
                        }
                    }
                    scheduleChromeHide();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                Anim.cancel(jiggleStop);
                cancelPendingTabTap();
                dragDirty = false;
                motion.stopJiggle();
                if (dragging) {
                    endTouch();
                    host.dragEnd(rawX, rawY, downX, true);
                } else {
                    endTouch();
                }
                scheduleChromeHide();
                return true;
            default:
                return true;
        }
    }

    /** Drops a drag or a pending long-press, for a window that is going away. */
    void release() {
        Anim.cancel(chromeHide);
        cancelPendingTabTap();
        dragDirty = false;
        endTouch();
    }

    /** Draws a crisp Camera+ confirmation badge over the sign or hidden tab when a speed camera is marked. */
    private void drawCameraMarked(Canvas c, float cx, float cy, float r) {
        float a = motion.camMarkAlpha();
        if (a <= 0 || r <= 0) {
            return;
        }
        float sc = motion.camMarkScale();
        c.save();
        c.scale(sc, sc, cx, cy);
        // Dark translucent disc with green confirmation ring
        fill.setColor(Theme.signInk);
        fill.setAlpha(Math.round(Theme.ALPHA_MAX * Theme.CAM_MARK_DISC_ALPHA * a));
        c.drawCircle(cx, cy, r, fill);
        chevron.setColor(Theme.stateOk);
        chevron.setAlpha(Math.round(Theme.ALPHA_MAX * a));
        chevron.setStrokeWidth(r * Theme.CAM_MARK_RING_SHARE);
        c.drawCircle(cx, cy, r, chevron);
        // Camera body + viewfinder bump + lens cutout
        fill.setColor(Theme.signFace);
        fill.setAlpha(Math.round(Theme.ALPHA_MAX * a));
        float bw = r * Theme.CAM_MARK_BODY_W;
        float bh = r * Theme.CAM_MARK_BODY_H;
        float by = cy + r * Theme.CAM_MARK_BODY_Y;
        float cr = r * Theme.CAM_MARK_BODY_R;
        camMarkRect.set(cx - bw, by - bh, cx + bw, by + bh);
        c.drawRoundRect(camMarkRect, cr, cr, fill);
        float vw = r * Theme.CAM_MARK_BUMP_W;
        float vh = r * Theme.CAM_MARK_BUMP_H;
        camMarkRect.set(cx - vw, by - bh - vh, cx + vw, by - bh + cr);
        c.drawRoundRect(camMarkRect, cr / 2f, cr / 2f, fill);
        fill.setColor(Theme.signInk);
        fill.setAlpha(Math.round(Theme.ALPHA_MAX * a));
        c.drawCircle(cx, by, r * Theme.CAM_MARK_LENS_R, fill);
        // Bright green "+" mark at top-right
        float px = cx + r * Theme.CAM_MARK_PLUS_X;
        float py = cy + r * Theme.CAM_MARK_PLUS_Y;
        float arm = r * Theme.CAM_MARK_PLUS_ARM;
        chevron.setColor(Theme.stateOk);
        chevron.setAlpha(Math.round(Theme.ALPHA_MAX * a));
        chevron.setStrokeWidth(r * Theme.CAM_MARK_PLUS_STROKE);
        c.drawLine(px - arm, py, px + arm, py, chevron);
        c.drawLine(px, py - arm, px, py + arm, chevron);
        fill.setAlpha(Theme.ALPHA_MAX);
        chevron.setAlpha(Theme.ALPHA_MAX);
        c.restore();
    }
}
