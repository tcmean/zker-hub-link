package com.zkerhub.link.app;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain-JVM tests for the default mark on every slider (ui-audit U23). The mark's place is a pure function ({@link Slider#defaultX}); that every slider
 * is built with a default, that the mark is drawn under the thumb and that a dependent default is read each time are source pins, each run on the real
 * source and again on a planted fault, which must fail it.
 */
public final class SliderDefaultTests {
    private static SourcePins pins;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    /** One slider site: the class, the text that opens it, whether its Apply comes after its Value, and the default that must follow. */
    private static final class Site {
        final String cls;
        final String anchor;
        final boolean apply;
        final String dflt;

        Site(String cls, String anchor, boolean apply, String dflt) {
            this.cls = cls;
            this.anchor = SourcePins.squash(anchor);
            this.apply = apply;
            this.dflt = SourcePins.squash(dflt);
        }
    }

    private static final String SETTINGS = "SettingsActivity";
    private static final String ARROW_W = "Widgets.fixed(Theme.SIGNAL_ARROW_DEFAULT_W)";
    private static final String ARROW_H = "Widgets.fixed(Theme.SIGNAL_ARROW_DEFAULT_H)";
    private static final String SIGNAL_LEN = "new Widgets.Value() { @Override public long get() { return SignalLook.look(m()) == SignalLook.SWEEP ? "
            + "Theme.SIGNAL_SWEEP_LEN_DEF : Theme.SIGNAL_LEN_DEF; } }";
    private static final String INSET = "Widgets.fixed(new int[] {Theme.HUD_INSET_LEFT, Theme.HUD_INSET_TOP, Theme.HUD_INSET_RIGHT, Theme.HUD_INSET_BOTTOM}[side])";

