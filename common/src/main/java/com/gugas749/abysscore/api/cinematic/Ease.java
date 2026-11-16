package com.gugas749.abysscore.api.cinematic;

/** Easing curves for {@link Keyframes}: how a value travels from one key to the next. */
public enum Ease {
    /** Straight line. */
    LINEAR,
    /** Smoothstep: soft start and soft end. */
    SMOOTH,
    /** Cubic, slow start. */
    IN,
    /** Cubic, slow end. */
    OUT,
    /** Cubic, slow start and slow end (stronger than SMOOTH). */
    IN_OUT,
    /** Jumps to the next value only when it is reached. */
    STEP;

    /** Maps t (0..1) through the curve. */
    public float apply(float t) {
        if (t <= 0) return 0;
        if (t >= 1) return 1;
        switch (this) {
            case SMOOTH: return t * t * (3 - 2 * t);
            case IN:     return t * t * t;
            case OUT:    { float u = 1 - t; return 1 - u * u * u; }
            case IN_OUT: return t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
            case STEP:   return 0;
            default:     return t;
        }
    }
}
