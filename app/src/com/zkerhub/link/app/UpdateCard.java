package com.zkerhub.link.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * In-app GitHub release checker, downloader, and installer card on {@code App -> About}.
 * Checks {@code tcmean/zker-hub-link} releases, verifies SHA-256 against GitHub's native {@code asset.digest},
 * and launches Android's package installer via {@link ApkFileProvider}.
 */
final class UpdateCard {
    private static final String INSTALL_URI = "intent://" + ApkFileProvider.AUTHORITY + "/" + AppUpdater.UPDATE_APK
            + "#Intent;scheme=content;action=android.intent.action.VIEW;type=" + ApkFileProvider.MIME_APK + ";end";
    /** One per process: the About page is made again while an old check or download thread may still run. */
    private static final AppUpdater.Runs RUNS = new AppUpdater.Runs();
    private final Activity activity;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AppPrefs prefs;
    /** Test builds count, as the card last saw it. */
    private boolean tests;
    private TextView pill;
    private LinearLayout box;
    private TextView status;
    private TextView notes;
    private LinearLayout buttons;
    private boolean checking;
    private boolean downloading;
    private AppUpdater.Release latest;
    private File readyApk;
    private String message;
    private AtomicBoolean cancelFlag;

    UpdateCard(Activity activity) {
        this.activity = activity;
        this.prefs = new AppPrefs(activity);
        this.tests = prefs.testBuilds();
    }

    View build() {
        box = Ui.column(activity);
        box.setBackground(Ui.edged(activity, Theme.surface));
        int pad = Ui.dp(activity, Theme.CARD_PAD_DP);
        box.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP);
        lp.topMargin = Ui.dp(activity, Theme.TARGET_GAP_DP);
        box.setLayoutParams(lp);

