package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Plain-JVM tests for the A3b B-3 warning effects (DECISIONS S10, S15 to S23, S65; refuter-67 K20 to K33). The Android
 * classes are stubs that throw here, so what needs a window or a canvas is checked on the pure geometry and by reading the
 * source, and the rest is listed as not checked in the builder report.
 */
public final class EffectTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("K20 edge window: not focusable, not touchable, window alpha at most 0.8 (Android 12 touch rule)", EffectTests::edgeWindowParams);
        run("K21 edge window: no keep-screen-on in any form, no focus", EffectTests::edgeNeverKeepsScreenOn);
        run("K22 edge idle: nothing is drawn when OFF or None, and the effect clock is idle after the fade", EffectTests::edgeIdle);
        run("K23 every group scales with the one Fx alpha and is the identity at 0", EffectTests::groupsFollowAlpha);
        run("K23 groups: one option per group changes only its own part", EffectTests::oneOptionPerGroup);
        run("K24 live look change: pulse phase is the effect's, a look change cannot restart it", EffectTests::liveChange);
        run("K25 edge: every where x style x strength x display size renders inside the display", EffectTests::edgeGeometry);
        run("K26 rail: Larger sign and Shake fit the rail's own room; the window size is the look's business never", EffectTests::railRoom);
        run("K27 hud: Larger sign, Shake, every size and the extreme position stay inside 1440x480", EffectTests::hudRoom);
        run("K28 edge colours: seven, day and night values, restyled on a night change", EffectTests::edgeColours);
        run("K30 teardown: the edge window is hidden on stop, screen off and OFF", EffectTests::teardownWiring);
        run("K31 the renderer takes the look as an argument and reads no prefs", EffectTests::lookIsPassedIn);
        run("K32 motion comes from the clock in Anim only; every effect number is in Theme", EffectTests::noAnimatorsHere);
        run("G3 amber then red: amber while above the limit and not ON, red while ON, never both full", EffectTests::amberThenRed);
        run("HUD blink: only on the HUD, only while warning, never fully dark", EffectTests::blink);
        run("S22 amber has its own fade: one tick of caution rises and falls smoothly, jitter at the limit never flashes", EffectTests::amberFades);
        run("S22 the edge window alpha, the edge pieces and the border all go through helpers that carry the fade", EffectTests::fadeReachesTheScreen);
        run("redraw gate: an idle look costs no redraw, a real look change costs one", EffectTests::redrawGate);
        run("default look: red ring and pulse, the 0.7.2 drawing", EffectTests::defaultLook);
        run("S70 screen check: the no-HUD note is kept in noteText, so refresh() does not wipe it", EffectTests::noHudNoteSurvives);
        run("rail window params carry the stored x and y, so the drag moves the window", EffectTests::railParamsCarryXY);
        run("drive tick restyles, so day and night follow the car", EffectTests::tickRestyles);
        run("S77 J1 the sign glow falls steadily from the ring and ends at nothing", EffectTests::signGlowFalls);
        run("S77 J2 the edge Glow falls steadily from the display edge and ends at nothing", EffectTests::edgeGlowFalls);
        run("S77 J2b the edge painter itself takes each layer's alpha from glowLevel, not a squared strip", EffectTests::painterUsesGlowLevel);
        run("S77 J3 no step between neighbouring glow layers is bigger than the Theme limit", EffectTests::glowSteps);
        run("S77 J4 both glows still scale with the effect", EffectTests::glowScales);
        run("S141 the size has its own eased motion: grow, shrink, restart, pulse, idle", EffectTests::sizeMotion);
        run("S141 the sign and number size follow the size motion, not the opacity; the number is drawn heavier and still fits", EffectTests::sizeWiring);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " effect cases failed: " + failures);
        }
    }

    private static void falls(int n, String what) {
        near(1.0, EdgeGeometry.glowLevel(0, n), 1e-6, what + " peak");
        for (int i = 1; i < n; i++) {
            check(EdgeGeometry.glowLevel(i, n) < EdgeGeometry.glowLevel(i - 1, n), what + " layer " + i + " is not weaker than the one before");
        }
        check(EdgeGeometry.glowLevel(n - 1, n) < 0.02f, what + " outer layer " + EdgeGeometry.glowLevel(n - 1, n) + " is not under 2 % of peak");
        // Steadily: no layer drops away in a lump
        steps(n, what);
    }

    private static void steps(int n, String what) {
        for (int i = 1; i < n; i++) {
            float step = EdgeGeometry.glowLevel(i - 1, n) - EdgeGeometry.glowLevel(i, n);
            check(step <= Theme.GLOW_MAX_STEP + 1e-6f, what + " step " + i + " is " + step + " of peak");
        }
    }

    static void signGlowFalls() {
        falls(Theme.GLOW_STEPS, "sign glow");
    }

    static void edgeGlowFalls() {
        falls(Theme.EDGE_STEPS, "edge glow");
    }

    static void painterUsesGlowLevel() throws Exception {
        String s = source("EdgePainter").replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\n]*", "");
        int at = s.indexOf("private void layers(");
        check(at >= 0, "found layers");
        int end = s.indexOf("\n    }", at);
        check(end > at, "end of layers");
        String layers = s.substring(at, end);
        check(layers.contains("alpha(p.alpha * EdgeGeometry.glowLevel(i, n), effect)"),
                "each layer is the piece alpha times glowLevel, times the effect");
        check(!layers.contains("f * f") && !layers.contains("f*f"), "no squared strip in the layers");
    }

    static void glowSteps() {
        steps(Theme.GLOW_STEPS, "sign glow");
        steps(Theme.EDGE_STEPS, "edge glow");
    }

    static void glowScales() {
        for (int n : new int[] {Theme.GLOW_STEPS, Theme.EDGE_STEPS}) {
            for (int i = 0; i < n; i++) {
                int full = SignRenderer.glowAlpha(i, n, 1);
                int half = SignRenderer.glowAlpha(i, n, 0.5f);
                check(half <= full && Math.abs(half - full / 2.0) <= 1, "sign glow ring " + i + " half effect " + half + " of " + full);
                check(SignRenderer.glowAlpha(i, n, 0) == 0, "sign glow ring " + i + " is not 0 at effect 0");
            }
        }
        check(EdgeView.alpha(0.5f, 0.5f) * 2 - EdgeView.alpha(0.5f, 1) <= 1, "edge alpha is half at half effect");
        eq(0, EdgeView.alpha(1, 0));
    }

    static void noHudNoteSurvives() throws Exception {
        String src = source("SpeedLimitActivity");
        int at = src.indexOf("if (!check.set(check.nextMode()))");
        check(at >= 0, "screen check handler found");
        String branch = src.substring(at, src.indexOf("markCheck(checkButton", at));
        check(branch.contains("noteText = \"No HUD display found\";"), "the note text must be stored in noteText");
        check(branch.contains("say(noteText);"), "the note is shown from noteText");
        check(src.contains("say(noteText);\n    }"), "refresh() resets the note to noteText");
    }

    static void railParamsCarryXY() throws Exception {
        int[] s = RailWindow.spec(false, 123, 456);
        eq(123, s[6]);
        eq(456, s[7]);
        String src = source("RailWindow");
        int params = src.indexOf("private WindowManager.LayoutParams params()");
        String body = src.substring(params, src.indexOf("boolean shown()", params));
        int rail = body.indexOf("spec(railRight, railX, railY, railW, railH)");
        check(rail >= 0, "the rail params come from spec(railRight, railX, railY, railW, railH)");
        String tail = body.substring(rail);
        check(tail.contains("p.x = s[6];") && tail.contains("p.y = s[7];"), "the rail params must carry x and y");
    }

    static void tickRestyles() throws Exception {
        String src = source("DriveService");
        int tick = src.indexOf("private void onTick()");
        String body = src.substring(tick, src.indexOf("private void refresh()", tick));
        check(body.contains("restyle(options);"), "onTick must restyle so day and night follow the car");
        check(src.contains("view.restyle();") && src.contains("edgeView.restyle();"), "restyle reaches the rail and the edge");
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   effects " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL effects " + name + ": " + t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void eq(Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static void near(double expected, double actual, double tol, String what) {
        if (Math.abs(expected - actual) > tol) {
            throw new AssertionError(what + ": expected " + expected + " +/- " + tol + " but was " + actual);
        }
    }

    private static String source(String name) throws Exception {
        return new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + name + ".java")), StandardCharsets.UTF_8);
    }

    private static WarningLook.Builder worst() {
        return WarningLook.builder().size(WarningLook.Size.BOTH).motion(WarningLook.Motion.SHAKE).glow(true).border(true)
                .blink(true).edge(true).where(WarningLook.Where.ALL).strength(100);
    }

    /* ------------------------------------------------------------------ K20, K21, K22 */

    static void edgeWindowParams() {
        int[] s = RailWindow.edgeSpec();
        eq(6, s.length);
        eq(2038, s[2]);
        int f = s[3];
        eq(f, RailWindow.edgeFlags());
        check((f & 8) != 0, "not focusable");
        check((f & 16) != 0, "not touchable");
        eq(0, f & 128);
        check(RailWindow.edgeAlpha() > 0 && RailWindow.edgeAlpha() <= 0.8f, "window alpha " + RailWindow.edgeAlpha());
        // Full screen: it must be able to reach every edge
        eq(-1, s[0]);
        eq(-1, s[1]);
    }

    static void edgeNeverKeepsScreenOn() throws Exception {
        for (String file : new String[] {"EdgeView", "EdgePainter", "EdgeGeometry", "RailWindow", "WarningLook"}) {
            String src = source(file).toLowerCase(java.util.Locale.ROOT);
            check(!src.contains("keepscreenon"), file + " names keep-screen-on");
            check(!src.contains("wakelock"), file + " names a wake lock");
            check(!src.contains("flag_keep_screen_on"), file + " names FLAG_KEEP_SCREEN_ON");
        }
    }

    private static final class Clock implements Anim.Clock {
        long t = 1000;

        @Override
        public long now() {
            return t;
        }
    }

    static void edgeIdle() {
        for (WarningLook.Where w : WarningLook.Where.values()) {
            for (boolean on : new boolean[] {false, true}) {
                WarningLook look = WarningLook.builder().edge(on).where(w).build();
                check(!EdgeGeometry.drawn(look, 0), w + " draws at warn 0");
                check(!EdgeGeometry.drawn(look, -1), w + " draws at warn -1");
                check(EdgeGeometry.drawn(look, 0.01f) == on, w + " draws only when the edge is on");
            }
        }
        // After the fade the effect clock is idle: no frame loop is wanted
        Clock clock = new Clock();
        Anim.Fx fx = new Anim.Fx(clock);
        fx.update(Output.State.ON);
        clock.t += 5000;
        check(fx.active(), "pulsing while ON");
        fx.update(Output.State.FADING);
        clock.t += Theme.Timing.FADE.ms + 1;
        near(0, fx.alpha(), 1e-6, "faded");
        fx.update(Output.State.OFF);
        check(!fx.active(), "idle at OFF");
    }

    /* ------------------------------------------------------------------ S141 */

    static void sizeMotion() {
        Clock clock = new Clock();
        Anim.Fx fx = new Anim.Fx(clock);
        near(0, fx.grow(), 0, "size at rest");
        fx.update(Output.State.ON);
        long frame = 1000 / 60;
        float prev = 0;
        float biggest = 0;
        long elapsed = 0;
        while (elapsed < Theme.Timing.GROW.ms) {
            clock.t += frame;
            elapsed += frame;
            float g = fx.grow();
            check(g >= prev - 1e-6, "size never goes back while growing");
            biggest = Math.max(biggest, g - prev);
            prev = g;
        }
        // S141a O1: the limit is the largest step of the reference curve at this time and 60 fps
        double limit = 0;
        for (int i = 1; i <= Theme.Timing.GROW.ms * 60 / 1000; i++) {
            limit = Math.max(limit, reference(i / (Theme.Timing.GROW.ms * 60 / 1000.0)) - reference((i - 1) / (Theme.Timing.GROW.ms * 60 / 1000.0)));
        }
        check(biggest <= limit + 0.02, "row 2: no frame moves the size by over the reference step " + limit + ": " + biggest);
        check(limit < 0.09 && limit > 0.075, "S141c: the reference step at 800 ms is about 8.3 %: " + limit);
        check(Theme.GROW_MS == Theme.FADE_MS, "S141c: the grow takes as long as the shrink");
        for (double t = 0; t <= 1; t += 0.25) {
            Clock c2 = new Clock();
            Anim.Fx f2 = new Anim.Fx(c2);
            f2.update(Output.State.ON);
            c2.t += (long) (Theme.Timing.GROW.ms * t);
            near(reference(t), f2.grow(), 0.01, "row 1: the curve at " + t);
        }
        check(biggest > 0, "the size moves");
        // The opacity is a separate, shorter ramp: it is full while the size is still growing
        clock.t = 1000;
        fx = new Anim.Fx(clock);
        fx.update(Output.State.ON);
        clock.t += Theme.Timing.RISE.ms;
        near(1, fx.alpha(), 1e-6, "opacity full at the rise time");
        check(fx.grow() < 0.9f && fx.grow() > 0, "size is still on its way when the opacity is full: " + fx.grow());
        clock.t += Theme.Timing.GROW.ms;
        near(1, fx.grow(), 0, "size ends exactly at large");
        // Pulse: the size holds while the warning pulses
        for (int i = 0; i < 20; i++) {
            clock.t += 137;
            near(1, fx.grow(), 0, "pulse leaves the size alone");
        }
        // Row 3: ON -> FADING -> ON mid-motion never jumps
        fx.update(Output.State.FADING);
        clock.t += Theme.Timing.FADE.ms / 3;
        float mid = fx.grow();
        check(mid < 1 && mid > 0, "size is part way down: " + mid);
        fx.update(Output.State.ON);
        near(mid, fx.grow(), 1e-5, "no jump when the warning comes back");
        clock.t += 1;
        check(fx.grow() >= mid, "and it grows again");
        fx.update(Output.State.FADING);
        near(fx.grow(), fx.grow(), 0, "stable");
        clock.t += 7000;
        // Row 2: the shrink ends exactly at normal
        near(0, fx.grow(), 0, "size ends exactly at normal");
        fx.update(Output.State.OFF);
        check(!fx.active(), "row 10: idle after the motion, no frames wanted");
        // A direct ON -> OFF also eases back, it does not step
        fx.update(Output.State.ON);
        clock.t += 5000;
        fx.update(Output.State.OFF);
        check(fx.grow() > 0.99f, "OFF from ON starts from the large size");
        check(fx.active(), "and wants frames while it shrinks");
        clock.t += 5000;
        near(0, fx.grow(), 0, "then rests at normal");
        check(!fx.active(), "idle again");
    }

    /** cubic-bezier(0.2,0,0,1), solved by a different method from Anim's: a fine table lookup. */
    private static double reference(double t) {
        double bx = 0;
        double by = 0;
        for (int i = 0; i <= 100000; i++) {
            double s = i / 100000.0;
            double x = 3 * (1 - s) * (1 - s) * s * 0.2 + s * s * s;
            if (x >= t) {
                bx = x;
                by = s * s * (3 * (1 - s) + s);
                break;
            }
        }
        return by;
    }

    static void sizeWiring() throws Exception {
        String r = source("SignRenderer");
        check(r.contains("scale(look, s.grow)") && r.contains("numberScale(look, s.grow)"), "sign and number size read the size motion");
        check(!r.contains("scale(look, warn)") && !r.contains("numberScale(look, warn)"), "neither reads the opacity");
        check(r.contains("Theme.NUMBER_WEIGHT") && !r.contains("number.setTypeface(Typeface.DEFAULT_BOLD)"), "row 11: the number is drawn in the heavy weight");
        check(r.contains("numberFit(size, number.measureText(s.text), widest, thick())"), "rows 6, 21: the number is fitted on every frame, with its stroke");
        check(source("Ease").contains("cubic") && source("Theme").contains("GROW_MS"), "the curve and the time are Theme tokens");
        // Row 21: with a stroke the ink, not the bare text, fits the width; without one the text is as measured
        float wide = 100;
        float fitted = SignRenderer.numberFit(50, wide, wide, true);
        check(fitted < 50, "a stroked number that is exactly as wide as the room is made smaller: " + fitted);
        near(wide, fitted / 50 * wide + fitted * Theme.NUMBER_STROKE, 1e-3, "its ink then fills the room exactly");
        near(50, SignRenderer.numberFit(50, wide, wide, false), 0, "no stroke, no change");
        SignState a = new SignState("50", 0, 0, false, false, 0, WarningLook.DEFAULT, false, 0.5f);
        SignState b = new SignState("50", 0, 0, false, false, 0, WarningLook.DEFAULT, false, 0.4f);
        check(!a.sameLook(b), "a change of size alone is a redraw");
        SignState lone = new SignState("50", 0, 0, false, false, 0, WarningLook.DEFAULT, false, 0.3f);
        check(!lone.sameLook(new SignState("50", 0, 0, false, false, 0, WarningLook.DEFAULT, false, 0)), "row 34: a shrink after the opacity is 0 still redraws");
        check(a.sameLook(new SignState("50", 0, 0, false, false, 0, WarningLook.DEFAULT, false, 0.5f)), "an equal size is not");
    }

    /* ------------------------------------------------------------------ K23, K24 */

    static void groupsFollowAlpha() {
        WarningLook look = worst().build();
        float d = 100;
        // At warn 0 every group is the identity
        near(0, SignRenderer.effect(look, 0, 0.3f), 1e-6, "effect at 0");
        near(1, SignRenderer.scale(look, 0), 1e-6, "sign scale at 0");
        near(1, SignRenderer.numberScale(look, 0), 1e-6, "number scale at 0");
        near(0, SignRenderer.shakeOffset(look, d, 0, 0.3f), 1e-6, "shake at 0");
        near(1, SignRenderer.blinkOpacity(look, true, 0, 0.9f), 1e-6, "blink at 0");
        // Halfway the sign size is halfway to its full size (it fades out, never snaps) and so is the shake
        near(1 + (Theme.SCALE_SIGN - 1) / 2, SignRenderer.scale(look, 0.5f), 1e-5, "sign scale at half");
        near(1 + (Theme.SCALE_NUMBER - 1) / 2, SignRenderer.numberScale(look, 0.5f), 1e-5, "number scale at half");
        float quarter = 1f / (4 * Theme.SHAKE_CYCLES);
        near(Theme.SHAKE_AMP * d, SignRenderer.shakeOffset(look, d, 1, quarter), 1e-3, "shake amplitude at full");
        near(Theme.SHAKE_AMP * d / 2, SignRenderer.shakeOffset(look, d, 0.5f, quarter), 1e-3, "shake at half alpha");
        // Pulse: scaled by the alpha, never above it
        WarningLook pulse = WarningLook.builder().motion(WarningLook.Motion.PULSE).build();
        for (float warn = 0; warn <= 1; warn += 0.25f) {
            for (float ph = 0; ph < 1; ph += 0.1f) {
                float e = SignRenderer.effect(pulse, warn, ph);
                check(e >= 0 && e <= warn + 1e-6f, "pulse effect " + e + " at warn " + warn);
            }
        }
        // The edge opacity is the same effect
        near(SignRenderer.effect(pulse, 0.5f, 0.5f), EdgeGeometry.opacity(pulse, 0.5f, 0.5f), 1e-6, "edge opacity");
        // Fx itself: rises in RISE ms, falls in FADE ms, linear
        Clock clock = new Clock();
        Anim.Fx fx = new Anim.Fx(clock);
        fx.update(Output.State.ON);
        clock.t += Theme.Timing.RISE.ms / 2;
        near(0.5, fx.alpha(), 1e-3, "half way up");
        clock.t += Theme.Timing.RISE.ms;
        fx.update(Output.State.FADING);
        clock.t += Theme.Timing.FADE.ms / 2;
        near(0.5, fx.alpha(), 1e-3, "half way down");
    }

    static void oneOptionPerGroup() {
        WarningLook base = WarningLook.builder().colour(WarningLook.Colour.NONE).motion(WarningLook.Motion.NONE).glow(false).build();
        near(0, SignRenderer.effect(base, 0, 0), 1e-6, "nothing chosen, nothing at 0");
        // Colour none: effect still equals the alpha so Glow and Border still follow it
        near(1, SignRenderer.effect(base, 1, 0.5f), 1e-6, "no motion keeps the alpha");
        near(1, SignRenderer.scale(base, 1), 1e-6, "no size group, no growth");
        near(Theme.SCALE_SIGN, SignRenderer.scale(base.toBuilder().size(WarningLook.Size.SIGN).build(), 1), 1e-5, "Larger sign");
        near(Theme.SCALE_SIGN, SignRenderer.scale(base.toBuilder().size(WarningLook.Size.BOTH).build(), 1), 1e-5, "Both larger: sign");
        near(1, SignRenderer.scale(base.toBuilder().size(WarningLook.Size.NUMBER).build(), 1), 1e-6, "Larger number leaves the sign");
        near(Theme.SCALE_NUMBER, SignRenderer.numberScale(base.toBuilder().size(WarningLook.Size.NUMBER).build(), 1), 1e-5, "Larger number");
        near(1, SignRenderer.numberScale(base.toBuilder().size(WarningLook.Size.SIGN).build(), 1), 1e-6, "Larger sign leaves the number");
        near(0, SignRenderer.shakeOffset(base.toBuilder().motion(WarningLook.Motion.PULSE).build(), 100, 1, 0.1f), 1e-6, "pulse does not shake");
        near(0, SignRenderer.shakeAmp(base, 100), 1e-6, "no shake room without Shake");
        near(Theme.SHAKE_AMP * 100, SignRenderer.shakeAmp(base.toBuilder().motion(WarningLook.Motion.SHAKE).build(), 100), 1e-4, "shake room");
    }

    static void liveChange() {
        // The pulse phase belongs to the effect clock: it is a function of time alone, whatever the look or strength
        Clock clock = new Clock();
        Anim.Fx fx = new Anim.Fx(clock);
        fx.update(Output.State.ON);
        clock.t += 1234;
        float before = fx.phase();
        WarningLook a = WarningLook.builder().edge(true).where(WarningLook.Where.ALL).strength(20).build();
        WarningLook b = a.toBuilder().strength(90).edge(false).build();
        float after = fx.phase();
        near(before, after, 0, "phase unchanged by a look change");
        check(!a.equals(b), "looks differ");
        // A look is a value: equal looks are equal, so an idle refresh does not look like a change
        eq(a, a.toBuilder().build());
        eq(a.hashCode(), a.toBuilder().build().hashCode());
        // None -> All edges while ON appears at the current alpha: the same alpha drives every look
        near(SignRenderer.effect(a, 0.7f, 0.2f), SignRenderer.effect(b, 0.7f, 0.2f), 1e-6, "same alpha for both looks");
        // Strength is clamped to its range, to its step
        eq(Theme.EDGE_STRENGTH_MIN, WarningLook.builder().strength(-5).build().strength);
        eq(Theme.EDGE_STRENGTH_MAX, WarningLook.builder().strength(1000).build().strength);
        eq(Theme.EDGE_STRENGTH_DEFAULT, WarningLook.builder().build().strength);
        eq(30, WarningLook.builder().strength(33).build().strength);
    }

    /* ------------------------------------------------------------------ K25 */

    static void edgeGeometry() {
        int cases = 0;
        float[][] displays = {{3200, 2000}, {2560, 1600}, {1440, 480}, {800, 480}, {480, 800}};
        for (float[] dsp : displays) {
            for (WarningLook.Where where : WarningLook.Where.values()) {
                for (WarningLook.Style style : WarningLook.Style.values()) {
                    for (int strength = Theme.EDGE_STRENGTH_MIN; strength <= Theme.EDGE_STRENGTH_MAX; strength += Theme.EDGE_STRENGTH_STEP) {
                        List<EdgeGeometry.Piece> pieces = EdgeGeometry.pieces(where, style, strength, dsp[0], dsp[1]);
                        check(!pieces.isEmpty(), "pieces for " + where + "/" + style);
                        for (EdgeGeometry.Piece p : pieces) {
                            String at = where + "/" + style + "/" + strength + " on " + dsp[0] + "x" + dsp[1];
                            check(p.left >= 0 && p.top >= 0 && p.right <= dsp[0] && p.bottom <= dsp[1], "inside the display: " + at);
                            check(p.right > p.left && p.bottom > p.top, "has an area: " + at);
                            check(p.alpha > 0 && p.alpha <= 1, "alpha " + p.alpha + " " + at);
                            check(!Float.isNaN(p.left + p.top + p.right + p.bottom), "number: " + at);
                        }
                        cases++;
                    }
                }
            }
        }
        check(cases == displays.length * WarningLook.Where.values().length * 3 * 10, "cases " + cases);
        // Strength extremes: 100 is wider than 10 for each style on a side
        for (WarningLook.Style style : WarningLook.Style.values()) {
            EdgeGeometry.Piece low = EdgeGeometry.pieces(WarningLook.Where.TOP, style, 10, 3200, 2000).get(0);
            EdgeGeometry.Piece high = EdgeGeometry.pieces(WarningLook.Where.TOP, style, 100, 3200, 2000).get(0);
            check(high.bottom - high.top > low.bottom - low.top, style + " width grows with strength");
        }
        // Counts: what each "where" draws
        eq(4, EdgeGeometry.pieces(WarningLook.Where.ALL, WarningLook.Style.GLOW, 50, 3200, 2000).size());
        eq(2, EdgeGeometry.pieces(WarningLook.Where.SIDES, WarningLook.Style.BAND, 50, 3200, 2000).size());
        eq(1, EdgeGeometry.pieces(WarningLook.Where.DRIVER, WarningLook.Style.OUTLINE, 50, 3200, 2000).size());
        eq(2, EdgeGeometry.pieces(WarningLook.Where.TOP_BOTTOM, WarningLook.Style.GLOW, 50, 3200, 2000).size());
        eq(1, EdgeGeometry.pieces(WarningLook.Where.TOP, WarningLook.Style.GLOW, 50, 3200, 2000).size());
        eq(1, EdgeGeometry.pieces(WarningLook.Where.BOTTOM, WarningLook.Style.GLOW, 50, 3200, 2000).size());
        eq(4, EdgeGeometry.pieces(WarningLook.Where.CORNERS, WarningLook.Style.OUTLINE, 50, 3200, 2000).size());
        eq(1, EdgeGeometry.pieces(WarningLook.Where.WHOLE, WarningLook.Style.OUTLINE, 50, 3200, 2000).size());
        // Corners always glow and Whole screen is always a tint, whatever the style (S18)
        eq(EdgeGeometry.pieces(WarningLook.Where.CORNERS, WarningLook.Style.GLOW, 50, 3200, 2000).get(0).type,
                EdgeGeometry.pieces(WarningLook.Where.CORNERS, WarningLook.Style.BAND, 50, 3200, 2000).get(0).type);
        // The driver side is the side the rail sits on
        EdgeGeometry.Piece driver = EdgeGeometry.pieces(WarningLook.Where.DRIVER, WarningLook.Style.GLOW, 50, 3200, 2000).get(0);
        check(Theme.DRIVER_SIDE_RIGHT ? driver.right == 3200 : driver.left == 0, "driver side");
    }

    /* ------------------------------------------------------------------ K26, K27 */

    static void railRoom() {
        // The rail's sign box and the room round its centre, from Theme (RailView.onDraw): pad plus half the box
        float dp = 1;
        float box = Math.min(Theme.SIGN_DP, Theme.RAIL_WIDTH_DP - 2 * Theme.RAIL_PAD_DP) * dp;
        float d = SignRenderer.diameterOf(box);
        float room = Theme.RAIL_PAD_DP + box / 2;
        int looks = 0;
        for (WarningLook.Size size : WarningLook.Size.values()) {
            for (WarningLook.Motion motion : WarningLook.Motion.values()) {
                WarningLook look = WarningLook.builder().size(size).motion(motion).build();
                float needed = SignRenderer.reachNeeded(look, d);
                check(needed <= room + 1e-3f, size + "/" + motion + " needs " + needed + " but the rail has " + room);
                // The glow takes only what is left
                float g = SignRenderer.glowWidth(d * SignRenderer.scale(look, 1), SignRenderer.shakeAmp(look, d), room);
                check(g >= 0 && needed + g <= room + 1e-3f || g == 0, "glow fits " + size + "/" + motion);
                looks++;
            }
        }
        eq(12, looks);
        // The default look keeps the whole 0.7.2 glow
        near(d * Theme.GLOW_WIDTH, SignRenderer.glowWidth(d, 0, room), 1e-4, "default glow unchanged");
        // The size of the window comes only from Theme: RailView.onMeasure names no look
        check(!railMeasure().contains("look"), "onMeasure reads a look");
    }

    private static String railMeasure() {
        try {
            String src = source("RailView");
            int from = src.indexOf("onMeasure(");
            int to = src.indexOf('}', from);
            return src.substring(from, to);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    static void hudRoom() {
        int cases = 0;
        WarningLook[] looks = {worst().build(), WarningLook.DEFAULT, worst().motion(WarningLook.Motion.PULSE).build()};
        for (WarningLook look : looks) {
            for (int size = 60; size <= 160; size++) {
                int e = HudLayout.extent(size);
                float d = HudLayout.diameter(size);
                check(e <= Theme.HUD_HEIGHT_PX, "extent " + e + " at " + size + " %");
                check(SignRenderer.reachNeeded(look, d) <= e / 2f + 1e-3f,
                        "sign and shake need " + SignRenderer.reachNeeded(look, d) + " in a box of " + e + " at " + size + " %");
                for (int x : new int[] {-10, 0, 7, 50, 100, 150}) {
                    for (int y : new int[] {-10, 0, 60, 100, 150}) {
                        int left = HudLayout.left(x, size);
                        int top = HudLayout.top(y, size);
                        check(left >= 0 && left + e <= Theme.HUD_WIDTH_PX && top >= 0 && top + e <= Theme.HUD_HEIGHT_PX,
                                "box inside the HUD at x " + x + " y " + y + " size " + size);
                        cases++;
                    }
                }
            }
        }
        check(cases > 1000, "cases " + cases);
        // The glow is cut to what is left, so it never leaves the box either
        float d = HudLayout.diameter(160);
        float e = HudLayout.extent(160);
        WarningLook w = worst().build();
        float dd = d * SignRenderer.scale(w, 1);
        float g = SignRenderer.glowWidth(dd, SignRenderer.shakeAmp(w, d), e / 2);
        check(dd * Theme.RING_OUTER + SignRenderer.shakeAmp(w, d) + g <= e / 2 + 1e-3f, "glow inside the HUD box");
    }

    /* ------------------------------------------------------------------ K28, K30, K31, K32 */

    static void edgeColours() {
        eq(11, WarningLook.EdgeColour.values().length);
        eq(11, Theme.EDGE_DAY.length);
        eq(11, Theme.EDGE_NIGHT.length);
        for (int i = 0; i < 7; i++) {
            eq(0xFF, Theme.EDGE_DAY[i] >>> 24);
            eq(0xFF, Theme.EDGE_NIGHT[i] >>> 24);
            check(Theme.EDGE_DAY[i] != Theme.EDGE_NIGHT[i], "colour " + i + " has a night value");
            for (int j = 0; j < i; j++) {
                check(Theme.EDGE_DAY[i] != Theme.EDGE_DAY[j] && Theme.EDGE_NIGHT[i] != Theme.EDGE_NIGHT[j], "colours " + i + " and " + j + " differ");
            }
        }
        Theme.apply(true);
        for (int i = 0; i < 7; i++) {
            eq(Theme.EDGE_NIGHT[i], Theme.edge[i]);
        }
        Theme.apply(false);
        for (int i = 0; i < 7; i++) {
            eq(Theme.EDGE_DAY[i], Theme.edge[i]);
        }
    }

    static void teardownWiring() throws Exception {
        String src = source("DriveService");
        int tear = src.indexOf("private void teardown()");
        check(tear > 0, "teardown found");
        String body = src.substring(tear, src.indexOf("public void onDestroy", tear));
        check(body.contains("edgeWindow.hide()"), "teardown hides the edge window");
        check(src.contains("edgeView.restyle()"), "a night change restyles the edge");
        check(src.indexOf("edgeWindow.hide()") < tear, "edge is also hidden when no place is chosen");
        // The edge goes up before the rail, so the rail is on top of it (K33)
        int firstEdge = src.indexOf("applyEdge();", src.indexOf("controller.start();"));
        int railShow = src.indexOf("window.show(view)", src.indexOf("controller.start();"));
        check(firstEdge > 0 && railShow > firstEdge, "the edge window is added before the rail");
    }

    static void lookIsPassedIn() throws Exception {
        for (String file : new String[] {"SignRenderer", "EdgeView", "EdgePainter", "EdgeGeometry", "WarningLook", "SignState"}) {
            String src = source(file);
            check(!src.contains("AppPrefs") && !src.contains("SharedPreferences") && !src.contains("getSharedPreferences"),
                    file + " reads prefs");
        }
        check(source("SignState").contains("WarningLook look"), "the sign state carries the look");
        check(source("SignRenderer").contains("s.look"), "the renderer draws the look it is handed");
    }

    static void noAnimatorsHere() throws Exception {
        for (String file : new String[] {"SignRenderer", "EdgeView", "EdgePainter", "EdgeGeometry", "WarningLook"}) {
            String src = source(file);
            for (String banned : new String[] {"ValueAnimator", "ObjectAnimator", "postDelayed", "Choreographer", "Handler", "elapsedRealtime"}) {
                check(!src.contains(banned), file + " names " + banned);
            }
        }
    }

    /* ------------------------------------------------------------------ G3, blink, redraws, default */

    static void amberThenRed() {
        // The amber ring is drawn at (1 - alpha) while above the limit, the red ring at the effect: a crossfade, never both full
        for (float warn = 0; warn <= 1; warn += 0.125f) {
            float amber = SignRenderer.amberOpacity(1, warn);
            float red = SignRenderer.effect(WarningLook.DEFAULT, warn, 0.5f);
            near(1 - warn, amber, 1e-6, "amber at " + warn);
            check(amber + red <= 1.0001f + 1e-3f || red <= warn, "never both full at " + warn);
        }
        near(0, SignRenderer.amberOpacity(0, 0), 1e-6, "no amber below the limit");
        near(0, SignRenderer.amberOpacity(1, 1), 1e-6, "no amber while ON");
        near(1, SignRenderer.amberOpacity(1, 0), 1e-6, "full amber at the limit, before ON");
    }

    static void amberFades() {
        Clock clock = new Clock();
        Anim.Level level = new Anim.Level(clock);
        float frame = 1000f / 60;
        float biggestStep = (frame / Theme.FADE_MS) + 1e-3f;
        float riseStep = (frame / Theme.RISE_MS) + 1e-3f;
        // One tick above the limit, then below again
        level.set(true);
        float before = level.alpha();
        float peak = 0;
        for (long t = 0; t < Theme.RISE_MS; t += 16) {
            clock.t = 1000 + t;
            peak = Math.max(peak, level.alpha());
            check(level.alpha() - before <= riseStep, "rise step " + (level.alpha() - before));
            before = level.alpha();
        }
        level.set(false);
        before = level.alpha();
        long off = clock.t;
        check(before > 0 && before < 1, "starts the fall from where it was: " + before);
        for (long t = 16; t <= Theme.FADE_MS + 16; t += 16) {
            clock.t = off + t;
            float a = level.alpha();
            check(before - a <= biggestStep, "fall step " + (before - a) + " at " + t);
            check(a <= before, "never rises while falling");
            before = a;
        }
        near(0, level.alpha(), 0, "gone after the fade");
        check(!level.active(), "idle after the fade");
        // GPS jitter around the limit: 50.4 and 50.6 flip the flag every tick for 10 s
        Clock jc = new Clock();
        Anim.Level jitter = new Anim.Level(jc);
        float last = 0;
        for (long t = 0; t < 10000; t += 16) {
            jc.t = 1000 + t;
            jitter.set((t / Theme.TICK_MS) % 2 == 0);
            float a = jitter.alpha();
            check(Math.abs(a - last) <= riseStep, "jitter jump " + Math.abs(a - last) + " at " + t);
            last = a;
        }
        // The state hands the level on, and the sign multiplies it in
        near(0.5f * 0.5f, SignRenderer.amberOpacity(0.5f, 0.5f), 1e-6, "amber is level times what red has not taken");
    }

    static void fadeReachesTheScreen() throws Exception {
        // K20: the window is built with the capped alpha, and only through windowAlpha
        check(RailWindow.windowAlpha(true) > 0 && RailWindow.windowAlpha(true) <= 0.8f, "edge window alpha");
        near(1, RailWindow.windowAlpha(false), 0, "other windows are opaque");
        check(source("RailWindow").contains("p.alpha = windowAlpha(edge);"), "params() must put the alpha on the window");
        // Edge pieces scale with the effect, and the view uses the helper everywhere
        check(EdgeView.alpha(1, 0) == 0, "no effect, no edge");
        check(Math.abs(EdgeView.alpha(1, 0.5f) * 2 - EdgeView.alpha(1, 1)) <= 1, "half the effect, half the alpha");
        String view = source("EdgePainter");
        check(!view.contains("setAlpha((int)") && !source("EdgeView").contains("setAlpha("), "the edge sets an alpha without the fade");
        int pieces = 0;
        for (int at = view.indexOf("paint.setAlpha(alpha("); at >= 0; at = view.indexOf("paint.setAlpha(alpha(", at + 1)) {
            pieces++;
        }
        eq(3, pieces);
        // The border scales with the fade
        WarningLook look = WarningLook.builder().border(true).build();
        SignState full = new SignState("60", 1, 0, false, false, 0, look);
        SignState half = new SignState("60", 0.5f, 0, false, false, 0, look);
        SignState none = new SignState("60", 0, 0, false, false, 0, look);
        check(SignRenderer.borderAlpha(full, false) > 0, "border at full");
        check(Math.abs(SignRenderer.borderAlpha(half, false) * 2 - SignRenderer.borderAlpha(full, false)) <= 1, "border at half the fade");
        eq(0, SignRenderer.borderAlpha(none, false));
        String renderer = source("SignRenderer");
        check(renderer.contains("border.setAlpha(borderAlpha("), "drawBorder must use borderAlpha");
    }

    static void blink() {
        WarningLook on = WarningLook.builder().blink(true).build();
        WarningLook off = WarningLook.builder().blink(false).build();
        float lowest = 1;
        float highest = 0;
        for (float ph = 0; ph < 1; ph += 0.01f) {
            float o = SignRenderer.blinkOpacity(on, true, 1, ph);
            lowest = Math.min(lowest, o);
            highest = Math.max(highest, o);
            near(1, SignRenderer.blinkOpacity(off, true, 1, ph), 0, "no blink when off");
            near(1, SignRenderer.blinkOpacity(on, false, 1, ph), 0, "the rail never blinks");
        }
        near(Theme.BLINK_LOW, lowest, 1e-6, "darkest");
        near(1, highest, 1e-6, "brightest");
        check(lowest > 0, "never fully dark");
        near(1, SignRenderer.blinkOpacity(on, true, 0, 0.9f), 1e-6, "no blink without a warning");
    }

    static void redrawGate() {
        WarningLook a = WarningLook.DEFAULT;
        WarningLook b = a.toBuilder().where(WarningLook.Where.ALL).build();
        SignState idle = new SignState("60", 0, 0, false, false, 0, a);
        check(idle.sameLook(new SignState("60", 0, 0.7f, false, false, 0, a)), "idle: the phase is not drawn");
        check(!idle.sameLook(new SignState("60", 0, 0, false, false, 1, a)), "amber (caution) is drawn");
        check(!idle.sameLook(new SignState("60", 0, 0, false, false, 0, b)), "a look change is drawn");
        SignState warn = new SignState("60", 1, 0.2f, false, false, 0, a);
        check(warn.sameLook(new SignState("60", 1, 0.2f, false, false, 0, a.toBuilder().build())), "equal looks are the same");
        check(!warn.sameLook(new SignState("60", 1, 0.2f, false, false, 0, b)), "a look change while warning");
        // The old five-argument sign is the default look with no caution
        check(new SignState("60", 1, 0.2f, false, false).sameLook(warn), "five-argument sign is the default look");
    }

    static void defaultLook() {
        WarningLook d = WarningLook.DEFAULT;
        eq(WarningLook.Colour.RED, d.colour);
        eq(WarningLook.Motion.PULSE, d.motion);
        check(!d.edge, "the edge is off by default");
        eq(WarningLook.Size.NONE, d.size);
        check(d.glow && !d.border && !d.blink, "0.7.2 drew the glow and no border or blink");
        // 0.7.2 effect: warn * (low + (1 - low) * wave)
        for (float ph = 0; ph <= 1; ph += 0.125f) {
            near(0.8f * (Theme.PULSE_LOW + (1 - Theme.PULSE_LOW) * SignRenderer.wave(ph)), SignRenderer.effect(d, 0.8f, ph), 1e-6, "effect at " + ph);
        }
        // The old HUD box: with the default look the rail's sign is the old size
        near(104 / (1 + 2 * 0.134), SignRenderer.diameterOf(104), 1e-3, "D");
    }
}
