package com.zkerhub.link.app;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The Blind spot page of Settings (hud-bsm): switch, look (Glow and bar / Glow only / Solid bar only), bar thickness,
 * glow strength and reach, edge length, overall opacity, calm pulse period and fast blink timing, with a live HUD
 * preview column, interactive pulse/blink test chips and the "Also on HUD" switch. Every row that depends on the switch
 * or chosen look hides when it does not apply (SS4).
 */
final class BsmPage {
    private final Context context;
    private final AppPrefs prefs;
    private final Widgets widgets;
    private SignalPreview preview;
    private HudWindow window;
    private boolean ownWindow;
    private boolean ending;
    private final List<android.widget.TextView> chips = new ArrayList<android.widget.TextView>();
    private int testLeft = HudBsm.OFF;
    private int testRight = HudBsm.OFF;

    BsmPage(Context context, AppPrefs prefs, Widgets widgets) {
        this.context = context;
        this.prefs = prefs;
        this.widgets = widgets;
    }

    private Map<String, ?> m() {
        return prefs.hudStored();
    }

    private static long[] ids(int count) {
        long[] out = new long[count];
        for (int i = 0; i < count; i++) {
            out[i] = i;
        }
        return out;
    }

    /** The page's live preview column beside the settings: HUD preview box, pulse/blink test chips and "Also on HUD". */
    LinearLayout previewColumn() {
        LinearLayout page = Ui.column(context);
        page.addView(Ui.text(context, "Live preview", false, true), Ui.previewTop(context));
        preview = new SignalPreview(context, true);
        page.addView(preview, Ui.below(context, Theme.WINDOW_WRAP));
        page.addView(demoCard(), Ui.cardBelow(context, -1));
        page.addView(widgets.toggle("Also on HUD", "Play the preview on the HUD too", SettingsCodec.HUD_PREVIEW, new Widgets.Value() {
            @Override
            public long get() {
                return prefs.hudPreview() ? 1 : 0;
            }
        }, true), Ui.cardBelow(context, -1));
        return page;
    }

