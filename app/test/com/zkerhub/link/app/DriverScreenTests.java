package com.zkerhub.link.app;

import java.util.ArrayList;
import java.util.List;

/**
 * DD2, DD3 rows DT1 to DT17: the driver screen test. The gate, the display pick, the box and the text fit, the fresh car reads and the
 * lines run as plain code; the window, the timer and the removal paths cannot run on a JVM, so each is a whole-text source pin that
 * fails on a plant. Only a car check covers: a window on the real driver screen, what it covers, the cluster after, and a real sleep.
 */
public final class DriverScreenTests {
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    private static final String READS = "DriverScreen.allowed(CarFeed.readGear(source),CarFeed.readKmh(source))";

    public static void runAll(java.nio.file.Path probe) {
        passed = 0;
        failures.clear();
        final SourcePins p = new SourcePins(probe);
        run("DT1: the rows are built only inside the developer block, below the divider, once", () -> {
            String about = p.body("SettingsActivity", "private void about()", 1);
            int dev = about.indexOf("if(prefs.devMode()){");
            int div = about.indexOf("content.addView(Ui.divider(this),Ui.dividerAt(this));joins.add(true);");
            int row = about.indexOf("join(driverTest().row());");
            check(dev >= 0 && div > dev && row > div && row == about.lastIndexOf("join(driverTest().row());"), "row() outside the developer block");
        });
        run("DT2, DT10: only P and stopped; D, N, R, unknown gear, a moving car, a failed speed all refuse", () -> {
            check(DriverScreen.allowed(Event.Gear.P, 0), "P at 0");
            check(DriverScreen.allowed(Event.Gear.P, 0.4), "P at 0.4 km/h rounds to 0");
            check(!DriverScreen.allowed(Event.Gear.P, 0.5), "0.5 rounds to 1");
            check(!DriverScreen.allowed(Event.Gear.P, 12), "speed is not ignored");
            check(!DriverScreen.allowed(Event.Gear.P, -12), "reverse speed is not ignored");
            check(!DriverScreen.allowed(Event.Gear.P, Double.NaN), "a failed speed read (NaN rounds to 0) is not allowed");
            check(!DriverScreen.allowed(Event.Gear.UNKNOWN, 0), "a failed gear read is not allowed");
            for (Event.Gear g : new Event.Gear[] {Event.Gear.D, Event.Gear.N, Event.Gear.R}) {
                check(!DriverScreen.allowed(g, 0), g + " at 0");
            }
        });
        run("DT10: the car reads are fresh each call and a failed read is UNKNOWN or NaN, never the last good value", () -> {
            final String[] gear = {"0x00200230"};
            final String[] speed = {"0"};
            CarFeed.Source s = id -> id == 0x200200 ? gear[0] : speed[0];
            check(CarFeed.readGear(s) == Event.Gear.P, "P");
            gear[0] = "0x00200220";
            check(CarFeed.readGear(s) == Event.Gear.D, "the next read sees D, no cache");
            gear[0] = "!error";
            check(CarFeed.readGear(s) == Event.Gear.UNKNOWN, "failed gear read");
            gear[0] = null;
            check(CarFeed.readGear(s) == Event.Gear.UNKNOWN, "null gear read");
            speed[0] = "2.5";
            check(Math.abs(CarFeed.readKmh(s) - 9.0) < 1e-9, "m/s to km/h");
            speed[0] = "!gate";
            check(Double.isNaN(CarFeed.readKmh(s)), "failed speed read");
            speed[0] = "abc";
            check(Double.isNaN(CarFeed.readKmh(s)), "unreadable speed");
            speed[0] = "Infinity";
            check(Double.isNaN(CarFeed.readKmh(s)), "infinite speed");
        });
        run("DT10: the press reads gear and speed fresh through CarFeed, and refuses before any display or window work", () -> {
            String press = p.body("DriverScreenTest", "private void press()", 1);
            check(press.startsWith("{if(window!=null){return;}if(!" + READS + "){finish(DriverScreen.ONLY_IN_P,-1);return;}Display[]all="), press);
            check(!p.flat("DriverScreenTest").contains("feed.") && !p.flat("DriverScreenTest").contains("lastGear"), "no cached feed");
        });
        run("DT11: the poll removes at once on not P, speed above 0 or a failed read; it runs every DRIVER_TEST_POLL", () -> {
            String s = p.flat("DriverScreenTest");
            check(s.contains("newAnim.Every(Theme.Timing.DRIVER_TEST_POLL,newRunnable(){@Overridepublicvoidrun(){if(!" + READS + "){stop();}}});"),
                    "the poll is not the pinned reads and stop");
            check(s.contains("poll.start();"), "the poll starts with the window");
            check(Theme.DRIVER_TEST_POLL_MS == 250 && Theme.Timing.DRIVER_TEST_POLL.ms == 250, "250 ms");
        });
        run("DT3: the timer is one Anim.after on DRIVER_TEST kept in a field and cancelled in stop; no postDelayed or Handler", () -> {
            String s = p.flat("DriverScreenTest");
            check(!s.contains("postDelayed") && !s.contains("Handler"), "a raw timer");
            check(SourcePins.count(s, "Anim.after(Theme.Timing.DRIVER_TEST,timeout);") == 1, "one timer start");
            check(s.contains("privatefinalRunnabletimeout=newRunnable(){@Overridepublicvoidrun(){stop();}};"), "the timeout is a field that stops");
            check(Theme.DRIVER_TEST_MS == 5000 && Theme.Timing.DRIVER_TEST.ms == 5000, "5000 ms");
        });
        run("DT4, DT15, DT16: stop() cancels the timer and the poll, hides the window, drops the listeners; one body for every path", () ->
                p.same("DriverScreenTest", "void stop()", """
                        {
                            Anim.cancel(timeout);
                            poll.stop();
                            if (window != null) {
                                window.hide();
                                window = null;
                                shownId = -1;
                                displays.unregisterDisplayListener(this);
                                context.unregisterReceiver(screenOff);
                            }
                            refresh();
                        }"""));
        run("DT4: the Stop button, the sleep broadcast, the leave path and the display listener all end in stop()", () -> {
            String s = p.flat("DriverScreenTest");
            check(s.contains("stopButton=Ui.button(context,\"Stop\",false,newRunnable(){@Overridepublicvoidrun(){stop();}});"), "Stop button");
            check(s.contains("onReceive(android.content.Contextc,Intenti){stop();}"), "sleep receiver");
            check(s.contains("registerReceiver(screenOff,newIntentFilter(Intent.ACTION_SCREEN_OFF));"), "registered for screen off");
            p.same("DriverScreenTest", "void leave()", "{watch.stop();stop();}");
        });
        run("DT16: a display removed removes the window only when it is the shown one", () ->
                p.same("DriverScreenTest", "public void onDisplayRemoved(int displayId)", "{if (displayId == shownId) { stop(); }}"));
        run("DT5: a second press while a window is up does nothing; the window is only added when none is", () -> {
            String s = p.flat("DriverScreenTest");
            check(SourcePins.count(s, "RailWindow.driverTest(") == 1, "one add site");
            check(SourcePins.count(s, "window=made.window;") == 1, "one assignment");
            p.timesAll("RailWindow.driverTest(", 1);
        });
        run("DT6: no 2560x536 display says so and draws nothing", () -> {
            String press = p.body("DriverScreenTest", "private void press()", 1);
            check(press.contains("intat=DriverScreen.pick(ids,widths,heights);if(at<0){finish(DriverScreen.NONE,-1);return;}"), "none found");
            check(DriverScreen.NONE.equals("No driver screen found"), "text");
            check(DriverScreen.pick(new int[] {0, 1}, new int[] {3200, 1440}, new int[] {2000, 480}) == -1, "no match");
        });
        run("DT17, S53 H1: by exact real pixels, never id 0, the lowest id when two match, not the HUD's 1440x480", () -> {
            int[] w = {2560, 2560, 2560, 1440};
            int[] h = {536, 536, 536, 480};
            check(DriverScreen.pick(new int[] {0, 5, 3, 2}, w, h) == 2, "id 0 skipped, lowest of 5 and 3");
            check(DriverScreen.pick(new int[] {7, 3, 5, 2}, w, h) == 1, "order in the list does not matter");
            check(DriverScreen.pick(new int[] {0, 2}, new int[] {2560, 1440}, new int[] {536, 480}) == -1, "id 0 alone, HUD size");
            check(DriverScreen.pick(new int[] {2}, new int[] {2560}, new int[] {535}) == -1, "one pixel off");
            check(DriverScreen.pick(new int[] {2}, new int[] {2561}, new int[] {536}) == -1, "one pixel wide");
        });
        run("DT7, DT12: the factory returns the exception's class and message, builds its context inside the try, adds before it keeps the view", () -> {
            p.same("RailWindow", "static Made driverTest(", """
                    {
                        try {
                            RailWindow w = new RailWindow(context.createDisplayContext(display), true, false, false);
                            w.box[0] = x;
                            w.box[1] = y;
                            w.box[2] = width;
                            w.box[3] = height;
                            View v = maker.make(w.context());
                            w.windows.addView(v, w.params());
                            w.view = v;
                            return new Made(w, null);
                        } catch (RuntimeException e) {
                            return new Made(null, e.getClass().getName() + ": " + e.getMessage());
                        }
                    }""");
            check(p.flat("DriverScreenTest").contains("if(made.window==null){finish(made.error,ids[at]);return;}"), "the error is shown, no window kept");
            check(DriverScreen.result("java.lang.SecurityException: no", 2, 0).equals("Last test: java.lang.SecurityException: no · display 2 · 00:00:00 UTC"),
                    "the line shows class, message, display and time");
        });
        run("DT3, DT9: the HUD's own flags, type and gravity: the box is placed by hudSpec, not touchable, not focusable", () -> {
            int[] s = RailWindow.hudSpec(2048, 0, 512, 160);
            check(s[3] == Theme.HUD_WINDOW_FLAGS && (s[3] & 8) != 0 && (s[3] & 16) != 0, "not focusable, not touchable");
            check(s[2] == Theme.WINDOW_TYPE && s[6] == 2048 && s[7] == 0 && s[0] == 512 && s[1] == 160, "type, place, size");
        });
        run("DT8: the box sits inside the right 20 % and top 30 % of the display, for the car's size and others", () -> {
            int[][] sizes = {{2560, 536}, {1440, 480}, {2561, 537}, {1, 1}, {99, 7}, {3200, 2000}};
            for (int[] d : sizes) {
                int[] b = DriverScreen.box(d[0], d[1]);
                check(b[0] >= d[0] * 80 / 100 && b[0] >= 0 && b[1] == 0, d[0] + "x" + d[1] + " starts in the right fifth at the top");
                check(b[0] + b[2] == d[0], d[0] + "x" + d[1] + " ends at the right edge");
                check(b[2] <= d[0] * 20 / 100 && b[3] <= d[1] * 30 / 100, d[0] + "x" + d[1] + " is no bigger than the area");
                check(b[1] + b[3] <= d[1] * 30 / 100, d[0] + "x" + d[1] + " stays in the top 30 %");
            }
            int[] car = DriverScreen.box(2560, 536);
            check(car[0] == 2048 && car[1] == 0 && car[2] == 512 && car[3] == 160, "2560x536 is 512x160 at 2048,0");
            check(p.flat("DriverScreenTest").contains("int[]box=DriverScreen.box(widths[at],heights[at]);"), "the box is made from the real pixels");
        });
        run("DT13: the text fits the box at font 1.3 (and shrinks, never grows, when it would not)", () -> {
            int[] car = DriverScreen.box(2560, 536);
            int pad = Theme.DRIVER_TEST_PAD_DP;
            float want = Theme.DRIVER_TEST_TEXT_DP * 1.3f;
            // A text 0.6 em per character, one line high, measured at the wanted size
            float wantW = Theme.DRIVER_TEST_TEXT.length() * 0.6f * want;
            float wantH = want * 1.2f;
            float size = DriverScreen.fit(want, wantW, wantH, car[2], car[3], pad);
            check(size == want, "this text fits at font 1.3 as it is: " + size);
            check(wantW + 2 * pad <= car[2] && wantH + 2 * pad <= car[3], "the sample really fits");
            // The same text four times as wide must be scaled down until it fits, in width and in height
            float big = DriverScreen.fit(want, wantW * 4, wantH, car[2], car[3], pad);
            check(big < want && wantW * 4 * big / want <= car[2] - 2 * pad + 0.001f, "too wide: " + big);
            float tall = DriverScreen.fit(want, wantW, wantH * 5, car[2], car[3], pad);
            check(tall < want && wantH * 5 * tall / want <= car[3] - 2 * pad + 0.001f, "too tall: " + tall);
            check(DriverScreen.fit(want, wantW, wantH, 10, 10, pad) == 0, "no room is no text");
        });
        run("DT13: the view measures its text, fits it with DriverScreen.fit, and draws no frame and no animation", () -> {
            String v = p.flat("DriverTestView");
            check(v.contains("DriverScreen.fit(wantPx,text.measureText(Theme.DRIVER_TEST_TEXT),text.descent()-text.ascent(),w,h,pad)"), "fit");
            check(SourcePins.count(v, "drawRect(") == 1 && !v.contains("STROKE") && !v.contains("invalidate") && !v.contains("Anim."), "one filled box, no frames");
            check(p.flat("DriverScreenTest").contains("newDriverTestView(displayContext,font)"), "the view takes the owner's font scale");
        });
        run("DT14: one owner for the visit: created once in SettingsActivity, never in about()", () -> {
            p.same("SettingsActivity", "private DriverScreenTest driverTest()", """
                    {
                        if (driver == null) {
                            driver = new DriverScreenTest(this, (DisplayManager) getSystemService(Context.DISPLAY_SERVICE));
                        }
                        return driver;
                    }""");
            p.timesAll("newDriverScreenTest(", 1);
        });
        run("DT15: developer mode off removes the window before the flag is cleared", () -> {
            String about = p.body("SettingsActivity", "private void about()", 1);
            check(about.contains("driverTest().leave();driverTest().detach();prefs.setDevMode(false);refreshAbout();"), "leave first");
        });
        run("DD4: What's new and the setup end the test window and detach at once, through one helper, as another page does", () -> {
            p.same("SettingsActivity", "private void leaveDriverTest()", "{if (driver != null) { driver.leave(); driver.detach(); }}");
            check(p.body("SettingsActivity", "private void showWhatsNew()", 1).startsWith("{leaveDriverTest();whatsNewShown=true;"), "What's new first leaves");
            check(p.body("SettingsActivity", "private void startWizard()", 1).startsWith("{settingsScroll=scroll.getScrollY();leaveDriverTest();"),
                    "the setup first leaves");
            check(SourcePins.count(p.flat("SettingsActivity"), "leaveDriverTest();") == 3, "exactly the three screens call it (What's new, the setup and the Sprint notice, SP48)");
        });
        run("DD4: developer mode Off leaves and detaches, so no later resume restarts the gear watch on hidden views", () -> {
            String about = p.body("SettingsActivity", "private void about()", 1);
            check(about.contains("driverTest().leave();driverTest().detach();prefs.setDevMode(false);refreshAbout();"), "leave, detach, then off");
            p.same("DriverScreenTest", "void detach()", "{testButton = null; stopButton = null; hintView = null; resultView = null;}");
            p.same("DriverScreenTest", "void resume()", "{if (testButton != null) { refresh(); watch.start(); }}");
        });
        run("DD4, P17, P18: the box text, modelled by glyph widths, fits inside the padding at the owner's font scale and density", () -> {
            int[] car = DriverScreen.box(2560, 536);
            for (float density : new float[] {1f, 1.5f, 2f, 3f}) {
                for (float font : new float[] {1.0f, 1.3f}) {
                    float want = DriverScreen.wantPx(Theme.DRIVER_TEST_TEXT_DP, density, font);
                    check(Math.abs(want - Theme.DRIVER_TEST_TEXT_DP * density * font) < 1e-3f, "the text size follows density and font scale");
                    int pad = DriverScreen.padPx(Theme.DRIVER_TEST_PAD_DP, density);
                    check(pad == Math.round(Theme.DRIVER_TEST_PAD_DP * density) && pad > 0, "the padding follows density");
                    float em = 0;
                    for (char c : Theme.DRIVER_TEST_TEXT.toCharArray()) {
                        em += glyphEm(c);
                    }
                    float size = DriverScreen.fit(want, em * want, want * 1.2f, car[2], car[3], pad);
                    float shownW = em * size;
                    float shownH = size * 1.2f;
                    check(shownW + 2 * pad <= car[2] + 0.01f && shownH + 2 * pad <= car[3] + 0.01f, "inside the padding at density " + density + " font " + font);
                    if (em * want + 2 * pad > car[2]) {
                        check(Math.abs(shownW + 2 * pad - car[2]) < 0.01f, "a text too wide is shrunk to exactly the padded width, not the bare box");
                    }
                }
            }
            check(DriverScreen.wantPx(24, 1, 1.3f) > DriverScreen.wantPx(24, 1, 1.0f), "font 1.3 is bigger than 1.0");
        });
        run("DD4, P17, P18: the view takes its size from the font scale and density and its padding from the density, and fits with that padding", () -> {
            String v = p.flat("DriverTestView");
            check(v.contains("wantPx=DriverScreen.wantPx(Theme.DRIVER_TEST_TEXT_DP,density,fontScale);"), "font scale and density");
            check(v.contains("pad=DriverScreen.padPx(Theme.DRIVER_TEST_PAD_DP,density);"), "padding from the density");
            check(v.contains("floatdensity=context.getResources().getDisplayMetrics().density;"), "the screen's density");
            check(v.contains("DriverScreen.fit(wantPx,text.measureText(Theme.DRIVER_TEST_TEXT),text.descent()-text.ascent(),w,h,pad)"), "fit gets the padding");
            check(v.contains("c.drawText(Theme.DRIVER_TEST_TEXT,pad,"), "drawn at the padding");
        });
        run("DT4: Settings paused, destroyed, another page opened: the window goes (pinned whole in HudTests)", () -> {
            String s = p.flat("SettingsActivity");
            check(SourcePins.count(s, "driver.leave();") == 4, "onPause, onDestroy, open, the shared helper");
        });
        run("DT2: the button is enabled from a fresh gear read and Stop only while the window is up", () ->
                p.same("DriverScreenTest", "private void refresh()", """
                        {
                            if (testButton == null) {
                                return;
                            }
                            boolean inP = CarFeed.readGear(source) == Event.Gear.P;
                            Ui.enable(testButton, inP);
                            Ui.enable(stopButton, window != null);
                            hintView.setText(inP ? "" : "Only in P");
                            resultView.setText(result);
                        }"""));
        run("DD2: the display line has id, name, size, density, flags as names and the state", () -> {
            eq("Display 2 (HDMI Screen) · 2560×536 px · 160 dpi · flags none · ON", DriverScreen.displayLine(2, "HDMI Screen", 2560, 536, 160, 0, 2));
            eq("Display 0 · 3200×2000 px · 320 dpi · flags SECURE PRESENTATION 0x40 · OFF", DriverScreen.displayLine(0, "", 3200, 2000, 320, 2 | 8 | 0x40, 1));
            eq("flags none", "flags " + DriverScreen.flagNames(0));
            eq("SUPPORTS_PROTECTED_BUFFERS ROUND", DriverScreen.flagNames(1 | 16));
            eq("9", DriverScreen.stateName(9));
            eq("DOZE", DriverScreen.stateName(3));
        });
        run("DD2: the result is kept with the outcome, the display and the UTC time; accepted and gate texts", () -> {
            eq("Last test: accepted · display 2 · 12:03:41 UTC", DriverScreen.result(DriverScreen.ACCEPTED, 2, (12 * 3600 + 3 * 60 + 41) * 1000L + 999));
            eq("Last test: Only in P, stopped · 00:00:00 UTC", DriverScreen.result(DriverScreen.ONLY_IN_P, -1, 24 * 3600 * 1000L));
            eq("Only in P, stopped", DriverScreen.ONLY_IN_P);
            String s = p.flat("DriverScreenTest");
            check(s.contains("finish(DriverScreen.ACCEPTED,shownId);") && s.contains("result=DriverScreen.result(outcome,displayId,System.currentTimeMillis());"), "kept in a field");
        });
        run("DT9: no new permission, no new window builder; the gate entry is Display#getFlags only", () -> {
            String list = new String(java.nio.file.Files.readAllBytes(probe.resolve("test/app-allowlist.txt")), java.nio.charset.StandardCharsets.UTF_8);
            check(list.contains("\nandroid/view/Display#getFlags\n"), "getFlags is listed");
            String entries = list.replaceAll("(?m)^#.*$", "");
            check(!entries.contains("Display#getMode") && !entries.contains("createVirtualDisplay") && !entries.contains("Presentation"), "nothing else of the display");
            String manifest = new String(java.nio.file.Files.readAllBytes(probe.resolve("AndroidManifest.xml")), java.nio.charset.StandardCharsets.UTF_8);
            check(SourcePins.count(manifest, "<uses-permission") == 9, "nine permissions");
        });
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " driver screen cases failed: " + failures);
        }
    }

    /** Em widths of the glyphs in a plain sans font (an estimate: the car's font is measured on the car). */
    private static float glyphEm(char c) {
        return Character.isUpperCase(c) ? 0.7f : c == ' ' ? 0.28f : 0.55f;
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   driver-screen " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL driver-screen " + name + ": " + t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void eq(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
