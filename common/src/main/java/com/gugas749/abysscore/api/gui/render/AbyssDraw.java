package com.gugas749.abysscore.api.gui.render;

import com.gugas749.abysscore.api.gui.theme.AbyssTheme;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.Random;

/** Drawing helpers for the Abyss sheet (and, with the texture overloads, for your own textures). */
public final class AbyssDraw {

    private AbyssDraw() {}

    /** Sprite (from the Abyss sheet) at its own size. */
    public static void sprite(GuiGraphics g, AbyssTheme.Sprite s, int x, int y) {
        sprite(g, AbyssTheme.SHEET, AbyssTheme.SHEET_SIZE, AbyssTheme.SHEET_SIZE, s, x, y);
    }

    /** Sprite from YOUR texture at its own size. {@code s} gives the (u, v, width, height) inside it. */
    public static void sprite(GuiGraphics g, ResourceLocation texture, int texWidth, int texHeight,
                              AbyssTheme.Sprite s, int x, int y) {
        region(g, texture, texWidth, texHeight, s.u(), s.v(), s.width(), s.height(), x, y);
    }

    /** Nine-slice: corners copied once, edges + middle repeated to fill w x h. */
    public static void nineSlice(GuiGraphics g, AbyssTheme.Sprite s, int border, int x, int y, int w, int h) {
        nineSlice(g, AbyssTheme.SHEET, AbyssTheme.SHEET_SIZE, AbyssTheme.SHEET_SIZE, s, border, x, y, w, h);
    }

    /** Nine-slice from YOUR texture ({@code texWidth} x {@code texHeight} pixels). */
    public static void nineSlice(GuiGraphics g, ResourceLocation texture, int texWidth, int texHeight,
                                 AbyssTheme.Sprite s, int border, int x, int y, int w, int h) {
        ResourceLocation t = texture;
        int tw = texWidth, th = texHeight;
        int b = border, u = s.u(), v = s.v(), uw = s.width(), vh = s.height();
        int midU = uw - 2 * b, midV = vh - 2 * b, midW = w - 2 * b, midH = h - 2 * b;

        region(g, t, tw, th, u, v, b, b, x, y);
        region(g, t, tw, th, u + uw - b, v, b, b, x + w - b, y);
        region(g, t, tw, th, u, v + vh - b, b, b, x, y + h - b);
        region(g, t, tw, th, u + uw - b, v + vh - b, b, b, x + w - b, y + h - b);

        tile(g, t, tw, th, u + b, v, midU, b, x + b, y, midW, b);
        tile(g, t, tw, th, u + b, v + vh - b, midU, b, x + b, y + h - b, midW, b);
        tile(g, t, tw, th, u, v + b, b, midV, x, y + b, b, midH);
        tile(g, t, tw, th, u + uw - b, v + b, b, midV, x + w - b, y + b, b, midH);
        tile(g, t, tw, th, u + b, v + b, midU, midV, x + b, y + b, midW, midH);
    }

    /** 1px outline INSIDE the rectangle. */
    public static void outline(GuiGraphics g, int x, int y, int w, int h, int argb) {
        g.fill(x, y, x + w, y + 1, argb);
        g.fill(x, y + h - 1, x + w, y + h, argb);
        g.fill(x, y, x + 1, y + h, argb);
        g.fill(x + w - 1, y, x + w, y + h, argb);
    }

    /** Faint stars scattered over an area. A fixed seed keeps them in place. */
    public static void stars(GuiGraphics g, int x, int y, int w, int h, long seed) {
        Random random = new Random(seed);
        int count = Math.max(1, w * h / 450);
        for (int i = 0; i < count; i++) {
            int sx = x + random.nextInt(Math.max(1, w));
            int sy = y + random.nextInt(Math.max(1, h));
            int brightness = 40 + random.nextInt(110);
            int color = 0xFF000000 | (brightness / 2) << 16 | (brightness / 2 + 10) << 8 | brightness;
            g.fill(sx, sy, sx + 1, sy + 1, color);
        }
    }

    /** Horizontal gradient (left colour -> right colour), ARGB. */
    public static void gradientH(GuiGraphics g, int x0, int y0, int x1, int y1, int left, int right) {
        int w = x1 - x0;
        if (w <= 0) return;
        int steps = Math.min(w, 24);
        for (int i = 0; i < steps; i++) {
            int sx = x0 + w * i / steps, ex = x0 + w * (i + 1) / steps;
            g.fill(sx, y0, ex, y1, mix(left, right, (i + 0.5f) / steps));
        }
    }

    /** Screen edges darkened towards {@code rgb} over {@code depth} pixels; strength 0..1. */
    public static void vignette(GuiGraphics g, int w, int h, int rgb, int depth, float strength) {
        int a = (int) (200 * Math.max(0f, Math.min(1f, strength)));
        if (a <= 0 || depth <= 0) return;
        int solid = (a << 24) | (rgb & 0xFFFFFF), clear = rgb & 0xFFFFFF;
        g.fillGradient(0, 0, w, depth, solid, clear);
        g.fillGradient(0, h - depth, w, h, clear, solid);
        gradientH(g, 0, 0, depth, h, solid, clear);
        gradientH(g, w - depth, 0, w, h, clear, solid);
    }

    /** Mixes two ARGB colours (t = 0 -> a, 1 -> b). */
    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    /** Section heading in the accent color, e.g. "BUTTONS". */
    public static void sectionTitle(GuiGraphics g, Font font, Component text, int x, int y) {
        g.drawString(font, text, x, y, AbyssTheme.TITLE, true);
    }

    /** Text cut to maxWidth with "..." - keeps colors/styles (works on FormattedText, not String). */
    public static FormattedCharSequence trimmed(Font font, Component text, int maxWidth) {
        if (font.width(text) <= maxWidth) return text.getVisualOrderText();
        FormattedText cut = font.substrByWidth(text, Math.max(0, maxWidth - font.width("…")));
        return Language.getInstance().getVisualOrder(FormattedText.composite(cut, FormattedText.of("…")));
    }

    //-----------------------------------------------------------------------------------

    /** Copies w x h pixels from (u, v) of the texture to (x, y). */
    private static void region(GuiGraphics g, ResourceLocation texture, int texW, int texH,
                               int u, int v, int w, int h, int x, int y) {
        if (w <= 0 || h <= 0) return;
        RenderSystem.enableBlend();            // textures may have transparent parts
        RenderSystem.defaultBlendFunc();
        g.blit(texture, x, y, (float) u, (float) v, w, h, texW, texH);
    }

    /** Repeats a (pieceW x pieceH) piece until it covers w x h. */
    private static void tile(GuiGraphics g, ResourceLocation texture, int texW, int texH,
                             int u, int v, int pieceW, int pieceH, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0 || pieceW <= 0 || pieceH <= 0) return;
        for (int dy = 0; dy < h; dy += pieceH) {
            for (int dx = 0; dx < w; dx += pieceW) {
                region(g, texture, texW, texH, u, v, Math.min(pieceW, w - dx), Math.min(pieceH, h - dy), x + dx, y + dy);
            }
        }
    }
}
