package com.zkerhub.link.app;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;
import java.util.Map;

/**
 * The Visual warning page of Settings (DECISIONS S64 Q6, Q13 to Q15, S73 G6, G9, S83, refuter-87 K44 to K53): one row per group of
 * the warning look in the mockup's words (A Sign colour, B Sign motion, C Edge, D Sign size and glow, E Border, F Blink), a
 * switch between the same look on the HUD and a separate one, the Screen and HUD tabs while it is separate, the edge strength
 * slider, and the saved looks. The tiles and the Preview button are in the Settings preview column, which hands them to
 * {@link #attach}. A change is stored at once through {@link Looks}, so the running drive shows it within a second. Preview is
 * made-up warning for the tiles only ({@link LookPreview}): it opens no window and sends no event to the engine, and the page's
 * one frame loop runs only while it runs. The HUD tab is dimmed, with a note, when no HUD display is found; its values are kept.
 */
final class VisualPage {
    private static final String[] KEYS = {SettingsCodec.LOOK_SCREEN, SettingsCodec.LOOK_HUD};
    private static final String[] NONE_GLOW = {"None", "Glow"};
    private static final String[] OFF_ON = {"Off", "On"};

    /** Which option of a group a look has now. */
    private interface Index {
        int of(WarningLook look);
    }

    /** The look with one group set to an option. */
    private interface Change {
        WarningLook to(WarningLook look, int index);
    }

    private final Context context;
    private final AppPrefs prefs;
    private final Widgets widgets;
    private final LookPreview preview;
    private final Anim.Frames frames;
    /** The level a "fade to" slider of the Sign page is showing on the screen tile (sign-fade O19). */
    private final FadeSample sample = new FadeSample();
    private final Anim.Frames sampleFrames = new Anim.Frames(new Runnable() {
        @Override
        public void run() {
            sampleFrame();
        }
    });
    /** The Number change Preview on the Sign page's tiles (sign-roll SR5): a tap plays it, the same loop as the sample runs it. */
    private final RollSample rollSample = new RollSample();
    /** The Limit change Preview on the same tiles (7 Dec list h): the limit steps up and down through the owner's roll and fade. */
    private final LimitDemo limitDemo = new LimitDemo();
    private boolean demoDriving;
    private TextView limitButton;
    private TextView limitNote;
    private PreviewTile screenTile;
    private PreviewTile hudTile;
    private ChoiceRow saved;
    /** The saved looks as choices (Start from a look), and the Delete buttons under the Saved looks row. */
    private ChoiceRow used;
    private ChoiceRow deletes;
    /** The Sign page's one-line summary of the open look (O1). */
    private TextView nowLine;
    private String savedKey = "";
    private TextView previewButton;
    private View hudSwitch;
    private final HudRun hudRun;
    private TextView note;
    private TextView saveNote;
    private TextView screenTab;
    private TextView hudTab;
    private LinearLayout tabs;
    private LinearLayout panel;
    private boolean onHud;
    private boolean hudFound;
    private int section;

    VisualPage(Context context, AppPrefs prefs, Widgets widgets) {
        this.context = context;
        this.prefs = prefs;
        this.widgets = widgets;
        this.preview = new LookPreview(new Anim.Clock() {
            @Override
            public long now() {
                return Anim.now();
            }
        }, new ChimePlayer(context), new LookPreview.World() {
            @Override
            public boolean warning() {
                return DriveService.warningShown();
            }

            @Override
            public boolean driving() {
                return DriveService.running();
            }
        });
        this.frames = new Anim.Frames(new Runnable() {
            @Override
            public void run() {
                frame();
            }
        });
        this.hudRun = new HudRun(new HudStage(context, prefs));
    }

    /** Takes the tiles and the Preview button of the preview column, which the Settings screen builds with the screen. */
    void attach(PreviewTile screen, PreviewTile hud, TextView button, View hudSwitchRow) {
        screenTile = screen;
        hudTile = hud;
        previewButton = button;
        hudSwitch = hudSwitchRow;
        sync();
    }

