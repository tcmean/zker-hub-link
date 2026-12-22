package com.zkerhub.link.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The Offline Maps manager page ({@code Speed limit -> Maps}).
 * Lets the user check {@code tcmean/zker-hub-link-maps} for map updates ({@code manifest.json} only, ~2 KB),
 * download regional packs (SG, Peninsular MY, East MY, AU VIC/NSW/QLD/WA) with SHA-256 verification and cancel,
 * update installed packs, switch active region, or remove/disable packs.
 */
final class MapsPage {
    interface Host {
        void lead(View v);
        void add(View v);
    }

    private final Context context;
    private final AppPrefs prefs;
    private final PackStore store;
    private final Handler main = new Handler(Looper.getMainLooper());
    private LinearLayout root;
    private TextView statusLine;
    private TextView checkBtn;
    private TextView autoSwitchBtn;
    private LinearLayout installedBox;
    private LinearLayout availableBox;
    private PackMeta.Manifest manifest;
    private boolean checking;
    private String busyId;
    private String busyText;
    private AtomicBoolean cancelFlag;
    private String confirmRemoveId;
    private long confirmRemoveAt;
    private String notice;

    MapsPage(Context context, AppPrefs prefs) {
        this.context = context;
        this.prefs = prefs;
        this.store = PackStore.open(context.getFilesDir());
        this.manifest = store.readManifestCache();
    }

    void build(Host host) {
        root = Ui.column(context);
        LinearLayout topCard = card();
        topCard.addView(Ui.text(context, "Offline regional maps", true, false));
        statusLine = Ui.text(context, "", false, true);
        topCard.addView(statusLine);
        LinearLayout actions = Ui.row(context);
        actions.setPadding(0, Ui.dp(context, Theme.TARGET_GAP_DP), 0, 0);
        checkBtn = Ui.button(context, "Check for updates", true, new Runnable() {
            @Override
            public void run() {
                checkUpdates();
            }
        });
        actions.addView(checkBtn, Ui.wrap(context, false));
        if (prefs.devMode()) {
            autoSwitchBtn = Ui.button(context, "", false, new Runnable() {
                @Override
                public void run() {
                    prefs.setMapAutoSwitch(!prefs.mapAutoSwitch());
                    render();
                }
            });
            LinearLayout.LayoutParams asp = Ui.wrap(context, false);
            asp.leftMargin = Ui.dp(context, Theme.TARGET_GAP_DP);
            actions.addView(autoSwitchBtn, asp);
        } else {
            autoSwitchBtn = null;
        }
        topCard.addView(actions);
        root.addView(topCard);

        LinearLayout instHeader = sectionLabel("Installed maps");
        root.addView(instHeader);
        installedBox = Ui.column(context);
        root.addView(installedBox);

        LinearLayout availHeader = sectionLabel("Available to download");
        root.addView(availHeader);
        availableBox = Ui.column(context);
        root.addView(availableBox);

        host.lead(root);
        render();
    }

    void refresh() {
        if (root != null) {
            render();
        }
    }

    void stop() {
        if (cancelFlag != null) {
            cancelFlag.set(true);
        }
    }

    private void addAction(LinearLayout row, View v) {
        LinearLayout.LayoutParams lp = Ui.wrap(context, false);
        if (row.getChildCount() > 0) {
            lp.leftMargin = Ui.dp(context, Theme.TARGET_GAP_DP);
        }
        row.addView(v, lp);
    }

