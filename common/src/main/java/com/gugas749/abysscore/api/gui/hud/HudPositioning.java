package com.gugas749.abysscore.api.gui.hud;

/** How a {@link HudPlacement}'s anchor + offset become a box on screen. */
public enum HudPositioning {

    /** The element's box lines up with the anchor. Good default for new HUDs. */
    ALIGNED,

    /** The element's drawing origin sits at the anchor point plus the offset. */
    ORIGIN;

    /** Scaled width/height of an element: whole pixels for ALIGNED, exact for ORIGIN. */
    public float scaledWidth(HudBounds bounds, float scale) {
        float w = bounds.width() * scale;
        return this == ALIGNED ? (float) Math.ceil(w) : w;
    }

    public float scaledHeight(HudBounds bounds, float scale) {
        float h = bounds.height() * scale;
        return this == ALIGNED ? (float) Math.ceil(h) : h;
    }

    /**
     * The box of an anchored element on a screen of sw x sh GUI pixels.
     * @throws IllegalArgumentException if the placement is AUTO
     */
    public HudBox place(HudPlacement placement, HudBounds bounds, float scale, int sw, int sh) {
        HudAnchor anchor = placement.anchor();
        if (anchor == null) throw new IllegalArgumentException("AUTO placements are placed by their element");
        float w = scaledWidth(bounds, scale), h = scaledHeight(bounds, scale);
        if (this == ALIGNED) {
            int x = Math.round(anchor.fx * (sw - w)) + placement.offsetX();
            int y = Math.round(anchor.fy * (sh - h)) + placement.offsetY();
            return new HudBox(x, y, w, h).clampedTo(sw, sh);
        }
        float ox = clamp(sw * anchor.fx + placement.offsetX(), 0, sw);
        float oy = clamp(sh * anchor.fy + placement.offsetY(), 0, sh);
        return new HudBox(ox + bounds.x0() * scale, oy + bounds.y0() * scale, w, h);
    }

    /** The placement that puts the box top-left at (boxX, boxY), from the nearest anchor. */
    public HudPlacement moveTo(HudPlacement placement, HudBounds bounds, float scale, float boxX, float boxY, int sw, int sh) {
        float w = scaledWidth(bounds, scale), h = scaledHeight(bounds, scale);
        if (this == ALIGNED) {
            int x = Math.round(clamp(boxX, 0, Math.max(0, sw - w)));
            int y = Math.round(clamp(boxY, 0, Math.max(0, sh - h)));
            HudAnchor anchor = HudAnchor.nearest(fraction(x + w / 2f, sw), fraction(y + h / 2f, sh));
            return placement.withPosition(anchor,
                    x - Math.round(anchor.fx * (sw - w)),
                    y - Math.round(anchor.fy * (sh - h)));
        }
        // The origin may only go where the whole box still fits on screen
        float left = -bounds.x0() * scale, right = bounds.x1() * scale;
        float up = -bounds.y0() * scale, down = bounds.y1() * scale;
        float ox = clamp(boxX + left, Math.min(left, sw - right), Math.max(left, sw - right));
        float oy = clamp(boxY + up, Math.min(up, sh - down), Math.max(up, sh - down));
        HudAnchor anchor = HudAnchor.nearest(fraction(ox, sw), fraction(oy, sh));
        return placement.withPosition(anchor, Math.round(ox - sw * anchor.fx), Math.round(oy - sh * anchor.fy));
    }

    private static float fraction(float v, int size) {
        return size <= 0 ? 0 : v / size;
    }

    static float clamp(float v, float min, float max) {
        return v < min ? min : Math.min(v, max);
    }
}
