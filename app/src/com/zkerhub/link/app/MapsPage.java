package com.zkerhub.link.app;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.FrameLayout;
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
    /** Drawn again when a map read ends, while the page is in use. */
    private final MapWatch watch = new MapWatch(new Runnable() {
        @Override
        public void run() {
            refresh();
        }
    }, new MapWatch.Main() {
        @Override
        public void post(Runnable r) {
            main.post(r);
        }
    });
    /** The data line of the card that is downloading, which shows the progress. */
    private TextView progressLine;
    /** What the views were made from ({@link MapsLayout#built}). */
    private String built;
    private int columns;
    private long toggledAt;
    private PackMeta.Manifest manifest;
    /** Singapore and Peninsular Malaysia inside the bundled map; empty when the file is missing or damaged. */
    private final List<PackMeta.Part> parts;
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
        this.parts = MapCache.bundledParts(context);
    }

    void build(Host host) {
        root = Ui.column(context);
        built = null;
        host.lead(root);
        watch.open();
        render();
    }

    void refresh() {
        if (root != null) {
            watch.open();
            render();
        }
    }

    void stop() {
        watch.close();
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

    /** A section's heading, with {@code small} in muted text at the cards' right edge on the same line. */
    private LinearLayout sectionLabel(String text, String small) {
        LinearLayout row = Ui.row(context);
        row.setPadding(0, Ui.dp(context, Theme.CARD_PAD_DP), 0, 0);
        row.addView(Ui.text(context, text, true, false), new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
        row.addView(Ui.text(context, small, false, true));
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

        DisplayMetrics m = context.getResources().getDisplayMetrics();
        int windowDp = Math.round(m.widthPixels / m.density);
        int fontPct = Math.round(context.getResources().getConfiguration().fontScale * Theme.PERCENT);
        int size = Ui.sizeIndex(context);
        int columns = MapsLayout.columns(windowDp, fontPct, size);
        boolean developer = prefs.devMode();
        boolean beside = MapsLayout.buttonsBeside(windowDp, fontPct, size, developer);
        MapsLayout.Plan plan = MapsLayout.plan(bundledOff, installed, manifest);
        String confirming = confirmRemoveId != null && Anim.now() - confirmRemoveAt <= Theme.MAP_CONFIRM_MS ? confirmRemoveId : null;
        String now = developer + MapsLayout.built(columns, beside, plan, activeId, busyId, confirming);
        if (!now.equals(built)) {
            built = now;
            rebuild(plan, columns, beside, developer, activeId, confirming);
        }

        StringBuilder sb = new StringBuilder();
        sb.append(installed.size()).append(installed.size() == 1 ? " map active/ready" : " maps installed");
        if (notice != null && !notice.isEmpty()) {
            sb.append(" · ").append(notice);
        } else if (manifest != null) {
            int updates = countUpdates(installed, manifest);
            Map<String, PackMeta> have = byId(installed);
            String newer = bundledOff ? null : PackMeta.newerDownloads(parts, have, manifest);
            sb.append(updates > 0 ? " · " + updates + (updates == 1 ? " update available" : " updates available")
                    : " · " + (newer != null ? newer : "Up to date"));
        } else {
            sb.append(" · Tap Check for updates to browse regions");
        }
        statusLine.setText(sb.toString());
        checkBtn.setText(checking ? "Checking..." : MapsLayout.CHECK);
        checkBtn.setEnabled(!checking && busyId == null);
        if (autoSwitchBtn != null) {
            autoSwitchBtn.setText(prefs.mapAutoSwitch() ? MapsLayout.AUTO_ON : MapsLayout.AUTO_OFF);
        }
        step();
    }

    /** A step of a download: its text and nothing else, with nothing read from the disk (R68 2). */
    private void step() {
        if (progressLine != null && busyText != null) {
            progressLine.setText(busyText);
        }
    }

    private static Map<String, PackMeta> byId(List<PackMeta> packs) {
        Map<String, PackMeta> out = new HashMap<>();
        for (PackMeta p : packs) {
            out.put(p.id, p);
        }
        return out;
    }

    private void rebuild(MapsLayout.Plan plan, int columns, boolean beside, boolean developer, String activeId, String confirming) {
        this.columns = columns;
        progressLine = null;
        root.removeAllViews();
        root.addView(topCard(beside, developer));

        Map<String, PackMeta> remoteById = byId(plan.published);
        Map<String, PackMeta> installedById = byId(plan.downloads);
        root.addView(sectionLabel("Installed maps", MapsLayout.storageLine(plan.downloads)));
        if (plan.offCard) {
            root.addView(offCard());
        } else if (plan.builtIn != null) {
            PackMeta p = plan.builtIn;
            installedById.put(p.id, p);
            root.addView(installedCard(p, p.id.equals(activeId), null, installedById, p.id.equals(confirming)));
        }
        if (plan.empty) {
            LinearLayout empty = card();
            empty.addView(Ui.text(context, "No maps enabled. Re-enable bundled SG+MY or download a region below.", false, true));
            root.addView(empty);
        }
        List<View> cards = new ArrayList<>();
        for (PackMeta p : plan.downloads) {
            cards.add(installedCard(p, p.id.equals(activeId), remoteById.get(p.id), installedById, p.id.equals(confirming)));
        }
        lay(cards);

        root.addView(sectionLabel("Available to download", ""));
        if (!plan.checked) {
            LinearLayout hint = card();
            hint.addView(Ui.text(context, "Tap \"Check for updates\" above to see the maps you can download.", false, true));
            root.addView(hint);
        } else if (plan.available.isEmpty()) {
            LinearLayout none = card();
            none.addView(Ui.text(context, "All published regions are already installed.", false, true));
            root.addView(none);
        } else {
            List<View> offered = new ArrayList<>();
            for (PackMeta r : plan.available) {
                offered.add(availableCard(r));
            }
            lay(offered);
        }
    }

    /** The cards in their rows; the two of a row are equally high (R67 f). */
    private void lay(List<View> cards) {
        for (List<View> row : MapsLayout.grid(cards, columns)) {
            if (columns == 1) {
                root.addView(row.get(0));
                continue;
            }
            LinearLayout line = Ui.row(context);
            for (View v : row) {
                LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, -1, 1);
                cell.leftMargin = line.getChildCount() > 0 ? Ui.dp(context, Theme.TARGET_GAP_DP) : 0;
                line.addView(v != null ? v : new View(context), cell);
            }
            // The gap is the row's: the row centres its cells, and a full-height cell with a top margin would end below it
            LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP);
            gap.topMargin = Ui.dp(context, Theme.TARGET_GAP_DP);
            root.addView(line, gap);
        }
    }

    private View topCard(boolean beside, boolean developer) {
        LinearLayout top = card();
        LinearLayout words = Ui.column(context);
        words.addView(Ui.text(context, "Offline regional maps", true, false));
        statusLine = Ui.text(context, "", false, true);
        words.addView(statusLine);
        LinearLayout actions = Ui.row(context);
        checkBtn = Ui.button(context, MapsLayout.CHECK, true, new Runnable() {
            @Override
            public void run() {
                checkUpdates();
            }
        });
        addAction(actions, checkBtn);
        if (developer) {
            autoSwitchBtn = Ui.button(context, "", false, new Runnable() {
                @Override
                public void run() {
                    prefs.setMapAutoSwitch(!prefs.mapAutoSwitch());
                    render();
                }
            });
            addAction(actions, autoSwitchBtn);
        } else {
            autoSwitchBtn = null;
        }
        if (beside) {
            LinearLayout line = Ui.row(context);
            line.addView(words, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
            line.addView(actions, Ui.wrap(context, true));
            top.addView(line);
        } else {
            actions.setGravity(Theme.GRAVITY_RIGHT_CENTER);
            actions.setPadding(0, Ui.dp(context, Theme.TARGET_GAP_DP), 0, 0);
            top.addView(words);
            top.addView(actions, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        }
        return top;
    }

    /** A card's title, with the pill of the map in use after it. */
    private LinearLayout nameRow(String title, boolean active) {
        LinearLayout row = Ui.row(context);
        row.addView(Ui.text(context, title, true, false), new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP, 1));
        if (active) {
            TextView pill = Ui.text(context, "Active", false, false);
            pill.setTextColor(Theme.onAccent);
            GradientDrawable face = Ui.box(context, Theme.accent);
            face.setCornerRadius(Ui.dp(context, Theme.PILL_RADIUS_DP));
            pill.setBackground(face);
            int pad = Ui.dp(context, Theme.TARGET_GAP_DP);
            pill.setPadding(pad, 0, pad, 0);
            row.addView(pill, Ui.wrap(context, true));
        }
        return row;
    }

    /** The data line; while the map downloads, the progress stands in its room, so the card keeps its height (R68 9). */
    private void dataLine(LinearLayout c, String line, boolean busy) {
        TextView data = Ui.text(context, line, false, true);
        if (!busy) {
            c.addView(data);
            return;
        }
        data.setVisibility(View.INVISIBLE);
        progressLine = Ui.text(context, busyText == null ? "" : busyText, false, false);
        FrameLayout both = new FrameLayout(context);
        both.addView(data);
        both.addView(progressLine);
        c.addView(both);
    }

    private TextView cancelButton() {
        return Ui.button(context, "Cancel", false, new Runnable() {
            @Override
            public void run() {
                if (cancelFlag != null) {
                    cancelFlag.set(true);
                }
            }
        });
    }

    /** The built-in map while it is switched off: first still, in the plain colours, apart from the installed maps (R68 4, 10). */
    private View offCard() {
        LinearLayout c = card();
        LinearLayout head = Ui.row(context);
        LinearLayout title = Ui.column(context);
        title.addView(nameRow(PackMeta.bundled(0, 0, 0).name + "  (Bundled)  ·  Off", false), Ui.wrap(context, false));
        head.addView(title, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
        head.addView(Ui.button(context, "Re-enable", false, new Runnable() {
            @Override
            public void run() {
                if (MapsLayout.guarded(Anim.now(), toggledAt)) {
                    return;
                }
                toggledAt = Anim.now();
                prefs.putBool(SettingsCodec.MAP_BUNDLED_OFF, false);
                reloadAsync();
            }
        }), Ui.wrap(context, true));
        c.addView(head);
        LinearLayout both = columns > 1 ? Ui.row(context) : Ui.column(context);
        for (PackMeta.Part part : parts) {
            LinearLayout one = Ui.column(context);
            one.setPadding(0, Ui.dp(context, Theme.TARGET_GAP_DP), 0, 0);
            one.addView(Ui.text(context, part.name, false, false));
            one.addView(Ui.text(context, part.line(), false, true));
            both.addView(one, new LinearLayout.LayoutParams(columns > 1 ? 0 : -1, Theme.WINDOW_WRAP, columns > 1 ? 1 : 0));
        }
        c.addView(both);
        c.addView(Ui.text(context, MapsLayout.OFF_LINE, false, true));
        return c;
    }

    private View installedCard(final PackMeta p, boolean active, final PackMeta remote, Map<String, PackMeta> installedById, boolean confirming) {
        LinearLayout c = card();
        if (p.bundled) {
            c.setBackground(Ui.edged(context, Theme.bundledTint));
        }
        String title = p.name + (p.bundled ? "  (Bundled)" : "");
        StringBuilder meta = new StringBuilder();
        if (p.dataDate > 0) {
            meta.append("Data ").append(CameraData.formatDate(p.dataDate));
        }
        if (p.shownRoads() > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(PackMeta.count(p.shownRoads())).append(" roads");
        }
        if (p.shownCameras() > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(PackMeta.count(p.shownCameras())).append(" cameras");
        }
        if (p.withoutCameras()) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append("No speed cameras");
        }
        if (!p.bundled && p.installedBytes > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(formatBytes(p.installedBytes));
        }

        boolean superseded = PackMeta.superseded(p, parts, prefs.mapBundledOff());
        boolean isBusy = p.id.equals(busyId);
        LinearLayout actions = Ui.row(context);
        actions.setGravity(Theme.GRAVITY_RIGHT_CENTER);
        for (int action : MapsLayout.actions(isBusy, active, superseded, remote != null && hasUpdate(p, remote),
                remote != null && remote.formatSupported())) {
            if (action == MapsLayout.CANCEL) {
                addAction(actions, cancelButton());
            } else if (action == MapsLayout.USE) {
                TextView useBtn = button(p.bundled, MapsLayout.USE_NOW, new Runnable() {
                    @Override
                    public void run() {
                        switchPackAsync(p);
                    }
                });
                useBtn.setEnabled(busyId == null);
                addAction(actions, useBtn);
            } else if (action == MapsLayout.UPDATE) {
                String lbl = "Update (" + formatBytes(remote.downloadBytes) + ")";
                TextView updBtn = Ui.button(context, lbl, true, new Runnable() {
                    @Override
                    public void run() {
                        downloadPack(remote);
                    }
                });
                updBtn.setEnabled(busyId == null);
                addAction(actions, updBtn);
            } else if (action == MapsLayout.UPDATE_BLOCKED) {
                addAction(actions, Ui.text(context, "App update required", false, true));
            } else {
                TextView remBtn = button(p.bundled, MapsLayout.removeLabel(p.bundled, confirming), new Runnable() {
                    @Override
                    public void run() {
                        handleRemove(p);
                    }
                });
                remBtn.setEnabled(busyId == null);
                addAction(actions, remBtn);
            }
        }

        if (p.bundled) {
            // The built-in map's buttons stand on the title's line (R67 c)
            LinearLayout head = Ui.row(context);
            LinearLayout name = Ui.column(context);
            name.addView(nameRow(title, active), Ui.wrap(context, false));
            head.addView(name, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
            head.addView(actions, Ui.wrap(context, true));
            c.addView(head);
        } else {
            c.addView(nameRow(title, active), Ui.wrap(context, false));
        }
        if (p.bundled && !parts.isEmpty()) {
            LinearLayout both = columns > 1 ? Ui.row(context) : Ui.column(context);
            both.setGravity(Theme.GRAVITY_TOP);
            for (PackMeta.Part part : parts) {
                LinearLayout one = Ui.column(context);
                one.setPadding(0, Ui.dp(context, Theme.TARGET_GAP_DP), 0, 0);
                one.addView(Ui.text(context, part.name, false, false));
                one.addView(Ui.text(context, part.line(), false, true));
                String compare = part.compare(installedById.get(part.id), manifest);
                if (compare != null) {
                    one.addView(Ui.text(context, compare, false, true));
                }
                both.addView(one, new LinearLayout.LayoutParams(columns > 1 ? 0 : -1, Theme.WINDOW_WRAP, columns > 1 ? 1 : 0));
            }
            c.addView(both);
        } else {
            dataLine(c, meta.toString(), isBusy);
        }
        if (superseded) {
            c.addView(Ui.text(context, PackMeta.NOT_USED, false, false));
        }
        if (!p.bundled) {
            // The room a taller neighbour leaves goes above the buttons, so the rows of a pair stand on one line (R70 b)
            c.addView(new View(context), new LinearLayout.LayoutParams(-1, 0, 1));
            actions.setPadding(0, Ui.dp(context, Theme.TARGET_GAP_DP), 0, 0);
            c.addView(actions, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        }
        return c;
    }

    private TextView button(boolean tinted, String label, Runnable action) {
        return tinted ? Ui.edgedButton(context, label, Theme.bundledEdge, action) : Ui.button(context, label, false, action);
    }

    private View availableCard(final PackMeta r) {
        LinearLayout c = card();
        c.setGravity(Theme.GRAVITY_CENTER_VERTICAL);
        LinearLayout words = Ui.column(context);
        String title = r.cardTitle();
        words.addView(Ui.text(context, title, true, false));
        StringBuilder meta = new StringBuilder();
        if (r.dataDate > 0) {
            meta.append("Data ").append(CameraData.formatDate(r.dataDate));
        }
        if (r.shownRoads() > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(PackMeta.count(r.shownRoads())).append(" roads");
        }
        if (r.shownCameras() > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(PackMeta.count(r.shownCameras())).append(" cameras");
        }
        if (r.withoutCameras()) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append("No speed cameras");
        }
        if (r.downloadBytes > 0) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(formatBytes(r.downloadBytes)).append(" download");
        }
        boolean isBusy = r.id.equals(busyId);
        dataLine(words, meta.toString(), isBusy);

        LinearLayout line = Ui.row(context);
        line.addView(words, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
        if (isBusy) {
            line.addView(cancelButton(), Ui.wrap(context, true));
        } else if (!r.formatSupported()) {
            LinearLayout.LayoutParams side = new LinearLayout.LayoutParams(Ui.dp(context, Theme.MAPS_SIDE_TEXT_DP), Theme.WINDOW_WRAP);
            side.leftMargin = Ui.dp(context, Theme.TARGET_GAP_DP);
            line.addView(Ui.text(context, "App update required for this map", false, true), side);
        } else {
            TextView dlBtn = Ui.button(context, MapsLayout.DOWNLOAD, true, new Runnable() {
                @Override
                public void run() {
                    downloadPack(r);
                }
            });
            dlBtn.setEnabled(busyId == null);
            line.addView(dlBtn, Ui.wrap(context, true));
        }
        c.addView(line, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        return c;
    }

    private void handleRemove(PackMeta p) {
        if (p.bundled && MapsLayout.guarded(Anim.now(), toggledAt)) {
            return;
        }
        long now = Anim.now();
        int tap = MapsLayout.confirmTap(p.id.equals(confirmRemoveId), now, confirmRemoveAt);
        if (tap == MapsLayout.TAP_ARM) {
            confirmRemoveId = p.id;
            confirmRemoveAt = now;
            render();
            return;
        }
        if (tap == MapsLayout.TAP_IGNORED) {
            return;
        }
        confirmRemoveId = null;
        if (p.bundled) {
            toggledAt = Anim.now();
            prefs.putBool(SettingsCodec.MAP_BUNDLED_OFF, true);
            notice = "Bundled SG + MY disabled";
        } else {
            store.remove(p.id);
            notice = "Removed " + p.name;
        }
        // The card and the storage line go at once; the map is read behind them
        render();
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
                                                step();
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
                                step();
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
        // The corrected pack counts its own country's roads, whatever the dates (R47)
        if (remote.homeRoadCount >= 0 && installed.homeRoadCount < 0) {
            return true;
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
