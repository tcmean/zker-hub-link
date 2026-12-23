package com.zkerhub.link.app;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The loading text of Map and corrections (R62, R64) and the build count (R63). What only a screen can show is pinned on the source. */
public final class LoadingBuildTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private LoadingBuildTests() {
    }

    public static void runAll(Path dir) throws Exception {
        probeDir = dir;
        passed = 0;
        failures.clear();
        run("R62 the loading text names the map", LoadingBuildTests::names);
        run("R62 it is there from the start of every load until the map is drawn or the load fails", LoadingBuildTests::wired);
        run("R64 the loading text and the error that replaces it are at the top, centred", LoadingBuildTests::placed);
        run("R63 About shows the build number; the version name stays as it is", LoadingBuildTests::about);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " loading-and-build cases failed: " + failures);
        }
    }

    private interface Case {
        void run() throws Exception;
    }

    private static void run(String name, Case c) {
        try {
            c.run();
            passed++;
            System.out.println("ok   loading/build: " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL loading/build: " + name + ": " + t);
        }
    }

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }

    private static void names() throws Exception {
        Method loading = MapLayout.class.getDeclaredMethod("loading", List.class, String.class);
        List<PackMeta> maps = Arrays.asList(PackMeta.bundled(1, 1, 1));
        Object with = loading.invoke(null, maps, PackMeta.BUNDLED_ID);
        check("Loading… Singapore & Peninsular Malaysia".equals(with), "named: " + with);
        check("Loading…".equals(loading.invoke(null, maps, "gone")), "a map that is not listed");
        check("Loading…".equals(loading.invoke(null, maps, null)), "no map chosen");
    }

    private static void wired() throws Exception {
        SourcePins pins = new SourcePins(probeDir);
        String act = pins.flat("CorrectionsActivity");
        String load = act.substring(act.indexOf("privatevoidloadRegion("), act.indexOf("privatevoidupdateRegionButton()"));
        int note = load.indexOf("loadNote=MapLayout.loading(installedPacks,packId);");
        check(note >= 0 && note < load.indexOf("showTab(tab);") && load.indexOf("showTab(tab);") < load.indexOf("MapGeometry.loadAsync("),
                "shown, with the map asked for, before the read starts");
        check(load.contains("finalintturn=++loadTurn;") && load.contains("if(!closed&&turn==loadTurn){"), "a second switch: the first read does not take the text away");
        String done = pins.body("CorrectionsActivity", "private void loaded(OsmLimits m, MapGeometry g)", 1);
        check(done.contains("loadNote=outOfMemory?") && done.endsWith("showTab(tab);}"), "drawn, or the error in its place");
    }

    private static void placed() throws Exception {
        String show = new SourcePins(probeDir).body("CorrectionsActivity", "private void showTab(int t)", 1);
        check(show.contains("if(corrections==null){LinearLayout.LayoutParamsat=newLinearLayout.LayoutParams(Theme.WINDOW_WRAP,Theme.WINDOW_WRAP);"
                + "at.gravity=Theme.GRAVITY_CENTER_HORIZONTAL;at.topMargin=Ui.dp(this,Theme.MAP_OVERLAY_GAP_DP);"
                + "content.addView(Ui.text(this,loadNote,false,true),at);}"), "top of the map area, centred, on every tab: " + show);
    }

    private static void about() throws Exception {
        String line = new SourcePins(probeDir).body("SettingsActivity", "private View versionLine()", 1);
        check(line.contains("\"Version\"+AppBuild.LABEL+\"(build\"+AppBuild.CODE+\")"), "the line shows the build: " + line);
        String build = new String(Files.readAllBytes(probeDir.resolve("build.sh")), StandardCharsets.UTF_8);
        check(build.contains("static final String LABEL = \"$versionName\";") && build.contains("static final String CODE = \"$versionCode\";"), "AppBuild");
        check(build.contains("buildNo=\"$(build_count \"$root/version.properties\")\" || exit 1") && build.contains("version_code \"$versionName\" \"$buildNo\""), "build.sh counts");
        String props = new String(Files.readAllBytes(probeDir.resolve("version.properties")), StandardCharsets.UTF_8);
        check(Arrays.asList(props.split("\n")).contains("build=3"), "the fourth APK of 1.1.2");
    }
}
