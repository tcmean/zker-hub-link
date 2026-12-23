package com.zkerhub.link.app;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The review of the map reading off the main thread (R66, brief 36). */
public final class Rework36Tests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private Rework36Tests() {
    }

    public static void runAll(Path dir) throws Exception {
        probeDir = dir;
        passed = 0;
        failures.clear();
        run("a: three visits to a page, each with a tap and Back, leave no listener", Rework36Tests::listeners);
        run("b: the built-in map off and no downloads: the editor opens no map", Rework36Tests::switchedOff);
        run("c: too little memory at the first read, asked again within a minute and after it", Rework36Tests::retry);
        run("c: too little memory on a switch in a drive leaves the map, and nothing is published", Rework36Tests::failedSwitch);
        run("d: no Map error while the first map is read, still one for a map that cannot be read", Rework36Tests::sourceLine);
        run("e: the stored choice is the last switch asked for", Rework36Tests::storedChoice);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " rework-36 cases failed: " + failures);
        }
    }

    private interface Case {
        void run() throws Exception;
    }

    private static void run(String name, Case c) {
        try {
            c.run();
            passed++;
            System.out.println("ok   rework 36: " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL rework 36: " + name + ": " + t);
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

    private static void listeners() throws Exception {
        List<Runnable> main = new ArrayList<>();
        int[] drawn = new int[1];
        int before = MapCache.listenerCount();
        MapWatch watch = new MapWatch(() -> drawn[0]++, main::add);
        for (int visit = 0; visit < 3; visit++) {
            watch.open();
            watch.open();
            eq(before + 1, MapCache.listenerCount());
            // The tap's worker ends, and a map read too, after Back
            watch.onPackChanged(null, null, null);
            watch.close();
            eq(before, MapCache.listenerCount());
        }
        for (Runnable late : main) {
            late.run();
        }
        eq(0, drawn[0]);
        SourcePins pins = new SourcePins(probeDir);
        for (String page : new String[] {"CameraPage", "MapsPage"}) {
            String code = pins.flat(page);
            check(code.contains("watch.open();") && code.contains("voidstop(){watch.close();"), page + " listens while in use");
            check(!code.contains("MapCache.addListener("), page + " adds no listener of its own");
        }
        String render = pins.body("MapsPage", "private void render()", 1);
        check(!render.contains("watch."), "what a worker posts does not listen again");
    }

    private static void switchedOff() throws Exception {
        File root = Files.createTempDirectory("off").toFile();
        List<PackMeta> none = PackStore.open(root).choosable(true, PackMeta.bundled(1, 1, 1), new ArrayList<PackMeta.Part>());
        eq(0, none.size());
        eq(null, RegionSelector.pick(1.3, 103.8, PackMeta.BUNDLED_ID, none));
        check(!MapLayout.opens(none, null) && !MapLayout.opens(none, PackMeta.BUNDLED_ID), "no map to open");
        List<PackMeta> on = new ArrayList<>();
        on.add(PackMeta.bundled(1, 1, 1));
        check(MapLayout.opens(on, PackMeta.BUNDLED_ID) && !MapLayout.opens(on, null), "a listed map opens");
        SourcePins pins = new SourcePins(probeDir);
        String act = pins.flat("CorrectionsActivity");
        check(act.contains("finalbooleanlisted=MapLayout.opens(installedPacks,packId);")
                && act.contains("MapCache.LoadedPackloaded=listed?MapCache.loadPack(CorrectionsActivity.this,packId):null;"), "the editor asks first");
        check(pins.body("CorrectionsActivity", "private void mapsChanged()", 1).contains("if(installedPacks.isEmpty()&&corrections!=null){loadRegion(null);return;}"),
                "switched off behind the editor: it says so");
    }

    private static void retry() throws Exception {
        MapOffMainTests.Holder h = new MapOffMainTests.Holder();
        MapOffMainTests.Fake f = new MapOffMainTests.Fake();
        f.full = "a";
        h.map.ask("a", f);
        h.publishedCount(1);
        eq(null, h.map.current());
        f.full = "";
        h.now = 59999;
        h.map.ask("a", f);
        try {
            h.map.get("a", f);
            throw new IllegalStateException("read again within the minute");
        } catch (OutOfMemoryError expected) {
            // the same answer
        }
        eq("[a]", f.reads.toString());
        // Nothing was started by that ask: nothing is said again
        Thread.sleep(200);
        eq("[none]", h.published.toString());
        h.now = 60000;
        h.map.ask("other", f);
        h.publishedCount(2);
        eq("a", h.map.current().meta.id);
        eq("[a, a]", f.reads.toString());
    }

    private static void failedSwitch() throws Exception {
        MapOffMainTests.Holder h = new MapOffMainTests.Holder();
        MapOffMainTests.Fake f = new MapOffMainTests.Fake();
        h.map.want("a", f);
        MapCache.LoadedPack old = h.map.current();
        f.full = "b";
        h.map.want("b", f);
        h.map.want("b", f);
        check(h.map.current() == old, "the map in use");
        eq("[a]", h.published.toString());
        eq("[a, b]", f.reads.toString());
        check(new SourcePins(probeDir).flat("DriveService").contains("MapCache.switchTo(DriveService.this,want);handler.post(newRunnable(){@Overridepublicvoidrun(){switchingToPack=null;}});"),
                "the drive may ask again");
    }

    private static void sourceLine() throws Exception {
        DriveController c = new DriveController(null, () -> 1000L, Settings.defaults(), null);
        c.reading(true);
        c.start();
        eq("—", c.state().osmText);
        c.reading(false);
        eq("Map error", c.state().osmText);
        String drive = new SourcePins(probeDir).flat("DriveService");
        check(drive.contains("controller.reading(MapCache.waiting());controller.setMap(MapCache.limits(this));"), "set at the start");
        check(drive.contains("if(controller!=null){controller.reading(false);controller.setMap(limits);}"), "and ended by the read");
    }

    private static void storedChoice() throws Exception {
        MapOffMainTests.Holder h = new MapOffMainTests.Holder();
        MapOffMainTests.Fake f = new MapOffMainTests.Fake();
        List<String> stored = new ArrayList<>();
        f.hold("x");
        Thread first = new Thread(() -> h.map.want("x", f, () -> stored.add("x")));
        first.start();
        f.started.await();
        Thread second = new Thread(() -> h.map.want("y", f, () -> stored.add("y")));
        second.start();
        Thread.sleep(200);
        f.open();
        first.join(5000);
        second.join(5000);
        eq("[x, y]", stored.toString());
        eq("y", h.map.id());
        check(new SourcePins(probeDir).body("MapCache", "static void switchTo(Context context, String packId)", 1)
                .contains("HOLDER.want(asked,source(context),newRunnable(){@Overridepublicvoidrun(){if(asked!=null){prefs.putString(SettingsCodec.MAP_ACTIVE_ID,asked);}}});}"), "stored as asked, and nowhere after");
    }
}
