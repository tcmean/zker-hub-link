package com.zkerhub.link.app;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The guided setup (DECISIONS S135, S135a, S150), hosted by the Settings activity so the app keeps its four activities. Each step
 * has three columns as in the approved mockup: the explanation on the left, the same rows the Settings pages have in the middle
 * (so a change here is the same stored change, saved at once, with the usual Saved and Undo pill), and a live preview on the
 * right; Back, Skip and Next are along the bottom. Every rule (the order of the steps, Skip, the tags, the Try a speed buttons,
 * the schedule of "Play as a warning") is in {@link WizardModel}, and what Undo all may put back is in {@link SetupLedger}. A test
 * chime plays only from a button, and stops on a change of any chime setting, on a step change, when a real warning chime starts
 * and when the screen leaves. Colours, sizes and times come from Theme; the timers are {@link Anim.Every}.
 */
final class WizardPage {
    /** What the screen that holds the setup does when it ends. */
    interface Host {
        /** The setup ends: Not now, Close or Finish. */
        void leave(boolean finished);

        /** The summary's "Open Settings": the setup ends and the Settings pages show. */
        void openSettings();
    }

    private interface Index {
        int of(WarningLook look);
    }

    private interface Change {
        WarningLook to(WarningLook look, int index);
    }

    private interface Cond {
        boolean on();
    }

    /** A row that can be hidden while it does not apply (SS9): it takes no room and no touch. */
    private static final class Lock extends LinearLayout {
        private boolean locked;

        Lock(Context c) {
            super(c);
            setOrientation(VERTICAL);
        }

        /** A row that does not apply is hidden, not greyed (SS4, SS9); the stored value is untouched. */
        void set(boolean off) {
            locked = off;
            setVisibility(off ? GONE : VISIBLE);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            return locked;
        }
    }

    private static final String[] LOOK_KEYS = {SettingsCodec.LOOK_SCREEN, SettingsCodec.LOOK_HUD};
    private static final String[] ON_OFF = {"Off", "On"};

    private final Context context;
    private final AppPrefs prefs;
    private final Widgets widgets;
    private final ChimePlayer player;
    private final Host host;
    private final boolean first;
    private final List<Runnable> live = new ArrayList<>();
    private final List<Lock> locks = new ArrayList<>();
    private final List<Cond> conds = new ArrayList<>();
    private final Anim.Every watch;
    private final Anim.Every demo;
    private SetupLedger ledger;
    private String saved = "";
    private final AppPrefs.Sink sink;
    private double[] restore;
    private ScrollView leftScroll;
    private ScrollView middleScroll;
    private ScrollView rightScroll;
    private TextView undoNote;
    private final Runnable clearNote;
    private int step;
    private int mode;
    private int tried;
    private boolean hudKnown;
    private boolean drivingAtShow;
    private boolean demoRunning;
    private int demoNext;
    private long demoStart;
    private long[] demoAt;
    private int[] demoVolume;
    private String demoSignature = "";
    private String chimeNote = "";
    private LinearLayout top;
    private ChoiceRow numbers;
    private String flowKey = "";
    private LinearLayout body;
    private ChoiceRow bottom;
    private TextView skip;
    private TextView next;
    private TextView hint;
    private PreviewTile screenTile;
    private PreviewTile hudTile;

    WizardPage(Context context, AppPrefs prefs, Widgets widgets, ChimePlayer player, boolean first, double[] kept, Host host) {
        this.context = context;
        this.prefs = prefs;
        this.widgets = widgets;
        this.player = player;
        this.first = first;
        this.host = host;
        this.step = Recreate.wizardStep(kept);
        this.mode = 2;
        this.tried = Recreate.wizardTried(kept);
        this.restore = Recreate.wizardOn(kept) ? kept : null;
        this.clearNote = new Runnable() {
            @Override
            public void run() {
                if (undoNote != null) {
                    undoNote.setText("");
                }
            }
        };
        this.sink = new AppPrefs.Sink() {
            @Override
            public void wrote(String key, Object value) {
                if (ledger != null) {
                    ledger.record(key, value);
                }
            }
        };
        prefs.record(sink);
        this.watch = new Anim.Every(Theme.Timing.PAGE_REFRESH, new Runnable() {
            @Override
            public void run() {
                watching();
            }
        });
        this.demo = new Anim.Every(Theme.Timing.CHIME_POLL, new Runnable() {
            @Override
            public void run() {
                demoTick();
            }
        });
        this.ledger = SetupLedger.decode(prefs.wizardBase());
        if (!first) {
            // Opened from Settings on purpose: it never opens by itself later
            prefs.setWizardSeen();
        }
    }

    int step() {
        return step;
    }

    /** What a recreate keeps: the step, the Try a speed choice and the scroll of each column (C3). */
    double[] state(int settingsScroll) {
        return stateOf(first, step, tried, leftScroll == null ? 0 : leftScroll.getScrollY(),
                middleScroll == null ? 0 : middleScroll.getScrollY(), rightScroll == null ? 0 : rightScroll.getScrollY(), settingsScroll);
    }

    /** The state as numbers: all three column scrolls and Settings' scroll under the setup. */
    static double[] stateOf(boolean first, int step, int tried, int left, int middle, int right, int settingsScroll) {
        return Recreate.wizard(true, first, step, tried, new int[] {left, middle, right}, settingsScroll);
    }

    /** The system Back: Not now on the first start, Close from Settings (S150a). */
    void close() {
        leave(false);
    }

    /** The setup is over: this instance's stores are no longer the setup's. */
    void release() {
        prefs.record(null);
    }

    /* ------------------------------------------------------------------ the screen */

    /** The whole setup screen: the top bar, the three columns and the bottom bar. */
    LinearLayout build() {
        LinearLayout root = Ui.column(context);
        root.setBackgroundColor(Theme.pageBg);
        int pad = Ui.dp(context, Theme.PAGE_PAD_DP);
        root.setPadding(pad, pad, pad, pad);
        top = Ui.row(context);
        root.addView(top);
        body = Ui.row(context);
        body.setGravity(Theme.GRAVITY_TOP);
        root.addView(body, Ui.bodyAt(context));
        bottom = new ChoiceRow(context);
        root.addView(bottom, Ui.below(context, -1));
        show(step);
        return root;
    }

