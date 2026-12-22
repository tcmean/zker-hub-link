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
    private final Activity activity;
    private final Handler main = new Handler(Looper.getMainLooper());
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
        left.addView(Ui.text(activity, "App updates", true, false));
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

    void stop() {
        if (cancelFlag != null) {
            cancelFlag.set(true);
        }
    }

    private void render() {
        if (box == null) {
            return;
        }
        buttons.removeAllViews();
        notes.setVisibility(View.GONE);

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
                    if (cancelFlag != null) {
                        cancelFlag.set(true);
                    }
                }
            }), Ui.wrap(activity, false));
            return;
        }
        if (latest != null && AppUpdater.compareVersions(latest.versionName, AppBuild.LABEL) > 0) {
            String sizeText = latest.apkBytes > 0 ? " (" + MapsPage.formatBytes(latest.apkBytes) + ")" : "";
            String line = "New version " + latest.tagName + sizeText + " available (current: " + AppBuild.LABEL + ").";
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
        if (checking || downloading) {
            return;
        }
        checking = true;
        message = null;
        readyApk = null;
        render();
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                AppUpdater.Release found = null;
                String err = null;
                try {
                    found = AppUpdater.fetchLatest(AppBuild.LABEL);
                } catch (IOException e) {
                    err = e.getMessage() == null ? "Could not reach GitHub" : e.getMessage();
                }
                final AppUpdater.Release res = found;
                final String failure = err;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        checking = false;
                        if (failure != null) {
                            message = "Check failed: " + failure;
                        } else if (res == null || AppUpdater.compareVersions(res.versionName, AppBuild.LABEL) <= 0) {
                            latest = res;
                            message = "Up to date";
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
        if (downloading) {
            return;
        }
        downloading = true;
        message = "Connecting...";
        cancelFlag = new AtomicBoolean(false);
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
                                    if (downloading) {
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
                    }, cancelFlag);
                } catch (IOException | RuntimeException e) {
                    err = e.getMessage() == null ? "Download failed" : e.getMessage();
                }
                final File out = apk;
                final String failure = err;
                main.post(new Runnable() {
                    @Override
                    public void run() {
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
