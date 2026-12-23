package com.zkerhub.link.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * The drive: a foreground service of type location that shows the rail while it runs (DECISIONS S46, S47, S48). The
 * app screens start it with startService when they show, and it stops on the notification, Exit, screen off (unless the
 * developer switch keeps it, S186b), a revoked overlay permission or the system. A gear P does not stop it (S180). It is never
 * sticky, holds no wake lock and has no boot start.
 * With ChargeService, one of the two classes that call startForeground (ClassGate checks it).
 */
public final class DriveService extends Service {
    static final String ACTION_START = "com.zkerhub.link.app.START";
    static final String ACTION_STOP ="com.zkerhub.link.app.STOP";
    static final String ACTION_CHIME = "com.zkerhub.link.app.CHIME";
    static final String ACTION_EXIT = "com.zkerhub.link.app.EXIT";
    /** Own channel and id, apart from the probe's background watch (G13). */
    static final String CHANNEL = "speed_limit_drive_v2";
    /** The With sound channel (IMPORTANCE_DEFAULT): the car's notification place lists it. The first, LOW channel below is the Silent choice, which the car may not list (N2d). */
    static final String QUIET_CHANNEL = "speed_limit_drive";
    private static final int NOTIFICATION_ID = 2;

    private static volatile boolean running;
    /** True while the rail shows a warning of the drive; the Preview on the Visual page reads it, and a real warning wins (G6). */
    private static volatile boolean warning;
    /** True while a real amber caution shows; the HUD part of the Preview steps aside for it (S144c). */
    private static volatile boolean caution;
    /** True while the car is moving (S144e): the Preview on the HUD shows the real limit then, the made-up one otherwise. */
    private static volatile boolean moving;
    /** The speed source's state as the rail has it (its word, why the car gave none, the limit's age), for the Sources page's Now line (U11); null while no drive runs. */
    private static volatile String[] sourceNow;

    private DriveController controller;
    private EditStore edits;
    private CameraEngine cameras;
    private CameraSpeaker camSpeaker;
    private long lastMarkedCamId;
    private static volatile CameraState camPreview;
    private static volatile DriveService activeDrive;
    private RailWindow window;
    private RailView view;
    private HudWindow hud;
    /** The reads of the car's two turn indicators for the HUD arrows: one timer, running only while the switch is on and the HUD window is up (hud-signals D5). */
    private HudSignalFeed signals;
    /** The reads of the car's side-mirror blind-spot lamps for the HUD red edge glow (hud-bsm): one timer, running only while enabled and the HUD window is up. */
    private HudBsmFeed bsmFeed;
    /** The power bar (power-bar D3, D4): the reads of the pedals and the power flow on one timer, while a bar that is up needs them, and the centre-screen bar's own window. */
    private PowerFeed powerFeed;
    private PowerWindow powerWindow;
    private RailWindow edgeWindow;
    private EdgeView edgeView;
    /** True once the system refused the edge window; it is not asked again until the place is turned off (K29). */
    private boolean edgeRefused;
    /** The looks of the warning on the screen and on the HUD, read from the stored settings (B-4). */
    private WarningLook look = WarningLook.DEFAULT;
    private WarningLook hudLook = WarningLook.DEFAULT;
    /** The HUD double blink switch (overlimit-blink D7): read here with the looks, never per frame. */
    private boolean hudDoubleBlink;
    private long hudBlinkHalf;
    /** The sign's rest options of each place (sign-fade, sign-no-limit): read at a tick or a stored change, never per frame. */
    private SignRest.Config screenRest = SignRest.Config.OFF;
    private int rollStyle;
    private SignRest.Config hudRest = SignRest.Config.OFF;
    private int screenOpacity = Theme.ITEM_OPACITY_DEFAULT;
    private int hudOpacity = Theme.ITEM_OPACITY_DEFAULT;
    private SignFeed feed;
    private AppPrefs prefs;
    private GpsInputs inputs;
    private CarFeed carFeed;
    /** The sign follows the car's HUD mode (S129f, S131): this drive's listener, and whether it holds the shared poll of the Dynamic switch. */
    private HudModes.Listener modeListener;
    private boolean modeHeld;
    private MapCache.Listener packListener;
    private String switchingToPack;
    private long lastRegionCheckMs;
    private ChimePlayer chime;
    /** The gear tones' own 100 ms read of the gear, running only while their switch is on and this drive runs (gear-tones G3, G7 N1). */
    private GearToneFeed gearTones;
    private Anim.Every ticks;
    /** Watches for a plug-in while the app is open (charge-tracker T1). */
    private ChargeWatch chargeWatch;
    private Anim.Frames frames;
    private BroadcastReceiver screenOff;
    private RailPlacer placer;
    /** True after the floating power bar's own Close button, until the next drive starts (power-float-controls C1a). The drive reads it in floatWanted, so a closed bar with the HUD bar off has no poll. */
    private static volatile boolean floatClosed;
    /** The open Settings screen, told when Close hides the bar so its Power bar page shows the line at once (C2b); null when none is open. */
    private static volatile Runnable floatWatcher;

    private QuickControl quick;
    /** The sprint overlay (SP5): its one window and the logic round it, made with the drive and gone with it; the home card's Arm reaches the overlay through {@link SprintOverlay#shared}. */
    private SprintWindow sprintWindow;
    private SprintOverlay sprintOverlay;
    /** The sprint meter on the HUD (builder-34 S3): the picture and state the overlay last gave, null while none shows. The HUD adds no read of its own. */
    private SprintHud.Picture sprintPic;
    private int sprintState = SprintRun.CLOSED;
    private final QuickSession session = QuickSession.shared();
    private SharedPreferences.OnSharedPreferenceChangeListener changed;
    /** The chime state the notification's action was made for; a stored change to it makes the notification again (S173 C4). */
    private boolean notifChime;
    /** The channel the notification posts on, chosen once when the drive starts (N2e), so a change on the About page waits for the next drive. */
    private String notifChannel = CHANNEL;
    private boolean night;
    private boolean hudWhiteFace;
    private int opacity = Theme.OPACITY_DEFAULT;

