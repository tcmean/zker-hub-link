package com.zkerhub.link.app;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The Maps page's layout (R67, R68, brief 38). What only a screen can show (heights, cut text, scrolling) is not run here. */
public final class Maps38Tests {
    private static final int[] WINDOWS = {1600, 1280, 1000};
    private static final int SIZE = Theme.UI_SIZE_FRAME;
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private Maps38Tests() {
    }

    public static void runAll(Path dir) throws Exception {
        probeDir = dir;
        passed = 0;
        failures.clear();
        run("R67 a, R68 5: the whole room for this page only", Maps38Tests::width);
        run("R67 h, R68 1: one or two columns from the window and the longest labels", Maps38Tests::columns);
        run("R67 b, R68 8: the top card's buttons beside or under", Maps38Tests::topCard);
        run("R67 c, d: the built-in map first, the downloads after it in today's order", Maps38Tests::installed);
        run("R67 e, f: what can be downloaded, two a row, an odd card keeps its half", Maps38Tests::available);
        run("R67 d: Use now, Update, Remove, in that order; Cancel alone while busy", Maps38Tests::buttons);
        run("R67 g, R68 2: built again only when a map, a state or the update list changes", Maps38Tests::rebuild);
        run("R68 2, 9: progress changes texts only and takes the data line's place", Maps38Tests::progress);
        run("R68 3: the built-in card's tint and edges, day and night", Maps38Tests::colours);
        run("R68 3: no accent edge, a filled Active pill after the name", Maps38Tests::pill);
        run("R68 4: a switched-off card has its two parts and the Off line only", Maps38Tests::off);
        run("R68 6: a change of window size is a rebuild that keeps the state", Maps38Tests::resize);
        run("R68 7: a second tap after turning the built-in map off or on is ignored", Maps38Tests::guard);
        run("R68 10: the switched-off card is not one of the installed maps", Maps38Tests::apart);
        run("R69: the storage of the downloads, from none to several and after a change", Maps38Tests::storage);
        run("R69: a half-finished download does not count", Maps38Tests::unfinished);
        run("R69: beside the Installed maps heading, and not in the status line", Maps38Tests::heading);
        run("R68 2, R69: a progress step sets a text and reads nothing", Maps38Tests::step);
        run("the changelog says it", Maps38Tests::changelog);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " maps-page cases failed: " + failures);
        }
    }

    private interface Case {
        void run() throws Exception;
    }

    private static void run(String name, Case c) {
        try {
            c.run();
            passed++;
            System.out.println("ok   maps 38: " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL maps 38: " + name + ": " + t);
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

    private static String page() throws Exception {
        return new SourcePins(probeDir).flat("MapsPage");
    }

    private static PackMeta pack(String id, int date) {
        return new PackMeta(id, id, "", date, 1, 1, 1, 1, 1, 100L, 100L, "a" + date, "", null, null, null, null, "", null, null, false);
    }

    private static PackMeta builtIn() {
        return PackMeta.bundled(20261220, 10, 1);
    }

    private static List<PackMeta> list(PackMeta... packs) {
        List<PackMeta> out = new ArrayList<>();
        for (PackMeta p : packs) {
            out.add(p);
        }
        return out;
    }

    private static PackMeta.Manifest manifest(PackMeta... packs) {
        return new PackMeta.Manifest(1, "", list(packs));
    }

    private static String ids(List<PackMeta> packs) {
        StringBuilder out = new StringBuilder();
        for (PackMeta p : packs) {
            out.append(p.id).append(' ');
        }
        return out.toString().trim();
    }

    private static void width() throws Exception {
        for (int w : WINDOWS) {
            int settings = PageFrame.settingsWidthDp(w, 100, PageFrame.FULL, false, true, SIZE);
            eq(PageFrame.regionDp(w, 100, true, SIZE), PageFrame.leadWidthDp(SettingsPages.MAPS, settings, 100, SIZE));
        }
        eq(1288, PageFrame.leadWidthDp(SettingsPages.MAPS, PageFrame.regionDp(1600, 100), 100, SIZE));
        for (int page = 0; page < SettingsPages.KEYS.length; page++) {
            // R80 (release-1-1-1) gave three more pages the whole room; DisplayWideTests pins them
            if (page != SettingsPages.MAPS && page != SettingsPages.GEAR && page != SettingsPages.DISPLAY_HUD && page != SettingsPages.QUICK) {
                for (int settings : new int[] {600, 1040, 1288}) {
                    eq(Math.min(settings, PageFrame.rowMaxDp(PageFrame.PLAIN, 100, SIZE)), PageFrame.leadWidthDp(page, settings, 100, SIZE));
                }
            }
        }
        check(new SourcePins(probeDir).flat("SettingsActivity")
                .contains("lead.setLayoutParams(newLinearLayout.LayoutParams(Ui.dp(this,PageFrame.leadWidthDp(page,geo[PageGeometry.SETTINGS],fontPct(),sizeIndex())),"), "the page asks");
    }

    private static void columns() throws Exception {
        eq(2, MapsLayout.columns(1600, 100, SIZE));
        eq(1, MapsLayout.columns(1280, 100, SIZE));
        eq(1, MapsLayout.columns(1000, 100, SIZE));
        eq(1, MapsLayout.columns(1600, 130, SIZE));
        eq(2, MapsLayout.columns(2133, 100, SIZE));
        // Nothing a card shows at the moment is an input
        check(page().contains("intcolumns=MapsLayout.columns(windowDp,fontPct,size);"), "from the window and the text size alone");
    }

    private static void topCard() {
        for (boolean developer : new boolean[] {false, true}) {
            check(MapsLayout.buttonsBeside(1600, 100, SIZE, developer), "a wide window: beside");
            check(!MapsLayout.buttonsBeside(1000, 100, SIZE, developer), "the narrowest: under");
        }
        check(MapsLayout.buttonsBeside(1280, 100, SIZE, false) && !MapsLayout.buttonsBeside(1280, 100, SIZE, true), "1280: one button fits, two do not");
    }

    private static void installed() {
        // none, the built-in map only, off with 0, 1, 2 others, on with 1, 2, 3, 6 others
        for (boolean off : new boolean[] {false, true}) {
            for (int others : new int[] {0, 1, 2, 3, 6}) {
                List<PackMeta> in = new ArrayList<>();
                StringBuilder want = new StringBuilder();
                for (int i = 0; i < others; i++) {
                    in.add(pack("m" + i, 20261200 + i));
                    want.append("m").append(i).append(' ');
                }
                if (!off) {
                    in.add(builtIn());
                }
                MapsLayout.Plan p = MapsLayout.plan(off, in, null);
                eq(want.toString().trim(), ids(p.downloads));
                eq(off, p.offCard);
                eq(off, p.builtIn == null);
                eq(off && others == 0, p.empty);
                for (int columns : new int[] {1, 2}) {
                    List<List<PackMeta>> rows = MapsLayout.grid(p.downloads, columns);
                    eq((others + columns - 1) / columns, rows.size());
                    for (List<PackMeta> row : rows) {
                        eq(columns, row.size());
                    }
                }
            }
        }
        // The header unreadable and nothing downloaded
        MapsLayout.Plan none = MapsLayout.plan(false, list(), null);
        check(none.empty && !none.offCard && none.builtIn == null, "none");
    }

    private static void available() {
        MapsLayout.Plan no = MapsLayout.plan(false, list(builtIn()), null);
        check(!no.checked && no.available.isEmpty(), "not checked yet");
        for (int n : new int[] {0, 1, 2, 5}) {
            PackMeta[] remote = new PackMeta[n + 1];
            remote[0] = pack("have", 20261222);
            for (int i = 0; i < n; i++) {
                remote[i + 1] = pack("r" + i, 20261222);
            }
            MapsLayout.Plan p = MapsLayout.plan(false, list(pack("have", 20261201), builtIn()), manifest(remote));
            check(p.checked && p.available.size() == n, n + " to download");
            List<List<PackMeta>> rows = MapsLayout.grid(p.available, 2);
            eq((n + 1) / 2, rows.size());
            if (n % 2 == 1) {
                List<PackMeta> last = rows.get(rows.size() - 1);
                check(last.size() == 2 && last.get(0) != null && last.get(1) == null, "the other half stays empty");
            }
            for (int i = 0; i < n; i++) {
                eq("r" + i, rows.get(i / 2).get(i % 2).id);
            }
        }
    }

    private static void buttons() throws Exception {
        for (int bits = 0; bits < 32; bits++) {
            boolean busy = (bits & 1) != 0;
            boolean active = (bits & 2) != 0;
            boolean superseded = (bits & 4) != 0;
            boolean update = (bits & 8) != 0;
            boolean supported = (bits & 16) != 0;
            List<Integer> want = new ArrayList<>();
            if (busy) {
                want.add(MapsLayout.CANCEL);
            } else {
                if (!active && !superseded) {
                    want.add(MapsLayout.USE);
                }
                if (update) {
                    want.add(supported ? MapsLayout.UPDATE : MapsLayout.UPDATE_BLOCKED);
                }
                want.add(MapsLayout.REMOVE);
            }
            eq(want, MapsLayout.actions(busy, active, superseded, update, supported));
        }
        eq("Remove", MapsLayout.removeLabel(false, false));
        eq("Confirm remove", MapsLayout.removeLabel(false, true));
        eq("Disable", MapsLayout.removeLabel(true, false));
        eq("Confirm disable", MapsLayout.removeLabel(true, true));
        check(page().contains("actions.setGravity(Theme.GRAVITY_RIGHT_CENTER);"), "the row ends at the right");
    }

    private static String built(PackMeta.Manifest m, List<PackMeta> in, boolean off, String active, String busy, String confirm) {
        return MapsLayout.built(2, true, MapsLayout.plan(off, in, m), active, busy, confirm);
    }

    private static void rebuild() {
        List<PackMeta> in = list(pack("a", 20261201), builtIn());
        PackMeta.Manifest m = manifest(pack("a", 20261222), pack("b", 20261222));
        String now = built(m, in, false, "a", null, null);
        check(!now.isEmpty(), "something is built");
        eq(now, built(manifest(pack("a", 20261222), pack("b", 20261222)), list(pack("a", 20261201), builtIn()), false, "a", null, null));
        String[] others = {
            built(null, in, false, "a", null, null),
            built(manifest(pack("a", 20261229), pack("b", 20261222)), in, false, "a", null, null),
            built(m, list(pack("a", 20261222), builtIn()), false, "a", null, null),
            built(m, list(builtIn()), false, "a", null, null),
            built(m, list(pack("a", 20261201)), true, "a", null, null),
            built(m, in, false, PackMeta.BUNDLED_ID, null, null),
            built(m, in, false, "a", "b", null),
            built(m, in, false, "a", null, "a"),
            MapsLayout.built(1, true, MapsLayout.plan(false, in, m), "a", null, null),
            MapsLayout.built(2, false, MapsLayout.plan(false, in, m), "a", null, null),
        };
        for (int i = 0; i < others.length; i++) {
            check(!now.equals(others[i]), "change " + i + " builds again");
        }
    }

    private static void progress() throws Exception {
        String code = page();
        String render = new SourcePins(probeDir).body("MapsPage", "private void render()", 1).replaceAll("\\s", "");
        check(code.contains("if(!now.equals(built)){built=now;rebuild("), "views are made only on a change");
        check(!render.contains("removeAllViews") && !render.contains("busyText,now") && !render.contains("Ui.button("), "render makes no view");
        check(render.contains("step();"), "a step is a text");
        check(code.contains("data.setVisibility(View.INVISIBLE);"), "the data line keeps its room");
        check(code.contains("checkBtn.setText(checking?\"Checking...\":MapsLayout.CHECK);"), "the same for checking");
    }

    private static void colours() {
        boolean was = Theme.night;
        for (boolean night : new boolean[] {false, true}) {
            Theme.apply(night);
            String mode = night ? "night" : "day";
            check(Theme.bundledTint != Theme.surface && SettingsTests.contrast(Theme.bundledTint, Theme.surface) >= 1.15, mode + " a tint of its own");
            int blue = Theme.bundledTint & 0xFF;
            check(blue - ((Theme.bundledTint >> 16) & 0xFF) >= 15, mode + " a blue one");
            check(SettingsTests.contrast(Theme.bundledEdge, Theme.bundledTint) >= Theme.CONTROL_CONTRAST_MIN, mode + " button edge");
            boolean ink = false;
            boolean muted = false;
            for (int[] p : Theme.textPairs()) {
                ink |= p[0] == Theme.pageInk && p[1] == Theme.bundledTint;
                muted |= p[0] == Theme.pageMuted && p[1] == Theme.bundledTint;
                if (p[1] == Theme.bundledTint) {
                    check(SettingsTests.contrast(p[0], p[1]) >= Theme.CONTRAST_MIN, mode + " text on the tint");
                }
            }
            boolean edge = false;
            boolean dot = false;
            for (int[] p : Theme.controlPairs()) {
                edge |= p[0] == Theme.bundledEdge && p[1] == Theme.bundledTint;
                dot |= p[0] == Theme.accent && p[1] == Theme.bundledTint;
            }
            check(ink && muted && edge && dot, mode + " the pairs are in the theme's test");
        }
        Theme.apply(was);
    }

    private static void pill() throws Exception {
        String code = page();
        check(code.contains("TextViewpill=Ui.text(context,\"Active\",false,false);") && code.contains("pill.setTextColor(Theme.onAccent);"), "a filled pill");
        check(!code.contains("\"·Active\"") && !code.contains("·Active"), "no text mark");
        check(code.contains("Ui.edged(context,Theme.bundledTint)") && !code.contains("Theme.accent,"), "the usual edge on the tint");
    }

    private static void off() throws Exception {
        eq("Off. Not used until you turn it on again.", MapsLayout.OFF_LINE);
        String body = new SourcePins(probeDir).body("MapsPage", "private View offCard()", 1).replaceAll("\\s", "");
        check(body.contains("part.name") && body.contains("part.line()") && body.contains("MapsLayout.OFF_LINE"), "the parts and the line");
        check(!body.contains("compare") && !body.contains("bundledTint"), "no comparison, plain colours");
        check(body.contains("\"·Off\"") || page().contains("\"(Bundled)·Off\""), "titled Off");
    }

    private static void resize() throws Exception {
        check(!MapsLayout.built(2, true, MapsLayout.plan(false, list(builtIn()), null), "x", "b", "a")
                .equals(MapsLayout.built(1, false, MapsLayout.plan(false, list(builtIn()), null), "x", "b", "a")), "the columns are part of what was built");
        String render = new SourcePins(probeDir).body("MapsPage", "private void render()", 1).replaceAll("\\s", "");
        check(render.contains("getDisplayMetrics()"), "the window is read at every render");
        check(!render.matches("(?s).*(busyId|confirmRemoveId)=[^=].*") && !render.contains("cancelFlag"), "the state is kept");
    }

    private static void guard() throws Exception {
        check(MapsLayout.guarded(1000, 1000) && MapsLayout.guarded(1599, 1000) && !MapsLayout.guarded(1600, 1000), "600 ms");
        check(!MapsLayout.guarded(5, 0), "never turned: taken");
        String code = page();
        check(code.contains("if(MapsLayout.guarded(Anim.now(),toggledAt)){return;}toggledAt=Anim.now();prefs.putBool(SettingsCodec.MAP_BUNDLED_OFF,false);"), "Re-enable");
        check(code.contains("if(p.bundled&&MapsLayout.guarded(Anim.now(),toggledAt)){return;}"), "Disable");
        check(code.contains("toggledAt=Anim.now();prefs.putBool(SettingsCodec.MAP_BUNDLED_OFF,true);"), "from the confirm");
    }

    private static void apart() throws Exception {
        MapsLayout.Plan p = MapsLayout.plan(true, list(), null);
        check(p.offCard && p.empty && p.downloads.isEmpty() && p.builtIn == null, "off and nothing else: no map is enabled");
        String code = page();
        check(code.contains("List<PackMeta>installed=store.installed(bundledOff,bundled);"), "the list is as before");
        check(code.contains("sb.append(installed.size()).append(installed.size()==1?\"mapactive/ready\":\"mapsinstalled\");"), "and the count");
        check(!code.contains("\"Re-enablebundledSG+MY\""), "the loose buttons are gone");
    }

    private static PackMeta sized(String id, long bytes) {
        return new PackMeta(id, id, "", 20261201, 1, 1, 1, 1, 1, bytes, bytes, "a", "", null, null, null, null, "", null, null, false);
    }

    private static String line(boolean off, PackMeta... installed) {
        return MapsLayout.storageLine(MapsLayout.plan(off, list(installed), null).downloads);
    }

    private static void storage() {
        eq("No downloads", line(false, builtIn()));
        eq("No downloads", line(true));
        String one = PackMeta.formatBytes(9800000L) + " used by downloads";
        eq(one, line(false, sized("a", 9800000L), builtIn()));
        // The built-in map is part of the app, on or off
        eq(one, line(true, sized("a", 9800000L)));
        // Several, one of them set aside: it is on the disk like the others
        eq(PackMeta.formatBytes(12000000L) + " used by downloads", line(false, sized("sg", 1000000L), sized("b", 2000000L), sized("c", 9000000L), builtIn()));
        // After a download, an update and a removal
        String two = line(false, sized("a", 9800000L), sized("b", 2000000L), builtIn());
        String updated = line(false, sized("a", 9900000L), sized("b", 2000000L), builtIn());
        check(!two.equals(one) && !updated.equals(two) && line(false, sized("b", 2000000L), builtIn()).equals(PackMeta.formatBytes(2000000L) + " used by downloads"), "follows the list");
        check(!built(null, list(sized("a", 9800000L)), false, "a", null, null).equals(built(null, list(sized("a", 9900000L)), false, "a", null, null)), "an update builds again");
    }

    private static void unfinished() throws Exception {
        PackStore store = PackStore.open(java.nio.file.Files.createTempDirectory("half").toFile());
        java.io.File part = store.tempZip("sg");
        part.getParentFile().mkdirs();
        java.nio.file.Files.write(part.toPath(), new byte[5000000]);
        eq("No downloads", MapsLayout.storageLine(MapsLayout.plan(false, store.installed(false, builtIn()), null).downloads));
    }

    private static void heading() throws Exception {
        String code = page();
        check(code.contains("root.addView(sectionLabel(\"Installedmaps\",MapsLayout.storageLine(plan.downloads)));"), "on the heading's line, built with the cards");
        check(code.contains("row.addView(Ui.text(context,text,true,false),newLinearLayout.LayoutParams(0,Theme.WINDOW_WRAP,1));row.addView(Ui.text(context,small,false,true));"),
                "small and muted, at the right");
        check(!code.contains("\"downloaded\"") && !code.contains("totalDiskBytes"), "the status line has no size");
        check(code.contains("store.remove(p.id);notice=\"Removed\"+p.name;"), "removed");
        check(code.contains("render();reloadAsync();"), "a removal shows at once");
    }

    private static void step() throws Exception {
        String code = page();
        check(code.contains("privatevoidstep(){if(progressLine!=null&&busyText!=null){progressLine.setText(busyText);}}"), "a step");
        String download = code.substring(code.indexOf("voiddownloadPack("), code.indexOf("voidswitchPackAsync("));
        check(download.contains("busyText=\"Downloading\"+formatBytes(done);}step();"), "progress");
        check(download.contains("busyText=\"Verifyingandinstalling...\";step();"), "verifying");
    }

    private static void changelog() throws Exception {
        String log = new String(java.nio.file.Files.readAllBytes(probeDir.resolve("res/raw/changelog.txt")), java.nio.charset.StandardCharsets.UTF_8);
        String top = log.substring(0, log.indexOf("## 1.0.0"));
        check(top.contains("- Maps page: uses the full width, with the built-in map first."), "one line in 1.1.2");
    }
}
