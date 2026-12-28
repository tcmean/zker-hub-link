package com.zkerhub.link.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Cameras page under Speed limit (A6 P5 + Phase 2): master switch, camera types (fixed, red-light, mobile, my cameras),
 * all 7 visual looks + adjustable Banner position (S126i, S126j), warning distance, over-limit margin, unknown direction,
 * HUD / chime / spoken TTS alert options (S126c), live test preview, Mark camera here, and full My cameras / Muted cameras
 * management lists. Every row that depends on a switch hides until it applies (SS4).
 */
final class CameraPage {
    interface Host {
        void lead(View v);

        void add(View v);

        void join(View v);
    }

    private final Context context;
    private final AppPrefs prefs;
    private final Widgets widgets;
    private final ChimePlayer player;
    private CameraSpeaker speaker;
    private TextView sourcesText;
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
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
    private TextView statusLine;
    private TextView actionNote;
    private TextView testBtn;
    private TextView clearMutedBtn;
    private TextView myHeader;
    private LinearLayout mutedListBox;
    private TextView mutedHeader;
    private String lastMutedSig = "";
    private View lookSample;
    private PositionPad bannerPad;
    private boolean testing;
    private final Runnable stopTest = new Runnable() {
        @Override
        public void run() {
            endTest();
        }
    };

    CameraPage(Context context, AppPrefs prefs, Widgets widgets, ChimePlayer player) {
        this.context = context;
        this.prefs = prefs;
        this.widgets = widgets;
        this.player = player;
    }

