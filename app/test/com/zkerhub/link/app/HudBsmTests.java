package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Pure JVM tests for the HUD blind-spot monitoring orange edge alert (hud-bsm): raw decoding, steady vs blinking escalation,
 * hazard exclusion, calm pulse curve, fast blink cadence, custom pulse/blink timing, bar thickness, opacity, depth/bounds
 * geometry, feed lifecycle, settings & Reset, dedicated Blind spot Settings tab & Homepage card, and source wiring pins.
 */
public final class HudBsmTests {
    private HudBsmTests() {
    }

    public static void runAll(Path probeDir) throws Exception {
        rawLevelDecoding();
        steadyAndBlinkingEscalation();
        calmPulseAndFastBlinkAlpha();
        depthAndEdgeGeometry();
        stateTrackerNoStutter();
        feedLifecycleAndPoll();
        settingsDefaultsAndReset();
        settingsTabAndHomeCard();
        sourceWiring(probeDir);
    }

    private static void check(boolean ok, String msg) {
        if (!ok) {
            throw new AssertionError(msg);
        }
    }

    private static void eq(Object want, Object got) {
        if (want == null ? got != null : !want.equals(got)) {
            throw new AssertionError("expected <" + want + "> but was <" + got + ">");
        }
    }

    static void rawLevelDecoding() {
        eq(HudBsm.OFF, HudBsm.rawLevel(null));
        eq(HudBsm.OFF, HudBsm.rawLevel(""));
        eq(HudBsm.OFF, HudBsm.rawLevel("0"));
        eq(HudBsm.OFF, HudBsm.rawLevel("255"));
        eq(HudBsm.OFF, HudBsm.rawLevel("-1"));
        eq(HudBsm.OFF, HudBsm.rawLevel("!error"));
        eq(HudBsm.OFF, HudBsm.rawLevel("!absent"));
        eq(HudBsm.OFF, HudBsm.rawLevel("!gate"));
        eq(HudBsm.OFF, HudBsm.rawLevel("false"));
        eq(HudBsm.LIT, HudBsm.rawLevel("1"));
        eq(HudBsm.LIT, HudBsm.rawLevel("true"));
        eq(HudBsm.BLINK, HudBsm.rawLevel("2"));
        eq(HudBsm.BLINK, HudBsm.rawLevel("3"));
        eq(HudBsm.OFF, HudBsm.rawLevel("256"));
    }

    static void steadyAndBlinkingEscalation() {
        eq(HudBsm.LIT, HudBsm.state("1", "0", "0"));
        eq(HudBsm.BLINK, HudBsm.state("1", "1", "0"));
        eq(HudBsm.LIT, HudBsm.state("1", "0", "1"));
        eq(HudBsm.LIT, HudBsm.state("1", "1", "1"));
        eq(HudBsm.BLINK, HudBsm.state("2", "0", "0"));
        eq(HudBsm.BLINK, HudBsm.state("2", "1", "1"));
        eq(HudBsm.OFF, HudBsm.state("0", "1", "0"));
        eq(HudBsm.OFF, HudBsm.state("255", "1", "0"));
    }

