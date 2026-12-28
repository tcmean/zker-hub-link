package com.zkerhub.link.app;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The faults seen on the emulator (release-1-1-1 brief 15). What only a screen can show is pinned on the source. */
public final class Emulator15Tests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private Emulator15Tests() {
    }

    public static void runAll(Path dir) throws Exception {
        probeDir = dir;
        passed = 0;
        failures.clear();
        run("every text under an edit shows whole at 1600 dp and narrower", Emulator15Tests::editTexts);
        run("the editor is painted again on return when the appearance changed, and keeps what was entered", Emulator15Tests::editorAppearance);
        run("the charging page is painted again on return when the appearance changed", Emulator15Tests::chargeAppearance);
        run("every map card writes its counts the same way", Emulator15Tests::counts);
        run("a region named as its country is written once", Emulator15Tests::titles);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " emulator-find cases failed: " + failures);
        }
    }

    private interface Case {
        void run() throws Exception;
    }

    private static void run(String name, Case c) {
        try {
            c.run();
            passed++;
            System.out.println("ok   emulator 15: " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL emulator 15: " + name + ": " + t);
        }
    }

    private static void eq(Object want, Object got) {
        if (want == null ? got != null : !want.equals(got)) {
            throw new AssertionError("expected <" + want + "> but was <" + got + ">");
        }
    }

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }

    /** The room for an edit's reason: one of two equal columns, less the row's padding and the warning sign. */
    private static int reasonDp(int window) {
        return (window - 2 * Theme.PAGE_PAD_DP - Theme.COLUMN_GUTTER_DP) / 2 - 3 * Theme.TARGET_GAP_DP - Theme.ICON_LARGE_DP;
    }

    private static void editTexts() throws Exception {
        for (int state = 0; state <= EditHealth.UNKNOWN; state++) {
            for (boolean named : new boolean[] {true, false}) {
                String t = EditHealth.text(new EditHealth.Answer(state, "Peninsular Malaysia, Singapore"), named);
                if (t == null) {
                    continue;
                }
                check(t.length() <= Theme.LABEL_MAX_CHARS, t.length() + " characters: " + t);
                // 1600 dp is the emulator and the car window (1600x849); 1000 dp is the narrowest of the layout grid
                for (int window : new int[] {1600, 1000}) {
                    int lines = TextWidth.lines(t, Theme.TEXT_SECONDARY_SP, 100, reasonDp(window));
                    check(lines <= 3, lines + " lines at " + window + ": " + t);
                }
            }
        }
        for (boolean named : new boolean[] {true, false}) {
            String gone = EditHealth.text(new EditHealth.Answer(EditHealth.NOT_WORKING, ""), named);
            for (String part : new String[] {"not in any map on this device", "Removed a map? Download it again.", "Road redrawn?", named ? "Find road" : "on the map"}) {
                check(gone.contains(part), "missing " + part + ": " + gone);
            }
        }
        SourcePins pins = new SourcePins(probeDir);
        String list = pins.flat("EditsList");
        check(list.contains("row.why.setText(why==null?\"\":why);"), "the reason is set whole");
        check(!list.contains("setMaxLines(") && !list.contains("setLines(") && !list.contains("setSingleLine(") && !list.contains("setEllipsize("), "the row grows with its text");
    }

    private static void editorAppearance() throws Exception {
        SourcePins pins = new SourcePins(probeDir);
        check(pins.body("CorrectionsActivity", "protected void onResume()", 1).contains("if(appearanceDiffers()||builtMetricsDiffer()){retheme();}"), "onResume repaints");
        pins.same("CorrectionsActivity", "private boolean appearanceDiffers()", """
                {
                    Options o = prefs.options();
                    return Theme.nightFor(o.theme, getResources().getConfiguration().uiMode) != night || o.opacity != opacity;
                }
                """);
        check(pins.body("CorrectionsActivity", "private void applyTheme()", 1).contains("opacity=o.opacity;"), "what it was drawn with is kept");
        String re = pins.body("CorrectionsActivity", "private void retheme()", 1);
        for (String part : new String[] {"CameraMapPanelsheet=cameraEditor;", "cameraEditor.takeOver(sheet);", "Stringquery=search==null?\"\":search.query();",
                "search.setQuery(query);", "editor.restorePending(chosen);", "showTab(tab);", "if(addingCamera){addCamButton.setText("}) {
            check(re.contains(part), "retheme lacks " + part);
        }
        String restore = pins.body("CameraMapPanel", "void takeOver(CameraMapPanel old)", 1);
        for (String field : new String[] {"moving", "addingNew", "sourceId", "sourceBuiltIn", "sourceMuted", "pendingLatE6", "pendingLonE6", "pendingType", "pendingBearing", "pendingRoad", "pendingSide"}) {
            check(restore.contains(field + "=old." + field + ";"), "the camera sheet loses " + field);
        }
    }

    private static void chargeAppearance() throws Exception {
        SourcePins pins = new SourcePins(probeDir);
        check(pins.body("ChargeActivity", "protected void onResume()", 1).contains("booleanrepaint=appearanceDiffers();if(repaint){applyTheme();}if(repaint||builtMetricsDiffer()"), "onResume repaints");
        pins.same("ChargeActivity", "private boolean appearanceDiffers()", """
                {
                    Options o = app.options();
                    return Theme.nightFor(o.theme, getResources().getConfiguration().uiMode) != night || o.opacity != opacity;
                }
                """);
        check(pins.body("ChargeActivity", "private void applyTheme()", 1).contains("opacity=o.opacity;"), "what it was drawn with is kept");
    }

    private static void counts() throws Exception {
        Method count = PackMeta.class.getDeclaredMethod("count", int.class);
        eq("57,928", count.invoke(null, 57928));
        eq("280", count.invoke(null, 280));
        eq("1,002,005", count.invoke(null, 1002005));
        SourcePins pins = new SourcePins(probeDir);
        String page = pins.flat("MapsPage");
        for (String v : new String[] {"p.shownRoads()", "p.shownCameras()", "r.shownRoads()", "r.shownCameras()"}) {
            check(page.contains("meta.append(PackMeta.count(" + v + "))"), "a card writes " + v + " its own way");
        }
    }

    private static void titles() throws Exception {
        eq("Singapore", title("Singapore", "Singapore"));
        eq("Malaysia — Peninsular", title("Malaysia", "Peninsular"));
        eq("Peninsular", title("", "Peninsular"));
        check(new SourcePins(probeDir).flat("MapsPage").contains("Stringtitle=r.cardTitle();"), "the card takes it");
    }

    private static Object title(String country, String name) throws Exception {
        Constructor<?> c = PackMeta.class.getDeclaredConstructors()[0];
        c.setAccessible(true);
        Object pack = c.newInstance("id", name, country, 20261222, 1, 1, 1, 1, 1, 1L, 1L, "", "", null, null, null, null, "", null, null, false);
        return PackMeta.class.getDeclaredMethod("cardTitle").invoke(pack);
    }
}
