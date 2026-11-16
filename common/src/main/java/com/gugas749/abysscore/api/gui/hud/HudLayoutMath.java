package com.gugas749.abysscore.api.gui.hud;

import javax.annotation.Nullable;
import java.util.List;

/** Pure helpers for the layout editor: scale snapping, snap-to-guide moves, cycle and slider maths. */
public final class HudLayoutMath {

    private HudLayoutMath() {}

    /** A scale (or any value) clamped to [min, max], then rounded to the nearest multiple of step (and clamped again). */
    public static float snapToStep(float scale, float min, float max, float step) {
        float clamped = HudPositioning.clamp(scale, min, max);
        if (step <= 0) return clamped;
        return HudPositioning.clamp(Math.round(clamped / step) * step, min, max);
    }

    /** The (maybe moved) start, and the guide line it snapped to (null = no snap). */
    public record Snap(float start, @Nullable Float guide) {}

    /** Snaps a span so its start, middle or end lands on a line within {@code range}. First match wins. */
    public static Snap snap(float start, float size, List<Float> lines, float range) {
        float[] edges = {start, start + size / 2f, start + size};
        for (float line : lines) {
            for (float edge : edges) {
                if (Math.abs(edge - line) <= range) return new Snap(start + line - edge, line);
            }
        }
        return new Snap(start, null);
    }

    /** Index after moving {@code direction} steps, wrapping. A negative current index goes to 0. */
    public static int cycleIndex(int current, int size, int direction) {
        if (size <= 0) throw new IllegalArgumentException("nothing to cycle through");
        return current < 0 ? 0 : Math.floorMod(current + direction, size);
    }

    /** 0..1 position of a value on a slider track from min to max. */
    public static float sliderFraction(float value, float min, float max) {
        return HudPositioning.clamp((value - min) / (max - min), 0f, 1f);
    }

    /** The value for a 0..1 position on a slider track, snapped to the step and kept in range. */
    public static float sliderValue(float fraction, float min, float max, float step) {
        return snapToStep(min + HudPositioning.clamp(fraction, 0f, 1f) * (max - min), min, max, step);
    }
}
