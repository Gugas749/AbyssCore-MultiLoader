package com.gugas749.abysscore.api.sky;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;

// personal false = dimension sky; durationTicks <= 0 = until cleared; spec null = clear the layer
public record SkyPacket(boolean personal, AbyssSkySpec spec, int durationTicks) {
    public static final AbyssPacketCodec<SkyPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeBoolean(pkt.personal());
                AbyssSkySpec.writeNullable(buf, pkt.spec());
                buf.writeVarInt(Math.max(0, pkt.durationTicks()));
            },
            buf -> new SkyPacket(buf.readBoolean(), AbyssSkySpec.readNullable(buf), buf.readVarInt()));
}
