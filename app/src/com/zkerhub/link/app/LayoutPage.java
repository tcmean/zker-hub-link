package com.zkerhub.link.app;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The Layout page of Settings (DECISIONS S129 to S129f, S131): the HUD only, as one to-scale canvas. Touch the sign and drag it, or
 * touch near a side of the visible area and drag that side; no handle. Beside it the common position control (fine-position F1, F2, {@link PositionPad}) nudges the item
 * chosen by the Moves chips or by a touch on the canvas, which reverses S129's "no sliders, no arrow pad". Above the canvas, Standard,
 * Dynamic and Navigation give each HUD mode its own sign place; choosing one only changes what is shown and edited, and the canvas
 * draws that mode's car graphics (S157, S157a). The four sign places (S154) set one choice that each mode works out from its own car
 * graphics. Reset layout, at the end of the line above the canvas, puts the area and the open mode's sign, arrows and power bar back (R84). It works parked or driving, like every setting (S64, no Park lock); the real HUD follows
 * the finger, through the drive's own window while a drive runs and a preview window otherwise, and shows the mode being edited
 * for as long as the page is open (S129e 2). Leaving the page returns the HUD to the car's mode with one glide, and the border
 * lines go in the same call (HF1). While the page is open the car's Dynamic switch is read, so that return is right.
 */
final class LayoutPage {
    private final Context context;
    private final AppPrefs prefs;
    private final Widgets widgets;
    private final HudWindow preview;
    private final LayoutModel model;
    private final List<TextView> chips = new ArrayList<>();
    private final List<TextView> placeButtons = new ArrayList<>();
    private final List<TextView> moveChips = new ArrayList<>();
    /** The Position card's item name beside its title: "Position · Sign" (L11); for an arrow the title is "Position" alone and the match buttons stand there (R85). */
    private TextView positionTitle;
    private View positionDot;
    /** The "Dynamic view off" line inside the Standard chip: it takes the chip's ink as the chip is marked. */
    private TextView standardNote;
    private TextView undoAlign;
    private TextView otherModes;
    private TextView cruiseButton;
    /** The item the position control moves: one of PositionTargets.ITEM_ (not stored, no Undo entry). */
    private int chosen = PositionTargets.ITEM_SIGN;
    private PositionPad pad;
    private ChoiceRow matchRow;
    private TextView matchHeight;
    private TextView matchDistance;
    private LayoutCanvas canvas;
    private boolean shown;
    private boolean fed;
    private boolean navFed;
    private boolean shiftFed;
    private TextView statusLine;
    private TextView insetLine;
    private TextView note;
    private TextView roomNote;
    /** The note that the turn-signal look fell back to the arrow for this mode (D9, D12). */
    private TextView fallbackNote;
    private TextView shiftStyleLayoutChip;
    private TextView shiftStyleCarChip;
    private TextView shiftStyleNote;
    private final SwitchView[] shiftDynSwitches = new SwitchView[HudModes.ITEM_COUNT];
    private final SwitchView[] shiftNavSwitches = new SwitchView[HudModes.ITEM_COUNT];
    private final Runnable freed = new Runnable() {
        @Override
        public void run() {
            takeOver();
        }
    };
    private final HudStatus.Listener status = new HudStatus.Listener() {
        @Override
        public void onStatus() {
            showStatus();
        }
    };
    private final HudShift.Listener shiftHeard = new HudShift.Listener() {
        @Override
        public void onShift(String letter) {
            if (canvas != null) {
                canvas.shift(letter);
            }
        }
    };
    private final HudModes.Listener moved = new HudModes.Listener() {
        @Override
        public void onShown(HudModes.Move move) {
            follow(move);
        }
    };

    LayoutPage(Context context, final AppPrefs prefs, Widgets widgets) {
        this.context = context;
        this.prefs = prefs;
        this.widgets = widgets;
        this.preview = new HudWindow(context, true);
        this.model = new LayoutModel(new LayoutModel.Store() {
            @Override
            public Map<String, ?> read() {
                return prefs.hudStored();
            }

            @Override
            public void write(Map<String, Object> changes) {
                prefs.writeHud(changes);
            }

            @Override
            public void stage(Map<String, Object> changes) {
                prefs.stageHud(changes);
            }

            @Override
            public void commit() {
                prefs.commitDrag();
            }

            @Override
            public void cancel() {
                AppPrefs.cancelDrag();
            }
        }, HudModes.shared(), new Anim.Clock() {
            @Override
            public long now() {
                return Anim.now();
            }
        });
    }

