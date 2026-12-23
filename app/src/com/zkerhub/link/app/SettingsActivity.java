package com.zkerhub.link.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.hardware.display.DisplayManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Display;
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
 * Settings (DECISIONS S64, S65, S83, S124 idea 16, settings-structure SS1 to SS4): Back at the top left and the five features as tabs (Speed limit,
 * Power bar, Turn signals, Display, App), then three columns as in the approved mockup: a column of the open feature's pages (Speed limit: Sources,
 * Over-limit, Sign, Edge, Chime, HUD; Power bar: Look, Screen, HUD; Display: HUD, Layout, Rail, Quick button; each with an outline icon) with Guided
 * setup pinned under the Speed limit's, the rows of the page that is open, and the live preview column with the look's sign, "▶ Preview 5 s" and
 * "Reset section". A row that depends on a switch or a choice is hidden until it applies (SS4). Every change is stored at
 * once and reaches a running drive within a second, so there is no Park lock. A change updates the rows where they stand: the page is
 * made again only when day or night changes (the activity recreates itself, S89a, and gets its page and scroll position back), so a
 * tap never throws the page back to the top.
 * It opens from the Speed Limit screen and from the rail's Settings button, as one instance. The colours are the Zker Hub brand
 * tokens in day or night, following the Theme setting.
 */
public final class SettingsActivity extends Activity implements UiSize.Sized {
    private static final String STATE = "page and scroll";
    /** The open feature across a recreate (idea 16). */
    private static final String STATE_FEATURE = "feature";
    /** The setup's saved state across a recreate: open (1 or 0), first start (1 or 0) and the step. */
    private static final String STATE_WIZARD = "guided setup state";
    /** The Sprint safety notice across a recreate (SP45 O3): open (1 or 0) and asking (1 or 0). */
    private static final String STATE_NOTICE = "sprint notice state";