    private Map<String, Object> stored() {
        return prefs.snapshot();
    }

    private boolean hudOn() {
        return prefs.hudOn();
    }

    private boolean separate() {
        return !Looks.same(stored());
    }

    private WarningLook look(boolean hud) {
        Map<String, Object> m = stored();
        return hud ? Looks.hud(m) : Looks.screen(m);
    }

    private void ensureLedger() {
        if (ledger == null) {
            ledger = SetupLedger.begin(stored());
            keep();
        }
    }

    /** Keeps the ledger in the preferences, only when its text changed (the write is itself a stored change). */
    private void keep() {
        if (ledger == null) {
            return;
        }
        String text = ledger.encode();
        if (!text.equals(saved)) {
            saved = text;
            prefs.setWizardBase(text);
        }
    }

    private void restart() {
        ledger = SetupLedger.begin(stored());
        saved = "";
        keep();
    }

    /** Shows one step, with its three columns. */
    void show(int to) {
        demoStop("");
        widgets.clear();
        live.clear();
        locks.clear();
        conds.clear();
        step = to;
        screenTile = null;
        hudTile = null;
        chimeNote = "";
        hudKnown = HudWindow.displayFound(context);
        drivingAtShow = DriveService.running();
        if (step >= WizardModel.WHEN) {
            ensureLedger();
            ledger.open(step);
            keep();
            prefs.setWizardStep(step);
        }
        body.removeAllViews();
        int gap = Ui.dp(context, Theme.TARGET_GAP_DP);
        ScrollView left = column();
        leftScroll = left;
        left.addView(explain());
        int[] widths = PageGeometry.wizard(windowDp());
        int explainDp = widths[PageGeometry.WIZ_EXPLAIN];
        int previewDp = widths[PageGeometry.WIZ_PREVIEW];
        body.addView(left, new LinearLayout.LayoutParams(Ui.dp(context, explainDp), -1));
        ScrollView middle = column();
        middleScroll = middle;
        LinearLayout rows = Ui.column(context);
        rows.setPadding(gap, 0, gap, 0);
        rows(rows);
        middle.addView(rows);
        body.addView(middle, new LinearLayout.LayoutParams(0, -1, 1));
        ScrollView right = column();
        rightScroll = right;
        LinearLayout prev = Ui.column(context);
        prev.setPadding(gap, 0, 0, 0);
        preview(prev);
        right.addView(prev);
        body.addView(right, new LinearLayout.LayoutParams(Ui.dp(context, previewDp), -1));
        if (step == WizardModel.START) {
            right.setVisibility(View.GONE);
        }
        flowKey = "";
        topBar();
        bottomBar();
        refresh();
        if (restore != null) {
            // A recreate (day or night, text size) put the setup back on its step: its columns scroll where they were (C3)
            final double[] kept = restore;
            restore = null;
            scrollBack(left, Recreate.wizardScroll(kept, 0));
            scrollBack(middle, Recreate.wizardScroll(kept, 1));
            scrollBack(right, Recreate.wizardScroll(kept, 2));
        }
    }

    /** The window's width in dp, which follows a split screen. */
    private int windowDp() {
        android.util.DisplayMetrics m = context.getResources().getDisplayMetrics();
        return Math.round(m.widthPixels / m.density);
    }

    /** The window's size changed: the explanation and the preview take the widths the geometry gives for it, and the rows keep what is left (F4a). */
    void reflow(int windowDp) {
        if (leftScroll == null || rightScroll == null) {
            return;
        }
        int[] widths = PageGeometry.wizard(windowDp);
        int explainDp = widths[PageGeometry.WIZ_EXPLAIN];
        int previewDp = widths[PageGeometry.WIZ_PREVIEW];
        LinearLayout.LayoutParams explainAt = new LinearLayout.LayoutParams(Ui.dp(context, explainDp), -1);
        LinearLayout.LayoutParams previewAt = new LinearLayout.LayoutParams(Ui.dp(context, previewDp), -1);
        leftScroll.setLayoutParams(explainAt);
        rightScroll.setLayoutParams(previewAt);
    }

    private void scrollBack(final ScrollView s, final int y) {
        s.post(new Runnable() {
            @Override
            public void run() {
                s.setScrollY(y);
            }
        });
    }

    private ScrollView column() {
        ScrollView s = new ScrollView(context);
        s.setDescendantFocusability(Theme.FOCUS_BLOCK_DESCENDANTS);
        return s;
    }

