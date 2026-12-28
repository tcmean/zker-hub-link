package com.zkerhub.link.app;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain-JVM tests for the home screen's redesign D-B (B3; DECISIONS D-B, U10, U13, U14, F5g; refuter 14 attack rows H1 to H18). The pure parts
 * (the grid's places, its plan, the status texts, the title row's plan) are run; what needs a window (the activity, the views) is checked by
 * reading the source, and the rows only a car or an emulator can show are named in the builder report (H9, the fit at 697 x 1.3).
 */
public final class HomeTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    interface Body {
        void run() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        runAll(Paths.get(args[0]));
    }

    public static void runAll(Path probe) throws Exception {
        probeDir = probe;
        passed = 0;
        failures.clear();
        run("H1 four 376 dp columns at the car window, whatever the text size", HomeTests::h1);
        run("H2 Speed limit spans two rows; the rest of the cards sit beside it", HomeTests::h2);
        run("H3 H4 cards as tall as their content; the strip is 56 dp and grows with its text, the tag never clipped", HomeTests::h3);
        run("H5 developer mode off and on: the places of U10, no empty cell; a rebuild keeps the scroll", HomeTests::h5);
        run("H6 the Car readings card: Open only, the watch chip, no Stop", HomeTests::h6);
        run("H7 the overlay note and No HUD display found are one line of the page", HomeTests::h7);
        run("H8 the version sits under the title, the logo centred on both, Exit stays in the header", HomeTests::h8);
        run("H10 H11 the page lays out again on a real change of size only; a day or night change recreates once", HomeTests::h10);
        run("H12 Allow location is hidden while granted, shown after, changed only on a state change; refused for good opens the app's page", HomeTests::h12);
        run("H19 each home switch writes its own key and shows it, all on by default; Centre is the quick item's (U16)", HomeTests::h19);
        run("H13 the chime switch is the stored CHIME_ON the quick panel, rail and notification share", HomeTests::h13);
        run("H14 the gear in the Speed limit title: written only when it changed, the chip drops under the name before it wraps it", HomeTests::h14);
        run("H15 the car feed is bound by the page, not by the HUD card", HomeTests::h15);
        run("H16 H17 the screen counts balanced starts and stops; Exit is in the header at 48 dp and ends everything", HomeTests::h16);
        run("H18 a 48 dp row more in Speed limit keeps the edges aligned and the strip its height", HomeTests::h18);
        run("J6 the chip leads the title row group at the width of its widest text (U26)", HomeTests::u27Chip);
        run("J12 J13 J14 J15 C12 the Speed limit card: four pills, each its own key, the header, the warning-off line, one-line rows (U27b, U27d)", HomeTests::u27Switches);
        run("C5 C8 the Gear tones strip: switch, summary, test, Settings open the Gear tones tab; its own glyph (U27, U27a)", HomeTests::u27Gear);
        run("J10 the pair card: places at four columns and below (U27a)", HomeTests::u27Places);
        run("J1 to J5 the fit arithmetic at 849 and 697, developer mode off and on (designer-32)", HomeTests::u27Fit);
        run("U27f 1 the home pills take side padding 12 and switch gap 8 from Theme; the other switch rows keep theirs", HomeTests::u27fPills);
        run("U27g 1 no view is given text, size or width after it was measured, unless it has layout params (the start crash)", HomeTests::u27gMeasured);
        run("U27g 2 each home pill label is one line", HomeTests::u27gPillLine);
        run("U27f 3 4 the rail is on screen only with sl_screen at every place the quick control asks; the edge light never reads sl_screen", HomeTests::u27fRail);
        run("C13 C14 C16 the screen and visual keys: the gate, the controller, Settings rows, both Resets (U27c)", HomeTests::u27Behaviour);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " home cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   home " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL home " + name + ": " + t);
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

    /* ------------------------------------------------------------------ source helpers */

    private static String code(String cls) throws Exception {
        String src = new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + cls + ".java")), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("\"(?:\\\\.|[^\"\\\\\n])*\"|'(?:\\\\.|[^'\\\\\n])*'|(?s:/\\*.*?\\*/)|//[^\n]*").matcher(src);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            char first = m.group().charAt(0);
            m.appendReplacement(out, Matcher.quoteReplacement(first == '"' || first == '\'' ? m.group() : ""));
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String flat(String s) {
        return s.replaceAll("\\s+", "");
    }

    private static int count(String s, String what) {
        int n = 0;
        for (int at = s.indexOf(what); at >= 0; at = s.indexOf(what, at + 1)) {
            n++;
        }
        return n;
    }

    /** One member of a class, braces balanced, white space out. */
    private static String member(String cls, String head) throws Exception {
        String s = code(cls);
        int at = s.indexOf(head);
        check(at >= 0, cls + ": no " + head);
        check(s.indexOf(head, at + 1) < 0, cls + ": " + head + " twice");
        int open = s.indexOf('{', at);
        int depth = 0;
        for (int i = open; i < s.length(); i++) {
            depth += s.charAt(i) == '{' ? 1 : s.charAt(i) == '}' ? -1 : 0;
            if (depth == 0) {
                return flat(s.substring(open, i + 1));
            }
        }
        throw new AssertionError(cls + ": " + head + " is not closed");
    }

    private static String cell(int[] p) {
        return p[0] + "," + p[1] + "," + p[2] + "," + p[3];
    }

    private static String places(boolean dev, int columns) {
        int[][] at = PageFrame.hubPlaces(SettingsPages.cards(dev), columns, false);
        StringBuilder out = new StringBuilder();
        for (int[] p : at) {
            out.append(out.length() > 0 ? " | " : "").append(cell(p));
        }
        return out.toString();
    }

    /* ------------------------------------------------------------------ rows */

    static void h1() throws Exception {
        // the car window at every text size: four columns of 376 dp with 16 dp gutters (the text size is not an input)
        eq(4, PageFrame.hubColumns(1600));
        eq(376, PageFrame.hubCardWidthDp(1600, 4));
        eq(16, Theme.SPACE_L_DP);
        eq(4, Theme.HUB_COLUMNS_MAX);
        eq(376, Theme.HUB_CARD_MIN_DP);
        // in px at 1.5 px per dp the grid's cell is the same 376 dp, and a cell over three columns holds the gutters between
        int width = 1600 * 3 / 2 - 2 * 24 * 3 / 2;
        eq(376 * 3 / 2, HubGrid.cellWidth(width, 4, 24, 1));
        eq((376 * 3 + 2 * 16) * 3 / 2, HubGrid.cellWidth(width, 4, 24, 3));
        String cards = member("SpeedLimitActivity", "private void cards(LinearLayout page)");
        check(!cards.contains("fontScale") && cards.contains("PageFrame.hubColumns(windowDp())"), "the text size is not an input of the columns");
        check(!code("PageFrame").contains("fontPct * Theme.HUB") && !code("PageFrame").contains("HUB_CARD_MIN_DP * fontPct"), "no text-size factor on the column width");
    }

    static void h2() throws Exception {
        List<SettingsPages.Card> cards = SettingsPages.cards(false);
        int[][] at = PageFrame.hubPlaces(cards, 4, false);
        eq("0,1,0,2", cell(at[0]));
        check(cards.get(0).tall && cards.get(0).name.equals("Speed limit"), "the first card is Speed limit and it is the tall one");
        eq(2, at[0][3]);
        // the other three of the first row sit in columns 2 to 4, beside it
        eq("1,1,0,1 | 2,1,0,1 | 3,1,0,1", cell(at[1]) + " | " + cell(at[2]) + " | " + cell(at[3]));
        // the grid gives the tall card's extra height to its first row, so its bottom is the bottom of row 2
        int[] plan = HubGrid.plan(at, 4, 1000, 10, new int[] {400, 100, 120, 110, 56, 80, 70, 80, 80});
        eq(0, plan[1]);
        eq(400, plan[3]);
        // Gear tones, Sprint and Charging (columns 2 to 4, one each: charge-tracker C4) share the second row, the tall card ends with it
        eq(plan[1] + plan[3], plan[4 * 4 + 1] + plan[4 * 4 + 3]);
        eq(plan[1] + plan[3], plan[4 * 5 + 1] + plan[4 * 5 + 3]);
        eq(plan[1] + plan[3], plan[4 * 6 + 1] + plan[4 * 6 + 3]);
        check(code("SettingsPages").contains("Theme.HUB_TALL_ROWS") || count(code("PageFrame"), "Theme.HUB_TALL_ROWS") >= 1, "the span is the Theme token");
    }

    static void h3() throws Exception {
        List<SettingsPages.Card> cards = SettingsPages.cards(false);
        int[][] at = PageFrame.hubPlaces(cards, 4, false);
        // the second row (Gear tones, Sprint and Charging) is as tall as the tallest of them; the first row takes what Speed limit needs
        int[] plan = HubGrid.plan(at, 4, 1000, 10, new int[] {400, 100, 120, 110, 56, 56, 56, 56, 56});
        eq(56, plan[4 * 4 + 3]);
        eq(56, plan[4 * 5 + 3]);
        eq(56, plan[4 * 6 + 3]);
        eq(400 - 56 - 10, plan[3 + 4]);
        // at the larger text Sprint grows past 56 dp with its text and the row, and so the cards beside it, follow
        plan = HubGrid.plan(at, 4, 1000, 10, new int[] {400, 100, 120, 110, 56, 90, 56, 56, 56});
        eq(90, plan[4 * 4 + 3]);
        eq(90, plan[4 * 5 + 3]);
        eq(90, plan[4 * 6 + 3]);
        // a strip is a horizontal card at least STRIP_H_DP high whose text takes the rest of the line and wraps; nothing in it is cut
        String strip = member("Ui", "static LinearLayout hubSlim(Context c)");
        check(strip.contains("setOrientation(LinearLayout.HORIZONTAL)") && strip.contains("setMinimumHeight(dp(c,Theme.STRIP_H_DP))"), "the strip is at least STRIP_H_DP high");
        String build = member("SpeedLimitActivity", "private LinearLayout slim(LinearLayout name)");
        check(build.contains("Ui.weighted(this,1,true)") && !build.contains("setSingleLine") && !build.contains("setEllipsize") && !build.contains("setMaxLines")
                && build.contains("Ui.wrap(this,true)"), "the strip's text wraps and the tag keeps its own width");
        check(!code("Ui").contains("setMinimumHeight(dp(c, Theme.HUB_CARD_H_DP))"), "no 260 dp card");
    }

    /** The cells a grid of {@code columns} columns has filled, row by row, and the rows it uses. */
    private static boolean[][] filled(int[][] at, int columns) {
        int rows = 0;
        for (int[] p : at) {
            rows = Math.max(rows, p[2] + p[3]);
        }
        boolean[][] used = new boolean[rows][columns];
        for (int[] p : at) {
            for (int r = p[2]; r < p[2] + p[3]; r++) {
                for (int c = p[0]; c < p[0] + p[1]; c++) {
                    check(!used[r][c], "two cards in cell " + r + "," + c);
                    used[r][c] = true;
                }
            }
        }
        return used;
    }

    static void h5() throws Exception {
        // U27a, charge-tracker C4, hud-bsm: developer mode off, Gear tones, Sprint and Charging beside Speed limit, Blind spot on row 2
        eq("0,1,0,2 | 1,1,0,1 | 2,1,0,1 | 3,1,0,1 | 1,1,1,1 | 2,1,1,1 | 3,1,1,1 | 0,1,2,1", places(false, 4));
        // developer mode on: Blind spot and Car readings sit side by side as compact one-column cards on row 2
        eq("0,1,0,2 | 1,1,0,1 | 2,1,0,1 | 3,1,0,1 | 1,1,1,1 | 2,1,1,1 | 3,1,1,1 | 0,1,2,1 | 1,1,2,1", places(true, 4));
        for (boolean dev : new boolean[] {false, true}) {
            for (int columns = 1; columns <= 4; columns++) {
                boolean[][] used = filled(PageFrame.hubPlaces(SettingsPages.cards(dev), columns, false), columns);
                for (int r = 0; r < used.length; r++) {
                    for (int c = 0; c < columns; c++) {
                        // rows above the trailing row on 4 columns have no empty cell; the trailing row packs left-to-right
                        check(used[r][c] || columns < 4 || r == used.length - 1, "an empty cell at " + r + "," + c + " with " + columns + " columns, developer " + dev);
                    }
                }
            }
        }
        // narrower than four columns: Speed limit first and across the page, pair cards a row each, trailing compact cards pack side by side
        eq("0,3,0,1 | 0,1,1,1 | 1,1,1,1 | 2,1,1,1 | 0,3,2,1 | 0,3,3,1 | 0,3,4,1 | 0,1,5,1", places(false, 3));
        // a switch of developer mode, or a new size, builds the page again where the scroll was
        eq("{inty=scroll.getScrollY();buildPage();restoreScroll(y);}", member("SpeedLimitActivity", "private void rebuild()"));
    }

    static void h6() throws Exception {
        String card = member("SpeedLimitActivity", "private LinearLayout readingsCard(LinearLayout name)");
        check(card.contains("Ui.button(this,\"Open\",false,newRunnable(){@Overridepublicvoidrun(){openReadings();}})"), "Open opens Car readings");
        eq(1, count(card, "button("));
        check(!card.contains("Stop") && !card.contains("Cancel") && !card.contains("DriveService"), "no Stop on the hub");
        eq("{startActivity(newIntent().setClassName(this,SettingsPages.READINGS_SCREEN));}", member("SpeedLimitActivity", "private void openReadings()"));
        // the chip shows while a watch runs and only when it is there (no Car readings card without developer mode: watchChip is null)
        String refresh = member("SpeedLimitActivity", "private void refresh()");
        check(refresh.contains("if(watchChip!=null){intshown=watchOn?android.view.View.VISIBLE:android.view.View.GONE;if(watchChip.getVisibility()!=shown){watchChip.setVisibility(shown);}}"),
                "the chip follows the watch and is written on a change only");
        check(card.contains("watchChip=Ui.chip(this,HomeCards.watchState(true),SettingsPages.WATCH_CHIP);watchChip.setVisibility(android.view.View.GONE);"), "the chip starts hidden");
        check(flat(member("SpeedLimitActivity", "private LinearLayout card(SettingsPages.Card c)")).contains("if(c.id==SettingsPages.CARD_READINGS){returnreadingsCard(name);}"), "the Car readings card is the strip");
        eq(0, count(code("SpeedLimitActivity"), "watchStatus"));
        for (SettingsPages.Card c : SettingsPages.CARDS) {
            check(!c.name.equals("Watches"), "no Watches card (U1)");
        }
    }

    static void h7() throws Exception {
        String act = code("SpeedLimitActivity");
        eq(0, count(act, "note.setText("));
        eq(1, count(act, "note = Ui.quiet(this);"));
        // both texts are the one noteText, written by the one say()
        eq(1, count(act, "noteText = \"No HUD display found\";"));
        check(count(act, "noteText = \"The rail draws over other apps.") == 1, "the overlay note is the same line");
        eq("{if(!text.contentEquals(note.getText())){Ui.say(note,text);}}", member("SpeedLimitActivity", "private void say(String text)"));
        check(flat(code("Ui")).contains("staticvoidsay(TextViewt,Strings){t.setText(s);t.setVisibility(s.isEmpty()?View.GONE:View.VISIBLE);}"), "an empty note leaves no height");
    }

    static void h8() throws Exception {
        String header = member("SpeedLimitActivity", "private void header(LinearLayout page)");
        check(header.contains("names.addView(Ui.title(this,\"ZkerHubLink\"));names.addView(Ui.text(this,AppBuild.LABEL,false,true));"), "the version is under the title");
        check(header.contains("who.addView(Ui.logo(this,Ui.dp(this,Theme.LOGO_HEADER_DP)));") && header.contains("who.addView(names);"), "the logo and the two lines in one row");
        check(header.contains("newChoiceRow(this).pushLast()") && header.contains("head.setMinimumHeight(Ui.dp(this,Theme.HUB_HEADER_H_DP))"), "the header grows from HUB_HEADER_H_DP and keeps Exit at the right");
        check(flat(code("Ui")).contains("staticLinearLayoutrow(Contextc){LinearLayoutr=newLinearLayout(c);r.setOrientation(LinearLayout.HORIZONTAL);r.setGravity(Theme.GRAVITY_CENTER_VERTICAL);"),
                "a row centres its children on the line, so the logo is centred on the two lines");
        check(header.contains("button(actions,\"Exit\",false,newRunnable(){@Overridepublicvoidrun(){exit();}});"), "Exit is in the header");
    }

    static void h10() throws Exception {
        String follow = member("SpeedLimitActivity", "private void followTheme()");
        // a real change of the window's size (or of developer mode) is the one thing that lays the page out again
        check(follow.startsWith("{if(!whatsNewOpen&&(prefs.devMode()!=devShown||MetricsLog.differs(laidDensity,laidFont,laidW,laidH,density(),fontScale(),windowDp(),heightDp())||chargeBigNow()!=chargeBig)){rebuild();return;}"), "size change rebuilds, scroll kept");
        String build = member("SpeedLimitActivity", "private void buildPage()");
        check(build.contains("laidW=windowDp();laidH=heightDp();"), "the size laid out is recorded when the page is built");
        eq(1, count(flat(code("SpeedLimitActivity")), "laidW=windowDp();"));
        // a same-size configuration change (day or night) goes to the recreate and builds nothing before it
        check(follow.contains("if(nightNow!=night){if(again.once(nightNow,night)){recreate();}}"), "day or night recreates once");
        eq(1, count(follow, "rebuild();"));
        eq("{super.onConfigurationChanged(c);logMetrics(\"config\");followTheme();}", member("SpeedLimitActivity", "public void onConfigurationChanged(Configuration c)"));
        String manifest = new String(Files.readAllBytes(probeDir.resolve("AndroidManifest.xml")), StandardCharsets.UTF_8);
        check(Pattern.compile("SpeedLimitActivity\"[^>]*configChanges=\"[^\"]*screenSize[^\"]*uiMode").matcher(manifest).find(), "the activity gets size and mode changes itself");
    }

    static void h12() throws Exception {
        String refresh = member("SpeedLimitActivity", "private void refresh()");
        check(refresh.contains("if(allowShown==granted){allowShown=!granted;allowRow.setVisibility(granted?android.view.View.GONE:android.view.View.VISIBLE);}"),
                "the row is hidden while granted, and its visibility is written on a change only");
        String speed = member("SpeedLimitActivity", "private void speedCard(LinearLayout card)");
        check(speed.contains("allowRow=buttons(card);allowShown=true;button(allowRow,\"Allowlocation\""), "the row starts shown");
        check(flat(code("GpsInputs")).contains("returncontext.checkSelfPermission(\"android.permission.ACCESS_FINE_LOCATION\")==PackageManager.PERMISSION_GRANTED;"), "granted means FINE");
        // refused for good (U16, U17): the tap opens this app's page in the system settings; any other tap asks, and every ask records itself
        String tap = member("SpeedLimitActivity", "private void allowTapped()");
        check(tap.startsWith("{if(LocationAsk.opensAppInfo(prefs.locationRefused())){try{Intentinfo=Intent.parseUri(\"package:\"+getPackageName(),0);info.setAction(APP_INFO);trip=true;startActivity(info);}")
                && tap.contains("catch(Exceptione){trip=false;ask(REQUEST_BUTTON);}return;}ask(REQUEST_BUTTON);}"), "the tap asks, or opens the app's page; if that fails the trip is cleared and it asks");
        eq("{prefs.setLocationDenials(LocationAsk.denialsAtAsk(prefs.askedLocation(),prefs.locationDenials()));prefs.setAskedLocation();"
                + "if(shouldShowRequestPermissionRationale(FINE)){prefs.setLocationSeen();}requestPermissions(newString[]{FINE,COARSE},code);}", member("SpeedLimitActivity", "private void ask(int code)"));
        check(member("SpeedLimitActivity", "private void onStartTapped(boolean auto)").contains("open.locationStep();ask(REQUEST_WITH_START);return;"), "the automatic ask is an ask too");
        eq(1, count(code("SpeedLimitActivity"), "requestPermissions("));
        check(member("SpeedLimitActivity", "public void onRequestPermissionsResult(int code, String[] permissions, int[] results)")
                .contains("LocationAsk.Historyh=LocationAsk.after(GpsInputs.permitted(this),shouldShowRequestPermissionRationale(FINE),prefs.locationSeen(),prefs.locationDenials());prefs.setLocationHistory(h.seen,h.denials,h.refused);refresh();"),
                "the answer decides, from the stored notes, whether the refusal is for good");
        check(code("SpeedLimitActivity").contains("\"android.settings.APPLICATION_DETAILS_SETTINGS\""), "the system's app page");
        // a grant clears the notes, on the answer and on every refresh (a grant made in the system settings)
        check(refresh.contains("if(granted&&prefs.locationHistoryKept()){prefs.setLocationHistory(false,0,false);}"), "a grant clears the notes");
        eq("{prefs.edit().putBoolean(LOCATION_SEEN,seen).putInt(LOCATION_DENIALS,denials).putBoolean(LOCATION_REFUSED,refused).apply();}",
                member("AppPrefs", "void setLocationHistory(boolean seen, int denials, boolean refused)"));
        // the notes are the app's own, never a setting: the guided setup's first-run test ignores each one, and a real setting still counts
        for (String key : new String[] {AppPrefs.LOCATION_REFUSED, AppPrefs.LOCATION_SEEN, AppPrefs.LOCATION_DENIALS}) {
            check(!WizardModel.hasSettings(java.util.Arrays.asList(key)), key + " is not a setting");
        }
        check(WizardModel.hasSettings(java.util.Arrays.asList(AppPrefs.LOCATION_SEEN, SettingsCodec.MARGIN)), "a margin is still a setting");
        // the decision over histories: each line is the answers of the system in turn ("D" a denial with no rationale, "R" a denial with the rationale, "G" a grant),
        // with whether an earlier build had asked; the result is what each tap did
        eq("ask;ask;info;", historyOf(false, "R", "D"));
        // an owner who refused twice before this build (it asked, no notes stored): the first tap asks and is denied at once, the second opens app info
        eq("ask;info;", historyOf(true, "D"));
        // a first prompt dismissed once asks again; dismissed twice is the second denial in a row
        eq("ask;ask;info;", historyOf(false, "D", "D"));
        // a denial that showed the rationale, then a dismissal, still asks (the rationale resets the count and stays seen)
        eq("ask;ask;", historyOf(false, "R", "R"));
        // U18: a grant stores zero and false (never deletes), so the earlier-build seed does not apply again: grant, revoke, ask, dismissed, tap = ask
        eq("ask;ask;", historyOf(true, "G", "D"));
        eq("ask;ask;", historyOf(false, "G", "D"));
        check(!flat(code("AppPrefs")).contains("remove(LOCATION_SEEN)") && !flat(code("AppPrefs")).contains("remove(LOCATION_DENIALS)"), "the notes are never deleted");
        // a grant clears it all: a later refusal starts from nothing
        check(LocationAsk.after(true, false, true, 5).refused == false && LocationAsk.after(true, true, true, 5).seen == false && LocationAsk.after(true, false, true, 5).denials == 0, "a grant clears the three notes");
        LocationAsk.History fresh = LocationAsk.after(false, false, false, 0);
        check(!fresh.refused && fresh.denials == 1 && !fresh.seen, "one denial with no rationale is not yet for good");
        // the stored notes are the whole state: a recreate in the middle (the notes read back, nothing kept in the screen) changes no answer
        LocationAsk.History again = LocationAsk.after(false, false, fresh.seen, fresh.denials);
        check(again.refused && again.denials == 2, "the second in a row is for good after a recreate");
        eq(1, LocationAsk.denialsAtAsk(true, -1));
        eq(0, LocationAsk.denialsAtAsk(false, -1));
        eq(0, LocationAsk.denialsAtAsk(true, 0));
        eq(3, LocationAsk.denialsAtAsk(true, 3));
    }

    /** The taps on Allow location against the system's answers in turn; returns what each tap did, "ask;" or "info;". Stored notes are held as the app holds them. */
    private static String historyOf(boolean askedBefore, String... answers) {
        boolean asked = askedBefore;
        boolean seen = false;
        int denials = -1;
        boolean refused = false;
        StringBuilder out = new StringBuilder();
        for (String answer : answers) {
            if (LocationAsk.opensAppInfo(refused)) {
                out.append("info;");
                break;
            }
            denials = LocationAsk.denialsAtAsk(asked, denials);
            asked = true;
            LocationAsk.History h = LocationAsk.after(answer.equals("G"), answer.equals("R"), seen || answer.equals("R"), denials);
            seen = h.seen;
            denials = h.denials;
            refused = h.refused;
            out.append("ask;");
        }
        if (LocationAsk.opensAppInfo(refused) && !out.toString().endsWith("info;")) {
            out.append("info;");
        }
        return out.toString();
    }

    /** U16 (refuter 17, P9 and P10): every home switch writes its own key and shows its own, all on by default as the quick panel reads them. */
    static void h19() throws Exception {
        String power = member("SpeedLimitActivity", "private void powerCard(LinearLayout card, int page)");
        check(power.contains("Ui.switchRow(this,\"Centre\",centreSwitch,newRunnable(){@Overridepublicvoidrun(){flipCentre();}})"), "Centre flips through flipCentre");
        check(power.contains("Ui.switchRow(this,\"HUD\",powerHudSwitch,flip(SettingsCodec.POWER_HUD))"), "the power bar's HUD switch writes POWER_HUD");
        String turn = member("SpeedLimitActivity", "private void turnCard(LinearLayout card, int page)");
        check(turn.contains("Ui.switchRow(this,\"HUD\",signalsSwitch,flip(SettingsCodec.HUD_SIGNALS))"), "the signals' HUD switch writes HUD_SIGNALS");
        eq("{returnSettingsCodec.bool(prefs.snapshot(),key,true);}", member("SpeedLimitActivity", "private boolean settingOn(String key)"));
        check(member("SpeedLimitActivity", "private Runnable flip(final String key)").contains("prefs.putBool(key,!settingOn(key));refresh();"), "a switch flips its own stored key");
        String refresh = member("SpeedLimitActivity", "private void refresh()");
        check(refresh.contains("centreSwitch.set(centreShown());") && refresh.contains("powerHudSwitch.set(settingOn(SettingsCodec.POWER_HUD));")
                && refresh.contains("signalsSwitch.set(settingOn(SettingsCodec.HUD_SIGNALS));")
                && refresh.contains("SettingsPages.powerStatus(pLook.screenLook,pLook.hudLook)")
                && refresh.contains("SettingsPages.signalStatus(SignalLook.look(snap))"), "each switch shows its own key and style");
        // the keys are the ones the quick panel flips, with the same default (on)
        String quick = flat(code("QuickItems"));
        check(quick.contains("returntoggle(store,SettingsCodec.POWER_HUD,on(item,store,session),\"HUDbar\");") && quick.contains("returntoggle(store,SettingsCodec.HUD_SIGNALS,on(item,store,session),\"HUDsignals\");")
                && quick.contains("SettingsCodec.bool(store.snapshot(),SettingsCodec.POWER_HUD,true)") && quick.contains("SettingsCodec.bool(store.snapshot(),SettingsCodec.HUD_SIGNALS,true)")
                && quick.contains("SettingsCodec.bool(store.snapshot(),SettingsCodec.POWER_FLOAT,true)"), "the quick panel's keys and defaults");
        // Centre is the quick item's own (shown and flipped), so a bar closed for this drive shows off and a tap shows it again
        eq("{returnQuickItems.on(QuickItems.Item.FLOAT_BAR,prefs,QuickSession.shared());}", member("SpeedLimitActivity", "private boolean centreShown()"));
        eq("{if(QuickSession.shared().power()==null){prefs.putBool(SettingsCodec.POWER_FLOAT,!settingOn(SettingsCodec.POWER_FLOAT));}else{QuickItems.tap(QuickItems.Item.FLOAT_BAR,0,prefs,QuickSession.shared());}refresh();}",
                member("SpeedLimitActivity", "private void flipCentre()"));
    }

    static void h13() throws Exception {
        String speed = member("SpeedLimitActivity", "private void speedCard(LinearLayout card)");
        check(speed.contains("pill(\"Chime\",chimeSwitch,newRunnable(){@Overridepublicvoidrun(){prefs.setChimeOn(!prefs.chimeOn());refresh();}})"),
                "the switch flips the stored flag and nothing local");
        check(member("SpeedLimitActivity", "private void refresh()").contains("chimeSwitch.set(prefs.chimeOn());"), "the switch shows the stored flag");
        eq("{putBool(SettingsCodec.CHIME_ON,on);}", member("AppPrefs", "void setChimeOn(boolean on)"));
        eq("{returnsettings().chimeOn;}", member("AppPrefs", "boolean chimeOn()"));
        // the quick panel flips the same key, the drive and its notification read the same flag
        check(member("QuickItems", "static Tap tap(Item item, int dir, Store store, QuickSession session)").contains("returntoggle(store,SettingsCodec.CHIME_ON,s.chimeOn,\"Chime\");"), "the quick panel's key");
        check(flat(code("DriveService")).contains("prefs.setChimeOn(ChimeToggle.next(prefs.chimeOn()));"), "the notification's key");
        check(flat(code("DriveService")).contains("if(prefs.chimeOn()==notifChime){"), "the notification follows the stored flag");
        eq(0, count(code("SpeedLimitActivity"), "boolean chimeOn"));
    }

    static void h14() throws Exception {
        String state = member("SpeedLimitActivity", "private void showState()");
        eq("{Stringnow=OpenStart.statusText(running(),carGear);if(!now.equals(statusShown)){statusShown=now;status.setText(now);}"
                + "intstate=HomeCards.driveState(running(),GpsInputs.permitted(this),android.provider.Settings.canDrawOverlays(this));"
                + "if(state!=statusState){statusState=state;Ui.paintPill(this,status,state);}}", state);
        eq(1, count(code("SpeedLimitActivity"), "status.setText("));
        check(member("SpeedLimitActivity", "private void refresh()").contains("readGear();showState();"), "the chip follows the gear read of every refresh");
        for (Event.Gear g : Event.Gear.values()) {
            String t = OpenStart.statusText(true, g);
            eq("Running · " + (g == Event.Gear.UNKNOWN ? "—" : g.name()), t);
            eq("Stopped · " + (g == Event.Gear.UNKNOWN ? "—" : g.name()), OpenStart.statusText(false, g));
        }
        // the title row is the wrapping row with its last child pushed right: when the chip does not fit beside the name it drops under it, and the name keeps its width
        String card = member("SpeedLimitActivity", "private LinearLayout card(SettingsPages.Card c)");
        check(card.contains("ChoiceRowhead=newChoiceRow(this).pushLast().labelMin(Ui.dp(this,Theme.HUB_CARD_MIN_DP));head.addView(name);") && !card.contains("\"Testchime\""), "Test chime removed from Speed limit card header");
        String header = member("SpeedLimitActivity", "private void header(LinearLayout page)");
        check(header.contains("status=Ui.chip(this,HomeCards.GREY,\"\");status.setMinWidth(chipWidth());actions.addView(status);button(actions,\"Appsettings\""), "the chip leads the right-hand group, as wide as its widest text (U26, U27a)");
        check(!card.contains("status"), "the Speed limit header has no chip");
        // the real decision, at the column's 344 dp inside: the name is measured whole, the chip does not fit beside it, so it stacks and the name is never re-measured narrower
        final int[] sizes = {230, 40, 140, 56};
        final int[] asked = {0};
        int[] real = ChoiceRow.layout(true, 0, 344, 12, Theme.HUB_CARD_MIN_DP, 2, new ChoiceRow.Sizer() {
            @Override
            public int[] size(int child, int atMost) {
                if (child == 0 && atMost < 230) {
                    asked[0]++;
                }
                return new int[] {sizes[2 * child], sizes[2 * child + 1]};
            }
        });
        eq(0, asked[0]);
        check(real[3] > 0, "the chip is under the name: " + java.util.Arrays.toString(real));
        int[] plan = ChoiceRow.plan(true, 0, 344, 12, new int[] {230, 140}, new int[] {40, 56});
        check(plan[2] == 0 && plan[3] > 0, "the chip drops under the name at 1.3, the name is not squeezed: " + java.util.Arrays.toString(plan));
        plan = ChoiceRow.plan(true, 0, 344, 12, new int[] {170, 140}, new int[] {32, 56});
        eq(344 - 140, plan[2]);
    }

    static void h15() throws Exception {
        String act = code("SpeedLimitActivity");
        eq(1, count(act, "carFeed.bind("));
        check(member("SpeedLimitActivity", "private void buildPage()").contains("carFeed.bind(newCarSink());cards(page);"), "the page binds the feed before it builds any card");
        check(!member("SpeedLimitActivity", "private void hudCard(LinearLayout card)").contains("carFeed") && !member("SpeedLimitActivity", "private void buildCheckSwitch(LinearLayout page)").contains("carFeed.bind"),
                "no card binds the feed");
    }

    static void h16() throws Exception {
        // every screen of ours reports its start and its stop once, and the page building and rebuilding report nothing
        eq("{super.onStart();AppStart.started();if(recreated){recreated=false;}elseif(!trip){open.opened();}trip=false;}", member("SpeedLimitActivity", "protected void onStart()"));
        eq("{AppStart.stopped(this);super.onStop();}", member("SpeedLimitActivity", "protected void onStop()"));
        eq(1, count(code("SpeedLimitActivity"), "AppStart.started()"));
        eq(1, count(code("SpeedLimitActivity"), "AppStart.stopped("));
        for (String m : new String[] {"private void buildPage()", "private void rebuild()", "private void cards(LinearLayout page)", "private void followTheme()"}) {
            check(!member("SpeedLimitActivity", m).contains("AppStart"), m + " counts no start or stop");
        }
        // H17: Exit is in the header at the app's 48 dp target, ends everything through AppExit, then the screen closes
        eq(48, Theme.APP_TOUCH_DP);
        eq("{AppExit.all(this);finish();}", member("SpeedLimitActivity", "private void exit()"));
        check(member("Ui", "private static TextView button(Context c, String s, boolean filled, final Runnable action, final boolean overlay)").contains("b.setMinHeight(dp(c,overlay?Theme.TOUCH_MIN_DP:UiSize.touchDp(sizeIndex(c))))"),
                "a button is at least 48 dp high");
        check(member("SpeedLimitActivity", "private void header(LinearLayout page)").contains("button(actions,\"Exit\",false,newRunnable(){@Overridepublicvoidrun(){exit();}});"), "Exit is in the header");
    }

    static void h18() throws Exception {
        List<SettingsPages.Card> cards = SettingsPages.cards(false);
        int[][] at = PageFrame.hubPlaces(cards, 4, false);
        int[] before = HubGrid.plan(at, 4, 1000, 10, new int[] {400, 100, 120, 110, 56, 56, 56, 56});
        int[] after = HubGrid.plan(at, 4, 1000, 10, new int[] {448, 100, 120, 110, 56, 56, 56, 56});
        // the extra 48 dp goes to the first row: the three cards beside keep one top and one bottom, and the strip keeps its height
        for (int i = 1; i <= 3; i++) {
            eq(after[1], after[4 * i + 1]);
            eq(after[3] - 56 - 10, after[4 * i + 3]);
        }
        eq(before[4 * 3 + 3] + 48, after[4 * 3 + 3]);
        eq(56, after[4 * 4 + 3]);
        eq(56, after[4 * 5 + 3]);
        eq(56, after[4 * 6 + 3]);
        eq(after[4 * 4 + 1] + after[4 * 4 + 3], after[1] + after[3]);
        eq(before[4 * 8] + 48, after[4 * 8]);
        // the cards fill their cells, so a card of the first row sits flush with its neighbours at the same top
        check(code("HubGrid").contains("getChildAt(i).layout(x, y, x + planned[4 * i + 2], y + planned[4 * i + 3]);"), "every card fills its cell");
        check(flat(code("Ui")).contains("staticViewfill(Contextc){returnnewView(c);}") && flat(code("Ui")).contains("newLinearLayout.LayoutParams(-1,0,1f)"), "what ends a card is pushed to its bottom");
    }

    /* ------------------------------------------------------------------ U26, U27, U27a to U27d (builder-37): J1 to J15, C11 to C16 */

    /** The four pills of the Speed limit card, label and switch to the call that flips it, from the card's flat source. */
    private static java.util.Map<String, String> pillFlips(String speedCard) {
        java.util.Map<String, String> out = new java.util.LinkedHashMap<>();
        Matcher m = Pattern.compile("pill\\(\"(\\w+)\",(\\w+),(flip\\(SettingsCodec\\.\\w+\\)|newRunnable\\(\\)\\{@Overridepublicvoidrun\\(\\)\\{prefs\\.set\\w+\\(!prefs\\.\\w+\\(\\)\\);refresh\\(\\);\\}\\})\\)").matcher(speedCard);
        while (m.find()) {
            out.put(m.group(1) + ":" + m.group(2), m.group(3));
        }
        return out;
    }

    /** The checks of J14, C12 and C16 on one source of the card and its refresh: each pill flips exactly its own key and shows it. */
    private static void checkPills(String speed, String refresh) {
        java.util.Map<String, String> flips = pillFlips(speed);
        eq(6, flips.size());
        eq("flip(SettingsCodec.SL_SCREEN)", flips.get("Screen:screenSwitch"));
        eq("flip(SettingsCodec.WARN_VISUAL)", flips.get("Visual:visualSwitch"));
        eq("flip(SettingsCodec.CAM_ON)", flips.get("Cam:speedCamSwitch"));
        eq("flip(SettingsCodec.CAM_CHIME)", flips.get("Chime:speedCamChimeSwitch"));
        eq("newRunnable(){@Overridepublicvoidrun(){prefs.setHudOn(!prefs.hudOn());refresh();}}", flips.get("HUD:hudSwitch"));
        eq("newRunnable(){@Overridepublicvoidrun(){prefs.setChimeOn(!prefs.chimeOn());refresh();}}", flips.get("Chime:chimeSwitch"));
        check(refresh.contains("screenSwitch.set(prefs.slScreen());") && refresh.contains("hudSwitch.set(prefs.hudOn());")
                && refresh.contains("visualSwitch.set(prefs.warnVisual());") && refresh.contains("chimeSwitch.set(prefs.chimeOn());")
                && refresh.contains("speedCamSwitch.set(cam.on);") && refresh.contains("speedCamChimeSwitch.set(cam.chime);"), "each pill shows its own stored value");
    }

    private static void fails(Runnable r, String what) {
        try {
            r.run();
        } catch (AssertionError expected) {
            return;
        }
        throw new AssertionError("a plant went uncaught: " + what);
    }

    static void u27Switches() throws Exception {
        final String speed = member("SpeedLimitActivity", "private void speedCard(LinearLayout card)");
        final String refresh = member("SpeedLimitActivity", "private void refresh()");
        checkPills(speed, refresh);
        // Screen and HUD over Visual and Chime (U27d)
        check(speed.indexOf("pill(\"Screen\"") < speed.indexOf("pill(\"HUD\"") && speed.indexOf("pill(\"HUD\"") < speed.indexOf("pill(\"Visual\"")
                && speed.indexOf("pill(\"Visual\"") < speed.indexOf("pill(\"Chime\""), "Screen, HUD, Visual, Chime in reading order");
        eq(3, count(speed, "pills(card,"));
        // the plants: two keys swapped on the card, a pill that flips another switch's key, a pill that shows another key
        fails(() -> checkPills(speed.replace("flip(SettingsCodec.SL_SCREEN)", "@@").replace("flip(SettingsCodec.WARN_VISUAL)", "flip(SettingsCodec.SL_SCREEN)").replace("@@", "flip(SettingsCodec.WARN_VISUAL)"), refresh), "Screen and Visual keys swapped");
        fails(() -> checkPills(speed.replace("prefs.setHudOn(!prefs.hudOn())", "prefs.setChimeOn(!prefs.chimeOn())"), refresh), "HUD pill flips the chime");
        fails(() -> checkPills(speed, refresh.replace("screenSwitch.set(prefs.slScreen());", "screenSwitch.set(prefs.warnVisual());")), "Screen pill shows the visual key");
        // the real stored values: each default is on, each key is its own, and a change of one leaves the other three
        WizardTests.Store store = new WizardTests.Store();
        AppPrefs prefs = new AppPrefs(store);
        check(prefs.slScreen() && prefs.warnVisual() && prefs.hudOn() && prefs.chimeOn(), "Screen, Visual, HUD and Chime are on by default");
        prefs.setChimeOn(true);
        eq("sl_screen", SettingsCodec.SL_SCREEN);
        eq("warn_visual", SettingsCodec.WARN_VISUAL);
        prefs.putBool(SettingsCodec.SL_SCREEN, false);
        check(!prefs.slScreen() && prefs.warnVisual() && prefs.hudOn() && prefs.chimeOn(), "Screen off touches no other");
        prefs.putBool(SettingsCodec.SL_SCREEN, true);
        prefs.putBool(SettingsCodec.WARN_VISUAL, false);
        check(prefs.slScreen() && !prefs.warnVisual() && prefs.hudOn() && prefs.chimeOn() && prefs.settings().masterOn, "Visual off touches no other, and the master stays");
        prefs.putBool(SettingsCodec.WARN_VISUAL, true);
        prefs.setHudOn(false);
        check(prefs.slScreen() && prefs.warnVisual() && !prefs.hudOn() && prefs.chimeOn(), "HUD off touches no other");
        prefs.setHudOn(true);
        prefs.setChimeOn(false);
        check(prefs.slScreen() && prefs.warnVisual() && prefs.hudOn() && !prefs.chimeOn() && prefs.settings().masterOn, "Chime off touches no other");
        // a wrong type or a missing key reads as on
        store.data.put(SettingsCodec.SL_SCREEN, "x");
        store.data.remove(SettingsCodec.WARN_VISUAL);
        check(prefs.slScreen() && prefs.warnVisual(), "an unreadable value is on");
        // J12, J13: no chip, no title switch, and no Test chime in the header; the gear row left the card
        String card = member("SpeedLimitActivity", "private LinearLayout card(SettingsPages.Card c)");
        check(!card.contains("status") && !card.contains("\"Testchime\"") && !speed.contains("\"Testchime\"") && !speed.contains("\"Geartones\""), "the header has no chip and no Test chime; the gear row left the card");
        check(speed.contains("warnOff=label(card,\"Over-limitwarningoffinSettings\",false,true);"), "the warning-off line");
        check(refresh.contains("prefs.settings().masterOn?android.view.View.GONE:android.view.View.VISIBLE;"), "the line shows only while the master is off");
        // J9, J15: Settings with Map in one row; Allow location with its note in one row
        check(speed.contains("ChoiceRowdrive=buttons(card);button(drive,\"Mapandcorrections\"") && speed.contains("besideAllow=Ui.text(this,\"\",false,true);allowRow.addView(besideAllow,Ui.wrap(this,true));"), "the map alone in its row (the settings icon is the head row's), and Allow location with its note");
        check(refresh.contains("Stringpermissions=HomeCards.permissionLine(granted,internet);show(location,permissions);") && refresh.contains("location.setVisibility(locationLine)"), "the allowed line shows only while allowed");
    }

    static void u27Gear() throws Exception {
        final String card = member("SpeedLimitActivity", "private void gearCard(LinearLayout card)");
        check(card.contains("Ui.tapSwitch(this,gearSwitch,newRunnable(){@Overridepublicvoidrun(){prefs.setGearOn(!prefs.gearTones().on);refresh();}})"), "the Gear tones switch flips g_on through setGearOn");
        check(card.contains("openPage(SettingsPages.GEAR).run();"), "the summary opens the Gear tones tab");
        check(member("SpeedLimitActivity", "private Runnable settingsOf(SettingsPages.Card c)").contains("c.id==SettingsPages.CARD_GEAR") && member("SpeedLimitActivity", "private Runnable settingsOf(SettingsPages.Card c)").contains("returnopenPage(c.page);"),
                "the settings icon of the card's head opens the Gear tones tab");
        check(card.contains("player.previewGear(t.testTone(carGear),t.volume);") && card.contains("\"Testtone\""), "Test tone plays the gear's tone at the stored volume");
        check(card.contains("gearLine.setSingleLine(true);gearLine.setEllipsize(android.text.TextUtils.TruncateAt.END);"), "the summary ellipsizes before the buttons wrap");
        eq("{returnnewRunnable(){@Overridepublicvoidrun(){prefs.setSettingsPage(page);startActivity(newIntent(SpeedLimitActivity.this,SettingsActivity.class));}};}", member("SpeedLimitActivity", "private Runnable openPage(final int page)"));
        SettingsPages.Card gear = SettingsPages.card(SettingsPages.CARD_GEAR);
        eq(SettingsPages.GEAR, gear.page);
        eq("Gear tones", gear.name);
        check(gear.pair && !gear.wide && !gear.tall && !gear.dev && !gear.soon, "Gear tones is a one-column pair card shown in every mode (C4)");
        check(!card.contains("hubSlim") && !member("SpeedLimitActivity", "private LinearLayout card(SettingsPages.Card c)").contains("gearCard(name)"), "a card like the others, not a strip");
        // plants: the summary opening another tab, a switch on another key
        fails(() -> check(card.replace("openPage(SettingsPages.GEAR).run();", "openPage(SettingsPages.CHIME).run();").contains("openPage(SettingsPages.GEAR).run();"), "summary opens the Gear tab"), "the summary opens another tab");
        eq("{putBool(SettingsCodec.GEAR_ON,on);}", member("AppPrefs", "void setGearOn(boolean on)"));
        final String planted = member("AppPrefs", "void setGearOn(boolean on)").replace("GEAR_ON", "HUD_ON");
        fails(() -> eq("{putBool(SettingsCodec.GEAR_ON,on);}", planted), "the switch on another key");
        // the own glyph (O5): a feature icon after the Signals one, from its own Theme row: a gate and four positions
        eq(8, Icons.FEATURE_GEAR);
        eq(Icons.FEATURE_BSM + 1, Theme.ICON_FEATURE_LINES.length);
        eq(Theme.ICON_FEATURE_LINES.length, Theme.ICON_FEATURE_CIRCLE.length);
        eq(Theme.ICON_FEATURE_LINES.length, Theme.ICON_FEATURE_BOX.length);
        check(Theme.ICON_FEATURE_LINES[Icons.FEATURE_GEAR].length == 4 && Theme.ICON_FEATURE_BOX[Icons.FEATURE_GEAR].length == 5, "a gate and four positions");
        eq(Icons.FEATURE_GEAR, gear.icon);
    }

    static void u27Places() throws Exception {
        // J10: below four columns every card is full width or one column in order, nothing overlaps
        for (boolean dev : new boolean[] {false, true}) {
            for (int columns = 1; columns <= 3; columns++) {
                int[][] at = PageFrame.hubPlaces(SettingsPages.cards(dev), columns, false);
                filled(at, columns);
                for (int[] p : at) {
                    check(p[1] == 1 || p[1] == columns, "a card is one column or the full width: " + cell(p));
                }
            }
        }
        eq("0,3,0,1 | 0,1,1,1 | 1,1,1,1 | 2,1,1,1 | 0,3,2,1 | 0,3,3,1 | 0,3,4,1 | 0,1,5,1 | 1,1,5,1", places(true, 3));
        eq("0,1,0,1 | 0,1,1,1 | 0,1,2,1 | 0,1,3,1 | 0,1,4,1 | 0,1,5,1 | 0,1,6,1 | 0,1,7,1", places(false, 1));
        // a pair card with no tall card before it is a row of its own, and the plain compact card after it takes one column (A6: Blind spot is a pair card now)
        List<SettingsPages.Card> two = new ArrayList<>();
        two.add(SettingsPages.card(SettingsPages.CARD_GEAR));
        two.add(SettingsPages.card(SettingsPages.CARD_READINGS));
        int[][] at = PageFrame.hubPlaces(two, 4, false);
        eq("0,4,0,1", cell(at[0]));
        eq("0,1,1,1", cell(at[1]));
        // a plant: a layout where Camera still takes the three columns beside Speed limit is not the one built
        check(!places(false, 4).equals("0,1,0,2 | 1,1,0,1 | 2,1,0,1 | 3,1,0,1 | 1,3,1,1 | 0,4,2,1"), "the old places are gone");
        check(!places(false, 4).contains("1,2,1,1"), "Gear tones no longer takes two columns (charge-tracker C4)");
    }

    static void u27Fit() throws Exception {
        // J1 to J5 (designer-32 addendum; browser metrics calibrated on one 0.13.1 emulator shot, so the arithmetic is the designer's, not an emulator measurement):
        // the grid is HUD 254 over a second row of 101 (Gear tones, Sprint, Charging: each taken at Sprint's 101 dp, an assumption the emulator rows of E5 measure) beside Speed limit at its tallest, 367; the page is the grid and 180
        int visible849 = 730;
        int visible697 = 587;
        int width = 1600 - 2 * Theme.PAGE_PAD_DP;
        for (int s : new int[] {307, 341, 333, 367}) {
            int[] plan = HubGrid.plan(PageFrame.hubPlaces(SettingsPages.cards(false), 4, false), 4, width, Theme.SPACE_L_DP, new int[] {s, 254, 120, 110, 101, 101, 101, 101});
            eq(488, plan[4 * 8]);
            int page = plan[4 * 8] + 180;
            check(visible849 - page >= 62, "developer mode off fits at 849 with Speed limit at " + s);
        }
        int[] dev = HubGrid.plan(PageFrame.hubPlaces(SettingsPages.cards(true), 4, false), 4, width, Theme.SPACE_L_DP, new int[] {367, 254, 120, 110, 101, 101, 101, 101, 101});
        // Blind spot and Car readings share row 2 as compact one-column cards (488 dp total, fits without scrolling at 849)
        eq(488, dev[4 * 9]);
        check(visible849 - (dev[4 * 9] + 180) >= 62, "developer mode on fits at 849 with compact row 2");
        // a Speed limit card taller than the grid grows the first row, never the strip row
        int[] taller = HubGrid.plan(PageFrame.hubPlaces(SettingsPages.cards(false), 4, false), 4, width, Theme.SPACE_L_DP, new int[] {400, 254, 120, 110, 101, 101, 101, 101});
        eq(101, taller[4 * 5 + 3]);
        eq(101, taller[4 * 6 + 3]);
        eq(400, taller[3]);
        check(code("SpeedLimitActivity").contains("scroll = new ScrollView(this);"), "the page is a scroll view");
    }

    static void u27Chip() throws Exception {
        String chip = member("SpeedLimitActivity", "private int chipWidth()");
        check(chip.contains("OpenStart.statusText(true,Event.Gear.D)") && chip.contains("OpenStart.statusText(false,Event.Gear.UNKNOWN)") && chip.contains("widest=Math.max(widest,probe.getMeasuredWidth());"),
                "the chip is as wide as the wider of Running D and Stopped -");
        // J6: the three texts of the case are no wider than the widest, by the TextWidth model at the chip's size (the real width is measured at run time)
        final int widest = TextWidth.dp(OpenStart.statusText(true, Event.Gear.D), Theme.TEXT_SECONDARY_SP, Theme.PERCENT);
        for (String t : new String[] {OpenStart.statusText(false, Event.Gear.P), OpenStart.statusText(true, Event.Gear.D), OpenStart.statusText(false, Event.Gear.UNKNOWN)}) {
            check(TextWidth.dp(t, Theme.TEXT_SECONDARY_SP, Theme.PERCENT) <= widest, t + " is not wider than the widest");
        }
        fails(() -> check(TextWidth.dp(OpenStart.statusText(true, Event.Gear.D) + " now", Theme.TEXT_SECONDARY_SP, Theme.PERCENT) <= widest, "plant"), "a longer text than the widest");
        String header = member("SpeedLimitActivity", "private void header(LinearLayout page)");
        int at = header.indexOf("actions.addView(status);");
        check(at > 0 && at < header.indexOf("button(actions,\"Appsettings\"") && header.indexOf("button(actions,\"Appsettings\"") < header.indexOf("button(actions,\"Exit\""), "the chip, then App settings, then Exit");
        eq(1, count(code("SpeedLimitActivity"), "status = Ui.chip("));
        eq(1, count(code("SpeedLimitActivity"), "status.setText("));
    }

    static void u27fPills() throws Exception {
        eq(12, Theme.HOME_PILL_PAD_DP);
        eq(8, Theme.HOME_PILL_GAP_DP);
        // The label-fit measurement with the TextWidth model is not here: "Screen" and "Visual" do not fit by that model (builder-40 report), so it waits for a ruling
        // the pills read those two Theme values, and only the pills: the shared switch rows keep their own
        String act = flat(code("SpeedLimitActivity"));
        check(act.contains("Ui.switchRow(this,label,sw,flip,Theme.HOME_PILL_PAD_DP,Theme.HOME_PILL_PAD_DP,Theme.HOME_PILL_GAP_DP)"), "the home pills take the home padding and gap");
        String ui = flat(code("Ui"));
        check(ui.contains("returnswitchRow(c,label,sw,flip,Theme.BUTTON_PAD_DP,Theme.SPACE_M_DP,Theme.TARGET_GAP_DP);"), "the other switch rows keep the old padding and gap");
        check(ui.contains("row.setPadding(dpk(c,padStartDp),0,dpk(c,padEndDp),0);") && ui.contains("LinearLayout.LayoutParamsgap=wrap(c,false);gap.leftMargin=dpk(c,gapDp);"), "the row's padding and gap come from its arguments");
    }

    /** The names of receivers a method measures and also gives setText, setTextSize or setMinWidth without ever giving them layout params or adding them to a parent. */
    private static java.util.List<String> measuredThenChanged(String src) {
        java.util.List<String> bad = new java.util.ArrayList<>();
        int depth = 0;
        int start = -1;
        for (int i = 0; i < src.length(); i++) {
            char ch = src.charAt(i);
            if (ch == '{') {
                depth++;
                if (depth == 2) {
                    start = i;
                }
            } else if (ch == '}') {
                if (depth == 2 && start >= 0) {
                    String body = src.substring(start, i + 1);
                    Matcher m = Pattern.compile("(\\w+)\\.measure\\(").matcher(body);
                    while (m.find()) {
                        String r = m.group(1);
                        boolean changed = Pattern.compile("\\b" + r + "\\.(setText|setTextSize|setMinWidth)\\(").matcher(body).find();
                        boolean params = body.contains(r + ".setLayoutParams(") || Pattern.compile("addView\\(\\s*" + r + "\\b").matcher(body).find();
                        if (changed && !params && !bad.contains(r)) {
                            bad.add(r);
                        }
                    }
                }
                depth--;
            }
        }
        return bad;
    }

    static void u27gMeasured() throws Exception {
        java.util.List<String> all = new java.util.ArrayList<>();
        try (java.util.stream.Stream<Path> files = Files.list(probeDir.resolve("src/com/zkerhub/link/app"))) {
            for (Path f : (Iterable<Path>) files.filter(x -> x.toString().endsWith(".java"))::iterator) {
                String name = f.getFileName().toString().replace(".java", "");
                for (String r : measuredThenChanged(code(name))) {
                    all.add(name + ":" + r);
                }
            }
        }
        check(all.isEmpty(), "views measured and then changed without layout params: " + all);
        // plant 1: the old chipWidth (one probe, setText in the loop, measured each time)
        String old = "class A {\n void f() {\n TextView probe = Ui.chip(this, 1, \"\");\n for (String s : x) {\n probe.setText(s);\n probe.measure(a, b);\n }\n }\n}";
        check(!measuredThenChanged(old).isEmpty(), "plant: the old chipWidth is caught");
        // plant 2: a second setText after the measure, in another member
        String second = "class A {\n void g() {\n TextView t = Ui.chip(this, 1, \"a\");\n t.measure(a, b);\n t.setText(\"b\");\n }\n}";
        check(!measuredThenChanged(second).isEmpty(), "plant: a second setText after measure is caught");
        // a view that has layout params is allowed
        check(measuredThenChanged("class A {\n void h() {\n t.measure(a, b);\n t.setText(s);\n row.addView(t, p);\n }\n}").isEmpty(), "an added view is allowed");
        String chip = member("SpeedLimitActivity", "private int chipWidth()");
        check(chip.contains("Ui.chip(this,HomeCards.GREY,s)") && !chip.contains(".setText("), "chipWidth makes a new chip for each text");
    }

    static void u27gPillLine() throws Exception {
        String pill = member("SpeedLimitActivity", "private LinearLayout pill(");
        check(pill.contains("((TextView)p.getChildAt(0)).setMaxLines(1);"), "the pill label is one line");
        fails(() -> check(pill.replace("setMaxLines(1)", "setMaxLines(2)").contains("setMaxLines(1);"), "plant"), "a label allowed two lines");
    }

    static void u27fRail() throws Exception {
        String quick = code("QuickControl");
        String flatQuick = flat(quick);
        String def = member("QuickControl", "private boolean railOnScreen()");
        eq("{returnsession.railShown()&&prefs.slScreen();}", def);
        // every place asks the one predicate; the session flag alone is read nowhere else in the class
        eq(1, count(flatQuick, "session.railShown()"));
        eq(4, count(flatQuick, "railOnScreen()") - 1);
        // the plants: each of the four places reading the session flag alone
        for (int at = flatQuick.indexOf("railOnScreen()"), k = 0; at >= 0; at = flatQuick.indexOf("railOnScreen()", at + 1), k++) {
            if (flatQuick.startsWith("railOnScreen(){", at)) {
                continue;
            }
            final String planted = flatQuick.substring(0, at) + "session.railShown()" + flatQuick.substring(at + "railOnScreen()".length());
            fails(() -> eq(1, count(planted, "session.railShown()")), "place " + k + " reads railShown alone");
        }
        // the popup's placing asks it too (the stay rule is called with it)
        check(flatQuick.contains("QuickPlace.railPanelStays(o.hidden,rail.dragging(),railOnScreen())"), "the docked panel stays only while the rail is on screen");
        // C13 and the edge: the edge light and the HUD sign never read sl_screen
        String drive = code("DriveService");
        eq(1, count(drive, "slScreen"));
        String edge = member("DriveService", "private void applyEdge()");
        check(!edge.contains("slScreen") && edge.contains("session.edgeShown(look.edge)"), "the edge light does not read sl_screen");
        check(!flat(code("QuickSession")).contains("slScreen") && !member("DriveService", "private void applyHud()").contains("slScreen"), "nor the session's edge and HUD rules, nor the HUD");
        fails(() -> check(!edge.replace("session.edgeShown(look.edge)", "session.edgeShown(look.edge&&prefs.slScreen())").contains("slScreen"), "plant"), "an edge light gated on sl_screen");
    }

    static void u27Behaviour() throws Exception {
        // C13: Screen off takes the rail window down through the one gate, and only that: the HUD and the Quick button read other flags
        String drive = flat(code("DriveService"));
        check(drive.contains("privatebooleanrailUp(){returnsession.railShown()&&!ownHides()&&prefs.slScreen();}"), "the rail's gate reads sl_screen");
        check(drive.contains("controller.quick(session.snoozing(),QuickItems.visualOff(prefs,session),session.hidden());"), "C14: the stored visual switch joins the session's, in the one predicate");
        check(!member("DriveService", "private void applyHud()").contains("slScreen") && drive.contains("session.hudShown(prefs.hudOn())"), "the HUD does not read the screen switch");
        check(Settings.defaults().masterOn, "the master is on by default");
        check(member("DriveController", "void quick(boolean snoozed, boolean visualOff, boolean hidden)").contains("booleanvisual=!snoozed&&!visualOff;"), "visual = not snoozed and not off");
        // C16: both keys have a row in Settings, a place in one section Reset and in the global Reset
        String act = flat(code("SettingsActivity"));
        check(act.contains("widgets.toggle(\"Showonthecentrescreen\"") && act.contains("SettingsCodec.SL_SCREEN,newWidgets.Value(){@Overridepubliclongget(){returnprefs.slScreen()?1:0;}}"), "Speed limit > Sign has the Screen row on sl_screen");
        check(act.contains("whenOverLimit(widgets.toggle(\"Visualwarning\"") && act.contains("SettingsCodec.WARN_VISUAL,newWidgets.Value(){@Overridepubliclongget(){returnprefs.warnVisual()?1:0;}}"), "Speed limit > Over-limit has the Visual warning row on warn_visual");
        check(java.util.Arrays.asList(SectionKeys.of(SettingsPages.SIGN)).contains(SettingsCodec.SL_SCREEN) && java.util.Arrays.asList(SectionKeys.of(SettingsPages.OVER)).contains(SettingsCodec.WARN_VISUAL), "the section Resets own them");
        check(java.util.Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.SL_SCREEN) && java.util.Arrays.asList(SettingsCodec.RESET_KEYS).contains(SettingsCodec.WARN_VISUAL), "Reset all puts both back");
        for (String key : new String[] {SettingsCodec.SL_SCREEN, SettingsCodec.WARN_VISUAL}) {
            int owners = 0;
            for (int p = 0; p < SettingsPages.NAMES.length; p++) {
                owners += java.util.Arrays.asList(SectionKeys.of(p)).contains(key) ? 1 : 0;
            }
            eq(1, owners);
        }
        // the Settings row and the home pill are one key
        WizardTests.Store store = new WizardTests.Store();
        AppPrefs prefs = new AppPrefs(store);
        prefs.putBool(SettingsCodec.WARN_VISUAL, false);
        check(!prefs.warnVisual() && Boolean.FALSE.equals(store.data.get("warn_visual")), "the page's switch turned it off for the home pill");
    }
}
