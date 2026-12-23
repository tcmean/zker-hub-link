package com.zkerhub.link.app;

import android.content.Context;

/** Reads the active offline map pack (downloaded region pack or bundled SG+MY fallback) for the drive and corrections screen. */
final class MapFile {
    private MapFile() {
    }

    /** The active parsed map, shared via {@link MapCache}; null while it is being read, and when missing or damaged. Never waits. */
    static OsmLimits load(Context context) {
        return MapCache.limits(context);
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
