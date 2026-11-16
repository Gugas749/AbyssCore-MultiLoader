package com.gugas749.abysscore.api.corruption;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A player's corruption. Immutable.
 *
 * @param level    0-100
 * @param progress ticks accumulated towards the next level
 */
public record CorruptionData(int level, int progress) {

    public static final int MAX = 100;
    public static final CorruptionData NONE = new CorruptionData(0, 0);

    public CorruptionData {
        level    = Math.max(0, Math.min(MAX, level));
        progress = Math.max(0, progress);
    }

    /** Field names match AbyssItems' old attachment, so the saved NBT looks the same. */
    public static final Codec<CorruptionData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.INT.fieldOf("corruption").forGetter(CorruptionData::level),
            Codec.INT.fieldOf("tick_counter").forGetter(CorruptionData::progress)
    ).apply(inst, CorruptionData::new));
}
