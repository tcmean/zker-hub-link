package com.zkerhub.link.app;

import android.content.Context;
import android.os.Looper;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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
    /** Its own lock: the map's numbers are asked for on the main thread and must not wait. */
    private static final Object META = new Object();
    private static PackMeta bundledMetaCache;
    private static List<PackMeta.Part> bundledPartsCache;
    private static final MapHolder HOLDER = new MapHolder(new MapHolder.Main() {
        @Override
        public boolean here() {
            return Looper.getMainLooper().isCurrentThread();
        }

        @Override
        public long now() {
            return Anim.now();
        }
    }, new MapHolder.Published() {
        @Override
        public void published(LoadedPack now) {
            tell(now);
        }
    });

    private MapCache() {
    }

    static synchronized void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) {
            listeners.add(l);
        }
    }

    static synchronized int listenerCount() {
        return listeners.size();
    }

    static synchronized void removeListener(Listener l) {
        listeners.remove(l);
    }

    /** Returns metadata for the bundled SG+MY fallback in {@code res/raw/}; no map is read, only the camera file's header. */
    static PackMeta bundledMeta(Context context) {
        synchronized (META) {
            if (bundledMetaCache == null) {
                int[] head = bundledCameraHead(context);
                bundledMetaCache = PackMeta.bundled(head == null ? 0 : head[1], 0, head == null ? 0 : head[0]);
            }
            return bundledMetaCache;
        }
    }

    /** Singapore and Peninsular Malaysia inside the bundled map; empty when bundled_maps.json is missing or damaged. */
    static List<PackMeta.Part> bundledParts(Context context) {
        synchronized (META) {
            if (bundledPartsCache == null) {
                bundledPartsCache = readBundledParts(context);
            }
            return bundledPartsCache;
        }
    }

    private static List<PackMeta.Part> readBundledParts(Context context) {
        int id = context.getResources().getIdentifier("bundled_maps", "raw", context.getPackageName());
        if (id == 0) {
            return new ArrayList<>();
        }
        try (InputStream in = context.getResources().openRawResource(id)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[Theme.READ_BUFFER_BYTES];
            for (int n = in.read(buf); n != -1; n = in.read(buf)) {
                out.write(buf, 0, n);
            }
            return PackMeta.parseBundled(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            return new ArrayList<>();
        }
    }

    /** The maps that may be chosen or listed to choose from: installed, without the superseded downloads (R46). */
    static List<PackMeta> choosable(Context context) {
        return PackStore.open(context.getFilesDir()).choosable(new AppPrefs(context).mapBundledOff(), bundledMeta(context), bundledParts(context));
    }

    /** Starts reading the active pack if nothing has yet (preferring the stored/GPS-matched installed pack); never waits. */
    private static void ask(Context context) {
        if (HOLDER.started()) {
            // Only after memory ran out, and at most once a minute, does this read
            HOLDER.ask(null, source(context));
            return;
        }
        AppPrefs prefs = new AppPrefs(context);
        PackStore store = PackStore.open(context.getFilesDir());
        String storedId = prefs.mapActiveId();
        CarInputs.Fix approx = prefs.mapAutoSwitch() ? ApproxLocation.cached(context) : null;
        double lat = approx != null ? approx.lat : Double.NaN;
        double lon = approx != null ? approx.lon : Double.NaN;
        String chosen = store.choose(lat, lon, storedId, prefs.mapBundledOff(), bundledMeta(context), bundledParts(context));
        HOLDER.ask(chosen, source(context));
    }

    /** The active map, or null while it is being read and when there is none. */
    static OsmLimits limits(Context context) {
        ask(context);
        LoadedPack now = HOLDER.current();
        return now == null ? null : now.limits;
    }

    static CameraFile cameras(Context context) {
        ask(context);
        LoadedPack now = HOLDER.current();
        return now == null ? null : now.cameras;
    }

    static String cameraError(Context context) {
        ask(context);
        LoadedPack now = HOLDER.current();
        return now != null ? now.cameraError : HOLDER.none() ? "No map pack installed" : null;
    }

    static PackMeta activeMeta(Context context) {
        ask(context);
        LoadedPack now = HOLDER.current();
        return now == null ? null : now.meta;
    }

    /** Known without the map being there. */
    static String activeId(Context context) {
        ask(context);
        return HOLDER.id();
    }

    /** True while the first map is being read. */
    static boolean waiting() {
        return HOLDER.waiting();
    }

    /** A specific pack (the active one, or for Map Editor browsing), without changing the active one. Waits: never on the main thread. */
    static LoadedPack loadPack(Context context, String packId) {
        return HOLDER.get(packId == null ? PackMeta.BUNDLED_ID : packId, source(context));
    }

    /** The roads held here for a pack, or null: never loads. */
    static OsmLimits held(String packId) {
        LoadedPack now = HOLDER.current();
        return now != null && packId.equals(now.meta.id) ? now.limits : null;
    }

    /** The size of a pack's limits file. */
    static long limitsBytes(Context context, String packId) throws IOException {
        if (!PackMeta.BUNDLED_ID.equals(packId)) {
            return new File(PackStore.open(context.getFilesDir()).packDir(packId), PackStore.FILE_LIMITS).length();
        }
        int id = context.getResources().getIdentifier("limits", "raw", context.getPackageName());
        try (InputStream in = context.getResources().openRawResource(id)) {
            // An asset stream says all that is left of it
            return in.available();
        }
    }

    /** The roads of one pack alone; null when the bundled map cannot be read. Waits: never on the main thread. */
    static OsmLimits limitsOf(Context context, String packId) throws IOException {
        return HOLDER.roads(packId, source(context));
    }

    private static MapHolder.Source source(final Context context) {
        return new MapHolder.Source() {
            @Override
            public String stamp(String id) {
                if (PackMeta.BUNDLED_ID.equals(id)) {
                    return "";
                }
                File dir = PackStore.open(context.getFilesDir()).packDir(id);
                File limits = new File(dir, PackStore.FILE_LIMITS);
                return limits.length() + " " + limits.lastModified() + " " + new File(dir, PackStore.FILE_CAMERAS).lastModified();
            }

            @Override
            public LoadedPack load(String id) {
                return read(context, id);
            }

            @Override
            public OsmLimits roads(String id) throws IOException {
                if (PackMeta.BUNDLED_ID.equals(id)) {
                    return loadBundledLimits(context);
                }
                try (InputStream in = new FileInputStream(new File(PackStore.open(context.getFilesDir()).packDir(id), PackStore.FILE_LIMITS))) {
                    return OsmLimits.load(in);
                }
            }

            @Override
            public String fallback() {
                List<PackMeta> installed = choosable(context);
                return installed.isEmpty() ? null : installed.get(0).id;
            }
        };
    }

    private static LoadedPack read(Context context, String packId) {
        PackStore store = PackStore.open(context.getFilesDir());
        if (PackMeta.BUNDLED_ID.equals(packId)) {
            OsmLimits lim = loadBundledLimits(context);
            CameraFile cam = loadBundledCameras(context);
            PackMeta meta = PackMeta.bundled(lim == null ? 0 : lim.dataDate(), lim == null ? 0 : lim.recordCount(), cam == null ? 0 : cam.count());
            synchronized (META) {
                bundledMetaCache = meta;
            }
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
            cam = CameraFile.load(in, meta.camerasFormat);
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

    /**
     * Switches the active pack and persists the choice; listeners are told when it is there, and the one before stays in use until
     * then. Waits: never on the main thread.
     */
    static void switchTo(Context context, String packId) {
        final AppPrefs prefs = new AppPrefs(context);
        PackStore store = PackStore.open(context.getFilesDir());
        // A download that is set aside, a just installed one too, gives way to the bundled map (R46)
        packId = store.standIn(packId, prefs.mapBundledOff(), bundledParts(context));
        final String asked = packId;
        HOLDER.want(asked, source(context), new Runnable() {
            @Override
            public void run() {
                if (asked != null) {
                    prefs.putString(SettingsCodec.MAP_ACTIVE_ID, asked);
                }
            }
        });
    }

    /** Reloads the active pack from disk/prefs (called after download, update, remove, or bundled toggle). Waits: never on the main thread. */
    static void reload(Context context) {
        AppPrefs prefs = new AppPrefs(context);
        PackStore store = PackStore.open(context.getFilesDir());
        // The one asked for last, which may still be on its way
        String current = HOLDER.wanted() != null ? HOLDER.wanted() : prefs.mapActiveId();
        CarInputs.Fix approx = prefs.mapAutoSwitch() ? ApproxLocation.cached(context) : null;
        double lat = approx != null ? approx.lat : Double.NaN;
        double lon = approx != null ? approx.lon : Double.NaN;
        String target = store.choose(lat, lon, current, prefs.mapBundledOff(), bundledMeta(context), bundledParts(context));
        switchTo(context, target);
    }

    private static void tell(LoadedPack now) {
        List<Listener> snap;
        synchronized (MapCache.class) {
            snap = new ArrayList<>(listeners);
        }
        for (Listener l : snap) {
            l.onPackChanged(now == null ? null : now.meta, now == null ? null : now.limits, now == null ? null : now.cameras);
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

    private static int[] bundledCameraHead(Context context) {
        int id = context.getResources().getIdentifier("sg_cameras", "raw", context.getPackageName());
        if (id == 0) {
            return null;
        }
        try (InputStream in = context.getResources().openRawResource(id)) {
            return CameraFile.head(in);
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
