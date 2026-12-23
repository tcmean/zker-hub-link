package com.zkerhub.link.app;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The last fixes of 1010101 (R70, brief 41). */
public final class Last41Tests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private Last41Tests() {
    }

    public static void runAll(Path dir) throws Exception {
        probeDir = dir;
        passed = 0;
        failures.clear();
        run("a: an editor with no map takes the map in use as soon as there is one", Last41Tests::editor);
        run("b: the download cards' button rows stand at the bottom", Last41Tests::bottom);
        run("c: a drive asks for its map again with one map enabled too", Last41Tests::drive);
        run("d: Confirm remove ignores taps for 600 ms after it appears", Last41Tests::confirm);
        run("brief 42: the two cards of a row are whole", Last41Tests::whole);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " last-41 cases failed: " + failures);
        }
    }

    private interface Case {
        void run() throws Exception;
    }

    private static void run(String name, Case c) {
        try {
            c.run();
            passed++;
            System.out.println("ok   last 41: " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL last 41: " + name + ": " + t);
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

    private static Object toShow(boolean shows, boolean reading, String viewing, String stamp, List<PackMeta> installed, String active) throws Exception {
        Method m = EditHealth.class.getDeclaredMethod("toShow", boolean.class, boolean.class, String.class, String.class, List.class, String.class);
        m.setAccessible(true);
        return m.invoke(null, shows, reading, viewing, stamp, installed, active);
    }

    private static void editor() throws Exception {
        PackMeta built = PackMeta.bundled(20261220, 1, 1);
        PackMeta sg = new PackMeta("sg", "sg", "", 20261201, 1, 1, 1, 1, 1, 1L, 1L, "a", "", null, null, null, null, "", null, null, false);
        List<PackMeta> on = Arrays.asList(built);
        List<PackMeta> none = new ArrayList<>();
        String id = PackMeta.BUNDLED_ID;
        // Opened with every map off, then one is turned on
        eq(id, toShow(false, false, null, "", on, id));
        eq(id, toShow(false, true, null, "", on, id));
        // The one it failed on is not the one in use now
        eq(id, toShow(false, false, "sg", EditHealth.stamp(sg), Arrays.asList(sg, built), id));
        // Still nothing to show
        eq(null, toShow(false, false, null, "", none, null));
        // A read on its way is left alone, and a shown map follows R24 as before
        eq(null, toShow(false, true, id, EditHealth.stamp(built), on, id));
        eq(null, toShow(true, false, "sg", EditHealth.stamp(sg), Arrays.asList(sg, built), id));
        eq(id, toShow(true, false, "sg", EditHealth.stamp(sg), on, id));
        SourcePins pins = new SourcePins(probeDir);
        check(pins.body("CorrectionsActivity", "private void mapsChanged()", 1)
                .contains("EditHealth.toShow(corrections!=null,reading,viewingPackId,shownStamp,installedPacks,MapCache.activeId(this))"), "the editor asks it");
        String act = pins.flat("CorrectionsActivity");
        check(act.contains("reading=true;updateRegionButton();") && act.contains("if(!closed&&turn==loadTurn){reading=false;"), "and knows when a read is on its way");
    }

    private static void bottom() throws Exception {
        String page = new SourcePins(probeDir).flat("MapsPage").replaceAll("//[^{};]*?\\(R70b\\)", "");
        check(page.contains("if(!p.bundled){c.addView(newView(context),newLinearLayout.LayoutParams(-1,0,1));actions.setPadding("), "room above the row");
    }

    /**
     * The row centres what it holds. A cell as high as the row that has a top margin of its own is set half that margin lower than
     * the margin, past the row's end, where its bottom edge is cut off. The gap above a pair is the row's.
     */
    private static void whole() throws Exception {
        String lay = new SourcePins(probeDir).body("MapsPage", "private void lay(List<View> cards)", 1);
        check(!lay.contains("cell.topMargin") && !lay.contains("cell.bottomMargin"), "no cell has a margin above or below");
        check(lay.contains("gap.topMargin=Ui.dp(context,Theme.TARGET_GAP_DP);root.addView(line,gap);"), "the row has it");
    }

    private static void drive() throws Exception {
        String body = new SourcePins(probeDir).body("DriveService", "private void checkRegionForGps()", 1).replaceAll("(?m)^\\s*//.*$", "").replaceAll("\\s", "");
        // Before the auto switch, the position and the count of maps can turn it away
        check(body.startsWith("{MapCache.limits(this);if(!prefs.mapAutoSwitch()){return;}"), "asked first: " + body.substring(0, 60));
        // The holder reads again only after memory ran out, and no more than once a minute (Rework36Tests c)
        eq(60000L, MapHolder.AGAIN_MS);
        check(new SourcePins(probeDir).body("MapCache", "private static void ask(Context context)", 1).contains("HOLDER.ask(null,source(context));"), "which is an ask");
    }

    private static void confirm() throws Exception {
        String page = new SourcePins(probeDir).flat("MapsPage").replaceAll("//[^{};]*?\\(R70d\\)", "");
        check(page.contains("render();return;}if(tap==MapsLayout.TAP_IGNORED){return;}confirmRemoveId=null;"), "a second tap too soon is not taken");
        check(MapsLayout.guarded(1599, 1000) && !MapsLayout.guarded(1600, 1000), "for 600 ms");
    }
}
