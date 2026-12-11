package com.gugas749.abysscore.network.vanish;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;

public record VanishStateSyncPacket(boolean vanished, boolean showHud) {
    // Write and read in the same order
    public static final AbyssPacketCodec<VanishStateSyncPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeBoolean(pkt.vanished());
                buf.writeBoolean(pkt.showHud());
            },
            buf -> new VanishStateSyncPacket(buf.readBoolean(), buf.readBoolean()));
}
