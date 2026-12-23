package com.zkerhub.link.app;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.Collections;
import java.util.List;

/**
 * Draws the screen-edge warning (DECISIONS S18, S20, S21) into any canvas: the full-screen edge window uses it, and so does
 * the HUD window when the HUD look has an edge (B-4), so the two cannot differ. It draws nothing unless a place is chosen and
 * a warning is showing, so it costs no frames when idle. It draws the look it is handed with the sign's own opacity, in the
 * colours it is handed; glows are many thin layers that fall smoothly to nothing (S77), so no shader is needed.
 */
final class EdgePainter {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<EdgeGeometry.Piece> pieces = Collections.emptyList();
    private WarningLook shape;
    private int shapeWidth;
    private int shapeHeight;

    EdgePainter() {
        paint.setStyle(Paint.Style.FILL);
    }

    /** The alpha of a piece: its own strength times the sign's effect, so every piece fades with the warning (S22). */
    static int alpha(float piece, float effect) {
        return (int) (Theme.ALPHA_MAX * piece * effect);
    }

    private void layers(Canvas c, EdgeGeometry.Piece p, float effect) {
        int n = Theme.EDGE_STEPS;
        float thick = p.side == EdgeGeometry.LEFT || p.side == EdgeGeometry.RIGHT ? p.right - p.left : p.bottom - p.top;
        float step = thick / n;
        for (int i = 0; i < n; i++) {
            paint.setAlpha(alpha(p.alpha * EdgeGeometry.glowLevel(i, n), effect));
            if (p.side == EdgeGeometry.LEFT) {
                c.drawRect(p.left + i * step, p.top, p.left + (i + 1) * step, p.bottom, paint);
            } else if (p.side == EdgeGeometry.RIGHT) {
                c.drawRect(p.right - (i + 1) * step, p.top, p.right - i * step, p.bottom, paint);
            } else if (p.side == EdgeGeometry.TOP) {
                c.drawRect(p.left, p.top + i * step, p.right, p.top + (i + 1) * step, paint);
            } else {
                c.drawRect(p.left, p.bottom - (i + 1) * step, p.right, p.bottom - i * step, paint);
            }
        }
    }

    private void corner(Canvas c, EdgeGeometry.Piece p, float effect) {
        int n = Theme.EDGE_STEPS;
        float size = p.right - p.left;
        float x = p.side == EdgeGeometry.LEFT || p.side == EdgeGeometry.BOTTOM ? p.left : p.right;
        float y = p.side == EdgeGeometry.LEFT || p.side == EdgeGeometry.TOP ? p.top : p.bottom;
        paint.setAlpha(alpha(p.alpha / n, effect));
        for (int j = n; j >= 1; j--) {
            c.drawCircle(x, y, size * j / n, paint);
        }
    }

    /**
     * Draws the edge inside {@code area} (left, top, width, height) of the canvas, so on the HUD it stays in the part the driver
     * can see (S100). Nothing is drawn outside the area.
     */
    void draw(Canvas c, SignState sign, int[] colours, int[] area) {
        c.save();
        c.translate(area[0], area[1]);
        c.clipRect(0, 0, area[2], area[3]);
        draw(c, sign, colours, area[2], area[3]);
        c.restore();
    }

    /** Draws the edge of {@code sign}'s look over a canvas {@code width} by {@code height}; {@code colours} is the seven edge colours. */
    void draw(Canvas c, SignState sign, int[] colours, int width, int height) {
        WarningLook look = sign.look;
        if (!EdgeGeometry.drawn(look, sign.warn)) {
            return;
        }
        float effect = EdgeGeometry.opacity(look, sign.warn, sign.pulse) * sign.opacity / Theme.PERCENT;
        if (effect <= 0) {
            return;
        }
        if (!look.equals(shape) || width != shapeWidth || height != shapeHeight) {
            shape = look;
            shapeWidth = width;
            shapeHeight = height;
            pieces = EdgeGeometry.pieces(look.where, look.style, look.strength, width, height);
        }
        boolean police = look.edgeColour == WarningLook.EdgeColour.POLICE;
        boolean flip = police && ((Anim.now() / Theme.EDGE_POLICE_MS) & 1L) != 0L;
        int red = colours[WarningLook.EdgeColour.RED.ordinal()];
        int blue = colours[WarningLook.EdgeColour.BLUE.ordinal()];
        if (!police) {
            paint.setColor(colours[look.edgeColour.ordinal()]);
        }
        for (EdgeGeometry.Piece p : pieces) {
            if (police) {
                boolean leftOrTop = p.side == EdgeGeometry.LEFT || p.side == EdgeGeometry.TOP;
                paint.setColor(leftOrTop ^ flip ? red : blue);
            }
            if (p.type == EdgeGeometry.SOLID) {
                paint.setAlpha(alpha(p.alpha, effect));
                c.drawRect(p.left, p.top, p.right, p.bottom, paint);
            } else if (p.type == EdgeGeometry.FADE) {
                layers(c, p, effect);
            } else {
                corner(c, p, effect);
            }
        }
    }
}