    static void calmPulseAndFastBlinkAlpha() {
        eq(0f, HudBsm.alpha(HudBsm.OFF, 0, 100));
        // Calm pulse at 100 % strength: trough at t=0, peak at half period, back to trough at full period
        float a0 = HudBsm.alpha(HudBsm.LIT, 0, 100);
        float aHalf = HudBsm.alpha(HudBsm.LIT, Theme.BSM_PULSE_PERIOD_MS / 2, 100);
        float aQuarter = HudBsm.alpha(HudBsm.LIT, Theme.BSM_PULSE_PERIOD_MS / 4, 100);
        float aFull = HudBsm.alpha(HudBsm.LIT, Theme.BSM_PULSE_PERIOD_MS, 100);
        check(Math.abs(a0 - Theme.BSM_PULSE_MIN_ALPHA) < 0.001f, "pulse starts at min alpha");
        check(Math.abs(aHalf - Theme.BSM_PULSE_MAX_ALPHA) < 0.001f, "pulse peaks at half period");
        check(aQuarter > a0 && aQuarter < aHalf, "pulse is smooth at quarter period");
        check(Math.abs(aFull - a0) < 0.001f, "pulse repeats smoothly");
        // Custom pulse period (e.g. 1000 ms -> peak at 500 ms)
        float customPeak = HudBsm.glowAlpha(HudBsm.LIT, 500, 100, 100, 1000, 95);
        check(Math.abs(customPeak - Theme.BSM_PULSE_MAX_ALPHA) < 0.001f, "custom 1000 ms pulse peaks at 500 ms");
        // Fast blink: much faster than turn signals (half <= 120 ms), alternates between bright and dim
        check(Theme.BSM_BLINK_HALF_MS < Theme.HUD_SIGNAL_BLINK_HALF_MS / 2, "BSM blink is much faster than turn signals");
        float bOn = HudBsm.alpha(HudBsm.BLINK, 0, 100);
        float bOff = HudBsm.alpha(HudBsm.BLINK, Theme.BSM_BLINK_HALF_MS, 100);
        float bOn2 = HudBsm.alpha(HudBsm.BLINK, Theme.BSM_BLINK_HALF_MS * 2, 100);
        check(Math.abs(bOn - Theme.BSM_BLINK_ON_ALPHA) < 0.001f, "blink starts bright");
        check(Math.abs(bOff - Theme.BSM_BLINK_OFF_ALPHA) < 0.001f, "blink dips sharply at half period");
        check(Math.abs(bOn2 - Theme.BSM_BLINK_ON_ALPHA) < 0.001f, "blink returns bright at full period");
        // Custom blink timing (e.g. 200 ms half-step -> still bright at 150 ms, dim at 200 ms)
        float slowOn = HudBsm.barAlpha(HudBsm.BLINK, 150, 100, 1600, 200);
        float slowOff = HudBsm.barAlpha(HudBsm.BLINK, 200, 100, 1600, 200);
        check(Math.abs(slowOn - Theme.BSM_BLINK_ON_ALPHA) < 0.001f, "200 ms blink still bright at 150 ms");
        check(Math.abs(slowOff - Theme.BSM_BLINK_OFF_ALPHA) < 0.001f, "200 ms blink dips at 200 ms");
        // Opacity scales both glow and solid bar cleanly
        float halfGlowOp = HudBsm.glowAlpha(HudBsm.BLINK, 0, 100, 50, 1600, 95);
        float halfBarOp = HudBsm.barAlpha(HudBsm.BLINK, 0, 50, 1600, 95);
        check(Math.abs(halfGlowOp - 0.5f * bOn) < 0.001f, "50 % opacity halves glow alpha");
        check(Math.abs(halfBarOp - 0.5f * bOn) < 0.001f, "50 % opacity halves bar alpha");
        check(HudBsm.alpha(HudBsm.BLINK, 0, 50) < bOn, "50 % strength is dimmer than 100 %");
        check(HudBsm.frozenAlpha(HudBsm.BLINK, 85) > HudBsm.frozenAlpha(HudBsm.LIT, 85), "frozen blink brighter than frozen pulse");
        check(HudBsm.frozenBarAlpha(HudBsm.BLINK, 50) < HudBsm.frozenBarAlpha(HudBsm.BLINK, 100), "frozen bar scales with opacity");
    }

    static void depthAndEdgeGeometry() {
        int[] area = {100, 40, 1200, 400};
        eq(0, HudBsm.depthPx(HudBsm.OFF, 60, area[2]));
        int litD = HudBsm.depthPx(HudBsm.LIT, 60, area[2]);
        int blinkD = HudBsm.depthPx(HudBsm.BLINK, 60, area[2]);
        check(litD >= Theme.BSM_DEPTH_MIN_PX && litD <= Theme.BSM_DEPTH_MAX_PX, "LIT depth in range");
        check(blinkD > litD, "BLINK depth is wider than LIT depth");
        int[] left = HudBsm.edgeRect(area, HudBsm.LEFT, litD);
        eq(area[0], left[0]);
        eq(area[1], left[1]);
        eq(area[0] + litD, left[2]);
        eq(area[1] + area[3], left[3]);
        int[] right = HudBsm.edgeRect(area, HudBsm.RIGHT, litD);
        eq(area[0] + area[2] - litD, right[0]);
        eq(area[1], right[1]);
        eq(area[0] + area[2], right[2]);
        eq(area[1] + area[3], right[3]);
        // Edge length (50 % centred along the 400 px tall edge -> top 140, bottom 340)
        int[] halfY = HudBsm.verticalSpan(area, 50);
        eq(140, halfY[0]);
        eq(340, halfY[1]);
        int[] shortLeft = HudBsm.edgeRect(area, HudBsm.LEFT, litD, 50);
        eq(area[0], shortLeft[0]);
        eq(140, shortLeft[1]);
        eq(area[0] + litD, shortLeft[2]);
        eq(340, shortLeft[3]);
        // Style flags & custom bar thickness
        check(HudBsm.hasGlow(HudBsm.STYLE_BOTH) && HudBsm.hasBar(HudBsm.STYLE_BOTH), "both has glow and bar");
        check(HudBsm.hasGlow(HudBsm.STYLE_GLOW) && !HudBsm.hasBar(HudBsm.STYLE_GLOW), "glow only has glow, no bar");
        check(!HudBsm.hasGlow(HudBsm.STYLE_BAR) && HudBsm.hasBar(HudBsm.STYLE_BAR), "bar only has bar, no glow");
        eq(Theme.BSM_THICK_DEF, HudBsm.barPx(HudBsm.STYLE_BOTH));
        eq(0, HudBsm.barPx(HudBsm.STYLE_GLOW, 24));
        eq(24, HudBsm.barPx(HudBsm.STYLE_BAR, 24));
        eq(24, HudBsm.extentPx(HudBsm.STYLE_BAR, HudBsm.LIT, 100, 24, area[2]));
        check(HudBsm.extentPx(HudBsm.STYLE_GLOW, HudBsm.LIT, 60, 24, area[2]) == litD, "glow extent equals depthPx");
    }

