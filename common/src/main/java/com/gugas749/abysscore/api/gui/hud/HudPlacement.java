package com.gugas749.abysscore.api.gui.hud;

import javax.annotation.Nullable;

// anchor null = AUTO (the offsets are ignored)
public record HudPlacement(@Nullable HudAnchor anchor, int offsetX, int offsetY, float scale, boolean visible) {
    /** In the element's default (AUTO) spot, size 100 %, shown */
    public static HudPlacement auto() {
        return new HudPlacement(null, 0, 0, 1f, true);
    }

    /** At an anchor + offset, size 100 %, shown */
    public static HudPlacement at(HudAnchor anchor, int offsetX, int offsetY) {
        return new HudPlacement(anchor, offsetX, offsetY, 1f, true);
    }

    public boolean isAuto() {
        return anchor == null;
    }

    public HudPlacement withScale(float newScale) {
        return new HudPlacement(anchor, offsetX, offsetY, newScale, visible);
    }

    public HudPlacement withVisible(boolean newVisible) {
        return new HudPlacement(anchor, offsetX, offsetY, scale, newVisible);
    }

    public HudPlacement withPosition(@Nullable HudAnchor newAnchor, int newOffsetX, int newOffsetY) {
        return new HudPlacement(newAnchor, newOffsetX, newOffsetY, scale, visible);
    }
}