    /** Builds the Cameras page cards into two fixed columns so showing Banner position never shifts cards between columns. */
    void build(Host host) {
        lastMutedSig = "";
        statusLine = Ui.text(context, "", false, true);
        host.lead(statusLine);

        LinearLayout cols = new LinearLayout(context);
        cols.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout left = Ui.column(context);
        LinearLayout right = Ui.column(context);

        left.addView(widgets.toggle("Speed cameras",
                "Alert ahead of fixed, red-light, mobile and saved cameras (offline, from the map in use)",
                SettingsCodec.CAM_ON, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camOn() ? 1 : 0;
                    }
                }), Ui.cardBelow(context, -1));

        // Camera types
        left.addView(camRow(widgets.toggle("Fixed cameras", "Permanent speed enforcement cameras",
                SettingsCodec.CAM_FIXED, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().fixed ? 1 : 0;
                    }
                })), Ui.cardBelow(context, -1));
        left.addView(camRow(widgets.toggle("Red-light cameras", "Red-light cameras also enforce speed",
                SettingsCodec.CAM_RED_LIGHT, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().redLight ? 1 : 0;
                    }
                })), Ui.cardBelow(context, -1));
        left.addView(camRow(widgets.choice("Mobile camera sites", "Hide, warn only when over the limit, or always show",
                SettingsCodec.CAM_MOBILE, Widgets.longs(Theme.CAM_MOBILE_CHOICES),
                Theme.CAM_MOBILE_NAMES, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().mobileMode;
                    }
                }, false)), Ui.cardBelow(context, -1));
        left.addView(camRow(widgets.toggle("My cameras", "Cameras you marked while driving (up to " + Theme.CAM_USER_MAX + ")",
                SettingsCodec.CAM_MY, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().myCameras ? 1 : 0;
                    }
                })), Ui.cardBelow(context, -1));

        // Visual look card with top-right live sample thumbnail + PositionPad for Banner look (S126i, S126j)
        LinearLayout lookCard = widgets.choice("Alert look", "How the camera alert appears on screen and HUD",
                SettingsCodec.CAM_LOOK, Widgets.longs(Theme.CAM_LOOK_IDS), Theme.CAM_LOOK_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().look;
                    }
                }, false);
        attachLookSample(lookCard);
        left.addView(camRow(lookCard), Ui.cardBelow(context, -1));
        left.addView(camBannerRow(buildBannerPadCard()), Ui.cardBelow(context, -1));

        // Warning zone & margin
        left.addView(camRow(widgets.choice("Warning distance", "Auto warns 300 m ahead on expressways (80+ km/h) and 150 m on other roads",
                SettingsCodec.CAM_TRIGGER, Widgets.longs(Theme.CAM_TRIGGER_IDS), Theme.CAM_TRIGGER_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().trigger;
                    }
                }, false)), Ui.cardBelow(context, -1));
        left.addView(camRow(widgets.choice("Camera over-limit margin", "How far over the posted limit triggers the camera warning",
                SettingsCodec.CAM_MARGIN, Widgets.longs(Theme.CAM_MARGIN_CHOICES), Theme.CAM_MARGIN_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().marginKmh;
                    }
                }, false)), Ui.cardBelow(context, -1));
        left.addView(camRow(widgets.toggle("Direction unknown: warn both ways",
                "Also warn when a camera's travel direction is not recorded",
                SettingsCodec.CAM_UNKNOWN, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().unknownBothWays ? 1 : 0;
                    }
                })), Ui.cardBelow(context, -1));

        // Right column: HUD, Chime, Spoken alerts, Quick actions, My cameras, Muted cameras, Dataset
        right.addView(camRow(widgets.toggle("Show on HUD", "Show the camera alert beside the HUD speed limit sign",
                SettingsCodec.CAM_HUD, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().hud ? 1 : 0;
                    }
                })), Ui.cardBelow(context, -1));
        right.addView(camHudRow(widgets.toggle("Distance on HUD", "Show the countdown distance beside the HUD camera icon",
                SettingsCodec.CAM_HUD_DIST, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().hudDist ? 1 : 0;
                    }
                })), Ui.cardBelow(context, -1));
        right.addView(camRow(widgets.toggle("Camera chime", "Plays immediately over the limit near a camera, skipping Minimum time over",
                SettingsCodec.CAM_CHIME, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().chime ? 1 : 0;
                    }
                })), Ui.cardBelow(context, -1));
        right.addView(camChimeRow(widgets.toggle("Chime under the limit", "Also chime once on approach even when at or below the speed limit",
                SettingsCodec.CAM_CHIME_ALWAYS, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().chimeAlways ? 1 : 0;
                    }
                })), Ui.cardBelow(context, -1));
        right.addView(camChimeRow(widgets.toggle("Repeat chime until clear",
                "Play again every " + (Theme.CAM_REPEAT_GAP_MS / Theme.MS_PER_S) + " seconds while still over the limit in the camera zone",
                SettingsCodec.CAM_REPEAT, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().repeatUntilClear ? 1 : 0;
                    }
                })), Ui.cardBelow(context, -1));
        right.addView(camChimeRow(widgets.slider("Camera chime volume", "Volume for speed-camera warning chimes",
                SettingsCodec.CAM_VOLUME, Theme.CAM_VOLUME_MIN, Theme.CAM_VOLUME_MAX, Theme.CAM_VOLUME_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().volume;
                    }
                }, Widgets.fixed(Theme.CAM_VOLUME_DEF), Widgets.withUnit(" %"))), Ui.cardBelow(context, -1));
        right.addView(camRow(widgets.toggle("Spoken alert",
                "Speak \"Speed camera, 300 metres\" via the head unit's text-to-speech engine (uses chime audio channel)",
                SettingsCodec.CAM_SPOKEN, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.camConfig().spoken ? 1 : 0;
                    }
                })), Ui.cardBelow(context, -1));

        // Actions card: Test camera alert, Mark camera here, Clear muted
        WrapRow actions = new WrapRow(context);
        testBtn = Ui.button(context, "Test camera alert", false, new Runnable() {
            @Override
            public void run() {
                toggleTest();
            }
        });
        actions.addView(testBtn);
        actions.addView(Ui.button(context, "Mark camera here", false, new Runnable() {
            @Override
            public void run() {
                markHere();
            }
        }));
        clearMutedBtn = Ui.button(context, "Clear muted", false, new Runnable() {
            @Override
            public void run() {
                clearMuted();
            }
        });
        actions.addView(clearMutedBtn);
        LinearLayout actionBox = Ui.column(context);
        actionBox.addView(actions);
        actionNote = Ui.text(context, "", false, true);
        actionNote.setVisibility(View.GONE);
        actionBox.addView(actionNote, Ui.below(context, -1));
        right.addView(camRow(widgets.wide("Quick actions",
                "Tip: double-tap the speed limit sign on the centre screen to mark a camera right away (even when tucked at the edge).",
                actionBox)), Ui.cardBelow(context, -1));

        // My cameras summary card with direct button to Map editor > Edits tab
        LinearLayout myWrap = Ui.column(context);
        myHeader = Ui.text(context, "", false, true);
        myWrap.addView(myHeader);
        WrapRow myActions = new WrapRow(context);
        myActions.addView(Ui.button(context, "Open map editor › Edits", false, new Runnable() {
            @Override
            public void run() {
                CorrectionsActivity.openEdits(context);
            }
        }));
        myWrap.addView(myActions, Ui.below(context, -1));
        right.addView(camRow(widgets.wide("My cameras", "View, add and edit speed cameras in Map editor › Edits", myWrap)), Ui.cardBelow(context, -1));

        // Muted cameras management list (S126l)
        LinearLayout mutedWrap = Ui.column(context);
        mutedHeader = Ui.text(context, "", false, true);
        mutedWrap.addView(mutedHeader);
        mutedListBox = Ui.column(context);
        mutedWrap.addView(mutedListBox, Ui.below(context, -1));
        right.addView(camRow(widgets.wide("Muted cameras", "Cameras muted from the rail — tap Unmute to restore alerts", mutedWrap)), Ui.cardBelow(context, -1));

        // Dataset sources, staleness notice and open-data credit (S126b item 7)
        LinearLayout creditBox = Ui.column(context);
        sourcesText = Ui.text(context, "", false, true);
        Ui.say(sourcesText, CameraData.sourcesLine(context));
        creditBox.addView(sourcesText);
        creditBox.addView(Ui.text(context, AboutCredits.SHORT, false, true),
                Ui.below(context, -1));
        right.addView(widgets.wide("Camera dataset", "", creditBox), Ui.cardBelow(context, -1));

        cols.addView(left, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f));
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f);
        rightLp.leftMargin = Ui.dp(context, Theme.COLUMN_GUTTER_DP);
        cols.addView(right, rightLp);
        host.add(cols);

        widgets.watch(new Runnable() {
            @Override
            public void run() {
                refresh();
            }
        });
        refresh();
    }

    private <V extends View> V camRow(V view) {
        return widgets.dependent(view, new Dependents.Rule() {
            @Override
            public boolean applies() {
                return prefs.camOn();
            }
        });
    }

    private <V extends View> V camBannerRow(V view) {
        return widgets.dependent(view, new Dependents.Rule() {
            @Override
            public boolean applies() {
                CameraEngine.Config c = prefs.camConfig();
                return c.on && c.look == Theme.CAM_LOOK_BANNER;
            }
        });
    }

    private <V extends View> V camHudRow(V view) {
        return widgets.dependent(view, new Dependents.Rule() {
            @Override
            public boolean applies() {
                CameraEngine.Config c = prefs.camConfig();
                return c.on && c.hud;
            }
        });
    }

    private <V extends View> V camChimeRow(V view) {
        return widgets.dependent(view, new Dependents.Rule() {
            @Override
            public boolean applies() {
                CameraEngine.Config c = prefs.camConfig();
                return c.on && c.chime;
            }
        });
    }

    private void toggleTest() {
        if (testing) {
            endTest();
            return;
        }
        testing = true;
        CameraEngine.Config cfg = prefs.camConfig();
        CameraState sample = CameraEngine.previewState(cfg);
        DriveService.setCamPreview(sample);
        if (cfg.chime) {
            player.previewAt(cfg.volume);
        }
        final String baseMsg = "Showing " + Theme.CAM_LOOK_NAMES[cfg.look] + " (" + Theme.CAM_PREVIEW_DIST_M + " m) on screen and HUD";
        if (cfg.spoken) {
            if (speaker == null) {
                speaker = new CameraSpeaker(context);
            }
            speaker.onStatus(new Runnable() {
                @Override
                public void run() {
                    Anim.after(Theme.Timing.BUTTON_PRESS, new Runnable() {
                        @Override
                        public void run() {
                            if (testing && !CameraSpeaker.status().isEmpty()) {
                                setNote(baseMsg + " · " + CameraSpeaker.status());
                            }
                        }
                    });
                }
            });
            speaker.speak(sample.spokenPhrase(), prefs.settings().chimeChannel);
        }
        Anim.cancel(stopTest);
        Anim.after(Theme.Timing.CAM_PREVIEW, stopTest);
        String msg = baseMsg;
        if (cfg.spoken && !CameraSpeaker.status().isEmpty()) {
            msg += " · " + CameraSpeaker.status();
        }
        setNote(msg);
        refresh();
    }

    private void markHere() {
        String msg = DriveService.markCameraNow();
        if (msg == null) {
            setNote("Waiting for a live GPS fix (or " + Theme.CAM_USER_MAX + " camera limit reached)");
        } else {
            setNote(msg);
        }
        refresh();
    }

    private void clearMuted() {
        prefs.setCamMuted(new HashSet<Long>());
        setNote("Cleared all muted cameras");
        refresh();
    }

    private void setNote(String text) {
        if (actionNote == null) {
            return;
        }
        if (text == null || text.isEmpty()) {
            actionNote.setVisibility(View.GONE);
        } else {
            actionNote.setText(text);
            actionNote.setVisibility(View.VISIBLE);
        }
    }

    void refresh() {
        watch.open();
        List<CameraStore.UserCamera> users = prefs.camUsers();
        Set<Long> muted = prefs.camMuted();
        if (statusLine != null) {
            statusLine.setText(CameraData.statusLine(context, users.size(), muted.size()));
        }
        if (sourcesText != null) {
            Ui.say(sourcesText, CameraData.sourcesLine(context));
        }
        if (testBtn != null) {
            testBtn.setText(testing ? "Stop test" : "Test camera alert");
            Ui.mark(context, testBtn, testing);
        }
        if (clearMutedBtn != null) {
            clearMutedBtn.setText(muted.isEmpty() ? "Clear muted" : "Clear muted (" + muted.size() + ")");
            clearMutedBtn.setEnabled(!muted.isEmpty());
            clearMutedBtn.setAlpha(muted.isEmpty() ? Theme.DISABLED_ALPHA : 1f);
        }
        if (testing) {
            CameraEngine.Config cfg = prefs.camConfig();
            if (!cfg.on) {
                endTest();
            } else {
                // Live-update preview as user switches look or drags Banner sliders
                DriveService.setCamPreview(CameraEngine.previewState(cfg));
            }
        }
        if (lookSample != null) {
            lookSample.invalidate();
        }
        if (bannerPad != null) {
            bannerPad.refresh();
        }
        if (myHeader != null) {
            myHeader.setText(users.isEmpty()
                    ? "No saved camera edits yet (0 / " + Theme.CAM_USER_MAX + "). Add cameras on the map editor or double-tap the speed limit sign while driving."
                    : users.size() + " / " + Theme.CAM_USER_MAX + " saved camera " + (users.size() == 1 ? "edit" : "edits")
                            + " · Manage locations, types, and travel directions in Map editor › Edits.");
        }
        rebuildMutedList(users, muted);
    }

    /** Places a compact live sample of the selected Alert look on the top-right corner of the Alert look card. */
    private void attachLookSample(LinearLayout card) {
        if (card.getChildCount() < 2) {
            return;
        }
        View titleView = card.getChildAt(0);
        View subView = card.getChildAt(1);
        card.removeView(subView);
        card.removeView(titleView);
        LinearLayout textCol = Ui.column(context);
        textCol.addView(titleView);
        textCol.addView(subView);
        LinearLayout top = Ui.row(context);
        top.addView(textCol, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
        lookSample = buildLookSampleView();
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(Ui.dp(context, Theme.CAM_SAMPLE_W_DP), Ui.dp(context, Theme.CAM_SAMPLE_H_DP));
        at.leftMargin = Ui.dp(context, Theme.TARGET_GAP_DP);
        top.addView(lookSample, at);
        card.addView(top, 0);
    }

    private View buildLookSampleView() {
        final float density = context.getResources().getDisplayMetrics().density;
        final CameraBadgeDraw draw = new CameraBadgeDraw(false);
        final float[] dummyRect = new float[4];
        final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint signFace = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint signRing = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint signNum = new Paint(Paint.ANTI_ALIAS_FLAG);
        signRing.setStyle(Paint.Style.STROKE);
        signNum.setTextAlign(Paint.Align.CENTER);
        return new View(context) {
            @Override
            protected void onDraw(Canvas c) {
                int w = getWidth();
                int h = getHeight();
                if (w <= 0 || h <= 0) {
                    return;
                }
                bgPaint.setColor(Theme.pageBg);
                c.drawRoundRect(0, 0, w, h, Ui.dp(context, Theme.GAP_DP), Ui.dp(context, Theme.GAP_DP), bgPaint);
                CameraEngine.Config cfg = prefs.camConfig();
                CameraState sample = CameraEngine.previewState(cfg);
                float signBox = Math.min(w, h) * Theme.CAM_MOBILE_LEG_TOP;
                float cx = w / 2f;
                float cy = h / 2f;
                float r = signBox * Theme.RING_OUTER / 2f;
                signFace.setColor(Theme.signFace);
                c.drawCircle(cx, cy, r, signFace);
                signRing.setColor(Theme.signRed);
                signRing.setStrokeWidth(Math.max(Theme.CAM_BADGE_BORDER_DP * density, signBox * Theme.RING_WIDTH / Theme.HALF_DIV));
                c.drawCircle(cx, cy, r, signRing);
                signNum.setColor(Theme.signInk);
                signNum.setTextSize(signBox * Theme.NUMBER_SIZE / Theme.HALF_DIV);
                c.drawText("70", cx, cy - (signNum.ascent() + signNum.descent()) / 2f, signNum);
                draw.drawScreen(c, sample, cx, cy, signBox, density, Theme.RAIL_SCALES[0], dummyRect);
            }
        };
    }

    /** Banner position card using the exact same PositionPad control as all other HUD elements. */
    private LinearLayout buildBannerPadCard() {
        PadSides sides = new PadSides(new PositionPad.Source() {
            @Override
            public PositionTarget get() {
                return bannerTarget(true);
            }
        }, new PositionPad.Source() {
            @Override
            public PositionTarget get() {
                return bannerTarget(false);
            }
        }, true, "");
        bannerPad = new PositionPad(context, widgets, sides.source(), new PositionPad.Listener() {
            @Override
            public void changed() {
                if (testing) {
                    DriveService.setCamPreview(CameraEngine.previewState(prefs.camConfig()));
                }
            }

            @Override
            public void entry(PositionTarget target) {
            }
        }, false);
        bannerPad.sides(sides, new Runnable() {
            @Override
            public void run() {
                bannerPad.refresh();
            }
        });
        return widgets.wide("Banner position", "Where the speed-camera banner sits on HUD or Screen (in percent across and down).", bannerPad.view());
    }

    private PositionTarget bannerTarget(final boolean hud) {
        final String keyX = hud ? SettingsCodec.CAM_HUD_BANNER_X : SettingsCodec.CAM_BANNER_X;
        final String keyY = hud ? SettingsCodec.CAM_HUD_BANNER_Y : SettingsCodec.CAM_BANNER_Y;
        final int defX = hud ? Theme.CAM_HUD_BANNER_X_DEF : Theme.CAM_BANNER_X_DEF;
        final int defY = hud ? Theme.CAM_HUD_BANNER_Y_DEF : Theme.CAM_BANNER_Y_DEF;
        final CameraEngine.Config c = prefs.camConfig();
        final int curX = hud ? c.hudBannerX : c.bannerX;
        final int curY = hud ? c.hudBannerY : c.bannerY;
        return new PositionTarget() {
            @Override
            public Object owner() {
                return hud ? SettingsCodec.CAM_HUD_BANNER_X : SettingsCodec.CAM_BANNER_X;
            }

            @Override
            public String label() {
                return hud ? "HUD camera banner" : "Screen camera banner";
            }

            @Override
            public String name() {
                return hud ? "HUD banner" : "Screen banner";
            }

            @Override
            public String[] keys() {
                return new String[] {keyX, keyY};
            }

            @Override
            public int[] at() {
                return new int[] {curX, curY};
            }

            @Override
            public int[] span() {
                return new int[] {0, Theme.PERCENT, 0, Theme.PERCENT};
            }

            @Override
            public boolean locked(boolean across) {
                return false;
            }

            @Override
            public boolean takes(int across, int down) {
                return across >= 0 && across <= Theme.PERCENT && down >= 0 && down <= Theme.PERCENT;
            }

            @Override
            public void put(int across, int down) {
                int x = Math.max(0, Math.min(Theme.PERCENT, across));
                int y = Math.max(0, Math.min(Theme.PERCENT, down));
                prefs.putNumber(keyX, x);
                prefs.putNumber(keyY, y);
            }

            @Override
            public void stage(int across, int down) {
                Map<String, Object> w = new HashMap<>();
                w.put(keyX, Math.max(0, Math.min(Theme.PERCENT, across)));
                w.put(keyY, Math.max(0, Math.min(Theme.PERCENT, down)));
                prefs.stageHud(w);
            }

            @Override
            public void commit() {
                prefs.commitDrag();
            }

            @Override
            public String text(boolean across) {
                return (across ? curX : Theme.PERCENT - curY) + " %";
            }

            @Override
            public String homeText(boolean across) {
                return (across ? defX : Theme.PERCENT - defY) + " %";
            }

            @Override
            public int glyph() {
                return GLYPH_BAR;
            }

            @Override
            public Map<String, Object> resetWrites() {
                if (curX == defX && curY == defY) {
                    return Collections.emptyMap();
                }
                Map<String, Object> m = new HashMap<>();
                m.put(keyX, null);
                m.put(keyY, null);
                return m;
            }

            @Override
            public int[] home() {
                return new int[] {defX, defY};
            }

            @Override
            public void write(Map<String, Object> writes) {
                prefs.restore(writes);
            }
        };
    }

    private void rebuildMutedList(List<CameraStore.UserCamera> users, Set<Long> muted) {
        if (mutedListBox == null || mutedHeader == null) {
            return;
        }
        String sig = CameraStore.formatMuted(muted) + "|" + users.size();
        if (sig.equals(lastMutedSig)) {
            return;
        }
        lastMutedSig = sig;
        mutedListBox.removeAllViews();
        if (muted.isEmpty()) {
            mutedHeader.setText("No muted cameras. Tap the camera badge on screen while approaching a camera to mute it.");
            return;
        }
        mutedHeader.setText(muted.size() + " muted");
        List<Long> sorted = new ArrayList<>(muted);
        Collections.sort(sorted);
        for (final Long id : sorted) {
            String desc = CameraData.describeCamera(context, id, users);
            LinearLayout row = Ui.row(context);
            TextView tv = Ui.text(context, desc, false, false);
            row.addView(tv, Ui.weighted(context, 1, false));
            row.addView(Ui.button(context, "Unmute", false, new Runnable() {
                @Override
                public void run() {
                    Set<Long> next = prefs.camMuted();
                    if (next.remove(id)) {
                        prefs.setCamMuted(next);
                        setNote("Unmuted " + desc);
                        refresh();
                    }
                }
            }), Ui.wrap(context, true));
            mutedListBox.addView(row, Ui.below(context, -1));
        }
    }

    void endTest() {
        Anim.cancel(stopTest);
        if (speaker != null) {
            speaker.stop();
        }
        if (!testing) {
            return;
        }
        testing = false;
        DriveService.setCamPreview(null);
        if (testBtn != null) {
            testBtn.setText("Test camera alert");
            Ui.mark(context, testBtn, false);
        }
    }

    void hide() {
        endTest();
    }

    void stop() {
        watch.close();
        endTest();
        if (speaker != null) {
            speaker.release();
            speaker = null;
        }
    }
}