    /** Every slider of the app's own screens and where its default comes from (the same source its reset or its decoder uses). */
    private static final Site[] SITES = {
        new Site(SETTINGS, "widgets.slider(\"Double blink speed\"", false, "Widgets.fixed(Theme.DBL_SPEED_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Snooze length\"", false, "Widgets.fixed(Settings.defaults().snoozeMin)"),
        new Site(SETTINGS, "widgets.spec(\"Length\", SettingsCodec.CHIME_LENGTH", false, "Widgets.fixed(Settings.defaults().chimeLengthMs)"),
        new Site(SETTINGS, "widgets.spec(\"Gap\", SettingsCodec.CHIME_GAP,", false, "Widgets.fixed(Settings.defaults().chimeGapMs)"),
        new Site(SETTINGS, "widgets.spec(\"Volume\", SettingsCodec.VOLUME,", false, "Widgets.fixed(Settings.defaults().volume)"),
        new Site(SETTINGS, "widgets.spec(\"Start\", SettingsCodec.RISING_START", false, "Widgets.fixed(Settings.defaults().risingStart)"),
        new Site(SETTINGS, "widgets.spec(\"Max\", SettingsCodec.RISING_MAX", false, "Widgets.fixed(Settings.defaults().risingMax)"),
        new Site(SETTINGS, "widgets.spec(\"Full at +\", SettingsCodec.RISING_AT", false, "Widgets.fixed(Settings.defaults().risingAt)"),
        new Site(SETTINGS, "return widgets.slider(\"Gap between repeats\", \"\", key, Theme.CHIME_GAP_MIN", false, "Widgets.fixed(all ? GearTones.defaults().gapAllMs : GearTones.defaults().gapMs[g])"),
        new Site(SETTINGS, "widgets.slider(\"Volume\", \"\", SettingsCodec.GEAR_VOLUME", false, "Widgets.fixed(GearTones.defaults().volume)"),
        new Site(SETTINGS, "widgets.slider(\"Settle time\"", false, "Widgets.fixed(GearTones.defaults().settleMs)"),
        new Site(SETTINGS, "widgets.slider(\"Rail background\"", false, "Widgets.fixed(Options.defaults().opacity)"),
        new Site(SETTINGS, "widgets.slider(\"Segments per side\"", false, "Widgets.fixed(Theme.POWER_SEGMENTS)"),
        new Site(SETTINGS, "widgets.slider(\"Regen length\"", false, "Widgets.fixed(Theme.POWER_REGEN_ON_PCT)"),
        new Site(SETTINGS, "widgets.slider(\"Track opacity\"", false, "Widgets.fixed(Theme.POWER_TRACK_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Full bar at\"", false, "Widgets.fixed(Theme.POWER_FULL_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Full regen at\"", false, "Widgets.fixed(Theme.POWER_BRAKE_FULL)"),
        new Site(SETTINGS, "widgets.slider(\"Full at\"", false, "Widgets.fixed(Theme.POWER_REGEN_AFULL_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Lift point\"", false, "Widgets.fixed(Theme.POWER_REGEN_LIFT_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Estimate smoothing\"", false, "Widgets.fixed(Theme.POWER_REGEN_TAU_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Car mass\"", false, "Widgets.fixed(Theme.POWER_REGEN_MASS_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Regen max\"", false, "Widgets.fixed(Theme.POWER_REGEN_KW_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Rising glow strength\"", false, "Widgets.fixed(Theme.POWER_RISE_STR_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Length on the screen\"", false, "Widgets.fixed(Theme.POWER_LEN_DP_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Thickness on the screen\"", false, "Widgets.fixed(Theme.POWER_THICK_DP_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Visibility on the screen\"", false, "Widgets.fixed(Theme.POWER_VIS_SCREEN_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Opacity on the screen\"", false, "Widgets.fixed(Theme.ITEM_OPACITY_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Opacity on the HUD\"", false, "Widgets.fixed(Theme.ITEM_OPACITY_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Meter size on the screen\"", false, "Widgets.fixed(Theme.POWER_METER_SIZE_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Length on the HUD\"", false, "Widgets.fixed(Theme.POWER_HUD_LEN_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Thickness on the HUD\"", false, "Widgets.fixed(Theme.POWER_HUD_THICK_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Meter size on the HUD\"", false, "Widgets.fixed(Theme.POWER_METER_HUD_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Visibility on the HUD\"", false, "Widgets.fixed(Theme.POWER_VIS_HUD_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Edge thickness\"", false, "Widgets.fixed(Theme.POWER_EDGE_THICK_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Edge length\"", false, "Widgets.fixed(Theme.POWER_EDGE_LEN_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Edge position\"", false, "Widgets.fixed(Theme.POWER_EDGE_POS_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Glow strength\", \"Brightness of the glow\"", false, "Widgets.fixed(Theme.POWER_EDGE_STR_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Glow strength\", \"100 % is the standard glow\"", false, "Widgets.fixed(Theme.POWER_GLOW_DEFAULT)"),
        new Site(SETTINGS, "widgets.slider(\"Glow reach\"", false, "Widgets.fixed(Theme.POWER_EDGE_REACH_DEFAULT)"),
        new Site(SETTINGS, "widgets.sliderBare(\"Preview length\"", true, "Widgets.fixed(Theme.PREVIEW_LEN_DEFAULT_S)"),
        new Site("HudPage", "widgets.slider(\"Opacity\"", false, "Widgets.fixed(Theme.ITEM_OPACITY_DEFAULT)"),
        new Site("TurnSignalsPage", "widgets.slider(\"Opacity\"", false, "Widgets.fixed(Theme.ITEM_OPACITY_DEFAULT)"),
        new Site("VisualPage", "widgets.sliderOf(\"Opacity\"", true, "Widgets.fixed(Theme.ITEM_OPACITY_DEFAULT)"),
        new Site("HudPage", "widgets.sliderOf(\"Size\"", true, "Widgets.fixed(Theme.HUD_DEFAULT_SIZE)"),
        new Site("HudPage", "specs[i] = new Widgets.Spec(", true, INSET),
        new Site("TurnSignalsPage", "widgets.slider(\"Strength\"", false, "Widgets.fixed(Theme.SIGNAL_STRENGTH_DEF)"),
        new Site("TurnSignalsPage", "widgets.slider(\"Reach\"", false, "Widgets.fixed(Theme.SIGNAL_REACH_DEF)"),
        new Site("TurnSignalsPage", "widgets.slider(\"Band thickness\"", false, "Widgets.fixed(Theme.SIGNAL_BAND_DEF)"),
        new Site("TurnSignalsPage", "widgets.sliderOf(\"Arrow width\"", true, ARROW_W),
        new Site("TurnSignalsPage", "widgets.sliderOf(\"Arrow height\"", true, ARROW_H),
        new Site("TurnSignalsPage", "widgets.slider(\"Length\", \"Of the edge\"", false, SIGNAL_LEN),
        new Site("BsmPage", "widgets.slider(\"Bar thickness\"", false, "Widgets.fixed(Theme.BSM_THICK_DEF)"),
        new Site("BsmPage", "widgets.slider(\"Glow strength\"", false, "Widgets.fixed(Theme.BSM_STRENGTH_DEF)"),
        new Site("BsmPage", "widgets.slider(\"Glow reach\"", false, "Widgets.fixed(Theme.BSM_REACH_DEF)"),
        new Site("BsmPage", "widgets.slider(\"Length\", \"Of the edge\"", false, "Widgets.fixed(Theme.BSM_LEN_DEF)"),
        new Site("BsmPage", "widgets.slider(\"Opacity\"", false, "Widgets.fixed(Theme.ITEM_OPACITY_DEFAULT)"),
        new Site("BsmPage", "widgets.slider(\"Pulse cycle\"", false, "Widgets.fixed(Theme.BSM_PULSE_PERIOD_MS)"),
        new Site("BsmPage", "widgets.slider(\"Blink timing\"", false, "Widgets.fixed(Theme.BSM_BLINK_HALF_MS)"),
        new Site("VisualPage", "widgets.sliderOf(\"Sign grows to\"", true, "Widgets.fixed(WarningLook.DEFAULT.signPct)"),
        new Site("VisualPage", "widgets.sliderOf(\"Number grows to\"", true, "Widgets.fixed(WarningLook.DEFAULT.numberPct)"),
        new Site("VisualPage", "widgets.sliderOf(\"Glow strength\"", true, "Widgets.fixed(Theme.GLOW_STRENGTH_DEFAULT)"),
        new Site("VisualPage", "widgets.sliderOf(\"Strength\", \"Depth", true, "Widgets.fixed(WarningLook.DEFAULT.strength)"),
        new Site("WizardPage", "widgets.sliderOf(\"Glow strength\"", true, "Widgets.fixed(Theme.GLOW_STRENGTH_DEFAULT)"),
        new Site("WizardPage", "widgets.sliderOf(\"Edge strength\"", true, "Widgets.fixed(WarningLook.DEFAULT.strength)"),
        new Site("WizardPage", "widgets.slider(\"Length of each chime\"", false, "Widgets.fixed(Settings.defaults().chimeLengthMs)"),
        new Site("WizardPage", "widgets.slider(\"Gap between chimes\"", false, "Widgets.fixed(Settings.defaults().chimeGapMs)"),
        new Site("WizardPage", "widgets.slider(\"Volume\", \"\", SettingsCodec.VOLUME", false, "Widgets.fixed(Settings.defaults().volume)"),
        new Site("WizardPage", "widgets.slider(\"Start\"", false, "Widgets.fixed(Settings.defaults().risingStart)"),
        new Site("WizardPage", "widgets.slider(\"Max\"", false, "Widgets.fixed(Settings.defaults().risingMax)"),
        new Site("WizardPage", "widgets.slider(\"Full at +\"", false, "Widgets.fixed(Settings.defaults().risingAt)"),
    };
    private static final String[] CLASSES = {SETTINGS, "HudPage", "TurnSignalsPage", "BsmPage", "VisualPage", "WizardPage"};
    private static final String[] CALLS = {"widgets.slider(", "widgets.sliderOf(", "widgets.spec(", "widgets.sliderBare(", "newWidgets.Spec("};

    public static void main(String[] args) throws Exception {
        runAll(java.nio.file.Paths.get(args[0]));
    }

