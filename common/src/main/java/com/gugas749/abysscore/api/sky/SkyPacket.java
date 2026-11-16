package com.gugas749.abysscore.api.sky;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;

/**
 * Server -> client: the sky of one layer. {@code personal} false = the dimension's sky (world layer),
 * true = this player's own sky, shown over the world one for {@code durationTicks} (<= 0 = until cleared).
 * {@code spec} null clears the layer. Handled by {@code AbyssSkyClient.handle}.
 */
public record SkyPacket(boolean personal, AbyssSkySpec spec, int durationTicks) {

    public static final AbyssPacketCodec<SkyPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeBoolean(pkt.personal());
                AbyssSkySpec.writeNullable(buf, pkt.spec());
                buf.writeVarInt(Math.max(0, pkt.durationTicks()));
            },
            buf -> new SkyPacket(buf.readBoolean(), AbyssSkySpec.readNullable(buf), buf.readVarInt()));
}
