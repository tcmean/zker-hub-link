package com.zkerhub.link.app;

import android.content.Context;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The setting rows of the Settings screen and the one Undo bar (DECISIONS S64, S65, S83, refuter-67 K6, K7). A row is a bordered
 * card with the label and its sub-text on the left and the control on the right; the control drops under the label when the
 * row is narrow. Each row writes its stored key at once, so the running drive picks the change up through its preference
 * listener within a second; the row shows the new value in the same frame, in place: nothing here builds a page again, so a tap
 * never moves the scroll position. A stepper or a slider's minus and plus hold: they repeat after {@code HOLD_DELAY} and then
 * every {@code HOLD_REPEAT}, one stored change per step, and stop at the end. The first change of each key in a series keeps its
 * value; Undo puts those values back and no others, so a rail drag made meanwhile stays. A drag of a slider is one series. The
 * values are dropped when the bar goes (the toast time after the last change).
 */
class Widgets {
    /** A stored value as the row should show it now. */
    interface Value {
        long get();
    }

    /** The text a row shows for its value. */
    interface Show {
        String get();
    }

    /** What a row of buttons does with the option picked. */
    interface Apply {
        void to(long value);
    }

    /** Whether a pick may be made now; one that may not is ignored and logs no Undo entry. */
    interface Allow {
        boolean of(long value);
    }

    /** The text beside a slider for a value. */
    interface Format {
        String of(long value);
    }

    /** The name a button shows now, or null for its usual one (the Visual page words some options differently for the HUD). */
    interface Name {
        String of(int index);
    }

    /** Picks a chosen option value for a given slot index (used by dropdown pickers). */
    interface Pick {
        void to(int slot, int value);
    }

    private final Context context;
    private final AppPrefs prefs;
    /** The padding of the panel the rows being built go into, in pixels (see panelInset). */
    private int panelInset;
    /** Whether the rows being built go into a panel that is a card already, so they are plain rows with no card of their own (SS5). */
    private boolean plain;
    private final List<Runnable> refreshers = new ArrayList<>();
    private final List<Hold> holds = new ArrayList<>();
    private final List<Runnable> undoHooks = new ArrayList<>();
    /** Refreshers that outlive a page: the preview column is built once, before any page, so a page change keeps these (S87). */
    private final List<Runnable> pinned = new ArrayList<>();
    private final List<Hold> pinnedHolds = new ArrayList<>();
    /** The rows that show only while they apply (SS4): asked again on every refresh, and forgotten with the page. */
    private final Dependents dependents = new Dependents();

    private LinearLayout bar;
    private TextView barText;
    private final UndoSeries series = new UndoSeries(new Anim.Clock() {
        @Override
        public long now() {
            return Anim.now();
        }
    }, Theme.Timing.TOAST.ms, new UndoWindow.Timer() {
        @Override
        public void after(long ms) {
            Anim.after(Theme.Timing.TOAST, hideBar);
        }

        @Override
        public void cancel() {
            Anim.cancel(hideBar);
        }
    });
    private final Runnable hideBar = new Runnable() {
        @Override
        public void run() {
            if (!series.fire()) {
                return;
            }
            if (bar != null) {
                bar.setVisibility(View.GONE);
            }
        }
    };

    /** Button names for times in milliseconds: "5 s", or "0.2 s" when it is not a whole second. */
    static String[] seconds(long[] ms) {
        String[] names = new String[ms.length];
        for (int i = 0; i < ms.length; i++) {
            names[i] = secondsText(ms[i]);
        }
        return names;
    }

    static String secondsText(long ms) {
        boolean whole = ms % Theme.MS_PER_S == 0;
        return (whole ? String.valueOf(ms / Theme.MS_PER_S) : String.valueOf(ms / (double) Theme.MS_PER_S)) + " s";
    }

