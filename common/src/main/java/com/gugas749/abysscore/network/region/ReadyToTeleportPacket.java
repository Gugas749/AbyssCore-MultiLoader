package com.gugas749.abysscore.network.region;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;

public record ReadyToTeleportPacket() {
    public static final AbyssPacketCodec<ReadyToTeleportPacket> CODEC =
            AbyssPacketCodec.unit(new ReadyToTeleportPacket());
}
