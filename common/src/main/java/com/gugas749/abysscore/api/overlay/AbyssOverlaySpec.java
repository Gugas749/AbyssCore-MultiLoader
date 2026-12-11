package com.gugas749.abysscore.api.overlay;

// color 0xRRGGBB, maxAlpha 0-1, fades in ticks
public record AbyssOverlaySpec(int color, float maxAlpha, Style style,
                               int fadeInTicks, int fadeOutTicks, boolean ampScaling) {
    public enum Style {
        TINT, VIGNETTE
    }

    public AbyssOverlaySpec {
        color    = color & 0xFFFFFF;                       // drop any alpha the caller passed
        maxAlpha = Math.max(0f, Math.min(1f, maxAlpha));
        fadeInTicks  = Math.max(0, fadeInTicks);
        fadeOutTicks = Math.max(0, fadeOutTicks);
    }

    public static AbyssOverlaySpec tint(int rgb, float alpha) {
        return new AbyssOverlaySpec(rgb, alpha, Style.TINT, 5, 10, false);
    }

    public static AbyssOverlaySpec vignette(int rgb, float alpha) {
        return new AbyssOverlaySpec(rgb, alpha, Style.VIGNETTE, 5, 10, false);
    }

    public AbyssOverlaySpec fade(int inTicks, int outTicks) {
        return new AbyssOverlaySpec(color, maxAlpha, style, inTicks, outTicks, ampScaling);
    }

    /** Turns on ampScaling */
    public AbyssOverlaySpec scaleWithAmplifier() {
        return new AbyssOverlaySpec(color, maxAlpha, style, fadeInTicks, fadeOutTicks, true);
    }
}
