package com.gugas749.abysscore.api.vfx;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;

public record VfxPacket(VfxSpec spec) {
    public static final AbyssPacketCodec<VfxPacket> CODEC =
            AbyssPacketCodec.of((buf, pkt) -> pkt.spec().write(buf), buf -> new VfxPacket(VfxSpec.read(buf)));
}