    private LinearLayout card() {
        LinearLayout box = Ui.column(context);
        box.setBackground(Ui.edged(context, Theme.surface));
        int pad = Ui.dp(context, Theme.CARD_PAD_DP);
        box.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP);
        lp.topMargin = Ui.dp(context, Theme.TARGET_GAP_DP);
        box.setLayoutParams(lp);
        return box;
    }

    private LinearLayout sectionLabel(String text) {
        LinearLayout row = Ui.row(context);
        row.setPadding(0, Ui.dp(context, Theme.CARD_PAD_DP), 0, 0);
        row.addView(Ui.text(context, text, true, false));
        return row;
    }

    private void render() {
        if (root == null) {
            return;
        }
        boolean bundledOff = prefs.mapBundledOff();
        PackMeta bundled = MapCache.bundledMeta(context);
        List<PackMeta> installed = store.installed(bundledOff, bundled);
        String activeId = MapCache.activeId(context);
        long diskBytes = store.totalDiskBytes();

        StringBuilder sb = new StringBuilder();
        sb.append(installed.size()).append(installed.size() == 1 ? " map active/ready" : " maps installed");
        if (diskBytes > 0) {
            sb.append(" · ").append(formatBytes(diskBytes)).append(" downloaded");
        }
        if (notice != null && !notice.isEmpty()) {
            sb.append(" · ").append(notice);
        } else if (manifest != null) {
            int updates = countUpdates(installed, manifest);
            sb.append(updates > 0 ? " · " + updates + (updates == 1 ? " update available" : " updates available")
                    : " · Up to date");
        } else {
            sb.append(" · Tap Check for updates to browse regions");
        }
        statusLine.setText(sb.toString());
        checkBtn.setText(checking ? "Checking..." : "Check for updates");
        checkBtn.setEnabled(!checking && busyId == null);
        if (autoSwitchBtn != null) {
            boolean autoOn = prefs.mapAutoSwitch();
            autoSwitchBtn.setText(autoOn ? "GPS auto-switch: On" : "GPS auto-switch: Off");
        }

        Map<String, PackMeta> remoteById = new HashMap<>();
        if (manifest != null) {
            for (PackMeta p : manifest.packs) {
                remoteById.put(p.id, p);
            }
        }
        Map<String, PackMeta> installedById = new HashMap<>();
        for (PackMeta p : installed) {
            installedById.put(p.id, p);
        }

        installedBox.removeAllViews();
        if (installed.isEmpty()) {
            LinearLayout empty = card();
            empty.addView(Ui.text(context, "No maps enabled. Re-enable bundled SG+MY or download a region below.", false, true));
            if (bundledOff) {
                LinearLayout row = Ui.row(context);
                row.setPadding(0, Ui.dp(context, Theme.TARGET_GAP_DP), 0, 0);
                row.addView(Ui.button(context, "Re-enable bundled SG + MY", true, new Runnable() {
                    @Override
                    public void run() {
                        prefs.putBool(SettingsCodec.MAP_BUNDLED_OFF, false);
                        reloadAsync();
                    }
                }), Ui.wrap(context, false));
                empty.addView(row);
            }
            installedBox.addView(empty);
        } else {
            for (PackMeta p : installed) {
                installedBox.addView(installedCard(p, p.id.equals(activeId), remoteById.get(p.id)));
            }
            if (bundledOff) {
                LinearLayout row = Ui.row(context);
                row.setPadding(0, Ui.dp(context, Theme.TARGET_GAP_DP), 0, 0);
                row.addView(Ui.button(context, "Re-enable bundled SG + MY", false, new Runnable() {
                    @Override
                    public void run() {
                        prefs.putBool(SettingsCodec.MAP_BUNDLED_OFF, false);
                        reloadAsync();
                    }
                }), Ui.wrap(context, false));
                installedBox.addView(row);
            }
        }

        availableBox.removeAllViews();
        if (manifest == null) {
            LinearLayout hint = card();
            hint.addView(Ui.text(context, "Tap \"Check for updates\" above to load available regions from GitHub (SG, Peninsular & East Malaysia, Australia VIC/NSW/QLD/WA).", false, true));
            availableBox.addView(hint);
        } else {
            List<PackMeta> avail = new ArrayList<>();
            for (PackMeta r : manifest.packs) {
                if (!installedById.containsKey(r.id)) {
                    avail.add(r);
                }
            }
            if (avail.isEmpty()) {
                LinearLayout none = card();
                none.addView(Ui.text(context, "All published regions are already installed.", false, true));
                availableBox.addView(none);
            } else {
                for (PackMeta r : avail) {
                    availableBox.addView(availableCard(r));
                }
            }
        }
    }

    private View installedCard(final PackMeta p, boolean active, final PackMeta remote) {
        LinearLayout c = card();
        String title = p.name + (active ? "  ·  Active" : "") + (p.bundled ? "  (Bundled)" : "");
        c.addView(Ui.text(context, title, true, false));
        StringBuilder meta = new StringBuilder();
        if (p.dataDate > 0) {
            meta.append("Data ").append(CameraData.formatDate(p.dataDate));
        }
        if (p.roadCount > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(p.roadCount).append(" roads");
        }
        if (p.cameraCount > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(p.cameraCount).append(" cameras");
        }
        if (!p.bundled && p.installedBytes > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(formatBytes(p.installedBytes));
        }
        c.addView(Ui.text(context, meta.toString(), false, true));

        boolean isBusy = p.id.equals(busyId);
        if (isBusy && busyText != null) {
            c.addView(Ui.text(context, busyText, false, false));
        }

        LinearLayout row = Ui.row(context);
        row.setPadding(0, Ui.dp(context, Theme.TARGET_GAP_DP), 0, 0);
        if (isBusy) {
            addAction(row, Ui.button(context, "Cancel", false, new Runnable() {
                @Override
                public void run() {
                    if (cancelFlag != null) {
                        cancelFlag.set(true);
                    }
                }
            }));
        } else {
            if (!active) {
                TextView useBtn = Ui.button(context, "Use now", false, new Runnable() {
                    @Override
                    public void run() {
                        switchPackAsync(p);
                    }
                });
                useBtn.setEnabled(busyId == null);
                addAction(row, useBtn);
            }
            if (remote != null && hasUpdate(p, remote)) {
                if (remote.formatSupported()) {
                    String lbl = "Update (" + formatBytes(remote.downloadBytes) + ")";
                    TextView updBtn = Ui.button(context, lbl, true, new Runnable() {
                        @Override
                        public void run() {
                            downloadPack(remote);
                        }
                    });
                    updBtn.setEnabled(busyId == null);
                    addAction(row, updBtn);
                } else {
                    addAction(row, Ui.text(context, "App update required", false, true));
                }
            }
            boolean confirming = p.id.equals(confirmRemoveId) && Anim.now() - confirmRemoveAt <= Theme.MAP_CONFIRM_MS;
            String remLabel = p.bundled ? (confirming ? "Confirm disable" : "Disable")
                    : (confirming ? "Confirm remove" : "Remove");
            TextView remBtn = Ui.button(context, remLabel, false, new Runnable() {
                @Override
                public void run() {
                    handleRemove(p);
                }
            });
            remBtn.setEnabled(busyId == null);
            addAction(row, remBtn);
        }
        c.addView(row);
        return c;
    }

    private View availableCard(final PackMeta r) {
        LinearLayout c = card();
        String title = r.country.isEmpty() ? r.name : r.country + " — " + r.name;
        c.addView(Ui.text(context, title, true, false));
        StringBuilder meta = new StringBuilder();
        if (r.dataDate > 0) {
            meta.append("Data ").append(CameraData.formatDate(r.dataDate));
        }
        if (r.roadCount > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(r.roadCount).append(" roads");
        }
        if (r.cameraCount > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(r.cameraCount).append(" cameras");
        }
        if (r.downloadBytes > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(formatBytes(r.downloadBytes)).append(" download");
        }
        c.addView(Ui.text(context, meta.toString(), false, true));

        boolean isBusy = r.id.equals(busyId);
        if (isBusy && busyText != null) {
            c.addView(Ui.text(context, busyText, false, false));
        }

        LinearLayout row = Ui.row(context);
        row.setPadding(0, Ui.dp(context, Theme.TARGET_GAP_DP), 0, 0);
        if (isBusy) {
            row.addView(Ui.button(context, "Cancel", false, new Runnable() {
                @Override
                public void run() {
                    if (cancelFlag != null) {
                        cancelFlag.set(true);
                    }
                }
            }), Ui.wrap(context, false));
        } else if (!r.formatSupported()) {
            row.addView(Ui.text(context, "App update required for this map", false, true));
        } else {
            TextView dlBtn = Ui.button(context, "Download", true, new Runnable() {
                @Override
                public void run() {
                    downloadPack(r);
                }
            });
            dlBtn.setEnabled(busyId == null);
            row.addView(dlBtn, Ui.wrap(context, false));
        }
        c.addView(row);
        return c;
    }

    private void handleRemove(PackMeta p) {
        long now = Anim.now();
        if (!p.id.equals(confirmRemoveId) || now - confirmRemoveAt > Theme.MAP_CONFIRM_MS) {
            confirmRemoveId = p.id;
            confirmRemoveAt = now;
            render();
            return;
        }
        confirmRemoveId = null;
        if (p.bundled) {
            prefs.putBool(SettingsCodec.MAP_BUNDLED_OFF, true);
            notice = "Bundled SG + MY disabled";
        } else {
            store.remove(p.id);
            notice = "Removed " + p.name;
        }
        reloadAsync();
    }

    private void checkUpdates() {
        if (checking || busyId != null) {
            return;
        }
        checking = true;
        notice = null;
        render();
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                PackMeta.Manifest fetched = null;
                String err = null;
                try {
                    String json = PackStore.fetchManifestJson();
                    fetched = PackMeta.parseManifest(json);
                    if (fetched == null) {
                        err = "Unreadable map manifest";
                    } else {
                        store.saveManifestCache(json);
                    }
                } catch (IOException e) {
                    err = e.getMessage() == null ? "Could not reach GitHub" : e.getMessage();
                }
                final PackMeta.Manifest result = fetched;
                final String failure = err;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        checking = false;
                        if (result != null) {
                            manifest = result;
                            notice = null;
                        } else {
                            notice = "Check failed: " + failure;
                        }
                        render();
                    }
                });
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private void downloadPack(final PackMeta remote) {
        if (busyId != null) {
            return;
        }
        if (!store.hasSpaceFor(remote.installedBytes)) {
            notice = "Not enough free storage for " + remote.name;
            render();
            return;
        }
        busyId = remote.id;
        busyText = "Connecting...";
        cancelFlag = new AtomicBoolean(false);
        notice = null;
        render();
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                File part = store.tempZip(remote.id);
                try {
                    PackStore.downloadPackZip(remote, part, new GitHubClient.Progress() {
                                private long lastPost;

                                @Override
                                public void onProgress(final long done, final long total) {
                                    long now = Anim.now();
                                    if (now - lastPost < Theme.TICK_MS && done < total) {
                                        return;
                                    }
                                    lastPost = now;
                                    main.post(new Runnable() {
                                        @Override
                                        public void run() {
                                            if (remote.id.equals(busyId)) {
                                                if (total > 0) {
                                                    long pct = done * Theme.PERCENT / total;
                                                    busyText = "Downloading " + pct + "% (" + formatBytes(done) + " / " + formatBytes(total) + ")";
                                                } else {
                                                    busyText = "Downloading " + formatBytes(done);
                                                }
                                                render();
                                            }
                                        }
                                    });
                                }
                            }, cancelFlag);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (remote.id.equals(busyId)) {
                                busyText = "Verifying and installing...";
                                render();
                            }
                        }
                    });
                    store.installZip(part, remote.id, remote.installedBytes);
                    part.delete();
                    MapCache.switchTo(context, remote.id);
                } catch (IOException | RuntimeException e) {
                    part.delete();
                    err = e.getMessage() == null ? "Download failed" : e.getMessage();
                }
                final String failure = err;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        busyId = null;
                        busyText = null;
                        cancelFlag = null;
                        notice = failure == null ? ("Installed " + remote.name) : failure;
                        render();
                    }
                });
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private void switchPackAsync(final PackMeta p) {
        notice = "Switching map...";
        render();
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                MapCache.switchTo(context, p.id);
                CarInputs.Fix loc = ApproxLocation.cached(context);
                final boolean outsideGps = prefs.mapAutoSwitch() && loc != null && !p.inBounds(loc.lat, loc.lon);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        notice = outsideGps
                                ? "Using " + p.name + " (GPS auto-switch is on — will switch back to your local map; disable in Developer mode to lock)"
                                : null;
                        render();
                    }
                });
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private void reloadAsync() {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                MapCache.reload(context);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        render();
                    }
                });
            }
        });
        t.setDaemon(true);
        t.start();
    }

    static boolean hasUpdate(PackMeta installed, PackMeta remote) {
        if (installed == null || remote == null || installed.bundled) {
            return false;
        }
        if (remote.dataDate > installed.dataDate) {
            return true;
        }
        return !remote.sha256.isEmpty() && !installed.sha256.isEmpty()
                && !remote.sha256.equalsIgnoreCase(installed.sha256);
    }

    private static int countUpdates(List<PackMeta> installed, PackMeta.Manifest manifest) {
        if (manifest == null) {
            return 0;
        }
        Map<String, PackMeta> map = new HashMap<>();
        for (PackMeta r : manifest.packs) {
            map.put(r.id, r);
        }
        int n = 0;
        for (PackMeta p : installed) {
            if (hasUpdate(p, map.get(p.id))) {
                n++;
            }
        }
        return n;
    }

    static String formatBytes(long bytes) {
        return PackMeta.formatBytes(bytes);
    }
}