    LinearLayout build() {
        chips.clear();
        placeButtons.clear();
        moveChips.clear();
        LinearLayout page = Ui.column(context);
        // The line above the canvas: the car's status, then the four insets and Reset layout at its right end (R84)
        statusLine = Ui.text(context, "", false, false);
        LinearLayout above = Ui.row(context);
        above.addView(statusLine, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f));
        insetLine = Ui.text(context, HudLayout.insetLine(HudPlaces.insets(prefs.hudStored())), false, true);
        above.addView(insetLine, Ui.wrap(context, true));
        above.addView(Ui.button(context, "Reset layout", false, new Runnable() {
            @Override
            public void run() {
                resetArea();
            }
        }), Ui.wrap(context, true));
        page.addView(above, new LinearLayout.LayoutParams(Theme.WINDOW_FILL, Theme.WINDOW_WRAP));
        // Top row: taller equal-height HUD mode buttons on the left beside the HUD layout preview + tools on the right
        int modeBtnH = Ui.dpk(context, Theme.LAYOUT_MODE_BTN_H_DP);
        LinearLayout modes = Ui.column(context);
        for (final HudMode mode : HudMode.values()) {
            TextView chip = Ui.button(context, mode.label, false, new Runnable() {
                @Override
                public void run() {
                    choose(mode);
                }
            });
            chip.setMinHeight(modeBtnH);
            chips.add(chip);
            LinearLayout.LayoutParams mp = mode == HudMode.STANDARD
                ? new LinearLayout.LayoutParams(Theme.WINDOW_FILL, modeBtnH)
                : Ui.below(context, Theme.WINDOW_FILL);
            mp.height = modeBtnH;
            if (mode == HudMode.STANDARD) {
                // The Standard chip carries the car's "Dynamic view off" HUD as a smaller second TextView inside it (L10a, L11b 4)
                FrameLayout holder = new FrameLayout(context);
                chip.setPadding(Ui.dpk(context, Theme.BUTTON_PAD_DP), 0, Ui.dpk(context, Theme.BUTTON_PAD_DP), Ui.dpk(context, Theme.LAYOUT_STANDARD_NOTE_DP));
                holder.addView(chip, new FrameLayout.LayoutParams(Theme.WINDOW_FILL, modeBtnH));
                standardNote = Ui.text(context, Theme.LAYOUT_STANDARD_NOTE, false, true);
                standardNote.setTextSize(Ui.spk(context, Theme.LAYOUT_STANDARD_NOTE_SP));
                standardNote.setPadding(0, 0, 0, Ui.dpk(context, Theme.LAYOUT_STANDARD_NOTE_PAD_DP));
                holder.addView(standardNote, new FrameLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP, Theme.LAYOUT_STANDARD_NOTE_GRAVITY));
                modes.addView(holder, mp);
            } else {
                modes.addView(chip, mp);
            }
        }
        canvas = new LayoutCanvas(context, model, new LayoutCanvas.Listener() {
            @Override
            public void begin() {
                // A canvas touch takes the control's hold, and choosing the item it took makes no entry (A1)
                pad.release();
                int item = PositionTargets.itemOf(model.dragging());
                if (item >= 0) {
                    chosen = item;
                    marks();
                    pad.refresh();
                }
                widgets.dragBegin(model.owner(), model.dragKeys());
            }

            @Override
            public void moved() {
                push();
                widgets.dragStep();
            }

            @Override
            public void lift(LayoutModel.Entry entry) {
                widgets.dragLift(entry == null ? "" : entry.label, entry != null);
                push();
            }
        });
        LinearLayout left = Ui.column(context);
        left.addView(canvas, new LinearLayout.LayoutParams(Theme.WINDOW_FILL, Theme.WINDOW_WRAP));
        // Compact tool column beside the HUD preview so the top row stays short and uses horizontal width
        LinearLayout tools = Ui.column(context);
        tools.addView(Ui.button(context, "Align all modes", false, new Runnable() {
            @Override
            public void run() {
                align();
            }
        }), new LinearLayout.LayoutParams(Theme.WINDOW_FILL, Theme.WINDOW_WRAP));
        undoAlign = Ui.button(context, "Undo align", false, new Runnable() {
            @Override
            public void run() {
                undoAligned();
            }
        });
        tools.addView(undoAlign, Ui.below(context, Theme.WINDOW_FILL));
        otherModes = Ui.button(context, "Show other modes", false, new Runnable() {
            @Override
            public void run() {
                model.ghosts(!model.ghosts());
                alignMarks();
                canvas.invalidate();
            }
        });
        tools.addView(otherModes, Ui.below(context, Theme.WINDOW_FILL));
        cruiseButton = Ui.button(context, "Show cruise circles", false, new Runnable() {
            @Override
            public void run() {
                model.cruise((model.cruise() + 1) % 3);
                alignMarks();
                canvas.invalidate();
            }
        });
        tools.addView(cruiseButton, Ui.below(context, Theme.WINDOW_FILL));
        LinearLayout topRow = new LinearLayout(context);
        topRow.addView(widgets.stacked("HUD mode", "", modes), new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP));
        LinearLayout.LayoutParams previewAt = new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f);
        previewAt.leftMargin = Ui.dp(context, Theme.POS_COL_GAP_DP);
        topRow.addView(left, previewAt);
        LinearLayout.LayoutParams toolsAt = new LinearLayout.LayoutParams(toolsWidth(tools), Theme.WINDOW_WRAP);
        toolsAt.leftMargin = Ui.dp(context, Theme.POS_COL_GAP_DP);
        topRow.addView(tools, toolsAt);
        page.addView(topRow, Ui.cardBelow(context, -1));

        // Below: the 2x2 Auto shift grid and the presets beside the Position card (R86, {@code LayoutStage})
        LinearLayout shiftBody = Ui.column(context);
        shiftStyleLayoutChip = Ui.button(context, "Saved layout", false, new Runnable() {
            @Override
            public void run() {
                prefs.putNumber(SettingsCodec.HUD_SHIFT_STYLE, HudModes.STYLE_LAYOUT);
                syncShifts();
            }
        });
        shiftStyleCarChip = Ui.button(context, "Follow car (left only)", false, new Runnable() {
            @Override
            public void run() {
                prefs.putNumber(SettingsCodec.HUD_SHIFT_STYLE, HudModes.STYLE_CAR);
                syncShifts();
            }
        });
        // Shift style stands at the right end of Auto shift's title row (R86)
        LinearLayout shiftTitle = Ui.row(context);
        shiftTitle.addView(Ui.text(context, "Auto shift", true, false), new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f));
        shiftTitle.addView(Ui.text(context, "Shift style", false, true), Ui.wrap(context, true));
        shiftTitle.addView(shiftStyleLayoutChip, Ui.wrap(context, true));
        shiftTitle.addView(shiftStyleCarChip, Ui.wrap(context, true));
        LinearLayout shiftCard = Ui.card(context);
        shiftCard.addView(shiftTitle, new LinearLayout.LayoutParams(Theme.WINDOW_FILL, Theme.WINDOW_WRAP));
        shiftCard.addView(shiftBody, Ui.below(context, Theme.WINDOW_FILL));
        shiftStyleNote = Ui.text(context, "", false, true);
        shiftBody.addView(shiftStyleNote, new LinearLayout.LayoutParams(Theme.WINDOW_FILL, Theme.WINDOW_WRAP));
        for (int rowIdx = 0; rowIdx < 2; rowIdx++) {
            LinearLayout gridRow = new LinearLayout(context);
            for (int colIdx = 0; colIdx < 2; colIdx++) {
                final int item = rowIdx * 2 + colIdx;
                SwitchView dynSw = new SwitchView(context);
                SwitchView navSw = new SwitchView(context);
                shiftDynSwitches[item] = dynSw;
                shiftNavSwitches[item] = navSw;
                LinearLayout cell = Ui.column(context);
                cell.addView(Ui.text(context, HudModes.ITEM_NAMES[item], true, false),
                        new LinearLayout.LayoutParams(Theme.WINDOW_FILL, Theme.WINDOW_WRAP));
                LinearLayout toggles = Ui.row(context);
                LinearLayout dynBtn = Ui.switchRow(context, "Dynamic", dynSw, new Runnable() {
                    @Override
                    public void run() {
                        prefs.putBool(SettingsCodec.HUD_SHIFT_DYN_KEYS[item], !prefs.hudShiftDynamic(item));
                        syncShifts();
                    }
                });
                LinearLayout navBtn = Ui.switchRow(context, "Nav", navSw, new Runnable() {
                    @Override
                    public void run() {
                        boolean next = !prefs.hudShiftNav(item);
                        prefs.putBool(SettingsCodec.HUD_SHIFT_NAV_KEYS[item], next);
                        syncShifts();
                        if (fed && next) {
                            HudModeFeed.real().poll();
                        }
                    }
                });
                LinearLayout.LayoutParams navParams = Ui.wrap(context, false);
                navParams.leftMargin = Ui.dpk(context, Theme.TARGET_GAP_DP);
                toggles.addView(dynBtn, Ui.wrap(context, false));
                toggles.addView(navBtn, navParams);
                cell.addView(toggles, Ui.below(context, Theme.WINDOW_FILL));
                LinearLayout.LayoutParams cellAt = new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1f);
                if (colIdx > 0) {
                    cellAt.leftMargin = Ui.dp(context, Theme.POS_COL_GAP_DP);
                }
                gridRow.addView(cell, cellAt);
            }
            shiftBody.addView(gridRow, Ui.below(context, Theme.WINDOW_FILL));
        }

        pad = new PositionPad(context, widgets, new PositionPad.Source() {
            @Override
            public PositionTarget get() {
                return PositionTargets.of(model.store(), model.mode(), item());
            }
        }, new PositionPad.Listener() {
            @Override
            public void changed() {
                model.sync();
                push();
                canvas.invalidate();
            }

            @Override
            public void entry(PositionTarget target) {
                model.record(target.label(), (HudMode) target.owner(), target.keys());
            }
        }, false);
        matchRow = new ChoiceRow(context);
        matchHeight = Ui.button(context, "Match height", false, new Runnable() {
            @Override
            public void run() {
                match(true);
            }
        });
        matchDistance = Ui.button(context, "Match distance", false, new Runnable() {
            @Override
            public void run() {
                match(false);
            }
        });
        matchRow.addView(matchHeight);
        matchRow.addView(matchDistance);
        // Compact vertical element-switcher column on the left of the Position pad (reduces card height, narrower Auto shift)
        int moveColW = Ui.dpk(context, Theme.LAYOUT_MOVE_COL_W_DP);
        int moveGap = Ui.dp(context, Theme.LAYOUT_MOVE_GAP_DP);
        int count = PositionTargets.ITEM_SPRINT + 1;
        // The buttons share the pad's height, each at least the touch size; a hidden one gives its share to the others
        int moveBtnH = moveButtonPx(pad.moduleHeight(), count, moveGap, Ui.dp(context, Theme.APP_TOUCH_DP));
        LinearLayout moves = Ui.column(context);
        for (int i = 0; i < count; i++) {
            final int item = i;
            TextView chip = Ui.button(context, "", false, new Runnable() {
                @Override
                public void run() {
                    pick(item);
                }
            });
            chip.setMinHeight(moveBtnH);
            chip.setPadding(Ui.dp(context, Theme.GAP_DP), 0, Ui.dp(context, Theme.GAP_DP), 0);
            moveChips.add(chip);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(Theme.WINDOW_FILL, 0, 1f);
            if (i > 0) {
                cp.topMargin = moveGap;
            }
            moves.addView(chip, cp);
        }
        LinearLayout body = new LinearLayout(context);
        body.addView(moves, new LinearLayout.LayoutParams(moveColW, Math.max(pad.moduleHeight(), count * moveBtnH + (count - 1) * moveGap)));
        LinearLayout.LayoutParams padAt = new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP);
        padAt.leftMargin = Ui.dp(context, Theme.POS_COL_GAP_DP);
        body.addView(pad.view(), padAt);
        positionTitle = Ui.text(context, "", true, false);
        LinearLayout moduleCard = widgets.wide("Position", "", body, positionTitle);
        titleRow(moduleCard);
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
        int cardW = pad.moduleWidth() + 2 * Ui.dpk(context, Theme.APP_CARD_PAD_DP) + moveColW + Ui.dp(context, Theme.POS_COL_GAP_DP);
        LayoutStage stage = new LayoutStage(context, cardW);
        stage.addView(shiftCard);
        stage.addView(widgets.custom("Position presets", "", places));
        stage.addView(moduleCard);
        page.addView(stage, Ui.cardBelow(context, -1));

        note = Ui.text(context, Ui.label(Theme.HUD_STATUS_NAV_OFF_NOTE), false, true);
        page.addView(note, Ui.below(context, Theme.WINDOW_WRAP));
        roomNote = Ui.text(context, Ui.label(Theme.POWER_NO_ROOM_NOTE), false, true);
        page.addView(roomNote, Ui.below(context, Theme.WINDOW_WRAP));
        fallbackNote = Ui.text(context, Ui.label(Theme.SIGNAL_NOTE_FALLBACK), false, true);
        page.addView(fallbackNote, Ui.below(context, Theme.WINDOW_WRAP));
        showStatus();
        showRoom();
        syncShifts();
        alignMarks();
        page.addView(widgets.note("Live on the HUD while your finger moves. Touch the sign to drag it, or touch near a side of the area to drag that side. "
                + "A side stops at the sign, and the sign stays where it is when a side moves. Grey outlines: the car's own graphics for the mode shown, approximate; "
                + "they never block a drop or dim anything."),
                Ui.below(context, Theme.WINDOW_WRAP));
        page.addView(widgets.note("Each mode keeps its own sign place, and 0 px is the sign's ring on the area's edge. Dynamic is read from the car; Navigation is not detected yet. "
                + "Align all modes copies the shown mode's sign, arrows and power bar or meter into the other two exactly as they are."),
                Ui.below(context, Theme.WINDOW_WRAP));
        widgets.onUndo(new Runnable() {
            @Override
            public void run() {
                afterUndo();
            }
        });
        model.open();
        marks();
        show();
        // A HUD page's "Adjust on the HUD Layout" names the item and the mode to open on (fine-position F12)
        int wanted = LayoutPick.takeItem();
        HudMode wantedMode = LayoutPick.takeMode();
        if (wantedMode != null) {
            model.choose(wantedMode);
        }
        if (wanted >= 0) {
            chosen = wanted;
        }
        marks();
        pad.refresh();
        push();
        canvas.invalidate();
        return page;
    }

    /** The tool column's width in pixels: its widest button's with the cruise button showing each of its labels, so the canvas beside it keeps one size (R86). */
    private int toolsWidth(LinearLayout tools) {
        int widest = 0;
        for (String choice : Theme.HUD_CRUISE_CHOICES) {
            cruiseButton.setText("Show cruise circles: " + choice);
            for (int i = 0; i < tools.getChildCount(); i++) {
                View button = tools.getChildAt(i);
                button.measure(View.MeasureSpec.makeMeasureSpec(0, Theme.MEASURE_UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, Theme.MEASURE_UNSPECIFIED));
                widest = Math.max(widest, button.getMeasuredWidth());
            }
        }
        return widest;
    }

    /** The Position card's title row: the two match buttons stand at its right end while an arrow is chosen (R83), and its height is a button's for every item. */
    private void titleRow(LinearLayout card) {
        View block = card.getChildAt(0);
        block.setLayoutParams(new LinearLayout.LayoutParams(Theme.WINDOW_FILL, Theme.WINDOW_WRAP));
        LinearLayout line = (LinearLayout) ((LinearLayout) block).getChildAt(0);
        positionDot = line.getChildAt(1);
        line.setMinimumHeight(Ui.dp(context, UiSize.touchDp(Ui.sizeIndex(context))));
        line.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));
        LinearLayout.LayoutParams matchAt = new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP);
        matchAt.leftMargin = Ui.dp(context, Theme.GAP_DP);
        line.addView(matchRow, matchAt);
    }

    /**
     * One Moves button's height in pixels: the column's {@code count} buttons and their {@code gap}s share {@code column}, and a button is never under
     * {@code touch} (CP48).
     */
    static int moveButtonPx(int column, int count, int gap, int touch) {
        return Math.max((column - (count - 1) * gap) / count, touch);
    }

    /** Align all modes: one Undo entry of its own, then the canvas, the HUD and the result line show it (L8). */
    private void align() {
        pad.release();
        LayoutModel.Entry e = model.prepareAlign();
        if (e == null) {
            return;
        }
        widgets.resetFor(model.alignOwner(), e.label, e.keys);
        model.commitAlign(e);
        marks();
        push();
        canvas.invalidate();
        widgets.refreshAll();
    }

    /** Undo align: takes the last Align back while nothing else has changed, and shows the mode it came from. */
    private void undoAligned() {
        pad.release();
        if (model.undoAlign() == null) {
            return;
        }
        // The bar's own entry closes with it
        widgets.undo();
        marks();
        push();
        canvas.invalidate();
    }

    /** "Undo align" is dimmed once anything else changed or the page was left; "Show other modes" shows its state. */
    private void alignMarks() {
        if (undoAlign != null) {
            undoAlign.setAlpha(model.canUndoAlign() ? 1 : Theme.DISABLED_ALPHA);
        }
        if (otherModes != null) {
            Ui.mark(context, otherModes, model.ghosts());
        }
        if (cruiseButton != null) {
            cruiseButton.setText("Show cruise circles: " + Theme.HUD_CRUISE_CHOICES[model.cruise()]);
            Ui.mark(context, cruiseButton, model.cruise() != 0);
        }
    }

    /** The item the control moves now: the chosen one, or the sign when that one is off the HUD (J20). */
    private int item() {
        return PositionTargets.usable(model.read(), model.mode(), chosen);
    }

    /** A Moves chip: the control moves that item; a hold of the old one ends first (A2). */
    private void pick(int item) {
        if (PositionTargets.usable(model.read(), model.mode(), item) != item) {
            return;
        }
        pad.release();
        chosen = item;
        marks();
        pad.refresh();
    }

    /** A match chip: the same stored keys as the Turn signals page, one entry for the switch and every arrow it moves (J21). */
    private void match(boolean height) {
        pad.release();
        LayoutModel.Entry e = model.prepareSwitch(height);
        if (SignalLook.hasPlace(SignalLook.look(model.read()))) {
            e = new LayoutModel.Entry(e.label, e.mode, SignalLook.switchKeys(), SignalLook.switchWrites(model.read(), height));
        }
        widgets.resetFor(e.mode, e.label, e.keys);
        model.commit(e);
        marks();
        push();
        canvas.invalidate();
        widgets.refreshAll();
    }

    /** The status line and the Off note take the latest readings: the texts change in place, nothing is rebuilt (S167, S167a). */
    private void showStatus() {
        if (statusLine == null) {
            return;
        }
        statusLine.setText(HudStatus.shared().line());
        note.setVisibility(HudStatus.shared().navOff() ? View.VISIBLE : View.GONE);
    }

    /** Chooses the mode to edit and show: nothing is stored, and there is no Undo entry (S129e). */
    private void choose(HudMode mode) {
        pad.release();
        model.choose(mode);
        marks();
        showRoom();
        pad.refresh();
        canvas.invalidate();
    }

    /** The note shows while the power bar is on for the HUD but the mode shown has no clear place for it (power-bar D5). */
    private void showRoom() {
        if (roomNote == null || fallbackNote == null) {
            return;
        }
        Map<String, ?> m = prefs.hudStored();
        roomNote.setVisibility(PowerBar.look(m).hudOn && !PowerHud.room(PowerHud.box(m, model.mode())) ? View.VISIBLE : View.GONE);
        fallbackNote.setVisibility(HudArrows.signalsOn(m) && SignalScene.anyFellBack(m, model.mode()) ? View.VISIBLE : View.GONE);
    }

    private void marks() {
        HudMode[] all = HudMode.values();
        for (int i = 0; i < chips.size(); i++) {
            Ui.mark(context, chips.get(i), all[i] == model.mode());
        }
        if (standardNote != null) {
            standardNote.setTextColor(model.mode() == HudMode.STANDARD ? Theme.onAccent : Theme.pageInk);
        }
        int choice = HudPlaces.choice(prefs.hudStored());
        for (int i = 0; i < placeButtons.size(); i++) {
            Ui.mark(context, placeButtons.get(i), choice == i + 1);
        }
        moveMarks();
    }

    /** The Moves chips: named by the look, dimmed where the item is off the HUD, the one the control moves marked; the match chips only for a signal item. */
    private void moveMarks() {
        if (moveChips.isEmpty()) {
            return;
        }
        Map<String, ?> m = prefs.hudStored();
        boolean band = SignalLook.hasPlace(SignalLook.look(m));
        PowerBar.Look look = PowerBar.look(m);
        String[] names = PositionTargets.itemNames(m);
        int now = item();
        positionTitle.setText(now == PositionTargets.ITEM_SPRINT ? Theme.SPRINT_HUD_PART_NAME : names[now]);
        for (int i = 0; i < moveChips.size(); i++) {
            TextView chip = moveChips.get(i);
            chip.setText(i == PositionTargets.ITEM_SPRINT ? Theme.SPRINT_HUD_PART_NAME : names[i]);
            // the sprint meter's chip is there only while its HUD switch is on
            chip.setVisibility(i == PositionTargets.ITEM_SPRINT && !SprintHud.on(m) ? View.GONE : View.VISIBLE);
            Ui.mark(context, chip, i == now);
            chip.setAlpha(PositionTargets.usable(m, model.mode(), i) == i ? 1 : Theme.DISABLED_ALPHA);
        }
        boolean signal = now == PositionTargets.ITEM_LEFT || now == PositionTargets.ITEM_RIGHT;
        matchRow.setVisibility(signal ? View.VISIBLE : View.GONE);
        positionDot.setVisibility(signal ? View.GONE : View.VISIBLE);
        positionTitle.setVisibility(signal ? View.GONE : View.VISIBLE);
        Ui.mark(context, matchHeight, HudArrows.matchHeight(m));
        Ui.mark(context, matchDistance, HudArrows.matchDistance(m));
        if (canvas != null) {
            boolean arrows = signal && !band;
            boolean left = now == PositionTargets.ITEM_LEFT;
            canvas.choose(now == PositionTargets.ITEM_SIGN ? LayoutModel.Part.SIGN : now == PositionTargets.ITEM_POWER ? LayoutModel.Part.POWER
                    : now == PositionTargets.ITEM_SPRINT ? LayoutModel.Part.SPRINT : band ? (left ? LayoutModel.Part.BAND_LEFT : LayoutModel.Part.BAND_RIGHT) : (left ? LayoutModel.Part.ARROW_LEFT : LayoutModel.Part.ARROW_RIGHT),
                    arrows && (HudArrows.matchHeight(m) || HudArrows.matchDistance(m)));
        }
    }

    /** A place button: one choice for every mode; the canvas and the HUD show the open mode's place at once. */
    private void place(int choice) {
        LayoutModel.Entry e = model.prepareChoose(choice);
        if (e == null) {
            return;
        }
        widgets.resetFor(e.mode, e.label, e.keys);
        model.commit(e);
        marks();
        push();
        canvas.invalidate();
    }

    private void resetArea() {
        LayoutModel.Entry e = model.prepareReset();
        if (e == null) {
            return;
        }
        widgets.resetFor(e.mode, e.label, e.keys);
        model.commit(e);
        push();
        canvas.invalidate();
    }

    /** An Undo put values back: the canvas shows the mode that entry belongs to, where it is now, and the HUD follows. */
    private void afterUndo() {
        model.undone();
        marks();
        push();
        canvas.invalidate();
    }

    /** Reads the stored place again, after a Reset elsewhere or a change from another page. */
    void refresh() {
        if (canvas == null) {
            return;
        }
        if (model.dragging() == LayoutModel.Part.NONE) {
            model.sync();
        }
        marks();
        push();
        canvas.invalidate();
    }

    /** The edited mode's place reaches the preview and the drive's window in the same frame (S129 H3). */
    private void push() {
        Map<String, ?> m = prefs.hudStored();
        showRoom();
        alignMarks();
        int[] area = HudPlaces.area(m);
        int[] insets = HudPlaces.insets(m);
        if (insetLine != null) {
            insetLine.setText(HudLayout.insetLine(insets));
        }
        int[] box = HudPlaces.box(m, model.mode());
        int size = HudPlaces.size(m);
        int[][] arrows = HudArrows.boxes(m, model.mode());
        boolean on = HudArrows.signalsOn(m);
        if (preview.isOpen()) {
            preview.area(area, insets);
            preview.arrows(on, arrows[0], arrows[1]);
            preview.looks(SignalSpec.of(m, model.mode()));
            previewPower(m, model.mode());
            preview.placeAt(box[0], box[1], size, HudModes.Move.NONE);
        }
        HudWindow.layout(area, insets, box[0], box[1], size);
        HudWindow.arrowsLayout(on, arrows[0], arrows[1]);
        HudWindow.looksLayout(SignalSpec.of(m, model.mode()));
        PowerBar.Look bar = PowerBar.look(m, model.mode());
        HudWindow.powerLayout(bar.hudOn, bar, PowerHud.box(m, model.mode()));
        HudWindow.sprintLayout(sprintBox(m, model.mode()), HudModes.Move.NONE);
        if (pad != null && !pad.busy()) {
            pad.refresh();
        }
    }

    /** The meter's box for the mode, null when Sprint is off or has no place (the HUD shows the sample there while the page is open). */
    private static int[] sprintBox(Map<String, ?> m, HudMode mode) {
        return SprintHud.on(m) ? SprintHud.box(m, mode) : null;
    }

    /** The preview draws the power bar (demo shares, no poll) at the mode's place while its HUD switch is on (power-bar D3). */
    private void previewPower(Map<String, ?> m, HudMode mode) {
        PowerBar.Look bar = PowerBar.look(m, mode);
        preview.power(bar.hudOn, bar, PowerHud.box(m, mode));
    }

    /** The mode shown changed (the car flipped, or a mode was chosen): the preview's sign goes to that mode's place. */
    private void follow(HudModes.Move move) {
        marks();
        if (pad != null && !pad.busy()) {
            pad.refresh();
        }
        Map<String, ?> m = prefs.hudStored();
        HudWindow.sprintLayout(sprintBox(m, HudModes.shared().shown()), move);
        if (!preview.isOpen()) {
            return;
        }
        int[] box = HudPlaces.box(m, HudModes.shared().shown());
        int[][] arrows = HudArrows.boxes(m, HudModes.shared().shown());
        preview.area(HudPlaces.area(m), HudPlaces.insets(m));
        preview.arrows(HudArrows.signalsOn(m), arrows[0], arrows[1]);
        preview.looks(SignalSpec.of(m, HudModes.shared().shown()));
        previewPower(m, HudModes.shared().shown());
        preview.placeAt(box[0], box[1], HudPlaces.size(m), move);
    }

    /** The page is on screen: the border lines stay up, the Dynamic switch is read, and the preview is open when no drive owns the HUD. */
    void show() {
        shown = true;
        HudWindow.hold(true);
        HudWindow.onFreedLayout(freed);
        HudModes.shared().listen(moved);
        HudShift.shared().listen(shiftHeard);
        if (!shiftFed) {
            HudShiftFeed.real().acquire();
            shiftFed = true;
        }
        if (canvas != null) {
            canvas.shift(HudShift.shared().letter());
        }
        if (!fed) {
            HudModeFeed.real().acquire();
            fed = true;
        }
        HudStatus.shared().listen(status);
        if (!navFed) {
            HudModeFeed.real().acquireNav();
            navFed = true;
        }
        showStatus();
        showRoom();
        syncShifts();
        model.open();
        alignMarks();
        syncPreview();
    }

    /** Another page was opened: the HUD returns to the car's mode with one glide, and the border and the preview go in this same call (C6, HF1). */
    void hide() {
        if (!shown) {
            return;
        }
        shown = false;
        model.close();
        pad.release();
        leaveFeed();
        letGo();
    }

    /** Settings is leaving the screen: everything goes at once. */
    void stop() {
        if (pad != null) {
            pad.release();
        }
        if (canvas != null) {
            canvas.stop();
        }
        if (shown) {
            shown = false;
            model.close();
        }
        leaveFeed();
        letGo();
    }

    private void leaveFeed() {
        HudModes.shared().unlisten(moved);
        HudShift.shared().unlisten(shiftHeard);
        if (shiftFed) {
            HudShiftFeed.real().release();
            shiftFed = false;
        }
        if (fed) {
            HudModeFeed.real().release();
            fed = false;
        }
        HudStatus.shared().unlisten(status);
        if (navFed) {
            HudModeFeed.real().releaseNav();
            navFed = false;
        }
    }

    /** The border lines and the preview go, and the page no longer takes the HUD back (HF1, S144f). */
    private void letGo() {
        HudWindow.hold(false);
        HudWindow.onFreedLayout(null);
        preview.close();
    }

    /** The drive's HUD window went (sleep or Exit): the preview opens at once if this page is still wanting the HUD. */
    private void takeOver() {
        if (shown) {
            syncPreview();
        }
    }

    private void syncShifts() {
        boolean[] dyn = prefs.hudShiftDynamicAll();
        boolean[] nav = prefs.hudShiftNavAll();
        int style = prefs.hudShiftStyle();
        if (shiftStyleLayoutChip != null) {
            Ui.mark(context, shiftStyleLayoutChip, style == HudModes.STYLE_LAYOUT);
        }
        if (shiftStyleCarChip != null) {
            Ui.mark(context, shiftStyleCarChip, style == HudModes.STYLE_CAR);
        }
        if (shiftStyleNote != null) {
            shiftStyleNote.setText(style == HudModes.STYLE_CAR
                ? "Keeps Standard height and shifts left by the car's distance (" + HudModes.carShiftDynamicPx() + " px Dynamic, " + HudModes.carShiftNavPx() + " px Navigation)."
                : "Glides each enabled element to its saved Dynamic or Navigation position (any direction).");
        }
        for (int i = 0; i < HudModes.ITEM_COUNT; i++) {
            if (shiftDynSwitches[i] != null) {
                shiftDynSwitches[i].set(dyn[i]);
            }
            if (shiftNavSwitches[i] != null) {
                shiftNavSwitches[i].set(nav[i]);
            }
        }
        HudModes.shared().setShifts(dyn, nav, style);
    }

    private void syncPreview() {
        if (DriveService.running() || !android.provider.Settings.canDrawOverlays(context)) {
            if (DriveService.running()) {
                preview.close();
            }
            return;
        }
        if (!preview.isOpen() && !HudWindow.previewing()) {
            Map<String, ?> m = prefs.hudStored();
            HudWindow.guideFull(SettingsCodec.hudAreaFull(m));
            int[] box = HudPlaces.box(m, HudModes.shared().shown());
            int[][] arrows = HudArrows.boxes(m, HudModes.shared().shown());
            preview.area(HudPlaces.area(m), HudPlaces.insets(m));
            preview.arrows(HudArrows.signalsOn(m), arrows[0], arrows[1]);
            preview.looks(SignalSpec.of(m, HudModes.shared().shown()));
            previewPower(m, HudModes.shared().shown());
            preview.openAt(box[0], box[1], HudPlaces.size(m));
        }
    }
}
