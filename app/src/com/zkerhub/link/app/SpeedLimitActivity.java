package com.zkerhub.link.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/**
 * The Speed Limit screen (DECISIONS S46, S47 F1-F8, F27; S48 G12; S61): opening it starts the drive, and it shows whether
 * the drive runs, the chime switch and test, a Settings button and the data credits, in cards on one grid (D-B, B3). The HUD page moved into Settings
 * (S64). The drive itself lives in {@link DriveService}; this screen only reads whether it runs, so it shows "Stopped"
 * after the process was killed. The colours are the Zker Hub brand tokens, day or night (S65).
 */
public final class SpeedLimitActivity extends Activity {
    /** The permission request that comes with Start, and the one from the "Allow location" button. */
    private static final int REQUEST_WITH_START = 1;
    private static final int REQUEST_BUTTON = 2;
    private static final String FINE = "android.permission.ACCESS_FINE_LOCATION";
    private static final String COARSE = "android.permission.ACCESS_COARSE_LOCATION";
    private static final String STATE = "page and scroll";
    /** The system's page for one app (its permissions and info). */
    private static final String APP_INFO = "android.settings.APPLICATION_DETAILS_SETTINGS";

    private ScrollView scroll;
    /** The drive chip in the title row (U14, U26), what it shows now, and the Car readings card's chip while a watch runs. */
    private TextView status;
    private String statusShown = "";
    private int statusState = -1;
    private TextView watchChip;
    private boolean watchOn;
    private TextView hudStatus;
    private TextView powerStatus;
    private TextView signalStatus;
    private TextView note;
    private TextView location;
    private TextView besideAllow;
    /** The Gear tones card (U27): the tone summary (tap to open the page) and the switch; the Charging card's line (charge-tracker C4). */
    private TextView gearLine;
    private TextView chargeLine;
    private TextView chargeDetail;
    private TextView chargeHead;
    private ChargeFigures chargeFigures;
    private ChargeCardChart chargeChart;
    private ChargeStatus chargeStatus;
    /** The Sprint card's quick choices, 0-60 and 0-100. */
    private TextView[] quick;
    private int quickMarks = -1;
    /** Whether the Charging card was built big (home-cards HC8): a change of it builds the page again once. */
    private boolean chargeBig;
    private SwitchView gearSwitch;
    /** The Speed limit card's switches (U27b) beyond the chime and the HUD, and the line that says the warning is off. */
    private SwitchView screenSwitch;
    private SwitchView hudSwitch;
    private SwitchView visualSwitch;
    private SwitchView speedCamSwitch;
    private SwitchView speedCamChimeSwitch;
    private TextView warnOff;
    /** Allow location: its row, and whether the row is shown now (it goes once the permission is granted). */
    private ChoiceRow allowRow;
    private boolean allowShown;
    /** The switches of the hub: the chime, the power bar on the centre screen and on the HUD, the turn signals and blind spot alert on the HUD. */
    private SwitchView chimeSwitch;
    private SwitchView centreSwitch;
    private SwitchView powerHudSwitch;
    private SwitchView signalsSwitch;
    private SwitchView bsmSwitch;
    private TextView bsmLine;
    /** The car graphics controls (S130): step text, instruction and the Next, Back and Hide buttons; shown only in that mode. */
    private TextView checkButton;
    /** The last tap on the check button found no HUD display (its button is red until the next tap or a resume), and the state its button shows now. */
    private boolean noDisplay;
    private int checkShown = -1;
    private TextView carHelp;
    private TextView carHide;
    private ChoiceRow carRow;
    private final CarFeed carFeed = CarFeed.real();
    private double carKmh = Double.NaN;
    private Event.Gear carGear = Event.Gear.UNKNOWN;
    private AppPrefs prefs;
    private ChimePlayer player;
    private Anim.Every refresher;
    private boolean night;
    /** One recreate for one change of day or night (S89a). */
    private final Recreate again = new Recreate();
    private int opacity;
    private String noteText = "";
    /** One per screen: starts the drive when the screen comes to the front and on return from a permission screen (S61, S120d). */
    private final OpenStart open = new OpenStart();
    private final StartRetry startRetry = new StartRetry(Anim.poster(), new Anim.Delay() {
        @Override
        public long ms() {
            return Theme.Timing.START_RETRY.ms;
        }
    }, new StartRetry.Wanted() {
        @Override
        public boolean now() {
            return OpenStart.startNow(OpenStart.stopped(), OpenStart.exited(), DriveService.running());
        }
    }, new StartRetry.Attempt() {
        @Override
        public boolean start() {
            return AppStart.startDrive(SpeedLimitActivity.this, DriveService.ACTION_START);
        }
    });
    /** True once this process has made a screen, so a saved state then means a recreate and not a restore after a kill. */
    private static boolean screenShown;
    /** This screen was recreated, not brought to the front: its first onStart starts nothing. */
    private boolean recreated;
    /** The screen left for the overlay settings, so its return is not a new open. */
    private boolean trip;
    /** Developer mode and the window size (dp) as the page was built; a change of either builds it again, keeping the scroll. */
    private boolean devShown;
    private int laidW;
    private int laidColumns;
    private int laidH;
    private float createDensity;
    private int createDensityDpi;
    private float laidDensity;
    private float laidFont;
    /** What's new is waiting for the first parked open after an update, and is showing now. */
    private String whatsNewSince;
    private boolean whatsNewOpen;
    private boolean whatsNewPending;
    private String whatsNewFrom;
    private static final String WN_OPEN = "whats new open";
    /** The Sprint safety notice is showing in place of the page (SP43, SP45 O2); kept through a recreate and every page build, so a day or night change does not drop it. */
    private boolean noticeOpen;
    private static final String NOTICE_OPEN = "sprint notice open";

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        createDensity = dm.density;
        createDensityDpi = dm.densityDpi;
        recreated = !OpenStart.cameToFront(saved != null, screenShown);
        screenShown = true;
        if (saved == null) {
            // Opened from outside: a start is wanted again after an Exit (S186c)
            OpenStart.launched();
        }
        logMetrics("create");
        prefs = new AppPrefs(this);
        chargeStatus = new ChargeStatus(this);
        player = new ChimePlayer(this);
        applyTheme();
        // What's new (S139, S150 P9): decided before anything else is stored; shown on the first parked open, not over a drive that starts
        WhatsNew.Plan plan = WhatsNew.plan(prefs.lastSeen(), prefs.anyStored(), AppBuild.LABEL);
        if (plan.store != null) {
            prefs.setLastSeen(plan.store);
        }
        whatsNewFrom = prefs.lastSeen();
        whatsNewPending = plan.show && (saved == null || saved.getBoolean(WN_OPEN));
        noticeOpen = saved != null && saved.getBoolean(NOTICE_OPEN);
        buildPage();
        restoreScroll(Recreate.scrollY(saved == null ? null : saved.getDoubleArray(STATE)));
        refresher = new Anim.Every(Theme.Timing.PAGE_REFRESH, new Runnable() {
            @Override
            public void run() {
                refresh();
                // The first tick after coming to the front, once the overlay and location screens are done (S135a O3)
                if (open.wizardTurn()) {
                    openWizardFirst(false);
                }
            }
        });
    }

    private void applyTheme() {
        Options o = prefs.options();
        night = Theme.nightFor(o.theme, getResources().getConfiguration().uiMode);
        opacity = o.opacity;
        Theme.apply(night, opacity);
    }

    /** A button in a wrapping row: it keeps the width of its label (S79). */
    private TextView button(ChoiceRow into, String s, boolean filled, Runnable action) {
        TextView b = Ui.button(this, s, filled, action);
        into.addView(b);
        return b;
    }

    /** The Sprint card's line and the last answer of Arm. */
    private TextView sprintLine;
    private String sprintNote = "";

    private ChoiceRow buttons(LinearLayout into) {
        ChoiceRow row = new ChoiceRow(this);
        into.addView(row, Ui.below(this, Theme.WINDOW_WRAP));
        return row;
    }

    private TextView label(LinearLayout into, String s, boolean primary, boolean muted) {
        TextView t = Ui.text(this, s, primary, muted);
        into.addView(t, Ui.below(this, -1));
        return t;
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

    private void buildPage() {
        RailWindow.paintBars(this);
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Theme.pageBg);
        // The system bars take their room from the scroll view, so nothing sits under them
        scroll.setFitsSystemWindows(true);
        LinearLayout page = Ui.column(this);
        int pad = Ui.dp(this, Theme.PAGE_PAD_DP);
        page.setPadding(pad, pad, pad, pad);
        scroll.addView(page);
        header(page);
        // The readings screen is named as a string only, never as a class (S61, the app gate); its card shows in developer mode only (S140)
        devShown = prefs.devMode();
        laidW = windowDp();
        laidH = heightDp();
        laidDensity = density();
        laidFont = fontScale();
        statusShown = "";
        statusState = -1;
        quickMarks = -1;
        checkShown = -1;
        // The gear comes from the car whatever the cards are (H15)
        carFeed.bind(new CarSink());
        cards(page);
        label(page, AboutCredits.SHORT, false, true);
        setContentView(noticeOpen ? noticeView() : scroll);
        refresh();
    }

    /** The hub's header (idea 15, 18): the logo, the name and version, then the drive chip, App settings and Exit (U26); there is no Start or Stop (S177). */
    private void header(LinearLayout page) {
        ChoiceRow head = new ChoiceRow(this).pushLast();
        head.setMinimumHeight(Ui.dp(this, Theme.HUB_HEADER_H_DP));
        LinearLayout who = Ui.row(this);
        who.addView(Ui.logo(this, Ui.dp(this, Theme.LOGO_HEADER_DP)));
        LinearLayout names = Ui.column(this);
        names.setPadding(Ui.dp(this, Theme.SPACE_L_DP), 0, 0, 0);
        names.addView(Ui.title(this, "Zker Hub Link"));
        names.addView(Ui.text(this, AppBuild.LABEL, false, true));
        who.addView(names);
        head.addView(who);
        ChoiceRow actions = new ChoiceRow(this);
        // The chip leads the group and is as wide as its widest text, so App settings and Exit never move (U27a)
        status = Ui.chip(this, HomeCards.GREY, "");
        status.setMinWidth(chipWidth());
        actions.addView(status);
        button(actions, "App settings", false, new Runnable() {
            @Override
            public void run() {
                prefs.setSettingsPage(SettingsPages.ABOUT);
                startActivity(new Intent(SpeedLimitActivity.this, SettingsActivity.class));
            }
        });
        button(actions, "Exit", false, new Runnable() {
            @Override
            public void run() {
                exit();
            }
        });
        head.addView(actions);
        page.addView(head, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
    }

    /** The chip's width in px: the wider of its two longest texts, so a change of state or gear never moves what sits beside it. */
    private int chipWidth() {
        int widest = 0;
        for (String s : new String[] {OpenStart.statusText(true, Event.Gear.D), OpenStart.statusText(false, Event.Gear.UNKNOWN)}) {
            // a new chip for each text: the text is set once, then measured (a measured view with no layout params throws on setText)
            TextView probe = Ui.chip(this, HomeCards.GREY, s);
            probe.measure(android.view.View.MeasureSpec.makeMeasureSpec(0, Theme.MEASURE_UNSPECIFIED), android.view.View.MeasureSpec.makeMeasureSpec(0, Theme.MEASURE_UNSPECIFIED));
            widest = Math.max(widest, probe.getMeasuredWidth());
        }
        return widest;
    }

    private int windowDp() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        return Math.round(m.widthPixels / m.density);
    }

    private float density() {
        return getResources().getDisplayMetrics().density;
    }

    private float fontScale() {
        return getResources().getConfiguration().fontScale;
    }

    private void logMetrics(String event) {
        RailWindow.restoreDensity(getResources(), createDensity, createDensityDpi);
        MetricsLog.add("Home", event, density(), fontScale(), windowDp(), heightDp(), getResources().getConfiguration().uiMode);
    }

    private int heightDp() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        return Math.round(m.heightPixels / m.density);
    }

    /** The cards (B3): the columns of HUB_CARD_MIN_DP that fit, each card in the place the pure rules give it. */
    private void cards(LinearLayout page) {
        watchChip = null;
        List<SettingsPages.Card> shown = SettingsPages.cards(devShown);
        int columns = PageFrame.hubColumns(windowDp());
        laidColumns = columns;
        chargeBig = chargeBigNow();
        int[][] at = PageFrame.hubPlaces(shown, columns, chargeBig);
        HubGrid grid = new HubGrid(this, columns);
        for (int i = 0; i < at.length; i++) {
            grid.add(card(shown.get(i)), at[i]);
        }
        page.addView(grid, Ui.bodyBelow(this));
    }

    /** A card's icon and name. */
    private LinearLayout nameRow(SettingsPages.Card c) {
        LinearLayout name = Ui.row(this);
        name.addView(Ui.featureIcon(this, c.icon, Theme.accent));
        TextView title = Ui.title(this, c.name);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(Ui.dp(this, Theme.TARGET_GAP_DP), 0, 0, 0);
        name.addView(title);
        return name;
    }

    /** Where a card's settings icon goes (7 Dec list d), or null for a card with none (Car readings, the card that is not built). */
    private Runnable settingsOf(SettingsPages.Card c) {
        if (c.id == SettingsPages.CARD_SPEED) {
            return new Runnable() {
                @Override
                public void run() {
                    prefs.setSettingsPage(SettingsPages.speedPage(prefs.settingsPage()));
                    startActivity(new Intent(SpeedLimitActivity.this, SettingsActivity.class));
                }
            };
        }
        if (c.id == SettingsPages.CARD_HUD) {
            return openPage(SettingsPages.LAYOUT);
        }
        if (c.id == SettingsPages.CARD_POWER || c.id == SettingsPages.CARD_TURN || c.id == SettingsPages.CARD_GEAR || c.id == SettingsPages.CARD_CHARGE || c.id == SettingsPages.CARD_BSM) {
            return openPage(c.page);
        }
        if (c.id == SettingsPages.CARD_SPRINT) {
            return openPage(SettingsPages.SPRINT);
        }
        return null;
    }

    /** One card: its icon and name, then what its feature shows and its one-tap controls. */
    private LinearLayout card(SettingsPages.Card c) {
        LinearLayout name = nameRow(c);
        if (c.soon) {
            return slim(name);
        }
        if (c.id == SettingsPages.CARD_READINGS) {
            return readingsCard(name);
        }
        LinearLayout card = Ui.hubCard(this);
        // The chip drops under the name when it would squeeze it (a column is the least width of a name's room)
        ChoiceRow head = new ChoiceRow(this).pushLast().labelMin(Ui.dp(this, Theme.HUB_CARD_MIN_DP));
        head.addView(name);
        // The settings icon is the head row's last part, top right (7 Dec list d): the row beside it wraps, the icon never drops under the name
        final Runnable settings = settingsOf(c);
        if (settings == null) {
            card.addView(head, Ui.hubHead());
        } else {
            // Tapping the card's icon or title jumps directly into its settings tab too
            name.setOnClickListener(new android.view.View.OnClickListener() {
                @Override
                public void onClick(android.view.View v) {
                    settings.run();
                }
            });
            LinearLayout top = Ui.row(this);
            top.addView(head, Ui.weighted(this, 1, false));
            LinearLayout.LayoutParams at = Ui.wrap(this, true);
            at.gravity = Theme.GRAVITY_TOP;
            top.addView(Ui.gearButton(this, settings), at);
            card.addView(top, Ui.hubHead());
        }
        if (c.id == SettingsPages.CARD_SPEED) {
            speedCard(card);
        } else if (c.id == SettingsPages.CARD_HUD) {
            hudCard(card);
        } else if (c.id == SettingsPages.CARD_POWER) {
            powerCard(card, c.page);
        } else if (c.id == SettingsPages.CARD_TURN) {
            turnCard(card, c.page);
        } else if (c.id == SettingsPages.CARD_SPRINT) {
            sprintCard(card);
        } else if (c.id == SettingsPages.CARD_GEAR) {
            gearCard(card);
        } else if (c.id == SettingsPages.CARD_CHARGE) {
            chargeCard(card);
        } else if (c.id == SettingsPages.CARD_BSM) {
            bsmCard(card);
        }
        return card;
    }

    /** The compact card of a feature that is not built: icon, name, tag and description in one column (or horizontal on 1-column screens). */
    private LinearLayout slim(LinearLayout name) {
        boolean narrow = laidColumns >= 2;
        LinearLayout slim = narrow ? Ui.hubCard(this) : Ui.hubSlim(this);
        LinearLayout first = narrow ? Ui.row(this) : slim;
        first.addView(name);
        TextView tag = Ui.text(this, "not built", false, false);
        tag.setTextColor(Theme.signInk);
        tag.setBackground(Ui.box(this, Theme.amber));
        int inset = Ui.dp(this, Theme.SPACE_S_DP);
        tag.setPadding(inset, 0, inset, 0);
        first.addView(tag, Ui.wrap(this, true));
        TextView text = Ui.text(this, "Streams a surround view to the phone. Parked only; yields to the car.", false, true);
        if (narrow) {
            slim.addView(first);
            slim.addView(text, Ui.below(this, -1));
        } else {
            slim.addView(text, Ui.weighted(this, 1, true));
        }
        return slim;
    }

    /** The Gear tones card (U27, charge-tracker C4: one column like the others): the switch and Test tone on one row, the live tone summary under them (a tap opens the tab); the settings icon is the head's. */
    private void gearCard(LinearLayout card) {
        gearSwitch = new SwitchView(this);
        ChoiceRow row = buttons(card);
        row.addView(Ui.tapSwitch(this, gearSwitch, new Runnable() {
            @Override
            public void run() {
                prefs.setGearOn(!prefs.gearTones().on);
                refresh();
            }
        }), Ui.wrap(this, false));
        button(row, "Test tone", false, new Runnable() {
            @Override
            public void run() {
                GearTones t = prefs.gearTones();
                player.previewGear(t.testTone(carGear), t.volume);
            }
        });
        card.addView(Ui.fill(this), Ui.fillAt());
        gearLine = label(card, "", false, true);
        gearLine.setSingleLine(true);
        gearLine.setEllipsize(android.text.TextUtils.TruncateAt.END);
        gearLine.setOnClickListener(new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                openPage(SettingsPages.GEAR).run();
            }
        });
    }

    /**
     * The Charging card (charge-tracker C4, C2, home-cards HC9, HC10, HC16): everything under the head is one tap target that opens the Charging page. Small, it is the
     * tracker's line and the last charge's details; big, the status line when the tracker has something to say, the last charge and its three figures on the left, and the
     * power and battery chart on the right. The settings icon is the head's.
     */
    private void chargeCard(LinearLayout card) {
        LinearLayout tap = chargeBig ? Ui.row(this) : Ui.column(this);
        tap.setMinimumHeight(Ui.dp(this, Theme.CHARGE_CARD_TAP_DP));
        tap.setContentDescription("Open Charging");
        tap.setOnClickListener(new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                startActivity(new Intent(SpeedLimitActivity.this, ChargeActivity.class));
            }
        });
        if (chargeBig) {
            // The gap under the head is inside the target, as the small card's first line's is
            tap.setPadding(0, Ui.dpk(this, Theme.TARGET_GAP_DP), 0, 0);
            LinearLayout left = Ui.column(this);
            chargeLine = Ui.text(this, "", false, true);
            chargeHead = Ui.text(this, "", false, true);
            chargeFigures = new ChargeFigures(this);
            for (TextView line : new TextView[] {chargeLine, chargeHead}) {
                line.setSingleLine(true);
                line.setEllipsize(android.text.TextUtils.TruncateAt.END);
            }
            chargeLine.setVisibility(android.view.View.GONE);
            left.addView(chargeLine);
            left.addView(chargeHead, Ui.below(this, -1));
            left.addView(chargeFigures, Ui.below(this, -1));
            tap.addView(left, new LinearLayout.LayoutParams(Ui.dp(this, Theme.CHARGE_CARD_LEFT_DP), Theme.WINDOW_WRAP));
            chargeChart = new ChargeCardChart(this);
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f);
            at.leftMargin = Ui.dp(this, Theme.CHARGE_CARD_GAP_DP);
            tap.addView(chargeChart, at);
        } else {
            chargeLine = label(tap, "", false, true);
            chargeLine.setSingleLine(true);
            chargeLine.setEllipsize(android.text.TextUtils.TruncateAt.END);
            chargeDetail = label(tap, "", false, true);
            chargeDetail.setMaxLines(2);
            chargeDetail.setEllipsize(android.text.TextUtils.TruncateAt.END);
            chargeDetail.setVisibility(android.view.View.GONE);
        }
        card.addView(tap, new LinearLayout.LayoutParams(-1, 0, 1f));
    }

    /** The Car readings compact card (developer mode): name + watch chip on top, short line, and Open at the bottom. */
    private LinearLayout readingsCard(LinearLayout name) {
        LinearLayout card = Ui.hubCard(this);
        LinearLayout head = Ui.row(this);
        head.setMinimumHeight(Ui.dp(this, Theme.TOUCH_FLOOR_DP));
        head.addView(name);
        watchChip = Ui.chip(this, HomeCards.watchState(true), SettingsPages.WATCH_CHIP);
        watchChip.setVisibility(android.view.View.GONE);
        head.addView(watchChip, Ui.wrap(this, true));
        card.addView(head);
        ChoiceRow actions = buttons(card);
        actions.addView(Ui.button(this, "Open", false, new Runnable() {
            @Override
            public void run() {
                openReadings();
            }
        }));
        card.addView(Ui.fill(this), Ui.fillAt());
        TextView text = Ui.text(this, "Read-only readings of the car, guided steps, captures to the phone by QR.", false, true);
        text.setSingleLine(true);
        text.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(text, Ui.below(this, -1));
        return card;
    }

    private void openReadings() {
        startActivity(new Intent().setClassName(this, SettingsPages.READINGS_SCREEN));
    }

    /** The Speed limit card (U27b): four switches in two rows (Screen, HUD, Visual, Chime), the line that says the warning is off, the map, and at the card's bottom the permissions line, or Allow location with its note. */
    private void speedCard(LinearLayout card) {
        screenSwitch = new SwitchView(this);
        hudSwitch = new SwitchView(this);
        visualSwitch = new SwitchView(this);
        chimeSwitch = new SwitchView(this);
        speedCamSwitch = new SwitchView(this);
        speedCamChimeSwitch = new SwitchView(this);
        pills(card, pill("Screen", screenSwitch, flip(SettingsCodec.SL_SCREEN)), pill("HUD", hudSwitch, new Runnable() {
            @Override
            public void run() {
                prefs.setHudOn(!prefs.hudOn());
                refresh();
            }
        }));
        pills(card, pill("Visual", visualSwitch, flip(SettingsCodec.WARN_VISUAL)), pill("Chime", chimeSwitch, new Runnable() {
            @Override
            public void run() {
                prefs.setChimeOn(!prefs.chimeOn());
                refresh();
            }
        }));
        label(card, "Speed camera", false, true);
        pills(card, pill("Cam", speedCamSwitch, flip(SettingsCodec.CAM_ON)),
                pill("Chime", speedCamChimeSwitch, flip(SettingsCodec.CAM_CHIME)));
        warnOff = label(card, "Over-limit warning off in Settings", false, true);
        note = Ui.quiet(this);
        card.addView(note, Ui.below(this, -1));
        ChoiceRow drive = buttons(card);
        button(drive, "Map and corrections", false, new Runnable() {
            @Override
            public void run() {
                startActivity(new Intent(SpeedLimitActivity.this, CorrectionsActivity.class));
            }
        });
        card.addView(Ui.fill(this), Ui.fillAt());
        location = label(card, "", false, true);
        allowRow = buttons(card);
        allowShown = true;
        button(allowRow, "Allow location", false, new Runnable() {
            @Override
            public void run() {
                allowTapped();
            }
        });
        besideAllow = Ui.text(this, "", false, true);
        allowRow.addView(besideAllow, Ui.wrap(this, true));
    }

    /** One switch pill (U27b): its label left, the switch right, a tap anywhere flips it. */
    private LinearLayout pill(String label, SwitchView sw, Runnable flip) {
        LinearLayout p = Ui.switchRow(this, label, sw, flip, Theme.HOME_PILL_PAD_DP, Theme.HOME_PILL_PAD_DP, Theme.HOME_PILL_GAP_DP);
        ((TextView) p.getChildAt(0)).setMaxLines(1);
        Ui.stretchFirst(this, p);
        return p;
    }

    /** Two pills side by side, equal in width. */
    private void pills(LinearLayout card, LinearLayout left, LinearLayout right) {
        LinearLayout row = Ui.row(this);
        row.addView(left, Ui.weighted(this, 1, false));
        row.addView(right, Ui.weighted(this, 1, true));
        card.addView(row, Ui.below(this, -1));
    }

    /** The first tap asks; once the system no longer shows its prompt (refused for good), the tap opens this app's page in the system settings. */
    private void allowTapped() {
        if (LocationAsk.opensAppInfo(prefs.locationRefused())) {
            try {
                Intent info = Intent.parseUri("package:" + getPackageName(), 0);
                info.setAction(APP_INFO);
                // The way back from the system page is not a new open
                trip = true;
                startActivity(info);
            } catch (Exception e) {
                // no page to open: the way back is not a trip, and the button asks again
                trip = false;
                ask(REQUEST_BUTTON);
            }
            return;
        }
        ask(REQUEST_BUTTON);
    }

    /** Every ask, the automatic one and the button's, records that it asked and whether the system had a rationale to show (U16, U17). */
    private void ask(int code) {
        prefs.setLocationDenials(LocationAsk.denialsAtAsk(prefs.askedLocation(), prefs.locationDenials()));
        prefs.setAskedLocation();
        if (shouldShowRequestPermissionRationale(FINE)) {
            prefs.setLocationSeen();
        }
        requestPermissions(new String[] {FINE, COARSE}, code);
    }

    /** The HUD card: live Dynamic view / Navigation status, and at the bottom the screen check for the HUD display (S70). */
    private void hudCard(LinearLayout card) {
        buildCheckSwitch(card);
        hudStatus = label(card, "", false, true);
    }

    /** The Power bar card: the bar on the centre screen and on the HUD as switches, its state. */
    private void powerCard(LinearLayout card, int page) {
        ChoiceRow toggles = buttons(card);
        centreSwitch = new SwitchView(this);
        powerHudSwitch = new SwitchView(this);
        toggles.addView(Ui.switchRow(this, "Centre", centreSwitch, new Runnable() {
            @Override
            public void run() {
                flipCentre();
            }
        }));
        toggles.addView(Ui.switchRow(this, "HUD", powerHudSwitch, flip(SettingsCodec.POWER_HUD)));
        card.addView(Ui.fill(this), Ui.fillAt());
        powerStatus = label(card, "", false, true);
    }

    /**
     * The Sprint card (designer-01 section 6, designer-02 section 4, home-cards HC17 to HC23): one row of the quick choices 0-60 and 0-100, an arrow to the Sprint page and
     * Arm at the right end; a Simulated run in developer mode on its own row; and the stored measure, or Arm's refusal, as the card's last line.
     */
    private void sprintCard(LinearLayout card) {
        LinearLayout row = Ui.row(this);
        quick = new TextView[2];
        for (int which = 0; which < 2; which++) {
            final int choice = which;
            quick[which] = Ui.shadedButton(this, "0-" + HomeCards.quickEnd(which), new Runnable() {
                @Override
                public void run() {
                    prefs.setSprintMeasure(HomeCards.quickMeasure(prefs.sprintMeasure(), choice));
                    sprintNote = "";
                    showSprint();
                }
            });
            quick[which].setMinWidth(Ui.dp(this, Theme.SPRINT_QUICK_MIN_DP));
            row.addView(quick[which], Ui.wrap(this, which > 0));
        }
        TextView more = Ui.button(this, "\u203a", false, openPage(SettingsPages.SPRINT));
        more.setMinWidth(Ui.dp(this, Theme.SPRINT_QUICK_ARROW_DP));
        more.setContentDescription("More sprint choices");
        row.addView(more, Ui.wrap(this, true));
        // height 0: a plain View told to wrap takes all the height the card offers and pushes the last line out
        row.addView(Ui.fill(this), Ui.weighted(this, 1, false, 0));
        TextView arm = Ui.button(this, "Arm", true, new Runnable() {
            @Override
            public void run() {
                armSprint(false);
            }
        });
        arm.setMinWidth(Ui.dp(this, Theme.SPRINT_QUICK_MIN_DP));
        row.addView(arm, Ui.wrap(this, false));
        card.addView(row, Ui.below(this, -1));
        if (prefs.devMode()) {
            button(buttons(card), "Simulated run", false, new Runnable() {
                @Override
                public void run() {
                    armSprint(true);
                }
            });
        }
        card.addView(Ui.fill(this), Ui.fillAt());
        sprintLine = label(card, sprintText(), false, true);
        showSprint();
    }

    /** The two quick choices' marks and the card's last line, from the stored measure and the refusal text; each written only when it differs. */
    private void showSprint() {
        SprintMeasure stored = prefs.sprintMeasure();
        int marks = (HomeCards.quickChosen(stored, 0) ? 1 : 0) + (HomeCards.quickChosen(stored, 1) ? 2 : 0) + (stored.unit == SprintMeasure.MPH ? 4 : 0);
        if (marks != quickMarks) {
            quickMarks = marks;
            for (int which = 0; which < 2; which++) {
                boolean chosen = HomeCards.quickChosen(stored, which);
                Ui.look(this, quick[which], chosen ? new Ui.Look(Theme.raised, Theme.accent, Theme.SPRINT_QUICK_MARK_DP, Theme.accent)
                        : new Ui.Look(Theme.raised, Theme.control, Theme.CONTROL_EDGE_DP, Theme.pageInk));
                quick[which].setSelected(chosen);
                quick[which].setContentDescription(HomeCards.quickDescription(stored, which));
            }
        }
        show(sprintLine, sprintText());
    }

    private String sprintText() {
        return sprintNote.isEmpty() ? prefs.sprintMeasure().label() : sprintNote;
    }

    /** Arm: the overlay opens and this screen goes to the back; a refusal is the card's line (R3). */
    private void armSprint(boolean simulated) {
        sprintNote = SprintArm.arm(this, prefs, simulated, new Runnable() {
            @Override
            public void run() {
                noticeOpen = true;
                setContentView(noticeView());
            }
        });
        if (sprintLine != null) {
            show(sprintLine, sprintText());
        }
    }

    private void closeNotice() {
        noticeOpen = false;
        setContentView(scroll);
        refresh();
    }

    /** The safety notice before an Arm; nothing is stored until the accept button, and Cancel arms nothing. */
    private android.view.View noticeView() {
        return SprintNoticeView.build(this, true, new Runnable() {
            @Override
            public void run() {
                prefs.acceptSprintNotice();
                closeNotice();
                armSprint(false);
            }
        }, new Runnable() {
            @Override
            public void run() {
                closeNotice();
            }
        });
    }

    /** The Turn signals card: the signals on the HUD as a switch, and the selected signal style. */
    private void turnCard(LinearLayout card, int page) {
        signalsSwitch = new SwitchView(this);
        buttons(card).addView(Ui.switchRow(this, "HUD", signalsSwitch, flip(SettingsCodec.HUD_SIGNALS)));
        card.addView(Ui.fill(this), Ui.fillAt());
        signalStatus = label(card, "", false, true);
    }

    /** The Blind spot card (hud-bsm): the HUD switch and a live summary line (a tap opens the Blind spot tab); the settings icon is the head's. */
    private void bsmCard(LinearLayout card) {
        bsmSwitch = new SwitchView(this);
        buttons(card).addView(Ui.switchRow(this, "HUD", bsmSwitch, new Runnable() {
            @Override
            public void run() {
                prefs.putBool(SettingsCodec.HUD_BSM, !prefs.hudBsm());
                refresh();
            }
        }));
        card.addView(Ui.fill(this), Ui.fillAt());
        bsmLine = label(card, "", false, true);
        bsmLine.setSingleLine(true);
        bsmLine.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bsmLine.setOnClickListener(new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                openPage(SettingsPages.BLIND_SPOT).run();
            }
        });
    }

    /** A stored on or off setting of the hub's switches; all default to on, as the quick panel reads them. */
    private boolean settingOn(String key) {
        return SettingsCodec.bool(prefs.snapshot(), key, true);
    }

    /** The bar on the centre screen is shown when the quick item says so: on in Settings and not closed for this drive (U16). */
    private boolean centreShown() {
        return QuickItems.on(QuickItems.Item.FLOAT_BAR, prefs, QuickSession.shared());
    }

    /**
     * A tap on Centre does what the quick item does (it shows the bar again after it was closed for this drive, or closes it); with no drive
     * running there is nothing to close, so it turns the stored setting over.
     */
    private void flipCentre() {
        if (QuickSession.shared().power() == null) {
            prefs.putBool(SettingsCodec.POWER_FLOAT, !settingOn(SettingsCodec.POWER_FLOAT));
        } else {
            QuickItems.tap(QuickItems.Item.FLOAT_BAR, 0, prefs, QuickSession.shared());
        }
        refresh();
    }

    /** A tap on a switch: the stored flag turns over, the one the rail, the quick panel and Settings read, and the page shows it. */
    private Runnable flip(final String key) {
        return new Runnable() {
            @Override
            public void run() {
                prefs.putBool(key, !settingOn(key));
                refresh();
            }
        };
    }

    private Runnable openPage(final int page) {
        return new Runnable() {
            @Override
            public void run() {
                prefs.setSettingsPage(page);
                startActivity(new Intent(SpeedLimitActivity.this, SettingsActivity.class));
            }
        };
    }

    /** From the permission alone (R75): no connection is checked. Asked of a Context, as the class gate allows it. */
    private static boolean internetAllowed(android.content.Context context) {
        return context.checkSelfPermission("android.permission.INTERNET") == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    /** Shows {@code s} in {@code t} only when it differs, so a page at rest never asks for a layout pass (H14). */
    private static void show(TextView t, String s) {
        if (!s.contentEquals(t.getText())) {
            t.setText(s);
        }
    }

    /**
     * The drive pill: the drive's state and the gear letter, its dot, edge and fill the state's colour (home-cards HC12). The text is written only when it changed and the
     * colour only when the state did, so a state that changes under the same words (location taken away) still shows.
     */
    private void showState() {
        String now = OpenStart.statusText(running(), carGear);
        if (!now.equals(statusShown)) {
            statusShown = now;
            status.setText(now);
        }
        int state = HomeCards.driveState(running(), GpsInputs.permitted(this), android.provider.Settings.canDrawOverlays(this));
        if (state != statusState) {
            statusState = state;
            Ui.paintPill(this, status, state);
        }
    }

    /** Whether the probe's watch runs: the class names of this app's running services, read by name, with no bind and no receiver (S174 O2). */
    private boolean watchRunning() {
        List<String> names = new ArrayList<>();
        for (ActivityManager.RunningServiceInfo info : ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getRunningServices(Theme.SERVICES_LISTED_MAX)) {
            names.add(info.service.getClassName());
        }
        return SettingsPages.watchRunning(names);
    }

    /**
     * The screen check (S70): coloured frames on the HUD only, held in memory only, off at app start. Its button is shaded by its state (home-cards HC22): grey off, green on,
     * amber when the car moved, red after a tap that found no HUD display, until the next tap or a resume.
     */
    private void buildCheckSwitch(LinearLayout page) {
        checkButton = Ui.shadedButton(this, "", new Runnable() {
            @Override
            public void run() {
                ScreenCheck check = ScreenCheck.get(SpeedLimitActivity.this);
                noDisplay = false;
                if (!check.set(check.nextMode())) {
                    noDisplay = true;
                    noteText = "No HUD display found";
                    say(noteText);
                }
                syncCheck();
            }
        });
        page.addView(checkButton, Ui.below(this, Theme.WINDOW_WRAP));
        page.addView(Ui.fill(this), Ui.fillAt());
        carHelp = label(page, Theme.CAR_GFX_INSTRUCTION, false, true);
        carHelp.setVisibility(android.view.View.GONE);
        carRow = buttons(page);
        carRow.setVisibility(android.view.View.GONE);
        carHide = button(carRow, "Hide", false, new Runnable() {
            @Override
            public void run() {
                ScreenCheck check = ScreenCheck.get(SpeedLimitActivity.this);
                check.setHidden(!check.isHidden());
                syncCheck();
            }
        });
        markCheck(checkButton, ScreenCheck.get(this).mode());
    }

    /** A tap or the page refresh: read the car now, then show what the check is. Car graphics draw only after a good read (S130). */
    private void syncCheck() {
        watchCar();
        markCheck(checkButton, ScreenCheck.get(this).mode());
    }

    /** Reads the car's gear once for the status line; a failed or unknown read shows "Gear -" (S177a O8, O9). */
    private void readGear() {
        carGear = Event.Gear.UNKNOWN;
        carFeed.pollGear();
    }

    /** Reads the car's gear and speed once while a check is on; the check ends if the car moves, unless the developer switch keeps it (L13). */
    private void watchCar() {
        ScreenCheck check = ScreenCheck.get(this);
        if (!check.isOn()) {
            return;
        }
        carGear = Event.Gear.UNKNOWN;
        carKmh = Double.NaN;
        carFeed.pollSpeed();
        carFeed.pollGear();
        check.carState(carGear, carKmh, prefs.keepChecks());
    }

    /** The HUD card's one last line: the stopped note while it counts, else the car's modes. Never a line of its own, or the card and its whole row grow. */
    private void showHudLine() {
        if (hudStatus != null) {
            HudModes modes = HudModes.shared();
            show(hudStatus, HomeCards.hudLine(ScreenCheck.get(this).stoppedByMotion(), modes.dynamicActive(), modes.navActive()));
        }
    }

    private void showCarControls() {
        ScreenCheck check = ScreenCheck.get(this);
        check.clearStoppedIfParked(carGear, carKmh);
        boolean on = ScreenCheck.isCar(check.mode());
        showHudLine();
        // Full screen-check explanation and Hide button live in Settings > Display > HUD so the homepage card stays compact
        carHelp.setVisibility(android.view.View.GONE);
        carRow.setVisibility(android.view.View.GONE);
        if (on && carHide != null) {
            carHide.setText(check.isHidden() ? "Show" : "Hide");
        }
    }

    /** Takes the car feed's answers for {@link #watchCar}; the fix and unavailable calls never come from it. */
    private final class CarSink implements CarInputs.Sink {
        @Override
        public void onFix(CarInputs.Fix fix) {
        }

        @Override
        public void onCarSpeed(double kmh) {
            carKmh = kmh;
        }

        @Override
        public void onGear(Event.Gear gear) {
            carGear = gear;
        }

        @Override
        public void onCarStatus(String why) {
        }

        @Override
        public void onUnavailable() {
        }
    }

    private void markCheck(TextView b, int mode) {
        show(b, "Screen check: " + Theme.SCREEN_CHECK_MODES[mode]);
        // first, as it clears the stopped note: the shade and the line then change together
        showCarControls();
        int state = HomeCards.checkState(mode, ScreenCheck.get(this).stoppedByMotion(), noDisplay);
        if (state != checkShown) {
            checkShown = state;
            Ui.look(this, b, new Ui.Look(Theme.pillFill(state), Theme.pillColour(state), Theme.CONTROL_EDGE_DP, Theme.pageInk));
        }
    }

    private static boolean running() {
        return DriveService.running();
    }

    /**
     * Follows the Theme setting and the car's day or night (S65). A change of day or night makes the screen again, because the car's
     * top panel reads the window's appearance when the window is made (S89a); a change of the rail opacity builds the page in place.
     */
    private void followTheme() {
        if (!whatsNewOpen && (prefs.devMode() != devShown || MetricsLog.differs(laidDensity, laidFont, laidW, laidH, density(), fontScale(), windowDp(), heightDp()) || chargeBigNow() != chargeBig)) {
            // Developer mode was turned on or off in Settings, the window, the density or the font scale really changed (DN2), or the Charging card is big or small now (HC8): the home screen is laid out again
            rebuild();
            return;
        }
        Options o = prefs.options();
        boolean nightNow = Theme.nightFor(o.theme, getResources().getConfiguration().uiMode);
        if (nightNow != night) {
            if (again.once(nightNow, night)) {
                recreate();
            }
        } else if (o.opacity != opacity) {
            Anim.crossfade(this, new Runnable() {
                @Override
                public void run() {
                    applyTheme();
                    buildPage();
                }
            });
        }
    }

    /** The page built again where the scroll was: the same steps for a change of developer mode and of the window's size. */
    private void rebuild() {
        int y = scroll.getScrollY();
        buildPage();
        restoreScroll(y);
    }

    /** Whether the Charging card is big now (HC8, A4, A6): the newest session's trace has power to draw, and the grid has two columns to give it. */
    private boolean chargeBigNow() {
        ChargeLog.Trace trace = chargeStatus.lastTrace(chargeStatus.last());
        return HomeCards.bigAt(HomeCards.big(trace == null ? null : trace.points), laidColumns);
    }

    /** The Charging card's texts and chart, each written only when it differs, so a page at rest asks for no layout pass (H14). */
    private void showCharge() {
        ChargeStore.Prefs charge = new ChargeStore.Prefs(this);
        ChargeLog.Summary lastCharge = chargeStatus.last();
        ChargeLog.Trace lastTrace = chargeStatus.lastTrace(lastCharge);
        String[] note = chargeStatus.note();
        if (!chargeBig) {
            show(chargeLine, ChargeText.cardLine(charge.enabled(), charge.holdWall(), charge.holdReason(), note, lastCharge));
            String detail = ChargeText.cardDetail(lastCharge, lastTrace, java.util.TimeZone.getDefault());
            show(chargeDetail, detail);
            int detailVis = detail.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE;
            if (chargeDetail.getVisibility() != detailVis) {
                chargeDetail.setVisibility(detailVis);
            }
            return;
        }
        if (lastCharge == null) {
            return;
        }
        String line = HomeCards.statusLine(charge.enabled(), charge.holdWall(), charge.holdReason(), note);
        show(chargeLine, line);
        int lineVis = line.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE;
        if (chargeLine.getVisibility() != lineVis) {
            chargeLine.setVisibility(lineVis);
        }
        show(chargeHead, HomeCards.headLine(lastCharge, java.util.TimeZone.getDefault()));
        chargeFigures.set(HomeCards.figures(lastCharge));
        chargeChart.set(lastTrace == null ? null : lastTrace.points, lastCharge.durationMs, lastCharge.startPct, lastCharge.endPct);
    }

    private void refresh() {
        followTheme();
        syncCheck();
        readGear();
        showState();
        watchOn = watchRunning();
        if (watchChip != null) {
            int shown = watchOn ? android.view.View.VISIBLE : android.view.View.GONE;
            if (watchChip.getVisibility() != shown) {
                watchChip.setVisibility(shown);
            }
        }
        showHudLine();
        // A chime change reaches a running drive within a second, so there is no lock while it runs (S64)
        chimeSwitch.set(prefs.chimeOn());
        screenSwitch.set(prefs.slScreen());
        hudSwitch.set(prefs.hudOn());
        visualSwitch.set(prefs.warnVisual());
        // The line is there only while the master switch of the warning is off (U27d)
        int warnLine = prefs.settings().masterOn ? android.view.View.GONE : android.view.View.VISIBLE;
        if (warnOff.getVisibility() != warnLine) {
            warnOff.setVisibility(warnLine);
        }
        GearTones gears = prefs.gearTones();
        gearSwitch.set(gears.on);
        show(gearLine, gears.summary(carGear));
        showCharge();
        showSprint();
        centreSwitch.set(centreShown());
        powerHudSwitch.set(settingOn(SettingsCodec.POWER_HUD));
        java.util.Map<String, Object> snap = prefs.snapshot();
        PowerBar.Look pLook = PowerBar.look(snap);
        show(powerStatus, SettingsPages.powerStatus(pLook.screenLook, pLook.hudLook));
        signalsSwitch.set(settingOn(SettingsCodec.HUD_SIGNALS));
        show(signalStatus, SettingsPages.signalStatus(SignalLook.look(snap)));
        HudBsm.Config bsm = prefs.hudBsmConfig();
        bsmSwitch.set(bsm.on);
        show(bsmLine, HudBsm.summary(bsm));
        CameraEngine.Config cam = prefs.camConfig();
        if (speedCamSwitch != null) {
            speedCamSwitch.set(cam.on);
        }
        if (speedCamChimeSwitch != null) {
            speedCamChimeSwitch.set(cam.chime);
        }
        boolean granted = GpsInputs.permitted(this);
        if (granted && prefs.locationHistoryKept()) {
            prefs.setLocationHistory(false, 0, false);
        }
        int locationLine = granted ? android.view.View.VISIBLE : android.view.View.GONE;
        if (location.getVisibility() != locationLine) {
            location.setVisibility(locationLine);
        }
        boolean internet = internetAllowed(this);
        String permissions = HomeCards.permissionLine(granted, internet);
        show(location, permissions);
        show(besideAllow, permissions);
        if (allowShown == granted) {
            allowShown = !granted;
            allowRow.setVisibility(granted ? android.view.View.GONE : android.view.View.VISIBLE);
        }
        if (whatsNewPending && !whatsNewOpen) {
            showWhatsNew();
        }
        say(noteText);
    }

    /** The note line: written only when it differs; gone when empty. */
    private void say(String text) {
        if (!text.contentEquals(note.getText())) {
            Ui.say(note, text);
        }
    }

    /** From a resume that open allowed (S177: there is no Start button). */
    private void onStartTapped(boolean auto) {
        if (DriveService.running()) {
            return;
        }
        if (!android.provider.Settings.canDrawOverlays(this)) {
            if (auto && !open.overlayStep()) {
                noteText = "The rail draws over other apps. Turn on \"Display over other apps\", "
                        + "then leave Speed Limit and open it again.";
                say(noteText);
                return;
            }
            noteText = "The rail is drawn over other apps. Turn on \"Display over other apps\" for Speed Limit, then "
                    + "come back.";
            say(noteText);
            trip = true;
            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
            return;
        }
        noteText = "";
        say(noteText);
        if (!GpsInputs.permitted(this) && !prefs.askedLocation()) {
            open.locationStep();
            ask(REQUEST_WITH_START);
            return;
        }
        send(DriveService.ACTION_START);
    }

    private void send(String action) {
        if (!AppStart.startDrive(this, action)) {
            startRetry.refused();
        }
    }

    /** Exit (S120, S180): the same steps as the notification's Exit, in AppExit; then this screen closes too. */
    private void exit() {
        AppExit.all(this);
        finish();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        // The request that came with Start goes on to the drive whatever the answer, through the retry on resume: without
        // location the rail says "No GPS" (F2). The answer says whether the refusal is for good (U16)
        LocationAsk.History h = LocationAsk.after(GpsInputs.permitted(this), shouldShowRequestPermissionRationale(FINE), prefs.locationSeen(), prefs.locationDenials());
        prefs.setLocationHistory(h.seen, h.denials, h.refused);
        refresh();
    }

    private void showWhatsNew() {
        whatsNewOpen = true;
        setContentView(WhatsNewView.build(this, whatsNewFrom, AppBuild.LABEL, true, new Runnable() {
            @Override
            public void run() {
                prefs.setLastSeen(AppBuild.LABEL);
                closeWhatsNew();
            }
        }));
    }

    private void closeWhatsNew() {
        whatsNewOpen = false;
        whatsNewPending = false;
        setContentView(scroll);
        refresh();
        openWizardFirst(true);
    }

    @Override
    public void onBackPressed() {
        if (noticeOpen) {
            closeNotice();
        } else if (whatsNewOpen) {
            closeWhatsNew();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        logMetrics("config");
        followTheme();
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) {
            followTheme();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean(WN_OPEN, whatsNewOpen);
        out.putBoolean(NOTICE_OPEN, noticeOpen);
        out.putDoubleArray(STATE, Recreate.settings(0, scroll.getScrollY()));
    }

    @Override
    protected void onStart() {
        super.onStart();
        AppStart.started();
        if (recreated) {
            recreated = false;
        } else if (!trip) {
            open.opened();
        }
        trip = false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        startRetry.resumed();
        if (AppStart.resumed(this, open)) {
            // A moving car has the screen to the drive; What's new waits for a parked open (S152 O7, S180a O3)
            if (carMoving()) {
                whatsNewPending = false;
            }
            onStartTapped(true);
        }
        noDisplay = false;
        refresh();
        refresher.start();
    }

    @Override
    protected void onStop() {
        AppStart.stopped(this);
        super.onStop();
    }

    /**
     * Opens the guided setup by itself on a fresh install, after the overlay and location screens (S135a O3, S150 P10). The last
     * argument is for an update: What's new passes true when it has just been closed, so the setup follows it (S146 14).
     */
    /** Reads the car's speed and gear once: a moving car waits for the next open (S150a). */
    private boolean carMoving() {
        carGear = Event.Gear.UNKNOWN;
        carKmh = Double.NaN;
        carFeed.pollSpeed();
        carFeed.pollGear();
        return WizardModel.moving(carKmh, carGear);
    }

    private void openWizardFirst(boolean updateReady) {
        if (WizardModel.autoOpen(prefs.wizardSeen(), prefs.wizardDone(), prefs.wizardStep() > 0, prefs.hasStoredSettings(), updateReady)
                && !carMoving()) {
            open.leftForWizard();
            prefs.requestWizard();
            startActivity(new Intent(this, SettingsActivity.class));
        }
    }

    @Override
    protected void onPause() {
        startRetry.cancel();
        refresher.stop();
        ScreenCheck.get(this).leftPage();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        player.stopPreview();
        super.onDestroy();
    }
}
