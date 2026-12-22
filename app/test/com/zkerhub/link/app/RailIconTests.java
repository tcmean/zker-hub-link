package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Plain-JVM tests for the rail's off icons, the Visual button and the shorter buttons (DECISIONS S149, S149a, S161, S161a, S161b,
 * S161c; refuter 189 and 208). The motion is driven through {@link RailOffIcons} with a fake clock, the places through
 * {@link RailLayout}; what only a window or a canvas can show is pinned in the source, and the car rows are in the builder report.
 */
public final class RailIconTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    private static final class Clock implements Anim.Clock {
        long t = 1000;

        @Override
        public long now() {
            return t;
        }
    }

    private static final float[] DENSITIES = {1f, 1.5f, 2.25f};

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("off icons: fade in then slash, slash back then fade out, never a slash before the icon is opaque", RailIconTests::fadeThenSlash);
        run("off icons: the rail keeps its room for an icon from the frame it is asked for until the fade is 0 (S176b R4)", RailIconTests::room);
        run("off icons: a change half way goes back from where it is, no jump, no slash on an early reversal", RailIconTests::reversals);
        run("off icons: the same value again and two writes in one frame change nothing more; each icon on its own", RailIconTests::idempotentAndIndependent);
        run("off icons: a drive starts settled, a change while hidden shows settled, no frames while hidden", RailIconTests::settledAndHidden);
        run("off icons: snooze shows the Z's after the fade, they go before the fade; off and snoozed shows the slash only", RailIconTests::snooze);
        run("off icons: the band is fixed, outside the sign's reach, the icons fit across and the window holds them", RailIconTests::band);
        run("off icons: the icons leave one side and arrive on the other as the toggle circles, never over the toggle", RailIconTests::circling);
        run("rail list: HUD, Chime, Visual, Settings in that order, each with its own touch id; shorter buttons with the touch floor", RailIconTests::buttons);
        run("rail list: the off line names visual and snooze apart (the snooze no longer says visual)", RailIconTests::offLine);
        run("Visual glyph: the Settings icon's pixels are unchanged and the rail's small icon is on exact fractions", RailIconTests::glyphPixels);
        run("wiring: icons read the session, the tap goes the Quick way, frames run for icons, hidden and covered snap", RailIconTests::wiring);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " rail icon cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   rail icons " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL rail icons " + name + ": " + t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void near(double expected, double actual, double eps, String what) {
        if (Math.abs(expected - actual) > eps) {
            throw new AssertionError(what + ": expected " + expected + " +/- " + eps + " but was " + actual);
        }
    }

    private static void eq(int expected, int actual) {
        if (expected != actual) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static String between(String s, String from, String to) {
        int a = s.indexOf(from);
        check(a >= 0, "found: " + from);
        int b = s.indexOf(to, a + from.length());
        check(b >= 0, "found after it: " + to);
        return s.substring(a, b);
    }

    private static String src(String name) throws Exception {
        return new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + name + ".java")), StandardCharsets.UTF_8);
    }

    private static void run(Clock clock, long ms) {
        clock.t += ms;
    }

    /** A little under the whole run, one step of a frame. */
    private static final long FRAME = 16;

    static void fadeThenSlash() throws Exception {
        Clock clock = new Clock();
        RailOffIcons icons = new RailOffIcons(clock);
        for (int icon = 0; icon < RailOffIcons.COUNT; icon++) {
            check(!icons.visible(icon) && icons.slash(icon) == 0 && !icons.active(), "nothing at rest");
        }
        icons.set(RailOffIcons.CHIME, true, false);
        check(icons.active(), "off starts a motion");
        float fadePrev = 0;
        float slashPrev = 0;
        boolean sawFade = false;
        for (long t = 0; t <= Theme.RAIL_ICON_MS + FRAME; t += FRAME) {
            float f = icons.fade(RailOffIcons.CHIME);
            float s = icons.slash(RailOffIcons.CHIME);
            check(f >= fadePrev - 1e-6 && s >= slashPrev - 1e-6, "rising only");
            check(s == 0 || f == 1, "the slash never shows before the icon is fully opaque at " + t);
            sawFade |= f > 0 && f < 1;
            fadePrev = f;
            slashPrev = s;
            run(clock, FRAME);
        }
        check(sawFade, "the fade is seen");
        near(1, icons.fade(RailOffIcons.CHIME), 0, "settled opaque");
        near(1, icons.slash(RailOffIcons.CHIME), 0, "settled slashed");
        check(!icons.active(), "no frame when settled");
        // on: the slash goes back first, then the icon fades, and nothing is left
        icons.set(RailOffIcons.CHIME, false, false);
        boolean slashGone = false;
        for (long t = 0; t <= Theme.RAIL_ICON_MS + FRAME; t += FRAME) {
            float f = icons.fade(RailOffIcons.CHIME);
            float s = icons.slash(RailOffIcons.CHIME);
            check(s == 0 || f == 1, "the fade-out waits for the slash to go at " + t);
            slashGone |= s == 0;
            run(clock, FRAME);
        }
        check(slashGone, "the slash went");
        check(!icons.visible(RailOffIcons.CHIME) && icons.slash(RailOffIcons.CHIME) == 0 && !icons.active(), "nothing left drawn");
    }

    static void room() throws Exception {
        // S176b R4: the rail keeps its room for an icon from the frame the icon is asked for until its fade has reached 0
        Clock clock = new Clock();
        RailOffIcons icons = new RailOffIcons(clock);
        eq(0, icons.showing());
        icons.set(RailOffIcons.CHIME, true, false);
        check(icons.fade(RailOffIcons.CHIME) == 0 && !icons.visible(RailOffIcons.CHIME), "the first frame has nothing drawn yet");
        eq(1 << RailOffIcons.CHIME, icons.showing());
        icons.set(RailOffIcons.VISUAL, false, true);
        eq((1 << RailOffIcons.CHIME) | (1 << RailOffIcons.VISUAL), icons.showing());
        run(clock, Theme.RAIL_ICON_MS + FRAME);
        eq((1 << RailOffIcons.CHIME) | (1 << RailOffIcons.VISUAL), icons.showing());
        // going: asked off, so the room stays until the last of the fade
        icons.set(RailOffIcons.CHIME, false, false);
        icons.set(RailOffIcons.VISUAL, false, false);
        boolean gone = false;
        for (long t = 0; t <= 2 * Theme.RAIL_ICON_MS; t += FRAME) {
            boolean faded = icons.fade(RailOffIcons.CHIME) > 0 || icons.fade(RailOffIcons.VISUAL) > 0 || icons.slash(RailOffIcons.CHIME) > 0 || icons.zzz(RailOffIcons.VISUAL) > 0;
            check(!faded || icons.showing() != 0, "the room stays while anything of it is drawn at " + t);
            gone |= icons.showing() == 0;
            run(clock, FRAME);
        }
        check(gone && icons.showing() == 0 && !icons.visible(RailOffIcons.CHIME), "the room is given back once the fade is 0");
        // hidden: a change takes its end at once, with no room kept for a motion that does not run
        icons.hide(true);
        icons.set(RailOffIcons.HUD, true, false);
        eq(1 << RailOffIcons.HUD, icons.showing());
        icons.set(RailOffIcons.HUD, false, false);
        eq(0, icons.showing());
        String view = src("RailView");
        check(view.contains("icons.showing()"), "the view asks the icons for the room");
        check(!between(view, "int push(", "/** What the drag needs").contains("icons.visible(") && !between(view, "int push(", "/** What the drag needs").contains("icons.fade("),
                "the room is the icons' own, not what is drawn");
    }

    static void reversals() throws Exception {
        // Off, then on at 25 % of the fade-in: no slash at all, the fade reverses from its opacity
        Clock clock = new Clock();
        RailOffIcons icons = new RailOffIcons(clock);
        icons.set(RailOffIcons.HUD, true, false);
        long fade = Math.round(Theme.RAIL_ICON_MS * Theme.RAIL_ICON_FADE_SHARE);
        run(clock, fade / 4);
        float before = icons.fade(RailOffIcons.HUD);
        check(before > 0 && before < 1, "mid fade");
        icons.set(RailOffIcons.HUD, false, false);
        near(before, icons.fade(RailOffIcons.HUD), 1e-6, "no jump at the reversal");
        float prev = before;
        for (int i = 0; i < 100; i++) {
            run(clock, FRAME);
            check(icons.slash(RailOffIcons.HUD) == 0, "no slash on an early reversal");
            check(icons.fade(RailOffIcons.HUD) <= prev + 1e-6, "the fade only falls");
            prev = icons.fade(RailOffIcons.HUD);
        }
        check(!icons.visible(RailOffIcons.HUD), "gone");
        // Off, then on at 60 % of the slash: the slash undraws from there, then the fade
        icons = new RailOffIcons(clock);
        icons.set(RailOffIcons.VISUAL, true, false);
        float s = 0;
        while (s < 0.6f) {
            run(clock, 4);
            s = icons.slash(RailOffIcons.VISUAL);
        }
        float at = s;
        icons.set(RailOffIcons.VISUAL, false, false);
        near(at, icons.slash(RailOffIcons.VISUAL), 1e-6, "the slash stays where it was");
        near(1, icons.fade(RailOffIcons.VISUAL), 0, "the icon stays opaque");
        float prevSlash = at;
        boolean fading = false;
        for (int i = 0; i < 200; i++) {
            run(clock, 4);
            float now = icons.slash(RailOffIcons.VISUAL);
            check(now <= prevSlash + 1e-6, "the slash only falls");
            check(prevSlash - now < 0.2f, "no jump in the slash");
            check(icons.fade(RailOffIcons.VISUAL) == 1 || now == 0, "the fade waits for the slash");
            fading |= icons.fade(RailOffIcons.VISUAL) < 1;
            prevSlash = now;
        }
        check(fading && !icons.visible(RailOffIcons.VISUAL), "then the fade-out, nothing left");
        // On, then off mid fade-out: back in from where it was, then the slash
        icons = new RailOffIcons(clock);
        icons.set(RailOffIcons.CHIME, true, false);
        run(clock, Theme.RAIL_ICON_MS + 1);
        icons.set(RailOffIcons.CHIME, false, false);
        while (icons.slash(RailOffIcons.CHIME) > 0) {
            run(clock, 4);
        }
        run(clock, 40);
        float mid = icons.fade(RailOffIcons.CHIME);
        check(mid > 0 && mid < 1, "mid fade-out");
        icons.set(RailOffIcons.CHIME, true, false);
        near(mid, icons.fade(RailOffIcons.CHIME), 1e-6, "no jump");
        run(clock, Theme.RAIL_ICON_MS + 1);
        near(1, icons.slash(RailOffIcons.CHIME), 0, "slashed in the end");
        // Five taps in 300 ms: the last wins, the per-frame step stays small, and nothing is left half done
        icons = new RailOffIcons(clock);
        float last = 0;
        float worst = 0;
        for (int i = 0; i < 5; i++) {
            icons.set(RailOffIcons.HUD, i % 2 == 0, false);
            for (int k = 0; k < 4; k++) {
                run(clock, 15);
                float f = icons.fade(RailOffIcons.HUD);
                worst = Math.max(worst, Math.abs(f - last));
                last = f;
            }
        }
        check(worst < 0.35f, "the biggest step per frame is bounded: " + worst);
        run(clock, Theme.RAIL_ICON_MS + 1);
        near(1, icons.slash(RailOffIcons.HUD), 0, "the last tap (off) wins");
        check(!icons.active(), "no half state");
    }

    static void idempotentAndIndependent() throws Exception {
        Clock clock = new Clock();
        RailOffIcons icons = new RailOffIcons(clock);
        icons.set(RailOffIcons.HUD, true, false);
        icons.set(RailOffIcons.HUD, true, false);
        run(clock, 100);
        float f = icons.fade(RailOffIcons.HUD);
        icons.set(RailOffIcons.HUD, true, false);
        near(f, icons.fade(RailOffIcons.HUD), 0, "the same value again does not restart it");
        run(clock, Theme.RAIL_ICON_MS);
        check(!icons.active(), "one motion, then no frames");
        icons.set(RailOffIcons.HUD, true, false);
        check(!icons.active(), "same value again at rest: no frame");
        // Each icon has its own motion
        icons.set(RailOffIcons.CHIME, true, false);
        run(clock, 120);
        float chime = icons.fade(RailOffIcons.CHIME);
        icons.set(RailOffIcons.HUD, false, false);
        near(chime, icons.fade(RailOffIcons.CHIME), 0, "a change of the HUD does not touch the chime");
        icons.set(RailOffIcons.VISUAL, true, false);
        near(chime, icons.fade(RailOffIcons.CHIME), 0, "nor does the Visual one");
        // Both off in one write: they move together from the same frame
        Clock c2 = new Clock();
        RailOffIcons both = new RailOffIcons(c2);
        both.set(RailOffIcons.HUD, true, false);
        both.set(RailOffIcons.CHIME, true, false);
        both.set(RailOffIcons.VISUAL, true, false);
        run(c2, 100);
        near(both.fade(RailOffIcons.HUD), both.fade(RailOffIcons.CHIME), 0, "together");
        near(both.fade(RailOffIcons.HUD), both.fade(RailOffIcons.VISUAL), 0, "together");
    }

    static void settledAndHidden() throws Exception {
        Clock clock = new Clock();
        RailOffIcons icons = new RailOffIcons(clock);
        // A drive that starts with a switch off shows it settled at once (O10)
        icons.hide(true);
        icons.set(RailOffIcons.CHIME, true, false);
        icons.hide(false);
        near(1, icons.fade(RailOffIcons.CHIME), 0, "opaque on the first frame");
        near(1, icons.slash(RailOffIcons.CHIME), 0, "slashed on the first frame");
        check(!icons.active(), "no motion at the start");
        // A change while hidden shows settled when the rail is back, and never asks for a frame (O4)
        icons.hide(true);
        icons.set(RailOffIcons.HUD, true, false);
        icons.set(RailOffIcons.CHIME, false, false);
        check(!icons.active(), "no frames while hidden");
        icons.hide(false);
        near(1, icons.slash(RailOffIcons.HUD), 0, "the HUD slash is whole");
        check(!icons.visible(RailOffIcons.CHIME) && !icons.active(), "the chime icon is gone, no replay");
        // A motion on its way when the rail goes to its tab ends where it was going (S149a O4)
        Clock mid = new Clock();
        RailOffIcons going = new RailOffIcons(mid);
        going.set(RailOffIcons.HUD, true, false);
        run(mid, 100);
        check(going.fade(RailOffIcons.HUD) < 1 && going.active(), "mid motion");
        going.hide(true);
        check(!going.active(), "nothing moves while hidden");
        near(1, going.slash(RailOffIcons.HUD), 0, "it ended where it was going");
        going.hide(false);
        near(1, going.fade(RailOffIcons.HUD), 0, "and is settled on the way back");
        // And through the view: a stored change while the tab or Hide everything is on
        String view = src("RailView");
        check(view.contains("icons.hide(on || covered)") && view.contains("icons.hide(hidden || covered)"), "the tab and Hide everything both hold the icons still");
    }

    static void snooze() throws Exception {
        Clock clock = new Clock();
        RailOffIcons icons = new RailOffIcons(clock);
        icons.set(RailOffIcons.VISUAL, false, true);
        float zPrev = 0;
        boolean saw = false;
        for (long t = 0; t <= Theme.RAIL_ICON_MS + FRAME; t += FRAME) {
            float f = icons.fade(RailOffIcons.VISUAL);
            float z = icons.zzz(RailOffIcons.VISUAL);
            check(icons.slash(RailOffIcons.VISUAL) == 0, "no slash for a snooze");
            check(z == 0 || f == 1, "the Z's rise only once the icon is opaque");
            check(z >= zPrev - 1e-6, "the Z's only rise");
            saw |= z > 0 && z < 1;
            zPrev = z;
            run(clock, FRAME);
        }
        check(saw, "one by one, not all at once");
        near(1, icons.zzz(RailOffIcons.VISUAL), 0, "all three");
        // Leaving: the Z's go first, then the icon fades
        icons.set(RailOffIcons.VISUAL, false, false);
        for (long t = 0; t <= Theme.RAIL_ICON_MS + FRAME; t += FRAME) {
            check(icons.zzz(RailOffIcons.VISUAL) == 0 || icons.fade(RailOffIcons.VISUAL) == 1, "the fade waits for the Z's at " + t);
            run(clock, FRAME);
        }
        check(!icons.visible(RailOffIcons.VISUAL) && icons.zzz(RailOffIcons.VISUAL) == 0, "all gone");
        // Off and snoozed: the slash only, never a Z
        icons.set(RailOffIcons.HUD, true, true);
        for (long t = 0; t <= Theme.RAIL_ICON_MS + FRAME; t += FRAME) {
            check(icons.zzz(RailOffIcons.HUD) == 0, "no Z's on an icon that is off");
            run(clock, FRAME);
        }
        near(1, icons.slash(RailOffIcons.HUD), 0, "slashed");
        // The snooze ends while it is off: the slash stays
        icons.set(RailOffIcons.HUD, true, false);
        run(clock, Theme.RAIL_ICON_MS);
        near(1, icons.slash(RailOffIcons.HUD), 0, "still slashed");
        near(1, icons.fade(RailOffIcons.HUD), 0, "still shown");
        // A snooze that was running when the warning was switched off: Z's out, slash in, the icon stays
        icons.set(RailOffIcons.CHIME, false, true);
        run(clock, Theme.RAIL_ICON_MS + 1);
        near(1, icons.zzz(RailOffIcons.CHIME), 0, "asleep");
        icons.set(RailOffIcons.CHIME, true, true);
        boolean crossing = false;
        for (long t = 0; t <= Theme.RAIL_ICON_MARK_MS + FRAME; t += FRAME) {
            near(1, icons.fade(RailOffIcons.CHIME), 0, "the icon stays through the change");
            crossing |= icons.zzz(RailOffIcons.CHIME) < 1 && icons.slash(RailOffIcons.CHIME) > 0;
            run(clock, FRAME);
        }
        check(crossing, "the Z's give way to the slash");
        near(0, icons.zzz(RailOffIcons.CHIME), 0, "no Z's");
        near(1, icons.slash(RailOffIcons.CHIME), 0, "slash");
        // Snooze begins and ends at once: no Z's ever drawn before the fade is full
        icons.set(RailOffIcons.VISUAL, false, true);
        run(clock, 20);
        icons.set(RailOffIcons.VISUAL, false, false);
        for (int i = 0; i < 100; i++) {
            check(icons.zzz(RailOffIcons.VISUAL) == 0, "an early end never shows a Z");
            run(clock, FRAME);
        }
    }

    interface Each {
        void at(RailLayout l, float density, float scale) throws Exception;
    }

    private static void eachLayout(Each each) throws Exception {
        for (float density : DENSITIES) {
            for (float scale : Theme.RAIL_SCALES) {
                for (int hud : new int[] {Options.OSM, Options.CAR, Options.NONE}) {
                    each.at(RailLayout.of(density, scale, true, true, hud), density, scale);
                    each.at(RailLayout.rowOf(density, scale, true, true, hud), density, scale);
                    each.at(RailLayout.rowMirrorOf(density, scale, true, false, hud), density, scale);
                }
            }
        }
    }

    /** The centre of an icon in its slot, in the head's own terms: the sign's centre along the head plus the side and distance. */
    private static float[] iconCentre(RailLayout l, int slot, int grow, float side) {
        float signAlong = l.headOffset(0, grow) + l.signOffset(grow);
        float along = signAlong + side * l.iconDistance();
        float across = l.iconAcross(slot);
        return l.isRow() ? new float[] {along, across} : new float[] {across, along};
    }

    static void band() throws Exception {
        eachLayout((l, density, scale) -> {
            check(l.band > l.iconSize, "the band is bigger than an icon");
            // O1: the band is always there, so the head is the same whatever is drawn; the toggle row is never shorter than the band, so
            // the head with the toggle before the sign has the same room as the one after it
            check(l.band <= l.chevronH + 1e-3, "band " + l.band + " fits in the toggle's row " + l.chevronH);
            // O2: outside the resting sign's ring by RAIL_ICON_GAP_DP
            float ring = SignRenderer.diameterOf(l.signBox[0]) * Theme.RING_OUTER;
            near(ring + Theme.RAIL_ICON_GAP_DP * density * scale, l.iconDistance() - l.iconSize / 2, 1e-3, "the icons clear the resting ring by RAIL_ICON_GAP_DP");
            // Three slots fit across the rail, inside its width, at a Theme gap
            float lo = l.iconAcross(0) - l.iconSize / 2;
            float hi = l.iconAcross(RailOffIcons.COUNT - 1) + l.iconSize / 2;
            float room = l.isRow() ? l.width : l.width;
            check(lo >= 0 && hi <= room, "three icons fit across: " + lo + " to " + hi + " of " + room);
            near(l.iconSize + l.iconGap, l.iconAcross(RailOffIcons.CHIME) - l.iconAcross(RailOffIcons.HUD), 1e-3, "slots one size and a gap apart");
            // The icon side and the toggle's side are opposite, and the window (settled) holds every icon and its stroke
            for (int grow : l.isRow() ? new int[] {RailLayout.RIGHT, RailLayout.LEFT} : new int[] {RailLayout.DOWN, RailLayout.UP}) {
                int side = RailLayout.iconSide(grow, false, 0);
                check(side == (RailLayout.before(grow) ? 1 : -1), "away from the toggle");
                float[] r = RailPlace.rect(l, 0, grow, 500, 400);
                for (int slot = 0; slot < RailOffIcons.COUNT; slot++) {
                    float[] c = iconCentre(l, slot, grow, side);
                    float half = l.iconSize / 2;
                    float x = r[0] + c[0];
                    float y = r[1] + c[1];
                    check(x - half >= r[0] - 1e-3 && x + half <= r[0] + r[2] + 1e-3 && y - half >= r[1] - 1e-3 && y + half <= r[1] + r[3] + 1e-3,
                            "the icon is inside the window: slot " + slot + " grow " + grow + " row " + l.isRow());
                }
                // the sign sits on the same anchor whatever the band: the window's place is from the sign
                float[] w = RailPlace.rect(l, 0, grow, 500, 400);
                near(500, w[0] + (l.isRow() ? l.headOffset(0, grow) + l.signOffset(grow) : l.signCx[0]), 1e-3, "sign x");
                near(400, w[1] + (l.isRow() ? l.signCy[0] : l.headOffset(0, grow) + l.signOffset(grow)), 1e-3, "sign y");
            }
            // Row 57 at every open state: the window of a list that is open still holds the band
            for (int grow : l.isRow() ? new int[] {RailLayout.RIGHT, RailLayout.LEFT} : new int[] {RailLayout.DOWN, RailLayout.UP}) {
                for (float p : new float[] {0f, 0.4f, 1f}) {
                    float[] r = RailPlace.rect(l, p, grow, 500, 400);
                    float[] c = iconCentre(l, 0, grow, RailLayout.iconSide(grow, false, 0));
                    float x = r[0] + c[0] - l.headOffset(0, grow) + l.headOffset(p, grow);
                    float y = r[1] + c[1] - l.headOffset(0, grow) + l.headOffset(p, grow);
                    float along = l.isRow() ? x : y;
                    float start = l.isRow() ? r[0] : r[1];
                    float len = l.isRow() ? r[2] : r[3];
                    check(along - l.iconSize / 2 >= start - 1e-3 && along + l.iconSize / 2 <= start + len + 1e-3, "inside at p " + p);
                }
            }
            // The head holds the band whichever way the toggle is: the same length, and the touch ids of the band answer nothing
            float lead = l.isRow() ? l.hit(0, 0, 0, l.isRow() ? RailLayout.RIGHT : RailLayout.DOWN) : l.hit(0, 0, 0, RailLayout.DOWN);
            check(lead == RailLayout.NONE, "a touch in the band is nobody's button");
        });
        // The head is whole at the very edge, in either direction: the band takes no more than the toggle's row (rows 53, 54)
        RailLayout l = RailLayout.of(1.5f, Theme.RAIL_SCALES[Theme.RAIL_SCALES.length - 1], true, true, Options.OSM);
        float[] down = RailPlace.rect(l, 0, RailLayout.DOWN, 500, 700);
        float[] up = RailPlace.rect(l, 0, RailLayout.UP, 500, 700);
        check(up[1] + up[3] <= down[1] + down[3] + 1e-3, "the head that opens up ends no lower than the one that opens down");
    }

    static void circling() throws Exception {
        eachLayout((l, density, scale) -> {
            int after = l.isRow() ? RailLayout.RIGHT : RailLayout.DOWN;
            for (int side : new int[] {1, -1}) {
                float prevFade = -1;
                for (float u = 0; u <= 1.0001f; u += 0.02f) {
                    int iconSide = RailLayout.iconSide(after, true, u);
                    float fade = RailLayout.iconTurnFade(true, u);
                    check((u * 2 < 1) == (iconSide == -1), "the side flips half way");
                    check(prevFade < 0 || Math.abs(fade - prevFade) < 0.1f, "fades smoothly");
                    prevFade = fade;
                    if (fade < 0.05f) {
                        continue;
                    }
                    // The toggle on its arc (head laid out with the toggle after the sign: the icons use the same sign centre)
                    float[] v = l.arcAt(u, side);
                    float half = l.chevronH / 2;
                    float tAlong = v[0];
                    float tAcross = v[1];
                    for (int slot = 0; slot < RailOffIcons.COUNT; slot++) {
                        float iAlong = iconSide * l.iconDistance();
                        float iAcross = l.iconAcross(slot) - l.signAcross();
                        boolean overlap = Math.abs(tAlong - iAlong) < half + l.iconSize / 2 && Math.abs(tAcross - iAcross) < half + l.iconSize / 2;
                        check(!overlap, "the icon is under the toggle at u " + u + " slot " + slot + " row " + l.isRow());
                    }
                }
            }
            near(1, RailLayout.iconTurnFade(true, 0), 0, "full at the start");
            near(1, RailLayout.iconTurnFade(true, 1), 0, "full at the end");
            near(0, RailLayout.iconTurnFade(true, 0.5f), 1e-6, "none half way");
            near(1, RailLayout.iconTurnFade(false, 0.3f), 0, "no turn, no change");
        });
    }

    static void buttons() throws Exception {
        RailLayout l = RailLayout.of(1.5f, true, true, Options.OSM);
        check(l.button.length == RailLayout.BTN_SETTINGS + 1, "one box per button");
        int[] hits = {RailLayout.HUD, RailLayout.CHIME, RailLayout.VISUAL, RailLayout.SETTINGS};
        int[] order = {RailLayout.BTN_HUD, RailLayout.BTN_CHIME, RailLayout.BTN_VISUAL, RailLayout.BTN_SETTINGS};
        for (int i = 0; i < order.length; i++) {
            check(order[i] == i, "the order is HUD, Chime, Visual, Settings");
            float[] b = l.button[i];
            check(l.hit((b[0] + b[2]) / 2, (b[1] + b[3]) / 2) == hits[i], "button " + i + " answers its id");
            for (int k = 0; k < i; k++) {
                check(hits[k] != hits[i], "ids differ");
            }
        }
        check(RailLayout.VISUAL != RailLayout.CHEVRON && RailLayout.VISUAL != RailLayout.NONE, "not the toggle's id");
        // O3: max(touch minimum, share of today's height at the step); never below 56 dp at the screen's density
        for (float density : DENSITIES) {
            for (float scale : Theme.RAIL_SCALES) {
                float h = RailLayout.buttonHeight(density, scale);
                float expect = Math.max(Theme.TOUCH_MIN_DP * density, Theme.BUTTON_HEIGHT_DP * 0.85f * density * scale);
                near(expect, h, 1e-3, "height at " + density + " x " + scale);
                check(h >= 56 * density - 1e-3, "never below 56 dp");
                check(h <= Theme.BUTTON_HEIGHT_DP * density * scale + 1e-3 || scale < 0.8f + 1e-6, "shorter than before where the floor allows");
                RailLayout x = RailLayout.of(density, scale, true, true, Options.OSM);
                near(h, x.button[0][3] - x.button[0][1], 1e-3, "the layout uses it");
                RailLayout row = RailLayout.rowOf(density, scale, true, true, Options.OSM);
                near(h, row.button[0][3] - row.button[0][1], 1e-3, "and so does the row");
            }
        }
        near(0.85, Theme.RAIL_BUTTON_HEIGHT_SHARE, 1e-6, "one token, 85 %");
        String view = src("RailView");
        // quick-hub Q4: the one drawing of a list button is RailButtons.tile
        check(src("RailButtons").contains("RailLayout.buttonContent(box, screenDensity, scale, word)"), "the icon and the word sit by the box's own height (RL2)");
        check(l.hit((l.quick[0] + l.quick[2]) / 2, (l.quick[1] + l.quick[3]) / 2) == RailLayout.QUICK && RailLayout.QUICK != RailLayout.SETTINGS, "the Quick tile answers its own id");
        check(view.contains("RailLayout.BTN_VISUAL, state.visualOff, radius)"), "the Visual button says its state by the slash");
    }

    static void offLine() throws Exception {
        RailState s = new RailState();
        s.snoozing = true;
        s.paused = true;
        check("Off: snoozed".equals(s.offLine()), "a snooze says snoozed, not visual: " + s.offLine());
        s = new RailState();
        s.visualOff = true;
        s.paused = true;
        check("Off: visual".equals(s.offLine()), "the switch says visual: " + s.offLine());
        s = new RailState();
        s.visualOff = true;
        s.snoozing = true;
        s.chimeOn = false;
        s.hudOn = false;
        check("Off: chime, visual, HUD".equals(s.offLine()), "everything off, the snooze not named twice: " + s.offLine());
        check("".equals(new RailState().offLine()), "nothing off, nothing said");
    }

    /** The Settings icon as it was drawn before the shared drawing: whole pixels, integer division. */
    private static float[][] oldVisual(int size, int stroke) {
        int u = size / Theme.ICON_GRID;
        int m = size / 2;
        int lo = stroke;
        int hi = size - stroke;
        int round = u * 3;
        return new float[][] {{NavGlyph.BOX, lo, u * 3, hi, size - u * 3, round}, {NavGlyph.RING, m, m, u * 2, 0, 0}};
    }

    /** Marks the pixels a stroke of this width passes: every pixel whose centre is within half the stroke of the outline. */
    private static boolean[][] raster(float[][] shapes, int size, float stroke) {
        boolean[][] px = new boolean[size][size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float cx = x + 0.5f;
                float cy = y + 0.5f;
                for (float[] s : shapes) {
                    float d;
                    if (s[0] == NavGlyph.RING) {
                        d = (float) Math.abs(Math.hypot(cx - s[1], cy - s[2]) - s[3]);
                    } else {
                        d = boxDistance(cx, cy, s);
                    }
                    if (d <= stroke / 2) {
                        px[y][x] = true;
                    }
                }
            }
        }
        return px;
    }

    private static float boxDistance(float x, float y, float[] b) {
        float r = b[5];
        float left = b[1];
        float top = b[2];
        float right = b[3];
        float bottom = b[4];
        float qx = Math.abs(x - (left + right) / 2) - ((right - left) / 2 - r);
        float qy = Math.abs(y - (top + bottom) / 2) - ((bottom - top) / 2 - r);
        float outside = (float) Math.hypot(Math.max(qx, 0), Math.max(qy, 0));
        float inside = Math.min(Math.max(qx, qy), 0);
        return Math.abs(outside + inside - r);
    }

    static void glyphPixels() throws Exception {
        for (int size = 16; size <= 96; size++) {
            for (int stroke = 1; stroke <= 3; stroke++) {
                int u = size / Theme.ICON_GRID;
                float[][] now = NavGlyph.visual(size, u, size / 2, stroke);
                float[][] was = oldVisual(size, stroke);
                for (int i = 0; i < was.length; i++) {
                    check(java.util.Arrays.equals(was[i], now[i]), "the Settings icon's shapes are the same at " + size + " / " + stroke);
                }
                boolean[][] a = raster(was, size, stroke);
                boolean[][] b = raster(now, size, stroke);
                for (int y = 0; y < size; y++) {
                    check(java.util.Arrays.equals(a[y], b[y]), "the Settings icon's pixels are the same at " + size + " row " + y);
                }
            }
        }
        // The rail's icon is on exact fractions, so the box and the ring keep their proportions at a size that is not a multiple of the grid
        for (float size : new float[] {20f, 27f, 31.5f, 36f, 41f}) {
            float[][] v = NavGlyph.visual(size, size / Theme.ICON_GRID, size / 2, 1);
            near(size / Theme.ICON_GRID * 2, v[1][3], 1e-5, "the ring is a sixth of the side across, exactly");
            near(size / 2, v[1][1], 1e-5, "centred");
            near(size - v[0][2], v[0][4], 1e-4, "the box is centred up and down at " + size);
        }
        // The integer grid squeezes it: a plant that would pass whole pixels to the rail is seen as an off-centre or wrong-sized ring
        float[][] squeezed = NavGlyph.visual(41, 41 / Theme.ICON_GRID, 41 / 2, 1);
        check(Math.abs(squeezed[1][3] - 41f / Theme.ICON_GRID * 2) > 0.1f, "(the plant: whole pixels at 41 differ from the exact ring)");
        String icons = src("Icons");
        check(icons.contains("NavGlyph.visual(size, size / Theme.ICON_GRID, size / 2, line)"), "the rail passes exact fractions");
        // merge ui-0110: Settings splits the look page into Sign, Edge and Colours (S124c), each with its own menu icon; only the rail keeps the Visual glyph
        check(!src("NavIcon").contains("NavGlyph.visual") && src("NavIcon").contains("SettingsPages.SIGN"), "the Settings menu draws the look pages' own icons");
    }

    static void wiring() throws Exception {
        String service = src("DriveService");
        check(service.contains("state.visualOff = QuickItems.visualOff(prefs, session);"), "the icon and button read the one visual-off predicate (session or stored switch), not the engine (false in a snooze)");
        check(service.contains("state.snoozing = session.snoozing();"), "the snooze reaches the rail");
        check(service.length() - service.replace("view.setCovered(!railUp());", "").length() == 2 * "view.setCovered(!railUp());".length(), "Hide everything holds the icons still, at the start and at every refresh");
        check(service.contains("view.startIcons(!prefs.hudOn(), !prefs.chimeOn(), QuickItems.visualOff(prefs, session), session.snoozing());"),
                "a drive starts from the stored switches: settled, no motion (O10)");
        check(service.contains("quick.visualTap();"), "a rail tap goes through the Quick control");
        String quick = src("QuickControl");
        check(quick.contains("model.tap(QuickItems.Item.VISUAL, 0, false);"), "the same item, so the same engine and panel, with no Undo pill (S161d)");
        String view = src("RailView");
        check(view.contains("icons.active()"), "frames run while an icon moves");
        check(view.contains("host.visual();"), "the Visual button acts");
        check(view.contains("offIcons(c, l, turn, head + l.signOffset(grow));"), "drawn inside each style, so they crossfade with it");
        check(view.contains("icons.set(RailOffIcons.HUD, !state.hudOn, state.snoozing);"), "HUD off is the stored switch (O13)");
        check(view.contains("icons.set(RailOffIcons.VISUAL, state.visualOff, state.snoozing);"), "Visual off is the session switch");
        check(Settings.defaults().chimeOn, "chime is on by default");
        check(!view.contains("onTouchEvent") || !view.substring(view.indexOf("onTouchEvent")).contains("RailOffIcons"), "an icon is not a button (O8)");
        // No animation outside Anim, one stroke for all three icons
        check(!src("RailOffIcons").contains("android.") && !src("RailOffIcons").contains("Handler"), "the model is plain Java over Anim");
        String icons = src("Icons");
        check(icons.indexOf("setStrokeWidth", icons.indexOf("void off(")) > 0 && icons.contains("float line = Theme.ICON_STROKE * unit;"), "one stroke for all three");
        check(Theme.RAIL_ICON_MS > 0 && Theme.RAIL_ICON_MARK_MS > 0 && Theme.Timing.RAIL_ICON.ms == Theme.RAIL_ICON_MS, "timings are Theme tokens through Anim");
    }
}
