package com.zkerhub.link.app;

import java.util.Arrays;

/**
 * The visual warning as one value: one option per group (DECISIONS S10, S16 to S21, S64 Q6). It is handed to the renderers
 * and never read from the stored settings by them, so a preview can draw any look (refuter-67 K31). The default is the
 * 0.7.2 drawing: red ring, pulse and the glow round the sign.
 */
final class WarningLook {
    /** A: how the sign changes colour. */
    enum Colour {
        NONE, RED, INVERTED, AMBER_RED
    }

    /** B: how the sign moves. */
    enum Motion {
        NONE, PULSE, SHAKE
    }

    /** C: where the screen edge shows, when it is on. */
    enum Where {
        ALL, SIDES, DRIVER, TOP_BOTTOM, TOP, BOTTOM, CORNERS, WHOLE
    }

    /** G: how the screen edge is drawn. */
    enum Style {
        GLOW, OUTLINE, BAND
    }

    /** D: how much bigger the sign gets. */
    enum Size {
        NONE, NUMBER, SIGN, BOTH
    }

    /** The edge colour, in the order of {@link Theme#EDGE_DAY}. */
    enum EdgeColour {
        RED, ORANGE, AMBER, YELLOW, GREEN, BLUE, INDIGO, VIOLET, MAGENTA, WHITE, POLICE
    }

    static final WarningLook DEFAULT = new Builder().build();

    final Colour colour;
    final Motion motion;
    /** C: the screen edge is on. Off is a flag, not a ninth place. */
    final boolean edge;
    final Where where;
    final Style style;
    /** 10 to 100, in steps of 10. */
    final int strength;
    final EdgeColour edgeColour;
    final Size size;
    /** D: how large the sign grows at full warning with Larger sign or Both larger, in percent (S188). */
    final int signPct;
    /** D: how large the number grows at full warning with Larger number or Both larger, in percent (S188). */
    final int numberPct;
    /** H: the glow round the sign. */
    final boolean glow;
    /** E: the border (the rail's on the screen, the sign's on the HUD). */
    final boolean border;
    /** F: the HUD sign blinks. */
    final boolean blink;

    private WarningLook(Builder b) {
        colour = b.colour;
        motion = b.motion;
        edge = b.edge;
        where = b.where;
        style = b.style;
        strength = clampStrength(b.strength);
        edgeColour = b.edgeColour;
        size = b.size;
        signPct = clampGrow(b.signPct, Theme.SIGN_GROW_MIN, Theme.SIGN_GROW_MAX);
        numberPct = clampGrow(b.numberPct, Theme.NUMBER_GROW_MIN, Theme.NUMBER_GROW_MAX);
        glow = b.glow;
        border = b.border;
        blink = b.blink;
    }

    static Builder builder() {
        return new Builder();
    }

    Builder toBuilder() {
        Builder b = new Builder();
        b.colour = colour;
        b.motion = motion;
        b.edge = edge;
        b.where = where;
        b.style = style;
        b.strength = strength;
        b.edgeColour = edgeColour;
        b.size = size;
        b.signPct = signPct;
        b.numberPct = numberPct;
        b.glow = glow;
        b.border = border;
        b.blink = blink;
        return b;
    }

    /** Into the range and onto the step. */
    static int clampStrength(int v) {
        int c = Math.max(Theme.EDGE_STRENGTH_MIN, Math.min(Theme.EDGE_STRENGTH_MAX, v));
        return (c + Theme.EDGE_STRENGTH_STEP / 2) / Theme.EDGE_STRENGTH_STEP * Theme.EDGE_STRENGTH_STEP;
    }

    /** Into the range and onto the step of the size sliders. */
    static int clampGrow(int v, int min, int max) {
        int c = Math.max(min, Math.min(max, v));
        return Math.min(max, (c - min + Theme.GROW_STEP / 2) / Theme.GROW_STEP * Theme.GROW_STEP + min);
    }

    /** How big the sign is at full warning, as a multiple of its normal size. */
    float signScale() {
        return size == Size.SIGN || size == Size.BOTH ? signPct / (float) Theme.PERCENT : 1;
    }

    /** How big the number is at full warning, as a multiple of its normal size. */
    float numberScale() {
        return size == Size.NUMBER || size == Size.BOTH ? numberPct / (float) Theme.PERCENT : 1;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof WarningLook)) {
            return false;
        }
        WarningLook l = (WarningLook) o;
        return colour == l.colour && motion == l.motion && edge == l.edge && where == l.where && style == l.style && strength == l.strength
                && edgeColour == l.edgeColour && size == l.size && signPct == l.signPct && numberPct == l.numberPct && glow == l.glow && border == l.border && blink == l.blink;
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(new int[] {colour.ordinal(), motion.ordinal(), where.ordinal(), style.ordinal(), strength,
                edgeColour.ordinal(), size.ordinal(), (glow ? 1 : 0) + (border ? 2 : 0) + (blink ? 4 : 0) + (edge ? 8 : 0)});
    }

    @Override
    public String toString() {
        return colour + "/" + motion + "/" + (edge ? where.toString() : "no edge") + "/" + style + "/" + strength + "/" + edgeColour + "/" + size + (size == Size.NONE ? "" : "/" + signPct + "/" + numberPct) + (glow ? "/glow" : "")
                + (border ? "/border" : "") + (blink ? "/blink" : "");
    }

    static final class Builder {
        private Colour colour = Colour.RED;
        private Motion motion = Motion.PULSE;
        private boolean edge;
        private Where where = Where.SIDES;
        private Style style = Style.GLOW;
        private int strength = Theme.EDGE_STRENGTH_DEFAULT;
        private EdgeColour edgeColour = EdgeColour.RED;
        private Size size = Size.NONE;
        private int signPct = Theme.SIGN_GROW_MAX;
        private int numberPct = Theme.NUMBER_GROW_MAX;
        private boolean glow = true;
        private boolean border;
        private boolean blink;

        Builder colour(Colour v) {
            colour = v == null ? colour : v;
            return this;
        }

        Builder motion(Motion v) {
            motion = v == null ? motion : v;
            return this;
        }

        Builder edge(boolean v) {
            edge = v;
            return this;
        }

        Builder where(Where v) {
            where = v == null ? where : v;
            return this;
        }

        Builder style(Style v) {
            style = v == null ? style : v;
            return this;
        }

        Builder strength(int v) {
            strength = v;
            return this;
        }

        Builder edgeColour(EdgeColour v) {
            edgeColour = v == null ? edgeColour : v;
            return this;
        }

        Builder size(Size v) {
            size = v == null ? size : v;
            return this;
        }

        Builder signPct(int v) {
            signPct = v;
            return this;
        }

        Builder numberPct(int v) {
            numberPct = v;
            return this;
        }

        Builder glow(boolean v) {
            glow = v;
            return this;
        }

        Builder border(boolean v) {
            border = v;
            return this;
        }

        Builder blink(boolean v) {
            blink = v;
            return this;
        }

        WarningLook build() {
            return new WarningLook(this);
        }
    }
}
