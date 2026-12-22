package com.zkerhub.link.app;

import android.content.Context;

/** Reads the active offline map pack (downloaded region pack or bundled SG+MY fallback) for the drive and corrections screen. */
final class MapFile {
    private MapFile() {
    }

    /** The active parsed map, shared via {@link MapCache}, or null when missing or damaged. */
    static OsmLimits load(Context context) {
        return MapCache.limits(context);
    }

    /** Loads the map for a specific pack ID (reusing {@link MapCache} if it is already active). */
    static OsmLimits load(Context context, String packId) {
        if (packId == null || packId.equals(MapCache.activeId(context))) {
            return MapCache.limits(context);
        }
        MapCache.LoadedPack loaded = MapCache.loadPack(context, packId);
        return loaded == null ? null : loaded.limits;
    }

    /** The country/state background placed in the metres of {@code geometry} for the active pack, or null when missing. */
    static MapBackground loadBackground(Context context, MapGeometry geometry) {
        return MapCache.loadBackground(context, MapCache.activeId(context), geometry);
    }

    /** The country/state background placed in the metres of {@code geometry} for a specific pack ID. */
    static MapBackground loadBackground(Context context, String packId, MapGeometry geometry) {
        return MapCache.loadBackground(context, packId, geometry);
    }
}