    public static void runAll(Path probe) throws Exception {
        pins = new SourcePins(probe);
        passed = 0;
        failures.clear();
        run("U23 the mark sits at value-to-x of the default: at the ends, the middle, a default outside the range, never at the minimum for another default", SliderDefaultTests::geometry);
        run("U23 every slider site is listed and carries its default, from the source its reset or decoder uses; no unlisted site", SliderDefaultTests::everySite);
        run("U23 a plant: a site without its default, an unlisted site and a changed default source are caught", SliderDefaultTests::sitePlants);
        run("U23 the Slider is built with the default, newSlider and Parts pass it, and a Spec cannot be made without one", SliderDefaultTests::wiring);
        run("U23 the mark is drawn once, before the thumb (hidden only under it), at the live default, in Theme size and the muted ink", SliderDefaultTests::drawing);
        run("U23 a plant: a mark at the minimum, a mark drawn over the thumb and a default read once are caught", SliderDefaultTests::drawPlants);
        run("U23 a default that depends on another setting follows it: the arrows follow the HUD size, the Length follows the look", SliderDefaultTests::dependent);
        run("CP50 the HUD defaults: each item's Reset position readout, from an empty store, is the owner's table for the three modes", SliderDefaultTests::hudDefaults);
        run("U23 the position pad: a target's home is the place its Reset position makes, for the sign, an arrow, a band, the power bar and the floating bar", SliderDefaultTests::padHome);
        run("U23 the pad's two sliders draw the mark at the target's home, under the thumb, in the Theme size and ink, at true size (not scaled by the Settings UI size); the target must give a home", SliderDefaultTests::padMark);
        run("U23 a plant: no mark on the pad, a mark at the current value, a mark over the thumb, a pad given the place and not the home, a home that is the place", SliderDefaultTests::padPlants);
        run("U23 the mark's size is in Theme and scales through Ui.dpk (the Settings UI size)", SliderDefaultTests::theme);
        run("U24 the default mark has its own colour (accent-tinted, both themes, 3:1), drawn so on the slider and the pad", SliderDefaultTests::markColour);
        run("U24 a plant: a mark in the tick colour on the slider or on the pad is caught", SliderDefaultTests::markColourPlants);
        run("U24 the thumb is about the default mark's size and the touch row stays 48 dp", SliderDefaultTests::thumbSize);
        run("U24b the value line is the value and, under it, Default N in the slider's own format", SliderDefaultTests::valueLine);
        run("U24 both places the value line is set use it", SliderDefaultTests::valueLineWiring);
        run("U24 a plant: a plain value on a drag or a refresh, a one-line readout and an ink-coloured default are caught", SliderDefaultTests::valueLinePlants);
        run("U24b the thumb is drawn at its Theme size, the mark has an ink outline, the pad and Preview length show their default", SliderDefaultTests::drawnSizeTest);
        run("U24b a plant: a floored thumb, no outline, a pad without its default, a default from the current place and a Preview length without it are caught", SliderDefaultTests::drawnSizePlants);
        run("U24c every slider card and both pad readouts fit the widest value and default line in one line each, at S, M, M+, L, XL, text 1.0 and 1.3", SliderDefaultTests::readoutFit);
        run("U24c the card's value column and the pad's Down cell are sized from them, and both spans start after the value", SliderDefaultTests::readoutWiringTest);
        run("U24c a plant: a span from index 0, a fixed column, a column that ignores the default and a fixed pad cell are caught", SliderDefaultTests::readoutPlants);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " slider-default cases failed: " + failures);
        }
        System.out.println("slider-default: " + passed + " passed");
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   slider-default " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL slider-default " + name + ": " + t);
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

    /** A check that must fail: {@code body} throws an AssertionError. */
    private static void caught(String plant, Body body) throws Exception {
        try {
            body.run();
        } catch (AssertionError expected) {
            return;
        }
        throw new AssertionError("the plant '" + plant + "' was not caught");
    }

    /* ------------------------------------------------------------------ pure */

    static void geometry() {
        float from = 22f;
        float to = 622f;
        eq(from, Slider.defaultX(0, 0, 100, from, to));
        eq(to, Slider.defaultX(100, 0, 100, from, to));
        eq(322f, Slider.defaultX(50, 0, 100, from, to));
        eq(22f + 600f * 0.45f, Slider.defaultX(45, 0, 100, from, to));
        eq(22f + 600f * 0.1f, Slider.defaultX(15, 5, 105, from, to));
        // a default outside the range is held to the end, never off the track
        eq(to, Slider.defaultX(500, 0, 100, from, to));
        eq(from, Slider.defaultX(-5, 0, 100, from, to));
        // a different default is a different place, and the same place as the thumb at that value
        check(Slider.defaultX(45, 10, 100, from, to) != Slider.defaultX(10, 10, 100, from, to), "the default is not the minimum's place");
        eq(Slider.defaultX(45, 10, 100, from, to), from + (to - from) * SliderGesture.fraction(45, 10, 100));
        // a default that moves: the mark moves with it
        long[] now = {20};
        float a = Slider.defaultX(now[0], 0, 100, from, to);
        now[0] = 70;
        check(Slider.defaultX(now[0], 0, 100, from, to) > a, "a later default is a later place");
    }

    /* ----------------------------------------------------------------- sites */

    /** The text after the slider's Value (and its Apply), where its default must stand. */
    private static String defaultAt(String flat, Site s) {
        int a = flat.indexOf(s.anchor);
        check(a >= 0, s.cls + ": " + s.anchor + " is not in the source");
        check(flat.indexOf(s.anchor, a + 1) < 0, s.cls + ": " + s.anchor + " is there twice");
        int at = flat.indexOf("newWidgets.Value(){", a);
        at = close(flat, flat.indexOf('{', at));
        if (s.apply) {
            at = close(flat, flat.indexOf('{', flat.indexOf("newWidgets.Apply(){", at)));
        }
        return flat.substring(at + 1);
    }

    private static int close(String s, int open) {
        int depth = 0;
        for (int i = open; i < s.length(); i++) {
            depth += s.charAt(i) == '{' ? 1 : s.charAt(i) == '}' ? -1 : 0;
            if (depth == 0) {
                return i;
            }
        }
        throw new AssertionError("a block never closes");
    }

    private static void sites(Map<String, String> flats) {
        for (Site s : SITES) {
            String rest = defaultAt(flats.get(s.cls), s);
            // a bare slider's default is its last argument, the others' comes before the Format
            String want = s.anchor.contains("sliderBare") ? "," + s.dflt + ")" : "," + s.dflt + ",";
            check(rest.startsWith(want), s.cls + ": " + s.anchor + " does not carry " + s.dflt + " but " + rest.substring(0, Math.min(90, rest.length())));
        }
        int found = 0;
        for (String cls : CLASSES) {
            for (String call : CALLS) {
                found += SourcePins.count(flats.get(cls), call);
            }
        }
        eq(SITES.length, found);
    }

    private static Map<String, String> flats() throws Exception {
        Map<String, String> m = new HashMap<>();
        for (String cls : CLASSES) {
            m.put(cls, pins.flat(cls));
        }
        return m;
    }

    static void everySite() throws Exception {
        eq(70, SITES.length);
        sites(flats());
    }

    static void sitePlants() throws Exception {
        final Map<String, String> real = flats();
        caught("a site without its default", () -> {
            Map<String, String> m = new HashMap<>(real);
            String at = SourcePins.squash("Widgets.fixed(Settings.defaults().snoozeMin),");
            check(m.get(SETTINGS).contains(at), "the plant's place exists");
            m.put(SETTINGS, m.get(SETTINGS).replace(at, ""));
            sites(m);
        });
        caught("an unlisted slider", () -> {
            Map<String, String> m = new HashMap<>(real);
            m.put("VisualPage", m.get("VisualPage") + "widgets.slider(\"New\",\"\",KEY,0,1,1,value,fmt);");
            sites(m);
        });
        caught("a default taken from another source", () -> {
            Map<String, String> m = new HashMap<>(real);
            m.put("WizardPage", m.get("WizardPage").replace("Widgets.fixed(Settings.defaults().risingMax)", "Widgets.fixed(Settings.defaults().risingStart)"));
            sites(m);
        });
        caught("a dependent default made constant", () -> {
            Map<String, String> m = new HashMap<>(real);
            m.put("TurnSignalsPage", m.get("TurnSignalsPage").replace(SourcePins.squash(SIGNAL_LEN), "Widgets.fixed(0)"));
            sites(m);
        });
    }

    /* ------------------------------------------------------------ the widget */

    private static void wiringPins(String slider, String widgets) {
        check(SourcePins.count(slider, "Slider(Contextcontext,longmin,longmax,longstep,Widgets.Valuedflt,finalListenerlistener){super(context);this.dflt=dflt;") == 1,
                "the Slider takes its default and keeps it");
        check(widgets.contains("SlidernewSlider(longmin,longmax,longstep,Valuedflt,Slider.Listenerlistener){returnnewSlider(context,min,max,step,dflt,listener);}"),
                "newSlider passes the default to the one Slider constructor");
        check(widgets.contains("track=newSlider(sp.min,sp.max,sp.step,sp.dflt,newSlider.Listener(){"),
                "Parts builds its track with the Spec's default");
        check(widgets.contains("Spec(Stringlabel,longmin,longmax,longstep,Valuecurrent,String[]keys,Applyapply,Valuedflt,Formatformat){this(label,min,max,step,current,keys,apply,dflt,format,null);}"),
                "a Spec has no constructor without a default");
        eq(1, SourcePins.count(widgets, "newSlider(context,"));
    }

    static void wiring() throws Exception {
        final String slider = pins.flat("Slider");
        final String widgets = pins.flat("Widgets");
        wiringPins(slider, widgets);
        caught("a Slider built without a default", () -> wiringPins(slider.replace("Widgets.Valuedflt,", ""), widgets));
        caught("a newSlider that drops the default", () -> wiringPins(slider, widgets.replace("min,max,step,dflt,listener", "min,max,step,null,listener")));
    }

    /* ---------------------------------------------------------------- drawing */

    private static void drawPins(String slider) {
        String mark = "defaultMark(c,defaultX(dflt.get(),min,max,from,to),mid);";
        String thumb = "c.drawCircle(at,mid,face,paint);";
        eq(1, SourcePins.count(slider, mark));
        eq(1, SourcePins.count(slider, thumb));
        check(slider.indexOf(mark) < slider.indexOf(thumb), "the mark is drawn before the thumb, so only the thumb covers it");
        // the default is asked on every draw, in onDraw itself: not copied into a field when the Slider is built
        check(!slider.contains("this.dflt=dflt.get()") && !slider.contains("finallongdflt"), "the default is read live");
        eq(1, SourcePins.count(slider, "dflt.get()"));
        int open = slider.indexOf("privatevoiddefaultMark(Canvasc,floatx,floatmid){");
        check(open > 0, "defaultMark is there");
        String body = slider.substring(open, slider.indexOf("}", slider.indexOf("c.drawRect(rect,paint);", open)) + 1);
        check(body.contains("Ui.dpk(context,Theme.SLIDER_DEFAULT_W_DP)") && body.contains("Ui.dpk(context,Theme.SLIDER_DEFAULT_H_DP)"), "the mark's size is Theme, scaled by the UI size");
        check(body.contains("paint.setColor(Theme.sliderDefault);"), "the mark has its own colour token, with a day and a night value (U24)");
        check(body.contains("rect.set(x-w/2,mid-h/2,x+w/2,mid+h/2);"), "the mark is centred on the default and across the track");
        check(slider.contains("returnfrom+(to-from)*SliderGesture.fraction(dflt,min,max);"), "the place is value-to-x, as the thumb's");
    }

    static void drawing() throws Exception {
        drawPins(pins.flat("Slider"));
    }

    static void drawPlants() throws Exception {
        final String real = pins.flat("Slider");
        final String mark = "defaultMark(c,defaultX(dflt.get(),min,max,from,to),mid);";
        final String thumb = "c.drawCircle(at,mid,face,paint);";
        caught("a mark at the minimum", () -> drawPins(real.replace("defaultX(dflt.get(),min,max,from,to)", "defaultX(min,min,max,from,to)")));
        caught("a mark drawn over the thumb", () -> drawPins(real.replace(mark, "").replace(thumb, thumb + mark)));
        caught("a default read once", () -> drawPins(real.replace("this.dflt=dflt;", "this.dflt=dflt.get();")));
        caught("a mark at the maximum", () -> drawPins(real.replace("returnfrom+(to-from)*SliderGesture.fraction(dflt,min,max);", "returnto;")));
        caught("a mark with its own colour", () -> drawPins(real.replace("paint.setColor(Theme.sliderDefault);rect.set(x-w/2", "paint.setColor(0xFFFF0000);rect.set(x-w/2")));
    }

    /* ------------------------------------------------------------- dependent */

    static void dependent() {
        Map<String, Object> small = new HashMap<>();
        small.put(SettingsCodec.HUD_SIZE, 30);
        Map<String, Object> large = new HashMap<>();
        large.put(SettingsCodec.HUD_SIZE, 80);
        // the arrows' default is a fixed 35 by 35 px whatever the HUD size (7 Dec list f), and a stored size does not move it
        eq(Theme.SIGNAL_ARROW_DEFAULT_W, HudArrows.size(small)[0]);
        eq(Theme.SIGNAL_ARROW_DEFAULT_H, HudArrows.size(large)[1]);
        Map<String, Object> stored = new HashMap<>(small);
        stored.put(SettingsCodec.HUD_SIG_AW, 70);
        stored.put(SettingsCodec.HUD_SIG_AH, 50);
        eq(70, HudArrows.size(stored)[0]);
        eq(Theme.SIGNAL_ARROW_DEFAULT_W, HudArrows.size(small)[0]);
        // the Length's default follows the look
        check(Theme.SIGNAL_SWEEP_LEN_DEF != Theme.SIGNAL_LEN_DEF, "the two Length defaults differ, so following the look is visible");
        Map<String, Object> sweep = new HashMap<>();
        sweep.put(SettingsCodec.HUD_SIG_LOOK, SignalLook.SWEEP);
        eq(SignalLook.SWEEP, SignalLook.look(sweep));
        eq(Theme.SIGNAL_SWEEP_LEN_DEF, SignalLook.length(new HashMap<String, Object>(), SignalLook.SWEEP));
        eq(Theme.SIGNAL_LEN_DEF, SignalLook.length(new HashMap<String, Object>(), SignalLook.ARROW));
    }

    /* ------------------------------------------------------------ position pad */

    private static void homeOf(String what, PositionTarget moved, java.util.function.Supplier<PositionTarget> fresh, PositionTests.Mem store) {
        java.util.Map<String, Object> before = new HashMap<>(store.m);
        int[] at = moved.at();
        int[] home = moved.home();
        eq(before, store.m);
        check(!moved.resetWrites().isEmpty(), what + ": the test moved it off its default");
        check(!java.util.Arrays.equals(at, home), what + ": home is not where the item is now: " + java.util.Arrays.toString(at));
        // the same place as Reset position makes
        store.write(moved.resetWrites());
        eq(java.util.Arrays.toString(fresh.get().at()), java.util.Arrays.toString(home));
        // at its default the home is where it is
        eq(java.util.Arrays.toString(fresh.get().at()), java.util.Arrays.toString(fresh.get().home()));
    }

    static void padHome() {
        PositionTests.Mem s = new PositionTests.Mem();
        new PositionTargets.Sign(s, HudMode.STANDARD).put(300, 20);
        homeOf("the sign", new PositionTargets.Sign(s, HudMode.STANDARD), () -> new PositionTargets.Sign(s, HudMode.STANDARD), s);
        PositionTests.Mem a = new PositionTests.Mem();
        PositionTargets.Arrow arrow = new PositionTargets.Arrow(a, HudMode.STANDARD, HudArrows.LEFT);
        arrow.put(arrow.span()[1] / 2, arrow.span()[3] / 2);
        homeOf("an arrow", new PositionTargets.Arrow(a, HudMode.STANDARD, HudArrows.LEFT), () -> new PositionTargets.Arrow(a, HudMode.STANDARD, HudArrows.LEFT), a);
        PositionTests.Mem b = new PositionTests.Mem();
        b.m.put(SettingsCodec.HUD_SIG_LOOK, SignalLook.SWEEP);
        b.m.put(SettingsCodec.HUD_SIGNALS, true);
        new PositionTargets.Band(b, HudMode.STANDARD, SignalLook.LEFT).put(200, 0);
        homeOf("a band", new PositionTargets.Band(b, HudMode.STANDARD, SignalLook.LEFT), () -> new PositionTargets.Band(b, HudMode.STANDARD, SignalLook.LEFT), b);
        PositionTests.Mem p = new PositionTests.Mem();
        PositionTargets.Power power = new PositionTargets.Power(p, HudMode.STANDARD);
        power.put(power.span()[1] / 2, power.span()[3] / 2);
        homeOf("the power bar", new PositionTargets.Power(p, HudMode.STANDARD), () -> new PositionTargets.Power(p, HudMode.STANDARD), p);
        final PositionTargets.Room room = new PositionTargets.Room() {
            @Override
            public int[] area() {
                return new int[] {2400, 1274, 0, 0};
            }

            @Override
            public float density() {
                return 1.5f;
            }
        };
        PositionTests.Mem f = new PositionTests.Mem();
        PositionTargets.Floating bar = new PositionTargets.Floating(f, room);
        bar.put(bar.span()[1] / 2, bar.span()[3] / 2);
        // L11c: Reset clears the look and its kind, so the bar returns to the kind default
        homeOf("the floating bar", new PositionTargets.Floating(f, room), () -> new PositionTargets.Floating(f, room), f);
        // a fresh store: home is the place it is at
        PositionTests.Mem none = new PositionTests.Mem();
        eq("[0, 94]", java.util.Arrays.toString(new PositionTargets.Sign(none, HudMode.DYNAMIC).at()));
        eq("[150, 125]", java.util.Arrays.toString(new PositionTargets.Sign(none, HudMode.DYNAMIC).home()));   // CP50: an unplaced sign's Reset puts it at the owner's place
    }

    static void hudDefaults() {
        String[] names = {"sign", "left arrow", "right arrow", "power bar", "sprint meter"};
        int[][][] want = {
            {{150, 125}, {50, 20}, {50, 20}, {460, 310}, {310, 80}},
            {{150, 125}, {50, 20}, {50, 20}, {650, 310}, {310, 190}},
            {{40, 125}, {50, 20}, {50, 20}, {460, 310}, {130, 190}}};
        HudMode[] modes = HudMode.values();
        for (int k = 0; k < modes.length; k++) {
            // from an empty store, and again with the sign already at its own default (the sprint meter is held off the sign)
            for (int signAt = 0; signAt < 2; signAt++) {
                PositionTests.Mem s = new PositionTests.Mem();
                if (signAt == 1) {
                    s.write(new PositionTargets.Sign(s, modes[k]).resetWrites());
                }
                PositionTarget[] t = {new PositionTargets.Sign(s, modes[k]), new PositionTargets.Arrow(s, modes[k], HudArrows.LEFT),
                    new PositionTargets.Arrow(s, modes[k], HudArrows.RIGHT), new PositionTargets.Power(s, modes[k]), new PositionTargets.Sprint(s, modes[k])};
                for (int i = 0; i < t.length; i++) {
                    int[] w = want[k][i];
                    if (signAt == 1 && k == 2 && i == 4) {
                        // exception: with the sign at its own place the meter's 130 px would touch the sign's box, so the least move that clears it stands (164 px)
                        w = new int[] {164, 190};
                    }
                    String got = t[i].homeText(true) + ", " + t[i].homeText(false);
                    if (i == 3) {
                        // Default HUD power look is Tape ladder: Standard/Dynamic 465 px / 85 px from bottom, Navigation 280 px / 85 px from bottom
                        eq((k == 2 ? 280 : 465) + " px, 85 px", got);
                    } else {
                        // CP49: the Up/down readout counts from the bottom of the span; CP50's numbers were counted from the top
                        eq(w[0] + " px, " + (t[i].span()[3] - w[1]) + " px", got);
                    }
                }
            }
        }
    }

    private static void padPins(String pad, String targets) {
        String mark = "floatmark=thumbAt(dflt,min,max,from,to);";
        String thumb = "dot(c,at,mid,face);";
        eq(1, SourcePins.count(pad, mark));
        check(pad.indexOf(mark) > 0 && pad.indexOf(mark) < pad.indexOf(thumb), "the mark is drawn before the thumb, on the pad's slider");
        check(pad.contains("floatmarkW=Ui.dp(context,Theme.SLIDER_DEFAULT_W_DP);floatmarkH=Ui.dp(context,Theme.SLIDER_DEFAULT_H_DP);floatoutline=Ui.dp(context,Theme.SLIDER_DEFAULT_OUTLINE_DP);paint.setColor(Theme.pageInk);"
                + "slab(c,mark-markW/2-outline,mark+markW/2+outline,mid-markH/2-outline,mid+markH/2+outline,0);paint.setColor(Theme.sliderDefault);"
                + "slab(c,mark-markW/2,mark+markW/2,mid-markH/2,mid+markH/2,0);"), "the pad's mark is the Slider's, in Theme size, ink outline and its own colour, across the track");
        check(pad.contains("int[]home=t.home();across.show(at[0],span[0],span[1],!t.locked(true),home[0]);down.show(at[1],span[2],span[3],!t.locked(false),home[1]);"),
                "refresh gives each slider the target's home on its own axis");
        check(pad.contains("voidshow(longvalue,longleast,longmost,booleanenabled,longhome){on=enabled&&most>least;dflt=home;"), "the slider keeps the home it is given");
        check(targets.contains("publicint[]home(){Map<String,Object>writes=resetWrites();if(writes.isEmpty()){returnat();}"), "home starts from the target's own resetWrites");
        eq(7, SourcePins.count(targets, "PositionTargetagain(LayoutModel.Storesettings){returnnew"));
    }

    static void padMark() throws Exception {
        padPins(pins.flat("PositionPad"), pins.flat("PositionTargets"));
    }

    static void padPlants() throws Exception {
        final String pad = pins.flat("PositionPad");
        final String targets = pins.flat("PositionTargets");
        final String mark = "floatmark=thumbAt(dflt,min,max,from,to);";
        caught("no mark on the pad", () -> padPins(pad.replace("slab(c,mark-markW/2,mark+markW/2,mid-markH/2,mid+markH/2,0);", ""), targets));
        caught("no mark variable on the pad", () -> padPins(pad.replace(mark, ""), targets));
        caught("a mark at the current value", () -> padPins(pad.replace(mark, "floatmark=thumbAt(gesture.value(),min,max,from,to);"), targets));
        caught("a mark over the thumb", () -> padPins(pad.replace("dot(c,at,mid,face);", "dot(c,at,mid,face);" + mark), targets));
        caught("a pad given the place, not the home", () -> padPins(pad.replace("!t.locked(true),home[0])", "!t.locked(true),at[0])"), targets));
        caught("a home that is the place", () -> padPins(pad, targets.replace("publicint[]home(){Map<String,Object>writes=resetWrites();if(writes.isEmpty()){returnat();}", "publicint[]home(){returnat();}")));
    }

    /* ------------------------------------------------------------- U24 */

    private static int distance(int a, int b) {
        int d = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            d += Math.abs(((a >> shift) & 0xFF) - ((b >> shift) & 0xFF));
        }
        return d;
    }

    static void markColourOf(String slider, String pad) {
        check(slider.contains("paint.setColor(Theme.sliderDefault);rect.set(x-w/2"), "the Slider's mark is in the default-mark colour");
        check(pad.contains("paint.setColor(Theme.sliderDefault);slab(c,mark-markW/2"), "the pad's mark is in the default-mark colour");
    }

    static void markColour() throws Exception {
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            String mode = night ? "night" : "day";
            double onCard = SettingsTests.contrast(Theme.sliderDefault, Theme.surface);
            double onPage = SettingsTests.contrast(Theme.sliderDefault, Theme.pageBg);
            check(Theme.sliderDefault != Theme.pageMuted, mode + ": the mark is not the detent ticks' colour");
            check(Theme.sliderDefault != Theme.accent && Theme.sliderDefault != Theme.control, mode + ": the mark is not the fill or the track");
            check(distance(Theme.sliderDefault, Theme.accent) < distance(Theme.pageMuted, Theme.accent), mode + ": the mark is tinted by the accent, nearer it than the ticks are");
            check(onCard >= Theme.CONTROL_CONTRAST_MIN, mode + ": the mark on the card " + onCard);
            check(onPage >= Theme.CONTROL_CONTRAST_MIN, mode + ": the mark on the page " + onPage);
            boolean listed = false;
            for (int[] pair : Theme.controlPairs()) {
                listed |= pair[0] == Theme.sliderDefault && pair[1] == Theme.surface;
            }
            check(listed, mode + ": the mark's contrast is in the checked control pairs");
        }
        Theme.apply(false);
        markColourOf(pins.flat("Slider"), pins.flat("PositionPad"));
    }

    static void markColourPlants() throws Exception {
        final String slider = pins.flat("Slider");
        final String pad = pins.flat("PositionPad");
        caught("a Slider mark in the tick colour", () -> markColourOf(slider.replace("paint.setColor(Theme.sliderDefault);rect.set(x-w/2", "paint.setColor(Theme.pageMuted);rect.set(x-w/2"), pad));
        caught("a pad mark in the tick colour", () -> markColourOf(slider, pad.replace("paint.setColor(Theme.sliderDefault);slab(c,mark-markW/2", "paint.setColor(Theme.pageMuted);slab(c,mark-markW/2")));
    }

    static void thumbSize() {
        check(Theme.SLIDER_THUMB_DP >= Theme.SLIDER_DEFAULT_H_DP && Theme.SLIDER_THUMB_DP <= Theme.SLIDER_DEFAULT_H_DP + 4, "the thumb is about the default mark's height: " + Theme.SLIDER_THUMB_DP + " dp, mark " + Theme.SLIDER_DEFAULT_H_DP);
        check(Theme.SLIDER_THUMB_DP > Theme.SLIDER_TRACK_DP, "the thumb is wider than the track");
        check(Theme.SLIDER_THUMB_HELD_DP > Theme.SLIDER_THUMB_DP, "the held thumb is larger still");
        for (int s = 0; s < Theme.UI_SIZE_NAMES.length; s++) {
            check(UiSize.touchDp(s) >= Theme.APP_TOUCH_DP, "the touch row of size " + s + " stays at 48 dp or more");
        }
    }

    private static Widgets.Value fixedValue(final long v) {
        return Widgets.fixed(v);
    }

    private static Widgets.Spec spec(long dflt, Widgets.Format format) {
        return new Widgets.Spec("x", 0, 100000, 1, fixedValue(0), new String[0], new Widgets.Apply() {
            @Override
            public void to(long v) {
            }
        }, fixedValue(dflt), format);
    }

    static void valueLine() {
        eq("50 %\nDefault 50 %", Widgets.line(spec(50, Widgets.withUnit(" %")), 50));
        eq("60 %\nDefault 50 %", Widgets.line(spec(50, Widgets.withUnit(" %")), 60));
        eq("0 %\nDefault 100 %", Widgets.line(spec(100, Widgets.withUnit(" %")), 0));
        Widgets.Spec seconds = spec(1500, Widgets.asSeconds());
        eq(Widgets.asSeconds().of(2000) + "\nDefault " + Widgets.asSeconds().of(1500), Widgets.line(seconds, 2000));
        eq(Widgets.asSeconds().of(1500) + "\nDefault " + Widgets.asSeconds().of(1500), Widgets.line(seconds, 1500));
        eq(2, Widgets.line(seconds, 1500).split("\n").length);
    }

    static void valueLineWiring() throws Exception {
        valueLineWiringOf(pins.flat("Widgets"), pins.flat("Ui"));
    }

    static void valueLineWiringOf(String w, String ui) {
        check(w.contains("showValue(shown,line(sp,v));") && w.contains("showSlider(track,shown,now,line(sp,now));"), "both places the value line is set use the default line");
        check(!w.contains("shown.setText(") && !w.contains("sp.format.of(now)"), "neither sets the plain value");
        check(w.contains("voidshowValue(TextViewvalue,Stringtext){Ui.defaultLine(value,text);}"), "the real value line is the two-line readout");
        check(ui.contains("t.setLines(2);t.setText(out);") && ui.contains("newRelativeSizeSpan(Theme.SLIDER_DEFAULT_LINE_PCT/(float)Theme.PERCENT)") && ui.contains("newForegroundColorSpan(Theme.pageMuted)"),
                "the readout is always two lines, the default small and muted");
    }

    static void valueLinePlants() throws Exception {
        final String w = pins.flat("Widgets");
        final String ui = pins.flat("Ui");
        caught("a drag that writes the plain value", () -> valueLineWiringOf(w.replace("showValue(shown,line(sp,v));", "shown.setText(sp.format.of(v));"), ui));
        caught("a refresh that writes the plain value", () -> valueLineWiringOf(w.replace("showSlider(track,shown,now,line(sp,now));", "showSlider(track,shown,now,sp.format.of(now));"), ui));
        caught("a readout of one line", () -> valueLineWiringOf(w, ui.replace("t.setLines(2);", "")));
        caught("a default in the value's own colour", () -> valueLineWiringOf(w, ui.replace("newForegroundColorSpan(Theme.pageMuted)", "newForegroundColorSpan(Theme.pageInk)")));
    }

    /** U24b: the thumb is drawn at its Theme size with no floor, the mark has an ink outline, and the pad and Preview length show their default. */
    static void drawnSize(String slider, String pad, String targets, String act, String ui) {
        check(slider.contains("this.thumb=Ui.dpk(context,Theme.SLIDER_THUMB_DP);") && !slider.contains("APP_VISUAL_DP"), "the drawn thumb is SLIDER_THUMB_DP, no 44 dp floor");
        check(slider.contains("paint.setColor(Theme.pageInk);rect.set(x-w/2-o,mid-h/2-o,x+w/2+o,mid+h/2+o);c.drawRect(rect,paint);paint.setColor(Theme.sliderDefault);"), "the Slider's mark has a page-ink outline under it");
        check(pad.contains("paint.setColor(Theme.pageInk);slab(c,mark-markW/2-outline,mark+markW/2+outline,mid-markH/2-outline,mid+markH/2+outline,0);paint.setColor(Theme.sliderDefault);"), "the pad's mark has the outline");
        check(pad.contains("Ui.defaultLine(acrossValue,t.text(true)+\"\\n\"+Ui.defaultText(t.homeText(true)));") && pad.contains("Ui.defaultLine(downValue,t.text(false)+\"\\n\"+Ui.defaultText(t.homeText(false)));"),
                "both pad readouts show the default under the value");
        check(targets.contains("publicStringhomeText(booleanacross){") && targets.contains("again(resetStore(writes)).text(across)"), "the default readout is the target's own text at the reset place");
        check(act.contains("Ui.defaultLine(lengthLabel,Ui.previewLengthLines(prefs.previewSeconds()));") && !act.contains("lengthLabel.setText("), "Preview length shows its default, live");
        check(ui.contains("previewLengthLabel(seconds)+\"\\n\"+defaultText(Theme.PREVIEW_LEN_DEFAULT_S+\"s\")"), "its default is the Theme one");
    }

    static void drawnSizeTest() throws Exception {
        drawnSize(pins.flat("Slider"), pins.flat("PositionPad"), pins.flat("PositionTargets"), pins.flat("SettingsActivity"), pins.flat("Ui"));
    }

    static void drawnSizePlants() throws Exception {
        final String slider = pins.flat("Slider");
        final String pad = pins.flat("PositionPad");
        final String targets = pins.flat("PositionTargets");
        final String act = pins.flat("SettingsActivity");
        final String ui = pins.flat("Ui");
        caught("a thumb floored at 44 dp", () -> drawnSize(slider.replace("this.thumb=Ui.dpk(context,Theme.SLIDER_THUMB_DP);", "this.thumb=Ui.dp(context,Theme.szMin(Theme.SLIDER_THUMB_DP,Ui.pct(context),Theme.APP_VISUAL_DP));"), pad, targets, act, ui));
        caught("a mark with no outline", () -> drawnSize(slider.replace("paint.setColor(Theme.pageInk);rect.set(x-w/2-o", "paint.setColor(Theme.sliderDefault);rect.set(x-w/2-o"), pad, targets, act, ui));
        caught("a pad readout without its default", () -> drawnSize(slider, pad.replace("Ui.defaultLine(downValue,t.text(false)+\"\\n\"+Ui.defaultText(t.homeText(false)));", "downValue.setText(t.text(false));"), targets, act, ui));
        caught("a pad default read from the current place", () -> drawnSize(slider, pad, targets.replace("again(resetStore(writes)).text(across)", "text(across)"), act, ui));
        caught("a Preview length without its default", () -> drawnSize(slider, pad, targets, act.replace("Ui.defaultLine(lengthLabel,Ui.previewLengthLines(prefs.previewSeconds()));", "lengthLabel.setText(Ui.previewLengthLabel(prefs.previewSeconds()));"), ui));
    }

    /* ------------------------------------------------------------- U24c */

    /** Every slider site's widest value and default line fit in the column in one line each, at every UI size and text size 1.0 and 1.3. */
    static void readoutFit() {
        String[][] values = {{"100 %", "0 %", "10000 ms"}, {"10.0 s", "0.2 s"}, {"850 px", "1440 px"}, {"+100 %", "-100 %"}};
        for (int s = 0; s < Theme.UI_SIZE_NAMES.length; s++) {
            int sp = Theme.sz(Theme.TEXT_PRIMARY_SP, UiSize.pct(s));
            for (int font : new int[] {100, 130}) {
                for (String[] set : values) {
                    String[] defaults = new String[set.length];
                    for (int i = 0; i < set.length; i++) {
                        defaults[i] = Ui.defaultText(set[i]);
                    }
                    int col = SliderPlan.readoutDp(set, defaults, sp, font);
                    int small = (sp * Theme.SLIDER_DEFAULT_LINE_PCT + Theme.PERCENT - 1) / Theme.PERCENT;
                    for (int i = 0; i < set.length; i++) {
                        eq(1, TextWidth.lines(set[i], sp, font, col));
                        eq(1, TextWidth.lines(defaults[i], small, font, col));
                    }
                }
            }
        }
        // the pad's Down cell: the widest readout (a place across the HUD) and its default, at the pad's text size
        String widest = Theme.HUD_WIDTH_PX + " px";
        for (int s = 0; s < Theme.UI_SIZE_NAMES.length; s++) {
            int sp = Theme.sz(Theme.TEXT_SECONDARY_SP, UiSize.pct(s));
            for (int font : new int[] {100, 130}) {
                int col = SliderPlan.readoutDp(new String[] {widest}, new String[] {Ui.defaultText(widest)}, sp, font);
                eq(1, TextWidth.lines(Ui.defaultText(widest), (sp * Theme.SLIDER_DEFAULT_LINE_PCT + Theme.PERCENT - 1) / Theme.PERCENT, font, col));
                eq(1, TextWidth.lines(widest, sp, font, col));
            }
        }
        // a plain column could not hold the line at the largest size: the sizing is needed
        int xl = Theme.sz(Theme.TEXT_PRIMARY_SP, UiSize.pct(Theme.UI_SIZE_NAMES.length - 1));
        check(SliderPlan.readoutDp(new String[] {"100 %"}, new String[] {"Default 100 %"}, xl, 130) > Theme.SLIDER_VALUE_COL_DP, "at XL and 1.3 the fixed 112 dp column is too narrow for Default 100 %");
    }

    static void readoutWiring(String widgets, String grid, String pad, String ui) {
        check(widgets.contains("newSliderGrid(context).stackBelow(stackWidth(false)).valueAtLeast(Ui.dp(context,valueNeedDp(specs)));"), "a card of sliders sizes its value column from its own specs");
        check(widgets.contains("values[i*2]=sp.format.of(sp.min);values[i*2+1]=sp.format.of(sp.max);defaults[i]=Ui.defaultText(sp.format.of(sp.dflt.get()));"), "from every slider's least, most and default");
        check(grid.contains("valueCol=Math.max(valueCol,px);"), "the grid takes the wider");
        check(pad.contains("Math.max(Ui.dp(context,big?Theme.POS_DOWN_COL_BIG_DP:Theme.POS_DOWN_COL_DP),Ui.dp(context,fitDp))") && pad.contains("Ui.defaultText(widest)"), "the pad's Down cell takes the wider");
        check(ui.contains("at+1,s.length(),Theme.SPAN_EXCLUSIVE);out.setSpan(newForegroundColorSpan(Theme.pageMuted),at+1,s.length(),Theme.SPAN_EXCLUSIVE);"), "both spans start after the value, so the value keeps its size and ink");
    }

    static void readoutWiringTest() throws Exception {
        readoutWiring(pins.flat("Widgets"), pins.flat("SliderGrid"), pins.flat("PositionPad"), pins.flat("Ui"));
    }

    static void readoutPlants() throws Exception {
        final String w = pins.flat("Widgets");
        final String g = pins.flat("SliderGrid");
        final String pad = pins.flat("PositionPad");
        final String ui = pins.flat("Ui");
        caught("the muted span from index 0", () -> readoutWiring(w, g, pad, ui.replace("newForegroundColorSpan(Theme.pageMuted),at+1,", "newForegroundColorSpan(Theme.pageMuted),0,")));
        caught("the size span from index 0", () -> readoutWiring(w, g, pad, ui.replace("newRelativeSizeSpan(Theme.SLIDER_DEFAULT_LINE_PCT/(float)Theme.PERCENT),at+1,", "newRelativeSizeSpan(Theme.SLIDER_DEFAULT_LINE_PCT/(float)Theme.PERCENT),0,")));
        caught("a card at the fixed column", () -> readoutWiring(w.replace(".valueAtLeast(Ui.dp(context,valueNeedDp(specs)))", ""), g, pad, ui));
        caught("a column that ignores the default", () -> readoutWiring(w.replace("defaults[i]=Ui.defaultText(sp.format.of(sp.dflt.get()));", "defaults[i]=\"\";"), g, pad, ui));
        caught("a pad cell at the fixed width", () -> readoutWiring(w, g, pad.replace("Math.max(Ui.dp(context,big?Theme.POS_DOWN_COL_BIG_DP:Theme.POS_DOWN_COL_DP),Ui.dp(context,fitDp))", "Ui.dp(context,big?Theme.POS_DOWN_COL_BIG_DP:Theme.POS_DOWN_COL_DP)"), ui));
        caught("a column too narrow for the line", () -> eq(1, TextWidth.lines("Default 100 %", Theme.sz(Theme.TEXT_PRIMARY_SP, UiSize.pct(4)) * 3 / 4, 130, Theme.SLIDER_VALUE_COL_DP)));
    }

    static void theme() {
        check(Theme.SLIDER_DEFAULT_W_DP > 0 && Theme.SLIDER_DEFAULT_H_DP > Theme.SLIDER_TRACK_DP, "the notch is across the track: taller than it");
        check(Theme.SLIDER_DEFAULT_W_DP >= Theme.SLIDER_TICK_W_DP, "the notch is not thinner than a detent's tick");
        check(Theme.SLIDER_DEFAULT_H_DP <= Theme.SLIDER_THUMB_DP, "the notch is within the thumb's height");
    }
}