    /** Button names for plain numbers with a unit: "2 km/h". */
    static String[] units(long[] values, String unit) {
        String[] names = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            names[i] = values[i] + unit;
        }
        return names;
    }

    static long[] longs(int[] values) {
        long[] out = new long[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = values[i];
        }
        return out;
    }

    /** A slider's value line: the value in the slider's own format, a line break and "Default N" in the same format; always two lines (U24b). */
    static String line(Spec sp, long value) {
        return sp.format.of(value) + "\n" +Ui.defaultText(sp.format.of(sp.dflt.get()));
    }

    /** A slider's text for milliseconds: "0.5 s". */
    static Format asSeconds() {
        return new Format() {
            @Override
            public String of(long value) {
                return secondsText(value);
            }
        };
    }

    /** A default that never changes: the mark of a slider whose default does not depend on another setting (U23). */
    static Value fixed(final long value) {
        return new Value() {
            @Override
            public long get() {
                return value;
            }
        };
    }

    /** A slider's text for a number with a unit: "60 %". */
    static Format withUnit(final String unit) {
        return new Format() {
            @Override
            public String of(long value) {
                return value + unit;
            }
        };
    }

    Widgets(Context context, AppPrefs prefs) {
        this.context = context;
        this.prefs = prefs;
    }

    /** Forget the rows of a page that is being replaced. */
    void clear() {
        for (Hold h : holds) {
            stopHold(h);
        }
        holds.clear();
        holds.addAll(pinnedHolds);
        refreshers.clear();
        refreshers.addAll(pinned);
        undoHooks.clear();
        dependents.clear();
    }

    /** A row that shows only while {@code rule} applies, hidden (not greyed) otherwise and under its parent when it shows (SS4); the stored value is never touched. */
    <V extends View> V dependent(V row, Dependents.Rule rule) {
        return dependents.add(row, rule);
    }

    /** As {@link #dependent}, for a row that keeps its room while hidden. */
    <V extends View> V dependentKept(V row, Dependents.Rule rule) {
        return dependents.addKept(row, rule);
    }

    /** What runs after dependent rows appeared or went: the page decides its columns again. */
    void onShowHide(Runnable r) {
        dependents.onChange(r);
    }

    /** A refresher of the page being built, or one that stays through every page change when {@code pin} is set (S87). */
    void track(Runnable r, boolean pin) {
        refreshers.add(r);
        if (pin) {
            pinned.add(r);
        }
    }

    /** A hold-repeat of the page being built, or one of the preview column that stays through every page change. */
    void track(Hold h, boolean pin) {
        holds.add(h);
        if (pin) {
            pinnedHolds.add(h);
        }
    }

    int refresherCount() {
        return refreshers.size();
    }

    int pinnedCount() {
        return pinned.size() + pinnedHolds.size();
    }

    void refreshAll() {
        for (Runnable r : refreshers) {
            r.run();
        }
        dependents.sync();
    }

    /** Stops every running hold-repeat and the Undo timer, for a screen that is leaving. */
    void stop() {
        stopHolds();
        Anim.cancel(hideBar);
    }

    void stopHolds() {
        for (Hold h : holds) {
            stopHold(h);
        }
    }

    /** One hold-repeat stops; a JVM test overrides this, as a running one needs a screen. */
    void stopHold(Hold h) {
        h.done(false);
    }

    /**
     * The Undo pill (S113): a message and an Undo button, hidden until a change is made. It is as wide as its content and no
     * wider than half the screen; the text is cut with an ellipsis. The caller floats it over the page, bottom-centre.
     */
    LinearLayout undoBar() {
        bar = Ui.row(context);
        bar.setBackground(Ui.pill(context));
        int pad = Ui.dp(context, Theme.PILL_PAD_DP);
        int start = Ui.dp(context, Theme.PILL_PAD_START_DP);
        bar.setPadding(start, pad, pad, pad);
        barText = Ui.text(context, "", false, false);
        barText.setTextSize(Theme.PILL_TEXT_SP);
        barText.setSingleLine(true);
        barText.setEllipsize(TextUtils.TruncateAt.END);
        // The button takes its least width; the text gets what is left of the cap
        int rest = Ui.pillMaxWidth(context) - start - pad - Ui.dpk(context, Theme.CHOICE_MIN_WIDTH_DP) - Ui.dpk(context, Theme.GAP_DP);
        barText.setMaxWidth(Math.max(0, rest));
        bar.addView(barText, new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP));
        TextView undo = Ui.button(context, "Undo", true, new Runnable() {
            @Override
            public void run() {
                undo();
            }
        });
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP);
        at.leftMargin = Ui.dpk(context, Theme.GAP_DP);
        bar.addView(undo, at);
        bar.setVisibility(View.GONE);
        return bar;
    }

    /** Called before a change is stored: keeps the snapshot of this series and shows the bar. */
    void changing(String what, String... keys) {
        keep(keys);
        showBar(what);
    }

    /** The snapshot of this series and the Undo window, without the bar: a drag or a held button shows it on release (S127). */
    private void keep(String... keys) {
        series.changing(prefs.snapshot(), keys);
    }

    /** Whether a change shows the Saved pill: the Theme has it on and the page has one (SS17). */
    static boolean pillShown(boolean on, boolean hasBar) {
        return on && hasBar;
    }

    private void showBar(String what) {
        if (pillShown(Theme.UNDO_SETTINGS, barText != null)) {
            barText.setText(Ui.label("Saved · " + what));
            bar.setVisibility(View.VISIBLE);
        }
    }

    /** A bar left up from another setting goes when the next drag or hold starts (S127). */
    /** Hides any visible Saved/Undo pill when an outside-Undo slider begins dragging (settings-tidy ST7b). */
    void dismissPill() {
        hidePill();
    }

    private void hidePill() {
        if (bar != null) {
            bar.setVisibility(View.GONE);
        }
    }

    /** Starts the Undo window again, so a drag that outlasts it keeps its entry. */
    private void keepUndo() {
        series.change();
    }

    /**
     * A drag on the Layout canvas starts (S129b, S129e 7): the snapshot of the keys it may change, in the series of {@code owner}, the
     * HUD mode being edited, so a drag in another mode is never merged into the open entry. The bar stays down until the lift (S127).
     */
    void dragBegin(Object owner, String... keys) {
        hidePill();
        series.changing(owner, prefs.snapshot(), keys);
        series.hold();
    }

    /** A drag moved: the Undo window starts again, so a long drag keeps its entry. */
    void dragStep() {
        series.change();
    }

    /** The finger is off: the window counts from here, and the bar shows once when the drag changed something (S127). */
    void dragLift(String what, boolean changed) {
        series.release();
        if (changed) {
            showBar(what);
        }
    }

    /** One change made at once (the Layout page's Reset area), in the series of {@code owner}. */
    void resetFor(Object owner, String what, String... keys) {
        series.changing(owner, prefs.snapshot(), keys);
        showBar(what);
    }

    /** Runs {@code r} after an Undo has put values back, and before the rows are shown again. */
    void onUndo(Runnable r) {
        undoHooks.add(r);
    }

    void undo() {
        Map<String, Object> back = series.undo();
        if (back != null) {
            prefs.restore(back);
            for (Runnable hook : undoHooks) {
                hook.run();
            }
        }
        hideBar.run();
        refreshAll();
    }

    /** The label with its sub-text under it, and a dot in front of the label when {@code dot} is not 0. */
    private LinearLayout head(String label, String sub, int dot) {
        LinearLayout h = Ui.column(context);
        TextView name = Ui.text(context, Ui.label(label), true, false);
        if (dot != 0) {
            name.setCompoundDrawables(Ui.dot(context, dot), null, null, null);
            name.setCompoundDrawablePadding(Ui.dpk(context, Theme.GAP_DP));
        }
        h.addView(name);
        if (!sub.isEmpty()) {
            h.addView(Ui.text(context, Ui.label(sub), false, true));
        }
        return h;
    }

    /** A card with the label block first and the control last, side by side while they fit. */
    private LinearLayout row(String label, String sub, int dot, View control) {
        LinearLayout c = rowCard();
        int below = stackWidth(control instanceof SwitchView);
        ChoiceRow line = new ChoiceRow(context).pushLast().stackBelow(below).labelMin(Ui.dpk(context, Theme.ROW_LABEL_MIN_DP));
        line.addView(head(label, sub, dot));
        if (control != null) {
            line.addView(control);
        }
        c.addView(line, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        return c;
    }

    /** The card of a row, or the plain row inside a panel that is a card already (SS5). */
    private LinearLayout rowCard() {
        return plain ? Ui.plainRow(context) : Ui.card(context);
    }

    /** The rows built next go into a panel that is a card: they have no card of their own, until it is called again with false (SS5). */
    void plainRows(boolean on) {
        plain = on;
    }

    /**
     * The column is narrower than {@link UiSize#stackBelowDp} (times the text size, but not for a switch, whose width the text does not change) when the row is
     * that less the card's padding and the panel's, on both sides.
     */
    private int stackWidth(boolean switchControl) {
        float scale = switchControl ? 1f : context.getResources().getConfiguration().fontScale;
        int below = Math.round(Ui.dp(context, UiSize.stackBelowDp(switchControl, Ui.sizeIndex(context))) * scale) - (plain ? 0 : 2 * Ui.dpk(context, Theme.APP_CARD_PAD_DP)) - 2 * panelInset;
        return below;
    }

    /** The padding, in pixels, of the panel the next rows go into: its width is not the row's, so the stacking width counts it. */
    void panelInset(int px) {
        panelInset = px;
    }

    /** A card with the label block on top and a wide control under it, for a slider. */
    private LinearLayout wideRow(String label, String sub, View control) {
        LinearLayout c = rowCard();
        c.addView(head(label, sub, 0));
        c.addView(control, Ui.below(context, -1));
        return c;
    }

    /** Like the above, with {@code value} beside the label ("Label · value", O2): a single slider's value reads next to its name, not alone at the far edge. */
    private LinearLayout wideRow(String label, String sub, View control, TextView value) {
        LinearLayout c = rowCard();
        LinearLayout block = Ui.column(context);
        LinearLayout line = Ui.row(context);
        line.addView(Ui.text(context, Ui.label(label), true, false), Ui.wrap(context, false));
        line.addView(Ui.text(context, " · ", true, false), Ui.wrap(context, false));
        line.addView(value, Ui.wrap(context, false));
        block.addView(line);
        if (!sub.isEmpty()) {
            block.addView(Ui.text(context, Ui.label(sub), false, true));
        }
        c.addView(block);
        c.addView(control, Ui.below(context, -1));
        return c;
    }

    /** A card with the label block and a control that takes the card's whole width, under it (the position control). */
    LinearLayout wide(String label, String sub, View control) {
        return wideRow(label, sub, control);
    }

    /** As above with {@code value} beside the label ("Label · value"), which the caller changes in place: the Position card names the item it moves (L11). */
    LinearLayout wide(String label, String sub, View control, TextView value) {
        return wideRow(label, sub, control, value);
    }

    /** The sub-line of a card made by {@link #wide}, or null when it has none: a page that changes what the card says (the position card's HUD / Screen switch) keeps it. */
    static TextView subOf(LinearLayout card) {
        View first = card.getChildAt(0);
        if (!(first instanceof LinearLayout)) {
            return null;
        }
        LinearLayout block = (LinearLayout) first;
        View last = block.getChildAt(block.getChildCount() - 1);
        return block.getChildCount() > 1 && last instanceof TextView ? (TextView) last : null;
    }

    /** A card with the label and a switch; a tap anywhere on the card flips it. */
    LinearLayout toggle(final String label, String sub, final String key, final Value current) {
        return toggle(label, sub, key, current, false);
    }

    /** Like {@link #toggle}; {@code kept}: its switch stays right through a page change, for a row of the preview column (S144a). */
    LinearLayout toggle(final String label, String sub, final String key, final Value current, boolean kept) {
        final SwitchView sw = new SwitchView(context);
        LinearLayout c = row(label, sub, 0, sw);
        c.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                changing(label, key);
                prefs.putBool(key, current.get() == 0);
                if (SettingsCodec.SIGN_NOLIMIT_SCREEN.equals(key) || SettingsCodec.SIGN_NOLIMIT_HUD.equals(key)) {
                    SignHold.clear();
                }
                refreshAll();
            }
        });
        Runnable show = new Runnable() {
            @Override
            public void run() {
                sw.set(current.get() != 0);
            }
        };
        refreshers.add(show);
        if (kept) {
            pinned.add(show);
        }
        refreshAll();
        return c;
    }

    /**
     * Like {@link #toggle} for a setting that is not one stored flag (a look's field): a tap anywhere on the card flips the switch, {@code apply} stores 1 or 0 and the
     * Undo snapshot covers {@code keys}. A choice of two named states stays a choice; a plain on or off is this (F2).
     */
    LinearLayout switchOf(final String label, String sub, final Value current, final String[] keys, final Apply apply) {
        final SwitchView sw = new SwitchView(context);
        LinearLayout c = row(label, sub, 0, sw);
        c.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                changing(label, keys);
                apply.to(current.get() == 0 ? 1 : 0);
                refreshAll();
            }
        });
        refreshers.add(new Runnable() {
            @Override
            public void run() {
                sw.set(current.get() != 0);
            }
        });
        refreshAll();
        return c;
    }

    /** A card with one button per option; the chosen one is filled. {@code boolKey}: the options are false then true. */
    LinearLayout choice(final String label, String sub, final String key, final long[] values, final String[] names, final Value current,
            final boolean boolKey) {
        return chooser(label, sub, 0, values, names, null, null, current, new String[] {key}, new Apply() {
            @Override
            public void to(long v) {
                if (boolKey) {
                    prefs.putBool(key, v != 0);
                } else {
                    prefs.putNumber(key, v);
                }
            }
        });
    }

    /** Like {@link #choice} for a number, and {@code after} runs once the pick is stored (the chime grid plays the sound); its chips are a grid of equal width (M2). */
    LinearLayout choiceThen(final String label, String sub, final String key, final long[] values, final String[] names,
            final Value current, final Runnable after) {
        return chooser(label, sub, 0, values, names, null, null, current, new String[] {key}, new Apply() {
            @Override
            public void to(long v) {
                prefs.putNumber(key, v);
                after.run();
            }
        }, null, true);
    }

    /**
     * The Gear tones tone grid (settings-tidy G2): as {@link #choiceThen}, and a tap on the chosen chip plays it again and changes nothing: no write, no Undo entry, no
     * Saved pill (Z10), because the Allow refuses before {@code changing} runs.
     */
    LinearLayout choiceTone(final String label, String sub, final String key, final long[] values, final String[] names,
            final Value current, final Runnable after) {
        return chooser(label, sub, 0, values, names, null, null, current, new String[] {key}, new Apply() {
            @Override
            public void to(long v) {
                prefs.putNumber(key, v);
                after.run();
            }
        }, new Allow() {
            @Override
            public boolean of(long v) {
                if (v == current.get()) {
                    after.run();
                    return false;
                }
                return true;
            }
        }, true);
    }

    /** As {@link #choiceThen} with the chips at their own widths, for names of different lengths: the Number change row. */
    LinearLayout choiceAfter(final String label, String sub, final String key, final long[] values, final String[] names,
            final Value current, final Runnable after) {
        return chooser(label, sub, 0, values, names, null, null, current, new String[] {key}, new Apply() {
            @Override
            public void to(long v) {
                prefs.putNumber(key, v);
                after.run();
            }
        }, null, false);
    }

    /** Like {@link #choice}, with a coloured dot in front of the label (a source). */
    LinearLayout choiceDot(final String label, String sub, int dot, final String key, final long[] values, final String[] names,
            final Value current) {
        return chooser(label, sub, dot, values, names, null, null, current, new String[] {key}, new Apply() {
            @Override
            public void to(long v) {
                prefs.putNumber(key, v);
            }
        });
    }

    /**
     * A card with one button per option for a setting that is not one stored number (a look): {@code apply} stores the pick, the
     * Undo snapshot covers {@code keys}. The buttons wrap onto more rows when they do not fit (S79). {@code dots}, when given,
     * puts a colour dot in front of each name.
     */
    LinearLayout pick(String label, String sub, String[] names, Name name, int[] dots, Value current, String[] keys, Apply apply) {
        return pick(label, sub, names, name, dots, current, keys, apply, null);
    }

    /** Like the pick above; {@code allow}, when given, is asked first and a refused option changes nothing and logs nothing. */
    LinearLayout pick(String label, String sub, String[] names, Name name, int[] dots, Value current, String[] keys, Apply apply, Allow allow) {
        long[] values = new long[names.length];
        for (int i = 0; i < values.length; i++) {
            values[i] = i;
        }
        return chooser(label, sub, 0, values, names, name, dots, current, keys, apply, allow, false);
    }

    private LinearLayout chooser(String label, String sub, int dot, long[] values, String[] names, Name name, int[] dots, Value current, String[] keys,
            Apply apply) {
        return chooser(label, sub, dot, values, names, name, dots, current, keys, apply, null, false);
    }

    private LinearLayout chooser(final String label, String sub, int dot, final long[] values, final String[] names, final Name name,
            int[] dots, final Value current, final String[] keys, final Apply apply, final Allow allow, boolean grid) {
        ChoiceRow r = new ChoiceRow(context);
        if (grid) {
            r.grid(Theme.CHIME_GRID_COLS_MAX);
        }
        final List<TextView> buttons = new ArrayList<>();
        for (int i = 0; i < values.length; i++) {
            final long v = values[i];
            TextView b = Ui.button(context, names[i], false, new Runnable() {
                @Override
                public void run() {
                    if (allow != null && !allow.of(v)) {
                        return;
                    }
                    changing(label, keys);
                    apply.to(v);
                    refreshAll();
                }
            });
            if (dots != null) {
                b.setCompoundDrawables(Ui.dot(context, dots[i]), null, null, null);
                b.setCompoundDrawablePadding(Ui.dpk(context, Theme.GAP_DP));
            }
            buttons.add(b);
            r.addView(b);
        }
        LinearLayout c = row(label, sub, dot, r);
        refreshers.add(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < values.length; i++) {
                    Ui.mark(context, buttons.get(i), values[i] == current.get());
                    String now = name == null ? null : name.of(i);
                    String shown = now == null ? names[i] : now;
                    if (!shown.contentEquals(buttons.get(i).getText())) {
                        buttons.get(i).setText(shown);
                    }
                }
            }
        });
        refreshAll();
        return c;
    }

    /** A card with minus, the value and plus. Holding a button repeats; the end of the range stops it. */
    LinearLayout stepper(final String label, String sub, final String key, final long lo, final long hi, final long step,
            final Value current, final Show show) {
        LinearLayout r = Ui.row(context);
        final TextView value = Ui.text(context, "", true, false);
        value.setGravity(Theme.GRAVITY_CENTER);
        Apply store = new Apply() {
            @Override
            public void to(long v) {
                prefs.putNumber(key, v);
            }
        };
        String[] keys = {key};
        r.addView(new HoldButton("−", -1, keys, lo, hi, step, label, current, store, false).view, Ui.wrap(context, false));
        r.addView(value, new LinearLayout.LayoutParams(Ui.dpk(context, Theme.VALUE_WIDTH_DP), Theme.WINDOW_WRAP));
        r.addView(new HoldButton("+", 1, keys, lo, hi, step, label, current, store, false).view, Ui.wrap(context, false));
        LinearLayout c = row(label, sub, 0, r);
        refreshers.add(new Runnable() {
            @Override
            public void run() {
                value.setText(show.get());
            }
        });
        refreshAll();
        return c;
    }

    /** A slider for one stored number: {@code format} gives the text beside it. */
    LinearLayout slider(String label, String sub, final String key, long min, long max, long step, Value current, Value dflt, Format format) {
        return sliderOf(label, sub, min, max, step, current, new String[] {key}, new Apply() {
            @Override
            public void to(long v) {
                prefs.putNumber(key, v);
            }
        }, dflt, format);
    }

    /** One slider of a card: its label, range, stored value, how a value is stored and how it is shown. */
    static final class Spec {
        final String label;
        final long min;
        final long max;
        final long step;
        final Value current;
        final String[] keys;
        final Apply apply;
        /** Where the default mark sits (U23): read each time it is drawn, so a default that follows another setting follows it live. */
        final Value dflt;
        final Format format;
        /** The slider's detents (UI step 4), or null: a drag is pulled to one, - and + never are. */
        final long[] stops;

        Spec(String label, long min, long max, long step, Value current, String[] keys, Apply apply, Value dflt, Format format) {
            this(label, min, max, step, current, keys, apply, dflt, format, null);
        }

        Spec(String label, long min, long max, long step, Value current, String[] keys, Apply apply, Value dflt, Format format, long[] stops) {
            this.stops = stops;
            this.label = label;
            this.min = min;
            this.max = max;
            this.step = step;
            this.current = current;
            this.keys = keys;
            this.apply = apply;
            this.dflt = dflt;
            this.format = format;
        }
    }

    /** The slider of a stored number, for a card of several. */
    Spec spec(String label, final String key, long min, long max, long step, Value current, Value dflt, Format format) {
        return new Spec(label, min, max, step, current, new String[] {key}, new Apply() {
            @Override
            public void to(long v) {
                prefs.putNumber(key, v);
            }
        }, dflt, format);
    }

    /** The five parts of a slider row: minus, the track, plus and the value; the label is the caller's. {@code pin}: they stay through a page change (S87). */
    private final class Parts {
        final TextView minus;
        final Slider track;
        final TextView plus;
        final TextView value;

        Parts(final Spec sp, boolean pin) {
            value = sliderValue();
            final TextView shown = value;
            track = newSlider(sp.min, sp.max, sp.step, sp.dflt, new Slider.Listener() {
                @Override
                public void begin() {
                    hidePill();
                    keep(sp.keys);
                    series.hold();
                }

                @Override
                public void set(long v) {
                    sp.apply.to(v);
                    keepUndo();
                    showValue(shown, line(sp, v));
                }

                @Override
                public void lift() {
                    series.release();
                    showBar(sp.label);
                }
            });
            track.marks(sp.stops, sp.format);
            minus = new HoldButton("−", -1, sp.keys, sp.min, sp.max, sp.step, sp.label, sp.current, sp.apply, pin).view;
            plus = new HoldButton("+", 1, sp.keys, sp.min, sp.max, sp.step, sp.label, sp.current, sp.apply, pin).view;
            Runnable show = new Runnable() {
                @Override
                public void run() {
                    long now = sp.current.get();
                    showSlider(track, shown, now, line(sp, now));
                }
            };
            track(show, pin);
        }
    }

    /**
     * The touch slider (S83): minus and plus at the ends, the value beside it, snapping to {@code step}. {@code apply} stores a value;
     * {@code keys} are what the Undo snapshot covers. A touch or a drag is one Undo series. {@code bare} gives the row alone, with no card,
     * label or value text (S87: its number shows in the Preview button).
     */
    private LinearLayout sliderOf(final String label, String sub, final long min, final long max, final long step, final Value current,
            final String[] keys, final Apply apply, final Value dflt, final Format format, boolean bare) {
        Parts p = new Parts(new Spec(label, min, max, step, current, keys, apply, dflt, format), bare);
        LinearLayout c = slideLayout(bare, label, sub, p.minus, p.track, p.plus, p.value);
        refreshAll();
        return c;
    }

    // The next five build or drive Android views; a JVM test overrides them to run the slider's registration without a screen
    TextView sliderValue() {
        TextView value = Ui.text(context, "", true, false);
        value.setGravity(Theme.GRAVITY_CENTER);
        return value;
    }

    Slider newSlider(long min, long max, long step, Value dflt, Slider.Listener listener) {
        return new Slider(context, min, max, step, dflt, listener);
    }

    LinearLayout slideLayout(boolean bare, String label, String sub, TextView minus, Slider s, TextView plus, TextView value) {
        minus.setMinWidth(Ui.dp(context, UiSize.touchDp(Ui.sizeIndex(context))));
        plus.setMinWidth(Ui.dp(context, UiSize.touchDp(Ui.sizeIndex(context))));
        if (!bare) {
            // A slider under its label block is a one-row grid with no label of its own: the plan keeps its track wide or stacks its value over it (L3)
            SliderGrid grid = new SliderGrid(context).stackBelow(stackWidth(false)).noValue();
            grid.addRow(new View(context), minus, s, plus, new View(context));
            return wideRow(label, sub, grid, value);
        }
        LinearLayout r = Ui.row(context);
        r.addView(minus, Ui.wrap(context, false));
        r.addView(s, Ui.weighted(context, 1, true));
        r.addView(plus, Ui.wrap(context, true));
        return r;
    }

    void showSlider(Slider s, TextView value, long now, String text) {
        s.show(now);
        showValue(value, text);
    }

    /** A slider's value line, the value and the default under it in small muted type. */
    void showValue(TextView value, String text) {
        Ui.defaultLine(value, text);
    }

    TextView holdView(String sign, View.OnTouchListener touch) {
        TextView v = Ui.button(context, sign, false, null);
        v.setOnTouchListener(touch);
        return v;
    }

    /** A card with the touch slider (S83), the value beside it. */
    LinearLayout sliderOf(String label, String sub, long min, long max, long step, Value current, String[] keys, Apply apply, Value dflt, Format format) {
        return sliderOf(label, sub, min, max, step, current, keys, apply, dflt, format, false);
    }

    /** A card with the touch slider and its detents: ticks under the track that a drag (and only a drag) is pulled to (UI step 4). */
    LinearLayout sliderOf(String label, String sub, long min, long max, long step, Value current, String[] keys, Apply apply, Value dflt, Format format,
            long[] stops) {
        Parts p = new Parts(new Spec(label, min, max, step, current, keys, apply, dflt, format, stops), false);
        LinearLayout c = slideLayout(false, label, sub, p.minus, p.track, p.plus, p.value);
        refreshAll();
        return c;
    }

    /** The slider alone, with its - and + and no card, label or value text (S87). */
    LinearLayout sliderBare(String label, long min, long max, long step, Value current, String[] keys, Apply apply, Value dflt) {
        return sliderOf(label, "", min, max, step, current, keys, apply, dflt, new Format() {
            @Override
            public String of(long value) {
                return "";
            }
        }, true);
    }

    /** Like {@link #watch}, and it stays through a page change (S87: the Preview button's label). */
    void pin(Runnable r) {
        track(r, true);
        r.run();
    }

    /**
     * A card of several sliders (S121): every row shares five columns, the label (as wide as the widest label up to a cap, longer ones
     * wrap), minus, the track, plus and the value (a fixed width, right-aligned), so the parts start and end at the same x in every row.
     */
    LinearLayout sliderCard(String label, String sub, Spec... specs) {
        SliderGrid grid = new SliderGrid(context).stackBelow(stackWidth(false)).valueAtLeast(Ui.dp(context, valueNeedDp(specs)));
        for (Spec sp : specs) {
            Parts p = new Parts(sp, false);
            p.minus.setMinWidth(Ui.dp(context, UiSize.touchDp(Ui.sizeIndex(context))));
            p.plus.setMinWidth(Ui.dp(context, UiSize.touchDp(Ui.sizeIndex(context))));
            p.value.setGravity(Theme.GRAVITY_RIGHT_CENTER);
            grid.addRow(Ui.text(context, Ui.label(sp.label), false, false), p.minus, p.track, p.plus, p.value);
        }
        LinearLayout c = wideRow(label, sub, grid);
        refreshAll();
        return c;
    }

    /** The value column a card of sliders needs, dp: the widest of each one's least, most and default value, and its "Default N" line, at the UI size and text size now (U24c). */
    private int valueNeedDp(Spec[] specs) {
        String[] values = new String[specs.length * 2];
        String[] defaults = new String[specs.length];
        for (int i = 0; i < specs.length; i++) {
            Spec sp = specs[i];
            values[i * 2] = sp.format.of(sp.min);
            values[i * 2 + 1] = sp.format.of(sp.max);
            defaults[i] = Ui.defaultText(sp.format.of(sp.dflt.get()));
        }
        return SliderPlan.readoutDp(values, defaults, Ui.spk(context, Theme.TEXT_PRIMARY_SP), fontPct());
    }

    /** The user's text size in percent of normal. */
    private int fontPct() {
        return Math.round(Math.max(1f, context.getResources().getConfiguration().fontScale) * Theme.PERCENT);
    }

    /** Runs {@code r} now and again every time the rows are refreshed (a text that depends on a stored value). */
    void watch(Runnable r) {
        track(r, false);
        r.run();
    }

    /** A card with the label block and a control the caller made (the HUD's presets and nudge pad). */
    LinearLayout custom(String label, String sub, View control) {
        return row(label, sub, 0, control);
    }

    /** A card with the label block on top and the control the caller made on its own lines below, never beside the text (the Layout page's HUD mode chips). */
    LinearLayout stacked(String label, String sub, View control) {
        return wideRow(label, sub, control);
    }

    /** A card with one wide button, for Reset and the like. */
    LinearLayout action(String label, String sub, String button, Runnable run) {
        return row(label, sub, 0, Ui.button(context, button, false, run));
    }

    /**
     * A card with one chip per name, the one at {@code current} filled (the UI size row, U21). A tap runs {@code pick} with the chip's index: no Undo entry and
     * no Saved pill (U21a 3), and the row has no refresher, as the screen is made again at the new size.
     */
    LinearLayout sizeRow(String label, String sub, String[] names, int current, final Apply pick) {
        ChoiceRow chips = new ChoiceRow(context);
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            TextView b = Ui.button(context, names[i], false, new Runnable() {
                @Override
                public void run() {
                    pick.to(index);
                }
            });
            Ui.mark(context, b, i == current);
            chips.addView(b);
        }
        return row(label, sub, 0, chips);
    }

    /** A card with one wide button that shows a value and steps it on each tap; Undo puts the given keys back. */
    LinearLayout cycle(final String label, final Show show, final Runnable next, final String... keys) {
        final TextView b = Ui.button(context, "", false, new Runnable() {
            @Override
            public void run() {
                changing(label, keys);
                next.run();
                refreshAll();
            }
        });
        LinearLayout c = row(label, "", 0, b);
        refreshers.add(new Runnable() {
            @Override
            public void run() {
                b.setText(show.get());
            }
        });
        refreshAll();
        return c;
    }

    /**
     * One card of compact cycle buttons in two columns (Q1): button {@code i} reads "{@code names[i]} · {@code face.of(i)}" and a tap steps it ({@code next} gets its index);
     * the Undo snapshot covers {@code keys}. Each button is as tall as any other, and none is cut: with a narrow column the grid has one.
     */
    LinearLayout cycleGrid(final String label, final String[] names, final Name face, final Apply next, final String... keys) {
        final ChoiceRow grid = new ChoiceRow(context).grid(Theme.QUICK_GRID_COLS);
        final List<TextView> buttons = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            TextView b = Ui.button(context, "", false, new Runnable() {
                @Override
                public void run() {
                    changing(label, keys);
                    next.to(index);
                    refreshAll();
                }
            });
            buttons.add(b);
            grid.addView(b);
        }
        LinearLayout c = Ui.card(context);
        c.addView(head(label, "", 0));
        c.addView(grid, Ui.below(context, -1));
        refreshers.add(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < buttons.size(); i++) {
                    buttons.get(i).setText(names[i] + " · " + face.of(i));
                }
            }
        });
        refreshAll();
        return c;
    }

    /**
     * A grid of slot buttons ({@link Theme#QUICK_GRID_COLS} across, the choices {@link Theme#QUICK_CHOICE_COLS}) where tapping a slot opens an inline dropdown list of all selectable options
     * instead of cycling one by one; choosing an option records one Undo entry over {@code keys} and closes the dropdown.
     */
    LinearLayout cycleGrid(final String label, final String[] names, final Name face, final int[] optionValues,
            final Name optionLabel, final Name currentSlotValue, final Pick pick, final String... keys) {
        final ChoiceRow grid = new ChoiceRow(context).grid(Theme.QUICK_GRID_COLS);
        final List<TextView> buttons = new ArrayList<>();
        final int[] openSlot = {-1};
        final LinearLayout dropBox = Ui.column(context);
        dropBox.setBackground(Ui.edged(context, Theme.raised));
        int pad = Ui.dp(context, Theme.GAP_DP);
        dropBox.setPadding(pad, pad, pad, pad);
        dropBox.setVisibility(View.GONE);
        final TextView dropTitle = Ui.text(context, "", true, false);
        dropBox.addView(dropTitle);
        final ChoiceRow dropGrid = new ChoiceRow(context).grid(Theme.QUICK_CHOICE_COLS);
        dropBox.addView(dropGrid, Ui.below(context, -1));
        final List<TextView> optionButtons = new ArrayList<>();
        final Runnable[] refreshDrop = new Runnable[1];
        for (int i = 0; i < optionValues.length; i++) {
            final int val = optionValues[i];
            TextView opt = Ui.button(context, optionLabel.of(val), false, new Runnable() {
                @Override
                public void run() {
                    int s = openSlot[0];
                    if (s >= 0) {
                        changing(label, keys);
                        pick.to(s, val);
                        openSlot[0] = -1;
                        refreshAll();
                    }
                }
            });
            optionButtons.add(opt);
            dropGrid.addView(opt);
        }
        refreshDrop[0] = new Runnable() {
            @Override
            public void run() {
                int s = openSlot[0];
                for (int i = 0; i < buttons.size(); i++) {
                    boolean active = i == s;
                    buttons.get(i).setText(names[i] + " · " + face.of(i) + (active ? " ▴" : " ▾"));
                    Ui.mark(context, buttons.get(i), active);
                }
                if (s < 0) {
                    dropBox.setVisibility(View.GONE);
                    return;
                }
                dropTitle.setText("Choose " + names[s]);
                String cur = currentSlotValue.of(s);
                for (int i = 0; i < optionValues.length; i++) {
                    boolean chosen = String.valueOf(optionValues[i]).equals(cur);
                    Ui.mark(context, optionButtons.get(i), chosen);
                }
                dropBox.setVisibility(View.VISIBLE);
            }
        };
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            TextView b = Ui.button(context, "", false, new Runnable() {
                @Override
                public void run() {
                    openSlot[0] = openSlot[0] == index ? -1 : index;
                    refreshDrop[0].run();
                }
            });
            buttons.add(b);
            grid.addView(b);
        }
        LinearLayout c = Ui.card(context);
        c.addView(head(label, "", 0));
        c.addView(grid, Ui.below(context, -1));
        c.addView(dropBox, Ui.below(context, -1));
        refreshers.add(refreshDrop[0]);
        refreshAll();
        return c;
    }

    /** A note: one line of text for each {@link Ui#lines} piece, so a long note is never cut (L1). */
    LinearLayout note(String text) {
        LinearLayout c = Ui.column(context);
        for (String line : Ui.lines(text)) {
            c.addView(Ui.text(context, line, false, true));
        }
        return c;
    }

    /** A button that steps a number by {@code direction} on a touch and again while it is held, until the end of the range. */
    private final class HoldButton implements Hold, View.OnTouchListener {
        final TextView view;
        private final int direction;
        private final String[] keys;
        private final long lo;
        private final long hi;
        private final long step;
        private final String label;
        private final Value current;
        private final Apply apply;
        private final Anim.Every every;
        private final Runnable begin;
        private boolean stepped;

        HoldButton(String sign, int direction, String[] keys, long lo, long hi, long step, String label, Value current, Apply apply, boolean pin) {
            this.direction = direction;
            this.keys = keys;
            this.lo = lo;
            this.hi = hi;
            this.step = step;
            this.label = label;
            this.current = current;
            this.apply = apply;
            view = holdView(sign, this);
            every = new Anim.Every(Theme.Timing.HOLD_REPEAT, new Runnable() {
                @Override
                public void run() {
                    if (!step()) {
                        release();
                    }
                }
            });
            begin = new Runnable() {
                @Override
                public void run() {
                    every.start();
                }
            };
            track(this, pin);
        }

        /** One step; false when the end of the range was reached and nothing changed. */
        boolean step() {
            long now = current.get();
            long next = SliderGesture.nudge(now, direction, lo, hi, step);
            if (next == now) {
                return false;
            }
            if (!stepped) {
                stepped = true;
                hidePill();
                keep(keys);
                series.hold();
            }
            apply.to(next);
            refreshAll();
            return true;
        }

        void release() {
            Anim.cancel(begin);
            every.stop();
        }

        /** The finger is off: the repeat stops, and a button that stepped lets the Undo window go and shows the bar once (S127). */
        @Override
        public void done(boolean show) {
            release();
            if (stepped) {
                stepped = false;
                series.release();
                if (show) {
                    showBar(label);
                }
            }
        }

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.setBackground(Ui.appEdged(context, Theme.line));
                if (step()) {
                    Anim.after(Theme.Timing.HOLD_DELAY, begin);
                }
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                done(true);
                v.setBackground(Ui.appEdged(context, Theme.raised));
                return true;
            }
            return false;
        }
    }
}
