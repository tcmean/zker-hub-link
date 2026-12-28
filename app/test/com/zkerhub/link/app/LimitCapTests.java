package com.zkerhub.link.app;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

/** Speed limits above 150 km/h (release-1-1-3 LC3, LC4), on made-up maps. */
public final class LimitCapTests {
    private static final double LAT = 25.0;
    private static final double LON = 55.0;
    private static final List<String> failures = new ArrayList<>();
    private static int passed;

    private LimitCapTests() {
    }

    private interface Body {
        void run() throws Exception;
    }

    public static void runAll() {
        failures.clear();
        passed = 0;
        run("a map with 160, 200 or 255 loads and the sign shows it", LimitCapTests::high);
        run("a map with 0 to 4 is read as before", LimitCapTests::low);
        run("a damaged map is refused by the checksum", LimitCapTests::damaged);
        run("the engine warns over 160 as over any limit", LimitCapTests::warns);
        run("the engine drops 4 and 256, keeps 5 to 255", LimitCapTests::range);
        run("the editor steps up to 160", LimitCapTests::steps);
        run("an edit file of 1.1.2 reads the same", LimitCapTests::oldEdits);
        run("an edit on a 200 road is kept with its original", LimitCapTests::editOn200);
        run("manifest formats 4, 5, 6 and none", LimitCapTests::formats);
        run("160 fits the sign and rolls from 150 as 150 does from 140", LimitCapTests::fits);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " limit cases failed: " + failures);
        }
    }

    private static void run(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("ok   LIMIT " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL LIMIT " + name + ": " + t);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void eq(Object expected, Object actual) {
        check(expected.equals(actual), "expected <" + expected + "> but was <" + actual + ">");
    }

    /* A version 4 file of one two-way road, east to west, in one grid cell. */

    private static void varint(ByteArrayOutputStream out, long v) {
        while (v >= 128) {
            out.write((int) (v & 127) | 128);
            v >>>= 7;
        }
        out.write((int) v);
    }

    private static void i32(byte[] b, int at, int v) {
        for (int i = 0; i < 4; i++) {
            b[at + i] = (byte) (v >>> (8 * i));
        }
    }

    private static byte[] map(int limit) {
        int lat0 = (int) Math.round(LAT * 1e6);
        int lon0 = (int) Math.round(LON * 1e6);
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        varint(body, 1000); // way id
        body.write(limit);
        body.write(0); // two-way
        varint(body, 2);
        for (int step : new int[] {0, 0, 0, 4000}) {
            varint(body, 2L * step); // zigzag of a step that is not negative
        }
        for (int v : new int[] {1, 0, 1, 0}) {
            varint(body, v); // one cell, number 0, holding one record: record 0
        }
        for (int v : new int[] {0, 0, 0}) {
            varint(body, v); // no names; record 0 unnamed; stretch 0
        }
        byte[] payload = body.toByteArray();
        byte[] b = new byte[48 + payload.length];
        System.arraycopy(new byte[] {'S', 'G', 'L', 'M', 4, 0, 1, 0}, 0, b, 0, 8);
        int[] header = {20261228, 1, 1, 2, lat0, lon0, 10000, 1, 1};
        for (int i = 0; i < header.length; i++) {
            i32(b, 8 + 4 * i, header[i]);
        }
        System.arraycopy(payload, 0, b, 48, payload.length);
        CRC32 crc = new CRC32();
        crc.update(b, 0, 44);
        crc.update(b, 48, payload.length);
        i32(b, 44, (int) crc.getValue());
        return b;
    }

    private static final DriveController.ChimeSink SILENT = new DriveController.ChimeSink() {
        @Override
        public void play(int volumePct, long lengthMs) {
        }

        @Override
        public void cancel() {
        }
    };

    private static String sign(int limit) throws IOException {
        DriveController c = new DriveController(OsmLimits.parse(map(limit)), () -> 1000, Settings.defaults(), SILENT);
        c.onFix(new CarInputs.Fix(LAT, LON + 0.002, 5, 3, 90));
        return c.state().hudText + " " + c.state().osmText;
    }

    private static void high() throws Exception {
        for (int v : new int[] {160, 200, 255}) {
            eq(v, OsmLimits.parse(map(v)).limitOf(0));
            eq(v + " " + v, sign(v));
        }
    }

    private static void low() throws Exception {
        for (int v = 0; v <= 4; v++) {
            eq(v, OsmLimits.parse(map(v)).limitOf(0));
        }
    }

    private static void damaged() throws Exception {
        byte[] b = map(60);
        b[50] = (byte) 200; // the limit byte, after the two bytes of the way id
        try {
            OsmLimits.parse(b);
            throw new AssertionError("loaded");
        } catch (IOException e) {
            eq("limits checksum mismatch", e.getMessage());
        }
    }

    private static boolean over(int limit, int margin, int speed) {
        WarningEngine e = new WarningEngine(Settings.defaults().toBuilder().marginKmh(margin).minTimeMs(0).build());
        e.onEvent(Event.limit(0, limit, false));
        return e.onEvent(Event.carSpeed(0, speed)).state == Output.State.ON;
    }

    private static void warns() {
        eq(false, over(160, 20, 165));
        eq(false, over(160, 20, 175));
        eq(true, over(160, 20, 181));
        eq(false, over(160, 10, 165));
        eq(true, over(160, 10, 175));
        eq(true, over(160, 0, 165));
    }

    private static int dropped(int limit) {
        return new WarningEngine().onEvent(Event.limit(0, limit, false)).droppedTotal;
    }

    private static void range() {
        for (int v : new int[] {4, 256}) {
            eq(1, dropped(v));
        }
        for (int v : new int[] {5, 151, 200, 255}) {
            eq(0, dropped(v));
        }
    }

    private static void steps() {
        eq(160, EditStore.step(155, 1));
        eq(160, EditStore.step(160, 1));
        eq(155, EditStore.step(160, -1));
        eq(160, EditStore.step(200, 1));
        eq(160, EditStore.step(200, -1));
        check(EditStore.valid(160) && !EditStore.valid(165), "160 is the highest to set");
    }

    private static File file(String text) throws IOException {
        Path dir = Files.createTempDirectory("zhl-limits");
        File f = dir.resolve("corrections.txt").toFile();
        Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
        f.deleteOnExit();
        dir.toFile().deleteOnExit();
        return f;
    }

    private static void oldEdits() throws Exception {
        String body = "ZLE2\nE\t60\t150\t20261104\t7,8:10-90\tMain Road\t1\t5\t20261105\n";
        CRC32 crc = new CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        EditStore s = new EditStore(file(body + "END\t1\t" + crc.getValue() + "\n"));
        check(s.load(), "read");
        EditStore.Edit e = s.all().get(0);
        eq("60 150 20261104 20261105 Main Road 1", e.original + " " + e.limit + " " + e.date + " " + e.changed + " " + e.road + " " + s.size());
    }

    private static void editOn200() throws Exception {
        File f = file("");
        check(f.delete(), "starts with no file");
        eq(EditStore.OK, new EditStore(f).put("Fast Road", new long[] {1}, 200, 160, 20261228));
        EditStore again = new EditStore(f);
        check(again.load(), "read again");
        eq(1, again.size());
        eq("200 160", again.all().get(0).original + " " + again.all().get(0).limit);
        f.delete();
        new File(f.getPath() + ".bak").delete();
    }

    private static boolean offered(String format) {
        return PackMeta.parseManifest("{\"schemaVersion\":1,\"packs\":[{\"id\":\"ae\",\"name\":\"UAE\",\"bounds\":[0,0,1,1]" + format + "}]}")
                .packs.get(0).formatSupported();
    }

    private static void formats() {
        eq(true, offered(",\"limitsFormat\":4"));
        eq(true, offered(",\"limitsFormat\":5"));
        eq(false, offered(",\"limitsFormat\":6"));
        eq(true, offered(""));
        eq(4, PackMeta.parseManifest("{\"schemaVersion\":1,\"packs\":[{\"id\":\"ae\",\"name\":\"UAE\",\"bounds\":[0,0,1,1]}]}").packs.get(0).limitsFormat);
        eq(4, PackMeta.bundled(1, 1, 1).limitsFormat);
    }

    /** Digits of one width, as the number's typeface has them. The real font is Android's and is not measured here. */
    private static final SignRoll.Face FACE = new SignRoll.Face() {
        @Override
        public float adv() {
            return 0.56f;
        }

        @Override
        public float width(String text) {
            return 0.56f * text.length();
        }

        @Override
        public float inkTop() {
            return 0.72f;
        }

        @Override
        public float inkBottom() {
            return 0.02f;
        }

        @Override
        public float middle() {
            return -0.35f;
        }

        @Override
        public float stroke() {
            return 0;
        }
    };

    private static String row(float dd, String from, String to, boolean mark) {
        SignRoll.Row r = SignRoll.row(new SignRoll.Row(), FACE, from, to, dd, SignRenderer.ringStroke(dd), dd * Theme.NUMBER_SIZE,
                dd * Theme.NUMBER_MAX_WIDTH, 0, mark ? dd * 0.2f : SignRoll.NO_MARK);
        return r == null ? "none" : r.size + " " + r.scale + " " + r.cells + " " + r.oldSize + " " + r.newSize;
    }

    /** The number goes from the map to the sign's text, then into the rows of the centre screen and HUD sign (one renderer) at every drawn size. */
    private static void fits() throws Exception {
        String to = sign(160).split(" ")[0];
        eq("160", to);
        check(SignRoll.start("150", to, SignRoll.ONE_STEP, 0) != null, "150 to 160 rolls");
        for (int dd = 20; dd <= 1000; dd++) {
            float size = dd * Theme.NUMBER_SIZE;
            eq(SignRenderer.numberFit(size, FACE.width("150") * size, dd * Theme.NUMBER_MAX_WIDTH, false),
                    SignRenderer.numberFit(size, FACE.width(to) * size, dd * Theme.NUMBER_MAX_WIDTH, false));
            for (boolean mark : new boolean[] {false, true}) {
                eq(row(dd, "140", "150", mark), row(dd, "150", to, mark));
            }
        }
    }
}
