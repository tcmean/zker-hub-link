package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * UI step 3 (S173 "Step 3", S185, ui builder 11): the drive notification has the actions Stop, Chime and Exit. The service cannot
 * run on the JVM, so the pure parts run and the rest is pinned in source (SourcePins); what only the car shows is in the report.
 */
public final class NotifyTests {
    private static Path probeDir;
    private static SourcePins pins;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        pins = new SourcePins(probe);
        passed = 0;
        failures.clear();
        run("S173 C1 the actions are Stop, Chime, Exit in that order and at most NOTIF_ACTIONS_MAX", NotifyTests::actionList);
        run("S185 J5 the chime action reads Mute chime while on, Unmute chime while off, whatever the snooze", NotifyTests::chimeLabel);
        run("S173 C2 the notification's Stop is as it was and stays the off switch", NotifyTests::stopKept);
        run("S173 attack 1 a stale Chime or Exit action never starts a drive", NotifyTests::staleActions);
        run("S173 C3, attack 2: Exit is one shared method, called by the hub and the notification", NotifyTests::exitShared);
        run("S173 C4, attacks 4, 5: Chime flips the rail's key; the label follows a change and the rebuild alerts once", NotifyTests::chimeFollows);
        run("S173 C10, attack 9: three actions, immutable PendingIntents, no receiver, no exported part, 7 permissions", NotifyTests::safety);
        run("ui14 P7: beginDrive stores prefs before it enters the foreground, as the notification reads them", NotifyTests::prefsFirst);
        run("N1 the readout line: enabled or disabled, the channel's importance, the active notifications", NotifyTests::probeLine);
        run("N1 the readout is read-only: it posts, cancels and changes no notification or channel", NotifyTests::probeReadOnly);
        run("N2d both drive channels exist (DEFAULT with sound, LOW silent), none is deleted, no setSound, vibration off, alert once", NotifyTests::driveChannel);
        run("N2e Drive notification: Silent posts on LOW, With sound on DEFAULT, key default With sound, in Reset all, row after the Settings card for everyone, readout follows it", NotifyTests::driveNotifChoice);
        run("N2a no android.net class is referenced outside TomTomClient", NotifyTests::noNetworkOutsideTomTom);
        run("N1d readoutWanted is true only when About is open, developer mode is on, no setup, no What's new, the window focused (32 combinations)", NotifyTests::readoutRule);
        run("N1 the readout is in About in developer mode only, refreshed by one Anim timing and stopped on leave", NotifyTests::probeWiring);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " notify check(s) failed: " + failures);
        }
        System.out.println("notify: " + passed + " passed");
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   notify " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL notify " + name + ": " + t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static Object call(String cls, String method, Class<?> type, Object arg) throws Exception {
        java.lang.reflect.Method m = Class.forName("com.zkerhub.link.app." + cls).getDeclaredMethod(method, type);
        m.setAccessible(true);
        return m.invoke(null, arg);
    }

    private static int max() throws Exception {
        java.lang.reflect.Field f = Class.forName("com.zkerhub.link.app.Theme").getDeclaredField("NOTIF_ACTIONS_MAX");
        f.setAccessible(true);
        return f.getInt(null);
    }

    static void actionList() throws Exception {
        check(max() == 3, "NOTIF_ACTIONS_MAX is " + max());
        for (boolean on : new boolean[] {true, false}) {
            String[] t = (String[]) call("DriveService", "actionTitles", boolean.class, on);
            check(t.length <= max(), "more actions than the maximum: " + t.length);
            check(java.util.Arrays.equals(t, new String[] {"Stop", on ? "Mute chime" : "Unmute chime", "Exit"}), "titles " + java.util.Arrays.toString(t));
        }
        // The notification builds one action per title in one loop, and no other addAction exists (a fourth would show on the shade)
        pins.times("DriveService", ".addAction(", 1);
        pins.times("DriveService", "for (int i = 0; i < titles.length; i++)", 1);
    }

    static void chimeLabel() throws Exception {
        check("Mute chime".equals(call("ChimeToggle", "actionLabel", boolean.class, true)), "on");
        check("Unmute chime".equals(call("ChimeToggle", "actionLabel", boolean.class, false)), "off");
        // The rail keeps its own state label
        check("Chime on".equals(call("ChimeToggle", "label", boolean.class, true)), "rail on");
        check("Chime off".equals(call("ChimeToggle", "label", boolean.class, false)), "rail off");
        // The snooze is not read when the title is made: the action is shown and flips the stored switch
        pins.same("DriveService", "static String[] actionTitles(boolean chimeOn)",
                "{return new String[] {\"Stop\", ChimeToggle.actionLabel(chimeOn), \"Exit\"};}");
    }

    static void stopKept() throws Exception {
        pins.times("DriveService", "setAction(ACTION_STOP)", 0);
        pins.times("DriveService", "action(0, ACTION_STOP)", 1);
        pins.times("DriveService", "if (ACTION_STOP.equals(action)) {OpenStart.markStopped();stopDrive();}", 1);
        // Stop is the first title, and the first intent
        pins.times("DriveService", "new String[] {\"Stop\", ChimeToggle.actionLabel(chimeOn), \"Exit\"}", 1);
        pins.times("DriveService", "PendingIntent[] intents = {stop, chimeAction, exit};", 1);
    }

    static void staleActions() throws Exception {
        // Chime and Exit are answered before the branch that begins a drive; with no controller neither one reaches beginDrive
        pins.same("DriveService", "public int onStartCommand(Intent intent, int flags, int startId)",
                "{String action = intent == null ? null : intent.getAction();"
                + "if (ACTION_STOP.equals(action)) {OpenStart.markStopped();stopDrive();}"
                + "else if (ACTION_CHIME.equals(action)) {if (controller != null) {prefs.setChimeOn(ChimeToggle.next(prefs.chimeOn()));} else {stopSelf();}}"
                + "else if (ACTION_EXIT.equals(action)) {AppExit.all(this);stopSelf();}"
                + "else if (controller == null) {if (android.provider.Settings.canDrawOverlays(this)) {beginDrive();} else {stopSelf();}}"
                + "return START_NOT_STICKY;}");
        pins.times("DriveService", "beginDrive();", 1);
    }

    static void exitShared() throws Exception {
        pins.same("AppExit", "static void all(Context c)",
                "{OpenStart.markExited();if (DriveService.running()) {c.stopService(new Intent(c, DriveService.class));}"
                + "c.stopService(new Intent().setClassName(c, \"com.zkerhub.link.readings.BackgroundWatch\"));"
                + "ChargeService.stop((ContextWrapper) c);ScreenCheck.get(c).off();QuickSession.shared().setHidden(false);QuickSession.shared().endSnooze();"
                + "OpenStart.clearStopped();"
                + "for (ActivityManager.AppTask t : ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getAppTasks()) {t.finishAndRemoveTask();}}");
        pins.same("SpeedLimitActivity", "private void exit()", "{AppExit.all(this);finish();}");
        // Two callers, no copy: the steps appear once in all app source
        pins.timesAll("AppExit.all(", 2);
        // merge rc-0111: the hub strip reads the same service by name (SettingsPages.WATCH_SERVICE), so the literal is in AppExit and there
        pins.timesAll("\"com.zkerhub.link.readings.BackgroundWatch\"", 2);
        pins.timesAll("QuickSession.shared().endSnooze()", 1);
        pins.timesAll("getAppTasks()", 1);
        pins.times("DriveService", "ACTION_EXIT.equals(action)", 1);
    }

    static void chimeFollows() throws Exception {
        // The notification and the rail flip the same key the same way
        pins.timesAll("prefs.setChimeOn(ChimeToggle.next(prefs.chimeOn()))", 2);
        // The stored change goes through the S64 listener to onSettingsChanged, which makes the notification again
        String body = pins.body("DriveService", "private void onSettingsChanged()", 1);
        check(body.contains("refreshNotification();"), "onSettingsChanged does not refresh the notification: " + body);
        pins.same("DriveService", "private void refreshNotification()",
                "{if (prefs.chimeOn() == notifChime) {return;}"
                + "getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, buildNotification());}");
        pins.same("DriveService", "private Notification buildNotification()",
                "{notifChime = prefs.chimeOn();"
                + "PendingIntent stop = action(0, ACTION_STOP);PendingIntent chimeAction = action(1, ACTION_CHIME);PendingIntent exit = action(2, ACTION_EXIT);"
                + "PendingIntent[] intents = {stop, chimeAction, exit};String[] titles = actionTitles(notifChime);"
                + "Notification.Builder b = new Notification.Builder(this, notifChannel).setSmallIcon(getApplicationInfo().icon)"
                + ".setContentTitle(\"Speed Limit: showing on the screen\").setContentText(\"Use Stop or Exit here, or Exit in the app\")"
                + ".setOngoing(true).setOnlyAlertOnce(true);"
                + "for (int i = 0; i < titles.length; i++) {b.addAction(new Notification.Action.Builder(0, titles[i], intents[i]).build());}"
                + "return b.build();}");
        // One id for the first show and every rebuild: the same slot updates in place
        pins.times("DriveService", "notify(NOTIFICATION_ID,", 1);
        pins.times("DriveService", "startForeground(NOTIFICATION_ID, buildNotification()", 0);
        pins.times("DriveService", "Notification n = buildNotification();", 1);
        pins.times("DriveService", "private static final int NOTIFICATION_ID = 2;", 1);
        // Cancelling a playing chime is the engine's reaction to the stored switch, as from the rail: the same key path
        pins.same("DriveService", "public void settings()", 2, "{onSettingsChanged();}");
    }

    static void prefsFirst() throws Exception {
        String begin = pins.body("DriveService", "private void beginDrive()", 1);
        int made = begin.indexOf("prefs=newAppPrefs(this);");
        int entered = begin.indexOf("enterForeground(");
        check(made >= 0 && entered >= 0, "beginDrive lost the prefs assignment or enterForeground");
        check(made < entered, "prefs is assigned after enterForeground");
    }

    static void safety() throws Exception {
        // Every PendingIntent of the service is immutable, and the one maker is the only call
        pins.same("DriveService", "private PendingIntent action(int code, String action)",
                "{return PendingIntent.getService(this, code, new Intent(this, DriveService.class).setAction(action), Theme.PENDING_IMMUTABLE);}");
        pins.times("DriveService", "PendingIntent.getService(", 1);
        // The flag is android's FLAG_IMMUTABLE, not the mutable 0x02000000, and no creation in the package skips it
        java.lang.reflect.Field flag = Class.forName("com.zkerhub.link.app.Theme").getDeclaredField("PENDING_IMMUTABLE");
        flag.setAccessible(true);
        check(flag.getInt(null) == 0x04000000, "PENDING_IMMUTABLE is not FLAG_IMMUTABLE");
        try (java.util.stream.Stream<Path> files = Files.list(probeDir.resolve("src/com/zkerhub/link/app"))) {
            for (Path p : (Iterable<Path>) files::iterator) {
                String name = p.getFileName().toString();
                if (!name.endsWith(".java")) {
                    continue;
                }
                String flat = pins.flat(name.substring(0, name.length() - 5));
                int from = 0;
                while ((from = flat.indexOf("PendingIntent.get", from)) >= 0) {
                    int end = flat.indexOf(");", from);
                    check(flat.substring(from, end).endsWith(",Theme.PENDING_IMMUTABLE"), name + ": a PendingIntent without Theme.PENDING_IMMUTABLE");
                    from = end;
                }
            }
        }
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        check(!manifest.contains("<receiver"), "a receiver");
        check(manifest.split("<uses-permission", -1).length - 1 == 9, "not 9 permissions");
        check(manifest.contains("<service android:name=\"com.zkerhub.link.app.DriveService\" android:exported=\"false\""), "DriveService exported");
        check(!manifest.contains("AppExit"), "AppExit in the manifest");
    }

    private static NotifyInfo.Active active(int id, String pkg, String channel) {
        return new NotifyInfo.Active(id, pkg, channel);
    }

    private static void same(String expected, String actual) {
        check(expected.equals(actual), "expected <" + expected + "> but was <" + actual + ">");
    }

    static void probeLine() {
        java.util.List<NotifyInfo.Active> none = new ArrayList<>();
        java.util.List<NotifyInfo.Active> ours = new ArrayList<>();
        ours.add(active(2, "com.zkerhub.link.app", "speed_limit_drive"));
        same("Notifications: enabled · channel speed_limit_drive: importance LOW · active: id 2 (com.zkerhub.link.app, speed_limit_drive)",
                NotifyInfo.line(true, "speed_limit_drive", 2, ours));
        same("Notifications: disabled · channel speed_limit_drive: importance LOW · active: none", NotifyInfo.line(false, "speed_limit_drive", 2, none));
        int[] values = {0, 1, 2, 3, 4, 5};
        String[] names = {"NONE", "MIN", "LOW", "DEFAULT", "HIGH", "5"};
        for (int i = 0; i < values.length; i++) {
            same("Notifications: enabled · channel c: importance " + names[i] + " · active: none", NotifyInfo.line(true, "c", values[i], none));
        }
        same("Notifications: enabled · channel c: not found · active: none", NotifyInfo.line(true, "c", null, none));
        java.util.List<NotifyInfo.Active> foreign = new ArrayList<>();
        foreign.add(active(7, "com.other.app", "chat"));
        foreign.add(active(2, "com.zkerhub.link.app", "speed_limit_drive"));
        same("Notifications: enabled · channel c: importance DEFAULT · active: id 7 (com.other.app, chat), id 2 (com.zkerhub.link.app, speed_limit_drive)",
                NotifyInfo.line(true, "c", 3, foreign));
    }

    static void probeReadOnly() throws Exception {
        for (String cls : new String[] {"NotifyReader", "NotifyInfo"}) {
            String flat = pins.flat(cls);
            for (String banned : new String[] {".notify(", "cancel", "createNotificationChannel", "deleteNotificationChannel", "setImportance",
                    "Notification.Builder", "startForeground", "stopForeground", "startService", "Handler", "postDelayed"}) {
                check(!flat.contains(banned), cls + " has " + banned);
            }
        }
        String reader = pins.flat("NotifyReader");
        for (String read : new String[] {".getNotificationChannel(", ".areNotificationsEnabled()", ".getActiveNotifications()", ".getImportance()",
                ".getChannelId()", ".getPackageName()"}) {
            check(reader.contains(read), "NotifyReader no longer reads " + read);
        }
        java.util.List<String> allow = Files.readAllLines(probeDir.resolve("test/app-allowlist.txt"), StandardCharsets.UTF_8);
        for (String member : new String[] {"android/app/NotificationManager#getNotificationChannel", "android/app/NotificationManager#areNotificationsEnabled",
                "android/app/NotificationManager#getActiveNotifications", "android/app/NotificationChannel#getImportance"}) {
            check(allow.contains(member), "allowlist lacks " + member);
        }
        for (String line : allow) {
            if (line.startsWith("android/app/NotificationManager#") || line.startsWith("android/app/NotificationChannel#")) {
                String member = line.substring(line.indexOf('#') + 1);
                // N2: the one delete the app may make is its own old channel
                check((!member.startsWith("delete") || member.equals("deleteNotificationChannel")) && !member.startsWith("cancel") && !member.startsWith("setImportance"), "allowlist lets the app " + line);
            }
        }
    }

    /** pins.flat has no white space at all, so a pattern is squashed the same way. */
    private static boolean has(String flat, String pattern) {
        return flat.contains(SourcePins.squash(pattern));
    }

    private static int at(String flat, String pattern) {
        return flat.indexOf(SourcePins.squash(pattern));
    }

    private static int lastAt(String flat, String pattern) {
        return flat.lastIndexOf(SourcePins.squash(pattern));
    }

    static void driveChannel() throws Exception {
        String src = pins.flat("DriveService");
        check(has(src, "CHANNEL = \"speed_limit_drive_v2\""), "the With sound channel id is not the v2 one");
        check(has(src, "QUIET_CHANNEL = \"speed_limit_drive\""), "the Silent channel is not the original LOW one");
        check(has(src, "new NotificationChannel(CHANNEL, \"Speed limit display\", NotificationManager.IMPORTANCE_DEFAULT)"), "the With sound channel is not IMPORTANCE_DEFAULT");
        check(has(src, "new NotificationChannel(QUIET_CHANNEL, \"Speed limit display (silent)\", NotificationManager.IMPORTANCE_LOW)"), "the Silent channel is not IMPORTANCE_LOW");
        check(src.split("createNotificationChannel", -1).length == 3, "DriveService does not create exactly the two channels");
        check(!has(src, "deleteNotificationChannel"), "DriveService deletes a channel (N2d keeps both)");
        check(!has(src, "setSound"), "a channel requests a sound (the Uri type would breach the class gate)");
        check(!has(src, "setSilent"), "the notification asks for setSilent (not in the SDK's Notification.Builder)");
        check(has(src, ".setOnlyAlertOnce(true)"), "the notification is not alert-once");
        int vib = at(src, "channel.enableVibration(false);");
        check(vib >= 0 && vib < at(src, "nm.createNotificationChannel(channel);"), "the With sound channel may vibrate");
        check(has(src, "new Notification.Builder(this, notifChannel)"), "the notification is not on the channel chosen at drive start");
        int pick = at(src, "notifChannel = channelFor(prefs.driveNotifQuiet());");
        int enter = at(src, "Notification n = buildNotification();");
        check(pick >= 0 && enter > pick, "the channel is not chosen before the notification is built at drive start");
        check(src.split("channelFor[(]prefs", -1).length == 2, "the channel is chosen somewhere besides drive start");
        java.util.List<String> allow = Files.readAllLines(probeDir.resolve("test/app-allowlist.txt"), StandardCharsets.UTF_8);
        check(allow.contains("android/app/NotificationChannel#enableVibration"), "allowlist lacks enableVibration");
        check(!allow.contains("android/app/NotificationManager#deleteNotificationChannel"), "allowlist still lets the app delete a channel");
    }

    static void driveNotifChoice() throws Exception {
        // the pure choice
        Object loud = call("DriveService", "channelFor", boolean.class, false);
        Object quiet = call("DriveService", "channelFor", boolean.class, true);
        check("speed_limit_drive_v2".equals(loud), "With sound posts on " + loud);
        check("speed_limit_drive".equals(quiet), "Silent posts on " + quiet);
        // the key: default With sound, in Reset all, in no section and no setup
        WizardTests.Store store = new WizardTests.Store();
        AppPrefs prefs = new AppPrefs(store);
        check("drive_notif_quiet".equals(SettingsCodec.DRIVE_NOTIF_QUIET), "the key name");
        check(!prefs.driveNotifQuiet(), "default is With sound");
        prefs.putBool(SettingsCodec.DRIVE_NOTIF_QUIET, true);
        check(prefs.driveNotifQuiet(), "Silent is stored");
        check(java.util.Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.DRIVE_NOTIF_QUIET), "Reset all lacks the key");
        prefs.resetSettings();
        check(!prefs.driveNotifQuiet(), "Reset all puts With sound back");
        check(!java.util.Arrays.asList(WizardModel.KEYS).contains(SettingsCodec.DRIVE_NOTIF_QUIET), "the guided setup stores it");
        check(!WizardModel.hasSettings(java.util.Arrays.asList(SettingsCodec.DRIVE_NOTIF_QUIET)), "the key alone counts as a setting for the setup");
        String p = pins.flat("AppPrefs");
        check(has(p, "prefs.getBoolean(SettingsCodec.DRIVE_NOTIF_QUIET, false)") && !has(p, "getBoolean(SettingsCodec.DRIVE_NOTIF_QUIET, true)"), "default is not false");
        // the row: on About, outside the developer block, after the Settings reset card
        String about = pins.flat("SettingsActivity");
        int devStart = lastAt(about, "if(prefs.devMode()){");
        int row = at(about, "widgets.choice(\"Drive notification\", \"Silent may not show in the car's notification list\", SettingsCodec.DRIVE_NOTIF_QUIET,");
        int card = at(about, "widgets.action(\"Settings\"");
        int screens = at(about, "add(screenLines());");
        check(devStart >= 0 && row < devStart, "the Drive notification row is inside the developer-only block");
        check(row > card && row < screens, "the Drive notification row is not after the Settings reset card (N2f)");
        String reader = pins.flat("NotifyReader");
        check(has(reader, "DriveService.channelFor(new AppPrefs(context).driveNotifQuiet())") && !has(reader, "DriveService.CHANNEL"),
                "the readout names the DEFAULT channel while Silent is chosen");
        check(at(about, "\"Drive notification\"") == lastAt(about, "\"Drive notification\""), "the row is built twice");
        check(has(about, "new String[] {\"With sound\", \"Silent\"}"), "the chips are not With sound / Silent");
    }

    static void noNetworkOutsideTomTom() throws Exception {
        // the app package only: the probe package's own NavSettings names android.net.Uri (builder 09: the walk over all of src could never pass)
        try (java.util.stream.Stream<java.nio.file.Path> files = Files.walk(probeDir.resolve("src/com/zkerhub/link/app"))) {
            for (java.nio.file.Path f : (Iterable<java.nio.file.Path>) files.filter(x -> x.toString().endsWith(".java"))::iterator) {
                String fn = f.getFileName().toString();
                if (fn.equals("TomTomClient.java") || fn.equals("GitHubClient.java") || fn.equals("ApkFileProvider.java")) {
                    continue;
                }
                String text = new String(Files.readAllBytes(f), StandardCharsets.UTF_8);
                check(!text.contains("android.net."), f.getFileName() + " references an android.net class");
            }
        }
    }

    static void readoutRule() throws Exception {
        java.lang.reflect.Method m = Class.forName("com.zkerhub.link.app.SettingsPages").getDeclaredMethod("readoutWanted", int.class, boolean.class, boolean.class, boolean.class, boolean.class);
        m.setAccessible(true);
        int about = Theme.PAGE_ABOUT;
        int[] pages = {about, Theme.PAGE_DISPLAY_HUD};
        int trues = 0;
        for (int mask = 0; mask < 32; mask++) {
            int page = (mask & 1) == 0 ? about : pages[1];
            boolean dev = (mask & 2) != 0;
            boolean setup = (mask & 4) != 0;
            boolean whats = (mask & 8) != 0;
            boolean focus = (mask & 16) != 0;
            boolean want = page == about && dev && !setup && !whats && focus;
            Object got = m.invoke(null, page, dev, setup, whats, focus);
            check(got.equals(want), "readoutWanted(" + page + "," + dev + "," + setup + "," + whats + "," + focus + ") = " + got);
            trues += want ? 1 : 0;
        }
        check(trues == 1, "exactly one of 32 combinations wants the readout, got " + trues);
    }

    static void probeWiring() throws Exception {
        String about = pins.body("SettingsActivity", "private void about()", 1);
        int dev = about.indexOf("if(prefs.devMode()){");
        int line = about.indexOf("join(notifLine());");
        check(dev >= 0 && line > dev, "the readout is not inside the developer-mode block");
        // Brace-matched (N1a): the readout line sits before the block's closing brace, not just after its opening
        int depth = 1;
        int close = -1;
        for (int i = dev + "if(prefs.devMode()){".length(); i < about.length() && close < 0; i++) {
            depth += about.charAt(i) == '{' ? 1 : about.charAt(i) == '}' ? -1 : 0;
            if (depth == 0) {
                close = i;
            }
        }
        check(close > line, "the readout line is after the developer-mode block closes");
        check(about.startsWith("{stopNotifLine();"), "About does not stop the old readout first: " + about.substring(0, 40));
        pins.times("SettingsActivity", "join(notifLine());", 1);
        pins.times("SettingsActivity", "newAnim.Every(Theme.Timing.NOTIF_PROBE,", 1);
        check(Theme.NOTIF_PROBE_MS == 2000, "the refresh is not 2 s");
        // Leaving About (another page, the setup) ends the timer at its next tick, the window losing focus stops it at once; the focus returning starts it where the line is still shown
        // open and startWizard are whole-body pinned elsewhere, so the timer ends itself at its next tick once About is not the page or the setup is on
        // Pause and destroy are whole-body pinned elsewhere, so the stop rides on the window focus, which goes before either
        String focus = pins.body("SettingsActivity", "public void onWindowFocusChanged(boolean focus)", 1);
        check(focus.contains("windowFocused=focus;if(focus){startNotifTick();}else{stopNotifTick();}") && !focus.contains("notifWatch"),
                "the window focus does not go through the one rule: " + focus);
        // N1a: the tick is stopped first thing in onPause (a recreate for day/night runs it) and onDestroy; stopNotifLine() stops the Every and drops it. The JVM has no Looper to run the
        // old tick, so this is a source pin: after either, the tick is removed from the shared Handler and nothing starts it (only the focus returning, and notifLine is null by then)
        check(pins.body("SettingsActivity", "protected void onPause()", 1).startsWith("{stopNotifTick();"), "onPause does not stop the readout tick first");
        check(pins.body("SettingsActivity", "protected void onDestroy()", 1).startsWith("{stopNotifLine();"), "onDestroy does not stop the readout tick first");
        pins.times("SettingsActivity", "stopNotifLine();", 3); // about(), notifLine(), onDestroy (the tick stops through stopNotifTick, N1d)
        pins.same("SettingsActivity", "private void stopNotifLine()", "{if(chargeAbout!=null){chargeAbout.stop();}if(updateCard!=null){updateCard.stop();}if(notifWatch!=null){notifWatch.stop();notifWatch=null;}notifLine=null;}");
        // N1c, N1d: every start and stop of the tick goes through readoutWanted(); resume, focus gain and the closing of the setup or What's new start it only when true
        pins.same("SettingsActivity", "private void stopNotifTick()", "{if(chargeAbout!=null){chargeAbout.stop();}if(updateCard!=null){updateCard.stop();}if(notifWatch!=null){notifWatch.stop();}}");
        pins.same("SettingsActivity", "private boolean readoutWanted()", "{returnSettingsPages.readoutWanted(page,prefs.devMode(),wizardOn,whatsNewShown,windowFocused);}");
        pins.same("SettingsActivity", "private void startNotifTick()", "{if(chargeAbout!=null){chargeAbout.start();}if(readoutWanted()&&notifLine!=null&&notifWatch!=null){notifLine.setText(NotifyReader.read(this));notifWatch.start();}}");
        String resume = pins.body("SettingsActivity", "protected void onResume()", 1);
        check(resume.contains("onStoredChange();DriveService.watchFloat(newRunnable(){@Overridepublicvoidrun(){widgets.refreshAll();}});startNotifTick();"), "onResume does not start the tick through startNotifTick: " + resume);
        check(!resume.contains("refreshAbout(") && !resume.contains("about(") && !resume.contains("open(") && !resume.contains("removeAllViews") && !resume.contains("notifLine()"),
                "onResume rebuilds the page (a second set of rows)");
        pins.times("SettingsActivity", "startNotifTick();", 2); // onResume, the focus gain
        pins.times("SettingsActivity", "notifWatch.start();", 2); // notifLine() (guarded by readoutWanted), startNotifTick(); Every.start ignores a second start (pinned below)
        check(pins.flat("SettingsActivity").contains("if(readoutWanted()){notifWatch.start();}returnnotifLine;"), "notifLine() starts the tick without readoutWanted");
        // The tick checks the rule on every run and stops itself when false
        check(pins.flat("SettingsActivity").contains("if(!readoutWanted()){stopNotifTick();}elseif(notifLine!=null){notifLine.setText(NotifyReader.read(SettingsActivity.this));}"),
                "the tick does not re-check readoutWanted on every run");
        // The setup and What's new taking over stop it
        check(pins.body("SettingsActivity", "private void showWhatsNew()", 1).startsWith("{leaveDriverTest();whatsNewShown=true;stopNotifTick();"), "showWhatsNew leaves the tick running");
        check(pins.body("SettingsActivity", "private void startWizard()", 1).contains("wizardKept=null;stopNotifTick();buildWizard();"), "starting the setup leaves the tick running");
        check(pins.body("SettingsActivity", "private void onStoredChange()", 1).contains("whatsNewShown=false;stopNotifTick();buildWizard();"), "the setup opened by request leaves the tick running");
        pins.times("SettingsActivity", "stopNotifTick();", 7); // onPause, the tick, focus loss, showWhatsNew, startWizard, the setup request, the Sprint notice (SP48)
        // One rebuild path: every About rebuild is open(), which clears content, the second column and the joins, then settles (N1c); refreshAbout holds no partial rebuild
        pins.same("SettingsActivity", "private void refreshAbout()", "{refreshing=true;open(SettingsPages.ABOUT);refreshing=false;}");
        pins.times("SettingsActivity", "about();", 1); // only open() builds About
        pins.times("SettingsActivity", "refreshAbout();", 2); // the tap seven times and the Off button, nothing else (not resume)
        check(pins.body("SettingsActivity", "private void open(int index)", 1).contains("content.removeAllViews();second.removeAllViews();lead.removeAllViews();joins.clear();")
                && pins.body("SettingsActivity", "private void open(int index)", 1).contains("about();}visual.showTiles();if(PageFrame.fixedSides(page)){split();}else{settle();}}"), "open no longer clears both columns, the joins, and settles");
        // A second start while one runs posts nothing (at most one tick)
        check(pins.flat("Anim").contains("voidstart(){if(!running){running=true;handler().postDelayed(this,period.ms);}}"), "Anim.Every.start can post a second tick");
        // The reader is called nowhere else (a second caller would read outside developer mode)
        pins.timesAll("NotifyReader.read(", 3); // notifLine(), the tick, startNotifTick()
    }
}