    /** The settings rows of the Blind spot page. */
    LinearLayout build() {
        LinearLayout page = Ui.column(context);
        page.addView(widgets.toggle("Blind spot alert",
                "Orange on the HUD edge when a mirror's blind spot light is on (calm pulse) or blinking (fast blink)",
                SettingsCodec.HUD_BSM, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.hudBsm() ? 1 : 0;
                    }
                }), Ui.cardBelow(context, -1));
        page.addView(bsmRow(widgets.choice("Look", "", SettingsCodec.HUD_BSM_STYLE, ids(Theme.BSM_STYLE_NAMES.length), Theme.BSM_STYLE_NAMES,
                new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.hudBsmStyle();
                    }
                }, false)), Ui.cardBelow(context, -1));
        page.addView(bsmBarRow(widgets.slider("Bar thickness", "Width of the solid edge bar", SettingsCodec.HUD_BSM_THICK,
                Theme.BSM_THICK_MIN, Theme.BSM_THICK_MAX, 1, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.hudBsmThick();
                    }
                }, Widgets.fixed(Theme.BSM_THICK_DEF), Widgets.withUnit(" px"))), Ui.cardBelow(context, -1));
        page.addView(bsmGlowRow(widgets.slider("Glow strength", "", SettingsCodec.HUD_BSM_STRENGTH,
                Theme.BSM_STRENGTH_MIN, Theme.BSM_STRENGTH_MAX, 1, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.hudBsmStrength();
                    }
                }, Widgets.fixed(Theme.BSM_STRENGTH_DEF), Widgets.withUnit(" %"))), Ui.cardBelow(context, -1));
        page.addView(bsmGlowRow(widgets.slider("Glow reach", "", SettingsCodec.HUD_BSM_REACH,
                Theme.BSM_REACH_MIN, Theme.BSM_REACH_MAX, 1, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.hudBsmReach();
                    }
                }, Widgets.fixed(Theme.BSM_REACH_DEF), Widgets.withUnit(" %"))), Ui.cardBelow(context, -1));
        page.addView(bsmRow(widgets.slider("Length", "Of the edge", SettingsCodec.HUD_BSM_LENGTH,
                Theme.BSM_LEN_MIN, Theme.BSM_LEN_MAX, 1, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.hudBsmLength();
                    }
                }, Widgets.fixed(Theme.BSM_LEN_DEF), Widgets.withUnit(" %"))), Ui.cardBelow(context, -1));
        page.addView(bsmRow(widgets.slider("Opacity", "How see-through the blind spot alert is on the HUD", SettingsCodec.HUD_BSM_OPACITY,
                Theme.ITEM_OPACITY_MIN, Theme.ITEM_OPACITY_MAX, Theme.ITEM_OPACITY_STEP, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.hudBsmOpacity();
                    }
                }, Widgets.fixed(Theme.ITEM_OPACITY_DEFAULT), Widgets.withUnit(" %"))), Ui.cardBelow(context, -1));
        page.addView(bsmRow(widgets.slider("Pulse cycle", "Calm breathing cycle when mirror light is steady", SettingsCodec.HUD_BSM_PULSE_MS,
                Theme.BSM_PULSE_MIN_MS, Theme.BSM_PULSE_MAX_MS, Theme.BSM_PULSE_STEP_MS, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.hudBsmPulseMs();
                    }
                }, Widgets.fixed(Theme.BSM_PULSE_PERIOD_MS), Widgets.withUnit(" ms"))), Ui.cardBelow(context, -1));
        page.addView(bsmRow(widgets.slider("Blink timing", "Each bright or dim step when mirror light is blinking", SettingsCodec.HUD_BSM_BLINK_MS,
                Theme.BSM_BLINK_MIN_MS, Theme.BSM_BLINK_MAX_MS, Theme.BSM_BLINK_STEP_MS, new Widgets.Value() {
                    @Override
                    public long get() {
                        return prefs.hudBsmBlinkMs();
                    }
                }, Widgets.fixed(Theme.BSM_BLINK_HALF_MS), Widgets.withUnit(" ms"))), Ui.cardBelow(context, -1));
        widgets.watch(new Runnable() {
            @Override
            public void run() {
                sync();
            }
        });
        sync();
        return page;
    }

    /** Shown only while Blind spot alert is on (SS4). */
    private <V extends View> V bsmRow(V view) {
        return widgets.dependent(view, new Dependents.Rule() {
            @Override
            public boolean applies() {
                return prefs.hudBsm();
            }
        });
    }

    /** Shown only while Blind spot alert is on and Look includes glow (SS4). */
    private <V extends View> V bsmGlowRow(V view) {
        return widgets.dependent(view, new Dependents.Rule() {
            @Override
            public boolean applies() {
                return prefs.hudBsm() && HudBsm.hasGlow(prefs.hudBsmStyle());
            }
        });
    }

    /** Shown only while Blind spot alert is on and Look includes the solid bar (SS4). */
    private <V extends View> V bsmBarRow(V view) {
        return widgets.dependent(view, new Dependents.Rule() {
            @Override
            public boolean applies() {
                return prefs.hudBsm() && HudBsm.hasBar(prefs.hudBsmStyle());
            }
        });
    }

    /** Interactive test chips for calm pulse (lit) or fast blink (blinking) on either HUD edge. */
    private LinearLayout demoCard() {
        chips.clear();
        WrapRow row = new WrapRow(context);
        String[] labels = {"Left pulse", "Left blink", "Right pulse", "Right blink", "Stop"};
        final int[] lefts = {HudBsm.LIT, HudBsm.BLINK, HudBsm.OFF, HudBsm.OFF, HudBsm.OFF};
        final int[] rights = {HudBsm.OFF, HudBsm.OFF, HudBsm.LIT, HudBsm.BLINK, HudBsm.OFF};
        for (int i = 0; i < labels.length; i++) {
            final int l = lefts[i];
            final int r = rights[i];
            android.widget.TextView chip = Ui.button(context, labels[i], false, new Runnable() {
                @Override
                public void run() {
                    playDemo(l, r);
                }
            });
            chips.add(chip);
            row.addView(chip);
        }
        markChips();
        return widgets.wide("Test alert", "Preview calm pulse or fast blink live in the box and on the HUD", row);
    }

    private void markChips() {
        if (chips.size() < 5) {
            return;
        }
        Ui.mark(context, chips.get(0), testLeft == HudBsm.LIT && testRight == HudBsm.OFF);
        Ui.mark(context, chips.get(1), testLeft == HudBsm.BLINK && testRight == HudBsm.OFF);
        Ui.mark(context, chips.get(2), testLeft == HudBsm.OFF && testRight == HudBsm.LIT);
        Ui.mark(context, chips.get(3), testLeft == HudBsm.OFF && testRight == HudBsm.BLINK);
        Ui.mark(context, chips.get(4), testLeft == HudBsm.OFF && testRight == HudBsm.OFF);
    }

    private void playDemo(int left, int right) {
        testLeft = left;
        testRight = right;
        markChips();
        boolean active = left != HudBsm.OFF || right != HudBsm.OFF;
        if (preview != null) {
            preview.bsmDemo(left, right);
        }
        if (active && prefs.hudPreview() && prefs.hudBsm()) {
            openWindow();
            HudWindow.bsmDemo(true, left, right);
        } else {
            HudWindow.bsmDemo(false, HudBsm.OFF, HudBsm.OFF);
            closeWindow();
        }
    }

    private void sync() {
        if (preview == null) {
            return;
        }
        Map<String, ?> stored = m();
        HudBsm.Config cfg = HudBsm.config(stored);
        preview.show(stored);
        if (window != null) {
            window.bsmConfig(cfg);
        }
        HudWindow.bsmConfigLayout(cfg);
        if (!cfg.on) {
            HudWindow.bsmDemo(false, HudBsm.OFF, HudBsm.OFF);
            closeWindow();
        }
    }

    private void openWindow() {
        if (window != null && ownWindow) {
            return;
        }
        if (DriveService.running() || HudWindow.previewing() || !android.provider.Settings.canDrawOverlays(context)) {
            return;
        }
        window = new HudWindow(context, true);
        ownWindow = true;
        int[] box = prefs.hudBox(HudModes.shared().shown());
        window.area(prefs.hudArea(), prefs.hudInsets());
        window.bsmConfig(prefs.hudBsmConfig());
        window.openAt(box[0], box[1], prefs.hudSize());
    }

    private void closeWindow() {
        if (window != null && ownWindow) {
            window.close();
        }
        window = null;
        ownWindow = false;
    }

    void endDemo() {
        if (ending) {
            return;
        }
        ending = true;
        testLeft = HudBsm.OFF;
        testRight = HudBsm.OFF;
        markChips();
        if (preview != null) {
            preview.demoEnd();
        }
        HudWindow.bsmDemo(false, HudBsm.OFF, HudBsm.OFF);
        closeWindow();
        ending = false;
    }

    void hide() {
        endDemo();
    }

    void stop() {
        endDemo();
    }

    void refresh() {
        sync();
    }
}
