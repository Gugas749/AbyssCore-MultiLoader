package com.gugas749.abysscore.api.cinematic;

import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * A value that changes over a cinematic's timeline (ticks since it started). Before the first key it holds
 * the first value, after the last key the last one. Each key's {@link Ease} shapes the way INTO that key.
 *
 *   Keyframes.of(1f)                                            // constant
 *   Keyframes.start(0f).to(20, 1f, Ease.SMOOTH).to(60, 0f)      // 0 -> 1 over a second, back to 0 by tick 60
 *   Keyframes.window(0, 200, 12, 20, 0.12f)                     // fade in 12 ticks, hold, fade out by 200
 *   Keyframes.pulse(80, 1f, 2, 16)                              // flash at tick 80, decays over 16 ticks
 */
public final class Keyframes {

    private final float[] ticks, values;
    private final Ease[] eases;

    private Keyframes(float[] ticks, float[] values, Ease[] eases) {
        this.ticks = ticks; this.values = values; this.eases = eases;
    }

    // -- Making ---------------------------------------------------------------

    public static Keyframes of(float value) {
        return new Keyframes(new float[]{0}, new float[]{value}, new Ease[]{Ease.LINEAR});
    }

    /** Starts a builder with the value at tick 0. */
    public static Builder start(float value) { return new Builder().at(0, value, Ease.LINEAR); }

    /** Starts a builder with the value at {@code tick}. */
    public static Builder startAt(float tick, float value) { return new Builder().at(tick, value, Ease.LINEAR); }

    /** 0 until {@code from}, rises to {@code peak} over {@code fadeIn}, holds, falls back to 0 at {@code to}. */
    public static Keyframes window(float from, float to, float fadeIn, float fadeOut, float peak) {
        return startAt(from, 0).to(from + fadeIn, peak, Ease.SMOOTH).to(to - fadeOut, peak).to(to, 0, Ease.SMOOTH).build();
    }

    /** 0, then {@code peak} reached in {@code attack} ticks at {@code at}, decaying to 0 over {@code decay}. */
    public static Keyframes pulse(float at, float peak, float attack, float decay) {
        return startAt(at, 0).to(at + attack, peak).to(at + attack + decay, 0, Ease.OUT).build();
    }

    // -- Reading --------------------------------------------------------------

    public float get(float tick) {
        int n = ticks.length;
        if (tick <= ticks[0]) return values[0];
        if (tick >= ticks[n - 1]) return values[n - 1];
        for (int i = 1; i < n; i++) {
            if (tick < ticks[i]) {
                float span = ticks[i] - ticks[i - 1];
                float t = span <= 0 ? 1 : (tick - ticks[i - 1]) / span;
                return values[i - 1] + (values[i] - values[i - 1]) * eases[i].apply(t);
            }
        }
        return values[n - 1];
    }

    /** Tick of the last key. */
    public float end() { return ticks[ticks.length - 1]; }

    public float max() {
        float m = values[0];
        for (float v : values) m = Math.max(m, v);
        return m;
    }

    /** The tick from which the value stays 0 for good, or {@code Float.MAX_VALUE} if it ends above 0. */
    public float zeroAfter() {
        int n = values.length;
        if (Math.abs(values[n - 1]) > 1.0E-4f) return Float.MAX_VALUE;
        for (int i = n - 2; i >= 0; i--) {
            if (Math.abs(values[i]) > 1.0E-4f) return ticks[i + 1];
        }
        return ticks[0];
    }

    // -- Network --------------------------------------------------------------

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(ticks.length);
        for (int i = 0; i < ticks.length; i++) {
            buf.writeFloat(ticks[i]);
            buf.writeFloat(values[i]);
            buf.writeByte(eases[i].ordinal());
        }
    }

    public static Keyframes read(FriendlyByteBuf buf) {
        int n = Math.max(1, Math.min(buf.readVarInt(), 512));
        float[] t = new float[n], v = new float[n];
        Ease[] e = new Ease[n];
        Ease[] all = Ease.values();
        for (int i = 0; i < n; i++) {
            t[i] = buf.readFloat();
            v[i] = buf.readFloat();
            e[i] = all[Math.min(buf.readByte() & 0xFF, all.length - 1)];
        }
        return new Keyframes(t, v, e);
    }

    /** Nullable variant for optional tracks. */
    static void writeOptional(FriendlyByteBuf buf, Keyframes k) {
        buf.writeBoolean(k != null);
        if (k != null) k.write(buf);
    }

    static Keyframes readOptional(FriendlyByteBuf buf) {
        return buf.readBoolean() ? read(buf) : null;
    }

    // -- Builder --------------------------------------------------------------

    public static final class Builder {
        private final List<float[]> keys = new ArrayList<>();
        private final List<Ease> eases = new ArrayList<>();

        private Builder() {}

        private Builder at(float tick, float value, Ease ease) {
            keys.add(new float[]{tick, value});
            eases.add(ease);
            return this;
        }

        /** Travels to {@code value} by {@code tick}, in a straight line. Ticks must not go backwards. */
        public Builder to(float tick, float value) { return to(tick, value, Ease.LINEAR); }

        public Builder to(float tick, float value, Ease ease) {
            float last = keys.get(keys.size() - 1)[0];
            if (tick < last) throw new IllegalArgumentException("Keyframe ticks must not go backwards: " + tick + " < " + last);
            return at(tick, value, ease);
        }

        /** Stays at the current value until {@code tick}. */
        public Builder hold(float tick) { return to(tick, keys.get(keys.size() - 1)[1]); }

        public Keyframes build() {
            int n = keys.size();
            float[] t = new float[n], v = new float[n];
            for (int i = 0; i < n; i++) { t[i] = keys.get(i)[0]; v[i] = keys.get(i)[1]; }
            return new Keyframes(t, v, eases.toArray(new Ease[0]));
        }
    }
}