    /** True from the moment the rail is up until the service ends. Dies with the process, so a kill shows "Stopped" (F7). */
    static boolean running() {
        return running;
    }

    /** The floating bar's Close button: the bar stays down for this drive. The Reset and the "On centre screen" switch leave it alone. */
    static void closeFloat() {
        floatClosed = true;
        Runnable watcher = floatWatcher;
        if (watcher != null) {
            watcher.run();
        }
    }

    /** Settings, while it is in front, asks to be told when the floating bar is closed; null when it leaves. */
    static void watchFloat(Runnable watcher) {
        floatWatcher = watcher;
    }

    /** The Power bar page's Show again: the stored state (full or mini) comes back at the next tick. */
    static void showFloatAgain() {
        floatClosed = false;
    }

    /** True while a drive runs and the floating bar is closed for it: the page says "Hidden for this drive". No drive, no line. */
    static boolean floatHidden() {
        return running && floatClosed;
    }

    /** True while a real warning shows, however faint. */
    static boolean warningShown() {
        return warning;
    }

    /** True while a real amber caution shows. */
    static boolean cautionShown() {
        return caution;
    }

    /** True while the car is moving, which is not the same as the drive running: that runs whenever the app is open. */
    static boolean moving() {
        return moving;
    }

    /** The speed source's word, the car's reason for no speed (or null) and the limit's age text, as the last refresh left them; null when no drive runs. */
    static String[] sourceNow() {
        return running ? sourceNow : null;
    }

    /** Shows or clears a live speed-camera preview on both the rail and HUD while testing from Settings. */
    static void setCamPreview(CameraState preview) {
        camPreview = preview;
        HudWindow.camDemo(preview);
        DriveService d = activeDrive;
        if (d != null && d.controller != null) {
            d.refresh();
        }
    }

    /** Marks a user camera at the running drive's last GPS fix (S126e); returns a feedback line or null if no GPS fix / at cap. */
    static String markCameraNow() {
        DriveService d = activeDrive;
        return d == null ? null : d.markCameraHere();
    }

    /** Applies staged or saved centre-screen rail and floating power-bar places immediately during a pad drag (F4). */
    static void refreshScreenPosition() {
        DriveService d = activeDrive;
        if (d == null || d.controller == null) {
            return;
        }
        Options options = d.prefs.options();
        d.placer.apply(options);
        if (d.powerWindow != null) {
            PowerBar.Look bar = d.prefs.powerLook();
            boolean awake = d.getSystemService(PowerManager.class).isInteractive();
            d.applyPower(bar, awake, d.hudBarWanted(bar, awake));
        }
    }

    /**
     * True for a stored change that only touches the rail's list: it must not run the full re-apply, and never restarts or
     * reverses a motion (S96 C6).
     */
    static boolean railOnly(String key) {
        return SettingsCodec.RAIL_EXPANDED.equals(key);
    }

    /** False for the stored open page of Settings: it is not a setting and must not re-apply the drive. */
    static boolean isSetting(String key) {
        return !SettingsCodec.SETTINGS_PAGE.equals(key);
    }

    /** True for a key of the sprint overlay (its size, its place, its measure): the overlay re-places itself from its own state, so no reaction runs (designer-02 F6, O28). */
    static boolean sprintOnly(String key) {
        return key != null && key.startsWith(SprintSize.PREFIX);
    }

    /** True for a key of the sprint meter on the HUD: it has its own reaction, never the full re-apply and never dropped (builder-34 Z3). */
    static boolean sprintHudOnly(String key) {
        return key != null && key.startsWith(SettingsCodec.SPRINT_HUD_PREFIX);
    }

    /** What a stored change asks of the running drive. */
    interface Reactions {
        void edits();

        void rail();

        void settings();

        /** The sprint meter's switch, width or place changed: the HUD is applied again, the run and the sign are not touched. */
        default void sprintHud() {
        }
    }

    /** Sends a changed key to the one reaction it asks for; the stored open page asks for none. */
    static void route(String key, Reactions r) {
        if (AppPrefs.EDITS_REV.equals(key)) {
            r.edits();
        } else if (railOnly(key)) {
            r.rail();
        } else if (sprintOnly(key)) {
            // the panel's size and place are written at the end of a drag by the overlay itself: nothing to apply
            return;
        } else if (sprintHudOnly(key)) {
            r.sprintHud();
        } else if (isSetting(key)) {
            r.settings();
        }
    }

