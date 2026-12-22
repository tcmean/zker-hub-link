package com.zkerhub.link.app;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Process-wide holder for the single active offline map pack ({@link OsmLimits} + {@link CameraFile} + {@link PackMeta}).
 * Shared by {@link DriveService}, {@link CorrectionsActivity}, and {@link CameraData} so opening the Map Editor
 * never allocates a second copy of {@link OsmLimits} in RAM, and installing/switching/removing a pack hot-reloads
 * all live consumers cleanly.
 */
final class MapCache {
    interface Listener {
        void onPackChanged(PackMeta meta, OsmLimits limits, CameraFile cameras);
    }

    private static final List<Listener> listeners = new ArrayList<>();
    private static String activeId;
    private static PackMeta activeMeta;
    private static OsmLimits activeLimits;
    private static CameraFile activeCameras;
    private static String cameraError;
    private static boolean loaded;
    private static PackMeta bundledMetaCache;

    private MapCache() {
    }

    static synchronized void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) {
            listeners.add(l);
        }
    }

    static synchronized void removeListener(Listener l) {
        listeners.remove(l);
    }

    /** Returns metadata for the bundled SG+MY fallback in {@code res/raw/}. */
    static synchronized PackMeta bundledMeta(Context context) {
        if (bundledMetaCache != null) {
            return bundledMetaCache;
        }
        int date = 0;
        int roads = 0;
        int cams = 0;
        if (activeMeta != null && activeMeta.bundled && activeLimits != null) {
            date = activeLimits.dataDate();
            roads = activeLimits.recordCount();
            cams = activeCameras == null ? 0 : activeCameras.count();
        } else {
            // Read lightweight camera count/date without keeping full limits if not loaded yet
            CameraFile cf = loadBundledCameras(context);
            if (cf != null) {
                cams = cf.count();
                date = cf.osmDate();
            }
        }
        bundledMetaCache = PackMeta.bundled(date, roads, cams);
        return bundledMetaCache;
    }

    /** Ensures the active pack is loaded (preferring the stored/GPS-matched installed pack, falling back to bundled SG+MY). */
    static synchronized void ensureLoaded(Context context) {
        if (loaded) {
            return;
        }
        AppPrefs prefs = new AppPrefs(context);
        PackStore store = PackStore.open(context.getFilesDir());
        List<PackMeta> installed = store.installed(prefs.mapBundledOff(), bundledMeta(context));
        String storedId = prefs.mapActiveId();
        CarInputs.Fix approx = prefs.mapAutoSwitch() ? ApproxLocation.cached(context) : null;
        double lat = approx != null ? approx.lat : Double.NaN;
        double lon = approx != null ? approx.lon : Double.NaN;
        String chosen = RegionSelector.pick(lat, lon, storedId, installed);
        loadPackLocked(context, store, chosen, installed);
    }

    static synchronized OsmLimits limits(Context context) {
        ensureLoaded(context);
        return activeLimits;
    }

    static synchronized CameraFile cameras(Context context) {
        ensureLoaded(context);
        return activeCameras;
    }

    static synchronized String cameraError(Context context) {
        ensureLoaded(context);
        return cameraError;
    }

    static synchronized PackMeta activeMeta(Context context) {
        ensureLoaded(context);
        return activeMeta;
    }

    static synchronized String activeId(Context context) {
        ensureLoaded(context);
        return activeId;
    }

    /** Loads a specific pack (either active or for Map Editor browsing) without changing {@link #activeId} unless {@code makeActive}. */
    static LoadedPack loadPack(Context context, String packId) {
        PackStore store = PackStore.open(context.getFilesDir());
        if (PackMeta.BUNDLED_ID.equals(packId) || packId == null) {
            OsmLimits lim = loadBundledLimits(context);
            CameraFile cam = loadBundledCameras(context);
            PackMeta meta = PackMeta.bundled(lim == null ? 0 : lim.dataDate(), lim == null ? 0 : lim.recordCount(), cam == null ? 0 : cam.count());
            return new LoadedPack(meta, lim, cam, cam == null ? "Camera file unavailable" : null);
        }
        PackMeta meta = store.readInstalled(packId);
        if (meta == null) {
            return null;
        }
        File dir = store.packDir(packId);
        OsmLimits lim = null;
        CameraFile cam = null;
        String err = null;
        try (InputStream in = new FileInputStream(new File(dir, PackStore.FILE_LIMITS))) {
            lim = OsmLimits.load(in);
        } catch (IOException | RuntimeException e) {
            lim = null;
        }
        try (InputStream in = new FileInputStream(new File(dir, PackStore.FILE_CAMERAS))) {
            cam = CameraFile.load(in);
        } catch (IOException | RuntimeException e) {
            err = e.getMessage() == null ? "Camera file error" : e.getMessage();
        }
        return new LoadedPack(meta, lim, cam, err);
    }

    /** Loads {@link MapBackground} for the given pack ID (downloaded or bundled). */
    static MapBackground loadBackground(Context context, String packId, MapGeometry geometry) {
        if (geometry == null) {
            return null;
        }
        if (packId != null && !PackMeta.BUNDLED_ID.equals(packId)) {
            PackStore store = PackStore.open(context.getFilesDir());
            PackMeta meta = store.readInstalled(packId);
            if (meta != null) {
                File bgFile = new File(store.packDir(packId), PackStore.FILE_MAPBG);
                try (InputStream in = new FileInputStream(bgFile)) {
                    return MapBackground.load(in, geometry, meta.fineBox, meta.coarseBox, meta.landmarkNames, meta.landmarkAt);
                } catch (IOException | RuntimeException e) {
                    return null;
                }
            }
        }
        int id = context.getResources().getIdentifier("mapbg", "raw", context.getPackageName());
        if (id == 0) {
            return null;
        }
        try (InputStream in = context.getResources().openRawResource(id)) {
            return MapBackground.load(in, geometry);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** Switches the active pack (persists choice, loads pack, notifies listeners). */
    static void switchTo(Context context, String packId) {
        AppPrefs prefs = new AppPrefs(context);
        PackStore store = PackStore.open(context.getFilesDir());
        List<PackMeta> installed;
        synchronized (MapCache.class) {
            installed = store.installed(prefs.mapBundledOff(), bundledMeta(context));
        }
        LoadedPack next = loadPack(context, packId);
        if (next == null && !installed.isEmpty()) {
            next = loadPack(context, installed.get(0).id);
        }
        List<Listener> snap;
        PackMeta meta;
        OsmLimits lim;
        CameraFile cam;
        synchronized (MapCache.class) {
            loaded = true;
            if (next != null) {
                activeId = next.meta.id;
                activeMeta = next.meta;
                activeLimits = next.limits;
                activeCameras = next.cameras;
                cameraError = next.cameraError;
                if (next.meta.bundled) {
                    bundledMetaCache = next.meta;
                }
            } else {
                activeId = null;
                activeMeta = null;
                activeLimits = null;
                activeCameras = null;
                cameraError = "No map pack installed";
            }
            meta = activeMeta;
            lim = activeLimits;
            cam = activeCameras;
            snap = new ArrayList<>(listeners);
        }
        if (meta != null) {
            prefs.putString(SettingsCodec.MAP_ACTIVE_ID, meta.id);
        }
        for (Listener l : snap) {
            l.onPackChanged(meta, lim, cam);
        }
    }

    /** Reloads the active pack from disk/prefs (called after download, update, remove, or bundled toggle). */
    static void reload(Context context) {
        AppPrefs prefs = new AppPrefs(context);
        PackStore store = PackStore.open(context.getFilesDir());
        List<PackMeta> installed;
        String current;
        synchronized (MapCache.class) {
            installed = store.installed(prefs.mapBundledOff(), bundledMeta(context));
            current = activeId != null ? activeId : prefs.mapActiveId();
        }
        CarInputs.Fix approx = prefs.mapAutoSwitch() ? ApproxLocation.cached(context) : null;
        double lat = approx != null ? approx.lat : Double.NaN;
        double lon = approx != null ? approx.lon : Double.NaN;
        String target = RegionSelector.pick(lat, lon, current, installed);
        switchTo(context, target);
    }

    /** Clears in-memory cache (for tests). */
    static synchronized void resetForTest() {
        loaded = false;
        activeId = null;
        activeMeta = null;
        activeLimits = null;
        activeCameras = null;
        cameraError = null;
        bundledMetaCache = null;
    }

    private static void loadPackLocked(Context context, PackStore store, String chosen, List<PackMeta> installed) {
        loaded = true;
        LoadedPack next = chosen != null ? loadPack(context, chosen) : null;
        if (next == null && !installed.isEmpty()) {
            next = loadPack(context, installed.get(0).id);
        }
        if (next != null) {
            activeId = next.meta.id;
            activeMeta = next.meta;
            activeLimits = next.limits;
            activeCameras = next.cameras;
            cameraError = next.cameraError;
            if (next.meta.bundled) {
                bundledMetaCache = next.meta;
            }
        } else {
            activeId = null;
            activeMeta = null;
            activeLimits = null;
            activeCameras = null;
            cameraError = "No map pack installed";
        }
    }

    private static OsmLimits loadBundledLimits(Context context) {
        int id = context.getResources().getIdentifier("limits", "raw", context.getPackageName());
        if (id == 0) {
            return null;
        }
        try (InputStream in = context.getResources().openRawResource(id)) {
            return OsmLimits.load(in);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static CameraFile loadBundledCameras(Context context) {
        int id = context.getResources().getIdentifier("sg_cameras", "raw", context.getPackageName());
        if (id == 0) {
            return null;
        }
        try (InputStream in = context.getResources().openRawResource(id)) {
            return CameraFile.load(in);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    static final class LoadedPack {
        final PackMeta meta;
        final OsmLimits limits;
        final CameraFile cameras;
        final String cameraError;

        LoadedPack(PackMeta meta, OsmLimits limits, CameraFile cameras, String cameraError) {
            this.meta = meta;
            this.limits = limits;
            this.cameras = cameras;
            this.cameraError = cameraError;
        }
    }
}
