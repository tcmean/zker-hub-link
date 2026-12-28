package com.zkerhub.link.app;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** No map is read or waited for on the main thread (R61, brief 31): the holder by what it does, the callers on the source. */
public final class MapOffMainTests {
    private static final int SECONDS = 5;
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private MapOffMainTests() {
    }

    public static void runAll(Path dir) throws Exception {
        probeDir = dir;
        passed = 0;
        failures.clear();
        run("asking for the map in use answers at once while it is read", MapOffMainTests::answersAtOnce);
        run("two askers, one read", MapOffMainTests::twoAskers);
        run("a switch during a read ends on the map switched to", MapOffMainTests::switchDuringLoad);
        run("a removal during a read ends on the fallback", MapOffMainTests::removalDuringLoad);
        run("a reload of a replaced map during a read ends on the new one", MapOffMainTests::reloadDuringLoad);
        run("the old map stays in use until the new one is there", MapOffMainTests::oldStays);
        run("a map already in memory is not read again", MapOffMainTests::noSecondCopy);
        run("a damaged map and too little memory", MapOffMainTests::failures);
        run("the edit check waits for the map being read, and reads an other one once", MapOffMainTests::editCheck);
        run("a read on the main thread is refused", MapOffMainTests::guard);
        run("every read goes through the holder, and every caller that waits has a thread of its own", MapOffMainTests::callers);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " map-off-main cases failed: " + failures);
        }
    }

    /** Maps whose reads can be held. */
    static class Fake implements MapHolder.Source {
        final List<String> reads = new ArrayList<>();
        final CountDownLatch started = new CountDownLatch(1);
        CountDownLatch gate;
        String held;
        String removed = "";
        String full = "";
        String damaged = "";
        String stamp = "1";

        void hold(String id) {
            held = id;
            gate = new CountDownLatch(1);
        }

        void open() {
            gate.countDown();
        }

        @Override
        public String stamp(String id) {
            return stamp;
        }

        @Override
        public MapCache.LoadedPack load(String id) {
            boolean gone = id.equals(removed);
            synchronized (reads) {
                reads.add(id);
            }
            if (id.equals(held)) {
                started.countDown();
                await(gate);
                gone = id.equals(removed);
            }
            if (id.equals(full)) {
                throw new OutOfMemoryError("test");
            }
            if (gone) {
                return null;
            }
            try {
                PackMeta meta = new PackMeta(id, id, "", 1, 1, 1, 1, 1, 1, 1L, 1L, "", "", null, null, null, null, "", null, null, false);
                return new MapCache.LoadedPack(meta, id.equals(damaged) ? null : Update111Tests.map(1, 100), null, null);
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        }

        @Override
        public OsmLimits roads(String id) throws IOException {
            synchronized (reads) {
                reads.add("roads " + id);
            }
            return Update111Tests.map(1, 100);
        }

        @Override
        public String fallback() {
            return "bundled";
        }
    }

    /** A holder, the thread the test stands for the main one, and what was published. */
    static final class Holder {
        final List<String> published = new ArrayList<>();
        volatile Thread main;
        volatile long now;
        final MapHolder map = new MapHolder(new MapHolder.Main() {
            public boolean here() {
                return Thread.currentThread() == main;
            }

            public long now() {
                return Holder.this.now;
            }
        }, now -> {
            synchronized (published) {
                published.add(now == null ? "none" : now.meta.id);
                published.notifyAll();
            }
        });

        void publishedCount(int n) throws InterruptedException {
            long end = System.currentTimeMillis() + SECONDS * 1000L;
            synchronized (published) {
                while (published.size() < n) {
                    check(System.currentTimeMillis() < end, "only published " + published);
                    published.wait(100);
                }
            }
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            check(latch.await(SECONDS, TimeUnit.SECONDS), "a read or a wait never ended");
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    /** Runs on another thread; the latch opens when it has ended. */
    private static CountDownLatch background(Runnable work) {
        CountDownLatch over = new CountDownLatch(1);
        Thread t = new Thread(() -> {
            work.run();
            over.countDown();
        });
        t.setDaemon(true);
        t.start();
        return over;
    }

    /** Waits until the thread that asks for a switch has said so to the holder (the id asked for is taken at once). */
    private static void settle() throws InterruptedException {
        Thread.sleep(200);
    }

    private static void answersAtOnce() throws Exception {
        Holder h = new Holder();
        Fake f = new Fake();
        f.hold("a");
        h.main = Thread.currentThread();
        h.map.ask("a", f);
        await(f.started);
        eq("a", h.map.id());
        eq(null, h.map.current());
        check(h.map.waiting() && h.map.started(), "waiting");
        h.map.ask("a", f);
        f.open();
        h.publishedCount(1);
        check(!h.map.waiting(), "no longer waiting");
        eq("a", h.map.current().meta.id);
        eq("[a]", f.reads.toString());
    }

    private static void twoAskers() throws Exception {
        Holder h = new Holder();
        Fake f = new Fake();
        f.hold("a");
        h.map.ask("a", f);
        await(f.started);
        MapCache.LoadedPack[] got = new MapCache.LoadedPack[2];
        CountDownLatch one = background(() -> got[0] = h.map.get("a", f));
        CountDownLatch two = background(() -> got[1] = h.map.get("a", f));
        settle();
        f.open();
        await(one);
        await(two);
        check(got[0].limits == got[1].limits && got[0].limits == h.map.current().limits, "one copy");
        eq("[a]", f.reads.toString());
    }

    private static void switchDuringLoad() throws Exception {
        Holder h = new Holder();
        Fake f = new Fake();
        f.hold("a");
        h.map.ask("a", f);
        await(f.started);
        CountDownLatch over = background(() -> h.map.want("b", f));
        settle();
        f.open();
        await(over);
        eq("b", h.map.id());
        eq("[b]", h.published.toString());
    }

    private static void removalDuringLoad() throws Exception {
        Holder h = new Holder();
        Fake f = new Fake();
        f.hold("a");
        h.map.ask("a", f);
        await(f.started);
        f.removed = "a";
        f.open();
        h.publishedCount(1);
        eq("bundled", h.map.id());
    }

    private static void reloadDuringLoad() throws Exception {
        Holder h = new Holder();
        Fake f = new Fake();
        f.hold("a");
        h.map.ask("a", f);
        await(f.started);
        f.stamp = "2";
        CountDownLatch over = background(() -> h.map.want("a", f));
        settle();
        f.open();
        await(over);
        eq("[a, a]", f.reads.toString());
        check(h.map.get("a", f) == h.map.current(), "the one in use is the new one");
        eq(2, f.reads.size());
        f.stamp = "3";
        h.map.want("a", f);
        eq(3, f.reads.size());
    }

    private static void oldStays() throws Exception {
        Holder h = new Holder();
        Fake f = new Fake();
        h.map.want("a", f);
        MapCache.LoadedPack old = h.map.current();
        f.hold("b");
        CountDownLatch over = background(() -> h.map.want("b", f));
        await(f.started);
        check(h.map.current() == old, "the old map while the new one is read");
        eq("a", h.map.id());
        f.open();
        await(over);
        eq("b", h.map.id());
    }

    private static void noSecondCopy() throws Exception {
        Holder h = new Holder();
        Fake f = new Fake();
        h.map.want("a", f);
        h.map.want("a", f);
        eq("[a]", f.reads.toString());
        eq("[a, a]", h.published.toString());
        MapCache.LoadedPack looked = h.map.get("c", f);
        h.map.want("c", f);
        check(h.map.current().limits == looked.limits, "the map looked at is the one taken into use");
        eq("[a, c]", f.reads.toString());
    }

    private static void failures() throws Exception {
        Holder h = new Holder();
        Fake f = new Fake();
        f.damaged = "a";
        h.map.want("a", f);
        eq("a", h.map.id());
        eq(null, h.map.current().limits);
        h.map.want("b", f);
        f.full = "c";
        h.map.want("c", f);
        eq("b", h.map.id());
        check(!h.map.waiting() && !h.map.none(), "not waiting after too little memory");
        // A switch that ran out of memory tells nobody (R66)
        eq("[a, b]", h.published.toString());
        try {
            h.map.get("c", f);
            throw new IllegalStateException("no error");
        } catch (OutOfMemoryError expected) {
            // the editor's loader takes it and says so
        }
        Holder first = new Holder();
        Fake g = new Fake();
        g.full = "a";
        first.map.want("a", g);
        eq("a", first.map.id());
        eq(null, first.map.current());
        check(!first.map.waiting(), "nothing is being read");
        g.full = "";
        // Tried again only after a minute (R66)
        first.now = 60000;
        first.map.want("a", g);
        eq("a", first.map.current().meta.id);
        Holder empty = new Holder();
        empty.map.want("a", new MapHolder.Source() {
            public String stamp(String id) {
                return "";
            }

            public MapCache.LoadedPack load(String id) {
                return null;
            }

            public OsmLimits roads(String id) {
                return null;
            }

            public String fallback() {
                return null;
            }
        });
        eq(null, empty.map.id());
        check(empty.map.none() && !empty.map.waiting(), "no map at all");
    }

    private static void editCheck() throws Exception {
        Holder h = new Holder();
        Fake f = new Fake();
        f.hold("a");
        h.map.ask("a", f);
        await(f.started);
        OsmLimits[] got = new OsmLimits[1];
        CountDownLatch over = background(() -> {
            try {
                got[0] = h.map.roads("a", f);
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        });
        check(!over.await(200, TimeUnit.MILLISECONDS), "did not wait");
        f.open();
        await(over);
        check(got[0] == h.map.current().limits, "the map that was being read");
        h.map.roads("z", f);
        eq("[a, roads z]", f.reads.toString());
    }

    private static void guard() throws Exception {
        Holder h = new Holder();
        Fake f = new Fake();
        h.main = Thread.currentThread();
        refused(() -> h.map.want("a", f));
        refused(() -> h.map.get("a", f));
        refused(() -> {
            try {
                h.map.roads("a", f);
            } catch (IOException e) {
                throw new AssertionError(e);
            }
        });
        eq("[]", f.reads.toString());
        h.map.ask("a", f);
        h.publishedCount(1);
    }

    private static void refused(Runnable read) {
        try {
            read.run();
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("a read on the main thread ran");
    }

    private static void callers() throws Exception {
        SourcePins pins = new SourcePins(probeDir);
        String cache = pins.flat("MapCache");
        check(cache.contains("returnLooper.getMainLooper().isCurrentThread();"), "the guard asks Android");
        String load = pins.body("MapCache", "public LoadedPack load(String id)", 1);
        check(load.contains("returnread(context,id);"), "a read is the holder's");
        pins.times("MapCache", "read(context, ", 1);
        check(!pins.body("MapCache", "private static void ask(Context context)", 1).contains("read("), "the first ask reads nothing");
        check(!pins.body("MapCache", "static PackMeta bundledMeta(Context context)", 1).contains("loadBundled"), "the map's numbers come from the header");
        // Who calls what waits: these and no others
        eq("CorrectionsActivity:1 DriveService:0 MapsPage:0 ", calls("MapCache.loadPack("));
        eq("CorrectionsActivity:1 DriveService:0 MapsPage:0 ", calls("MapCache.limitsOf("));
        eq("CorrectionsActivity:0 DriveService:1 MapsPage:2 ", calls("MapCache.switchTo("));
        eq("CorrectionsActivity:0 DriveService:0 MapsPage:1 ", calls("MapCache.reload("));
        for (File file : probeDir.resolve("src/com/zkerhub/link/app").toFile().listFiles()) {
            String name = file.getName().replace(".java", "");
            if (!name.equals("CorrectionsActivity") && !name.equals("DriveService") && !name.equals("MapsPage") && !name.equals("MapCache")) {
                String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
                for (String waits : new String[] {"MapCache.loadPack(", "MapCache.limitsOf(", "MapCache.switchTo(", "MapCache.reload("}) {
                    check(!text.contains(waits), name + " calls " + waits);
                }
            }
        }
        String editor = pins.flat("CorrectionsActivity");
        check(editor.contains("publicOsmLimitsopen(){MapCache.LoadedPackloaded=listed?MapCache.loadPack(CorrectionsActivity.this,packId):null;"), "the editor reads in loadAsync's thread");
        check(editor.contains("finalintturn=++loadTurn;") && editor.contains("if(!closed&&turn==loadTurn){"), "a late or left read is dropped");
        check(editor.contains("publicList<EditHealth.Source>list(){returnEditHealth.sources("), "the edit check reads in the checker's thread");
        String maps = pins.flat("MapsPage");
        check(maps.contains("publicvoidrun(){MapCache.switchTo(context,p.id);") && maps.contains("publicvoidrun(){MapCache.reload(context);"), "the Maps page switches on a thread");
        check(pins.flat("DriveService").contains("publicvoidrun(){MapCache.switchTo(DriveService.this,want);"), "the drive switches on a thread");
        check(pins.flat("DriveService").contains("MapCache.addListener(packListener);controller.reading(MapCache.waiting());controller.setMap(MapCache.limits(this));cameras.setFile(MapCache.cameras(this));"), "the drive takes a map that came early");
        for (String page : new String[] {"CameraPage", "MapsPage"}) {
            String code = pins.flat(page);
            check(code.contains("watch.open();") && code.contains("voidstop(){watch.close();") && code.contains("publicvoidrun(){refresh();}"),
                    page + " draws again when the map is there, while in use");
        }
    }

    private static String calls(String what) throws Exception {
        StringBuilder out = new StringBuilder();
        for (String cls : new String[] {"CorrectionsActivity", "DriveService", "MapsPage"}) {
            String text = new String(Files.readAllBytes(probeDir.resolve("src/com/zkerhub/link/app/" + cls + ".java")), StandardCharsets.UTF_8);
            out.append(cls).append(':').append((text.length() - text.replace(what, "").length()) / what.length()).append(' ');
        }
        return out.toString();
    }

    private interface Case {
        void run() throws Exception;
    }

    private static void run(String name, Case c) {
        try {
            c.run();
            passed++;
            System.out.println("ok   map off main: " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL map off main: " + name + ": " + t);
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
}