    private AppPrefs prefs;
    private ChimePlayer player;
    private Widgets widgets;
    private HudPage hud;
    private TurnSignalsPage turn;
    private BsmPage bsm;
    private CameraPage cam;
    private MapsPage maps;
    private LayoutPage layout;
    private VisualPage visual;
    /** The first column of the settings; the second one is beside it only when the first would scroll (S122b). */
    private LinearLayout content;
    private TextView windowLine;
    /** The notification readout of About in developer mode, and its 2 s refresh (N1); both end when About is left. */
    private TextView notifLine;
    /** About's Background rows: the charging tracker, the drive and the probe's watch, ticking while About is shown (charge-tracker E4). */
    private ChargeAbout chargeAbout;
    private UpdateCard updateCard;
    private Anim.Every notifWatch;
    private LinearLayout second;
    /** The rows above both columns: the page's leading Now line or note, outside the split (designer-20 F4). */
    private LinearLayout lead;
    /** The taps on the About version line (S140); a count restarts when About is left (S152 O6). */
    private final DevMode devMode = new DevMode();
    private String devHint = "";
    private TextView devHintView;
    private boolean refreshing;
    /** The driver screen test (DD3): one owner for the whole visit, so About rebuilding its rows never makes a second window. */
    private DriverScreenTest driver;
    private boolean whatsNewShown;
    /** The Sprint safety notice is in front of the page: asking before an Arm, or read again from the page's button (SP43, SP45 O3). */
    private boolean noticeShown;
    private boolean noticeAsk;
    private int noticeScroll;
    /** The Sprint page's unit chips: page state, never stored; it opens at the stored measure's unit. */
    private int sprintUnit;
    /** What Arm last answered, drawn under the Arm buttons; the line it is drawn in is made with the page. */
    private String sprintNote = "";
    private TextView sprintLine;
    private boolean windowFocused;
    private ScrollView scroll;
    private ScrollView previewBox;
    /** The Power bar page's own preview in the same column (hud-edge-glow D6): the sign's box is hidden on that page, this one on the others. */
    private LinearLayout signPreview;
    private LinearLayout powerPreviewBox;
    private PowerPreview powerPreview;
    /** The developer readout of the regeneration estimate under the Power bar preview (power-bar D27a): told by the power feed's own poll, no timer of its own. */
    private TextView regenLine;
    private final RegenReadout.Listener regenListener = new RegenReadout.Listener() {
        @Override
        public void onReadout(String line) {
            if (regenLine != null) {
                regenLine.setText(line);
            }
        }
    };
    private FloatPreview floatTile;
    /** Draws the centre-screen tile from the stored place; the Screen page watches it, so no refresher outlives the page. */
    private Runnable floatTileRefresh;
    /** The Sign page's preview rows and the Turn signals page's own, which share the column beside the settings (D12). */
    private LinearLayout signBox;
    /** The body row the menu, the page and the preview sit in, and the column the page's two columns and a preview under them sit in. */
    private LinearLayout body;
    private LinearLayout pane;
    /** The page column's place in the body: its left gap goes when the feature has no side menu (A3). */
    private LinearLayout.LayoutParams paneAt;
    /** Whether the preview is in the column under the settings and not in the body beside them. */
    private boolean previewUnder;
    /** Whether each view of the page continues the group of the one before it, so the split never parts them. */
    private final List<Boolean> joins = new ArrayList<>();
    /** The row the page's second column starts at when the page names one (CP38), else -1: the page splits by height. */
    private int rightFrom = -1;
    private final List<View> navItems = new ArrayList<>();
    private final List<View> navBars = new ArrayList<>();
    private final List<TextView> navButtons = new ArrayList<>();
    private final List<NavIcon> navIcons = new ArrayList<>();
    private TextView resetSection;
    private int page;
    /** The open feature (idea 16): the side menu lists its pages; the tabs in the top bar change it. */
    private int feature;
    /** The page each feature had open when it was left, so the picker brings it back; -1 for none. */
    private final int[] lastPage = new int[SettingsPages.FEATURES.length];
    /** The feature tabs of the top bar, in the order of {@link SettingsPages#FEATURES}. */
    private final List<TextView> featureTabs = new ArrayList<>();
    private TabLine tabLine;
    private FrameLayout window;
    private LinearLayout navBox;
    private ScrollView navScroll;
    private boolean night;
    /** One recreate for one change of day or night (S89a). */
    private final Recreate again = new Recreate();
    /** The UI size this screen was made at, read once in onCreate (U21a 8); a stored change is a recreate. */
    private int sizeNow;
    /** A recreate for a size change is on its way: it reopens at the top of the App page, or the page a newer intent named (U21a 5, 7). */
    private boolean sizeRecreating;
    private int pendingPage = -1;
    private FrameLayout header;
    private TextView title;
    private boolean headerNarrow;
    /** The menu rows' pitch in dp: from the measured body, the touch target until the body is laid out. */
    private int pitchDp;
    private WizardPage wizard;
    private boolean wizardOn;
    private boolean wizardFirst;
    private double[] wizardKept;
    private int settingsScroll;
    /** The window size in dp the open page was last shaped for (F5h): a config change that leaves it alone does not reflow. */
    private int shapedW = -1;
    private int shapedH = -1;
    /** The density and font scale the screen was built with (DN2): a change of either builds it again, as a change of size reflows it. */
    private float createDensity;
    private int createDensityDpi;
    private float builtDensity;
    private float builtFont;
    private boolean metricsPosted;
    private boolean hudShown;
    private boolean turnShown;
    private boolean bsmShown;
    private boolean camShown;
    private boolean mapsShown;
    private boolean layoutShown;
    private boolean visualShown;
    /** Held in a field: the preferences keep only a weak reference to a listener (K3). */
    private SharedPreferences.OnSharedPreferenceChangeListener changed;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        createDensity = dm.density;
        createDensityDpi = dm.densityDpi;
        logMetrics("create");
        prefs = new AppPrefs(this);
        sizeNow = prefs.uiSize();
        widgets = new Widgets(this, prefs);
        player = new ChimePlayer(this);
        hud = new HudPage(this, prefs, widgets, layoutOpener());
        turn = new TurnSignalsPage(this, prefs, widgets, layoutOpener());
        bsm = new BsmPage(this, prefs, widgets);
        cam = new CameraPage(this, prefs, widgets, player);
        maps = new MapsPage(this, prefs);
        layout = new LayoutPage(this, prefs, widgets);
        visual = new VisualPage(this, prefs, widgets);
        applyTheme();
        double[] kept = saved == null ? null : saved.getDoubleArray(STATE);
        page = kept == null ? prefs.settingsPage() : Recreate.page(kept, SettingsPages.NAMES.length);
        // The floating power bar's Settings button names the page to open (power-float-controls C1a); a recreate keeps its own page
        int named = saved == null ? PowerControls.pageOf(getIntent().getStringExtra(PowerControls.EXTRA_PAGE)) : -1;
        if (named >= 0) {
            page = named;
        }
        int keptFeature = Recreate.featureOf(saved == null ? null : saved.getDoubleArray(STATE_FEATURE), SettingsPages.FEATURES.length);
        // The feature that was open comes back with its page; one that does not own the page (a damaged state) gives way to the page's own
        feature = SettingsPages.openFeature(keptFeature, page);
        java.util.Arrays.fill(lastPage, -1);
        double[] guided = saved == null ? null : saved.getDoubleArray(STATE_WIZARD);
        if (Recreate.wizardOn(guided)) {
            wizardOn = true;
            wizardFirst = Recreate.wizardFirst(guided);
            wizardKept = guided;
            settingsScroll = Recreate.wizardSettingsScroll(guided);
        } else if (saved == null && prefs.takeWizardRequest()) {
            wizardOn = true;
            wizardFirst = true;
            wizardKept = null;
        }
        if (wizardOn) {
            buildWizard();
        } else {
            build();
            restoreScroll(Recreate.scrollY(kept));
        }
        // The Sprint safety notice that was open comes back as it was, asking or not; nothing is stored on the way (SP45 O3)
        double[] notice = saved == null ? null : saved.getDoubleArray(STATE_NOTICE);
        if (!wizardOn && notice != null && notice.length == 2 && notice[0] > 0 && page == SettingsPages.SPRINT) {
            noticeScroll = Recreate.scrollY(kept);
            showNotice(notice[1] > 0);
        }
        changed = new SharedPreferences.OnSharedPreferenceChangeListener() {
            @Override
            public void onSharedPreferenceChanged(SharedPreferences p, String key) {
                onStoredChange();
            }
        };
    }

    private Options options() {
        return prefs.options();
    }

    /**
     * The UI size the views made now are made at (U21a 6): the stored one on the Settings frame and its pages, and the unscaled size on the guided setup
     * and What's new, which are not scaled (U21a 2). Read by {@link Ui#sizeIndex} from every view this screen makes; the density and the configuration are not touched.
     */
    @Override
    public int sizeIndex() {
        return wizardOn || whatsNewShown || noticeShown ? Theme.UI_SIZE_FRAME : sizeNow;
    }

    private boolean wantNight(Options o) {
        return Theme.nightFor(o.theme, getResources().getConfiguration().uiMode);
    }

    /**
     * Settings is already open when the floating power bar's Settings button asks for a page: that page opens, over the setup or What's new if one is
     * showing, with its feature's menu (a page of another feature than the open one needs the menu made again, refuter-02 row 4). A name that is no
     * page changes nothing.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        int named = PowerControls.pageOf(intent.getStringExtra(PowerControls.EXTRA_PAGE));
        if (named < 0) {
            return;
        }
        if (sizeRecreating) {
            // The screen is about to be made again at the new size: the newest page asked for is the one it opens (U21a 7)
            pendingPage = named;
            return;
        }
        if (wizardOn) {
            endWizard();
        }
        if (whatsNewShown) {
            closeWhatsNew();
        }
        if (noticeShown) {
            closeNotice();
        }
        goTo(named);
    }

    /** Opens a page of any feature: the feature's menu is made again when it is not the open one's, then the page opens. */
    private void goTo(int target) {
        int f = SettingsPages.featureOf(target);
        if (f != feature) {
            lastPage[feature] = page;
            feature = f;
        }
        navBox.removeAllViews();
        navBox.addView(navColumn(), navAt());
        open(target);
        showFeature();
    }

    /** What a HUD page's "Adjust on the HUD Layout" button runs: Display > Layout opens (the item and mode are handed over in {@link LayoutPick}). */
    private Runnable layoutOpener() {
        return new Runnable() {
            @Override
            public void run() {
                goTo(SettingsPages.LAYOUT);
            }
        };
    }

    private void applyTheme() {
        Options o = options();
        night = wantNight(o);
        Theme.apply(night, o.opacity);
        Theme.glowPct = prefs.glowStrength();
    }

    /**
     * A stored value changed (here, or by a drag of the rail). The rows show the new values where they stand; only a change of day
     * or night builds the screen again, because every colour is set when a view is made.
     */
    private void onStoredChange() {
        if (updateCard != null) {
            // The test builds switch, or developer mode, drops what the card found (R11)
            updateCard.sync();
        }
        if (!wizardOn && prefs.takeWizardRequest()) {
            // The Speed Limit screen opened this one for the first start while an instance was already there
            wizardOn = true;
            wizardFirst = true;
            wizardKept = null;
            // What's new may be open here; the setup takes its place, so Back after the setup leaves as usual
            whatsNewShown = false;
            stopNotifTick();
            buildWizard();
        }
        if (SettingsPages.rebuilds(wantNight(options()), night) || prefs.uiSize() != sizeNow) {
            // The car's top panel reads the window's appearance when the window is made, so the screen is made again (S89a); every size is read when a view is
            // made, so a change of the UI size makes it again too, at the top of the App page (U21a 5). One guard for both, so both together recreate once
            // A size tap that arrives while a day or night recreate is already pending still reopens at the top
            sizeRecreating |= prefs.uiSize() != sizeNow;
            if (again.once(wantNight(options()), night, prefs.uiSize(), sizeNow)) {
                recreate();
            }
        } else if (wizardOn) {
            widgets.refreshAll();
            if (wizard != null) {
                wizard.refresh();
            }
        } else {
            widgets.refreshAll();
            regenLineShow();
            if (hudShown) {
                hud.refresh();
            }
            if (turnShown) {
                turn.refresh();
            }
            if (bsmShown) {
                bsm.refresh();
            }
            if (camShown) {
                cam.refresh();
            }
            if (mapsShown) {
                maps.refresh();
            }
            if (layoutShown) {
                layout.refresh();
            }
            if (visualShown) {
                visual.refresh();
            } else {
                visual.showTiles();
            }
            if (PageFrame.isPower(page)) {
                powerPreview.form(page == SettingsPages.POWER_SCREEN);
                powerPreview.show(prefs.hudStored());
            }
            checkMetrics();
        }
    }

    /** The page scrolled to where it was before a recreate. */
    private void restoreScroll(final int y) {
        scroll.post(new Runnable() {
            @Override
            public void run() {
                scroll.setScrollY(y);
            }
        });
    }

    /** The whole screen for the Theme of the moment. */
    private void build() {
        RailWindow.paintBars(this);
        builtDensity = getResources().getDisplayMetrics().density;
        builtFont = getResources().getConfiguration().fontScale;
        LinearLayout root = Ui.column(this);
        int pad = Ui.dp(this, UiSize.padDp(sizeIndex()));
        root.setPadding(pad, pad, pad, pad);
        pitchDp = UiSize.touchDp(sizeIndex());
        headerNarrow = false;

        LinearLayout top = Ui.row(this);
        top.addView(Ui.button(this, "‹ Back", false, new Runnable() {
            @Override
            public void run() {
                finish();
            }
        }));
        // The bare Z, no tile (LG5): 115 % of the title's cap height, in the top bar pair
        top.addView(Ui.bareLogo(this, Ui.logoBarePx(this)), Ui.bareAt(this, Ui.logoBarePx(this)));
        View logo = top.getChildAt(top.getChildCount() - 1);
        title = Ui.title(this, "Settings");
        title.setPadding(Ui.dpk(this, Theme.TARGET_GAP_DP), 0, 0, 0);
        top.addView(title);
        // The five features as tabs (idea 16, SS2): the open one is marked, and a tab opens its feature at the page it had open
        featureTabs.clear();
        for (int f = 0; f < SettingsPages.FEATURES.length; f++) {
            final int which = f;
            TextView tab = Ui.featureTab(this, SettingsPages.FEATURES[f].name, new Runnable() {
                @Override
                public void run() {
                    pick(which);
                }
            });
            featureTabs.add(tab);
            // The tabs hang from the top of the row
            LinearLayout.LayoutParams tabAt = Ui.wrap(this, true);
            tabAt.gravity = Theme.GRAVITY_TOP;
            top.addView(tab, tabAt);
        }
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1));
        // The Reset button sits in the top bar, where it is in reach from every page (the round 3 mockup)
        resetSection = Ui.button(this, "Reset section", false, new Runnable() {
            @Override
            public void run() {
                resetSection();
            }
        });
        top.addView(resetSection);
        // One line under the tabs, broken only under the open one (U22, 7 Dec list c): the open tab's own gradient flows into the page
        header = new FrameLayout(this);
        header.addView(top, new FrameLayout.LayoutParams(-1, Ui.dp(this, UiSize.tabHeightDp(sizeIndex()))));
        tabLine = new TabLine(this, featureTabs, logo, resetSection);
        header.addView(tabLine, new FrameLayout.LayoutParams(-1, Ui.dp(this, UiSize.tabHeightDp(sizeIndex()))));
        header.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                fitHeader();
                tabLine.invalidate();
            }
        });
        root.addView(header);

        int gutter = Ui.dp(this, UiSize.navGutterDp(sizeIndex()));
        body = Ui.row(this);
        body.setGravity(Theme.GRAVITY_TOP);
        // The menu's rows take the pitch the body's measured height gives, and again whenever the body is resized (designer-20 "Menu pitch formula", O7)
        body.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                followPitch();
            }
        });
        navBox = Ui.column(this);
        navBox.addView(navColumn(), navAt());
        LinearLayout.LayoutParams menuAt = new LinearLayout.LayoutParams(Ui.dp(this, PageFrame.navWidthDp(windowDp(), fontPct(), sizeIndex())), -1);
        body.addView(navBox, menuAt);
        scroll = new ScrollView(this);
        // No view inside takes the focus, so a button that goes away cannot hand it to another and scroll the page to it
        scroll.setDescendantFocusability(Theme.FOCUS_BLOCK_DESCENDANTS);
        // A page that still scrolls shows where it is cut (S122b)
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(Ui.dp(this, Theme.PAGE_FADE_DP));
        content = Ui.column(this);
        second = Ui.column(this);
        LinearLayout columns = Ui.row(this);
        columns.setGravity(Theme.GRAVITY_TOP);
        columns.addView(content);
        columns.addView(second);
        lead = Ui.column(this);
        pane = Ui.column(this);
        pane.addView(lead);
        pane.addView(columns);
        scroll.addView(pane);
        paneAt = new LinearLayout.LayoutParams(0, -1, 1);
        paneAt.leftMargin = gutter;
        body.addView(scroll, paneAt);
        previewBox = previewColumn();
        previewUnder = false;
        body.addView(previewBox, new LinearLayout.LayoutParams(0, -1));
        root.addView(body, Ui.bodyAt(this));
        // The Undo pill floats over the page at the bottom centre, so the page never reflows when it shows (S113)
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Theme.pageBg);
        // The faint mark sits in the window itself, behind the page: it is fixed, so it never scrolls (S118, S184)
        frame.addView(Ui.faint(this), new FrameLayout.LayoutParams(-1, -1));
        frame.addView(root, new FrameLayout.LayoutParams(-1, -1));
        frame.addView(widgets.undoBar(), Ui.pillParams(this));
        window = frame;
        widgets.onShowHide(new Runnable() {
            @Override
            public void run() {
                resplit();
            }
        });
        setContentView(frame);
        open(page);
        showFeature();
    }

    /** The guided setup (S135) in place of the pages; its Close and Finish go back to the pages, or end this screen on first start. */
    private void buildWizard() {
        RailWindow.paintBars(this);
        // The page's constructor stores a setting: the screen is not listening to stored changes while it does, and listens again once the page exists (G7).
        // The listener exists from the end of onCreate and is registered while the screen is resumed: a start from a tap or from the listener itself
        // finds it (a start inside onCreate does not, and onResume registers it later).
        WizardStart.run(new WizardStart.Host() {
            @Override
            public void unlisten() {
                prefs.unlisten(changed);
            }

            @Override
            public void make() {
                wizard = new WizardPage(SettingsActivity.this, prefs, widgets, player, wizardFirst, wizardKept, new WizardPage.Host() {
                    @Override
                    public void leave(boolean finished) {
                        if (WizardModel.endsScreen(wizardFirst)) {
                            finish();
                        } else {
                            endWizard();
                        }
                    }

                    @Override
                    public void openSettings() {
                        wizardFirst = false;
                        endWizard();
                    }
                });
            }

            @Override
            public void listen() {
                prefs.listen(changed);
            }
        }, changed != null);
        FrameLayout frame = new FrameLayout(this);
        frame.addView(wizard.build(), new FrameLayout.LayoutParams(-1, -1));
        frame.addView(widgets.undoBar(), Ui.pillParams(this));
        setContentView(frame);
    }

    /** From the pin under the page list: the setup opens, and Close comes back to the same page and scroll. */
    private void startWizard() {
        settingsScroll = scroll.getScrollY();
        leaveDriverTest();
        // The setup takes the screen over, as another page opening would: the previews of the page go down
        visual.hide();
        powerPreview.stop();
        visualShown = false;
        if (hudShown) {
            hud.another();
            hudShown = false;
        }
        if (turnShown) {
            turn.stop();
            turnShown = false;
        }
        if (bsmShown) {
            bsm.stop();
            bsmShown = false;
        }
        if (camShown) {
            cam.stop();
            camShown = false;
        }
        if (mapsShown) {
            maps.stop();
            mapsShown = false;
        }
        if (layoutShown) {
            layout.hide();
            layoutShown = false;
        }
        wizardOn = true;
        wizardFirst = false;
        wizardKept = null;
        stopNotifTick();
        buildWizard();
    }

    private void endWizard() {
        wizard.stop();
        wizard.release();
        wizard = null;
        wizardOn = false;
        widgets.clear();
        build();
        restoreScroll(settingsScroll);
    }

    /** The system Back is Not now on the first start and Close from Settings (S150a); on the What's new page it goes back to the list. */
    @Override
    public void onBackPressed() {
        if (wizardOn) {
            wizard.close();
        } else if (whatsNewShown) {
            closeWhatsNew();
        } else if (noticeShown) {
            closeNotice();
        } else {
            super.onBackPressed();
        }
    }

    private boolean builtMetricsDiffer() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        return MetricsLog.scaleDiffers(builtDensity, builtFont, m.density, getResources().getConfiguration().fontScale);
    }

    /** Rebuilds the Settings page at its current scroll if display density or font scale settled to a new value after a day/night recreate. */
    private void checkMetrics() {
        if (!wizardOn && !whatsNewShown && !noticeShown && scroll != null && builtMetricsDiffer()) {
            int y = scroll.getScrollY();
            build();
            restoreScroll(y);
        }
    }

    private void logMetrics(String event) {
        Configuration conf = getResources().getConfiguration();
        MetricsLog.add("Settings", event, getResources().getDisplayMetrics().density, conf.fontScale, windowDp(), windowHeightDp(), conf.uiMode);
    }

    /** The window's width in dp, which follows a split screen (the display's would not). */
    private int windowDp() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        return Math.round(m.widthPixels / m.density);
    }

    /** The window's height in dp. */
    private int windowHeightDp() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        return Math.round(m.heightPixels / m.density);
    }

    /** The text size as a percent of normal. */
    private int fontPct() {
        return Math.round(getResources().getConfiguration().fontScale * Theme.PERCENT);
    }

    /** Sizes the settings column or columns and the preview beside them for the open page (S122b). */
    private void shape(boolean two) {
        shapedW = windowDp();
        shapedH = windowHeightDp();
        boolean preview = PageFrame.hasPreview(page);
        int[] geo = geometry(two);
        int column = Ui.dp(this, geo[PageGeometry.COLUMN]);
        content.setLayoutParams(new LinearLayout.LayoutParams(column, Theme.WINDOW_WRAP));
        pane.setPadding(0, 0, 0, Ui.dp(this, PageFrame.padBottomDp(page)));
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(geo[PageGeometry.COLUMNS] == 2 ? Ui.dp(this, geo[PageGeometry.SECOND_W]) : column, Theme.WINDOW_WRAP);
        at.leftMargin = Ui.dp(this, Theme.COLUMN_GUTTER_DP);
        second.setLayoutParams(at);
        // The lead row spans both columns, and wraps inside the rows' cap (designer-20 F4)
        lead.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, PageFrame.leadWidthDp(page, geo[PageGeometry.SETTINGS], fontPct(), sizeIndex())),
                Theme.WINDOW_WRAP));
        second.setVisibility(geo[PageGeometry.COLUMNS] == 2 ? View.VISIBLE : View.GONE);
        // The menu follows the window too
        int menu = Ui.dp(this, geo[PageGeometry.NAV]);
        LinearLayout.LayoutParams menuAt = new LinearLayout.LayoutParams(menu, -1);
        navBox.setLayoutParams(menuAt);
        // A feature with one page has no menu and no gutter after it (A3)
        boolean hasMenu = SettingsPages.hasMenu(feature);
        navBox.setVisibility(hasMenu ? View.VISIBLE : View.GONE);
        paneAt.leftMargin = hasMenu ? Ui.dp(this, UiSize.navGutterDp(sizeIndex())) : 0;
        scroll.setLayoutParams(paneAt);
        // The preview is beside the settings, or under them when they could not keep their least width beside it (L1)
        boolean under = geo[PageGeometry.UNDER] == 1;
        ViewGroup home = under ? pane : body;
        if (previewUnder != under) {
            ((ViewGroup) ((View) previewBox).getParent()).removeView(previewBox);
            home.addView(previewBox);
            previewUnder = under;
        }
        int previewPx = preview ? Ui.dp(this, geo[PageGeometry.PREVIEW]) : 0;
        LinearLayout.LayoutParams p = under ? Ui.below(this, previewPx) : new LinearLayout.LayoutParams(previewPx, -1);
        p.leftMargin = preview && !under ? Ui.dp(this, Theme.COLUMN_GUTTER_DP) : 0;
        previewBox.setLayoutParams(p);
        previewBox.setVisibility(preview ? View.VISIBLE : View.GONE);
        // The demo belongs to the Power bar page: another page ends it, this page shows its still frame (D6)
        if (PageFrame.isPower(page)) {
            powerPreview.form(page == SettingsPages.POWER_SCREEN);
            powerPreview.show(prefs.hudStored());
        } else {
            powerPreview.stop();
        }
        signPreview.setVisibility(PageFrame.isPower(page) ? View.GONE : View.VISIBLE);
        // Limit change plays on the sign tiles: the Rail page's tile shows the hidden tab instead
        visual.limitVisible(page != SettingsPages.RAIL);
        powerPreviewBox.setVisibility(PageFrame.isPower(page) ? View.VISIBLE : View.GONE);
        floatTile.setVisibility(page == SettingsPages.POWER_SCREEN ? View.VISIBLE : View.GONE);
        regenLineShow();
    }

    /** The readout line shows in developer mode only, while an estimate is chosen; it is told while this window is resumed and silent otherwise. */
    private void regenLineShow() {
        if (regenLine != null) {
            boolean on = prefs.devMode() && prefs.powerLook().regenEst != RegenEstimate.OFF;
            regenLine.setVisibility(on ? View.VISIBLE : View.GONE);
            if (on) {
                RegenReadout.shared().listen(regenListener);
            } else {
                RegenReadout.shared().unlisten(regenListener);
            }
        }
    }

    /** The screen the floating bar lives on, as its window measures it. */
    private PositionTargets.Room floatRoom() {
        return new PositionTargets.Room() {
            @Override
            public int[] area() {
                return RailWindow.freeAreaOf(SettingsActivity.this);
            }

            @Override
            public float density() {
                return getResources().getDisplayMetrics().density;
            }
        };
    }

    /** Speed limit > Sign, last card (sign-roll SR4, SR5): how the number rolls when the limit changes. A tap, also on the chosen one, plays the Preview on the page's tiles. */
    private LinearLayout numberChange() {
        return widgets.choiceAfter("Number change", "How the limit rolls. Through the numbers passes every " + Theme.SIGN_ROLL_STEP_KMH + " km/h on the way, for up to " + Theme.SIGN_ROLL_MAX_MS / Theme.MS_PER_S + " s.", SettingsCodec.SIGN_ROLL,
                new long[] {SignRoll.ONE_STEP, SignRoll.THROUGH}, Theme.SIGN_ROLL_NAMES, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.signRoll();
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        visual.rollSample();
                    }
                });
    }

    /**
     * Speed limit > Sign: the Position card of the sign and its rail on the centre screen (fine-position F11a, F12). It moves what the finger drags, through the same stored
     * place and the same conversion ({@link RailDrag#fine}), so the rail window takes each step as it does a drag.
     */
    private LinearLayout signScreenCard() {
        // One card holds the switch for the sign and rail (U27c) and, set in under it, the sign's rest rows (home-cards HC14); the Position card below it is what this returns
        LinearLayout card = Ui.card(this);
        card.setPadding(Ui.dpk(this, Theme.APP_CARD_PAD_DP), 0, Ui.dpk(this, Theme.APP_CARD_PAD_DP), 0);
        // The rows are plain rows in a card, and the stacking width counts the card's padding and the set-in
        widgets.plainRows(true);
        widgets.panelInset(Ui.dpk(this, Theme.APP_CARD_PAD_DP));
        card.addView(widgets.toggle("Show on the centre screen", "The sign and rail. The Quick button and the HUD stay", SettingsCodec.SL_SCREEN, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.slScreen() ? 1 : 0;
            }
        }));
        // Hide and fade rows of the sign's rest (sign-fade SF4): under the switch, in a group that is hidden, not greyed, while the switch is off; the sliders' sample goes to the tile
        final LinearLayout group = Ui.column(this);
        LinearLayout.LayoutParams in = new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP);
        in.leftMargin = Ui.dp(this, Theme.SIGN_GROUP_INSET_DP);
        card.addView(widgets.dependent(group, new Dependents.Rule() {
            @Override
            public boolean applies() {
                return Applies.screenGroup(prefs.slScreen());
            }
        }), in);
        widgets.panelInset(Ui.dpk(this, Theme.APP_CARD_PAD_DP) + Ui.dp(this, Theme.SIGN_GROUP_INSET_DP));
        SignRestRows.add(widgets, prefs, false, new SignRestRows.Sample() {
            @Override
            public void moved(int pct) {
                visual.sample(pct);
            }
        }, new SignRestRows.Sink() {
            @Override
            public void row(View row, boolean joined) {
                Ui.lineAbove(SettingsActivity.this, (LinearLayout) row);
                group.addView(row);
            }
        });
        widgets.plainRows(false);
        widgets.panelInset(0);
        add(card);
        PositionPad screenPad = screenPad(PositionTargets.ITEM_SIGN, new PositionPad.Source() {
            @Override
            public PositionTarget get() {
                return new PositionTargets.Rail(PositionTargets.store(prefs), floatRoom());
            }
        });
        LinearLayout wide = widgets.wide("Position on the screen", "Where the sign and its rail rest, in pixels of the free area. The rail takes each step as it does a drag.", screenPad.view());
        screenPad.subtitle(Widgets.subOf(wide), "In HUD pixels from the visible area's edges.", "Where the sign and its rail rest, in pixels of the free area. The rail takes each step as it does a drag.");
        return wide;
    }

    /**
     * The position pad of a Screen page, with its HUD / Screen chip, 7 Dec list item e: it opens on the screen item and the switch moves the same item on the HUD,
     * in the mode the HUD shows now, live on the HUD window the card opens while the HUD side is chosen.
     */
    private PositionPad screenPad(final int item, PositionPad.Source screen) {
        HudPosition card = new HudPosition(this, prefs, widgets, new HudPosition.Item() {
            @Override
            public int get() {
                return item;
            }
        }, true, null, new Runnable() {
            @Override
            public void run() {
            }
        }, layoutOpener(), screen, true, "");
        return card.control();
    }

    /** The columns of the open page in this window at this text size (L1), for one column or for two. */
    private int[] geometry(boolean two) {
        return PageGeometry.forPage(page, PageGeometry.of(windowDp(), fontPct(), PageFrame.kindOf(page), SettingsPages.isLook(page), two, SettingsPages.hasMenu(feature), sizeIndex()),
                two, PageFrame.regionDp(windowDp(), fontPct(), SettingsPages.hasMenu(feature), sizeIndex()));
    }

    /**
     * Once the page is laid out in one column: a second column when that column would scroll (S122, S122b). Decided once for each
     * time the page opens, so a row that grows later makes the pane scroll and never changes the columns (S124b case 17).
     */
    private void settle() {
        final int shown = page;
        scroll.post(new Runnable() {
            @Override
            public void run() {
                if (shown == page) {
                    split();
                }
            }
        });
    }

    /**
     * The split of the page into columns: only when the window lets the page have two (L1), and from the heights the rows have at that two-column
     * width, never from their one-column heights (a row that stacks in the narrower column is taller there).
     */
    private void split() {
        // The Power bar HUD page keeps its controls in one column beside the preview (SS12)
        if (PageFrame.singleColumn(page)) {
            return;
        }
        if (PageFrame.fixedSides(page)) {
            placeSides();
            return;
        }
        int n = content.getChildCount();
        int[] two = geometry(true);
        int gap = Ui.dpk(this, Theme.TARGET_GAP_DP);
        // A hidden row is absent for the split (SS4): it has no height, no gap and no group of its own
        boolean[] shown = new boolean[n];
        for (int i = 0; i < n; i++) {
            shown[i] = content.getChildAt(i).getVisibility() != View.GONE;
        }
        int[] column = PageFrame.placeShown(shown, two[PageGeometry.COLUMNS], Ui.dp(this, two[PageGeometry.COLUMN]), new PageFrame.HeightAt() {
            @Override
            public int of(int row, int widthPx) {
                View v = content.getChildAt(row);
                v.measure(View.MeasureSpec.makeMeasureSpec(widthPx, Theme.MEASURE_EXACTLY), View.MeasureSpec.makeMeasureSpec(0, Theme.MEASURE_UNSPECIFIED));
                return v.getMeasuredHeight();
            }
        }, joins, gap, scroll.getHeight());
        column = PageFrame.sides(column, rightFrom, two[PageGeometry.COLUMNS]);
        // The rows were measured at the two-column width outside a layout pass: each measures again at the width it really has (one column, or its own)
        for (int i = 0; i < n; i++) {
            content.getChildAt(i).requestLayout();
        }
        if (n == 0 || column[n - 1] == 0) {
            return;
        }
        toSecond(column);
    }

    /** The rows marked 1 go to the second column, in their order, and the page takes the two columns' shape. */
    private void toSecond(int[] column) {
        for (int i = column.length - 1; i >= 0; i--) {
            if (column[i] == 1) {
                View v = content.getChildAt(i);
                content.removeView(v);
                second.addView(v, 0);
            }
        }
        shape(true);
    }

    /**
     * The columns of a page that names them (R80): the rows from {@code rightFrom} go to the second column when the window allows two, whatever their
     * heights, so it needs no layout first. A second call finds them there already.
     */
    private void placeSides() {
        int n = content.getChildCount();
        if (rightFrom < 0 || n <= rightFrom) {
            return;
        }
        int[] column = PageFrame.sides(new int[n], rightFrom, geometry(true)[PageGeometry.COLUMNS]);
        if (column[n - 1] == 1) {
            toSecond(column);
        }
    }

    /**
     * Rows appeared or went (SS4): the rows of the second column go back to the first, the columns take the geometry again, and the split is decided
     * again from the rows that are shown. The same steps as a change of the window's size, whatever the size.
     */
    private void resplit() {
        if (wizardOn || content == null || scroll == null) {
            return;
        }
        while (second.getChildCount() > 0) {
            View v = second.getChildAt(0);
            second.removeView(v);
            content.addView(v);
        }
        shape(false);
        // Split here, in the same call: a posted split would let one frame draw the page in one column (D26 fault 1)
        split();
    }

    /**
     * The window's size changed (a split screen, a resized window): the page is shaped again for it. The rows of the second column go back
     * to the first, the columns take the new geometry, and the split is decided again once the page has been laid out at its new size (L1).
     */
    private void reflow() {
        PageReflow.runIfResized(new PageReflow.Host() {
            @Override
            public void rowsToFirst() {
                while (second.getChildCount() > 0) {
                    View v = second.getChildAt(0);
                    second.removeView(v);
                    content.addView(v);
                }
            }

            @Override
            public void shape() {
                SettingsActivity.this.shape(false);
                // Named columns go back in this same call, so no frame draws such a page in one column (R80)
                if (PageFrame.fixedSides(page)) {
                    placeSides();
                }
            }

            @Override
            public void splitAfterLayout() {
                final int shown = page;
                ((View) scroll).requestLayout();
                // The page is laid out at its new size within a frame or two (the frame loop is the Look page's, not this screen's); the split reads its height from that layout
                Anim.after(Theme.Timing.BUTTON_PRESS, new Runnable() {
                    @Override
                    public void run() {
                        if (shown == page && !wizardOn) {
                            split();
                        }
                    }
                });
            }

            @Override
            public void menuInView() {
                if (navScroll != null) {
                    Ui.keepInView(navScroll, navItems.get(page), Ui.dp(SettingsActivity.this, Theme.PAGE_FADE_DP));
                }
            }
        }, shapedW, shapedH, windowDp(), windowHeightDp());
    }

    /**
     * The menu of the open feature (idea 16): an outline icon and a left-aligned name on each item; the open page has a raised fill and a
     * bar at the edge. Every page has its item, so the lists keep the page numbers, but only the open feature's pages are in the list; it
     * scrolls with a fade where it is cut (S126k), and Guided setup (Speed limit only) is pinned under it. App is a tab of the top bar (SS2).
     */
    private LinearLayout navColumn() {
        LinearLayout nav = Ui.column(this);
        LinearLayout list = Ui.column(this);
        navButtons.clear();
        navIcons.clear();
        navItems.clear();
        navBars.clear();
        for (int i = 0; i < SettingsPages.NAMES.length; i++) {
            final int p = i;
            final TextView button = new TextView(this);
            button.setText(SettingsPages.NAMES[i]);
            button.setTextSize(Ui.spk(this, Theme.TEXT_PRIMARY_SP));
            button.setGravity(Theme.GRAVITY_LEFT_CENTER);
            button.setMinHeight(Ui.dp(this, UiSize.touchDp(sizeIndex())));
            button.setPadding(Ui.dpk(this, Theme.NAV_LABEL_X_DP), 0, Ui.dpk(this, Theme.BUTTON_PAD_DP), 0);
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    open(p);
                }
            });
            button.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent e) {
                    int a = e.getActionMasked();
                    if (a == MotionEvent.ACTION_DOWN) {
                        button.setBackground(Ui.insetBox(SettingsActivity.this, Theme.line, navFillInset()));
                    } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                        markNav(p, p == page);
                    }
                    return false;
                }
            });
            NavIcon mark = new NavIcon(this, i);
            View bar = new View(this);
            FrameLayout item = new FrameLayout(this);
            // The button is the whole row (the touch target); its fill is drawn inset to the open item's fill height (designer-20 F7)
            item.addView(button, new FrameLayout.LayoutParams(-1, -1));
            FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP, Theme.GRAVITY_LEFT_CENTER);
            at.leftMargin = Ui.dpk(this, Theme.NAV_ICON_X_DP);
            item.addView(mark, at);
            item.addView(bar, new FrameLayout.LayoutParams(Ui.dp(this, Theme.NAV_INDICATOR_W_DP), Ui.dpk(this, Theme.NAV_INDICATOR_H_DP),
                    Theme.GRAVITY_LEFT_CENTER));
            navButtons.add(button);
            navIcons.add(mark);
            navItems.add(item);
            navBars.add(bar);
        }
        // The open feature's pages in the registry's order, which is not always the page numbers' (a page need not sit where its number does)
        for (int p : SettingsPages.FEATURES[feature].pages) {
            list.addView(navItems.get(p), navRowAt());
        }
        navScroll = Ui.fadedScroll(this);
        navScroll.setDescendantFocusability(Theme.FOCUS_BLOCK_DESCENDANTS);
        navScroll.setVerticalFadingEdgeEnabled(true);
        navScroll.setFadingEdgeLength(Ui.dp(this, Theme.PAGE_FADE_DP));
        navScroll.addView(list);
        markAllNav();
        nav.addView(navScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        if (feature == SettingsPages.FEATURE_SPEED) {
            nav.addView(Ui.divider(this), Ui.dividerAt(this));
            nav.addView(Ui.button(this, "Map editor", false, new Runnable() {
                @Override
                public void run() {
                    startActivity(new Intent(SettingsActivity.this, CorrectionsActivity.class));
                }
            }), Ui.below(this, -1));
            nav.addView(Ui.button(this, "Guided setup", false, new Runnable() {
                @Override
                public void run() {
                    startWizard();
                }
            }), Ui.below(this, -1));
        }
        return nav;
    }

    /** The open page's item is raised, bold and has the accent bar; the others have no fill. The ink stays the page ink (4.5:1 on both). */
    private void markNav(int i, boolean on) {
        final TextView b = navButtons.get(i);
        final NavIcon icon = navIcons.get(i);
        final View bar = navBars.get(i);
        PageFrame.paintNav(new PageFrame.NavPaint() {
            @Override
            public void ink(int colour) {
                b.setTextColor(colour);
                icon.colour(colour);
            }

            @Override
            public void fill(int colour) {
                b.setBackground(Ui.insetBox(SettingsActivity.this, colour, navFillInset()));
            }

            @Override
            public void bold(boolean heavy) {
                b.setTypeface(heavy ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            }

            @Override
            public void bar(int colour, boolean shown) {
                bar.setBackground(Ui.box(SettingsActivity.this, colour));
                bar.setVisibility(shown ? View.VISIBLE : View.INVISIBLE);
            }
        }, on);
    }

    /** The live preview column (S83), on the pages that have one: the sign as the look would show it and the 5 s preview. */
    private ScrollView previewColumn() {
        ScrollView column = new ScrollView(this);
        column.setDescendantFocusability(Theme.FOCUS_BLOCK_DESCENDANTS);
        LinearLayout box = Ui.column(this);
        box.addView(Ui.text(this, "Live preview", false, true), Ui.previewTop(this));
        int height = Ui.dp(this, Theme.PREVIEW_COL_TILE_DP);
        PreviewTile screenTile = new PreviewTile(this, false);
        PreviewTile hudTile = new PreviewTile(this, true);
        box.addView(screenTile, Ui.tile(this, height));
        box.addView(hudTile, Ui.tile(this, height));
        final TextView preview = Ui.button(this, Ui.previewLabel(prefs.previewSeconds()), true, new Runnable() {
            @Override
            public void run() {
                visual.togglePreview();
            }
        });
        box.addView(preview, Ui.below(this, -1));
        // The Limit change Preview (7 Dec list h): the limit steps up and down on the tiles, in the roll and fade as set
        final TextView limit = Ui.button(this, "▶ Limit change", false, new Runnable() {
            @Override
            public void run() {
                visual.limitChange();
            }
        });
        box.addView(limit, Ui.below(this, -1));
        TextView limitNote = Ui.quiet(this);
        box.addView(limitNote, Ui.below(this, Theme.WINDOW_WRAP));
        visual.limitControls(limit, limitNote);
        // The length is named above its slider, with its value live (D-A, the "Preview length" label)
        final TextView lengthLabel = Ui.text(this, "", false, true);
        Ui.defaultLine(lengthLabel, Ui.previewLengthLines(prefs.previewSeconds()));
        box.addView(lengthLabel, Ui.below(this, Theme.WINDOW_WRAP));
        box.addView(widgets.sliderBare("Preview length", Theme.PREVIEW_LEN_MIN_S, Theme.PREVIEW_LEN_MAX_S, Theme.PREVIEW_LEN_STEP_S, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.previewSeconds();
            }
        }, new String[] {SettingsCodec.PREVIEW_SECONDS}, new Widgets.Apply() {
            @Override
            public void to(long value) {
                prefs.putNumber(SettingsCodec.PREVIEW_SECONDS, value);
                visual.showTiles();
            }
        }, Widgets.fixed(Theme.PREVIEW_LEN_DEFAULT_S)), Ui.below(this, -1));
        // The switch for the HUD part of the Preview sits under the length slider; visual hides it, with no gap, when no HUD display is found (S144c)
        LinearLayout alsoHud = widgets.toggle("Also on HUD", "", SettingsCodec.HUD_PREVIEW, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.hudPreview() ? 1 : 0;
            }
        }, true);
        box.addView(alsoHud, Ui.below(this, -1));
        // An Undo or a Reset all puts the number in the button label too
        widgets.pin(new Runnable() {
            @Override
            public void run() {
                Ui.defaultLine(lengthLabel, Ui.previewLengthLines(prefs.previewSeconds()));
                visual.showTiles();
            }
        });
        signPreview = box;
        powerPreviewBox = powerPreviewBox();
        LinearLayout both = Ui.column(this);
        both.addView(box);
        both.addView(powerPreviewBox);
        signBox = both;
        column.addView(both);
        visual.attach(screenTile, hudTile, preview, alsoHud);
        return column;
    }

    /** The Power bar page's preview column (D6, D6a): the look on the HUD as drawn, the Preview button that plays the demo, and the Also on HUD switch of the Sign page. */
    private LinearLayout powerPreviewBox() {
        LinearLayout box = Ui.column(this);
        box.addView(Ui.text(this, "Live preview", false, true), Ui.previewTop(this));
        powerPreview = new PowerPreview(this);
        box.addView(powerPreview, Ui.tile(this, Ui.dp(this, Theme.PREVIEW_COL_TILE_DP)));
        regenLine = Ui.text(this, RegenReadout.shared().line(), false, true);
        regenLine.setVisibility(View.GONE);
        box.addView(regenLine, Ui.below(this, -1));
        // The centre-screen tile (fine-position O6): the Screen page's own live feedback, as the floating bar is hidden while our screens are in front (F3a)
        floatTile = new FloatPreview(this);
        box.addView(floatTile, Ui.tile(this, Ui.dp(this, Theme.PREVIEW_COL_TILE_DP)));
        floatTileRefresh = new Runnable() {
            @Override
            public void run() {
                PositionTargets.Floating f = new PositionTargets.Floating(PositionTargets.store(prefs), floatRoom());
                DisplayMetrics d = getResources().getDisplayMetrics();
                floatTile.show(new int[] {d.widthPixels, d.heightPixels}, f.area(), f.screenBox());
            }
        };
        floatTileRefresh.run();
        final TextView previewBtn = Ui.button(this, Ui.previewLabel((int) (Theme.POWER_DEMO_RUN_MS / Theme.MS_PER_S)), true, new Runnable() {
            @Override
            public void run() {
                if (powerPreview.playing()) {
                    powerPreview.stop();
                } else {
                    powerPreview.play(prefs.hudPreview(), SettingsActivity.this, prefs.hudStored());
                }
            }
        });
        powerPreview.onState(new Runnable() {
            @Override
            public void run() {
                previewBtn.setText(powerPreview.playing() ? "■ Stop" : Ui.previewLabel((int) (Theme.POWER_DEMO_RUN_MS / Theme.MS_PER_S)));
            }
        });
        box.addView(previewBtn, Ui.below(this, -1));
        box.addView(widgets.toggle("Also on HUD", "", SettingsCodec.HUD_PREVIEW, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.hudPreview() ? 1 : 0;
            }
        }, true), Ui.below(this, -1));
        box.setVisibility(View.GONE);
        return box;
    }

    /**
     * Puts the keys of the open page back to their defaults, with the Undo bar; no other page is touched. A key is removed so it takes its default, except a
     * power-bar direction, which is written: a removed one would fall back to the old shared direction (refuter-02 row 9). Undo puts every key back as it
     * was, a removed one removed again.
     */
    private void resetSection() {
        String[] keys = SectionKeys.of(page);
        String[] fields = SectionKeys.fieldsOf(page);
        if (keys.length == 0 && fields.length == 0) {
            return;
        }
        // A look page puts back only the look fields it shows, within the shared look text (S124b 21)
        widgets.changing("Reset section", fields.length == 0 ? keys : Looks.undoKeys(keys));
        prefs.resetKeys(SectionKeys.removedOf(page));
        prefs.writeHud(SectionKeys.defaultWrites(page));
        if (fields.length > 0) {
            prefs.storeLooks(SectionKeys.lookWrites(page, prefs.snapshot()));
        }
        widgets.refreshAll();
        if (hudShown) {
            hud.refresh();
        }
        if (turnShown) {
            turn.refresh();
        }
        if (bsmShown) {
            bsm.refresh();
        }
        if (camShown) {
            cam.refresh();
        }
        if (layoutShown) {
            layout.refresh();
        }
        if (visualShown) {
            visual.refresh();
        }
    }

    /** The menu column fills the room the menu has, so the divider and Guided setup sit at its bottom (designer-20 O6). */
    private LinearLayout.LayoutParams navAt() {
        return new LinearLayout.LayoutParams(-1, -1);
    }

    /** A menu row's place: the menu's width, the pitch high. */
    private LinearLayout.LayoutParams navRowAt() {
        return new LinearLayout.LayoutParams(-1, Ui.dp(this, pitchDp));
    }

    /** The space above and below the open item's fill inside its row, in pixels: the fill is the pitch, but at most the tab's height, centred. */
    private int navFillInset() {
        return (Ui.dp(this, pitchDp) - Ui.dp(this, UiSize.fillDp(pitchDp, sizeIndex()))) / 2;
    }

    private void markAllNav() {
        for (int i = 0; i < navButtons.size(); i++) {
            markNav(i, i == page);
        }
    }

    /**
     * The menu's pitch from the body's measured height (O7): worked out again only when it differs, so a page or feature change (the body's height is the
     * same) changes nothing and a resize of the window does.
     */
    private void followPitch() {
        if (body == null || body.getHeight() <= 0) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        int next = UiSize.pitchDp(Math.round(body.getHeight() / density), sizeIndex());
        if (next == pitchDp) {
            return;
        }
        pitchDp = next;
        for (View item : navItems) {
            item.setLayoutParams(navRowAt());
        }
        markAllNav();
        if (navScroll != null && page < navItems.size()) {
            Ui.keepInView(navScroll, navItems.get(page), Ui.dp(this, Theme.PAGE_FADE_DP));
        }
    }

    /**
     * The header row fits the window (designer-20 "Header and tabs type"): when its parts are wider than the room the title is hidden first, then the
     * tabs' padding narrows; a tab's label is never wrapped, clipped or hidden. A pure function of the measured widths ({@link UiSize#headerState}).
     */
    private void fitHeader() {
        if (!metricsPosted && scroll != null && builtMetricsDiffer()) {
            metricsPosted = true;
            scroll.post(new Runnable() {
                @Override
                public void run() {
                    metricsPosted = false;
                    checkMetrics();
                }
            });
        }
        if (header == null || header.getWidth() <= 0 || featureTabs.isEmpty()) {
            return;
        }
        int pad = Ui.dpk(this, Theme.FOLDER_TAB_PAD_DP);
        int narrow = Ui.dpk(this, Theme.TAB_PAD_NARROW_DP);
        int unspecified = View.MeasureSpec.makeMeasureSpec(0, Theme.MEASURE_UNSPECIFIED);
        int tabs = 0;
        for (TextView tab : featureTabs) {
            tab.measure(unspecified, unspecified);
            tabs += tab.getMeasuredWidth() + (headerNarrow ? 2 * (pad - narrow) : 0) + ((LinearLayout.LayoutParams) tab.getLayoutParams()).leftMargin;
        }
        title.measure(unspecified, unspecified);
        int fixed = Ui.dpk(this, Theme.HEADER_SPARE_DP);
        for (View v : new View[] {headerFixed(0), headerFixed(1), resetSection}) {
            v.measure(unspecified, unspecified);
            fixed += v.getMeasuredWidth() + ((LinearLayout.LayoutParams) v.getLayoutParams()).leftMargin;
        }
        int state = UiSize.headerState(header.getWidth(), fixed, title.getMeasuredWidth(), tabs);
        title.setVisibility(state == UiSize.HEADER_FULL ? View.VISIBLE : View.GONE);
        boolean wantNarrow = state == UiSize.HEADER_NARROW;
        if (wantNarrow != headerNarrow) {
            headerNarrow = wantNarrow;
            for (TextView tab : featureTabs) {
                tab.setPadding(wantNarrow ? narrow : pad, 0, wantNarrow ? narrow : pad, 0);
            }
        }
    }

    /** The header's Back button (0) and its bare Z (1). */
    private View headerFixed(int which) {
        return ((LinearLayout) header.getChildAt(0)).getChildAt(which);
    }

    /**
     * A tab chosen: the feature shows the page it had open when it was left, or its first. Leaving the page stops what it started: the chime test,
     * every preview, its frames and "Also on HUD" (SS3, in {@link #open}).
     */
    private void pick(int f) {
        if (f == feature) {
            return;
        }
        lastPage[feature] = page;
        feature = f;
        navBox.removeAllViews();
        navBox.addView(navColumn(), navAt());
        open(lastPage[f] >= 0 ? lastPage[f] : SettingsPages.FEATURES[f].pages[0]);
        showFeature();
    }

    /** The tabs mark the open feature, and the open page's item is brought into view when the list is cut above or below it (S126k). */
    private void showFeature() {
        for (int i = 0; i < featureTabs.size(); i++) {
            Ui.markFeatureTab(this, featureTabs.get(i), i == feature);
        }
        tabLine.invalidate();
        Ui.keepInView(navScroll, navItems.get(page), Ui.dp(this, Theme.PAGE_FADE_DP));
    }

    private void open(int index) {
        page = index;
        if (driver != null) {
            driver.leave();
            driver.detach();
        }
        // Any page or feature change stops the chime test, every preview, its frames and "Also on HUD" (SS3)
        player.stopPreview();
        visual.hide();
        visualShown = false;
        // The Power bar demo too, including between the three Power bar pages: the new page shows its own still (SS9)
        powerPreview.stop();
        if (hudShown) {
            hud.hide();
            hudShown = false;
        }
        if (turnShown) {
            turn.hide();
            turnShown = false;
        }
        if (bsmShown) {
            bsm.hide();
            bsmShown = false;
        }
        if (camShown) {
            cam.hide();
            camShown = false;
        }
        if (mapsShown) {
            maps.stop();
            mapsShown = false;
        }
        if (layoutShown) {
            layout.hide();
            layoutShown = false;
        }
        ViewGroup column = previewBox;
        if (column.getChildAt(0) != signBox) {
            column.removeAllViews();
            column.addView(signBox);
        }
        widgets.clear();
        content.removeAllViews();
        second.removeAllViews();
        lead.removeAllViews();
        joins.clear();
        rightFrom = -1;
        markAllNav();
        if (navScroll != null) {
            Ui.keepInView(navScroll, navItems.get(page), Ui.dp(this, Theme.PAGE_FADE_DP));
        }
        if (prefs.settingsPage() != page) {
            prefs.setSettingsPage(page);
        }
        shape(false);
        // The top bar's Reset section is hidden where nothing resets (F3)
        resetSection.setVisibility(SectionKeys.resets(page) ? View.VISIBLE : View.GONE);
        // The pages that adjust or preview the sign hold it full in their place (sign-fade SF4)
        SignHold.set(SignHold.screenPage(page), SignHold.hudPage(page));
        if (page == SettingsPages.SOURCES) {
            sources();
        } else if (page == SettingsPages.OVER) {
            overLimit();
        } else if (SettingsPages.isLook(page)) {
            visualShown = true;
            add(visual.build(page));
            if (page == SettingsPages.SIGN) {
                add(signScreenCard());
                add(numberChange());
            }
        } else if (page == SettingsPages.CHIME) {
            chime();
        } else if (page == SettingsPages.GEAR) {
            gearTones();
        } else if (page == SettingsPages.SPRINT) {
            sprint();
        } else if (page == SettingsPages.CHARGING) {
            charging();
        } else if (page == SettingsPages.RAIL) {
            rail();
        } else if (page == SettingsPages.LAYOUT) {
            layoutShown = true;
            add(layout.build());
        } else if (page == SettingsPages.SPEED_HUD) {
            hudShown = true;
            add(hud.build(page));
        } else if (page == SettingsPages.DISPLAY_HUD) {
            hudShown = true;
            // What is on the HUD now and the status note lead the page (R80); the visible area takes the wide column, Screen check the side one
            LinearLayout rows = hud.build(page);
            while (rows.getChildCount() > 1) {
                View v = rows.getChildAt(0);
                rows.removeView(v);
                lead(v);
            }
            // The area's cards go in one by one, so both columns start at the same height
            LinearLayout area = (LinearLayout) rows.getChildAt(0);
            while (area.getChildCount() > 0) {
                View v = area.getChildAt(0);
                area.removeView(v);
                add(v);
            }
            rightFrom = joins.size();
            add(hud.screenCheckCard());
        } else if (page == SettingsPages.MAPS) {
            mapsShown = true;
            maps.build(new MapsPage.Host() {
                @Override
                public void lead(View v) {
                    SettingsActivity.this.lead(v);
                }

                @Override
                public void add(View v) {
                    SettingsActivity.this.add(v);
                }
            });
        } else if (page == SettingsPages.POWER_LOOK) {
            powerLook();
        } else if (page == SettingsPages.POWER_SCREEN) {
            powerScreen();
        } else if (page == SettingsPages.POWER_HUD) {
            powerHud();
        } else if (page == SettingsPages.TURN) {
            turnShown = true;
            column.removeAllViews();
            column.addView(turn.previewColumn());
            add(turn.build());
        } else if (page == SettingsPages.BLIND_SPOT) {
            bsmShown = true;
            column.removeAllViews();
            column.addView(bsm.previewColumn());
            add(bsm.build());
        } else if (page == SettingsPages.CAMERAS) {
            camShown = true;
            cam.build(new CameraPage.Host() {
                @Override
                public void lead(View v) {
                    SettingsActivity.this.lead(v);
                }

                @Override
                public void add(View v) {
                    SettingsActivity.this.add(v);
                }

                @Override
                public void join(View v) {
                    SettingsActivity.this.join(v);
                }
            });
        } else if (page == SettingsPages.QUICK) {
            quick();
        } else if (page == SettingsPages.ABOUT) {
            about();
        }
        visual.showTiles();
        // A page that names its columns is put in them before its first frame (R80)
        if (PageFrame.fixedSides(page)) {
            split();
        } else {
            settle();
        }
    }

    /** A page's leading Now line or note: above both columns, outside the split (designer-20 F4), so the first cards of both columns share one top. */
    private void lead(View v) {
        lead.addView(v, Ui.cardBelow(this, -1));
    }

    /** A row that starts a group: the split into two columns may come before it. */
    private void add(View v) {
        content.addView(v, Ui.cardBelow(this, -1));
        joins.add(false);
    }

    /** A row that depends on the one before it (a switch and what it turns on), so the split never comes between them (S124b 24). */
    private void join(View v) {
        content.addView(v, Ui.cardBelow(this, -1));
        joins.add(true);
    }

    private static final long[] MODES = Widgets.longs(new int[] {Options.ON, Options.HIDDEN, Options.OFF});
    private static final String[] MODE_NAMES = {"On", "Hidden", "Off"};

    /** A text line that shows the stored state in a sentence, and is written again on every refresh (O1). */
    private TextView nowLine(final Widgets.Show text) {
        final TextView line = Ui.text(this, "", false, true);
        widgets.watch(new Runnable() {
            @Override
            public void run() {
                line.setText(text.get());
            }
        });
        return line;
    }

    /** Speed limit > Sources: where the speed and the limit come from, with the Speed group (GPS fallback) folded in (D-A); the Now line says which one is in use. */
    private void sources() {
        lead(nowLine(new Widgets.Show() {
            @Override
            public String get() {
                return NowLines.sources(DriveService.sourceNow(), options().showAge);
            }
        }));
        add(widgets.choiceDot("Map", "Offline map in the app. Hidden: warns, no tile on the rail.", Theme.osmGreen, SettingsCodec.OSM, MODES, MODE_NAMES, new Widgets.Value() {
            @Override
            public long get() {
                return options().osm;
            }
        }));
        add(widgets.choiceDot("Car", "The car's own reading. Hidden: warns, no tile on the rail.", Theme.carPurple, SettingsCodec.CAR, MODES, MODE_NAMES, new Widgets.Value() {
            @Override
            public long get() {
                return options().car;
            }
        }));
        add(widgets.choice("HUD source", options().hudFellBack() ? "The HUD source is off or hidden: the first available is used."
                : "Which one goes on the HUD. First available: the car, then the map.", SettingsCodec.HUD_SOURCE,
                Options.HUD_SOURCES, new String[] {"First available", "Map", "Car"}, new Widgets.Value() {
                    @Override
                    public long get() {
                        return options().hudSource;
                    }
                }, false));
        add(widgets.choice("A limit counts as old after", "", SettingsCodec.LIMIT_STALE, Theme.LIMIT_STALE_CHOICES,
                Widgets.seconds(Theme.LIMIT_STALE_CHOICES), new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().limitStaleMs;
                    }
                }, false));
        add(widgets.toggle("Show d / e badge on the sign", "d: guessed default 50 · e: a limit you corrected", SettingsCodec.SIGN_BADGE, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.settings().signBadge ? 1 : 0;
            }
        }));
        add(widgets.note("TomTom (online): not in this version."));
        add(group("Speed"));
        join(widgets.toggle("GPS fallback", "The car's speedometer comes first; GPS fills in when it is missing", SettingsCodec.GPS_FALLBACK, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.settings().gpsFallback ? 1 : 0;
            }
        }));
        join(widgets.dependent(widgets.stepper("Switch to GPS after", "Car speed older than", SettingsCodec.CAR_STALE, Theme.CAR_STALE_MIN_S * Theme.MS_PER_S,
                Theme.CAR_STALE_MAX_S * Theme.MS_PER_S, Theme.MS_PER_S, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().carStaleMs;
                    }
                }, new Widgets.Show() {
                    @Override
                    public String get() {
                        return Widgets.secondsText(prefs.settings().carStaleMs);
                    }
                }), new Dependents.Rule() {
                    @Override
                    public boolean applies() {
                        return Applies.switchToGps(prefs.settings().gpsFallback);
                    }
                }));
    }

    /** A row that shows only while the Over-limit warning switch is on (SS4). */
    private <V extends View> V whenOverLimit(V row) {
        return widgets.dependent(row, new Dependents.Rule() {
            @Override
            public boolean applies() {
                return Applies.overLimitRows(prefs.settings().masterOn);
            }
        });
    }

    /** A row that shows only while the Over-limit warning and the Visual warning are on (overlimit-blink K32). */
    private <V extends View> V whenVisual(V row) {
        return widgets.dependent(row, new Dependents.Rule() {
            @Override
            public boolean applies() {
                return Applies.hudBlinkRow(prefs.settings().masterOn, prefs.warnVisual());
            }
        });
    }

    /** A row that shows only while the Double blink switch shows and is on (7 Dec list b). */
    private <V extends View> V whenBlink(V row) {
        return widgets.dependent(row, new Dependents.Rule() {
            @Override
            public boolean applies() {
                return Applies.hudBlinkSpeedRow(prefs.settings().masterOn, prefs.warnVisual(), prefs.hudDoubleBlink());
            }
        });
    }

    /** Speed limit > Over-limit: the switch, and under it, while it is on, how far over warns, how long and how often; the Now line says where it warns (O1). */
    private void overLimit() {
        lead(nowLine(new Widgets.Show() {
            @Override
            public String get() {
                Settings s = prefs.settings();
                return NowLines.over(s.masterOn, s.marginPercent, s.margin, Theme.SAMPLE_LIMIT);
            }
        }));
        add(widgets.toggle("Over-limit warning", "", SettingsCodec.MASTER, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.settings().masterOn ? 1 : 0;
            }
        }));
        add(whenOverLimit(widgets.toggle("Visual warning", "Flash, edge and ring on the screen and the HUD", SettingsCodec.WARN_VISUAL, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.warnVisual() ? 1 : 0;
            }
        })));
        add(whenVisual(widgets.toggle("Double blink on the HUD", "Twice each chime interval, on top of the look", SettingsCodec.HUD_DOUBLE_BLINK, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.hudDoubleBlink() ? 1 : 0;
            }
        })));
        add(whenBlink(widgets.slider("Double blink speed", "How fast the pair flashes; the time is each dark or bright half", SettingsCodec.HUD_DBL_SPEED, Theme.DBL_SPEED_MIN,
                Theme.DBL_SPEED_MAX, 1, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.hudDoubleBlinkSpeed();
                    }
                }, Widgets.fixed(Theme.DBL_SPEED_DEFAULT), new Widgets.Format() {
                    @Override
                    public String of(long value) {
                        return Theme.DBL_SPEED_NAMES[(int) value - Theme.DBL_SPEED_MIN] + " " + DoubleBlink.halfMs((int) value) + " ms";
                    }
                })));
        add(whenOverLimit(widgets.choice("Margin mode", "", SettingsCodec.MARGIN_PERCENT, new long[] {0, 1}, new String[] {"km/h", "%"},
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().marginPercent ? 1 : 0;
                    }
                }, true)));
        join(whenOverLimit(widgets.stepper("Warn above limit +", "0 to 20, in the unit above", SettingsCodec.MARGIN, 0, Theme.MARGIN_MAX, 1,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().margin;
                    }
                }, new Widgets.Show() {
                    @Override
                    public String get() {
                        Settings s = prefs.settings();
                        return s.margin + (s.marginPercent ? " %" : " km/h");
                    }
                })));
        add(whenOverLimit(widgets.stepper("Clear after dropping by", "Stops flicker", SettingsCodec.CLEAR_BY, Theme.CLEAR_BY_MIN, Theme.CLEAR_BY_MAX, 1,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().clearBy;
                    }
                }, new Widgets.Show() {
                    @Override
                    public String get() {
                        return prefs.settings().clearBy + " km/h";
                    }
                })));
        add(whenOverLimit(widgets.stepper("Minimum time over", "Before it warns", SettingsCodec.MIN_TIME, 0, Theme.MIN_TIME_MAX_S * Theme.MS_PER_S,
                Theme.MS_PER_S, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().minTimeMs;
                    }
                }, new Widgets.Show() {
                    @Override
                    public String get() {
                        return Widgets.secondsText(prefs.settings().minTimeMs);
                    }
                })));
        add(whenOverLimit(widgets.slider("Snooze length", "How long the Quick button snooze mutes warnings", SettingsCodec.SNOOZE_LEN, Theme.SNOOZE_MIN_MIN,
                Theme.SNOOZE_MIN_MAX, Theme.SNOOZE_MIN_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().snoozeMin;
                    }
                }, Widgets.fixed(Settings.defaults().snoozeMin), Widgets.withUnit(" min"))));
        add(whenOverLimit(widgets.toggle("Warn when the limit is the default 50", "", SettingsCodec.WARN_DEFAULT, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.settings().warnOnDefault ? 1 : 0;
            }
        })));
    }

    /** A row that shows only while the Chime switch is on (SS4). */
    private <V extends View> V whenChime(V row) {
        return widgets.dependent(row, new Dependents.Rule() {
            @Override
            public boolean applies() {
                return Applies.chimeRows(prefs.settings().chimeOn);
            }
        });
    }

    /** The chime page: on or off, and under the switch, while it is on, the sound grid, how often, how long, how loud, the channel and the rising volume (levels only while it is on). */
    private void chime() {
        lead(nowLine(new Widgets.Show() {
            @Override
            public String get() {
                Settings s = prefs.settings();
                return NowLines.chime(s.chimeOn, (int) s.chimeSound, s.chimeRepeat, s.chimeLengthMs, (int) s.volume, s.chimeChannel == Settings.CHANNEL_NAVIGATION);
            }
        }));
        add(widgets.toggle("Chime", "Sound when over the limit", SettingsCodec.CHIME_ON, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.settings().chimeOn ? 1 : 0;
            }
        }));
        add(whenChime(widgets.choiceThen("Sound", "Tap to choose and hear it", SettingsCodec.CHIME_SOUND, ChimeCatalogue.chipIds(), ChimeCatalogue.chipNames(), new Widgets.Value() {
            @Override
            public long get() {
                return prefs.settings().chimeSound;
            }
        }, new Runnable() {
            @Override
            public void run() {
                player.previewAgain();
            }
        })));
        add(whenChime(widgets.choice("Repeat", "", SettingsCodec.CHIME_REPEAT, new long[] {0, 1}, new String[] {"Once", "Repeat while over"},
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().chimeRepeat ? 1 : 0;
                    }
                }, true)));
        add(whenChime(widgets.sliderCard("Each chime", "Length, gap and volume.", widgets.spec("Length", SettingsCodec.CHIME_LENGTH, Theme.CHIME_LENGTH_MIN, Theme.CHIME_LENGTH_MAX,
                Theme.CHIME_LENGTH_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().chimeLengthMs;
                    }
                }, Widgets.fixed(Settings.defaults().chimeLengthMs), Widgets.asSeconds()),
                widgets.spec("Gap", SettingsCodec.CHIME_GAP, Theme.CHIME_GAP_MIN, Theme.CHIME_GAP_MAX,
                Theme.CHIME_GAP_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().chimeGapMs;
                    }
                }, Widgets.fixed(Settings.defaults().chimeGapMs), Widgets.asSeconds()),
                widgets.spec("Volume", SettingsCodec.VOLUME, Theme.VOLUME_MIN, Theme.VOLUME_MAX, Theme.VOLUME_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().volume;
                    }
                }, Widgets.fixed(Settings.defaults().volume), Widgets.withUnit(" %")))));
        add(whenChime(widgets.choice("Plays on", "Navigation lowers the music under the chime. Warning uses the alarm volume.",
                SettingsCodec.CHIME_CHANNEL, new long[] {Settings.CHANNEL_NAVIGATION, Settings.CHANNEL_WARNING},
                new String[] {"Navigation", "Warning"}, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().chimeChannel;
                    }
                }, false)));
        add(whenChime(widgets.toggle("Rising volume", "Louder the further over", SettingsCodec.RISING, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.settings().rising ? 1 : 0;
            }
        })));
        join(widgets.dependent(widgets.sliderCard("Rising volume", "Louder the further over you go.", widgets.spec("Start", SettingsCodec.RISING_START, Theme.VOLUME_MIN, Theme.VOLUME_MAX,
                Theme.VOLUME_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().risingStart;
                    }
                }, Widgets.fixed(Settings.defaults().risingStart), Widgets.withUnit(" %")),
                widgets.spec("Max", SettingsCodec.RISING_MAX, Theme.VOLUME_MIN, Theme.VOLUME_MAX,
                Theme.VOLUME_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().risingMax;
                    }
                }, Widgets.fixed(Settings.defaults().risingMax), Widgets.withUnit(" %")),
                widgets.spec("Full at +", SettingsCodec.RISING_AT, Theme.RISING_AT_MIN,
                Theme.RISING_AT_MAX, 1, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().risingAt;
                    }
                }, Widgets.fixed(Settings.defaults().risingAt), Widgets.withUnit(" km/h"))), new Dependents.Rule() {
                    @Override
                    public boolean applies() {
                        return Applies.risingLevels(prefs.settings().chimeOn, prefs.settings().rising);
                    }
                }));
    }

    /** The gear the Gear tones page is editing in each-gear mode: page state only, never stored. */
    private int gearOpen;
    /** A row of the Gear tones page that shows by {@link Applies#gearRow}; {@code g} is the gear whose rows it is in each-gear mode, or -1 for a row that is no gear's. */
    private <V extends View> V whenGear(V row, final Applies.Gear which, final int g) {
        return widgets.dependent(row, gearRule(which, g));
    }

    private Dependents.Rule gearRule(final Applies.Gear which, final int g) {
        return new Dependents.Rule() {
            @Override
            public boolean applies() {
                GearTones t = prefs.gearTones();
                if (g >= 0 && g != gearOpen) {
                    return false;
                }
                int at = g < 0 ? gearOpen : g;
                boolean repeat = t.each ? t.repeat[at] : t.repeatAll;
                return Applies.gearRow(which, t.on, t.each, t.play[at], repeat);
            }
        };
    }

    /** As {@link #whenGear}, for a row that keeps its room while hidden (R80: the Gap beside Play, so the tones never move). */
    private <V extends View> V keptGear(V row, final Applies.Gear which, final int g) {
        return widgets.dependentKept(row, gearRule(which, g));
    }

    /** The four gears as chips that each turn their tone on or off (one tone for all gears), "Plays in" (settings-tidy G3). */
    private LinearLayout gearPlayOn() {
        ChoiceRow row = new ChoiceRow(this);
        final TextView[] chips = new TextView[GearTones.GEARS];
        for (int g = 0; g < GearTones.GEARS; g++) {
            final int which = g;
            chips[g] = Ui.button(this, GearTones.LETTERS[g], false, new Runnable() {
                @Override
                public void run() {
                    widgets.changing("Plays in", SettingsCodec.GEAR_PLAY[which]);
                    prefs.putBool(SettingsCodec.GEAR_PLAY[which], !prefs.gearTones().play[which]);
                    widgets.refreshAll();
                }
            });
            row.addView(chips[g]);
        }
        widgets.watch(new Runnable() {
            @Override
            public void run() {
                GearTones t = prefs.gearTones();
                for (int g = 0; g < GearTones.GEARS; g++) {
                    Ui.mark(SettingsActivity.this, chips[g], t.play[g]);
                }
            }
        });
        return widgets.custom("Plays in", "Tap a gear to turn its tone on or off", row);
    }

    /** Seconds with one decimal, for the Settle time: "0.0 s", "0.3 s". */
    private static Widgets.Format tenths() {
        return new Widgets.Format() {
            @Override
            public String of(long value) {
                return value / Theme.MS_PER_S + "." + value % Theme.MS_PER_S / Theme.GEAR_SETTLE_STEP_MS + " s";
            }
        };
    }

    /** The channel as an info row (settings-tidy G8): the chime's channel as text and a button to the Chime page, where it is set (SS15). */
    private LinearLayout channelLine() {
        ChoiceRow row = new ChoiceRow(this);
        final TextView value = Ui.text(this, "", true, false);
        row.addView(value);
        row.addView(Ui.button(this, "Open Chime ›", false, new Runnable() {
            @Override
            public void run() {
                goTo(SettingsPages.CHIME);
            }
        }));
        widgets.watch(new Runnable() {
            @Override
            public void run() {
                value.setText(prefs.settings().chimeChannel == Settings.CHANNEL_NAVIGATION ? "Navigation" : "Warning");
            }
        });
        return widgets.custom("Channel", "Set on Speed limit › Chime", row);
    }

    /** The Charging tab (charge-tracker E4, C5; settings-tidy ST5): the Now line spans both columns as a lead, and dependent waits/capacity stay joined to their switches. */
    private void charging() {
        List<View> rows = new ChargeSettings(this, widgets, new ChargeStore.Prefs(this)).rows();
        for (int i = 0; i < rows.size(); i++) {
            if (i == ChargeSettings.RIGHT_FROM) {
                rightFrom = joins.size();
            }
            if (i == 0) {
                lead(rows.get(i));
            } else if (ChargeSettings.joined(i)) {
                join(rows.get(i));
            } else {
                add(rows.get(i));
            }
        }
    }

    /** The Gear tones tab (gear-tones G3, SS15; settings-tidy G1 to G9): the switch, one tone for all gears or one for each, how it plays, the volume, the channel and the Settle time, then what plays (the tone grid, or the gear tabs). The switch leads; the volume, the Settle time and the channel are the side column (R80). */
    private void gearTones() {
        lead(nowLine(new Widgets.Show() {
            @Override
            public String get() {
                return prefs.gearTones().nowLine();
            }
        }));
        lead(widgets.toggle("Gear tones", "A short sound when the gear changes", SettingsCodec.GEAR_ON, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.gearTones().on ? 1 : 0;
            }
        }));
        add(whenGear(widgets.slider("Volume", "", SettingsCodec.GEAR_VOLUME, Theme.VOLUME_MIN, Theme.VOLUME_MAX, Theme.VOLUME_STEP, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.gearTones().volume;
            }
        }, Widgets.fixed(GearTones.defaults().volume), Widgets.withUnit(" %")), Applies.Gear.VOLUME, -1));
        add(whenGear(widgets.slider("Settle time", "Wait this long in a new gear before its tone plays, so gears you pass through stay quiet. 0 plays at once.",
                SettingsCodec.GEAR_SETTLE, 0, Theme.GEAR_SETTLE_MAX_MS, Theme.GEAR_SETTLE_STEP_MS, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.gearTones().settleMs;
                    }
                }, Widgets.fixed(GearTones.defaults().settleMs), tenths()), Applies.Gear.VOLUME, -1));
        add(whenGear(channelLine(), Applies.Gear.VOLUME, -1));
        add(whenGear(widgets.note("The over-limit chime always wins: a gear tone never plays over it."), Applies.Gear.VOLUME, -1));
        rightFrom = joins.size();
        add(whenGear(widgets.choice("Tone for", "", SettingsCodec.GEAR_EACH, new long[] {0, 1}, new String[] {"All gears", "Each gear"}, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.gearTones().each ? 1 : 0;
            }
        }, true), Applies.Gear.MODE, -1));
        add(whenGear(gearPlayOn(), Applies.Gear.ALL_PLAY, -1));
        add(whenGear(new PairRow(this, widgets.choice("Play", "", SettingsCodec.GEAR_REPEAT_ALL, new long[] {0, 1}, new String[] {"Once", "Repeat while in the gear"},
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.gearTones().repeatAll ? 1 : 0;
                    }
                }, true), keptGear(gapRow(SettingsCodec.GEAR_GAP_ALL, true, 0), Applies.Gear.ALL_GAP, -1)), Applies.Gear.ALL_REPEAT, -1));
        join(whenGear(toneGrid("Tone", SettingsCodec.GEAR_TONE_ALL, -1), Applies.Gear.ALL_TONE, -1));
        add(whenGear(gearCard(), Applies.Gear.EACH_PICK, -1));
    }

    /** The gap between repeats (settings-tidy G5): its own slider, for all gears or for gear {@code g}. */
    private LinearLayout gapRow(final String key, final boolean all, final int g) {
        return widgets.slider("Gap between repeats", "", key, Theme.CHIME_GAP_MIN, Theme.CHIME_GAP_MAX, Theme.CHIME_GAP_STEP, new Widgets.Value() {
            @Override
            public long get() {
                GearTones t = prefs.gearTones();
                return all ? t.gapAllMs : t.gapMs[g];
            }
        }, Widgets.fixed(all ? GearTones.defaults().gapAllMs : GearTones.defaults().gapMs[g]), Widgets.asSeconds());
    }

    /**
     * The twenty tones as the chime's grid (settings-tidy G2): a tap chooses the tone for {@code key} and plays it from the start. {@code g} is the gear it is for, or -1 for
     * all gears; the key and the gear are fixed here, so a tone is never written to the gear that is open now.
     */
    private LinearLayout toneGrid(String label, String key, final int g) {
        return widgets.choiceTone(label, "Tap to choose and hear it", key, GearToneCatalogue.chipIds(), GearToneCatalogue.chipNames(), new Widgets.Value() {
            @Override
            public long get() {
                return g < 0 ? prefs.gearTones().toneAll : prefs.gearTones().tone[g];
            }
        }, new Runnable() {
            @Override
            public void run() {
                GearTones t = prefs.gearTones();
                player.previewGearAgain(g < 0 ? t.toneAll : t.tone[g], t.volume);
            }
        });
    }

    /**
     * Each gear (settings-tidy G4): folder tabs P R N D over one panel with the open gear's rows. The open tab is page state, never stored and never in Undo; each row
     * is made for its own gear and shows only while that gear is open.
     */
    private LinearLayout gearCard() {
        LinearLayout box = Ui.column(this);
        final GearTabs tabs = new GearTabs(this, GearTones.GEARS, new GearTabs.Pick() {
            @Override
            public void to(int gear) {
                gearOpen = gear;
                widgets.refreshAll();
            }
        });
        box.addView(tabs.view(), Ui.below(this, -1));
        widgets.watch(new Runnable() {
            @Override
            public void run() {
                GearTones t = prefs.gearTones();
                String[] texts = new String[GearTones.GEARS];
                for (int g = 0; g < texts.length; g++) {
                    String now = !t.play[g] ? "off" : GearToneCatalogue.name(t.tone[g]) + (t.repeat[g] ? GearTones.REPEAT_MARK : "");
                    texts[g] = GearTones.LETTERS[g] + " · " + now;
                }
                tabs.show(texts, gearOpen);
            }
        });
        LinearLayout panel = Ui.column(this);
        // One panel under the tabs; its top border, under the closed tabs and between them, is the line that only the open tab breaks (R81)
        Ui.folder(this, panel, true);
        box.addView(panel, Ui.onPanelEdge(this));
        // The rows stack by their own width, which is the panel's less its padding
        widgets.panelInset(Ui.dp(this, Theme.FOLDER_INSET_DP));
        widgets.plainRows(true);
        for (int g = 0; g < GearTones.GEARS; g++) {
            final int which = g;
            panel.addView(whenGear(new PairRow(this, widgets.pick("Play", "", new String[] {"Off", "Once", "Repeat"}, null, null, new Widgets.Value() {
                @Override
                public long get() {
                    return prefs.gearTones().playMode(which);
                }
            }, new String[] {SettingsCodec.GEAR_PLAY[which], SettingsCodec.GEAR_REPEAT[which]}, new Widgets.Apply() {
                @Override
                public void to(long value) {
                    if (value == 0) {
                        prefs.putBool(SettingsCodec.GEAR_PLAY[which], false);
                    } else {
                        prefs.putBool(SettingsCodec.GEAR_PLAY[which], true);
                        prefs.putBool(SettingsCodec.GEAR_REPEAT[which], value > 1);
                    }
                }
            }), keptGear(gapRow(SettingsCodec.GEAR_GAP[g], false, g), Applies.Gear.EACH_GAP, g)), Applies.Gear.EACH_PLAY, g));
            panel.addView(whenGear(toneGrid("Tone", SettingsCodec.GEAR_TONE[g], g), Applies.Gear.EACH_TONE, g));
        }
        widgets.plainRows(false);
        widgets.panelInset(0);
        return box;
    }

    /**
     * The Sprint tab (settings-tidy S1 to S8, replacing the Sprint setup screen): what to measure by unit, the HUD meter's switch and size, then the warning line and
     * the Arm card. The run itself is the overlay, so nothing here shows a speed or a time. The unit chips are page state: they decide which presets show and store nothing.
     */
    private void sprint() {
        sprintUnit = prefs.sprintMeasure().unit;
        lead(nowLine(new Widgets.Show() {
            @Override
            public String get() {
                return NowLines.sprint(prefs.sprintMeasure().label(), prefs.sprintHudOn(), prefs.sprintHudWidth());
            }
        }));
        add(sprintUnits());
        for (int unit = SprintMeasure.KMH; unit <= SprintMeasure.MPH; unit++) {
            join(whenUnit(sprintPresets("From standstill", unit, false), unit));
            join(whenUnit(sprintPresets("Rolling start", unit, true), unit));
        }
        add(widgets.switchOf(Theme.SPRINT_HUD_SWITCH_LABEL, "", new Widgets.Value() {
            @Override
            public long get() {
                return prefs.sprintHudOn() ? 1 : 0;
            }
        }, new String[] {SettingsCodec.SPRINT_HUD_ON}, new Widgets.Apply() {
            @Override
            public void to(long value) {
                prefs.setSprintHudOn(value != 0);
            }
        }));
        join(whenHud(widgets.pick("HUD size", "", Theme.SPRINT_HUD_CHIP_NAMES, null, null, new Widgets.Value() {
            @Override
            public long get() {
                int width = prefs.sprintHudWidth();
                for (int i = 0; i < Theme.SPRINT_HUD_CHIPS.length; i++) {
                    if (Theme.SPRINT_HUD_CHIPS[i] == width) {
                        return i;
                    }
                }
                return Theme.NO_CHIP;
            }
        }, new String[] {SettingsCodec.SPRINT_HUD_W}, new Widgets.Apply() {
            @Override
            public void to(long value) {
                prefs.setSprintHudWidth(Theme.SPRINT_HUD_CHIPS[(int) value]);
            }
        }), false));
        join(whenHud(widgets.note(Theme.SPRINT_HUD_NO_HUD_NOTE), true));
        add(widgets.pick("Overlay shape", "Round pod or rectangular Panel. Drag the corner handle to resize.", Theme.SPRINT_OVERLAY_PRESET_NAMES, null, null, new Widgets.Value() {
            @Override
            public long get() {
                int[] area = RailWindow.freeAreaOf(SettingsActivity.this);
                float d = getResources().getDisplayMetrics().density;
                int fw = Math.round(area[0] / d);
                int fh = Math.round(area[1] / d);
                return SprintSize.presetIndex(SprintSize.read(prefs.hudStored(), fw, fh), fw, fh);
            }
        }, SprintSize.KEYS, new Widgets.Apply() {
            @Override
            public void to(long value) {
                int which = (int) value;
                int[] area = RailWindow.freeAreaOf(SettingsActivity.this);
                float d = getResources().getDisplayMetrics().density;
                int fw = Math.round(area[0] / d);
                int fh = Math.round(area[1] / d);
                SprintSize.Record cur = SprintSize.read(prefs.hudStored(), fw, fh);
                int[] size = SprintSize.preset(which, fw, fh);
                java.util.Map<String, Object> writes = new java.util.HashMap<String, Object>();
                SprintSize.write(writes, fh, new SprintSize.Record(size[0], size[1], cur.x, cur.y, which == SprintSize.PRESET_POD));
                prefs.writeHud(writes);
                SprintOverlay.applyPreset();
            }
        }));
        add(armCard());
    }

    /** The unit chips: page state, so a tap marks the chip and shows that unit's presets, with no write and no Undo entry. */
    private LinearLayout sprintUnits() {
        ChoiceRow row = new ChoiceRow(this);
        final String[] names = {"km/h", "mph"};
        final TextView[] chips = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int unit = i;
            chips[i] = Ui.button(this, names[i], false, new Runnable() {
                @Override
                public void run() {
                    sprintUnit = unit;
                    widgets.refreshAll();
                }
            });
            row.addView(chips[i]);
        }
        widgets.watch(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < chips.length; i++) {
                    Ui.mark(SettingsActivity.this, chips[i], i == sprintUnit);
                }
            }
        });
        return widgets.custom("Unit", "", row);
    }

    /** A row of presets: one chip each, the stored measure filled; a tap stores the measure. {@code rolling}: a start above 0. */
    private LinearLayout sprintPresets(String label, int unit, boolean rolling) {
        final List<SprintMeasure> list = SprintMeasure.kind(unit, rolling);
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = list.get(i).label();
        }
        return widgets.pick(label, "", names, null, null, new Widgets.Value() {
            @Override
            public long get() {
                SprintMeasure now = prefs.sprintMeasure();
                for (int i = 0; i < list.size(); i++) {
                    if (list.get(i).start == now.start && list.get(i).end == now.end && list.get(i).unit == now.unit) {
                        return i;
                    }
                }
                return Theme.NO_CHIP;
            }
        }, new String[] {AppPrefs.SPRINT_START, AppPrefs.SPRINT_END, AppPrefs.SPRINT_UNIT}, new Widgets.Apply() {
            @Override
            public void to(long value) {
                SprintMeasure chosen = list.get((int) value);
                prefs.setSprintMeasure(chosen);
                SprintOverlay.rearmIfIdle(chosen);
            }
        });
    }

    /** A preset row that shows only while its unit is the one the unit chips have. */
    private <V extends View> V whenUnit(V row, final int unit) {
        return widgets.dependent(row, new Dependents.Rule() {
            @Override
            public boolean applies() {
                return sprintUnit == unit;
            }
        });
    }

    /** A row of the HUD meter that shows only while its switch is on; {@code noDisplay}: and only when no HUD display is found. */
    private <V extends View> V whenHud(V row, final boolean noDisplay) {
        return widgets.dependent(row, new Dependents.Rule() {
            @Override
            public boolean applies() {
                return prefs.sprintHudOn() && (!noDisplay || !HudWindow.displayFound(SettingsActivity.this));
            }
        });
    }

    /** The last card of the page: the warning line (SP43, never hidden), Arm, the safety notice, the developer-mode simulated run and Arm's answer. */
    private LinearLayout armCard() {
        LinearLayout card = Ui.card(this);
        TextView warning = Ui.text(this, Theme.SPRINT_WARNING_LINE, false, false);
        warning.setTextColor(Theme.warnInk);
        card.addView(warning, Ui.below(this, -1));
        ChoiceRow actions = new ChoiceRow(this);
        actions.addView(Ui.button(this, "Arm", true, new Runnable() {
            @Override
            public void run() {
                arm(false);
            }
        }));
        actions.addView(Ui.button(this, Theme.SPRINT_NOTICE_BUTTON, false, new Runnable() {
            @Override
            public void run() {
                showNotice(false);
            }
        }));
        if (prefs.devMode()) {
            actions.addView(Ui.button(this, "Simulated run", false, new Runnable() {
                @Override
                public void run() {
                    arm(true);
                }
            }));
        }
        card.addView(actions, Ui.below(this, Theme.WINDOW_WRAP));
        sprintLine = Ui.text(this, sprintNote, false, true);
        card.addView(sprintLine, Ui.below(this, -1));
        return card;
    }

    /** Arm through the one gate (SprintArm): a real Arm whose notice is not accepted arms nothing and asks. */
    private void arm(boolean simulated) {
        sprintNote = SprintArm.arm(this, prefs, simulated, new Runnable() {
            @Override
            public void run() {
                showNotice(true);
            }
        });
        if (sprintLine != null) {
            sprintLine.setText(sprintNote);
        }
    }

    /** The safety notice takes the screen as What's new does, with the same two covering steps and nothing more: it marks nothing seen (SP47, SP48). */
    private void showNotice(boolean ask) {
        if (wizardOn || whatsNewShown) {
            return;
        }
        if (!noticeShown) {
            noticeScroll = scroll.getScrollY();
        }
        leaveDriverTest();
        noticeShown = true;
        noticeAsk = ask;
        stopNotifTick();
        setContentView(noticeView());
    }

    private void closeNotice() {
        noticeShown = false;
        build();
        restoreScroll(noticeScroll);
    }

    /** The notice made again by every build of the screen, so a day or night change keeps it open; nothing is stored until the accept button. */
    private View noticeView() {
        return SprintNoticeView.build(this, noticeAsk, new Runnable() {
            @Override
            public void run() {
                prefs.acceptSprintNotice();
                closeNotice();
                arm(false);
            }
        }, new Runnable() {
            @Override
            public void run() {
                closeNotice();
            }
        });
    }

    /** What a rail move writes together: the Undo of a position change puts all of it back (S88, S127). */
    private static final String[] RAIL_PLACE_KEYS = {SettingsCodec.SIDE, SettingsCodec.X, SettingsCodec.Y, SettingsCodec.XF, SettingsCodec.YF,
        SettingsCodec.STYLE, SettingsCodec.HIDDEN};
    /** The snapping choice, and the style and place it may turn upright, so one Undo puts all of it back (S136a O1). */
    private static final String[] RAIL_SNAP_KEYS = {SettingsCodec.SNAP, SettingsCodec.SIDE, SettingsCodec.X, SettingsCodec.Y, SettingsCodec.XF,
        SettingsCodec.YF, SettingsCodec.STYLE};

    /** Display > Rail: the rail's own settings; Theme moved to App > Appearance (V1). Where the rail is goes left, how it looks and shows goes right (R80). */
    private void rail() {
        lead(widgets.note("Touch and hold the rail, then drag it anywhere. Let go past the left or right edge to hide it."));
        add(widgets.pick("Rail side", "Puts the rail flush at an edge, upright", new String[] {"Left", "Right (driver)"}, null, null,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return options().side;
                    }
                }, RAIL_PLACE_KEYS, new Widgets.Apply() {
                    @Override
                    public void to(long v) {
                        Options o = options();
                        prefs.setSpot((int) v, v == Options.LEFT ? 0 : Options.FINE_MAX, o.yFine, Options.UPRIGHT, o.hidden);
                    }
                }));
        add(widgets.pick("Rail snapping", "Whether the rail snaps to an edge when you let go", new String[] {"Off", "Left and right edges", "All edges"}, null, null,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return options().snap;
                    }
                }, RAIL_SNAP_KEYS, new Widgets.Apply() {
                    @Override
                    public void to(long v) {
                        prefs.putNumber(SettingsCodec.SNAP, v);
                    }
                }));
        add(widgets.toggle("Rail hidden", "A small tab stays", SettingsCodec.HIDDEN, new Widgets.Value() {
            @Override
            public long get() {
                return options().hidden ? 1 : 0;
            }
        }));
        add(widgets.dependent(widgets.choice("Hidden tab", "How the rail looks when it is hidden", SettingsCodec.TAB_LOOK, new long[] {Theme.TAB_FLAG, Theme.TAB_PILL, Theme.TAB_PLATE},
                Theme.TAB_LOOK_NAMES, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.tabLook();
                    }
                }, false), new Dependents.Rule() {
                    @Override
                    public boolean applies() {
                        return Applies.hiddenTab(options().hidden);
                    }
                }));
        add(widgets.action("Rail position", "", "Reset rail position", new Runnable() {
            @Override
            public void run() {
                widgets.changing("Rail position", RAIL_PLACE_KEYS);
                prefs.setSpot(Options.RIGHT, Options.FINE_MAX, Options.defaults().yFine, Options.UPRIGHT, false);
                widgets.refreshAll();
            }
        }));
        rightFrom = joins.size();
        add(widgets.toggle("Show overlay over Zker Hub Link screens", "Sign, rail and power bar stay on while this app is open", SettingsCodec.SHOW_OVER_OWN, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.showOverOwn() ? 1 : 0;
            }
        }));
        add(widgets.toggle("Show the sign in P", "", SettingsCodec.SHOW_IN_P, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.showInP() ? 1 : 0;
            }
        }));
        add(widgets.choice("Rail size", "", SettingsCodec.RAIL_SIZE, Options.RAIL_SIZES, QuickItems.SIZE_NAMES, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.railSize();
            }
        }, false));
        add(widgets.slider("Rail background", "Behind the list only. Low values are hard to read over a busy screen", SettingsCodec.OPACITY,
                Theme.OPACITY_MIN, Theme.PERCENT, Theme.OPACITY_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return options().opacity;
                    }
                }, Widgets.fixed(Options.defaults().opacity), Widgets.withUnit(" %")));
        add(widgets.toggle("Show how old a value is", "", SettingsCodec.SHOW_AGE, new Widgets.Value() {
            @Override
            public long get() {
                return options().showAge ? 1 : 0;
            }
        }));
    }

    /** The edge band goes back to the centre of its edge, with the Undo entry of any page row (D7, D11). */
    private void resetEdgePosition() {
        widgets.changing("Reset position", new String[] {SettingsCodec.POWER_EDGE_POS});
        prefs.putNumber(SettingsCodec.POWER_EDGE_POS, Theme.POWER_EDGE_POS_DEFAULT);
        widgets.refreshAll();
    }

    /** The stored Look ids the centre screen can have: the bar and every meter, in the order of the HUD's list, without the edge looks (D30). */
    private static long[] screenLookIds() {
        long[] ids = new long[Theme.POWER_LOOK_NAMES.length];
        int n = 0;
        for (int i = 0; i < ids.length; i++) {
            if (PowerBar.screenLookOk(i)) {
                ids[n++] = i;
            }
        }
        return java.util.Arrays.copyOf(ids, n);
    }

    private static String[] screenLookNames() {
        long[] ids = screenLookIds();
        String[] names = new String[ids.length];
        for (int i = 0; i < ids.length; i++) {
            names[i] = Theme.POWER_LOOK_NAMES[(int) ids[i]];
        }
        return names;
    }

    /** A row of a Power bar page that shows only while {@code rule} applies, and stays with the row above it when it does (SS4). */
    private <V extends View> void joinWhen(V row, Dependents.Rule rule) {
        join(widgets.dependent(row, rule));
    }

    /** A row of a Power bar page that shows only while {@code rule} applies, and may start the second column when the page splits. */
    private <V extends View> void addWhen(V row, Dependents.Rule rule) {
        add(widgets.dependent(row, rule));
    }

    /** The rule of a Power bar row, asked of the look as the stored settings have it now (see {@link Applies#powerRow}). */
    private Dependents.Rule powerRule(final Applies.Power which) {
        return new Dependents.Rule() {
            @Override
            public boolean applies() {
                return Applies.powerRow(which, prefs.powerLook());
            }
        };
    }

    /** A row of the HUD page's edge look, by {@link Applies.Edge}. */
    private Dependents.Rule edgeRule(final Applies.Edge row) {
        return new Dependents.Rule() {
            @Override
            public boolean applies() {
                return Applies.powerEdgeRow(row, prefs.powerLook());
            }
        };
    }

    /** A bold line that names a group of rows (Pedals, Meter). */
    private TextView group(String name) {
        TextView t = Ui.text(this, name, true, false);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    /** The picture that says which way is which: regeneration (down) to the left, acceleration (up) to the right (P2). */
    private LinearLayout powerKey() {
        LinearLayout key = Ui.column(this);
        WrapRow row = new WrapRow(this);
        row.addView(Ui.text(this, "Regeneration (down)", false, true));
        row.addView(new PowerKey(this));
        row.addView(Ui.text(this, "Acceleration (up)", false, true));
        key.addView(row, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        return key;
    }

    /**
     * Power bar > Look (power-bar D3, D4; settings-structure SS2): how the bar looks in every place it shows, and how it reads the pedals. Segment rows only for
     * cells, the regen rows by the brake switch, the Meter group only where a meter is drawn (SS4). Every range and default is a Theme value; each row is one
     * Undo entry, and the page's Reset puts back all of them but no place.
     */
    private void powerLook() {
        add(powerKey());
        add(widgets.note("Hold and drag the bar to move it."));
        add(widgets.choice("Style", "", SettingsCodec.POWER_STYLE, PowerBar.indexes(Theme.POWER_STYLE_NAMES.length), Theme.POWER_STYLE_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().style;
                    }
                }, false));
        add(widgets.choice("Corners", "", SettingsCodec.POWER_CORNER, PowerBar.indexes(Theme.POWER_CORNER_NAMES.length), Theme.POWER_CORNER_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().corner;
                    }
                }, false));
        joinWhen(widgets.choice("Segment fill", "Step: whole cells. Smooth: the last cell fills part by part", SettingsCodec.POWER_FILL, PowerBar.indexes(Theme.POWER_FILL_NAMES.length), Theme.POWER_FILL_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().fill;
                    }
                }, false), powerRule(Applies.Power.SEGMENTS));
        joinWhen(widgets.slider("Segments per side", "The cells of a segmented bar and of the LED strip", SettingsCodec.POWER_SEGMENTS, Theme.POWER_SEGMENTS_MIN,
                Theme.POWER_SEGMENTS_MAX, Theme.POWER_SEGMENTS_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().segs;
                    }
                }, Widgets.fixed(Theme.POWER_SEGMENTS), Widgets.withUnit("")), powerRule(Applies.Power.SEGMENTS));
        add(widgets.choice("Acceleration colour", "", SettingsCodec.POWER_ACCEL_COLOUR, PowerBar.indexes(Theme.POWER_COLOUR_NAMES.length), Theme.POWER_COLOUR_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().accelColour;
                    }
                }, false));
        add(widgets.choice("Regeneration colour", "", SettingsCodec.POWER_REGEN_COLOUR, PowerBar.indexes(Theme.POWER_COLOUR_NAMES.length), Theme.POWER_COLOUR_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().regenColour;
                    }
                }, false));
        joinWhen(widgets.slider("Regen length", "How far the regeneration band reaches", SettingsCodec.POWER_REGEN_LEN, Theme.POWER_REGEN_ON_MIN, Theme.POWER_REGEN_ON_MAX, Theme.POWER_REGEN_ON_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().regenLen;
                    }
                }, Widgets.fixed(Theme.POWER_REGEN_ON_PCT), Widgets.withUnit(" %")), powerRule(Applies.Power.REGEN_LEN));
        add(widgets.dependent(widgets.slider("Track opacity", "The empty part of the bar, meter or edge", SettingsCodec.POWER_TRACK, Theme.POWER_TRACK_MIN, Theme.POWER_TRACK_MAX, Theme.POWER_TRACK_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().track;
                    }
                }, Widgets.fixed(Theme.POWER_TRACK_DEFAULT), Widgets.withUnit(" %")), powerRule(Applies.Power.TRACK)));
        add(widgets.choice("Show", "Both sides, or one side over the whole length from the start", SettingsCodec.POWER_SHOW, PowerBar.indexes(Theme.POWER_SHOW_NAMES.length),
                Theme.POWER_SHOW_NAMES, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().show;
                    }
                }, false));
        joinWhen(widgets.choice("Colour", "Fixed: each side keeps its colour. Changes with level: the power shifts through amber to the colour at full", SettingsCodec.POWER_COLOUR_MODE,
                PowerBar.indexes(Theme.POWER_COLOUR_MODE_NAMES.length), Theme.POWER_COLOUR_MODE_NAMES, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().levelColour ? 1 : 0;
                    }
                }, false), powerRule(Applies.Power.COLOUR_MODE));
        joinWhen(widgets.choice("Colour at full for power", "Where the power ends, through amber", SettingsCodec.POWER_FULL_COLOUR,
                PowerBar.indexes(Theme.POWER_COLOUR_NAMES.length), Theme.POWER_COLOUR_NAMES, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().fullColour;
                    }
                }, false), powerRule(Applies.Power.COLOUR_FULL_ROWS));
        joinWhen(widgets.choice("Colour at full for charge", "Where the regeneration ends, from your regeneration colour", SettingsCodec.POWER_FULL_REGEN,
                PowerBar.indexes(Theme.POWER_COLOUR_NAMES.length), Theme.POWER_COLOUR_NAMES, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().fullRegen;
                    }
                }, false), powerRule(Applies.Power.COLOUR_FULL_ROWS));
        joinWhen(widgets.note(Theme.POWER_END_ZONED_NOTE), powerRule(Applies.Power.COLOUR_ZONED_NOTE));
        add(group("Pedals"));
        join(widgets.slider("Full bar at", "The accelerator depth that fills the bar", SettingsCodec.POWER_FULL, Theme.POWER_FULL_MIN, Theme.POWER_FULL_MAX, Theme.POWER_FULL_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().full;
                    }
                }, Widgets.fixed(Theme.POWER_FULL_DEFAULT), Widgets.withUnit(" % pedal")));
        join(widgets.choice("Smoothing", "How gently the bar follows the pedal", SettingsCodec.POWER_SMOOTH, PowerBar.indexes(Theme.POWER_SMOOTH_NAMES.length), Theme.POWER_SMOOTH_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().smooth;
                    }
                }, false));
        join(widgets.toggle("Regen strength from brake pedal", "Off: a band at the regen length while the car regenerates", SettingsCodec.POWER_BRAKE, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.powerLook().brake ? 1 : 0;
            }
        }));
        joinWhen(widgets.slider("Full regen at", "The brake depth that fills the regeneration band", SettingsCodec.POWER_BRAKE_FULL, Theme.POWER_BRAKE_FULL_MIN, Theme.POWER_BRAKE_FULL_MAX, Theme.POWER_BRAKE_FULL_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().brakeFull;
                    }
                }, Widgets.fixed(Theme.POWER_BRAKE_FULL), Widgets.withUnit(" % brake")), powerRule(Applies.Power.BRAKE_FULL));
        add(widgets.choice("Regen estimate", "How the regeneration band is sized: Off is the band at the regen length while the car regenerates", SettingsCodec.POWER_REGEN_EST,
                PowerBar.indexes(Theme.POWER_REGEN_EST_NAMES.length), Theme.POWER_REGEN_EST_NAMES, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().regenEst;
                    }
                }, false));
        joinWhen(widgets.slider("Full at", "The slowing, above coasting, that fills the band", SettingsCodec.POWER_REGEN_AFULL, Theme.POWER_REGEN_AFULL_MIN, Theme.POWER_REGEN_AFULL_MAX,
                Theme.POWER_REGEN_AFULL_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().regenAFull;
                    }
                }, Widgets.fixed(Theme.POWER_REGEN_AFULL_DEFAULT), new Widgets.Format() {
                    @Override
                    public String of(long value) {
                        return RegenReadout.fixed(value * Theme.POWER_REGEN_G_STEP, 2) + " g";
                    }
                }), powerRule(Applies.Power.REGEN_TUNE));
        joinWhen(widgets.slider("Lift point", "The pedal depth below which the pedal counts as lifted", SettingsCodec.POWER_REGEN_LIFT, Theme.POWER_REGEN_LIFT_MIN, Theme.POWER_REGEN_LIFT_MAX,
                Theme.POWER_REGEN_LIFT_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().regenLift;
                    }
                }, Widgets.fixed(Theme.POWER_REGEN_LIFT_DEFAULT), Widgets.withUnit(" % pedal")), powerRule(Applies.Power.REGEN_TUNE));
        joinWhen(widgets.slider("Estimate smoothing", "How slowly the measured slowing follows the car", SettingsCodec.POWER_REGEN_TAU, Theme.POWER_REGEN_TAU_MIN, Theme.POWER_REGEN_TAU_MAX,
                Theme.POWER_REGEN_TAU_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().regenTau;
                    }
                }, Widgets.fixed(Theme.POWER_REGEN_TAU_DEFAULT), new Widgets.Format() {
                    @Override
                    public String of(long value) {
                        return RegenReadout.fixed(value * Theme.POWER_REGEN_TAU_UNIT_S, 1) + " s";
                    }
                }), powerRule(Applies.Power.REGEN_TUNE));
        joinWhen(widgets.slider("Car mass", "For the power estimate", SettingsCodec.POWER_REGEN_MASS, Theme.POWER_REGEN_MASS_MIN, Theme.POWER_REGEN_MASS_MAX,
                Theme.POWER_REGEN_MASS_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().regenMass;
                    }
                }, Widgets.fixed(Theme.POWER_REGEN_MASS_DEFAULT), Widgets.withUnit(" kg")), powerRule(Applies.Power.REGEN_POWER));
        joinWhen(widgets.slider("Regen max", "The regeneration power that fills the band", SettingsCodec.POWER_REGEN_KW, Theme.POWER_REGEN_KW_MIN, Theme.POWER_REGEN_KW_MAX,
                Theme.POWER_REGEN_KW_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().regenKw;
                    }
                }, Widgets.fixed(Theme.POWER_REGEN_KW_DEFAULT), Widgets.withUnit(" kW")), powerRule(Applies.Power.REGEN_POWER));
        joinWhen(group("Meter"), powerRule(Applies.Power.METER_GROUP));
        joinWhen(widgets.toggle("Meter labels", "The small labels; the big figure stays", SettingsCodec.POWER_METER_LABELS, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.powerLook().labels ? 1 : 0;
            }
        }), powerRule(Applies.Power.METER_GROUP));
        joinWhen(widgets.toggle("Meter scale marks", "", SettingsCodec.POWER_METER_MARKS, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.powerLook().marks ? 1 : 0;
            }
        }), powerRule(Applies.Power.METER_GROUP));
        joinWhen(widgets.toggle("Meter peak hold", "A marker holds the highest power for a moment, then falls", SettingsCodec.POWER_METER_PEAK, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.powerLook().peak ? 1 : 0;
            }
        }), powerRule(Applies.Power.METER_GROUP));
        // power-meters M9: Glow while rising for the analog meters (RISE_NOTE says so on a look without one); the split circle's cut
        joinWhen(widgets.toggle("Glow while rising", "A bright glow at the leading end while the power rises, fading when it holds", SettingsCodec.POWER_RISE_GLOW, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.powerLook().riseGlow ? 1 : 0;
            }
        }), powerRule(Applies.Power.RISE_GLOW));
        joinWhen(widgets.slider("Rising glow strength", "Brightness of the glow while rising", SettingsCodec.POWER_RISE_STR, Theme.POWER_RISE_STR_MIN, Theme.POWER_RISE_STR_MAX,
                Theme.POWER_RISE_STR_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().riseStr;
                    }
                }, Widgets.fixed(Theme.POWER_RISE_STR_DEFAULT), Widgets.withUnit(" %")), powerRule(Applies.Power.RISE_STRENGTH));
        joinWhen(widgets.note(Theme.POWER_METER_ONLY_NOTE), powerRule(Applies.Power.RISE_NOTE));
        joinWhen(widgets.choice("Split circle cut", "Where the circle is cut: power on the top or on the right", SettingsCodec.POWER_METER_CUT,
                PowerBar.indexes(Theme.POWER_CUT_NAMES.length), Theme.POWER_CUT_NAMES, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().cut;
                    }
                }, false), powerRule(Applies.Power.SPLIT_CUT));
    }

    /**
     * Power bar > Screen: the floating bar on the centre screen. The switch, and under it, while it is on, the Look (only while the HUD has an analog style to
     * follow, M8d, with the note that says why when it has not), the direction, the size and the meter size (SS4).
     */
    private void powerScreen() {
        // After the bar's own Close button, for the rest of the drive (power-float-controls C1a); no drive running, no line
        final LinearLayout closed = widgets.action("Hidden for this drive", "", "Show again", new Runnable() {
            @Override
            public void run() {
                DriveService.showFloatAgain();
                widgets.refreshAll();
            }
        });
        add(closed);
        widgets.watch(new Runnable() {
            @Override
            public void run() {
                closed.setVisibility(DriveService.floatHidden() ? View.VISIBLE : View.GONE);
            }
        });
        add(widgets.toggle("Show on the centre screen", "", SettingsCodec.POWER_FLOAT, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.powerLook().floatOn ? 1 : 0;
            }
        }));
        // The centre screen's own Look (D30): the bar or any meter, whatever the HUD draws
        addWhen(widgets.choice("Look on the centre screen", "Bar or an analog meter; the HUD keeps its own", SettingsCodec.POWER_SCREEN_LOOK, screenLookIds(), screenLookNames(), new Widgets.Value() {
            @Override
            public long get() {
                return prefs.powerLook().screenLook;
            }
        }, false), powerRule(Applies.Power.SCREEN_LOOK));
        addWhen(widgets.choice("Direction on the screen", "Horizontal grows right, vertical grows up", SettingsCodec.POWER_ORIENT, PowerBar.indexes(Theme.POWER_ORIENT_NAMES.length), Theme.POWER_ORIENT_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().orient;
                    }
                }, false), powerRule(Applies.Power.SCREEN_ROWS));
        addWhen(widgets.slider("Length on the screen", "Share of the screen's width", SettingsCodec.POWER_LEN, Theme.POWER_LEN_DP_MIN, Theme.POWER_LEN_DP_MAX, Theme.POWER_LEN_DP_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().len;
                    }
                }, Widgets.fixed(Theme.POWER_LEN_DP_DEFAULT), Shares.ofWidth(windowDp())), powerRule(Applies.Power.SCREEN_ROWS));
        addWhen(widgets.slider("Thickness on the screen", "", SettingsCodec.POWER_THICK, Theme.POWER_THICK_DP_MIN, Theme.POWER_THICK_DP_MAX, Theme.POWER_THICK_DP_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().thick;
                    }
                }, Widgets.fixed(Theme.POWER_THICK_DP_DEFAULT), Widgets.withUnit(" dp")), powerRule(Applies.Power.SCREEN_ROWS));
        addWhen(widgets.toggle("Stand out", "A soft dark glow around every part so it reads over any background.", SettingsCodec.POWER_STAND,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().stand ? 1 : 0;
                    }
                }), powerRule(Applies.Power.SCREEN_ROWS));
        joinWhen(widgets.toggle("Adjust", "Set how strong the glow is and when the outline shows", SettingsCodec.POWER_STAND_ADJUST,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().standAdjust ? 1 : 0;
                    }
                }), powerRule(Applies.Power.STAND_ADJUST));
        joinWhen(widgets.slider("Glow strength", "100 % is the standard glow", SettingsCodec.POWER_STAND_GLOW, Theme.POWER_GLOW_MIN, Theme.POWER_GLOW_MAX, Theme.POWER_GLOW_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().glowPct;
                    }
                }, Widgets.fixed(Theme.POWER_GLOW_DEFAULT), Widgets.withUnit(" %")), powerRule(Applies.Power.STAND_ROWS));
        joinWhen(widgets.choice("Outline", "Where needed: only on colours that are hard to see over the glow", SettingsCodec.POWER_STAND_OUTLINE,
                PowerBar.indexes(Theme.POWER_OUTLINE_NAMES.length), Theme.POWER_OUTLINE_NAMES, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().outlineMode;
                    }
                }, false), powerRule(Applies.Power.STAND_ROWS));
        addWhen(widgets.slider("Visibility on the screen", "Makes faint parts stronger: track, scale, glass, dim zones. The moving fill and your colours stay the same.", SettingsCodec.POWER_VIS_SCREEN, Theme.POWER_VIS_MIN, Theme.POWER_VIS_MAX, Theme.POWER_VIS_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().visCentre;
                    }
                }, Widgets.fixed(Theme.POWER_VIS_SCREEN_DEFAULT), Widgets.withUnit(" %")), powerRule(Applies.Power.VIS_SCREEN));
        addWhen(widgets.slider("Opacity on the screen", "How see-through the whole bar or meter is: fills, marks, text, glow. Visibility stays as set.", SettingsCodec.POWER_OP_SCREEN, Theme.ITEM_OPACITY_MIN, Theme.ITEM_OPACITY_MAX, Theme.ITEM_OPACITY_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().opCentre;
                    }
                }, Widgets.fixed(Theme.ITEM_OPACITY_DEFAULT), Widgets.withUnit(" %")), powerRule(Applies.Power.SCREEN_ROWS));
        addWhen(widgets.slider("Meter size on the screen", "", SettingsCodec.POWER_METER_SIZE, Theme.POWER_METER_SIZE_MIN, Theme.POWER_METER_SIZE_MAX, Theme.POWER_METER_SIZE_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().meterSize;
                    }
                }, Widgets.fixed(Theme.POWER_METER_SIZE_DEFAULT), Widgets.withUnit(" dp")), powerRule(Applies.Power.SCREEN_METER));
        widgets.watch(floatTileRefresh);
        // The common position control for the floating bar, whichever form shows (fine-position F1, F2 O7, F11, F12): the keys and the pixel round trip of its drag
        PositionPad screenPad = screenPad(PositionTargets.ITEM_POWER, new PositionPad.Source() {
            @Override
            public PositionTarget get() {
                return new PositionTargets.Floating(PositionTargets.store(prefs), floatRoom());
            }
        });
        LinearLayout wide = widgets.wide("Position on the screen", "Where the floating bar rests, in pixels of the free area. The bar moves live as you adjust.", screenPad.view());
        screenPad.subtitle(Widgets.subOf(wide), "In HUD pixels from the visible area's edges.", "Where the floating bar rests, in pixels of the free area. The bar moves live as you adjust.");
        add(wide);
    }

    /**
     * Power bar > HUD (hud-edge-glow B2): the bar on the HUD. The switch, and under it, while it is on, the Look, the direction and the size; the edge looks' own
     * rows only on an edge look (Strength and Reach only on a glow look), the meter size only on a meter look (SS4).
     */
    private void powerHud() {
        add(widgets.toggle("Show on the HUD", "", SettingsCodec.POWER_HUD, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.powerLook().hudOn ? 1 : 0;
            }
        }));
        joinWhen(widgets.choice("Look on the HUD", "Bar, edge glow or an analog meter", SettingsCodec.POWER_HUD_LOOK, PowerBar.indexes(Theme.POWER_LOOK_NAMES.length), Theme.POWER_LOOK_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().hudLook;
                    }
                }, false), powerRule(Applies.Power.HUD_ROWS));
        joinWhen(widgets.choice("Direction on the HUD", "", SettingsCodec.POWER_HUD_ORIENT, PowerBar.indexes(Theme.POWER_ORIENT_NAMES.length), Theme.POWER_ORIENT_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().hudOrient;
                    }
                }, false), powerRule(Applies.Power.HUD_ROWS));
        joinWhen(widgets.slider("Length on the HUD", "Share of the HUD's width", SettingsCodec.POWER_HUD_LEN, Theme.POWER_HUD_LEN_MIN, Theme.POWER_HUD_LEN_MAX, Theme.POWER_HUD_LEN_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().hudLen;
                    }
                }, Widgets.fixed(Theme.POWER_HUD_LEN_DEFAULT), Shares.ofWidth(Theme.HUD_WIDTH_PX)), powerRule(Applies.Power.HUD_ROWS));
        joinWhen(widgets.slider("Thickness on the HUD", "", SettingsCodec.POWER_HUD_THICK, Theme.POWER_HUD_THICK_MIN, Theme.POWER_HUD_THICK_MAX, Theme.POWER_HUD_THICK_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().hudThick;
                    }
                }, Widgets.fixed(Theme.POWER_HUD_THICK_DEFAULT), Widgets.withUnit(" px")), powerRule(Applies.Power.HUD_ROWS));
        joinWhen(widgets.slider("Meter size on the HUD", "", SettingsCodec.POWER_METER_HUD_SIZE, Theme.POWER_METER_HUD_MIN, Theme.POWER_METER_HUD_MAX, Theme.POWER_METER_HUD_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().meterHud;
                    }
                }, Widgets.fixed(Theme.POWER_METER_HUD_DEFAULT), Widgets.withUnit(" px")), powerRule(Applies.Power.HUD_METER));
        joinWhen(widgets.slider("Visibility on the HUD", "Makes faint parts stronger: track, scale, glass, dim zones. The moving fill and your colours stay the same.", SettingsCodec.POWER_VIS_HUD, Theme.POWER_VIS_MIN, Theme.POWER_VIS_MAX, Theme.POWER_VIS_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().visHud;
                    }
                }, Widgets.fixed(Theme.POWER_VIS_HUD_DEFAULT), Widgets.withUnit(" %")), powerRule(Applies.Power.VIS_HUD));
        joinWhen(widgets.slider("Opacity on the HUD", "How see-through the whole bar, meter or edge band is: fills, marks, text, glow. Visibility stays as set.", SettingsCodec.POWER_OP_HUD, Theme.ITEM_OPACITY_MIN, Theme.ITEM_OPACITY_MAX, Theme.ITEM_OPACITY_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().opHud;
                    }
                }, Widgets.fixed(Theme.ITEM_OPACITY_DEFAULT), Widgets.withUnit(" %")), powerRule(Applies.Power.HUD_ROWS));
        joinWhen(widgets.choice("Edge", "Top or bottom. Two edges: the acceleration band is on this edge, the regeneration on the other", SettingsCodec.POWER_EDGE,
                PowerBar.indexes(Theme.POWER_EDGE_NAMES.length), Theme.POWER_EDGE_NAMES, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().edgeAt;
                    }
                }, false), edgeRule(Applies.Edge.AT));
        joinWhen(widgets.slider("Edge thickness", "How thick the band is", SettingsCodec.POWER_EDGE_THICK, Theme.POWER_EDGE_THICK_MIN, Theme.POWER_EDGE_THICK_MAX,
                Theme.POWER_EDGE_THICK_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().edgeThick;
                    }
                }, Widgets.fixed(Theme.POWER_EDGE_THICK_DEFAULT), Widgets.withUnit(" px")), edgeRule(Applies.Edge.THICK));
        joinWhen(widgets.slider("Edge length", "How much of the edge the band covers", SettingsCodec.POWER_EDGE_LEN, Theme.POWER_EDGE_LEN_MIN, Theme.POWER_EDGE_LEN_MAX,
                Theme.POWER_EDGE_LEN_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().edgeLen;
                    }
                }, Widgets.fixed(Theme.POWER_EDGE_LEN_DEFAULT), Widgets.withUnit(" %")), edgeRule(Applies.Edge.LEN));
        joinWhen(widgets.slider("Edge position", "Slides the band along the edge, from the centre", SettingsCodec.POWER_EDGE_POS, Theme.POWER_EDGE_POS_MIN,
                Theme.POWER_EDGE_POS_MAX, Theme.POWER_EDGE_POS_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().edgePos;
                    }
                }, Widgets.fixed(Theme.POWER_EDGE_POS_DEFAULT), Widgets.withUnit(" %")), edgeRule(Applies.Edge.POS));
        joinWhen(widgets.slider("Glow strength", "Brightness of the glow", SettingsCodec.POWER_EDGE_STR, Theme.POWER_EDGE_STR_MIN,
                Theme.POWER_EDGE_STR_MAX, Theme.POWER_EDGE_STR_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().edgeStr;
                    }
                }, Widgets.fixed(Theme.POWER_EDGE_STR_DEFAULT), Widgets.withUnit(" %")), edgeRule(Applies.Edge.STRENGTH));
        joinWhen(widgets.slider("Glow reach", "How far the glow spreads from the band", SettingsCodec.POWER_EDGE_REACH, Theme.POWER_EDGE_REACH_MIN,
                Theme.POWER_EDGE_REACH_MAX, Theme.POWER_EDGE_REACH_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.powerLook().edgeReach;
                    }
                }, Widgets.fixed(Theme.POWER_EDGE_REACH_DEFAULT), Widgets.withUnit(" %")), edgeRule(Applies.Edge.REACH));
        joinWhen(widgets.action("Reset position", "", "Back to the centre", new Runnable() {
            @Override
            public void run() {
                resetEdgePosition();
            }
        }), edgeRule(Applies.Edge.RESET));
        // The common position control for the bar on the HUD, in the mode the HUD shows now and live on it (fine-position F10, F12)
        HudPosition position = new HudPosition(this, prefs, widgets, new HudPosition.Item() {
            @Override
            public int get() {
                return PositionTargets.ITEM_POWER;
            }
        }, true, powerRule(Applies.Power.HUD_ROWS), new Runnable() {
            @Override
            public void run() {
            }
        }, layoutOpener(), new PositionPad.Source() {
            @Override
            public PositionTarget get() {
                return new PositionTargets.Floating(PositionTargets.store(prefs), floatRoom());
            }
        }, false, "");
        LinearLayout positionCard = widgets.wide("Position", "In HUD pixels from the visible area's edges.", position.body(null), position.title());
        position.control().subtitle(Widgets.subOf(positionCard), "In HUD pixels from the visible area's edges.", "Where the floating bar rests, in pixels of the free area.");
        joinWhen(positionCard, powerRule(Applies.Power.HUD_ROWS));
        add(widgets.note("Also on Display › Layout for every HUD mode."));
    }

    /** The quick button: on or off, and which item sits in each of the eight slots (DECISIONS S14, S67). */
    private void quick() {
        lead(widgets.note("A floating button opens a panel of one-tap changes. Drag it to move it to an edge. The rail has a Quick button too."));
        lead(widgets.toggle("Show the quick button", "", SettingsCodec.QUICK_ON, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.quickOn() ? 1 : 0;
            }
        }));
        String[] names = new String[SettingsCodec.QUICK_SLOTS.length];
        for (int i = 0; i < names.length; i++) {
            names[i] = "Item " + (i + 1);
        }
        join(widgets.dependent(widgets.cycleGrid("Items", names, new Widgets.Name() {
            @Override
            public String of(int slot) {
                return QuickItems.slotLabel(prefs.quickSlots()[slot]);
            }
        }, QuickItems.slotOptions(), new Widgets.Name() {
            @Override
            public String of(int val) {
                return QuickItems.slotLabel(val);
            }
        }, new Widgets.Name() {
            @Override
            public String of(int slot) {
                return String.valueOf(prefs.quickSlots()[slot]);
            }
        }, new Widgets.Pick() {
            @Override
            public void to(int slot, int value) {
                int[] slots = prefs.quickSlots();
                QuickItems.pick(slots, slot, value);
                prefs.setQuickSlots(slots);
            }
        }, SettingsCodec.QUICK_SLOTS), new Dependents.Rule() {
            @Override
            public boolean applies() {
                return Applies.quickItems(prefs.quickOn());
            }
        }));
    }

    private void about() {
        stopNotifLine();
        // Entering About starts the tap count again (S152 O6)
        if (!refreshing) {
            devMode.reset();
            devHint = "";
        }
        add(aboutHead());
        devHintView = Ui.text(this, devHint, false, true);
        add(devHintView);
        // Theme moved here from the Overlay page (V1): it is the app's look, and no section's setting
        add(widgets.choice("Appearance", "", SettingsCodec.THEME, new long[] {Theme.THEME_FOLLOW, Theme.THEME_DARK, Theme.THEME_LIGHT},
                new String[] {"Follow car", "Always dark", "Always light"}, new Widgets.Value() {
                    @Override
                    public long get() {
                        return options().theme;
                    }
                }, false));
        View uiSizeRow = widgets.sizeRow(Theme.UI_SIZE_LABEL, Theme.UI_SIZE_NOTE, Theme.UI_SIZE_NAMES, sizeNow, new Widgets.Apply() {
            @Override
            public void to(long index) {
                pickSize((int) index);
            }
        });
        uiSizeRow.setVisibility(View.GONE);
        add(uiSizeRow);
        chargeAbout = new ChargeAbout(this, prefs, new ChargeAbout.Wanted() {
            @Override
            public boolean now() {
                return SettingsPages.chargeRowsWanted(page, wizardOn, whatsNewShown, windowFocused);
            }
        });
        add(chargeAbout.build());
        chargeAbout.start();
        updateCard = new UpdateCard(this);
        add(updateCard.build());
        add(Ui.button(this, "What's new", false, new Runnable() {
            @Override
            public void run() {
                showWhatsNew();
            }
        }));
        add(Ui.button(this, Theme.SPRINT_NOTICE_ABOUT_ROW, false, new Runnable() {
            @Override
            public void run() {
                showSprintNotice();
            }
        }));
        add(widgets.action("Settings", "Reset keeps the rail's place and the HUD sign's place.", "Reset all settings", new Runnable() {
            @Override
            public void run() {
                widgets.changing("Reset all settings", SettingsCodec.RESET_KEYS);
                prefs.resetSettings();
                widgets.refreshAll();
            }
        }));
        add(widgets.choice("Drive notification", "Silent may not show in the car's notification list", SettingsCodec.DRIVE_NOTIF_QUIET,
                new long[] {0, 1}, new String[] {"With sound", "Silent"}, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.driveNotifQuiet() ? 1 : 0;
                    }
                }, true));
        add(screenLines());
        add(widgets.note("Speed limits come from the map in this app, and the car's own speed. The warning follows the "
                + "settings you choose here."));
        add(widgets.wide(AboutCredits.LICENCE_TITLE, "", widgets.note(AboutCredits.LICENCE)));
        add(widgets.wide(AboutCredits.SAFETY_TITLE, "", widgets.note(AboutCredits.SAFETY)));
        add(widgets.wide(AboutCredits.AFFILIATION_TITLE, "", widgets.note(AboutCredits.AFFILIATION)));
        rightFrom = joins.size();
        add(widgets.wide(AboutCredits.CREDITS_TITLE, "", Ui.text(this, AboutCredits.all(), false, true)));
        if (prefs.devMode()) {
            add(widgets.action(DevMode.OFF_LABEL, DevMode.NOTE, "Turn off", new Runnable() {
                @Override
                public void run() {
                    driverTest().leave();
                    driverTest().detach();
                    prefs.setDevMode(false);
                    refreshAbout();
                }
            }));
            content.addView(Ui.divider(this), Ui.dividerAt(this));
            joins.add(true);
            join(widgets.toggle(DevMode.KEEP_LABEL, DevMode.KEEP_NOTE, AppPrefs.KEEP_SIGN, new Widgets.Value() {
                @Override
                public long get() {
                    return prefs.keepSign() ? 1 : 0;
                }
            }));
            join(widgets.toggle(DevMode.KEEP_CHECKS_LABEL, DevMode.KEEP_CHECKS_NOTE, AppPrefs.KEEP_CHECKS, new Widgets.Value() {
                @Override
                public long get() {
                    return prefs.keepChecks() ? 1 : 0;
                }
            }));
            join(widgets.toggle(DevMode.TEST_BUILDS_LABEL, DevMode.TEST_BUILDS_NOTE, AppPrefs.TEST_BUILDS, new Widgets.Value() {
                @Override
                public long get() {
                    return prefs.testBuilds() ? 1 : 0;
                }
            }));
            join(driverTest().row());
            join(notifLine());
            join(metricsView());
            join(storageView());
        }
    }

    /**
     * A size chip tapped (U21): the previews stop, the size is stored, and the stored change makes this screen again once, on the App page at the top. The
     * choice is no Undo entry and shows no Saved pill (U21a 3).
     */
    private void pickSize(int index) {
        if (index == sizeNow) {
            return;
        }
        player.stopPreview();
        visual.hide();
        powerPreview.stop();
        prefs.setUiSize(index);
        onStoredChange();
    }

    /** Another screen takes over from About (What's new, the setup): the test window and its watch end, as when another page opens (DD4). */
    private void leaveDriverTest() {
        if (driver != null) {
            driver.leave();
            driver.detach();
        }
    }

    private DriverScreenTest driverTest() {
        if (driver == null) {
            driver = new DriverScreenTest(this, (DisplayManager) getSystemService(Context.DISPLAY_SERVICE));
        }
        return driver;
    }

    /** The logo beside the app's name and the version line (S118): the tile at LOGO_ABOUT_DP; the version line is the developer-mode switch. */
    private View aboutHead() {
        LinearLayout row = Ui.row(this);
        row.addView(Ui.logo(this, Ui.dp(this, Theme.LOGO_ABOUT_DP)));
        LinearLayout words = Ui.column(this);
        TextView name = Ui.text(this, "Zker Hub Link", true, false);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        words.addView(name);
        words.addView(versionLine());
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP);
        at.leftMargin = Ui.dp(this, Theme.SPACE_XL_DP);
        row.addView(words, at);
        return row;
    }

    /** The version line: 7 quick taps turn developer mode on, with a hint from the 3rd (S140). */
    private View versionLine() {
        TextView t = Ui.text(this, "Version " + AppBuild.LABEL + " (build " + AppBuild.CODE + ") · read only app on the car", true, false);
        t.setMinHeight(Ui.dp(this, Theme.APP_TOUCH_DP));
        t.setContentDescription("Version " + AppBuild.LABEL + ". Tap 7 times for developer mode.");
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DevMode.Result r = devMode.tap(SystemClock.elapsedRealtime(), prefs.devMode());
                devHint = r.hint;
                if (r.turnedOn) {
                    prefs.setDevMode(true);
                    refreshAbout();
                } else if (devHintView != null) {
                    devHintView.setText(devHint);
                }
            }
        });
        return t;
    }

    /** About again, where a tap or the switch changed what it shows; the tap count is kept. */
    private void refreshAbout() {
        refreshing = true;
        open(SettingsPages.ABOUT);
        refreshing = false;
    }

    /** All versions, over the Settings screen; Close and Back return to About. */
    private void showWhatsNew() {
        leaveDriverTest();
        whatsNewShown = true;
        stopNotifTick();
        setContentView(WhatsNewView.build(this, null, AppBuild.LABEL, false, new Runnable() {
            @Override
            public void run() {
                closeWhatsNew();
            }
        }));
    }

    /** The Sprint safety notice to read again (SP43): it takes What's new's place in this screen (the same leaving and marking), with Close alone, and stores nothing. */
    private void showSprintNotice() {
        showWhatsNew();
        setContentView(SprintNoticeView.build(this, false, null, new Runnable() {
            @Override
            public void run() {
                closeWhatsNew();
            }
        }));
    }

    private void closeWhatsNew() {
        whatsNewShown = false;
        build();
    }

    /** The last screen metrics the home and Settings screens saw (DN2), selectable so it can be read off the car. */
    private View metricsView() {
        TextView t = Ui.text(this, MetricsLog.text(), false, true);
        t.setTextIsSelectable(true);
        return t;
    }

    /** App internal storage and cache usage breakdown, shown on About in developer mode. */
    private View storageView() {
        Context ctx = this;
        TextView t = Ui.text(this, StorageInfo.summary(ctx.getFilesDir(), ctx.getCacheDir()), false, true);
        t.setTextIsSelectable(true);
        return t;
    }

    /** The notification readout (N1): read now, then every NOTIF_PROBE while About is shown; readoutWanted() decides every start and stop, and the tick checks it on each run. */
    private View notifLine() {
        stopNotifLine();
        notifLine = Ui.text(this, NotifyReader.read(this), false, true);
        notifLine.setTextIsSelectable(true);
        notifWatch = new Anim.Every(Theme.Timing.NOTIF_PROBE, new Runnable() {
            @Override
            public void run() {
                // About left for another page or the setup (those are pinned whole): the next tick ends it
                if (!readoutWanted()) {
                    stopNotifTick();
                } else if (notifLine != null) {
                    notifLine.setText(NotifyReader.read(SettingsActivity.this));
                }
            }
        });
        if (readoutWanted()) {
            notifWatch.start();
        }
        return notifLine;
    }

    private void stopNotifLine() {
        if (chargeAbout != null) {
            chargeAbout.stop();
        }
        if (updateCard != null) {
            updateCard.stop();
        }
        if (notifWatch != null) {
            notifWatch.stop();
            notifWatch = null;
        }
        notifLine = null;
    }

    /** Pause ends the tick and keeps the line; the page is not rebuilt (N1c). */
    private void stopNotifTick() {
        if (chargeAbout != null) {
            chargeAbout.stop();
        }
        if (updateCard != null) {
            updateCard.stop();
        }
        if (notifWatch != null) {
            notifWatch.stop();
        }
    }

    /** The one rule for the tick (N1d): About open, developer mode on, no setup, no What's new, the window focused. */
    private boolean readoutWanted() {
        return SettingsPages.readoutWanted(page, prefs.devMode(), wizardOn, whatsNewShown, windowFocused);
    }

    /** Resume, focus gain and the setup or What's new closing start the tick on the line About shows, only when wanted (N1c, N1d); the timer starts once, however often this runs. */
    private void startNotifTick() {
        if (chargeAbout != null) {
            chargeAbout.start();
        }
        if (readoutWanted() && notifLine != null && notifWatch != null) {
            notifLine.setText(NotifyReader.read(this));
            notifWatch.start();
        }
    }

    /** One selectable line per display, from the real metrics (App Lab spoofs Build); the font scale only on this activity's display. */
    private View screenLines() {
        LinearLayout c = Ui.column(this);
        c.addView(Ui.text(this, "Screen", true, false));
        DisplayManager dm = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        View attached = content;
        int here = attached.getDisplay() == null ? -1 : attached.getDisplay().getDisplayId();
        for (Display d : dm.getDisplays()) {
            DisplayMetrics m = new DisplayMetrics();
            d.getRealMetrics(m);
            float font = d.getDisplayId() == here ? getResources().getConfiguration().fontScale : -1f;
            TextView t = Ui.text(this, ScreenInfo.line(d.getDisplayId(), d.getName(), m.widthPixels, m.heightPixels, m.densityDpi, font),
                    false, true);
            t.setTextIsSelectable(true);
            c.addView(t);
        }
        windowLine = Ui.text(this, "", false, true);
        windowLine.setTextIsSelectable(true);
        c.addView(windowLine);
        // After the page is laid out, so the window's size is the real one (F2)
        scroll.post(new Runnable() {
            @Override
            public void run() {
                refreshWindowLine();
            }
        });
        return c;
    }

    /** The app window's content size and system-bar insets, read now (F2); the numbers are in dp. */
    private void refreshWindowLine() {
        if (windowLine == null) {
            return;
        }
        View area = window;
        int[] bars = RailWindow.barInsets(this);
        Configuration conf = getResources().getConfiguration();
        windowLine.setText(ScreenInfo.windowLine(area.getWidth(), area.getHeight(), bars[0], bars[1], bars[2], bars[3],
                getResources().getDisplayMetrics().densityDpi, conf.fontScale));
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        RailWindow.restoreDensity(getResources(), createDensity, createDensityDpi);
        logMetrics("config");
        onStoredChange();
        refreshWindowLine();
        if (!wizardOn && !whatsNewShown && !noticeShown && scroll != null && builtMetricsDiffer()) {
            // The density or the font scale moved (DN2): every view is made again, on the open page at the scroll it had
            int y = scroll.getScrollY();
            build();
            restoreScroll(y);
            return;
        }
        // The window's size changed: the page is shaped again and every row measures again and plans from its new width
        if (wizardOn) {
            if (wizard != null) {
                wizard.reflow(windowDp());
            }
        } else if (content != null && second != null && scroll != null) {
            reflow();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        AppStart.started();
        // Back in front: the open page holds the sign again (sign-fade SF4); onStop let it go
        SignHold.set(SignHold.screenPage(page), SignHold.hudPage(page));
    }

    @Override
    protected void onResume() {
        super.onResume();
        AppStart.resumed(this, null);
        prefs.listen(changed);
        onStoredChange();
        DriveService.watchFloat(new Runnable() {
            @Override
            public void run() {
                widgets.refreshAll();
            }
        });
        startNotifTick();
        if (hudShown) {
            hud.show();
        }
        if (layoutShown) {
            layout.show();
        }
        if (driver != null && page == SettingsPages.ABOUT) {
            driver.resume();
        }
    }

    /** The notification readout runs only while this window has the focus; onPause and onDestroy end it for good (a recreate leaves no tick behind) (N1, N1a). */
    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        windowFocused = focus;
        if (focus) {
            startNotifTick();
        } else {
            stopNotifTick();
        }
    }

    @Override
    protected void onPause() {
        stopNotifTick();
        prefs.unlisten(changed);
        DriveService.watchFloat(null);
        RegenReadout.shared().unlisten(regenListener);
        widgets.stop();
        player.stopPreview();
        visual.hide();
        turn.stop();
        bsm.stop();
        hud.stop();
        layout.stop();
        cam.stop();
        maps.stop();
        if (driver != null) {
            driver.leave();
        }
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        // A size change reopens at the top; a page named while it was pending is the page it opens (U21a 5, 7)
        int keptPage = pendingPage >= 0 ? pendingPage : page;
        out.putDoubleArray(STATE, Recreate.settings(keptPage, sizeRecreating ? 0 : wizardOn ? settingsScroll : scroll.getScrollY()));
        out.putDoubleArray(STATE_FEATURE, Recreate.featureState(pendingPage >= 0 ? SettingsPages.featureOf(pendingPage) : feature));
        out.putDoubleArray(STATE_WIZARD, wizardOn ? wizard.state(settingsScroll) : Recreate.wizardOff());
        out.putDoubleArray(STATE_NOTICE, new double[] {noticeShown ? 1 : 0, noticeAsk ? 1 : 0});
    }

    /** The setup's test chime and timers end when the screen is covered or left (S135a O5, S150 C1). */
    private void stopWizard() {
        if (wizardOn) {
            wizard.stop();
        }
    }

    @Override
    protected void onStop() {
        visual.hide();
        turn.stop();
        bsm.stop();
        stopWizard();
        AppStart.stopped(this);
        super.onStop();
        SignHold.clear();
    }

    @Override
    protected void onDestroy() {
        stopNotifLine();
        visual.hide();
        turn.stop();
        bsm.stop();
        hud.stop();
        layout.stop();
        cam.stop();
        maps.stop();
        if (driver != null) {
            driver.leave();
            driver.detach();
        }
        super.onDestroy();
    }
}