        LinearLayout top = Ui.row(activity);
        LinearLayout left = Ui.column(activity);
        LinearLayout title = Ui.row(activity);
        title.addView(Ui.text(activity, "App updates", true, false), Ui.wrap(activity, false));
        pill = Ui.text(activity, "Test builds", false, false);
        pill.setBackground(Ui.edged(activity, Theme.raised));
        int side = Ui.dp(activity, Theme.TARGET_GAP_DP);
        pill.setPadding(side, 0, side, 0);
        LinearLayout.LayoutParams pp = Ui.wrap(activity, false);
        pp.leftMargin = side;
        title.addView(pill, pp);
        left.addView(title);
        status = Ui.text(activity, "", false, true);
        left.addView(status);
        top.addView(left, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
        buttons = Ui.row(activity);
        LinearLayout.LayoutParams bp = Ui.wrap(activity, false);
        bp.leftMargin = Ui.dp(activity, Theme.TARGET_GAP_DP);
        top.addView(buttons, bp);
        box.addView(top);
        notes = Ui.text(activity, "", false, true);
        notes.setVisibility(View.GONE);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP);
        np.topMargin = Ui.dp(activity, Theme.TARGET_GAP_DP);
        box.addView(notes, np);
        render();
        return box;
    }

    private void addButton(View v) {
        LinearLayout.LayoutParams lp = Ui.wrap(activity, false);
        if (buttons.getChildCount() > 0) {
            lp.leftMargin = Ui.dp(activity, Theme.TARGET_GAP_DP);
        }
        buttons.addView(v, lp);
    }

    /** Leaving the page counts as cancel (R25). */
    void stop() {
        cancelRunning();
        render();
    }

    /** The test builds switch counts differently: what was found under the other rule is dropped (R11). */
    void sync() {
        boolean now = prefs.testBuilds();
        if (now == tests) {
            return;
        }
        tests = now;
        cancelRunning();
        latest = null;
        readyApk = null;
        message = null;
        render();
    }

    private void cancelRunning() {
        if (!checking && !downloading) {
            return;
        }
        RUNS.cancel();
        if (cancelFlag != null) {
            cancelFlag.set(true);
        }
        checking = false;
        downloading = false;
        cancelFlag = null;
        message = null;
    }

    private void render() {
        if (box == null) {
            return;
        }
        buttons.removeAllViews();
        notes.setVisibility(View.GONE);
        pill.setVisibility(prefs.testBuilds() ? View.VISIBLE : View.GONE);

        if (!checking && !downloading && RUNS.cancelling()) {
            status.setText("Current version: " + AppBuild.LABEL);
            TextView b = Ui.button(activity, "Cancelling...", false, null);
            b.setEnabled(false);
            buttons.addView(b, Ui.wrap(activity, false));
            RUNS.whenIdle(new Runnable() {
                @Override
                public void run() {
                    render();
                }
            });
            return;
        }

        if (checking) {
            status.setText("Checking GitHub releases...");
            TextView b = Ui.button(activity, "Checking...", false, new Runnable() {
                @Override
                public void run() {
                }
            });
            b.setEnabled(false);
            buttons.addView(b, Ui.wrap(activity, false));
            return;
        }
        if (downloading) {
            status.setText(message == null ? "Downloading..." : message);
            buttons.addView(Ui.button(activity, "Cancel", false, new Runnable() {
                @Override
                public void run() {
                    cancelRunning();
                    render();
                }
            }), Ui.wrap(activity, false));
            return;
        }
        if (AppUpdater.newer(latest, AppBuild.LABEL)) {
            String line = AppUpdater.foundLine(latest, AppBuild.LABEL, tests);
            if (message != null && !message.isEmpty()) {
                line = line + "\n" + message;
            }
            status.setText(line);
            if (!latest.notes.isEmpty()) {
                notes.setText(latest.notes);
                notes.setVisibility(View.VISIBLE);
            }
            if (readyApk != null && readyApk.isFile() && readyApk.length() > 0) {
                addButton(Ui.button(activity, "Install " + latest.tagName, true, new Runnable() {
                    @Override
                    public void run() {
                        launchInstaller();
                    }
                }));
            } else {
                addButton(Ui.button(activity, "Download & install", true, new Runnable() {
                    @Override
                    public void run() {
                        startDownload(latest);
                    }
                }));
            }
            addButton(Ui.button(activity, "Check again", false, new Runnable() {
                @Override
                public void run() {
                    checkNow();
                }
            }));
            return;
        }
        String base = "Current version: " + AppBuild.LABEL;
        status.setText(message == null || message.isEmpty() ? base : base + " · " + message);
        buttons.addView(Ui.button(activity, "Check for updates", true, new Runnable() {
            @Override
            public void run() {
                checkNow();
            }
        }), Ui.wrap(activity, false));
    }

    private void checkNow() {
        if (checking || downloading || RUNS.cancelling()) {
            return;
        }
        checking = true;
        final boolean withTests = tests;
        final int run = RUNS.start();
        message = null;
        readyApk = null;
        render();
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                AppUpdater.Release found = null;
                String err = null;
                try {
                    found = AppUpdater.fetchLatest(AppBuild.LABEL, withTests);
                } catch (IOException | RuntimeException e) {
                    err = e.getMessage() == null ? "Could not reach GitHub" : e.getMessage();
                }
                final AppUpdater.Release res = found;
                final String failure = err;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!RUNS.current(run)) {
                            RUNS.ended();
                            return;
                        }
                        RUNS.ended();
                        checking = false;
                        if (failure != null) {
                            message = "Check failed: " + failure;
                        } else if (!AppUpdater.newer(res, AppBuild.LABEL)) {
                            latest = res;
                            message = AppUpdater.upToDate(withTests);
                        } else {
                            latest = res;
                            message = null;
                        }
                        render();
                    }
                });
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private void startDownload(final AppUpdater.Release rel) {
        if (downloading || RUNS.cancelling()) {
            return;
        }
        downloading = true;
        message = "Connecting...";
        final int run = RUNS.start();
        final AtomicBoolean cancel = new AtomicBoolean(false);
        cancelFlag = cancel;
        render();
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                File apk = null;
                String err = null;
                try {
                    apk = AppUpdater.download(rel, activity.getCacheDir(), new GitHubClient.Progress() {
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
                                    if (RUNS.current(run)) {
                                        if (total > 0) {
                                            long pct = done * Theme.PERCENT / total;
                                            message = "Downloading " + pct + "% (" + MapsPage.formatBytes(done) + " / " + MapsPage.formatBytes(total) + ")";
                                        } else {
                                            message = "Downloading " + MapsPage.formatBytes(done);
                                        }
                                        render();
                                    }
                                }
                            });
                        }
                    }, cancel);
                } catch (IOException | RuntimeException e) {
                    err = e.getMessage() == null ? "Download failed" : e.getMessage();
                }
                final File out = apk;
                final String failure = err;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!RUNS.current(run)) {
                            RUNS.ended();
                            return;
                        }
                        RUNS.ended();
                        downloading = false;
                        cancelFlag = null;
                        if (failure != null) {
                            message = failure;
                            render();
                        } else {
                            readyApk = out;
                            message = "Verified SHA-256. Opening installer...";
                            render();
                            launchInstaller();
                        }
                    }
                });
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private void launchInstaller() {
        if (readyApk == null || !readyApk.isFile() || readyApk.length() <= 0) {
            message = "Update APK is missing; tap Download & install again.";
            render();
            return;
        }
        if (Build.VERSION.SDK_INT >= Theme.INSTALL_PACKAGES_API && !activity.getPackageManager().canRequestPackageInstalls()) {
            message = "Allow \"Install unknown apps\" for Zker Hub Link once in Android Settings, then return and tap Install.";
            render();
            openInstallPermission();
            return;
        }
        try {
            Intent intent = Intent.parseUri(INSTALL_URI, Intent.URI_INTENT_SCHEME);
            intent.addFlags(Theme.INSTALL_APK_FLAGS);
            activity.startActivity(intent);
        } catch (SecurityException e) {
            message = "Install permission needed. Enable \"Install unknown apps\" for Zker Hub Link, then tap Install.";
            render();
            openInstallPermission();
        } catch (Exception e) {
            message = "Installer unavailable on this firmware. Download from github.com/tcmean/zker-hub-link/releases.";
            render();
        }
    }

    private void openInstallPermission() {
        try {
            Intent intent = Intent.parseUri("package:" + activity.getPackageName(), 0);
            intent.setAction(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
            activity.startActivity(intent);
        } catch (Exception ignored) {
            // Firmware lacks unknown-sources settings page; message already shown
        }
    }
}
