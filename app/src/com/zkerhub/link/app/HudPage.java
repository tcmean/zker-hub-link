package com.zkerhub.link.app;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The two HUD pages of Settings: Speed limit's (the sign's own settings) and Display's (the visible area and the line of what is on the HUD now),
 * which settings-structure SS2 made out of the one HUD page (DECISIONS S12, S23, S53, S54, moved out of the Speed Limit screen by S64, reshaped
 * by S83, S154). Speed limit's page: the switch, the four sign places (Left, Beside gear, Right of gear, Bottom right), the Position card (the common position control, {@link PositionPad}: four
 * arrows that repeat while held, the Left / right and Up / down sliders and Reset position, which leaves the size; fine-position F1, F2) above the presets, and the size slider with its detents (S173, UI step 4). Every change is clamped and
 * stored at once; a slider or an arrow clears a chosen place first. While a drive runs, the drive's own HUD window shows the change
 * live; otherwise a preview window with a sample limit is open for as long as this page is on screen (S54 item 3: never two
 * windows). No Park lock any more (S64).
 */
final class HudPage {
    private static final String[] KEYS = SettingsCodec.HUD_PLACE_KEYS;

    private final Context context;
    private final AppPrefs prefs;
    private final Widgets widgets;
    private PositionPad pad;
    private final Runnable layoutPage;
    private final HudWindow preview;
    private TextView note;
    private final List<TextView> placeButtons = new ArrayList<>();
    private TextView tooLarge;
    private int hx;
    private int hy;
    private int hs;
    private boolean shown;
    private final HudBorder border = new HudBorder();
    private final Runnable freed = new Runnable() {
        @Override
        public void run() {
            takeOver();
        }
    };

    HudPage(Context context, AppPrefs prefs, Widgets widgets, Runnable layoutPage) {
        this.context = context;
        this.prefs = prefs;
        this.widgets = widgets;
        this.layoutPage = layoutPage;
        this.preview = new HudWindow(context, true);
    }

    /** The rows of one HUD page: Speed limit's ({@code SettingsPages.SPEED_HUD}) or Display's ({@code SettingsPages.DISPLAY_HUD}). */
    LinearLayout build(int which) {
        hx = prefs.hudX();
        hy = prefs.hudY();
        hs = prefs.hudSize();
        pad = null;
        placeButtons.clear();
        tooLarge = null;
        final LinearLayout page = Ui.column(context);
        if (which == SettingsPages.DISPLAY_HUD) {
            displayRows(page);
        } else {
            signRows(page);
            // Hide and fade rows of the sign's rest (sign-fade SF4), after Opacity, the page's last card; the HUD page has no sample (P6)
            SignRestRows.add(widgets, prefs, true, null, new SignRestRows.Sink() {
                @Override
                public void row(View row, boolean joined) {
                    page.addView(row, Ui.cardBelow(context, -1));
                }
            });
        }
        show();
        return page;
    }

    /** Display > HUD: what is on the HUD now, and the visible area (SS2); the three links of the proposal are dropped (Q11). */
    private void displayRows(LinearLayout page) {
        final TextView now = Ui.text(context, "", false, true);
        page.addView(now, Ui.below(context, Theme.WINDOW_WRAP));
        widgets.watch(new Runnable() {
            @Override
            public void run() {
                now.setText(NowLines.hud(prefs.hudOn(), prefs.hudSignals(), prefs.powerLook().hudOn, HudModes.shared().shown().label));
                HudWindow.guideFull(prefs.hudAreaFull());
            }
        });
        note = Ui.quiet(context);
        page.addView(note, Ui.below(context, Theme.WINDOW_WRAP));
        page.addView(areaCard(), Ui.cardBelow(context, -1));
    }

