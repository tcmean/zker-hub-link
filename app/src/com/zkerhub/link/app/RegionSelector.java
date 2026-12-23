package com.zkerhub.link.app;

import java.util.List;

/**
 * Pure-Java deterministic region selector with border overlap hysteresis.
 * Keeps the active pack steady while inside its buffered border strip so driving along a state or country border
 * never ping-pongs reloads, and prefers smaller nested packs (e.g. {@code sg} over {@code my-peninsular}) and
 * downloaded packs over the bundled SG+MY fallback.
 */
final class RegionSelector {
    /** How far inside a neighboring pack's core bounds GPS must move before leaving the active pack's overlap buffer. */
    static final double SWITCH_HYSTERESIS_M = 2500.0;

    private RegionSelector() {
    }

    /** Picks the pack ID to use at {@code (lat, lon)}, or keeps {@code activeId} when GPS is unavailable or inside hysteresis. */
    static String pick(double lat, double lon, String activeId, List<PackMeta> installed) {
        if (installed == null || installed.isEmpty()) {
            return null;
        }
        PackMeta active = find(installed, activeId);
        if (Double.isNaN(lat) || Double.isNaN(lon)) {
            return active != null ? active.id : installed.get(0).id;
        }

        // Find the best candidate containing (lat, lon): prefer downloaded over bundled, coreBounds over buffered bounds, smallest core area first.
        PackMeta bestCore = bestContaining(installed, lat, lon, true);
        PackMeta bestBuf = bestCore != null ? bestCore : bestContaining(installed, lat, lon, false);

        if (active == null) {
            return bestBuf != null ? bestBuf.id : installed.get(0).id;
        }

        // If a downloaded pack covers our core location while we are currently on bundled SG+MY, switch immediately.
        if (active.bundled && bestCore != null && !bestCore.bundled) {
            return bestCore.id;
        }

        // If inside active's core bounds: stay unless a strictly smaller non-bundled pack's core contains us (e.g. SG nested in MY box).
        if (active.inCore(lat, lon)) {
            if (bestCore != null && !bestCore.id.equals(active.id) && !bestCore.bundled
                    && bestCore.coreAreaDeg2() < active.coreAreaDeg2() * 0.5) {
                return bestCore.id;
            }
            return active.id;
        }

        // Inside active's buffered overlap strip: stay until we are clearly inside another pack's core (hysteresis).
        if (active.inBounds(lat, lon)) {
            if (bestCore != null && !bestCore.id.equals(active.id)
                    && bestCore.marginInsideCoreM(lat, lon) >= SWITCH_HYSTERESIS_M) {
                return bestCore.id;
            }
            return active.id;
        }

        // Completely outside active's buffered bounds: switch to best matching pack if one exists, else stay put.
        return bestBuf != null ? bestBuf.id : active.id;
    }

    private static PackMeta find(List<PackMeta> list, String id) {
        if (id == null) {
            return null;
        }
        for (PackMeta p : list) {
            if (id.equals(p.id)) {
                return p;
            }
        }
        return null;
    }

    private static PackMeta bestContaining(List<PackMeta> list, double lat, double lon, boolean coreOnly) {
        PackMeta best = null;
        for (PackMeta p : list) {
            boolean hit = coreOnly ? p.inCore(lat, lon) : p.inBounds(lat, lon);
            if (!hit) {
                continue;
            }
            if (best == null || better(p, best)) {
                best = p;
            }
        }
        return best;
    }

    private static boolean better(PackMeta a, PackMeta b) {
        if (a.bundled != b.bundled) {
            return !a.bundled;
        }
        return a.coreAreaDeg2() < b.coreAreaDeg2();
    }
}