    static void stateTrackerNoStutter() {
        HudBsm.State st = new HudBsm.State();
        check(!st.active(), "starts idle");
        check(st.set(HudBsm.LIT, HudBsm.OFF, 1000), "transition OFF -> LIT returns true");
        check(st.active(), "active when left lit");
        check(!st.set(HudBsm.LIT, HudBsm.OFF, 1100), "same state is not a change");
        eq(100L, st.elapsed(HudBsm.LEFT, 1100));
        check(st.set(HudBsm.BLINK, HudBsm.OFF, 1500), "LIT -> BLINK is a change");
        eq(0L, st.elapsed(HudBsm.LEFT, 1500));
        eq(50L, st.elapsed(HudBsm.LEFT, 1550));
        st.clear();
        check(!st.active(), "clear makes state idle");
    }

    static void feedLifecycleAndPoll() {
        final Map<Integer, String> car = new HashMap<>();
        car.put(Theme.CAR_BSM_LEFT, "0");
        car.put(Theme.CAR_BSM_RIGHT, "0");
        car.put(Theme.CAR_TURN_LEFT, "0");
        car.put(Theme.CAR_TURN_RIGHT, "0");
        final Runnable[] tick = {null};
        final int[] starts = {0};
        final int[] stops = {0};
        final int[] got = {-1, -1};
        HudBsmFeed feed = new HudBsmFeed(new CarFeed.Source() {
            @Override
            public String read(int id) {
                return car.get(id);
            }
        }, new HudModeFeed.Ticker() {
            @Override
            public void start(Runnable poll) {
                starts[0]++;
                tick[0] = poll;
            }

            @Override
            public void stop() {
                stops[0]++;
                tick[0] = null;
            }
        }, new HudBsmFeed.Listener() {
            @Override
            public void onBsm(int left, int right) {
                got[0] = left;
                got[1] = right;
            }
        });
        feed.start();
        eq(1, starts[0]);
        eq(HudBsm.OFF, got[0]);
        eq(HudBsm.OFF, got[1]);
        car.put(Theme.CAR_BSM_LEFT, "1");
        tick[0].run();
        eq(HudBsm.LIT, got[0]);
        eq(HudBsm.OFF, got[1]);
        car.put(Theme.CAR_TURN_LEFT, "1");
        tick[0].run();
        eq(HudBsm.BLINK, got[0]);
        eq(HudBsm.OFF, got[1]);
        car.put(Theme.CAR_BSM_LEFT, "0");
        car.put(Theme.CAR_TURN_LEFT, "0");
        car.put(Theme.CAR_BSM_RIGHT, "2");
        tick[0].run();
        eq(HudBsm.OFF, got[0]);
        eq(HudBsm.BLINK, got[1]);
        feed.stop();
        eq(1, stops[0]);
        eq(HudBsm.OFF, got[0]);
        eq(HudBsm.OFF, got[1]);
        feed.stop();
        eq(1, stops[0]);
    }