    private Map<String, Object> stored() {
        return prefs.snapshot();
    }

    /** The look the rows edit: the HUD's own look on the HUD tab (only while the HUD has its own), else the screen look. */
    private WarningLook edited() {
        Map<String, Object> m = stored();
        return onHud && !Looks.same(m) ? Looks.hud(m) : Looks.screen(m);
    }

    private void set(WarningLook look) {
        prefs.storeLooks(Looks.setLook(stored(), onHud, look));
        refresh();
    }

    private LinearLayout group(String label, String sub, String[] names, Widgets.Name name, int[] dots, final Index index,
            final Change change) {
        return widgets.pick(label, sub, names, name, dots, new Widgets.Value() {
            @Override
            public long get() {
                return index.of(edited());
            }
        }, KEYS, new Widgets.Apply() {
            @Override
            public void to(long value) {
                set(change.to(edited(), (int) value));
            }
        });
    }

    private static int flag(boolean on) {
        return on ? 1 : 0;
    }

    /** The rows of one look page: {@code SettingsPages.SIGN} or {@code EDGE}. The Same or Separate switch and the Screen and HUD tabs are on both, bound to the same keys. The Sign page also holds the saved looks (Colours was folded into it, D-A). */
    LinearLayout build(int which) {
        section = which;
        // Leaving the page, a Reset or an Undo builds the page again: the Number change Preview ends
        rollSample.stop();
        limitDemo.stop();
        hudFound = HudWindow.displayFound(context);
        if (!hudFound || Looks.same(stored())) {
            onHud = false;
        }
        LinearLayout page = Ui.column(context);

        saved = new ChoiceRow(context);
        used = new ChoiceRow(context);
        deletes = new ChoiceRow(context);
        saveNote = Ui.quiet(context);
        nowLine = null;
        if (section == SettingsPages.SIGN) {
            nowLine = Ui.text(context, "", false, true);
            page.addView(nowLine, Ui.below(context, Theme.WINDOW_WRAP));
            page.addView(widgets.custom("Start from a look", "", used), Ui.cardBelow(context, -1));
            page.addView(widgets.custom("Saved looks", "Up to five", saved), Ui.cardBelow(context, -1));
            page.addView(deletes, Ui.below(context, Theme.WINDOW_WRAP));
            page.addView(saveNote, Ui.below(context, Theme.WINDOW_WRAP));
        }
        page.addView(widgets.pick("HUD warning", "Same as screen: one change sets both. Separate: the HUD has its own choices.",
                new String[] {"Same as screen", "Separate"}, null, null, new Widgets.Value() {
                    @Override
                    public long get() {
                        return flag(!Looks.same(stored()));
                    }
                }, new String[] {SettingsCodec.LOOK_SAME, SettingsCodec.LOOK_HUD}, new Widgets.Apply() {
                    @Override
                    public void to(long value) {
                        prefs.storeLooks(Looks.setSame(stored(), value == 0));
                        onHud = onHud && value != 0;
                        refresh();
                    }
                }), Ui.cardBelow(context, -1));
        note = Ui.quiet(context);
        page.addView(note, Ui.below(context, Theme.WINDOW_WRAP));

        tabs = Ui.row(context);
        // The strip is raised, so the chosen tab draws over the panel's top border and the two read as one piece (S114)
        tabs.setZ(Theme.FOLDER_LIFT);
        screenTab = Ui.tab(context, "Screen", new Runnable() {
            @Override
            public void run() {
                onHud = false;
                refresh();
            }
        });
        hudTab = Ui.tab(context, "HUD", new Runnable() {
            @Override
            public void run() {
                if (hudFound && !Looks.same(stored())) {
                    onHud = true;
                    refresh();
                }
            }
        });
        tabs.addView(screenTab, Ui.wrap(context, false));
        tabs.addView(hudTab, Ui.wrap(context, true));
        page.addView(tabs, Ui.below(context, Theme.WINDOW_WRAP));

        panel = Ui.column(context);
        page.addView(panel, Ui.cardBelow(context, -1));
        // The rows stack by their own width, which is the panel's less its padding
        widgets.panelInset(Ui.dp(context, Theme.FOLDER_INSET_DP));
        widgets.plainRows(true);
        groups(panel);
        widgets.plainRows(false);
        widgets.panelInset(0);

        savedKey = "";
        refresh();
        return page;
    }

