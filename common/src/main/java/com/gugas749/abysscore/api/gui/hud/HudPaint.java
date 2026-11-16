package com.gugas749.abysscore.api.gui.hud;

import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;


/** Drawing for the layout editor and its settings popup. */
final class HudPaint {

    static final int PANEL      = 0xE00F0C1D;
    static final int PANEL_HI   = 0xE0171230;
    static final int CONTROL    = 0xC0080611;
    static final int EDGE       = 0xFF2E2650;
    static final int TEXT       = 0xFFE6E1F5;
    static final int TEXT_DIM   = 0xFF9690B4;
    static final int GOOD       = 0xFF6FD8A0;
    static final int BAD        = 0xFFE0566B;

    static final int ICON = 9;

    // 9 x 9 pixel icons ('#' = lit)
    private static final String[] GEAR = {
            "...###...",
            ".#.###.#.",
            "..#####..",
            "###...###",
            "###...###",
            "###...###",
            "..#####..",
            ".#.###.#.",
            "...###...",
    };
    private static final String[] EYE = {
            ".........",
            ".........",
            "..#####..",
            ".#.....#.",
            "#..###..#",
            ".#.....#.",
            "..#####..",
            ".........",
            ".........",
    };

    private HudPaint() {}

    // -- Colour maths -----------------------------------------------------------

    static int alpha(int argb, float a) {
        int base = (argb >>> 24) & 0xFF;
        return (Math.max(0, Math.min(255, (int) (base * a))) << 24) | (argb & 0xFFFFFF);
    }

    static int withAlpha(int rgb, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF);
    }

    static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    static int lighten(int argb, float f) {
        return mix(argb, argb | 0x00FFFFFF, f);
    }

    // -- Shapes -----------------------------------------------------------------

    static void border(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    static void gradientH(GuiGraphics g, int x0, int y0, int x1, int y1, int left, int right) {
        int w = x1 - x0;
        if (w <= 0) return;
        int steps = Math.min(w, 24);
        for (int i = 0; i < steps; i++) {
            int sx = x0 + w * i / steps, ex = x0 + w * (i + 1) / steps;
            g.fill(sx, y0, ex, y1, mix(left, right, (i + 0.5f) / steps));
        }
    }

    /** Filled diamond centred on (cx, cy); r = centre-to-tip distance. */
    static void diamond(GuiGraphics g, float cx, float cy, float r, int color) {
        if (r <= 0) return;
        float s = r / (float) Math.sqrt(2);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0f);
        g.pose().mulPose(Axis.ZP.rotationDegrees(45));
        g.pose().scale(s, s, 1f);
        g.fill(-1, -1, 1, 1, color);
        g.pose().popPose();
    }

    /** The AbyssOrigins panel: gradient body, hairline edge, glowing accent crest and corner ticks. */
    static void panel(GuiGraphics g, int x, int y, int w, int h, int accent) {
        g.fillGradient(x, y, x + w, y + h, PANEL_HI, PANEL);
        border(g, x, y, w, h, EDGE);
        int mid = x + w / 2;
        gradientH(g, x + 1, y, mid, y + 1, accent & 0x00FFFFFF, accent);
        gradientH(g, mid, y, x + w - 1, y + 1, accent, accent & 0x00FFFFFF);
        int tick = 4, c = alpha(accent, 0.9f);
        g.fill(x, y, x + tick, y + 1, c);                 g.fill(x, y, x + 1, y + tick, c);
        g.fill(x + w - tick, y, x + w, y + 1, c);         g.fill(x + w - 1, y, x + w, y + tick, c);
        g.fill(x, y + h - 1, x + tick, y + h, c);         g.fill(x, y + h - tick, x + 1, y + h, c);
        g.fill(x + w - tick, y + h - 1, x + w, y + h, c); g.fill(x + w - 1, y + h - tick, x + w, y + h, c);
    }

    /** A 9 x 9 icon on a dark square. */
    static void gearIcon(GuiGraphics g, int x, int y, int color) {
        g.fill(x - 1, y - 1, x + ICON + 1, y + ICON + 1, 0xE0101020);
        pixels(g, GEAR, x, y, color);
    }

    /** Open eye = shown; struck through in red = hidden. */
    static void eyeIcon(GuiGraphics g, int x, int y, boolean open, int color) {
        g.fill(x - 1, y - 1, x + ICON + 1, y + ICON + 1, 0xE0101020);
        pixels(g, EYE, x, y, open ? color : 0xFF808090);
        if (!open) {
            for (int i = 0; i < ICON; i++) g.fill(x + i, y + i, x + i + 1, y + i + 1, 0xFFFF5060);
        }
    }

    private static void pixels(GuiGraphics g, String[] rows, int x, int y, int color) {
        for (int row = 0; row < rows.length; row++) {
            String line = rows[row];
            for (int col = 0; col < line.length(); col++) {
                if (line.charAt(col) == '#') g.fill(x + col, y + row, x + col + 1, y + row + 1, color);
            }
        }
    }

    // -- Text -------------------------------------------------------------------

    static void centered(GuiGraphics g, Font font, Component text, int cx, int y, int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, true);
    }

    /** Text that shrinks rather than overflowing w, centred in (x, y, w, h). */
    static void fitted(GuiGraphics g, Font font, Component text, int x, int y, int w, int h, int color) {
        int textWidth = font.width(text);
        if (textWidth > w - 4) {
            float fit = (w - 4f) / textWidth;
            g.pose().pushPose();
            g.pose().translate(x + 2, y + (h - 8 * fit) / 2f, 0f);
            g.pose().scale(fit, fit, 1f);
            g.drawString(font, text, 0, 0, color, false);
            g.pose().popPose();
        } else {
            g.drawString(font, text, x + (w - textWidth) / 2, y + (h - 8) / 2, color, false);
        }
    }

    static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
