package com.zkerhub.link.app;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.HashMap;

/**
 * Which map is in use and the one place maps are read (R61). Asking what is in use never waits and never reads; every read is
 * under one lock, one at a time, and never on the main thread. A map already in memory is handed out again, so there is no second
 * copy. No Android, so it is tested as is.
 */
final class MapHolder {
    /** The maps on the device. {@link #stamp} is cheap and tells a replaced map from the same one; the rest is slow. */
    interface Source {
        String stamp(String id);

        /** Null when there is no such map. */
        MapCache.LoadedPack load(String id);

        OsmLimits roads(String id) throws IOException;

        /** The map to use when the wanted one cannot be had, or null. */
        String fallback();
    }

    interface Main {
        boolean here();

        /** Milliseconds, for the wait between two reads that ran out of memory. */
        long now();
    }

    interface Published {
        /** {@code now} is the map in use, null with none; called on the loading thread. */
        void published(MapCache.LoadedPack now);
    }

    private static final class Kept {
        final String stamp;
        final PackMeta meta;
        final WeakReference<OsmLimits> limits;
        final CameraFile cameras;
        final String cameraError;

        Kept(String stamp, MapCache.LoadedPack pack) {
            this.stamp = stamp;
            meta = pack.meta;
            limits = new WeakReference<>(pack.limits);
            cameras = pack.cameras;
            cameraError = pack.cameraError;
        }
    }

    /** A read that ran out of memory is tried again no sooner than this (R66). */
    static final long AGAIN_MS = Theme.MAP_READ_AGAIN_MS;

    private final Main main;
    private final Published published;
    /** Held for the length of a read. */
    private final Object reading = new Object();
    private final HashMap<String, Kept> kept = new HashMap<>();
    /** The read that last ran out of memory, under {@link #reading}. */
    private String fullRead;
    private OutOfMemoryError fullError;
    private long fullAt;
    /** The wanted map was not read for want of memory, under this object's lock. */
    private boolean full;
    /** Under this object's lock, which is never held during a read. */
    private MapCache.LoadedPack current;
    private String currentStamp;
    private boolean none;
    private String wanted;
    private Source source;
    private int asked;
    private int done;

    MapHolder(Main main, Published published) {
        this.main = main;
        this.published = published;
    }

    synchronized MapCache.LoadedPack current() {
        return current;
    }

    /** The map in use; before the first one is there, the one asked for. */
    synchronized String id() {
        return current != null ? current.meta.id : none ? null : wanted;
    }

    /** The map asked for last. */
    synchronized String wanted() {
        return wanted;
    }

    synchronized boolean started() {
        return asked > 0;
    }

    /** True until the first map is there, or is known not to be. */
    synchronized boolean waiting() {
        return current == null && asked != done;
    }

    synchronized boolean none() {
        return none;
    }

    /** The first ask starts the read on a thread of its own and returns; so does the first one a minute after memory ran out. */
    void ask(String id, Source from) {
        synchronized (this) {
            if (asked == 0) {
                wanted = id;
            } else if (!full || asked != done || main.now() - fullAt < AGAIN_MS) {
                return;
            }
            full = false;
            source = from;
            asked++;
        }
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                drain();
            }
        });
        t.setDaemon(true);
        t.start();
    }

    /**
     * Puts a map in use and returns when the latest wanted one is; the one before stays in use until then. {@code asking} runs with
     * the request taken, so what it stores is in the order of the requests.
     */
    void want(String id, Source from, Runnable asking) {
        offMain();
        synchronized (this) {
            wanted = id;
            source = from;
            asked++;
            if (asking != null) {
                asking.run();
            }
        }
        drain();
    }

    void want(String id, Source from) {
        want(id, from, null);
    }

    /** A map to look at, waiting for a read that is running; the map in use stays as it is. */
    MapCache.LoadedPack get(String id, Source from) {
        offMain();
        synchronized (reading) {
            return take(id, from, from.stamp(id));
        }
    }

    /** The roads of one map alone; one not in memory yet is not kept. */
    OsmLimits roads(String id, Source from) throws IOException {
        offMain();
        synchronized (reading) {
            MapCache.LoadedPack have = inMemory(id, from.stamp(id));
            return have != null ? have.limits : from.roads(id);
        }
    }

    private void offMain() {
        if (main.here()) {
            throw new IllegalStateException("a map read on the main thread");
        }
    }

    private void drain() {
        offMain();
        synchronized (reading) {
            while (true) {
                String id;
                Source from;
                int at;
                synchronized (this) {
                    if (done == asked) {
                        return;
                    }
                    id = wanted;
                    from = source;
                    at = asked;
                }
                MapCache.LoadedPack next = null;
                String stamp = null;
                boolean failed = false;
                try {
                    if (id != null) {
                        stamp = from.stamp(id);
                        next = take(id, from, stamp);
                    }
                    if (next == null) {
                        String other = from.fallback();
                        if (other != null) {
                            stamp = from.stamp(other);
                            next = take(other, from, stamp);
                        }
                    }
                } catch (OutOfMemoryError e) {
                    failed = true;
                }
                MapCache.LoadedPack now;
                synchronized (this) {
                    if (at != asked) {
                        continue;
                    }
                    done = at;
                    // Not kept: it holds the screen or service that asked
                    source = null;
                    full = failed;
                    // Not enough memory leaves what was in use, and then there is nothing new to tell: camera tracking goes on
                    if (failed && current != null) {
                        continue;
                    }
                    if (!failed) {
                        current = next;
                        currentStamp = stamp;
                        none = next == null;
                    }
                    now = current;
                }
                published.published(now);
            }
        }
    }

    /** Under {@link #reading}: the map already in memory, or null. */
    private MapCache.LoadedPack inMemory(String id, String stamp) {
        synchronized (this) {
            if (current != null && current.meta.id.equals(id) && stamp.equals(currentStamp)) {
                return current;
            }
        }
        Kept k = kept.get(id);
        OsmLimits limits = k == null || !k.stamp.equals(stamp) ? null : k.limits.get();
        return limits == null ? null : new MapCache.LoadedPack(k.meta, limits, k.cameras, k.cameraError);
    }

    private MapCache.LoadedPack take(String id, Source from, String stamp) {
        MapCache.LoadedPack have = inMemory(id, stamp);
        if (have != null) {
            return have;
        }
        String key = id + " " + stamp;
        if (key.equals(fullRead) && main.now() - fullAt < AGAIN_MS) {
            throw fullError;
        }
        MapCache.LoadedPack read;
        try {
            read = from.load(id);
        } catch (OutOfMemoryError e) {
            fullRead = key;
            fullError = e;
            fullAt = main.now();
            throw e;
        }
        fullRead = null;
        fullError = null;
        if (read != null && read.limits != null) {
            kept.put(id, new Kept(stamp, read));
        }
        return read;
    }
}
