package com.gugas749.abysscore.api.gui.hud;

/** A rectangle on screen, in GUI pixels: where a HUD element ends up (scale included). */
public record HudBox(float x, float y, float w, float h) {

    public float right()   { return x + w; }
    public float bottom()  { return y + h; }
    public float centerX() { return x + w / 2f; }
    public float centerY() { return y + h / 2f; }

    public boolean contains(double px, double py) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    public boolean overlaps(HudBox o) {
        return x < o.x + o.w && o.x < x + w && y < o.y + o.h && o.y < y + h;
    }

    /** The same size, moved so it stays inside a screen of sw x sh (top-left wins if it doesn't fit). */
    public HudBox clampedTo(int sw, int sh) {
        float cx = Math.max(0, Math.min(x, Math.max(0, sw - w)));
        float cy = Math.max(0, Math.min(y, Math.max(0, sh - h)));
        return cx == x && cy == y ? this : new HudBox(cx, cy, w, h);
    }
}
