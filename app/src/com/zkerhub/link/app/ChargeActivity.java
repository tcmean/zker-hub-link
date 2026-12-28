package com.zkerhub.link.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Editable;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * The charging page (charge-tracker E4, designer-02 section 6): "This charge" and "History", with Settings. This charge has the multi-series plot
 * on the left (with toggle buttons above it for Power kW, Voltage V, Current A and Battery %, any combination shown simultaneously in distinct theme
 * colours) and, on the right, structured cards for status, live metric tiles, energy and battery summary, efficiency ratios, and typed figures.
 * History is the list of stored sessions, newest first; a row opens that session. The page reads the stored files and the service's status record,
 * and the car only once, for the plug, when Start of a held tracker is tapped (C16); it calls the service only through start.
 */
public final class ChargeActivity extends Activity {
    private static final int THIS = 0;
    private static final int HISTORY = 1;
    private static final String STATE = "tab, series and session";
    private static final int PANE_NONE = 0;
    private static final int PANE_PROVIDER = 1;
    private static final int PANE_INFO = 2;

    private AppPrefs app;
    private ChargeStore.Prefs prefs;
    private ChargeStatus status;
    private ChargeLog log;
    private boolean night;
    private int opacity;
    private float createDensity;
    private int createDensityDpi;
    private float builtDensity;
    private float builtFont;
    private int tab;
    private int seriesMask = ChargePlot.MASK_DEFAULT;
    private long selected;
    private ChargeHistoryPage hist;
    private Anim.Every ticker;
    private ChargePlotView plot;
    private TextView readout;
    private ChargeSide side;
    private ChargeMotion motion;
    private Anim.Frames frames;
    private final ChargeTyped typed = new ChargeTyped();
    /** The pane over the chart: none, the provider or an explanation. A theme change keeps it (CP24c). */
    private int pane;
    private LinearLayout leftCard;
    private LinearLayout paneBox;
    private LinearLayout strip;
    /** Elapsed time of the last live-start ask from this page while charging with no hold; 0 when none pending. */
    private long liveAskedAt;
    /** The session that was live when the page last looked: it stays on show, stale, until it has a summary (O9). */
    private long heldStart;
    /** The live session the page saw and has not yet seen end; cleared when the page pauses, so an end during a pause plays no glow (attack 35). */
    private long shownLiveStart;
    private boolean inFront;
    private ChargeShow.Page face;
    private String stripKey = "";
    private boolean snapNext;
    private ChargeLog.Summary shown;
    private ChargeLog.Trace heavyFor;
    private ChargeShow.Heavy heavy;
    /** False when the charge_share_url resource is missing or empty: the Share QR and the history QR buttons stay hidden. */
    private boolean shareOn;
    private FrameLayout qrOverlay;
    private QrView qrView;
    private TextView qrSummary;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        createDensity = dm.density;
        createDensityDpi = dm.densityDpi;
        shareOn = ChargeShare.available(shareBaseUrl());
        app = new AppPrefs(this);
        prefs = new ChargeStore.Prefs(this);
        status = new ChargeStatus(this);
        log = new ChargeLog(status.dir(), prefs);
        hist = new ChargeHistoryPage(this, log, status.pending(), historyHost, shareOn);
        double[] kept = saved == null ? null : saved.getDoubleArray(STATE);
        if (kept != null && kept.length == 3) {
            tab = (int) kept[0];
            seriesMask = (int) kept[1];
            selected = (long) kept[2];
        }
        log.fillOld();   // charges saved by an older version: whose percentages they are is worked out once, before any figure is shown
        applyTheme();
        frames = new Anim.Frames(new Runnable() {
            @Override
            public void run() {
                onFrame();
            }
        });
        build();
        ticker = new Anim.Every(Theme.Timing.CHARGE_PAGE, new Runnable() {
            @Override
            public void run() {
                if (builtMetricsDiffer()) {
                    build();
                    return;
                }
                if (tab == THIS) {
                    refresh();
                } else if (hist.poll()) {
                    build();
                }
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putDoubleArray(STATE, new double[] {tab, seriesMask, selected});
    }

    private void applyTheme() {
        Options o = app.options();
        night = Theme.nightFor(o.theme, getResources().getConfiguration().uiMode);
        opacity = o.opacity;
        Theme.apply(night, o.opacity);
    }

    /** The appearance was changed in Settings, over this screen: no configuration change says so. */
    private boolean appearanceDiffers() {
        Options o = app.options();
        return Theme.nightFor(o.theme, getResources().getConfiguration().uiMode) != night || o.opacity != opacity;
    }

    /* ------------------------------------------------------------------ the page */

    private void build() {
        ChargeSessions.prune(status.pending(), log, log.summaries());
        builtDensity = getResources().getDisplayMetrics().density;
        builtFont = getResources().getConfiguration().fontScale;
        RailWindow.paintBars(this);
        // A rebuild (a new theme, a changed size) never replays a motion: the new motion starts from what is on show (T8)
        frames.stop();
        motion = new ChargeMotion(new Anim.Clock() {
            @Override
            public long now() {
                return Anim.now();
            }
        }, Anim.motionOn());
        snapNext = true;
        side = null;
        face = null;
        stripKey = "";
        LinearLayout page = Ui.column(this);
        page.setBackgroundColor(Theme.pageBg);
        page.setFitsSystemWindows(true);
        int pad = Ui.dp(this, Theme.PAGE_PAD_DP);
        page.setPadding(pad, pad, pad, pad);
        page.addView(header(), new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        if (tab == THIS) {
            page.addView(sessionPage(), Ui.bodyAt(this));
            refresh();
            showPane();   // after the refresh: the pane's box and notes belong to the charge on show
        } else {
            builtCapacity = todayCapacity();
            page.addView(hist.view(todayCapacity()), Ui.bodyAt(this));
        }
        FrameLayout root = new FrameLayout(this);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        qrOverlay = buildQrOverlay();
        root.addView(qrOverlay, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    /** Full-screen translucent modal overlay displaying a single static scannable QR code for the charging infographic. */
    private FrameLayout buildQrOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Theme.CHARGE_QR_SCRIM);
        overlay.setVisibility(View.GONE);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideShareQr();
            }
        });
        LinearLayout card = Ui.card(this);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Consume taps inside the card so only outside taps dismiss
            }
        });
        LinearLayout row = Ui.row(this);
        qrView = new QrView(this);
        int qrSide = Ui.dp(this, Theme.CHARGE_QR_SIDE_DP);
        row.addView(qrView, new LinearLayout.LayoutParams(qrSide, qrSide));
        LinearLayout details = Ui.column(this);
        TextView heading = Ui.title(this, "Share charging card");
        details.addView(heading, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        qrSummary = Ui.text(this, "", true, false);
        qrSummary.setTypeface(Typeface.DEFAULT_BOLD);
        qrSummary.setTextColor(Theme.accent);
        details.addView(qrSummary, Ui.below(this, -1));
        details.addView(Ui.text(this, "Scan with your phone's camera to generate and save a high-resolution charging infographic.", false, false), Ui.below(this, -1));
        details.addView(Ui.text(this, "All session data is stored inside the QR link — nothing is uploaded to any server.", false, true), Ui.below(this, -1));
        details.addView(Ui.button(this, "Close", true, new Runnable() {
            @Override
            public void run() {
                hideShareQr();
            }
        }), Ui.below(this, Theme.WINDOW_WRAP));
        LinearLayout.LayoutParams detAt = new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f);
        detAt.leftMargin = Ui.dp(this, Theme.SPACE_L_DP);
        row.addView(details, detAt);
        card.addView(row, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        FrameLayout.LayoutParams cardAt = new FrameLayout.LayoutParams(Ui.dp(this, Theme.CHARGE_QR_CARD_W_DP), Theme.WINDOW_WRAP, Theme.GRAVITY_CENTER);
        overlay.addView(card, cardAt);
        return overlay;
    }

    private String shareBaseUrl() {
        int id = getResources().getIdentifier("charge_share_url", "raw", getPackageName());
        if (id == 0) {
            return "";
        }
        try (java.io.InputStream in = getResources().openRawResource(id)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            for (int b = in.read(); b >= 0; b = in.read()) {
                out.write(b);
            }
            return new String(out.toByteArray(), java.nio.charset.StandardCharsets.UTF_8).trim();
        } catch (java.io.IOException e) {
            return "";
        }
    }

    private void showShareQr(ChargeLog.Summary s, List<ChargeMath.Pt> pts) {
        String base = shareBaseUrl();
        if (s == null || qrOverlay == null || qrView == null || !ChargeShare.available(base)) {
            return;
        }
        String link = ChargeShare.url(base, s, pts, todayCapacity(), Theme.CHARGE_SHARE_POINTS);
        qrView.setQr(QrMatrix.encode(link));
        boolean hasSoc = !Double.isNaN(s.startPct) && !Double.isNaN(s.endPct);
        qrSummary.setText(ChargeText.when(s.start, java.util.TimeZone.getDefault()) + " · " + ChargeText.duration(s.durationMs)
                + " · " + ChargeText.kwh(s.carKwh) + (hasSoc ? " · " + ChargeText.pct(s.startPct) + " \u2192 " + ChargeText.pct(s.endPct) : ""));
        qrOverlay.setVisibility(View.VISIBLE);
    }

    private void hideShareQr() {
        if (qrOverlay != null) {
            qrOverlay.setVisibility(View.GONE);
        }
    }

    /** The session on show after the This charge tab is tapped: none picked, so the live or latest charge shows (O8). */
    static long selectedAfterThisCharge(long selected) {
        return 0;
    }

    /** The bar: Back, the title, the two pages as feature tabs with the Settings TabLine, and Settings at the right edge. */
    private View header() {
        LinearLayout top = Ui.row(this);
        top.addView(Ui.button(this, "‹ Back", false, new Runnable() {
            @Override
            public void run() {
                onBackPressed();
            }
        }));
        TextView title = Ui.title(this, "Charging");
        title.setPadding(Ui.dpk(this, Theme.TARGET_GAP_DP), 0, 0, 0);
        top.addView(title);
        List<TextView> tabViews = new ArrayList<>();
        TextView thisCharge = Ui.featureTab(this, "This charge", new Runnable() {
            @Override
            public void run() {
                hist.reset();
                pane = PANE_NONE;
                selected = selectedAfterThisCharge(selected);
                tab = THIS;
                build();
            }
        });
        TextView history = Ui.featureTab(this, "History", new Runnable() {
            @Override
            public void run() {
                hist.reset();
                pane = PANE_NONE;
                tab = HISTORY;
                build();
            }
        });
        Ui.markFeatureTab(this, thisCharge, tab == THIS);
        Ui.markFeatureTab(this, history, tab == HISTORY);
        tabViews.add(thisCharge);
        tabViews.add(history);
        LinearLayout.LayoutParams thisAt = Ui.wrap(this, true);
        thisAt.gravity = Theme.GRAVITY_TOP;
        top.addView(thisCharge, thisAt);
        LinearLayout.LayoutParams histAt = Ui.wrap(this, true);
        histAt.gravity = Theme.GRAVITY_TOP;
        top.addView(history, histAt);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1));
        TextView settingsBtn = Ui.button(this, ChargeSettings.BUTTON, false, new Runnable() {
            @Override
            public void run() {
                app.setSettingsPage(SettingsPages.CHARGING);
                startActivity(new Intent(ChargeActivity.this, SettingsActivity.class));
            }
        });
        top.addView(settingsBtn);
        int tabH = Ui.dp(this, UiSize.tabHeightDp(Ui.sizeIndex(this)));
        FrameLayout bar = new FrameLayout(this);
        bar.addView(top, new FrameLayout.LayoutParams(-1, tabH));
        final TabLine tabLine = new TabLine(this, tabViews, title, settingsBtn);
        bar.addView(tabLine, new FrameLayout.LayoutParams(-1, tabH));
        bar.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                tabLine.invalidate();
            }
        });
        return bar;
    }

    /** This charge: the chart card on the left with a pane that opens over it, and the right column of {@link ChargeSide}. */
    private View sessionPage() {
        LinearLayout body = Ui.row(this);
        FrameLayout leftHost = new FrameLayout(this);
        leftCard = Ui.card(this);
        ChoiceRow chips = new ChoiceRow(this);
        chips.addView(seriesChip("Power kW", ChargePlot.POWER));
        chips.addView(seriesChip("Voltage V", ChargePlot.VOLTS));
        chips.addView(seriesChip("Current A", ChargePlot.AMPS));
        chips.addView(seriesChip("Battery %", ChargePlot.PERCENT));
        chips.addView(peakChip());
        leftCard.addView(chips, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        readout = Ui.text(this, "", false, true);
        plot = new ChargePlotView(this, new ChargePlotView.Readout() {
            @Override
            public void show(String text) {
                readout.setText(text);
            }
        });
        LinearLayout.LayoutParams plotAt = new LinearLayout.LayoutParams(-1, 0, 1f);
        plotAt.topMargin = Ui.dp(this, Theme.SPACE_M_DP);
        leftCard.addView(plot, plotAt);
        leftCard.addView(readout, Ui.below(this, -1));
        strip = Ui.row(this);
        strip.setBackground(Ui.box(this, Theme.raised));
        strip.setMinimumHeight(Ui.dp(this, Theme.CHARGE_STRIP_H_DP));
        int sp = Ui.dp(this, Theme.SPACE_L_DP);
        strip.setPadding(sp, 0, sp, 0);
        strip.setVisibility(View.GONE);
        leftCard.addView(strip, Ui.below(this, -1));
        leftHost.addView(leftCard, new FrameLayout.LayoutParams(-1, -1));
        paneBox = Ui.card(this);
        paneBox.setVisibility(View.GONE);
        leftHost.addView(paneBox, new FrameLayout.LayoutParams(-1, -1));
        body.addView(leftHost, Ui.weighted(this, 1, false, -1));

        side = new ChargeSide(this, new ChargeSide.Actions() {
            @Override
            public void info() {
                togglePane(PANE_INFO);
            }

            @Override
            public void provider() {
                togglePane(PANE_PROVIDER);
            }

            @Override
            public void share() {
                if (shown != null) {
                    showShareQr(shown, heavyFor == null ? new ArrayList<ChargeMath.Pt>() : heavyFor.points);
                }
            }

            @Override
            public void save() {
                saveCharger();
            }

            @Override
            public void start() {
                startTracking();
            }
        }, shareOn, typed);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(side.view());
        LinearLayout.LayoutParams sideAt = new LinearLayout.LayoutParams(Ui.dp(this, Theme.CHARGE_PANEL_W_DP), -1);
        sideAt.leftMargin = Ui.dp(this, Theme.POS_COL_GAP_DP);
        body.addView(scroll, sideAt);
        return body;
    }

    private Drawable seriesChipBg(int colour, boolean on) {
        GradientDrawable d = Ui.box(this, on ? Theme.raised : Theme.surface);
        d.setStroke(Ui.dp(this, on ? Theme.CHARGE_LINE_DP : Theme.CONTROL_EDGE_DP), on ? colour : Theme.control);
        int inset = Ui.dp(this, UiSize.faceInsetDp(Ui.sizeIndex(this)));
        LayerDrawable face = new LayerDrawable(new Drawable[] {d});
        face.setLayerInset(0, 0, inset, 0, inset);
        return face;
    }

    private void styleSeriesChip(TextView chip, int series, boolean on) {
        int colour = ChargePlotView.seriesColor(series);
        chip.setBackground(seriesChipBg(colour, on));
        chip.setTextColor(on ? Theme.pageInk : Theme.pageMuted);
        chip.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        chip.setCompoundDrawables(Ui.dot(this, on ? colour : Theme.line), null, null, null);
    }

    /** The Peak chip (CP42): the power colour, stored, and tappable whether or not Power is on; the plot draws the mark only when both are. */
    private TextView peakChip() {
        final TextView chip = seriesChip("Peak", ChargePlot.POWER);
        styleSeriesChip(chip, ChargePlot.POWER, prefs.peakMark());
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setPeakMark(!prefs.peakMark());
                styleSeriesChip(chip, ChargePlot.POWER, prefs.peakMark());
                refresh();
            }
        });
        return chip;
    }

    private TextView seriesChip(String label, final int which) {
        final TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextSize(Ui.spk(this, Theme.APP_CHIP_TEXT_SP));
        chip.setGravity(Theme.GRAVITY_CENTER);
        chip.setMinHeight(Ui.dp(this, Theme.APP_TOUCH_DP));
        int pad = Ui.dp(this, Theme.BUTTON_PAD_DP);
        chip.setPadding(pad, 0, pad, 0);
        chip.setCompoundDrawablePadding(Ui.dp(this, Theme.SPACE_S_DP));
        styleSeriesChip(chip, which, ChargePlot.hasSeries(seriesMask, which));
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                seriesMask = ChargePlot.toggleMask(seriesMask, which);
                styleSeriesChip(chip, which, ChargePlot.hasSeries(seriesMask, which));
                refresh();
            }
        });
        return chip;
    }

    /** The size in use when the pages were last built: History is built again when it differs (CP35). */
    private double builtCapacity = Double.NaN;
    /** The size in use when the "i" pane was last built. */
    private double paneCapacity = Double.NaN;

    private double todayCapacity() {
        return ChargeTrip.sizeInUse(prefs);
    }

    /** Asks the service to track when the user taps Start tracking, only when this screen's own read says the car is plugged in (C16). */
    private void startTracking() {
        // Like the other callers (C16): the service is asked for only when this screen's own read says the car is plugged in
        if (ChargeReader.plugged(CarFeed.sensors())) {
            prefs.setHoldWall(0);
            ChargeService.start(ChargeActivity.this, ChargeTracker.OPEN);
            side.say("");
        } else {
            side.say("The car is not plugged in.");
        }
        refresh();
    }

    /** One redraw (every two seconds, and after a save): which charge is on show, what it shows, and the moving parts started from it. It never takes the boxes' text from the user. */
    private void refresh() {
        long wall = System.currentTimeMillis();
        String[] note = status.note();
        ChargeLog.Trace fresh = ChargeSessions.live(log, status.cache(), status.dir(), wall);
        if (fresh != null) {
            liveAskedAt = 0;
            if (fresh.start != heldStart) {
                selected = 0;
                snapNext = true;
            }
        } else if (ChargeText.canAutoStart(prefs.enabled(), prefs.holdWall(), note, fresh, OpenStart.exited())) {
            long now = SystemClock.elapsedRealtime();
            if ((liveAskedAt == 0 || now - liveAskedAt >= Theme.CHARGE_CHECK_MS) && ChargeReader.chargingNow(CarFeed.sensors())) {
                liveAskedAt = now;
                ChargeService.start(ChargeActivity.this, ChargeTracker.OPEN);
            }
        }
        ChargeShow.Choice ch = ChargeShow.choose(fresh, heldStart, selected, log.summaries(), new ChargeShow.Traces() {
            @Override
            public ChargeLog.Trace of(long start) {
                return status.cache().of(start);
            }
        });
        if (ch.live) {
            heldStart = ch.summary.start;
        }
        shown = ch.summary == null ? null : ChargeSessions.withPending(ch.summary, status.pending());
        typed.forSession(shown == null ? 0 : shown.start);
        if (ch.trace != heavyFor || heavy == null) {
            heavyFor = ch.trace;
            heavy = ChargeShow.heavy(ch.trace == null ? new ArrayList<ChargeMath.Pt>() : ch.trace.points);
        }
        ChargeTrip.takeCapacity(prefs);   // until the car has given one good size (CP32)
        face = ChargeShow.of(ch, shown, heavy, wall, todayCapacity(), ChargeTrip.sourceInUse(prefs), prefs.carCapacityRaw(), java.util.TimeZone.getDefault());
        followEnd(face);
        side.apply(face, ChargeText.canStart(prefs.enabled(), prefs.holdWall(), note), ChargeText.cardLine(prefs.enabled(), prefs.holdWall(), prefs.holdReason(), note, null));
        if (face.charger) {
            side.box(typed.chargerBox(face.chargerText));
        }
        List<ChargeMath.Pt> pts = ch.trace == null ? new ArrayList<ChargeMath.Pt>() : ch.trace.points;
        plot.setPeak(prefs.peakMark(), face.peakKw);
        if (shown == null) {
            plot.set(pts, 0, seriesMask, Double.NaN, Double.NaN);
        } else {
            plot.set(pts, Math.max(shown.durationMs, ChargePlot.spanOf(pts)), seriesMask, shown.startPct, shown.endPct, ChargeSessions.capacity(shown, todayCapacity()));
        }
        if (ch.trace != null && ch.trace.points.isEmpty() && (ch.trace.unreadable || ch.trace.damaged)) {
            readout.setText("This charge's curve can't be read.");
        }
        fillStrip();
        if (face.frame != null) {
            if (snapNext) {
                motion.snap(face.frame);
            } else {
                motion.read(face.frame);
            }
        }
        snapNext = false;
        side.frame(motion);
        pushTips();
        syncFrames();
    }

    /** The end of the live charge on show (T9, T10, attacks 33-35): one glow and the change to the finished figures when it ends in front of the user, at once otherwise. */
    private void followEnd(ChargeShow.Page p) {
        if (p.none) {
            return;
        }
        if (p.live) {
            shownLiveStart = p.start;
            if (motion.ended()) {
                motion.restart();
            }
        } else if (shownLiveStart != 0 && p.start == shownLiveStart) {
            shownLiveStart = 0;
            if (inFront && !snapNext) {
                motion.end(p.glows);
            } else {
                motion.endedAtOnce();
            }
        } else if (!motion.ended()) {
            motion.endedAtOnce();
        }
    }

    /** The Trip 2 strip under the chart: only the figures the car gave; gone when there are none or a pane covers the chart. */
    private void fillStrip() {
        List<ChargeFace.Cell> cells = face.strip;
        StringBuilder sig = new StringBuilder();
        for (ChargeFace.Cell c : cells) {
            sig.append(c.caption).append(java.util.Arrays.toString(c.parts));
        }
        String key = sig.toString();
        if (key.equals(stripKey)) {
            return;
        }
        stripKey = key;
        strip.removeAllViews();
        strip.setVisibility(cells.isEmpty() ? View.GONE : View.VISIBLE);
        if (cells.isEmpty()) {
            return;
        }
        TextView name = Ui.text(this, "Trip 2 before\nthis charge", false, true);
        strip.addView(name, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f));
        for (ChargeFace.Cell c : cells) {
            LinearLayout cell = Ui.column(this);
            TextView fig = Ui.text(this, "", false, false);
            fig.setTextSize(Theme.TEXT_PRIMARY_SP);
            fig.setTypeface(Typeface.DEFAULT_BOLD);
            fig.setSingleLine(true);
            fig.setText(ChargeSide.figure(c.parts, Theme.CHARGE_UNIT_PCT));
            cell.addView(fig, new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP));
            TextView cap = Ui.text(this, c.caption, false, true);
            cap.setTextSize(Theme.CHARGE_PLOT_TEXT_SP);
            cap.setSingleLine(true);
            cell.addView(cap, new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP));
            LinearLayout.LayoutParams at = Ui.wrap(this, true);
            at.leftMargin = Ui.dp(this, Theme.SPACE_XL_DP);
            strip.addView(cell, at);
        }
    }

    /* ------------------------------------------------------------------ motion */

    private void pushTips() {
        if (plot == null) {
            return;
        }
        boolean on = face != null && face.live && !face.stale && motion != null && motion.shown() != null;
        ChargeMotion.Frame f = on ? motion.shown() : null;
        plot.setTips(on, on ? motion.pulse() : 0, new double[] {f == null ? Double.NaN : f.kw, f == null ? Double.NaN : f.volts, f == null ? Double.NaN : f.amps,
            f == null ? Double.NaN : f.soc});
    }

    /** Frames run only while the page is in front, on This charge, and a charge is live with fresh readings or something is settling (T8, attack 39). */
    private void syncFrames() {
        boolean liveFresh = face != null && face.live && !face.stale;
        if (motion != null && frames != null && motion.wantsFrames(liveFresh, tab == THIS, inFront)) {
            frames.start();
        } else if (frames != null) {
            frames.stop();
        }
    }

    private void onFrame() {
        if (side == null || motion == null) {
            return;
        }
        side.frame(motion);
        pushTips();
        syncFrames();
    }

    /* ------------------------------------------------------------------ panes */

    private void togglePane(int which) {
        pane = pane == which ? PANE_NONE : which;
        showPane();
    }

    private void showPane() {
        if (paneBox == null) {
            return;
        }
        paneBox.removeAllViews();
        paneBox.setVisibility(pane == PANE_NONE ? View.GONE : View.VISIBLE);
        if (pane == PANE_PROVIDER) {
            providerPane();
        } else if (pane == PANE_INFO) {
            infoPane();
        }
    }

    private LinearLayout paneHead(String title) {
        LinearLayout head = Ui.row(this);
        TextView t = Ui.title(this, title);
        head.addView(t, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f));
        head.addView(Ui.button(this, "Close", false, new Runnable() {
            @Override
            public void run() {
                pane = PANE_NONE;
                showPane();
            }
        }), Ui.wrap(this, true));
        paneBox.addView(head, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        return head;
    }

    /** The provider pane (CP4): a text box, "Save and use", and the saved names as buttons with a × that removes the name from the list only. Opens at the top, clear of the keyboard. */
    private void providerPane() {
        paneHead("Charging provider");
        LinearLayout entry = Ui.row(this);
        final EditText box = new EditText(this);
        box.setSingleLine(true);
        box.setTextSize(Theme.APP_CHIP_TEXT_SP);
        box.setTextColor(Theme.pageInk);
        box.setMinHeight(Ui.dp(this, Theme.APP_TOUCH_DP));
        box.setBackground(Ui.edged(this, Theme.pageBg, Theme.accent));
        ((View) box).setPadding(Ui.dp(this, Theme.SPACE_M_DP), 0, Ui.dp(this, Theme.SPACE_M_DP), 0);
        box.setText(typed.providerBox(face == null ? "" : face.provider));
        box.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {
            }

            @Override
            public void onTextChanged(CharSequence c, int a, int b, int d) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                typed.providerTyped(e.toString());
            }
        });
        entry.addView(box, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f));
        entry.addView(Ui.button(this, "Save and use", true, new Runnable() {
            @Override
            public void run() {
                useProvider(box.getText().toString());
            }
        }), Ui.wrap(this, true));
        paneBox.addView(entry, Ui.below(this, -1));
        TextView label = Ui.text(this, "Saved names", false, true);
        paneBox.addView(label, Ui.below(this, -1));
        ChoiceRow names = new ChoiceRow(this);
        for (final String name : prefs.providers()) {
            LinearLayout item = Ui.row(this);
            item.setBackground(Ui.edged(this, Theme.pageBg));
            TextView use = Ui.button(this, name, false, new Runnable() {
                @Override
                public void run() {
                    useProvider(name);
                }
            });
            use.setBackground(null);
            use.setMinWidth(0);
            use.setPadding(Ui.dp(this, Theme.SPACE_M_DP), 0, Ui.dp(this, Theme.SPACE_XS_DP), 0);
            if (face != null && ChargeSessions.sameProvider(name, face.provider)) {
                use.setTextColor(Theme.accent);
            }
            item.addView(use, Ui.wrap(this, false));
            TextView remove = Ui.button(this, "\u00d7", false, new Runnable() {
                @Override
                public void run() {
                    prefs.removeProvider(name);
                    showPane();
                }
            });
            remove.setBackground(null);
            remove.setMinWidth(0);
            remove.setTextColor(Theme.pageMuted);
            remove.setPadding(Ui.dp(this, Theme.SPACE_XS_DP), 0, Ui.dp(this, Theme.SPACE_M_DP), 0);
            item.addView(remove, Ui.wrap(this, false));
            names.addView(item);
        }
        paneBox.addView(names, Ui.below(this, -1));
    }

    /** Uses a provider for the charge on show and saves the name for next time; empty text clears the charge's provider (T18). */
    private void useProvider(String text) {
        if (shown == null) {
            return;
        }
        String name = prefs.useProvider(text);
        long start = shown.start;
        status.pending().setProvider(start, name);
        for (ChargeLog.Summary s : log.summaries()) {
            if (s.start == start) {
                s.provider = name;
                log.record(s);
            }
        }
        typed.providerSaved();
        pane = PANE_NONE;
        showPane();
        refresh();
    }

    /** The explanations behind an "i" (cp-info): this charge's figures with what they mean, in two columns, over the chart. */
    private void infoPane() {
        paneCapacity = todayCapacity();
        paneHead("What these figures mean");
        LinearLayout cols = Ui.row(this);
        LinearLayout[] col = {Ui.column(this), Ui.column(this)};
        List<ChargeFace.Note> notes = face == null ? new ArrayList<ChargeFace.Note>() : face.notes;
        for (int i = 0; i < notes.size(); i++) {
            ChargeFace.Note n = notes.get(i);
            LinearLayout item = Ui.column(this);
            TextView title = Ui.text(this, n.title, true, false);
            title.setTextSize(Theme.CHARGE_HEAD_SP);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            item.addView(title, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
            SpannableString text = new SpannableString((n.value.isEmpty() ? "" : n.value + " ") + n.text);
            text.setSpan(new ForegroundColorSpan(Theme.pageMuted), n.value.length(), text.length(), Theme.SPAN_EXCLUSIVE);
            TextView body = Ui.text(this, "", false, false);
            body.setText(text);
            item.addView(body, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
            LinearLayout.LayoutParams at = Ui.below(this, -1);
            col[i % 2].addView(item, at);
        }
        cols.addView(col[0], Ui.weighted(this, 1, false, Theme.WINDOW_WRAP));
        LinearLayout.LayoutParams two = Ui.weighted(this, 1, true, Theme.WINDOW_WRAP);
        two.gravity = Theme.GRAVITY_TOP;
        cols.addView(col[1], two);
        paneBox.addView(cols, Ui.below(this, -1));
    }

    /** Save: the charger's kWh into the stored charge, as typed; a refused text says why and saves nothing. */
    private void saveCharger() {
        if (shown == null || face == null || face.live) {
            return;
        }
        ChargeLog.Summary base = null;
        for (ChargeLog.Summary s : log.summaries()) {
            if (s.start == shown.start) {
                base = s;
            }
        }
        if (base == null) {
            side.say("No charge to add figures to yet.");
            return;
        }
        String a = Double.isNaN(shown.startPct) ? "" : ChargeText.number(shown.startPct);
        String b = Double.isNaN(shown.endPct) ? "" : ChargeText.number(shown.endPct);
        String note = ChargeSessions.apply(log, base, a, b, side.chargerBox().getText().toString());
        if (note.isEmpty()) {
            status.pending().clear(base.start);
            typed.chargerSaved();
        }
        side.say(note.isEmpty() ? "Saved" : note);
        refresh();
    }

    /* ------------------------------------------------------------------ history */

    /** The start of the charge that is running now, or 0: History never archives or deletes it. */
    private long liveStart() {
        ChargeLog.Trace t = ChargeSessions.live(log, status.cache(), status.dir(), System.currentTimeMillis());
        return t == null ? 0 : t.start;
    }

    /** History and the archive list ask the page for what they cannot do themselves. */
    private final ChargeHistoryPage.Host historyHost = new ChargeHistoryPage.Host() {
        @Override
        public void open(long start) {
            hist.reset();
            pane = PANE_NONE;
            selected = start;
            tab = THIS;
            build();
        }

        @Override
        public void share(ChargeLog.Summary s, List<ChargeMath.Pt> points) {
            showShareQr(s, points == null ? new ArrayList<ChargeMath.Pt>() : points);
        }

        @Override
        public void rebuild() {
            build();
        }

        @Override
        public long liveStart() {
            return ChargeActivity.this.liveStart();
        }
    };

    /* ------------------------------------------------------------------ the screen's life */

    private boolean builtMetricsDiffer() {
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        return MetricsLog.scaleDiffers(builtDensity, builtFont, m.density, getResources().getConfiguration().fontScale);
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration config) {
        super.onConfigurationChanged(config);
        RailWindow.restoreDensity(getResources(), createDensity, createDensityDpi);
        applyTheme();
        build();
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus && builtMetricsDiffer()) {
            build();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        AppStart.started();
    }

    @Override
    protected void onResume() {
        super.onResume();
        AppStart.resumed(this, null);
        inFront = true;
        boolean repaint = appearanceDiffers();
        if (repaint) {
            applyTheme();
        }
        if (repaint || builtMetricsDiffer() || tab == HISTORY && Double.compare(builtCapacity, todayCapacity()) != 0) {
            build();
        } else if (tab == THIS && side != null) {
            snapNext = true;
            refresh();
            if (ChargeShow.paneStale(pane == PANE_INFO, paneCapacity, todayCapacity())) {
                showPane();   // after the refresh: the notes were worked out with the size in use now
            }
        }
        if (tab == HISTORY) {
            hist.resume();
        }
        ticker.start();
    }

    @Override
    protected void onPause() {
        // Nothing runs behind the page (T8, attack 39), and an end that happens while it is paused plays no glow when it comes back (attack 35)
        inFront = false;
        hist.stop();
        shownLiveStart = 0;
        frames.stop();
        ticker.stop();
        super.onPause();
    }

    /** Back closes a pane over the chart first, then the archive list; with none open it leaves the face. */
    @Override
    public void onBackPressed() {
        if (pane != PANE_NONE) {
            pane = PANE_NONE;
            showPane();
        } else if (!(tab == HISTORY && hist.closeArchive())) {
            finish();
        }
    }

    @Override
    protected void onStop() {
        AppStart.stopped(this);
        super.onStop();
    }
}
