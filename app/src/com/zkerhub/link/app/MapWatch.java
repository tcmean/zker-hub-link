package com.zkerhub.link.app;

/**
 * A page's ear for a map read that ended, only while the page is in use (R66): the page opens it when it is drawn for its owner and
 * closes it when it is left. Work that ends late draws, and never listens again.
 */
final class MapWatch implements MapCache.Listener {
    interface Main {
        void post(Runnable r);
    }

    private final Runnable redraw;
    private final Main main;
    private boolean open;

    MapWatch(Runnable redraw, Main main) {
        this.redraw = redraw;
        this.main = main;
    }

    void open() {
        open = true;
        MapCache.addListener(this);
    }

    void close() {
        open = false;
        MapCache.removeListener(this);
    }

    @Override
    public void onPackChanged(PackMeta meta, OsmLimits limits, CameraFile cameras) {
        main.post(new Runnable() {
            @Override
            public void run() {
                if (open) {
                    redraw.run();
                }
            }
        });
    }
}
