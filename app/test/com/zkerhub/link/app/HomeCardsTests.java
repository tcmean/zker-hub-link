package com.zkerhub.link.app;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Plain-JVM tests for the home cards (home-cards HC1 to HC16, A1 to A20): the places of the Charging card, the pills' states and colours, big or small, the
 * chart's scale, peak and labels, the card's figures and their shrinking. Activities and views cannot run here, so what they do is pinned by reading the
 * source; what only a device can show (real text heights, the look) is named in the builder report.
 */
public final class HomeCardsTests {
    private static SourcePins pins;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        runAll(Paths.get(args[0]));
    }

    public static void runAll(Path probe) throws Exception {
        pins = new SourcePins(probe);
        passed = 0;
        failures.clear();
        run("A11 places at four columns, big and small, developer mode off and on; fewer columns", HomeCardsTests::places);
        run("A6 one column is never big; Blind spot is a pair card", HomeCardsTests::oneColumn);
        run("A8 A17 A18 the pills' states, colours and contrast", HomeCardsTests::pills);
        run("A4 A13 big or small", HomeCardsTests::big);
        run("A15 A16 the chart: top, first peak, battery curve, gaps", HomeCardsTests::chart);
        run("A16 the labels' places", HomeCardsTests::labels);
        run("HC16 the figures, their size and widths", HomeCardsTests::figures);
        run("A12 A14 A19 the card's wiring: one rebuild, the chart's inputs, one tap target", HomeCardsTests::wiring);
        run("A8 A10 A17 the pills' wiring", HomeCardsTests::pillWiring);
        run("A20 HC14 the Sign page's group", HomeCardsTests::signGroup);
        run("HC17-HC20 HC23 the Sprint card's quick choices", HomeCardsTests::quick);
        run("HC21 HC22 the HUD card's Screen check button is shaded by its state", HomeCardsTests::check);
        run("HC24 the status text is the last thing in each small card", HomeCardsTests::bottoms);
        run("HC25 HC26 the energy figure's source and the units", HomeCardsTests::units);
        run("HC27 the plug type is AC, DC or nothing, in all five places", HomeCardsTests::plugs);
        run("HC13 the head row has no space above it", HomeCardsTests::heads);
        run("R75 R78 the Speed limit card's permissions line", HomeCardsTests::permissions);
        run("R76 the HUD card's line in all four states", HomeCardsTests::hudModes);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " home card cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   home cards " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL home cards " + name + ": " + t);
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

    private static String places(boolean dev, int columns, boolean big) {
        StringBuilder out = new StringBuilder();
        for (int[] p : PageFrame.hubPlaces(SettingsPages.cards(dev), columns, HomeCards.bigAt(big, columns))) {
            out.append(out.length() > 0 ? " | " : "").append(p[0] + "," + p[1] + "," + p[2] + "," + p[3]);
        }
        return out.toString();
    }

    static void places() throws Exception {
        String head = "0,1,0,2 | 1,1,0,1 | 2,1,0,1 | 3,1,0,1 | 1,1,1,1 | 2,1,1,1 | 3,1,1,1";
        eq(head + " | 0,2,2,1", places(false, 4, true));
        eq(head + " | 0,1,2,1", places(false, 4, false));
        eq(head + " | 0,2,2,1 | 2,1,2,1", places(true, 4, true));
        eq(head + " | 0,1,2,1 | 1,1,2,1", places(true, 4, false));
        // fewer columns: Charging takes min(2, columns) when big, one when small, on a new row; Car readings follows it while a column is free
        eq("0,3,0,1 | 0,1,1,1 | 1,1,1,1 | 2,1,1,1 | 0,3,2,1 | 0,3,3,1 | 0,3,4,1 | 0,2,5,1 | 2,1,5,1", places(true, 3, true));
        eq("0,3,0,1 | 0,1,1,1 | 1,1,1,1 | 2,1,1,1 | 0,3,2,1 | 0,3,3,1 | 0,3,4,1 | 0,1,5,1 | 1,1,5,1", places(true, 3, false));
        eq("0,2,0,1 | 0,1,1,1 | 1,1,1,1 | 0,1,2,1 | 0,2,3,1 | 0,2,4,1 | 0,2,5,1 | 0,2,6,1", places(false, 2, true));
        for (boolean dev : new boolean[] {false, true}) {
            for (boolean big : new boolean[] {false, true}) {
                for (int columns = 1; columns <= 4; columns++) {
                    boolean[][] used = new boolean[12][columns];
                    for (int[] p : PageFrame.hubPlaces(SettingsPages.cards(dev), columns, HomeCards.bigAt(big, columns))) {
                        for (int r = p[2]; r < p[2] + p[3]; r++) {
                            for (int c = p[0]; c < p[0] + p[1]; c++) {
                                check(!used[r][c], "two cards in cell " + r + "," + c + " at " + columns);
                                used[r][c] = true;
                            }
                        }
                    }
                }
            }
        }
    }

    static void oneColumn() throws Exception {
        check(!HomeCards.bigAt(true, 1) && HomeCards.bigAt(true, 2) && !HomeCards.bigAt(false, 4), "bigAt");
        eq("0,1,0,1 | 0,1,1,1 | 0,1,2,1 | 0,1,3,1 | 0,1,4,1 | 0,1,5,1 | 0,1,6,1 | 0,1,7,1", places(false, 1, true));
        check(SettingsPages.card(SettingsPages.CARD_BSM).pair, "Blind spot is a pair card");
        SettingsPages.Card charge = SettingsPages.card(SettingsPages.CARD_CHARGE);
        check(!charge.pair && !charge.wide, "Charging is neither wide nor a pair");
        String cards = pins.body("SpeedLimitActivity", "private void cards(LinearLayout page)", 1);
        check(cards.contains("laidColumns=columns;chargeBig=chargeBigNow();int[][]at=PageFrame.hubPlaces(shown,columns,chargeBig);"), "the flag is set before the places are asked");
        eq("{ChargeLog.Tracetrace=chargeStatus.lastTrace(chargeStatus.last());returnHomeCards.bigAt(HomeCards.big(trace==null?null:trace.points),laidColumns);}",
                pins.body("SpeedLimitActivity", "private boolean chargeBigNow()", 1));
    }

    private static int[] states(String[] note, boolean enabled, long hold, String failure) {
        return new int[] {HomeCards.trackerState(enabled, hold, failure, note)};
    }

    static void pills() throws Exception {
        eq(HomeCards.GREEN, HomeCards.driveState(true, true, true));
        eq(HomeCards.GREEN, HomeCards.driveState(true, true, false));
        eq(HomeCards.AMBER, HomeCards.driveState(true, false, true));
        eq(HomeCards.RED, HomeCards.driveState(false, true, false));
        eq(HomeCards.RED, HomeCards.driveState(false, false, false));
        eq(HomeCards.GREY, HomeCards.driveState(false, false, true));
        eq(HomeCards.GREEN, HomeCards.watchState(true));
        eq(HomeCards.GREY, HomeCards.watchState(false));
        String[] tracking = {"Charging tracker · 62 %", "x"};
        String[] waiting = {"Plugged, waiting", "Plugged in, waiting for current"};
        eq(HomeCards.GREEN, states(tracking, true, 0, null)[0]);
        eq(HomeCards.AMBER, states(waiting, true, 0, null)[0]);
        eq(HomeCards.GREY, states(tracking, false, 0, null)[0]);
        eq(HomeCards.RED, states(null, true, 0, "could not start")[0]);
        // failure comes before a hold, as trackerLine's order
        eq(HomeCards.RED, states(null, true, 5, "could not start")[0]);
        eq(HomeCards.AMBER, states(null, true, 5, null)[0]);
        eq(HomeCards.GREY, states(null, true, 0, null)[0]);
        eq(HomeCards.AMBER, states(waiting, true, 5, "could not start")[0]);
        // the words and the colour come from the same test of the note
        check(ChargeText.tracking(tracking) && !ChargeText.tracking(waiting), "tracking");
        // the colours and the fill, day and night; the page ink reads on every fill
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            eq(Theme.stateOk, Theme.pillColour(HomeCards.GREEN));
            eq(Theme.amber, Theme.pillColour(HomeCards.AMBER));
            eq(Theme.signRed, Theme.pillColour(HomeCards.RED));
            eq(Theme.control, Theme.pillColour(HomeCards.GREY));
            for (int s = 0; s < 4; s++) {
                eq(Theme.mix(Theme.surface, Theme.pillColour(s), 22), Theme.pillFill(s));
                double ratio = SettingsTests.contrast(Theme.pageInk, Theme.pillFill(s));
                check(ratio >= Theme.CONTRAST_MIN, (night ? "night " : "day ") + "pill " + s + " text is only " + ratio);
            }
        }
        Theme.apply(false);
        int count = 0;
        for (int[] pair : Theme.textPairs()) {
            for (int s = 0; s < 4; s++) {
                count += pair[1] == Theme.pillFill(s) && pair[0] == Theme.pageInk ? 1 : 0;
            }
        }
        check(count >= 4, "the pill pairs are in the contrast list");
    }

    private static ChargeMath.Pt pt(long t, double kw) {
        return new ChargeMath.Pt(t, Double.NaN, Double.NaN, kw);
    }

    static void big() throws Exception {
        List<ChargeMath.Pt> ok = Arrays.asList(pt(0, 3), pt(1000, 7));
        check(HomeCards.big(ok), "two points with power");
        check(!HomeCards.big(null), "no trace");
        check(!HomeCards.big(new ArrayList<ChargeMath.Pt>()), "an empty trace");
        check(!HomeCards.big(Arrays.asList(pt(0, 3))), "one point");
        check(!HomeCards.big(Arrays.asList(pt(0, 0), pt(1000, 0))), "kW {0, 0}: no peak above 0");
        check(!HomeCards.big(Arrays.asList(pt(0, 7), pt(1000, Double.NaN))), "kW {7, NaN}: one reading");
        check(!HomeCards.big(Arrays.asList(new ChargeMath.Pt(0, 400, 10, Double.NaN), new ChargeMath.Pt(1000, 400, 10, Double.NaN))), "volts and amps only");
        check(HomeCards.big(Arrays.asList(pt(0, Double.NaN), pt(1, 2), pt(2, 5))), "NaN ones do not count, two others do");
        // only the newest session counts: the activity asks lastTrace of the newest summary, and a missing trace is small
        eq("{ChargeLog.Tracetrace=chargeStatus.lastTrace(chargeStatus.last());returnHomeCards.bigAt(HomeCards.big(trace==null?null:trace.points),laidColumns);}",
                pins.body("SpeedLimitActivity", "private boolean chargeBigNow()", 1));
    }

    static void chart() throws Exception {
        eq(250.0, HomeCards.powerTop(200), 1e-9);
        List<ChargeMath.Pt> twin = Arrays.asList(pt(0, 10), pt(1000, 50), pt(2000, 30), pt(3000, 50));
        eq(1, HomeCards.peakIndex(twin));
        eq(0, HomeCards.peakIndex(Arrays.asList(pt(0, 9), pt(1, 3))));
        eq(1, HomeCards.peakIndex(Arrays.asList(pt(0, 3), pt(1, 9))));
        eq(-1, HomeCards.peakIndex(Arrays.asList(pt(0, 0), pt(1, Double.NaN))));
        long span = 7_200_000L;
        // start % only: no battery line at all, never the kWh estimate
        List<ChargeMath.Pt> pts = Arrays.asList(pt(0, 50), pt(60_000, 50), pt(span, 20));
        double[] none = HomeCards.batteryColumns(pts, span, 100, 54.1, Double.NaN);
        check(Double.isNaN(HomeCards.lastValue(none)), "start % only draws nothing");
        check(Double.isNaN(HomeCards.lastValue(HomeCards.batteryColumns(pts, span, 100, Double.NaN, 80))), "end % only draws nothing");
        double[] typed = HomeCards.batteryColumns(Arrays.asList(pt(0, 50), pt(span, 50)), span, 100, 54.1, 80);
        eq(80.0, HomeCards.lastValue(typed), 1e-6);
        eq(54.1, typed[0], 1e-6);
        // a 10 minute hole: the typed curve is open inside it, as the power's is
        List<ChargeMath.Pt> hole = Arrays.asList(pt(0, 50), pt(60_000, 50), pt(60_000 + 600_000, 50), pt(span, 50));
        double[] withHole = HomeCards.batteryColumns(hole, span, 200, 10, 90);
        int open = 0;
        for (double v : withHole) {
            open += Double.isNaN(v) ? 1 : 0;
        }
        check(open >= 10, "columns of the hole are open: " + open);
        check(!Double.isNaN(withHole[0]) && !Double.isNaN(withHole[199]), "the ends are drawn");
        // recorded soc wins over the typed figures and is drawn only at its samples
        List<ChargeMath.Pt> soc = Arrays.asList(new ChargeMath.Pt(0, 1, 1, 5, 40, Double.NaN), new ChargeMath.Pt(span, 1, 1, 5, 62.5, Double.NaN));
        double[] rec = HomeCards.batteryColumns(soc, span, 100, 10, 90);
        eq(62.5, HomeCards.lastValue(rec), 1e-9);
        eq(40.0, rec[0], 1e-9);
        check(Double.isNaN(rec[50]), "between recorded samples nothing is invented");
        String chart = pins.flat("ChargeCardChart");
        check(chart.contains("HomeCards.powerTop(pts.get(peakAt).kw)") && chart.contains("HomeCards.batteryColumns(pts,span,width,startPct,endPct)"), "the chart uses the scale and the curve of HomeCards");
        check(chart.contains("Double.compare(start,startPct)==0&&Double.compare(end,endPct)==0"), "a changed typed percent redraws (A14)");
        check(chart.contains("for(floatat=lastX+1;joined&&at<x;at++){c.drawRect(at,lastY+(mid-lastY)*(at-lastX)/(x-lastX),at+1,b,fill);}")
                && chart.contains("booleanjoined=lastX>=0&&x-lastX<=join;"), "the shading is closed between readings and open over a gap");
        check(!chart.contains("chargedPercentCurve") && !chart.contains("axisMax"), "no kWh estimate and no axis max");
    }

    private static float[] box() {
        return new float[] {1, 1, 299, 151};
    }

    static void labels() throws Exception {
        float[] b = box();
        float[] mid = HomeCards.peakLabel(150, 40, 7, 4, 100, 17, b);
        eq(100f, mid[0]);
        eq(40f - 7 - 4 - 17, mid[1]);
        float[] first = HomeCards.peakLabel(2, 40, 7, 4, 100, 17, b);
        eq(1f, first[0]);
        float[] last = HomeCards.peakLabel(298, 40, 7, 4, 100, 17, b);
        eq(199f, last[0]);
        float[] high = HomeCards.peakLabel(150, 5, 7, 4, 100, 17, b);
        eq(1f, high[1]);
        // the battery's end label: above the line, at the right
        float[] end = HomeCards.endLabel(294, 100, 4, 40, 17, b, mid, 4);
        eq(254f, end[0]);
        eq(100f - 4 - 17, end[1]);
        // above has no room: below
        float[] low = HomeCards.endLabel(294, 10, 4, 40, 17, b, null, 4);
        eq(14f, low[1]);
        // above would touch the peak label (peak at the right end): below
        float[] peakRight = HomeCards.peakLabel(290, 70, 7, 4, 100, 17, b);
        float[] below = HomeCards.endLabel(294, 66, 4, 40, 17, b, peakRight, 4);
        check(below != null && below[1] == 70f, "below the line when above touches the peak label");
        // neither fits: left out; the peak label wins
        check(HomeCards.endLabel(294, 80, 4, 40, 17, b, new float[] {200, 55, 94, 60}, 4) == null, "left out when both fail");
        check(HomeCards.endLabel(294, 149, 4, 40, 17, b, new float[] {200, 120, 94, 20}, 4) == null, "no room below at the bottom either");
    }

    private static void eq(double expected, double actual, double tol) {
        if (Math.abs(expected - actual) > tol) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    /** A model of text width: 0.5 em a character, bold 0.6 em, in dp. */
    private static final HomeCards.Measure MODEL = new HomeCards.Measure() {
        @Override
        public float width(String text, float sp, boolean bold) {
            return text.length() * sp * (bold ? 0.6f : 0.5f);
        }
    };

    static void figures() throws Exception {
        ChargeLog.Summary s = new ChargeLog.Summary();
        s.start = 1_000_000L;
        s.durationMs = 7 * 60_000L;
        s.startPct = 54.1;
        s.endPct = 80;
        s.chargerKwh = 28.5;
        s.plug = "605225218";
        String[][] f = HomeCards.figures(s);
        eq(3, f.length);
        eq("+25.9 %", f[0][0]);
        eq("54.1 → 80 %", f[0][1]);
        eq("28.5 kWh", f[1][0]);
        eq("from the charger", f[1][1]);
        eq("7 min", f[2][0]);
        eq("duration", f[2][1]);
        // no charger figure: the car's, with its own caption; neither: left out and the rest close up
        s.chargerKwh = Double.NaN;
        s.carKwh = 24.04;
        eq("24.0 kWh", HomeCards.figures(s)[1][0]);
        eq("measured by the car", HomeCards.figures(s)[1][1]);
        // a typed 0 is no charger figure (the Charging page's own rule: above 0)
        s.chargerKwh = 0;
        eq("24.0 kWh", HomeCards.figures(s)[1][0]);
        eq("measured by the car", HomeCards.figures(s)[1][1]);
        s.chargerKwh = Double.NaN;
        s.carKwh = Double.NaN;
        eq(2, HomeCards.figures(s).length);
        eq("duration", HomeCards.figures(s)[1][1]);
        s.endPct = 40;
        eq(1, HomeCards.figures(s).length);
        s.startPct = Double.NaN;
        s.endPct = 80;
        eq(1, HomeCards.figures(s).length);
        // the head line says Last charge, the time and the plug when there is one
        java.util.TimeZone utc = java.util.TimeZone.getTimeZone("UTC");
        eq("Last charge · 1 Jan 0:16 · DC", HomeCards.headLine(s, utc));
        s.plug = "";
        eq("Last charge · 1 Jan 0:16", HomeCards.headLine(s, utc));
        // the status line: only for a running tracker, off in Settings, or a hold
        eq("", HomeCards.statusLine(true, 0, null));
        eq("Off in Settings", HomeCards.statusLine(false, 0, null));
        eq("Off until you unplug", HomeCards.statusLine(true, 5, null));
        eq("Off until you unplug", HomeCards.statusLine(true, 5, "EXIT", null));
        eq("Charge finished", HomeCards.statusLine(true, 5, "FINISHED", null));
        eq("Charge finished", HomeCards.statusLine(true, 5, "FINISHED_FALLBACK", null));
        check(HomeCards.statusLine(true, 0, new String[] {"Charging tracker · 62 %", "x"}).startsWith("Tracking"), "the tracker's words");
        // shrinking: 34 sp when they fit, down to 22, all values the same size, then the columns narrow
        String[][] three = {{"+25.9 %", "54.1 → 80 %"}, {"28.5 kWh", "from the charger"}, {"7 min", "duration"}};
        float wide = HomeCards.figuresWidth(three, MODEL, 34);
        eq(34f, HomeCards.figureSize(three, MODEL, wide));
        float tighter = HomeCards.figuresWidth(three, MODEL, 30);
        eq(30f, HomeCards.figureSize(three, MODEL, tighter));
        eq(22f, HomeCards.figureSize(three, MODEL, 10));
        float[] cols = HomeCards.columnWidths(three, MODEL, 22, 100);
        float sum = Theme.CHARGE_CARD_FIGURE_GAP_DP * 2;
        for (float c : cols) {
            sum += c;
        }
        eq(100.0, sum, 0.01);
        float[] roomy = HomeCards.columnWidths(three, MODEL, 22, 1000);
        eq(Math.max(HomeCards.valueWidth("+25.9 %", MODEL, 22), 11 * 16 * 0.5f), roomy[0]);
        String cut = HomeCards.ellipsize("+25.9 %", new HomeCards.Fit() {
            @Override
            public float width(String t) {
                return t.length() * 10;
            }
        }, 45);
        eq("+25…", cut);
        eq("…", HomeCards.ellipsize("abc", new HomeCards.Fit() {
            @Override
            public float width(String t) {
                return t.length() * 10;
            }
        }, 5));
        // the card shows the figures of the newest summary; the typed percentages come with it
        String show = pins.body("SpeedLimitActivity", "private void showCharge()", 1);
        check(show.contains("chargeFigures.set(HomeCards.figures(lastCharge));") && show.contains("lastCharge.startPct,lastCharge.endPct"), "figures and typed percentages of the newest summary");
    }

    static void wiring() throws Exception {
        String follow = pins.body("SpeedLimitActivity", "private void followTheme()", 1);
        check(follow.startsWith("{if(!whatsNewOpen&&(") && follow.contains("||chargeBigNow()!=chargeBig)){rebuild();return;}"), "the rebuild is inside the What's new guard");
        eq(1, SourcePins.count(follow, "rebuild();"));
        eq("{inty=scroll.getScrollY();buildPage();restoreScroll(y);}", pins.body("SpeedLimitActivity", "private void rebuild()", 1));
        String card = pins.body("SpeedLimitActivity", "private void chargeCard(LinearLayout card)", 1);
        eq(1, SourcePins.count(card, ".setOnClickListener("));
        check(card.contains("tap.setOnClickListener(") && card.contains("card.addView(tap,newLinearLayout.LayoutParams(-1,0,1f));"), "the tap area fills the card below the head");
        check(card.contains("tap.setMinimumHeight(Ui.dp(this,Theme.CHARGE_CARD_TAP_DP));") && card.contains("tap.setContentDescription(\"OpenCharging\");"), "a target of 48 dp, described");
        check(card.contains("tap.addView(left,") && card.contains("tap.addView(chargeChart,"), "the text and the chart are both inside the target");
        check(!card.contains("\"Open\"") && !card.contains("Ui.button("), "no Open button");
        eq(48, Theme.CHARGE_CARD_TAP_DP);
        eq(424, Theme.CHARGE_CARD_LEFT_DP);
        eq(152, Theme.CHARGE_CARD_CHART_H_DP);
        check(!pins.flat("SpeedLimitActivity").contains("chargeMini"), "the old mini chart is gone from the home card");
        String build = pins.body("SpeedLimitActivity", "private void buildPage()", 1);
        check(build.contains("cards(page);label(page,AboutCredits.SHORT,false,true);setContentView(noticeOpen?noticeView():scroll);refresh();"), "refresh runs after the cards");
        // the head keeps its own taps: the name and the gear
        String c = pins.body("SpeedLimitActivity", "private LinearLayout card(SettingsPages.Card c)", 1);
        check(c.contains("name.setOnClickListener(") && c.contains("Ui.gearButton(this,settings)"), "the head opens settings");
    }

    static void pillWiring() throws Exception {
        String state = pins.body("SpeedLimitActivity", "private void showState()", 1);
        check(state.contains("if(state!=statusState){statusState=state;Ui.paintPill(this,status,state);}"), "the colour is written when the state changes, not only when the text does");
        check(!state.contains("if(!now.equals(statusShown)){statusShown=now;status.setText(now);Ui.paintPill"), "not inside the text guard");
        String about = pins.flat("ChargeAbout");
        check(about.contains("HomeCards.trackerState(") && about.contains("HomeCards.driveState(") && about.contains("HomeCards.watchState("), "About's three rows take their states from HomeCards");
        check(about.contains("if(!Integer.valueOf(state).equals(chip.getTag())){chip.setTag(state);Ui.paintPill(context,chip,state);}"), "About paints when the state changes");
        check(!about.contains("Theme.stateOk"), "no green by a live note");
        // HC29: the probe's watch row is made, and written, in developer mode only
        check(about.contains("watch=app.devMode()?row(card,\"Probebackgroundwatch\"):null;") && about.split("Probebackgroundwatch", -1).length == 2, "the watch row is for developer mode");
        check(about.contains("if(watch!=null){booleanwatching=watchRunning();show(watch,"), "no row, no read and no write");
        String chip = pins.body("Ui", "static TextView chip(Context c, int state, String s)", 1);
        check(chip.contains("t.setMinHeight(dp(c,UiSize.touchDp(sizeIndex(c))));") && !chip.contains("setOnClickListener") && !chip.contains("setClickable"), "the touch height, not clickable");
        String paint = pins.body("Ui", "static void paintPill(Context c, TextView t, int state)", 1);
        check(paint.contains("appEdged(c,Theme.pillFill(state),Theme.pillColour(state))") && paint.contains("dot(c,Theme.pillColour(state))"), "the button's face in the state's colours");
        String read = pins.body("SpeedLimitActivity", "private LinearLayout readingsCard(LinearLayout name)", 1);
        check(read.contains("head.setMinimumHeight(Ui.dp(this,Theme.TOUCH_FLOOR_DP));"), "the Car readings head is at least 48 dp (A10)");
        eq(48, Theme.TOUCH_FLOOR_DP);
    }

    static void signGroup() throws Exception {
        check(Applies.screenGroup(true) && !Applies.screenGroup(false), "the group applies with its switch");
        String card = pins.body("SettingsActivity", "private LinearLayout signScreenCard()", 1);
        int plain = card.indexOf("widgets.plainRows(true);");
        int toggle = card.indexOf("\"Showonthecentrescreen\"");
        int group = card.indexOf("Applies.screenGroup(prefs.slScreen())");
        int inset = card.indexOf("widgets.panelInset(Ui.dpk(this,Theme.APP_CARD_PAD_DP)+Ui.dp(this,Theme.SIGN_GROUP_INSET_DP));");
        int rows = card.indexOf("SignRestRows.add(widgets,prefs,false,");
        int reset = card.indexOf("widgets.plainRows(false);widgets.panelInset(0);");
        int pad = card.indexOf("PositionPadscreenPad");
        check(plain >= 0 && plain < toggle && toggle < group && group < inset && inset < rows && rows < reset && reset < pad, "order: plain rows, switch, group, inset, rows, reset, Position card");
        check(card.contains("Ui.lineAbove(SettingsActivity.this,(LinearLayout)row);group.addView(row);"), "every row owns its line and goes in the group");
        check(!card.contains("join(row)") && !card.contains("prefs.put"), "no stored value is written by hiding");
        eq(16, Theme.SIGN_GROUP_INSET_DP);
        // the Sign page: the card, then Number change; Position is its own card after the group's
        check(pins.flat("SettingsActivity").contains("if(page==SettingsPages.SIGN){add(signScreenCard());add(numberChange());}"), "the page");
        // the group's rows are the same seven rows, each slider pair still hung on its own switch
        eq(2, SourcePins.count(pins.flat("SignRestRows"), "Applies.restRows("));
        String line = pins.body("Ui", "static void lineAbove(Context c, LinearLayout row)", 1);
        check(line.contains("row.setPadding(0,0,0,dpk(c,Theme.APP_CARD_PAD_DP));") && line.contains("row.addView(line,0,"), "the line is the row's first child");
    }

    static void heads() throws Exception {
        String card = pins.body("SpeedLimitActivity", "private LinearLayout card(SettingsPages.Card c)", 1);
        check(card.contains("card.addView(head,Ui.hubHead());") && card.contains("card.addView(top,Ui.hubHead());") && !card.contains("Ui.below(this,-1)"), "no space above any head row");
        eq("{returnnewLinearLayout.LayoutParams(-1,Theme.WINDOW_WRAP);}", pins.body("Ui", "static LinearLayout.LayoutParams hubHead()", 1));
        eq(16, Theme.HUB_CARD_PAD_DP);
    }

    private static SprintMeasure stored(int start, int end, int unit) {
        return SprintMeasure.of(start, end, unit);
    }

    static void quick() throws Exception {
        // a tap stores the standing preset in the stored unit, never changing it
        SprintMeasure kmh = stored(0, 100, SprintMeasure.KMH);
        SprintMeasure mph = stored(0, 60, SprintMeasure.MPH);
        eq("0-60 km/h", HomeCards.quickMeasure(kmh, 0).label());
        eq("0-100 km/h", HomeCards.quickMeasure(kmh, 1).label());
        eq("0-60 mph", HomeCards.quickMeasure(mph, 0).label());
        eq("0-100 mph", HomeCards.quickMeasure(mph, 1).label());
        eq("0-100 km/h", HomeCards.quickMeasure(SprintMeasure.custom(0, 137), 1).label());
        eq("0-60 km/h", HomeCards.quickMeasure(SprintMeasure.custom(20, 137), 0).label());
        eq("0-60 mph", HomeCards.quickMeasure(stored(0, 30, SprintMeasure.MPH), 0).label());
        for (int u : new int[] {SprintMeasure.KMH, SprintMeasure.MPH}) {
            for (int w = 0; w < 2; w++) {
                eq(u, HomeCards.quickMeasure(stored(0, 30, u), w).unit);
            }
        }
        // the marks: 0-60 mph marks the first, 0-100 km/h the second, another measure none
        check(HomeCards.quickChosen(mph, 0) && !HomeCards.quickChosen(mph, 1), "0-60 mph marks 0-60");
        check(!HomeCards.quickChosen(kmh, 0) && HomeCards.quickChosen(kmh, 1), "0-100 km/h marks 0-100");
        SprintMeasure big = stored(0, 200, SprintMeasure.KMH);
        check(!HomeCards.quickChosen(big, 0) && !HomeCards.quickChosen(big, 1), "0-200 km/h marks neither");
        SprintMeasure rolling = stored(60, 100, SprintMeasure.KMH);
        check(!HomeCards.quickChosen(rolling, 1), "a rolling 60-100 is not 0-100");
        check(!HomeCards.quickChosen(SprintMeasure.custom(0, 137), 1), "a custom pair marks neither");
        eq("0-60 mph", HomeCards.quickDescription(mph, 0));
        eq("0-100 km/h", HomeCards.quickDescription(kmh, 1));
        // the row at the fixed UI size: the least widths and the text's own never pass the card's 344 dp inside
        int pad = 2 * Theme.BUTTON_PAD_DP;
        int[] widths = {Math.max(Theme.SPRINT_QUICK_MIN_DP, TextWidth.dp("0-60", Theme.APP_CHIP_TEXT_SP, 100) + pad),
            Math.max(Theme.SPRINT_QUICK_MIN_DP, TextWidth.dp("0-100", Theme.APP_CHIP_TEXT_SP, 100) + pad), Theme.SPRINT_QUICK_ARROW_DP,
            Math.max(Theme.SPRINT_QUICK_MIN_DP, TextWidth.dp("Arm", Theme.APP_CHIP_TEXT_SP, 100) + pad)};
        int sum = 3 * Theme.TARGET_GAP_DP;
        for (int w : widths) {
            sum += w;
        }
        check(sum <= PageFrame.hubCardWidthDp(1600, 4) - 2 * Theme.HUB_CARD_PAD_DP, "the row is " + sum + " dp");
        eq(64, Theme.SPRINT_QUICK_MIN_DP);
        eq(48, Theme.SPRINT_QUICK_ARROW_DP);
        String card = pins.body("SpeedLimitActivity", "private void sprintCard(LinearLayout card)", 1);
        check(card.contains("prefs.setSprintMeasure(HomeCards.quickMeasure(prefs.sprintMeasure(),choice));sprintNote=\"\";showSprint();"), "a tap stores, clears the refusal and shows at once");
        check(!card.substring(card.indexOf("quick[which]=Ui.shadedButton"), card.indexOf("quick[which].setMinWidth")).contains("armSprint"), "a quick choice never arms");
        check(card.contains("more.setContentDescription(\"Moresprintchoices\")".replace("Moresprint", "More sprint")) || card.contains("\"Moresprintchoices\""), "the arrow is described");
        check(card.contains("openPage(SettingsPages.SPRINT)") && card.contains("more.setMinWidth(Ui.dp(this,Theme.SPRINT_QUICK_ARROW_DP))"), "the arrow opens the Sprint page at 48 dp");
        int row = card.indexOf("card.addView(row,");
        int dev = card.indexOf("if(prefs.devMode())");
        int fill = card.indexOf("card.addView(Ui.fill(this),Ui.fillAt());");
        int line = card.indexOf("sprintLine=label(card,");
        check(row > 0 && row < dev && dev < fill && fill < line, "row, developer row, free space, then the line");
        check(card.indexOf("row.addView(arm,") > card.indexOf("row.addView(more,"), "Arm is the right end");
        String refresh = pins.body("SpeedLimitActivity", "private void refresh()", 1);
        check(refresh.contains("showSprint();"), "the marks follow a change made on the settings page");
        String show = pins.body("SpeedLimitActivity", "private void showSprint()", 1);
        check(show.contains("show(sprintLine,sprintText());") && show.contains("quick[which].setSelected(chosen);") && show.contains("quick[which].setContentDescription("), "line, selected state, descriptions");
        check(show.contains("Theme.SPRINT_QUICK_MARK_DP,Theme.accent") && show.contains("Theme.raised"), "the chosen one: a 2 dp accent edge and accent text on the normal face");
        eq(2, Theme.SPRINT_QUICK_MARK_DP);
        // the stored unit is never written by a quick choice other than through its own measure
        check(!card.contains("SprintMeasure.KMH") && !card.contains("SprintMeasure.MPH"), "no unit named in the tap");
    }

    static void check() throws Exception {
        eq(HomeCards.GREY, HomeCards.checkState(ScreenCheck.OFF, false, false));
        for (int mode = 1; mode <= 4; mode++) {
            eq(HomeCards.GREEN, HomeCards.checkState(mode, false, false));
        }
        eq(HomeCards.AMBER, HomeCards.checkState(ScreenCheck.OFF, true, false));
        eq(HomeCards.RED, HomeCards.checkState(ScreenCheck.OFF, false, true));
        eq(HomeCards.RED, HomeCards.checkState(ScreenCheck.RULERS, true, true));
        String tap = pins.body("SpeedLimitActivity", "private void buildCheckSwitch(LinearLayout page)", 1);
        check(tap.contains("noDisplay=false;if(!check.set(check.nextMode())){noDisplay=true;"), "red until the next tap");
        check(pins.body("SpeedLimitActivity", "protected void onResume()", 1).contains("noDisplay=false;refresh();"), "or a resume");
        String mark = pins.body("SpeedLimitActivity", "private void markCheck(TextView b, int mode)", 1);
        check(mark.contains("HomeCards.checkState(mode,ScreenCheck.get(this).stoppedByMotion(),noDisplay)") && mark.contains("Ui.Look(Theme.pillFill(state),Theme.pillColour(state)"), "the shade from the state");
        check(!mark.contains("Ui.mark("), "no plain accent fill");
        // the button is above the wording and keeps its look through a press
        String hud = pins.body("SpeedLimitActivity", "private void hudCard(LinearLayout card)", 1);
        eq("{buildCheckSwitch(card);hudStatus=label(card,\"\",false,true);}", hud);
        check(tap.indexOf("page.addView(checkButton,") < tap.indexOf("Ui.fill(this)") && !tap.contains("stopNote"), "button, free space, no line for the stopped note");
        String shaded = pins.body("Ui", "static TextView shadedButton(Context c, String s, Runnable action)", 1);
        check(shaded.contains("b.setBackground(appEdged(ctx,Theme.line));") && shaded.contains("restFace(ctx,b);"), "pressed face, then back to the look");
        String rest = pins.body("Ui", "private static void restFace(Context c, TextView b)", 1);
        check(rest.contains("appEdged(c,look.fill,look.edge,look.edgeDp)"), "the look's own face");
    }

    static void bottoms() throws Exception {
        String[][] cards = {{"hudCard(LinearLayout card)", "hudStatus=label("}, {"powerCard(LinearLayout card, int page)", "powerStatus=label("},
            {"turnCard(LinearLayout card, int page)", "signalStatus=label("}, {"bsmCard(LinearLayout card)", "bsmLine=label("},
            {"gearCard(LinearLayout card)", "gearLine=label("}, {"sprintCard(LinearLayout card)", "sprintLine=label("}};
        for (String[] c : cards) {
            String body = pins.body("SpeedLimitActivity", "private void " + c[0], 1);
            int text = body.lastIndexOf(c[1]);
            check(text > 0, c[0] + " has its text");
            check(c[0].startsWith("hud") || (body.indexOf("Ui.fill(this)") >= 0 && body.indexOf("Ui.fill(this)") < text), c[0] + ": free space, then the text");
            int end = body.indexOf(';', text);
            check(body.indexOf("label(", end) < 0 && body.indexOf("addView(", end) < 0 || c[0].startsWith("bsm") || c[0].startsWith("gear"), c[0] + ": nothing after the text");
        }
        String hud = pins.body("SpeedLimitActivity", "private void hudCard(LinearLayout card)", 1);
        check(hud.indexOf("buildCheckSwitch(card)") < hud.indexOf("hudStatus=label("), "the HUD text last");
        // the stopped note takes the last line's place: a line of its own made the card and its row taller
        eq("Stopped: the car moved", HomeCards.hudLine(true, true, false));
        eq("Dynamic view on \u00b7 Navigation view off", HomeCards.hudLine(false, true, false));
        check(!pins.flat("SpeedLimitActivity").contains("label(page,Theme.CHECK_STOPPED_NOTE"), "no line of its own");
        String shade = pins.body("SpeedLimitActivity", "private void markCheck(TextView b, int mode)", 1);
        check(shade.indexOf("showCarControls()") < shade.indexOf("HomeCards.checkState("), "the note is cleared before the shade is worked out");
        String read = pins.body("SpeedLimitActivity", "private LinearLayout readingsCard(LinearLayout name)", 1);
        check(read.indexOf("Ui.button(this,\"Open\"") < read.indexOf("Ui.fill(this)") && read.indexOf("Ui.fill(this)") < read.indexOf("Read-onlyreadings"), "Car readings: Open, free space, the text");
        String sprint = pins.body("SpeedLimitActivity", "private void sprintCard(LinearLayout card)", 1);
        check(sprint.indexOf("\"Simulatedrun\"") < sprint.indexOf("sprintLine=label("), "the developer row stays with the controls");
        check(sprint.contains("row.addView(Ui.fill(this),Ui.weighted(this,1,false,0));"), "Sprint's spacer has no height of its own, or the row fills the card");
        String charge = pins.body("SpeedLimitActivity", "private void chargeCard(LinearLayout card)", 1);
        check(charge.indexOf("left.addView(chargeLine)") < charge.indexOf("left.addView(chargeFigures,"), "Charging's line stays above its figures");
    }

    static void permissions() throws Exception {
        eq("Location: allowed \u00b7 Internet: allowed", HomeCards.permissionLine(true, true));
        eq("Location: allowed \u00b7 Internet: not allowed", HomeCards.permissionLine(true, false));
        eq("Internet: allowed", HomeCards.permissionLine(false, true));
        eq("Internet: not allowed", HomeCards.permissionLine(false, false));
        String refresh = pins.body("SpeedLimitActivity", "private void refresh()", 1);
        check(refresh.contains("booleaninternet=internetAllowed(this);"), "read with the location part");
        check(pins.body("SpeedLimitActivity", "private static boolean internetAllowed(android.content.Context context)", 1).equals(
                "{returncontext.checkSelfPermission(\"android.permission.INTERNET\")==android.content.pm.PackageManager.PERMISSION_GRANTED;}"), "from the permission alone");
        check(refresh.contains("Stringpermissions=HomeCards.permissionLine(granted,internet);show(location,permissions);show(besideAllow,permissions);"),
                "the last line and the text beside the button say it");
        String card = pins.body("SpeedLimitActivity", "private void speedCard(LinearLayout card)", 1);
        check(card.contains("besideAllow=Ui.text(this,\"\",false,true);allowRow.addView(besideAllow,Ui.wrap(this,true));") && !card.contains("Locationnotallowed"),
                "beside the button, without the words on location");
    }

    static void hudModes() {
        eq("Dynamic view on \u00b7 Navigation view on", HomeCards.hudLine(false, true, true));
        eq("Dynamic view on \u00b7 Navigation view off", HomeCards.hudLine(false, true, false));
        eq("Dynamic view off \u00b7 Navigation view on", HomeCards.hudLine(false, false, true));
        eq("Dynamic view off \u00b7 Navigation view off", HomeCards.hudLine(false, false, false));
    }

    static void units() throws Exception {
        check(!HomeCards.isUnit("+25.9") && !HomeCards.isUnit("28.5") && !HomeCards.isUnit("7") && !HomeCards.isUnit("32"), "numbers");
        check(HomeCards.isUnit("%") && HomeCards.isUnit("kWh") && HomeCards.isUnit("min") && HomeCards.isUnit("h"), "units");
        // "1 h 32 min": both units are small
        float unit = HomeCards.unitSp(34);
        eq(20f, unit);
        float w = HomeCards.valueWidth("1 h 32 min", MODEL, 34);
        eq(5.0 * 3 + (1 + 2) * 34 * 0.6 + (1 + 3) * 20 * 0.5, w, 0.01);
        // as the units stay as large as the numbers they would be wider: the model tells them apart
        check(w < (1 + 1 + 2 + 3) * 34 * 0.6 + 15, "units are narrower than numbers");
        // shrinking keeps the proportion
        eq(HomeCards.unitSp(34) / 34, HomeCards.unitSp(22) / 22, 1e-6);
        eq(20f * 22 / 34, HomeCards.unitSp(22));
        eq(34, Theme.CHARGE_CARD_FIGURE_SP);
        eq(20, Theme.CHARGE_CARD_UNIT_SP);
        eq(5, Theme.CHARGE_CARD_UNIT_GAP_DP);
        String draw = pins.body("ChargeFigures", "protected void onDraw(Canvas c)", 1);
        check(draw.contains("unit.setTextSize(HomeCards.unitSp(valueSp)*scale);") && draw.contains("HomeCards.isUnit(word)?unit:value"), "units drawn at their own size on the value's baseline");
        check(draw.contains("c.drawText(word,x,valueBase,p)"), "one baseline");
        // the source of the energy figure: a typed charger figure above 0, else the car's; each with its own caption
        ChargeLog.Summary s = new ChargeLog.Summary();
        s.durationMs = 92 * 60_000L;
        s.chargerKwh = 28.5;
        s.carKwh = 24;
        eq("from the charger", HomeCards.figures(s)[0][1]);
        eq("1 h 32 min", HomeCards.figures(s)[1][0]);
        s.chargerKwh = Double.NaN;
        eq("measured by the car", HomeCards.figures(s)[0][1]);
        eq("24.0 kWh", HomeCards.figures(s)[0][0]);
        s.chargerKwh = 0;
        eq("measured by the car", HomeCards.figures(s)[0][1]);
        s.carKwh = Double.NaN;
        eq(1, HomeCards.figures(s).length);
        // typed later or cleared later: the card reads the newest summary with its pending figures at every refresh
        check(pins.flat("ChargeStatus").contains("returnlast==null?null:ChargeSessions.withPending(last,pending());"), "pending typed figures are applied at each read");
    }

    private static int shareFlags(String plug) {
        ChargeLog.Summary s = new ChargeLog.Summary();
        s.start = 1_700_000_000_000L;
        s.durationMs = 600_000L;
        s.plug = plug;
        byte[] raw = java.util.Base64.getUrlDecoder().decode(ChargeShare.encodePayload(s, null, 100, 24));
        return raw[8] & 3;
    }

    static void plugs() throws Exception {
        String[][] table = {{"605225217", "AC"}, {"0x24130101", "AC"}, {"AC", "AC"}, {"ac", "AC"}, {"605225218", "DC"}, {"0x24130102", "DC"}, {"dc", "DC"},
            {"Dc", "DC"}, {"0x24130102 ", "DC"}, {"0", ""}, {"3", ""}, {"605225219", ""}, {"", ""}, {null, ""}, {"-", ""}, {"!error", ""}, {"ACDC", ""}};
        for (String[] row : table) {
            eq(row[1], ChargeText.plugKind(row[0]));
        }
        // the payload's plug code: 1 for AC, 2 for DC, 0 for anything else, by the same function
        eq(1, shareFlags("605225217"));
        eq(2, shareFlags("605225218"));
        eq(1, shareFlags("AC"));
        eq(2, shareFlags("dc"));
        eq(0, shareFlags("7"));
        eq(0, shareFlags(""));
        // the counts
        java.util.List<ChargeLog.Summary> all = new ArrayList<>();
        for (String plug : new String[] {"605225217", "AC", "605225218", "0x24130102", "dc", "9", ""}) {
            ChargeLog.Summary s = new ChargeLog.Summary();
            s.plug = plug;
            all.add(s);
        }
        ChargeText.HistoryStats h = ChargeText.historyStats(all, 0, 100);
        eq(2, h.acCount);
        eq(3, h.dcCount);
        // the home card's two texts
        ChargeLog.Summary s = new ChargeLog.Summary();
        s.start = 1_000_000L;
        s.plug = "605225218";
        java.util.TimeZone utc = java.util.TimeZone.getTimeZone("UTC");
        eq("Last charge \u00b7 1 Jan 0:16 \u00b7 DC", HomeCards.headLine(s, utc));
        check(ChargeText.cardDetail(s, null, utc).endsWith(" \u00b7 DC"), "the small card's details: " + ChargeText.cardDetail(s, null, utc));
        s.plug = "42";
        eq("Last charge \u00b7 1 Jan 0:16", HomeCards.headLine(s, utc));
        check(!ChargeText.cardDetail(s, null, utc).contains("42"), "an unknown code is not shown");
        // the Charging page's header line, the History badge and its row
        String act = pins.flat("ChargeActivity");
        check(pins.flat("ChargeShow").contains("ChargeText.plugKind("), "the header line");
        check(!act.contains("+s.plug)") && !act.contains("(s.plug.isEmpty()") && pins.flat("ChargeHistory").contains("r.plug=ChargeText.plugKind(s.plug);"), "no raw plug text");
        check(pins.flat("ChargeHistoryPage").contains("Ui.text(ctx,kind,false,false)") && pins.flat("ChargeHistoryPage").contains("\"DC\".equals(kind)"), "the badge");
        check(!pins.flat("ChargeShare").contains("equalsIgnoreCase"), "the share reads no raw text");
    }
}