    /** Screen check controls and instructions on Display > HUD (moved here so the homepage HUD card stays compact). */
    LinearLayout screenCheckCard() {
        LinearLayout box = Ui.column(context);
        final TextView[] modeBtn = new TextView[1];
        final TextView[] hideBtn = new TextView[1];
        final TextView stopText = Ui.text(context, Theme.CHECK_STOPPED_NOTE, false, true);
        final TextView helpText = Ui.text(context, Theme.CAR_GFX_INSTRUCTION, false, true);
        final Runnable sync = new Runnable() {
            @Override
            public void run() {
                ScreenCheck check = ScreenCheck.get(context);
                int mode = check.mode();
                modeBtn[0].setText("Screen check: " + Theme.SCREEN_CHECK_MODES[mode]);
                Ui.mark(context, modeBtn[0], mode != ScreenCheck.OFF);
                boolean car = ScreenCheck.isCar(mode);
                hideBtn[0].setVisibility(car ? View.VISIBLE : View.GONE);
                helpText.setVisibility(car ? View.VISIBLE : View.GONE);
                if (car) {
                    hideBtn[0].setText(check.isHidden() ? "Show" : "Hide");
                }
                stopText.setVisibility(check.stoppedByMotion() ? View.VISIBLE : View.GONE);
            }
        };
        ChoiceRow row = new ChoiceRow(context);
        modeBtn[0] = Ui.button(context, "", false, new Runnable() {
            @Override
            public void run() {
                ScreenCheck check = ScreenCheck.get(context);
                if (!check.set(check.nextMode())) {
                    if (note != null) {
                        note.setText("No HUD display found");
                    }
                }
                sync.run();
            }
        });
        hideBtn[0] = Ui.button(context, "Hide", false, new Runnable() {
            @Override
            public void run() {
                ScreenCheck check = ScreenCheck.get(context);
                check.setHidden(!check.isHidden());
                sync.run();
            }
        });
        row.addView(modeBtn[0]);
        row.addView(hideBtn[0]);
        box.addView(row);
        box.addView(stopText, Ui.below(context, -1));
        box.addView(helpText, Ui.below(context, -1));
        sync.run();
        return widgets.wide("Screen check", "Test the HUD display alignment and check car graphics while parked.", box);
    }