    static void settingsDefaultsAndReset() {
        eq(0xFFFF6D00, Theme.BSM_ORANGE);
        eq(0xFFFF9E3D, Theme.BSM_CORE);
        Map<String, Object> empty = new HashMap<>();
        HudBsm.Config def = HudBsm.config(empty);
        check(def.on, "blind spot alert defaults to on");
        eq(HudBsm.STYLE_BOTH, def.style);
        eq(Theme.BSM_THICK_DEF, def.thickPx);
        eq(Theme.BSM_STRENGTH_DEF, def.strengthPct);
        eq(Theme.BSM_REACH_DEF, def.reachPct);
        eq(Theme.BSM_LEN_DEF, def.lengthPct);
        eq(Theme.ITEM_OPACITY_DEFAULT, def.opacityPct);
        eq((int) Theme.BSM_PULSE_PERIOD_MS, def.pulseMs);
        eq((int) Theme.BSM_BLINK_HALF_MS, def.blinkMs);
        check(!HudBsm.summary(def).startsWith("Off"), "default on summary does not start with Off");
        Map<String, Object> offMap = new HashMap<>();
        offMap.put(SettingsCodec.HUD_BSM, false);
        check(HudBsm.summary(HudBsm.config(offMap)).startsWith("Off"), "off summary starts with Off");
        Map<String, Object> clamped = new HashMap<>();
        clamped.put(SettingsCodec.HUD_BSM, true);
        clamped.put(SettingsCodec.HUD_BSM_STYLE, 99);
        clamped.put(SettingsCodec.HUD_BSM_THICK, 999);
        clamped.put(SettingsCodec.HUD_BSM_STRENGTH, 999);
        clamped.put(SettingsCodec.HUD_BSM_REACH, -5);
        clamped.put(SettingsCodec.HUD_BSM_LENGTH, 5);
        clamped.put(SettingsCodec.HUD_BSM_OPACITY, 5);
        clamped.put(SettingsCodec.HUD_BSM_PULSE_MS, 50);
        clamped.put(SettingsCodec.HUD_BSM_BLINK_MS, 999);
        HudBsm.Config c = HudBsm.config(clamped);
        check(c.on, "stored true read back");
        eq(HudBsm.STYLE_BAR, c.style);
        eq(Theme.BSM_THICK_MAX, c.thickPx);
        eq(Theme.BSM_STRENGTH_MAX, c.strengthPct);
        eq(Theme.BSM_REACH_MIN, c.reachPct);
        eq(Theme.BSM_LEN_MIN, c.lengthPct);
        eq(Theme.ITEM_OPACITY_MIN, c.opacityPct);
        eq((int) Theme.BSM_PULSE_MIN_MS, c.pulseMs);
        eq((int) Theme.BSM_BLINK_MAX_MS, c.blinkMs);
        check(HudBsm.summary(c).contains("Solid bar only") && HudBsm.summary(c).contains("40 px"), "on summary describes look and thickness");
        check(HudLayout.windowWanted(false, false, false, false, false, true), "BSM alone wants the HUD window");
        check(!HudLayout.windowWanted(false, false, false, false, false, false), "nothing wants no window");
    }

    static void settingsTabAndHomeCard() {
        eq("Blind spot", SettingsPages.FEATURES[SettingsPages.FEATURE_BSM].name);
        eq(SettingsPages.FEATURE_BSM, SettingsPages.featureOf(SettingsPages.BLIND_SPOT));
        eq("Blind spot/Blind spot", SettingsPages.KEYS[SettingsPages.BLIND_SPOT]);
        eq(SettingsPages.BLIND_SPOT, SettingsPages.pageOf("Blind spot/Blind spot"));
        check(PageFrame.hasPreview(SettingsPages.BLIND_SPOT), "Blind spot tab has a live preview column");
        check(SectionKeys.resets(SettingsPages.BLIND_SPOT), "Blind spot tab supports Reset section");
        eq(9, SectionKeys.of(SettingsPages.BLIND_SPOT).length);
        SettingsPages.Card card = SettingsPages.card(SettingsPages.CARD_BSM);
        check(card != null && "Blind spot".equals(card.name) && card.page == SettingsPages.BLIND_SPOT && !card.dev && !card.soon, "Homepage has Blind spot card");
        eq(Icons.FEATURE_BSM, card.icon);
        eq(Icons.FEATURE_BSM, SettingsPages.FEATURES[SettingsPages.FEATURE_BSM].icon);
    }

