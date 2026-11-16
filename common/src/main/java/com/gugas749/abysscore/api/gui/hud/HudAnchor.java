package com.gugas749.abysscore.api.gui.hud;

/**
 * The screen point a HUD element's offsets are measured from.
 * Row-major order (top row first, left to right).
 */
public enum HudAnchor {
    TOP_LEFT(0f, 0f), TOP_CENTER(0.5f, 0f), TOP_RIGHT(1f, 0f),
    CENTER_LEFT(0f, 0.5f), CENTER(0.5f, 0.5f), CENTER_RIGHT(1f, 0.5f),
    BOTTOM_LEFT(0f, 1f), BOTTOM_CENTER(0.5f, 1f), BOTTOM_RIGHT(1f, 1f);

    /** Where the anchor sits, as a fraction of the screen (0 = left/top, 1 = right/bottom). */
    public final float fx, fy;

    HudAnchor(float fx, float fy) {
        this.fx = fx;
        this.fy = fy;
    }

    /** column 0..2 (left, centre, right), row 0..2 (top, middle, bottom). */
    public static HudAnchor of(int column, int row) {
        return values()[clamp(row) * 3 + clamp(column)];
    }

    /** The anchor of the screen third (on each axis) a point falls in. Coordinates as 0..1 of the screen. */
    public static HudAnchor nearest(float fx, float fy) {
        return of(third(fx), third(fy));
    }

    private static int third(float f) {
        return f < 1 / 3f ? 0 : f < 2 / 3f ? 1 : 2;
    }

    private static int clamp(int i) {
        return Math.max(0, Math.min(2, i));
    }
}
