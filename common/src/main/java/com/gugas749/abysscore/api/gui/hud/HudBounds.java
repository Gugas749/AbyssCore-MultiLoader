package com.gugas749.abysscore.api.gui.hud;

public record HudBounds(float x0, float y0, float x1, float y1) {
    public static HudBounds ofSize(float width, float height) {
        return new HudBounds(0, 0, width, height);
    }

    public float width() {
        return x1 - x0;
    }

    public float height() {
        return y1 - y0;
    }
}