    /**
     * Speed limit > HUD: the sign's switch, its place presets, position and size. They show whether the sign is on or off: the nudge bar looks the same
     * either way (S173 J4, C6) and the page's preview shows the sign, so a place can be set before the switch is turned on; they are not dependent rows (SS4).
     */
    private void signRows(LinearLayout page) {
        page.addView(widgets.toggle("HUD sign", "Show the speed limit on the HUD", SettingsCodec.HUD_ON, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.hudOn() ? 1 : 0;
            }
        }), Ui.cardBelow(context, -1));
        note = Ui.quiet(context);
        page.addView(note, Ui.below(context, Theme.WINDOW_WRAP));

        ChoiceRow places = new ChoiceRow(context);
        for (int i = 0; i < HudPlaces.CHOICE_NAMES.length; i++) {
            final int choice = i + 1;
            TextView button = Ui.button(context, HudPlaces.CHOICE_NAMES[i], false, new Runnable() {
                @Override
                public void run() {
                    place(choice);
                }
            });
            placeButtons.add(button);
            places.addView(button);
        }
        tooLarge = Ui.quiet(context);
        LinearLayout presetsBody = Ui.column(context);
        presetsBody.addView(places, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        presetsBody.addView(tooLarge, Ui.below(context, Theme.WINDOW_WRAP));
        LinearLayout positionRow = new LinearLayout(context);
        positionRow.addView(positionCard(), new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f));
        LinearLayout.LayoutParams presetsAt = new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f);
        presetsAt.leftMargin = Ui.dp(context, Theme.POS_COL_GAP_DP);
        positionRow.addView(widgets.custom("Position presets", "", presetsBody), presetsAt);
        page.addView(positionRow, Ui.cardBelow(context, -1));
        placeInfo();

        page.addView(widgets.sliderOf("Size", "Its warning effects grow with it.", Theme.HUD_SIZE_MIN, Theme.HUD_SIZE_MAX, Theme.HUD_STEP_PCT,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.hudSize();
                    }
                }, KEYS, new Widgets.Apply() {
                    @Override
                    public void to(long value) {
                        hs = (int) value;
                        changed();
                    }
                }, Widgets.fixed(Theme.HUD_DEFAULT_SIZE), Widgets.withUnit(" %"), Widgets.longs(Theme.HUD_SIZE_PRESETS)), Ui.cardBelow(context, -1));
        page.addView(widgets.slider("Opacity", "How see-through the whole sign is on the HUD: ring, number, glow, border and edge", SettingsCodec.SIGN_OP_HUD, Theme.ITEM_OPACITY_MIN, Theme.ITEM_OPACITY_MAX, Theme.ITEM_OPACITY_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return SettingsCodec.itemOpacity(prefs.hudStored(), SettingsCodec.SIGN_OP_HUD);
                    }
                }, Widgets.fixed(Theme.ITEM_OPACITY_DEFAULT), Widgets.withUnit(" %")), Ui.cardBelow(context, -1));
        page.addView(widgets.choice("Sign face", "White background with black text inside the ring on the HUD",
                SettingsCodec.HUD_SIGN_WHITE, new long[] {0, 1},
                new String[] {"Black", "White"}, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.hudSignWhite() ? 1 : 0;
                    }
                }, true), Ui.cardBelow(context, -1));
        widgets.watch(new Runnable() {
            @Override
            public void run() {
                SignRenderer.setHudWhiteFace(prefs.hudSignWhite());
                if (preview.isOpen()) {
                    previewArrows();
                }
            }
        });
    }

    /**
     * The "HUD visible area" card (S103): four sliders, Left, Right, Top and Bottom inset, and Reset area. The HUD shows the four
     * border lines while the card is on screen and for a short time after the last change.
     */
    private LinearLayout areaCard() {
        final LinearLayout card = Ui.column(context);
        ChoiceRow reset = new ChoiceRow(context);
        reset.addView(Ui.button(context, "Reset area", false, new Runnable() {
            @Override
            public void run() {
                widgets.changing("HUD visible area", SettingsCodec.HUD_INSETS);
                prefs.putNumber(SettingsCodec.HUD_INSET_LEFT, Theme.HUD_INSET_LEFT);
                prefs.putNumber(SettingsCodec.HUD_INSET_TOP, Theme.HUD_INSET_TOP);
                prefs.putNumber(SettingsCodec.HUD_INSET_RIGHT, Theme.HUD_INSET_RIGHT);
                prefs.putNumber(SettingsCodec.HUD_INSET_BOTTOM, Theme.HUD_INSET_BOTTOM);
                areaChanged();
            }
        }));
        card.addView(widgets.custom("HUD visible area", "Move each side until its line just shows on the HUD", reset),
                Ui.cardBelow(context, -1));
        String[] names = {"Left inset", "Right inset", "Top inset", "Bottom inset"};
        int[] sides = {0, 2, 1, 3};
        // One card of four sliders: they share the five columns of S121
        Widgets.Spec[] specs = new Widgets.Spec[names.length];
        for (int i = 0; i < names.length; i++) {
            final int side = sides[i];
            specs[i] = new Widgets.Spec(names[i], Theme.HUD_INSET_MIN, Theme.HUD_INSET_MAX, Theme.HUD_INSET_STEP, new Widgets.Value() {
                @Override
                public long get() {
                    return prefs.hudInset(side);
                }
            }, SettingsCodec.HUD_INSETS, new Widgets.Apply() {
                @Override
                public void to(long value) {
                    prefs.setHudInset(side, (int) value);
                    areaChanged();
                }
            }, Widgets.fixed(new int[] {Theme.HUD_INSET_LEFT, Theme.HUD_INSET_TOP, Theme.HUD_INSET_RIGHT, Theme.HUD_INSET_BOTTOM}[side]), Widgets.withUnit(" px"));
        }
        card.addView(widgets.sliderCard("Visible area", "", specs), Ui.cardBelow(context, -1));
        card.addView(widgets.toggle("Full yellow box", "Show all four border lines instead of corners only", SettingsCodec.HUD_AREA_FULL, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.hudAreaFull() ? 1 : 0;
            }
        }), Ui.cardBelow(context, -1));
        return card;
    }

    /** An inset changed: the preview and the drive's HUD window take the new area in this frame, and the first change brings the border lines up (HF1). */
    private void areaChanged() {
        widgets.refreshAll();
        placeInfo();
        preview.area(prefs.hudArea(), prefs.hudInsets());
        HudWindow.adjust(prefs.hudArea(), prefs.hudInsets());
        if (border.changed()) {
            syncBorder();
        }
    }

    /** The Position card: the common position control on the sign in the HUD mode shown now, live on the HUD, with the button to the Layout page (fine-position F1, F2, F12). */
    private LinearLayout positionCard() {
        HudPosition card = new HudPosition(context, prefs, widgets, new HudPosition.Item() {
            @Override
            public int get() {
                return PositionTargets.ITEM_SIGN;
            }
        }, false, null, new Runnable() {
            @Override
            public void run() {
                shown();
            }
        }, layoutPage, new PositionPad.Source() {
            @Override
            public PositionTarget get() {
                return new PositionTargets.Rail(PositionTargets.store(prefs), PositionTargets.roomOf(context));
            }
        }, false, "");
        pad = card.control();
        LinearLayout wide = widgets.wide("Position", "In HUD pixels from the visible area's edges.", card.body(null), card.title());
        pad.subtitle(Widgets.subOf(wide), "In HUD pixels from the visible area's edges.", "Where the sign and its rail rest, in pixels of the free area.");
        return wide;
    }

    /** The sign moved by the control: the numbers are read again, the place info and the preview show it. */
    private void shown() {
        hx = prefs.hudX();
        hy = prefs.hudY();
        placeInfo();
        if (preview.isOpen()) {
            placePreview();
        }
    }

    /** A button chose a place: it is stored as the choice, and every mode works its own place out from it (S154c P2). */
    private void place(int choice) {
        widgets.changing("HUD position and size", KEYS);
        prefs.writeHud(HudPlaces.choose(choice));
        hx = prefs.hudX();
        hy = prefs.hudY();
        widgets.refreshAll();
        placeInfo();
        if (preview.isOpen()) {
            placePreview();
        }
    }

    /** Marks the chosen place and clears the old too-large note: nothing blocks a place now (L11). */
    private void placeInfo() {
        if (tooLarge == null) {
            return;
        }
        Map<String, ?> m = prefs.hudStored();
        int choice = HudPlaces.choice(m);
        for (int i = 0; i < placeButtons.size(); i++) {
            Ui.mark(context, placeButtons.get(i), choice == i + 1);
        }
        // Nothing blocks a place any more (L11): the note never shows
        Ui.say(tooLarge, "");
    }

    /** The place or size changed: keep the Undo snapshot, then clamp, store, show the numbers and move the preview. */
    private void changed() {
        hx = prefs.hudX();
        hy = prefs.hudY();
        widgets.changing("HUD position and size", KEYS);
        apply();
    }

    /** Clamps and stores the place and size, shows the numbers and moves the preview; the Undo entry is kept by the caller. */
    private void apply() {
        hx = HudLayout.clampX(hx);
        hy = HudLayout.clampY(hy);
        hs = HudLayout.clampSize(hs);
        prefs.setHud(hx, hy, hs);
        widgets.refreshAll();
        placeInfo();
        if (preview.isOpen()) {
            placePreview();
        }
    }

    /** The preview shows the place of the mode shown exactly as it is stored in pixels, not the rounded percentage the sliders show (S129d). */
    private void placePreview() {
        int[] b = prefs.hudBox(HudModes.shared().shown());
        previewArrows();
        preview.placeAt(b[0], b[1], prefs.hudSize(), HudModes.Move.NONE);
    }

    private void openPreview() {
        // The Preview's own window holds the HUD for its run; the page window comes back when it ends (S144c)
        if (HudWindow.previewing()) {
            return;
        }
        int[] b = prefs.hudBox(HudModes.shared().shown());
        previewArrows();
        preview.openAt(b[0], b[1], prefs.hudSize());
    }

    /** The preview draws the turn-signal arrows lit, with no poll, while the switch is on (hud-signals D5 C2). */
    private void previewArrows() {
        int[][] arrows = prefs.hudArrows(HudModes.shared().shown());
        preview.arrows(prefs.hudSignals(), arrows[0], arrows[1]);
        preview.looks(prefs.signalSpec(HudModes.shared().shown()));
        preview.sampleOpacity(prefs.signOpacity(true));
    }

    /** Reads the stored place again, after an Undo or a Reset elsewhere. */
    void refresh() {
        hx = prefs.hudX();
        hy = prefs.hudY();
        hs = prefs.hudSize();
        preview.area(prefs.hudArea(), prefs.hudInsets());
        HudWindow.adjust(prefs.hudArea(), prefs.hudInsets());
        if (tooLarge != null) {
            placeInfo();
        }
        if (preview.isOpen()) {
            placePreview();
        }
        syncPreview();
    }

    /** The page is on screen: the preview shows when no drive owns the HUD; the border waits for a change of the area (HF1). */
    void show() {
        shown = true;
        border.open();
        HudWindow.onFreed(freed);
        syncBorder();
    }

    /** Another page was opened: the border and the preview go in this same call (HF1). */
    void hide() {
        stop();
    }

    /** The guided setup takes the screen over from the page: the same as another page opening. */
    void another() {
        hide();
    }

    /** The page or Settings is left: the border and the preview go at once (S117a row 7). */
    void stop() {
        shown = false;
        if (pad != null) {
            pad.release();
        }
        border.stop();
        HudWindow.onFreed(null);
        syncBorder();
    }

    /** The drive's HUD window went (sleep or Exit): the preview opens again if the page is still shown (S117a row 11). */
    private void takeOver() {
        if (shown && !preview.isOpen()) {
            preview.area(prefs.hudArea(), prefs.hudInsets());
            openPreview();
        }
    }

    /** The border state reaches the open window, the drive's or the preview, and the preview opens or closes to match. */
    private void syncBorder() {
        HudWindow.guideFull(prefs.hudAreaFull());
        HudWindow.border(border.wanted());
        syncPreview();
    }

    private void syncPreview() {
        boolean wanted = shown && !DriveService.running();
        if (wanted && !preview.isOpen()) {
            preview.area(prefs.hudArea(), prefs.hudInsets());
            openPreview();
        } else if (!wanted) {
            preview.close();
        }
        if (!shown || note == null) {
            return;
        }
        if (DriveService.running()) {
            Ui.say(note, "The change shows on the HUD now.");
        } else if (!android.provider.Settings.canDrawOverlays(context)) {
            Ui.say(note, "The preview needs \"Display over other apps\": open the Speed Limit screen once to turn it on.");
        } else {
            Ui.say(note, preview.found() ? "" : "No HUD display found.");
        }
    }
}