    static void sourceWiring(Path probeDir) throws Exception {
        String view = flat(probeDir, "HudView.java");
        String win = flat(probeDir, "HudWindow.java");
        String drive = flat(probeDir, "DriveService.java");
        String page = flat(probeDir, "BsmPage.java");
        String home = flat(probeDir, "SpeedLimitActivity.java");
        int pPower = view.indexOf("power.draw(");
        int pBsm = view.indexOf("bsmPainter.draw(");
        int pEdge = view.indexOf("edge.draw(");
        check(pPower > 0 && pBsm > pPower && pEdge > pBsm, "HudView draws BSM over turn signals/power bar and before speed edge");
        check(win.contains("view.signalStop();") && view.contains("bsmState.clear();"), "HudWindow.drop stops BSM frame loop via signalStop");
        check(drive.contains("HudLayout.pollWanted(bsm,hud.showing())"), "DriveService starts/stops bsmFeed via pollWanted");
        check(drive.contains("bsmFeed.stop();"), "DriveService stops bsmFeed");
        check(page.contains("SettingsCodec.HUD_BSM") && page.contains("SettingsCodec.HUD_BSM_STYLE")
                        && page.contains("SettingsCodec.HUD_BSM_THICK") && page.contains("SettingsCodec.HUD_BSM_STRENGTH")
                        && page.contains("SettingsCodec.HUD_BSM_REACH") && page.contains("SettingsCodec.HUD_BSM_LENGTH")
                        && page.contains("SettingsCodec.HUD_BSM_OPACITY") && page.contains("SettingsCodec.HUD_BSM_PULSE_MS")
                        && page.contains("SettingsCodec.HUD_BSM_BLINK_MS"),
                "BsmPage wires all nine BSM settings");
        check(page.contains("\"Leftpulse\"") && page.contains("\"Leftblink\"") && page.contains("\"Rightpulse\"") && page.contains("\"Rightblink\""),
                "BsmPage has interactive pulse & blink test chips for both sides");
        check(home.contains("c.id==SettingsPages.CARD_BSM") && home.contains("prefs.putBool(SettingsCodec.HUD_BSM,!prefs.hudBsm())"),
                "Homepage has Blind spot card with HUD toggle");
        // Smooth fade-in and fade-out for Blind spot, Speed limit sign, and Power bar
        HudFade f = new HudFade(false);
        check(!f.visible(0) && !f.active(0), "HudFade starts off with no frames");
        check(f.set(true, 1000, true), "starts fade-in");
        check(f.active(1000) && f.value(1000) == 0f, "fade-in begins at 0");
        float midIn = f.value(1000 + Theme.HUD_FADE_IN_MS / 2);
        check(midIn > 0.5f && midIn < 0.9f, "fade-in midpoint is smooth: " + midIn);
        check(f.value(1000 + Theme.HUD_FADE_IN_MS) == 1f && !f.active(1000 + Theme.HUD_FADE_IN_MS), "fade-in settles at 1");
        check(f.set(false, 2000, true), "starts fade-out");
        float midOut = f.value(2000 + Theme.HUD_FADE_OUT_MS / 2);
        check(midOut > 0.1f && midOut < 0.5f, "fade-out midpoint is smooth: " + midOut);
        check(f.set(true, 2000 + Theme.HUD_FADE_OUT_MS / 2, true), "mid-fade reversal");
        float revStart = f.value(2000 + Theme.HUD_FADE_OUT_MS / 2);
        check(Math.abs(revStart - midOut) < 0.02f, "mid-fade reversal continues from current alpha without jumping");
        f.snap(false);
        check(!f.visible(9999) && !f.active(9999), "snap stops frames at once");
        HudBsm.State st = new HudBsm.State();
        st.set(HudBsm.LIT, HudBsm.OFF, 1000);
        check(st.active(1000) && st.drawSide(HudBsm.LEFT, 1000 + Theme.HUD_FADE_IN_MS) == HudBsm.LIT, "BSM left fades in");
        check(st.fade(HudBsm.LEFT, 1000 + Theme.HUD_FADE_IN_MS) == 1f, "BSM left reaches full alpha");
        st.set(HudBsm.OFF, HudBsm.OFF, 2000);
        check(st.active(2000 + Theme.HUD_FADE_OUT_MS / 2) && st.drawSide(HudBsm.LEFT, 2000 + Theme.HUD_FADE_OUT_MS / 2) == HudBsm.LIT, "BSM left stays drawable while fading out");
        check(!st.active(2000 + Theme.HUD_FADE_OUT_MS) && st.drawSide(HudBsm.LEFT, 2000 + Theme.HUD_FADE_OUT_MS) == HudBsm.OFF, "BSM left goes idle after fade-out completes");
        check(view.contains("signFade.set(") && view.contains("powerFade.set(") && view.contains("sigFrames.stop();"),
                "HudView wires signFade and powerFade on sigFrames");
    }

    private static String flat(Path probeDir, String file) throws Exception {
        return new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + file)), StandardCharsets.UTF_8)
                .replaceAll("//.*", "").replaceAll("/\\*[\\s\\S]*?\\*/", "").replaceAll("\\s+", "");
    }
}
