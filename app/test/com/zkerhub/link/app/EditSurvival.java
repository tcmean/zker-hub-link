package com.zkerhub.link.app;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Random;

/**
 * Do the owner's speed-limit edits survive a map update? Makes edits on the old map with a fixed seed, as the editor does, and
 * asks the new map at points along each stretch whether the edit still applies. Run by tools/maps/edit-survival.sh, not part of
 * the APK or of build.sh's tests.
 */
public final class EditSurvival {
    private static final int EDITS = 20000;
    private static final int POINTS_PER_EDIT = 12;
    private static final double MAX_LOST = 0.02;

    private static OsmLimits map(String file) throws Exception {
        return OsmLimits.parse(Files.readAllBytes(Paths.get(file)));
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2 || args.length > 3 || (args.length == 3 && !args[2].equals("sg") && !args[2].equals("my"))) {
            System.err.println("Usage: edit-survival.sh <old limits.bin> <new limits.bin> [sg|my]");
            System.exit(2);
        }
        OsmLimits old = map(args[0]);
        OsmLimits now = map(args[1]);
        boolean failed = false;
        for (String country : args.length == 3 ? new String[] {args[2]} : new String[] {"sg", "my"}) {
            failed |= !survive(old, now, country);
        }
        System.exit(failed ? 1 : 0);
    }

    /** True when at most 2 % of the country's simulated edits are lost on every point. */
    private static boolean survive(OsmLimits old, OsmLimits now, String country) {
        boolean my = country.equals("my");
        Random random = new Random(7);
        int edits = 0;
        int full = 0;
        int partly = 0;
        int lost = 0;
        for (int tries = 0; edits < EDITS && tries < EDITS * 40; tries++) {
            int r = random.nextInt(old.recordCount());
            if (old.malaysiaOf(r) != my || (old.noLimit(r) && !old.editable(r)) || old.clipped(r)) {
                continue;
            }
            EditStore store = new EditStore();
            Corrections corrections = new Corrections(old, store);
            Corrections.Stretch stretch = corrections.stretchOf(r);
            if (corrections.edit(stretch, 115, 20261201) != EditStore.OK) {
                continue;
            }
            int points = 0;
            int kept = 0;
            for (int record : stretch.records) {
                if (points == POINTS_PER_EDIT) {
                    break;
                }
                int i = (old.nodesOf(record) - 1) / 2;
                if (old.clipped(record) || i + 1 >= old.nodesOf(record)) {
                    continue;
                }
                double lat = (old.latOf(record, i) + (double) old.latOf(record, i + 1)) / 2e6;
                double lon = (old.lonOf(record, i) + (double) old.lonOf(record, i + 1)) / 2e6;
                double heading = Math.toDegrees(Math.atan2((old.lonOf(record, i + 1) - old.lonOf(record, i)) * Math.cos(Math.toRadians(lat)),
                        old.latOf(record, i + 1) - old.latOf(record, i)));
                heading = (heading + (old.onewayOf(record) == 2 ? 540 : 360)) % 360;
                old.reset();
                OsmLimits.Result before = old.lookup(lat, lon, heading, 5, true);
                if (before == null || store.applies(old, before) == null) {
                    continue;
                }
                points++;
                now.reset();
                OsmLimits.Result after = now.lookup(lat, lon, heading, 5, true);
                if (after != null && store.applies(now, after) != null) {
                    kept++;
                }
            }
            if (points == 0) {
                continue;
            }
            edits++;
            if (kept == points) {
                full++;
            } else if (kept > 0) {
                partly++;
            } else {
                lost++;
            }
        }
        boolean ok = edits > 0 && lost <= MAX_LOST * edits;
        System.out.printf("%s: %d edits: %d fully kept, %d partly, %d lost (%.2f %%)%s%n", country.toUpperCase(java.util.Locale.ROOT),
                edits, full, partly, lost, edits == 0 ? 0.0 : 100.0 * lost / edits, ok ? "" : " FAILED");
        return ok;
    }
}