    private void topBar() {
        top.removeAllViews();
        String leaving = step == WizardModel.START && first ? "Not now" : "Close";
        top.addView(Ui.button(context, "‹ " + leaving, false, new Runnable() {
            @Override
            public void run() {
                leave(false);
            }
        }));
        TextView title = Ui.title(context, "Guided setup");
        title.setPadding(Ui.dp(context, Theme.TARGET_GAP_DP), 0, Ui.dp(context, Theme.TARGET_GAP_DP), 0);
        top.addView(title);
        numbers = new ChoiceRow(context);
        top.addView(numbers, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
        numberButtons();
    }

    /** The step numbers along the top: any one jumps there; the one shown is filled. */
    private void numberButtons() {
        List<Integer> flow = WizardModel.flow(hudOn(), separate());
        String key = flow.toString() + step;
        if (key.equals(flowKey)) {
            return;
        }
        flowKey = key;
        numbers.removeAllViews();
        if (step == WizardModel.START) {
            return;
        }
        for (int i = 0; i < flow.size(); i++) {
            final int to = flow.get(i);
            TextView b = Ui.button(context, String.valueOf(i + 1), false, new Runnable() {
                @Override
                public void run() {
                    show(to);
                }
            });
            b.setMinWidth(Ui.dp(context, Theme.APP_TOUCH_DP));
            Ui.mark(context, b, to == step);
            numbers.addView(b);
        }
    }

    private void bottomBar() {
        bottom.removeAllViews();
        skip = null;
        next = null;
        hint = Ui.text(context, "", false, true);
        if (step == WizardModel.START) {
            return;
        }
        bottom.addView(Ui.button(context, "Back", false, new Runnable() {
            @Override
            public void run() {
                show(WizardModel.back(step, hudOn(), separate()));
            }
        }));
        if (step != WizardModel.SUMMARY) {
            skip = Ui.button(context, "Skip", false, new Runnable() {
                @Override
                public void run() {
                    ledger.skip(step);
                    keep();
                    show(WizardModel.next(step, hudOn(), separate()));
                }
            });
            bottom.addView(skip);
        }
        next = Ui.button(context, "", true, new Runnable() {
            @Override
            public void run() {
                if (step == WizardModel.SUMMARY) {
                    finish();
                } else {
                    show(WizardModel.next(step, hudOn(), separate()));
                }
            }
        });
        bottom.addView(next);
        bottom.addView(hint);
    }

    /* ------------------------------------------------------------------ leaving */

    private void leave(boolean finished) {
        demoStop("");
        if (!finished) {
            prefs.setWizardSeen();
        }
        host.leave(finished);
    }

    private void finish() {
        prefs.setWizardDone();
        prefs.setWizardSeen();
        leave(true);
    }

    /** The screen is leaving the front: a test chime and the timers stop at once. */
    void stop() {
        demoStop("");
        watch.stop();
    }

    /* ------------------------------------------------------------------ the explanation column */

    private TextView para(LinearLayout into, String text) {
        TextView t = Ui.text(context, text, false, false);
        into.addView(t, Ui.below(context, -1));
        return t;
    }

    private LinearLayout explain() {
        LinearLayout c = Ui.column(context);
        c.addView(Ui.title(context, step == WizardModel.START ? "Set up your warnings" : WizardModel.NAMES[step]), Ui.cardBelow(context, -1));
        switch (step) {
            case WizardModel.START:
                para(c, "This walks through how the app warns you when you go over the limit: when it warns, how the sign and the "
                        + "screen edge look, the HUD and the chime. Each step explains the setting and shows what it looks and sounds like.");
                para(c, "Steps: When to warn, Sign, Edge, HUD, Chime, then a summary.");
                para(c, "What you choose is saved as you go. Back, Next, Skip or Close never lose it.");
                startButtons(c);
                break;
            case WizardModel.WHEN:
                para(c, "Over-limit warning turns the whole warning on or off.");
                para(c, "Warn above the limit by lets you drive a little over before it warns. 0 warns as soon as you pass the limit. "
                        + "Use km/h for a fixed amount, or % to scale with the limit.");
                para(c, "Minimum time over ignores a short blip, so a brief spike does not start a warning.");
                para(c, "Tap a speed on the right to see what happens at a limit of " + Theme.SAMPLE_LIMIT + " km/h.");
                break;
            case WizardModel.SIGN:
                para(c, "Start from a look sets the whole warning to Standard, Calm or Loud in one tap. Every setting below can still be "
                        + "changed afterwards.");
                para(c, "Sign colour: the idle sign already has a red ring, so Red ring and None look the same.");
                para(c, "Sign motion makes the sign pulse or shake. Sign size makes the number or the sign larger while it warns. Glow "
                        + "adds a soft halo round the ring. Border draws a frame round the sign.");
                break;
            case WizardModel.EDGE:
                para(c, "The screen edge lights up along the screen while you are over the limit, so you see it without looking at the sign.");
                para(c, "Edge where picks the places, or Off for none. Style, strength and colour work only while an edge is on. Corners "
                        + "and Whole screen ignore the style.");
                break;
            case WizardModel.HUD:
                para(c, "The HUD is the display in front of the driver. HUD sign turns its sign on or off.");
                para(c, "HUD warning: Same as screen uses the screen's look; Separate gives the HUD its own look, set in the next step.");
                para(c, "HUD blink makes the HUD sign blink while it warns.");
                break;
            case WizardModel.HUD_LOOK:
                para(c, "The HUD has its own look now. It starts as a copy of the screen look.");
                para(c, "Edge where sets where the HUD's edge shows. Its style, strength and colour stay on Settings › Speed limit › Edge, HUD tab.");
                break;
            case WizardModel.CHIME_STEP:
                para(c, "The chime plays a sound while you are over the limit. It is off until you turn it on: nothing is switched on for you.");
                para(c, "Tap a sound to choose it, then press Play to hear it. Repeat plays it again after the gap while you stay over. "
                        + "Length and Gap set how long each chime is and the wait between chimes. Volume is the chime's own level.");
                para(c, "Plays on: Navigation lowers the music under the chime; Warning uses the alarm volume. Rising volume gets louder "
                        + "the further over the warning point you go.");
                break;
            default:
                para(c, "This is what you chose. Change opens a step again. Undo all changes puts back what this setup changed.");
                break;
        }
        if (step != WizardModel.START && step != WizardModel.SUMMARY) {
            final TextView now = Ui.text(context, "", true, false);
            c.addView(now, Ui.below(context, -1));
            live.add(new Runnable() {
                @Override
                public void run() {
                    now.setText("Now: " + WizardModel.words(step, stored()));
                }
            });
        }
        return c;
    }

    /* ------------------------------------------------------------------ the rows column */

    private void add(LinearLayout into, View v) {
        into.addView(v, Ui.cardBelow(context, -1));
    }

    /** A row that is hidden while {@code cond} is false (SS9). */
    private void gated(LinearLayout into, View row, Cond cond) {
        Lock w = new Lock(context);
        w.addView(row);
        locks.add(w);
        conds.add(cond);
        add(into, w);
    }

    private LinearLayout lookRow(String label, String sub, String[] names, final boolean hud, final Index index, final Change change) {
        return widgets.pick(label, sub, names, null, null, new Widgets.Value() {
            @Override
            public long get() {
                return index.of(look(hud));
            }
        }, LOOK_KEYS, new Widgets.Apply() {
            @Override
            public void to(long v) {
                prefs.storeLooks(Looks.setLook(stored(), hud, change.to(look(hud), (int) v)));
            }
        });
    }

    private static int flag(boolean on) {
        return on ? 1 : 0;
    }

    private void rows(LinearLayout c) {
        switch (step) {
            case WizardModel.START:
                startRows(c);
                break;
            case WizardModel.WHEN:
                whenRows(c);
                break;
            case WizardModel.SIGN:
                lookChips(c);
                signRows(c, false);
                break;
            case WizardModel.EDGE:
                edgeRows(c, false);
                break;
            case WizardModel.HUD:
                hudRows(c);
                break;
            case WizardModel.HUD_LOOK:
                signRows(c, true);
                edgeWhere(c, true);
                break;
            case WizardModel.CHIME_STEP:
                chimeRows(c);
                break;
            default:
                summaryRows(c);
                break;
        }
    }

    private void startButtons(LinearLayout c) {
        WrapRow r = new WrapRow(context);
        r.addView(Ui.button(context, "Start", true, new Runnable() {
            @Override
            public void run() {
                restart();
                show(WizardModel.WHEN);
            }
        }));
        final int resume = WizardModel.validStep(prefs.wizardStep());
        if (resume != WizardModel.START) {
            r.addView(Ui.button(context, "Continue: " + WizardModel.NAMES[resume], false, new Runnable() {
                @Override
                public void run() {
                    ensureLedger();
                    show(resume);
                }
            }));
        }
        r.addView(Ui.button(context, first ? "Not now" : "Close", false, new Runnable() {
            @Override
            public void run() {
                leave(false);
            }
        }));
        add(c, r);
    }

    private void startRows(LinearLayout c) {
        startTips(c);
    }

    /** Animated gesture tips shown on the Guided setup starting page (2x2 equal-height cards). */
    private void startTips(LinearLayout c) {
        c.addView(Ui.title(context, "Quick gesture tips"), Ui.cardBelow(context, -1));
        int[] kinds = {WizardTipView.CAMERA, WizardTipView.QUICK, WizardTipView.JIGGLE, WizardTipView.POWER};
        String[] titles = {
            "Double-tap speed limit sign",
            "Double-tap Quick button",
            "Tap & hold speed limit sign",
            "Tap Power bar or meter"
        };
        String[] subs = {
            "Marks a speed camera at your current location.",
            "Opens Zker Hub Link from any screen. Single tap opens Quick panel.",
            "Unlocks it to drag anywhere (it jiggles while unlocked).",
            "Minimize to a slim bar, restore, or open Settings."
        };
        int gap = Ui.dp(context, Theme.TARGET_GAP_DP);
        for (int i = 0; i < kinds.length; i += 2) {
            LinearLayout row = Ui.row(context);
            row.setGravity(Theme.GRAVITY_TOP);
            for (int j = 0; j < 2 && i + j < kinds.length; j++) {
                LinearLayout card = Ui.card(context);
                card.addView(new WizardTipView(context, kinds[i + j]), new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
                card.addView(Ui.text(context, titles[i + j], true, false), Ui.below(context, -1));
                card.addView(Ui.text(context, subs[i + j], false, true), Ui.below(context, -1));
                LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, -1, 1);
                if (j > 0) {
                    at.leftMargin = gap;
                }
                row.addView(card, at);
            }
            add(c, row);
        }
    }

    private void whenRows(LinearLayout c) {
        add(c, widgets.toggle("Over-limit warning", "", SettingsCodec.MASTER, new Widgets.Value() {
            @Override
            public long get() {
                return flag(prefs.settings().masterOn);
            }
        }));
        add(c, widgets.choice("Margin mode", "", SettingsCodec.MARGIN_PERCENT, new long[] {0, 1}, new String[] {"km/h", "%"},
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return flag(prefs.settings().marginPercent);
                    }
                }, true));
        add(c, widgets.stepper("Warn above limit +", "0 to 20, in the unit above", SettingsCodec.MARGIN, 0, Theme.MARGIN_MAX, 1,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().margin;
                    }
                }, new Widgets.Show() {
                    @Override
                    public String get() {
                        Settings s = prefs.settings();
                        return s.margin + (s.marginPercent ? " %" : " km/h");
                    }
                }));
        add(c, widgets.stepper("Minimum time over", "Before it warns", SettingsCodec.MIN_TIME, 0, Theme.MIN_TIME_MAX_S * Theme.MS_PER_S,
                Theme.MS_PER_S, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().minTimeMs;
                    }
                }, new Widgets.Show() {
                    @Override
                    public String get() {
                        return Widgets.secondsText(prefs.settings().minTimeMs);
                    }
                }));
    }

    /** Standard, Calm, Loud and the saved looks: one tap sets the screen look (and the HUD's while it follows the screen). */
    private void lookChips(LinearLayout c) {
        List<String> names = Looks.names(stored());
        add(c, widgets.pick("Start from a look", "Sets every sign and edge choice at once", names.toArray(new String[0]), null, null,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return Looks.names(stored()).indexOf(Looks.activeName(stored()));
                    }
                }, LOOK_KEYS, new Widgets.Apply() {
                    @Override
                    public void to(long v) {
                        Looks.Entry e = Looks.all(stored()).get((int) v);
                        prefs.storeLooks(Looks.setLook(stored(), false, e.screen));
                    }
                }));
    }

    private void signRows(LinearLayout c, final boolean hud) {
        add(c, lookRow("Sign colour", "", WizardModel.COLOUR_NAMES, hud, new Index() {
            @Override
            public int of(WarningLook l) {
                return l.colour.ordinal();
            }
        }, new Change() {
            @Override
            public WarningLook to(WarningLook l, int i) {
                return l.toBuilder().colour(WarningLook.Colour.values()[i]).build();
            }
        }));
        add(c, lookRow("Sign motion", "", WizardModel.MOTION_NAMES, hud, new Index() {
            @Override
            public int of(WarningLook l) {
                return l.motion.ordinal();
            }
        }, new Change() {
            @Override
            public WarningLook to(WarningLook l, int i) {
                return l.toBuilder().motion(WarningLook.Motion.values()[i]).build();
            }
        }));
        add(c, lookRow("Sign size", "", WizardModel.SIZE_NAMES, hud, new Index() {
            @Override
            public int of(WarningLook l) {
                return l.size.ordinal();
            }
        }, new Change() {
            @Override
            public WarningLook to(WarningLook l, int i) {
                return l.toBuilder().size(WarningLook.Size.values()[i]).build();
            }
        }));
        add(c, lookRow("Sign glow", "", new String[] {"None", "Glow"}, hud, new Index() {
            @Override
            public int of(WarningLook l) {
                return flag(l.glow);
            }
        }, new Change() {
            @Override
            public WarningLook to(WarningLook l, int i) {
                return l.toBuilder().glow(i != 0).build();
            }
        }));
        gated(c, widgets.sliderOf("Glow strength", "How strongly and how far the ring glows outward", Theme.GLOW_STRENGTH_MIN, Theme.PERCENT,
                Theme.GLOW_STRENGTH_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.glowStrength();
                    }
                }, new String[] {SettingsCodec.GLOW_STRENGTH}, new Widgets.Apply() {
                    @Override
                    public void to(long v) {
                        prefs.putNumber(SettingsCodec.GLOW_STRENGTH, v);
                    }
                }, Widgets.fixed(Theme.GLOW_STRENGTH_DEFAULT), Widgets.withUnit(" %")), new Cond() {
                    @Override
                    public boolean on() {
                        return look(hud).glow;
                    }
                });
        add(c, lookRow("Border", "", new String[] {"None", "Border"}, hud, new Index() {
            @Override
            public int of(WarningLook l) {
                return flag(l.border);
            }
        }, new Change() {
            @Override
            public WarningLook to(WarningLook l, int i) {
                return l.toBuilder().border(i != 0).build();
            }
        }));
    }

    /** Edge where: Off or one of the eight places. */
    private void edgeWhere(LinearLayout c, boolean hud) {
        String[] names = new String[WizardModel.WHERE_NAMES.length + 1];
        names[0] = "Off";
        for (int i = 0; i < WizardModel.WHERE_NAMES.length; i++) {
            names[i + 1] = WizardModel.WHERE_NAMES[i];
        }
        add(c, lookRow("Edge where", "", names, hud, new Index() {
            @Override
            public int of(WarningLook l) {
                return l.edge ? l.where.ordinal() + 1 : 0;
            }
        }, new Change() {
            @Override
            public WarningLook to(WarningLook l, int i) {
                return i == 0 ? l.toBuilder().edge(false).build() : l.toBuilder().edge(true).where(WarningLook.Where.values()[i - 1]).build();
            }
        }));
    }

    private void edgeRows(LinearLayout c, final boolean hud) {
        edgeWhere(c, hud);
        gated(c, lookRow("Edge style", "", WizardModel.STYLE_NAMES, hud, new Index() {
            @Override
            public int of(WarningLook l) {
                return l.style.ordinal();
            }
        }, new Change() {
            @Override
            public WarningLook to(WarningLook l, int i) {
                return l.toBuilder().style(WarningLook.Style.values()[i]).build();
            }
        }), new Cond() {
            @Override
            public boolean on() {
                WarningLook l = look(hud);
                return l.edge && l.where != WarningLook.Where.CORNERS && l.where != WarningLook.Where.WHOLE;
            }
        });
        gated(c, widgets.sliderOf("Edge strength", "Depth, line thickness or band width, by style", Theme.EDGE_STRENGTH_MIN,
                Theme.EDGE_STRENGTH_MAX, Theme.EDGE_STRENGTH_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return look(hud).strength;
                    }
                }, LOOK_KEYS, new Widgets.Apply() {
                    @Override
                    public void to(long v) {
                        prefs.storeLooks(Looks.setLook(stored(), hud, look(hud).toBuilder().strength((int) v).build()));
                    }
                }, Widgets.fixed(WarningLook.DEFAULT.strength), Widgets.withUnit(" %")), new Cond() {
                    @Override
                    public boolean on() {
                        return look(hud).edge;
                    }
                });
        gated(c, lookRow("Edge colour", "", WizardModel.EDGE_COLOUR_NAMES, hud, new Index() {
            @Override
            public int of(WarningLook l) {
                return l.edgeColour.ordinal();
            }
        }, new Change() {
            @Override
            public WarningLook to(WarningLook l, int i) {
                return l.toBuilder().edgeColour(WarningLook.EdgeColour.values()[i]).build();
            }
        }), new Cond() {
            @Override
            public boolean on() {
                return look(hud).edge;
            }
        });
        gated(c, widgets.note(Theme.EDGE_POLICE_NOTICE), new Cond() {
            @Override
            public boolean on() {
                return look(hud).edge;
            }
        });
    }

    private void hudRows(LinearLayout c) {
        if (!hudKnown) {
            add(c, widgets.note("No HUD display found: your choices are kept and used when one appears."));
        }
        add(c, widgets.toggle("HUD sign", "", SettingsCodec.HUD_ON, new Widgets.Value() {
            @Override
            public long get() {
                return flag(prefs.hudOn());
            }
        }));
        gated(c, widgets.pick("HUD warning", "Same as screen: one change sets both. Separate: the HUD has its own choices.",
                new String[] {"Same as screen", "Separate"}, null, null, new Widgets.Value() {
                    @Override
                    public long get() {
                        return flag(separate());
                    }
                }, new String[] {SettingsCodec.LOOK_SAME, SettingsCodec.LOOK_HUD}, new Widgets.Apply() {
                    @Override
                    public void to(long v) {
                        prefs.storeLooks(Looks.setSame(stored(), v == 0));
                    }
                }), new Cond() {
                    @Override
                    public boolean on() {
                        return hudOn();
                    }
                });
        gated(c, lookRow("HUD blink", "", new String[] {"None", "Blink"}, true, new Index() {
            @Override
            public int of(WarningLook l) {
                return flag(l.blink);
            }
        }, new Change() {
            @Override
            public WarningLook to(WarningLook l, int i) {
                return l.toBuilder().blink(i != 0).build();
            }
        }), new Cond() {
            @Override
            public boolean on() {
                return hudOn();
            }
        });
    }

    private void chimeRows(LinearLayout c) {
        add(c, widgets.toggle("Chime", "Sound when over the limit. Off until you turn it on.", SettingsCodec.CHIME_ON, new Widgets.Value() {
            @Override
            public long get() {
                return flag(prefs.settings().chimeOn);
            }
        }));
        add(c, widgets.choice("Sound", "Tap to choose; press Play on the right to hear it", SettingsCodec.CHIME_SOUND, ChimeCatalogue.chipIds(), ChimeCatalogue.chipNames(),
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().chimeSound;
                    }
                }, false));
        add(c, widgets.choice("Repeat", "", SettingsCodec.CHIME_REPEAT, new long[] {0, 1}, new String[] {"Once", "Repeat while over"},
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return flag(prefs.settings().chimeRepeat);
                    }
                }, true));
        add(c, widgets.slider("Length of each chime", "", SettingsCodec.CHIME_LENGTH, Theme.CHIME_LENGTH_MIN, Theme.CHIME_LENGTH_MAX,
                Theme.CHIME_LENGTH_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().chimeLengthMs;
                    }
                }, Widgets.fixed(Settings.defaults().chimeLengthMs), Widgets.asSeconds()));
        add(c, widgets.slider("Gap between chimes", "", SettingsCodec.CHIME_GAP, Theme.CHIME_GAP_MIN, Theme.CHIME_GAP_MAX,
                Theme.CHIME_GAP_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().chimeGapMs;
                    }
                }, Widgets.fixed(Settings.defaults().chimeGapMs), Widgets.asSeconds()));
        add(c, widgets.slider("Volume", "", SettingsCodec.VOLUME, Theme.VOLUME_MIN, Theme.VOLUME_MAX, Theme.VOLUME_STEP,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().volume;
                    }
                }, Widgets.fixed(Settings.defaults().volume), Widgets.withUnit(" %")));
        add(c, widgets.choice("Plays on", "Navigation lowers the music under the chime. Warning uses the alarm volume.",
                SettingsCodec.CHIME_CHANNEL, new long[] {Settings.CHANNEL_NAVIGATION, Settings.CHANNEL_WARNING},
                new String[] {"Navigation", "Warning"}, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().chimeChannel;
                    }
                }, false));
        add(c, widgets.toggle("Rising volume", "Louder the further over", SettingsCodec.RISING, new Widgets.Value() {
            @Override
            public long get() {
                return flag(prefs.settings().rising);
            }
        }));
        gated(c, widgets.slider("Start", "Rising volume at the warning point", SettingsCodec.RISING_START, Theme.VOLUME_MIN, Theme.VOLUME_MAX,
                Theme.VOLUME_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().risingStart;
                    }
                }, Widgets.fixed(Settings.defaults().risingStart), Widgets.withUnit(" %")), rising());
        gated(c, widgets.slider("Max", "Rising volume at its loudest", SettingsCodec.RISING_MAX, Theme.VOLUME_MIN, Theme.VOLUME_MAX,
                Theme.VOLUME_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().risingMax;
                    }
                }, Widgets.fixed(Settings.defaults().risingMax), Widgets.withUnit(" %")), rising());
        gated(c, widgets.slider("Full at +", "Km/h over the warning point at which it is loudest", SettingsCodec.RISING_AT,
                Theme.RISING_AT_MIN, Theme.RISING_AT_MAX, 1, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.settings().risingAt;
                    }
                }, Widgets.fixed(Settings.defaults().risingAt), Widgets.withUnit(" km/h")), rising());
    }

    private Cond rising() {
        return new Cond() {
            @Override
            public boolean on() {
                return prefs.settings().rising;
            }
        };
    }

    /* ------------------------------------------------------------------ the summary */

    private void summaryRows(final LinearLayout c) {
        final LinearLayout cards = Ui.column(context);
        add(c, cards);
        live.add(new Runnable() {
            @Override
            public void run() {
                cards.removeAllViews();
                for (int s : WizardModel.flow(hudOn(), separate())) {
                    if (s != WizardModel.SUMMARY) {
                        cards.addView(card(s), Ui.below(context, -1));
                    }
                }
            }
        });
        undoNote = Ui.text(context, "", false, true);
        add(c, undoNote);
        ChoiceRow r = new ChoiceRow(context);
        r.addView(Ui.button(context, "Undo all changes from this setup", false, new Runnable() {
            @Override
            public void run() {
                undoAll();
            }
        }));
        r.addView(Ui.button(context, "Open Settings", false, new Runnable() {
            @Override
            public void run() {
                demoStop("");
                prefs.setWizardSeen();
                host.openSettings();
            }
        }));
        add(c, r);
    }

    private View card(final int s) {
        Map<String, Object> m = stored();
        Map<String, Object> base = ledger.baseMap();
        WizardModel.Tag tag = WizardModel.tag(ledger.opened(s), ledger.skipped(s), WizardModel.changed(s, base, m));
        LinearLayout card = Ui.card(context);
        ChoiceRow line = new ChoiceRow(context).pushLast();
        LinearLayout head = Ui.column(context);
        head.addView(Ui.text(context, WizardModel.NAMES[s] + " · " + tag.text, true, false));
        head.addView(Ui.text(context, WizardModel.words(s, m), false, true));
        line.addView(head);
        line.addView(Ui.button(context, "Change", false, new Runnable() {
            @Override
            public void run() {
                show(s);
            }
        }));
        card.addView(line, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        return card;
    }

    /** Puts back what this setup changed and still holds; the Saved pill's Undo puts it as it was (S135a O8, S150 P6). */
    private void undoAll() {
        ensureLedger();
        Map<String, Object> writes = ledger.undoAll(stored());
        String note = WizardModel.undoNote(writes);
        if (!note.isEmpty()) {
            // Nothing the setup wrote is left to put back: said for the Saved pill's time
            undoNote.setText(note);
            Anim.cancel(clearNote);
            Anim.after(Theme.Timing.TOAST, clearNote);
            return;
        }
        widgets.changing("Undo all changes", writes.keySet().toArray(new String[0]));
        // The put-back is not a control of the setup: it is not recorded as one
        prefs.record(null);
        prefs.restore(writes);
        prefs.record(sink);
        keep();
        widgets.refreshAll();
        refresh();
    }

    /* ------------------------------------------------------------------ the preview column */

    private PreviewTile tile(LinearLayout into, boolean hud) {
        PreviewTile t = new PreviewTile(context, hud);
        into.addView(t, Ui.tile(context, Ui.dp(context, Theme.PREVIEW_COL_TILE_DP)));
        return t;
    }

    private void preview(LinearLayout c) {
        final TextView real = Ui.text(context, "A real warning is showing on the rail and the HUD. The pictures here are only a preview.",
                false, true);
        c.addView(real, Ui.below(context, -1));
        live.add(new Runnable() {
            @Override
            public void run() {
                real.setVisibility(DriveService.warningShown() ? View.VISIBLE : View.GONE);
            }
        });
        switch (step) {
            case WizardModel.WHEN:
                screenTile = tile(c, false);
                speedPreview(c);
                break;
            case WizardModel.SIGN:
                screenTile = tile(c, false);
                stateButtons(c);
                break;
            case WizardModel.EDGE:
                screenTile = tile(c, false);
                break;
            case WizardModel.HUD:
            case WizardModel.HUD_LOOK:
                hudTile = tile(c, true);
                if (!hudKnown) {
                    c.addView(Ui.text(context, "No HUD found: this is how it would look.", false, true), Ui.below(context, -1));
                }
                break;
            case WizardModel.CHIME_STEP:
                chimePreview(c);
                break;
            case WizardModel.SUMMARY:
                screenTile = tile(c, false);
                hudTile = tile(c, true);
                break;
            case WizardModel.START:
                break;
            default:
                screenTile = tile(c, false);
                hudTile = tile(c, true);
                break;
        }
    }

    /** Normal, Over (not yet) and Warning: they change the picture only; nothing is stored. */
    private void stateButtons(LinearLayout c) {
        final ChoiceRow r = new ChoiceRow(context);
        String[] names = {"Normal", "Over, not yet", "Warning"};
        final List<TextView> buttons = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            final int to = i;
            TextView b = Ui.button(context, names[i], false, new Runnable() {
                @Override
                public void run() {
                    mode = to;
                    refresh();
                }
            });
            buttons.add(b);
            r.addView(b);
        }
        add(c, r);
        live.add(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < buttons.size(); i++) {
                    Ui.mark(context, buttons.get(i), i == mode);
                }
            }
        });
    }

    private int point() {
        Settings s = prefs.settings();
        return WarningEngine.threshold(Theme.SAMPLE_LIMIT, s.marginPercent, s.margin);
    }

    /** The Try a speed buttons, the state in words and the warning point at other limits. */
    private void speedPreview(LinearLayout c) {
        add(c, widgets.note("Try a speed (limit " + Theme.SAMPLE_LIMIT + " km/h)"));
        final ChoiceRow r = new ChoiceRow(context);
        add(c, r);
        final TextView words = Ui.text(context, "", true, false);
        add(c, words);
        final TextView limits = Ui.text(context, "", false, true);
        add(c, limits);
        live.add(new Runnable() {
            @Override
            public void run() {
                Settings s = prefs.settings();
                int[] speeds = WizardModel.speeds(Theme.SAMPLE_LIMIT, s.marginPercent, s.margin);
                if (tried < 0 || !contains(speeds, tried)) {
                    tried = speeds[speeds.length - 2 >= 0 ? speeds.length - 2 : 0];
                }
                r.removeAllViews();
                for (final int v : speeds) {
                    TextView b = Ui.button(context, v + " km/h", false, new Runnable() {
                        @Override
                        public void run() {
                            tried = v;
                            refresh();
                        }
                    });
                    Ui.mark(context, b, v == tried);
                    r.addView(b);
                }
                int state = WizardModel.speedState(tried, Theme.SAMPLE_LIMIT, point());
                mode = s.masterOn ? state : 0;
                words.setText(s.masterOn ? WizardModel.speedWords(state, s.minTimeMs) : "The over-limit warning is off: nothing flashes.");
                StringBuilder b = new StringBuilder("Your warning point at other limits:");
                for (int limit : Theme.WIZ_EXAMPLE_LIMITS) {
                    b.append("\n").append("Limit ").append(limit).append(": warns above ")
                            .append(WarningEngine.threshold(limit, s.marginPercent, s.margin)).append(" km/h");
                }
                limits.setText(b.toString());
            }
        });
    }

    private static boolean contains(int[] a, int v) {
        for (int x : a) {
            if (x == v) {
                return true;
            }
        }
        return false;
    }

    /* ------------------------------------------------------------------ the chime preview */

    private void chimePreview(LinearLayout c) {
        final TextView once = Ui.button(context, "▶ Play once", true, new Runnable() {
            @Override
            public void run() {
                playOnce();
            }
        });
        final TextView warn = Ui.button(context, "▶ Play as a warning", false, new Runnable() {
            @Override
            public void run() {
                playAsWarning();
            }
        });
        ChoiceRow r = new ChoiceRow(context);
        r.addView(once);
        r.addView(warn);
        add(c, r);
        final TextView line = Ui.text(context, "", true, false);
        add(c, line);
        final TextView timeline = Ui.text(context, "", false, true);
        add(c, timeline);
        live.add(new Runnable() {
            @Override
            public void run() {
                Settings s = prefs.settings();
                boolean held = player.warningPlaying();
                Ui.enable(once, !held);
                Ui.enable(warn, !held);
                once.setText(player.testPlaying() && !demoRunning ? "■ Stop" : "▶ Play once");
                warn.setText(demoRunning ? "■ Stop" : "▶ Play as a warning");
                String text = held ? "A real warning chime is playing; the test waits." : chimeNote;
                if (text.isEmpty()) {
                    text = s.chimeRepeat ? "Plays " + WizardModel.chimeCount(s) + " chimes with your gap." : "Plays one chime.";
                }
                line.setText(text);
                long[] at = WizardModel.chimeStarts(s);
                int[] vol = WizardModel.chimeVolumes(s);
                StringBuilder b = new StringBuilder(s.chimeChannel == Settings.CHANNEL_NAVIGATION ? "Plays on Navigation." : "Plays on Warning.");
                for (int i = 0; i < at.length; i++) {
                    b.append("\n").append("Chime ").append(i + 1).append(" at ").append(Widgets.secondsText(at[i])).append(", ")
                            .append(vol[i]).append(" %");
                }
                timeline.setText(b.toString());
            }
        });
    }

    private void playOnce() {
        boolean was = player.testPlaying() && !demoRunning;
        demoStop("");
        if (was) {
            refresh();
            return;
        }
        if (player.warningPlaying()) {
            refresh();
            return;
        }
        player.preview();
        chimeNote = prefs.settings().chimeOn ? "" : "The chime is off: this is only a test.";
        demoSignature = WizardModel.chimeSignature(prefs.settings());
        demo.start();
        refresh();
    }

    private void playAsWarning() {
        if (demoRunning) {
            demoStop("");
            refresh();
            return;
        }
        demoStop("");
        if (player.warningPlaying()) {
            refresh();
            return;
        }
        Settings s = prefs.settings();
        demoAt = WizardModel.chimeStarts(s);
        demoVolume = WizardModel.chimeVolumes(s);
        demoSignature = WizardModel.chimeSignature(s);
        demoNext = 0;
        demoStart = Anim.now();
        demoRunning = true;
        chimeNote = s.chimeOn ? "" : "The chime is off: this is only a test.";
        drivingAtShow = DriveService.running();
        demo.start();
        demoTick();
        refresh();
    }

    /** Ends a test chime and its pending chimes; a real warning chime goes on. {@code note} is shown on the chime line. */
    private void demoStop(String note) {
        boolean was = demoRunning || player.testPlaying();
        demo.stop();
        demoRunning = false;
        if (was) {
            player.stopPreview();
        }
        if (was || !note.isEmpty()) {
            chimeNote = note;
        }
    }

    /** One tick of a test: plays the chimes that are due, and ends the test on any reason to (the change of a setting, a real chime, driving). */
    private void demoTick() {
        Settings s = prefs.settings();
        if (!WizardModel.chimeSignature(s).equals(demoSignature)) {
            demoStop("Press Play to hear the new one.");
            refresh();
            return;
        }
        if (DriveService.running() != drivingAtShow) {
            demoStop("");
            refresh();
            return;
        }
        if (!demoRunning) {
            if (!player.testPlaying()) {
                demo.stop();
                refresh();
            }
            return;
        }
        long since = Anim.now() - demoStart;
        while (demoNext < demoAt.length && since >= demoAt[demoNext]) {
            if (!player.previewAt(demoVolume[demoNext])) {
                demoStop("A real warning chime came first.");
                refresh();
                return;
            }
            demoNext++;
        }
        if (demoNext >= demoAt.length && !player.testPlaying()) {
            demoStop("");
            refresh();
        }
    }

    /* ------------------------------------------------------------------ keeping the screen true to the stored values */

    /** Called on every stored change and every page refresh: the rows are refreshed by the screen; this redraws the rest. */
    void refresh() {
        if (body == null) {
            return;
        }
        watch.start();
        Map<String, Object> m = stored();
        if (ledger != null) {
            ledger.settle(step, m);
            keep();
        }
        if (!WizardModel.inUse(step, hudOn(), separate())) {
            show(WizardModel.back(step, hudOn(), separate()));
            return;
        }
        int glow = prefs.glowStrength();
        boolean restyle = glow != Theme.glowPct;
        Theme.glowPct = glow;
        for (int i = 0; i < locks.size(); i++) {
            locks.get(i).set(!conds.get(i).on());
        }
        for (Runnable r : live) {
            r.run();
        }
        if (restyle) {
            if (screenTile != null) {
                screenTile.restyle();
            }
            if (hudTile != null) {
                hudTile.restyle();
            }
        }
        if (screenTile != null) {
            screenTile.show(sign(Looks.screen(m)));
        }
        if (hudTile != null) {
            hudTile.show(sign(Looks.hud(m)));
        }
        if (next != null) {
            next.setText(step == WizardModel.SUMMARY ? "Finish" : WizardModel.next(step, hudOn(), separate()) == WizardModel.SUMMARY
                    ? "Next: summary" : "Next");
        }
        if (skip != null && ledger != null) {
            boolean changed = WizardModel.changed(step, ledger.baseMap(), m);
            skip.setVisibility(WizardModel.skipShown(changed) ? View.VISIBLE : View.GONE);
            hint.setText(changed ? "Saved." : "");
        }
        numberButtons();
    }

    private SignState sign(WarningLook look) {
        String text = String.valueOf(Theme.SAMPLE_LIMIT);
        if (mode == 0) {
            return new SignState(text, 0, 0, false, false, 0, look, false, 0);
        }
        if (mode == 1) {
            return new SignState(text, 0, 0, false, false, 1, look, false, 0);
        }
        return new SignState(text, 1, 0, false, false, 1, look, false, 1);
    }

    /** The slow tick: a real warning starting or ending, the HUD display, and the drive starting or stopping. */
    private void watching() {
        if (DriveService.running() != drivingAtShow) {
            demoStop("");
            drivingAtShow = DriveService.running();
        }
        hudKnown = HudWindow.displayFound(context);
        refresh();
    }
}