    /** Frames run while the engine's effects move, or while the rail's list moves where it can be seen (S93: none while idle). */
    static boolean needsFrames(boolean engineMoving, boolean railMoving, boolean railShown) {
        return engineMoving || (railMoving && railShown);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            OpenStart.markStopped();
            stopDrive();
        } else if (ACTION_CHIME.equals(action)) {
            // A Chime action with no drive running is stale: it never starts one (S173 attack 1)
            if (controller != null) {
                prefs.setChimeOn(ChimeToggle.next(prefs.chimeOn()));
            } else {
                stopSelf();
            }
        } else if (ACTION_EXIT.equals(action)) {
            // The same Exit as the hub's, and it never starts a drive (S180, S185)
            AppExit.all(this);
            stopSelf();
        } else if (controller == null) {
            // The overlay permission can be revoked between the tap and here: end quietly (R2)
            if (android.provider.Settings.canDrawOverlays(this)) {
                beginDrive();
            } else {
                stopSelf();
            }
        }
        return START_NOT_STICKY;
    }

    /** The screen went off and the drive ends: the charging service takes over and, when the car is in P, waits for the plug (charge-tracker C5, T4). It reads the gear itself. */
    private void handOver() {
        ChargeStore.Prefs store = new ChargeStore.Prefs(this);
        // Only with something to do: the plug wait is on, or the car is plugged now (C16)
        if (store.enabled() && (store.waitMinutes() > 0 || ChargeReader.plugged(CarFeed.sensors()))) {
            ChargeService.start(this, ChargeTracker.HANDOVER);
        }
    }

    private void beginDrive() {
        // A new drive shows the floating bar again
        floatClosed = false;
        // The notification reads the chime switch, so the stored settings come first
        prefs = new AppPrefs(this);
        try {
            enterForeground();
        } catch (RuntimeException e) {
            stopSelf();
            return;
        }
        Options options = prefs.options();
        loadLooks();
        night = isNight(options);
        opacity = options.opacity;
        Theme.apply(night, opacity);
        Theme.glowPct = prefs.glowStrength();
        chime = new ChimePlayer(this);
        gearTones = GearToneFeed.real(prefs, chime);
        controller = new DriveController(MapFile.load(this), Anim::now, prefs.drive(), options, chime);
        // The owner's corrections (A7): read now, and again whenever the corrections screen changes them
        edits = EditStore.open(getFilesDir());
        edits.load();
        controller.setEdits(edits);
        cameras = new CameraEngine(CameraData.load(this), Anim::now);
        camSpeaker = new CameraSpeaker(this);
        syncCameras();
        controller.setCameras(cameras);
        packListener = new MapCache.Listener() {
            @Override
            public void onPackChanged(final PackMeta meta, final OsmLimits limits, final CameraFile cams) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {
                        switchingToPack = null;
                        if (controller != null) {
                            controller.reading(false);
                            controller.setMap(limits);
                        }
                        if (cameras != null) {
                            cameras.setFile(cams);
                        }
                        refresh();
                    }
                });
            }
        };
        MapCache.addListener(packListener);
        // A read that ended before the listener was there
        controller.reading(MapCache.waiting());
        controller.setMap(MapCache.limits(this));
        cameras.setFile(MapCache.cameras(this));
        window = new RailWindow(this);
        placer = new RailPlacer(this, window, prefs, new Runnable() {
            @Override
            public void run() {
                openSettings();
            }
        }, new Runnable() {
            @Override
            public void run() {
                if (quick != null) {
                    quick.visualTap();
                }
            }
        });
        view = new RailView(this, placer);
        placer.attach(view);
        view.setSize(prefs.railSize());
        view.setTabLook(prefs.tabLook());
        // The list opens in the state that is stored, with no motion (S93 case 16)
        view.startExpanded(prefs.railExpanded());
        view.startIcons(!prefs.hudOn(), !prefs.chimeOn(), QuickItems.visualOff(prefs, session), session.snoozing());
        // A finger on the rail wakes the sign at once, by this event and not by the tick (SF3 P8)
        view.onTouch(new Runnable() {
            @Override
            public void run() {
                refresh();
            }
        });
        view.setCovered(!railUp());
        placer.apply(options);
        hud = new HudWindow(this, false);
        signals = HudSignalFeed.real(new HudSignalFeed.Listener() {
            @Override
            public void onSignals(boolean left, boolean right) {
                if (hud != null) {
                    hud.signals(left, right);
                }
            }
        });
        bsmFeed = HudBsmFeed.real(new HudBsmFeed.Listener() {
            @Override
            public void onBsm(int left, int right) {
                if (hud != null) {
                    hud.bsm(left, right);
                }
            }
        });
        powerWindow = new PowerWindow(this, prefs);
        powerFeed = PowerFeed.real(new PowerFeed.Listener() {
            @Override
            public void onPower(double accel, double regen) {
                if (powerWindow != null) {
                    powerWindow.levels(accel, regen);
                }
                if (hud != null) {
                    hud.powerLevels(accel, regen);
                }
            }

            @Override
            public void onStop() {
                if (powerWindow != null) {
                    powerWindow.stop();
                }
                if (hud != null) {
                    hud.powerStop();
                }
            }
        });
        edgeWindow = RailWindow.edge(this);
        edgeView = new EdgeView(this);
        edgeRefused = false;
        feed = new SignFeed();
        feed.add(view);
        feed.add(hud);
        feed.add(edgeView);
        chargeWatch = new ChargeWatch(ChargeReader.real(), new Anim.Clock() {
            @Override
            public long now() {
                return Anim.now();
            }
        }, new Anim.Clock() {
            @Override
            public long now() {
                return System.currentTimeMillis();
            }
        }, new ChargeStore.Prefs(this), new Runnable() {
            @Override
            public void run() {
                if (!OpenStart.exited()) {
                    ChargeService.start(DriveService.this, ChargeTracker.WATCH);
                }
            }
        });
        ticks = new Anim.Every(Theme.Timing.TICK,new Runnable() {
            @Override
            public void run() {
                onTick();
            }
        });
        frames = new Anim.Frames(new Runnable() {
            @Override
            public void run() {
                refresh();
            }
        });
        controller.start();
        // A snooze or Hide everything that is still running from before this drive carries on (S67)
        applyQuickSession();
        // The edge goes up first, so the rail is added after it and sits on top: the glow never covers the Off button
        applyEdge();
        // Hide everything may still be on from before this drive: then only the quick button goes up (S83)
        if (railUp() && !window.show(view)) {
            stopDrive();
            return;
        }
        // The quick button is added after the rail, so it is on top of it (K57)
        quick = new QuickControl(this, prefs, session, placer, new Runnable() {
            @Override
            public void run() {
                onQuickChanged();
            }
        });
        quick.apply(options);
        sprintWindow = new SprintWindow(this, prefs, new SprintWindow.Around() {
            @Override
            public int[] rail() {
                return railUp() && window.shown() ? placer.rect() : null;
            }

            @Override
            public int[] quick() {
                return quick == null ? null : quick.box();
            }

            @Override
            public int[][] bar() {
                int[] box = powerWindow == null ? null : powerWindow.box();
                return box == null ? null : new int[][] {box};
            }

            @Override
            public void raise() {
                raiseAboveSprint();
            }
        });
        sprintOverlay = new SprintOverlay(SprintSession.shared(), sprintWindow, Anim::now, getResources().getDisplayMetrics().density);
        sprintWindow.attach(sprintOverlay);
        SprintOverlay.install(sprintOverlay);
        sprintOverlay.hud(new SprintOverlay.Hud() {
            @Override
            public void content(SprintContent c) {
                onSprintContent(c);
            }

            @Override
            public void gone() {
                onSprintGone();
            }
        });
        // The rail's Quick tile opens the panel on Sign; the panel's floating-bar rows go through the drive's own closed state and window (quick-hub Q1, Q2)
        placer.onQuick(new Runnable() {
            @Override
            public void run() {
                if (quick != null) {
                    quick.openFromRail();
                }
            }
        });
        placer.onCamMute(new Runnable() {
            @Override
            public void run() {
                long id = placer.lastCamMuteId();
                if (id != 0) {
                    boolean nowMuted = prefs.toggleCamMuted(id);
                    if (nowMuted && cameras != null) {
                        cameras.noteRailMuted(id);
                    }
                    syncCameras();
                    refresh();
                }
            }
        });
        placer.onSignDoubleTap(new Runnable() {
            @Override
            public void run() {
                if (quick != null) {
                    quick.markCameraFromSign();
                } else {
                    markCameraHere();
                }
            }
        });
        session.setCamera(new QuickSession.Camera() {
            @Override
            public String markHere() {
                return markCameraHere();
            }

            @Override
            public void undoLastMark() {
                undoLastCameraMark();
            }
        });
        session.setPower(new QuickSession.Power() {
            @Override
            public boolean floatClosed() {
                return floatClosed;
            }

            @Override
            public void setFloatClosed(boolean closed) {
                if (closed) {
                    closeFloat();
                } else {
                    showFloatAgain();
                }
            }

            @Override
            public void minimize() {
                if (powerWindow != null) {
                    powerWindow.minimizeBar();
                }
            }
        });
        screenOff = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                boolean awake = getSystemService(PowerManager.class).isInteractive();
                if (!awake) {
                    OpenStart.onSleep();
                }
                if (!awake && OpenStart.endsOnScreenOff(awake, prefs.devMode(), prefs.keepSign())) {
                    handOver();
                }
                if (OpenStart.endsOnScreenOff(awake, prefs.devMode(), prefs.keepSign())) {
                    stopDrive();
                } else if (controller != null) {
                    // A drive kept through sleep (S186b) still takes the power bars down and stops their poll at once
                    applyHud();
                }
            }
        };
        registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        // A change in Settings reaches the running drive within a second (S64). The preferences keep the listener only
        // weakly, so it lives in a field until the drive ends (K3)
        final Reactions reactions = new Reactions() {
            @Override
            public void edits() {
                onEditsChanged();
            }

            @Override
            public void rail() {
                onRailChanged();
            }

            @Override
            public void settings() {
                onSettingsChanged();
            }

            @Override
            public void sprintHud() {
                applyHud();
            }
        };
        changed = new SharedPreferences.OnSharedPreferenceChangeListener() {
            @Override
            public void onSharedPreferenceChanged(SharedPreferences p, String key) {
                route(key, reactions);
            }
        };
        prefs.listen(changed);
        inputs = new GpsInputs(this);
        inputs.start(controller);
        // The car's own speed and gear (S57); a P from the car ends nothing (S180)
        carFeed = CarFeed.real();
        carFeed.start(controller);
        gearTones.apply();
        modeListener = new HudModes.Listener() {
            @Override
            public void onShown(HudModes.Move move) {
                onModeShown(move);
            }
        };
        HudModes.shared().setShifts(prefs.hudShiftDynamicAll(), prefs.hudShiftNavAll(), prefs.hudShiftStyle());
        HudModes.shared().listen(modeListener);
        HudModeFeed.real().acquire();
        modeHeld = true;
        activeDrive = this;
        running = true;
        OwnScreen.listen(new Runnable() {
            @Override
            public void run() {
                onOwnScreenChanged();
            }
        });
        ticks.start();
        applyHud();
        refresh();
    }

    /** Reads the screen look and the HUD look again; a change reaches the rail, the edge and the HUD with the next refresh. */
    private void loadLooks() {
        look = prefs.screenLook();
        hudLook = prefs.hudLook();
        hudDoubleBlink = prefs.hudDoubleBlink();
        hudBlinkHalf = DoubleBlink.halfMs(prefs.hudDoubleBlinkSpeed());
        screenRest = prefs.signRest(false);
        hudRest = prefs.signRest(true);
        rollStyle = prefs.signRoll();
        screenOpacity = prefs.signOpacity(false);
        hudOpacity = prefs.signOpacity(true);
    }

    /** Opens, moves or closes the HUD sign to match the stored settings; runs at every tick, so a change lands within 1 s (S54). */
    private void applyHud() {
        boolean sign = session.hudShown(prefs.hudOn());
        // The window also stays up, drawing no sign, while the border of the visible area is on (S117)
        hud.signShown(sign);
        // The turn-signal arrows show whenever the HUD is on and their switch is on, with or without a limit sign (hud-signals D5 C2)
        boolean arrows = session.hudShown(prefs.hudSignals());
        // The blind-spot orange edge alert shows whenever its switch is on and the HUD is not hidden (hud-bsm)
        HudBsm.Config bsmCfg = prefs.hudBsmConfig();
        boolean bsm = session.hudShown(bsmCfg.on);
        // The power bar: both places need the screen on, their own switch and nothing hidden; a sleeping screen has no bar and no poll (power-bar D4)
        PowerBar.Look bar = prefs.powerLook();
        boolean awake = getSystemService(PowerManager.class).isInteractive();
        boolean hudBar = hudBarWanted(bar, awake);
        int[] meter = sprintBox(HudModes.shared().shown());
        if (!HudLayout.windowWanted(sign, HudWindow.borderOn(), arrows, hudBar, meter != null, bsm)) {
            hud.sprint(false, null, null);
            hud.close();
        } else if (hud.isOpen()) {
            int[] box = prefs.hudBox(HudModes.shared().shown());
            int[][] ab = prefs.hudArrows(HudModes.shared().shown());
            hud.arrows(arrows, ab[0], ab[1]);
            hud.looks(prefs.signalSpec(HudModes.shared().shown()));
            hud.bsmConfig(bsmCfg.withOn(bsm));
            hud.power(hudBar, bar, prefs.hudPowerBox(HudModes.shared().shown()));
            hud.sprint(meter != null, meter, sprintPic);
            HudWindow.guideFull(prefs.hudAreaFull());
            hud.area(prefs.hudArea(), prefs.hudInsets());
            hud.placeAt(box[0], box[1], prefs.hudSize(), HudModes.Move.NONE);
        } else {
            int[] box = prefs.hudBox(HudModes.shared().shown());
            int[][] ab = prefs.hudArrows(HudModes.shared().shown());
            hud.arrows(arrows, ab[0], ab[1]);
            hud.looks(prefs.signalSpec(HudModes.shared().shown()));
            hud.bsmConfig(bsmCfg.withOn(bsm));
            hud.power(hudBar, bar, prefs.hudPowerBox(HudModes.shared().shown()));
            hud.sprint(meter != null, meter, sprintPic);
            HudWindow.guideFull(prefs.hudAreaFull());
            hud.area(prefs.hudArea(), prefs.hudInsets());
            hud.openAt(box[0], box[1], prefs.hudSize());
        }
        // One timer, only while the switch is on and the window is really up; the end of any of those stops it
        if (HudLayout.pollWanted(arrows, hud.showing())) {
            signals.start();
        } else {
            signals.stop();
        }
        if (HudLayout.pollWanted(bsm, hud.showing())) {
            bsmFeed.start();
        } else {
            bsmFeed.stop();
        }
        applyPower(bar, awake, hudBar);
    }

    /** Whether the HUD's power bar is wanted: its own rule, and not while the sprint meter shows on the HUD (builder-34 H13). The one place the three calls of {@code hud.power} take it from. */
    private boolean hudBarWanted(PowerBar.Look bar, boolean awake) {
        return PowerBar.hudWanted(awake, bar.hudOn, session.hidden()) && !sprintUp();
    }

    /** The sprint meter's box in a mode now, or null while it is not wanted or has no place clear of the sign. */
    private int[] sprintBox(HudMode mode) {
        return sprintPic != null && SprintHud.wanted(prefs.sprintHudOn(), sprintState, session.hidden()) ? prefs.sprintHudBox(mode) : null;
    }

    /** True while the sprint meter is up on the HUD. */
    private boolean sprintUp() {
        return sprintBox(HudModes.shared().shown()) != null;
    }

    /** The overlay drew again: the HUD takes the same content. Only the meter's picture changes while it is up; the window and the bar are applied again when it comes or goes. */
    private void onSprintContent(SprintContent c) {
        boolean was = sprintPic != null;
        sprintState = c.state;
        sprintPic = SprintHud.picture(c);
        if (controller == null || !was && sprintPic == null) {
            return;
        }
        int[] box = sprintBox(HudModes.shared().shown());
        if (was == (sprintPic != null) && box == null && !hud.sprintShown()) {
            return;   // nothing shown and nothing to show: the 1 s tick applies a change of the switch, the hide or the place
        }
        if (was == (sprintPic != null) && hud.isOpen() && box != null && hud.sprintShown()) {
            hud.sprint(true, box, sprintPic);
        } else {
            applyHud();
        }
    }

    /** The panel closed by any path: the meter goes in the same call. */
    private void onSprintGone() {
        sprintPic = null;
        sprintState = SprintRun.CLOSED;
        if (controller != null) {
            applyHud();
        }
    }

    /**
     * The centre-screen bar goes up or down, and the one poll of its readings runs while a bar that is really up needs them: the window is
     * shown, or the HUD window is up with its bar on. Both places off, a sleeping screen, hidden everything and the end of the drive stop it.
     */
    private void applyPower(PowerBar.Look bar, boolean awake, boolean hudBar) {
        boolean floating = PowerBar.floatWanted(awake, bar.floatOn, session.hidden() || ownHides(), floatClosed);
        powerWindow.apply(floating, bar);
        powerFeed.look(bar);
        if (PowerBar.pollWanted(floating && powerWindow.shown(), hudBar && hud.showing())) {
            powerFeed.start();
        } else {
            powerFeed.stop();
        }
    }

    /**
     * The car's HUD mode changed, or the Layout page chose one (S131, L12): the sign, the arrows and the power bar go to that mode's place, gliding. Only while the
     * HUD window is up; one that is closed, or off, is simply at the new place when it comes back, with no frames (S129e).
     */
    private void onModeShown(HudModes.Move move) {
        if (controller == null || !hud.isOpen()) {
            return;
        }
        int[] box = prefs.hudBox(HudModes.shared().shown());
        int[][] ab = prefs.hudArrows(HudModes.shared().shown());
        hud.arrows(session.hudShown(prefs.hudSignals()), ab[0], ab[1], move);
        hud.looks(prefs.signalSpec(HudModes.shared().shown()));
        hud.power(hudBarWanted(prefs.powerLook(), getSystemService(PowerManager.class).isInteractive()), prefs.powerLook(), prefs.hudPowerBox(HudModes.shared().shown()), move);
        int[] meter = sprintBox(HudModes.shared().shown());
        hud.sprint(meter != null, meter, sprintPic, move);
        hud.area(prefs.hudArea(), prefs.hudInsets());
        hud.placeAt(box[0], box[1], prefs.hudSize(), move);
    }

    /**
     * Puts the edge window up or takes it down to match the look. It stays up, drawing nothing, while a place is chosen;
     * it is not touchable and its alpha is at most 0.8, so a tap still reaches the app under it (K20). When it comes up
     * after the rail, the rail is added again so it stays on top (K33).
     */
    private void applyEdge() {
        boolean want = session.edgeShown(look.edge);
        if (!want) {
            edgeRefused = false;
            edgeWindow.hide();
        } else if (!edgeWindow.shown() && !edgeRefused) {
            boolean railUp = window.shown();
            if (railUp) {
                window.hide();
            }
            // A refusal costs the edge only: the rail and the chime go on
            edgeRefused = !edgeWindow.show(edgeView);
            if (railUp && !window.show(view)) {
                stopDrive();
            } else if (railUp && quick != null) {
                // The rail is on top again; the button goes back above it
                quick.raise();
            }
        }
    }

    /**
     * The sprint panel was just added (SP21.5, V5): every other overlay goes on top of it again, in the order that keeps them stacked as before: the edge, the rail, the
     * quick button, the floating bar with its strip, then an open quick panel. A one-frame blink of the rail is the cost; it happens while armed, before the car moves.
     */
    private void raiseAboveSprint() {
        if (edgeWindow.shown()) {
            edgeWindow.hide();
            edgeRefused = !edgeWindow.show(edgeView);
        }
        if (window.shown()) {
            window.hide();
            if (!window.show(view)) {
                stopDrive();
                return;
            }
        }
        if (quick != null) {
            quick.raise();
        }
        if (powerWindow != null) {
            powerWindow.raise();
        }
        if (quick != null) {
            quick.raisePanel();
        }
    }

    /**
     * Takes the rail's window down while everything is hidden and puts it back, under the quick button, when it is shown
     * again (S83). The edge is already up by then, so the rail ends on top of it.
     */
    private void applyRail() {
        if (!railUp()) {
            window.hide();
        } else if (!window.shown()) {
            if (!window.show(view)) {
                stopDrive();
            } else if (quick != null) {
                quick.raise();
            }
        }
    }

    /** The channel for the Drive notification setting: With sound is the DEFAULT channel, Silent the LOW one (N2e). */
    static String channelFor(boolean quiet) {
        return quiet ? QUIET_CHANNEL : CHANNEL;
    }

    /** The notification's actions in order: Stop, then the chime switch (what a tap does, S185), then Exit. */
    static String[] actionTitles(boolean chimeOn) {
        return new String[] {"Stop", ChimeToggle.actionLabel(chimeOn), "Exit"};
    }

    private PendingIntent action(int code, String action) {
        return PendingIntent.getService(this, code, new Intent(this, DriveService.class).setAction(action), Theme.PENDING_IMMUTABLE);
    }

    private Notification buildNotification() {
        notifChime = prefs.chimeOn();
        PendingIntent stop = action(0, ACTION_STOP);
        PendingIntent chimeAction = action(1, ACTION_CHIME);
        PendingIntent exit = action(2, ACTION_EXIT);
        PendingIntent[] intents = {stop, chimeAction, exit};
        String[] titles = actionTitles(notifChime);
        Notification.Builder b = new Notification.Builder(this, notifChannel)
                .setSmallIcon(getApplicationInfo().icon)
                .setContentTitle("Speed Limit: showing on the screen")
                .setContentText("Use Stop or Exit here, or Exit in the app")
                .setOngoing(true)
                .setOnlyAlertOnce(true);
        for (int i = 0; i < titles.length; i++) {
            b.addAction(new Notification.Action.Builder(0, titles[i], intents[i]).build());
        }
        return b.build();
    }

    /** A stored chime change made the action's label stale: the same notification id is updated in place, without alerting again. */
    private void refreshNotification() {
        if (prefs.chimeOn() == notifChime) {
            return;
        }
        getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, buildNotification());
    }

    private void enterForeground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Speed limit display", NotificationManager.IMPORTANCE_DEFAULT);
        channel.enableVibration(false);
        nm.createNotificationChannel(channel);
        nm.createNotificationChannel(new NotificationChannel(QUIET_CHANNEL, "Speed limit display (silent)", NotificationManager.IMPORTANCE_LOW));
        notifChannel = channelFor(prefs.driveNotifQuiet());
        Notification n = buildNotification();
        if (Build.VERSION.SDK_INT >= Theme.FIRST_TYPED_FOREGROUND_API) {
            // The type "location" needs no extra permission on Android 12, the head unit (DECISIONS S50)
            startForeground(NOTIFICATION_ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else {
            startForeground(NOTIFICATION_ID, n);
        }
    }


    private boolean isNight(Options options) {
        return Theme.nightFor(options.theme, getResources().getConfiguration().uiMode);
    }

    /** Opens Settings as one instance on top of whatever app is in front (K19). */
    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class).addFlags(Theme.INTENT_NEW_TASK | Theme.INTENT_SINGLE_TOP));
    }

    /** Day, night and the rail's opacity again. The state and the pulse phase are kept. */
    private void restyle(Options options) {
        boolean nightNow = isNight(options);
        int glow = prefs.glowStrength();
        boolean hudWhite = prefs.hudSignWhite();
        if (hudWhite != hudWhiteFace || hudWhite != SignRenderer.hudWhiteFace()) {
            hudWhiteFace = hudWhite;
            SignRenderer.setHudWhiteFace(hudWhite);
            hud.restyle();
        }
        if (nightNow != night || options.opacity != opacity || glow != Theme.glowPct) {
            night = nightNow;
            opacity = options.opacity;
            Theme.apply(nightNow, opacity);
            Theme.glowPct = glow;
            view.restyle();
            hud.restyle();
            edgeView.restyle();
            if (quick != null) {
                quick.restyle();
            }
            // the sprint panel is drawn again in place: no window is added, no read is held (V21)
            if (sprintWindow != null) {
                sprintWindow.restyle();
            }
        }
    }

    /** The session switches of the quick button carried into the engine: only a change is sent (S67). */
    private void applyQuickSession() {
        controller.quick(session.snoozing(), QuickItems.visualOff(prefs, session), session.hidden());
        // Hide everything ends the sprint, and showing again does not bring it back (O31)
        if (session.hidden() && sprintOverlay != null) {
            sprintOverlay.hidden();
        }
    }

    /** The rail's sign is up unless Hide everything is on or one of our own screens is in front with the switch off (SS6, SS14). */
    private boolean railUp() {
        return session.railShown() && !ownHides() && prefs.slScreen();
    }

    /** One of our own screens is in front and the switch lets the sign, rail and power bar step aside (SS14); the one gate for both. */
    private boolean ownHides() {
        return OwnScreen.steps(prefs.showOverOwn());
    }

    /** One of our screens came to the front or left it (SS6): the floating power bar and the rail's sign go or come back at once, not on the next tick. */
    private void onOwnScreenChanged() {
        if (controller == null) {
            return;
        }
        if (sprintOverlay != null) {
            sprintOverlay.front(OwnScreen.count());
        }
        applyHud();
        refresh();
    }

    /** The quick button changed a switch or a setting: the engine and the rail show it now. */
    private void onQuickChanged() {
        if (controller == null) {
            return;
        }
        applyQuickSession();
        applyHud();
        refresh();
    }

    /** The rail's size, the quick button and its switches follow the stored settings. */
    private void applyQuick(Options options) {
        view.setSize(prefs.railSize());
        view.setTabLook(prefs.tabLook());
        if (quick != null) {
            quick.apply(options);
        }
    }

    /** The rail's list was opened or closed: only the rail follows, with no re-apply of the engine or the looks (S96 C6). */
    private void onRailChanged() {
        if (controller == null) {
            return;
        }
        view.setExpanded(prefs.railExpanded());
        refresh();
    }

    /** The stored settings changed: carry them into the running engine, the rail and the HUD. */
    private void onSettingsChanged() {
        if (controller == null) {
            return;
        }
        loadLooks();
        syncCameras();
        HudModes.shared().setShifts(prefs.hudShiftDynamicAll(), prefs.hudShiftNavAll(), prefs.hudShiftStyle());
        Options options = prefs.options();
        controller.apply(prefs.settings(), options);
        restyle(options);
        applyQuick(options);
        applyQuickSession();
        view.setExpanded(prefs.railExpanded());
        placer.apply(options);
        if (quick != null) {
            quick.dock(options);
        }
        applyHud();
        gearTones.apply();
        refreshNotification();
        refresh();
    }

    /** The corrections screen changed the edits: read the file again and tell the controller (A7, within a second). */
    private void onEditsChanged() {
        if (controller == null) {
            return;
        }
        edits.load();
        controller.editsChanged();
        refresh();
    }

    private void onTick() {
        if (controller == null) {
            return;
        }
        // Overlay permission taken away while running (G11)
        if (!android.provider.Settings.canDrawOverlays(this)) {
            stopDrive();
            return;
        }
        chargeWatch.tick();
        loadLooks();
        syncCameras();
        HudModes.shared().setShifts(prefs.hudShiftDynamicAll(), prefs.hudShiftNavAll(), prefs.hudShiftStyle());
        Options options = prefs.options();
        restyle(options);
        applyQuick(options);
        applyQuickSession();
        view.setExpanded(prefs.railExpanded());
        placer.apply(options);
        applyHud();
        gearTones.apply();
        controller.tick();
        checkRegionForGps();
        refresh();
    }

    /** Auto-switches to another installed regional pack if GPS crosses clearly past a border (with hysteresis). */
    private void checkRegionForGps() {
        // A drive without a map asks again, one map enabled or many: after memory ran out the holder reads once a minute at most (R70 c)
        MapCache.limits(this);
        if (!prefs.mapAutoSwitch()) {
            return;
        }
        long now = Anim.now();
        if (now - lastRegionCheckMs < Theme.MAP_CONFIRM_MS || switchingToPack != null) {
            return;
        }
        lastRegionCheckMs = now;
        CarInputs.Fix loc = ApproxLocation.cached(this);
        if (loc == null) {
            return;
        }
        java.util.List<PackMeta> installed = MapCache.choosable(this);
        if (installed.size() <= 1) {
            return;
        }
        String current = MapCache.activeId(this);
        final String want = RegionSelector.pick(loc.lat, loc.lon, current, installed);
        if (want == null || want.equals(current)) {
            return;
        }
        switchingToPack = want;
        final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                MapCache.switchTo(DriveService.this, want);
                // A switch that failed tells nobody: asked again later, not held back for good
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        switchingToPack = null;
                    }
                });
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private void refresh() {
        if (controller == null) {
            return;
        }
        // One state per refresh, and the same SignState goes to the rail and the HUD (S53 H11)
        controller.showInP(prefs.showInP());
        controller.hudDoubleBlink(hudDoubleBlink);
        controller.hudBlinkHalf(hudBlinkHalf);
        // The rolling number: which places draw the sign, the owner's style, and the gate with each place's size (sign-roll SR6)
        controller.rolls(railUp() && !view.isHidden(), railUp() && view.isHidden(), session.hudShown(prefs.hudOn()) && hud.showing() && !HudWindow.playing(),
                rollStyle, rollGate);
        controller.places(restPlace(false), restPlace(true));
        RailState state = controller.state();
        state.hudOn = prefs.hudOn();
        state.chimeOn = prefs.chimeOn();
        state.noHud = state.hudOn && !hud.found();
        state.look = look;
        state.hudLook = hudLook;
        state.signOpacity = prefs.signOpacity(false);
        state.hudSignOpacity = prefs.signOpacity(true);
        warning = state.warn > 0;
        caution = state.caution > 0;
        sourceNow = new String[] {state.speedLabel, state.carWhy, state.osmAge};
        moving = controller.moving();
        state.paused = session.paused();
        state.visualOff = QuickItems.visualOff(prefs, session);
        state.snoozing = session.snoozing();
        if (camPreview != null && !state.camera.active) {
            state.camera = camPreview;
            state.hudCamera = camPreview;
        }
        String phrase = cameras == null ? null : cameras.takePendingSpeech();
        if (phrase != null && camSpeaker != null) {
            camSpeaker.speak(phrase, prefs.settings().chimeChannel);
        }
        view.setCovered(!railUp());
        applyEdge();
        if (controller != null) {
            applyRail();
        }
        if (controller == null) {
            // The rail could not be put back: the drive has just ended
            return;
        }
        // The state goes in first, so a layout it changes reaches the window in this same frame (S96 C2)
        feed.push(state);
        if (hud != null) {
            hud.camera(state.hudCamera);
        }
        if (sprintOverlay != null) {
            sprintOverlay.limit(state.hudText);
            sprintOverlay.tick(prefs.devMode());
        }
        // The window is as big as the rail is now, and moves with it, in one update per frame (S96 C2)
        placer.follow();
        view.sync();
        if (needsFrames(controller.animating(), view.moving(), railUp())) {
            frames.start();
        } else {
            frames.stop();
        }
    }

    /**
     * The rolling number's gate (sign-roll SR5, SR6 2): each place reports its own size, so a place whose digits cannot keep clear of the ring and the mark shows the new
     * number at once while the others roll. The hidden tab's number box already keeps clear, so its only test is that both numbers are digits.
     */
    private final SignRoll.Gate rollGate = new SignRoll.Gate() {
        @Override
        public boolean rolls(int place, String from, String to, boolean mark) {
            if (place == SignRoll.TAB) {
                return SignRoll.number(from) >= 0 && SignRoll.number(to) >= 0;
            }
            float d = place == SignRoll.HUD ? hud.signPx() : view.rollDiameter();
            return d > 0 && SignRenderer.rollRow(d, from, to, mark) != null;
        }

        @Override
        public long key(int place) {
            if (place == SignRoll.TAB) {
                return view.tabKey();
            }
            return (long) ((place == SignRoll.HUD ? hud.signPx() : view.rollDiameter()) * Theme.SIGN_ROLL_KEY);
        }
    };

    /**
     * What the sign's rest needs of one place (SF3 P7, P8): the rail is visible while it is up, the HUD while its window is up with no Preview
     * playing, and the rail's never in the tab. A finger, the tab, the open or moving list and a Settings page that adjusts the sign (SF4) hold it full. The Opacities are read with the looks, not per frame.
     */
    private SignRest.Place restPlace(boolean hudPlace) {
        if (hudPlace) {
            return new SignRest.Place(hudRest, session.hudShown(prefs.hudOn()) && hud.showing() && hud.drawn() && !HudWindow.playing(), SignHold.hud(), camPreview != null && camPreview.onHud(), hudOpacity);
        }
        boolean hold = view.touching() || view.isHidden() || view.listProgress() > 0 || SignHold.screen();
        return new SignRest.Place(screenRest, railUp() && !view.isHidden(), hold, screenOpacity);
    }

    /** F4/F5/F6: everything off and the service ended. */
    private void stopDrive() {
        teardown();
        stopForeground(true);
        stopSelf();
    }

    private void teardown() {
        if (controller == null) {
            return;
        }
        OwnScreen.listen(null);
        ticks.stop();
        frames.stop();
        if (carFeed != null) {
            carFeed.stop();
            carFeed = null;
        }
        if (inputs != null) {
            inputs.stop();
            inputs = null;
        }
        ApproxLocation.flush(this);
        if (modeListener != null) {
            HudModes.shared().unlisten(modeListener);
            modeListener = null;
        }
        if (packListener != null) {
            MapCache.removeListener(packListener);
            packListener = null;
        }
        if (modeHeld) {
            HudModeFeed.real().release();
            modeHeld = false;
        }
        if (changed != null) {
            prefs.unlisten(changed);
            changed = null;
        }
        if (gearTones != null) {
            gearTones.stop();
            gearTones = null;
        }
        chime.cancel();
        if (quick != null) {
            quick.stop();
            quick = null;
        }
        if (signals != null) {
            signals.stop();
            signals = null;
        }
        if (bsmFeed != null) {
            bsmFeed.stop();
            bsmFeed = null;
        }
        if (powerFeed != null) {
            powerFeed.stop();
            powerFeed = null;
        }
        if (powerWindow != null) {
            powerWindow.hide();
            powerWindow = null;
        }
        if (sprintOverlay != null) {
            SprintOverlay.install(null);
            sprintOverlay.hud(null);
            sprintOverlay.release();
            sprintOverlay = null;
        }
        if (sprintWindow != null) {
            sprintWindow.hide();
            sprintWindow = null;
        }
        hud.close();
        edgeWindow.hide();
        view.release();
        window.hide();
        if (screenOff != null) {
            unregisterReceiver(screenOff);
            screenOff = null;
        }
        session.setCamera(null);
        if (activeDrive == this) {
            activeDrive = null;
        }
        if (camSpeaker != null) {
            camSpeaker.release();
            camSpeaker = null;
        }
        cameras = null;
        controller = null;
        running = false;
        warning = false;
        caution = false;
        moving = false;
    }

    private void syncCameras() {
        if (cameras != null && prefs != null) {
            cameras.setConfig(prefs.camConfig());
            cameras.setMuted(prefs.camMuted());
            cameras.setUserCameras(prefs.camUsers());
        }
    }

    private String markCameraHere() {
        if (cameras == null || prefs == null || !cameras.hasFix()) {
            return null;
        }
        java.util.List<CameraStore.UserCamera> users = prefs.camUsers();
        int today = 0;
        CameraStore.UserCamera added = CameraStore.markHere(users, cameras.lastLat(), cameras.lastLon(),
                cameras.lastHeading(), cameras.lastGpsKmh(), today);
        if (added == null) {
            return null;
        }
        lastMarkedCamId = added.id;
        prefs.setCamUsers(users);
        syncCameras();
        if (view != null) {
            view.showCameraMarked();
        }
        return added.bearing == CameraFile.BEARING_UNKNOWN
                ? "Camera marked (both ways · " + users.size() + " saved)"
                : "Camera marked (" + added.bearing + "° · " + users.size() + " saved)";
    }

    private void undoLastCameraMark() {
        if (prefs == null || lastMarkedCamId == 0) {
            return;
        }
        java.util.List<CameraStore.UserCamera> users = prefs.camUsers();
        if (CameraStore.removeUser(users, lastMarkedCamId)) {
            prefs.setCamUsers(users);
            syncCameras();
        }
        lastMarkedCamId = 0;
    }

    @Override
    public void onDestroy() {
        teardown();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
