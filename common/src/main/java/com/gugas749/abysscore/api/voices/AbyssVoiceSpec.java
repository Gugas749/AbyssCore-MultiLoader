package com.gugas749.abysscore.api.voices;

import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * Screen "voices": short whispers that fade in and out at random places on a player's screen (from AbyssMagic's
 * corruption symptoms, here not tied to corruption). Immutable; change it with the {@code with...} copies.
 *
 * @param lines      the texts; each voice picks one at random. Empty = the built-in whispers (translated per player)
 * @param count      how many voices
 * @param color      text colour, 0xRRGGBB
 * @param lifeTicks  how long each voice stays (it fades in and out within that time)
 * @param minScale   smallest text size (1 = normal)
 * @param maxScale   biggest text size
 * @param interval   ticks between two voices (0 = all at once)
 * @param sound      a low cave sound with each voice
 */
public record AbyssVoiceSpec(List<String> lines, int count, int color, int lifeTicks, float minScale, float maxScale,
                             int interval, boolean sound) {

    /** AbyssMagic's corruption voices: one dark purple whisper. */
    public static final AbyssVoiceSpec DEFAULT = new AbyssVoiceSpec(List.of(), 1, 0x5A1488, 90, 0.75f, 1.6f, 0, true);

    public static final int MAX_COUNT = 64;

    public AbyssVoiceSpec {
        lines = List.copyOf(lines == null ? List.of() : lines);
        count = Math.max(1, Math.min(MAX_COUNT, count));
        color &= 0xFFFFFF;
        lifeTicks = Math.max(10, Math.min(20 * 60, lifeTicks));
        minScale = Math.max(0.25f, Math.min(6f, minScale));
        maxScale = Math.max(minScale, Math.min(6f, maxScale));
        interval = Math.max(0, Math.min(20 * 60, interval));
    }

    /** One fixed line. */
    public static AbyssVoiceSpec of(String line) {
        return DEFAULT.withLines(List.of(line));
    }

    public AbyssVoiceSpec withLines(List<String> v)  { return new AbyssVoiceSpec(v, count, color, lifeTicks, minScale, maxScale, interval, sound); }
    public AbyssVoiceSpec withCount(int v)           { return new AbyssVoiceSpec(lines, v, color, lifeTicks, minScale, maxScale, interval, sound); }
    public AbyssVoiceSpec withColor(int v)           { return new AbyssVoiceSpec(lines, count, v, lifeTicks, minScale, maxScale, interval, sound); }
    public AbyssVoiceSpec withLife(int v)            { return new AbyssVoiceSpec(lines, count, color, v, minScale, maxScale, interval, sound); }
    public AbyssVoiceSpec withScale(float min, float max) { return new AbyssVoiceSpec(lines, count, color, lifeTicks, min, max, interval, sound); }
    public AbyssVoiceSpec withInterval(int v)        { return new AbyssVoiceSpec(lines, count, color, lifeTicks, minScale, maxScale, v, sound); }
    public AbyssVoiceSpec withSound(boolean v)       { return new AbyssVoiceSpec(lines, count, color, lifeTicks, minScale, maxScale, interval, v); }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(lines.size());
        for (String l : lines) buf.writeUtf(l, 256);
        buf.writeVarInt(count);
        buf.writeInt(color);
        buf.writeVarInt(lifeTicks);
        buf.writeFloat(minScale);
        buf.writeFloat(maxScale);
        buf.writeVarInt(interval);
        buf.writeBoolean(sound);
    }

    public static AbyssVoiceSpec read(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 64);
        List<String> lines = new ArrayList<>(n);
        for (int i = 0; i < n; i++) lines.add(buf.readUtf(256));
        return new AbyssVoiceSpec(lines, buf.readVarInt(), buf.readInt(), buf.readVarInt(), buf.readFloat(), buf.readFloat(),
                buf.readVarInt(), buf.readBoolean());
    }
}