    /** A plain on or off of the open look, as a switch (F2): {@code change} gets 1 or 0. */
    private LinearLayout flagRow(String label, String sub, final Index index, final Change change) {
        return widgets.switchOf(label, sub, new Widgets.Value() {
            @Override
            public long get() {
                return index.of(edited());
            }
        }, KEYS, new Widgets.Apply() {
            @Override
            public void to(long value) {
                set(change.to(edited(), (int) value));
            }
        });
    }

    /** A row of the panel that shows only while the open look uses it (SS4). */
    private LinearLayout when(LinearLayout row, final Rule rule) {
        return widgets.dependent(row, new Dependents.Rule() {
            @Override
            public boolean applies() {
                return rule.of(edited());
            }
        });
    }

    /** Whether a dependent row applies to a look. */
    private interface Rule {
        boolean of(WarningLook look);
    }

    private void groups(LinearLayout panel) {
        if (section == SettingsPages.SIGN) {
            add(panel, group("Colour", "", new String[] {"None", "Red ring", "Inverted", "Amber then red"}, null, null, new Index() {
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
            add(panel, group("Motion", "", new String[] {"None", "Pulse", "Shake"}, null, null, new Index() {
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
            add(panel, group("Size", "", new String[] {"None", "Larger number", "Larger sign", "Both larger"}, null, null, new Index() {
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
            add(panel, when(widgets.sliderOf("Sign grows to", "How large the sign gets at full warning", Theme.SIGN_GROW_MIN, Theme.SIGN_GROW_MAX,
                    Theme.GROW_STEP, new Widgets.Value() {
                        @Override
                        public long get() {
                            return edited().signPct;
                        }
                    }, KEYS, new Widgets.Apply() {
                        @Override
                        public void to(long value) {
                            set(edited().toBuilder().signPct((int) value).build());
                        }
                    }, Widgets.fixed(WarningLook.DEFAULT.signPct), Widgets.withUnit(" %")), new Rule() {
                        @Override
                        public boolean of(WarningLook l) {
                            return Applies.signGrows(l);
                        }
                    }));
            add(panel, when(widgets.sliderOf("Number grows to", "How large the number gets at full warning", Theme.NUMBER_GROW_MIN,
                    Theme.NUMBER_GROW_MAX, Theme.GROW_STEP, new Widgets.Value() {
                        @Override
                        public long get() {
                            return edited().numberPct;
                        }
                    }, KEYS, new Widgets.Apply() {
                        @Override
                        public void to(long value) {
                            set(edited().toBuilder().numberPct((int) value).build());
                        }
                    }, Widgets.fixed(WarningLook.DEFAULT.numberPct), Widgets.withUnit(" %")), new Rule() {
                        @Override
                        public boolean of(WarningLook l) {
                            return Applies.numberGrows(l);
                        }
                    }));
            add(panel, flagRow("Glow", "", new Index() {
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
            add(panel, when(widgets.sliderOf("Glow strength", "How strongly and how far the ring glows outward", Theme.GLOW_STRENGTH_MIN,
                    Theme.PERCENT, Theme.GLOW_STRENGTH_STEP, new Widgets.Value() {
                        @Override
                        public long get() {
                            return prefs.glowStrength();
                        }
                    }, new String[] {SettingsCodec.GLOW_STRENGTH}, new Widgets.Apply() {
                        @Override
                        public void to(long value) {
                            prefs.putNumber(SettingsCodec.GLOW_STRENGTH, value);
                            sync();
                        }
                    }, Widgets.fixed(Theme.GLOW_STRENGTH_DEFAULT), Widgets.withUnit(" %")), new Rule() {
                        @Override
                        public boolean of(WarningLook l) {
                            return Applies.glowStrength(l);
                        }
                    }));
            add(panel, widgets.sliderOf("Opacity", "How see-through the whole sign is on the screen: ring, number, glow, border and edge", Theme.ITEM_OPACITY_MIN,
                    Theme.ITEM_OPACITY_MAX, Theme.ITEM_OPACITY_STEP, new Widgets.Value() {
                        @Override
                        public long get() {
                            return SettingsCodec.itemOpacity(stored(), opacityKey());
                        }
                    }, new String[] {SettingsCodec.SIGN_OP_SCREEN, SettingsCodec.SIGN_OP_HUD}, new Widgets.Apply() {
                        @Override
                        public void to(long value) {
                            prefs.putNumber(opacityKey(), value);
                            sync();
                        }
                    }, Widgets.fixed(Theme.ITEM_OPACITY_DEFAULT), Widgets.withUnit(" %")));
            add(panel, flagRow("Border", "", new Index() {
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
            add(panel, flagRow("Blink", "HUD sign only", new Index() {
                @Override
                public int of(WarningLook l) {
                    return flag(l.blink);
                }
            }, new Change() {
                @Override
                public WarningLook to(WarningLook l, int i) {
                    return l.toBuilder().blink(i != 0).build();
                }
            }));
        }
        if (section == SettingsPages.EDGE) {
            Rule edgeOn = new Rule() {
                @Override
                public boolean of(WarningLook l) {
                    return Applies.edgeRows(l);
                }
            };
            add(panel, flagRow("Screen edge", "", new Index() {
                @Override
                public int of(WarningLook l) {
                    return flag(l.edge);
                }
            }, new Change() {
                @Override
                public WarningLook to(WarningLook l, int i) {
                    return l.toBuilder().edge(i != 0).build();
                }
            }));
            add(panel, when(group("Where", "", new String[] {"All edges", "Both sides", "Driver side", "Top & bottom", "Top only",
                "Bottom only", "Corners", "Whole screen"}, new Widgets.Name() {
                    @Override
                    public String of(int index) {
                        return index == WarningLook.Where.WHOLE.ordinal() && onHud ? "Whole HUD" : null;
                    }
                }, null, new Index() {
                    @Override
                    public int of(WarningLook l) {
                        return l.where.ordinal();
                    }
                }, new Change() {
                    @Override
                    public WarningLook to(WarningLook l, int i) {
                        return l.toBuilder().where(WarningLook.Where.values()[i]).build();
                    }
                }), edgeOn));
            add(panel, when(group("Style", "", new String[] {"Glow", "Outline", "Solid band"}, null, null, new Index() {
                @Override
                public int of(WarningLook l) {
                    return l.style.ordinal();
                }
            }, new Change() {
                @Override
                public WarningLook to(WarningLook l, int i) {
                    return l.toBuilder().style(WarningLook.Style.values()[i]).build();
                }
            }), edgeOn));
            add(panel, when(widgets.sliderOf("Strength", "Depth, line thickness or band width, by style", Theme.EDGE_STRENGTH_MIN,
                    Theme.EDGE_STRENGTH_MAX, Theme.EDGE_STRENGTH_STEP, new Widgets.Value() {
                        @Override
                        public long get() {
                            return edited().strength;
                        }
                    }, KEYS, new Widgets.Apply() {
                        @Override
                        public void to(long value) {
                            set(edited().toBuilder().strength((int) value).build());
                        }
                    }, Widgets.fixed(WarningLook.DEFAULT.strength), Widgets.withUnit(" %")), edgeOn));
            add(panel, when(group("Colour", "", WizardModel.EDGE_COLOUR_NAMES, null,
                    Theme.edge.clone(), new Index() {
                        @Override
                        public int of(WarningLook l) {
                            return l.edgeColour.ordinal();
                        }
                    }, new Change() {
                        @Override
                        public WarningLook to(WarningLook l, int i) {
                            return l.toBuilder().edgeColour(WarningLook.EdgeColour.values()[i]).build();
                        }
                    }), edgeOn));
            add(panel, when(widgets.note(Theme.EDGE_POLICE_NOTICE), edgeOn));
        }
    }

    /** The Opacity the Sign page edits: the HUD sign's while its HUD tab is the one being edited (Separate looks), else the screen sign's (D30a). */
    private String opacityKey() {
        return onHud && !Looks.same(stored()) ? SettingsCodec.SIGN_OP_HUD : SettingsCodec.SIGN_OP_SCREEN;
    }

    private void add(LinearLayout page, View v) {
        page.addView(v, Ui.cardBelow(context, -1));
    }

    private void save() {
        Map<String, Object> writes = Looks.save(stored());
        if (writes == null) {
            Ui.say(saveNote, Ui.label("Five looks are saved. Delete one first."));
            return;
        }
        widgets.changing("Saved looks", SettingsCodec.LOOK_OWN);
        prefs.storeLooks(writes);
        Ui.say(saveNote, "");
        refresh();
    }

    /** The Preview button of the column: starts the made-up warning on the tiles, or stops it. */
    void togglePreview() {
        Settings s = prefs.settings();
        boolean runs = preview.toggle(s.chimeOn, s.volume, s.chimeLengthMs, (long) prefs.previewSeconds() * Theme.MS_PER_S);
        // A starting Preview ends the Number change one
        if (runs) {
            rollSample.stop();
            limitDemo.stop();
        }
        if (!runs && DriveService.warningShown() && saveNote != null) {
            Ui.say(saveNote, Ui.label("A real warning is showing: it comes first."));
        } else if (runs && prefs.hudPreview() && DriveService.cautionShown() && saveNote != null) {
            Ui.say(saveNote, Ui.label("A real caution is showing: the HUD keeps it, the tiles play."));
        }
        sync();
    }

    /** One frame while a Preview runs: step it, draw the tiles, and let the loop go when it is over. */
    private void frame() {
        preview.tick();
        sync();
    }

    /** A "fade to" slider moved to {@code pct} percent: the screen tile shows that level for 1.5 s after the last move, and the real sign nothing (O19). */
    void sample(int pct) {
        sample.show(pct, SettingsCodec.itemOpacity(stored(), SettingsCodec.SIGN_OP_SCREEN), Anim.now());
        sync();
        sampleFrames.start();
    }

    /** A tap on a Number change choice, also on the chosen one: the tiles play 60 to 90, hold, and 90 to 60. A running Preview wins: it plays nothing then. */
    void rollSample() {
        if (preview.running()) {
            return;
        }
        limitDemo.stop();
        rollSample.play(prefs.signRoll(), Anim.now());
        sync();
        sampleFrames.start();
    }

    /** Takes the Limit change button and the line that says its fade wait is shortened, which the Settings screen builds with the preview column. */
    void limitControls(TextView button, TextView note) {
        limitButton = button;
        limitNote = note;
        limitLine();
    }

    /** The button and its note show only where a preview tile shows the sign; hiding them ends a running demo. */
    void limitVisible(boolean on) {
        if (limitButton == null) {
            return;
        }
        if (!on) {
            limitDemo.stop();
            limitLine();
        }
        limitButton.setVisibility(on ? View.VISIBLE : View.GONE);
        limitNote.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    /** The Limit change button: a tap plays the limit going 60, 80, 100, 80, 60 on the tiles, a second tap stops it. A running Preview wins; a real warning comes first. */
    void limitChange() {
        long now = Anim.now();
        if (limitDemo.active(now)) {
            limitDemo.stop();
        } else if (!preview.running() && !DriveService.warningShown()) {
            rollSample.stop();
            demoDriving = DriveService.running();
            limitDemo.play(prefs.signRoll(), new SignRest.Config[] {prefs.signRest(false), prefs.signRest(true)}, new int[] {prefs.signOpacity(false), prefs.signOpacity(true)}, now);
            sampleFrames.start();
        }
        limitLine();
        sync();
    }

    /** The note under the button: shown while a place's "same limit" fade waits longer than the demo's shortened wait. */
    private void limitLine() {
        if (limitNote == null) {
            return;
        }
        boolean cut = LimitDemo.shortened(prefs.signRest(false)) || LimitDemo.shortened(prefs.signRest(true));
        Ui.say(limitNote, cut ? "The fade waits " + Theme.LIMIT_DEMO_SAME_S + " s here, not the time you set." : "");
        limitButton.setText(limitDemo.active(Anim.now()) ? "■ Stop" : "▶ Limit change");
    }

    /** One frame while a sample shows: the tile draws it, and takes it back at the end; the loop stops with the sample. */
    private void sampleFrame() {
        long at = Anim.now();
        // A real warning, or the drive starting or stopping, ends the demo (it never dims a warning)
        if (limitDemo.active(at) && (DriveService.warningShown() || DriveService.running() != demoDriving)) {
            limitDemo.stop();
        }
        sync();
        long now = Anim.now();
        if (!limitDemo.active(now)) {
            limitLine();
        }
        if (!sample.active(now) && !rollSample.active(now) && !limitDemo.active(now)) {
            sampleFrames.stop();
        }
    }

    /** Draws the column's tiles again, for a page other than this one when a setting changed. */
    void showTiles() {
        sync();
    }

    /** Draws the tiles for the preview's moment and starts or stops the one frame loop to match. */
    private void sync() {
        // The HUD tile's and the real HUD Preview's double blink: one schedule, stepped here whatever the tiles are
        Settings chime = prefs.settings();
        preview.blinkHalf(DoubleBlink.halfMs(prefs.hudDoubleBlinkSpeed()));
        float pair = preview.pair(prefs.hudDoubleBlink(), chime.chimeLengthMs, chime.chimeGapMs);
        if (screenTile != null) {
            Map<String, Object> m = stored();
            // The tiles take a new glow strength when it changed, here and from an Undo or a Reset (S97)
            int glow = prefs.glowStrength();
            if (glow != Theme.glowPct) {
                Theme.glowPct = glow;
                restyle();
            }
            long now = Anim.now();
            String number = rollSample.text(now, Theme.HUD_PREVIEW_TEXT);
            SignRoll rolling = rollSample.roll(now);
            float screenFade = sample.at(Anim.now());
            float hudFade = 1;
            if (limitDemo.active(now)) {
                number = limitDemo.text(now, number);
                rolling = limitDemo.roll(now);
                screenFade = limitDemo.level(false, now);
                hudFade = limitDemo.level(true, now);
            }
            screenTile.show(preview.sign(Looks.screen(m), number, SettingsCodec.itemOpacity(m, SettingsCodec.SIGN_OP_SCREEN), screenFade, rolling));
            // The Rail page's tile shows the hidden tab in the chosen look instead of the sign (H2)
            boolean tabOn = prefs.settingsPage() == SettingsPages.RAIL;
            screenTile.showTab(tabOn ? prefs.tabLook() : PreviewTile.SIGN);
            hudTile.show(preview.sign(Looks.hud(m), number, SettingsCodec.itemOpacity(m, SettingsCodec.SIGN_OP_HUD), hudFade, rolling, pair));
            hudTile.setVisibility(Looks.same(m) || tabOn ? View.GONE : View.VISIBLE);
            previewButton.setText(preview.running() ? "■ Stop" : Ui.previewLabel(prefs.previewSeconds()));
        }
        syncHud();
        if (preview.needsFrames()) {
            frames.start();
        } else {
            frames.stop();
        }
    }

    /** Plays the Preview on the real HUD when the switch is on, or hands the HUD back (S144): the HUD look, the real limit while driving. */
    private void syncHud() {
        QuickSession quick = QuickSession.shared();
        boolean found = hudRun.active() ? hudFound : HudWindow.displayFound(context);
        hudFound = found;
        if (hudSwitch != null) {
            hudSwitch.setVisibility(found ? View.VISIBLE : View.GONE);
        }
        boolean driving = DriveService.running();
        boolean moving = DriveService.moving();
        boolean wanted = HudRun.wanted(prefs.hudPreview(), found, prefs.hudOn(), quick.hidden(), quick.paused(), DriveService.cautionShown() || DriveService.warningShown());
        SignState sign = preview.running() ? preview.sign(Looks.hud(stored()), hudRun.text(moving), SettingsCodec.itemOpacity(stored(), SettingsCodec.SIGN_OP_HUD)) : null;
        hudRun.sync(wanted, preview.running(), driving, sign);
    }

    /** Reads the stored looks again: the tabs, the notes, the tiles and the saved list. */
    void refresh() {
        if (saved == null) {
            return;
        }
        Map<String, Object> m = stored();
        boolean same = Looks.same(m);
        if (same || !hudFound) {
            onHud = false;
        }
        Ui.markTab(context, screenTab, !onHud);
        Ui.markTab(context, hudTab, onHud);
        Ui.enable(hudTab, hudFound && !same);
        tabs.setVisibility(same ? View.GONE : View.VISIBLE);
        if (panel != null) {
            // The panel stays when the tabs hide; with tabs it sits flush under them, over their bottom border's width
            Ui.folder(context, panel, !same);
            LinearLayout.LayoutParams at = (LinearLayout.LayoutParams) panel.getLayoutParams();
            int top = same ? Ui.dpk(context, Theme.TARGET_GAP_DP) : -Ui.dp(context, Theme.FOLDER_BORDER_DP);
            if (at.topMargin != top) {
                at.topMargin = top;
                panel.setLayoutParams(at);
            }
        }
        if (!hudFound) {
            Ui.say(note, Ui.label("No HUD display found: the HUD look is kept and used when one appears."));
        } else {
            Ui.say(note, "");
        }
        if (nowLine != null) {
            nowLine.setText(NowLines.sign(edited()));
        }
        widgets.refreshAll();
        sync();
        fillSaved(m);
    }

    /** Fills the saved looks again only when their names or the active one changed, so a tap leaves the rows as they are. */
    private void fillSaved(Map<String, Object> m) {
        String active = Looks.activeName(m);
        List<Looks.Entry> all = Looks.all(m);
        StringBuilder key = new StringBuilder(String.valueOf(active));
        for (Looks.Entry e : all) {
            key.append("|").append(e.name).append(e.seeded);
        }
        if (key.toString().equals(savedKey)) {
            return;
        }
        savedKey = key.toString();
        used.removeAllViews();
        saved.removeAllViews();
        deletes.removeAllViews();
        saved.addView(Ui.button(context, "＋ Save current", true, new Runnable() {
            @Override
            public void run() {
                save();
            }
        }));
        for (final Looks.Entry e : all) {
            TextView use = Ui.button(context, e.name, false, new Runnable() {
                @Override
                public void run() {
                    widgets.changing("Look " + e.name, KEYS);
                    prefs.storeLooks(Looks.apply(stored(), e.name));
                    refresh();
                }
            });
            Ui.mark(context, use, e.name.equals(active));
            used.addView(use);
            if (!e.seeded) {
                deletes.addView(Ui.button(context, "Delete " + e.name, false, new Runnable() {
                    @Override
                    public void run() {
                        widgets.changing("Saved looks", SettingsCodec.LOOK_OWN);
                        prefs.storeLooks(Looks.delete(stored(), e.name));
                        Ui.say(saveNote, "");
                        refresh();
                    }
                }));
            }
        }
        deletes.setVisibility(deletes.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }

    /** Day or night changed: the tiles take the colours again. */
    void restyle() {
        SignRenderer.setHudWhiteFace(prefs.hudSignWhite());
        if (screenTile != null) {
            screenTile.restyle();
            hudTile.restyle();
        }
    }

    /** The page is leaving the screen: the preview and its frame loop stop at once. */
    void hide() {
        preview.stop();
        frames.stop();
        hudRun.sync(false, false, DriveService.running(), null);
    }
}
